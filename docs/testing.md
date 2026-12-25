# Testing notes

## Compose tests: the clock belongs to the test

Every Compose test in this repo starts its content through
`compose.pausedSetContent { ... }` and presses through `compose.press("text")`,
both from `app/src/test/java/com/vanipy/kemas/testing/PausedClock.kt`.

The rule behind it: **turn the rule's auto-advancing clock off, and step frames
yourself.** `pausedSetContent` stops the clock before the first composition and
steps it once; `press` clicks and steps; `settle(ms)` steps the clock frame by
frame, idling in between.

Why it is a rule and not a habit. Three times in one day a test in this suite
sat for exactly 60 seconds and died on Compose's idling cap, each time having
spun millions of frames, and each time it passed when its class ran alone. The
cause is the auto-advancing clock: under the load of a full suite, an animation
that never settles keeps the clock moving and `waitForIdle` never returns. It is
not a slow test and not a slow machine, so raising a timeout is never the fix;
neither is deleting the test.

What a new test should do:

- `compose.pausedSetContent { Screen(...) }` rather than `compose.setContent`.
- `compose.press("Label")` rather than `onNodeWithText("Label").performClick()`.
- `compose.settle()` after anything asynchronous (a background write, a fake
  callback, a navigation) before asserting on the screen.
- An activity-hosted test (`createAndroidComposeRule`) calls
  `compose.pauseClock()` once the activity has composed, then behaves the same.

If a test still spins, the fault is in the screen or in the test's model of it,
not in the clock.

## Measuring one arm without a CI round trip

A full kemas suite is minutes long; a CI round trip is ten or more. Both are
too slow for the question "did this one test take that one arm?". The report
task already merges several execution files, so the suite can be run in parts
and merged locally:

```sh
# 1. run a batch of test classes; the exec file is overwritten each time
./gradlew --offline :app:testDebugUnitTest --tests '*AppScreensTest' --tests '*ScreenBranchesTest'
cp app/build/jacoco/testDebugUnitTest.exec app/build/jacoco-parts/1.exec

# 2. repeat for the next batch, copying to 2.exec, 3.exec, ...

# 3. build the report from the merged parts only, skipping its own test run
./gradlew --offline :app:jacocoTestReport -x testDebugUnitTest
```

The `-x testDebugUnitTest` matters: without it the report task runs the whole
suite again, and the exec file it reads is the last filtered one, not the
merge. `build/jacoco-parts/` is emptied by a clean, so re-copy after one.

Then read the one line, not the total:

```sh
python3 - <<'PY'
import xml.etree.ElementTree as ET
r = ET.parse('app/build/reports/jacoco/jacocoTestReport/jacocoTestReport.xml').getroot()
for pkg in r.findall('package'):
    for sf in pkg.findall('sourcefile'):
        if sf.get('name') == 'App.kt':
            print([(l.get('nr'), l.get('mi'), l.get('mb')) for l in sf.findall('line') if int(l.get('mi')) > 0])
PY
```

A test that takes an arm makes that line move or disappear from this list. A
test that does not is a duplicate, whatever the total says.
