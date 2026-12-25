package org.futo.inputmethod.latin.uix.theme.presets

import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.KeyboardColorScheme
import org.futo.inputmethod.latin.uix.extendedDarkColorScheme
import org.futo.inputmethod.latin.uix.extendedLightColorScheme
import org.futo.inputmethod.latin.uix.theme.AdvancedThemeOptions
import org.futo.inputmethod.latin.uix.theme.ThemeOption

// Greys only. The enter key looks like the other function keys, and rows sit as close together as
// the keys in a row do.
private fun KeyboardColorScheme.withHarfKeys(): KeyboardColorScheme = copy(
    extended = extended.copy(
        advancedThemeOptions = AdvancedThemeOptions(
            plainActionKey = true,
            tightRows = true,
            spacebarArrows = true
        )
    )
)

private val darkScheme = extendedDarkColorScheme(
    primary=Color(0xFFE8E8E8),
    onPrimary=Color(0xFF141414),
    primaryContainer=Color(0xFF3A3A3A),
    onPrimaryContainer=Color(0xFFF2F2F2),
    secondary=Color(0xFFC8C8C8),
    onSecondary=Color(0xFF1A1A1A),
    secondaryContainer=Color(0xFF2A2A2A),
    onSecondaryContainer=Color(0xFFDADADA),
    tertiary=Color(0xFFD0D0D0),
    onTertiary=Color(0xFF1A1A1A),
    tertiaryContainer=Color(0xFF333333),
    onTertiaryContainer=Color(0xFFE8E8E8),
    error=Color(0xFFFA6060),
    onError=Color(0xFF3D1111),
    errorContainer=Color(0xFF732323),
    onErrorContainer=Color(0xFFFFD6D6),
    outline=Color(0xFF8A8A8A),
    outlineVariant=Color(0xFF2E2E2E),
    surface=Color(0xFF080808),
    onSurface=Color(0xFFFFFFFF),
    onSurfaceVariant=Color(0xFF9A9A9A),
    surfaceContainerHighest=Color(0xFF2A2A2A),
    keyboardSurface=Color(0xFF080808),
    keyboardContainer=Color(0xFF2A2A2A),
    keyboardContainerVariant=Color(0xFF1F1F1F),
    onKeyboardContainer=Color(0xFFFFFFFF),
    keyboardPress=Color(0xFF454545),
    primaryTransparent=Color(0xFFE8E8E8).copy(alpha = 0.3f),
    onSurfaceTransparent=Color(0xFFFFFFFF).copy(alpha = 0.1f),
    hintColor=Color(0xFF9A9A9A),
).withHarfKeys()

// The dark theme turned around: letters stay the most prominent keys, function keys sit between
// them and the background.
private val lightScheme = extendedLightColorScheme(
    primary=Color(0xFF242424),
    onPrimary=Color(0xFFFAFAFA),
    primaryContainer=Color(0xFFD2D2D2),
    onPrimaryContainer=Color(0xFF141414),
    secondary=Color(0xFF444444),
    onSecondary=Color(0xFFF5F5F5),
    secondaryContainer=Color(0xFFDCDCDC),
    onSecondaryContainer=Color(0xFF2A2A2A),
    tertiary=Color(0xFF3A3A3A),
    onTertiary=Color(0xFFF5F5F5),
    tertiaryContainer=Color(0xFFD8D8D8),
    onTertiaryContainer=Color(0xFF1E1E1E),
    error=Color(0xFF991818),
    onError=Color(0xFFFFE5E5),
    errorContainer=Color(0xFFFFD6D6),
    onErrorContainer=Color(0xFF732323),
    outline=Color(0xFF747474),
    outlineVariant=Color(0xFFC6C6C6),
    surface=Color(0xFFF3F3F3),
    onSurface=Color(0xFF111111),
    onSurfaceVariant=Color(0xFF5C5C5C),
    surfaceContainerHighest=Color(0xFFDCDCDC),
    keyboardSurface=Color(0xFFDEDEDE),
    keyboardContainer=Color(0xFFFFFFFF),
    keyboardContainerVariant=Color(0xFFEDEDED),
    onKeyboardContainer=Color(0xFF111111),
    keyboardPress=Color(0xFFC4C4C4),
    primaryTransparent=Color(0xFF242424).copy(alpha = 0.3f),
    onSurfaceTransparent=Color(0xFF111111).copy(alpha = 0.1f),
    hintColor=Color(0xFF5C5C5C),
).withHarfKeys()

/** One half of [HarfAdaptive], only used to show both in the theme list. */
internal val HarfAdaptiveDarkPreview = ThemeOption(
    dynamic = false,
    key = "HarfAdaptiveDarkPreview",
    name = R.string.harf_theme_adaptive,
    available = { true }
) {
    darkScheme
}

internal val HarfAdaptiveLightPreview = ThemeOption(
    dynamic = false,
    key = "HarfAdaptiveLightPreview",
    name = R.string.harf_theme_adaptive,
    available = { true }
) {
    lightScheme
}

/** The default theme. Follows the system's light and dark mode, works on every Android version. */
val HarfAdaptive = ThemeOption(
    dynamic = true,
    key = "HarfAdaptive",
    name = R.string.harf_theme_adaptive,
    available = { true }
) {
    val isNight = (it.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    if(isNight) darkScheme else lightScheme
}
