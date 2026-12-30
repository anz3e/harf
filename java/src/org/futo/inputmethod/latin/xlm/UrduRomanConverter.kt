package org.futo.inputmethod.latin.xlm

import android.content.Context
import android.util.Log
import androidx.lifecycle.LifecycleCoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.utils.UrduRomanText
import org.futo.inputmethod.latin.utils.UrduTransliteration
import java.util.Locale

/**
 * Turns voice input's Urdu-script text into Roman Urdu with the Urdu transformer model's converter,
 * when the model chosen for Urdu has it. Otherwise, and for anything the model gets wrong-looking,
 * it falls back to the word table in [UrduTransliteration].
 *
 * The model is loaded on first use and closed after a minute without dictation, so it only takes
 * memory while voice input is being used.
 */
object UrduRomanConverter {
    const val FEATURE = "opt_ur_to_latn_convert_v1"
    private const val TAG = "UrduRomanConverter"
    private const val IDLE_CLOSE_MS = 60_000L

    private val mutex = Mutex()
    private var model: LanguageModel? = null
    private var modelPath: String? = null
    private var unsupportedPath: String? = null
    private var idleClose: Job? = null

    /**
     * Converts [text]; never throws, and always returns something usable. Text that grows while
     * it is being dictated passes the same [cache] each time, so only new pieces reach the model.
     */
    suspend fun toRoman(
        context: Context,
        scope: LifecycleCoroutineScope,
        text: String,
        cache: MutableMap<String, String>? = null
    ): String {
        val lm = try {
            mutex.withLock { modelFor(context, scope) }
        } catch (e: Exception) {
            Log.w(TAG, "Converter model unavailable, using the word table", e)
            null
        }
        if (lm == null) return UrduTransliteration.toRoman(text)

        val result = UrduRomanText.convert(text) { chunk ->
            cache?.get(chunk)?.let { return@convert it }
            try {
                lm.convertUrduToRoman(chunk)?.also { cache?.put(chunk, it) }
            } catch (e: Exception) {
                Log.w(TAG, "Conversion failed for a chunk", e)
                null
            }
        }

        mutex.withLock {
            idleClose?.cancel()
            idleClose = scope.launch {
                delay(IDLE_CLOSE_MS)
                mutex.withLock { closeLocked() }
            }
        }
        return result
    }

    private suspend fun modelFor(context: Context, scope: LifecycleCoroutineScope): LanguageModel? {
        val loader = ModelPaths.getModelOptions(context)["ur"]
        if (loader == null) {
            closeLocked()
            return null
        }
        val path = loader.path.absolutePath
        if (path == unsupportedPath) return null
        if (model != null && modelPath == path) return model

        closeLocked()
        val details = withContext(LanguageModelScope) { loader.loadDetails() }
        if (details == null || !details.features.contains(FEATURE)) {
            unsupportedPath = path
            return null
        }
        model = LanguageModel(context.applicationContext, scope, loader, Locale("ur"))
        modelPath = path
        return model
    }

    private suspend fun closeLocked() {
        model?.closeInternalLocked()
        model = null
        modelPath = null
    }
}
