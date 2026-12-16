#!/usr/bin/env python3
"""Offline regression tests of the exact dependency gate used by CI."""
import importlib.util
import json
import pathlib
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("audit", pathlib.Path(__file__).with_name("audit_dependencies.py"))
audit = importlib.util.module_from_spec(spec)
spec.loader.exec_module(audit)

class GateTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.inventory = pathlib.Path(self.temp.name) / "inventory.txt"
        self.report = pathlib.Path(self.temp.name) / "report.json"
        self.inventory.write_text("AVRORA_DEP|runtime|example:app:1\nAVRORA_DEP|build|example:build:1\nAVRORA_DEP|tool|example:tool:1\n")

    def run_gate(self, affected, withdrawn=False):
        def fake_request(path, data=None):
            if path == "querybatch":
                return {"results":[{"vulns":[{"id":"GHSA-test"}]} if q["package"]["name"] == affected else {} for q in data["queries"]]}
            if path == "vulns/GHSA-test":
                return {"withdrawn":"2026-01-01"} if withdrawn else {}
            raise AssertionError(path)
        with patch.object(audit, "request", side_effect=fake_request), patch("sys.argv", ["audit", str(self.inventory), str(self.report)]):
            result = audit.main()
        return result, json.loads(self.report.read_text())

    def test_clean(self):
        result, report = self.run_gate(None)
        self.assertEqual((result, report["runtime_matches"], report["tooling_matches"]), (0,0,0))

    def test_runtime_blocks(self):
        result, report = self.run_gate("example:app")
        self.assertEqual((result, report["runtime_matches"]), (1,1))

    def test_tooling_blocks(self):
        result, report = self.run_gate("example:build")
        self.assertEqual((result, report["tooling_matches"]), (1,1))

    def test_withdrawn_does_not_block(self):
        result, report = self.run_gate("example:app", True)
        self.assertEqual((result, report["runtime_matches"]), (0,0))

    def test_partial_response_rejected(self):
        with patch.object(audit, "request", return_value={"results":[]}):
            with self.assertRaises(ValueError):
                audit.scan(audit.inventory(self.inventory))

    def test_incomplete_inventory_rejected(self):
        self.inventory.write_text("AVRORA_DEP|runtime|example:app:1\n")
        with self.assertRaises(ValueError):
            audit.inventory(self.inventory)

    def test_network_failure_blocks(self):
        with patch.object(audit, "request", side_effect=OSError("offline")), patch("sys.argv", ["audit", str(self.inventory), str(self.report)]):
            with self.assertRaises(OSError):
                audit.main()

if __name__ == "__main__":
    unittest.main()
