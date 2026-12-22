package com.vanipy.kemas.ui

import android.graphics.Bitmap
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
 * The composables called the other way round from how the app happens to call them today: without
 * their optional parameters, for an area that no longer exists, and with a finished check that has
 * words and a summary to show.
 *
 * Deliberately without composition tracing: with a tracer installed this class did not settle on
 * the CI runner (Espresso's AppNotIdleException), and the tracing path for these screens is covered
 * in the classes that render them with the tracer on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeBranchesTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun photo(name: String): File {
        val bmp = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF884422.toInt())
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    @Test
    fun `home screen with its optional parameters left out`() {
        val store = Store(File(tmp.root, "data.json"))
        store.addArea("Desk")
        compose.setContent {
            HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = {})
        }
        compose.onNodeWithText("kemas").assertIsDisplayed()
        compose.onNodeWithText("Widget demo data: OFF - tap to show a made-up zone").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Desk").assertIsDisplayed()
    }

    @Test
    fun `the sample dialog answers yes and no`() {
        var confirmed = 0
        var dismissed = 0
        compose.setContent {
            SampleConfirmDialog(onConfirm = { confirmed++ }, onDismiss = { dismissed++ })
        }
        compose.onNodeWithText("Use sample").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
        assertEquals(1, confirmed)
        assertEquals(1, dismissed)
    }

    @Test
    fun `an area that is gone still shows a heading and its history`() {
        val store = Store(File(tmp.root, "data.json"))
        compose.setContent {
            // The app's own wrapper, so this screen composes the way it does in the app rather than
            // against bare defaults.
            androidx.compose.material3.MaterialTheme {
                androidx.compose.material3.Surface {
                    AreaScreen(
                        store = store,
                        areaId = "gone",
                        version = 0,
                        onTakeBefore = {},
                        onTakeAfter = {},
                        onOpenSession = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Area").assertIsDisplayed()
        compose.onNodeWithText("Start a check - take BEFORE photo").assertIsDisplayed()
        compose.onNodeWithText("History").assertIsDisplayed()
    }

    @Test
    fun `a finished check shows its verdict and its object counts`() {
        val store = Store(File(tmp.root, "data.json"))
        val before = photo("before.png")
        val after = photo("after.png")
        val overlay = photo("overlay.png")
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, before.absolutePath)
        store.completeSession(
            session.id,
            after.absolutePath,
            overlay.absolutePath,
            33.0f,
            "Looks cleared: 3 recognized items before, 1 after (cup 2->0).",
            "Items detected: 3 before -> 1 after (cup: 2 -> 0)",
        )
        compose.setContent {
            VerdictScreen(
                store = store,
                photosDir = tmp.newFolder("photos"),
                sessionId = session.id,
                afterPathPending = null,
                onDone = {},
            )
        }
        compose.waitForIdle()
        compose.onNodeWithText("Visible change: 33.0% of the frame").assertIsDisplayed()
        compose.onNodeWithText("Looks cleared: 3 recognized items before, 1 after (cup 2->0).").assertIsDisplayed()
        compose.onNodeWithText("Items detected: 3 before -> 1 after (cup: 2 -> 0)").assertIsDisplayed()
        compose.onNodeWithText("Counts recognizable objects only - it does not see dust, wiping, or everything else.")
            .assertIsDisplayed()
    }
}
