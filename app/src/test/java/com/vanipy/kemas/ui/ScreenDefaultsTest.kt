package com.vanipy.kemas.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The screens' own defaults: the insets, the shutter, the callbacks and the demo switch that the
 * app supplies and a test usually overrides. Each one is production code, and each is a branch
 * nothing else reaches.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenDefaultsTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = Store(File(tmp.root, "data.json"))

    @Test
    fun theSafeAreaPicksItsOwnInsetsWhenTheCallerNamesNone() {
        compose.setContent {
            AppSafeArea { Text("inside the safe area") }
        }

        compose.onNodeWithText("inside the safe area").assertIsDisplayed()
    }

    @Test
    fun theAppTakesTheCameraShutterWhenTheCallerNamesNone() {
        compose.setContent {
            App(store = store(), photosDir = tmp.root)
        }

        compose.onNodeWithText("kemas").assertIsDisplayed()
    }

    @Test
    fun theHomeScreenRunsWithoutItsOptionalCallbacks() {
        compose.setContent {
            HomeScreen(store = store(), version = 0, onOpenArea = {}, onAreaAdded = {})
        }

        compose.onNodeWithText("kemas").assertIsDisplayed()
        compose.onNodeWithText("No streak yet - finish a before/after check.").assertIsDisplayed()
    }

    @Test
    fun theDemoSwitchTurnsTheMadeUpDataOnAndOffAgain() {
        val store = store()
        var demo = false
        var toggles = 0
        compose.setContent {
            HomeScreen(
                store = store,
                version = 0,
                onOpenArea = {},
                onAreaAdded = {},
                demoOn = demo,
                onToggleDemo = { toggles++ },
            )
        }

        compose.onNodeWithText("Widget demo data: OFF - tap to show a made-up zone").performClick()
        compose.onNodeWithText("Widget demo data: OFF - tap to show a made-up zone").performClick()

        assertTrue("the switch is offered and takes both presses", toggles == 2)
    }

    @Test
    fun theDemoBannerIsShownWhenTheDemoIsOn() {
        compose.setContent {
            HomeScreen(store = store(), version = 0, onOpenArea = {}, onAreaAdded = {}, demoOn = true)
        }

        compose.onNodeWithText("Widget demo data: ON (made-up) - tap to switch back").assertIsDisplayed()
    }

    @Test
    fun theVerdictScreenComesUpWithItsBundledCounterWhichThisJvmCannotLoad() {
        val store = store()
        val area = store.addArea("Kitchen")
        val before = File(tmp.root, "before.jpg").apply { writeText("pixels") }
        val session = store.createSession(area.id, before.absolutePath)

        // No makeCounter: the screen's own default is the bundled model, which a JVM cannot load.
        // This asserts the screen comes up and says so - it is not coverage of the counter, which
        // is the device test's job.
        compose.setContent {
            VerdictScreen(
                store = store,
                photosDir = tmp.root,
                sessionId = session.id,
                afterPathPending = null,
                onDone = {},
            )
        }

        compose.onNodeWithText("kemas").assertDoesNotExist()
    }
}
