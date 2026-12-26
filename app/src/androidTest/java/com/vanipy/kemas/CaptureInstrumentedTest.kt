package com.vanipy.kemas

import android.Manifest
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
        /**
         * How long to wait for the device to answer.
         *
         * A ceiling on waiting, not a weaker assertion: on the headless emulator the camera can
         * take tens of seconds to bind under swiftshader, and a thirty-second ceiling turned that
         * slowness into a failure on one run of a commit that had passed on the run before.
         */
        private const val WAIT_FOR_THE_DEVICE = 90_000L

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
        // The shutter is disabled until the camera is bound, so wait for the binding to finish
        // either way: the shutter becomes enabled, or the app says the camera would not open.
        // Waiting only for the shutter turned a binding that failed into a bare timeout, with
        // nothing in it to say whether the device was slow or the camera never came up.
        compose.waitUntil(timeoutMillis = WAIT_FOR_THE_DEVICE) {
            shutterIsEnabled() || cameraErrors().isNotEmpty()
        }
        org.junit.Assert.assertTrue(
            "the camera did not bind on this device: ${cameraErrors()}; " +
                "cameras on the device: ${cameraInventory()}",
            cameraErrors().isEmpty(),
        )
        compose.onNodeWithText("Take photo").performClick()

        // Wait for either outcome, then say which one happened: a camera that will not open is a
        // different failure from a shutter that never answers, and the message has to say so.
        compose.waitUntil(timeoutMillis = WAIT_FOR_THE_DEVICE) {
            compose.onAllNodesWithText("Result").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Camera error:", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        val errors = compose.onAllNodesWithText("Camera error:", substring = true)
            .fetchSemanticsNodes()
            .map { node -> node.config.toString() }
        // What the device actually offers, in the failure message. Two runs have now failed
        // with "Not bound to a valid Camera" under two different emulator camera options, and
        // without the inventory there is no way to tell a device with no usable back camera
        // from a binding that cannot use the one it has.
        org.junit.Assert.assertTrue(
            "the camera did not open on this device: $errors; cameras on the device: ${cameraInventory()}",
            errors.isEmpty(),
        )
        compose.onNodeWithText("Result").assertExists()
    }

    @Test
    fun theShutterAlsoStartsACheckFromTheBeforePhoto() {
        // The other half of the camera's callback: the BEFORE photo, which starts a check instead of
        // opening the result. The sample check above only ever takes an AFTER photo, so the app's
        // own callback for a BEFORE capture had never run on a device.
        compose.waitForIdle()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Desk")
        compose.onNodeWithText("Add").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Desk").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Start a check - take BEFORE photo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Take the BEFORE photo").assertExists()

        compose.waitUntil(timeoutMillis = WAIT_FOR_THE_DEVICE) {
            compose.onAllNodesWithText("Take photo").fetchSemanticsNodes().any { node ->
                !node.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled)
            }
        }
        compose.onNodeWithText("Take photo").performClick()

        // Back on the area, with the check it started waiting for its AFTER photo.
        compose.waitUntil(timeoutMillis = WAIT_FOR_THE_DEVICE) {
            compose.onAllNodesWithText("Take AFTER photo").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Camera error:", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        val errors = compose.onAllNodesWithText("Camera error:", substring = true)
            .fetchSemanticsNodes()
            .map { node -> node.config.toString() }
        org.junit.Assert.assertTrue(
            "the camera did not open on this device: $errors; cameras on the device: ${cameraInventory()}",
            errors.isEmpty(),
        )
        compose.onNodeWithText("Take AFTER photo").assertExists()
    }

    /** The device's cameras and what each reports, for the failure message. */
    private fun shutterIsEnabled(): Boolean =
        compose.onAllNodesWithText("Take photo").fetchSemanticsNodes().any { node ->
            !node.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled)
        }

    private fun cameraErrors(): List<String> =
        compose.onAllNodesWithText("Camera error:", substring = true)
            .fetchSemanticsNodes()
            .map { node -> node.config.toString() }

    private fun cameraInventory(): String = runCatching {
        val manager = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .targetContext.getSystemService(android.content.Context.CAMERA_SERVICE)
            as android.hardware.camera2.CameraManager
        manager.cameraIdList.joinToString { id ->
            val c = manager.getCameraCharacteristics(id)
            val facing = c.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING)
            val flash = c.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE)
            val level = c.get(android.hardware.camera2.CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
            val sizes = c.get(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(android.graphics.ImageFormat.JPEG)
                ?.joinToString(",") { "${it.width}x${it.height}" }
                ?: "no jpeg sizes"
            "$id(facing=$facing,flash=$flash,level=$level,jpeg=[$sizes])"
        }.ifEmpty { "none reported" }
    }.getOrElse { "could not read the camera service: $it" }
}
