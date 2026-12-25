package org.futo.inputmethod.latin.uix.settings.pages

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.permissions.PermissionsUtil
import org.futo.inputmethod.latin.uix.HARF_CONTACT_NAMES
import org.futo.inputmethod.latin.uix.settings.SettingToggleRaw
import org.futo.inputmethod.latin.uix.settings.UserSetting
import org.futo.inputmethod.latin.uix.settings.useDataStore

private const val ContactsPermission = Manifest.permission.READ_CONTACTS

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

private fun Context.mayReadContacts() =
    PermissionsUtil.checkAllPermissionsGranted(this, ContactsPermission)

@Composable
private fun ContactNamesToggle() {
    val context = LocalContext.current
    val (enabled, setEnabled) = useDataStore(HARF_CONTACT_NAMES)
    // Android no longer shows its question once it was refused for good.
    var blocked by rememberSaveable { mutableStateOf(false) }

    // The permission can be taken away in Android's settings, which switches this off too.
    val allowed = context.mayReadContacts()
    LaunchedEffect(enabled, allowed) {
        if (enabled && !allowed) setEnabled(false)
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        setEnabled(granted)
        blocked = !granted && context.activity()?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, ContactsPermission)
        } == false
    }

    SettingToggleRaw(
        title = stringResource(R.string.harf_contact_names_title),
        subtitle = stringResource(
            if (blocked && !allowed) R.string.harf_contact_names_blocked
            else R.string.harf_contact_names_subtitle
        ),
        enabled = enabled && allowed,
        setValue = {
            when {
                !it -> setEnabled(false)
                context.mayReadContacts() -> setEnabled(true)
                else -> launcher.launch(ContactsPermission)
            }
        }
    )
}

/** Contact names in suggestions. Asks for the contacts permission only when switched on. */
val harfContactNamesSetting: UserSetting = UserSetting(
    name = R.string.harf_contact_names_title,
    subtitle = R.string.harf_contact_names_subtitle,
    component = { ContactNamesToggle() }
)
