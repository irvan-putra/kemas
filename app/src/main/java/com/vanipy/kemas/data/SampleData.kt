package com.vanipy.kemas.data

import android.content.Context
import java.io.File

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

    fun seed(context: Context, store: Store, photosDir: File) {
        if (store.areas().isNotEmpty()) return
        val dest = File(photosDir, SAMPLE_PHOTO)
        if (!dest.exists()) {
            // Plain try/finally rather than `use`: `use`'s close-on-exception path is a branch no
            // test can take, and a stream closed in a finally is the same guarantee with nothing
            // unreachable in it.
            val input = context.assets.open(SAMPLE_ASSET)
            try {
                val output = dest.outputStream()
                try {
                    input.copyTo(output)
                } finally {
                    output.close()
                }
            } finally {
                input.close()
            }
        }
        val area = store.addArea(SAMPLE_AREA_NAME)
        store.createSession(area.id, dest.absolutePath, sample = true)
    }
}
