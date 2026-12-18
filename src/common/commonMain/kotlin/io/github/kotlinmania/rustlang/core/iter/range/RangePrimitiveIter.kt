// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.iter.range

import io.github.kotlinmania.rustlang.core.Isize
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeInclusive
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize
import kotlin.jvm.JvmName

@JvmName("rangeUByteNext")
public fun Range<UByte>.next(): UByte? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = (cur + 1u).toUByte()
    return cur
}

@JvmName("rangeUByteNextBack")
public fun Range<UByte>.nextBack(): UByte? {
    if (this.start >= this.end) return null
    val prev = (this.end - 1u).toUByte()
    this.end = prev
    return prev
}

@JvmName("rangeUByteAdvanceBy")
public fun Range<UByte>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val available = if (this.start < this.end) (this.end - this.start).toUsize() else Usize.ZERO
    val taken = if (available <= n) available else n
    this.start = (this.start.toUInt() + taken.toUInt()).toUByte()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeUByteAdvanceBackBy")
public fun Range<UByte>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val available = if (this.start < this.end) (this.end - this.start).toUsize() else Usize.ZERO
    val taken = if (available <= n) available else n
    this.end = (this.end.toUInt() - taken.toUInt()).toUByte()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeUShortNext")
public fun Range<UShort>.next(): UShort? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = (cur + 1u).toUShort()
    return cur
}

@JvmName("rangeUShortNextBack")
public fun Range<UShort>.nextBack(): UShort? {
    if (this.start >= this.end) return null
    val prev = (this.end - 1u).toUShort()
    this.end = prev
    return prev
}

@JvmName("rangeUShortAdvanceBy")
public fun Range<UShort>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val available = if (this.start < this.end) (this.end - this.start).toUsize() else Usize.ZERO
    val taken = if (available <= n) available else n
    this.start = (this.start.toUInt() + taken.toUInt()).toUShort()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeUShortAdvanceBackBy")
public fun Range<UShort>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val available = if (this.start < this.end) (this.end - this.start).toUsize() else Usize.ZERO
    val taken = if (available <= n) available else n
    this.end = (this.end.toUInt() - taken.toUInt()).toUShort()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeIntNext")
public fun Range<Int>.next(): Int? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = cur + 1
    return cur
}

@JvmName("rangeIntNextBack")
public fun Range<Int>.nextBack(): Int? {
    if (this.start >= this.end) return null
    val prev = this.end - 1
    this.end = prev
    return prev
}

@JvmName("rangeIntAdvanceBy")
public fun Range<Int>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end.toUInt() - this.start.toUInt()).toUsize() else Usize.ZERO
    val taken = if (diff <= n) diff else n
    this.start = (this.start.toUInt() + taken.toUInt()).toInt()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeIntAdvanceBackBy")
public fun Range<Int>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end.toUInt() - this.start.toUInt()).toUsize() else Usize.ZERO
    val taken = if (diff <= n) diff else n
    this.end = (this.end.toUInt() - taken.toUInt()).toInt()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeUIntNext")
public fun Range<UInt>.next(): UInt? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = cur + 1u
    return cur
}

@JvmName("rangeUIntNextBack")
public fun Range<UInt>.nextBack(): UInt? {
    if (this.start >= this.end) return null
    val prev = this.end - 1u
    this.end = prev
    return prev
}

@JvmName("rangeUIntAdvanceBy")
public fun Range<UInt>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end - this.start).toUsize() else Usize.ZERO
    val taken = if (diff <= n) diff else n
    this.start = this.start + taken.toUInt()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeUIntAdvanceBackBy")
public fun Range<UInt>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end - this.start).toUsize() else Usize.ZERO
    val taken = if (diff <= n) diff else n
    this.end = this.end - taken.toUInt()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeULongNext")
public fun Range<ULong>.next(): ULong? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = cur + 1uL
    return cur
}

@JvmName("rangeULongNextBack")
public fun Range<ULong>.nextBack(): ULong? {
    if (this.start >= this.end) return null
    val prev = this.end - 1uL
    this.end = prev
    return prev
}

@JvmName("rangeULongAdvanceBy")
public fun Range<ULong>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end - this.start) else 0uL
    val taken = minOf(diff, n.toULong())
    this.start = this.start + taken
    val rem = (n.toULong() - taken).toUsize()
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeULongAdvanceBackBy")
public fun Range<ULong>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end - this.start) else 0uL
    val taken = minOf(diff, n.toULong())
    this.end = this.end - taken
    val rem = (n.toULong() - taken).toUsize()
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeUsizeNext")
public fun Range<Usize>.next(): Usize? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = cur + Usize.ONE
    return cur
}

@JvmName("rangeUsizeNextBack")
public fun Range<Usize>.nextBack(): Usize? {
    if (this.start >= this.end) return null
    val prev = this.end - Usize.ONE
    this.end = prev
    return prev
}

@JvmName("rangeUsizeAdvanceBy")
public fun Range<Usize>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end - this.start) else Usize.ZERO
    val taken = if (diff <= n) diff else n
    this.start = this.start + taken
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeUsizeAdvanceBackBy")
public fun Range<Usize>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end - this.start) else Usize.ZERO
    val taken = if (diff <= n) diff else n
    this.end = this.end - taken
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeIsizeNext")
public fun Range<Isize>.next(): Isize? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = cur + Isize.ONE
    return cur
}

@JvmName("rangeIsizeNextBack")
public fun Range<Isize>.nextBack(): Isize? {
    if (this.start >= this.end) return null
    val prev = this.end - Isize.ONE
    this.end = prev
    return prev
}

@JvmName("rangeIsizeAdvanceBy")
public fun Range<Isize>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end - this.start).toUsize() else Usize.ZERO
    val taken = if (diff <= n) diff else n
    this.start = (this.start.toUsize() + taken).toIsize()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeIsizeAdvanceBackBy")
public fun Range<Isize>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val diff = if (this.start < this.end) (this.end - this.start).toUsize() else Usize.ZERO
    val taken = if (diff <= n) diff else n
    this.end = (this.end.toUsize() - taken).toIsize()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeCharNext")
public fun Range<Char>.next(): Char? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = (cur.code + 1).toChar()
    return cur
}

@JvmName("rangeCharNextBack")
public fun Range<Char>.nextBack(): Char? {
    if (this.start >= this.end) return null
    val prev = (this.end.code - 1).toChar()
    this.end = prev
    return prev
}

@JvmName("rangeCharAdvanceBy")
public fun Range<Char>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val available = if (this.start < this.end) (this.end.code - this.start.code).toUsize() else Usize.ZERO
    val taken = if (available <= n) available else n
    this.start = (this.start.code + taken.toInt()).toChar()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

@JvmName("rangeCharAdvanceBackBy")
public fun Range<Char>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    if (n == Usize.ZERO) return Result.Ok(Unit)
    val available = if (this.start < this.end) (this.end.code - this.start.code).toUsize() else Usize.ZERO
    val taken = if (available <= n) available else n
    this.end = (this.end.code - taken.toInt()).toChar()
    val rem = n - taken
    return if (rem == Usize.ZERO) Result.Ok(Unit) else Result.Err(NonZero.newUnchecked(rem))
}

public fun <A : Step<A>> RangeInclusive<A>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    var i = Usize.ZERO
    while (i < n) {
        if (this.next() == null) {
            return Result.Err(NonZero.newUnchecked(n - i))
        }
        i += Usize.ONE
    }
    return Result.Ok(Unit)
}

public fun <A : Step<A>> RangeInclusive<A>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    var i = Usize.ZERO
    while (i < n) {
        if (this.nextBack() == null) {
            return Result.Err(NonZero.newUnchecked(n - i))
        }
        i += Usize.ONE
    }
    return Result.Ok(Unit)
}

@JvmName("rangeByteNext")
public fun Range<Byte>.next(): Byte? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = (cur + 1).toByte()
    return cur
}

@JvmName("rangeByteNextBack")
public fun Range<Byte>.nextBack(): Byte? {
    if (this.start >= this.end) return null
    val prev = (this.end - 1).toByte()
    this.end = prev
    return prev
}

@JvmName("rangeShortNext")
public fun Range<Short>.next(): Short? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = (cur + 1).toShort()
    return cur
}

@JvmName("rangeShortNextBack")
public fun Range<Short>.nextBack(): Short? {
    if (this.start >= this.end) return null
    val prev = (this.end - 1).toShort()
    this.end = prev
    return prev
}

@JvmName("rangeLongNext")
public fun Range<Long>.next(): Long? {
    if (this.start >= this.end) return null
    val cur = this.start
    this.start = cur + 1L
    return cur
}

@JvmName("rangeLongNextBack")
public fun Range<Long>.nextBack(): Long? {
    if (this.start >= this.end) return null
    val prev = this.end - 1L
    this.end = prev
    return prev
}

@JvmName("rangeInclusiveIntNext")
public fun RangeInclusive<Int>.next(): Int? {
    if (this.exhausted || this.start > this.end) {
        this.exhausted = true
        return null
    }
    val cur = this.start
    if (cur == this.end) {
        this.exhausted = true
    } else {
        this.start = cur + 1
    }
    return cur
}

@JvmName("rangeInclusiveIntNextBack")
public fun RangeInclusive<Int>.nextBack(): Int? {
    if (this.exhausted || this.start > this.end) {
        this.exhausted = true
        return null
    }
    val cur = this.end
    if (cur == this.start) {
        this.exhausted = true
    } else {
        this.end = cur - 1
    }
    return cur
}

@JvmName("rangeInclusiveLongNext")
public fun RangeInclusive<Long>.next(): Long? {
    if (this.exhausted || this.start > this.end) {
        this.exhausted = true
        return null
    }
    val cur = this.start
    if (cur == this.end) {
        this.exhausted = true
    } else {
        this.start = cur + 1L
    }
    return cur
}

@JvmName("rangeInclusiveLongNextBack")
public fun RangeInclusive<Long>.nextBack(): Long? {
    if (this.exhausted || this.start > this.end) {
        this.exhausted = true
        return null
    }
    val cur = this.end
    if (cur == this.start) {
        this.exhausted = true
    } else {
        this.end = cur - 1L
    }
    return cur
}

@JvmName("rangeInclusiveUsizeNext")
public fun RangeInclusive<Usize>.next(): Usize? {
    if (this.exhausted || this.start > this.end) {
        this.exhausted = true
        return null
    }
    val cur = this.start
    if (cur == this.end) {
        this.exhausted = true
    } else {
        this.start = cur + Usize.ONE
    }
    return cur
}

@JvmName("rangeInclusiveUsizeNextBack")
public fun RangeInclusive<Usize>.nextBack(): Usize? {
    if (this.exhausted || this.start > this.end) {
        this.exhausted = true
        return null
    }
    val cur = this.end
    if (cur == this.start) {
        this.exhausted = true
    } else {
        this.end = cur - Usize.ONE
    }
    return cur
}

@JvmName("rangeInclusiveIsizeNext")
public fun RangeInclusive<Isize>.next(): Isize? {
    if (this.exhausted || this.start > this.end) {
        this.exhausted = true
        return null
    }
    val cur = this.start
    if (cur == this.end) {
        this.exhausted = true
    } else {
        this.start = cur + Isize.ONE
    }
    return cur
}

@JvmName("rangeInclusiveIsizeNextBack")
public fun RangeInclusive<Isize>.nextBack(): Isize? {
    if (this.exhausted || this.start > this.end) {
        this.exhausted = true
        return null
    }
    val cur = this.end
    if (cur == this.start) {
        this.exhausted = true
    } else {
        this.end = cur - Isize.ONE
    }
    return cur
}
