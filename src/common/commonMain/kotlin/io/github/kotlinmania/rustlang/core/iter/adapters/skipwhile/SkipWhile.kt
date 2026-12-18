// port-lint: source iter/adapters/skip_while.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.skipwhile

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
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator that rejects elements while `predicate` returns `true`.
 *
 * This `class` is created by the [skipWhile] method on [Iterator]. See its
 * documentation for more.
 *
 * [skipWhile]: Iterator.skipWhile
 * [Iterator]: trait.Iterator.html
 */
public open class SkipWhile<I, P>(
    public var iter: I,
    public var flag: Boolean,
    public var predicate: P,
) {
    public open fun clone(): SkipWhile<I, P> = SkipWhile(iter, flag, predicate)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "SkipWhile").field("iter", this.iter).field("flag", this.flag).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <I, P> new(iter: I, predicate: P): SkipWhile<I, P> = SkipWhile(iter = iter, flag = false, predicate = predicate)
    }
}

public fun <Item, I : Iterator<I, Item>> (SkipWhile<I, (Item) -> Boolean>).next(): Item? {
    fun <T> check(flag: RustMutableReference<Boolean>, pred: (T) -> Boolean): (T) -> Boolean {
        val flag1 = flag
        return { x ->
            if ((flag1).read() || !pred(x)) {
                (flag1).write(true)
                true
            } else {
                false
            }
        }
    }
    val flag = RustMutableReference(allocateNativeCell(this.flag, PrimitiveLayouts.BOOL), PrimitiveLayouts.BOOL)
    val pred = this.predicate
    return this.iter.find(check(flag, pred))
}

public fun <Item, I : Iterator<I, Item>> (SkipWhile<I, (Item) -> Boolean>).sizeHint(): Pair<Usize, Usize?> {
    val (_, upper) = this.iter.sizeHint()
    return Pair(Usize.ZERO, upper)
    // can't know a lower bound, due to the predicate
}

public fun <Item, Residual, I : Iterator<I, Item>, Acc, R> (SkipWhile<I, (Item) -> Boolean>).tryFold(init: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var init1 = init
    if (!this.flag) {
        when (val matchVal = this.next()) {
            null -> {
                return fromOutputRFn(init1)
            }
            else -> {
                val v = matchVal
                init1 =
                    when (val tryBranch = fold(init1, v).branch()) {
                        is ControlFlow.Continue -> tryBranch.value
                        is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                    }
            }
        }
    }
    return this.iter.tryFold(init1, fold, fromOutputRFn, fromResidualRFn)
}

public fun <Item, I : Iterator<I, Item>, Acc> (SkipWhile<I, (Item) -> Boolean>).fold(init: Acc, fold: (Acc, Item) -> Acc): Acc {
    var init1 = init
    if (!this.flag) {
        when (val matchVal = this.next()) {
            null -> {
                return init1
            }
            else -> {
                val v = matchVal
                init1 = fold(init1, v)
            }
        }
    }
    return this.iter.fold(init1, fold)
}

public class SkipWhileIteratorAdapter<Item, I : Iterator<I, Item>>(
    public val value: SkipWhile<I, (Item) -> Boolean>,
) : Iterator<SkipWhileIteratorAdapter<Item, I>, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I : Iterator<I, Item>> (SkipWhile<I, (Item) -> Boolean>).asIterator(): SkipWhileIteratorAdapter<Item, I> = SkipWhileIteratorAdapter<Item, I>(this)

public class SkipWhileTrustedFusedAdapter<I : TrustedFused, P>(
    public val value: SkipWhile<I, P>,
) : TrustedFused

public fun <I : TrustedFused, P> SkipWhile<I, P>.asTrustedFused(): TrustedFused = SkipWhileTrustedFusedAdapter<I, P>(this)

public fun <Source, P, I> SkipWhile<I, P>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}
