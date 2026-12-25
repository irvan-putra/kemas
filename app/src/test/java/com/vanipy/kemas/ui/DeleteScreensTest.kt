package com.vanipy.kemas.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Deleting from the screens: what each one offers, what it asks first, and what it takes with it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeleteScreensTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = Store(File(tmp.root, "data.json"))

    private fun photo(name: String): File = File(tmp.root, name).apply { writeText("pixels") }

    @Test
    fun `the area list asks before an area goes and a no keeps it`() {
        val store = store()
        store.addArea("Kitchen")
        var deleted = 0
        compose.setContent {
            HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = {}, onAreaDeleted = { deleted++ })
        }

        compose.onNodeWithText("Delete").performClick()

        compose.onNodeWithText("Delete Kitchen?").assertIsDisplayed()
        compose.onNodeWithText("It has no checks yet. Deleting it cannot be undone.").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(0, deleted)
        assertEquals(listOf("Kitchen"), store.areas().map { it.name })
    }

    @Test
    fun `confirming takes the area, its checks and their photos`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val before = photo("before.jpg")
        val session = store.createSession(area.id, before.absolutePath)
        var deleted = 0
        compose.setContent {
            HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = {}, onAreaDeleted = { deleted++ })
        }

        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("It also deletes its 1 check and its photos from this phone. This cannot be undone.")
            .assertIsDisplayed()
        compose.onNodeWithText("Delete it").performClick()

        assertEquals(1, deleted)
        assertTrue("the area is gone", store.areas().isEmpty())
        assertNull("and its check with it", store.session(session.id))
        assertFalse("and the photo it held", before.exists())
    }

    @Test
    fun `the area question counts the checks that go with it`() {
        val store = store()
        val area = store.addArea("Kitchen")
        store.createSession(area.id, "/photos/one.jpg")
        store.createSession(area.id, "/photos/two.jpg")
        // No callback passed: the screen's own default has to be enough to delete with.
        compose.setContent {
            HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = {})
        }

        compose.onNodeWithText("Delete").performClick()

        compose.onNodeWithText("It also deletes its 2 checks and their photos from this phone. This cannot be undone.")
            .assertIsDisplayed()

        compose.onNodeWithText("Delete it").performClick()

        assertTrue(store.areas().isEmpty())
    }

    @Test
    fun `a finished check is deleted from the history after a confirm`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val before = photo("before.jpg")
        val after = photo("after.jpg")
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(session.id, after.absolutePath, null, 12.5f, null)
        var changed = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AreaScreen(
                store = store, areaId = area.id, version = 0,
                onTakeBefore = {}, onTakeAfter = {}, onOpenSession = {}, onChanged = { changed++ },
            )
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText("Delete").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Delete this check?").assertIsDisplayed()
        compose.onNodeWithText("Its photos are deleted from this phone with it. This cannot be undone.")
            .assertIsDisplayed()
        compose.onNodeWithText("Delete it").performClick()

        assertEquals(1, changed)
        assertNull(store.session(session.id))
        assertFalse("the before photo", before.exists())
        assertFalse("the after photo", after.exists())
    }

    @Test
    fun `turning down the check delete keeps the check and its photos`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val before = photo("before.jpg")
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(session.id, "/photos/after.jpg", null, 4f, null)
        var changed = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AreaScreen(
                store = store, areaId = area.id, version = 0,
                onTakeBefore = {}, onTakeAfter = {}, onOpenSession = {}, onChanged = { changed++ },
            )
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText("Delete").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Cancel").performClick()
        compose.mainClock.advanceTimeBy(1_000)

        assertEquals(0, changed)
        assertEquals(session.id, store.session(session.id)?.id)
        assertTrue(before.exists())
    }

    @Test
    fun `a check still waiting for its after photo can be deleted`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val before = photo("before.jpg")
        val session = store.createSession(area.id, before.absolutePath)
        // The clock is the test's, not the rule's: an animation that has not settled must not
        // decide whether this test can press a button.
        compose.mainClock.autoAdvance = false
        // No callback passed: the screen's own default has to be enough to delete with.
        compose.setContent {
            AreaScreen(
                store = store, areaId = area.id, version = 0,
                onTakeBefore = {}, onTakeAfter = {}, onOpenSession = {},
            )
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText("Delete this check").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Delete it").performClick()
        compose.mainClock.advanceTimeBy(1_000)

        assertNull(store.session(session.id))
        assertFalse(before.exists())
    }

    @Test
    fun `the whole app drops a deleted area from the list`() {
        val store = store()
        val photos = tmp.newFolder("photos")
        store.addArea("Kitchen")
        compose.setContent { App(store = store, photosDir = photos) }
        compose.waitForIdle()

        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete it").performClick()
        compose.waitForIdle()

        assertTrue(store.areas().isEmpty())
        compose.onNodeWithText("Delete Kitchen?").assertDoesNotExist()
    }

    @Test
    fun `the whole app redraws after a check is deleted from an area`() {
        val store = store()
        val photos = tmp.newFolder("photos")
        val before = photo("before.jpg")
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(session.id, "/photos/after.jpg", null, 7.5f, null)
        compose.setContent { App(store = store, photosDir = photos) }
        compose.waitForIdle()

        compose.onNodeWithText("Kitchen").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete it").performClick()
        compose.waitForIdle()

        assertNull(store.session(session.id))
        assertFalse(before.exists())
        compose.onNodeWithText("Visible change: 7.5% of the frame").assertDoesNotExist()
        compose.onNodeWithText("Start a check - take BEFORE photo").assertIsDisplayed()
    }
}
