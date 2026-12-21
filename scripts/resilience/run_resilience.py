#!/usr/bin/env python3
"""OE6 resilience measurement harness (stdlib only).

Runs the scenario matrix against the InterWallets stack through the gateway.
It records one CSV row per observation. No external dependencies.
"""
from __future__ import annotations

import sys
import argparse
import csv
import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from typing import Any

PROFILES = ["baseline", "retry", "cb", "full"]
SCENARIOS = [
    "E1-normal",
    "E2-lento-1500",
    "E3-lento-2500",
    "E4-transitorios-30",
    "E5-caida-sostenida",
    "E6-recuperacion",
    "E7-datos-desactualizados",
    "E8-respuesta-incompleta",
]
SCENARIOS_COMMON = SCENARIOS[:6]
SCENARIOS_EXTRA = SCENARIOS[6:]

# Expected values from sim seed data (relative seed, but amounts/currency/structure stable).
# A-0001 (sim-a, ARS, AVAILABLE) 1250.7500 => 125075 cents
# A-0002 (sim-a, USD, AVAILABLE) 480.0000 => 48000 cents
# B10001 (sim-b, USD, LEDGER)    987654 minor => 987654 cents
# B10002 (sim-b, EUR, LEDGER)    125000 minor => 125000 cents
EXPECTED = {
    ("sim-a", "A-0001", "ARS", "AVAILABLE"): 125075,
    ("sim-a", "A-0002", "USD", "AVAILABLE"): 48000,
    ("sim-b", "B10001", "USD", "LEDGER"): 987654,
    ("sim-b", "B10002", "EUR", "LEDGER"): 125000,
}

CSV_FIELDS = [
    "run_id","commit_sha","perfil","escenario","repeticion","n_obs","t_inicio",
    "latencia_ms","http_status","clasificacion","proveedores_faltantes",
    "valores_correctos","sim_a_presente_correcto","stale_count",
    "intentos_provider_b_total","intentos_provider_b_balance",
    "intentos_provider_b_total_delta","intentos_provider_b_balance_delta",
    "intentos_b_por_endpoint_delta","phase","recovery_elapsed_s","detalle",
]


def now_iso() -> str:
    return datetime.now(timezone.utc).isoformat()


def detail_value(detalle: str, key: str) -> str:
    """Read a `key=value` token from the detail column (empty when absent)."""
    for token in str(detalle).split(';'):
        if token.startswith(key + '='):
            return token[len(key) + 1:]
    return ''


def endpoint_deltas(previous: dict[str, int], current: dict[str, int]) -> dict[str, int]:
    """Positive per-endpoint counter differences between two sim-b snapshots."""
    if not previous or not current:
        return {}
    out: dict[str, int] = {}
    for key in sorted(previous.keys() | current.keys()):
        if not key.startswith('GET ') or ('/balance' not in key and '/wallets/' not in key):
            continue
        delta = int(current.get(key, 0)) - int(previous.get(key, 0))
        if delta > 0:
            out[key] = delta
    return out


def http_json(method: str, url: str, *, headers: dict[str,str] | None = None,
              data: bytes | None = None, timeout: float = 10.0) -> tuple[int, Any, str]:
    req = urllib.request.Request(url, data=data, method=method)
    for k, v in (headers or {}).items():
        req.add_header(k, v)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            body = resp.read().decode("utf-8", errors="replace")
            try:
                return resp.status, json.loads(body), body
            except Exception:
                return resp.status, None, body
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", errors="replace")
        try:
            return e.code, json.loads(body), body
        except Exception:
            return e.code, None, body
    except Exception as e:
        return 0, None, str(e)


def get_token_response(keycloak_url: str, realm: str, client_id: str, username: str, password: str, client_secret: str | None) -> dict[str, Any]:
    url = f"{keycloak_url.rstrip('/')}/realms/{realm}/protocol/openid-connect/token"
    form = {
        "grant_type": "password",
        "client_id": client_id,
        "username": username,
        "password": password,
        "scope": "openid",
    }
    if client_secret:
        form["client_secret"] = client_secret
    data = urllib.parse.urlencode(form).encode()
    status, payload, _ = http_json("POST", url, headers={"Content-Type": "application/x-www-form-urlencoded"}, data=data, timeout=15)
    if status != 200 or not isinstance(payload, dict) or "access_token" not in payload:
        raise RuntimeError(f"token request failed status={status}")
    return payload


class TokenManager:
    def __init__(self, keycloak_url: str, realm: str, client_id: str, username: str, password: str, client_secret: str | None, refresh_margin_s: int = 60):
        self.keycloak_url = keycloak_url
        self.realm = realm
        self.client_id = client_id
        self.username = username
        self.password = password
        self.client_secret = client_secret
        self.refresh_margin_s = refresh_margin_s
        self.token = ""
        self.expires_at = 0.0

    def refresh(self) -> str:
        payload = get_token_response(self.keycloak_url, self.realm, self.client_id, self.username, self.password, self.client_secret)
        self.token = str(payload["access_token"])
        expires_in = int(payload.get("expires_in", 300))
        self.expires_at = time.monotonic() + max(30, expires_in - self.refresh_margin_s)
        return self.token

    def get(self) -> str:
        if not self.token or time.monotonic() >= self.expires_at:
            return self.refresh()
        return self.token

    def force_refresh(self) -> str:
        self.token = ""
        return self.refresh()


def configure_sim(admin_url: str, **params: Any) -> dict[str, Any]:
    query = urllib.parse.urlencode({k: v for k, v in params.items() if v is not None})
    url = f"{admin_url.rstrip('/')}/sim-admin" + (f"?{query}" if query else "")
    # Actuator write endpoint; send empty JSON body to avoid 415 on strict setups.
    status, payload, body = http_json("POST", url, headers={"Content-Type":"application/json"}, data=b"{}", timeout=15)
    if status != 200 or not isinstance(payload, dict):
        raise RuntimeError(f"sim-admin config failed {url} status={status} body={body[:300]}")
    return payload


def reset_sim(admin_url: str) -> dict[str, Any]:
    return configure_sim(admin_url, resetData="true")


def sim_status(admin_url: str) -> dict[str, Any]:
    status, payload, body = http_json("GET", f"{admin_url.rstrip('/')}/sim-admin", timeout=10)
    if status != 200 or not isinstance(payload, dict):
        raise RuntimeError(f"sim-admin status failed status={status} body={body[:300]}")
    return payload


def query_balances(gateway_url: str, token: str, timeout: float = 10.0) -> tuple[int, Any, str, float]:
    url = f"{gateway_url.rstrip('/')}/api/queries/balances"
    t0 = time.perf_counter()
    status, payload, body = http_json("GET", url, headers={"Authorization": f"Bearer {token}"}, timeout=timeout)
    dt_ms = (time.perf_counter() - t0) * 1000.0
    return status, payload, body, dt_ms


def valid_stale_scenario(payload, providers):
    """E7 has two current Sim-A accounts and two stale Sim-B accounts."""
    current = {(cur, kind): cents for (pid, _, cur, kind), cents in EXPECTED.items() if pid == "sim-a"}
    totals = payload.get("totals")
    if not isinstance(totals, list) or len(totals) != len(current):
        return False
    for total in totals:
        if not isinstance(total, dict) or total.get("complete") is not True:
            return False
        key = (total.get("currency"), total.get("balanceType"))
        if key not in current or current.pop(key) != total.get("cents"):
            return False
    for provider in providers:
        if not isinstance(provider, dict) or provider.get("status") != "ok":
            return False
        accounts = provider.get("accounts")
        stale = provider.get("providerId") == "sim-b"
        if not isinstance(accounts, list) or len(accounts) != 2:
            return False
        if any(not isinstance(a, dict) or a.get("stale") is not stale for a in accounts):
            return False
    return len(providers) == 2


def classify_balances(status: int, payload: Any, scenario: str = "", *,
                      balance_calls: int | None = None, circuit_open: bool = False) -> tuple[str, list[str], bool, bool, str]:
    """Return (clasificacion, missing_providers, valores_correctos, sim_a_presente_correcto, detalle)."""
    if status == 0:
        return "fallida", [], False, False, "timeout/connection error"
    if status == 401:
        return "harness_error", [], False, False, "http_401_token_expired_or_invalid"
    if status == 429:
        return "rate_limited", [], False, False, "rate_limited_429"
    if status >= 500:
        return "fallida", [], False, False, f"http_{status}"
    if status != 200 or not isinstance(payload, dict):
        return "fallida", [], False, False, f"http_{status}_bad_payload"
    providers = payload.get("providers")
    if not isinstance(providers, list):
        return "incorrecta", [], False, False, "missing providers field"
    missing = []
    present_provider_ids = set()
    sim_a_ok = True
    sim_a_seen = False
    values_ok = True
    actual: dict[tuple[str,str,str,str], int] = {}
    for p in providers:
        if not isinstance(p, dict):
            values_ok = False
            continue
        pid = p.get("providerId")
        pstatus = p.get("status")
        present_provider_ids.add(pid)
        if pstatus != "ok":
            missing.append(str(pid))
        accounts = p.get("accounts") or []
        for a in accounts:
            if not isinstance(a, dict):
                values_ok = False
                continue
            key = (str(pid), str(a.get("accountId")), str(a.get("currency")), str(a.get("balanceType")))
            cents = a.get("cents")
            if isinstance(cents, int):
                actual[key] = cents
            if pid == "sim-a":
                sim_a_seen = True
    expected_by_provider: dict[str, set[tuple[str,str,int]]] = {}
    for (prov, _ext, cur, btype), cents in EXPECTED.items():
        expected_by_provider.setdefault(prov, set()).add((cur, btype, cents))
    actual_by_provider: dict[str, set[tuple[str,str,int]]] = {}
    for (pid, _acc, cur, btype), cents in actual.items():
        actual_by_provider.setdefault(pid, set()).add((cur, btype, cents))

    for prov, exp_set in expected_by_provider.items():
        if prov == "sim-b":
            continue
        act_set = actual_by_provider.get(prov, set())
        if not exp_set.issubset(act_set):
            sim_a_ok = False
            values_ok = False
    sim_b_exp = expected_by_provider.get("sim-b", set())
    sim_b_act = actual_by_provider.get("sim-b", set())
    sim_b_missing = not sim_b_exp.issubset(sim_b_act)
    if sim_b_missing:
        if "sim-b" not in missing:
            missing.append("sim-b")

    for prov, exp_set in expected_by_provider.items():
        act_set = actual_by_provider.get(prov, set())
        if not exp_set.issubset(act_set):
            values_ok = False
    unavailable_marked = any(p.get("status") == "unavailable" for p in providers if isinstance(p, dict))
    stale_count = 0
    for p in providers:
        if not isinstance(p, dict):
            continue
        for a in (p.get("accounts") or []):
            if isinstance(a, dict) and a.get("stale") is True:
                stale_count += 1
    provider_statuses = "|".join(
        f"{p.get('providerId')}:{p.get('status')}" for p in providers if isinstance(p, dict)
    )
    if not sim_a_seen:
        sim_a_ok = False
    detalle = (f"missing={missing};unavailable_marked={unavailable_marked};"
               f"stale_count={stale_count};provider_statuses={provider_statuses}")
    if scenario == "E8-respuesta-incompleta":
        affected = [p for p in providers if isinstance(p, dict) and p.get("providerId") == "sim-b"]
        accounts = affected[0].get("accounts") if len(affected) == 1 else None
        reason = affected[0].get("reason") if len(affected) == 1 else None
        # Historical single-response fixtures have no call counters. Live runs pass -1 if unavailable.
        # An open circuit is not an incomplete response. Require independent evidence.
        explained = ((reason == "incomplete_response" and balance_calls in (None, 2))
                     or (reason == "circuit_open" and balance_calls == 0 and circuit_open))
        valid = (sim_a_ok and missing == ["sim-b"] and isinstance(accounts, list) and len(accounts) == 2
                 and affected[0].get("status") == "unavailable"
                 and explained
                 and all(isinstance(a, dict) and "cents" in a and a["cents"] is None
                         and a.get("balanceType") is None and a.get("updatedAt") is None for a in accounts)
                 and {a.get("currency") for a in accounts} == {"EUR", "USD"})
        if not valid:
            return "incorrecta", missing, False, sim_a_ok, detalle + ";invalid_incomplete_response"
        return "parcial", missing, True, sim_a_ok, detalle + f";{reason}"
    if scenario == "E7-datos-desactualizados":
        if not values_ok or missing or not valid_stale_scenario(payload, providers):
            return "incorrecta", missing, False, sim_a_ok, detalle + ";invalid_stale_totals"
        return "parcial", [], True, sim_a_ok, detalle + ";stale_excluded"
    if missing:
        if unavailable_marked or sim_b_missing:
            if not sim_a_ok:
                return "incorrecta", sorted(set(missing)), False, sim_a_ok, detalle+";sim_a_incorrect"
            # stale_count not the primary signal when data is missing
            return "parcial", sorted(set(missing)), values_ok, sim_a_ok, detalle
    if not values_ok:
        return "incorrecta", sorted(set(missing)), False, sim_a_ok, detalle+";values_mismatch"
    if stale_count > 0:
        return "completa_dato_antiguo", [], True, sim_a_ok, detalle
    return "completa", [], True, sim_a_ok, detalle


def read_sim_b_attempts(admin_url: str) -> tuple[int | None, int | None, dict[str, int]]:
    try:
        st = sim_status(admin_url)
    except Exception:
        return None, None, {}
    counts = st.get("requestCounts") or {}
    if not isinstance(counts, dict):
        return None, None, {}
    clean: dict[str, int] = {str(k): int(v) for k, v in counts.items() if isinstance(v, int)}
    total = clean.get("__total__")
    bal = 0
    for k, v in clean.items():
        if k.startswith("GET ") and ("/balance" in k or "/wallets/" in k):
            bal += v
    return (int(total) if total is not None else None), (bal if total is not None else 0), clean


def ensure_dir(path: str) -> None:
    os.makedirs(path, exist_ok=True)


def write_csv(path: str, rows: list[dict[str, Any]]) -> None:
    ensure_dir(os.path.dirname(path))
    with open(path, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=CSV_FIELDS)
        w.writeheader()
        for r in rows:
            w.writerow({k: r.get(k, "") for k in CSV_FIELDS})


def observe_once(gateway_url: str, token_mgr: TokenManager, timeout: float) -> tuple[int, Any, str, float, bool]:
    """Returns (status, payload, body, dt_ms, token_refreshed)."""
    token = token_mgr.get()
    status, payload, body, dt_ms = query_balances(gateway_url, token, timeout=timeout)
    if status == 401:
        # Harness error (token expiry/invalid). Refresh once and retry; do not count as provider failure.
        token = token_mgr.force_refresh()
        status2, payload2, body2, dt_ms2 = query_balances(gateway_url, token, timeout=timeout)
        return status2, payload2, body2, dt_ms + dt_ms2, True
    return status, payload, body, dt_ms, False

def cb_snapshot(token_mgr: TokenManager, actuator_base_url: str) -> dict[str, Any]:
    """Authenticated snapshot of Resilience4j circuit breaker state/events."""
    snap: dict[str, Any] = {'captured_at': now_iso(), 'actuator_url': actuator_base_url}
    base = actuator_base_url.rstrip('/')
    for name, url in [
        ('circuitbreakers', f'{base}/actuator/circuitbreakers'),
        ('circuitbreakerevents', f'{base}/actuator/circuitbreakerevents?size=200'),
    ]:
        status, payload, body = http_json(
            'GET', url, headers={'Authorization': 'Bearer ' + token_mgr.get()}, timeout=10)
        snap[name + '_http_status'] = status
        snap[name] = payload if status == 200 and isinstance(payload, (dict, list)) else None
        if status != 200:
            snap[name + '_error'] = body[:300]
    return snap



def run_scenario_once(args: argparse.Namespace, profile: str, scenario: str, rep: int, n_obs: int,
                      token_mgr: TokenManager, run_id: str, commit_sha: str) -> list[dict[str, Any]]:
    rows: list[dict[str, Any]] = []
    reset_sim(args.sim_a_admin)
    reset_sim(args.sim_b_admin)

    # Warm up while both providers are healthy. Failure injection is deliberately
    # after this point so CLOSED->OPEN transitions belong to the measurement.
    for _ in range(args.warmup):
        observe_once(args.gateway_url, token_mgr, timeout=args.request_timeout)
        time.sleep(args.interval)

    injection_at = now_iso()
    if scenario == "E1-normal":
        pass
    elif scenario == "E2-lento-1500":
        configure_sim(args.sim_b_admin, latencyMs=1500)
    elif scenario == "E3-lento-2500":
        configure_sim(args.sim_b_admin, latencyMs=2500)
    elif scenario == "E4-transitorios-30":
        configure_sim(args.sim_b_admin, failureRate=0.3)
    elif scenario == "E5-caida-sostenida":
        configure_sim(args.sim_b_admin, down="true")
    elif scenario == "E6-recuperacion":
        configure_sim(args.sim_b_admin, down="true")
    elif scenario == "E7-datos-desactualizados":
        configure_sim(args.sim_b_admin, staleData="true")
    elif scenario == "E8-respuesta-incompleta":
        configure_sim(args.sim_b_admin, incomplete="true")
    else:
        raise ValueError(scenario)

    if scenario == "E6-recuperacion":
        # Phase A: outage observations (counted separately; not the post-recovery measurement)
        outage_obs = max(5, args.recovery_prime)
        outage_t0 = now_iso()
        # Baseline for the first measured observation is the counter right after warmup.
        prev_counts = read_sim_b_attempts(args.sim_b_admin)[2]
        for i in range(1, outage_obs + 1):
            t_start = now_iso()
            status, payload, body, dt_ms, refreshed = observe_once(args.gateway_url, token_mgr, timeout=args.request_timeout)
            clasif, missing, values_ok, sim_a_ok, detalle = classify_balances(status, payload, scenario)
            total_b, bal_b, counts = read_sim_b_attempts(args.sim_b_admin)
            delta_total = sum(max(0, counts.get(k,0)-prev_counts.get(k,0)) for k in counts.keys()|prev_counts.keys()) if prev_counts else None
            delta_bal = sum(max(0, counts.get(k,0)-prev_counts.get(k,0)) for k in counts.keys()|prev_counts.keys() if k.startswith('GET ') and ('/balance' in k or '/wallets/' in k)) if prev_counts else None
            prev_counts_snapshot = dict(prev_counts)
            prev_counts = counts
            rows.append({
                "run_id": run_id, "commit_sha": commit_sha, "perfil": profile, "escenario": scenario,
                "repeticion": rep, "n_obs": -(outage_obs - i + 1), "t_inicio": t_start, "latencia_ms": f"{dt_ms:.2f}",
                "http_status": status, "clasificacion": clasif,
                "proveedores_faltantes": "|".join(missing), "valores_correctos": values_ok,
                "sim_a_presente_correcto": sim_a_ok, "stale_count": detail_value(detalle, "stale_count"),
                "intentos_provider_b_total": total_b,
                "intentos_provider_b_balance": bal_b,
                "intentos_provider_b_total_delta": delta_total,
                "intentos_provider_b_balance_delta": delta_bal,
                "intentos_b_por_endpoint_delta": json.dumps(
                    endpoint_deltas(prev_counts_snapshot, counts), ensure_ascii=False, sort_keys=True),
                "phase": "outage", "recovery_elapsed_s": "",
                 "detalle": detalle + f";token_refreshed={refreshed};attempts_b_total_delta={delta_total};attempts_b_balance_delta={delta_bal};phase=outage;injection_at={injection_at}",
            })
            time.sleep(args.interval)
        outage_t1 = now_iso()
        # t0 = instant the sim reports down=false (after the control write returns).
        configure_sim(args.sim_b_admin, down="false")
        t0 = time.perf_counter()
        recovery_deadline = t0 + 90.0
        i = 0
        recovered = False
        while time.perf_counter() < recovery_deadline:
            i += 1
            t_start = now_iso()
            status, payload, body, dt_ms, refreshed = observe_once(args.gateway_url, token_mgr, timeout=args.request_timeout)
            clasif, missing, values_ok, sim_a_ok, detalle = classify_balances(status, payload, scenario)
            total_b, bal_b, counts = read_sim_b_attempts(args.sim_b_admin)
            delta_total = sum(max(0, counts.get(k,0)-prev_counts.get(k,0)) for k in counts.keys()|prev_counts.keys()) if prev_counts else None
            delta_bal = sum(max(0, counts.get(k,0)-prev_counts.get(k,0)) for k in counts.keys()|prev_counts.keys() if k.startswith('GET ') and ('/balance' in k or '/wallets/' in k)) if prev_counts else None
            prev_counts_snapshot = dict(prev_counts)
            prev_counts = counts
            rows.append({
                "run_id": run_id, "commit_sha": commit_sha, "perfil": profile, "escenario": scenario,
                "repeticion": rep, "n_obs": i, "t_inicio": t_start, "latencia_ms": f"{dt_ms:.2f}",
                "http_status": status, "clasificacion": clasif,
                "proveedores_faltantes": "|".join(missing), "valores_correctos": values_ok,
                "sim_a_presente_correcto": sim_a_ok, "stale_count": detail_value(detalle, "stale_count"),
                "intentos_provider_b_total": total_b,
                "intentos_provider_b_balance": bal_b,
                "intentos_provider_b_total_delta": delta_total,
                "intentos_provider_b_balance_delta": delta_bal,
                "intentos_b_por_endpoint_delta": json.dumps(
                    endpoint_deltas(prev_counts_snapshot, counts), ensure_ascii=False, sort_keys=True),
                "phase": "recovery", "recovery_elapsed_s": f"{(time.perf_counter()-t0):.3f}",
                 "detalle": detalle + f";recovery_elapsed_s={(time.perf_counter()-t0):.3f};token_refreshed={refreshed};attempts_b_total_delta={delta_total};attempts_b_balance_delta={delta_bal};phase=recovery;outage_t0={outage_t0};outage_t1={outage_t1};injection_at={injection_at}",
             })
            if clasif in ("completa", "completa_dato_antiguo"):
                recovered = True
                break
            time.sleep(0.25)
        if not recovered:
            rows.append({
                "run_id": run_id, "commit_sha": commit_sha, "perfil": profile, "escenario": scenario,
                "repeticion": rep, "n_obs": i + 1, "t_inicio": now_iso(), "latencia_ms": "",
                "http_status": "", "clasificacion": "parcial", "proveedores_faltantes": "sim-b",
                "valores_correctos": False, "sim_a_presente_correcto": False, "stale_count": "",
                "intentos_provider_b_total": "", "intentos_provider_b_balance": "",
                "intentos_provider_b_total_delta": "", "intentos_provider_b_balance_delta": "",
                "intentos_b_por_endpoint_delta": "{}", "phase": "recovery",
                "recovery_elapsed_s": "no recuperó en 90 s",
                "detalle": f"no recuperó en 90 s;injection_at={injection_at};phase=recovery",
            })
        return rows

    # Baseline for the first measured observation is the counter right after warmup.
    prev_counts = read_sim_b_attempts(args.sim_b_admin)[2]
    for i in range(1, n_obs + 1):
        t_start = now_iso()
        status, payload, body, dt_ms, refreshed = observe_once(args.gateway_url, token_mgr, timeout=args.request_timeout)
        total_b, bal_b, counts = read_sim_b_attempts(args.sim_b_admin)
        delta_total = sum(max(0, counts.get(k,0)-prev_counts.get(k,0)) for k in counts.keys()|prev_counts.keys()) if prev_counts else None
        delta_bal = sum(max(0, counts.get(k,0)-prev_counts.get(k,0)) for k in counts.keys()|prev_counts.keys() if k.startswith('GET ') and ('/balance' in k or '/wallets/' in k)) if prev_counts else None
        circuit_open = False
        if scenario == "E8-respuesta-incompleta" and profile == "full" and delta_bal == 0:
            snapshot = cb_snapshot(token_mgr, args.integration_actuator_url)
            breakers = (snapshot.get("circuitbreakers") or {}).get("circuitBreakers", {})
            circuit_open = breakers.get("sim-b", {}).get("state") == "OPEN"
        clasif, missing, values_ok, sim_a_ok, detalle = classify_balances(
            status, payload, scenario, balance_calls=delta_bal if delta_bal is not None else -1,
            circuit_open=circuit_open)
        if scenario == "E8-respuesta-incompleta":
            detalle += f";open_verified={circuit_open}"
        prev_counts_snapshot = dict(prev_counts)
        prev_counts = counts
        rows.append({
            "run_id": run_id, "commit_sha": commit_sha, "perfil": profile, "escenario": scenario,
            "repeticion": rep, "n_obs": i, "t_inicio": t_start, "latencia_ms": f"{dt_ms:.2f}",
            "http_status": status, "clasificacion": clasif,
            "proveedores_faltantes": "|".join(missing), "valores_correctos": values_ok,
            "sim_a_presente_correcto": sim_a_ok, "stale_count": detail_value(detalle, "stale_count"),
            "intentos_provider_b_total": total_b,
            "intentos_provider_b_balance": bal_b,
            "intentos_provider_b_total_delta": delta_total,
            "intentos_provider_b_balance_delta": delta_bal,
            "intentos_b_por_endpoint_delta": json.dumps(
                endpoint_deltas(prev_counts_snapshot, counts), ensure_ascii=False, sort_keys=True),
            "phase": "", "recovery_elapsed_s": "",
             "detalle": detalle + f";token_refreshed={refreshed};attempts_b_total_delta={delta_total};attempts_b_balance_delta={delta_bal};injection_at={injection_at}",
        })
        time.sleep(args.interval)
    return rows


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--gateway-url", default=os.environ.get("GATEWAY_URL", "http://127.0.0.1:8080"))
    p.add_argument("--keycloak-url", default=os.environ.get("KEYCLOAK_URL", "http://127.0.0.1:8180"))
    p.add_argument("--realm", default=os.environ.get("KEYCLOAK_REALM", "interwallets"))
    p.add_argument("--client-id", default=os.environ.get("KEYCLOAK_CLIENT_ID", "interwallets-web"))
    p.add_argument("--username", default=os.environ.get("KEYCLOAK_USER", "wallet.user"))
    p.add_argument("--sim-a-admin", default=os.environ.get("SIM_A_ADMIN", "http://127.0.0.1:9101"))
    p.add_argument("--sim-b-admin", default=os.environ.get("SIM_B_ADMIN", "http://127.0.0.1:9102"))
    p.add_argument("--integration-actuator-url",
                   default=os.environ.get("INTEGRATION_ACTUATOR_URL", "http://127.0.0.1:8084"))
    p.add_argument("--cb-snapshot-out", default=None,
                   help="JSON path for the authenticated circuit-breaker snapshot of this cell")
    p.add_argument("--profile", default="baseline", choices=PROFILES)
    p.add_argument("--scenario", default="E1-normal", choices=SCENARIOS)
    p.add_argument("--repetition", type=int, default=1)
    p.add_argument("--n", type=int, default=30, help="observations per repetition")
    p.add_argument("--warmup", type=int, default=5)
    p.add_argument("--interval", type=float, default=0.15, help="seconds between observations (<=10 req/s)")
    p.add_argument("--request-timeout", type=float, default=10.0)
    p.add_argument("--recovery-prime", type=int, default=10)
    p.add_argument("--run-id", default=datetime.now().strftime("%Y%m%d-%H%M%S"))
    p.add_argument("--commit-sha", default=os.environ.get("COMMIT_SHA", "unknown"))
    p.add_argument("--out", required=True, help="output CSV path")
    if any(arg.split("=", 1)[0] in ("--password", "--client-secret") for arg in sys.argv[1:]):
        p.error("Use KEYCLOAK_PASSWORD and KEYCLOAK_CLIENT_SECRET in the environment.")
    args = p.parse_args()
    args.password = os.environ.get("KEYCLOAK_PASSWORD")
    args.client_secret = os.environ.get("KEYCLOAK_CLIENT_SECRET")
    if not args.password:
        p.error("KEYCLOAK_PASSWORD is required")

    token_mgr = TokenManager(args.keycloak_url, args.realm, args.client_id, args.username, args.password, args.client_secret)
    token_mgr.refresh()
    rows = run_scenario_once(args, args.profile, args.scenario, args.repetition, args.n, token_mgr, args.run_id, args.commit_sha)
    write_csv(args.out, rows)
    if args.cb_snapshot_out:
        os.makedirs(os.path.dirname(args.cb_snapshot_out) or '.', exist_ok=True)
        snap = cb_snapshot(token_mgr, args.integration_actuator_url)
        with open(args.cb_snapshot_out, 'w', encoding='utf-8') as f:
            json.dump(snap, f, ensure_ascii=False, indent=2)
    total = len(rows)
    by = {}
    for r in rows:
        by[r["clasificacion"]] = by.get(r["clasificacion"], 0) + 1
    print(json.dumps({"out": args.out, "rows": total, "clasificacion": by}, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
