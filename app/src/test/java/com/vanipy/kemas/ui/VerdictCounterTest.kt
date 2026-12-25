package com.vanipy.kemas.ui

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.analysis.ClutterCounter
import com.vanipy.kemas.analysis.Model
import com.vanipy.kemas.data.Session
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
import java.nio.ByteBuffer

/**
 * The comparison the result screen runs, with a model that answers. The bundled TensorFlow Lite
 * model cannot load on a JVM, so the screen takes its counter as a parameter and this test hands it
 * one that counts nothing, or one that fails - both of which the screen has to handle.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VerdictCounterTest {
    @get:Rule(order = 0)
    val tracing = CompositionTracingRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    /** A model that finds nothing: every detection score stays at zero. */
    private class QuietModel : Model {
        override fun run(input: ByteBuffer, output: Array<Array<FloatArray>>) = Unit
        override fun close() = Unit
    }

    /** A model that cannot answer at all. */
    private class BrokenModel : Model {
        override fun run(input: ByteBuffer, output: Array<Array<FloatArray>>): Unit =
            throw IllegalStateException("the model is not there")
        override fun close() = Unit
    }

    private fun photo(name: String): File {
        val bmp = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF101010.toInt())
        for (x in 0 until 32) for (y in 0 until 48) bmp.setPixel(x, y, 0xFFF0F0F0.toInt())
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    private fun seed(): Pair<Store, Session> {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Kitchen")
        return store to store.createSession(area.id, photo("before.png").absolutePath)
    }

    /**
     * Idles and settles until the given text is on screen. The comparison writes the session on a
     * background dispatcher and the screen recomposes with it afterwards, so the store being
     * written is not the same thing as the text being composed - this waits on the text.
     */
    private fun awaitShown(text: String) {
        repeat(100) {
            ShadowLooper.shadowMainLooper().idle()
            compose.settle()
            if (compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) {
                return
            }
            Thread.sleep(20)
        }
    }

    private fun await(store: Store, id: String): Session {
        repeat(100) {
            ShadowLooper.shadowMainLooper().idle()
            compose.settle()
            val now = store.session(id)!!
            if (now.completedAt != null) return now
            Thread.sleep(50)
        }
        return store.session(id)!!
    }

    @Test
    fun `a comparison with a model that finds nothing still records a verdict`() {
        val (store, session) = seed()
        val after = photo("after.png")
        val make: (Context) -> ClutterCounter = { ClutterCounter(it, QuietModel()) }

        compose.pausedSetContent {
            VerdictScreen(store, tmp.newFolder("photos"), session.id, after.absolutePath, {}, make)
        }
        val saved = await(store, session.id)

        assertNotNull("the check is completed", saved.completedAt)
        assertEquals(
            "Items detected: none of the tracked object types in either photo.",
            saved.clutterSummary,
        )
        assertTrue(
            "the verdict is written down: ${saved.verdict}",
            saved.verdict!!.startsWith("Can't assess this one"),
        )
        awaitShown("Items detected: none of the tracked object types in either photo.")
        compose.onNodeWithText("Items detected: none of the tracked object types in either photo.")
            .assertIsDisplayed()
    }

    @Test
    fun `a model that fails leaves the counts out but still finishes the check`() {
        val (store, session) = seed()
        val after = photo("after.png")
        val make: (Context) -> ClutterCounter = { ClutterCounter(it, BrokenModel()) }

        compose.pausedSetContent {
            VerdictScreen(store, tmp.newFolder("photos"), session.id, after.absolutePath, {}, make)
        }
        val saved = await(store, session.id)

        assertNotNull("the check is still completed", saved.completedAt)
        assertNull("no counts are invented", saved.clutterSummary)
        assertNull("and no verdict is invented either", saved.verdict)
    }
}
