// rust-kotlin: manual
package io.github.kotlinmania.rustlang

import io.github.kotlinmania.rustlang.alloc.boxed.Box
import io.github.kotlinmania.rustlang.alloc.boxed.assumeInit
import io.github.kotlinmania.rustlang.alloc.boxed.fromRaw
import io.github.kotlinmania.rustlang.alloc.boxed.intoRaw
import io.github.kotlinmania.rustlang.alloc.boxed.new
import io.github.kotlinmania.rustlang.alloc.boxed.newUninit
import io.github.kotlinmania.rustlang.alloc.boxed.newUninitSlice
import io.github.kotlinmania.rustlang.alloc.boxed.newZeroed
import io.github.kotlinmania.rustlang.alloc.boxed.newZeroedSlice
import io.github.kotlinmania.rustlang.alloc.boxed.write
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.VecDeque
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.fromVecDequeTA
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.fromVecTA
import io.github.kotlinmania.rustlang.alloc.rawvec.RawVec
import io.github.kotlinmania.rustlang.alloc.rawvec.new
import io.github.kotlinmania.rustlang.alloc.rawvec.withCapacity
import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.fromFn
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.alloc.vec.withCapacity
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU64
import io.github.kotlinmania.rustlang.core.mem.FieldSpec
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.ReprKind
import io.github.kotlinmania.rustlang.core.mem.StructLayout
import io.github.kotlinmania.rustlang.core.mem.StructTypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.toUsize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private data class NativePoint2D(
    val x: Int,
    val y: ULong,
) {
    companion object {
        val STRUCT_LAYOUT: StructLayout =
            StructLayout.compute(
                name = "NativePoint2D",
                fields =
                    listOf(
                        FieldSpec("x", 4L, 4L),
                        FieldSpec("y", 8L, 8L),
                    ),
                repr = ReprKind.C,
            )

        val TYPE_LAYOUT: StructTypeLayout<NativePoint2D> =
            StructTypeLayout(
                structLayout = STRUCT_LAYOUT,
                reader = { addr ->
                    NativePoint2D(
                        x = kmLoadU32(addr + STRUCT_LAYOUT.offsetOf("x")).toInt(),
                        y = kmLoadU64(addr + STRUCT_LAYOUT.offsetOf("y")),
                    )
                },
                writer = { addr, value ->
                    kmStoreU32(addr + STRUCT_LAYOUT.offsetOf("x"), value.x.toUInt())
                    kmStoreU64(addr + STRUCT_LAYOUT.offsetOf("y"), value.y)
                },
            )
    }
}

private class AllocDropSpy(
    val id: Int,
    val log: MutableList<Int>,
) : Drop {
    override fun drop() {
        log.add(id)
    }

    override fun close() {
        drop()
    }
}

class RustKernelAllocTest {
    @Test
    fun rawVecAndVecRejectUnresolvedAndSupportZstPrimitivesStructsAndHandles() {
        assertFailsWith<IllegalArgumentException> {
            RawVec.new(UnresolvedTypeLayout<Int>())
        }
        assertFailsWith<IllegalArgumentException> {
            Vec.new(UnresolvedTypeLayout<Int>())
        }

        // ZST Vec<Unit>: zero allocation, infinite capacity (Usize.MAX)
        val zstVec = Vec.new(PrimitiveLayouts.UNIT)
        assertEquals(Usize.MAX, zstVec.capacity())
        zstVec.push(Unit)
        zstVec.push(Unit)
        assertEquals(2.toUsize(), zstVec.len())
        assertEquals(listOf(Unit, Unit), zstVec.asSlice())
        assertEquals(Unit, zstVec.pop())
        zstVec.drop()

        // Native Byte Vec with NEON memset/memcmp/memcpy
        val bytes = Vec.fromElem(0xABu.toUByte(), 64.toUsize(), PrimitiveLayouts.U8)
        assertEquals(64.toUsize(), bytes.len())
        assertNotEquals(0L, bytes.asPtr().rawAddress)
        val sliceRef = bytes.asSliceRef()
        assertEquals(64L, sliceRef.byteLength)
        assertEquals(0xABu.toUByte(), sliceRef[0.toUsize()])
        assertEquals(0xABu.toUByte(), sliceRef[63.toUsize()])
        val bytesClone = bytes.clone()
        assertTrue(bytes.eq(bytesClone))
        assertEquals(Ordering.Equal, bytes.cmp(bytesClone))
        bytes.asSliceMut()[10.toUsize()] = 0xACu.toUByte()
        assertFalse(bytes.eq(bytesClone))
        assertEquals(Ordering.Greater, bytes.cmp(bytesClone))
        bytes.drop()
        bytesClone.drop()

        // StructTypeLayout Vec (16-byte aligned repr(C) struct)
        val pts = Vec.withCapacity(4.toUsize(), NativePoint2D.TYPE_LAYOUT)
        assertEquals(16L, NativePoint2D.STRUCT_LAYOUT.sizeBytes)
        assertEquals(8L, NativePoint2D.STRUCT_LAYOUT.alignBytes)
        pts.push(NativePoint2D(1, 100uL))
        pts.push(NativePoint2D(2, 200uL))
        pts.push(NativePoint2D(3, 300uL))
        pts.insert(1.toUsize(), NativePoint2D(99, 999uL))
        assertEquals(
            listOf(
                NativePoint2D(1, 100uL),
                NativePoint2D(99, 999uL),
                NativePoint2D(2, 200uL),
                NativePoint2D(3, 300uL),
            ),
            pts.asSlice(),
        )
        val removed = pts.remove(1.toUsize())
        assertEquals(NativePoint2D(99, 999uL), removed)
        val tail = pts.splitOff(1.toUsize())
        assertEquals(listOf(NativePoint2D(1, 100uL)), pts.asSlice())
        assertEquals(listOf(NativePoint2D(2, 200uL), NativePoint2D(3, 300uL)), tail.asSlice())
        pts.append(tail)
        assertEquals(0.toUsize(), tail.len())
        assertEquals(3.toUsize(), pts.len())
        pts.reverse()
        assertEquals(NativePoint2D(3, 300uL), pts[0.toUsize()])
        val drained = pts.drain(0.toUsize() until 2.toUsize())
        assertEquals(2.toUsize(), drained.len())
        assertEquals(1.toUsize(), pts.len())
        pts.drop()
        tail.drop()
        drained.drop()

        // NativeHandleTypeLayout Vec + Drop semantics
        val dropLog = mutableListOf<Int>()
        val handleLayout = NativeHandleTypeLayout<AllocDropSpy>("AllocDropSpy")
        val spies = Vec.fromFn(4.toUsize(), { i -> AllocDropSpy(i.toCount(), dropLog) }, handleLayout)
        assertEquals(4.toUsize(), spies.len())
        spies.truncate(2.toUsize())
        assertEquals(listOf(3, 2), dropLog)
        spies.drop()
        assertEquals(listOf(3, 2, 0, 1), dropLog)

        // Vec<Vec<Int>> via real 24-byte Vec.typeLayout
        assertEquals(24L, Vec.STRUCT_LAYOUT.sizeBytes)
        val vecLayout = Vec.typeLayout(PrimitiveLayouts.I32)
        val nested = Vec.new(vecLayout)
        nested.push(Vec.from(listOf(10, 20), PrimitiveLayouts.I32))
        nested.push(Vec.from(listOf(30, 40, 50), PrimitiveLayouts.I32))
        assertEquals(2.toUsize(), nested.len())
        assertEquals(listOf(10, 20), nested[0.toUsize()].asSlice())
        assertEquals(listOf(30, 40, 50), nested[1.toUsize()].asSlice())
        nested.drop()
    }

    @Test
    fun boxZeroFallbackNativeMemoryUninitZeroedMapAndSlice() {
        assertFailsWith<IllegalArgumentException> {
            Box.new(42, UnresolvedTypeLayout())
        }

        val uninit = Box.newUninit(PrimitiveLayouts.I64)
        val initialized = Box.write(uninit, 0x0123_4567_89AB_CDEFL)
        assertEquals(0x0123_4567_89AB_CDEFL, initialized.deref())
        assertNotEquals(0L, Box.asPtr(initialized).rawAddress)

        // Reuse allocation via Box.map (I64 -> U64 same size/align)
        val origAddr = Box.asPtr(initialized).rawAddress
        val mapped = Box.map(initialized, { v -> v.toULong() }, PrimitiveLayouts.I64, PrimitiveLayouts.U64)
        assertEquals(origAddr, Box.asPtr(mapped).rawAddress)
        assertEquals(0x0123_4567_89AB_CDEFuL, mapped.deref())
        val raw = Box.intoRaw(mapped)
        val restored = Box.fromRaw(raw, PrimitiveLayouts.U64)
        assertEquals(0x0123_4567_89AB_CDEFuL, Box.intoInner(restored))

        // Zeroed box
        val zeroed = Box.newZeroed(PrimitiveLayouts.I32).assumeInit()
        assertEquals(0, zeroed.deref())
        zeroed.drop()

        // Zeroed & Uninit boxed slice backed by real native memory
        val zeroSlice = Box.newZeroedSlice(5.toUsize(), PrimitiveLayouts.U32).assumeInit()
        assertEquals(listOf(0u, 0u, 0u, 0u, 0u), zeroSlice.deref())
        zeroSlice.drop()

        val uninitSlice = Box.newUninitSlice(3.toUsize(), PrimitiveLayouts.I32)
        val elems = uninitSlice.deref()
        elems[0].write(11)
        elems[1].write(22)
        elems[2].write(33)
        val initSlice = uninitSlice.assumeInit()
        assertEquals(listOf(11, 22, 33), initSlice.deref())
        initSlice.drop()

        // ZST Box<Unit>
        val zstBox = Box.new(Unit, PrimitiveLayouts.UNIT)
        assertEquals(Unit, zstBox.deref())
        zstBox.drop()

        // NativeHandleTypeLayout Box<String>
        val strBox = Box.new("kernel-handle", NativeHandleTypeLayout("String"))
        assertNotEquals(0L, Box.asPtr(strBox).rawAddress)
        assertEquals("kernel-handle", strBox.deref())
        strBox.drop()
    }

    @Test
    fun rustAllocStringNativeUtf8NeonAndInPlaceMutators() {
        assertEquals(24L, RustAllocString.STRUCT_LAYOUT.sizeBytes)
        val s = RustAllocString.from("hello")
        assertTrue(s.isAscii())
        assertEquals(1.toUsize(), s.findByte('e'.code.toUByte()))
        assertNull(s.findByte('z'.code.toUByte()))

        s.pushStr(" world")
        assertEquals("hello world", s.asStr())
        s.push(RustChar(0x1F600u)) // 😀 (4 UTF-8 bytes)
        assertFalse(s.isAscii())
        assertEquals(15.toUsize(), s.len())
        assertEquals(RustChar(0x1F600u), s.pop())
        assertTrue(s.isAscii())

        s.insertStr(5.toUsize(), ",")
        assertEquals("hello, world", s.asStr())
        s.replaceRange(0.toUsize() until 5.toUsize(), "hi")
        assertEquals("hi, world", s.asStr())

        // In-place retain with multi-byte UTF-8
        s.push(RustChar(0x1F600u))
        s.retain { ch -> ch.value == 0x1F600u || ch.value == 'h'.code.toUInt() || ch.value == 'i'.code.toUInt() }
        assertEquals(6.toUsize(), s.len())
        assertEquals(RustChar(0x1F600u), s.removeChar(2.toUsize()))
        assertEquals("hi", s.asStr())

        val copy = s.clone()
        assertTrue(s.eq(copy))
        assertEquals(Ordering.Equal, s.cmp(copy))
        s.drop()
        copy.drop()
    }

    @Test
    fun vecDequeNativeRingBufferContiguousSplitAndVecRoundTrip() {
        val dq = VecDeque.withCapacity(4.toUsize(), PrimitiveLayouts.I32)
        dq.pushBack(2)
        dq.pushBack(3)
        dq.pushFront(1)
        dq.pushFront(0)
        assertEquals(4.toUsize(), dq.len())
        assertEquals(0, dq.get(0.toUsize()))
        assertEquals(3, dq.get(3.toUsize()))

        val (frontRef, backRef) = dq.asSliceRefs()
        assertEquals(4.toUsize(), frontRef.len + backRef.len)

        val contig = dq.makeContiguous()
        assertEquals(listOf(0, 1, 2, 3), contig.toList())
        assertTrue(dq.isContiguous())

        val right = dq.splitOff(2.toUsize())
        assertEquals(listOf(0, 1), dq.asSlices().first.toList())
        assertEquals(listOf(2, 3), right.asSlices().first.toList())

        dq.append(right)
        assertEquals(4.toUsize(), dq.len())
        assertEquals(0.toUsize(), right.len())

        dq.swap(0.toUsize(), 3.toUsize())
        assertEquals(3, dq.get(0.toUsize()))
        assertEquals(0, dq.get(3.toUsize()))

        // O(1) VecDeque <-> Vec roundtrip preserving allocation
        val vec = fromVecTA(dq)
        assertEquals(listOf(3, 1, 2, 0), vec.asSlice())
        val dq2 = fromVecDequeTA(vec)
        assertEquals(4.toUsize(), dq2.len())
        assertEquals(3, dq2.popFront())
        assertEquals(0, dq2.popBack())
        dq2.drop()
        right.drop()

        // RawVec withCapacity check
        val rv = RawVec.withCapacity(8.toUsize(), PrimitiveLayouts.U64)
        assertEquals(8.toUsize(), rv.capacity())
        rv.drop()
    }

    @Test
    fun vecAsSliceAndSubListRetainBackingBytes() {
        val slice: List<UByte> =
            run {
                val vec = Vec.from(listOf<UByte>(11u, 22u, 33u, 44u, 55u, 66u), PrimitiveLayouts.U8)
                vec.asSlice()
            }
        val sub = slice.subList(1, 5)
        assertEquals(listOf<UByte>(22u, 33u, 44u, 55u), sub)
    }
}
