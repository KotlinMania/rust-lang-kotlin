// port-lint: source iter/adapters/map_while.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.mapwhile

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.fromTry
import io.github.kotlinmania.rustlang.core.ops.controlflow.intoTry
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuitResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator that only accepts elements while `predicate` returns `Some(_)`.
 *
 * This `class` is created by the [mapWhile] method on [Iterator]. See its
 * documentation for more.
 *
 * [mapWhile]: Iterator.mapWhile
 * [Iterator]: trait.Iterator.html
 */
public open class MapWhile<I, P>(
    public var iter: I,
    public var predicate: P,
) {
    public open fun clone(): MapWhile<I, P> = MapWhile(iter, predicate)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "MapWhile").field("iter", this.iter).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <I, P> new(iter: I, predicate: P): MapWhile<I, P> = MapWhile(iter = iter, predicate = predicate)
    }
}

public fun <Item, B, I : Iterator<I, Item>> (MapWhile<I, (Item) -> B?>).next(): B? {
    val x = (this.iter.next() ?: return null)
    return (this.predicate)(x)
}

public fun <Item, B, I : Iterator<I, Item>> (MapWhile<I, (Item) -> B?>).sizeHint(): Pair<Usize, Usize?> {
    val (_, upper) = this.iter.sizeHint()
    return Pair(Usize.ZERO, upper)
    // can't know a lower bound, due to the predicate
}

public fun <Item, Residual, B, I : Iterator<I, Item>, Acc, R> (MapWhile<I, (Item) -> B?>).tryFold(init: Acc, fold: (Acc, B) -> R, branchRFn: (R) -> ControlFlow<Residual, Acc>, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    val iter = this.iter
    val predicate = this.predicate
    return iter
        .tryFold(init, { acc, x ->
            when (val matchVal = predicate(x)) {
                null -> ControlFlow.Break(fromOutputRFn(acc))
                else -> {
                    val item = matchVal
                    ControlFlow.fromTry(fold(acc, item), branchRFn, fromResidualRFn)
                }
            }
        }, { wArg0: Acc -> ControlFlow.fromOutput<R, Acc>(wArg0) }, { wArg0: ControlFlow<R, Nothing> -> ControlFlow.fromResidual<R, Acc>(wArg0) })
        .intoTry(fromOutputRFn)
}

public fun <Item, B, I : Iterator<I, Item>, Aaa> (MapWhile<I, (Item) -> B?>).fold(init: Aaa, fold: (Aaa, B) -> Aaa): Aaa = this.tryFold(init, NeverShortCircuit.wrapMut2(fold), { wArg0 -> wArg0.branch() }, { wArg0: Aaa -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<Aaa>(wArg0) }).value

public class MapWhileIteratorAdapter<Item, B, I : Iterator<I, Item>>(
    public val value: MapWhile<I, (Item) -> B?>,
) : Iterator<MapWhileIteratorAdapter<Item, B, I>, B> {
    public override fun next(): B? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, B, I : Iterator<I, Item>> (MapWhile<I, (Item) -> B?>).asIterator(): MapWhileIteratorAdapter<Item, B, I> = MapWhileIteratorAdapter<Item, B, I>(this)

public fun <Source, I, P> MapWhile<I, P>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}
