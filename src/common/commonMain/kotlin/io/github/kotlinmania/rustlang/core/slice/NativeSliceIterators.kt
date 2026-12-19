// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.slice

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.withCapacity
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonIsAscii
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.ptr.isBitwiseCopyableLayout
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Zero-GC native cursor iterator directly over a [SliceRef]'s contiguous memory.
 */
public class NativeSliceIter<T> internal constructor(
    private val rawAddress: Long,
    private var startIndex: Long,
    private var endIndex: Long,
    private val elementLayout: TypeLayout<T>,
    @Suppress("unused")
    private val ownerPin: Any?,
) : kotlin.collections.Iterator<T>,
    Iterable<T> {
    public constructor(slice: SliceRef<T>) : this(
        rawAddress = slice.rawAddress,
        startIndex = 0L,
        endIndex = slice.len.toLong(),
        elementLayout = slice.elementLayout,
        ownerPin = slice.effectiveOwnerPin(),
    )

    override fun iterator(): kotlin.collections.Iterator<T> = this

    override fun hasNext(): Boolean = startIndex < endIndex

    override fun next(): T {
        if (startIndex >= endIndex) throw NoSuchElementException("NativeSliceIter exhausted")
        val value = elementLayout.readNative(rawAddress + startIndex * elementLayout.strideBytes)
        startIndex += 1L
        return value
    }

    public fun nextOrNull(): T? = if (startIndex < endIndex) next() else null

    public fun nextBack(): T? {
        if (startIndex >= endIndex) return null
        endIndex -= 1L
        return elementLayout.readNative(rawAddress + endIndex * elementLayout.strideBytes)
    }

    public fun len(): Usize = (endIndex - startIndex).toUsize()

    public fun asSlice(): SliceRef<T> =
        SliceRef(
            rawAddress + startIndex * elementLayout.strideBytes,
            (endIndex - startIndex).toUsize(),
            elementLayout,
            ownerPin,
        )
}

/**
 * Zero-GC iterator yielding non-overlapping immutable chunks from the end of a slice.
 */
public class NativeSliceRChunks<T> internal constructor(
    private val slice: SliceRef<T>,
    private val chunkSize: Usize,
) : kotlin.collections.Iterator<SliceRef<T>>,
    Iterable<SliceRef<T>> {
    private var endOffset: Usize = slice.len

    init {
        require(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
    }

    override fun iterator(): kotlin.collections.Iterator<SliceRef<T>> = this

    override fun hasNext(): Boolean = endOffset > Usize.ZERO

    override fun next(): SliceRef<T> {
        if (endOffset == Usize.ZERO) throw NoSuchElementException("NativeSliceRChunks exhausted")
        val take = if (endOffset < chunkSize) endOffset else chunkSize
        val start = endOffset - take
        val out = slice.subslice(start, endOffset)
        endOffset = start
        return out
    }
}

public fun <T> SliceRef<T>.len(): Usize = this.len

public fun <T> SliceRef<T>.rchunks(chunkSize: Usize): NativeSliceRChunks<T> =
    NativeSliceRChunks(this, chunkSize)

public fun <T> SliceRef<T>.toVec(): Vec<T, Global> {
    val out = Vec.withCapacity(len, elementLayout)
    if (len == Usize.ZERO) return out
    if (isBitwiseCopyableLayout(elementLayout)) {
        kmNeonMemcpy(out.asMutPtr().rawAddress, rawAddress, byteLength)
        out.setLen(len)
        return out
    }
    var i = Usize.ZERO
    while (i < len) {
        out.push(getUnchecked(i))
        i += Usize.ONE
    }
    return out
}

public fun SliceRef<UByte>.toByteArray(): ByteArray =
    ByteArray(len.toIndex()) { idx -> kmLoadU8(rawAddress + idx.toLong()).toByte() }

public fun SliceRef<UByte>.toUByteArray(): UByteArray =
    UByteArray(len.toIndex()) { idx -> kmLoadU8(rawAddress + idx.toLong()) }

public fun SliceRef<UByte>.isAscii(): Boolean =
    kmNeonIsAscii(rawAddress, len.toLong())
