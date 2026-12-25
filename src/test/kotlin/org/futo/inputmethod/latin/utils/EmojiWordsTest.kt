package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmojiWordsTest {
    private val list = EmojiWords.parseList(File("java/res/raw/harf_emoji_words.txt").readText())
    private val words = EmojiWords(list)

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

    @Test
    fun followsTheWordFromHalfTypedToMistyped() {
        for (typed in listOf("thu", "thum", "thumb")) {
            assertEquals(typed, "👍", words.suggest(typed, typedIsWord = false).first())
        }
        for (typed in listOf("face", "facep", "facepa", "facepalm", "facpalm", "facepaml")) {
            assertEquals(typed, "🤦", words.suggest(typed, typedIsWord = false).first())
        }
        // Too little typed to tell, until picks say otherwise.
        assertEquals(emptyList<String>(), words.suggest("fac", typedIsWord = false))
    }

    @Test
    fun endearments() {
        assertEquals(listOf("❤️", "😘", "🥰"), words.suggest("jaan"))
        assertEquals(listOf("❤️", "😘", "🥰"), words.suggest("janeman"))
        assertEquals(listOf("🥰", "😍", "🤗"), words.suggest("paali"))
        assertEquals(listOf("🥰", "😍", "🤗"), words.suggest("pyari"))
    }

    private fun picked(vararg picks: Pair<String, String>) =
        picks.fold(EmojiLearning()) { all, (word, emoji) -> all.plus(word, emoji) }

    private fun with(learned: EmojiLearning, edits: Map<String, List<String>> = emptyMap()) =
        EmojiWords(list, edits, learned)

    @Test
    fun showsEarlierWithEveryPick() {
        val once = picked("facep" to "🤦")
        val twice = once.plus("facep", "🤦")
        val thrice = twice.plus("facep", "🤦")
        assertEquals(emptyList<String>(), with(twice).suggest("fac", typedIsWord = false))
        assertEquals("🤦", with(thrice).suggest("fac", typedIsWord = false).first())
        // Never from fewer than three letters.
        val often = (1..20).fold(thrice) { all, _ -> all.plus("facep", "🤦") }
        assertEquals(emptyList<String>(), with(often).suggest("fa", typedIsWord = false))
        // Picks at different stages of the same word add up.
        val stages = picked("face" to "🤦", "facep" to "🤦")
        assertEquals("🤦", with(stages).suggest("fac", typedIsWord = false).first())
    }

    @Test
    fun learnsAnyEmojiForAnyWord() {
        val learned = picked("kamran" to "🦖", "kamran" to "🦖", "kamran" to "🦖")
        assertEquals(emptyList<String>(), with(learned).suggest("kam", typedIsWord = false))
        assertEquals(listOf("🦖"), with(learned).suggest("kamr", typedIsWord = false))
        assertEquals(listOf("🦖"), with(learned).suggest("kamran", typedIsWord = false))
        assertEquals(listOf("🦖"), with(learned).suggest("kamrna", typedIsWord = false))
        // What was picked for a listed word comes before the list's own.
        assertEquals("🙃", with(picked("haha" to "🙃")).suggest("haha").first())
    }

    @Test
    fun learningLeavesShortRealWordsAlone() {
        val learned = picked("many" to "🐒", "many" to "🐒", "many" to "🐒")
        assertEquals(emptyList<String>(), with(learned).suggest("man"))
        assertEquals(emptyList<String>(), with(picked("they" to "🐒", "they" to "🐒")).suggest("the"))
    }

    @Test
    fun ownEntriesWin() {
        val learned = picked("haha" to "🙃", "facepalm" to "🤦", "karachi" to "🌊")
        val edits = mapOf("haha" to listOf("💀"), "love" to emptyList(), "karachi" to listOf("🏙️"))
        val mine = with(learned, edits)
        assertEquals(listOf("💀"), mine.suggest("haha", picks = { if (it == "🤣") 9 else 0 }))
        assertEquals(emptyList<String>(), mine.suggest("love", fallback = { "💌" }))
        assertEquals(listOf("🏙️"), mine.suggest("karachi"))
        assertEquals(listOf("🏙️"), mine.suggest("karac", typedIsWord = false))
        // A removed word doesn't come back half typed or as the predicted word.
        val lov = mine.suggest("lov", predicted = "love", typedIsWord = false, fallback = { w -> "💌".takeIf { w == "love" } })
        assertTrue(lov.toString(), "💌" !in lov)
    }

    @Test
    fun widerTableHalfTypedAndMistyped() {
        val table = mapOf("giraffe" to "🦒", "pineapple" to "🍍")
        fun wide(typed: String, predicted: String? = null) = words.suggest(
            typed, predicted, typedIsWord = false, fallback = { table[it] }, fallbackWords = table.keys
        )
        assertEquals(listOf("🦒"), wide("gira"))
        assertEquals(listOf("🦒"), wide("girafe"))
        assertEquals(listOf("🦒"), wide("girafe", predicted = "giraffe"))
        assertEquals(listOf("🍍"), wide("pinea"))
        assertEquals(emptyList<String>(), wide("pine"))
        // The keyboard expects another word.
        assertEquals(emptyList<String>(), wide("gira", predicted = "girard"))
    }

    @Test
    fun learningKeepsOnlyPlainWordsAndSurvivesStorage() {
        val learned = picked(
            "Facep" to "🤦", "facep" to "🤦", "hunter2" to "🙈", "a@b.com" to "🙈",
            "ok" to "👍", "two words" to "🙈", "پیار" to "❤️"
        )
        assertEquals(setOf("facep", "پیار"), learned.words.keys)
        assertEquals(learned.words, EmojiLearning.parse(learned.serialize()).words)
        assertEquals(setOf("پیار"), learned.minus("facep").words.keys)
        assertTrue(EmojiLearning.parse("junk\n\tx=1\nword\tx=y").words.isEmpty())
    }

    @Test
    fun learningStaysBounded() {
        val letters = ('a'..'z').toList()
        var learned = picked("keepme" to "🤦", "keepme" to "🤦")
        for (a in letters) for (b in letters) learned = learned.plus("xx$a$b", "🐒")
        assertEquals(500, learned.words.size)
        assertTrue("keepme" in learned.words)
        assertTrue("the newest stays", "xxzz" in learned.words)
    }

    @Test
    fun readsEmojisAsTyped() {
        assertEquals(listOf("❤️", "😘", "🥰"), EmojiEdits.splitEmojis("❤️😘 🥰"))
        assertEquals(listOf("🤦‍♂️", "👍🏽", "🇵🇰", "🇦🇪", "1️⃣"),
            EmojiEdits.splitEmojis("🤦‍♂️👍🏽🇵🇰🇦🇪1️⃣"))
        assertEquals(listOf("🔥"), EmojiEdits.splitEmojis("fire 12 🔥🔥!"))
        assertEquals("jaan", EmojiEdits.cleanWord(" Jaan "))
        assertEquals(null, EmojiEdits.cleanWord("two words"))
        val edits = mapOf("jaan" to listOf("❤️", "😘"), "love" to emptyList())
        assertEquals(edits, EmojiEdits.parse(EmojiEdits.serialize(edits)))
    }
}
