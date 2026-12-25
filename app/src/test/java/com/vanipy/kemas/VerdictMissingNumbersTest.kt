package com.vanipy.kemas

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.settle
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.ui.VerdictScreen
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * A finished check whose record carries none of the three measurements: no change percentage, no
 * verdict word, no clutter summary.
 *
 * <p>Every other test hands the screen a check that was measured, so the three "only if there is
 * something to say" lines were never skipped. That is the state a check written by an earlier
 * build of the app is in, and the screen has to show its picture and say nothing else.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VerdictMissingNumbersTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun png(name: String): File {
        val bmp = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF101010.toInt())
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    @Test
    fun `a check with nothing measured shows its picture and none of the three lines`() {
        val before = png("before.png")
        val after = png("after.png")
        val overlay = png("overlay.png")
        val db = File(tmp.root, "db.json")
        db.writeText(
            """{"areas":[{"id":"a1","name":"Kitchen","createdAt":1}],"sessions":[""" +
                """{"id":"s1","areaId":"a1","beforePath":"${before.absolutePath}",""" +
                """"afterPath":"${after.absolutePath}","overlayPath":"${overlay.absolutePath}",""" +
                """"completedAt":${System.currentTimeMillis()}}]}""",
        )
        val store = Store(db)

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = tmp.root,
                sessionId = "s1",
                afterPathPending = null,
                onDone = {},
            )
        }

        compose
            .onNodeWithText(
                "Red marks what visibly changed between your photos. That is a visual aid, not a cleanliness judgment.",
            )
            .assertIsDisplayed()
        compose.onNodeWithText("Visible change", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Counts recognizable objects only", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a check that is no longer there says there is nothing to compare`() {
        // The record itself is gone: the screen's own guard, kept in this audit because here a
        // test can ask for a check that is not there. It is the arm where the session is null
        // before any of the three lines is even considered.
        val db = File(tmp.root, "db-gone.json")
        db.writeText("""{"areas":[{"id":"a1","name":"Kitchen","createdAt":1}],"sessions":[]}""")
        val store = Store(db)

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = tmp.root,
                sessionId = "gone",
                afterPathPending = null,
                onDone = {},
            )
        }

        compose.onNodeWithText("No comparison available yet.").assertIsDisplayed()
    }

    @Test
    fun `a finished check handed an after photo does not compare again`() {
        // The screen is given an after photo path for a check that is already finished. It has to
        // leave it alone and show what was stored, rather than start a second comparison over it.
        val before = png("before.png")
        val after = png("after.png")
        val overlay = png("overlay.png")
        val db = File(tmp.root, "db-done.json")
        db.writeText(
            """{"areas":[{"id":"a1","name":"Kitchen","createdAt":1}],"sessions":[""" +
                """{"id":"s3","areaId":"a1","beforePath":"${before.absolutePath}",""" +
                """"afterPath":"${after.absolutePath}","overlayPath":"${overlay.absolutePath}",""" +
                """"completedAt":${System.currentTimeMillis()},"changedPercent":12.5}]}""",
        )
        val store = Store(db)

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = tmp.root,
                sessionId = "s3",
                afterPathPending = after.absolutePath,
                onDone = {},
            )
        }
        compose.settle()

        compose.onNodeWithText("Visible change: 12.5% of the frame").assertIsDisplayed()
    }
}
