package org.futo.inputmethod.latin.utils

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads which Whisper size a voice model file is from the start of its ggml header. */
object WhisperFileInfo {
    private const val GGML_MAGIC = 0x67676d6c
    private const val HEADER_BYTES = 16 // magic, n_vocab, n_audio_ctx, n_audio_state

    private val sizeByAudioState = mapOf(
        384 to "tiny",
        512 to "base",
        768 to "small",
        1024 to "medium",
        1280 to "large"
    )

    /** e.g. "Whisper small", or null when the file isn't a known Whisper model. */
    fun readName(input: InputStream): String? {
        val header = ByteArray(HEADER_BYTES)
        var filled = 0
        while(filled < HEADER_BYTES) {
            val read = input.read(header, filled, HEADER_BYTES - filled)
            if(read < 0) return null
            filled += read
        }

        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        if(buffer.getInt(0) != GGML_MAGIC) return null
        return sizeByAudioState[buffer.getInt(12)]?.let { "Whisper $it" }
    }
}
