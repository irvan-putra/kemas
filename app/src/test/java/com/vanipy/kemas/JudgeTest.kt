package com.vanipy.kemas

import com.vanipy.kemas.analysis.PendingJudge
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The judge that ships: it says it is not here rather than pretending to judge. */
class JudgeTest {
    @Test
    fun `the pending judge says it is not available`() {
        val judge = PendingJudge()

        assertFalse(judge.available)
        assertEquals(
            "On-device judge not included in this build. Capture and comparison work; " +
                "the private on-device AI judge is a separate decision.",
            judge.status,
        )
    }

    @Test
    fun `judging returns that same message rather than a verdict`() = runBlocking {
        val judge = PendingJudge()

        assertEquals(judge.status, judge.judge("/before.jpg", "/after.jpg"))
    }
}
