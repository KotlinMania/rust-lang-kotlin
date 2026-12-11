// port-lint: source iter/adapters/map.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.map

import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.tryGetUnchecked
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * An iterator that maps the values of `iter` with `f`.
 *
 * This `class` is created by the [map] method on [Iterator]. See its
 * documentation for more.
 *
 * [map]: Iterator.map
 * [Iterator]: trait.Iterator.html
 *
 * # Notes about side effects
 *
 * The [map] iterator implements [DoubleEndedIterator], meaning that
 * you can also [map] backwards:
 *
 * ```kotlin
 * val v: Vec<Int, Global> = Vec.from(listOf(1, 2, 3).intoIter().map({ x -> x + 1 }).rev().toList())
 * check(v.asSlice() == listOf(4, 3, 2))
 * ```
 *
 * [DoubleEndedIterator]: trait.DoubleEndedIterator.html
 *
 * But if your closure has state, iterating backwards may act in a way you do
 * not expect. Let's go through an example. First, in the forward direction:
 *
 * ```kotlin
 * var c = 0
 * for (pair in listOf('a', 'b', 'c').intoIter().map({ letter ->
 *     c += 1
 *     Pair(letter, c)
 * })) {
 *     println("$pair")
 * }
 * ```
 *
 * This will print `(`a`, 1), (`b`, 2), (`c`, 3)`.
 *
 * Now consider this twist where we add a call to `rev`. This version will
 * print `(`c`, 1), (`b`, 2), (`a`, 3)`. Note that the letters are reversed,
 * but the values of the counter still go in order. This is because `map()` is
 * still being called lazily on each item, but we are popping items off the
 * back of the vector now, instead of shifting them from the front.
 *
 * ```kotlin
 * var c = 0
 * for (pair in listOf('a', 'b', 'c').intoIter().map({ letter ->
 *     c += 1
 *     Pair(letter, c)
 * }).rev()) {
 *     println("$pair")
 * }
 * ```
 */
public open class Map<I, F>(
    // Used for `SplitWhitespace` and `SplitAsciiWhitespace` `asStr` methods
    public var iter: I,
    public var f: F,
) {
    public open fun clone(): Map<I, F> = Map(iter, f)

    public open fun intoInner(): I = this.iter

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "Map").field("iter", this.iter).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <I, F> new(iter: I, f: F): Map<I, F> = Map(iter = iter, f = f)
    }
}

internal fun <T, B, Acc> mapFold(f: (T) -> B, g: (Acc, B) -> Acc): (Acc, T) -> Acc = { acc, elt -> g(acc, f(elt)) }

internal fun <T, B, Acc, R> mapTryFold(f: (T) -> B, g: (Acc, B) -> R): (Acc, T) -> R = { acc, elt -> g(acc, f(elt)) }

public fun <Item, B, I : Iterator<I, Item>> (Map<I, (Item) -> B>).next(): B? = this.iter.next()?.let(this.f)

public fun <Item, B, I : Iterator<I, Item>> (Map<I, (Item) -> B>).sizeHint(): Pair<Int, Int?> = this.iter.sizeHint()

public fun <Item, Residual, B, I : Iterator<I, Item>, Acc, R> (Map<I, (Item) -> B>).tryFold(init: Acc, g: (Acc, B) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> = this.iter.tryFold(init, mapTryFold(this.f, g), fromOutputRFn, fromResidualRFn)

public fun <Item, B, I : Iterator<I, Item>, Acc> (Map<I, (Item) -> B>).fold(init: Acc, g: (Acc, B) -> Acc): Acc = this.iter.fold(init, mapFold(this.f, g))

public fun <Item, B, I : Iterator<I, Item>> (Map<I, (Item) -> B>).iteratorGetUnchecked(idx: Int): B {
    // SAFETY: the caller must uphold the contract for
    // `Iterator.__iterator_get_unchecked`.
    return (this.f)(tryGetUnchecked(this.iter, idx))
}

public class MapIteratorAdapter<Item, B, I : Iterator<I, Item>>(
    public val value: Map<I, (Item) -> B>,
) : Iterator<MapIteratorAdapter<Item, B, I>, B> {
    public override fun next(): B? = this.value.next()

    public override fun sizeHint(): Pair<Int, Int?> = this.value.sizeHint()
}

public fun <Item, B, I : Iterator<I, Item>> (Map<I, (Item) -> B>).asIterator(): MapIteratorAdapter<Item, B, I> = MapIteratorAdapter<Item, B, I>(this)

public fun <Item, B, I : DoubleEndedIterator<I, Item>> (Map<I, (Item) -> B>).nextBack(): B? = this.iter.nextBack()?.let(this.f)

public fun <Item, Residual, B, I : DoubleEndedIterator<I, Item>, Acc, R> (Map<I, (Item) -> B>).tryRfold(init: Acc, g: (Acc, B) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> = this.iter.tryRfold(init, mapTryFold(this.f, g), fromOutputRFn, fromResidualRFn)

public fun <Item, B, I : DoubleEndedIterator<I, Item>, Acc> (Map<I, (Item) -> B>).rfold(init: Acc, g: (Acc, B) -> Acc): Acc = this.iter.rfold(init, mapFold(this.f, g))

public class MapDoubleEndedIteratorAdapter<Item, B, I : DoubleEndedIterator<I, Item>>(
    public val value: Map<I, (Item) -> B>,
) : DoubleEndedIterator<MapDoubleEndedIteratorAdapter<Item, B, I>, B> {
    public override fun next(): B? = this.value.next()

    public override fun sizeHint(): Pair<Int, Int?> = this.value.sizeHint()

    public override fun nextBack(): B? = this.value.nextBack()
}

public fun <Item, B, I : DoubleEndedIterator<I, Item>> (Map<I, (Item) -> B>).asDoubleEndedIterator(): MapDoubleEndedIteratorAdapter<Item, B, I> = MapDoubleEndedIteratorAdapter<Item, B, I>(this)

public fun <Item, B, I : ExactSizeIterator<I, Item>> (Map<I, (Item) -> B>).len(): Int = this.iter.len()

public fun <Item, B, I : ExactSizeIterator<I, Item>> (Map<I, (Item) -> B>).isEmpty(): Boolean = this.iter.isEmpty()

public class MapTrustedFusedAdapter<I : TrustedFused, F>(
    public val value: Map<I, F>,
) : TrustedFused

public fun <I : TrustedFused, F> Map<I, F>.asTrustedFused(): TrustedFused = MapTrustedFusedAdapter<I, F>(this)

public val Map.Companion.MAY_HAVE_SIDE_EFFECT: Boolean get() = true

public fun <Source, I, F> Map<I, F>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}
