package org.futo.inputmethod.latin.uix.settings.pages

import androidx.compose.foundation.clickable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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

/** One row of the table: the word on the left and its emojis on the right. */
@Composable
private fun EmojiWordRow(word: String, emojis: List<String>, edit: () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = edit).padding(20.dp, 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(word, modifier = Modifier.weight(1.0f))
            Text(
                if (emojis.isEmpty()) stringResource(R.string.harf_emoji_words_none)
                else emojis.joinToString(" "),
                textAlign = TextAlign.End
            )
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
private fun EmojiWordDialog(
    word: String,
    current: List<String>,
    canReset: Boolean,
    onSave: (List<String>) -> Unit,
    onReset: () -> Unit,
    onRemove: (() -> Unit)?,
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
                if (onRemove != null) {
                    TextButton(onClick = onRemove) {
                        Text(stringResource(R.string.harf_emoji_words_remove_word, word))
                    }
                }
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

    // One table: the user's own entry for a word wins over what was learned and the built-in one.
    val words = remember(edits, learned) {
        (edits.keys + learned.words.keys + builtIn.keys).toSortedSet().map { word ->
            word to (edits[word]
                ?: (learned.exact(word) + builtIn[word].orEmpty()).distinct().take(EmojiWords.MAX))
        }
    }
    val rows = words.filter { shown(it.first) }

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
        if (learned.words.isNotEmpty()) {
            item(key = "forget") {
                SettingItem(
                    title = stringResource(R.string.harf_emoji_words_forget_all),
                    subtitle = stringResource(R.string.harf_emoji_words_forget_all_subtitle),
                    onClick = { forgettingAll = true }
                ) { }
            }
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
        items(rows, key = { "word-${it.first}" }) { (word, emojis) ->
            EmojiWordRow(word, emojis) { edit(word, emojis) }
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
            onRemove = if (word !in edits && word !in builtIn && word !in learned.words) null
            else fun() {
                scope.launch {
                    EmojiSuggester.forgetLearned(context, word)
                    // A built-in word stays, with no emojis. Any other goes away.
                    if (word in builtIn) EmojiSuggester.setWord(context, word, emptyList())
                    else EmojiSuggester.resetWord(context, word)
                }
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
