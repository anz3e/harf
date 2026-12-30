package org.futo.inputmethod.latin.tinyasr

import android.content.Context
import android.util.Log
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.utils.TinyAsrPacks
import org.futo.inputmethod.latin.utils.TinyAsrTranscript
import org.futo.voiceinput.shared.LiveRecognizer
import org.futo.voiceinput.shared.ggml.InvalidModelException
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

private const val TAG = "HarfTinyAsr"

/**
 * Holds the loaded tinyasr model. Everything native happens on one thread, which the native side
 * keeps on the phone's fast cores. The model is freed a minute after the last dictation.
 */
object TinyAsrEngine {
    private val executor = Executors.newSingleThreadScheduledExecutor { Thread(it, "harf-tinyasr") }
    private val dispatcher = executor.asCoroutineDispatcher()

    // Only touched on the executor's thread
    private var models = 0L
    private var loaded: String? = null
    private var idleFree: ScheduledFuture<*>? = null

    private fun modelsFor(context: Context, pack: TinyAsrPacks.Pack): Long {
        idleFree?.cancel(false)
        if (models != 0L && loaded == pack.id) return models
        freeModels()
        val (model, vad) = TinyAsrStore.files(context, pack)
        val start = System.nanoTime()
        models = TinyAsrNative.load(model.path, vad.path)
        if (models == 0L) {
            // Unzipped again next time, in case the file was cut short
            model.delete()
            vad.delete()
            throw InvalidModelException()
        }
        loaded = pack.id
        Log.i(TAG, "Loaded ${pack.id} in ${(System.nanoTime() - start) / 1_000_000} ms")
        return models
    }

    private fun freeModels() {
        if (models != 0L) TinyAsrNative.free(models)
        models = 0L
        loaded = null
    }

    /** One dictation in the language of [choice]. */
    class Recognizer(context: Context, private val choice: TinyAsrPacks.Choice) : LiveRecognizer {
        private val context = context.applicationContext

        // Only touched on the executor's thread
        private var session = 0L
        private var transcript = TinyAsrTranscript()
        private var shown = ""
        private var heard = 0L
        private var spent = 0L

        override suspend fun load() = withContext(dispatcher) {
            if (!TinyAsrNative.supported) throw InvalidModelException()
            release()
            val models = try {
                modelsFor(context, choice.pack)
            } catch (e: java.io.IOException) {
                Log.w(TAG, "Could not unpack ${choice.pack.id}", e)
                throw InvalidModelException()
            }
            session = TinyAsrNative.sessionNew(models, choice.code)
            if (session == 0L) throw InvalidModelException()
            transcript = TinyAsrTranscript()
            shown = ""
            heard = 0
            spent = 0
        }

        override suspend fun push(samples: FloatArray): String? = withContext(dispatcher) {
            if (session == 0L) return@withContext null
            val start = System.nanoTime()
            val events = TinyAsrNative.push(session, samples)
            spent += System.nanoTime() - start
            heard += samples.size
            if (events != null) transcript.apply(events.toString(Charsets.UTF_8))
            val text = transcript.text()
            if (text == shown) null else text.also { shown = it }
        }

        override suspend fun finish(): String = withContext(dispatcher) {
            if (session == 0L) return@withContext ""
            val start = System.nanoTime()
            val events = TinyAsrNative.finish(session)
            val last = (System.nanoTime() - start) / 1_000_000
            if (events != null) transcript.apply(events.toString(Charsets.UTF_8))
            Log.i(TAG, "${choice.code}: ${heard / 16} ms of audio, ${spent / 1_000_000} ms " +
                    "while speaking, $last ms to finish")
            val text = transcript.text()
            release()
            text
        }

        override fun close() {
            executor.execute { release() }
        }

        private fun release() {
            if (session == 0L) return
            TinyAsrNative.sessionFree(session)
            session = 0L
            idleFree?.cancel(false)
            idleFree = executor.schedule({ freeModels() }, 60, TimeUnit.SECONDS)
        }
    }
}
