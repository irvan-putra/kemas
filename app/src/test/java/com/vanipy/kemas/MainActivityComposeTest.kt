package com.vanipy.kemas

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.testing.pauseClock
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The app as it actually opens: the activity composes, and what a person sees is the sample. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityComposeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `opening the app shows the home screen with the sample area`() {
        compose.settle()
        compose.pauseClock()
        compose.onNodeWithText("kemas").assertIsDisplayed()
        compose.onNodeWithText("No streak yet - finish a before/after check.").assertIsDisplayed()
        compose.onNodeWithText("Kitchen sink (sample)").assertIsDisplayed()
        compose.press("Kitchen sink (sample)")
        compose.settle()
        compose.onNodeWithText("Sample check").assertIsDisplayed()
        compose.onNodeWithText("Take AFTER photo").assertIsDisplayed()
    }

    @Test
    fun `back from an area returns to the home screen`() {
        compose.settle()
        compose.pauseClock()
        compose.press("Kitchen sink (sample)")
        compose.settle()
        compose.onNodeWithText("Take AFTER photo").assertIsDisplayed()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        org.robolectric.shadows.ShadowLooper.shadowMainLooper().idle()
        compose.settle(1_500)

        compose.onNodeWithText("kemas").assertIsDisplayed()
        compose.onNodeWithText("Kitchen sink (sample)").assertIsDisplayed()
    }
}
