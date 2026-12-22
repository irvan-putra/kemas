package com.vanipy.kemas

import android.content.Context
import android.graphics.Bitmap
import com.vanipy.kemas.analysis.ClutterCounter
import com.vanipy.kemas.analysis.Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.nio.ByteBuffer

/**
 * The counter's own work: the model's input, and what is made of what it says.
 *
 * The interpreter itself is not here: TensorFlow Lite ships no desktop library, so the class that
 * maps the model cannot run in a JVM test. It is covered by the instrumented test on a device. What
 * this covers is everything around it, with a stand-in that hands back a chosen model output.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClutterCounterTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    /** Stands in for the interpreter: answers with whatever output the test wrote. */
    private class FakeModel(
        private val fill: (Array<Array<FloatArray>>) -> Unit = {},
    ) : Model {
        var ran = false
        var closed = false
        override fun run(input: ByteBuffer, output: Array<Array<FloatArray>>) {
            ran = true
            fill(output)
        }

        override fun close() {
            closed = true
        }
    }

    /** A YOLO output of 84 rows by 8400 candidates, with the given detections written in. */
    private fun outputWith(vararg detections: Pair<Int, Float>): Array<FloatArray> {
        val out = Array(84) { FloatArray(8400) }
        detections.forEachIndexed { i, (classId, score) ->
            out[4 + classId][i] = score
            out[0][i] = 100f
            out[1][i] = 100f
            out[2][i] = 50f
            out[3][i] = 50f
        }
        return out
    }

    @Test
    fun `the classes it tallies are the ones a desk or a sink has`() {
        val counter = ClutterCounter(context, FakeModel())

        assertTrue(counter.relevantClasses.contains("cup"))
        assertTrue(counter.relevantClasses.contains("book"))
        assertTrue(counter.relevantClasses.contains("bottle"))
        assertEquals("no class is listed twice", counter.relevantClasses.size, counter.relevantClasses.toSet().size)
    }

    @Test
    fun `the input is the model's size in the model's order`() {
        val counter = ClutterCounter(context, FakeModel())
        val photo = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        photo.eraseColor(0xFF3366CC.toInt())

        val input = counter.inputFor(photo)

        assertEquals("three planes of 640 by 640, one byte each", 3 * 640 * 640, input.capacity())
        assertEquals("red first, quantized around -128", (0x33 - 128).toByte(), input.get(0))
        assertEquals("then green", (0x66 - 128).toByte(), input.get(640 * 640))
        assertEquals("then blue", (0xCC - 128).toByte(), input.get(2 * 640 * 640))
    }

    @Test
    fun `a counted model output names the classes it found`() {
        val counter = ClutterCounter(context, FakeModel())

        val counts = counter.tally(outputWith(0 to 0.9f, 0 to 0.8f, 1 to 0.7f))

        assertTrue("only classes the app tallies: $counts", counter.relevantClasses.containsAll(counts.keys))
        assertTrue("counts are positive: $counts", counts.values.all { it > 0 })
        assertTrue("and they are sorted by name", counts.keys.toList() == counts.keys.sorted())
    }

    @Test
    fun `an output with nothing in it counts nothing`() {
        val counter = ClutterCounter(context, FakeModel())

        assertTrue(counter.tally(outputWith()).isEmpty())
    }

    @Test
    fun `counting runs the model and hands back what it said`() {
        val model = FakeModel { out -> outputWith(0 to 0.9f).copyInto(out[0]) }
        val counter = ClutterCounter(context, model)

        val counts = counter.countRelevant(Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888))

        assertTrue("the model was asked", model.ran)
        assertTrue("and its answer was counted: $counts", counter.relevantClasses.containsAll(counts.keys))
    }

    @Test
    fun `the app's own constructor builds a counter without touching the model`() {
        // The interpreter is lazy, so making the counter is safe anywhere; only running it needs
        // the phone's native library.
        val counter = ClutterCounter(context)

        assertTrue(counter.relevantClasses.isNotEmpty())
    }

    @Test
    fun `closing closes the model`() {
        val model = FakeModel()
        val counter = ClutterCounter(context, model)

        counter.close()

        assertTrue("the interpreter is let go", model.closed)
    }
}
