package com.vanipy.kemas

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.ui.HomeScreen
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The streak line, in its singular form: one day is "1 day".
 *
 * <p>That arm was the one the HTML report named as missed on App.kt 184: every test that had a
 * streak at all had a streak longer than a day.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeStreakTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun store() = Store(File(tmp.root, "data.json"))

    /** A check finished today, which is all a one-day streak needs. */
    private fun finishOneCheckToday(store: Store) {
        val area = store.addArea("Kitchen")
        val s = store.createSession(area.id, File(tmp.root, "before.jpg").absolutePath)
        store.completeSession(s.id, File(tmp.root, "after.jpg").absolutePath, null, 12.5f, "TIDY")
    }

    @Test
    fun `a streak longer than one day is said in the plural`() {
        // Two days running. This is the arm the singular test above cannot reach: the wording
        // switches on whether the streak is exactly one, so only a streak of two or more reads
        // "days", and no test had ever had one.
        val day = 86_400_000L
        val today = System.currentTimeMillis() / day * day + 1_000
        val file = File(tmp.root, "db-plural.json")
        file.writeText(
            """{"areas":[],"sessions":[""" +
                """{"id":"s1","areaId":"a1","beforePath":"/b1.jpg","afterPath":"/a1.jpg","completedAt":$today},""" +
                """{"id":"s2","areaId":"a1","beforePath":"/b2.jpg","afterPath":"/a2.jpg","completedAt":${today - day}}""" +
                """]}""",
        )
        val store = Store(file)

        compose.pausedSetContent { HomeScreen(store = store, version = 1, onOpenArea = {}, onAreaAdded = {}) }

        compose.onNodeWithText("Streak: 2 days").assertIsDisplayed()
    }

    @Test
    fun `a streak of one day is said in the singular`() {
        val store = store()
        finishOneCheckToday(store)

        compose.pausedSetContent { HomeScreen(store = store, version = 1, onOpenArea = {}, onAreaAdded = {}) }

        compose.onNodeWithText("Streak: 1 day").assertIsDisplayed()
    }
}
