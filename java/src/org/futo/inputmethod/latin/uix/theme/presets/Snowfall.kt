package org.futo.inputmethod.latin.uix.theme.presets

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.extendedDarkColorScheme
import org.futo.inputmethod.latin.uix.extendedLightColorScheme
import org.futo.inputmethod.latin.uix.theme.ThemeOption
import org.futo.inputmethod.latin.uix.theme.selector.ThemePreview

private val lightScheme = extendedLightColorScheme(
    primary=Color(0xFF1D2023),
    onPrimary=Color(0xFFFFFFFF),
    primaryContainer=Color(0xFFBAC5DB),
    onPrimaryContainer=Color(0xFF1A2026),
    secondary=Color(0xFF303133),
    onSecondary=Color(0xFFAFB5BA),
    secondaryContainer=Color(0xFFE5E5E5),
    onSecondaryContainer=Color(0xFF4B5054),
    tertiary=Color(0xFF223D78),
    onTertiary=Color(0xFFDAE3F7),
    tertiaryContainer=Color(0xFF819EDE),
    onTertiaryContainer=Color(0xFF00082B),
    error=Color(0xFF8C2A2D),
    onError=Color(0xFFF2BFC1),
    errorContainer=Color(0xFFF2C2C5),
    onErrorContainer=Color(0xFF80262C),
    outline=Color(0xFF4B5052),
    outlineVariant=Color(0xFFB8BDBF),
    surface=Color(0xFFF8F8F8),
    onSurface=Color(0xFF17181A),
    onSurfaceVariant=Color(0xFF404344),
    surfaceContainerHighest=Color(0xFFCCCCCC),
    shadow=Color(0xFF000000).copy(alpha = 0.7f),
    keyboardSurface=Color(0xFFF8F8F8),
    keyboardSurfaceDim=Color(0xFFF0F0F0),
    keyboardContainer=Color(0xFFE5E5E5),
    keyboardContainerVariant=Color(0xFFF0F0F0),
    onKeyboardContainer=Color(0xFF17181A),
    keyboardPress=Color(0xFFBABCBF),
    keyboardFade0=Color(0xFFF8F8F8),
    keyboardFade1=Color(0xFFF8F8F8),
    primaryTransparent=Color(0xFF212223).copy(alpha = 0.3f),
    onSurfaceTransparent=Color(0xFF17181A).copy(alpha = 0.1f),
)

val Snowfall = ThemeOption(
    dynamic = false,
    key = "Snowfall",
    name = R.string.theme_snowfall,
    available = { true }
) {
    lightScheme
}

// Harf: Snowfall after dark. True black, grey keys like Harf Adaptive, and the near black enter
// key turned light.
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
    surface=Color(0xFF000000),
    onSurface=Color(0xFFFFFFFF),
    onSurfaceVariant=Color(0xFF9A9A9A),
    surfaceContainerHighest=Color(0xFF2A2A2A),
    shadow=Color(0xFF000000).copy(alpha = 0.7f),
    keyboardSurface=Color(0xFF000000),
    keyboardSurfaceDim=Color(0xFF000000),
    keyboardContainer=Color(0xFF2A2A2A),
    keyboardContainerVariant=Color(0xFF1F1F1F),
    onKeyboardContainer=Color(0xFFFFFFFF),
    keyboardPress=Color(0xFF454545),
    keyboardFade0=Color(0xFF000000),
    keyboardFade1=Color(0xFF000000),
    primaryTransparent=Color(0xFFE8E8E8).copy(alpha = 0.3f),
    onSurfaceTransparent=Color(0xFFFFFFFF).copy(alpha = 0.1f),
)

internal val SnowfallDarkPreview = ThemeOption(
    dynamic = false,
    key = "SnowfallDarkPreview",
    name = R.string.harf_theme_snowfall_adaptive,
    available = { true }
) {
    darkScheme
}

/** Snowfall by day and true black by night, following the system. */
val SnowfallAdaptive = ThemeOption(
    dynamic = true,
    key = "SnowfallAdaptive",
    name = R.string.harf_theme_snowfall_adaptive,
    available = { true }
) {
    val isNight = (it.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    if(isNight) darkScheme else lightScheme
}

@Composable
@Preview
private fun PreviewTheme() {
    ThemePreview(Snowfall)
}