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

@Composable
fun CaptureScreen(
    title: String,
    ghostPath: String?,
    photoFile: File,
    onCaptured: (String) -> Unit,
    onCancel: () -> Unit,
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
    var error by remember { mutableStateOf<String?>(null) }
    // The shutter waits for the binding. takePicture on an unbound ImageCapture throws
    // "Not bound to a valid Camera", and the binding is asynchronous: a fast tap on a slow
    // phone (and the instrumented test on the emulator) reaches the shutter first. That was
    // the instrumented failure, not a camera the device did not have.
    var bound by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) { if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA) }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                CameraBinder().bind(
                    ProcessCameraProviderBinding(future.get()),
                    lifecycleOwner,
                    previewView,
                    imageCapture,
                )
            }.onSuccess { bound = true }.onFailure {
                // The class and the cause chain, not just the message: three instrumented runs
                // said "Not bound to a valid Camera [ImageCapture...]" and nothing else, which is
                // not enough to tell CameraX rejecting the use-case combination from something
                // upstream of it.
                error = "${it.javaClass.name}: ${it.message} <- ${it.cause?.javaClass?.name}: ${it.cause?.message}"
            }
        }, ContextCompat.getMainExecutor(context))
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
        error?.let {
            Text("Camera error: $it", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
        }
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterStart)) {
                Text("Cancel")
            }
            Button(
                enabled = hasPermission && bound,
                onClick = {
                    val options = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                    imageCapture.takePicture(
                        options,
                        Executors.newSingleThreadExecutor(),
                        PhotoSavedCallback(photoFile, onCaptured) { error = it },
                    )
                },
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text("Take photo")
            }
        }
    }
}
