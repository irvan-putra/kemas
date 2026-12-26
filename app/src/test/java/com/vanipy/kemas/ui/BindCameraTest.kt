package com.vanipy.kemas.ui

import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Binding the camera, and the sentence written when it cannot be.
 *
 * The effect that calls these waits on a camera service, which a JVM does not have; the two decisions
 * it makes - bind through this binding, and describe this failure - do not need one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BindCameraTest {

    private class Owner : LifecycleOwner {
        private val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private class Binding(private val failWith: Throwable? = null) : CameraBinding {
        var bound = false
        override fun unbindAll() = Unit
        override fun bindToLifecycle(owner: LifecycleOwner, preview: Preview, capture: ImageCapture) {
            failWith?.let { throw it }
            bound = true
        }
    }

    private fun provider(): ProcessCameraProvider = mock(ProcessCameraProvider::class.java)

    @Test
    fun `a binding that takes the bind is a success and nothing is written`() {
        val binding = Binding()
        val result = bindCamera(
            provider = provider(),
            owner = Owner(),
            preview = PreviewView(org.robolectric.RuntimeEnvironment.getApplication()),
            capture = ImageCapture.Builder().build(),
            bindingOf = { binding },
        )

        assertTrue("the bind succeeded", result.isSuccess)
        assertTrue("the provider was bound through the binding it was given", binding.bound)
    }

    @Test
    fun `a binding that refuses is a failure carrying the reason`() {
        val result = bindCamera(
            provider = provider(),
            owner = Owner(),
            preview = PreviewView(org.robolectric.RuntimeEnvironment.getApplication()),
            capture = ImageCapture.Builder().build(),
            bindingOf = { Binding(IllegalStateException("Not bound to a valid Camera")) },
        )

        assertTrue(result.isFailure)
        assertEquals(
            "the sentence names the class and the message",
            "java.lang.IllegalStateException: Not bound to a valid Camera <- null: null",
            cameraErrorText(result.exceptionOrNull()!!),
        )
    }

    @Test
    fun `the sentence keeps the cause chain, so two failures do not read the same`() {
        val cause = IllegalArgumentException("use case combination rejected")
        val wrapped = RuntimeException("bind failed", cause)

        assertEquals(
            "java.lang.RuntimeException: bind failed <- java.lang.IllegalArgumentException: use case combination rejected",
            cameraErrorText(wrapped),
        )
    }

    @Test
    fun `the permission question is only asked when it is not granted and asking is allowed`() {
        assertTrue("not granted and allowed to ask", shouldAskForCamera(hasPermission = false, requestPermission = true))
        assertTrue("granted already, nothing to ask", !shouldAskForCamera(hasPermission = true, requestPermission = true))
        assertTrue("not granted, but the caller said do not ask", !shouldAskForCamera(hasPermission = false, requestPermission = false))
    }
}
