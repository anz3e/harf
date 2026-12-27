package org.futo.inputmethod.latin.utils

/**
 * Where someone's taps land on each key, as fractions of the key, so that it holds on any size of
 * keyboard. For now it only learns and keeps score: [score] counts the taps a shift by these
 * offsets would have fixed or broken, and typing is not changed.
 *
 * Kept free of Android so it can be unit tested.
 */
class TapMap(
    /** Keyboard width over height when this was learned, 0 while unknown. */
    var shape: Float = 0f,
    var fixed: Int = 0,
    var broken: Int = 0,
    val keys: MutableMap<Int, Offset> = mutableMapOf(),
) {
    /** The mean offset of [count] taps from the middle of a key. */
    data class Offset(val count: Int, val x: Float, val y: Float)

    /** Where a letter key is, in any unit as long as the taps use the same. */
    data class Key(val code: Int, val x: Float, val y: Float, val width: Float, val height: Float) {
        val centreX get() = x + width / 2
        val centreY get() = y + height / 2
    }

    /** One typed letter and where it was tapped. */
    data class Tap(val code: Int, val x: Int, val y: Int)

    val total: Int get() = keys.values.sumOf { it.count }

    fun add(code: Int, dx: Float, dy: Float) {
        // Further than a key away says nothing about aim
        if (Math.abs(dx) > 1f || Math.abs(dy) > 1f) return
        val old = keys[code] ?: Offset(0, 0f, 0f)
        val count = minOf(old.count + 1, MEMORY)
        keys[code] = Offset(count, old.x + (dx - old.x) / count, old.y + (dy - old.y) / count)
    }

    /** The offset to expect on [code]: its own, leaning on all keys while it has few taps. */
    fun offset(code: Int): Pair<Float, Float> {
        val all = total
        if (all == 0) return 0f to 0f
        val meanX = keys.values.fold(0f) { sum, o -> sum + o.x * o.count } / all
        val meanY = keys.values.fold(0f) { sum, o -> sum + o.y * o.count } / all
        val own = keys[code] ?: return meanX to meanY
        val weight = own.count + PRIOR
        return (own.count * own.x + PRIOR * meanX) / weight to
                (own.count * own.y + PRIOR * meanY) / weight
    }

    /**
     * Makes this fit a keyboard of [newShape]. A map learned on a clearly different shape, as after
     * restoring a backup on another phone, is trusted less, so new taps soon outweigh it.
     */
    fun fit(newShape: Float) {
        if (newShape <= 0f) return
        if (shape > 0f && Math.abs(newShape - shape) / shape > SHAPE_TOLERANCE) {
            for ((code, offset) in keys.toMap()) {
                keys[code] = offset.copy(count = minOf(offset.count, TRUST_ON_NEW_SHAPE))
            }
        }
        shape = newShape
    }

    /**
     * Learns from a finished word: [taps] as typed and [meant], the word that went in. A tap counts
     * only where the letter meant is the one typed or a neighbour of it, so that a rewritten word
     * teaches nothing. [retyped] are taps that were deleted, each with its place in the word.
     */
    fun learn(taps: List<Tap>, meant: String, retyped: List<Pair<Int, Tap>>, layout: List<Key>) {
        val letters = meant.lowercase().codePoints().toArray()
        val byCode = layout.associateBy { it.code }
        if (letters.size == taps.size) {
            taps.forEachIndexed { i, tap -> learnOne(tap, letters[i], byCode) }
        }
        for ((place, tap) in retyped) {
            val letter = letters.getOrNull(place) ?: continue
            if (letter != tap.code) learnOne(tap, letter, byCode)
        }
    }

    private fun learnOne(tap: Tap, letter: Int, layout: Map<Int, Key>) {
        if (tap.x < 0 || tap.y < 0) return // long pressed, or not from a finger
        val typed = layout[tap.code] ?: return
        val meant = layout[letter] ?: return
        if (!neighbours(typed, meant)) return
        if (total >= ENOUGH) score(tap, letter, layout.values)
        add(letter, (tap.x - meant.centreX) / meant.width, (tap.y - meant.centreY) / meant.height)
    }

    /** Counts whether shifting [tap] by the learned offsets would have changed it for the better. */
    private fun score(tap: Tap, meant: Int, layout: Collection<Key>) {
        val shifted = layout.minByOrNull { key ->
            val (dx, dy) = offset(key.code)
            val x = (tap.x - key.centreX) / key.width - dx
            val y = (tap.y - key.centreY) / key.height - dy
            x * x + y * y
        }?.code ?: return
        if (shifted == tap.code) return
        if (shifted == meant) fixed++ else if (tap.code == meant) broken++
    }

    private fun neighbours(a: Key, b: Key) =
        Math.abs(a.centreX - b.centreX) <= 1.6f * a.width &&
                Math.abs(a.centreY - b.centreY) <= 1.6f * a.height

    fun serialize(): String = buildString {
        append("$shape\t$fixed\t$broken")
        for ((code, o) in keys) append("\n$code\t${o.count}\t${o.x}\t${o.y}")
    }

    companion object {
        /** After this many taps on a key, newer ones keep weighing as much as this one. */
        const val MEMORY = 200
        /** Taps needed before there is anything to keep score of. */
        const val ENOUGH = 200
        private const val PRIOR = 20
        private const val TRUST_ON_NEW_SHAPE = 10
        private const val SHAPE_TOLERANCE = 0.1f

        fun parse(text: String): TapMap {
            val lines = text.lines()
            val head = lines.first().split('\t')
            val map = TapMap(
                head.getOrNull(0)?.toFloatOrNull() ?: 0f,
                head.getOrNull(1)?.toIntOrNull() ?: 0,
                head.getOrNull(2)?.toIntOrNull() ?: 0,
            )
            for (line in lines.drop(1)) {
                val parts = line.split('\t')
                if (parts.size != 4) continue
                map.keys[parts[0].toIntOrNull() ?: continue] = Offset(
                    parts[1].toIntOrNull() ?: continue,
                    parts[2].toFloatOrNull() ?: continue,
                    parts[3].toFloatOrNull() ?: continue,
                )
            }
            return map
        }
    }
}
