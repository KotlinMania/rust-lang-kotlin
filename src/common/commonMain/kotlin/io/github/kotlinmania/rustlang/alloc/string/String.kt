// rust-kotlin: manual
// port-lint: source string.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.alloc.string

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.borrow.Cow
import io.github.kotlinmania.rustlang.alloc.collections.TryReserveError
import io.github.kotlinmania.rustlang.alloc.vec.OwningNativeTypeLayout
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.fromRawParts
import io.github.kotlinmania.rustlang.alloc.vec.intoRawParts
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.alloc.vec.tryExtendFromSliceOfBytes
import io.github.kotlinmania.rustlang.alloc.vec.tryWithCapacity
import io.github.kotlinmania.rustlang.alloc.vec.withCapacity
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.UsizeRange
import io.github.kotlinmania.rustlang.core.borrow.Borrow
import io.github.kotlinmania.rustlang.core.borrow.BorrowMut
import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.convert.AsMut
import io.github.kotlinmania.rustlang.core.convert.AsRef
import io.github.kotlinmania.rustlang.core.intrinsics.KmForgettableResource
import io.github.kotlinmania.rustlang.core.intrinsics.kmCopy
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonIsAscii
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemchr
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8
import io.github.kotlinmania.rustlang.core.mem.FieldSpec
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.ReprKind
import io.github.kotlinmania.rustlang.core.mem.StructLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.kmNormalizeUByteList
import io.github.kotlinmania.rustlang.core.ops.deref.DerefPure
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.str.error.Utf8Error
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.core.str.fromUtf8 as coreFromUtf8
import io.github.kotlinmania.rustlang.core.str.fromUtf8Lossy as coreFromUtf8Lossy

private fun decodeUtf8ScalarAt(
    baseAddr: Long,
    offset: Long,
    width: Int,
): UInt =
    when (width) {
        1 -> kmLoadU8(baseAddr + offset).toUInt()
        2 ->
            ((kmLoadU8(baseAddr + offset).toUInt() and 0x1Fu) shl 6) or
                (kmLoadU8(baseAddr + offset + 1L).toUInt() and 0x3Fu)
        3 ->
            ((kmLoadU8(baseAddr + offset).toUInt() and 0x0Fu) shl 12) or
                ((kmLoadU8(baseAddr + offset + 1L).toUInt() and 0x3Fu) shl 6) or
                (kmLoadU8(baseAddr + offset + 2L).toUInt() and 0x3Fu)
        4 ->
            ((kmLoadU8(baseAddr + offset).toUInt() and 0x07u) shl 18) or
                ((kmLoadU8(baseAddr + offset + 1L).toUInt() and 0x3Fu) shl 12) or
                ((kmLoadU8(baseAddr + offset + 2L).toUInt() and 0x3Fu) shl 6) or
                (kmLoadU8(baseAddr + offset + 3L).toUInt() and 0x3Fu)
        else -> error("Invalid UTF-8 character byte sequence of length $width")
    }

private fun utf8WidthForScalar(cp: UInt): Int =
    when {
        cp <= 0x7Fu -> 1
        cp <= 0x7FFu -> 2
        cp <= 0xFFFFu -> 3
        else -> 4
    }

private fun writeUtf8ScalarAt(
    baseAddr: Long,
    offset: Long,
    cp: UInt,
): Int {
    val dst = baseAddr + offset
    return when {
        cp <= 0x7Fu -> {
            kmStoreU8(dst, cp.toUByte())
            1
        }
        cp <= 0x7FFu -> {
            kmStoreU8(dst, (0xC0u or (cp shr 6)).toUByte())
            kmStoreU8(dst + 1L, (0x80u or (cp and 0x3Fu)).toUByte())
            2
        }
        cp <= 0xFFFFu -> {
            kmStoreU8(dst, (0xE0u or (cp shr 12)).toUByte())
            kmStoreU8(dst + 1L, (0x80u or ((cp shr 6) and 0x3Fu)).toUByte())
            kmStoreU8(dst + 2L, (0x80u or (cp and 0x3Fu)).toUByte())
            3
        }
        else -> {
            kmStoreU8(dst, (0xF0u or (cp shr 18)).toUByte())
            kmStoreU8(dst + 1L, (0x80u or ((cp shr 12) and 0x3Fu)).toUByte())
            kmStoreU8(dst + 2L, (0x80u or ((cp shr 6) and 0x3Fu)).toUByte())
            kmStoreU8(dst + 3L, (0x80u or (cp and 0x3Fu)).toUByte())
            4
        }
    }
}

/**
 * A UTF-8 encoded, growable string backed 100% by native `Vec<UByte, Global>`.
 */
public open class RustAllocString internal constructor(
    backing: Vec<UByte, Global>,
) : DerefPure,
    Borrow<String>,
    BorrowMut<String>,
    AsRef<String>,
    AsMut<RustAllocString>,
    Drop,
    KmForgettableResource {
    private var bytesBuf: Vec<UByte, Global> = backing

    public constructor(
        vec: List<UByte> = emptyList(),
    ) : this(Vec.fromList(kmNormalizeUByteList(vec), PrimitiveLayouts.U8))

    public var vec: List<UByte>
        get() = this.bytesBuf.asSlice()
        set(value) {
            this.bytesBuf.clear()
            this.bytesBuf.extendFromSlice(kmNormalizeUByteList(value))
        }

    public override fun close() {
        this.drop()
    }

    public override fun disarmCleaner() {
        this.bytesBuf.disarmCleaner()
    }

    public override fun drop() {
        this.bytesBuf.drop()
    }

    public open fun asStr(): String {
        val curLen = this.bytesBuf.len()
        if (curLen == Usize.ZERO) return ""
        val base = this.bytesBuf.asPtr().rawAddress
        val raw = ByteArray(curLen.toIndex()) { idx -> kmLoadU8(base + idx.toLong()).toByte() }
        return raw.decodeToString()
    }

    public open fun asBytes(): List<UByte> = this.bytesBuf.asSlice()

    public open fun asSliceRef(): SliceRef<UByte> = this.bytesBuf.asSliceRef()

    public open fun asSliceMut(): SliceMut<UByte> = this.bytesBuf.asSliceMut()

    public open fun asPtr(): ConstPtr = this.bytesBuf.asPtr()

    public open fun asMutPtr(): MutPtr = this.bytesBuf.asMutPtr()

    public open fun asMutVec(): Vec<UByte, Global> = this.bytesBuf

    public open fun intoBytes(): Vec<UByte, Global> {
        val out = this.bytesBuf
        this.bytesBuf = Vec.new(PrimitiveLayouts.U8)
        return out
    }

    public open fun intoRawParts(): Triple<MutPtr, Usize, Usize> = this.intoBytes().intoRawParts()

    public open fun len(): Usize = this.bytesBuf.len()

    public open fun isEmpty(): Boolean = this.bytesBuf.isEmpty()

    public open fun capacity(): Usize = this.bytesBuf.capacity()

    public open fun isAscii(): Boolean =
        kmNeonIsAscii(this.bytesBuf.asPtr().rawAddress, this.bytesBuf.len().toLong())

    public open fun findByte(needle: UByte): Usize? {
        val pos = kmNeonMemchr(this.bytesBuf.asPtr().rawAddress, needle, this.bytesBuf.len().toLong())
        return if (pos < 0L) null else pos.toULong().toUsize()
    }

    public open fun reserve(additional: Usize) {
        this.bytesBuf.reserve(additional)
    }

    public open fun reserveExact(additional: Usize) {
        this.bytesBuf.reserveExact(additional)
    }

    public open fun tryReserve(additional: Usize): Result<Unit, TryReserveError> =
        this.bytesBuf.tryReserve(additional)

    public open fun tryReserveExact(additional: Usize): Result<Unit, TryReserveError> =
        this.bytesBuf.tryReserveExact(additional)

    /**
     * Tries to append `string` to the end of this `RustAllocString`, returning
     * [TryReserveError] if the backing buffer cannot grow.
     */
    public open fun tryPushStr(string: String): Result<Unit, TryReserveError> =
        this.bytesBuf.tryExtendFromSliceOfBytes(string.encodeToByteArray().asUByteArray().asList())

    public open fun shrinkToFit() {
        this.bytesBuf.shrinkToFit()
    }

    public open fun shrinkTo(minCapacity: Usize) {
        this.bytesBuf.shrinkTo(minCapacity)
    }

    public open fun isCharBoundary(index: Usize): Boolean {
        val total = this.len()
        if (index == Usize.ZERO || index == total) return true
        if (index > total) return false
        val b = kmLoadU8(this.bytesBuf.asPtr().rawAddress + index.toLong()).toInt()
        return (b and 0xC0) != 0x80
    }

    public open fun pushStr(string: String) {
        val utf8 = string.encodeToByteArray()
        if (utf8.isEmpty()) return
        val curLen = this.bytesBuf.len()
        val utf8Len = utf8.size.toUsize()
        this.bytesBuf.reserve(utf8Len)
        val base = this.bytesBuf.asMutPtr().rawAddress + curLen.toLong()
        for (i in utf8.indices) {
            kmStoreU8(base + i.toLong(), utf8[i].toUByte())
        }
        this.bytesBuf.setLen(curLen + utf8Len)
    }

    public open fun push(ch: RustChar) {
        val cp = ch.value
        val width = utf8WidthForScalar(cp)
        val curLen = this.bytesBuf.len()
        this.bytesBuf.reserve(width.toUsize())
        val base = this.bytesBuf.asMutPtr().rawAddress
        writeUtf8ScalarAt(base, curLen.toLong(), cp)
        this.bytesBuf.setLen(curLen + width.toUsize())
    }

    public open fun push(ch: Char) {
        this.pushStr(ch.toString())
    }

    public open fun extendFromWithin(src: Range<Usize>) {
        val start = src.start
        val endExclusive = src.end
        check(this.isCharBoundary(start) && this.isCharBoundary(endExclusive)) {
            "range $start..<$endExclusive is not on UTF-8 char boundaries"
        }
        this.bytesBuf.extendFromWithin(src)
    }

    public open fun extendFromWithin(src: UsizeRange) {
        if (src.isEmpty()) return
        this.extendFromWithin(Range(start = src.first, end = src.last + Usize.ONE))
    }

    public open fun truncate(newLen: Usize) {
        if (newLen >= this.len()) return
        check(this.isCharBoundary(newLen)) { "byte index $newLen is not a char boundary" }
        this.bytesBuf.truncate(newLen)
    }

    public open fun pop(): RustChar? {
        val curLen = this.len()
        if (curLen == Usize.ZERO) return null
        var idx = curLen - Usize.ONE
        while (idx > Usize.ZERO && !this.isCharBoundary(idx)) {
            idx -= Usize.ONE
        }
        val cp = decodeUtf8ScalarAt(this.bytesBuf.asPtr().rawAddress, idx.toLong(), (curLen - idx).toIndex())
        this.bytesBuf.truncate(idx)
        return RustChar(cp)
    }

    public open fun removeChar(idx: Usize): RustChar {
        val curLen = this.len()
        check(idx < curLen && this.isCharBoundary(idx)) {
            "cannot remove a char from byte index $idx"
        }
        var end = idx + Usize.ONE
        while (end < curLen && !this.isCharBoundary(end)) {
            end += Usize.ONE
        }
        val base = this.bytesBuf.asMutPtr().rawAddress
        val width = (end - idx).toIndex()
        val cp = decodeUtf8ScalarAt(base, idx.toLong(), width)
        val tailLen = curLen - end
        if (tailLen > Usize.ZERO) {
            kmCopy(base + idx.toLong(), base + end.toLong(), tailLen.toLong())
        }
        this.bytesBuf.setLen(curLen - width.toUsize())
        return RustChar(cp)
    }

    public open fun remove(idx: Usize): Char {
        val ch = this.removeChar(idx)
        return ch.value.toInt().toChar()
    }

    public open fun insert(
        idx: Usize,
        ch: RustChar,
    ) {
        check(this.isCharBoundary(idx)) { "byte index $idx is not a char boundary" }
        val cp = ch.value
        val width = utf8WidthForScalar(cp)
        val curLen = this.len()
        this.bytesBuf.reserve(width.toUsize())
        val base = this.bytesBuf.asMutPtr().rawAddress
        val tailLen = curLen - idx
        if (tailLen > Usize.ZERO) {
            kmCopy(base + (idx + width.toUsize()).toLong(), base + idx.toLong(), tailLen.toLong())
        }
        writeUtf8ScalarAt(base, idx.toLong(), cp)
        this.bytesBuf.setLen(curLen + width.toUsize())
    }

    public open fun insert(
        idx: Usize,
        ch: Char,
    ) {
        this.insertStr(idx, ch.toString())
    }

    public open fun insertStr(
        idx: Usize,
        string: String,
    ) {
        check(this.isCharBoundary(idx)) { "byte index $idx is not a char boundary" }
        val utf8 = string.encodeToByteArray()
        if (utf8.isEmpty()) return
        val curLen = this.len()
        val utf8Len = utf8.size.toUsize()
        this.bytesBuf.reserve(utf8Len)
        val base = this.bytesBuf.asMutPtr().rawAddress
        val tailLen = curLen - idx
        if (tailLen > Usize.ZERO) {
            kmCopy(base + (idx + utf8Len).toLong(), base + idx.toLong(), tailLen.toLong())
        }
        val dst = base + idx.toLong()
        for (i in utf8.indices) {
            kmStoreU8(dst + i.toLong(), utf8[i].toUByte())
        }
        this.bytesBuf.setLen(curLen + utf8Len)
    }

    public open fun retain(f: (RustChar) -> Boolean) {
        val curLen = this.len()
        if (curLen == Usize.ZERO) return
        val base = this.bytesBuf.asMutPtr().rawAddress
        var readIdx = Usize.ZERO
        var writeIdx = Usize.ZERO
        while (readIdx < curLen) {
            val lead = kmLoadU8(base + readIdx.toLong()).toInt()
            val width =
                when {
                    (lead and 0x80) == 0 -> 1
                    (lead and 0xE0) == 0xC0 -> 2
                    (lead and 0xF0) == 0xE0 -> 3
                    else -> 4
                }
            val end = minOf(readIdx + width.toUsize(), curLen)
            val actualWidth = (end - readIdx).toIndex()
            val ch = RustChar(decodeUtf8ScalarAt(base, readIdx.toLong(), actualWidth))
            if (f(ch)) {
                if (writeIdx != readIdx) {
                    kmCopy(base + writeIdx.toLong(), base + readIdx.toLong(), actualWidth.toLong())
                }
                writeIdx += actualWidth.toUsize()
            }
            readIdx = end
        }
        this.bytesBuf.setLen(writeIdx)
    }

    public open fun splitOff(at: Usize): RustAllocString {
        check(this.isCharBoundary(at)) { "byte index $at is not a char boundary" }
        return RustAllocString(this.bytesBuf.splitOff(at))
    }

    public open fun clear() {
        this.bytesBuf.clear()
    }

    public open fun replaceRange(
        range: Range<Usize>,
        replaceWith: String,
    ) {
        val start = range.start
        val endExclusive = range.end
        val curLen = this.len()
        check(this.isCharBoundary(start) && this.isCharBoundary(endExclusive)) {
            "range $start..<$endExclusive is not on UTF-8 char boundaries"
        }
        val utf8 = replaceWith.encodeToByteArray()
        val oldWidth = endExclusive - start
        val newWidth = utf8.size.toUsize()
        val newLen = curLen - oldWidth + newWidth
        if (newWidth > oldWidth) {
            this.bytesBuf.reserve(newWidth - oldWidth)
        }
        val base = this.bytesBuf.asMutPtr().rawAddress
        val tailLen = curLen - endExclusive
        if (tailLen > Usize.ZERO && newWidth != oldWidth) {
            kmCopy(base + (start + newWidth).toLong(), base + endExclusive.toLong(), tailLen.toLong())
        }
        val dst = base + start.toLong()
        for (i in utf8.indices) {
            kmStoreU8(dst + i.toLong(), utf8[i].toUByte())
        }
        this.bytesBuf.setLen(newLen)
    }

    public open fun replaceRange(
        range: UsizeRange,
        replaceWith: String,
    ) {
        val r =
            if (range.isEmpty()) {
                Range(start = Usize.ZERO, end = Usize.ZERO)
            } else {
                Range(start = range.first, end = range.last + Usize.ONE)
            }
        this.replaceRange(r, replaceWith)
    }

    public open fun intoBoxedStr(): String {
        val result = this.asStr()
        this.drop()
        return result
    }

    public open fun leak(): String {
        val result = this.asStr()
        this.disarmCleaner()
        return result
    }

    public open fun clone(): RustAllocString = RustAllocString(this.bytesBuf.clone())

    public open fun cloneFrom(source: RustAllocString) {
        this.bytesBuf.cloneFrom(source.bytesBuf)
    }

    public open fun eq(other: RustAllocString): Boolean = this.bytesBuf.eq(other.bytesBuf)

    public open fun ne(other: RustAllocString): Boolean = !this.eq(other)

    public open fun partialCmp(other: RustAllocString): Ordering? = this.cmp(other)

    public open fun cmp(other: RustAllocString): Ordering = this.bytesBuf.cmp(other.bytesBuf)

    public override fun equals(other: Any?): Boolean =
        other is RustAllocString && this.bytesBuf.eq(other.bytesBuf)

    public override fun hashCode(): Int = this.asBytes().hashCode()

    public override fun toString(): String = this.asStr()

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        f.append(this.asStr())
        return Result.Ok(Unit)
    }

    public open fun writeStr(s: String): Result<Unit, Unit> {
        this.pushStr(s)
        return Result.Ok(Unit)
    }

    public open fun writeChar(c: Char): Result<Unit, Unit> {
        this.push(c)
        return Result.Ok(Unit)
    }

    public open fun deref(): String = this.asStr()

    public override fun borrow(): String = this.asStr()

    public override fun borrowMut(): String = this.asStr()

    public override fun asRef(): String = this.asStr()

    public override fun asMut(): RustAllocString = this

    public companion object {
        public val STRUCT_LAYOUT: StructLayout =
            StructLayout.compute(
                name = "RustAllocString",
                fields =
                    listOf(
                        FieldSpec("ptr", 8L, 8L),
                        FieldSpec("cap", 8L, 8L),
                        FieldSpec("len", 8L, 8L),
                    ),
                repr = ReprKind.C,
            )

        public val TYPE_LAYOUT: TypeLayout<RustAllocString> =
            object : OwningNativeTypeLayout<RustAllocString> {
                override val sizeBytes: Long
                    get() = STRUCT_LAYOUT.sizeBytes

                override val alignBytes: Long
                    get() = STRUCT_LAYOUT.alignBytes

                override fun readNative(addr: Long): RustAllocString =
                    readOwnedNative(addr).also { it.disarmCleaner() }

                override fun readOwnedNative(addr: Long): RustAllocString {
                    val ptr = MutPtr(kmLoadU64(addr).toLong())
                    val cap = kmLoadU64(addr + 8L).toUsize()
                    val len = kmLoadU64(addr + 16L).toUsize()
                    return RustAllocString.fromRawParts(ptr, len, cap)
                }

                override fun writeNative(
                    addr: Long,
                    value: RustAllocString,
                ) {
                    val (ptr, len, cap) = value.intoRawParts()
                    kmStoreU64(addr, ptr.rawAddress.toULong())
                    kmStoreU64(addr + 8L, cap.toULong())
                    kmStoreU64(addr + 16L, len.toULong())
                }

                override fun dropAtNative(addr: Long) {
                    readOwnedNative(addr).drop()
                }
            }

        public fun new(): RustAllocString = RustAllocString(Vec.new(PrimitiveLayouts.U8))

        public fun withCapacity(capacity: Usize): RustAllocString =
            RustAllocString(Vec.withCapacity(capacity, PrimitiveLayouts.U8))

        public fun tryWithCapacity(capacity: Usize): Result<RustAllocString, TryReserveError> =
            when (val res = Vec.tryWithCapacity(capacity, PrimitiveLayouts.U8)) {
                is Result.Ok -> Result.Ok(RustAllocString(res.value))
                is Result.Err -> Result.Err(res.value)
            }

        public fun from(s: String): RustAllocString {
            val utf8 = s.encodeToByteArray()
            val utf8Len = utf8.size.toUsize()
            val out = withCapacity(utf8Len)
            if (utf8.isNotEmpty()) {
                val base = out.bytesBuf.asMutPtr().rawAddress
                for (i in utf8.indices) {
                    kmStoreU8(base + i.toLong(), utf8[i].toUByte())
                }
                out.bytesBuf.setLen(utf8Len)
            }
            return out
        }

        public fun fromUtf8(v: SliceRef<UByte>): Result<RustAllocString, FromUtf8Error> {
            val list = v.toList()
            return fromUtf8(list)
        }

        public fun fromUtf8Lossy(v: SliceRef<UByte>): Cow<String, RustAllocString> =
            fromUtf8Lossy(v.toList())

        public fun fromUtf8LossyOwned(v: SliceRef<UByte>): RustAllocString =
            fromUtf8LossyOwned(v.toList())

        public fun fromUtf8Unchecked(bytes: SliceRef<UByte>): RustAllocString =
            fromUtf8Unchecked(bytes.toList())

        public fun fromUtf8(vec: List<UByte>): Result<RustAllocString, FromUtf8Error> {
            val normalized = kmNormalizeUByteList(vec)
            return when (val res = coreFromUtf8(normalized)) {
                is Result.Ok -> Result.Ok(RustAllocString(normalized))
                is Result.Err -> Result.Err(FromUtf8Error(bytes = normalized, error = res.value))
            }
        }

        public fun fromUtf8Lossy(v: List<UByte>): Cow<String, RustAllocString> {
            val normalized = kmNormalizeUByteList(v)
            return when (val res = coreFromUtf8(normalized)) {
                is Result.Ok -> Cow.Borrowed(res.value)
                is Result.Err -> Cow.Owned(RustAllocString.from(coreFromUtf8Lossy(normalized)))
            }
        }

        public fun fromUtf8LossyOwned(v: List<UByte>): RustAllocString =
            RustAllocString.from(coreFromUtf8Lossy(kmNormalizeUByteList(v)))

        public fun fromUtf8Unchecked(bytes: List<UByte>): RustAllocString =
            RustAllocString(kmNormalizeUByteList(bytes))

        public fun fromUtf16(v: List<UShort>): Result<RustAllocString, FromUtf16Error> {
            val sb = StringBuilder(v.size)
            var idx = 0
            while (idx < v.size) {
                val unit = v[idx].toInt()
                when {
                    unit in 0xD800..0xDBFF -> {
                        if (idx + 1 >= v.size) {
                            return Result.Err(FromUtf16Error())
                        }
                        val low = v[idx + 1].toInt()
                        if (low !in 0xDC00..0xDFFF) {
                            return Result.Err(FromUtf16Error())
                        }
                        sb.append(unit.toChar())
                        sb.append(low.toChar())
                        idx += 2
                    }
                    unit in 0xDC00..0xDFFF -> return Result.Err(FromUtf16Error())
                    else -> {
                        sb.append(unit.toChar())
                        idx += 1
                    }
                }
            }
            return Result.Ok(RustAllocString.from(sb.toString()))
        }

        public fun fromUtf16Lossy(v: List<UShort>): RustAllocString {
            val sb = StringBuilder(v.size)
            var idx = 0
            while (idx < v.size) {
                val unit = v[idx].toInt()
                when {
                    unit in 0xD800..0xDBFF -> {
                        if (idx + 1 < v.size) {
                            val low = v[idx + 1].toInt()
                            if (low in 0xDC00..0xDFFF) {
                                sb.append(unit.toChar())
                                sb.append(low.toChar())
                                idx += 2
                                continue
                            }
                        }
                        sb.append('\uFFFD')
                        idx += 1
                    }
                    unit in 0xDC00..0xDFFF -> {
                        sb.append('\uFFFD')
                        idx += 1
                    }
                    else -> {
                        sb.append(unit.toChar())
                        idx += 1
                    }
                }
            }
            return RustAllocString.from(sb.toString())
        }

        public fun fromRawParts(
            buf: MutPtr,
            length: Usize,
            capacity: Usize,
        ): RustAllocString =
            RustAllocString(Vec.fromRawParts(buf, length, capacity, PrimitiveLayouts.U8))

        public fun default(): RustAllocString = RustAllocString.new()
    }
}

/**
 * A possible error value when converting a `RustAllocString` from a UTF-8 byte vector.
 */
public open class FromUtf8Error(
    public var bytes: List<UByte>,
    public var error: Utf8Error,
) {
    public open fun asBytes(): List<UByte> = this.bytes

    public open fun intoBytes(): List<UByte> = this.bytes

    public open fun utf8Error(): Utf8Error = this.error

    public open fun clone(): FromUtf8Error = FromUtf8Error(this.bytes.toList(), this.error.clone())

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        f.append("invalid utf-8 sequence of bytes from index ${this.error.validUpTo}")
        return Result.Ok(Unit)
    }

    public override fun equals(other: Any?): Boolean =
        other is FromUtf8Error && this.bytes == other.bytes && this.error == other.error

    public override fun hashCode(): Int = 31 * this.bytes.hashCode() + this.error.hashCode()

    public companion object
}

/**
 * A possible error value when converting a `RustAllocString` from a UTF-16 byte slice.
 */
public open class FromUtf16Error {
    public open fun clone(): FromUtf16Error = FromUtf16Error()

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        f.append("invalid utf-16: lone surrogate found")
        return Result.Ok(Unit)
    }

    public override fun equals(other: Any?): Boolean = other is FromUtf16Error

    public override fun hashCode(): Int = 0

    public companion object
}

/**
 * A trait for converting a value to a `RustAllocString`.
 */
public interface ToString {
    public fun toRustString(): RustAllocString
}

public fun fromUtf8String(v: Vec<UByte, Global>): Result<RustAllocString, FromUtf8Error> =
    RustAllocString.fromUtf8(v.asSlice())

public fun defaultRustAllocString(): RustAllocString = RustAllocString.default()

public fun String.toOwned(): RustAllocString = RustAllocString.from(this)
