// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core

import kotlin.jvm.JvmInline

internal fun signExtendIsizeBits(raw: Long): Long =
    (raw shl (64 - POINTER_WIDTH)) shr (64 - POINTER_WIDTH)

/**
 * The pointer-sized signed integer type (`isize`).
 *
 * 64 bits wide on 64-bit targets (and `wasmJs` while backed by 64-bit Node),
 * and 32 bits wide on `wasmWasi`.
 */
@JvmInline
public value class Isize internal constructor(
    internal val bits: Long,
) : Comparable<Isize> {
    public operator fun unaryPlus(): Isize = this

    public operator fun unaryMinus(): Isize = Isize(signExtendIsizeBits(-bits))

    public operator fun plus(other: Isize): Isize = Isize(signExtendIsizeBits(bits + other.bits))

    public operator fun plus(other: Int): Isize = Isize(signExtendIsizeBits(bits + other.toLong()))

    public operator fun minus(other: Isize): Isize = Isize(signExtendIsizeBits(bits - other.bits))

    public operator fun minus(other: Int): Isize = Isize(signExtendIsizeBits(bits - other.toLong()))

    public operator fun times(other: Isize): Isize = Isize(signExtendIsizeBits(bits * other.bits))

    public operator fun times(other: Int): Isize = Isize(signExtendIsizeBits(bits * other.toLong()))

    public operator fun div(other: Isize): Isize {
        if (other.bits == 0L) throw ArithmeticException("/ by zero")
        if (bits == MIN.bits && other.bits == -1L) return this
        return Isize(signExtendIsizeBits(bits / other.bits))
    }

    public operator fun div(other: Int): Isize = div(other.toIsize())

    public operator fun rem(other: Isize): Isize {
        if (other.bits == 0L) throw ArithmeticException("/ by zero")
        if (bits == MIN.bits && other.bits == -1L) return ZERO
        return Isize(signExtendIsizeBits(bits % other.bits))
    }

    public operator fun rem(other: Int): Isize = rem(other.toIsize())

    public infix fun and(other: Isize): Isize = Isize(bits and other.bits)

    public infix fun and(other: Int): Isize = Isize(signExtendIsizeBits(bits and other.toLong()))

    public infix fun or(other: Isize): Isize = Isize(signExtendIsizeBits(bits or other.bits))

    public infix fun or(other: Int): Isize = Isize(signExtendIsizeBits(bits or other.toLong()))

    public infix fun xor(other: Isize): Isize = Isize(signExtendIsizeBits(bits xor other.bits))

    public infix fun xor(other: Int): Isize = Isize(signExtendIsizeBits(bits xor other.toLong()))

    public fun inv(): Isize = Isize(signExtendIsizeBits(bits.inv()))

    public infix fun shl(bitCount: Int): Isize =
        Isize(signExtendIsizeBits(bits shl (bitCount and (POINTER_WIDTH - 1))))

    public infix fun shr(bitCount: Int): Isize =
        Isize(bits shr (bitCount and (POINTER_WIDTH - 1)))

    public operator fun inc(): Isize = Isize(signExtendIsizeBits(bits + 1L))

    public operator fun dec(): Isize = Isize(signExtendIsizeBits(bits - 1L))

    public override operator fun compareTo(other: Isize): Int = bits.compareTo(other.bits)

    public operator fun compareTo(other: Int): Int = bits.compareTo(other.toLong())

    public operator fun rangeTo(other: Isize): IsizeRange = IsizeRange(this, other)

    public operator fun rangeUntil(other: Isize): IsizeRange =
        if (other.bits == MIN.bits) IsizeRange(ONE, ZERO) else IsizeRange(this, Isize(other.bits - 1L))

    public infix fun until(other: Isize): IsizeRange = rangeUntil(other)

    public infix fun downTo(to: Isize): IsizeProgression =
        IsizeProgression(first = this, last = to, step = ONE.toUsize(), descending = true)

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

    public fun toIsize(): Isize = this

    override fun toString(): String = bits.toString()

    public fun toString(radix: Int): String = bits.toString(radix)

    public companion object {
        public val BITS: UInt
            get() = POINTER_WIDTH.toUInt()

        public val ZERO: Isize
            get() = Isize(0L)

        public val ONE: Isize
            get() = Isize(1L)

        public val MIN: Isize
            get() = Isize(signExtendIsizeBits(1L shl (POINTER_WIDTH - 1)))

        public val MAX: Isize
            get() = Isize((ULong.MAX_VALUE shr (65 - POINTER_WIDTH)).toLong())

        public val MIN_VALUE: Isize
            get() = MIN

        public val MAX_VALUE: Isize
            get() = MAX
    }
}

public open class IsizeProgression internal constructor(
    public val first: Isize,
    public val last: Isize,
    public val step: Usize,
    internal val descending: Boolean = false,
) {
    init {
        require(step.bits > 0uL) { "IsizeProgression step must be positive, got $step" }
    }

    public open fun isEmpty(): Boolean = if (descending) first < last else first > last

    public infix fun step(step: Isize): IsizeProgression {
        require(step.bits > 0L) { "Step must be positive, was: $step." }
        return IsizeProgression(first, last, step.toUsize(), descending)
    }

    public infix fun step(step: Int): IsizeProgression {
        require(step > 0) { "Step must be positive, was: $step." }
        return IsizeProgression(first, last, step.toUsize(), descending)
    }

    public operator fun iterator(): IsizeIterator =
        IsizeIterator(first = first, last = last, step = step, descending = descending)

    public fun asIterable(): Iterable<Isize> =
        Iterable { this@IsizeProgression.iterator().asStdIterator() }

    public fun reversed(): IsizeProgression {
        if (isEmpty()) {
            return IsizeProgression(last, first, step, !descending)
        }
        return if (!descending) {
            val diff = last.bits.toULong() - first.bits.toULong()
            val effectiveLast = Isize((first.bits.toULong() + (diff - (diff % step.bits))).toLong())
            IsizeProgression(first = effectiveLast, last = first, step = step, descending = true)
        } else {
            val diff = first.bits.toULong() - last.bits.toULong()
            val effectiveLast = Isize((first.bits.toULong() - (diff - (diff % step.bits))).toLong())
            IsizeProgression(first = effectiveLast, last = first, step = step, descending = false)
        }
    }

    override fun equals(other: Any?): Boolean =
        other is IsizeProgression &&
            (
                (isEmpty() && other.isEmpty()) ||
                    (first == other.first && last == other.last && step == other.step && descending == other.descending)
            )

    override fun hashCode(): Int =
        if (isEmpty()) {
            -1
        } else {
            31 * (31 * (31 * first.hashCode() + last.hashCode()) + step.hashCode()) + descending.hashCode()
        }

    override fun toString(): String =
        if (descending) "$first downTo $last step $step" else "$first..$last step $step"
}

public class IsizeRange(
    public val start: Isize,
    public val endInclusive: Isize,
) : IsizeProgression(first = start, last = endInclusive, step = Usize.ONE, descending = false) {
    public operator fun contains(value: Isize): Boolean = value >= start && value <= endInclusive

    override fun isEmpty(): Boolean = start > endInclusive

    override fun equals(other: Any?): Boolean =
        other is IsizeRange &&
            ((isEmpty() && other.isEmpty()) || (start == other.start && endInclusive == other.endInclusive))

    override fun hashCode(): Int =
        if (isEmpty()) -1 else 31 * start.hashCode() + endInclusive.hashCode()

    override fun toString(): String = "$start..$endInclusive"
}

public class IsizeIterator internal constructor(
    first: Isize,
    private val last: Isize,
    private val step: Usize,
    private val descending: Boolean,
) {
    private var nextBits: Long = first.bits
    private var hasNextFlag: Boolean = if (descending) first >= last else first <= last

    public operator fun hasNext(): Boolean = hasNextFlag

    public operator fun next(): Isize {
        if (!hasNextFlag) throw NoSuchElementException()
        val current = Isize(nextBits)
        val remaining = if (descending) nextBits.toULong() - last.bits.toULong() else last.bits.toULong() - nextBits.toULong()
        if (remaining < step.bits) {
            hasNextFlag = false
        } else {
            nextBits =
                if (descending) {
                    (nextBits.toULong() - step.bits).toLong()
                } else {
                    (nextBits.toULong() + step.bits).toLong()
                }
        }
        return current
    }

    internal fun asStdIterator(): Iterator<Isize> =
        object : Iterator<Isize> {
            override fun hasNext(): Boolean = this@IsizeIterator.hasNext()

            override fun next(): Isize = this@IsizeIterator.next()
        }
}

public fun Byte.toIsize(): Isize = Isize(this.toLong())

public fun UByte.toIsize(): Isize = Isize(this.toLong())

public fun Short.toIsize(): Isize = Isize(this.toLong())

public fun UShort.toIsize(): Isize = Isize(this.toLong())

public fun Int.toIsize(): Isize = Isize(this.toLong())

public fun UInt.toIsize(): Isize = Isize(signExtendIsizeBits(this.toLong()))

public fun Long.toIsize(): Isize = Isize(signExtendIsizeBits(this))

public fun ULong.toIsize(): Isize = Isize(signExtendIsizeBits(this.toLong()))

public fun Float.toIsize(): Isize = this.toDouble().toIsize()

public fun Double.toIsize(): Isize {
    if (isNaN()) return Isize.ZERO
    if (POINTER_WIDTH == 32) {
        if (this <= -2147483648.0) return Isize.MIN
        if (this >= 2147483647.0) return Isize.MAX
        return Isize(this.toLong().toInt().toLong())
    }
    if (this <= -9223372036854775808.0) return Isize.MIN
    if (this >= 9223372036854775808.0) return Isize.MAX
    return Isize(this.toLong())
}

public fun Char.toIsize(): Isize = Isize(this.code.toLong())

public fun Boolean.toIsize(): Isize = if (this) Isize.ONE else Isize.ZERO

public fun U128.toIsize(): Isize = this.low.toLong().toIsize()

public fun I128.toIsize(): Isize = this.low.toLong().toIsize()
