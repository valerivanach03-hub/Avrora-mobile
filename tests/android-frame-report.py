#!/usr/bin/env python3
"""Summarize Android gfxinfo; unavailable metrics must not become zeroes."""
import re
import sys
from pathlib import Path

FIELDS = (
    ("Rendered frames", r"^Total frames rendered:\s*(\d+)", ""),
    ("Janky frames", r"^Janky frames:\s*(\d+\s*\([\d.]+%\))", ""),
    ("50th percentile", r"^50th percentile:\s*(\d+(?:\.\d+)?)ms", " ms"),
    ("90th percentile", r"^90th percentile:\s*(\d+(?:\.\d+)?)ms", " ms"),
    ("95th percentile", r"^95th percentile:\s*(\d+(?:\.\d+)?)ms", " ms"),
    ("99th percentile", r"^99th percentile:\s*(\d+(?:\.\d+)?)ms", " ms"),
    ("Missed Vsync", r"^Number Missed Vsync:\s*(\d+)", ""),
)

def extract(raw):
    result = {}
    for name, pattern, suffix in FIELDS:
        match = re.search(pattern, raw, re.MULTILINE)
        result[name] = match.group(1) + suffix if match else "Unavailable"
    if result["Rendered frames"] == "0":
        for name, _, _ in FIELDS[1:]:
            result[name] = "Unavailable"
    return result

def report(before, after):
    print("\n### Performance 3.0 — local UI frame comparison\n")
    print("| Android gfxinfo metric | Previous signed APK | Candidate APK |")
    print("|---|---:|---:|")
    for name, _, _ in FIELDS:
        print(f"| {name} | {before[name]} | {after[name]} |")
    print("\nThree identical cycles of tab list and settings navigation with four home tabs.")
    print("System animations are disabled by the emulator runner. Results describe the local UI workload, not website scrolling or video FPS.")
    print("Single-run emulator timings are noisy; no speedup or physical-device performance is inferred. Functional tests gate publication; frame statistics are informational.")

def self_test():
    sample = "Total frames rendered: 80\nJanky frames: 4 (5.00%)\n50th percentile: 6ms\n95th percentile: 12ms\nNumber Missed Vsync: 3\n"
    result = extract(sample)
    assert result["Rendered frames"] == "80"
    assert result["Janky frames"] == "4 (5.00%)"
    assert result["95th percentile"] == "12 ms"
    assert result["99th percentile"] == "Unavailable"
    assert extract("Total frames rendered: 0\n50th percentile: 1ms")["50th percentile"] == "Unavailable"
    assert extract("")["Rendered frames"] == "Unavailable"
    print("Frame report parser tests passed")

if __name__ == "__main__":
    if sys.argv[1:] == ["--self-test"]:
        self_test()
    elif len(sys.argv) == 3:
        report(*(extract(Path(path).read_text(encoding="utf-8", errors="replace")) for path in sys.argv[1:]))
    else:
        raise SystemExit("use --self-test or provide two gfxinfo files")
