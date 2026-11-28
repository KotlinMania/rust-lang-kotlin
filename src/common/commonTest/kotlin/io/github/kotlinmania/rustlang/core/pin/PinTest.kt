// port-lint: tests coretests/tests/pin.rs
package io.github.kotlinmania.rustlang.core.pin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private interface PinnedMyTrait {
    fun label(): String
}

private class PinnedLabel(
    val text: String,
) : PinnedMyTrait {
    override fun label(): String = text
}

class PinTest {
    @Test
    fun pinConst() {
        val pointer = 2
        val pinned: Pin<Int> = Pin.new(pointer)
        val pinnedUnchecked: Pin<Int> = Pin.newUnchecked(pointer)
        assertTrue(pinnedUnchecked.eq(pinned))

        val inner: Int = Pin.intoInner(pinned)
        assertEquals(pointer, inner)

        val innerUnchecked: Int = Pin.intoInnerUnchecked(pinned)
        assertEquals(pointer, innerUnchecked)

        val ref: Int = pinned.getRef()
        assertEquals(pointer, ref)

        val byteVal: UByte = 42u
        val staticPinned: Pin<UByte> = Pin.staticRef(byteVal)
        assertEquals(byteVal, staticPinned.deref())

        val intoRefVal = Pin.new(2).intoRef()
        assertEquals(2, intoRefVal.getRef())
        assertEquals(2, Pin.new(2).getMut())
        assertEquals(2, Pin.new(2).getUncheckedMut())
    }

    @Test
    fun pinCoerceUnsized() {
        val concrete = PinnedLabel("pinned")
        val coerced: Pin<PinnedMyTrait> = Pin.new(concrete).mapUnchecked { it }
        assertEquals("pinned", coerced.getRef().label())

        val nested: Pin<Pin<PinnedMyTrait>> = Pin.new(Pin.new(concrete)).mapUnchecked { it.mapUnchecked { inner -> inner } }
        assertEquals("pinned", nested.getRef().getRef().label())
    }
}
