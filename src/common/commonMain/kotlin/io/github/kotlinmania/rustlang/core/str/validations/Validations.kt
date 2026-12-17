// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.str.validations

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonIsAscii
import io.github.kotlinmania.rustlang.core.num.repeatU8Usize
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.str.error.Utf8Error
import io.github.kotlinmania.rustlang.core.toUsize

public fun utf8FirstByte(byte: UByte, width: UInt): UInt =
    (byte.toUInt() and (0x7Fu shr width.toInt()))

public fun utf8AccContByte(ch: UInt, byte: UByte): UInt =
    (ch shl 6) or (byte and CONT_MASK).toUInt()

public fun utf8IsContByte(byte: UByte): Boolean = byte.toByte() < (-64).toByte()

private fun readUtf8Byte(value: Any?): UByte =
    when (value) {
        is UByte -> value
        is Byte -> value.toUByte()
        else -> throw IllegalArgumentException("Expected UByte from UTF-8 iterator, got $value")
    }

public fun <T, I : Iterator<T>> nextCodePoint(bytes: I): UInt? {
    if (!bytes.hasNext()) return null
    val x = readUtf8Byte(bytes.next())
    if (x < 128u.toUByte()) {
        return x.toUInt()
    }
    val init = utf8FirstByte(x, 2u)
    val y = readUtf8Byte(bytes.next())
    var ch = utf8AccContByte(init, y)
    if (x >= 0xE0u.toUByte()) {
        val z = readUtf8Byte(bytes.next())
        val yZ = utf8AccContByte((y and CONT_MASK).toUInt(), z)
        ch = (init shl 12) or yZ
        if (x >= 0xF0u.toUByte()) {
            val w = readUtf8Byte(bytes.next())
            ch = ((init and 7u) shl 18) or utf8AccContByte(yZ, w)
        }
    }
    return ch
}

public fun nextCodePoint(bytes: ArrayDeque<UByte>): UInt? {
    val x = bytes.removeFirstOrNull() ?: return null
    if (x < 128u.toUByte()) {
        return x.toUInt()
    }
    val init = utf8FirstByte(x, 2u)
    val y = bytes.removeFirst()
    var ch = utf8AccContByte(init, y)
    if (x >= 0xE0u.toUByte()) {
        val z = bytes.removeFirst()
        val yZ = utf8AccContByte((y and CONT_MASK).toUInt(), z)
        ch = (init shl 12) or yZ
        if (x >= 0xF0u.toUByte()) {
            val w = bytes.removeFirst()
            ch = ((init and 7u) shl 18) or utf8AccContByte(yZ, w)
        }
    }
    return ch
}

public fun <T, I : Iterator<T>> nextCodePointReverse(bytes: I): UInt? {
    if (!bytes.hasNext()) return null
    val b0 = readUtf8Byte(bytes.next())
    if (b0 < 128u.toUByte()) {
        return b0.toUInt()
    }
    val z = readUtf8Byte(bytes.next())
    var ch = utf8AccContByte(utf8FirstByte(z, 2u), b0)
    if (utf8IsContByte(z)) {
        val y = readUtf8Byte(bytes.next())
        var acc = utf8FirstByte(y, 3u)
        if (utf8IsContByte(y)) {
            val x = readUtf8Byte(bytes.next())
            acc = utf8AccContByte(utf8FirstByte(x, 4u), y)
        }
        ch = utf8AccContByte(acc, z)
        ch = utf8AccContByte(ch, b0)
    }
    return ch
}

public val UTF8_CHAR_WIDTH: UByteArray =
    ubyteArrayOf(
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        1u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        2u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        3u,
        4u,
        4u,
        4u,
        4u,
        4u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
        0u,
    )

public fun containsNonascii(x: Usize): Boolean = (x and NONASCII_MASK) != Usize.ZERO

private const val NONASCII_MASK_U64: ULong = 0x8080808080808080uL

/**
 * Validates contiguous UTF-8 bytes in linear/native memory using a SIMD ASCII fast-path
 * (`kmNeonIsAscii`) and 8-byte word-at-a-time ASCII skipping (`kmLoadU64`).
 */
public fun runUtf8Validation(v: SliceRef<UByte>): Result<Unit, Utf8Error> {
    if (v.len == Usize.ZERO) return Result.Ok(Unit)
    val len = v.len.toLong()
    val base = v.rawAddress
    if (kmNeonIsAscii(base, len)) {
        return Result.Ok(Unit)
    }
    var index = 0L
    while (index < len) {
        val oldOffset = index
        val first = kmLoadU8(base + index)
        if (first >= 128u.toUByte()) {
            val w = utf8CharWidth(first).toInt()
            when (w) {
                2 -> {
                    index += 1L
                    if (index >= len) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    if (kmLoadU8(base + index).toByte() >= (-64).toByte()) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 1u.toUByte()))
                    }
                }
                3 -> {
                    index += 1L
                    if (index >= len) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    val firstInt = first.toInt()
                    val secondInt = kmLoadU8(base + index).toInt()
                    val validSecond =
                        when {
                            firstInt == 0xE0 && secondInt in 0xA0..0xBF -> true
                            firstInt in 0xE1..0xEC && secondInt in 0x80..0xBF -> true
                            firstInt == 0xED && secondInt in 0x80..0x9F -> true
                            firstInt in 0xEE..0xEF && secondInt in 0x80..0xBF -> true
                            else -> false
                        }
                    if (!validSecond) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 1u.toUByte()))
                    }
                    index += 1L
                    if (index >= len) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    if (kmLoadU8(base + index).toByte() >= (-64).toByte()) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 2u.toUByte()))
                    }
                }
                4 -> {
                    index += 1L
                    if (index >= len) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    val firstInt = first.toInt()
                    val secondInt = kmLoadU8(base + index).toInt()
                    val validSecond =
                        when {
                            firstInt == 0xF0 && secondInt in 0x90..0xBF -> true
                            firstInt in 0xF1..0xF3 && secondInt in 0x80..0xBF -> true
                            firstInt == 0xF4 && secondInt in 0x80..0x8F -> true
                            else -> false
                        }
                    if (!validSecond) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 1u.toUByte()))
                    }
                    index += 1L
                    if (index >= len) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    if (kmLoadU8(base + index).toByte() >= (-64).toByte()) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 2u.toUByte()))
                    }
                    index += 1L
                    if (index >= len) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    if (kmLoadU8(base + index).toByte() >= (-64).toByte()) {
                        return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 3u.toUByte()))
                    }
                }
                else -> return Result.Err(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 1u.toUByte()))
            }
            index += 1L
        } else {
            index += 1L
            while (index + 8L <= len && (kmLoadU64(base + index) and NONASCII_MASK_U64) == 0uL) {
                index += 8L
            }
        }
    }
    return Result.Ok(Unit)
}

public fun runUtf8Validation(v: List<UByte>): Result<Unit, Utf8Error> {
    var index = 0
    val len = v.size
    while (index < len) {
        val oldOffset = index
        val first = v[index]
        if (first >= 128u.toUByte()) {
            val w = utf8CharWidth(first).toInt()
            when (w) {
                2 -> {
                    index += 1
                    if (index >= len) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    if (v[index].toByte() >= (-64).toByte()) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 1u.toUByte()))
                    }
                }
                3 -> {
                    index += 1
                    if (index >= len) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    val firstInt = first.toInt()
                    val secondInt = v[index].toInt()
                    val validSecond =
                        when {
                            firstInt == 0xE0 && secondInt in 0xA0..0xBF -> true
                            firstInt in 0xE1..0xEC && secondInt in 0x80..0xBF -> true
                            firstInt == 0xED && secondInt in 0x80..0x9F -> true
                            firstInt in 0xEE..0xEF && secondInt in 0x80..0xBF -> true
                            else -> false
                        }
                    if (!validSecond) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 1u.toUByte()))
                    }
                    index += 1
                    if (index >= len) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    if (v[index].toByte() >= (-64).toByte()) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 2u.toUByte()))
                    }
                }
                4 -> {
                    index += 1
                    if (index >= len) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    val firstInt = first.toInt()
                    val secondInt = v[index].toInt()
                    val validSecond =
                        when {
                            firstInt == 0xF0 && secondInt in 0x90..0xBF -> true
                            firstInt in 0xF1..0xF3 && secondInt in 0x80..0xBF -> true
                            firstInt == 0xF4 && secondInt in 0x80..0x8F -> true
                            else -> false
                        }
                    if (!validSecond) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 1u.toUByte()))
                    }
                    index += 1
                    if (index >= len) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    if (v[index].toByte() >= (-64).toByte()) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 2u.toUByte()))
                    }
                    index += 1
                    if (index >= len) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = null))
                    }
                    if (v[index].toByte() >= (-64).toByte()) {
                        return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 3u.toUByte()))
                    }
                }
                else -> return Result.Err<Unit, Utf8Error>(Utf8Error(validUpTo = oldOffset.toUsize(), errorLen = 1u.toUByte()))
            }
            index += 1
        } else {
            index += 1
        }
    }
    return Result.Ok<Unit, Utf8Error>(Unit)
}

public val CONT_MASK: UByte = 0x3Fu.toUByte()

public fun utf8CharWidth(b: UByte): Usize = UTF8_CHAR_WIDTH[b.toInt()].toUsize()

public val NONASCII_MASK: Usize
    get() = repeatU8Usize(0x80u.toUByte())
