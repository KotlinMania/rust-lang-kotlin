@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.array

import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.alloc.layout.Layout
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSliceMut
import io.github.kotlinmania.rustlang.core.mem.FieldSpec
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.ReprKind
import io.github.kotlinmania.rustlang.core.mem.StructLayout
import io.github.kotlinmania.rustlang.core.mem.constPtrFromRustCast
import io.github.kotlinmania.rustlang.core.mem.mutPtrFromRustCast
import io.github.kotlinmania.rustlang.core.mem.withStackFrame
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeFrom
import io.github.kotlinmania.rustlang.core.ops.range.RangeFull
import io.github.kotlinmania.rustlang.core.ops.range.RangeInclusive
import io.github.kotlinmania.rustlang.core.ops.range.RangeTo
import io.github.kotlinmania.rustlang.core.ops.range.RangeToInclusive
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.slice.chunks
import io.github.kotlinmania.rustlang.core.slice.chunksExact
import io.github.kotlinmania.rustlang.core.slice.chunksExactMut
import io.github.kotlinmania.rustlang.core.slice.copyWithin
import io.github.kotlinmania.rustlang.core.slice.fill
import io.github.kotlinmania.rustlang.core.slice.isAscii
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.slice.rchunks
import io.github.kotlinmania.rustlang.core.slice.reverse
import io.github.kotlinmania.rustlang.core.slice.swap
import io.github.kotlinmania.rustlang.core.slice.toByteArray
import io.github.kotlinmania.rustlang.core.slice.toUByteArray
import io.github.kotlinmania.rustlang.core.slice.toVec
import io.github.kotlinmania.rustlang.core.slice.windows
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.std.alloc.System
import io.github.kotlinmania.rustlang.std.process.abort
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RustArrayAndNativeSliceTest {
    @Test
    fun rustArrayFactoriesCloneAndPointerIdentity() {
        RustArray.fromUtf8("hello world").use { arr ->
            assertEquals(11u.toUsize(), arr.len())
            assertEquals(11u.toUsize(), arr.len)
            assertTrue(arr.isAscii())
            assertEquals(arr.rawAddress, arr.asPtr().rawAddress)
            assertEquals(arr.rawAddress, arr.asMutPtr().rawAddress)
            assertEquals(arr.rawAddress, constPtrFromRustCast(arr).rawAddress)
            assertEquals(arr.rawAddress, mutPtrFromRustCast(arr).rawAddress)
            assertContentEquals("hello world".encodeToByteArray(), arr.toByteArray())
            assertContentEquals("hello world".encodeToByteArray().toUByteArray(), arr.toUByteArray())

            val cloned = arr.clone()
            cloned.use { copy ->
                assertEquals(arr, copy)
                assertEquals(arr.hashCode(), copy.hashCode())
                assertNotEquals(arr.rawAddress, copy.rawAddress)
                copy[0] = 'H'.code.toUByte()
                assertNotEquals(arr, copy)
                assertEquals('h'.code.toUByte(), arr[0])
                assertEquals('H'.code.toUByte(), copy[0])
            }
        }

        RustArray.zeroed(4, PrimitiveLayouts.U32).use { z ->
            assertEquals(listOf(0u, 0u, 0u, 0u), z.toList())
        }

        RustArray.filled(5, 0x5Au.toUByte(), PrimitiveLayouts.U8).use { f ->
            assertEquals(List(5) { 0x5Au.toUByte() }, f.toList())
        }

        RustArray.of(PrimitiveLayouts.I32, 10, 20, 30).use { a ->
            assertEquals(listOf(10, 20, 30), a.toList())
        }

        RustArray.allocate(4u.toUsize(), PrimitiveLayouts.I32) { idx -> idx.toInt() * 10 }.use { alloc ->
            assertEquals(listOf(0, 10, 20, 30), alloc.toList())
        }

        withStackFrame { frame ->
            val stackArr = RustArray.fromStackFrame(frame, 3u.toUsize(), PrimitiveLayouts.U16) { (it.toInt() + 1).toUShort() }
            assertEquals(listOf(1u.toUShort(), 2u.toUShort(), 3u.toUShort()), stackArr.toList())
            stackArr.disarmCleaner()
            stackArr.close()
        }
    }

    @Test
    fun sliceRefAndSliceMutOperationsAndOwnerPin() {
        RustArray.fromUtf8("abcdef").use { arr ->
            val sub = arr[Range(1u.toUsize(), 5u.toUsize())]
            assertEquals(arr.rawAddress + 1L, sub.rawAddress)
            assertEquals(4u.toUsize(), sub.len())
            assertEquals('b'.code.toUByte(), sub.first())
            assertEquals('e'.code.toUByte(), sub.last())
            assertTrue(sub.contains('c'.code.toUByte()))
            assertFalse(sub.contains('a'.code.toUByte()))
            assertEquals(arr[RangeFrom(2u.toUsize())], SliceRef.staticBytes("cdef"))
            assertEquals(arr[RangeTo(3u.toUsize())], SliceRef.staticBytes("abc"))
            assertEquals(arr[RangeToInclusive(2u.toUsize())], SliceRef.staticBytes("abc"))
            assertEquals(arr[RangeInclusive.new(1u.toUsize(), 3u.toUsize())], SliceRef.staticBytes("bcd"))
            assertEquals(arr[RangeFull()], SliceRef.staticBytes("abcdef"))
            assertEquals(arr[2..4], SliceRef.staticBytes("cde"))
            assertNull(arr.getChecked(99u.toUsize()))
            assertNull(arr.getChecked(Range(2u.toUsize(), 99u.toUsize())))
            assertEquals(arr.asSliceRef(), arr.asSlice())

            val prefix = SliceRef.staticBytes("ab")
            val suffix = SliceRef.staticBytes("ef")
            assertTrue(arr.startsWith(prefix))
            assertTrue(arr.endsWith(suffix))
            assertEquals(SliceRef.staticBytes("cdef"), arr.stripPrefix(prefix))
            assertEquals(SliceRef.staticBytes("abcd"), arr.stripSuffix(suffix))

            val mutSub = arr.sliceMut(1..3)
            mutSub.fill('X'.code.toUByte())
            assertEquals(SliceRef.staticBytes("aXXXef"), arr.asSliceRef())

            arr.reverse()
            assertEquals(SliceRef.staticBytes("feXXXa"), arr.asSliceRef())
            arr.swap(0u.toUsize(), 5u.toUsize())
            assertEquals(SliceRef.staticBytes("aeXXXf"), arr.asSliceRef())
            arr.copyWithin(0u.toUsize(), 2u.toUsize(), 4u.toUsize())
            assertEquals(SliceRef.staticBytes("aeXXae"), arr.asSliceRef())

            val ptrRange = arr.asPtrRange()
            assertEquals(arr.rawAddress + 6L, ptrRange.end.rawAddress)
            assertEquals(arr.rawAddress + 6L, arr.asMutPtrRange().end.rawAddress)

            assertEquals(arr.rawAddress, SliceRef.fromRawParts(arr.asPtr(), arr.len(), PrimitiveLayouts.U8).rawAddress)
            assertEquals(arr.rawAddress, SliceMut.fromRawPartsMut(arr.asMutPtr(), arr.len(), PrimitiveLayouts.U8).rawAddress)
        }

        val s1 = SliceRef.staticBytes("cached-literal")
        val s2 = SliceRef.staticBytes("cached-literal")
        assertSame(s1, s2)
        assertEquals(SliceRef.empty(PrimitiveLayouts.U8), SliceRef.staticBytes(""))
    }

    @Test
    fun nativeSliceIteratorsAndChunksAreZeroCopy() {
        RustArray.of(PrimitiveLayouts.U8, 1u, 2u, 3u, 4u, 5u).use { arr ->
            val iter = arr.nativeIter()
            assertEquals(1u.toUByte(), iter.next())
            assertEquals(5u.toUByte(), iter.nextBack())
            assertEquals(3u.toUsize(), iter.len())
            assertEquals(listOf(2u.toUByte(), 3u.toUByte(), 4u.toUByte()), iter.asSlice().toList())

            assertEquals(3, arr.chunks(2u.toUsize()).toList().size)
            val exact = arr.chunksExact(2u.toUsize())
            assertEquals(2, exact.toList().size)
            assertEquals(listOf(5u.toUByte()), exact.remainder().toList())

            val exactMut = arr.chunksExactMut(2u.toUsize())
            val rem = exactMut.intoRemainder()
            rem[0] = 99u.toUByte()
            assertEquals(99u.toUByte(), arr[4])

            val rchunks = arr.rchunks(2u.toUsize()).toList()
            assertEquals(listOf(4u.toUByte(), 99u.toUByte()), rchunks[0].toList())
            assertEquals(listOf(1u.toUByte()), rchunks[2].toList())

            val windows = arr.windows(3u.toUsize()).toList()
            assertEquals(3, windows.size)
            assertEquals(listOf(2u.toUByte(), 3u.toUByte(), 4u.toUByte()), windows[1].toList())
        }
    }

    @Test
    fun rustArrayTypeLayoutVecAndIoSliceIntegration() {
        val arrayLayout = RustArray.typeLayout(PrimitiveLayouts.U8, 4)
        val structLayout =
            StructLayout.compute(
                name = "PacketHeader",
                fields =
                    listOf(
                        FieldSpec("magic", arrayLayout.sizeBytes, arrayLayout.alignBytes),
                        FieldSpec("version", PrimitiveLayouts.U32.sizeBytes, PrimitiveLayouts.U32.alignBytes),
                    ),
                repr = ReprKind.C,
            )
        withStackFrame { frame ->
            val ptr = frame.allocStructZeroed(structLayout)
            RustArray.fromUtf8("HTTP").use { magic ->
                arrayLayout.writeNative(ptr.rawAddress + structLayout.offsetOf("magic"), magic)
            }
            PrimitiveLayouts.U32.writeNative(ptr.rawAddress + structLayout.offsetOf("version"), 2u)
            arrayLayout.readNative(ptr.rawAddress + structLayout.offsetOf("magic")).use { loaded ->
                assertEquals(SliceRef.staticBytes("HTTP"), loaded)
            }
            assertEquals(2u, PrimitiveLayouts.U32.readNative(ptr.rawAddress + structLayout.offsetOf("version")))
        }

        RustArray.fromUtf8("bytes").use { src ->
            val v = Vec.from(src, PrimitiveLayouts.U8)
            v.use { vec ->
                assertEquals(src.asSliceRef(), vec.asSliceRef())
                vec.extendFromSliceRef(SliceRef.staticBytes("!"))
                assertEquals(SliceRef.staticBytes("bytes!"), vec.asSliceRef())
                assertEquals(vec.asSliceRef(), vec.asSliceRef().toVec().asSliceRef())
                assertTrue(vec.spareCapacitySliceMut().len() >= 0u.toUsize())
                val io = IoSlice.fromSliceRef(vec.asSliceRef())
                assertEquals(SliceRef.staticBytes("bytes!"), io.asSliceRef())
                val ioMut = IoSliceMut.fromSliceMut(vec.asSliceMut())
                ioMut.asSliceMut()[5] = '?'.code.toUByte()
                assertEquals(SliceRef.staticBytes("bytes?"), vec.asSliceRef())
            }
        }
    }

    @Test
    fun systemAllocatorAndProcessAbortWork() {
        val sys = System()
        val layout = Layout.fromSizeAlignUnchecked(16u.toUsize(), 8u.toUsize())
        val p = sys.allocZeroed(layout)
        assertTrue(p.rawAddress != 0L)
        assertEquals(0uL, PrimitiveLayouts.U64.readNative(p.rawAddress))
        PrimitiveLayouts.U64.writeNative(p.rawAddress, 0xCAFEBABE_12345678uL)
        val p2 = sys.realloc(p, layout, 32u.toUsize())
        assertTrue(p2.rawAddress != 0L)
        assertEquals(0xCAFEBABE_12345678uL, PrimitiveLayouts.U64.readNative(p2.rawAddress))
        sys.dealloc(p2, Layout.fromSizeAlignUnchecked(32u.toUsize(), 8u.toUsize()))

        assertFailsWith<Error> {
            abort()
        }
    }
}
