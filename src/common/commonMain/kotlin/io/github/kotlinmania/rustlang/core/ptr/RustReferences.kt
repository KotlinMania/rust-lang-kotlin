// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.ptr

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemset
import io.github.kotlinmania.rustlang.core.mem.StructLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.linearMutSliceView
import io.github.kotlinmania.rustlang.core.mem.linearSliceView
import io.github.kotlinmania.rustlang.core.slice.iter.Iter
import io.github.kotlinmania.rustlang.core.slice.iter.IterMut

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

/**
 * Shared typed slice reference (`&[T]`) backed by contiguous native/linear memory.
 */
public open class SliceRef<T>(
    public val rawAddress: Long,
    public val len: Usize,
    public val elementLayout: TypeLayout<T>,
) {
    public val byteLength: Long
        get() = len.toLong() * elementLayout.strideBytes

    public fun isEmpty(): Boolean = len == Usize.ZERO

    public fun asPtr(): ConstPtr = ConstPtr(rawAddress, len.toLong())

    public operator fun get(index: Usize): T {
        if (index >= len) {
            throw IndexOutOfBoundsException("Index $index out of bounds for length $len")
        }
        return elementLayout.readNative(rawAddress + index.toLong() * elementLayout.strideBytes)
    }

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
        return SliceRef(offsetAddr, toIndex - fromIndex, elementLayout)
    }

    public fun toList(): List<T> = linearSliceView(ConstPtr(rawAddress, len.toLong()), len, elementLayout)

    public fun iter(): Iter<T> = Iter.new(this.toList())
}

/**
 * Exclusive mutable typed slice reference (`&mut [T]`) backed by contiguous native/linear memory.
 */
public open class SliceMut<T>(
    rawAddress: Long,
    len: Usize,
    elementLayout: TypeLayout<T>,
) : SliceRef<T>(rawAddress, len, elementLayout) {
    public fun asMutPtr(): MutPtr = MutPtr(rawAddress, len.toLong())

    public fun asSliceRef(): SliceRef<T> = SliceRef(rawAddress, len, elementLayout)

    public operator fun set(
        index: Usize,
        value: T,
    ) {
        if (index >= len) {
            throw IndexOutOfBoundsException("Index $index out of bounds for length $len")
        }
        elementLayout.writeNative(rawAddress + index.toLong() * elementLayout.strideBytes, value)
    }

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
        return SliceMut(offsetAddr, toIndex - fromIndex, elementLayout)
    }

    public fun copyFromSlice(src: SliceRef<T>) {
        require(src.len == len) { "copyFromSlice length mismatch: dst=$len, src=${src.len}" }
        val bytes = byteLength
        if (bytes > 0L && rawAddress != src.rawAddress) {
            kmNeonMemcpy(rawAddress, src.rawAddress, bytes)
        }
    }

    public fun fillBytes(value: UByte) {
        val bytes = byteLength
        if (bytes > 0L) {
            kmNeonMemset(rawAddress, value, bytes)
        }
    }

    public fun toMutableList(): MutableList<T> = linearMutSliceView(MutPtr(rawAddress, len.toLong()), len, elementLayout)

    public fun iterMut(): IterMut<T> = IterMut.new(this.toMutableList())
}
