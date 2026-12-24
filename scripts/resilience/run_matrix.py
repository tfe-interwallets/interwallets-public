#!/usr/bin/env python3
"""Run OE6 matrix (stdlib). Reproducible, resumable."""
from __future__ import annotations
import argparse, csv, json, os, subprocess, sys, time, urllib.request, urllib.error, urllib.parse
import xml.etree.ElementTree as ET
from datetime import datetime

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
COMMON = set(SCENARIOS[:6])
EXTRA = set(SCENARIOS[6:])


def cells_for_phase(phase: str):
    n = 10 if phase == "piloto" else 30
    reps_default = 1 if phase == "piloto" else 3
    cells = []
    for profile in PROFILES:
        for scenario in SCENARIOS:
            if scenario in EXTRA and profile not in ("baseline", "full"):
                continue
            reps = 5 if (phase == "final" and scenario == "E6-recuperacion") else reps_default
            for rep in range(1, reps + 1):
                cells.append({"profile": profile, "scenario": scenario, "rep": rep, "n": n})
    # Final execution is intentionally ordered by repetition: r1 all cells,
    # then r2, r3, and finally E6 r4/r5.
    return sorted(cells, key=lambda c: (c["rep"], PROFILES.index(c["profile"]), SCENARIOS.index(c["scenario"])))


def csv_path(out_dir, scenario, profile, rep, phase):
    return os.path.join(out_dir, "raw", phase, f"{scenario}__{profile}__r{rep}.csv")


def csv_complete(path, expected_rows, expected_columns=()):
    """A cell is complete only with the exact number of rows and the expected columns."""
    if not os.path.exists(path):
        return False
    try:
        with open(path, newline="", encoding="utf-8") as f:
            reader = csv.DictReader(f)
            rows = list(reader)
            header = set(reader.fieldnames or [])
        if len(rows) != expected_rows:
            return False
        return all(column in header for column in expected_columns)
    except Exception:
        return False


def run(cmd, **kw):
    print("+", cmd[0], flush=True)
    r = subprocess.run(cmd, text=True, capture_output=True, **kw)
    if r.returncode != 0:
        raise RuntimeError(f"command failed ({r.returncode}): {cmd[0]}")
    return r


def http_ok(url, timeout=5):
    try:
        req = urllib.request.Request(url)
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            return 200 <= resp.status < 300
    except Exception:
        return False


def wait_healthy(name, url, timeout_s=180):
    deadline = time.time() + timeout_s
    while time.time() < deadline:
        if http_ok(url):
            print(f"healthy: {name} {url}")
            return
        time.sleep(3)
    raise RuntimeError(f"timeout waiting for {name} {url}")


def eureka_app_up(app_name):
    """True when at least one instance of the Eureka app is UP."""
    url = f"http://127.0.0.1:8761/eureka/apps/{app_name}"
    try:
        with urllib.request.urlopen(url, timeout=5) as resp:
            body = resp.read()
        root = ET.fromstring(body)
        for inst in root.iter('instance'):
            if (inst.findtext('status') or '').upper() == 'UP':
                return True
    except Exception:
        pass
    return False


def wait_eureka_up(app_name, timeout_s=180):
    deadline = time.time() + timeout_s
    while time.time() < deadline:
        if eureka_app_up(app_name):
            print(f"eureka UP: {app_name}")
            return
        time.sleep(3)
    raise RuntimeError(f"timeout waiting for Eureka app UP: {app_name}")


def gateway_probe_ready(args, timeout_s=180):
    """Functional readiness: one gateway query must see both simulators as ok.

    Health checks and Eureka status are not enough: Spring Cloud LoadBalancer
    caches stale service instances after integration-service/gateway restarts.
    """
    token_url = f"{args.keycloak_url.rstrip('/')}/realms/{args.realm}/protocol/openid-connect/token"
    form = {
        "grant_type": "password", "client_id": args.client_id,
        "username": args.username, "password": args.password, "scope": "openid",
    }
    if args.client_secret:
        form["client_secret"] = args.client_secret
    data = urllib.parse.urlencode(form).encode()
    req = urllib.request.Request(token_url, data=data, method="POST",
                                 headers={"Content-Type": "application/x-www-form-urlencoded"})
    with urllib.request.urlopen(req, timeout=15) as resp:
        token = str(json.loads(resp.read().decode("utf-8"))["access_token"])

    url = args.gateway_url.rstrip("/") + "/api/queries/balances"
    deadline = time.time() + timeout_s
    last = ""
    while time.time() < deadline:
        try:
            req = urllib.request.Request(url, headers={"Authorization": "Bearer " + token})
            with urllib.request.urlopen(req, timeout=10) as resp:
                status = resp.status
                payload = json.loads(resp.read().decode("utf-8", errors="replace"))
        except urllib.error.HTTPError as exc:
            status = exc.code
            payload = None
        except Exception as exc:
            status = 0
            payload = None
            last = str(exc)
        providers = {}
        if isinstance(payload, dict):
            for p in payload.get("providers") or []:
                if isinstance(p, dict):
                    providers[p.get("providerId")] = p.get("status")
        if status == 200 and providers.get("sim-a") == "ok" and providers.get("sim-b") == "ok":
            print("gateway probe OK: sim-a=ok sim-b=ok")
            return
        last = f"status={status},providers={providers}"
        time.sleep(3)
    raise RuntimeError(f"gateway not ready for measurement: {last}")


def wait_tcp_health_sim(admin_url, timeout_s=120):
    # sim admin responds on GET /sim-admin
    deadline = time.time() + timeout_s
    url = admin_url.rstrip("/") + "/sim-admin"
    while time.time() < deadline:
        try:
            req = urllib.request.Request(url)
            with urllib.request.urlopen(req, timeout=5) as resp:
                if resp.status == 200:
                    print(f"healthy: {url}")
                    return
        except Exception:
            pass
        time.sleep(3)
    raise RuntimeError(f"timeout waiting for sim admin {url}")


def compose_base():
    return ["docker", "compose", "-f", "scripts/resilience/compose.resilience.yml"]


def recreate_for_profile(profile, env):
    e = env.copy(); e["INTEGRATION_PROFILE"] = profile
    # recreate integration-service (profile) and gateway (clean CB/rate state) before each profile block/cell as needed
    run(compose_base() + ["up", "-d", "--build", "--force-recreate", "integration-service"], env=e)
    run(compose_base() + ["up", "-d", "--force-recreate", "api-gateway"], env=e)


def restart_services(env):
    e = env.copy()
    run(compose_base() + ["restart", "integration-service", "api-gateway"], env=e)


def reset_sims(sim_a_admin, sim_b_admin):
    for base in [sim_a_admin, sim_b_admin]:
        url = base.rstrip("/") + "/sim-admin?resetData=true"
        req = urllib.request.Request(url, data=b"{}", method="POST",
                                     headers={"Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=15) as resp:
            body = resp.read().decode("utf-8", errors="replace")
            print(f"reset {base}: {resp.status} {body[:200]}")


def log_line(path, msg):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "a", encoding="utf-8") as f:
        f.write(msg.rstrip() + "\n")
    print(msg, flush=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--phase", choices=["piloto", "final"], required=True)
    ap.add_argument("--only", default=None, help="comma-separated profile/scenario filters")
    ap.add_argument("--deadline-utc", default=None, help="hard stop ISO-8601 UTC deadline")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--out-dir", default="docs/results/oe6/2026-12-18")
    ap.add_argument("--commit-sha", default=os.environ.get("COMMIT_SHA", "unknown"))
    ap.add_argument("--gateway-url", default="http://127.0.0.1:8080")
    ap.add_argument("--gateway-actuator-url", default="http://127.0.0.1:8081")
    ap.add_argument("--keycloak-url", default="http://127.0.0.1:8180")
    ap.add_argument("--realm", default="interwallets")
    ap.add_argument("--client-id", default=os.environ.get("KEYCLOAK_CLIENT_ID", "interwallets-eval"))
    ap.add_argument("--username", default=os.environ.get("KEYCLOAK_USER", "wallet.user"))
    ap.add_argument("--sim-a-admin", default="http://127.0.0.1:9101")
    ap.add_argument("--sim-b-admin", default="http://127.0.0.1:9102")
    ap.add_argument("--integration-actuator-url", default="http://127.0.0.1:8084")
    ap.add_argument("--recovery-prime", type=int, default=10)
    ap.add_argument("--interval", type=float, default=0.15)
    ap.add_argument("--request-timeout", type=float, default=10.0)
    ap.add_argument("--warmup", type=int, default=5)
    if any(arg.split("=", 1)[0] in ("--password", "--client-secret") for arg in sys.argv[1:]):
        ap.error("Use KEYCLOAK_PASSWORD and KEYCLOAK_CLIENT_SECRET in the environment.")
    args = ap.parse_args()
    args.password = os.environ.get("KEYCLOAK_PASSWORD")
    args.client_secret = os.environ.get("KEYCLOAK_CLIENT_SECRET")
    if not args.password and not args.dry_run:
        ap.error("KEYCLOAK_PASSWORD is required")

    cells = cells_for_phase(args.phase)
    if args.only:
        filters = [x.strip() for x in args.only.split(",") if x.strip()]
        cells = [c for c in cells if any(
            filt == c["profile"] or filt == c["scenario"]
            or filt == f"{c['profile']}/{c['scenario']}"
            or filt == f"{c['scenario']}/{c['profile']}"
            for filt in filters)]
    # estimate
    est_s = 0
    for c in cells:
        per_obs = args.interval + (2.5 if c["scenario"] in ("E2-lento-1500",) else 3.6 if c["scenario"]=="E3-lento-2500" else 0.5)
        if c["scenario"] == "E6-recuperacion":
            per_obs = 0.35
        est_s += (args.warmup * 0.5) + (c["n"] * per_obs) + 40
    print(f"phase={args.phase} cells={len(cells)} estimated_minutes={est_s/60:.1f}")
    for c in cells:
        p = csv_path(args.out_dir, c["scenario"], c["profile"], c["rep"], args.phase)
        done = c["scenario"] != "E6-recuperacion" and csv_complete(p, expected_rows(c, args.recovery_prime), EXPECTED_COLUMNS)
        reps = 1 if args.phase == "piloto" else (5 if c["scenario"] == "E6-recuperacion" else 3)
        print(f"{'SKIP' if done else 'RUN '} {c['profile']:8} {c['scenario']:<24} r{c['rep']}/{reps} "
              f"n={c['n']} -> {p}")
    if args.dry_run:
        return 0

    env = os.environ.copy()
    env.pop("KEYCLOAK_PASSWORD", None)
    env.pop("KEYCLOAK_CLIENT_SECRET", None)
    env["GATEWAY_RATE_REPLENISH"] = "50"
    env["GATEWAY_RATE_BURST"] = "100"

    log_path = os.path.join(args.out_dir, "matrix.log")
    current_profile = None
    deadline = None
    if args.deadline_utc:
        deadline = datetime.fromisoformat(args.deadline_utc.replace("Z", "+00:00")).timestamp()
    for idx, c in enumerate(cells, 1):
        if deadline is not None and time.time() >= deadline:
            log_line(log_path, f"{now_iso()} HARD_STOP deadline={args.deadline_utc}")
            print(f"HARD STOP at {now_iso()} deadline={args.deadline_utc}", flush=True)
            break
        out = csv_path(args.out_dir, c["scenario"], c["profile"], c["rep"], args.phase)
        if c["scenario"] != "E6-recuperacion" and csv_complete(out, expected_rows(c, args.recovery_prime), EXPECTED_COLUMNS):
            log_line(log_path, f"{now_iso()} SKIP {idx}/{len(cells)} {c['profile']} {c['scenario']} r{c['rep']}")
            continue
        if c["profile"] != current_profile:
            env["INTEGRATION_PROFILE"] = c["profile"]
            log_line(log_path, f"{now_iso()} PROFILE_SWITCH {c['profile']}")
            recreate_for_profile(c["profile"], env)
            current_profile = c["profile"]
        else:
            # clean state per cell
            restart_services(env)
        # wait healthy
        wait_healthy("gateway", args.gateway_actuator_url + "/actuator/health", 180)
        wait_healthy("query", "http://127.0.0.1:8085/actuator/health", 180)
        wait_healthy("integration", "http://127.0.0.1:8084/actuator/health", 180)
        wait_healthy("consent", "http://127.0.0.1:8082/actuator/health", 180)
        wait_eureka_up("QUERY-SERVICE", 180)
        wait_eureka_up("INTEGRATION-SERVICE", 180)
        wait_eureka_up("API-GATEWAY", 180)
        wait_tcp_health_sim(args.sim_a_admin, 120)
        wait_tcp_health_sim(args.sim_b_admin, 120)
        reset_sims(args.sim_a_admin, args.sim_b_admin)
        gateway_probe_ready(args, 180)
        time.sleep(1)
        cmd = [sys.executable, "scripts/resilience/run_resilience.py",
               "--gateway-url", args.gateway_url,
               "--keycloak-url", args.keycloak_url,
               "--realm", args.realm,
               "--client-id", args.client_id,
               "--username", args.username,
               "--sim-a-admin", args.sim_a_admin,
               "--sim-b-admin", args.sim_b_admin,
               "--profile", c["profile"],
               "--scenario", c["scenario"],
               "--repetition", str(c["rep"]),
               "--n", str(c["n"]),
               "--warmup", str(args.warmup),
               "--interval", str(args.interval),
               "--request-timeout", str(args.request_timeout),
               "--recovery-prime", str(args.recovery_prime),
               "--integration-actuator-url", args.integration_actuator_url,
               "--cb-snapshot-out", cb_snapshot_path(args.out_dir, c["scenario"], c["profile"], c["rep"]),
               "--commit-sha", args.commit_sha,
               "--out", out]
        t0 = time.time()
        log_line(log_path, f"{now_iso()} START {idx}/{len(cells)} {c['profile']} {c['scenario']} r{c['rep']}")
        try:
            run(cmd, env=os.environ.copy())
        except Exception as e:
            log_line(log_path, f"{now_iso()} ERROR {idx}/{len(cells)} {c['profile']} {c['scenario']} r{c['rep']} {e}")
            raise
        dt = time.time() - t0
        log_line(log_path, f"{now_iso()} END   {idx}/{len(cells)} {c['profile']} {c['scenario']} r{c['rep']} "
                           f"n={c['n']} duration_s={dt:.1f}")
        if args.phase == "final":
            capture_docker_stats(args.out_dir, "docker-stats-final.txt")
    if args.phase == "final":
        capture_docker_stats(args.out_dir, "docker-stats-post-final.txt")
    print("MATRIX DONE")
    return 0


EXPECTED_COLUMNS = (
    "stale_count", "intentos_provider_b_total_delta", "intentos_provider_b_balance_delta",
    "intentos_b_por_endpoint_delta", "phase", "recovery_elapsed_s",
)


def expected_rows(cell, recovery_prime):
    """E6 CSVs include the outage phase in addition to the n recovery observations."""
    if cell["scenario"] == "E6-recuperacion":
        return cell["n"] + max(5, recovery_prime)
    return cell["n"]


def cb_snapshot_path(out_dir, scenario, profile, rep):
    return os.path.join(out_dir, "cb", f"{scenario}__{profile}__r{rep}.cb.json")


def capture_docker_stats(out_dir, filename):
    path = os.path.join(out_dir, filename)
    with open(path, "a", encoding="utf-8") as f:
        f.write(f"# {now_iso()}\n")
        try:
            r = subprocess.run(["docker", "stats", "--no-stream"], text=True,
                               capture_output=True, timeout=60)
            f.write(r.stdout + "\n")
            if r.returncode != 0:
                f.write(f"# docker stats exit={r.returncode} {r.stderr[:500]}\n")
        except Exception as exc:
            f.write(f"# docker stats error={exc}\n")


def now_iso():
    return datetime.utcnow().isoformat() + "Z"

if __name__ == "__main__":
    raise SystemExit(main())
