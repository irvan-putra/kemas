package com.vanipy.kemas.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The two camera screens the app can open, walked to from a stack the test hands it: a check that
 * is no longer there, and a person who cancels the photo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppCaptureScreensTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a camera screen for a check that is gone leaves itself`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val area = store.addArea("Desk")
        val stack = mutableStateListOf<Screen>(
            Screen.Home,
            Screen.AreaDetail(area.id),
            Screen.CaptureAfter(area.id, "no-such-session"),
        )

        compose.setContent { App(store = store, photosDir = photos, stack = stack) }
        compose.waitForIdle()

        assertEquals("it pops itself rather than composing a camera for nothing", Screen.AreaDetail(area.id), stack.last())
    }

    @Test
    fun `cancelling the after photo goes back to the area with the check still open`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, "/photos/before.jpg")
        val stack = mutableStateListOf<Screen>(
            Screen.Home,
            Screen.AreaDetail(area.id),
            Screen.CaptureAfter(area.id, session.id),
        )

        compose.setContent { App(store = store, photosDir = photos, stack = stack) }
        compose.waitForIdle()
        compose.onNodeWithText("Take the AFTER photo from the same spot").assertIsDisplayed()

        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()

        assertEquals(Screen.AreaDetail(area.id), stack.last())
        assertEquals("the check is still waiting for its after photo", session.id, store.openSessionFor(area.id)?.id)
    }

    @Test
    fun `cancelling the before photo goes back to the area and starts nothing`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val area = store.addArea("Desk")
        val stack = mutableStateListOf<Screen>(
            Screen.Home,
            Screen.AreaDetail(area.id),
            Screen.CaptureBefore(area.id),
        )

        compose.setContent { App(store = store, photosDir = photos, stack = stack) }
        compose.waitForIdle()
        compose.onNodeWithText("Take the BEFORE photo").assertIsDisplayed()

        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()

        assertEquals(Screen.AreaDetail(area.id), stack.last())
        assertEquals("no check was started", 0, store.sessionsFor(area.id).size)
    }
}
