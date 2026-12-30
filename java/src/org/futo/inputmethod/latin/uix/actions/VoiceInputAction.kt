package org.futo.inputmethod.latin.uix.actions

import android.content.Context
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.futo.inputmethod.latin.ATLCompat
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.ANIMATE_BUBBLE
import org.futo.inputmethod.latin.uix.AUDIO_FOCUS
import org.futo.inputmethod.latin.uix.Action
import org.futo.inputmethod.latin.uix.ActionWindow
import org.futo.inputmethod.latin.uix.CAN_EXPAND_SPACE
import org.futo.inputmethod.latin.uix.CloseResult
import org.futo.inputmethod.latin.uix.DISALLOW_SYMBOLS
import org.futo.inputmethod.latin.uix.ENABLE_SOUND
import org.futo.inputmethod.latin.uix.HARF_VOICE_AUTO_LANGUAGE
import org.futo.inputmethod.latin.uix.HARF_VOICE_ENGINE
import org.futo.inputmethod.latin.uix.VoiceEngine
import org.futo.inputmethod.latin.tinyasr.TinyAsrEngine
import org.futo.inputmethod.latin.tinyasr.TinyAsrNative
import org.futo.inputmethod.latin.tinyasr.TinyAsrStore
import org.futo.inputmethod.latin.utils.TinyAsrPacks
import org.futo.inputmethod.latin.uix.KeyboardManagerForAction
import org.futo.inputmethod.latin.uix.PREFER_BLUETOOTH
import org.futo.inputmethod.latin.uix.PersistentActionState
import org.futo.inputmethod.latin.uix.HARF_VOICE_SPOKEN_COMMANDS
import org.futo.inputmethod.latin.uix.URDU_VOICE_SCRIPT
import org.futo.inputmethod.latin.uix.UrduVoiceScript
import org.futo.inputmethod.latin.uix.ResourceHelper
import org.futo.inputmethod.latin.uix.USE_PERSONAL_DICT
import org.futo.inputmethod.latin.uix.USE_VAD_AUTOSTOP
import org.futo.inputmethod.latin.uix.VERBOSE_PROGRESS
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.setSetting
import org.futo.inputmethod.latin.uix.settings.SettingsActivity
import org.futo.inputmethod.latin.uix.utils.ModelOutputSanitizer
import org.futo.inputmethod.latin.utils.SpokenCommands
import org.futo.inputmethod.latin.utils.VoiceLanguageRouter
import org.futo.inputmethod.latin.xlm.UserDictionaryObserver
import org.futo.inputmethod.latin.xlm.UrduRomanConverter
import org.futo.inputmethod.latin.xlm.UserRomanSpellings
import org.futo.inputmethod.updates.openURI
import org.futo.voiceinput.shared.BUILTIN_ENGLISH_MODEL
import org.futo.voiceinput.shared.LANGUAGE_DETECTOR_MODEL
import org.futo.voiceinput.shared.ModelDoesNotExistException
import org.futo.voiceinput.shared.RecognizerView
import org.futo.voiceinput.shared.RecognizerViewListener
import org.futo.voiceinput.shared.RecognizerViewSettings
import org.futo.voiceinput.shared.RecordingSettings
import org.futo.voiceinput.shared.SoundPlayer
import org.futo.voiceinput.shared.types.Language
import org.futo.voiceinput.shared.types.ModelLoader
import org.futo.voiceinput.shared.types.getLanguageFromWhisperString
import org.futo.voiceinput.shared.types.toWhisperString
import org.futo.voiceinput.shared.ui.MicrophoneDeviceState
import org.futo.voiceinput.shared.whisper.DecodingConfiguration
import org.futo.voiceinput.shared.whisper.LanguageDoubleCheck
import org.futo.voiceinput.shared.whisper.LanguageRouting
import org.futo.voiceinput.shared.whisper.ModelManager
import org.futo.voiceinput.shared.whisper.MultiModelRunConfiguration
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

val SystemVoiceInputAction = Action(
    icon = R.drawable.mic_fill,
    name = R.string.action_system_voice_input_title,
    simplePressImpl = { it, _ ->
        it.triggerSystemVoiceInput()
    },
    persistentState = null,
    windowImpl = null,
    shownInEditor = false
)


@Composable
fun NoModelInstalled(locale: Locale) {
    val context = LocalContext.current
    Box(modifier = Modifier
        .fillMaxSize()
        .clickable(
            enabled = true,
            onClickLabel = null,
            onClick = {
                context.openURI("https://keyboard.futo.tech/voice-input-models", true)
            },
            role = null,
            indication = null,
            interactionSource = remember { MutableInteractionSource() })) {
        Text(
            stringResource(
                R.string.action_voice_input_no_model_for_language_x_installed,
                locale.getDisplayName(locale)
            ), modifier = Modifier
                .align(Alignment.Center)
                .padding(8.dp), textAlign = TextAlign.Center)
    }
}

class VoiceInputPersistentState(val manager: KeyboardManagerForAction) : PersistentActionState {
    val modelManager = ModelManager(manager.getContext())
    val soundPlayer: SoundPlayer? = if(ATLCompat.IsATL) null else SoundPlayer(manager.getContext())
    val userDictionaryObserver = UserDictionaryObserver(manager.getContext())

    override suspend fun cleanUp() {
        modelManager.cleanUp()
    }

    override fun close() {
        runBlocking { modelManager.cleanUp() }
        userDictionaryObserver.unregister()
    }
}


/**
 * With English and Urdu both on the keyboard, each dictation is written by the model for the
 * language it was spoken in. Null, meaning the first language's model does everything, unless the
 * user has an Urdu voice model and this build has the detector.
 */
private fun findLanguageRouting(context: Context, locales: List<Locale>): LanguageRouting? {
    if (!context.getSetting(HARF_VOICE_AUTO_LANGUAGE)) return null
    val languages = locales.map { it.language }
    if (!VoiceLanguageRouter.appliesTo(languages)) return null
    if (!LANGUAGE_DETECTOR_MODEL.exists(context)) return null

    fun modelFor(language: String): ModelLoader? =
        locales.filter { it.language == language }.firstNotNullOfOrNull {
            ResourceHelper.tryFindingVoiceInputModelForLocale(context, it)
        }

    val urdu = modelFor(VoiceLanguageRouter.URDU) ?: return null
    val english = modelFor(VoiceLanguageRouter.ENGLISH) ?: return null

    return LanguageRouting(
        detector = LANGUAGE_DETECTOR_MODEL,
        models = mapOf(Language.English to english, Language.Urdu to urdu),
        // An imported English model can be as big as the Urdu one, so it isn't loaded until there
        // is English to write.
        preload = listOf(urdu, BUILTIN_ENGLISH_MODEL),
        candidates = VoiceLanguageRouter.candidates(
            locales.mapNotNull { getLanguageFromWhisperString(it.language)?.toWhisperString() }
        ),
        choose = { probabilities ->
            VoiceLanguageRouter.choose(probabilities)?.let { getLanguageFromWhisperString(it) }
        },
        doubleCheck = LanguageDoubleCheck(
            language = Language.English,
            model = BUILTIN_ENGLISH_MODEL,
            accept = VoiceLanguageRouter::isReallyEnglish,
            otherwise = Language.Urdu
        )
    )
}

/**
 * The tinyasr pack that writes the keyboard in use while the user speaks, or null to leave the
 * dictation to Whisper: the engine setting says so, or there is no pack for the language here.
 */
private fun findLiveChoice(context: Context, locales: List<Locale>): TinyAsrPacks.Choice? {
    if (context.getSetting(HARF_VOICE_ENGINE) != VoiceEngine.Live.id) return null
    val locale = locales.firstOrNull() ?: return null
    val choice = TinyAsrPacks.choose(locale.language, locale.script, locale.country) ?: return null
    if (!TinyAsrNative.supported || !TinyAsrStore.isAvailable(context, choice.pack)) return null
    return choice
}

private class VoiceInputActionWindow(
    val manager: KeyboardManagerForAction, val state: VoiceInputPersistentState,
    val model: ModelLoader, val locales: List<Locale>, val live: TinyAsrPacks.Choice?
) : ActionWindow(), RecognizerViewListener {
    val context = manager.getContext()

    private var shouldPlaySounds: Boolean = false
    private fun loadSettings(): RecognizerViewSettings {
        val enableSound = context.getSetting(ENABLE_SOUND)
        val verboseFeedback = false//context.getSetting(VERBOSE_PROGRESS)
        val disallowSymbols = context.getSetting(DISALLOW_SYMBOLS)
        val useBluetoothAudio = context.getSetting(PREFER_BLUETOOTH)
        val requestAudioFocus = context.getSetting(AUDIO_FOCUS)
        val canExpandSpace = context.getSetting(CAN_EXPAND_SPACE)
        val useVAD = context.getSetting(USE_VAD_AUTOSTOP)
        val usePersonalDict = context.getSetting(USE_PERSONAL_DICT)
        val animateBubble = context.getSetting(ANIMATE_BUBBLE)

        val primaryModel = model
        val languageSpecificModels = mutableMapOf<Language, ModelLoader>()
        val allowedLanguages = locales.mapNotNull { getLanguageFromWhisperString(it.language) }.toSet()
        val glossary = if(usePersonalDict) {
            state.userDictionaryObserver.getWords(locales).filter { it.shortcut.isNullOrEmpty() }.map { it.word }
        } else {
            emptyList()
        }

        shouldPlaySounds = enableSound

        return RecognizerViewSettings(
            shouldShowInlinePartialResult = false,
            shouldShowVerboseFeedback = verboseFeedback,
            shouldAnimateBubble = animateBubble,
            modelRunConfiguration = MultiModelRunConfiguration(
                primaryModel = primaryModel,
                languageSpecificModels = languageSpecificModels,
                languageRouting = if (live == null) findLanguageRouting(context, locales) else null
            ),
            decodingConfiguration = DecodingConfiguration(
                glossary = glossary,
                languages = allowedLanguages,
                suppressSymbols = disallowSymbols
            ),
            recordingConfiguration = RecordingSettings(
                preferBluetoothMic = useBluetoothAudio,
                requestAudioFocus = requestAudioFocus,
                canExpandSpace = canExpandSpace,
                useVADAutoStop = useVAD
            ),
            liveRecognizer = live?.let { TinyAsrEngine.Recognizer(context, it) }
        )
    }

    /**
     * The language this dictation was found to be in, or null if it was not looked at. Live
     * recognition is told the language: it is the keyboard's.
     */
    @Volatile
    private var detectedLanguage: Language? =
        live?.let { getLanguageFromWhisperString(locales.first().language) }

    private var recognizerView: MutableState<RecognizerView?> = mutableStateOf(null)
    private var modelException: MutableState<ModelDoesNotExistException?> = mutableStateOf(null)

    private val initJob = manager.getLifecycleScope().launch(Dispatchers.Default) {
        yield()
        val settings = loadSettings()

        yield()
        val recognizerView = try {
            RecognizerView(
                context = manager.getContext(),
                listener = this@VoiceInputActionWindow,
                settings = settings,
                lifecycleScope = manager.getLifecycleScope(),
                modelManager = state.modelManager
            )
        } catch(e: ModelDoesNotExistException) {
            modelException.value = e
            return@launch
        }

        this@VoiceInputActionWindow.recognizerView.value = recognizerView

        //yield()
        recognizerView.reset()

        //yield()
        recognizerView.start()
    }

    private var inputTransaction = manager.createInputTransaction()

    @Composable
    private fun ModelDownloader(modelException: ModelDoesNotExistException) {
        NoModelInstalled(locales.firstOrNull() ?: Locale.ROOT)
    }

    @Composable
    override fun windowName(): String {
        return stringResource(R.string.action_voice_input_title)
    }

    @Composable
    override fun WindowContents(keyboardShown: Boolean) {
        Box(modifier = Modifier
            .fillMaxSize()
            .clickable(
                enabled = true,
                onClickLabel = null,
                onClick = { recognizerView.value?.finish() },
                role = null,
                indication = null,
                interactionSource = remember { MutableInteractionSource() })
            .semantics(mergeDescendants = true) {
                traversalIndex = -1.0f
            }) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                when {
                    modelException.value != null -> ModelDownloader(modelException.value!!)
                    recognizerView.value != null -> recognizerView.value!!.Content()
                }
            }
        }
    }

    private var isClosed = false

    override fun close(): CloseResult {
        isClosed = true
        liveConverter?.cancel()
        inputTransaction.cancel()
        runBlocking { initJob.cancelAndJoin() }
        recognizerView.value?.cancel()
        state.modelManager.cancelAll()
        return CloseResult.Default
    }

    private var wasFinished = false
    private var cancelPlayed = false
    override fun cancelled() {
        if (!wasFinished) {
            liveConverter?.cancel()
            if (shouldPlaySounds && !cancelPlayed) {
                state.soundPlayer?.playCancelSound()
                cancelPlayed = true
            }
            inputTransaction.cancel()
        }
    }

    override fun recordingStarted(device: MicrophoneDeviceState) {
        if (shouldPlaySounds) {
            state.soundPlayer?.playStartSound()
        }

        // Only set the setting if bluetooth is available, else it would reset the setting
        // every time it's used without a bluetooth device connected.
        if(device.bluetoothAvailable) {
            manager.getLifecycleScope().launch {
                context.setSetting(PREFER_BLUETOOTH, device.bluetoothActive)
            }
        }
    }

    /**
     * The multilingual Whisper model writes Urdu speech in Urdu script. An Urdu keyboard says by
     * itself whether to keep it that way (Roman Urdu on the Latin one); on other keyboards the
     * voice setting does.
     */
    private fun isRomanUrdu(text: String): Boolean {
        // English speech was written in English, there is nothing to turn into Roman Urdu.
        val detected = detectedLanguage
        if (detected == Language.English) return false

        val locales = manager.getActiveLocales()
        val index = VoiceLanguageRouter.indexOfScriptLocale(
            locales.map { it.language }, detected?.toWhisperString())
        val locale = locales.getOrNull(index) ?: return false
        Log.i("HarfVoiceScript", "locales=$locales detected=$detected setting=${context.getSetting(URDU_VOICE_SCRIPT)} picked=$locale script=${locale.script}")
        return VoiceLanguageRouter.writesRomanUrdu(
            language = locale.language,
            script = locale.script,
            romanElsewhere = context.getSetting(URDU_VOICE_SCRIPT) == UrduVoiceScript.Roman.id,
            hasUrduLetters = text.any { it in '\u0600'..'\u06FF' },
        )
    }

    /** Partial results change many times a second, so they use the quick word table. */
    private fun localiseOutput(text: String): String {
        return if (isRomanUrdu(text)) {
            org.futo.inputmethod.latin.utils.UrduTransliteration.toRoman(text)
        } else {
            text
        }
    }

    /**
     * The final result goes through the Urdu model's converter when it has one, which knows far
     * more words and spellings than the table. It falls back to the table by itself. Words are
     * then respelled the way the user's own Roman Urdu dictionary has them.
     */
    private suspend fun localiseFinalOutput(text: String): String {
        return if (isRomanUrdu(text)) {
            val roman = UrduRomanConverter.toRoman(
                context, manager.getLifecycleScope(), text, romanCache)
            UserRomanSpellings.apply(context, roman)
        } else {
            text
        }
    }

    override fun finished(result: String) {
        wasFinished = true

        manager.getLifecycleScope().launch(Dispatchers.Main) {
            val sanitized = tidy(localiseFinalOutput(spoken(result)))
            // Left while it was converting: whatever panel is open now is not ours to close
            if (isClosed) return@launch
            inputTransaction.commit(sanitized)
            manager.announce(sanitized)
            manager.closeActionWindow()
        }
    }

    private val romanCache = ConcurrentHashMap<String, String>()
    private val livePartials = Channel<String>(Channel.CONFLATED)
    private var liveConverter: Job? = null

    /**
     * Live text goes through the same converter as the final text, so spellings don't change when
     * the dictation ends. Only the newest text waits for it, so a slow conversion skips steps
     * instead of falling behind.
     */
    private fun convertLive(raw: String) {
        livePartials.trySend(raw)
        if (liveConverter != null) return
        liveConverter = manager.getLifecycleScope().launch(Dispatchers.Main) {
            for (text in livePartials) {
                val start = System.nanoTime()
                val roman = localiseFinalOutput(text)
                Log.i("HarfTinyAsr", "Roman Urdu for ${text.length} characters in " +
                        "${(System.nanoTime() - start) / 1_000_000} ms")
                if (wasFinished || isClosed) break
                inputTransaction.updatePartial(tidy(roman))
            }
        }
    }

    override fun partialResult(result: String) {
        manager.getLifecycleScope().launch(Dispatchers.Main) {
            val text = spoken(result)
            if (live != null && isRomanUrdu(text)) {
                convertLive(text)
            } else {
                inputTransaction.updatePartial(tidy(localiseOutput(text)))
            }
        }
    }

    private fun spoken(text: String): String =
        if (context.getSetting(HARF_VOICE_SPOKEN_COMMANDS)) SpokenCommands.apply(text) else text

    /** The sanitizer trims, which would lose a spoken "new line" at either end. */
    private fun tidy(text: String): String {
        val before = text.takeWhile { it == '\n' }
        val rest = text.substring(before.length)
        val after = rest.takeLastWhile { it == '\n' }
        val body = ModelOutputSanitizer.sanitize(rest.dropLast(after.length), inputTransaction.textContext)
        // A mark said by itself goes right after the word before it
        val attached = before.isNotEmpty() || body.trimStart().firstOrNull()?.let {
            it in ",.?!\u060C\u061F\u06D4" } == true
        return before + (if (attached) body.trimStart() else body) + after
    }

    override fun languageDetected(language: Language) {
        detectedLanguage = language
    }

    override fun requestPermission(onGranted: () -> Unit, onRejected: () -> Unit): Boolean {
        return false
    }

    override fun openSettings() {
        SettingsActivity.openToNavDest(context, "languages")
    }
}

private class VoiceInputNoModelWindow(val locale: Locale) : ActionWindow() {
    @Composable
    override fun windowName(): String {
        return stringResource(R.string.action_voice_input_title)
    }

    @Composable
    override fun WindowContents(keyboardShown: Boolean) {
        NoModelInstalled(locale)
    }
}

val VoiceInputAction = Action(icon = R.drawable.mic_fill,
    name = R.string.action_voice_input_title,
    simplePressImpl = null,
    keepScreenAwake = true,
    persistentState = { VoiceInputPersistentState(it) },
    windowImpl = { manager, persistentState ->
        val locales = manager.getActiveLocales()

        val testWhisper = java.io.File(manager.getContext().filesDir, "harf_test_whisper.bin")
        val model = if (testWhisper.exists()) {
            org.futo.voiceinput.shared.types.ModelFileFile(R.string.settings_external_model_name, testWhisper)
        } else {
            ResourceHelper.tryFindingVoiceInputModelForLocale(manager.getContext(), locales.firstOrNull() ?: Locale.ROOT)
        }
        val live = if (testWhisper.exists()) null else findLiveChoice(manager.getContext(), locales)
        Log.i("HarfVoiceScript", "window: locales=$locales engine=${if (live == null) "whisper" else "live " + live.code}")

        if(model == null && live == null) {
            VoiceInputNoModelWindow(locales.firstOrNull() ?: Locale.ROOT)
        } else {
            VoiceInputActionWindow(
                manager = manager, state = persistentState as VoiceInputPersistentState,
                // Live recognition never loads the Whisper model, so any will do in its place
                locales = locales, model = model ?: BUILTIN_ENGLISH_MODEL, live = live
            )
        }
    }
)