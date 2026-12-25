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
