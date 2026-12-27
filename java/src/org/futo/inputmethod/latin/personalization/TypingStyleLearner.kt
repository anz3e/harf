package org.futo.inputmethod.latin.personalization

import android.content.Context
import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.futo.inputmethod.latin.ExpandableBinaryDictionary
import org.futo.inputmethod.latin.NgramContext
import org.futo.inputmethod.latin.Subtypes
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 100% offline, in-memory parser and learner for personal chat/vocabulary exports.
 *
 * Supported formats (auto-detected):
 * - WhatsApp (.txt or .zip, Android and iOS timestamp formats, optional .vcf contact stripping)
 * - Telegram Desktop (result.json or .zip containing it)
 * - Discord (official Data Package messages.json / messages.csv / .zip, and DiscordChatExporter JSON)
 * - SwiftKey (sync_words.json or .zip containing it)
 * - Plain text / notes / Markdown (.txt, .md fallback)
 *
 * Raw message text is never written to disk or logged.
 */
object TypingStyleLearner {

    private const val MIN_WORD_LEN = 2
    private const val MAX_WORD_LEN = 28
    private const val MIN_WORD_OCCURRENCES = 2
    private const val MIN_BIGRAM_OCCURRENCES = 2
    private const val MAX_UNIGRAMS = 3_500
    private const val MAX_BIGRAMS = 5_000
    private const val MAX_UNCOMPRESSED_ENTRY_BYTES = 25 * 1024 * 1024
    internal const val MAX_IMPORT_SNAPSHOTS = 5
    private const val SNAPSHOT_DIR_NAME = "typing_style_snapshots"
    private const val HISTORY_FILE_NAME = "history.json"
    private val historyJson = Json { ignoreUnknownKeys = true }

    private val WHATSAPP_ANDROID = Regex(
        """^\d{1,4}[/.\-]\d{1,2}[/.\-]\d{2,4},\s*\d{1,2}:\d{2}(?::\d{2})?\s*(?:[AP]M)?\s*-\s*([^:]+):\s?(.*)$""",
        RegexOption.IGNORE_CASE
    )
    private val WHATSAPP_BRACKET = Regex(
        """^\[([^\]]+)]\s*([^:]+):\s?(.*)$"""
    )
    private val URL_REGEX = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)
    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val MENTION_REGEX = Regex("""(?<![\p{L}\p{N}_])@[\p{L}\p{N}_.]+""")
    private val PHONE_REGEX = Regex("""(?<!\d)\+?\d[\d\s().\-]{6,}\d(?!\d)""")
    private val LONG_NUMBER_REGEX = Regex("""\b\d{4,}\b""")
    private val SENTENCE_SPLIT = Regex("""[.!?؟۔\n|]+""")
    private val CHUNK_TOKEN = Regex("""[^\s,;:"()\[\]{}<>/\\]+""")
    private val WORD_TOKEN = Regex("""^\p{L}[\p{L}'\-]*$""")
    private val TRIPLE_REPEAT = Regex("""(.)\1{2,}""")
    private val BIDI_STRIP = charArrayOf('\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '\uFEFF')

    private val SYSTEM_MARKERS = listOf(
        "messages and calls are end-to-end encrypted",
        "you changed the subject",
        "your security code with",
        "tap to learn more",
        "you deleted this message",
        "this message was deleted",
        "missed voice call",
        "missed video call",
        "joined using this group",
        "<media omitted>",
        "image omitted",
        "video omitted",
        "audio omitted",
        "sticker omitted",
        "document omitted",
    )

    private val KEEP_NAME_TOKENS = setOf(
        "bhai", "baji", "chachu", "chachi", "apa", "api", "ammi", "abu",
        "uncle", "aunty", "mom", "dad", "family", "group",
    )

    enum class ExportFormat(val label: String) {
        WhatsApp("WhatsApp"),
        Telegram("Telegram"),
        Discord("Discord"),
        SwiftKey("SwiftKey"),
        PlainText("Plain text"),
    }

    data class ParsedMessage(
        val sender: String?,
        val text: String,
        val isWordList: Boolean = false,
    )

    data class ScanResult(
        val formats: Set<ExportFormat>,
        val messages: List<ParsedMessage>,
        val senderCounts: List<Pair<String, Int>>,
        val contactNames: Set<String>,
        val fileNames: List<String> = emptyList(),
    )

    data class LearnedData(
        val unigrams: List<Pair<String, Int>>,
        val bigrams: List<Triple<String, String, Int>>,
        val messagesProcessed: Int,
    )

    data class ApplyResult(
        val wordsLearned: Int,
        val bigramsLearned: Int,
        val messagesProcessed: Int,
        val saved: Boolean,
        val errorMessage: String? = null,
        val historyEntryId: String? = null,
    )

    @Serializable
    data class ImportHistoryEntry(
        val id: String,
        val timestampMs: Long,
        val localeKey: String,
        val languageName: String,
        val fileNames: List<String>,
        val sendersSummary: String,
        val wordsLearned: Int,
        val bigramsLearned: Int,
        val messagesProcessed: Int,
    )

    internal fun pruneHistoryForNewEntry(
        existing: List<ImportHistoryEntry>,
        added: ImportHistoryEntry,
        maxCount: Int = MAX_IMPORT_SNAPSHOTS,
    ): Pair<List<ImportHistoryEntry>, List<ImportHistoryEntry>> {
        val combined = (listOf(added) + existing.filterNot { it.id == added.id })
            .sortedByDescending { it.timestampMs }
        val kept = combined.take(maxCount)
        val dropped = combined.drop(maxCount)
        return kept to dropped
    }

    internal fun removeHistoryEntriesOnRestore(
        existing: List<ImportHistoryEntry>,
        restoredId: String,
    ): Pair<List<ImportHistoryEntry>, List<ImportHistoryEntry>> {
        val target = existing.firstOrNull { it.id == restoredId } ?: return existing to emptyList()
        val (removed, kept) = existing.partition {
            it.id == restoredId || (it.localeKey == target.localeKey && it.timestampMs >= target.timestampMs)
        }
        return kept to removed
    }

    fun countMatchedMessages(
        scan: ScanResult,
        selectedSenders: Set<String>,
        includeOtherSenders: Boolean = false,
    ): Int {
        val selectedFolded = selectedSenders.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        var count = 0
        for (msg in scan.messages) {
            if (msg.isWordList) {
                count++
                continue
            }
            val sender = msg.sender?.trim()?.lowercase(Locale.ROOT)
            val included = when {
                sender == null -> true
                sender in selectedFolded -> true
                includeOtherSenders -> true
                else -> false
            }
            if (!included) continue
            val lowMsg = msg.text.lowercase(Locale.ROOT)
            if (lowMsg.isBlank() || SYSTEM_MARKERS.any { it in lowMsg }) continue
            count++
        }
        return count
    }

    fun scanUris(context: Context, uris: List<Uri>): ScanResult {
        val formats = linkedSetOf<ExportFormat>()
        val messages = mutableListOf<ParsedMessage>()
        val contactNames = linkedSetOf<String>()
        val fileNames = mutableListOf<String>()

        for (uri in uris) {
            val fileName = resolveFileName(context, uri)
            fileNames.add(fileName)
            extractContactFromFileName(fileName)?.let { contactNames.add(it) }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                scanStream(fileName, stream, formats, messages, contactNames)
            }
        }

        val senderMap = linkedMapOf<String, Int>()
        for (m in messages) {
            val s = m.sender?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            senderMap[s] = (senderMap[s] ?: 0) + 1
        }
        val sortedSenders = senderMap.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }

        return ScanResult(
            formats = formats,
            messages = messages,
            senderCounts = sortedSenders,
            contactNames = contactNames,
            fileNames = fileNames,
        )
    }

    fun scanNamedText(fileName: String, content: String): ScanResult {
        val formats = linkedSetOf<ExportFormat>()
        val messages = mutableListOf<ParsedMessage>()
        val contactNames = linkedSetOf<String>()
        extractContactFromFileName(fileName)?.let { contactNames.add(it) }
        parseTextContent(fileName, content, formats, messages, contactNames)

        val senderMap = linkedMapOf<String, Int>()
        for (m in messages) {
            val s = m.sender?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            senderMap[s] = (senderMap[s] ?: 0) + 1
        }
        return ScanResult(
            formats = formats,
            messages = messages,
            senderCounts = senderMap.entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { it.key to it.value },
            contactNames = contactNames,
            fileNames = listOf(fileName),
        )
    }

    internal fun scanStream(
        fileName: String,
        stream: InputStream,
        formats: MutableSet<ExportFormat>,
        messages: MutableList<ParsedMessage>,
        contactNames: MutableSet<String>,
    ) {
        if (fileName.lowercase(Locale.ROOT).endsWith(".zip")) {
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val entryName = entry.name
                        val lower = entryName.lowercase(Locale.ROOT)
                        if (lower.endsWith(".txt") || lower.endsWith(".json") ||
                            lower.endsWith(".csv") || lower.endsWith(".md") ||
                            lower.endsWith(".vcf")
                        ) {
                            val text = readBoundedUtf8(zis)
                            if (text != null) {
                                extractContactFromFileName(entryName)?.let { contactNames.add(it) }
                                parseTextContent(entryName, text, formats, messages, contactNames)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            return
        }

        val text = readBoundedUtf8(stream) ?: return
        parseTextContent(fileName, text, formats, messages, contactNames)
    }

    private fun readBoundedUtf8(stream: InputStream): String? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = stream.read(buf)
            if (n <= 0) break
            total += n
            if (total > MAX_UNCOMPRESSED_ENTRY_BYTES) return null
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name()).trimStart('\uFEFF')
    }

    private fun parseTextContent(
        fileName: String,
        rawText: String,
        formats: MutableSet<ExportFormat>,
        messages: MutableList<ParsedMessage>,
        contactNames: MutableSet<String>,
    ) {
        val lower = fileName.lowercase(Locale.ROOT)
        if (lower.endsWith(".vcf")) {
            contactNames.addAll(parseVcfNames(rawText))
            return
        }

        val trimmed = rawText.trimStart()
        if (trimmed.isEmpty()) return

        if (lower.endsWith(".json") || trimmed.startsWith("{") || trimmed.startsWith("[")) {
            if (tryParseJson(trimmed, formats, messages)) return
        }

        if (lower.endsWith(".csv")) {
            if (tryParseDiscordCsv(trimmed, formats, messages)) return
        }

        val whatsapp = parseWhatsApp(rawText)
        if (whatsapp.isNotEmpty()) {
            formats.add(ExportFormat.WhatsApp)
            messages.addAll(whatsapp)
            return
        }

        // Plain text / notes / markdown fallback.
        formats.add(ExportFormat.PlainText)
        for (line in rawText.lineSequence()) {
            val clean = line.trim()
            if (clean.isNotEmpty()) {
                messages.add(ParsedMessage(sender = null, text = clean))
            }
        }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun tryParseJson(
        text: String,
        formats: MutableSet<ExportFormat>,
        messages: MutableList<ParsedMessage>,
    ): Boolean {
        return try {
            val parsed = Json.parseToJsonElement(text)
            if (parsed is JsonArray) {
                // Official Discord Data Package messages.json: [{"ID": ..., "Contents": "..."}]
                var added = 0
                for (elem in parsed) {
                    val obj = elem as? JsonObject ?: continue
                    val content = obj.str("Contents").ifEmpty { obj.str("content") }.trim()
                    if (content.isNotEmpty()) {
                        messages.add(ParsedMessage(sender = null, text = content))
                        added++
                    }
                }
                if (added > 0) {
                    formats.add(ExportFormat.Discord)
                    return true
                }
                return false
            }

            val root = parsed as? JsonObject ?: return false

            // SwiftKey sync_words.json: {"terms": ["word1", "word2", ...]}
            val terms = root["terms"] as? JsonArray
            if (terms != null) {
                var added = 0
                for (elem in terms) {
                    val term = (elem as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (term.isNotEmpty()) {
                        messages.add(ParsedMessage(sender = null, text = term, isWordList = true))
                        added++
                    }
                }
                if (added > 0) {
                    formats.add(ExportFormat.SwiftKey)
                    return true
                }
            }

            // Telegram Desktop result.json OR DiscordChatExporter JSON: {"messages": [...]}
            val msgArray = root["messages"] as? JsonArray
            if (msgArray != null) {
                var isTelegram = false
                var isDiscord = false
                for (elem in msgArray) {
                    val obj = elem as? JsonObject ?: continue
                    if ("from" in obj || "text" in obj) {
                        val type = obj.str("type")
                        if (type.isNotEmpty() && type != "message") continue
                        val sender = obj.str("from").trim().ifEmpty { null }
                        val body = extractTelegramText(obj["text"])
                        if (body.isNotEmpty()) {
                            messages.add(ParsedMessage(sender = sender, text = body))
                            isTelegram = true
                        }
                    } else if ("content" in obj || "author" in obj) {
                        val author = obj["author"] as? JsonObject
                        val sender = author?.str("nickname")?.ifEmpty { author.str("name") }
                            ?.trim()?.ifEmpty { null }
                        val body = obj.str("content").trim()
                        if (body.isNotEmpty()) {
                            messages.add(ParsedMessage(sender = sender, text = body))
                            isDiscord = true
                        }
                    }
                }
                if (isTelegram) {
                    formats.add(ExportFormat.Telegram)
                    return true
                }
                if (isDiscord) {
                    formats.add(ExportFormat.Discord)
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun extractTelegramText(field: JsonElement?): String {
        return when (field) {
            is JsonPrimitive -> field.contentOrNull?.trim().orEmpty()
            is JsonArray -> {
                val sb = StringBuilder()
                for (part in field) {
                    when (part) {
                        is JsonPrimitive -> sb.append(part.contentOrNull.orEmpty())
                        is JsonObject -> {
                            val type = part.str("type")
                            if (type in setOf("link", "text_link", "mention", "email", "phone", "bot_command")) {
                                sb.append(" | ")
                            } else {
                                sb.append(part.str("text"))
                            }
                        }
                        else -> Unit
                    }
                }
                sb.toString().trim()
            }
            else -> ""
        }
    }

    private fun tryParseDiscordCsv(
        text: String,
        formats: MutableSet<ExportFormat>,
        messages: MutableList<ParsedMessage>,
    ): Boolean {
        val rows = parseCsvRows(text)
        if (rows.size < 2) return false
        val header = rows[0].map { it.trim().lowercase(Locale.ROOT) }
        val contentsIdx = header.indexOf("contents").takeIf { it >= 0 }
            ?: header.indexOf("content").takeIf { it >= 0 }
            ?: return false
        val authorIdx = header.indexOf("author").takeIf { it >= 0 }
            ?: header.indexOf("sender")

        var added = 0
        for (i in 1 until rows.size) {
            val row = rows[i]
            if (contentsIdx >= row.size) continue
            val body = row[contentsIdx].trim()
            if (body.isEmpty()) continue
            val sender = if (authorIdx >= 0 && authorIdx < row.size) {
                row[authorIdx].trim().ifEmpty { null }
            } else null
            messages.add(ParsedMessage(sender = sender, text = body))
            added++
        }
        if (added > 0) {
            formats.add(ExportFormat.Discord)
            return true
        }
        return false
    }

    private fun parseCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\n', '\r' -> {
                        if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.clear()
                        if (currentRow.any { it.isNotEmpty() }) {
                            rows.add(currentRow.toList())
                        }
                        currentRow.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
        }
        return rows
    }

    private fun parseWhatsApp(text: String): List<ParsedMessage> {
        val out = mutableListOf<ParsedMessage>()
        var currentSender: String? = null
        val parts = mutableListOf<String>()

        fun flush() {
            val s = currentSender ?: return
            val body = parts.joinToString(" ").trim()
            if (body.isNotEmpty()) {
                out.add(ParsedMessage(sender = s, text = body))
            }
            currentSender = null
            parts.clear()
        }

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim(*BIDI_STRIP).trim()
            if (line.isEmpty()) continue
            val mAndroid = WHATSAPP_ANDROID.matchEntire(line)
            if (mAndroid != null) {
                flush()
                currentSender = mAndroid.groupValues[1].trim()
                parts.add(mAndroid.groupValues[2])
                continue
            }
            val mBracket = WHATSAPP_BRACKET.matchEntire(line)
            if (mBracket != null) {
                flush()
                currentSender = mBracket.groupValues[2].trim()
                parts.add(mBracket.groupValues[3])
                continue
            }
            val low = line.lowercase(Locale.ROOT)
            if (SYSTEM_MARKERS.any { it in low }) continue
            if (currentSender != null) {
                parts.add(line)
            }
        }
        flush()
        return out
    }

    private fun parseVcfNames(text: String): List<String> {
        val names = mutableListOf<String>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            val upper = line.uppercase(Locale.ROOT)
            if (upper.startsWith("FN:") || upper.startsWith("FN;") ||
                upper.startsWith("N:") || upper.startsWith("N;")
            ) {
                val value = line.substringAfter(':', "").replace(';', ' ').trim()
                if (value.isNotEmpty()) names.add(value)
            }
        }
        return names
    }

    private fun extractContactFromFileName(fileName: String): String? {
        var base = fileName.replace('\\', '/').substringAfterLast('/')
        base = base.replace(Regex("""\.(zip|txt|json|csv|md)$""", RegexOption.IGNORE_CASE), "")
        base = base.replace(Regex("""^WhatsApp Chat with\s+""", RegexOption.IGNORE_CASE), "")
        base = base.replace(Regex("""\s*\(\d+\)$"""), "")
        base = base.trim(*BIDI_STRIP).trim()
        if (base.isEmpty()) return null
        val low = base.lowercase(Locale.ROOT)
        if ("group" in low || low in setOf("result", "messages", "sync_words", "_chat", "chat")) {
            return null
        }
        if (base.count { it.isDigit() } >= 5) return null
        return base
    }

    internal fun isAcceptableWord(word: String): Boolean {
        if (word.length !in MIN_WORD_LEN..MAX_WORD_LEN) return false
        if (!WORD_TOKEN.matches(word)) return false
        val low = word.lowercase(Locale.ROOT)
        if (TRIPLE_REPEAT.containsMatchIn(low)) return false
        val cleaned = low.replace("'", "").replace("-", "")
        if (cleaned.length >= 5 && cleaned.toSet().size <= 2) return false
        return true
    }

    private fun buildNameTokens(scan: ScanResult, selectedSenders: Set<String>): Set<String> {
        val names = linkedSetOf<String>()
        names.addAll(scan.contactNames)
        scan.senderCounts.forEach { (sender, _) -> names.add(sender) }
        names.addAll(selectedSenders)

        val tokens = hashSetOf<String>()
        for (raw in names) {
            for (part in raw.split(Regex("""[^\p{L}'\-]+"""))) {
                val low = part.lowercase(Locale.ROOT).trim('\'', '-')
                if (low.length >= 2 && low !in KEEP_NAME_TOKENS) {
                    tokens.add(low)
                }
            }
        }
        return tokens
    }

    private fun sanitizePii(text: String): String {
        var t = URL_REGEX.replace(text, " | ")
        t = EMAIL_REGEX.replace(t, " | ")
        t = MENTION_REGEX.replace(t, " | ")
        t = PHONE_REGEX.replace(t) { m ->
            if (m.value.count { it.isDigit() } >= 7) " | " else m.value
        }
        t = LONG_NUMBER_REGEX.replace(t, " | ")
        return t
    }

    /**
     * Extracts frequency-weighted unigrams and bigrams from a scan result.
     *
     * When [selectedSenders] is non-empty, only messages from those senders (plus sender-less
     * sources like Discord Data Package, SwiftKey, or plain text) are learned unless
     * [includeOtherSenders] is true.
     */
    fun extractLearnedData(
        scan: ScanResult,
        selectedSenders: Set<String>,
        includeOtherSenders: Boolean = false,
        locale: Locale = Locale.ROOT,
    ): LearnedData {
        val selectedFolded = selectedSenders.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        val nameTokens = buildNameTokens(scan, selectedSenders)

        val rawWords = hashMapOf<String, Int>()
        val weightedWords = hashMapOf<String, Int>()
        val rawBigrams = hashMapOf<Pair<String, String>, Int>()
        val weightedBigrams = hashMapOf<Pair<String, String>, Int>()
        val wordListWords = linkedSetOf<String>()
        var processed = 0

        for (msg in scan.messages) {
            if (msg.isWordList) {
                val w = msg.text.trim().lowercase(locale)
                if (isAcceptableWord(w) && w !in nameTokens) {
                    wordListWords.add(w)
                    processed++
                }
                continue
            }

            val sender = msg.sender?.trim()?.lowercase(Locale.ROOT)
            val weight = when {
                sender == null -> 1
                sender in selectedFolded -> 2
                includeOtherSenders -> 1
                else -> continue
            }

            val lowMsg = msg.text.lowercase(Locale.ROOT)
            if (lowMsg.isBlank() || SYSTEM_MARKERS.any { it in lowMsg }) continue
            processed++

            val clean = sanitizePii(msg.text)
            for (chunk in SENTENCE_SPLIT.split(clean)) {
                val slots = mutableListOf<String?>()
                for (match in CHUNK_TOKEN.findAll(chunk)) {
                    val token = match.value.trim('\'', '-')
                    val low = token.lowercase(locale)
                    if (isAcceptableWord(token) && low !in nameTokens) {
                        slots.add(low)
                    } else {
                        // Break bigrams across stripped/dropped tokens.
                        slots.add(null)
                    }
                }
                for (w in slots) {
                    if (w != null) {
                        rawWords[w] = (rawWords[w] ?: 0) + 1
                        weightedWords[w] = (weightedWords[w] ?: 0) + weight
                    }
                }
                for (i in 0 until slots.size - 1) {
                    val a = slots[i]
                    val b = slots[i + 1]
                    if (a != null && b != null) {
                        val pair = a to b
                        rawBigrams[pair] = (rawBigrams[pair] ?: 0) + 1
                        weightedBigrams[pair] = (weightedBigrams[pair] ?: 0) + weight
                    }
                }
            }
        }

        // Keep words seen at least twice in messages, plus SwiftKey word-list entries.
        val keptWordScores = linkedMapOf<String, Int>()
        for ((w, rawCount) in rawWords) {
            if (rawCount >= MIN_WORD_OCCURRENCES) {
                keptWordScores[w] = weightedWords[w] ?: rawCount
            }
        }
        for (w in wordListWords) {
            if (w !in keptWordScores) {
                keptWordScores[w] = 1
            }
        }

        val topUnigrams = keptWordScores.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(MAX_UNIGRAMS)
        val vocab = topUnigrams.map { it.key }.toHashSet()

        val peakWord = max(1, topUnigrams.firstOrNull()?.value ?: 1)
        val logPeakWord = if (peakWord > 1) ln(peakWord.toDouble()) else 1.0
        val scaledUnigrams = topUnigrams.map { (w, score) ->
            val count = if (score <= 1) 1 else min(10, max(1, 1 + (9.0 * ln(score.toDouble()) / logPeakWord).roundToInt()))
            w to count
        }

        val topBigrams = rawBigrams.entries
            .filter { (pair, rawCount) ->
                rawCount >= MIN_BIGRAM_OCCURRENCES && pair.first in vocab && pair.second in vocab
            }
            .map { (pair, rawCount) -> pair to (weightedBigrams[pair] ?: rawCount) }
            .sortedWith(compareByDescending<Pair<Pair<String, String>, Int>> { it.second }.thenBy { it.first.first }.thenBy { it.first.second })
            .take(MAX_BIGRAMS)

        val peakBigram = max(1, topBigrams.firstOrNull()?.second ?: 1)
        val logPeakBigram = if (peakBigram > 1) ln(peakBigram.toDouble()) else 1.0
        val scaledBigrams = topBigrams.map { (pair, score) ->
            val count = if (score <= 1) 1 else min(8, max(1, 1 + (7.0 * ln(score.toDouble()) / logPeakBigram).roundToInt()))
            Triple(pair.first, pair.second, count)
        }

        return LearnedData(
            unigrams = scaledUnigrams,
            bigrams = scaledBigrams,
            messagesProcessed = processed,
        )
    }

    /**
     * Writes learned words and bigrams directly into the on-device [UserHistoryDictionary]
     * for [locale]. Must be called off the main thread.
     */
    fun applyToUserHistory(
        context: Context,
        locale: Locale,
        learned: LearnedData,
    ): ApplyResult {
        if (learned.unigrams.isEmpty() && learned.bigrams.isEmpty()) {
            return ApplyResult(
                wordsLearned = 0,
                bigramsLearned = 0,
                messagesProcessed = learned.messagesProcessed,
                saved = false,
                errorMessage = "No repeated words found for the selected sender(s). Try selecting more messages or enabling other senders.",
            )
        }
        val dict = PersonalizationHelper.getUserHistoryDictionary(context, locale, null)
        val timestampSec = (System.currentTimeMillis() / 1000L).toInt()
        val entries = ArrayList<ExpandableBinaryDictionary.BatchWordEntry>(
            learned.unigrams.size + learned.bigrams.size
        )

        for ((word, count) in learned.unigrams) {
            entries.add(
                ExpandableBinaryDictionary.BatchWordEntry(
                    NgramContext.EMPTY_PREV_WORDS_INFO,
                    word,
                    count
                )
            )
        }
        for ((prev, next, count) in learned.bigrams) {
            entries.add(
                ExpandableBinaryDictionary.BatchWordEntry(
                    NgramContext(NgramContext.WordInfo(prev)),
                    next,
                    count
                )
            )
        }

        val written = dict.batchUpdateEntriesForWords(entries, true /* isValidWord */, timestampSec)
        val totalWritten = written.unigramsInserted + written.bigramsInserted
        if (!written.flushed || totalWritten == 0) {
            return ApplyResult(
                wordsLearned = written.unigramsInserted,
                bigramsLearned = written.bigramsInserted,
                messagesProcessed = learned.messagesProcessed,
                saved = false,
                errorMessage = "Could not write to on-device typing history for ${locale.displayName}.",
            )
        }
        return ApplyResult(
            wordsLearned = written.unigramsInserted,
            bigramsLearned = written.bigramsInserted,
            messagesProcessed = learned.messagesProcessed,
            saved = true,
        )
    }

    private fun snapshotsRoot(context: Context): File = File(context.filesDir, SNAPSHOT_DIR_NAME)

    private fun historyFile(context: Context): File = File(snapshotsRoot(context), HISTORY_FILE_NAME)

    private fun snapshotDir(context: Context, id: String): File = File(snapshotsRoot(context), id)

    private fun writeHistory(context: Context, entries: List<ImportHistoryEntry>) {
        val root = snapshotsRoot(context)
        root.mkdirs()
        val tmp = File(root, "$HISTORY_FILE_NAME.tmp")
        val target = historyFile(context)
        tmp.writeText(historyJson.encodeToString(entries))
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    /** Harf: removes the copies of learned words kept for undoing imports, and their names. */
    @JvmStatic
    fun deleteAllSnapshots(context: Context) {
        snapshotsRoot(context).deleteRecursively()
    }

    fun listImportHistory(context: Context): List<ImportHistoryEntry> {
        val file = historyFile(context)
        if (!file.isFile) return emptyList()
        return try {
            val decoded = historyJson.decodeFromString<List<ImportHistoryEntry>>(file.readText())
            decoded
                .filter { snapshotDir(context, it.id).isDirectory }
                .sortedByDescending { it.timestampMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Snapshots the current [UserHistoryDictionary] for [locale] before applying [learned],
     * keeping up to [MAX_IMPORT_SNAPSHOTS] metadata-only rollback points.
     * Must be called off the main thread.
     */
    fun applyToUserHistoryWithBackup(
        context: Context,
        locale: Locale,
        localeKey: String,
        languageName: String,
        fileNames: List<String>,
        sendersSummary: String,
        learned: LearnedData,
    ): ApplyResult {
        if (learned.unigrams.isEmpty() && learned.bigrams.isEmpty()) {
            return ApplyResult(
                wordsLearned = 0,
                bigramsLearned = 0,
                messagesProcessed = learned.messagesProcessed,
                saved = false,
                errorMessage = "No repeated words found for the selected sender(s). Try selecting more messages or enabling other senders.",
            )
        }
        val id = UUID.randomUUID().toString()
        val backupDir = snapshotDir(context, id)
        val dict = PersonalizationHelper.getUserHistoryDictionary(context, locale, null)
        if (!dict.snapshotToDirectory(backupDir)) {
            backupDir.deleteRecursively()
            return ApplyResult(
                wordsLearned = 0,
                bigramsLearned = 0,
                messagesProcessed = learned.messagesProcessed,
                saved = false,
                errorMessage = "Could not create a backup snapshot before importing into $languageName.",
            )
        }

        val res = applyToUserHistory(context, locale, learned)
        if (!res.saved) {
            backupDir.deleteRecursively()
            return res
        }

        val entry = ImportHistoryEntry(
            id = id,
            timestampMs = System.currentTimeMillis(),
            localeKey = localeKey,
            languageName = languageName,
            fileNames = fileNames,
            sendersSummary = sendersSummary,
            wordsLearned = res.wordsLearned,
            bigramsLearned = res.bigramsLearned,
            messagesProcessed = res.messagesProcessed,
        )
        val (kept, dropped) = pruneHistoryForNewEntry(listImportHistory(context), entry)
        dropped.forEach { snapshotDir(context, it.id).deleteRecursively() }
        writeHistory(context, kept)
        return res.copy(historyEntryId = id)
    }

    /**
     * Restores the [UserHistoryDictionary] snapshot recorded before [entryId] and removes that
     * entry plus any newer imports for the same language. Must be called off the main thread.
     */
    fun restoreImportSnapshot(context: Context, entryId: String): ImportHistoryEntry? {
        val current = listImportHistory(context)
        val target = current.firstOrNull { it.id == entryId } ?: return null
        val backupDir = snapshotDir(context, target.id)
        if (!backupDir.isDirectory) return null

        val locale = Subtypes.getLocale(target.localeKey)
        val dict = PersonalizationHelper.getUserHistoryDictionary(context, locale, null)
        if (!dict.restoreFromDirectory(backupDir)) return null

        val (kept, removed) = removeHistoryEntriesOnRestore(current, target.id)
        removed.forEach { snapshotDir(context, it.id).deleteRecursively() }
        writeHistory(context, kept)
        return target
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
        } catch (_: Exception) {
            // Fall back to URI last path segment.
        }
        return uri.lastPathSegment ?: "export.txt"
    }
}
