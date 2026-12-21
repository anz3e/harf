package org.futo.inputmethod.latin.uix.settings.pages

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.Subtypes
import org.futo.inputmethod.latin.SubtypesSetting
import org.futo.inputmethod.latin.personalization.TypingStyleLearner
import org.futo.inputmethod.latin.personalization.TypingStyleLearner.ApplyResult
import org.futo.inputmethod.latin.personalization.TypingStyleLearner.ExportFormat
import org.futo.inputmethod.latin.personalization.TypingStyleLearner.ImportHistoryEntry
import org.futo.inputmethod.latin.personalization.TypingStyleLearner.ScanResult
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.theme.Typography
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val ExportGuides = mapOf(
    ExportFormat.WhatsApp to listOf(
        "Open a chat and tap ⋮ (More) → Export chat.",
        "Choose Without media.",
        "Save the .zip or .txt file to your device."
    ),
    ExportFormat.Telegram to listOf(
        "Open Telegram Desktop and open a chat.",
        "Tap ⋮ → Export chat history and set Format to JSON.",
        "Pick the exported result.json file."
    ),
    ExportFormat.Discord to listOf(
        "Go to Settings → Data & Privacy → Request all of my Data (or export via DiscordChatExporter JSON).",
        "Unzip or locate the messages folder if needed.",
        "Pick messages.json, messages.csv, or the .zip archive."
    ),
    ExportFormat.SwiftKey to listOf(
        "Open the Microsoft Privacy Dashboard → SwiftKey.",
        "Choose Download data to get your archive.",
        "Pick the sync_words.json file."
    ),
    ExportFormat.PlainText to listOf(
        "Use any .txt or .md file of notes, messages, or writing.",
        "Keep lines clean (one message or sentence per line works best).",
        "Pick one or more files below."
    )
)

private data class EnabledLanguageOption(
    val localeKey: String,
    val locale: Locale,
    val name: String,
)

private enum class WizardStep {
    Language,
    SourceAndFile,
    Senders,
    Confirm,
}

@OptIn(ExperimentalLayoutApi::class)
@Preview(showBackground = true)
@Composable
fun LearnTypingStyleScreen(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val inputMethods = useDataStoreValue(SubtypesSetting)
    val enabledLanguages = remember(inputMethods) {
        val mapped = Subtypes.layoutsMappedByLanguage(inputMethods)
        val entries = mapped.keys.sorted().mapNotNull { key ->
            val subtypes = mapped[key] ?: return@mapNotNull null
            val locale = Subtypes.getLocale(key)
            val name = subtypes.firstOrNull()?.let { Subtypes.getName(it) }
                ?: Subtypes.getLocaleDisplayName(locale, locale)
            EnabledLanguageOption(localeKey = key, locale = locale, name = name)
        }
        entries.ifEmpty {
            val fallback = Locale.getDefault()
            listOf(
                EnabledLanguageOption(
                    localeKey = fallback.toString(),
                    locale = fallback,
                    name = Subtypes.getLocaleDisplayName(fallback, fallback)
                )
            )
        }
    }

    var history by remember { mutableStateOf<List<ImportHistoryEntry>>(emptyList()) }
    var lastImportResult by remember { mutableStateOf<ApplyResult?>(null) }
    var lastImportLanguage by remember { mutableStateOf("") }
    var undoStatus by remember { mutableStateOf<String?>(null) }
    var undoError by remember { mutableStateOf<String?>(null) }
    var pendingRestoreEntry by remember { mutableStateOf<ImportHistoryEntry?>(null) }
    var isRestoring by remember { mutableStateOf(false) }

    var showWizard by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        history = withContext(Dispatchers.IO) {
            TypingStyleLearner.listImportHistory(context)
        }
    }

    ScrollableList(spacing = 16.dp) {
        ScreenTitle("Learn typing style", showBack = true, navController = navController)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Privacy promise banner
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "100% offline, in-memory learning",
                        style = Typography.Body.MediumMl,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Harf has no internet permission. Exports are parsed in memory and raw messages are never saved.",
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            Button(
                onClick = {
                    undoStatus = null
                    undoError = null
                    showWizard = true
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Import chat", style = Typography.Body.Medium)
            }

            lastImportResult?.let { res ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Learned ${res.wordsLearned} words and ${res.bigramsLearned} next-word pairs into $lastImportLanguage.",
                            style = Typography.SmallMl,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        val entryId = res.historyEntryId
                        val matchingEntry = entryId?.let { id -> history.firstOrNull { it.id == id } }
                        if (matchingEntry != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(onClick = { pendingRestoreEntry = matchingEntry }) {
                                Text("Undo", color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }

            undoStatus?.let { status ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = status,
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            undoError?.let { error ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error,
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Recent imports",
                    style = Typography.Body.MediumMl,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (history.isEmpty()) {
                    Text(
                        text = "No imports yet. Tap Import chat to learn from your exported chats.",
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    history.forEach { entry ->
                        ImportHistoryCard(
                            entry = entry,
                            enabled = !isRestoring,
                            onUndo = { pendingRestoreEntry = entry }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showWizard) {
        ImportChatWizardDialog(
            enabledLanguages = enabledLanguages,
            onDismiss = { showWizard = false },
            onImported = { res, languageName ->
                showWizard = false
                lastImportResult = res
                lastImportLanguage = languageName
                undoStatus = null
                undoError = null
                scope.launch {
                    history = withContext(Dispatchers.IO) {
                        TypingStyleLearner.listImportHistory(context)
                    }
                }
            }
        )
    }

    pendingRestoreEntry?.let { entry ->
        val fileSummary = summarizeFiles(entry.fileNames)
        AlertDialog(
            onDismissRequest = { if (!isRestoring) pendingRestoreEntry = null },
            title = { Text("Restore ${entry.languageName} history?") },
            text = {
                Text(
                    "This rolls ${entry.languageName}'s typing history back to right before importing $fileSummary. Any typing learned in ${entry.languageName} after that import will be reverted.",
                    style = Typography.SmallMl
                )
            },
            confirmButton = {
                Button(
                    enabled = !isRestoring,
                    onClick = {
                        scope.launch {
                            isRestoring = true
                            undoError = null
                            val restored = withContext(Dispatchers.IO) {
                                TypingStyleLearner.restoreImportSnapshot(context, entry.id)
                            }
                            history = withContext(Dispatchers.IO) {
                                TypingStyleLearner.listImportHistory(context)
                            }
                            isRestoring = false
                            pendingRestoreEntry = null
                            if (restored != null) {
                                undoStatus = "Restored ${restored.languageName} typing history."
                                if (lastImportResult?.historyEntryId == restored.id) {
                                    lastImportResult = null
                                }
                            } else {
                                undoError = "Could not restore backup snapshot for ${entry.languageName}."
                            }
                        }
                    }
                ) {
                    Text(if (isRestoring) "Restoring…" else "Restore")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isRestoring,
                    onClick = { pendingRestoreEntry = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ImportHistoryCard(
    entry: ImportHistoryEntry,
    enabled: Boolean,
    onUndo: () -> Unit
) {
    val dateLabel = remember(entry.timestampMs) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(entry.timestampMs))
    }
    val fileLabel = remember(entry.fileNames) { summarizeFiles(entry.fileNames) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = fileLabel,
                        style = Typography.Body.MediumMl,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = entry.languageName,
                            style = Typography.SmallMl,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "+${entry.wordsLearned} words · +${entry.bigramsLearned} pairs · $dateLabel",
                    style = Typography.SmallMl,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.sendersSummary.isNotBlank()) {
                    Text(
                        text = entry.sendersSummary,
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(enabled = enabled, onClick = onUndo) {
                Text("Undo")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportChatWizardDialog(
    enabledLanguages: List<EnabledLanguageOption>,
    onDismiss: () -> Unit,
    onImported: (ApplyResult, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(WizardStep.Language) }
    var selectedLanguage by remember { mutableStateOf<EnabledLanguageOption?>(null) }
    var selectedApp by remember { mutableStateOf<ExportFormat?>(null) }

    var isScanning by remember { mutableStateOf(false) }
    var scanResult by remember { mutableStateOf<ScanResult?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }

    var selectedSenders by remember { mutableStateOf(emptySet<String>()) }
    var includeOtherSenders by remember { mutableStateOf(false) }
    var showAllSenders by remember { mutableStateOf(false) }

    var isLearning by remember { mutableStateOf(false) }
    var learnError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isScanning = true
            scanError = null
            learnError = null
            selectedSenders = emptySet()
            includeOtherSenders = false
            showAllSenders = false
            try {
                val result = withContext(Dispatchers.IO) {
                    TypingStyleLearner.scanUris(context, uris)
                }
                if (result.messages.isEmpty()) {
                    scanResult = null
                    scanError = "No readable messages or words found in the selected file(s)."
                } else {
                    scanResult = result
                    step = if (result.senderCounts.isNotEmpty()) {
                        WizardStep.Senders
                    } else {
                        WizardStep.Confirm
                    }
                }
            } catch (e: Exception) {
                scanResult = null
                scanError = e.message ?: "Could not read the selected file(s)."
            } finally {
                isScanning = false
            }
        }
    }

    val hasSenders = scanResult?.senderCounts?.isNotEmpty() == true
    val totalSteps = if (scanResult == null || hasSenders) 4 else 3
    val currentStepNumber = when (step) {
        WizardStep.Language -> 1
        WizardStep.SourceAndFile -> 2
        WizardStep.Senders -> 3
        WizardStep.Confirm -> if (hasSenders) 4 else 3
    }

    val sendersSummary = remember(scanResult, selectedSenders, includeOtherSenders) {
        when {
            scanResult?.senderCounts?.isEmpty() != false -> ""
            selectedSenders.isNotEmpty() && includeOtherSenders ->
                "You (${selectedSenders.joinToString(", ")}) + others"
            selectedSenders.isNotEmpty() ->
                selectedSenders.joinToString(", ")
            includeOtherSenders -> "All senders"
            else -> ""
        }
    }

    Dialog(
        onDismissRequest = { if (!isScanning && !isLearning) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 600.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Step $currentStepNumber of $totalSteps",
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        enabled = !isScanning && !isLearning,
                        onClick = onDismiss
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (step) {
                        WizardStep.Language -> {
                            Text(
                                text = "Which language should learn?",
                                style = Typography.Body.MediumMl,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Pick the exact language for this chat so words aren't mixed into the wrong dictionary.",
                                style = Typography.SmallMl,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                enabledLanguages.forEach { option ->
                                    SelectablePill(
                                        label = option.name,
                                        selected = selectedLanguage?.localeKey == option.localeKey,
                                        onClick = { selectedLanguage = option }
                                    )
                                }
                            }
                        }

                        WizardStep.SourceAndFile -> {
                            Text(
                                text = "Where is the chat from?",
                                style = Typography.Body.MediumMl,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExportFormat.entries.forEach { format ->
                                    SelectablePill(
                                        label = format.label,
                                        selected = selectedApp == format,
                                        onClick = { selectedApp = format }
                                    )
                                }
                            }
                            selectedApp?.let { format ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ExportGuides[format].orEmpty().forEachIndexed { index, guide ->
                                            Text(
                                                text = "${index + 1}. $guide",
                                                style = Typography.SmallMl,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            if (isScanning) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "Scanning file(s) in memory…",
                                            style = Typography.SmallMl,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            scanError?.let { error ->
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = error,
                                        style = Typography.SmallMl,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        WizardStep.Senders -> {
                            val scan = scanResult ?: return@Column
                            val matchedCount = remember(scan, selectedSenders, includeOtherSenders) {
                                TypingStyleLearner.countMatchedMessages(
                                    scan = scan,
                                    selectedSenders = selectedSenders,
                                    includeOtherSenders = includeOtherSenders
                                )
                            }
                            Text(
                                text = "Who are you in this chat?",
                                style = Typography.Body.MediumMl,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${summarizeFiles(scan.fileNames)} · ${scan.formats.joinToString(", ") { it.label }}",
                                style = Typography.SmallMl,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val visibleSenders = if (showAllSenders) {
                                scan.senderCounts
                            } else {
                                scan.senderCounts.take(12)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                visibleSenders.forEach { (sender, count) ->
                                    val isSelected = sender in selectedSenders
                                    SelectablePill(
                                        label = "$sender ($count)",
                                        selected = isSelected,
                                        onClick = {
                                            selectedSenders = if (isSelected) {
                                                selectedSenders - sender
                                            } else {
                                                selectedSenders + sender
                                            }
                                        }
                                    )
                                }
                                if (!showAllSenders && scan.senderCounts.size > 12) {
                                    SelectablePill(
                                        label = "Show all (${scan.senderCounts.size})",
                                        selected = false,
                                        onClick = { showAllSenders = true }
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { includeOtherSenders = !includeOtherSenders }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Also learn from other senders",
                                        style = Typography.SmallMl,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Switch(
                                        checked = includeOtherSenders,
                                        onCheckedChange = { includeOtherSenders = it }
                                    )
                                }
                            }
                            Text(
                                text = "$matchedCount messages selected",
                                style = Typography.SmallMl,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        WizardStep.Confirm -> {
                            val scan = scanResult ?: return@Column
                            val lang = selectedLanguage ?: return@Column
                            val matchedCount = remember(scan, selectedSenders, includeOtherSenders) {
                                TypingStyleLearner.countMatchedMessages(
                                    scan = scan,
                                    selectedSenders = selectedSenders,
                                    includeOtherSenders = includeOtherSenders
                                )
                            }
                            Text(
                                text = "Confirm import",
                                style = Typography.Body.MediumMl,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryRow("Target language", lang.name)
                                    SummaryRow("File(s)", summarizeFiles(scan.fileNames))
                                    SummaryRow(
                                        "Scope",
                                        if (sendersSummary.isNotBlank()) {
                                            "$matchedCount messages · $sendersSummary"
                                        } else {
                                            "$matchedCount entries"
                                        }
                                    )
                                }
                            }
                            Text(
                                text = "A backup snapshot is saved first so you can undo anytime.",
                                style = Typography.SmallMl,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            learnError?.let { error ->
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = error,
                                        style = Typography.SmallMl,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Footer buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (step) {
                        WizardStep.Language -> {
                            TextButton(onClick = onDismiss) {
                                Text("Cancel")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                enabled = selectedLanguage != null,
                                onClick = { step = WizardStep.SourceAndFile },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Next")
                            }
                        }

                        WizardStep.SourceAndFile -> {
                            TextButton(
                                enabled = !isScanning,
                                onClick = { step = WizardStep.Language }
                            ) {
                                Text("Back")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                enabled = !isScanning,
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Choose file(s)")
                            }
                        }

                        WizardStep.Senders -> {
                            TextButton(onClick = { step = WizardStep.SourceAndFile }) {
                                Text("Back")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                enabled = selectedSenders.isNotEmpty() || includeOtherSenders,
                                onClick = {
                                    learnError = null
                                    step = WizardStep.Confirm
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Next")
                            }
                        }

                        WizardStep.Confirm -> {
                            val lang = selectedLanguage
                            val scan = scanResult
                            TextButton(
                                enabled = !isLearning,
                                onClick = {
                                    step = if (hasSenders) WizardStep.Senders else WizardStep.SourceAndFile
                                }
                            ) {
                                Text("Back")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                enabled = !isLearning && lang != null && scan != null,
                                shape = RoundedCornerShape(12.dp),
                                onClick = {
                                    val targetLang = lang ?: return@Button
                                    val targetScan = scan ?: return@Button
                                    scope.launch {
                                        isLearning = true
                                        learnError = null
                                        try {
                                            val res = withContext(Dispatchers.IO) {
                                                val learned = TypingStyleLearner.extractLearnedData(
                                                    scan = targetScan,
                                                    selectedSenders = selectedSenders,
                                                    includeOtherSenders = includeOtherSenders,
                                                    locale = targetLang.locale
                                                )
                                                TypingStyleLearner.applyToUserHistoryWithBackup(
                                                    context = context,
                                                    locale = targetLang.locale,
                                                    localeKey = targetLang.localeKey,
                                                    languageName = targetLang.name,
                                                    fileNames = targetScan.fileNames,
                                                    sendersSummary = sendersSummary,
                                                    learned = learned
                                                )
                                            }
                                            if (res.saved) {
                                                onImported(res, targetLang.name)
                                            } else {
                                                learnError = res.errorMessage ?: "Could not save learned words."
                                            }
                                        } catch (e: Exception) {
                                            learnError = e.message ?: "Failed to update typing history."
                                        } finally {
                                            isLearning = false
                                        }
                                    }
                                }
                            ) {
                                if (isLearning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Importing…")
                                } else {
                                    Text("Import into ${lang?.name.orEmpty()}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = Typography.SmallMl,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = Typography.Body.MediumMl,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun summarizeFiles(fileNames: List<String>): String = when (fileNames.size) {
    0 -> "Chat export"
    1 -> fileNames[0]
    else -> "${fileNames[0]} + ${fileNames.size - 1} more"
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = Typography.SmallMl,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
