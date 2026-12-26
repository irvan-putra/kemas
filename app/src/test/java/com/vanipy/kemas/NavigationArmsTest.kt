package com.vanipy.kemas

import androidx.compose.runtime.mutableStateListOf
import com.vanipy.kemas.ui.Screen
import com.vanipy.kemas.ui.captureAfterDone
import com.vanipy.kemas.ui.captureBeforeDone
import com.vanipy.kemas.ui.popScreen
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * The arms of the navigation that a person only reaches by leaving a screen at the wrong moment:
 * a screen that is the only one left, and a photo whose screen has already been left for another
 * check.
 */
class NavigationArmsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = Store(File(tmp.root, "data.json"))

    @Test
    fun `the last screen on the stack is not popped`() {
        val stack = mutableStateListOf<Screen>(Screen.Home)

        popScreen(stack)

        assertEquals("Home stays", listOf<Screen>(Screen.Home), stack.toList())
    }

    @Test
    fun `an after photo for a check nobody is looking at changes nothing`() {
        val stack = mutableStateListOf<Screen>(Screen.Home)
        var changed = 0

        captureAfterDone("some-session", stack) { changed++ }

        assertEquals("nothing was left and nothing was opened", listOf<Screen>(Screen.Home), stack.toList())
        assertEquals(0, changed)
    }

    @Test
    fun `an after photo for another check on the same area changes nothing`() {
        val stack = mutableStateListOf<Screen>(
            Screen.Home,
            Screen.AreaDetail("area-1"),
            Screen.CaptureAfter("area-1", "session-1"),
        )
        var changed = 0

        captureAfterDone("session-2", stack) { changed++ }

        assertEquals(Screen.CaptureAfter("area-1", "session-1"), stack.last())
        assertEquals(0, changed)
    }

    @Test
    fun `a before photo for an area whose camera screen is not on top changes nothing`() {
        val store = store()
        val area = store.addArea("Desk")
        val stack = mutableStateListOf<Screen>(Screen.Home, Screen.AreaDetail(area.id))
        var changed = 0

        captureBeforeDone(store, area.id, "/photos/before.jpg", stack) { changed++ }

        assertEquals(Screen.AreaDetail(area.id), stack.last())
        assertTrue("no check was started", store.sessionsFor(area.id).isEmpty())
        assertEquals(0, changed)
    }

    @Test
    fun `a capture screen names the area and the check it belongs to`() {
        assertEquals("area-1", Screen.CaptureBefore("area-1").areaId)
        assertEquals("area-1", Screen.CaptureAfter("area-1", "session-1").areaId)
        assertEquals("session-1", Screen.CaptureAfter("area-1", "session-1").sessionId)
    }
}
