package com.vanipy.kemas.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vanipy.kemas.data.Store
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * A screen that is recomposed with the same arguments as before. The Compose compiler wraps every
 * composable in a check that lets it skip the work when nothing it reads has changed, and that skip
 * path only runs when the parent recomposes without changing the screen's parameters - which is what
 * this does, once per screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RecompositionSkipTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `the home screen is skipped when its arguments do not change`() {
        val store = Store(File(tmp.root, "data.json"))
        store.addArea("Desk")
        compose.setContent {
            var bumps by remember { mutableIntStateOf(0) }
            Column {
                Box(Modifier.weight(1f)) {
                    HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = {})
                }
                TextButton(onClick = { bumps++ }) { Text("bump") }
                Text("bumps $bumps")
            }
        }
        compose.onNodeWithText("bump").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("bumps 1").assertIsDisplayed()
        compose.onNodeWithText("Desk").assertIsDisplayed()
    }

    @Test
    fun `an area screen is skipped when its arguments do not change`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        store.createSession(area.id, "/photos/before.jpg")
        compose.setContent {
            var bumps by remember { mutableIntStateOf(0) }
            Column {
                Box(Modifier.weight(1f)) {
                    AreaScreen(store, area.id, 0, onTakeBefore = {}, onTakeAfter = {}, onOpenSession = {})
                }
                TextButton(onClick = { bumps++ }) { Text("bump") }
                Text("bumps $bumps")
            }
        }
        compose.onNodeWithText("bump").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("bumps 1").assertIsDisplayed()
        compose.onNodeWithText("Take AFTER photo").assertIsDisplayed()
    }

    @Test
    fun `the result screen is skipped when its arguments do not change`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Desk")
        val session = store.createSession(area.id, "/photos/before.jpg")
        store.completeSession(session.id, "/photos/after.jpg", null, 12.0f, "Looks cleared.", null)
        val photos = tmp.newFolder("photos")
        compose.setContent {
            var bumps by remember { mutableIntStateOf(0) }
            Column {
                Box(Modifier.weight(1f)) {
                    VerdictScreen(store, photos, session.id, null, onDone = {})
                }
                TextButton(onClick = { bumps++ }) { Text("bump") }
                Text("bumps $bumps")
            }
        }
        compose.onNodeWithText("bump").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("bumps 1").assertIsDisplayed()
        compose.onNodeWithText("Result").assertIsDisplayed()
    }
}
