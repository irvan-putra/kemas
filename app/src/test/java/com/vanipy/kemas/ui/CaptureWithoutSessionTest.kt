package com.vanipy.kemas.ui

import androidx.compose.ui.test.junit4.createComposeRule
import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.settle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The arm a capture screen falls into when the check it was opened for is gone.
 *
 * Written inline in App, the effect could only be entered by driving the whole app into a state its
 * own stack cannot reach, so it was never composed in a test at all. As a named composable the arm
 * can be composed directly, which enters the code the compiler writes around the effect, and the
 * decision it makes is the same [leaveCapture] call.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CaptureWithoutSessionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `an area screen and a capture screen come off the stack and the area stays`() {
        val stack = mutableListOf<Screen>(Screen.Home, Screen.AreaDetail("area-1"), Screen.CaptureAfter("gone"))

        compose.pausedSetContent { CaptureWithoutSession(stack) }
        compose.settle()

        assertEquals(listOf(Screen.Home, Screen.AreaDetail("area-1")), stack)
    }
}
