package com.vanipy.kemas

import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import com.vanipy.kemas.ui.PhotoSavedCallback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The two things the camera can say back. Nothing on a JVM can call these, so the test hands them
 * over exactly as CameraX would.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhotoSavedCallbackTest {
    /** A capture target under the build dir: the test only needs a File and a
     *  matching file:// uri, and a fixed /tmp path makes it depend on the
     *  machine it runs on. */
    private fun target(name: String): File =
        File("build/reports/photos", name).apply { parentFile?.mkdirs() }

    @Test
    fun `a saved photo is reported by the path the app will read`() {
        val target = target("before-1.jpg")
        var captured: String? = null
        var failures = 0
        val callback = PhotoSavedCallback(target, { captured = it }, { failures++ })

        callback.onImageSaved(ImageCapture.OutputFileResults(Uri.fromFile(target)))

        assertEquals(target.absolutePath, captured)
        assertEquals("no error is reported on success", 0, failures)
    }

    @Test
    fun `a failed capture reports the camera's own message`() {
        var captured: String? = null
        var failure: String? = null
        val callback = PhotoSavedCallback(target("before-2.jpg"), { captured = it }, { failure = it })

        callback.onError(ImageCaptureException(ImageCapture.ERROR_CAPTURE_FAILED, "camera is busy", null))

        assertEquals("camera is busy", failure)
        assertNull("nothing is reported as captured", captured)
    }
}
