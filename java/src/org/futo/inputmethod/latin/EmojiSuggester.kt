package org.futo.inputmethod.latin

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.actions.IncognitoMode
import org.futo.inputmethod.latin.uix.actions.PersistentEmojiState
import org.futo.inputmethod.latin.uix.dataStore
import org.futo.inputmethod.latin.uix.isDeviceLocked
import org.futo.inputmethod.latin.utils.EmojiWords
import org.futo.inputmethod.latin.utils.ScriptUtils
import java.util.Locale

/** The Android side of [EmojiWords]: the word list, the wider gemoji table and what was picked. */
object EmojiSuggester {
    private val PICKS = SettingsKey(stringPreferencesKey("emoji_suggestion_picks"), "")

    @Volatile
    private var words = EmojiWords(emptyMap())

    @Volatile
    private var picks: Map<String, Int>? = null

    fun load(context: Context) {
        words = EmojiWords.parse(
            context.resources.openRawResource(R.raw.harf_emoji_words).bufferedReader()
                .use { it.readText() }
        )
    }

    /** English and Roman Urdu words apply on every Latin layout. */
    private fun isLatin(locale: Locale) = when (locale.script) {
        "Latn" -> true
        "" -> ScriptUtils.getScriptFromSpellCheckerLocale(locale) == ScriptUtils.SCRIPT_LATIN
        else -> false
    }

    private fun shortcut(locale: Locale, word: String): String? {
        // Usually for short texts like "it" we really mean the word, not the flag of Italy.
        if (word.length <= 2) return null
        return PersistentEmojiState.getShortcut(locale, word)
            ?: if (isLatin(locale)) PersistentEmojiState.getShortcut(Locale.ENGLISH, word) else null
    }

    fun ensureLoaded(context: Context, locale: Locale) {
        if (isLatin(locale)) {
            PersistentEmojiState.loadTranslationsForLanguage(context, Locale.ENGLISH)
        }
        PersistentEmojiState.loadTranslationsForLanguage(context, locale)
    }

    /**
     * Emojis for [typed], see [EmojiWords.suggest]. Without a [predicted] word and with
     * [typedIsWord] set, only complete and started words match.
     */
    fun suggest(
        locale: Locale,
        typed: String,
        predicted: String? = null,
        typedIsWord: Boolean = true,
    ): List<String> {
        val table = if (isLatin(locale)) words else EmojiWords(emptyMap())
        val counts = pickCounts()
        // "US" means the flag, "us" the word.
        val initials = if (typed.length == 2 && typed.all { it.isUpperCase() }) {
            PersistentEmojiState.getShortcut(locale, typed.lowercase())
        } else {
            null
        }
        return (listOfNotNull(initials) + table.suggest(
            typed = typed,
            predicted = predicted,
            typedIsWord = typedIsWord,
            fallback = { shortcut(locale, it) },
            picks = { counts[it] ?: 0 },
        )).distinct().take(EmojiWords.MAX)
            .map { PersistentEmojiState.transformEmojiToLastSkinTone(it) }
    }

    private fun pickCounts(): Map<String, Int> = picks
        ?: parse(DataStoreHelper.getSetting(PICKS)).also { picks = it }

    private fun parse(raw: String): Map<String, Int> = raw.lineSequence().mapNotNull {
        val (emoji, count) = it.split('\t').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
        emoji to (count.toIntOrNull() ?: return@mapNotNull null)
    }.toMap()

    /** Counts a tapped emoji so it comes first next time. */
    suspend fun recordPick(context: Context, emoji: String) {
        if (context.isDeviceLocked || IncognitoMode.isEnabled()) return
        // Skin tone and presentation selectors aside, so the listed form gets the count.
        val plain = emoji.replace(Regex("[\\x{1F3FB}-\\x{1F3FF}]"), "")
        context.dataStore.edit { ds ->
            val counts = parse(ds[PICKS.key] ?: "").toMutableMap()
            counts[plain] = (counts[plain] ?: 0) + 1
            ds[PICKS.key] = counts.entries.joinToString("\n") { "${it.key}\t${it.value}" }
            picks = counts
        }
    }
}
