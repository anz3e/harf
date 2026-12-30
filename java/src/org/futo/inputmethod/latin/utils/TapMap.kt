package org.futo.inputmethod.latin.utils

/**
 * Where someone's taps land on each key, as fractions of the key, so that it holds on any size of
 * keyboard: the middle of them and how far they scatter. Autocorrect only hears of it once
 * [helping] says that going by the map beats going by the keys as drawn; until then it keeps score.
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
    /** The mean offset of [count] taps from the middle of a key, and their variance around it. */
    data class Offset(
        val count: Int, val x: Float, val y: Float,
        val varX: Float = 0f, val varY: Float = 0f,
    )

    /** Where a letter key is, in any unit as long as the taps use the same. */
    data class Key(val code: Int, val x: Float, val y: Float, val width: Float, val height: Float) {
        val centreX get() = x + width / 2
        val centreY get() = y + height / 2
    }

    /** One typed letter and where it was tapped. */
    data class Tap(val code: Int, val x: Int, val y: Int)

    val total: Int get() = keys.values.sumOf { it.count }

    /** Whether going by the map has clearly done better than going by the keys as drawn. */
    val helping: Boolean
        get() = total >= ENOUGH && fixed >= MIN_FIXED && fixed >= 2 * broken

    fun copy() = TapMap(shape, fixed, broken, keys.toMutableMap())

    fun add(code: Int, dx: Float, dy: Float) {
        // Further than a key away says nothing about aim
        if (Math.abs(dx) > 1f || Math.abs(dy) > 1f) return
        val old = keys[code] ?: Offset(0, 0f, 0f)
        // Once [MEMORY] taps are in, each new one replaces a little of the old ones
        val count = minOf(old.count + 1, MEMORY)
        val share = 1f / count
        val awayX = dx - old.x
        val awayY = dy - old.y
        keys[code] = Offset(
            count,
            old.x + awayX * share,
            old.y + awayY * share,
            (1 - share) * (old.varX + share * awayX * awayX),
            (1 - share) * (old.varY + share * awayY * awayY),
        )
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

    /** How far taps on [code] scatter (standard deviation), across and down, in key sizes. */
    fun spread(code: Int): Pair<Float, Float> {
        val own = keys[code] ?: return DEFAULT_SPREAD to DEFAULT_SPREAD
        val weight = own.count + PRIOR
        val usual = DEFAULT_SPREAD * DEFAULT_SPREAD
        fun blend(variance: Float) = Math.sqrt(
            ((own.count * variance + PRIOR * usual) / weight).toDouble()
        ).toFloat().coerceIn(MIN_SPREAD, MAX_SPREAD)
        return blend(own.varX) to blend(own.varY)
    }

    /** How well the key explains a tap at [x], [y], as a log likelihood. */
    private fun fitOf(key: Key, x: Float, y: Float): Double {
        val (meanX, meanY) = offset(key.code)
        val (sx, sy) = spread(key.code)
        val dx = ((x - key.centreX) / key.width - meanX) / sx
        val dy = ((y - key.centreY) / key.height - meanY) / sy
        return -0.5 * (dx * dx + dy * dy) - Math.log((sx * sy).toDouble())
    }

    private fun nearest(x: Float, y: Float, layout: Collection<Key>): Key? = layout.minByOrNull {
        val dx = (x - it.centreX) / it.width
        val dy = (y - it.centreY) / it.height
        dx * dx + dy * dy
    }

    /** A tap this near the middle of a key is that key, however the neighbours' taps scatter. */
    private fun isDeadCentre(key: Key, x: Float, y: Float) =
        Math.abs(x - key.centreX) <= PROTECTED * key.width &&
                Math.abs(y - key.centreY) <= PROTECTED * key.height

    /** The letter most likely meant by a tap at [x], [y]. */
    fun likely(x: Float, y: Float, layout: Collection<Key>): Int? {
        val near = nearest(x, y, layout) ?: return null
        if (isDeadCentre(near, x, y)) return near.code
        return layout.filter { neighbours(near, it) }.maxByOrNull { fitOf(it, x, y) }?.code
    }

    /**
     * Where to tell autocorrect the tap at [x], [y] was: moved toward the letters it most likely
     * meant, going by this map. Harder to move while there are few taps to go on.
     */
    fun adjust(x: Float, y: Float, layout: Collection<Key>): Pair<Float, Float> {
        val near = nearest(x, y, layout) ?: return x to y
        if (isDeadCentre(near, x, y)) return x to y
        val candidates = layout.filter { neighbours(near, it) }
        val fits = candidates.map { fitOf(it, x, y) }
        val best = fits.maxOrNull() ?: return x to y
        var sum = 0.0
        var toX = 0.0
        var toY = 0.0
        candidates.forEachIndexed { i, key ->
            val weight = Math.exp(fits[i] - best)
            sum += weight
            toX += weight * key.centreX
            toY += weight * key.centreY
        }
        val trust = minOf(1f, total.toFloat() / FULL_TRUST)
        return (x + trust * ((toX / sum).toFloat() - x)) to (y + trust * ((toY / sum).toFloat() - y))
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
            fixed = 0
            broken = 0
        }
        shape = newShape
    }

    /**
     * Learns from a finished word: [taps] as typed and [meant], the word that stayed. A tap counts
     * only where the letter meant is the one typed or a neighbour of it, so that a rewritten word
     * teaches nothing. [retyped] are taps that were deleted, each with its place in the word.
     * With [teachChanges] off the letters were changed by autocorrect, a guess: those taps are
     * scored but not learned from.
     */
    fun learn(
        taps: List<Tap>, meant: String, retyped: List<Pair<Int, Tap>>, layout: List<Key>,
        teachChanges: Boolean = true,
    ) {
        val letters = meant.lowercase().codePoints().toArray()
        val byCode = layout.associateBy { it.code }
        if (letters.size == taps.size) {
            taps.forEachIndexed { i, tap ->
                learnOne(tap, letters[i], byCode, teachChanges || tap.code == letters[i])
            }
        }
        for ((place, tap) in retyped) {
            val letter = letters.getOrNull(place) ?: continue
            val kept = teachChanges || taps.getOrNull(place)?.code == letter
            if (letter != tap.code && kept) learnOne(tap, letter, byCode, true)
        }
    }

    private fun learnOne(tap: Tap, letter: Int, layout: Map<Int, Key>, teach: Boolean) {
        if (tap.x < 0 || tap.y < 0) return // long pressed, or not from a finger
        val typed = layout[tap.code] ?: return
        val meant = layout[letter] ?: return
        if (!neighbours(typed, meant)) return
        if (total >= ENOUGH) score(tap, letter, layout.values)
        if (teach) {
            add(letter, (tap.x - meant.centreX) / meant.width, (tap.y - meant.centreY) / meant.height)
        }
    }

    /** Counts whether going by the map would have changed this tap for the better or worse. */
    private fun score(tap: Tap, meant: Int, layout: Collection<Key>) {
        val byMap = likely(tap.x.toFloat(), tap.y.toFloat(), layout) ?: return
        if (byMap == tap.code) return
        if (byMap == meant) fixed++ else if (tap.code == meant) broken++
        // Lately counts for more than long ago
        if (fixed + broken > SCORE_MEMORY) {
            fixed /= 2
            broken /= 2
        }
    }

    private fun neighbours(a: Key, b: Key) =
        Math.abs(a.centreX - b.centreX) <= 1.6f * a.width &&
                Math.abs(a.centreY - b.centreY) <= 1.6f * a.height

    fun serialize(): String = buildString {
        append("$shape\t$fixed\t$broken\t$FORMAT")
        for ((code, o) in keys) append("\n$code\t${o.count}\t${o.x}\t${o.y}\t${o.varX}\t${o.varY}")
    }

    companion object {
        /** After this many taps on a key, newer ones keep weighing as much as this one. */
        const val MEMORY = 200
        /** Taps needed before there is anything to keep score of. */
        const val ENOUGH = 200
        /** Taps at which autocorrect goes all the way by the map. */
        const val FULL_TRUST = 1000
        private const val MIN_FIXED = 10
        private const val SCORE_MEMORY = 200
        private const val PRIOR = 20
        private const val TRUST_ON_NEW_SHAPE = 10
        private const val SHAPE_TOLERANCE = 0.1f
        /** Scatter assumed for a key with no taps yet, a quarter of a key. */
        const val DEFAULT_SPREAD = 0.25f
        private const val MIN_SPREAD = 0.12f
        private const val MAX_SPREAD = 0.45f
        /** Half the width of the middle of a key that stays that key, in key sizes. */
        private const val PROTECTED = 0.25f
        /** Stored after the score. Scores kept another way, without it, start again. */
        private const val FORMAT = 2

        fun parse(text: String): TapMap {
            val lines = text.lines()
            val head = lines.first().split('\t')
            val current = head.getOrNull(3) == FORMAT.toString()
            val map = TapMap(
                head.getOrNull(0)?.toFloatOrNull() ?: 0f,
                if (current) head.getOrNull(1)?.toIntOrNull() ?: 0 else 0,
                if (current) head.getOrNull(2)?.toIntOrNull() ?: 0 else 0,
            )
            val usual = DEFAULT_SPREAD * DEFAULT_SPREAD
            for (line in lines.drop(1)) {
                val parts = line.split('\t')
                if (parts.size != 4 && parts.size != 6) continue
                map.keys[parts[0].toIntOrNull() ?: continue] = Offset(
                    parts[1].toIntOrNull()?.coerceAtMost(MEMORY) ?: continue,
                    parts[2].toFloatOrNull() ?: continue,
                    parts[3].toFloatOrNull() ?: continue,
                    parts.getOrNull(4)?.toFloatOrNull() ?: usual,
                    parts.getOrNull(5)?.toFloatOrNull() ?: usual,
                )
            }
            return map
        }
    }
}
