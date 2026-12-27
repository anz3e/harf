package org.futo.inputmethod.latin.uix.settings.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.TapLearner
import org.futo.inputmethod.latin.uix.settings.SettingItem
import org.futo.inputmethod.latin.uix.settings.UserSetting
import org.futo.inputmethod.latin.utils.TapMap

private val ROWS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

/** The letter keys, each shaded by how often it was tapped, with a dot where the taps land. */
@Composable
private fun TapPicture(map: TapMap) {
    val key = MaterialTheme.colorScheme.surfaceVariant
    val heat = MaterialTheme.colorScheme.primary
    val dot = MaterialTheme.colorScheme.error
    val label = MaterialTheme.colorScheme.onSurfaceVariant
    val most = map.keys.values.maxOfOrNull { it.count } ?: 0

    Canvas(Modifier.fillMaxWidth().aspectRatio(10f / 4.2f)) {
        val width = size.width / 10
        val height = size.height / 3
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = label.toArgb()
            textSize = width * 0.45f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        ROWS.forEachIndexed { row, letters ->
            val left = (size.width - letters.length * width) / 2
            letters.forEachIndexed { column, letter ->
                val corner = Offset(left + column * width + 2f, row * height + 2f)
                val box = Size(width - 4f, height - 4f)
                val round = CornerRadius(width * 0.15f)
                drawRoundRect(key, corner, box, round)
                val offset = map.keys[letter.code]
                if (offset != null && most > 0) {
                    drawRoundRect(heat.copy(alpha = 0.45f * offset.count / most), corner, box, round)
                }
                val centre = Offset(corner.x + box.width / 2, corner.y + box.height / 2)
                drawContext.canvas.nativeCanvas.drawText(
                    letter.toString(), centre.x, centre.y - height * 0.12f, paint)
                if (offset != null) {
                    drawCircle(dot, width * 0.08f, Offset(
                        centre.x + offset.x.coerceIn(-0.5f, 0.5f) * width,
                        centre.y + offset.y.coerceIn(-0.5f, 0.5f) * height))
                }
            }
        }
    }
}

@Composable
private fun TapMapDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf(TapLearner.profileOf(context)) }
    var resets by remember { mutableIntStateOf(0) }
    val map = remember(profile, resets) {
        if (resets > 0) TapMap() else TapLearner.mapOf(profile)
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.harf_taps_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TapLearner.PROFILES.forEach {
                        FilterChip(
                            selected = it == profile,
                            onClick = { profile = it },
                            label = {
                                Text(stringResource(when (it) {
                                    TapLearner.INNER -> R.string.harf_taps_inner
                                    TapLearner.LANDSCAPE -> R.string.harf_taps_landscape
                                    else -> R.string.harf_taps_cover
                                }))
                            }
                        )
                    }
                }
                TapPicture(map)
                Text(
                    if (map.total == 0) stringResource(R.string.harf_taps_none)
                    else stringResource(R.string.harf_taps_count, map.total)
                )
                if (map.total >= TapMap.ENOUGH) {
                    Text(stringResource(R.string.harf_taps_score, map.fixed, map.broken))
                }
                Text(stringResource(R.string.harf_taps_explained),
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text(stringResource(R.string.harf_taps_close)) }
        },
        dismissButton = {
            TextButton(onClick = {
                scope.launch {
                    TapLearner.reset(context)
                    resets++
                }
            }) { Text(stringResource(R.string.harf_taps_reset)) }
        }
    )
}

/** Opens the picture of where taps land in a popup. */
val harfTapMapSetting: UserSetting = UserSetting(
    name = R.string.harf_taps_title,
    subtitle = R.string.harf_taps_subtitle,
    component = {
        var open by remember { mutableStateOf(false) }
        SettingItem(
            title = stringResource(R.string.harf_taps_title),
            subtitle = stringResource(R.string.harf_taps_subtitle),
            onClick = { open = true }
        ) {}
        if (open) TapMapDialog { open = false }
    }
)
