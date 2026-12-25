package com.vanipy.kemas

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.settle
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.vanipy.kemas.data.Store
import com.vanipy.kemas.ui.Comparison
import com.vanipy.kemas.ui.VerdictScreen
import kotlinx.coroutines.CompletableDeferred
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
 * A second after photo arriving while the first comparison is still running. The comparison is held
 * open by the test, so the state is produced rather than raced: the screen must not start a second
 * comparison over the first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VerdictMidComparisonTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private fun png(name: String): File {
        val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val file = File(tmp.root, name)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    @Test
    fun `a second after photo arriving while a comparison runs is not compared`() {
        val store = Store(File(tmp.root, "data.json"))
        val area = store.addArea("Kitchen")
        val session = store.createSession(area.id, png("before.png").absolutePath)
        val first = png("after-1.png")
        val second = png("after-2.png")
        var pending by mutableStateOf<String?>(null)
        val held = CompletableDeferred<Unit>()
        var comparisons = 0

        compose.pausedSetContent {
            VerdictScreen(
                store = store,
                photosDir = tmp.root,
                sessionId = session.id,
                afterPathPending = pending,
                onDone = {},
                compare = { _, _, _, id ->
                    comparisons++
                    held.await()
                    Comparison(
                        overlayPath = File(tmp.root, "overlay-$id.jpg").absolutePath,
                        overlay = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888),
                        percent = 1f,
                        verdict = null,
                        clutter = null,
                    )
                },
            )
        }

        compose.runOnUiThread { pending = first.absolutePath }
        compose.settle()
        compose.runOnUiThread { pending = second.absolutePath }
        compose.settle()
        held.complete(Unit)
        compose.settle()

        assertEquals("the second photo did not start a second comparison", 1, comparisons)
    }
}
