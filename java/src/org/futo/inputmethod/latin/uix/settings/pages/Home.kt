package org.futo.inputmethod.latin.uix.settings.pages

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import org.futo.inputmethod.engine.IMESettingsMenu
import org.futo.inputmethod.latin.ATLCompat
import org.futo.inputmethod.latin.BuildConfig
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.LocalNavController
import org.futo.inputmethod.latin.uix.SYSTEM_VOICE_INPUT_PACKAGE
import org.futo.inputmethod.latin.uix.TextEditPopupActivity
import org.futo.inputmethod.latin.uix.USE_SYSTEM_VOICE_INPUT
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.UserSetting
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.render
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.settings.userSettingDecorationOnly
import org.futo.inputmethod.latin.uix.settings.userSettingNavigationItem
import org.futo.inputmethod.latin.uix.settings.userSettingSection
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.updates.openHarfReleases

val HomeScreenLite = UserSettingsMenu(
    title = R.string.settings_home_title,
    navPath = "home", registerNavPath = false,
    settings = listOf(
        userSettingDecorationOnly {
            val context = LocalContext.current
            if(ATLCompat.IsATL) {
                NavigationItem(
                    title = "Launch keyboard (window)",
                    style = NavigationItemStyle.Misc,
                    navigate = { ATLCompat.launchKeyboard(context, false) }
                )
                NavigationItem(
                    title = "Launch keyboard (layershell)",
                    style = NavigationItemStyle.Misc,
                    navigate = { ATLCompat.launchKeyboard(context, true) }
                )
            }

        },

        userSettingNavigationItem(
            title = R.string.language_settings_title,
            subtitle = R.string.harf_home_languages_subtitle,
            style = NavigationItemStyle.HomePrimary,
            navigateTo = "languages",
            icon = R.drawable.globe
        ),

        // Only for Chinese and Japanese
        userSettingNavigationItem(
            title = R.string.language_specific_settings_title,
            style = NavigationItemStyle.HomePrimary,
            navigateTo = "ime",
            icon = R.drawable.settings
        ).copy(
            visibilityCheck = { IMESettingsMenu.visibilityCheck!!() },
            appearInSearchIfVisibilityCheckFailed = false
        ),

        userSettingSection(R.string.harf_home_section_typing),

        userSettingNavigationItem(
            title = R.string.keyboard_settings_title,
            subtitle = R.string.harf_home_layout_subtitle,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "keyboard",
            icon = R.drawable.maximize
        ),

        userSettingNavigationItem(
            title = R.string.harf_keys_title,
            subtitle = R.string.harf_home_keys_subtitle,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "keys",
            icon = R.drawable.keyboard
        ),

        userSettingNavigationItem(
            title = R.string.prediction_settings_title,
            subtitle = R.string.harf_home_suggestions_subtitle,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "predictiveText",
            icon = R.drawable.text_prediction
        ),

        userSettingNavigationItem(
            title = R.string.swipe_settings_title,
            subtitle = R.string.harf_home_swipe_subtitle,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "swipe",
            icon = R.drawable.swipe_icon
        ),

        userSettingSection(R.string.harf_home_section_look),

        userSettingNavigationItem(
            title = R.string.theme_settings_title,
            subtitle = R.string.harf_home_theme_subtitle,
            style = NavigationItemStyle.HomeTertiary,
            navigateTo = "themes",
            icon = R.drawable.themes
        ),

        userSettingNavigationItem(
            title = R.string.action_settings_title,
            subtitle = R.string.harf_home_toolbar_subtitle,
            style = NavigationItemStyle.HomeTertiary,
            navigateTo = "actions",
            icon = R.drawable.more_horizontal
        ),

        userSettingSection(R.string.harf_home_section_voice),

        UserSetting(
            name = R.string.voice_input_settings_title,
            subtitle = R.string.harf_home_voice_subtitle
        ) {
            val navController = LocalNavController.current
            val useExternal = useDataStoreValue(USE_SYSTEM_VOICE_INPUT)
            val externalPkg = useDataStoreValue(SYSTEM_VOICE_INPUT_PACKAGE)
            val name = usePackageReadableName(externalPkg)

            NavigationItem(
                title = stringResource(R.string.voice_input_settings_title),
                style = NavigationItemStyle.HomePrimary,
                subtitle = if(useExternal && name != null) {
                    stringResource(R.string.voice_input_settings_builtin_disabled_notice2, name)
                } else {
                    stringResource(R.string.harf_home_voice_subtitle)
                },
                navigate = { navController!!.navigate("voiceInput") },
                icon = painterResource(R.drawable.mic_fill)
            )
        },

        userSettingSection(R.string.harf_home_section_about),

        //if(!isPaid) {
        userSettingNavigationItem(
            title = R.string.payment_screen_short_title,
            style = NavigationItemStyle.HomePrimary,
            navigateTo = "payment",
            icon = R.drawable.dollar_sign,
        ).copy(visibilityCheck = {
            useDataStoreValue(IS_ALREADY_PAID) == false
        }, appearInSearchIfVisibilityCheckFailed = false),
        //}

        userSettingNavigationItem(
            title = R.string.harf_whats_new_title,
            subtitle = R.string.harf_whats_new_subtitle,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "whatsNew",
            icon = R.drawable.activity
        ).copy(searchTagList = listOf(R.string.harf_whats_new_tags)),

        UserSetting(
            name = R.string.harf_updates_title,
            searchTags = R.string.harf_updates_tags
        ) {
            val context = LocalContext.current
            NavigationItem(
                title = stringResource(R.string.harf_updates_title),
                subtitle = stringResource(R.string.harf_updates_subtitle, BuildConfig.VERSION_NAME),
                style = NavigationItemStyle.HomeSecondary,
                navigate = { context.openHarfReleases() },
                icon = painterResource(R.drawable.external_link)
            )
        },

        userSettingNavigationItem(
            title = R.string.misc_settings_title,
            subtitle = R.string.harf_home_backup_subtitle,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "misc",
            icon = R.drawable.copy
        ),

        userSettingNavigationItem(
            title = R.string.help_menu_title,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "help",
            icon = R.drawable.help_circle
        ),

        userSettingNavigationItem(
            title = R.string.credits_menu_title,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "credits",
            icon = R.drawable.file_text
        ),

        //if(isDeveloper || LocalInspectionMode.current) {
        userSettingNavigationItem(
            title = R.string.dev_settings_title,
            style = NavigationItemStyle.HomeTertiary,
            navigateTo = "developer",
            icon = R.drawable.code
        ).copy(visibilityCheck = {
            useDataStoreValue(IS_DEVELOPER) == true || LocalInspectionMode.current
        }),
        //}
    )
)

@Preview(showBackground = true)
@Composable
fun HomeScreen(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val isPaid = useDataStoreValue(IS_ALREADY_PAID)

    Column {
        Column(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.english_ime_settings), style = Typography.Heading.Medium, modifier = Modifier
                    .align(CenterVertically)
                    .weight(1.0f))

                Spacer(Modifier.width(4.dp))

                IconButton(onClick = {
                    navController.navigate("search")
                }) {
                    Icon(Icons.Default.Search, contentDescription = stringResource(
                        R.string.settings_search_menu_title
                    ))
                }
            }

            ConditionalWhatsNewCard(navController)
            ConditionalUnpaidNoticeWithNav(navController)

            HomeScreenLite.render(showTitle = false)


            Spacer(modifier = Modifier.height(16.dp))

            if(isPaid || LocalInspectionMode.current) {
                Text(
                    stringResource(R.string.payment_paid_version_indicator),
                    style = Typography.SmallMl,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            Text(
                "v${BuildConfig.VERSION_NAME}",
                style = Typography.Small,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))
        }
        TextButton(onClick = {
            val intent = Intent()
            intent.setClass(context, TextEditPopupActivity::class.java)
            intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            context.startActivity(intent)
        }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_try_typing_here), color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth())
        }
    }
}