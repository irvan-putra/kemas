package com.vanipy.kemas.widget

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.vanipy.kemas.widget.KemasWidgetProvider.Companion.WidgetImages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Where the widget's two pictures come from: a bundled asset, and a photo on the phone.
 *
 * <p>The real source is the one a test can run - it reads this app's own assets and the test's own
 * files - so it is used here rather than faked. What cannot be staged is a missing asset, and that
 * is the caller's `runCatching`, proven in the widget tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetImagesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `a bundled asset is decoded and scaled to the thumbnail the widget asks for`() {
        val bitmap = WidgetImages.Real.asset(context, "demo-sink-before.jpg")

        assertNotNull("the app's own demo asset decodes", bitmap)
        assertEquals("the widget's thumbnail width", 160, bitmap!!.width)
        assertEquals("the widget's thumbnail height", 120, bitmap.height)
    }

    @Test
    fun `a file that is not an image decodes to nothing`() {
        val file = tmp.newFile("not-a-photo.jpg")
        file.writeText("this is not a JPEG, so the platform reports no bounds for it")

        assertNull(
            "an undecodable file has no width, so the widget shows no picture rather than an empty one",
            WidgetImages.Real.file(file.absolutePath),
        )
    }

    @Test
    fun `a width the platform cannot report has no sample factor, so the widget shows nothing`() {
        assertNull(
            "a file the platform cannot decode reports no width, and the widget must not build a bitmap from it",
            KemasWidgetProvider.sampleFor(0),
        )
        assertNull("a negative width is the same answer", KemasWidgetProvider.sampleFor(-1))
    }

    @Test
    fun `a picture wider than the thumbnail is sampled down by whole factors of two`() {
        assertEquals("a picture at the thumbnail width needs no sampling", 1, KemasWidgetProvider.sampleFor(160))
        assertEquals("twice the width halves once", 2, KemasWidgetProvider.sampleFor(320))
        assertEquals("four times the width halves twice", 4, KemasWidgetProvider.sampleFor(640))
    }

    @Test
    fun `a file on the phone is decoded and scaled to the same thumbnail`() {
        val file = tmp.newFile("photo.jpg")
        val bmp = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }

        val decoded = WidgetImages.Real.file(file.absolutePath)

        assertNotNull("a photo the app wrote decodes", decoded)
        assertEquals(160, decoded!!.width)
        assertEquals(120, decoded.height)
    }

    @Test
    fun `a picture whose header reads but whose pixels do not decode shows nothing`() {
        // The guard asks the platform twice: once for the width, which sets the sample factor, and
        // once for the pixels. A file can answer the first and fail the second, and the widget must
        // show nothing rather than a thumbnail built from a width it could read. The file here is a
        // real photo, so the width is real; the second answer is the one a device gives for a photo
        // cut off mid-scan, and the platform is what supplies it there.
        val file = tmp.newFile("photo.jpg")
        val bmp = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }

        assertNull(
            "the width is readable and the pixels are not, so there is no picture to show",
            WidgetImages.Real.file(file.absolutePath) { _, _ -> null },
        )
    }

    @Test
    fun `a file that is not an image comes back as nothing rather than throwing`() {
        val file = tmp.newFile("notes.txt")
        file.writeText("this is not a photo")

        assertNull("the widget has no picture to show", WidgetImages.Real.file(file.absolutePath))
    }

    @Test
    fun `a path that does not exist comes back as nothing`() {
        val missing = File(tmp.root, "gone.jpg")

        assertNull(WidgetImages.Real.file(missing.absolutePath))
    }

    @Test
    fun `an asset that is not there throws, and the caller is what turns that into nothing`() {
        try {
            WidgetImages.Real.asset(context, "no-such-asset.png")
            fail("a missing asset must not come back as a picture")
        } catch (e: java.io.FileNotFoundException) {
            // expected: the stream never opens, and the caller's runCatching is what catches this
        }
    }

    @Test
    fun `an asset that is not an image decodes to nothing`() {
        assertNull(
            "the model file is bundled but is not a picture",
            WidgetImages.Real.asset(context, "yolo11n-int8.tflite"),
        )
    }
}
