package com.vanipy.kemas

import com.vanipy.kemas.analysis.YoloDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/** The output size the decoder expects, and what it does when it gets something else. */
class YoloDecoderEdgesTest {

    @Test
    fun `an output of the wrong size is refused rather than read past its end`() {
        try {
            YoloDecoder.decode(FloatArray(10))
            fail("ten numbers are not a YOLO output")
        } catch (e: IllegalArgumentException) {
            assertEquals("unexpected output size 10", e.message)
        }
    }
}
