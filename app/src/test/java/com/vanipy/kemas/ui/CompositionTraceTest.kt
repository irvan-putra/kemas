package com.vanipy.kemas.ui

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.data.Store
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.lang.reflect.Proxy

/**
 * The app with composition tracing on.
 *
 * Every composable the Compose compiler generates has a tracing branch around its body, and it is
 * only taken when a tracer is installed - which is what the Compose tooling does. Turning it on
 * here means that path runs for real instead of standing in the report as a branch no test reaches.
 * The tracer type is marked internal to Compose, so the test reaches it reflectively rather than
 * opting the test module into an internal API.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompositionTraceTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private val events = mutableListOf<String>()
    private var open = 0

    private val tracer: Any by lazy {
        Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(Class.forName("androidx.compose.runtime.CompositionTracer")),
        ) { _, method, args ->
            when (method.name) {
                "isTraceInProgress" -> true
                "traceEventStart" -> {
                    events.add(args?.getOrNull(3)?.toString() ?: "")
                    open++
                    null
                }
                "traceEventEnd" -> {
                    open--
                    null
                }
                else -> null
            }
        }
    }

    @Before
    fun installTracer() {
        val companion = Class.forName("androidx.compose.runtime.Composer")
            .getField("Companion").get(null)!!
        val setTracer = companion.javaClass.methods.first { it.name == "setTracer" }
        setTracer.invoke(companion, tracer)
    }

    /** There is no public way back to no tracer, so the static field is put back by hand. */
    @After
    fun removeTracer() {
        val field = Class.forName("androidx.compose.runtime.ComposerKt").getDeclaredField("compositionTracer")
        field.isAccessible = true
        field.set(null, null)
    }

    private fun photo(name: String): File {
        val bmp = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF335577.toInt())
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    @Test
    fun `the app reports its composables while it is walked through`() {
        val store = Store(File(tmp.root, "data.json"))
        val photos = tmp.newFolder("photos")
        val before = photo("before.png")
        val after = photo("after.png")
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(session.id, after.absolutePath, null, 10f, null, null)

        compose.setContent { App(store = store, photosDir = photos) }
        compose.waitForIdle()
        compose.onNodeWithText("Desk").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Visible change: 10.0% of the frame").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()

        assertTrue("the tracer saw the composition", events.isNotEmpty())
        assertTrue("every traced event was closed, open=$open", open == 0)
    }

    @Test
    fun `the capture and the sample dialog are traced too`() {
        val store = Store(File(tmp.root, "data.json"))
        val before = photo("sample.png")
        val area = store.addArea("Kitchen sink (sample)")
        store.createSession(area.id, before.absolutePath, sample = true)

        compose.setContent { App(store = store, photosDir = tmp.newFolder("photos")) }
        compose.waitForIdle()
        compose.onNodeWithText("Kitchen sink (sample)").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Take AFTER photo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Use sample").performClick()
        compose.waitForIdle()

        assertTrue("the tracer saw the capture screen", events.isNotEmpty())
    }
}
