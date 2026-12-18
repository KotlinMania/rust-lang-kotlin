@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.manuallydrop.ManuallyDrop
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.asByteSlice
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.asByteSliceMut
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.sliceAssumeInitMut
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.sliceAssumeInitRef
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.writeCopyOfSlice
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.writeFilled
import io.github.kotlinmania.rustlang.core.mem.withStackFrame
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.ptr.nonnull.asUninitSlice
import io.github.kotlinmania.rustlang.core.ptr.nonnull.asUninitSliceMut
import io.github.kotlinmania.rustlang.core.ptr.nonnull.len
import io.github.kotlinmania.rustlang.core.ptr.nonnull.sliceFromRawParts
import io.github.kotlinmania.rustlang.core.toIsize
import io.github.kotlinmania.rustlang.core.toUsize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class MemPtrDropCounter(
    var drops: Int = 0,
) : Drop {
    override fun drop() {
        drops += 1
    }
}

class RustKernelMemPtrTest {
    @Test
    fun manuallyDropNativeBackedAndDropControl() {
        // Real native memory backing + zero GC fallback
        ManuallyDrop.new(0x12345678, PrimitiveLayouts.I32).use { md ->
            assertNotEquals(0L, md.asRawPtr().rawAddress)
            assertEquals(0x12345678, md.value)
            assertEquals(0x12345678, md.asRef().read())
            md.asMutRef().write(0x76543210)
            assertEquals(0x76543210, PrimitiveLayouts.I32.readNative(md.asRawPtr().rawAddress))
            assertEquals(0x76543210, ManuallyDrop.intoInner(md))

            md.clone().use { copy ->
                assertNotEquals(md.asRawPtr().rawAddress, copy.asRawPtr().rawAddress)
                assertEquals(0x76543210, copy.value)
            }
        }

        // Stack-frame projection + transparent aliasing
        withStackFrame { frame ->
            val stackRef = frame.alloc(PrimitiveLayouts.RUST_CHAR, RustChar(0x1F600u))
            val md = ManuallyDrop.fromMutRef(stackRef)
            assertEquals(stackRef.rawAddress, md.asRawPtr().rawAddress)
            md.value = RustChar('Z'.code.toUInt())
            assertEquals(RustChar('Z'.code.toUInt()), stackRef.read())
        }

        // Manual Drop invocation via NativeHandleTypeLayout (still real 8B native slot!)
        val counter = MemPtrDropCounter()
        ManuallyDrop.new(counter).use { md ->
            assertNotEquals(0L, md.asRawPtr().rawAddress)
            assertEquals(0, counter.drops)
            ManuallyDrop.drop(md)
            assertEquals(1, counter.drops)
        }

        // UnresolvedTypeLayout must fail loud
        assertFailsWith<IllegalArgumentException> {
            ManuallyDrop.new(42, UnresolvedTypeLayout())
        }
    }

    @Test
    fun maybeUninitNativeZeroedPointerInitAndSliceOps() {
        // zeroed() reads genuine zeroed native bytes
        MaybeUninit.zeroed(PrimitiveLayouts.I32).use { z ->
            assertNotEquals(0L, z.asPtr().rawAddress)
            assertEquals(0, z.assumeInit())
        }

        // uninit() initialized through raw asMutPtr() is immediately visible via assumeInit()
        MaybeUninit.uninit(PrimitiveLayouts.U64).use { u ->
            assertNotEquals(0L, u.asMutPtr().rawAddress)
            PrimitiveLayouts.U64.writeNative(u.asMutPtr().rawAddress, 0xCAFEBABE12345678uL)
            assertEquals(0xCAFEBABE12345678uL, u.assumeInit())
            assertEquals(0xCAFEBABE12345678uL, u.assumeInitRead())
            assertEquals(0xCAFEBABE12345678uL, u.assumeInitRefPtr().read())
            u.assumeInitMutRef().write(0x0102030405060708uL)
            assertEquals(0x0102030405060708uL, u.assumeInit())

            // Byte view reflects exact little-endian representation
            val bytes = u.asByteSlice()
            assertEquals(8.toUsize(), bytes.len)
            assertEquals(0x08u.toUByte(), bytes[0.toUsize()])
            assertEquals(0x01u.toUByte(), bytes[7.toUsize()])

            u.asByteSliceMut()[0.toUsize()] = 0xFFu
            assertEquals(0x01020304050607FFuL, u.assumeInit())

            u.clone().use { copy ->
                assertNotEquals(u.asPtr().rawAddress, copy.asPtr().rawAddress)
                assertEquals(0x01020304050607FFuL, copy.assumeInit())
            }
        }

        // Stack-frame MaybeUninit slice ops: allocSliceUninitIn, writeCopyOfSlice, writeFilled, sliceAssumeInit*
        withStackFrame { frame ->
            val src = frame.allocSlice(PrimitiveLayouts.I32, 5) { (it + 1) * 10 }
            val dstUninit = MaybeUninit.allocSliceUninitIn(frame, 5, PrimitiveLayouts.I32)
            assertEquals(20.toUsize(), dstUninit.asByteSlice().len)
            val initMut = dstUninit.writeCopyOfSlice(src.asSliceRef())
            assertEquals(listOf(10, 20, 30, 40, 50), initMut.toList())
            assertEquals(listOf(10, 20, 30, 40, 50), dstUninit.asSliceRef().sliceAssumeInitRef(PrimitiveLayouts.I32).toList())

            val fillUninit = MaybeUninit.allocSliceZeroedIn(frame, 4, PrimitiveLayouts.U8)
            assertEquals(listOf<UByte>(0u, 0u, 0u, 0u), fillUninit.sliceAssumeInitMut(PrimitiveLayouts.U8).toList())
            val filled = fillUninit.writeFilled(0xABu.toUByte(), PrimitiveLayouts.U8)
            assertEquals(listOf<UByte>(0xABu, 0xABu, 0xABu, 0xABu), filled.toList())
            fillUninit.asByteSliceMut()[1.toUsize()] = 0xCDu
            assertEquals(0xCDu.toUByte(), filled[1.toUsize()])
        }

        // UnresolvedTypeLayout must fail loud
        assertFailsWith<IllegalArgumentException> {
            MaybeUninit.uninit<Int>(UnresolvedTypeLayout())
        }
    }

    @Test
    fun nonNullTypedRefSliceNeonCopyAndUninitProjection() {
        assertNull(NonNull.new(MutPtr(0L)))
        val danglingU64 = NonNull.dangling(PrimitiveLayouts.U64)
        assertTrue(danglingU64.isAlignedTo(8.toUsize()))

        withStackFrame { frame ->
            val src = frame.allocSlice(PrimitiveLayouts.I32, 6) { it + 100 }
            val dst = frame.allocSlice(PrimitiveLayouts.I32, 6) { 0 }

            val srcNn = NonNull.fromSliceMut(src)
            val dstNn = NonNull.fromSliceMut(dst)
            assertEquals(6.toUsize(), srcNn.len())
            assertEquals(src.rawAddress, srcNn.asPtr().rawAddress)
            assertEquals(6.toUsize(), srcNn.asSliceRef(PrimitiveLayouts.I32).len)

            // NEON copyToNonoverlapping
            srcNn.copyToNonoverlapping(dstNn, 6.toUsize(), PrimitiveLayouts.I32)
            assertEquals(listOf(100, 101, 102, 103, 104, 105), dst.toList())

            // Pointer arithmetic + read/write/replace/swap
            val elem2 = dstNn.add(2.toUsize(), PrimitiveLayouts.I32)
            assertEquals(2.toIsize(), elem2.offsetFrom(dstNn, PrimitiveLayouts.I32))
            assertEquals(2.toUsize(), elem2.offsetFromUnsigned(dstNn, PrimitiveLayouts.I32))
            assertEquals(8.toIsize(), elem2.byteOffsetFrom(dstNn))
            assertEquals(102, elem2.read(PrimitiveLayouts.I32))
            assertEquals(102, elem2.replace(202, PrimitiveLayouts.I32))
            assertEquals(202, dst[2.toUsize()])

            val elem4 = dstNn.add(4.toUsize(), PrimitiveLayouts.I32)
            elem2.swap(elem4, PrimitiveLayouts.I32)
            assertEquals(104, dst[2.toUsize()])
            assertEquals(202, dst[4.toUsize()])

            // Zero-copy typed ref & uninit ref projections
            val typedMut = elem2.asTypedMutRef(PrimitiveLayouts.I32)
            typedMut.write(999)
            assertEquals(999, dst[2.toUsize()])
            assertEquals(999, elem2.asTypedRef(PrimitiveLayouts.I32).read())

            val uninitRef = elem4.asUninitMut(PrimitiveLayouts.I32)
            assertEquals(elem4.rawAddress, uninitRef.asMutPtr().rawAddress)
            uninitRef.write(777)
            assertEquals(777, dst[4.toUsize()])

            // Zero-copy sliceFromRawParts + asUninitSlice / asUninitSliceMut (no UnresolvedTypeLayout!)
            val sliceNn = NonNull.sliceFromRawParts(dstNn, 6.toUsize())
            assertEquals(6, sliceNn.asUninitSlice(PrimitiveLayouts.I32).size)
            val uninitMutList = sliceNn.asUninitSliceMut(PrimitiveLayouts.I32)
            uninitMutList[0].write(555)
            assertEquals(555, dst[0.toUsize()])

            // NEON writeBytes
            val byteSlice = frame.allocSlice(PrimitiveLayouts.U8, 24) { 0u }
            val byteNn = NonNull.fromSliceMut(byteSlice)
            byteNn.writeBytes(0x3Cu.toUByte(), 24.toUsize(), PrimitiveLayouts.U8)
            for (i in 0 until 24) {
                assertEquals(0x3Cu.toUByte(), byteSlice[i.toUsize()])
            }

            // tryCastAligned
            val aligned16 = frame.allocRaw(16L, 16L)
            val nnAligned = assertNotNull(NonNull.new(aligned16))
            assertNotNull(nnAligned.tryCastAligned(PrimitiveLayouts.U64))
            assertNull(nnAligned.byteAdd(Usize.ONE).tryCastAligned(PrimitiveLayouts.U64))

            // UnresolvedTypeLayout must fail loud
            assertFailsWith<IllegalArgumentException> {
                dstNn.read<Int>(UnresolvedTypeLayout())
            }
        }
    }
}
