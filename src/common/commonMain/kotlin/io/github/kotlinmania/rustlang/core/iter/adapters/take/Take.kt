// port-lint: source iter/adapters/take.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.take

import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.sources.repeat.Repeat
import io.github.kotlinmania.rustlang.core.iter.sources.repeat.asIterator
import io.github.kotlinmania.rustlang.core.iter.sources.repeatwith.RepeatWith
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.mem.allocateNativeCell
import io.github.kotlinmania.rustlang.core.num.checkedSub
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingSub
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.fromTry
import io.github.kotlinmania.rustlang.core.ops.controlflow.intoTry
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuitResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.option.Option
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * An iterator that only iterates over the first `n` iterations of `iter`.
 *
 * This `class` is created by the [take] method on [Iterator]. See its
 * documentation for more.
 *
 * [take]: Iterator.take
 * [Iterator]: trait.Iterator.html
 */
public open class Take<I>(
    public var iter: I,
    public var n: Int,
) {
    public open fun clone(): Take<I> = Take(iter, n)

    public companion object {
        public fun <I> new(iter: I, n: Int): Take<I> = Take(iter = iter, n = n)
    }
}

public fun <Item, I> Take<I>.next(): Item? where I : Iterator<I, Item> =
    if (this.n != 0) {
        this.n -= 1
        this.iter.next()
    } else {
        null
    }

public fun <Item, I> Take<I>.nth(n: Int): Item? where I : Iterator<I, Item> =
    if (this.n > n) {
        this.n -= n + 1
        this.iter.nth(n)
    } else {
        if (this.n > 0) {
            this.iter.nth(this.n - 1)
            this.n = 0
        }
        null
    }

public fun <Item, I> Take<I>.count(): Int where I : Iterator<I, Item> {
    if (this.n == 0) {
        return 0
    }
    // Advancing consumes the same elements `next` would have yielded,
    // while benefiting from the inner iterator's `advanceBy` fast path.
    return run {
        val matchVal = this.iter.advanceBy(this.n)
        when (matchVal) {
            is Result.Ok<*, *> -> {
                this.n
            }
            is Result.Err<*, *> -> {
                val remaining = matchVal.errValue()
                this.n - remaining.get()
            }
        }
    }
}

public fun <Item, I> Take<I>.sizeHint(): Pair<Int, Int?> where I : Iterator<I, Item> {
    if (this.n == 0) {
        return Pair(0, 0)
    }
    val (lower, upper) = this.iter.sizeHint()
    val lower1 = min(lower, this.n)
    val upper1 =
        when {
            upper != null && upper < this.n -> {
                val x = upper
                x
            }
            else -> this.n
        }
    return Pair(lower1, upper1)
}

public fun <Item, Residual, I, Acc, R> Take<I>.tryFold(init: Acc, fold: (Acc, Item) -> R, branchRFn: (R) -> ControlFlow<Residual, Acc>, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, Item>, R : Try<R, Acc, Residual> {
    fun <Residual, T, Acc, R : Try<R, Acc, Residual>> check(n: RustMutableReference<Int>, fold1: (Acc, T) -> R, innerBranchRFn: (R) -> ControlFlow<Residual, Acc>, innerFromResidualRFn: (Residual) -> R): (Acc, T) -> ControlFlow<R, Acc> {
        val n1 = n
        return { acc, x ->
            (n1).let { targetPlace ->
                var currentValue = targetPlace.read()
                currentValue -= (1)
                targetPlace.write(currentValue)
            }
            val r = fold1(acc, x)
            if ((n1).read() == 0) {
                ControlFlow.Break(r)
            } else {
                ControlFlow.fromTry(r, innerBranchRFn, innerFromResidualRFn)
            }
        }
    }
    return if (this.n == 0) {
        fromOutputRFn(init)
    } else {
        val n = RustMutableReference(allocateNativeCell(this.n, PrimitiveLayouts.USIZE32), PrimitiveLayouts.USIZE32)
        this.iter.tryFold(init, check(n, fold, branchRFn, fromResidualRFn), { wArg0: Acc -> ControlFlow.fromOutput<R, Acc>(wArg0) }, { wArg0: ControlFlow<R, Nothing> -> ControlFlow.fromResidual<R, Acc>(wArg0) }).intoTry(fromOutputRFn)
    }
}

public fun <Item, I, B> Take<I>.fold(init: B, f: (B, Item) -> B): B where I : Iterator<I, Item> = this.specFold(init, f)

public fun <Item, I> Take<I>.forEach(f: (Item) -> Unit) where I : Iterator<I, Item> {
    this.specForEach(f)
}

public fun <Item, I> Take<I>.advanceBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> where I : Iterator<I, Item> {
    val min = this.n.min(n)
    val rem1 =
        run {
            val matchVal = this.iter.advanceBy(min)
            when (matchVal) {
                is Result.Ok<*, *> -> {
                    0
                }
                is Result.Err<*, *> -> {
                    val rem = matchVal.errValue()
                    rem.get()
                }
            }
        }
    val advanced = min - rem1
    this.n -= advanced
    return run {
        val optRecv0 = NonZero.new<NonZeroUsizeInner, Int>(n - advanced)
        val optDefault0 = Result.Ok<Unit, NonZero<Int, NonZeroUsizeInner>>(Unit)
        if (optRecv0 != null) optRecv0.let({ Result.Err<Unit, NonZero<Int, NonZeroUsizeInner>>(it) }) else optDefault0
    }
}

public class TakeIteratorAdapter<Item, I>(
    public val value: Take<I>,
) : Iterator<TakeIteratorAdapter<Item, I>, Item> where I : Iterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Int, Int?> = this.value.sizeHint()
}

public fun <Item, I> Take<I>.asIterator(): TakeIteratorAdapter<Item, I> where I : Iterator<I, Item> = TakeIteratorAdapter<Item, I>(this)

public fun <Source, I> Take<I>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}

public fun <Item, I> Take<I>.nextBack(): Item? where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> =
    if (this.n == 0) {
        null
    } else {
        val n = this.n
        this.n -= 1
        this.iter.nthBack(this.iter.len().saturatingSub(n))
    }

public fun <Item, I> Take<I>.nthBack(n: Int): Item? where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    val len = this.iter.len()
    return if (this.n > n) {
        val m = len.saturatingSub(this.n) + n
        this.n -= n + 1
        this.iter.nthBack(m)
    } else {
        if (len > 0) {
            this.iter.nthBack(len - 1)
        }
        null
    }
}

public fun <Item, Residual, I, Acc, R> Take<I>.tryRfold(init: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item>, R : Try<R, Acc, Residual> =
    if (this.n == 0) {
        fromOutputRFn(init)
    } else {
        val len = this.iter.len()
        if (len > this.n && this.iter.nthBack(len - this.n - 1) == null) {
            fromOutputRFn(init)
        } else {
            this.iter.tryRfold(init, fold, fromOutputRFn, fromResidualRFn)
        }
    }

public fun <Item, I, Acc> Take<I>.rfold(init: Acc, fold: (Acc, Item) -> Acc): Acc where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> =
    if (this.n == 0) {
        init
    } else {
        val len = this.iter.len()
        if (len > this.n && this.iter.nthBack(len - this.n - 1) == null) {
            init
        } else {
            this.iter.rfold(init, fold)
        }
    }

public fun <Item, I> Take<I>.advanceBackBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    // The amount by which the inner iterator needs to be shortened for it to be
    // at most as long as the take() amount.
    val trimInner = this.iter.len().saturatingSub(this.n)
    // The amount we need to advance inner to fulfill the caller's request.
    // take(), advanceBy() and len() all can be at most Int, so we don't have to worry
    // about having to advance more than usize.Max here.
    val advanceBy = trimInner.saturatingAdd(n)
    val remainder =
        run {
            val matchVal = this.iter.advanceBackBy(advanceBy)
            when (matchVal) {
                is Result.Ok<*, *> -> {
                    0
                }
                is Result.Err<*, *> -> {
                    val rem = matchVal.errValue()
                    rem.get()
                }
            }
        }
    val advancedByInner = advanceBy - remainder
    val advancedBy = advancedByInner - trimInner
    this.n -= advancedBy
    return run {
        val optRecv1 = NonZero.new<NonZeroUsizeInner, Int>(n - advancedBy)
        val optDefault1 = Result.Ok<Unit, NonZero<Int, NonZeroUsizeInner>>(Unit)
        if (optRecv1 != null) optRecv1.let({ Result.Err<Unit, NonZero<Int, NonZeroUsizeInner>>(it) }) else optDefault1
    }
}

public class TakeDoubleEndedIteratorAdapter<Item, I>(
    public val value: Take<I>,
) : DoubleEndedIterator<TakeDoubleEndedIteratorAdapter<Item, I>, Item> where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Int, Int?> = this.value.sizeHint()

    public override fun nextBack(): Item? = this.value.nextBack()
}

public fun <Item, I> Take<I>.asDoubleEndedIterator(): TakeDoubleEndedIteratorAdapter<Item, I> where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = TakeDoubleEndedIteratorAdapter<Item, I>(this)

public class TakeTrustedFusedAdapter<I : TrustedFused>(
    public val value: Take<I>,
) : TrustedFused

public fun <I : TrustedFused> Take<I>.asTrustedFused(): TrustedFused = TakeTrustedFusedAdapter<I>(this)

public interface SpecTake<T : SpecTake<T, Item>, Item> : Iterator<T, Item> {
    public fun <B> specFold(init: B, f: (B, Item) -> B): B

    public fun specForEach(f: (Item) -> Unit)
}

public fun <Item, I : Iterator<I, Item>, B> Take<I>.specFold(init: B, f: (B, Item) -> B): B = this.tryFold(init, NeverShortCircuit.wrapMut2(f), { wArg0 -> wArg0.branch() }, { wArg0: B -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<B>(wArg0) }).value

public fun <Item, I : Iterator<I, Item>> Take<I>.specForEach(f: (Item) -> Unit) {
    // The default implementation would use a unit accumulator, so we can
    // avoid a stateful closure by folding over the remaining number
    // of items we wish to return instead.
    fun <Item> check(action: (Item) -> Unit): (Int, Item) -> Int? =
        { more, x ->
            action(x)
            more.checkedSub(1)
        }
    val remaining = this.n
    if (remaining > 0) {
        this.iter.tryFold(remaining - 1, { wAcc, wItem -> check(f)(wAcc, wItem)?.let { Option.Some(it) } ?: Option.None() }, { wArg0: Int -> Option.fromOutput(wArg0) }, { wArg0: Option<Nothing> -> Option.fromResidual<Int>(wArg0) })
    }
}

@kotlin.jvm.JvmName("TakeNextBackOverload2")
public fun <T : Clone<T>> Take<Repeat<T>>.nextBack(): T? =
    run {
        val adapted2 = Take(this.iter.asIterator(), this.n)
        try {
            adapted2.next()
        } finally {
            this.n = adapted2.n
        }
    }

@kotlin.jvm.JvmName("TakeNthBackOverload2")
public fun <T : Clone<T>> Take<Repeat<T>>.nthBack(n: Int): T? =
    run {
        val adapted3 = Take(this.iter.asIterator(), this.n)
        try {
            adapted3.nth(n)
        } finally {
            this.n = adapted3.n
        }
    }

public fun <Residual, T : Clone<T>, Acc, R> Take<Repeat<T>>.tryRfold(init: Acc, fold: (Acc, T) -> R, branchRFn: (R) -> ControlFlow<Residual, Acc>, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> =
    run {
        val adapted4 = Take(this.iter.asIterator(), this.n)
        try {
            adapted4.tryFold(init, fold, branchRFn, fromOutputRFn, fromResidualRFn)
        } finally {
            this.n = adapted4.n
        }
    }

@kotlin.jvm.JvmName("TakeRfoldOverload2")
public fun <T : Clone<T>, Acc> Take<Repeat<T>>.rfold(init: Acc, fold: (Acc, T) -> Acc): Acc =
    run {
        val adapted5 = Take(this.iter.asIterator(), this.n)
        try {
            adapted5.fold(init, fold)
        } finally {
            this.n = adapted5.n
        }
    }

@kotlin.jvm.JvmName("TakeAdvanceBackByOverload2")
public fun <T : Clone<T>> Take<Repeat<T>>.advanceBackBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> =
    run {
        val adapted6 = Take(this.iter.asIterator(), this.n)
        try {
            adapted6.advanceBy(n)
        } finally {
            this.n = adapted6.n
        }
    }

// Note: It may be tempting to impl DoubleEndedIterator for Take<RepeatWith>.
// One must fight that temptation since such implementation wouldn’t be correct
// because we have no way to return value of nth invocation of repeater followed
// by n-1st without remembering all results.
public fun <T : Clone<T>> Take<Repeat<T>>.len(): Int = this.n

@kotlin.jvm.JvmName("TakeLenOverload2")
public fun <A> (Take<RepeatWith<() -> A>>).len(): Int = this.n
