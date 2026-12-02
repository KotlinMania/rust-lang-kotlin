// port-lint: source iter/range.rs
package io.github.kotlinmania.rustlang.core.iter.range

import io.github.kotlinmania.rustlang.core.I128
import io.github.kotlinmania.rustlang.core.U128
import io.github.kotlinmania.rustlang.core.array.iter.IntoIter
import io.github.kotlinmania.rustlang.core.array.iterNextChunkBack
import io.github.kotlinmania.rustlang.core.ascii.asciichar.AsciiChar
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.cmp.KeyAndValue
import io.github.kotlinmania.rustlang.core.cmp.Ord
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.cmp.Ordering.Equal
import io.github.kotlinmania.rustlang.core.cmp.Ordering.Greater
import io.github.kotlinmania.rustlang.core.cmp.Ordering.Less
import io.github.kotlinmania.rustlang.core.cmp.max
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.convert.num.tryFrom
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.default.default
import io.github.kotlinmania.rustlang.core.iter.adapters.arraychunks.ArrayChunks
import io.github.kotlinmania.rustlang.core.iter.adapters.byrefsized.ByRefSized
import io.github.kotlinmania.rustlang.core.iter.adapters.chain.Chain
import io.github.kotlinmania.rustlang.core.iter.adapters.chain.chain
import io.github.kotlinmania.rustlang.core.iter.adapters.cloned.Cloned
import io.github.kotlinmania.rustlang.core.iter.adapters.copied.Copied
import io.github.kotlinmania.rustlang.core.iter.adapters.cycle.Cycle
import io.github.kotlinmania.rustlang.core.iter.adapters.enumerate.Enumerate
import io.github.kotlinmania.rustlang.core.iter.adapters.filter.Filter
import io.github.kotlinmania.rustlang.core.iter.adapters.filtermap.FilterMap
import io.github.kotlinmania.rustlang.core.iter.adapters.flatten.FlatMap
import io.github.kotlinmania.rustlang.core.iter.adapters.flatten.Flatten
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.Fuse
import io.github.kotlinmania.rustlang.core.iter.adapters.inspect.Inspect
import io.github.kotlinmania.rustlang.core.iter.adapters.intersperse.Intersperse
import io.github.kotlinmania.rustlang.core.iter.adapters.intersperse.IntersperseWith
import io.github.kotlinmania.rustlang.core.iter.adapters.mapwhile.MapWhile
import io.github.kotlinmania.rustlang.core.iter.adapters.mapwindows.MapWindows
import io.github.kotlinmania.rustlang.core.iter.adapters.mapwindows.new
import io.github.kotlinmania.rustlang.core.iter.adapters.peekable.Peekable
import io.github.kotlinmania.rustlang.core.iter.adapters.rev.Rev
import io.github.kotlinmania.rustlang.core.iter.adapters.scan.Scan
import io.github.kotlinmania.rustlang.core.iter.adapters.skip.Skip
import io.github.kotlinmania.rustlang.core.iter.adapters.skipwhile.SkipWhile
import io.github.kotlinmania.rustlang.core.iter.adapters.stepby.StepBy
import io.github.kotlinmania.rustlang.core.iter.adapters.take.Take
import io.github.kotlinmania.rustlang.core.iter.adapters.takewhile.TakeWhile
import io.github.kotlinmania.rustlang.core.iter.adapters.tryProcess
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.Zip
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.zip
import io.github.kotlinmania.rustlang.core.iter.traits.accum.Product
import io.github.kotlinmania.rustlang.core.iter.traits.accum.Sum
import io.github.kotlinmania.rustlang.core.iter.traits.collect.FromIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.iterCompare
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedStep
import io.github.kotlinmania.rustlang.core.mem.AddressableLocal
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.mem.kmCompareValues
import io.github.kotlinmania.rustlang.core.mem.kmPartialCompareValues
import io.github.kotlinmania.rustlang.core.mem.replace
import io.github.kotlinmania.rustlang.core.mem.swap
import io.github.kotlinmania.rustlang.core.net.ipaddr.Ipv4Addr
import io.github.kotlinmania.rustlang.core.net.ipaddr.Ipv6Addr
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedAddUnsigned
import io.github.kotlinmania.rustlang.core.num.checkedSub
import io.github.kotlinmania.rustlang.core.num.checkedSubUnsigned
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU128Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU16Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU32Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU64Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroU8Inner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.MAX
import io.github.kotlinmania.rustlang.core.num.nonzero.MIN
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.overflowingAdd
import io.github.kotlinmania.rustlang.core.num.overflowingAddUnsigned
import io.github.kotlinmania.rustlang.core.num.overflowingSub
import io.github.kotlinmania.rustlang.core.num.overflowingSubUnsigned
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingSub
import io.github.kotlinmania.rustlang.core.num.uncheckedAdd
import io.github.kotlinmania.rustlang.core.num.uncheckedSub
import io.github.kotlinmania.rustlang.core.num.wrappingAdd
import io.github.kotlinmania.rustlang.core.num.wrappingAddUnsigned
import io.github.kotlinmania.rustlang.core.num.wrappingSub
import io.github.kotlinmania.rustlang.core.num.wrappingSubUnsigned
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeFrom
import io.github.kotlinmania.rustlang.core.ops.range.RangeInclusive
import io.github.kotlinmania.rustlang.core.ops.range.isEmpty
import io.github.kotlinmania.rustlang.core.ops.trytrait.ChangeOutputType
import io.github.kotlinmania.rustlang.core.ops.trytrait.FromResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.option.Option
import io.github.kotlinmania.rustlang.core.panicking.AssertKind
import io.github.kotlinmania.rustlang.core.panicking.assertFailed
import io.github.kotlinmania.rustlang.core.ptr.mutptr.len
import io.github.kotlinmania.rustlang.core.ptr.mutptr.read
import io.github.kotlinmania.rustlang.core.ptr.mutptr.wrappingAdd
import io.github.kotlinmania.rustlang.core.ptr.mutptr.wrappingSub
import io.github.kotlinmania.rustlang.core.ptr.mutptr.write
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len
import kotlin.experimental.and
import kotlin.experimental.or

// Safety: This macro must only be used on types that are `Copy` and result in ranges
// which have an exact `sizeHint()` where the upper bound must not be `None`.

// These macros generate `ExactSizeIterator` impls for various range types.
//
// * `ExactSizeIterator.len` is required to always return an exact `Int`,
// so no range can be longer than `Int.MAX`.
// * For integer types in `Range<_>` this is the case for types narrower than or as wide as `Int`.
// For integer types in `RangeInclusive<_>`
// this is the case for types *strictly narrower* than `Int`
// since e.g. `(0 ..= ULong.MAX).len()` would be `ULong.MAX + 1`.

/**
 * Objects that have a notion of *successor* and *predecessor* operations.
 *
 * The *successor* operation moves towards values that compare greater.
 * The *predecessor* operation moves towards values that compare lesser.
 */
public interface Step<T> {
    /**
     * Returns the bounds on the number of *successor* steps required to get from `start` to `end`
     * like [`Iterator.sizeHint`][Iterator.sizeHint].
     *
     * Returns `(Int.MAX, None)` if the number of steps would overflow `Int`, or is infinite.
     *
     * # Invariants
     *
     * For any `a`, `b`, and `n`:
     *
     * * `stepsBetween(a, b) == (n, Some(n))` if and only if `Step.forwardChecked(a, n) == Some(b)`
     * * `stepsBetween(a, b) == (n, Some(n))` if and only if `Step.backwardChecked(b, n) == Some(a)`
     * * `stepsBetween(a, b) == (n, Some(n))` only if `a <= b`
     *   * Corollary: `stepsBetween(a, b) == (0, Some(0))` if and only if `a == b`
     * * `stepsBetween(a, b) == (0, None)` if `a> b`
     */
    public fun stepsBetween(start: T, end: T): Pair<Int, Int?>

    /**
     * Returns the value that would be obtained by taking the *successor*
     * of `self` `count` times.
     *
     * If this would overflow the range of values supported by `Self`, returns `None`.
     *
     * # Invariants
     *
     * For any `a`, `n`, and `m`:
     *
     * * `Step.forwardChecked(a, n).andThen(| x | Step.forwardChecked(x, m)) == Step.forwardChecked(a, m).andThen(| x | Step.forwardChecked(x, n))`
     * * `Step.forwardChecked(a, n).andThen(| x | Step.forwardChecked(x, m)) == try ( Step.forwardChecked(a, n.checkedAdd(m)) )`
     *
     * For any `a` and `n`:
     *
     * * `Step.forwardChecked(a, n) == (0 .. n).tryFold(a, | x, _ | Step.forwardChecked(x, 1))`
     *   * Corollary: `Step.forwardChecked(a, 0) == Some(a)`
     */
    public fun forwardChecked(start: T, count: Int): T?

    /**
     * Returns the value that would be obtained by taking the *successor*
     * of `self` `count` times along with a boolean tracking whether overflow
     * occurred.
     *
     * If this would overflow the range of values supported by `Self`, the
     * value returned is unspecified and should not be relied on, though
     * typically wrapping (modular arithmetic) is the most effective
     * implementation to enable optimizations.
     *
     * # Invariants
     *
     * For any `a`, `n`, and `m`, where no overflow occurs:
     *
     * * `Step.forwardOverflowing(Step.forwardOverflowing(a, n).0, m) == Step.forwardOverflowing(a, n + m)`
     *
     * For any `a` and `n`, where no overflow occurs:
     *
     * * `Step.forwardOverflowing(a, n) == (Step.forwardChecked(a, n).unwrap(), false)`
     *
     * For any `a` and `n`:
     *
     * * `Step.forwardOverflowing(a, n) == (0 .. n).fold((a, false), |(x, y), _ | ( val (s, o) = Step.forwardOverflowing(x, 1); (s, y || o) ))`
     *   * Corollary: `Step.forwardOverflowing(a, 0) == (a, false)`
     */
    public fun forwardOverflowing(start: T, count: Int): Pair<T, Boolean>

    /**
     * Returns the value that would be obtained by taking the *successor*
     * of `self` `count` times.
     *
     * If this would overflow the range of values supported by `Self`,
     * this function is allowed to panic, wrap, or saturate.
     * The suggested behavior is to panic when debug assertions are enabled,
     * and to wrap or saturate otherwise.
     *
     * Unsafe code should not rely on the correctness of behavior after overflow.
     *
     * # Invariants
     *
     * For any `a`, `n`, and `m`, where no overflow occurs:
     *
     * * `Step.forward(Step.forward(a, n), m) == Step.forward(a, n + m)`
     *
     * For any `a` and `n`, where no overflow occurs:
     *
     * * `Step.forwardChecked(a, n) == Some(Step.forward(a, n))`
     * * `Step.forward(a, n) == (0 .. n).fold(a, | x, _ | Step.forward(x, 1))`
     *   * Corollary: `Step.forward(a, 0) == a`
     * * `Step.forward(a, n) >= a`
     * * `Step.backward(Step.forward(a, n), n) == a`
     */
    public fun forward(start: T, count: Int): T

    /**
     * Returns the value that would be obtained by taking the *successor*
     * of `self` `count` times.
     *
     * # Safety
     *
     * It is undefined behavior for this operation to overflow the
     * range of values supported by `Self`. If you cannot guarantee that this
     * will not overflow, use `forward` or `forwardChecked` instead.
     *
     * # Invariants
     *
     * For any `a`:
     *
     * * if there exists `b` such that `b> a`, it is safe to call `Step.forwardUnchecked(a, 1)`
     * * if there exists `b`, `n` such that `stepsBetween(a, b) == Some(n)`,
     *   it is safe to call `Step.forwardUnchecked(a, m)` for any `m <= n`.
     *   * Corollary: `Step.forwardUnchecked(a, 0)` is always safe.
     *
     * For any `a` and `n`, where no overflow occurs:
     *
     * * `Step.forwardUnchecked(a, n)` is equivalent to `Step.forward(a, n)`
     */
    public fun forwardUnchecked(start: T, count: Int): T

    /**
     * Returns the value that would be obtained by taking the *predecessor*
     * of `self` `count` times.
     *
     * If this would overflow the range of values supported by `Self`, returns `None`.
     *
     * # Invariants
     *
     * For any `a`, `n`, and `m`:
     *
     * * `Step.backwardChecked(a, n).andThen(| x | Step.backwardChecked(x, m)) == n.checkedAdd(m).andThen(| x | Step.backwardChecked(a, x))`
     * * `Step.backwardChecked(a, n).andThen(| x | Step.backwardChecked(x, m)) == try ( Step.backwardChecked(a, n.checkedAdd(m)) )`
     *
     * For any `a` and `n`:
     *
     * * `Step.backwardChecked(a, n) == (0 .. n).tryFold(a, | x, _ | Step.backwardChecked(x, 1))`
     *   * Corollary: `Step.backwardChecked(a, 0) == Some(a)`
     */
    public fun backwardChecked(start: T, count: Int): T?

    /**
     * Returns the value that would be obtained by taking the *successor*
     * of `self` `count` times along with a boolean tracking whether overflow
     * occurred.
     *
     * If this would overflow the range of values supported by `Self`, the
     * value returned is unspecified and should not be relied on, though
     * typically wrapping (modular arithmetic) is the most effective
     * implementation to enable optimizations.
     *
     * # Invariants
     *
     * For any `a`, `n`, and `m`, where no overflow occurs:
     *
     * * `Step.backwardOverflowing(Step.backwardOverflowing(a, n).0, m) == Step.backwardOverflowing(a, n + m)`
     *
     * For any `a` and `n`, where no overflow occurs:
     *
     * * `Step.backwardOverflowing(a, n) == (Step.backwardChecked(a, n).unwrap(), false)`
     *
     * For any `a` and `n`:
     *
     * * `Step.backwardOverflowing(a, n) == (0 .. n).fold((a, false), |(x, y), _ | ( val (s, o) = Step.backwardOverflowing(x, 1); (s, y || o) ))`
     *   * Corollary: `Step.backwardOverflowing(a, 0) == (a, false)`
     */
    public fun backwardOverflowing(start: T, count: Int): Pair<T, Boolean>

    /**
     * Returns the value that would be obtained by taking the *predecessor*
     * of `self` `count` times.
     *
     * If this would overflow the range of values supported by `Self`,
     * this function is allowed to panic, wrap, or saturate.
     * The suggested behavior is to panic when debug assertions are enabled,
     * and to wrap or saturate otherwise.
     *
     * Unsafe code should not rely on the correctness of behavior after overflow.
     *
     * # Invariants
     *
     * For any `a`, `n`, and `m`, where no overflow occurs:
     *
     * * `Step.backward(Step.backward(a, n), m) == Step.backward(a, n + m)`
     *
     * For any `a` and `n`, where no overflow occurs:
     *
     * * `Step.backwardChecked(a, n) == Some(Step.backward(a, n))`
     * * `Step.backward(a, n) == (0 .. n).fold(a, | x, _ | Step.backward(x, 1))`
     *   * Corollary: `Step.backward(a, 0) == a`
     * * `Step.backward(a, n) <= a`
     * * `Step.forward(Step.backward(a, n), n) == a`
     */
    public fun backward(start: T, count: Int): T

    /**
     * Returns the value that would be obtained by taking the *predecessor*
     * of `self` `count` times.
     *
     * # Safety
     *
     * It is undefined behavior for this operation to overflow the
     * range of values supported by `Self`. If you cannot guarantee that this
     * will not overflow, use `backward` or `backwardChecked` instead.
     *
     * # Invariants
     *
     * For any `a`:
     *
     * * if there exists `b` such that `b<a`, it is safe to call `Step.backwardUnchecked(a, 1)`
     * * if there exists `b`, `n` such that `stepsBetween(b, a) == (n, Some(n))`,
     *   it is safe to call `Step.backwardUnchecked(a, m)` for any `m <= n`.
     *   * Corollary: `Step.backwardUnchecked(a, 0)` is always safe.
     *
     * For any `a` and `n`, where no overflow occurs:
     *
     * * `Step.backwardUnchecked(a, n)` is equivalent to `Step.backward(a, n)`
     */
    public fun backwardUnchecked(start: T, count: Int): T
}

public fun UByte.Companion.forward(start: UByte, n: Int): UByte {
    if (UByte.forwardChecked(start, n) == null) {
        UByte.MAX_VALUE + 1
    }
    return start.wrappingAdd(n.toUByte())
}

public fun UByte.Companion.backward(start: UByte, n: Int): UByte {
    if (UByte.backwardChecked(start, n) == null) {
        UByte.MIN_VALUE - 1
    }
    return start.wrappingSub(n.toUByte())
}

public fun UByte.Companion.forwardUnchecked(start: UByte, n: Int): UByte = start.uncheckedAdd(n.toUByte())

public fun UByte.Companion.backwardUnchecked(start: UByte, n: Int): UByte = start.uncheckedSub(n.toUByte())

public fun UByte.Companion.stepsBetween(start: UByte, end: UByte): Pair<Int, Int?> =
    if (start <= end) {
        val steps = (end - start).toInt()
        Pair(steps, steps)
    } else {
        Pair(0, null)
    }

public fun UByte.Companion.forwardChecked(start: UByte, n: Int): UByte? =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedAdd(n1.toUByte())
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun UByte.Companion.backwardChecked(start: UByte, n: Int): UByte? =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedSub(n1.toUByte())
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun UByte.Companion.forwardOverflowing(start: UByte, n: Int): Pair<UByte, Boolean> =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingAdd(n1.toUByte())
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingAdd(n.toUByte()), true)
            }
        }
    }

public fun UByte.Companion.backwardOverflowing(start: UByte, n: Int): Pair<UByte, Boolean> =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingSub(n1.toUByte())
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingSub(n.toUByte()), true)
            }
        }
    }

public fun Byte.Companion.forward(start: Byte, n: Int): Byte {
    if (Byte.forwardChecked(start, n) == null) {
        Byte.MAX_VALUE + 1
    }
    return start.wrappingAdd(n.toByte())
}

public fun Byte.Companion.backward(start: Byte, n: Int): Byte {
    if (Byte.backwardChecked(start, n) == null) {
        Byte.MIN_VALUE - 1
    }
    return start.wrappingSub(n.toByte())
}

public fun Byte.Companion.forwardUnchecked(start: Byte, n: Int): Byte = start.checkedAddUnsigned(n.toUByte())!!

public fun Byte.Companion.backwardUnchecked(start: Byte, n: Int): Byte = start.checkedSubUnsigned(n.toUByte())!!

public fun Byte.Companion.stepsBetween(start: Byte, end: Byte): Pair<Int, Int?> =
    if (start <= end) {
        val steps = (end.toInt()).wrappingSub(start.toInt())
        Pair(steps, steps)
    } else {
        Pair(0, null)
    }

public fun Byte.Companion.forwardChecked(start: Byte, n: Int): Byte? =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                val wrapped = start.wrappingAdd(n1.toByte())
                if (wrapped >= start) {
                    wrapped
                } else {
                    null
                }
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun Byte.Companion.backwardChecked(start: Byte, n: Int): Byte? =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                val wrapped = start.wrappingSub(n1.toByte())
                if (wrapped <= start) {
                    wrapped
                } else {
                    null
                }
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun Byte.Companion.forwardOverflowing(start: Byte, n: Int): Pair<Byte, Boolean> =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingAddUnsigned(n1)
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingAddUnsigned(n.toUByte()), true)
            }
        }
    }

public fun Byte.Companion.backwardOverflowing(start: Byte, n: Int): Pair<Byte, Boolean> =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingSubUnsigned(n1)
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingSubUnsigned(n.toUByte()), true)
            }
        }
    }

public fun UShort.Companion.forward(start: UShort, n: Int): UShort {
    if (UShort.forwardChecked(start, n) == null) {
        UShort.MAX_VALUE + 1
    }
    return start.wrappingAdd(n.toUShort())
}

public fun UShort.Companion.backward(start: UShort, n: Int): UShort {
    if (UShort.backwardChecked(start, n) == null) {
        UShort.MIN_VALUE - 1
    }
    return start.wrappingSub(n.toUShort())
}

public fun UShort.Companion.forwardUnchecked(start: UShort, n: Int): UShort = start.uncheckedAdd(n.toUShort())

public fun UShort.Companion.backwardUnchecked(start: UShort, n: Int): UShort = start.uncheckedSub(n.toUShort())

public fun UShort.Companion.stepsBetween(start: UShort, end: UShort): Pair<Int, Int?> =
    if (start <= end) {
        val steps = (end - start).toInt()
        Pair(steps, steps)
    } else {
        Pair(0, null)
    }

public fun UShort.Companion.forwardChecked(start: UShort, n: Int): UShort? =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedAdd(n1.toUShort())
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun UShort.Companion.backwardChecked(start: UShort, n: Int): UShort? =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedSub(n1.toUShort())
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun UShort.Companion.forwardOverflowing(start: UShort, n: Int): Pair<UShort, Boolean> =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingAdd(n1.toUShort())
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingAdd(n.toUShort()), true)
            }
        }
    }

public fun UShort.Companion.backwardOverflowing(start: UShort, n: Int): Pair<UShort, Boolean> =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingSub(n1.toUShort())
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingSub(n.toUShort()), true)
            }
        }
    }

public fun Short.Companion.forward(start: Short, n: Int): Short {
    if (Short.forwardChecked(start, n) == null) {
        Short.MAX_VALUE + 1
    }
    return start.wrappingAdd(n.toShort())
}

public fun Short.Companion.backward(start: Short, n: Int): Short {
    if (Short.backwardChecked(start, n) == null) {
        Short.MIN_VALUE - 1
    }
    return start.wrappingSub(n.toShort())
}

public fun Short.Companion.forwardUnchecked(start: Short, n: Int): Short = start.checkedAddUnsigned(n.toUShort())!!

public fun Short.Companion.backwardUnchecked(start: Short, n: Int): Short = start.checkedSubUnsigned(n.toUShort())!!

public fun Short.Companion.stepsBetween(start: Short, end: Short): Pair<Int, Int?> =
    if (start <= end) {
        val steps = (end.toInt()).wrappingSub(start.toInt())
        Pair(steps, steps)
    } else {
        Pair(0, null)
    }

public fun Short.Companion.forwardChecked(start: Short, n: Int): Short? =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                val wrapped = start.wrappingAdd(n1.toShort())
                if (wrapped >= start) {
                    wrapped
                } else {
                    null
                }
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun Short.Companion.backwardChecked(start: Short, n: Int): Short? =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                val wrapped = start.wrappingSub(n1.toShort())
                if (wrapped <= start) {
                    wrapped
                } else {
                    null
                }
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun Short.Companion.forwardOverflowing(start: Short, n: Int): Pair<Short, Boolean> =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingAddUnsigned(n1)
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingAddUnsigned(n.toUShort()), true)
            }
        }
    }

public fun Short.Companion.backwardOverflowing(start: Short, n: Int): Pair<Short, Boolean> =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingSubUnsigned(n1)
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingSubUnsigned(n.toUShort()), true)
            }
        }
    }

public fun UInt.Companion.forward(start: UInt, n: Int): UInt {
    if (UInt.forwardChecked(start, n) == null) {
        UInt.MAX_VALUE + 1
    }
    return start.wrappingAdd(n.toUInt())
}

public fun UInt.Companion.backward(start: UInt, n: Int): UInt {
    if (UInt.backwardChecked(start, n) == null) {
        UInt.MIN_VALUE - 1
    }
    return start.wrappingSub(n.toUInt())
}

public fun UInt.Companion.forwardUnchecked(start: UInt, n: Int): UInt = start.uncheckedAdd(n.toUInt())

public fun UInt.Companion.backwardUnchecked(start: UInt, n: Int): UInt = start.uncheckedSub(n.toUInt())

public fun UInt.Companion.stepsBetween(start: UInt, end: UInt): Pair<Int, Int?> =
    if (start <= end) {
        val steps = (end - start).toInt()
        Pair(steps, steps)
    } else {
        Pair(0, null)
    }

public fun UInt.Companion.forwardChecked(start: UInt, n: Int): UInt? =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedAdd(n1.toUInt())
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun UInt.Companion.backwardChecked(start: UInt, n: Int): UInt? =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedSub(n1.toUInt())
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun UInt.Companion.forwardOverflowing(start: UInt, n: Int): Pair<UInt, Boolean> =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingAdd(n1.toUInt())
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingAdd(n.toUInt()), true)
            }
        }
    }

public fun UInt.Companion.backwardOverflowing(start: UInt, n: Int): Pair<UInt, Boolean> =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingSub(n1.toUInt())
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingSub(n.toUInt()), true)
            }
        }
    }

public fun Int.Companion.forward(start: Int, n: Int): Int {
    if (Int.forwardChecked(start, n) == null) {
        Int.MAX_VALUE + 1
    }
    return start.wrappingAdd(n)
}

public fun Int.Companion.backward(start: Int, n: Int): Int {
    if (Int.backwardChecked(start, n) == null) {
        Int.MIN_VALUE - 1
    }
    return start.wrappingSub(n)
}

public fun Int.Companion.forwardUnchecked(start: Int, n: Int): Int = start.checkedAddUnsigned(n.toUInt())!!

public fun Int.Companion.backwardUnchecked(start: Int, n: Int): Int = start.checkedSubUnsigned(n.toUInt())!!

public fun Int.Companion.stepsBetween(start: Int, end: Int): Pair<Int, Int?> =
    if (start <= end) {
        val steps = (end).wrappingSub(start)
        Pair(steps, steps)
    } else {
        Pair(0, null)
    }

public fun Int.Companion.forwardChecked(start: Int, n: Int): Int? =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                val wrapped = start.wrappingAdd(n1.toInt())
                if (wrapped >= start) {
                    wrapped
                } else {
                    null
                }
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun Int.Companion.backwardChecked(start: Int, n: Int): Int? =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                val wrapped = start.wrappingSub(n1.toInt())
                if (wrapped <= start) {
                    wrapped
                } else {
                    null
                }
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun Int.Companion.forwardOverflowing(start: Int, n: Int): Pair<Int, Boolean> =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingAddUnsigned(n1)
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingAddUnsigned(n.toUInt()), true)
            }
        }
    }

public fun Int.Companion.backwardOverflowing(start: Int, n: Int): Pair<Int, Boolean> =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingSubUnsigned(n1)
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingSubUnsigned(n.toUInt()), true)
            }
        }
    }

public fun ULong.Companion.forward(start: ULong, n: Int): ULong {
    if (ULong.forwardChecked(start, n) == null) {
        ULong.MAX_VALUE + 1
    }
    return start.wrappingAdd(n.toULong())
}

public fun ULong.Companion.backward(start: ULong, n: Int): ULong {
    if (ULong.backwardChecked(start, n) == null) {
        ULong.MIN_VALUE - 1
    }
    return start.wrappingSub(n.toULong())
}

public fun ULong.Companion.forwardUnchecked(start: ULong, n: Int): ULong = start.uncheckedAdd(n.toULong())

public fun ULong.Companion.backwardUnchecked(start: ULong, n: Int): ULong = start.uncheckedSub(n.toULong())

public fun ULong.Companion.stepsBetween(start: ULong, end: ULong): Pair<Int, Int?> =
    if (start <= end) {
        val steps = (end - start).toInt()
        Pair(steps, steps)
    } else {
        Pair(0, null)
    }

public fun ULong.Companion.forwardChecked(start: ULong, n: Int): ULong? =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedAdd(n1.toULong())
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun ULong.Companion.backwardChecked(start: ULong, n: Int): ULong? =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedSub(n1.toULong())
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun ULong.Companion.forwardOverflowing(start: ULong, n: Int): Pair<ULong, Boolean> =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingAdd(n1.toULong())
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingAdd(n.toULong()), true)
            }
        }
    }

public fun ULong.Companion.backwardOverflowing(start: ULong, n: Int): Pair<ULong, Boolean> =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingSub(n1.toULong())
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingSub(n.toULong()), true)
            }
        }
    }

public fun Long.Companion.forward(start: Long, n: Int): Long {
    if (Long.forwardChecked(start, n) == null) {
        Long.MAX_VALUE + 1
    }
    return start.wrappingAdd(n.toLong())
}

public fun Long.Companion.backward(start: Long, n: Int): Long {
    if (Long.backwardChecked(start, n) == null) {
        Long.MIN_VALUE - 1
    }
    return start.wrappingSub(n.toLong())
}

public fun Long.Companion.forwardUnchecked(start: Long, n: Int): Long = start.checkedAddUnsigned(n.toULong())!!

public fun Long.Companion.backwardUnchecked(start: Long, n: Int): Long = start.checkedSubUnsigned(n.toULong())!!

public fun Long.Companion.stepsBetween(start: Long, end: Long): Pair<Int, Int?> =
    if (start <= end) {
        val steps = (end.toInt()).wrappingSub(start.toInt())
        Pair(steps, steps)
    } else {
        Pair(0, null)
    }

public fun Long.Companion.forwardChecked(start: Long, n: Int): Long? =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                val wrapped = start.wrappingAdd(n1.toLong())
                if (wrapped >= start) {
                    wrapped
                } else {
                    null
                }
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun Long.Companion.backwardChecked(start: Long, n: Int): Long? =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                val wrapped = start.wrappingSub(n1.toLong())
                if (wrapped <= start) {
                    wrapped
                } else {
                    null
                }
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun Long.Companion.forwardOverflowing(start: Long, n: Int): Pair<Long, Boolean> =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingAddUnsigned(n1)
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingAddUnsigned(n.toULong()), true)
            }
        }
    }

public fun Long.Companion.backwardOverflowing(start: Long, n: Int): Pair<Long, Boolean> =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.overflowingSubUnsigned(n1)
            }
            is Result.Err<*, *> -> {
                Pair(start.wrappingSubUnsigned(n.toULong()), true)
            }
        }
    }

public fun U128.Companion.forward(start: U128, n: Int): U128 {
    if (U128.forwardChecked(start, n) == null) {
        U128.MAX_VALUE + 1
    }
    return start.wrappingAdd(U128.fromInt(n))
}

public fun U128.Companion.backward(start: U128, n: Int): U128 {
    if (U128.backwardChecked(start, n) == null) {
        U128.MIN_VALUE - 1
    }
    return start.wrappingSub(U128.fromInt(n))
}

public fun U128.Companion.forwardUnchecked(start: U128, n: Int): U128 = start.uncheckedAdd(U128.fromInt(n))

public fun U128.Companion.backwardUnchecked(start: U128, n: Int): U128 = start.uncheckedSub(U128.fromInt(n))

public fun U128.Companion.stepsBetween(start: U128, end: U128): Pair<Int, Int?> =
    if (start <= end) {
        when (val matchVal = Int.tryFrom(end - start)) {
            is Result.Ok<*, *> -> {
                val steps = matchVal.okValue()
                Pair(steps, steps)
            }
            else -> {
                Pair(Int.MAX_VALUE, null)
            }
        }
    } else {
        Pair(0, null)
    }

public fun U128.Companion.forwardChecked(start: U128, n: Int): U128? = start.checkedAdd(U128.fromInt(n))

public fun U128.Companion.backwardChecked(start: U128, n: Int): U128? = start.checkedSub(U128.fromInt(n))

public fun U128.Companion.forwardOverflowing(start: U128, n: Int): Pair<U128, Boolean> = start.overflowingAdd(U128.fromInt(n))

public fun U128.Companion.backwardOverflowing(start: U128, n: Int): Pair<U128, Boolean> = start.overflowingSub(U128.fromInt(n))

public fun I128.Companion.forward(start: I128, n: Int): I128 {
    if (I128.forwardChecked(start, n) == null) {
        I128.MAX_VALUE + 1
    }
    return start.wrappingAdd(I128.fromInt(n))
}

public fun I128.Companion.backward(start: I128, n: Int): I128 {
    if (I128.backwardChecked(start, n) == null) {
        I128.MIN_VALUE - 1
    }
    return start.wrappingSub(I128.fromInt(n))
}

public fun I128.Companion.forwardUnchecked(start: I128, n: Int): I128 = start.checkedAddUnsigned(U128.fromInt(n)).unwrapUnchecked()

public fun I128.Companion.backwardUnchecked(start: I128, n: Int): I128 = start.checkedSubUnsigned(U128.fromInt(n)).unwrapUnchecked()

public fun I128.Companion.stepsBetween(start: I128, end: I128): Pair<Int, Int?> =
    if (start <= end) {
        when (val matchVal = end.checkedSub(start)) {
            null -> Pair(Int.MAX_VALUE, null)
            else -> {
                val result = matchVal
                when (val matchVal1 = Int.tryFrom(result)) {
                    is Result.Ok<*, *> -> {
                        val steps = matchVal1.okValue()
                        Pair(steps, steps)
                    }
                    else -> {
                        Pair(Int.MAX_VALUE, null)
                    }
                }
            }
        }
    } else {
        Pair(0, null)
    }

public fun I128.Companion.forwardChecked(start: I128, n: Int): I128? = start.checkedAdd(I128.fromInt(n))

public fun I128.Companion.backwardChecked(start: I128, n: Int): I128? = start.checkedSub(I128.fromInt(n))

public fun I128.Companion.forwardOverflowing(start: I128, n: Int): Pair<I128, Boolean> = start.overflowingAddUnsigned(U128.fromInt(n))

public fun I128.Companion.backwardOverflowing(start: I128, n: Int): Pair<I128, Boolean> = start.overflowingSubUnsigned(U128.fromInt(n))

public fun stepForwardUncheckedNonZeroUByte(start: NonZero<UByte, NonZeroU8Inner>, n: Int): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(start.get().uncheckedAdd(n.toUByte()))

public fun stepBackwardUncheckedNonZeroUByte(start: NonZero<UByte, NonZeroU8Inner>, n: Int): NonZero<UByte, NonZeroU8Inner> = NonZero.newUnchecked<NonZeroU8Inner, UByte>(start.get().uncheckedSub(n.toUByte()))

public fun stepForwardNonZeroUByte(start: NonZero<UByte, NonZeroU8Inner>, n: Int): NonZero<UByte, NonZeroU8Inner> {
    if (NonZero.forwardChecked(start, n) == null) {
        UByte.MAX_VALUE + 1u.toUByte()
    }
    return start.saturatingAdd(n.toUByte())
}

public fun stepBackwardNonZeroUByte(start: NonZero<UByte, NonZeroU8Inner>, n: Int): NonZero<UByte, NonZeroU8Inner> {
    if (NonZero.backwardChecked(start, n) == null) {
        UByte.MIN_VALUE - 1u.toUByte()
    }
    return (NonZero.new<NonZeroU8Inner, UByte>(start.get().saturatingSub(n.toUByte())) ?: NonZero.MIN)
}

public fun stepForwardOverflowingNonZeroUByte(start: NonZero<UByte, NonZeroU8Inner>, n: Int): Pair<NonZero<UByte, NonZeroU8Inner>, Boolean> =
    when (val matchVal = Step.forwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MAX, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepBackwardOverflowingNonZeroUByte(start: NonZero<UByte, NonZeroU8Inner>, n: Int): Pair<NonZero<UByte, NonZeroU8Inner>, Boolean> =
    when (val matchVal = Step.backwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MIN, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepStepsBetweenNonZeroUByte(start: NonZero<UByte, NonZeroU8Inner>, end: NonZero<UByte, NonZeroU8Inner>): Pair<Int, Int?> =
    if (start <= end) {
        when (val matchVal = Int.tryFrom(end.get() - start.get())) {
            is Result.Ok<*, *> -> {
                val steps = matchVal.okValue()
                Pair(steps, steps)
            }
            else -> {
                Pair(Int.MAX_VALUE, null)
            }
        }
    } else {
        Pair(0, null)
    }

public fun stepForwardCheckedNonZeroUByte(start: NonZero<UByte, NonZeroU8Inner>, n: Int): NonZero<UByte, NonZeroU8Inner>? =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedAdd(n1)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepBackwardCheckedNonZeroUByte(start: NonZero<UByte, NonZeroU8Inner>, n: Int): NonZero<UByte, NonZeroU8Inner>? =
    run {
        val matchVal = UByte.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.get().checkedSub(n1)?.let(NonZero::new)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepForwardUncheckedNonZeroUShort(start: NonZero<UShort, NonZeroU16Inner>, n: Int): NonZero<UShort, NonZeroU16Inner> = NonZero.newUnchecked<NonZeroU16Inner, UShort>(start.get().uncheckedAdd(n.toUShort()))

public fun stepBackwardUncheckedNonZeroUShort(start: NonZero<UShort, NonZeroU16Inner>, n: Int): NonZero<UShort, NonZeroU16Inner> = NonZero.newUnchecked<NonZeroU16Inner, UShort>(start.get().uncheckedSub(n.toUShort()))

public fun stepForwardNonZeroUShort(start: NonZero<UShort, NonZeroU16Inner>, n: Int): NonZero<UShort, NonZeroU16Inner> {
    if (NonZero.forwardChecked(start, n) == null) {
        UShort.MAX_VALUE + 1u.toUShort()
    }
    return start.saturatingAdd(n.toUShort())
}

public fun stepBackwardNonZeroUShort(start: NonZero<UShort, NonZeroU16Inner>, n: Int): NonZero<UShort, NonZeroU16Inner> {
    if (NonZero.backwardChecked(start, n) == null) {
        UShort.MIN_VALUE - 1u.toUShort()
    }
    return (NonZero.new<NonZeroU16Inner, UShort>(start.get().saturatingSub(n.toUShort())) ?: NonZero.MIN)
}

public fun stepForwardOverflowingNonZeroUShort(start: NonZero<UShort, NonZeroU16Inner>, n: Int): Pair<NonZero<UShort, NonZeroU16Inner>, Boolean> =
    when (val matchVal = Step.forwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MAX, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepBackwardOverflowingNonZeroUShort(start: NonZero<UShort, NonZeroU16Inner>, n: Int): Pair<NonZero<UShort, NonZeroU16Inner>, Boolean> =
    when (val matchVal = Step.backwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MIN, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepStepsBetweenNonZeroUShort(start: NonZero<UShort, NonZeroU16Inner>, end: NonZero<UShort, NonZeroU16Inner>): Pair<Int, Int?> =
    if (start <= end) {
        when (val matchVal = Int.tryFrom(end.get() - start.get())) {
            is Result.Ok<*, *> -> {
                val steps = matchVal.okValue()
                Pair(steps, steps)
            }
            else -> {
                Pair(Int.MAX_VALUE, null)
            }
        }
    } else {
        Pair(0, null)
    }

public fun stepForwardCheckedNonZeroUShort(start: NonZero<UShort, NonZeroU16Inner>, n: Int): NonZero<UShort, NonZeroU16Inner>? =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedAdd(n1)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepBackwardCheckedNonZeroUShort(start: NonZero<UShort, NonZeroU16Inner>, n: Int): NonZero<UShort, NonZeroU16Inner>? =
    run {
        val matchVal = UShort.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.get().checkedSub(n1)?.let(NonZero::new)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepForwardUncheckedNonZeroUInt(start: NonZero<UInt, NonZeroU32Inner>, n: Int): NonZero<UInt, NonZeroU32Inner> = NonZero.newUnchecked<NonZeroU32Inner, UInt>(start.get().uncheckedAdd(n.toUInt()))

public fun stepBackwardUncheckedNonZeroUInt(start: NonZero<UInt, NonZeroU32Inner>, n: Int): NonZero<UInt, NonZeroU32Inner> = NonZero.newUnchecked<NonZeroU32Inner, UInt>(start.get().uncheckedSub(n.toUInt()))

public fun stepForwardNonZeroUInt(start: NonZero<UInt, NonZeroU32Inner>, n: Int): NonZero<UInt, NonZeroU32Inner> {
    if (NonZero.forwardChecked(start, n) == null) {
        UInt.MAX_VALUE + 1u
    }
    return start.saturatingAdd(n.toUInt())
}

public fun stepBackwardNonZeroUInt(start: NonZero<UInt, NonZeroU32Inner>, n: Int): NonZero<UInt, NonZeroU32Inner> {
    if (NonZero.backwardChecked(start, n) == null) {
        UInt.MIN_VALUE - 1u
    }
    return (NonZero.new<NonZeroU32Inner, UInt>(start.get().saturatingSub(n.toUInt())) ?: NonZero.MIN)
}

public fun stepForwardOverflowingNonZeroUInt(start: NonZero<UInt, NonZeroU32Inner>, n: Int): Pair<NonZero<UInt, NonZeroU32Inner>, Boolean> =
    when (val matchVal = Step.forwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MAX, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepBackwardOverflowingNonZeroUInt(start: NonZero<UInt, NonZeroU32Inner>, n: Int): Pair<NonZero<UInt, NonZeroU32Inner>, Boolean> =
    when (val matchVal = Step.backwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MIN, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepStepsBetweenNonZeroUInt(start: NonZero<UInt, NonZeroU32Inner>, end: NonZero<UInt, NonZeroU32Inner>): Pair<Int, Int?> =
    if (start <= end) {
        when (val matchVal = Int.tryFrom(end.get() - start.get())) {
            is Result.Ok<*, *> -> {
                val steps = matchVal.okValue()
                Pair(steps, steps)
            }
            else -> {
                Pair(Int.MAX_VALUE, null)
            }
        }
    } else {
        Pair(0, null)
    }

public fun stepForwardCheckedNonZeroUInt(start: NonZero<UInt, NonZeroU32Inner>, n: Int): NonZero<UInt, NonZeroU32Inner>? =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedAdd(n1)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepBackwardCheckedNonZeroUInt(start: NonZero<UInt, NonZeroU32Inner>, n: Int): NonZero<UInt, NonZeroU32Inner>? =
    run {
        val matchVal = UInt.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.get().checkedSub(n1)?.let(NonZero::new)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepForwardUncheckedNonZeroULong(start: NonZero<ULong, NonZeroU64Inner>, n: Int): NonZero<ULong, NonZeroU64Inner> = NonZero.newUnchecked<NonZeroU64Inner, ULong>(start.get().uncheckedAdd(n.toULong()))

public fun stepBackwardUncheckedNonZeroULong(start: NonZero<ULong, NonZeroU64Inner>, n: Int): NonZero<ULong, NonZeroU64Inner> = NonZero.newUnchecked<NonZeroU64Inner, ULong>(start.get().uncheckedSub(n.toULong()))

public fun stepForwardNonZeroULong(start: NonZero<ULong, NonZeroU64Inner>, n: Int): NonZero<ULong, NonZeroU64Inner> {
    if (NonZero.forwardChecked(start, n) == null) {
        ULong.MAX_VALUE + 1uL
    }
    return start.saturatingAdd(n.toULong())
}

public fun stepBackwardNonZeroULong(start: NonZero<ULong, NonZeroU64Inner>, n: Int): NonZero<ULong, NonZeroU64Inner> {
    if (NonZero.backwardChecked(start, n) == null) {
        ULong.MIN_VALUE - 1uL
    }
    return (NonZero.new<NonZeroU64Inner, ULong>(start.get().saturatingSub(n.toULong())) ?: NonZero.MIN)
}

public fun stepForwardOverflowingNonZeroULong(start: NonZero<ULong, NonZeroU64Inner>, n: Int): Pair<NonZero<ULong, NonZeroU64Inner>, Boolean> =
    when (val matchVal = Step.forwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MAX, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepBackwardOverflowingNonZeroULong(start: NonZero<ULong, NonZeroU64Inner>, n: Int): Pair<NonZero<ULong, NonZeroU64Inner>, Boolean> =
    when (val matchVal = Step.backwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MIN, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepStepsBetweenNonZeroULong(start: NonZero<ULong, NonZeroU64Inner>, end: NonZero<ULong, NonZeroU64Inner>): Pair<Int, Int?> =
    if (start <= end) {
        when (val matchVal = Int.tryFrom(end.get() - start.get())) {
            is Result.Ok<*, *> -> {
                val steps = matchVal.okValue()
                Pair(steps, steps)
            }
            else -> {
                Pair(Int.MAX_VALUE, null)
            }
        }
    } else {
        Pair(0, null)
    }

public fun stepForwardCheckedNonZeroULong(start: NonZero<ULong, NonZeroU64Inner>, n: Int): NonZero<ULong, NonZeroU64Inner>? =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedAdd(n1)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepBackwardCheckedNonZeroULong(start: NonZero<ULong, NonZeroU64Inner>, n: Int): NonZero<ULong, NonZeroU64Inner>? =
    run {
        val matchVal = ULong.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.get().checkedSub(n1)?.let(NonZero::new)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepForwardUncheckedNonZeroInt(start: NonZero<Int, NonZeroUsizeInner>, n: Int): NonZero<Int, NonZeroUsizeInner> = NonZero.newUnchecked<NonZeroUsizeInner, Int>(start.get().uncheckedAdd(n))

public fun stepBackwardUncheckedNonZeroInt(start: NonZero<Int, NonZeroUsizeInner>, n: Int): NonZero<Int, NonZeroUsizeInner> = NonZero.newUnchecked<NonZeroUsizeInner, Int>(start.get().uncheckedSub(n))

public fun stepForwardNonZeroInt(start: NonZero<Int, NonZeroUsizeInner>, n: Int): NonZero<Int, NonZeroUsizeInner> {
    if (NonZero.forwardChecked(start, n) == null) {
        Int.MAX_VALUE + 1
    }
    return start.saturatingAdd(n)
}

public fun stepBackwardNonZeroInt(start: NonZero<Int, NonZeroUsizeInner>, n: Int): NonZero<Int, NonZeroUsizeInner> {
    if (NonZero.backwardChecked(start, n) == null) {
        0 - 1
    }
    return (NonZero.new<NonZeroUsizeInner, Int>(start.get().saturatingSub(n)) ?: NonZero.MIN)
}

public fun stepForwardOverflowingNonZeroInt(start: NonZero<Int, NonZeroUsizeInner>, n: Int): Pair<NonZero<Int, NonZeroUsizeInner>, Boolean> =
    when (val matchVal = Step.forwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MAX, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepBackwardOverflowingNonZeroInt(start: NonZero<Int, NonZeroUsizeInner>, n: Int): Pair<NonZero<Int, NonZeroUsizeInner>, Boolean> =
    when (val matchVal = Step.backwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MIN, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepStepsBetweenNonZeroInt(start: NonZero<Int, NonZeroUsizeInner>, end: NonZero<Int, NonZeroUsizeInner>): Pair<Int, Int?> =
    if (start <= end) {
        when (val matchVal = Int.tryFrom(end.get() - start.get())) {
            is Result.Ok<*, *> -> {
                val steps = matchVal.okValue()
                Pair(steps, steps)
            }
            else -> {
                Pair(Int.MAX_VALUE, null)
            }
        }
    } else {
        Pair(0, null)
    }

public fun stepForwardCheckedNonZeroInt(start: NonZero<Int, NonZeroUsizeInner>, n: Int): NonZero<Int, NonZeroUsizeInner>? =
    run {
        val matchVal = Int.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.checkedAdd(n1)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepBackwardCheckedNonZeroInt(start: NonZero<Int, NonZeroUsizeInner>, n: Int): NonZero<Int, NonZeroUsizeInner>? =
    run {
        val matchVal = Int.tryFrom(n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                val n1 = matchVal.okValue()
                start.get().checkedSub(n1)?.let(NonZero::new)
            }
            is Result.Err<*, *> -> {
                null
            }
        }
    }

public fun stepForwardUncheckedNonZeroU128(start: NonZero<U128, NonZeroU128Inner>, n: Int): NonZero<U128, NonZeroU128Inner> = NonZero.newUnchecked<NonZeroU128Inner, U128>(start.get().uncheckedAdd(U128.fromInt(n)))

public fun stepBackwardUncheckedNonZeroU128(start: NonZero<U128, NonZeroU128Inner>, n: Int): NonZero<U128, NonZeroU128Inner> = NonZero.newUnchecked<NonZeroU128Inner, U128>(start.get().uncheckedSub(U128.fromInt(n)))

public fun stepForwardNonZeroU128(start: NonZero<U128, NonZeroU128Inner>, n: Int): NonZero<U128, NonZeroU128Inner> {
    if (NonZero.forwardChecked(start, n) == null) {
        U128.MAX_VALUE + U128(0x0uL, 0x1uL)
    }
    return start.saturatingAdd(U128.fromInt(n))
}

public fun stepBackwardNonZeroU128(start: NonZero<U128, NonZeroU128Inner>, n: Int): NonZero<U128, NonZeroU128Inner> {
    if (NonZero.backwardChecked(start, n) == null) {
        U128.MIN_VALUE - U128(0x0uL, 0x1uL)
    }
    return (NonZero.new<NonZeroU128Inner, U128>(start.get().saturatingSub(U128.fromInt(n))) ?: NonZero.MIN)
}

public fun stepForwardOverflowingNonZeroU128(start: NonZero<U128, NonZeroU128Inner>, n: Int): Pair<NonZero<U128, NonZeroU128Inner>, Boolean> =
    when (val matchVal = Step.forwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MAX, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepBackwardOverflowingNonZeroU128(start: NonZero<U128, NonZeroU128Inner>, n: Int): Pair<NonZero<U128, NonZeroU128Inner>, Boolean> =
    when (val matchVal = Step.backwardChecked(start, n)) {
        null -> {
            Pair(NonZero.MIN, true)
        }
        else -> {
            val s = matchVal
            Pair(s, false)
        }
    }

public fun stepStepsBetweenNonZeroU128(start: NonZero<U128, NonZeroU128Inner>, end: NonZero<U128, NonZeroU128Inner>): Pair<Int, Int?> =
    if (start <= end) {
        when (val matchVal = Int.tryFrom(end.get() - start.get())) {
            is Result.Ok<*, *> -> {
                val steps = matchVal.okValue()
                Pair(steps, steps)
            }
            else -> {
                Pair(Int.MAX_VALUE, null)
            }
        }
    } else {
        Pair(0, null)
    }

public fun stepForwardCheckedNonZeroU128(start: NonZero<U128, NonZeroU128Inner>, n: Int): NonZero<U128, NonZeroU128Inner>? = start.checkedAdd(U128.fromInt(n))

public fun stepBackwardCheckedNonZeroU128(start: NonZero<U128, NonZeroU128Inner>, n: Int): NonZero<U128, NonZeroU128Inner>? = start.get().checkedSub(U128.fromInt(n))?.let(NonZero::new)

public fun Char.Companion.stepsBetween(start: Char, end: Char): Pair<Int, Int?> {
    val start1 = start.code.toUInt()
    val end1 = end.code.toUInt()
    return if (start1 <= end1) {
        val count = end1 - start1
        if (start1 < 0xD800u && 0xE000u <= end1) {
            when (val matchVal = Int.tryFrom(count - 0x800u)) {
                is Result.Ok<*, *> -> {
                    val steps = matchVal.okValue()
                    Pair(steps, steps)
                }
                else -> {
                    Pair(Int.MAX_VALUE, null)
                }
            }
        } else {
            when (val matchVal1 = Int.tryFrom(count)) {
                is Result.Ok<*, *> -> {
                    val steps1 = matchVal1.okValue()
                    Pair(steps1, steps1)
                }
                else -> {
                    Pair(Int.MAX_VALUE, null)
                }
            }
        }
    } else {
        Pair(0, null)
    }
}

public fun Char.Companion.forwardChecked(start: Char, count: Int): Char? {
    val start1 = start.code.toUInt()
    var res = (Step.forwardChecked(start1, count) ?: return null)
    if (start1 < 0xD800u && 0xD800 <= res) {
        res = (Step.forwardChecked(res, 0x800) ?: return null)
    }
    return if (res <= Char.MAX_VALUE.toUInt()) {
        // SAFETY: res is a valid unicode scalar
        // (below 0x110000 and not in 0xD800..0xE000)
        res.toInt().toChar()
    } else {
        null
    }
}

public fun Char.Companion.backwardChecked(start: Char, count: Int): Char? {
    val start1 = start.code.toUInt()
    var res = (Step.backwardChecked(start1, count) ?: return null)
    if (start1 >= 0xE000u && 0xE000 > res) {
        res = (Step.backwardChecked(res, 0x800) ?: return null)
    }
    // SAFETY: res is a valid unicode scalar
    // (below 0x110000 and not in 0xD800..0xE000)
    return res.toInt().toChar()
}

// Note: These char overflowing implementations were chosen for
// code simplicity. Alternative impls were examined, and some
// yielded marginally simpler assembly, but none resulted in the same
// loop -> arithmetic optimizations seen with the bare integers.
public fun Char.Companion.forwardOverflowing(start: Char, count: Int): Pair<Char, Boolean> =
    when (val matchVal = Step.forwardChecked(start, count)) {
        null -> {
            Pair(Char.MAX, true)
        }
        else -> {
            val c = matchVal
            Pair(c, false)
        }
    }

public fun Char.Companion.backwardOverflowing(start: Char, count: Int): Pair<Char, Boolean> =
    when (val matchVal = Step.backwardChecked(start, count)) {
        null -> {
            Pair(Char.MIN, true)
        }
        else -> {
            val c = matchVal
            Pair(c, false)
        }
    }

public fun Char.Companion.forwardUnchecked(start: Char, count: Int): Char {
    val start1 = start.code.toUInt()
    // SAFETY: the caller must guarantee that this doesn't overflow
    // the range of values for a char.
    var res = Step.forwardUnchecked(start1, count)
    if (start1 < 0xD800u && 0xD800 <= res) {
        // SAFETY: the caller must guarantee that this doesn't overflow
        // the range of values for a char.
        res = Step.forwardUnchecked(res, 0x800)
    }
    // SAFETY: because of the previous contract, this is guaranteed
    // by the caller to be a valid char.
    return res.toInt().toChar()
}

public fun Char.Companion.backwardUnchecked(start: Char, count: Int): Char {
    val start1 = start.code.toUInt()
    // SAFETY: the caller must guarantee that this doesn't overflow
    // the range of values for a char.
    var res = Step.backwardUnchecked(start1, count)
    if (start1 >= 0xE000u && 0xE000 > res) {
        // SAFETY: the caller must guarantee that this doesn't overflow
        // the range of values for a char.
        res = Step.backwardUnchecked(res, 0x800)
    }
    // SAFETY: because of the previous contract, this is guaranteed
    // by the caller to be a valid char.
    return res.toInt().toChar()
}

public fun stepStepsBetweenAsciiChar(start: AsciiChar, end: AsciiChar): Pair<Int, Int?> = Step.stepsBetween(start.toU8(), end.toU8())

public fun stepForwardCheckedAsciiChar(start: AsciiChar, count: Int): AsciiChar? {
    val end = (Step.forwardChecked(start.toU8(), count) ?: return null)
    return AsciiChar.fromU8(end)
}

public fun stepBackwardCheckedAsciiChar(start: AsciiChar, count: Int): AsciiChar? {
    val end = (Step.backwardChecked(start.toU8(), count) ?: return null)
    // SAFETY: Values below that of a valid ASCII character are also valid ASCII
    return AsciiChar.fromU8Unchecked(end)
}

public fun stepForwardOverflowingAsciiChar(start: AsciiChar, count: Int): Pair<AsciiChar, Boolean> {
    val (s, o) = (start.toInt()).overflowingAdd(count)
    val ret = s and (AsciiChar.MAX.toInt())
    // SAFETY: Clamped to [0, MAX], must be valid ASCII
    return Pair(AsciiChar.fromU8Unchecked(ret.toUByte()), o || ret < s)
}

public fun stepBackwardOverflowingAsciiChar(start: AsciiChar, count: Int): Pair<AsciiChar, Boolean> {
    val (s, o) = (start.toInt()).overflowingSub(count)
    val ret = s and (AsciiChar.MAX.toInt())
    // SAFETY: Clamped to [0, MAX], must be valid ASCII
    return Pair(AsciiChar.fromU8Unchecked(ret.toUByte()), o || ret < s)
}

public fun stepForwardUncheckedAsciiChar(start: AsciiChar, count: Int): AsciiChar {
    // SAFETY: Caller asserts that result is a valid ASCII character,
    // and therefore it is a valid u8.
    val end = Step.forwardUnchecked(start.toU8(), count)
    // SAFETY: Caller asserts that result is a valid ASCII character.
    return AsciiChar.fromU8Unchecked(end)
}

public fun stepBackwardUncheckedAsciiChar(start: AsciiChar, count: Int): AsciiChar {
    // SAFETY: Caller asserts that result is a valid ASCII character,
    // and therefore it is a valid u8.
    val end = Step.backwardUnchecked(start.toU8(), count)
    // SAFETY: Caller asserts that result is a valid ASCII character.
    return AsciiChar.fromU8Unchecked(end)
}

public fun stepStepsBetweenIpv4Addr(start: Ipv4Addr, end: Ipv4Addr): Pair<Int, Int?> = UInt.stepsBetween(start.toBits(), end.toBits())

public fun stepForwardCheckedIpv4Addr(start: Ipv4Addr, count: Int): Ipv4Addr? = UInt.forwardChecked(start.toBits(), count).map(Ipv4Addr::fromBits)

public fun stepBackwardCheckedIpv4Addr(start: Ipv4Addr, count: Int): Ipv4Addr? = UInt.backwardChecked(start.toBits(), count).map(Ipv4Addr::fromBits)

public fun stepForwardOverflowingIpv4Addr(start: Ipv4Addr, count: Int): Pair<Ipv4Addr, Boolean> {
    val (s, o) = UInt.forwardOverflowing(start.toBits(), count)
    return Pair(Ipv4Addr.fromBits(s), o)
}

public fun stepBackwardOverflowingIpv4Addr(start: Ipv4Addr, count: Int): Pair<Ipv4Addr, Boolean> {
    val (s, o) = UInt.backwardOverflowing(start.toBits(), count)
    return Pair(Ipv4Addr.fromBits(s), o)
}

public fun stepForwardUncheckedIpv4Addr(start: Ipv4Addr, count: Int): Ipv4Addr {
    // SAFETY: Since u32 and Ipv4Addr are losslessly convertible,
    // this is as safe as the u32 version.
    return Ipv4Addr.fromBits(UInt.forwardUnchecked(start.toBits(), count))
}

public fun stepBackwardUncheckedIpv4Addr(start: Ipv4Addr, count: Int): Ipv4Addr {
    // SAFETY: Since u32 and Ipv4Addr are losslessly convertible,
    // this is as safe as the u32 version.
    return Ipv4Addr.fromBits(UInt.backwardUnchecked(start.toBits(), count))
}

public fun stepStepsBetweenIpv6Addr(start: Ipv6Addr, end: Ipv6Addr): Pair<Int, Int?> = U128.stepsBetween(start.toBits(), end.toBits())

public fun stepForwardCheckedIpv6Addr(start: Ipv6Addr, count: Int): Ipv6Addr? = U128.forwardChecked(start.toBits(), count).map(Ipv6Addr::fromBits)

public fun stepBackwardCheckedIpv6Addr(start: Ipv6Addr, count: Int): Ipv6Addr? = U128.backwardChecked(start.toBits(), count).map(Ipv6Addr::fromBits)

public fun stepForwardOverflowingIpv6Addr(start: Ipv6Addr, count: Int): Pair<Ipv6Addr, Boolean> {
    val (s, o) = U128.forwardOverflowing(start.toBits(), count)
    return Pair(Ipv6Addr.fromBits(s), o)
}

public fun stepBackwardOverflowingIpv6Addr(start: Ipv6Addr, count: Int): Pair<Ipv6Addr, Boolean> {
    val (s, o) = U128.backwardOverflowing(start.toBits(), count)
    return Pair(Ipv6Addr.fromBits(s), o)
}

public fun stepForwardUncheckedIpv6Addr(start: Ipv6Addr, count: Int): Ipv6Addr {
    // SAFETY: Since u128 and Ipv6Addr are losslessly convertible,
    // this is as safe as the u128 version.
    return Ipv6Addr.fromBits(U128.forwardUnchecked(start.toBits(), count))
}

public fun stepBackwardUncheckedIpv6Addr(start: Ipv6Addr, count: Int): Ipv6Addr {
    // SAFETY: Since u128 and Ipv6Addr are losslessly convertible,
    // this is as safe as the u128 version.
    return Ipv6Addr.fromBits(U128.backwardUnchecked(start.toBits(), count))
}

/**
 * Specialization implementations for `Range`.
 */
public interface RangeIteratorImpl<out Item> {
    public fun specNext(): Item?

    public fun specNth(n: Int): Item?

    public fun specAdvanceBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>>

    public fun specNextBack(): Item?

    public fun specNthBack(n: Int): Item?

    public fun specAdvanceBackBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>>
}

public fun <A : Step<A>> Range<A>.specNext(): A? =
    if (this.start < this.end) {
        val n = (Step.forwardChecked(this.start.clone(), 1) ?: error("`Step` invariants not upheld"))
        replace(this.start, n)
    } else {
        null
    }

public fun <A : Step<A>> Range<A>.specNth(n: Int): A? {
    when (val matchVal = Step.forwardChecked(this.start.clone(), n)) {
        null -> {}
        else -> {
            val plusN = matchVal
            if (plusN < this.end) {
                this.start = (Step.forwardChecked(plusN.clone(), 1) ?: error("`Step` invariants not upheld"))
                return plusN
            }
        }
    }
    this.start = this.end.clone()
    return null
}

public fun <A : Step<A>> Range<A>.specAdvanceBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
    val steps = Step.stepsBetween(this.start, this.end)
    val available = (steps.second ?: steps.first)
    val taken = available.min(n)
    this.start = (Step.forwardChecked(this.start.clone(), taken) ?: error("`Step` invariants not upheld"))
    return run {
        val optRecv0 = NonZero.new<NonZeroUsizeInner, Int>(n - taken)
        val optDefault0 = Result.Ok<Unit, NonZero<Int, NonZeroUsizeInner>>(Unit)
        if (optRecv0 != null) optRecv0.let({ Result.Err(it) }) else optDefault0
    }
}

public fun <A : Step<A>> Range<A>.specNextBack(): A? =
    if (this.start < this.end) {
        this.end = (Step.backwardChecked(this.end.clone(), 1) ?: error("`Step` invariants not upheld"))
        this.end.clone()
    } else {
        null
    }

public fun <A : Step<A>> Range<A>.specNthBack(n: Int): A? {
    when (val matchVal = Step.backwardChecked(this.end.clone(), n)) {
        null -> {}
        else -> {
            val minusN = matchVal
            if (minusN > this.start) {
                this.end = (Step.backwardChecked(minusN, 1) ?: error("`Step` invariants not upheld"))
                return this.end.clone()
            }
        }
    }
    this.end = this.start.clone()
    return null
}

public fun <A : Step<A>> Range<A>.specAdvanceBackBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
    val steps = Step.stepsBetween(this.start, this.end)
    val available = (steps.second ?: steps.first)
    val taken = available.min(n)
    this.end = (Step.backwardChecked(this.end.clone(), taken) ?: error("`Step` invariants not upheld"))
    return run {
        val optRecv1 = NonZero.new<NonZeroUsizeInner, Int>(n - taken)
        val optDefault1 = Result.Ok<Unit, NonZero<Int, NonZeroUsizeInner>>(Unit)
        if (optRecv1 != null) optRecv1.let({ Result.Err(it) }) else optDefault1
    }
}

public fun <A : Step<A>> Range<A>.next(): A? = this.specNext()

public fun <A : Step<A>> Range<A>.sizeHint(): Pair<Int, Int?> =
    if (this.start < this.end) {
        Step.stepsBetween(this.start, this.end)
    } else {
        Pair(0, 0)
    }

public fun <A : Step<A>> Range<A>.count(): Int =
    if (this.start < this.end) {
        (Step.stepsBetween(this.start, this.end).second ?: error("count overflowed usize"))
    } else {
        0
    }

public fun <A : Step<A>> Range<A>.nth(n: Int): A? = this.specNth(n)

public fun <A : Step<A>> Range<A>.last(): A? = this.nextBack()

public fun <A : Step<A>> Range<A>.min(): A? = this.next()

public fun <A : Step<A>> Range<A>.max(): A? = this.nextBack()

public fun <A : Step<A>> Range<A>.isSorted(): Boolean = true

public fun <A : Step<A>> Range<A>.advanceBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> = this.specAdvanceBy(n)

public fun <A : Step<A>> Range<A>.iteratorGetUnchecked(idx: Int): A {
    // SAFETY: The TrustedRandomAccess contract requires that callers only pass an index
    // that is in bounds.
    // Additionally Self: TrustedRandomAccess is only implemented for Copy types
    // which means even repeated reads of the same index would be safe.
    return Step.forwardUnchecked(this.start.clone(), idx)
}

/**
 * Advances the iterator and returns an array containing the next `N` values.
 *
 * If there are not enough elements to fill the array then `Err` is returned
 * containing an iterator over the remaining elements.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     var iter = "lorem".chars()
 *     check(iter.nextChunk().unwrap() == listOf('l', 'o'))
 *     // N is inferred as 2
 *     check(iter.nextChunk().unwrap() == listOf('r', 'e', 'm'))
 *     // N is inferred as 3
 *     check(iter.nextChunk(4).unwrapErr().asSlice() == listOf())
 *     // N is explicitly 4
 * }
 * ```
 *
 * Split a string and get the first three items.
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     val quote = "not all those who wander are lost"
 *     val (first, second, third) = quote.splitWhitespace().nextChunk().unwrap()
 *     check(first == "not")
 *     check(second == "all")
 *     check(third == "those")
 * }
 * ```
 */
public fun <A : Step<A>> Range<A>.nextChunk(n: Int = 0): Result<List<A>, IntoIter<A>> = iterNextChunk(this, n)

/**
 * Creates an iterator starting at the same point, but stepping by
 * the given amount at each iteration.
 *
 * Note 1: The first element of the iterator will always be returned,
 * regardless of the step given.
 *
 * Note 2: The time at which ignored elements are pulled is not fixed.
 * `StepBy` behaves like the sequence `self.next()`, `self.nth(step - 1)`,
 * `self.nth(step - 1)`, …, but is also free to behave like the sequence
 * `advanceNAndReturnFirst(self, step)`,
 * `advanceNAndReturnFirst(self, step)`, …
 * Which way is used may change for some iterators for performance reasons.
 * The second way will advance the iterator earlier and may consume more items.
 *
 * `advanceNAndReturnFirst` is the equivalent of:
 * ```kotlin
 * fun <Item, I> advanceNAndReturnFirst(iter: I, n: Int): Item? where I : Iterator<Item> {
 *     val next = iter.next()
 *     if (n > 1) {
 *         iter.nth(n - 2)
 *     }
 *     return next
 * }
 * ```
 *
 * # Panics
 *
 * The method will panic if the given step is `0`.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(0, 1, 2, 3, 4, 5)
 * var iter = a.intoIter().stepBy(2)
 * check(iter.next() == 0)
 * check(iter.next() == 2)
 * check(iter.next() == 4)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> Range<A>.stepBy(step: Int): StepBy<Range<A>> = StepBy.new(this, step)

/**
 * Takes two iterators and creates a new iterator over both in sequence.
 *
 * `chain()` will return a new iterator which will first iterate over
 * values from the first iterator and then over values from the second
 * iterator.
 *
 * In other words, it links two iterators together, in a chain. 🔗
 *
 * [once] is commonly used to adapt a single value into a chain of
 * other kinds of iteration.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val s1 = "abc".chars()
 * val s2 = "def".chars()
 * var iter = s1.chain(s2)
 * check(iter.next() == 'a')
 * check(iter.next() == 'b')
 * check(iter.next() == 'c')
 * check(iter.next() == 'd')
 * check(iter.next() == 'e')
 * check(iter.next() == 'f')
 * check(iter.next() == null)
 * ```
 *
 * Since the argument to `chain()` uses [IntoIterator], we can pass
 * anything that can be converted into an [Iterator], not just an
 * [Iterator] itself. For example, arrays (`[T]`) implement
 * [IntoIterator], and so can be passed to `chain()` directly:
 *
 * ```kotlin
 * val a1 = listOf(1, 2, 3)
 * val a2 = listOf(4, 5, 6)
 * var iter = a1.intoIter().chain(a2)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == 3)
 * check(iter.next() == 4)
 * check(iter.next() == 5)
 * check(iter.next() == 6)
 * check(iter.next() == null)
 * ```
 *
 * If you work with Windows API, you may wish to convert [OsStr] to `List<UShort>`:
 *
 * ```kotlin
 * import std.os.windows.ffi.OsStrExt
 *
 * fun osStrToUtf16(s: OsStr): List<UShort> {
 *     return s.encodeWide().chain(listOf(0)).toMutableList()
 * }
 * ```
 *
 * [OsStr]: ../../std/ffi/struct.OsStr.html
 */
public fun <A : Step<A>, U> Range<A>.chain(other: U): Chain<Range<A>, IntoIter> where U : Iterable<A> = Chain.new(this, other.iterator())

/**
 * Zips up' two iterators into a single iterator of pairs.
 *
 * `zip()` returns a new iterator that will iterate over two other
 * iterators, returning a tuple where the first element comes from the
 * first iterator, and the second element comes from the second iterator.
 *
 * In other words, it zips two iterators together, into a single one.
 *
 * If either iterator returns [None], [next] from the zipped iterator
 * will return [None].
 * If the zipped iterator has no more elements to return then each further attempt to advance
 * it will first try to advance the first iterator at most one time and if it still yielded an item
 * try to advance the second iterator at most one time.
 *
 * To `undo` the result of zipping up two iterators, see [unzip].
 *
 * [unzip]: Iterator.unzip
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val s1 = "abc".chars()
 * val s2 = "def".chars()
 * var iter = (s1.zip(s2))
 * check(iter.next() == Pair('a', 'd'))
 * check(iter.next() == Pair('b', 'e'))
 * check(iter.next() == Pair('c', 'f'))
 * check(iter.next() == null)
 * ```
 *
 * Since the argument to `zip()` uses [IntoIterator], we can pass
 * anything that can be converted into an [Iterator], not just an
 * [Iterator] itself. For example, arrays (`[T]`) implement
 * [IntoIterator], and so can be passed to `zip()` directly:
 *
 * ```kotlin
 * val a1 = listOf(1, 2, 3)
 * val a2 = listOf(4, 5, 6)
 * var iter = (a1.intoIter().zip(a2))
 * check(iter.next() == Pair(1, 4))
 * check(iter.next() == Pair(2, 5))
 * check(iter.next() == Pair(3, 6))
 * check(iter.next() == null)
 * ```
 *
 * `zip()` is often used to zip an infinite iterator to a finite one.
 * This works because the finite iterator will eventually return [None],
 * ending the zipper. Zipping with `(0 ..)` can look a lot like [enumerate]:
 *
 * ```kotlin
 * val enumerate = "foo".chars().enumerate().collect()
 * val zipper = ((0 until Int.MAX_VALUE).zip("foo".chars())).collect()
 * check(Pair(0, 'f') == enumerate[0])
 * check(Pair(0, 'f') == zipper[0])
 * check(Pair(1, 'o') == enumerate[1])
 * check(Pair(1, 'o') == zipper[1])
 * check(Pair(2, 'o') == enumerate[2])
 * check(Pair(2, 'o') == zipper[2])
 * ```
 *
 * If both iterators have roughly equivalent syntax, it may be more readable to use [zip]:
 *
 * ```kotlin
 * import std.iter.zip
 *
 * val a = listOf(1, 2, 3)
 * val b = listOf(2, 3, 4)
 * var zipped = zip(a.intoIter().map({ x -> x * 2 }).skip(1), b.intoIter().map({ x -> x * 2 }).skip(1))
 * check(zipped.next() == Pair(4, 6))
 * check(zipped.next() == Pair(6, 8))
 * check(zipped.next() == null)
 * ```
 *
 * compared to:
 *
 * ```kotlin
 * var zipped = (a.intoIter().map({ x -> x * 2 }).skip(1).zip(b.intoIter().map({ x -> x * 2 }).skip(1)))
 * ```
 *
 * [enumerate]: Iterator.enumerate
 * [next]: Iterator.next
 */
public fun <A : Step<A>, U> Range<A>.zip(other: U): Zip<Range<A>, IntoIter> = Zip.new(this, other.iterator())

/**
 * Creates a new iterator which places a copy of `separator` between items
 * of the original iterator.
 *
 * Specifically on fused iterators, it is guaranteed that the new iterator
 * places a copy of `separator` between *adjacent* `Some(_)` items. For non-fused iterators,
 * it is guaranteed that [intersperse] will create a new iterator that places a copy
 * of `separator` between `Some(_)` items, particularly just right before the subsequent
 * `Some(_)` item.
 *
 * For example, consider the following non-fused iterator:
 *
 * ```text
 * Some(1) -> Some(2) -> None -> Some(3) -> Some(4) -> ...
 * ```
 *
 * If this non-fused iterator were to be interspersed with `0`,
 * then the interspersed iterator will produce:
 *
 * ```text
 * Some(1) -> Some(0) -> Some(2) -> None -> Some(0) -> Some(3) -> Some(0) ->
 * Some(4) -> ...
 * ```
 *
 * In case `separator` does not implement [Clone] or needs to be
 * computed every time, use [intersperseWith].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     var a = listOf(0, 1, 2).intoIter().intersperse(100)
 *     check(a.next() == 0)
 *     // The first element from `a`.
 *     check(a.next() == 100)
 *     // The separator.
 *     check(a.next() == 1)
 *     // The next element from `a`.
 *     check(a.next() == 100)
 *     // The separator.
 *     check(a.next() == 2)
 *     // The last element from `a`.
 *     check(a.next() == null)
 *     // The iterator is finished.
 * }
 * ```
 *
 * `intersperse` can be very useful to join an iterator's items using a common element:
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     val words = listOf("Hello", "World", "!")
 *     val hello: String = ArrayDeque(words).intersperse(" ").joinToString("")
 *     check(hello == "Hello World !")
 * }
 * ```
 *
 * [intersperse]: Iterator.intersperse
 * [intersperseWith]: Iterator.intersperseWith
 */
public fun <A : Step<A>> Range<A>.intersperse(separator: A): Intersperse<Range<A>> = Intersperse.new(this, separator)

/**
 * Creates a new iterator which places an item generated by `separator`
 * between items of the original iterator.
 *
 * Specifically on fused iterators, it is guaranteed that the new iterator
 * places an item generated by `separator` between adjacent `Some(_)` items.
 * For non-fused iterators, it is guaranteed that [intersperseWith] will
 * create a new iterator that places an item generated by `separator` between `Some(_)`
 * items, particularly just right before the subsequent `Some(_)` item.
 *
 * For example, consider the following non-fused iterator:
 *
 * ```text
 * Some(1) -> Some(2) -> None -> Some(3) -> Some(4) -> ...
 * ```
 *
 * If this non-fused iterator were to be interspersed with a `separator` closure
 * that returns `0` repeatedly, the interspersed iterator will produce:
 *
 * ```text
 * Some(1) -> Some(0) -> Some(2) -> None -> Some(0) -> Some(3) -> Some(0) ->
 * Some(4) -> ...
 * ```
 *
 * The `separator` closure will be called exactly once each time an item
 * is placed between two adjacent items from the underlying iterator;
 * specifically, the closure is not called if the underlying iterator yields
 * less than two items and after the last item is yielded.
 *
 * If the iterator's item implements [Clone], it may be easier to use
 * [intersperse].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     open class NotClone(public var value: Int) {
 *         public var field0: Int
 *             get() = value
 *             set(v) {
 *                 value = v
 *             }
 *     }
 *     val v = listOf(NotClone(0), NotClone(1), NotClone(2))
 *     var it = v.intoIter().intersperseWith({ NotClone(99) })
 *     check(it.next() == NotClone(0))
 *     // The first element from `v`.
 *     check(it.next() == NotClone(99))
 *     // The separator.
 *     check(it.next() == NotClone(1))
 *     // The next element from `v`.
 *     check(it.next() == NotClone(99))
 *     // The separator.
 *     check(it.next() == NotClone(2))
 *     // The last element from `v`.
 *     check(it.next() == null)
 *     // The iterator is finished.
 * }
 * ```
 *
 * `intersperseWith` can be used in situations where the separator needs
 * to be computed:
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     val src = ArrayDeque(listOf("Hello", "to", "all", "people", "!!")).copied()
 *     // The closure mutably borrows its context to generate an item.
 *     var happyEmojis = ArrayDeque(listOf(" ❤️ ", " 😀 "))
 *     val separator = { (happyEmojis.removeFirstOrNull() ?: " 🦀 ") }
 *     val result = src.intersperseWith(separator).joinToString("")
 *     check(result == "Hello ❤️ to 😀 all 🦀 people 🦀 !!")
 * }
 * ```
 * [intersperse]: Iterator.intersperse
 * [intersperseWith]: Iterator.intersperseWith
 */
public fun <A : Step<A>> Range<A>.intersperseWith(separator: () -> A): IntersperseWith<Range<A>, () -> A> = IntersperseWith.new(this, separator)

/**
 * Takes a closure and creates an iterator which calls that closure on each
 * element.
 *
 * `map()` transforms one iterator into another, by means of its argument:
 * something that implements [FnMut]. It produces a new iterator which
 * calls this closure on each element of the original iterator.
 *
 * If you are good at thinking in types, you can think of `map()` like this:
 * If you have an iterator that gives you elements of some type `A`, and
 * you want an iterator of some other type `B`, you can use `map()`,
 * passing a closure that takes an `A` and returns a `B`.
 *
 * `map()` is conceptually similar to a [forLoop] loop. However, as `map()` is
 * lazy, it is best used when you're already working with other iterators.
 * If you're doing some sort of looping for a side effect, it's considered
 * more idiomatic to use [forLoop] than `map()`.
 *
 * [forLoop]: ../../book/ch03-05-control-flow.html#looping-through-a-collection-with-for
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.iter().map({ x -> 2 * x })
 * check(iter.next() == 2)
 * check(iter.next() == 4)
 * check(iter.next() == 6)
 * check(iter.next() == null)
 * ```
 *
 * If you're doing some sort of side effect, prefer [forLoop] to `map()`:
 *
 * ```kotlin
 * // don't do this:
 * (0 until 5).map({ x -> println("$x") })
 * // it won't even execute, as it is lazy. Rust will warn you about this.
 * // Instead, use a for-loop:
 * for (x in 0 until 5) {
 *     println("$x")
 * }
 * ```
 */
public fun <A : Step<A>, B> Range<A>.map(f: (A) -> B): Map<Range<A>, (A) -> B> = Map.new(this, f)

/**
 * Calls a closure on each element of an iterator.
 *
 * This is equivalent to using a [forLoop] loop on the iterator, although
 * `break` and `continue` are not possible from a closure. It's generally
 * more idiomatic to use a `for` loop, but `forEach` may be more legible
 * when processing items at the end of longer iterator chains. In some
 * cases `forEach` may also be faster than a loop, because it will use
 * internal iteration on adapters like `Chain`.
 *
 * [forLoop]: ../../book/ch03-05-control-flow.html#looping-through-a-collection-with-for
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.sync.mpsc.channel
 *
 * val (tx, rx) = channel()
 * (0 until 5).map({ x -> x * 2 + 1 }).forEach({ x -> tx.send(x).unwrap() })
 * val v = rx.iter().collect()
 * check(v == mutableListOf(1, 3, 5, 7, 9))
 * ```
 *
 * For such a small example, a `for` loop may be cleaner, but `forEach`
 * might be preferable to keep a functional style with longer iterators:
 *
 * ```kotlin
 * (0 until 5).flatMap({ x -> (x * 100) until (x * 110) }).mapIndexed { index, item -> Pair(index, item) }.filter({ (i, x) -> (i + x) % 3 == 0 }).forEach({ (i, x) -> println("$i:$x") })
 * ```
 */
public fun <A : Step<A>> Range<A>.forEach(f: (A) -> Unit) {
    fun <T> call(f1: (T) -> Unit): (Unit, T) -> Unit = { item -> f1(item) }
    this.fold(Unit, call(f))
}

/**
 * Creates an iterator which uses a closure to determine if an element
 * should be yielded.
 *
 * Given an element the closure must return `true` or `false`. The returned
 * iterator will yield only the elements for which the closure returns
 * `true`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(0, 1, 2)
 * var iter = a.filter({ x -> x.isPositive() })
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * Because the closure passed to `filter()` takes a reference, and many
 * iterators iterate over references, this leads to a possibly confusing
 * situation, where the type of the closure is a double reference:
 *
 * ```kotlin
 * val s = listOf(0, 1, 2)
 * var iter = s.filter({ x -> x > 1 })
 * // needs two *s!
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * It's common to instead use destructuring on the argument to strip away one:
 *
 * ```kotlin
 * val s = listOf(0, 1, 2)
 * var iter = s.filter({ x -> x > 1 })
 * // both & and *
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * or both:
 *
 * ```kotlin
 * val s = listOf(0, 1, 2)
 * var iter = s.filter({ x -> x > 1 })
 * // two &s
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * of these layers.
 *
 * Note that `iter.filter(f).next()` is equivalent to `iter.find(f)`.
 */
public fun <A : Step<A>> Range<A>.filter(predicate: (A) -> Boolean): Filter<Range<A>, (A) -> Boolean> = Filter.new(this, predicate)

/**
 * Creates an iterator that both filters and maps.
 *
 * The returned iterator yields only the `value`s for which the supplied
 * closure returns `Some(value)`.
 *
 * `filterMap` can be used to make chains of [filter] and [map] more
 * concise. The example below shows how a `map().filter().map()` can be
 * shortened to a single call to `filterMap`.
 *
 * [filter]: Iterator.filter
 * [map]: Iterator.map
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf("1", "two", "NaN", "four", "5")
 * var iter = a.mapNotNull({ s -> s.parse().ok() })
 * check(iter.next() == 1)
 * check(iter.next() == 5)
 * check(iter.next() == null)
 * ```
 *
 * Here's the same example, but with [filter] and [map]:
 *
 * ```kotlin
 * val a = listOf("1", "two", "NaN", "four", "5")
 * var iter = a.map({ s -> s.parse() }).filter({ s -> s.isOk() }).map({ s -> s.unwrap() })
 * check(iter.next() == 1)
 * check(iter.next() == 5)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>, B> Range<A>.filterMap(f: (A) -> B?): FilterMap<Range<A>, (A) -> B?> = FilterMap.new(this, f)

/**
 * Creates an iterator which gives the current iteration count as well as
 * the next value.
 *
 * The iterator returned yields pairs `(i, val)`, where `i` is the
 * current index of iteration and `val` is the value returned by the
 * iterator.
 *
 * `enumerate()` keeps its count as a [usize]. If you want to count by a
 * different sized integer, the [zip] function provides similar
 * functionality.
 *
 * # Overflow Behavior
 *
 * The method does no guarding against overflows, so enumerating more than
 * [usize.Max] elements either produces the wrong result or panics. If
 * overflow checks are enabled, a panic is guaranteed.
 *
 * # Panics
 *
 * The returned iterator might panic if the to-be-returned index would
 * overflow a [usize].
 *
 * [zip]: Iterator.zip
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf('a', 'b', 'c')
 * var iter = a.intoIter().mapIndexed { index, item -> Pair(index, item) }
 * check(iter.next() == Pair(0, 'a'))
 * check(iter.next() == Pair(1, 'b'))
 * check(iter.next() == Pair(2, 'c'))
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> Range<A>.enumerate(): Enumerate<Range<A>> = Enumerate.new(this)

/**
 * Creates an iterator which can use the [peek] and [peekMut] methods
 * to look at the next element of the iterator without consuming it. See
 * their documentation for more information.
 *
 * Note that the underlying iterator is still advanced when [peek] or
 * [peekMut] are called for the first time: In order to retrieve the
 * next element, [next] is called on the underlying iterator, hence any
 * side effects (i.e. anything other than fetching the next value) of
 * the [next] method will occur.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val xs = listOf(1, 2, 3)
 * var iter = xs.intoIter().peekable()
 * // peek() lets us see into the future
 * check(iter.peek() == 1)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * // we can peek() multiple times, the iterator won't advance
 * check(iter.peek() == 3)
 * check(iter.peek() == 3)
 * check(iter.next() == 3)
 * // after the iterator is finished, so is peek()
 * check(iter.peek() == null)
 * check(iter.next() == null)
 * ```
 *
 * Using [peekMut] to mutate the next item without advancing the
 * iterator:
 *
 * ```kotlin
 * val xs = listOf(1, 2, 3)
 * var iter = xs.intoIter().peekable()
 * // `peekMut()` lets us see into the future
 * check(iter.peekMut() == RustMutableReference(allocateNativeCell(1, PrimitiveLayouts.I32), PrimitiveLayouts.I32))
 * check(iter.peekMut() == RustMutableReference(allocateNativeCell(1, PrimitiveLayouts.I32), PrimitiveLayouts.I32))
 * check(iter.next() == 1)
 * when (val matchVal = iter.peekMut()) {
 *     null -> {}
 *     else -> {
 *         val p = matchVal
 *         check(p == 2)
 *         // put a value into the iterator
 *         p = 1000
 *     }
 * }
 * // The value reappears as the iterator continues
 * check(iter.collect<Vec>() == mutableListOf(1000, 3))
 * ```
 * [peek]: Peekable.peek
 * [peekMut]: Peekable.peekMut
 * [next]: Iterator.next
 */
public fun <A : Step<A>> Range<A>.peekable(): Peekable<Range<A>> = Peekable.new(this)

/**
 * Creates an iterator that [skip]s elements based on a predicate.
 *
 * [skip]: Iterator.skip
 *
 * `skipWhile()` takes a closure as an argument. It will call this
 * closure on each element of the iterator, and ignore elements
 * until it returns `false`.
 *
 * After `false` is returned, `skipWhile()`s job is over, and the
 * rest of the elements are yielded.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(-1, 0, 1)
 * var iter = ArrayDeque((a).toList()).skipWhile({ x -> x.isNegative() })
 * check(iter.removeFirstOrNull() == 0)
 * check(iter.removeFirstOrNull() == 1)
 * check(iter.removeFirstOrNull() == null)
 * ```
 *
 * Because the closure passed to `skipWhile()` takes a reference, and many
 * iterators iterate over references, this leads to a possibly confusing
 * situation, where the type of the closure argument is a double reference:
 *
 * ```kotlin
 * val s = listOf(-1, 0, 1)
 * var iter = s.iter().skipWhile({ x -> x < 0 })
 * // need two *s!
 * check(iter.next() == 0)
 * check(iter.next() == 1)
 * check(iter.next() == null)
 * ```
 *
 * Stopping after an initial `false`:
 *
 * ```kotlin
 * val a = listOf(-1, 0, 1, -2)
 * var iter = a.intoIter().skipWhile({ x -> x < 0 })
 * check(iter.next() == 0)
 * check(iter.next() == 1)
 * // while this would have been false, since we already got a false,
 * // skipWhile() isn't used any more
 * check(iter.next() == -2)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> Range<A>.skipWhile(predicate: (A) -> Boolean): SkipWhile<Range<A>, (A) -> Boolean> = SkipWhile.new(this, predicate)

/**
 * Creates an iterator that yields elements based on a predicate.
 *
 * `takeWhile()` takes a closure as an argument. It will call this
 * closure on each element of the iterator, and yield elements
 * while it returns `true`.
 *
 * After `false` is returned, `takeWhile()`s job is over, and the
 * rest of the elements are ignored.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(-1, 0, 1)
 * var iter = ArrayDeque((a).toList()).takeWhile({ x -> x.isNegative() })
 * check(iter.removeFirstOrNull() == -1)
 * check(iter.removeFirstOrNull() == null)
 * ```
 *
 * Because the closure passed to `takeWhile()` takes a reference, and many
 * iterators iterate over references, this leads to a possibly confusing
 * situation, where the type of the closure is a double reference:
 *
 * ```kotlin
 * val s = listOf(-1, 0, 1)
 * var iter = s.iter().takeWhile({ x -> x < 0 })
 * // need two *s!
 * check(iter.next() == -1)
 * check(iter.next() == null)
 * ```
 *
 * Stopping after an initial `false`:
 *
 * ```kotlin
 * val a = listOf(-1, 0, 1, -2)
 * var iter = a.intoIter().takeWhile({ x -> x < 0 })
 * check(iter.next() == -1)
 * // We have more elements that are less than zero, but since we already
 * // got a false, takeWhile() ignores the remaining elements.
 * check(iter.next() == null)
 * ```
 *
 * Because `takeWhile()` needs to look at the value in order to see if it
 * should be included or not, consuming iterators will see that it is
 * removed:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3, 4)
 * var iter = a.intoIter()
 * val result: List<Int> = iter.byRef().takeWhile({ n -> n != 3 }).toMutableList()
 * check(result == listOf(1, 2))
 * val result1: List<Int> = iter.toMutableList()
 * check(result1 == listOf(4))
 * ```
 *
 * The `3` is no longer there, because it was consumed in order to see if
 * the iteration should stop, but wasn't placed back into the iterator.
 */
public fun <A : Step<A>> Range<A>.takeWhile(predicate: (A) -> Boolean): TakeWhile<Range<A>, (A) -> Boolean> = TakeWhile.new(this, predicate)

/**
 * Creates an iterator that both yields elements based on a predicate and maps.
 *
 * `mapWhile()` takes a closure as an argument. It will call this
 * closure on each element of the iterator, and yield elements
 * while it returns [`Some`][Some].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(-1, 4, 0, 1)
 * var iter = ArrayDeque((a).toList()).mapWhile({ x -> 16.checkedDiv(x.toInt()) })
 * check(iter.removeFirstOrNull() == -16)
 * check(iter.removeFirstOrNull() == 4)
 * check(iter.removeFirstOrNull() == null)
 * ```
 *
 * Here's the same example, but with [takeWhile] and [map]:
 *
 * [takeWhile]: Iterator.takeWhile
 * [map]: Iterator.map
 *
 * ```kotlin
 * val a = intArrayOf(-1, 4, 0, 1)
 * var iter = a.map({ x -> 16.checkedDiv(x) }).takeWhile({ x -> x != null }).map({ x -> x!! })
 * check(iter.next() == -16)
 * check(iter.next() == 4)
 * check(iter.next() == null)
 * ```
 *
 * Stopping after an initial [None]:
 *
 * ```kotlin
 * val a = listOf(0, 1, 2, -3, 4, 5, -6)
 * val iter = a.intoIter().mapWhile({ x -> UInt.tryFrom(x).ok() })
 * val vec = iter.collect()
 * // We have more elements that could fit in u32 (such as 4, 5), but `mapWhile` returned `None` for `- 3`
 * // (as the `predicate` returned `None`) and `collect` stops at the first `None` encountered.
 * check(vec == listOf(0, 1, 2))
 * ```
 *
 * Because `mapWhile()` needs to look at the value in order to see if it
 * should be included or not, consuming iterators will see that it is
 * removed:
 *
 * ```kotlin
 * val a = listOf(1, 2, -3, 4)
 * var iter = a.intoIter()
 * val result: List<UInt> = iter.byRef().mapWhile({ n -> UInt.tryFrom(n).ok() }).toMutableList()
 * check(result == listOf(1u, 2u))
 * val result1: List<Int> = iter.toMutableList()
 * check(result1 == listOf(4))
 * ```
 *
 * The `- 3` is no longer there, because it was consumed in order to see if
 * the iteration should stop, but wasn't placed back into the iterator.
 *
 * Note that unlike [takeWhile] this iterator is **not** fused.
 * It is also not specified what this iterator returns after the first [None] is returned.
 * If you need a fused iterator, use [fuse].
 *
 * [fuse]: Iterator.fuse
 */
public fun <A : Step<A>, B> Range<A>.mapWhile(predicate: (A) -> B?): MapWhile<Range<A>, (A) -> B?> = MapWhile.new(this, predicate)

/**
 * Creates an iterator that skips the first `n` elements.
 *
 * `skip(n)` skips elements until `n` elements are skipped or the end of the
 * iterator is reached (whichever happens first). After that, all the remaining
 * elements are yielded. In particular, if the original iterator is too short,
 * then the returned iterator is empty.
 *
 * Rather than overriding this method directly, instead override the `nth` method.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().skip(2)
 * check(iter.next() == 3)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> Range<A>.skip(n: Int): Skip<Range<A>> = Skip.new(this, n)

/**
 * Creates an iterator that yields the first `n` elements, or fewer
 * if the underlying iterator ends sooner.
 *
 * `take(n)` yields elements until `n` elements are yielded or the end of
 * the iterator is reached (whichever happens first).
 * The returned iterator is a prefix of length `n` if the original iterator
 * contains at least `n` elements, otherwise it contains all of the
 * (fewer than `n`) elements of the original iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().take(2)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * `take()` is often used with an infinite iterator, to make it finite:
 *
 * ```kotlin
 * var iter = (0 until Int.MAX_VALUE).take(3)
 * check(iter.next() == 0)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * If less than `n` elements are available,
 * `take` will limit itself to the size of the underlying iterator:
 *
 * ```kotlin
 * val v = listOf(1, 2)
 * var iter = v.intoIter().take(5)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * Use [byRef] to take from the iterator without consuming it, and then
 * continue using the original iterator:
 *
 * ```kotlin
 * var words = ArrayDeque(listOf("hello", "world", "of", "Rust"))
 * // Take the first two words.
 * val helloWorld = words.byRef().take(2).collect()
 * check(helloWorld == mutableListOf("hello", "world"))
 * // Collect the rest of the words.
 * // We can only do this because we used `byRef` earlier.
 * val ofRust = words.collect()
 * check(ofRust == mutableListOf("of", "Rust"))
 * ```
 *
 * [byRef]: Iterator.byRef
 */
public fun <A : Step<A>> Range<A>.take(n: Int): Take<Range<A>> = Take.new(this, n)

/**
 * An iterator adapter which, like [fold], holds internal state, but
 * unlike [fold], produces a new iterator.
 *
 * [fold]: Iterator.fold
 *
 * `scan()` takes two arguments: an initial value which seeds the internal
 * state, and a closure with two arguments, the first being a mutable
 * reference to the internal state and the second an iterator element.
 * The closure can assign to the internal state to share state between
 * iterations.
 *
 * On iteration, the closure will be applied to each element of the
 * iterator and the return value from the closure, an [Option], is
 * returned by the `next` method. Thus the closure can return
 * `Some(value)` to yield `value`, or `None` to end the iteration.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3, 4)
 * var iter = a.intoIter().scan(1, closure@{ state, x ->
 *     // each iteration, we'll multiply the state by the element ...
 *     state = state * x
 *     // ... and terminate if the state exceeds 6
 *     if (state > 6) {
 *         return@closure null
 *     }
 *     // ... else yield the negation of the state
 *     -state
 * })
 * check(iter.next() == -1)
 * check(iter.next() == -2)
 * check(iter.next() == -6)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>, St, B> Range<A>.scan(initialState: St, f: (St, A) -> B?): Scan<Range<A>, St, (St, A) -> B?> = Scan.new(this, initialState, f)

/**
 * Creates an iterator that works like map, but flattens nested structure.
 *
 * The [map] adapter is very useful, but only when the closure
 * argument produces values. If it produces an iterator instead, there's
 * an extra layer of indirection. `flatMap()` will remove this extra layer
 * on its own.
 *
 * You can think of `flatMap(f)` as the semantic equivalent
 * of [map]ping, and then [flatten]ing as in `map(f).flatten()`.
 *
 * Another way of thinking about `flatMap()`: [map]s closure returns
 * one item for each element, and `flatMap()`s closure returns an
 * iterator for each element.
 *
 * [map]: Iterator.map
 * [flatten]: Iterator.flatten
 *
 * # Examples
 *
 * ```kotlin
 * val words = listOf("alpha", "beta", "gamma")
 * // chars() returns an iterator
 * val merged: String = words.flatMap({ s -> s.chars() }).joinToString("")
 * check(merged == "alphabetagamma")
 * ```
 */
public fun <A : Step<A>, U> Range<A>.flatMap(f: (A) -> U): FlatMap<Range<A>, U, (A) -> U> = FlatMap.new(this, f)

/**
 * Creates an iterator that flattens nested structure.
 *
 * This is useful when you have an iterator of iterators or an iterator of
 * things that can be turned into iterators and you want to remove one
 * level of indirection.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val data = mutableListOf(mutableListOf(1, 2, 3, 4), mutableListOf(5, 6))
 * val flattened = ArrayDeque(data).flatten().collect()
 * check(flattened == listOf(1, 2, 3, 4, 5, 6))
 * ```
 *
 * Mapping and then flattening:
 *
 * ```kotlin
 * val words = listOf("alpha", "beta", "gamma")
 * // chars() returns an iterator
 * val merged: String = words.map({ s -> s.chars() }).flatten().joinToString("")
 * check(merged == "alphabetagamma")
 * ```
 *
 * You can also rewrite this in terms of [flatMap], which is preferable
 * in this case since it conveys intent more clearly:
 *
 * ```kotlin
 * val words = listOf("alpha", "beta", "gamma")
 * // chars() returns an iterator
 * val merged: String = words.flatMap({ s -> s.chars() }).joinToString("")
 * check(merged == "alphabetagamma")
 * ```
 *
 * Flattening works on any `IntoIterator` type, including `Option` and `Result`:
 *
 * ```kotlin
 * val options = mutableListOf(123, 321, null, 231)
 * val flattenedOptions = ArrayDeque(options).flatten().collect()
 * check(flattenedOptions == listOf(123, 321, 231))
 * val results = mutableListOf(Result.success(123), Result.success(321), Result.failure(456), Result.success(231))
 * val flattenedResults = ArrayDeque(results).flatten().collect()
 * check(flattenedResults == listOf(123, 321, 231))
 * ```
 *
 * Flattening only removes one level of nesting at a time:
 *
 * ```kotlin
 * val d3 = listOf(listOf(listOf(1, 2), listOf(3, 4)), listOf(listOf(5, 6), listOf(7, 8)))
 * val d2 = d3.intoIter().flatten().collect()
 * check(d2 == listOf(listOf(1, 2), listOf(3, 4), listOf(5, 6), listOf(7, 8)))
 * val d1 = d3.intoIter().flatten().flatten().collect()
 * check(d1 == listOf(1, 2, 3, 4, 5, 6, 7, 8))
 * ```
 *
 * Here we see that `flatten()` does not perform a "deep" flatten.
 * Instead, only one level of nesting is removed. That is, if you
 * `flatten()` a three-dimensional array, the result will be
 * two-dimensional and not one-dimensional. To get a one-dimensional
 * structure, you have to `flatten()` again.
 *
 * [flatMap]: Iterator.flatMap
 */
public fun <A : Step<A>> Range<A>.flatten(): Flatten<Range<A>> = Flatten.new(this)

/**
 * Calls the given function `f` for each contiguous window of size `N` over
 * `self` and returns an iterator over the outputs of `f`. Like [slice.windows],
 * the windows during mapping overlap as well.
 *
 * In the following example, the closure is called three times with the
 * arguments `[`a`, `b`]`, `[`b`, `c`]` and `[`c`, `d`]` respectively.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     val strings = "abcd".chars().mapWindows({ param0 -> "$x+$y" }).toMutableList()
 *     check(strings == mutableListOf("a+b", "b+c", "c+d"))
 * }
 * ```
 *
 * Note that the const parameter `N` is usually inferred by the
 * destructured argument in the closure.
 *
 * The returned iterator yields 𝑘 − `N` + 1 items (where 𝑘 is the number of
 * items yielded by `self`). If 𝑘 is less than `N`, this method yields an
 * empty iterator.
 *
 * [slice.windows]: slice.windows
 *
 * # Panics
 *
 * Panics if `N` is zero.
 *
 * # Examples
 *
 * Building the sums of neighboring numbers.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     var it = listOf(1, 3, 8, 1).iter().mapWindows({ param0 -> a + b })
 *     check(it.next() == 4)
 *     // 1 + 3
 *     check(it.next() == 11)
 *     // 3 + 8
 *     check(it.next() == 9)
 *     // 8 + 1
 *     check(it.next() == null)
 * }
 * ```
 *
 * Since the elements in the following example implement `Copy`, we can
 * just copy the array and get an iterator over the windows.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     var it = "ferris".chars().mapWindows({ w: List<Any> -> w })
 *     check(it.next() == listOf('f', 'e', 'r'))
 *     check(it.next() == listOf('e', 'r', 'r'))
 *     check(it.next() == listOf('r', 'r', 'i'))
 *     check(it.next() == listOf('r', 'i', 's'))
 *     check(it.next() == null)
 * }
 * ```
 *
 * You can also use this function to check the sortedness of an iterator.
 * For the simple case, rather use [Iterator.isSorted].
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     var it = floatArrayOf(0.5f, 1.0f, 3.5f, 3.0f, 8.5f, 8.5f, Float.NaN).iter().mapWindows({ param0 -> a <= b })
 *     check(it.next() == true)
 *     // 0.5 <= 1.0
 *     check(it.next() == true)
 *     // 1.0 <= 3.5
 *     check(it.next() == false)
 *     // 3.5 <= 3.0
 *     check(it.next() == true)
 *     // 3.0 <= 8.5
 *     check(it.next() == true)
 *     // 8.5 <= 8.5
 *     check(it.next() == false)
 *     // 8.5 <= NAN
 *     check(it.next() == null)
 * }
 * ```
 *
 * For non-fused iterators, the window is reset after `None` is yielded.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     open class NonFusedIterator(public var state: Int) : Iterable<Int> {
 *         override fun iterator(): Iterator<Int> = object : AbstractIterator<Int>() {
 *             override fun computeNext() {
 *                 when (val v = this@NonFusedIterator.next()) {
 *                     null -> done()
 *                     else -> setNext(v)
 *                 }
 *             }
 *         }
 *
 *         public open fun next(): Int? {
 *             val value = this.state
 *             this.state = this.state + 1
 *             // Skip every 5th number
 *             return if ((value + 1) % 5 == 0) {
 *                 null
 *             } else {
 *                 value
 *             }
 *         }
 *     }
 *     var iter = NonFusedIterator.default()
 *     check(iter.next() == 0)
 *     check(iter.next() == 1)
 *     check(iter.next() == 2)
 *     check(iter.next() == 3)
 *     check(iter.next() == null)
 *     check(iter.next() == 5)
 *     check(iter.next() == 6)
 *     check(iter.next() == 7)
 *     check(iter.next() == 8)
 *     check(iter.next() == null)
 *     check(iter.next() == 10)
 *     check(iter.next() == 11)
 *     var iter1 = NonFusedIterator.default().mapWindows({ arr: List<Any> -> arr })
 *     check(iter1.next() == listOf(0, 1))
 *     check(iter1.next() == listOf(1, 2))
 *     check(iter1.next() == listOf(2, 3))
 *     check(iter1.next() == null)
 *     check(iter1.next() == listOf(5, 6))
 *     check(iter1.next() == listOf(6, 7))
 *     check(iter1.next() == listOf(7, 8))
 *     check(iter1.next() == null)
 *     check(iter1.next() == listOf(10, 11))
 *     check(iter1.next() == listOf(11, 12))
 *     check(iter1.next() == listOf(12, 13))
 *     check(iter1.next() == null)
 * }
 * ```
 */
public fun <A : Step<A>, R> Range<A>.mapWindows(f: (List<A>) -> R, n: Int = 0): MapWindows<Range<A>, (List<A>) -> R> = MapWindows.new(this, f, n)

/**
 * Creates an iterator which ends after the first [None].
 *
 * After an iterator returns [None], future calls may or may not yield
 * [Some] again. `fuse()` adapts an iterator, ensuring that after a
 * [None] is given, it will always return [None] forever.
 *
 * Note that the [Fuse] wrapper is a no-op on iterators that implement
 * the [FusedIterator] trait. `fuse()` may therefore behave incorrectly
 * if the [FusedIterator] trait is improperly implemented.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * ```kotlin
 * // an iterator which alternates between Some and None
 * open class Alternate(public var state: Int) : Iterable<Int> {
 *     override fun iterator(): Iterator<Int> = object : AbstractIterator<Int>() {
 *         override fun computeNext() {
 *             when (val v = this@Alternate.next()) {
 *                 null -> done()
 *                 else -> setNext(v)
 *             }
 *         }
 *     }
 *
 *     public open fun next(): Int? {
 *         val value = this.state
 *         this.state = this.state + 1
 *         // if it's even, Some(i32), else None
 *         return (value % 2 == 0).thenSome(value)
 *     }
 * }
 * var iter = Alternate(state = 0)
 * // we can see our iterator going back and forth
 * check(iter.next() == 0)
 * check(iter.next() == null)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * // however, once we fuse it...
 * var iter1 = iter.fuse()
 * check(iter1.next() == 4)
 * check(iter1.next() == null)
 * // it will always return `None` after the first time.
 * check(iter1.next() == null)
 * check(iter1.next() == null)
 * check(iter1.next() == null)
 * ```
 */
public fun <A : Step<A>> Range<A>.fuse(): Fuse<Range<A>> = Fuse.new(this)

/**
 * Does something with each element of an iterator, passing the value on.
 *
 * When using iterators, you'll often chain several of them together.
 * While working on such code, you might want to check out what's
 * happening at various parts in the pipeline. To do that, insert
 * a call to `inspect()`.
 *
 * It's more common for `inspect()` to be used as a debugging tool than to
 * exist in your final code, but applications may find it useful in certain
 * situations when errors need to be logged before being discarded.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 4, 2, 3)
 * // this iterator sequence is complex.
 * val sum = a.iter().cloned().filter({ x -> x % 2 == 0 }).fold(0, { sum, i -> sum + i })
 * println("$sum")
 * // let's add some inspect() calls to investigate what's happening
 * val sum1 = a.iter().cloned().inspect({ x -> println("about to filter: $x") }).filter({ x -> x % 2 == 0 }).inspect({ x -> println("made it through filter: $x") }).fold(0, { sum1, i -> sum1 + i })
 * println("$sum1")
 * ```
 *
 * This will print:
 *
 * ```text
 * 6
 * about to filter: 1
 * about to filter: 4
 * made it through filter: 4
 * about to filter: 2
 * made it through filter: 2
 * about to filter: 3
 * 6
 * ```
 *
 * Logging errors before discarding them:
 *
 * ```kotlin
 * val lines = listOf("1", "2", "a")
 * val sum: Int = lines.map({ line -> (line.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))) }).inspect({ num ->
 *     when (val matchVal = num) {
 *         is Err -> {
 *             val (e) = matchVal
 *             println("Parsing error: $e")
 *         }
 *         else -> {}
 *     }
 * }).mapNotNull(Result.ok).sum()
 * println("Sum: $sum")
 * ```
 *
 * This will print:
 *
 * ```text
 * Parsing error: invalid digit found in string
 * Sum: 3
 * ```
 */
public fun <A : Step<A>> Range<A>.inspect(f: (A) -> Unit): Inspect<Range<A>, (A) -> Unit> = Inspect.new(this, f)

/**
 * Creates a "by reference" adapter for this instance of `Iterator`.
 *
 * Consuming method calls (direct or indirect calls to `next`)
 * on the "by reference" adapter will consume the original iterator,
 * but ownership-taking methods (those with a `self` parameter)
 * only take ownership of the "by reference" iterator.
 *
 * This is useful for applying ownership-taking methods
 * (such as `take` in the example below)
 * without giving up ownership of the original iterator,
 * so you can use the original iterator afterwards.
 *
 * Uses [`impl.I.Iterator.Sized.Iterator.forLoop.mut.I`](Iterator#impl-Iterator-for-%26mut+I).
 *
 * # Examples
 *
 * ```kotlin
 * var words = ArrayDeque(listOf("hello", "world", "of", "Rust"))
 * // Take the first two words.
 * val helloWorld = words.byRef().take(2).collect()
 * check(helloWorld == mutableListOf("hello", "world"))
 * // Collect the rest of the words.
 * // We can only do this because we used `byRef` earlier.
 * val ofRust = words.collect()
 * check(ofRust == mutableListOf("of", "Rust"))
 * ```
 */
public fun <A : Step<A>> Range<A>.byRef(): Range<A> = this

/**
 * Transforms an iterator into a collection.
 *
 * `collect()` takes ownership of an iterator and produces whichever
 * collection type you request. The iterator itself carries no knowledge of
 * the eventual container; the target collection is chosen entirely by the
 * type you ask `collect()` to return. This makes `collect()` one of the
 * more powerful methods in the standard library, and it shows up in a wide
 * variety of contexts.
 *
 * The most basic pattern in which `collect()` is used is to turn one
 * collection into another. You take a collection, call [iter] on it,
 * do a bunch of transformations, and then `collect()` at the end.
 *
 * `collect()` can also create instances of types that are not typical
 * collections. For example, a [String] can be built from [char]s,
 * and an iterator of [`Result.T.E`][Result] items can be collected
 * into `Result<Collection<T>, E>`. See the examples below for more.
 *
 * Because `collect()` is so general, it can cause problems with type
 * inference. As such, `collect()` is one of the few times you'll see
 * the syntax affectionately known as the `turbofish`: `<>`. This
 * helps the inference algorithm understand specifically which collection
 * you're trying to collect into.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled: List<Int> = a.iter().map({ x -> x * 2 }).toMutableList()
 * check(mutableListOf(2, 4, 6) == doubled)
 * ```
 *
 * Note that we needed the `: List<Int>` on the left-hand side. This is because
 * we could collect into, for example, a [VecDeque.T] instead:
 *
 * [VecDeque.T]: ../../std/collections/struct.VecDeque.html
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled: VecDeque<Int> = a.iter().map({ x -> x * 2 }).collect()
 * check(2 == doubled[0])
 * check(4 == doubled[1])
 * check(6 == doubled[2])
 * ```
 *
 * Using the `turbofish` instead of annotating `doubled`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled = a.iter().map({ x -> x * 2 }).toMutableList()
 * check(mutableListOf(2, 4, 6) == doubled)
 * ```
 *
 * Because `collect()` only cares about what you're collecting into, you can
 * still use a partial type hint, `_`, with the turbofish:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled = a.iter().map({ x -> x * 2 }).collect<Vec>()
 * check(mutableListOf(2, 4, 6) == doubled)
 * ```
 *
 * Using `collect()` to make a [String]:
 *
 * ```kotlin
 * val chars = listOf('g', 'd', 'k', 'k', 'n')
 * val hello: String = chars.intoIter().map({ x -> x.toUByte() }).map({ x -> (x + 1).toInt().toChar() }).joinToString("")
 * check("hello" == hello)
 * ```
 *
 * If you have a list of [`Result.T.E`][Result]s, you can use `collect()` to
 * see if any of them failed:
 *
 * ```kotlin
 * val results = listOf(Result.success(1), Result.failure("nope"), Result.success(3), Result.failure("bad"))
 * val result = results.intoIter().collect()
 * // gives us the first error
 * check(Result.failure("nope") == result)
 * val results1 = listOf(Result.success(1), Result.success(3))
 * val result1 = results1.intoIter().collect()
 * // gives us the list of answers
 * check(Result.success(mutableListOf(1, 3)) == result1)
 * ```
 *
 * [iter]: Iterator.next
 * [String]: ../../std/string/struct.String.html
 * [char]: type@char
 */
public inline fun <A : Step<A>, reified B> Range<A>.collect(): B {
    if (false) {
        val hint = this.sizeHint()
        check(hint.second.isNoneOr({ high -> high >= hint.first })) { "Malformed size_hint $hint" }
    }
    return FromIterator.fromIter(this)
}

/**
 * Fallibly transforms an iterator into a collection, short circuiting if
 * a failure is encountered.
 *
 * `tryCollect()` is a variation of [`collect`][collect] that allows fallible
 * conversions during collection. Its main use case is simplifying conversions from
 * iterators yielding [`Option.T`][Option] into `Option<Collection<T >>`, or similarly for other [Try]
 * types (e.g. [Result]).
 *
 * Importantly, `tryCollect()` doesn't require that the outer [Try] type also implements [FromIterator];
 * only the inner type produced on `Try.Output` must implement it. Concretely,
 * this means that collecting into `ControlFlow<_, List<Int >>` is valid because `List<Int>` implements
 * [FromIterator], even though [ControlFlow] doesn't.
 *
 * Also, if a failure is encountered during `tryCollect()`, the iterator is still valid and
 * may continue to be used, in which case it will continue iterating starting after the element that
 * triggered the failure. See the last example below for an example of how this works.
 *
 * # Examples
 * Successfully collecting an iterator of `Option<Int>` into `Option<List<Int >>`:
 * ```kotlin
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u = mutableListOf(1, 2, 3)
 *     val v = ArrayDeque(u).tryCollect<List<Int>>()
 *     check(v == mutableListOf(1, 2, 3))
 * }
 * ```
 *
 * Failing to collect in the same way:
 * ```kotlin
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u = mutableListOf(1, 2, null, 3)
 *     val v = ArrayDeque(u).tryCollect<List<Int>>()
 *     check(v == null)
 * }
 * ```
 *
 * A similar example, but with `Result`:
 * ```kotlin
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u: List<Result<Int>> = mutableListOf(Result.success(1), Result.success(2), Result.success(3))
 *     val v = ArrayDeque(u).tryCollect<List<Int>>()
 *     check(v == Result.success(mutableListOf(1, 2, 3)))
 *     val u1 = mutableListOf(Result.success(1), Result.success(2), Result.failure(Unit), Result.success(3))
 *     val v1 = ArrayDeque(u1).tryCollect<List<Int>>()
 *     check(v1 == Result.failure(Unit))
 * }
 * ```
 *
 * Finally, even [ControlFlow] works, despite the fact that it
 * doesn't implement [FromIterator]. Note also that the iterator can
 * continue to be used, even if a failure is encountered:
 *
 * ```kotlin
 * import core.ops.controlflow.Break
 * import core.ops.controlflow.Continue
 *
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u = listOf(Continue(1), Continue(2), Break(3), Continue(4), Continue(5))
 *     var it = u.intoIter()
 *     val v = it.tryCollect<Vec>()
 *     check(v == Break(3))
 *     val v1 = it.tryCollect<Vec>()
 *     check(v1 == Continue(mutableListOf(4, 5)))
 * }
 * ```
 *
 * [collect]: Iterator.collect
 */
public fun <Output, Residual, A : Step<A>, B> Range<A>.tryCollect(): ChangeOutputType<A, B> where Residual : Residual<Output, Any?> = tryProcess(ByRefSized(this), { i -> i.collect() })

/**
 * Collects all the items from an iterator into a collection.
 *
 * This method consumes the iterator and adds all its items to the
 * passed collection. The collection is then returned, so the call chain
 * can be continued.
 *
 * This is useful when you already have a collection and want to add
 * the iterator items to it.
 *
 * This method is a convenience method to call [Extend.extend](trait.Extend.html),
 * but instead of being called on a collection, it's called on an iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterCollectInto)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     var vec: List<Int> = mutableListOf(0, 1)
 *     a.iter().map({ x -> x * 2 }).collectInto(vec)
 *     a.iter().map({ x -> x * 10 }).collectInto(vec)
 *     check(vec == mutableListOf(0, 1, 2, 4, 6, 10, 20, 30))
 * }
 * ```
 *
 * `List` can have a manual set capacity to avoid reallocating it:
 *
 * ```kotlin
 * @feature(iterCollectInto)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     var vec: List<Int> = ArrayList(6)
 *     a.iter().map({ x -> x * 2 }).collectInto(vec)
 *     a.iter().map({ x -> x * 10 }).collectInto(vec)
 *     check(6 == vec.capacity())
 *     check(vec == mutableListOf(2, 4, 6, 10, 20, 30))
 * }
 * ```
 *
 * The returned mutable reference can be used to continue the call chain:
 *
 * ```kotlin
 * @feature(iterCollectInto)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     var vec: List<Int> = ArrayList(6)
 *     val count = a.iter().collectInto(vec).iter().count()
 *     check(count == vec.size)
 *     check(vec == mutableListOf(1, 2, 3))
 *     val count1 = a.iter().collectInto(vec).iter().count()
 *     check(count1 == vec.size)
 *     check(vec == mutableListOf(1, 2, 3, 1, 2, 3))
 * }
 * ```
 */
public fun <A : Step<A>, E> Range<A>.collectInto(collection: E): E {
    collection.extend(this)
    return collection
}

/**
 * Consumes an iterator, creating two collections from it.
 *
 * The predicate passed to `partition()` can return `true`, or `false`.
 * `partition()` returns a pair, all of the elements for which it returned
 * `true`, and all of the elements for which it returned `false`.
 *
 * See also [isPartitioned] and [partitionInPlace].
 *
 * [isPartitioned]: Iterator.isPartitioned
 * [partitionInPlace]: Iterator.partitionInPlace
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val (even: Vec, odd: Vec) = a.intoIter().partition({ n -> n % 2 == 0 })
 * check(even == listOf(2))
 * check(odd == listOf(1, 3))
 * ```
 */
public fun <A : Step<A>, B> Range<A>.partition(f: (A) -> Boolean, defaultBFn: () -> B): Pair<B, B> {
    fun <T, B> extend(f1: (T) -> Boolean, left: B, right: B): (Unit, T) -> Unit =
        { x ->
            if (f1(x)) {
                left.extendOne(x)
            } else {
                right.extendOne(x)
            }
        }
    val left: B = defaultBFn()
    val right: B = defaultBFn()
    this.fold(Unit, extend(f, left, right))
    return Pair(left, right)
}

/**
 * Reorders the elements of this iterator *in-place* according to the given predicate,
 * such that all those that return `true` precede all those that return `false`.
 * Returns the number of `true` elements found.
 *
 * The relative order of partitioned items is not maintained.
 *
 * # Current implementation
 *
 * The current algorithm tries to find the first element for which the predicate evaluates
 * to false and the last element for which it evaluates to true, and repeatedly swaps them.
 *
 * Time complexity: *O*(*n*)
 *
 * See also [isPartitioned] and [partition].
 *
 * [isPartitioned]: Iterator.isPartitioned
 * [partition]: Iterator.partition
 *
 * # Examples
 *
 * ```kotlin
 * @feature(iterPartitionInPlace)
 * public fun doctestEntry() {
 *     var a = mutableListOf(1, 2, 3, 4, 5, 6, 7)
 *     // Partition in-place between evens and odds
 *     val i = ArrayDeque(a).partitionInPlace({ n -> n % 2 == 0 })
 *     check(i == 3)
 *     check(a[0 until i].all({ n -> n % 2 == 0 }))
 *     // evens
 *     check(a[i until a.size].all({ n -> n % 2 == 1 }))
 *     // odds
 * }
 * ```
 */
public fun <A : Step<A>, T> Range<A>.partitionInPlace(predicate: (T) -> Boolean): Int {
    fun <T> isFalse(predicate1: (T) -> Boolean, trueCount: RustMutableReference<Int>): (T) -> Boolean {
        val trueCount1 = trueCount
        return { x ->
            val p = predicate1(x)
            (trueCount1).let { targetPlace ->
                var currentValue = targetPlace.read()
                currentValue += ((if (p) 1 else 0))
                targetPlace.write(currentValue)
            }
            !p
        }
    }
    fun <T> isTrue(predicate1: (T) -> Boolean): (T) -> Boolean = { x -> predicate1(x) }
    val localStorageL2372C8 = AddressableLocal(0, PrimitiveLayouts.I32)
    var trueCount by localStorageL2372C8
    while (true) {
        val matchVal = this.indexOf(isFalse(predicate, RustMutableReference(localStorageL2372C8.asMutPtr(), localStorageL2372C8.layout))).takeIf { it >= 0 }
        if (matchVal == null) break
        val head = matchVal
        when (val matchVal1 = this.rfind(isTrue(predicate))) {
            null -> {
                break
            }
            else -> {
                val tail = matchVal1
                swap(head, tail)
                trueCount += 1
            }
        }
    }
    return trueCount
}

/**
 * Checks if the elements of this iterator are partitioned according to the given predicate,
 * such that all those that return `true` precede all those that return `false`.
 *
 * See also [partition] and [partitionInPlace].
 *
 * [partition]: Iterator.partition
 * [partitionInPlace]: Iterator.partitionInPlace
 *
 * # Examples
 *
 * ```kotlin
 * @feature(iterIsPartitioned)
 * public fun doctestEntry() {
 *     check("Iterator".chars().isPartitioned(Char.isUppercase))
 *     check(!"IntoIterator".chars().isPartitioned(Char.isUppercase))
 * }
 * ```
 */
public fun <A : Step<A>> Range<A>.isPartitioned(predicate: (A) -> Boolean): Boolean = this.all(predicate) || !this.any(predicate)

/**
 * An iterator method that applies a function as long as it returns
 * successfully, producing a single, final value.
 *
 * `tryFold()` takes two arguments: an initial value, and a closure with
 * two arguments: an `accumulator`, and an element. The closure either
 * returns successfully, with the value that the accumulator should have
 * for the next iteration, or it returns failure, with an error value that
 * is propagated back to the caller immediately (short-circuiting).
 *
 * The initial value is the value the accumulator will have on the first
 * call. If applying the closure succeeded against every element of the
 * iterator, `tryFold()` returns the final accumulator as success.
 *
 * Folding is useful whenever you have a collection of something, and want
 * to produce a single value from it.
 *
 * # Note to Implementors
 *
 * Several of the other (forward) methods have default implementations in
 * terms of this one, so try to implement this explicitly if it can
 * do something better than the default `for` loop implementation.
 *
 * In particular, try to have this call `tryFold()` on the internal parts
 * from which this iterator is composed. If multiple calls are needed,
 * the `?` operator may be convenient for chaining the accumulator value
 * along, but beware any invariants that need to be upheld before those
 * early returns. This is a `self` method, so iteration needs to be
 * resumable after hitting an error here.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // the checked sum of all of the elements of the array
 * val sum = a.intoIter().tryFold(0, { acc, x -> acc.checkedAdd(x) })
 * check(sum == 6)
 * ```
 *
 * Short-circuiting:
 *
 * ```kotlin
 * val a = listOf(10, 20, 30, 100, 40, 50)
 * var iter = a.intoIter()
 * // This sum overflows when adding the 100 element
 * val sum = iter.tryFold(0, { acc, x -> acc.checkedAdd(x) })
 * check(sum == null)
 * // Because it short-circuited, the remaining elements are still
 * // available through the iterator.
 * check(iter.len() == 2)
 * check(iter.next() == 40)
 * ```
 *
 * While you cannot `break` from a closure, the [ControlFlow] type allows
 * a similar idea:
 *
 * ```kotlin
 * import std.ops.ControlFlow
 *
 * val triangular = (1 until 30).tryFold(0, { prev, x ->
 *     when (val matchVal = prev.checkedAdd(x)) {
 *         null -> {
 *             ControlFlow.Break(prev)
 *         }
 *         else -> {
 *             val next = matchVal
 *             ControlFlow.Continue(next)
 *         }
 *     }
 * })
 * check(triangular == ControlFlow.Break(120))
 * val triangular1 = (1 until 30).tryFold(0uL, { prev, x ->
 *     when (val matchVal = prev.checkedAdd(x)) {
 *         null -> {
 *             ControlFlow.Break(prev)
 *         }
 *         else -> {
 *             val next = matchVal
 *             ControlFlow.Continue(next)
 *         }
 *     }
 * })
 * check(triangular1 == ControlFlow.Continue(435))
 * ```
 */
public fun <Residual, A : Step<A>, B, R> Range<A>.tryFold(init: B, f: (B, A) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?> {
    var accum = init
    while (true) {
        val matchVal = this.next()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryResult = f(accum, x)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    return accum
}

/**
 * An iterator method that applies a fallible function to each item in the
 * iterator, stopping at the first error and returning that error.
 *
 * This can also be thought of as the fallible form of [forEach]
 * or as the stateless version of [tryFold].
 *
 * [forEach]: Iterator.forEach
 * [tryFold]: Iterator.tryFold
 *
 * # Examples
 *
 * ```kotlin
 * import std.fs.rename
 * import std.io.Write
 * import std.io.stdout
 * import std.path.Path
 *
 * val data = listOf("noTea.txt", "staleBread.json", "torrentialRain.png")
 * val res = ArrayDeque(data).tryForEach({ x -> stdout().appendLine("$x") })
 * check(res.isOk())
 * var it = ArrayDeque(data).cloned()
 * val res1 = it.tryForEach({ x -> rename(x, Path.new(x).withExtension("old")) })
 * check(res1.isErr())
 * // It short-circuited, so the remaining items are still in the iterator:
 * check(it.removeFirstOrNull() == "staleBread.json")
 * ```
 *
 * The [ControlFlow] type can be used with this method for the situations
 * in which you'd use `break` and `continue` in a normal loop:
 *
 * ```kotlin
 * import std.ops.ControlFlow
 *
 * val r = (2 until 100).tryForEach(closure@{ x ->
 *     if (323 % x == 0) {
 *         return@closure ControlFlow.Break(x)
 *     }
 *     ControlFlow.Continue(Unit)
 * })
 * check(r == ControlFlow.Break(17))
 * ```
 */
public fun <Residual, A : Step<A>, R> Range<A>.tryForEach(f: (A) -> R): R where R : Try<R, Unit, Residual>, Residual : Residual<Output, Any?> {
    fun <T, R> call(f1: (T) -> R): (Unit, T) -> R = { x -> f1(x) }
    return this.tryFold(Unit, call(f))
}

/**
 * Folds every element into an accumulator by applying an operation,
 * returning the final result.
 *
 * `fold()` takes two arguments: an initial value, and a closure with two
 * arguments: an `accumulator`, and an element. The closure returns the value that
 * the accumulator should have for the next iteration.
 *
 * The initial value is the value the accumulator will have on the first
 * call.
 *
 * After applying this closure to every element of the iterator, `fold()`
 * returns the accumulator.
 *
 * This operation is sometimes called `reduce` or `inject`.
 *
 * Folding is useful whenever you have a collection of something, and want
 * to produce a single value from it.
 *
 * Note: `fold()`, and similar methods that traverse the entire iterator,
 * might not terminate for infinite iterators, even on traits for which a
 * result is determinable in finite time.
 *
 * Note: [reduce] can be used to use the first element as the initial
 * value, if the accumulator type and item type is the same.
 *
 * Note: `fold()` combines elements in a *left-associative* fashion. For associative
 * operators like `+`, the order the elements are combined in is not important, but for non-associative
 * operators like `-` the order will affect the final result.
 * For a *right-associative* version of `fold()`, see [DoubleEndedIterator.rfold].
 *
 * # Note to Implementors
 *
 * Several of the other (forward) methods have default implementations in
 * terms of this one, so try to implement this explicitly if it can
 * do something better than the default `for` loop implementation.
 *
 * In particular, try to have this call `fold()` on the internal parts
 * from which this iterator is composed.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // the sum of all of the elements of the array
 * val sum = a.iter().fold(0, { acc, x -> acc + x })
 * check(sum == 6)
 * ```
 *
 * Let's walk through each step of the iteration here:
 *
 * | element | acc | x | result |
 * |---------|-----|---|--------|
 * |         | 0   |   |        |
 * | 1       | 0   | 1 | 1      |
 * | 2       | 1   | 2 | 3      |
 * | 3       | 3   | 3 | 6      |
 *
 * And so, our final result, `6`.
 *
 * This example demonstrates the left-associative nature of `fold()`:
 * it builds a string, starting with an initial value
 * and continuing with each element from the front until the back:
 *
 * ```kotlin
 * val numbers = listOf(1, 2, 3, 4, 5)
 * val zero = "0".toString()
 * val result = numbers.iter().fold(zero, { acc, x ->
 *     "($acc + $x)"
 * })
 * check(result == "(((((0 + 1) + 2) + 3) + 4) + 5)")
 * ```
 * It's common for people who haven't used iterators a lot to
 * use a `for` loop with a list of things to build up a result. Those
 * can be turned into `fold()`s:
 *
 * [forLoop]: ../../book/ch03-05-control-flow.html#looping-through-a-collection-with-for
 *
 * ```kotlin
 * val numbers = listOf(1, 2, 3, 4, 5)
 * var result = 0
 * // for loop:
 * for (i in numbers) {
 *     result = result + i
 * }
 * // fold:
 * val result2 = numbers.iter().fold(0, { acc, x -> acc + x })
 * // they're the same
 * check(result == result2)
 * ```
 *
 * [reduce]: Iterator.reduce
 */
public fun <A : Step<A>, B> Range<A>.fold(init: B, f: (B, A) -> B): B {
    var accum = init
    while (true) {
        val matchVal = this.next()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

/**
 * Reduces the elements to a single one, by repeatedly applying a reducing
 * operation.
 *
 * If the iterator is empty, returns [None]; otherwise, returns the
 * result of the reduction.
 *
 * The reducing function is a closure with two arguments: an `accumulator`, and an element.
 * For iterators with at least one element, this is the same as [fold]
 * with the first element of the iterator as the initial accumulator value, folding
 * every subsequent element into it.
 *
 * [fold]: Iterator.fold
 *
 * # Example
 *
 * ```kotlin
 * val reduced: Int = (1 until 10).reduce({ acc, e -> acc + e }).unwrapOr(0)
 * check(reduced == 45)
 * // Which is equivalent to doing it with `fold`:
 * val folded: Int = (1 until 10).fold(0, { acc, e -> acc + e })
 * check(reduced == folded)
 * ```
 */
public fun <A : Step<A>> Range<A>.reduce(f: (A, A) -> A): A? {
    val first = (this.next() ?: return null)
    return this.fold(first, f)
}

/**
 * Reduces the elements to a single one by repeatedly applying a reducing operation. If the
 * closure returns a failure, the failure is propagated back to the caller immediately.
 *
 * The return type of this method depends on the return type of the closure. If the closure
 * returns `Result<Self.Item, E>`, then this function will return `Result<Option<Self.Item>,
 * E>`.If the closure returns`Option<Self.Item>`, then this function will return
 * `Option<Option<Self.Item >>`.
 *
 * When called on an empty iterator, this function will return either `Some(None)` or
 * `Ok(None)` depending on the type of the provided closure.
 *
 * For iterators with at least one element, this is essentially the same as calling
 * [tryFold] with the first element of the iterator as the initial accumulator value.
 *
 * [tryFold]: Iterator.tryFold
 *
 * # Examples
 *
 * Safely calculate the sum of a series of numbers:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.option.Option
 *
 * @feature(iteratorTryReduce)
 * public fun doctestEntry() {
 *     val numbers: List<Int> = mutableListOf(10, 20, 5, 23, 0)
 *     val sum = ArrayDeque(numbers).tryReduce({ x, y -> x.checkedAdd(y) })
 *     check((sum).eq(Option.Some<Int?>(58)))
 * }
 * ```
 *
 * Determine when a reduction short circuited:
 *
 * ```kotlin
 * @feature(iteratorTryReduce)
 * public fun doctestEntry() {
 *     val numbers = mutableListOf(1, 2, 3, Int.MAX_VALUE, 4, 5)
 *     val sum = ArrayDeque(numbers).tryReduce({ x, y -> x.checkedAdd(y) })
 *     check(sum == null)
 * }
 * ```
 *
 * Determine when a reduction was not performed because there are no elements:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.option.Option
 *
 * @feature(iteratorTryReduce)
 * public fun doctestEntry() {
 *     val numbers: List<Int> = mutableListOf()
 *     val sum = ArrayDeque(numbers).tryReduce({ x, y -> x.checkedAdd(y) })
 *     check((sum).eq(Option.Some<Any?>(null)))
 * }
 * ```
 *
 * Use a [Result] instead of an [Option]:
 *
 * ```kotlin
 * @feature(iteratorTryReduce)
 * public fun doctestEntry(): Result<Unit> {
 *     val numbers = mutableListOf("1", "2", "3", "4", "5")
 *     val max = ArrayDeque(numbers).tryReduce(closure@{ x, y ->
 *         if ((x.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))).getOrElse { return@closure Result.failure(it) } > (y.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))).getOrElse { return@closure Result.failure(it) }) {
 *             Result.success(x)
 *         } else {
 *             Result.success(y)
 *         }
 *     })
 *     check(max == Result.success("5"))
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun <Residual, A : Step<A>, R> Range<A>.tryReduce(f: (A, A) -> R): ChangeOutputType<R, Output?> where R : Try<R, A, Residual>, Residual : Residual<Output, Any?> {
    val first =
        when (val matchVal = this.next()) {
            null -> {
                return Try.fromOutput(null)
            }
            else -> {
                val i = matchVal
                i
            }
        }
    return when (val matchVal1 = this.tryFold(first, f).branch()) {
        is ControlFlow.Break<*, *> -> {
            val r = matchVal1.cfBreakValue()
            FromResidual.fromResidual(r)
        }
        is ControlFlow.Continue<*, *> -> {
            val i1 = matchVal1.cfContinueValue()
            Try.fromOutput(i1)
        }
    }
}

/**
 * Tests if every element of the iterator matches a predicate.
 *
 * `all()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if they all return
 * `true`, then so does `all()`. If any of them return `false`, it
 * returns `false`.
 *
 * `all()` is short-circuiting; in other words, it will stop processing
 * as soon as it finds a `false`, given that no matter what else happens,
 * the result will also be `false`.
 *
 * An empty iterator returns `true`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().all({ x -> x > 0 }))
 * check(!a.intoIter().all({ x -> x > 2 }))
 * ```
 *
 * Stopping at the first `false`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(!iter.all({ x -> x != 2 }))
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 3)
 * ```
 */
public fun <A : Step<A>> Range<A>.all(f: (A) -> Boolean): Boolean {
    fun <T> check(f1: (T) -> Boolean): (Unit, T) -> ControlFlow<Unit, Unit> =
        { x ->
            if (f1(x)) {
                ControlFlow.Continue(Unit)
            } else {
                ControlFlow.Break(Unit)
            }
        }
    return this.tryFold(Unit, check(f)) == ControlFlow.Continue(Unit)
}

/**
 * Tests if any element of the iterator matches a predicate.
 *
 * `any()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if any of them return
 * `true`, then so does `any()`. If they all return `false`, it
 * returns `false`.
 *
 * `any()` is short-circuiting; in other words, it will stop processing
 * as soon as it finds a `true`, given that no matter what else happens,
 * the result will also be `true`.
 *
 * An empty iterator returns `false`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().any({ x -> x > 0 }))
 * check(!a.intoIter().any({ x -> x > 5 }))
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(iter.any({ x -> x != 2 }))
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 2)
 * ```
 */
public fun <A : Step<A>> Range<A>.any(f: (A) -> Boolean): Boolean {
    fun <T> check(f1: (T) -> Boolean): (Unit, T) -> ControlFlow<Unit, Unit> =
        { x ->
            if (f1(x)) {
                ControlFlow.Break(Unit)
            } else {
                ControlFlow.Continue(Unit)
            }
        }
    return this.tryFold(Unit, check(f)) == ControlFlow.Break(Unit)
}

/**
 * Searches for an element of an iterator that satisfies a predicate.
 *
 * `find()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if any of them return
 * `true`, then `find()` returns [Some]. If they all return
 * `false`, it returns [None].
 *
 * `find()` is short-circuiting; in other words, it will stop processing
 * as soon as the closure returns `true`.
 *
 * Because `find()` takes a reference, and many iterators iterate over
 * references, this leads to a possibly confusing situation where the
 * argument is a double reference. You can see this effect in the
 * examples below, with `&& x`.
 *
 * If you need the index of the element, see [position].
 *
 * [Some]: Some
 * [position]: Iterator.position
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().indexOf({ x -> x == 2 }).takeIf { it >= 0 } == 2)
 * check(a.intoIter().indexOf({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Iterating over references:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // `iter()` yields references i.e. `Int` and `find()` takes a
 * // reference to each element.
 * check(a.iter().indexOf({ x -> x == 2 }).takeIf { it >= 0 } == 2)
 * check(a.iter().indexOf({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(iter.indexOf({ x -> x == 2 }).takeIf { it >= 0 } == 2)
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 3)
 * ```
 *
 * Note that `iter.find(f)` is equivalent to `iter.filter(f).next()`.
 */
public fun <A : Step<A>> Range<A>.find(predicate: (A) -> Boolean): A? {
    fun <T> check(predicate1: (T) -> Boolean): (Unit, T) -> ControlFlow<T, Unit> =
        { x ->
            if (predicate1(x)) {
                ControlFlow.Break(x)
            } else {
                ControlFlow.Continue(Unit)
            }
        }
    return this.tryFold(Unit, check(predicate)).breakValue()
}

/**
 * Applies function to the elements of iterator and returns
 * the first non-none result.
 *
 * `iter.findMap(f)` is equivalent to `iter.filterMap(f).next()`.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf("lol", "NaN", "2", "5")
 * val firstNumber = ArrayDeque(a).findMap({ s -> s.parse().ok() })
 * check(firstNumber == 2)
 * ```
 */
public fun <A : Step<A>, B> Range<A>.findMap(f: (A) -> B?): B? {
    fun <T, B> check(f1: (T) -> B?): (Unit, T) -> ControlFlow<B, Unit> =
        { x ->
            when (val matchVal = f1(x)) {
                null -> ControlFlow.Continue(Unit)
                else -> {
                    val x1 = matchVal
                    ControlFlow.Break(x1)
                }
            }
        }
    return this.tryFold(Unit, check(f)).breakValue()
}

/**
 * Applies function to the elements of iterator and returns
 * the first true result or the first error.
 *
 * The return type of this method depends on the return type of the closure.
 * If you return `Result<Boolean, E>` from the closure, you'll get a `Result<Option<Self.Item>, E>`.
 * If you return `Option<Boolean>` from the closure, you'll get an `Option<Option<Self.Item >>`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(tryFind)
 * public fun doctestEntry(): Result<Unit> {
 *     val a = listOf("1", "2", "lol", "NaN", "5")
 *     val isMyNum = closure@{ s: String, search: Int ->
 *         Result.success((s.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))).getOrElse { return@closure Result.failure(it) } == search)
 *     }
 *     val result = ArrayDeque(a).tryFind({ s -> isMyNum(s, 2) })
 *     check(result == Result.success("2"))
 *     val result1 = ArrayDeque(a).tryFind({ s -> isMyNum(s, 5) })
 *     check(result1.isErr())
 *     return Result.success(Unit)
 * }
 * ```
 *
 * This also supports other types which implement [Try], not just [Result].
 *
 * ```kotlin
 * @file:OptIn(ExperimentalUnsignedTypes.cls)
 *
 * import io.github.kotlinmania.rustlang.core.option.Option
 * import std.num.NonZero
 *
 * @feature(tryFind)
 * public fun doctestEntry() {
 *     val a = uintArrayOf(3u, 5u, 7u, 4u, 9u, 0u, 11u)
 *     val result = ArrayDeque((a).toList()).tryFind({ x -> NonZero.new(x).map({ y -> y.isPowerOfTwo() }) })
 *     check((result).eq(Option.Some<Int?>(4)))
 *     val result1 = ArrayDeque((a).toList()).take(3).tryFind({ x -> NonZero.new(x).map({ y -> y.isPowerOfTwo() }) })
 *     check((result1).eq(Option.Some<Any?>(null)))
 *     val result2 = ArrayDeque((a).toList()).rev().tryFind({ x -> NonZero.new(x).map({ y -> y.isPowerOfTwo() }) })
 *     check(result2 == null)
 * }
 * ```
 */
public fun <Residual, A : Step<A>, R> Range<A>.tryFind(f: (A) -> R): ChangeOutputType<R, A?> where R : Try<R, Boolean, Residual>, Residual : Residual<Output, Any?> {
    fun <TryType, I, V, R> check(f1: (I) -> V): (Unit, I) -> ControlFlow<TryType, Unit> where V : Try<V, Boolean, R>, R : Residual<I?, TryType>, TryType : Try<TryType, O, Any> =
        { x ->
            run {
                val matchVal = f1(x).branch()
                when {
                    matchVal is ControlFlow.Continue<*, *> && matchVal.cfContinueValue() == false -> {
                        val cfContinueValueVal = matchVal.cfContinueValue()
                        ControlFlow.Continue(Unit)
                    }
                    matchVal is ControlFlow.Continue<*, *> && matchVal.cfContinueValue() == true -> {
                        val cfContinueValueVal1 = matchVal.cfContinueValue()
                        ControlFlow.Break(Try.fromOutput(x))
                    }
                    else -> {
                        val r = matchVal.cfBreakValue()
                        ControlFlow.Break(FromResidual.fromResidual(r))
                    }
                }
            }
        }
    return when (val matchVal = this.tryFold(Unit, check(f))) {
        is ControlFlow.Break<*, *> -> {
            val x = matchVal.cfBreakValue()
            x
        }
        is ControlFlow.Continue<*, *> -> {
            val cfContinueValueVal = matchVal.cfContinueValue()
            Try.fromOutput(null)
        }
    }
}

/**
 * Searches for an element in an iterator, returning its index.
 *
 * `position()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if one of them
 * returns `true`, then `position()` returns [Some]. If all of
 * them return `false`, it returns [None].
 *
 * `position()` is short-circuiting; in other words, it will stop
 * processing as soon as it finds a `true`.
 *
 * # Overflow Behavior
 *
 * The method does no guarding against overflows, so if there are more
 * than [usize.Max] non-matching elements, it either produces the wrong
 * result or panics. If overflow checks are enabled, a panic is
 * guaranteed.
 *
 * # Panics
 *
 * This function might panic if the iterator has more than `Int.MAX`
 * non-matching elements.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().indexOfFirst({ x -> x == 2 }).takeIf { it >= 0 } == 1)
 * check(a.intoIter().indexOfFirst({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3, 4)
 * var iter = a.intoIter()
 * check(iter.indexOfFirst({ x -> x >= 2 }).takeIf { it >= 0 } == 1)
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 3)
 * // The returned index depends on iterator state
 * check(iter.indexOfFirst({ x -> x == 4 }).takeIf { it >= 0 } == 0)
 * ```
 */
public fun <A : Step<A>> Range<A>.position(predicate: (A) -> Boolean): Int? {
    fun <T> check(predicate1: (T) -> Boolean, acc: RustMutableReference<Int>): (Unit, T) -> ControlFlow<Int, Unit> {
        val acc1 = acc
        return { x ->
            if (predicate1(x)) {
                ControlFlow.Break((acc1).read())
            } else {
                (acc1).let { targetPlace ->
                    var currentValue = targetPlace.read()
                    currentValue += (1)
                    targetPlace.write(currentValue)
                }
                ControlFlow.Continue(Unit)
            }
        }
    }
    val localStorageL3167C8 = AddressableLocal(0, PrimitiveLayouts.I32)
    return this.tryFold(Unit, check(predicate, RustMutableReference(localStorageL3167C8.asMutPtr(), localStorageL3167C8.layout))).breakValue()
}

/**
 * Searches for an element in an iterator from the right, returning its
 * index.
 *
 * `rposition()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, starting from the end,
 * and if one of them returns `true`, then `rposition()` returns
 * [Some]. If all of them return `false`, it returns [None].
 *
 * `rposition()` is short-circuiting; in other words, it will stop
 * processing as soon as it finds a `true`.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().indexOfLast({ x -> x == 3 }).takeIf { it >= 0 } == 2)
 * check(a.intoIter().indexOfLast({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(-1, 2, 3, 4)
 * var iter = a.intoIter()
 * check(iter.indexOfLast({ x -> x >= 2 }).takeIf { it >= 0 } == 3)
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == -1)
 * check(iter.nextBack() == 3)
 * ```
 */
public fun <Item, A : Step<A>> Range<A>.rposition(predicate: (A) -> Boolean): Int? {
    fun <T> check(predicate1: (T) -> Boolean): (Int, T) -> ControlFlow<Int, Int> =
        { i, x ->
            val i1 = i - 1
            if (predicate1(x)) {
                ControlFlow.Break(i1)
            } else {
                ControlFlow.Continue(i1)
            }
        }
    val n = this.len()
    return this.tryRfold(n, check(predicate)).breakValue()
}

/**
 * Returns the element that gives the maximum value from the
 * specified function.
 *
 * If several elements are equally maximum, the last element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).maxByKey({ x -> x.abs() }).unwrap() == -10)
 * ```
 */
public fun <A : Step<A>, B> Range<A>.maxByKey(f: (A) -> B): A? {
    fun <T, B> key(f1: (T) -> B): (T) -> KeyAndValue<B, T> = { value -> KeyAndValue(key = f1(value), value = value) }
    val structVal = (this.map(key(f)).max() ?: return null)
    val value = structVal.value
    return value
}

/**
 * Returns the element that gives the maximum value with respect to the
 * specified comparison function.
 *
 * If several elements are equally maximum, the last element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).maxBy({ x, y -> x.cmp(y) }).unwrap() == 5)
 * ```
 */
public fun <A : Step<A>> Range<A>.maxBy(compare: (A, A) -> Ordering): A? {
    fun <T> fold(compare1: (T, T) -> Ordering): (T, T) -> T = { x, y -> maxBy(x, y, compare1) }
    return this.reduce(fold(compare))
}

/**
 * Returns the element that gives the minimum value from the
 * specified function.
 *
 * If several elements are equally minimum, the first element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).minByKey({ x -> x.abs() }).unwrap() == 0)
 * ```
 */
public fun <A : Step<A>, B> Range<A>.minByKey(f: (A) -> B): A? {
    fun <T, B> key(f1: (T) -> B): (T) -> KeyAndValue<B, T> = { value -> KeyAndValue(key = f1(value), value = value) }
    val structVal = (this.map(key(f)).min() ?: return null)
    val value = structVal.value
    return value
}

/**
 * Returns the element that gives the minimum value with respect to the
 * specified comparison function.
 *
 * If several elements are equally minimum, the first element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).minBy({ x, y -> x.cmp(y) }).unwrap() == -10)
 * ```
 */
public fun <A : Step<A>> Range<A>.minBy(compare: (A, A) -> Ordering): A? {
    fun <T> fold(compare1: (T, T) -> Ordering): (T, T) -> T = { x, y -> minBy(x, y, compare1) }
    return this.reduce(fold(compare))
}

/**
 * Reverses an iterator's direction.
 *
 * Usually, iterators iterate from left to right. After using `rev()`,
 * an iterator will instead iterate from right to left.
 *
 * This is only possible if the iterator has an end, so `rev()` only
 * works on [DoubleEndedIterator]s.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().rev()
 * check(iter.next() == 3)
 * check(iter.next() == 2)
 * check(iter.next() == 1)
 * check(iter.next() == null)
 * ```
 */
public fun <Item, A : Step<A>> Range<A>.rev(): Rev<Range<A>> = Rev.new(this)

/**
 * Converts an iterator of pairs into a pair of containers.
 *
 * `unzip()` consumes an entire iterator of pairs, producing two
 * collections: one from the left elements of the pairs, and one
 * from the right elements.
 *
 * This function is, in some sense, the opposite of [zip].
 *
 * [zip]: Iterator.zip
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(Pair(1, 2), Pair(3, 4), Pair(5, 6))
 * val (left: Vec, right: Vec) = ArrayDeque(a).unzip()
 * check(left == listOf(1, 3, 5))
 * check(right == listOf(2, 4, 6))
 * // you can also unzip multiple nested tuples at once
 * val a1 = listOf(Pair(1, Pair(2, 3)), Pair(4, Pair(5, 6)))
 * val (x, y, z) = ArrayDeque(a1).unzip()
 * check(x == listOf(1, 4))
 * check(y == listOf(2, 5))
 * check(z == listOf(3, 6))
 * ```
 */
public fun <A : Step<A>, B, FromA, FromB> Range<A>.unzip(defaultFromAFn: () -> FromA, defaultFromBFn: () -> FromB): Pair<FromA, FromB> {
    val unzipped: Pair<FromA, FromB> = Default.default()
    unzipped.extend(this)
    return unzipped
}

/**
 * Creates an iterator which copies all of its elements.
 *
 * This is useful when you have an iterator over `T`, but you need an
 * iterator over `T`.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val vCopied = a.iter().copied().collect()
 * // copied is the same as .map(|&x| x)
 * val vMap = a.iter().collect()
 * check(vCopied == listOf(1, 2, 3))
 * check(vMap == listOf(1, 2, 3))
 * ```
 */
public fun <A : Step<A>, T> Range<A>.copied(): Copied<Range<A>> = Copied.new(this)

/**
 * Creates an iterator which [clone]s all of its elements.
 *
 * This is useful when you have an iterator over `T`, but you need an
 * iterator over `T`.
 *
 * There is no guarantee whatsoever about the `clone` method actually
 * being called *or* optimized away. So code should not depend on
 * either.
 *
 * [clone]: Clone.clone
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val vCloned = a.iter().cloned().collect()
 * // cloned is the same as .map(|&x| x), for integers
 * val vMap = a.iter().collect()
 * check(vCloned == listOf(1, 2, 3))
 * check(vMap == listOf(1, 2, 3))
 * ```
 *
 * To get the best performance, try to clone late:
 *
 * ```kotlin
 * val a = listOf(mutableListOf(0u.toUByte(), 1, 2), mutableListOf(3, 4), mutableListOf(23))
 * // don't do this:
 * val slower = a.iter().cloned().filter({ s -> s.len() == 1 }).collect()
 * check(listOf(mutableListOf(23)) == slower)
 * // instead call `cloned` late
 * val faster = a.iter().filter({ s -> s.len() == 1 }).cloned().collect()
 * check(listOf(mutableListOf(23)) == faster)
 * ```
 */
public fun <A : Step<A>, T> Range<A>.cloned(): Cloned<Range<A>> = Cloned.new(this)

/**
 * Repeats an iterator endlessly.
 *
 * Instead of stopping at [None], the iterator will instead start again,
 * from the beginning. After iterating again, it will start at the
 * beginning again. And again. And again. Forever. Note that in case the
 * original iterator is empty, the resulting iterator will also be empty.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().cycle()
 * while (true) {
 *     check(iter.next() == 1)
 *     check(iter.next() == 2)
 *     check(iter.next() == 3)
 * }
 * ```
 */
public fun <A : Step<A>> Range<A>.cycle(): Cycle<Range<A>> = Cycle.new(this)

/**
 * Returns an iterator over `N` elements of the iterator at a time.
 *
 * The chunks do not overlap. If `N` does not divide the length of the
 * iterator, then the last up to `N - 1` elements will be omitted and can be
 * retrieved from the [`intoRemainder`][ArrayChunks.intoRemainder]
 * function of the iterator.
 *
 * # Panics
 *
 * Panics if `N` is zero.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterArrayChunks)
 * public fun doctestEntry() {
 *     var iter = "lorem".chars().arrayChunks()
 *     check(iter.next() == listOf('l', 'o'))
 *     check(iter.next() == listOf('r', 'e'))
 *     check(iter.next() == null)
 *     check(iter.intoRemainder().asSlice() == listOf('m'))
 * }
 * ```
 *
 * ```kotlin
 * @feature(iterArrayChunks)
 * public fun doctestEntry() {
 *     val data = listOf(1, 1, 2, -2, 6, 0, 3, 1)
 *     // ^-----^  ^------^
 *     for ((x, y, z) in data.iter().arrayChunks()) {
 *         check(x + y + z == 4)
 *     }
 * }
 * ```
 */
public fun <A : Step<A>> Range<A>.arrayChunks(n: Int = 0): ArrayChunks<Range<A>> = ArrayChunks.new(this, n)

/**
 * Sums the elements of an iterator.
 *
 * Takes each element, adds them together, and returns the result.
 *
 * An empty iterator returns the *additive identity* ("zero") of the type,
 * which is `0` for integers and `- 0.0` for floats.
 *
 * `sum()` can be used to sum any type implementing [`Sum`][core.iter.Sum],
 * including [`Option`][Option.sum] and [`Result`][Result.sum].
 *
 * # Panics
 *
 * When calling `sum()` and a primitive integer type is being returned, this
 * method will panic if the computation overflows and overflow checks are
 * enabled.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val sum: Int = a.iter().sum()
 * check(sum == 6)
 * val b: List<Float> = mutableListOf()
 * val sum1: Float = b.sum()
 * check(sum1 == -0.0f)
 * ```
 */
public fun <A : Step<A>, S> Range<A>.sum(): S where S : Sum<A, S> = Sum.sum(this)

/**
 * Iterates over the entire iterator, multiplying all the elements.
 *
 * An empty iterator returns the one value of the type.
 *
 * `product()` can be used to multiply any type implementing [`Product`][core.iter.Product],
 * including [`Option`][Option.product] and [`Result`][Result.product].
 *
 * # Panics
 *
 * When calling `product()` and a primitive integer type is being returned,
 * method will panic if the computation overflows and overflow checks are
 * enabled.
 *
 * # Examples
 *
 * ```kotlin
 * fun factorial(n: UInt): UInt {
 *     return (1u..n).product()
 * }
 * check(factorial(0u) == 1u)
 * check(factorial(1u) == 1u)
 * check(factorial(5u) == 120u)
 * ```
 */
public fun <A : Step<A>, P> Range<A>.product(): P where P : Product<A, P> = Product.product(this)

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the elements of this [Iterator] with those
 * of another.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * check(listOf(1).iter().cmp(listOf(1).iter()) == Ordering.Equal)
 * check(listOf(1).iter().cmp(listOf(1, 2).iter()) == Ordering.Less)
 * check(listOf(1, 2).iter().cmp(listOf(1).iter()) == Ordering.Greater)
 * ```
 */
public fun <A : Step<A>, I> Range<A>.cmp(other: I): Ordering where I : Iterable<A> =
    this.cmpBy(other, { x, y ->
        kmCompareValues(x, y).let { cmpSign ->
            when {
                cmpSign < 0 -> Ordering.Less
                cmpSign > 0 -> Ordering.Greater
                else -> Ordering.Equal
            }
        }
    })

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the elements of this [Iterator] with those
 * of another with respect to the specified comparison function.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * @feature(iterOrderBy)
 * public fun doctestEntry() {
 *     val xs = listOf(1, 2, 3, 4)
 *     val ys = listOf(1, 4, 9, 16)
 *     check(xs.intoIter().cmpBy(ys, { x, y -> x.cmp(y) }) == Ordering.Less)
 *     check(xs.intoIter().cmpBy(ys, { x, y -> (x * x).cmp(y) }) == Ordering.Equal)
 *     check(xs.intoIter().cmpBy(ys, { x, y -> (2 * x).cmp(y) }) == Ordering.Greater)
 * }
 * ```
 */
public fun <A : Step<A>, I> Range<A>.cmpBy(other: I, cmp: (A, I.Item) -> Ordering): Ordering {
    fun <X, Y> compare(cmp1: (A, I.Item) -> Ordering): (X, Y) -> ControlFlow<Ordering, Unit> =
        { x, y ->
            when (val matchVal = cmp1(x, y)) {
                Ordering.Equal -> ControlFlow.Continue(Unit)
                else -> {
                    val nonEq = matchVal
                    ControlFlow.Break(nonEq)
                }
            }
        }
    return when (val matchVal = iterCompare(this, other.iterator(), compare(cmp))) {
        is ControlFlow.Continue<*, *> -> {
            val ord = matchVal.cfContinueValue()
            ord
        }
        is ControlFlow.Break<*, *> -> {
            val ord1 = matchVal.cfBreakValue()
            ord1
        }
    }
}

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the [PartialOrd] elements of
 * this [Iterator] with those of another. The comparison works like short-circuit
 * evaluation, returning a result without comparing the remaining elements.
 * As soon as an order can be determined, the evaluation stops and a result is returned.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * check(listOf(1.0).iter().partialCmp(listOf(1.0).iter()) == Ordering.Equal)
 * check(listOf(1.0).iter().partialCmp(listOf(1.0, 2.0).iter()) == Ordering.Less)
 * check(listOf(1.0, 2.0).iter().partialCmp(listOf(1.0).iter()) == Ordering.Greater)
 * ```
 *
 * For floating-point numbers, NaN does not have a total order and will result
 * in `None` when compared:
 *
 * ```kotlin
 * check(doubleArrayOf(Double.NaN).iter().partialCmp(listOf(1.0).iter()) == null)
 * ```
 *
 * The results are determined by the order of evaluation.
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * check(doubleArrayOf(1.0, Double.NaN).iter().partialCmp(doubleArrayOf(2.0, Double.NaN).iter()) == Ordering.Less)
 * check(doubleArrayOf(2.0, Double.NaN).iter().partialCmp(doubleArrayOf(1.0, Double.NaN).iter()) == Ordering.Greater)
 * check(doubleArrayOf(Double.NaN, 1.0).iter().partialCmp(doubleArrayOf(Double.NaN, 2.0).iter()) == null)
 * ```
 */
public fun <A : Step<A>, I> Range<A>.partialCmp(other: I): Ordering? =
    this.partialCmpBy(other, { x, y ->
        kmPartialCompareValues(x, y)?.let { cmpSign ->
            when {
                cmpSign < 0 -> Ordering.Less
                cmpSign > 0 -> Ordering.Greater
                else -> Ordering.Equal
            }
        }
    })

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the elements of this [Iterator] with those
 * of another with respect to the specified comparison function.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * @feature(iterOrderBy)
 * public fun doctestEntry() {
 *     val xs = listOf(1.0, 2.0, 3.0, 4.0)
 *     val ys = listOf(1.0, 4.0, 9.0, 16.0)
 *     check(xs.iter().partialCmpBy(ys, { x, y -> x.partialCmp(y) }) == Ordering.Less)
 *     check(xs.iter().partialCmpBy(ys, { x, y -> (x * x).partialCmp(y) }) == Ordering.Equal)
 *     check(xs.iter().partialCmpBy(ys, { x, y -> (2.0 * x).partialCmp(y) }) == Ordering.Greater)
 * }
 * ```
 */
public fun <A : Step<A>, I> Range<A>.partialCmpBy(other: I, partialCmp: (A, I.Item) -> Ordering?): Ordering? {
    fun <X, Y> compare(partialCmp1: (A, I.Item) -> Ordering?): (X, Y) -> ControlFlow<Ordering?, Unit> =
        { x, y ->
            when (val matchVal = partialCmp1(x, y)) {
                Ordering.Equal -> ControlFlow.Continue(Unit)
                else -> {
                    val nonEq = matchVal
                    ControlFlow.Break(nonEq)
                }
            }
        }
    return when (val matchVal = iterCompare(this, other.iterator(), compare(partialCmp))) {
        is ControlFlow.Continue<*, *> -> {
            val ord = matchVal.cfContinueValue()
            ord
        }
        is ControlFlow.Break<*, *> -> {
            val ord1 = matchVal.cfBreakValue()
            ord1
        }
    }
}

/**
 * Determines if the elements of this [Iterator] are equal to those of
 * another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().eq(listOf(1).iter()) == true)
 * check(listOf(1).iter().eq(listOf(1, 2).iter()) == false)
 * ```
 */
public fun <A : Step<A>, I> Range<A>.eq(other: I): Boolean = this.eqBy(other, { x, y -> x == y })

/**
 * Determines if the elements of this [Iterator] are equal to those of
 * another with respect to the specified equality function.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(iterOrderBy)
 * public fun doctestEntry() {
 *     val xs = listOf(1, 2, 3, 4)
 *     val ys = listOf(1, 4, 9, 16)
 *     check(xs.iter().eqBy(ys, { x, y -> x * x == y }))
 * }
 * ```
 */
public fun <A : Step<A>, I> Range<A>.eqBy(other: I, eq: (A, I.Item) -> Boolean): Boolean {
    fun <X, Y> compare(eq1: (A, I.Item) -> Boolean): (X, Y) -> ControlFlow<Unit, Unit> =
        { x, y ->
            if (eq1(x, y)) {
                ControlFlow.Continue(Unit)
            } else {
                ControlFlow.Break(Unit)
            }
        }
    return this.specIterEq(other.iterator(), compare(eq))
}

/**
 * Determines if the elements of this [Iterator] are not equal to those of
 * another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().ne(listOf(1).iter()) == false)
 * check(listOf(1).iter().ne(listOf(1, 2).iter()) == true)
 * ```
 */
public fun <A : Step<A>, I> Range<A>.ne(other: I): Boolean = !this.eq(other)

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * less than those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().lt(listOf(1).iter()) == false)
 * check(listOf(1).iter().lt(listOf(1, 2).iter()) == true)
 * check(listOf(1, 2).iter().lt(listOf(1).iter()) == false)
 * check(listOf(1, 2).iter().lt(listOf(1, 2).iter()) == false)
 * ```
 */
public fun <A : Step<A>, I> Range<A>.lt(other: I): Boolean = this.partialCmp(other) == Ordering.Less

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * less or equal to those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().le(listOf(1).iter()) == true)
 * check(listOf(1).iter().le(listOf(1, 2).iter()) == true)
 * check(listOf(1, 2).iter().le(listOf(1).iter()) == false)
 * check(listOf(1, 2).iter().le(listOf(1, 2).iter()) == true)
 * ```
 */
public fun <A : Step<A>, I> Range<A>.le(other: I): Boolean =
    when (val matchVal = this.partialCmp(other)) {
        Ordering.Less, Ordering.Equal -> true
        else -> false
    }

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * greater than those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().gt(listOf(1).iter()) == false)
 * check(listOf(1).iter().gt(listOf(1, 2).iter()) == false)
 * check(listOf(1, 2).iter().gt(listOf(1).iter()) == true)
 * check(listOf(1, 2).iter().gt(listOf(1, 2).iter()) == false)
 * ```
 */
public fun <A : Step<A>, I> Range<A>.gt(other: I): Boolean = this.partialCmp(other) == Ordering.Greater

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * greater than or equal to those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().ge(listOf(1).iter()) == true)
 * check(listOf(1).iter().ge(listOf(1, 2).iter()) == false)
 * check(listOf(1, 2).iter().ge(listOf(1).iter()) == true)
 * check(listOf(1, 2).iter().ge(listOf(1, 2).iter()) == true)
 * ```
 */
public fun <A : Step<A>, I> Range<A>.ge(other: I): Boolean =
    when (val matchVal = this.partialCmp(other)) {
        Ordering.Greater, Ordering.Equal -> true
        else -> false
    }

/**
 * Checks if the elements of this iterator are sorted using the given comparator function.
 *
 * Instead of using `PartialOrd.partialCmp`, this function uses the given `compare`
 * function to determine whether two elements are to be considered in sorted order.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1, 2, 2, 9).iter().isSortedBy({ a, b -> a <= b }))
 * check(!listOf(1, 2, 2, 9).iter().isSortedBy({ a, b -> a < b }))
 * check(listOf(0).iter().isSortedBy({ a, b -> true }))
 * check(listOf(0).iter().isSortedBy({ a, b -> false }))
 * check(empty<Int>().isSortedBy({ a, b -> false }))
 * check(empty<Int>().isSortedBy({ a, b -> true }))
 * ```
 */
public fun <A : Step<A>> Range<A>.isSortedBy(compare: (A, A) -> Boolean): Boolean {
    fun <T> check(last: T, compare1: (T, T) -> Boolean): (T) -> Boolean {
        var last1 = last
        return closure2@{ curr ->
            if (!compare1(last1, curr)) {
                return@closure2 false
            }
            last1 = curr
            true
        }
    }
    var last =
        when (val matchVal = this.next()) {
            null -> {
                return true
            }
            else -> {
                val e = matchVal
                e
            }
        }
    return this.all(check(last, compare))
}

/**
 * Checks if the elements of this iterator are sorted using the given key extraction
 * function.
 *
 * Instead of comparing the iterator's elements directly, this function compares the keys of
 * the elements, as determined by `f`. Apart from that, it's equivalent to [isSorted]; see
 * its documentation for more information.
 *
 * [isSorted]: Iterator.isSorted
 *
 * # Examples
 *
 * ```kotlin
 * check(ArrayDeque(listOf("c", "bb", "aaa")).isSortedByKey({ s -> s.len() }))
 * check(!intArrayOf(-2, -1, 0, 3).iter().isSortedByKey({ n -> n.abs() }))
 * ```
 */
public fun <A : Step<A>, K> Range<A>.isSortedByKey(f: (A) -> K): Boolean = this.map(f).isSorted()

/**
 * Returns the exact remaining length of the iterator.
 *
 * The implementation ensures that the iterator will return exactly `len()`
 * more times a [Some] value, before returning [None].
 * This method has a default implementation, so you usually should not
 * implement it directly. However, if you can provide a more efficient
 * implementation, you can do so. See the [trait-level] docs for an
 * example.
 *
 * This function has the same safety guarantees as the
 * [Iterator.sizeHint] function.
 *
 * [trait-level]: ExactSizeIterator
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * // a finite range knows exactly how many times it will iterate
 * var range = 0 until 5
 * check(5 == range.len())
 * range.next()
 * check(4 == range.len())
 * ```
 */
public fun Range<Int>.len(): Int {
    val (lower, upper) = this.sizeHint()
    when (val matchVal = Pair(upper, lower)) {
        else -> {
            val leftVal = matchVal.first
            val rightVal = matchVal.second
            if (!(leftVal!! == rightVal!!)) {
                val kind = AssertKind.Eq
                assertFailed(kind, leftVal, rightVal, Option.None())
            }
        }
    }
    return lower
}

/**
 * Returns `true` if the iterator is empty.
 *
 * This method has a default implementation using
 * [ExactSizeIterator.len], so you don't need to implement it yourself.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(exactSizeIsEmpty)
 * public fun doctestEntry() {
 *     var oneElement = listOf(0)
 *     check(!oneElement.isEmpty())
 *     check(oneElement.next() == 0)
 *     check(oneElement.isEmpty())
 *     check(oneElement.next() == null)
 * }
 * ```
 */
public fun Range<Int>.isEmpty(): Boolean = this.len() == 0

// These are incorrect per the reasoning above,
// but removing them would be a breaking change as they were stabilized in Rust 1.0.0.
// So e.g. `(0 .. 66_000_u32).len()` for example will compile without error or warnings
// on 16-bit platforms, but continue to give a wrong result.

public val MAY_HAVE_SIDE_EFFECT: Boolean = false

public fun <Item> Range<Int>.size(): Int = this.sizeHint().first

public val MAY_HAVE_SIDE_EFFECT1: Boolean = false

public val MAY_HAVE_SIDE_EFFECT2: Boolean = false

public val MAY_HAVE_SIDE_EFFECT3: Boolean = false

public val MAY_HAVE_SIDE_EFFECT4: Boolean = false

public val MAY_HAVE_SIDE_EFFECT5: Boolean = false

public val MAY_HAVE_SIDE_EFFECT6: Boolean = false

public val MAY_HAVE_SIDE_EFFECT7: Boolean = false

public val MAY_HAVE_SIDE_EFFECT8: Boolean = false

public val MAY_HAVE_SIDE_EFFECT9: Boolean = false

public val MAY_HAVE_SIDE_EFFECT10: Boolean = false

public val MAY_HAVE_SIDE_EFFECT11: Boolean = false

public val MAY_HAVE_SIDE_EFFECT12: Boolean = false

public val MAY_HAVE_SIDE_EFFECT13: Boolean = false

public val MAY_HAVE_SIDE_EFFECT14: Boolean = false

/**
 * Returns the exact remaining length of the iterator.
 *
 * The implementation ensures that the iterator will return exactly `len()`
 * more times a [Some] value, before returning [None].
 * This method has a default implementation, so you usually should not
 * implement it directly. However, if you can provide a more efficient
 * implementation, you can do so. See the [trait-level] docs for an
 * example.
 *
 * This function has the same safety guarantees as the
 * [Iterator.sizeHint] function.
 *
 * [trait-level]: ExactSizeIterator
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * // a finite range knows exactly how many times it will iterate
 * var range = 0 until 5
 * check(5 == range.len())
 * range.next()
 * check(4 == range.len())
 * ```
 */
public fun RangeInclusive<UByte>.len(): Int {
    val (lower, upper) = this.sizeHint()
    when (val matchVal = Pair(upper, lower)) {
        else -> {
            val leftVal = matchVal.first
            val rightVal = matchVal.second
            if (!(leftVal!! == rightVal!!)) {
                val kind = AssertKind.Eq
                assertFailed(kind, leftVal, rightVal, Option.None())
            }
        }
    }
    return lower
}

/**
 * Returns `true` if the iterator is empty.
 *
 * This method has a default implementation using
 * [ExactSizeIterator.len], so you don't need to implement it yourself.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(exactSizeIsEmpty)
 * public fun doctestEntry() {
 *     var oneElement = listOf(0)
 *     check(!oneElement.isEmpty())
 *     check(oneElement.next() == 0)
 *     check(oneElement.isEmpty())
 *     check(oneElement.next() == null)
 * }
 * ```
 */
public fun RangeInclusive<UByte>.isEmpty(): Boolean = this.len() == 0

// Since RangeInclusive<NonZero<uN>> can only be 1..=uN.Max the length of this range is always
// <= uN.Max, so they are always valid ExactSizeIterator unlike the ranges that include zero.

// These are incorrect per the reasoning above,
// but removing them would be a breaking change as they were stabilized in Rust 1.26.0.
// So e.g. `(0 ..= UShort.MAX).len()` for example will compile without error or warnings
// on 16-bit platforms, but continue to give a wrong result.

public fun <A : Step<A>> Range<A>.nextBack(): A? = this.specNextBack()

public fun <A : Step<A>> Range<A>.nthBack(n: Int): A? = this.specNthBack(n)

public fun <A : Step<A>> Range<A>.advanceBackBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> = this.specAdvanceBackBy(n)

/**
 * Advances from the back of the iterator and returns an array containing the next
 * `N` values in sequence.
 *
 * If there are not enough elements to fill the array then `Err` is returned
 * containing an iterator over the remaining elements.
 *
 * Note: This is not equivalent to doing `iter.rev().nextChunk()` as this method
 * takes elements from the back of the iterator and preserves the order that the
 * elements were seen in the original iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     var iter = "lorem".chars()
 *     check(iter.nextChunkBack().unwrap() == listOf('e', 'm'))
 *     // N is inferred as 2
 *     check(iter.nextChunkBack().unwrap() == listOf('l', 'o', 'r'))
 *     // N is inferred as 3
 *     check(iter.nextChunkBack(4).unwrapErr().asSlice() == listOf())
 *     // N is explicitly 4
 * }
 * ```
 *
 * Split a string and get the last three items in sequence.
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     val quote = "not all those who wander are lost"
 *     val (first, second, third) = quote.splitWhitespace().nextChunkBack().unwrap()
 *     check(first == "wander")
 *     check(second == "are")
 *     check(third == "lost")
 * }
 * ```
 */
public fun <A : Step<A>> Range<A>.nextChunkBack(n: Int = 0): Result<List<Item>, IntoIter<Item>> = iterNextChunkBack(this, n)

/**
 * This is the reverse version of [Iterator.tryFold]: it takes
 * elements starting from the back of the iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf("1", "2", "3")
 * val sum = a.map({ s -> (s.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))) }).tryRfold(0, { acc, x -> x.andThen({ y -> Result.success(acc + y) }) })
 * check(sum == Result.success(6))
 * ```
 *
 * Short-circuiting:
 *
 * ```kotlin
 * val a = listOf("1", "rust", "3")
 * var it = ArrayDeque(a)
 * val sum = it.byRef().map({ s -> (s.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))) }).tryRfold(0, { acc, x -> x.andThen({ y -> Result.success(acc + y) }) })
 * check(sum.isErr())
 * // Because it short-circuited, the remaining elements are still
 * // available through the iterator.
 * check(it.removeLastOrNull() == "1")
 * ```
 */
public fun <Residual, A : Step<A>, B, R> Range<A>.tryRfold(init: B, f: (B, Item) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?> {
    var accum = init
    while (true) {
        val matchVal = this.nextBack()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryResult = f(accum, x)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    return accum
}

// Do wrapping math to allow e.g. `Step.forward(- 128i8, 255)`.

/**
 * An iterator method that reduces the iterator's elements to a single,
 * final value, starting from the back.
 *
 * This is the reverse version of [Iterator.fold]: it takes elements
 * starting from the back of the iterator.
 *
 * `rfold()` takes two arguments: an initial value, and a closure with two
 * arguments: an `accumulator`, and an element. The closure returns the value that
 * the accumulator should have for the next iteration.
 *
 * The initial value is the value the accumulator will have on the first
 * call.
 *
 * After applying this closure to every element of the iterator, `rfold()`
 * returns the accumulator.
 *
 * This operation is sometimes called `reduce` or `inject`.
 *
 * Folding is useful whenever you have a collection of something, and want
 * to produce a single value from it.
 *
 * Note: `rfold()` combines elements in a *right-associative* fashion. For associative
 * operators like `+`, the order the elements are combined in is not important, but for non-associative
 * operators like `-` the order will affect the final result.
 * For a *left-associative* version of `rfold()`, see [Iterator.fold].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // the sum of all of the elements of a
 * val sum = a.iter().rfold(0, { acc, x -> acc + x })
 * check(sum == 6)
 * ```
 *
 * This example demonstrates the right-associative nature of `rfold()`:
 * it builds a string, starting with an initial value
 * and continuing with each element from the back until the front:
 *
 * ```kotlin
 * val numbers = listOf(1, 2, 3, 4, 5)
 * val zero = "0".toString()
 * val result = numbers.iter().rfold(zero, { acc, x ->
 *     "($x + $acc)"
 * })
 * check(result == "(1 + (2 + (3 + (4 + (5 + 0)))))")
 * ```
 */
public fun <A : Step<A>, B> Range<A>.rfold(init: B, f: (B, Item) -> B): B {
    var accum = init
    while (true) {
        val matchVal = this.nextBack()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

// if n is out of range, `unsignedStart - n` is too

/**
 * Searches for an element of an iterator from the back that satisfies a predicate.
 *
 * `rfind()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, starting at the end, and if any
 * of them return `true`, then `rfind()` returns [Some]. If they all return
 * `false`, it returns [None].
 *
 * `rfind()` is short-circuiting; in other words, it will stop processing
 * as soon as the closure returns `true`.
 *
 * Because `rfind()` takes a reference, and many iterators iterate over
 * references, this leads to a possibly confusing situation where the
 * argument is a double reference. You can see this effect in the
 * examples below, with `&& x`.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().rfind({ x -> x == 2 }) == 2)
 * check(a.intoIter().rfind({ x -> x == 5 }) == null)
 * ```
 *
 * Iterating over references:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // `iter()` yields references i.e. `Int` and `rfind()` takes a
 * // reference to each element.
 * check(a.iter().rfind({ x -> x == 2 }) == 2)
 * check(a.iter().rfind({ x -> x == 5 }) == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.iter()
 * check(iter.rfind({ x -> x == 2 }) == 2)
 * // we can still use `iter`, as there are more elements.
 * check(iter.nextBack() == 1)
 * ```
 */
public fun <A : Step<A>> Range<A>.rfind(predicate: (Item) -> Boolean): Item? {
    fun <T> check(predicate1: (T) -> Boolean): (Unit, T) -> ControlFlow<T, Unit> =
        { x ->
            if (predicate1(x)) {
                ControlFlow.Break(x)
            } else {
                ControlFlow.Continue(Unit)
            }
        }
    return this.tryRfold(Unit, check(predicate)).breakValue()
}

// Safety:
// The following invariants for `Step.stepsBetween` exist:
//
// > * `stepsBetween(a, b) == (n, Some(n))` only if `a <= b`
// >   * Note that `a <= b` does _not_ imply `stepsBetween(a, b) != (n, None)`;
// >     this is the case when it would require more than `Int.MAX` steps to
// >     get to `b`
// > * `stepsBetween(a, b) == (0, None)` if `a> b`
//
// The first invariant is what is generally required for `TrustedLen` to be
// sound. The note addendum satisfies an additional `TrustedLen` invariant.
//
// > The upper bound must only be `None` if the actual iterator length is larger
// > than `Int.MAX`
//
// The second invariant logically follows the first so long as the `PartialOrd`
// implementation is correct; regardless it is explicitly stated. If `a<b`
// then `(0, Some(0))` is returned by `ops.Range<A: Step>.sizeHint`. As such
// the second invariant is upheld.

public fun <A : Step<A>> RangeFrom<A>.next(): A? {
    val n = Step.forward(this.start.clone(), 1)
    return replace(this.start, n)
}

public fun <A : Step<A>> RangeFrom<A>.sizeHint(): Pair<Int, Int?> = Pair(Int.MAX_VALUE, null)

public fun <A : Step<A>> RangeFrom<A>.nth(n: Int): A? {
    val plusN = Step.forward(this.start.clone(), n)
    this.start = Step.forward(plusN.clone(), 1)
    return plusN
}

/**
 * Advances the iterator and returns an array containing the next `N` values.
 *
 * If there are not enough elements to fill the array then `Err` is returned
 * containing an iterator over the remaining elements.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     var iter = "lorem".chars()
 *     check(iter.nextChunk().unwrap() == listOf('l', 'o'))
 *     // N is inferred as 2
 *     check(iter.nextChunk().unwrap() == listOf('r', 'e', 'm'))
 *     // N is inferred as 3
 *     check(iter.nextChunk(4).unwrapErr().asSlice() == listOf())
 *     // N is explicitly 4
 * }
 * ```
 *
 * Split a string and get the first three items.
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     val quote = "not all those who wander are lost"
 *     val (first, second, third) = quote.splitWhitespace().nextChunk().unwrap()
 *     check(first == "not")
 *     check(second == "all")
 *     check(third == "those")
 * }
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.nextChunk(n: Int = 0): Result<List<A>, IntoIter<A>> = iterNextChunk(this, n)

/**
 * Consumes the iterator, counting the number of iterations and returning it.
 *
 * This method will call [next] repeatedly until [None] is encountered,
 * returning the number of times it saw [Some]. Note that [next] has to be
 * called at least once even if the iterator does not have any elements.
 *
 * [next]: Iterator.next
 *
 * # Overflow Behavior
 *
 * The method does no guarding against overflows, so counting elements of
 * an iterator with more than [usize.Max] elements either produces the
 * wrong result or panics. If overflow checks are enabled, a panic is
 * guaranteed.
 *
 * # Panics
 *
 * This function might panic if the iterator has more than [usize.Max]
 * elements.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.iter().count() == 3)
 * val a1 = listOf(1, 2, 3, 4, 5)
 * check(a1.iter().count() == 5)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.count(): Int = this.fold(0, { accum, elem -> accum + 1 })

/**
 * Consumes the iterator, returning the last element.
 *
 * This method will evaluate the iterator until it returns [None]. While
 * doing so, it keeps track of the current element. After [None] is
 * returned, `last()` will then return the last element it saw.
 *
 * # Panics
 *
 * This function might panic if the iterator is infinite.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().last() == 3)
 * val a1 = listOf(1, 2, 3, 4, 5)
 * check(a1.intoIter().last() == 5)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.last(): A? {
    fun <T> some(arg0: T?, x: T): T? = x
    return this.fold(null, ::some)
}

/**
 * Advances the iterator by `n` elements.
 *
 * This method will eagerly skip `n` elements by calling [next] up to `n`
 * times until [None] is encountered.
 *
 * `advanceBy(n)` will return `Ok(())` if the iterator successfully advances by
 * `n` elements, or a `Err(NonZero<Int>)` with value `k` if [None] is encountered,
 * where `k` is remaining number of steps that could not be advanced because the iterator ran out.
 * If `self` is empty and `n` is non-zero, then this returns `Err(n)`.
 * Otherwise, `k` is always less than `n`.
 *
 * Calling `advanceBy(0)` can do meaningful work, for example [Flatten]
 * can advance its outer iterator until it finds an inner iterator that is not empty, which
 * then often allows it to return a more accurate `sizeHint()` than in its initial state.
 *
 * [next]: Iterator.next
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero
 *
 * @feature(iterAdvanceBy)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3, 4)
 *     var iter = a.intoIter()
 *     check(iter.advanceBy(2) == Unit)
 *     check(iter.next() == 3)
 *     check(iter.advanceBy(0) == Unit)
 *     check(iter.advanceBy(100) == Result.failure(NonZero.new(99).unwrap()))
 *     // only `4` was skipped
 * }
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.advanceBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
    /**
     * Helper trait to specialize `advanceBy` via `tryFold` for `Sized` iterators.
     */
    interface SpecAdvanceBy {
        public fun specAdvanceBy(n1: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>>
    }
    fun <Item, I : Iterator<Item>> I.specAdvanceBy(n1: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
        for (i in 0 until n1) {
            if (this.next() == null) {
                return Result.Err<Unit, NonZero<Int, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Int>(n1 - i))
            }
        }
        return Result.Ok<Unit, NonZero<Int, NonZeroUsizeInner>>(Unit)
    }
    return this.specAdvanceBy(n)
}

/**
 * Creates an iterator starting at the same point, but stepping by
 * the given amount at each iteration.
 *
 * Note 1: The first element of the iterator will always be returned,
 * regardless of the step given.
 *
 * Note 2: The time at which ignored elements are pulled is not fixed.
 * `StepBy` behaves like the sequence `self.next()`, `self.nth(step - 1)`,
 * `self.nth(step - 1)`, …, but is also free to behave like the sequence
 * `advanceNAndReturnFirst(self, step)`,
 * `advanceNAndReturnFirst(self, step)`, …
 * Which way is used may change for some iterators for performance reasons.
 * The second way will advance the iterator earlier and may consume more items.
 *
 * `advanceNAndReturnFirst` is the equivalent of:
 * ```kotlin
 * fun <Item, I> advanceNAndReturnFirst(iter: I, n: Int): Item? where I : Iterator<Item> {
 *     val next = iter.next()
 *     if (n > 1) {
 *         iter.nth(n - 2)
 *     }
 *     return next
 * }
 * ```
 *
 * # Panics
 *
 * The method will panic if the given step is `0`.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(0, 1, 2, 3, 4, 5)
 * var iter = a.intoIter().stepBy(2)
 * check(iter.next() == 0)
 * check(iter.next() == 2)
 * check(iter.next() == 4)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.stepBy(step: Int): StepBy<RangeFrom<A>> = StepBy.new(this, step)

/**
 * Takes two iterators and creates a new iterator over both in sequence.
 *
 * `chain()` will return a new iterator which will first iterate over
 * values from the first iterator and then over values from the second
 * iterator.
 *
 * In other words, it links two iterators together, in a chain. 🔗
 *
 * [once] is commonly used to adapt a single value into a chain of
 * other kinds of iteration.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val s1 = "abc".chars()
 * val s2 = "def".chars()
 * var iter = s1.chain(s2)
 * check(iter.next() == 'a')
 * check(iter.next() == 'b')
 * check(iter.next() == 'c')
 * check(iter.next() == 'd')
 * check(iter.next() == 'e')
 * check(iter.next() == 'f')
 * check(iter.next() == null)
 * ```
 *
 * Since the argument to `chain()` uses [IntoIterator], we can pass
 * anything that can be converted into an [Iterator], not just an
 * [Iterator] itself. For example, arrays (`[T]`) implement
 * [IntoIterator], and so can be passed to `chain()` directly:
 *
 * ```kotlin
 * val a1 = listOf(1, 2, 3)
 * val a2 = listOf(4, 5, 6)
 * var iter = a1.intoIter().chain(a2)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == 3)
 * check(iter.next() == 4)
 * check(iter.next() == 5)
 * check(iter.next() == 6)
 * check(iter.next() == null)
 * ```
 *
 * If you work with Windows API, you may wish to convert [OsStr] to `List<UShort>`:
 *
 * ```kotlin
 * import std.os.windows.ffi.OsStrExt
 *
 * fun osStrToUtf16(s: OsStr): List<UShort> {
 *     return s.encodeWide().chain(listOf(0)).toMutableList()
 * }
 * ```
 *
 * [OsStr]: ../../std/ffi/struct.OsStr.html
 */
public fun <A : Step<A>, U> RangeFrom<A>.chain(other: U): Chain<RangeFrom<A>, IntoIter> where U : Iterable<A> = Chain.new(this, other.iterator())

/**
 * Zips up' two iterators into a single iterator of pairs.
 *
 * `zip()` returns a new iterator that will iterate over two other
 * iterators, returning a tuple where the first element comes from the
 * first iterator, and the second element comes from the second iterator.
 *
 * In other words, it zips two iterators together, into a single one.
 *
 * If either iterator returns [None], [next] from the zipped iterator
 * will return [None].
 * If the zipped iterator has no more elements to return then each further attempt to advance
 * it will first try to advance the first iterator at most one time and if it still yielded an item
 * try to advance the second iterator at most one time.
 *
 * To `undo` the result of zipping up two iterators, see [unzip].
 *
 * [unzip]: Iterator.unzip
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val s1 = "abc".chars()
 * val s2 = "def".chars()
 * var iter = (s1.zip(s2))
 * check(iter.next() == Pair('a', 'd'))
 * check(iter.next() == Pair('b', 'e'))
 * check(iter.next() == Pair('c', 'f'))
 * check(iter.next() == null)
 * ```
 *
 * Since the argument to `zip()` uses [IntoIterator], we can pass
 * anything that can be converted into an [Iterator], not just an
 * [Iterator] itself. For example, arrays (`[T]`) implement
 * [IntoIterator], and so can be passed to `zip()` directly:
 *
 * ```kotlin
 * val a1 = listOf(1, 2, 3)
 * val a2 = listOf(4, 5, 6)
 * var iter = (a1.intoIter().zip(a2))
 * check(iter.next() == Pair(1, 4))
 * check(iter.next() == Pair(2, 5))
 * check(iter.next() == Pair(3, 6))
 * check(iter.next() == null)
 * ```
 *
 * `zip()` is often used to zip an infinite iterator to a finite one.
 * This works because the finite iterator will eventually return [None],
 * ending the zipper. Zipping with `(0 ..)` can look a lot like [enumerate]:
 *
 * ```kotlin
 * val enumerate = "foo".chars().enumerate().collect()
 * val zipper = ((0 until Int.MAX_VALUE).zip("foo".chars())).collect()
 * check(Pair(0, 'f') == enumerate[0])
 * check(Pair(0, 'f') == zipper[0])
 * check(Pair(1, 'o') == enumerate[1])
 * check(Pair(1, 'o') == zipper[1])
 * check(Pair(2, 'o') == enumerate[2])
 * check(Pair(2, 'o') == zipper[2])
 * ```
 *
 * If both iterators have roughly equivalent syntax, it may be more readable to use [zip]:
 *
 * ```kotlin
 * import std.iter.zip
 *
 * val a = listOf(1, 2, 3)
 * val b = listOf(2, 3, 4)
 * var zipped = zip(a.intoIter().map({ x -> x * 2 }).skip(1), b.intoIter().map({ x -> x * 2 }).skip(1))
 * check(zipped.next() == Pair(4, 6))
 * check(zipped.next() == Pair(6, 8))
 * check(zipped.next() == null)
 * ```
 *
 * compared to:
 *
 * ```kotlin
 * var zipped = (a.intoIter().map({ x -> x * 2 }).skip(1).zip(b.intoIter().map({ x -> x * 2 }).skip(1)))
 * ```
 *
 * [enumerate]: Iterator.enumerate
 * [next]: Iterator.next
 */
public fun <A : Step<A>, U> RangeFrom<A>.zip(other: U): Zip<RangeFrom<A>, IntoIter> = Zip.new(this, other.iterator())

/**
 * Creates a new iterator which places a copy of `separator` between items
 * of the original iterator.
 *
 * Specifically on fused iterators, it is guaranteed that the new iterator
 * places a copy of `separator` between *adjacent* `Some(_)` items. For non-fused iterators,
 * it is guaranteed that [intersperse] will create a new iterator that places a copy
 * of `separator` between `Some(_)` items, particularly just right before the subsequent
 * `Some(_)` item.
 *
 * For example, consider the following non-fused iterator:
 *
 * ```text
 * Some(1) -> Some(2) -> None -> Some(3) -> Some(4) -> ...
 * ```
 *
 * If this non-fused iterator were to be interspersed with `0`,
 * then the interspersed iterator will produce:
 *
 * ```text
 * Some(1) -> Some(0) -> Some(2) -> None -> Some(0) -> Some(3) -> Some(0) ->
 * Some(4) -> ...
 * ```
 *
 * In case `separator` does not implement [Clone] or needs to be
 * computed every time, use [intersperseWith].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     var a = listOf(0, 1, 2).intoIter().intersperse(100)
 *     check(a.next() == 0)
 *     // The first element from `a`.
 *     check(a.next() == 100)
 *     // The separator.
 *     check(a.next() == 1)
 *     // The next element from `a`.
 *     check(a.next() == 100)
 *     // The separator.
 *     check(a.next() == 2)
 *     // The last element from `a`.
 *     check(a.next() == null)
 *     // The iterator is finished.
 * }
 * ```
 *
 * `intersperse` can be very useful to join an iterator's items using a common element:
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     val words = listOf("Hello", "World", "!")
 *     val hello: String = ArrayDeque(words).intersperse(" ").joinToString("")
 *     check(hello == "Hello World !")
 * }
 * ```
 *
 * [intersperse]: Iterator.intersperse
 * [intersperseWith]: Iterator.intersperseWith
 */
public fun <A : Step<A>> RangeFrom<A>.intersperse(separator: A): Intersperse<RangeFrom<A>> = Intersperse.new(this, separator)

/**
 * Creates a new iterator which places an item generated by `separator`
 * between items of the original iterator.
 *
 * Specifically on fused iterators, it is guaranteed that the new iterator
 * places an item generated by `separator` between adjacent `Some(_)` items.
 * For non-fused iterators, it is guaranteed that [intersperseWith] will
 * create a new iterator that places an item generated by `separator` between `Some(_)`
 * items, particularly just right before the subsequent `Some(_)` item.
 *
 * For example, consider the following non-fused iterator:
 *
 * ```text
 * Some(1) -> Some(2) -> None -> Some(3) -> Some(4) -> ...
 * ```
 *
 * If this non-fused iterator were to be interspersed with a `separator` closure
 * that returns `0` repeatedly, the interspersed iterator will produce:
 *
 * ```text
 * Some(1) -> Some(0) -> Some(2) -> None -> Some(0) -> Some(3) -> Some(0) ->
 * Some(4) -> ...
 * ```
 *
 * The `separator` closure will be called exactly once each time an item
 * is placed between two adjacent items from the underlying iterator;
 * specifically, the closure is not called if the underlying iterator yields
 * less than two items and after the last item is yielded.
 *
 * If the iterator's item implements [Clone], it may be easier to use
 * [intersperse].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     open class NotClone(public var value: Int) {
 *         public var field0: Int
 *             get() = value
 *             set(v) {
 *                 value = v
 *             }
 *     }
 *     val v = listOf(NotClone(0), NotClone(1), NotClone(2))
 *     var it = v.intoIter().intersperseWith({ NotClone(99) })
 *     check(it.next() == NotClone(0))
 *     // The first element from `v`.
 *     check(it.next() == NotClone(99))
 *     // The separator.
 *     check(it.next() == NotClone(1))
 *     // The next element from `v`.
 *     check(it.next() == NotClone(99))
 *     // The separator.
 *     check(it.next() == NotClone(2))
 *     // The last element from `v`.
 *     check(it.next() == null)
 *     // The iterator is finished.
 * }
 * ```
 *
 * `intersperseWith` can be used in situations where the separator needs
 * to be computed:
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     val src = ArrayDeque(listOf("Hello", "to", "all", "people", "!!")).copied()
 *     // The closure mutably borrows its context to generate an item.
 *     var happyEmojis = ArrayDeque(listOf(" ❤️ ", " 😀 "))
 *     val separator = { (happyEmojis.removeFirstOrNull() ?: " 🦀 ") }
 *     val result = src.intersperseWith(separator).joinToString("")
 *     check(result == "Hello ❤️ to 😀 all 🦀 people 🦀 !!")
 * }
 * ```
 * [intersperse]: Iterator.intersperse
 * [intersperseWith]: Iterator.intersperseWith
 */
public fun <A : Step<A>> RangeFrom<A>.intersperseWith(separator: () -> A): IntersperseWith<RangeFrom<A>, () -> A> = IntersperseWith.new(this, separator)

/**
 * Takes a closure and creates an iterator which calls that closure on each
 * element.
 *
 * `map()` transforms one iterator into another, by means of its argument:
 * something that implements [FnMut]. It produces a new iterator which
 * calls this closure on each element of the original iterator.
 *
 * If you are good at thinking in types, you can think of `map()` like this:
 * If you have an iterator that gives you elements of some type `A`, and
 * you want an iterator of some other type `B`, you can use `map()`,
 * passing a closure that takes an `A` and returns a `B`.
 *
 * `map()` is conceptually similar to a [forLoop] loop. However, as `map()` is
 * lazy, it is best used when you're already working with other iterators.
 * If you're doing some sort of looping for a side effect, it's considered
 * more idiomatic to use [forLoop] than `map()`.
 *
 * [forLoop]: ../../book/ch03-05-control-flow.html#looping-through-a-collection-with-for
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.iter().map({ x -> 2 * x })
 * check(iter.next() == 2)
 * check(iter.next() == 4)
 * check(iter.next() == 6)
 * check(iter.next() == null)
 * ```
 *
 * If you're doing some sort of side effect, prefer [forLoop] to `map()`:
 *
 * ```kotlin
 * // don't do this:
 * (0 until 5).map({ x -> println("$x") })
 * // it won't even execute, as it is lazy. Rust will warn you about this.
 * // Instead, use a for-loop:
 * for (x in 0 until 5) {
 *     println("$x")
 * }
 * ```
 */
public fun <A : Step<A>, B> RangeFrom<A>.map(f: (A) -> B): Map<RangeFrom<A>, (A) -> B> = Map.new(this, f)

/**
 * Calls a closure on each element of an iterator.
 *
 * This is equivalent to using a [forLoop] loop on the iterator, although
 * `break` and `continue` are not possible from a closure. It's generally
 * more idiomatic to use a `for` loop, but `forEach` may be more legible
 * when processing items at the end of longer iterator chains. In some
 * cases `forEach` may also be faster than a loop, because it will use
 * internal iteration on adapters like `Chain`.
 *
 * [forLoop]: ../../book/ch03-05-control-flow.html#looping-through-a-collection-with-for
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.sync.mpsc.channel
 *
 * val (tx, rx) = channel()
 * (0 until 5).map({ x -> x * 2 + 1 }).forEach({ x -> tx.send(x).unwrap() })
 * val v = rx.iter().collect()
 * check(v == mutableListOf(1, 3, 5, 7, 9))
 * ```
 *
 * For such a small example, a `for` loop may be cleaner, but `forEach`
 * might be preferable to keep a functional style with longer iterators:
 *
 * ```kotlin
 * (0 until 5).flatMap({ x -> (x * 100) until (x * 110) }).mapIndexed { index, item -> Pair(index, item) }.filter({ (i, x) -> (i + x) % 3 == 0 }).forEach({ (i, x) -> println("$i:$x") })
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.forEach(f: (A) -> Unit) {
    fun <T> call(f1: (T) -> Unit): (Unit, T) -> Unit = { item -> f1(item) }
    this.fold(Unit, call(f))
}

/**
 * Creates an iterator which uses a closure to determine if an element
 * should be yielded.
 *
 * Given an element the closure must return `true` or `false`. The returned
 * iterator will yield only the elements for which the closure returns
 * `true`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(0, 1, 2)
 * var iter = a.filter({ x -> x.isPositive() })
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * Because the closure passed to `filter()` takes a reference, and many
 * iterators iterate over references, this leads to a possibly confusing
 * situation, where the type of the closure is a double reference:
 *
 * ```kotlin
 * val s = listOf(0, 1, 2)
 * var iter = s.filter({ x -> x > 1 })
 * // needs two *s!
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * It's common to instead use destructuring on the argument to strip away one:
 *
 * ```kotlin
 * val s = listOf(0, 1, 2)
 * var iter = s.filter({ x -> x > 1 })
 * // both & and *
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * or both:
 *
 * ```kotlin
 * val s = listOf(0, 1, 2)
 * var iter = s.filter({ x -> x > 1 })
 * // two &s
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * of these layers.
 *
 * Note that `iter.filter(f).next()` is equivalent to `iter.find(f)`.
 */
public fun <A : Step<A>> RangeFrom<A>.filter(predicate: (A) -> Boolean): Filter<RangeFrom<A>, (A) -> Boolean> = Filter.new(this, predicate)

/**
 * Creates an iterator that both filters and maps.
 *
 * The returned iterator yields only the `value`s for which the supplied
 * closure returns `Some(value)`.
 *
 * `filterMap` can be used to make chains of [filter] and [map] more
 * concise. The example below shows how a `map().filter().map()` can be
 * shortened to a single call to `filterMap`.
 *
 * [filter]: Iterator.filter
 * [map]: Iterator.map
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf("1", "two", "NaN", "four", "5")
 * var iter = a.mapNotNull({ s -> s.parse().ok() })
 * check(iter.next() == 1)
 * check(iter.next() == 5)
 * check(iter.next() == null)
 * ```
 *
 * Here's the same example, but with [filter] and [map]:
 *
 * ```kotlin
 * val a = listOf("1", "two", "NaN", "four", "5")
 * var iter = a.map({ s -> s.parse() }).filter({ s -> s.isOk() }).map({ s -> s.unwrap() })
 * check(iter.next() == 1)
 * check(iter.next() == 5)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>, B> RangeFrom<A>.filterMap(f: (A) -> B?): FilterMap<RangeFrom<A>, (A) -> B?> = FilterMap.new(this, f)

/**
 * Creates an iterator which gives the current iteration count as well as
 * the next value.
 *
 * The iterator returned yields pairs `(i, val)`, where `i` is the
 * current index of iteration and `val` is the value returned by the
 * iterator.
 *
 * `enumerate()` keeps its count as a [usize]. If you want to count by a
 * different sized integer, the [zip] function provides similar
 * functionality.
 *
 * # Overflow Behavior
 *
 * The method does no guarding against overflows, so enumerating more than
 * [usize.Max] elements either produces the wrong result or panics. If
 * overflow checks are enabled, a panic is guaranteed.
 *
 * # Panics
 *
 * The returned iterator might panic if the to-be-returned index would
 * overflow a [usize].
 *
 * [zip]: Iterator.zip
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf('a', 'b', 'c')
 * var iter = a.intoIter().mapIndexed { index, item -> Pair(index, item) }
 * check(iter.next() == Pair(0, 'a'))
 * check(iter.next() == Pair(1, 'b'))
 * check(iter.next() == Pair(2, 'c'))
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.enumerate(): Enumerate<RangeFrom<A>> = Enumerate.new(this)

/**
 * Creates an iterator which can use the [peek] and [peekMut] methods
 * to look at the next element of the iterator without consuming it. See
 * their documentation for more information.
 *
 * Note that the underlying iterator is still advanced when [peek] or
 * [peekMut] are called for the first time: In order to retrieve the
 * next element, [next] is called on the underlying iterator, hence any
 * side effects (i.e. anything other than fetching the next value) of
 * the [next] method will occur.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val xs = listOf(1, 2, 3)
 * var iter = xs.intoIter().peekable()
 * // peek() lets us see into the future
 * check(iter.peek() == 1)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * // we can peek() multiple times, the iterator won't advance
 * check(iter.peek() == 3)
 * check(iter.peek() == 3)
 * check(iter.next() == 3)
 * // after the iterator is finished, so is peek()
 * check(iter.peek() == null)
 * check(iter.next() == null)
 * ```
 *
 * Using [peekMut] to mutate the next item without advancing the
 * iterator:
 *
 * ```kotlin
 * val xs = listOf(1, 2, 3)
 * var iter = xs.intoIter().peekable()
 * // `peekMut()` lets us see into the future
 * check(iter.peekMut() == RustMutableReference(allocateNativeCell(1, PrimitiveLayouts.I32), PrimitiveLayouts.I32))
 * check(iter.peekMut() == RustMutableReference(allocateNativeCell(1, PrimitiveLayouts.I32), PrimitiveLayouts.I32))
 * check(iter.next() == 1)
 * when (val matchVal = iter.peekMut()) {
 *     null -> {}
 *     else -> {
 *         val p = matchVal
 *         check(p == 2)
 *         // put a value into the iterator
 *         p = 1000
 *     }
 * }
 * // The value reappears as the iterator continues
 * check(iter.collect<Vec>() == mutableListOf(1000, 3))
 * ```
 * [peek]: Peekable.peek
 * [peekMut]: Peekable.peekMut
 * [next]: Iterator.next
 */
public fun <A : Step<A>> RangeFrom<A>.peekable(): Peekable<RangeFrom<A>> = Peekable.new(this)

/**
 * Creates an iterator that [skip]s elements based on a predicate.
 *
 * [skip]: Iterator.skip
 *
 * `skipWhile()` takes a closure as an argument. It will call this
 * closure on each element of the iterator, and ignore elements
 * until it returns `false`.
 *
 * After `false` is returned, `skipWhile()`s job is over, and the
 * rest of the elements are yielded.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(-1, 0, 1)
 * var iter = ArrayDeque((a).toList()).skipWhile({ x -> x.isNegative() })
 * check(iter.removeFirstOrNull() == 0)
 * check(iter.removeFirstOrNull() == 1)
 * check(iter.removeFirstOrNull() == null)
 * ```
 *
 * Because the closure passed to `skipWhile()` takes a reference, and many
 * iterators iterate over references, this leads to a possibly confusing
 * situation, where the type of the closure argument is a double reference:
 *
 * ```kotlin
 * val s = listOf(-1, 0, 1)
 * var iter = s.iter().skipWhile({ x -> x < 0 })
 * // need two *s!
 * check(iter.next() == 0)
 * check(iter.next() == 1)
 * check(iter.next() == null)
 * ```
 *
 * Stopping after an initial `false`:
 *
 * ```kotlin
 * val a = listOf(-1, 0, 1, -2)
 * var iter = a.intoIter().skipWhile({ x -> x < 0 })
 * check(iter.next() == 0)
 * check(iter.next() == 1)
 * // while this would have been false, since we already got a false,
 * // skipWhile() isn't used any more
 * check(iter.next() == -2)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.skipWhile(predicate: (A) -> Boolean): SkipWhile<RangeFrom<A>, (A) -> Boolean> = SkipWhile.new(this, predicate)

/**
 * Creates an iterator that yields elements based on a predicate.
 *
 * `takeWhile()` takes a closure as an argument. It will call this
 * closure on each element of the iterator, and yield elements
 * while it returns `true`.
 *
 * After `false` is returned, `takeWhile()`s job is over, and the
 * rest of the elements are ignored.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(-1, 0, 1)
 * var iter = ArrayDeque((a).toList()).takeWhile({ x -> x.isNegative() })
 * check(iter.removeFirstOrNull() == -1)
 * check(iter.removeFirstOrNull() == null)
 * ```
 *
 * Because the closure passed to `takeWhile()` takes a reference, and many
 * iterators iterate over references, this leads to a possibly confusing
 * situation, where the type of the closure is a double reference:
 *
 * ```kotlin
 * val s = listOf(-1, 0, 1)
 * var iter = s.iter().takeWhile({ x -> x < 0 })
 * // need two *s!
 * check(iter.next() == -1)
 * check(iter.next() == null)
 * ```
 *
 * Stopping after an initial `false`:
 *
 * ```kotlin
 * val a = listOf(-1, 0, 1, -2)
 * var iter = a.intoIter().takeWhile({ x -> x < 0 })
 * check(iter.next() == -1)
 * // We have more elements that are less than zero, but since we already
 * // got a false, takeWhile() ignores the remaining elements.
 * check(iter.next() == null)
 * ```
 *
 * Because `takeWhile()` needs to look at the value in order to see if it
 * should be included or not, consuming iterators will see that it is
 * removed:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3, 4)
 * var iter = a.intoIter()
 * val result: List<Int> = iter.byRef().takeWhile({ n -> n != 3 }).toMutableList()
 * check(result == listOf(1, 2))
 * val result1: List<Int> = iter.toMutableList()
 * check(result1 == listOf(4))
 * ```
 *
 * The `3` is no longer there, because it was consumed in order to see if
 * the iteration should stop, but wasn't placed back into the iterator.
 */
public fun <A : Step<A>> RangeFrom<A>.takeWhile(predicate: (A) -> Boolean): TakeWhile<RangeFrom<A>, (A) -> Boolean> = TakeWhile.new(this, predicate)

/**
 * Creates an iterator that both yields elements based on a predicate and maps.
 *
 * `mapWhile()` takes a closure as an argument. It will call this
 * closure on each element of the iterator, and yield elements
 * while it returns [`Some`][Some].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(-1, 4, 0, 1)
 * var iter = ArrayDeque((a).toList()).mapWhile({ x -> 16.checkedDiv(x.toInt()) })
 * check(iter.removeFirstOrNull() == -16)
 * check(iter.removeFirstOrNull() == 4)
 * check(iter.removeFirstOrNull() == null)
 * ```
 *
 * Here's the same example, but with [takeWhile] and [map]:
 *
 * [takeWhile]: Iterator.takeWhile
 * [map]: Iterator.map
 *
 * ```kotlin
 * val a = intArrayOf(-1, 4, 0, 1)
 * var iter = a.map({ x -> 16.checkedDiv(x) }).takeWhile({ x -> x != null }).map({ x -> x!! })
 * check(iter.next() == -16)
 * check(iter.next() == 4)
 * check(iter.next() == null)
 * ```
 *
 * Stopping after an initial [None]:
 *
 * ```kotlin
 * val a = listOf(0, 1, 2, -3, 4, 5, -6)
 * val iter = a.intoIter().mapWhile({ x -> UInt.tryFrom(x).ok() })
 * val vec = iter.collect()
 * // We have more elements that could fit in u32 (such as 4, 5), but `mapWhile` returned `None` for `- 3`
 * // (as the `predicate` returned `None`) and `collect` stops at the first `None` encountered.
 * check(vec == listOf(0, 1, 2))
 * ```
 *
 * Because `mapWhile()` needs to look at the value in order to see if it
 * should be included or not, consuming iterators will see that it is
 * removed:
 *
 * ```kotlin
 * val a = listOf(1, 2, -3, 4)
 * var iter = a.intoIter()
 * val result: List<UInt> = iter.byRef().mapWhile({ n -> UInt.tryFrom(n).ok() }).toMutableList()
 * check(result == listOf(1u, 2u))
 * val result1: List<Int> = iter.toMutableList()
 * check(result1 == listOf(4))
 * ```
 *
 * The `- 3` is no longer there, because it was consumed in order to see if
 * the iteration should stop, but wasn't placed back into the iterator.
 *
 * Note that unlike [takeWhile] this iterator is **not** fused.
 * It is also not specified what this iterator returns after the first [None] is returned.
 * If you need a fused iterator, use [fuse].
 *
 * [fuse]: Iterator.fuse
 */
public fun <A : Step<A>, B> RangeFrom<A>.mapWhile(predicate: (A) -> B?): MapWhile<RangeFrom<A>, (A) -> B?> = MapWhile.new(this, predicate)

/**
 * Creates an iterator that skips the first `n` elements.
 *
 * `skip(n)` skips elements until `n` elements are skipped or the end of the
 * iterator is reached (whichever happens first). After that, all the remaining
 * elements are yielded. In particular, if the original iterator is too short,
 * then the returned iterator is empty.
 *
 * Rather than overriding this method directly, instead override the `nth` method.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().skip(2)
 * check(iter.next() == 3)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.skip(n: Int): Skip<RangeFrom<A>> = Skip.new(this, n)

/**
 * Creates an iterator that yields the first `n` elements, or fewer
 * if the underlying iterator ends sooner.
 *
 * `take(n)` yields elements until `n` elements are yielded or the end of
 * the iterator is reached (whichever happens first).
 * The returned iterator is a prefix of length `n` if the original iterator
 * contains at least `n` elements, otherwise it contains all of the
 * (fewer than `n`) elements of the original iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().take(2)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * `take()` is often used with an infinite iterator, to make it finite:
 *
 * ```kotlin
 * var iter = (0 until Int.MAX_VALUE).take(3)
 * check(iter.next() == 0)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * If less than `n` elements are available,
 * `take` will limit itself to the size of the underlying iterator:
 *
 * ```kotlin
 * val v = listOf(1, 2)
 * var iter = v.intoIter().take(5)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * Use [byRef] to take from the iterator without consuming it, and then
 * continue using the original iterator:
 *
 * ```kotlin
 * var words = ArrayDeque(listOf("hello", "world", "of", "Rust"))
 * // Take the first two words.
 * val helloWorld = words.byRef().take(2).collect()
 * check(helloWorld == mutableListOf("hello", "world"))
 * // Collect the rest of the words.
 * // We can only do this because we used `byRef` earlier.
 * val ofRust = words.collect()
 * check(ofRust == mutableListOf("of", "Rust"))
 * ```
 *
 * [byRef]: Iterator.byRef
 */
public fun <A : Step<A>> RangeFrom<A>.take(n: Int): Take<RangeFrom<A>> = Take.new(this, n)

/**
 * An iterator adapter which, like [fold], holds internal state, but
 * unlike [fold], produces a new iterator.
 *
 * [fold]: Iterator.fold
 *
 * `scan()` takes two arguments: an initial value which seeds the internal
 * state, and a closure with two arguments, the first being a mutable
 * reference to the internal state and the second an iterator element.
 * The closure can assign to the internal state to share state between
 * iterations.
 *
 * On iteration, the closure will be applied to each element of the
 * iterator and the return value from the closure, an [Option], is
 * returned by the `next` method. Thus the closure can return
 * `Some(value)` to yield `value`, or `None` to end the iteration.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3, 4)
 * var iter = a.intoIter().scan(1, closure@{ state, x ->
 *     // each iteration, we'll multiply the state by the element ...
 *     state = state * x
 *     // ... and terminate if the state exceeds 6
 *     if (state > 6) {
 *         return@closure null
 *     }
 *     // ... else yield the negation of the state
 *     -state
 * })
 * check(iter.next() == -1)
 * check(iter.next() == -2)
 * check(iter.next() == -6)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>, St, B> RangeFrom<A>.scan(initialState: St, f: (St, A) -> B?): Scan<RangeFrom<A>, St, (St, A) -> B?> = Scan.new(this, initialState, f)

/**
 * Creates an iterator that works like map, but flattens nested structure.
 *
 * The [map] adapter is very useful, but only when the closure
 * argument produces values. If it produces an iterator instead, there's
 * an extra layer of indirection. `flatMap()` will remove this extra layer
 * on its own.
 *
 * You can think of `flatMap(f)` as the semantic equivalent
 * of [map]ping, and then [flatten]ing as in `map(f).flatten()`.
 *
 * Another way of thinking about `flatMap()`: [map]s closure returns
 * one item for each element, and `flatMap()`s closure returns an
 * iterator for each element.
 *
 * [map]: Iterator.map
 * [flatten]: Iterator.flatten
 *
 * # Examples
 *
 * ```kotlin
 * val words = listOf("alpha", "beta", "gamma")
 * // chars() returns an iterator
 * val merged: String = words.flatMap({ s -> s.chars() }).joinToString("")
 * check(merged == "alphabetagamma")
 * ```
 */
public fun <A : Step<A>, U> RangeFrom<A>.flatMap(f: (A) -> U): FlatMap<RangeFrom<A>, U, (A) -> U> = FlatMap.new(this, f)

/**
 * Creates an iterator that flattens nested structure.
 *
 * This is useful when you have an iterator of iterators or an iterator of
 * things that can be turned into iterators and you want to remove one
 * level of indirection.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val data = mutableListOf(mutableListOf(1, 2, 3, 4), mutableListOf(5, 6))
 * val flattened = ArrayDeque(data).flatten().collect()
 * check(flattened == listOf(1, 2, 3, 4, 5, 6))
 * ```
 *
 * Mapping and then flattening:
 *
 * ```kotlin
 * val words = listOf("alpha", "beta", "gamma")
 * // chars() returns an iterator
 * val merged: String = words.map({ s -> s.chars() }).flatten().joinToString("")
 * check(merged == "alphabetagamma")
 * ```
 *
 * You can also rewrite this in terms of [flatMap], which is preferable
 * in this case since it conveys intent more clearly:
 *
 * ```kotlin
 * val words = listOf("alpha", "beta", "gamma")
 * // chars() returns an iterator
 * val merged: String = words.flatMap({ s -> s.chars() }).joinToString("")
 * check(merged == "alphabetagamma")
 * ```
 *
 * Flattening works on any `IntoIterator` type, including `Option` and `Result`:
 *
 * ```kotlin
 * val options = mutableListOf(123, 321, null, 231)
 * val flattenedOptions = ArrayDeque(options).flatten().collect()
 * check(flattenedOptions == listOf(123, 321, 231))
 * val results = mutableListOf(Result.success(123), Result.success(321), Result.failure(456), Result.success(231))
 * val flattenedResults = ArrayDeque(results).flatten().collect()
 * check(flattenedResults == listOf(123, 321, 231))
 * ```
 *
 * Flattening only removes one level of nesting at a time:
 *
 * ```kotlin
 * val d3 = listOf(listOf(listOf(1, 2), listOf(3, 4)), listOf(listOf(5, 6), listOf(7, 8)))
 * val d2 = d3.intoIter().flatten().collect()
 * check(d2 == listOf(listOf(1, 2), listOf(3, 4), listOf(5, 6), listOf(7, 8)))
 * val d1 = d3.intoIter().flatten().flatten().collect()
 * check(d1 == listOf(1, 2, 3, 4, 5, 6, 7, 8))
 * ```
 *
 * Here we see that `flatten()` does not perform a "deep" flatten.
 * Instead, only one level of nesting is removed. That is, if you
 * `flatten()` a three-dimensional array, the result will be
 * two-dimensional and not one-dimensional. To get a one-dimensional
 * structure, you have to `flatten()` again.
 *
 * [flatMap]: Iterator.flatMap
 */
public fun <A : Step<A>> RangeFrom<A>.flatten(): Flatten<RangeFrom<A>> = Flatten.new(this)

/**
 * Calls the given function `f` for each contiguous window of size `N` over
 * `self` and returns an iterator over the outputs of `f`. Like [slice.windows],
 * the windows during mapping overlap as well.
 *
 * In the following example, the closure is called three times with the
 * arguments `[`a`, `b`]`, `[`b`, `c`]` and `[`c`, `d`]` respectively.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     val strings = "abcd".chars().mapWindows({ param0 -> "$x+$y" }).toMutableList()
 *     check(strings == mutableListOf("a+b", "b+c", "c+d"))
 * }
 * ```
 *
 * Note that the const parameter `N` is usually inferred by the
 * destructured argument in the closure.
 *
 * The returned iterator yields 𝑘 − `N` + 1 items (where 𝑘 is the number of
 * items yielded by `self`). If 𝑘 is less than `N`, this method yields an
 * empty iterator.
 *
 * [slice.windows]: slice.windows
 *
 * # Panics
 *
 * Panics if `N` is zero.
 *
 * # Examples
 *
 * Building the sums of neighboring numbers.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     var it = listOf(1, 3, 8, 1).iter().mapWindows({ param0 -> a + b })
 *     check(it.next() == 4)
 *     // 1 + 3
 *     check(it.next() == 11)
 *     // 3 + 8
 *     check(it.next() == 9)
 *     // 8 + 1
 *     check(it.next() == null)
 * }
 * ```
 *
 * Since the elements in the following example implement `Copy`, we can
 * just copy the array and get an iterator over the windows.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     var it = "ferris".chars().mapWindows({ w: List<Any> -> w })
 *     check(it.next() == listOf('f', 'e', 'r'))
 *     check(it.next() == listOf('e', 'r', 'r'))
 *     check(it.next() == listOf('r', 'r', 'i'))
 *     check(it.next() == listOf('r', 'i', 's'))
 *     check(it.next() == null)
 * }
 * ```
 *
 * You can also use this function to check the sortedness of an iterator.
 * For the simple case, rather use [Iterator.isSorted].
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     var it = floatArrayOf(0.5f, 1.0f, 3.5f, 3.0f, 8.5f, 8.5f, Float.NaN).iter().mapWindows({ param0 -> a <= b })
 *     check(it.next() == true)
 *     // 0.5 <= 1.0
 *     check(it.next() == true)
 *     // 1.0 <= 3.5
 *     check(it.next() == false)
 *     // 3.5 <= 3.0
 *     check(it.next() == true)
 *     // 3.0 <= 8.5
 *     check(it.next() == true)
 *     // 8.5 <= 8.5
 *     check(it.next() == false)
 *     // 8.5 <= NAN
 *     check(it.next() == null)
 * }
 * ```
 *
 * For non-fused iterators, the window is reset after `None` is yielded.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     open class NonFusedIterator(public var state: Int) : Iterable<Int> {
 *         override fun iterator(): Iterator<Int> = object : AbstractIterator<Int>() {
 *             override fun computeNext() {
 *                 when (val v = this@NonFusedIterator.next()) {
 *                     null -> done()
 *                     else -> setNext(v)
 *                 }
 *             }
 *         }
 *
 *         public open fun next(): Int? {
 *             val value = this.state
 *             this.state = this.state + 1
 *             // Skip every 5th number
 *             return if ((value + 1) % 5 == 0) {
 *                 null
 *             } else {
 *                 value
 *             }
 *         }
 *     }
 *     var iter = NonFusedIterator.default()
 *     check(iter.next() == 0)
 *     check(iter.next() == 1)
 *     check(iter.next() == 2)
 *     check(iter.next() == 3)
 *     check(iter.next() == null)
 *     check(iter.next() == 5)
 *     check(iter.next() == 6)
 *     check(iter.next() == 7)
 *     check(iter.next() == 8)
 *     check(iter.next() == null)
 *     check(iter.next() == 10)
 *     check(iter.next() == 11)
 *     var iter1 = NonFusedIterator.default().mapWindows({ arr: List<Any> -> arr })
 *     check(iter1.next() == listOf(0, 1))
 *     check(iter1.next() == listOf(1, 2))
 *     check(iter1.next() == listOf(2, 3))
 *     check(iter1.next() == null)
 *     check(iter1.next() == listOf(5, 6))
 *     check(iter1.next() == listOf(6, 7))
 *     check(iter1.next() == listOf(7, 8))
 *     check(iter1.next() == null)
 *     check(iter1.next() == listOf(10, 11))
 *     check(iter1.next() == listOf(11, 12))
 *     check(iter1.next() == listOf(12, 13))
 *     check(iter1.next() == null)
 * }
 * ```
 */
public fun <A : Step<A>, R> RangeFrom<A>.mapWindows(f: (List<A>) -> R, n: Int = 0): MapWindows<RangeFrom<A>, (List<A>) -> R> = MapWindows.new(this, f, n)

/**
 * Creates an iterator which ends after the first [None].
 *
 * After an iterator returns [None], future calls may or may not yield
 * [Some] again. `fuse()` adapts an iterator, ensuring that after a
 * [None] is given, it will always return [None] forever.
 *
 * Note that the [Fuse] wrapper is a no-op on iterators that implement
 * the [FusedIterator] trait. `fuse()` may therefore behave incorrectly
 * if the [FusedIterator] trait is improperly implemented.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * ```kotlin
 * // an iterator which alternates between Some and None
 * open class Alternate(public var state: Int) : Iterable<Int> {
 *     override fun iterator(): Iterator<Int> = object : AbstractIterator<Int>() {
 *         override fun computeNext() {
 *             when (val v = this@Alternate.next()) {
 *                 null -> done()
 *                 else -> setNext(v)
 *             }
 *         }
 *     }
 *
 *     public open fun next(): Int? {
 *         val value = this.state
 *         this.state = this.state + 1
 *         // if it's even, Some(i32), else None
 *         return (value % 2 == 0).thenSome(value)
 *     }
 * }
 * var iter = Alternate(state = 0)
 * // we can see our iterator going back and forth
 * check(iter.next() == 0)
 * check(iter.next() == null)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * // however, once we fuse it...
 * var iter1 = iter.fuse()
 * check(iter1.next() == 4)
 * check(iter1.next() == null)
 * // it will always return `None` after the first time.
 * check(iter1.next() == null)
 * check(iter1.next() == null)
 * check(iter1.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.fuse(): Fuse<RangeFrom<A>> = Fuse.new(this)

/**
 * Does something with each element of an iterator, passing the value on.
 *
 * When using iterators, you'll often chain several of them together.
 * While working on such code, you might want to check out what's
 * happening at various parts in the pipeline. To do that, insert
 * a call to `inspect()`.
 *
 * It's more common for `inspect()` to be used as a debugging tool than to
 * exist in your final code, but applications may find it useful in certain
 * situations when errors need to be logged before being discarded.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 4, 2, 3)
 * // this iterator sequence is complex.
 * val sum = a.iter().cloned().filter({ x -> x % 2 == 0 }).fold(0, { sum, i -> sum + i })
 * println("$sum")
 * // let's add some inspect() calls to investigate what's happening
 * val sum1 = a.iter().cloned().inspect({ x -> println("about to filter: $x") }).filter({ x -> x % 2 == 0 }).inspect({ x -> println("made it through filter: $x") }).fold(0, { sum1, i -> sum1 + i })
 * println("$sum1")
 * ```
 *
 * This will print:
 *
 * ```text
 * 6
 * about to filter: 1
 * about to filter: 4
 * made it through filter: 4
 * about to filter: 2
 * made it through filter: 2
 * about to filter: 3
 * 6
 * ```
 *
 * Logging errors before discarding them:
 *
 * ```kotlin
 * val lines = listOf("1", "2", "a")
 * val sum: Int = lines.map({ line -> (line.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))) }).inspect({ num ->
 *     when (val matchVal = num) {
 *         is Err -> {
 *             val (e) = matchVal
 *             println("Parsing error: $e")
 *         }
 *         else -> {}
 *     }
 * }).mapNotNull(Result.ok).sum()
 * println("Sum: $sum")
 * ```
 *
 * This will print:
 *
 * ```text
 * Parsing error: invalid digit found in string
 * Sum: 3
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.inspect(f: (A) -> Unit): Inspect<RangeFrom<A>, (A) -> Unit> = Inspect.new(this, f)

/**
 * Creates a "by reference" adapter for this instance of `Iterator`.
 *
 * Consuming method calls (direct or indirect calls to `next`)
 * on the "by reference" adapter will consume the original iterator,
 * but ownership-taking methods (those with a `self` parameter)
 * only take ownership of the "by reference" iterator.
 *
 * This is useful for applying ownership-taking methods
 * (such as `take` in the example below)
 * without giving up ownership of the original iterator,
 * so you can use the original iterator afterwards.
 *
 * Uses [`impl.I.Iterator.Sized.Iterator.forLoop.mut.I`](Iterator#impl-Iterator-for-%26mut+I).
 *
 * # Examples
 *
 * ```kotlin
 * var words = ArrayDeque(listOf("hello", "world", "of", "Rust"))
 * // Take the first two words.
 * val helloWorld = words.byRef().take(2).collect()
 * check(helloWorld == mutableListOf("hello", "world"))
 * // Collect the rest of the words.
 * // We can only do this because we used `byRef` earlier.
 * val ofRust = words.collect()
 * check(ofRust == mutableListOf("of", "Rust"))
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.byRef(): RangeFrom<A> = this

/**
 * Transforms an iterator into a collection.
 *
 * `collect()` takes ownership of an iterator and produces whichever
 * collection type you request. The iterator itself carries no knowledge of
 * the eventual container; the target collection is chosen entirely by the
 * type you ask `collect()` to return. This makes `collect()` one of the
 * more powerful methods in the standard library, and it shows up in a wide
 * variety of contexts.
 *
 * The most basic pattern in which `collect()` is used is to turn one
 * collection into another. You take a collection, call [iter] on it,
 * do a bunch of transformations, and then `collect()` at the end.
 *
 * `collect()` can also create instances of types that are not typical
 * collections. For example, a [String] can be built from [char]s,
 * and an iterator of [`Result.T.E`][Result] items can be collected
 * into `Result<Collection<T>, E>`. See the examples below for more.
 *
 * Because `collect()` is so general, it can cause problems with type
 * inference. As such, `collect()` is one of the few times you'll see
 * the syntax affectionately known as the `turbofish`: `<>`. This
 * helps the inference algorithm understand specifically which collection
 * you're trying to collect into.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled: List<Int> = a.iter().map({ x -> x * 2 }).toMutableList()
 * check(mutableListOf(2, 4, 6) == doubled)
 * ```
 *
 * Note that we needed the `: List<Int>` on the left-hand side. This is because
 * we could collect into, for example, a [VecDeque.T] instead:
 *
 * [VecDeque.T]: ../../std/collections/struct.VecDeque.html
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled: VecDeque<Int> = a.iter().map({ x -> x * 2 }).collect()
 * check(2 == doubled[0])
 * check(4 == doubled[1])
 * check(6 == doubled[2])
 * ```
 *
 * Using the `turbofish` instead of annotating `doubled`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled = a.iter().map({ x -> x * 2 }).toMutableList()
 * check(mutableListOf(2, 4, 6) == doubled)
 * ```
 *
 * Because `collect()` only cares about what you're collecting into, you can
 * still use a partial type hint, `_`, with the turbofish:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled = a.iter().map({ x -> x * 2 }).collect<Vec>()
 * check(mutableListOf(2, 4, 6) == doubled)
 * ```
 *
 * Using `collect()` to make a [String]:
 *
 * ```kotlin
 * val chars = listOf('g', 'd', 'k', 'k', 'n')
 * val hello: String = chars.intoIter().map({ x -> x.toUByte() }).map({ x -> (x + 1).toInt().toChar() }).joinToString("")
 * check("hello" == hello)
 * ```
 *
 * If you have a list of [`Result.T.E`][Result]s, you can use `collect()` to
 * see if any of them failed:
 *
 * ```kotlin
 * val results = listOf(Result.success(1), Result.failure("nope"), Result.success(3), Result.failure("bad"))
 * val result = results.intoIter().collect()
 * // gives us the first error
 * check(Result.failure("nope") == result)
 * val results1 = listOf(Result.success(1), Result.success(3))
 * val result1 = results1.intoIter().collect()
 * // gives us the list of answers
 * check(Result.success(mutableListOf(1, 3)) == result1)
 * ```
 *
 * [iter]: Iterator.next
 * [String]: ../../std/string/struct.String.html
 * [char]: type@char
 */
public inline fun <A : Step<A>, reified B> RangeFrom<A>.collect(): B {
    if (false) {
        val hint = this.sizeHint()
        check(hint.second.isNoneOr({ high -> high >= hint.first })) { "Malformed size_hint $hint" }
    }
    return FromIterator.fromIter(this)
}

/**
 * Fallibly transforms an iterator into a collection, short circuiting if
 * a failure is encountered.
 *
 * `tryCollect()` is a variation of [`collect`][collect] that allows fallible
 * conversions during collection. Its main use case is simplifying conversions from
 * iterators yielding [`Option.T`][Option] into `Option<Collection<T >>`, or similarly for other [Try]
 * types (e.g. [Result]).
 *
 * Importantly, `tryCollect()` doesn't require that the outer [Try] type also implements [FromIterator];
 * only the inner type produced on `Try.Output` must implement it. Concretely,
 * this means that collecting into `ControlFlow<_, List<Int >>` is valid because `List<Int>` implements
 * [FromIterator], even though [ControlFlow] doesn't.
 *
 * Also, if a failure is encountered during `tryCollect()`, the iterator is still valid and
 * may continue to be used, in which case it will continue iterating starting after the element that
 * triggered the failure. See the last example below for an example of how this works.
 *
 * # Examples
 * Successfully collecting an iterator of `Option<Int>` into `Option<List<Int >>`:
 * ```kotlin
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u = mutableListOf(1, 2, 3)
 *     val v = ArrayDeque(u).tryCollect<List<Int>>()
 *     check(v == mutableListOf(1, 2, 3))
 * }
 * ```
 *
 * Failing to collect in the same way:
 * ```kotlin
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u = mutableListOf(1, 2, null, 3)
 *     val v = ArrayDeque(u).tryCollect<List<Int>>()
 *     check(v == null)
 * }
 * ```
 *
 * A similar example, but with `Result`:
 * ```kotlin
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u: List<Result<Int>> = mutableListOf(Result.success(1), Result.success(2), Result.success(3))
 *     val v = ArrayDeque(u).tryCollect<List<Int>>()
 *     check(v == Result.success(mutableListOf(1, 2, 3)))
 *     val u1 = mutableListOf(Result.success(1), Result.success(2), Result.failure(Unit), Result.success(3))
 *     val v1 = ArrayDeque(u1).tryCollect<List<Int>>()
 *     check(v1 == Result.failure(Unit))
 * }
 * ```
 *
 * Finally, even [ControlFlow] works, despite the fact that it
 * doesn't implement [FromIterator]. Note also that the iterator can
 * continue to be used, even if a failure is encountered:
 *
 * ```kotlin
 * import core.ops.controlflow.Break
 * import core.ops.controlflow.Continue
 *
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u = listOf(Continue(1), Continue(2), Break(3), Continue(4), Continue(5))
 *     var it = u.intoIter()
 *     val v = it.tryCollect<Vec>()
 *     check(v == Break(3))
 *     val v1 = it.tryCollect<Vec>()
 *     check(v1 == Continue(mutableListOf(4, 5)))
 * }
 * ```
 *
 * [collect]: Iterator.collect
 */
public fun <Output, Residual, A : Step<A>, B> RangeFrom<A>.tryCollect(): ChangeOutputType<A, B> where Residual : Residual<Output, Any?> = tryProcess(ByRefSized(this), { i -> i.collect() })

/**
 * Collects all the items from an iterator into a collection.
 *
 * This method consumes the iterator and adds all its items to the
 * passed collection. The collection is then returned, so the call chain
 * can be continued.
 *
 * This is useful when you already have a collection and want to add
 * the iterator items to it.
 *
 * This method is a convenience method to call [Extend.extend](trait.Extend.html),
 * but instead of being called on a collection, it's called on an iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterCollectInto)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     var vec: List<Int> = mutableListOf(0, 1)
 *     a.iter().map({ x -> x * 2 }).collectInto(vec)
 *     a.iter().map({ x -> x * 10 }).collectInto(vec)
 *     check(vec == mutableListOf(0, 1, 2, 4, 6, 10, 20, 30))
 * }
 * ```
 *
 * `List` can have a manual set capacity to avoid reallocating it:
 *
 * ```kotlin
 * @feature(iterCollectInto)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     var vec: List<Int> = ArrayList(6)
 *     a.iter().map({ x -> x * 2 }).collectInto(vec)
 *     a.iter().map({ x -> x * 10 }).collectInto(vec)
 *     check(6 == vec.capacity())
 *     check(vec == mutableListOf(2, 4, 6, 10, 20, 30))
 * }
 * ```
 *
 * The returned mutable reference can be used to continue the call chain:
 *
 * ```kotlin
 * @feature(iterCollectInto)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     var vec: List<Int> = ArrayList(6)
 *     val count = a.iter().collectInto(vec).iter().count()
 *     check(count == vec.size)
 *     check(vec == mutableListOf(1, 2, 3))
 *     val count1 = a.iter().collectInto(vec).iter().count()
 *     check(count1 == vec.size)
 *     check(vec == mutableListOf(1, 2, 3, 1, 2, 3))
 * }
 * ```
 */
public fun <A : Step<A>, E> RangeFrom<A>.collectInto(collection: E): E {
    collection.extend(this)
    return collection
}

/**
 * Consumes an iterator, creating two collections from it.
 *
 * The predicate passed to `partition()` can return `true`, or `false`.
 * `partition()` returns a pair, all of the elements for which it returned
 * `true`, and all of the elements for which it returned `false`.
 *
 * See also [isPartitioned] and [partitionInPlace].
 *
 * [isPartitioned]: Iterator.isPartitioned
 * [partitionInPlace]: Iterator.partitionInPlace
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val (even: Vec, odd: Vec) = a.intoIter().partition({ n -> n % 2 == 0 })
 * check(even == listOf(2))
 * check(odd == listOf(1, 3))
 * ```
 */
public fun <A : Step<A>, B> RangeFrom<A>.partition(f: (A) -> Boolean, defaultBFn: () -> B): Pair<B, B> {
    fun <T, B> extend(f1: (T) -> Boolean, left: B, right: B): (Unit, T) -> Unit =
        { x ->
            if (f1(x)) {
                left.extendOne(x)
            } else {
                right.extendOne(x)
            }
        }
    val left: B = defaultBFn()
    val right: B = defaultBFn()
    this.fold(Unit, extend(f, left, right))
    return Pair(left, right)
}

/**
 * Reorders the elements of this iterator *in-place* according to the given predicate,
 * such that all those that return `true` precede all those that return `false`.
 * Returns the number of `true` elements found.
 *
 * The relative order of partitioned items is not maintained.
 *
 * # Current implementation
 *
 * The current algorithm tries to find the first element for which the predicate evaluates
 * to false and the last element for which it evaluates to true, and repeatedly swaps them.
 *
 * Time complexity: *O*(*n*)
 *
 * See also [isPartitioned] and [partition].
 *
 * [isPartitioned]: Iterator.isPartitioned
 * [partition]: Iterator.partition
 *
 * # Examples
 *
 * ```kotlin
 * @feature(iterPartitionInPlace)
 * public fun doctestEntry() {
 *     var a = mutableListOf(1, 2, 3, 4, 5, 6, 7)
 *     // Partition in-place between evens and odds
 *     val i = ArrayDeque(a).partitionInPlace({ n -> n % 2 == 0 })
 *     check(i == 3)
 *     check(a[0 until i].all({ n -> n % 2 == 0 }))
 *     // evens
 *     check(a[i until a.size].all({ n -> n % 2 == 1 }))
 *     // odds
 * }
 * ```
 */
public fun <A : Step<A>, T> RangeFrom<A>.partitionInPlace(predicate: (T) -> Boolean): Int {
    fun <T> isFalse(predicate1: (T) -> Boolean, trueCount: RustMutableReference<Int>): (T) -> Boolean {
        val trueCount1 = trueCount
        return { x ->
            val p = predicate1(x)
            (trueCount1).let { targetPlace ->
                var currentValue = targetPlace.read()
                currentValue += ((if (p) 1 else 0))
                targetPlace.write(currentValue)
            }
            !p
        }
    }
    fun <T> isTrue(predicate1: (T) -> Boolean): (T) -> Boolean = { x -> predicate1(x) }
    val localStorageL2372C8 = AddressableLocal(0, PrimitiveLayouts.I32)
    var trueCount by localStorageL2372C8
    while (true) {
        val matchVal = this.indexOf(isFalse(predicate, RustMutableReference(localStorageL2372C8.asMutPtr(), localStorageL2372C8.layout))).takeIf { it >= 0 }
        if (matchVal == null) break
        val head = matchVal
        when (val matchVal1 = this.rfind(isTrue(predicate))) {
            null -> {
                break
            }
            else -> {
                val tail = matchVal1
                swap(head, tail)
                trueCount += 1
            }
        }
    }
    return trueCount
}

/**
 * Checks if the elements of this iterator are partitioned according to the given predicate,
 * such that all those that return `true` precede all those that return `false`.
 *
 * See also [partition] and [partitionInPlace].
 *
 * [partition]: Iterator.partition
 * [partitionInPlace]: Iterator.partitionInPlace
 *
 * # Examples
 *
 * ```kotlin
 * @feature(iterIsPartitioned)
 * public fun doctestEntry() {
 *     check("Iterator".chars().isPartitioned(Char.isUppercase))
 *     check(!"IntoIterator".chars().isPartitioned(Char.isUppercase))
 * }
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.isPartitioned(predicate: (A) -> Boolean): Boolean = this.all(predicate) || !this.any(predicate)

/**
 * An iterator method that applies a function as long as it returns
 * successfully, producing a single, final value.
 *
 * `tryFold()` takes two arguments: an initial value, and a closure with
 * two arguments: an `accumulator`, and an element. The closure either
 * returns successfully, with the value that the accumulator should have
 * for the next iteration, or it returns failure, with an error value that
 * is propagated back to the caller immediately (short-circuiting).
 *
 * The initial value is the value the accumulator will have on the first
 * call. If applying the closure succeeded against every element of the
 * iterator, `tryFold()` returns the final accumulator as success.
 *
 * Folding is useful whenever you have a collection of something, and want
 * to produce a single value from it.
 *
 * # Note to Implementors
 *
 * Several of the other (forward) methods have default implementations in
 * terms of this one, so try to implement this explicitly if it can
 * do something better than the default `for` loop implementation.
 *
 * In particular, try to have this call `tryFold()` on the internal parts
 * from which this iterator is composed. If multiple calls are needed,
 * the `?` operator may be convenient for chaining the accumulator value
 * along, but beware any invariants that need to be upheld before those
 * early returns. This is a `self` method, so iteration needs to be
 * resumable after hitting an error here.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // the checked sum of all of the elements of the array
 * val sum = a.intoIter().tryFold(0, { acc, x -> acc.checkedAdd(x) })
 * check(sum == 6)
 * ```
 *
 * Short-circuiting:
 *
 * ```kotlin
 * val a = listOf(10, 20, 30, 100, 40, 50)
 * var iter = a.intoIter()
 * // This sum overflows when adding the 100 element
 * val sum = iter.tryFold(0, { acc, x -> acc.checkedAdd(x) })
 * check(sum == null)
 * // Because it short-circuited, the remaining elements are still
 * // available through the iterator.
 * check(iter.len() == 2)
 * check(iter.next() == 40)
 * ```
 *
 * While you cannot `break` from a closure, the [ControlFlow] type allows
 * a similar idea:
 *
 * ```kotlin
 * import std.ops.ControlFlow
 *
 * val triangular = (1 until 30).tryFold(0, { prev, x ->
 *     when (val matchVal = prev.checkedAdd(x)) {
 *         null -> {
 *             ControlFlow.Break(prev)
 *         }
 *         else -> {
 *             val next = matchVal
 *             ControlFlow.Continue(next)
 *         }
 *     }
 * })
 * check(triangular == ControlFlow.Break(120))
 * val triangular1 = (1 until 30).tryFold(0uL, { prev, x ->
 *     when (val matchVal = prev.checkedAdd(x)) {
 *         null -> {
 *             ControlFlow.Break(prev)
 *         }
 *         else -> {
 *             val next = matchVal
 *             ControlFlow.Continue(next)
 *         }
 *     }
 * })
 * check(triangular1 == ControlFlow.Continue(435))
 * ```
 */
public fun <Residual, A : Step<A>, B, R> RangeFrom<A>.tryFold(init: B, f: (B, A) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?> {
    var accum = init
    while (true) {
        val matchVal = this.next()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryResult = f(accum, x)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    return accum
}

/**
 * An iterator method that applies a fallible function to each item in the
 * iterator, stopping at the first error and returning that error.
 *
 * This can also be thought of as the fallible form of [forEach]
 * or as the stateless version of [tryFold].
 *
 * [forEach]: Iterator.forEach
 * [tryFold]: Iterator.tryFold
 *
 * # Examples
 *
 * ```kotlin
 * import std.fs.rename
 * import std.io.Write
 * import std.io.stdout
 * import std.path.Path
 *
 * val data = listOf("noTea.txt", "staleBread.json", "torrentialRain.png")
 * val res = ArrayDeque(data).tryForEach({ x -> stdout().appendLine("$x") })
 * check(res.isOk())
 * var it = ArrayDeque(data).cloned()
 * val res1 = it.tryForEach({ x -> rename(x, Path.new(x).withExtension("old")) })
 * check(res1.isErr())
 * // It short-circuited, so the remaining items are still in the iterator:
 * check(it.removeFirstOrNull() == "staleBread.json")
 * ```
 *
 * The [ControlFlow] type can be used with this method for the situations
 * in which you'd use `break` and `continue` in a normal loop:
 *
 * ```kotlin
 * import std.ops.ControlFlow
 *
 * val r = (2 until 100).tryForEach(closure@{ x ->
 *     if (323 % x == 0) {
 *         return@closure ControlFlow.Break(x)
 *     }
 *     ControlFlow.Continue(Unit)
 * })
 * check(r == ControlFlow.Break(17))
 * ```
 */
public fun <Residual, A : Step<A>, R> RangeFrom<A>.tryForEach(f: (A) -> R): R where R : Try<R, Unit, Residual>, Residual : Residual<Output, Any?> {
    fun <T, R> call(f1: (T) -> R): (Unit, T) -> R = { x -> f1(x) }
    return this.tryFold(Unit, call(f))
}

/**
 * Folds every element into an accumulator by applying an operation,
 * returning the final result.
 *
 * `fold()` takes two arguments: an initial value, and a closure with two
 * arguments: an `accumulator`, and an element. The closure returns the value that
 * the accumulator should have for the next iteration.
 *
 * The initial value is the value the accumulator will have on the first
 * call.
 *
 * After applying this closure to every element of the iterator, `fold()`
 * returns the accumulator.
 *
 * This operation is sometimes called `reduce` or `inject`.
 *
 * Folding is useful whenever you have a collection of something, and want
 * to produce a single value from it.
 *
 * Note: `fold()`, and similar methods that traverse the entire iterator,
 * might not terminate for infinite iterators, even on traits for which a
 * result is determinable in finite time.
 *
 * Note: [reduce] can be used to use the first element as the initial
 * value, if the accumulator type and item type is the same.
 *
 * Note: `fold()` combines elements in a *left-associative* fashion. For associative
 * operators like `+`, the order the elements are combined in is not important, but for non-associative
 * operators like `-` the order will affect the final result.
 * For a *right-associative* version of `fold()`, see [DoubleEndedIterator.rfold].
 *
 * # Note to Implementors
 *
 * Several of the other (forward) methods have default implementations in
 * terms of this one, so try to implement this explicitly if it can
 * do something better than the default `for` loop implementation.
 *
 * In particular, try to have this call `fold()` on the internal parts
 * from which this iterator is composed.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // the sum of all of the elements of the array
 * val sum = a.iter().fold(0, { acc, x -> acc + x })
 * check(sum == 6)
 * ```
 *
 * Let's walk through each step of the iteration here:
 *
 * | element | acc | x | result |
 * |---------|-----|---|--------|
 * |         | 0   |   |        |
 * | 1       | 0   | 1 | 1      |
 * | 2       | 1   | 2 | 3      |
 * | 3       | 3   | 3 | 6      |
 *
 * And so, our final result, `6`.
 *
 * This example demonstrates the left-associative nature of `fold()`:
 * it builds a string, starting with an initial value
 * and continuing with each element from the front until the back:
 *
 * ```kotlin
 * val numbers = listOf(1, 2, 3, 4, 5)
 * val zero = "0".toString()
 * val result = numbers.iter().fold(zero, { acc, x ->
 *     "($acc + $x)"
 * })
 * check(result == "(((((0 + 1) + 2) + 3) + 4) + 5)")
 * ```
 * It's common for people who haven't used iterators a lot to
 * use a `for` loop with a list of things to build up a result. Those
 * can be turned into `fold()`s:
 *
 * [forLoop]: ../../book/ch03-05-control-flow.html#looping-through-a-collection-with-for
 *
 * ```kotlin
 * val numbers = listOf(1, 2, 3, 4, 5)
 * var result = 0
 * // for loop:
 * for (i in numbers) {
 *     result = result + i
 * }
 * // fold:
 * val result2 = numbers.iter().fold(0, { acc, x -> acc + x })
 * // they're the same
 * check(result == result2)
 * ```
 *
 * [reduce]: Iterator.reduce
 */
public fun <A : Step<A>, B> RangeFrom<A>.fold(init: B, f: (B, A) -> B): B {
    var accum = init
    while (true) {
        val matchVal = this.next()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

/**
 * Reduces the elements to a single one, by repeatedly applying a reducing
 * operation.
 *
 * If the iterator is empty, returns [None]; otherwise, returns the
 * result of the reduction.
 *
 * The reducing function is a closure with two arguments: an `accumulator`, and an element.
 * For iterators with at least one element, this is the same as [fold]
 * with the first element of the iterator as the initial accumulator value, folding
 * every subsequent element into it.
 *
 * [fold]: Iterator.fold
 *
 * # Example
 *
 * ```kotlin
 * val reduced: Int = (1 until 10).reduce({ acc, e -> acc + e }).unwrapOr(0)
 * check(reduced == 45)
 * // Which is equivalent to doing it with `fold`:
 * val folded: Int = (1 until 10).fold(0, { acc, e -> acc + e })
 * check(reduced == folded)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.reduce(f: (A, A) -> A): A? {
    val first = (this.next() ?: return null)
    return this.fold(first, f)
}

/**
 * Reduces the elements to a single one by repeatedly applying a reducing operation. If the
 * closure returns a failure, the failure is propagated back to the caller immediately.
 *
 * The return type of this method depends on the return type of the closure. If the closure
 * returns `Result<Self.Item, E>`, then this function will return `Result<Option<Self.Item>,
 * E>`.If the closure returns`Option<Self.Item>`, then this function will return
 * `Option<Option<Self.Item >>`.
 *
 * When called on an empty iterator, this function will return either `Some(None)` or
 * `Ok(None)` depending on the type of the provided closure.
 *
 * For iterators with at least one element, this is essentially the same as calling
 * [tryFold] with the first element of the iterator as the initial accumulator value.
 *
 * [tryFold]: Iterator.tryFold
 *
 * # Examples
 *
 * Safely calculate the sum of a series of numbers:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.option.Option
 *
 * @feature(iteratorTryReduce)
 * public fun doctestEntry() {
 *     val numbers: List<Int> = mutableListOf(10, 20, 5, 23, 0)
 *     val sum = ArrayDeque(numbers).tryReduce({ x, y -> x.checkedAdd(y) })
 *     check((sum).eq(Option.Some<Int?>(58)))
 * }
 * ```
 *
 * Determine when a reduction short circuited:
 *
 * ```kotlin
 * @feature(iteratorTryReduce)
 * public fun doctestEntry() {
 *     val numbers = mutableListOf(1, 2, 3, Int.MAX_VALUE, 4, 5)
 *     val sum = ArrayDeque(numbers).tryReduce({ x, y -> x.checkedAdd(y) })
 *     check(sum == null)
 * }
 * ```
 *
 * Determine when a reduction was not performed because there are no elements:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.option.Option
 *
 * @feature(iteratorTryReduce)
 * public fun doctestEntry() {
 *     val numbers: List<Int> = mutableListOf()
 *     val sum = ArrayDeque(numbers).tryReduce({ x, y -> x.checkedAdd(y) })
 *     check((sum).eq(Option.Some<Any?>(null)))
 * }
 * ```
 *
 * Use a [Result] instead of an [Option]:
 *
 * ```kotlin
 * @feature(iteratorTryReduce)
 * public fun doctestEntry(): Result<Unit> {
 *     val numbers = mutableListOf("1", "2", "3", "4", "5")
 *     val max = ArrayDeque(numbers).tryReduce(closure@{ x, y ->
 *         if ((x.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))).getOrElse { return@closure Result.failure(it) } > (y.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))).getOrElse { return@closure Result.failure(it) }) {
 *             Result.success(x)
 *         } else {
 *             Result.success(y)
 *         }
 *     })
 *     check(max == Result.success("5"))
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun <Residual, A : Step<A>, R> RangeFrom<A>.tryReduce(f: (A, A) -> R): ChangeOutputType<R, Output?> where R : Try<R, A, Residual>, Residual : Residual<Output, Any?> {
    val first =
        when (val matchVal = this.next()) {
            null -> {
                return Try.fromOutput(null)
            }
            else -> {
                val i = matchVal
                i
            }
        }
    return when (val matchVal1 = this.tryFold(first, f).branch()) {
        is ControlFlow.Break<*, *> -> {
            val r = matchVal1.cfBreakValue()
            FromResidual.fromResidual(r)
        }
        is ControlFlow.Continue<*, *> -> {
            val i1 = matchVal1.cfContinueValue()
            Try.fromOutput(i1)
        }
    }
}

/**
 * Tests if every element of the iterator matches a predicate.
 *
 * `all()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if they all return
 * `true`, then so does `all()`. If any of them return `false`, it
 * returns `false`.
 *
 * `all()` is short-circuiting; in other words, it will stop processing
 * as soon as it finds a `false`, given that no matter what else happens,
 * the result will also be `false`.
 *
 * An empty iterator returns `true`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().all({ x -> x > 0 }))
 * check(!a.intoIter().all({ x -> x > 2 }))
 * ```
 *
 * Stopping at the first `false`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(!iter.all({ x -> x != 2 }))
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 3)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.all(f: (A) -> Boolean): Boolean {
    fun <T> check(f1: (T) -> Boolean): (Unit, T) -> ControlFlow<Unit, Unit> =
        { x ->
            if (f1(x)) {
                ControlFlow.Continue(Unit)
            } else {
                ControlFlow.Break(Unit)
            }
        }
    return this.tryFold(Unit, check(f)) == ControlFlow.Continue(Unit)
}

/**
 * Tests if any element of the iterator matches a predicate.
 *
 * `any()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if any of them return
 * `true`, then so does `any()`. If they all return `false`, it
 * returns `false`.
 *
 * `any()` is short-circuiting; in other words, it will stop processing
 * as soon as it finds a `true`, given that no matter what else happens,
 * the result will also be `true`.
 *
 * An empty iterator returns `false`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().any({ x -> x > 0 }))
 * check(!a.intoIter().any({ x -> x > 5 }))
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(iter.any({ x -> x != 2 }))
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 2)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.any(f: (A) -> Boolean): Boolean {
    fun <T> check(f1: (T) -> Boolean): (Unit, T) -> ControlFlow<Unit, Unit> =
        { x ->
            if (f1(x)) {
                ControlFlow.Break(Unit)
            } else {
                ControlFlow.Continue(Unit)
            }
        }
    return this.tryFold(Unit, check(f)) == ControlFlow.Break(Unit)
}

/**
 * Searches for an element of an iterator that satisfies a predicate.
 *
 * `find()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if any of them return
 * `true`, then `find()` returns [Some]. If they all return
 * `false`, it returns [None].
 *
 * `find()` is short-circuiting; in other words, it will stop processing
 * as soon as the closure returns `true`.
 *
 * Because `find()` takes a reference, and many iterators iterate over
 * references, this leads to a possibly confusing situation where the
 * argument is a double reference. You can see this effect in the
 * examples below, with `&& x`.
 *
 * If you need the index of the element, see [position].
 *
 * [Some]: Some
 * [position]: Iterator.position
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().indexOf({ x -> x == 2 }).takeIf { it >= 0 } == 2)
 * check(a.intoIter().indexOf({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Iterating over references:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // `iter()` yields references i.e. `Int` and `find()` takes a
 * // reference to each element.
 * check(a.iter().indexOf({ x -> x == 2 }).takeIf { it >= 0 } == 2)
 * check(a.iter().indexOf({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(iter.indexOf({ x -> x == 2 }).takeIf { it >= 0 } == 2)
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 3)
 * ```
 *
 * Note that `iter.find(f)` is equivalent to `iter.filter(f).next()`.
 */
public fun <A : Step<A>> RangeFrom<A>.find(predicate: (A) -> Boolean): A? {
    fun <T> check(predicate1: (T) -> Boolean): (Unit, T) -> ControlFlow<T, Unit> =
        { x ->
            if (predicate1(x)) {
                ControlFlow.Break(x)
            } else {
                ControlFlow.Continue(Unit)
            }
        }
    return this.tryFold(Unit, check(predicate)).breakValue()
}

/**
 * Applies function to the elements of iterator and returns
 * the first non-none result.
 *
 * `iter.findMap(f)` is equivalent to `iter.filterMap(f).next()`.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf("lol", "NaN", "2", "5")
 * val firstNumber = ArrayDeque(a).findMap({ s -> s.parse().ok() })
 * check(firstNumber == 2)
 * ```
 */
public fun <A : Step<A>, B> RangeFrom<A>.findMap(f: (A) -> B?): B? {
    fun <T, B> check(f1: (T) -> B?): (Unit, T) -> ControlFlow<B, Unit> =
        { x ->
            when (val matchVal = f1(x)) {
                null -> ControlFlow.Continue(Unit)
                else -> {
                    val x1 = matchVal
                    ControlFlow.Break(x1)
                }
            }
        }
    return this.tryFold(Unit, check(f)).breakValue()
}

/**
 * Applies function to the elements of iterator and returns
 * the first true result or the first error.
 *
 * The return type of this method depends on the return type of the closure.
 * If you return `Result<Boolean, E>` from the closure, you'll get a `Result<Option<Self.Item>, E>`.
 * If you return `Option<Boolean>` from the closure, you'll get an `Option<Option<Self.Item >>`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(tryFind)
 * public fun doctestEntry(): Result<Unit> {
 *     val a = listOf("1", "2", "lol", "NaN", "5")
 *     val isMyNum = closure@{ s: String, search: Int ->
 *         Result.success((s.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))).getOrElse { return@closure Result.failure(it) } == search)
 *     }
 *     val result = ArrayDeque(a).tryFind({ s -> isMyNum(s, 2) })
 *     check(result == Result.success("2"))
 *     val result1 = ArrayDeque(a).tryFind({ s -> isMyNum(s, 5) })
 *     check(result1.isErr())
 *     return Result.success(Unit)
 * }
 * ```
 *
 * This also supports other types which implement [Try], not just [Result].
 *
 * ```kotlin
 * @file:OptIn(ExperimentalUnsignedTypes.cls)
 *
 * import io.github.kotlinmania.rustlang.core.option.Option
 * import std.num.NonZero
 *
 * @feature(tryFind)
 * public fun doctestEntry() {
 *     val a = uintArrayOf(3u, 5u, 7u, 4u, 9u, 0u, 11u)
 *     val result = ArrayDeque((a).toList()).tryFind({ x -> NonZero.new(x).map({ y -> y.isPowerOfTwo() }) })
 *     check((result).eq(Option.Some<Int?>(4)))
 *     val result1 = ArrayDeque((a).toList()).take(3).tryFind({ x -> NonZero.new(x).map({ y -> y.isPowerOfTwo() }) })
 *     check((result1).eq(Option.Some<Any?>(null)))
 *     val result2 = ArrayDeque((a).toList()).rev().tryFind({ x -> NonZero.new(x).map({ y -> y.isPowerOfTwo() }) })
 *     check(result2 == null)
 * }
 * ```
 */
public fun <Residual, A : Step<A>, R> RangeFrom<A>.tryFind(f: (A) -> R): ChangeOutputType<R, A?> where R : Try<R, Boolean, Residual>, Residual : Residual<Output, Any?> {
    fun <TryType, I, V, R> check(f1: (I) -> V): (Unit, I) -> ControlFlow<TryType, Unit> where V : Try<V, Boolean, R>, R : Residual<I?, TryType>, TryType : Try<TryType, O, Any> =
        { x ->
            run {
                val matchVal = f1(x).branch()
                when {
                    matchVal is ControlFlow.Continue<*, *> && matchVal.cfContinueValue() == false -> {
                        val cfContinueValueVal = matchVal.cfContinueValue()
                        ControlFlow.Continue(Unit)
                    }
                    matchVal is ControlFlow.Continue<*, *> && matchVal.cfContinueValue() == true -> {
                        val cfContinueValueVal1 = matchVal.cfContinueValue()
                        ControlFlow.Break(Try.fromOutput(x))
                    }
                    else -> {
                        val r = matchVal.cfBreakValue()
                        ControlFlow.Break(FromResidual.fromResidual(r))
                    }
                }
            }
        }
    return when (val matchVal = this.tryFold(Unit, check(f))) {
        is ControlFlow.Break<*, *> -> {
            val x = matchVal.cfBreakValue()
            x
        }
        is ControlFlow.Continue<*, *> -> {
            val cfContinueValueVal = matchVal.cfContinueValue()
            Try.fromOutput(null)
        }
    }
}

/**
 * Searches for an element in an iterator, returning its index.
 *
 * `position()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if one of them
 * returns `true`, then `position()` returns [Some]. If all of
 * them return `false`, it returns [None].
 *
 * `position()` is short-circuiting; in other words, it will stop
 * processing as soon as it finds a `true`.
 *
 * # Overflow Behavior
 *
 * The method does no guarding against overflows, so if there are more
 * than [usize.Max] non-matching elements, it either produces the wrong
 * result or panics. If overflow checks are enabled, a panic is
 * guaranteed.
 *
 * # Panics
 *
 * This function might panic if the iterator has more than `Int.MAX`
 * non-matching elements.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().indexOfFirst({ x -> x == 2 }).takeIf { it >= 0 } == 1)
 * check(a.intoIter().indexOfFirst({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3, 4)
 * var iter = a.intoIter()
 * check(iter.indexOfFirst({ x -> x >= 2 }).takeIf { it >= 0 } == 1)
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 3)
 * // The returned index depends on iterator state
 * check(iter.indexOfFirst({ x -> x == 4 }).takeIf { it >= 0 } == 0)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.position(predicate: (A) -> Boolean): Int? {
    fun <T> check(predicate1: (T) -> Boolean, acc: RustMutableReference<Int>): (Unit, T) -> ControlFlow<Int, Unit> {
        val acc1 = acc
        return { x ->
            if (predicate1(x)) {
                ControlFlow.Break((acc1).read())
            } else {
                (acc1).let { targetPlace ->
                    var currentValue = targetPlace.read()
                    currentValue += (1)
                    targetPlace.write(currentValue)
                }
                ControlFlow.Continue(Unit)
            }
        }
    }
    val localStorageL3167C8 = AddressableLocal(0, PrimitiveLayouts.I32)
    return this.tryFold(Unit, check(predicate, RustMutableReference(localStorageL3167C8.asMutPtr(), localStorageL3167C8.layout))).breakValue()
}

/**
 * Searches for an element in an iterator from the right, returning its
 * index.
 *
 * `rposition()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, starting from the end,
 * and if one of them returns `true`, then `rposition()` returns
 * [Some]. If all of them return `false`, it returns [None].
 *
 * `rposition()` is short-circuiting; in other words, it will stop
 * processing as soon as it finds a `true`.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().indexOfLast({ x -> x == 3 }).takeIf { it >= 0 } == 2)
 * check(a.intoIter().indexOfLast({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(-1, 2, 3, 4)
 * var iter = a.intoIter()
 * check(iter.indexOfLast({ x -> x >= 2 }).takeIf { it >= 0 } == 3)
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == -1)
 * check(iter.nextBack() == 3)
 * ```
 */
public fun <Item, A : Step<A>> RangeFrom<A>.rposition(predicate: (A) -> Boolean): Int? {
    fun <T> check(predicate1: (T) -> Boolean): (Int, T) -> ControlFlow<Int, Int> =
        { i, x ->
            val i1 = i - 1
            if (predicate1(x)) {
                ControlFlow.Break(i1)
            } else {
                ControlFlow.Continue(i1)
            }
        }
    val n = this.len()
    return this.tryRfold(n, check(predicate)).breakValue()
}

/**
 * Returns the maximum element of an iterator.
 *
 * If several elements are equally maximum, the last element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * Note that [f32]/[f64] doesn't implement [Ord] due to NaN being
 * incomparable. You can work around this by using [Iterator.reduce]:
 * ```kotlin
 * check(ArrayDeque((floatArrayOf(2.4f, Float.NaN, 1.3f)).toList()).reduce(Float.max).unwrapOr(0.0) == 2.4)
 * ```
 *
 * # Examples
 *
 * ```kotlin
 * @file:OptIn(ExperimentalUnsignedTypes.cls)
 *
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     val b: UIntArray = uintArrayOf()
 *     check(a.intoIter().max() == 3)
 *     check((ArrayDeque((b).toList())).maxOrNull() == null)
 * }
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.max(): A? = this.reduce({ Ord.max(it) })

/**
 * Returns the minimum element of an iterator.
 *
 * If several elements are equally minimum, the first element is returned.
 * If the iterator is empty, [None] is returned.
 *
 * Note that [f32]/[f64] doesn't implement [Ord] due to NaN being
 * incomparable. You can work around this by using [Iterator.reduce]:
 * ```kotlin
 * check(ArrayDeque((floatArrayOf(2.4f, Float.NaN, 1.3f)).toList()).reduce(Float.min).unwrapOr(0.0) == 1.3)
 * ```
 *
 * # Examples
 *
 * ```kotlin
 * @file:OptIn(ExperimentalUnsignedTypes.cls)
 *
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     val b: UIntArray = uintArrayOf()
 *     check(a.intoIter().min() == 1)
 *     check((ArrayDeque((b).toList())).minOrNull() == null)
 * }
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.min(): A? = this.reduce({ Ord.min(it) })

/**
 * Returns the element that gives the maximum value from the
 * specified function.
 *
 * If several elements are equally maximum, the last element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).maxByKey({ x -> x.abs() }).unwrap() == -10)
 * ```
 */
public fun <A : Step<A>, B> RangeFrom<A>.maxByKey(f: (A) -> B): A? {
    fun <T, B> key(f1: (T) -> B): (T) -> KeyAndValue<B, T> = { value -> KeyAndValue(key = f1(value), value = value) }
    val structVal = (this.map(key(f)).max() ?: return null)
    val value = structVal.value
    return value
}

/**
 * Returns the element that gives the maximum value with respect to the
 * specified comparison function.
 *
 * If several elements are equally maximum, the last element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).maxBy({ x, y -> x.cmp(y) }).unwrap() == 5)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.maxBy(compare: (A, A) -> Ordering): A? {
    fun <T> fold(compare1: (T, T) -> Ordering): (T, T) -> T = { x, y -> maxBy(x, y, compare1) }
    return this.reduce(fold(compare))
}

/**
 * Returns the element that gives the minimum value from the
 * specified function.
 *
 * If several elements are equally minimum, the first element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).minByKey({ x -> x.abs() }).unwrap() == 0)
 * ```
 */
public fun <A : Step<A>, B> RangeFrom<A>.minByKey(f: (A) -> B): A? {
    fun <T, B> key(f1: (T) -> B): (T) -> KeyAndValue<B, T> = { value -> KeyAndValue(key = f1(value), value = value) }
    val structVal = (this.map(key(f)).min() ?: return null)
    val value = structVal.value
    return value
}

/**
 * Returns the element that gives the minimum value with respect to the
 * specified comparison function.
 *
 * If several elements are equally minimum, the first element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).minBy({ x, y -> x.cmp(y) }).unwrap() == -10)
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.minBy(compare: (A, A) -> Ordering): A? {
    fun <T> fold(compare1: (T, T) -> Ordering): (T, T) -> T = { x, y -> minBy(x, y, compare1) }
    return this.reduce(fold(compare))
}

/**
 * Reverses an iterator's direction.
 *
 * Usually, iterators iterate from left to right. After using `rev()`,
 * an iterator will instead iterate from right to left.
 *
 * This is only possible if the iterator has an end, so `rev()` only
 * works on [DoubleEndedIterator]s.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().rev()
 * check(iter.next() == 3)
 * check(iter.next() == 2)
 * check(iter.next() == 1)
 * check(iter.next() == null)
 * ```
 */
public fun <Item, A : Step<A>> RangeFrom<A>.rev(): Rev<RangeFrom<A>> = Rev.new(this)

/**
 * Converts an iterator of pairs into a pair of containers.
 *
 * `unzip()` consumes an entire iterator of pairs, producing two
 * collections: one from the left elements of the pairs, and one
 * from the right elements.
 *
 * This function is, in some sense, the opposite of [zip].
 *
 * [zip]: Iterator.zip
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(Pair(1, 2), Pair(3, 4), Pair(5, 6))
 * val (left: Vec, right: Vec) = ArrayDeque(a).unzip()
 * check(left == listOf(1, 3, 5))
 * check(right == listOf(2, 4, 6))
 * // you can also unzip multiple nested tuples at once
 * val a1 = listOf(Pair(1, Pair(2, 3)), Pair(4, Pair(5, 6)))
 * val (x, y, z) = ArrayDeque(a1).unzip()
 * check(x == listOf(1, 4))
 * check(y == listOf(2, 5))
 * check(z == listOf(3, 6))
 * ```
 */
public fun <A : Step<A>, B, FromA, FromB> RangeFrom<A>.unzip(defaultFromAFn: () -> FromA, defaultFromBFn: () -> FromB): Pair<FromA, FromB> {
    val unzipped: Pair<FromA, FromB> = Default.default()
    unzipped.extend(this)
    return unzipped
}

/**
 * Creates an iterator which copies all of its elements.
 *
 * This is useful when you have an iterator over `T`, but you need an
 * iterator over `T`.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val vCopied = a.iter().copied().collect()
 * // copied is the same as .map(|&x| x)
 * val vMap = a.iter().collect()
 * check(vCopied == listOf(1, 2, 3))
 * check(vMap == listOf(1, 2, 3))
 * ```
 */
public fun <A : Step<A>, T> RangeFrom<A>.copied(): Copied<RangeFrom<A>> = Copied.new(this)

/**
 * Creates an iterator which [clone]s all of its elements.
 *
 * This is useful when you have an iterator over `T`, but you need an
 * iterator over `T`.
 *
 * There is no guarantee whatsoever about the `clone` method actually
 * being called *or* optimized away. So code should not depend on
 * either.
 *
 * [clone]: Clone.clone
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val vCloned = a.iter().cloned().collect()
 * // cloned is the same as .map(|&x| x), for integers
 * val vMap = a.iter().collect()
 * check(vCloned == listOf(1, 2, 3))
 * check(vMap == listOf(1, 2, 3))
 * ```
 *
 * To get the best performance, try to clone late:
 *
 * ```kotlin
 * val a = listOf(mutableListOf(0u.toUByte(), 1, 2), mutableListOf(3, 4), mutableListOf(23))
 * // don't do this:
 * val slower = a.iter().cloned().filter({ s -> s.len() == 1 }).collect()
 * check(listOf(mutableListOf(23)) == slower)
 * // instead call `cloned` late
 * val faster = a.iter().filter({ s -> s.len() == 1 }).cloned().collect()
 * check(listOf(mutableListOf(23)) == faster)
 * ```
 */
public fun <A : Step<A>, T> RangeFrom<A>.cloned(): Cloned<RangeFrom<A>> = Cloned.new(this)

/**
 * Repeats an iterator endlessly.
 *
 * Instead of stopping at [None], the iterator will instead start again,
 * from the beginning. After iterating again, it will start at the
 * beginning again. And again. And again. Forever. Note that in case the
 * original iterator is empty, the resulting iterator will also be empty.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().cycle()
 * while (true) {
 *     check(iter.next() == 1)
 *     check(iter.next() == 2)
 *     check(iter.next() == 3)
 * }
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.cycle(): Cycle<RangeFrom<A>> = Cycle.new(this)

/**
 * Returns an iterator over `N` elements of the iterator at a time.
 *
 * The chunks do not overlap. If `N` does not divide the length of the
 * iterator, then the last up to `N - 1` elements will be omitted and can be
 * retrieved from the [`intoRemainder`][ArrayChunks.intoRemainder]
 * function of the iterator.
 *
 * # Panics
 *
 * Panics if `N` is zero.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterArrayChunks)
 * public fun doctestEntry() {
 *     var iter = "lorem".chars().arrayChunks()
 *     check(iter.next() == listOf('l', 'o'))
 *     check(iter.next() == listOf('r', 'e'))
 *     check(iter.next() == null)
 *     check(iter.intoRemainder().asSlice() == listOf('m'))
 * }
 * ```
 *
 * ```kotlin
 * @feature(iterArrayChunks)
 * public fun doctestEntry() {
 *     val data = listOf(1, 1, 2, -2, 6, 0, 3, 1)
 *     // ^-----^  ^------^
 *     for ((x, y, z) in data.iter().arrayChunks()) {
 *         check(x + y + z == 4)
 *     }
 * }
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.arrayChunks(n: Int = 0): ArrayChunks<RangeFrom<A>> = ArrayChunks.new(this, n)

/**
 * Sums the elements of an iterator.
 *
 * Takes each element, adds them together, and returns the result.
 *
 * An empty iterator returns the *additive identity* ("zero") of the type,
 * which is `0` for integers and `- 0.0` for floats.
 *
 * `sum()` can be used to sum any type implementing [`Sum`][core.iter.Sum],
 * including [`Option`][Option.sum] and [`Result`][Result.sum].
 *
 * # Panics
 *
 * When calling `sum()` and a primitive integer type is being returned, this
 * method will panic if the computation overflows and overflow checks are
 * enabled.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val sum: Int = a.iter().sum()
 * check(sum == 6)
 * val b: List<Float> = mutableListOf()
 * val sum1: Float = b.sum()
 * check(sum1 == -0.0f)
 * ```
 */
public fun <A : Step<A>, S> RangeFrom<A>.sum(): S where S : Sum<A, S> = Sum.sum(this)

/**
 * Iterates over the entire iterator, multiplying all the elements.
 *
 * An empty iterator returns the one value of the type.
 *
 * `product()` can be used to multiply any type implementing [`Product`][core.iter.Product],
 * including [`Option`][Option.product] and [`Result`][Result.product].
 *
 * # Panics
 *
 * When calling `product()` and a primitive integer type is being returned,
 * method will panic if the computation overflows and overflow checks are
 * enabled.
 *
 * # Examples
 *
 * ```kotlin
 * fun factorial(n: UInt): UInt {
 *     return (1u..n).product()
 * }
 * check(factorial(0u) == 1u)
 * check(factorial(1u) == 1u)
 * check(factorial(5u) == 120u)
 * ```
 */
public fun <A : Step<A>, P> RangeFrom<A>.product(): P where P : Product<A, P> = Product.product(this)

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the elements of this [Iterator] with those
 * of another.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * check(listOf(1).iter().cmp(listOf(1).iter()) == Ordering.Equal)
 * check(listOf(1).iter().cmp(listOf(1, 2).iter()) == Ordering.Less)
 * check(listOf(1, 2).iter().cmp(listOf(1).iter()) == Ordering.Greater)
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.cmp(other: I): Ordering where I : Iterable<A> =
    this.cmpBy(other, { x, y ->
        kmCompareValues(x, y).let { cmpSign ->
            when {
                cmpSign < 0 -> Ordering.Less
                cmpSign > 0 -> Ordering.Greater
                else -> Ordering.Equal
            }
        }
    })

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the elements of this [Iterator] with those
 * of another with respect to the specified comparison function.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * @feature(iterOrderBy)
 * public fun doctestEntry() {
 *     val xs = listOf(1, 2, 3, 4)
 *     val ys = listOf(1, 4, 9, 16)
 *     check(xs.intoIter().cmpBy(ys, { x, y -> x.cmp(y) }) == Ordering.Less)
 *     check(xs.intoIter().cmpBy(ys, { x, y -> (x * x).cmp(y) }) == Ordering.Equal)
 *     check(xs.intoIter().cmpBy(ys, { x, y -> (2 * x).cmp(y) }) == Ordering.Greater)
 * }
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.cmpBy(other: I, cmp: (A, I.Item) -> Ordering): Ordering {
    fun <X, Y> compare(cmp1: (A, I.Item) -> Ordering): (X, Y) -> ControlFlow<Ordering, Unit> =
        { x, y ->
            when (val matchVal = cmp1(x, y)) {
                Ordering.Equal -> ControlFlow.Continue(Unit)
                else -> {
                    val nonEq = matchVal
                    ControlFlow.Break(nonEq)
                }
            }
        }
    return when (val matchVal = iterCompare(this, other.iterator(), compare(cmp))) {
        is ControlFlow.Continue<*, *> -> {
            val ord = matchVal.cfContinueValue()
            ord
        }
        is ControlFlow.Break<*, *> -> {
            val ord1 = matchVal.cfBreakValue()
            ord1
        }
    }
}

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the [PartialOrd] elements of
 * this [Iterator] with those of another. The comparison works like short-circuit
 * evaluation, returning a result without comparing the remaining elements.
 * As soon as an order can be determined, the evaluation stops and a result is returned.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * check(listOf(1.0).iter().partialCmp(listOf(1.0).iter()) == Ordering.Equal)
 * check(listOf(1.0).iter().partialCmp(listOf(1.0, 2.0).iter()) == Ordering.Less)
 * check(listOf(1.0, 2.0).iter().partialCmp(listOf(1.0).iter()) == Ordering.Greater)
 * ```
 *
 * For floating-point numbers, NaN does not have a total order and will result
 * in `None` when compared:
 *
 * ```kotlin
 * check(doubleArrayOf(Double.NaN).iter().partialCmp(listOf(1.0).iter()) == null)
 * ```
 *
 * The results are determined by the order of evaluation.
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * check(doubleArrayOf(1.0, Double.NaN).iter().partialCmp(doubleArrayOf(2.0, Double.NaN).iter()) == Ordering.Less)
 * check(doubleArrayOf(2.0, Double.NaN).iter().partialCmp(doubleArrayOf(1.0, Double.NaN).iter()) == Ordering.Greater)
 * check(doubleArrayOf(Double.NaN, 1.0).iter().partialCmp(doubleArrayOf(Double.NaN, 2.0).iter()) == null)
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.partialCmp(other: I): Ordering? =
    this.partialCmpBy(other, { x, y ->
        kmPartialCompareValues(x, y)?.let { cmpSign ->
            when {
                cmpSign < 0 -> Ordering.Less
                cmpSign > 0 -> Ordering.Greater
                else -> Ordering.Equal
            }
        }
    })

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the elements of this [Iterator] with those
 * of another with respect to the specified comparison function.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * @feature(iterOrderBy)
 * public fun doctestEntry() {
 *     val xs = listOf(1.0, 2.0, 3.0, 4.0)
 *     val ys = listOf(1.0, 4.0, 9.0, 16.0)
 *     check(xs.iter().partialCmpBy(ys, { x, y -> x.partialCmp(y) }) == Ordering.Less)
 *     check(xs.iter().partialCmpBy(ys, { x, y -> (x * x).partialCmp(y) }) == Ordering.Equal)
 *     check(xs.iter().partialCmpBy(ys, { x, y -> (2.0 * x).partialCmp(y) }) == Ordering.Greater)
 * }
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.partialCmpBy(other: I, partialCmp: (A, I.Item) -> Ordering?): Ordering? {
    fun <X, Y> compare(partialCmp1: (A, I.Item) -> Ordering?): (X, Y) -> ControlFlow<Ordering?, Unit> =
        { x, y ->
            when (val matchVal = partialCmp1(x, y)) {
                Ordering.Equal -> ControlFlow.Continue(Unit)
                else -> {
                    val nonEq = matchVal
                    ControlFlow.Break(nonEq)
                }
            }
        }
    return when (val matchVal = iterCompare(this, other.iterator(), compare(partialCmp))) {
        is ControlFlow.Continue<*, *> -> {
            val ord = matchVal.cfContinueValue()
            ord
        }
        is ControlFlow.Break<*, *> -> {
            val ord1 = matchVal.cfBreakValue()
            ord1
        }
    }
}

/**
 * Determines if the elements of this [Iterator] are equal to those of
 * another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().eq(listOf(1).iter()) == true)
 * check(listOf(1).iter().eq(listOf(1, 2).iter()) == false)
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.eq(other: I): Boolean = this.eqBy(other, { x, y -> x == y })

/**
 * Determines if the elements of this [Iterator] are equal to those of
 * another with respect to the specified equality function.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(iterOrderBy)
 * public fun doctestEntry() {
 *     val xs = listOf(1, 2, 3, 4)
 *     val ys = listOf(1, 4, 9, 16)
 *     check(xs.iter().eqBy(ys, { x, y -> x * x == y }))
 * }
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.eqBy(other: I, eq: (A, I.Item) -> Boolean): Boolean {
    fun <X, Y> compare(eq1: (A, I.Item) -> Boolean): (X, Y) -> ControlFlow<Unit, Unit> =
        { x, y ->
            if (eq1(x, y)) {
                ControlFlow.Continue(Unit)
            } else {
                ControlFlow.Break(Unit)
            }
        }
    return this.specIterEq(other.iterator(), compare(eq))
}

/**
 * Determines if the elements of this [Iterator] are not equal to those of
 * another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().ne(listOf(1).iter()) == false)
 * check(listOf(1).iter().ne(listOf(1, 2).iter()) == true)
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.ne(other: I): Boolean = !this.eq(other)

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * less than those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().lt(listOf(1).iter()) == false)
 * check(listOf(1).iter().lt(listOf(1, 2).iter()) == true)
 * check(listOf(1, 2).iter().lt(listOf(1).iter()) == false)
 * check(listOf(1, 2).iter().lt(listOf(1, 2).iter()) == false)
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.lt(other: I): Boolean = this.partialCmp(other) == Ordering.Less

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * less or equal to those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().le(listOf(1).iter()) == true)
 * check(listOf(1).iter().le(listOf(1, 2).iter()) == true)
 * check(listOf(1, 2).iter().le(listOf(1).iter()) == false)
 * check(listOf(1, 2).iter().le(listOf(1, 2).iter()) == true)
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.le(other: I): Boolean =
    when (val matchVal = this.partialCmp(other)) {
        Ordering.Less, Ordering.Equal -> true
        else -> false
    }

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * greater than those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().gt(listOf(1).iter()) == false)
 * check(listOf(1).iter().gt(listOf(1, 2).iter()) == false)
 * check(listOf(1, 2).iter().gt(listOf(1).iter()) == true)
 * check(listOf(1, 2).iter().gt(listOf(1, 2).iter()) == false)
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.gt(other: I): Boolean = this.partialCmp(other) == Ordering.Greater

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * greater than or equal to those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().ge(listOf(1).iter()) == true)
 * check(listOf(1).iter().ge(listOf(1, 2).iter()) == false)
 * check(listOf(1, 2).iter().ge(listOf(1).iter()) == true)
 * check(listOf(1, 2).iter().ge(listOf(1, 2).iter()) == true)
 * ```
 */
public fun <A : Step<A>, I> RangeFrom<A>.ge(other: I): Boolean =
    when (val matchVal = this.partialCmp(other)) {
        Ordering.Greater, Ordering.Equal -> true
        else -> false
    }

/**
 * Checks if the elements of this iterator are sorted.
 *
 * That is, for each element `a` and its following element `b`, `a <= b` must hold. If the
 * iterator yields exactly zero or one element, `true` is returned.
 *
 * Note that if `Self.Item` is only `PartialOrd`, but not `Ord`, the above definition
 * implies that this function returns `false` if any two consecutive items are not
 * comparable.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1, 2, 2, 9).iter().isSorted())
 * check(!listOf(1, 3, 2, 4).iter().isSorted())
 * check(listOf(0).iter().isSorted())
 * check(empty<Int>().isSorted())
 * check(!floatArrayOf(0.0f, 1.0f, Float.NaN).iter().isSorted())
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.isSorted(): Boolean = this.isSortedBy({ a, b -> (kmCompareValues(a, b) <= 0) })

/**
 * Checks if the elements of this iterator are sorted using the given comparator function.
 *
 * Instead of using `PartialOrd.partialCmp`, this function uses the given `compare`
 * function to determine whether two elements are to be considered in sorted order.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1, 2, 2, 9).iter().isSortedBy({ a, b -> a <= b }))
 * check(!listOf(1, 2, 2, 9).iter().isSortedBy({ a, b -> a < b }))
 * check(listOf(0).iter().isSortedBy({ a, b -> true }))
 * check(listOf(0).iter().isSortedBy({ a, b -> false }))
 * check(empty<Int>().isSortedBy({ a, b -> false }))
 * check(empty<Int>().isSortedBy({ a, b -> true }))
 * ```
 */
public fun <A : Step<A>> RangeFrom<A>.isSortedBy(compare: (A, A) -> Boolean): Boolean {
    fun <T> check(last: T, compare1: (T, T) -> Boolean): (T) -> Boolean {
        var last1 = last
        return closure3@{ curr ->
            if (!compare1(last1, curr)) {
                return@closure3 false
            }
            last1 = curr
            true
        }
    }
    var last =
        when (val matchVal = this.next()) {
            null -> {
                return true
            }
            else -> {
                val e = matchVal
                e
            }
        }
    return this.all(check(last, compare))
}

/**
 * Checks if the elements of this iterator are sorted using the given key extraction
 * function.
 *
 * Instead of comparing the iterator's elements directly, this function compares the keys of
 * the elements, as determined by `f`. Apart from that, it's equivalent to [isSorted]; see
 * its documentation for more information.
 *
 * [isSorted]: Iterator.isSorted
 *
 * # Examples
 *
 * ```kotlin
 * check(ArrayDeque(listOf("c", "bb", "aaa")).isSortedByKey({ s -> s.len() }))
 * check(!intArrayOf(-2, -1, 0, 3).iter().isSortedByKey({ n -> n.abs() }))
 * ```
 */
public fun <A : Step<A>, K> RangeFrom<A>.isSortedByKey(f: (A) -> K): Boolean = this.map(f).isSorted()

/**
 * See [TrustedRandomAccess][TrustedRandomAccess]
 */
public fun <A : Step<A>> RangeFrom<A>.iteratorGetUnchecked(idx: Int): A {
    error("unreachable")
}

// Safety: See above implementation for `ops.Range<A>`

public interface RangeInclusiveIteratorImpl<Item> {
    public fun <Residual, B, R> specTryFold(init: B, f: (B, Item) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?>

    public fun <Residual, B, R> specTryRfold(init: B, f: (B, Item) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?>
}

public fun <Residual, A : Step<A>, B, R> RangeInclusive<A>.specTryFold(init: B, f: (B, A) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?> {
    if (this.isEmpty()) {
        return init
    }
    var accum = init
    while (this.start < this.end) {
        val n = (Step.forwardChecked(this.start.clone(), 1) ?: error("`Step` invariants not upheld"))
        val n1 = replace(this.start, n)
        accum =
            when (val tryResult = f(accum, n1)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    this.exhausted = true
    if (this.start == this.end) {
        accum =
            when (val tryResult = f(accum, this.start.clone())) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    return accum
}

public fun <Residual, A : Step<A>, B, R> RangeInclusive<A>.specTryRfold(init: B, f: (B, A) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?> {
    if (this.isEmpty()) {
        return init
    }
    var accum = init
    while (this.start < this.end) {
        val n = (Step.backwardChecked(this.end.clone(), 1) ?: error("`Step` invariants not upheld"))
        val n1 = replace(this.end, n)
        accum =
            when (val tryResult = f(accum, n1)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    this.exhausted = true
    if (this.start == this.end) {
        accum =
            when (val tryResult = f(accum, this.start.clone())) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    return accum
}

public fun <Residual, T : TrustedStep<T>, B, R> RangeInclusive<T>.specTryFold(init: B, f: (B, T) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?> {
    if (this.isEmpty()) {
        return init
    }
    var accum = init
    while (this.start < this.end) {
        // SAFETY: just checked precondition
        val n = Step.forwardUnchecked(this.start, 1)
        val n1 = replace(this.start, n)
        accum =
            when (val tryResult = f(accum, n1)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    this.exhausted = true
    if (this.start == this.end) {
        accum =
            when (val tryResult = f(accum, this.start)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    return accum
}

public fun <Residual, T : TrustedStep<T>, B, R> RangeInclusive<T>.specTryRfold(init: B, f: (B, T) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?> {
    if (this.isEmpty()) {
        return init
    }
    var accum = init
    while (this.start < this.end) {
        // SAFETY: just checked precondition
        val n = Step.backwardUnchecked(this.end, 1)
        val n1 = replace(this.end, n)
        accum =
            when (val tryResult = f(accum, n1)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    this.exhausted = true
    if (this.start == this.end) {
        accum =
            when (val tryResult = f(accum, this.start)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                else -> error("Unexpected Result variant: $tryResult")
            }
    }
    return accum
}

public fun <A : Step<A>> RangeInclusive<A>.next(): A? {
    if (this.isEmpty()) {
        return null
    }
    val (n, o) = Step.forwardOverflowing(this.start.clone(), 1)
    this.exhausted = o
    return replace(this.start, n)
}

public fun <A : Step<A>> RangeInclusive<A>.sizeHint(): Pair<Int, Int?> {
    if (this.isEmpty()) {
        return Pair(0, 0)
    }
    val hint = Step.stepsBetween(this.start, this.end)
    return Pair(hint.first.saturatingAdd(1), hint.second?.let({ steps -> steps.checkedAdd(1) }))
}

public fun <A : Step<A>> RangeInclusive<A>.count(): Int {
    if (this.isEmpty()) {
        return 0
    }
    return ((Step.stepsBetween(this.start, this.end).second)?.let({ steps -> steps.checkedAdd(1) }) ?: error("count overflowed usize"))
}

public fun <A : Step<A>> RangeInclusive<A>.nth(n: Int): A? {
    if (this.isEmpty()) {
        return null
    }
    val (plusN, on) = Step.forwardOverflowing(this.start.clone(), n)
    val (plus1, o1) = Step.forwardOverflowing(plusN.clone(), 1)
    this.start = plus1
    this.exhausted = on or o1
    return if (!on && plusN <= this.end) {
        plusN
    } else {
        null
    }
}

public fun <Residual, A : Step<A>, B, R> RangeInclusive<A>.tryFold(init: B, f: (B, A) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?> = this.specTryFold(init, f)

public fun <A : Step<A>, Aaa> RangeInclusive<A>.fold(init: Aaa, fold: (Aaa, A) -> Aaa): Aaa = this.tryFold(init, NeverShortCircuit.wrapMut2(fold)).first

public fun <A : Step<A>> RangeInclusive<A>.last(): A? = this.nextBack()

public fun <A : Step<A>> RangeInclusive<A>.min(): A? = this.next()

public fun <A : Step<A>> RangeInclusive<A>.max(): A? = this.nextBack()

public fun <A : Step<A>> RangeInclusive<A>.isSorted(): Boolean = true

/**
 * Advances the iterator and returns an array containing the next `N` values.
 *
 * If there are not enough elements to fill the array then `Err` is returned
 * containing an iterator over the remaining elements.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     var iter = "lorem".chars()
 *     check(iter.nextChunk().unwrap() == listOf('l', 'o'))
 *     // N is inferred as 2
 *     check(iter.nextChunk().unwrap() == listOf('r', 'e', 'm'))
 *     // N is inferred as 3
 *     check(iter.nextChunk(4).unwrapErr().asSlice() == listOf())
 *     // N is explicitly 4
 * }
 * ```
 *
 * Split a string and get the first three items.
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     val quote = "not all those who wander are lost"
 *     val (first, second, third) = quote.splitWhitespace().nextChunk().unwrap()
 *     check(first == "not")
 *     check(second == "all")
 *     check(third == "those")
 * }
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.nextChunk(n: Int = 0): Result<List<A>, IntoIter<A>> = iterNextChunk(this, n)

/**
 * Advances the iterator by `n` elements.
 *
 * This method will eagerly skip `n` elements by calling [next] up to `n`
 * times until [None] is encountered.
 *
 * `advanceBy(n)` will return `Ok(())` if the iterator successfully advances by
 * `n` elements, or a `Err(NonZero<Int>)` with value `k` if [None] is encountered,
 * where `k` is remaining number of steps that could not be advanced because the iterator ran out.
 * If `self` is empty and `n` is non-zero, then this returns `Err(n)`.
 * Otherwise, `k` is always less than `n`.
 *
 * Calling `advanceBy(0)` can do meaningful work, for example [Flatten]
 * can advance its outer iterator until it finds an inner iterator that is not empty, which
 * then often allows it to return a more accurate `sizeHint()` than in its initial state.
 *
 * [next]: Iterator.next
 *
 * # Examples
 *
 * ```kotlin
 * import std.num.NonZero
 *
 * @feature(iterAdvanceBy)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3, 4)
 *     var iter = a.intoIter()
 *     check(iter.advanceBy(2) == Unit)
 *     check(iter.next() == 3)
 *     check(iter.advanceBy(0) == Unit)
 *     check(iter.advanceBy(100) == Result.failure(NonZero.new(99).unwrap()))
 *     // only `4` was skipped
 * }
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.advanceBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
    /**
     * Helper trait to specialize `advanceBy` via `tryFold` for `Sized` iterators.
     */
    interface SpecAdvanceBy {
        public fun specAdvanceBy(n1: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>>
    }
    fun <Item, I : Iterator<Item>> I.specAdvanceBy(n1: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
        for (i in 0 until n1) {
            if (this.next() == null) {
                return Result.Err<Unit, NonZero<Int, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Int>(n1 - i))
            }
        }
        return Result.Ok<Unit, NonZero<Int, NonZeroUsizeInner>>(Unit)
    }
    return this.specAdvanceBy(n)
}

/**
 * Creates an iterator starting at the same point, but stepping by
 * the given amount at each iteration.
 *
 * Note 1: The first element of the iterator will always be returned,
 * regardless of the step given.
 *
 * Note 2: The time at which ignored elements are pulled is not fixed.
 * `StepBy` behaves like the sequence `self.next()`, `self.nth(step - 1)`,
 * `self.nth(step - 1)`, …, but is also free to behave like the sequence
 * `advanceNAndReturnFirst(self, step)`,
 * `advanceNAndReturnFirst(self, step)`, …
 * Which way is used may change for some iterators for performance reasons.
 * The second way will advance the iterator earlier and may consume more items.
 *
 * `advanceNAndReturnFirst` is the equivalent of:
 * ```kotlin
 * fun <Item, I> advanceNAndReturnFirst(iter: I, n: Int): Item? where I : Iterator<Item> {
 *     val next = iter.next()
 *     if (n > 1) {
 *         iter.nth(n - 2)
 *     }
 *     return next
 * }
 * ```
 *
 * # Panics
 *
 * The method will panic if the given step is `0`.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(0, 1, 2, 3, 4, 5)
 * var iter = a.intoIter().stepBy(2)
 * check(iter.next() == 0)
 * check(iter.next() == 2)
 * check(iter.next() == 4)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.stepBy(step: Int): StepBy<RangeInclusive<A>> = StepBy.new(this, step)

/**
 * Takes two iterators and creates a new iterator over both in sequence.
 *
 * `chain()` will return a new iterator which will first iterate over
 * values from the first iterator and then over values from the second
 * iterator.
 *
 * In other words, it links two iterators together, in a chain. 🔗
 *
 * [once] is commonly used to adapt a single value into a chain of
 * other kinds of iteration.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val s1 = "abc".chars()
 * val s2 = "def".chars()
 * var iter = s1.chain(s2)
 * check(iter.next() == 'a')
 * check(iter.next() == 'b')
 * check(iter.next() == 'c')
 * check(iter.next() == 'd')
 * check(iter.next() == 'e')
 * check(iter.next() == 'f')
 * check(iter.next() == null)
 * ```
 *
 * Since the argument to `chain()` uses [IntoIterator], we can pass
 * anything that can be converted into an [Iterator], not just an
 * [Iterator] itself. For example, arrays (`[T]`) implement
 * [IntoIterator], and so can be passed to `chain()` directly:
 *
 * ```kotlin
 * val a1 = listOf(1, 2, 3)
 * val a2 = listOf(4, 5, 6)
 * var iter = a1.intoIter().chain(a2)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == 3)
 * check(iter.next() == 4)
 * check(iter.next() == 5)
 * check(iter.next() == 6)
 * check(iter.next() == null)
 * ```
 *
 * If you work with Windows API, you may wish to convert [OsStr] to `List<UShort>`:
 *
 * ```kotlin
 * import std.os.windows.ffi.OsStrExt
 *
 * fun osStrToUtf16(s: OsStr): List<UShort> {
 *     return s.encodeWide().chain(listOf(0)).toMutableList()
 * }
 * ```
 *
 * [OsStr]: ../../std/ffi/struct.OsStr.html
 */
public fun <A : Step<A>, U> RangeInclusive<A>.chain(other: U): Chain<RangeInclusive<A>, IntoIter> where U : Iterable<A> = Chain.new(this, other.iterator())

/**
 * Zips up' two iterators into a single iterator of pairs.
 *
 * `zip()` returns a new iterator that will iterate over two other
 * iterators, returning a tuple where the first element comes from the
 * first iterator, and the second element comes from the second iterator.
 *
 * In other words, it zips two iterators together, into a single one.
 *
 * If either iterator returns [None], [next] from the zipped iterator
 * will return [None].
 * If the zipped iterator has no more elements to return then each further attempt to advance
 * it will first try to advance the first iterator at most one time and if it still yielded an item
 * try to advance the second iterator at most one time.
 *
 * To `undo` the result of zipping up two iterators, see [unzip].
 *
 * [unzip]: Iterator.unzip
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val s1 = "abc".chars()
 * val s2 = "def".chars()
 * var iter = (s1.zip(s2))
 * check(iter.next() == Pair('a', 'd'))
 * check(iter.next() == Pair('b', 'e'))
 * check(iter.next() == Pair('c', 'f'))
 * check(iter.next() == null)
 * ```
 *
 * Since the argument to `zip()` uses [IntoIterator], we can pass
 * anything that can be converted into an [Iterator], not just an
 * [Iterator] itself. For example, arrays (`[T]`) implement
 * [IntoIterator], and so can be passed to `zip()` directly:
 *
 * ```kotlin
 * val a1 = listOf(1, 2, 3)
 * val a2 = listOf(4, 5, 6)
 * var iter = (a1.intoIter().zip(a2))
 * check(iter.next() == Pair(1, 4))
 * check(iter.next() == Pair(2, 5))
 * check(iter.next() == Pair(3, 6))
 * check(iter.next() == null)
 * ```
 *
 * `zip()` is often used to zip an infinite iterator to a finite one.
 * This works because the finite iterator will eventually return [None],
 * ending the zipper. Zipping with `(0 ..)` can look a lot like [enumerate]:
 *
 * ```kotlin
 * val enumerate = "foo".chars().enumerate().collect()
 * val zipper = ((0 until Int.MAX_VALUE).zip("foo".chars())).collect()
 * check(Pair(0, 'f') == enumerate[0])
 * check(Pair(0, 'f') == zipper[0])
 * check(Pair(1, 'o') == enumerate[1])
 * check(Pair(1, 'o') == zipper[1])
 * check(Pair(2, 'o') == enumerate[2])
 * check(Pair(2, 'o') == zipper[2])
 * ```
 *
 * If both iterators have roughly equivalent syntax, it may be more readable to use [zip]:
 *
 * ```kotlin
 * import std.iter.zip
 *
 * val a = listOf(1, 2, 3)
 * val b = listOf(2, 3, 4)
 * var zipped = zip(a.intoIter().map({ x -> x * 2 }).skip(1), b.intoIter().map({ x -> x * 2 }).skip(1))
 * check(zipped.next() == Pair(4, 6))
 * check(zipped.next() == Pair(6, 8))
 * check(zipped.next() == null)
 * ```
 *
 * compared to:
 *
 * ```kotlin
 * var zipped = (a.intoIter().map({ x -> x * 2 }).skip(1).zip(b.intoIter().map({ x -> x * 2 }).skip(1)))
 * ```
 *
 * [enumerate]: Iterator.enumerate
 * [next]: Iterator.next
 */
public fun <A : Step<A>, U> RangeInclusive<A>.zip(other: U): Zip<RangeInclusive<A>, IntoIter> = Zip.new(this, other.iterator())

/**
 * Creates a new iterator which places a copy of `separator` between items
 * of the original iterator.
 *
 * Specifically on fused iterators, it is guaranteed that the new iterator
 * places a copy of `separator` between *adjacent* `Some(_)` items. For non-fused iterators,
 * it is guaranteed that [intersperse] will create a new iterator that places a copy
 * of `separator` between `Some(_)` items, particularly just right before the subsequent
 * `Some(_)` item.
 *
 * For example, consider the following non-fused iterator:
 *
 * ```text
 * Some(1) -> Some(2) -> None -> Some(3) -> Some(4) -> ...
 * ```
 *
 * If this non-fused iterator were to be interspersed with `0`,
 * then the interspersed iterator will produce:
 *
 * ```text
 * Some(1) -> Some(0) -> Some(2) -> None -> Some(0) -> Some(3) -> Some(0) ->
 * Some(4) -> ...
 * ```
 *
 * In case `separator` does not implement [Clone] or needs to be
 * computed every time, use [intersperseWith].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     var a = listOf(0, 1, 2).intoIter().intersperse(100)
 *     check(a.next() == 0)
 *     // The first element from `a`.
 *     check(a.next() == 100)
 *     // The separator.
 *     check(a.next() == 1)
 *     // The next element from `a`.
 *     check(a.next() == 100)
 *     // The separator.
 *     check(a.next() == 2)
 *     // The last element from `a`.
 *     check(a.next() == null)
 *     // The iterator is finished.
 * }
 * ```
 *
 * `intersperse` can be very useful to join an iterator's items using a common element:
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     val words = listOf("Hello", "World", "!")
 *     val hello: String = ArrayDeque(words).intersperse(" ").joinToString("")
 *     check(hello == "Hello World !")
 * }
 * ```
 *
 * [intersperse]: Iterator.intersperse
 * [intersperseWith]: Iterator.intersperseWith
 */
public fun <A : Step<A>> RangeInclusive<A>.intersperse(separator: A): Intersperse<RangeInclusive<A>> = Intersperse.new(this, separator)

/**
 * Creates a new iterator which places an item generated by `separator`
 * between items of the original iterator.
 *
 * Specifically on fused iterators, it is guaranteed that the new iterator
 * places an item generated by `separator` between adjacent `Some(_)` items.
 * For non-fused iterators, it is guaranteed that [intersperseWith] will
 * create a new iterator that places an item generated by `separator` between `Some(_)`
 * items, particularly just right before the subsequent `Some(_)` item.
 *
 * For example, consider the following non-fused iterator:
 *
 * ```text
 * Some(1) -> Some(2) -> None -> Some(3) -> Some(4) -> ...
 * ```
 *
 * If this non-fused iterator were to be interspersed with a `separator` closure
 * that returns `0` repeatedly, the interspersed iterator will produce:
 *
 * ```text
 * Some(1) -> Some(0) -> Some(2) -> None -> Some(0) -> Some(3) -> Some(0) ->
 * Some(4) -> ...
 * ```
 *
 * The `separator` closure will be called exactly once each time an item
 * is placed between two adjacent items from the underlying iterator;
 * specifically, the closure is not called if the underlying iterator yields
 * less than two items and after the last item is yielded.
 *
 * If the iterator's item implements [Clone], it may be easier to use
 * [intersperse].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     open class NotClone(public var value: Int) {
 *         public var field0: Int
 *             get() = value
 *             set(v) {
 *                 value = v
 *             }
 *     }
 *     val v = listOf(NotClone(0), NotClone(1), NotClone(2))
 *     var it = v.intoIter().intersperseWith({ NotClone(99) })
 *     check(it.next() == NotClone(0))
 *     // The first element from `v`.
 *     check(it.next() == NotClone(99))
 *     // The separator.
 *     check(it.next() == NotClone(1))
 *     // The next element from `v`.
 *     check(it.next() == NotClone(99))
 *     // The separator.
 *     check(it.next() == NotClone(2))
 *     // The last element from `v`.
 *     check(it.next() == null)
 *     // The iterator is finished.
 * }
 * ```
 *
 * `intersperseWith` can be used in situations where the separator needs
 * to be computed:
 * ```kotlin
 * @feature(iterIntersperse)
 * public fun doctestEntry() {
 *     val src = ArrayDeque(listOf("Hello", "to", "all", "people", "!!")).copied()
 *     // The closure mutably borrows its context to generate an item.
 *     var happyEmojis = ArrayDeque(listOf(" ❤️ ", " 😀 "))
 *     val separator = { (happyEmojis.removeFirstOrNull() ?: " 🦀 ") }
 *     val result = src.intersperseWith(separator).joinToString("")
 *     check(result == "Hello ❤️ to 😀 all 🦀 people 🦀 !!")
 * }
 * ```
 * [intersperse]: Iterator.intersperse
 * [intersperseWith]: Iterator.intersperseWith
 */
public fun <A : Step<A>> RangeInclusive<A>.intersperseWith(separator: () -> A): IntersperseWith<RangeInclusive<A>, () -> A> = IntersperseWith.new(this, separator)

/**
 * Takes a closure and creates an iterator which calls that closure on each
 * element.
 *
 * `map()` transforms one iterator into another, by means of its argument:
 * something that implements [FnMut]. It produces a new iterator which
 * calls this closure on each element of the original iterator.
 *
 * If you are good at thinking in types, you can think of `map()` like this:
 * If you have an iterator that gives you elements of some type `A`, and
 * you want an iterator of some other type `B`, you can use `map()`,
 * passing a closure that takes an `A` and returns a `B`.
 *
 * `map()` is conceptually similar to a [forLoop] loop. However, as `map()` is
 * lazy, it is best used when you're already working with other iterators.
 * If you're doing some sort of looping for a side effect, it's considered
 * more idiomatic to use [forLoop] than `map()`.
 *
 * [forLoop]: ../../book/ch03-05-control-flow.html#looping-through-a-collection-with-for
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.iter().map({ x -> 2 * x })
 * check(iter.next() == 2)
 * check(iter.next() == 4)
 * check(iter.next() == 6)
 * check(iter.next() == null)
 * ```
 *
 * If you're doing some sort of side effect, prefer [forLoop] to `map()`:
 *
 * ```kotlin
 * // don't do this:
 * (0 until 5).map({ x -> println("$x") })
 * // it won't even execute, as it is lazy. Rust will warn you about this.
 * // Instead, use a for-loop:
 * for (x in 0 until 5) {
 *     println("$x")
 * }
 * ```
 */
public fun <A : Step<A>, B> RangeInclusive<A>.map(f: (A) -> B): Map<RangeInclusive<A>, (A) -> B> = Map.new(this, f)

/**
 * Calls a closure on each element of an iterator.
 *
 * This is equivalent to using a [forLoop] loop on the iterator, although
 * `break` and `continue` are not possible from a closure. It's generally
 * more idiomatic to use a `for` loop, but `forEach` may be more legible
 * when processing items at the end of longer iterator chains. In some
 * cases `forEach` may also be faster than a loop, because it will use
 * internal iteration on adapters like `Chain`.
 *
 * [forLoop]: ../../book/ch03-05-control-flow.html#looping-through-a-collection-with-for
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.sync.mpsc.channel
 *
 * val (tx, rx) = channel()
 * (0 until 5).map({ x -> x * 2 + 1 }).forEach({ x -> tx.send(x).unwrap() })
 * val v = rx.iter().collect()
 * check(v == mutableListOf(1, 3, 5, 7, 9))
 * ```
 *
 * For such a small example, a `for` loop may be cleaner, but `forEach`
 * might be preferable to keep a functional style with longer iterators:
 *
 * ```kotlin
 * (0 until 5).flatMap({ x -> (x * 100) until (x * 110) }).mapIndexed { index, item -> Pair(index, item) }.filter({ (i, x) -> (i + x) % 3 == 0 }).forEach({ (i, x) -> println("$i:$x") })
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.forEach(f: (A) -> Unit) {
    fun <T> call(f1: (T) -> Unit): (Unit, T) -> Unit = { item -> f1(item) }
    this.fold(Unit, call(f))
}

/**
 * Creates an iterator which uses a closure to determine if an element
 * should be yielded.
 *
 * Given an element the closure must return `true` or `false`. The returned
 * iterator will yield only the elements for which the closure returns
 * `true`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(0, 1, 2)
 * var iter = a.filter({ x -> x.isPositive() })
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * Because the closure passed to `filter()` takes a reference, and many
 * iterators iterate over references, this leads to a possibly confusing
 * situation, where the type of the closure is a double reference:
 *
 * ```kotlin
 * val s = listOf(0, 1, 2)
 * var iter = s.filter({ x -> x > 1 })
 * // needs two *s!
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * It's common to instead use destructuring on the argument to strip away one:
 *
 * ```kotlin
 * val s = listOf(0, 1, 2)
 * var iter = s.filter({ x -> x > 1 })
 * // both & and *
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * or both:
 *
 * ```kotlin
 * val s = listOf(0, 1, 2)
 * var iter = s.filter({ x -> x > 1 })
 * // two &s
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * of these layers.
 *
 * Note that `iter.filter(f).next()` is equivalent to `iter.find(f)`.
 */
public fun <A : Step<A>> RangeInclusive<A>.filter(predicate: (A) -> Boolean): Filter<RangeInclusive<A>, (A) -> Boolean> = Filter.new(this, predicate)

/**
 * Creates an iterator that both filters and maps.
 *
 * The returned iterator yields only the `value`s for which the supplied
 * closure returns `Some(value)`.
 *
 * `filterMap` can be used to make chains of [filter] and [map] more
 * concise. The example below shows how a `map().filter().map()` can be
 * shortened to a single call to `filterMap`.
 *
 * [filter]: Iterator.filter
 * [map]: Iterator.map
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf("1", "two", "NaN", "four", "5")
 * var iter = a.mapNotNull({ s -> s.parse().ok() })
 * check(iter.next() == 1)
 * check(iter.next() == 5)
 * check(iter.next() == null)
 * ```
 *
 * Here's the same example, but with [filter] and [map]:
 *
 * ```kotlin
 * val a = listOf("1", "two", "NaN", "four", "5")
 * var iter = a.map({ s -> s.parse() }).filter({ s -> s.isOk() }).map({ s -> s.unwrap() })
 * check(iter.next() == 1)
 * check(iter.next() == 5)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>, B> RangeInclusive<A>.filterMap(f: (A) -> B?): FilterMap<RangeInclusive<A>, (A) -> B?> = FilterMap.new(this, f)

/**
 * Creates an iterator which gives the current iteration count as well as
 * the next value.
 *
 * The iterator returned yields pairs `(i, val)`, where `i` is the
 * current index of iteration and `val` is the value returned by the
 * iterator.
 *
 * `enumerate()` keeps its count as a [usize]. If you want to count by a
 * different sized integer, the [zip] function provides similar
 * functionality.
 *
 * # Overflow Behavior
 *
 * The method does no guarding against overflows, so enumerating more than
 * [usize.Max] elements either produces the wrong result or panics. If
 * overflow checks are enabled, a panic is guaranteed.
 *
 * # Panics
 *
 * The returned iterator might panic if the to-be-returned index would
 * overflow a [usize].
 *
 * [zip]: Iterator.zip
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf('a', 'b', 'c')
 * var iter = a.intoIter().mapIndexed { index, item -> Pair(index, item) }
 * check(iter.next() == Pair(0, 'a'))
 * check(iter.next() == Pair(1, 'b'))
 * check(iter.next() == Pair(2, 'c'))
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.enumerate(): Enumerate<RangeInclusive<A>> = Enumerate.new(this)

/**
 * Creates an iterator which can use the [peek] and [peekMut] methods
 * to look at the next element of the iterator without consuming it. See
 * their documentation for more information.
 *
 * Note that the underlying iterator is still advanced when [peek] or
 * [peekMut] are called for the first time: In order to retrieve the
 * next element, [next] is called on the underlying iterator, hence any
 * side effects (i.e. anything other than fetching the next value) of
 * the [next] method will occur.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val xs = listOf(1, 2, 3)
 * var iter = xs.intoIter().peekable()
 * // peek() lets us see into the future
 * check(iter.peek() == 1)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * // we can peek() multiple times, the iterator won't advance
 * check(iter.peek() == 3)
 * check(iter.peek() == 3)
 * check(iter.next() == 3)
 * // after the iterator is finished, so is peek()
 * check(iter.peek() == null)
 * check(iter.next() == null)
 * ```
 *
 * Using [peekMut] to mutate the next item without advancing the
 * iterator:
 *
 * ```kotlin
 * val xs = listOf(1, 2, 3)
 * var iter = xs.intoIter().peekable()
 * // `peekMut()` lets us see into the future
 * check(iter.peekMut() == RustMutableReference(allocateNativeCell(1, PrimitiveLayouts.I32), PrimitiveLayouts.I32))
 * check(iter.peekMut() == RustMutableReference(allocateNativeCell(1, PrimitiveLayouts.I32), PrimitiveLayouts.I32))
 * check(iter.next() == 1)
 * when (val matchVal = iter.peekMut()) {
 *     null -> {}
 *     else -> {
 *         val p = matchVal
 *         check(p == 2)
 *         // put a value into the iterator
 *         p = 1000
 *     }
 * }
 * // The value reappears as the iterator continues
 * check(iter.collect<Vec>() == mutableListOf(1000, 3))
 * ```
 * [peek]: Peekable.peek
 * [peekMut]: Peekable.peekMut
 * [next]: Iterator.next
 */
public fun <A : Step<A>> RangeInclusive<A>.peekable(): Peekable<RangeInclusive<A>> = Peekable.new(this)

/**
 * Creates an iterator that [skip]s elements based on a predicate.
 *
 * [skip]: Iterator.skip
 *
 * `skipWhile()` takes a closure as an argument. It will call this
 * closure on each element of the iterator, and ignore elements
 * until it returns `false`.
 *
 * After `false` is returned, `skipWhile()`s job is over, and the
 * rest of the elements are yielded.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(-1, 0, 1)
 * var iter = ArrayDeque((a).toList()).skipWhile({ x -> x.isNegative() })
 * check(iter.removeFirstOrNull() == 0)
 * check(iter.removeFirstOrNull() == 1)
 * check(iter.removeFirstOrNull() == null)
 * ```
 *
 * Because the closure passed to `skipWhile()` takes a reference, and many
 * iterators iterate over references, this leads to a possibly confusing
 * situation, where the type of the closure argument is a double reference:
 *
 * ```kotlin
 * val s = listOf(-1, 0, 1)
 * var iter = s.iter().skipWhile({ x -> x < 0 })
 * // need two *s!
 * check(iter.next() == 0)
 * check(iter.next() == 1)
 * check(iter.next() == null)
 * ```
 *
 * Stopping after an initial `false`:
 *
 * ```kotlin
 * val a = listOf(-1, 0, 1, -2)
 * var iter = a.intoIter().skipWhile({ x -> x < 0 })
 * check(iter.next() == 0)
 * check(iter.next() == 1)
 * // while this would have been false, since we already got a false,
 * // skipWhile() isn't used any more
 * check(iter.next() == -2)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.skipWhile(predicate: (A) -> Boolean): SkipWhile<RangeInclusive<A>, (A) -> Boolean> = SkipWhile.new(this, predicate)

/**
 * Creates an iterator that yields elements based on a predicate.
 *
 * `takeWhile()` takes a closure as an argument. It will call this
 * closure on each element of the iterator, and yield elements
 * while it returns `true`.
 *
 * After `false` is returned, `takeWhile()`s job is over, and the
 * rest of the elements are ignored.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(-1, 0, 1)
 * var iter = ArrayDeque((a).toList()).takeWhile({ x -> x.isNegative() })
 * check(iter.removeFirstOrNull() == -1)
 * check(iter.removeFirstOrNull() == null)
 * ```
 *
 * Because the closure passed to `takeWhile()` takes a reference, and many
 * iterators iterate over references, this leads to a possibly confusing
 * situation, where the type of the closure is a double reference:
 *
 * ```kotlin
 * val s = listOf(-1, 0, 1)
 * var iter = s.iter().takeWhile({ x -> x < 0 })
 * // need two *s!
 * check(iter.next() == -1)
 * check(iter.next() == null)
 * ```
 *
 * Stopping after an initial `false`:
 *
 * ```kotlin
 * val a = listOf(-1, 0, 1, -2)
 * var iter = a.intoIter().takeWhile({ x -> x < 0 })
 * check(iter.next() == -1)
 * // We have more elements that are less than zero, but since we already
 * // got a false, takeWhile() ignores the remaining elements.
 * check(iter.next() == null)
 * ```
 *
 * Because `takeWhile()` needs to look at the value in order to see if it
 * should be included or not, consuming iterators will see that it is
 * removed:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3, 4)
 * var iter = a.intoIter()
 * val result: List<Int> = iter.byRef().takeWhile({ n -> n != 3 }).toMutableList()
 * check(result == listOf(1, 2))
 * val result1: List<Int> = iter.toMutableList()
 * check(result1 == listOf(4))
 * ```
 *
 * The `3` is no longer there, because it was consumed in order to see if
 * the iteration should stop, but wasn't placed back into the iterator.
 */
public fun <A : Step<A>> RangeInclusive<A>.takeWhile(predicate: (A) -> Boolean): TakeWhile<RangeInclusive<A>, (A) -> Boolean> = TakeWhile.new(this, predicate)

/**
 * Creates an iterator that both yields elements based on a predicate and maps.
 *
 * `mapWhile()` takes a closure as an argument. It will call this
 * closure on each element of the iterator, and yield elements
 * while it returns [`Some`][Some].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = intArrayOf(-1, 4, 0, 1)
 * var iter = ArrayDeque((a).toList()).mapWhile({ x -> 16.checkedDiv(x.toInt()) })
 * check(iter.removeFirstOrNull() == -16)
 * check(iter.removeFirstOrNull() == 4)
 * check(iter.removeFirstOrNull() == null)
 * ```
 *
 * Here's the same example, but with [takeWhile] and [map]:
 *
 * [takeWhile]: Iterator.takeWhile
 * [map]: Iterator.map
 *
 * ```kotlin
 * val a = intArrayOf(-1, 4, 0, 1)
 * var iter = a.map({ x -> 16.checkedDiv(x) }).takeWhile({ x -> x != null }).map({ x -> x!! })
 * check(iter.next() == -16)
 * check(iter.next() == 4)
 * check(iter.next() == null)
 * ```
 *
 * Stopping after an initial [None]:
 *
 * ```kotlin
 * val a = listOf(0, 1, 2, -3, 4, 5, -6)
 * val iter = a.intoIter().mapWhile({ x -> UInt.tryFrom(x).ok() })
 * val vec = iter.collect()
 * // We have more elements that could fit in u32 (such as 4, 5), but `mapWhile` returned `None` for `- 3`
 * // (as the `predicate` returned `None`) and `collect` stops at the first `None` encountered.
 * check(vec == listOf(0, 1, 2))
 * ```
 *
 * Because `mapWhile()` needs to look at the value in order to see if it
 * should be included or not, consuming iterators will see that it is
 * removed:
 *
 * ```kotlin
 * val a = listOf(1, 2, -3, 4)
 * var iter = a.intoIter()
 * val result: List<UInt> = iter.byRef().mapWhile({ n -> UInt.tryFrom(n).ok() }).toMutableList()
 * check(result == listOf(1u, 2u))
 * val result1: List<Int> = iter.toMutableList()
 * check(result1 == listOf(4))
 * ```
 *
 * The `- 3` is no longer there, because it was consumed in order to see if
 * the iteration should stop, but wasn't placed back into the iterator.
 *
 * Note that unlike [takeWhile] this iterator is **not** fused.
 * It is also not specified what this iterator returns after the first [None] is returned.
 * If you need a fused iterator, use [fuse].
 *
 * [fuse]: Iterator.fuse
 */
public fun <A : Step<A>, B> RangeInclusive<A>.mapWhile(predicate: (A) -> B?): MapWhile<RangeInclusive<A>, (A) -> B?> = MapWhile.new(this, predicate)

/**
 * Creates an iterator that skips the first `n` elements.
 *
 * `skip(n)` skips elements until `n` elements are skipped or the end of the
 * iterator is reached (whichever happens first). After that, all the remaining
 * elements are yielded. In particular, if the original iterator is too short,
 * then the returned iterator is empty.
 *
 * Rather than overriding this method directly, instead override the `nth` method.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().skip(2)
 * check(iter.next() == 3)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.skip(n: Int): Skip<RangeInclusive<A>> = Skip.new(this, n)

/**
 * Creates an iterator that yields the first `n` elements, or fewer
 * if the underlying iterator ends sooner.
 *
 * `take(n)` yields elements until `n` elements are yielded or the end of
 * the iterator is reached (whichever happens first).
 * The returned iterator is a prefix of length `n` if the original iterator
 * contains at least `n` elements, otherwise it contains all of the
 * (fewer than `n`) elements of the original iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().take(2)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * `take()` is often used with an infinite iterator, to make it finite:
 *
 * ```kotlin
 * var iter = (0 until Int.MAX_VALUE).take(3)
 * check(iter.next() == 0)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * If less than `n` elements are available,
 * `take` will limit itself to the size of the underlying iterator:
 *
 * ```kotlin
 * val v = listOf(1, 2)
 * var iter = v.intoIter().take(5)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * ```
 *
 * Use [byRef] to take from the iterator without consuming it, and then
 * continue using the original iterator:
 *
 * ```kotlin
 * var words = ArrayDeque(listOf("hello", "world", "of", "Rust"))
 * // Take the first two words.
 * val helloWorld = words.byRef().take(2).collect()
 * check(helloWorld == mutableListOf("hello", "world"))
 * // Collect the rest of the words.
 * // We can only do this because we used `byRef` earlier.
 * val ofRust = words.collect()
 * check(ofRust == mutableListOf("of", "Rust"))
 * ```
 *
 * [byRef]: Iterator.byRef
 */
public fun <A : Step<A>> RangeInclusive<A>.take(n: Int): Take<RangeInclusive<A>> = Take.new(this, n)

/**
 * An iterator adapter which, like [fold], holds internal state, but
 * unlike [fold], produces a new iterator.
 *
 * [fold]: Iterator.fold
 *
 * `scan()` takes two arguments: an initial value which seeds the internal
 * state, and a closure with two arguments, the first being a mutable
 * reference to the internal state and the second an iterator element.
 * The closure can assign to the internal state to share state between
 * iterations.
 *
 * On iteration, the closure will be applied to each element of the
 * iterator and the return value from the closure, an [Option], is
 * returned by the `next` method. Thus the closure can return
 * `Some(value)` to yield `value`, or `None` to end the iteration.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3, 4)
 * var iter = a.intoIter().scan(1, closure@{ state, x ->
 *     // each iteration, we'll multiply the state by the element ...
 *     state = state * x
 *     // ... and terminate if the state exceeds 6
 *     if (state > 6) {
 *         return@closure null
 *     }
 *     // ... else yield the negation of the state
 *     -state
 * })
 * check(iter.next() == -1)
 * check(iter.next() == -2)
 * check(iter.next() == -6)
 * check(iter.next() == null)
 * ```
 */
public fun <A : Step<A>, St, B> RangeInclusive<A>.scan(initialState: St, f: (St, A) -> B?): Scan<RangeInclusive<A>, St, (St, A) -> B?> = Scan.new(this, initialState, f)

/**
 * Creates an iterator that works like map, but flattens nested structure.
 *
 * The [map] adapter is very useful, but only when the closure
 * argument produces values. If it produces an iterator instead, there's
 * an extra layer of indirection. `flatMap()` will remove this extra layer
 * on its own.
 *
 * You can think of `flatMap(f)` as the semantic equivalent
 * of [map]ping, and then [flatten]ing as in `map(f).flatten()`.
 *
 * Another way of thinking about `flatMap()`: [map]s closure returns
 * one item for each element, and `flatMap()`s closure returns an
 * iterator for each element.
 *
 * [map]: Iterator.map
 * [flatten]: Iterator.flatten
 *
 * # Examples
 *
 * ```kotlin
 * val words = listOf("alpha", "beta", "gamma")
 * // chars() returns an iterator
 * val merged: String = words.flatMap({ s -> s.chars() }).joinToString("")
 * check(merged == "alphabetagamma")
 * ```
 */
public fun <A : Step<A>, U> RangeInclusive<A>.flatMap(f: (A) -> U): FlatMap<RangeInclusive<A>, U, (A) -> U> = FlatMap.new(this, f)

/**
 * Creates an iterator that flattens nested structure.
 *
 * This is useful when you have an iterator of iterators or an iterator of
 * things that can be turned into iterators and you want to remove one
 * level of indirection.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val data = mutableListOf(mutableListOf(1, 2, 3, 4), mutableListOf(5, 6))
 * val flattened = ArrayDeque(data).flatten().collect()
 * check(flattened == listOf(1, 2, 3, 4, 5, 6))
 * ```
 *
 * Mapping and then flattening:
 *
 * ```kotlin
 * val words = listOf("alpha", "beta", "gamma")
 * // chars() returns an iterator
 * val merged: String = words.map({ s -> s.chars() }).flatten().joinToString("")
 * check(merged == "alphabetagamma")
 * ```
 *
 * You can also rewrite this in terms of [flatMap], which is preferable
 * in this case since it conveys intent more clearly:
 *
 * ```kotlin
 * val words = listOf("alpha", "beta", "gamma")
 * // chars() returns an iterator
 * val merged: String = words.flatMap({ s -> s.chars() }).joinToString("")
 * check(merged == "alphabetagamma")
 * ```
 *
 * Flattening works on any `IntoIterator` type, including `Option` and `Result`:
 *
 * ```kotlin
 * val options = mutableListOf(123, 321, null, 231)
 * val flattenedOptions = ArrayDeque(options).flatten().collect()
 * check(flattenedOptions == listOf(123, 321, 231))
 * val results = mutableListOf(Result.success(123), Result.success(321), Result.failure(456), Result.success(231))
 * val flattenedResults = ArrayDeque(results).flatten().collect()
 * check(flattenedResults == listOf(123, 321, 231))
 * ```
 *
 * Flattening only removes one level of nesting at a time:
 *
 * ```kotlin
 * val d3 = listOf(listOf(listOf(1, 2), listOf(3, 4)), listOf(listOf(5, 6), listOf(7, 8)))
 * val d2 = d3.intoIter().flatten().collect()
 * check(d2 == listOf(listOf(1, 2), listOf(3, 4), listOf(5, 6), listOf(7, 8)))
 * val d1 = d3.intoIter().flatten().flatten().collect()
 * check(d1 == listOf(1, 2, 3, 4, 5, 6, 7, 8))
 * ```
 *
 * Here we see that `flatten()` does not perform a "deep" flatten.
 * Instead, only one level of nesting is removed. That is, if you
 * `flatten()` a three-dimensional array, the result will be
 * two-dimensional and not one-dimensional. To get a one-dimensional
 * structure, you have to `flatten()` again.
 *
 * [flatMap]: Iterator.flatMap
 */
public fun <A : Step<A>> RangeInclusive<A>.flatten(): Flatten<RangeInclusive<A>> = Flatten.new(this)

/**
 * Calls the given function `f` for each contiguous window of size `N` over
 * `self` and returns an iterator over the outputs of `f`. Like [slice.windows],
 * the windows during mapping overlap as well.
 *
 * In the following example, the closure is called three times with the
 * arguments `[`a`, `b`]`, `[`b`, `c`]` and `[`c`, `d`]` respectively.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     val strings = "abcd".chars().mapWindows({ param0 -> "$x+$y" }).toMutableList()
 *     check(strings == mutableListOf("a+b", "b+c", "c+d"))
 * }
 * ```
 *
 * Note that the const parameter `N` is usually inferred by the
 * destructured argument in the closure.
 *
 * The returned iterator yields 𝑘 − `N` + 1 items (where 𝑘 is the number of
 * items yielded by `self`). If 𝑘 is less than `N`, this method yields an
 * empty iterator.
 *
 * [slice.windows]: slice.windows
 *
 * # Panics
 *
 * Panics if `N` is zero.
 *
 * # Examples
 *
 * Building the sums of neighboring numbers.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     var it = listOf(1, 3, 8, 1).iter().mapWindows({ param0 -> a + b })
 *     check(it.next() == 4)
 *     // 1 + 3
 *     check(it.next() == 11)
 *     // 3 + 8
 *     check(it.next() == 9)
 *     // 8 + 1
 *     check(it.next() == null)
 * }
 * ```
 *
 * Since the elements in the following example implement `Copy`, we can
 * just copy the array and get an iterator over the windows.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     var it = "ferris".chars().mapWindows({ w: List<Any> -> w })
 *     check(it.next() == listOf('f', 'e', 'r'))
 *     check(it.next() == listOf('e', 'r', 'r'))
 *     check(it.next() == listOf('r', 'r', 'i'))
 *     check(it.next() == listOf('r', 'i', 's'))
 *     check(it.next() == null)
 * }
 * ```
 *
 * You can also use this function to check the sortedness of an iterator.
 * For the simple case, rather use [Iterator.isSorted].
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     var it = floatArrayOf(0.5f, 1.0f, 3.5f, 3.0f, 8.5f, 8.5f, Float.NaN).iter().mapWindows({ param0 -> a <= b })
 *     check(it.next() == true)
 *     // 0.5 <= 1.0
 *     check(it.next() == true)
 *     // 1.0 <= 3.5
 *     check(it.next() == false)
 *     // 3.5 <= 3.0
 *     check(it.next() == true)
 *     // 3.0 <= 8.5
 *     check(it.next() == true)
 *     // 8.5 <= 8.5
 *     check(it.next() == false)
 *     // 8.5 <= NAN
 *     check(it.next() == null)
 * }
 * ```
 *
 * For non-fused iterators, the window is reset after `None` is yielded.
 *
 * ```kotlin
 * @feature(iterMapWindows)
 * public fun doctestEntry() {
 *     open class NonFusedIterator(public var state: Int) : Iterable<Int> {
 *         override fun iterator(): Iterator<Int> = object : AbstractIterator<Int>() {
 *             override fun computeNext() {
 *                 when (val v = this@NonFusedIterator.next()) {
 *                     null -> done()
 *                     else -> setNext(v)
 *                 }
 *             }
 *         }
 *
 *         public open fun next(): Int? {
 *             val value = this.state
 *             this.state = this.state + 1
 *             // Skip every 5th number
 *             return if ((value + 1) % 5 == 0) {
 *                 null
 *             } else {
 *                 value
 *             }
 *         }
 *     }
 *     var iter = NonFusedIterator.default()
 *     check(iter.next() == 0)
 *     check(iter.next() == 1)
 *     check(iter.next() == 2)
 *     check(iter.next() == 3)
 *     check(iter.next() == null)
 *     check(iter.next() == 5)
 *     check(iter.next() == 6)
 *     check(iter.next() == 7)
 *     check(iter.next() == 8)
 *     check(iter.next() == null)
 *     check(iter.next() == 10)
 *     check(iter.next() == 11)
 *     var iter1 = NonFusedIterator.default().mapWindows({ arr: List<Any> -> arr })
 *     check(iter1.next() == listOf(0, 1))
 *     check(iter1.next() == listOf(1, 2))
 *     check(iter1.next() == listOf(2, 3))
 *     check(iter1.next() == null)
 *     check(iter1.next() == listOf(5, 6))
 *     check(iter1.next() == listOf(6, 7))
 *     check(iter1.next() == listOf(7, 8))
 *     check(iter1.next() == null)
 *     check(iter1.next() == listOf(10, 11))
 *     check(iter1.next() == listOf(11, 12))
 *     check(iter1.next() == listOf(12, 13))
 *     check(iter1.next() == null)
 * }
 * ```
 */
public fun <A : Step<A>, R> RangeInclusive<A>.mapWindows(f: (List<A>) -> R, n: Int = 0): MapWindows<RangeInclusive<A>, (List<A>) -> R> = MapWindows.new(this, f, n)

/**
 * Creates an iterator which ends after the first [None].
 *
 * After an iterator returns [None], future calls may or may not yield
 * [Some] again. `fuse()` adapts an iterator, ensuring that after a
 * [None] is given, it will always return [None] forever.
 *
 * Note that the [Fuse] wrapper is a no-op on iterators that implement
 * the [FusedIterator] trait. `fuse()` may therefore behave incorrectly
 * if the [FusedIterator] trait is improperly implemented.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * ```kotlin
 * // an iterator which alternates between Some and None
 * open class Alternate(public var state: Int) : Iterable<Int> {
 *     override fun iterator(): Iterator<Int> = object : AbstractIterator<Int>() {
 *         override fun computeNext() {
 *             when (val v = this@Alternate.next()) {
 *                 null -> done()
 *                 else -> setNext(v)
 *             }
 *         }
 *     }
 *
 *     public open fun next(): Int? {
 *         val value = this.state
 *         this.state = this.state + 1
 *         // if it's even, Some(i32), else None
 *         return (value % 2 == 0).thenSome(value)
 *     }
 * }
 * var iter = Alternate(state = 0)
 * // we can see our iterator going back and forth
 * check(iter.next() == 0)
 * check(iter.next() == null)
 * check(iter.next() == 2)
 * check(iter.next() == null)
 * // however, once we fuse it...
 * var iter1 = iter.fuse()
 * check(iter1.next() == 4)
 * check(iter1.next() == null)
 * // it will always return `None` after the first time.
 * check(iter1.next() == null)
 * check(iter1.next() == null)
 * check(iter1.next() == null)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.fuse(): Fuse<RangeInclusive<A>> = Fuse.new(this)

/**
 * Does something with each element of an iterator, passing the value on.
 *
 * When using iterators, you'll often chain several of them together.
 * While working on such code, you might want to check out what's
 * happening at various parts in the pipeline. To do that, insert
 * a call to `inspect()`.
 *
 * It's more common for `inspect()` to be used as a debugging tool than to
 * exist in your final code, but applications may find it useful in certain
 * situations when errors need to be logged before being discarded.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 4, 2, 3)
 * // this iterator sequence is complex.
 * val sum = a.iter().cloned().filter({ x -> x % 2 == 0 }).fold(0, { sum, i -> sum + i })
 * println("$sum")
 * // let's add some inspect() calls to investigate what's happening
 * val sum1 = a.iter().cloned().inspect({ x -> println("about to filter: $x") }).filter({ x -> x % 2 == 0 }).inspect({ x -> println("made it through filter: $x") }).fold(0, { sum1, i -> sum1 + i })
 * println("$sum1")
 * ```
 *
 * This will print:
 *
 * ```text
 * 6
 * about to filter: 1
 * about to filter: 4
 * made it through filter: 4
 * about to filter: 2
 * made it through filter: 2
 * about to filter: 3
 * 6
 * ```
 *
 * Logging errors before discarding them:
 *
 * ```kotlin
 * val lines = listOf("1", "2", "a")
 * val sum: Int = lines.map({ line -> (line.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))) }).inspect({ num ->
 *     when (val matchVal = num) {
 *         is Err -> {
 *             val (e) = matchVal
 *             println("Parsing error: $e")
 *         }
 *         else -> {}
 *     }
 * }).mapNotNull(Result.ok).sum()
 * println("Sum: $sum")
 * ```
 *
 * This will print:
 *
 * ```text
 * Parsing error: invalid digit found in string
 * Sum: 3
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.inspect(f: (A) -> Unit): Inspect<RangeInclusive<A>, (A) -> Unit> = Inspect.new(this, f)

/**
 * Creates a "by reference" adapter for this instance of `Iterator`.
 *
 * Consuming method calls (direct or indirect calls to `next`)
 * on the "by reference" adapter will consume the original iterator,
 * but ownership-taking methods (those with a `self` parameter)
 * only take ownership of the "by reference" iterator.
 *
 * This is useful for applying ownership-taking methods
 * (such as `take` in the example below)
 * without giving up ownership of the original iterator,
 * so you can use the original iterator afterwards.
 *
 * Uses [`impl.I.Iterator.Sized.Iterator.forLoop.mut.I`](Iterator#impl-Iterator-for-%26mut+I).
 *
 * # Examples
 *
 * ```kotlin
 * var words = ArrayDeque(listOf("hello", "world", "of", "Rust"))
 * // Take the first two words.
 * val helloWorld = words.byRef().take(2).collect()
 * check(helloWorld == mutableListOf("hello", "world"))
 * // Collect the rest of the words.
 * // We can only do this because we used `byRef` earlier.
 * val ofRust = words.collect()
 * check(ofRust == mutableListOf("of", "Rust"))
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.byRef(): RangeInclusive<A> = this

/**
 * Transforms an iterator into a collection.
 *
 * `collect()` takes ownership of an iterator and produces whichever
 * collection type you request. The iterator itself carries no knowledge of
 * the eventual container; the target collection is chosen entirely by the
 * type you ask `collect()` to return. This makes `collect()` one of the
 * more powerful methods in the standard library, and it shows up in a wide
 * variety of contexts.
 *
 * The most basic pattern in which `collect()` is used is to turn one
 * collection into another. You take a collection, call [iter] on it,
 * do a bunch of transformations, and then `collect()` at the end.
 *
 * `collect()` can also create instances of types that are not typical
 * collections. For example, a [String] can be built from [char]s,
 * and an iterator of [`Result.T.E`][Result] items can be collected
 * into `Result<Collection<T>, E>`. See the examples below for more.
 *
 * Because `collect()` is so general, it can cause problems with type
 * inference. As such, `collect()` is one of the few times you'll see
 * the syntax affectionately known as the `turbofish`: `<>`. This
 * helps the inference algorithm understand specifically which collection
 * you're trying to collect into.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled: List<Int> = a.iter().map({ x -> x * 2 }).toMutableList()
 * check(mutableListOf(2, 4, 6) == doubled)
 * ```
 *
 * Note that we needed the `: List<Int>` on the left-hand side. This is because
 * we could collect into, for example, a [VecDeque.T] instead:
 *
 * [VecDeque.T]: ../../std/collections/struct.VecDeque.html
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled: VecDeque<Int> = a.iter().map({ x -> x * 2 }).collect()
 * check(2 == doubled[0])
 * check(4 == doubled[1])
 * check(6 == doubled[2])
 * ```
 *
 * Using the `turbofish` instead of annotating `doubled`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled = a.iter().map({ x -> x * 2 }).toMutableList()
 * check(mutableListOf(2, 4, 6) == doubled)
 * ```
 *
 * Because `collect()` only cares about what you're collecting into, you can
 * still use a partial type hint, `_`, with the turbofish:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val doubled = a.iter().map({ x -> x * 2 }).collect<Vec>()
 * check(mutableListOf(2, 4, 6) == doubled)
 * ```
 *
 * Using `collect()` to make a [String]:
 *
 * ```kotlin
 * val chars = listOf('g', 'd', 'k', 'k', 'n')
 * val hello: String = chars.intoIter().map({ x -> x.toUByte() }).map({ x -> (x + 1).toInt().toChar() }).joinToString("")
 * check("hello" == hello)
 * ```
 *
 * If you have a list of [`Result.T.E`][Result]s, you can use `collect()` to
 * see if any of them failed:
 *
 * ```kotlin
 * val results = listOf(Result.success(1), Result.failure("nope"), Result.success(3), Result.failure("bad"))
 * val result = results.intoIter().collect()
 * // gives us the first error
 * check(Result.failure("nope") == result)
 * val results1 = listOf(Result.success(1), Result.success(3))
 * val result1 = results1.intoIter().collect()
 * // gives us the list of answers
 * check(Result.success(mutableListOf(1, 3)) == result1)
 * ```
 *
 * [iter]: Iterator.next
 * [String]: ../../std/string/struct.String.html
 * [char]: type@char
 */
public inline fun <A : Step<A>, reified B> RangeInclusive<A>.collect(): B {
    if (false) {
        val hint = this.sizeHint()
        check(hint.second.isNoneOr({ high -> high >= hint.first })) { "Malformed size_hint $hint" }
    }
    return FromIterator.fromIter(this)
}

/**
 * Fallibly transforms an iterator into a collection, short circuiting if
 * a failure is encountered.
 *
 * `tryCollect()` is a variation of [`collect`][collect] that allows fallible
 * conversions during collection. Its main use case is simplifying conversions from
 * iterators yielding [`Option.T`][Option] into `Option<Collection<T >>`, or similarly for other [Try]
 * types (e.g. [Result]).
 *
 * Importantly, `tryCollect()` doesn't require that the outer [Try] type also implements [FromIterator];
 * only the inner type produced on `Try.Output` must implement it. Concretely,
 * this means that collecting into `ControlFlow<_, List<Int >>` is valid because `List<Int>` implements
 * [FromIterator], even though [ControlFlow] doesn't.
 *
 * Also, if a failure is encountered during `tryCollect()`, the iterator is still valid and
 * may continue to be used, in which case it will continue iterating starting after the element that
 * triggered the failure. See the last example below for an example of how this works.
 *
 * # Examples
 * Successfully collecting an iterator of `Option<Int>` into `Option<List<Int >>`:
 * ```kotlin
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u = mutableListOf(1, 2, 3)
 *     val v = ArrayDeque(u).tryCollect<List<Int>>()
 *     check(v == mutableListOf(1, 2, 3))
 * }
 * ```
 *
 * Failing to collect in the same way:
 * ```kotlin
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u = mutableListOf(1, 2, null, 3)
 *     val v = ArrayDeque(u).tryCollect<List<Int>>()
 *     check(v == null)
 * }
 * ```
 *
 * A similar example, but with `Result`:
 * ```kotlin
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u: List<Result<Int>> = mutableListOf(Result.success(1), Result.success(2), Result.success(3))
 *     val v = ArrayDeque(u).tryCollect<List<Int>>()
 *     check(v == Result.success(mutableListOf(1, 2, 3)))
 *     val u1 = mutableListOf(Result.success(1), Result.success(2), Result.failure(Unit), Result.success(3))
 *     val v1 = ArrayDeque(u1).tryCollect<List<Int>>()
 *     check(v1 == Result.failure(Unit))
 * }
 * ```
 *
 * Finally, even [ControlFlow] works, despite the fact that it
 * doesn't implement [FromIterator]. Note also that the iterator can
 * continue to be used, even if a failure is encountered:
 *
 * ```kotlin
 * import core.ops.controlflow.Break
 * import core.ops.controlflow.Continue
 *
 * @feature(iteratorTryCollect)
 * public fun doctestEntry() {
 *     val u = listOf(Continue(1), Continue(2), Break(3), Continue(4), Continue(5))
 *     var it = u.intoIter()
 *     val v = it.tryCollect<Vec>()
 *     check(v == Break(3))
 *     val v1 = it.tryCollect<Vec>()
 *     check(v1 == Continue(mutableListOf(4, 5)))
 * }
 * ```
 *
 * [collect]: Iterator.collect
 */
public fun <Output, Residual, A : Step<A>, B> RangeInclusive<A>.tryCollect(): ChangeOutputType<A, B> where Residual : Residual<Output, Any?> = tryProcess(ByRefSized(this), { i -> i.collect() })

/**
 * Collects all the items from an iterator into a collection.
 *
 * This method consumes the iterator and adds all its items to the
 * passed collection. The collection is then returned, so the call chain
 * can be continued.
 *
 * This is useful when you already have a collection and want to add
 * the iterator items to it.
 *
 * This method is a convenience method to call [Extend.extend](trait.Extend.html),
 * but instead of being called on a collection, it's called on an iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterCollectInto)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     var vec: List<Int> = mutableListOf(0, 1)
 *     a.iter().map({ x -> x * 2 }).collectInto(vec)
 *     a.iter().map({ x -> x * 10 }).collectInto(vec)
 *     check(vec == mutableListOf(0, 1, 2, 4, 6, 10, 20, 30))
 * }
 * ```
 *
 * `List` can have a manual set capacity to avoid reallocating it:
 *
 * ```kotlin
 * @feature(iterCollectInto)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     var vec: List<Int> = ArrayList(6)
 *     a.iter().map({ x -> x * 2 }).collectInto(vec)
 *     a.iter().map({ x -> x * 10 }).collectInto(vec)
 *     check(6 == vec.capacity())
 *     check(vec == mutableListOf(2, 4, 6, 10, 20, 30))
 * }
 * ```
 *
 * The returned mutable reference can be used to continue the call chain:
 *
 * ```kotlin
 * @feature(iterCollectInto)
 * public fun doctestEntry() {
 *     val a = listOf(1, 2, 3)
 *     var vec: List<Int> = ArrayList(6)
 *     val count = a.iter().collectInto(vec).iter().count()
 *     check(count == vec.size)
 *     check(vec == mutableListOf(1, 2, 3))
 *     val count1 = a.iter().collectInto(vec).iter().count()
 *     check(count1 == vec.size)
 *     check(vec == mutableListOf(1, 2, 3, 1, 2, 3))
 * }
 * ```
 */
public fun <A : Step<A>, E> RangeInclusive<A>.collectInto(collection: E): E {
    collection.extend(this)
    return collection
}

/**
 * Consumes an iterator, creating two collections from it.
 *
 * The predicate passed to `partition()` can return `true`, or `false`.
 * `partition()` returns a pair, all of the elements for which it returned
 * `true`, and all of the elements for which it returned `false`.
 *
 * See also [isPartitioned] and [partitionInPlace].
 *
 * [isPartitioned]: Iterator.isPartitioned
 * [partitionInPlace]: Iterator.partitionInPlace
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val (even: Vec, odd: Vec) = a.intoIter().partition({ n -> n % 2 == 0 })
 * check(even == listOf(2))
 * check(odd == listOf(1, 3))
 * ```
 */
public fun <A : Step<A>, B> RangeInclusive<A>.partition(f: (A) -> Boolean, defaultBFn: () -> B): Pair<B, B> {
    fun <T, B> extend(f1: (T) -> Boolean, left: B, right: B): (Unit, T) -> Unit =
        { x ->
            if (f1(x)) {
                left.extendOne(x)
            } else {
                right.extendOne(x)
            }
        }
    val left: B = defaultBFn()
    val right: B = defaultBFn()
    this.fold(Unit, extend(f, left, right))
    return Pair(left, right)
}

/**
 * Reorders the elements of this iterator *in-place* according to the given predicate,
 * such that all those that return `true` precede all those that return `false`.
 * Returns the number of `true` elements found.
 *
 * The relative order of partitioned items is not maintained.
 *
 * # Current implementation
 *
 * The current algorithm tries to find the first element for which the predicate evaluates
 * to false and the last element for which it evaluates to true, and repeatedly swaps them.
 *
 * Time complexity: *O*(*n*)
 *
 * See also [isPartitioned] and [partition].
 *
 * [isPartitioned]: Iterator.isPartitioned
 * [partition]: Iterator.partition
 *
 * # Examples
 *
 * ```kotlin
 * @feature(iterPartitionInPlace)
 * public fun doctestEntry() {
 *     var a = mutableListOf(1, 2, 3, 4, 5, 6, 7)
 *     // Partition in-place between evens and odds
 *     val i = ArrayDeque(a).partitionInPlace({ n -> n % 2 == 0 })
 *     check(i == 3)
 *     check(a[0 until i].all({ n -> n % 2 == 0 }))
 *     // evens
 *     check(a[i until a.size].all({ n -> n % 2 == 1 }))
 *     // odds
 * }
 * ```
 */
public fun <A : Step<A>, T> RangeInclusive<A>.partitionInPlace(predicate: (T) -> Boolean): Int {
    fun <T> isFalse(predicate1: (T) -> Boolean, trueCount: RustMutableReference<Int>): (T) -> Boolean {
        val trueCount1 = trueCount
        return { x ->
            val p = predicate1(x)
            (trueCount1).let { targetPlace ->
                var currentValue = targetPlace.read()
                currentValue += ((if (p) 1 else 0))
                targetPlace.write(currentValue)
            }
            !p
        }
    }
    fun <T> isTrue(predicate1: (T) -> Boolean): (T) -> Boolean = { x -> predicate1(x) }
    val localStorageL2372C8 = AddressableLocal(0, PrimitiveLayouts.I32)
    var trueCount by localStorageL2372C8
    while (true) {
        val matchVal = this.indexOf(isFalse(predicate, RustMutableReference(localStorageL2372C8.asMutPtr(), localStorageL2372C8.layout))).takeIf { it >= 0 }
        if (matchVal == null) break
        val head = matchVal
        when (val matchVal1 = this.rfind(isTrue(predicate))) {
            null -> {
                break
            }
            else -> {
                val tail = matchVal1
                swap(head, tail)
                trueCount += 1
            }
        }
    }
    return trueCount
}

/**
 * Checks if the elements of this iterator are partitioned according to the given predicate,
 * such that all those that return `true` precede all those that return `false`.
 *
 * See also [partition] and [partitionInPlace].
 *
 * [partition]: Iterator.partition
 * [partitionInPlace]: Iterator.partitionInPlace
 *
 * # Examples
 *
 * ```kotlin
 * @feature(iterIsPartitioned)
 * public fun doctestEntry() {
 *     check("Iterator".chars().isPartitioned(Char.isUppercase))
 *     check(!"IntoIterator".chars().isPartitioned(Char.isUppercase))
 * }
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.isPartitioned(predicate: (A) -> Boolean): Boolean = this.all(predicate) || !this.any(predicate)

/**
 * An iterator method that applies a fallible function to each item in the
 * iterator, stopping at the first error and returning that error.
 *
 * This can also be thought of as the fallible form of [forEach]
 * or as the stateless version of [tryFold].
 *
 * [forEach]: Iterator.forEach
 * [tryFold]: Iterator.tryFold
 *
 * # Examples
 *
 * ```kotlin
 * import std.fs.rename
 * import std.io.Write
 * import std.io.stdout
 * import std.path.Path
 *
 * val data = listOf("noTea.txt", "staleBread.json", "torrentialRain.png")
 * val res = ArrayDeque(data).tryForEach({ x -> stdout().appendLine("$x") })
 * check(res.isOk())
 * var it = ArrayDeque(data).cloned()
 * val res1 = it.tryForEach({ x -> rename(x, Path.new(x).withExtension("old")) })
 * check(res1.isErr())
 * // It short-circuited, so the remaining items are still in the iterator:
 * check(it.removeFirstOrNull() == "staleBread.json")
 * ```
 *
 * The [ControlFlow] type can be used with this method for the situations
 * in which you'd use `break` and `continue` in a normal loop:
 *
 * ```kotlin
 * import std.ops.ControlFlow
 *
 * val r = (2 until 100).tryForEach(closure@{ x ->
 *     if (323 % x == 0) {
 *         return@closure ControlFlow.Break(x)
 *     }
 *     ControlFlow.Continue(Unit)
 * })
 * check(r == ControlFlow.Break(17))
 * ```
 */
public fun <Residual, A : Step<A>, R> RangeInclusive<A>.tryForEach(f: (A) -> R): R where R : Try<R, Unit, Residual>, Residual : Residual<Output, Any?> {
    fun <T, R> call(f1: (T) -> R): (Unit, T) -> R = { x -> f1(x) }
    return this.tryFold(Unit, call(f))
}

/**
 * Reduces the elements to a single one, by repeatedly applying a reducing
 * operation.
 *
 * If the iterator is empty, returns [None]; otherwise, returns the
 * result of the reduction.
 *
 * The reducing function is a closure with two arguments: an `accumulator`, and an element.
 * For iterators with at least one element, this is the same as [fold]
 * with the first element of the iterator as the initial accumulator value, folding
 * every subsequent element into it.
 *
 * [fold]: Iterator.fold
 *
 * # Example
 *
 * ```kotlin
 * val reduced: Int = (1 until 10).reduce({ acc, e -> acc + e }).unwrapOr(0)
 * check(reduced == 45)
 * // Which is equivalent to doing it with `fold`:
 * val folded: Int = (1 until 10).fold(0, { acc, e -> acc + e })
 * check(reduced == folded)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.reduce(f: (A, A) -> A): A? {
    val first = (this.next() ?: return null)
    return this.fold(first, f)
}

/**
 * Reduces the elements to a single one by repeatedly applying a reducing operation. If the
 * closure returns a failure, the failure is propagated back to the caller immediately.
 *
 * The return type of this method depends on the return type of the closure. If the closure
 * returns `Result<Self.Item, E>`, then this function will return `Result<Option<Self.Item>,
 * E>`.If the closure returns`Option<Self.Item>`, then this function will return
 * `Option<Option<Self.Item >>`.
 *
 * When called on an empty iterator, this function will return either `Some(None)` or
 * `Ok(None)` depending on the type of the provided closure.
 *
 * For iterators with at least one element, this is essentially the same as calling
 * [tryFold] with the first element of the iterator as the initial accumulator value.
 *
 * [tryFold]: Iterator.tryFold
 *
 * # Examples
 *
 * Safely calculate the sum of a series of numbers:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.option.Option
 *
 * @feature(iteratorTryReduce)
 * public fun doctestEntry() {
 *     val numbers: List<Int> = mutableListOf(10, 20, 5, 23, 0)
 *     val sum = ArrayDeque(numbers).tryReduce({ x, y -> x.checkedAdd(y) })
 *     check((sum).eq(Option.Some<Int?>(58)))
 * }
 * ```
 *
 * Determine when a reduction short circuited:
 *
 * ```kotlin
 * @feature(iteratorTryReduce)
 * public fun doctestEntry() {
 *     val numbers = mutableListOf(1, 2, 3, Int.MAX_VALUE, 4, 5)
 *     val sum = ArrayDeque(numbers).tryReduce({ x, y -> x.checkedAdd(y) })
 *     check(sum == null)
 * }
 * ```
 *
 * Determine when a reduction was not performed because there are no elements:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.option.Option
 *
 * @feature(iteratorTryReduce)
 * public fun doctestEntry() {
 *     val numbers: List<Int> = mutableListOf()
 *     val sum = ArrayDeque(numbers).tryReduce({ x, y -> x.checkedAdd(y) })
 *     check((sum).eq(Option.Some<Any?>(null)))
 * }
 * ```
 *
 * Use a [Result] instead of an [Option]:
 *
 * ```kotlin
 * @feature(iteratorTryReduce)
 * public fun doctestEntry(): Result<Unit> {
 *     val numbers = mutableListOf("1", "2", "3", "4", "5")
 *     val max = ArrayDeque(numbers).tryReduce(closure@{ x, y ->
 *         if ((x.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))).getOrElse { return@closure Result.failure(it) } > (y.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))).getOrElse { return@closure Result.failure(it) }) {
 *             Result.success(x)
 *         } else {
 *             Result.success(y)
 *         }
 *     })
 *     check(max == Result.success("5"))
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun <Residual, A : Step<A>, R> RangeInclusive<A>.tryReduce(f: (A, A) -> R): ChangeOutputType<R, Output?> where R : Try<R, A, Residual>, Residual : Residual<Output, Any?> {
    val first =
        when (val matchVal = this.next()) {
            null -> {
                return Try.fromOutput(null)
            }
            else -> {
                val i = matchVal
                i
            }
        }
    return when (val matchVal1 = this.tryFold(first, f).branch()) {
        is ControlFlow.Break<*, *> -> {
            val r = matchVal1.cfBreakValue()
            FromResidual.fromResidual(r)
        }
        is ControlFlow.Continue<*, *> -> {
            val i1 = matchVal1.cfContinueValue()
            Try.fromOutput(i1)
        }
    }
}

/**
 * Tests if every element of the iterator matches a predicate.
 *
 * `all()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if they all return
 * `true`, then so does `all()`. If any of them return `false`, it
 * returns `false`.
 *
 * `all()` is short-circuiting; in other words, it will stop processing
 * as soon as it finds a `false`, given that no matter what else happens,
 * the result will also be `false`.
 *
 * An empty iterator returns `true`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().all({ x -> x > 0 }))
 * check(!a.intoIter().all({ x -> x > 2 }))
 * ```
 *
 * Stopping at the first `false`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(!iter.all({ x -> x != 2 }))
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 3)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.all(f: (A) -> Boolean): Boolean {
    fun <T> check(f1: (T) -> Boolean): (Unit, T) -> ControlFlow<Unit, Unit> =
        { x ->
            if (f1(x)) {
                ControlFlow.Continue(Unit)
            } else {
                ControlFlow.Break(Unit)
            }
        }
    return this.tryFold(Unit, check(f)) == ControlFlow.Continue(Unit)
}

/**
 * Tests if any element of the iterator matches a predicate.
 *
 * `any()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if any of them return
 * `true`, then so does `any()`. If they all return `false`, it
 * returns `false`.
 *
 * `any()` is short-circuiting; in other words, it will stop processing
 * as soon as it finds a `true`, given that no matter what else happens,
 * the result will also be `true`.
 *
 * An empty iterator returns `false`.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().any({ x -> x > 0 }))
 * check(!a.intoIter().any({ x -> x > 5 }))
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(iter.any({ x -> x != 2 }))
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 2)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.any(f: (A) -> Boolean): Boolean {
    fun <T> check(f1: (T) -> Boolean): (Unit, T) -> ControlFlow<Unit, Unit> =
        { x ->
            if (f1(x)) {
                ControlFlow.Break(Unit)
            } else {
                ControlFlow.Continue(Unit)
            }
        }
    return this.tryFold(Unit, check(f)) == ControlFlow.Break(Unit)
}

/**
 * Searches for an element of an iterator that satisfies a predicate.
 *
 * `find()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if any of them return
 * `true`, then `find()` returns [Some]. If they all return
 * `false`, it returns [None].
 *
 * `find()` is short-circuiting; in other words, it will stop processing
 * as soon as the closure returns `true`.
 *
 * Because `find()` takes a reference, and many iterators iterate over
 * references, this leads to a possibly confusing situation where the
 * argument is a double reference. You can see this effect in the
 * examples below, with `&& x`.
 *
 * If you need the index of the element, see [position].
 *
 * [Some]: Some
 * [position]: Iterator.position
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().indexOf({ x -> x == 2 }).takeIf { it >= 0 } == 2)
 * check(a.intoIter().indexOf({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Iterating over references:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // `iter()` yields references i.e. `Int` and `find()` takes a
 * // reference to each element.
 * check(a.iter().indexOf({ x -> x == 2 }).takeIf { it >= 0 } == 2)
 * check(a.iter().indexOf({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(iter.indexOf({ x -> x == 2 }).takeIf { it >= 0 } == 2)
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 3)
 * ```
 *
 * Note that `iter.find(f)` is equivalent to `iter.filter(f).next()`.
 */
public fun <A : Step<A>> RangeInclusive<A>.find(predicate: (A) -> Boolean): A? {
    fun <T> check(predicate1: (T) -> Boolean): (Unit, T) -> ControlFlow<T, Unit> =
        { x ->
            if (predicate1(x)) {
                ControlFlow.Break(x)
            } else {
                ControlFlow.Continue(Unit)
            }
        }
    return this.tryFold(Unit, check(predicate)).breakValue()
}

/**
 * Applies function to the elements of iterator and returns
 * the first non-none result.
 *
 * `iter.findMap(f)` is equivalent to `iter.filterMap(f).next()`.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf("lol", "NaN", "2", "5")
 * val firstNumber = ArrayDeque(a).findMap({ s -> s.parse().ok() })
 * check(firstNumber == 2)
 * ```
 */
public fun <A : Step<A>, B> RangeInclusive<A>.findMap(f: (A) -> B?): B? {
    fun <T, B> check(f1: (T) -> B?): (Unit, T) -> ControlFlow<B, Unit> =
        { x ->
            when (val matchVal = f1(x)) {
                null -> ControlFlow.Continue(Unit)
                else -> {
                    val x1 = matchVal
                    ControlFlow.Break(x1)
                }
            }
        }
    return this.tryFold(Unit, check(f)).breakValue()
}

/**
 * Applies function to the elements of iterator and returns
 * the first true result or the first error.
 *
 * The return type of this method depends on the return type of the closure.
 * If you return `Result<Boolean, E>` from the closure, you'll get a `Result<Option<Self.Item>, E>`.
 * If you return `Option<Boolean>` from the closure, you'll get an `Option<Option<Self.Item >>`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(tryFind)
 * public fun doctestEntry(): Result<Unit> {
 *     val a = listOf("1", "2", "lol", "NaN", "5")
 *     val isMyNum = closure@{ s: String, search: Int ->
 *         Result.success((s.toIntOrNull()?.let { Result.success(it) } ?: Result.failure(IllegalArgumentException("failed to parse Int"))).getOrElse { return@closure Result.failure(it) } == search)
 *     }
 *     val result = ArrayDeque(a).tryFind({ s -> isMyNum(s, 2) })
 *     check(result == Result.success("2"))
 *     val result1 = ArrayDeque(a).tryFind({ s -> isMyNum(s, 5) })
 *     check(result1.isErr())
 *     return Result.success(Unit)
 * }
 * ```
 *
 * This also supports other types which implement [Try], not just [Result].
 *
 * ```kotlin
 * @file:OptIn(ExperimentalUnsignedTypes.cls)
 *
 * import io.github.kotlinmania.rustlang.core.option.Option
 * import std.num.NonZero
 *
 * @feature(tryFind)
 * public fun doctestEntry() {
 *     val a = uintArrayOf(3u, 5u, 7u, 4u, 9u, 0u, 11u)
 *     val result = ArrayDeque((a).toList()).tryFind({ x -> NonZero.new(x).map({ y -> y.isPowerOfTwo() }) })
 *     check((result).eq(Option.Some<Int?>(4)))
 *     val result1 = ArrayDeque((a).toList()).take(3).tryFind({ x -> NonZero.new(x).map({ y -> y.isPowerOfTwo() }) })
 *     check((result1).eq(Option.Some<Any?>(null)))
 *     val result2 = ArrayDeque((a).toList()).rev().tryFind({ x -> NonZero.new(x).map({ y -> y.isPowerOfTwo() }) })
 *     check(result2 == null)
 * }
 * ```
 */
public fun <Residual, A : Step<A>, R> RangeInclusive<A>.tryFind(f: (A) -> R): ChangeOutputType<R, A?> where R : Try<R, Boolean, Residual>, Residual : Residual<Output, Any?> {
    fun <TryType, I, V, R> check(f1: (I) -> V): (Unit, I) -> ControlFlow<TryType, Unit> where V : Try<V, Boolean, R>, R : Residual<I?, TryType>, TryType : Try<TryType, O, Any> =
        { x ->
            run {
                val matchVal = f1(x).branch()
                when {
                    matchVal is ControlFlow.Continue<*, *> && matchVal.cfContinueValue() == false -> {
                        val cfContinueValueVal = matchVal.cfContinueValue()
                        ControlFlow.Continue(Unit)
                    }
                    matchVal is ControlFlow.Continue<*, *> && matchVal.cfContinueValue() == true -> {
                        val cfContinueValueVal1 = matchVal.cfContinueValue()
                        ControlFlow.Break(Try.fromOutput(x))
                    }
                    else -> {
                        val r = matchVal.cfBreakValue()
                        ControlFlow.Break(FromResidual.fromResidual(r))
                    }
                }
            }
        }
    return when (val matchVal = this.tryFold(Unit, check(f))) {
        is ControlFlow.Break<*, *> -> {
            val x = matchVal.cfBreakValue()
            x
        }
        is ControlFlow.Continue<*, *> -> {
            val cfContinueValueVal = matchVal.cfContinueValue()
            Try.fromOutput(null)
        }
    }
}

/**
 * Searches for an element in an iterator, returning its index.
 *
 * `position()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, and if one of them
 * returns `true`, then `position()` returns [Some]. If all of
 * them return `false`, it returns [None].
 *
 * `position()` is short-circuiting; in other words, it will stop
 * processing as soon as it finds a `true`.
 *
 * # Overflow Behavior
 *
 * The method does no guarding against overflows, so if there are more
 * than [usize.Max] non-matching elements, it either produces the wrong
 * result or panics. If overflow checks are enabled, a panic is
 * guaranteed.
 *
 * # Panics
 *
 * This function might panic if the iterator has more than `Int.MAX`
 * non-matching elements.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().indexOfFirst({ x -> x == 2 }).takeIf { it >= 0 } == 1)
 * check(a.intoIter().indexOfFirst({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3, 4)
 * var iter = a.intoIter()
 * check(iter.indexOfFirst({ x -> x >= 2 }).takeIf { it >= 0 } == 1)
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == 3)
 * // The returned index depends on iterator state
 * check(iter.indexOfFirst({ x -> x == 4 }).takeIf { it >= 0 } == 0)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.position(predicate: (A) -> Boolean): Int? {
    fun <T> check(predicate1: (T) -> Boolean, acc: RustMutableReference<Int>): (Unit, T) -> ControlFlow<Int, Unit> {
        val acc1 = acc
        return { x ->
            if (predicate1(x)) {
                ControlFlow.Break((acc1).read())
            } else {
                (acc1).let { targetPlace ->
                    var currentValue = targetPlace.read()
                    currentValue += (1)
                    targetPlace.write(currentValue)
                }
                ControlFlow.Continue(Unit)
            }
        }
    }
    val localStorageL3167C8 = AddressableLocal(0, PrimitiveLayouts.I32)
    return this.tryFold(Unit, check(predicate, RustMutableReference(localStorageL3167C8.asMutPtr(), localStorageL3167C8.layout))).breakValue()
}

/**
 * Searches for an element in an iterator from the right, returning its
 * index.
 *
 * `rposition()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, starting from the end,
 * and if one of them returns `true`, then `rposition()` returns
 * [Some]. If all of them return `false`, it returns [None].
 *
 * `rposition()` is short-circuiting; in other words, it will stop
 * processing as soon as it finds a `true`.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().indexOfLast({ x -> x == 3 }).takeIf { it >= 0 } == 2)
 * check(a.intoIter().indexOfLast({ x -> x == 5 }).takeIf { it >= 0 } == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(-1, 2, 3, 4)
 * var iter = a.intoIter()
 * check(iter.indexOfLast({ x -> x >= 2 }).takeIf { it >= 0 } == 3)
 * // we can still use `iter`, as there are more elements.
 * check(iter.next() == -1)
 * check(iter.nextBack() == 3)
 * ```
 */
public fun <Item, A : Step<A>> RangeInclusive<A>.rposition(predicate: (A) -> Boolean): Int? {
    fun <T> check(predicate1: (T) -> Boolean): (Int, T) -> ControlFlow<Int, Int> =
        { i, x ->
            val i1 = i - 1
            if (predicate1(x)) {
                ControlFlow.Break(i1)
            } else {
                ControlFlow.Continue(i1)
            }
        }
    val n = this.len()
    return this.tryRfold(n, check(predicate)).breakValue()
}

/**
 * Returns the element that gives the maximum value from the
 * specified function.
 *
 * If several elements are equally maximum, the last element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).maxByKey({ x -> x.abs() }).unwrap() == -10)
 * ```
 */
public fun <A : Step<A>, B> RangeInclusive<A>.maxByKey(f: (A) -> B): A? {
    fun <T, B> key(f1: (T) -> B): (T) -> KeyAndValue<B, T> = { value -> KeyAndValue(key = f1(value), value = value) }
    val structVal = (this.map(key(f)).max() ?: return null)
    val value = structVal.value
    return value
}

/**
 * Returns the element that gives the maximum value with respect to the
 * specified comparison function.
 *
 * If several elements are equally maximum, the last element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).maxBy({ x, y -> x.cmp(y) }).unwrap() == 5)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.maxBy(compare: (A, A) -> Ordering): A? {
    fun <T> fold(compare1: (T, T) -> Ordering): (T, T) -> T = { x, y -> maxBy(x, y, compare1) }
    return this.reduce(fold(compare))
}

/**
 * Returns the element that gives the minimum value from the
 * specified function.
 *
 * If several elements are equally minimum, the first element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).minByKey({ x -> x.abs() }).unwrap() == 0)
 * ```
 */
public fun <A : Step<A>, B> RangeInclusive<A>.minByKey(f: (A) -> B): A? {
    fun <T, B> key(f1: (T) -> B): (T) -> KeyAndValue<B, T> = { value -> KeyAndValue(key = f1(value), value = value) }
    val structVal = (this.map(key(f)).min() ?: return null)
    val value = structVal.value
    return value
}

/**
 * Returns the element that gives the minimum value with respect to the
 * specified comparison function.
 *
 * If several elements are equally minimum, the first element is
 * returned. If the iterator is empty, [None] is returned.
 *
 * # Examples
 *
 * ```kotlin
 * val a = intArrayOf(-3, 0, 1, 5, -10)
 * check(ArrayDeque((a).toList()).minBy({ x, y -> x.cmp(y) }).unwrap() == -10)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.minBy(compare: (A, A) -> Ordering): A? {
    fun <T> fold(compare1: (T, T) -> Ordering): (T, T) -> T = { x, y -> minBy(x, y, compare1) }
    return this.reduce(fold(compare))
}

/**
 * Reverses an iterator's direction.
 *
 * Usually, iterators iterate from left to right. After using `rev()`,
 * an iterator will instead iterate from right to left.
 *
 * This is only possible if the iterator has an end, so `rev()` only
 * works on [DoubleEndedIterator]s.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().rev()
 * check(iter.next() == 3)
 * check(iter.next() == 2)
 * check(iter.next() == 1)
 * check(iter.next() == null)
 * ```
 */
public fun <Item, A : Step<A>> RangeInclusive<A>.rev(): Rev<RangeInclusive<A>> = Rev.new(this)

/**
 * Converts an iterator of pairs into a pair of containers.
 *
 * `unzip()` consumes an entire iterator of pairs, producing two
 * collections: one from the left elements of the pairs, and one
 * from the right elements.
 *
 * This function is, in some sense, the opposite of [zip].
 *
 * [zip]: Iterator.zip
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(Pair(1, 2), Pair(3, 4), Pair(5, 6))
 * val (left: Vec, right: Vec) = ArrayDeque(a).unzip()
 * check(left == listOf(1, 3, 5))
 * check(right == listOf(2, 4, 6))
 * // you can also unzip multiple nested tuples at once
 * val a1 = listOf(Pair(1, Pair(2, 3)), Pair(4, Pair(5, 6)))
 * val (x, y, z) = ArrayDeque(a1).unzip()
 * check(x == listOf(1, 4))
 * check(y == listOf(2, 5))
 * check(z == listOf(3, 6))
 * ```
 */
public fun <A : Step<A>, B, FromA, FromB> RangeInclusive<A>.unzip(defaultFromAFn: () -> FromA, defaultFromBFn: () -> FromB): Pair<FromA, FromB> {
    val unzipped: Pair<FromA, FromB> = Default.default()
    unzipped.extend(this)
    return unzipped
}

/**
 * Creates an iterator which copies all of its elements.
 *
 * This is useful when you have an iterator over `T`, but you need an
 * iterator over `T`.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val vCopied = a.iter().copied().collect()
 * // copied is the same as .map(|&x| x)
 * val vMap = a.iter().collect()
 * check(vCopied == listOf(1, 2, 3))
 * check(vMap == listOf(1, 2, 3))
 * ```
 */
public fun <A : Step<A>, T> RangeInclusive<A>.copied(): Copied<RangeInclusive<A>> = Copied.new(this)

/**
 * Creates an iterator which [clone]s all of its elements.
 *
 * This is useful when you have an iterator over `T`, but you need an
 * iterator over `T`.
 *
 * There is no guarantee whatsoever about the `clone` method actually
 * being called *or* optimized away. So code should not depend on
 * either.
 *
 * [clone]: Clone.clone
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val vCloned = a.iter().cloned().collect()
 * // cloned is the same as .map(|&x| x), for integers
 * val vMap = a.iter().collect()
 * check(vCloned == listOf(1, 2, 3))
 * check(vMap == listOf(1, 2, 3))
 * ```
 *
 * To get the best performance, try to clone late:
 *
 * ```kotlin
 * val a = listOf(mutableListOf(0u.toUByte(), 1, 2), mutableListOf(3, 4), mutableListOf(23))
 * // don't do this:
 * val slower = a.iter().cloned().filter({ s -> s.len() == 1 }).collect()
 * check(listOf(mutableListOf(23)) == slower)
 * // instead call `cloned` late
 * val faster = a.iter().filter({ s -> s.len() == 1 }).cloned().collect()
 * check(listOf(mutableListOf(23)) == faster)
 * ```
 */
public fun <A : Step<A>, T> RangeInclusive<A>.cloned(): Cloned<RangeInclusive<A>> = Cloned.new(this)

/**
 * Repeats an iterator endlessly.
 *
 * Instead of stopping at [None], the iterator will instead start again,
 * from the beginning. After iterating again, it will start at the
 * beginning again. And again. And again. Forever. Note that in case the
 * original iterator is empty, the resulting iterator will also be empty.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter().cycle()
 * while (true) {
 *     check(iter.next() == 1)
 *     check(iter.next() == 2)
 *     check(iter.next() == 3)
 * }
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.cycle(): Cycle<RangeInclusive<A>> = Cycle.new(this)

/**
 * Returns an iterator over `N` elements of the iterator at a time.
 *
 * The chunks do not overlap. If `N` does not divide the length of the
 * iterator, then the last up to `N - 1` elements will be omitted and can be
 * retrieved from the [`intoRemainder`][ArrayChunks.intoRemainder]
 * function of the iterator.
 *
 * # Panics
 *
 * Panics if `N` is zero.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterArrayChunks)
 * public fun doctestEntry() {
 *     var iter = "lorem".chars().arrayChunks()
 *     check(iter.next() == listOf('l', 'o'))
 *     check(iter.next() == listOf('r', 'e'))
 *     check(iter.next() == null)
 *     check(iter.intoRemainder().asSlice() == listOf('m'))
 * }
 * ```
 *
 * ```kotlin
 * @feature(iterArrayChunks)
 * public fun doctestEntry() {
 *     val data = listOf(1, 1, 2, -2, 6, 0, 3, 1)
 *     // ^-----^  ^------^
 *     for ((x, y, z) in data.iter().arrayChunks()) {
 *         check(x + y + z == 4)
 *     }
 * }
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.arrayChunks(n: Int = 0): ArrayChunks<RangeInclusive<A>> = ArrayChunks.new(this, n)

/**
 * Sums the elements of an iterator.
 *
 * Takes each element, adds them together, and returns the result.
 *
 * An empty iterator returns the *additive identity* ("zero") of the type,
 * which is `0` for integers and `- 0.0` for floats.
 *
 * `sum()` can be used to sum any type implementing [`Sum`][core.iter.Sum],
 * including [`Option`][Option.sum] and [`Result`][Result.sum].
 *
 * # Panics
 *
 * When calling `sum()` and a primitive integer type is being returned, this
 * method will panic if the computation overflows and overflow checks are
 * enabled.
 *
 * # Examples
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * val sum: Int = a.iter().sum()
 * check(sum == 6)
 * val b: List<Float> = mutableListOf()
 * val sum1: Float = b.sum()
 * check(sum1 == -0.0f)
 * ```
 */
public fun <A : Step<A>, S> RangeInclusive<A>.sum(): S where S : Sum<A, S> = Sum.sum(this)

/**
 * Iterates over the entire iterator, multiplying all the elements.
 *
 * An empty iterator returns the one value of the type.
 *
 * `product()` can be used to multiply any type implementing [`Product`][core.iter.Product],
 * including [`Option`][Option.product] and [`Result`][Result.product].
 *
 * # Panics
 *
 * When calling `product()` and a primitive integer type is being returned,
 * method will panic if the computation overflows and overflow checks are
 * enabled.
 *
 * # Examples
 *
 * ```kotlin
 * fun factorial(n: UInt): UInt {
 *     return (1u..n).product()
 * }
 * check(factorial(0u) == 1u)
 * check(factorial(1u) == 1u)
 * check(factorial(5u) == 120u)
 * ```
 */
public fun <A : Step<A>, P> RangeInclusive<A>.product(): P where P : Product<A, P> = Product.product(this)

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the elements of this [Iterator] with those
 * of another.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * check(listOf(1).iter().cmp(listOf(1).iter()) == Ordering.Equal)
 * check(listOf(1).iter().cmp(listOf(1, 2).iter()) == Ordering.Less)
 * check(listOf(1, 2).iter().cmp(listOf(1).iter()) == Ordering.Greater)
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.cmp(other: I): Ordering where I : Iterable<A> =
    this.cmpBy(other, { x, y ->
        kmCompareValues(x, y).let { cmpSign ->
            when {
                cmpSign < 0 -> Ordering.Less
                cmpSign > 0 -> Ordering.Greater
                else -> Ordering.Equal
            }
        }
    })

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the elements of this [Iterator] with those
 * of another with respect to the specified comparison function.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * @feature(iterOrderBy)
 * public fun doctestEntry() {
 *     val xs = listOf(1, 2, 3, 4)
 *     val ys = listOf(1, 4, 9, 16)
 *     check(xs.intoIter().cmpBy(ys, { x, y -> x.cmp(y) }) == Ordering.Less)
 *     check(xs.intoIter().cmpBy(ys, { x, y -> (x * x).cmp(y) }) == Ordering.Equal)
 *     check(xs.intoIter().cmpBy(ys, { x, y -> (2 * x).cmp(y) }) == Ordering.Greater)
 * }
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.cmpBy(other: I, cmp: (A, I.Item) -> Ordering): Ordering {
    fun <X, Y> compare(cmp1: (A, I.Item) -> Ordering): (X, Y) -> ControlFlow<Ordering, Unit> =
        { x, y ->
            when (val matchVal = cmp1(x, y)) {
                Ordering.Equal -> ControlFlow.Continue(Unit)
                else -> {
                    val nonEq = matchVal
                    ControlFlow.Break(nonEq)
                }
            }
        }
    return when (val matchVal = iterCompare(this, other.iterator(), compare(cmp))) {
        is ControlFlow.Continue<*, *> -> {
            val ord = matchVal.cfContinueValue()
            ord
        }
        is ControlFlow.Break<*, *> -> {
            val ord1 = matchVal.cfBreakValue()
            ord1
        }
    }
}

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the [PartialOrd] elements of
 * this [Iterator] with those of another. The comparison works like short-circuit
 * evaluation, returning a result without comparing the remaining elements.
 * As soon as an order can be determined, the evaluation stops and a result is returned.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * check(listOf(1.0).iter().partialCmp(listOf(1.0).iter()) == Ordering.Equal)
 * check(listOf(1.0).iter().partialCmp(listOf(1.0, 2.0).iter()) == Ordering.Less)
 * check(listOf(1.0, 2.0).iter().partialCmp(listOf(1.0).iter()) == Ordering.Greater)
 * ```
 *
 * For floating-point numbers, NaN does not have a total order and will result
 * in `None` when compared:
 *
 * ```kotlin
 * check(doubleArrayOf(Double.NaN).iter().partialCmp(listOf(1.0).iter()) == null)
 * ```
 *
 * The results are determined by the order of evaluation.
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * check(doubleArrayOf(1.0, Double.NaN).iter().partialCmp(doubleArrayOf(2.0, Double.NaN).iter()) == Ordering.Less)
 * check(doubleArrayOf(2.0, Double.NaN).iter().partialCmp(doubleArrayOf(1.0, Double.NaN).iter()) == Ordering.Greater)
 * check(doubleArrayOf(Double.NaN, 1.0).iter().partialCmp(doubleArrayOf(Double.NaN, 2.0).iter()) == null)
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.partialCmp(other: I): Ordering? =
    this.partialCmpBy(other, { x, y ->
        kmPartialCompareValues(x, y)?.let { cmpSign ->
            when {
                cmpSign < 0 -> Ordering.Less
                cmpSign > 0 -> Ordering.Greater
                else -> Ordering.Equal
            }
        }
    })

/**
 * [Lexicographically](Ord#lexicographical-comparison) compares the elements of this [Iterator] with those
 * of another with respect to the specified comparison function.
 *
 * # Examples
 *
 * ```kotlin
 * import std.cmp.Ordering
 *
 * @feature(iterOrderBy)
 * public fun doctestEntry() {
 *     val xs = listOf(1.0, 2.0, 3.0, 4.0)
 *     val ys = listOf(1.0, 4.0, 9.0, 16.0)
 *     check(xs.iter().partialCmpBy(ys, { x, y -> x.partialCmp(y) }) == Ordering.Less)
 *     check(xs.iter().partialCmpBy(ys, { x, y -> (x * x).partialCmp(y) }) == Ordering.Equal)
 *     check(xs.iter().partialCmpBy(ys, { x, y -> (2.0 * x).partialCmp(y) }) == Ordering.Greater)
 * }
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.partialCmpBy(other: I, partialCmp: (A, I.Item) -> Ordering?): Ordering? {
    fun <X, Y> compare(partialCmp1: (A, I.Item) -> Ordering?): (X, Y) -> ControlFlow<Ordering?, Unit> =
        { x, y ->
            when (val matchVal = partialCmp1(x, y)) {
                Ordering.Equal -> ControlFlow.Continue(Unit)
                else -> {
                    val nonEq = matchVal
                    ControlFlow.Break(nonEq)
                }
            }
        }
    return when (val matchVal = iterCompare(this, other.iterator(), compare(partialCmp))) {
        is ControlFlow.Continue<*, *> -> {
            val ord = matchVal.cfContinueValue()
            ord
        }
        is ControlFlow.Break<*, *> -> {
            val ord1 = matchVal.cfBreakValue()
            ord1
        }
    }
}

/**
 * Determines if the elements of this [Iterator] are equal to those of
 * another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().eq(listOf(1).iter()) == true)
 * check(listOf(1).iter().eq(listOf(1, 2).iter()) == false)
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.eq(other: I): Boolean = this.eqBy(other, { x, y -> x == y })

/**
 * Determines if the elements of this [Iterator] are equal to those of
 * another with respect to the specified equality function.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(iterOrderBy)
 * public fun doctestEntry() {
 *     val xs = listOf(1, 2, 3, 4)
 *     val ys = listOf(1, 4, 9, 16)
 *     check(xs.iter().eqBy(ys, { x, y -> x * x == y }))
 * }
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.eqBy(other: I, eq: (A, I.Item) -> Boolean): Boolean {
    fun <X, Y> compare(eq1: (A, I.Item) -> Boolean): (X, Y) -> ControlFlow<Unit, Unit> =
        { x, y ->
            if (eq1(x, y)) {
                ControlFlow.Continue(Unit)
            } else {
                ControlFlow.Break(Unit)
            }
        }
    return this.specIterEq(other.iterator(), compare(eq))
}

/**
 * Determines if the elements of this [Iterator] are not equal to those of
 * another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().ne(listOf(1).iter()) == false)
 * check(listOf(1).iter().ne(listOf(1, 2).iter()) == true)
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.ne(other: I): Boolean = !this.eq(other)

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * less than those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().lt(listOf(1).iter()) == false)
 * check(listOf(1).iter().lt(listOf(1, 2).iter()) == true)
 * check(listOf(1, 2).iter().lt(listOf(1).iter()) == false)
 * check(listOf(1, 2).iter().lt(listOf(1, 2).iter()) == false)
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.lt(other: I): Boolean = this.partialCmp(other) == Ordering.Less

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * less or equal to those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().le(listOf(1).iter()) == true)
 * check(listOf(1).iter().le(listOf(1, 2).iter()) == true)
 * check(listOf(1, 2).iter().le(listOf(1).iter()) == false)
 * check(listOf(1, 2).iter().le(listOf(1, 2).iter()) == true)
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.le(other: I): Boolean =
    when (val matchVal = this.partialCmp(other)) {
        Ordering.Less, Ordering.Equal -> true
        else -> false
    }

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * greater than those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().gt(listOf(1).iter()) == false)
 * check(listOf(1).iter().gt(listOf(1, 2).iter()) == false)
 * check(listOf(1, 2).iter().gt(listOf(1).iter()) == true)
 * check(listOf(1, 2).iter().gt(listOf(1, 2).iter()) == false)
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.gt(other: I): Boolean = this.partialCmp(other) == Ordering.Greater

/**
 * Determines if the elements of this [Iterator] are [lexicographically](Ord#lexicographical-comparison)
 * greater than or equal to those of another.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1).iter().ge(listOf(1).iter()) == true)
 * check(listOf(1).iter().ge(listOf(1, 2).iter()) == false)
 * check(listOf(1, 2).iter().ge(listOf(1).iter()) == true)
 * check(listOf(1, 2).iter().ge(listOf(1, 2).iter()) == true)
 * ```
 */
public fun <A : Step<A>, I> RangeInclusive<A>.ge(other: I): Boolean =
    when (val matchVal = this.partialCmp(other)) {
        Ordering.Greater, Ordering.Equal -> true
        else -> false
    }

/**
 * Checks if the elements of this iterator are sorted using the given comparator function.
 *
 * Instead of using `PartialOrd.partialCmp`, this function uses the given `compare`
 * function to determine whether two elements are to be considered in sorted order.
 *
 * # Examples
 *
 * ```kotlin
 * check(listOf(1, 2, 2, 9).iter().isSortedBy({ a, b -> a <= b }))
 * check(!listOf(1, 2, 2, 9).iter().isSortedBy({ a, b -> a < b }))
 * check(listOf(0).iter().isSortedBy({ a, b -> true }))
 * check(listOf(0).iter().isSortedBy({ a, b -> false }))
 * check(empty<Int>().isSortedBy({ a, b -> false }))
 * check(empty<Int>().isSortedBy({ a, b -> true }))
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.isSortedBy(compare: (A, A) -> Boolean): Boolean {
    fun <T> check(last: T, compare1: (T, T) -> Boolean): (T) -> Boolean {
        var last1 = last
        return closure4@{ curr ->
            if (!compare1(last1, curr)) {
                return@closure4 false
            }
            last1 = curr
            true
        }
    }
    var last =
        when (val matchVal = this.next()) {
            null -> {
                return true
            }
            else -> {
                val e = matchVal
                e
            }
        }
    return this.all(check(last, compare))
}

/**
 * Checks if the elements of this iterator are sorted using the given key extraction
 * function.
 *
 * Instead of comparing the iterator's elements directly, this function compares the keys of
 * the elements, as determined by `f`. Apart from that, it's equivalent to [isSorted]; see
 * its documentation for more information.
 *
 * [isSorted]: Iterator.isSorted
 *
 * # Examples
 *
 * ```kotlin
 * check(ArrayDeque(listOf("c", "bb", "aaa")).isSortedByKey({ s -> s.len() }))
 * check(!intArrayOf(-2, -1, 0, 3).iter().isSortedByKey({ n -> n.abs() }))
 * ```
 */
public fun <A : Step<A>, K> RangeInclusive<A>.isSortedByKey(f: (A) -> K): Boolean = this.map(f).isSorted()

/**
 * See [TrustedRandomAccess][TrustedRandomAccess]
 */
public fun <A : Step<A>> RangeInclusive<A>.iteratorGetUnchecked(idx: Int): A {
    error("unreachable")
}

public fun <A : Step<A>> RangeInclusive<A>.nextBack(): A? {
    if (this.isEmpty()) {
        return null
    }
    val (n, o) = Step.backwardOverflowing(this.end.clone(), 1)
    this.exhausted = o
    return replace(this.end, n)
}

public fun <A : Step<A>> RangeInclusive<A>.nthBack(n: Int): A? {
    if (this.isEmpty()) {
        return null
    }
    val (minusN, on) = Step.backwardOverflowing(this.end.clone(), n)
    val (minus1, o1) = Step.backwardOverflowing(minusN.clone(), 1)
    this.end = minus1
    this.exhausted = on or o1
    return if (!on && minusN >= this.start) {
        minusN
    } else {
        null
    }
}

public fun <Residual, A : Step<A>, B, R> RangeInclusive<A>.tryRfold(init: B, f: (B, Item) -> R): R where R : Try<R, B, Residual>, Residual : Residual<Output, Any?> = this.specTryRfold(init, f)

public fun <A : Step<A>, Aaa> RangeInclusive<A>.rfold(init: Aaa, fold: (Aaa, Item) -> Aaa): Aaa = this.tryRfold(init, NeverShortCircuit.wrapMut2(fold)).first

/**
 * Advances from the back of the iterator and returns an array containing the next
 * `N` values in sequence.
 *
 * If there are not enough elements to fill the array then `Err` is returned
 * containing an iterator over the remaining elements.
 *
 * Note: This is not equivalent to doing `iter.rev().nextChunk()` as this method
 * takes elements from the back of the iterator and preserves the order that the
 * elements were seen in the original iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     var iter = "lorem".chars()
 *     check(iter.nextChunkBack().unwrap() == listOf('e', 'm'))
 *     // N is inferred as 2
 *     check(iter.nextChunkBack().unwrap() == listOf('l', 'o', 'r'))
 *     // N is inferred as 3
 *     check(iter.nextChunkBack(4).unwrapErr().asSlice() == listOf())
 *     // N is explicitly 4
 * }
 * ```
 *
 * Split a string and get the last three items in sequence.
 *
 * ```kotlin
 * @feature(iterNextChunk)
 * public fun doctestEntry() {
 *     val quote = "not all those who wander are lost"
 *     val (first, second, third) = quote.splitWhitespace().nextChunkBack().unwrap()
 *     check(first == "wander")
 *     check(second == "are")
 *     check(third == "lost")
 * }
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.nextChunkBack(n: Int = 0): Result<List<Item>, IntoIter<Item>> = iterNextChunkBack(this, n)

/**
 * Advances the iterator from the back by `n` elements.
 *
 * `advanceBackBy` is the reverse version of [advanceBy]. This method will
 * eagerly skip `n` elements starting from the back by calling [nextBack] up
 * to `n` times until [None] is encountered.
 *
 * `advanceBackBy(n)` will return `Ok(())` if the iterator successfully advances by
 * `n` elements, or a `Err(NonZero<Int>)` with value `k` if [None] is encountered, where `k`
 * is remaining number of steps that could not be advanced because the iterator ran out.
 * If `self` is empty and `n` is non-zero, then this returns `Err(n)`.
 * Otherwise, `k` is always less than `n`.
 *
 * Calling `advanceBackBy(0)` can do meaningful work, for example [Flatten] can advance its
 * outer iterator until it finds an inner iterator that is not empty, which then often
 * allows it to return a more accurate `sizeHint()` than in its initial state.
 *
 * [advanceBy]: Iterator.advanceBy
 * [nextBack]: DoubleEndedIterator.nextBack
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import std.num.NonZero
 *
 * @feature(iterAdvanceBy)
 * public fun doctestEntry() {
 *     val a = listOf(3, 4, 5, 6)
 *     var iter = a.iter()
 *     check(iter.advanceBackBy(2) == Unit)
 *     check(iter.nextBack() == 4)
 *     check(iter.advanceBackBy(0) == Unit)
 *     check(iter.advanceBackBy(100) == Result.failure(NonZero.new(99).unwrap()))
 *     // only `3` was skipped
 * }
 * ```
 *
 * [Ok]: Ok
 * [Err]: Err
 */
public fun <A : Step<A>> RangeInclusive<A>.advanceBackBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
    /**
     * Helper trait to specialize `advanceBackBy` via `tryRfold` for `Sized` iterators.
     */
    interface SpecAdvanceBackBy {
        public fun specAdvanceBackBy(n1: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>>
    }
    fun <Item, I : Iterator<Item>> I.specAdvanceBackBy(n1: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
        for (i in 0 until n1) {
            if (this.nextBack() == null) {
                return Result.Err<Unit, NonZero<Int, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Int>(n1 - i))
            }
        }
        return Result.Ok<Unit, NonZero<Int, NonZeroUsizeInner>>(Unit)
    }
    return this.specAdvanceBackBy(n)
}

/**
 * Searches for an element of an iterator from the back that satisfies a predicate.
 *
 * `rfind()` takes a closure that returns `true` or `false`. It applies
 * this closure to each element of the iterator, starting at the end, and if any
 * of them return `true`, then `rfind()` returns [Some]. If they all return
 * `false`, it returns [None].
 *
 * `rfind()` is short-circuiting; in other words, it will stop processing
 * as soon as the closure returns `true`.
 *
 * Because `rfind()` takes a reference, and many iterators iterate over
 * references, this leads to a possibly confusing situation where the
 * argument is a double reference. You can see this effect in the
 * examples below, with `&& x`.
 *
 * [Some]: Some
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().rfind({ x -> x == 2 }) == 2)
 * check(a.intoIter().rfind({ x -> x == 5 }) == null)
 * ```
 *
 * Iterating over references:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // `iter()` yields references i.e. `Int` and `rfind()` takes a
 * // reference to each element.
 * check(a.iter().rfind({ x -> x == 2 }) == 2)
 * check(a.iter().rfind({ x -> x == 5 }) == null)
 * ```
 *
 * Stopping at the first `true`:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.iter()
 * check(iter.rfind({ x -> x == 2 }) == 2)
 * // we can still use `iter`, as there are more elements.
 * check(iter.nextBack() == 1)
 * ```
 */
public fun <A : Step<A>> RangeInclusive<A>.rfind(predicate: (Item) -> Boolean): Item? {
    fun <T> check(predicate1: (T) -> Boolean): (Unit, T) -> ControlFlow<T, Unit> =
        { x ->
            if (predicate1(x)) {
                ControlFlow.Break(x)
            } else {
                ControlFlow.Continue(Unit)
            }
        }
    return this.tryRfold(Unit, check(predicate)).breakValue()
}

// Safety: See above implementation for `ops.Range<A>`
