package org.futo.inputmethod.latin.uix.settings.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import org.futo.inputmethod.latin.BuildConfig
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.settings.BottomSpacer
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.utils.WhatsNew
import org.futo.inputmethod.updates.openHarfReleases

/** Version code whose changes the user has already opened or dismissed. */
val HARF_WHATS_NEW_SEEN = SettingsKey(intPreferencesKey("harf_whats_new_seen_version"), 0)

@Preview(showBackground = true)
@Composable
fun WhatsNewScreen(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val seen = useDataStore(HARF_WHATS_NEW_SEEN)
    LaunchedEffect(Unit) { seen.setValue(BuildConfig.VERSION_CODE) }

    ScrollableList {
        ScreenTitle(stringResource(R.string.harf_whats_new_title), showBack = true, navController)

        Text(
            stringResource(R.string.harf_whats_new_version, BuildConfig.VERSION_NAME),
            style = Typography.SmallMl,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            stringArrayResource(R.array.harf_whats_new).forEach {
                Row {
                    Icon(
                        painterResource(R.drawable.check_circle),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        it,
                        style = Typography.Body.RegularMl,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        NavigationItem(
            title = stringResource(R.string.harf_whats_new_all_versions),
            style = NavigationItemStyle.ExternalLink,
            navigate = { context.openHarfReleases() }
        )

        BottomSpacer()
    }
}

/** A card on the settings home after an update. Opening or dismissing it hides it for good. */
@Composable
fun ConditionalWhatsNewCard(navController: NavHostController) {
    val context = LocalContext.current
    val seen = useDataStore(HARF_WHATS_NEW_SEEN)
    val installTimes = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).let {
                it.firstInstallTime to it.lastUpdateTime
            }
        } catch(e: Exception) {
            0L to 0L
        }
    }

    if(!WhatsNew.shouldOffer(
        BuildConfig.VERSION_CODE, seen.value, installTimes.first, installTimes.second
    )) return

    PaymentSurface(isPrimary = false) {
        PaymentSurfaceHeading(stringResource(R.string.harf_whats_new_card_title))
        ParagraphText(stringResource(R.string.harf_whats_new_version, BuildConfig.VERSION_NAME))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            TextButton(onClick = { seen.setValue(BuildConfig.VERSION_CODE) }) {
                Text(stringResource(R.string.harf_whats_new_card_dismiss))
            }
            Button(onClick = { navController.navigate("whatsNew") }) {
                Text(stringResource(R.string.harf_whats_new_card_open))
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}
