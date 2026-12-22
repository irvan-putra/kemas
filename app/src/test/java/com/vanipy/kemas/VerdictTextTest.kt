package com.vanipy.kemas

import com.vanipy.kemas.analysis.VerdictMaker
import com.vanipy.kemas.data.Area
import com.vanipy.kemas.data.Session
import com.vanipy.kemas.ui.formatClutter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The words a check produces. Counts are never negative, so every way the totals can compare is
 * covered here - including the ones the app happens not to hit today.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VerdictTextTest {
    @Test
    fun `nothing recognizable in either photo is said plainly`() {
        val text = VerdictMaker.make(12f, emptyMap(), emptyMap())
        assertTrue(text.startsWith("Can't assess this one: no recognizable items in either photo"))
    }

    @Test
    fun `more items after is not called a judgment`() {
        val text = VerdictMaker.make(30f, emptyMap(), mapOf("cup" to 2))
        assertTrue(text, text.startsWith("More recognized items after (0 -> 2)"))
        assertTrue(text, text.contains("not a judgment"))
    }

    @Test
    fun `fewer items after names what went`() {
        val text = VerdictMaker.make(40f, mapOf("cup" to 2, "plate" to 1), mapOf("cup" to 0, "plate" to 1))
        assertTrue(text, text.startsWith("Looks cleared: 3 recognized items before, 1 after (cup 2->0)."))
        assertTrue(text, text.contains("can't see dirt, grease"))
    }

    @Test
    fun `the same number before and after says nothing about washing`() {
        val text = VerdictMaker.make(5f, mapOf("cup" to 1), mapOf("cup" to 1))
        assertTrue(text, text.startsWith("Same number of recognized items before and after (1)."))
    }

    @Test
    fun `the clutter line reads before and after for every object`() {
        assertEquals(
            "Items detected: none of the tracked object types in either photo.",
            formatClutter(emptyMap(), emptyMap()),
        )
        assertEquals(
            "Items detected: 2 before -> 1 after (cup: 2 -> 1)",
            formatClutter(mapOf("cup" to 2), mapOf("cup" to 1)),
        )
        assertEquals(
            "Items detected: 1 before -> 3 after (cup: 1 -> 0, plate: 0 -> 3)",
            formatClutter(mapOf("cup" to 1), mapOf("cup" to 0, "plate" to 3)),
        )
    }

    @Test
    fun `a record can be built with every field given, not just the defaults`() {
        val area = Area(id = "area-1", name = "Desk", createdAt = 1000L)
        val session = Session(
            id = "session-1",
            areaId = area.id,
            beforePath = "/photos/before.jpg",
            afterPath = "/photos/after.jpg",
            overlayPath = "/photos/overlay.jpg",
            createdAt = 2000L,
            completedAt = 3000L,
            changedPercent = 12.5f,
            verdict = "Looks cleared.",
            clutterSummary = "Items detected: none",
            sample = true,
        )
        assertEquals("Desk", area.name)
        assertEquals("area-1", session.areaId)
        assertEquals(12.5f, session.changedPercent!!, 0.001f)
        assertTrue(session.sample)
    }
}
