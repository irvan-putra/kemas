package com.vanipy.kemas

import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.vanipy.kemas.ui.CameraBinder
import com.vanipy.kemas.ui.CameraBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The capture path's own logic, without a camera: what order it asks for things and what it hands
 * over. Only the provider adapter behind CameraBinding needs a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CameraBinderTest {

    private class Owner : LifecycleOwner {
        private val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private class Fake : CameraBinding {
        val calls = mutableListOf<String>()
        var preview: Preview? = null
        var capture: ImageCapture? = null
        var owner: LifecycleOwner? = null

        override fun unbindAll() {
            calls.add("unbind")
        }

        override fun bindToLifecycle(owner: LifecycleOwner, preview: Preview, capture: ImageCapture) {
            calls.add("bind")
            this.owner = owner
            this.preview = preview
            this.capture = capture
        }
    }

    @Test
    fun `the binder unbinds first, then binds a preview with the capture use case`() {
        val binding = Fake()
        val owner = Owner()
        val previewView = PreviewView(RuntimeEnvironment.getApplication())
        val capture = ImageCapture.Builder().build()

        CameraBinder().bind(binding, owner, previewView, capture)

        assertEquals(listOf("unbind", "bind"), binding.calls)
        assertSame("the owner is passed through", owner, binding.owner)
        assertSame("the capture use case is bound", capture, binding.capture)
        assertNotNull("a preview is built and bound", binding.preview)
    }
}
