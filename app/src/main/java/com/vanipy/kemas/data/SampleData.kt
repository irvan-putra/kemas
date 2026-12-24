package com.vanipy.kemas.data

import android.content.Context
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * Seeds a clearly-labeled SAMPLE check using a generic, illustrative sink image
 * bundled with the app. The sample is an open check awaiting your own AFTER photo
 * - no fabricated result - and is distinguishable from real captured sessions by
 * its name.
 */
object SampleData {
    private const val SAMPLE_AREA_NAME = "Kitchen sink (sample)"
    private const val SAMPLE_ASSET = "sample-sink-before.jpg"
    private const val SAMPLE_PHOTO = "sample-sink-before.jpg"

    /**
     * The two streams the copy runs between, replaceable so a copy that fails and a close that
     * throws can both be asked for in a test. Production keeps the real calls.
     */
    internal var openSample: (Context) -> InputStream = { it.assets.open(SAMPLE_ASSET) }

    internal var openDest: (File) -> OutputStream = { it.outputStream() }

    fun seed(context: Context, store: Store, photosDir: File) {
        // The sample goes in once. An area of your own, or a sample you have already deleted,
        // both mean there is nothing to seed.
        if (store.areas().isNotEmpty() || store.seeded()) return
        val dest = File(photosDir, SAMPLE_PHOTO)
        if (!dest.exists()) {
            // `use` rather than a hand-written finally: the close-on-exception path it compiles is
            // covered now that both streams come through a seam a test can fail
            // (SampleDataTest.aCopyThatFailsStillClosesBothStreams).
            openSample(context).use { input ->
                openDest(dest).use { output ->
                    input.copyTo(output)
                }
            }
        }
        val area = store.addArea(SAMPLE_AREA_NAME)
        store.createSession(area.id, dest.absolutePath, sample = true)
        store.markSeeded()
    }
}
