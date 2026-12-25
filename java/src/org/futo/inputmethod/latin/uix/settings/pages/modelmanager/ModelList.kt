package org.futo.inputmethod.latin.uix.settings.pages.modelmanager

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.FileKind
import org.futo.inputmethod.latin.uix.USE_TRANSFORMER_FINETUNING
import org.futo.inputmethod.latin.uix.settings.BottomSpacer
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.SettingItem
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.settings.useResumeCount
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.uix.urlEncode
import org.futo.inputmethod.latin.xlm.MODEL_OPTION_KEY
import org.futo.inputmethod.latin.xlm.ModelInfo
import org.futo.inputmethod.latin.xlm.ModelPaths
import org.futo.inputmethod.updates.openURI
import java.io.File
import java.util.Locale

/** Model metadata may say "en" or "en-US", while the choice is saved per plain language code. */
internal fun ModelInfo.languageCodes(): List<String> =
    languages.map { it.split('-', '_')[0].lowercase() }.distinct()

internal fun ModelInfo.supportsLanguage(language: String): Boolean =
    languageCodes().contains(language.lowercase())

private data class ModelRow(val file: File, val info: ModelInfo?, val size: Long)

@Composable
private fun ModelItem(
    navController: NavHostController,
    row: ModelRow,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val context = LocalContext.current
    val finetuningEnabled = useDataStoreValue(USE_TRANSFORMER_FINETUNING)
    var menuOpen by remember { mutableStateOf(false) }

    val usable = row.info != null && !row.info.isUnsupported()
    val learned = (row.info?.finetune_count ?: 0) > 0

    SettingItem(
        title = row.info?.name?.trim() ?: row.file.nameWithoutExtension,
        subtitle = listOfNotNull(
            humanReadableByteCountSI(row.size),
            when {
                row.info == null -> stringResource(R.string.harf_models_damaged)
                !usable -> stringResource(R.string.harf_models_unsupported)
                learned -> stringResource(R.string.harf_models_learned)
                else -> null
            }
        ).joinToString("\n"),
        onClick = if(usable) onSelect else null,
        icon = { RadioButton(selected = selected, onClick = null, enabled = usable) }
    ) {
        IconButton(onClick = { menuOpen = true }) {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.harf_language_more_options)
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.harf_models_export)) },
                onClick = {
                    menuOpen = false
                    if(learned) {
                        navController.navigate("modelExport/${row.file.absolutePath.urlEncode()}")
                    } else {
                        triggerModelExport(context, row.file)
                    }
                }
            )
            if(usable && finetuningEnabled) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.harf_models_finetune)) },
                    onClick = {
                        menuOpen = false
                        navController.navigate("finetune/${row.file.absolutePath.urlEncode()}")
                    }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.harf_models_delete)) },
                onClick = {
                    menuOpen = false
                    navController.navigate("modelDelete/${row.file.absolutePath.urlEncode()}")
                }
            )
        }
    }
}

/**
 * Smart suggestion files. Tap one to use it; export and delete are in its menu.
 *
 * @param language plain language code to pick a file for, or null to show every file
 */
@Preview(showBackground = true)
@Composable
fun ModelListScreen(
    navController: NavHostController = rememberNavController(),
    language: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val choices = useDataStoreValue(MODEL_OPTION_KEY)

    val rows = if(LocalInspectionMode.current) {
        PreviewModels.map { ModelRow(File(it.path), it, 64_000_000L) }
    } else {
        remember(useResumeCount(), choices) {
            ModelPaths.getModels(context).map {
                ModelRow(it.path, it.loadDetails(), it.path.length())
            }.sortedBy { it.info?.name ?: it.file.name }
        }
    }

    fun isChosen(row: ModelRow, language: String) =
        choices.contains("$language:${row.file.nameWithoutExtension}")

    val shown = rows.filter {
        // An added file can be used for a language that its own details don't mention
        language == null || it.info?.supportsLanguage(language) == true || isChosen(it, language)
    }

    ScrollableList {
        ScreenTitle(
            stringResource(R.string.harf_language_suggestions).let {
                if(language == null) it else "$it · ${Locale(language).displayLanguage}"
            },
            showBack = true,
            navController
        )

        if(shown.isEmpty()) {
            Tip(stringResource(R.string.harf_models_none))
        } else {
            Text(
                stringResource(R.string.harf_models_pick_hint),
                style = Typography.SmallMl,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        shown.forEach { row ->
            val languages = language?.let { listOf(it) } ?: row.info?.languageCodes() ?: listOf()
            ModelItem(
                navController = navController,
                row = row,
                selected = if(language != null) {
                    isChosen(row, language)
                } else {
                    choices.any { it.substringAfter(':') == row.file.nameWithoutExtension }
                },
                onSelect = {
                    scope.launch {
                        languages.forEach { ModelPaths.updateModelOption(context, it, row.file) }
                    }
                }
            )
        }

        NavigationItem(
            title = stringResource(R.string.language_settings_import_resource_from_file),
            style = NavigationItemStyle.Misc,
            navigate = { openModelImporter(context) }
        )
        NavigationItem(
            title = stringResource(R.string.language_settings_explore_transformers_online),
            style = NavigationItemStyle.ExternalLink,
            navigate = {
                context.openURI(
                    FileKind.Transformer.getAddonUrlForLocale(language?.let { Locale(it) }),
                    true
                )
            }
        )

        BottomSpacer()
    }
}
