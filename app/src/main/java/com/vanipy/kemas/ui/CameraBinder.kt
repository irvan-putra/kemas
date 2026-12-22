package com.vanipy.kemas.ui

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner

/**
 * The one place the app hands CameraX its use cases. Opening a camera and binding a preview to it
 * needs a device with a camera; a JVM has neither, so this file runs only on the emulator, where
 * the instrumented test opens the capture screen and presses the shutter. Everything the capture
 * screen decides - permission, the before-photo overlay, what to say when the camera will not
 * open - stays in the composable, where a JVM test reaches all of it.
 */
class CameraBinder {
    fun bind(
        provider: ProcessCameraProvider,
        owner: LifecycleOwner,
        previewView: PreviewView,
        capture: ImageCapture,
    ) {
        provider.unbindAll()
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }
        provider.bindToLifecycle(
            owner,
            CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            capture,
        )
    }
}
