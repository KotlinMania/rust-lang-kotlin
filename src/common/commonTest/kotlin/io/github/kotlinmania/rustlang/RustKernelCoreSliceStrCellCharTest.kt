@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang

import io.github.kotlinmania.rustlang.core.I128
import io.github.kotlinmania.rustlang.core.U128
import io.github.kotlinmania.rustlang.core.cell.Cell
import io.github.kotlinmania.rustlang.core.cell.RefCell
import io.github.kotlinmania.rustlang.core.cell.UnsafeCell
import io.github.kotlinmania.rustlang.core.cell.once.NativeOnceCell
import io.github.kotlinmania.rustlang.core.char.MAX_SCALAR
import io.github.kotlinmania.rustlang.core.char.OptionRustCharCell
import io.github.kotlinmania.rustlang.core.char.REPLACEMENT_SCALAR
import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.char.RustCharCell
import io.github.kotlinmania.rustlang.core.char.methods.EscapeDebugExtArgs
import io.github.kotlinmania.rustlang.core.char.methods.eqIgnoreAsciiCase
import io.github.kotlinmania.rustlang.core.char.methods.escapeDebugExt
import io.github.kotlinmania.rustlang.core.char.methods.isAscii
import io.github.kotlinmania.rustlang.core.char.methods.makeAsciiLowercase
import io.github.kotlinmania.rustlang.core.char.methods.makeAsciiUppercase
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU32
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.withStackFrame
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.alignTo
import io.github.kotlinmania.rustlang.core.slice.alignToMut
import io.github.kotlinmania.rustlang.core.slice.binarySearchBy
import io.github.kotlinmania.rustlang.core.slice.chunks
import io.github.kotlinmania.rustlang.core.slice.chunksExact
import io.github.kotlinmania.rustlang.core.slice.chunksExactMut
import io.github.kotlinmania.rustlang.core.slice.chunksMut
import io.github.kotlinmania.rustlang.core.slice.cmp.cmpBytes
import io.github.kotlinmania.rustlang.core.slice.cmp.cmpSlice
import io.github.kotlinmania.rustlang.core.slice.cmp.containsByte
import io.github.kotlinmania.rustlang.core.slice.cmp.eqBytes
import io.github.kotlinmania.rustlang.core.slice.cmp.eqSlice
import io.github.kotlinmania.rustlang.core.slice.cmp.sliceContainsRustChar
import io.github.kotlinmania.rustlang.core.slice.copyWithin
import io.github.kotlinmania.rustlang.core.slice.elementOffset
import io.github.kotlinmania.rustlang.core.slice.endsWithBytes
import io.github.kotlinmania.rustlang.core.slice.fill
import io.github.kotlinmania.rustlang.core.slice.findByte
import io.github.kotlinmania.rustlang.core.slice.firstMutRef
import io.github.kotlinmania.rustlang.core.slice.firstRef
import io.github.kotlinmania.rustlang.core.slice.isAsciiBytes
import io.github.kotlinmania.rustlang.core.slice.lastMutRef
import io.github.kotlinmania.rustlang.core.slice.lastRef
import io.github.kotlinmania.rustlang.core.slice.memchr.memchr
import io.github.kotlinmania.rustlang.core.slice.memchr.memrchr
import io.github.kotlinmania.rustlang.core.slice.partitionPoint
import io.github.kotlinmania.rustlang.core.slice.raw.fromMut
import io.github.kotlinmania.rustlang.core.slice.raw.fromRef
import io.github.kotlinmania.rustlang.core.slice.raw.sliceFromRawParts
import io.github.kotlinmania.rustlang.core.slice.raw.sliceFromRawPartsMut
import io.github.kotlinmania.rustlang.core.slice.reverse
import io.github.kotlinmania.rustlang.core.slice.rotateLeft
import io.github.kotlinmania.rustlang.core.slice.rotateRight
import io.github.kotlinmania.rustlang.core.slice.splitAt
import io.github.kotlinmania.rustlang.core.slice.splitAtMut
import io.github.kotlinmania.rustlang.core.slice.splitFirstMut
import io.github.kotlinmania.rustlang.core.slice.splitLast
import io.github.kotlinmania.rustlang.core.slice.startsWithBytes
import io.github.kotlinmania.rustlang.core.slice.stripPrefixBytes
import io.github.kotlinmania.rustlang.core.slice.stripSuffixBytes
import io.github.kotlinmania.rustlang.core.slice.subsliceRange
import io.github.kotlinmania.rustlang.core.slice.swap
import io.github.kotlinmania.rustlang.core.slice.windows
import io.github.kotlinmania.rustlang.core.str.StrMut
import io.github.kotlinmania.rustlang.core.str.StrRef
import io.github.kotlinmania.rustlang.core.str.error.Utf8Error
import io.github.kotlinmania.rustlang.core.str.fromUtf8
import io.github.kotlinmania.rustlang.core.str.fromUtf8Mut
import io.github.kotlinmania.rustlang.core.str.rustScalars
import io.github.kotlinmania.rustlang.core.toUsize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RustKernelCoreSliceStrCellCharTest {
    @Test
    fun rustCharCellNicheAndEncodingParity() {
        assertEquals(0x10FFFFu, MAX_SCALAR.value)
        assertEquals(0xFFFDu, REPLACEMENT_SCALAR.value)

        withStackFrame { frame ->
            val charPtr = frame.allocRaw(RustChar.SIZE_BYTES, RustChar.ALIGN_BYTES)
            val cell = RustCharCell(charPtr.rawAddress)
            assertTrue(cell.isAligned())

            // Boundary scalars across all 4 UTF-8 lengths
            val samples = listOf(0x0u, 0x7Fu, 0x80u, 0x7FFu, 0x800u, 0xD7FFu, 0xE000u, 0xFFFDu, 0xFFFFu, 0x10000u, 0x1F600u, 0x10FFFFu)
            for (cp in samples) {
                cell.writeU32(cp)
                assertEquals(cp, kmLoadU32(charPtr.rawAddress))
                assertEquals(cp, cell.readU32())
            }

            // Supplementary scalar fails explicitly on UTF-16 BMP Char conversion
            cell.writeU32(0x1F600u)
            assertNull(cell.readBmpCharOrNull())
            assertFailsWith<IllegalArgumentException> {
                cell.readBmpCharOrThrow()
            }
            assertEquals("\\u{1f600}", cell.read().escapeUnicode())
            assertEquals("\\u{1f600}", cell.read().escapeDebugExt(EscapeDebugExtArgs()))

            // Reject all 2,048 surrogates and out-of-range code points on raw memory read
            for (surrogate in 0xD800u..0xDFFFu) {
                kmStoreU32(charPtr.rawAddress, surrogate)
                assertFailsWith<IllegalArgumentException> { cell.read() }
            }
            for (bad in listOf(0x110000u, 0x110001u, 0xFFFFFFFEu, 0xFFFFFFFFu)) {
                kmStoreU32(charPtr.rawAddress, bad)
                assertFailsWith<IllegalArgumentException> { cell.read() }
            }

            // Option<char> 4-byte niche aligned to rustc 1.99.0 (0xFFFF_FFFF)
            val optPtr = frame.allocRaw(RustChar.SIZE_BYTES, RustChar.ALIGN_BYTES)
            val optCell = OptionRustCharCell(optPtr.rawAddress)
            optCell.write(null)
            assertEquals(0xFFFFFFFFu, kmLoadU32(optPtr.rawAddress))
            assertTrue(optCell.isNone())
            assertFalse(optCell.isSome())
            assertNull(optCell.read())

            optCell.write(RustChar(0x1F600u))
            assertEquals(0x1F600u, kmLoadU32(optPtr.rawAddress))
            assertFalse(optCell.isNone())
            assertTrue(optCell.isSome())
            assertEquals(RustChar(0x1F600u), optCell.read())

            // SliceMut UTF-8 & UTF-16 encoding for 4-byte scalar U+1F600
            val utf8Buf = frame.allocSlice(PrimitiveLayouts.U8, 4) { 0u }
            val writtenUtf8 = RustChar(0x1F600u).encodeUtf8(utf8Buf)
            assertEquals(4.toUsize(), writtenUtf8.len)
            assertEquals(listOf<UByte>(0xF0u, 0x9Fu, 0x98u, 0x80u), writtenUtf8.toList())

            val utf16Buf = frame.allocSlice(PrimitiveLayouts.U16, 2) { 0u }
            val writtenUtf16 = RustChar(0x1F600u).encodeUtf16(utf16Buf)
            assertEquals(2.toUsize(), writtenUtf16.len)
            assertEquals(0xD83Du.toUShort(), writtenUtf16[0.toUsize()])
            assertEquals(0xDE00u.toUShort(), writtenUtf16[1.toUsize()])
            assertEquals(2.toUsize(), RustChar(0x1F600u).lenUtf16())
            assertEquals(1.toUsize(), RustChar('A'.code.toUInt()).lenUtf16())
        }
    }

    @Test
    fun u128AndI128NeonLoadStoreAndBitwiseParity() {
        withStackFrame { frame ->
            val a = U128(0x0123456789ABCDEFuL, 0xFEDCBA9876543210uL)
            val b = U128(0x0F0F0F0F0F0F0F0FuL, 0xF0F0F0F0F0F0F0F0uL)

            assertEquals(U128(a.high and b.high, a.low and b.low), a and b)
            assertEquals(U128(a.high or b.high, a.low or b.low), a or b)
            assertEquals(U128(a.high xor b.high, a.low xor b.low), a xor b)
            assertEquals(U128(a.high.inv(), a.low.inv()), a.inv())

            val ia = I128(-0x1122334455667788L, 0xCAFEBABEDEADBEEFuL)
            val ib = I128(0x0F0F0F0F0F0F0F0FL, 0x00FF00FF00FF00FFuL)
            assertEquals(I128(ia.high and ib.high, ia.low and ib.low), ia and ib)
            assertEquals(I128(ia.high or ib.high, ia.low or ib.low), ia or ib)
            assertEquals(I128(ia.high xor ib.high, ia.low xor ib.low), ia xor ib)
            assertEquals(I128(ia.high.inv(), ia.low.inv()), ia.inv())

            val slot = frame.allocRaw(PrimitiveLayouts.U128.sizeBytes, PrimitiveLayouts.U128.alignBytes)
            assertEquals(0L, slot.rawAddress % 16L)
            a.writeNative(slot.rawAddress)
            assertEquals(a, U128.readNative(slot.rawAddress))
            assertEquals(a, PrimitiveLayouts.U128.readNative(slot.rawAddress))

            val leBytes = frame.allocSlice(PrimitiveLayouts.U8, 16) { 0u }
            a.writeLeSlice(leBytes)
            assertEquals(a, U128.fromLeSlice(leBytes.asSliceRef()))
            assertEquals(0x10u.toUByte(), leBytes[0.toUsize()])
            assertEquals(0x01u.toUByte(), leBytes[15.toUsize()])

            val beBytes = frame.allocSlice(PrimitiveLayouts.U8, 16) { 0u }
            a.writeBeSlice(beBytes)
            assertEquals(a, U128.fromBeSlice(beBytes.asSliceRef()))
            assertEquals(0x01u.toUByte(), beBytes[0.toUsize()])
            assertEquals(0x10u.toUByte(), beBytes[15.toUsize()])

            ia.writeLeSlice(leBytes)
            assertEquals(ia, I128.fromLeSlice(leBytes.asSliceRef()))
            ia.writeBeSlice(beBytes)
            assertEquals(ia, I128.fromBeSlice(beBytes.asSliceRef()))
        }
    }

    @Test
    fun sliceRefAndSliceMutNeonMemchrCmpAlignAndChunksParity() {
        withStackFrame { frame ->
            // Zero-copy fromRef / fromMut pointer identity
            val single = frame.alloc(PrimitiveLayouts.I32, 42)
            val singleSliceMut = fromMut(single)
            assertEquals(1.toUsize(), singleSliceMut.len)
            assertEquals(42, fromRef(single.asRef())[0.toUsize()])
            singleSliceMut[0.toUsize()] = 99
            assertEquals(99, single.read())

            // memchr & memrchr across SIMD & tail lengths
            for (len in listOf(0, 1, 7, 8, 15, 16, 31, 32, 65, 130)) {
                val buf = frame.allocSlice(PrimitiveLayouts.U8, len) { 'a'.code.toUByte() }
                assertNull(memchr('Z'.code.toUByte(), buf.asSliceRef()))
                assertNull(memrchr('Z'.code.toUByte(), buf.asSliceRef()))
                if (len > 0) {
                    val firstPos = len / 3
                    val lastPos = len - 1
                    buf[firstPos.toUsize()] = 'Z'.code.toUByte()
                    buf[lastPos.toUsize()] = 'Z'.code.toUByte()
                    assertEquals(firstPos.toUsize(), memchr('Z'.code.toUByte(), buf.asSliceRef()))
                    assertEquals(lastPos.toUsize(), memrchr('Z'.code.toUByte(), buf.asSliceRef()))
                    assertEquals(firstPos.toUsize(), buf.asSliceRef().findByte('Z'.code.toUByte()))
                    assertTrue(buf.asSliceRef().containsByte('Z'.code.toUByte()))
                    assertFalse(buf.asSliceRef().containsByte('Q'.code.toUByte()))
                }
            }

            // Unsigned bytewise eq/cmp + prefix/suffix + ASCII case ops
            val lowByte = frame.allocBytes(byteArrayOf(0x7F))
            val highByte = frame.allocBytes(byteArrayOf(0x80.toByte()))
            assertEquals(Ordering.Less, lowByte.asSliceRef().cmpBytes(highByte.asSliceRef()))
            assertFalse(lowByte.asSliceRef().eqBytes(highByte.asSliceRef()))
            assertTrue(lowByte.asSliceRef().isAsciiBytes())
            assertFalse(highByte.asSliceRef().isAsciiBytes())

            val text = frame.allocBytes("Hello, Rust Kernel!".encodeToByteArray())
            val prefix = frame.allocBytes("Hello".encodeToByteArray())
            val suffix = frame.allocBytes("Kernel!".encodeToByteArray())
            assertTrue(text.asSliceRef().startsWithBytes(prefix.asSliceRef()))
            assertTrue(text.asSliceRef().endsWithBytes(suffix.asSliceRef()))
            assertEquals(14.toUsize(), text.asSliceRef().stripPrefixBytes(prefix.asSliceRef())?.len)
            assertEquals(12.toUsize(), text.asSliceRef().stripSuffixBytes(suffix.asSliceRef())?.len)

            val upper = frame.allocBytes("HELLO, RUST KERNEL!".encodeToByteArray())
            assertTrue(text.asSliceRef().eqIgnoreAsciiCase(upper.asSliceRef()))
            assertTrue(text.asSliceRef().isAscii())
            text.makeAsciiUppercase()
            assertTrue(text.asSliceRef().eqBytes(upper.asSliceRef()))
            text.makeAsciiLowercase()
            val lower = frame.allocBytes("hello, rust kernel!".encodeToByteArray())
            assertTrue(text.asSliceRef().eqBytes(lower.asSliceRef()))

            // swap, reverse, rotateLeft, rotateRight, copyWithin, fill, binarySearch, partitionPoint
            val nums = frame.allocSlice(PrimitiveLayouts.I32, 6) { it + 1 } // [1,2,3,4,5,6]
            nums.swap(0.toUsize(), 5.toUsize()) // [6,2,3,4,5,1]
            assertEquals(listOf(6, 2, 3, 4, 5, 1), nums.toList())
            nums.swap(0.toUsize(), 5.toUsize()) // [1,2,3,4,5,6]
            nums.reverse() // [6,5,4,3,2,1]
            assertEquals(listOf(6, 5, 4, 3, 2, 1), nums.toList())
            nums.reverse() // [1,2,3,4,5,6]
            nums.rotateLeft(2.toUsize()) // [3,4,5,6,1,2]
            assertEquals(listOf(3, 4, 5, 6, 1, 2), nums.toList())
            nums.rotateRight(2.toUsize()) // [1,2,3,4,5,6]
            assertEquals(listOf(1, 2, 3, 4, 5, 6), nums.toList())

            assertEquals(
                Result.Ok(3.toUsize()),
                nums.asSliceRef().binarySearchBy { x ->
                    when {
                        x < 4 -> Ordering.Less
                        x > 4 -> Ordering.Greater
                        else -> Ordering.Equal
                    }
                },
            )
            assertEquals(3.toUsize(), nums.asSliceRef().partitionPoint { it < 4 })

            // Overlapping copyWithin forward & backward
            nums.copyWithin(0.toUsize(), 4.toUsize(), 2.toUsize()) // [1,2,1,2,3,4]
            assertEquals(listOf(1, 2, 1, 2, 3, 4), nums.toList())
            nums.copyWithin(2.toUsize(), 6.toUsize(), 0.toUsize()) // [1,2,3,4,3,4]
            assertEquals(listOf(1, 2, 3, 4, 3, 4), nums.toList())

            // elementOffset & subsliceRange pointer math
            val elem3 = nums.refAt(3.toUsize())
            assertEquals(3.toUsize(), nums.asSliceRef().elementOffset(elem3))
            val sub = nums.subslice(1.toUsize(), 4.toUsize())
            assertEquals(Range(1.toUsize(), 4.toUsize()), nums.asSliceRef().subsliceRange(sub))

            // splitFirst / splitLast / splitAt / firstRef / lastRef
            assertEquals(1, nums.asSliceRef().firstRef()?.read())
            assertEquals(4, nums.asSliceRef().lastRef()?.read())
            nums.firstMutRef()?.write(10)
            nums.lastMutRef()?.write(40)
            assertEquals(10, nums[0.toUsize()])
            assertEquals(40, nums[5.toUsize()])
            val (headRef, tailSlice) = assertNotNull(nums.splitFirstMut())
            headRef.write(11)
            assertEquals(11, nums[0.toUsize()])
            assertEquals(5.toUsize(), tailSlice.len)
            val (initSlice, lastRef) = assertNotNull(nums.asSliceRef().splitLast())
            assertEquals(40, initSlice.read())
            assertEquals(5.toUsize(), lastRef.len)
            val (leftHalf, rightHalf) = nums.splitAtMut(3.toUsize())
            assertEquals(3.toUsize(), leftHalf.len)
            assertEquals(3.toUsize(), rightHalf.len)
            val (sLeft, sRight) = nums.asSliceRef().splitAt(2.toUsize())
            assertEquals(2.toUsize(), sLeft.len)
            assertEquals(4.toUsize(), sRight.len)

            // sliceFromRawParts / sliceFromRawPartsMut & eqSlice / cmpSlice / sliceContainsRustChar
            val rawView = sliceFromRawParts(nums.asPtr(), nums.len, PrimitiveLayouts.I32)
            val rawMut = sliceFromRawPartsMut(nums.asMutPtr(), nums.len, PrimitiveLayouts.I32)
            assertTrue(rawView.eqSlice(rawMut.asSliceRef()))
            assertEquals(Ordering.Equal, rawView.cmpSlice(rawMut.asSliceRef()))
            val chars =
                frame.allocSlice(PrimitiveLayouts.RUST_CHAR, 3) { idx ->
                    when (idx) {
                        0 -> RustChar('a'.code.toUInt())
                        1 -> RustChar(0x1F600u)
                        else -> RustChar.MAX
                    }
                }
            assertTrue(RustChar(0x1F600u).sliceContainsRustChar(chars.asSliceRef()))
            assertFalse(RustChar('z'.code.toUInt()).sliceContainsRustChar(chars.asSliceRef()))

            // fill (NEON memset path for UByte)
            val byteBuf = frame.allocSlice(PrimitiveLayouts.U8, 37) { 0u }
            byteBuf.fill(0x5Au.toUByte())
            for (i in 0 until 37) {
                assertEquals(0x5Au.toUByte(), byteBuf[i.toUsize()])
            }

            // alignTo / alignToMut: 16-byte aligned buffer sliced at +1 => 3 prefix, 2 aligned U32, 1 suffix
            val alignedRaw = frame.allocRaw(16L, 16L)
            val unalignedBytes =
                sliceFromRawPartsMut(
                    io.github.kotlinmania.rustlang.core.ptr
                        .MutPtr(alignedRaw.rawAddress + 1L),
                    12.toUsize(),
                    PrimitiveLayouts.U8,
                )
            for (i in 0 until 12) unalignedBytes[i.toUsize()] = i.toUByte()
            val (pref, mid, suff) = unalignedBytes.asSliceRef().alignTo(PrimitiveLayouts.U32)
            assertEquals(3.toUsize(), pref.len)
            assertEquals(2.toUsize(), mid.len)
            assertEquals(1.toUsize(), suff.len)
            assertEquals(0L, mid.rawAddress % 4L)
            assertEquals(0x06050403u, mid[0.toUsize()])
            val (_, midMut, _) = unalignedBytes.alignToMut(PrimitiveLayouts.U32)
            midMut[1.toUsize()] = 0xDEADBEEFu
            assertEquals(0xEFu.toUByte(), unalignedBytes[7.toUsize()])
            assertEquals(0xDEu.toUByte(), unalignedBytes[10.toUsize()])

            // Zero-copy strided SliceChunks / SliceChunksMut / SliceChunksExact / SliceChunksExactMut / SliceWindows
            val chunkSrc = frame.allocSlice(PrimitiveLayouts.I32, 7) { it + 1 }
            assertEquals(listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7)), chunkSrc.asSliceRef().chunks(3.toUsize()).map { it.toList() })
            val exact = chunkSrc.asSliceRef().chunksExact(3.toUsize())
            assertEquals(2.toUsize(), exact.len())
            assertEquals(listOf(7), exact.remainder().toList())
            val exactMut = chunkSrc.chunksExactMut(3.toUsize())
            exactMut.intoRemainder()[0.toUsize()] = 77
            assertEquals(77, chunkSrc[6.toUsize()])
            for (c in chunkSrc.chunksMut(3.toUsize())) {
                c[0.toUsize()] = c[0.toUsize()] * 10
            }
            assertEquals(listOf(10, 2, 3, 40, 5, 6, 770), chunkSrc.toList())
            assertEquals(
                listOf(10, 2, 3),
                chunkSrc
                    .asSliceRef()
                    .windows(3.toUsize())
                    .next()
                    ?.toList(),
            )
        }
    }

    @Test
    fun strRefUtf8ValidationNeonAsciiAndScalarIteration() {
        withStackFrame { frame ->
            // Pure ASCII NEON fast-path (128 bytes)
            val asciiText = "0123456789ABCDEF".repeat(8)
            val asciiBytes = frame.allocBytes(asciiText.encodeToByteArray())
            val asciiRes = fromUtf8(asciiBytes.asSliceRef())
            assertTrue(asciiRes is Result.Ok)
            val asciiStr = asciiRes.value
            assertEquals(128.toUsize(), asciiStr.len())
            assertTrue(asciiStr.isAscii())
            assertEquals(asciiText, asciiStr.toKotlinString())

            // Mixed 1/2/3/4-byte UTF-8 including supplementary scalar U+1F600
            val mixedKotlin = "aé€😀z"
            val mixedStr = StrRef.allocIn(frame, mixedKotlin)
            assertEquals((1 + 2 + 3 + 4 + 1).toUsize(), mixedStr.len())
            assertFalse(mixedStr.isAscii())
            assertTrue(mixedStr.isCharBoundary(0.toUsize()))
            assertTrue(mixedStr.isCharBoundary(1.toUsize()))
            assertFalse(mixedStr.isCharBoundary(2.toUsize()))
            assertTrue(mixedStr.isCharBoundary(3.toUsize()))
            assertFalse(mixedStr.isCharBoundary(4.toUsize()))
            assertTrue(mixedStr.isCharBoundary(6.toUsize()))
            assertFalse(mixedStr.isCharBoundary(7.toUsize()))
            assertTrue(mixedStr.isCharBoundary(10.toUsize()))
            assertTrue(mixedStr.isCharBoundary(11.toUsize()))

            val forwardScalars = mixedStr.chars().toList()
            val expectedScalars =
                listOf(
                    RustChar('a'.code.toUInt()),
                    RustChar(0xE9u),
                    RustChar(0x20ACu),
                    RustChar(0x1F600u),
                    RustChar('z'.code.toUInt()),
                )
            assertEquals(expectedScalars, forwardScalars)
            assertEquals(expectedScalars, mixedKotlin.rustScalars().toList())

            // Bidirectional nextBack()
            val revIter = mixedStr.chars()
            val backward = mutableListOf<RustChar>()
            while (true) {
                val c = revIter.nextBack() ?: break
                backward.add(c)
            }
            assertEquals(expectedScalars.reversed(), backward)

            // charIndices exact byte offsets
            assertEquals(
                listOf(
                    Pair(0.toUsize(), RustChar('a'.code.toUInt())),
                    Pair(1.toUsize(), RustChar(0xE9u)),
                    Pair(3.toUsize(), RustChar(0x20ACu)),
                    Pair(6.toUsize(), RustChar(0x1F600u)),
                    Pair(10.toUsize(), RustChar('z'.code.toUInt())),
                ),
                mixedStr.charIndices().toList(),
            )

            // subslice / splitAt / startsWith / endsWith / findByte
            assertEquals("€😀", mixedStr.subslice(3.toUsize(), 10.toUsize()).toKotlinString())
            val (s1, s2) = mixedStr.splitAt(6.toUsize())
            assertEquals("aé€", s1.toKotlinString())
            assertEquals("😀z", s2.toKotlinString())
            assertTrue(mixedStr.startsWith(s1))
            assertTrue(mixedStr.endsWith(s2))
            assertEquals(10.toUsize(), mixedStr.findByte('z'.code.toUByte()))

            // Invalid UTF-8 exact error reporting
            // 1. Surrogate U+D800 (ED A0 80) after 1 valid ASCII byte
            val badSurrogate = frame.allocBytes(byteArrayOf('x'.code.toByte(), 0xED.toByte(), 0xA0.toByte(), 0x80.toByte()))
            val surRes = fromUtf8(badSurrogate.asSliceRef())
            assertTrue(surRes is Result.Err)
            assertEquals(Utf8Error(validUpTo = 1.toUsize(), errorLen = 1u.toUByte()), surRes.value)

            // 2. Truncated 4-byte emoji at end (validUpTo = 2, errorLen = null)
            val truncated = frame.allocBytes(byteArrayOf('o'.code.toByte(), 'k'.code.toByte(), 0xF0.toByte(), 0x9F.toByte()))
            val truncRes = fromUtf8(truncated.asSliceRef())
            assertTrue(truncRes is Result.Err)
            assertEquals(Utf8Error(validUpTo = 2.toUsize(), errorLen = null), truncRes.value)

            // StrMut in-place ASCII case mutation
            val mutBuf = frame.allocBytes("RustKernel-2026".encodeToByteArray())
            val mutRes = fromUtf8Mut(mutBuf)
            assertTrue(mutRes is Result.Ok)
            val mutStr = mutRes.value
            mutStr.makeAsciiLowercase()
            assertEquals("rustkernel-2026", mutStr.toKotlinString())
            val (mutL, mutR) = mutStr.splitAtMut(4.toUsize())
            mutL.makeAsciiUppercase()
            assertEquals("RUSTkernel-2026", mutStr.toKotlinString())
            assertEquals("kernel-2026", mutR.toKotlinString())

            val mutStr2 = StrMut.allocMutIn(frame, "abc")
            mutStr2.makeAsciiUppercase()
            assertEquals("ABC", mutStr2.toKotlinString())
        }
    }

    @Test
    fun realMemoryBackedUnsafeCellCellRefCellAndNativeOnceCell() {
        // UnsafeCell.allocNative: real non-zero address, direct Ref/MutRef write-through
        UnsafeCell.allocNative(100, PrimitiveLayouts.I32).use { uc ->
            assertNotEquals(0L, uc.asRawPtr().rawAddress)
            assertEquals(100, uc.asRef().read())
            uc.asMutRef().write(250)
            assertEquals(250, uc.value)
            assertEquals(250, PrimitiveLayouts.I32.readNative(uc.asRawPtr().rawAddress))
        }

        // Cell.allocNative + Cell.swap + Cell.fromMutRef aliasing + Cell.fromSliceMut strided projection
        Cell.allocNative(11, PrimitiveLayouts.I32).use { c1 ->
            Cell.allocNative(22, PrimitiveLayouts.I32).use { c2 ->
                assertNotEquals(0L, c1.asRawPtr().rawAddress)
                assertNotEquals(0L, c2.asRawPtr().rawAddress)
                c1.swap(c2)
                assertEquals(22, c1.get())
                assertEquals(11, c2.get())
            }
        }

        withStackFrame { frame ->
            val backing = frame.alloc(PrimitiveLayouts.U64, 0x1122334455667788uL)
            val cellView = Cell.fromMutRef(backing)
            assertEquals(backing.rawAddress, cellView.asRawPtr().rawAddress)
            cellView.set(0xAABBCCDDEEFF0011uL)
            assertEquals(0xAABBCCDDEEFF0011uL, backing.read())

            val slice = frame.allocSlice(PrimitiveLayouts.I32, 4) { it + 1 }
            val cells = Cell.fromSliceMut(slice)
            assertEquals(4, cells.size)
            cells[1].set(20)
            cells[3].set(40)
            assertEquals(listOf(1, 20, 3, 40), slice.toList())
        }

        // RefCell.allocNative: real linear-memory borrow counter + RefGuard / RefMutGuard write-through
        RefCell.allocNative(RustChar('A'.code.toUInt()), PrimitiveLayouts.RUST_CHAR).use { rc ->
            assertNotEquals(0L, rc.asRawPtr().rawAddress)
            rc.borrowRef().use { r1 ->
                rc.borrowRef().use { r2 ->
                    assertEquals(RustChar('A'.code.toUInt()), r1.read())
                    assertEquals(RustChar('A'.code.toUInt()), r2.read())
                    assertTrue(rc.tryBorrowMutRef() is Result.Err)
                }
            }
            rc.borrowMutRef().use { rm ->
                assertTrue(rc.tryBorrowRef() is Result.Err)
                assertTrue(rc.tryBorrowMutRef() is Result.Err)
                rm.write(RustChar(0x1F600u))
                assertEquals(RustChar(0x1F600u), rm.read())
            }
            // Persisted directly in native memory after guard closes
            assertEquals(RustChar(0x1F600u), PrimitiveLayouts.RUST_CHAR.readNative(rc.asRawPtr().rawAddress))
            rc.borrowRef().use { r ->
                assertEquals(RustChar(0x1F600u), r.read())
            }
        }

        // NativeOnceCell: StructLayout-backed [init: u8, pad..., value: U128]
        NativeOnceCell.allocNative(PrimitiveLayouts.U128).use { once ->
            assertEquals(16L, once.structLayout.alignBytes)
            assertEquals(16L, once.structLayout.offsetOf("value"))
            assertEquals(32L, once.structLayout.sizeBytes)
            assertFalse(once.isInitialized())
            assertNull(once.get())
            assertNull(once.getRef())

            val v1 = U128(0x1234uL, 0x5678uL)
            val v2 = U128(0x9999uL, 0xAAAAuL)
            assertTrue(once.set(v1) is Result.Ok)
            assertTrue(once.isInitialized())
            assertEquals(v1, once.getRef()?.read())
            val dup = once.set(v2)
            assertTrue(dup is Result.Err)
            assertEquals(v2, dup.value)

            // Mutate via getMutRef write-through
            once.getMutRef()?.write(v2)
            assertEquals(v2, once.get())

            // take resets to uninit and getOrInit runs once
            assertEquals(v2, once.take())
            assertFalse(once.isInitialized())
            var initCalls = 0
            val r1 =
                once.getOrInit {
                    initCalls += 1
                    v1
                }
            val r2 =
                once.getOrInit {
                    initCalls += 1
                    v2
                }
            assertEquals(1, initCalls)
            assertEquals(v1, r1.read())
            assertEquals(v1, r2.read())
        }
    }
}
