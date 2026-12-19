// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.ptr

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcmp
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemset
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.StructLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.linearMutSliceView
import io.github.kotlinmania.rustlang.core.mem.linearSliceView
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeFrom
import io.github.kotlinmania.rustlang.core.ops.range.RangeFull
import io.github.kotlinmania.rustlang.core.ops.range.RangeInclusive
import io.github.kotlinmania.rustlang.core.ops.range.RangeTo
import io.github.kotlinmania.rustlang.core.ops.range.RangeToInclusive
import io.github.kotlinmania.rustlang.core.slice.NativeSliceIter
import io.github.kotlinmania.rustlang.core.slice.iter.Iter
import io.github.kotlinmania.rustlang.core.slice.iter.IterMut
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Shared typed reference (`&T`) into native/linear memory.
 */
public open class Ref<T>(
    public val rawAddress: Long,
    public val layout: TypeLayout<T>,
) {
    public fun read(): T = layout.readNative(rawAddress)

    public fun asConstPtr(): ConstPtr = ConstPtr(rawAddress)

    public fun <F> atOffset(
        byteOffset: Long,
        fieldLayout: TypeLayout<F>,
    ): Ref<F> = Ref(rawAddress + byteOffset, fieldLayout)

    public fun <F> field(
        structLayout: StructLayout,
        fieldName: String,
        fieldLayout: TypeLayout<F>,
    ): Ref<F> = atOffset(structLayout.offsetOf(fieldName), fieldLayout)

    public fun isAligned(): Boolean = layout.alignBytes <= 1L || (rawAddress % layout.alignBytes) == 0L
}

/**
 * Exclusive mutable typed reference (`&mut T`) into native/linear memory.
 */
public open class MutRef<T>(
    rawAddress: Long,
    layout: TypeLayout<T>,
) : Ref<T>(rawAddress, layout) {
    public fun write(value: T) {
        layout.writeNative(rawAddress, value)
    }

    public fun writeCopyFrom(src: Ref<T>) {
        writeCopyFrom(src.rawAddress)
    }

    public fun writeCopyFrom(srcAddr: Long) {
        val bytes = layout.sizeBytes
        if (bytes > 0L && rawAddress != srcAddr) {
            kmNeonMemcpy(rawAddress, srcAddr, bytes)
        }
    }

    public fun asMutPtr(): MutPtr = MutPtr(rawAddress)

    public fun asRef(): Ref<T> = Ref(rawAddress, layout)

    public fun <F> atOffsetMut(
        byteOffset: Long,
        fieldLayout: TypeLayout<F>,
    ): MutRef<F> = MutRef(rawAddress + byteOffset, fieldLayout)

    public fun <F> fieldMut(
        structLayout: StructLayout,
        fieldName: String,
        fieldLayout: TypeLayout<F>,
    ): MutRef<F> = atOffsetMut(structLayout.offsetOf(fieldName), fieldLayout)
}

internal fun isBitwiseComparableLayout(layout: TypeLayout<*>): Boolean =
    layout === PrimitiveLayouts.U8 ||
        layout === PrimitiveLayouts.I8 ||
        layout === PrimitiveLayouts.U16 ||
        layout === PrimitiveLayouts.I16 ||
        layout === PrimitiveLayouts.U32 ||
        layout === PrimitiveLayouts.I32 ||
        layout === PrimitiveLayouts.U64 ||
        layout === PrimitiveLayouts.I64 ||
        layout === PrimitiveLayouts.USIZE ||
        layout === PrimitiveLayouts.ISIZE ||
        layout === PrimitiveLayouts.BOOL ||
        layout === PrimitiveLayouts.CHAR ||
        layout === PrimitiveLayouts.C_CHAR ||
        layout === PrimitiveLayouts.C_SCHAR ||
        layout === PrimitiveLayouts.C_UCHAR ||
        layout === PrimitiveLayouts.C_SHORT ||
        layout === PrimitiveLayouts.C_USHORT ||
        layout === PrimitiveLayouts.C_INT ||
        layout === PrimitiveLayouts.C_UINT ||
        layout === PrimitiveLayouts.C_LONG ||
        layout === PrimitiveLayouts.C_ULONG ||
        layout === PrimitiveLayouts.C_LONGLONG ||
        layout === PrimitiveLayouts.C_ULONGLONG

internal fun isBitwiseCopyableLayout(layout: TypeLayout<*>): Boolean =
    isBitwiseComparableLayout(layout) ||
        layout === PrimitiveLayouts.F32 ||
        layout === PrimitiveLayouts.F64 ||
        layout === PrimitiveLayouts.C_FLOAT ||
        layout === PrimitiveLayouts.C_DOUBLE ||
        layout === PrimitiveLayouts.CONST_PTR ||
        layout === PrimitiveLayouts.MUT_PTR

/**
 * Shared typed slice reference (`&[T]`) backed by contiguous native/linear memory.
 */
public open class SliceRef<T> internal constructor(
    public val rawAddress: Long,
    public val len: Usize,
    public val elementLayout: TypeLayout<T>,
    @Suppress("unused")
    internal val ownerPin: Any?,
) : Iterable<T> {
    public constructor(
        rawAddress: Long,
        len: Usize,
        elementLayout: TypeLayout<T>,
    ) : this(rawAddress, len, elementLayout, ownerPin = null)

    internal open fun effectiveOwnerPin(): Any? = ownerPin

    public val byteLength: Long
        get() = len.toLong() * elementLayout.strideBytes

    public fun isEmpty(): Boolean = len == Usize.ZERO

    public fun asPtr(): ConstPtr = ConstPtr(rawAddress, len.toLong())

    public fun asPtrRange(): Range<ConstPtr> =
        Range(start = ConstPtr(rawAddress, 0L), end = ConstPtr(rawAddress + byteLength, 0L))

    public fun asSlice(): SliceRef<T> =
        SliceRef(rawAddress, len, elementLayout, effectiveOwnerPin())

    public operator fun get(index: Usize): T {
        if (index >= len) {
            throw IndexOutOfBoundsException("Index $index out of bounds for length $len")
        }
        return elementLayout.readNative(rawAddress + index.toLong() * elementLayout.strideBytes)
    }

    public operator fun get(index: Int): T {
        if (index < 0) {
            throw IndexOutOfBoundsException("Index $index out of bounds for length $len")
        }
        return this[index.toUsize()]
    }

    public operator fun get(range: Range<Usize>): SliceRef<T> = subslice(range.start, range.end)

    public operator fun get(range: RangeFrom<Usize>): SliceRef<T> = subslice(range.start, len)

    public operator fun get(range: RangeTo<Usize>): SliceRef<T> = subslice(Usize.ZERO, range.end)

    public operator fun get(range: RangeToInclusive<Usize>): SliceRef<T> {
        if (range.end >= len) {
            throw IndexOutOfBoundsException("Slice range ..=${range.end} out of bounds for length $len")
        }
        return subslice(Usize.ZERO, range.end + Usize.ONE)
    }

    public operator fun get(range: RangeInclusive<Usize>): SliceRef<T> {
        val start = range.start()
        val end = range.end()
        if (end >= len || start > end) {
            throw IndexOutOfBoundsException("Slice range $start..=$end out of bounds for length $len")
        }
        return subslice(start, end + Usize.ONE)
    }

    @Suppress("UNUSED_PARAMETER")
    public operator fun get(range: RangeFull): SliceRef<T> = asSlice()

    public operator fun get(range: IntRange): SliceRef<T> {
        if (range.isEmpty()) {
            return subslice(Usize.ZERO, Usize.ZERO)
        }
        if (range.first < 0 || range.last < 0) {
            throw IndexOutOfBoundsException("Slice range $range out of bounds for length $len")
        }
        val start = range.first.toUsize()
        val endIncl = range.last.toUsize()
        if (endIncl >= len || start > endIncl) {
            throw IndexOutOfBoundsException("Slice range $range out of bounds for length $len")
        }
        return subslice(start, endIncl + Usize.ONE)
    }

    public fun getChecked(index: Usize): T? =
        if (index < len) getUnchecked(index) else null

    public fun getChecked(range: Range<Usize>): SliceRef<T>? =
        if (range.start <= range.end && range.end <= len) subslice(range.start, range.end) else null

    public fun getChecked(range: RangeFrom<Usize>): SliceRef<T>? =
        if (range.start <= len) subslice(range.start, len) else null

    public fun getChecked(range: RangeTo<Usize>): SliceRef<T>? =
        if (range.end <= len) subslice(Usize.ZERO, range.end) else null

    public fun getChecked(range: RangeToInclusive<Usize>): SliceRef<T>? =
        if (range.end < len) subslice(Usize.ZERO, range.end + Usize.ONE) else null

    public fun getChecked(range: RangeInclusive<Usize>): SliceRef<T>? {
        val start = range.start()
        val end = range.end()
        return if (start <= end && end < len) subslice(start, end + Usize.ONE) else null
    }

    @Suppress("UNUSED_PARAMETER")
    public fun getChecked(range: RangeFull): SliceRef<T>? = asSlice()

    public fun getUnchecked(index: Usize): T =
        elementLayout.readNative(rawAddress + index.toLong() * elementLayout.strideBytes)

    public fun first(): T? = if (len == Usize.ZERO) null else getUnchecked(Usize.ZERO)

    public fun last(): T? = if (len == Usize.ZERO) null else getUnchecked(len - Usize.ONE)

    public fun contains(value: T): Boolean {
        val stride = elementLayout.strideBytes
        val count = len.toLong()
        var i = 0L
        while (i < count) {
            if (elementLayout.readNative(rawAddress + i * stride) == value) {
                return true
            }
            i += 1L
        }
        return false
    }

    public fun startsWith(needle: SliceRef<T>): Boolean {
        if (needle.len > len) return false
        if (needle.len == Usize.ZERO) return true
        if (elementLayout === needle.elementLayout && isBitwiseComparableLayout(elementLayout)) {
            return kmNeonMemcmp(rawAddress, needle.rawAddress, needle.byteLength) == 0
        }
        val stride = elementLayout.strideBytes
        val needleStride = needle.elementLayout.strideBytes
        val count = needle.len.toLong()
        var i = 0L
        while (i < count) {
            if (elementLayout.readNative(rawAddress + i * stride) != needle.elementLayout.readNative(needle.rawAddress + i * needleStride)) {
                return false
            }
            i += 1L
        }
        return true
    }

    public fun endsWith(needle: SliceRef<T>): Boolean {
        if (needle.len > len) return false
        if (needle.len == Usize.ZERO) return true
        val startIdx = len - needle.len
        val offsetAddr = rawAddress + startIdx.toLong() * elementLayout.strideBytes
        if (elementLayout === needle.elementLayout && isBitwiseComparableLayout(elementLayout)) {
            return kmNeonMemcmp(offsetAddr, needle.rawAddress, needle.byteLength) == 0
        }
        val stride = elementLayout.strideBytes
        val needleStride = needle.elementLayout.strideBytes
        val count = needle.len.toLong()
        var i = 0L
        while (i < count) {
            if (elementLayout.readNative(offsetAddr + i * stride) != needle.elementLayout.readNative(needle.rawAddress + i * needleStride)) {
                return false
            }
            i += 1L
        }
        return true
    }

    public fun stripPrefix(prefix: SliceRef<T>): SliceRef<T>? =
        if (startsWith(prefix)) subslice(prefix.len, len) else null

    public fun stripSuffix(suffix: SliceRef<T>): SliceRef<T>? =
        if (endsWith(suffix)) subslice(Usize.ZERO, len - suffix.len) else null

    public fun refAt(index: Usize): Ref<T> {
        if (index >= len) {
            throw IndexOutOfBoundsException("Index $index out of bounds for length $len")
        }
        return Ref(rawAddress + index.toLong() * elementLayout.strideBytes, elementLayout)
    }

    public fun subslice(
        fromIndex: Usize,
        toIndex: Usize,
    ): SliceRef<T> {
        if (toIndex > len || fromIndex > toIndex) {
            throw IndexOutOfBoundsException("Slice subslice($fromIndex, $toIndex) out of bounds for length $len")
        }
        val offsetAddr = rawAddress + fromIndex.toLong() * elementLayout.strideBytes
        return SliceRef(offsetAddr, toIndex - fromIndex, elementLayout, effectiveOwnerPin())
    }

    public fun toList(): List<T> = linearSliceView(ConstPtr(rawAddress, len.toLong()), len, elementLayout, effectiveOwnerPin())

    public fun iter(): Iter<T> = Iter.new(this.toList())

    public fun nativeIter(): NativeSliceIter<T> = NativeSliceIter(this)

    override fun iterator(): kotlin.collections.Iterator<T> = NativeSliceIter(this)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SliceRef<*>) return false
        if (len != other.len) return false
        if (len == Usize.ZERO) return true
        if (elementLayout === other.elementLayout && isBitwiseComparableLayout(elementLayout)) {
            return kmNeonMemcmp(rawAddress, other.rawAddress, byteLength) == 0
        }
        val stride = elementLayout.strideBytes
        val otherStride = other.elementLayout.strideBytes
        val count = len.toLong()
        var i = 0L
        while (i < count) {
            if (elementLayout.readNative(rawAddress + i * stride) != other.elementLayout.readNative(other.rawAddress + i * otherStride)) {
                return false
            }
            i += 1L
        }
        return true
    }

    override fun hashCode(): Int {
        var result = 1
        val stride = elementLayout.strideBytes
        val count = len.toLong()
        var i = 0L
        while (i < count) {
            val elem = elementLayout.readNative(rawAddress + i * stride)
            result = 31 * result + (elem?.hashCode() ?: 0)
            i += 1L
        }
        return result
    }

    override fun toString(): String {
        val sb = StringBuilder("[")
        val stride = elementLayout.strideBytes
        val count = len.toLong()
        var i = 0L
        while (i < count) {
            if (i > 0L) sb.append(", ")
            sb.append(elementLayout.readNative(rawAddress + i * stride))
            i += 1L
        }
        sb.append("]")
        return sb.toString()
    }

    public companion object {
        private val staticByteCache: MutableMap<String, SliceRef<UByte>> = linkedMapOf()

        public fun <T> empty(layout: TypeLayout<T>): SliceRef<T> =
            SliceRef(maxOf(1L, layout.alignBytes), Usize.ZERO, layout, ownerPin = null)

        public fun <T> fromRawParts(
            data: ConstPtr,
            len: Usize,
            layout: TypeLayout<T>,
        ): SliceRef<T> = SliceRef(data.rawAddress, len, layout, ownerPin = null)

        public fun staticBytes(text: String): SliceRef<UByte> {
            if (text.isEmpty()) return empty(PrimitiveLayouts.U8)
            staticByteCache[text]?.let { return it }
            val bytes = text.encodeToByteArray()
            val addr = kmAlloc(bytes.size.toLong(), 1L)
            for (i in bytes.indices) {
                kmStoreU8(addr + i.toLong(), bytes[i].toUByte())
            }
            val slice = SliceRef(addr, bytes.size.toUsize(), PrimitiveLayouts.U8, ownerPin = null)
            staticByteCache[text] = slice
            return slice
        }

        public fun staticUBytes(vararg bytes: UByte): SliceRef<UByte> {
            if (bytes.isEmpty()) return empty(PrimitiveLayouts.U8)
            val addr = kmAlloc(bytes.size.toLong(), 1L)
            for (i in bytes.indices) {
                kmStoreU8(addr + i.toLong(), bytes[i])
            }
            return SliceRef(addr, bytes.size.toUsize(), PrimitiveLayouts.U8, ownerPin = null)
        }
    }
}

/**
 * Exclusive mutable typed slice reference (`&mut [T]`) backed by contiguous native/linear memory.
 */
public open class SliceMut<T> internal constructor(
    rawAddress: Long,
    len: Usize,
    elementLayout: TypeLayout<T>,
    ownerPin: Any?,
) : SliceRef<T>(rawAddress, len, elementLayout, ownerPin) {
    public constructor(
        rawAddress: Long,
        len: Usize,
        elementLayout: TypeLayout<T>,
    ) : this(rawAddress, len, elementLayout, ownerPin = null)

    public fun asMutPtr(): MutPtr = MutPtr(rawAddress, len.toLong())

    public fun asMutPtrRange(): Range<MutPtr> =
        Range(start = MutPtr(rawAddress, 0L), end = MutPtr(rawAddress + byteLength, 0L))

    public fun asSliceRef(): SliceRef<T> =
        SliceRef(rawAddress, len, elementLayout, effectiveOwnerPin())

    public fun asMutSlice(): SliceMut<T> =
        SliceMut(rawAddress, len, elementLayout, effectiveOwnerPin())

    public operator fun set(
        index: Usize,
        value: T,
    ) {
        if (index >= len) {
            throw IndexOutOfBoundsException("Index $index out of bounds for length $len")
        }
        elementLayout.writeNative(rawAddress + index.toLong() * elementLayout.strideBytes, value)
    }

    public operator fun set(
        index: Int,
        value: T,
    ) {
        if (index < 0) {
            throw IndexOutOfBoundsException("Index $index out of bounds for length $len")
        }
        this[index.toUsize()] = value
    }

    public fun getUncheckedMut(index: Usize): MutRef<T> =
        MutRef(rawAddress + index.toLong() * elementLayout.strideBytes, elementLayout)

    public fun mutRefAt(index: Usize): MutRef<T> {
        if (index >= len) {
            throw IndexOutOfBoundsException("Index $index out of bounds for length $len")
        }
        return MutRef(rawAddress + index.toLong() * elementLayout.strideBytes, elementLayout)
    }

    public fun subsliceMut(
        fromIndex: Usize,
        toIndex: Usize,
    ): SliceMut<T> {
        if (toIndex > len || fromIndex > toIndex) {
            throw IndexOutOfBoundsException("Slice subsliceMut($fromIndex, $toIndex) out of bounds for length $len")
        }
        val offsetAddr = rawAddress + fromIndex.toLong() * elementLayout.strideBytes
        return SliceMut(offsetAddr, toIndex - fromIndex, elementLayout, effectiveOwnerPin())
    }

    public fun sliceMut(range: Range<Usize>): SliceMut<T> = subsliceMut(range.start, range.end)

    public fun sliceMut(range: RangeFrom<Usize>): SliceMut<T> = subsliceMut(range.start, len)

    public fun sliceMut(range: RangeTo<Usize>): SliceMut<T> = subsliceMut(Usize.ZERO, range.end)

    public fun sliceMut(range: RangeToInclusive<Usize>): SliceMut<T> {
        if (range.end >= len) {
            throw IndexOutOfBoundsException("Slice range ..=${range.end} out of bounds for length $len")
        }
        return subsliceMut(Usize.ZERO, range.end + Usize.ONE)
    }

    public fun sliceMut(range: RangeInclusive<Usize>): SliceMut<T> {
        val start = range.start()
        val end = range.end()
        if (end >= len || start > end) {
            throw IndexOutOfBoundsException("Slice range $start..=$end out of bounds for length $len")
        }
        return subsliceMut(start, end + Usize.ONE)
    }

    @Suppress("UNUSED_PARAMETER")
    public fun sliceMut(range: RangeFull): SliceMut<T> = asMutSlice()

    public fun sliceMut(range: IntRange): SliceMut<T> {
        if (range.isEmpty()) {
            return subsliceMut(Usize.ZERO, Usize.ZERO)
        }
        if (range.first < 0 || range.last < 0) {
            throw IndexOutOfBoundsException("Slice range $range out of bounds for length $len")
        }
        val start = range.first.toUsize()
        val endIncl = range.last.toUsize()
        if (endIncl >= len || start > endIncl) {
            throw IndexOutOfBoundsException("Slice range $range out of bounds for length $len")
        }
        return subsliceMut(start, endIncl + Usize.ONE)
    }

    public fun getMutChecked(range: Range<Usize>): SliceMut<T>? =
        if (range.start <= range.end && range.end <= len) subsliceMut(range.start, range.end) else null

    public fun getMutChecked(range: RangeFrom<Usize>): SliceMut<T>? =
        if (range.start <= len) subsliceMut(range.start, len) else null

    public fun getMutChecked(range: RangeTo<Usize>): SliceMut<T>? =
        if (range.end <= len) subsliceMut(Usize.ZERO, range.end) else null

    public fun getMutChecked(range: RangeToInclusive<Usize>): SliceMut<T>? =
        if (range.end < len) subsliceMut(Usize.ZERO, range.end + Usize.ONE) else null

    public fun getMutChecked(range: RangeInclusive<Usize>): SliceMut<T>? {
        val start = range.start()
        val end = range.end()
        return if (start <= end && end < len) subsliceMut(start, end + Usize.ONE) else null
    }

    @Suppress("UNUSED_PARAMETER")
    public fun getMutChecked(range: RangeFull): SliceMut<T>? = asMutSlice()

    public fun copyFromSlice(src: SliceRef<T>) {
        require(src.len == len) { "copyFromSlice length mismatch: dst=$len, src=${src.len}" }
        val bytes = byteLength
        if (bytes > 0L && rawAddress != src.rawAddress) {
            kmNeonMemcpy(rawAddress, src.rawAddress, bytes)
        }
    }

    public fun cloneFromSlice(src: SliceRef<T>) {
        require(src.len == len) { "cloneFromSlice length mismatch: dst=$len, src=${src.len}" }
        if (len == Usize.ZERO) return
        if (elementLayout === src.elementLayout && isBitwiseCopyableLayout(elementLayout)) {
            copyFromSlice(src)
            return
        }
        val stride = elementLayout.strideBytes
        val srcStride = src.elementLayout.strideBytes
        val count = len.toLong()
        var i = 0L
        while (i < count) {
            elementLayout.writeNative(
                rawAddress + i * stride,
                src.elementLayout.readNative(src.rawAddress + i * srcStride),
            )
            i += 1L
        }
    }

    public fun fillBytes(value: UByte) {
        val bytes = byteLength
        if (bytes > 0L) {
            kmNeonMemset(rawAddress, value, bytes)
        }
    }

    public fun toMutableList(): MutableList<T> =
        linearMutSliceView(MutPtr(rawAddress, len.toLong()), len, elementLayout, effectiveOwnerPin())

    public fun iterMut(): IterMut<T> = IterMut.new(this.toMutableList())

    public companion object {
        public fun <T> emptyMut(layout: TypeLayout<T>): SliceMut<T> =
            SliceMut(maxOf(1L, layout.alignBytes), Usize.ZERO, layout, ownerPin = null)

        public fun <T> fromRawPartsMut(
            data: MutPtr,
            len: Usize,
            layout: TypeLayout<T>,
        ): SliceMut<T> = SliceMut(data.rawAddress, len, layout, ownerPin = null)
    }
}
