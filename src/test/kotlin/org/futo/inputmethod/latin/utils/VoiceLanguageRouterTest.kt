package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceLanguageRouterTest {
    private fun choose(vararg probabilities: Pair<String, Float>) =
        VoiceLanguageRouter.choose(mapOf(*probabilities))

    @Test
    fun onlyAppliesWithBothEnglishAndUrdu() {
        assertTrue(VoiceLanguageRouter.appliesTo(listOf("en", "ur")))
        assertTrue(VoiceLanguageRouter.appliesTo(listOf("ur", "en", "ar")))
        assertFalse(VoiceLanguageRouter.appliesTo(listOf("en")))
        assertFalse(VoiceLanguageRouter.appliesTo(listOf("ur")))
        assertFalse(VoiceLanguageRouter.appliesTo(emptyList()))
    }

    @Test
    fun staysOutOfTheWayOfHindiTypists() {
        assertFalse(VoiceLanguageRouter.appliesTo(listOf("en", "ur", "hi")))
    }

    @Test
    fun clearSpeechGoesToItsOwnModel() {
        assertEquals("en", choose("en" to 0.98f, "ur" to 0.01f, "hi" to 0.01f))
        assertEquals("ur", choose("en" to 0.01f, "ur" to 0.9f, "hi" to 0.05f))
    }

    @Test
    fun hindiCountsAsUrdu() {
        assertEquals("ur", choose("en" to 0.02f, "ur" to 0.25f, "hi" to 0.7f))
        assertEquals("ur", choose("en" to 0.02f, "ur" to 0f, "hi" to 0.7f))
    }

    @Test
    fun doubtfulSpeechIsChecked() {
        val doubtful = mapOf("en" to 0.6f, "ur" to 0.2f, "hi" to 0.2f)
        assertEquals("en", VoiceLanguageRouter.choose(doubtful))
        assertTrue(VoiceLanguageRouter.isReallyEnglish(doubtful, -0.4f))
        assertFalse(VoiceLanguageRouter.isReallyEnglish(doubtful, -1.3f))
    }

    @Test
    fun surerDetectionNeedsLessConfidence() {
        val sure = mapOf("en" to 0.995f, "ur" to 0.003f, "hi" to 0.002f)
        assertTrue(VoiceLanguageRouter.isReallyEnglish(sure, -1.3f))
        assertFalse(VoiceLanguageRouter.isReallyEnglish(sure, -1.7f))
        // Nothing but English heard at all
        assertTrue(VoiceLanguageRouter.isReallyEnglish(mapOf("en" to 1f, "ur" to 0f, "hi" to 0f), -1.5f))
    }

    @Test
    fun whatIsCalledUrduRightAwayCouldNeverHavePassedTheCheck() {
        for (percent in 1..99) {
            val heard = mapOf("en" to percent / 100f, "ur" to 1f - percent / 100f, "hi" to 0f)
            assertEquals(VoiceLanguageRouter.choose(heard) == "en",
                VoiceLanguageRouter.isReallyEnglish(heard, 0f))
        }
    }

    @Test
    fun onlyTheShareBetweenTheTwoCounts() {
        // Mostly some language the user doesn't have, so what is left decides.
        assertEquals("en", choose("en" to 0.09f, "ur" to 0.005f, "hi" to 0.005f))
    }

    @Test
    fun anotherLanguageOfTheUserIsLeftToThePrimaryModel() {
        assertNull(choose("en" to 0.1f, "ur" to 0.1f, "hi" to 0.05f, "ar" to 0.7f))
        assertEquals("ur", choose("en" to 0.01f, "ur" to 0.5f, "hi" to 0.1f, "ar" to 0.2f))
    }

    @Test
    fun nothingHeardIsUndecided() {
        assertNull(choose())
        assertNull(choose("en" to 0f, "ur" to 0f, "hi" to 0f))
        assertNull(choose("en" to Float.NaN, "ur" to 0f, "hi" to 0f))
    }

    @Test
    fun asksAboutHindiAndTheUsersOtherLanguages() {
        assertEquals(listOf("en", "ur", "hi"), VoiceLanguageRouter.candidates(listOf("ur", "en")))
        assertEquals(listOf("en", "ur", "hi", "ar"),
            VoiceLanguageRouter.candidates(listOf("en", "ar", "ur")))
    }

    @Test
    fun urduSpeechGoesByTheUrduKeyboard() {
        assertEquals(1, VoiceLanguageRouter.indexOfScriptLocale(listOf("en", "ur"), "ur"))
        assertEquals(0, VoiceLanguageRouter.indexOfScriptLocale(listOf("ur", "en"), "ur"))
        // Not looked at, or not on the keyboard: the first language, as before.
        assertEquals(0, VoiceLanguageRouter.indexOfScriptLocale(listOf("en", "ur"), null))
        assertEquals(0, VoiceLanguageRouter.indexOfScriptLocale(listOf("en", "ar"), "ur"))
    }

    @Test
    fun anUrduKeyboardDecidesItsOwnScript() {
        fun roman(language: String, script: String, setting: Boolean, urdu: Boolean = true) =
            VoiceLanguageRouter.writesRomanUrdu(language, script, setting, urdu)
        // Whatever the voice setting says
        for (setting in listOf(false, true)) {
            assertFalse(roman("ur", "", setting))
            assertFalse(roman("ur", "Arab", setting))
            assertTrue(roman("ur", "Latn", setting))
        }
        // Other keyboards go by the setting
        assertFalse(roman("en", "", false))
        assertTrue(roman("en", "", true))
        assertFalse(roman("en", "", true, urdu = false))
        assertFalse(roman("ar", "", true))
        assertFalse(roman("fa", "", true))
    }
}
