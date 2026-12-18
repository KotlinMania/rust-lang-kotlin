// port-lint: source iter/adapters/scan.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.scan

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
 * An iterator to maintain state while iterating another iterator.
 *
 * This `class` is created by the [scan] method on [Iterator]. See its
 * documentation for more.
 *
 * [scan]: Iterator.scan
 * [Iterator]: trait.Iterator.html
 */
public open class Scan<I, St, F>(
    public var iter: I,
    public var f: F,
    public var state: St,
) {
    public open fun clone(): Scan<I, St, F> = Scan(iter, f, state)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "Scan").field("iter", this.iter).field("state", this.state).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <I, St, F> new(iter: I, state: St, f: F): Scan<I, St, F> = Scan(iter = iter, state = state, f = f)
    }
}

public fun <Item, B, I, St> (Scan<I, St, (St, Item) -> B?>).next(): B? where I : Iterator<I, Item> {
    val a = (this.iter.next() ?: return null)
    return (this.f)(this.state, a)
}

public fun <Item, B, I, St> (Scan<I, St, (St, Item) -> B?>).sizeHint(): Pair<Usize, Usize?> where I : Iterator<I, Item> {
    val (_, upper) = this.iter.sizeHint()
    return Pair(Usize.ZERO, upper)
    // can't know a lower bound, due to the scan function
}

public fun <Item, Residual, B, I, St, Acc, R> (Scan<I, St, (St, Item) -> B?>).tryFold(init: Acc, fold: (Acc, B) -> R, branchRFn: (R) -> ControlFlow<Residual, Acc>, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, Item>, R : Try<R, Acc, Residual> {
    fun <Residual, T, St, B, Acc, R : Try<R, Acc, Residual>> scan(state: St, f: (St, T) -> B?, fold1: (Acc, B) -> R, innerBranchRFn: (R) -> ControlFlow<Residual, Acc>, innerFromOutputRFn: (Acc) -> R, innerFromResidualRFn: (Residual) -> R): (Acc, T) -> ControlFlow<R, Acc> =
        { acc, x ->
            when (val matchVal = f(state, x)) {
                null -> ControlFlow.Break(innerFromOutputRFn(acc))
                else -> {
                    val x1 = matchVal
                    ControlFlow.fromTry(fold1(acc, x1), innerBranchRFn, innerFromResidualRFn)
                }
            }
        }
    val state = this.state
    val f = this.f
    return this.iter.tryFold(init, scan(state, f, fold, branchRFn, fromOutputRFn, fromResidualRFn), { wArg0: Acc -> ControlFlow.fromOutput<R, Acc>(wArg0) }, { wArg0: ControlFlow<R, Nothing> -> ControlFlow.fromResidual<R, Acc>(wArg0) }).intoTry(fromOutputRFn)
}

public fun <Item, B, I, St, Aaa> (Scan<I, St, (St, Item) -> B?>).fold(init: Aaa, fold: (Aaa, B) -> Aaa): Aaa where I : Iterator<I, Item> = this.tryFold(init, NeverShortCircuit.wrapMut2(fold), { wArg0 -> wArg0.branch() }, { wArg0: Aaa -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<Aaa>(wArg0) }).value

public class ScanIteratorAdapter<Item, B, I, St>(
    public val value: Scan<I, St, (St, Item) -> B?>,
) : Iterator<ScanIteratorAdapter<Item, B, I, St>, B> where I : Iterator<I, Item> {
    public override fun next(): B? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, B, I, St> (Scan<I, St, (St, Item) -> B?>).asIterator(): ScanIteratorAdapter<Item, B, I, St> where I : Iterator<I, Item> = ScanIteratorAdapter<Item, B, I, St>(this)

public fun <Source, St, F, I> Scan<I, St, F>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}
