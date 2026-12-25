package org.futo.inputmethod.latin.uix.settings.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.futo.inputmethod.latin.EmojiSuggester
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.HARF_EMOJI_LEARNING
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.SettingItem
import org.futo.inputmethod.latin.uix.settings.SettingListLazy
import org.futo.inputmethod.latin.uix.settings.SettingToggleDataStore
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.utils.EmojiEdits
import org.futo.inputmethod.latin.utils.EmojiLearning
import org.futo.inputmethod.latin.utils.EmojiWords

@Composable
private fun EmojiWordItem(
    word: String,
    emojis: List<String>,
    edit: () -> Unit,
    remove: (() -> Unit)?,
) {
    SettingItem(
        title = word,
        subtitle = if (emojis.isEmpty()) {
            stringResource(R.string.harf_emoji_words_none)
        } else {
            emojis.joinToString(" ")
        },
        onClick = edit,
        compact = true
    ) {
        if (remove != null) {
            IconButton(onClick = remove) {
                Icon(
                    Icons.Default.Clear,
                    contentDescription = stringResource(R.string.harf_emoji_words_remove_word, word)
                )
            }
        }
    }
}

@Composable
private fun EmojiWordDialog(
    word: String,
    current: List<String>,
    canReset: Boolean,
    onSave: (List<String>) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable(word) { mutableStateOf(current.joinToString(" ")) }
    val emojis = EmojiEdits.splitEmojis(text).take(EmojiWords.MAX)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(word) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    label = {
                        Text(stringResource(R.string.harf_emoji_words_edit_emojis, EmojiWords.MAX))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.harf_emoji_words_edit_hint))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(emojis) },
                // Letters alone are no emoji, and saving them would silently clear the word.
                enabled = emojis.isNotEmpty() || text.isBlank()
            ) {
                Text(stringResource(R.string.harf_emoji_words_save))
            }
        },
        dismissButton = {
            Row {
                if (canReset) {
                    TextButton(onClick = onReset) {
                        Text(stringResource(R.string.harf_emoji_words_reset))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.harf_emoji_words_cancel))
                }
            }
        }
    )
}

private fun LazyListScope.emojiWordSection(
    title: Int,
    words: List<Pair<String, List<String>>>,
    edit: (String, List<String>) -> Unit,
    remove: (String) -> Unit,
) {
    if (words.isEmpty()) return
    item(key = "title-$title") { ScreenTitle(stringResource(title)) }
    items(words, key = { "$title-${it.first}" }) { (word, emojis) ->
        EmojiWordItem(word, emojis, edit = { edit(word, emojis) }, remove = { remove(word) })
    }
}

/** The words that suggest emojis: the user's own, the learned ones and the built-in list. */
@Composable
fun HarfEmojiWordsScreen(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val builtIn = remember { EmojiSuggester.builtInWords(context) }
    val editsText = useDataStoreValue(EmojiSuggester.WORD_EDITS)
    val learnedText = useDataStoreValue(EmojiSuggester.LEARNED_WORDS)
    val edits = remember(editsText) { EmojiEdits.parse(editsText) }
    val learned = remember(learnedText) { EmojiLearning.parse(learnedText) }

    var search by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var forgettingAll by remember { mutableStateOf(false) }

    val query = search.trim().lowercase()
    fun shown(word: String) = query.isEmpty() || word.contains(query)

    val own = edits.entries.filter { shown(it.key) }.map { it.key to it.value }
    val picked = learned.words.keys.filter { it !in edits && shown(it) }
        .map { it to learned.exact(it) }
    val listed = builtIn.entries.filter { it.key !in edits && shown(it.key) }
        .map { it.key to it.value }

    val edit = { word: String, emojis: List<String> -> editing = word to emojis }
    val newWord = EmojiEdits.cleanWord(search)
        ?.takeIf { it !in edits && it !in builtIn && it !in learned.words }

    SettingListLazy {
        item(key = "top") {
            ScreenTitle(stringResource(R.string.harf_emoji_words_title), showBack = true, navController)
        }
        item(key = "learn") {
            SettingToggleDataStore(
                title = stringResource(R.string.harf_emoji_words_learn),
                subtitle = stringResource(R.string.harf_emoji_words_learn_subtitle),
                setting = HARF_EMOJI_LEARNING
            )
        }
        item(key = "search") {
            TextField(
                value = search,
                onValueChange = { search = it },
                label = { Text(stringResource(R.string.harf_emoji_words_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp)
            )
        }
        if (newWord != null) {
            item(key = "add") {
                SettingItem(
                    title = stringResource(R.string.harf_emoji_words_add, newWord),
                    onClick = { editing = newWord to emptyList() },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    compact = true
                ) { }
            }
        }

        emojiWordSection(R.string.harf_emoji_words_yours, own, edit) { word ->
            // For a built-in word this brings its own emojis back.
            scope.launch { EmojiSuggester.resetWord(context, word) }
        }
        emojiWordSection(R.string.harf_emoji_words_learned, picked, edit) { word ->
            scope.launch { EmojiSuggester.forgetLearned(context, word) }
        }
        if (query.isEmpty() && learned.words.isNotEmpty()) {
            item(key = "forget") {
                SettingItem(
                    title = stringResource(R.string.harf_emoji_words_forget_all),
                    subtitle = stringResource(R.string.harf_emoji_words_forget_all_subtitle),
                    onClick = { forgettingAll = true }
                ) { }
            }
        }
        emojiWordSection(R.string.harf_emoji_words_built_in, listed, edit) { word ->
            scope.launch { EmojiSuggester.setWord(context, word, emptyList()) }
        }
    }

    editing?.let { (word, emojis) ->
        EmojiWordDialog(
            word = word,
            current = emojis,
            canReset = word in edits && word in builtIn,
            onSave = {
                scope.launch { EmojiSuggester.setWord(context, word, it) }
                editing = null
                search = ""
            },
            onReset = {
                scope.launch { EmojiSuggester.resetWord(context, word) }
                editing = null
            },
            onDismiss = { editing = null }
        )
    }

    if (forgettingAll) {
        AlertDialog(
            onDismissRequest = { forgettingAll = false },
            title = { Text(stringResource(R.string.harf_emoji_words_forget_all)) },
            text = { Text(stringResource(R.string.harf_emoji_words_forget_all_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { EmojiSuggester.forgetAllLearned(context) }
                    forgettingAll = false
                }) { Text(stringResource(R.string.harf_emoji_words_forget)) }
            },
            dismissButton = {
                TextButton(onClick = { forgettingAll = false }) {
                    Text(stringResource(R.string.harf_emoji_words_cancel))
                }
            }
        )
    }
}
