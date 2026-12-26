#!/usr/bin/env bash
# Run kemas under Bombadil's Android driver, on the emulator adb already sees.
#
#     ci/bombadil-android/run.sh
#
# Nothing here builds. The workflow (.github/workflows/bombadil-android.yml) builds the debug
# APK and the driver first and hands their paths over in the environment; a run at a keyboard
# works the same way once those two exist.
#
#   APK            the debug APK to install        (app/build/outputs/apk/debug/app-debug.apk)
#   DRIVER         the bombadil-android launcher   (.tools/bombadil-drivers/.../bin/bombadil-android)
#   BOMBADIL       the pinned binary               (.tools/bin/bombadil, from tools/bootstrap.py)
#   SPEC           the specification               (ci/bombadil-android/spec.ts)
#   PACKAGE        the app's package               (com.vanipy.kemas)
#   SMOKE_SECONDS  the single test run first       (90)
#   FUZZ_MINUTES   how long the campaign runs      (8)
#   RUN_SECONDS    the time limit of one run       (20)
#   OUT            logs, traces and a screenshot   (runs/bombadil-android)
#
# Two runs, in this order. `external test` is one short run: it proves the driver speaks the
# protocol to the app before a campaign spends minutes on it. `external fuzz` then runs many
# short ones and stops at the first violation, so a red run is one failure to read rather than
# a pile. Both keep their traces.
#
# Exit 0 only when neither run reported a violation and the campaign wrote a trace worth
# keeping: a green that explored nothing says nothing, so it fails here instead.
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"

APK=${APK:-app/build/outputs/apk/debug/app-debug.apk}
DRIVER=${DRIVER:-$root/.tools/bombadil-drivers/drivers/android/build/install/bombadil-compose/bin/bombadil-android}
BOMBADIL=${BOMBADIL:-$root/.tools/bin/bombadil}
SPEC=${SPEC:-$root/ci/bombadil-android/spec.ts}
PACKAGE=${PACKAGE:-com.vanipy.kemas}
SMOKE_SECONDS=${SMOKE_SECONDS:-90}
FUZZ_MINUTES=${FUZZ_MINUTES:-8}
RUN_SECONDS=${RUN_SECONDS:-20}
OUT=${OUT:-$root/runs/bombadil-android}

die() { echo "bombadil-android: $1" >&2; exit 1; }

[ -f "$APK" ] || die "no APK at $APK"
[ -x "$DRIVER" ] || die "no driver at $DRIVER (build it: gradle -p .tools/bombadil-drivers/drivers/android installDist)"
[ -x "$BOMBADIL" ] || die "no bombadil at $BOMBADIL (run: python3 tools/bootstrap.py)"
[ -f "$SPEC" ] || die "no specification at $SPEC"

device=$(adb devices | awk '/^emulator-[0-9]+[[:space:]]+device$/ {print $1}' | head -n 1)
[ -n "$device" ] || die "no emulator in adb devices"
export ANDROID_SERIAL="$device"
echo "bombadil-android: driving $device with $("$BOMBADIL" --version)"

# The emulator's launcher can be "not responding" before the app under test ever starts — headless,
# on software rendering — and its dialog would own the screen for the whole campaign. Let the
# device settle, and clear whatever is already up.
adb shell settings put global anr_show_background 0 >/dev/null 2>&1 || true
adb shell am wait-for-broadcast-idle >/dev/null 2>&1 || true
sleep 15
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true

rm -rf "$OUT"
mkdir -p "$OUT"

driver=("$DRIVER" --package "$PACKAGE" --apk "$APK" --grant android.permission.CAMERA)

smoke_status=0
"$BOMBADIL" external test \
  --specification "$SPEC" \
  --time-limit "${SMOKE_SECONDS}s" \
  --output-path "$OUT/smoke.bin" --output-path-overwrite \
  -- "${driver[@]}" 2>&1 | tee "$OUT/smoke.log" || smoke_status=${PIPESTATUS[0]}

fuzz_status=0
"$BOMBADIL" external fuzz \
  --specification "$SPEC" \
  --parallelism 1 \
  --time-limit-fuzz "${FUZZ_MINUTES}m" \
  --time-limit-run "${RUN_SECONDS}s" \
  --exit-on-violation \
  --output-path "$OUT/fuzz.bin" --output-path-overwrite \
  --action-templates "$OUT/actions.jsonl" \
  -- "${driver[@]}" 2>&1 | tee "$OUT/fuzz.log" || fuzz_status=${PIPESTATUS[0]}

# What the device itself has to say, whether or not the campaign was happy: the driver reports
# crashes from its own oracles, and this is the record a person reads afterwards.
adb logcat -d -v brief > "$OUT/logcat.txt" 2>&1 || true
adb exec-out screencap -p > "$OUT/screen.png" 2>/dev/null || true

echo "bombadil-android: smoke exit $smoke_status, campaign exit $fuzz_status"
for f in smoke.bin fuzz.bin; do
  [ -f "$OUT/$f" ] && echo "bombadil-android: $f is $(wc -c < "$OUT/$f") bytes"
done

[ "$smoke_status" -eq 0 ] || die "the single run failed; read $OUT/smoke.log"
[ "$fuzz_status" -eq 0 ] || die "the campaign failed; read $OUT/fuzz.log"

# The campaign writes one trace per run, beside the base name it was given: fuzz-0.bin,
# fuzz-1.bin, and so on. A run that explored nothing leaves none of them, and a green from that
# says nothing about the app.
runs=$(find "$OUT" -maxdepth 1 -name 'fuzz-*.bin' | wc -l)
[ "$runs" -gt 0 ] || die "the campaign wrote no trace at $OUT/fuzz-*.bin: it explored nothing"
smallest=$(find "$OUT" -maxdepth 1 -name 'fuzz-*.bin' -printf '%s\n' | sort -n | head -n 1)
[ "$smallest" -gt 1024 ] || die "the smallest trace is $smallest bytes, too small to have explored anything"
echo "bombadil-android: no property was violated, over $runs runs (smallest trace $smallest bytes)"
