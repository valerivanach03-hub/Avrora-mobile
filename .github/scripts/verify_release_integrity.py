#!/usr/bin/env python3
"""Verify production APK before distribution; optionally exercise tamper rejection."""
import argparse
import hashlib
import os
import pathlib
import re
import subprocess
import tempfile
import zipfile

CERT = "90edea0cb6067e8e527d40dd5c4969c6ec2810c0bb57bb4a2de632dd6612ab29"

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=pathlib.Path)
    parser.add_argument("--test-tamper", action="store_true")
    args = parser.parse_args()
    sdk = pathlib.Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
    verifier = [str(sdk / "apksigner"), "verify", "--verbose", "--print-certs"]
    report = subprocess.check_output(verifier + [str(args.apk)], text=True)
    digests = re.findall(r"^Signer #[0-9]+ certificate SHA-256 digest:\s*([0-9a-fA-F]+)\s*$", report, re.M)
    if [d.lower() for d in digests] != [CERT]:
        raise SystemExit("Expected exactly one official Avrora signer")
    if not re.search(r"^Verified using v2 scheme .*: true\s*$", report, re.M):
        raise SystemExit("APK Signature Scheme v2 verification required")
    badging = subprocess.check_output([str(sdk / "aapt"), "dump", "badging", str(args.apk)], text=True)
    if "package: name='com.avrora.mobile'" not in badging or "application-debuggable" in badging:
        raise SystemExit("Unexpected package or debuggable build")
    if args.test_tamper:
        with tempfile.TemporaryDirectory() as tmp:
            changed = pathlib.Path(tmp) / "tampered-test.apk"
            data = bytearray(args.apk.read_bytes())
            with zipfile.ZipFile(args.apk) as archive:
                entry = archive.getinfo("classes.dex")
                offset = entry.header_offset
                name_len = int.from_bytes(data[offset+26:offset+28], "little")
                extra_len = int.from_bytes(data[offset+28:offset+30], "little")
                start = offset + 30 + name_len + extra_len
                if entry.compress_size < 1:
                    raise SystemExit("Missing DEX payload")
                data[start + entry.compress_size // 2] ^= 1
            changed.write_bytes(data)
            result = subprocess.run(verifier + [str(changed)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            if result.returncode == 0:
                raise SystemExit("Tampered APK incorrectly verified")
        print("Negative test: modified APK rejected")
    print("Official signer, v2 integrity, package and non-debuggable release verified")
    print("SHA-256:", hashlib.sha256(args.apk.read_bytes()).hexdigest())

if __name__ == "__main__":
    main()
