package com.vanipy.kemas

import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.ui.CompositionTracingRule
import com.vanipy.kemas.ui.CaptureScreen
import com.google.common.util.concurrent.SettableFuture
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
        compose.setContent {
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

        compose.onNodeWithText("Cancel").performClick()
        assertEquals(1, cancelled)
    }

    @Test
    fun `with permission the shutter is available`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        val photo = File(tmp.root, "before.jpg")
        compose.setContent {
            CaptureScreen(
                title = "Take the BEFORE photo",
                ghostPath = null,
                photoFile = photo,
                onCaptured = {},
                onCancel = {},
            )
        }

        // The shutter exists and is reachable, but it stays disabled until the camera is bound:
        // takePicture on an unbound use case is what produced "Not bound to a valid Camera" on the
        // emulator, and the binding cannot succeed on a JVM with no camera.
        compose.onNodeWithText("Take photo").assertIsNotEnabled()
    }

    @Test
    fun `the before photo is shown faintly behind the viewfinder`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        val ghost = image("ghost.png", 0xFF3366CC.toInt())
        compose.setContent {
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
        compose.setContent {
            CaptureScreen(
                title = "Take the AFTER photo from the same spot",
                ghostPath = File(tmp.root, "missing.png").absolutePath,
                photoFile = File(tmp.root, "after.jpg"),
                onCaptured = {},
                onCancel = {},
            )
        }

        compose.onNodeWithText("Take the AFTER photo from the same spot").assertIsDisplayed()
        // Still disabled: nothing is bound on a JVM, which is the point of the shutter waiting.
        compose.onNodeWithText("Take photo").assertIsNotEnabled()
    }

    @Test
    fun `a camera that will not open says so on the screen`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        compose.setContent {
            CaptureScreen(
                title = "Take the BEFORE photo",
                ghostPath = null,
                photoFile = File(tmp.root, "before.jpg"),
                onCaptured = {},
                onCancel = {},
                provider = {
                    SettableFuture.create<androidx.camera.lifecycle.ProcessCameraProvider>().apply {
                        setException(IllegalStateException("CameraX is not available"))
                    }
                },
            )
        }

        // The screen's own message, not a blank viewfinder: the app has always said this, and until
        // the screen could be handed a camera that refuses, no test could make it say it.
        compose.onNodeWithText("Camera error:", substring = true).assertExists()
        compose.onNodeWithText("Take photo").assertIsNotEnabled()
    }
}
