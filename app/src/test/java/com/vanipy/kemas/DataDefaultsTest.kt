package com.vanipy.kemas

import com.vanipy.kemas.data.Area
import com.vanipy.kemas.data.Session
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The defaults a record gets when only the things a person typed are given. */
class DataDefaultsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `an area named by hand gets an id and a creation time`() {
        val area = Area(name = "Kitchen")

        assertTrue(area.id.isNotEmpty())
        assertTrue(area.createdAt > 0)
    }

    @Test
    fun `a session with just its area and photo is open and not a sample`() {
        val session = Session(areaId = "a1", beforePath = "/photos/before.jpg")

        assertTrue(session.id.isNotEmpty())
        assertNull(session.afterPath)
        assertNull(session.completedAt)
        assertEquals(false, session.sample)
        assertTrue(session.createdAt > 0)
    }

    @Test
    fun `a stored session keeps every field it was given`() {
        val file = File(tmp.root, "db.json")
        val store = Store(file)
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, "/photos/before.jpg", sample = true)

        val reloaded = Store(file).session(session.id)!!

        assertTrue(reloaded.sample)
        assertEquals("/photos/before.jpg", reloaded.beforePath)
        assertNotNull(reloaded.id)
    }
}
