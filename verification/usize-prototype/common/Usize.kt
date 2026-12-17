package io.github.kotlinmania.template

import kotlin.jvm.JvmInline

/** The width of an address on the target, in bits. */
internal expect val POINTER_WIDTH: Int

/** The width of C's `long` on the target, in bits. */
internal expect val C_LONG_WIDTH: Int

/** All the bits a `usize` has on the target. */
private val MASK: ULong get() = ULong.MAX_VALUE shr (64 - POINTER_WIDTH)

/** The pointer-sized unsigned integer type. */
@JvmInline
public value class Usize internal constructor(internal val bits: ULong) : Comparable<Usize> {
    public operator fun plus(other: Usize): Usize = Usize((bits + other.bits) and MASK)

    public operator fun plus(other: UInt): Usize = Usize((bits + other) and MASK)

    public operator fun minus(other: Usize): Usize = Usize((bits - other.bits) and MASK)

    public operator fun inc(): Usize = Usize((bits + 1uL) and MASK)

    public infix fun shl(bitCount: Int): Usize = Usize((bits shl (bitCount and (POINTER_WIDTH - 1))) and MASK)

    public override fun compareTo(other: Usize): Int = bits.compareTo(other.bits)

    public operator fun compareTo(other: UInt): Int = bits.compareTo(other)

    public fun checkedSub(other: Usize): Usize? = if (bits < other.bits) null else Usize(bits - other.bits)

    public operator fun rangeUntil(other: Usize): UsizeRange = UsizeRange(this, other)

    public fun toULong(): ULong = bits

    /** The index this is, for a Kotlin list or array, which has no more than `Int.MAX_VALUE` elements. */
    public fun toIndex(): Int {
        if (bits > Int.MAX_VALUE.toULong()) throw IndexOutOfBoundsException("index $bits")
        return bits.toInt()
    }

    override fun toString(): String = bits.toString()

    public companion object {
        public val BITS: UInt get() = POINTER_WIDTH.toUInt()
        public val MIN: Usize get() = Usize(0uL)
        public val MAX: Usize get() = Usize(MASK)
    }
}

public fun UInt.toUsize(): Usize = Usize(toULong() and MASK)

public fun ULong.toUsize(): Usize = Usize(this and MASK)

public class UsizeRange(public val start: Usize, public val end: Usize) {
    public operator fun iterator(): UsizeIterator = UsizeIterator(start, end)
}

public class UsizeIterator internal constructor(private var at: Usize, private val end: Usize) {
    public operator fun hasNext(): Boolean = at < end

    public operator fun next(): Usize = at++
}

/** C's `long`. */
@JvmInline
public value class CLong internal constructor(internal val bits: Long) : Comparable<CLong> {
    public override fun compareTo(other: CLong): Int = bits.compareTo(other.bits)

    public fun toLong(): Long = bits

    public companion object {
        public val BITS: UInt get() = C_LONG_WIDTH.toUInt()
    }
}

public fun Long.toCLong(): CLong = CLong((this shl (64 - C_LONG_WIDTH)) shr (64 - C_LONG_WIDTH))

/** Two implementations that Rust keeps apart and an alias would make one. */
public interface FromNumber<T> {
    public fun from(value: T): String
}

public fun describe(value: Usize): String = "usize $value"

public fun describe(value: ULong): String = "u64 $value"

public fun describe(value: UInt): String = "u32 $value"

public class Holder(public var len: Usize, public val spare: Usize?) {
    public fun grow(by: Usize): Usize {
        len += by
        return len
    }
}

public fun lengths(): List<Usize> = listOf(1u.toUsize(), Usize.MAX)

public fun sumTo(n: Usize): Usize {
    var sum = 0u.toUsize()
    for (i in 0u.toUsize()..<n) sum += i
    return sum
}

public fun sumToInt(n: Int): Int {
    var sum = 0
    for (i in 0 until n) sum += i
    return sum
}
