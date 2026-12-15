#!/usr/bin/env python3
"""Ensure every new release carries its own description and historical archive."""
import json
import pathlib
import re

root = pathlib.Path(__file__).resolve().parents[1]
assets = root / "app/src/main/assets"
gradle = (root / "app/build.gradle").read_text(encoding="utf-8")
version = re.search(r"versionName\s+'([0-9]+\.[0-9]+\.[0-9]+)'", gradle).group(1)
notes = (assets / "release_notes.txt").read_text(encoding="utf-8").strip()
archive = assets / "release_history.json"
assert archive.stat().st_size <= 1024 * 1024, "Release archive exceeds app limit"
history = json.loads(archive.read_text(encoding="utf-8"))
assert isinstance(history, list) and history, "Empty release history"
seen = set()
previous = None
for entry in history:
    assert isinstance(entry, dict)
    v = entry["version"]
    assert re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", v), f"Invalid version {v}"
    numeric = tuple(map(int, v.split(".")))
    assert v not in seen and (previous is None or numeric > previous), "Duplicate or unordered version"
    seen.add(v)
    previous = numeric
    assert isinstance(entry["title"], str) and 0 < len(entry["title"].strip()) <= 120
    assert isinstance(entry["notes"], str) and 0 < len(entry["notes"].strip()) <= 6000
    assert entry["kind"] in {"release", "reconstructed", "candidate"}
assert {f"1.0.{i}" for i in range(1, 17)} <= seen, "Earlier version history missing"
assert history[-1]["version"] == version, "Append new release to history before building"
assert history[-1]["kind"] == "release", "Current version must have release notes"
assert notes.startswith(f"Avrora Mobile {version} — "), "Release notes must match app version"
assert history[-1]["notes"].strip() == notes, "Current description differs between release and history"
print(f"Release history verified: {len(history)} versions; latest {version}")
