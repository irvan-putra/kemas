package com.vanipy.kemas

import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The store on disk: areas, sessions, what counts as open, and the streak. */
class StoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val day = 86_400_000L
    private val now = 1_700_000_000_000L

    private fun store(file: File = File(tmp.root, "db.json")) = Store(file)

    private fun dbWith(vararg sessions: String): File {
        val file = File(tmp.root, "db-${sessions.size}-${System.nanoTime()}.json")
        file.writeText("""{"areas":[],"sessions":[${sessions.joinToString(",")}]}""")
        return file
    }

    private fun completed(id: String, completedAt: Long, sample: Boolean = false) =
        """{"id":"$id","areaId":"a1","beforePath":"/b.jpg","afterPath":"/a.jpg","completedAt":$completedAt,"sample":$sample}"""

    @Test
    fun `a store with no file starts empty`() {
        val store = store()

        assertTrue(store.areas().isEmpty())
        assertNull(store.session("nope"))
        assertNull(store.openSessionFor("nope"))
        assertEquals(0, store.streakDays())
    }

    @Test
    fun `an area is added, trimmed and written`() {
        val file = File(tmp.root, "db.json")
        val store = store(file)

        val area = store.addArea("  Kitchen  ")

        assertEquals("Kitchen", area.name)
        assertEquals(listOf("Kitchen"), store.areas().map { it.name })
        assertTrue("the file is written", file.exists())
        assertEquals("and it is read back", 1, store(file).areas().size)
    }

    @Test
    fun `a session is created open and found by area`() {
        val store = store()
        val area = store.addArea("Kitchen")

        val session = store.createSession(area.id, "/photos/before.jpg")

        assertNull("nothing after the before photo yet", session.afterPath)
        assertEquals(area.id, session.areaId)
        assertEquals(session.id, store.session(session.id)?.id)
        assertEquals(session.id, store.openSessionFor(area.id)?.id)
        assertEquals(1, store.sessionsFor(area.id).size)
    }

    @Test
    fun `a completed session is no longer open and carries what was measured`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, "/photos/before.jpg")

        store.completeSession(session.id, "/photos/after.jpg", "/photos/overlay.jpg", 42.5f, "better", "3 cups")

        val done = store.session(session.id)!!
        assertEquals("/photos/after.jpg", done.afterPath)
        assertEquals("/photos/overlay.jpg", done.overlayPath)
        assertEquals(42.5f, done.changedPercent!!, 0.01f)
        assertEquals("better", done.verdict)
        assertEquals("3 cups", done.clutterSummary)
        assertTrue("it has a completion time", done.completedAt != null)
        assertNull("and it is not open", store.openSessionFor(area.id))
    }

    @Test
    fun `completing a session without a verdict or clutter leaves them empty`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, "/photos/before.jpg")

        store.completeSession(session.id, "/photos/after.jpg", null, 0f, null)

        val done = store.session(session.id)!!
        assertNull(done.verdict)
        assertNull(done.clutterSummary)
        assertNull(done.overlayPath)
    }

    @Test
    fun `completing a session that is not there changes nothing else`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, "/photos/before.jpg")

        store.completeSession("other-id", "/photos/after.jpg", null, 1f, null)

        assertEquals("/photos/before.jpg", store.session(session.id)!!.beforePath)
        assertNull(store.session("other-id"))
    }

    @Test
    fun `the newest open session is the one a new photo goes with`() {
        // Two sessions created in the same millisecond have no order between them, so the times
        // are written down rather than taken from the clock.
        val file = dbWith(
            """{"id":"older","areaId":"a1","beforePath":"/one.jpg","createdAt":1000}""",
            """{"id":"newer","areaId":"a1","beforePath":"/two.jpg","createdAt":2000}""",
        )

        assertEquals("newer", store(file).openSessionFor("a1")?.id)
    }

    @Test
    fun `a completed session is not the open one`() {
        val file = dbWith(
            """{"id":"done","areaId":"a1","beforePath":"/one.jpg","afterPath":"/a.jpg","createdAt":2000}""",
            """{"id":"open","areaId":"a1","beforePath":"/two.jpg","createdAt":1000}""",
        )

        assertEquals("open", store(file).openSessionFor("a1")?.id)
    }

    @Test
    fun `an area whose only check is finished has nothing open`() {
        // The area has a check, and it is not open: the second half of what makes a session open
        // has to be read, not just the area it belongs to.
        val file = dbWith(
            completed("done", completedAt = 2000),
            """{"id":"elsewhere","areaId":"a2","beforePath":"/b.jpg","createdAt":3000}""",
        )

        assertNull(store(file).openSessionFor("a1"))
    }

    @Test
    fun `sessions are newest first`() {
        val file = dbWith(
            """{"id":"first","areaId":"a1","beforePath":"/one.jpg","createdAt":1000}""",
            """{"id":"second","areaId":"a1","beforePath":"/two.jpg","createdAt":2000}""",
        )

        assertEquals(listOf("second", "first"), store(file).sessionsFor("a1").map { it.id })
    }

    @Test
    fun `sessions for another area are not listed`() {
        val store = store()
        val kitchen = store.addArea("Kitchen")
        val desk = store.addArea("Desk")
        store.createSession(kitchen.id, "/photos/one.jpg")

        assertTrue(store.sessionsFor(desk.id).isEmpty())
    }

    @Test
    fun `a broken file reads as an empty store rather than throwing`() {
        val file = File(tmp.root, "broken.json")
        file.writeText("{not json")

        assertTrue(store(file).areas().isEmpty())
    }

    @Test
    fun `a streak counts consecutive days ending today`() {
        val today = now / day
        val file = dbWith(
            completed("s1", today * day),
            completed("s2", (today - 1) * day),
            completed("s3", (today - 2) * day),
        )

        assertEquals(3, store(file).streakDays(now))
    }

    @Test
    fun `a streak still counts when the last check was yesterday`() {
        val today = now / day
        val file = dbWith(
            completed("s1", (today - 1) * day),
            completed("s2", (today - 2) * day),
        )

        assertEquals(2, store(file).streakDays(now))
    }

    @Test
    fun `a streak of nothing is zero when the last check was two days ago`() {
        val today = now / day
        val file = dbWith(completed("s1", (today - 2) * day))

        assertEquals(0, store(file).streakDays(now))
    }

    @Test
    fun `a gap ends the streak`() {
        val today = now / day
        val file = dbWith(
            completed("s1", today * day),
            completed("s2", (today - 2) * day),
        )

        assertEquals(1, store(file).streakDays(now))
    }

    @Test
    fun `the sample check does not count towards the streak`() {
        val today = now / day
        val file = dbWith(completed("s1", today * day, sample = true))

        assertEquals(0, store(file).streakDays(now))
    }

    @Test
    fun `an open session does not count towards the streak`() {
        val file = dbWith("""{"id":"s1","areaId":"a1","beforePath":"/b.jpg"}""")

        assertEquals(0, store(file).streakDays(now))
    }
}
