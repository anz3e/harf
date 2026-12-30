package org.futo.inputmethod.latin.xlm

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.BinaryDictionary
import org.futo.inputmethod.latin.Dictionary
import org.futo.inputmethod.latin.DictionaryFactory
import org.futo.inputmethod.latin.uix.FileKind
import org.futo.inputmethod.latin.uix.ResourceHelper
import org.futo.inputmethod.latin.utils.RomanAccents
import org.futo.inputmethod.latin.utils.RomanUrduSpelling
import java.io.File
import java.util.Locale

/**
 * Loads the Roman Urdu dictionary the user imported for the Latin Urdu language and respells voice
 * output with it. Everything is read on the phone at run time; nothing is stored or sent.
 */
object UserRomanSpellings {
    private const val TAG = "UserRomanSpellings"
    private val romanUrdu = Locale.forLanguageTag("ur-Latn")
    private val english = Locale.US

    private val mutex = Mutex()
    private var loadedFrom: Pair<String, Long>? = null
    private var words: Map<String, RomanUrduSpelling.Entry> = emptyMap()

    /** Never throws; gives [text] back unchanged when there is no dictionary to go by. */
    suspend fun apply(context: Context, text: String): String = try {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val file = ResourceHelper.findFileForKind(context, romanUrdu, FileKind.Dictionary)
                if (file == null) {
                    text
                } else {
                    load(file)
                    respell(context, text)
                }
            }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Could not apply the user's spellings", e)
        text
    }

    private fun respell(context: Context, text: String): String {
        // The same English dictionary typing uses, so English words in Urdu speech stay put.
        val englishWords = DictionaryFactory.createMainDictionaryFromManager(context, english)
        try {
            return RomanUrduSpelling(words) { englishWords.isInDictionary(it) }.apply(text)
        } finally {
            englishWords.close()
        }
    }

    private fun load(file: File) {
        val key = file.absolutePath to file.lastModified()
        if (key == loadedFrom) return

        val found = HashMap<String, RomanUrduSpelling.Entry>()
        val dictionary = BinaryDictionary(file.absolutePath, 0, file.length(), false, romanUrdu,
            Dictionary.TYPE_MAIN, false)
        try {
            var token = 0
            do {
                val next = dictionary.getNextWordProperty(token)
                val property = next.mWordProperty ?: break
                token = next.mNextToken
                val word = property.mWord
                // Roman words only, and nothing the dictionary marks as not to be suggested.
                if (property.mIsNotAWord || word.isEmpty()
                    || !RomanAccents.isRomanWord(word)) continue
                val entry = RomanUrduSpelling.Entry(word, property.mProbabilityInfo.mProbability)
                val lower = word.lowercase()
                if ((found[lower]?.probability ?: -1) < entry.probability) found[lower] = entry
            } while (token != 0)
        } finally {
            dictionary.close()
        }
        words = found
        loadedFrom = key
    }
}
