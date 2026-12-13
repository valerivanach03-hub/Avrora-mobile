import base64
import json
import os
import pathlib
import re
import subprocess
import tempfile

EXPECTED_CERT = "90edea0cb6067e8e527d40dd5c4969c6ec2810c0bb57bb4a2de632dd6612ab29"
tools = pathlib.Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
source = pathlib.Path("app/build/outputs/apk/release/app-release-unsigned.apk")
version = re.search(r"versionName\s+['\"]([0-9.]+)['\"]", pathlib.Path("app/build.gradle").read_text()).group(1)
target = pathlib.Path(f"Avrora-Mobile-{version}.apk")
secret = json.loads(os.environ.pop("AVRORA_SIGNING_SECRET"))
with tempfile.TemporaryDirectory() as temp:
    temp = pathlib.Path(temp)
    key = temp / "avrora.p12"
    key.write_bytes(base64.b64decode(secret["keystore"], validate=True))
    key.chmod(0o600)
    env = dict(os.environ, AVRORA_KEY_PASSWORD=secret["password"])
    aligned = temp / "aligned.apk"
    subprocess.run([str(tools / "zipalign"), "-P", "16", "-f", "4", str(source), str(aligned)], check=True)
    subprocess.run([str(tools / "apksigner"), "sign", "--ks", str(key), "--ks-type", "PKCS12", "--ks-key-alias", "avrora", "--ks-pass", "env:AVRORA_KEY_PASSWORD", "--key-pass", "env:AVRORA_KEY_PASSWORD", "--out", str(target), str(aligned)], check=True, env=env)
    verified = subprocess.check_output([str(tools / "apksigner"), "verify", "--print-certs", str(target)], text=True)
    digest = re.search(r"certificate SHA-256 digest:\s*([0-9a-fA-F]+)", verified)
    if not digest or digest.group(1).lower() != EXPECTED_CERT:
        target.unlink(missing_ok=True)
        raise SystemExit("Signing certificate mismatch; refusing to publish APK")
    print("APK signature verified; permanent certificate matches.")
