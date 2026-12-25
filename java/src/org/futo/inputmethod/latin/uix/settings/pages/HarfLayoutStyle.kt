package org.futo.inputmethod.latin.uix.settings.pages

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import org.futo.inputmethod.keyboard.internal.KeyboardLayoutKind
import org.futo.inputmethod.latin.ActiveSubtype
import org.futo.inputmethod.latin.HARF_LAYOUT_STYLE
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.Subtypes
import org.futo.inputmethod.latin.SubtypesSetting
import org.futo.inputmethod.latin.uix.KeyboardLayoutPreview
import org.futo.inputmethod.latin.uix.settings.BottomSpacer
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.utils.HarfLayoutStyle
import org.futo.inputmethod.latin.utils.HarfLayoutStyles
import java.util.Locale

@get:StringRes
private val HarfLayoutStyle.title: Int
    get() = when(this) {
        HarfLayoutStyle.Harf -> R.string.harf_layout_style_harf
        HarfLayoutStyle.Gboard -> R.string.harf_layout_style_gboard
        HarfLayoutStyle.Samsung -> R.string.harf_layout_style_samsung
    }

@get:StringRes
private val HarfLayoutStyle.description: Int
    get() = when(this) {
        HarfLayoutStyle.Harf -> R.string.harf_layout_style_harf_description
        HarfLayoutStyle.Gboard -> R.string.harf_layout_style_gboard_description
        HarfLayoutStyle.Samsung -> R.string.harf_layout_style_samsung_description
    }

/** What the symbols key opens: a number grid on the Harf style, a symbol page on the others. */
private val HarfLayoutStyle.symbolsKind: KeyboardLayoutKind
    get() = when(this) {
        HarfLayoutStyle.Harf -> KeyboardLayoutKind.Number
        else -> KeyboardLayoutKind.Symbols
    }

/** One card per keyboard style with a live preview of its letters and symbols. */
@Composable
fun HarfLayoutStylePicker(selected: HarfLayoutStyle?, onSelect: (HarfLayoutStyle) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HarfLayoutStyle.entries.forEach { style ->
            HarfLayoutStyleCard(style, isSelected = style == selected) { onSelect(style) }
        }
    }
}

@Composable
private fun HarfLayoutStyleCard(style: HarfLayoutStyle, isSelected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(
                if(isSelected) 2.dp else 1.dp,
                if(isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape
            )
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = isSelected, onClick = null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1.0f)) {
                Text(stringResource(style.title), style = Typography.Body.MediumMl)
                Text(
                    stringResource(style.description),
                    style = Typography.SmallMl,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 8.dp
            val previewWidth = ((maxWidth - gap) / 2).coerceAtMost(260.dp)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)
            ) {
                KeyboardLayoutPreview(
                    id = style.latinLayout,
                    width = previewWidth,
                    locale = Locale.ENGLISH
                )
                KeyboardLayoutPreview(
                    id = style.latinLayout,
                    width = previewWidth,
                    locale = Locale.ENGLISH,
                    kind = style.symbolsKind
                )
            }
        }
    }
}

@Composable
fun HarfLayoutStyleScreen(navController: NavHostController) {
    val context = LocalContext.current

    val active = useDataStoreValue(ActiveSubtype)
    val subtypes = useDataStoreValue(SubtypesSetting)
    val picked = useDataStoreValue(HARF_LAYOUT_STYLE)

    val inUse = remember(active, subtypes, picked) {
        HarfLayoutStyles.styleOf(active) ?: subtypes.firstNotNullOfOrNull { HarfLayoutStyles.styleOf(it) }
    }

    ScrollableList {
        ScreenTitle(stringResource(R.string.harf_layout_style_title), showBack = true, navController)

        if(inUse == null) {
            Tip(stringResource(R.string.harf_layout_style_not_in_use))
        }

        Column(Modifier.padding(16.dp, 0.dp)) {
            Text(
                stringResource(R.string.harf_layout_style_text),
                style = Typography.SmallMl,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(0.dp, 8.dp, 0.dp, 16.dp)
            )

            HarfLayoutStylePicker(inUse) { Subtypes.setLayoutStyle(context, it) }
        }

        BottomSpacer()
    }
}
