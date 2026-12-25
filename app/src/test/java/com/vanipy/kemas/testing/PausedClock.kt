package com.vanipy.kemas.testing

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick

/**
 * The clock belongs to the test, not to the rule.
 *
 * Three times in one day this suite failed on the same symptom: a Compose test sat
 * for exactly 60 s and died on the idling cap, having spun millions of frames, and
 * each time it passed when the class ran alone. The cause is the rule's
 * auto-advancing clock: under the load of a full suite, an animation that never
 * settles keeps the clock moving and `waitForIdle` never returns. It is not a slow
 * test and it is not a slow machine, so no timeout was raised for it.
 *
 * So every Compose test in this repo starts its content through [pausedSetContent]
 * and presses through [press]. Both stop the clock, step it by a fixed amount, and
 * stop it again: the same frames run every time, whatever else the JVM is doing.
 * A new test that uses these two cannot be the fourth flake.
 */
fun ComposeContentTestRule.pausedSetContent(content: @Composable () -> Unit) {
    mainClock.autoAdvance = false
    setContent(content)
    settle()
}

/**
 * For a test whose content comes from an activity rather than from [setContent]: stop the clock
 * once the activity has composed, then drive it the same way.
 */
fun ComposeTestRule.pauseClock() {
    mainClock.autoAdvance = false
    settle()
}

/** Runs a fixed slice of the test's own clock: one frame, and any short animation after it. */
fun ComposeTestRule.settle(millis: Long = 600) {
    var left = millis
    while (left > 0) {
        mainClock.advanceTimeByFrame()
        waitForIdle()
        left -= 16
    }
}

/** Presses the node with this text, then lets the result settle on the test's clock. */
fun ComposeTestRule.press(text: String, substring: Boolean = false) {
    onNodeWithText(text, substring = substring).performClick()
    settle()
}
