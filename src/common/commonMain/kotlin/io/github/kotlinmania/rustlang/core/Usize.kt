// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core

import kotlin.jvm.JvmInline

private val USIZE_MASK: ULong
    get() = ULong.MAX_VALUE shr (64 - POINTER_WIDTH)

/**
 * The pointer-sized unsigned integer type (`usize`).
 *
 * 64 bits wide on 64-bit targets (and `wasmJs` while backed by 64-bit Node),
 * and 32 bits wide on `wasmWasi`.
 */
@JvmInline
public value class Usize internal constructor(
    internal val bits: ULong,
) : Comparable<Usize> {
    public operator fun plus(other: Usize): Usize = Usize((bits + other.bits) and USIZE_MASK)

    public operator fun plus(other: UInt): Usize = Usize((bits + other.toULong()) and USIZE_MASK)

    public operator fun minus(other: Usize): Usize = Usize((bits - other.bits) and USIZE_MASK)

    public operator fun minus(other: UInt): Usize = Usize((bits - other.toULong()) and USIZE_MASK)

    public operator fun times(other: Usize): Usize = Usize((bits * other.bits) and USIZE_MASK)

    public operator fun times(other: UInt): Usize = Usize((bits * other.toULong()) and USIZE_MASK)

    public operator fun div(other: Usize): Usize {
        if (other.bits == 0uL) throw ArithmeticException("/ by zero")
        return Usize(bits / other.bits)
    }

    public operator fun div(other: UInt): Usize = div(other.toUsize())

    public operator fun rem(other: Usize): Usize {
        if (other.bits == 0uL) throw ArithmeticException("/ by zero")
        return Usize(bits % other.bits)
    }

    public operator fun rem(other: UInt): Usize = rem(other.toUsize())

    public infix fun and(other: Usize): Usize = Usize(bits and other.bits)

    public infix fun and(other: UInt): Usize = Usize(bits and other.toULong())

    public infix fun or(other: Usize): Usize = Usize((bits or other.bits) and USIZE_MASK)

    public infix fun or(other: UInt): Usize = Usize((bits or other.toULong()) and USIZE_MASK)

    public infix fun xor(other: Usize): Usize = Usize((bits xor other.bits) and USIZE_MASK)

    public infix fun xor(other: UInt): Usize = Usize((bits xor other.toULong()) and USIZE_MASK)

    public fun inv(): Usize = Usize(bits.inv() and USIZE_MASK)

    public infix fun shl(bitCount: Int): Usize =
        Usize((bits shl (bitCount and (POINTER_WIDTH - 1))) and USIZE_MASK)

    public infix fun shr(bitCount: Int): Usize =
        Usize(bits shr (bitCount and (POINTER_WIDTH - 1)))

    public operator fun inc(): Usize = Usize((bits + 1uL) and USIZE_MASK)

    public operator fun dec(): Usize = Usize((bits - 1uL) and USIZE_MASK)

    public override operator fun compareTo(other: Usize): Int = bits.compareTo(other.bits)

    public operator fun compareTo(other: UInt): Int = bits.compareTo(other.toULong())

    public operator fun rangeTo(other: Usize): UsizeRange = UsizeRange(this, other)

    public operator fun rangeUntil(other: Usize): UsizeRange =
        if (other.bits == 0uL) UsizeRange(ONE, ZERO) else UsizeRange(this, Usize(other.bits - 1uL))

    public infix fun until(other: Usize): UsizeRange = rangeUntil(other)

    public infix fun downTo(to: Usize): UsizeProgression =
        UsizeProgression(first = this, last = to, step = ONE, descending = true)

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

    public fun toUsize(): Usize = this

    public fun toIsize(): Isize = Isize(signExtendIsizeBits(bits.toLong()))

    /** Converts this `Usize` to a non-negative Kotlin collection/array `Int` index. */
    public fun toIndex(): Int {
        if (bits > Int.MAX_VALUE.toULong()) {
            throw IndexOutOfBoundsException("Usize $bits exceeds Int.MAX_VALUE")
        }
        return bits.toInt()
    }

    /** Converts this `Usize` to a non-negative Kotlin count, saturating at `Int.MAX_VALUE` without throwing. */
    public fun toCount(): Int =
        if (bits > Int.MAX_VALUE.toULong()) Int.MAX_VALUE else bits.toInt()

    override fun toString(): String = bits.toString()

    public fun toString(radix: Int): String = bits.toString(radix)

    public companion object {
        public val BITS: UInt
            get() = POINTER_WIDTH.toUInt()

        public val ZERO: Usize
            get() = Usize(0uL)

        public val ONE: Usize
            get() = Usize(1uL)

        public val MIN: Usize
            get() = Usize(0uL)

        public val MAX: Usize
            get() = Usize(USIZE_MASK)

        public val MIN_VALUE: Usize
            get() = MIN

        public val MAX_VALUE: Usize
            get() = MAX
    }
}

public open class UsizeProgression internal constructor(
    public val first: Usize,
    public val last: Usize,
    public val step: Usize,
    internal val descending: Boolean = false,
) {
    init {
        require(step.bits > 0uL) { "UsizeProgression step must be positive, got $step" }
    }

    public open fun isEmpty(): Boolean = if (descending) first < last else first > last

    public infix fun step(step: Usize): UsizeProgression {
        require(step.bits > 0uL) { "Step must be positive, was: $step." }
        return UsizeProgression(first, last, step, descending)
    }

    public infix fun step(step: UInt): UsizeProgression = step(step.toUsize())

    public operator fun iterator(): UsizeIterator =
        UsizeIterator(first = first, last = last, step = step, descending = descending)

    public fun asIterable(): Iterable<Usize> =
        Iterable { this@UsizeProgression.iterator().asStdIterator() }

    public fun reversed(): UsizeProgression {
        if (isEmpty()) {
            return UsizeProgression(last, first, step, !descending)
        }
        return if (!descending) {
            val diff = last.bits - first.bits
            val effectiveLast = Usize(first.bits + (diff - (diff % step.bits)))
            UsizeProgression(first = effectiveLast, last = first, step = step, descending = true)
        } else {
            val diff = first.bits - last.bits
            val effectiveLast = Usize(first.bits - (diff - (diff % step.bits)))
            UsizeProgression(first = effectiveLast, last = first, step = step, descending = false)
        }
    }

    override fun equals(other: Any?): Boolean =
        other is UsizeProgression &&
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

public class UsizeRange(
    public val start: Usize,
    public val endInclusive: Usize,
) : UsizeProgression(first = start, last = endInclusive, step = Usize.ONE, descending = false) {
    public operator fun contains(value: Usize): Boolean = value >= start && value <= endInclusive

    override fun isEmpty(): Boolean = start > endInclusive

    override fun equals(other: Any?): Boolean =
        other is UsizeRange &&
            ((isEmpty() && other.isEmpty()) || (start == other.start && endInclusive == other.endInclusive))

    override fun hashCode(): Int =
        if (isEmpty()) -1 else 31 * start.hashCode() + endInclusive.hashCode()

    override fun toString(): String = "$start..$endInclusive"
}

public class UsizeIterator internal constructor(
    first: Usize,
    private val last: Usize,
    private val step: Usize,
    private val descending: Boolean,
) {
    private var nextBits: ULong = first.bits
    private var hasNextFlag: Boolean = if (descending) first >= last else first <= last

    public operator fun hasNext(): Boolean = hasNextFlag

    public operator fun next(): Usize {
        if (!hasNextFlag) throw NoSuchElementException()
        val current = Usize(nextBits)
        val remaining = if (descending) nextBits - last.bits else last.bits - nextBits
        if (remaining < step.bits) {
            hasNextFlag = false
        } else {
            nextBits = if (descending) nextBits - step.bits else nextBits + step.bits
        }
        return current
    }

    internal fun asStdIterator(): Iterator<Usize> =
        object : Iterator<Usize> {
            override fun hasNext(): Boolean = this@UsizeIterator.hasNext()

            override fun next(): Usize = this@UsizeIterator.next()
        }
}

public fun Byte.toUsize(): Usize = Usize(this.toLong().toULong() and USIZE_MASK)

public fun UByte.toUsize(): Usize = Usize(this.toULong() and USIZE_MASK)

public fun Short.toUsize(): Usize = Usize(this.toLong().toULong() and USIZE_MASK)

public fun UShort.toUsize(): Usize = Usize(this.toULong() and USIZE_MASK)

public fun Int.toUsize(): Usize = Usize(this.toLong().toULong() and USIZE_MASK)

public fun UInt.toUsize(): Usize = Usize(this.toULong() and USIZE_MASK)

public fun Long.toUsize(): Usize = Usize(this.toULong() and USIZE_MASK)

public fun ULong.toUsize(): Usize = Usize(this and USIZE_MASK)

public fun Float.toUsize(): Usize = this.toDouble().toUsize()

public fun Double.toUsize(): Usize {
    if (isNaN() || this <= 0.0) return Usize.ZERO
    if (POINTER_WIDTH == 32) {
        if (this >= 4294967295.0) {
            return if (this >= 4294967296.0) Usize.MAX else Usize(4294967295uL)
        }
        return Usize(this.toLong().toULong() and USIZE_MASK)
    }
    if (this >= 18446744073709551616.0) return Usize.MAX
    val half = 9223372036854775808.0
    return if (this < half) {
        Usize(this.toLong().toULong())
    } else {
        Usize((this - half).toLong().toULong() + 0x8000_0000_0000_0000uL)
    }
}

public fun Char.toUsize(): Usize = Usize(this.code.toULong() and USIZE_MASK)

public fun Boolean.toUsize(): Usize = if (this) Usize.ONE else Usize.ZERO

public fun U128.toUsize(): Usize = this.low.toUsize()

public fun I128.toUsize(): Usize = this.low.toUsize()
