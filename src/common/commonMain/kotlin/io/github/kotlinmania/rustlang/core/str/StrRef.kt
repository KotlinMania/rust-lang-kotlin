// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.str

import io.github.kotlinmania.rustlang.core.Usize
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
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Bidirectional iterator over the 32-bit [RustChar] Unicode scalars of a UTF-8 [StrRef].
 */
public open class StrChars internal constructor(
    private val baseAddr: Long,
    private var start: Usize,
    private var end: Usize,
) : Iterable<RustChar> {
    public fun asStr(): StrRef =
        StrRef(SliceRef(baseAddr + start.toLong(), end - start, PrimitiveLayouts.U8))

    public fun next(): RustChar? {
        if (start >= end) return null
        val x = kmLoadU8(baseAddr + start.toLong())
        start += Usize.ONE
        if (x < 128u) {
            return RustChar.fromU32Unchecked(x.toUInt())
        }
        val init = utf8FirstByte(x, 2u)
        val y = kmLoadU8(baseAddr + start.toLong())
        start += Usize.ONE
        var ch = utf8AccContByte(init, y)
        if (x >= 0xE0u) {
            val z = kmLoadU8(baseAddr + start.toLong())
            start += Usize.ONE
            val yZ = utf8AccContByte((y and CONT_MASK).toUInt(), z)
            ch = (init shl 12) or yZ
            if (x >= 0xF0u) {
                val w = kmLoadU8(baseAddr + start.toLong())
                start += Usize.ONE
                ch = ((init and 7u) shl 18) or utf8AccContByte(yZ, w)
            }
        }
        return RustChar.fromU32Unchecked(ch)
    }

    public fun nextBack(): RustChar? {
        if (start >= end) return null
        end -= Usize.ONE
        val b0 = kmLoadU8(baseAddr + end.toLong())
        if (b0 < 128u) {
            return RustChar.fromU32Unchecked(b0.toUInt())
        }
        end -= Usize.ONE
        val z = kmLoadU8(baseAddr + end.toLong())
        var ch = utf8AccContByte(utf8FirstByte(z, 2u), b0)
        if (utf8IsContByte(z)) {
            end -= Usize.ONE
            val y = kmLoadU8(baseAddr + end.toLong())
            var acc = utf8FirstByte(y, 3u)
            if (utf8IsContByte(y)) {
                end -= Usize.ONE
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
    start: Usize,
    end: Usize,
) : Iterable<Pair<Usize, RustChar>> {
    private val inner: StrChars = StrChars(baseAddr, start, end)
    private var frontOffset: Usize = Usize.ZERO
    private var backOffset: Usize = end - start

    public fun next(): Pair<Usize, RustChar>? {
        val idx = frontOffset
        val ch = inner.next() ?: return null
        frontOffset += ch.lenUtf8()
        return Pair(idx, ch)
    }

    public fun nextBack(): Pair<Usize, RustChar>? {
        val ch = inner.nextBack() ?: return null
        backOffset -= ch.lenUtf8()
        return Pair(backOffset, ch)
    }

    public override fun iterator(): Iterator<Pair<Usize, RustChar>> =
        object : Iterator<Pair<Usize, RustChar>> {
            override fun hasNext(): Boolean = frontOffset < backOffset

            override fun next(): Pair<Usize, RustChar> =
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
    public fun len(): Usize = bytes.len

    public fun isEmpty(): Boolean = bytes.len == Usize.ZERO

    public fun asBytes(): SliceRef<UByte> = bytes

    public fun asPtr(): ConstPtr = bytes.asPtr()

    public fun isCharBoundary(index: Usize): Boolean {
        if (index == Usize.ZERO || index == bytes.len) return true
        if (index > bytes.len) return false
        return kmLoadU8(bytes.rawAddress + index.toLong()).toByte() >= (-64).toByte()
    }

    public fun isAscii(): Boolean = kmNeonIsAscii(bytes.rawAddress, bytes.len.toLong())

    public fun eq(other: StrRef): Boolean =
        bytes.len == other.bytes.len &&
            kmNeonMemcmp(bytes.rawAddress, other.bytes.rawAddress, bytes.len.toLong()) == 0

    public fun cmp(other: StrRef): Ordering {
        val minLen = minOf(bytes.len, other.bytes.len)
        val order = kmNeonMemcmp(bytes.rawAddress, other.bytes.rawAddress, minLen.toLong())
        return when {
            order < 0 -> Ordering.Less
            order > 0 -> Ordering.Greater
            bytes.len < other.bytes.len -> Ordering.Less
            bytes.len > other.bytes.len -> Ordering.Greater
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
        if (endsWith(suffix)) StrRef(bytes.subslice(Usize.ZERO, bytes.len - suffix.len())) else null

    public fun findByte(needle: UByte): Usize? {
        if (bytes.len == Usize.ZERO) return null
        val pos = kmNeonMemchr(bytes.rawAddress, needle, bytes.len.toLong())
        return if (pos < 0L) null else pos.toUsize()
    }

    public fun subslice(
        fromIndex: Usize,
        toIndex: Usize,
    ): StrRef {
        require(fromIndex <= toIndex && isCharBoundary(fromIndex) && isCharBoundary(toIndex)) {
            "byte range $fromIndex..<$toIndex is not a valid UTF-8 char boundary in str of len ${bytes.len}"
        }
        return StrRef(bytes.subslice(fromIndex, toIndex))
    }

    public fun splitAt(mid: Usize): Pair<StrRef, StrRef> {
        require(isCharBoundary(mid)) {
            "byte index $mid is not a UTF-8 char boundary in str of len ${bytes.len}"
        }
        return Pair(StrRef(bytes.subslice(Usize.ZERO, mid)), StrRef(bytes.subslice(mid, bytes.len)))
    }

    public fun chars(): StrChars = StrChars(bytes.rawAddress, Usize.ZERO, bytes.len)

    public fun charIndices(): StrCharIndices = StrCharIndices(bytes.rawAddress, Usize.ZERO, bytes.len)

    public fun toKotlinString(): String {
        val raw = ByteArray(bytes.len.toIndex()) { i -> kmLoadU8(bytes.rawAddress + i.toLong()).toByte() }
        return raw.decodeToString(throwOnInvalidSequence = true)
    }

    override fun equals(other: Any?): Boolean =
        other is StrRef && eq(other)

    override fun hashCode(): Int {
        var h = 1
        val base = bytes.rawAddress
        val n = bytes.len.toLong()
        var i = 0L
        while (i < n) {
            h = 31 * h + kmLoadU8(base + i).toInt()
            i += 1L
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
            len: Usize,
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

    public fun splitAtMut(mid: Usize): Pair<StrMut, StrMut> {
        require(isCharBoundary(mid)) {
            "byte index $mid is not a UTF-8 char boundary in str of len ${bytesMut.len}"
        }
        return Pair(StrMut(bytesMut.subsliceMut(Usize.ZERO, mid)), StrMut(bytesMut.subsliceMut(mid, bytesMut.len)))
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
            len: Usize,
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
