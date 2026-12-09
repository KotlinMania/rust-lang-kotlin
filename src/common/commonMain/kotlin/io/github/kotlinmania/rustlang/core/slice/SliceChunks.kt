// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.slice

import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef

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
            get() = vec.len()

        override fun get(index: Int): T {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            return vec[index]
        }

        override fun set(
            index: Int,
            element: T,
        ): T {
            check(index in 0 until size) { "index $index out of bounds for length $size" }
            return vec.set(index, element)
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
    private val chunkSize: Int,
) : Iterable<List<T>> {
    private var start: Int = 0
    private var end: Int = slice.size

    init {
        check(chunkSize > 0) { "chunk size must be non-zero" }
    }

    public open fun len(): Int {
        val remaining = end - start
        return if (remaining <= 0) 0 else (remaining + chunkSize - 1) / chunkSize
    }

    public open fun isEmpty(): Boolean = start >= end

    public open fun next(): List<T>? {
        if (start >= end) return null
        val chunkEnd = minOf(start + chunkSize, end)
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): List<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkSize
        val size = if (rem != 0) rem else chunkSize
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
    private val chunkSize: Int,
) : Iterable<MutableList<T>> {
    private var start: Int = 0
    private var end: Int = slice.size

    init {
        check(chunkSize > 0) { "chunk size must be non-zero" }
    }

    public open fun len(): Int {
        val remaining = end - start
        return if (remaining <= 0) 0 else (remaining + chunkSize - 1) / chunkSize
    }

    public open fun isEmpty(): Boolean = start >= end

    public open fun next(): MutableList<T>? {
        if (start >= end) return null
        val chunkEnd = minOf(start + chunkSize, end)
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): MutableList<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkSize
        val size = if (rem != 0) rem else chunkSize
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
    private val chunkSize: Int,
) : Iterable<List<T>> {
    private val fullEnd: Int
    private var start: Int = 0
    private var end: Int

    init {
        check(chunkSize > 0) { "chunk size must be non-zero" }
        fullEnd = (slice.size / chunkSize) * chunkSize
        end = fullEnd
    }

    public open fun len(): Int = if (end <= start) 0 else (end - start) / chunkSize

    public open fun isEmpty(): Boolean = start >= end

    public open fun remainder(): List<T> = slice.subList(fullEnd, slice.size)

    public open fun next(): List<T>? {
        if (start >= end) return null
        val chunkEnd = start + chunkSize
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): List<T>? {
        if (start >= end) return null
        val chunkStart = end - chunkSize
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
    private val chunkSize: Int,
) : Iterable<MutableList<T>> {
    private val fullEnd: Int
    private var start: Int = 0
    private var end: Int

    init {
        check(chunkSize > 0) { "chunk size must be non-zero" }
        fullEnd = (slice.size / chunkSize) * chunkSize
        end = fullEnd
    }

    public open fun len(): Int = if (end <= start) 0 else (end - start) / chunkSize

    public open fun isEmpty(): Boolean = start >= end

    public open fun remainder(): List<T> = slice.subList(fullEnd, slice.size)

    public open fun intoRemainder(): MutableList<T> = slice.subList(fullEnd, slice.size)

    public open fun next(): MutableList<T>? {
        if (start >= end) return null
        val chunkEnd = start + chunkSize
        val chunk = slice.subList(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): MutableList<T>? {
        if (start >= end) return null
        val chunkStart = end - chunkSize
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

public fun <T> List<T>.chunks(chunkSize: Int): Chunks<T> = Chunks(this, chunkSize)

public fun <T> List<T>.chunksMut(chunkSize: Int): ChunksMut<T> = ChunksMut(asMutableBackingList(this), chunkSize)

public fun <T> List<T>.chunksExact(chunkSize: Int): ChunksExact<T> = ChunksExact(this, chunkSize)

public fun <T> List<T>.chunksExactMut(chunkSize: Int): ChunksExactMut<T> =
    ChunksExactMut(asMutableBackingList(this), chunkSize)

public fun <T, A : Allocator> Vec<T, A>.chunks(chunkSize: Int): Chunks<T> =
    Chunks(vecSliceView(this), chunkSize)

public fun <T, A : Allocator> Vec<T, A>.chunksMut(chunkSize: Int): ChunksMut<T> =
    ChunksMut(vecSliceView(this), chunkSize)

public fun <T, A : Allocator> Vec<T, A>.chunksExact(chunkSize: Int): ChunksExact<T> =
    ChunksExact(vecSliceView(this), chunkSize)

public fun <T, A : Allocator> Vec<T, A>.chunksExactMut(chunkSize: Int): ChunksExactMut<T> =
    ChunksExactMut(vecSliceView(this), chunkSize)

public fun UByteArray.chunks(chunkSize: Int): Chunks<UByte> =
    Chunks(ubyteArraySliceView(this), chunkSize)

public fun UByteArray.chunksMut(chunkSize: Int): ChunksMut<UByte> =
    ChunksMut(ubyteArraySliceView(this), chunkSize)

public fun UByteArray.chunksExact(chunkSize: Int): ChunksExact<UByte> =
    ChunksExact(ubyteArraySliceView(this), chunkSize)

public fun UByteArray.chunksExactMut(chunkSize: Int): ChunksExactMut<UByte> =
    ChunksExactMut(ubyteArraySliceView(this), chunkSize)

public fun UIntArray.chunks(chunkSize: Int): Chunks<UInt> =
    Chunks(uintArraySliceView(this), chunkSize)

public fun UIntArray.chunksMut(chunkSize: Int): ChunksMut<UInt> =
    ChunksMut(uintArraySliceView(this), chunkSize)

public fun UIntArray.chunksExact(chunkSize: Int): ChunksExact<UInt> =
    ChunksExact(uintArraySliceView(this), chunkSize)

public fun UIntArray.chunksExactMut(chunkSize: Int): ChunksExactMut<UInt> =
    ChunksExactMut(uintArraySliceView(this), chunkSize)

public fun ByteArray.chunks(chunkSize: Int): Chunks<Byte> =
    Chunks(byteArraySliceView(this), chunkSize)

public fun ByteArray.chunksMut(chunkSize: Int): ChunksMut<Byte> =
    ChunksMut(byteArraySliceView(this), chunkSize)

public fun ByteArray.chunksExact(chunkSize: Int): ChunksExact<Byte> =
    ChunksExact(byteArraySliceView(this), chunkSize)

public fun ByteArray.chunksExactMut(chunkSize: Int): ChunksExactMut<Byte> =
    ChunksExactMut(byteArraySliceView(this), chunkSize)

public fun IntArray.chunks(chunkSize: Int): Chunks<Int> =
    Chunks(intArraySliceView(this), chunkSize)

public fun IntArray.chunksMut(chunkSize: Int): ChunksMut<Int> =
    ChunksMut(intArraySliceView(this), chunkSize)

public fun IntArray.chunksExact(chunkSize: Int): ChunksExact<Int> =
    ChunksExact(intArraySliceView(this), chunkSize)

public fun IntArray.chunksExactMut(chunkSize: Int): ChunksExactMut<Int> =
    ChunksExactMut(intArraySliceView(this), chunkSize)

/**
 * Zero-copy strided chunk iterator over a contiguous linear-memory [SliceRef].
 */
public open class SliceChunks<T> internal constructor(
    private val slice: SliceRef<T>,
    private val chunkSize: Int,
) : Iterable<SliceRef<T>> {
    private var start: Int = 0
    private var end: Int = slice.len

    init {
        require(chunkSize > 0) { "chunk size must be non-zero" }
    }

    public open fun len(): Int {
        val remaining = end - start
        return if (remaining <= 0) 0 else (remaining + chunkSize - 1) / chunkSize
    }

    public open fun isEmpty(): Boolean = start >= end

    public open fun next(): SliceRef<T>? {
        if (start >= end) return null
        val chunkEnd = minOf(start + chunkSize, end)
        val chunk = slice.subslice(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): SliceRef<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkSize
        val size = if (rem != 0) rem else chunkSize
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
    private val chunkSize: Int,
) : Iterable<SliceMut<T>> {
    private var start: Int = 0
    private var end: Int = slice.len

    init {
        require(chunkSize > 0) { "chunk size must be non-zero" }
    }

    public open fun len(): Int {
        val remaining = end - start
        return if (remaining <= 0) 0 else (remaining + chunkSize - 1) / chunkSize
    }

    public open fun isEmpty(): Boolean = start >= end

    public open fun next(): SliceMut<T>? {
        if (start >= end) return null
        val chunkEnd = minOf(start + chunkSize, end)
        val chunk = slice.subsliceMut(start, chunkEnd)
        start = chunkEnd
        return chunk
    }

    public open fun nextBack(): SliceMut<T>? {
        if (start >= end) return null
        val remaining = end - start
        val rem = remaining % chunkSize
        val size = if (rem != 0) rem else chunkSize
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
    private val chunkSize: Int,
) : Iterable<SliceRef<T>> {
    private val fullEnd: Int
    private var start: Int = 0
    private var end: Int

    init {
        require(chunkSize > 0) { "chunk size must be non-zero" }
        fullEnd = (slice.len / chunkSize) * chunkSize
        end = fullEnd
    }

    public open fun len(): Int = if (end <= start) 0 else (end - start) / chunkSize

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
    private val chunkSize: Int,
) : Iterable<SliceMut<T>> {
    private val fullEnd: Int
    private var start: Int = 0
    private var end: Int

    init {
        require(chunkSize > 0) { "chunk size must be non-zero" }
        fullEnd = (slice.len / chunkSize) * chunkSize
        end = fullEnd
    }

    public open fun len(): Int = if (end <= start) 0 else (end - start) / chunkSize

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
    private val windowSize: Int,
) : Iterable<SliceRef<T>> {
    private var start: Int = 0
    private var lastStart: Int

    init {
        require(windowSize > 0) { "window size must be non-zero" }
        lastStart = slice.len - windowSize
    }

    public open fun len(): Int = if (start > lastStart) 0 else (lastStart - start + 1)

    public open fun isEmpty(): Boolean = start > lastStart

    public open fun next(): SliceRef<T>? {
        if (start > lastStart) return null
        val window = slice.subslice(start, start + windowSize)
        start += 1
        return window
    }

    public open fun nextBack(): SliceRef<T>? {
        if (start > lastStart) return null
        val window = slice.subslice(lastStart, lastStart + windowSize)
        lastStart -= 1
        return window
    }

    public override fun iterator(): Iterator<SliceRef<T>> =
        object : Iterator<SliceRef<T>> {
            override fun hasNext(): Boolean = !this@SliceWindows.isEmpty()

            override fun next(): SliceRef<T> =
                this@SliceWindows.next() ?: throw NoSuchElementException("SliceWindows exhausted")
        }
}

public fun <T> SliceRef<T>.chunks(chunkSize: Int): SliceChunks<T> = SliceChunks(this, chunkSize)

public fun <T> SliceMut<T>.chunksMut(chunkSize: Int): SliceChunksMut<T> = SliceChunksMut(this, chunkSize)

public fun <T> SliceRef<T>.chunksExact(chunkSize: Int): SliceChunksExact<T> = SliceChunksExact(this, chunkSize)

public fun <T> SliceMut<T>.chunksExactMut(chunkSize: Int): SliceChunksExactMut<T> = SliceChunksExactMut(this, chunkSize)

public fun <T> SliceRef<T>.windows(windowSize: Int): SliceWindows<T> = SliceWindows(this, windowSize)
