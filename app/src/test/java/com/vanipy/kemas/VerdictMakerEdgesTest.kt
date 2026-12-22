package com.vanipy.kemas

import com.vanipy.kemas.analysis.VerdictMaker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every shape the verdict takes, and the limits it states next to each one. */
class VerdictMakerEdgesTest {

    @Test
    fun `nothing recognized in either photo is unable to assess, never clean`() {
        val verdict = VerdictMaker.make(12f, emptyMap(), emptyMap())

        assertTrue(verdict, verdict.startsWith("Can't assess this one"))
        assertTrue(verdict, verdict.contains("changed pixels don't say whether things are clean"))
    }

    @Test
    fun `fewer items afterwards names what went`() {
        val verdict = VerdictMaker.make(
            40f,
            mapOf("cup" to 3, "book" to 1),
            mapOf("cup" to 1, "book" to 1),
        )

        assertTrue(verdict, verdict.startsWith("Looks cleared: 4 recognized items before, 2 after (cup 3->1)."))
        assertTrue(verdict, verdict.contains("can't see dirt, grease"))
    }

    @Test
    fun `fewer items where one class goes entirely still reads as cleared`() {
        val verdict = VerdictMaker.make(10f, mapOf("cup" to 2), emptyMap())

        assertTrue(verdict, verdict.startsWith("Looks cleared: 2 recognized items before, 0 after"))
        assertTrue(verdict, verdict.contains("(cup 2->0)"))
    }

    @Test
    fun `more items afterwards is not a judgment`() {
        val verdict = VerdictMaker.make(5f, mapOf("cup" to 1), mapOf("cup" to 2))

        assertTrue(verdict, verdict.startsWith("More recognized items after (1 -> 2)"))
        assertTrue(verdict, verdict.endsWith("not a judgment."))
    }

    @Test
    fun `the same number says nothing about washing`() {
        val verdict = VerdictMaker.make(5f, mapOf("cup" to 2), mapOf("cup" to 2))

        assertEquals(
            "Same number of recognized items before and after (2). " +
                "That says nothing about whether they were washed or wiped.",
            verdict,
        )
    }
}
