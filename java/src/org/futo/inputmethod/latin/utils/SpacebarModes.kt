package org.futo.inputmethod.latin.utils

/**
 * A sideways swipe on the space bar used to be able to switch language as well as holding it. Only
 * holding does now. Values are the ones in Settings.SPACEBAR_MODE_*.
 */
object SpacebarModes {
    const val OFF = 0
    const val CURSOR = 1
    const val LANGUAGE = 2

    fun swipe(stored: Int): Int = if (stored == LANGUAGE) CURSOR else stored

    /**
     * For someone whose swipe switched language: swipe moves the cursor and holding takes over the
     * languages, so they keep both. Null when there is nothing to change.
     */
    fun upgrade(swipe: Int): Pair<Int, Int>? = if (swipe == LANGUAGE) CURSOR to LANGUAGE else null
}
