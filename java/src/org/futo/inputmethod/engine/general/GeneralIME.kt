package org.futo.inputmethod.engine.general

import org.futo.inputmethod.latin.uix.HARF_SUGGEST_TIME
import org.futo.inputmethod.latin.uix.HARF_SUGGEST_DATES
import android.os.Build
import android.os.Looper
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.futo.inputmethod.accessibility.AccessibilityUtils
import org.futo.inputmethod.annotations.UsedForTesting
import org.futo.inputmethod.engine.ExpandableSuggestionBarConfiguration
import org.futo.inputmethod.engine.GlobalIMEMessage
import org.futo.inputmethod.engine.IMEHelper
import org.futo.inputmethod.engine.IMEInterface
import org.futo.inputmethod.engine.IMEMessage
import org.futo.inputmethod.engine.NonExpandableSuggestionBar
import org.futo.inputmethod.event.Event
import org.futo.inputmethod.event.InputTransaction
import org.futo.inputmethod.keyboard.KeyboardSwitcher
import org.futo.inputmethod.latin.BuildConfig
import org.futo.inputmethod.latin.Dictionary
import org.futo.inputmethod.latin.DictionaryFacilitator
import org.futo.inputmethod.latin.DictionaryFacilitatorProvider
import org.futo.inputmethod.latin.NgramContext
import org.futo.inputmethod.latin.RichInputMethodManager
import org.futo.inputmethod.latin.Subtypes.switchToNextLanguage
import org.futo.inputmethod.latin.SuggestedWords
import org.futo.inputmethod.latin.SuggestedWords.SuggestedWordInfo
import org.futo.inputmethod.latin.SuggestionBlacklist
import org.futo.inputmethod.latin.WordComposer
import org.futo.inputmethod.latin.common.Constants
import org.futo.inputmethod.latin.common.InputPointers
import org.futo.inputmethod.latin.inputlogic.InputLogic
import org.futo.inputmethod.latin.settings.Settings
import org.futo.inputmethod.latin.suggestions.SuggestionStripViewAccessor
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.actions.throwIfDebug
import org.futo.inputmethod.latin.uix.actions.IncognitoMode
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.isDirectBootUnlocked
import org.futo.inputmethod.latin.utils.AsyncResultHolder
import org.futo.inputmethod.latin.utils.DateWords
import org.futo.inputmethod.latin.utils.Emails
import org.futo.inputmethod.latin.utils.ContactRanking
import org.futo.inputmethod.latin.utils.LastWords
import org.futo.inputmethod.latin.utils.QuickMath
import org.futo.inputmethod.latin.utils.TimeWords
import org.futo.inputmethod.latin.ContactNames
import org.futo.inputmethod.latin.EmojiSuggester
import org.futo.inputmethod.latin.uix.SHOW_EMOJI_SUGGESTIONS
import android.text.format.DateFormat
import org.futo.inputmethod.latin.xlm.LanguageModelFacilitator
import org.futo.inputmethod.v2keyboard.KeyboardLayoutSetV2
import java.util.concurrent.atomic.AtomicInteger

interface WordLearner {
    fun addToHistory(
        word: String,
        wasCapitalized: Boolean,
        ngramContext: NgramContext,
        timestamp: Long,
        blockOffensive: Boolean,
        importance: Int
    )

    fun removeFromHistory(
        word: String,
        ngramContext: NgramContext,
        timestamp: Long,
        eventType: Int
    )
}

interface OnGetSuggestedWordsCallbackWithInputStyle {
    fun onGetSuggestedWords(suggestedWords: SuggestedWords, inputStyle: Int, sequenceNumber: Int)
}

val UseExpandableSuggestionsForGeneralIME = SettingsKey(
    booleanPreferencesKey("use_expandable_suggestions_for_generalime"),
    false
)

/**
 * General IME implementation that works for Latin-based languages and some
 * more: Cyrillic, Hangul (with combiner), etc.
 *
 * Uses BinaryDictionary, etc
 */
class GeneralIME(val helper: IMEHelper) : IMEInterface, WordLearner, SuggestionStripViewAccessor, OnGetSuggestedWordsCallbackWithInputStyle {
    private val TAG = "GeneralIME"
    private val context = helper.context

    private val availabilityListener =
        object : DictionaryFacilitator.DictionaryInitializationListener {
            override fun onUpdateMainDictionaryAvailability(isMainDictionaryAvailable: Boolean) {
                helper.updateGestureAvailability(isGestureHandlingAvailable())
                updateSuggestions(SuggestedWords.INPUT_STYLE_TYPING)

                dictionaryFacilitator.updateSwipeLayoutAndDictsIfNeeded(
                    Settings.getInstance().current,
                    helper.keyboardSwitcher.keyboard
                )
            }
        }

    private val dictionaryFacilitator: DictionaryFacilitator =
        DictionaryFacilitatorProvider.getDictionaryFacilitator(
            false /* isNeededForSpellChecking */
        )

    private val inputLogic: InputLogic = InputLogic(
        helper, this, dictionaryFacilitator,
        this
    )

    private val settings = Settings.getInstance()

    private val suggestionBlacklist = SuggestionBlacklist(
        settings,
        context,
        helper.lifecycleScope
    )

    private val languageModelFacilitator = LanguageModelFacilitator(
        context = context,
        inputLogic = inputLogic,
        dictionaryFacilitator = dictionaryFacilitator,
        settings = settings,
        keyboardSwitcher = KeyboardSwitcher.getInstance(),
        lifecycleScope = helper.lifecycleScope,
        suggestionBlacklist = suggestionBlacklist,
        suggestedWordsCallback = this
    )

    override fun addToHistory(
        word: String,
        wasCapitalized: Boolean,
        ngramContext: NgramContext,
        timestamp: Long,
        blockOffensive: Boolean,
        importance: Int
    ) {
        val isWordBlacklisted = SuggestionBlacklist.getCapitalVariants(word, settings.current.mLocale).any { !suggestionBlacklist.isWordOk(it) }
        if(isWordBlacklisted) return

        dictionaryFacilitator.addToUserHistory(
            word, wasCapitalized,
            ngramContext, timestamp,
            blockOffensive
        )

        if (settings.current.mTransformerPredictionEnabled) {
            languageModelFacilitator.addToHistory(
                word, wasCapitalized,
                ngramContext, timestamp,
                blockOffensive, importance
            )
        }
    }

    override fun removeFromHistory(
        word: String,
        ngramContext: NgramContext,
        timestamp: Long,
        eventType: Int
    ) {
        dictionaryFacilitator.unlearnFromUserHistory(
            word, ngramContext, timestamp, eventType
        )

        if (settings.current.mTransformerPredictionEnabled) {
            languageModelFacilitator.unlearnFromHistory(
                word, ngramContext, timestamp, eventType
            )
        }
    }


    fun resetDictionaryFacilitator(force: Boolean = false, reloadAllDicts: Boolean = false) {
        if(!context.isDirectBootUnlocked) return

        val settings = settings.current

        val locales = settings.mInputAttributes.mLocaleOverride?.let {
            listOf(it)
        } ?: RichInputMethodManager.getInstance().currentSubtypeLocales
        if ((!force)
            && dictionaryFacilitator.isForLocales(locales)
            && dictionaryFacilitator.isForAccount(settings.mAccount)
        ) {
            return
        }

        dictionaryFacilitator.resetDictionaries(
            context,
            locales, settings.mUseContactsDict,
            settings.mUsePersonalizedDicts,
            reloadAllDicts,
            settings.mAccount, "",  /* dictNamePrefix */
            availabilityListener /* DictionaryInitializationListener */
        )

        if (settings.mAutoCorrectionEnabledPerUserSettings) {
            inputLogic.mSuggest.setAutoCorrectionThreshold(
                settings.mAutoCorrectionThreshold
            )
        }
        inputLogic.mSuggest.setPlausibilityThreshold(
            settings.mPlausibilityThreshold
        )
    }

    override fun onCreate() {
        languageModelFacilitator.launchProcessor()
        if (context.isDirectBootUnlocked) onDeviceUnlocked()

        suggestionBlacklist.init()

        helper.lifecycleScope.launch {
            GlobalIMEMessage.collect { message ->
                when(message) {
                    IMEMessage.ReloadResources -> withContext(Dispatchers.Main) {
                        resetDictionaryFacilitator(force = true, reloadAllDicts = true)
                    }
                    else -> {}
                }
            }
        }
    }

    override fun onDestroy() {
        dictionaryFacilitator.closeDictionaries()
        languageModelFacilitator.saveHistoryLog()

        runBlocking {
            languageModelFacilitator.destroyModel()
            languageModelFacilitator.close()
        }
    }

    override fun onDeviceUnlocked() {
        languageModelFacilitator.loadHistoryLog()
    }

    private val expandableExpandableCfg = ExpandableSuggestionBarConfiguration(true, false)
    private var expandableCfg: ExpandableSuggestionBarConfiguration = NonExpandableSuggestionBar
    override fun onStartInput() {
        expandableCfg = if(helper.context.getSetting(UseExpandableSuggestionsForGeneralIME)) {
            expandableExpandableCfg
        } else {
            NonExpandableSuggestionBar
        }

        resetDictionaryFacilitator()
        setNeutralSuggestionStrip()
        dictionaryFacilitator.onStartInput()
        languageModelFacilitator.onStartInput()
        inputLogic.startInput(
            RichInputMethodManager.getInstance().combiningRulesExtraValueOfCurrentSubtype,
            settings.current
        )

        cancelSync()
    }

    var dictSyncJob: Job? = null
    private fun delayedSync() {
        if (!context.isDirectBootUnlocked) return

        dictSyncJob?.cancel()
        dictSyncJob = helper.lifecycleScope.launch {
            withContext(Dispatchers.Default) {
                delay(5000L)
                withContext(Dispatchers.Main) {
                    dictionaryFacilitator.flushUserHistoryDictionaries()
                    languageModelFacilitator.saveHistoryLog()
                }
            }
        }
    }

    private fun cancelSync() {
        dictSyncJob?.cancel()
    }

    override fun onOrientationChanged() {
        inputLogic.onOrientationChange(settings.current)
    }

    override fun onFinishInput() {
        inputLogic.finishInput()
        dictionaryFacilitator.onFinishInput(context)
        updateSuggestionJob?.cancel()
        delayedSync()
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        composingSpanStart: Int,
        composingSpanEnd: Int
    ) {
        inputLogic.onUpdateSelection(
            oldSelStart, oldSelEnd,
            newSelStart, newSelEnd,
            composingSpanStart, composingSpanEnd,
            Settings.getInstance().current
        )
    }

    override fun isGestureHandlingAvailable(): Boolean =
        dictionaryFacilitator.hasAtLeastOneInitializedMainDictionary()

    private fun onEventInternal(event: Event, ignoreSuggestionUpdate: Boolean = false) {
        helper.requestCursorUpdate()

        val cursorBefore = inputLogic.mConnection.mExpectedSelStart

        val inputTransaction = when (event.eventType) {
            Event.EVENT_TYPE_INPUT_KEYPRESS,
            Event.EVENT_TYPE_INPUT_KEYPRESS_RESUMED -> {
                inputLogic.onCodeInput(
                    settings.current,
                    event,
                    helper.keyboardShiftMode,
                    helper.currentKeyboardScriptId
                )
            }

            Event.EVENT_TYPE_SOFTWARE_GENERATED_STRING -> {
                inputLogic.onTextInput(
                    settings.current,
                    event,
                    helper.keyboardShiftMode
                )
            }

            Event.EVENT_TYPE_SUGGESTION_PICKED -> {
                inputLogic.onPickSuggestionManually(
                    settings.current,
                    event.mSuggestedWordInfo!!,
                    helper.keyboardShiftMode,
                    helper.currentKeyboardScriptId
                )
            }

            Event.EVENT_TYPE_DOWN_UP_KEYEVENT -> {
                inputLogic.sendDownUpKeyEvent(
                    event.mKeyCode,
                    event.mX
                )
                InputTransaction(
                    settings.current,
                    event,
                    System.currentTimeMillis(),
                    0,
                    0
                ).apply { setRequiresUpdateSuggestions() }
            }

            Event.EVENT_TYPE_NOT_HANDLED -> { null }

            Event.EVENT_TYPE_TOGGLE -> { null }

            Event.EVENT_TYPE_MODE_KEY -> { null }

            Event.EVENT_TYPE_GESTURE -> { null }

            Event.EVENT_TYPE_CURSOR_MOVE -> { null }
            else -> { null }
        }

        inputLogic.mConnection.send()
        val isEnter = event.mCodePoint == Constants.CODE_ENTER || event.mKeyCode == KeyEvent.KEYCODE_ENTER
        val mayHaveClearedText = event.mKeyCode == Constants.CODE_DELETE
            || event.eventType == Event.EVENT_TYPE_DOWN_UP_KEYEVENT
            || isEnter
        if (mayHaveClearedText) {
            helper.updateEditorHasText(
                inputLogic.mConnection.hasText(),
                inputLogic.mConnection.hasSelection()
            )
        } else if (inputTransaction?.didAffectContents() == true) {
            helper.updateEditorHasText(hasText = true, hasSelection = false)
        }
        if (isEnter) {
            helper.onEnterPressed()
        }

        val cursorAfter = inputLogic.mConnection.mExpectedSelStart

        inputLogic.afterEventCursorDelta(cursorBefore, cursorAfter - cursorBefore)

        when(inputTransaction?.requiredShiftUpdate) {
            InputTransaction.SHIFT_UPDATE_LATER,
            InputTransaction.SHIFT_UPDATE_NOW ->
                helper.keyboardSwitcher.requestUpdatingShiftState(getCurrentAutoCapsState())
        }

        if(inputTransaction?.requiresUpdateSuggestions() == true && !ignoreSuggestionUpdate) {
            val inputStyle = if(inputTransaction.mEvent.isSuggestionStripPress) {
                SuggestedWords.INPUT_STYLE_NONE
            } else if(inputTransaction.mEvent.isGesture) {
                SuggestedWords.INPUT_STYLE_TAIL_BATCH
            } else {
                SuggestedWords.INPUT_STYLE_TYPING
            }

            updateSuggestions(inputStyle)
        }
    }

    override fun onEvent(event: Event) = onEventInternal(event)

    override fun onGetSuggestedWords(
        suggestedWords: SuggestedWords,
        inputStyle: Int,
        sequenceNumber: Int
    ) = onGetSuggestedWordsInternal(suggestedWords, inputStyle, sequenceNumber, true)

    private fun onGetSuggestedWordsInternal(
        suggestedWords: SuggestedWords,
        inputStyle: Int,
        sequenceNumber: Int,
        swipeDistinct: Boolean = true
    ) {
        if(sequenceNumber < sequenceId.get() && inputStyle != SuggestedWords.INPUT_STYLE_TAIL_BATCH) {
            return
        }
        val unfilteredWords = when {
            suggestedWords.isEmpty && (inputStyle == SuggestedWords.INPUT_STYLE_TAIL_BATCH ||
                    inputStyle == SuggestedWords.INPUT_STYLE_UPDATE_BATCH
                    ) -> inputLogic.mSuggestedWords

            else -> suggestedWords
        }

        val words = unfilteredWords?.let { suggestionBlacklist.filterBlacklistedSuggestions(it) }
            ?.let { addExtras(it) }
            ?: SuggestedWords.getEmptyInstance()


        // If any blacklisted learned words are here, we must unlearn them
        val wordsToUnlearn = unfilteredWords.mSuggestedWordInfoList
            .filter { it.mSourceDict?.mDictType == Dictionary.TYPE_USER_HISTORY }
            .filterNot { suggestionBlacklist.isSuggestedWordOk(it) }
        wordsToUnlearn.forEach {
            removeFromHistory(
                it.mWord,
                NgramContext.EMPTY_PREV_WORDS_INFO,
                -1,
                Constants.NOT_A_CODE
            )
        }

        synchronized(stripLock) {
            // The word may have been committed, or the strip pinned, while this was computed.
            if(sequenceNumber < sequenceId.get() && inputStyle != SuggestedWords.INPUT_STYLE_TAIL_BATCH) {
                return
            }
            showSuggestionStrip(words)
        }
        when(inputStyle) {
            SuggestedWords.INPUT_STYLE_TAIL_BATCH -> {
                val updateBatch = {
                    inputLogic.onUpdateTailBatchInputCompleted(
                        settings.current,
                        words,
                        helper.keyboardSwitcher,
                        swipeDistinct
                    )
                    helper.updateEditorHasText(
                        inputLogic.mConnection.hasText(),
                        inputLogic.mConnection.hasSelection()
                    )

                    if(settings.current.mVibrateOn) {
                        helper.keyboardSwitcher.mainKeyboardView?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY_RELEASE)
                    }
                }
                if(Looper.myLooper() != Looper.getMainLooper()) {
                    helper.lifecycleScope.launch(Dispatchers.Main) { updateBatch() }
                } else {
                    updateBatch()
                }
            }
        }
    }

    /** Guards what the strip shows, as results come from another thread. */
    private val stripLock = Any()

    /** Makes sure that no suggestions requested before now show up anymore. */
    private fun discardPendingSuggestions() {
        updateSuggestionJob?.cancel()
        markSequenceCompleted(sequenceId.incrementAndGet())
    }

    /** Never goes back, so an older computation ending late can't undo a newer one. */
    private fun markSequenceCompleted(seqId: Int) {
        while(true) {
            val current = sequenceIdCompleted.get()
            if(current >= seqId || sequenceIdCompleted.compareAndSet(current, seqId)) return
        }
    }

    /** Leaves the strip as it is until the next edit, e.g. to tap one more emoji. */
    fun keepSuggestionStrip() {
        synchronized(stripLock) { discardPendingSuggestions() }
        // Space no longer autocorrects anything, so TalkBack shouldn't announce it.
        AccessibilityUtils.getInstance().setAutoCorrection(SuggestedWords.getEmptyInstance())
    }

    private fun appendedSuggestion(
        text: String, kind: Int, index: Int = 0, context: String = ""
    ) = SuggestedWordInfo(
        text, context, 0, kind, null,
        SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
        index, null
    )

    /** Shows the answer to a sum that ends in "=" before the cursor. False if there is none. */
    private fun showQuickMathResult(): Boolean {
        val result = inputLogic.getQuickMathResult(settings.current) ?: return false
        synchronized(stripLock) {
            discardPendingSuggestions()
            showSuggestionStrip(SuggestedWords(
                arrayListOf(appendedSuggestion(result, SuggestedWordInfo.KIND_MATH_RESULT)),
                null, null, false, false, false,
                SuggestedWords.INPUT_STYLE_NONE, SuggestedWords.NOT_A_SEQUENCE_NUMBER
            ))
        }
        return true
    }

    /** What was before the cursor when suggestions were asked for. */
    private class StripContext(val composing: Boolean, val before: String)

    @Volatile
    private var stripContext: StripContext? = null

    private fun readStripContext() {
        stripContext = if(settings.current.mInputAttributes.mIsPasswordField
            || inputLogic.mConnection.hasSelection()
        ) null else StripContext(
            inputLogic.mWordComposer.isComposingWord,
            inputLogic.mConnection.getTextBeforeCursor(QuickMath.LOOKBACK, 0)?.toString() ?: ""
        )
    }

    /** The names last offered for a word, so that they are still there after the space. */
    @Volatile
    private var offeredNames: Pair<String, List<String>>? = null

    /** Addresses typed before that start with what is being typed. */
    private fun emailsFor(at: StripContext): List<SuggestedWordInfo> {
        // Email boxes have their own suggestions for these.
        if(settings.current.mInputAttributes.mIsEmailField || IncognitoMode.isEnabled()) return emptyList()
        val token = Emails.tokenAtEnd(at.before)
        if(token.length < Emails.MIN_START) return emptyList()
        return Emails.startingWith(dictionaryFacilitator.learnedEmails, token).map {
            appendedSuggestion(it, SuggestedWordInfo.KIND_EMAIL, 0, token)
        }
    }

    /**
     * Adds dates and times after the suggestions for words such as "aaj" or "in 3 hours". Once
     * space is pressed, those stay, with the emojis, the names and the answer of the word just
     * typed, next to the guesses for the next word.
     */
    private fun addExtras(words: SuggestedWords): SuggestedWords {
        if(words.mInputStyle == SuggestedWords.INPUT_STYLE_UPDATE_BATCH
            || words.mInputStyle == SuggestedWords.INPUT_STYLE_TAIL_BATCH) return words
        val at = stripContext ?: return words
        val list = words.mSuggestedWordInfoList
        if(list.any { it.isKindOf(SuggestedWordInfo.KIND_DATE)
                    || it.isKindOf(SuggestedWordInfo.KIND_TIME)
                    || it.isKindOf(SuggestedWordInfo.KIND_MATH_RESULT) }) return words

        val locale = settings.current.mLocale
        val typed = if(at.composing) words.mTypedWordInfo?.mWord ?: return words else null
        val last = LastWords.of(at.before)
        val word = typed ?: last?.last
        val extras = mutableListOf<SuggestedWordInfo>()
        val suggestsDates = context.getSetting(HARF_SUGGEST_DATES)
        if(word != null && suggestsDates) {
            val spot = last?.takeIf { it.last == word }
            DateWords.matches(
                word, locale.language, previous = spot?.previous, earlier = spot?.earlier
            ).forEach {
                extras.add(appendedSuggestion(
                    it.text, SuggestedWordInfo.KIND_DATE, it.dayOffset, it.appended))
            }
        }
        if(extras.isEmpty()) {
            TimeWords.match(at.before, locale.language, DateFormat.is24HourFormat(context))?.let {
                val days = it.dayOffset
                if(days == null) {
                    if(context.getSetting(HARF_SUGGEST_TIME)) extras.add(appendedSuggestion(
                        it.text, SuggestedWordInfo.KIND_TIME, if(it.isNow) 0 else 1, it.appended))
                } else if(suggestsDates) {
                    extras.add(appendedSuggestion(
                        it.text, SuggestedWordInfo.KIND_DATE, days, it.appended))
                }
            }
        }
        val dated = extras.isNotEmpty()

        val names = mutableListOf<SuggestedWordInfo>()
        if(typed != null) {
            val offered = list.filter {
                ContactNames.isName(it) && ContactRanking.isCompletion(typed, it.mWord)
            }.map { it.mWord }
            offeredNames = if(offered.isEmpty()) null else typed to offered.take(2)
        } else if(word != null) {
            if(at.before.endsWith("= ")) {
                inputLogic.getQuickMathResult(settings.current)?.let {
                    extras.add(appendedSuggestion(it, SuggestedWordInfo.KIND_MATH_RESULT))
                }
            }
            offeredNames?.takeIf { it.first == word && ContactNames.isUsableInCurrentField() }
                ?.second?.forEach { name ->
                    names.add(appendedSuggestion(
                        name, SuggestedWordInfo.KIND_PREVIOUS_WORD_NAME, 0, word))
                }
            if(context.getSetting(SHOW_EMOJI_SUGGESTIONS)
                && list.none { it.isKindOf(SuggestedWordInfo.KIND_EMOJI_SUGGESTION) }) {
                EmojiSuggester.suggest(locale, word).forEach {
                    extras.add(appendedSuggestion(it, SuggestedWordInfo.KIND_EMOJI_SUGGESTION))
                }
            }
        } else if(at.before.endsWith("= ")) {
            inputLogic.getQuickMathResult(settings.current)?.let {
                extras.add(appendedSuggestion(it, SuggestedWordInfo.KIND_MATH_RESULT))
            }
        }
        val emails = emailsFor(at)
        if(extras.isEmpty() && names.isEmpty() && emails.isEmpty()) return words

        val all = ArrayList(names + list.filterNot { info -> names.any { it.mWord == info.mWord } } + extras)
        // After the typed word and any autocorrection, so that space still does what it did.
        val after = when {
            words.mTypedWordInfo == null -> 0
            words.mWillAutoCorrect && !dated -> 2
            else -> 1
        }
        all.addAll(after.coerceAtMost(all.size), emails)

        return SuggestedWords(
            all,
            words.mRawSuggestions,
            words.mTypedWordInfo,
            words.mTypedWordValid,
            // A day or time word is what was meant, don't correct it into another.
            words.mWillAutoCorrect && !dated,
            words.mIsObsoleteSuggestions,
            words.mInputStyle,
            words.mSequenceNumber,
            words.mHighlightedCandidate
        )
    }

    /** The word being typed, which a tapped emoji is about to replace. */
    fun getComposingWord(): String? =
        inputLogic.mWordComposer.typedWord.takeIf { inputLogic.mWordComposer.isComposingWord && it.isNotEmpty() }

    var updateSuggestionJob: Job? = null
    var lmUpdateJob: Job? = null
    private suspend fun updateSuggestionsDictionaryInternal(inputStyle: Int, sequenceNumber: Int) {
        // This method returns null for us if LM is disabled
        val predictionInputValues = languageModelFacilitator.makePredictionInputValues(inputStyle)

        var dictResult: SuggestedWords? = null
        var lmResult: ArrayList<SuggestedWordInfo>? = null
        if(predictionInputValues != null) {
            // This runs asynchronously
            val lmResultHolder = AsyncResultHolder<ArrayList<SuggestedWordInfo>?>("LMSuggest")
            lmUpdateJob?.cancel()
            lmUpdateJob = helper.lifecycleScope.launch(languageModelFacilitator.languageModelScope) {
                val result = languageModelFacilitator.getLanguageModelSuggestions(predictionInputValues)
                lmResultHolder.set(result ?: arrayListOf())
            }

            // This runs synchronously
            inputLogic.getSuggestedWords(
                settings.current,
                helper.keyboardSwitcher.keyboard ?: return,
                helper.keyboardShiftMode,
                inputStyle,
                sequenceNumber
            ) { suggestedWords -> dictResult = suggestedWords }

            // Wait for LM to report result
            lmResult = lmResultHolder.get(null, 350L)
            if(lmResult == null) languageModelFacilitator.reportTimeout()
        } else {
            inputLogic.getSuggestedWords(
                settings.current,
                helper.keyboardSwitcher.keyboard ?: return,
                helper.keyboardShiftMode,
                inputStyle,
                sequenceNumber
            ) { suggestedWords -> dictResult = suggestedWords }
        }

        when {
            !lmResult.isNullOrEmpty() && dictResult != null && predictionInputValues != null -> {
                val processed = languageModelFacilitator.processAndMergeSuggestions(
                    predictionInputValues,
                    dictResult,
                    lmResult
                )
                if(processed != null) {
                    onGetSuggestedWords(processed, inputStyle, sequenceNumber)
                } else {
                    throwIfDebug(IllegalStateException(
                        "The processAndMergeSuggestions method should not typically return null"
                    ))

                    onGetSuggestedWords(dictResult, inputStyle, sequenceNumber)
                }
            }

            dictResult != null -> {
                onGetSuggestedWords(dictResult, inputStyle, sequenceNumber)
            }

            // Note: we don't support LM results but not dict
            else -> {
                setNeutralSuggestionStrip()
            }
        }
    }


    private var sequenceId = AtomicInteger(0)
    private val sequenceIdCompleted = AtomicInteger(0)
    private val computationMutex = Mutex()
    private var timeTakenToUpdate = 40L
    fun updateSuggestions(inputStyle: Int) {
        updateSuggestionJob?.cancel()

        val isSwipe = inputStyle == SuggestedWords.INPUT_STYLE_TAIL_BATCH
                || inputStyle == SuggestedWords.INPUT_STYLE_UPDATE_BATCH

        if(!isSwipe) {
            if (!settings.current.needsToLookupSuggestions()) {
                discardPendingSuggestions()
                setNeutralSuggestionStrip()
                return
            }

            readStripContext()
            // After a space the answer stays, next to the guesses for the next word.
            if (stripContext?.before?.endsWith(" ") != true && showQuickMathResult()) return

            if (!inputLogic.mWordComposer.isComposingWord && !settings.current.mBigramPredictionEnabled) {
                discardPendingSuggestions()
                showSuggestionStrip(addExtras(SuggestedWords.getEmptyInstance()))
                return
            }
        }

        val seqId = sequenceId.incrementAndGet()

        val delayTime = when {
            // With transformer off keep 40ms static delay for legacy reasons (less battery use)
            languageModelFacilitator.shouldPassThroughToLegacy() -> 40L

            // On fast devices, prefer to wait less to improve responsiveness
            else -> 40L.coerceAtMost(timeTakenToUpdate / 2).coerceAtLeast(16L)
        }

        updateSuggestionJob = helper.lifecycleScope.launch {
            when(inputStyle) {
                SuggestedWords.INPUT_STYLE_TYPING -> delay(delayTime)
            }
            withContext(NonCancellable + dictionaryScope) {
                computationMutex.withLock {
                    // double check in case sequence id incremented after we acquired scope
                    if (sequenceId.get() > seqId) return@withContext

                    val t0 = System.currentTimeMillis()
                    updateSuggestionsDictionaryInternal(inputStyle, seqId)
                    val t1 = System.currentTimeMillis()
                    timeTakenToUpdate = (timeTakenToUpdate + (t1 - t0)) / 2

                    if(BuildConfig.DEBUG) Log.d(TAG, "Time taken for suggestions update = ${t1-t0} ms (avg $timeTakenToUpdate ms)")

                    markSequenceCompleted(seqId)
                }
            }
        }
    }

    fun ensureSuggestionsCompleted(): Boolean {
        val currJob = updateSuggestionJob

        val seqId = sequenceId.get()
        if(sequenceIdCompleted.get() < seqId) {
            currJob?.cancel()

            val newJob = helper.lifecycleScope.launch(NonCancellable + dictionaryScope) {
                if(sequenceIdCompleted.get() < seqId) {
                    updateSuggestionsDictionaryInternal(SuggestedWords.INPUT_STYLE_TYPING, seqId)
                    markSequenceCompleted(seqId)
                }
            }

            updateSuggestionJob = newJob

            return runBlocking {
                (withTimeoutOrNull(450L) {
                    newJob.join()
                    true
                } == true)
            }
        }
        return true
    }

    override fun onStartBatchInput() {
        inputLogic.onStartBatchInput(
            settings.current,
            helper.keyboardSwitcher,
        )
    }

    override fun onUpdateBatchInput(batchPointers: InputPointers?) {
        inputLogic.onUpdateBatchInput(batchPointers)
    }

    override fun onEndBatchInput(batchPointers: InputPointers?) {
        inputLogic.onEndBatchInput(batchPointers)
    }

    override fun onCancelBatchInput() {
        inputLogic.onCancelBatchInput()
    }

    override fun onCancelInput() {
        // GeneralIME does nothing
    }

    override fun onFinishSlidingInput() {
        // GeneralIME does nothing
    }

    override fun onCustomRequest(requestCode: Int): Boolean {
        return false // GeneralIME does nothing
    }

    override fun onMovePointer(steps: Int, stepOverWords: Boolean, select: Boolean?) {
        setNeutralSuggestionStrip()
        // The space bar passes no selection, the arrow buttons do
        if (select == null) inputLogic.startCursorDrag()

        val shiftMode: Int = helper.keyboardShiftMode
        val select = select
            ?: ((shiftMode == WordComposer.CAPS_MODE_MANUAL_SHIFTED) || (shiftMode == WordComposer.CAPS_MODE_MANUAL_SHIFT_LOCKED))

        if (select) {
            inputLogic.disableRecapitalization()
        }

        if (steps < 0) {
            inputLogic.cursorLeft(steps, stepOverWords, select)
        } else {
            inputLogic.cursorRight(steps, stepOverWords, select)
        }
    }

    override fun onMoveDeletePointer(steps: Int) {
        setNeutralSuggestionStrip()
        inputLogic.startCursorDrag()
        if (inputLogic.mConnection.hasCursorPosition()) {
            val stepOverWords =
                settings.current.mBackspaceMode == Settings.BACKSPACE_MODE_WORDS
            inputLogic.moveCursorForDeleteDrag(steps, stepOverWords)
        } else {
            var steps = steps
            while (steps < 0) {
                onEvent(
                    Event.createSoftwareKeypressEvent(
                        Event.NOT_A_CODE_POINT,
                        Constants.CODE_DELETE,
                        Constants.NOT_A_COORDINATE,
                        Constants.NOT_A_COORDINATE,
                        false
                    )
                )
                steps++
            }
        }
    }

    override fun onUpWithDeletePointerActive() {
        inputLogic.endCursorDrag()
        if (inputLogic.mConnection.hasSelection()) {
            val selection: CharSequence? = inputLogic.mConnection.getSelectedText(0)

            onEventInternal(
                Event.createSoftwareKeypressEvent(
                    Event.NOT_A_CODE_POINT,
                    Constants.CODE_DELETE,
                    Constants.NOT_A_COORDINATE,
                    Constants.NOT_A_COORDINATE,
                    false
                ),
                ignoreSuggestionUpdate = true
            )

            if (selection != null && settings.current.mInputAttributes.mShouldShowSuggestions) {
                val info = ArrayList<SuggestedWordInfo?>()
                info.add(
                    SuggestedWordInfo(
                        selection.toString(),
                        "",
                        0,
                        SuggestedWordInfo.KIND_UNDO,
                        null,
                        0,
                        0
                    )
                )
                showSuggestionStrip(
                    SuggestedWords(
                        info,
                        null,
                        null,
                        false,
                        false,
                        false,
                        0,
                        0
                    )
                )
            }
        } else {
            onUpWithPointerActive()
        }
    }

    override fun onUpWithPointerActive() {
        inputLogic.endCursorDrag()
        inputLogic.restartSuggestionsOnWordTouchedByCursor(
            settings.current, null,
            false,
            helper.currentKeyboardScriptId
        )
    }

    override fun onSwipeLanguage(direction: Int) {
        switchToNextLanguage(context, direction)
    }

    override fun onMovingCursorLockEvent(canMoveCursor: Boolean) {
        // GeneralIME does nothing
    }

    override fun clearUserHistoryDictionaries() {
        dictionaryFacilitator.clearUserHistoryDictionary(context)
        resetDictionaryFacilitator(force = true)
    }

    override fun requestSuggestionRefresh() {
        inputLogic.mSuggestedWords?.let {
            onGetSuggestedWordsInternal(
                it,
                it.mInputStyle,
                sequenceIdCompleted.get(),
                false
            )
        }
    }

    override fun getCurrentAutoCapsState(): Int =
        inputLogic.getCurrentAutoCapsState(settings.current)

    override fun onLayoutUpdated(layout: KeyboardLayoutSetV2) {
        inputLogic.mWordComposer.setCombiners(layout.mainLayout.combiners)

        dictionaryFacilitator.updateSwipeLayoutAndDictsIfNeeded(
            Settings.getInstance().current,
            helper.keyboardSwitcher.keyboard
        )
    }

    override fun setNeutralSuggestionStrip() {
        inputLogic.setSuggestedWords(SuggestedWords.getEmptyInstance())
        helper.setNeutralSuggestionStrip(expandableCfg)
    }

    override fun showSuggestionStrip(words: SuggestedWords?) {
        inputLogic.setSuggestedWords(words)

        if(settings.current.isSuggestionsEnabledPerUserSettings) {
            helper.showSuggestionStrip(words, expandableCfg)
        } else {
            helper.setNeutralSuggestionStrip(expandableCfg)
        }
    }

    fun debugInfo(): List<String> = buildList {
        if(!settings.current.mInputAttributes.mIsPasswordField) {
            add("composingText = ${inputLogic.mConnection.composingTextForDebug}")
            add("committedTextBeforeComposingText = ${inputLogic.mConnection.committedTextBeforeComposingTextForDebug}")
        }
        add("LM.shouldPassThroughToLegacy = ${languageModelFacilitator.shouldPassThroughToLegacy()}")
        add("LM.isTransformerDisabledDueToTimeout = ${languageModelFacilitator.isTransformerDisabled()}")
        add("expected cursor = ${inputLogic.mConnection.mExpectedSelStart}:${inputLogic.mConnection.mExpectedSelEnd}")
        add("dictionary loaded = ${dictionaryFacilitator.hasAtLeastOneInitializedMainDictionary()}, ${!dictionaryFacilitator.hasAtLeastOneUninitializedMainDictionary()}")
        add("autoCapsFlags = ${getCurrentAutoCapsState()}")
    }

    fun debugInfoS() = debugInfo().joinToString("\n")

    @UsedForTesting
    override fun recycle() {
        inputLogic.recycle()
    }

    fun cursorStepped(steps: Int, overWords: Boolean) {
        if(!settings.current.mVibrateOn) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            helper.keyboardSwitcher.mainKeyboardView?.performHapticFeedback(
                if(overWords) HapticFeedbackConstants.KEYBOARD_TAP else HapticFeedbackConstants.TEXT_HANDLE_MOVE)
        };
    }

    override fun hasMoreTextToDelete(): Boolean =
        inputLogic.mConnection.codePointBeforeCursor != Constants.NOT_A_CODE
                || inputLogic.mWordComposer.isComposingWord

    companion object {
        @OptIn(ExperimentalCoroutinesApi::class)
        val dictionaryScope = Dispatchers.Default.limitedParallelism(1)

    }
}