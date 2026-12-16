#!/usr/bin/env python3
"""Check that the release still obfuscates implementation classes."""
import pathlib
import re
import sys

mapping = pathlib.Path(sys.argv[1]).read_text(encoding="utf-8")
rows = re.findall(r"^(com\.avrora\.mobile\.[^ ]+) -> ([^:]+):$", mapping, re.M)
if not rows:
    raise SystemExit("Missing Avrora class mapping")
manifest_classes = {"com.avrora.mobile.MainActivity", "com.avrora.mobile.PrivateActivity",
                    "com.avrora.mobile.UpdateFileProvider"}
internal = [(a, b) for a, b in rows if a not in manifest_classes]
if not internal:
    raise SystemExit("Missing internal class mapping")
removed = sum(b.startswith("R8$$REMOVED$$CLASS$$") for a, b in internal)
renamed = sum(a != b and not b.startswith("R8$$REMOVED$$CLASS$$") for a, b in internal)
if renamed + removed < len(internal) * 0.90:
    raise SystemExit("Internal class obfuscation regression")
updater = dict(internal).get("com.avrora.mobile.AvroraUpdater")
if updater is None or updater == "com.avrora.mobile.AvroraUpdater":
    raise SystemExit("Updater mapping is missing or not obfuscated")
print(f"R8 audit: {renamed} renamed, {removed} removed, {len(internal)-renamed-removed} unchanged internal mapped classes")
