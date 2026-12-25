package org.futo.inputmethod.latin.utils

object HarfKeyLabels {
    /** The capital to draw for a plain a-z key, or null when the label should stay as it is. */
    fun capsLabel(label: String): String? =
        label.singleOrNull()?.takeIf { it in 'a'..'z' }?.let { (it - 'a' + 'A'.code).toChar().toString() }
}
