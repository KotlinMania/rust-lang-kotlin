package io.github.kotlinmania.template

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.time.measureTime

class UsizeTest {
    @Test
    fun aSizeIsUnsignedAndAsWideAsAnAddress() {
        assertNull(1u.toUsize().checkedSub(2u.toUsize()))
        assertEquals(Usize.MAX, 0u.toUsize() - 1u.toUsize())
        assertEquals(0u.toUsize(), Usize.MAX + 1u)
        if (Usize.BITS == 64u) {
            assertEquals("18446744073709551615", Usize.MAX.toString())
            assertEquals(4294967296uL, (1u.toUsize() shl 32).toULong())
        } else {
            assertEquals("4294967295", Usize.MAX.toString())
        }
        assertFailsWith<IndexOutOfBoundsException> { Usize.MAX.toIndex() }
    }

    @Test
    fun itIsATypeOfItsOwn() {
        assertEquals("usize 7", describe(7u.toUsize()))
        assertEquals("u64 7", describe(7uL))
        assertNotEquals<Any>(7uL, 7u.toUsize())
        val holder = Holder(1u.toUsize(), null)
        assertEquals(3u.toUsize(), holder.grow(2u.toUsize()))
        assertEquals(listOf(1u.toUsize(), Usize.MAX), lengths())
        val fromU64 = object : FromNumber<ULong> { override fun from(value: ULong) = "u64" }
        val fromUsize = object : FromNumber<Usize> { override fun from(value: Usize) = "usize" }
        assertEquals("u64usize", fromU64.from(1uL) + fromUsize.from(1u.toUsize()))
    }

    @Test
    fun timeOfALoop() {
        repeat(3) { sumTo(3_000_000u.toUsize()); sumToInt(3_000_000) }
        val own = measureTime { sumTo(30_000_000u.toUsize()) }
        val int = measureTime { sumToInt(30_000_000) }
        println("LOOP usize $own int $int")
    }
}
