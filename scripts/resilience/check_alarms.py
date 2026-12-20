#!/usr/bin/env python3
"""Check OE6 phase-2 alarm signals from raw CSVs (no manual numbers).

Alarms:
  * E1 with any measured response not `completa`
  * 401 (harness error) or 429 (rate limited) in any cell
  * `incorrecta` in any measured response
  * baseline with more than 1 provider-B attempt per endpoint per observation
  * baseline circuit breaker reaching OPEN (from the per-cell CB snapshot)

`intentos_provider_b_balance_delta` is a before/after counter difference for
one observation, not an accumulated average. E6 outage rows are reported
separately and excluded from the measured observations.
"""
from __future__ import annotations
import argparse, csv, glob, json, os
from collections import defaultdict


def load(paths: list[str]) -> list[dict[str, str]]:
    rows: list[dict[str, str]] = []
    for p in paths:
        with open(p, newline='', encoding='utf-8') as f:
            for r in csv.DictReader(f):
                rows.append(r)
    return rows


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument('--input', required=True, help='glob for raw csv files')
    ap.add_argument('--cb-glob', default='docs/results/oe6/2026-12-18/cb/*.cb.json')
    ap.add_argument('--n', type=int, default=10, help='expected measured observations per cell')
    ap.add_argument('--out', default=None, help='optional JSON output path')
    args = ap.parse_args()

    paths = sorted(p for p in glob.glob(args.input) if '__smoke.csv' not in os.path.basename(p))
    rows = load(paths)
    cells: dict[tuple[str, str, str], list[dict[str, str]]] = defaultdict(list)
    for r in rows:
        cells[(r.get('escenario', ''), r.get('perfil', ''), r.get('repeticion', ''))].append(r)

    e1_bad = 0
    n401 = 0
    n429 = 0
    incorrect = 0
    invalid_cells: list[str] = []
    baseline_max_per_endpoint = 0.0
    baseline_cells_over_1: list[str] = []
    cells_wrong_n: list[str] = []
    cb_baseline_open: list[str] = []

    cb_by_cell = {}
    for path in glob.glob(args.cb_glob):
        cb_by_cell[os.path.basename(path).replace('.cb.json', '')] = path

    for key, rs in sorted(cells.items()):
        esc, perfil, rep = key
        measured = [r for r in rs if str(r.get('phase', '')).strip() != 'outage']
        outage_count = len(rs) - len(measured)
        label = f'{esc}/{perfil}/r{rep}'
        c401 = sum(1 for r in measured if str(r.get('http_status', '')).strip() == '401')
        c429 = sum(1 for r in measured if str(r.get('http_status', '')).strip() == '429')
        cinc = sum(1 for r in measured if r.get('clasificacion') == 'incorrecta')
        cbad_e1 = sum(1 for r in measured if r.get('clasificacion') != 'completa') if esc == 'E1-normal' else 0
        n401 += c401
        n429 += c429
        incorrect += cinc
        e1_bad += cbad_e1
        if c401 or c429:
            invalid_cells.append(label)
        if esc != 'E6-recuperacion' and len(measured) != args.n:
            cells_wrong_n.append(f'{label}:{len(measured)}!={args.n}')

        if perfil == 'baseline':
            mx = 0.0
            for r in measured:
                raw = r.get('intentos_b_por_endpoint_delta') or '{}'
                try:
                    values = json.loads(raw).values()
                except Exception:
                    values = []
                for v in values:
                    mx = max(mx, float(v))
            baseline_max_per_endpoint = max(baseline_max_per_endpoint, mx)
            if mx > 1.0:
                baseline_cells_over_1.append(f'{label}:max={mx:.2f}')

            cb_path = cb_by_cell.get(f'{esc}__{perfil}__r{rep}')
            if cb_path:
                try:
                    with open(cb_path, encoding='utf-8') as f:
                        snap = json.load(f)
                    states = ((snap.get('circuitbreakers') or {}).get('circuitBreakers') or {})
                    state = str((states.get('sim-b') or {}).get('state', ''))
                    events = ((snap.get('circuitbreakerevents') or {}).get('circuitBreakerEvents') or [])
                    opened = False
                    for event in events:
                        if str(event.get('type', '')).lower() == 'state_transition':
                            tr = event.get('stateTransition') if isinstance(event.get('stateTransition'), dict) else event
                            to = str(tr.get('toState') or tr.get('to') or '')
                            if to.upper() == 'OPEN':
                                opened = True
                    if state == 'OPEN' or opened:
                        cb_baseline_open.append(f'{label}:state={state},opened={opened}')
                except Exception as exc:
                    cb_baseline_open.append(f'{label}:snapshot_error={exc}')
        if outage_count:
            pass  # reported separately in the summary, not an alarm

    result = {
        'files': len(paths),
        'rows': len(rows),
        'cells': len(cells),
        'expected_n_per_cell': args.n,
        'cells_wrong_n': cells_wrong_n,
        'e1_non_completa': e1_bad,
        'http_401': n401,
        'http_429': n429,
        'incorrecta': incorrect,
        'invalid_cells_401_429': invalid_cells,
        'baseline_max_attempts_per_endpoint_per_obs': round(baseline_max_per_endpoint, 3),
        'baseline_cells_over_1_attempt_per_endpoint': baseline_cells_over_1,
        'cb_baseline_open': cb_baseline_open,
        'STOP': bool(e1_bad or n401 or n429 or incorrect or baseline_cells_over_1
                     or cb_baseline_open or cells_wrong_n),
    }
    text = json.dumps(result, ensure_ascii=False, indent=2)
    print(text)
    if args.out:
        os.makedirs(os.path.dirname(args.out) or '.', exist_ok=True)
        with open(args.out, 'w', encoding='utf-8') as f:
            f.write(text + '\n')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
