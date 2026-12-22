package com.vanipy.kemas

import com.vanipy.kemas.analysis.DiffEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The parts of the comparison a wrong call would get wrong: mismatched sizes, and the overlay. */
class DiffEngineEdgesTest {

    private fun px(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `comparing images of different sizes is refused rather than half done`() {
        try {
            DiffEngine.changeMask(intArrayOf(px(0, 0, 0)), intArrayOf(px(0, 0, 0), px(1, 1, 1)))
            fail("a comparison of different sizes has no answer")
        } catch (e: IllegalArgumentException) {
            assertEquals("pixel arrays must be the same size", e.message)
        }
    }

    @Test
    fun `an overlay of a different size is refused too`() {
        try {
            DiffEngine.overlay(intArrayOf(px(0, 0, 0)), booleanArrayOf(true, false))
            fail("an overlay that does not line up has no answer")
        } catch (e: IllegalArgumentException) {
            // the overlay's guard carries no message of its own; the refusal is the point
            assertTrue("it refused rather than reading past the mask", e is IllegalArgumentException)
        }
    }

    @Test
    fun `a changed pixel is tinted red over the dimmed base`() {
        val base = intArrayOf(px(200, 100, 50))

        val out = DiffEngine.overlay(base, booleanArrayOf(true))

        val p = out[0]
        assertEquals("fully opaque", 0xFF, (p ushr 24) and 0xFF)
        assertEquals("red is full", 0xFF, (p shr 16) and 0xFF)
        assertEquals("green is a third", 100 / 3, (p shr 8) and 0xFF)
        assertEquals("blue is a third", 50 / 3, p and 0xFF)
    }

    @Test
    fun `an unchanged pixel is the base dimmed by half`() {
        val base = intArrayOf(px(200, 100, 50))

        val out = DiffEngine.overlay(base, booleanArrayOf(false))

        val p = out[0]
        assertEquals(0xFF, (p ushr 24) and 0xFF)
        assertEquals(100, (p shr 16) and 0xFF)
        assertEquals(50, (p shr 8) and 0xFF)
        assertEquals(25, p and 0xFF)
    }

    @Test
    fun `an empty mask is zero percent rather than a divide by zero`() {
        assertEquals(0f, DiffEngine.changedPercent(BooleanArray(0)), 0f)
    }

    @Test
    fun `a small difference under the threshold is not a change`() {
        val before = intArrayOf(px(100, 100, 100))
        val after = intArrayOf(px(105, 105, 105))

        assertArrayEquals(booleanArrayOf(false), DiffEngine.changeMask(before, after))
        assertArrayEquals(
            "a lower threshold sees the same difference",
            booleanArrayOf(true),
            DiffEngine.changeMask(before, after, threshold = 1),
        )
    }
}
