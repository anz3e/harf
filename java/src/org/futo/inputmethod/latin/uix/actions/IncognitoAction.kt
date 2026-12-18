package org.futo.inputmethod.latin.uix.actions

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.Action

/**
 * Manual privacy toggle: while active, Harf skips user-history learning, transformer training
 * logs, clipboard history / screenshot capture, QuickClip surfaces, and recent-emoji tracking.
 */
object IncognitoMode {
    @Volatile
    private var enabledFlag: Boolean = false
    private val enabledState = mutableStateOf(false)

    val enabled: State<Boolean> = enabledState

    @JvmStatic
    fun isEnabled(): Boolean = enabledFlag

    @JvmStatic
    fun setEnabled(value: Boolean) {
        enabledFlag = value
        enabledState.value = value
    }

    @JvmStatic
    fun toggle(): Boolean {
        val next = !enabledFlag
        setEnabled(next)
        return next
    }
}

val IncognitoAction = Action(
    icon = R.drawable.incognito,
    name = R.string.action_incognito_title,
    simplePressImpl = { _, _ ->
        IncognitoMode.toggle()
    },
    windowImpl = null,
)
