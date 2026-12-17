// rust-kotlin: manual
// port-lint: source num/wrapping.rs
package io.github.kotlinmania.rustlang.core.num.wrapping

import io.github.kotlinmania.rustlang.core.I128
import io.github.kotlinmania.rustlang.core.Isize
import io.github.kotlinmania.rustlang.core.U128
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.num.countOnes
import io.github.kotlinmania.rustlang.core.num.countZeros
import io.github.kotlinmania.rustlang.core.num.isNegative
import io.github.kotlinmania.rustlang.core.num.isPositive
import io.github.kotlinmania.rustlang.core.num.isPowerOfTwo
import io.github.kotlinmania.rustlang.core.num.leadingOnes
import io.github.kotlinmania.rustlang.core.num.leadingZeros
import io.github.kotlinmania.rustlang.core.num.reverseBits
import io.github.kotlinmania.rustlang.core.num.rotateLeft
import io.github.kotlinmania.rustlang.core.num.rotateRight
import io.github.kotlinmania.rustlang.core.num.signum
import io.github.kotlinmania.rustlang.core.num.swapBytes
import io.github.kotlinmania.rustlang.core.num.toBe
import io.github.kotlinmania.rustlang.core.num.toLe
import io.github.kotlinmania.rustlang.core.num.trailingOnes
import io.github.kotlinmania.rustlang.core.num.trailingZeros
import io.github.kotlinmania.rustlang.core.num.wrappingAbs
import io.github.kotlinmania.rustlang.core.num.wrappingAdd
import io.github.kotlinmania.rustlang.core.num.wrappingDiv
import io.github.kotlinmania.rustlang.core.num.wrappingMul
import io.github.kotlinmania.rustlang.core.num.wrappingNeg
import io.github.kotlinmania.rustlang.core.num.wrappingNextPowerOfTwo
import io.github.kotlinmania.rustlang.core.num.wrappingPow
import io.github.kotlinmania.rustlang.core.num.wrappingRem
import io.github.kotlinmania.rustlang.core.num.wrappingShl
import io.github.kotlinmania.rustlang.core.num.wrappingShr
import io.github.kotlinmania.rustlang.core.num.wrappingSub
import io.github.kotlinmania.rustlang.core.result.Result
import kotlin.experimental.and
import kotlin.experimental.or
import kotlin.experimental.xor
import kotlin.jvm.JvmName

// Definitions of `Wrapping<T>`.

/**
 * Provides intentionally-wrapped arithmetic on `T`.
 *
 * Operations like `+` on `UInt` values are intended to never overflow,
 * and in some debug configurations overflow is detected and results
 * in a panic. While most arithmetic falls into this category, some
 * code explicitly expects and relies upon modular arithmetic (e.g.,
 * hashing).
 *
 * Wrapping arithmetic can be achieved either through methods like
 * `wrappingAdd`, or through the `Wrapping<T>` type, which says that
 * all standard arithmetic operations on the underlying value are
 * intended to have wrapping semantics.
 *
 * The underlying value can be retrieved through the `.0` index of the
 * `Wrapping` tuple.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * val zero = Wrapping(0u)
 * val one = Wrapping(1u)
 * check(UInt.MAX_VALUE == (zero - one).first)
 * ```
 *
 * # Layout
 *
 * `Wrapping<T>` is guaranteed to have the same layout and ABI as `T`.
 */
public open class Wrapping<T>(
    public var value: T,
) {
    public var field0: T
        get() = value
        set(v) {
            value = v
        }

    public open fun clone(): Wrapping<T> = Wrapping(value)

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.value.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtDisplay(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.value.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtBinary(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.value.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtOctal(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.value.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtLowerHex(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.value.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtUpperHex(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.value.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public companion object
}

public infix fun Wrapping<UByte>.shl(other: Int): Wrapping<UByte> = Wrapping(this.value.wrappingShl(other.toUInt()))

public fun Wrapping<UByte>.shlAssign(other: Int) {
    this.value = this.value.wrappingShl(other.toUInt())
}

public infix fun Wrapping<UByte>.shr(other: Int): Wrapping<UByte> = Wrapping(this.value.wrappingShr(other.toUInt()))

public fun Wrapping<UByte>.shrAssign(other: Int) {
    this.value = this.value.wrappingShr(other.toUInt())
}

public fun Wrapping<UShort>.shlInt(other: Int): Wrapping<UShort> = Wrapping(this.value.wrappingShl(other.toUInt()))

public fun Wrapping<UShort>.shlAssignInt(other: Int) {
    this.value = this.value.wrappingShl(other.toUInt())
}

public fun Wrapping<UShort>.shrInt(other: Int): Wrapping<UShort> = Wrapping(this.value.wrappingShr(other.toUInt()))

public fun Wrapping<UShort>.shrAssignInt(other: Int) {
    this.value = this.value.wrappingShr(other.toUInt())
}

public fun Wrapping<Int>.add(other: Wrapping<Int>): Wrapping<Int> = Wrapping(this.value.wrappingAdd(other.value))

public fun Wrapping<Int>.addAssign(other: Wrapping<Int>) {
    this.value = this.value.wrappingAdd(other.value)
}

public fun Wrapping<Int>.addAssign(other: Int) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<Int>.sub(other: Wrapping<Int>): Wrapping<Int> = Wrapping(this.value.wrappingSub(other.value))

public fun Wrapping<Int>.subAssign(other: Wrapping<Int>) {
    this.value = this.value.wrappingSub(other.value)
}

public fun Wrapping<Int>.subAssign(other: Int) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<Int>.mul(other: Wrapping<Int>): Wrapping<Int> = Wrapping(this.value.wrappingMul(other.value))

public fun Wrapping<Int>.mulAssign(other: Wrapping<Int>) {
    this.value = this.value.wrappingMul(other.value)
}

public fun Wrapping<Int>.mulAssign(other: Int) {
    this.value = this.value.wrappingMul(other)
}

public operator fun Wrapping<Int>.div(other: Wrapping<Int>): Wrapping<Int> = Wrapping(this.value.wrappingDiv(other.value))

public fun Wrapping<Int>.divAssign(other: Wrapping<Int>) {
    this.value = this.value.wrappingDiv(other.value)
}

public fun Wrapping<Int>.divAssign(other: Int) {
    this.value = this.value.wrappingDiv(other)
}

public operator fun Wrapping<Int>.rem(other: Wrapping<Int>): Wrapping<Int> = Wrapping(this.value.wrappingRem(other.value))

public fun Wrapping<Int>.remAssign(other: Wrapping<Int>) {
    this.value = this.value.wrappingRem(other.value)
}

public fun Wrapping<Int>.remAssign(other: Int) {
    this.value = this.value.wrappingRem(other)
}

public operator fun Wrapping<Int>.not(): Wrapping<Int> = Wrapping(this.value.inv())

public fun Wrapping<Int>.bitxor(other: Wrapping<Int>): Wrapping<Int> = Wrapping(this.value xor other.value)

public fun Wrapping<Int>.bitxorAssign(other: Wrapping<Int>) {
    this.value = this.value xor other.value
}

public fun Wrapping<Int>.bitxorAssign(other: Int) {
    this.value = this.value xor other
}

public fun Wrapping<Int>.bitor(other: Wrapping<Int>): Wrapping<Int> = Wrapping(this.value or other.value)

public fun Wrapping<Int>.bitorAssign(other: Wrapping<Int>) {
    this.value = this.value or other.value
}

public fun Wrapping<Int>.bitorAssign(other: Int) {
    this.value = this.value or other
}

public fun Wrapping<Int>.bitand(other: Wrapping<Int>): Wrapping<Int> = Wrapping(this.value and other.value)

public fun Wrapping<Int>.bitandAssign(other: Wrapping<Int>) {
    this.value = this.value and other.value
}

public fun Wrapping<Int>.bitandAssign(other: Int) {
    this.value = this.value and other
}

public fun Wrapping<Int>.neg(): Wrapping<Int> = Wrapping(0.wrappingSub(this.value))

public fun Wrapping<UByte>.addAssign(other: UByte) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<UByte>.subAssign(other: UByte) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<UByte>.mulAssign(other: UByte) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<UByte>.divAssign(other: UByte) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<UByte>.remAssign(other: UByte) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<UByte>.bitxorAssign(other: UByte) {
    this.value = this.value xor other
}

public fun Wrapping<UByte>.bitorAssign(other: UByte) {
    this.value = this.value or other
}

public fun Wrapping<UByte>.bitandAssign(other: UByte) {
    this.value = this.value and other
}

public fun Wrapping<UShort>.addAssign(other: UShort) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<UShort>.subAssign(other: UShort) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<UShort>.mulAssign(other: UShort) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<UShort>.divAssign(other: UShort) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<UShort>.remAssign(other: UShort) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<UShort>.bitxorAssign(other: UShort) {
    this.value = this.value xor other
}

public fun Wrapping<UShort>.bitorAssign(other: UShort) {
    this.value = this.value or other
}

public fun Wrapping<UShort>.bitandAssign(other: UShort) {
    this.value = this.value and other
}

public fun Wrapping<UInt>.addAssign(other: UInt) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<UInt>.subAssign(other: UInt) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<UInt>.mulAssign(other: UInt) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<UInt>.divAssign(other: UInt) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<UInt>.remAssign(other: UInt) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<UInt>.bitxorAssign(other: UInt) {
    this.value = this.value xor other
}

public fun Wrapping<UInt>.bitorAssign(other: UInt) {
    this.value = this.value or other
}

public fun Wrapping<UInt>.bitandAssign(other: UInt) {
    this.value = this.value and other
}

public fun Wrapping<ULong>.addAssign(other: ULong) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<ULong>.subAssign(other: ULong) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<ULong>.mulAssign(other: ULong) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<ULong>.divAssign(other: ULong) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<ULong>.remAssign(other: ULong) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<ULong>.bitxorAssign(other: ULong) {
    this.value = this.value xor other
}

public fun Wrapping<ULong>.bitorAssign(other: ULong) {
    this.value = this.value or other
}

public fun Wrapping<ULong>.bitandAssign(other: ULong) {
    this.value = this.value and other
}

public fun Wrapping<U128>.addAssign(other: U128) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<U128>.subAssign(other: U128) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<U128>.mulAssign(other: U128) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<U128>.divAssign(other: U128) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<U128>.remAssign(other: U128) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<U128>.bitxorAssign(other: U128) {
    this.value = this.value xor other
}

public fun Wrapping<U128>.bitorAssign(other: U128) {
    this.value = this.value or other
}

public fun Wrapping<U128>.bitandAssign(other: U128) {
    this.value = this.value and other
}

public fun Wrapping<Int>.addAssignInt(other: Int) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<Int>.subAssignInt(other: Int) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<Int>.mulAssignInt(other: Int) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<Int>.divAssignInt(other: Int) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<Int>.remAssignInt(other: Int) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<Int>.bitxorAssignInt(other: Int) {
    this.value = this.value xor other
}

public fun Wrapping<Int>.bitorAssignInt(other: Int) {
    this.value = this.value or other
}

public fun Wrapping<Int>.bitandAssignInt(other: Int) {
    this.value = this.value and other
}

public fun Wrapping<Byte>.addAssign(other: Byte) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<Byte>.subAssign(other: Byte) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<Byte>.mulAssign(other: Byte) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<Byte>.divAssign(other: Byte) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<Byte>.remAssign(other: Byte) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<Byte>.bitxorAssign(other: Byte) {
    this.value = this.value xor other
}

public fun Wrapping<Byte>.bitorAssign(other: Byte) {
    this.value = this.value or other
}

public fun Wrapping<Byte>.bitandAssign(other: Byte) {
    this.value = this.value and other
}

public fun Wrapping<Short>.addAssign(other: Short) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<Short>.subAssign(other: Short) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<Short>.mulAssign(other: Short) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<Short>.divAssign(other: Short) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<Short>.remAssign(other: Short) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<Short>.bitxorAssign(other: Short) {
    this.value = this.value xor other
}

public fun Wrapping<Short>.bitorAssign(other: Short) {
    this.value = this.value or other
}

public fun Wrapping<Short>.bitandAssign(other: Short) {
    this.value = this.value and other
}

public fun Wrapping<Long>.addAssign(other: Long) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<Long>.subAssign(other: Long) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<Long>.mulAssign(other: Long) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<Long>.divAssign(other: Long) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<Long>.remAssign(other: Long) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<Long>.bitxorAssign(other: Long) {
    this.value = this.value xor other
}

public fun Wrapping<Long>.bitorAssign(other: Long) {
    this.value = this.value or other
}

public fun Wrapping<Long>.bitandAssign(other: Long) {
    this.value = this.value and other
}

public fun Wrapping<I128>.addAssign(other: I128) {
    this.value = this.value.wrappingAdd(other)
}

public fun Wrapping<I128>.subAssign(other: I128) {
    this.value = this.value.wrappingSub(other)
}

public fun Wrapping<I128>.mulAssign(other: I128) {
    this.value = this.value.wrappingMul(other)
}

public fun Wrapping<I128>.divAssign(other: I128) {
    this.value = this.value.wrappingDiv(other)
}

public fun Wrapping<I128>.remAssign(other: I128) {
    this.value = this.value.wrappingRem(other)
}

public fun Wrapping<I128>.bitxorAssign(other: I128) {
    this.value = this.value xor other
}

public fun Wrapping<I128>.bitorAssign(other: I128) {
    this.value = this.value or other
}

public fun Wrapping<I128>.bitandAssign(other: I128) {
    this.value = this.value and other
}

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN: Wrapping<Int> = Wrapping(0)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX: Wrapping<Int> = Wrapping(Int.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS: UInt = 32u

/**
 * Returns the number of ones in the binary representation of `self`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     check(n.countOnes() == 3)
 * }
 * ```
 */
public fun Wrapping<Int>.countOnes(): UInt = this.value.countOnes()

/**
 * Returns the number of zeros in the binary representation of `self`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public fun Wrapping<Int>.countZeros(): UInt = this.value.countZeros()

/**
 * Returns the number of trailing zeros in the binary representation of `self`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     check(n.trailingZeros() == 3)
 * }
 * ```
 */
public fun Wrapping<Int>.trailingZeros(): UInt = this.value.trailingZeros()

/**
 * Shifts the bits to the left by a specified amount, `n`,
 * wrapping the truncated bits to the end of the resulting
 * integer.
 *
 * Please note this isn't the same operation as the `<<` shifting
 * operator!
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     val n: Wrapping<Long> = Wrapping(0x0123456789ABCDEF)
 *     val m: Wrapping<Long> = Wrapping(-0x76543210FEDCBA99)
 *     check(n.rotateLeft(32) == m)
 * }
 * ```
 */
public fun Wrapping<Int>.rotateLeft(n: UInt): Wrapping<Int> = Wrapping(this.value.rotateLeft(n))

/**
 * Shifts the bits to the right by a specified amount, `n`,
 * wrapping the truncated bits to the beginning of the resulting
 * integer.
 *
 * Please note this isn't the same operation as the `>>` shifting
 * operator!
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     val n: Wrapping<Long> = Wrapping(0x0123456789ABCDEF)
 *     val m: Wrapping<Long> = Wrapping(-0xFEDCBA987654322)
 *     check(n.rotateRight(4) == m)
 * }
 * ```
 */
public fun Wrapping<Int>.rotateRight(n: UInt): Wrapping<Int> = Wrapping(this.value.rotateRight(n))

/**
 * Reverses the byte order of the integer.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     val n: Wrapping<Short> = Wrapping(0x55)
 *     check(n == Wrapping(85))
 *     val m = n.swapBytes()
 *     check(m == Wrapping(0x5500))
 *     check(m == Wrapping(21760))
 * }
 * ```
 */
public fun Wrapping<Int>.swapBytes(): Wrapping<Int> = Wrapping(this.value.swapBytes())

/**
 * Reverses the bit pattern of the integer.
 *
 * # Examples
 *
 * Please note that this example is shared among integer types, which is why `Short`
 * is used.
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * val n = Wrapping(0x55)
 * check(n == Wrapping(85))
 * val m = n.reverseBits()
 * check(m.first.toUShort() == 0xAA00u.toUShort())
 * check(m == Wrapping(-22016))
 * ```
 */
public fun Wrapping<Int>.reverseBits(): Wrapping<Int> = Wrapping(this.value.reverseBits())

/**
 * Converts an integer from big endian to the target's endianness.
 *
 * On big endian this is a no-op. On little endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @file:feature(wrappingIntImpl) import std.num.Wrapping; if cfg(targetEndian = "big") {} else {}
 * ```
 */
public fun Wrapping.Companion.fromBe(x: Wrapping<Int>): Wrapping<Int> =
    Wrapping(
        run {
            val swapVal0 = (x.value)
            ((((swapVal0) shl 24)) or (((swapVal0) and 0x0000FF00) shl 8) or (((swapVal0) ushr 8) and 0x0000FF00) or ((swapVal0) ushr 24))
        },
    )

/**
 * Converts an integer from little endian to the target's endianness.
 *
 * On little endian this is a no-op. On big endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @file:feature(wrappingIntImpl) import std.num.Wrapping; if cfg(targetEndian = "little") {} else {}
 * ```
 */
public fun Wrapping.Companion.fromLe(x: Wrapping<Int>): Wrapping<Int> = Wrapping(x.value)

/**
 * Converts `self` to big endian from the target's endianness.
 *
 * On big endian this is a no-op. On little endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     if (false) {
 *         check(n.toBe() == n)
 *     } else {
 *         check(n.toBe() == n.swapBytes())
 *     }
 * }
 * ```
 */
public fun Wrapping<Int>.toBe(): Wrapping<Int> = Wrapping(this.value.toBe())

/**
 * Converts `self` to little endian from the target's endianness.
 *
 * On little endian this is a no-op. On big endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     if (true) {
 *         check(n.toLe() == n)
 *     } else {
 *         check(n.toLe() == n.swapBytes())
 *     }
 * }
 * ```
 */
public fun Wrapping<Int>.toLe(): Wrapping<Int> = Wrapping(this.value.toLe())

/**
 * Raises self to the power of `exp`, using exponentiation by squaring.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 *
 * Results that are too large are wrapped:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     check(Wrapping(3).pow(5) == Wrapping(-13))
 *     check(Wrapping(3).pow(6) == Wrapping(-39))
 * }
 * ```
 */
public fun Wrapping<Int>.pow(exp: UInt): Wrapping<Int> = Wrapping(this.value.wrappingPow(exp))

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN1: Wrapping<UByte> = Wrapping(UByte.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX1: Wrapping<UByte> = Wrapping(UByte.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS1: UInt = 8u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN2: Wrapping<UShort> = Wrapping(UShort.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX2: Wrapping<UShort> = Wrapping(UShort.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS2: UInt = 16u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN3: Wrapping<UInt> = Wrapping(UInt.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX3: Wrapping<UInt> = Wrapping(UInt.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS3: UInt = 32u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN4: Wrapping<ULong> = Wrapping(ULong.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX4: Wrapping<ULong> = Wrapping(ULong.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS4: UInt = 64u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN5: Wrapping<U128> = Wrapping(U128.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX5: Wrapping<U128> = Wrapping(U128.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS5: UInt = 128u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN6: Wrapping<Int> = Wrapping(Int.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX6: Wrapping<Int> = Wrapping(Int.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS6: UInt = 32u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN7: Wrapping<Byte> = Wrapping(Byte.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX7: Wrapping<Byte> = Wrapping(Byte.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS7: UInt = 8u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN8: Wrapping<Short> = Wrapping(Short.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX8: Wrapping<Short> = Wrapping(Short.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS8: UInt = 16u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN9: Wrapping<Int> = Wrapping(Int.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX9: Wrapping<Int> = Wrapping(Int.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS9: UInt = 32u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN10: Wrapping<Long> = Wrapping(Long.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX10: Wrapping<Long> = Wrapping(Long.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS10: UInt = 64u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MIN11: Wrapping<I128> = Wrapping(I128.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val MAX11: Wrapping<I128> = Wrapping(I128.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public val BITS11: UInt = 128u

/**
 * Returns the number of leading zeros in the binary representation of `self`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     check(n.leadingZeros() == 3)
 * }
 * ```
 */
public fun Wrapping<Int>.leadingZeros(): UInt = this.value.leadingZeros()

/**
 * Computes the absolute value of `self`, wrapping around at
 * the boundary of the type.
 *
 * The only case where such wrapping can occur is when one takes the absolute value of the negative
 * minimal value for the type this is a positive value that is too large to represent in the type. In
 * such a case, this function returns `MIN` itself.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {
 *     check((Wrapping(-128.toByte()).abs().first).toUByte() == 128u.toUByte())
 * }
 * ```
 */
public fun Wrapping<Int>.abs(): Wrapping<Int> = Wrapping(this.value.wrappingAbs())

/**
 * Returns a number representing sign of `self`.
 *
 *  - `0` if the number is zero
 *  - `1` if the number is positive
 *  - `- 1` if the number is negative
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public fun Wrapping<Int>.signum(): Wrapping<Int> = Wrapping(this.value.signum())

/**
 * Returns `true` if `self` is positive and `false` if the number is zero or
 * negative.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public fun Wrapping<Int>.isPositive(): Boolean = this.value.isPositive()

/**
 * Returns `true` if `self` is negative and `false` if the number is zero or
 * positive.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public fun Wrapping<Int>.isNegative(): Boolean = this.value.isNegative()

/**
 * Returns `true` if and only if `self == 2 ^ k` for some `k`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingIntImpl)
 * public fun doctestEntry() {}
 * ```
 */
public fun Wrapping<Int>.isPowerOfTwo(): Boolean = this.value.isPowerOfTwo()

/**
 * Returns the smallest power of two greater than or equal to `self`.
 *
 * When return value overflows (i.e., `self>(1<<(N - 1))` for type
 * `uN`), overflows to `2 ^ N = 0`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.Wrapping
 *
 * @feature(wrappingNextPowerOfTwo)
 * public fun doctestEntry() {}
 * ```
 */
public fun Wrapping<Int>.nextPowerOfTwo(): Wrapping<Int> = Wrapping(this.value.wrappingNextPowerOfTwo())

// ---- Wrapping<Usize> ----
public val MIN_USIZE: Wrapping<Usize>
    get() = Wrapping(Usize.MIN)

public val MAX_USIZE: Wrapping<Usize>
    get() = Wrapping(Usize.MAX)

public val BITS_USIZE: UInt
    get() = Usize.BITS

@JvmName("wrappingUsizeUnaryMinus")
public operator fun Wrapping<Usize>.unaryMinus(): Wrapping<Usize> = Wrapping(this.value.wrappingNeg())

@JvmName("wrappingUsizeNeg")
public fun Wrapping<Usize>.neg(): Wrapping<Usize> = Wrapping(this.value.wrappingNeg())

@JvmName("wrappingUsizePlus")
public operator fun Wrapping<Usize>.plus(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value.wrappingAdd(other.value))

@JvmName("wrappingUsizeAdd")
public fun Wrapping<Usize>.add(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value.wrappingAdd(other.value))

public fun Wrapping<Usize>.addAssign(other: Usize) {
    this.value = this.value.wrappingAdd(other)
}

@JvmName("wrappingUsizeAddAssignWrapped")
public fun Wrapping<Usize>.addAssign(other: Wrapping<Usize>) {
    this.value = this.value.wrappingAdd(other.value)
}

@JvmName("wrappingUsizeMinus")
public operator fun Wrapping<Usize>.minus(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value.wrappingSub(other.value))

@JvmName("wrappingUsizeSub")
public fun Wrapping<Usize>.sub(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value.wrappingSub(other.value))

public fun Wrapping<Usize>.subAssign(other: Usize) {
    this.value = this.value.wrappingSub(other)
}

@JvmName("wrappingUsizeSubAssignWrapped")
public fun Wrapping<Usize>.subAssign(other: Wrapping<Usize>) {
    this.value = this.value.wrappingSub(other.value)
}

@JvmName("wrappingUsizeTimes")
public operator fun Wrapping<Usize>.times(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value.wrappingMul(other.value))

@JvmName("wrappingUsizeMul")
public fun Wrapping<Usize>.mul(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value.wrappingMul(other.value))

public fun Wrapping<Usize>.mulAssign(other: Usize) {
    this.value = this.value.wrappingMul(other)
}

@JvmName("wrappingUsizeMulAssignWrapped")
public fun Wrapping<Usize>.mulAssign(other: Wrapping<Usize>) {
    this.value = this.value.wrappingMul(other.value)
}

@JvmName("wrappingUsizeDiv")
public operator fun Wrapping<Usize>.div(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value.wrappingDiv(other.value))

public fun Wrapping<Usize>.divAssign(other: Usize) {
    this.value = this.value.wrappingDiv(other)
}

@JvmName("wrappingUsizeDivAssignWrapped")
public fun Wrapping<Usize>.divAssign(other: Wrapping<Usize>) {
    this.value = this.value.wrappingDiv(other.value)
}

@JvmName("wrappingUsizeRem")
public operator fun Wrapping<Usize>.rem(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value.wrappingRem(other.value))

public fun Wrapping<Usize>.remAssign(other: Usize) {
    this.value = this.value.wrappingRem(other)
}

@JvmName("wrappingUsizeRemAssignWrapped")
public fun Wrapping<Usize>.remAssign(other: Wrapping<Usize>) {
    this.value = this.value.wrappingRem(other.value)
}

@JvmName("wrappingUsizeNot")
public operator fun Wrapping<Usize>.not(): Wrapping<Usize> = Wrapping(this.value.inv())

@JvmName("wrappingUsizeBitand")
public infix fun Wrapping<Usize>.and(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value and other.value)

@JvmName("wrappingUsizeBitandNamed")
public fun Wrapping<Usize>.bitand(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value and other.value)

public fun Wrapping<Usize>.bitandAssign(other: Usize) {
    this.value = this.value and other
}

@JvmName("wrappingUsizeBitandAssignWrapped")
public fun Wrapping<Usize>.bitandAssign(other: Wrapping<Usize>) {
    this.value = this.value and other.value
}

@JvmName("wrappingUsizeBitor")
public infix fun Wrapping<Usize>.or(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value or other.value)

@JvmName("wrappingUsizeBitorNamed")
public fun Wrapping<Usize>.bitor(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value or other.value)

public fun Wrapping<Usize>.bitorAssign(other: Usize) {
    this.value = this.value or other
}

@JvmName("wrappingUsizeBitorAssignWrapped")
public fun Wrapping<Usize>.bitorAssign(other: Wrapping<Usize>) {
    this.value = this.value or other.value
}

@JvmName("wrappingUsizeBitxor")
public infix fun Wrapping<Usize>.xor(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value xor other.value)

@JvmName("wrappingUsizeBitxorNamed")
public fun Wrapping<Usize>.bitxor(other: Wrapping<Usize>): Wrapping<Usize> = Wrapping(this.value xor other.value)

public fun Wrapping<Usize>.bitxorAssign(other: Usize) {
    this.value = this.value xor other
}

@JvmName("wrappingUsizeBitxorAssignWrapped")
public fun Wrapping<Usize>.bitxorAssign(other: Wrapping<Usize>) {
    this.value = this.value xor other.value
}

@JvmName("wrappingUsizeShl")
public infix fun Wrapping<Usize>.shl(other: UInt): Wrapping<Usize> = Wrapping(this.value.wrappingShl(other))

@JvmName("wrappingUsizeShlInt")
public infix fun Wrapping<Usize>.shl(other: Int): Wrapping<Usize> = Wrapping(this.value.wrappingShl(other.toUInt()))

@JvmName("wrappingUsizeShlAssign")
public fun Wrapping<Usize>.shlAssign(other: UInt) {
    this.value = this.value.wrappingShl(other)
}

@JvmName("wrappingUsizeShr")
public infix fun Wrapping<Usize>.shr(other: UInt): Wrapping<Usize> = Wrapping(this.value.wrappingShr(other))

@JvmName("wrappingUsizeShrInt")
public infix fun Wrapping<Usize>.shr(other: Int): Wrapping<Usize> = Wrapping(this.value.wrappingShr(other.toUInt()))

@JvmName("wrappingUsizeShrAssign")
public fun Wrapping<Usize>.shrAssign(other: UInt) {
    this.value = this.value.wrappingShr(other)
}

@JvmName("wrappingUsizeCountOnes")
public fun Wrapping<Usize>.countOnes(): UInt = this.value.countOnes()

@JvmName("wrappingUsizeCountZeros")
public fun Wrapping<Usize>.countZeros(): UInt = this.value.countZeros()

@JvmName("wrappingUsizeLeadingZeros")
public fun Wrapping<Usize>.leadingZeros(): UInt = this.value.leadingZeros()

@JvmName("wrappingUsizeTrailingZeros")
public fun Wrapping<Usize>.trailingZeros(): UInt = this.value.trailingZeros()

@JvmName("wrappingUsizeLeadingOnes")
public fun Wrapping<Usize>.leadingOnes(): UInt = this.value.leadingOnes()

@JvmName("wrappingUsizeTrailingOnes")
public fun Wrapping<Usize>.trailingOnes(): UInt = this.value.trailingOnes()

@JvmName("wrappingUsizeRotateLeft")
public fun Wrapping<Usize>.rotateLeft(n: UInt): Wrapping<Usize> = Wrapping(this.value.rotateLeft(n))

@JvmName("wrappingUsizeRotateRight")
public fun Wrapping<Usize>.rotateRight(n: UInt): Wrapping<Usize> = Wrapping(this.value.rotateRight(n))

@JvmName("wrappingUsizeSwapBytes")
public fun Wrapping<Usize>.swapBytes(): Wrapping<Usize> = Wrapping(this.value.swapBytes())

@JvmName("wrappingUsizeReverseBits")
public fun Wrapping<Usize>.reverseBits(): Wrapping<Usize> = Wrapping(this.value.reverseBits())

@JvmName("wrappingUsizeToBe")
public fun Wrapping<Usize>.toBe(): Wrapping<Usize> = Wrapping(this.value.toBe())

@JvmName("wrappingUsizeToLe")
public fun Wrapping<Usize>.toLe(): Wrapping<Usize> = Wrapping(this.value.toLe())

@JvmName("wrappingUsizePow")
public fun Wrapping<Usize>.pow(exp: UInt): Wrapping<Usize> = Wrapping(this.value.wrappingPow(exp))

@JvmName("wrappingUsizeIsPowerOfTwo")
public fun Wrapping<Usize>.isPowerOfTwo(): Boolean = this.value.isPowerOfTwo()

@JvmName("wrappingUsizeNextPowerOfTwo")
public fun Wrapping<Usize>.nextPowerOfTwo(): Wrapping<Usize> = Wrapping(this.value.wrappingNextPowerOfTwo())

// ---- Wrapping<Isize> ----
public val MIN_ISIZE: Wrapping<Isize>
    get() = Wrapping(Isize.MIN)

public val MAX_ISIZE: Wrapping<Isize>
    get() = Wrapping(Isize.MAX)

public val BITS_ISIZE: UInt
    get() = Isize.BITS

@JvmName("wrappingIsizeUnaryMinus")
public operator fun Wrapping<Isize>.unaryMinus(): Wrapping<Isize> = Wrapping(this.value.wrappingNeg())

@JvmName("wrappingIsizeNeg")
public fun Wrapping<Isize>.neg(): Wrapping<Isize> = Wrapping(this.value.wrappingNeg())

@JvmName("wrappingIsizePlus")
public operator fun Wrapping<Isize>.plus(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value.wrappingAdd(other.value))

@JvmName("wrappingIsizeAdd")
public fun Wrapping<Isize>.add(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value.wrappingAdd(other.value))

public fun Wrapping<Isize>.addAssign(other: Isize) {
    this.value = this.value.wrappingAdd(other)
}

@JvmName("wrappingIsizeAddAssignWrapped")
public fun Wrapping<Isize>.addAssign(other: Wrapping<Isize>) {
    this.value = this.value.wrappingAdd(other.value)
}

@JvmName("wrappingIsizeMinus")
public operator fun Wrapping<Isize>.minus(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value.wrappingSub(other.value))

@JvmName("wrappingIsizeSub")
public fun Wrapping<Isize>.sub(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value.wrappingSub(other.value))

public fun Wrapping<Isize>.subAssign(other: Isize) {
    this.value = this.value.wrappingSub(other)
}

@JvmName("wrappingIsizeSubAssignWrapped")
public fun Wrapping<Isize>.subAssign(other: Wrapping<Isize>) {
    this.value = this.value.wrappingSub(other.value)
}

@JvmName("wrappingIsizeTimes")
public operator fun Wrapping<Isize>.times(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value.wrappingMul(other.value))

@JvmName("wrappingIsizeMul")
public fun Wrapping<Isize>.mul(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value.wrappingMul(other.value))

public fun Wrapping<Isize>.mulAssign(other: Isize) {
    this.value = this.value.wrappingMul(other)
}

@JvmName("wrappingIsizeMulAssignWrapped")
public fun Wrapping<Isize>.mulAssign(other: Wrapping<Isize>) {
    this.value = this.value.wrappingMul(other.value)
}

@JvmName("wrappingIsizeDiv")
public operator fun Wrapping<Isize>.div(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value.wrappingDiv(other.value))

public fun Wrapping<Isize>.divAssign(other: Isize) {
    this.value = this.value.wrappingDiv(other)
}

@JvmName("wrappingIsizeDivAssignWrapped")
public fun Wrapping<Isize>.divAssign(other: Wrapping<Isize>) {
    this.value = this.value.wrappingDiv(other.value)
}

@JvmName("wrappingIsizeRem")
public operator fun Wrapping<Isize>.rem(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value.wrappingRem(other.value))

public fun Wrapping<Isize>.remAssign(other: Isize) {
    this.value = this.value.wrappingRem(other)
}

@JvmName("wrappingIsizeRemAssignWrapped")
public fun Wrapping<Isize>.remAssign(other: Wrapping<Isize>) {
    this.value = this.value.wrappingRem(other.value)
}

@JvmName("wrappingIsizeNot")
public operator fun Wrapping<Isize>.not(): Wrapping<Isize> = Wrapping(this.value.inv())

@JvmName("wrappingIsizeBitand")
public infix fun Wrapping<Isize>.and(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value and other.value)

@JvmName("wrappingIsizeBitandNamed")
public fun Wrapping<Isize>.bitand(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value and other.value)

public fun Wrapping<Isize>.bitandAssign(other: Isize) {
    this.value = this.value and other
}

@JvmName("wrappingIsizeBitandAssignWrapped")
public fun Wrapping<Isize>.bitandAssign(other: Wrapping<Isize>) {
    this.value = this.value and other.value
}

@JvmName("wrappingIsizeBitor")
public infix fun Wrapping<Isize>.or(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value or other.value)

@JvmName("wrappingIsizeBitorNamed")
public fun Wrapping<Isize>.bitor(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value or other.value)

public fun Wrapping<Isize>.bitorAssign(other: Isize) {
    this.value = this.value or other
}

@JvmName("wrappingIsizeBitorAssignWrapped")
public fun Wrapping<Isize>.bitorAssign(other: Wrapping<Isize>) {
    this.value = this.value or other.value
}

@JvmName("wrappingIsizeBitxor")
public infix fun Wrapping<Isize>.xor(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value xor other.value)

@JvmName("wrappingIsizeBitxorNamed")
public fun Wrapping<Isize>.bitxor(other: Wrapping<Isize>): Wrapping<Isize> = Wrapping(this.value xor other.value)

public fun Wrapping<Isize>.bitxorAssign(other: Isize) {
    this.value = this.value xor other
}

@JvmName("wrappingIsizeBitxorAssignWrapped")
public fun Wrapping<Isize>.bitxorAssign(other: Wrapping<Isize>) {
    this.value = this.value xor other.value
}

@JvmName("wrappingIsizeShl")
public infix fun Wrapping<Isize>.shl(other: UInt): Wrapping<Isize> = Wrapping(this.value.wrappingShl(other))

@JvmName("wrappingIsizeShlInt")
public infix fun Wrapping<Isize>.shl(other: Int): Wrapping<Isize> = Wrapping(this.value.wrappingShl(other.toUInt()))

@JvmName("wrappingIsizeShlAssign")
public fun Wrapping<Isize>.shlAssign(other: UInt) {
    this.value = this.value.wrappingShl(other)
}

@JvmName("wrappingIsizeShr")
public infix fun Wrapping<Isize>.shr(other: UInt): Wrapping<Isize> = Wrapping(this.value.wrappingShr(other))

@JvmName("wrappingIsizeShrInt")
public infix fun Wrapping<Isize>.shr(other: Int): Wrapping<Isize> = Wrapping(this.value.wrappingShr(other.toUInt()))

@JvmName("wrappingIsizeShrAssign")
public fun Wrapping<Isize>.shrAssign(other: UInt) {
    this.value = this.value.wrappingShr(other)
}

@JvmName("wrappingIsizeCountOnes")
public fun Wrapping<Isize>.countOnes(): UInt = this.value.countOnes()

@JvmName("wrappingIsizeCountZeros")
public fun Wrapping<Isize>.countZeros(): UInt = this.value.countZeros()

@JvmName("wrappingIsizeLeadingZeros")
public fun Wrapping<Isize>.leadingZeros(): UInt = this.value.leadingZeros()

@JvmName("wrappingIsizeTrailingZeros")
public fun Wrapping<Isize>.trailingZeros(): UInt = this.value.trailingZeros()

@JvmName("wrappingIsizeLeadingOnes")
public fun Wrapping<Isize>.leadingOnes(): UInt = this.value.leadingOnes()

@JvmName("wrappingIsizeTrailingOnes")
public fun Wrapping<Isize>.trailingOnes(): UInt = this.value.trailingOnes()

@JvmName("wrappingIsizeRotateLeft")
public fun Wrapping<Isize>.rotateLeft(n: UInt): Wrapping<Isize> = Wrapping(this.value.rotateLeft(n))

@JvmName("wrappingIsizeRotateRight")
public fun Wrapping<Isize>.rotateRight(n: UInt): Wrapping<Isize> = Wrapping(this.value.rotateRight(n))

@JvmName("wrappingIsizeSwapBytes")
public fun Wrapping<Isize>.swapBytes(): Wrapping<Isize> = Wrapping(this.value.swapBytes())

@JvmName("wrappingIsizeReverseBits")
public fun Wrapping<Isize>.reverseBits(): Wrapping<Isize> = Wrapping(this.value.reverseBits())

@JvmName("wrappingIsizeToBe")
public fun Wrapping<Isize>.toBe(): Wrapping<Isize> = Wrapping(this.value.toBe())

@JvmName("wrappingIsizeToLe")
public fun Wrapping<Isize>.toLe(): Wrapping<Isize> = Wrapping(this.value.toLe())

@JvmName("wrappingIsizePow")
public fun Wrapping<Isize>.pow(exp: UInt): Wrapping<Isize> = Wrapping(this.value.wrappingPow(exp))

@JvmName("wrappingIsizeAbs")
public fun Wrapping<Isize>.abs(): Wrapping<Isize> = Wrapping(this.value.wrappingAbs())

@JvmName("wrappingIsizeSignum")
public fun Wrapping<Isize>.signum(): Wrapping<Isize> = Wrapping(this.value.signum())

@JvmName("wrappingIsizeIsPositive")
public fun Wrapping<Isize>.isPositive(): Boolean = this.value.isPositive()

@JvmName("wrappingIsizeIsNegative")
public fun Wrapping<Isize>.isNegative(): Boolean = this.value.isNegative()
