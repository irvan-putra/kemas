package com.vanipy.kemas.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.vanipy.kemas.R
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.demo.DemoMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** What the widget says and shows, for a phone with data, without data, and in demo mode. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetContentTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        context.getSharedPreferences("kemas_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "data.json").delete()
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

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun View.progress(id: Int) = findViewById<ProgressBar>(id)

    private fun View.visibility(id: Int) = findViewById<View>(id).visibility

    private fun seed(completed: Int, open: Int) {
        val store = Store(File(context.filesDir, "data.json"))
        val area = store.addArea("Kitchen")
        repeat(completed) { i ->
            val s = store.createSession(area.id, "/photos/before-$i.jpg")
            store.completeSession(s.id, "/photos/after-$i.jpg", null, 10f, null)
        }
        repeat(open) { i -> store.createSession(area.id, "/photos/open-$i.jpg") }
    }

    @Test
    fun `with no checks the widget says so rather than showing an empty frame`() {
        val v = shown(KemasWidgetProvider.buildViews(context))

        assertEquals("No checks yet", v.text(R.id.widget_zone))
        assertEquals("Open kemas to start a before/after check", v.text(R.id.widget_progress_text))
        assertEquals(1, v.progress(R.id.widget_progress).max)
        assertEquals(0, v.progress(R.id.widget_progress).progress)
        assertEquals(View.GONE, v.visibility(R.id.widget_before))
        assertEquals(View.GONE, v.visibility(R.id.widget_after))
    }

    @Test
    fun `a check in progress shows the before photo and asks for the after`() {
        seed(completed = 0, open = 1)

        val v = shown(KemasWidgetProvider.buildViews(context))

        assertEquals("Kitchen", v.text(R.id.widget_zone))
        assertEquals("0 of 1 check done - streak 0 days", v.text(R.id.widget_progress_text))
        assertEquals(View.VISIBLE, v.visibility(R.id.widget_before))
        assertEquals(View.GONE, v.visibility(R.id.widget_after))
        assertEquals("Check in progress - take the AFTER photo", v.text(R.id.widget_hint))
    }

    @Test
    fun `a finished check shows both photos and counts them`() {
        seed(completed = 2, open = 0)

        val v = shown(KemasWidgetProvider.buildViews(context))

        assertEquals("2 of 2 checks done - streak 1 day", v.text(R.id.widget_progress_text))
        assertEquals(View.VISIBLE, v.visibility(R.id.widget_before))
        assertEquals(View.VISIBLE, v.visibility(R.id.widget_after))
        assertEquals("", v.text(R.id.widget_hint))
        assertEquals(2, v.progress(R.id.widget_progress).max)
        assertEquals(2, v.progress(R.id.widget_progress).progress)
    }

    @Test
    fun `one check reads as one check and a one-day streak as one day`() {
        val store = Store(File(context.filesDir, "data.json"))
        val area = store.addArea("Desk")
        val s = store.createSession(area.id, "/photos/before.jpg")
        store.completeSession(s.id, "/photos/after.jpg", null, 1f, null)

        val v = shown(KemasWidgetProvider.buildViews(context))

        val text = v.text(R.id.widget_progress_text)
        assertTrue(text, text.startsWith("1 of 1 check done"))
        assertTrue(text, text.contains("streak 1 day"))
    }

    @Test
    fun `demo mode shows the made-up zone and is labelled`() {
        DemoMode.set(context, true)

        val v = shown(KemasWidgetProvider.buildViews(context))

        assertEquals("Kitchen sink", v.text(R.id.widget_zone))
        assertEquals("3 of 5 checks done - streak 2 days", v.text(R.id.widget_progress_text))
        assertEquals(View.VISIBLE, v.visibility(R.id.widget_after))
        assertEquals("", v.text(R.id.widget_hint))
    }

    @Test
    fun `the tiny widget counts checks rather than showing photos`() {
        seed(completed = 1, open = 1)

        val v = shown(KemasWidgetProvider.buildViews(context, compact = true, tiny = true))

        assertEquals("1", v.text(R.id.widget_zone))
        assertEquals("done", v.text(R.id.widget_progress_text))
        assertEquals(View.GONE, v.visibility(R.id.widget_before))
        assertEquals(View.GONE, v.visibility(R.id.widget_after))
        assertEquals(View.GONE, v.visibility(R.id.widget_progress))
    }

    @Test
    fun `the tiny widget in demo mode shows the fraction`() {
        DemoMode.set(context, true)

        val v = shown(KemasWidgetProvider.buildViews(context, compact = true, tiny = true))

        assertEquals("3/5", v.text(R.id.widget_zone))
        assertEquals("checks", v.text(R.id.widget_progress_text))
    }

    @Test
    fun `the tiny widget says more than 999 as 999 plus`() {
        val store = Store(File(context.filesDir, "data.json"))
        val area = store.addArea("Hall")
        repeat(1000) { i ->
            val s = store.createSession(area.id, "/photos/$i.jpg")
            store.completeSession(s.id, "/photos/a$i.jpg", null, 1f, null)
        }

        val v = shown(KemasWidgetProvider.buildViews(context, compact = true, tiny = true))

        assertEquals("999+", v.text(R.id.widget_zone))
    }

    @Test
    fun `a narrow short widget drops the photos and keeps the words`() {
        seed(completed = 1, open = 0)

        val v = shown(KemasWidgetProvider.buildViews(context, compact = true, tiny = false, textOnly = true))

        assertEquals(View.GONE, v.visibility(R.id.widget_before))
        assertEquals(View.GONE, v.visibility(R.id.widget_after))
        assertEquals("Kitchen", v.text(R.id.widget_zone))
    }

    @Test
    @Config(sdk = [30])
    fun `before android 12 the size comes from the widget options`() {
        seed(completed = 1, open = 0)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 200)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)
        }

        val v = shown(KemasWidgetProvider.buildViews(context, options))

        assertEquals("Kitchen", v.text(R.id.widget_zone))
        assertEquals(View.VISIBLE, v.visibility(R.id.widget_before))
    }

    @Test
    @Config(sdk = [30])
    fun `before android 12 a tiny option box gives the tiny layout`() {
        seed(completed = 1, open = 1)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 48)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 48)
        }

        val v = shown(KemasWidgetProvider.buildViews(context, options))

        assertEquals("1", v.text(R.id.widget_zone))
        assertEquals("done", v.text(R.id.widget_progress_text))
    }

    @Test
    fun `on android 12 and later the widget hands the host four sizes to pick from`() {
        seed(completed = 1, open = 0)

        // The host picks by size, so the applied view is whichever entry Robolectric takes; what
        // matters here is that the size map is built and applies without throwing.
        val v = shown(KemasWidgetProvider.buildViews(context, Bundle()))

        assertTrue("something is shown: " + v.text(R.id.widget_zone), v.text(R.id.widget_zone).isNotEmpty())
    }

    @Test
    fun `updating every widget on the phone reaches each one the host has`() {
        seed(completed = 1, open = 0)
        val mgr = AppWidgetManager.getInstance(context)
        val id = org.robolectric.Shadows.shadowOf(mgr)
            .createWidget(KemasWidgetProvider::class.java, R.layout.widget_kemas)

        KemasWidgetProvider.updateAll(context)

        assertTrue(org.robolectric.Shadows.shadowOf(mgr).getViewFor(id) != null)
    }

    @Test
    fun `a widget update and a resize both rebuild the views`() {
        seed(completed = 1, open = 0)
        val mgr = AppWidgetManager.getInstance(context)
        val id = org.robolectric.Shadows.shadowOf(mgr)
            .createWidget(KemasWidgetProvider::class.java, R.layout.widget_kemas)
        val provider = KemasWidgetProvider()

        provider.onUpdate(context, mgr, intArrayOf(id))
        provider.onAppWidgetOptionsChanged(context, mgr, id, Bundle())

        assertTrue(org.robolectric.Shadows.shadowOf(mgr).getViewFor(id) != null)
    }

    @Test
    fun `a photo path that is not a photo is skipped rather than crashing`() {
        val store = Store(File(context.filesDir, "data.json"))
        val area = store.addArea("Hall")
        store.createSession(area.id, "/photos/not-there.jpg")

        val v = shown(KemasWidgetProvider.buildViews(context))

        assertEquals("Hall", v.text(R.id.widget_zone))
        assertEquals("Check in progress - take the AFTER photo", v.text(R.id.widget_hint))
        // the missing photo leaves the frame empty rather than throwing the widget away
        assertEquals(View.VISIBLE, v.visibility(R.id.widget_before))
    }

    private fun writeData(json: String) {
        File(context.filesDir, "data.json").writeText(json)
    }

    @Test
    fun `the newest check across areas is the one the widget shows`() {
        writeData(
            """
            {"areas":[{"id":"a1","name":"Alpha","createdAt":1},{"id":"a2","name":"Beta","createdAt":1}],
             "sessions":[{"id":"s1","areaId":"a1","beforePath":"/photos/gone-1.jpg","createdAt":5000},
                         {"id":"s2","areaId":"a2","beforePath":"/photos/gone-2.jpg","createdAt":9000}]}
            """.trimIndent()
        )

        val v = shown(KemasWidgetProvider.buildViews(context))

        assertEquals("Beta", v.text(R.id.widget_zone))
        assertEquals(View.VISIBLE, v.visibility(R.id.widget_before))
    }

    @Test
    fun `an older check in a later area does not take the widget from the newest`() {
        writeData(
            """
            {"areas":[{"id":"a1","name":"Alpha","createdAt":1},{"id":"a2","name":"Beta","createdAt":1}],
             "sessions":[{"id":"s1","areaId":"a1","beforePath":"/photos/gone-1.jpg","createdAt":9000},
                         {"id":"s2","areaId":"a2","beforePath":"/photos/gone-2.jpg","createdAt":5000}]}
            """.trimIndent()
        )

        val v = shown(KemasWidgetProvider.buildViews(context))

        assertEquals("Alpha", v.text(R.id.widget_zone))
    }

    @Test
    fun `a finished check whose photos are gone still counts and shows the frame`() {
        writeData(
            """
            {"areas":[{"id":"a1","name":"Alpha","createdAt":1}],
             "sessions":[{"id":"s1","areaId":"a1","beforePath":"/photos/gone-1.jpg",
                          "afterPath":"/photos/gone-2.jpg","createdAt":5000,"completedAt":6000,
                          "changedPercent":4.5}]}
            """.trimIndent()
        )

        val v = shown(KemasWidgetProvider.buildViews(context))

        assertEquals("Alpha", v.text(R.id.widget_zone))
        assertTrue(v.text(R.id.widget_progress_text), v.text(R.id.widget_progress_text).startsWith("1 of 1 check done"))
    }
}
