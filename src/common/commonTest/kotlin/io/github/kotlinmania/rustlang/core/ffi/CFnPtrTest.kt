// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.ffi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class CFnPtrTest {
    @Test
    fun defersAddressResolutionUntilRawAddressIsRead() {
        var calls = 0
        val ptr =
            CFnPtr {
                calls++
                0x1234_5678L
            }
        assertEquals(0, calls, "CFnPtr constructor must not invoke addressProvider eagerly")
        assertEquals(0x1234_5678L, ptr.rawAddress)
        assertEquals(1, calls)
        assertEquals(0x1234_5678L, ptr.rawAddress)
        assertEquals(2, calls)
    }

    @Test
    fun fromRawAddressEqualityAndFormattingWork() {
        val a = CFnPtr.fromRawAddress(0xCAFE_BABEL)
        val b = CFnPtr { 0xCAFE_BABEL }
        val c = CFnPtr.fromRawAddress(0xDEAD_BEEFL)

        assertEquals(0xCAFE_BABEL, a.rawAddress)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertNotEquals(a, c)
        assertEquals("CFnPtr(0xcafebabe)", a.toString())
    }

    @Test
    fun supportsSubclassingForTypedWrappers() {
        class SubFnPtr(
            addr: Long,
        ) : CFnPtr({ addr })

        val sub: CFnPtr = SubFnPtr(0x4000L)
        assertEquals(0x4000L, sub.rawAddress)
        assertEquals(CFnPtr.fromRawAddress(0x4000L), sub)
    }
}
