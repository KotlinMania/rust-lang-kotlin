// port-lint: source range/iter.rs
package io.github.kotlinmania.rustlang.core.range.iter

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.iter.range.Step
import io.github.kotlinmania.rustlang.core.iter.range.advanceBackBy
import io.github.kotlinmania.rustlang.core.iter.range.advanceBy
import io.github.kotlinmania.rustlang.core.iter.range.count
import io.github.kotlinmania.rustlang.core.iter.range.last
import io.github.kotlinmania.rustlang.core.iter.range.max
import io.github.kotlinmania.rustlang.core.iter.range.min
import io.github.kotlinmania.rustlang.core.iter.range.next
import io.github.kotlinmania.rustlang.core.iter.range.nextBack
import io.github.kotlinmania.rustlang.core.iter.range.nth
import io.github.kotlinmania.rustlang.core.iter.range.nthBack
import io.github.kotlinmania.rustlang.core.iter.range.sizeHint
import io.github.kotlinmania.rustlang.core.mem.replace
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.range.RangeFrom
import io.github.kotlinmania.rustlang.core.range.RangeInclusive
import io.github.kotlinmania.rustlang.core.range.fromRangeInclusiveT
import io.github.kotlinmania.rustlang.core.range.fromRangeT
import io.github.kotlinmania.rustlang.core.result.Result

// Safety: This macro must only be used on types that are `Copy` and result in ranges
// which have an exact `sizeHint()` where the upper bound must not be `None`.

/**
 * By-value [Range] iterator.
 */
public open class RangeIter<A>(
    public var value: Range<A>,
) {
    public var field0: Range<A>
        get() = value
        set(v) {
            value = v
        }

    public open fun clone(): RangeIter<A> = RangeIter(value)

    /**
     * Returns the remainder of the range being iterated over.
     *
     * # Examples
     *
     * ```kotlin
     * @feature(newRangeRemainder)
     * public fun doctestEntry() {
     *     val range = Range.from(3 until 11)
     *     var iter = range.intoIter()
     *     check(iter.clone().remainder() == range)
     *     iter.next()
     *     check(iter.clone().remainder() == Range.from(4 until 11))
     *     iter.byRef().forEach(drop)
     *     check(iter.remainder().isEmpty())
     * }
     * ```
     */
    public open fun remainder(): io.github.kotlinmania.rustlang.core.range.Range<A> =
        io.github.kotlinmania.rustlang.core.range
            .Range(start = this.value.start, end = this.value.end)

    public companion object
}

public val RangeIter.Companion.MAY_HAVE_SIDE_EFFECT: Boolean get() = false

public fun <A : Step<A>> RangeIter<A>.next(): A? = this.value.next()

public fun <A : Step<A>> RangeIter<A>.sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

public fun <A : Step<A>> RangeIter<A>.count(): Usize = this.value.count()

public fun <A : Step<A>> RangeIter<A>.nth(n: Usize): A? = this.value.nth(n)

public fun <A : Step<A>> RangeIter<A>.last(): A? = this.value.last()

public fun <A : Step<A>> RangeIter<A>.min(): A? = this.value.min()

public fun <A : Step<A>> RangeIter<A>.max(): A? = this.value.max()

public fun <A : Step<A>> RangeIter<A>.isSorted(): Boolean = true

public fun <A : Step<A>> RangeIter<A>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = this.value.advanceBy(n)

public fun <A : Step<A>> RangeIter<A>.iteratorGetUnchecked(idx: Usize): A {
    // SAFETY: The TrustedRandomAccess contract requires that callers only pass an index
    // that is in bounds.
    // Additionally Self: TrustedRandomAccess is only implemented for Copy types
    // which means even repeated reads of the same index would be safe.
    return this.value.start
        .clone()
        .let { traitRecv0 -> traitRecv0.forwardUnchecked(traitRecv0, idx) }
}

public fun <A : Step<A>> RangeIter<A>.nextBack(): A? = this.value.nextBack()

public fun <A : Step<A>> RangeIter<A>.nthBack(n: Usize): A? = this.value.nthBack(n)

public fun <A : Step<A>> RangeIter<A>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = this.value.advanceBackBy(n)

public fun <A : Step<A>> io.github.kotlinmania.rustlang.core.range.Range<A>.intoIter(): RangeIter<A> = RangeIter(fromRangeT(this))

/**
 * By-value [RangeInclusive] iterator.
 */
public open class RangeInclusiveIter<A>(
    public var value: io.github.kotlinmania.rustlang.core.ops.range.RangeInclusive<A>,
) {
    public var field0: io.github.kotlinmania.rustlang.core.ops.range.RangeInclusive<A>
        get() = value
        set(v) {
            value = v
        }

    public open fun clone(): RangeInclusiveIter<A> = RangeInclusiveIter(value)

    public companion object
}

/**
 * Returns the remainder of the range being iterated over.
 *
 * If the iterator is exhausted or empty, returns `None`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(newRangeRemainder)
 * public fun doctestEntry() {
 *     val range = RangeInclusive.from(3..11)
 *     var iter = range.intoIter()
 *     check(iter.clone().remainder().unwrap() == range)
 *     iter.next()
 *     check(iter.clone().remainder().unwrap() == RangeInclusive.from(4..11))
 *     iter.byRef().forEach(drop)
 *     check(iter.remainder() == null)
 * }
 * ```
 */
public fun <A : Step<A>> RangeInclusiveIter<A>.remainder(): RangeInclusive<A>? {
    if (this.value.isEmpty()) {
        return null
    }
    return RangeInclusive(start = this.value.start, last = this.value.end)
}

public fun <A : Step<A>> RangeInclusiveIter<A>.next(): A? = this.value.next()

public fun <A : Step<A>> RangeInclusiveIter<A>.sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

public fun <A : Step<A>> RangeInclusiveIter<A>.count(): Usize = this.value.count()

public fun <A : Step<A>> RangeInclusiveIter<A>.nth(n: Usize): A? = this.value.nth(n)

public fun <A : Step<A>> RangeInclusiveIter<A>.last(): A? = this.value.last()

public fun <A : Step<A>> RangeInclusiveIter<A>.min(): A? = this.value.min()

public fun <A : Step<A>> RangeInclusiveIter<A>.max(): A? = this.value.max()

public fun <A : Step<A>> RangeInclusiveIter<A>.isSorted(): Boolean = true

public fun <A : Step<A>> RangeInclusiveIter<A>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = this.value.advanceBy(n)

public fun <A : Step<A>> RangeInclusiveIter<A>.nextBack(): A? = this.value.nextBack()

public fun <A : Step<A>> RangeInclusiveIter<A>.nthBack(n: Usize): A? = this.value.nthBack(n)

public fun <A : Step<A>> RangeInclusiveIter<A>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = this.value.advanceBackBy(n)

public fun <A : Step<A>> RangeInclusive<A>.intoIter(): RangeInclusiveIter<A> = RangeInclusiveIter(fromRangeInclusiveT(this))

/**
 * By-value [RangeFrom] iterator.
 */
public open class RangeFromIter<A>(
    public var start: A,
    /**
     * Whether the maximum value of the iterator has yielded.
     * Only used when overflow checks are enabled.
     */
    public var exhausted: Boolean,
) {
    public open fun clone(): RangeFromIter<A> = RangeFromIter(start, exhausted)

    public companion object
}

/**
 * Returns the remainder of the range being iterated over.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(newRangeRemainder)
 * public fun doctestEntry() {
 *     val range = RangeFrom.from(3 until Int.MAX_VALUE)
 *     var iter = range.intoIter()
 *     check(iter.clone().remainder() == range)
 *     iter.next()
 *     check(iter.remainder() == RangeFrom.from(4 until Int.MAX_VALUE))
 * }
 * ```
 */
public fun <A : Step<A>> RangeFromIter<A>.remainder(): RangeFrom<A> {
    // Need to handle this case even if overflow-checks are disabled,
    // because a `RangeFromIter` could be exhausted in a crate with
    // overflow-checks enabled, but then passed to a crate with them
    // disabled before this is called.
    if (this.exhausted) {
        return RangeFrom(start = this.start.forward(this.start, Usize.ONE))
    }
    return RangeFrom(start = this.start)
}

public fun <A : Step<A>> RangeFromIter<A>.next(): A? {
    if (this.exhausted) {
        // This should panic if overflow checks are enabled, since
        // `forwardChecked` returned `None` in prior iteration.
        this.start = this.start.clone().let { traitRecv1 -> traitRecv1.forward(traitRecv1, Usize.ONE) }
        // If we get here, if means this iterator was exhausted by a crate
        // with overflow-checks enabled, but now we're iterating in a crate with
        // overflow-checks disabled. Since we successfully incremented `self.start`
        // above (in many cases this will wrap around to MIN), we now unset
        // the flag so we don't repeat this process in the next iteration.
        //
        // This could also happen if `forwardChecked` returned None but
        // (for whatever reason, not applicable to any std implementors)
        // `forward` doesn't panic when overflow-checks are enabled. In that
        // case, this is also the correct behavior.
        this.exhausted = false
    }
    if (false) {
        val n =
            this.start.clone().let { traitRecv2 -> traitRecv2.forwardChecked(traitRecv2, Usize.ONE) } ?: run {
                this.exhausted = true
                return this.start.clone()
            }
        return replace(this.start, n)
    }
    val n1 = this.start.clone().let { traitRecv3 -> traitRecv3.forward(traitRecv3, Usize.ONE) }
    return replace(this.start, n1)
}

public fun <A : Step<A>> RangeFromIter<A>.sizeHint(): Pair<Usize, Usize?> = Pair(Usize.MAX, null)

public fun <A : Step<A>> RangeFromIter<A>.nth(n: Usize): A? {
    // Typically `forward` will cause an overflow-check panic here,
    // but unset the exhausted flag to handle the uncommon cases.
    // See the comments in `next` for more details.
    if (this.exhausted) {
        this.start = this.start.clone().let { traitRecv4 -> traitRecv4.forward(traitRecv4, Usize.ONE) }
        this.exhausted = false
    }
    if (false) {
        val plusN = this.start.clone().let { traitRecv5 -> traitRecv5.forward(traitRecv5, n) }
        when (val matchVal = plusN.clone().let { traitRecv6 -> traitRecv6.forwardChecked(traitRecv6, Usize.ONE) }) {
            null -> {
                this.start = plusN.clone()
                this.exhausted = true
            }
            else -> {
                val plusN1 = matchVal
                this.start = plusN1
            }
        }
        return plusN
    }
    val plusN2 = this.start.clone().let { traitRecv7 -> traitRecv7.forward(traitRecv7, n) }
    this.start = plusN2.clone().let { traitRecv8 -> traitRecv8.forward(traitRecv8, Usize.ONE) }
    return plusN2
}

public fun <A : Step<A>> RangeFrom<A>.intoIter(): RangeFromIter<A> = RangeFromIter(start = this.start, exhausted = false)
