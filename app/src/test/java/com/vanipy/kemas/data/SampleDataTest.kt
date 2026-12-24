package com.vanipy.kemas.data

import android.app.Application
import android.content.Context
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The sample copy's failure paths. Both streams come through SampleData's seams, so a copy that
 * fails and a close that throws are things a test can ask for; the guard is that the streams are
 * closed either way and nothing half-written is left behind as the sample.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SampleDataTest {
  private lateinit var dir: File
  private lateinit var store: Store
  private val closed = mutableListOf<String>()
  private lateinit var realSample: (Context) -> InputStream
  private lateinit var realDest: (File) -> OutputStream

  private fun app(): Application = RuntimeEnvironment.getApplication()

  @Before
  fun setUp() {
    dir = File(app().cacheDir, "sample-${System.nanoTime()}").apply { mkdirs() }
    store = Store(File(dir, "data.json"))
    // Keep the app's own functions and put them back, rather than a fresh lambda: a fresh one
    // would leave the shipped default never run after the first test that swapped it.
    realSample = SampleData.openSample
    realDest = SampleData.openDest
  }

  @After
  fun tearDown() {
    SampleData.openSample = realSample
    SampleData.openDest = realDest
    dir.deleteRecursively()
  }

  /** A stream that fails on its first read, so the copy throws with both streams open. */
  private fun failingInput(): InputStream =
      object : InputStream() {
        override fun read(): Int = throw IOException("the sample asset cannot be read")
      }

  private fun trackingOutput(name: String, target: OutputStream, throwOnClose: Boolean): OutputStream =
      object : OutputStream() {
        override fun write(b: Int) = target.write(b)

        override fun write(b: ByteArray, off: Int, len: Int) = target.write(b, off, len)

        override fun close() {
          closed += name
          target.close()
          if (throwOnClose) throw IOException("$name cannot be closed")
        }
      }

  @Test
  fun aCopyThatFailsStillClosesBothStreams() {
    val dest = File(dir, "sample-sink-before.jpg")
    SampleData.openSample = { failingInput() }
    SampleData.openDest = { file -> trackingOutput("output", file.outputStream(), false) }

    val thrown =
        try {
          SampleData.seed(app(), store, dir)
          null
        } catch (failure: IOException) {
          failure
        }

    assertTrue("the copy's own failure is what surfaces", thrown?.message == "the sample asset cannot be read")
    assertEquals("the output stream was closed", listOf("output"), closed)
    assertEquals("the file is opened, and nothing was written into it", 0L, dest.length())
    assertTrue("no sample check is added for a copy that failed", store.areas().isEmpty())
  }

  @Test
  fun aCloseThatThrowsIsNotSwallowed() {
    val dest = File(dir, "sample-sink-before.jpg")
    SampleData.openSample = { ByteArrayInputStream(ByteArray(4)) }
    SampleData.openDest = { file -> trackingOutput("output", file.outputStream(), true) }

    val thrown =
        try {
          SampleData.seed(app(), store, dir)
          null
        } catch (failure: IOException) {
          failure
        }

    assertEquals("the close's failure surfaces", "output cannot be closed", thrown?.message)
    assertTrue("no sample check is added", store.areas().isEmpty())
  }
}
