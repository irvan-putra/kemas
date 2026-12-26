package com.vanipy.kemas.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.vanipy.kemas.analysis.ClutterCounter
import com.vanipy.kemas.analysis.DiffEngine
import com.vanipy.kemas.analysis.VerdictMaker
import com.vanipy.kemas.data.Area
import com.vanipy.kemas.data.Session
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.data.deletePhotos
import com.vanipy.kemas.demo.DemoMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface Screen {
    data object Home : Screen
    data class AreaDetail(val areaId: String) : Screen
    data class CaptureBefore(val areaId: String) : Screen
    data class CaptureAfter(val sessionId: String) : Screen
    data class Verdict(val sessionId: String) : Screen
}

/** One safe area around every screen, including camera controls and the keyboard. */
/**
 * What the app does when the shutter delivers a photo. These live outside the composable because on
 * a phone the camera is what calls them, and a test can call them directly instead of waiting for a
 * camera that a JVM does not have.
 */
internal fun captureBeforeDone(
    store: Store,
    areaId: String,
    path: String,
    stack: MutableList<Screen>,
    onChanged: () -> Unit,
) {
    store.createSession(areaId, path)
    onChanged()
    stack.removeAt(stack.lastIndex)
}

/** Off a capture screen whose check is gone: back to where the person came from. */
internal fun leaveCapture(stack: MutableList<Screen>) {
    stack.removeAt(stack.lastIndex)
}

internal fun captureAfterDone(sessionId: String, stack: MutableList<Screen>, onChanged: () -> Unit) {
    onChanged()
    stack.removeAt(stack.lastIndex)
    stack.add(Screen.Verdict(sessionId))
}

@Composable
fun AppSafeArea(
    insets: WindowInsets = WindowInsets.safeDrawing.union(WindowInsets.ime),
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(insets)) { content() }
}

@Composable
fun App(
    store: Store,
    photosDir: File,
    // The shutter, passed through to the capture screens. A phone leaves it null and CameraX takes
    // the photo; a test hands one back, so the screens after a capture can be walked without a camera.
    capture: ((onSaved: (String) -> Unit, onError: (String?) -> Unit) -> Unit)? = null,
    startBound: Boolean = false,
    // Whether the camera may be used, and whether the screen should ask. A phone asks Android; a
    // test answers for itself, because there is no dialog to answer.
    cameraPermission: (android.content.Context) -> Boolean = { ctx ->
        androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    },
    requestPermission: Boolean = true,
) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    // Bumped whenever the store changes so lists re-read.
    var version by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    var demoOn by remember { mutableStateOf(DemoMode.isOn(context)) }

    BackHandler(enabled = stack.size > 1) { stack.removeAt(stack.lastIndex) }

    when (val screen = stack.last()) {
        Screen.Home -> HomeScreen(
            store = store,
            version = version,
            onOpenArea = { stack.add(Screen.AreaDetail(it)) },
            onAreaAdded = { version++ },
            onAreaDeleted = { version++ },
            demoOn = demoOn,
            onToggleDemo = {
                DemoMode.set(context, !demoOn)
                demoOn = !demoOn
            },
        )
        is Screen.AreaDetail -> AreaScreen(
            store = store,
            areaId = screen.areaId,
            version = version,
            onTakeBefore = { stack.add(Screen.CaptureBefore(screen.areaId)) },
            onTakeAfter = { sessionId -> stack.add(Screen.CaptureAfter(sessionId)) },
            onOpenSession = { stack.add(Screen.Verdict(it)) },
            onChanged = { version++ },
        )
        is Screen.CaptureBefore -> CaptureScreen(
            title = "Take the BEFORE photo",
            ghostPath = null,
            photoFile = File(photosDir, "before-${System.currentTimeMillis()}.jpg"),
            onCaptured = { path -> captureBeforeDone(store, screen.areaId, path, stack) { version++ } },
            onCancel = { stack.removeAt(stack.lastIndex) },
            camera = CameraDeps(
                cameraPermission = cameraPermission,
                requestPermission = requestPermission,
                takePhoto = capture,
                initiallyBound = startBound,
            ),
        )
        is Screen.CaptureAfter -> {
            val session = store.session(screen.sessionId)
            if (session == null) {
                CaptureWithoutSession(stack)
            } else {
                CaptureScreen(
                    title = "Take the AFTER photo from the same spot",
                    ghostPath = session.beforePath,
                    photoFile = File(photosDir, "after-${session.id}.jpg"),
                    onCaptured = { captureAfterDone(session.id, stack) { version++ } },
                    onCancel = { stack.removeAt(stack.lastIndex) },
                    camera = CameraDeps(
                        cameraPermission = cameraPermission,
                        requestPermission = requestPermission,
                        takePhoto = capture,
                        initiallyBound = startBound,
                    ),
                )
            }
        }
        is Screen.Verdict -> VerdictScreen(
            store = store,
            photosDir = photosDir,
            sessionId = screen.sessionId,
            afterPathPending = File(photosDir, "after-${screen.sessionId}.jpg").takeIf { it.exists() }?.absolutePath,
            onDone = {
                version++
                stack.removeAt(stack.lastIndex)
            },
        )
    }
}

/**
 * The arm for a capture screen whose session is gone: leave the screen, once.
 *
 * It is a named composable rather than an effect written inline, so a JVM test can compose the arm
 * itself and enter the code the compiler writes around an effect. The decision it makes is still
 * [leaveCapture], which a test can also call directly.
 */
@Composable
internal fun CaptureWithoutSession(stack: MutableList<Screen>) {
    androidx.compose.runtime.LaunchedEffect(Unit) { leaveCapture(stack) }
}

@Composable
fun HomeScreen(
    store: Store,
    version: Int,
    onOpenArea: (String) -> Unit,
    onAreaAdded: () -> Unit,
    onAreaDeleted: () -> Unit = {},
    demoOn: Boolean = false,
    onToggleDemo: () -> Unit = {},
) {
    var newArea by remember { mutableStateOf("") }
    var areaToDelete by remember { mutableStateOf<Area?>(null) }
    val areas = remember(version) { store.areas() }
    val streak = remember(version) { store.streakDays() }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("kemas", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            if (streak > 0) "Streak: $streak day${if (streak == 1) "" else "s"}" else "No streak yet - finish a before/after check.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (demoOn) {
            Spacer(Modifier.height(4.dp))
            Text(
                "DEMO - the widget shows a made-up zone with generic photos, not your real checks",
                color = Color(0xFFB42828),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = onToggleDemo) {
            Text(
                if (demoOn) "Widget demo data: ON (made-up) - tap to switch back"
                else "Widget demo data: OFF - tap to show a made-up zone"
            )
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(areas, key = { it.id }) { area ->
                Card(modifier = Modifier.fillMaxWidth().clickable { onOpenArea(area.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            area.name,
                            modifier = Modifier.weight(1f).padding(vertical = 16.dp),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        // The button takes its own press, so pressing it does not open the area.
                        TextButton(onClick = { areaToDelete = area }) { Text("Delete") }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = newArea,
                onValueChange = { newArea = it },
                label = { Text("Area name (e.g. desk)") },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
            Button(
                onClick = {
                    if (newArea.isNotBlank()) {
                        store.addArea(newArea)
                        newArea = ""
                        onAreaAdded()
                    }
                },
                modifier = Modifier.align(androidx.compose.ui.Alignment.CenterVertically),
            ) { Text("Add") }
        }
    }
    areaToDelete?.let { area ->
        val checks = remember(area.id, version) { store.sessionsFor(area.id).size }
        DeleteConfirmDialog(
            title = "Delete ${area.name}?",
            message = areaDeleteMessage(checks),
            onConfirm = {
                areaToDelete = null
                deletePhotos(store.deleteArea(area.id))
                onAreaDeleted()
            },
            onDismiss = { areaToDelete = null },
        )
    }
}

/**
 * The heading an area screen shows. It is a plain function so the fallback for an area that is not
 * there can be proven without composing the screen, which does not settle on the CI runner.
 */
internal fun areaHeading(area: Area?): String = area?.name ?: "Area"

@Composable
fun AreaScreen(
    store: Store,
    areaId: String,
    version: Int,
    onTakeBefore: () -> Unit,
    onTakeAfter: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onChanged: () -> Unit = {},
) {
    val area = remember(areaId, version) { store.areas().firstOrNull { it.id == areaId } }
    val sessions = remember(areaId, version) { store.sessionsFor(areaId) }
    val open = remember(areaId, version) { store.openSessionFor(areaId) }
    var checkToDelete by remember { mutableStateOf<Session?>(null) }
    val fmt = remember { SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(areaHeading(area), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        if (open == null) {
            Button(onClick = onTakeBefore, modifier = Modifier.fillMaxWidth()) {
                Text("Start a check - take BEFORE photo")
            }
        } else {
            var showSampleConfirm by remember { mutableStateOf(false) }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (open.sample) {
                        Text("Sample check", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "This check uses your volunteered sink photo as its BEFORE image. " +
                                "It never counts toward your streak.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        Text("Check started ${fmt.format(Date(open.createdAt))}.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(4.dp))
                        Text("Finished cleaning? Take the AFTER photo from the same spot.")
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { if (open.sample) showSampleConfirm = true else onTakeAfter(open.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Take AFTER photo")
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { checkToDelete = open }) { Text("Delete this check") }
                }
            }
            if (showSampleConfirm) {
                SampleConfirmDialog(
                    onConfirm = {
                        showSampleConfirm = false
                        onTakeAfter(open.id)
                    },
                    onDismiss = { showSampleConfirm = false },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("History", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sessions.filter { it.completedAt != null }, key = { it.id }) { s ->
                Card(modifier = Modifier.fillMaxWidth().clickable { onOpenSession(s.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(vertical = 16.dp)) {
                            Text(
                                fmt.format(Date(s.completedAt!!)) + if (s.sample) " (sample)" else "",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            s.changedPercent?.let {
                                Text("Visible change: %.1f%% of the frame".format(it), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        // The button takes its own press, so pressing it does not open the check.
                        TextButton(onClick = { checkToDelete = s }) { Text("Delete") }
                    }
                }
            }
        }
    }
    checkToDelete?.let { check ->
        DeleteConfirmDialog(
            title = "Delete this check?",
            message = "Its photos are deleted from this phone with it. This cannot be undone.",
            onConfirm = {
                checkToDelete = null
                deletePhotos(listOfNotNull(store.deleteSession(check.id)))
                onChanged()
            },
            onDismiss = { checkToDelete = null },
        )
    }
}

/** What the confirm says before an area goes, with how many checks go with it. */
internal fun areaDeleteMessage(checks: Int): String = when (checks) {
    0 -> "It has no checks yet. Deleting it cannot be undone."
    1 -> "It also deletes its 1 check and its photos from this phone. This cannot be undone."
    else -> "It also deletes its $checks checks and their photos from this phone. This cannot be undone."
}

/** The one question asked before anything is deleted: a title, what goes with it, and two answers. */
@Composable
fun DeleteConfirmDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete it") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * Everything the result screen does once the after photo exists: compare the two pictures, write the
 * overlay, ask the counter, and record the finished check.
 *
 * It is a function rather than the body of an effect because an effect cannot run in a JVM test, and
 * every decision in here can: the decode, the crop, the mask, the percentage, the overlay and the
 * record it leaves in the store. Only the counter's own model needs a phone.
 */
internal class Comparison(val overlay: Bitmap, val verdict: String?, val clutter: String?)

internal fun compareAndRecord(
    store: Store,
    photosDir: File,
    sessionId: String,
    beforePath: String,
    afterPath: String,
    appContext: android.content.Context,
    makeCounter: (android.content.Context) -> ClutterCounter,
    dim: Int = 512,
): Comparison {
    val before = Bitmaps.decode(beforePath, dim)
    val afterRaw = Bitmaps.decode(afterPath, dim)
    val after = Bitmaps.cropTo(afterRaw, before.width, before.height)
    val mask = DiffEngine.changeMask(Bitmaps.pixels(before), Bitmaps.pixels(after))
    val percent = DiffEngine.changedPercent(mask)
    val overlayBitmap = Bitmaps.fromPixels(
        DiffEngine.overlay(Bitmaps.pixels(after), mask),
        after.width,
        after.height,
    )
    val overlayFile = File(photosDir, "overlay-$sessionId.jpg")
    overlayFile.outputStream().use { overlayBitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    var verdictText: String? = null
    val summary = runCatching {
        val counter = makeCounter(appContext)
        try {
            val beforeCounts = counter.countRelevant(before)
            val afterCounts = counter.countRelevant(after)
            verdictText = VerdictMaker.make(percent, beforeCounts, afterCounts)
            formatClutter(beforeCounts, afterCounts)
        } finally {
            counter.close()
        }
    }.getOrNull()
    store.completeSession(sessionId, afterPath, overlayFile.absolutePath, percent, verdictText, summary)
    return Comparison(overlayBitmap, verdictText, summary)
}

@Composable
fun VerdictScreen(
    store: Store,
    photosDir: File,
    sessionId: String,
    afterPathPending: String?,
    onDone: () -> Unit,
    // The counter is a parameter so a test can hand it a model that answers, instead of the
    // bundled TensorFlow Lite one, which a JVM cannot load.
    makeCounter: (android.content.Context) -> ClutterCounter = { ClutterCounter(it) },
) {
    var session by remember(sessionId) { mutableStateOf(store.session(sessionId)) }
    var working by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf<Bitmap?>(null) }
    var clutter by remember { mutableStateOf<String?>(null) }
    var verdict by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val appContext = LocalContext.current.applicationContext

    androidx.compose.runtime.LaunchedEffect(afterPathPending) {
        val afterPath = afterPathPending ?: return@LaunchedEffect
        val current = store.session(sessionId) ?: return@LaunchedEffect
        if (current.completedAt != null || working) return@LaunchedEffect
        working = true
        withContext(Dispatchers.Default) {
            runCatching {
                compareAndRecord(store, photosDir, sessionId, current.beforePath, afterPath, appContext, makeCounter)
            }.onSuccess {
                overlay = it.overlay
                verdict = it.verdict
                clutter = it.clutter
            }.onFailure { error = it.message }
        }
        session = store.session(sessionId)
        working = false
    }

    val overlayFromDisk = rememberBitmap(session?.overlayPath, 768)
    val shownOverlay = overlay ?: overlayFromDisk

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Result", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        when {
            working -> Text("Comparing photos on this phone...")
            error != null -> Text("Comparison failed: $error", color = MaterialTheme.colorScheme.error)
            shownOverlay != null -> {
                Image(
                    bitmap = shownOverlay.asImageBitmap(),
                    contentDescription = "Changed regions highlighted",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                Spacer(Modifier.height(8.dp))
                session?.changedPercent?.let {
                    Text("Visible change: %.1f%% of the frame".format(it), style = MaterialTheme.typography.titleMedium)
                }
                val verdictText = verdict ?: session?.verdict
                verdictText?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.titleSmall)
                }
                val clutterText = clutter ?: session?.clutterSummary
                clutterText?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Counts recognizable objects only - it does not see dust, wiping, or everything else.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Red marks what visibly changed between your photos. That is a visual aid, not a cleanliness judgment.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            else -> Text("No comparison available yet.")
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
    }
}


/** Human-readable before/after tally of goal-relevant detected objects. */
fun formatClutter(before: Map<String, Int>, after: Map<String, Int>): String {
    val keys = (before.keys + after.keys).toSortedSet()
    if (keys.isEmpty()) return "Items detected: none of the tracked object types in either photo."
    val beforeTotal = before.values.sum()
    val afterTotal = after.values.sum()
    val lines = keys.map { k -> "$k: ${before[k] ?: 0} -> ${after[k] ?: 0}" }
    return "Items detected: $beforeTotal before -> $afterTotal after (" + lines.joinToString(", ") + ")"
}


@Composable
fun SampleConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Use the sample BEFORE photo?") },
        text = {
            Text(
                "Your AFTER photo will be compared against the sample sink photo you sent. " +
                    "Start a real check instead if you want your own BEFORE photo."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Use sample") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
