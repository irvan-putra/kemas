package com.vanipy.kemas

import android.Manifest
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The camera, on a device.
 *
 * Binding a preview and a capture use case needs a camera, which a JVM does not have, so
 * `CameraBinder` cannot be reached from a JVM test. This test opens the app, walks to the sample
 * check's AFTER photo, presses the shutter and waits for the result screen: that is the real
 * binding, the real capture, and the app's own callback for it, running on the emulator.
 */
@RunWith(AndroidJUnit4::class)
class CaptureInstrumentedTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    companion object {
        @BeforeClass
        @JvmStatic
        fun grantTheCamera() {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.CAMERA,
            )
        }
    }

    @Test
    fun theShutterBindsTheCameraAndTakesAPhoto() {
        compose.waitForIdle()
        compose.onNodeWithText("Kitchen sink (sample)").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Take AFTER photo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Use sample").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Take the AFTER photo from the same spot").assertExists()
        compose.onNodeWithText("Take photo").performClick()

        // Wait for either outcome, then say which one happened: a camera that will not open is a
        // different failure from a shutter that never answers, and the message has to say so.
        compose.waitUntil(timeoutMillis = 30_000) {
            compose.onAllNodesWithText("Result").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Camera error:", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        val errors = compose.onAllNodesWithText("Camera error:", substring = true)
            .fetchSemanticsNodes()
            .map { node -> node.config.toString() }
        org.junit.Assert.assertTrue(
            "the camera did not open on this device: $errors",
            errors.isEmpty(),
        )
        compose.onNodeWithText("Result").assertExists()
    }
}
