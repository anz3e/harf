package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WhisperFileInfoTest {
    private fun header(magic: Int, audioState: Int) =
        ByteBuffer.allocate(48).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(magic).putInt(51865).putInt(1500).putInt(audioState).array().inputStream()

    @Test fun readsTheSize() {
        assertEquals("Whisper tiny", WhisperFileInfo.readName(header(0x67676d6c, 384)))
        assertEquals("Whisper small", WhisperFileInfo.readName(header(0x67676d6c, 768)))
    }

    @Test fun rejectsOtherFiles() {
        assertNull(WhisperFileInfo.readName(header(0x46554747, 768)))
        assertNull(WhisperFileInfo.readName(header(0x67676d6c, 123)))
        assertNull(WhisperFileInfo.readName(ByteArray(5).inputStream()))
    }
}
