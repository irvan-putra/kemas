package com.vanipy.kemas.widget

import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.vanipy.kemas.R
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.demo.DemoMode
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The widget's thumbnails: real photos big enough that they have to be scaled down, the bundled
 * demo photos, and the case where a zone exists but has no checks yet.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetPhotosTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.getSharedPreferences("kemas_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "data.json").delete()
    }

    private fun photo(name: String, w: Int, h: Int): File {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF556677.toInt())
        for (x in 0 until w / 2) for (y in 0 until h) bmp.setPixel(x, y, 0xFFEEEEEE.toInt())
        val file = File(context.filesDir, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file
    }

    private fun shown(views: android.widget.RemoteViews): View {
        val parent = FrameLayout(context)
        val v = views.apply(context, parent)
        v.measure(
            View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
        )
        v.layout(0, 0, 600, 400)
        return v
    }

    @Test
    fun `photos too big for the widget are scaled down and shown`() {
        val before = photo("wide-before.jpg", 800, 600)
        val after = photo("wide-after.jpg", 800, 600)
        val store = Store(File(context.filesDir, "data.json"))
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(session.id, after.absolutePath, null, 20f, null, null)

        val v = shown(KemasWidgetProvider.buildViews(context))

        assertNotNull("before photo", v.findViewById<ImageView>(R.id.widget_before).drawable)
        assertNotNull("after photo", v.findViewById<ImageView>(R.id.widget_after).drawable)
        assertNull("nothing is hinted when the check is finished", v.findViewById<android.widget.TextView>(R.id.widget_hint).text.takeIf { it.isNotEmpty() })
    }

    @Test
    fun `the bundled demo photos are shown in demo mode`() {
        DemoMode.set(context, true)

        val v = shown(KemasWidgetProvider.buildViews(context))

        assertNotNull("demo before photo", v.findViewById<ImageView>(R.id.widget_before).drawable)
        assertNotNull("demo after photo", v.findViewById<ImageView>(R.id.widget_after).drawable)
    }

    @Test
    fun `a zone with no checks yet says so`() {
        val store = Store(File(context.filesDir, "data.json"))
        store.addArea("Kitchen")

        val v = shown(KemasWidgetProvider.buildViews(context))

        val zone = v.findViewById<android.widget.TextView>(R.id.widget_zone).text.toString()
        org.junit.Assert.assertEquals("No checks yet", zone)
    }

    @Test
    fun `the widget shows the zone with the newest check`() {
        val store = Store(File(context.filesDir, "data.json"))
        val kitchen = store.addArea("Kitchen")
        val desk = store.addArea("Desk")
        val older = store.createSession(kitchen.id, photo("k-before.jpg", 40, 30).absolutePath)
        store.completeSession(older.id, photo("k-after.jpg", 40, 30).absolutePath, null, 5f, null, null)
        Thread.sleep(5)
        val newer = store.createSession(desk.id, photo("d-before.jpg", 40, 30).absolutePath)
        store.completeSession(newer.id, photo("d-after.jpg", 40, 30).absolutePath, null, 7f, null, null)

        val v = shown(KemasWidgetProvider.buildViews(context))

        org.junit.Assert.assertEquals(
            "Desk",
            v.findViewById<android.widget.TextView>(R.id.widget_zone).text.toString(),
        )
    }
}
