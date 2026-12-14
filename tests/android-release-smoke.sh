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
adb shell input keyevent KEYCODE_HOME
sleep 2
adb shell am force-stop "$PACKAGE"
adb install -r "$APK"
start_app upgrade
python3 tests/android-tabs-smoke.py verify
check_alive
adb shell dumpsys meminfo "$PACKAGE" > build-smoke/memory-after-upgrade.txt
adb shell screencap -p /sdcard/avrora-smoke.png
adb pull /sdcard/avrora-smoke.png build-smoke/upgrade.png
{
  echo '### Android 15 release smoke test'
  echo
  echo 'Fresh installation, cold start, resume, process restart and same-APK replacement passed.'
  echo 'Four additional background/foreground cycles passed without a detected process crash.'
  echo 'Upgrade from previous signed release preserved four tabs; closing one updated the list to three.'
  echo 'Memory dumps are snapshots, not proof of leak-free operation.'
  echo 'Startup timings are emulator measurements, not physical-device benchmarks.'
  for label in cold-start resume process-restart reinstall cycle-{1..4} previous-release upgrade; do
    echo
    echo "$label:"
    grep -E '^(TotalTime|WaitTime|Status):' "build-smoke/$label.txt" || true
  done
} >> "$GITHUB_STEP_SUMMARY"
