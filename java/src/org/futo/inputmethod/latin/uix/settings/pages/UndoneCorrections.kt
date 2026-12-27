package org.futo.inputmethod.latin.uix.settings.pages

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import org.futo.inputmethod.latin.HARF_UNDONE_CORRECTIONS
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.SettingItem
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.utils.UndoneCorrections

/** Harf: the corrections that are only offered now, each with a button to make it automatic again. */
@Composable
fun UndoneCorrectionsScreen(navController: NavHostController = rememberNavController()) {
    val (stored, setStored) = useDataStore(
        key = HARF_UNDONE_CORRECTIONS.key, default = HARF_UNDONE_CORRECTIONS.default)
    val pairs = UndoneCorrections.parse(stored).filter { it.isOffOnly }

    ScrollableList {
        ScreenTitle(stringResource(R.string.harf_undone_title), showBack = true, navController)
        Tip(stringResource(
            if (pairs.isEmpty()) R.string.harf_undone_none else R.string.harf_undone_explained))
        pairs.forEach { pair ->
            SettingItem(
                title = stringResource(R.string.harf_undone_pair, pair.typed, pair.corrected)
            ) {
                IconButton(onClick = {
                    setStored(UndoneCorrections.forget(stored, pair.typed, pair.corrected))
                }) {
                    Icon(Icons.Default.Clear,
                        contentDescription = stringResource(R.string.harf_undone_remove))
                }
            }
        }
    }
}
