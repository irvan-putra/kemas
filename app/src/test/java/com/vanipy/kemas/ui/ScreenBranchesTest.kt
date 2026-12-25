package com.vanipy.kemas.ui

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.data.Store
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The screens' side branches: a streak that is not zero, an area question that counts the checks
 * going with it, the sample check's own confirmation, and how much a finished check changed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenBranchesTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = Store(File(tmp.root, "data.json"))

    private fun photo(name: String): File = File(tmp.root, name).apply { writeText("pixels") }

    @Test
    fun theHomeScreenNamesAStreakInDays() {
        val store = store()
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, photo("before.jpg").absolutePath)
        store.completeSession(session.id, photo("after.jpg").absolutePath, null, 3f, null)

        compose.mainClock.autoAdvance = false
        compose.pausedSetContent {
            HomeScreen(store = store, version = 1, onOpenArea = {}, onAreaAdded = {})
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText("Streak: 1 day").assertIsDisplayed()
    }

    @Test
    fun theAreaQuestionCountsTheChecksThatGoWithIt() {
        val store = store()
        val area = store.addArea("Kitchen")
        repeat(2) { i ->
            val session = store.createSession(area.id, photo("before-$i.jpg").absolutePath)
            store.completeSession(session.id, photo("after-$i.jpg").absolutePath, null, 2f, null)
        }

        compose.mainClock.autoAdvance = false
        compose.pausedSetContent {
            HomeScreen(store = store, version = 1, onOpenArea = {}, onAreaAdded = {})
        }
        compose.mainClock.advanceTimeByFrame()

        compose.press("Delete")
        compose.mainClock.advanceTimeBy(500)

        compose.onNodeWithText(
            "It also deletes its 2 checks and their photos from this phone. This cannot be undone."
        ).assertIsDisplayed()
    }

    @Test
    fun aSampleCheckAsksBeforeItTakesTheAfterPhoto() {
        val store = store()
        val area = store.addArea("Kitchen")
        store.createSession(area.id, photo("sink.jpg").absolutePath, sample = true)
        var taken = 0

        compose.mainClock.autoAdvance = false
        compose.pausedSetContent {
            AreaScreen(
                store = store, areaId = area.id, version = 1,
                onTakeBefore = {}, onTakeAfter = { _, _ -> taken++ }, onOpenSession = {},
            )
        }
        compose.mainClock.advanceTimeByFrame()

        compose.press("Take AFTER photo")
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText("Use the sample BEFORE photo?").assertIsDisplayed()
        assertEquals("nothing is taken before the question is answered", 0, taken)

        compose.press("Use sample")
        compose.mainClock.advanceTimeByFrame()

        assertEquals("the answer takes the photo", 1, taken)
    }

    @Test
    fun aFinishedCheckShowsHowMuchOfTheFrameChanged() {
        val store = store()
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, photo("before.jpg").absolutePath)
        store.completeSession(session.id, photo("after.jpg").absolutePath, null, 4.5f, null)

        compose.mainClock.autoAdvance = false
        compose.pausedSetContent {
            AreaScreen(
                store = store, areaId = area.id, version = 1,
                onTakeBefore = {}, onTakeAfter = { _, _ -> }, onOpenSession = {},
            )
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText("Visible change: 4.5% of the frame").assertIsDisplayed()
    }
}
