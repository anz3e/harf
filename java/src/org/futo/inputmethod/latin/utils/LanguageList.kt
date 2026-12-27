package org.futo.inputmethod.latin.utils

import kotlin.math.roundToInt

/** The order and the choosing in the list of languages shown while space is held. */
object LanguageList {
    /** [all] in its usual order, turned so that the one at [current] comes first. */
    fun <T> startingAt(all: List<T>, current: Int): List<T> =
        if (current !in all.indices) all else all.drop(current) + all.take(current)

    /** The row under a finger that has moved [up] pixels from where the list appeared. */
    fun highlighted(up: Int, rowHeight: Int, rows: Int): Int =
        (up / rowHeight.toFloat()).roundToInt().coerceIn(0, (rows - 1).coerceAtLeast(0))
}
