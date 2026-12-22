package com.vanipy.kemas

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vanipy.kemas.analysis.ClutterCounter
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The bundled model, on a device.
 *
 * TensorFlow Lite has no desktop library, so the class that maps the model cannot run in a JVM
 * test: it throws UnsatisfiedLinkError there. This is the test that runs it for real, with the
 * native library the phone has, and it is the reason `ModelRunner.kt` is accounted for outside the
 * JVM gate.
 */
@RunWith(AndroidJUnit4::class)
class ClutterCounterInstrumentedTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun bundledPhoto(): Bitmap {
        val bytes = context.assets.open("sample-sink-before.jpg").use { it.readBytes() }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("the bundled sample photo did not decode")
    }

    @Test
    fun theBundledModelLoadsAndCountsTheBundledPhoto() {
        val counter = ClutterCounter(context)

        try {
            val counts = counter.countRelevant(bundledPhoto())

            assertTrue(
                "every class counted is one the app tallies: $counts",
                counter.relevantClasses.containsAll(counts.keys),
            )
            assertTrue("counts are positive: $counts", counts.values.all { it > 0 })
        } finally {
            counter.close()
        }
    }

    @Test
    fun theSamePhotoCountsTheSameWayTwice() {
        val counter = ClutterCounter(context)

        try {
            val photo = bundledPhoto()

            assertTrue(counter.countRelevant(photo) == counter.countRelevant(photo))
        } finally {
            counter.close()
        }
    }
}
