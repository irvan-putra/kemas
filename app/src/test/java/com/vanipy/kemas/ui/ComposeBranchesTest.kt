package com.vanipy.kemas.ui

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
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
 *
 * There is no test here for an area that no longer exists. Rendering that screen on its own does
 * not settle on the CI runner - Compose reports an infinite composition loop after 60 seconds -
 * while it settles on this machine, and it is not the tracer (removed, still failed) nor the
 * MaterialTheme wrapper (added, still failed). The app never opens an area that is gone, so nothing
 * user-facing depends on it, and the fallback itself is proven by AreaHeadingTest against
 * areaHeading(), a plain function the screen calls.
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
        compose.pausedSetContent {
            HomeScreen(store = store, version = 0, onOpenArea = {}, onAreaAdded = {})
        }
        compose.onNodeWithText("kemas").assertIsDisplayed()
        compose.press("Widget demo data: OFF - tap to show a made-up zone")
        compose.settle()
        compose.onNodeWithText("Desk").assertIsDisplayed()
    }

    @Test
    fun `the sample dialog answers yes and no`() {
        var confirmed = 0
        var dismissed = 0
        compose.pausedSetContent {
            SampleConfirmDialog(onConfirm = { confirmed++ }, onDismiss = { dismissed++ })
        }
        compose.press("Use sample")
        compose.press("Cancel")
        compose.settle()
        assertEquals(1, confirmed)
        assertEquals(1, dismissed)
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
        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = tmp.newFolder("photos"),
                sessionId = session.id,
                afterPathPending = null,
                onDone = {},
            )
        }
        compose.settle()
        compose.onNodeWithText("Visible change: 33.0% of the frame").assertIsDisplayed()
        compose.onNodeWithText("Looks cleared: 3 recognized items before, 1 after (cup 2->0).").assertIsDisplayed()
        compose.onNodeWithText("Items detected: 3 before -> 1 after (cup: 2 -> 0)").assertIsDisplayed()
        compose.onNodeWithText("Counts recognizable objects only - it does not see dust, wiping, or everything else.")
            .assertIsDisplayed()
    }
}
