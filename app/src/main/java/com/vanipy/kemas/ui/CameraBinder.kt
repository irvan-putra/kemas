package com.vanipy.kemas.ui

import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner

/**
 * The two things the app asks of CameraX's provider, so a test can answer them without a camera.
 * The real answer is [ProcessCameraProviderBinding], which is the only part of this that needs a
 * device.
 */
interface CameraBinding {
    fun unbindAll()
    fun bindToLifecycle(owner: LifecycleOwner, preview: Preview, capture: ImageCapture)
}

/**
 * Builds the preview and hands CameraX its use cases, in order: unbind what was there, attach the
 * surface, bind the preview with the capture. Everything here is plain logic and is covered on the
 * JVM against a fake [CameraBinding]; only the provider itself needs a camera.
 */
class CameraBinder {
    fun bind(
        binding: CameraBinding,
        owner: LifecycleOwner,
        previewView: PreviewView,
        capture: ImageCapture,
    ) {
        binding.unbindAll()
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }
        binding.bindToLifecycle(owner, preview, capture)
    }
}
