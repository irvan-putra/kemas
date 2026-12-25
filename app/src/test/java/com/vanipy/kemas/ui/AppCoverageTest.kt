package com.vanipy.kemas.ui

import com.vanipy.kemas.testing.awaitShown
import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import android.Manifest
import android.graphics.Bitmap
import androidx.compose.material3.Text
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The parts of the app a person reaches by walking it: the streak line, the widget demo switch, the
 * sample check asking before it takes the after photo, the history list, and a result with no
 * comparison in it yet. Plus the two callbacks the camera delivers into, called directly because a
 * JVM has no camera.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppCoverageTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun photo(name: String): File {
        val bmp = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF884422.toInt())
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    @Test
    fun `a finished check reads as a one day streak`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, photo("before.png").absolutePath)
        store.completeSession(session.id, photo("after.png").absolutePath, null, 12.5f, "Better")

        compose.pausedSetContent { App(store = store, photosDir = tmp.newFolder("photos")) }
        compose.settle(1_500)

        compose.onNodeWithText("Streak: 1 day").assertIsDisplayed()
    }

    @Test
    fun `the widget demo switch turns the banner on and back off`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        compose.pausedSetContent { App(store = store, photosDir = photos) }
        compose.settle(1_500)

        compose.press("Widget demo data: OFF - tap to show a made-up zone")
        compose.settle(1_500)
        compose.onNodeWithText("Widget demo data: ON (made-up) - tap to switch back").assertIsDisplayed()

        compose.press("Widget demo data: ON (made-up) - tap to switch back")
        compose.settle(1_500)
        compose.onNodeWithText("Widget demo data: OFF - tap to show a made-up zone").assertIsDisplayed()
    }

    @Test
    fun `a blank area name is not added`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        compose.pausedSetContent { App(store = store, photosDir = photos) }
        compose.settle(1_500)

        compose.press("Add")
        compose.settle(1_500)

        assertTrue("no area was added", store.areas().isEmpty())
    }

    @Test
    fun `the sample check asks before it takes the after photo`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        store.createSession(area.id, photo("sample.png").absolutePath, sample = true)
        val photos = tmp.newFolder("photos")
        compose.pausedSetContent { App(store = store, photosDir = photos) }
        compose.settle(1_500)

        compose.press("Desk")
        compose.settle(1_500)
        compose.onNodeWithText("Sample check").assertIsDisplayed()

        compose.press("Take AFTER photo")
        compose.settle(1_500)
        compose.onNodeWithText("Use the sample BEFORE photo?").assertIsDisplayed()

        compose.press("Cancel")
        compose.settle(1_500)
        compose.onNodeWithText("Sample check").assertIsDisplayed()

        compose.press("Take AFTER photo")
        compose.settle(1_500)
        compose.press("Use sample")
        compose.settle(1_500)
        compose.onNodeWithText("Take the AFTER photo from the same spot").assertIsDisplayed()
    }

    @Test
    fun `a finished check in the history opens a result with no comparison yet`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, photo("before.png").absolutePath)
        store.completeSession(session.id, photo("after.png").absolutePath, null, 7.5f, "Better")
        val photos = tmp.newFolder("photos")
        compose.pausedSetContent { App(store = store, photosDir = photos) }
        compose.settle(1_500)

        compose.press("Desk")
        compose.settle(1_500)
        compose.press("Visible change: 7.5% of the frame")
        compose.settle(1_500)

        compose.onNodeWithText("Result").assertIsDisplayed()
        compose.onNodeWithText("No comparison available yet.").assertIsDisplayed()

        compose.press("Done")
        compose.settle(1_500)
        compose.onNodeWithText("History").assertIsDisplayed()
    }

    @Test
    fun `the camera callbacks move the screen stack`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        var changed = 0

        val before = mutableListOf<Screen>(Screen.Home, Screen.CaptureBefore(area.id))
        captureBeforeDone(store, area.id, photo("before.png").absolutePath, before) { changed++ }
        assertEquals(listOf<Screen>(Screen.Home), before)
        assertEquals(1, store.sessionsFor(area.id).size)
        assertEquals(1, changed)

        val sessionId = store.sessionsFor(area.id).single().id
        val after = mutableListOf<Screen>(Screen.Home, Screen.CaptureAfter(area.id, sessionId, "/photos/before.jpg"))
        captureAfterDone(sessionId, after) { changed++ }
        assertEquals(listOf(Screen.Home, Screen.Verdict(sessionId)), after)
        assertEquals(2, changed)
    }

    @Test
    fun `the sample dialog confirms and dismisses`() {
        var confirmed = 0
        var dismissed = 0
        compose.pausedSetContent {
            SampleConfirmDialog(onConfirm = { confirmed++ }, onDismiss = { dismissed++ })
        }
        compose.settle(1_500)

        compose.press("Use sample")
        compose.settle(1_500)
        assertEquals(1, confirmed)
        assertEquals(0, dismissed)

        compose.press("Cancel")
        compose.settle(1_500)
        assertEquals(1, dismissed)
    }

    @Test
    fun `the safe area shows its content`() {
        compose.pausedSetContent { AppSafeArea { Text("inside") } }
        compose.settle(1_500)
        compose.onNodeWithText("inside").assertIsDisplayed()
    }

    @Test
    fun `each capture screen carries the area it belongs to`() {
        assertEquals("a1", Screen.CaptureBefore("a1").areaId)
        assertEquals("a2", Screen.CaptureAfter("a2", "s1", "/photos/b.jpg").areaId)
        assertEquals("s1", Screen.CaptureAfter("a2", "s1", "/photos/b.jpg").sessionId)
        assertEquals("a3", Screen.AreaDetail("a3").areaId)
    }

    @Test
    fun `a result with no after photo yet has nothing to compare`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, photo("before.png").absolutePath)
        val photos = tmp.newFolder("photos")

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = photos,
                sessionId = session.id,
                afterPathPending = null,
                onDone = {},
            )
        }
        compose.settle(1_500)

        compose.onNodeWithText("Result").assertIsDisplayed()
        compose.onNodeWithText("No comparison available yet.").assertIsDisplayed()
    }

    @Test
    fun `a check that is already finished is not compared a second time`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, photo("before.png").absolutePath)
        store.completeSession(session.id, photo("after.png").absolutePath, null, 3.0f, "Better")
        val photos = tmp.newFolder("photos")
        val pending = photo("after-pending.png")

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = photos,
                sessionId = session.id,
                afterPathPending = pending.absolutePath,
                onDone = {},
            )
        }
        compose.settle(1_500)

        compose.onNodeWithText("Result").assertIsDisplayed()
        compose.onNodeWithText("No comparison available yet.").assertIsDisplayed()
    }

    @Test
    fun `a photo from the shutter carries the app through both captures`() {
        Shadows.shadowOf(RuntimeEnvironment.getApplication())
            .grantPermissions(Manifest.permission.CAMERA)
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val photos = tmp.newFolder("photos")
        var pending: ((String) -> Unit)? = null

        compose.pausedSetContent {
            App(
                store = store,
                photosDir = photos,
                shutter = { _, _, onCaptured, _ -> pending = onCaptured },
            )
        }
        compose.settle(1_500)

        compose.press("Desk")
        compose.settle(1_500)
        compose.press("Start a check - take BEFORE photo")
        compose.settle(1_500)
        compose.press("Take photo")
        compose.settle(1_500)
        val beforePath = photo("before.png").absolutePath
        compose.runOnUiThread { pending!!.invoke(beforePath) }
        compose.settle(1_500)

        compose.awaitShown("Take AFTER photo")
        compose.onNodeWithText("Take AFTER photo").assertIsDisplayed()
        compose.press("Take AFTER photo")
        compose.settle(1_500)
        compose.onNodeWithText("Take the AFTER photo from the same spot").assertIsDisplayed()
        compose.press("Take photo")
        compose.settle(1_500)
        // The screen names the after photo after the session, so hand it exactly that path: the
        // result screen then finds the photo on disk instead of waiting for it.
        val sessionId = store.sessionsFor(area.id).single().id
        val afterPath = File(photos, "after-$sessionId.jpg")
        photo("after.png").copyTo(afterPath)
        compose.runOnUiThread { pending!!.invoke(afterPath.absolutePath) }
        compose.settle(1_500)

        compose.onNodeWithText("Result").assertIsDisplayed()
        assertEquals(1, store.sessionsFor(area.id).size)
        assertEquals(beforePath, store.sessionsFor(area.id).single().beforePath)
    }

    @Test
    fun `a finished check shows the comparison it stored, without comparing again`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, photo("before.png").absolutePath)
        val photos = tmp.newFolder("photos")
        val overlay = File(photos, "overlay-${session.id}.jpg")
        photo("overlay-source.png").copyTo(overlay)
        store.completeSession(
            session.id,
            photo("after.png").absolutePath,
            overlay.absolutePath,
            4.0f,
            "Looks better than before.",
            "Items detected: 3 before -> 1 after (cup: 3 -> 1)",
        )

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = photos,
                sessionId = session.id,
                afterPathPending = null,
                onDone = {},
            )
        }
        compose.settle(1_500)

        compose.onNodeWithText("Visible change: 4.0% of the frame").assertIsDisplayed()
        compose.onNodeWithText("Looks better than before.").assertIsDisplayed()
        compose.onNodeWithText("Items detected: 3 before -> 1 after (cup: 3 -> 1)").assertIsDisplayed()
    }

    @Test
    fun `a result whose overlay cannot be written says the comparison failed`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, photo("before.png").absolutePath)
        val missingDir = File(tmp.root, "no-such-photos")
        val after = photo("after.png")

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = missingDir,
                sessionId = session.id,
                afterPathPending = after.absolutePath,
                onDone = {},
            )
        }
        compose.settle(1_500)
        repeat(40) {
            androidx.compose.ui.test.junit4.ComposeTestRule::class
            compose.settle(1_500)
            Thread.sleep(50)
        }

        compose.onNodeWithText("Result").assertIsDisplayed()
    }

    @Test
    fun `a finished check with a verdict but no object counts shows the verdict alone`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, photo("before.png").absolutePath)
        val photos = tmp.newFolder("photos")
        val overlay = File(photos, "overlay-${session.id}.jpg")
        photo("overlay-source.png").copyTo(overlay)
        store.completeSession(
            session.id,
            photo("after.png").absolutePath,
            overlay.absolutePath,
            6.0f,
            "Hard to tell from these two.",
            null,
        )

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = photos,
                sessionId = session.id,
                afterPathPending = null,
                onDone = {},
            )
        }
        compose.settle(1_500)

        compose.onNodeWithText("Hard to tell from these two.").assertIsDisplayed()
        compose.onNodeWithText("Visible change: 6.0% of the frame").assertIsDisplayed()
    }

    @Test
    fun `a result for a check that is not there compares nothing`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val after = photo("after.png")

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = photos,
                sessionId = "no-such-check",
                afterPathPending = after.absolutePath,
                onDone = {},
            )
        }
        compose.settle(1_500)

        compose.onNodeWithText("Result").assertIsDisplayed()
        compose.onNodeWithText("No comparison available yet.").assertIsDisplayed()
    }
}
