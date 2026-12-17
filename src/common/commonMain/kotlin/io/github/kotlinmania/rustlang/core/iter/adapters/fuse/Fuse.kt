// port-lint: source iter/adapters/fuse.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.fuse

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.tryGetUnchecked
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator that yields `None` forever after the underlying iterator
 * yields `None` once.
 *
 * This `class` is created by [Iterator.fuse]. See its documentation
 * for more.
 */
public open class Fuse<I>(
    // NOTE: for `I: FusedIterator`, we never bother setting `None`, but
    // we still have to be prepared for that state due to variance.
    // See rust-lang/rust#85863
    public var iter: I?,
) {
    public open fun clone(): Fuse<I> = Fuse(iter)

    public open fun intoInner(): I? = this.iter

    public companion object {
        public fun <I> new(iter: I): Fuse<I> = Fuse(iter = iter)
    }
}

public class FuseTrustedFusedAdapter<I>(
    public val value: Fuse<I>,
) : TrustedFused where I : TrustedFused

public fun <I> Fuse<I>.asTrustedFused(): TrustedFused where I : TrustedFused = FuseTrustedFusedAdapter<I>(this)

// Any specialized implementation here is made internal
// to avoid exposing default fns outside this trait.
public fun <Item, I> Fuse<I>.next(): Item? where I : Iterator<I, Item> = this.nextI()

public fun <Item, I> Fuse<I>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : Iterator<I, Item> = this.advanceByI(n)

public fun <Item, I> Fuse<I>.nth(n: Usize): Item? where I : Iterator<I, Item> = this.nthI(n)

public fun <Item, I> Fuse<I>.last(): Item? where I : Iterator<I, Item> =
    when (val matchVal = this.iter) {
        null -> null
        else -> {
            val iter = matchVal
            iter.last()
        }
    }

public fun <Item, I> Fuse<I>.count(): Usize where I : Iterator<I, Item> =
    when (val matchVal = this.iter) {
        null -> Usize.ZERO
        else -> {
            val iter = matchVal
            iter.count()
        }
    }

public fun <Item, I> Fuse<I>.sizeHint(): Pair<Usize, Usize?> where I : Iterator<I, Item> =
    when (val matchVal = this.iter) {
        null -> Pair(Usize.ZERO, Usize.ZERO)
        else -> {
            val iter = matchVal
            iter.sizeHint()
        }
    }

public fun <Item, Residual, I, Acc, R> Fuse<I>.tryFold(acc: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, Item>, R : Try<R, Acc, Residual> = this.tryFoldI(acc, fold, fromOutputRFn, fromResidualRFn)

public fun <Item, I, Acc> Fuse<I>.fold(acc: Acc, fold: (Acc, Item) -> Acc): Acc where I : Iterator<I, Item> {
    var acc1 = acc
    when (val matchVal = this.iter) {
        null -> {}
        else -> {
            val iter = matchVal
            acc1 = iter.fold(acc1, fold)
        }
    }
    return acc1
}

public fun <Item, I> Fuse<I>.find(predicate: (Item) -> Boolean): Item? where I : Iterator<I, Item> = this.findI(predicate)

public fun <Item, I> Fuse<I>.iteratorGetUnchecked(idx: Usize): Item where I : Iterator<I, Item> =
    when (val matchVal = this.iter) {
        // SAFETY: the caller asserts there is an item at `i`, so we're not exhausted.
        null -> error("Entered Rust intrinsics::unreachable")
        // SAFETY: the caller must uphold the contract for
        // `Iterator.__iterator_get_unchecked`.
        else -> {
            val iter = matchVal
            tryGetUnchecked(iter, idx)
        }
    }

public class FuseIteratorAdapter<Item, I>(
    public val value: Fuse<I>,
) : Iterator<FuseIteratorAdapter<Item, I>, Item> where I : Iterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I> Fuse<I>.asIterator(): FuseIteratorAdapter<Item, I> where I : Iterator<I, Item> = FuseIteratorAdapter<Item, I>(this)

public fun <Item, I> Fuse<I>.nextBack(): Item? where I : DoubleEndedIterator<I, Item> = this.nextBackI()

public fun <Item, I> Fuse<I>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : DoubleEndedIterator<I, Item> = this.advanceBackByI(n)

public fun <Item, I> Fuse<I>.nthBack(n: Usize): Item? where I : DoubleEndedIterator<I, Item> = this.nthBackI(n)

public fun <Item, Residual, I, Acc, R> Fuse<I>.tryRfold(acc: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, Item>, R : Try<R, Acc, Residual> = this.tryRfoldI(acc, fold, fromOutputRFn, fromResidualRFn)

public fun <Item, I, Acc> Fuse<I>.rfold(acc: Acc, fold: (Acc, Item) -> Acc): Acc where I : DoubleEndedIterator<I, Item> {
    var acc1 = acc
    when (val matchVal = this.iter) {
        null -> {}
        else -> {
            val iter = matchVal
            acc1 = iter.rfold(acc1, fold)
        }
    }
    return acc1
}

public fun <Item, I> Fuse<I>.rfind(predicate: (Item) -> Boolean): Item? where I : DoubleEndedIterator<I, Item> = this.rfindI(predicate)

public class FuseDoubleEndedIteratorAdapter<Item, I>(
    public val value: Fuse<I>,
) : DoubleEndedIterator<FuseDoubleEndedIteratorAdapter<Item, I>, Item> where I : DoubleEndedIterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): Item? = this.value.nextBack()
}

public fun <Item, I> Fuse<I>.asDoubleEndedIterator(): FuseDoubleEndedIteratorAdapter<Item, I> where I : DoubleEndedIterator<I, Item> = FuseDoubleEndedIteratorAdapter<Item, I>(this)

public fun <Item, I> Fuse<I>.len(): Usize where I : ExactSizeIterator<I, Item> =
    when (val matchVal = this.iter) {
        null -> Usize.ZERO
        else -> {
            val iter = matchVal
            iter.len()
        }
    }

public fun <Item, I> Fuse<I>.isEmpty(): Boolean where I : ExactSizeIterator<I, Item> =
    when (val matchVal = this.iter) {
        null -> true
        else -> {
            val iter = matchVal
            iter.isEmpty()
        }
    }

/**
 * Creates a `Fuse` iterator from the default value of `I`.
 *
 * ```kotlin
 * val iter: Fuse<ArrayDeque<UByte>> = Default.default()
 * check(iter.len() == 0)
 * ```
 *
 * This is equivalent to `I.default().fuse()`[^fuseNote]; e.g. if
 * `I.default()` is not an empty iterator, then this will not be
 * an empty iterator.
 *
 * ```kotlin
 * open class Fourever : Iterable<UInt> {
 *     override fun iterator(): Iterator<UInt> = object : AbstractIterator<UInt>() {
 *         override fun computeNext() {
 *             when (val v = this@Fourever.next()) {
 *                 null -> done()
 *                 else -> setNext(v)
 *             }
 *         }
 *     }
 *
 *     public open fun next(): UInt? {
 *         return 4u
 *     }
 * }
 * var iter: Fuse<Fourever> = Default.default()
 * check(iter.next() == 4)
 * ```
 *
 * [^fuseNote]: if `I` does not override `Iterator.fuse`s default implementation
 */
public fun <I : Default<I>> defaultFuseI(defaultIFn: () -> I): Fuse<I> = Fuse(iter = defaultIFn())

// SAFETY: `TrustedLen` requires that an accurate length is reported via `sizeHint()`. As `Fuse`
// is just forwarding this to the wrapped iterator `I` this property is preserved and it is safe to
// implement `TrustedLen` here.

// SAFETY: `TrustedRandomAccess` requires that `sizeHint()` must be exact and cheap to call, and
// `Iterator.__iterator_get_unchecked()` must be implemented accordingly.
//
// This is safe to implement as `Fuse` is just forwarding these to the wrapped iterator `I`, which
// preserves these properties.

/**
 * Fuse specialization trait
 *
 * We only need to worry about `self` methods, which
 * may exhaust the iterator without consuming it.
 */
public interface FuseImpl<I, Item> {
    public fun next(): Item?

    public fun advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>>

    public fun nth(n: Usize): Item?

    public fun <Residual, Acc, R> tryFold(acc: Acc, fold: (Acc, Item) -> R): R where R : Try<R, Acc, Residual>

    public fun find(predicate: (Item) -> Boolean): Item?

    public fun nextBack(): Item?

    public fun advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>>

    public fun nthBack(n: Usize): Item?

    public fun <Residual, Acc, R> tryRfold(acc: Acc, fold: (Acc, Item) -> R): R where R : Try<R, Acc, Residual>

    public fun rfind(predicate: (Item) -> Boolean): Item?
}

/**
 * General `Fuse` impl which sets `iter = None` when exhausted.
 */
public fun <Item, I> Fuse<I>.nextI(): Item? where I : Iterator<I, Item> = andThenOrClear(this.iter, { it.next() })

public fun <Item, I> Fuse<I>.advanceByI(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : Iterator<I, Item> {
    val iter =
        this.iter ?: return when (val matchVal = NonZero.new<NonZeroUsizeInner, Usize>(n)) {
            null -> Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
            else -> {
                val n1 = matchVal
                Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(n1)
            }
        }
    val res = iter.advanceBy(n)
    if (res.isErr()) {
        this.iter = null
    }
    return res
}

public fun <Item, I> Fuse<I>.nthI(n: Usize): Item? where I : Iterator<I, Item> = andThenOrClear(this.iter, { iter -> iter.nth(n) })

public fun <Item, Residual, I, Acc, R> Fuse<I>.tryFoldI(acc: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, Item>, R : Try<R, Acc, Residual> {
    var acc1 = acc
    when (val matchVal = this.iter) {
        null -> {}
        else -> {
            val iter = matchVal
            acc1 =
                when (val tryBranch = iter.tryFold(acc1, fold, fromOutputRFn, fromResidualRFn).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            this.iter = null
        }
    }
    return fromOutputRFn(acc1)
}

public fun <Item, I> Fuse<I>.findI(predicate: (Item) -> Boolean): Item? where I : Iterator<I, Item> = andThenOrClear(this.iter, { iter -> iter.find(predicate) })

public fun <Item, I> Fuse<I>.nextBackI(): Item? where I : Iterator<I, Item>, I : DoubleEndedIterator<I, Item> = andThenOrClear(this.iter, { iter -> iter.nextBack() })

public fun <Item, I> Fuse<I>.advanceBackByI(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : Iterator<I, Item>, I : DoubleEndedIterator<I, Item> {
    val iter =
        this.iter ?: return when (val matchVal = NonZero.new<NonZeroUsizeInner, Usize>(n)) {
            null -> Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
            else -> {
                val n1 = matchVal
                Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(n1)
            }
        }
    val res = iter.advanceBackBy(n)
    if (res.isErr()) {
        this.iter = null
    }
    return res
}

public fun <Item, I> Fuse<I>.nthBackI(n: Usize): Item? where I : Iterator<I, Item>, I : DoubleEndedIterator<I, Item> = andThenOrClear(this.iter, { iter -> iter.nthBack(n) })

public fun <Item, Residual, I, Acc, R> Fuse<I>.tryRfoldI(acc: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, Item>, R : Try<R, Acc, Residual>, I : DoubleEndedIterator<I, Item> {
    var acc1 = acc
    when (val matchVal = this.iter) {
        null -> {}
        else -> {
            val iter = matchVal
            acc1 =
                when (val tryBranch = iter.tryRfold(acc1, fold, fromOutputRFn, fromResidualRFn).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            this.iter = null
        }
    }
    return fromOutputRFn(acc1)
}

public fun <Item, I> Fuse<I>.rfindI(predicate: (Item) -> Boolean): Item? where I : Iterator<I, Item>, I : DoubleEndedIterator<I, Item> = andThenOrClear(this.iter, { iter -> iter.rfind(predicate) })

/**
 * Specialized `Fuse` impl which doesn't bother clearing `iter` when exhausted.
 * However, we must still be prepared for the possibility that it was already cleared!
 */

// This is used by Flatten's SourceIter impl
public fun <Source, I> Fuse<I>.asInner(): Source where I : SourceIter<Source>, I : TrustedFused {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements.
    // TrustedFused guarantees that we'll never encounter a case where `self.iter` would
    // be set to None.
    return this.iter!!.asInner()
}

internal fun <T, U> andThenOrClear(opt: T?, f: (T) -> U?): U? {
    var opt1 = opt
    val x = f((opt1 ?: return null))
    if (x == null) {
        opt1 = null
    }
    return x
}
