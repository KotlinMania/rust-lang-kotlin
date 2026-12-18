// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.num

import io.github.kotlinmania.rustlang.core.intrinsics.kmU128Mul

private fun unsignedCheckedIlog10(value: ULong): UInt? {
    if (value == 0uL) return null
    var v = value
    var k = 0u
    while (v >= 10uL) {
        v /= 10uL
        k += 1u
    }
    return k
}

private fun unsignedCheckedIlog(
    value: ULong,
    base: ULong,
): UInt? {
    if (value == 0uL || base <= 1uL) return null
    var n = value
    var count = 0u
    while (n >= base) {
        n /= base
        count += 1u
    }
    return count
}

public fun Long.absDiff(other: Long): ULong =
    if (this >= other) {
        this.toULong() - other.toULong()
    } else {
        other.toULong() - this.toULong()
    }

// ---- UByte ----

public fun UByte.wrappingAddSigned(rhs: Byte): UByte = (this.toUInt() + rhs.toInt().toUInt()).toUByte()

public fun UByte.overflowingAddSigned(rhs: Byte): Pair<UByte, Boolean> {
    val sum = this.wrappingAddSigned(rhs)
    val overflow = (rhs >= 0 && sum < this) || (rhs < 0 && sum > this)
    return Pair(sum, overflow)
}

public fun UByte.saturatingAddSigned(rhs: Byte): UByte {
    val (sum, overflow) = overflowingAddSigned(rhs)
    return if (!overflow) {
        sum
    } else if (rhs < 0) {
        UByte.MIN_VALUE
    } else {
        UByte.MAX_VALUE
    }
}

public fun UByte.wrappingSubSigned(rhs: Byte): UByte = (this.toUInt() - rhs.toInt().toUInt()).toUByte()

public fun UByte.overflowingSubSigned(rhs: Byte): Pair<UByte, Boolean> {
    val res = this.wrappingSubSigned(rhs)
    val overflow = (rhs > 0 && res > this) || (rhs < 0 && res < this)
    return Pair(res, overflow)
}

public fun UByte.saturatingSubSigned(rhs: Byte): UByte {
    val (res, overflow) = overflowingSubSigned(rhs)
    return if (!overflow) {
        res
    } else if (rhs < 0) {
        UByte.MAX_VALUE
    } else {
        UByte.MIN_VALUE
    }
}

public fun UByte.carryingAdd(
    rhs: UByte,
    carry: Boolean,
): Pair<UByte, Boolean> {
    val sum = this.toUInt() + rhs.toUInt() + if (carry) 1u else 0u
    return Pair(sum.toUByte(), (sum shr 8) != 0u)
}

public fun UByte.borrowingSub(
    rhs: UByte,
    borrow: Boolean,
): Pair<UByte, Boolean> {
    val (d1, b1) = overflowingSub(rhs)
    val (d2, b2) = d1.overflowingSub(if (borrow) 1u.toUByte() else 0u.toUByte())
    return Pair(d2, b1 || b2)
}

public fun UByte.wideningMul(rhs: UByte): Pair<UByte, UByte> {
    val prod = this.toUInt() * rhs.toUInt()
    return Pair(prod.toUByte(), (prod shr 8).toUByte())
}

public fun UByte.checkedIlog2(): UInt? = if (this == 0u.toUByte()) null else ilog2()

public fun UByte.checkedIlog10(): UInt? = unsignedCheckedIlog10(this.toULong())

public fun UByte.checkedIlog(base: UByte): UInt? = unsignedCheckedIlog(this.toULong(), base.toULong())

public fun UByte.ilog(base: UByte): UInt =
    checkedIlog(base) ?: error("argument of integer logarithm must be positive")

public fun UByte.divEuclid(rhs: UByte): UByte = (this / rhs).toUByte()

public fun UByte.remEuclid(rhs: UByte): UByte = (this % rhs).toUByte()

public fun UByte.checkedDivEuclid(rhs: UByte): UByte? = checkedDiv(rhs)

public fun UByte.checkedRemEuclid(rhs: UByte): UByte? = checkedRem(rhs)

public fun UByte.wrappingDivEuclid(rhs: UByte): UByte = (this / rhs).toUByte()

public fun UByte.wrappingRemEuclid(rhs: UByte): UByte = (this % rhs).toUByte()

public fun UByte.overflowingDivEuclid(rhs: UByte): Pair<UByte, Boolean> = Pair((this / rhs).toUByte(), false)

public fun UByte.overflowingRemEuclid(rhs: UByte): Pair<UByte, Boolean> = Pair((this % rhs).toUByte(), false)

public fun UByte.checkedNextMultipleOf(rhs: UByte): UByte? {
    if (rhs == 0u.toUByte()) return null
    val r = this % rhs
    return if (r == 0u) this else checkedAdd((rhs.toUInt() - r).toUByte())
}

public fun UByte.nextMultipleOf(rhs: UByte): UByte {
    if (rhs == 0u.toUByte()) error("attempt to calculate the remainder with a divisor of zero")
    return checkedNextMultipleOf(rhs) ?: error("attempt to calculate the next multiple with overflow")
}

// ---- UShort ----

public fun UShort.wrappingAddSigned(rhs: Short): UShort = (this.toUInt() + rhs.toInt().toUInt()).toUShort()

public fun UShort.overflowingAddSigned(rhs: Short): Pair<UShort, Boolean> {
    val sum = this.wrappingAddSigned(rhs)
    val overflow = (rhs >= 0 && sum < this) || (rhs < 0 && sum > this)
    return Pair(sum, overflow)
}

public fun UShort.saturatingAddSigned(rhs: Short): UShort {
    val (sum, overflow) = overflowingAddSigned(rhs)
    return if (!overflow) {
        sum
    } else if (rhs < 0) {
        UShort.MIN_VALUE
    } else {
        UShort.MAX_VALUE
    }
}

public fun UShort.wrappingSubSigned(rhs: Short): UShort = (this.toUInt() - rhs.toInt().toUInt()).toUShort()

public fun UShort.overflowingSubSigned(rhs: Short): Pair<UShort, Boolean> {
    val res = this.wrappingSubSigned(rhs)
    val overflow = (rhs > 0 && res > this) || (rhs < 0 && res < this)
    return Pair(res, overflow)
}

public fun UShort.saturatingSubSigned(rhs: Short): UShort {
    val (res, overflow) = overflowingSubSigned(rhs)
    return if (!overflow) {
        res
    } else if (rhs < 0) {
        UShort.MAX_VALUE
    } else {
        UShort.MIN_VALUE
    }
}

public fun UShort.carryingAdd(
    rhs: UShort,
    carry: Boolean,
): Pair<UShort, Boolean> {
    val sum = this.toUInt() + rhs.toUInt() + if (carry) 1u else 0u
    return Pair(sum.toUShort(), (sum shr 16) != 0u)
}

public fun UShort.borrowingSub(
    rhs: UShort,
    borrow: Boolean,
): Pair<UShort, Boolean> {
    val (d1, b1) = overflowingSub(rhs)
    val (d2, b2) = d1.overflowingSub(if (borrow) 1u.toUShort() else 0u.toUShort())
    return Pair(d2, b1 || b2)
}

public fun UShort.wideningMul(rhs: UShort): Pair<UShort, UShort> {
    val prod = this.toUInt() * rhs.toUInt()
    return Pair(prod.toUShort(), (prod shr 16).toUShort())
}

public fun UShort.checkedIlog2(): UInt? = if (this == 0u.toUShort()) null else ilog2()

public fun UShort.checkedIlog10(): UInt? = unsignedCheckedIlog10(this.toULong())

public fun UShort.checkedIlog(base: UShort): UInt? = unsignedCheckedIlog(this.toULong(), base.toULong())

public fun UShort.ilog(base: UShort): UInt =
    checkedIlog(base) ?: error("argument of integer logarithm must be positive")

public fun UShort.divEuclid(rhs: UShort): UShort = (this / rhs).toUShort()

public fun UShort.remEuclid(rhs: UShort): UShort = (this % rhs).toUShort()

public fun UShort.checkedDivEuclid(rhs: UShort): UShort? = checkedDiv(rhs)

public fun UShort.checkedRemEuclid(rhs: UShort): UShort? = checkedRem(rhs)

public fun UShort.wrappingDivEuclid(rhs: UShort): UShort = (this / rhs).toUShort()

public fun UShort.wrappingRemEuclid(rhs: UShort): UShort = (this % rhs).toUShort()

public fun UShort.overflowingDivEuclid(rhs: UShort): Pair<UShort, Boolean> = Pair((this / rhs).toUShort(), false)

public fun UShort.overflowingRemEuclid(rhs: UShort): Pair<UShort, Boolean> = Pair((this % rhs).toUShort(), false)

public fun UShort.checkedNextMultipleOf(rhs: UShort): UShort? {
    if (rhs == 0u.toUShort()) return null
    val r = this % rhs
    return if (r == 0u) this else checkedAdd((rhs.toUInt() - r).toUShort())
}

public fun UShort.nextMultipleOf(rhs: UShort): UShort {
    if (rhs == 0u.toUShort()) error("attempt to calculate the remainder with a divisor of zero")
    return checkedNextMultipleOf(rhs) ?: error("attempt to calculate the next multiple with overflow")
}

// ---- UInt ----

public fun UInt.wrappingAddSigned(rhs: Int): UInt = this + rhs.toUInt()

public fun UInt.overflowingAddSigned(rhs: Int): Pair<UInt, Boolean> {
    val sum = this + rhs.toUInt()
    val overflow = (rhs >= 0 && sum < this) || (rhs < 0 && sum > this)
    return Pair(sum, overflow)
}

public fun UInt.saturatingAddSigned(rhs: Int): UInt {
    val (sum, overflow) = overflowingAddSigned(rhs)
    return if (!overflow) {
        sum
    } else if (rhs < 0) {
        UInt.MIN_VALUE
    } else {
        UInt.MAX_VALUE
    }
}

public fun UInt.wrappingSubSigned(rhs: Int): UInt = this - rhs.toUInt()

public fun UInt.overflowingSubSigned(rhs: Int): Pair<UInt, Boolean> {
    val res = this - rhs.toUInt()
    val overflow = (rhs > 0 && res > this) || (rhs < 0 && res < this)
    return Pair(res, overflow)
}

public fun UInt.saturatingSubSigned(rhs: Int): UInt {
    val (res, overflow) = overflowingSubSigned(rhs)
    return if (!overflow) {
        res
    } else if (rhs < 0) {
        UInt.MAX_VALUE
    } else {
        UInt.MIN_VALUE
    }
}

public fun UInt.carryingAdd(
    rhs: UInt,
    carry: Boolean,
): Pair<UInt, Boolean> {
    val sum = this.toULong() + rhs.toULong() + if (carry) 1uL else 0uL
    return Pair(sum.toUInt(), (sum shr 32) != 0uL)
}

public fun UInt.borrowingSub(
    rhs: UInt,
    borrow: Boolean,
): Pair<UInt, Boolean> {
    val (d1, b1) = overflowingSub(rhs)
    val (d2, b2) = d1.overflowingSub(if (borrow) 1u else 0u)
    return Pair(d2, b1 || b2)
}

public fun UInt.wideningMul(rhs: UInt): Pair<UInt, UInt> {
    val prod = this.toULong() * rhs.toULong()
    return Pair(prod.toUInt(), (prod shr 32).toUInt())
}

public fun UInt.checkedIlog2(): UInt? = if (this == 0u) null else ilog2()

public fun UInt.checkedIlog(base: UInt): UInt? = unsignedCheckedIlog(this.toULong(), base.toULong())

public fun UInt.ilog(base: UInt): UInt =
    checkedIlog(base) ?: error("argument of integer logarithm must be positive")

public fun UInt.divEuclid(rhs: UInt): UInt = this / rhs

public fun UInt.remEuclid(rhs: UInt): UInt = this % rhs

public fun UInt.checkedDivEuclid(rhs: UInt): UInt? = checkedDiv(rhs)

public fun UInt.checkedRemEuclid(rhs: UInt): UInt? = checkedRem(rhs)

public fun UInt.wrappingDivEuclid(rhs: UInt): UInt = this / rhs

public fun UInt.wrappingRemEuclid(rhs: UInt): UInt = this % rhs

public fun UInt.overflowingDivEuclid(rhs: UInt): Pair<UInt, Boolean> = Pair(this / rhs, false)

public fun UInt.overflowingRemEuclid(rhs: UInt): Pair<UInt, Boolean> = Pair(this % rhs, false)

public fun UInt.checkedNextMultipleOf(rhs: UInt): UInt? {
    if (rhs == 0u) return null
    val r = this % rhs
    return if (r == 0u) this else checkedAdd(rhs - r)
}

public fun UInt.nextMultipleOf(rhs: UInt): UInt {
    if (rhs == 0u) error("attempt to calculate the remainder with a divisor of zero")
    return checkedNextMultipleOf(rhs) ?: error("attempt to calculate the next multiple with overflow")
}

// ---- ULong ----

public fun ULong.wrappingAddSigned(rhs: Long): ULong = this + rhs.toULong()

public fun ULong.overflowingAddSigned(rhs: Long): Pair<ULong, Boolean> {
    val sum = this + rhs.toULong()
    val overflow = (rhs >= 0L && sum < this) || (rhs < 0L && sum > this)
    return Pair(sum, overflow)
}

public fun ULong.saturatingAddSigned(rhs: Long): ULong {
    val (sum, overflow) = overflowingAddSigned(rhs)
    return if (!overflow) {
        sum
    } else if (rhs < 0L) {
        ULong.MIN_VALUE
    } else {
        ULong.MAX_VALUE
    }
}

public fun ULong.wrappingSubSigned(rhs: Long): ULong = this - rhs.toULong()

public fun ULong.overflowingSubSigned(rhs: Long): Pair<ULong, Boolean> {
    val res = this - rhs.toULong()
    val overflow = (rhs > 0L && res > this) || (rhs < 0L && res < this)
    return Pair(res, overflow)
}

public fun ULong.saturatingSubSigned(rhs: Long): ULong {
    val (res, overflow) = overflowingSubSigned(rhs)
    return if (!overflow) {
        res
    } else if (rhs < 0L) {
        ULong.MAX_VALUE
    } else {
        ULong.MIN_VALUE
    }
}

public fun ULong.carryingAdd(
    rhs: ULong,
    carry: Boolean,
): Pair<ULong, Boolean> {
    val (s1, c1) = overflowingAdd(rhs)
    val (s2, c2) = s1.overflowingAdd(if (carry) 1uL else 0uL)
    return Pair(s2, c1 || c2)
}

public fun ULong.borrowingSub(
    rhs: ULong,
    borrow: Boolean,
): Pair<ULong, Boolean> {
    val (d1, b1) = overflowingSub(rhs)
    val (d2, b2) = d1.overflowingSub(if (borrow) 1uL else 0uL)
    return Pair(d2, b1 || b2)
}

public fun ULong.wideningMul(rhs: ULong): Pair<ULong, ULong> =
    kmU128Mul(this, 0uL, rhs, 0uL).let { Pair(it.lo, it.hi) }

public fun ULong.checkedIlog2(): UInt? = if (this == 0uL) null else ilog2()

public fun ULong.checkedIlog(base: ULong): UInt? = unsignedCheckedIlog(this, base)

public fun ULong.ilog(base: ULong): UInt =
    checkedIlog(base) ?: error("argument of integer logarithm must be positive")

public fun ULong.divEuclid(rhs: ULong): ULong = this / rhs

public fun ULong.remEuclid(rhs: ULong): ULong = this % rhs

public fun ULong.checkedDivEuclid(rhs: ULong): ULong? = checkedDiv(rhs)

public fun ULong.checkedRemEuclid(rhs: ULong): ULong? = checkedRem(rhs)

public fun ULong.wrappingDivEuclid(rhs: ULong): ULong = this / rhs

public fun ULong.wrappingRemEuclid(rhs: ULong): ULong = this % rhs

public fun ULong.overflowingDivEuclid(rhs: ULong): Pair<ULong, Boolean> = Pair(this / rhs, false)

public fun ULong.overflowingRemEuclid(rhs: ULong): Pair<ULong, Boolean> = Pair(this % rhs, false)

public fun ULong.checkedNextMultipleOf(rhs: ULong): ULong? {
    if (rhs == 0uL) return null
    val r = this % rhs
    return if (r == 0uL) this else checkedAdd(rhs - r)
}

public fun ULong.nextMultipleOf(rhs: ULong): ULong {
    if (rhs == 0uL) error("attempt to calculate the remainder with a divisor of zero")
    return checkedNextMultipleOf(rhs) ?: error("attempt to calculate the next multiple with overflow")
}

// ---- Byte ----

public fun Byte.saturatingAddUnsigned(rhs: UByte): Byte =
    (this.toInt() + rhs.toInt()).coerceIn(Byte.MIN_VALUE.toInt(), Byte.MAX_VALUE.toInt()).toByte()

public fun Byte.saturatingSubUnsigned(rhs: UByte): Byte =
    (this.toInt() - rhs.toInt()).coerceIn(Byte.MIN_VALUE.toInt(), Byte.MAX_VALUE.toInt()).toByte()

public fun Byte.carryingAdd(
    rhs: Byte,
    carry: Boolean,
): Pair<Byte, Boolean> {
    val (s1, c1) = overflowingAdd(rhs)
    val (s2, c2) = s1.overflowingAdd(if (carry) 1.toByte() else 0.toByte())
    return Pair(s2, c1 != c2)
}

public fun Byte.borrowingSub(
    rhs: Byte,
    borrow: Boolean,
): Pair<Byte, Boolean> {
    val (d1, b1) = overflowingSub(rhs)
    val (d2, b2) = d1.overflowingSub(if (borrow) 1.toByte() else 0.toByte())
    return Pair(d2, b1 != b2)
}

public fun Byte.checkedIlog2(): UInt? = if (this <= 0) null else ilog2()

public fun Byte.checkedIlog10(): UInt? = if (this <= 0) null else unsignedCheckedIlog10(this.toULong())

public fun Byte.checkedIlog(base: Byte): UInt? =
    if (this <= 0 || base <= 1) null else unsignedCheckedIlog(this.toULong(), base.toULong())

public fun Byte.ilog(base: Byte): UInt =
    checkedIlog(base) ?: error("argument of integer logarithm must be positive")

public fun Byte.overflowingDivEuclid(rhs: Byte): Pair<Byte, Boolean> {
    if (rhs == 0.toByte()) error("attempt to divide by zero")
    if (this == Byte.MIN_VALUE && rhs == (-1).toByte()) return Pair(this, true)
    val q = this.toInt() / rhs.toInt()
    val r = this.toInt() % rhs.toInt()
    val res = if (r < 0) (if (rhs > 0) q - 1 else q + 1) else q
    return Pair(res.toByte(), false)
}

public fun Byte.overflowingRemEuclid(rhs: Byte): Pair<Byte, Boolean> {
    if (rhs == 0.toByte()) error("attempt to calculate the remainder with a divisor of zero")
    if (this == Byte.MIN_VALUE && rhs == (-1).toByte()) return Pair(0.toByte(), true)
    val r = this.toInt() % rhs.toInt()
    val res = if (r < 0) (if (rhs > 0) r + rhs.toInt() else r - rhs.toInt()) else r
    return Pair(res.toByte(), false)
}

public fun Byte.divEuclid(rhs: Byte): Byte {
    val (q, overflow) = overflowingDivEuclid(rhs)
    if (overflow) error("attempt to divide with overflow")
    return q
}

public fun Byte.remEuclid(rhs: Byte): Byte {
    val (r, overflow) = overflowingRemEuclid(rhs)
    if (overflow) error("attempt to calculate the remainder with overflow")
    return r
}

public fun Byte.checkedDivEuclid(rhs: Byte): Byte? =
    if (rhs == 0.toByte() || (this == Byte.MIN_VALUE && rhs == (-1).toByte())) null else divEuclid(rhs)

public fun Byte.checkedRemEuclid(rhs: Byte): Byte? =
    if (rhs == 0.toByte() || (this == Byte.MIN_VALUE && rhs == (-1).toByte())) null else remEuclid(rhs)

public fun Byte.wrappingDivEuclid(rhs: Byte): Byte = overflowingDivEuclid(rhs).first

public fun Byte.wrappingRemEuclid(rhs: Byte): Byte = overflowingRemEuclid(rhs).first

// ---- Short ----

public fun Short.saturatingAddUnsigned(rhs: UShort): Short =
    (this.toInt() + rhs.toInt()).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

public fun Short.saturatingSubUnsigned(rhs: UShort): Short =
    (this.toInt() - rhs.toInt()).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

public fun Short.carryingAdd(
    rhs: Short,
    carry: Boolean,
): Pair<Short, Boolean> {
    val (s1, c1) = overflowingAdd(rhs)
    val (s2, c2) = s1.overflowingAdd(if (carry) 1.toShort() else 0.toShort())
    return Pair(s2, c1 != c2)
}

public fun Short.borrowingSub(
    rhs: Short,
    borrow: Boolean,
): Pair<Short, Boolean> {
    val (d1, b1) = overflowingSub(rhs)
    val (d2, b2) = d1.overflowingSub(if (borrow) 1.toShort() else 0.toShort())
    return Pair(d2, b1 != b2)
}

public fun Short.checkedIlog2(): UInt? = if (this <= 0) null else ilog2()

public fun Short.checkedIlog10(): UInt? = if (this <= 0) null else unsignedCheckedIlog10(this.toULong())

public fun Short.checkedIlog(base: Short): UInt? =
    if (this <= 0 || base <= 1) null else unsignedCheckedIlog(this.toULong(), base.toULong())

public fun Short.ilog(base: Short): UInt =
    checkedIlog(base) ?: error("argument of integer logarithm must be positive")

public fun Short.overflowingDivEuclid(rhs: Short): Pair<Short, Boolean> {
    if (rhs == 0.toShort()) error("attempt to divide by zero")
    if (this == Short.MIN_VALUE && rhs == (-1).toShort()) return Pair(this, true)
    val q = this.toInt() / rhs.toInt()
    val r = this.toInt() % rhs.toInt()
    val res = if (r < 0) (if (rhs > 0) q - 1 else q + 1) else q
    return Pair(res.toShort(), false)
}

public fun Short.overflowingRemEuclid(rhs: Short): Pair<Short, Boolean> {
    if (rhs == 0.toShort()) error("attempt to calculate the remainder with a divisor of zero")
    if (this == Short.MIN_VALUE && rhs == (-1).toShort()) return Pair(0.toShort(), true)
    val r = this.toInt() % rhs.toInt()
    val res = if (r < 0) (if (rhs > 0) r + rhs.toInt() else r - rhs.toInt()) else r
    return Pair(res.toShort(), false)
}

public fun Short.divEuclid(rhs: Short): Short {
    val (q, overflow) = overflowingDivEuclid(rhs)
    if (overflow) error("attempt to divide with overflow")
    return q
}

public fun Short.remEuclid(rhs: Short): Short {
    val (r, overflow) = overflowingRemEuclid(rhs)
    if (overflow) error("attempt to calculate the remainder with overflow")
    return r
}

public fun Short.checkedDivEuclid(rhs: Short): Short? =
    if (rhs == 0.toShort() || (this == Short.MIN_VALUE && rhs == (-1).toShort())) null else divEuclid(rhs)

public fun Short.checkedRemEuclid(rhs: Short): Short? =
    if (rhs == 0.toShort() || (this == Short.MIN_VALUE && rhs == (-1).toShort())) null else remEuclid(rhs)

public fun Short.wrappingDivEuclid(rhs: Short): Short = overflowingDivEuclid(rhs).first

public fun Short.wrappingRemEuclid(rhs: Short): Short = overflowingRemEuclid(rhs).first

// ---- Int ----

public fun Int.saturatingAddUnsigned(rhs: UInt): Int =
    (this.toLong() + rhs.toLong()).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()

public fun Int.saturatingSubUnsigned(rhs: UInt): Int =
    (this.toLong() - rhs.toLong()).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()

public fun Int.carryingAdd(
    rhs: Int,
    carry: Boolean,
): Pair<Int, Boolean> {
    val (s1, c1) = overflowingAdd(rhs)
    val (s2, c2) = s1.overflowingAdd(if (carry) 1 else 0)
    return Pair(s2, c1 != c2)
}

public fun Int.borrowingSub(
    rhs: Int,
    borrow: Boolean,
): Pair<Int, Boolean> {
    val (d1, b1) = overflowingSub(rhs)
    val (d2, b2) = d1.overflowingSub(if (borrow) 1 else 0)
    return Pair(d2, b1 != b2)
}

public fun Int.checkedIlog2(): UInt? = if (this <= 0) null else ilog2()

public fun Int.checkedIlog10(): UInt? = if (this <= 0) null else unsignedCheckedIlog10(this.toULong())

public fun Int.checkedIlog(base: Int): UInt? =
    if (this <= 0 || base <= 1) null else unsignedCheckedIlog(this.toULong(), base.toULong())

public fun Int.ilog(base: Int): UInt =
    checkedIlog(base) ?: error("argument of integer logarithm must be positive")

public fun Int.overflowingDivEuclid(rhs: Int): Pair<Int, Boolean> {
    if (rhs == 0) error("attempt to divide by zero")
    if (this == Int.MIN_VALUE && rhs == -1) return Pair(this, true)
    val q = this / rhs
    val r = this % rhs
    val res = if (r < 0) (if (rhs > 0) q - 1 else q + 1) else q
    return Pair(res, false)
}

public fun Int.overflowingRemEuclid(rhs: Int): Pair<Int, Boolean> {
    if (rhs == 0) error("attempt to calculate the remainder with a divisor of zero")
    if (this == Int.MIN_VALUE && rhs == -1) return Pair(0, true)
    val r = this % rhs
    val res = if (r < 0) (if (rhs > 0) r + rhs else r - rhs) else r
    return Pair(res, false)
}

public fun Int.divEuclid(rhs: Int): Int {
    val (q, overflow) = overflowingDivEuclid(rhs)
    if (overflow) error("attempt to divide with overflow")
    return q
}

public fun Int.remEuclid(rhs: Int): Int {
    val (r, overflow) = overflowingRemEuclid(rhs)
    if (overflow) error("attempt to calculate the remainder with overflow")
    return r
}

public fun Int.checkedDivEuclid(rhs: Int): Int? =
    if (rhs == 0 || (this == Int.MIN_VALUE && rhs == -1)) null else divEuclid(rhs)

public fun Int.checkedRemEuclid(rhs: Int): Int? =
    if (rhs == 0 || (this == Int.MIN_VALUE && rhs == -1)) null else remEuclid(rhs)

public fun Int.wrappingDivEuclid(rhs: Int): Int = overflowingDivEuclid(rhs).first

public fun Int.wrappingRemEuclid(rhs: Int): Int = overflowingRemEuclid(rhs).first

// ---- Long ----

public fun Long.saturatingAddUnsigned(rhs: ULong): Long {
    val maxRoom = Long.MAX_VALUE.toULong() - this.toULong()
    return if (rhs >= maxRoom) Long.MAX_VALUE else (this.toULong() + rhs).toLong()
}

public fun Long.saturatingSubUnsigned(rhs: ULong): Long {
    val maxRoom = this.toULong() - Long.MIN_VALUE.toULong()
    return if (rhs >= maxRoom) Long.MIN_VALUE else (this.toULong() - rhs).toLong()
}

public fun Long.carryingAdd(
    rhs: Long,
    carry: Boolean,
): Pair<Long, Boolean> {
    val (s1, c1) = overflowingAdd(rhs)
    val (s2, c2) = s1.overflowingAdd(if (carry) 1L else 0L)
    return Pair(s2, c1 != c2)
}

public fun Long.borrowingSub(
    rhs: Long,
    borrow: Boolean,
): Pair<Long, Boolean> {
    val (d1, b1) = overflowingSub(rhs)
    val (d2, b2) = d1.overflowingSub(if (borrow) 1L else 0L)
    return Pair(d2, b1 != b2)
}

public fun Long.checkedIlog2(): UInt? = if (this <= 0L) null else ilog2()

public fun Long.checkedIlog10(): UInt? = if (this <= 0L) null else unsignedCheckedIlog10(this.toULong())

public fun Long.checkedIlog(base: Long): UInt? =
    if (this <= 0L || base <= 1L) null else unsignedCheckedIlog(this.toULong(), base.toULong())

public fun Long.ilog(base: Long): UInt =
    checkedIlog(base) ?: error("argument of integer logarithm must be positive")

public fun Long.overflowingDivEuclid(rhs: Long): Pair<Long, Boolean> {
    if (rhs == 0L) error("attempt to divide by zero")
    if (this == Long.MIN_VALUE && rhs == -1L) return Pair(this, true)
    val q = this / rhs
    val r = this % rhs
    val res = if (r < 0L) (if (rhs > 0L) q - 1L else q + 1L) else q
    return Pair(res, false)
}

public fun Long.overflowingRemEuclid(rhs: Long): Pair<Long, Boolean> {
    if (rhs == 0L) error("attempt to calculate the remainder with a divisor of zero")
    if (this == Long.MIN_VALUE && rhs == -1L) return Pair(0L, true)
    val r = this % rhs
    val res = if (r < 0L) (if (rhs > 0L) r + rhs else r - rhs) else r
    return Pair(res, false)
}

public fun Long.divEuclid(rhs: Long): Long {
    val (q, overflow) = overflowingDivEuclid(rhs)
    if (overflow) error("attempt to divide with overflow")
    return q
}

public fun Long.remEuclid(rhs: Long): Long {
    val (r, overflow) = overflowingRemEuclid(rhs)
    if (overflow) error("attempt to calculate the remainder with overflow")
    return r
}

public fun Long.checkedDivEuclid(rhs: Long): Long? =
    if (rhs == 0L || (this == Long.MIN_VALUE && rhs == -1L)) null else divEuclid(rhs)

public fun Long.checkedRemEuclid(rhs: Long): Long? =
    if (rhs == 0L || (this == Long.MIN_VALUE && rhs == -1L)) null else remEuclid(rhs)

public fun Long.wrappingDivEuclid(rhs: Long): Long = overflowingDivEuclid(rhs).first

public fun Long.wrappingRemEuclid(rhs: Long): Long = overflowingRemEuclid(rhs).first
