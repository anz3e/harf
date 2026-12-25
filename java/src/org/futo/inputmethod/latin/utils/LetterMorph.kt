package org.futo.inputmethod.latin.utils

/**
 * Letter matching and motion for the suggestion strip animation. No Android imports.
 *
 * When a word in a strip slot changes, letters that both words share glide to their new places. The
 * other letters fade, and travel along with the nearest shared letter so the word moves as one.
 */
object LetterMorph {
    const val DURATION_MS = 250

    /** Longer texts fade as a whole. */
    const val MAX_SPLIT_LENGTH = 32

    /**
     * True if [text] can be drawn one character at a time without looking different. Joined scripts
     * (Urdu, Arabic, Devanagari...), emoji, combining marks and surrogate pairs can't.
     */
    fun canSplit(text: String): Boolean {
        if (text.length > MAX_SPLIT_LENGTH) return false
        return text.all { c ->
            when (Character.getType(c).toByte()) {
                Character.SURROGATE,
                Character.NON_SPACING_MARK,
                Character.ENCLOSING_MARK,
                Character.COMBINING_SPACING_MARK,
                Character.FORMAT,
                Character.CONTROL,
                Character.PRIVATE_USE,
                Character.UNASSIGNED,
                Character.OTHER_SYMBOL -> false

                else -> when (Character.UnicodeScript.of(c.code)) {
                    Character.UnicodeScript.LATIN,
                    Character.UnicodeScript.GREEK,
                    Character.UnicodeScript.CYRILLIC,
                    Character.UnicodeScript.ARMENIAN,
                    Character.UnicodeScript.GEORGIAN,
                    Character.UnicodeScript.COMMON -> true
                    else -> false
                }
            }
        }
    }

    /**
     * For each character of [new], the index of the character of [old] it comes from, or -1. Matches
     * never cross each other. The shared beginning and end are kept first, then the longest common
     * subsequence of what is between them.
     */
    fun match(old: String, new: String): IntArray {
        val result = IntArray(new.length) { -1 }
        val limit = minOf(old.length, new.length)
        var start = 0
        while (start < limit && old[start] == new[start]) {
            result[start] = start
            start++
        }
        var oldEnd = old.length
        var newEnd = new.length
        while (oldEnd > start && newEnd > start && old[oldEnd - 1] == new[newEnd - 1]) {
            oldEnd--
            newEnd--
            result[newEnd] = oldEnd
        }

        val rows = oldEnd - start
        val cols = newEnd - start
        if (rows == 0 || cols == 0) return result
        val lengths = Array(rows + 1) { IntArray(cols + 1) }
        for (i in rows - 1 downTo 0) {
            for (j in cols - 1 downTo 0) {
                lengths[i][j] = if (old[start + i] == new[start + j]) {
                    lengths[i + 1][j + 1] + 1
                } else {
                    maxOf(lengths[i + 1][j], lengths[i][j + 1])
                }
            }
        }
        var i = 0
        var j = 0
        while (i < rows && j < cols) {
            when {
                old[start + i] == new[start + j] -> {
                    result[start + j] = start + i
                    i++
                    j++
                }
                lengths[i + 1][j] >= lengths[i][j + 1] -> i++
                else -> j++
            }
        }
        return result
    }

    internal fun easeInOut(t: Float) = t * t * (3f - 2f * t)
    internal fun easeOut(t: Float) = 1f - (1f - t) * (1f - t) * (1f - t)
    internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    internal fun segment(t: Float, start: Float, length: Float) =
        ((t - start) / length).coerceIn(0f, 1f)
}

/**
 * One drawn piece of a word: a letter, or a whole word that can't be split.
 *
 * @param homeX left edge when at rest, relative to the word's center, before fitting to the slot
 */
class MorphPiece<T>(val content: T, val homeX: Float, val width: Float) {
    /** What to draw now. [x] is the left edge relative to the slot's center. */
    var x = 0f
        internal set
    var alpha = 1f
        internal set
    /** Size of the letter itself, around its middle. */
    var scale = 1f
        internal set
    /** Horizontal squeeze that makes long words fit. */
    var fit = 1f
        internal set

    internal var fromX = 0f
    internal var fromAlpha = 0f
    internal var fromScale = 1f
    internal var fromFit = 1f

    /** Index in the current word of the shared letter this one travels with, or -1. */
    internal var anchor = -1
    internal var isShared = false
    internal var fadeStart = 0f
    internal var fadeLength = 1f

    internal fun captureFrom(other: MorphPiece<T>) {
        fromX = other.x
        fromAlpha = other.alpha
        fromScale = other.scale
        fromFit = other.fit
    }
}

/**
 * What is on screen in one strip slot, and where each piece is heading.
 *
 * Always starts the next change from the last drawn state, so changing the word during an animation
 * redirects the letters instead of restarting or skipping.
 */
class LetterMorphState<T> {
    var text: String? = null
        private set
    var current: List<MorphPiece<T>> = emptyList()
        private set
    var leaving: List<MorphPiece<T>> = emptyList()
        private set

    private var letters = false
    private var settled = true
    private var easeFromMoving = false
    private var leaveScale = 1f
    private var lastFit = 1f

    /** Shows [text] at once. */
    fun snapTo(text: String, pieces: List<MorphPiece<T>>) {
        this.text = text
        current = pieces
        leaving = emptyList()
        letters = pieces.size == text.length && LetterMorph.canSplit(text)
        step(1f, 1f)
    }

    /** Swaps in newly styled [pieces] of the same text, leaving any running animation as it is. */
    fun restyle(pieces: List<MorphPiece<T>>) {
        if (pieces.size != current.size) return snapTo(text.orEmpty(), pieces)
        pieces.forEachIndexed { i, piece ->
            val old = current[i]
            piece.x = old.x
            piece.alpha = old.alpha
            piece.scale = old.scale
            piece.fit = old.fit
            piece.fromX = old.fromX
            piece.fromAlpha = old.fromAlpha
            piece.fromScale = old.fromScale
            piece.fromFit = old.fromFit
            piece.anchor = old.anchor
            piece.isShared = old.isShared
            piece.fadeStart = old.fadeStart
            piece.fadeLength = old.fadeLength
        }
        current = pieces
    }

    /** Starts moving to [text]. Follow with [step] from 0 to 1. */
    fun morphTo(text: String, pieces: List<MorphPiece<T>>) {
        val old = current
        val oldText = this.text.orEmpty()
        val newLetters = pieces.size == text.length && LetterMorph.canSplit(text)
        val byLetter = letters && newLetters
        val interrupted = !settled

        val origins =
            if (byLetter) LetterMorph.match(oldText, text) else IntArray(pieces.size) { -1 }
        val destinations = IntArray(old.size) { -1 }
        origins.forEachIndexed { new, from -> if (from >= 0) destinations[from] = new }

        val arrivals = origins.count { it < 0 }
        val arrivalStep = if (byLetter) minOf(0.1f, 0.5f / maxOf(1, arrivals - 1)) else 0f
        var arrival = 0
        pieces.forEachIndexed { i, piece ->
            piece.isShared = origins[i] >= 0
            if (piece.isShared) {
                piece.captureFrom(old[origins[i]])
                piece.fadeStart = 0f
                piece.fadeLength = 0.4f
            } else {
                piece.anchor = nearest(i, pieces.size, before = true) { j ->
                    if (origins[j] >= 0) j else -1
                }
                piece.fadeStart = arrivalStep * arrival++
                piece.fadeLength = 0.5f
                piece.fromScale = if (byLetter) ARRIVE_SCALE else 1f
            }
        }

        val stillLeaving = ArrayList<MorphPiece<T>>()
        for (piece in leaving) {
            if (piece.alpha < 0.02f || stillLeaving.size >= MAX_LEAVING) continue
            piece.captureFrom(piece)
            // Keep travelling with the same letter if the new word has it too.
            piece.anchor = if (piece.anchor in destinations.indices) destinations[piece.anchor] else -1
            piece.fadeStart = 0f
            piece.fadeLength = 0.3f
            stillLeaving.add(piece)
        }
        val departures = destinations.count { it < 0 }
        val departureStep = if (byLetter) minOf(0.08f, 0.4f / maxOf(1, departures - 1)) else 0f
        var departure = 0
        old.forEachIndexed { i, piece ->
            if (destinations[i] < 0) {
                val start = departureStep * departure++
                if (piece.alpha >= 0.02f) {
                    piece.captureFrom(piece)
                    piece.isShared = false
                    piece.anchor = nearest(i, old.size, before = false) { j -> destinations[j] }
                    piece.fadeStart = start
                    piece.fadeLength = 0.5f
                    stillLeaving.add(piece)
                }
            }
        }

        this.text = text
        current = pieces
        leaving = stillLeaving
        letters = newLetters
        easeFromMoving = interrupted
        leaveScale = if (byLetter) LEAVE_SCALE else 1f
        settled = false
        step(0f, lastFit) // so that a change that comes before the next frame has a start too
    }

    /**
     * Updates every piece for [progress] (0 to 1, linear in time).
     *
     * @param fit horizontal squeeze of the current word in its slot
     */
    fun step(progress: Float, fit: Float) {
        lastFit = fit
        if (progress >= 1f) {
            for (piece in current) {
                piece.x = piece.homeX * fit
                piece.alpha = 1f
                piece.scale = 1f
                piece.fit = fit
            }
            leaving = emptyList()
            settled = true
            return
        }

        // A redirected letter is already moving, so it must not slow down to a stop first.
        val move =
            if (easeFromMoving) LetterMorph.easeOut(progress) else LetterMorph.easeInOut(progress)
        for (piece in current) {
            if (!piece.isShared) continue
            val fade = LetterMorph.segment(progress, piece.fadeStart, piece.fadeLength)
            piece.x = LetterMorph.lerp(piece.fromX, piece.homeX * fit, move)
            piece.fit = LetterMorph.lerp(piece.fromFit, fit, move)
            piece.alpha = LetterMorph.lerp(piece.fromAlpha, 1f, fade)
            piece.scale = LetterMorph.lerp(piece.fromScale, 1f, fade)
        }
        for (piece in current) {
            if (piece.isShared) continue
            val fade = LetterMorph.segment(progress, piece.fadeStart, piece.fadeLength)
            val anchor = current.getOrNull(piece.anchor)
            piece.x = piece.homeX * fit + (if (anchor != null) anchor.x - anchor.homeX * fit else 0f)
            piece.fit = fit
            piece.alpha = fade
            piece.scale = LetterMorph.lerp(piece.fromScale, 1f, fade)
        }
        for (piece in leaving) {
            val fade = LetterMorph.segment(progress, piece.fadeStart, piece.fadeLength)
            val anchor = current.getOrNull(piece.anchor)
            piece.x = piece.fromX + (if (anchor != null) anchor.x - anchor.fromX else 0f)
            piece.alpha = piece.fromAlpha * (1f - fade)
            piece.scale = LetterMorph.lerp(piece.fromScale, minOf(piece.fromScale, leaveScale), fade)
        }
    }

    /** Result of [pick] for the closest index to [from] where it isn't -1, or -1. */
    private inline fun nearest(from: Int, size: Int, before: Boolean, pick: (Int) -> Int): Int {
        for (distance in 1 until size) {
            for (side in 0..1) {
                val index = if ((side == 0) == before) from - distance else from + distance
                if (index !in 0 until size) continue
                val picked = pick(index)
                if (picked >= 0) return picked
            }
        }
        return -1
    }

    private companion object {
        const val ARRIVE_SCALE = 0.7f
        const val LEAVE_SCALE = 0.7f
        const val MAX_LEAVING = 40
    }
}
