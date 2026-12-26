package com.vanipy.kemas.widget

import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The widget's two photo loaders on their own: what a thumbnail is, and what a picture the phone
 * cannot read leaves behind.
 *
 * The widget itself only ever asks them for a photo it expects to work, so the unreadable cases are
 * reached here: bytes that are not an image at all, and a JPEG that ends halfway through.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetPhotoFailuresTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun `a bundled photo becomes a thumbnail no bigger than the widget`() {
        val bitmap = KemasWidgetProvider.loadAsset(context, "sample-sink-before.jpg")

        assertNotNull("the bundled sample photo loads", bitmap)
        assertTrue("it is scaled down to the widget's size", bitmap!!.width <= 160 && bitmap.height <= 120)
    }

    @Test
    fun `an asset that is not a photo leaves no thumbnail`() {
        // The app's assets carry the model as well as the photos: bytes that open fine and decode
        // to nothing are what a loader has to survive.
        assertNull(KemasWidgetProvider.loadAsset(context, "yolo11n-int8.tflite"))
    }

    @Test
    fun `an asset that is not there leaves no thumbnail`() {
        assertNull(KemasWidgetProvider.loadAsset(context, "no-such-photo.jpg"))
    }

    @Test
    fun `a photo file becomes a thumbnail and a file that is not a photo leaves none`() {
        val photo = File(tmp.root, "photo.png")
        val bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFF335577.toInt())
        photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val thumb = KemasWidgetProvider.loadScaled(photo.absolutePath)

        assertNotNull("a real photo loads", thumb)
        assertEquals("scaled to the widget's thumbnail", 160, thumb!!.width)
        assertNull(
            "a file that is not a photo leaves nothing to show",
            KemasWidgetProvider.loadScaled(File(tmp.root, "notes.txt").apply { writeText("not a photo") }.absolutePath),
        )
        assertNull(
            "a file that is not there leaves nothing to show",
            KemasWidgetProvider.loadScaled(File(tmp.root, "gone.png").absolutePath),
        )
    }

    @Test
    fun `nothing decoded leaves nothing to show, and a decoded photo is scaled`() {
        assertNull("a decode that produced nothing", KemasWidgetProvider.thumb(null))

        val bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        val scaled = KemasWidgetProvider.thumb(bitmap)

        assertEquals("scaled to the widget's thumbnail", 160, scaled!!.width)
        assertEquals(120, scaled.height)
    }

    @Test
    fun `a path the phone cannot open at all leaves no thumbnail`() {
        // A directory is a path that exists and cannot be read as a photo: opening it throws rather
        // than decoding to nothing, which is the other way a loader can fail.
        val folder = tmp.newFolder("not-a-photo")

        assertNull(KemasWidgetProvider.loadScaled(folder.absolutePath))
    }

    @Test
    fun `a photo the app is not allowed to read leaves no thumbnail`() {
        val photo = File(tmp.root, "locked.png")
        val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("the test can take the permission away", photo.setReadable(false))

        assertNull(
            "opening it throws rather than decoding to nothing",
            KemasWidgetProvider.loadScaled(photo.absolutePath),
        )
    }

    @Test
    fun `a photo that ends halfway through leaves no thumbnail`() {
        val full = File(tmp.root, "full.jpg")
        val bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFFAA7733.toInt())
        full.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val bytes = full.readBytes()
        val truncated = File(tmp.root, "truncated.jpg")
        truncated.writeBytes(bytes.copyOf(bytes.size / 2))

        assertNull(
            "its size is readable but its pixels are not",
            KemasWidgetProvider.loadScaled(truncated.absolutePath),
        )
    }
}
