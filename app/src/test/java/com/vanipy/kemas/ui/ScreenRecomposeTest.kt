package com.vanipy.kemas.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The two list screens read again after the data behind them changes.
 *
 * A screen keeps what it has read until the version it was given changes, so a test that only draws
 * it once never proves the second read - which is the read a person gets when they add an area or a
 * check and the list has to show it. Each case changes the store, bumps the version the screen is
 * given, and asks the screen what it shows now.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenRecomposeTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = Store(File(tmp.root, "data.json"))

    @Test
    fun `the home screen reads the areas again when the version changes`() {
        val store = store()
        store.addArea("Kitchen")
        compose.pausedSetContent {
            var version by remember { mutableStateOf(0) }
            TextButton(onClick = { version++ }) { Text("bump") }
            HomeScreen(
                store = store,
                version = version,
                onOpenArea = {},
                onAreaAdded = { version++ },
                onAreaDeleted = { version++ },
            )
        }

        compose.onNodeWithText("Kitchen").assertIsDisplayed()
        store.addArea("Hall")
        compose.press("bump")
        compose.settle()
        compose.onNodeWithText("Hall").assertIsDisplayed()
    }

    @Test
    fun `the area screen works with the change callback left to its default`() {
        // The default is what a caller that does not care about redraws gets, and it is a lambda like
        // any other: it only counts once something calls it, which is what deleting a check does.
        val store = store()
        val area = store.addArea("Kitchen")
        store.createSession(area.id, "/photos/before.jpg")
        compose.pausedSetContent {
            AreaScreen(
                store = store,
                areaId = area.id,
                version = 0,
                onTakeBefore = {},
                onTakeAfter = { },
                onOpenSession = {},
            )
        }

        compose.press("Delete this check")
        compose.settle()
        compose.press("Delete it")
        compose.settle()

        org.junit.Assert.assertEquals("the check is gone", 0, store.sessionsFor(area.id).size)
    }

    @Test
    fun `the area screen reads its checks again when the version changes`() {
        val store = store()
        val area = store.addArea("Kitchen")
        compose.pausedSetContent {
            var version by remember { mutableStateOf(0) }
            TextButton(onClick = { version++ }) { Text("bump") }
            AreaScreen(
                store = store,
                areaId = area.id,
                version = version,
                onTakeBefore = {},
                onTakeAfter = { },
                onOpenSession = {},
                onChanged = { version++ },
            )
        }

        compose.onNodeWithText("Start a check - take BEFORE photo").assertIsDisplayed()
        store.createSession(area.id, "/photos/before.jpg")
        compose.press("bump")
        compose.settle()
        compose.onNodeWithText("Finished cleaning? Take the AFTER photo from the same spot.").assertIsDisplayed()
    }
}
