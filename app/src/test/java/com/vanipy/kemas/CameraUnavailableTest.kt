package com.vanipy.kemas

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.ui.CaptureScreen
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/**
 * Permission granted but no camera behind it - the screen has to say so rather than sit there
 * pretending a viewfinder is running.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraUnavailableTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a camera that will not open is reported instead of a blank viewfinder`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        compose.pausedSetContent {
            CaptureScreen("Take the BEFORE photo", null, File(tmp.root, "x.jpg"), {}, {})
        }
        repeat(20) {
            ShadowLooper.shadowMainLooper().idle()
            compose.settle()
            Thread.sleep(50)
        }
        compose.onNodeWithText("Camera error:", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Take the BEFORE photo").assertIsDisplayed()
    }
}
