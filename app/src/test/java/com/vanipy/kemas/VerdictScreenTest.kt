package com.vanipy.kemas

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.ui.CompositionTracingRule
import com.vanipy.kemas.ui.VerdictScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/**
 * The result screen, with real photos: the comparison runs on this phone, so the test hands it two
 * images that differ and reads what the store ends up with.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VerdictScreenTest {
    @get:Rule(order = 0)
    val tracing = CompositionTracingRule()
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun image(name: String, paint: (Bitmap) -> Unit): File {
        val bmp = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF000000.toInt())
        paint(bmp)
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    private fun store() = Store(File(tmp.root, "data.json"))

    /** The comparison runs off the main thread; let it finish before reading the store. */
    private fun await(store: Store, sessionId: String): com.vanipy.kemas.data.Session {
        repeat(100) {
            ShadowLooper.shadowMainLooper().idle()
            compose.settle()
            val now = store.session(sessionId)!!
            if (now.completedAt != null || now.afterPath != null) return now
            Thread.sleep(50)
        }
        return store.session(sessionId)!!
    }

    @Test
    fun `a photo pair is compared, written down and shown`() {
        val store = store()
        val photos = tmp.newFolder("photos")
        val before = image("before.png") { }
        val after = image("after.png") { bmp ->
            for (x in 0 until 64) for (y in 0 until 24) bmp.setPixel(x, y, 0xFFFFFFFF.toInt())
        }
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, before.absolutePath)
        var done = 0

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = photos,
                sessionId = session.id,
                afterPathPending = after.absolutePath,
                onDone = { done++ },
            )
        }
        val saved = await(store, session.id)
        assertNotNull("the check is completed", saved.completedAt)
        assertTrue("half the frame changed: " + saved.changedPercent, saved.changedPercent!! > 10f)
        assertTrue("an overlay was written", File(saved.overlayPath!!).exists())
        compose.onNodeWithText("Result").assertIsDisplayed()
        compose.onNodeWithText("Red marks what visibly changed between your photos. That is a visual aid, not a cleanliness judgment.")
            .assertIsDisplayed()
        compose.press("Done")
        assertEquals(1, done)
    }

    @Test
    fun `a check with no after photo yet says there is no comparison`() {
        val store = store()
        val photos = tmp.newFolder("photos")
        val before = image("before.png") { }
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, before.absolutePath)

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = photos,
                sessionId = session.id,
                afterPathPending = null,
                onDone = {},
            )
        }
        compose.settle()

        compose.onNodeWithText("No comparison available yet.").assertIsDisplayed()
    }

    @Test
    fun `a comparison that cannot read its photos says so rather than pretending`() {
        val store = store()
        val photos = tmp.newFolder("photos")
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, File(tmp.root, "not-a-photo.jpg").absolutePath)

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = photos,
                sessionId = session.id,
                afterPathPending = File(tmp.root, "also-not-a-photo.jpg").absolutePath,
                onDone = {},
            )
        }
        compose.settle()

        compose.onNodeWithText("Comparison failed:", substring = true).assertIsDisplayed()
        assertEquals("nothing is marked complete", null, store.session(session.id)!!.completedAt)
    }

    @Test
    fun `a finished check shows what was already decided for it`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val before = image("before.png") { }
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(
            session.id,
            before.absolutePath,
            before.absolutePath,
            12.5f,
            "Mostly clear - the counter is right",
            "3 recognizable objects",
        )
        var done = 0

        // The check is already complete and an after photo is still being handed over: the screen
        // must not start a second comparison, and it must show what the first one decided.
        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = tmp.root,
                sessionId = session.id,
                afterPathPending = before.absolutePath,
                onDone = { done++ },
            )
        }
        compose.settle()

        compose.onNodeWithText("Mostly clear - the counter is right").assertIsDisplayed()
        compose.onNodeWithText("3 recognizable objects").assertIsDisplayed()
        compose.onNodeWithText("Visible change: 12.5% of the frame").assertIsDisplayed()
        assertEquals("no second comparison was run", 12.5f, store.session(session.id)!!.changedPercent!!, 0.001f)
    }
}
