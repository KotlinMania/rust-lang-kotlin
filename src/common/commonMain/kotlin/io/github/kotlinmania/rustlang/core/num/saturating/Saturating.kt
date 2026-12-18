// rust-kotlin: manual
// port-lint: source num/saturating.rs
package io.github.kotlinmania.rustlang.core.num.saturating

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
import io.github.kotlinmania.rustlang.core.num.saturatingAbs
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingDiv
import io.github.kotlinmania.rustlang.core.num.saturatingMul
import io.github.kotlinmania.rustlang.core.num.saturatingNeg
import io.github.kotlinmania.rustlang.core.num.saturatingPow
import io.github.kotlinmania.rustlang.core.num.saturatingSub
import io.github.kotlinmania.rustlang.core.num.signum
import io.github.kotlinmania.rustlang.core.num.swapBytes
import io.github.kotlinmania.rustlang.core.num.toBe
import io.github.kotlinmania.rustlang.core.num.toLe
import io.github.kotlinmania.rustlang.core.num.trailingOnes
import io.github.kotlinmania.rustlang.core.num.trailingZeros
import io.github.kotlinmania.rustlang.core.num.wrappingRem
import io.github.kotlinmania.rustlang.core.num.wrappingShl
import io.github.kotlinmania.rustlang.core.num.wrappingShr
import io.github.kotlinmania.rustlang.core.result.Result
import kotlin.experimental.and
import kotlin.experimental.or
import kotlin.experimental.xor
import kotlin.jvm.JvmName

// Definitions of `Saturating<T>`.

/**
 * Provides intentionally-saturating arithmetic on `T`.
 *
 * Operations like `+` on `UInt` values are intended to never overflow,
 * and in some debug configurations overflow is detected and results
 * in a panic. While most arithmetic falls into this category, some
 * code explicitly expects and relies upon saturating arithmetic.
 *
 * Saturating arithmetic can be achieved either through methods like
 * `saturatingAdd`, or through the `Saturating<T>` type, which says that
 * all standard arithmetic operations on the underlying value are
 * intended to have saturating semantics.
 *
 * The underlying value can be retrieved through the `.0` index of the
 * `Saturating` tuple.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * val max = Saturating(UInt.MAX_VALUE)
 * val one = Saturating(1u)
 * check(UInt.MAX_VALUE == (max + one).first)
 * ```
 *
 * # Layout
 *
 * `Saturating<T>` is guaranteed to have the same layout and ABI as `T`.
 */
public open class Saturating<T>(
    public var value: T,
) {
    public var field0: T
        get() = value
        set(v) {
            value = v
        }

    public open fun clone(): Saturating<T> = Saturating(value)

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

public fun Saturating<Int>.add(other: Saturating<Int>): Saturating<Int> = Saturating(this.value.saturatingAdd(other.value))

public fun Saturating<Int>.addAssign(other: Saturating<Int>) {
    this.value = this.value.saturatingAdd(other.value)
}

public fun Saturating<Int>.addAssign(other: Int) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<Int>.sub(other: Saturating<Int>): Saturating<Int> = Saturating(this.value.saturatingSub(other.value))

public fun Saturating<Int>.subAssign(other: Saturating<Int>) {
    this.value = this.value.saturatingSub(other.value)
}

public fun Saturating<Int>.subAssign(other: Int) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<Int>.mul(other: Saturating<Int>): Saturating<Int> = Saturating(this.value.saturatingMul(other.value))

public fun Saturating<Int>.mulAssign(other: Saturating<Int>) {
    this.value = this.value.saturatingMul(other.value)
}

public fun Saturating<Int>.mulAssign(other: Int) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public operator fun Saturating<Int>.div(other: Saturating<Int>): Saturating<Int> = Saturating(this.value.saturatingDiv(other.value))

public fun Saturating<Int>.divAssign(other: Saturating<Int>) {
    this.value = this.value.saturatingDiv(other.value)
}

public fun Saturating<Int>.divAssign(other: Int) {
    this.value = this.value.saturatingDiv(other)
}

public operator fun Saturating<Int>.rem(other: Saturating<Int>): Saturating<Int> = Saturating(this.value.wrappingRem(other.value))

public fun Saturating<Int>.remAssign(other: Saturating<Int>) {
    this.value = this.value.wrappingRem(other.value)
}

public fun Saturating<Int>.remAssign(other: Int) {
    this.value = this.value.wrappingRem(other)
}

public operator fun Saturating<Int>.not(): Saturating<Int> = Saturating(this.value.inv())

public fun Saturating<Int>.bitxor(other: Saturating<Int>): Saturating<Int> = Saturating(this.value xor other.value)

public fun Saturating<Int>.bitxorAssign(other: Saturating<Int>) {
    this.value = this.value xor other.value
}

public fun Saturating<Int>.bitxorAssign(other: Int) {
    this.value = this.value xor other
}

public fun Saturating<Int>.bitor(other: Saturating<Int>): Saturating<Int> = Saturating(this.value or other.value)

public fun Saturating<Int>.bitorAssign(other: Saturating<Int>) {
    this.value = this.value or other.value
}

public fun Saturating<Int>.bitorAssign(other: Int) {
    this.value = this.value or other
}

public fun Saturating<Int>.bitand(other: Saturating<Int>): Saturating<Int> = Saturating(this.value and other.value)

public fun Saturating<Int>.bitandAssign(other: Saturating<Int>) {
    this.value = this.value and other.value
}

public fun Saturating<Int>.bitandAssign(other: Int) {
    this.value = this.value and other
}

public fun Saturating<UByte>.addAssign(other: UByte) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<UByte>.subAssign(other: UByte) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<UByte>.mulAssign(other: UByte) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<UByte>.divAssign(other: UByte) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<UByte>.remAssign(other: UByte) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<UByte>.bitxorAssign(other: UByte) {
    this.value = this.value xor other
}

public fun Saturating<UByte>.bitorAssign(other: UByte) {
    this.value = this.value or other
}

public fun Saturating<UByte>.bitandAssign(other: UByte) {
    this.value = this.value and other
}

public fun Saturating<UShort>.addAssign(other: UShort) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<UShort>.subAssign(other: UShort) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<UShort>.mulAssign(other: UShort) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<UShort>.divAssign(other: UShort) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<UShort>.remAssign(other: UShort) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<UShort>.bitxorAssign(other: UShort) {
    this.value = this.value xor other
}

public fun Saturating<UShort>.bitorAssign(other: UShort) {
    this.value = this.value or other
}

public fun Saturating<UShort>.bitandAssign(other: UShort) {
    this.value = this.value and other
}

public fun Saturating<UInt>.addAssign(other: UInt) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<UInt>.subAssign(other: UInt) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<UInt>.mulAssign(other: UInt) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<UInt>.divAssign(other: UInt) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<UInt>.remAssign(other: UInt) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<UInt>.bitxorAssign(other: UInt) {
    this.value = this.value xor other
}

public fun Saturating<UInt>.bitorAssign(other: UInt) {
    this.value = this.value or other
}

public fun Saturating<UInt>.bitandAssign(other: UInt) {
    this.value = this.value and other
}

public fun Saturating<ULong>.addAssign(other: ULong) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<ULong>.subAssign(other: ULong) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<ULong>.mulAssign(other: ULong) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<ULong>.divAssign(other: ULong) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<ULong>.remAssign(other: ULong) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<ULong>.bitxorAssign(other: ULong) {
    this.value = this.value xor other
}

public fun Saturating<ULong>.bitorAssign(other: ULong) {
    this.value = this.value or other
}

public fun Saturating<ULong>.bitandAssign(other: ULong) {
    this.value = this.value and other
}

public fun Saturating<U128>.addAssign(other: U128) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<U128>.subAssign(other: U128) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<U128>.mulAssign(other: U128) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<U128>.divAssign(other: U128) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<U128>.remAssign(other: U128) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<U128>.bitxorAssign(other: U128) {
    this.value = this.value xor other
}

public fun Saturating<U128>.bitorAssign(other: U128) {
    this.value = this.value or other
}

public fun Saturating<U128>.bitandAssign(other: U128) {
    this.value = this.value and other
}

public fun Saturating<Int>.addAssignInt(other: Int) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<Int>.subAssignInt(other: Int) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<Int>.mulAssignInt(other: Int) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<Int>.divAssignInt(other: Int) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<Int>.remAssignInt(other: Int) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<Int>.bitxorAssignInt(other: Int) {
    this.value = this.value xor other
}

public fun Saturating<Int>.bitorAssignInt(other: Int) {
    this.value = this.value or other
}

public fun Saturating<Int>.bitandAssignInt(other: Int) {
    this.value = this.value and other
}

public fun Saturating<Byte>.addAssign(other: Byte) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<Byte>.subAssign(other: Byte) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<Byte>.mulAssign(other: Byte) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<Byte>.divAssign(other: Byte) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<Byte>.remAssign(other: Byte) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<Byte>.bitxorAssign(other: Byte) {
    this.value = this.value xor other
}

public fun Saturating<Byte>.bitorAssign(other: Byte) {
    this.value = this.value or other
}

public fun Saturating<Byte>.bitandAssign(other: Byte) {
    this.value = this.value and other
}

public fun Saturating<Short>.addAssign(other: Short) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<Short>.subAssign(other: Short) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<Short>.mulAssign(other: Short) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<Short>.divAssign(other: Short) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<Short>.remAssign(other: Short) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<Short>.bitxorAssign(other: Short) {
    this.value = this.value xor other
}

public fun Saturating<Short>.bitorAssign(other: Short) {
    this.value = this.value or other
}

public fun Saturating<Short>.bitandAssign(other: Short) {
    this.value = this.value and other
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<Long>.addAssign(other: Long) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<Long>.subAssign(other: Long) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<Long>.mulAssign(other: Long) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<Long>.divAssign(other: Long) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<Long>.remAssign(other: Long) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<Long>.bitxorAssign(other: Long) {
    this.value = this.value xor other
}

public fun Saturating<Long>.bitorAssign(other: Long) {
    this.value = this.value or other
}

public fun Saturating<Long>.bitandAssign(other: Long) {
    this.value = this.value and other
}

public fun Saturating<I128>.addAssign(other: I128) {
    this.value = this.value.saturatingAdd(other)
}

public fun Saturating<I128>.subAssign(other: I128) {
    this.value = this.value.saturatingSub(other)
}

public fun Saturating<I128>.mulAssign(other: I128) {
    this.value = this.value.saturatingMul(other)
}

/**
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */

public fun Saturating<I128>.divAssign(other: I128) {
    this.value = this.value.saturatingDiv(other)
}

public fun Saturating<I128>.remAssign(other: I128) {
    this.value = this.value.wrappingRem(other)
}

public fun Saturating<I128>.bitxorAssign(other: I128) {
    this.value = this.value xor other
}

public fun Saturating<I128>.bitorAssign(other: I128) {
    this.value = this.value or other
}

public fun Saturating<I128>.bitandAssign(other: I128) {
    this.value = this.value and other
}

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN: Saturating<Int> = Saturating(0)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX: Saturating<Int> = Saturating(Int.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS: UInt = 32u

/**
 * Returns the number of ones in the binary representation of `self`.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * check(n.countOnes() == 3)
 * ```
 */
public fun Saturating<Int>.countOnes(): UInt = this.value.countOnes()

/**
 * Returns the number of zeros in the binary representation of `self`.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public fun Saturating<Int>.countZeros(): UInt = this.value.countZeros()

/**
 * Returns the number of trailing zeros in the binary representation of `self`.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * check(n.trailingZeros() == 3)
 * ```
 */
public fun Saturating<Int>.trailingZeros(): UInt = this.value.trailingZeros()

/**
 * Shifts the bits to the left by a specified amount, `n`,
 * saturating the truncated bits to the end of the resulting
 * integer.
 *
 * Please note this isn't the same operation as the `<<` shifting
 * operator!
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * val n: Saturating<Long> = Saturating(0x0123456789ABCDEF)
 * val m: Saturating<Long> = Saturating(-0x76543210FEDCBA99)
 * check(n.rotateLeft(32) == m)
 * ```
 */
public fun Saturating<Int>.rotateLeft(n: UInt): Saturating<Int> = Saturating(this.value.rotateLeft(n))

/**
 * Shifts the bits to the right by a specified amount, `n`,
 * saturating the truncated bits to the beginning of the resulting
 * integer.
 *
 * Please note this isn't the same operation as the `>>` shifting
 * operator!
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * val n: Saturating<Long> = Saturating(0x0123456789ABCDEF)
 * val m: Saturating<Long> = Saturating(-0xFEDCBA987654322)
 * check(n.rotateRight(4) == m)
 * ```
 */
public fun Saturating<Int>.rotateRight(n: UInt): Saturating<Int> = Saturating(this.value.rotateRight(n))

/**
 * Reverses the byte order of the integer.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * val n: Saturating<Short> = Saturating(0x55)
 * check(n == Saturating(85))
 * val m = n.swapBytes()
 * check(m == Saturating(0x5500))
 * check(m == Saturating(21760))
 * ```
 */
public fun Saturating<Int>.swapBytes(): Saturating<Int> = Saturating(this.value.swapBytes())

/**
 * Reverses the bit pattern of the integer.
 *
 * # Examples
 *
 * Please note that this example is shared among integer types, which is why `Short`
 * is used.
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * val n = Saturating(0x55)
 * check(n == Saturating(85))
 * val m = n.reverseBits()
 * check(m.first.toUShort() == 0xAA00u.toUShort())
 * check(m == Saturating(-22016))
 * ```
 */
public fun Saturating<Int>.reverseBits(): Saturating<Int> = Saturating(this.value.reverseBits())

/**
 * Converts an integer from big endian to the target's endianness.
 *
 * On big endian this is a no-op. On little endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating; if cfg(targetEndian = "big") {} else {}
 * ```
 */
public fun Saturating.Companion.fromBe(x: Saturating<Int>): Saturating<Int> =
    Saturating(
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
 * ```kotlin
 * import std.num.Saturating; if cfg(targetEndian = "little") {} else {}
 * ```
 */
public fun Saturating.Companion.fromLe(x: Saturating<Int>): Saturating<Int> = Saturating(x.value)

/**
 * Converts `self` to big endian from the target's endianness.
 *
 * On big endian this is a no-op. On little endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * if (false) {
 *     check(n.toBe() == n)
 * } else {
 *     check(n.toBe() == n.swapBytes())
 * }
 * ```
 */
public fun Saturating<Int>.toBe(): Saturating<Int> = Saturating(this.value.toBe())

/**
 * Converts `self` to little endian from the target's endianness.
 *
 * On little endian this is a no-op. On big endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * if (true) {
 *     check(n.toLe() == n)
 * } else {
 *     check(n.toLe() == n.swapBytes())
 * }
 * ```
 */
public fun Saturating<Int>.toLe(): Saturating<Int> = Saturating(this.value.toLe())

/**
 * Raises self to the power of `exp`, using exponentiation by squaring.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 *
 * Results that are too large are saturated:
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * check(Saturating(3).pow(5) == Saturating(127))
 * check(Saturating(3).pow(6) == Saturating(127))
 * ```
 */
public fun Saturating<Int>.pow(exp: UInt): Saturating<Int> = Saturating(this.value.saturatingPow(exp))

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN1: Saturating<UByte> = Saturating(UByte.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX1: Saturating<UByte> = Saturating(UByte.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS1: UInt = 8u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN2: Saturating<UShort> = Saturating(UShort.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX2: Saturating<UShort> = Saturating(UShort.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS2: UInt = 16u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN3: Saturating<UInt> = Saturating(UInt.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX3: Saturating<UInt> = Saturating(UInt.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS3: UInt = 32u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN4: Saturating<ULong> = Saturating(ULong.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX4: Saturating<ULong> = Saturating(ULong.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS4: UInt = 64u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN5: Saturating<U128> = Saturating(U128.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX5: Saturating<U128> = Saturating(U128.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS5: UInt = 128u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN6: Saturating<Int> = Saturating(Int.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX6: Saturating<Int> = Saturating(Int.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS6: UInt = 32u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN7: Saturating<Byte> = Saturating(Byte.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX7: Saturating<Byte> = Saturating(Byte.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS7: UInt = 8u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN8: Saturating<Short> = Saturating(Short.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX8: Saturating<Short> = Saturating(Short.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS8: UInt = 16u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN9: Saturating<Int> = Saturating(Int.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX9: Saturating<Int> = Saturating(Int.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS9: UInt = 32u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN10: Saturating<Long> = Saturating(Long.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX10: Saturating<Long> = Saturating(Long.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS10: UInt = 64u

/**
 * Returns the smallest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MIN11: Saturating<I128> = Saturating(I128.MIN_VALUE)

/**
 * Returns the largest value that can be represented by this integer type.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val MAX11: Saturating<I128> = Saturating(I128.MAX_VALUE)

/**
 * Returns the size of this integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public val BITS11: UInt = 128u

/**
 * Returns the number of leading zeros in the binary representation of `self`.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating
 *
 * check(n.leadingZeros() == 3)
 * ```
 */
public fun Saturating<Int>.leadingZeros(): UInt = this.value.leadingZeros()

/**
 * Saturating absolute value. Computes `self.abs()`, returning `MAX` if `self == MIN`
 * instead of overflowing.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public fun Saturating<Int>.abs(): Saturating<Int> = Saturating(this.value.saturatingAbs())

/**
 * Returns a number representing sign of `self`.
 *
 *  - `0` if the number is zero
 *  - `1` if the number is positive
 *  - `- 1` if the number is negative
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public fun Saturating<Int>.signum(): Saturating<Int> = Saturating(this.value.signum())

/**
 * Returns `true` if `self` is positive and `false` if the number is zero or
 * negative.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public fun Saturating<Int>.isPositive(): Boolean = this.value.isPositive()

/**
 * Returns `true` if `self` is negative and `false` if the number is zero or
 * positive.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public fun Saturating<Int>.isNegative(): Boolean = this.value.isNegative()

public fun Saturating<Int>.neg(): Saturating<Int> = Saturating(this.value.saturatingNeg())

/**
 * Returns `true` if and only if `self == 2 ^ k` for some `k`.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.Saturating;
 * ```
 */
public fun Saturating<Int>.isPowerOfTwo(): Boolean = this.value.isPowerOfTwo()

// ---- Saturating<Usize> ----
public val MIN_USIZE: Saturating<Usize>
    get() = Saturating(Usize.MIN)

public val MAX_USIZE: Saturating<Usize>
    get() = Saturating(Usize.MAX)

public val BITS_USIZE: UInt
    get() = Usize.BITS

@JvmName("saturatingUsizePlus")
public operator fun Saturating<Usize>.plus(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value.saturatingAdd(other.value))

@JvmName("saturatingUsizeAdd")
public fun Saturating<Usize>.add(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value.saturatingAdd(other.value))

public fun Saturating<Usize>.addAssign(other: Usize) {
    this.value = this.value.saturatingAdd(other)
}

@JvmName("saturatingUsizeAddAssignSaturated")
public fun Saturating<Usize>.addAssign(other: Saturating<Usize>) {
    this.value = this.value.saturatingAdd(other.value)
}

@JvmName("saturatingUsizeMinus")
public operator fun Saturating<Usize>.minus(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value.saturatingSub(other.value))

@JvmName("saturatingUsizeSub")
public fun Saturating<Usize>.sub(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value.saturatingSub(other.value))

public fun Saturating<Usize>.subAssign(other: Usize) {
    this.value = this.value.saturatingSub(other)
}

@JvmName("saturatingUsizeSubAssignSaturated")
public fun Saturating<Usize>.subAssign(other: Saturating<Usize>) {
    this.value = this.value.saturatingSub(other.value)
}

@JvmName("saturatingUsizeTimes")
public operator fun Saturating<Usize>.times(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value.saturatingMul(other.value))

@JvmName("saturatingUsizeMul")
public fun Saturating<Usize>.mul(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value.saturatingMul(other.value))

public fun Saturating<Usize>.mulAssign(other: Usize) {
    this.value = this.value.saturatingMul(other)
}

@JvmName("saturatingUsizeMulAssignSaturated")
public fun Saturating<Usize>.mulAssign(other: Saturating<Usize>) {
    this.value = this.value.saturatingMul(other.value)
}

@JvmName("saturatingUsizeDiv")
public operator fun Saturating<Usize>.div(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value.saturatingDiv(other.value))

public fun Saturating<Usize>.divAssign(other: Usize) {
    this.value = this.value.saturatingDiv(other)
}

@JvmName("saturatingUsizeDivAssignSaturated")
public fun Saturating<Usize>.divAssign(other: Saturating<Usize>) {
    this.value = this.value.saturatingDiv(other.value)
}

@JvmName("saturatingUsizeRem")
public operator fun Saturating<Usize>.rem(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value.wrappingRem(other.value))

public fun Saturating<Usize>.remAssign(other: Usize) {
    this.value = this.value.wrappingRem(other)
}

@JvmName("saturatingUsizeRemAssignSaturated")
public fun Saturating<Usize>.remAssign(other: Saturating<Usize>) {
    this.value = this.value.wrappingRem(other.value)
}

@JvmName("saturatingUsizeNot")
public operator fun Saturating<Usize>.not(): Saturating<Usize> = Saturating(this.value.inv())

@JvmName("saturatingUsizeBitand")
public infix fun Saturating<Usize>.and(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value and other.value)

@JvmName("saturatingUsizeBitandNamed")
public fun Saturating<Usize>.bitand(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value and other.value)

public fun Saturating<Usize>.bitandAssign(other: Usize) {
    this.value = this.value and other
}

@JvmName("saturatingUsizeBitandAssignSaturated")
public fun Saturating<Usize>.bitandAssign(other: Saturating<Usize>) {
    this.value = this.value and other.value
}

@JvmName("saturatingUsizeBitor")
public infix fun Saturating<Usize>.or(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value or other.value)

@JvmName("saturatingUsizeBitorNamed")
public fun Saturating<Usize>.bitor(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value or other.value)

public fun Saturating<Usize>.bitorAssign(other: Usize) {
    this.value = this.value or other
}

@JvmName("saturatingUsizeBitorAssignSaturated")
public fun Saturating<Usize>.bitorAssign(other: Saturating<Usize>) {
    this.value = this.value or other.value
}

@JvmName("saturatingUsizeBitxor")
public infix fun Saturating<Usize>.xor(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value xor other.value)

@JvmName("saturatingUsizeBitxorNamed")
public fun Saturating<Usize>.bitxor(other: Saturating<Usize>): Saturating<Usize> = Saturating(this.value xor other.value)

public fun Saturating<Usize>.bitxorAssign(other: Usize) {
    this.value = this.value xor other
}

@JvmName("saturatingUsizeBitxorAssignSaturated")
public fun Saturating<Usize>.bitxorAssign(other: Saturating<Usize>) {
    this.value = this.value xor other.value
}

@JvmName("saturatingUsizeShl")
public infix fun Saturating<Usize>.shl(other: UInt): Saturating<Usize> = Saturating(this.value.wrappingShl(other))

@JvmName("saturatingUsizeShlInt")
public infix fun Saturating<Usize>.shl(other: Int): Saturating<Usize> = Saturating(this.value.wrappingShl(other.toUInt()))

@JvmName("saturatingUsizeShlAssign")
public fun Saturating<Usize>.shlAssign(other: UInt) {
    this.value = this.value.wrappingShl(other)
}

@JvmName("saturatingUsizeShr")
public infix fun Saturating<Usize>.shr(other: UInt): Saturating<Usize> = Saturating(this.value.wrappingShr(other))

@JvmName("saturatingUsizeShrInt")
public infix fun Saturating<Usize>.shr(other: Int): Saturating<Usize> = Saturating(this.value.wrappingShr(other.toUInt()))

@JvmName("saturatingUsizeShrAssign")
public fun Saturating<Usize>.shrAssign(other: UInt) {
    this.value = this.value.wrappingShr(other)
}

@JvmName("saturatingUsizeCountOnes")
public fun Saturating<Usize>.countOnes(): UInt = this.value.countOnes()

@JvmName("saturatingUsizeCountZeros")
public fun Saturating<Usize>.countZeros(): UInt = this.value.countZeros()

@JvmName("saturatingUsizeLeadingZeros")
public fun Saturating<Usize>.leadingZeros(): UInt = this.value.leadingZeros()

@JvmName("saturatingUsizeTrailingZeros")
public fun Saturating<Usize>.trailingZeros(): UInt = this.value.trailingZeros()

@JvmName("saturatingUsizeLeadingOnes")
public fun Saturating<Usize>.leadingOnes(): UInt = this.value.leadingOnes()

@JvmName("saturatingUsizeTrailingOnes")
public fun Saturating<Usize>.trailingOnes(): UInt = this.value.trailingOnes()

@JvmName("saturatingUsizeRotateLeft")
public fun Saturating<Usize>.rotateLeft(n: UInt): Saturating<Usize> = Saturating(this.value.rotateLeft(n))

@JvmName("saturatingUsizeRotateRight")
public fun Saturating<Usize>.rotateRight(n: UInt): Saturating<Usize> = Saturating(this.value.rotateRight(n))

@JvmName("saturatingUsizeSwapBytes")
public fun Saturating<Usize>.swapBytes(): Saturating<Usize> = Saturating(this.value.swapBytes())

@JvmName("saturatingUsizeReverseBits")
public fun Saturating<Usize>.reverseBits(): Saturating<Usize> = Saturating(this.value.reverseBits())

@JvmName("saturatingUsizeToBe")
public fun Saturating<Usize>.toBe(): Saturating<Usize> = Saturating(this.value.toBe())

@JvmName("saturatingUsizeToLe")
public fun Saturating<Usize>.toLe(): Saturating<Usize> = Saturating(this.value.toLe())

@JvmName("saturatingUsizePow")
public fun Saturating<Usize>.pow(exp: UInt): Saturating<Usize> = Saturating(this.value.saturatingPow(exp))

@JvmName("saturatingUsizeIsPowerOfTwo")
public fun Saturating<Usize>.isPowerOfTwo(): Boolean = this.value.isPowerOfTwo()

// ---- Saturating<Isize> ----
public val MIN_ISIZE: Saturating<Isize>
    get() = Saturating(Isize.MIN)

public val MAX_ISIZE: Saturating<Isize>
    get() = Saturating(Isize.MAX)

public val BITS_ISIZE: UInt
    get() = Isize.BITS

@JvmName("saturatingIsizeUnaryMinus")
public operator fun Saturating<Isize>.unaryMinus(): Saturating<Isize> = Saturating(this.value.saturatingNeg())

@JvmName("saturatingIsizeNeg")
public fun Saturating<Isize>.neg(): Saturating<Isize> = Saturating(this.value.saturatingNeg())

@JvmName("saturatingIsizePlus")
public operator fun Saturating<Isize>.plus(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value.saturatingAdd(other.value))

@JvmName("saturatingIsizeAdd")
public fun Saturating<Isize>.add(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value.saturatingAdd(other.value))

public fun Saturating<Isize>.addAssign(other: Isize) {
    this.value = this.value.saturatingAdd(other)
}

@JvmName("saturatingIsizeAddAssignSaturated")
public fun Saturating<Isize>.addAssign(other: Saturating<Isize>) {
    this.value = this.value.saturatingAdd(other.value)
}

@JvmName("saturatingIsizeMinus")
public operator fun Saturating<Isize>.minus(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value.saturatingSub(other.value))

@JvmName("saturatingIsizeSub")
public fun Saturating<Isize>.sub(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value.saturatingSub(other.value))

public fun Saturating<Isize>.subAssign(other: Isize) {
    this.value = this.value.saturatingSub(other)
}

@JvmName("saturatingIsizeSubAssignSaturated")
public fun Saturating<Isize>.subAssign(other: Saturating<Isize>) {
    this.value = this.value.saturatingSub(other.value)
}

@JvmName("saturatingIsizeTimes")
public operator fun Saturating<Isize>.times(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value.saturatingMul(other.value))

@JvmName("saturatingIsizeMul")
public fun Saturating<Isize>.mul(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value.saturatingMul(other.value))

public fun Saturating<Isize>.mulAssign(other: Isize) {
    this.value = this.value.saturatingMul(other)
}

@JvmName("saturatingIsizeMulAssignSaturated")
public fun Saturating<Isize>.mulAssign(other: Saturating<Isize>) {
    this.value = this.value.saturatingMul(other.value)
}

@JvmName("saturatingIsizeDiv")
public operator fun Saturating<Isize>.div(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value.saturatingDiv(other.value))

public fun Saturating<Isize>.divAssign(other: Isize) {
    this.value = this.value.saturatingDiv(other)
}

@JvmName("saturatingIsizeDivAssignSaturated")
public fun Saturating<Isize>.divAssign(other: Saturating<Isize>) {
    this.value = this.value.saturatingDiv(other.value)
}

@JvmName("saturatingIsizeRem")
public operator fun Saturating<Isize>.rem(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value.wrappingRem(other.value))

public fun Saturating<Isize>.remAssign(other: Isize) {
    this.value = this.value.wrappingRem(other)
}

@JvmName("saturatingIsizeRemAssignSaturated")
public fun Saturating<Isize>.remAssign(other: Saturating<Isize>) {
    this.value = this.value.wrappingRem(other.value)
}

@JvmName("saturatingIsizeNot")
public operator fun Saturating<Isize>.not(): Saturating<Isize> = Saturating(this.value.inv())

@JvmName("saturatingIsizeBitand")
public infix fun Saturating<Isize>.and(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value and other.value)

@JvmName("saturatingIsizeBitandNamed")
public fun Saturating<Isize>.bitand(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value and other.value)

public fun Saturating<Isize>.bitandAssign(other: Isize) {
    this.value = this.value and other
}

@JvmName("saturatingIsizeBitandAssignSaturated")
public fun Saturating<Isize>.bitandAssign(other: Saturating<Isize>) {
    this.value = this.value and other.value
}

@JvmName("saturatingIsizeBitor")
public infix fun Saturating<Isize>.or(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value or other.value)

@JvmName("saturatingIsizeBitorNamed")
public fun Saturating<Isize>.bitor(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value or other.value)

public fun Saturating<Isize>.bitorAssign(other: Isize) {
    this.value = this.value or other
}

@JvmName("saturatingIsizeBitorAssignSaturated")
public fun Saturating<Isize>.bitorAssign(other: Saturating<Isize>) {
    this.value = this.value or other.value
}

@JvmName("saturatingIsizeBitxor")
public infix fun Saturating<Isize>.xor(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value xor other.value)

@JvmName("saturatingIsizeBitxorNamed")
public fun Saturating<Isize>.bitxor(other: Saturating<Isize>): Saturating<Isize> = Saturating(this.value xor other.value)

public fun Saturating<Isize>.bitxorAssign(other: Isize) {
    this.value = this.value xor other
}

@JvmName("saturatingIsizeBitxorAssignSaturated")
public fun Saturating<Isize>.bitxorAssign(other: Saturating<Isize>) {
    this.value = this.value xor other.value
}

@JvmName("saturatingIsizeShl")
public infix fun Saturating<Isize>.shl(other: UInt): Saturating<Isize> = Saturating(this.value.wrappingShl(other))

@JvmName("saturatingIsizeShlInt")
public infix fun Saturating<Isize>.shl(other: Int): Saturating<Isize> = Saturating(this.value.wrappingShl(other.toUInt()))

@JvmName("saturatingIsizeShlAssign")
public fun Saturating<Isize>.shlAssign(other: UInt) {
    this.value = this.value.wrappingShl(other)
}

@JvmName("saturatingIsizeShr")
public infix fun Saturating<Isize>.shr(other: UInt): Saturating<Isize> = Saturating(this.value.wrappingShr(other))

@JvmName("saturatingIsizeShrInt")
public infix fun Saturating<Isize>.shr(other: Int): Saturating<Isize> = Saturating(this.value.wrappingShr(other.toUInt()))

@JvmName("saturatingIsizeShrAssign")
public fun Saturating<Isize>.shrAssign(other: UInt) {
    this.value = this.value.wrappingShr(other)
}

@JvmName("saturatingIsizeCountOnes")
public fun Saturating<Isize>.countOnes(): UInt = this.value.countOnes()

@JvmName("saturatingIsizeCountZeros")
public fun Saturating<Isize>.countZeros(): UInt = this.value.countZeros()

@JvmName("saturatingIsizeLeadingZeros")
public fun Saturating<Isize>.leadingZeros(): UInt = this.value.leadingZeros()

@JvmName("saturatingIsizeTrailingZeros")
public fun Saturating<Isize>.trailingZeros(): UInt = this.value.trailingZeros()

@JvmName("saturatingIsizeLeadingOnes")
public fun Saturating<Isize>.leadingOnes(): UInt = this.value.leadingOnes()

@JvmName("saturatingIsizeTrailingOnes")
public fun Saturating<Isize>.trailingOnes(): UInt = this.value.trailingOnes()

@JvmName("saturatingIsizeRotateLeft")
public fun Saturating<Isize>.rotateLeft(n: UInt): Saturating<Isize> = Saturating(this.value.rotateLeft(n))

@JvmName("saturatingIsizeRotateRight")
public fun Saturating<Isize>.rotateRight(n: UInt): Saturating<Isize> = Saturating(this.value.rotateRight(n))

@JvmName("saturatingIsizeSwapBytes")
public fun Saturating<Isize>.swapBytes(): Saturating<Isize> = Saturating(this.value.swapBytes())

@JvmName("saturatingIsizeReverseBits")
public fun Saturating<Isize>.reverseBits(): Saturating<Isize> = Saturating(this.value.reverseBits())

@JvmName("saturatingIsizeToBe")
public fun Saturating<Isize>.toBe(): Saturating<Isize> = Saturating(this.value.toBe())

@JvmName("saturatingIsizeToLe")
public fun Saturating<Isize>.toLe(): Saturating<Isize> = Saturating(this.value.toLe())

@JvmName("saturatingIsizePow")
public fun Saturating<Isize>.pow(exp: UInt): Saturating<Isize> = Saturating(this.value.saturatingPow(exp))

@JvmName("saturatingIsizeAbs")
public fun Saturating<Isize>.abs(): Saturating<Isize> = Saturating(this.value.saturatingAbs())

@JvmName("saturatingIsizeSignum")
public fun Saturating<Isize>.signum(): Saturating<Isize> = Saturating(this.value.signum())

@JvmName("saturatingIsizeIsPositive")
public fun Saturating<Isize>.isPositive(): Boolean = this.value.isPositive()

@JvmName("saturatingIsizeIsNegative")
public fun Saturating<Isize>.isNegative(): Boolean = this.value.isNegative()
