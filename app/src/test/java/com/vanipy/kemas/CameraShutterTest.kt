package com.vanipy.kemas

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.ui.CaptureScreen
import com.vanipy.kemas.ui.rememberBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

/** The shutter itself and the bitmap loader behind the before-photo overlay. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraShutterTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun photo(name: String): File {
        val bmp = Bitmap.createBitmap(30, 20, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF224466.toInt())
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    @Test
    fun `rememberBitmap loads a photo at the size it is asked for`() {
        val file = photo("a.png")
        var small: Bitmap? = null
        var missing: Bitmap? = null
        var none: Bitmap? = null
        compose.pausedSetContent {
            small = rememberBitmap(file.absolutePath, 16)
            missing = rememberBitmap(File(tmp.root, "gone.png").absolutePath, 16)
            none = rememberBitmap(null, 16)
        }
        compose.settle()
        assertNotNull(small)
        assertEquals(16, maxOf(small!!.width, small!!.height))
        assertNull("an unreadable path gives no overlay", missing)
        assertNull("no path gives no overlay", none)
    }

    @Test
    fun `granting permission from the prompt is offered when the camera is refused`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.CAMERA)
        compose.pausedSetContent {
            CaptureScreen(
                title = "Take the BEFORE photo",
                ghostPath = null,
                photoFile = File(tmp.root, "before.jpg"),
                onCaptured = {},
                onCancel = {},
            )
        }
        compose.press("Grant permission")
        compose.settle()
        compose.onNodeWithText("Grant permission").assertExists()
    }

    @Test
    fun `the shutter is pressed`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        val target = File(tmp.root, "before.jpg")
        compose.pausedSetContent {
            CaptureScreen(
                title = "Take the BEFORE photo",
                ghostPath = null,
                photoFile = target,
                onCaptured = {},
                onCancel = {},
            )
        }
        compose.press("Take photo")
        compose.settle()
        compose.onNodeWithText("Take the BEFORE photo").assertExists()
    }
}
