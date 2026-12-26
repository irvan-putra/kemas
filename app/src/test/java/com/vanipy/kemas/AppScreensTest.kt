package com.vanipy.kemas

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.ui.AreaScreen
import com.vanipy.kemas.ui.HomeScreen
import com.vanipy.kemas.ui.SampleConfirmDialog
import com.vanipy.kemas.ui.formatClutter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The screens, driven the way a person drives them: read the text, press the thing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppScreensTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = Store(File(tmp.root, "data.json"))

    @Test
    fun `the home screen says there is no streak yet`() {
        val store = store()

        compose.setContent { HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = {}) }

        compose.onNodeWithText("kemas").assertIsDisplayed()
        compose.onNodeWithText("No streak yet - finish a before/after check.").assertIsDisplayed()
        compose.onNodeWithText("Area name (e.g. desk)").assertIsDisplayed()
    }

    @Test
    fun `adding an area writes it and asks for a redraw`() {
        val store = store()
        var added = 0
        compose.setContent {
            HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = { added++ })
        }

        compose.onNodeWithText("Area name (e.g. desk)").performTextInput("Kitchen")
        compose.onNodeWithText("Add").performClick()

        assertEquals(1, added)
        assertEquals(listOf("Kitchen"), store.areas().map { it.name })
    }

    @Test
    fun `an empty name adds nothing`() {
        val store = store()
        var added = 0
        compose.setContent {
            HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = { added++ })
        }

        compose.onNodeWithText("Area name (e.g. desk)").performTextInput("   ")
        compose.onNodeWithText("Add").performClick()

        assertEquals(0, added)
        assertTrue(store.areas().isEmpty())
    }

    @Test
    fun `an area on the list opens when it is pressed`() {
        val store = store()
        val area = store.addArea("Kitchen")
        var opened: String? = null
        compose.setContent {
            HomeScreen(store = store, version = 1, onOpenArea = { opened = it }, onAreaAdded = {})
        }

        compose.onNodeWithText("Kitchen").performClick()

        assertEquals(area.id, opened)
    }

    @Test
    fun `the demo switch says which way it is and turns the other way`() {
        val store = store()
        var toggles = 0
        compose.setContent {
            HomeScreen(
                store = store, version = 0, onOpenArea = {}, onAreaAdded = {},
                demoOn = false, onToggleDemo = { toggles++ },
            )
        }

        compose.onNodeWithText("Widget demo data: OFF - tap to show a made-up zone").performClick()

        assertEquals(1, toggles)
    }

    @Test
    fun `demo mode on says so in red words on the screen`() {
        val store = store()
        compose.setContent {
            HomeScreen(
                store = store, version = 0, onOpenArea = {}, onAreaAdded = {},
                demoOn = true, onToggleDemo = {},
            )
        }

        compose.onNodeWithText("DEMO - the widget shows a made-up zone with generic photos, not your real checks")
            .assertIsDisplayed()
        compose.onNodeWithText("Widget demo data: ON (made-up) - tap to switch back").assertIsDisplayed()
    }

    @Test
    fun `a streak of one day reads as one day`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val s = store.createSession(area.id, "/photos/before.jpg")
        store.completeSession(s.id, "/photos/after.jpg", null, 5f, null)

        compose.setContent { HomeScreen(store = store, version = 1, onOpenArea = {}, onAreaAdded = {}) }

        compose.onNodeWithText("Streak: 1 day").assertIsDisplayed()
    }

    @Test
    fun `a streak of more than one day reads as days`() {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val file = File(tmp.root, "two-days.json")
        file.writeText(
            """{"areas":[{"id":"a1","name":"Kitchen","createdAt":$now}],"sessions":[""" +
                """{"id":"s1","areaId":"a1","beforePath":"/b.jpg","afterPath":"/a.jpg","createdAt":${now - day},"completedAt":${now - day}},""" +
                """{"id":"s2","areaId":"a1","beforePath":"/b.jpg","afterPath":"/a.jpg","createdAt":$now,"completedAt":$now}]}"""
        )
        val store = Store(file)

        compose.setContent { HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = {}) }

        compose.onNodeWithText("Streak: 2 days").assertIsDisplayed()
    }

    @Test
    fun `an area with no check invites the before photo`() {
        val store = store()
        val area = store.addArea("Kitchen")
        var tookBefore = 0
        compose.setContent {
            AreaScreen(
                store = store, areaId = area.id, version = 0,
                onTakeBefore = { tookBefore++ }, onTakeAfter = {}, onOpenSession = {},
            )
        }

        compose.onNodeWithText("Kitchen").assertIsDisplayed()
        compose.onNodeWithText("Start a check - take BEFORE photo").performClick()

        assertEquals(1, tookBefore)
    }

    @Test
    fun `an open check asks for the after photo`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val s = store.createSession(area.id, "/photos/before.jpg")
        var tookAfter: String? = null
        compose.setContent {
            AreaScreen(
                store = store, areaId = area.id, version = 1,
                onTakeBefore = {}, onTakeAfter = { tookAfter = it }, onOpenSession = {},
            )
        }

        compose.onNodeWithText("Finished cleaning? Take the AFTER photo from the same spot.").assertIsDisplayed()
        compose.onNodeWithText("Take AFTER photo").performClick()

        assertEquals(s.id, tookAfter)
    }

    @Test
    fun `a sample check asks before it uses the sample photo`() {
        val store = store()
        val area = store.addArea("Kitchen sink (sample)")
        val s = store.createSession(area.id, "/photos/sample.jpg", sample = true)
        var tookAfter: String? = null
        compose.setContent {
            AreaScreen(
                store = store, areaId = area.id, version = 1,
                onTakeBefore = {}, onTakeAfter = { tookAfter = it }, onOpenSession = {},
            )
        }

        compose.onNodeWithText("Sample check").assertIsDisplayed()
        compose.onNodeWithText("Take AFTER photo").performClick()
        compose.onNodeWithText("Use the sample BEFORE photo?").assertIsDisplayed()
        compose.onNodeWithText("Use sample").performClick()

        assertEquals(s.id, tookAfter)
    }

    @Test
    fun `the sample question can be turned down`() {
        val store = store()
        val area = store.addArea("Kitchen sink (sample)")
        store.createSession(area.id, "/photos/sample.jpg", sample = true)
        var tookAfter: String? = null
        compose.setContent {
            AreaScreen(
                store = store, areaId = area.id, version = 1,
                onTakeBefore = {}, onTakeAfter = { tookAfter = it }, onOpenSession = {},
            )
        }

        compose.onNodeWithText("Take AFTER photo").performClick()
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(null, tookAfter)
    }

    @Test
    fun `the history lists finished checks with their change and opens one`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val s = store.createSession(area.id, "/photos/before.jpg")
        store.completeSession(s.id, "/photos/after.jpg", null, 12.5f, null)
        var opened: String? = null
        compose.setContent {
            AreaScreen(
                store = store, areaId = area.id, version = 1,
                onTakeBefore = {}, onTakeAfter = {}, onOpenSession = { opened = it },
            )
        }

        compose.onNodeWithText("Visible change: 12.5% of the frame").assertIsDisplayed()
        compose.onNodeWithText("Visible change: 12.5% of the frame").performClick()

        assertEquals(s.id, opened)
    }

    @Test
    fun `a sample check in the history says it is a sample`() {
        val store = store()
        val area = store.addArea("Kitchen")
        val s = store.createSession(area.id, "/photos/before.jpg", sample = true)
        store.completeSession(s.id, "/photos/after.jpg", null, 3f, null)
        compose.setContent {
            AreaScreen(
                store = store, areaId = area.id, version = 1,
                onTakeBefore = {}, onTakeAfter = {}, onOpenSession = {},
            )
        }

        compose.onNodeWithText("(sample)", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the clutter line names every class with its before and after`() {
        val text = formatClutter(mapOf("cup" to 3, "book" to 1), mapOf("cup" to 1))

        assertEquals("Items detected: 4 before -> 1 after (book: 1 -> 0, cup: 3 -> 1)", text)
    }

    @Test
    fun `nothing detected says so rather than showing an empty list`() {
        assertEquals(
            "Items detected: none of the tracked object types in either photo.",
            formatClutter(emptyMap(), emptyMap()),
        )
    }

    @Test
    fun `the sample dialog offers both answers`() {
        var confirmed = 0
        var dismissed = 0
        compose.setContent { SampleConfirmDialog(onConfirm = { confirmed++ }, onDismiss = { dismissed++ }) }

        compose.onNodeWithText("Use sample").performClick()
        assertEquals(1, confirmed)

        compose.onNodeWithText("Cancel").performClick()
        assertEquals(1, dismissed)
    }
}
