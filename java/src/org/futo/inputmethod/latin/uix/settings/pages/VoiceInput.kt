package org.futo.inputmethod.latin.uix.settings.pages

import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.content.getSystemService
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.Subtypes
import org.futo.inputmethod.latin.SubtypesSetting
import org.futo.inputmethod.latin.uix.ANIMATE_BUBBLE
import org.futo.inputmethod.latin.uix.AUDIO_FOCUS
import org.futo.inputmethod.latin.uix.CAN_EXPAND_SPACE
import org.futo.inputmethod.latin.uix.DISALLOW_SYMBOLS
import org.futo.inputmethod.latin.uix.ENABLE_SOUND
import org.futo.inputmethod.latin.uix.HARF_VOICE_AUTO_LANGUAGE
import org.futo.inputmethod.latin.uix.HARF_VOICE_SPOKEN_COMMANDS
import org.futo.inputmethod.latin.uix.HARF_VOICE_ENGINE
import org.futo.inputmethod.latin.uix.VoiceEngine
import org.futo.inputmethod.latin.uix.PREFER_BLUETOOTH
import org.futo.inputmethod.latin.uix.URDU_VOICE_SCRIPT
import org.futo.inputmethod.latin.uix.UrduVoiceScript
import org.futo.inputmethod.latin.uix.SYSTEM_VOICE_INPUT_PACKAGE
import org.futo.inputmethod.latin.uix.USE_PERSONAL_DICT
import org.futo.inputmethod.latin.uix.USE_SYSTEM_VOICE_INPUT
import org.futo.inputmethod.latin.uix.USE_VAD_AUTOSTOP
import org.futo.inputmethod.latin.uix.settings.DropDownPickerSettingItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.UserSetting
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.settings.userSettingDecorationOnly
import org.futo.inputmethod.latin.uix.settings.userSettingNavigationItem
import org.futo.inputmethod.latin.uix.settings.userSettingToggleDataStore

private val visibilityCheckNotSystemVoiceInput = @Composable {
    useDataStoreValue(USE_SYSTEM_VOICE_INPUT) == false
}

/** Urdu settings only show once an Urdu language is added. */
private val visibilityCheckUrdu = @Composable {
    val subtypes = useDataStoreValue(SubtypesSetting)
    val hasUrdu = remember(subtypes) {
        subtypes.any { Subtypes.getLocale(Subtypes.convertToSubtype(it).locale).language == "ur" }
    }
    visibilityCheckNotSystemVoiceInput() && hasUrdu
}

private data class VoiceIMEInfo(
    val builtin: Boolean,
    val name: String,
    val packageName: String,
)

@Composable
fun usePackageReadableName(pkg: String): String? {
    val context = LocalContext.current
    return remember(pkg) {
        try {
            context.packageManager.getPackageInfo(pkg, 0)
        } catch(e: Exception) {
            null
        }?.applicationInfo?.let {
            context.packageManager.getApplicationLabel(it).toString()
        }
    }
}

val VoiceInputMenu = UserSettingsMenu(
    title = R.string.voice_input_settings_title,
    navPath = "voiceInput", registerNavPath = true,
    settings = listOf(
        userSettingDecorationOnly {
            val name = usePackageReadableName(useDataStoreValue(SYSTEM_VOICE_INPUT_PACKAGE))
            Tip(stringResource(
                R.string.voice_input_settings_builtin_disabled_notice2,
                name ?: useDataStoreValue(SYSTEM_VOICE_INPUT_PACKAGE)
            ))
        }.copy(visibilityCheck = { useDataStoreValue(USE_SYSTEM_VOICE_INPUT) }),

        UserSetting(
            name = R.string.harf_voice_engine,
        ) {
            val engine = useDataStore(HARF_VOICE_ENGINE)
            val res = LocalResources.current
            val options = VoiceEngine.entries.toList()

            DropDownPickerSettingItem(
                stringResource(R.string.harf_voice_engine),
                options,
                options.find { it.id == engine.value } ?: VoiceEngine.Live,
                { engine.setValue(it.id) },
                {
                    res.getString(when (it) {
                        VoiceEngine.Live -> R.string.harf_voice_engine_live
                        VoiceEngine.Whisper -> R.string.harf_voice_engine_whisper
                    })
                }
            )
        }.copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingNavigationItem(
            title = R.string.harf_live_voice_languages,
            subtitle = R.string.harf_live_voice_languages_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "liveVoice"
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingToggleDataStore(
            title = R.string.harf_voice_auto_language,
            subtitle = R.string.harf_voice_auto_language_subtitle,
            setting = HARF_VOICE_AUTO_LANGUAGE
        ).copy(
            searchTagList = listOf(R.string.harf_voice_auto_language_tags),
            visibilityCheck = visibilityCheckUrdu,
            appearInSearchIfVisibilityCheckFailed = false
        ),

        UserSetting(
            name = R.string.voice_input_settings_urdu_script,
        ) {
            val script = useDataStore(URDU_VOICE_SCRIPT)
            val res = LocalResources.current
            // An Urdu keyboard picks its own script; this is for the other keyboards, where
            // "follow keyboard" and "Urdu" come to the same thing.
            val options = listOf(UrduVoiceScript.Urdu, UrduVoiceScript.Roman)

            DropDownPickerSettingItem(
                stringResource(R.string.voice_input_settings_urdu_script),
                options,
                options.find { it.id == script.value } ?: UrduVoiceScript.Urdu,
                { script.setValue(it.id) },
                {
                    res.getString(
                        if (it == UrduVoiceScript.Roman) R.string.voice_input_settings_urdu_script_roman
                        else R.string.voice_input_settings_urdu_script_urdu
                    )
                }
            )
        }.copy(
            visibilityCheck = visibilityCheckUrdu,
            appearInSearchIfVisibilityCheckFailed = false
        ),

        userSettingToggleDataStore(
            title = R.string.harf_voice_spoken_commands,
            subtitle = R.string.harf_voice_spoken_commands_subtitle,
            setting = HARF_VOICE_SPOKEN_COMMANDS
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingToggleDataStore(
            title = R.string.voice_input_settings_use_personal_dict,
            subtitle = R.string.voice_input_settings_use_personal_dict_subtitle,
            setting = USE_PERSONAL_DICT
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingToggleDataStore(
            title = R.string.voice_input_settings_autostop_vad,
            subtitle = R.string.voice_input_settings_autostop_vad_subtitle,
            setting = USE_VAD_AUTOSTOP
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingNavigationItem(
            title = R.string.harf_voice_more,
            subtitle = R.string.harf_voice_more_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "voiceInputMore"
        )
    )
)

val VoiceInputMoreMenu = UserSettingsMenu(
    title = R.string.harf_voice_more,
    navPath = "voiceInputMore", registerNavPath = true,
    settings = listOf(
        userSettingToggleDataStore(
            title = R.string.voice_input_settings_indication_sounds,
            subtitle = R.string.voice_input_settings_indication_sounds_subtitle,
            setting = ENABLE_SOUND
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingToggleDataStore(
            title = R.string.voice_input_settings_animate_bubble,
            subtitle = R.string.voice_input_settings_animate_bubble_subtitle,
            setting = ANIMATE_BUBBLE
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingToggleDataStore(
            title = R.string.voice_input_settings_long_form,
            subtitle = R.string.voice_input_settings_long_form_subtitle,
            setting = CAN_EXPAND_SPACE
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingToggleDataStore(
            title = R.string.voice_input_settings_suppress_symbols,
            setting = DISALLOW_SYMBOLS
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingToggleDataStore(
            title = R.string.voice_input_settings_use_bluetooth_mic,
            subtitle = R.string.voice_input_settings_use_bluetooth_mic_subtitle,
            setting = PREFER_BLUETOOTH
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingToggleDataStore(
            title = R.string.voice_input_settings_audio_focus,
            subtitle = R.string.voice_input_settings_audio_focus_subtitle,
            setting = AUDIO_FOCUS
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        userSettingNavigationItem(
            title = R.string.voice_input_settings_change_models,
            subtitle = R.string.voice_input_settings_change_models_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "languages"
        ).copy(visibilityCheck = visibilityCheckNotSystemVoiceInput),

        UserSetting(
            name = R.string.voice_input_settings_backend_system,
            searchTagList = listOf(
                R.string.voice_input_settings_disable_builtin_voice_input,
                R.string.voice_input_settings_disable_builtin_voice_input_subtitle
            )
        ) {
            val useExternal = useDataStore(USE_SYSTEM_VOICE_INPUT)
            val externalPkg = useDataStore(SYSTEM_VOICE_INPUT_PACKAGE)

            val context = LocalContext.current
            val res = LocalResources.current
            val options = remember(externalPkg.value) {
                val imm = context.getSystemService<InputMethodManager>()!!
                buildList {
                    add(VoiceIMEInfo(true, "", ""))
                    addAll(imm.enabledInputMethodList.filter { im ->
                        im.packageName == externalPkg.value ||
                            (0 until im.subtypeCount).map { im.getSubtypeAt(it) }
                                .any { it.mode.lowercase() == "voice" }
                    }.map {
                        VoiceIMEInfo(false, it.loadLabel(context.packageManager)?.toString() ?: it.packageName, it.packageName)
                    })
                }
            }

            val currOption = remember(externalPkg.value) {
                if(externalPkg.value == "") options[0] else
                options.find { it.packageName == externalPkg.value }
            }


            DropDownPickerSettingItem(
                stringResource(R.string.voice_input_settings_backend_system),
                options,
                currOption,
                {
                    useExternal.setValue(!it.builtin)
                    externalPkg.setValue(it.packageName ?: "")
                },
                {
                    if(it.builtin) res.getString(R.string.voice_input_settings_backend_system_internal)
                    else it.name
                }
            )

            if(useExternal.value && externalPkg.value.isNotEmpty()) {
                val privacyWhitelist = listOf(
                    "org.futo.voiceinput",
                    "org.futo.voiceinput.dev",
                    "dev.notune.transcribe",
                    "dev.soupslurpr.transcribro"
                )

                if(!privacyWhitelist.contains(externalPkg.value))
                    Tip(stringResource(R.string.voice_input_settings_backend_system_external_warning,
                        currOption?.name ?: externalPkg.value))
            }
        }
    )
)
