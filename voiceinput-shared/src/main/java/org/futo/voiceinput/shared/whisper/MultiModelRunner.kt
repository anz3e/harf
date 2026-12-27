package org.futo.voiceinput.shared.whisper

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import org.futo.voiceinput.shared.ggml.BailLanguageException
import org.futo.voiceinput.shared.ggml.DecodingMode
import org.futo.voiceinput.shared.ggml.InferenceCancelledException
import org.futo.voiceinput.shared.ggml.WhisperGGML
import org.futo.voiceinput.shared.types.InferenceState
import org.futo.voiceinput.shared.types.Language
import org.futo.voiceinput.shared.types.ModelInferenceCallback
import org.futo.voiceinput.shared.types.ModelLoader
import org.futo.voiceinput.shared.types.getLanguageFromWhisperString
import org.futo.voiceinput.shared.types.toWhisperString
import kotlin.math.min


private const val TAG = "MultiModelRunner"

/** Harf: punctuated Urdu with about one comma in four places, for the model to copy. */
private const val URDU_PUNCTUATION_HINT =
    "السلام علیکم، آپ کیسے ہیں؟ میں ٹھیک ہوں۔ دیکھیں، اگر آپ چاہیں، تو کل ملتے ہیں، ورنہ، پرسوں سہی۔ شکریہ۔"

data class MultiModelRunConfiguration(
    val primaryModel: ModelLoader,
    val languageSpecificModels: Map<Language, ModelLoader>,
    val languageRouting: LanguageRouting? = null
)

/**
 * Listens to the recording with a small [detector] first, then transcribes it with the model for
 * the language it was in. Whenever that can't be done, the recording goes to the primary model as
 * if there were no routing.
 */
data class LanguageRouting(
    val detector: ModelLoader,
    val models: Map<Language, ModelLoader>,

    /** Models to load while the user is still talking. The rest are loaded when needed. */
    val preload: List<ModelLoader>,

    /** Whisper codes of the languages whose probabilities [choose] wants. */
    val candidates: List<String>,

    /** The language to transcribe in, or null to leave it to the primary model. */
    val choose: (Map<String, Float>) -> Language?,

    val doubleCheck: LanguageDoubleCheck? = null
)

/**
 * A second opinion on recordings that [LanguageRouting.choose] put down as [language]. The detector
 * is easily wrong about a few words, but a [model] that knows only [language] is unsure of itself
 * when it has to write down another one.
 */
data class LanguageDoubleCheck(
    val language: Language,

    /** A small, fast model for [language]. */
    val model: ModelLoader,

    /** Given the detector's probabilities and the model's confidence, is it really [language]? */
    val accept: (Map<String, Float>, Float) -> Boolean,

    /** The language it is when not accepted. */
    val otherwise: Language
)

data class DecodingConfiguration(
    val glossary: List<String>,
    val languages: Set<Language>,
    val suppressSymbols: Boolean
)

class MultiModelRunner(
    private val modelManager: ModelManager
) {
    @Volatile
    private var routingFailed = false

    suspend fun preload(runConfiguration: MultiModelRunConfiguration) = coroutineScope {
        runConfiguration.languageRouting?.let { routing ->
            try {
                (listOf(routing.detector) + routing.preload).forEach {
                    yield()
                    modelManager.obtainModel(it)
                }
                return@coroutineScope
            } catch(e: Exception) {
                if(e is CancellationException) throw e
                Log.w(TAG, "Not switching languages, a model did not load", e)
                routingFailed = true
            }
        }

        val jobs = mutableListOf<Job>()

        jobs.add(launch(Dispatchers.Default) {
            modelManager.obtainModel(runConfiguration.primaryModel)
        })

        if (runConfiguration.languageSpecificModels.count() < 2) {
            runConfiguration.languageSpecificModels.forEach {
                jobs.add(launch(Dispatchers.Default) {
                    modelManager.obtainModel(it.value)
                })
            }
        }

        jobs.forEach { it.join() }
    }

    /** Where a recording goes. [result] is set if finding out already transcribed it. */
    private class Route(val language: Language, val model: WhisperGGML, val result: String?)

    /** The language and model to use for [samples], or null for the primary model. */
    @Throws(InferenceCancelledException::class)
    private suspend fun route(
        samples: FloatArray,
        routing: LanguageRouting,
        infer: suspend (WhisperGGML, FloatArray, Language) -> String
    ): Route? {
        if(routingFailed) return null

        return try {
            val probabilities = modelManager.obtainModel(routing.detector)
                .detectLanguages(samples, routing.candidates.toTypedArray()) ?: return null
            var language = routing.choose(probabilities) ?: return null
            var result: String? = null

            val check = routing.doubleCheck?.takeIf { it.language == language }
            if(check != null) {
                val checkModel = modelManager.obtainModel(check.model)
                val isFinalModel = check.model == routing.models[language]
                val text = infer(
                    checkModel,
                    // The start is enough when another model will transcribe it anyway
                    if(isFinalModel) samples else samples.copyOf(min(samples.size, 16000 * 30)),
                    language
                )
                if(check.accept(probabilities, checkModel.lastConfidence())) {
                    if(isFinalModel) result = text
                } else {
                    language = check.otherwise
                }
            }

            val model = routing.models[language] ?: return null
            Route(language, modelManager.obtainModel(model), result)
        } catch(e: Exception) {
            if(e is CancellationException || e is InferenceCancelledException) throw e
            Log.w(TAG, "Could not switch languages", e)
            null
        }
    }

    @Throws(InferenceCancelledException::class)
    suspend fun run(
        samples: FloatArray,
        runConfiguration: MultiModelRunConfiguration,
        decodingConfiguration: DecodingConfiguration,
        callback: ModelInferenceCallback
    ): String = coroutineScope {
        callback.updateStatus(InferenceState.LoadingModel)

        val allowedLanguages = decodingConfiguration.languages.map { it.toWhisperString() }.toTypedArray()
        val bailLanguages = runConfiguration.languageSpecificModels.filter { it.value != runConfiguration.primaryModel }.keys.map { it.toWhisperString() }.toTypedArray()

        val glossary = if(decodingConfiguration.glossary.isNotEmpty()) {
            "(Glossary: " + decodingConfiguration.glossary.joinToString(separator = ", ") + ")"
        } else {
            ""
        }

        // Harf: the model writes Urdu with few marks unless it is first shown some. This goes
        // last, because a long glossary is cut from its start.
        fun promptFor(language: Language?): String =
            if(language == Language.Urdu) {
                listOf(glossary, URDU_PUNCTUATION_HINT).filter { it.isNotEmpty() }.joinToString(" ")
            } else {
                glossary
            }

        suspend fun inferAs(
            model: WhisperGGML,
            samples: FloatArray,
            language: Language,
            onPartialResult: (String) -> Unit
        ): String = model.infer(
            samples = samples,
            prompt = promptFor(language),
            languages = arrayOf(language.toWhisperString()),
            bailLanguages = arrayOf(),
            decodingMode = DecodingMode.BeamSearch5,
            suppressNonSpeechTokens = decodingConfiguration.suppressSymbols,
            partialResultCallback = onPartialResult
        )

        val routed = runConfiguration.languageRouting?.let {
            callback.updateStatus(InferenceState.DecodingLanguage)
            // Don't show words that may turn out to be in the wrong language
            route(samples, it) { model, audio, language -> inferAs(model, audio, language) { } }
        }
        if(routed != null) {
            callback.languageDetected(routed.language)
            if(routed.result != null) return@coroutineScope routed.result

            callback.updateStatus(InferenceState.Encoding)
            return@coroutineScope inferAs(routed.model, samples, routed.language) {
                callback.partialResult(it)
            }
        }

        val primaryModel = modelManager.obtainModel(runConfiguration.primaryModel)

        val result = try {
            callback.updateStatus(InferenceState.Encoding)
            primaryModel.infer(
                samples = samples,
                prompt = promptFor(decodingConfiguration.languages.singleOrNull()),
                languages = allowedLanguages,
                bailLanguages = bailLanguages,
                decodingMode = DecodingMode.BeamSearch5,
                suppressNonSpeechTokens = decodingConfiguration.suppressSymbols,
                partialResultCallback = {
                    callback.partialResult(it)
                }
            )
        } catch(e: BailLanguageException) {
            callback.updateStatus(InferenceState.SwitchingModel)
            val language = getLanguageFromWhisperString(e.language)

            val specificModelLoader = runConfiguration.languageSpecificModels[language]!!
            val specificModel = modelManager.obtainModel(specificModelLoader)

            specificModel.infer(
                samples = samples,
                prompt = promptFor(language),
                languages = arrayOf(e.language),
                bailLanguages = arrayOf(),
                decodingMode = DecodingMode.BeamSearch5,
                suppressNonSpeechTokens = decodingConfiguration.suppressSymbols,
                partialResultCallback = {
                    callback.partialResult(it)
                }
            )
        }

        return@coroutineScope result
    }

    fun cancelAll() {
        modelManager.cancelAll()
    }
}