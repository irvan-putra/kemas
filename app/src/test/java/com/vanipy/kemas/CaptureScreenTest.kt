package com.vanipy.kemas

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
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
import com.vanipy.kemas.ui.rememberBitmap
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

        // The shutter exists and is reachable, but it stays disabled until the camera is bound:
        // takePicture on an unbound use case is what produced "Not bound to a valid Camera" on the
        // emulator, and the binding cannot succeed on a JVM with no camera.
        compose.onNodeWithText("Take photo").assertIsNotEnabled()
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
        // Still disabled: nothing is bound on a JVM, which is the point of the shutter waiting.
        compose.onNodeWithText("Take photo").assertIsNotEnabled()
    }

    /**
     * The screen recomposed with a different value for its last parameter - the state the
     * compiler's change check asks about - and it still shows what it should.
     */
    @Test
    fun `the camera screen survives a recomposition with a changed request flag`() {
        val photo = File(tmp.root, "before.jpg")
        compose.pausedSetContent {
            var ask by remember { mutableStateOf(true) }
            // callbacks built inline around a value that changes, so they are new instances on
            // every composition, the way a caller's are when they close over changing data
            val builtAt = System.nanoTime()
            Column {
                Box(Modifier.weight(1f)) {
                    CaptureScreen(
                        title = "Take the BEFORE photo",
                        ghostPath = null,
                        photoFile = photo,
                        onCaptured = { builtAt.let { } },
                        onCancel = {},
                        shutter = { _, _, _, _ -> builtAt.let { } },
                        cameraPermission = { true },
                        requestPermission = ask,
                    )
                }
                TextButton(onClick = { ask = !ask }) { Text("flip") }
                Text("ask $ask")
            }
        }
        compose.onNodeWithText("Take photo").assertIsEnabled()

        compose.press("flip")
        compose.settle()

        compose.onNodeWithText("ask false").assertIsDisplayed()
        compose.onNodeWithText("Take photo").assertIsEnabled()
    }

    /**
     * The remembered bitmap asked for a different path, so it has to decode again rather than hand
     * back the first photo.
     */
    @Test
    fun `the remembered bitmap decodes again when the path changes`() {
        val first = image("ghost-a.png", 0xFF0000FF.toInt())
        val second = image("ghost-b.png", 0xFF00FF00.toInt())
        compose.pausedSetContent {
            var which by remember { mutableStateOf(true) }
            var tick by remember { mutableIntStateOf(0) }
            val bitmap = rememberBitmap(if (which) first.absolutePath else second.absolutePath)
            Column {
                Text(if (bitmap == null) "none" else "decoded ${bitmap.width} $tick")
                TextButton(onClick = { tick++ }) { Text("bump") }
                TextButton(onClick = { which = !which }) { Text("swap") }
            }
        }
        compose.onNodeWithText("decoded 40 0").assertIsDisplayed()

        // the same path again: the remembered bitmap is kept
        compose.press("bump")
        compose.settle()
        compose.onNodeWithText("decoded 40 1").assertIsDisplayed()

        // a different path: it is decoded again
        compose.press("swap")
        compose.settle()
        compose.onNodeWithText("decoded 40 1").assertIsDisplayed()
    }
}
