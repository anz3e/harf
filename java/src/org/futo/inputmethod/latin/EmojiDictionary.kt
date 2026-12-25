package org.futo.inputmethod.latin

import org.futo.inputmethod.latin.common.ComposedData
import org.futo.inputmethod.latin.settings.SettingsValuesForSuggestion
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.SHOW_EMOJI_SUGGESTIONS
import org.futo.inputmethod.latin.utils.EmojiWords
import java.util.ArrayList
import java.util.Locale

class EmojiDictionary(locale: Locale) : Dictionary(TYPE_EMOJI, locale) {
    override fun getNextValidCodePoints(composedData: ComposedData?): ArrayList<Int?>? {
        return arrayListOf()
    }

    fun lookupEmoji(
        typedWord: String,
        ngramContext: NgramContext?,
        isBatchMode: Boolean?
    ): ArrayList<SuggestedWords.SuggestedWordInfo?>? {
        if(DataStoreHelper.getSetting(SHOW_EMOJI_SUGGESTIONS) == false) return arrayListOf()

        var word = typedWord
        if(word.isEmpty() && (ngramContext?.prevWordCount ?: 0) > 0 && isBatchMode == false) {
            word = ngramContext?.getNthPrevWord(1)?.toString() ?: ""
        }
        if(word.isEmpty()) return arrayListOf()

        return ArrayList(EmojiSuggester.suggest(mLocale, word).mapIndexed { i, emoji ->
            // Scores only keep them in order, above the suppression threshold.
            SuggestedWords.SuggestedWordInfo(
                emoji,
                "",
                Suggest.SUPPRESS_SUGGEST_THRESHOLD + EmojiWords.MAX - i,
                SuggestedWords.SuggestedWordInfo.KIND_EMOJI_SUGGESTION,
                null,
                SuggestedWords.SuggestedWordInfo.NOT_AN_INDEX,
                SuggestedWords.SuggestedWordInfo.NOT_A_CONFIDENCE
            )
        })
    }

    override fun getSuggestions(
        composedData: ComposedData?,
        ngramContext: NgramContext?,
        proximityInfoHandle: Long,
        settingsValuesForSuggestion: SettingsValuesForSuggestion?,
        sessionId: Int,
        weightForLocale: Float,
        inOutWeightOfLangModelVsSpatialModel: FloatArray?
    ): ArrayList<SuggestedWords.SuggestedWordInfo?>? =
        lookupEmoji(
            composedData?.mTypedWord ?: "",
            ngramContext,
            composedData?.mIsBatchMode
        )

    override fun isInDictionary(word: String?): Boolean {
        return false
    }
}