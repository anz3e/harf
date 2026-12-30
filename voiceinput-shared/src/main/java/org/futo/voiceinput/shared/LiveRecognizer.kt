package org.futo.voiceinput.shared

/**
 * Recognition that runs while the user is still speaking, in place of the Whisper model that only
 * starts once they have finished. [AudioRecognizer] calls [load], then [push] with audio as it is
 * recorded, then [finish].
 */
interface LiveRecognizer {
    /** Loads the model and starts a dictation. Throws InvalidModelException if it cannot. */
    suspend fun load()

    /** Takes 16 kHz mono audio. Returns the whole text so far when it has changed, else null. */
    suspend fun push(samples: FloatArray): String?

    /** The whole text, once the recording has ended. */
    suspend fun finish(): String

    /** Drops the dictation. Safe to call at any time, more than once. */
    fun close()
}
