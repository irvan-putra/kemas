package com.vanipy.kemas

import android.app.Activity
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Opening the app: what it puts on disk the first time, and that a second open keeps it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityTest {
    @Test
    fun `the first open seeds the sample check and the photos folder`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        val photos = File(activity.filesDir, "photos")
        assertTrue("photos folder exists", photos.isDirectory)
        val sample = File(photos, "sample-sink-before.jpg")
        assertTrue("the sample before photo was copied out of the assets", sample.length() > 0)

        val store = Store(File(activity.filesDir, "data.json"))
        val area = store.areas().single()
        assertEquals("Kitchen sink (sample)", area.name)
        val session = store.openSessionFor(area.id)
        assertNotNull("one open sample check", session)
        assertTrue("marked as the sample", session!!.sample)
        assertEquals(sample.absolutePath, session.beforePath)
    }

    @Test
    fun `a second open keeps the data instead of seeding again`() {
        val first = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val store = Store(File(first.filesDir, "data.json"))
        val area = store.areas().single()
        val session = store.openSessionFor(area.id)!!
        store.addArea("Desk")
        store.completeSession(session.id, session.beforePath!!, null, 1.0f, null, null)

        val second = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val reread = Store(File(second.filesDir, "data.json"))
        assertEquals("both areas are still there", 2, reread.areas().size)
        assertEquals("the sample was not seeded twice", 1, reread.areas().count { it.name.startsWith("Kitchen sink") })
        assertEquals(1, reread.sessionsFor(area.id).count { it.completedAt != null })
    }
}
