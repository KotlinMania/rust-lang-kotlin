// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.slice

import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator as RustIterator

private inline fun <T> arraySliceView(
    size: Int,
    crossinline getAt: (Int) -> T,
    crossinline setAt: (Int, T) -> T,
): MutableList<T> =
    object : AbstractMutableList<T>() {
        override val size: Int
            get() = size

        override fun get(index: Int): T {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            return getAt(index)
        }

        override fun set(
            index: Int,
            element: T,
        ): T {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            val prev = getAt(index)
            setAt(index, element)
            return prev
        }

        override fun add(
            index: Int,
            element: T,
        ): Unit = throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")

        override fun removeAt(index: Int): T =
            throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")
    }

private fun ubyteArraySliceView(array: UByteArray): MutableList<UByte> =
    object : AbstractMutableList<UByte>() {
        override val size: Int
            get() = array.size

        override fun get(index: Int): UByte {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            return array[index]
        }

        override fun set(
            index: Int,
            element: UByte,
        ): UByte {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            val prev = array[index]
            array[index] = element
            return prev
        }

        override fun add(
            index: Int,
            element: UByte,
        ): Unit = throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")

        override fun removeAt(index: Int): UByte =
            throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")
    }

private fun uintArraySliceView(array: UIntArray): MutableList<UInt> =
    object : AbstractMutableList<UInt>() {
        override val size: Int
            get() = array.size

        override fun get(index: Int): UInt {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            return array[index]
        }

        override fun set(
            index: Int,
            element: UInt,
        ): UInt {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            val prev = array[index]
            array[index] = element
            return prev
        }

        override fun add(
            index: Int,
            element: UInt,
        ): Unit = throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")

        override fun removeAt(index: Int): UInt =
            throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")
    }

private fun byteArraySliceView(array: ByteArray): MutableList<Byte> =
    object : AbstractMutableList<Byte>() {
        override val size: Int
            get() = array.size

        override fun get(index: Int): Byte {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            return array[index]
        }

        override fun set(
            index: Int,
            element: Byte,
        ): Byte {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            val prev = array[index]
            array[index] = element
            return prev
        }

        override fun add(
            index: Int,
            element: Byte,
        ): Unit = throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")

        override fun removeAt(index: Int): Byte =
            throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")
    }

private fun intArraySliceView(array: IntArray): MutableList<Int> =
    object : AbstractMutableList<Int>() {
        override val size: Int
            get() = array.size

        override fun get(index: Int): Int {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            return array[index]
        }

        override fun set(
            index: Int,
            element: Int,
        ): Int {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            val prev = array[index]
            array[index] = element
            return prev
        }

        override fun add(
            index: Int,
            element: Int,
        ): Unit = throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")

        override fun removeAt(index: Int): Int =
            throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")
    }

private fun <T, A : Allocator> vecSliceView(vec: Vec<T, A>): MutableList<T> =
    object : AbstractMutableList<T>() {
        override val size: Int
            get() = vec.len().toCount()

        override fun get(index: Int): T {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            return vec[index.toUsize()]
        }

        override fun set(
            index: Int,
            element: T,
        ): T {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            return vec.set(index.toUsize(), element)
        }

        override fun add(
            index: Int,
            element: T,
        ): Unit = throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")

        override fun removeAt(index: Int): T =
            throw UnsupportedOperationException("fixed-size slice view does not support structural resizing")
    }

private fun <T> asMutableBackingList(list: List<T>): MutableList<T> =
    if (list is MutableList<T>) {
        list
    } else {
        list.toMutableList()
    }

/**
 * An iterator over a slice in (non-overlapping) chunks (`chunkSize` elements at a time),
 * starting at the beginning of the slice.
 */
public open class Chunks<T> internal constructor(
    private val slice: List<T>,
    chunkSize: Usize,
) : Iterable<List<T>> {
    private val chunkCount: Int = chunkSize.toCount()
    private var start: Int = 0
    private var end: Int = slice.size

    init {
        check(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
    }

    public open fun len(): Usize {
        val remaining = end - start
        return if (remaining <= 0) {
            Usize.ZERO
        } else {
            ((remaining.toLong() + chunkCount.toLong() - 1L) / chunkCount.toLong()).toUsize()
        }
    }

    public open fun isEmpty(): Boolean = start >= end

    public open fun next(): List<T>? {
        if (start >= end) return null
        val chunkEnd = minOf(start.toLong() + chunkCount.toLong(), end.toLong()).toInt()
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): List<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkCount
        val size = if (rem != 0) rem else chunkCount
        val chunkStart = end - size
        val chunk = slice.subList(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun iterator(): Iterator<List<T>> =
        object : Iterator<List<T>> {
            override fun hasNext(): Boolean = !this@Chunks.isEmpty()

            override fun next(): List<T> =
                this@Chunks.next() ?: throw NoSuchElementException("Chunks iterator exhausted")
        }
}

/**
 * An iterator over a mutable slice in (non-overlapping) write-through chunks
 * (`chunkSize` elements at a time), starting at the beginning of the slice.
 */
public open class ChunksMut<T> internal constructor(
    private val slice: MutableList<T>,
    chunkSize: Usize,
) : Iterable<MutableList<T>> {
    private val chunkCount: Int = chunkSize.toCount()
    private var start: Int = 0
    private var end: Int = slice.size

    init {
        check(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
    }

    public open fun len(): Usize {
        val remaining = end - start
        return if (remaining <= 0) {
            Usize.ZERO
        } else {
            ((remaining.toLong() + chunkCount.toLong() - 1L) / chunkCount.toLong()).toUsize()
        }
    }

    public open fun isEmpty(): Boolean = start >= end

    public open fun next(): MutableList<T>? {
        if (start >= end) return null
        val chunkEnd = minOf(start.toLong() + chunkCount.toLong(), end.toLong()).toInt()
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): MutableList<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkCount
        val size = if (rem != 0) rem else chunkCount
        val chunkStart = end - size
        val chunk = slice.subList(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun iterator(): Iterator<MutableList<T>> =
        object : Iterator<MutableList<T>> {
            override fun hasNext(): Boolean = !this@ChunksMut.isEmpty()

            override fun next(): MutableList<T> =
                this@ChunksMut.next() ?: throw NoSuchElementException("ChunksMut iterator exhausted")
        }
}

/**
 * An iterator over a slice in (non-overlapping) chunks of exactly `chunkSize` elements,
 * starting at the beginning of the slice, with any trailing remainder accessible via [remainder].
 */
public open class ChunksExact<T> internal constructor(
    private val slice: List<T>,
    chunkSize: Usize,
) : Iterable<List<T>> {
    private val chunkCount: Int = chunkSize.toCount()
    private val fullEnd: Int
    private var start: Int = 0
    private var end: Int

    init {
        check(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
        fullEnd = (slice.size / chunkCount) * chunkCount
        end = fullEnd
    }

    public open fun len(): Usize =
        if (end <= start) Usize.ZERO else ((end - start) / chunkCount).toUsize()

    public open fun isEmpty(): Boolean = start >= end

    public open fun remainder(): List<T> = slice.subList(fullEnd, slice.size)

    public open fun next(): List<T>? {
        if (start >= end) return null
        val chunkEnd = start + chunkCount
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): List<T>? {
        if (start >= end) return null
        val chunkStart = end - chunkCount
        val chunk = slice.subList(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun iterator(): Iterator<List<T>> =
        object : Iterator<List<T>> {
            override fun hasNext(): Boolean = !this@ChunksExact.isEmpty()

            override fun next(): List<T> =
                this@ChunksExact.next() ?: throw NoSuchElementException("ChunksExact iterator exhausted")
        }
}

/**
 * An iterator over a mutable slice in (non-overlapping) write-through chunks of exactly
 * `chunkSize` elements, starting at the beginning of the slice, with any trailing remainder
 * accessible via [remainder] or [intoRemainder].
 */
public open class ChunksExactMut<T> internal constructor(
    private val slice: MutableList<T>,
    chunkSize: Usize,
) : Iterable<MutableList<T>> {
    private val chunkCount: Int = chunkSize.toCount()
    private val fullEnd: Int
    private var start: Int = 0
    private var end: Int

    init {
        check(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
        fullEnd = (slice.size / chunkCount) * chunkCount
        end = fullEnd
    }

    public open fun len(): Usize =
        if (end <= start) Usize.ZERO else ((end - start) / chunkCount).toUsize()

    public open fun isEmpty(): Boolean = start >= end

    public open fun remainder(): List<T> = slice.subList(fullEnd, slice.size)

    public open fun intoRemainder(): MutableList<T> = slice.subList(fullEnd, slice.size)

    public open fun next(): MutableList<T>? {
        if (start >= end) return null
        val chunkEnd = start + chunkCount
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): MutableList<T>? {
        if (start >= end) return null
        val chunkStart = end - chunkCount
        val chunk = slice.subList(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun iterator(): Iterator<MutableList<T>> =
        object : Iterator<MutableList<T>> {
            override fun hasNext(): Boolean = !this@ChunksExactMut.isEmpty()

            override fun next(): MutableList<T> =
                this@ChunksExactMut.next() ?: throw NoSuchElementException("ChunksExactMut iterator exhausted")
        }
}

/**
 * An iterator over all contiguous windows of length `windowSize`.
 */
public open class Windows<T> internal constructor(
    private val slice: List<T>,
    windowSize: Usize,
) : Iterable<List<T>> {
    private var start: Int = 0
    private var remaining: Int
    private val winCount: Int

    init {
        check(windowSize > Usize.ZERO) { "window size must be non-zero" }
        if (windowSize.toULong() > slice.size.toULong()) {
            remaining = 0
            winCount = 0
        } else {
            winCount = windowSize.toInt()
            remaining = slice.size - winCount + 1
        }
    }

    public open fun len(): Usize = remaining.toUsize()

    public open fun isEmpty(): Boolean = remaining == 0

    public open fun next(): List<T>? {
        if (remaining == 0) return null
        val window = slice.subList(start, start + winCount)
        start += 1
        remaining -= 1
        return window
    }

    public open fun nextBack(): List<T>? {
        if (remaining == 0) return null
        val backStart = start + remaining - 1
        val window = slice.subList(backStart, backStart + winCount)
        remaining -= 1
        return window
    }

    public override fun iterator(): Iterator<List<T>> =
        object : Iterator<List<T>> {
            override fun hasNext(): Boolean = !this@Windows.isEmpty()

            override fun next(): List<T> =
                this@Windows.next() ?: throw NoSuchElementException("Windows iterator exhausted")
        }
}

public fun <T> List<T>.chunks(chunkSize: Usize): Chunks<T> = Chunks(this, chunkSize)

public fun <T> List<T>.chunksMut(chunkSize: Usize): ChunksMut<T> = ChunksMut(asMutableBackingList(this), chunkSize)

public fun <T> List<T>.chunksExact(chunkSize: Usize): ChunksExact<T> = ChunksExact(this, chunkSize)

public fun <T> List<T>.chunksExactMut(chunkSize: Usize): ChunksExactMut<T> =
    ChunksExactMut(asMutableBackingList(this), chunkSize)

public fun <T> List<T>.windows(windowSize: Usize): Windows<T> = Windows(this, windowSize)

public fun <T, A : Allocator> Vec<T, A>.chunks(chunkSize: Usize): Chunks<T> =
    Chunks(vecSliceView(this), chunkSize)

public fun <T, A : Allocator> Vec<T, A>.chunksMut(chunkSize: Usize): ChunksMut<T> =
    ChunksMut(vecSliceView(this), chunkSize)

public fun <T, A : Allocator> Vec<T, A>.chunksExact(chunkSize: Usize): ChunksExact<T> =
    ChunksExact(vecSliceView(this), chunkSize)

public fun <T, A : Allocator> Vec<T, A>.chunksExactMut(chunkSize: Usize): ChunksExactMut<T> =
    ChunksExactMut(vecSliceView(this), chunkSize)

public fun <T, A : Allocator> Vec<T, A>.windows(windowSize: Usize): Windows<T> =
    Windows(vecSliceView(this), windowSize)

public fun UByteArray.chunks(chunkSize: Usize): Chunks<UByte> =
    Chunks(ubyteArraySliceView(this), chunkSize)

public fun UByteArray.chunksMut(chunkSize: Usize): ChunksMut<UByte> =
    ChunksMut(ubyteArraySliceView(this), chunkSize)

public fun UByteArray.chunksExact(chunkSize: Usize): ChunksExact<UByte> =
    ChunksExact(ubyteArraySliceView(this), chunkSize)

public fun UByteArray.chunksExactMut(chunkSize: Usize): ChunksExactMut<UByte> =
    ChunksExactMut(ubyteArraySliceView(this), chunkSize)

public fun UByteArray.windows(windowSize: Usize): Windows<UByte> =
    Windows(ubyteArraySliceView(this), windowSize)

public fun UIntArray.chunks(chunkSize: Usize): Chunks<UInt> =
    Chunks(uintArraySliceView(this), chunkSize)

public fun UIntArray.chunksMut(chunkSize: Usize): ChunksMut<UInt> =
    ChunksMut(uintArraySliceView(this), chunkSize)

public fun UIntArray.chunksExact(chunkSize: Usize): ChunksExact<UInt> =
    ChunksExact(uintArraySliceView(this), chunkSize)

public fun UIntArray.chunksExactMut(chunkSize: Usize): ChunksExactMut<UInt> =
    ChunksExactMut(uintArraySliceView(this), chunkSize)

public fun UIntArray.windows(windowSize: Usize): Windows<UInt> =
    Windows(uintArraySliceView(this), windowSize)

public fun ByteArray.chunks(chunkSize: Usize): Chunks<Byte> =
    Chunks(byteArraySliceView(this), chunkSize)

public fun ByteArray.chunksMut(chunkSize: Usize): ChunksMut<Byte> =
    ChunksMut(byteArraySliceView(this), chunkSize)

public fun ByteArray.chunksExact(chunkSize: Usize): ChunksExact<Byte> =
    ChunksExact(byteArraySliceView(this), chunkSize)

public fun ByteArray.chunksExactMut(chunkSize: Usize): ChunksExactMut<Byte> =
    ChunksExactMut(byteArraySliceView(this), chunkSize)

public fun ByteArray.windows(windowSize: Usize): Windows<Byte> =
    Windows(byteArraySliceView(this), windowSize)

public fun IntArray.chunks(chunkSize: Usize): Chunks<Int> =
    Chunks(intArraySliceView(this), chunkSize)

public fun IntArray.chunksMut(chunkSize: Usize): ChunksMut<Int> =
    ChunksMut(intArraySliceView(this), chunkSize)

public fun IntArray.chunksExact(chunkSize: Usize): ChunksExact<Int> =
    ChunksExact(intArraySliceView(this), chunkSize)

public fun IntArray.chunksExactMut(chunkSize: Usize): ChunksExactMut<Int> =
    ChunksExactMut(intArraySliceView(this), chunkSize)

public fun IntArray.windows(windowSize: Usize): Windows<Int> =
    Windows(intArraySliceView(this), windowSize)

/**
 * Zero-copy strided chunk iterator over a contiguous linear-memory [SliceRef].
 */
public open class SliceChunks<T> internal constructor(
    private val slice: SliceRef<T>,
    private val chunkSize: Usize,
) : Iterable<SliceRef<T>> {
    private var start: Usize = Usize.ZERO
    private var end: Usize = slice.len

    init {
        require(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
    }

    public open fun len(): Usize {
        val remaining = end - start
        if (remaining == Usize.ZERO) return Usize.ZERO
        return (remaining - Usize.ONE) / chunkSize + Usize.ONE
    }

    public open fun isEmpty(): Boolean = start >= end

    public open fun next(): SliceRef<T>? {
        if (start >= end) return null
        val remaining = end - start
        val step = minOf(chunkSize, remaining)
        val chunkEnd = start + step
        val chunk = slice.subslice(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): SliceRef<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkSize
        val size = if (rem != Usize.ZERO) rem else chunkSize
        val chunkStart = end - size
        val chunk = slice.subslice(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun iterator(): Iterator<SliceRef<T>> =
        object : Iterator<SliceRef<T>> {
            override fun hasNext(): Boolean = !this@SliceChunks.isEmpty()

            override fun next(): SliceRef<T> =
                this@SliceChunks.next() ?: throw NoSuchElementException("SliceChunks exhausted")
        }
}

/**
 * Zero-copy strided mutable chunk iterator over a contiguous linear-memory [SliceMut].
 */
public open class SliceChunksMut<T> internal constructor(
    private val slice: SliceMut<T>,
    private val chunkSize: Usize,
) : Iterable<SliceMut<T>> {
    private var start: Usize = Usize.ZERO
    private var end: Usize = slice.len

    init {
        require(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
    }

    public open fun len(): Usize {
        val remaining = end - start
        if (remaining == Usize.ZERO) return Usize.ZERO
        return (remaining - Usize.ONE) / chunkSize + Usize.ONE
    }

    public open fun isEmpty(): Boolean = start >= end

    public open fun next(): SliceMut<T>? {
        if (start >= end) return null
        val remaining = end - start
        val step = minOf(chunkSize, remaining)
        val chunkEnd = start + step
        val chunk = slice.subsliceMut(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): SliceMut<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkSize
        val size = if (rem != Usize.ZERO) rem else chunkSize
        val chunkStart = end - size
        val chunk = slice.subsliceMut(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun iterator(): Iterator<SliceMut<T>> =
        object : Iterator<SliceMut<T>> {
            override fun hasNext(): Boolean = !this@SliceChunksMut.isEmpty()

            override fun next(): SliceMut<T> =
                this@SliceChunksMut.next() ?: throw NoSuchElementException("SliceChunksMut exhausted")
        }
}

/**
 * Zero-copy strided exact-chunk iterator over a contiguous linear-memory [SliceRef].
 */
public open class SliceChunksExact<T> internal constructor(
    private val slice: SliceRef<T>,
    private val chunkSize: Usize,
) : Iterable<SliceRef<T>> {
    private val fullEnd: Usize
    private var start: Usize = Usize.ZERO
    private var end: Usize

    init {
        require(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
        fullEnd = (slice.len / chunkSize) * chunkSize
        end = fullEnd
    }

    public open fun len(): Usize = if (end <= start) Usize.ZERO else (end - start) / chunkSize

    public open fun isEmpty(): Boolean = start >= end

    public open fun remainder(): SliceRef<T> = slice.subslice(fullEnd, slice.len)

    public open fun next(): SliceRef<T>? {
        if (start >= end) return null
        val chunkEnd = start + chunkSize
        val chunk = slice.subslice(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): SliceRef<T>? {
        if (start >= end) return null
        val chunkStart = end - chunkSize
        val chunk = slice.subslice(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun iterator(): Iterator<SliceRef<T>> =
        object : Iterator<SliceRef<T>> {
            override fun hasNext(): Boolean = !this@SliceChunksExact.isEmpty()

            override fun next(): SliceRef<T> =
                this@SliceChunksExact.next() ?: throw NoSuchElementException("SliceChunksExact exhausted")
        }
}

/**
 * Zero-copy strided mutable exact-chunk iterator over a contiguous linear-memory [SliceMut].
 */
public open class SliceChunksExactMut<T> internal constructor(
    private val slice: SliceMut<T>,
    private val chunkSize: Usize,
) : Iterable<SliceMut<T>> {
    private val fullEnd: Usize
    private var start: Usize = Usize.ZERO
    private var end: Usize

    init {
        require(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
        fullEnd = (slice.len / chunkSize) * chunkSize
        end = fullEnd
    }

    public open fun len(): Usize = if (end <= start) Usize.ZERO else (end - start) / chunkSize

    public open fun isEmpty(): Boolean = start >= end

    public open fun remainder(): SliceRef<T> = slice.subslice(fullEnd, slice.len)

    public open fun intoRemainder(): SliceMut<T> = slice.subsliceMut(fullEnd, slice.len)

    public open fun next(): SliceMut<T>? {
        if (start >= end) return null
        val chunkEnd = start + chunkSize
        val chunk = slice.subsliceMut(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): SliceMut<T>? {
        if (start >= end) return null
        val chunkStart = end - chunkSize
        val chunk = slice.subsliceMut(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun iterator(): Iterator<SliceMut<T>> =
        object : Iterator<SliceMut<T>> {
            override fun hasNext(): Boolean = !this@SliceChunksExactMut.isEmpty()

            override fun next(): SliceMut<T> =
                this@SliceChunksExactMut.next() ?: throw NoSuchElementException("SliceChunksExactMut exhausted")
        }
}

/**
 * Zero-copy overlapping sliding window iterator over a contiguous linear-memory [SliceRef].
 */
public open class SliceWindows<T> internal constructor(
    private val slice: SliceRef<T>,
    private val windowSize: Usize,
) : Iterable<SliceRef<T>> {
    private var start: Usize = Usize.ZERO
    private var remaining: Usize

    init {
        require(windowSize > Usize.ZERO) { "window size must be non-zero" }
        remaining = if (slice.len < windowSize) Usize.ZERO else slice.len - windowSize + Usize.ONE
    }

    public open fun len(): Usize = remaining

    public open fun isEmpty(): Boolean = remaining == Usize.ZERO

    public open fun next(): SliceRef<T>? {
        if (remaining == Usize.ZERO) return null
        val window = slice.subslice(start, start + windowSize)
        start += Usize.ONE
        remaining -= Usize.ONE
        return window
    }

    public open fun nextBack(): SliceRef<T>? {
        if (remaining == Usize.ZERO) return null
        val backStart = start + remaining - Usize.ONE
        val window = slice.subslice(backStart, backStart + windowSize)
        remaining -= Usize.ONE
        return window
    }

    public override fun iterator(): Iterator<SliceRef<T>> =
        object : Iterator<SliceRef<T>> {
            override fun hasNext(): Boolean = !this@SliceWindows.isEmpty()

            override fun next(): SliceRef<T> =
                this@SliceWindows.next() ?: throw NoSuchElementException("SliceWindows exhausted")
        }
}

public fun <T> SliceRef<T>.chunks(chunkSize: Usize): SliceChunks<T> = SliceChunks(this, chunkSize)

public fun <T> SliceMut<T>.chunksMut(chunkSize: Usize): SliceChunksMut<T> = SliceChunksMut(this, chunkSize)

public fun <T> SliceRef<T>.chunksExact(chunkSize: Usize): SliceChunksExact<T> = SliceChunksExact(this, chunkSize)

public fun <T> SliceMut<T>.chunksExactMut(chunkSize: Usize): SliceChunksExactMut<T> = SliceChunksExactMut(this, chunkSize)

public fun <T> SliceRef<T>.windows(windowSize: Usize): SliceWindows<T> = SliceWindows(this, windowSize)

/**
 * An iterator over a slice in (non-overlapping) chunks (`chunkSize` elements at a time),
 * starting at the end of the slice.
 */
public open class RChunks<T> internal constructor(
    private val slice: List<T>,
    private val chunkSize: Usize,
    initialStart: Int = 0,
    initialEnd: Int = slice.size,
) : RustIterator<RChunks<T>, List<T>>,
    DoubleEndedIterator<RChunks<T>, List<T>>,
    ExactSizeIterator<RChunks<T>, List<T>>,
    Clone<RChunks<T>> {
    private val chunkCount: Int = chunkSize.toCount()
    private var start: Int = initialStart
    private var end: Int = initialEnd

    init {
        check(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
    }

    public override fun clone(): RChunks<T> = RChunks(slice, chunkSize, start, end)

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val exact = len()
        return Pair(exact, exact)
    }

    public override fun len(): Usize {
        val remaining = end - start
        return if (remaining <= 0) {
            Usize.ZERO
        } else {
            ((remaining.toLong() + chunkCount.toLong() - 1L) / chunkCount.toLong()).toUsize()
        }
    }

    public override fun isEmpty(): Boolean = start >= end

    public override fun next(): List<T>? {
        if (start >= end) return null
        val size = minOf(end - start, chunkCount)
        val chunkStart = end - size
        val chunk = slice.subList(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun nextBack(): List<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkCount
        val size = if (rem != 0) rem else chunkCount
        val chunkEnd = start + size
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public override fun iterator(): kotlin.collections.Iterator<List<T>> =
        object : kotlin.collections.Iterator<List<T>> {
            override fun hasNext(): Boolean = !this@RChunks.isEmpty()

            override fun next(): List<T> =
                this@RChunks.next() ?: throw NoSuchElementException("RChunks iterator exhausted")
        }
}

/**
 * An iterator over a mutable slice in (non-overlapping) write-through chunks
 * (`chunkSize` elements at a time), starting at the end of the slice.
 */
public open class RChunksMut<T> internal constructor(
    private val slice: MutableList<T>,
    chunkSize: Usize,
) : RustIterator<RChunksMut<T>, MutableList<T>>,
    DoubleEndedIterator<RChunksMut<T>, MutableList<T>>,
    ExactSizeIterator<RChunksMut<T>, MutableList<T>> {
    private val chunkCount: Int = chunkSize.toCount()
    private var start: Int = 0
    private var end: Int = slice.size

    init {
        check(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
    }

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val exact = len()
        return Pair(exact, exact)
    }

    public override fun len(): Usize {
        val remaining = end - start
        return if (remaining <= 0) {
            Usize.ZERO
        } else {
            ((remaining.toLong() + chunkCount.toLong() - 1L) / chunkCount.toLong()).toUsize()
        }
    }

    public override fun isEmpty(): Boolean = start >= end

    public override fun next(): MutableList<T>? {
        if (start >= end) return null
        val size = minOf(end - start, chunkCount)
        val chunkStart = end - size
        val chunk = slice.subList(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun nextBack(): MutableList<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkCount
        val size = if (rem != 0) rem else chunkCount
        val chunkEnd = start + size
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public override fun iterator(): kotlin.collections.Iterator<MutableList<T>> =
        object : kotlin.collections.Iterator<MutableList<T>> {
            override fun hasNext(): Boolean = !this@RChunksMut.isEmpty()

            override fun next(): MutableList<T> =
                this@RChunksMut.next() ?: throw NoSuchElementException("RChunksMut iterator exhausted")
        }
}

/**
 * An iterator over a slice in (non-overlapping) chunks of exactly `chunkSize` elements,
 * starting at the end of the slice, with any leading remainder accessible via [remainder].
 */
public open class RChunksExact<T> internal constructor(
    private val slice: List<T>,
    private val chunkSize: Usize,
    initialStart: Int? = null,
    initialEnd: Int = slice.size,
) : RustIterator<RChunksExact<T>, List<T>>,
    DoubleEndedIterator<RChunksExact<T>, List<T>>,
    ExactSizeIterator<RChunksExact<T>, List<T>>,
    Clone<RChunksExact<T>> {
    private val chunkCount: Int = chunkSize.toCount()
    private val remEnd: Int
    private var start: Int
    private var end: Int = initialEnd

    init {
        check(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
        remEnd = slice.size % chunkCount
        start = initialStart ?: remEnd
    }

    public override fun clone(): RChunksExact<T> = RChunksExact(slice, chunkSize, start, end)

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val exact = len()
        return Pair(exact, exact)
    }

    public override fun len(): Usize =
        if (end <= start) Usize.ZERO else ((end - start) / chunkCount).toUsize()

    public override fun isEmpty(): Boolean = start >= end

    public open fun remainder(): List<T> = slice.subList(0, remEnd)

    public override fun next(): List<T>? {
        if (start >= end) return null
        val chunkStart = end - chunkCount
        val chunk = slice.subList(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun nextBack(): List<T>? {
        if (start >= end) return null
        val chunkEnd = start + chunkCount
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public override fun iterator(): kotlin.collections.Iterator<List<T>> =
        object : kotlin.collections.Iterator<List<T>> {
            override fun hasNext(): Boolean = !this@RChunksExact.isEmpty()

            override fun next(): List<T> =
                this@RChunksExact.next() ?: throw NoSuchElementException("RChunksExact iterator exhausted")
        }
}

/**
 * An iterator over a mutable slice in (non-overlapping) write-through chunks of exactly
 * `chunkSize` elements, starting at the end of the slice, with any leading remainder
 * accessible via [remainder] / [intoRemainder].
 */
public open class RChunksExactMut<T> internal constructor(
    private val slice: MutableList<T>,
    chunkSize: Usize,
) : RustIterator<RChunksExactMut<T>, MutableList<T>>,
    DoubleEndedIterator<RChunksExactMut<T>, MutableList<T>>,
    ExactSizeIterator<RChunksExactMut<T>, MutableList<T>> {
    private val chunkCount: Int = chunkSize.toCount()
    private val remEnd: Int
    private var start: Int
    private var end: Int = slice.size

    init {
        check(chunkSize > Usize.ZERO) { "chunk size must be non-zero" }
        remEnd = slice.size % chunkCount
        start = remEnd
    }

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val exact = len()
        return Pair(exact, exact)
    }

    public override fun len(): Usize =
        if (end <= start) Usize.ZERO else ((end - start) / chunkCount).toUsize()

    public override fun isEmpty(): Boolean = start >= end

    public open fun remainder(): List<T> = slice.subList(0, remEnd)

    public open fun intoRemainder(): MutableList<T> = slice.subList(0, remEnd)

    public override fun next(): MutableList<T>? {
        if (start >= end) return null
        val chunkStart = end - chunkCount
        val chunk = slice.subList(chunkStart, end)
        end = chunkStart
        return chunk
    }

    public override fun nextBack(): MutableList<T>? {
        if (start >= end) return null
        val chunkEnd = start + chunkCount
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public override fun iterator(): kotlin.collections.Iterator<MutableList<T>> =
        object : kotlin.collections.Iterator<MutableList<T>> {
            override fun hasNext(): Boolean = !this@RChunksExactMut.isEmpty()

            override fun next(): MutableList<T> =
                this@RChunksExactMut.next() ?: throw NoSuchElementException("RChunksExactMut exhausted")
        }
}

public fun <T> List<T>.rchunks(chunkSize: Usize): RChunks<T> = RChunks(this, chunkSize)

public fun <T> MutableList<T>.rchunksMut(chunkSize: Usize): RChunksMut<T> = RChunksMut(this, chunkSize)

public fun <T> List<T>.rchunksExact(chunkSize: Usize): RChunksExact<T> = RChunksExact(this, chunkSize)

public fun <T> MutableList<T>.rchunksExactMut(chunkSize: Usize): RChunksExactMut<T> = RChunksExactMut(this, chunkSize)

public fun UByteArray.rchunks(chunkSize: Usize): RChunks<UByte> = RChunks(ubyteArraySliceView(this), chunkSize)

public fun UByteArray.rchunksExact(chunkSize: Usize): RChunksExact<UByte> = RChunksExact(ubyteArraySliceView(this), chunkSize)

public fun ByteArray.rchunks(chunkSize: Usize): RChunks<Byte> = RChunks(byteArraySliceView(this), chunkSize)

public fun ByteArray.rchunksExact(chunkSize: Usize): RChunksExact<Byte> = RChunksExact(byteArraySliceView(this), chunkSize)

public fun UShortArray.rchunks(chunkSize: Usize): RChunks<UShort> = RChunks(arraySliceView(size, ::get, { i, v -> set(i, v).let { this[i] } }), chunkSize)

public fun UShortArray.rchunksExact(chunkSize: Usize): RChunksExact<UShort> = RChunksExact(arraySliceView(size, ::get, { i, v -> set(i, v).let { this[i] } }), chunkSize)

public fun UIntArray.rchunks(chunkSize: Usize): RChunks<UInt> = RChunks(uintArraySliceView(this), chunkSize)

public fun UIntArray.rchunksExact(chunkSize: Usize): RChunksExact<UInt> = RChunksExact(uintArraySliceView(this), chunkSize)

public fun IntArray.rchunks(chunkSize: Usize): RChunks<Int> = RChunks(intArraySliceView(this), chunkSize)

public fun IntArray.rchunksExact(chunkSize: Usize): RChunksExact<Int> = RChunksExact(intArraySliceView(this), chunkSize)

public fun ULongArray.rchunks(chunkSize: Usize): RChunks<ULong> = RChunks(arraySliceView(size, ::get, { i, v -> set(i, v).let { this[i] } }), chunkSize)

public fun ULongArray.rchunksExact(chunkSize: Usize): RChunksExact<ULong> = RChunksExact(arraySliceView(size, ::get, { i, v -> set(i, v).let { this[i] } }), chunkSize)

public fun LongArray.rchunks(chunkSize: Usize): RChunks<Long> = RChunks(arraySliceView(size, ::get, { i, v -> set(i, v).let { this[i] } }), chunkSize)

public fun LongArray.rchunksExact(chunkSize: Usize): RChunksExact<Long> = RChunksExact(arraySliceView(size, ::get, { i, v -> set(i, v).let { this[i] } }), chunkSize)
