#!/usr/bin/env python3
"""Audit exact resolved Maven versions using OSV. No credentials sent to OSV."""
import argparse
import json
import pathlib
import re
import sys
import urllib.request
from urllib.parse import quote

def request(path, data=None):
    url = "https://api.osv.dev/v1/" + path
    req = urllib.request.Request(url, data=None if data is None else json.dumps(data).encode(),
                                 headers={"Content-Type": "application/json", "User-Agent": "Avrora-dependency-audit"})
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.load(resp)

def inventory(path):
    rows = set()
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.startswith("AVRORA_DEP|"):
            _, scope, gav = line.split("|")
            group, name, version = gav.split(":", 2)
            if scope not in {"runtime", "build", "tool"} or not all((group, name, version)):
                raise ValueError("Invalid resolved component")
            rows.add((scope, group + ":" + name, version))
    if not any(scope == "runtime" for scope, _, _ in rows) or not any(scope == "build" for scope, _, _ in rows) or not any(scope == "tool" for scope, _, _ in rows):
        raise ValueError("Incomplete dependency inventory")
    return sorted(rows)

def scan(rows):
    results = []
    for i in range(0, len(rows), 80):
        batch = rows[i:i+80]
        queries = [{"package":{"ecosystem":"Maven","name":name},"version":version} for _,name,version in batch]
        answers = request("querybatch", {"queries": queries})["results"]
        if len(answers) != len(batch):
            raise ValueError("Incomplete OSV response")
        for row, query, answer in zip(batch, queries, answers):
            ids = {v["id"] for v in answer.get("vulns", [])}
            token = answer.get("next_page_token")
            seen = set()
            while token:
                if token in seen or len(seen) >= 20:
                    raise ValueError("OSV pagination incomplete")
                seen.add(token)
                page = request("query", {**query, "page_token": token})
                ids.update(v["id"] for v in page.get("vulns", []))
                token = page.get("next_page_token")
            results.append((row, sorted(ids)))
    return results

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("inventory", type=pathlib.Path)
    parser.add_argument("report", type=pathlib.Path)
    args = parser.parse_args()
    rows = inventory(args.inventory)
    findings = scan(rows)
    details = {}
    report = []
    for (scope, name, version), ids in findings:
        active = []
        for vid in ids:
            if vid not in details:
                details[vid] = request("vulns/" + quote(vid, safe=""))
            if not details[vid].get("withdrawn"):
                active.append(vid)
        report.append({"scope": scope, "package": name, "version": version, "advisories": active})
    runtime = sum(len(x["advisories"]) for x in report if x["scope"] == "runtime")
    tooling = sum(len(x["advisories"]) for x in report if x["scope"] != "runtime")
    args.report.write_text(json.dumps({"components": report, "runtime_matches": runtime, "tooling_matches": tooling}, indent=2) + "\n", encoding="utf-8")
    print(f"OSV: {len(rows)} scoped components; runtime matches={runtime}; tooling matches={tooling}")
    for x in report:
        if x["advisories"]:
            print(x["scope"], x["package"], x["version"], ", ".join(x["advisories"]))
    # Fail on known runtime findings or tooling findings; review and remediate before release.
    return 1 if runtime or tooling else 0

if __name__ == "__main__":
    sys.exit(main())
