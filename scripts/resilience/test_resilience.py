import io
import json
import os
import sys
import tempfile
import unittest
from contextlib import redirect_stdout, redirect_stderr, ExitStack
from pathlib import Path
from unittest.mock import patch

import run_matrix as matrix
import run_resilience as runner


class ResilienceTests(unittest.TestCase):
    def setUp(self):
        sample = Path(__file__).resolve().parents[2] / "docs/results/oe6/2026-12-18/e7-sample-response.json"
        self.snapshot = json.loads(sample.read_text(encoding="utf-8-sig"))

    def classify(self):
        return runner.classify_balances(200, self.snapshot, "E7-datos-desactualizados")[0]

    def test_e8_requires_a_specific_reason_and_null_amounts(self):
        sample = Path(__file__).resolve().parents[2] / "docs/results/oe6/2026-12-20-extra-ae9feb6/incomplete.json"
        data = json.loads(sample.read_text(encoding="utf-8"))
        scenario = "E8-respuesta-incompleta"
        def classify(calls, opened=False):
            return runner.classify_balances(200, data, scenario, balance_calls=calls, circuit_open=opened)[0]

        self.assertEqual("incorrecta", classify(2))
        self.assertEqual("incorrecta", classify(0, True))
        provider = next(p for p in data["providers"] if p["providerId"] == "sim-b")
        provider["reason"] = "incomplete_response"
        self.assertEqual("parcial", classify(2))
        self.assertEqual("incorrecta", classify(0, True))
        self.assertEqual("incorrecta", classify(1))
        provider["reason"] = "circuit_open"
        self.assertEqual("incorrecta", classify(0))
        self.assertEqual("incorrecta", classify(None, True))
        self.assertEqual("incorrecta", classify(2, True))
        self.assertEqual("parcial", classify(0, True))
        provider["accounts"][0]["cents"] = 0
        self.assertEqual("incorrecta", classify(0, True))
        provider["reason"] = "incomplete_response"
        self.assertEqual("incorrecta", classify(2))

    def test_historical_totals_including_stale_accounts_are_incorrect(self):
        self.assertEqual("incorrecta", self.classify())

    def test_e7_requires_current_totals_and_preserved_stale_accounts(self):
        self.snapshot["totals"] = [t for t in self.snapshot["totals"] if t["balanceType"] == "AVAILABLE"]
        self.assertEqual("parcial", self.classify())
        self.snapshot["providers"][1]["accounts"][0]["stale"] = False
        self.assertEqual("incorrecta", self.classify())

    def test_e7_rejects_a_wrong_current_amount_or_missing_total(self):
        self.snapshot["totals"] = [t for t in self.snapshot["totals"] if t["balanceType"] == "AVAILABLE"]
        self.snapshot["totals"][0]["cents"] += 1
        self.assertEqual("incorrecta", self.classify())
        self.snapshot["totals"].clear()
        self.assertEqual("incorrecta", self.classify())

    def test_token_failure_does_not_echo_response(self):
        with patch.object(runner, "http_json", return_value=(400, None, "synthetic-private-value")):
            with self.assertRaisesRegex(RuntimeError, "^token request failed status=400$"):
                runner.get_token_response("http://localhost", "realm", "client", "user", "dummy", None)

    def test_rejected_legacy_arguments_do_not_echo_values(self):
        for module in [matrix, runner]:
            error = io.StringIO()
            with patch.object(sys, "argv", ["test", "--password", "synthetic-private-value"]):
                with redirect_stderr(error), self.assertRaises(SystemExit):
                    module.main()
            self.assertNotIn("synthetic-private-value", error.getvalue())

    def test_failed_cell_keeps_credentials_out_of_commands_and_logs(self):
        secrets = {"KEYCLOAK_PASSWORD": "synthetic-password", "KEYCLOAK_CLIENT_SECRET": "synthetic-secret"}
        output = io.StringIO()
        with tempfile.TemporaryDirectory() as folder, ExitStack() as stack:
            stack.enter_context(patch.dict(os.environ, secrets))
            stack.enter_context(patch.object(sys, "argv", ["test", "--phase", "piloto",
                "--only", "baseline/E1-normal", "--out-dir", folder]))
            for name in ("wait_healthy", "wait_eureka_up", "wait_tcp_health_sim", "reset_sims", "gateway_probe_ready"):
                stack.enter_context(patch.object(matrix, name))
            stack.enter_context(patch.object(matrix.time, "sleep"))
            def simulate(cmd, **kwargs):
                for value in secrets.values():
                    self.assertNotIn(value, " ".join(cmd))
                if cmd[0] == "docker":
                    self.assertTrue(secrets.keys().isdisjoint(kwargs["env"]))
                    return matrix.subprocess.CompletedProcess(cmd, 0, "", "")
                for key, value in secrets.items():
                    self.assertEqual(value, kwargs["env"][key])
                return matrix.subprocess.CompletedProcess(cmd, 1, secrets["KEYCLOAK_PASSWORD"],
                                                          secrets["KEYCLOAK_CLIENT_SECRET"])

            stack.enter_context(patch.object(matrix.subprocess, "run", side_effect=simulate))
            with redirect_stdout(output), redirect_stderr(output), self.assertRaises(RuntimeError) as error:
                matrix.main()
            log = Path(folder, "matrix.log").read_text(encoding="utf-8")
            self.assertIn("ERROR", log)
            for value in secrets.values():
                self.assertNotIn(value, output.getvalue() + log + str(error.exception))
