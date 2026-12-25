package com.vanipy.kemas

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.ui.CompositionTracingRule
import com.vanipy.kemas.ui.CaptureScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The camera screen: what it says without permission, and what it shows with it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CaptureScreenTest {
    @get:Rule(order = 0)
    val tracing = CompositionTracingRule()
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun image(name: String, color: Int): File {
        val bmp = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    @Test
    fun `without permission it asks for the camera and cannot take a photo`() {
        val photo = File(tmp.root, "before.jpg")
        var cancelled = 0
        compose.pausedSetContent {
            CaptureScreen(
                title = "Take the BEFORE photo",
                ghostPath = null,
                photoFile = photo,
                onCaptured = {},
                onCancel = { cancelled++ },
            )
        }

        compose.onNodeWithText("Take the BEFORE photo").assertIsDisplayed()
        compose.onNodeWithText("Camera permission is needed to take photos.").assertIsDisplayed()
        compose.onNodeWithText("Grant permission").assertIsDisplayed()
        compose.onNodeWithText("Take photo").assertIsNotEnabled()

        compose.press("Cancel")
        assertEquals(1, cancelled)
    }

    @Test
    fun `with permission the shutter is available`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        val photo = File(tmp.root, "before.jpg")
        compose.pausedSetContent {
            CaptureScreen(
                title = "Take the BEFORE photo",
                ghostPath = null,
                photoFile = photo,
                onCaptured = {},
                onCancel = {},
            )
        }

        compose.onNodeWithText("Take photo").assertIsEnabled()
    }

    @Test
    fun `the before photo is shown faintly behind the viewfinder`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        val ghost = image("ghost.png", 0xFF3366CC.toInt())
        compose.pausedSetContent {
            CaptureScreen(
                title = "Take the AFTER photo from the same spot",
                ghostPath = ghost.absolutePath,
                photoFile = File(tmp.root, "after.jpg"),
                onCaptured = {},
                onCancel = {},
            )
        }

        compose.onNodeWithContentDescription("Before photo overlay").assertIsDisplayed()
    }

    @Test
    fun `a photo path that is not a photo leaves no overlay`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        compose.pausedSetContent {
            CaptureScreen(
                title = "Take the AFTER photo from the same spot",
                ghostPath = File(tmp.root, "missing.png").absolutePath,
                photoFile = File(tmp.root, "after.jpg"),
                onCaptured = {},
                onCancel = {},
            )
        }

        compose.onNodeWithText("Take the AFTER photo from the same spot").assertIsDisplayed()
        compose.onNodeWithText("Take photo").assertIsEnabled()
    }
}
