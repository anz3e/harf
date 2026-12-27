package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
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
        assertEquals(3, back.fixed)
        back.fit(1.65f)
        assertEquals(50, back.total)
        back.fit(2.4f)
        assertEquals(10, back.total)
        assertTrue(TapMap.parse("").keys.isEmpty())
    }
}
