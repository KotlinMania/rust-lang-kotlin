// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core

import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.char.methods.eqIgnoreAsciiCase
import io.github.kotlinmania.rustlang.core.char.methods.isAscii
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiAlphabetic
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiAlphanumeric
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiControl
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiDigit
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiGraphic
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiHexdigit
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiLowercase
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiPunctuation
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiUppercase
import io.github.kotlinmania.rustlang.core.char.methods.isAsciiWhitespace
import io.github.kotlinmania.rustlang.core.char.methods.toAsciiLowercase
import io.github.kotlinmania.rustlang.core.char.methods.toAsciiUppercase
import io.github.kotlinmania.rustlang.core.char.methods.toDigit
import io.github.kotlinmania.rustlang.core.intrinsics.kmAllocZeroed
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmTanf32
import io.github.kotlinmania.rustlang.core.intrinsics.kmTanf64
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.floatUnaryWithLayout
import io.github.kotlinmania.rustlang.core.mem.transmuteNeo
import io.github.kotlinmania.rustlang.core.num.f32.EPSILON
import io.github.kotlinmania.rustlang.core.num.f32.MAX
import io.github.kotlinmania.rustlang.core.num.f32.MIN
import io.github.kotlinmania.rustlang.core.num.f32.MIN_POSITIVE
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.constptr.readUnaligned
import io.github.kotlinmania.rustlang.core.ptr.mutptr.byteAdd
import io.github.kotlinmania.rustlang.core.ptr.mutptr.readUnaligned
import io.github.kotlinmania.rustlang.core.ptr.mutptr.writeUnaligned
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import io.github.kotlinmania.rustlang.core.ptr.readUnaligned as ptrReadUnaligned
import io.github.kotlinmania.rustlang.core.ptr.writeUnaligned as ptrWriteUnaligned

class CorePtrFloatCharTanTest {
    @Test
    fun readUnalignedAndWriteUnalignedRoundTrip() {
        val totalBytes = 32L
        val addr = kmAllocZeroed(totalBytes, 8L)
        try {
            val base = MutPtr(addr)
            val u32Ptr = base.byteAdd(1.toUsize())
            val u64Ptr = base.byteAdd(7.toUsize())
            val u128Ptr = base.byteAdd(15.toUsize())

            val expectedU32 = 0x01020304u
            val expectedU64 = 0x1122334455667788uL
            val expectedU128 = U128(0x0123456789ABCDEFuL, 0xFEDCBA9876543210uL)
            val u128Layout = PrimitiveLayouts.u128Layout(::U128, { it.high }, { it.low })

            ptrWriteUnaligned(u32Ptr, expectedU32, typeLayoutT = PrimitiveLayouts.U32)
            u64Ptr.writeUnaligned(expectedU64, typeLayoutT = PrimitiveLayouts.U64)
            u128Ptr.writeUnaligned(expectedU128, typeLayoutT = u128Layout)

            assertEquals(expectedU32, ptrReadUnaligned(ConstPtr(u32Ptr.rawAddress), typeLayoutT = PrimitiveLayouts.U32))
            assertEquals(expectedU32, ConstPtr(u32Ptr.rawAddress).readUnaligned(typeLayoutT = PrimitiveLayouts.U32))
            assertEquals(expectedU64, u64Ptr.readUnaligned(typeLayoutT = PrimitiveLayouts.U64))
            assertEquals(expectedU128, u128Ptr.readUnaligned(typeLayoutT = u128Layout))

            val nonNullU64 = NonNull.newUnchecked(u64Ptr)
            assertEquals(expectedU64, nonNullU64.readUnaligned(typeLayoutT = PrimitiveLayouts.U64))

            val f32Bits =
                transmuteNeo(
                    1.0f,
                    typeLayoutT = PrimitiveLayouts.F32,
                    typeLayoutU = PrimitiveLayouts.U32,
                )
            assertEquals(0x3F800000u, f32Bits)
        } finally {
            kmDealloc(addr, totalBytes, 8L)
        }
    }

    @Test
    fun f32ConstantsBitExactParity() {
        assertEquals(0x34000000, EPSILON.toRawBits())
        assertEquals(0xff7fffff.toInt(), MIN.toRawBits())
        assertEquals(0x7f7fffff, MAX.toRawBits())
        assertEquals(0x00800000, MIN_POSITIVE.toRawBits())
        assertEquals(1.0f, (1.0f + EPSILON) - EPSILON)
        assertTrue(MIN < 0.0f && MIN.isFinite())
        assertTrue(MAX > 0.0f && MAX.isFinite())
        assertTrue(MIN_POSITIVE > 0.0f && MIN_POSITIVE < 1.0e-37f)
    }

    @Test
    fun charMethodsAsciiPredicatesAndConversions() {
        val rcUpperA = RustChar('A'.code.toUInt())
        val rcLowerF = RustChar('f'.code.toUInt())
        val rcLowerZ = RustChar('z'.code.toUInt())
        val rcDigit9 = RustChar('9'.code.toUInt())
        val rcBang = RustChar('!'.code.toUInt())
        val rcSpace = RustChar(' '.code.toUInt())
        val rcVt = RustChar(0x0Bu)
        val rcDel = RustChar(0x7Fu)
        val rcNonAscii = RustChar(0x1F600u)

        assertTrue(rcUpperA.isAscii())
        assertFalse(rcNonAscii.isAscii())
        assertTrue('A'.isAscii())
        assertFalse('é'.isAscii())
        assertTrue(0x7Fu.toUByte().isAscii())
        assertFalse(0x80u.toUByte().isAscii())
        assertTrue("Hello, ASCII!".isAscii())
        assertFalse("Héllo".isAscii())

        assertTrue(rcUpperA.isAsciiAlphabetic())
        assertTrue(rcLowerZ.isAsciiAlphabetic())
        assertFalse(rcDigit9.isAsciiAlphabetic())
        assertFalse(rcNonAscii.isAsciiAlphabetic())
        assertTrue('m'.isAsciiAlphabetic())
        assertFalse('7'.isAsciiAlphabetic())
        assertTrue('Z'.code.toUByte().isAsciiAlphabetic())
        assertFalse('_'.code.toUByte().isAsciiAlphabetic())

        assertTrue(rcDigit9.isAsciiAlphanumeric())
        assertTrue(rcUpperA.isAsciiAlphanumeric())
        assertFalse(rcBang.isAsciiAlphanumeric())
        assertTrue('5'.isAsciiAlphanumeric())
        assertTrue('5'.code.toUByte().isAsciiAlphanumeric())

        assertTrue(rcDigit9.isAsciiDigit())
        assertFalse(rcLowerF.isAsciiDigit())
        assertTrue('0'.isAsciiDigit())
        assertTrue('0'.code.toUByte().isAsciiDigit())

        assertTrue(rcDigit9.isAsciiHexdigit())
        assertTrue(rcUpperA.isAsciiHexdigit())
        assertTrue(rcLowerF.isAsciiHexdigit())
        assertFalse(rcLowerZ.isAsciiHexdigit())
        assertTrue('F'.isAsciiHexdigit())
        assertFalse('G'.isAsciiHexdigit())
        assertTrue('e'.code.toUByte().isAsciiHexdigit())
        assertFalse('g'.code.toUByte().isAsciiHexdigit())

        assertTrue(rcUpperA.isAsciiUppercase())
        assertFalse(rcLowerF.isAsciiUppercase())
        assertTrue(rcLowerF.isAsciiLowercase())
        assertFalse(rcUpperA.isAsciiLowercase())
        assertTrue('Q'.isAsciiUppercase())
        assertTrue('q'.isAsciiLowercase())
        assertTrue('Q'.code.toUByte().isAsciiUppercase())
        assertTrue('q'.code.toUByte().isAsciiLowercase())

        assertTrue(rcSpace.isAsciiWhitespace())
        assertTrue(RustChar('\t'.code.toUInt()).isAsciiWhitespace())
        assertTrue(RustChar('\n'.code.toUInt()).isAsciiWhitespace())
        assertTrue(RustChar(0x0Cu).isAsciiWhitespace())
        assertTrue(RustChar('\r'.code.toUInt()).isAsciiWhitespace())
        assertFalse(rcVt.isAsciiWhitespace())
        assertFalse('\u000B'.isAsciiWhitespace())
        assertFalse(0x0Bu.toUByte().isAsciiWhitespace())

        assertTrue(rcBang.isAsciiPunctuation())
        assertTrue('@'.isAsciiPunctuation())
        assertTrue('['.isAsciiPunctuation())
        assertTrue('~'.code.toUByte().isAsciiPunctuation())
        assertFalse(rcUpperA.isAsciiPunctuation())
        assertFalse(rcSpace.isAsciiPunctuation())

        assertTrue(rcBang.isAsciiGraphic())
        assertTrue(rcUpperA.isAsciiGraphic())
        assertFalse(rcSpace.isAsciiGraphic())
        assertFalse(rcDel.isAsciiGraphic())
        assertTrue('~'.isAsciiGraphic())
        assertFalse(' '.code.toUByte().isAsciiGraphic())

        assertTrue(rcVt.isAsciiControl())
        assertTrue(rcDel.isAsciiControl())
        assertFalse(rcSpace.isAsciiControl())
        assertTrue('\u0000'.isAsciiControl())
        assertTrue(0x1Fu.toUByte().isAsciiControl())

        assertEquals(RustChar('a'.code.toUInt()), rcUpperA.toAsciiLowercase())
        assertEquals(rcNonAscii, rcNonAscii.toAsciiLowercase())
        assertEquals(RustChar('Z'.code.toUInt()), rcLowerZ.toAsciiUppercase())
        assertEquals('a', 'A'.toAsciiLowercase())
        assertEquals('Z', 'z'.toAsciiUppercase())
        assertEquals('é', 'é'.toAsciiUppercase())
        assertEquals('a'.code.toUByte(), 'A'.code.toUByte().toAsciiLowercase())
        assertEquals('Z'.code.toUByte(), 'z'.code.toUByte().toAsciiUppercase())
        assertEquals("hello é!", "HeLLo é!".toAsciiLowercase())
        assertEquals("HELLO é!", "HeLLo é!".toAsciiUppercase())

        assertTrue(rcUpperA.eqIgnoreAsciiCase(RustChar('a'.code.toUInt())))
        assertFalse(rcUpperA.eqIgnoreAsciiCase(rcLowerZ))
        assertTrue('k'.eqIgnoreAsciiCase('K'))
        assertFalse('é'.eqIgnoreAsciiCase('É'))
        assertTrue('x'.code.toUByte().eqIgnoreAsciiCase('X'.code.toUByte()))
        assertTrue("Content-Type".eqIgnoreAsciiCase("content-type"))
        assertFalse("café".eqIgnoreAsciiCase("CAFÉ"))

        assertEquals(15u, rcLowerF.toDigit(16u))
        assertNull(rcLowerZ.toDigit(16u))
        assertEquals(35u, 'z'.toDigit(36u))
        assertFailsWith<IllegalArgumentException> { '0'.toDigit(37u) }
    }

    @Test
    fun kmTanf32AndKmTanf64Intrinsics() {
        val posZero32 = kmTanf32(0.0f)
        val negZero32 = kmTanf32(-0.0f)
        assertEquals(0, posZero32.toRawBits())
        assertEquals(0x80000000.toInt(), negZero32.toRawBits())

        val posZero64 = kmTanf64(0.0)
        val negZero64 = kmTanf64(-0.0)
        assertEquals(0L, posZero64.toRawBits())
        assertEquals(Long.MIN_VALUE, negZero64.toRawBits())

        val quarterPi32 = (PI / 4.0).toFloat()
        assertTrue(abs(kmTanf32(quarterPi32) - 1.0f) < 1.0e-6f)
        assertTrue(abs(kmTanf32(-quarterPi32) + 1.0f) < 1.0e-6f)
        assertTrue(abs(kmTanf64(PI / 4.0) - 1.0) < 1.0e-12)
        assertTrue(abs(kmTanf64(-PI / 4.0) + 1.0) < 1.0e-12)

        assertTrue(kmTanf32(Float.NaN).isNaN())
        assertTrue(kmTanf32(Float.POSITIVE_INFINITY).isNaN())
        assertTrue(kmTanf32(Float.NEGATIVE_INFINITY).isNaN())
        assertTrue(kmTanf64(Double.NaN).isNaN())
        assertTrue(kmTanf64(Double.POSITIVE_INFINITY).isNaN())
        assertTrue(kmTanf64(Double.NEGATIVE_INFINITY).isNaN())

        val layoutTan32 = floatUnaryWithLayout("tan", quarterPi32, PrimitiveLayouts.F32)
        val layoutTan64 = floatUnaryWithLayout("tan", PI / 4.0, PrimitiveLayouts.F64)
        assertTrue(abs(layoutTan32 - 1.0f) < 1.0e-6f)
        assertTrue(abs(layoutTan64 - 1.0) < 1.0e-12)
    }
}
