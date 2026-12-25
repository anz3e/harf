package org.futo.inputmethod.latin

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.HARF_EMOJI_LEARNING
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.actions.IncognitoMode
import org.futo.inputmethod.latin.uix.actions.PersistentEmojiState
import org.futo.inputmethod.latin.uix.dataStore
import org.futo.inputmethod.latin.uix.isDeviceLocked
import org.futo.inputmethod.latin.utils.EmojiEdits
import org.futo.inputmethod.latin.utils.EmojiLearning
import org.futo.inputmethod.latin.utils.EmojiWords
import org.futo.inputmethod.latin.utils.ScriptUtils
import java.util.Locale

/**
 * The Android side of [EmojiWords]: the word list, the user's own entries, what was learned from
 * picks and the wider gemoji table. Everything is kept in the app's settings on the device, so it
 * is part of a settings export.
 */
object EmojiSuggester {
    private val PICKS = SettingsKey(stringPreferencesKey("emoji_suggestion_picks"), "")

    /** The user's own words, see [EmojiEdits]. */
    val WORD_EDITS = SettingsKey(stringPreferencesKey("harf_emoji_word_edits"), "")

    /** Which emojis were picked for which word, see [EmojiLearning]. */
    val LEARNED_WORDS = SettingsKey(stringPreferencesKey("harf_emoji_learned_words"), "")

    /** A setting's text with what was read from it, read again only when the text changes. */
    private class Cached<T>(private val setting: SettingsKey<String>, private val read: (String) -> T) {
        @Volatile
        private var last: Pair<String, T>? = null

        fun get(): T {
            val raw = DataStoreHelper.getSetting(setting)
            last?.let { if (it.first == raw) return it.second }
            return read(raw).also { last = raw to it }
        }
    }

    private val picks = Cached(PICKS, ::parsePicks)
    private val edits = Cached(WORD_EDITS, EmojiEdits::parse)
    private val learned = Cached(LEARNED_WORDS) { EmojiLearning.parse(it) }

    @Volatile
    private var builtIn: Map<String, List<String>> = emptyMap()

    private class Tables(
        val builtIn: Map<String, List<String>>,
        val edits: Map<String, List<String>>,
        val learned: EmojiLearning,
    ) {
        val latin = EmojiWords(builtIn, edits, learned)
        val other = EmojiWords(emptyMap(), edits, learned)
    }

    @Volatile
    private var tables: Tables? = null

    /** Rebuilt only when the user's words or what was learned changed. */
    private fun tables(): Tables {
        val list = builtIn
        val own = edits.get()
        val picked = learned.get()
        tables?.let {
            if (it.builtIn === list && it.edits === own && it.learned === picked) return it
        }
        return Tables(list, own, picked).also { tables = it }
    }

    fun load(context: Context) {
        builtIn = EmojiWords.parseList(
            context.resources.openRawResource(R.raw.harf_emoji_words).bufferedReader()
                .use { it.readText() }
        )
    }

    /** The words that ship with the app and their emojis. */
    fun builtInWords(context: Context): Map<String, List<String>> {
        if (builtIn.isEmpty()) load(context)
        return builtIn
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

    @Volatile
    private var plainNames: Pair<Any, List<String>>? = null

    /** English emoji names of a single word ("giraffe"), for half typed and mistyped words. */
    private fun emojiNames(): List<String> {
        val emojis = PersistentEmojiState.emojiMap
        plainNames?.let { if (it.first === emojis) return it.second }
        return emojis.values.asSequence()
            .filter { it.category != "ASCII" }
            .map { it.description }
            .filter { name -> name.length >= 5 && name.all { it in 'a'..'z' } }
            .distinct().toList()
            .also { plainNames = emojis to it }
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
        val latin = isLatin(locale)
        val table = tables().let { if (latin) it.latin else it.other }
        val counts = picks.get()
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
            fallbackWords = if (latin) emojiNames() else emptyList(),
        )).distinct().take(EmojiWords.MAX)
            .map { PersistentEmojiState.transformEmojiToLastSkinTone(it) }
    }

    private fun parsePicks(raw: String): Map<String, Int> = raw.lineSequence().mapNotNull {
        val (emoji, count) = it.split('\t').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
        emoji to (count.toIntOrNull() ?: return@mapNotNull null)
    }.toMap()

    /**
     * Counts a tapped emoji so it comes first next time and, with [learnWord], remembers it for
     * [typedWord], the word it was picked for, so it shows earlier (see [EmojiLearning]).
     * [learnWord] must be false in password and other private fields. Nothing is kept in incognito,
     * while the device is locked or with learning switched off.
     */
    suspend fun recordPick(
        context: Context,
        emoji: String,
        typedWord: String? = null,
        learnWord: Boolean = false,
    ) {
        if (context.isDeviceLocked || IncognitoMode.isEnabled()) return
        // Skin tone and presentation selectors aside, so the listed form gets the count.
        val plain = emoji.replace(Regex("[\\x{1F3FB}-\\x{1F3FF}]"), "")
        context.dataStore.edit { ds ->
            if (ds[HARF_EMOJI_LEARNING.key] ?: HARF_EMOJI_LEARNING.default) {
                val counts = parsePicks(ds[PICKS.key] ?: "").toMutableMap()
                counts[plain] = (counts[plain] ?: 0) + 1
                ds[PICKS.key] = counts.entries.joinToString("\n") { "${it.key}\t${it.value}" }

                if (learnWord && typedWord != null) {
                    ds[LEARNED_WORDS.key] = EmojiLearning.parse(ds[LEARNED_WORDS.key] ?: "")
                        .plus(typedWord, plain).serialize()
                }
            }
        }
    }

    /** Sets the user's own emojis for [word]; an empty list means it shows none. */
    suspend fun setWord(context: Context, word: String, emojis: List<String>) {
        context.dataStore.edit { ds ->
            val words = EmojiEdits.parse(ds[WORD_EDITS.key] ?: "")
            ds[WORD_EDITS.key] = EmojiEdits.serialize(words + (word to emojis))
        }
    }

    /** Drops the user's own entry for [word], which brings a built-in one back. */
    suspend fun resetWord(context: Context, word: String) {
        context.dataStore.edit { ds ->
            val words = EmojiEdits.parse(ds[WORD_EDITS.key] ?: "")
            ds[WORD_EDITS.key] = EmojiEdits.serialize(words - word)
        }
    }

    suspend fun forgetLearned(context: Context, word: String) {
        context.dataStore.edit { ds ->
            ds[LEARNED_WORDS.key] = EmojiLearning.parse(ds[LEARNED_WORDS.key] ?: "")
                .minus(word).serialize()
        }
    }

    /** Forgets every learned word and how often each emoji was picked. */
    suspend fun forgetAllLearned(context: Context) {
        context.dataStore.edit { ds ->
            ds.remove(LEARNED_WORDS.key)
            ds.remove(PICKS.key)
        }
    }
}
