#!/usr/bin/env python3
"""Summarize OE6 raw CSVs into Markdown (no manual numbers).

429 responses are reported in their own column and never counted as provider
failures. Any cell with 429 > 0 is marked invalid. 401 responses are reported
as harness errors in their own column and also make the cell invalid.

E6 CSVs contain an outage phase (negative n_obs) plus the n post-recovery
observations. The outage phase is reported separately and never counted as
part of the n recovery observations.
"""
from __future__ import annotations
import argparse, csv, glob, json, math, os, re
from collections import defaultdict
from datetime import datetime, timezone

CLASSES = ['completa', 'completa_dato_antiguo', 'parcial', 'fallida',
           'incorrecta', 'rate_limited', 'harness_error']


def percentile(values: list[float], p: float) -> float:
    if not values:
        return float('nan')
    vs = sorted(values)
    k = (len(vs) - 1) * p
    f = math.floor(k)
    c = math.ceil(k)
    if f == c:
        return vs[int(k)]
    return vs[f] + (vs[c] - vs[f]) * (k - f)


def count_status(rows: list[dict[str, str]], status: int) -> int:
    return sum(1 for r in rows if str(r.get('http_status', '')).strip() == str(status))


def detail_value(row: dict[str, str], key: str) -> str:
    for token in str(row.get('detalle', '')).split(';'):
        if token.startswith(key + '='):
            return token[len(key) + 1:]
    return ''


def measured(rows: list[dict[str, str]]) -> list[dict[str, str]]:
    return [r for r in rows if str(r.get('phase', '')).strip() != 'outage']


def obs_check(rows: list[dict[str, str]], expected_n: int) -> str:
    got = sorted(int(r['n_obs']) for r in rows if str(r.get('n_obs', '')).lstrip('-').isdigit())
    expected = list(range(1, expected_n + 1))
    return 'OK' if got == expected else f'{len(rows)}!={expected_n}'


def validity(rows: list[dict[str, str]], expected_n: int) -> str:
    reasons = []
    n429 = count_status(rows, 429)
    n401 = count_status(rows, 401)
    if n429:
        reasons.append(f'429={n429}')
    if n401:
        reasons.append(f'401={n401}')
    if obs_check(rows, expected_n) != 'OK':
        reasons.append(f'n={obs_check(rows, expected_n)}')
    return 'NO (' + ', '.join(reasons) + ')' if reasons else 'SÍ'


def e6_validity(rows: list[dict[str, str]]) -> str:
    reasons = []
    if count_status(rows, 429):
        reasons.append(f"429={count_status(rows, 429)}")
    if count_status(rows, 401):
        reasons.append(f"401={count_status(rows, 401)}")
    if not any(r.get('clasificacion') in ('completa', 'completa_dato_antiguo') for r in rows):
        reasons.append('no recuperó en 90 s')
    return 'NO (' + ', '.join(reasons) + ')' if reasons else 'SÍ'


def pct(name: str, rows: list[dict[str, str]]) -> float:
    return 100.0 * sum(1 for r in rows if r.get('clasificacion') == name) / len(rows) if rows else 0.0


def status_pct(status: int, rows: list[dict[str, str]]) -> float:
    return 100.0 * count_status(rows, status) / len(rows) if rows else 0.0


def mean_delta(field: str, rows: list[dict[str, str]]) -> float:
    vals = [float(r[field]) for r in rows if r.get(field) not in (None, '', 'None')]
    return sum(vals) / len(vals) if vals else float('nan')


def endpoint_max(rows: list[dict[str, str]]) -> float:
    mx = 0.0
    for r in rows:
        raw = r.get('intentos_b_por_endpoint_delta') or '{}'
        try:
            values = json.loads(raw).values()
        except Exception:
            continue
        for v in values:
            mx = max(mx, float(v))
    return mx


def stale_stats(rows: list[dict[str, str]]) -> tuple[float, int]:
    vals = [int(float(r['stale_count'])) for r in rows
            if r.get('stale_count') not in (None, '', 'None')]
    return (100.0 * sum(1 for v in vals if v > 0) / len(rows) if vals else 0.0,
            max(vals) if vals else 0)


def sim_a_ok_pct(rows: list[dict[str, str]]) -> float:
    return 100.0 * sum(1 for r in rows
                       if str(r.get('sim_a_presente_correcto', '')).lower() == 'true') / len(rows) if rows else 0.0


def outage_duration_s(rows: list[dict[str, str]]) -> str:
    for r in rows:
        t0 = detail_value(r, 'outage_t0')
        t1 = detail_value(r, 'outage_t1')
        if t0 and t1:
            try:
                a = datetime.fromisoformat(t0)
                b = datetime.fromisoformat(t1)
                return f'{(b - a).total_seconds():.1f}'
            except Exception:
                pass
    return ''


def cb_transitions(path: str) -> tuple[str, str, str]:
    """Return (cb_state, transitions, http_status) from a cell CB snapshot."""
    if not os.path.exists(path):
        return '', '', 'sin snapshot'
    try:
        with open(path, encoding='utf-8') as f:
            snap = json.load(f)
    except Exception as exc:
        return '', '', f'error: {exc}'
    states = ((snap.get('circuitbreakers') or {}).get('circuitBreakers') or {})
    state = str((states.get('sim-b') or {}).get('state', ''))
    events = ((snap.get('circuitbreakerevents') or {}).get('circuitBreakerEvents') or [])
    items = []
    for event in events:
        if not isinstance(event, dict):
            continue
        when = (event.get('creationTime') or event.get('creationDate')
                or event.get('timestamp') or event.get('time') or '')
        tr = event.get('stateTransition')
        if isinstance(tr, str) and tr.strip():
            m = re.search(r'from\s+(\w+)\s+to\s+(\w+)', tr, re.IGNORECASE)
            if m:
                items.append(f'{when}:{m.group(1)}→{m.group(2)}')
            else:
                items.append(f'{when}:{tr}')
            continue
        if isinstance(tr, dict):
            src = tr.get('fromState') or tr.get('from') or tr.get('sourceState') or ''
            dst = tr.get('toState') or tr.get('to') or tr.get('targetState') or ''
            if src or dst:
                items.append(f'{when}:{src}→{dst}')
    status = f"cb={snap.get('circuitbreakers_http_status')},events={snap.get('circuitbreakerevents_http_status')}"
    return state, ' | '.join(items), status


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument('--input', required=True, help='glob for raw csv files')
    ap.add_argument('--out', required=True)
    ap.add_argument('--cb-glob', default=None, help='glob for per-cell CB JSON snapshots')
    ap.add_argument('--n', type=int, default=10, help='expected observations per cell')
    args = ap.parse_args()

    files = sorted(p for p in glob.glob(args.input) if '__smoke.csv' not in os.path.basename(p))
    rows: list[dict[str, str]] = []
    for path in files:
        with open(path, newline='', encoding='utf-8') as f:
            for r in csv.DictReader(f):
                rows.append(r)

    cells: dict[tuple[str, str, str], list[dict[str, str]]] = defaultdict(list)
    for r in rows:
        cells[(r.get('escenario', ''), r.get('perfil', ''), r.get('repeticion', ''))].append(r)

    reps: dict[tuple[str, str], set[str]] = defaultdict(set)
    for (esc, perfil, rep) in cells:
        reps[(esc, perfil)].add(rep)

    cb_files = glob.glob(args.cb_glob) if args.cb_glob else []
    cb_by_cell = {}
    for path in cb_files:
        name = os.path.basename(path).replace('.cb.json', '')
        cb_by_cell[name] = path

    lines = [
        '# Resumen OE6',
        '',
        f'Generado: {datetime.now(timezone.utc).isoformat()}',
        f'Archivos fuente: {len(files)} (CSV de humo excluidos)',
        f'Filas totales: {len(rows)}; celdas: {len(cells)}; n esperado por celda: {args.n}',
        '',
        '> 429 se reporta aparte y **no** cuenta como falla del proveedor. '
        'Cualquier celda con 429 > 0 queda marcada inválida. '
        '401 se reporta como error de harness y también invalida la celda. '
        'En E6, las observaciones de la fase de caída se reportan aparte y no cuentan para `n`.',
        '',
        '## Resultados por escenario y perfil',
        '',
        '| Escenario | Perfil | reps | n | obs | mediana ms | p95 ms | '
        + ' | '.join(f'% {c}' for c in CLASSES)
        + ' | % 429 | % 401 (harness) | % filas con stale | max stale | '
        'intentos B balance/obs (delta) | max delta por endpoint | sim-a correcto % | Válida |',
        '|---|---|---:|---:|---:|---:|---:|' + '---:|' * len(CLASSES)
        + '---:|---:|---:|---:|---:|---:|---:|---|',
    ]
    for (esc, perfil, rep) in sorted(cells):
        all_rows = cells[(esc, perfil, rep)]
        rs = measured(all_rows)
        lats = [float(r['latencia_ms']) for r in rs if r.get('latencia_ms') not in (None, '')]
        stale_pct, stale_max = stale_stats(rs)
        n_value = len(rs) if esc == 'E6-recuperacion' else args.n
        n_status = 'sondeos hasta completa' if esc == 'E6-recuperacion' else obs_check(rs, args.n)
        cell_validity = e6_validity(rs) if esc == 'E6-recuperacion' else validity(rs, args.n)
        lines.append(
            f"| {esc} | {perfil} | {len(reps[(esc, perfil)])} | {n_value} | {n_status} | "
            f"{percentile(lats, 0.5):.2f} | {percentile(lats, 0.95):.2f} | "
            + ' | '.join(f'{pct(c, rs):.2f}' for c in CLASSES)
            + f" | {status_pct(429, rs):.2f} | {status_pct(401, rs):.2f} | "
            f"{stale_pct:.2f} | {stale_max} | {mean_delta('intentos_provider_b_balance_delta', rs):.2f} | "
            f"{endpoint_max(rs):.0f} | {sim_a_ok_pct(rs):.2f} | {cell_validity} |"
        )

    lines += [
        '',
        '## Recuperación (E6)',
        '',
        '`t0` = instante en que el simulador vuelve a `down=false`. '
        'La medición es hasta la primera respuesta `completa` (o `completa_dato_antiguo` si applied).',
        '',
        '| Perfil | Rep | n | obs fase caída | duración fase caída (s) | 429 | 401 | '
        'tiempo a primera completa desde t0 (s) | obs hasta completa | Válida |',
        '|---|---|---:|---:|---:|---:|---:|---:|---:|---|',
    ]
    for (esc, perfil, rep) in sorted(cells):
        if esc != 'E6-recuperacion':
            continue
        all_rows = cells[(esc, perfil, rep)]
        rs = measured(all_rows)
        outage = [r for r in all_rows if str(r.get('phase', '')).strip() == 'outage']
        t, obs_n = '', ''
        for r in sorted(rs, key=lambda x: int(x.get('n_obs', '0') or 0)):
            if r.get('clasificacion') in ('completa', 'completa_dato_antiguo'):
                t = r.get('recovery_elapsed_s') or detail_value(r, 'recovery_elapsed_s')
                obs_n = r.get('n_obs', '')
                break
        lines.append(
            f"| {perfil} | {rep} | {len(rs)} | {len(outage)} | {outage_duration_s(rs)} | "
            f"{count_status(rs, 429)} | {count_status(rs, 401)} | {t or 'no recuperó en 90 s'} | {obs_n or '-'} | {e6_validity(rs)} |"
        )

    lines += [
        '',
        '## Circuit breaker por celda (integration-service, Actuator)',
        '',
        'Estado al final de cada celda y transiciones capturadas del buffer de eventos.',
        '',
        '| Escenario | Perfil | Rep | estado sim-b | transiciones (timestamp) | Actuator |',
        '|---|---|---:|---|---|---|',
    ]
    for (esc, perfil, rep) in sorted(cells):
        name = f'{esc}__{perfil}__r{rep}'
        state, transitions, status = cb_transitions(cb_by_cell.get(name, ''))
        lines.append(f'| {esc} | {perfil} | {rep} | {state} | {transitions} | {status} |')

    os.makedirs(os.path.dirname(args.out) or '.', exist_ok=True)
    with open(args.out, 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines) + '\n')
    print(args.out)
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
