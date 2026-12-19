// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.str

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.intrinsics.threeWayCompare
import io.github.kotlinmania.rustlang.core.mem.kmNormalizeUByteList
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.str.error.Utf8Error
import io.github.kotlinmania.rustlang.core.toUsize

public fun fromUtf8(v: SliceRef<UByte>): Result<StrRef, Utf8Error> =
    StrRef.fromUtf8(v)

public fun fromUtf8Mut(v: SliceMut<UByte>): Result<StrMut, Utf8Error> =
    StrMut.fromUtf8Mut(v)

public fun fromUtf8Unchecked(v: SliceRef<UByte>): StrRef =
    StrRef.fromUtf8Unchecked(v)

public fun fromUtf8UncheckedMut(v: SliceMut<UByte>): StrMut =
    StrMut.fromUtf8UncheckedMut(v)

public fun fromUtf8(v: List<UByte>): Result<String, Utf8Error> =
    io.github.kotlinmania.rustlang.core.str.converts
        .fromUtf8(kmNormalizeUByteList(v))

public fun fromUtf8Mut(v: MutableList<UByte>): Result<String, Utf8Error> =
    io.github.kotlinmania.rustlang.core.str.converts
        .fromUtf8Mut(v)

public fun fromUtf8Unchecked(v: List<UByte>): String =
    io.github.kotlinmania.rustlang.core.str.converts
        .fromUtf8Unchecked(kmNormalizeUByteList(v))

public fun fromUtf8UncheckedMut(v: MutableList<UByte>): String =
    io.github.kotlinmania.rustlang.core.str.converts
        .fromUtf8UncheckedMut(v)

public fun fromUtf8Lossy(v: SliceRef<UByte>): String {
    val bytes = ByteArray(v.len.toIndex()) { idx -> v.getUnchecked(idx.toUsize()).toByte() }
    return bytes.decodeToString(throwOnInvalidSequence = false)
}

public fun fromUtf8Lossy(v: List<UByte>): String {
    val normalized = kmNormalizeUByteList(v)
    val bytes = ByteArray(normalized.size) { normalized[it].toByte() }
    return bytes.decodeToString(throwOnInvalidSequence = false)
}

public fun String.len(): Usize = this.encodeToByteArray().size.toUsize()

public fun String.asBytes(): List<UByte> =
    this.encodeToByteArray().map { it.toUByte() }

public fun String.isCharBoundary(index: Usize): Boolean {
    val bytes = this.encodeToByteArray()
    if (index == Usize.ZERO || index.toULong() == bytes.size.toULong()) return true
    if (index.toULong() > bytes.size.toULong()) return false
    return bytes[index.toInt()] >= (-64).toByte()
}

public fun String.cmp(other: String): Ordering = threeWayCompare(this, other)

public fun String.partialCmp(other: String): Ordering = threeWayCompare(this, other)

public fun String.rustChars(): Sequence<Char> = asSequence()

/**
 * Decodes Kotlin UTF-16 `String` into genuine 32-bit [RustChar] Unicode scalars (combining
 * UTF-16 surrogate pairs instead of yielding lone surrogate code units).
 */
public fun String.rustScalars(): Sequence<RustChar> =
    sequence {
        var i = 0
        val n = this@rustScalars.length
        while (i < n) {
            val c = this@rustScalars[i]
            if (c.isHighSurrogate() && i + 1 < n && this@rustScalars[i + 1].isLowSurrogate()) {
                val hi = (c.code - 0xD800).toUInt()
                val lo = (this@rustScalars[i + 1].code - 0xDC00).toUInt()
                yield(RustChar.fromU32Unchecked(0x10000u + ((hi shl 10) or lo)))
                i += 2
            } else {
                yield(RustChar(c.code.toUInt()))
                i += 1
            }
        }
    }

public fun String.fmt(f: StringBuilder): Result<Unit, Unit> =
    run {
        f.append(this)
        Result.Ok(Unit)
    }
