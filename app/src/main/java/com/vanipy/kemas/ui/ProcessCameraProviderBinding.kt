package com.vanipy.kemas.ui

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.lifecycle.LifecycleOwner

/**
 * The real provider, forwarded to CameraX. Opening a camera and binding a preview to it needs a
 * device with a camera, which is why this is the one file of the capture path the JVM coverage gate
 * does not count, and why the instrumented capture test exists.
 */
class ProcessCameraProviderBinding(private val provider: ProcessCameraProvider) : CameraBinding {
    override fun unbindAll() {
        provider.unbindAll()
    }

    override fun bindToLifecycle(owner: LifecycleOwner, preview: Preview, capture: ImageCapture) {
        provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
    }
}
