// port-lint: source iter/adapters/inspect.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.inspect

import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * An iterator that calls a function with a reference to each element before
 * yielding it.
 *
 * This `class` is created by the [inspect] method on [Iterator]. See its
 * documentation for more.
 *
 * [inspect]: Iterator.inspect
 * [Iterator]: trait.Iterator.html
 */
public open class Inspect<I, F>(
    public var iter: I,
    public var f: F,
) {
    public open fun clone(): Inspect<I, F> = Inspect(iter, f)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "Inspect").field("iter", this.iter).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <I, F> new(iter: I, f: F): Inspect<I, F> = Inspect(iter = iter, f = f)
    }
}

public fun <Item, I : Iterator<I, Item>> (Inspect<I, (Item) -> Unit>).doInspect(elt: Item?): Item? {
    if (elt != null) {
        val a = elt
        (this.f)(a)
    }
    return elt
}

internal fun <T, Acc> inspectFold(f: (T) -> Unit, fold: (Acc, T) -> Acc): (Acc, T) -> Acc =
    { acc, item ->
        f(item)
        fold(acc, item)
    }

internal fun <T, Acc, R> inspectTryFold(f: (T) -> Unit, fold: (Acc, T) -> R): (Acc, T) -> R =
    { acc, item ->
        f(item)
        fold(acc, item)
    }

public fun <Item, I : Iterator<I, Item>> (Inspect<I, (Item) -> Unit>).next(): Item? {
    val next = this.iter.next()
    return this.doInspect(next)
}

public fun <Item, I : Iterator<I, Item>> (Inspect<I, (Item) -> Unit>).sizeHint(): Pair<Int, Int?> = this.iter.sizeHint()

public fun <Item, Residual, I : Iterator<I, Item>, Acc, R> (Inspect<I, (Item) -> Unit>).tryFold(init: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> = this.iter.tryFold(init, inspectTryFold(this.f, fold), fromOutputRFn, fromResidualRFn)

public fun <Item, I : Iterator<I, Item>, Acc> (Inspect<I, (Item) -> Unit>).fold(init: Acc, fold: (Acc, Item) -> Acc): Acc = this.iter.fold(init, inspectFold(this.f, fold))

public class InspectIteratorAdapter<Item, I : Iterator<I, Item>>(
    public val value: Inspect<I, (Item) -> Unit>,
) : Iterator<InspectIteratorAdapter<Item, I>, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Int, Int?> = this.value.sizeHint()
}

public fun <Item, I : Iterator<I, Item>> (Inspect<I, (Item) -> Unit>).asIterator(): InspectIteratorAdapter<Item, I> = InspectIteratorAdapter<Item, I>(this)

public fun <Item, I : DoubleEndedIterator<I, Item>> (Inspect<I, (Item) -> Unit>).nextBack(): Item? {
    val next = this.iter.nextBack()
    return this.doInspect(next)
}

public fun <Item, Residual, I : DoubleEndedIterator<I, Item>, Acc, R> (Inspect<I, (Item) -> Unit>).tryRfold(init: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> = this.iter.tryRfold(init, inspectTryFold(this.f, fold), fromOutputRFn, fromResidualRFn)

public fun <Item, I : DoubleEndedIterator<I, Item>, Acc> (Inspect<I, (Item) -> Unit>).rfold(init: Acc, fold: (Acc, Item) -> Acc): Acc = this.iter.rfold(init, inspectFold(this.f, fold))

public class InspectDoubleEndedIteratorAdapter<Item, I : DoubleEndedIterator<I, Item>>(
    public val value: Inspect<I, (Item) -> Unit>,
) : DoubleEndedIterator<InspectDoubleEndedIteratorAdapter<Item, I>, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Int, Int?> = this.value.sizeHint()

    public override fun nextBack(): Item? = this.value.nextBack()
}

public fun <Item, I : DoubleEndedIterator<I, Item>> (Inspect<I, (Item) -> Unit>).asDoubleEndedIterator(): InspectDoubleEndedIteratorAdapter<Item, I> = InspectDoubleEndedIteratorAdapter<Item, I>(this)

public fun <Item, I : ExactSizeIterator<I, Item>> (Inspect<I, (Item) -> Unit>).len(): Int = this.iter.len()

public fun <Item, I : ExactSizeIterator<I, Item>> (Inspect<I, (Item) -> Unit>).isEmpty(): Boolean = this.iter.isEmpty()

public class InspectTrustedFusedAdapter<I : TrustedFused, F>(
    public val value: Inspect<I, F>,
) : TrustedFused

public fun <I : TrustedFused, F> Inspect<I, F>.asTrustedFused(): TrustedFused = InspectTrustedFusedAdapter<I, F>(this)

public fun <Source, I, F> Inspect<I, F>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}
