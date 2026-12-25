package com.yetneh.app.util

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max

/**
 * Minimal QR Code (Version 1, ECC L, mask 0) encoder for alphanumeric invite codes.
 * Supports the QR alphanumeric charset: 0-9 A-Z space $ % * + - . / :
 * Good for short codes like "YET-429".
 */
object QrCodeUtil {

    private val ALPHANUMERIC: Map<Char, Int> = mapOf(
        '0' to 0, '1' to 1, '2' to 2, '3' to 3, '4' to 4,
        '5' to 5, '6' to 6, '7' to 7, '8' to 8, '9' to 9,
        'A' to 10, 'B' to 11, 'C' to 12, 'D' to 13, 'E' to 14, 'F' to 15,
        'G' to 16, 'H' to 17, 'I' to 18, 'J' to 19, 'K' to 20, 'L' to 21,
        'M' to 22, 'N' to 23, 'O' to 24, 'P' to 25, 'Q' to 26, 'R' to 27,
        'S' to 28, 'T' to 29, 'U' to 30, 'V' to 31, 'W' to 32, 'X' to 33,
        'Y' to 34, 'Z' to 35, ' ' to 36, '$' to 37, '%' to 38, '*' to 39,
        '+' to 40, '-' to 41, '.' to 42, '/' to 43, ':' to 44,
    )

    /** Render a QR code bitmap for [text]. Returns a square bitmap (pixels). */
    fun render(text: String, pixelSize: Int = 12, quietZoneModules: Int = 4): Bitmap {
        val matrix = encodeToMatrix(text.uppercase())
        val size = matrix.size
        val total = (size + quietZoneModules * 2) * pixelSize
        val bmp = Bitmap.createBitmap(total, total, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (matrix[y][x]) {
                    val startX = (x + quietZoneModules) * pixelSize
                    val startY = (y + quietZoneModules) * pixelSize
                    for (py in startY until startY + pixelSize) {
                        for (px in startX until startX + pixelSize) {
                            bmp.setPixel(px, py, Color.BLACK)
                        }
                    }
                }
            }
        }
        return bmp
    }

    /** Encode to a 21x21 boolean matrix (true = dark). Version 1-L, mask 0. */
    fun encodeToMatrix(text: String): Array<BooleanArray> {
        val clean = text.uppercase()
        require(clean.length <= 25) { "Text too long for QR v1-L (max 25 alphanumeric chars)" }
        require(clean.all { it in ALPHANUMERIC }) { "Unsupported character for QR alphanumeric mode" }

        val dataCodewords = encodeDataCodewords(clean) // 19 codewords for v1-L
        val ecc = reedSolomonEc(dataCodewords, 7)      // 7 ECC codewords for v1-L
        val all = dataCodewords + ecc

        val bits = mutableListOf<Int>()
        for (b in all) {
            for (i in 7 downTo 0) bits.add((b shr i) and 1)
        }
        // v1-L total data+ecc bits = 26*8 = 208, plus 7 remainder bits = 0? Actually 208 bits; remainder bits for v1 = 0.
        // Ensure size.
        while (bits.size < 208) bits.add(0)

        val size = 21
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        fun set(x: Int, y: Int, dark: Boolean, function: Boolean = false) {
            if (x in 0 until size && y in 0 until size) {
                modules[y][x] = dark
                if (function) isFunction[y][x] = true
            }
        }

        fun placeFinder(x: Int, y: Int) {
            for (dy in -1..7) {
                for (dx in -1..7) {
                    val xx = x + dx
                    val yy = y + dy
                    if (xx !in 0 until size || yy !in 0 until size) continue
                    val on =
                        (dx in 0..6 && (dy == 0 || dy == 6)) ||
                        (dy in 0..6 && (dx == 0 || dx == 6)) ||
                        (dx in 2..4 && dy in 2..4)
                    set(xx, yy, on, true)
                }
            }
            // separators (white)
            for (i in -1..7) {
                if (x + i in 0 until size) {
                    if (y - 1 in 0 until size) set(x + i, y - 1, false, true)
                    if (y + 7 in 0 until size) set(x + i, y + 7, false, true)
                }
                if (y + i in 0 until size) {
                    if (x - 1 in 0 until size) set(x - 1, y + i, false, true)
                    if (x + 7 in 0 until size) set(x + 7, y + i, false, true)
                }
            }
        }

        placeFinder(0, 0)
        placeFinder(size - 7, 0)
        placeFinder(0, size - 7)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            set(i, 6, dark, true)
            set(6, i, dark, true)
        }

        // Dark module
        set(8, size - 8, true, true)

        // Reserve format info areas
        for (i in 0..8) {
            if (i != 6) {
                set(8, i, false, true)
                set(i, 8, false, true)
            }
            val j = size - 1 - i
            if (j >= 0) {
                set(8, j, false, true)
                set(j, 8, false, true)
            }
        }
        for (i in 0..7) {
            set(size - 1 - i, 8, false, true)
            set(8, size - 1 - i, false, true)
        }

        // Place data bits (zigzag upward/downward)
        var bitIndex = 0
        var dirUp = true
        var x = size - 1
        while (x > 0) {
            if (x == 6) x-- // skip timing column
            val ys = if (dirUp) (size - 1 downTo 0) else (0 until size)
            for (y in ys) {
                for (dx in 0..1) {
                    val xx = x - dx
                    if (xx < 0 || isFunction[y][xx]) continue
                    val bit = if (bitIndex < bits.size) bits[bitIndex++] else 0
                    // mask 0: (row + column) % 2 == 0
                    val masked = if (((y + xx) % 2) == 0) bit xor 1 else bit
                    modules[y][xx] = masked == 1
                }
            }
            dirUp = !dirUp
            x -= 2
        }

        // Format info for ECC L (01) mask 0 (000): bits 01 000 -> 0b01000? 
        // Precomputed format bits for L, mask 0: 111011111000100
        val formatBits = 0b111011111000100
        fun fmtBit(i: Int): Boolean = ((formatBits shr (14 - i)) and 1) == 1

        // Place format bits (around top-left)
        val formatPositionsA = listOf(
            0 to 8, 1 to 8, 2 to 8, 3 to 8, 4 to 8, 5 to 8, 7 to 8, 8 to 8, 8 to 7, 8 to 5, 8 to 4, 8 to 3, 8 to 2, 8 to 1, 8 to 0
        )
        val formatPositionsB = listOf(
            8 to (size - 1), 8 to (size - 2), 8 to (size - 3), 8 to (size - 4), 8 to (size - 5), 8 to (size - 6), 8 to (size - 7),
            (size - 8) to 8, (size - 7) to 8, (size - 6) to 8, (size - 5) to 8, (size - 4) to 8, (size - 3) to 8, (size - 2) to 8, (size - 1) to 8
        )
        for (i in 0 until 15) {
            val bit = fmtBit(i)
            val (ax, ay) = formatPositionsA[i]
            val (bx, by) = formatPositionsB[i]
            modules[ay][ax] = bit
            modules[by][bx] = bit
        }

        return modules
    }

    private fun encodeDataCodewords(text: String): IntArray {
        val bits = mutableListOf<Int>()
        // Mode: alphanumeric = 0010
        appendBits(bits, 0b0010, 4)
        // Count: 9 bits for v1 alphanumeric
        appendBits(bits, text.length, 9)
        // Data
        var i = 0
        while (i < text.length) {
            if (i + 1 < text.length) {
                val v = ALPHANUMERIC.getValue(text[i]) * 45 + ALPHANUMERIC.getValue(text[i + 1])
                appendBits(bits, v, 11)
                i += 2
            } else {
                val v = ALPHANUMERIC.getValue(text[i])
                appendBits(bits, v, 6)
                i += 1
            }
        }
        // Terminator up to 4 bits
        val maxDataBits = 19 * 8
        val terminator = minOf(4, maxDataBits - bits.size)
        appendBits(bits, 0, terminator)
        // Pad to byte
        while (bits.size % 8 != 0) bits.add(0)
        // Pad bytes
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bits.size < maxDataBits) {
            appendBits(bits, padBytes[padIdx % 2], 8)
            padIdx++
        }
        // Convert to bytes
        val out = IntArray(19)
        for (b in 0 until 19) {
            var v = 0
            for (j in 0 until 8) v = (v shl 1) or bits[b * 8 + j]
            out[b] = v
        }
        return out
    }

    private fun appendBits(bits: MutableList<Int>, value: Int, count: Int) {
        for (i in count - 1 downTo 0) {
            bits.add((value shr i) and 1)
        }
    }

    // --- Reed-Solomon over GF(256) ---
    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x >= 256) x = x xor 0x11D
        }
        for (i in 255 until 512) GF_EXP[i] = GF_EXP[i - 255]
        GF_LOG[0] = 0
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun reedSolomonEc(data: IntArray, ecCount: Int): IntArray {
        // generator polynomial
        var gen = intArrayOf(1)
        for (i in 0 until ecCount) {
            gen = polyMul(gen, intArrayOf(1, GF_EXP[i]))
        }
        // polynomial division
        val msg = IntArray(data.size + ecCount)
        System.arraycopy(data, 0, msg, 0, data.size)
        for (i in 0 until data.size) {
            val coef = msg[i]
            if (coef != 0) {
                for (j in 0 until gen.size) {
                    msg[i + j] = msg[i + j] xor gfMul(gen[j], coef)
                }
            }
        }
        return msg.copyOfRange(data.size, msg.size)
    }

    private fun polyMul(p: IntArray, q: IntArray): IntArray {
        val out = IntArray(p.size + q.size - 1)
        for (i in p.indices) {
            for (j in q.indices) {
                out[i + j] = out[i + j] xor gfMul(p[i], q[j])
            }
        }
        return out
    }
}
