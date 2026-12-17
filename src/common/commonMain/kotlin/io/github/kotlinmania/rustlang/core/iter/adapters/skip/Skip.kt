// port-lint: source iter/adapters/skip.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.skip

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.hint.unlikely
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.tryGetUnchecked
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.mem.drop
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingSub
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.fromTry
import io.github.kotlinmania.rustlang.core.ops.controlflow.intoTry
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuitResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.panicking.AssertKind
import io.github.kotlinmania.rustlang.core.panicking.assertFailed
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * An iterator that skips over `n` elements of `iter`.
 *
 * This `class` is created by the [skip] method on [Iterator]. See its
 * documentation for more.
 *
 * [skip]: Iterator.skip
 * [Iterator]: trait.Iterator.html
 */
public open class Skip<I>(
    public var iter: I,
    public var n: Usize,
) {
    public open fun clone(): Skip<I> = Skip(iter, n)

    public companion object {
        public fun <I> new(iter: I, n: Usize): Skip<I> = Skip(iter = iter, n = n)
    }
}

public fun <Item, I> Skip<I>.next(): Item? where I : Iterator<I, Item> =
    if (unlikely(this.n > Usize.ZERO)) {
        this.iter.nth((this.n).also { this.n = Usize.ZERO })
    } else {
        this.iter.next()
    }

public fun <Item, I> Skip<I>.nth(n: Usize): Item? where I : Iterator<I, Item> {
    return if (this.n > Usize.ZERO) {
        val skip: Usize = (this.n).also { this.n = Usize.ZERO }
        // Checked add to handle overflow case.
        val n1 =
            when (val matchVal = skip.checkedAdd(n)) {
                null -> {
                    // In case of overflow, load skip value, before loading `n`.
                    // Because the amount of elements to iterate is beyond `Usize.MAX`, this
                    // is split into two `nth` calls where the `skip` `nth` call is discarded.
                    (this.iter.nth(skip - Usize.ONE) ?: return null)
                    n
                }
                else -> {
                    val nth = matchVal
                    nth
                }
            }
        // Load nth element including skip.
        this.iter.nth(n1)
    } else {
        this.iter.nth(n)
    }
}

public fun <Item, I> Skip<I>.count(): Usize where I : Iterator<I, Item> {
    if (this.n > Usize.ZERO) {
        // nth(n) skips n+1
        if (this.iter.nth(this.n - Usize.ONE) == null) {
            return Usize.ZERO
        }
    }
    return this.iter.count()
}

public fun <Item, I> Skip<I>.last(): Item? where I : Iterator<I, Item> {
    if (this.n > Usize.ZERO) {
        // nth(n) skips n+1
        (this.iter.nth(this.n - Usize.ONE) ?: return null)
    }
    return this.iter.last()
}

public fun <Item, I> Skip<I>.sizeHint(): Pair<Usize, Usize?> where I : Iterator<I, Item> {
    val (lower, upper) = this.iter.sizeHint()
    val lower1 = lower.saturatingSub(this.n)
    val upper1 =
        when (upper) {
            null -> null
            else -> {
                val x = upper
                x.saturatingSub(this.n)
            }
        }
    return Pair(lower1, upper1)
}

public fun <Item, Residual, I, Acc, R> Skip<I>.tryFold(init: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, Item>, R : Try<R, Acc, Residual> {
    val n = this.n
    this.n = Usize.ZERO
    if (n > Usize.ZERO) {
        // nth(n) skips n+1
        if (this.iter.nth(n - Usize.ONE) == null) {
            return fromOutputRFn(init)
        }
    }
    return this.iter.tryFold(init, fold, fromOutputRFn, fromResidualRFn)
}

public fun <Item, I, Acc> Skip<I>.fold(init: Acc, fold: (Acc, Item) -> Acc): Acc where I : Iterator<I, Item> {
    if (this.n > Usize.ZERO) {
        // nth(n) skips n+1
        if (this.iter.nth(this.n - Usize.ONE) == null) {
            return init
        }
    }
    return this.iter.fold(init, fold)
}

public fun <Item, I> Skip<I>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : Iterator<I, Item> {
    var n1 = n
    if (this.n > Usize.ZERO && n1 == Usize.ZERO) {
        // If we try to process our skips now, we might witness the end of the inner iterator,
        // but there's no valid `Err(k)` that we could return. This is especially a problem for
        // unfused iterators that might end up called again by `Chain`, for example, so it's
        // better that we do nothing at all.
        return Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
    }
    val skipInner = this.n
    val skipAndAdvance = skipInner.saturatingAdd(n1)
    val remainder =
        run {
            val matchVal = this.iter.advanceBy(skipAndAdvance)
            when (matchVal) {
                is Result.Ok<*, *> -> {
                    Usize.ZERO
                }
                is Result.Err<*, *> -> {
                    val n2 = matchVal.errValue()
                    n2.get()
                }
            }
        }
    val advancedInner = skipAndAdvance - remainder
    n1 -= advancedInner.saturatingSub(skipInner)
    this.n = this.n.saturatingSub(advancedInner)
    // skipAndAdvance may have saturated
    if (unlikely(remainder == Usize.ZERO && n1 > Usize.ZERO)) {
        n1 =
            run {
                val matchVal1 = this.iter.advanceBy(n1)
                when (matchVal1) {
                    is Result.Ok<*, *> -> {
                        Usize.ZERO
                    }
                    is Result.Err<*, *> -> {
                        val n3 = matchVal1.errValue()
                        n3.get()
                    }
                }
            }
    }
    return run {
        val optRecv0 = NonZero.new<NonZeroUsizeInner, Usize>(n1)
        val optDefault0 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        if (optRecv0 != null) optRecv0.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) }) else optDefault0
    }
}

public fun <Item, I> Skip<I>.iteratorGetUnchecked(idx: Usize, mayHaveSideEffectSkipVal: Boolean = false): Item where I : Iterator<I, Item> {
    // SAFETY: the caller must uphold the contract for
    // `Iterator.__iterator_get_unchecked`.
    //
    // Dropping the skipped prefix when index 0 is passed is safe
    // since
    // * the caller passing index 0 means that the inner iterator has more items than `self.n`
    // * TRA contract requires that getUnchecked will only be called once
    // (unless elements are copyable)
    // * it does not conflict with in-place iteration since index 0 must be accessed
    // before something is written into the storage used by the prefix
    return run {
        if (mayHaveSideEffectSkipVal && idx == Usize.ZERO) {
            for (skippedIdx in Usize.ZERO until this.n) {
                drop(tryGetUnchecked(this.iter, skippedIdx))
            }
        }
        tryGetUnchecked(this.iter, idx + this.n)
    }
}

public class SkipIteratorAdapter<Item, I>(
    public val value: Skip<I>,
) : Iterator<SkipIteratorAdapter<Item, I>, Item> where I : Iterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I> Skip<I>.asIterator(): SkipIteratorAdapter<Item, I> where I : Iterator<I, Item> = SkipIteratorAdapter<Item, I>(this)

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
public fun <Item, I> Skip<I>.len(): Usize where I : ExactSizeIterator<I, Item> {
    val (lower, upper) = this.sizeHint()
    when (val matchVal = Pair(upper, lower)) {
        else -> {
            val leftVal = matchVal.first
            val rightVal = matchVal.second
            if (!(leftVal!! == rightVal)) {
                val kind = AssertKind.Eq
                assertFailed(kind, leftVal, rightVal, null)
            }
        }
    }
    return lower
}

public fun <Item, I> Skip<I>.nextBack(): Item? where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> =
    if (this.len() > Usize.ZERO) {
        this.iter.nextBack()
    } else {
        null
    }

public fun <Item, I> Skip<I>.nthBack(n: Usize): Item? where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    val len = this.len()
    return if (n < len) {
        this.iter.nthBack(n)
    } else {
        if (len > Usize.ZERO) {
            // consume the original iterator
            this.iter.nthBack(len - Usize.ONE)
        }
        null
    }
}

public fun <Item, Residual, I, Acc, R> Skip<I>.tryRfold(init: Acc, fold: (Acc, Item) -> R, branchRFn: (R) -> ControlFlow<Residual, Acc>, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item>, R : Try<R, Acc, Residual> {
    fun <Residual, T, Acc, R : Try<R, Acc, Residual>> check(n: Usize, fold1: (Acc, T) -> R, innerBranchRFn: (R) -> ControlFlow<Residual, Acc>, innerFromResidualRFn: (Residual) -> R): (Acc, T) -> ControlFlow<R, Acc> {
        var n1 = n
        return { acc, x ->
            n1 -= Usize.ONE
            val r = fold1(acc, x)
            if (n1 == Usize.ZERO) {
                ControlFlow.Break(r)
            } else {
                ControlFlow.fromTry(r, innerBranchRFn, innerFromResidualRFn)
            }
        }
    }
    val n = this.len()
    return if (n == Usize.ZERO) {
        fromOutputRFn(init)
    } else {
        this.iter.tryRfold(init, check(n, fold, branchRFn, fromResidualRFn), { wArg0: Acc -> ControlFlow.fromOutput<R, Acc>(wArg0) }, { wArg0: ControlFlow<R, Nothing> -> ControlFlow.fromResidual<R, Acc>(wArg0) }).intoTry(fromOutputRFn)
    }
}

public fun <Item, I, Aaa> Skip<I>.rfold(init: Aaa, fold: (Aaa, Item) -> Aaa): Aaa where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = this.tryRfold(init, NeverShortCircuit.wrapMut2(fold), { wArg0 -> wArg0.branch() }, { wArg0: Aaa -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<Aaa>(wArg0) }).value

public fun <Item, I> Skip<I>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    val min = min(this.len(), n)
    val rem = this.iter.advanceBackBy(min)
    check(rem.isOk()) { "ExactSizeIterator contract violation" }
    return run {
        val optRecv1 = NonZero.new<NonZeroUsizeInner, Usize>(n - min)
        val optDefault1 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        if (optRecv1 != null) optRecv1.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) }) else optDefault1
    }
}

public class SkipDoubleEndedIteratorAdapter<Item, I>(
    public val value: Skip<I>,
) : DoubleEndedIterator<SkipDoubleEndedIteratorAdapter<Item, I>, Item> where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): Item? = this.value.nextBack()
}

public fun <Item, I> Skip<I>.asDoubleEndedIterator(): SkipDoubleEndedIteratorAdapter<Item, I> where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = SkipDoubleEndedIteratorAdapter<Item, I>(this)

public class SkipTrustedFusedAdapter<I : TrustedFused>(
    public val value: Skip<I>,
) : TrustedFused

public fun <I : TrustedFused> Skip<I>.asTrustedFused(): TrustedFused = SkipTrustedFusedAdapter<I>(this)

public fun <Source, I> Skip<I>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}

// SAFETY: This adapter is shortening. TrustedLen requires the upper bound to be calculated correctly.
// These requirements can only be satisfied when the upper bound of the inner iterator's upper
// bound is never `None`. I: TrustedRandomAccess happens to provide this guarantee while
// I: TrustedLen would not.
