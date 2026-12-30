package org.futo.inputmethod.latin

import android.content.Context
import android.content.res.Configuration
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.futo.inputmethod.keyboard.Keyboard
import org.futo.inputmethod.keyboard.KeyboardSwitcher
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.actions.IncognitoMode
import org.futo.inputmethod.latin.uix.dataStore
import org.futo.inputmethod.latin.uix.isDeviceLocked
import org.futo.inputmethod.latin.utils.TapMap
import kotlin.math.roundToInt

/**
 * Learns on this phone where taps land, see [TapMap]: how far from the middle of each key, never
 * what was typed. Each way of holding the phone has a map of its own. Used from the main thread.
 *
 * A word is learned only once it has stayed: the last few wait in memory, and any deleting into
 * text already typed drops them, since it can't tell a fix from a change of mind.
 */
object TapLearner {
    const val COVER = "cover"
    const val INNER = "inner"
    const val LANDSCAPE = "landscape"
    val PROFILES = listOf(COVER, INNER, LANDSCAPE)

    private const val SAVE_EVERY = 20
    private const val MAX_RETYPED = 20
    private const val HELD_WORDS = 2
    private const val MAX_LANDINGS = 48

    fun setting(profile: String) =
        SettingsKey(stringPreferencesKey("harf_tap_map_$profile"), "")

    private class Loaded(val map: TapMap, var seen: String) {
        var written: String = seen
        var unsaved = 0
    }

    private class Word(
        val profile: String, val shape: Float, val taps: List<TapMap.Tap>, val meant: String,
        val retyped: List<Pair<Int, TapMap.Tap>>, val layout: List<TapMap.Key>,
        val teachChanges: Boolean,
    )

    /** A tap that slid onto another key: where it was counted, and where the finger came down. */
    private class Landing(val code: Int, val x: Int, val y: Int, val downX: Int, val downY: Int)

    private val loaded = HashMap<String, Loaded>()
    private val retyped = mutableListOf<Pair<Int, TapMap.Tap>>()
    private val held = ArrayDeque<Word>()
    private val landings = ArrayDeque<Landing>()

    /** A copy of the map in use, only while it helps. Autocorrect reads it off the main thread. */
    @Volatile
    private var inUse: Pair<String, TapMap>? = null

    private fun publish(context: Context) {
        val profile = profileOf(context)
        val map = load(profile).map
        inUse = if (map.helping) profile to map.copy() else null
    }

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
        return codes.indices.map { i ->
            // A finger that slid onto the next key aimed where it came down
            val slid = landings.lastOrNull { it.code == codes[i] && it.x == x[i] && it.y == y[i] }
            if (slid != null) TapMap.Tap(codes[i], slid.downX, slid.downY)
            else TapMap.Tap(codes[i], x[i], y[i])
        }
    }

    /** The finger came down at [downX], [downY], off the key it typed, at [x], [y]. */
    @JvmStatic
    fun landed(code: Int, x: Int, y: Int, downX: Int, downY: Int) {
        if (landings.size >= MAX_LANDINGS) landings.removeFirst()
        landings.addLast(Landing(Character.toLowerCase(code), x, y, downX, downY))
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

    /** Text already typed is being deleted, undone or edited: learn nothing from the last words. */
    @JvmStatic
    fun removedText() = held.clear()

    /** A new text field: what was typed in the last one stayed. */
    @JvmStatic
    fun newInput(context: Context) {
        applyHeld(0)
        retyped.clear()
        if (!context.isDeviceLocked) publish(context)
    }

    private fun layoutOf(keyboard: Keyboard): List<TapMap.Key> = keyboard.sortedKeys
        .filter { it.code > 0 && Character.isLetter(it.code) }
        .map {
            TapMap.Key(Character.toLowerCase(it.code), it.x.toFloat(), it.y.toFloat(),
                it.width.toFloat(), it.height.toFloat())
        }

    /**
     * [word] went in for what [composer] holds. [learn] is false in private fields, and
     * [autocorrected] says that harf, not the user, chose a word other than the one typed.
     */
    @JvmStatic
    fun committed(
        context: Context, word: String, composer: WordComposer, learn: Boolean,
        autocorrected: Boolean,
    ) {
        val earlier = retyped.toList()
        retyped.clear()
        if (!learn || IncognitoMode.isEnabled() || context.isDeviceLocked) return
        if (!composer.isComposingWord || composer.isBatchMode) return
        // A word picked up again for editing: its taps are made up, and it may replace a held one
        if (composer.isResumed) return removedText()
        val keyboard = KeyboardSwitcher.getInstance().keyboard ?: return
        val layout = layoutOf(keyboard)
        if (layout.isEmpty() || keyboard.mOccupiedHeight <= 0) return

        held.addLast(Word(
            profileOf(context), keyboard.mOccupiedWidth.toFloat() / keyboard.mOccupiedHeight,
            taps(composer), word, earlier, layout, !autocorrected))
        if (applyHeld(HELD_WORDS)) save(context)
        publish(context)
    }

    /** Learns all but the newest [keep] words. True when it is time to save. */
    private fun applyHeld(keep: Int): Boolean {
        var due = false
        while (held.size > keep) {
            val word = held.removeFirst()
            val state = load(word.profile)
            state.map.fit(word.shape)
            state.map.learn(word.taps, word.meant, word.retyped, word.layout, word.teachChanges)
            if (++state.unsaved >= SAVE_EVERY) due = true
        }
        return due
    }

    /**
     * For autocorrect: moves the tap positions of a word being typed to where this person most
     * likely meant them. Null while the map has not proved better than the keys as drawn. Safe on
     * any thread: it never waits for the main one, which may be waiting for autocorrect.
     */
    fun adjuster(context: Context, keyboard: Keyboard): ((String, IntArray, IntArray) -> Unit)? {
        val (profile, map) = inUse ?: return null
        if (profile != profileOf(context)) return null
        val layout = layoutOf(keyboard)
        val letters = layout.map { it.code }.toSet()
        return { typed, x, y ->
            val codes = typed.lowercase().codePoints().toArray()
            for (i in 0 until minOf(codes.size, x.size, y.size)) {
                if (codes[i] !in letters || x[i] < 0 || y[i] < 0) continue
                val (toX, toY) = map.adjust(x[i].toFloat(), y[i].toFloat(), layout)
                x[i] = toX.roundToInt()
                y[i] = toY.roundToInt()
            }
        }
    }

    /** Learns the words still waiting and stores the maps: the keyboard is going away. */
    @JvmStatic
    fun finished(context: Context) {
        applyHeld(0)
        save(context)
    }

    @OptIn(DelicateCoroutinesApi::class)
    private fun save(context: Context) {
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
        held.clear()
        inUse = null
        context.dataStore.edit { preferences ->
            PROFILES.forEach { preferences.remove(setting(it).key) }
        }
    }
}
