package com.vanipy.kemas.ui

import androidx.compose.runtime.mutableStateListOf
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * What happens when the shutter answers. On a phone the camera calls these; here the test calls
 * them, which is the only way a JVM reaches the navigation a photo triggers.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CaptureFlowTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a before photo starts a check and leaves the camera screen`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val stack = mutableStateListOf<Screen>(Screen.Home, Screen.AreaDetail(area.id), Screen.CaptureBefore(area.id))
        var changed = 0

        captureBeforeDone(store, area.id, "/photos/before-1.jpg", stack) { changed++ }

        assertEquals("one check was started", 1, store.sessionsFor(area.id).size)
        assertEquals("/photos/before-1.jpg", store.openSessionFor(area.id)!!.beforePath)
        assertEquals("back on the area", Screen.AreaDetail(area.id), stack.last())
        assertEquals(1, changed)
    }

    @Test
    fun `an after photo opens the result and leaves the camera screen`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, "/photos/before-1.jpg")
        val stack = mutableStateListOf<Screen>(
            Screen.Home,
            Screen.AreaDetail(area.id),
            Screen.CaptureAfter(area.id, session.id, session.beforePath),
        )
        var changed = 0

        captureAfterDone(session.id, stack) { changed++ }

        assertEquals(Screen.Verdict(session.id), stack.last())
        assertEquals("the area screen is still underneath", Screen.AreaDetail(area.id), stack[stack.size - 2])
        assertEquals(3, stack.size)
        assertEquals(1, changed)
        assertTrue("no check was completed by the navigation itself", store.session(session.id)!!.completedAt == null)
    }
}
