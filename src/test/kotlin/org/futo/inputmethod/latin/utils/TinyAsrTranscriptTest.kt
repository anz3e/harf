package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class TinyAsrTranscriptTest {
    private fun words(vararg w: String) = w.joinToString(",", "[", "]") { """{"text":"$it","start":0.0,"end":1.0}""" }

    @Test
    fun openWordsAreReplacedAsTheyAreCorrected() {
        val t = TinyAsrTranscript()
        t.apply("""[{"type":"partial","open":[],"tail":${words("kia", "hall")}}]""")
        assertEquals("kia hall", t.text())
        t.apply("""[{"type":"partial","open":${words("kia", "haal")},"tail":${words("hai")}}]""")
        assertEquals("kia haal hai", t.text())
        t.apply("""[{"type":"commit","words":${words("Kia", "haal", "hai?")}},{"type":"partial","open":[],"tail":[]},{"type":"eou","at":1.0,"p":0.9}]""")
        assertEquals("Kia haal hai?", t.text())
        t.apply("""[{"type":"partial","open":${words("Theek")},"tail":[]}]""")
        assertEquals("Kia haal hai? Theek", t.text())
    }

    @Test
    fun aCutOffSentenceLosesItsDots() {
        val t = TinyAsrTranscript()
        t.apply("""[{"type":"commit","words":${words("See", "you...")}}]""")
        assertEquals("See you", t.text())
    }

    @Test
    fun joinedWordsAndLineBreaksTakeNoSpace() {
        val t = TinyAsrTranscript()
        t.apply("""[{"type":"commit","words":[{"text":"你","start":0,"end":1},{"text":"好","start":1,"end":2,"join":true},{"text":"\n","start":2,"end":2,"join":true},{"text":"ok","start":2,"end":3}]}]""")
        assertEquals("你好\nok", t.text())
    }
}
