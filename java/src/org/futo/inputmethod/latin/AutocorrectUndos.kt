package org.futo.inputmethod.latin

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.dataStore
import org.futo.inputmethod.latin.uix.isDeviceLocked
import org.futo.inputmethod.latin.uix.actions.IncognitoMode
import org.futo.inputmethod.latin.utils.UndoneCorrections

/** The autocorrections the user has undone, see [UndoneCorrections]. Kept on this phone. */
val HARF_UNDONE_CORRECTIONS = SettingsKey(stringPreferencesKey("harf_undone_corrections"), "")

object AutocorrectUndos {
    @OptIn(DelicateCoroutinesApi::class)
    private fun change(context: Context, edit: (String) -> String) {
        if (context.isDeviceLocked || IncognitoMode.isEnabled()) return
        GlobalScope.launch {
            context.dataStore.edit {
                val old = it[HARF_UNDONE_CORRECTIONS.key] ?: ""
                val new = edit(old)
                if (new != old) it[HARF_UNDONE_CORRECTIONS.key] = new
            }
        }
    }

    /** [learn] is false in password and other private fields, where nothing is kept. */
    @JvmStatic
    fun undone(context: Context, typed: String, corrected: String, learn: Boolean) {
        if (learn) change(context) { UndoneCorrections.undone(it, typed, corrected) }
    }

    /** The user picked [corrected] for [typed] themselves, so it may be automatic again. */
    @JvmStatic
    fun picked(context: Context, typed: String, corrected: String) {
        if (DataStoreHelper.getSetting(HARF_UNDONE_CORRECTIONS).isEmpty()) return
        change(context) { UndoneCorrections.forget(it, typed, corrected) }
    }

    @JvmStatic
    fun isOfferOnly(typed: String, corrected: String): Boolean = UndoneCorrections.isOfferOnly(
        DataStoreHelper.getSetting(HARF_UNDONE_CORRECTIONS), typed, corrected)
}
