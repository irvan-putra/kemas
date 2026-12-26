package com.vanipy.kemas.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The photo that arrives too late.
 *
 * Bombadil's Android driver found this on the emulator (issue #6): leave the camera screen before
 * the shutter answers, and the callback that arrives afterwards pops a screen that is no longer
 * the camera's. At Home it pops Home itself, the stack empties, and the next recomposition reads
 * `last()` on nothing:
 *
 *     java.util.NoSuchElementException: List is empty.
 *       at com.vanipy.kemas.ui.AppKt.App(App.kt:109)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LateCaptureTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun app(store: Store, photos: File, stack: MutableList<Screen>) {
        compose.setContent { App(store = store, photosDir = photos, stack = stack) }
        compose.waitForIdle()
    }

    @Test
    fun `a photo that arrives while Home is the only screen leaves Home alone`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val stack = mutableStateListOf<Screen>(Screen.Home)
        app(store, tmp.newFolder("photos"), stack)

        // The camera's callback, arriving after the person left the camera screen for good.
        captureBeforeDone(store, area.id, "/photos/late.jpg", stack) {}

        compose.waitForIdle()
        assertEquals("Home is still the screen", listOf<Screen>(Screen.Home), stack.toList())
        compose.onNodeWithText("Area name (e.g. desk)").assertIsDisplayed()
        assertTrue("a photo nobody waited for starts no check", store.sessionsFor(area.id).isEmpty())
    }

    @Test
    fun `a photo that arrives after Cancel starts no check and stays on the area`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val stack = mutableStateListOf<Screen>(Screen.Home)
        app(store, tmp.newFolder("photos"), stack)

        compose.onNodeWithText("Desk").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Start a check - take BEFORE photo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()

        captureBeforeDone(store, area.id, "/photos/late.jpg", stack) {}

        compose.waitForIdle()
        assertEquals("still on the area", Screen.AreaDetail(area.id), stack.last())
        assertTrue("a cancelled capture starts no check", store.sessionsFor(area.id).isEmpty())
        compose.onNodeWithText("Start a check - take BEFORE photo").assertIsDisplayed()
    }
}
