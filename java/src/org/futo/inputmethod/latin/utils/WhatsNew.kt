package org.futo.inputmethod.latin.utils

object WhatsNew {
    /** Only after an update, never on a fresh install, and only until it was seen once. */
    fun shouldOffer(
        currentVersion: Int,
        seenVersion: Int,
        firstInstallTime: Long,
        lastUpdateTime: Long
    ): Boolean = seenVersion != currentVersion && lastUpdateTime > firstInstallTime
}
