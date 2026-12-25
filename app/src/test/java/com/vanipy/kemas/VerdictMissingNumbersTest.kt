package com.vanipy.kemas

import com.vanipy.kemas.testing.pausedSetContent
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
 * <p>Both directions: the three lines appear when the record has them and are absent when it does
 * not. The absent direction is the state a check written by an earlier build of the app is in.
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
    fun `a measured check says all three things over its picture`() {
        val before = png("before.png")
        val after = png("after.png")
        val overlay = png("overlay.png")
        val db = File(tmp.root, "db-measured.json")
        db.writeText(
            """{"areas":[{"id":"a1","name":"Kitchen","createdAt":1}],"sessions":[""" +
                """{"id":"s2","areaId":"a1","beforePath":"${before.absolutePath}",""" +
                """"afterPath":"${after.absolutePath}","overlayPath":"${overlay.absolutePath}",""" +
                """"completedAt":${System.currentTimeMillis()},"changedPercent":42.5,""" +
                """"verdict":"TIDY","clutterSummary":"Items detected: 3 to 1"}]}""",
        )
        val store = Store(db)

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = tmp.root,
                sessionId = "s2",
                afterPathPending = null,
                onDone = {},
            )
        }

        compose.onNodeWithText("Visible change: 42.5% of the frame").assertIsDisplayed()
        compose.onNodeWithText("TIDY").assertIsDisplayed()
        compose.onNodeWithText("Items detected: 3 to 1").assertIsDisplayed()
    }
}
