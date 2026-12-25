package org.futo.voiceinput.shared.ggml

import androidx.annotation.Keep
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.withContext
import java.nio.Buffer

@OptIn(DelicateCoroutinesApi::class)
val inferenceContext = newSingleThreadContext("whisper-ggml-inference")

enum class DecodingMode(val value: Int) {
    Greedy(0),
    BeamSearch5(5)
}

class BailLanguageException(val language: String): Exception()
class InferenceCancelledException : Exception()
class InvalidModelException : Exception("The Whisper model could not be loaded from the given buffer")

@Keep
class WhisperGGML(
    modelBuffer: Buffer
) {
    private var handle: Long = 0L
    init {
        handle = openFromBufferNative(modelBuffer)

        if(handle == 0L) {
            throw InvalidModelException()
        }
    }

    private var partialResultCallback: (String) -> Unit = { }

    @Keep
    private fun invokePartialResult(text: String) {
        partialResultCallback(text.trim())
    }

    // empty languages = autodetect any language
    // 1 language = will force that language
    // 2 or more languages = autodetect between those languages
    @Throws(BailLanguageException::class, InferenceCancelledException::class)
    suspend fun infer(
        samples: FloatArray,
        prompt: String,
        languages: Array<String>,
        bailLanguages: Array<String>,
        decodingMode: DecodingMode,
        suppressNonSpeechTokens: Boolean,
        partialResultCallback: (String) -> Unit
    ): String = withContext(inferenceContext) {
        if(handle == 0L) {
            throw IllegalStateException("WhisperGGML has already been closed, cannot infer")
        }
        this@WhisperGGML.partialResultCallback = partialResultCallback

        val result = inferNative(handle, samples, prompt, languages, bailLanguages, decodingMode.value, suppressNonSpeechTokens).trim()

        if(result.contains("<>CANCELLED<>")) {
            if(result.contains("flag")) {
                throw InferenceCancelledException()
            } else if(result.contains("lang=")) {
                val language = result.split("lang=")[1]
                throw BailLanguageException(language)
            } else {
                throw IllegalStateException("Cancelled for unknown reason")
            }

        } else {
            return@withContext result
        }
    }

    /**
     * How likely [samples] are to be each of [languages], out of every language the model knows, so
     * the numbers needn't add up to 1. Only makes sense on a multilingual model. Null when the model
     * could not tell, for example because the recording is too short.
     */
    @Throws(InferenceCancelledException::class)
    suspend fun detectLanguages(
        samples: FloatArray,
        languages: Array<String>
    ): Map<String, Float>? = withContext(inferenceContext) {
        if(handle == 0L) {
            throw IllegalStateException("WhisperGGML has already been closed, cannot infer")
        }

        val probabilities = detectLanguagesNative(handle, samples, languages)
        when {
            // Cancelled
            probabilities == null -> throw InferenceCancelledException()
            probabilities.size != languages.size -> null
            else -> languages.indices.associate { languages[it] to probabilities[it] }
        }
    }

    /**
     * How sure the model was of the last [infer] result, as the average log probability of its
     * tokens: near 0 is sure, and a model listening to a language it doesn't know is well below -1.
     */
    suspend fun lastConfidence(): Float = withContext(inferenceContext) {
        if(handle == 0L) {
            throw IllegalStateException("WhisperGGML has already been closed")
        }
        getConfidenceNative(handle)
    }

    fun cancel() {
        if(handle == 0L) return
        cancelNative(handle)
    }

    suspend fun close() = withContext(inferenceContext) {
        if(handle != 0L) {
            closeNative(handle)
        }
        handle = 0L
    }

    private external fun openNative(path: String): Long
    private external fun openFromBufferNative(buffer: Buffer): Long
    private external fun inferNative(handle: Long, samples: FloatArray, prompt: String, languages: Array<String>, bailLanguages: Array<String>, decodingMode: Int, suppressNonSpeechTokens: Boolean): String
    private external fun detectLanguagesNative(handle: Long, samples: FloatArray, languages: Array<String>): FloatArray?
    private external fun getConfidenceNative(handle: Long): Float
    private external fun cancelNative(handle: Long)
    private external fun closeNative(handle: Long)
}