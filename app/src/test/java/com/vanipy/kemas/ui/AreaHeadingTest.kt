package com.vanipy.kemas.ui

import com.vanipy.kemas.data.Area
import org.junit.Assert.assertEquals
import org.junit.Test

/** The heading an area screen shows, including when the area is not there any more. */
class AreaHeadingTest {
    @Test
    fun `an area that is there is named`() {
        assertEquals("Kitchen counter", areaHeading(Area(name = "Kitchen counter")))
    }

    @Test
    fun `an area that is gone still has a heading`() {
        assertEquals("Area", areaHeading(null))
    }
}
