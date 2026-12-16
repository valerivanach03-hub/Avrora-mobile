#!/usr/bin/env python3
"""Guard the Quick Access read/write path against a storage mismatch."""
from pathlib import Path

source = (Path(__file__).resolve().parents[2] / "app/src/main/java/com/avrora/mobile/QuickAccess.java").read_text(encoding="utf-8")
assert "QuickAccessData.read(a.prefs.getString(KEY,null),a.prefs.contains(KEY))" in source, "QuickAccess must read its SharedPreferences key"
assert "a.items(KEY)" not in source, "QuickAccess must not read its list from JournalVault"
assert "QuickAccessData.write(links)" in source, "QuickAccess must use the tested serializer"
assert '.putString(KEY,QuickAccessData.write(links))' in source, "QuickAccess must persist the same data it reads"
print("Quick-access storage wiring verified")
