// rust-kotlin: manual
// port-lint: source slice/memchr.rs
package io.github.kotlinmania.rustlang.core.slice.memchr

import io.github.kotlinmania.rustlang.core.hint.assertUnchecked
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemchr
import io.github.kotlinmania.rustlang.core.mem.LinearSliceView
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.kmNormalizeUByteList
import io.github.kotlinmania.rustlang.core.mem.sizeOf
import io.github.kotlinmania.rustlang.core.num.repeatU8Int
import io.github.kotlinmania.rustlang.core.ptr.SliceRef

public typealias Chunk = Int

public val LO_USIZE: Int = repeatU8Int(0x01u.toUByte())

public val HI_USIZE: Int = repeatU8Int(0x80u.toUByte())

public val USIZE_BYTES: Int = sizeOf<Int>(typeLayoutT = PrimitiveLayouts.I32).toInt()

private const val LO_U64: ULong = 0x0101010101010101uL
private const val HI_U64: ULong = 0x8080808080808080uL

/**
 * Returns `true` if `x` contains any zero byte.
 *
 * From *Matters Computational*, J. Arndt:
 *
 * "The idea is to subtract one from each of the bytes and then look for
 * bytes where the borrow propagated all the way to the most significant
 * bit."
 */
public fun containsZeroByte(x: Int): Boolean = (x - LO_USIZE) and x.inv() and HI_USIZE != 0

private fun containsZeroByteU64(x: ULong): Boolean =
    ((x - LO_U64) and x.inv() and HI_U64) != 0uL

private fun repeatU8U64(x: UByte): ULong = LO_U64 * x.toULong()

private fun memrchrNative(
    ptr: Long,
    len: Int,
    needle: UByte,
): Int? {
    if (len <= 0) return null
    var offset = len
    val repeated = repeatU8U64(needle)
    while (offset >= 8) {
        val wordStart = offset - 8
        val word = kmLoadU64(ptr + wordStart.toLong())
        if (containsZeroByteU64(word xor repeated)) {
            for (i in (offset - 1) downTo wordStart) {
                if (kmLoadU8(ptr + i.toLong()) == needle) {
                    return i
                }
            }
        }
        offset = wordStart
    }
    for (i in (offset - 1) downTo 0) {
        if (kmLoadU8(ptr + i.toLong()) == needle) {
            return i
        }
    }
    return null
}

/**
 * Returns the first index matching the byte `x` in contiguous linear-memory [text],
 * backed directly by SIMD (`kmNeonMemchr`).
 */
public fun memchr(
    x: UByte,
    text: SliceRef<UByte>,
): Int? {
    if (text.len <= 0) return null
    val pos = kmNeonMemchr(text.rawAddress, x, text.len.toLong())
    return if (pos < 0L) null else pos.toInt()
}

/**
 * Returns the last index matching the byte `x` in contiguous linear-memory [text]
 * using 64-bit reverse word scanning over linear/native memory.
 */
public fun memrchr(
    x: UByte,
    text: SliceRef<UByte>,
): Int? = memrchrNative(text.rawAddress, text.len, x)

/**
 * Returns the first index matching the byte `x` in `text`.
 */
public fun memchr(x: UByte, text: List<UByte>): Int? {
    if (text is LinearSliceView<*> && text.elementLayout.sizeBytes == 1L) {
        val pos = kmNeonMemchr(text.pointer.rawAddress, x, text.size.toLong())
        val result = if (pos < 0L) null else pos.toInt()
        if (result != null) {
            assertUnchecked(result < text.size)
        }
        return result
    }
    val normalized = kmNormalizeUByteList(text)
    val result =
        if (normalized.size < 2 * USIZE_BYTES) {
            memchrNaive(x, normalized)
        } else {
            memchrAligned(x, normalized)
        }
    if (result != null) {
        assertUnchecked(result < normalized.size)
    }
    return result
}

public fun memchrNaive(x: UByte, text: List<UByte>): Int? {
    val normalized = kmNormalizeUByteList(text)
    var i = 0
    while (i < normalized.size) {
        if (normalized[i] == x) {
            return i
        }
        i += 1
    }
    return null
}

public fun memchrAligned(x: UByte, text: List<UByte>): Int? {
    if (text is LinearSliceView<*> && text.elementLayout.sizeBytes == 1L) {
        val pos = kmNeonMemchr(text.pointer.rawAddress, x, text.size.toLong())
        return if (pos < 0L) null else pos.toInt()
    }
    val normalized = kmNormalizeUByteList(text)
    if (normalized is LinearSliceView<*> && normalized.elementLayout.sizeBytes == 1L) {
        val pos = kmNeonMemchr(normalized.pointer.rawAddress, x, normalized.size.toLong())
        return if (pos < 0L) null else pos.toInt()
    }
    return memchrNaive(x, normalized)
}

/**
 * Returns the last index matching the byte `x` in `text`.
 */
public fun memrchr(x: UByte, text: List<UByte>): Int? {
    if (text is LinearSliceView<*> && text.elementLayout.sizeBytes == 1L) {
        val result = memrchrNative(text.pointer.rawAddress, text.size, x)
        if (result != null) {
            assertUnchecked(result < text.size)
        }
        return result
    }
    val normalized = kmNormalizeUByteList(text)
    val result = memrchrAligned(x, normalized)
    if (result != null) {
        assertUnchecked(result < normalized.size)
    }
    return result
}

public fun memrchrAligned(x: UByte, text: List<UByte>): Int? {
    if (text is LinearSliceView<*> && text.elementLayout.sizeBytes == 1L) {
        return memrchrNative(text.pointer.rawAddress, text.size, x)
    }
    val normalized = kmNormalizeUByteList(text)
    if (normalized is LinearSliceView<*> && normalized.elementLayout.sizeBytes == 1L) {
        return memrchrNative(normalized.pointer.rawAddress, normalized.size, x)
    }
    for (i in normalized.lastIndex downTo 0) {
        if (normalized[i] == x) {
            return i
        }
    }
    return null
}
