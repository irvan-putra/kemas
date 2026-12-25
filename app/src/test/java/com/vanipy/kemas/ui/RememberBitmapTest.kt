package com.vanipy.kemas.ui

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import android.graphics.Bitmap
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The photo the screen remembers: a real one comes back, and a file that cannot be decoded comes
 * back as nothing instead of taking the screen down with it.
 *
 * <p>That failure arm was the one the HTML report named as missed on Camera.kt 46: every test that
 * reached this function handed it a path that decoded.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RememberBitmapTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a photo that cannot be decoded leaves the screen with no picture`() {
        val broken = tmp.newFile("broken.jpg").apply { writeText("this is not a photo") }

        compose.pausedSetContent {
            val bitmap: Bitmap? = rememberBitmap(broken.absolutePath)
            Text(if (bitmap == null) "no picture" else "picture")
        }

        compose.onNodeWithText("no picture").assertIsDisplayed()
    }

    @Test
    fun `a photo that decodes is handed to the screen`() {
        val file = tmp.newFile("photo.png")
        val bmp = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        compose.pausedSetContent {
            val bitmap: Bitmap? = rememberBitmap(file.absolutePath)
            Text(if (bitmap == null) "no picture" else "picture")
        }

        compose.onNodeWithText("picture").assertIsDisplayed()
    }

    @Test
    fun `no path at all is no picture`() {
        compose.pausedSetContent {
            val bitmap: Bitmap? = rememberBitmap(null)
            Text(if (bitmap == null) "no picture" else "picture")
        }

        compose.onNodeWithText("no picture").assertIsDisplayed()
    }
}
