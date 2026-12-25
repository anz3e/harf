package org.futo.inputmethod.latin.uix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QuickClipTest {

    @Test
    fun multipleRecentClipsAreChronologicalOldestToNewestAndCappedAtFour() {
        val now = 1_000_000L
        val candidates = listOf(
            QuickClipCandidate("1:old", now - QUICK_CLIP_WINDOW_MS - 1_000L, "expired"),
            QuickClipCandidate("2:first", now - 120_000L, "first"),
            QuickClipCandidate("3:second", now - 90_000L, "second"),
            QuickClipCandidate("4:third", now - 60_000L, "third"),
            QuickClipCandidate("5:fourth", now - 30_000L, "fourth"),
            QuickClipCandidate("6:fifth", now - 10_000L, "fifth"),
        )

        val state = QuickClip.buildStateFromCandidates(
            candidates = candidates,
            now = now,
            dismissedBefore = 0L,
            dismissedIds = emptySet(),
        )
        assertNotNull(state)
        assertEquals(
            listOf("second", "third", "fourth", "fifth"),
            state!!.texts.map { it.text }
        )
    }

    @Test
    fun usingOneClipRemovesOnlyThatClipLeavingRestInOrder() {
        val now = 1_000_000L
        val candidates = listOf(
            QuickClipCandidate("1:a", now - 40_000L, "Alice"),
            QuickClipCandidate("2:b", now - 20_000L, "alice@example.com"),
            QuickClipCandidate("3:c", now - 10_000L, "https://example.com/x"),
        )

        val state = QuickClip.buildStateFromCandidates(
            candidates = candidates,
            now = now,
            dismissedBefore = 0L,
            dismissedIds = emptySet(),
        )!!
        assertEquals(
            listOf(QuickClipKind.FullString, QuickClipKind.EmailAddress, QuickClipKind.Link),
            state.texts.map { it.kind }
        )

        val afterFirst = state.withoutClip("1:a")!!
        assertEquals(listOf("alice@example.com", "https://example.com/x"), afterFirst.texts.map { it.text })

        val afterSecond = afterFirst.withoutClip("2:b")!!
        assertEquals(listOf("https://example.com/x"), afterSecond.texts.map { it.text })

        assertNull(afterSecond.withoutClip("3:c"))
    }

    @Test
    fun singleClipRetainsSmartSubExtractionAndClearsTogetherOnUse() {
        val now = 1_000_000L
        val candidates = listOf(
            QuickClipCandidate("1:msg", now - 5_000L, "Code 123456 for a@b.co"),
        )

        val state = QuickClip.buildStateFromCandidates(
            candidates = candidates,
            now = now,
            dismissedBefore = 0L,
            dismissedIds = emptySet(),
        )!!
        assertEquals(
            setOf("Code 123456 for a@b.co", "123456", "a@b.co"),
            state.texts.map { it.text }.toSet()
        )
        // All extracted pills share the same clipId, so tapping any one clears that clip.
        assertNull(state.withoutClip("1:msg"))
    }

    @Test
    fun backingFileScreenshotShowsInQuickClipAndDismissesIndependently() {
        val now = 1_000_000L
        val shot = QuickClipCandidate(
            id = "1:shot.png",
            timestamp = now - 10_000L,
            text = null,
            mimeTypes = listOf("image/png"),
            backingFile = "shot.png",
        )

        val single = QuickClip.buildStateFromCandidates(
            candidates = listOf(shot),
            now = now,
            dismissedBefore = 0L,
            dismissedIds = emptySet(),
        )
        assertNotNull(single)
        assertEquals("shot.png", single!!.imageBackingFile)
        assertEquals(listOf("image/png"), single.imageMimeTypes)
        assertEquals(emptyList<QuickClipItem>(), single.texts)
        assertNull(single.withoutClip("1:shot.png"))

        val text = QuickClipCandidate(
            id = "2:hi",
            timestamp = now - 5_000L,
            text = "hello",
        )
        val mixed = QuickClip.buildStateFromCandidates(
            candidates = listOf(shot, text),
            now = now,
            dismissedBefore = 0L,
            dismissedIds = emptySet(),
        )!!
        assertEquals(2, mixed.texts.size)
        assertEquals("shot.png", mixed.texts[0].backingFile)
        assertEquals("hello", mixed.texts[1].text)

        val afterUsingShot = mixed.withoutClip("1:shot.png")!!
        assertEquals(listOf("hello"), afterUsingShot.texts.map { it.text })
    }

    @Test
    fun duplicateBackingFileDedupesToNewestEntry() {
        val now = 1_000_000L
        val older = QuickClipCandidate("1:shot.png", now - 30_000L, null, mimeTypes = listOf("image/png"), backingFile = "shot.png")
        val newer = QuickClipCandidate("2:shot.png", now - 5_000L, null, mimeTypes = listOf("image/png"), backingFile = "shot.png")

        val state = QuickClip.buildStateFromCandidates(
            candidates = listOf(older, newer),
            now = now,
            dismissedBefore = 0L,
            dismissedIds = emptySet(),
        )!!
        assertEquals("2:shot.png", state.imageClipId)
        assertEquals("shot.png", state.imageBackingFile)
    }

    @Test
    fun stripShowsNewestClipWholeAndCountsOlderOnes() {
        val now = 1_000_000L
        val state = QuickClip.buildStateFromCandidates(
            candidates = listOf(
                QuickClipCandidate("1:a", now - 30_000L, "first one"),
                QuickClipCandidate("2:b", now - 20_000L, "second one"),
                QuickClipCandidate("3:c", now - 10_000L, "the newest copy, shown in full"),
            ),
            now = now,
            dismissedBefore = 0L,
            dismissedIds = emptySet(),
        )!!
        val content = quickClipStripContent(state)
        assertEquals("the newest copy, shown in full", content.main?.text)
        assertEquals(2, content.olderCount)

        val next = quickClipStripContent(state.withoutClip("3:c")!!)
        assertEquals("second one", next.main?.text)
        assertEquals(1, next.olderCount)
    }

    @Test
    fun stripKeepsTheCodeFoundInASingleClip() {
        val now = 1_000_000L
        val state = QuickClip.buildStateFromCandidates(
            candidates = listOf(QuickClipCandidate("1:msg", now - 5_000L, "Your code is 123456")),
            now = now,
            dismissedBefore = 0L,
            dismissedIds = emptySet(),
        )!!
        val content = quickClipStripContent(state)
        assertEquals("Your code is 123456", content.main?.text)
        assertEquals(listOf("123456"), content.extracts.map { it.text })
        assertEquals(0, content.olderCount)
    }
}
