package org.futo.inputmethod.keyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodSubtype
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import org.futo.inputmethod.latin.ActiveSubtype
import org.futo.inputmethod.latin.Subtypes
import org.futo.inputmethod.latin.SubtypesSetting
import org.futo.inputmethod.latin.common.Constants
import org.futo.inputmethod.latin.common.CoordinateUtils
import org.futo.inputmethod.latin.uix.BasicThemeProvider
import org.futo.inputmethod.latin.uix.DynamicThemeProvider
import org.futo.inputmethod.latin.uix.getSettingBlocking
import org.futo.inputmethod.latin.uix.setSettingBlocking
import org.futo.inputmethod.latin.utils.LanguageList
import org.futo.inputmethod.latin.utils.ViewLayoutUtils
import kotlin.math.roundToInt

/**
 * The small list of languages above the space bar while it is held. The current one is at the
 * bottom, next to the finger; sliding up and down moves the highlight and letting go switches.
 * It takes no touches itself, the space bar's finger drives it.
 */
class LanguagePopup private constructor(
    private val context: Context,
    private val parent: ViewGroup,
    private val list: View,
    private val rows: List<TextView>,
    private val subtypes: List<InputMethodSubtype>,
    private val rowHeight: Int,
    private val textColor: Int,
    private val highlightTextColor: Int,
    private val highlightColor: Int,
) {
    private var highlighted = 0

    fun move(up: Int) {
        val next = LanguageList.highlighted(up, rowHeight, subtypes.size)
        if (next == highlighted) return
        highlighted = next
        paint()
        list.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun close(pick: Boolean) {
        parent.removeView(list)
        if (pick && highlighted != 0) {
            context.setSettingBlocking(
                ActiveSubtype.key, Subtypes.subtypeToString(subtypes[highlighted]))
        }
    }

    private fun paint() {
        rows.forEachIndexed { i, row ->
            row.setTextColor(if (i == highlighted) highlightTextColor else textColor)
            row.background = if (i != highlighted) null else GradientDrawable().apply {
                setColor(highlightColor)
                cornerRadius = rowHeight / 4f
            }
        }
    }

    companion object {
        /** Null if there is only one language to choose from. */
        @JvmStatic
        fun show(
            context: Context,
            parent: ViewGroup,
            keyboardOrigin: IntArray,
            space: Key,
            theme: DynamicThemeProvider,
        ): LanguagePopup? {
            val all = Subtypes.layoutsMappedByLanguage(context.getSettingBlocking(SubtypesSetting))
                .toSortedMap().values.flatten()
            val active = context.getSettingBlocking(ActiveSubtype)
            val current = all.indexOfFirst { Subtypes.subtypeToString(it) == active }.coerceAtLeast(0)
            val subtypes = LanguageList.startingAt(all, current)
            if (subtypes.size < 2) return null

            val names = subtypes.map { Subtypes.getName(it) }
            val labels = subtypes.mapIndexed { i, subtype ->
                if (names.count { it == names[i] } < 2) names[i]
                else "${names[i]} · " + Subtypes.getLayoutName(context, subtype.getExtraValueOf(
                    Constants.Subtype.ExtraValue.KEYBOARD_LAYOUT_SET) ?: "")
            }

            val scheme = (theme as? BasicThemeProvider)?.colorScheme
            // Set apart by fill alone, one step away from the letter keys in light and in dark
            val background = scheme?.let {
                val keys = it.keyboardContainer.compositeOver(it.keyboardSurface.copy(alpha = 1f))
                it.onKeyboardContainer.copy(alpha = 0.14f).compositeOver(keys).toArgb()
            } ?: 0xFF303034.toInt()
            val textColor = scheme?.onKeyboardContainer?.toArgb() ?: 0xFFFFFFFF.toInt()
            val highlight = scheme?.primary?.toArgb() ?: 0xFF8AB4F8.toInt()
            val highlightText = scheme?.onPrimary?.toArgb() ?: 0xFF000000.toInt()

            val density = context.resources.displayMetrics.density
            fun dp(value: Int) = (value * density).roundToInt()
            val rowHeight = dp(40)
            val padding = dp(6)

            val list = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(padding, padding, padding, padding)
                elevation = dp(6).toFloat()
                this.background = GradientDrawable().apply {
                    setColor(background)
                    cornerRadius = dp(14).toFloat()
                }
            }
            val rows = labels.map { label ->
                TextView(context).apply {
                    text = label
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                    isSingleLine = true
                    setPadding(dp(18), 0, dp(18), 0)
                }
            }
            // The first row, the current language, goes at the bottom.
            rows.asReversed().forEach {
                list.addView(it, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, rowHeight))
            }
            list.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            val width = list.measuredWidth.coerceAtLeast(dp(150))
            val height = rows.size * rowHeight + 2 * padding

            parent.addView(list, ViewLayoutUtils.newLayoutParam(parent, width, height))
            val x = CoordinateUtils.x(keyboardOrigin) + space.drawX + (space.drawWidth - width) / 2
            val y = CoordinateUtils.y(keyboardOrigin) + space.y - height - dp(4)
            ViewLayoutUtils.placeViewAt(list, x.coerceAtLeast(0), y.coerceAtLeast(0), width, height)

            return LanguagePopup(context, parent, list, rows, subtypes, rowHeight,
                textColor, highlightText, highlight).also { it.paint() }
        }
    }
}
