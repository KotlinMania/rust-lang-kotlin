// rust-kotlin: manual
@file:OptIn(ExperimentalWasmInterop::class, UnsafeWasmMemoryApi::class)

package io.github.kotlinmania.rustlang.core.intrinsics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.wasm.WasmImport
import kotlin.wasm.unsafe.Pointer
import kotlin.wasm.unsafe.UnsafeWasmMemoryApi
import kotlin.wasm.unsafe.withScopedMemoryAllocator

@WasmImport("wasi_snapshot_preview1", "clock_time_get")
private external fun wasiTestClockTimeGet(clockId: Int, precision: Long, outPtr: Int): Int

@WasmImport("wasi_snapshot_preview1", "random_get")
private external fun wasiTestRandomGet(bufPtr: Int, bufLen: Int): Int

class KmCoreWasmWasiLinearMemoryTest {
    @Test
    fun kmAllocMemoryIsDirectlyReadableAndWritableByWasiHostImports() {
        val timePtr = kmAllocZeroed(8L, 8L)
        val randPtr = kmAllocZeroed(32L, 8L)
        try {
            assertTrue(timePtr >= 4L * 1024L * 1024L, "Expected heap address above stdlib scratch zone, got $timePtr")
            assertEquals(0L, timePtr % 8L)

            // Real WASI host syscall writes 64-bit realtime nanosecond timestamp directly into kmAlloc buffer.
            val clockErr = wasiTestClockTimeGet(0, 1L, timePtr.toInt())
            assertEquals(0, clockErr, "wasi_snapshot_preview1::clock_time_get failed with errno=$clockErr")
            val nanos = kmLoadU64(timePtr)
            assertTrue(nanos > 1_000_000_000_000_000_000uL, "Expected realtime WASI timestamp > 1e18 ns, got $nanos")
            assertEquals(nanos, Pointer(timePtr.toUInt()).loadLong().toULong())

            // Real WASI host syscall writes 32 random bytes directly into kmAlloc buffer.
            val randErr = wasiTestRandomGet(randPtr.toInt(), 32)
            assertEquals(0, randErr, "wasi_snapshot_preview1::random_get failed with errno=$randErr")
            var nonZeroBytes = 0
            for (i in 0L until 32L) {
                val b = kmLoadU8(randPtr + i)
                assertEquals(b, Pointer((randPtr + i).toUInt()).loadByte().toUByte())
                if (b != 0u.toUByte()) nonZeroBytes++
            }
            assertTrue(nonZeroBytes > 0, "Expected random_get to populate linear memory bytes")
        } finally {
            kmDealloc(timePtr, 8L, 8L)
            kmDealloc(randPtr, 32L, 8L)
        }
    }

    @Test
    fun pointerEquivalenceUnalignedAccessesAndStdlibCoexistence() {
        val buf = kmAllocZeroed(64L, 16L)
        try {
            assertEquals(0L, buf % 16L)
            kmStoreU8(buf, 0xABu)
            kmStoreU16(buf + 1L, 0x1234u)
            kmStoreU32(buf + 3L, 0x89AB_CDEFu)
            kmStoreU64(buf + 7L, 0x0123_4567_89AB_CDEFuL)
            kmStoreF32(buf + 16L, 3.25f)
            kmStoreF64(buf + 24L, -42.5)

            // Interleave stdlib scoped linear memory allocations & stdout I/O.
            println("wasmWasi linear memory coexistence check")
            withScopedMemoryAllocator { allocator ->
                val scratch = allocator.allocate(256)
                scratch.storeLong(0xDEAD_BEEF_CAFE_BABEuL.toLong())
                // Trigger a large kmAlloc (> 4 MiB) inside an active scoped allocator to test growth.
                val big = kmAllocZeroed(5L * 1024L * 1024L, 64L)
                try {
                    assertEquals(0L, big % 64L)
                    kmStoreU64(big + 5L * 1024L * 1024L - 8L, 0xFEED_FACE_CAFE_BEEFuL)
                    assertEquals(0xFEED_FACE_CAFE_BEEFuL, kmLoadU64(big + 5L * 1024L * 1024L - 8L))
                } finally {
                    kmDealloc(big, 5L * 1024L * 1024L, 64L)
                }
                assertEquals(0xDEAD_BEEF_CAFE_BABEuL.toLong(), scratch.loadLong())
            }

            // Original persistent buffer must be untouched and match raw Wasm Pointer reads.
            assertEquals(0xABu.toUByte(), kmLoadU8(buf))
            assertEquals(0x1234u.toUShort(), kmLoadU16(buf + 1L))
            assertEquals(0x89AB_CDEFu, kmLoadU32(buf + 3L))
            assertEquals(0x0123_4567_89AB_CDEFuL, kmLoadU64(buf + 7L))
            assertEquals(3.25f, kmLoadF32(buf + 16L))
            assertEquals(-42.5, kmLoadF64(buf + 24L))
            assertEquals(0x0123_4567_89AB_CDEFuL, Pointer((buf + 7L).toUInt()).loadLong().toULong())
        } finally {
            kmDealloc(buf, 64L, 16L)
        }
    }

    @Test
    fun bulkCopyOverlapAtomicsAndSimdOperateOnRealLinearMemory() {
        val mem = kmAllocZeroed(128L, 16L)
        try {
            // Overlap copy (memmove semantics)
            for (i in 0 until 20) {
                kmStoreU8(mem + i.toLong(), (i + 1).toUByte())
            }
            kmCopy(mem + 4L, mem, 16L)
            for (i in 0 until 16) {
                assertEquals((i + 1).toUByte(), kmLoadU8(mem + 4L + i.toLong()))
            }

            // Atomics on linear memory
            val atom = mem + 64L
            kmAtomicStoreU32(atom, 10u, 4)
            assertEquals(10u, kmAtomicRmwU32(atom, 5u, 1, 4))
            assertEquals(15u, kmAtomicLoadU32(atom, 4))
            val cxOk = kmAtomicCxchgU32(atom, 15u, 99u, 4, 4)
            assertTrue(cxOk.succeeded)
            assertEquals(15u, cxOk.previous)
            assertEquals(99u, Pointer(atom.toUInt()).loadInt().toUInt())

            // Memchr / IsAscii / Load128 / Store128
            kmWriteBytes(mem, 0x41u, 16L)
            kmStoreU8(mem + 11L, 0x5Au)
            assertTrue(kmNeonIsAscii(mem, 16L))
            assertEquals(11L, kmNeonMemchr(mem, 0x5Au, 16L))
            kmStoreU8(mem + 15L, 0x80u)
            assertFalse(kmNeonIsAscii(mem, 16L))
            kmNeonStore128(mem + 80L, 0x1122_3344_5566_7788uL, 0x99AA_BBCC_DDEE_FF00uL)
            val vec = kmNeonLoad128(mem + 80L)
            assertEquals(0x1122_3344_5566_7788uL, vec.lo)
            assertEquals(0x99AA_BBCC_DDEE_FF00uL, vec.hi)

            // Realloc preserves bytes
            val grown = kmRealloc(mem, 128L, 16L, 512L)
            try {
                assertEquals(0x1122_3344_5566_7788uL, kmLoadU64(grown + 80L))
                assertEquals(0x99AA_BBCC_DDEE_FF00uL, kmLoadU64(grown + 88L))
            } finally {
                kmDealloc(grown, 512L, 16L)
            }
        } catch (t: Throwable) {
            kmDealloc(mem, 128L, 16L)
            throw t
        }
    }
}
