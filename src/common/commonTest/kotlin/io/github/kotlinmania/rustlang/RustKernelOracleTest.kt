// rust-kotlin: manual
package io.github.kotlinmania.rustlang

import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.I128
import io.github.kotlinmania.rustlang.core.U128
import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.intrinsics.KmVec128
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonBitAnd
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonBitNot
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonBitOr
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonBitXor
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonIsAscii
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonLoad128
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemchr
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcmp
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemset
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonStore128
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU16
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8
import io.github.kotlinmania.rustlang.core.mem.BitfieldLayout
import io.github.kotlinmania.rustlang.core.mem.FieldSpec
import io.github.kotlinmania.rustlang.core.mem.KmStackArena
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.ReprKind
import io.github.kotlinmania.rustlang.core.mem.StructLayout
import io.github.kotlinmania.rustlang.core.mem.withStackFrame
import io.github.kotlinmania.rustlang.core.ptr.MutRef
import io.github.kotlinmania.rustlang.core.toUsize
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Ground-truth ABI, alignment, bitfield, stack arena, reference/slice, and NEON/SIMD
 * parity test suite verified bit-for-bit against `rustc 1.99.0 --edition=2024 -O`.
 */
class RustKernelOracleTest {
    private fun readNativeBytes(addr: Long, count: Int): ByteArray =
        ByteArray(count) { i -> kmLoadU8(addr + i.toLong()).toByte() }

    private fun writeNativeBytes(addr: Long, bytes: ByteArray) {
        for (i in bytes.indices) {
            kmStoreU8(addr + i.toLong(), bytes[i].toUByte())
        }
    }

    private fun toHex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(hexChars[v ushr 4])
            sb.append(hexChars[v and 0x0F])
        }
        return sb.toString()
    }

    private fun fnv1a64Native(addr: Long, len: Int): ULong {
        var h = 0xcbf29ce484222325uL
        for (i in 0 until len) {
            h = h xor kmLoadU8(addr + i.toLong()).toULong()
            h *= 0x100000001b3uL
        }
        return h
    }

    private fun genBytes(len: Int, seed0: UInt): ByteArray {
        var s = seed0
        return ByteArray(len) {
            s = s * 1103515245u + 12345u
            ((s shr 16) and 0xFFu).toByte()
        }
    }

    private fun genAsciiBytes(len: Int, seed0: UInt): ByteArray {
        var s = seed0
        return ByteArray(len) {
            s = s * 1103515245u + 12345u
            ((s shr 16) and 0x7Fu).toByte()
        }
    }

    @Test
    fun sectionA_primitivesRustCharOptionNicheAnd128BitOracle() {
        assertEquals(0L to 1L, PrimitiveLayouts.UNIT.sizeBytes to PrimitiveLayouts.UNIT.alignBytes)
        assertEquals(1L to 1L, PrimitiveLayouts.BOOL.sizeBytes to PrimitiveLayouts.BOOL.alignBytes)
        assertEquals(1L to 1L, PrimitiveLayouts.U8.sizeBytes to PrimitiveLayouts.U8.alignBytes)
        assertEquals(1L to 1L, PrimitiveLayouts.I8.sizeBytes to PrimitiveLayouts.I8.alignBytes)
        assertEquals(2L to 2L, PrimitiveLayouts.U16.sizeBytes to PrimitiveLayouts.U16.alignBytes)
        assertEquals(2L to 2L, PrimitiveLayouts.I16.sizeBytes to PrimitiveLayouts.I16.alignBytes)
        assertEquals(4L to 4L, PrimitiveLayouts.U32.sizeBytes to PrimitiveLayouts.U32.alignBytes)
        assertEquals(4L to 4L, PrimitiveLayouts.I32.sizeBytes to PrimitiveLayouts.I32.alignBytes)
        assertEquals(4L to 4L, PrimitiveLayouts.F32.sizeBytes to PrimitiveLayouts.F32.alignBytes)
        assertEquals(8L to 8L, PrimitiveLayouts.U64.sizeBytes to PrimitiveLayouts.U64.alignBytes)
        assertEquals(8L to 8L, PrimitiveLayouts.I64.sizeBytes to PrimitiveLayouts.I64.alignBytes)
        assertEquals(8L to 8L, PrimitiveLayouts.F64.sizeBytes to PrimitiveLayouts.F64.alignBytes)
        assertEquals(4L to 4L, PrimitiveLayouts.RUST_CHAR.sizeBytes to PrimitiveLayouts.RUST_CHAR.alignBytes)
        assertEquals(4L to 4L, PrimitiveLayouts.OPTION_RUST_CHAR.sizeBytes to PrimitiveLayouts.OPTION_RUST_CHAR.alignBytes)
        assertEquals(16L to 16L, PrimitiveLayouts.U128.sizeBytes to PrimitiveLayouts.U128.alignBytes)
        assertEquals(16L to 16L, PrimitiveLayouts.I128.sizeBytes to PrimitiveLayouts.I128.alignBytes)

        // Exhaustive Unicode scalar + surrogate sweep matching rustc 1.99.0:
        // 1,112,064 valid scalars, 2,048 surrogates (0xD800..=0xDFFF).
        var validScalars = 0
        var rejectedSurrogates = 0
        for (cpInt in 0..0x10_FFFF) {
            val cp = cpInt.toUInt()
            val isSurrogate = cp in 0xD800u..0xDFFFu
            val ok = RustChar.isValidCodePoint(cp)
            assertEquals(!isSurrogate, ok)
            if (ok) {
                validScalars++
            } else {
                rejectedSurrogates++
            }
        }
        assertEquals(1_112_064, validScalars)
        assertEquals(2_048, rejectedSurrogates)

        for (invalid in listOf(0xD800u, 0xDBFFu, 0xDC00u, 0xDFFFu, 0x11_0000u, 0x11_0001u, 0x7FFF_FFFFu, 0xFFFF_FFFFu)) {
            assertNull(RustChar.fromU32(invalid))
            assertFailsWith<IllegalArgumentException> { RustChar(invalid) }
        }

        withStackFrame { frame ->
            // Verify 4-byte LE char representations in native memory
            val cases =
                listOf(
                    0x0000u to byteArrayOf(0x00, 0x00, 0x00, 0x00),
                    0x0041u to byteArrayOf(0x41, 0x00, 0x00, 0x00),
                    0x00E9u to byteArrayOf(0xE9.toByte(), 0x00, 0x00, 0x00),
                    0x4E2Du to byteArrayOf(0x2D, 0x4E, 0x00, 0x00),
                    0x1F600u to byteArrayOf(0x00, 0xF6.toByte(), 0x01, 0x00),
                    0x10FFFFu to byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0x10, 0x00),
                )
            for ((cp, expectedLe) in cases) {
                val cell = frame.alloc(PrimitiveLayouts.RUST_CHAR, RustChar(cp))
                assertTrue(cell.isAligned())
                assertContentEquals(expectedLe, readNativeBytes(cell.rawAddress, 4))
                assertEquals(RustChar(cp), cell.read())
            }

            // Reading invalid surrogate bits through RUST_CHAR must fail loud
            val badSlot = frame.allocUninit(PrimitiveLayouts.U32)
            kmStoreU32(badSlot.rawAddress, 0xD800u)
            assertFailsWith<IllegalArgumentException> {
                PrimitiveLayouts.RUST_CHAR.readNative(badSlot.rawAddress)
            }
            kmStoreU32(badSlot.rawAddress, 0x11_0000u)
            assertFailsWith<IllegalArgumentException> {
                PrimitiveLayouts.RUST_CHAR.readNative(badSlot.rawAddress)
            }

            // Option<char> 4-byte niche layout
            val optNone = frame.alloc(PrimitiveLayouts.OPTION_RUST_CHAR, null)
            val noneRaw = kmLoadU32(optNone.rawAddress)
            assertFalse(RustChar.isValidCodePoint(noneRaw))
            // rustc 1.99.0 ground truth: Option::<char>::None == 0xFFFF_FFFF (LE ffffffff)
            assertEquals(0xFFFF_FFFFu, noneRaw)
            assertContentEquals(
                byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()),
                readNativeBytes(optNone.rawAddress, 4),
            )
            assertNull(optNone.read())

            val optSome = frame.alloc(PrimitiveLayouts.OPTION_RUST_CHAR, RustChar(0x1F600u))
            assertContentEquals(byteArrayOf(0x00, 0xF6.toByte(), 0x01, 0x00), readNativeBytes(optSome.rawAddress, 4))
            assertEquals(RustChar(0x1F600u), optSome.read())

            // Surrogate bits in OPTION_RUST_CHAR must still fail loud
            kmStoreU32(badSlot.rawAddress, 0xDFFFu)
            assertFailsWith<IllegalArgumentException> {
                PrimitiveLayouts.OPTION_RUST_CHAR.readNative(badSlot.rawAddress)
            }

            // u128 / i128 16-byte LE layout & alignment oracle
            val u128Pat = U128(0x0123_4567_89AB_CDEFuL, 0xFEDC_BA98_7654_3210uL)
            val u128Ref = frame.alloc(PrimitiveLayouts.U128, u128Pat)
            assertTrue(u128Ref.isAligned())
            assertEquals(0L, u128Ref.rawAddress % 16L)
            assertEquals("1032547698badcfeefcdab8967452301", toHex(readNativeBytes(u128Ref.rawAddress, 16)))
            assertEquals(u128Pat, u128Ref.read())

            val i128MinRef = frame.alloc(PrimitiveLayouts.I128, I128(Long.MIN_VALUE, 0uL))
            assertEquals("00000000000000000000000000000080", toHex(readNativeBytes(i128MinRef.rawAddress, 16)))
            assertEquals(I128(Long.MIN_VALUE, 0uL), i128MinRef.read())

            val i128MaxRef = frame.alloc(PrimitiveLayouts.I128, I128(Long.MAX_VALUE, ULong.MAX_VALUE))
            assertEquals("ffffffffffffffffffffffffffffff7f", toHex(readNativeBytes(i128MaxRef.rawAddress, 16)))
            assertEquals(I128(Long.MAX_VALUE, ULong.MAX_VALUE), i128MaxRef.read())

            val i128Neg1Ref = frame.alloc(PrimitiveLayouts.I128, I128(-1L, ULong.MAX_VALUE))
            assertEquals("ffffffffffffffffffffffffffffffff", toHex(readNativeBytes(i128Neg1Ref.rawAddress, 16)))
            assertEquals(I128(-1L, ULong.MAX_VALUE), i128Neg1Ref.read())
        }
    }

    @Test
    fun sectionB_structLayoutsAlignmentPackedTransparentNestedZstOracle() {
        // ReprCRecord { tag: u8, scalar: char, tail: u8 } -> size=12, align=4, offsets=[0, 4, 8]
        val reprCRecord =
            StructLayout.compute(
                name = "ReprCRecord",
                fields =
                    listOf(
                        FieldSpec("tag", 1L, 1L),
                        FieldSpec("scalar", 4L, 4L),
                        FieldSpec("tail", 1L, 1L),
                    ),
                repr = ReprKind.C,
            )
        assertEquals(12L, reprCRecord.sizeBytes)
        assertEquals(4L, reprCRecord.alignBytes)
        assertEquals(listOf(0L, 4L, 8L), reprCRecord.fields.map { it.offsetBytes })

        // ReprCMixed { a: u8, b: u32, c: u16, d: u64, e: u8 } -> size=32, align=8, offsets=[0, 4, 8, 16, 24]
        val reprCMixed =
            StructLayout.compute(
                name = "ReprCMixed",
                fields =
                    listOf(
                        FieldSpec("a", 1L, 1L),
                        FieldSpec("b", 4L, 4L),
                        FieldSpec("c", 2L, 2L),
                        FieldSpec("d", 8L, 8L),
                        FieldSpec("e", 1L, 1L),
                    ),
                repr = ReprKind.C,
            )
        assertEquals(32L, reprCMixed.sizeBytes)
        assertEquals(8L, reprCMixed.alignBytes)
        assertEquals(listOf(0L, 4L, 8L, 16L, 24L), reprCMixed.fields.map { it.offsetBytes })

        // ReprCU128 { head: u8, big: u128, tail: u16 } -> size=48, align=16, offsets=[0, 16, 32]
        val reprCU128 =
            StructLayout.compute(
                name = "ReprCU128",
                fields =
                    listOf(
                        FieldSpec("head", 1L, 1L),
                        FieldSpec("big", 16L, 16L),
                        FieldSpec("tail", 2L, 2L),
                    ),
                repr = ReprKind.C,
            )
        assertEquals(48L, reprCU128.sizeBytes)
        assertEquals(16L, reprCU128.alignBytes)
        assertEquals(listOf(0L, 16L, 32L), reprCU128.fields.map { it.offsetBytes })

        // #[repr(C, align(8 / 16 / 64))]
        val reprAlign8 =
            StructLayout.compute(
                name = "ReprAlign8",
                fields = listOf(FieldSpec("v", 1L, 1L)),
                repr = ReprKind.C,
                explicitAlign = 8L,
            )
        assertEquals(8L to 8L, reprAlign8.sizeBytes to reprAlign8.alignBytes)

        val reprAlign16 =
            StructLayout.compute(
                name = "ReprAlign16",
                fields = listOf(FieldSpec("x", 4L, 4L), FieldSpec("y", 1L, 1L)),
                repr = ReprKind.C,
                explicitAlign = 16L,
            )
        assertEquals(16L to 16L, reprAlign16.sizeBytes to reprAlign16.alignBytes)

        val reprAlign64 =
            StructLayout.compute(
                name = "ReprAlign64",
                fields = listOf(FieldSpec("v", 8L, 8L)),
                repr = ReprKind.C,
                explicitAlign = 64L,
            )
        assertEquals(64L to 64L, reprAlign64.sizeBytes to reprAlign64.alignBytes)

        // #[repr(C, packed)] -> size=15, align=1, offsets=[0, 1, 5, 13]
        val reprPacked1 =
            StructLayout.compute(
                name = "ReprPacked1",
                fields =
                    listOf(
                        FieldSpec("a", 1L, 1L),
                        FieldSpec("b", 4L, 4L),
                        FieldSpec("c", 8L, 8L),
                        FieldSpec("d", 2L, 2L),
                    ),
                repr = ReprKind.C,
                packedAlign = 1L,
            )
        assertEquals(15L, reprPacked1.sizeBytes)
        assertEquals(1L, reprPacked1.alignBytes)
        assertEquals(listOf(0L, 1L, 5L, 13L), reprPacked1.fields.map { it.offsetBytes })

        // #[repr(C, packed(2))] -> size=16, align=2, offsets=[0, 2, 6, 14]
        val reprPacked2 =
            StructLayout.compute(
                name = "ReprPacked2",
                fields =
                    listOf(
                        FieldSpec("a", 1L, 1L),
                        FieldSpec("b", 4L, 4L),
                        FieldSpec("c", 8L, 8L),
                        FieldSpec("d", 2L, 2L),
                    ),
                repr = ReprKind.C,
                packedAlign = 2L,
            )
        assertEquals(16L, reprPacked2.sizeBytes)
        assertEquals(2L, reprPacked2.alignBytes)
        assertEquals(listOf(0L, 2L, 6L, 14L), reprPacked2.fields.map { it.offsetBytes })

        // #[repr(transparent)] with ZSTs -> size=4, align=4, offsets=[0, 0, 0]
        val reprTransparent =
            StructLayout.compute(
                name = "ReprTransparentWithZst",
                fields =
                    listOf(
                        FieldSpec("z0", 0L, 1L),
                        FieldSpec("inner", 4L, 4L),
                        FieldSpec("z1", 0L, 1L),
                    ),
                repr = ReprKind.TRANSPARENT,
            )
        assertEquals(4L to 4L, reprTransparent.sizeBytes to reprTransparent.alignBytes)
        assertEquals(listOf(0L, 0L, 0L), reprTransparent.fields.map { it.offsetBytes })

        // ReprCWithZst { a: u8, z: (), b: u32, z2: (), c: u64 } -> size=16, align=8, offsets=[0, 1, 4, 8, 8]
        val reprCWithZst =
            StructLayout.compute(
                name = "ReprCWithZst",
                fields =
                    listOf(
                        FieldSpec("a", 1L, 1L),
                        FieldSpec("z", 0L, 1L),
                        FieldSpec("b", 4L, 4L),
                        FieldSpec("z2", 0L, 1L),
                        FieldSpec("c", 8L, 8L),
                    ),
                repr = ReprKind.C,
            )
        assertEquals(16L to 8L, reprCWithZst.sizeBytes to reprCWithZst.alignBytes)
        assertEquals(listOf(0L, 1L, 4L, 8L, 8L), reprCWithZst.fields.map { it.offsetBytes })

        // ReprCArray { prefix: u8, items: [u16; 3], suffix: u8 } -> size=10, align=2, offsets=[0, 2, 8]
        val reprCArray =
            StructLayout.compute(
                name = "ReprCArray",
                fields =
                    listOf(
                        FieldSpec("prefix", 1L, 1L),
                        FieldSpec("items", 6L, 2L),
                        FieldSpec("suffix", 1L, 1L),
                    ),
                repr = ReprKind.C,
            )
        assertEquals(10L to 2L, reprCArray.sizeBytes to reprCArray.alignBytes)
        assertEquals(listOf(0L, 2L, 8L), reprCArray.fields.map { it.offsetBytes })

        // ReprCNested { lead: u8, inner: ReprAlign16, mid: u16, packed: ReprPacked1, end: u8 }
        // rustc 1.99.0 ground truth: size=64, align=16, offsets=[0, 16, 32, 34, 49]
        val reprCNested =
            StructLayout.compute(
                name = "ReprCNested",
                fields =
                    listOf(
                        FieldSpec("lead", 1L, 1L),
                        FieldSpec("inner", reprAlign16.sizeBytes, reprAlign16.alignBytes),
                        FieldSpec("mid", 2L, 2L),
                        FieldSpec("packed", reprPacked1.sizeBytes, reprPacked1.alignBytes),
                        FieldSpec("end", 1L, 1L),
                    ),
                repr = ReprKind.C,
            )
        assertEquals(64L to 16L, reprCNested.sizeBytes to reprCNested.alignBytes)
        assertEquals(listOf(0L, 16L, 32L, 34L, 49L), reprCNested.fields.map { it.offsetBytes })

        // Native allocation + exact 64-byte LE byte dump matching rustc 1.99.0
        withStackFrame { frame ->
            val align64Ptr = frame.allocStructZeroed(reprAlign64)
            assertEquals(0L, align64Ptr.rawAddress % 64L)

            val recPtr = frame.allocStructZeroed(reprCRecord)
            assertEquals(0L, recPtr.rawAddress % 4L)
            val recRef = MutRef(recPtr.rawAddress, PrimitiveLayouts.U8)
            recRef.fieldMut(reprCRecord, "tag", PrimitiveLayouts.U8).write(0x5Au)
            recRef.fieldMut(reprCRecord, "scalar", PrimitiveLayouts.RUST_CHAR).write(RustChar(0x1F600u))
            recRef.fieldMut(reprCRecord, "tail", PrimitiveLayouts.U8).write(0xA5u)
            assertEquals("5a00000000f60100a5000000", toHex(readNativeBytes(recPtr.rawAddress, 12)))

            val nestedPtr = frame.allocStructZeroed(reprCNested)
            assertEquals(0L, nestedPtr.rawAddress % 16L)
            val base = nestedPtr.rawAddress
            kmStoreU8(base + reprCNested.offsetOf("lead"), 0xAAu)
            val innerBase = base + reprCNested.offsetOf("inner")
            kmStoreU32(innerBase + reprAlign16.offsetOf("x"), 0x11223344u)
            kmStoreU8(innerBase + reprAlign16.offsetOf("y"), 0x55u)
            kmStoreU16(base + reprCNested.offsetOf("mid"), 0x6677u)
            val packedBase = base + reprCNested.offsetOf("packed")
            kmStoreU8(packedBase + reprPacked1.offsetOf("a"), 0x11u)
            kmStoreU32(packedBase + reprPacked1.offsetOf("b"), 0x22334455u)
            kmStoreU64(packedBase + reprPacked1.offsetOf("c"), 0x66778899AABBCCDDuL)
            kmStoreU16(packedBase + reprPacked1.offsetOf("d"), 0xEEFFu)
            kmStoreU8(base + reprCNested.offsetOf("end"), 0x99u)

            assertEquals(
                "aa00000000000000000000000000000044332211550000000000000000000000" +
                    "77661155443322ddccbbaa99887766ffee990000000000000000000000000000",
                toHex(readNativeBytes(base, 64)),
            )
        }
    }

    @Test
    fun sectionC_taggedEnumsReprCAndReprCU8Oracle() {
        // #[repr(C)] enum TaggedC: 4B C tag + 16B/align-8 union payload -> size=24, align=8, offsets=[0, 8]
        val taggedC =
            StructLayout.compute(
                name = "TaggedC",
                fields =
                    listOf(
                        FieldSpec("tag", 4L, 4L),
                        FieldSpec("payload", 16L, 8L),
                    ),
                repr = ReprKind.C,
            )
        assertEquals(24L to 8L, taggedC.sizeBytes to taggedC.alignBytes)
        assertEquals(listOf(0L, 8L), taggedC.fields.map { it.offsetBytes })

        // #[repr(C, u8)] enum TaggedCU8: 1B u8 tag + 16B/align-8 union payload -> size=24, align=8, offsets=[0, 8]
        val taggedCU8 =
            StructLayout.compute(
                name = "TaggedCU8",
                fields =
                    listOf(
                        FieldSpec("tag", 1L, 1L),
                        FieldSpec("payload", 16L, 8L),
                    ),
                repr = ReprKind.C,
            )
        assertEquals(24L to 8L, taggedCU8.sizeBytes to taggedCU8.alignBytes)
        assertEquals(listOf(0L, 8L), taggedCU8.fields.map { it.offsetBytes })

        val pairPayload =
            StructLayout.compute(
                name = "TaggedC_Pair",
                fields = listOf(FieldSpec("f0", 2L, 2L), FieldSpec("f1", 4L, 4L)),
                repr = ReprKind.C,
            )
        val cVariantPayload =
            StructLayout.compute(
                name = "TaggedCU8_C",
                fields = listOf(FieldSpec("x", 1L, 1L), FieldSpec("y", 8L, 8L)),
                repr = ReprKind.C,
            )

        withStackFrame { frame ->
            val p1 = frame.allocStructZeroed(taggedC).rawAddress
            kmStoreU32(p1 + taggedC.offsetOf("tag"), 2u)
            kmStoreU16(p1 + taggedC.offsetOf("payload") + pairPayload.offsetOf("f0"), 0x1234u)
            kmStoreU32(p1 + taggedC.offsetOf("payload") + pairPayload.offsetOf("f1"), 0x56789ABCu)
            assertEquals(2u, kmLoadU32(p1))
            assertEquals("34120000bc9a7856", toHex(readNativeBytes(p1 + 8L, 8)))

            val p2 = frame.allocStructZeroed(taggedCU8).rawAddress
            kmStoreU8(p2 + taggedCU8.offsetOf("tag"), 5u)
            kmStoreU8(p2 + taggedCU8.offsetOf("payload") + cVariantPayload.offsetOf("x"), 0x77u)
            kmStoreU64(p2 + taggedCU8.offsetOf("payload") + cVariantPayload.offsetOf("y"), 0x1122334455667788uL)
            assertEquals(5u.toUByte(), kmLoadU8(p2))
            assertEquals(0x77u.toUByte(), kmLoadU8(p2 + 8L))
            assertEquals(0x1122334455667788uL, kmLoadU64(p2 + 16L))
        }
    }

    @Test
    fun sectionD_bitfieldPackingExtractionAndSignExtensionOracle() {
        val bf32Layout =
            StructLayout.compute(
                name = "Bitfield32",
                fields = listOf(FieldSpec("raw", 4L, 4L)),
                bitfields =
                    listOf(
                        BitfieldLayout("f0", byteOffset = 0L, storageSizeBytes = 4L, bitOffset = 0, bitWidth = 1),
                        BitfieldLayout("f1", byteOffset = 0L, storageSizeBytes = 4L, bitOffset = 1, bitWidth = 3),
                        BitfieldLayout("f2", byteOffset = 0L, storageSizeBytes = 4L, bitOffset = 4, bitWidth = 4),
                        BitfieldLayout("f3", byteOffset = 0L, storageSizeBytes = 4L, bitOffset = 8, bitWidth = 12),
                        BitfieldLayout("f4", byteOffset = 0L, storageSizeBytes = 4L, bitOffset = 20, bitWidth = 12),
                    ),
            )

        val bf64Layout =
            StructLayout.compute(
                name = "Bitfield64",
                fields = listOf(FieldSpec("raw", 8L, 8L)),
                bitfields =
                    listOf(
                        BitfieldLayout("s5", byteOffset = 0L, storageSizeBytes = 8L, bitOffset = 0, bitWidth = 5, signed = true),
                        BitfieldLayout("s12", byteOffset = 0L, storageSizeBytes = 8L, bitOffset = 5, bitWidth = 12, signed = true),
                        BitfieldLayout("u7", byteOffset = 0L, storageSizeBytes = 8L, bitOffset = 17, bitWidth = 7, signed = false),
                        BitfieldLayout("u40", byteOffset = 0L, storageSizeBytes = 8L, bitOffset = 24, bitWidth = 40, signed = false),
                    ),
            )

        withStackFrame { frame ->
            val p32 = frame.allocStructZeroed(bf32Layout).rawAddress
            bf32Layout.bitfield("f0").writeUnsigned(p32, 1uL)
            bf32Layout.bitfield("f1").writeUnsigned(p32, 5uL)
            bf32Layout.bitfield("f2").writeUnsigned(p32, 0xAuL)
            bf32Layout.bitfield("f3").writeUnsigned(p32, 0xABCuL)
            bf32Layout.bitfield("f4").writeUnsigned(p32, 0xFEDuL)
            // rustc 1.99.0 ground truth: u32=0xfedabcab le=abbcdafe
            assertEquals(0xFEDABCABu, kmLoadU32(p32))
            assertEquals("abbcdafe", toHex(readNativeBytes(p32, 4)))
            assertEquals(1uL, bf32Layout.bitfield("f0").readUnsigned(p32))
            assertEquals(5uL, bf32Layout.bitfield("f1").readUnsigned(p32))
            assertEquals(0xAuL, bf32Layout.bitfield("f2").readUnsigned(p32))
            assertEquals(0xABCuL, bf32Layout.bitfield("f3").readUnsigned(p32))
            assertEquals(0xFEDuL, bf32Layout.bitfield("f4").readUnsigned(p32))

            // Overwriting middle bitfield must preserve all neighbors
            bf32Layout.bitfield("f2").writeUnsigned(p32, 0x5uL)
            assertEquals(1uL, bf32Layout.bitfield("f0").readUnsigned(p32))
            assertEquals(5uL, bf32Layout.bitfield("f1").readUnsigned(p32))
            assertEquals(0x5uL, bf32Layout.bitfield("f2").readUnsigned(p32))
            assertEquals(0xABCuL, bf32Layout.bitfield("f3").readUnsigned(p32))
            assertEquals(0xFEDuL, bf32Layout.bitfield("f4").readUnsigned(p32))

            val p64 = frame.allocStructZeroed(bf64Layout).rawAddress
            bf64Layout.bitfield("s5").writeSigned(p64, -13L)
            bf64Layout.bitfield("s12").writeSigned(p64, -19L)
            bf64Layout.bitfield("u7").writeUnsigned(p64, 127uL)
            bf64Layout.bitfield("u40").writeUnsigned(p64, 0xAA_BBCC_DDEEuL)
            // rustc 1.99.0 ground truth: u64=0xaabbccddeefffdb3 le=b3fdffeeddccbbaa
            assertEquals(0xAABBCCDDEEFFFDB3uL, kmLoadU64(p64))
            assertEquals("b3fdffeeddccbbaa", toHex(readNativeBytes(p64, 8)))
            assertEquals(-13L, bf64Layout.bitfield("s5").readSigned(p64))
            assertEquals(-19L, bf64Layout.bitfield("s12").readSigned(p64))
            assertEquals(127uL, bf64Layout.bitfield("u7").readUnsigned(p64))
            assertEquals(0xAA_BBCC_DDEEuL, bf64Layout.bitfield("u40").readUnsigned(p64))
        }
    }

    @Test
    fun sectionE_stackArenaLifoReferencesAndSlicesOracle() {
        val arena = KmStackArena(capacityBytes = 256L)
        try {
            assertEquals(0L, arena.usedBytes())
            arena.frame { outer ->
                val a = outer.alloc(PrimitiveLayouts.U64, 0x1122334455667788uL)
                val b = outer.alloc(PrimitiveLayouts.U64, 0uL)
                b.writeCopyFrom(a.asRef())
                assertEquals(0x1122334455667788uL, b.read())

                val usedBeforeInner = arena.usedBytes()
                assertTrue(usedBeforeInner >= 16L)

                // Nested frame with overflow allocation + exception unwind must still pop LIFO cleanly
                assertFailsWith<IllegalStateException> {
                    arena.frame { inner ->
                        val big = inner.allocRaw(sizeBytes = 512L, alignBytes = 64L)
                        assertEquals(0L, big.rawAddress % 64L)
                        kmNeonMemset(big.rawAddress, 0x5Au, 512L)
                        assertEquals(0x5Au.toUByte(), kmLoadU8(big.rawAddress + 511L))
                        throw IllegalStateException("unwind check")
                    }
                }
                assertEquals(usedBeforeInner, arena.usedBytes())

                // SliceMut / SliceRef aliasing, subslice write-through, copyFromSlice, fillBytes
                val s1 = outer.allocSlice(PrimitiveLayouts.U32, 6) { idx -> (idx * 10 + 1).toUInt() }
                val s2 = outer.allocSlice(PrimitiveLayouts.U32, 6) { 0u }
                s2.copyFromSlice(s1.asSliceRef())
                assertEquals(listOf(1u, 11u, 21u, 31u, 41u, 51u), s2.toList())

                val sub = s2.subsliceMut(2.toUsize(), 5.toUsize())
                sub[1.toUsize()] = 0xCAFEBABEu
                assertEquals(0xCAFEBABEu, s2[3.toUsize()])
                assertEquals(0xCAFEBABEu, s2.refAt(3.toUsize()).read())

                val bytesSlice = outer.allocBytes(byteArrayOf(1, 2, 3, 4))
                bytesSlice.fillBytes(0x7Eu)
                assertContentEquals(byteArrayOf(0x7E, 0x7E, 0x7E, 0x7E), readNativeBytes(bytesSlice.rawAddress, 4))

                assertFailsWith<IndexOutOfBoundsException> { s2[6.toUsize()] }
                assertFailsWith<IndexOutOfBoundsException> { s2.subslice(4.toUsize(), 3.toUsize()) }
            }
            assertEquals(0L, arena.usedBytes())
        } finally {
            arena.close()
        }
    }

    @OptIn(ExperimentalUnsignedTypes::class)
    @Test
    fun sectionE2_stackFrameAllocPtrAndMutPtrZeroLeakOracle() {
        val baselineUsed = KmStackArena.default().usedBytes()
        withStackFrame { frame ->
            val u64Arr = ulongArrayOf(11uL, 22uL, 33uL)
            val u64MutPtr = frame.allocMutPtr(u64Arr)
            assertEquals(3L, u64MutPtr.rawMeta)
            assertEquals(22uL, PrimitiveLayouts.U64.readNative(u64MutPtr.rawAddress + 8L))
            kmStoreU64(u64MutPtr.rawAddress + 8L, 99uL)
            assertEquals(99uL, PrimitiveLayouts.U64.readNative(u64MutPtr.rawAddress + 8L))

            val u8Ptr = frame.allocPtr(ubyteArrayOf(5u, 6u, 7u))
            assertEquals(3L, u8Ptr.rawMeta)
            assertEquals(6u.toUByte(), kmLoadU8(u8Ptr.rawAddress + 1L))

            val listPtr = frame.allocPtr(listOf(101uL, 202uL))
            assertEquals(2L, listPtr.rawMeta)
            assertEquals(202uL, PrimitiveLayouts.U64.readNative(listPtr.rawAddress + 8L))

            val strPtr = frame.allocPtr("hi")
            assertEquals(2L, strPtr.rawMeta)
            assertEquals('i'.code.toUByte(), kmLoadU8(strPtr.rawAddress + 1L))

            val vec = Vec.fromElem(7u.toUByte(), 4.toUsize(), PrimitiveLayouts.U8)
            val vecSlice = vec.asSlice()
            val passthroughPtr = frame.allocPtr(vecSlice)
            assertEquals(vec.asPtr().rawAddress, passthroughPtr.rawAddress)
        }
        assertEquals(baselineUsed, KmStackArena.default().usedBytes())

        repeat(10_000) {
            withStackFrame { frame ->
                val ptr = frame.allocMutPtr(ulongArrayOf(1uL, 2uL, 3uL, 4uL, 5uL, 6uL))
                kmStoreU64(ptr.rawAddress, 42uL)
                val constPtr = frame.allocPtr(ulongArrayOf(7uL, 8uL, 9uL, 10uL, 11uL, 12uL))
                assertEquals(7uL, kmLoadU64(constPtr.rawAddress))
            }
        }
        assertEquals(baselineUsed, KmStackArena.default().usedBytes())
    }

    @Test
    fun sectionF_neonSimd0To513SweepAndVec128Oracle() {
        // Explicit unsigned memcmp edge checks (0x7F < 0x80 and 0x00 < 0xFF)
        val edgeA = kmAlloc(16L, 16L)
        val edgeB = kmAlloc(16L, 16L)
        try {
            kmStoreU8(edgeA, 0x7Fu)
            kmStoreU8(edgeB, 0x80u)
            assertTrue(kmNeonMemcmp(edgeA, edgeB, 1L) < 0)
            assertTrue(kmNeonMemcmp(edgeB, edgeA, 1L) > 0)
            kmStoreU8(edgeA, 0x00u)
            kmStoreU8(edgeB, 0xFFu)
            assertTrue(kmNeonMemcmp(edgeA, edgeB, 1L) < 0)
            assertTrue(kmNeonMemcmp(edgeB, edgeA, 1L) > 0)
        } finally {
            kmDealloc(edgeA, 16L, 16L)
            kmDealloc(edgeB, 16L, 16L)
        }

        // Exact rustc 1.99.0 128-bit load128/store128/bitops vector across all unaligned offsets 0..=15
        val v128A =
            byteArrayOf(
                0x01,
                0x23,
                0x45,
                0x67,
                0x89.toByte(),
                0xAB.toByte(),
                0xCD.toByte(),
                0xEF.toByte(),
                0xFE.toByte(),
                0xDC.toByte(),
                0xBA.toByte(),
                0x98.toByte(),
                0x76,
                0x54,
                0x32,
                0x10,
            )
        val v128B =
            byteArrayOf(
                0xF0.toByte(),
                0xE1.toByte(),
                0xD2.toByte(),
                0xC3.toByte(),
                0xB4.toByte(),
                0xA5.toByte(),
                0x96.toByte(),
                0x87.toByte(),
                0x78,
                0x69,
                0x5A,
                0x4B,
                0x3C,
                0x2D,
                0x1E,
                0x0F,
            )
        val vecSlab = kmAlloc(128L, 16L)
        try {
            for (unalign in 0..15) {
                val addrA = vecSlab + unalign.toLong()
                val addrB = vecSlab + 32L + unalign.toLong()
                val addrOut = vecSlab + 64L + unalign.toLong()
                writeNativeBytes(addrA, v128A)
                writeNativeBytes(addrB, v128B)

                val va: KmVec128 = kmNeonLoad128(addrA)
                val vb: KmVec128 = kmNeonLoad128(addrB)
                assertEquals(0xEFCDAB8967452301uL, va.lo)
                assertEquals(0x1032547698BADCFEuL, va.hi)

                val vAnd = kmNeonBitAnd(va.lo, va.hi, vb.lo, vb.hi)
                kmNeonStore128(addrOut, vAnd.lo, vAnd.hi)
                assertEquals("0021404380a1848778481a0834041200", toHex(readNativeBytes(addrOut, 16)))

                val vOr = kmNeonBitOr(va.lo, va.hi, vb.lo, vb.hi)
                kmNeonStore128(addrOut, vOr.lo, vOr.hi)
                assertEquals("f1e3d7e7bdafdfeffefdfadb7e7d3e1f", toHex(readNativeBytes(addrOut, 16)))

                val vXor = kmNeonBitXor(va.lo, va.hi, vb.lo, vb.hi)
                kmNeonStore128(addrOut, vXor.lo, vXor.hi)
                assertEquals("f1c297a43d0e5b6886b5e0d34a792c1f", toHex(readNativeBytes(addrOut, 16)))

                val vNot = kmNeonBitNot(va.lo, va.hi)
                kmNeonStore128(addrOut, vNot.lo, vNot.hi)
                assertEquals("fedcba98765432100123456789abcdef", toHex(readNativeBytes(addrOut, 16)))
            }
        } finally {
            kmDealloc(vecSlab, 128L, 16L)
        }

        // Full 0..=513 byte-length sweep against rustc 1.99.0 FNV-1a ground-truth checksums
        var memcpyAcc = 0xcbf29ce484222325uL
        var memsetAcc = 0xcbf29ce484222325uL
        var memcmpAcc = 0xcbf29ce484222325uL
        var memchrAcc = 0xcbf29ce484222325uL
        var asciiAcc = 0xcbf29ce484222325uL
        var bitopsAcc = 0xcbf29ce484222325uL

        val bufCap = 544L
        val aPtr = kmAlloc(bufCap, 64L)
        val bPtr = kmAlloc(bufCap, 64L)
        val dstPtr = kmAlloc(bufCap, 64L)
        val msPtr = kmAlloc(bufCap, 64L)
        val ascPtr = kmAlloc(bufCap, 64L)
        val outAnd = kmAlloc(bufCap, 64L)
        val outOr = kmAlloc(bufCap, 64L)
        val outXor = kmAlloc(bufCap, 64L)
        val outNot = kmAlloc(bufCap, 64L)
        try {
            kmNeonMemset(aPtr, 0u, bufCap)
            kmNeonMemset(bPtr, 0u, bufCap)
            for (len in 0..513) {
                val lenL = len.toLong()
                val a = genBytes(len, 0x1234_0001u + len.toUInt())
                val b = genBytes(len, 0x9ABC_0001u + len.toUInt())
                writeNativeBytes(aPtr, a)
                writeNativeBytes(bPtr, b)

                // 1. kmNeonMemcpy with 8-byte sentinel guard bands (0xEE) before & after
                kmNeonMemset(dstPtr, 0xEEu, lenL + 16L)
                kmNeonMemcpy(dstPtr + 8L, aPtr, lenL)
                for (g in 0 until 8) {
                    assertEquals(0xEEu.toUByte(), kmLoadU8(dstPtr + g.toLong()))
                    assertEquals(0xEEu.toUByte(), kmLoadU8(dstPtr + 8L + lenL + g.toLong()))
                }
                memcpyAcc = (memcpyAcc xor fnv1a64Native(dstPtr + 8L, len)) * 0x100000001b3uL

                // 2. kmNeonMemset with 8-byte sentinel guard bands (0xCC)
                val fill = ((len * 37 + 0x5A) and 0xFF).toUByte()
                kmNeonMemset(msPtr, 0xCCu, lenL + 16L)
                kmNeonMemset(msPtr + 8L, fill, lenL)
                memsetAcc = (memsetAcc xor fnv1a64Native(msPtr, len + 16)) * 0x100000001b3uL

                // 3. kmNeonMemcmp (unsigned lexicographic)
                assertEquals(0, kmNeonMemcmp(aPtr, aPtr, lenL))
                val rawCmp = kmNeonMemcmp(aPtr, bPtr, lenL)
                val cmpNorm =
                    when {
                        rawCmp < 0 -> -1L
                        rawCmp > 0 -> 1L
                        else -> 0L
                    }
                memcmpAcc = (memcmpAcc xor (cmpNorm.toULong() + (len.toULong() shl 8))) * 0x100000001b3uL

                // 4. kmNeonMemchr
                val needle = ((len * 13 + 0x80) and 0xFF).toUByte()
                val found = kmNeonMemchr(aPtr, needle, lenL)
                memchrAcc = (memchrAcc xor (found.toULong() + (len.toULong() shl 16))) * 0x100000001b3uL

                // 5. kmNeonIsAscii (all-ASCII true; poisoning start/mid/end -> false)
                val asc = genAsciiBytes(len, 0x5555_0001u + len.toUInt())
                writeNativeBytes(ascPtr, asc)
                assertTrue(kmNeonIsAscii(ascPtr, lenL))
                var code = 1uL
                if (len > 0) {
                    val positions = intArrayOf(0, len / 2, len - 1)
                    for (pos in positions) {
                        val saved = kmLoadU8(ascPtr + pos.toLong())
                        kmStoreU8(ascPtr + pos.toLong(), 0x80u)
                        assertFalse(kmNeonIsAscii(ascPtr, lenL))
                        kmStoreU8(ascPtr + pos.toLong(), saved)
                        code = code * 31uL + pos.toULong()
                    }
                }
                asciiAcc = (asciiAcc xor code) * 0x100000001b3uL

                // 6. kmNeonLoad128 + kmNeonBitAnd/Or/Xor/Not + kmNeonStore128 across 16-byte chunks
                val paddedLen = ((len + 15) / 16) * 16
                var off = 0L
                while (off < paddedLen.toLong()) {
                    val va = kmNeonLoad128(aPtr + off)
                    val vb = kmNeonLoad128(bPtr + off)
                    val rAnd = kmNeonBitAnd(va.lo, va.hi, vb.lo, vb.hi)
                    val rOr = kmNeonBitOr(va.lo, va.hi, vb.lo, vb.hi)
                    val rXor = kmNeonBitXor(va.lo, va.hi, vb.lo, vb.hi)
                    val rNot = kmNeonBitNot(va.lo, va.hi)
                    kmNeonStore128(outAnd + off, rAnd.lo, rAnd.hi)
                    kmNeonStore128(outOr + off, rOr.lo, rOr.hi)
                    kmNeonStore128(outXor + off, rXor.lo, rXor.hi)
                    kmNeonStore128(outNot + off, rNot.lo, rNot.hi)
                    off += 16L
                }
                val hAnd = fnv1a64Native(outAnd, len)
                val hOr = fnv1a64Native(outOr, len).rotateLeft(13)
                val hXor = fnv1a64Native(outXor, len).rotateLeft(27)
                val hNot = fnv1a64Native(outNot, len).rotateLeft(41)
                bitopsAcc = (bitopsAcc xor hAnd xor hOr xor hXor xor hNot) * 0x100000001b3uL
            }

            // Exact 64-bit FNV-1a ground-truth match against rustc 1.99.0 --edition=2024 -O:
            assertEquals(0xee17e07c5a54a885uL, memcpyAcc, "kmNeonMemcpy 0..=513 oracle checksum mismatch")
            assertEquals(0xf90f2cf452ea692auL, memsetAcc, "kmNeonMemset 0..=513 oracle checksum mismatch")
            assertEquals(0x6a4a085e1305bed8uL, memcmpAcc, "kmNeonMemcmp 0..=513 oracle checksum mismatch")
            assertEquals(0x5b17be825f6e86fauL, memchrAcc, "kmNeonMemchr 0..=513 oracle checksum mismatch")
            assertEquals(0x7d1dfbb440040469uL, asciiAcc, "kmNeonIsAscii 0..=513 oracle checksum mismatch")
            assertEquals(0x445ba0265cfab353uL, bitopsAcc, "kmNeonBit* 0..=513 oracle checksum mismatch")
        } finally {
            kmDealloc(aPtr, bufCap, 64L)
            kmDealloc(bPtr, bufCap, 64L)
            kmDealloc(dstPtr, bufCap, 64L)
            kmDealloc(msPtr, bufCap, 64L)
            kmDealloc(ascPtr, bufCap, 64L)
            kmDealloc(outAnd, bufCap, 64L)
            kmDealloc(outOr, bufCap, 64L)
            kmDealloc(outXor, bufCap, 64L)
            kmDealloc(outNot, bufCap, 64L)
        }
    }
}
