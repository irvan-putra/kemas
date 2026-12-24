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

        assertNotNull("the widget is built even when the photos are gone", views)
    }

    @Test
    fun `a check still waiting for its after photo builds a widget`() {
        val c = context()
        com.vanipy.kemas.demo.DemoMode.set(c, false)
        val store = Store(File(c.filesDir, "data.json"))
        val area = store.addArea("Desk")
        store.createSession(area.id, File(c.filesDir, "gone-before.png").absolutePath)

        val views = KemasWidgetProvider.buildViews(c, false, false, false)

        assertNotNull(views)
    }
}
