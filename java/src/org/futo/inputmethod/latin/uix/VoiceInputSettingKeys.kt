package org.futo.inputmethod.latin.uix

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

val ENABLE_SOUND = SettingsKey(
    key = booleanPreferencesKey("enable_sounds"),
    default = true
)

val VERBOSE_PROGRESS = SettingsKey(
    key = booleanPreferencesKey("verbose_progress"),
    default = false
)

/**
 * Which script dictated Urdu comes out in on keyboards of other languages; an Urdu keyboard
 * decides by itself. See [UrduVoiceScript].
 */
val URDU_VOICE_SCRIPT = SettingsKey(
    key = stringPreferencesKey("urdu_voice_script"),
    default = UrduVoiceScript.FollowKeyboard.id
)

enum class UrduVoiceScript(val id: String) {
    FollowKeyboard("keyboard"),
    Urdu("urdu"),
    Roman("roman")
}

val ENABLE_ENGLISH = SettingsKey(
    key = booleanPreferencesKey("enable_english"),
    default = true
)

val ENABLE_MULTILINGUAL = SettingsKey(
    key = booleanPreferencesKey("enable_multilingual"),
    default = false
)

val DISALLOW_SYMBOLS = SettingsKey(
    key = booleanPreferencesKey("disallow_symbols"),
    default = true
)

val PREFER_BLUETOOTH = SettingsKey(
    key = booleanPreferencesKey("prefer_bluetooth_recording"),
    default = false
)

val CAN_EXPAND_SPACE = SettingsKey(
    key = booleanPreferencesKey("can_expand_space"),
    default = true
)

val AUDIO_FOCUS = SettingsKey(
    key = booleanPreferencesKey("request_audio_focus"),
    default = true
)

val USE_VAD_AUTOSTOP = SettingsKey(
    key = booleanPreferencesKey("use_vad_autostop"),
    default = true
)

val ENGLISH_MODEL_INDEX = SettingsKey(
    key = intPreferencesKey("english_model_index"),
    default = 0
)

val MULTILINGUAL_MODEL_INDEX = SettingsKey(
    key = intPreferencesKey("multilingual_model_index"),
    default = 1
)

val LANGUAGE_TOGGLES = SettingsKey(
    key = stringSetPreferencesKey("enabled_languages"),
    default = setOf()
)

val USE_PERSONAL_DICT = SettingsKey(
    key = booleanPreferencesKey("use_personal_dict_voice_input"),
    default = true
)

val ANIMATE_BUBBLE = SettingsKey(
    key = booleanPreferencesKey("animate_bubble"),
    default = true
)
/** What turns speech into text, see [VoiceEngine]. */
/** Saying "new line", "comma" and the like types it, see SpokenCommands. */
val HARF_VOICE_SPOKEN_COMMANDS = SettingsKey(
    key = booleanPreferencesKey("harf_voice_spoken_commands"),
    default = false
)

val HARF_VOICE_ENGINE = SettingsKey(
    key = stringPreferencesKey("harf_voice_engine"),
    default = "live"
)

/** Live writes while you speak (tinyasr); Whisper writes once you have finished. */
enum class VoiceEngine(val id: String) {
    Live("live"),
    Whisper("whisper")
}
