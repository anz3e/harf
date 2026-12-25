package org.futo.inputmethod.latin

import android.Manifest
import android.content.Context
import org.futo.inputmethod.latin.SuggestedWords.SuggestedWordInfo
import org.futo.inputmethod.latin.permissions.PermissionsUtil
import org.futo.inputmethod.latin.settings.Settings
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.HARF_CONTACT_NAMES
import org.futo.inputmethod.latin.utils.AutoCorrectionUtils
import org.futo.inputmethod.latin.utils.ContactRanking
import org.futo.inputmethod.latin.utils.SuggestionResults

/** Contact names in suggestions: when the contacts may be read at all, and how names rank. */
object ContactNames {
    @JvmStatic
    fun isEnabled(): Boolean = DataStoreHelper.getSetting(HARF_CONTACT_NAMES)

    /** The one gate for everything that reads contacts: switched on and permitted. */
    @JvmStatic
    fun isAllowed(context: Context): Boolean = isEnabled()
        && PermissionsUtil.checkAllPermissionsGranted(context, Manifest.permission.READ_CONTACTS)

    /** Names are never offered in password fields. */
    @JvmStatic
    fun isUsableInCurrentField(): Boolean = isEnabled()
        && Settings.getInstance().current?.mInputAttributes?.mIsPasswordField == false

    @JvmStatic
    fun isName(info: SuggestedWordInfo): Boolean =
        info.mSourceDict?.mDictType == Dictionary.TYPE_CONTACTS

    /**
     * Moves the names [typed] is the start of ahead of ordinary words in [results], see
     * [ContactRanking]. Such a name is only ever offered, never put in place of what was typed.
     */
    @JvmStatic
    fun promote(
        results: SuggestionResults,
        typed: String,
        isCorrectionEnabled: Boolean,
        autoCorrectionThreshold: Float,
    ) {
        val names = results.filter { isName(it) && ContactRanking.isCompletion(typed, it.mWord) }
        if (names.isEmpty()) return

        val top = results.firstOrNull {
            !isName(it) && !it.isKindOf(SuggestedWordInfo.KIND_EMOJI_SUGGESTION)
        }
        val scores = ContactRanking.scores(
            typed,
            names.map { it.mScore },
            top?.mWord,
            top?.mScore ?: 0,
            top != null && isCorrectionEnabled && AutoCorrectionUtils.suggestionExceedsThreshold(
                top, typed, autoCorrectionThreshold
            )
        )
        // All out before any goes back in, since the set orders by score.
        names.forEach { results.remove(it) }
        names.forEachIndexed { i, name ->
            results.add(
                SuggestedWordInfo(
                    name.mWord,
                    name.mPrevWordsContext,
                    scores[i],
                    name.mKindAndFlags and
                        SuggestedWordInfo.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION.inv(),
                    name.mSourceDict,
                    name.mIndexOfTouchPointOfSecondWord,
                    name.mAutoCommitFirstWordConfidence
                )
            )
        }
    }
}
