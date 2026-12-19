// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core

import io.github.kotlinmania.rustlang.core.array.RustArray
import io.github.kotlinmania.rustlang.core.intrinsics.kmI128DivRem
import io.github.kotlinmania.rustlang.core.intrinsics.kmI128Shr
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonBitAnd
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonBitNot
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonBitOr
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonBitXor
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonLoad128
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonStore128
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmU128Add
import io.github.kotlinmania.rustlang.core.intrinsics.kmU128DivRem
import io.github.kotlinmania.rustlang.core.intrinsics.kmU128Mul
import io.github.kotlinmania.rustlang.core.intrinsics.kmU128Shl
import io.github.kotlinmania.rustlang.core.intrinsics.kmU128Shr
import io.github.kotlinmania.rustlang.core.intrinsics.kmU128Sub
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef

public class U128(
    public val high: ULong = 0uL,
    public val low: ULong = 0uL,
) : Comparable<U128> {
    public infix fun shr(bitCount: Int): U128 {
        val out = kmU128Shr(low, high, (bitCount and 127).toUInt())
        return U128(out.hi, out.lo)
    }

    public infix fun shl(bitCount: Int): U128 {
        val out = kmU128Shl(low, high, (bitCount and 127).toUInt())
        return U128(out.hi, out.lo)
    }

    public infix fun and(other: U128): U128 {
        val out = kmNeonBitAnd(low, high, other.low, other.high)
        return U128(out.hi, out.lo)
    }
    public infix fun and(mask: ULong): U128 = U128(0uL, low and mask)
    public infix fun and(mask: UInt): U128 = U128(0uL, low and mask.toULong())
    public infix fun and(mask: Long): U128 = and(fromLong(mask))
    public infix fun and(mask: Int): U128 = and(fromLong(mask.toLong()))

    public infix fun or(other: U128): U128 {
        val out = kmNeonBitOr(low, high, other.low, other.high)
        return U128(out.hi, out.lo)
    }
    public infix fun or(mask: ULong): U128 = U128(high, low or mask)
    public infix fun or(mask: UInt): U128 = U128(high, low or mask.toULong())
    public infix fun or(mask: Long): U128 = or(fromLong(mask))
    public infix fun or(mask: Int): U128 = or(fromLong(mask.toLong()))

    public infix fun xor(other: U128): U128 {
        val out = kmNeonBitXor(low, high, other.low, other.high)
        return U128(out.hi, out.lo)
    }
    public infix fun xor(mask: ULong): U128 = U128(high, low xor mask)
    public infix fun xor(mask: UInt): U128 = U128(high, low xor mask.toULong())
    public infix fun xor(mask: Long): U128 = xor(fromLong(mask))
    public infix fun xor(mask: Int): U128 = xor(fromLong(mask.toLong()))

    public fun inv(): U128 {
        val out = kmNeonBitNot(low, high)
        return U128(out.hi, out.lo)
    }

    public operator fun plus(other: U128): U128 {
        val out = kmU128Add(low, high, other.low, other.high)
        return U128(out.hi, out.lo)
    }

    public operator fun minus(other: U128): U128 {
        val out = kmU128Sub(low, high, other.low, other.high)
        return U128(out.hi, out.lo)
    }

    public operator fun times(other: U128): U128 {
        val out = kmU128Mul(low, high, other.low, other.high)
        return U128(out.hi, out.lo)
    }

    public operator fun div(other: U128): U128 = divRem(other).first
    public operator fun rem(other: U128): U128 = divRem(other).second

    public fun countOnes(): UInt = (high.countOneBits() + low.countOneBits()).toUInt()

    public fun pow(exp: UInt): U128 {
        var acc = ONE
        var b = this
        var e = exp
        while (e > 0u) {
            if ((e and 1u) != 0u) acc *= b
            e = e shr 1
            if (e > 0u) b *= b
        }
        return acc
    }

    private fun divRem(divisor: U128): Pair<U128, U128> {
        if (divisor.high == 0uL && divisor.low == 0uL) throw ArithmeticException("/ by zero")
        val out = kmU128DivRem(low, high, divisor.low, divisor.high)
        return Pair(U128(out.qHi, out.qLo), U128(out.rHi, out.rLo))
    }

    public fun toByte(): Byte = low.toByte()
    public fun toUByte(): UByte = low.toUByte()
    public fun toShort(): Short = low.toShort()
    public fun toUShort(): UShort = low.toUShort()
    public fun toInt(): Int = low.toInt()
    public fun toUInt(): UInt = low.toUInt()
    public fun toLong(): Long = low.toLong()
    public fun toULong(): ULong = low
    public fun toFloat(): Float = high.toDouble().toFloat() * 18446744073709551616.0f + low.toDouble().toFloat()
    public fun toDouble(): Double = high.toDouble() * 18446744073709551616.0 + low.toDouble()
    public fun toU128(): U128 = this
    public fun toI128(): I128 = I128(high.toLong(), low)

    public fun toBeBytes(): RustArray<UByte> =
        RustArray.of(
            PrimitiveLayouts.U8,
            (high shr 56).toUByte(),
            (high shr 48).toUByte(),
            (high shr 40).toUByte(),
            (high shr 32).toUByte(),
            (high shr 24).toUByte(),
            (high shr 16).toUByte(),
            (high shr 8).toUByte(),
            high.toUByte(),
            (low shr 56).toUByte(),
            (low shr 48).toUByte(),
            (low shr 40).toUByte(),
            (low shr 32).toUByte(),
            (low shr 24).toUByte(),
            (low shr 16).toUByte(),
            (low shr 8).toUByte(),
            low.toUByte(),
        )

    public fun toLeBytes(): RustArray<UByte> =
        RustArray.of(
            PrimitiveLayouts.U8,
            low.toUByte(),
            (low shr 8).toUByte(),
            (low shr 16).toUByte(),
            (low shr 24).toUByte(),
            (low shr 32).toUByte(),
            (low shr 40).toUByte(),
            (low shr 48).toUByte(),
            (low shr 56).toUByte(),
            high.toUByte(),
            (high shr 8).toUByte(),
            (high shr 16).toUByte(),
            (high shr 24).toUByte(),
            (high shr 32).toUByte(),
            (high shr 40).toUByte(),
            (high shr 48).toUByte(),
            (high shr 56).toUByte(),
        )

    public fun toNeBytes(): RustArray<UByte> = toLeBytes()

    public fun writeNative(addr: Long) {
        kmNeonStore128(addr, low, high)
    }

    public fun writeLeSlice(dst: SliceMut<UByte>) {
        require(dst.len >= 16u.toUsize()) { "U128.writeLeSlice requires >= 16 bytes, got ${dst.len}" }
        kmNeonStore128(dst.rawAddress, low, high)
    }

    public fun writeBeSlice(dst: SliceMut<UByte>) {
        require(dst.len >= 16u.toUsize()) { "U128.writeBeSlice requires >= 16 bytes, got ${dst.len}" }
        val base = dst.rawAddress
        for (i in 0 until 8) {
            kmStoreU8(base + i.toLong(), (high shr ((7 - i) * 8)).toUByte())
        }
        for (i in 0 until 8) {
            kmStoreU8(base + (8 + i).toLong(), (low shr ((7 - i) * 8)).toUByte())
        }
    }

    public override operator fun compareTo(other: U128): Int {
        val hc = high.compareTo(other.high)
        return if (hc != 0) hc else low.compareTo(other.low)
    }

    override fun equals(other: Any?): Boolean =
        other is U128 && high == other.high && low == other.low

    override fun hashCode(): Int = 31 * high.hashCode() + low.hashCode()

    override fun toString(): String {
        if (high == 0uL) return low.toString()
        val ten = U128(0uL, 10uL)
        val sb = StringBuilder()
        var cur = this
        while (cur.high != 0uL || cur.low != 0uL) {
            val (q, r) = cur.divRem(ten)
            sb.append(('0'.code + r.low.toInt()).toChar())
            cur = q
        }
        return sb.reverse().toString()
    }

    public companion object {
        public val ZERO: U128 = U128(0uL, 0uL)
        public val ONE: U128 = U128(0uL, 1uL)
        public val MIN: U128 = ZERO
        public val MAX: U128 = U128(ULong.MAX_VALUE, ULong.MAX_VALUE)
        public val MIN_VALUE: U128 = MIN
        public val MAX_VALUE: U128 = MAX

        public fun fromULong(v: ULong): U128 = U128(0uL, v)
        public fun fromUInt(v: UInt): U128 = U128(0uL, v.toULong())
        public fun fromUShort(v: UShort): U128 = U128(0uL, v.toULong())
        public fun fromUByte(v: UByte): U128 = U128(0uL, v.toULong())
        public fun fromLong(v: Long): U128 = U128(if (v < 0L) ULong.MAX_VALUE else 0uL, v.toULong())
        public fun fromInt(v: Int): U128 = fromLong(v.toLong())
        public fun fromShort(v: Short): U128 = fromLong(v.toLong())
        public fun fromByte(v: Byte): U128 = fromLong(v.toLong())

        public fun fromBeBytes(bytes: UByteArray): U128 {
            var hi = 0uL
            var lo = 0uL
            for (i in 0 until 8) hi = (hi shl 8) or bytes[i].toULong()
            for (i in 8 until 16) lo = (lo shl 8) or bytes[i].toULong()
            return U128(hi, lo)
        }

        public fun fromBeBytes(bytes: List<UByte>): U128 {
            var hi = 0uL
            var lo = 0uL
            for (i in 0 until 8) hi = (hi shl 8) or bytes[i].toULong()
            for (i in 8 until 16) lo = (lo shl 8) or bytes[i].toULong()
            return U128(hi, lo)
        }

        public fun fromLeBytes(bytes: UByteArray): U128 {
            var hi = 0uL
            var lo = 0uL
            for (i in 7 downTo 0) lo = (lo shl 8) or bytes[i].toULong()
            for (i in 15 downTo 8) hi = (hi shl 8) or bytes[i].toULong()
            return U128(hi, lo)
        }

        public fun fromBeBytes(bytes: SliceRef<UByte>): U128 = fromBeSlice(bytes)
        public fun fromLeBytes(bytes: SliceRef<UByte>): U128 = fromLeSlice(bytes)
        public fun fromNeBytes(bytes: SliceRef<UByte>): U128 = fromLeSlice(bytes)

        public fun fromLeBytes(bytes: List<UByte>): U128 {
            var hi = 0uL
            var lo = 0uL
            for (i in 7 downTo 0) lo = (lo shl 8) or bytes[i].toULong()
            for (i in 15 downTo 8) hi = (hi shl 8) or bytes[i].toULong()
            return U128(hi, lo)
        }

        public fun readNative(addr: Long): U128 {
            val v = kmNeonLoad128(addr)
            return U128(v.hi, v.lo)
        }

        public fun fromLeSlice(bytes: SliceRef<UByte>): U128 {
            require(bytes.len >= 16u.toUsize()) { "U128.fromLeSlice requires >= 16 bytes, got ${bytes.len}" }
            val v = kmNeonLoad128(bytes.rawAddress)
            return U128(v.hi, v.lo)
        }

        public fun fromBeSlice(bytes: SliceRef<UByte>): U128 {
            require(bytes.len >= 16u.toUsize()) { "U128.fromBeSlice requires >= 16 bytes, got ${bytes.len}" }
            val base = bytes.rawAddress
            var hi = 0uL
            var lo = 0uL
            for (i in 0 until 8) hi = (hi shl 8) or kmLoadU8(base + i.toLong()).toULong()
            for (i in 8 until 16) lo = (lo shl 8) or kmLoadU8(base + i.toLong()).toULong()
            return U128(hi, lo)
        }
    }
}

public class I128(
    public val high: Long = 0L,
    public val low: ULong = 0uL,
) : Comparable<I128> {
    public infix fun shr(bitCount: Int): I128 {
        val out = kmI128Shr(low, high.toULong(), (bitCount and 127).toUInt())
        return I128(out.hi.toLong(), out.lo)
    }

    public infix fun shl(bitCount: Int): I128 {
        val out = kmU128Shl(low, high.toULong(), (bitCount and 127).toUInt())
        return I128(out.hi.toLong(), out.lo)
    }

    public infix fun and(other: I128): I128 {
        val out = kmNeonBitAnd(low, high.toULong(), other.low, other.high.toULong())
        return I128(out.hi.toLong(), out.lo)
    }
    public infix fun and(mask: Long): I128 = and(fromLong(mask))
    public infix fun and(mask: Int): I128 = and(fromLong(mask.toLong()))
    public infix fun and(mask: ULong): I128 = I128(0L, low and mask)
    public infix fun and(mask: UInt): I128 = I128(0L, low and mask.toULong())

    public infix fun or(other: I128): I128 {
        val out = kmNeonBitOr(low, high.toULong(), other.low, other.high.toULong())
        return I128(out.hi.toLong(), out.lo)
    }
    public infix fun or(mask: Long): I128 = or(fromLong(mask))
    public infix fun or(mask: Int): I128 = or(fromLong(mask.toLong()))
    public infix fun or(mask: ULong): I128 = I128(high, low or mask)
    public infix fun or(mask: UInt): I128 = I128(high, low or mask.toULong())

    public infix fun xor(other: I128): I128 {
        val out = kmNeonBitXor(low, high.toULong(), other.low, other.high.toULong())
        return I128(out.hi.toLong(), out.lo)
    }
    public infix fun xor(mask: Long): I128 = xor(fromLong(mask))
    public infix fun xor(mask: Int): I128 = xor(fromLong(mask.toLong()))
    public infix fun xor(mask: ULong): I128 = I128(high, low xor mask)
    public infix fun xor(mask: UInt): I128 = I128(high, low xor mask.toULong())

    public fun inv(): I128 {
        val out = kmNeonBitNot(low, high.toULong())
        return I128(out.hi.toLong(), out.lo)
    }

    public operator fun unaryMinus(): I128 {
        val invLow = low.inv() + 1uL
        val carry = if (invLow == 0uL) 1L else 0L
        return I128(high.inv() + carry, invLow)
    }

    public operator fun plus(other: I128): I128 {
        val out = kmU128Add(low, high.toULong(), other.low, other.high.toULong())
        return I128(out.hi.toLong(), out.lo)
    }

    public operator fun minus(other: I128): I128 {
        val out = kmU128Sub(low, high.toULong(), other.low, other.high.toULong())
        return I128(out.hi.toLong(), out.lo)
    }

    public operator fun times(other: I128): I128 {
        val out = kmU128Mul(low, high.toULong(), other.low, other.high.toULong())
        return I128(out.hi.toLong(), out.lo)
    }

    public operator fun div(other: I128): I128 {
        if (other.high == 0L && other.low == 0uL) throw ArithmeticException("/ by zero")
        val out = kmI128DivRem(low, high.toULong(), other.low, other.high.toULong())
        return I128(out.qHi.toLong(), out.qLo)
    }

    public operator fun rem(other: I128): I128 {
        if (other.high == 0L && other.low == 0uL) throw ArithmeticException("/ by zero")
        val out = kmI128DivRem(low, high.toULong(), other.low, other.high.toULong())
        return I128(out.rHi.toLong(), out.rLo)
    }

    public fun toByte(): Byte = low.toByte()
    public fun toUByte(): UByte = low.toUByte()
    public fun toShort(): Short = low.toShort()
    public fun toUShort(): UShort = low.toUShort()
    public fun toInt(): Int = low.toInt()
    public fun toUInt(): UInt = low.toUInt()
    public fun toLong(): Long = low.toLong()
    public fun toULong(): ULong = low
    public fun toFloat(): Float = toDouble().toFloat()
    public fun toDouble(): Double =
        if (high < 0L) {
            val mag = -this
            -(U128(mag.high.toULong(), mag.low).toDouble())
        } else {
            U128(high.toULong(), low).toDouble()
        }
    public fun toU128(): U128 = U128(high.toULong(), low)
    public fun toI128(): I128 = this

    public fun toBeBytes(): RustArray<UByte> = U128(high.toULong(), low).toBeBytes()
    public fun toLeBytes(): RustArray<UByte> = U128(high.toULong(), low).toLeBytes()
    public fun toNeBytes(): RustArray<UByte> = U128(high.toULong(), low).toNeBytes()

    public fun writeNative(addr: Long) {
        kmNeonStore128(addr, low, high.toULong())
    }

    public fun writeLeSlice(dst: SliceMut<UByte>) {
        toU128().writeLeSlice(dst)
    }

    public fun writeBeSlice(dst: SliceMut<UByte>) {
        toU128().writeBeSlice(dst)
    }

    public fun countOnes(): UInt = toU128().countOnes()

    public fun pow(exp: UInt): I128 {
        var acc = ONE
        var b = this
        var e = exp
        while (e > 0u) {
            if ((e and 1u) != 0u) acc *= b
            e = e shr 1
            if (e > 0u) b *= b
        }
        return acc
    }

    public override operator fun compareTo(other: I128): Int {
        val hc = high.compareTo(other.high)
        return if (hc != 0) hc else low.compareTo(other.low)
    }

    override fun equals(other: Any?): Boolean =
        other is I128 && high == other.high && low == other.low

    override fun hashCode(): Int = 31 * high.hashCode() + low.hashCode()

    override fun toString(): String {
        if (high >= 0L) return U128(high.toULong(), low).toString()
        val mag = -this
        return "-${U128(mag.high.toULong(), mag.low)}"
    }

    public companion object {
        public val ZERO: I128 = I128(0L, 0uL)
        public val ONE: I128 = I128(0L, 1uL)
        public val MIN: I128 = I128(Long.MIN_VALUE, 0uL)
        public val MAX: I128 = I128(Long.MAX_VALUE, ULong.MAX_VALUE)
        public val MIN_VALUE: I128 = MIN
        public val MAX_VALUE: I128 = MAX

        public fun fromLong(v: Long): I128 = I128(if (v < 0L) -1L else 0L, v.toULong())
        public fun fromInt(v: Int): I128 = fromLong(v.toLong())
        public fun fromShort(v: Short): I128 = fromLong(v.toLong())
        public fun fromByte(v: Byte): I128 = fromLong(v.toLong())
        public fun fromULong(v: ULong): I128 = I128(0L, v)
        public fun fromUInt(v: UInt): I128 = I128(0L, v.toULong())
        public fun fromUShort(v: UShort): I128 = I128(0L, v.toULong())
        public fun fromUByte(v: UByte): I128 = I128(0L, v.toULong())

        public fun fromBeBytes(bytes: SliceRef<UByte>): I128 = U128.fromBeSlice(bytes).toI128()
        public fun fromLeBytes(bytes: SliceRef<UByte>): I128 = U128.fromLeSlice(bytes).toI128()
        public fun fromNeBytes(bytes: SliceRef<UByte>): I128 = U128.fromLeSlice(bytes).toI128()

        public fun fromBeBytes(bytes: UByteArray): I128 = U128.fromBeBytes(bytes).toI128()
        public fun fromBeBytes(bytes: List<UByte>): I128 = U128.fromBeBytes(bytes).toI128()
        public fun fromLeBytes(bytes: UByteArray): I128 = U128.fromLeBytes(bytes).toI128()
        public fun fromLeBytes(bytes: List<UByte>): I128 = U128.fromLeBytes(bytes).toI128()

        public fun readNative(addr: Long): I128 {
            val v = kmNeonLoad128(addr)
            return I128(v.hi.toLong(), v.lo)
        }

        public fun fromLeSlice(bytes: SliceRef<UByte>): I128 = U128.fromLeSlice(bytes).toI128()

        public fun fromBeSlice(bytes: SliceRef<UByte>): I128 = U128.fromBeSlice(bytes).toI128()
    }
}
