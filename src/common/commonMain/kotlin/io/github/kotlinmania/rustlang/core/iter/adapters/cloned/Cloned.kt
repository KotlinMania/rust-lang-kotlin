// port-lint: source iter/adapters/cloned.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.cloned

import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.adapters.map.fold
import io.github.kotlinmania.rustlang.core.iter.adapters.map.rfold
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.tryGetUnchecked
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * An iterator that clones the elements of an underlying iterator.
 *
 * This `class` is created by the [cloned] method on [Iterator]. See its
 * documentation for more.
 *
 * [cloned]: Iterator.cloned
 * [Iterator]: trait.Iterator.html
 */
public open class Cloned<I>(
    public var it: I,
) {
    public open fun clone(): Cloned<I> = Cloned(it)

    public companion object {
        public fun <I> new(it: I): Cloned<I> = Cloned(it = it)
    }
}

internal fun <T : Clone<T>, Acc, R> cloneTryFold(f: (Acc, T) -> R): (Acc, T) -> R = { acc, elt -> f(acc, elt.clone()) }

public fun <I, T> Cloned<I>.next(): T? where I : Iterator<I, T>, T : Clone<T> = this.it.next()

public fun <I, T> Cloned<I>.sizeHint(): Pair<Int, Int?> where I : Iterator<I, T>, T : Clone<T> = this.it.sizeHint()

public fun <Residual, I, T, B, R> Cloned<I>.tryFold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, T>, T : Clone<T>, R : Try<R, B, Residual> = this.it.tryFold(init, cloneTryFold(f), fromOutputRFn, fromResidualRFn)

public fun <I, T, Acc> Cloned<I>.fold(init: Acc, f: (Acc, T) -> Acc): Acc where I : Iterator<I, T>, T : Clone<T> = this.it.map({ it.clone() }).fold(init, f)

public fun <I, T> Cloned<I>.iteratorGetUnchecked(idx: Int): T where I : Iterator<I, T>, T : Clone<T> {
    // SAFETY: the caller must uphold the contract for
    // `Iterator.__iterator_get_unchecked`.
    return tryGetUnchecked(this.it, idx).clone()
}

public class ClonedIteratorAdapter<I, T>(
    public val value: Cloned<I>,
) : Iterator<ClonedIteratorAdapter<I, T>, T> where I : Iterator<I, T>, T : Clone<T> {
    public override fun next(): T? = this.value.next()

    public override fun sizeHint(): Pair<Int, Int?> = this.value.sizeHint()
}

public fun <I, T> Cloned<I>.asIterator(): ClonedIteratorAdapter<I, T> where I : Iterator<I, T>, T : Clone<T> = ClonedIteratorAdapter<I, T>(this)

public fun <I, T> Cloned<I>.nextBack(): T? where I : DoubleEndedIterator<I, T>, T : Clone<T> = this.it.nextBack()

public fun <Residual, I, T, B, R> Cloned<I>.tryRfold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, T>, T : Clone<T>, R : Try<R, B, Residual> = this.it.tryRfold(init, cloneTryFold(f), fromOutputRFn, fromResidualRFn)

public fun <I, T, Acc> Cloned<I>.rfold(init: Acc, f: (Acc, T) -> Acc): Acc where I : DoubleEndedIterator<I, T>, T : Clone<T> = this.it.map({ it.clone() }).rfold(init, f)

public class ClonedDoubleEndedIteratorAdapter<I, T>(
    public val value: Cloned<I>,
) : DoubleEndedIterator<ClonedDoubleEndedIteratorAdapter<I, T>, T> where I : DoubleEndedIterator<I, T>, T : Clone<T> {
    public override fun next(): T? = this.value.next()

    public override fun sizeHint(): Pair<Int, Int?> = this.value.sizeHint()

    public override fun nextBack(): T? = this.value.nextBack()
}

public fun <I, T> Cloned<I>.asDoubleEndedIterator(): ClonedDoubleEndedIteratorAdapter<I, T> where I : DoubleEndedIterator<I, T>, T : Clone<T> = ClonedDoubleEndedIteratorAdapter<I, T>(this)

public fun <I, T> Cloned<I>.len(): Int where I : ExactSizeIterator<I, T>, T : Clone<T> = this.it.len()

public fun <I, T> Cloned<I>.isEmpty(): Boolean where I : ExactSizeIterator<I, T>, T : Clone<T> = this.it.isEmpty()

public val Cloned.Companion.MAY_HAVE_SIDE_EFFECT: Boolean get() = true

/**
 * Creates a `Cloned` iterator from the default value of `I`
 * ```kotlin
 * val iter: Cloned<ArrayDeque<UByte>> = Default.default()
 * check(iter.len() == 0)
 * ```
 */
public fun <I : Default<I>> defaultClonedI(defaultIFn: () -> I): Cloned<I> = Cloned.new(defaultIFn())

public fun <Source, I> Cloned<I>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.it.asInner()
}
