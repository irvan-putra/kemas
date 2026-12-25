package com.vanipy.kemas.ui

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The camera screen when the app is not allowed to use the camera. Android's permission system is
 * the boundary, so the answer is handed in and the screen is told not to raise the dialog.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraPermissionTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `without permission the shutter stays shut`() {
        val photo = File(tmp.root, "before.jpg")

        compose.pausedSetContent {
            CaptureScreen(
                title = "Take the BEFORE photo",
                ghostPath = null,
                photoFile = photo,
                onCaptured = {},
                onCancel = {},
                cameraPermission = { false },
                requestPermission = false,
            )
        }
        compose.settle()

        compose.onNodeWithText("Take the BEFORE photo").assertIsDisplayed()
        compose.onNodeWithText("Take photo").assertIsNotEnabled()
    }
}
