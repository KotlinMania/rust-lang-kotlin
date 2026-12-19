// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.num

import io.github.kotlinmania.rustlang.core.Isize
import io.github.kotlinmania.rustlang.core.POINTER_WIDTH
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.array.RustArray
import io.github.kotlinmania.rustlang.core.intrinsics.kmAddWithOverflowI32
import io.github.kotlinmania.rustlang.core.intrinsics.kmAddWithOverflowI64
import io.github.kotlinmania.rustlang.core.intrinsics.kmAddWithOverflowU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmAddWithOverflowU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmBitreverseU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmBitreverseU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmBswapU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmBswapU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmCtlzU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmCtlzU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmCtpopU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmCttzU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmCttzU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmMulWithOverflowI32
import io.github.kotlinmania.rustlang.core.intrinsics.kmMulWithOverflowI64
import io.github.kotlinmania.rustlang.core.intrinsics.kmMulWithOverflowU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmMulWithOverflowU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmSubWithOverflowI32
import io.github.kotlinmania.rustlang.core.intrinsics.kmSubWithOverflowI64
import io.github.kotlinmania.rustlang.core.intrinsics.kmSubWithOverflowU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmSubWithOverflowU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmU128Mul
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.num.error.IntErrorKind
import io.github.kotlinmania.rustlang.core.num.error.ParseIntError
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toIsize
import io.github.kotlinmania.rustlang.core.toUsize

private fun usizeByteWidth(): Int = POINTER_WIDTH ushr 3

private fun kmUsizeDigit(c: Char, radix: Int): Int? {
    val d =
        when (c) {
            in '0'..'9' -> c - '0'
            in 'a'..'z' -> 10 + (c - 'a')
            in 'A'..'Z' -> 10 + (c - 'A')
            else -> return null
        }
    return if (d < radix) d else null
}

private fun isqrtUsizeBits(n: ULong): ULong {
    if (n < 2uL) return n
    var x = n
    var result = 0uL
    var bit = 1uL shl 62
    while (bit > x) bit = bit shr 2
    while (bit != 0uL) {
        val sum = result + bit
        if (x >= sum) {
            x -= sum
            result = (result shr 1) + bit
        } else {
            result = result shr 1
        }
        bit = bit shr 2
    }
    return result
}

public fun rustPow(base: Usize, exp: UInt): Usize {
    var result = Usize.ONE
    var b = base
    var e = exp
    while (e > 0u) {
        if ((e and 1u) != 0u) result *= b
        e = e shr 1
        if (e > 0u) b *= b
    }
    return result
}

public fun rustPow(base: Isize, exp: UInt): Isize {
    var result = Isize.ONE
    var b = base
    var e = exp
    while (e > 0u) {
        if ((e and 1u) != 0u) result *= b
        e = e shr 1
        if (e > 0u) b *= b
    }
    return result
}

public fun Usize.pow(exp: UInt): Usize = rustPow(this, exp)

public fun Isize.pow(exp: UInt): Isize = rustPow(this, exp)

public fun repeatU8Usize(x: UByte): Usize = (Usize.MAX / 0xFFu) * x.toUsize()

// ---- Usize ----
public fun Usize.wrappingAdd(rhs: Usize): Usize = this + rhs

public fun Usize.wrappingSub(rhs: Usize): Usize = this - rhs

public fun Usize.wrappingMul(rhs: Usize): Usize = this * rhs

public fun Usize.wrappingDiv(rhs: Usize): Usize = this / rhs

public fun Usize.wrappingRem(rhs: Usize): Usize = this % rhs

public fun Usize.wrappingNeg(): Usize = Usize.ZERO - this

public fun Usize.wrappingShl(rhs: UInt): Usize = this shl rhs.toInt()

public fun Usize.wrappingShr(rhs: UInt): Usize = this shr rhs.toInt()

public fun Usize.wrappingPow(exp: UInt): Usize = rustPow(this, exp)

public fun Usize.wrappingNextPowerOfTwo(): Usize = checkedNextPowerOfTwo() ?: Usize.ZERO

public fun Usize.wrappingAddSigned(rhs: Isize): Usize = this + rhs.toUsize()

public fun Usize.wrappingSubSigned(rhs: Isize): Usize = this - rhs.toUsize()

public fun Usize.uncheckedAdd(rhs: Usize): Usize = this + rhs

public fun Usize.uncheckedSub(rhs: Usize): Usize = this - rhs

public fun Usize.uncheckedMul(rhs: Usize): Usize = this * rhs

public fun Usize.uncheckedDiv(rhs: Usize): Usize = this / rhs

public fun Usize.uncheckedRem(rhs: Usize): Usize = this % rhs

public fun Usize.uncheckedShl(rhs: UInt): Usize = this shl rhs.toInt()

public fun Usize.uncheckedShr(rhs: UInt): Usize = this shr rhs.toInt()

public fun Usize.overflowingAdd(rhs: Usize): Pair<Usize, Boolean> =
    if (POINTER_WIDTH == 32) {
        kmAddWithOverflowU32(this.toUInt(), rhs.toUInt()).let { Pair(it.value.toUsize(), it.overflowed) }
    } else {
        kmAddWithOverflowU64(this.toULong(), rhs.toULong()).let { Pair(it.value.toUsize(), it.overflowed) }
    }

public fun Usize.overflowingSub(rhs: Usize): Pair<Usize, Boolean> =
    if (POINTER_WIDTH == 32) {
        kmSubWithOverflowU32(this.toUInt(), rhs.toUInt()).let { Pair(it.value.toUsize(), it.overflowed) }
    } else {
        kmSubWithOverflowU64(this.toULong(), rhs.toULong()).let { Pair(it.value.toUsize(), it.overflowed) }
    }

public fun Usize.overflowingMul(rhs: Usize): Pair<Usize, Boolean> =
    if (POINTER_WIDTH == 32) {
        kmMulWithOverflowU32(this.toUInt(), rhs.toUInt()).let { Pair(it.value.toUsize(), it.overflowed) }
    } else {
        kmMulWithOverflowU64(this.toULong(), rhs.toULong()).let { Pair(it.value.toUsize(), it.overflowed) }
    }

public fun Usize.overflowingNeg(): Pair<Usize, Boolean> = Pair(wrappingNeg(), this != Usize.ZERO)

public fun Usize.overflowingDiv(rhs: Usize): Pair<Usize, Boolean> = Pair(this / rhs, false)

public fun Usize.overflowingRem(rhs: Usize): Pair<Usize, Boolean> = Pair(this % rhs, false)

public fun Usize.overflowingPow(exp: UInt): Pair<Usize, Boolean> {
    var acc = Usize.ONE
    var b = this
    var e = exp
    var overflow = false
    while (e > 0u) {
        if ((e and 1u) != 0u) {
            val m = acc.overflowingMul(b)
            acc = m.first
            overflow = overflow || m.second
        }
        e = e shr 1
        if (e > 0u) {
            val m = b.overflowingMul(b)
            b = m.first
            overflow = overflow || m.second
        }
    }
    return Pair(acc, overflow)
}

public fun Usize.overflowingShl(rhs: UInt): Pair<Usize, Boolean> = Pair(wrappingShl(rhs), rhs >= Usize.BITS)

public fun Usize.overflowingShr(rhs: UInt): Pair<Usize, Boolean> = Pair(wrappingShr(rhs), rhs >= Usize.BITS)

public fun Usize.overflowingAddSigned(rhs: Isize): Pair<Usize, Boolean> =
    if (rhs.toLong() >= 0L) {
        val mag = rhs.toUsize()
        val res = this + mag
        Pair(res, res < this)
    } else {
        val mag = rhs.toUsize().wrappingNeg()
        val res = this - mag
        Pair(res, this < mag)
    }

public fun Usize.overflowingSubSigned(rhs: Isize): Pair<Usize, Boolean> =
    if (rhs.toLong() >= 0L) {
        val mag = rhs.toUsize()
        val res = this - mag
        Pair(res, this < mag)
    } else {
        val mag = rhs.toUsize().wrappingNeg()
        val res = this + mag
        Pair(res, res < this)
    }

public fun Usize.checkedAdd(rhs: Usize): Usize? = overflowingAdd(rhs).let { if (it.second) null else it.first }

public fun Usize.checkedSub(rhs: Usize): Usize? = overflowingSub(rhs).let { if (it.second) null else it.first }

public fun Usize.checkedMul(rhs: Usize): Usize? = overflowingMul(rhs).let { if (it.second) null else it.first }

public fun Usize.checkedDiv(rhs: Usize): Usize? = if (rhs == Usize.ZERO) null else this / rhs

public fun Usize.checkedRem(rhs: Usize): Usize? = if (rhs == Usize.ZERO) null else this % rhs

public fun Usize.checkedNeg(): Usize? = if (this == Usize.ZERO) Usize.ZERO else null

public fun Usize.checkedPow(exp: UInt): Usize? {
    var acc = Usize.ONE
    var b = this
    var e = exp
    while (e > 0u) {
        if ((e and 1u) != 0u) acc = acc.checkedMul(b) ?: return null
        e = e shr 1
        if (e > 0u) b = b.checkedMul(b) ?: return null
    }
    return acc
}

public fun Usize.checkedShl(rhs: UInt): Usize? = if (rhs < Usize.BITS) this shl rhs.toInt() else null

public fun Usize.checkedShr(rhs: UInt): Usize? = if (rhs < Usize.BITS) this shr rhs.toInt() else null

public fun Usize.checkedDivEuclid(rhs: Usize): Usize? = checkedDiv(rhs)

public fun Usize.checkedRemEuclid(rhs: Usize): Usize? = checkedRem(rhs)

public fun Usize.checkedAddSigned(rhs: Isize): Usize? = overflowingAddSigned(rhs).let { if (it.second) null else it.first }

public fun Usize.checkedSubSigned(rhs: Isize): Usize? = overflowingSubSigned(rhs).let { if (it.second) null else it.first }

public fun Usize.checkedSignedDiff(rhs: Usize): Isize? {
    val res = (this - rhs).toIsize()
    val overflow = (this >= rhs) == (res.toLong() < 0L)
    return if (overflow) null else res
}

public fun Usize.checkedNextPowerOfTwo(): Usize? {
    if (this <= Usize.ONE) return Usize.ONE
    val maxPow2 = Usize.ONE shl (POINTER_WIDTH - 1)
    if (this > maxPow2) return null
    val p = POINTER_WIDTH - (this - Usize.ONE).leadingZeros().toInt()
    return Usize.ONE shl p
}

public fun Usize.nextPowerOfTwo(): Usize = checkedNextPowerOfTwo() ?: error("nextPowerOfTwo overflow for $this")

public fun Usize.isPowerOfTwo(): Boolean = this != Usize.ZERO && (this and (this - Usize.ONE)) == Usize.ZERO

public fun Usize.checkedNextMultipleOf(rhs: Usize): Usize? {
    if (rhs == Usize.ZERO) return null
    val r = this % rhs
    return if (r == Usize.ZERO) this else checkedAdd(rhs - r)
}

public fun Usize.nextMultipleOf(rhs: Usize): Usize = checkedNextMultipleOf(rhs) ?: error("nextMultipleOf overflow for $this")

public fun Usize.strictAdd(rhs: Usize): Usize = checkedAdd(rhs) ?: error("attempt to add with overflow")

public fun Usize.strictSub(rhs: Usize): Usize = checkedSub(rhs) ?: error("attempt to subtract with overflow")

public fun Usize.strictMul(rhs: Usize): Usize = checkedMul(rhs) ?: error("attempt to multiply with overflow")

public fun Usize.strictDiv(rhs: Usize): Usize = checkedDiv(rhs) ?: error("attempt to divide by zero")

public fun Usize.strictRem(rhs: Usize): Usize = checkedRem(rhs) ?: error("attempt to calculate remainder by zero")

public fun Usize.strictNeg(): Usize = checkedNeg() ?: error("attempt to negate with overflow")

public fun Usize.strictPow(exp: UInt): Usize = checkedPow(exp) ?: error("attempt to pow with overflow")

public fun Usize.strictShl(rhs: UInt): Usize = checkedShl(rhs) ?: error("attempt to shift left with overflow")

public fun Usize.strictShr(rhs: UInt): Usize = checkedShr(rhs) ?: error("attempt to shift right with overflow")

public fun Usize.strictDivEuclid(rhs: Usize): Usize = checkedDivEuclid(rhs) ?: error("attempt to divide by zero")

public fun Usize.strictRemEuclid(rhs: Usize): Usize = checkedRemEuclid(rhs) ?: error("attempt to calculate remainder by zero")

public fun Usize.strictAddSigned(rhs: Isize): Usize = checkedAddSigned(rhs) ?: error("attempt to add with overflow")

public fun Usize.strictSubSigned(rhs: Isize): Usize = checkedSubSigned(rhs) ?: error("attempt to subtract with overflow")

public fun Usize.saturatingAdd(rhs: Usize): Usize = overflowingAdd(rhs).let { if (it.second) Usize.MAX else it.first }

public fun Usize.saturatingSub(rhs: Usize): Usize = if (this > rhs) this - rhs else Usize.ZERO

public fun Usize.saturatingMul(rhs: Usize): Usize = overflowingMul(rhs).let { if (it.second) Usize.MAX else it.first }

public fun Usize.saturatingDiv(rhs: Usize): Usize = this / rhs

public fun Usize.saturatingPow(exp: UInt): Usize {
    var acc = Usize.ONE
    var b = this
    var e = exp
    while (e > 0u) {
        if ((e and 1u) != 0u) acc = acc.checkedMul(b) ?: return Usize.MAX
        e = e shr 1
        if (e > 0u) b = b.checkedMul(b) ?: return Usize.MAX
    }
    return acc
}

public fun Usize.saturatingAddSigned(rhs: Isize): Usize {
    val (res, ovf) = overflowingAddSigned(rhs)
    return if (!ovf) {
        res
    } else if (rhs.toLong() < 0L) {
        Usize.ZERO
    } else {
        Usize.MAX
    }
}

public fun Usize.saturatingSubSigned(rhs: Isize): Usize {
    val (res, ovf) = overflowingSubSigned(rhs)
    return if (!ovf) {
        res
    } else if (rhs.toLong() < 0L) {
        Usize.MAX
    } else {
        Usize.ZERO
    }
}

public fun Usize.carryingAdd(rhs: Usize, carry: Boolean): Pair<Usize, Boolean> {
    val (a, o1) = overflowingAdd(rhs)
    val (b, o2) = a.overflowingAdd(if (carry) Usize.ONE else Usize.ZERO)
    return Pair(b, o1 || o2)
}

public fun Usize.borrowingSub(rhs: Usize, borrow: Boolean): Pair<Usize, Boolean> {
    val (a, o1) = overflowingSub(rhs)
    val (b, o2) = a.overflowingSub(if (borrow) Usize.ONE else Usize.ZERO)
    return Pair(b, o1 || o2)
}

public fun Usize.wideningMul(rhs: Usize): Pair<Usize, Usize> =
    if (POINTER_WIDTH == 32) {
        val prod = this.toULong() * rhs.toULong()
        Pair((prod and 0xFFFF_FFFFuL).toUsize(), (prod shr 32).toUsize())
    } else {
        kmU128Mul(this.toULong(), 0uL, rhs.toULong(), 0uL).let { Pair(it.lo.toUsize(), it.hi.toUsize()) }
    }

public fun Usize.countOnes(): UInt = kmCtpopU64(this.toULong())

public fun Usize.countZeros(): UInt = Usize.BITS - countOnes()

public fun Usize.leadingZeros(): UInt =
    if (POINTER_WIDTH == 32) kmCtlzU32(this.toUInt()) else kmCtlzU64(this.toULong())

public fun Usize.trailingZeros(): UInt =
    if (POINTER_WIDTH == 32) kmCttzU32(this.toUInt()) else kmCttzU64(this.toULong())

public fun Usize.leadingOnes(): UInt = inv().leadingZeros()

public fun Usize.trailingOnes(): UInt = inv().trailingZeros()

public fun Usize.reverseBits(): Usize =
    if (POINTER_WIDTH == 32) kmBitreverseU32(this.toUInt()).toUsize() else kmBitreverseU64(this.toULong()).toUsize()

public fun Usize.swapBytes(): Usize =
    if (POINTER_WIDTH == 32) kmBswapU32(this.toUInt()).toUsize() else kmBswapU64(this.toULong()).toUsize()

public fun Usize.toBe(): Usize = swapBytes()

public fun Usize.toLe(): Usize = this

public fun Usize.Companion.fromBe(x: Usize): Usize = x.toBe()

public fun Usize.Companion.fromLe(x: Usize): Usize = x.toLe()

public fun fromBeUsize(x: Usize): Usize = x.toBe()

public fun fromLeUsize(x: Usize): Usize = x.toLe()

public fun Usize.rotateLeft(n: UInt): Usize =
    if (POINTER_WIDTH == 32) this.toUInt().rotateLeft(n.toInt()).toUsize() else this.toULong().rotateLeft(n.toInt()).toUsize()

public fun Usize.rotateRight(n: UInt): Usize =
    if (POINTER_WIDTH == 32) this.toUInt().rotateRight(n.toInt()).toUsize() else this.toULong().rotateRight(n.toInt()).toUsize()

public fun Usize.toLeBytes(): RustArray<UByte> {
    val n = usizeByteWidth()
    val raw = this.toULong()
    return RustArray.allocate(n, PrimitiveLayouts.U8) { idx -> ((raw shr (idx * 8)) and 0xFFuL).toUByte() }
}

public fun Usize.toBeBytes(): RustArray<UByte> {
    val n = usizeByteWidth()
    val raw = this.toULong()
    return RustArray.allocate(n, PrimitiveLayouts.U8) { idx -> ((raw shr ((n - 1 - idx) * 8)) and 0xFFuL).toUByte() }
}

public fun Usize.toNeBytes(): RustArray<UByte> = toLeBytes()

public fun Usize.Companion.fromLeBytes(bytes: SliceRef<UByte>): Usize {
    val n = usizeByteWidth()
    require(bytes.len.toInt() == n) { "Expected $n bytes for Usize, got ${bytes.len}" }
    var acc = 0uL
    for (i in 0 until n) {
        acc = acc or (bytes[i].toULong() shl (i * 8))
    }
    return acc.toUsize()
}

public fun Usize.Companion.fromBeBytes(bytes: SliceRef<UByte>): Usize {
    val n = usizeByteWidth()
    require(bytes.len.toInt() == n) { "Expected $n bytes for Usize, got ${bytes.len}" }
    var acc = 0uL
    for (i in 0 until n) {
        acc = (acc shl 8) or bytes[i].toULong()
    }
    return acc.toUsize()
}

public fun Usize.Companion.fromNeBytes(bytes: SliceRef<UByte>): Usize = fromLeBytes(bytes)

public fun Usize.Companion.fromLeBytes(bytes: UByteArray): Usize {
    val n = usizeByteWidth()
    require(bytes.size == n) { "Expected $n bytes for Usize, got ${bytes.size}" }
    var acc = 0uL
    for (i in 0 until n) {
        acc = acc or (bytes[i].toULong() shl (i * 8))
    }
    return acc.toUsize()
}

public fun Usize.Companion.fromBeBytes(bytes: UByteArray): Usize {
    val n = usizeByteWidth()
    require(bytes.size == n) { "Expected $n bytes for Usize, got ${bytes.size}" }
    var acc = 0uL
    for (i in 0 until n) {
        acc = (acc shl 8) or bytes[i].toULong()
    }
    return acc.toUsize()
}

public fun Usize.Companion.fromNeBytes(bytes: UByteArray): Usize = fromLeBytes(bytes)

public fun Usize.Companion.fromLeBytes(bytes: List<UByte>): Usize {
    val n = usizeByteWidth()
    require(bytes.size == n) { "Expected $n bytes for Usize, got ${bytes.size}" }
    var acc = 0uL
    for (i in 0 until n) {
        acc = acc or (bytes[i].toULong() shl (i * 8))
    }
    return acc.toUsize()
}

public fun Usize.Companion.fromBeBytes(bytes: List<UByte>): Usize {
    val n = usizeByteWidth()
    require(bytes.size == n) { "Expected $n bytes for Usize, got ${bytes.size}" }
    var acc = 0uL
    for (i in 0 until n) {
        acc = (acc shl 8) or bytes[i].toULong()
    }
    return acc.toUsize()
}

public fun Usize.Companion.fromNeBytes(bytes: List<UByte>): Usize = fromLeBytes(bytes)

public fun Usize.midpoint(rhs: Usize): Usize = ((this and rhs) + ((this xor rhs) shr 1))

public fun Usize.isMultipleOf(rhs: Usize): Boolean = if (rhs == Usize.ZERO) this == Usize.ZERO else this % rhs == Usize.ZERO

public fun Usize.divEuclid(rhs: Usize): Usize = this / rhs

public fun Usize.remEuclid(rhs: Usize): Usize = this % rhs

public fun Usize.wrappingDivEuclid(rhs: Usize): Usize = this / rhs

public fun Usize.wrappingRemEuclid(rhs: Usize): Usize = this % rhs

public fun Usize.overflowingDivEuclid(rhs: Usize): Pair<Usize, Boolean> = Pair(this / rhs, false)

public fun Usize.overflowingRemEuclid(rhs: Usize): Pair<Usize, Boolean> = Pair(this % rhs, false)

public fun Usize.divCeil(rhs: Usize): Usize {
    val d = this / rhs
    val r = this % rhs
    return if (r > Usize.ZERO) d + Usize.ONE else d
}

public fun Usize.ilog2(): UInt {
    check(this > Usize.ZERO) { "ilog2 requires positive argument" }
    return (Usize.BITS - 1u) - leadingZeros()
}

public fun Usize.checkedIlog2(): UInt? = if (this == Usize.ZERO) null else (Usize.BITS - 1u) - leadingZeros()

public fun Usize.ilog10(): UInt {
    check(this > Usize.ZERO) { "ilog10 requires positive argument" }
    var v = this.toULong()
    var r = 0u
    while (v >= 10uL) {
        v /= 10uL
        r += 1u
    }
    return r
}

public fun Usize.checkedIlog10(): UInt? = if (this == Usize.ZERO) null else ilog10()

public fun Usize.checkedIlog(base: Usize): UInt? {
    if (base < 2u.toUsize() || this == Usize.ZERO) return null
    var v = this
    var r = 0u
    while (v >= base) {
        v /= base
        r += 1u
    }
    return r
}

public fun Usize.ilog(base: Usize): UInt {
    require(base >= 2u.toUsize()) { "base of integer logarithm must be at least 2" }
    check(this > Usize.ZERO) { "argument of integer logarithm must be positive" }
    return checkedIlog(base)!!
}

public fun Usize.isqrt(): Usize = isqrtUsizeBits(this.toULong()).toUsize()

public fun Usize.castSigned(): Isize = this.toIsize()

public fun Usize.absDiff(other: Usize): Usize = if (this >= other) this - other else other - this

public fun rustFromStrRadixUsize(s: String, radix: UInt): Result<Usize, ParseIntError> {
    if (s.isEmpty()) return Result.Err<Usize, ParseIntError>(ParseIntError(IntErrorKind.Empty))
    val r = radix.toInt()
    if (r !in 2..36) return Result.Err<Usize, ParseIntError>(ParseIntError(IntErrorKind.InvalidDigit))
    var start = 0
    if (s[0] == '+') start = 1
    if (start >= s.length) return Result.Err<Usize, ParseIntError>(ParseIntError(IntErrorKind.InvalidDigit))
    var acc = 0uL
    val maxVal = Usize.MAX.toULong()
    val ur = radix.toULong()
    for (i in start until s.length) {
        val digit = kmUsizeDigit(s[i], r) ?: return Result.Err<Usize, ParseIntError>(ParseIntError(IntErrorKind.InvalidDigit))
        val uDigit = digit.toULong()
        if (acc > (maxVal - uDigit) / ur) {
            return Result.Err<Usize, ParseIntError>(ParseIntError(IntErrorKind.PosOverflow))
        }
        acc = acc * ur + uDigit
    }
    return Result.Ok<Usize, ParseIntError>(acc.toUsize())
}

public fun Usize.Companion.fromStrRadix(s: String, radix: UInt): Result<Usize, ParseIntError> =
    rustFromStrRadixUsize(s, radix)

// ---- Isize ----
public fun Isize.wrappingAdd(rhs: Isize): Isize = this + rhs

public fun Isize.wrappingSub(rhs: Isize): Isize = this - rhs

public fun Isize.wrappingMul(rhs: Isize): Isize = this * rhs

public fun Isize.wrappingDiv(rhs: Isize): Isize = this / rhs

public fun Isize.wrappingRem(rhs: Isize): Isize = this % rhs

public fun Isize.wrappingNeg(): Isize = -this

public fun Isize.wrappingAbs(): Isize = if (this.toLong() < 0L) -this else this

public fun Isize.wrappingShl(rhs: UInt): Isize = this shl rhs.toInt()

public fun Isize.wrappingShr(rhs: UInt): Isize = this shr rhs.toInt()

public fun Isize.wrappingPow(exp: UInt): Isize = rustPow(this, exp)

public fun Isize.wrappingAddUnsigned(rhs: Usize): Isize = (this.toUsize() + rhs).toIsize()

public fun Isize.wrappingSubUnsigned(rhs: Usize): Isize = (this.toUsize() - rhs).toIsize()

public fun Isize.uncheckedAdd(rhs: Isize): Isize = this + rhs

public fun Isize.uncheckedSub(rhs: Isize): Isize = this - rhs

public fun Isize.uncheckedMul(rhs: Isize): Isize = this * rhs

public fun Isize.uncheckedDiv(rhs: Isize): Isize = this / rhs

public fun Isize.uncheckedRem(rhs: Isize): Isize = this % rhs

public fun Isize.uncheckedNeg(): Isize = -this

public fun Isize.uncheckedShl(rhs: UInt): Isize = this shl rhs.toInt()

public fun Isize.uncheckedShr(rhs: UInt): Isize = this shr rhs.toInt()

public fun Isize.overflowingAdd(rhs: Isize): Pair<Isize, Boolean> =
    if (POINTER_WIDTH == 32) {
        kmAddWithOverflowI32(this.toInt(), rhs.toInt()).let { Pair(it.value.toIsize(), it.overflowed) }
    } else {
        kmAddWithOverflowI64(this.toLong(), rhs.toLong()).let { Pair(it.value.toIsize(), it.overflowed) }
    }

public fun Isize.overflowingSub(rhs: Isize): Pair<Isize, Boolean> =
    if (POINTER_WIDTH == 32) {
        kmSubWithOverflowI32(this.toInt(), rhs.toInt()).let { Pair(it.value.toIsize(), it.overflowed) }
    } else {
        kmSubWithOverflowI64(this.toLong(), rhs.toLong()).let { Pair(it.value.toIsize(), it.overflowed) }
    }

public fun Isize.overflowingMul(rhs: Isize): Pair<Isize, Boolean> =
    if (POINTER_WIDTH == 32) {
        kmMulWithOverflowI32(this.toInt(), rhs.toInt()).let { Pair(it.value.toIsize(), it.overflowed) }
    } else {
        kmMulWithOverflowI64(this.toLong(), rhs.toLong()).let { Pair(it.value.toIsize(), it.overflowed) }
    }

public fun Isize.overflowingNeg(): Pair<Isize, Boolean> = Pair(wrappingNeg(), this == Isize.MIN)

public fun Isize.overflowingAbs(): Pair<Isize, Boolean> = Pair(wrappingAbs(), this == Isize.MIN)

public fun Isize.overflowingDiv(rhs: Isize): Pair<Isize, Boolean> =
    if (this == Isize.MIN && rhs.toLong() == -1L) Pair(Isize.MIN, true) else Pair(this / rhs, false)

public fun Isize.overflowingRem(rhs: Isize): Pair<Isize, Boolean> =
    if (this == Isize.MIN && rhs.toLong() == -1L) Pair(Isize.ZERO, true) else Pair(this % rhs, false)

public fun Isize.overflowingPow(exp: UInt): Pair<Isize, Boolean> {
    var acc = Isize.ONE
    var b = this
    var e = exp
    var overflow = false
    while (e > 0u) {
        if ((e and 1u) != 0u) {
            val m = acc.overflowingMul(b)
            acc = m.first
            overflow = overflow || m.second
        }
        e = e shr 1
        if (e > 0u) {
            val m = b.overflowingMul(b)
            b = m.first
            overflow = overflow || m.second
        }
    }
    return Pair(acc, overflow)
}

public fun Isize.overflowingShl(rhs: UInt): Pair<Isize, Boolean> = Pair(wrappingShl(rhs), rhs >= Isize.BITS)

public fun Isize.overflowingShr(rhs: UInt): Pair<Isize, Boolean> = Pair(wrappingShr(rhs), rhs >= Isize.BITS)

public fun Isize.overflowingAddSigned(rhs: Isize): Pair<Isize, Boolean> = overflowingAdd(rhs)

public fun Isize.overflowingAddUnsigned(rhs: Usize): Pair<Isize, Boolean> {
    val maxDelta = Isize.MAX.toUsize() - this.toUsize()
    return Pair((this.toUsize() + rhs).toIsize(), rhs > maxDelta)
}

public fun Isize.overflowingSubUnsigned(rhs: Usize): Pair<Isize, Boolean> {
    val maxDelta = this.toUsize() - Isize.MIN.toUsize()
    return Pair((this.toUsize() - rhs).toIsize(), rhs > maxDelta)
}

public fun Isize.carryingAdd(rhs: Isize, carry: Boolean): Pair<Isize, Boolean> {
    val (a, b) = overflowingAdd(rhs)
    val (c, d) = a.overflowingAdd(if (carry) Isize.ONE else Isize.ZERO)
    return Pair(c, b != d)
}

public fun Isize.borrowingSub(rhs: Isize, borrow: Boolean): Pair<Isize, Boolean> {
    val (a, b) = overflowingSub(rhs)
    val (c, d) = a.overflowingSub(if (borrow) Isize.ONE else Isize.ZERO)
    return Pair(c, b != d)
}

public fun Isize.checkedAdd(rhs: Isize): Isize? = overflowingAdd(rhs).let { if (it.second) null else it.first }

public fun Isize.checkedSub(rhs: Isize): Isize? = overflowingSub(rhs).let { if (it.second) null else it.first }

public fun Isize.checkedMul(rhs: Isize): Isize? = overflowingMul(rhs).let { if (it.second) null else it.first }

public fun Isize.checkedDiv(rhs: Isize): Isize? =
    if (rhs == Isize.ZERO || (this == Isize.MIN && rhs.toLong() == -1L)) null else this / rhs

public fun Isize.checkedRem(rhs: Isize): Isize? =
    if (rhs == Isize.ZERO || (this == Isize.MIN && rhs.toLong() == -1L)) null else this % rhs

public fun Isize.checkedNeg(): Isize? = if (this == Isize.MIN) null else -this

public fun Isize.checkedAbs(): Isize? =
    if (this == Isize.MIN) {
        null
    } else if (this.toLong() < 0L) {
        -this
    } else {
        this
    }

public fun Isize.checkedPow(exp: UInt): Isize? {
    var acc = Isize.ONE
    var b = this
    var e = exp
    while (e > 0u) {
        if ((e and 1u) != 0u) acc = acc.checkedMul(b) ?: return null
        e = e shr 1
        if (e > 0u) b = b.checkedMul(b) ?: return null
    }
    return acc
}

public fun Isize.checkedShl(rhs: UInt): Isize? = if (rhs < Isize.BITS) this shl rhs.toInt() else null

public fun Isize.checkedShr(rhs: UInt): Isize? = if (rhs < Isize.BITS) this shr rhs.toInt() else null

public fun Isize.checkedDivEuclid(rhs: Isize): Isize? =
    if (rhs == Isize.ZERO || (this == Isize.MIN && rhs.toLong() == -1L)) null else divEuclid(rhs)

public fun Isize.checkedRemEuclid(rhs: Isize): Isize? =
    if (rhs == Isize.ZERO || (this == Isize.MIN && rhs.toLong() == -1L)) null else remEuclid(rhs)

public fun Isize.wrappingDivEuclid(rhs: Isize): Isize =
    if (this == Isize.MIN && rhs.toLong() == -1L) this else divEuclid(rhs)

public fun Isize.wrappingRemEuclid(rhs: Isize): Isize =
    if (this == Isize.MIN && rhs.toLong() == -1L) Isize.ZERO else remEuclid(rhs)

public fun Isize.overflowingDivEuclid(rhs: Isize): Pair<Isize, Boolean> =
    if (this == Isize.MIN && rhs.toLong() == -1L) Pair(this, true) else Pair(divEuclid(rhs), false)

public fun Isize.overflowingRemEuclid(rhs: Isize): Pair<Isize, Boolean> =
    if (rhs.toLong() == -1L) Pair(Isize.ZERO, this == Isize.MIN) else Pair(remEuclid(rhs), false)

public fun Isize.checkedAddUnsigned(rhs: Usize): Isize? = overflowingAddUnsigned(rhs).let { if (it.second) null else it.first }

public fun Isize.checkedSubUnsigned(rhs: Usize): Isize? = overflowingSubUnsigned(rhs).let { if (it.second) null else it.first }

public fun Isize.strictAdd(rhs: Isize): Isize = checkedAdd(rhs) ?: error("attempt to add with overflow")

public fun Isize.strictSub(rhs: Isize): Isize = checkedSub(rhs) ?: error("attempt to subtract with overflow")

public fun Isize.strictMul(rhs: Isize): Isize = checkedMul(rhs) ?: error("attempt to multiply with overflow")

public fun Isize.strictDiv(rhs: Isize): Isize = checkedDiv(rhs) ?: error("attempt to divide by zero or with overflow")

public fun Isize.strictRem(rhs: Isize): Isize = checkedRem(rhs) ?: error("attempt to calculate the remainder with overflow")

public fun Isize.strictNeg(): Isize = checkedNeg() ?: error("attempt to negate with overflow")

public fun Isize.strictAbs(): Isize = checkedAbs() ?: error("attempt to compute abs with overflow")

public fun Isize.strictPow(exp: UInt): Isize = checkedPow(exp) ?: error("attempt to pow with overflow")

public fun Isize.strictShl(rhs: UInt): Isize = checkedShl(rhs) ?: error("attempt to shift left with overflow")

public fun Isize.strictShr(rhs: UInt): Isize = checkedShr(rhs) ?: error("attempt to shift right with overflow")

public fun Isize.strictDivEuclid(rhs: Isize): Isize =
    checkedDivEuclid(rhs) ?: error("attempt to divide by zero or with overflow")

public fun Isize.strictRemEuclid(rhs: Isize): Isize =
    checkedRemEuclid(rhs) ?: error("attempt to calculate the remainder with overflow")

public fun Isize.strictAddUnsigned(rhs: Usize): Isize = checkedAddUnsigned(rhs) ?: error("attempt to add with overflow")

public fun Isize.strictSubUnsigned(rhs: Usize): Isize = checkedSubUnsigned(rhs) ?: error("attempt to subtract with overflow")

public fun Isize.saturatingAdd(rhs: Isize): Isize =
    overflowingAdd(rhs).let { (v, ovf) ->
        if (!ovf) {
            v
        } else if (this.toLong() < 0L) {
            Isize.MIN
        } else {
            Isize.MAX
        }
    }

public fun Isize.saturatingSub(rhs: Isize): Isize =
    overflowingSub(rhs).let { (v, ovf) ->
        if (!ovf) {
            v
        } else if (this.toLong() < 0L) {
            Isize.MIN
        } else {
            Isize.MAX
        }
    }

public fun Isize.saturatingMul(rhs: Isize): Isize =
    overflowingMul(rhs).let { (v, ovf) ->
        if (!ovf) {
            v
        } else if ((this.toLong() < 0L) xor (rhs.toLong() < 0L)) {
            Isize.MIN
        } else {
            Isize.MAX
        }
    }

public fun Isize.saturatingDiv(rhs: Isize): Isize =
    if (this == Isize.MIN && rhs.toLong() == -1L) Isize.MAX else this / rhs

public fun Isize.saturatingNeg(): Isize = if (this == Isize.MIN) Isize.MAX else -this

public fun Isize.saturatingAbs(): Isize =
    if (this == Isize.MIN) {
        Isize.MAX
    } else if (this.toLong() < 0L) {
        -this
    } else {
        this
    }

public fun Isize.saturatingPow(exp: UInt): Isize {
    if (exp == 0u) return Isize.ONE
    if (this == Isize.ZERO) return Isize.ZERO
    if (this == Isize.ONE) return Isize.ONE
    if (this.toLong() == -1L) return if ((exp and 1u) == 0u) Isize.ONE else (-1).toIsize()
    val ovfVal = if (this.toLong() < 0L && (exp and 1u) != 0u) Isize.MIN else Isize.MAX
    var acc = Isize.ONE
    var b = this
    var e = exp
    while (e > 0u) {
        if ((e and 1u) != 0u) acc = acc.checkedMul(b) ?: return ovfVal
        e = e shr 1
        if (e > 0u) b = b.checkedMul(b) ?: return ovfVal
    }
    return acc
}

public fun Isize.saturatingAddUnsigned(rhs: Usize): Isize =
    checkedAddUnsigned(rhs) ?: Isize.MAX

public fun Isize.saturatingSubUnsigned(rhs: Usize): Isize =
    checkedSubUnsigned(rhs) ?: Isize.MIN

public fun Isize.countOnes(): UInt = this.toUsize().countOnes()

public fun Isize.countZeros(): UInt = this.toUsize().countZeros()

public fun Isize.leadingZeros(): UInt = this.toUsize().leadingZeros()

public fun Isize.trailingZeros(): UInt = this.toUsize().trailingZeros()

public fun Isize.leadingOnes(): UInt = this.toUsize().leadingOnes()

public fun Isize.trailingOnes(): UInt = this.toUsize().trailingOnes()

public fun Isize.reverseBits(): Isize = this.toUsize().reverseBits().toIsize()

public fun Isize.swapBytes(): Isize = this.toUsize().swapBytes().toIsize()

public fun Isize.toBe(): Isize = swapBytes()

public fun Isize.toLe(): Isize = this

public fun Isize.Companion.fromBe(x: Isize): Isize = x.toBe()

public fun Isize.Companion.fromLe(x: Isize): Isize = x.toLe()

public fun fromBeIsize(x: Isize): Isize = x.toBe()

public fun fromLeIsize(x: Isize): Isize = x.toLe()

public fun Isize.rotateLeft(n: UInt): Isize = this.toUsize().rotateLeft(n).toIsize()

public fun Isize.rotateRight(n: UInt): Isize = this.toUsize().rotateRight(n).toIsize()

public fun Isize.toLeBytes(): RustArray<UByte> = this.toUsize().toLeBytes()

public fun Isize.toBeBytes(): RustArray<UByte> = this.toUsize().toBeBytes()

public fun Isize.toNeBytes(): RustArray<UByte> = this.toUsize().toNeBytes()

public fun Isize.Companion.fromLeBytes(bytes: SliceRef<UByte>): Isize = Usize.fromLeBytes(bytes).toIsize()

public fun Isize.Companion.fromBeBytes(bytes: SliceRef<UByte>): Isize = Usize.fromBeBytes(bytes).toIsize()

public fun Isize.Companion.fromNeBytes(bytes: SliceRef<UByte>): Isize = Usize.fromNeBytes(bytes).toIsize()

public fun Isize.Companion.fromLeBytes(bytes: UByteArray): Isize = Usize.fromLeBytes(bytes).toIsize()

public fun Isize.Companion.fromBeBytes(bytes: UByteArray): Isize = Usize.fromBeBytes(bytes).toIsize()

public fun Isize.Companion.fromNeBytes(bytes: UByteArray): Isize = Usize.fromNeBytes(bytes).toIsize()

public fun Isize.Companion.fromLeBytes(bytes: List<UByte>): Isize = Usize.fromLeBytes(bytes).toIsize()

public fun Isize.Companion.fromBeBytes(bytes: List<UByte>): Isize = Usize.fromBeBytes(bytes).toIsize()

public fun Isize.Companion.fromNeBytes(bytes: List<UByte>): Isize = Usize.fromNeBytes(bytes).toIsize()

public fun Isize.midpoint(rhs: Isize): Isize {
    val t = ((this xor rhs) shr 1) + (this and rhs)
    return t + ((if (t < Isize.ZERO) Isize.ONE else Isize.ZERO) and (this xor rhs))
}

public fun Isize.isMultipleOf(rhs: Isize): Boolean =
    if (rhs == Isize.ZERO) this == Isize.ZERO else !(this == Isize.MIN && rhs.toLong() == -1L) && (this % rhs == Isize.ZERO)

public fun Isize.divEuclid(rhs: Isize): Isize {
    if (rhs == Isize.ZERO) throw ArithmeticException("/ by zero")
    if (this == Isize.MIN && rhs.toLong() == -1L) throw ArithmeticException("attempt to divide with overflow")
    val q = this / rhs
    if (this % rhs < Isize.ZERO) {
        return if (rhs > Isize.ZERO) q - Isize.ONE else q + Isize.ONE
    }
    return q
}

public fun Isize.remEuclid(rhs: Isize): Isize {
    if (rhs == Isize.ZERO) throw ArithmeticException("/ by zero")
    if (this == Isize.MIN && rhs.toLong() == -1L) throw ArithmeticException("attempt to calculate remainder with overflow")
    val r = this % rhs
    return if (r < Isize.ZERO) {
        r.wrappingAdd(rhs.wrappingAbs())
    } else {
        r
    }
}

public fun Isize.divFloor(rhs: Isize): Isize {
    if (rhs == Isize.ZERO) throw ArithmeticException("/ by zero")
    if (this == Isize.MIN && rhs.toLong() == -1L) throw ArithmeticException("attempt to divide with overflow")
    val d = this / rhs
    val r = this % rhs
    val correction = (this xor rhs) shr (Isize.BITS.toInt() - 1)
    return if (r != Isize.ZERO) d + correction else d
}

public fun Isize.divCeil(rhs: Isize): Isize {
    val d = this / rhs
    val r = this % rhs
    val corr = if ((this.toLong() < 0L) == (rhs.toLong() < 0L) && r != Isize.ZERO) Isize.ONE else Isize.ZERO
    return d + corr
}

public fun Isize.ilog2(): UInt {
    check(this > Isize.ZERO) { "ilog2 requires positive argument" }
    return (Isize.BITS - 1u) - leadingZeros()
}

public fun Isize.checkedIlog2(): UInt? = if (this <= Isize.ZERO) null else (Isize.BITS - 1u) - leadingZeros()

public fun Isize.ilog10(): UInt {
    check(this > Isize.ZERO) { "ilog10 requires positive argument" }
    return this.toUsize().ilog10()
}

public fun Isize.checkedIlog10(): UInt? = if (this <= Isize.ZERO) null else ilog10()

public fun Isize.checkedIlog(base: Isize): UInt? {
    if (base < 2.toIsize() || this <= Isize.ZERO) return null
    return this.toUsize().checkedIlog(base.toUsize())
}

public fun Isize.ilog(base: Isize): UInt {
    require(base >= 2.toIsize()) { "base of integer logarithm must be at least 2" }
    check(this > Isize.ZERO) { "argument of integer logarithm must be positive" }
    return checkedIlog(base)!!
}

public fun Isize.isqrt(): Isize {
    check(this >= Isize.ZERO) { "argument of integer square root cannot be negative" }
    return isqrtUsizeBits(this.toULong()).toIsize()
}

public fun Isize.castUnsigned(): Usize = this.toUsize()

public fun Isize.abs(): Isize = if (this.toLong() < 0L) -this else this

public fun Isize.unsignedAbs(): Usize =
    if (this.toLong() < 0L) (Usize.ZERO - this.toUsize()) else this.toUsize()

public fun Isize.neg(): Isize = -this

public fun Isize.signum(): Isize =
    if (this > Isize.ZERO) {
        Isize.ONE
    } else if (this < Isize.ZERO) {
        (-1).toIsize()
    } else {
        Isize.ZERO
    }

public fun Isize.isPositive(): Boolean = this > Isize.ZERO

public fun Isize.isNegative(): Boolean = this < Isize.ZERO

public fun Isize.clampMagnitude(limit: Usize): Isize {
    val mag = unsignedAbs()
    if (mag <= limit) return this
    return if (this.toLong() < 0L) (Usize.ZERO - limit).toIsize() else limit.toIsize()
}

public fun Isize.absDiff(other: Isize): Usize =
    if (this >= other) {
        (this.toUsize() - other.toUsize())
    } else {
        (other.toUsize() - this.toUsize())
    }

public fun rustFromStrRadixIsize(s: String, radix: UInt): Result<Isize, ParseIntError> {
    if (s.isEmpty()) return Result.Err<Isize, ParseIntError>(ParseIntError(IntErrorKind.Empty))
    val r = radix.toInt()
    if (r !in 2..36) return Result.Err<Isize, ParseIntError>(ParseIntError(IntErrorKind.InvalidDigit))
    var start = 0
    var negative = false
    when (s[0]) {
        '-' -> {
            negative = true
            start = 1
        }
        '+' -> start = 1
    }
    if (start >= s.length) return Result.Err<Isize, ParseIntError>(ParseIntError(IntErrorKind.InvalidDigit))
    var acc = 0L
    val limit = if (negative) Isize.MIN.toLong() else -Isize.MAX.toLong()
    val multMin = limit / r.toLong()
    for (i in start until s.length) {
        val digit = kmUsizeDigit(s[i], r) ?: return Result.Err<Isize, ParseIntError>(ParseIntError(IntErrorKind.InvalidDigit))
        if (acc < multMin) {
            return Result.Err<Isize, ParseIntError>(
                ParseIntError(if (negative) IntErrorKind.NegOverflow else IntErrorKind.PosOverflow),
            )
        }
        acc *= r.toLong()
        if (acc < limit + digit) {
            return Result.Err<Isize, ParseIntError>(
                ParseIntError(if (negative) IntErrorKind.NegOverflow else IntErrorKind.PosOverflow),
            )
        }
        acc -= digit
    }
    return Result.Ok<Isize, ParseIntError>((if (negative) acc else -acc).toIsize())
}

public fun Isize.Companion.fromStrRadix(s: String, radix: UInt): Result<Isize, ParseIntError> =
    rustFromStrRadixIsize(s, radix)
