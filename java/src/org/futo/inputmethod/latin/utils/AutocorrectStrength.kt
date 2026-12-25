package org.futo.inputmethod.latin.utils

import kotlin.math.abs
import kotlin.math.ln

/**
 * One plain "gentle to strong" scale over the raw model threshold: how many times more likely the
 * model must find a correction than the typed word before it replaces it. Lower corrects more.
 */
object AutocorrectStrength {
    private val thresholds = listOf(16.0f, 8.0f, 4.0f, 2.0f, 1.0f)

    val LAST_LEVEL = thresholds.size - 1

    fun toThreshold(level: Int): Float = thresholds[level.coerceIn(0, LAST_LEVEL)]

    /** Nearest level for any raw value, since developers can set values between the levels. */
    fun fromThreshold(threshold: Float): Int {
        if(threshold <= 0.0f) return LAST_LEVEL
        return thresholds.indices.minByOrNull { abs(ln(thresholds[it]) - ln(threshold)) }!!
    }
}
