package org.futo.inputmethod.latin.uix.settings.pages

import org.futo.inputmethod.latin.uix.HARF_SUGGEST_MATHS
import org.futo.inputmethod.latin.uix.HARF_SUGGEST_TIME
import org.futo.inputmethod.latin.uix.HARF_SUGGEST_DATES
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.settings.Settings
import org.futo.inputmethod.latin.uix.HARF_STRIP_ANIMATION
import org.futo.inputmethod.latin.uix.SHOW_EMOJI_SUGGESTIONS
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.UserSetting
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.settings.useSharedPrefsBool
import org.futo.inputmethod.latin.uix.settings.userSettingNavigationItem
import org.futo.inputmethod.latin.uix.settings.userSettingSection
import org.futo.inputmethod.latin.uix.settings.userSettingToggleDataStore
import org.futo.inputmethod.latin.uix.settings.userSettingToggleSharedPrefs
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.utils.AutocorrectStrength
import org.futo.inputmethod.latin.xlm.AutocorrectThresholdSetting
import kotlin.math.roundToInt

private val visibilityCheckLMEnabled = @Composable {
    useSharedPrefsBool(Settings.PREF_KEY_USE_TRANSFORMER_LM, true).value
}

@Composable
private fun AutocorrectStrengthSlider() {
    val threshold = useDataStore(AutocorrectThresholdSetting)
    val savedLevel = AutocorrectStrength.fromThreshold(threshold.value)
    var position by remember(savedLevel) { mutableFloatStateOf(savedLevel.toFloat()) }

    val title = stringResource(R.string.harf_autocorrect_strength)
    val levelName = stringArrayResource(R.array.harf_autocorrect_strength_levels)[position.roundToInt()]

    // Lined up with the text of the rows around it
    Column(Modifier.fillMaxWidth().padding(start = 80.dp, end = 20.dp, top = 8.dp, bottom = 8.dp)) {
        Text(
            "$title: $levelName",
            style = Typography.Heading.RegularMl,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            stringResource(R.string.harf_autocorrect_strength_subtitle),
            style = Typography.SmallMl,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = position,
            onValueChange = { position = it },
            // Saved on release, so a value set by a developer stays until the slider is moved
            onValueChangeFinished = {
                threshold.setValue(AutocorrectStrength.toThreshold(position.roundToInt()))
            },
            valueRange = 0.0f .. AutocorrectStrength.LAST_LEVEL.toFloat(),
            steps = AutocorrectStrength.LAST_LEVEL - 1,
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = levelName
            }
        )
    }
}

/** Harf: what the strip can offer besides words. */
val HarfSuggestionsMenu = UserSettingsMenu(
    title = R.string.harf_what_to_suggest_title,
    navPath = "harfSuggestions", registerNavPath = true,
    settings = listOf(
        userSettingToggleDataStore(
            title = R.string.harf_suggest_dates_title,
            subtitle = R.string.harf_suggest_dates_subtitle,
            setting = HARF_SUGGEST_DATES
        ),

        userSettingToggleDataStore(
            title = R.string.harf_suggest_time_title,
            subtitle = R.string.harf_suggest_time_subtitle,
            setting = HARF_SUGGEST_TIME
        ),

        userSettingToggleDataStore(
            title = R.string.harf_suggest_maths_title,
            subtitle = R.string.harf_suggest_maths_subtitle,
            setting = HARF_SUGGEST_MATHS
        ),

        harfContactNamesSetting,

        userSettingToggleDataStore(
            title = R.string.typing_settings_suggest_emojis,
            subtitle = R.string.typing_settings_suggest_emojis_subtitle,
            setting = SHOW_EMOJI_SUGGESTIONS,
            icon = {
                Icon(painterResource(id = R.drawable.smile), contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f))
            }
        ),

        userSettingNavigationItem(
            title = R.string.harf_emoji_words_nav_title,
            subtitle = R.string.harf_emoji_words_nav_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "harfEmojiWords"
        ),
    )
)

val HarfYourWordsMenu = UserSettingsMenu(
    title = R.string.harf_suggestions_section_words,
    navPath = "harfYourWords", registerNavPath = true,
    settings = listOf(
        userSettingNavigationItem(
            title = R.string.edit_personal_dictionary,
            style = NavigationItemStyle.Misc,
            icon = R.drawable.book,
            navigateTo = "pdict"
        ),

        userSettingNavigationItem(
            title = R.string.prediction_settings_word_blacklist,
            style = NavigationItemStyle.Misc,
            icon = R.drawable.file_text,
            navigateTo = "blacklist"
        ),

        userSettingNavigationItem(
            title = R.string.harf_undone_title,
            subtitle = R.string.harf_undone_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "harfUndone"
        ),

        userSettingToggleSharedPrefs(
            title = R.string.use_personalized_dicts,
            subtitle = R.string.harf_personalised_summary,
            key = Settings.PREF_KEY_USE_PERSONALIZED_DICTS,
            default = {true}
        ),

        userSettingNavigationItem(
            title = R.string.language_settings_learn_typing_style,
            subtitle = R.string.language_settings_learn_typing_style_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "learnTypingStyle",
        ),
    )
)

/** Settings most people set once or never. */
val HarfAdvancedMenu = UserSettingsMenu(
    title = R.string.harf_suggestions_section_advanced,
    navPath = "harfAdvanced", registerNavPath = true,
    settings = listOf(
        userSettingToggleDataStore(
            title = R.string.keyboard_settings_show_suggestion_row,
            subtitle = R.string.keyboard_settings_show_suggestion_row_subtitle,
            setting = ActionBarDisplayedSetting,
            icon = {
                Icon(painterResource(id = R.drawable.more_horizontal), contentDescription = null)
            }
        ),

        userSettingToggleDataStore(
            title = R.string.harf_strip_animation_title,
            subtitle = R.string.harf_strip_animation_subtitle,
            setting = HARF_STRIP_ANIMATION
        ).copy(searchTagList = listOf(R.string.harf_strip_animation_tags)),

        userSettingToggleDataStore(
            title = R.string.keyboard_settings_inline_autofill,
            subtitle = R.string.keyboard_settings_inline_autofill_subtitle,
            setting = InlineAutofillSetting
        ),

        userSettingToggleSharedPrefs(
            title = R.string.prediction_settings_transformer,
            subtitle = R.string.harf_smart_suggestions_subtitle,
            key = Settings.PREF_KEY_USE_TRANSFORMER_LM,
            default = { true }
        ).copy(searchTagList = listOf(R.string.harf_smart_suggestions_tags)),

        userSettingToggleSharedPrefs(
            title = R.string.bigram_prediction,
            subtitle = R.string.bigram_prediction_summary,
            key = Settings.PREF_BIGRAM_PREDICTIONS,
            default = { booleanResource(R.bool.config_default_next_word_prediction) }
        ).copy(visibilityCheck = {
            // Opposite of visibilityCheckLMEnabled
            !useSharedPrefsBool(Settings.PREF_KEY_USE_TRANSFORMER_LM, true).value
        }),

        userSettingToggleSharedPrefs(
            title = R.string.prediction_settings_smart_keyhit_detection,
            subtitle = R.string.prediction_settings_smart_keyhit_detection_subtitle,
            key = Settings.PREF_USE_DICT_KEY_BOOSTING,
            default = {true}
        ),

        harfTapMapSetting,

        userSettingNavigationItem(
            title = R.string.prediction_settings_transformer_advanced_params,
            style = NavigationItemStyle.Misc,
            navigateTo = "advancedparams",
            icon = R.drawable.code
        ).copy(
            visibilityCheck = {
                val developer = useDataStoreValue(IS_DEVELOPER)
                visibilityCheckLMEnabled() && developer
            },
            appearInSearchIfVisibilityCheckFailed = false
        ),
    )
)

val PredictiveTextMenu = UserSettingsMenu(
    title = R.string.prediction_settings_title,
    navPath = "predictiveText", registerNavPath = true,
    settings = listOf(
        userSettingSection(R.string.harf_suggestions_section_correction),

        userSettingToggleSharedPrefs(
            title = R.string.auto_correction,
            subtitle = R.string.auto_correction_summary,
            key = Settings.PREF_AUTO_CORRECTION,
            default = {true},
            icon = {
                Icon(painterResource(id = R.drawable.icon_spellcheck), contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f))
            }
        ).copy(searchTags = R.string.auto_correction_tags),

        UserSetting(
            name = R.string.harf_autocorrect_strength,
            searchTags = R.string.harf_autocorrect_strength_tags,
            visibilityCheck = {
                val autocorrect = useSharedPrefsBool(Settings.PREF_AUTO_CORRECTION, true).value
                visibilityCheckLMEnabled() && autocorrect
            }
        ) {
            AutocorrectStrengthSlider()
        },

        userSettingToggleSharedPrefs(
            title = R.string.auto_cap,
            key = Settings.PREF_AUTO_CAP,
            default = {true},
            icon = {
                Text("Aa", style = Typography.Body.MediumMl, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f))
            }
        ),

        AutoSpaceSetting,

        userSettingSection(R.string.harf_suggestions_section_suggestions),

        userSettingToggleSharedPrefs(
            title = R.string.prefs_show_suggestions,
            subtitle = R.string.prefs_show_suggestions_summary,
            key = Settings.PREF_SHOW_SUGGESTIONS,
            default = {true}
        ),

        userSettingNavigationItem(
            title = R.string.harf_what_to_suggest_title,
            subtitle = R.string.harf_what_to_suggest_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "harfSuggestions"
        ),

        userSettingSection(R.string.harf_suggestions_section_more),

        userSettingNavigationItem(
            title = R.string.harf_suggestions_section_words,
            subtitle = R.string.harf_your_words_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "harfYourWords"
        ),

        userSettingNavigationItem(
            title = R.string.harf_suggestions_section_advanced,
            subtitle = R.string.harf_advanced_subtitle,
            style = NavigationItemStyle.Misc,
            navigateTo = "harfAdvanced"
        ),
    )
)
