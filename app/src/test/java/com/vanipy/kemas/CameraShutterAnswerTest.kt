package com.vanipy.kemas

import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import com.vanipy.kemas.ui.CaptureState
import com.vanipy.kemas.ui.pressShutter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The shutter's two answers, handed to the screen the way the camera hands them over.
 *
 * The press is a function of its own, so a test can give it a capture use case that answers
 * immediately: on a phone the camera is the only thing that answers, which is why the failure arm
 * was never reached by a JVM test before.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CameraShutterAnswerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun answering(block: (ImageCapture.OnImageSavedCallback) -> Unit): ImageCapture {
        val capture = Mockito.mock(ImageCapture::class.java)
        Mockito.doAnswer { call ->
            block(call.getArgument(2))
            null
        }.`when`(capture).takePicture(Mockito.any(), Mockito.any(), Mockito.any())
        return capture
    }

    @Test
    fun `a saved photo reaches the screen and leaves no error behind`() {
        val target = File(tmp.root, "before.jpg")
        val capture = answering { callback ->
            callback.onImageSaved(ImageCapture.OutputFileResults(Uri.fromFile(target)))
        }
        val state = CaptureState()
        var captured: String? = null

        pressShutter(capture, target, state, { captured = it })

        assertEquals(target.absolutePath, captured)
        assertNull("a saved photo is not an error", state.error)
    }

    @Test
    fun `a capture that fails leaves the camera's message on the screen`() {
        val target = File(tmp.root, "before.jpg")
        val capture = answering { callback ->
            callback.onError(ImageCaptureException(ImageCapture.ERROR_CAPTURE_FAILED, "camera is busy", null))
        }
        val state = CaptureState()
        var captured: String? = null

        pressShutter(capture, target, state, { captured = it })

        assertEquals("camera is busy", state.error)
        assertNull("a failed capture saves nothing", captured)
    }
}
