// rust-kotlin: manual
@file:OptIn(UnsafeWasmMemoryApi::class)

package io.github.kotlinmania.rustlang.core.intrinsics

import kotlin.wasm.unsafe.Pointer
import kotlin.wasm.unsafe.UnsafeWasmMemoryApi
import kotlin.wasm.unsafe.withScopedMemoryAllocator

/**
 * WebAssembly linear-memory (`memory 0`) allocator and memory operations for `wasmWasiMain`.
 *
 * Unlike [KmLinearMemoryArena] (which stores bytes in a WasmGC-managed `LongArray` invisible to
 * `@WasmImport` host calls), every address returned by [alloc] / [allocZeroed] / [realloc] is a
 * real byte offset in WebAssembly linear memory (`[HEAP_BASE_BYTES, capacityBytes)`). Host imports
 * and WASI syscalls can read and write those addresses directly.
 *
 * The lower `[0, HEAP_BASE_BYTES)` region (4 MiB) is reserved for Kotlin/Wasm stdlib's
 * `withScopedMemoryAllocator`, which begins each top-level scope at offset `0`.
 */
internal object KmWasmWasiLinearMemory {
    private const val WASM_PAGE_BYTES: Int = 65_536
    private const val HEAP_BASE_BYTES: Int = 4 * 1024 * 1024
    private const val INITIAL_CAPACITY_BYTES: Int = 8 * 1024 * 1024
    private const val MAX_LINEAR_CAPACITY_BYTES: Int = Int.MAX_VALUE - WASM_PAGE_BYTES
    private const val SWAR_LO_ONES: Long = 0x0101_0101_0101_0101L
    private const val SWAR_HI_BITS: Long = -0x7F7F_7F7F_7F7F_7F80L

    private var capacityBytes: Int = 0
    private var bumpOffset: Int = HEAP_BASE_BYTES
    private val allocBucketSizes: MutableMap<Long, Int> = hashMapOf()
    private val freeLists: MutableMap<Int, ArrayDeque<Long>> = hashMapOf()

    private fun ensureCapacity(requiredEnd: Long) {
        if (requiredEnd <= capacityBytes.toLong()) return
        check(requiredEnd <= MAX_LINEAR_CAPACITY_BYTES.toLong()) {
            "WasmWasi linear memory exhausted (requested end=$requiredEnd)"
        }
        var newCap = if (capacityBytes == 0) INITIAL_CAPACITY_BYTES.toLong() else capacityBytes.toLong()
        while (newCap < requiredEnd) {
            val doubled = newCap shl 1
            newCap =
                if (doubled > MAX_LINEAR_CAPACITY_BYTES.toLong()) {
                    ((requiredEnd + WASM_PAGE_BYTES.toLong() - 1L) / WASM_PAGE_BYTES.toLong()) * WASM_PAGE_BYTES.toLong()
                } else {
                    doubled
                }
        }
        val targetBytes = minOf(newCap, MAX_LINEAR_CAPACITY_BYTES.toLong()).toInt()
        withScopedMemoryAllocator { allocator ->
            val scopeStart = allocator.allocate(0).address.toInt()
            val delta = targetBytes - scopeStart
            if (delta > 0) {
                allocator.allocate(delta)
            }
        }
        capacityBytes = targetBytes
    }

    private fun roundUpBucket(size: Long, align: Long): Int {
        val minReq = maxOf(1L, maxOf(size, align)).coerceAtMost(Int.MAX_VALUE.toLong() / 2L).toInt()
        var bucket = 8
        while (bucket < minReq) {
            bucket = bucket shl 1
        }
        return bucket
    }

    private fun isAlignedTo(addr: Long, align: Int): Boolean {
        if (align <= 1) return true
        val mask = align.toLong() - 1L
        return if ((align and (align - 1)) == 0) {
            (addr and mask) == 0L
        } else {
            (addr % align.toLong()) == 0L
        }
    }

    fun alloc(size: Long, align: Long): Long {
        val bucket = roundUpBucket(size, align)
        val alignInt = maxOf(1L, align).toInt()
        val freeQueue = freeLists[bucket]
        if (freeQueue != null && freeQueue.isNotEmpty()) {
            val top = freeQueue.last()
            if (isAlignedTo(top, alignInt)) {
                freeQueue.removeLast()
                allocBucketSizes[top] = bucket
                return top
            }
            val matchIdx = freeQueue.indexOfLast { candidate -> isAlignedTo(candidate, alignInt) }
            if (matchIdx >= 0) {
                val reused = freeQueue.removeAt(matchIdx)
                allocBucketSizes[reused] = bucket
                return reused
            }
        }
        val effectiveAlign =
            if ((alignInt and (alignInt - 1)) == 0) {
                maxOf(alignInt, minOf(bucket, 64))
            } else {
                alignInt
            }
        val alignLong = effectiveAlign.toLong()
        val mask = alignLong - 1L
        val currentBump = bumpOffset.toLong()
        val alignedStart =
            if ((alignLong and mask) == 0L) {
                (currentBump + mask) and mask.inv()
            } else {
                ((currentBump + alignLong - 1L) / alignLong) * alignLong
            }
        val end = alignedStart + bucket.toLong()
        ensureCapacity(end)
        bumpOffset = end.toInt()
        allocBucketSizes[alignedStart] = bucket
        return alignedStart
    }

    fun allocZeroed(size: Long, align: Long): Long {
        val addr = alloc(size, align)
        if (size > 0L) {
            writeBytes(addr, 0u, size)
        }
        return addr
    }

    fun realloc(ptr: Long, oldSize: Long, align: Long, newSize: Long): Long {
        if (ptr == 0L) return alloc(newSize, align)
        val existingBucket = allocBucketSizes[ptr]
        val reqNew = maxOf(1L, newSize).toInt()
        val alignInt = maxOf(1L, align).toInt()
        if (existingBucket != null && reqNew <= existingBucket && isAlignedTo(ptr, alignInt)) {
            return ptr
        }
        val fresh = alloc(newSize, align)
        val copyLen = minOf(maxOf(0L, oldSize), maxOf(0L, newSize))
        if (copyLen > 0L) {
            copyNonoverlapping(fresh, ptr, copyLen)
        }
        dealloc(ptr, oldSize, align)
        return fresh
    }

    fun dealloc(ptr: Long, size: Long, align: Long) {
        if (ptr < HEAP_BASE_BYTES.toLong()) return
        val bucket = allocBucketSizes.remove(ptr) ?: roundUpBucket(size, align)
        freeLists.getOrPut(bucket) { ArrayDeque() }.addLast(ptr)
    }

    fun loadU8(addr: Long): UByte = Pointer(addr.toUInt()).loadByte().toUByte()

    fun loadU16(addr: Long): UShort = Pointer(addr.toUInt()).loadShort().toUShort()

    fun loadU32(addr: Long): UInt = Pointer(addr.toUInt()).loadInt().toUInt()

    fun loadU64(addr: Long): ULong = Pointer(addr.toUInt()).loadLong().toULong()

    fun loadF32(addr: Long): Float = Float.fromBits(Pointer(addr.toUInt()).loadInt())

    fun loadF64(addr: Long): Double = Double.fromBits(Pointer(addr.toUInt()).loadLong())

    fun storeU8(addr: Long, value: UByte) {
        Pointer(addr.toUInt()).storeByte(value.toByte())
    }

    fun storeU16(addr: Long, value: UShort) {
        Pointer(addr.toUInt()).storeShort(value.toShort())
    }

    fun storeU32(addr: Long, value: UInt) {
        Pointer(addr.toUInt()).storeInt(value.toInt())
    }

    fun storeU64(addr: Long, value: ULong) {
        Pointer(addr.toUInt()).storeLong(value.toLong())
    }

    fun storeF32(addr: Long, value: Float) {
        Pointer(addr.toUInt()).storeInt(value.toRawBits())
    }

    fun storeF64(addr: Long, value: Double) {
        Pointer(addr.toUInt()).storeLong(value.toRawBits())
    }

    fun copyNonoverlapping(dst: Long, src: Long, bytes: Long) {
        if (bytes <= 0L || dst == src) return
        var d = dst
        var s = src
        var rem = bytes
        while (rem >= 8L) {
            Pointer(d.toUInt()).storeLong(Pointer(s.toUInt()).loadLong())
            d += 8L
            s += 8L
            rem -= 8L
        }
        while (rem > 0L) {
            Pointer(d.toUInt()).storeByte(Pointer(s.toUInt()).loadByte())
            d += 1L
            s += 1L
            rem -= 1L
        }
    }

    fun copy(dst: Long, src: Long, bytes: Long) {
        if (bytes <= 0L || dst == src) return
        if (dst < src || dst >= src + bytes) {
            copyNonoverlapping(dst, src, bytes)
            return
        }
        var d = dst + bytes
        var s = src + bytes
        var rem = bytes
        while (rem >= 8L) {
            d -= 8L
            s -= 8L
            Pointer(d.toUInt()).storeLong(Pointer(s.toUInt()).loadLong())
            rem -= 8L
        }
        while (rem > 0L) {
            d -= 1L
            s -= 1L
            Pointer(d.toUInt()).storeByte(Pointer(s.toUInt()).loadByte())
            rem -= 1L
        }
    }

    fun writeBytes(dst: Long, value: UByte, bytes: Long) {
        if (bytes <= 0L) return
        var pos = dst
        var rem = bytes
        val wordVal = (value.toLong() and 0xFFL) * SWAR_LO_ONES
        while (rem >= 8L) {
            Pointer(pos.toUInt()).storeLong(wordVal)
            pos += 8L
            rem -= 8L
        }
        val b = value.toByte()
        while (rem > 0L) {
            Pointer(pos.toUInt()).storeByte(b)
            pos += 1L
            rem -= 1L
        }
    }

    fun compareBytes(left: Long, right: Long, bytes: Long): Int {
        if (bytes <= 0L || left == right) return 0
        var l = left
        var r = right
        var rem = bytes
        while (rem >= 8L) {
            val lw = loadU64(l)
            val rw = loadU64(r)
            if (lw != rw) {
                val diffByte = (lw xor rw).countTrailingZeroBits() ushr 3
                val shift = diffByte shl 3
                val lb = ((lw shr shift) and 0xFFuL).toInt()
                val rb = ((rw shr shift) and 0xFFuL).toInt()
                return lb - rb
            }
            l += 8L
            r += 8L
            rem -= 8L
        }
        while (rem > 0L) {
            val lb = loadU8(l).toInt()
            val rb = loadU8(r).toInt()
            if (lb != rb) return lb - rb
            l += 1L
            r += 1L
            rem -= 1L
        }
        return 0
    }

    fun neonMemchr(ptr: Long, needle: UByte, bytes: Long): Long {
        if (bytes <= 0L) return -1L
        val pattern = (needle.toLong() and 0xFFL) * SWAR_LO_ONES
        var pos = ptr
        var rem = bytes
        while (rem >= 8L) {
            val x = Pointer(pos.toUInt()).loadLong() xor pattern
            val matchMask = (x - SWAR_LO_ONES) and x.inv() and SWAR_HI_BITS
            if (matchMask != 0L) {
                return (pos - ptr) + (matchMask.countTrailingZeroBits() ushr 3).toLong()
            }
            pos += 8L
            rem -= 8L
        }
        while (rem > 0L) {
            if (loadU8(pos) == needle) return pos - ptr
            pos += 1L
            rem -= 1L
        }
        return -1L
    }

    fun neonIsAscii(ptr: Long, bytes: Long): Boolean {
        if (bytes <= 0L) return true
        var pos = ptr
        var rem = bytes
        val hiMask = SWAR_HI_BITS.toULong()
        while (rem >= 8L) {
            if ((loadU64(pos) and hiMask) != 0uL) return false
            pos += 8L
            rem -= 8L
        }
        while (rem > 0L) {
            if ((loadU8(pos).toInt() and 0x80) != 0) return false
            pos += 1L
            rem -= 1L
        }
        return true
    }

    fun neonLoad128(addr: Long): KmVec128 = KmVec128(loadU64(addr), loadU64(addr + 8L))

    fun neonStore128(addr: Long, lo: ULong, hi: ULong) {
        storeU64(addr, lo)
        storeU64(addr + 8L, hi)
    }

    fun atomicXchgU8(addr: Long, value: UByte): UByte {
        val prev = loadU8(addr)
        storeU8(addr, value)
        return prev
    }

    fun atomicXchgU16(addr: Long, value: UShort): UShort {
        val prev = loadU16(addr)
        storeU16(addr, value)
        return prev
    }

    fun atomicXchgU32(addr: Long, value: UInt): UInt {
        val prev = loadU32(addr)
        storeU32(addr, value)
        return prev
    }

    fun atomicXchgU64(addr: Long, value: ULong): ULong {
        val prev = loadU64(addr)
        storeU64(addr, value)
        return prev
    }

    fun atomicCxchgU8(addr: Long, expected: UByte, desired: UByte): AtomicCxchgU8Outcome {
        val cur = loadU8(addr)
        return if (cur == expected) {
            storeU8(addr, desired)
            AtomicCxchgU8Outcome(cur, true)
        } else {
            AtomicCxchgU8Outcome(cur, false)
        }
    }

    fun atomicCxchgU16(addr: Long, expected: UShort, desired: UShort): AtomicCxchgU16Outcome {
        val cur = loadU16(addr)
        return if (cur == expected) {
            storeU16(addr, desired)
            AtomicCxchgU16Outcome(cur, true)
        } else {
            AtomicCxchgU16Outcome(cur, false)
        }
    }

    fun atomicCxchgU32(addr: Long, expected: UInt, desired: UInt): AtomicCxchgU32Outcome {
        val cur = loadU32(addr)
        return if (cur == expected) {
            storeU32(addr, desired)
            AtomicCxchgU32Outcome(cur, true)
        } else {
            AtomicCxchgU32Outcome(cur, false)
        }
    }

    fun atomicCxchgU64(addr: Long, expected: ULong, desired: ULong): AtomicCxchgU64Outcome {
        val cur = loadU64(addr)
        return if (cur == expected) {
            storeU64(addr, desired)
            AtomicCxchgU64Outcome(cur, true)
        } else {
            AtomicCxchgU64Outcome(cur, false)
        }
    }

    fun atomicCxchgU128Pair(
        addr: Long,
        expLo: ULong,
        expHi: ULong,
        desLo: ULong,
        desHi: ULong,
    ): AtomicCxchgU128Outcome {
        val curLo = loadU64(addr)
        val curHi = loadU64(addr + 8L)
        return if (curLo == expLo && curHi == expHi) {
            storeU64(addr, desLo)
            storeU64(addr + 8L, desHi)
            AtomicCxchgU128Outcome(curLo, curHi, true)
        } else {
            AtomicCxchgU128Outcome(curLo, curHi, false)
        }
    }

    fun atomicRmwU8(addr: Long, value: UByte, op: Int): UByte {
        val cur = loadU8(addr)
        val next =
            when (op) {
                1 -> (cur + value).toUByte()
                2 -> (cur - value).toUByte()
                3 -> cur and value
                4 -> (cur and value).inv()
                5 -> cur or value
                6 -> cur xor value
                7 -> if (cur.toByte() > value.toByte()) cur else value
                8 -> if (cur.toByte() < value.toByte()) cur else value
                9 -> if (cur > value) cur else value
                else -> if (cur < value) cur else value
            }
        storeU8(addr, next)
        return cur
    }

    fun atomicRmwU16(addr: Long, value: UShort, op: Int): UShort {
        val cur = loadU16(addr)
        val next =
            when (op) {
                1 -> (cur + value).toUShort()
                2 -> (cur - value).toUShort()
                3 -> cur and value
                4 -> (cur and value).inv()
                5 -> cur or value
                6 -> cur xor value
                7 -> if (cur.toShort() > value.toShort()) cur else value
                8 -> if (cur.toShort() < value.toShort()) cur else value
                9 -> if (cur > value) cur else value
                else -> if (cur < value) cur else value
            }
        storeU16(addr, next)
        return cur
    }

    fun atomicRmwU32(addr: Long, value: UInt, op: Int): UInt {
        val cur = loadU32(addr)
        val next =
            when (op) {
                1 -> cur + value
                2 -> cur - value
                3 -> cur and value
                4 -> (cur and value).inv()
                5 -> cur or value
                6 -> cur xor value
                7 -> if (cur.toInt() > value.toInt()) cur else value
                8 -> if (cur.toInt() < value.toInt()) cur else value
                9 -> if (cur > value) cur else value
                else -> if (cur < value) cur else value
            }
        storeU32(addr, next)
        return cur
    }

    fun atomicRmwU64(addr: Long, value: ULong, op: Int): ULong {
        val cur = loadU64(addr)
        val next =
            when (op) {
                1 -> cur + value
                2 -> cur - value
                3 -> cur and value
                4 -> (cur and value).inv()
                5 -> cur or value
                6 -> cur xor value
                7 -> if (cur.toLong() > value.toLong()) cur else value
                8 -> if (cur.toLong() < value.toLong()) cur else value
                9 -> if (cur > value) cur else value
                else -> if (cur < value) cur else value
            }
        storeU64(addr, next)
        return cur
    }

    fun simdFmaF32x4(dstAddr: Long, aAddr: Long, bAddr: Long, cAddr: Long) {
        for (lane in 0 until 4) {
            val off = lane.toLong() * 4L
            val res = KmLinearMemoryArena.fmaf32(loadF32(aAddr + off), loadF32(bAddr + off), loadF32(cAddr + off))
            storeF32(dstAddr + off, res)
        }
    }

    fun simdDotF32(aAddr: Long, bAddr: Long, len: Long): Float {
        var sum = 0.0f
        var i = 0L
        while (i < len) {
            val off = i * 4L
            sum = KmLinearMemoryArena.fmaf32(loadF32(aAddr + off), loadF32(bAddr + off), sum)
            i += 1L
        }
        return sum
    }
}
