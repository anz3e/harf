package org.futo.inputmethod.latin.utils

import java.io.BufferedInputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Harf: whether a model file holds all of the data its header lists. A copy that was cut off
 * still has a good header, loads, and then crashes on the first suggestion.
 *
 * Kept free of Android so it can be unit tested.
 */
object GgufCheck {
    private const val MAGIC = 0x46554747L // "GGUF"
    private const val ALIGNMENT_KEY = "general.alignment"

    fun isComplete(file: File): Boolean = try {
        BufferedInputStream(file.inputStream()).use { Reader(it).check(file.length()) }
    } catch (e: IOException) {
        false
    }

    /** Bytes taken by [elements] values of a ggml tensor type, or at least that many. */
    private fun dataSize(type: Int, elements: Long): Long = when (type) {
        0, 26 -> elements * 4            // F32, I32
        1, 25, 30 -> elements * 2        // F16, I16, BF16
        24 -> elements                   // I8
        27, 28 -> elements * 8           // I64, F64
        2 -> elements / 32 * 18          // Q4_0
        3 -> elements / 32 * 20          // Q4_1
        6 -> elements / 32 * 22          // Q5_0
        7 -> elements / 32 * 24          // Q5_1
        8 -> elements / 32 * 34          // Q8_0
        10 -> elements / 256 * 84        // Q2_K
        11 -> elements / 256 * 110       // Q3_K
        12 -> elements / 256 * 144       // Q4_K
        13 -> elements / 256 * 176       // Q5_K
        14 -> elements / 256 * 210       // Q6_K
        15 -> elements / 256 * 292       // Q8_K
        else -> 1
    }

    private class Reader(private val input: InputStream) {
        private var position = 0L

        fun check(length: Long): Boolean {
            if (u32() != MAGIC) return false
            val version = u32()
            if (version != 2L && version != 3L) return false
            val tensors = u64()
            val pairs = u64()
            if (tensors !in 1..100_000 || pairs !in 0..100_000) return false

            var alignment = 32L
            repeat(pairs.toInt()) {
                val key = string()
                val type = u32().toInt()
                if (key == ALIGNMENT_KEY && type == 4) alignment = u32() else skipValue(type)
            }
            if (alignment !in 1..4096) return false

            var end = 0L
            repeat(tensors.toInt()) {
                string()
                val dims = u32().toInt()
                if (dims !in 1..8) return false
                var elements = 1L
                repeat(dims) {
                    val size = u64()
                    if (size < 0 || (size > 0 && elements > length * 64 / size)) return false
                    elements *= size
                }
                val type = u32().toInt()
                val offset = u64()
                if (offset < 0 || offset > length) return false
                end = maxOf(end, offset + dataSize(type, elements))
            }

            val dataStart = (position + alignment - 1) / alignment * alignment
            return dataStart + end <= length
        }

        private fun skipValue(type: Int) {
            when (type) {
                0, 1, 7 -> skip(1)
                2, 3 -> skip(2)
                4, 5, 6 -> skip(4)
                10, 11, 12 -> skip(8)
                8 -> skip(u64())
                9 -> {
                    val inner = u32().toInt()
                    val count = u64()
                    val width = when (inner) {
                        0, 1, 7 -> 1L
                        2, 3 -> 2L
                        4, 5, 6 -> 4L
                        10, 11, 12 -> 8L
                        else -> 0L
                    }
                    if (count < 0 || count > 100_000_000) throw IOException("Bad array")
                    if (width > 0) skip(width * count)
                    else repeat(count.toInt()) { skipValue(inner) }
                }
                else -> throw IOException("Unknown value type $type")
            }
        }

        private fun byte(): Long {
            val b = input.read()
            if (b < 0) throw EOFException()
            position++
            return b.toLong()
        }

        private fun number(bytes: Int): Long {
            var value = 0L
            for (i in 0 until bytes) value = value or (byte() shl (8 * i))
            return value
        }

        private fun u32() = number(4)
        private fun u64() = number(8)

        private fun string(): String {
            val length = u64()
            if (length !in 0..10_000_000) throw IOException("Bad string")
            val bytes = ByteArray(length.toInt())
            var at = 0
            while (at < bytes.size) {
                val read = input.read(bytes, at, bytes.size - at)
                if (read < 0) throw EOFException()
                at += read
            }
            position += length
            return String(bytes, Charsets.UTF_8)
        }

        private fun skip(count: Long) {
            if (count < 0) throw IOException("Bad length")
            var left = count
            while (left > 0) {
                val skipped = input.skip(left)
                if (skipped <= 0) {
                    byte()
                    position--
                    left--
                } else {
                    left -= skipped
                }
            }
            position += count
        }
    }
}
