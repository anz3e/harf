package org.futo.inputmethod.latin.uix

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.futo.inputmethod.latin.utils.LetterMorph
import org.futo.inputmethod.latin.utils.LetterMorphState
import org.futo.inputmethod.latin.utils.MorphPiece

/**
 * Same as [AutoFitText], but when [text] changes, letters shared by the old and new word glide to
 * their new places while the others fade. Words in joined scripts and emoji fade as a whole.
 *
 * The old word is remembered by position in the composition: call this from one fixed place per strip
 * slot, whatever the slot shows.
 *
 * Only what is drawn is animated. The new word is the one announced by TalkBack, and the one the
 * parent's click handler picks, from the moment it is set.
 *
 * @param enabled when false this is exactly [AutoFitText]
 * @param fadeInFirst fade the first word in instead of just showing it
 */
@Composable
fun StripAnimatedText(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    fadeInFirst: Boolean = false,
) {
    if (!enabled) {
        AutoFitText(text, modifier = modifier, style = style)
        return
    }

    val direction = LocalLayoutDirection.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val word = remember(text, style, direction, density) {
        MeasuredWord(text, measureLine(measurer, text, style, direction, density)) { letter ->
            measureLine(measurer, letter, style, direction, density)
        }
    }
    val state = remember { StripTextState() }

    // Runs before the new word is first drawn, so there is never a frame of it out of place.
    SideEffect { state.show(word, fadeInFirst) }

    LaunchedEffect(text) {
        if (state.progress.floatValue < 1f) {
            // Follows the system animator duration scale.
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(LetterMorph.DURATION_MS, easing = LinearEasing)
            ) { value, _ -> state.progress.floatValue = value }
        }
    }

    Canvas(
        // Own layer, so an animation frame redraws this word and not the whole bar.
        modifier = modifier.fillMaxSize().graphicsLayer(),
        contentDescription = text
    ) {
        val progress = state.progress.floatValue
        val layout = word.layout
        if (size.width <= 0f || size.height <= 0f || layout.size.width <= 0) return@Canvas

        val fit = (size.width / layout.size.width).coerceAtMost(1f)
        val top = (size.height - layout.size.height) / 2f
        state.morph.step(progress, fit)
        if (progress >= 1f) {
            // At rest the word is drawn in one piece.
            drawPiece(layout, style.color, center.x - layout.size.width * fit / 2f, top, fit, 1f, 1f)
        } else {
            val baseline = top + layout.firstBaseline
            // Letters stay in this slot, not gliding over the word next to it. Only the sides are
            // clipped, so that tall scripts keep their marks.
            clipRect(left = 0f, top = -size.height, right = size.width, bottom = size.height * 2f) {
                state.morph.leaving.forEach { drawPiece(it, style.color, baseline) }
                state.morph.current.forEach { drawPiece(it, style.color, baseline) }
            }
        }
    }
}

private class StripTextState {
    val morph = LetterMorphState<PieceContent>()
    val progress = mutableFloatStateOf(1f)
    private var shown: MeasuredWord? = null

    fun show(word: MeasuredWord, fadeInFirst: Boolean) {
        if (word === shown) return
        val isFirst = shown == null
        shown = word
        when {
            word.text == morph.text -> morph.restyle(word.pieces())
            (isFirst && !fadeInFirst) || !systemAnimationsEnabled() -> {
                morph.snapTo(word.text, word.pieces())
                progress.floatValue = 1f
            }
            else -> {
                morph.morphTo(word.text, word.pieces())
                progress.floatValue = 0f
            }
        }
    }
}

private fun systemAnimationsEnabled(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

private class PieceContent(measure: () -> TextLayoutResult) {
    // Measured on first use: a word at rest never needs its letters one by one.
    val layout by lazy(LazyThreadSafetyMode.NONE, measure)
}

private class MeasuredWord(
    val text: String,
    val layout: TextLayoutResult,
    private val measureLetter: (String) -> TextLayoutResult
) {
    fun pieces(): List<MorphPiece<PieceContent>> {
        val width = layout.size.width.toFloat()
        if (!LetterMorph.canSplit(text)) {
            return listOf(MorphPiece(PieceContent { layout }, -width / 2f, width))
        }
        return text.indices.map { i ->
            val box = layout.getBoundingBox(i)
            MorphPiece(
                PieceContent { measureLetter(text[i].toString()) },
                box.left - width / 2f,
                box.width
            )
        }
    }
}

private fun measureLine(
    measurer: TextMeasurer,
    text: String,
    style: TextStyle,
    direction: LayoutDirection,
    density: Density
): TextLayoutResult = measurer.measure(
    text = text,
    style = style,
    overflow = TextOverflow.Visible,
    softWrap = false,
    maxLines = 1,
    layoutDirection = direction,
    density = density
)

private fun DrawScope.drawPiece(piece: MorphPiece<PieceContent>, color: Color, baseline: Float) {
    if (piece.alpha <= 0.01f) return
    val layout = piece.content.layout
    drawPiece(
        layout,
        color,
        center.x + piece.x,
        baseline - layout.firstBaseline,
        piece.fit,
        piece.scale,
        piece.alpha
    )
}

private fun DrawScope.drawPiece(
    layout: TextLayoutResult,
    color: Color,
    left: Float,
    top: Float,
    fit: Float,
    scale: Float,
    alpha: Float
) {
    withTransform({
        translate(left, top)
        scale(fit, 1f, Offset.Zero)
        if (scale != 1f) {
            scale(scale, scale, Offset(layout.size.width / 2f, layout.size.height / 2f))
        }
    }) {
        drawText(layout, color = color, alpha = alpha)
    }
}
