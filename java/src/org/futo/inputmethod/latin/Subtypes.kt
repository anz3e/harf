package org.futo.inputmethod.latin

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import android.view.inputmethod.InputMethodSubtype.InputMethodSubtypeBuilder
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.futo.inputmethod.latin.common.Constants
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.getSettingBlocking
import org.futo.inputmethod.latin.uix.isDirectBootUnlocked
import org.futo.inputmethod.latin.uix.setSettingBlocking
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.SettingsActivity
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.utils.HarfLayoutStyle
import org.futo.inputmethod.latin.utils.HarfLayoutStyles
import org.futo.inputmethod.latin.utils.LanguageToggle
import org.futo.inputmethod.latin.utils.SubtypeLocaleUtils
import org.futo.inputmethod.v2keyboard.LayoutManager
import java.util.Locale
import kotlin.math.sign

fun localeFromString(s: String): Locale =
    Locale.forLanguageTag(s.replace("__#", "-").replace("_", "-"))

fun String.toLocale() = localeFromString(this)

fun Locale.stripExtensionsIfNeeded(): Locale {
    val newLocale = if(Build.VERSION.SDK_INT >= 26) {
        this.stripExtensions().stripExtensions() // TODO: Sometimes this requires two calls??
    } else {
        this
    }

    return newLocale
}

val SubtypesSetting = SettingsKey(
    stringSetPreferencesKey("subtypes"),
    setOf()
)

val ActiveSubtype = SettingsKey(
    stringPreferencesKey("activeSubtype"),
    ""
)

/** Harf: layouts of languages that are turned off, see [org.futo.inputmethod.latin.utils.LanguageToggle] */
val HARF_OFF_SUBTYPES = SettingsKey(
    stringSetPreferencesKey("harf_off_subtypes"),
    setOf()
)

/** Harf: id of the keyboard style picked at first setup or in settings, see [HarfLayoutStyle] */
val HARF_LAYOUT_STYLE = SettingsKey(
    stringPreferencesKey("harf_layout_style"),
    HarfLayoutStyle.Default.id
)

val MultilingualBucketSetting = SettingsKey(
    stringSetPreferencesKey("multilingual_bucket"),
    emptySet()
)

object Subtypes {
    // Removes extensions from existing existing subtypes which are not meant to be there
    private fun removeExtensionsIfNecessary(context: Context) {
        val currentSubtypes = context.getSettingBlocking(SubtypesSetting)
        if(currentSubtypes.isEmpty()) return

        val newSubtypes = currentSubtypes.map {
            val subtype = convertToSubtype(it)
            if(subtype.locale.contains("_#u-")) {
                subtypeToString(InputMethodSubtypeBuilder()
                    .setSubtypeLocale(subtype.locale.split("_#u-")[0])
                    .setSubtypeExtraValue(subtype.extraValue)
                    .setLanguageTag(subtype.languageTag)
                    .build())
            } else {
                it
            }
        }.toSet()

        if(newSubtypes != currentSubtypes) {
            Log.w("Subtypes", "Removed extensions: $currentSubtypes - $newSubtypes")
            context.setSettingBlocking(SubtypesSetting.key, newSubtypes)
        }
    }

    fun addDefaultSubtypesIfNecessary(context: Context) {
        if(!context.isDirectBootUnlocked) return

        val currentSubtypes = context.getSettingBlocking(SubtypesSetting)
        if(currentSubtypes.isNotEmpty()) {
            removeExtensionsIfNecessary(context)
            return
        }

        val locales = context.resources.configuration.locales
        if(locales.size() == 0) return

        var numAdded = 0
        for(i in 0 until locales.size()) {
            val locale = locales.get(i).stripExtensionsIfNeeded()
            val layout = findClosestLocaleLayouts(context, locale).firstOrNull() ?: continue

            addLanguage(context, locale, layout)
            numAdded += 1
        }

        if(numAdded == 0) {
            // We need to have something...
            addLanguage(context, Locale.forLanguageTag("zz"), "qwerty")
        }

        context.setSettingBlocking(ActiveSubtype.key, context.getSettingBlocking(SubtypesSetting).firstOrNull() ?: return)
    }

    fun findClosestLocaleLayouts(context: Context, locale: Locale): List<String> {
        val supportedLocales = LayoutManager.getLayoutMapping(context)

        // Script first, so that Urdu ("ur") isn't given the layouts of Roman Urdu ("ur_Latn")
        val perfectMatch = supportedLocales.keys.find { it.language == locale.language && it.country == locale.country && it.script == locale.script }
            ?: supportedLocales.keys.find { it.language == locale.language && it.country == locale.country }
        // A phone set to Urdu (Pakistan) wants "ur", not the first Urdu listed, "ur_Latn"
        val script = if (locale.language == "ur" && locale.script == "Arab") "" else locale.script
        val languageMatch = supportedLocales.keys.find { it.language == locale.language && it.script == script }
            ?: supportedLocales.keys.find { it.language == locale.language }

        val match = perfectMatch ?: languageMatch

        // Harf: a new language starts with the keyboard style the user picked
        return HarfLayoutStyles.preferStyle(
            match?.let { supportedLocales[it] } ?: listOf(),
            HarfLayoutStyle.fromId(context.getSettingBlocking(HARF_LAYOUT_STYLE))
        )
    }

    /** The keyboard style in use: the active layout's, or else the one picked last. */
    fun getLayoutStyle(context: Context): HarfLayoutStyle =
        HarfLayoutStyles.styleOf(context.getSettingBlocking(ActiveSubtype))
            ?: HarfLayoutStyle.fromId(context.getSettingBlocking(HARF_LAYOUT_STYLE))

    /**
     * Switches the languages that use a Harf layout to another keyboard style, and remembers it for
     * languages added later. Returns false if no language in use has a layout in that style.
     */
    fun setLayoutStyle(context: Context, style: HarfLayoutStyle): Boolean {
        context.setSettingBlocking(HARF_LAYOUT_STYLE.key, style.id)

        // At first setup the languages may not have been created yet
        addDefaultSubtypesIfNecessary(context)

        val subtypes = context.getSettingBlocking(SubtypesSetting)
        val active = context.getSettingBlocking(ActiveSubtype)
        val styled = HarfLayoutStyles.apply(subtypes, active, style) { locale ->
            findClosestLocaleLayouts(context, getLocale(locale))
        }

        if(styled.subtypes != subtypes) context.setSettingBlocking(SubtypesSetting.key, styled.subtypes)
        if(styled.active != active) context.setSettingBlocking(ActiveSubtype.key, styled.active)

        return styled.subtypes.any { HarfLayoutStyles.styleOf(it) == style }
    }

    fun convertToSubtype(string: String): InputMethodSubtype {
        val splits = string.split(":")
        val locale = splits[0]

        val extraValue = splits.getOrNull(1) ?: ""
        val languageTag = splits.getOrNull(2) ?: ""

        return InputMethodSubtypeBuilder()
            .setSubtypeLocale(locale)
            .setSubtypeExtraValue(extraValue)
            .setLanguageTag(languageTag)
            .build()
    }

    fun getActiveSubtype(context: Context): InputMethodSubtype {
        val activeSubtype = context.getSettingBlocking(ActiveSubtype).ifEmpty {
            context.getSettingBlocking(SubtypesSetting).firstOrNull() ?: "en_US:"
        }

        return convertToSubtype(activeSubtype)
    }

    fun hasMultipleEnabledSubtypes(context: Context): Boolean {
        return context.getSettingBlocking(SubtypesSetting).size > 1
    }

    fun subtypeToString(subtype: InputMethodSubtype): String {
        return subtype.locale + ":" + (subtype.extraValue ?: "") + ":" + subtype.languageTag
    }

    fun removeLanguage(context: Context, entry: InputMethodSubtype) {
        val value = subtypeToString(entry)
        val currentSetting = context.getSettingBlocking(SubtypesSetting)

        context.setSettingBlocking(SubtypesSetting.key, currentSetting.filter { it != value && it != value.replace("::", ":") }.toSet())
        context.setSettingBlocking(HARF_OFF_SUBTYPES.key, context.getSettingBlocking(HARF_OFF_SUBTYPES)
            .filter { it != value && it != value.replace("::", ":") }.toSet())

        // With nothing left on, one of the languages that are off comes back
        val off = context.getSettingBlocking(HARF_OFF_SUBTYPES)
        if(context.getSettingBlocking(SubtypesSetting).isEmpty() && off.isNotEmpty()) {
            setLanguageEnabled(context, LanguageToggle.languageOf(off.first()), true)
        }

        if(context.getSettingBlocking(ActiveSubtype) == value) {
            context.setSettingBlocking(ActiveSubtype.key, currentSetting.find {
                it != value
            } ?: "")
        }
    }

    /** Turns a language off or back on. Turning off the last one does nothing. */
    fun setLanguageEnabled(context: Context, language: String, enabled: Boolean) {
        val lists = LanguageToggle.Lists(
            context.getSettingBlocking(SubtypesSetting),
            context.getSettingBlocking(HARF_OFF_SUBTYPES)
        )
        val changed = LanguageToggle.set(lists, language, enabled)
        if(changed == lists) return

        // Move to another keyboard before the current one disappears
        val active = context.getSettingBlocking(ActiveSubtype)
        if(active !in changed.on) {
            context.setSettingBlocking(ActiveSubtype.key, changed.on.first())
        }
        context.setSettingBlocking(SubtypesSetting.key, changed.on)
        context.setSettingBlocking(HARF_OFF_SUBTYPES.key, changed.off)
    }

    // TODO: Set extra value MultilingualTyping=en;lt;etc
    fun makeSubtype(locale: String, layout: String): InputMethodSubtype =
        InputMethodSubtypeBuilder()
            .setSubtypeLocale(locale)
            .setSubtypeExtraValue("KeyboardLayoutSet=$layout")
            .build()

    fun addLanguage(context: Context, language: Locale, layout: String) {
        val value = subtypeToString(makeSubtype(
            language.stripExtensionsIfNeeded().toString(), layout
        ))

        // Adding a layout to a language that is off turns it on again
        setLanguageEnabled(context, LanguageToggle.languageOf(value), true)

        val currentSetting = context.getSettingBlocking(SubtypesSetting)

        context.setSettingBlocking(SubtypesSetting.key, currentSetting + setOf(value))
    }

    fun getName(inputMethodSubtype: InputMethodSubtype): String {
        val locale = getLocale(inputMethodSubtype)
        return getLocaleDisplayName(locale, locale)
    }

    fun getNameForLocale(locale: String): String {
        return getName(InputMethodSubtypeBuilder().setSubtypeLocale(locale).build())
    }

    fun getLocale(locale: String): Locale {
        return localeFromString(locale).stripExtensionsIfNeeded()
    }

    fun getLocale(inputMethodSubtype: InputMethodSubtype): Locale {
        return getLocale(inputMethodSubtype.locale)
    }

    fun getLayoutName(context: Context, layout: String): String {
        return LayoutManager.getLayoutOrNull(context, layout)?.name ?: layout
    }

    fun getLocaleDisplayName(locale: Locale, nameLocale: Locale): String {
        val definedName = LayoutManager.getExceptionalNameForLocale(locale, nameLocale)
        if(definedName != null) return definedName

        val localeString = locale.toString()
        if(SubtypeLocaleUtils.isExceptionalLocale(localeString)) {
            return SubtypeLocaleUtils.getSubtypeLocaleDisplayNameInternal(localeString, nameLocale)
        } else {
            return locale.getDisplayName(nameLocale)
        }
    }

    fun layoutsMappedByLanguage(layouts: Set<String>): Map<String, List<InputMethodSubtype>> {
        val subtypes = layouts.map {
            convertToSubtype(it)
        }

        return HashMap<String, MutableList<InputMethodSubtype>>().apply {
            subtypes.forEach {
                val list = this.getOrPut(it.locale) { mutableListOf() }
                list.add(it)
            }
        }
    }

    fun getDirectBootInitialLayouts(context: Context): Set<String> {
        val layouts = mutableSetOf("en_US:")

        val locales = context.resources.configuration.locales
        if(locales.size() == 0) return layouts

        for(i in 0 until locales.size()) {
            val locale = locales.get(i).stripExtensionsIfNeeded()
            val layout = findClosestLocaleLayouts(context, locale).firstOrNull() ?: continue

            val value = subtypeToString(
                InputMethodSubtypeBuilder()
                    .setSubtypeLocale(locale.stripExtensionsIfNeeded().toString())
                    .setSubtypeExtraValue("KeyboardLayoutSet=$layout")
                    .build()
            )

            layouts.add(value)
        }

        return layouts
    }

    fun getSurroundingLanguages(context: Context): Pair<String, String>? {
        val enabledSubtypes = context.getSettingBlocking(SubtypesSetting).toList()
        val currentSubtype = context.getSettingBlocking(ActiveSubtype)

        if(enabledSubtypes.isEmpty()) return null

        if(enabledSubtypes.size == 1 && currentSubtype == enabledSubtypes.first()) {
            return null
        }

        val index = enabledSubtypes.indexOf(currentSubtype)
        val (prevIdx, nextIdx) = if(index == -1) {
            0 to 0
        } else {
            (index - 1).mod(enabledSubtypes.size) to (index + 1).mod(enabledSubtypes.size)
        }

        val prevSubtype = convertToSubtype(enabledSubtypes[prevIdx])
        val currSubtype = if(index != -1) convertToSubtype(enabledSubtypes[index]) else null
        val nextSubtype = convertToSubtype(enabledSubtypes[nextIdx])

        var prevName = getLanguageOnSpaceBar(getLocale(prevSubtype))
        var currName = currSubtype?.let { getLanguageOnSpaceBar(getLocale(it)) }
        var nextName = getLanguageOnSpaceBar(getLocale(nextSubtype))

        val canSkipLanguage = getLocale(prevSubtype) == getLocale((nextSubtype)) &&
                getLocale(prevSubtype) == currSubtype?.let { getLocale(it) }

        val getName = {subtype: InputMethodSubtype ->
            LayoutManager.getLayout(context, RichInputMethodSubtype(subtype).keyboardLayoutSetName).name
        }

        if(prevName == currName) {
            prevName = buildString {
                if(!canSkipLanguage) append(prevName, " ")
                append(getName(prevSubtype))
            }
        }

        if(nextName == currName) {
            nextName = buildString {
                if(!canSkipLanguage) append(nextName, " ")
                append(getName(nextSubtype))
            }
        }

        return prevName to nextName
    }

    var hideLanguageOnSpaceBarForLocale: Locale? = null
    fun updateLanguageOnSpaceBarVisibility(context: Context) {
        val activeLocales = context.getSettingBlocking(SubtypesSetting).map {
            getLocale(convertToSubtype(it))
        }.distinct()

        if(activeLocales.size == 1) {
            hideLanguageOnSpaceBarForLocale = activeLocales[0]
        } else {
            hideLanguageOnSpaceBarForLocale = null
        }
    }

    @JvmStatic
    fun getLanguageOnSpaceBar(locale: Locale, availableWidth: Float = Float.POSITIVE_INFINITY): String {
        if(locale == hideLanguageOnSpaceBarForLocale) return ""

        if(availableWidth <= 5.0f) {
            return locale.language.uppercase();
        }

        // TODO: We have two different exceptional locale systems now, should probably just stick
        //  with the LayoutManager one.
        val definedName = LayoutManager.getExceptionalNameForLocale(locale, locale)
        if(definedName != null) return definedName

        if(SubtypeLocaleUtils.isExceptionalLocale(locale.toString())
                || locale.toString().equals(SubtypeLocaleUtils.NO_LANGUAGE)) {
            return SubtypeLocaleUtils.getSubtypeLanguageDisplayName(locale.toString())
        }

        val middleText = Locale(locale.language).getDisplayName(locale)
        return middleText
    }

    fun switchToNextLanguage(
        context: Context,
        direction: Int
    ): String? {
        if(direction == 0) return null

        val enabledSubtypes = context.getSettingBlocking(SubtypesSetting).toList()
        val currentSubtype = context.getSettingBlocking(ActiveSubtype)

        if(enabledSubtypes.isEmpty()) return null

        if(enabledSubtypes.size == 1 && currentSubtype == enabledSubtypes.first()) {
            return null
        }

        val index = enabledSubtypes.indexOf(currentSubtype)
        val nextIndex = if(index == -1) {
            0
        } else {
            (index + direction.sign).mod(enabledSubtypes.size)
        }

        context.setSettingBlocking(ActiveSubtype.key, enabledSubtypes[nextIndex])
        return enabledSubtypes[nextIndex]
    }

    fun getMultilingualBucket(context: Context, locale: Locale): List<Locale> {
        // A language that is turned off is not mixed in either
        val enabled = context.getSetting(SubtypesSetting).map {
            getLocale(convertToSubtype(it))
        }
        val set = context.getSetting(MultilingualBucketSetting).map {
            getLocale(it)
        }.filter { it == locale || it in enabled }
        if(!set.contains(locale)) {
            return emptyList()
        } else {
            return set.filter { it != locale }
        }
    }
}


@Composable
@Preview
fun LanguageSwitcherDialog(
    onDismiss: () -> Unit = { },
    switchToIme: (InputMethodInfo) -> Unit = { }
) {
    val inspection = LocalInspectionMode.current
    val context = LocalContext.current
    val subtypeSet = if(inspection) {
        setOf("en_US:", "pt_PT:KeyboardLayoutSet=portugues:", "lt:", "fr:KeyboardLayoutSet=bepo:")
    } else {
        useDataStoreValue(SubtypesSetting)
    }

    val subtypes = remember(subtypeSet) {
        Subtypes.layoutsMappedByLanguage(subtypeSet)
    }

    val keys = remember(subtypes) { subtypes.keys.toList().sorted() }

    val activeSubtype = if(inspection) {
        "pt_PT:KeyboardLayoutSet=portugues:"
    } else {
        useDataStoreValue(ActiveSubtype)
    }

    val activeIMEs = if(LocalInspectionMode.current) {
        listOf(
            InputMethodInfo("com.example.Keyboard", ".Keyboard", "Joe's Keyboard", ""),
            InputMethodInfo("com.example.Keyboard", ".Keyboard", "Example Keyboard", ""),
            InputMethodInfo("com.example.Keyboard", ".Keyboard", "Company's Very Special Keyboard Application", ""),
            InputMethodInfo("com.example.Keyboard", ".Keyboard", null, ""),
        )
    } else {
        remember {
            RichInputMethodManager.init(context)
            RichInputMethodManager.getInstance().enabledInputMethodList.filter {
                it.packageName != context.packageName
            }
        }
    }

    Surface(shape = RoundedCornerShape(48.dp), color = MaterialTheme.colorScheme.background) {
        Column {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                stringResource(R.string.select_language),
                textAlign = TextAlign.Center,
                style = Typography.Heading.MediumMl,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(0.dp, 16.dp)
            )

            LazyColumn(modifier = Modifier.weight(1.0f)) {
                items(keys) { locale ->
                    subtypes[locale]!!.forEach { subtype ->
                        val layoutSetName = subtype.getExtraValueOf(Constants.Subtype.ExtraValue.KEYBOARD_LAYOUT_SET) ?: ""

                        val layout = if(inspection) { layoutSetName } else { Subtypes.getLayoutName(context, layoutSetName) }
                        val title = if(inspection) { subtype.locale } else { Subtypes.getName(subtype) }

                        val selected = activeSubtype == Subtypes.subtypeToString(subtype)

                        val item = @Composable {
                            NavigationItem(
                                title = title,
                                subtitle = layout.ifBlank { null },
                                style = NavigationItemStyle.MiscNoArrow,
                                navigate = {
                                    context.setSettingBlocking(ActiveSubtype.key, Subtypes.subtypeToString(subtype))
                                    onDismiss()
                                },
                                icon = if(selected) painterResource(R.drawable.check_circle) else painterResource(R.drawable.circle)
                            )
                        }

                        if (selected) {
                            Surface(color = MaterialTheme.colorScheme.primary) {
                                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) {
                                    item()
                                }
                            }
                        } else {
                            item()
                        }
                    }
                }

                item {
                    if(activeIMEs.isNotEmpty() && keys.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(16.dp))
                    }
                }

                items(activeIMEs) { ime ->
                    val title = try {
                        ime.loadLabel(context.packageManager)?.toString()
                    } catch(_: Exception) {
                        null
                    } ?: ime.id

                    NavigationItem(
                        title = title,
                        style = NavigationItemStyle.MiscNoArrow,
                        navigate = {
                            switchToIme(ime)
                        },
                        compact = true,
                        icon = painterResource(R.drawable.circle)
                    )
                }
            }

            Row(modifier = Modifier.height(64.dp)) {
                Spacer(modifier = Modifier.weight(1.0f))
                TextButton(onClick = {
                    val inputMethodManager =
                        context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    inputMethodManager.showInputMethodPicker()

                    onDismiss()
                }) {
                    Text(stringResource(R.string.keyboard_switch_keyboard))
                }
                TextButton(onClick = {
                    SettingsActivity.openToNavDest(context, null)
                    onDismiss()
                }) {
                    Text(stringResource(R.string.keyboard_language_settings))
                }
                Spacer(modifier = Modifier.width(32.dp))
            }
        }
    }
}