package com.vanipy.kemas.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.Executors

@Composable
fun rememberBitmap(path: String?, maxDim: Int = 1024): Bitmap? {
    if (path == null) return null
    return remember(path) { runCatching { Bitmaps.decode(path, maxDim) }.getOrNull() }
}

/**
 * What CameraX reports back after the shutter. It is a class of its own because the camera is the
 * only thing that can call it on a phone, and a test can hand it the same events directly.
 */
class PhotoSavedCallback(
    private val photoFile: File,
    private val onCaptured: (String) -> Unit,
    private val onError: (String?) -> Unit,
) : ImageCapture.OnImageSavedCallback {
    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
        onCaptured(photoFile.absolutePath)
    }

    override fun onError(exception: ImageCaptureException) {
        onError(exception.message)
    }
}

/**
 * What the camera screen remembers between recompositions, and what the shutter does with it.
 *
 * It is a class of its own for the same reason PhotoSavedCallback is: the shutter's answer - a photo
 * that was saved, or a capture that failed - can only come from a camera on a phone, so a test hands
 * the screen the same two answers directly instead of waiting for a camera a JVM does not have.
 */
internal class CaptureState {
    var bound by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

/** Presses the shutter: the capture, and both answers it can give. */
internal fun pressShutter(
    imageCapture: ImageCapture,
    photoFile: File,
    state: CaptureState,
    onCaptured: (String) -> Unit,
) {
    val options = ImageCapture.OutputFileOptions.Builder(photoFile).build()
    imageCapture.takePicture(
        options,
        Executors.newSingleThreadExecutor(),
        PhotoSavedCallback(photoFile, onCaptured) { state.error = it },
    )
}

/**
 * Asks CameraX for its provider and binds the preview and the shutter to it.
 *
 * It is a function of its own, with the provider and the binder as parameters, for the same reason
 * [PhotoSavedCallback] is a class of its own: a JVM cannot open a camera, so the two answers this
 * produces - bound, or a message saying why not - could not be measured there at all. The defaults
 * are the real ones, so the screen keeps calling it exactly as before.
 */
internal fun bindCamera(
    context: android.content.Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    previewView: PreviewView,
    imageCapture: ImageCapture,
    state: CaptureState,
    binder: CameraBinder = CameraBinder(),
    provider: () -> com.google.common.util.concurrent.ListenableFuture<ProcessCameraProvider> =
        { ProcessCameraProvider.getInstance(context) },
) {
    val future = provider()
    future.addListener({
        runCatching {
            binder.bind(
                ProcessCameraProviderBinding(future.get()),
                lifecycleOwner,
                previewView,
                imageCapture,
            )
        }.onSuccess { state.bound = true }.onFailure {
            // The class and the cause chain, not just the message: three instrumented runs said
            // "Not bound to a valid Camera [ImageCapture...]" and nothing else, which is not
            // enough to tell CameraX rejecting the use-case combination from something upstream
            // of it.
            state.error = "${it.javaClass.name}: ${it.message} <- ${it.cause?.javaClass?.name}: ${it.cause?.message}"
        }
    }, ContextCompat.getMainExecutor(context))
}

@Composable
fun CaptureScreen(
    title: String,
    ghostPath: String?,
    photoFile: File,
    onCaptured: (String) -> Unit,
    onCancel: () -> Unit,
    // The provider the binding asks for, with the real one as the default: a test can hand the
    // screen a camera that refuses, which is the only way the error it shows could be measured
    // without a phone.
    provider: (() -> com.google.common.util.concurrent.ListenableFuture<ProcessCameraProvider>)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val imageCapture = remember { ImageCapture.Builder().build() }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    // The shutter waits for the binding. takePicture on an unbound ImageCapture throws
    // "Not bound to a valid Camera", and the binding is asynchronous: a fast tap on a slow
    // phone (and the instrumented test on the emulator) reaches the shutter first. That was
    // the instrumented failure, not a camera the device did not have.
    val state = remember { CaptureState() }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) { if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA) }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        bindCamera(
            context,
            lifecycleOwner,
            previewView,
            imageCapture,
            state,
            provider = provider ?: { ProcessCameraProvider.getInstance(context) },
        )
    }

    val ghost = rememberBitmap(ghostPath)

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp),
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (hasPermission) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                ghost?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = "Before photo overlay",
                        alpha = 0.35f,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Camera permission is needed to take photos.")
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("Grant permission")
                    }
                }
            }
        }
        state.error?.let {
            Text("Camera error: $it", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
        }
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterStart)) {
                Text("Cancel")
            }
            Button(
                enabled = hasPermission && state.bound,
                onClick = { pressShutter(imageCapture, photoFile, state, onCaptured) },
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text("Take photo")
            }
        }
    }
}
