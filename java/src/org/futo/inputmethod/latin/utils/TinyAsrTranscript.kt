package org.futo.inputmethod.latin.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Puts together the text of one dictation from tinyasr's events. Committed words stay; each
 * partial event replaces the words that were still open, which is how the text corrects itself
 * while the user is speaking.
 */
class TinyAsrTranscript {
    private data class Word(val text: String, val join: Boolean)

    private val committed = ArrayList<Word>()
    private var open: List<Word> = emptyList()

    fun apply(events: String) {
        for (event in Json.parseToJsonElement(events).jsonArray) {
            val e = event.jsonObject
            when (e["type"]?.jsonPrimitive?.content) {
                "commit" -> {
                    committed.addAll(words(e["words"]?.jsonArray))
                    open = emptyList()
                }
                "replace" -> {
                    committed.clear()
                    committed.addAll(words(e["words"]?.jsonArray))
                    open = emptyList()
                }
                "partial" -> open = words(e["open"]?.jsonArray) + words(e["tail"]?.jsonArray)
            }
        }
    }

    /**
     * The text so far. The model ends a sentence it thinks was cut off with "...", which is not
     * wanted at the end of a dictation.
     */
    fun text(): String {
        val out = StringBuilder()
        for (word in committed + open) {
            if (out.isNotEmpty() && !word.join && !out.endsWith("\n") && !word.text.startsWith("\n")) out.append(' ')
            out.append(word.text)
        }
        return out.toString().trim().removeSuffix("...").removeSuffix("…").trimEnd()
    }

    private fun words(array: JsonArray?): List<Word> = array?.map {
        val w = it.jsonObject
        Word(w["text"]?.jsonPrimitive?.content ?: "", w["join"]?.jsonPrimitive?.booleanOrNull == true)
    } ?: emptyList()
}
