// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.slice

import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.cmp.cmp
import io.github.kotlinmania.rustlang.core.hint.selectUnpredictable
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SliceTest {
    @Test
    fun selectUnpredictablePrimitivesReferencesAndMaybeUninit() {
        assertEquals(10, selectUnpredictable(true, 10, 20))
        assertEquals(20, selectUnpredictable(false, 10, 20))

        val left = "alpha"
        val right = "omega"
        assertEquals("alpha", selectUnpredictable(true, left, right))
        assertEquals("omega", selectUnpredictable(false, left, right))

        val muTrue = MaybeUninit.new("ready", NativeHandleTypeLayout("String"))
        val muFalse = MaybeUninit.new("fallback", NativeHandleTypeLayout("String"))
        assertEquals("ready", selectUnpredictable(true, muTrue, muFalse).assumeInit())
        assertEquals("fallback", selectUnpredictable(false, muTrue, muFalse).assumeInit())
    }

    @Test
    fun binarySearchByAndBinarySearchByKeyParity() {
        val empty = emptyList<Int>()
        assertEquals(Result.Err(0.toUsize()), empty.binarySearch(5))
        assertEquals(Result.Err(0.toUsize()), empty.binarySearchBy { it.cmp(5) })

        val single = listOf(42)
        assertEquals(Result.Err(0.toUsize()), single.binarySearch(10))
        assertEquals(Result.Ok(0.toUsize()), single.binarySearch(42))
        assertEquals(Result.Err(1.toUsize()), single.binarySearch(99))

        val fib = listOf(0, 1, 1, 1, 1, 2, 3, 5, 8, 13, 21, 34, 55)
        assertEquals(Result.Ok(9.toUsize()), fib.binarySearch(13))
        assertEquals(Result.Err(7.toUsize()), fib.binarySearch(4))
        assertEquals(Result.Err(0.toUsize()), fib.binarySearch(-1))
        assertEquals(Result.Err(13.toUsize()), fib.binarySearch(100))

        val dupMatch = fib.binarySearch(1)
        assertTrue(dupMatch is Result.Ok && dupMatch.value in 1.toUsize()..4.toUsize())

        val pairs =
            listOf(
                Pair("a", 0),
                Pair("b", 1),
                Pair("c", 1),
                Pair("d", 2),
                Pair("e", 5),
                Pair("f", 13),
                Pair("g", 21),
            )
        assertEquals(Result.Ok(5.toUsize()), pairs.binarySearchByKey(13) { it.second })
        assertEquals(Result.Err(4.toUsize()), pairs.binarySearchByKey(4) { it.second })
        assertEquals(Result.Err(0.toUsize()), pairs.binarySearchByKey(-3) { it.second })
        assertEquals(Result.Err(7.toUsize()), pairs.binarySearchByKey(99) { it.second })

        val maybeCells = listOf(10, 20, 30, 40).map { MaybeUninit.new(it, PrimitiveLayouts.I32) }
        val muFound =
            maybeCells.binarySearchBy { cell ->
                val v = cell.assumeInit()
                when {
                    v < 30 -> Ordering.Less
                    v > 30 -> Ordering.Greater
                    else -> Ordering.Equal
                }
            }
        assertEquals(Result.Ok(2.toUsize()), muFound)
    }
}
