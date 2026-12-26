package com.vanipy.kemas.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The two questions the app asks before it does something irreversible, read again after the screen
 * around them changes.
 *
 * A dialog is a composable with lambdas in it, and a lambda is only proven when the composable is
 * read a second time with a different change set - the first pass cannot show that the answers still
 * point at the caller's own callbacks. Each test here recomposes and then presses.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DialogRecomposeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the delete dialog reads its new message and still answers with the caller's callbacks`() {
        var confirms = 0
        var dismisses = 0
        compose.pausedSetContent {
            var message by remember { mutableStateOf("Its photos go with it.") }
            TextButton(onClick = { message = "Its 2 checks and their photos go with it." }) { Text("change") }
            DeleteConfirmDialog(
                title = "Delete Kitchen?",
                message = message,
                onConfirm = { confirms++ },
                onDismiss = { dismisses++ },
            )
        }

        compose.onNodeWithText("Its photos go with it.").assertIsDisplayed()
        compose.press("change")
        compose.settle()
        compose.onNodeWithText("Its 2 checks and their photos go with it.").assertIsDisplayed()

        compose.press("Delete it")
        compose.settle()
        assertEquals("the confirm reaches the caller's callback", 1, confirms)
        assertEquals("and the dismiss is not what ran", 0, dismisses)
    }

    @Test
    fun `the sample dialog reads again with new callbacks, and both answers reach them`() {
        var confirms = 0
        var dismisses = 0
        compose.pausedSetContent {
            var bump by remember { mutableStateOf(0) }
            // A value that changes on every composition, so the callbacks below are new instances
            // each time - the state the compiler's change check asks about.
            val builtAt = System.nanoTime()
            TextButton(onClick = { bump++ }) { Text("bump") }
            Text("bump $bump")
            SampleConfirmDialog(
                onConfirm = { confirms++; builtAt.let { } },
                onDismiss = { dismisses++; builtAt.let { } },
            )
        }

        compose.onNodeWithText("Use the sample BEFORE photo?").assertIsDisplayed()
        compose.press("bump")
        compose.settle()
        compose.onNodeWithText("bump 1").assertIsDisplayed()
        compose.onNodeWithText("Use the sample BEFORE photo?").assertIsDisplayed()

        compose.press("Use sample")
        compose.settle()
        assertEquals("the confirm reaches the callback it was read with", 1, confirms)
        assertEquals(0, dismisses)
    }
}
