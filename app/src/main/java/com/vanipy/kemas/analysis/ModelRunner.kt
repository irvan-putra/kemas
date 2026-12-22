package com.vanipy.kemas.analysis

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * The one place the app touches TensorFlow Lite's native library: it maps the bundled model and
 * runs it.
 *
 * TensorFlow Lite ships no desktop library, so this class cannot run in a JVM unit test at all: any
 * path through it throws UnsatisfiedLinkError before a single instruction of the app's own logic
 * runs. It is kept separate and small for that reason, and the instrumented test
 * `ClutterCounterInstrumentedTest` runs it on a device, where the library is there. The JVM gate
 * skips this file by name and prints that it did, so the line is accounted for rather than hidden.
 */
internal interface Model {
    fun run(input: ByteBuffer, output: Array<Array<FloatArray>>)
    fun close()
}

internal class ModelRunner(private val context: Context) : Model {

    private val interpreter: Interpreter by lazy {
        val fd = context.assets.openFd(ClutterCounter.MODEL_ASSET)
        FileInputStream(fd.fileDescriptor).channel.use { ch ->
            val mapped = ch.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            Interpreter(mapped, Interpreter.Options().apply { numThreads = 4 })
        }
    }

    override fun run(input: ByteBuffer, output: Array<Array<FloatArray>>) {
        interpreter.run(input, output)
    }

    override fun close() {
        interpreter.close()
    }
}
