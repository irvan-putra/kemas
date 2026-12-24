package com.vanipy.kemas

import com.vanipy.kemas.data.Store
import com.vanipy.kemas.data.deletePhotos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Deleting a check or an area, and the photo files that go with them. */
class DeleteTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun store(file: File = File(tmp.root, "db.json")) = Store(file)

    private fun photo(name: String): File = File(tmp.root, name).apply { writeText("pixels") }

    @Test
    fun `a deleted check is gone from the store and from the file it is saved in`() {
        val file = File(tmp.root, "db.json")
        val store = store(file)
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, "/photos/before.jpg")

        val removed = store.deleteSession(session.id)

        assertEquals(session.id, removed?.id)
        assertNull(store.session(session.id))
        assertTrue(store.sessionsFor(area.id).isEmpty())
        assertNull("and it stays gone when the file is read again", store(file).session(session.id))
        assertEquals("the area it was in stays", listOf("Kitchen"), store.areas().map { it.name })
    }

    @Test
    fun `deleting a check that is not there changes nothing`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, "/photos/before.jpg")

        assertNull(store.deleteSession("other-id"))

        assertEquals(session.id, store.session(session.id)?.id)
        assertEquals(1, store.sessionsFor(area.id).size)
    }

    @Test
    fun `deleting an area takes its checks with it and leaves the other areas alone`() {
        val file = File(tmp.root, "db.json")
        val store = store(file)
        val kitchen = store.addArea("Kitchen")
        val desk = store.addArea("Desk")
        val open = store.createSession(kitchen.id, "/photos/one.jpg")
        val finished = store.createSession(kitchen.id, "/photos/two.jpg")
        store.completeSession(finished.id, "/photos/three.jpg", null, 5f, null)
        val inDesk = store.createSession(desk.id, "/photos/four.jpg")

        val removed = store.deleteArea(kitchen.id)

        assertEquals(setOf(open.id, finished.id), removed.map { it.id }.toSet())
        assertEquals("only the desk is left", listOf("Desk"), store.areas().map { it.name })
        assertNull(store.session(open.id))
        assertNull(store.session(finished.id))
        assertEquals(inDesk.id, store.session(inDesk.id)?.id)
        assertEquals("and the saved file agrees", listOf("Desk"), store(file).areas().map { it.name })
    }

    @Test
    fun `deleting an area takes a check still waiting for its after photo`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val open = store.createSession(area.id, "/photos/before.jpg")

        assertEquals(open.id, store.deleteArea(area.id).single().id)

        assertNull(store.openSessionFor(area.id))
        assertTrue(store.areas().isEmpty())
    }

    @Test
    fun `deleting an area that is not there changes nothing`() {
        val store = store()
        val area = store.addArea("Kitchen")
        store.createSession(area.id, "/photos/before.jpg")

        assertTrue(store.deleteArea("other-id").isEmpty())

        assertEquals(1, store.areas().size)
        assertEquals(1, store.sessionsFor(area.id).size)
    }

    @Test
    fun `a deleted check takes its before, after and overlay photos off the disk`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val before = photo("before.jpg")
        val after = photo("after.jpg")
        val overlay = photo("overlay.jpg")
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(session.id, after.absolutePath, overlay.absolutePath, 10f, null)

        deletePhotos(listOfNotNull(store.deleteSession(session.id)))

        assertFalse("the before photo", before.exists())
        assertFalse("the after photo", after.exists())
        assertFalse("the overlay", overlay.exists())
    }

    @Test
    fun `a check with only a before photo leaves just that photo to delete`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val before = photo("before.jpg")
        val session = store.createSession(area.id, before.absolutePath)

        deletePhotos(listOf(store.deleteSession(session.id)!!))

        assertFalse(before.exists())
    }

    @Test
    fun `a photo that is already gone is not a failure`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, File(tmp.root, "never-written.jpg").absolutePath)

        deletePhotos(listOf(store.deleteSession(session.id)!!))

        assertNull(store.session(session.id))
    }

    @Test
    fun `marking the sample seeded twice keeps it seeded`() {
        val file = File(tmp.root, "db.json")
        val store = store(file)
        assertFalse(store.seeded())

        store.markSeeded()
        store.markSeeded()

        assertTrue(store.seeded())
        assertTrue("and it is written down", store(file).seeded())
    }
}
