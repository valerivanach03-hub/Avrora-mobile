#!/usr/bin/env bash
set -euo pipefail
PACKAGE=com.avrora.mobile
ACTIVITY="$PACKAGE/.MainActivity"
APK="$(find . -maxdepth 1 -name 'Avrora-Mobile-*.apk' -print -quit)"
test -f "$APK"
adb wait-for-device
adb shell input keyevent 82
adb logcat -c
mkdir -p build-smoke
check_alive() {
  sleep 5
  adb shell pidof "$PACKAGE" | grep -Eq '[0-9]+'
  adb logcat -b crash -d > build-smoke/crash.log
  if grep -Fq "Process: $PACKAGE," build-smoke/crash.log; then
    cat build-smoke/crash.log
    return 1
  fi
}
start_app() {
  local label="$1"
  adb shell am start -W -n "$ACTIVITY" | tee "build-smoke/$label.txt"
  grep -Eq '^Status: ok' "build-smoke/$label.txt"
  check_alive
}
benchmark_ui() {
  local label="$1"
  # Both runs use the same local tab/menu workload and emulator settings.
  adb shell dumpsys gfxinfo "$PACKAGE" reset > /dev/null
  python3 tests/android-tabs-smoke.py benchmark
  adb shell dumpsys gfxinfo "$PACKAGE" > "build-smoke/gfx-$label.txt"
}
adb install "$APK"
adb shell am force-stop "$PACKAGE"
start_app cold-start
adb shell input keyevent KEYCODE_HOME
sleep 2
start_app resume
adb shell am force-stop "$PACKAGE"
start_app process-restart
adb shell am force-stop "$PACKAGE"
adb install -r "$APK"
start_app reinstall
adb shell dumpsys meminfo "$PACKAGE" > build-smoke/memory.txt
# Exercise repeated pause/resume transitions and retain comparable diagnostics.
for cycle in 1 2 3 4; do
  adb shell input keyevent KEYCODE_HOME
  sleep 2
  start_app "cycle-$cycle"
done
adb shell dumpsys meminfo "$PACKAGE" > build-smoke/memory-after-cycles.txt

# Real upgrade from the previous signed release, on this disposable emulator.
PREVIOUS="$(find build-previous -maxdepth 1 -name 'Avrora-Mobile-*.apk' -print -quit)"
test -f "$PREVIOUS"
adb shell am force-stop "$PACKAGE"
adb uninstall "$PACKAGE"
adb install "$PREVIOUS"
start_app previous-release
python3 tests/android-tabs-smoke.py create
benchmark_ui previous
adb shell input keyevent KEYCODE_HOME
sleep 2
adb shell am force-stop "$PACKAGE"
adb install -r "$APK"
start_app upgrade
adb logcat -d -s AvroraJournal:I '*:S' > build-smoke/journal-migration.log
grep -Fq 'Journal migration saved' build-smoke/journal-migration.log
# Verify that the installed package actually reports the candidate version.
EXPECTED_NAME="$(basename "$APK" .apk | sed 's/^Avrora-Mobile-//')"
EXPECTED_CODE=$((1000 + GITHUB_RUN_NUMBER))
adb shell dumpsys package "$PACKAGE" > build-smoke/installed-package.txt
grep -Fq "versionName=$EXPECTED_NAME" build-smoke/installed-package.txt
grep -Eq "versionCode=$EXPECTED_CODE([[:space:]]|$)" build-smoke/installed-package.txt
echo "Installed update verified: $EXPECTED_NAME ($EXPECTED_CODE)"
# Restart after migration to exercise Android Keystore decryption of saved tabs.
adb shell input keyevent KEYCODE_HOME
sleep 2
adb shell am force-stop "$PACKAGE"
adb logcat -c
start_app encrypted-session-restart
adb logcat -d -s AvroraSession:I '*:S' > build-smoke/session-integrity.log
grep -Fq 'Encrypted session authenticated' build-smoke/session-integrity.log
adb logcat -d -s AvroraJournal:I '*:S' > build-smoke/journal-integrity.log
grep -Fq 'Encrypted journal authenticated' build-smoke/journal-integrity.log
benchmark_ui current
adb shell dumpsys meminfo "$PACKAGE" > build-smoke/memory-before-tab-cycles.txt
python3 tests/android-tabs-smoke.py verify
check_alive
adb shell dumpsys meminfo "$PACKAGE" > build-smoke/memory-after-upgrade.txt
python3 tests/android-tabs-smoke.py stress
check_alive
python3 tests/android-tabs-smoke.py external
check_alive
python3 tests/android-tabs-smoke.py link-security
check_alive
adb shell dumpsys meminfo "$PACKAGE" > build-smoke/memory-after-stress.txt
adb shell screencap -p /sdcard/avrora-smoke.png
adb pull /sdcard/avrora-smoke.png build-smoke/upgrade.png
{
  echo '### Android 15 release smoke test'
  echo
  echo 'Fresh installation, cold start, resume, process restart and same-APK replacement passed.'
  echo 'Four additional background/foreground cycles passed without a detected process crash.'
  echo 'Upgrade from previous signed release preserved four tabs; closing one updated the list to three.'
  echo 'Identical three-cycle tab and settings navigation benchmark completed before and after upgrade.'
  echo 'Cache-only clearing and five repeated tab creation/destruction cycles completed.'
  echo 'Twelve-tab stress workload, three background transitions, process restart and cleanup passed.'
  echo 'External Telegram link confirmation and cancellation preserved the normal tab session.'
  echo 'Google Play confirmation, deceptive-domain block and Link Security statistics reset passed.'
  echo 'Memory dumps before and after the lifecycle workload are snapshots, not proof of leak-free operation.'
  echo 'Startup timings are emulator measurements, not physical-device benchmarks.'
  for label in cold-start resume process-restart reinstall cycle-{1..4} previous-release upgrade; do
    echo
    echo "$label:"
    grep -E '^(TotalTime|WaitTime|Status):' "build-smoke/$label.txt" || true
  done
} >> "$GITHUB_STEP_SUMMARY"

python3 tests/android-frame-report.py build-smoke/gfx-previous.txt build-smoke/gfx-current.txt >> "$GITHUB_STEP_SUMMARY"
