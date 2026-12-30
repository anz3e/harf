package org.futo.inputmethod.latin.uix.settings.pages

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.Subtypes
import org.futo.inputmethod.latin.SubtypesSetting
import org.futo.inputmethod.latin.tinyasr.TinyAsrStore
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.SectionTitle
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.settings.userSettingDecorationOnly
import org.futo.inputmethod.latin.utils.TinyAsrPacks
import org.futo.inputmethod.updates.openURI
import java.util.Locale

private fun languageNames(pack: TinyAsrPacks.Pack): String {
    val inUse = Locale.getDefault()
    return pack.codes
        .map { Locale.forLanguageTag(it.substringBefore('-').substringBefore('_')).getDisplayLanguage(inUse) }
        .distinct()
        .joinToString(", ")
}

private fun addFile(context: Context, uri: Uri): String {
    val pack = try {
        context.contentResolver.openInputStream(uri)?.use { TinyAsrStore.add(context, it) }
    } catch (e: Exception) {
        null
    }
    return if (pack == null) context.getString(R.string.harf_live_voice_add_failed)
    else context.getString(R.string.harf_live_voice_added, languageNames(pack))
}

@Composable
private fun LiveVoicePacks() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var changes by remember { mutableIntStateOf(0) }
    var removing by remember { mutableStateOf<TinyAsrPacks.Pack?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val message = withContext(Dispatchers.IO) { addFile(context, uri) }
            changes++
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    val subtypes = useDataStoreValue(SubtypesSetting)
    val keyboardPacks = remember(subtypes) {
        subtypes.mapNotNull {
            val locale = Subtypes.getLocale(Subtypes.convertToSubtype(it).locale)
            TinyAsrPacks.choose(locale.language, locale.script, locale.country)?.pack
        }.distinct()
    }
    val others = remember(keyboardPacks) { TinyAsrPacks.all.filter { it !in keyboardPacks } }

    NavigationItem(
        title = stringResource(R.string.harf_live_voice_add),
        subtitle = stringResource(R.string.harf_live_voice_add_subtitle),
        style = NavigationItemStyle.Misc,
        navigate = { picker.launch(arrayOf("*/*")) }
    )

    @Composable
    fun row(pack: TinyAsrPacks.Pack) {
        val builtIn = remember(pack) { TinyAsrStore.isBuiltIn(context, pack) }
        val added = remember(pack, changes) { !builtIn && TinyAsrStore.isAvailable(context, pack) }
        NavigationItem(
            title = languageNames(pack),
            subtitle = when {
                builtIn -> stringResource(R.string.harf_live_voice_built_in)
                added -> stringResource(R.string.harf_live_voice_installed)
                else -> stringResource(R.string.harf_live_voice_download, pack.downloadBytes / 1_000_000)
            },
            style = NavigationItemStyle.MiscNoArrow,
            navigate = {
                when {
                    builtIn -> {}
                    added -> removing = pack
                    else -> context.openURI(pack.downloadUrl, true)
                }
            }
        )
    }

    if (keyboardPacks.isNotEmpty()) {
        SectionTitle(stringResource(R.string.harf_live_voice_your_languages))
        keyboardPacks.forEach { row(it) }
    }
    SectionTitle(stringResource(R.string.harf_live_voice_other_languages))
    others.forEach { row(it) }

    removing?.let { pack ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(languageNames(pack)) },
            text = { Text(stringResource(R.string.harf_live_voice_remove_question)) },
            confirmButton = {
                TextButton(onClick = {
                    TinyAsrStore.remove(context, pack)
                    removing = null
                    changes++
                }) { Text(stringResource(R.string.harf_live_voice_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }
}

val LiveVoiceMenu = UserSettingsMenu(
    title = R.string.harf_live_voice_languages,
    navPath = "liveVoice", registerNavPath = true,
    settings = listOf(
        userSettingDecorationOnly { Tip(stringResource(R.string.harf_live_voice_tip)) },
        userSettingDecorationOnly { LiveVoicePacks() }
    )
)
