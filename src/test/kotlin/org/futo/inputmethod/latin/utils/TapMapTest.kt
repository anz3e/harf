package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TapMapTest {
    // A row of three keys, 100 wide and 150 tall
    private val layout = "asd".mapIndexed { i, c -> TapMap.Key(c.code, i * 100f, 0f, 100f, 150f) }
    private fun tap(c: Char, x: Int, y: Int = 75) = TapMap.Tap(c.code, x, y)

    @Test
    fun learnsTheOffsetAsFractionsOfAKey() {
        val map = TapMap()
        repeat(10) { map.learn(listOf(tap('s', 170, 105)), "s", emptyList(), layout) }
        val (x, y) = map.offset('s'.code)
        assertEquals(0.2f, x, 0.001f)
        assertEquals(0.2f, y, 0.001f)
        // A key with no taps of its own leans on the others
        assertEquals(0.2f, map.offset('a'.code).first, 0.001f)
    }

    @Test
    fun learnsFromTheLetterThatWasMeant() {
        val map = TapMap()
        map.learn(listOf(tap('d', 205)), "s", emptyList(), layout)
        assertEquals(0.55f, map.keys['s'.code]!!.x, 0.001f)
        // Not a neighbour, another length, or a long press: nothing to learn
        map.learn(listOf(tap('a', 50)), "d", emptyList(), layout)
        map.learn(listOf(tap('a', 50)), "asd", emptyList(), layout)
        map.learn(listOf(tap('a', -1, -1)), "a", emptyList(), layout)
        assertEquals(1, map.total)
        // A letter deleted and typed again
        map.learn(listOf(tap('s', 150)), "s", listOf(0 to tap('d', 201)), layout)
        assertEquals(3, map.total)
    }

    @Test
    fun keepsScoreOnlyAfterEnoughTaps() {
        val map = TapMap()
        // This person lands well to the right of the middle
        repeat(TapMap.ENOUGH) { map.learn(listOf(tap('s', 180)), "s", emptyList(), layout) }
        assertEquals(0, map.fixed + map.broken)
        // Just into "d" while meaning "s": the offset would have put it on "s"
        map.learn(listOf(tap('d', 205)), "s", emptyList(), layout)
        assertEquals(1, map.fixed)
        // Just into "d" and meaning it: the offset would have broken that
        map.learn(listOf(tap('d', 205)), "d", emptyList(), layout)
        assertEquals(1, map.broken)
    }

    @Test
    fun survivesStorageAndTrustsAnotherShapeLess() {
        val map = TapMap(shape = 1.6f, fixed = 3, broken = 1)
        repeat(50) { map.add('a'.code, 0.1f, -0.2f) }
        val back = TapMap.parse(map.serialize())
        assertEquals(map.keys, back.keys)
        // A map stored before spread and the new score: the places are kept, the score starts again
        val old = TapMap.parse("1.6\t9\t2\n97\t30\t0.1\t-0.2")
        assertEquals(30, old.total)
        assertEquals(0, old.fixed + old.broken)
        assertEquals(3, back.fixed)
        back.fit(1.65f)
        assertEquals(50, back.total)
        back.fit(2.4f)
        assertEquals(10, back.total)
        assertTrue(TapMap.parse("").keys.isEmpty())
    }

    /** Lands well right of the middle of "s" and tightly; "d" is hit dead on. */
    private fun rightOfS() = TapMap().apply {
        repeat(150) {
            add('s'.code, if (it % 2 == 0) 0.3f else 0.4f, 0f)
            add('d'.code, if (it % 2 == 0) 0.05f else 0.15f, 0f)
        }
    }

    @Test
    fun knowsHowFarTapsScatter() {
        val tight = TapMap()
        val loose = TapMap()
        repeat(100) {
            tight.add('s'.code, if (it % 2 == 0) 0.05f else -0.05f, 0f)
            loose.add('s'.code, if (it % 2 == 0) 0.4f else -0.4f, 0f)
        }
        assertTrue(loose.spread('s'.code).first > tight.spread('s'.code).first + 0.15f)
        assertEquals(TapMap.DEFAULT_SPREAD, tight.spread('a'.code).first, 0.001f)
    }

    @Test
    fun aDeadCentreTapStaysItsKey() {
        val map = rightOfS()
        // Right of "s" by habit, so just into "d" means "s", but the middle of "d" is always "d"
        assertEquals('s'.code, map.likely(203f, 75f, layout))
        assertEquals('d'.code, map.likely(250f, 75f, layout))
        assertEquals(250f to 75f, map.adjust(250f, 75f, layout))
        assertTrue(map.adjust(203f, 75f, layout).first < 190f)
        assertNull(map.likely(10f, 10f, emptyList()))
    }

    @Test
    fun movesTapsLessWhileThereAreFew() {
        val few = TapMap()
        repeat(30) { few.add('s'.code, 0.35f, 0f); few.add('d'.code, 0.1f, 0f) }
        val moved = 203f - few.adjust(203f, 75f, layout).first
        assertTrue(moved > 0f && moved < 5f)
    }

    @Test
    fun helpsOnlyOnceItHasDoneClearlyBetter() {
        val map = rightOfS()
        assertFalse(map.helping)
        repeat(12) { map.learn(listOf(tap('d', 203)), "s", emptyList(), layout) }
        assertTrue(map.helping)
        // Breaking taps that were meant as typed switches it off again
        repeat(12) { map.learn(listOf(tap('d', 203)), "d", emptyList(), layout) }
        assertFalse(map.helping)
    }

    @Test
    fun doesNotLearnFromAutocorrectsGuess() {
        val map = TapMap()
        map.learn(listOf(tap('d', 205)), "s", emptyList(), layout, teachChanges = false)
        assertEquals(0, map.total)
        // The letters harf left alone still teach
        map.learn(listOf(tap('a', 50), tap('d', 205)), "as", emptyList(), layout, teachChanges = false)
        assertEquals(1, map.total)
        assertTrue('a'.code in map.keys)
    }
}
