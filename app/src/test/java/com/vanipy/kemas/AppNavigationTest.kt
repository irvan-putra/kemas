package com.vanipy.kemas

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.ui.CompositionTracingRule
import com.vanipy.kemas.ui.App
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The whole app walked the way a person walks it: home, area, capture, result, back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppNavigationTest {
    @get:Rule(order = 0)
    val tracing = CompositionTracingRule()
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun photo(name: String): File {
        val bmp = Bitmap.createBitmap(48, 36, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF7A7A7A.toInt())
        for (x in 0 until 24) for (y in 0 until 36) bmp.setPixel(x, y, 0xFFFFFFFF.toInt())
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    private fun setUp(store: Store, photos: File) {
        compose.pausedSetContent { App(store = store, photosDir = photos) }
        compose.settle()
    }

    @Test
    fun `an area is added, opened and a capture cancelled back out of`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        setUp(store, photos)

        compose.onNodeWithText("kemas").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("Desk")
        compose.press("Add")
        compose.settle()
        compose.onNodeWithText("Desk").assertIsDisplayed()
        assertEquals("Desk", store.areas().single().name)

        compose.press("Desk")
        compose.settle()
        compose.press("Start a check - take BEFORE photo")
        compose.settle()
        compose.onNodeWithText("Take the BEFORE photo").assertIsDisplayed()

        compose.press("Cancel")
        compose.settle()
        compose.onNodeWithText("Start a check - take BEFORE photo").assertIsDisplayed()
        assertTrue("no session was created", store.sessionsFor(store.areas().single().id).isEmpty())
    }

    @Test
    fun `an open check goes to the after photo with the before photo behind it`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val before = photo("before.png")
        val area = store.addArea("Desk")
        store.createSession(area.id, before.absolutePath)
        setUp(store, photos)

        compose.press("Desk")
        compose.settle()
        compose.press("Take AFTER photo")
        compose.settle()
        compose.onNodeWithText("Take the AFTER photo from the same spot").assertIsDisplayed()
    }

    @Test
    fun `a sample check asks before it uses the sample photo`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val before = photo("sample.png")
        val area = store.addArea("Kitchen sink (sample)")
        store.createSession(area.id, before.absolutePath, sample = true)
        setUp(store, photos)

        compose.press("Kitchen sink (sample)")
        compose.settle()
        compose.onNodeWithText("Sample check").assertIsDisplayed()
        compose.press("Take AFTER photo")
        compose.settle()
        compose.onNodeWithText("Use the sample BEFORE photo?").assertIsDisplayed()

        compose.press("Cancel")
        compose.settle()
        compose.onNodeWithText("Use the sample BEFORE photo?").assertDoesNotExist()

        compose.press("Take AFTER photo")
        compose.settle()
        compose.press("Use sample")
        compose.settle()
        compose.onNodeWithText("Take the AFTER photo from the same spot").assertIsDisplayed()
    }

    @Test
    fun `history opens a finished check and done goes back`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val before = photo("before.png")
        val after = photo("after.png")
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(session.id, after.absolutePath, null, 12.5f, null, null)
        setUp(store, photos)

        compose.press("Desk")
        compose.settle()
        compose.onNodeWithText("History").assertIsDisplayed()
        compose.press("Visible change: 12.5% of the frame")
        compose.settle()
        compose.onNodeWithText("Result").assertIsDisplayed()
        compose.onNodeWithText("No comparison available yet.").assertIsDisplayed()

        compose.press("Done")
        compose.settle()
        compose.onNodeWithText("History").assertIsDisplayed()
    }

    @Test
    fun `the widget demo toggle says in plain words what it shows`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        setUp(store, photos)

        compose.press("Widget demo data: OFF - tap to show a made-up zone")
        compose.settle()
        compose.onNodeWithText(
            "DEMO - the widget shows a made-up zone with generic photos, not your real checks"
        ).assertIsDisplayed()

        compose.press("Widget demo data: ON (made-up) - tap to switch back")
        compose.settle()
        compose.onNodeWithText(
            "DEMO - the widget shows a made-up zone with generic photos, not your real checks"
        ).assertDoesNotExist()
    }

    @Test
    fun `a finished check starts the streak and one day reads singular`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val before = photo("before.png")
        val after = photo("after.png")
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(session.id, after.absolutePath, null, 4.0f, null, null)
        setUp(store, photos)

        compose.onNodeWithText("Streak: 1 day").assertIsDisplayed()
    }
    @Test
    fun `the after photo can be backed out of, leaving the check open`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val before = photo("before.png")
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, before.absolutePath)
        setUp(store, photos)

        compose.press("Desk")
        compose.settle()
        compose.press("Take AFTER photo")
        compose.settle()
        compose.onNodeWithText("Take the AFTER photo from the same spot").assertIsDisplayed()

        compose.press("Cancel")
        compose.settle()

        compose.onNodeWithText("Take AFTER photo").assertIsDisplayed()
        assertEquals("the check is still open", null, store.session(session.id)?.completedAt)
        assertEquals(1, store.sessionsFor(area.id).size)
    }
}
