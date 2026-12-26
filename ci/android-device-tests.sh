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

./gradlew --no-daemon createDebugAndroidTestCoverageReport
