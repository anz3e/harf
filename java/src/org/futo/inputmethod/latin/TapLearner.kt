package org.futo.inputmethod.latin

import android.content.Context
import android.content.res.Configuration
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.futo.inputmethod.keyboard.KeyboardSwitcher
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.actions.IncognitoMode
import org.futo.inputmethod.latin.uix.dataStore
import org.futo.inputmethod.latin.uix.isDeviceLocked
import org.futo.inputmethod.latin.utils.TapMap

/**
 * Learns on this phone where taps land, see [TapMap]: how far from the middle of each key, never
 * what was typed. Each way of holding the phone has a map of its own. Used from the main thread.
 */
object TapLearner {
    const val COVER = "cover"
    const val INNER = "inner"
    const val LANDSCAPE = "landscape"
    val PROFILES = listOf(COVER, INNER, LANDSCAPE)

    private const val SAVE_EVERY = 20
    private const val MAX_RETYPED = 20

    fun setting(profile: String) =
        SettingsKey(stringPreferencesKey("harf_tap_map_$profile"), "")

    private class Loaded(val map: TapMap, var seen: String) {
        var written: String = seen
        var unsaved = 0
    }

    private val loaded = HashMap<String, Loaded>()
    private val retyped = mutableListOf<Pair<Int, TapMap.Tap>>()

    fun profileOf(context: Context): String {
        val config = context.resources.configuration
        return when {
            config.orientation == Configuration.ORIENTATION_LANDSCAPE &&
                    config.smallestScreenWidthDp < 600 -> LANDSCAPE
            config.smallestScreenWidthDp >= 600 -> INNER
            else -> COVER
        }
    }

    private fun load(profile: String): Loaded {
        val stored = DataStoreHelper.getSetting(setting(profile))
        val known = loaded[profile]
        // Reset in settings or restored from a backup since it was read
        if (known != null && (stored == known.seen || stored == known.written)) {
            known.seen = stored
            return known
        }
        return Loaded(TapMap.parse(stored), stored).also { loaded[profile] = it }
    }

    /** The map for [profile] as it is now, for showing it. */
    fun mapOf(profile: String): TapMap = load(profile).map

    private fun taps(composer: WordComposer): List<TapMap.Tap> {
        val codes = composer.typedWord.lowercase().codePoints().toArray()
        val pointers = composer.composedDataSnapshot.mInputPointers
        if (pointers.pointerSize < codes.size) return emptyList()
        val x = pointers.xCoordinates
        val y = pointers.yCoordinates
        return codes.indices.map { TapMap.Tap(codes[it], x[it], y[it]) }
    }

    /** The last letter of the word being typed is about to be deleted. */
    @JvmStatic
    fun deleted(composer: WordComposer) {
        if (composer.isBatchMode || composer.isCursorFrontOrMiddleOfComposingWord) return
        val taps = taps(composer)
        if (taps.isEmpty()) return
        if (retyped.size >= MAX_RETYPED) retyped.removeAt(0)
        retyped.add(taps.lastIndex to taps.last())
    }

    @JvmStatic
    fun newInput() = retyped.clear()

    /** [word] went in for what [composer] holds. [learn] is false in private fields. */
    @JvmStatic
    fun committed(context: Context, word: String, composer: WordComposer, learn: Boolean) {
        val earlier = retyped.toList()
        retyped.clear()
        if (!learn || IncognitoMode.isEnabled() || context.isDeviceLocked) return
        if (!composer.isComposingWord || composer.isBatchMode) return
        val keyboard = KeyboardSwitcher.getInstance().keyboard ?: return
        val layout = keyboard.sortedKeys
            .filter { it.code > 0 && Character.isLetter(it.code) }
            .map {
                TapMap.Key(Character.toLowerCase(it.code), it.x.toFloat(), it.y.toFloat(),
                    it.width.toFloat(), it.height.toFloat())
            }
        if (layout.isEmpty() || keyboard.mOccupiedHeight <= 0) return

        val profile = profileOf(context)
        val state = load(profile)
        state.map.fit(keyboard.mOccupiedWidth.toFloat() / keyboard.mOccupiedHeight)
        state.map.learn(taps(composer), word, earlier, layout)
        if (++state.unsaved >= SAVE_EVERY) save(context)
    }

    @OptIn(DelicateCoroutinesApi::class)
    @JvmStatic
    fun save(context: Context) {
        if (context.isDeviceLocked) return
        for ((profile, state) in loaded) {
            if (state.unsaved == 0) continue
            state.unsaved = 0
            val text = state.map.serialize()
            state.written = text
            GlobalScope.launch {
                context.dataStore.edit { it[setting(profile).key] = text }
            }
        }
    }

    /** Forgets everything learned. */
    suspend fun reset(context: Context) {
        loaded.clear()
        retyped.clear()
        context.dataStore.edit { preferences ->
            PROFILES.forEach { preferences.remove(setting(it).key) }
        }
    }
}
