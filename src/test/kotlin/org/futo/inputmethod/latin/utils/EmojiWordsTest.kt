package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmojiWordsTest {
    private val words = EmojiWords.parse(File("java/res/raw/harf_emoji_words.txt").readText())

    @Test
    fun showsEmojisWhileTheWordIsStillBeingTyped() {
        assertEquals("👍", words.suggest("thum", typedIsWord = false).first())
        assertEquals("👍", words.suggest("thumb").first())
        assertEquals("🤦", words.suggest("face").first())
        assertEquals("😍", words.suggest("lov", predicted = "love", typedIsWord = false).first())
    }

    @Test
    fun matchesWhatSwiftKeyShowed() {
        assertEquals(listOf("😆", "🤣", "😅"), words.suggest("haha"))
        assertEquals(listOf("😬", "😁", "😃"), words.suggest("lol"))
        assertEquals(listOf("😬", "😄", "😃"), words.suggest("laugh"))
        assertEquals(listOf("😠", "😡", "🤬"), words.suggest("angry"))
        assertEquals(listOf("🌚", "🌜"), words.suggest("moon").take(2))
        assertEquals("😘", words.suggest("kiss").first())
        assertEquals("😍", words.suggest("love").first())
        assertEquals("❤️", words.suggest("heart").first())
    }

    @Test
    fun followsWhatWasPicked() {
        val picks = mapOf("🤣" to 3)
        assertEquals("🤣", words.suggest("haha", picks = { picks[it] ?: 0 }).first())
    }

    @Test
    fun staysQuietForOrdinaryWords() {
        for (word in listOf("the", "man", "for", "what", "hai", "a", "i", "th")) {
            assertEquals(word, emptyList<String>(), words.suggest(word))
        }
    }

    @Test
    fun usesTheWiderTableAndForgivesOneSlip() {
        assertEquals(listOf("🦒"), words.suggest("giraffe", fallback = { "🦒" }))
        assertTrue("🎂" in words.suggest("birtday", typedIsWord = false))
    }
}
