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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import org.futo.inputmethod.latin.personalization.TypingStyleLearner.ScanResult
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.theme.Typography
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
            locale to name
        }
        entries.ifEmpty {
            val fallback = Locale.getDefault()
            listOf(fallback to Subtypes.getLocaleDisplayName(fallback, fallback))
        }
    }

    var selectedGuide by remember { mutableStateOf(ExportFormat.WhatsApp) }
    var selectedLocale by remember { mutableStateOf(enabledLanguages.first().first) }
    LaunchedEffect(enabledLanguages) {
        if (enabledLanguages.none { it.first == selectedLocale }) {
            selectedLocale = enabledLanguages.first().first
        }
    }

    var isScanning by remember { mutableStateOf(false) }
    var scanResult by remember { mutableStateOf<ScanResult?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }

    var selectedSenders by remember { mutableStateOf(emptySet<String>()) }
    var includeOtherSenders by remember { mutableStateOf(false) }

    var isLearning by remember { mutableStateOf(false) }
    var applyResult by remember { mutableStateOf<ApplyResult?>(null) }
    var appliedLanguageName by remember { mutableStateOf("") }
    var learnError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isScanning = true
            scanError = null
            learnError = null
            applyResult = null
            selectedSenders = emptySet()
            try {
                val result = withContext(Dispatchers.IO) {
                    TypingStyleLearner.scanUris(context, uris)
                }
                if (result.messages.isEmpty()) {
                    scanResult = null
                    scanError = "No readable messages or words found in the selected file(s)."
                } else {
                    scanResult = result
                }
            } catch (e: Exception) {
                scanResult = null
                scanError = e.message ?: "Could not read the selected file(s)."
            } finally {
                isScanning = false
            }
        }
    }

    val selectedLanguageName = enabledLanguages
        .firstOrNull { it.first == selectedLocale }?.second
        ?: Subtypes.getLocaleDisplayName(selectedLocale, selectedLocale)

    ScrollableList(spacing = 16.dp) {
        ScreenTitle("Learn typing style", showBack = true, navController = navController)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Privacy promise card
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

            // Guided export instructions
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "How to export your chats",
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
                            selected = selectedGuide == format,
                            onClick = { selectedGuide = format }
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExportGuides[selectedGuide].orEmpty().forEachIndexed { index, step ->
                            Text(
                                text = "${index + 1}. $step",
                                style = Typography.SmallMl,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Step 1: Pick target language
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Step 1 · Pick target language",
                    style = Typography.Body.MediumMl,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    enabledLanguages.forEach { (locale, name) ->
                        SelectablePill(
                            label = name,
                            selected = selectedLocale == locale,
                            onClick = {
                                selectedLocale = locale
                                applyResult = null
                            }
                        )
                    }
                }
            }

            // Step 2: Pick export file(s)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Step 2 · Pick export file(s)",
                    style = Typography.Body.MediumMl,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    enabled = !isScanning && !isLearning,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (scanResult == null) "Choose export file(s)" else "Choose different file(s)",
                        style = Typography.Body.Medium
                    )
                }

                if (isScanning) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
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

                scanResult?.let { scan ->
                    val formatSummary = scan.formats.joinToString(", ") { it.label }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Detected: $formatSummary",
                                style = Typography.Body.MediumMl,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${scan.messages.size} messages/entries ready to analyze",
                                style = Typography.SmallMl,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Step 3: Choose your sender name(s) (only if senders were detected)
            val currentScan = scanResult
            val hasSenders = currentScan != null && currentScan.senderCounts.isNotEmpty()
            if (hasSenders && currentScan != null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Step 3 · Choose your sender name(s)",
                        style = Typography.Body.MediumMl,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap your name(s) below so Harf learns only your typing style, or turn on the switch to include everyone.",
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        currentScan.senderCounts.take(12).forEach { (sender, count) ->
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
                                    applyResult = null
                                }
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                includeOtherSenders = !includeOtherSenders
                                applyResult = null
                            }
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
                                onCheckedChange = {
                                    includeOtherSenders = it
                                    applyResult = null
                                }
                            )
                        }
                    }
                }
            }

            // Step 4: Learn on device
            val learnStepNumber = if (hasSenders) 4 else 3
            val needsSenderSelection = hasSenders && selectedSenders.isEmpty() && !includeOtherSenders
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Step $learnStepNumber · Learn on device",
                    style = Typography.Body.MediumMl,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (needsSenderSelection) {
                    Text(
                        text = "Pick your sender name in Step 3 (or turn on \"Also learn from other senders\") to continue.",
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = {
                        val scan = scanResult ?: return@Button
                        scope.launch {
                            isLearning = true
                            learnError = null
                            applyResult = null
                            try {
                                val res = withContext(Dispatchers.IO) {
                                    val learned = TypingStyleLearner.extractLearnedData(
                                        scan = scan,
                                        selectedSenders = selectedSenders,
                                        includeOtherSenders = includeOtherSenders,
                                        locale = selectedLocale
                                    )
                                    TypingStyleLearner.applyToUserHistory(context, selectedLocale, learned)
                                }
                                if (res.saved) {
                                    applyResult = res
                                    appliedLanguageName = selectedLanguageName
                                } else {
                                    learnError = res.errorMessage ?: "Could not save learned words to typing history."
                                }
                            } catch (e: Exception) {
                                learnError = e.message ?: "Failed to update typing history."
                            } finally {
                                isLearning = false
                            }
                        }
                    },
                    enabled = scanResult != null && !isScanning && !isLearning && !needsSenderSelection,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLearning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Learning on device…", style = Typography.Body.Medium)
                    } else {
                        Text("Learn on device", style = Typography.Body.Medium)
                    }
                }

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

                applyResult?.let { res ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Learned ${res.wordsLearned} words and ${res.bigramsLearned} next-word pairs into $appliedLanguageName. Everything stayed offline on your device.",
                            style = Typography.SmallMl,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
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
