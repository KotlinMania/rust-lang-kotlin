// port-lint: tests coretests/tests/cmp.rs
package io.github.kotlinmania.rustlang.core.cmp

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class SketchyNum(
    val num: Int,
) : PartialEq<SketchyNum> {
    override fun eq(other: SketchyNum): Boolean = abs(this.num - other.num) < 5
}

private class Fool(
    val flag: Boolean,
) : PartialEq<Fool> {
    override fun eq(other: Fool): Boolean = this.flag != other.flag
}

private class OrderedInt(
    val num: Int,
) : PartialOrd<OrderedInt> {
    override fun eq(other: OrderedInt): Boolean = this.num == other.num

    override fun partialCmp(other: OrderedInt): Ordering? = this.num.partialCmp(other.num)
}

private class RevOrderedInt(
    val num: Int,
) : PartialOrd<RevOrderedInt> {
    override fun eq(other: RevOrderedInt): Boolean = this.num == other.num

    override fun partialCmp(other: RevOrderedInt): Ordering? = other.num.partialCmp(this.num)
}

class CmpTest {
    @Test
    fun testIntTotalord() {
        assertEquals(Ordering.Less, 5.cmp(10))
        assertEquals(Ordering.Greater, 10.cmp(5))
        assertEquals(Ordering.Equal, 5.cmp(5))
        assertEquals(Ordering.Less, (-5).cmp(12))
        assertEquals(Ordering.Greater, 12.cmp(-5))
    }

    @Test
    fun testBoolTotalord() {
        assertEquals(Ordering.Greater, true.cmp(false))
        assertEquals(Ordering.Less, false.cmp(true))
        assertEquals(Ordering.Equal, true.cmp(true))
        assertEquals(Ordering.Equal, false.cmp(false))
    }

    // Mutability-qualified reference ordering test in upstream compares mutable references to scalars, which erase to values in Kotlin.

    @Test
    fun testMaxMinSignedness() {
        assertEquals(255u.toUByte(), max<UByte>(0u, 255u))
        assertEquals(255u.toUByte(), max<UByte>(255u, 0u))
        assertEquals(0u.toUByte(), min<UByte>(0u, 255u))
        assertEquals(0u.toUByte(), min<UByte>(255u, 0u))
        assertEquals(0.toByte(), max<Byte>(0, -1))
        assertEquals(0.toByte(), max<Byte>(-1, 0))
        assertEquals((-1).toByte(), min<Byte>(0, -1))
        assertEquals((-1).toByte(), min<Byte>(-1, 0))
    }

    @Test
    fun testOrdMaxMin() {
        assertEquals(2, 1.max(2))
        assertEquals(2, 2.max(1))
        assertEquals(1, 1.min(2))
        assertEquals(1, 2.min(1))
        assertEquals(1, 1.max(1))
        assertEquals(1, 1.min(1))
    }

    @Test
    fun testOrdMinMaxBy() {
        val f = { x: Int, y: Int -> abs(x).cmp(abs(y)) }
        assertEquals(1, minBy(1, -1, f))
        assertEquals(1, minBy(1, -2, f))
        assertEquals(-1, minBy(2, -1, f))
        assertEquals(-1, maxBy(1, -1, f))
        assertEquals(-2, maxBy(1, -2, f))
        assertEquals(2, maxBy(2, -1, f))
    }

    @Test
    fun minByCompareArgumentOrder() {
        val order = mutableListOf<Pair<Int, Int>>()
        val res =
            minBy(1, 2) { a, b ->
                order.add(Pair(a, b))
                a.cmp(b)
            }
        assertEquals(1, res)
        assertEquals(listOf(Pair(1, 2)), order)
    }

    @Test
    fun maxByCompareArgumentOrder() {
        val order = mutableListOf<Pair<Int, Int>>()
        val res =
            maxBy(1, 2) { a, b ->
                order.add(Pair(a, b))
                a.cmp(b)
            }
        assertEquals(2, res)
        assertEquals(listOf(Pair(1, 2)), order)
    }

    @Test
    fun minmaxByCompareArgumentOrder() {
        val order = mutableListOf<Pair<Int, Int>>()
        val res =
            minmaxBy(1, 2) { a, b ->
                order.add(Pair(a, b))
                a.cmp(b)
            }
        assertEquals(listOf(1, 2), res)
        assertEquals(listOf(Pair(1, 2)), order)
    }

    @Test
    fun testOrdMinMaxByKey() {
        val f = { x: Int -> abs(x) }
        assertEquals(1, minByKey(1, -1, f))
        assertEquals(1, minByKey(1, -2, f))
        assertEquals(-1, minByKey(2, -1, f))
        assertEquals(-1, maxByKey(1, -1, f))
        assertEquals(-2, maxByKey(1, -2, f))
        assertEquals(2, maxByKey(2, -1, f))
    }

    @Test
    fun testOrderingReverse() {
        assertEquals(Ordering.Greater, Ordering.Less.reverse())
        assertEquals(Ordering.Equal, Ordering.Equal.reverse())
        assertEquals(Ordering.Less, Ordering.Greater.reverse())
    }

    @Test
    fun testOrderingOrder() {
        assertTrue(Ordering.Less.toByte() < Ordering.Equal.toByte())
        val greaterCode = Ordering.Greater.toByte().toInt()
        val lessCode = Ordering.Less.toByte().toInt()
        assertEquals(Ordering.Greater, greaterCode.cmp(lessCode))
    }

    @Test
    fun testOrderingThen() {
        assertEquals(Ordering.Less, Ordering.Equal.then(Ordering.Less))
        assertEquals(Ordering.Equal, Ordering.Equal.then(Ordering.Equal))
        assertEquals(Ordering.Greater, Ordering.Equal.then(Ordering.Greater))
        assertEquals(Ordering.Less, Ordering.Less.then(Ordering.Less))
        assertEquals(Ordering.Less, Ordering.Less.then(Ordering.Equal))
        assertEquals(Ordering.Less, Ordering.Less.then(Ordering.Greater))
        assertEquals(Ordering.Greater, Ordering.Greater.then(Ordering.Less))
        assertEquals(Ordering.Greater, Ordering.Greater.then(Ordering.Equal))
        assertEquals(Ordering.Greater, Ordering.Greater.then(Ordering.Greater))
    }

    @Test
    fun testOrderingThenWith() {
        assertEquals(Ordering.Less, Ordering.Equal.thenWith { Ordering.Less })
        assertEquals(Ordering.Equal, Ordering.Equal.thenWith { Ordering.Equal })
        assertEquals(Ordering.Greater, Ordering.Equal.thenWith { Ordering.Greater })
        assertEquals(Ordering.Less, Ordering.Less.thenWith { Ordering.Less })
        assertEquals(Ordering.Less, Ordering.Less.thenWith { Ordering.Equal })
        assertEquals(Ordering.Less, Ordering.Less.thenWith { Ordering.Greater })
        assertEquals(Ordering.Greater, Ordering.Greater.thenWith { Ordering.Less })
        assertEquals(Ordering.Greater, Ordering.Greater.thenWith { Ordering.Equal })
        assertEquals(Ordering.Greater, Ordering.Greater.thenWith { Ordering.Greater })
    }

    @Test
    fun testUserDefinedEq() {
        assertTrue(SketchyNum(37).eq(SketchyNum(34)))
        assertTrue(SketchyNum(25).ne(SketchyNum(57)))
    }

    @Test
    fun orderingConst() {
        val ordering: Ordering = Ordering.Greater
        val reversed: Ordering = ordering.reverse()
        assertEquals(Ordering.Less, reversed)

        val chained: Ordering = Ordering.Equal.then(ordering)
        assertEquals(Ordering.Greater, chained)
    }

    @Test
    fun orderingStructuralEq() {
        val ordering: Ordering = Ordering.Greater
        val reversed: Ordering = ordering.reverse()
        val matched =
            when (Ordering.Less) {
                reversed -> true
                else -> false
            }
        assertTrue(matched)
    }

    @Test
    fun cmpDefault() {
        assertTrue(OrderedInt(2).gt(OrderedInt(1)))
        assertTrue(OrderedInt(2).ge(OrderedInt(1)))
        assertTrue(OrderedInt(1).ge(OrderedInt(1)))
        assertTrue(OrderedInt(1).lt(OrderedInt(2)))
        assertTrue(OrderedInt(1).le(OrderedInt(2)))
        assertTrue(OrderedInt(1).le(OrderedInt(1)))

        assertTrue(RevOrderedInt(2).lt(RevOrderedInt(1)))
        assertTrue(RevOrderedInt(2).le(RevOrderedInt(1)))
        assertTrue(RevOrderedInt(1).le(RevOrderedInt(1)))
        assertTrue(RevOrderedInt(1).gt(RevOrderedInt(2)))
        assertTrue(RevOrderedInt(1).ge(RevOrderedInt(2)))
        assertTrue(RevOrderedInt(1).ge(RevOrderedInt(1)))

        assertTrue(Fool(true).eq(Fool(false)))
        assertTrue(Fool(true).ne(Fool(true)))
        assertTrue(Fool(false).ne(Fool(false)))
        assertTrue(Fool(false).eq(Fool(true)))
        assertFalse(Fool(true).eq(Fool(true)))
    }
}
