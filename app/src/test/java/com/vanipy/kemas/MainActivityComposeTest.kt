package com.vanipy.kemas

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.ui.CompositionTracingRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The app as it actually opens: the activity composes, and what a person sees is the sample. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityComposeTest {
    @get:Rule(order = 0)
    val tracing = CompositionTracingRule()
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `opening the app shows the home screen with the sample area`() {
        compose.waitForIdle()
        compose.onNodeWithText("kemas").assertIsDisplayed()
        compose.onNodeWithText("No streak yet - finish a before/after check.").assertIsDisplayed()
        compose.onNodeWithText("Kitchen sink (sample)").assertIsDisplayed()
        compose.onNodeWithText("Kitchen sink (sample)").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Sample check").assertIsDisplayed()
        compose.onNodeWithText("Take AFTER photo").assertIsDisplayed()
    }
}
