package org.futo.inputmethod.latin.personalization

import org.futo.inputmethod.latin.personalization.TypingStyleLearner.ExportFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TypingStyleLearnerTest {

    @Test
    fun parsesWhatsAppZipStripsPiiAndNamesAndBreaksBigrams() {
        val chat = """
            12/14/26, 10:00 AM - Alex: ghar se nikla hoon
            12/14/26, 10:01 AM - Alex: ghar se nikla tha kal
            12/14/26, 10:02 AM - Alex: check https://example.com/a nikla
            12/14/26, 10:03 AM - Alex: kal Bilal aaya tha
            12/14/26, 10:04 AM - Alex: kal Bilal aaya tha
            12/14/26, 10:05 AM - Alex: singletypeo
            12/14/26, 10:06 AM - Bilal: otherpersonword otherpersonword
        """.trimIndent()

        val zipBytes = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { zos ->
                zos.putNextEntry(ZipEntry("WhatsApp Chat with Bilal.txt"))
                zos.write(chat.toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("contact.vcf"))
                zos.write("BEGIN:VCARD\nFN:Bilal Khan\nEND:VCARD\n".toByteArray())
                zos.closeEntry()
            }
        }.toByteArray()

        val formats = linkedSetOf<ExportFormat>()
        val messages = mutableListOf<TypingStyleLearner.ParsedMessage>()
        val contacts = linkedSetOf<String>()
        TypingStyleLearner.scanStream("WhatsApp Chat with Bilal.zip", ByteArrayInputStream(zipBytes), formats, messages, contacts)

        val scan = TypingStyleLearner.ScanResult(
            formats = formats,
            messages = messages,
            senderCounts = listOf("Alex" to 6, "Bilal" to 1),
            contactNames = contacts,
        )
        assertTrue(ExportFormat.WhatsApp in scan.formats)

        val learned = TypingStyleLearner.extractLearnedData(scan, selectedSenders = setOf("Alex"))
        val words = learned.unigrams.map { it.first }.toSet()
        val bigrams = learned.bigrams.map { it.first to it.second }.toSet()

        // 2-letter Roman Urdu words kept, real bigrams preserved.
        assertTrue("se" in words)
        assertTrue("ghar" in words)
        assertTrue(("ghar" to "se") in bigrams)
        assertTrue(("se" to "nikla") in bigrams)

        // Single typo, other sender's words, and stripped contact names excluded.
        assertFalse("singletypeo" in words)
        assertFalse("otherpersonword" in words)
        assertFalse("bilal" in words)
        assertFalse("khan" in words)
        assertFalse("alex" in words)

        // Stripped name between "kal" and "aaya" must NOT bridge into ("kal", "aaya").
        assertFalse(("kal" to "aaya") in bigrams)
    }

    @Test
    fun parsesTelegramJsonWithMixedTextEntities() {
        val json = """
            {
              "name": "Chat",
              "messages": [
                {"type": "service", "text": "joined"},
                {"type": "message", "from": "Sara", "text": "kya haal hai aap ka"},
                {"type": "message", "from": "Sara", "text": [
                  "kya haal hai ",
                  {"type": "link", "text": "https://secret.example"},
                  " aap ka"
                ]},
                {"type": "message", "from": "Other", "text": "ignoreme ignoreme"}
              ]
            }
        """.trimIndent()

        val scan = TypingStyleLearner.scanNamedText("result.json", json)
        assertEquals(setOf(ExportFormat.Telegram), scan.formats)
        val learned = TypingStyleLearner.extractLearnedData(scan, selectedSenders = setOf("Sara"))
        val words = learned.unigrams.map { it.first }.toSet()
        val bigrams = learned.bigrams.map { it.first to it.second }.toSet()

        assertTrue("aap" in words)
        assertTrue("ka" in words)
        assertTrue(("kya" to "haal") in bigrams)
        assertFalse("ignoreme" in words)
        assertFalse("secret" in words)
    }

    @Test
    fun parsesDiscordCsvAndJsonAndSwiftKeyAndUrduPlainText() {
        val discordCsv = """
            ID,Timestamp,Contents,Attachments
            1,2026-01-01,"let's ship this feature",
            2,2026-01-01,"let's ship this soon",
        """.trimIndent()
        val csvScan = TypingStyleLearner.scanNamedText("messages.csv", discordCsv)
        assertEquals(setOf(ExportFormat.Discord), csvScan.formats)
        val csvLearned = TypingStyleLearner.extractLearnedData(csvScan, emptySet())
        assertTrue(("ship" to "this") in csvLearned.bigrams.map { it.first to it.second })

        val swiftKeyJson = """{"terms": ["theek", "aap", "ki", "ababab", "aaaaa"]}"""
        val skScan = TypingStyleLearner.scanNamedText("sync_words.json", swiftKeyJson)
        assertEquals(setOf(ExportFormat.SwiftKey), skScan.formats)
        val skWords = TypingStyleLearner.extractLearnedData(skScan, emptySet()).unigrams.map { it.first }.toSet()
        assertEquals(setOf("theek", "aap", "ki"), skWords)

        val urduPlain = "سلام کیا حال ہے\nسلام کیا حال ہے"
        val urduScan = TypingStyleLearner.scanNamedText("notes.txt", urduPlain)
        assertEquals(setOf(ExportFormat.PlainText), urduScan.formats)
        val urduLearned = TypingStyleLearner.extractLearnedData(urduScan, emptySet())
        assertTrue("سلام" in urduLearned.unigrams.map { it.first })
        assertTrue(("کیا" to "حال") in urduLearned.bigrams.map { it.first to it.second })
    }

    @Test
    fun multiSenderChatLearnsNothingWhenNoSenderSelectedAndIncludeOthersOff() {
        val chat = """
            12/14/26, 10:00 AM - Alex: hello world hello world
            12/14/26, 10:01 AM - Bilal: other words other words
        """.trimIndent()
        val scan = TypingStyleLearner.scanNamedText("chat.txt", chat)

        val noneSelected = TypingStyleLearner.extractLearnedData(
            scan = scan,
            selectedSenders = emptySet(),
            includeOtherSenders = false,
        )
        assertEquals(0, noneSelected.messagesProcessed)
        assertTrue(noneSelected.unigrams.isEmpty())

        val optedIn = TypingStyleLearner.extractLearnedData(
            scan = scan,
            selectedSenders = emptySet(),
            includeOtherSenders = true,
        )
        assertEquals(2, optedIn.messagesProcessed)
        assertTrue("hello" in optedIn.unigrams.map { it.first })
        assertTrue("other" in optedIn.unigrams.map { it.first })
    }

    @Test
    fun tracksFileNamesMatchedCountsAndHistoryPruningOnRestore() {
        val chat = """
            12/14/26, 10:00 AM - Alex: salam bhai
            12/14/26, 10:01 AM - Alex: <Media omitted>
            12/14/26, 10:02 AM - Bilal: theek hoon
        """.trimIndent()
        val scan = TypingStyleLearner.scanNamedText("family_chat.txt", chat)
        assertEquals(listOf("family_chat.txt"), scan.fileNames)
        assertEquals(1, TypingStyleLearner.countMatchedMessages(scan, setOf("Alex"), includeOtherSenders = false))
        assertEquals(2, TypingStyleLearner.countMatchedMessages(scan, setOf("Alex"), includeOtherSenders = true))

        fun entry(id: String, ts: Long, locale: String) = TypingStyleLearner.ImportHistoryEntry(
            id = id,
            timestampMs = ts,
            localeKey = locale,
            languageName = locale,
            fileNames = listOf("$id.txt"),
            sendersSummary = "Alex",
            wordsLearned = 10,
            bigramsLearned = 5,
            messagesProcessed = 20,
        )

        val existing = (1..5).map { entry("e$it", it * 100L, "en_US") }
        val (kept, dropped) = TypingStyleLearner.pruneHistoryForNewEntry(
            existing = existing,
            added = entry("e6", 600L, "en_US"),
            maxCount = 5,
        )
        assertEquals(listOf("e6", "e5", "e4", "e3", "e2"), kept.map { it.id })
        assertEquals(listOf("e1"), dropped.map { it.id })

        val mixed = listOf(
            entry("en1", 100L, "en_US"),
            entry("ur1", 200L, "ur_Latn"),
            entry("en2", 300L, "en_US"),
        )
        val (afterRestore, removed) = TypingStyleLearner.removeHistoryEntriesOnRestore(mixed, "en1")
        assertEquals(listOf("ur1"), afterRestore.map { it.id })
        assertEquals(setOf("en1", "en2"), removed.map { it.id }.toSet())
    }
}
