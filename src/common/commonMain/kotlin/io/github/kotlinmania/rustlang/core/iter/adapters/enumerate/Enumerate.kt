// port-lint: source iter/adapters/enumerate.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.enumerate

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.tryGetUnchecked
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.mem.allocateNativeCell
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * An iterator that yields the current count and the element during iteration.
 *
 * This `class` is created by the [enumerate] method on [Iterator]. See its
 * documentation for more.
 *
 * [enumerate]: Iterator.enumerate
 * [Iterator]: trait.Iterator.html
 */
public open class Enumerate<I>(
    public var iter: I,
    internal var count: Usize,
) {
    public open fun clone(): Enumerate<I> = Enumerate(iter, count)

    /**
     * Retrieve the current position of the iterator.
     *
     * If the iterator has not advanced, the position returned will be 0.
     *
     * The position may also exceed the bounds of the iterator to allow for calculating
     * the displacement of the iterator from following calls to [Iterator.next].
     *
     * # Examples
     *
     * ```kotlin
     * @feature(nextIndex)
     * internal fun doctestEntry() {
     *     val arr = listOf('a', 'b')
     *     var iter = arr.iter().mapIndexed { index, item -> Pair(index, item) }
     *     check(iter.nextIndex() == 0)
     *     check(iter.next() == Pair(0, 'a'))
     *     check(iter.nextIndex() == 1)
     *     check(iter.nextIndex() == 1)
     *     check(iter.next() == Pair(1, 'b'))
     *     check(iter.nextIndex() == 2)
     *     check(iter.next() == null)
     *     check(iter.nextIndex() == 2)
     * }
     * ```
     */
    public open fun nextIndex(): Usize = this.count

    public companion object {
        public fun <I> new(iter: I): Enumerate<I> = Enumerate(iter = iter, count = Usize.ZERO)
    }
}

/**
 * # Overflow Behavior
 *
 * The method does no guarding against overflows, so enumerating more than
 * `Usize.MAX` elements either produces the wrong result or panics. If
 * overflow checks are enabled, a panic is guaranteed.
 *
 * # Panics
 *
 * Might panic if the index of the element overflows a `Usize`.
 */
public fun <Item, I> Enumerate<I>.next(): Pair<Usize, Item>? where I : Iterator<I, Item> {
    val a = (this.iter.next() ?: return null)
    val i = this.count
    this.count += Usize.ONE
    return Pair(i, a)
}

public fun <Item, I> Enumerate<I>.sizeHint(): Pair<Usize, Usize?> where I : Iterator<I, Item> = this.iter.sizeHint()

public fun <Item, I> Enumerate<I>.nth(n: Usize): Pair<Usize, Item>? where I : Iterator<I, Item> {
    val a = (this.iter.nth(n) ?: return null)
    val i = this.count + n
    this.count = i + Usize.ONE
    return Pair(i, a)
}

public fun <Item, I> Enumerate<I>.count(): Usize where I : Iterator<I, Item> = this.iter.count()

public fun <Item, Residual, I, Acc, R> Enumerate<I>.tryFold(init: Acc, fold: (Acc, Pair<Usize, Item>) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, Item>, R : Try<R, Acc, Residual> {
    fun <T, Acc, R> enumerate(count: RustMutableReference<Usize>, fold1: (Acc, Pair<Usize, T>) -> R): (Acc, T) -> R {
        val count1 = count
        return { acc, item ->
            val acc1 = fold1(acc, Pair((count1).read(), item))
            (count1).let { targetPlace ->
                var currentValue = targetPlace.read()
                currentValue += Usize.ONE
                targetPlace.write(currentValue)
            }
            acc1
        }
    }
    return this.iter.tryFold(init, enumerate(RustMutableReference(allocateNativeCell(this.count, PrimitiveLayouts.USIZE), PrimitiveLayouts.USIZE), fold), fromOutputRFn, fromResidualRFn)
}

public fun <Item, I, Acc> Enumerate<I>.fold(init: Acc, fold: (Acc, Pair<Usize, Item>) -> Acc): Acc where I : Iterator<I, Item> {
    fun <T, Acc> enumerate(count: Usize, fold1: (Acc, Pair<Usize, T>) -> Acc): (Acc, T) -> Acc {
        var count1 = count
        return { acc, item ->
            val acc1 = fold1(acc, Pair(count1, item))
            count1 += Usize.ONE
            acc1
        }
    }
    return this.iter.fold(init, enumerate(this.count, fold))
}

public fun <Item, I> Enumerate<I>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : Iterator<I, Item> {
    val remaining = this.iter.advanceBy(n)
    val advanced =
        when (remaining) {
            is Result.Ok<*, *> -> {
                n
            }
            is Result.Err<*, *> -> {
                val rem = remaining.errValue()
                n - rem.get()
            }
        }
    this.count += advanced
    return remaining
}

public fun <Item, I> Enumerate<I>.iteratorGetUnchecked(idx: Usize): Pair<Usize, Item> where I : Iterator<I, Item> {
    // SAFETY: the caller must uphold the contract for
    // `Iterator.__iterator_get_unchecked`.
    val value = tryGetUnchecked(this.iter, idx)
    return Pair(this.count + idx, value)
}

public class EnumerateIteratorAdapter<Item, I>(
    public val value: Enumerate<I>,
) : Iterator<EnumerateIteratorAdapter<Item, I>, Pair<Usize, Item>> where I : Iterator<I, Item> {
    public override fun next(): Pair<Usize, Item>? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I> Enumerate<I>.asIterator(): EnumerateIteratorAdapter<Item, I> where I : Iterator<I, Item> = EnumerateIteratorAdapter<Item, I>(this)

public fun <Item, I> Enumerate<I>.nextBack(): Pair<Usize, Item>? where I : ExactSizeIterator<I, Item>, I : DoubleEndedIterator<I, Item> {
    val a = (this.iter.nextBack() ?: return null)
    val len = this.iter.len()
    // Can safely add, `ExactSizeIterator` promises that the number of
    // elements fits into a `Usize`.
    return Pair(this.count + len, a)
}

public fun <Item, I> Enumerate<I>.nthBack(n: Usize): Pair<Usize, Item>? where I : ExactSizeIterator<I, Item>, I : DoubleEndedIterator<I, Item> {
    val a = (this.iter.nthBack(n) ?: return null)
    val len = this.iter.len()
    // Can safely add, `ExactSizeIterator` promises that the number of
    // elements fits into a `Usize`.
    return Pair(this.count + len, a)
}

public fun <Item, Residual, I, Acc, R> Enumerate<I>.tryRfold(init: Acc, fold: (Acc, Pair<Usize, Item>) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : ExactSizeIterator<I, Item>, I : DoubleEndedIterator<I, Item>, R : Try<R, Acc, Residual> {
    // Can safely add and subtract the count, as `ExactSizeIterator` promises
    // that the number of elements fits into a `Usize`.
    fun <T, Acc, R> enumerate(count: Usize, fold1: (Acc, Pair<Usize, T>) -> R): (Acc, T) -> R {
        var count1 = count
        return { acc, item ->
            count1 -= Usize.ONE
            fold1(acc, Pair(count1, item))
        }
    }
    val count = this.count + this.iter.len()
    return this.iter.tryRfold(init, enumerate(count, fold), fromOutputRFn, fromResidualRFn)
}

public fun <Item, I, Acc> Enumerate<I>.rfold(init: Acc, fold: (Acc, Pair<Usize, Item>) -> Acc): Acc where I : ExactSizeIterator<I, Item>, I : DoubleEndedIterator<I, Item> {
    // Can safely add and subtract the count, as `ExactSizeIterator` promises
    // that the number of elements fits into a `Usize`.
    fun <T, Acc> enumerate(count: Usize, fold1: (Acc, Pair<Usize, T>) -> Acc): (Acc, T) -> Acc {
        var count1 = count
        return { acc, item ->
            count1 -= Usize.ONE
            fold1(acc, Pair(count1, item))
        }
    }
    val count = this.count + this.iter.len()
    return this.iter.rfold(init, enumerate(count, fold))
}

public fun <Item, I> Enumerate<I>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : ExactSizeIterator<I, Item>, I : DoubleEndedIterator<I, Item> {
    // we do not need to update the count since that only tallies the number of items
    // consumed from the front. consuming items from the back can never reduce that.
    return this.iter.advanceBackBy(n)
}

public class EnumerateDoubleEndedIteratorAdapter<Item, I>(
    public val value: Enumerate<I>,
) : DoubleEndedIterator<EnumerateDoubleEndedIteratorAdapter<Item, I>, Pair<Usize, Item>> where I : ExactSizeIterator<I, Item>, I : DoubleEndedIterator<I, Item> {
    public override fun next(): Pair<Usize, Item>? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): Pair<Usize, Item>? = this.value.nextBack()
}

public fun <Item, I> Enumerate<I>.asDoubleEndedIterator(): EnumerateDoubleEndedIteratorAdapter<Item, I> where I : ExactSizeIterator<I, Item>, I : DoubleEndedIterator<I, Item> = EnumerateDoubleEndedIteratorAdapter<Item, I>(this)

public fun <Item, I> Enumerate<I>.len(): Usize where I : ExactSizeIterator<I, Item> = this.iter.len()

public fun <Item, I> Enumerate<I>.isEmpty(): Boolean where I : ExactSizeIterator<I, Item> = this.iter.isEmpty()

public class EnumerateTrustedFusedAdapter<I : TrustedFused>(
    public val value: Enumerate<I>,
) : TrustedFused

public fun <I : TrustedFused> Enumerate<I>.asTrustedFused(): TrustedFused = EnumerateTrustedFusedAdapter<I>(this)

public fun <Source, I> Enumerate<I>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}

/**
 * Creates an `Enumerate` iterator from the default value of `I`
 * ```kotlin
 * val iter: Enumerate<ArrayDeque<UByte>> = Default.default()
 * check(iter.len() == 0)
 * ```
 */
public fun <I : Default<I>> defaultEnumerateI(defaultIFn: () -> I): Enumerate<I> = Enumerate.new(defaultIFn())
