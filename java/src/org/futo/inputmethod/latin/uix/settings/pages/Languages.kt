package org.futo.inputmethod.latin.uix.settings.pages

import android.content.Context
import android.view.inputmethod.InputMethodSubtype
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.runBlocking
import org.futo.inputmethod.latin.HARF_OFF_SUBTYPES
import org.futo.inputmethod.latin.MultilingualBucketSetting
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.Subtypes
import org.futo.inputmethod.latin.SubtypesSetting
import org.futo.inputmethod.latin.uix.FileKind
import org.futo.inputmethod.latin.uix.ResourceHelper
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.icon
import org.futo.inputmethod.latin.uix.HARF_KEYBOARD_LANGUAGE_WINS
import org.futo.inputmethod.latin.uix.namePreferenceKeyFor
import org.futo.inputmethod.latin.uix.settings.BottomSpacer
import org.futo.inputmethod.latin.uix.settings.LocalDataStoreCache
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.Route
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.SectionTitle
import org.futo.inputmethod.latin.uix.settings.SettingToggleRaw
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.pages.modelmanager.humanReadableByteCountSI
import org.futo.inputmethod.latin.uix.settings.pages.modelmanager.openModelImporter
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.settings.useResumeCount
import org.futo.inputmethod.latin.uix.settings.userSettingNavigationItem
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.uix.theme.UixThemeWrapper
import org.futo.inputmethod.latin.uix.theme.presets.DynamicDarkTheme
import org.futo.inputmethod.latin.utils.Dictionaries
import org.futo.inputmethod.latin.utils.LanguageToggle
import org.futo.inputmethod.latin.utils.SubtypeLocaleUtils
import org.futo.inputmethod.latin.utils.WhisperFileInfo
import org.futo.inputmethod.latin.xlm.ModelPaths
import org.futo.inputmethod.updates.openURI
import java.io.File
import java.util.Locale

private val InputMethodSubtype.layoutSetName
    get() = SubtypeLocaleUtils.getKeyboardLayoutSetName(this)

@StringRes
private fun FileKind.plainName(): Int = when(this) {
    FileKind.VoiceInput -> R.string.harf_language_voice
    FileKind.Transformer -> R.string.harf_language_suggestions
    FileKind.Dictionary -> R.string.harf_language_words
    FileKind.Invalid -> R.string.file_kind_invalid_file
}

/** What a language uses for one job, e.g. "Whisper small" and "252.0 MB". */
data class LanguageResource(val name: String, val sizeBytes: Long?) {
    @Composable
    fun describe(): String = sizeBytes?.let {
        stringResource(R.string.harf_language_resource_name_and_size, name, humanReadableByteCountSI(it))
    } ?: name
}

data class LanguageDetails(
    val name: String,
    val layouts: List<Pair<InputMethodSubtype, String>>,
    val words: LanguageResource?,
    val suggestions: LanguageResource?,
    val voice: LanguageResource?
)

private fun Context.importedName(kind: FileKind, locale: Locale): String? =
    ResourceHelper.findKeyForLocaleAndKind(this, locale, kind)?.let {
        getSetting(kind.namePreferenceKeyFor(it), "").trim().ifEmpty { null }
    }

private fun Context.findVoice(locale: Locale): LanguageResource? {
    val file = ResourceHelper.findFileForKind(this, locale, FileKind.VoiceInput)
        ?: return ResourceHelper.BuiltInVoiceInputFallbacks[locale.language]?.let {
            LanguageResource(getString(R.string.language_settings_resource_builtin_dictionary_name), null)
        }

    val name = importedName(FileKind.VoiceInput, locale)
        ?: try {
            file.inputStream().use { WhisperFileInfo.readName(it) }
        } catch(e: Exception) {
            null
        }
        ?: getString(R.string.harf_language_resource_added)

    return LanguageResource(name, file.length())
}

private fun Context.findWords(locale: Locale): LanguageResource? {
    val file: File? = ResourceHelper.findFileForKind(this, locale, FileKind.Dictionary)
    if(file != null) {
        return LanguageResource(
            importedName(FileKind.Dictionary, locale) ?: getString(R.string.harf_language_resource_added),
            file.length()
        )
    }

    return Dictionaries.getDictionaryIfExists(this, locale, Dictionaries.DictionaryKind.Any)?.let {
        LanguageResource(getString(R.string.language_settings_resource_builtin_dictionary_name), it.mLength)
    }
}

private fun Context.findSuggestions(locale: Locale): LanguageResource? {
    val model = runBlocking { ModelPaths.getModelOptions(this@findSuggestions) }[locale.language]
        ?: return null
    val details = model.loadDetails() ?: return null

    return LanguageResource(
        details.name.trim() + if(details.isUnsupported()) {
            " " + getString(R.string.language_settings_resource_unsupported_indicator)
        } else {
            ""
        },
        model.path.length()
    )
}

/** Reads files, so it is remembered until a setting changes or the screen comes back to the front. */
@Composable
private fun useLanguageDetails(key: String, subtypes: List<InputMethodSubtype>): LanguageDetails {
    val context = LocalContext.current
    return remember(key, subtypes, LocalDataStoreCache.current?.currPreferences, useResumeCount()) {
        val locale = Subtypes.getLocale(key)
        LanguageDetails(
            name = Subtypes.getName(subtypes.first()),
            layouts = subtypes.map { it to Subtypes.getLayoutName(context, it.layoutSetName) },
            words = context.findWords(locale),
            suggestions = context.findSuggestions(locale),
            voice = context.findVoice(locale)
        )
    }
}

@Composable
private fun useAllLanguages(): Map<String, List<InputMethodSubtype>> {
    val on = useDataStoreValue(SubtypesSetting)
    val off = useDataStoreValue(HARF_OFF_SUBTYPES)
    return remember(on, off) { Subtypes.layoutsMappedByLanguage(on + off) }
}

private val CardShape = RoundedCornerShape(16.dp)

@Composable
private fun ReadyLabel(ready: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val color = if(ready) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        if(ready) {
            Icon(
                painterResource(R.drawable.check),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = Typography.SmallMl, color = color)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageCard(details: LanguageDetails, off: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(20.dp, 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1.0f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    details.name,
                    style = Typography.Heading.MediumMl,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    details.layouts.joinToString(", ") { it.second },
                    style = Typography.SmallMl,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if(off) {
                    Text(
                        stringResource(R.string.harf_languages_off),
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else FlowRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReadyLabel(details.words != null, stringResource(
                        if(details.words != null) R.string.harf_languages_typing_ready
                        else R.string.harf_languages_typing_missing
                    ))
                    ReadyLabel(details.voice != null, stringResource(
                        if(details.voice != null) R.string.harf_languages_voice_ready
                        else R.string.harf_languages_voice_missing
                    ))
                }
            }
            Spacer(Modifier.width(12.dp))
            Icon(
                Icons.Default.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddLanguageCard(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CardShape,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(20.dp, 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painterResource(R.drawable.plus_circle),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(16.dp))
            Text(
                stringResource(R.string.language_settings_add_language_button),
                style = Typography.Heading.RegularMl,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Preview
@Composable
private fun LanguageCardPreview() {
    UixThemeWrapper(colorScheme = DynamicDarkTheme.obtainColors(LocalContext.current)) {
        Column {
            LanguageCard(
                LanguageDetails(
                    name = "Language Name",
                    layouts = listOf(
                        InputMethodSubtype.InputMethodSubtypeBuilder().build() to "QWERTY",
                        InputMethodSubtype.InputMethodSubtypeBuilder().build() to "Dvorak"
                    ),
                    words = LanguageResource("Built in", 1_200_000L),
                    suggestions = null,
                    voice = null
                )
            ) { }
            AddLanguageCard { }
        }
    }
}

@Composable
fun ConfirmResourceActionDialog(
    onDismissRequest: () -> Unit,

    onExplore: () -> Unit,
    onDelete: () -> Unit,
    onImport: () -> Unit,

    resourceKind: FileKind,
    isCurrentlySet: Boolean,
    locale: Locale
) {
    val hasBuiltInFallback = if (resourceKind == FileKind.VoiceInput) {
        ResourceHelper.BuiltInVoiceInputFallbacks[locale.language] != null
    } else if (resourceKind == FileKind.Dictionary) {
        Dictionaries.getDictionaryIfExists(LocalContext.current, locale, Dictionaries.DictionaryKind.Any) != null
    } else {
        true
    }

    AlertDialog(
        icon = {
            Icon(painterResource(id = resourceKind.icon()), contentDescription = null)
        },
        title = {
            Text(text = "${stringResource(resourceKind.plainName())} · ${locale.displayLanguage}")
        },
        text = {
            if (isCurrentlySet) {
                Text(
                    text = when (resourceKind) {
                        FileKind.VoiceInput -> stringResource(R.string.language_settings_resource_voice_input_selected)
                        FileKind.Transformer -> stringResource(R.string.language_settings_resource_transformer_selected)
                        FileKind.Dictionary -> stringResource(R.string.language_settings_resource_dictionary_selected)
                        FileKind.Invalid -> ""
                    } + if (!hasBuiltInFallback) {
                        "\n\n" +
                                when (resourceKind) {
                                    FileKind.VoiceInput -> stringResource(R.string.language_settings_resource_voice_input_selected_no_default_warning)
                                    FileKind.Transformer -> stringResource(R.string.language_settings_resource_transformer_selected_no_default_warning)
                                    FileKind.Dictionary -> stringResource(R.string.language_settings_resource_dictionary_selected_no_default_warning)
                                    FileKind.Invalid -> ""
                                }
                    } else {
                        ""
                    }
                )
            } else {
                Text(
                    text = when (resourceKind) {
                        FileKind.VoiceInput -> stringResource(R.string.language_settings_resource_voice_input_selected_unset)
                        FileKind.Transformer -> stringResource(R.string.language_settings_resource_transformer_selected_unset)
                        FileKind.Dictionary -> stringResource(R.string.language_settings_resource_dictionary_selected_unset)
                        FileKind.Invalid -> ""
                    }
                )
            }
        },
        onDismissRequest = {
            onDismissRequest()
        },
        confirmButton = {
            TextButton(onClick = {
                onImport()
            }) {
                Text(
                    if (isCurrentlySet) {
                        stringResource(R.string.language_settings_resource_replace_button)
                    } else {
                        stringResource(R.string.language_settings_resource_import_file_button)
                    }
                )
            }
        },
        dismissButton = {
            if (isCurrentlySet) {
                TextButton(onClick = { onDelete() }) {
                    if (hasBuiltInFallback) {
                        Text(stringResource(R.string.language_settings_resource_revert_to_default_button))
                    } else {
                        Text(stringResource(R.string.language_settings_resource_remove_button))
                    }

                }
            } else {
                TextButton(onClick = { onExplore() }) {
                    Text(stringResource(R.string.language_settings_resource_explore_online_button))
                }
            }
        }
    )
}


@Composable
fun ConfirmDeleteLanguageDialog(
    onDismissRequest: () -> Unit,
    onDelete: () -> Unit,
    locale: Locale
) {
    AlertDialog(
        icon = {
            Icon(painterResource(id = R.drawable.trash), contentDescription = null)
        },
        title = {
            Text(
                text = stringResource(
                    R.string.language_settings_remove_language_title,
                    locale.displayLanguage
                )
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.language_settings_remove_language_body,
                    locale.displayLanguage
                )
            )
        },
        onDismissRequest = {
            onDismissRequest()
        },
        confirmButton = {
            TextButton(onClick = onDelete) {
                Text(stringResource(R.string.language_settings_remove_language_remove_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.language_settings_remove_language_cancel_button))
            }
        }
    )
}

val LanguageFilesMenu = UserSettingsMenu(
    title = R.string.harf_languages_files_title,
    navPath = "languageFiles", registerNavPath = true,
    settings = listOf(
        userSettingNavigationItem(
            title = R.string.language_settings_import_resource_from_file,
            style = NavigationItemStyle.Misc,
            navigate = { nav -> openModelImporter(nav.context) },
        ),
        userSettingNavigationItem(
            title = R.string.harf_languages_files_manage_suggestions,
            subtitle = R.string.harf_languages_files_manage_suggestions_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "models",
        ),
        userSettingNavigationItem(
            title = R.string.language_settings_explore_voice_input_models_online,
            style = NavigationItemStyle.ExternalLink,
            navigate = { nav ->
                nav.context.openURI(FileKind.VoiceInput.getAddonUrlForLocale(null), true)
            },
        ),
        userSettingNavigationItem(
            title = R.string.language_settings_explore_dictionaries_online,
            style = NavigationItemStyle.ExternalLink,
            navigate = { nav ->
                nav.context.openURI(FileKind.Dictionary.getAddonUrlForLocale(null), true)
            },
        ),
        userSettingNavigationItem(
            title = R.string.language_settings_explore_transformers_online,
            style = NavigationItemStyle.ExternalLink,
            navigate = { nav ->
                nav.context.openURI(FileKind.Transformer.getAddonUrlForLocale(null), true)
            },
        )
    )
)

private val languageFilesItem = userSettingNavigationItem(
    title = R.string.harf_languages_files_title,
    subtitle = R.string.harf_languages_files_subtitle,
    style = NavigationItemStyle.Misc,
    navigateTo = "languageFiles",
)

// Search results for the languages screen
val LanguageSettingsLite = UserSettingsMenu(
    title = R.string.language_settings_title,
    navPath = "languages", registerNavPath = false,
    settings = listOf(
        userSettingNavigationItem(
            title = R.string.language_settings_add_language_button,
            style = NavigationItemStyle.Misc,
            navigateTo = "addLanguage",
        ),
        userSettingNavigationItem(
            title = R.string.language_settings_manage_languages_title,
            subtitle = R.string.language_settings_manage_languages_subtitle,
            navigateTo = "languages",
            style = NavigationItemStyle.Misc
        ).copy(searchTagList = listOf(R.string.harf_languages_manage_tags)),
        languageFilesItem
    )
)

@Preview(showBackground = true)
@Composable
fun LanguagesScreen(navController: NavHostController = rememberNavController()) {
    val languages = useAllLanguages()
    val keys = remember(languages) { languages.keys.sorted() }
    val on = useDataStoreValue(SubtypesSetting)
    val languagesOn = remember(on) { on.map { LanguageToggle.languageOf(it) }.toSet() }
    val keyboardWins = useDataStore(HARF_KEYBOARD_LANGUAGE_WINS)

    LazyColumn {
        item {
            ScreenTitle(
                stringResource(R.string.language_settings_title),
                showBack = true,
                navController
            )
            Text(
                stringResource(R.string.harf_languages_intro),
                style = Typography.SmallMl,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp)
            )
        }

        items(keys, key = { it }) { key ->
            LanguageCard(useLanguageDetails(key, languages[key]!!), off = key !in languagesOn) {
                navController.navigate(Route.Language(key))
            }
        }

        item {
            AddLanguageCard { navController.navigate("addLanguage") }
            Spacer(Modifier.padding(8.dp))
            if(keys.size > 1) {
                SettingToggleRaw(
                    title = stringResource(R.string.harf_languages_keyboard_wins),
                    subtitle = stringResource(R.string.harf_languages_keyboard_wins_subtitle),
                    enabled = keyboardWins.value,
                    setValue = { keyboardWins.setValue(it) }
                )
            }
            languageFilesItem.component()
            BottomSpacer()
        }
    }
}

@Composable
private fun LayoutChip(name: String, isCustom: Boolean, canRemove: Boolean, onRemoveOrEdit: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val hasMenu = isCustom || canRemove

    Box {
        InputChip(
            selected = true,
            onClick = { menuOpen = hasMenu },
            label = { Text(name, style = Typography.SmallMl) },
            trailingIcon = if(hasMenu) {
                {
                    Icon(
                        if(isCustom) Icons.Default.MoreVert else Icons.Default.Clear,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                null
            }
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = {
                    Text(stringResource(
                        if(isCustom) R.string.harf_language_layout_edit
                        else R.string.harf_language_layout_remove
                    ))
                },
                onClick = {
                    menuOpen = false
                    onRemoveOrEdit()
                }
            )
        }
    }
}

@Composable
private fun LanguageResourceItem(
    kind: FileKind,
    @StringRes about: Int,
    resource: LanguageResource?,
    onClick: () -> Unit
) {
    NavigationItem(
        title = stringResource(kind.plainName()),
        subtitle = stringResource(about) + "\n" +
                (resource?.describe() ?: stringResource(R.string.harf_language_resource_missing)),
        style = NavigationItemStyle.Misc,
        icon = painterResource(kind.icon()),
        navigate = onClick
    )
}

/** One language: its layouts and what it uses for spelling, suggestions and voice. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageScreen(navController: NavHostController, key: String) {
    val context = LocalContext.current
    val languages = useAllLanguages()
    val multilingualBucket = useDataStore(MultilingualBucketSetting)

    var menuOpen by remember { mutableStateOf(false) }
    var confirmingRemoval by remember { mutableStateOf(false) }
    var openResource by remember { mutableStateOf<FileKind?>(null) }

    // Empty for a moment after the language was removed, while this page closes
    val subtypes = languages[key] ?: return
    val locale = remember(key) { Subtypes.getLocale(key) }
    val details = useLanguageDetails(key, subtypes)
    val on = useDataStoreValue(SubtypesSetting)
    val isOn = on.any { LanguageToggle.languageOf(it) == key }
    val isOnlyOne = isOn && on.all { LanguageToggle.languageOf(it) == key }

    openResource?.let { kind ->
        ConfirmResourceActionDialog(
            onDismissRequest = { openResource = null },
            onExplore = {
                context.openURI(kind.getAddonUrlForLocale(locale), true)
                openResource = null
            },
            onDelete = {
                ResourceHelper.deleteResourceForLanguage(context, kind, locale)
                openResource = null
            },
            onImport = {
                openModelImporter(context)
                openResource = null
            },
            resourceKind = kind,
            locale = locale,
            isCurrentlySet = ResourceHelper.findFileForKind(context, locale, kind) != null
        )
    }

    if(confirmingRemoval) {
        ConfirmDeleteLanguageDialog(
            locale = locale,
            onDelete = {
                confirmingRemoval = false
                subtypes.forEach { Subtypes.removeLanguage(context, it) }
                if(multilingualBucket.value.contains(key)) {
                    multilingualBucket.setValue(multilingualBucket.value - key)
                }
                navController.navigateUp()
            },
            onDismissRequest = { confirmingRemoval = false }
        )
    }

    ScrollableList {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1.0f)) {
                ScreenTitle(details.name, showBack = true, navController)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.harf_language_more_options)
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.harf_language_remove)) },
                        leadingIcon = {
                            Icon(painterResource(R.drawable.trash), contentDescription = null)
                        },
                        onClick = {
                            menuOpen = false
                            confirmingRemoval = true
                        }
                    )
                }
            }
        }

        SettingToggleRaw(
            title = stringResource(R.string.harf_language_on),
            subtitle = stringResource(
                if(isOnlyOne) R.string.harf_language_on_only_one
                else R.string.harf_language_on_subtitle
            ),
            enabled = isOn,
            disabled = isOnlyOne,
            setValue = { Subtypes.setLanguageEnabled(context, key, it) }
        )

        if(details.words == null) {
            Tip(stringResource(R.string.language_settings_warning_language_has_no_dict))
        }

        SectionTitle(stringResource(R.string.harf_language_layouts))
        FlowRow(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            details.layouts.forEach { (subtype, layoutName) ->
                val customIndex = subtype.layoutSetName.takeIf { it.startsWith("custom") }
                    ?.removePrefix("custom")?.toIntOrNull()
                LayoutChip(
                    name = layoutName,
                    isCustom = customIndex != null,
                    canRemove = details.layouts.size > 1
                ) {
                    if(customIndex != null) {
                        navController.navigate(Route.DevLayoutEdit(customIndex))
                    } else {
                        Subtypes.removeLanguage(context, subtype)
                    }
                }
            }
            AssistChip(
                onClick = {
                    navController.navigate(
                        Route.AddLayout(locale.toLanguageTag(), fromLanguagePage = true)
                    )
                },
                label = {
                    Text(stringResource(R.string.harf_language_add_layout), style = Typography.SmallMl)
                },
                leadingIcon = {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )
        }

        SectionTitle(stringResource(R.string.harf_language_whats_installed))
        LanguageResourceItem(
            FileKind.Dictionary, R.string.harf_language_words_about, details.words
        ) { openResource = FileKind.Dictionary }
        LanguageResourceItem(
            FileKind.Transformer, R.string.harf_language_suggestions_about, details.suggestions
        ) { navController.navigate(Route.LanguageModels(locale.language)) }
        LanguageResourceItem(
            FileKind.VoiceInput, R.string.harf_language_voice_about, details.voice
        ) { openResource = FileKind.VoiceInput }

        Spacer(Modifier.padding(8.dp))
        SettingToggleRaw(
            title = stringResource(R.string.harf_language_mix),
            subtitle = stringResource(R.string.harf_language_mix_subtitle),
            enabled = multilingualBucket.value.contains(key),
            setValue = { to ->
                multilingualBucket.setValue(
                    if(to) multilingualBucket.value + key else multilingualBucket.value - key
                )
            }
        )

        BottomSpacer()
    }
}
