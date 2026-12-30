package org.futo.inputmethod.latin.tinyasr

import android.util.Log
import androidx.annotation.Keep

/** JNI to libharf_tinyasr, see native/tinyasr_jni. Only [TinyAsrEngine]'s thread calls these. */
@Keep
object TinyAsrNative {
    val supported: Boolean by lazy {
        try {
            System.loadLibrary("harf_tinyasr")
            true
        } catch (e: UnsatisfiedLinkError) {
            Log.w("HarfTinyAsr", "Live voice typing is not in this build", e)
            false
        }
    }

    external fun load(asrPath: String, vadPath: String): Long
    external fun free(models: Long)
    external fun sessionNew(models: Long, language: String): Long
    external fun push(session: Long, samples: FloatArray): ByteArray?
    external fun finish(session: Long): ByteArray?
    external fun sessionFree(session: Long)
}
