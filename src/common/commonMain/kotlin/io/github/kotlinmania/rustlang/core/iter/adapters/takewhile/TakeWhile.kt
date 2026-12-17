// port-lint: source iter/adapters/take_while.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.takewhile

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.mem.allocateNativeCell
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.fromTry
import io.github.kotlinmania.rustlang.core.ops.controlflow.intoTry
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuitResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator that only accepts elements while `predicate` returns `true`.
 *
 * This `class` is created by the [takeWhile] method on [Iterator]. See its
 * documentation for more.
 *
 * [takeWhile]: Iterator.takeWhile
 * [Iterator]: trait.Iterator.html
 */
public open class TakeWhile<I, P>(
    public var iter: I,
    public var flag: Boolean,
    public var predicate: P,
) {
    public open fun clone(): TakeWhile<I, P> = TakeWhile(iter, flag, predicate)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "TakeWhile").field("iter", this.iter).field("flag", this.flag).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <I, P> new(iter: I, predicate: P): TakeWhile<I, P> = TakeWhile(iter = iter, flag = false, predicate = predicate)
    }
}

public fun <Item, I : Iterator<I, Item>> (TakeWhile<I, (Item) -> Boolean>).next(): Item? {
    return if (this.flag) {
        null
    } else {
        val x = (this.iter.next() ?: return null)
        if ((this.predicate)(x)) {
            x
        } else {
            this.flag = true
            null
        }
    }
}

public fun <Item, I : Iterator<I, Item>> (TakeWhile<I, (Item) -> Boolean>).sizeHint(): Pair<Usize, Usize?> =
    if (this.flag) {
        Pair(Usize.ZERO, Usize.ZERO)
    } else {
        val (_, upper) = this.iter.sizeHint()
        Pair(Usize.ZERO, upper)
        // can't know a lower bound, due to the predicate
    }

public fun <Item, Residual, I : Iterator<I, Item>, Acc, R> (TakeWhile<I, (Item) -> Boolean>).tryFold(init: Acc, fold: (Acc, Item) -> R, branchRFn: (R) -> ControlFlow<Residual, Acc>, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    fun <Residual, T, Acc, R : Try<R, Acc, Residual>> check(flag: RustMutableReference<Boolean>, p: (T) -> Boolean, fold1: (Acc, T) -> R, innerBranchRFn: (R) -> ControlFlow<Residual, Acc>, innerFromOutputRFn: (Acc) -> R, innerFromResidualRFn: (Residual) -> R): (Acc, T) -> ControlFlow<R, Acc> {
        val flag1 = flag
        return { acc, x ->
            if (p(x)) {
                ControlFlow.fromTry(fold1(acc, x), innerBranchRFn, innerFromResidualRFn)
            } else {
                (flag1).write(true)
                ControlFlow.Break(innerFromOutputRFn(acc))
            }
        }
    }
    return if (this.flag) {
        fromOutputRFn(init)
    } else {
        val flag = RustMutableReference(allocateNativeCell(this.flag, PrimitiveLayouts.BOOL), PrimitiveLayouts.BOOL)
        val p = this.predicate
        this.iter.tryFold(init, check(flag, p, fold, branchRFn, fromOutputRFn, fromResidualRFn), { wArg0: Acc -> ControlFlow.fromOutput<R, Acc>(wArg0) }, { wArg0: ControlFlow<R, Nothing> -> ControlFlow.fromResidual<R, Acc>(wArg0) }).intoTry(fromOutputRFn)
    }
}

public fun <Item, I : Iterator<I, Item>, Aaa> (TakeWhile<I, (Item) -> Boolean>).fold(init: Aaa, fold: (Aaa, Item) -> Aaa): Aaa = this.tryFold(init, NeverShortCircuit.wrapMut2(fold), { wArg0 -> wArg0.branch() }, { wArg0: Aaa -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<Aaa>(wArg0) }).value

public class TakeWhileIteratorAdapter<Item, I : Iterator<I, Item>>(
    public val value: TakeWhile<I, (Item) -> Boolean>,
) : Iterator<TakeWhileIteratorAdapter<Item, I>, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I : Iterator<I, Item>> (TakeWhile<I, (Item) -> Boolean>).asIterator(): TakeWhileIteratorAdapter<Item, I> = TakeWhileIteratorAdapter<Item, I>(this)

public class TakeWhileTrustedFusedAdapter<I : TrustedFused, P>(
    public val value: TakeWhile<I, P>,
) : TrustedFused

public fun <I : TrustedFused, P> TakeWhile<I, P>.asTrustedFused(): TrustedFused = TakeWhileTrustedFusedAdapter<I, P>(this)

public fun <Source, P, I> TakeWhile<I, P>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}
