// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.ffi.primitives

import io.github.kotlinmania.rustlang.core.C_CHAR_SIGNED
import io.github.kotlinmania.rustlang.core.C_LONG_WIDTH
import io.github.kotlinmania.rustlang.core.I128
import io.github.kotlinmania.rustlang.core.Isize
import io.github.kotlinmania.rustlang.core.U128
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.toIsize
import io.github.kotlinmania.rustlang.core.toUsize
import kotlin.jvm.JvmInline

private fun signExtendCLong(raw: Long): Long =
    (raw shl (64 - C_LONG_WIDTH)) shr (64 - C_LONG_WIDTH)

private val C_ULONG_MASK: ULong
    get() = ULong.MAX_VALUE shr (64 - C_LONG_WIDTH)

@JvmInline
public value class CChar internal constructor(
    internal val raw: UByte,
) : Comparable<CChar> {
    public operator fun unaryPlus(): CChar = this

    public operator fun unaryMinus(): CChar = CChar(((0 - raw.toInt()) and 0xFF).toUByte())

    public operator fun plus(other: CChar): CChar = CChar(((raw.toInt() + other.raw.toInt()) and 0xFF).toUByte())

    public operator fun minus(other: CChar): CChar = CChar(((raw.toInt() - other.raw.toInt()) and 0xFF).toUByte())

    public operator fun times(other: CChar): CChar = CChar(((raw.toInt() * other.raw.toInt()) and 0xFF).toUByte())

    public operator fun div(other: CChar): CChar =
        if (C_CHAR_SIGNED) {
            CChar((toByte().toInt() / other.toByte().toInt()).toUByte())
        } else {
            CChar((toUByte().toInt() / other.toUByte().toInt()).toUByte())
        }

    public operator fun rem(other: CChar): CChar =
        if (C_CHAR_SIGNED) {
            CChar((toByte().toInt() % other.toByte().toInt()).toUByte())
        } else {
            CChar((toUByte().toInt() % other.toUByte().toInt()).toUByte())
        }

    public infix fun and(other: CChar): CChar = CChar(raw and other.raw)

    public infix fun and(mask: Int): CChar = CChar((raw.toInt() and mask).toUByte())

    public infix fun or(other: CChar): CChar = CChar(raw or other.raw)

    public infix fun xor(other: CChar): CChar = CChar(raw xor other.raw)

    public fun inv(): CChar = CChar(raw.inv())

    public infix fun shl(bitCount: Int): CChar = CChar(((raw.toInt() shl (bitCount and 7)) and 0xFF).toUByte())

    public infix fun shr(bitCount: Int): CChar =
        if (C_CHAR_SIGNED) {
            CChar(((raw.toByte().toInt() shr (bitCount and 7)) and 0xFF).toUByte())
        } else {
            CChar(((raw.toInt() ushr (bitCount and 7)) and 0xFF).toUByte())
        }

    public operator fun inc(): CChar = CChar(((raw.toInt() + 1) and 0xFF).toUByte())

    public operator fun dec(): CChar = CChar(((raw.toInt() - 1) and 0xFF).toUByte())

    public override operator fun compareTo(other: CChar): Int = toInt().compareTo(other.toInt())

    public fun toByte(): Byte = raw.toByte()

    public fun toUByte(): UByte = raw

    public fun toShort(): Short = toInt().toShort()

    public fun toUShort(): UShort = toInt().toUShort()

    public fun toInt(): Int = if (C_CHAR_SIGNED) raw.toByte().toInt() else raw.toInt()

    public fun toUInt(): UInt = toInt().toUInt()

    public fun toLong(): Long = toInt().toLong()

    public fun toULong(): ULong = if (C_CHAR_SIGNED) raw.toByte().toLong().toULong() else raw.toULong()

    public fun toFloat(): Float = toInt().toFloat()

    public fun toDouble(): Double = toInt().toDouble()

    public fun toU128(): U128 = U128.fromULong(toULong())

    public fun toI128(): I128 = I128.fromLong(toLong())

    public fun toUsize(): Usize = if (C_CHAR_SIGNED) toLong().toUsize() else toULong().toUsize()

    public fun toIsize(): Isize = toLong().toIsize()

    public fun toCChar(): CChar = this

    public fun toCSchar(): CSchar = CSchar(raw.toByte())

    public fun toCUchar(): CUchar = CUchar(raw)

    public fun toCShort(): CShort = CShort(toShort())

    public fun toCUshort(): CUshort = CUshort(toUShort())

    public fun toCInt(): CInt = CInt(toInt())

    public fun toCUint(): CUint = CUint(toUInt())

    public fun toCLong(): CLong = toLong().toCLong()

    public fun toCUlong(): CUlong = toULong().toCUlong()

    public fun toCLonglong(): CLonglong = CLonglong(toLong())

    public fun toCUlonglong(): CUlonglong = CUlonglong(toULong())

    public fun toCFloat(): CFloat = CFloat(toFloat())

    public fun toCDouble(): CDouble = CDouble(toDouble())

    override fun toString(): String = toInt().toString()

    public companion object {
        public const val BITS: UInt = 8u

        public val ZERO: CChar
            get() = CChar(0u)

        public val ONE: CChar
            get() = CChar(1u)

        public val MIN: CChar
            get() = if (C_CHAR_SIGNED) CChar(Byte.MIN_VALUE.toUByte()) else CChar(0u)

        public val MAX: CChar
            get() = if (C_CHAR_SIGNED) CChar(Byte.MAX_VALUE.toUByte()) else CChar(UByte.MAX_VALUE)

        public val MIN_VALUE: CChar
            get() = MIN

        public val MAX_VALUE: CChar
            get() = MAX
    }
}

@JvmInline
public value class CSchar internal constructor(
    internal val bits: Byte,
) : Comparable<CSchar> {
    public operator fun unaryPlus(): CSchar = this

    public operator fun unaryMinus(): CSchar = CSchar((-bits).toByte())

    public operator fun plus(other: CSchar): CSchar = CSchar((bits + other.bits).toByte())

    public operator fun minus(other: CSchar): CSchar = CSchar((bits - other.bits).toByte())

    public operator fun times(other: CSchar): CSchar = CSchar((bits * other.bits).toByte())

    public operator fun div(other: CSchar): CSchar = CSchar((bits / other.bits).toByte())

    public operator fun rem(other: CSchar): CSchar = CSchar((bits % other.bits).toByte())

    public infix fun and(other: CSchar): CSchar = CSchar((bits.toInt() and other.bits.toInt()).toByte())

    public infix fun or(other: CSchar): CSchar = CSchar((bits.toInt() or other.bits.toInt()).toByte())

    public infix fun xor(other: CSchar): CSchar = CSchar((bits.toInt() xor other.bits.toInt()).toByte())

    public fun inv(): CSchar = CSchar(bits.toInt().inv().toByte())

    public infix fun shl(bitCount: Int): CSchar = CSchar((bits.toInt() shl (bitCount and 7)).toByte())

    public infix fun shr(bitCount: Int): CSchar = CSchar((bits.toInt() shr (bitCount and 7)).toByte())

    public operator fun inc(): CSchar = CSchar((bits + 1).toByte())

    public operator fun dec(): CSchar = CSchar((bits - 1).toByte())

    public override operator fun compareTo(other: CSchar): Int = bits.compareTo(other.bits)

    public fun toByte(): Byte = bits

    public fun toUByte(): UByte = bits.toUByte()

    public fun toShort(): Short = bits.toShort()

    public fun toUShort(): UShort = bits.toUShort()

    public fun toInt(): Int = bits.toInt()

    public fun toUInt(): UInt = bits.toUInt()

    public fun toLong(): Long = bits.toLong()

    public fun toULong(): ULong = bits.toULong()

    public fun toFloat(): Float = bits.toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromLong(bits.toLong())

    public fun toI128(): I128 = I128.fromLong(bits.toLong())

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCChar(): CChar = CChar(bits.toUByte())

    public fun toCSchar(): CSchar = this

    public fun toCUchar(): CUchar = CUchar(bits.toUByte())

    public fun toCInt(): CInt = CInt(bits.toInt())

    override fun toString(): String = bits.toString()

    public companion object {
        public const val BITS: UInt = 8u
        public val ZERO: CSchar = CSchar(0)
        public val ONE: CSchar = CSchar(1)
        public val MIN: CSchar = CSchar(Byte.MIN_VALUE)
        public val MAX: CSchar = CSchar(Byte.MAX_VALUE)
        public val MIN_VALUE: CSchar = MIN
        public val MAX_VALUE: CSchar = MAX
    }
}

@JvmInline
public value class CUchar internal constructor(
    internal val bits: UByte,
) : Comparable<CUchar> {
    public operator fun plus(other: CUchar): CUchar = CUchar((bits + other.bits).toUByte())

    public operator fun minus(other: CUchar): CUchar = CUchar((bits - other.bits).toUByte())

    public operator fun times(other: CUchar): CUchar = CUchar((bits * other.bits).toUByte())

    public operator fun div(other: CUchar): CUchar = CUchar((bits / other.bits).toUByte())

    public operator fun rem(other: CUchar): CUchar = CUchar((bits % other.bits).toUByte())

    public infix fun and(other: CUchar): CUchar = CUchar(bits and other.bits)

    public infix fun or(other: CUchar): CUchar = CUchar(bits or other.bits)

    public infix fun xor(other: CUchar): CUchar = CUchar(bits xor other.bits)

    public fun inv(): CUchar = CUchar(bits.inv())

    public infix fun shl(bitCount: Int): CUchar = CUchar((bits.toInt() shl (bitCount and 7)).toUByte())

    public infix fun shr(bitCount: Int): CUchar = CUchar((bits.toInt() ushr (bitCount and 7)).toUByte())

    public operator fun inc(): CUchar = CUchar((bits + 1u).toUByte())

    public operator fun dec(): CUchar = CUchar((bits - 1u).toUByte())

    public override operator fun compareTo(other: CUchar): Int = bits.compareTo(other.bits)

    public fun toByte(): Byte = bits.toByte()

    public fun toUByte(): UByte = bits

    public fun toShort(): Short = bits.toShort()

    public fun toUShort(): UShort = bits.toUShort()

    public fun toInt(): Int = bits.toInt()

    public fun toUInt(): UInt = bits.toUInt()

    public fun toLong(): Long = bits.toLong()

    public fun toULong(): ULong = bits.toULong()

    public fun toFloat(): Float = bits.toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromULong(bits.toULong())

    public fun toI128(): I128 = I128.fromULong(bits.toULong())

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCChar(): CChar = CChar(bits)

    public fun toCSchar(): CSchar = CSchar(bits.toByte())

    public fun toCUchar(): CUchar = this

    public fun toCInt(): CInt = CInt(bits.toInt())

    override fun toString(): String = bits.toString()

    public companion object {
        public const val BITS: UInt = 8u
        public val ZERO: CUchar = CUchar(0u)
        public val ONE: CUchar = CUchar(1u)
        public val MIN: CUchar = CUchar(UByte.MIN_VALUE)
        public val MAX: CUchar = CUchar(UByte.MAX_VALUE)
        public val MIN_VALUE: CUchar = MIN
        public val MAX_VALUE: CUchar = MAX
    }
}

@JvmInline
public value class CShort internal constructor(
    internal val bits: Short,
) : Comparable<CShort> {
    public operator fun unaryPlus(): CShort = this

    public operator fun unaryMinus(): CShort = CShort((-bits).toShort())

    public operator fun plus(other: CShort): CShort = CShort((bits + other.bits).toShort())

    public operator fun minus(other: CShort): CShort = CShort((bits - other.bits).toShort())

    public operator fun times(other: CShort): CShort = CShort((bits * other.bits).toShort())

    public operator fun div(other: CShort): CShort = CShort((bits / other.bits).toShort())

    public operator fun rem(other: CShort): CShort = CShort((bits % other.bits).toShort())

    public infix fun and(other: CShort): CShort = CShort((bits.toInt() and other.bits.toInt()).toShort())

    public infix fun or(other: CShort): CShort = CShort((bits.toInt() or other.bits.toInt()).toShort())

    public infix fun xor(other: CShort): CShort = CShort((bits.toInt() xor other.bits.toInt()).toShort())

    public fun inv(): CShort = CShort(bits.toInt().inv().toShort())

    public infix fun shl(bitCount: Int): CShort = CShort((bits.toInt() shl (bitCount and 15)).toShort())

    public infix fun shr(bitCount: Int): CShort = CShort((bits.toInt() shr (bitCount and 15)).toShort())

    public operator fun inc(): CShort = CShort((bits + 1).toShort())

    public operator fun dec(): CShort = CShort((bits - 1).toShort())

    public override operator fun compareTo(other: CShort): Int = bits.compareTo(other.bits)

    public fun toByte(): Byte = bits.toByte()

    public fun toUByte(): UByte = bits.toUByte()

    public fun toShort(): Short = bits

    public fun toUShort(): UShort = bits.toUShort()

    public fun toInt(): Int = bits.toInt()

    public fun toUInt(): UInt = bits.toUInt()

    public fun toLong(): Long = bits.toLong()

    public fun toULong(): ULong = bits.toULong()

    public fun toFloat(): Float = bits.toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromLong(bits.toLong())

    public fun toI128(): I128 = I128.fromLong(bits.toLong())

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCShort(): CShort = this

    public fun toCUshort(): CUshort = CUshort(bits.toUShort())

    public fun toCInt(): CInt = CInt(bits.toInt())

    override fun toString(): String = bits.toString()

    public companion object {
        public const val BITS: UInt = 16u
        public val ZERO: CShort = CShort(0)
        public val ONE: CShort = CShort(1)
        public val MIN: CShort = CShort(Short.MIN_VALUE)
        public val MAX: CShort = CShort(Short.MAX_VALUE)
        public val MIN_VALUE: CShort = MIN
        public val MAX_VALUE: CShort = MAX
    }
}

@JvmInline
public value class CUshort internal constructor(
    internal val bits: UShort,
) : Comparable<CUshort> {
    public operator fun plus(other: CUshort): CUshort = CUshort((bits + other.bits).toUShort())

    public operator fun minus(other: CUshort): CUshort = CUshort((bits - other.bits).toUShort())

    public operator fun times(other: CUshort): CUshort = CUshort((bits * other.bits).toUShort())

    public operator fun div(other: CUshort): CUshort = CUshort((bits / other.bits).toUShort())

    public operator fun rem(other: CUshort): CUshort = CUshort((bits % other.bits).toUShort())

    public infix fun and(other: CUshort): CUshort = CUshort(bits and other.bits)

    public infix fun or(other: CUshort): CUshort = CUshort(bits or other.bits)

    public infix fun xor(other: CUshort): CUshort = CUshort(bits xor other.bits)

    public fun inv(): CUshort = CUshort(bits.inv())

    public infix fun shl(bitCount: Int): CUshort = CUshort((bits.toInt() shl (bitCount and 15)).toUShort())

    public infix fun shr(bitCount: Int): CUshort = CUshort((bits.toInt() ushr (bitCount and 15)).toUShort())

    public operator fun inc(): CUshort = CUshort((bits + 1u).toUShort())

    public operator fun dec(): CUshort = CUshort((bits - 1u).toUShort())

    public override operator fun compareTo(other: CUshort): Int = bits.compareTo(other.bits)

    public fun toByte(): Byte = bits.toByte()

    public fun toUByte(): UByte = bits.toUByte()

    public fun toShort(): Short = bits.toShort()

    public fun toUShort(): UShort = bits

    public fun toInt(): Int = bits.toInt()

    public fun toUInt(): UInt = bits.toUInt()

    public fun toLong(): Long = bits.toLong()

    public fun toULong(): ULong = bits.toULong()

    public fun toFloat(): Float = bits.toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromULong(bits.toULong())

    public fun toI128(): I128 = I128.fromULong(bits.toULong())

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCShort(): CShort = CShort(bits.toShort())

    public fun toCUshort(): CUshort = this

    public fun toCInt(): CInt = CInt(bits.toInt())

    override fun toString(): String = bits.toString()

    public companion object {
        public const val BITS: UInt = 16u
        public val ZERO: CUshort = CUshort(0u)
        public val ONE: CUshort = CUshort(1u)
        public val MIN: CUshort = CUshort(UShort.MIN_VALUE)
        public val MAX: CUshort = CUshort(UShort.MAX_VALUE)
        public val MIN_VALUE: CUshort = MIN
        public val MAX_VALUE: CUshort = MAX
    }
}

@JvmInline
public value class CInt internal constructor(
    internal val bits: Int,
) : Comparable<CInt> {
    public operator fun unaryPlus(): CInt = this

    public operator fun unaryMinus(): CInt = CInt(-bits)

    public operator fun plus(other: CInt): CInt = CInt(bits + other.bits)

    public operator fun plus(other: Int): CInt = CInt(bits + other)

    public operator fun minus(other: CInt): CInt = CInt(bits - other.bits)

    public operator fun minus(other: Int): CInt = CInt(bits - other)

    public operator fun times(other: CInt): CInt = CInt(bits * other.bits)

    public operator fun times(other: Int): CInt = CInt(bits * other)

    public operator fun div(other: CInt): CInt =
        if (bits == Int.MIN_VALUE && other.bits == -1) this else CInt(bits / other.bits)

    public operator fun div(other: Int): CInt = div(CInt(other))

    public operator fun rem(other: CInt): CInt =
        if (bits == Int.MIN_VALUE && other.bits == -1) ZERO else CInt(bits % other.bits)

    public operator fun rem(other: Int): CInt = rem(CInt(other))

    public infix fun and(other: CInt): CInt = CInt(bits and other.bits)

    public infix fun and(other: Int): CInt = CInt(bits and other)

    public infix fun or(other: CInt): CInt = CInt(bits or other.bits)

    public infix fun or(other: Int): CInt = CInt(bits or other)

    public infix fun xor(other: CInt): CInt = CInt(bits xor other.bits)

    public infix fun xor(other: Int): CInt = CInt(bits xor other)

    public fun inv(): CInt = CInt(bits.inv())

    public infix fun shl(bitCount: Int): CInt = CInt(bits shl (bitCount and 31))

    public infix fun shr(bitCount: Int): CInt = CInt(bits shr (bitCount and 31))

    public operator fun inc(): CInt = CInt(bits + 1)

    public operator fun dec(): CInt = CInt(bits - 1)

    public override operator fun compareTo(other: CInt): Int = bits.compareTo(other.bits)

    public operator fun compareTo(other: Int): Int = bits.compareTo(other)

    public fun toByte(): Byte = bits.toByte()

    public fun toUByte(): UByte = bits.toUByte()

    public fun toShort(): Short = bits.toShort()

    public fun toUShort(): UShort = bits.toUShort()

    public fun toInt(): Int = bits

    public fun toUInt(): UInt = bits.toUInt()

    public fun toLong(): Long = bits.toLong()

    public fun toULong(): ULong = bits.toLong().toULong()

    public fun toFloat(): Float = bits.toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromLong(bits.toLong())

    public fun toI128(): I128 = I128.fromLong(bits.toLong())

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCInt(): CInt = this

    public fun toCUint(): CUint = CUint(bits.toUInt())

    public fun toCLong(): CLong = CLong(bits.toLong())

    public fun toCUlong(): CUlong = bits.toLong().toULong().toCUlong()

    public fun toCLonglong(): CLonglong = CLonglong(bits.toLong())

    public fun toCUlonglong(): CUlonglong = CUlonglong(bits.toLong().toULong())

    override fun toString(): String = bits.toString()

    public companion object {
        public const val BITS: UInt = 32u
        public val ZERO: CInt = CInt(0)
        public val ONE: CInt = CInt(1)
        public val MIN: CInt = CInt(Int.MIN_VALUE)
        public val MAX: CInt = CInt(Int.MAX_VALUE)
        public val MIN_VALUE: CInt = MIN
        public val MAX_VALUE: CInt = MAX
    }
}

@JvmInline
public value class CUint internal constructor(
    internal val bits: UInt,
) : Comparable<CUint> {
    public operator fun plus(other: CUint): CUint = CUint(bits + other.bits)

    public operator fun plus(other: UInt): CUint = CUint(bits + other)

    public operator fun minus(other: CUint): CUint = CUint(bits - other.bits)

    public operator fun minus(other: UInt): CUint = CUint(bits - other)

    public operator fun times(other: CUint): CUint = CUint(bits * other.bits)

    public operator fun times(other: UInt): CUint = CUint(bits * other)

    public operator fun div(other: CUint): CUint = CUint(bits / other.bits)

    public operator fun div(other: UInt): CUint = CUint(bits / other)

    public operator fun rem(other: CUint): CUint = CUint(bits % other.bits)

    public operator fun rem(other: UInt): CUint = CUint(bits % other)

    public infix fun and(other: CUint): CUint = CUint(bits and other.bits)

    public infix fun and(other: UInt): CUint = CUint(bits and other)

    public infix fun or(other: CUint): CUint = CUint(bits or other.bits)

    public infix fun or(other: UInt): CUint = CUint(bits or other)

    public infix fun xor(other: CUint): CUint = CUint(bits xor other.bits)

    public infix fun xor(other: UInt): CUint = CUint(bits xor other)

    public fun inv(): CUint = CUint(bits.inv())

    public infix fun shl(bitCount: Int): CUint = CUint(bits shl (bitCount and 31))

    public infix fun shr(bitCount: Int): CUint = CUint(bits shr (bitCount and 31))

    public operator fun inc(): CUint = CUint(bits + 1u)

    public operator fun dec(): CUint = CUint(bits - 1u)

    public override operator fun compareTo(other: CUint): Int = bits.compareTo(other.bits)

    public operator fun compareTo(other: UInt): Int = bits.compareTo(other)

    public fun toByte(): Byte = bits.toByte()

    public fun toUByte(): UByte = bits.toUByte()

    public fun toShort(): Short = bits.toShort()

    public fun toUShort(): UShort = bits.toUShort()

    public fun toInt(): Int = bits.toInt()

    public fun toUInt(): UInt = bits

    public fun toLong(): Long = bits.toLong()

    public fun toULong(): ULong = bits.toULong()

    public fun toFloat(): Float = bits.toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromULong(bits.toULong())

    public fun toI128(): I128 = I128.fromULong(bits.toULong())

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCInt(): CInt = CInt(bits.toInt())

    public fun toCUint(): CUint = this

    public fun toCLong(): CLong = bits.toLong().toCLong()

    public fun toCUlong(): CUlong = bits.toULong().toCUlong()

    public fun toCLonglong(): CLonglong = CLonglong(bits.toLong())

    public fun toCUlonglong(): CUlonglong = CUlonglong(bits.toULong())

    override fun toString(): String = bits.toString()

    public companion object {
        public const val BITS: UInt = 32u
        public val ZERO: CUint = CUint(0u)
        public val ONE: CUint = CUint(1u)
        public val MIN: CUint = CUint(UInt.MIN_VALUE)
        public val MAX: CUint = CUint(UInt.MAX_VALUE)
        public val MIN_VALUE: CUint = MIN
        public val MAX_VALUE: CUint = MAX
    }
}

@JvmInline
public value class CLong internal constructor(
    internal val bits: Long,
) : Comparable<CLong> {
    public operator fun unaryPlus(): CLong = this

    public operator fun unaryMinus(): CLong = CLong(signExtendCLong(-bits))

    public operator fun plus(other: CLong): CLong = CLong(signExtendCLong(bits + other.bits))

    public operator fun plus(other: Long): CLong = CLong(signExtendCLong(bits + other))

    public operator fun plus(other: Int): CLong = CLong(signExtendCLong(bits + other.toLong()))

    public operator fun minus(other: CLong): CLong = CLong(signExtendCLong(bits - other.bits))

    public operator fun minus(other: Long): CLong = CLong(signExtendCLong(bits - other))

    public operator fun minus(other: Int): CLong = CLong(signExtendCLong(bits - other.toLong()))

    public operator fun times(other: CLong): CLong = CLong(signExtendCLong(bits * other.bits))

    public operator fun times(other: Long): CLong = CLong(signExtendCLong(bits * other))

    public operator fun div(other: CLong): CLong {
        if (other.bits == 0L) throw ArithmeticException("/ by zero")
        if (bits == MIN.bits && other.bits == -1L) return this
        return CLong(signExtendCLong(bits / other.bits))
    }

    public operator fun rem(other: CLong): CLong {
        if (other.bits == 0L) throw ArithmeticException("/ by zero")
        if (bits == MIN.bits && other.bits == -1L) return ZERO
        return CLong(signExtendCLong(bits % other.bits))
    }

    public infix fun and(other: CLong): CLong = CLong(bits and other.bits)

    public infix fun or(other: CLong): CLong = CLong(signExtendCLong(bits or other.bits))

    public infix fun xor(other: CLong): CLong = CLong(signExtendCLong(bits xor other.bits))

    public fun inv(): CLong = CLong(signExtendCLong(bits.inv()))

    public infix fun shl(bitCount: Int): CLong =
        CLong(signExtendCLong(bits shl (bitCount and (C_LONG_WIDTH - 1))))

    public infix fun shr(bitCount: Int): CLong =
        CLong(bits shr (bitCount and (C_LONG_WIDTH - 1)))

    public operator fun inc(): CLong = CLong(signExtendCLong(bits + 1L))

    public operator fun dec(): CLong = CLong(signExtendCLong(bits - 1L))

    public override operator fun compareTo(other: CLong): Int = bits.compareTo(other.bits)

    public fun toByte(): Byte = bits.toByte()

    public fun toUByte(): UByte = bits.toUByte()

    public fun toShort(): Short = bits.toShort()

    public fun toUShort(): UShort = bits.toUShort()

    public fun toInt(): Int = bits.toInt()

    public fun toUInt(): UInt = bits.toUInt()

    public fun toLong(): Long = bits

    public fun toULong(): ULong = bits.toULong()

    public fun toFloat(): Float = bits.toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromLong(bits)

    public fun toI128(): I128 = I128.fromLong(bits)

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCInt(): CInt = CInt(bits.toInt())

    public fun toCLong(): CLong = this

    public fun toCUlong(): CUlong = CUlong(bits.toULong() and C_ULONG_MASK)

    public fun toCLonglong(): CLonglong = CLonglong(bits)

    override fun toString(): String = bits.toString()

    public companion object {
        public val BITS: UInt
            get() = C_LONG_WIDTH.toUInt()

        public val ZERO: CLong
            get() = CLong(0L)

        public val ONE: CLong
            get() = CLong(1L)

        public val MIN: CLong
            get() = CLong(signExtendCLong(1L shl (C_LONG_WIDTH - 1)))

        public val MAX: CLong
            get() = CLong((ULong.MAX_VALUE shr (65 - C_LONG_WIDTH)).toLong())

        public val MIN_VALUE: CLong
            get() = MIN

        public val MAX_VALUE: CLong
            get() = MAX
    }
}

@JvmInline
public value class CUlong internal constructor(
    internal val bits: ULong,
) : Comparable<CUlong> {
    public operator fun plus(other: CUlong): CUlong = CUlong((bits + other.bits) and C_ULONG_MASK)

    public operator fun plus(other: UInt): CUlong = CUlong((bits + other.toULong()) and C_ULONG_MASK)

    public operator fun minus(other: CUlong): CUlong = CUlong((bits - other.bits) and C_ULONG_MASK)

    public operator fun minus(other: UInt): CUlong = CUlong((bits - other.toULong()) and C_ULONG_MASK)

    public operator fun times(other: CUlong): CUlong = CUlong((bits * other.bits) and C_ULONG_MASK)

    public operator fun div(other: CUlong): CUlong {
        if (other.bits == 0uL) throw ArithmeticException("/ by zero")
        return CUlong(bits / other.bits)
    }

    public operator fun rem(other: CUlong): CUlong {
        if (other.bits == 0uL) throw ArithmeticException("/ by zero")
        return CUlong(bits % other.bits)
    }

    public infix fun and(other: CUlong): CUlong = CUlong(bits and other.bits)

    public infix fun or(other: CUlong): CUlong = CUlong((bits or other.bits) and C_ULONG_MASK)

    public infix fun xor(other: CUlong): CUlong = CUlong((bits xor other.bits) and C_ULONG_MASK)

    public fun inv(): CUlong = CUlong(bits.inv() and C_ULONG_MASK)

    public infix fun shl(bitCount: Int): CUlong =
        CUlong((bits shl (bitCount and (C_LONG_WIDTH - 1))) and C_ULONG_MASK)

    public infix fun shr(bitCount: Int): CUlong =
        CUlong(bits shr (bitCount and (C_LONG_WIDTH - 1)))

    public operator fun inc(): CUlong = CUlong((bits + 1uL) and C_ULONG_MASK)

    public operator fun dec(): CUlong = CUlong((bits - 1uL) and C_ULONG_MASK)

    public override operator fun compareTo(other: CUlong): Int = bits.compareTo(other.bits)

    public fun toByte(): Byte = bits.toByte()

    public fun toUByte(): UByte = bits.toUByte()

    public fun toShort(): Short = bits.toShort()

    public fun toUShort(): UShort = bits.toUShort()

    public fun toInt(): Int = bits.toInt()

    public fun toUInt(): UInt = bits.toUInt()

    public fun toLong(): Long = bits.toLong()

    public fun toULong(): ULong = bits

    public fun toFloat(): Float = bits.toDouble().toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromULong(bits)

    public fun toI128(): I128 = I128.fromULong(bits)

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCUint(): CUint = CUint(bits.toUInt())

    public fun toCLong(): CLong = CLong(signExtendCLong(bits.toLong()))

    public fun toCUlong(): CUlong = this

    public fun toCUlonglong(): CUlonglong = CUlonglong(bits)

    override fun toString(): String = bits.toString()

    public companion object {
        public val BITS: UInt
            get() = C_LONG_WIDTH.toUInt()

        public val ZERO: CUlong
            get() = CUlong(0uL)

        public val ONE: CUlong
            get() = CUlong(1uL)

        public val MIN: CUlong
            get() = CUlong(0uL)

        public val MAX: CUlong
            get() = CUlong(C_ULONG_MASK)

        public val MIN_VALUE: CUlong
            get() = MIN

        public val MAX_VALUE: CUlong
            get() = MAX
    }
}

@JvmInline
public value class CLonglong internal constructor(
    internal val bits: Long,
) : Comparable<CLonglong> {
    public operator fun unaryPlus(): CLonglong = this

    public operator fun unaryMinus(): CLonglong = CLonglong(-bits)

    public operator fun plus(other: CLonglong): CLonglong = CLonglong(bits + other.bits)

    public operator fun minus(other: CLonglong): CLonglong = CLonglong(bits - other.bits)

    public operator fun times(other: CLonglong): CLonglong = CLonglong(bits * other.bits)

    public operator fun div(other: CLonglong): CLonglong =
        if (bits == Long.MIN_VALUE && other.bits == -1L) this else CLonglong(bits / other.bits)

    public operator fun rem(other: CLonglong): CLonglong =
        if (bits == Long.MIN_VALUE && other.bits == -1L) ZERO else CLonglong(bits % other.bits)

    public infix fun and(other: CLonglong): CLonglong = CLonglong(bits and other.bits)

    public infix fun or(other: CLonglong): CLonglong = CLonglong(bits or other.bits)

    public infix fun xor(other: CLonglong): CLonglong = CLonglong(bits xor other.bits)

    public fun inv(): CLonglong = CLonglong(bits.inv())

    public infix fun shl(bitCount: Int): CLonglong = CLonglong(bits shl (bitCount and 63))

    public infix fun shr(bitCount: Int): CLonglong = CLonglong(bits shr (bitCount and 63))

    public operator fun inc(): CLonglong = CLonglong(bits + 1L)

    public operator fun dec(): CLonglong = CLonglong(bits - 1L)

    public override operator fun compareTo(other: CLonglong): Int = bits.compareTo(other.bits)

    public fun toByte(): Byte = bits.toByte()

    public fun toUByte(): UByte = bits.toUByte()

    public fun toShort(): Short = bits.toShort()

    public fun toUShort(): UShort = bits.toUShort()

    public fun toInt(): Int = bits.toInt()

    public fun toUInt(): UInt = bits.toUInt()

    public fun toLong(): Long = bits

    public fun toULong(): ULong = bits.toULong()

    public fun toFloat(): Float = bits.toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromLong(bits)

    public fun toI128(): I128 = I128.fromLong(bits)

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCLong(): CLong = bits.toCLong()

    public fun toCLonglong(): CLonglong = this

    public fun toCUlonglong(): CUlonglong = CUlonglong(bits.toULong())

    override fun toString(): String = bits.toString()

    public companion object {
        public const val BITS: UInt = 64u
        public val ZERO: CLonglong = CLonglong(0L)
        public val ONE: CLonglong = CLonglong(1L)
        public val MIN: CLonglong = CLonglong(Long.MIN_VALUE)
        public val MAX: CLonglong = CLonglong(Long.MAX_VALUE)
        public val MIN_VALUE: CLonglong = MIN
        public val MAX_VALUE: CLonglong = MAX
    }
}

@JvmInline
public value class CUlonglong internal constructor(
    internal val bits: ULong,
) : Comparable<CUlonglong> {
    public operator fun plus(other: CUlonglong): CUlonglong = CUlonglong(bits + other.bits)

    public operator fun minus(other: CUlonglong): CUlonglong = CUlonglong(bits - other.bits)

    public operator fun times(other: CUlonglong): CUlonglong = CUlonglong(bits * other.bits)

    public operator fun div(other: CUlonglong): CUlonglong = CUlonglong(bits / other.bits)

    public operator fun rem(other: CUlonglong): CUlonglong = CUlonglong(bits % other.bits)

    public infix fun and(other: CUlonglong): CUlonglong = CUlonglong(bits and other.bits)

    public infix fun or(other: CUlonglong): CUlonglong = CUlonglong(bits or other.bits)

    public infix fun xor(other: CUlonglong): CUlonglong = CUlonglong(bits xor other.bits)

    public fun inv(): CUlonglong = CUlonglong(bits.inv())

    public infix fun shl(bitCount: Int): CUlonglong = CUlonglong(bits shl (bitCount and 63))

    public infix fun shr(bitCount: Int): CUlonglong = CUlonglong(bits shr (bitCount and 63))

    public operator fun inc(): CUlonglong = CUlonglong(bits + 1uL)

    public operator fun dec(): CUlonglong = CUlonglong(bits - 1uL)

    public override operator fun compareTo(other: CUlonglong): Int = bits.compareTo(other.bits)

    public fun toByte(): Byte = bits.toByte()

    public fun toUByte(): UByte = bits.toUByte()

    public fun toShort(): Short = bits.toShort()

    public fun toUShort(): UShort = bits.toUShort()

    public fun toInt(): Int = bits.toInt()

    public fun toUInt(): UInt = bits.toUInt()

    public fun toLong(): Long = bits.toLong()

    public fun toULong(): ULong = bits

    public fun toFloat(): Float = bits.toFloat()

    public fun toDouble(): Double = bits.toDouble()

    public fun toU128(): U128 = U128.fromULong(bits)

    public fun toI128(): I128 = I128.fromULong(bits)

    public fun toUsize(): Usize = bits.toUsize()

    public fun toIsize(): Isize = bits.toIsize()

    public fun toCUlong(): CUlong = bits.toCUlong()

    public fun toCLonglong(): CLonglong = CLonglong(bits.toLong())

    public fun toCUlonglong(): CUlonglong = this

    override fun toString(): String = bits.toString()

    public companion object {
        public const val BITS: UInt = 64u
        public val ZERO: CUlonglong = CUlonglong(0uL)
        public val ONE: CUlonglong = CUlonglong(1uL)
        public val MIN: CUlonglong = CUlonglong(ULong.MIN_VALUE)
        public val MAX: CUlonglong = CUlonglong(ULong.MAX_VALUE)
        public val MIN_VALUE: CUlonglong = MIN
        public val MAX_VALUE: CUlonglong = MAX
    }
}

@JvmInline
public value class CFloat internal constructor(
    internal val value: Float,
) : Comparable<CFloat> {
    public operator fun unaryPlus(): CFloat = this

    public operator fun unaryMinus(): CFloat = CFloat(-value)

    public operator fun plus(other: CFloat): CFloat = CFloat(value + other.value)

    public operator fun minus(other: CFloat): CFloat = CFloat(value - other.value)

    public operator fun times(other: CFloat): CFloat = CFloat(value * other.value)

    public operator fun div(other: CFloat): CFloat = CFloat(value / other.value)

    public operator fun rem(other: CFloat): CFloat = CFloat(value % other.value)

    public override operator fun compareTo(other: CFloat): Int = value.compareTo(other.value)

    public fun toFloat(): Float = value

    public fun toDouble(): Double = value.toDouble()

    public fun toByte(): Byte = value.toInt().toByte()

    public fun toShort(): Short = value.toInt().toShort()

    public fun toInt(): Int = value.toInt()

    public fun toLong(): Long = value.toLong()

    public fun toUsize(): Usize = value.toUsize()

    public fun toIsize(): Isize = value.toIsize()

    public fun toCFloat(): CFloat = this

    public fun toCDouble(): CDouble = CDouble(value.toDouble())

    public fun toBits(): UInt = value.toBits().toUInt()

    public fun toRawBits(): UInt = value.toRawBits().toUInt()

    override fun toString(): String = value.toString()

    public companion object {
        public val ZERO: CFloat = CFloat(0.0f)
        public val MIN: CFloat = CFloat(-Float.MAX_VALUE)
        public val MAX: CFloat = CFloat(Float.MAX_VALUE)
        public val NAN: CFloat = CFloat(Float.NaN)
        public val INFINITY: CFloat = CFloat(Float.POSITIVE_INFINITY)
        public val NEG_INFINITY: CFloat = CFloat(Float.NEGATIVE_INFINITY)

        public fun fromBits(bits: UInt): CFloat = CFloat(Float.fromBits(bits.toInt()))
    }
}

@JvmInline
public value class CDouble internal constructor(
    internal val value: Double,
) : Comparable<CDouble> {
    public operator fun unaryPlus(): CDouble = this

    public operator fun unaryMinus(): CDouble = CDouble(-value)

    public operator fun plus(other: CDouble): CDouble = CDouble(value + other.value)

    public operator fun minus(other: CDouble): CDouble = CDouble(value - other.value)

    public operator fun times(other: CDouble): CDouble = CDouble(value * other.value)

    public operator fun div(other: CDouble): CDouble = CDouble(value / other.value)

    public operator fun rem(other: CDouble): CDouble = CDouble(value % other.value)

    public override operator fun compareTo(other: CDouble): Int = value.compareTo(other.value)

    public fun toFloat(): Float = value.toFloat()

    public fun toDouble(): Double = value

    public fun toByte(): Byte = value.toInt().toByte()

    public fun toShort(): Short = value.toInt().toShort()

    public fun toInt(): Int = value.toInt()

    public fun toLong(): Long = value.toLong()

    public fun toUsize(): Usize = value.toUsize()

    public fun toIsize(): Isize = value.toIsize()

    public fun toCFloat(): CFloat = CFloat(value.toFloat())

    public fun toCDouble(): CDouble = this

    public fun toBits(): ULong = value.toBits().toULong()

    public fun toRawBits(): ULong = value.toRawBits().toULong()

    override fun toString(): String = value.toString()

    public companion object {
        public val ZERO: CDouble = CDouble(0.0)
        public val MIN: CDouble = CDouble(-Double.MAX_VALUE)
        public val MAX: CDouble = CDouble(Double.MAX_VALUE)
        public val NAN: CDouble = CDouble(Double.NaN)
        public val INFINITY: CDouble = CDouble(Double.POSITIVE_INFINITY)
        public val NEG_INFINITY: CDouble = CDouble(Double.NEGATIVE_INFINITY)

        public fun fromBits(bits: ULong): CDouble = CDouble(Double.fromBits(bits.toLong()))
    }
}

// ---- Conversions (`as`) from Kotlin primitives and pointer-sized integers ----
public fun Byte.toCChar(): CChar = CChar(this.toUByte())
public fun UByte.toCChar(): CChar = CChar(this)
public fun Short.toCChar(): CChar = CChar(this.toUByte())
public fun UShort.toCChar(): CChar = CChar(this.toUByte())
public fun Int.toCChar(): CChar = CChar(this.toUByte())
public fun UInt.toCChar(): CChar = CChar(this.toUByte())
public fun Long.toCChar(): CChar = CChar(this.toUByte())
public fun ULong.toCChar(): CChar = CChar(this.toUByte())
public fun Usize.toCChar(): CChar = CChar(this.toUByte())
public fun Isize.toCChar(): CChar = CChar(this.toUByte())

public fun Byte.toCSchar(): CSchar = CSchar(this)
public fun UByte.toCSchar(): CSchar = CSchar(this.toByte())
public fun Short.toCSchar(): CSchar = CSchar(this.toByte())
public fun UShort.toCSchar(): CSchar = CSchar(this.toByte())
public fun Int.toCSchar(): CSchar = CSchar(this.toByte())
public fun UInt.toCSchar(): CSchar = CSchar(this.toByte())
public fun Long.toCSchar(): CSchar = CSchar(this.toByte())
public fun ULong.toCSchar(): CSchar = CSchar(this.toByte())
public fun Usize.toCSchar(): CSchar = CSchar(this.toByte())
public fun Isize.toCSchar(): CSchar = CSchar(this.toByte())

public fun Byte.toCUchar(): CUchar = CUchar(this.toUByte())
public fun UByte.toCUchar(): CUchar = CUchar(this)
public fun Short.toCUchar(): CUchar = CUchar(this.toUByte())
public fun UShort.toCUchar(): CUchar = CUchar(this.toUByte())
public fun Int.toCUchar(): CUchar = CUchar(this.toUByte())
public fun UInt.toCUchar(): CUchar = CUchar(this.toUByte())
public fun Long.toCUchar(): CUchar = CUchar(this.toUByte())
public fun ULong.toCUchar(): CUchar = CUchar(this.toUByte())
public fun Usize.toCUchar(): CUchar = CUchar(this.toUByte())
public fun Isize.toCUchar(): CUchar = CUchar(this.toUByte())

public fun Byte.toCShort(): CShort = CShort(this.toShort())
public fun UByte.toCShort(): CShort = CShort(this.toShort())
public fun Short.toCShort(): CShort = CShort(this)
public fun UShort.toCShort(): CShort = CShort(this.toShort())
public fun Int.toCShort(): CShort = CShort(this.toShort())
public fun UInt.toCShort(): CShort = CShort(this.toShort())
public fun Long.toCShort(): CShort = CShort(this.toShort())
public fun ULong.toCShort(): CShort = CShort(this.toShort())
public fun Usize.toCShort(): CShort = CShort(this.toShort())
public fun Isize.toCShort(): CShort = CShort(this.toShort())

public fun Byte.toCUshort(): CUshort = CUshort(this.toUShort())
public fun UByte.toCUshort(): CUshort = CUshort(this.toUShort())
public fun Short.toCUshort(): CUshort = CUshort(this.toUShort())
public fun UShort.toCUshort(): CUshort = CUshort(this)
public fun Int.toCUshort(): CUshort = CUshort(this.toUShort())
public fun UInt.toCUshort(): CUshort = CUshort(this.toUShort())
public fun Long.toCUshort(): CUshort = CUshort(this.toUShort())
public fun ULong.toCUshort(): CUshort = CUshort(this.toUShort())
public fun Usize.toCUshort(): CUshort = CUshort(this.toUShort())
public fun Isize.toCUshort(): CUshort = CUshort(this.toUShort())

public fun Byte.toCInt(): CInt = CInt(this.toInt())
public fun UByte.toCInt(): CInt = CInt(this.toInt())
public fun Short.toCInt(): CInt = CInt(this.toInt())
public fun UShort.toCInt(): CInt = CInt(this.toInt())
public fun Int.toCInt(): CInt = CInt(this)
public fun UInt.toCInt(): CInt = CInt(this.toInt())
public fun Long.toCInt(): CInt = CInt(this.toInt())
public fun ULong.toCInt(): CInt = CInt(this.toInt())
public fun Float.toCInt(): CInt = CInt(this.toInt())
public fun Double.toCInt(): CInt = CInt(this.toInt())
public fun Usize.toCInt(): CInt = CInt(this.toInt())
public fun Isize.toCInt(): CInt = CInt(this.toInt())

public fun Byte.toCUint(): CUint = CUint(this.toUInt())
public fun UByte.toCUint(): CUint = CUint(this.toUInt())
public fun Short.toCUint(): CUint = CUint(this.toUInt())
public fun UShort.toCUint(): CUint = CUint(this.toUInt())
public fun Int.toCUint(): CUint = CUint(this.toUInt())
public fun UInt.toCUint(): CUint = CUint(this)
public fun Long.toCUint(): CUint = CUint(this.toUInt())
public fun ULong.toCUint(): CUint = CUint(this.toUInt())
public fun Float.toCUint(): CUint = CUint(this.toUInt())
public fun Double.toCUint(): CUint = CUint(this.toUInt())
public fun Usize.toCUint(): CUint = CUint(this.toUInt())
public fun Isize.toCUint(): CUint = CUint(this.toUInt())

public fun Byte.toCLong(): CLong = CLong(this.toLong())
public fun UByte.toCLong(): CLong = CLong(this.toLong())
public fun Short.toCLong(): CLong = CLong(this.toLong())
public fun UShort.toCLong(): CLong = CLong(this.toLong())
public fun Int.toCLong(): CLong = CLong(this.toLong())
public fun UInt.toCLong(): CLong = CLong(signExtendCLong(this.toLong()))
public fun Long.toCLong(): CLong = CLong(signExtendCLong(this))
public fun ULong.toCLong(): CLong = CLong(signExtendCLong(this.toLong()))
public fun Float.toCLong(): CLong = CLong(signExtendCLong(this.toLong()))
public fun Double.toCLong(): CLong = CLong(signExtendCLong(this.toLong()))
public fun Usize.toCLong(): CLong = this.toLong().toCLong()
public fun Isize.toCLong(): CLong = this.toLong().toCLong()

public fun Byte.toCUlong(): CUlong = CUlong(this.toLong().toULong() and C_ULONG_MASK)
public fun UByte.toCUlong(): CUlong = CUlong(this.toULong() and C_ULONG_MASK)
public fun Short.toCUlong(): CUlong = CUlong(this.toLong().toULong() and C_ULONG_MASK)
public fun UShort.toCUlong(): CUlong = CUlong(this.toULong() and C_ULONG_MASK)
public fun Int.toCUlong(): CUlong = CUlong(this.toLong().toULong() and C_ULONG_MASK)
public fun UInt.toCUlong(): CUlong = CUlong(this.toULong() and C_ULONG_MASK)
public fun Long.toCUlong(): CUlong = CUlong(this.toULong() and C_ULONG_MASK)
public fun ULong.toCUlong(): CUlong = CUlong(this and C_ULONG_MASK)
public fun Float.toCUlong(): CUlong = CUlong(this.toDouble().toUsize().toULong() and C_ULONG_MASK)
public fun Double.toCUlong(): CUlong = CUlong(this.toUsize().toULong() and C_ULONG_MASK)
public fun Usize.toCUlong(): CUlong = this.toULong().toCUlong()
public fun Isize.toCUlong(): CUlong = this.toULong().toCUlong()

public fun Byte.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun UByte.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun Short.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun UShort.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun Int.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun UInt.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun Long.toCLonglong(): CLonglong = CLonglong(this)
public fun ULong.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun Float.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun Double.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun Usize.toCLonglong(): CLonglong = CLonglong(this.toLong())
public fun Isize.toCLonglong(): CLonglong = CLonglong(this.toLong())

public fun Byte.toCUlonglong(): CUlonglong = CUlonglong(this.toLong().toULong())
public fun UByte.toCUlonglong(): CUlonglong = CUlonglong(this.toULong())
public fun Short.toCUlonglong(): CUlonglong = CUlonglong(this.toLong().toULong())
public fun UShort.toCUlonglong(): CUlonglong = CUlonglong(this.toULong())
public fun Int.toCUlonglong(): CUlonglong = CUlonglong(this.toLong().toULong())
public fun UInt.toCUlonglong(): CUlonglong = CUlonglong(this.toULong())
public fun Long.toCUlonglong(): CUlonglong = CUlonglong(this.toULong())
public fun ULong.toCUlonglong(): CUlonglong = CUlonglong(this)
public fun Float.toCUlonglong(): CUlonglong = CUlonglong(this.toULong())
public fun Double.toCUlonglong(): CUlonglong = CUlonglong(this.toULong())
public fun Usize.toCUlonglong(): CUlonglong = CUlonglong(this.toULong())
public fun Isize.toCUlonglong(): CUlonglong = CUlonglong(this.toULong())

public fun Byte.toCFloat(): CFloat = CFloat(this.toFloat())
public fun UByte.toCFloat(): CFloat = CFloat(this.toFloat())
public fun Short.toCFloat(): CFloat = CFloat(this.toFloat())
public fun UShort.toCFloat(): CFloat = CFloat(this.toFloat())
public fun Int.toCFloat(): CFloat = CFloat(this.toFloat())
public fun UInt.toCFloat(): CFloat = CFloat(this.toFloat())
public fun Long.toCFloat(): CFloat = CFloat(this.toFloat())
public fun ULong.toCFloat(): CFloat = CFloat(this.toFloat())
public fun Float.toCFloat(): CFloat = CFloat(this)
public fun Double.toCFloat(): CFloat = CFloat(this.toFloat())
public fun Usize.toCFloat(): CFloat = CFloat(this.toFloat())
public fun Isize.toCFloat(): CFloat = CFloat(this.toFloat())

public fun Byte.toCDouble(): CDouble = CDouble(this.toDouble())
public fun UByte.toCDouble(): CDouble = CDouble(this.toDouble())
public fun Short.toCDouble(): CDouble = CDouble(this.toDouble())
public fun UShort.toCDouble(): CDouble = CDouble(this.toDouble())
public fun Int.toCDouble(): CDouble = CDouble(this.toDouble())
public fun UInt.toCDouble(): CDouble = CDouble(this.toDouble())
public fun Long.toCDouble(): CDouble = CDouble(this.toDouble())
public fun ULong.toCDouble(): CDouble = CDouble(this.toDouble())
public fun Float.toCDouble(): CDouble = CDouble(this.toDouble())
public fun Double.toCDouble(): CDouble = CDouble(this)
public fun Usize.toCDouble(): CDouble = CDouble(this.toDouble())
public fun Isize.toCDouble(): CDouble = CDouble(this.toDouble())

/**
 * Equivalent to C's `size_t` type, from `stddef.h` (or `cstddef` for C++).
 */
public typealias CSizeT = Usize

/**
 * Equivalent to C's `ptrdiff_t` type, from `stddef.h` (or `cstddef` for C++).
 */
public typealias CPtrdiffT = Isize

/**
 * Equivalent to C's `ssize_t` (on POSIX) or `SSIZE_T` (on Windows) type.
 */
public typealias CSsizeT = Isize
