package org.futo.inputmethod.latin.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

class GgufCheckTest {
    private fun ByteArrayOutputStream.number(value: Long, bytes: Int) {
        for (i in 0 until bytes) write((value shr (8 * i)).toInt() and 0xFF)
    }

    private fun ByteArrayOutputStream.text(value: String) {
        number(value.length.toLong(), 8)
        write(value.toByteArray())
    }

    /** One F32 tensor of 64 values after a string and an array of values. */
    private fun model(): ByteArray = ByteArrayOutputStream().apply {
        write("GGUF".toByteArray())
        number(3, 4)
        number(1, 8)
        number(2, 8)
        text("general.name"); number(8, 4); text("test")
        text("list"); number(9, 4); number(8, 4); number(2, 8); text("a"); text("b")
        text("weights"); number(1, 4); number(64, 8); number(0, 4); number(0, 8)
        while (size() % 32 != 0) write(0)
        write(ByteArray(256))
    }.toByteArray()

    private fun check(bytes: ByteArray): Boolean {
        val file = File.createTempFile("model", ".gguf")
        return try {
            file.writeBytes(bytes)
            GgufCheck.isComplete(file)
        } finally {
            file.delete()
        }
    }

    @Test
    fun aWholeFilePasses() = assertTrue(check(model()))

    @Test
    fun aCutOffFileFails() {
        val whole = model()
        for (length in listOf(0, 3, 30, 90, whole.size - 200, whole.size - 1)) {
            assertFalse("$length", check(whole.copyOf(length)))
        }
    }

    @Test
    fun anotherKindOfFileFails() = assertFalse(check("hello there, this is text".toByteArray()))
}
