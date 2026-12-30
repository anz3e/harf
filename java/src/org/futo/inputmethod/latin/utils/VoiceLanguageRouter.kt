package org.futo.inputmethod.latin.utils

import kotlin.math.ln

/**
 * Decides whether a dictated recording goes to the English or the Urdu voice model, from what a
 * small language detector heard in it.
 *
 * Kept free of Android so it can be unit tested.
 */
object VoiceLanguageRouter {
    const val ENGLISH = "en"
    const val URDU = "ur"

    /**
     * Spoken Urdu and Hindi are nearly the same, and the detector often says Hindi for Urdu, so
     * Hindi counts as Urdu.
     */
    private const val HINDI = "hi"

    /*
     * The detector alone is wrong about a third of the time on two seconds of Urdu, mostly calling
     * it English. The built-in English model's confidence, an average log probability, is a second
     * clue: about -0.5 on English and -1.3 on Urdu. The two are added up, and English needs a total
     * above MIN_ENGLISH_SCORE. Both numbers were chosen on public recordings with the exact files
     * the app has, so measure again before changing either model.
     */
    private const val CONFIDENCE_WEIGHT = 5f
    private const val MIN_ENGLISH_SCORE = -2.5f

    /** Keeps the log odds finite. */
    private const val TINY = 1e-6f

    /** Whether to route at all, given the languages of the active keyboard. */
    fun appliesTo(languages: Collection<String>): Boolean =
        ENGLISH in languages && URDU in languages && HINDI !in languages

    /** The languages to ask the detector about. */
    fun candidates(languages: Collection<String>): List<String> =
        (listOf(ENGLISH, URDU, HINDI) + languages).distinct()

    /**
     * [URDU] when it can't be English, [ENGLISH] when it might be and [isReallyEnglish] should
     * decide, or null when it sounds more like another of the user's languages or the detector heard
     * nothing it knows.
     */
    fun choose(probabilities: Map<String, Float>): String? {
        val english = probabilities[ENGLISH] ?: 0f
        val urdu = (probabilities[URDU] ?: 0f) + (probabilities[HINDI] ?: 0f)
        val other = probabilities.filterKeys { it != ENGLISH && it != URDU && it != HINDI }
            .values.maxOrNull() ?: 0f
        val both = english + urdu

        return when {
            both.isNaN() || both <= 0f || other > both -> null
            // Not even a perfectly confident English model would make up for this.
            englishEvidence(probabilities) <= MIN_ENGLISH_SCORE -> URDU
            else -> ENGLISH
        }
    }

    /** [confidence] is how sure the built-in English model was of what it wrote down. */
    fun isReallyEnglish(probabilities: Map<String, Float>, confidence: Float): Boolean =
        englishEvidence(probabilities) + CONFIDENCE_WEIGHT * confidence > MIN_ENGLISH_SCORE

    /** Log odds of English against Urdu, going by the detector. */
    private fun englishEvidence(probabilities: Map<String, Float>): Float {
        val english = probabilities[ENGLISH] ?: 0f
        val urdu = (probabilities[URDU] ?: 0f) + (probabilities[HINDI] ?: 0f)
        val share = english / (english + urdu)
        return ln((share + TINY) / (1f - share + TINY))
    }

    /**
     * The language whose locale decides how [detected] speech is written: Urdu speech goes by the
     * user's Urdu keyboard even when English is the first language of the layout.
     */
    fun indexOfScriptLocale(languages: List<String>, detected: String?): Int =
        languages.indexOf(detected).takeIf { detected != null && it >= 0 } ?: 0

    /** Languages that share the Urdu script and must never be turned into Roman Urdu. */
    private val otherArabicScript = setOf("ar", "fa", "ps", "sd", "ug", "ckb", "ks", "pa")

    /**
     * Whether voice writes Roman Urdu. An Urdu keyboard decides by itself: Latin letters on the
     * Latin one, Urdu script on the other. [romanElsewhere], the voice setting, only speaks for
     * keyboards of other languages.
     */
    fun writesRomanUrdu(
        language: String,
        script: String,
        romanElsewhere: Boolean,
        hasUrduLetters: Boolean,
    ): Boolean = when {
        language == "ur" -> script == "Latn"
        else -> romanElsewhere && language !in otherArabicScript && hasUrduLetters
    }
}
