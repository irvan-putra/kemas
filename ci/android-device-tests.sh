#!/bin/sh
# What the coverage workflow's device job runs, once the emulator action has booted the device.
#
# The emulator action runs each line of its `script:` as its own command, so this lives in a file
# rather than in the workflow: a check that spans two lines cannot be written there.
#
#   adb shell getprop sys.boot_completed   the device answers
#   createDebugAndroidTestCoverageReport   the device tests with coverage on, which is what writes
#                                          the execution data; connectedDebugAndroidTest writes none
set -eu

# A cached AVD the emulator cannot boot has to fail the run and say so, not fall back to a fresh
# install and look green.
adb shell getprop sys.boot_completed | tr -d '\r' | grep -q 1 \
  || { echo "::error::the emulator did not boot, so the cached AVD is not usable"; exit 1; }

# A failing device test says only that it timed out. Why is in the device's own log, so a failure
# prints the camera's part of it before the run goes red: without it there is no way to tell a slow
# emulator from a camera that never came up.
./gradlew --no-daemon createDebugAndroidTestCoverageReport || {
  echo "::group::the camera's log from the device"
  adb logcat -d -v brief 2>/dev/null \
    | grep -iE 'camera|camerax|bindToLifecycle|UseCase|ImageCapture' \
    | tail -150 || true
  echo "::endgroup::"
  echo "::error::the device tests failed; the camera's log is in the group above"
  exit 1
}
