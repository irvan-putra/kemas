package com.vanipy.kemas.ui

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.lifecycle.LifecycleOwner
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The binding's whole job is to forward two calls to CameraX. A JVM has no camera, but it does not
 * need one to check the forwarding: ProcessCameraProvider is final with a package-private
 * constructor, so Mockito's inline mock maker builds one and the test reads back what the binding
 * asked it to do. The instrumented capture test still presses the real shutter on a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProcessCameraProviderBindingTest {
  @Test
  fun unbindAllIsForwarded() {
    val provider = mock(ProcessCameraProvider::class.java)

    ProcessCameraProviderBinding(provider).unbindAll()

    verify(provider).unbindAll()
  }

  @Test
  fun bindToLifecycleForwardsTheBackCameraAndBothUseCases() {
    val provider = mock(ProcessCameraProvider::class.java)
    val owner = mock(LifecycleOwner::class.java)
    val preview = mock(Preview::class.java)
    val capture = mock(ImageCapture::class.java)

    ProcessCameraProviderBinding(provider).bindToLifecycle(owner, preview, capture)

    verify(provider).bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
  }
}
