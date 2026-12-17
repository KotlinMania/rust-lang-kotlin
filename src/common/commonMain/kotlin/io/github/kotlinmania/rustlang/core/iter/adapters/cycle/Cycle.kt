// port-lint: source iter/adapters/cycle.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.cycle

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator that repeats endlessly.
 *
 * This `class` is created by the [cycle] method on [Iterator]. See its
 * documentation for more.
 *
 * [cycle]: Iterator.cycle
 * [Iterator]: trait.Iterator.html
 */
public open class Cycle<I>(
    public var orig: I,
    public var iter: I,
) {
    public open fun clone(): Cycle<I> = Cycle(orig, iter)

    public companion object {
        public fun <I : Clone<I>> new(iter: I, cloneIFn: (I) -> I = { it }): Cycle<I> = Cycle(orig = cloneIFn(iter), iter = iter)
    }
}

public fun <Item, I> Cycle<I>.next(): Item? where I : Clone<I>, I : Iterator<I, Item> =
    when (val matchVal = this.iter.next()) {
        null -> {
            this.iter = this.orig.clone()
            this.iter.next()
        }
        else -> {
            val y = matchVal
            y
        }
    }

public fun <Item, I> Cycle<I>.sizeHint(): Pair<Usize, Usize?> where I : Clone<I>, I : Iterator<I, Item> {
    // the cycle iterator is either empty or infinite
    return run {
        val matchVal = this.orig.sizeHint()
        when {
            matchVal.first == Usize.ZERO && matchVal.second != null && matchVal.second == Usize.ZERO -> {
                val sz = matchVal
                sz
            }
            matchVal.first == Usize.ZERO -> Pair(Usize.ZERO, null)
            else -> Pair(Usize.MAX, null)
        }
    }
}

public fun <Item, Residual, I, Acc, R> Cycle<I>.tryFold(acc: Acc, f: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Clone<I>, I : Iterator<I, Item>, R : Try<R, Acc, Residual> {
    var acc1 = acc
    // fully iterate the current iterator. this is necessary because
    // `self.iter` may be empty even when `self.orig` isn't
    acc1 =
        when (val tryBranch = this.iter.tryFold(acc1, f, fromOutputRFn, fromResidualRFn).branch()) {
            is ControlFlow.Continue -> tryBranch.value
            is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
        }
    this.iter = this.orig.clone()
    // complete a full cycle, keeping track of whether the cycled
    // iterator is empty or not. we need to return early in case
    // of an empty iterator to prevent an infinite loop
    var isEmpty = true
    acc1 =
        when (
            val tryBranch =
                this.iter
                    .tryFold(acc1, { acc2, x ->
                        isEmpty = false
                        f(acc2, x)
                    }, fromOutputRFn, fromResidualRFn)
                    .branch()
        ) {
            is ControlFlow.Continue -> tryBranch.value
            is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
        }
    if (isEmpty) {
        return fromOutputRFn(acc1)
    }
    while (true) {
        this.iter = this.orig.clone()
        acc1 =
            when (val tryBranch = this.iter.tryFold(acc1, f, fromOutputRFn, fromResidualRFn).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
}

public fun <Item, I> Cycle<I>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : Clone<I>, I : Iterator<I, Item> {
    val n1 = n
    var n2 =
        run {
            val matchVal = this.iter.advanceBy(n1)
            when (matchVal) {
                is Result.Ok<*, *> -> {
                    return Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                }
                is Result.Err<*, *> -> {
                    val rem = matchVal.errValue()
                    rem.get()
                }
            }
        }
    while (n2 > Usize.ZERO) {
        this.iter = this.orig.clone()
        n2 =
            run {
                val matchVal1 = this.iter.advanceBy(n2)
                when {
                    matchVal1 is Result.Ok<*, *> -> {
                        return Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                    }
                    matchVal1 is Result.Err<*, *> && matchVal1.errValue().get() == n2 -> {
                        val e = matchVal1
                        return e
                    }
                    else -> {
                        val rem1 = matchVal1.errValue()
                        rem1.get()
                    }
                }
            }
    }
    return run {
        val optRecv0 = NonZero.new<NonZeroUsizeInner, Usize>(n2)
        val optDefault0 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        if (optRecv0 != null) optRecv0.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) }) else optDefault0
    }
}

public class CycleIteratorAdapter<Item, I>(
    public val value: Cycle<I>,
) : Iterator<CycleIteratorAdapter<Item, I>, Item> where I : Clone<I>, I : Iterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I> Cycle<I>.asIterator(): CycleIteratorAdapter<Item, I> where I : Clone<I>, I : Iterator<I, Item> = CycleIteratorAdapter<Item, I>(this)
