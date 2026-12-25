package com.vanipy.kemas.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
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
                onTakeBefore = {}, onTakeAfter = { _, _ -> }, onOpenSession = {},
            )
        }

        compose.onNodeWithText("Visible change", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a result whose record carries no numbers still shows its picture`() {
        val file = File(tmp.root, "data.json")
        val store = Store(file)
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, File(tmp.root, "before.png").absolutePath)
        store.completeSession(session.id, File(tmp.root, "after.png").absolutePath, null, 12.5f, null)
        // A record written before the app measured or judged anything: it has its overlay, and
        // none of the three numbers the result screen prints beside it.
        file.writeText(file.readText().replace(Regex("\"changedPercent\": [0-9.]+,?\\s*"), ""))
        val photos = tmp.newFolder("photos")
        val overlay = File(photos, "overlay-${session.id}.jpg")
        val bmp = android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888)
        overlay.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }

        compose.pausedSetContent {
            VerdictScreen(
                store = Store(file), photosDir = photos, sessionId = session.id,
                afterPathPending = null, onDone = {},
            )
        }
        compose.settle(1_500)

        compose.onNodeWithText("Result").assertIsDisplayed()
        compose.onNodeWithText("Visible change", substring = true).assertDoesNotExist()
    }
}
