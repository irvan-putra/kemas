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
import androidx.compose.runtime.Immutable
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
import com.google.common.util.concurrent.ListenableFuture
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

/** Whether the screen should put the permission question to the person: not granted, and allowed to
 * ask. It is a function so both answers are proven rather than assumed. */
internal fun shouldAskForCamera(hasPermission: Boolean, requestPermission: Boolean): Boolean =
    !hasPermission && requestPermission

/**
 * Bind the camera to the preview, as one call, and say what went wrong in enough detail to tell the
 * cases apart.
 *
 * Both live outside the composable because the effect that calls them cannot run in a JVM test - it
 * waits on a camera service - while the decision it makes and the sentence it writes can be tested
 * directly, with a binding that answers.
 */
internal fun bindCamera(
    provider: ProcessCameraProvider,
    owner: androidx.lifecycle.LifecycleOwner,
    preview: androidx.camera.view.PreviewView,
    capture: androidx.camera.core.ImageCapture,
    bindingOf: (ProcessCameraProvider) -> CameraBinding = { ProcessCameraProviderBinding(it) },
): Result<Unit> = runCatching { CameraBinder().bind(bindingOf(provider), owner, preview, capture) }

/** The class and the cause chain, not just the message: "Not bound to a valid Camera" alone is not
 * enough to tell CameraX rejecting the use-case combination from something upstream of it. */
internal fun cameraErrorText(t: Throwable): String =
    "${t.javaClass.name}: ${t.message} <- ${t.cause?.javaClass?.name}: ${t.cause?.message}"

/**
 * The camera knobs, as one value.
 *
 * A phone answers these for itself; a test answers for them instead, because there is no camera
 * service to ask and no permission dialog to answer. They are one parameter rather than five
 * because every parameter of a composable becomes a change-check bit and, when it has a default, a
 * mask bit as well: five separate knobs put a block of generated code on the screen's own signature
 * line that no test can enter, and bundling them is how that block stops existing instead of being
 * excused. A test still sets one knob on its own, by naming it here.
 */
@Immutable
data class CameraDeps(
    // Whether the app may use the camera, and whether it should ask. A phone asks Android; a test
    // answers for itself and asks nothing, because there is no dialog to answer.
    val cameraPermission: (android.content.Context) -> Boolean = { ctx ->
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    },
    val requestPermission: Boolean = true,
    // Where the provider comes from. A phone asks CameraX, which completes the future when the
    // camera is up; a JVM test hands in a future that is already complete, so the callback below
    // runs for real instead of never. This is the one part of the binding that needs a camera, and
    // it is the part that is injected rather than waited for.
    val providerFuture: (android.content.Context) -> ListenableFuture<ProcessCameraProvider> = { ctx ->
        ProcessCameraProvider.getInstance(ctx)
    },
    // The shutter, as one call. A phone hands the photo to CameraX; a test hands one back without a
    // camera being there. This is the only part of taking a photo that needs hardware.
    val takePhoto: ((onSaved: (String) -> Unit, onError: (String?) -> Unit) -> Unit)? = null,
    // Where the screen starts: a phone starts unbound and the bind sets this, a test starts bound
    // because the bind is exactly what needs the camera service to exist.
    val initiallyBound: Boolean = false,
)

@Composable
fun CaptureScreen(
    title: String,
    ghostPath: String?,
    photoFile: File,
    onCaptured: (String) -> Unit,
    onCancel: () -> Unit,
    camera: CameraDeps = CameraDeps(),
) {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val imageCapture = remember { ImageCapture.Builder().build() }
    var hasPermission by remember { mutableStateOf(camera.cameraPermission(context)) }
    var error by remember { mutableStateOf<String?>(null) }
    // The shutter waits for the binding. takePicture on an unbound ImageCapture throws
    // "Not bound to a valid Camera", and the binding is asynchronous: a fast tap on a slow
    // phone (and the instrumented test on the emulator) reaches the shutter first. That was
    // the instrumented failure, not a camera the device did not have.
    var bound by remember { mutableStateOf(camera.initiallyBound) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (shouldAskForCamera(hasPermission, camera.requestPermission)) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        val future = camera.providerFuture(context)
        future.addListener({
            bindCamera(future.get(), lifecycleOwner, previewView, imageCapture)
                .onSuccess { bound = true }
                .onFailure { error = cameraErrorText(it) }
        }, ContextCompat.getMainExecutor(context))
    }

    val shutter: (onSaved: (String) -> Unit, onError: (String?) -> Unit) -> Unit = camera.takePhoto ?: { onSaved, onError ->
        val options = ImageCapture.OutputFileOptions.Builder(photoFile).build()
        imageCapture.takePicture(
            options,
            Executors.newSingleThreadExecutor(),
            PhotoSavedCallback(photoFile, onSaved, onError),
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
        error?.let {
            Text("Camera error: $it", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
        }
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterStart)) {
                Text("Cancel")
            }
            Button(
                enabled = hasPermission && bound,
                onClick = { shutter(onCaptured) { error = it } },
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text("Take photo")
            }
        }
    }
}
