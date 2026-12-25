package com.vanipy.kemas

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.testing.settle
import com.vanipy.kemas.ui.CompositionTracingRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The same activity again, with composition tracing on. The compiler puts a tracing path and a
 * plain path around every composable body, and one test can only take one of them, so the activity
 * is opened both ways: plain in MainActivityComposeTest, traced here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityTracedTest {
    @get:Rule(order = 0)
    val tracing = CompositionTracingRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `the app opens with tracing on`() {
        compose.mainClock.autoAdvance = false
        compose.settle()
        compose.onNodeWithText("kemas").assertIsDisplayed()
        compose.onNodeWithText("Kitchen sink (sample)").assertIsDisplayed()
    }
}
