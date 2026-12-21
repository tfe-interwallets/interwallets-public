"""Check the recorded stage 4 evidence offline. Run with the series folder as argument."""
import csv
import json
import statistics
import sys
from collections import Counter
from pathlib import Path

from run_resilience import classify_balances


def rows(root, filename):
    with (root / filename).open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream))


def summary(values):
    return statistics.median(values), statistics.quantiles(values, n=100, method="inclusive")[94]


def verify(root):
    profiles = ("baseline", "retry", "cb", "full")
    scenarios = {"E1": "normal", "E5": "caida-sostenida", "E7": "datos-desactualizados", "E8": "respuesta-incompleta"}
    samples = rows(root, "regression.csv")
    assert len(samples) == len({r["correlation"] for r in samples}) == 48
    for profile in profiles:
        cells = [r for r in samples if r["profile"] == profile]
        expected = {"E1": 10, "E5": 1}
        if profile in ("baseline", "full"):
            expected.update(E7=1, E8=1)
        assert Counter(r["scenario"] for r in cells) == expected
        for scenario in expected:
            payload = json.loads((root / f"{profile}-{scenario}.json").read_text(encoding="utf8"))
            category, _, _, valid_a, _ = classify_balances(200, payload, scenario + "-" + scenarios[scenario])
            assert valid_a and category == ("completa" if scenario == "E1" else "parcial")
            for row in cells:
                if row["scenario"] == scenario:
                    assert row["result"] == category
                    assert row["reason"] == ("incomplete_response" if scenario == "E8" else "")
        print(profile, summary([float(r["ms"]) for r in cells if r["scenario"] == "E1"]))

    requests = [json.loads(line) for line in (root / "requests.jsonl").read_text().splitlines()]
    spans = rows(root, "spans.csv")
    assert len(requests) == len({r["trace"] for r in requests}) == 8
    assert {(r["profile"], r["scenario"]) for r in requests} == {(p, n) for p in profiles for n in (1, 5)}
    assert len(spans) == len({r["span"] for r in spans}) == 184
    for req in requests:
        group = [r for r in spans if r["trace"] == req["trace"]]
        services = Counter(r["service"] for r in group)
        assert set(services) == {"api-gateway", "query-service", "integration-service", "consent-service", "sim-a", "sim-b"}
        assert services["sim-a"] == 2
        assert services["sim-b"] == (6 if req["scenario"] == 5 and req["profile"] in ("retry", "full") else 2)
        assert req["result"] == ("completa" if req["scenario"] == 1 else "parcial")
        assert all(r["profile"] == req["profile"] and int(r["scenario"]) == req["scenario"] for r in group)
    transfers = json.loads((root / "transfers.json").read_text())
    assert [r["sample"] for r in transfers] == list(range(1, 7))
    assert all(r["durationMs"] > 0 for r in transfers)
    print("Transfers", summary([r["durationMs"] for r in transfers]))


if __name__ == "__main__":
    if not __debug__:
        raise SystemExit("Run without -O to enable checks")
    verify(Path(sys.argv[1]))
