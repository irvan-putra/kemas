package com.vanipy.kemas.widget

import android.content.Context
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The widget with real data whose photos are not there: a check whose before photo was never
 * written, and a finished check whose after photo has gone. The widget still has to build, and it
 * says what it knows instead of showing a broken image.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetMissingPhotosTest {
    private fun context(): Context = RuntimeEnvironment.getApplication()

    /** Pictures that cannot be loaded at all: the asset is missing and the file will not decode. */
    private object Broken : KemasWidgetProvider.Companion.WidgetImages {
        override fun asset(c: Context, name: String): android.graphics.Bitmap? =
            throw IllegalStateException("no such asset: $name")

        override fun file(path: String): android.graphics.Bitmap? =
            throw IllegalStateException("cannot decode: $path")
    }

    @Test
    fun `a check whose photos are missing still builds a widget`() {
        val c = context()
        com.vanipy.kemas.demo.DemoMode.set(c, false)
        val store = Store(File(c.filesDir, "data.json"))
        val area = store.addArea("Desk")
        val open = store.createSession(area.id, File(c.filesDir, "gone-before.png").absolutePath)
        store.completeSession(
            open.id,
            File(c.filesDir, "gone-after.png").absolutePath,
            null,
            2.0f,
            "Better",
        )

        val views = KemasWidgetProvider.buildViews(c, false, false, false)

        val rendered = views.apply(c, android.widget.FrameLayout(c))
        val zone = rendered.findViewById<android.widget.TextView>(com.vanipy.kemas.R.id.widget_zone)
        org.junit.Assert.assertEquals("the widget shows the area with real data", "Desk", zone.text.toString())
    }

    @Test
    fun `a photo that is not an image still builds a widget`() {
        val c = context()
        com.vanipy.kemas.demo.DemoMode.set(c, false)
        val notAnImage = File(c.filesDir, "not-a-photo.txt")
        notAnImage.writeText("this is not a jpeg")
        val store = Store(File(c.filesDir, "data.json"))
        val area = store.addArea("Desk")
        val open = store.createSession(area.id, notAnImage.absolutePath)
        store.completeSession(open.id, notAnImage.absolutePath, null, 1.0f, "Same")

        val views = KemasWidgetProvider.buildViews(c, false, false, false)

        val rendered = views.apply(c, android.widget.FrameLayout(c))
        val zone = rendered.findViewById<android.widget.TextView>(com.vanipy.kemas.R.id.widget_zone)
        org.junit.Assert.assertEquals("Desk", zone.text.toString())
    }

    @Test
    fun `a check still waiting for its after photo builds a widget`() {
        val c = context()
        com.vanipy.kemas.demo.DemoMode.set(c, false)
        val store = Store(File(c.filesDir, "data.json"))
        val area = store.addArea("Desk")
        store.createSession(area.id, File(c.filesDir, "gone-before.png").absolutePath)

        val views = KemasWidgetProvider.buildViews(c, false, false, false)

        val rendered = views.apply(c, android.widget.FrameLayout(c))
        val zone = rendered.findViewById<android.widget.TextView>(com.vanipy.kemas.R.id.widget_zone)
        org.junit.Assert.assertEquals("Desk", zone.text.toString())
    }

    @Test
    fun `a widget whose pictures cannot be read still builds`() {
        val c = context()
        com.vanipy.kemas.demo.DemoMode.set(c, true)

        val demoViews = KemasWidgetProvider.buildViews(c, false, false, false, Broken)
        assertNotNull("the demo widget builds without its assets", demoViews)

        com.vanipy.kemas.demo.DemoMode.set(c, false)
        val store = Store(File(c.filesDir, "data.json"))
        val area = store.addArea("Desk")
        store.createSession(area.id, File(c.filesDir, "gone.png").absolutePath)

        val realViews = KemasWidgetProvider.buildViews(c, false, false, false, Broken)
        assertNotNull("the real widget builds without its photos", realViews)
    }
}
