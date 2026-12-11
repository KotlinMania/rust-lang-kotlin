// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.str

import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.char.methods.makeAsciiLowercase
import io.github.kotlinmania.rustlang.core.char.methods.makeAsciiUppercase
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonIsAscii
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemchr
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcmp
import io.github.kotlinmania.rustlang.core.mem.KmStackFrame
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.str.error.Utf8Error
import io.github.kotlinmania.rustlang.core.str.validations.CONT_MASK
import io.github.kotlinmania.rustlang.core.str.validations.runUtf8Validation
import io.github.kotlinmania.rustlang.core.str.validations.utf8AccContByte
import io.github.kotlinmania.rustlang.core.str.validations.utf8FirstByte
import io.github.kotlinmania.rustlang.core.str.validations.utf8IsContByte

/**
 * Bidirectional iterator over the 32-bit [RustChar] Unicode scalars of a UTF-8 [StrRef].
 */
public open class StrChars internal constructor(
    private val baseAddr: Long,
    private var start: Int,
    private var end: Int,
) : Iterable<RustChar> {
    public fun asStr(): StrRef =
        StrRef(SliceRef(baseAddr + start.toLong(), end - start, PrimitiveLayouts.U8))

    public fun next(): RustChar? {
        if (start >= end) return null
        val x = kmLoadU8(baseAddr + start.toLong())
        start += 1
        if (x < 128u) {
            return RustChar.fromU32Unchecked(x.toUInt())
        }
        val init = utf8FirstByte(x, 2u)
        val y = kmLoadU8(baseAddr + start.toLong())
        start += 1
        var ch = utf8AccContByte(init, y)
        if (x >= 0xE0u) {
            val z = kmLoadU8(baseAddr + start.toLong())
            start += 1
            val yZ = utf8AccContByte((y and CONT_MASK).toUInt(), z)
            ch = (init shl 12) or yZ
            if (x >= 0xF0u) {
                val w = kmLoadU8(baseAddr + start.toLong())
                start += 1
                ch = ((init and 7u) shl 18) or utf8AccContByte(yZ, w)
            }
        }
        return RustChar.fromU32Unchecked(ch)
    }

    public fun nextBack(): RustChar? {
        if (start >= end) return null
        end -= 1
        val b0 = kmLoadU8(baseAddr + end.toLong())
        if (b0 < 128u) {
            return RustChar.fromU32Unchecked(b0.toUInt())
        }
        end -= 1
        val z = kmLoadU8(baseAddr + end.toLong())
        var ch = utf8AccContByte(utf8FirstByte(z, 2u), b0)
        if (utf8IsContByte(z)) {
            end -= 1
            val y = kmLoadU8(baseAddr + end.toLong())
            var acc = utf8FirstByte(y, 3u)
            if (utf8IsContByte(y)) {
                end -= 1
                val x = kmLoadU8(baseAddr + end.toLong())
                acc = utf8AccContByte(utf8FirstByte(x, 4u), y)
            }
            ch = utf8AccContByte(acc, z)
            ch = utf8AccContByte(ch, b0)
        }
        return RustChar.fromU32Unchecked(ch)
    }

    public override fun iterator(): Iterator<RustChar> =
        object : Iterator<RustChar> {
            override fun hasNext(): Boolean = start < end

            override fun next(): RustChar =
                this@StrChars.next() ?: throw NoSuchElementException("StrChars exhausted")
        }
}

/**
 * Bidirectional `(byteIndex, RustChar)` iterator over a UTF-8 [StrRef].
 */
public open class StrCharIndices internal constructor(
    baseAddr: Long,
    start: Int,
    end: Int,
) : Iterable<Pair<Int, RustChar>> {
    private val inner: StrChars = StrChars(baseAddr, start, end)
    private var frontOffset: Int = 0
    private var backOffset: Int = end - start

    public fun next(): Pair<Int, RustChar>? {
        val idx = frontOffset
        val ch = inner.next() ?: return null
        frontOffset += ch.lenUtf8()
        return Pair(idx, ch)
    }

    public fun nextBack(): Pair<Int, RustChar>? {
        val ch = inner.nextBack() ?: return null
        backOffset -= ch.lenUtf8()
        return Pair(backOffset, ch)
    }

    public override fun iterator(): Iterator<Pair<Int, RustChar>> =
        object : Iterator<Pair<Int, RustChar>> {
            override fun hasNext(): Boolean = frontOffset < backOffset

            override fun next(): Pair<Int, RustChar> =
                this@StrCharIndices.next() ?: throw NoSuchElementException("StrCharIndices exhausted")
        }
}

/**
 * Real Rust `&str` backed by contiguous UTF-8 bytes in native/linear memory (`SliceRef<UByte>`).
 * All length, boundary, ASCII, equality, ordering, and byte-search queries are O(1) or SIMD-backed
 * with zero UTF-16 re-encoding.
 */
public open class StrRef internal constructor(
    public val bytes: SliceRef<UByte>,
) : Comparable<StrRef> {
    public fun len(): Int = bytes.len

    public fun isEmpty(): Boolean = bytes.len == 0

    public fun asBytes(): SliceRef<UByte> = bytes

    public fun asPtr(): ConstPtr = bytes.asPtr()

    public fun isCharBoundary(index: Int): Boolean {
        if (index == 0 || index == bytes.len) return true
        if (index < 0 || index > bytes.len) return false
        return kmLoadU8(bytes.rawAddress + index.toLong()).toByte() >= (-64).toByte()
    }

    public fun isAscii(): Boolean = kmNeonIsAscii(bytes.rawAddress, bytes.len.toLong())

    public fun eq(other: StrRef): Boolean =
        bytes.len == other.bytes.len &&
            kmNeonMemcmp(bytes.rawAddress, other.bytes.rawAddress, bytes.len.toLong()) == 0

    public fun cmp(other: StrRef): Ordering {
        val minLen = if (bytes.len < other.bytes.len) bytes.len else other.bytes.len
        val order = kmNeonMemcmp(bytes.rawAddress, other.bytes.rawAddress, minLen.toLong())
        val finalOrder = if (order != 0) order else (bytes.len - other.bytes.len)
        return when {
            finalOrder < 0 -> Ordering.Less
            finalOrder > 0 -> Ordering.Greater
            else -> Ordering.Equal
        }
    }

    public override fun compareTo(other: StrRef): Int =
        when (cmp(other)) {
            Ordering.Less -> -1
            Ordering.Equal -> 0
            Ordering.Greater -> 1
        }

    public fun startsWith(prefix: StrRef): Boolean =
        prefix.len() <= bytes.len &&
            kmNeonMemcmp(bytes.rawAddress, prefix.bytes.rawAddress, prefix.len().toLong()) == 0

    public fun endsWith(suffix: StrRef): Boolean {
        if (suffix.len() > bytes.len) return false
        val offset = (bytes.len - suffix.len()).toLong()
        return kmNeonMemcmp(bytes.rawAddress + offset, suffix.bytes.rawAddress, suffix.len().toLong()) == 0
    }

    public fun stripPrefix(prefix: StrRef): StrRef? =
        if (startsWith(prefix)) StrRef(bytes.subslice(prefix.len(), bytes.len)) else null

    public fun stripSuffix(suffix: StrRef): StrRef? =
        if (endsWith(suffix)) StrRef(bytes.subslice(0, bytes.len - suffix.len())) else null

    public fun findByte(needle: UByte): Int? {
        if (bytes.len <= 0) return null
        val pos = kmNeonMemchr(bytes.rawAddress, needle, bytes.len.toLong())
        return if (pos < 0L) null else pos.toInt()
    }

    public fun subslice(
        fromIndex: Int,
        toIndex: Int,
    ): StrRef {
        require(fromIndex <= toIndex && isCharBoundary(fromIndex) && isCharBoundary(toIndex)) {
            "byte range $fromIndex..<$toIndex is not a valid UTF-8 char boundary in str of len ${bytes.len}"
        }
        return StrRef(bytes.subslice(fromIndex, toIndex))
    }

    public fun splitAt(mid: Int): Pair<StrRef, StrRef> {
        require(isCharBoundary(mid)) {
            "byte index $mid is not a UTF-8 char boundary in str of len ${bytes.len}"
        }
        return Pair(StrRef(bytes.subslice(0, mid)), StrRef(bytes.subslice(mid, bytes.len)))
    }

    public fun chars(): StrChars = StrChars(bytes.rawAddress, 0, bytes.len)

    public fun charIndices(): StrCharIndices = StrCharIndices(bytes.rawAddress, 0, bytes.len)

    public fun toKotlinString(): String {
        val raw = ByteArray(bytes.len) { i -> kmLoadU8(bytes.rawAddress + i.toLong()).toByte() }
        return raw.decodeToString(throwOnInvalidSequence = true)
    }

    override fun equals(other: Any?): Boolean =
        other is StrRef && eq(other)

    override fun hashCode(): Int {
        var h = 1
        val base = bytes.rawAddress
        for (i in 0 until bytes.len) {
            h = 31 * h + kmLoadU8(base + i.toLong()).toInt()
        }
        return h
    }

    override fun toString(): String = toKotlinString()

    public companion object {
        public fun fromUtf8(bytes: SliceRef<UByte>): Result<StrRef, Utf8Error> =
            when (val res = runUtf8Validation(bytes)) {
                is Result.Ok -> Result.Ok(StrRef(bytes))
                is Result.Err -> Result.Err(res.value)
            }

        public fun fromUtf8Unchecked(bytes: SliceRef<UByte>): StrRef = StrRef(bytes)

        public fun fromRawParts(
            ptr: ConstPtr,
            len: Int,
        ): StrRef = StrRef(SliceRef(ptr.rawAddress, len, PrimitiveLayouts.U8))

        public fun allocIn(
            frame: KmStackFrame,
            text: String,
        ): StrRef {
            val encoded = text.encodeToByteArray()
            val slice = frame.allocBytes(encoded)
            return StrRef(slice.asSliceRef())
        }
    }
}

/**
 * Real Rust `&mut str` backed by contiguous mutable UTF-8 bytes in native/linear memory.
 */
public open class StrMut internal constructor(
    public val bytesMut: SliceMut<UByte>,
) : StrRef(bytesMut) {
    public fun asBytesMut(): SliceMut<UByte> = bytesMut

    public fun asMutPtr(): MutPtr = bytesMut.asMutPtr()

    public fun asStrRef(): StrRef = StrRef(bytesMut.asSliceRef())

    public fun makeAsciiLowercase() {
        bytesMut.makeAsciiLowercase()
    }

    public fun makeAsciiUppercase() {
        bytesMut.makeAsciiUppercase()
    }

    public fun splitAtMut(mid: Int): Pair<StrMut, StrMut> {
        require(isCharBoundary(mid)) {
            "byte index $mid is not a UTF-8 char boundary in str of len ${bytesMut.len}"
        }
        return Pair(StrMut(bytesMut.subsliceMut(0, mid)), StrMut(bytesMut.subsliceMut(mid, bytesMut.len)))
    }

    public companion object {
        public fun fromUtf8Mut(bytes: SliceMut<UByte>): Result<StrMut, Utf8Error> =
            when (val res = runUtf8Validation(bytes.asSliceRef())) {
                is Result.Ok -> Result.Ok(StrMut(bytes))
                is Result.Err -> Result.Err(res.value)
            }

        public fun fromUtf8UncheckedMut(bytes: SliceMut<UByte>): StrMut = StrMut(bytes)

        public fun fromRawPartsMut(
            ptr: MutPtr,
            len: Int,
        ): StrMut = StrMut(SliceMut(ptr.rawAddress, len, PrimitiveLayouts.U8))

        public fun allocMutIn(
            frame: KmStackFrame,
            text: String,
        ): StrMut {
            val encoded = text.encodeToByteArray()
            val slice = frame.allocBytes(encoded)
            return StrMut(slice)
        }
    }
}
