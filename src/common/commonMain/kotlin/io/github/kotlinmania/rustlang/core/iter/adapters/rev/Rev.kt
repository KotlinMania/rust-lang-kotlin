// port-lint: source iter/adapters/rev.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.rev

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.iter.adapters.copied.Copied
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * A double-ended iterator with the direction inverted.
 *
 * This `class` is created by the [rev] method on [Iterator]. See its
 * documentation for more.
 *
 * [rev]: Iterator.rev
 * [Iterator]: trait.Iterator.html
 */
public open class Rev<T>(
    public var iter: T,
) : Clone<Rev<T>> {
    @Suppress("UNCHECKED_CAST")
    public override fun clone(): Rev<T> = Rev(if (iter is Clone<*>) (iter as Clone<T>).clone() else iter)

    /**
     * Consumes the `Rev`, returning the inner iterator.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
     *
     * @feature(revIntoInner)
     * internal fun doctestEntry() {
     *     val s = "foobar"
     *     var rev = s.rustChars().rev()
     *     check(rev.next() == 'r')
     *     check(rev.next() == 'a')
     *     check(rev.next() == 'b')
     *     check(rev.intoInner().collect<RustAllocString>() == "foo")
     * }
     * ```
     */
    public open fun intoInner(): T = this.iter

    public companion object {
        public fun <T> new(iter: T): Rev<T> = Rev(iter = iter)
    }
}

public fun <Item, I> Rev<I>.next(): Item? where I : DoubleEndedIterator<I, Item> = this.iter.nextBack()

public fun <Item, I> Rev<I>.sizeHint(): Pair<Usize, Usize?> where I : DoubleEndedIterator<I, Item> = this.iter.sizeHint()

public fun <Item, I> Rev<I>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : DoubleEndedIterator<I, Item> = this.iter.advanceBackBy(n)

public fun <Item, I> Rev<I>.nth(n: Usize): Item? where I : DoubleEndedIterator<I, Item> = this.iter.nthBack(n)

public fun <Item, Residual, I, B, R> Rev<I>.tryFold(init: B, f: (B, Item) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, Item>, R : Try<R, B, Residual> = this.iter.tryRfold(init, f, fromOutputRFn, fromResidualRFn)

public fun <Item, I, Acc> Rev<I>.fold(init: Acc, f: (Acc, Item) -> Acc): Acc where I : DoubleEndedIterator<I, Item> = this.iter.rfold(init, f)

public fun <Item, I> Rev<I>.find(predicate: (Item) -> Boolean): Item? where I : DoubleEndedIterator<I, Item> = this.iter.rfind(predicate)

public class RevIteratorAdapter<Item, I>(
    public val value: Rev<I>,
) : Iterator<RevIteratorAdapter<Item, I>, Item> where I : DoubleEndedIterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I> Rev<I>.asIterator(): RevIteratorAdapter<Item, I> where I : DoubleEndedIterator<I, Item> = RevIteratorAdapter<Item, I>(this)

public fun <Item, I> Rev<I>.nextBack(): Item? where I : DoubleEndedIterator<I, Item> = this.iter.next()

public fun <Item, I> Rev<I>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : DoubleEndedIterator<I, Item> = this.iter.advanceBy(n)

public fun <Item, I> Rev<I>.nthBack(n: Usize): Item? where I : DoubleEndedIterator<I, Item> = this.iter.nth(n)

public fun <Item, Residual, I, B, R> Rev<I>.tryRfold(init: B, f: (B, Item) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, Item>, R : Try<R, B, Residual> = this.iter.tryFold(init, f, fromOutputRFn, fromResidualRFn)

public fun <Item, I, Acc> Rev<I>.rfold(init: Acc, f: (Acc, Item) -> Acc): Acc where I : DoubleEndedIterator<I, Item> = this.iter.fold(init, f)

public fun <Item, I> Rev<I>.rfind(predicate: (Item) -> Boolean): Item? where I : DoubleEndedIterator<I, Item> = this.iter.find(predicate)

public class RevDoubleEndedIteratorAdapter<Item, I>(
    public val value: Rev<I>,
) : DoubleEndedIterator<RevDoubleEndedIteratorAdapter<Item, I>, Item> where I : DoubleEndedIterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): Item? = this.value.nextBack()
}

public fun <Item, I> Rev<I>.asDoubleEndedIterator(): RevDoubleEndedIteratorAdapter<Item, I> where I : DoubleEndedIterator<I, Item> = RevDoubleEndedIteratorAdapter<Item, I>(this)

public fun <Item, I> Rev<I>.len(): Usize where I : ExactSizeIterator<I, Item>, I : DoubleEndedIterator<I, Item> = this.iter.len()

public fun <Item, I> Rev<I>.isEmpty(): Boolean where I : ExactSizeIterator<I, Item>, I : DoubleEndedIterator<I, Item> = this.iter.isEmpty()

public fun <Item, I : DoubleEndedIterator<I, Item>> Rev<I>.copied(): Copied<RevDoubleEndedIteratorAdapter<Item, I>> = Copied.new(this.asDoubleEndedIterator())

public fun <Item, I> Copied<RevDoubleEndedIteratorAdapter<Item, I>>.len(): Usize where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> =
    this.it.value.iter
        .len()

public fun <Item, I> Copied<RevDoubleEndedIteratorAdapter<Item, I>>.isEmpty(): Boolean where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> =
    this.it.value.iter
        .isEmpty()

/**
 * Creates a `Rev` iterator from the default value of `I`
 * ```kotlin
 * val iter: Rev<ArrayDeque<UByte>> = Default.default()
 * check(iter.len() == 0)
 * ```
 */
public fun <I : Default<I>> defaultRevI(defaultIFn: () -> I): Rev<I> = Rev.new(defaultIFn())
