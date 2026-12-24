package com.vanipy.kemas

import android.content.Context
import com.vanipy.kemas.data.SampleData
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.data.deletePhotos
import com.vanipy.kemas.demo.DemoData
import com.vanipy.kemas.demo.DemoMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** The bundled sample check, the demo switch, and the made-up zone it shows. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SampleAndDemoTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun store() = Store(File(tmp.root, "db.json"))

    @Test
    fun `the sample check is seeded once with its photo copied out`() {
        val store = store()
        val photos = tmp.newFolder("photos")

        SampleData.seed(context, store, photos)

        assertEquals(1, store.areas().size)
        assertEquals("Kitchen sink (sample)", store.areas().first().name)
        val session = store.sessionsFor(store.areas().first().id).single()
        assertTrue("it is marked as a sample", session.sample)
        assertTrue("the photo is copied into the app's own folder", File(session.beforePath).exists())
    }

    @Test
    fun `a store that already has an area is left alone`() {
        val store = store()
        store.addArea("Kitchen")
        val photos = tmp.newFolder("photos")

        SampleData.seed(context, store, photos)

        assertEquals(1, store.areas().size)
        assertEquals("Kitchen", store.areas().first().name)
    }

    @Test
    fun `a photo already copied is not copied again`() {
        val store = store()
        val photos = tmp.newFolder("photos")
        val existing = File(photos, "sample-sink-before.jpg")
        existing.writeText("already here")

        SampleData.seed(context, store, photos)

        assertEquals("already here", existing.readText())
        assertEquals(1, store.sessionsFor(store.areas().first().id).size)
    }

    @Test
    fun `a deleted sample area does not come back on the next launch`() {
        val store = store()
        val photos = tmp.newFolder("photos")
        SampleData.seed(context, store, photos)

        deletePhotos(store.deleteArea(store.areas().single().id))
        SampleData.seed(context, store, photos)

        assertTrue("the sample you deleted stays deleted", store.areas().isEmpty())
    }

    @Test
    fun `demo mode is off until it is turned on, and says so`() {
        assertFalse(DemoMode.isOn(context))

        DemoMode.set(context, true)

        assertTrue(DemoMode.isOn(context))

        DemoMode.set(context, false)

        assertFalse(DemoMode.isOn(context))
    }

    @Test
    fun `the made-up zone is a fixed, labelled set of numbers`() {
        assertEquals("Kitchen sink", DemoData.ZONE)
        assertEquals(3, DemoData.DONE)
        assertEquals(5, DemoData.TOTAL)
        assertEquals(2, DemoData.STREAK_DAYS)
        assertEquals("demo-sink-before.jpg", DemoData.BEFORE_ASSET)
        assertEquals("demo-sink-after.jpg", DemoData.AFTER_ASSET)
    }
}
