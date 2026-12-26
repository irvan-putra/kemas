package com.vanipy.kemas.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The app and the capture screen read a second time with a different change set.
 *
 * Both take a shutter and a set of callbacks, and the compiler decides whether to re-run them by
 * comparing those instances. A caller that rebuilds its callbacks - which is what a screen that
 * closes over changing data does - is the case that has to keep working, so each is drawn, changed,
 * and drawn again here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppRecomposeTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = Store(File(tmp.root, "data.json"))
    private fun photos() = File(tmp.root, "photos").apply { mkdirs() }

    @Test
    fun `the app reads again when the shutter it was given changes`() {
        val store = store()
        compose.pausedSetContent {
            var bump by remember { mutableStateOf(0) }
            // A value that changes on every composition, so the shutter below is a new instance each
            // time, the way a caller's callback is when it closes over changing data.
            val builtAt = System.nanoTime()
            TextButton(onClick = { bump++ }) { Text("bump") }
            Text("bump $bump")
            App(
                store = store,
                photosDir = photos(),
                capture = { onSaved, _ -> builtAt.let { }; onSaved("/photos/before.jpg") },
                startBound = true,
            )
        }

        compose.onNodeWithText("Area name (e.g. desk)").assertIsDisplayed()
        compose.press("bump")
        compose.settle()
        compose.onNodeWithText("bump 1").assertIsDisplayed()
        compose.onNodeWithText("Area name (e.g. desk)").assertIsDisplayed()
    }

    @Test
    fun `the capture screen reads again when the shutter it was given changes`() {
        compose.pausedSetContent {
            var bump by remember { mutableStateOf(0) }
            val builtAt = System.nanoTime()
            TextButton(onClick = { bump++ }) { Text("bump") }
            Text("bump $bump")
            CaptureScreen(
                title = "Take the BEFORE photo",
                ghostPath = null,
                photoFile = File(tmp.root, "before.jpg"),
                onCaptured = { builtAt.let { } },
                onCancel = { builtAt.let { } },
                camera = CameraDeps(
                    cameraPermission = { true },
                    requestPermission = false,
                    takePhoto = { onSaved, _ -> builtAt.let { }; onSaved("/photos/before.jpg") },
                    initiallyBound = true,
                ),
            )
        }

        compose.onNodeWithText("Take the BEFORE photo").assertIsDisplayed()
        compose.press("bump")
        compose.settle()
        compose.onNodeWithText("bump 1").assertIsDisplayed()
        compose.onNodeWithText("Take photo").assertIsDisplayed()
    }
}
