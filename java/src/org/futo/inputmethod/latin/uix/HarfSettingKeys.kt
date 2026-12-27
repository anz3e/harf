package org.futo.inputmethod.latin.uix

import androidx.datastore.preferences.core.booleanPreferencesKey

/** Letters glide between old and new words on the suggestion strip. */
val HARF_STRIP_ANIMATION = SettingsKey(
    key = booleanPreferencesKey("harf_strip_animation"),
    default = true
)

/** Contact names in suggestions. Off until the user turns it on (needs READ_CONTACTS). */
val HARF_CONTACT_NAMES = SettingsKey(
    key = booleanPreferencesKey("harf_contact_names"),
    default = false
)

/** Show A-Z key labels in capitals even when typing lower case. */
val HARF_CAPS_LABELS = SettingsKey(
    key = booleanPreferencesKey("harf_caps_labels"),
    default = false
)

/** Pick the English or Urdu voice model for each dictated sentence. */
val HARF_VOICE_AUTO_LANGUAGE = SettingsKey(
    key = booleanPreferencesKey("harf_voice_auto_language"),
    default = true
)

/** Learn which emoji goes with which word. Never in password or incognito fields. */
val HARF_EMOJI_LEARNING = SettingsKey(
    key = booleanPreferencesKey("harf_emoji_learning"),
    default = true
)

/** Mixed typing: the language of the keyboard in use wins close calls. */
val HARF_KEYBOARD_LANGUAGE_WINS = SettingsKey(
    key = booleanPreferencesKey("harf_keyboard_language_wins"),
    default = false
)

/** A date for "kal", "agle jumma" or "2 din baad". */
val HARF_SUGGEST_DATES = SettingsKey(
    key = booleanPreferencesKey("harf_suggest_dates"),
    default = true
)

/** A time for "time", "in 2 hours" or "5 bajay". */
val HARF_SUGGEST_TIME = SettingsKey(
    key = booleanPreferencesKey("harf_suggest_time"),
    default = true
)

/** The answer to a sum ending in "=". */
val HARF_SUGGEST_MATHS = SettingsKey(
    key = booleanPreferencesKey("harf_suggest_maths"),
    default = true
)
