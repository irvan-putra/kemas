package com.vanipy.kemas.ui

import com.vanipy.kemas.testing.pausedSetContent
import com.vanipy.kemas.testing.press
import com.vanipy.kemas.testing.settle
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The safe-area wrapper: its default insets, an explicit set, and a recomposition inside it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppSafeAreaTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `content shows with the default insets`() {
        compose.pausedSetContent { AppSafeArea { Text("inside") } }
        compose.onNodeWithText("inside").assertIsDisplayed()
    }

    @Test
    fun `content shows with an explicit set of insets`() {
        compose.pausedSetContent { AppSafeArea(insets = WindowInsets(0)) { Text("inside") } }
        compose.onNodeWithText("inside").assertIsDisplayed()
    }

    @Test
    fun `a value that changes inside the wrapper is shown`() {
        compose.pausedSetContent {
            var n by remember { mutableIntStateOf(0) }
            AppSafeArea {
                Text("count $n", modifier = Modifier)
                androidx.compose.material3.TextButton(onClick = { n++ }) { Text("bump") }
            }
        }
        compose.press("bump")
        compose.settle()
        compose.onNodeWithText("count 1").assertIsDisplayed()
    }
}
