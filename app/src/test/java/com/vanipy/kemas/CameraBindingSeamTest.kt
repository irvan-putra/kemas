package com.vanipy.kemas

import android.os.Looper
import androidx.camera.core.ImageCapture
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.google.common.util.concurrent.SettableFuture
import com.vanipy.kemas.ui.CaptureState
import com.vanipy.kemas.ui.bindCamera
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The camera binding's two answers, without a camera.
 *
 * `bindCamera` takes the provider and the binder as parameters, so a test can hand it a provider
 * that answers and one that refuses. Before that seam existed, the bound flag and the failure
 * message could only be produced by a phone, and the gate counted them as never measured.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CameraBindingSeamTest {

    private class Owner : LifecycleOwner {
        private val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private val context = RuntimeEnvironment.getApplication()

    private fun bind(provider: ProcessCameraProvider?, failure: Throwable? = null): CaptureState {
        val state = CaptureState()
        val future = SettableFuture.create<ProcessCameraProvider>()
        bindCamera(
            context = context,
            lifecycleOwner = Owner(),
            previewView = PreviewView(context),
            imageCapture = ImageCapture.Builder().build(),
            state = state,
            provider = { future },
        )
        // The listener runs on the main executor, which Robolectric holds until the looper is idled.
        if (failure != null) future.setException(failure) else future.set(provider)
        shadowOf(Looper.getMainLooper()).idle()
        return state
    }

    @Test
    fun `a camera that answers marks the shutter as ready`() {
        val provider = Mockito.mock(ProcessCameraProvider::class.java)
        val state = bind(provider)
        assertTrue("the binding answered, so the shutter is ready", state.bound)
        assertNull("nothing failed, so there is no message", state.error)
    }

    @Test
    fun `a provider that cannot be obtained at all is reported too`() {
        val state = bind(provider = null, failure = IllegalStateException("CameraX is not available"))
        val error = state.error
        assertNotNull("a provider that never arrives is a failure the screen has to show", error)
        assertTrue(
            "the message says what went wrong: $error",
            error!!.contains("IllegalStateException") && error.contains("CameraX is not available"),
        )
    }

    @Test
    fun `a failure with something behind it names the cause as well`() {
        val cause = IllegalArgumentException("Not bound to a valid Camera")
        val failure = IllegalStateException("the binding threw", cause)
        val state = bind(provider = null, failure = failure)
        val error = state.error
        assertNotNull("the failure has to be said out loud", error)
        // A failed future hands its failure back wrapped, so the screen's message has to carry the
        // wrapper and what is behind it, which is what a real CameraX refusal looked like too.
        assertTrue(
            "the message names the failure and what is behind it: $error",
            error!!.contains("ExecutionException") &&
                error.contains("IllegalStateException") &&
                error.contains("the binding threw"),
        )
    }
}
