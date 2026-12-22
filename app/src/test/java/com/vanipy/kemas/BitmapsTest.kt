package com.vanipy.kemas

import android.graphics.Bitmap
import com.vanipy.kemas.ui.Bitmaps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Decoding, cropping and pixels: the four things the camera path asks for. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BitmapsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun png(width: Int, height: Int): File {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF3366CC.toInt())
        val file = File(tmp.root, "image-$width-$height.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    @Test
    fun `an image bigger than the limit is scaled down to it`() {
        val file = png(200, 100)

        val bitmap = Bitmaps.decode(file.absolutePath, maxDim = 50)

        assertEquals(50, bitmap.width)
        assertEquals(25, bitmap.height)
    }

    @Test
    fun `an image already inside the limit is handed back as it is`() {
        val file = png(40, 20)

        val bitmap = Bitmaps.decode(file.absolutePath, maxDim = 50)

        assertEquals(40, bitmap.width)
        assertEquals(20, bitmap.height)
    }

    @Test
    fun `a very large image is sampled down before it is scaled`() {
        val file = png(400, 200)

        val bitmap = Bitmaps.decode(file.absolutePath, maxDim = 100)

        assertEquals(100, bitmap.width)
        assertEquals(50, bitmap.height)
    }

    @Test
    fun `a file that cannot be decoded says which file`() {
        val missing = File(tmp.root, "not-here.jpg")

        try {
            Bitmaps.decode(missing.absolutePath, maxDim = 50)
            fail("a missing file has no pixels")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!, e.message!!.contains("not-here.jpg"))
        }
    }

    @Test
    fun `pixels come out and go back in`() {
        val bmp = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888)
        bmp.setPixel(1, 1, 0xFF00FF00.toInt())

        val pixels = Bitmaps.pixels(bmp)
        val back = Bitmaps.fromPixels(pixels, 3, 2)

        assertEquals(6, pixels.size)
        assertEquals(3, back.width)
        assertEquals(2, back.height)
        assertEquals(0xFF00FF00.toInt(), back.getPixel(1, 1))
    }

    @Test
    fun `a wide image is cropped at the sides and scaled to the target`() {
        val wide = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)

        val cropped = Bitmaps.cropTo(wide, targetW = 50, targetH = 50)

        assertEquals(50, cropped.width)
        assertEquals(50, cropped.height)
    }

    @Test
    fun `a tall image is cropped at the top and bottom and scaled to the target`() {
        val tall = Bitmap.createBitmap(100, 200, Bitmap.Config.ARGB_8888)

        val cropped = Bitmaps.cropTo(tall, targetW = 50, targetH = 25)

        assertEquals(50, cropped.width)
        assertEquals(25, cropped.height)
    }
}
