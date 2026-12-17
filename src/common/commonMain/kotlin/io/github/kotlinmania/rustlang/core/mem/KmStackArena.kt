// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.mem

import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemset
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.MutRef
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.toUsize

internal data class KmStackOverflowBlock(
    val addr: Long,
    val sizeBytes: Long,
    val alignBytes: Long,
)

/**
 * Deterministic LIFO stack frame backed by a native/linear memory slab.
 */
public class KmStackFrame internal constructor(
    internal val arena: KmStackArena,
    internal val savedTop: Long,
    internal val savedOverflowCount: Int,
) {
    public fun allocRaw(
        sizeBytes: Long,
        alignBytes: Long = 1L,
    ): MutPtr = arena.allocRaw(sizeBytes, alignBytes)

    public fun <T> alloc(
        layout: TypeLayout<T>,
        value: T,
    ): MutRef<T> {
        val ptr = allocRaw(layout.sizeBytes, maxOf(1L, layout.alignBytes))
        layout.writeNative(ptr.rawAddress, value)
        return MutRef(ptr.rawAddress, layout)
    }

    public fun <T> allocUninit(layout: TypeLayout<T>): MutPtr =
        allocRaw(layout.sizeBytes, maxOf(1L, layout.alignBytes))

    public fun allocStruct(layout: StructLayout): MutPtr =
        allocRaw(layout.sizeBytes, maxOf(1L, layout.alignBytes))

    public fun allocStructZeroed(layout: StructLayout): MutPtr {
        val ptr = allocRaw(layout.sizeBytes, maxOf(1L, layout.alignBytes))
        if (layout.sizeBytes > 0L) {
            kmNeonMemset(ptr.rawAddress, 0u, layout.sizeBytes)
        }
        return ptr
    }

    public fun <T> allocSlice(
        layout: TypeLayout<T>,
        count: Int,
        init: (Int) -> T,
    ): SliceMut<T> {
        require(count >= 0) { "allocSlice count must be >= 0, got $count" }
        val totalBytes = count.toLong() * layout.strideBytes
        val ptr = allocRaw(totalBytes, maxOf(1L, layout.alignBytes))
        val stride = layout.strideBytes
        for (i in 0 until count) {
            layout.writeNative(ptr.rawAddress + i.toLong() * stride, init(i))
        }
        return SliceMut(ptr.rawAddress, count.toUsize(), layout)
    }

    public fun allocBytes(bytes: ByteArray): SliceMut<UByte> {
        val ptr = allocRaw(bytes.size.toLong(), 1L)
        for (i in bytes.indices) {
            kmStoreU8(ptr.rawAddress + i.toLong(), bytes[i].toUByte())
        }
        return SliceMut(ptr.rawAddress, bytes.size.toUsize(), PrimitiveLayouts.U8)
    }

    public fun allocMutPtr(value: Any?): MutPtr = stackMutPtrFromRustCast(this, value)

    public fun allocPtr(value: Any?): ConstPtr = allocMutPtr(value).asConstPtr()
}

/**
 * Native bump-pointer stack arena with deterministic LIFO frame pop and overflow cleanup.
 */
public class KmStackArena(
    public val capacityBytes: Long = DEFAULT_CAPACITY_BYTES,
) {
    init {
        require(capacityBytes >= 64L) { "KmStackArena capacityBytes must be >= 64, got $capacityBytes" }
    }

    private var slabBase: Long = 0L
    private var topOffset: Long = 0L
    private val overflowBlocks: MutableList<KmStackOverflowBlock> = mutableListOf()

    private fun ensureSlab(): Long {
        if (slabBase == 0L) {
            slabBase = kmAlloc(capacityBytes, SLAB_ALIGNMENT)
            topOffset = 0L
        }
        return slabBase
    }

    internal fun allocRaw(
        sizeBytes: Long,
        alignBytes: Long,
    ): MutPtr {
        require(sizeBytes >= 0L) { "allocRaw sizeBytes must be >= 0, got $sizeBytes" }
        require(alignBytes >= 1L && (alignBytes and (alignBytes - 1L)) == 0L) {
            "allocRaw alignBytes must be a power of two >= 1, got $alignBytes"
        }
        val base = ensureSlab()
        val currentAddr = base + topOffset
        val alignedAddr = alignUpBytes(currentAddr, alignBytes)
        val newTop = (alignedAddr - base) + sizeBytes
        if (newTop <= capacityBytes) {
            topOffset = newTop
            return MutPtr(alignedAddr)
        }
        val allocSize = maxOf(1L, sizeBytes)
        val overflowAddr = kmAlloc(allocSize, alignBytes)
        overflowBlocks.add(KmStackOverflowBlock(overflowAddr, allocSize, alignBytes))
        return MutPtr(overflowAddr)
    }

    @PublishedApi
    internal fun pushFrame(): KmStackFrame = KmStackFrame(this, topOffset, overflowBlocks.size)

    @PublishedApi
    internal fun popFrame(frame: KmStackFrame) {
        topOffset = frame.savedTop
        while (overflowBlocks.size > frame.savedOverflowCount) {
            val block = overflowBlocks.removeAt(overflowBlocks.lastIndex)
            kmDealloc(block.addr, block.sizeBytes, block.alignBytes)
        }
    }

    public inline fun <R> frame(block: (KmStackFrame) -> R): R {
        val frame = pushFrame()
        return try {
            block(frame)
        } finally {
            popFrame(frame)
        }
    }

    public fun usedBytes(): Long = topOffset

    public fun reset() {
        topOffset = 0L
        while (overflowBlocks.isNotEmpty()) {
            val block = overflowBlocks.removeAt(overflowBlocks.lastIndex)
            kmDealloc(block.addr, block.sizeBytes, block.alignBytes)
        }
    }

    public fun close() {
        reset()
        if (slabBase != 0L) {
            kmDealloc(slabBase, capacityBytes, SLAB_ALIGNMENT)
            slabBase = 0L
        }
    }

    public companion object {
        public const val DEFAULT_CAPACITY_BYTES: Long = 1048576L
        private const val SLAB_ALIGNMENT: Long = 64L

        private val defaultArena: KmStackArena = KmStackArena(DEFAULT_CAPACITY_BYTES)

        public fun default(): KmStackArena = defaultArena
    }
}

public inline fun <R> withStackFrame(block: (KmStackFrame) -> R): R =
    KmStackArena.default().frame(block)
