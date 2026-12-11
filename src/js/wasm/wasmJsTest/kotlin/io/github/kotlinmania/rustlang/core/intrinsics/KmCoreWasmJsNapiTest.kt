@file:OptIn(ExperimentalUnsignedTypes::class, ExperimentalWasmJsInterop::class)

package io.github.kotlinmania.rustlang.core.intrinsics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@JsFun("() => typeof process !== 'undefined' && !!process.versions && !!process.versions.node")
private external fun isNodeRuntime(): Boolean

@JsFun("() => typeof globalThis !== 'undefined' && globalThis.kmCoreNapiV2 !== null && typeof globalThis.kmCoreNapiV2 !== 'undefined'")
private external fun hasKmCoreNapiV2(): Boolean

class KmCoreWasmJsNapiTest {
    @Test
    fun wasmJsNodeLoadsNativeKmCoreNapiAddonAndRunsNeonIntrinsics() {
        val ptr = kmAlloc(32L, 16L)
        val ptr2 = kmAlloc(32L, 16L)
        try {
            assertTrue(ptr != 0L, "kmAlloc returned null")
            assertTrue(ptr2 != 0L, "kmAlloc returned null")
            if (isNodeRuntime()) {
                assertTrue(
                    hasKmCoreNapiV2(),
                    "wasmJs running under Node.js must load globalThis.kmCoreNapiV2 instead of falling back to KmLinearMemoryArena",
                )
            }
            kmNeonMemset(ptr, 0x41u, 16L)
            kmNeonMemcpy(ptr2, ptr, 16L)
            assertEquals(0, kmNeonMemcmp(ptr, ptr2, 16L))
            assertTrue(kmNeonIsAscii(ptr2, 16L))
            kmStoreU8(ptr2 + 5L, 0x7Au)
            assertEquals(5L, kmNeonMemchr(ptr2, 0x7Au, 16L))
            kmStoreU8(ptr2 + 15L, 0x80u)
            assertFalse(kmNeonIsAscii(ptr2, 16L))

            kmNeonStore128(ptr, 0x0123456789ABCDEFuL, 0xFEDCBA9876543210uL)
            val loaded = kmNeonLoad128(ptr)
            assertEquals(0x0123456789ABCDEFuL, loaded.lo)
            assertEquals(0xFEDCBA9876543210uL, loaded.hi)

            val anded = kmNeonBitAnd(loaded.lo, loaded.hi, 0xFFFFuL, 0xFFFFuL)
            assertEquals(0xCDEFuL, anded.lo)
            assertEquals(0x3210uL, anded.hi)
            val ored = kmNeonBitOr(0x0F00uL, 0x00F0uL, 0x000FuL, 0xF000uL)
            assertEquals(0x0F0FuL, ored.lo)
            assertEquals(0xF0F0uL, ored.hi)
            val xored = kmNeonBitXor(0xFF00uL, 0x00FFuL, 0x0FF0uL, 0x0FF0uL)
            assertEquals(0xF0F0uL, xored.lo)
            assertEquals(0x0F0FuL, xored.hi)
            val inverted = kmNeonBitNot(0uL, ULong.MAX_VALUE)
            assertEquals(ULong.MAX_VALUE, inverted.lo)
            assertEquals(0uL, inverted.hi)
        } finally {
            kmDealloc(ptr2, 32L, 16L)
            kmDealloc(ptr, 32L, 16L)
        }
    }
}
