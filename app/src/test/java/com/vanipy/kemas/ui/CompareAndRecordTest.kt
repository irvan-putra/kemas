package com.vanipy.kemas.ui

import android.graphics.Bitmap
import android.graphics.Color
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The comparison the result screen runs once the after photo exists, without the screen.
 *
 * The effect that calls it cannot run in a JVM test; the work it does can, and it is the work that
 * matters: two pictures decoded and cropped to one size, the changed share measured, the overlay
 * written beside them, and the finished check recorded in the store. The counter is the one part that
 * needs the phone's own model, so it is handed in - and its failure is proven here to cost the
 * clutter summary and nothing else.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompareAndRecordTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun png(name: String, paint: (android.graphics.Canvas) -> Unit): File {
        val file = File(tmp.root, name)
        val bmp = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        paint(android.graphics.Canvas(bmp))
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    @Test
    fun `a comparison writes the overlay and records the finished check`() {
        val store = Store(File(tmp.root, "data.json"))
        val dir = File(tmp.root, "photos").apply { mkdirs() }
        val area = store.addArea("desk")
        val before = png("before.png") { it.drawColor(Color.GRAY) }
        val after = png("after.png") { c ->
            c.drawColor(Color.GRAY)
            c.drawRect(0f, 0f, 32f, 48f, android.graphics.Paint().apply { color = Color.WHITE })
        }
        val session = store.createSession(area.id, before.absolutePath)

        val result = compareAndRecord(
            store = store,
            photosDir = dir,
            sessionId = session.id,
            beforePath = before.absolutePath,
            afterPath = after.absolutePath,
            appContext = RuntimeEnvironment.getApplication(),
            makeCounter = { error("the model is not on this machine") },
        )

        assertNotNull("an overlay was built", result.overlay)
        assertTrue("and written beside the photos", File(dir, "overlay-${session.id}.jpg").exists())
        assertNull("the counter could not run, so there is no verdict", result.verdict)
        assertNull("and no clutter summary", result.clutter)

        val saved = store.session(session.id)
        assertNotNull(saved)
        assertNotNull("the check is finished", saved!!.completedAt)
        assertEquals("the after photo is recorded", after.absolutePath, saved.afterPath)
        assertTrue("the changed share was measured", (saved.changedPercent ?: 0f) > 0f)
    }
}
