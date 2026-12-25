package com.vanipy.kemas

import android.os.Looper
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.common.util.concurrent.Futures
import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.settle
import com.vanipy.kemas.ui.CaptureScreen
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The camera provider's callback: what runs after CameraX says the camera is up.
 *
 * <p>On a phone that callback is reached only where a camera exists, because the future it hangs
 * off completes only there. The screen takes the future as a parameter, so a test hands in one
 * that is already complete and the callback runs for real - the binder call, its runCatching and
 * the failure arm are ordinary code once the future is not the thing being waited for.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CameraProviderCallbackTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a completed provider future binds the preview through the binder`() {
        val provider = mock(ProcessCameraProvider::class.java)

        compose.pausedSetContent {
            CaptureScreen(
                title = "Take the BEFORE photo",
                ghostPath = null,
                photoFile = File(tmp.root, "before.jpg"),
                onCaptured = {},
                onCancel = {},
                cameraPermission = { true },
                requestPermission = false,
                providerFuture = { Futures.immediateFuture(provider) },
            )
        }
        shadowOf(Looper.getMainLooper()).idle()
        compose.settle()

        verify(provider).unbindAll()
    }
}
