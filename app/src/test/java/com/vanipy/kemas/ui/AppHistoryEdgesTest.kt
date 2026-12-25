package com.vanipy.kemas.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.settle
import com.vanipy.kemas.testing.press
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * A finished check whose record has no measured change.
 *
 * <p>The screen shows "Visible change" only when the record carries a number, and a record written
 * by an older version of the app does not. That null arm was the one the HTML report named as
 * missed on App.kt 338: every test that reached the history had a record with a percentage in it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppHistoryEdgesTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a finished check with no measured change shows no change line`() {
        val file = File(tmp.root, "data.json")
        val store = Store(file)
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, File(tmp.root, "before.png").absolutePath)
        store.completeSession(session.id, File(tmp.root, "after.png").absolutePath, null, 12.5f, null)

        // The same record as an older version wrote it: finished, with no measured change.
        file.writeText(file.readText().replace(Regex("\"changedPercent\": [0-9.]+,?\\s*"), ""))
        val reopened = Store(file)

        compose.pausedSetContent {
            AreaScreen(
                store = reopened, areaId = area.id, version = 1,
                onTakeBefore = {}, onTakeAfter = {}, onOpenSession = {},
            )
        }

        compose.onNodeWithText("Visible change", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a finished check whose after photo is gone still opens its result`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, File(tmp.root, "before.png").absolutePath)
        // The record is finished, and the AFTER photo it names is not on this phone any more.
        store.completeSession(session.id, File(tmp.root, "gone.png").absolutePath, null, 12.5f, "TIDY")
        val photos = tmp.newFolder("photos")

        compose.pausedSetContent {
            App(store = store, photosDir = photos, shutter = { _, _, _, _ -> })
        }

        compose.press("Kitchen")
        compose.press("Visible change: 12.5% of the frame")
        compose.settle(1_500)

        // The verdict screen is reached with no pending photo to compare, and shows what was stored.
        compose.onNodeWithText("Result").assertIsDisplayed()
    }
}
