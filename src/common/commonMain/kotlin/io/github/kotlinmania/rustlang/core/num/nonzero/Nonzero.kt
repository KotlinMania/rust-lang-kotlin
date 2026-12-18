// rust-kotlin: manual
// port-lint: source num/nonzero.rs
package io.github.kotlinmania.rustlang.core.num.nonzero

import io.github.kotlinmania.rustlang.core.I128
import io.github.kotlinmania.rustlang.core.Isize
import io.github.kotlinmania.rustlang.core.U128
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.TrivialClone
import io.github.kotlinmania.rustlang.core.clone.UseCloned
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.intrinsics.kmCtlzU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmCtpopU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmCttzU8
import io.github.kotlinmania.rustlang.core.marker.Freeze
import io.github.kotlinmania.rustlang.core.marker.StructuralPartialEq
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.kmCompareValues
import io.github.kotlinmania.rustlang.core.num.abs
import io.github.kotlinmania.rustlang.core.num.castSigned
import io.github.kotlinmania.rustlang.core.num.castUnsigned
import io.github.kotlinmania.rustlang.core.num.checkedAbs
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedMul
import io.github.kotlinmania.rustlang.core.num.checkedNeg
import io.github.kotlinmania.rustlang.core.num.checkedNextPowerOfTwo
import io.github.kotlinmania.rustlang.core.num.checkedPow
import io.github.kotlinmania.rustlang.core.num.clampMagnitude
import io.github.kotlinmania.rustlang.core.num.countOnes
import io.github.kotlinmania.rustlang.core.num.error.IntErrorKind
import io.github.kotlinmania.rustlang.core.num.error.ParseIntError
import io.github.kotlinmania.rustlang.core.num.error.TryFromIntError
import io.github.kotlinmania.rustlang.core.num.ilog10
import io.github.kotlinmania.rustlang.core.num.isNegative
import io.github.kotlinmania.rustlang.core.num.isPositive
import io.github.kotlinmania.rustlang.core.num.isqrt
import io.github.kotlinmania.rustlang.core.num.midpoint
import io.github.kotlinmania.rustlang.core.num.neg
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroCharInner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroI128Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroI16Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroI32Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroI64Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroI8Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroIsizeInner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU128Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU16Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU32Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU64Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU8Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.overflowingAbs
import io.github.kotlinmania.rustlang.core.num.overflowingNeg
import io.github.kotlinmania.rustlang.core.num.reverseBits
import io.github.kotlinmania.rustlang.core.num.rotateLeft
import io.github.kotlinmania.rustlang.core.num.rotateRight
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixByte
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixI128
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixIsize
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixLong
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixShort
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixU128
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixUByte
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixUInt
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixULong
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixUShort
import io.github.kotlinmania.rustlang.core.num.rustFromStrRadixUsize
import io.github.kotlinmania.rustlang.core.num.saturatingAbs
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingMul
import io.github.kotlinmania.rustlang.core.num.saturatingPow
import io.github.kotlinmania.rustlang.core.num.strictAdd
import io.github.kotlinmania.rustlang.core.num.strictMul
import io.github.kotlinmania.rustlang.core.num.strictNeg
import io.github.kotlinmania.rustlang.core.num.strictPow
import io.github.kotlinmania.rustlang.core.num.uncheckedAdd
import io.github.kotlinmania.rustlang.core.num.uncheckedMul
import io.github.kotlinmania.rustlang.core.num.unsignedAbs
import io.github.kotlinmania.rustlang.core.num.wrappingAbs
import io.github.kotlinmania.rustlang.core.num.wrappingNeg
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.result.Result
import kotlin.jvm.JvmName

private fun isZeroPrimitive(v: Any?): Boolean =
    when (v) {
        is Byte -> v == 0.toByte()
        is UByte -> v == 0u.toUByte()
        is Short -> v == 0.toShort()
        is UShort -> v == 0u.toUShort()
        is Int -> v == 0
        is UInt -> v == 0u
        is Long -> v == 0L
        is ULong -> v == 0uL
        is Usize -> v == Usize.ZERO
        is Isize -> v == Isize.ZERO
        is Char -> v == '\u0000'
        is U128 -> v == U128.ZERO
        is I128 -> v == I128.ZERO
        else -> false
    }

@PublishedApi
internal fun bitwiseOrPrimitive(a: Any?, b: Any?): Any? =
    when {
        a is Byte && b is Byte -> (a.toInt() or b.toInt()).toByte()
        a is UByte && b is UByte -> a or b
        a is Short && b is Short -> (a.toInt() or b.toInt()).toShort()
        a is UShort && b is UShort -> a or b
        a is Int && b is Int -> a or b
        a is UInt && b is UInt -> a or b
        a is Long && b is Long -> a or b
        a is ULong && b is ULong -> a or b
        a is Usize && b is Usize -> a or b
        a is Isize && b is Isize -> a or b
        a is U128 && b is U128 -> a or b
        a is I128 && b is I128 -> a or b
        else -> error("Unsupported bitwise OR operand types")
    }

private fun <T, NonZeroInner> parseNonZeroResult(
    parsed: Result<T, ParseIntError>,
): Result<NonZero<T, NonZeroInner>, ParseIntError> =
    when (parsed) {
        is Result.Err -> Result.Err<NonZero<T, NonZeroInner>, ParseIntError>(parsed.errValue())
        is Result.Ok -> {
            val nz = NonZero.new<NonZeroInner, T>(parsed.okValue())
            if (nz != null) {
                Result.Ok<NonZero<T, NonZeroInner>, ParseIntError>(nz)
            } else {
                Result.Err<NonZero<T, NonZeroInner>, ParseIntError>(ParseIntError(kind = IntErrorKind.Zero))
            }
        }
    }

// Definitions of integer that is known not to equal zero.

/**
 * A marker trait for primitive types which can be zero.
 *
 * This is an implementation detail for <code>[NonZero]\<T></code> which may disappear or be replaced at any time.
 *
 * # Safety
 *
 * Types implementing this trait must be primitives that are valid when zeroed.
 *
 * The associated `Self.NonZeroInner` type must have the same size+align as `Self`,
 * but with a niche and bit validity making it so the following `transmutes` are sound:
 *
 * - `Self.NonZeroInner` to `Option<Self.NonZeroInner>`
 * - `Option<Self.NonZeroInner>` to `Self`
 *
 * (And, consequently, `Self.NonZeroInner` to `Self`.)
 */
public interface ZeroablePrimitive<out NonZeroInner>

// Implement auto-traits manually based on `T` to avoid docs exposing
// the `ZeroablePrimitive.NonZeroInner` implementation detail.

/**
 * A value that is known not to equal zero.
 *
 * This enables some memory layout optimization.
 * For example, `Option<NonZero<UInt>>` is the same size as `UInt`:
 *
 * ```kotlin
 * import core.num.NonZero
 * import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
 * import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
 * import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU32Inner
 *
 * check(sizeOf<NonZero<UInt, NonZeroU32Inner>?>(typeLayoutT = UnresolvedTypeLayout<NonZero<UInt, NonZeroU32Inner>?>()) == sizeOf<UInt>(typeLayoutT = PrimitiveLayouts.U32))
 * ```
 *
 * # Layout
 *
 * `NonZero<T>` is guaranteed to have the same layout and bit validity as `T`
 * with the exception that the all-zero bit pattern is invalid.
 * `Option<NonZero<T>>` is guaranteed to be ABI-compatible with `T`, including in
 * FFI.
 *
 * Thanks to the [null pointer optimization], `NonZero<T>` and
 * `Option<NonZero<T>>` are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
 * import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU32Inner
 * import std.num.NonZero
 *
 * check(sizeOf<NonZero<UInt, NonZeroU32Inner>>(typeLayoutT = UnresolvedTypeLayout<NonZero<UInt, NonZeroU32Inner>>()) == sizeOf<NonZero<UInt, NonZeroU32Inner>?>(typeLayoutT = UnresolvedTypeLayout<NonZero<UInt, NonZeroU32Inner>?>()))
 * check(alignOf<NonZero<UInt, NonZeroU32Inner>>(typeLayoutT = UnresolvedTypeLayout<NonZero<UInt, NonZeroU32Inner>>()) == alignOf<NonZero<UInt, NonZeroU32Inner>?>(typeLayoutT = UnresolvedTypeLayout<NonZero<UInt, NonZeroU32Inner>?>()))
 * ```
 *
 * # Note on generic usage
 *
 * `NonZero<T>` can only be used with some standard library primitive types
 * (such as `UByte`, `Int`, and etc.). The type parameter `T` must implement the
 * internal trait [ZeroablePrimitive], which is currently permanently unstable
 * and cannot be implemented by users. Therefore, you cannot use `NonZero<T>`
 * with your own types, nor can you implement traits for all `NonZero<T>`,
 * only for concrete types.
 */
public open class NonZero<T, NonZeroInner> internal constructor(
    @PublishedApi internal var innerValue: T,
) : Freeze,
    UseCloned<NonZero<T, NonZeroInner>>,
    TrivialClone<NonZero<T, NonZeroInner>>,
    StructuralPartialEq {
    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(innerValue.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtDisplay(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(innerValue.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtBinary(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(innerValue.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtOctal(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(innerValue.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtLowerHex(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(innerValue.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtUpperHex(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(innerValue.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtLowerExp(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(innerValue.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public open fun fmtUpperExp(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(innerValue.toString())
            Result.Ok<Unit, Unit>(Unit)
        }

    public override fun clone(): NonZero<T, NonZeroInner> = NonZero(innerValue)

    public open fun eq(other: NonZero<T, NonZeroInner>): Boolean = this.get() == other.get()

    public open fun ne(other: NonZero<T, NonZeroInner>): Boolean = this.get() != other.get()

    public open fun partialCmp(other: NonZero<T, NonZeroInner>): Ordering? = cmp(other)

    public open fun lt(other: NonZero<T, NonZeroInner>): Boolean = kmCompareValues(this.get(), other.get()) < 0

    public open fun le(other: NonZero<T, NonZeroInner>): Boolean = kmCompareValues(this.get(), other.get()) <= 0

    public open fun gt(other: NonZero<T, NonZeroInner>): Boolean = kmCompareValues(this.get(), other.get()) > 0

    public open fun ge(other: NonZero<T, NonZeroInner>): Boolean = kmCompareValues(this.get(), other.get()) >= 0

    // Note(constHack): the T: ~const Destruct should be inferred from the Self: ~const Destruct.
    // See https://github.com/rust-lang/rust/issues/144207
    public open fun cmp(other: NonZero<T, NonZeroInner>): Ordering {
        val c = kmCompareValues(this.get(), other.get())
        return when {
            c < 0 -> Ordering.Less
            c > 0 -> Ordering.Greater
            else -> Ordering.Equal
        }
    }

    public open fun max(other: NonZero<T, NonZeroInner>): NonZero<T, NonZeroInner> =
        if (kmCompareValues(this.get(), other.get()) >= 0) this else other

    public open fun min(other: NonZero<T, NonZeroInner>): NonZero<T, NonZeroInner> =
        if (kmCompareValues(this.get(), other.get()) <= 0) this else other

    public open fun clamp(min: NonZero<T, NonZeroInner>, max: NonZero<T, NonZeroInner>): NonZero<T, NonZeroInner> =
        when {
            kmCompareValues(this.get(), min.get()) < 0 -> min
            kmCompareValues(this.get(), max.get()) > 0 -> max
            else -> this
        }

    public override fun hashCode(): Int {
        var state = 0
        state = 31 * state + (this.get()).hashCode()
        return state
    }

    /**
     * Implementation of `From<NonZero<T>> for & T`.
     */
    public open fun asRef(): T = innerValue

    /**
     * Returns the contained value as a primitive type.
     */
    public open fun get(): T = innerValue

    override fun equals(other: Any?): Boolean =
        other is NonZero<*, *> && this.innerValue == other.innerValue

    public companion object {
        public fun <NonZeroInner, T> new(n: T, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): NonZero<T, NonZeroInner>? =
            if (isZeroPrimitive(n)) null else NonZero(n)

        /**
         * Creates a non-zero without checking whether the value is non-zero.
         * This results in undefined behavior if the value is zero.
         *
         * # Safety
         *
         * The value must not be zero.
         */
        public fun <NonZeroInner, T> newUnchecked(n: T): NonZero<T, NonZeroInner> =
            when (val matchVal = NonZero.new<NonZeroInner, T>(n)) {
                null -> {
                    // SAFETY: The caller guarantees that `n` is non-zero, so this is unreachable.
                    error("Entered Rust intrinsics::unreachable")
                }
                else -> {
                    val n1 = matchVal
                    n1
                }
            }

        /**
         * Converts a reference to a non-zero mutable reference
         * if the referenced value is not zero.
         */
        public fun <NonZeroInner, T> fromMut(n: T): RustMutableReference<NonZero<T, NonZeroInner>>? {
            var box = NonZero.new<NonZeroInner, T>(n) ?: return null
            val boxLayout =
                object : TypeLayout<NonZero<T, NonZeroInner>> {
                    override val sizeBytes: Long get() = 8L
                    override val alignBytes: Long get() = 8L

                    override fun readNative(addr: Long): NonZero<T, NonZeroInner> = box

                    override fun writeNative(addr: Long, value: NonZero<T, NonZeroInner>) {
                        box = value
                    }
                }
            return RustMutableReference(MutPtr(8L), boxLayout)
        }

        /**
         * Converts a mutable reference to a non-zero mutable reference
         * without checking whether the referenced value is non-zero.
         * This results in undefined behavior if the referenced value is zero.
         *
         * # Safety
         *
         * The referenced value must not be zero.
         */
        public fun <NonZeroInner, T> fromMutUnchecked(n: T): RustMutableReference<NonZero<T, NonZeroInner>> =
            when (val matchVal = NonZero.fromMut<NonZeroInner, T>(n)) {
                null -> {
                    // SAFETY: The caller guarantees that `n` references a value that is non-zero, so this is unreachable.
                    error("Entered Rust intrinsics::unreachable")
                }
                else -> {
                    val n1 = matchVal
                    n1
                }
            }

        /**
         * Implementation of `TryFrom<T> for & NonZero<T>`.
         */
        public fun <NonZeroInner, T> fromRef(n: T): NonZero<T, NonZeroInner>? = NonZero.new<NonZeroInner, T>(n)

        /**
         * Implementation of `TryFrom<[T]> for &[NonZero<T>]`.
         */
        public fun <NonZeroInner, T> fromSlice(n: List<T>): List<NonZero<T, NonZeroInner>>? {
            val out = ArrayList<NonZero<T, NonZeroInner>>(n.size)
            for (x in n) {
                val nz = NonZero.new<NonZeroInner, T>(x) ?: return null
                out.add(nz)
            }
            return out
        }

        /**
         * Implementation of `TryFrom<[T; N]> for [NonZero<T>; N]`.
         */
        public fun <NonZeroInner, T> fromArray(n: List<T>, len: Usize = Usize.ZERO): List<NonZero<T, NonZeroInner>>? = fromSlice(n)
    }
}

public inline fun <reified T, NonZeroInner> NonZero<T, NonZeroInner>.bitor(rhs: NonZero<T, NonZeroInner>): NonZero<T, NonZeroInner> {
    val res = bitwiseOrPrimitive(this.get(), rhs.get())
    if (res is T) return NonZero.newUnchecked<NonZeroInner, T>(res)
    error("Unsupported NonZero bitor operand type")
}

public inline infix fun <reified T, NonZeroInner> NonZero<T, NonZeroInner>.or(rhs: NonZero<T, NonZeroInner>): NonZero<T, NonZeroInner> = bitor(rhs)

public inline fun <reified T, NonZeroInner> NonZero<T, NonZeroInner>.bitor(rhs: T): NonZero<T, NonZeroInner> {
    val res = bitwiseOrPrimitive(this.get(), rhs)
    if (res is T) return NonZero.newUnchecked<NonZeroInner, T>(res)
    error("Unsupported NonZero bitor operand type")
}

public inline infix fun <reified T, NonZeroInner> NonZero<T, NonZeroInner>.or(rhs: T): NonZero<T, NonZeroInner> = bitor(rhs)

public inline fun <reified T, NonZeroInner> NonZero<T, NonZeroInner>.bitorAssign(rhs: NonZero<T, NonZeroInner>) {
    val res = bitwiseOrPrimitive(this.get(), rhs.get())
    if (res is T) {
        this.innerValue = res
    }
}

public inline fun <reified T, NonZeroInner> NonZero<T, NonZeroInner>.bitorAssign(rhs: T) {
    val res = bitwiseOrPrimitive(this.get(), rhs)
    if (res is T) {
        this.innerValue = res
    }
}

public fun <NonZeroInner, T> fromT(nonzero: NonZero<T, NonZeroInner>): T {
    // Call `get` method to keep range information.
    return nonzero.get()
}

// Note: see library/std/tests/slice-from-array-issue-113238.rs
//
// @stable(feature = "moreFromNonzero", since = "1.101.0")
// impl<a, T> From<&a [NonZero<T>]> for &a [T]
// where
// T: ZeroablePrimitive,
// (
// @inline
// fn from(nonzero: &a [NonZero<T>]) -> &a [T] (
// nonzero.asZeroable()
// )
// )
// impl<T> [NonZero<T>]
// where
// T: ZeroablePrimitive,
// (
// /// Implementation of `From<[NonZero<T>]> for &[T]`.
// @mustUse
// @inline
// fn asZeroable(&self) -> &[T] (
// // SAFETY: `repr(transparent)` ensures that `NonZero<T>` has same layout as `T`, and thus
// //   `[NonZero<T>]` has same layout as `[T]`
// unchecked ( &*(slice.fromRawParts(self.asPtr().cast::<T>(), self.len())) )
// )
// )
//
public fun <NonZeroInner, T> fromTArrayn(nonzero: List<NonZero<T, NonZeroInner>>, n: Int = 0): List<T> = nonzero.intoZeroable()

public fun tryFromNonZeroUByte(zeroable: UByte): Result<NonZero<UByte, NonZeroU8Inner>, TryFromIntError> = (NonZero.fromRef<NonZeroU8Inner, UByte>(zeroable)?.let { Result.Ok<NonZero<UByte, NonZeroU8Inner>, TryFromIntError>(it) } ?: Result.Err<NonZero<UByte, NonZeroU8Inner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroUShort(zeroable: UShort): Result<NonZero<UShort, NonZeroU16Inner>, TryFromIntError> = (NonZero.fromRef<NonZeroU16Inner, UShort>(zeroable)?.let { Result.Ok<NonZero<UShort, NonZeroU16Inner>, TryFromIntError>(it) } ?: Result.Err<NonZero<UShort, NonZeroU16Inner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroUInt(zeroable: UInt): Result<NonZero<UInt, NonZeroU32Inner>, TryFromIntError> = (NonZero.fromRef<NonZeroU32Inner, UInt>(zeroable)?.let { Result.Ok<NonZero<UInt, NonZeroU32Inner>, TryFromIntError>(it) } ?: Result.Err<NonZero<UInt, NonZeroU32Inner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroULong(zeroable: ULong): Result<NonZero<ULong, NonZeroU64Inner>, TryFromIntError> = (NonZero.fromRef<NonZeroU64Inner, ULong>(zeroable)?.let { Result.Ok<NonZero<ULong, NonZeroU64Inner>, TryFromIntError>(it) } ?: Result.Err<NonZero<ULong, NonZeroU64Inner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroU128(zeroable: U128): Result<NonZero<U128, NonZeroU128Inner>, TryFromIntError> = (NonZero.fromRef<NonZeroU128Inner, U128>(zeroable)?.let { Result.Ok<NonZero<U128, NonZeroU128Inner>, TryFromIntError>(it) } ?: Result.Err<NonZero<U128, NonZeroU128Inner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroUsize(zeroable: Usize): Result<NonZero<Usize, NonZeroUsizeInner>, TryFromIntError> = (NonZero.fromRef<NonZeroUsizeInner, Usize>(zeroable)?.let { Result.Ok<NonZero<Usize, NonZeroUsizeInner>, TryFromIntError>(it) } ?: Result.Err<NonZero<Usize, NonZeroUsizeInner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroIsize(zeroable: Isize): Result<NonZero<Isize, NonZeroIsizeInner>, TryFromIntError> = (NonZero.fromRef<NonZeroIsizeInner, Isize>(zeroable)?.let { Result.Ok<NonZero<Isize, NonZeroIsizeInner>, TryFromIntError>(it) } ?: Result.Err<NonZero<Isize, NonZeroIsizeInner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroByte(zeroable: Byte): Result<NonZero<Byte, NonZeroI8Inner>, TryFromIntError> = (NonZero.fromRef<NonZeroI8Inner, Byte>(zeroable)?.let { Result.Ok<NonZero<Byte, NonZeroI8Inner>, TryFromIntError>(it) } ?: Result.Err<NonZero<Byte, NonZeroI8Inner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroShort(zeroable: Short): Result<NonZero<Short, NonZeroI16Inner>, TryFromIntError> = (NonZero.fromRef<NonZeroI16Inner, Short>(zeroable)?.let { Result.Ok<NonZero<Short, NonZeroI16Inner>, TryFromIntError>(it) } ?: Result.Err<NonZero<Short, NonZeroI16Inner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroLong(zeroable: Long): Result<NonZero<Long, NonZeroI64Inner>, TryFromIntError> = (NonZero.fromRef<NonZeroI64Inner, Long>(zeroable)?.let { Result.Ok<NonZero<Long, NonZeroI64Inner>, TryFromIntError>(it) } ?: Result.Err<NonZero<Long, NonZeroI64Inner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroI128(zeroable: I128): Result<NonZero<I128, NonZeroI128Inner>, TryFromIntError> = (NonZero.fromRef<NonZeroI128Inner, I128>(zeroable)?.let { Result.Ok<NonZero<I128, NonZeroI128Inner>, TryFromIntError>(it) } ?: Result.Err<NonZero<I128, NonZeroI128Inner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun tryFromNonZeroChar(zeroable: Char): Result<NonZero<Char, NonZeroCharInner>, TryFromIntError> = (NonZero.fromRef<NonZeroCharInner, Char>(zeroable)?.let { Result.Ok<NonZero<Char, NonZeroCharInner>, TryFromIntError>(it) } ?: Result.Err<NonZero<Char, NonZeroCharInner>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun <NonZeroInner, T> tryFromNonZeroTSlice(zeroable: List<T>): Result<List<NonZero<T, NonZeroInner>>, TryFromIntError> = (NonZero.fromSlice<NonZeroInner, T>(zeroable)?.let { Result.Ok<List<NonZero<T, NonZeroInner>>, TryFromIntError>(it) } ?: Result.Err<List<NonZero<T, NonZeroInner>>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

public fun <NonZeroInner, T> tryFromNonZeroTArrayn(zeroable: List<T>, n: Usize = Usize.ZERO): Result<List<NonZero<T, NonZeroInner>>, TryFromIntError> = (NonZero.fromArray<NonZeroInner, T>(zeroable, n)?.let { Result.Ok<List<NonZero<T, NonZeroInner>>, TryFromIntError>(it) } ?: Result.Err<List<NonZero<T, NonZeroInner>>, TryFromIntError>(TryFromIntError(IntErrorKind.Zero)))

/**
 * Implementation of `From<[NonZero<T>; N]> for [T; N]`.
 */
public fun <NonZeroInner, T> List<NonZero<T, NonZeroInner>>.intoZeroable(n: Int = 0): List<T> = this.map({ it.get() })

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroU8(
    innerValue: UByte,
) : NonZero<UByte, NonZeroU8Inner>(innerValue) {
    public constructor(value: NonZeroU8Inner) : this(value.asInner())
    public companion object {
        public fun new(n: UByte): NonZeroU8? = if (n == 0u.toUByte()) null else NonZeroU8(n)

        public fun newUnchecked(n: UByte): NonZeroU8 = NonZeroU8(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS: UInt = 8u

/**
 * Returns the number of leading zeros in the binary representation of `self`.
 *
 * On many architectures, this function can perform better than `leadingZeros()` on the underlying integer type, as special handling of zero can be avoided.
 *
 * # Examples
 *
 * ```kotlin
 * check(n.leadingZeros() == 0)
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.leadingZeros(): UInt = kmCtlzU8(this.get())

/**
 * Returns the number of trailing zeros in the binary representation
 * of `self`.
 *
 * On many architectures, this function can perform better than `trailingZeros()` on the underlying integer type, as special handling of zero can be avoided.
 *
 * # Examples
 *
 * ```kotlin
 * check(n.trailingZeros() == 3)
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.trailingZeros(): UInt = kmCttzU8(this.get())

/**
 * Returns `self` with only the most significant bit set.
 *
 * # Example
 *
 * ```kotlin
 * check(a.isolateHighestOne() == b)
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.isolateHighestOne(): NonZero<UByte, NonZeroU8Inner> =
    run {
        val bit = ((((((1.toUByte()).toUInt() shl ((8u - 1u).toInt())).toUByte())).toUInt() shr this.leadingZeros().toInt()).toUByte())
        NonZero.newUnchecked<NonZeroU8Inner, UByte>(bit)
    }

/**
 * Returns `self` with only the least significant bit set.
 *
 * # Example
 *
 * ```kotlin
 * check(a.isolateLowestOne() == b)
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.isolateLowestOne(): NonZero<UByte, NonZeroU8Inner> {
    val n = this.get()
    val n1 = n and n.wrappingNeg()
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(n1)
}

/**
 * Returns the index of the highest bit set to one in `self`.
 *
 * Note that this is equivalent to [`ilog2`](Self.ilog2).
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.highestOne(): UInt = 8u - 1u - this.leadingZeros()

/**
 * Returns the index of the lowest bit set to one in `self`.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.lowestOne(): UInt = this.trailingZeros()

/**
 * Returns the number of ones in the binary representation of `self`.
 *
 * # Examples
 *
 * ```kotlin
 * check(a.countOnes() == NonZero.new(1).getOrElse { return Result.failure(it) })
 * check(b.countOnes() == NonZero.new(3).getOrElse { return Result.failure(it) })
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.countOnes(): NonZero<UInt, NonZeroU32Inner> = NonZero.newUnchecked<NonZeroU32Inner, UInt>(this.get().countOnes())

/**
 * Shifts the bits to the left by a specified amount, `n`,
 * wrapping the truncated bits to the end of the resulting integer.
 *
 * Please note this isn't the same operation as the `<<` shifting operator!
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroBitwise)
 * public fun doctestEntry() {}
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.rotateLeft(n: UInt): NonZero<UByte, NonZeroU8Inner> {
    val result = this.get().rotateLeft(n)
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
}

/**
 * Shifts the bits to the right by a specified amount, `n`,
 * wrapping the truncated bits to the beginning of the resulting
 * integer.
 *
 * Please note this isn't the same operation as the `>>` shifting operator!
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroBitwise)
 * public fun doctestEntry() {}
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.rotateRight(n: UInt): NonZero<UByte, NonZeroU8Inner> {
    val result = this.get().rotateRight(n)
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
}

/**
 * Reverses the byte order of the integer.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroBitwise)
 * public fun doctestEntry() {
 *     val m = n.swapBytes()
 * }
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.swapBytes(): NonZero<UByte, NonZeroU8Inner> {
    val result = this.get()
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
}

/**
 * Reverses the order of bits in the integer. The least significant bit becomes the most significant bit,
 * second least-significant bit becomes second most-significant bit, etc.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroBitwise)
 * public fun doctestEntry() {
 *     val m = n.reverseBits()
 * }
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.reverseBits(): NonZero<UByte, NonZeroU8Inner> {
    val result = this.get().reverseBits()
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
}

/**
 * Converts an integer from big endian to the target's endianness.
 *
 * On big endian this is a no-op. On little endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero
 *
 * @feature(nonzeroBitwise)
 * public fun doctestEntry() {
 *     fun test(): Unit? {
 *         if (false) {} else {}
 *         return Unit
 *     }
 *     fun main() {
 *         test()!!
 *     }
 * }
 * ```
 */
public fun NonZero.Companion.fromBe(x: NonZero<UByte, NonZeroU8Inner>): NonZero<UByte, NonZeroU8Inner> {
    val result = x.get()
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
}

/**
 * Converts an integer from little endian to the target's endianness.
 *
 * On little endian this is a no-op. On big endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero
 *
 * @feature(nonzeroBitwise)
 * public fun doctestEntry() {
 *     fun test(): Unit? {
 *         if (true) {} else {}
 *         return Unit
 *     }
 *     fun main() {
 *         test()!!
 *     }
 * }
 * ```
 */
public fun NonZero.Companion.fromLe(x: NonZero<UByte, NonZeroU8Inner>): NonZero<UByte, NonZeroU8Inner> {
    val result = x.get()
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
}

/**
 * Converts `self` to big endian from the target's endianness.
 *
 * On big endian this is a no-op. On little endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroBitwise)
 * public fun doctestEntry() {
 *     if (false) {
 *         check(n.toBe() == n)
 *     } else {
 *         check(n.toBe() == n.swapBytes())
 *     }
 * }
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.toBe(): NonZero<UByte, NonZeroU8Inner> {
    val result = this.get()
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
}

/**
 * Converts `self` to little endian from the target's endianness.
 *
 * On little endian this is a no-op. On big endian the bytes are
 * swapped.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroBitwise)
 * public fun doctestEntry() {
 *     if (true) {
 *         check(n.toLe() == n)
 *     } else {
 *         check(n.toLe() == n.swapBytes())
 *     }
 * }
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.toLe(): NonZero<UByte, NonZeroU8Inner> {
    val result = this.get()
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
}

/**
 * The smallest value that can be represented by this non-zero
 * integer type, 1.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN: NonZero<UByte, NonZeroU8Inner> = (NonZero.new<NonZeroU8Inner, UByte>(1u))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX: NonZero<UByte, NonZeroU8Inner> = (NonZero.new<NonZeroU8Inner, UByte>(UByte.MAX_VALUE))!!

/**
 * Adds an unsigned integer to a non-zero value.
 * Checks for overflow and returns [None] on overflow.
 * As a consequence, the result cannot wrap to zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.checkedAdd(1))
 * check(null == max.checkedAdd(1))
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.checkedAdd(other: UByte): NonZero<UByte, NonZeroU8Inner>? =
    when (val matchVal = this.get().checkedAdd(other)) {
        null -> {
            null
        }
        else -> {
            val result = matchVal
            NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
        }
    }

/**
 * Adds an unsigned integer to a non-zero value, panicking
 * if overflow occurs.
 *
 * # Panics
 *
 * ## Overflow behavior
 *
 * This function always panics on overflow, regardless of whether
 * overflow checks are enabled.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     check(three == two.strictAdd(1))
 * }
 * ```
 *
 * The following panics because of overflow:
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     max.strictAdd(1)
 * }
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.strictAdd(other: UByte): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().strictAdd(other))

/**
 * Adds an unsigned integer to a non-zero value.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.saturatingAdd(1))
 * check(max == max.saturatingAdd(1))
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.saturatingAdd(other: UByte): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().saturatingAdd(other))

/**
 * Adds an unsigned integer to a non-zero value,
 * assuming overflow cannot occur.
 * Overflow is unchecked, and it is undefined behavior to overflow
 * *even if the result would wrap to a non-zero value*.
 *
 * # Safety
 *
 * This results in undefined behavior when overflow occurs, i.e. when
 * [checkedAdd] would return `None`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroOps)
 * public fun doctestEntry() {
 *     check(two == one.uncheckedAdd(1))
 * }
 * ```
 *
 * [checkedAdd]: Self.checkedAdd
 */
public fun NonZero<UByte, NonZeroU8Inner>.uncheckedAdd(other: UByte): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().uncheckedAdd(other))

/**
 * Calculates the quotient of `self` and `rhs`, rounding the result towards positive infinity.
 *
 * The result is guaranteed to be non-zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(one.divCeil(max) == one)
 * check(three.divCeil(two) == two)
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.divCeil(rhs: NonZero<UByte, NonZeroU8Inner>): NonZero<UByte, NonZeroU8Inner> {
    val v = ((this.get() - 1u.toUByte()) / rhs.get() + 1u.toUByte()).toUByte()
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(v)
}

/**
 * Returns the smallest power of two greater than or equal to `self`.
 * Checks for overflow and returns [None]
 * if the next power of two is greater than the type’s maximum value.
 * As a consequence, the result cannot wrap to zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == two.checkedNextPowerOfTwo())
 * check(four == three.checkedNextPowerOfTwo())
 * check(null == max.checkedNextPowerOfTwo())
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.checkedNextPowerOfTwo(): NonZero<UByte, NonZeroU8Inner>? =
    when (val matchVal = this.get().checkedNextPowerOfTwo()) {
        null -> {
            null
        }
        else -> {
            val nz = matchVal
            NonZero.newUnchecked<NonZeroU8Inner, UByte>(nz)
        }
    }

/**
 * Returns the base 2 logarithm of the number, rounded down.
 *
 * This is the same operation as
 * except that it has no failure cases to worry about
 * since this value can never be zero.
 *
 * Note that this is equivalent to [`highestOne`](Self.highestOne).
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.ilog2(): UInt = 8u - 1u - this.leadingZeros()

/**
 * Returns the base 10 logarithm of the number, rounded down.
 *
 * This is the same operation as
 * except that it has no failure cases to worry about
 * since this value can never be zero.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.ilog10(): UInt = this.get().ilog10()

/**
 * Calculates the midpoint (average) between `self` and `rhs`.
 *
 * `midpoint(a, b)` is `(a + b)>> 1` as if it were performed in a
 * sufficiently-large signed integral type. This implies that the result is
 * always rounded towards negative infinity and that no overflow will ever occur.
 *
 * # Examples
 *
 * ```kotlin
 * check(one.midpoint(four) == two)
 * check(four.midpoint(one) == two)
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.midpoint(rhs: NonZero<UByte, NonZeroU8Inner>): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().midpoint(rhs.get()))

/**
 * Returns `true` if and only if `self == (1<<k)` for some `k`.
 *
 * On many architectures, this function can perform better than `isPowerOfTwo()`
 * on the underlying integer type, as special handling of zero can be avoided.
 *
 * # Examples
 *
 * ```kotlin
 * check(eight.isPowerOfTwo())
 * check(!ten.isPowerOfTwo())
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.isPowerOfTwo(): Boolean = kmCtpopU8(this.get()) < 2u

/**
 * Returns the square root of the number, rounded down.
 *
 * # Examples
 *
 * ```kotlin
 * check(ten.isqrt() == three)
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.isqrt(): NonZero<UByte, NonZeroU8Inner> {
    val result = this.get().isqrt()
    return NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
}

/**
 * Returns the bit pattern of `self` reinterpreted as a signed integer of the same size.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.castSigned(): NonZero<Byte, NonZeroI8Inner> = NonZero.newUnchecked<NonZeroI8Inner, Byte>(this.get().castSigned())

/**
 * Returns the minimum number of bits required to represent `self`.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.bitWidth(): NonZero<UInt, NonZeroU32Inner> = NonZero.newUnchecked<NonZeroU32Inner, UInt>(8u - this.leadingZeros())

/**
 * Multiplies two non-zero integers together.
 * Checks for overflow and returns [None] on overflow.
 * As a consequence, the result cannot wrap to zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(four == two.checkedMul(two))
 * check(null == max.checkedMul(two))
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.checkedMul(other: NonZero<UByte, NonZeroU8Inner>): NonZero<UByte, NonZeroU8Inner>? =
    when (val matchVal = this.get().checkedMul(other.get())) {
        null -> {
            null
        }
        else -> {
            val result = matchVal
            NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
        }
    }

/**
 * Multiplies two non-zero integers together, panicking if
 * overflow occurs.
 *
 * # Panics
 *
 * ## Overflow behavior
 *
 * This function always panics on overflow, regardless of whether
 * overflow checks are enabled.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     check(nine == three.strictMul(three))
 * }
 * ```
 *
 * The following panics because of overflow:
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     max.strictMul(two)
 * }
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.strictMul(other: NonZero<UByte, NonZeroU8Inner>): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().strictMul(other.get()))

/**
 * Multiplies two non-zero integers together.
 *
 * # Examples
 *
 * ```kotlin
 * check(four == two.saturatingMul(two))
 * check(max == four.saturatingMul(max))
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.saturatingMul(other: NonZero<UByte, NonZeroU8Inner>): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().saturatingMul(other.get()))

/**
 * Multiplies two non-zero integers together,
 * assuming overflow cannot occur.
 * Overflow is unchecked, and it is undefined behavior to overflow
 * *even if the result would wrap to a non-zero value*.
 *
 * # Safety
 *
 * This results in undefined behavior when overflow occurs, i.e.
 * when [checkedMul] would return `None`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroOps)
 * public fun doctestEntry() {
 *     check(four == two.uncheckedMul(two))
 * }
 * ```
 *
 * [checkedMul]: Self.checkedMul
 */
public fun NonZero<UByte, NonZeroU8Inner>.uncheckedMul(other: NonZero<UByte, NonZeroU8Inner>): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().uncheckedMul(other.get()))

/**
 * Raises non-zero value to an integer power.
 * Checks for overflow and returns [None] on overflow.
 * As a consequence, the result cannot wrap to zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(twentySeven == three.checkedPow(3))
 * check(null == halfMax.checkedPow(3))
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.checkedPow(other: UInt): NonZero<UByte, NonZeroU8Inner>? =
    when (val matchVal = this.get().checkedPow(other)) {
        null -> {
            null
        }
        else -> {
            val result = matchVal
            NonZero.newUnchecked<NonZeroU8Inner, UByte>(result)
        }
    }

/**
 * Raises a non-zero value to an integer power, panicking if
 * overflow occurs.
 *
 * # Panics
 *
 * ## Overflow behavior
 *
 * This function always panics on overflow, regardless of whether
 * overflow checks are enabled.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     check(sixteen == two.strictPow(4))
 * }
 * ```
 *
 * The following panics because of overflow:
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     halfMax.strictPow(2)
 * }
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.strictPow(exp: UInt): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().strictPow(exp))

/**
 * Raise non-zero value to an integer power.
 *
 * # Examples
 *
 * ```kotlin
 * check(twentySeven == three.saturatingPow(3))
 * check(max == max.saturatingPow(3))
 * ```
 */
public fun NonZero<UByte, NonZeroU8Inner>.saturatingPow(other: UInt): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().saturatingPow(other))

/**
 * Parses a non-zero integer from an ASCII-byte slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(intFromAscii)
 * public fun doctestEntry() {}
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * @feature(intFromAscii)
 * public fun doctestEntry() {}
 * ```
 */
public fun NonZero.Companion.fromAsciiBytes(src: List<UByte>): Result<NonZero<UByte, NonZeroU8Inner>, ParseIntError> = NonZero.fromAsciiBytesRadixImpl(src, 10u)

/**
 * Parses a non-zero integer from an ASCII-byte slice with digits in a given base.
 *
 * The characters are expected to be an optional
 * `+`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * Digits are a subset of these characters, depending on `radix`:
 *
 * - `0 - 9`
 * - `a - z`
 * - `A - Z`
 *
 * # Panics
 *
 * This method panics if `radix` is not in the range from 2 to 36.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(intFromAscii)
 * public fun doctestEntry() {}
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * @feature(intFromAscii)
 * public fun doctestEntry() {}
 * ```
 */
public fun NonZero.Companion.fromAsciiBytesRadix(src: List<UByte>, radix: UInt): Result<NonZero<UByte, NonZeroU8Inner>, ParseIntError> = NonZero.fromAsciiBytesRadixImpl(src, radix)

public fun NonZero.Companion.fromAsciiBytesRadixImpl(src: List<UByte>, radix: UInt): Result<NonZero<UByte, NonZeroU8Inner>, ParseIntError> {
    val s = CharArray(src.size) { src[it].toInt().toChar() }.concatToString()
    return parseNonZeroResult(rustFromStrRadixUByte(s, radix))
}

/**
 * Parses a non-zero integer from a string slice with digits in a given base.
 *
 * The string is expected to be an optional
 * `+`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * Digits are a subset of these characters, depending on `radix`:
 *
 * - `0 - 9`
 * - `a - z`
 * - `A - Z`
 *
 * # Panics
 *
 * This method panics if `radix` is not in the range from 2 to 36.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * ```
 */
public fun NonZero.Companion.fromStrRadix(src: String, radix: UInt): Result<NonZero<UByte, NonZeroU8Inner>, ParseIntError> = NonZero.fromAsciiBytesRadixImpl(src.encodeToByteArray().map { it.toUByte() }, radix)

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroUByte(src: String): Result<NonZero<UByte, NonZeroU8Inner>, ParseIntError> = NonZero.fromStrRadix(src, 10u)

/**
 * Same as `self / other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public operator fun UByte.div(other: NonZero<UByte, NonZeroU8Inner>): UByte = (((this) / (other.get()))).toUByte()

/**
 * Same as `self /= other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public fun UByte.divAssign(other: NonZero<UByte, NonZeroU8Inner>) {
    var selfMut = this
    selfMut = selfMut / other
}

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public operator fun UByte.rem(other: NonZero<UByte, NonZeroU8Inner>): UByte = (((this) % (other.get()))).toUByte()

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public fun UByte.remAssign(other: NonZero<UByte, NonZeroU8Inner>) {
    var selfMut = this
    selfMut = selfMut % other
}

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroU16(
    innerValue: UShort,
) : NonZero<UShort, NonZeroU16Inner>(innerValue) {
    public constructor(value: NonZeroU16Inner) : this(value.asInner())
    public companion object {
        public fun new(n: UShort): NonZeroU16? = if (n == 0u.toUShort()) null else NonZeroU16(n)

        public fun newUnchecked(n: UShort): NonZeroU16 = NonZeroU16(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS1: UInt = 16u

/**
 * The smallest value that can be represented by this non-zero
 * integer type, 1.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN1: NonZero<UShort, NonZeroU16Inner> = (NonZero.new<NonZeroU16Inner, UShort>(1u))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX1: NonZero<UShort, NonZeroU16Inner> = (NonZero.new<NonZeroU16Inner, UShort>(UShort.MAX_VALUE))!!

/**
 * Adds an unsigned integer to a non-zero value.
 * Checks for overflow and returns [None] on overflow.
 * As a consequence, the result cannot wrap to zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.checkedAdd(1))
 * check(null == max.checkedAdd(1))
 * ```
 */
public fun NonZero<UShort, NonZeroU16Inner>.checkedAdd(other: UShort): NonZero<UShort, NonZeroU16Inner>? =
    when (val matchVal = this.get().checkedAdd(other)) {
        null -> {
            null
        }
        else -> {
            val result = matchVal
            NonZero.newUnchecked<NonZeroU16Inner, UShort>(result)
        }
    }

/**
 * Adds an unsigned integer to a non-zero value, panicking
 * if overflow occurs.
 *
 * # Panics
 *
 * ## Overflow behavior
 *
 * This function always panics on overflow, regardless of whether
 * overflow checks are enabled.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     check(three == two.strictAdd(1))
 * }
 * ```
 *
 * The following panics because of overflow:
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     max.strictAdd(1)
 * }
 * ```
 */
public fun NonZero<UShort, NonZeroU16Inner>.strictAdd(other: UShort): NonZero<UShort, NonZeroU16Inner> = NonZero.newUnchecked<NonZeroU16Inner, UShort>(this.get().strictAdd(other))

/**
 * Adds an unsigned integer to a non-zero value.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.saturatingAdd(1))
 * check(max == max.saturatingAdd(1))
 * ```
 */
public fun NonZero<UShort, NonZeroU16Inner>.saturatingAdd(other: UShort): NonZero<UShort, NonZeroU16Inner> = NonZero.newUnchecked<NonZeroU16Inner, UShort>(this.get().saturatingAdd(other))

/**
 * Adds an unsigned integer to a non-zero value,
 * assuming overflow cannot occur.
 * Overflow is unchecked, and it is undefined behavior to overflow
 * *even if the result would wrap to a non-zero value*.
 *
 * # Safety
 *
 * This results in undefined behavior when overflow occurs, i.e. when
 * [checkedAdd] would return `None`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroOps)
 * public fun doctestEntry() {
 *     check(two == one.uncheckedAdd(1))
 * }
 * ```
 *
 * [checkedAdd]: Self.checkedAdd
 */
public fun NonZero<UShort, NonZeroU16Inner>.uncheckedAdd(other: UShort): NonZero<UShort, NonZeroU16Inner> = NonZero.newUnchecked<NonZeroU16Inner, UShort>(this.get().uncheckedAdd(other))

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroUShort(src: String): Result<NonZero<UShort, NonZeroU16Inner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixUShort(src, 10u))

/**
 * Same as `self / other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public operator fun UShort.div(other: NonZero<UShort, NonZeroU16Inner>): UShort = (((this) / (other.get()))).toUShort()

/**
 * Same as `self /= other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public fun UShort.divAssign(other: NonZero<UShort, NonZeroU16Inner>) {
    var selfMut = this
    selfMut = selfMut / other
}

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public operator fun UShort.rem(other: NonZero<UShort, NonZeroU16Inner>): UShort = (((this) % (other.get()))).toUShort()

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public fun UShort.remAssign(other: NonZero<UShort, NonZeroU16Inner>) {
    var selfMut = this
    selfMut = selfMut % other
}

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroU32(
    innerValue: UInt,
) : NonZero<UInt, NonZeroU32Inner>(innerValue) {
    public constructor(value: NonZeroU32Inner) : this(value.asInner())
    public companion object {
        public fun new(n: UInt): NonZeroU32? = if (n == 0u) null else NonZeroU32(n)

        public fun newUnchecked(n: UInt): NonZeroU32 = NonZeroU32(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS2: UInt = 32u

/**
 * The smallest value that can be represented by this non-zero
 * integer type, 1.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN2: NonZero<UInt, NonZeroU32Inner> = (NonZero.new<NonZeroU32Inner, UInt>(1u))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX2: NonZero<UInt, NonZeroU32Inner> = (NonZero.new<NonZeroU32Inner, UInt>(UInt.MAX_VALUE))!!

/**
 * Adds an unsigned integer to a non-zero value.
 * Checks for overflow and returns [None] on overflow.
 * As a consequence, the result cannot wrap to zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.checkedAdd(1))
 * check(null == max.checkedAdd(1))
 * ```
 */
public fun NonZero<UInt, NonZeroU32Inner>.checkedAdd(other: UInt): NonZero<UInt, NonZeroU32Inner>? =
    when (val matchVal = this.get().checkedAdd(other)) {
        null -> {
            null
        }
        else -> {
            val result = matchVal
            NonZero.newUnchecked<NonZeroU32Inner, UInt>(result)
        }
    }

/**
 * Adds an unsigned integer to a non-zero value, panicking
 * if overflow occurs.
 *
 * # Panics
 *
 * ## Overflow behavior
 *
 * This function always panics on overflow, regardless of whether
 * overflow checks are enabled.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     check(three == two.strictAdd(1))
 * }
 * ```
 *
 * The following panics because of overflow:
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     max.strictAdd(1)
 * }
 * ```
 */
public fun NonZero<UInt, NonZeroU32Inner>.strictAdd(other: UInt): NonZero<UInt, NonZeroU32Inner> = NonZero.newUnchecked<NonZeroU32Inner, UInt>(this.get().strictAdd(other))

/**
 * Adds an unsigned integer to a non-zero value.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.saturatingAdd(1))
 * check(max == max.saturatingAdd(1))
 * ```
 */
public fun NonZero<UInt, NonZeroU32Inner>.saturatingAdd(other: UInt): NonZero<UInt, NonZeroU32Inner> = NonZero.newUnchecked<NonZeroU32Inner, UInt>(this.get().saturatingAdd(other))

/**
 * Adds an unsigned integer to a non-zero value,
 * assuming overflow cannot occur.
 * Overflow is unchecked, and it is undefined behavior to overflow
 * *even if the result would wrap to a non-zero value*.
 *
 * # Safety
 *
 * This results in undefined behavior when overflow occurs, i.e. when
 * [checkedAdd] would return `None`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroOps)
 * public fun doctestEntry() {
 *     check(two == one.uncheckedAdd(1))
 * }
 * ```
 *
 * [checkedAdd]: Self.checkedAdd
 */
public fun NonZero<UInt, NonZeroU32Inner>.uncheckedAdd(other: UInt): NonZero<UInt, NonZeroU32Inner> = NonZero.newUnchecked<NonZeroU32Inner, UInt>(this.get().uncheckedAdd(other))

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroUInt(src: String): Result<NonZero<UInt, NonZeroU32Inner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixUInt(src, 10u))

/**
 * Same as `self / other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public operator fun UInt.div(other: NonZero<UInt, NonZeroU32Inner>): UInt = ((this) / (other.get()))

/**
 * Same as `self /= other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public fun UInt.divAssign(other: NonZero<UInt, NonZeroU32Inner>) {
    var selfMut = this
    selfMut = selfMut / other
}

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public operator fun UInt.rem(other: NonZero<UInt, NonZeroU32Inner>): UInt = ((this) % (other.get()))

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public fun UInt.remAssign(other: NonZero<UInt, NonZeroU32Inner>) {
    var selfMut = this
    selfMut = selfMut % other
}

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroU64(
    innerValue: ULong,
) : NonZero<ULong, NonZeroU64Inner>(innerValue) {
    public constructor(value: NonZeroU64Inner) : this(value.asInner())
    public companion object {
        public fun new(n: ULong): NonZeroU64? = if (n == 0uL) null else NonZeroU64(n)

        public fun newUnchecked(n: ULong): NonZeroU64 = NonZeroU64(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS3: UInt = 64u

/**
 * The smallest value that can be represented by this non-zero
 * integer type, 1.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN3: NonZero<ULong, NonZeroU64Inner> = (NonZero.new<NonZeroU64Inner, ULong>(1uL))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX3: NonZero<ULong, NonZeroU64Inner> = (NonZero.new<NonZeroU64Inner, ULong>(ULong.MAX_VALUE))!!

/**
 * Adds an unsigned integer to a non-zero value.
 * Checks for overflow and returns [None] on overflow.
 * As a consequence, the result cannot wrap to zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.checkedAdd(1))
 * check(null == max.checkedAdd(1))
 * ```
 */
public fun NonZero<ULong, NonZeroU64Inner>.checkedAdd(other: ULong): NonZero<ULong, NonZeroU64Inner>? =
    when (val matchVal = this.get().checkedAdd(other)) {
        null -> {
            null
        }
        else -> {
            val result = matchVal
            NonZero.newUnchecked<NonZeroU64Inner, ULong>(result)
        }
    }

/**
 * Adds an unsigned integer to a non-zero value, panicking
 * if overflow occurs.
 *
 * # Panics
 *
 * ## Overflow behavior
 *
 * This function always panics on overflow, regardless of whether
 * overflow checks are enabled.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     check(three == two.strictAdd(1))
 * }
 * ```
 *
 * The following panics because of overflow:
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     max.strictAdd(1)
 * }
 * ```
 */
public fun NonZero<ULong, NonZeroU64Inner>.strictAdd(other: ULong): NonZero<ULong, NonZeroU64Inner> = NonZero.newUnchecked<NonZeroU64Inner, ULong>(this.get().strictAdd(other))

/**
 * Adds an unsigned integer to a non-zero value.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.saturatingAdd(1))
 * check(max == max.saturatingAdd(1))
 * ```
 */
public fun NonZero<ULong, NonZeroU64Inner>.saturatingAdd(other: ULong): NonZero<ULong, NonZeroU64Inner> = NonZero.newUnchecked<NonZeroU64Inner, ULong>(this.get().saturatingAdd(other))

/**
 * Adds an unsigned integer to a non-zero value,
 * assuming overflow cannot occur.
 * Overflow is unchecked, and it is undefined behavior to overflow
 * *even if the result would wrap to a non-zero value*.
 *
 * # Safety
 *
 * This results in undefined behavior when overflow occurs, i.e. when
 * [checkedAdd] would return `None`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroOps)
 * public fun doctestEntry() {
 *     check(two == one.uncheckedAdd(1))
 * }
 * ```
 *
 * [checkedAdd]: Self.checkedAdd
 */
public fun NonZero<ULong, NonZeroU64Inner>.uncheckedAdd(other: ULong): NonZero<ULong, NonZeroU64Inner> = NonZero.newUnchecked<NonZeroU64Inner, ULong>(this.get().uncheckedAdd(other))

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroULong(src: String): Result<NonZero<ULong, NonZeroU64Inner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixULong(src, 10u))

/**
 * Same as `self / other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public operator fun ULong.div(other: NonZero<ULong, NonZeroU64Inner>): ULong = ((this) / (other.get()))

/**
 * Same as `self /= other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public fun ULong.divAssign(other: NonZero<ULong, NonZeroU64Inner>) {
    var selfMut = this
    selfMut = selfMut / other
}

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public operator fun ULong.rem(other: NonZero<ULong, NonZeroU64Inner>): ULong = ((this) % (other.get()))

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public fun ULong.remAssign(other: NonZero<ULong, NonZeroU64Inner>) {
    var selfMut = this
    selfMut = selfMut % other
}

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroU128(
    innerValue: U128,
) : NonZero<U128, NonZeroU128Inner>(innerValue) {
    public constructor(value: NonZeroU128Inner) : this(value.asInner())
    public companion object {
        public fun new(n: U128): NonZeroU128? = if (n == U128.ZERO) null else NonZeroU128(n)

        public fun newUnchecked(n: U128): NonZeroU128 = NonZeroU128(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS4: UInt = 128u

/**
 * The smallest value that can be represented by this non-zero
 * integer type, 1.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN4: NonZero<U128, NonZeroU128Inner> = (NonZero.new<NonZeroU128Inner, U128>(U128.ONE))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX4: NonZero<U128, NonZeroU128Inner> = (NonZero.new<NonZeroU128Inner, U128>(U128.MAX_VALUE))!!

/**
 * Adds an unsigned integer to a non-zero value.
 * Checks for overflow and returns [None] on overflow.
 * As a consequence, the result cannot wrap to zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.checkedAdd(1))
 * check(null == max.checkedAdd(1))
 * ```
 */
public fun NonZero<U128, NonZeroU128Inner>.checkedAdd(other: U128): NonZero<U128, NonZeroU128Inner>? =
    when (val matchVal = this.get().checkedAdd(other)) {
        null -> {
            null
        }
        else -> {
            val result = matchVal
            NonZero.newUnchecked<NonZeroU128Inner, U128>(result)
        }
    }

/**
 * Adds an unsigned integer to a non-zero value, panicking
 * if overflow occurs.
 *
 * # Panics
 *
 * ## Overflow behavior
 *
 * This function always panics on overflow, regardless of whether
 * overflow checks are enabled.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     check(three == two.strictAdd(1))
 * }
 * ```
 *
 * The following panics because of overflow:
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     max.strictAdd(1)
 * }
 * ```
 */
public fun NonZero<U128, NonZeroU128Inner>.strictAdd(other: U128): NonZero<U128, NonZeroU128Inner> = NonZero.newUnchecked<NonZeroU128Inner, U128>(this.get().strictAdd(other))

/**
 * Adds an unsigned integer to a non-zero value.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.saturatingAdd(1))
 * check(max == max.saturatingAdd(1))
 * ```
 */
public fun NonZero<U128, NonZeroU128Inner>.saturatingAdd(other: U128): NonZero<U128, NonZeroU128Inner> = NonZero.newUnchecked<NonZeroU128Inner, U128>(this.get().saturatingAdd(other))

/**
 * Adds an unsigned integer to a non-zero value,
 * assuming overflow cannot occur.
 * Overflow is unchecked, and it is undefined behavior to overflow
 * *even if the result would wrap to a non-zero value*.
 *
 * # Safety
 *
 * This results in undefined behavior when overflow occurs, i.e. when
 * [checkedAdd] would return `None`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroOps)
 * public fun doctestEntry() {
 *     check(two == one.uncheckedAdd(1))
 * }
 * ```
 *
 * [checkedAdd]: Self.checkedAdd
 */
public fun NonZero<U128, NonZeroU128Inner>.uncheckedAdd(other: U128): NonZero<U128, NonZeroU128Inner> = NonZero.newUnchecked<NonZeroU128Inner, U128>(this.get().uncheckedAdd(other))

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroU128(src: String): Result<NonZero<U128, NonZeroU128Inner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixU128(src, 10u))

/**
 * Same as `self / other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public operator fun U128.div(other: NonZero<U128, NonZeroU128Inner>): U128 = ((this) / (other.get()))

/**
 * Same as `self /= other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
public fun U128.divAssign(other: NonZero<U128, NonZeroU128Inner>) {
    var selfMut = this
    selfMut = selfMut / other
}

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public operator fun U128.rem(other: NonZero<U128, NonZeroU128Inner>): U128 = ((this) % (other.get()))

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
public fun U128.remAssign(other: NonZero<U128, NonZeroU128Inner>) {
    var selfMut = this
    selfMut = selfMut % other
}

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroUsize(
    innerValue: Usize,
) : NonZero<Usize, NonZeroUsizeInner>(innerValue) {
    public constructor(value: NonZeroUsizeInner) : this(value.asInner())
    public companion object {
        public val BITS: UInt
            get() = Usize.BITS

        public val MIN: NonZeroUsize
            get() = NonZeroUsize(Usize.ONE)

        public val MAX: NonZeroUsize
            get() = NonZeroUsize(Usize.MAX)

        public fun new(n: Usize): NonZeroUsize? = if (n == Usize.ZERO) null else NonZeroUsize(n)

        public fun newUnchecked(n: Usize): NonZeroUsize = NonZeroUsize(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS5: UInt
    get() = Usize.BITS

/**
 * The smallest value that can be represented by this non-zero
 * integer type, 1.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN5: NonZero<Usize, NonZeroUsizeInner>
    get() = NonZeroUsize(Usize.ONE)

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX5: NonZero<Usize, NonZeroUsizeInner>
    get() = NonZeroUsize(Usize.MAX)

/**
 * Adds an unsigned integer to a non-zero value.
 * Checks for overflow and returns [None] on overflow.
 * As a consequence, the result cannot wrap to zero.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.checkedAdd(1))
 * check(null == max.checkedAdd(1))
 * ```
 */
@JvmName("nonZeroUsizeCheckedAdd")
public fun NonZero<Usize, NonZeroUsizeInner>.checkedAdd(other: Usize): NonZero<Usize, NonZeroUsizeInner>? =
    when (val matchVal = this.get().checkedAdd(other)) {
        null -> {
            null
        }
        else -> {
            val result = matchVal
            NonZero.newUnchecked<NonZeroUsizeInner, Usize>(result)
        }
    }

/**
 * Adds an unsigned integer to a non-zero value, panicking
 * if overflow occurs.
 *
 * # Panics
 *
 * ## Overflow behavior
 *
 * This function always panics on overflow, regardless of whether
 * overflow checks are enabled.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     check(three == two.strictAdd(1))
 * }
 * ```
 *
 * The following panics because of overflow:
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     max.strictAdd(1)
 * }
 * ```
 */
@JvmName("nonZeroUsizeStrictAdd")
public fun NonZero<Usize, NonZeroUsizeInner>.strictAdd(other: Usize): NonZero<Usize, NonZeroUsizeInner> = NonZero.newUnchecked<NonZeroUsizeInner, Usize>(this.get().strictAdd(other))

/**
 * Adds an unsigned integer to a non-zero value.
 *
 * # Examples
 *
 * ```kotlin
 * check(two == one.saturatingAdd(1))
 * check(max == max.saturatingAdd(1))
 * ```
 */
@JvmName("nonZeroUsizeSaturatingAdd")
public fun NonZero<Usize, NonZeroUsizeInner>.saturatingAdd(other: Usize): NonZero<Usize, NonZeroUsizeInner> = NonZero.newUnchecked<NonZeroUsizeInner, Usize>(this.get().saturatingAdd(other))

/**
 * Adds an unsigned integer to a non-zero value,
 * assuming overflow cannot occur.
 * Overflow is unchecked, and it is undefined behavior to overflow
 * *even if the result would wrap to a non-zero value*.
 *
 * # Safety
 *
 * This results in undefined behavior when overflow occurs, i.e. when
 * [checkedAdd] would return `None`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroOps)
 * public fun doctestEntry() {
 *     check(two == one.uncheckedAdd(1))
 * }
 * ```
 *
 * [checkedAdd]: Self.checkedAdd
 */
@JvmName("nonZeroUsizeUncheckedAdd")
public fun NonZero<Usize, NonZeroUsizeInner>.uncheckedAdd(other: Usize): NonZero<Usize, NonZeroUsizeInner> = NonZero.newUnchecked<NonZeroUsizeInner, Usize>(this.get().uncheckedAdd(other))

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroUsize(src: String): Result<NonZero<Usize, NonZeroUsizeInner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixUsize(src, 10u))

/**
 * Same as `self / other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
@JvmName("usizeDivNonZeroUsize")
public operator fun Usize.div(other: NonZero<Usize, NonZeroUsizeInner>): Usize = ((this) / (other.get()))

/**
 * Same as `self /= other.get()`, but because `other` is a `NonZero<_>`,
 * there's never a runtime check for division-by-zero.
 *
 * This operation rounds towards zero, truncating any fractional
 * part of the exact result, and cannot panic.
 */
@JvmName("usizeDivAssignNonZeroUsize")
public fun Usize.divAssign(other: NonZero<Usize, NonZeroUsizeInner>) {
    var selfMut = this
    selfMut = selfMut / other
}

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
@JvmName("usizeRemNonZeroUsize")
public operator fun Usize.rem(other: NonZero<Usize, NonZeroUsizeInner>): Usize = ((this) % (other.get()))

/**
 * This operation satisfies `n % d == n - (n / d) * d`, and cannot panic.
 */
@JvmName("usizeRemAssignNonZeroUsize")
public fun Usize.remAssign(other: NonZero<Usize, NonZeroUsizeInner>) {
    var selfMut = this
    selfMut = selfMut % other
}

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroI8(
    innerValue: Byte,
) : NonZero<Byte, NonZeroI8Inner>(innerValue) {
    public constructor(value: NonZeroI8Inner) : this(value.asInner())
    public companion object {
        public fun new(n: Byte): NonZeroI8? = if (n == 0.toByte()) null else NonZeroI8(n)

        public fun newUnchecked(n: Byte): NonZeroI8 = NonZeroI8(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS6: UInt = 8u

/**
 * The smallest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN6: NonZero<Byte, NonZeroI8Inner> = (NonZero.new<NonZeroI8Inner, Byte>(Byte.MIN_VALUE))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX6: NonZero<Byte, NonZeroI8Inner> = (NonZero.new<NonZeroI8Inner, Byte>(Byte.MAX_VALUE))!!

/**
 * Computes the absolute value of self.
 * for documentation on overflow behavior.
 *
 * # Example
 *
 * ```kotlin
 * check(pos == pos.abs())
 * check(pos == neg.abs())
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.abs(): NonZero<Byte, NonZeroI8Inner> = NonZero.newUnchecked<NonZeroI8Inner, Byte>(this.get().abs())

/**
 * Checked absolute value.
 * Checks for overflow and returns [None] if
 * The result cannot be zero.
 *
 * # Example
 *
 * ```kotlin
 * check(pos == neg.checkedAbs())
 * check(null == min.checkedAbs())
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.checkedAbs(): NonZero<Byte, NonZeroI8Inner>? =
    when (val matchVal = this.get().checkedAbs()) {
        null -> {
            null
        }
        else -> {
            val nz = matchVal
            NonZero.newUnchecked<NonZeroI8Inner, Byte>(nz)
        }
    }

/**
 * Computes the absolute value of self,
 * with overflow information, see
 *
 * # Example
 *
 * ```kotlin
 * check(Pair(pos, false) == pos.overflowingAbs())
 * check(Pair(pos, false) == neg.overflowingAbs())
 * check(Pair(min, true) == min.overflowingAbs())
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.overflowingAbs(): Pair<NonZero<Byte, NonZeroI8Inner>, Boolean> {
    val (nz, flag) = this.get().overflowingAbs()
    return Pair(NonZero.newUnchecked<NonZeroI8Inner, Byte>(nz), flag)
}

/**
 * Saturating absolute value, see
 *
 * # Example
 *
 * ```kotlin
 * check(pos == pos.saturatingAbs())
 * check(pos == neg.saturatingAbs())
 * check(max == min.saturatingAbs())
 * check(max == minPlus.saturatingAbs())
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.saturatingAbs(): NonZero<Byte, NonZeroI8Inner> = NonZero.newUnchecked<NonZeroI8Inner, Byte>(this.get().saturatingAbs())

/**
 * Wrapping absolute value, see
 *
 * # Example
 *
 * ```kotlin
 * check(pos == pos.wrappingAbs())
 * check(pos == neg.wrappingAbs())
 * check(min == min.wrappingAbs())
 * check(max == (-max).wrappingAbs())
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.wrappingAbs(): NonZero<Byte, NonZeroI8Inner> = NonZero.newUnchecked<NonZeroI8Inner, Byte>(this.get().wrappingAbs())

/**
 * Computes the absolute value of self
 * without any wrapping or panicking.
 *
 * # Example
 *
 * ```kotlin
 * check(uPos == iPos.unsignedAbs())
 * check(uPos == iNeg.unsignedAbs())
 * check(uMax == iMin.unsignedAbs())
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.unsignedAbs(): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().unsignedAbs())

/**
 * Returns `true` if `self` is positive and `false` if the
 * number is negative.
 *
 * # Example
 *
 * ```kotlin
 * check(posFive.isPositive())
 * check(!negFive.isPositive())
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.isPositive(): Boolean = this.get().isPositive()

/**
 * Returns `true` if `self` is negative and `false` if the
 * number is positive.
 *
 * # Example
 *
 * ```kotlin
 * check(negFive.isNegative())
 * check(!posFive.isNegative())
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.isNegative(): Boolean = this.get().isNegative()

/**
 * Checked negation. Computes `- self`,
 *
 * # Example
 *
 * ```kotlin
 * check(posFive.checkedNeg() == negFive)
 * check(min.checkedNeg() == null)
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.checkedNeg(): NonZero<Byte, NonZeroI8Inner>? {
    when (val matchVal = this.get().checkedNeg()) {
        null -> {}
        else -> {
            val result = matchVal
            return NonZero.newUnchecked<NonZeroI8Inner, Byte>(result)
        }
    }
    return null
}

/**
 * Checked negation. Computes `- self`, panicking if `self == MIN`.
 *
 * # Panics
 *
 * ## Overflow behavior
 *
 * This function always panics on overflow, regardless of whether
 * overflow checks are enabled.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     check(posSix.strictNeg() == negSix)
 * }
 * ```
 *
 * The following panics because of overflow:
 *
 * ```kotlin
 * @feature(nonzeroStrictOps)
 * public fun doctestEntry() {
 *     min.strictNeg()
 * }
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.strictNeg(): NonZero<Byte, NonZeroI8Inner> = NonZero.newUnchecked<NonZeroI8Inner, Byte>(this.get().strictNeg())

/**
 * Negates self, overflowing if this is equal to the minimum value.
 *
 * for documentation on overflow behavior.
 *
 * # Example
 *
 * ```kotlin
 * check(posFive.overflowingNeg() == Pair(negFive, false))
 * check(min.overflowingNeg() == Pair(min, true))
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.overflowingNeg(): Pair<NonZero<Byte, NonZeroI8Inner>, Boolean> {
    val (result, overflow) = this.get().overflowingNeg()
    return Pair((NonZero.newUnchecked<NonZeroI8Inner, Byte>(result)), overflow)
}

/**
 * Saturating negation. Computes `- self`,
 * instead of overflowing.
 *
 * # Example
 *
 * ```kotlin
 * check(posFive.saturatingNeg() == negFive)
 * check(min.saturatingNeg() == max)
 * check(max.saturatingNeg() == minPlusOne)
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.saturatingNeg(): NonZero<Byte, NonZeroI8Inner> {
    when (val matchVal = this.checkedNeg()) {
        null -> {}
        else -> {
            val result = matchVal
            return result
        }
    }
    return MAX6
}

/**
 * Wrapping (modular) negation. Computes `- self`, wrapping around at the boundary
 * of the type.
 *
 * for documentation on overflow behavior.
 *
 * # Example
 *
 * ```kotlin
 * check(posFive.wrappingNeg() == negFive)
 * check(min.wrappingNeg() == min)
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.wrappingNeg(): NonZero<Byte, NonZeroI8Inner> {
    val result = this.get().wrappingNeg()
    return NonZero.newUnchecked<NonZeroI8Inner, Byte>(result)
}

/**
 * Returns the bit pattern of `self` reinterpreted as an unsigned integer of the same size.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.castUnsigned(): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(this.get().castUnsigned())

/**
 * Clamps this number to a symmetric range centred around zero.
 *
 * The method clamps the number's magnitude (absolute value) to be at most `limit`.
 *
 * This is functionally equivalent to `self.clamp(- limit, limit)`, but is more
 * explicit about the intent.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(clampMagnitude)
 * public fun doctestEntry() {
 *     check(true)
 *     check(true)
 *     check(true)
 *     check(true)
 * }
 * ```
 */
public fun NonZero<Byte, NonZeroI8Inner>.clampMagnitude(limit: NonZero<UByte, NonZeroU8Inner>): NonZero<Byte, NonZeroI8Inner> = NonZero.newUnchecked<NonZeroI8Inner, Byte>(this.get().clampMagnitude(limit.get()))

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+` or `-`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroByte(src: String): Result<NonZero<Byte, NonZeroI8Inner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixByte(src, 10u))

public fun NonZero<Byte, NonZeroI8Inner>.neg(): NonZero<Byte, NonZeroI8Inner> = NonZero.newUnchecked<NonZeroI8Inner, Byte>(this.get().neg())

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroI16(
    innerValue: Short,
) : NonZero<Short, NonZeroI16Inner>(innerValue) {
    public constructor(value: NonZeroI16Inner) : this(value.asInner())
    public companion object {
        public fun new(n: Short): NonZeroI16? = if (n == 0.toShort()) null else NonZeroI16(n)

        public fun newUnchecked(n: Short): NonZeroI16 = NonZeroI16(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS7: UInt = 16u

/**
 * The smallest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN7: NonZero<Short, NonZeroI16Inner> = (NonZero.new<NonZeroI16Inner, Short>(Short.MIN_VALUE))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX7: NonZero<Short, NonZeroI16Inner> = (NonZero.new<NonZeroI16Inner, Short>(Short.MAX_VALUE))!!

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+` or `-`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroShort(src: String): Result<NonZero<Short, NonZeroI16Inner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixShort(src, 10u))

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroI32(
    innerValue: Int,
) : NonZero<Int, NonZeroI32Inner>(innerValue) {
    public constructor(value: NonZeroI32Inner) : this(value.asInner())
    public companion object {
        public fun new(n: Int): NonZeroI32? = if (n == 0) null else NonZeroI32(n)

        public fun newUnchecked(n: Int): NonZeroI32 = NonZeroI32(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS8: UInt = 32u

/**
 * The smallest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN8: NonZero<Int, NonZeroI32Inner> = (NonZero.new<NonZeroI32Inner, Int>(Int.MIN_VALUE))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX8: NonZero<Int, NonZeroI32Inner> = (NonZero.new<NonZeroI32Inner, Int>(Int.MAX_VALUE))!!

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroI64(
    innerValue: Long,
) : NonZero<Long, NonZeroI64Inner>(innerValue) {
    public constructor(value: NonZeroI64Inner) : this(value.asInner())
    public companion object {
        public fun new(n: Long): NonZeroI64? = if (n == 0L) null else NonZeroI64(n)

        public fun newUnchecked(n: Long): NonZeroI64 = NonZeroI64(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS9: UInt = 64u

/**
 * The smallest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN9: NonZero<Long, NonZeroI64Inner> = (NonZero.new<NonZeroI64Inner, Long>(Long.MIN_VALUE))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX9: NonZero<Long, NonZeroI64Inner> = (NonZero.new<NonZeroI64Inner, Long>(Long.MAX_VALUE))!!

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+` or `-`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroLong(src: String): Result<NonZero<Long, NonZeroI64Inner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixLong(src, 10u))

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroI128(
    innerValue: I128,
) : NonZero<I128, NonZeroI128Inner>(innerValue) {
    public constructor(value: NonZeroI128Inner) : this(value.asInner())
    public companion object {
        public fun new(n: I128): NonZeroI128? = if (n == I128.ZERO) null else NonZeroI128(n)

        public fun newUnchecked(n: I128): NonZeroI128 = NonZeroI128(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS10: UInt = 128u

/**
 * The smallest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN10: NonZero<I128, NonZeroI128Inner> = (NonZero.new<NonZeroI128Inner, I128>(I128.MIN_VALUE))!!

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX10: NonZero<I128, NonZeroI128Inner> = (NonZero.new<NonZeroI128Inner, I128>(I128.MAX_VALUE))!!

/**
 * Parses a non-zero integer from a string slice with decimal digits.
 *
 * The characters are expected to be an optional
 * `+` or `-`
 * sign followed by only digits. Leading and trailing non-digit characters (including
 * whitespace) represent an error. Underscores (which are accepted in Rust literals)
 * also represent an error.
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 *
 * Trailing space returns error:
 *
 * ```kotlin
 * import std.num.NonZero; import std.String.FromStr;
 * ```
 */
public fun fromStrNonZeroI128(src: String): Result<NonZero<I128, NonZeroI128Inner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixI128(src, 10u))

/**
 * This enables some memory layout optimization.
 *
 * ```kotlin
 * ```
 *
 * # Layout
 *
 * with the exception that `0` is not a valid instance.
 * including in FFI.
 *
 * Thanks to the [null pointer optimization],
 * are guaranteed to have the same size and alignment:
 *
 * ```kotlin
 * ```
 *
 * # Compile-time creation
 *
 * Since both [Option.unwrap] and [Option.expect] are `const`, it is possible to
 * define a new
 * at compile time via:
 * ```kotlin
 * ```
 */
public class NonZeroIsize(
    innerValue: Isize,
) : NonZero<Isize, NonZeroIsizeInner>(innerValue) {
    public constructor(value: NonZeroIsizeInner) : this(value.asInner())
    public companion object {
        public val BITS: UInt
            get() = Isize.BITS

        public val MIN: NonZeroIsize
            get() = NonZeroIsize(Isize.MIN)

        public val MAX: NonZeroIsize
            get() = NonZeroIsize(Isize.MAX)

        public fun new(n: Isize): NonZeroIsize? = if (n == Isize.ZERO) null else NonZeroIsize(n)

        public fun newUnchecked(n: Isize): NonZeroIsize = NonZeroIsize(n)
    }
}

/**
 * The size of this non-zero integer type in bits.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val BITS11: UInt
    get() = Isize.BITS

/**
 * The smallest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MIN11: NonZero<Isize, NonZeroIsizeInner>
    get() = NonZeroIsize(Isize.MIN)

/**
 * The largest value that can be represented by this non-zero
 * integer type,
 *
 * Note: While most integer types are defined for every whole
 * number between `MIN` and `MAX`, signed non-zero integers are
 * a special case. They have a "gap" at 0.
 *
 * # Examples
 *
 * ```kotlin
 * ```
 */
public val MAX11: NonZero<Isize, NonZeroIsizeInner>
    get() = NonZeroIsize(Isize.MAX)

public fun fromStrNonZeroIsize(src: String): Result<NonZero<Isize, NonZeroIsizeInner>, ParseIntError> = parseNonZeroResult(rustFromStrRadixIsize(src, 10u))
