package com.vanipy.kemas.ui

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The app with a shutter that answers, walked from the home screen to a started check.
 *
 * The camera is the one thing a JVM does not have, so it is the one thing handed in: the permission
 * answer, the bound state, and the shutter itself. Everything between them is the real screen - the
 * button that is only enabled when the camera is ready, the callback that carries the path back, and
 * the store write the app does with it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CaptureWalkTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = Store(File(tmp.root, "data.json"))
    private fun photos() = File(tmp.root, "photos").apply { mkdirs() }

    @Test
    fun `a before photo handed back by the shutter becomes a check on the area`() {
        val store = store()
        var handed: String? = null
        // The permission is the platform's answer, so it is the platform that is told here rather
        // than the screen being given a different answer than a phone would give it.
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        compose.pausedSetContent {
            App(
                store = store,
                photosDir = photos(),
                capture = { onSaved, _ ->
                    handed = "/photos/before.jpg"
                    onSaved("/photos/before.jpg")
                },
                startBound = true,
                requestPermission = false,
            )
        }

        compose.onNodeWithText("Area name (e.g. desk)").performTextInput("desk")
        compose.press("Add")
        compose.settle()
        compose.press("desk")
        compose.settle()
        compose.press("Start a check - take BEFORE photo")
        compose.settle()

        compose.onNodeWithText("Take photo").assertIsEnabled()
        compose.press("Take photo")
        compose.settle()

        assertEquals("the shutter was the one asked", "/photos/before.jpg", handed)
        compose.onNodeWithText("Finished cleaning? Take the AFTER photo from the same spot.").assertIsDisplayed()
        assertEquals("the check is in the store", 1, store.sessionsFor(store.areas().single().id).size)
    }

    @Test
    fun `a shutter that cannot write says so and starts no check`() {
        val store = store()
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        compose.pausedSetContent {
            App(
                store = store,
                photosDir = photos(),
                capture = { _, onError -> onError("no space left on the phone") },
                startBound = true,
                requestPermission = false,
            )
        }

        compose.onNodeWithText("Area name (e.g. desk)").performTextInput("desk")
        compose.press("Add")
        compose.settle()
        compose.press("desk")
        compose.settle()
        compose.press("Start a check - take BEFORE photo")
        compose.settle()
        compose.press("Take photo")
        compose.settle()

        compose.onNodeWithText("Camera error: no space left on the phone").assertIsDisplayed()
        assertEquals("no check was started", 0, store.sessionsFor(store.areas().single().id).size)
    }

    @Test
    fun `an after photo handed back by the shutter finishes the check and opens the verdict`() {
        val store = store()
        var handed = 0
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        compose.pausedSetContent {
            App(
                store = store,
                photosDir = photos(),
                capture = { onSaved, _ ->
                    handed++
                    onSaved("/photos/" + if (handed == 1) "before.jpg" else "after.jpg")
                },
                startBound = true,
                requestPermission = false,
            )
        }

        compose.onNodeWithText("Area name (e.g. desk)").performTextInput("desk")
        compose.press("Add")
        compose.settle()
        compose.press("desk")
        compose.settle()
        compose.press("Start a check - take BEFORE photo")
        compose.settle()
        compose.press("Take photo")
        compose.settle()

        compose.press("Take AFTER photo")
        compose.settle()
        compose.press("Take photo")
        compose.settle()

        assertEquals("both photos came from the shutter", 2, handed)
        compose.onNodeWithText("Result").assertIsDisplayed()
        compose.press("Done")
        compose.settle()
        compose.onNodeWithText("History").assertIsDisplayed()
    }
}
