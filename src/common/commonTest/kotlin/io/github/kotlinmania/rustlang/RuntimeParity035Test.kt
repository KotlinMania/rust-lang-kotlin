// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang

import io.github.kotlinmania.rustlang.alloc.boxed.Box
import io.github.kotlinmania.rustlang.alloc.boxed.new
import io.github.kotlinmania.rustlang.alloc.rcs.arc.Arc
import io.github.kotlinmania.rustlang.alloc.rcs.arc.new
import io.github.kotlinmania.rustlang.alloc.rcs.rc.Rc
import io.github.kotlinmania.rustlang.alloc.rcs.rc.new
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.fromFn
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.alloc.vec.tryWithCapacity
import io.github.kotlinmania.rustlang.alloc.vec.withCapacity
import io.github.kotlinmania.rustlang.core.iter.range.next
import io.github.kotlinmania.rustlang.core.iter.range.nextBack
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.manuallydrop.ManuallyDrop
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeFrom
import io.github.kotlinmania.rustlang.core.ops.range.RangeFull
import io.github.kotlinmania.rustlang.core.ops.range.RangeInclusive
import io.github.kotlinmania.rustlang.core.ops.range.RangeTo
import io.github.kotlinmania.rustlang.core.ops.range.RangeToInclusive
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.chunks
import io.github.kotlinmania.rustlang.core.slice.chunksExact
import io.github.kotlinmania.rustlang.core.slice.chunksExactMut
import io.github.kotlinmania.rustlang.core.slice.chunksMut
import io.github.kotlinmania.rustlang.core.toUsize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class DropCounter : Drop {
    var droppedCount: Int = 0

    override fun drop() {
        droppedCount += 1
    }

    override fun close() {
        drop()
    }
}

class RuntimeParity035Test {
    @Test
    fun vecHandleAndPrimitiveConstructorsSplitOffIndexingFillSwapReverseAndDrain() {
        val strLayout = NativeHandleTypeLayout<String>("String")
        val v = Vec.withCapacity<String>(8.toUsize(), strLayout)
        assertEquals(0.toUsize(), v.len())
        assertEquals(8.toUsize(), v.capacity())
        v.push("a")
        v.push("b")
        v.push("c")
        v.push("d")
        assertEquals("b", v[1.toUsize()])
        v[1.toUsize()] = "B"
        assertEquals("B", v[1.toUsize()])
        assertEquals("c", v.getMut(2.toUsize()))
        assertNull(v.getMut(9.toUsize()))

        val tail = v.splitOff(2.toUsize())
        assertEquals(listOf("a", "B"), v.asSlice())
        assertEquals(listOf("c", "d"), tail.asSlice())

        val tryCap = Vec.tryWithCapacity<Int>(4.toUsize(), PrimitiveLayouts.I32)
        assertTrue(tryCap is Result.Ok)
        assertEquals(4.toUsize(), tryCap.unwrap().capacity())

        val emptyNew = Vec.new<Int>(PrimitiveLayouts.I32)
        assertTrue(emptyNew.isEmpty())

        val def = Vec.default<Int>(PrimitiveLayouts.I32)
        assertTrue(def.isEmpty())

        val fromList = Vec.from(listOf(1, 2, 3, 4, 5), PrimitiveLayouts.I32)
        fromList.swap(0.toUsize(), 4.toUsize())
        assertEquals(listOf(5, 2, 3, 4, 1), fromList.asSlice())
        fromList.reverse()
        assertEquals(listOf(1, 4, 3, 2, 5), fromList.asSlice())

        val drainedMid = fromList.drain(1.toUsize() until 4.toUsize())
        assertEquals(listOf(4, 3, 2), drainedMid.asSlice())
        assertEquals(listOf(1, 5), fromList.asSlice())

        val drainedEmpty = fromList.drain(0.toUsize() until 0.toUsize())
        assertTrue(drainedEmpty.isEmpty())
        assertTrue(fromList.drain(Range(0.toUsize(), 0.toUsize())).isEmpty())
        assertEquals(listOf(1, 5), fromList.asSlice())

        val drainedAll = fromList.drain(RangeFull())
        assertEquals(listOf(1, 5), drainedAll.asSlice())
        assertTrue(fromList.isEmpty())

        val floats = Vec.fromElem(1.5f, 4.toUsize(), PrimitiveLayouts.F32)
        assertEquals(listOf(1.5f, 1.5f, 1.5f, 1.5f), floats.asSlice())
        floats.fill(0.0f)
        assertEquals(listOf(0.0f, 0.0f, 0.0f, 0.0f), floats.asSlice())
        var counter = 0
        floats.fillWith {
            counter += 1
            counter.toFloat()
        }
        assertEquals(listOf(1.0f, 2.0f, 3.0f, 4.0f), floats.asSlice())

        val drainedByRange = floats.drain(Range(1.toUsize(), 3.toUsize()))
        assertEquals(listOf(2.0f, 3.0f), drainedByRange.asSlice())
        assertEquals(listOf(1.0f, 4.0f), floats.asSlice())

        val drainedByInclusive = floats.drain(RangeInclusive.new(0.toUsize(), 1.toUsize()))
        assertEquals(listOf(1.0f, 4.0f), drainedByInclusive.asSlice())
        assertTrue(floats.isEmpty())

        val fnVec = Vec.fromFn(3.toUsize(), f = { idx -> idx.toCount() * 10 }, typeLayoutT = PrimitiveLayouts.I32)
        assertEquals(listOf(0, 10, 20), fnVec.asSlice())
        assertEquals(listOf(0, 10, 20), fnVec.drain().asSlice())
        assertTrue(fnVec.isEmpty())
    }

    @Test
    fun vecNativeBackedIndexingFillSwapReverseAndDrain() {
        val v = Vec.fromList(listOf(10, 20, 30, 40, 50), PrimitiveLayouts.I32)
        assertEquals(30, v[2.toUsize()])
        v[2.toUsize()] = 35
        assertEquals(35, v[2.toUsize()])
        v.swap(0.toUsize(), 4.toUsize())
        assertEquals(listOf(50, 20, 35, 40, 10), v.asSlice())
        v.reverse()
        assertEquals(listOf(10, 40, 35, 20, 50), v.asSlice())

        val drained = v.drain(1.toUsize() until 4.toUsize())
        assertEquals(listOf(40, 35, 20), drained.asSlice())
        assertEquals(listOf(10, 50), v.asSlice())

        v.fill(7)
        assertEquals(listOf(7, 7), v.asSlice())
        v.drop()
        drained.drop()
    }

    @Test
    fun manuallyDropWorksWithUnresolvedAndResolvedLayouts() {
        val md = ManuallyDrop.new("hello")
        assertEquals("hello", md.deref())
        assertEquals("hello", md.derefMut())
        md.value = "world"
        assertEquals("world", md.value)
        assertEquals(ManuallyDrop("world"), md)
        assertEquals(ManuallyDrop("world").hashCode(), md.hashCode())
        assertEquals("world", md.clone().value)
        assertEquals("world", ManuallyDrop.intoInner(md))

        val counter = DropCounter()
        val slot = ManuallyDrop.new(counter)
        assertEquals(0, counter.droppedCount)
        assertEquals(counter, ManuallyDrop.take(slot))
        ManuallyDrop.drop(slot)
        assertEquals(1, counter.droppedCount)

        val nativeMd = ManuallyDrop.new(42, PrimitiveLayouts.I32)
        assertEquals(42, nativeMd.value)
        nativeMd.value = 99
        assertEquals(99, ManuallyDrop.intoInner(nativeMd))
    }

    @Test
    fun sliceChunksAndChunksExactMutWriteThrough() {
        val list = mutableListOf(1, 2, 3, 4, 5)
        assertEquals(listOf(listOf(1, 2), listOf(3, 4), listOf(5)), list.chunks(2.toUsize()).toList())
        val backChunks = list.chunks(2.toUsize())
        assertEquals(3.toUsize(), backChunks.len())
        assertEquals(listOf(5), backChunks.nextBack())
        assertEquals(listOf(3, 4), backChunks.nextBack())
        assertEquals(listOf(1, 2), backChunks.next())
        assertTrue(backChunks.isEmpty())

        val exact = list.chunksExact(2.toUsize())
        assertEquals(2.toUsize(), exact.len())
        assertEquals(listOf(5), exact.remainder())
        assertEquals(listOf(listOf(1, 2), listOf(3, 4)), exact.toList())

        val exactMut = list.chunksExactMut(2.toUsize())
        for (chunk in exactMut) {
            chunk[0] = chunk[0] * 10
            chunk[1] = chunk[1] * 10
        }
        val rem = exactMut.intoRemainder()
        rem[0] = 500
        assertEquals(listOf(10, 20, 30, 40, 500), list)

        val bytes = ubyteArrayOf(1u, 2u, 3u, 4u, 5u, 6u, 7u)
        val byteChunks = bytes.chunksExactMut(3.toUsize())
        for (chunk in byteChunks) {
            for (i in 0 until chunk.size) {
                chunk[i] = (chunk[i].toInt() + 10).toUByte()
            }
        }
        byteChunks.intoRemainder()[0] = 99u
        assertEquals(
            listOf(11u, 12u, 13u, 14u, 15u, 16u, 99u).map { it.toUByte() },
            bytes.toList(),
        )

        val words = uintArrayOf(1u, 2u, 3u, 4u, 5u)
        for (chunk in words.chunksMut(2.toUsize())) {
            chunk[0] = chunk[0] xor 0xFFu
        }
        assertEquals(listOf(0xFEu, 2u, 0xFCu, 4u, 0xFAu), words.toList())

        val vec = Vec.from(listOf(1, 2, 3, 4, 5), PrimitiveLayouts.I32)
        for (chunk in vec.chunksExactMut(2.toUsize())) {
            chunk[1] = chunk[1] + 100
        }
        assertEquals(listOf(1, 102, 3, 104, 5), vec.asSlice())

        assertFailsWith<IllegalStateException> {
            list.chunks(0.toUsize())
        }
        assertFailsWith<IllegalStateException> {
            list.chunksExactMut(0.toUsize())
        }
    }

    @Test
    fun rcArcCloneAndBoxFromUnresolvedLayout() {
        val rc = Rc.new("shared-rc")
        val rc2 = Rc.clone(rc)
        assertEquals("shared-rc", rc2.deref())
        assertEquals(2.toUsize(), Rc.strongCount(rc))
        rc2.drop()
        rc.drop()

        val arc = Arc.new("shared-arc")
        val arc2 = Arc.clone(arc)
        assertEquals("shared-arc", arc2.deref())
        assertEquals(2.toUsize(), Arc.strongCount(arc))
        arc2.drop()
        arc.drop()

        val boxed = Box.from("heap-boxed", NativeHandleTypeLayout("String"))
        assertEquals("heap-boxed", boxed.deref())
        val boxed2 = Box.new(1234, PrimitiveLayouts.I32)
        assertEquals(1234, boxed2.deref())
    }

    @Test
    fun rangeEqualsHashCodeIterableAndPrimitiveIterators() {
        val r1 = Range(1, 5)
        val r2 = Range(1, 5)
        assertEquals(r1, r2)
        assertEquals(r1.hashCode(), r2.hashCode())
        assertNotEquals(r1, Range(1, 6))
        assertEquals(listOf(1, 2, 3, 4), r1.toList())
        assertEquals(listOf(1, 2, 3, 4), r1.toList())
        assertEquals(RangeFull(), RangeFull())
        assertEquals(RangeFrom(3), RangeFrom(3))
        assertEquals(RangeTo(7), RangeTo(7))
        assertEquals(RangeToInclusive(7), RangeToInclusive(7))

        val inc = RangeInclusive.new(1, 4)
        assertEquals(RangeInclusive.new(1, 4), inc)
        assertEquals(RangeInclusive.new(1, 4).hashCode(), inc.hashCode())
        assertEquals(listOf(1, 2, 3, 4), inc.toList())
        assertEquals(listOf(Int.MAX_VALUE), RangeInclusive.new(Int.MAX_VALUE, Int.MAX_VALUE).toList())
        assertEquals(listOf('a', 'b', 'c'), Range('a', 'd').toList())

        val longRange = Range(10L, 13L)
        assertEquals(10L, longRange.next())
        assertEquals(12L, longRange.nextBack())
        assertEquals(11L, longRange.next())
        assertNull(longRange.next())

        val incInt = RangeInclusive.new(1, 3)
        assertEquals(1, incInt.next())
        assertEquals(3, incInt.nextBack())
        assertEquals(2, incInt.next())
        assertNull(incInt.next())
        assertFalse(incInt.contains(2))
    }
}
