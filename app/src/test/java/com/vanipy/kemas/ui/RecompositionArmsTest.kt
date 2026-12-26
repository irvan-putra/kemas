package com.vanipy.kemas.ui

import android.Manifest
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

/**
 * A dialog and a camera screen recomposed with the arguments they were first composed with.
 *
 * The Compose compiler wraps every composable lambda in a check that lets it skip when nothing it
 * reads has changed, and with the memoising compiler a lambda whose captures did not change is the
 * same lambda again. A screen that is only ever composed once never takes that arm, so each of
 * these is composed twice in one composition: the second time with nothing changed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecompositionArmsTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `the delete question is asked again with nothing changed`() {
        var confirmed = 0
        var dismissed = 0
        compose.setContent {
            var bumps by remember { mutableIntStateOf(0) }
            Column {
                DeleteConfirmDialog(
                    title = "Delete Kitchen?",
                    message = "It has no checks yet. Deleting it cannot be undone.",
                    onConfirm = { confirmed++ },
                    onDismiss = { dismissed++ },
                )
                TextButton(onClick = { bumps++ }) { Text("bump") }
                Text("bumps $bumps")
            }
        }

        compose.onNodeWithText("bump").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("bumps 1").assertIsDisplayed()
        compose.onNodeWithText("Delete Kitchen?").assertIsDisplayed()

        compose.onNodeWithText("Delete it").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()

        org.junit.Assert.assertEquals(1, confirmed)
        org.junit.Assert.assertEquals(1, dismissed)
    }

    @Test
    fun `the sample question is asked again with nothing changed`() {
        var confirmed = 0
        var dismissed = 0
        compose.setContent {
            var bumps by remember { mutableIntStateOf(0) }
            Column {
                SampleConfirmDialog(onConfirm = { confirmed++ }, onDismiss = { dismissed++ })
                TextButton(onClick = { bumps++ }) { Text("bump") }
                Text("bumps $bumps")
            }
        }

        compose.onNodeWithText("bump").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("bumps 1").assertIsDisplayed()
        compose.onNodeWithText("Use the sample BEFORE photo?").assertIsDisplayed()

        compose.onNodeWithText("Use sample").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()

        org.junit.Assert.assertEquals(1, confirmed)
        org.junit.Assert.assertEquals(1, dismissed)
    }

    @Test
    fun `the camera screen is shown again with nothing changed`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        val photo = File(tmp.root, "before.jpg")
        compose.setContent {
            var bumps by remember { mutableIntStateOf(0) }
            Column {
                TextButton(onClick = { bumps++ }) { Text("bump") }
                Text("bumps $bumps")
                Box(Modifier.weight(1f)) {
                    CaptureScreen(
                        title = "Take the BEFORE photo",
                        ghostPath = null,
                        photoFile = photo,
                        onCaptured = {},
                        onCancel = {},
                    )
                }
            }
        }

        compose.onNodeWithText("bump").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("bumps 1").assertIsDisplayed()
        compose.onNodeWithText("Take the BEFORE photo").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
    }
}
