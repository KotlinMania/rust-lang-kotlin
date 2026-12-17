// port-lint: source iter/adapters/step_by.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.stepby

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.convert.num.tryFrom
import io.github.kotlinmania.rustlang.core.iter.sources.fromfn.asIterator
import io.github.kotlinmania.rustlang.core.iter.sources.fromfn.fromFn
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.num.checkedMul
import io.github.kotlinmania.rustlang.core.num.divCeil
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingMul
import io.github.kotlinmania.rustlang.core.num.wrappingAdd
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.range.iter.RangeIter
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * An iterator for stepping iterators by a custom amount.
 *
 * This `class` is created by the [stepBy] method on [Iterator]. See
 * its documentation for more.
 *
 * [stepBy]: Iterator.stepBy
 * [Iterator]: trait.Iterator.html
 */
public open class StepBy<I>(
    /**
     * This field is guaranteed to be preprocessed by the specialized `SpecRangeSetup.setup`
     * in the constructor.
     * For most iterators that processing is a no-op, but for Range<(integer)> types it is lossy
     * which means the inner iterator cannot be returned to user code.
     * Additionally this type-dependent preprocessing means specialized implementations
     * cannot be used interchangeably.
     */
    public var iter: I,
    /**
     * This field is `step - 1`, aka the correct amount to pass to `nth` when iterating.
     * It MUST NOT be `Usize.MAX`, as `unchecked` code depends on being able to add one
     * without the risk of overflow.  (This is important so that length calculations
     * don't need to check for division-by-zero, for example.)
     */
    public var stepMinusOne: Usize,
    public var firstTake: Boolean,
) {
    public open fun clone(): StepBy<I> = StepBy(iter, stepMinusOne, firstTake)

    /**
     * The `step` that was originally passed to `Iterator.stepBy(step)`,
     * aka `self.stepMinusOne + 1`.
     */
    public open fun originalStep(): NonZero<Usize, NonZeroUsizeInner> {
        // SAFETY: By type invariant, `stepMinusOne` cannot be `MAX`, which
        // means the addition cannot overflow and the result cannot be zero.
        return NonZero.newUnchecked<NonZeroUsizeInner, Usize>(this.stepMinusOne + Usize.ONE)
    }

    public companion object {
        public fun <I> new(iter: I, step: Usize, setupIFn: (I, Usize) -> I = { wArg0, _ -> wArg0 }): StepBy<I> {
            check(step != Usize.ZERO)
            val iter1 = setupIFn(iter, step)
            return StepBy(iter = iter1, stepMinusOne = step - Usize.ONE, firstTake = true)
        }
    }
}

public fun <Item, I> StepBy<I>.next(): Item? where I : Iterator<I, Item> = this.specNext()

public fun <Item, I> StepBy<I>.sizeHint(): Pair<Usize, Usize?> where I : Iterator<I, Item> = this.specSizeHint()

public fun <Item, I> StepBy<I>.nth(n: Usize): Item? where I : Iterator<I, Item> = this.specNth(n)

public fun <Item, Residual, I, Acc, R> StepBy<I>.tryFold(acc: Acc, f: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, Item>, R : Try<R, Acc, Residual> = this.specTryFold(acc, f, fromOutputRFn, fromResidualRFn)

public fun <Item, I, Acc> StepBy<I>.fold(acc: Acc, f: (Acc, Item) -> Acc): Acc where I : Iterator<I, Item> = this.specFold(acc, f)

public class StepByIteratorAdapter<Item, I>(
    public val value: StepBy<I>,
) : Iterator<StepByIteratorAdapter<Item, I>, Item> where I : Iterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I> StepBy<I>.asIterator(): StepByIteratorAdapter<Item, I> where I : Iterator<I, Item> = StepByIteratorAdapter<Item, I>(this)

// The zero-based index starting from the end of the iterator of the
// last element. Used in the `DoubleEndedIterator` implementation.
public fun <Item, I> StepBy<I>.nextBackIndex(): Usize where I : ExactSizeIterator<I, Item> {
    val rem = this.iter.len() % this.originalStep().get()
    return if (this.firstTake) {
        if (rem == Usize.ZERO) {
            this.stepMinusOne
        } else {
            rem - Usize.ONE
        }
    } else {
        rem
    }
}

public fun <Item, I> StepBy<I>.nextBack(): Item? where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = this.specNextBack()

public fun <Item, I> StepBy<I>.nthBack(n: Usize): Item? where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = this.specNthBack(n)

public fun <Item, Residual, I, Acc, R> StepBy<I>.tryRfold(init: Acc, f: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item>, R : Try<R, Acc, Residual> = this.specTryRfold(init, f, fromOutputRFn, fromResidualRFn)

public fun <Item, I, Acc> StepBy<I>.rfold(init: Acc, f: (Acc, Item) -> Acc): Acc where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = this.specRfold(init, f)

public class StepByDoubleEndedIteratorAdapter<Item, I>(
    public val value: StepBy<I>,
) : DoubleEndedIterator<StepByDoubleEndedIteratorAdapter<Item, I>, Item> where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): Item? = this.value.nextBack()
}

public fun <Item, I> StepBy<I>.asDoubleEndedIterator(): StepByDoubleEndedIteratorAdapter<Item, I> where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = StepByDoubleEndedIteratorAdapter<Item, I>(this)

// StepBy can only make the iterator shorter, so the len will still fit.

// StepBy stops yielding items once the underlying iterator does, so it is fused
// whenever the underlying iterator is fused.

// SAFETY: This adapter is shortening. TrustedLen requires the upper bound to be calculated correctly.
// These requirements can only be satisfied when the upper bound of the inner iterator's upper
// bound is never `None`. I: TrustedRandomAccess happens to provide this guarantee while
// I: TrustedLen would not.
// This also covers the Range specializations since the ranges also implement TRA

public interface SpecRangeSetup<T> {
    public fun setup(inner: T, step: Usize): T
}

public fun <T> specRangeSetupSetupT(inner: T, step: Usize): T = inner

/**
 * Specialization trait to optimize `StepBy<Range<( integer ) >>` iteration.
 *
 * # Safety
 *
 * Technically this is safe to implement (look ma, no unchecked!), but in reality
 * a lot of unchecked code relies on ranges over integers being correct.
 *
 * For correctness *all* public StepBy methods must be specialized
 * because `setup` drastically alters the meaning of the struct fields so that mixing
 * different implementations would lead to incorrect results.
 */
public interface StepByImpl<I, Item> {
    public fun specNext(): Item?

    public fun specSizeHint(): Pair<Usize, Usize?>

    public fun specNth(n: Usize): Item?

    public fun <Residual, Acc, R> specTryFold(acc: Acc, f: (Acc, Item) -> R): R where R : Try<R, Acc, Residual>

    public fun <Acc> specFold(acc: Acc, f: (Acc, Item) -> Acc): Acc
}

/**
 * Specialization trait for double-ended iteration.
 *
 * See also: `StepByImpl`
 *
 * # Safety
 *
 * The specializations must be implemented together with `StepByImpl`
 * where applicable. I.e. if `StepBy` does support backwards iteration
 * for a given iterator and that is specialized for forward iteration then
 * it must also be specialized for backwards iteration.
 */
public interface StepByBackImpl<I, Item> {
    public fun specNextBack(): Item?

    public fun specNthBack(n: Usize): Item?

    public fun <Residual, Acc, R> specTryRfold(init: Acc, f: (Acc, Item) -> R): R where R : Try<R, Acc, Residual>

    public fun <Acc> specRfold(init: Acc, f: (Acc, Item) -> Acc): Acc
}

public fun <Item, I : Iterator<I, Item>> StepBy<I>.specNext(): Item? {
    val stepSize =
        if (this.firstTake) {
            Usize.ZERO
        } else {
            this.stepMinusOne
        }
    this.firstTake = false
    return this.iter.nth(stepSize)
}

public fun <Item, I : Iterator<I, Item>> StepBy<I>.specSizeHint(): Pair<Usize, Usize?> {
    fun firstSize(step: NonZero<Usize, NonZeroUsizeInner>): (Usize) -> Usize =
        { n ->
            if (n == Usize.ZERO) {
                Usize.ZERO
            } else {
                Usize.ONE + (n - Usize.ONE) / step.get()
            }
        }
    fun otherSize(step: NonZero<Usize, NonZeroUsizeInner>): (Usize) -> Usize = { n -> n / step.get() }
    val (low, high) = this.iter.sizeHint()
    return if (this.firstTake) {
        val f = firstSize(this.originalStep())
        Pair(f(low), high?.let(f))
    } else {
        val f1 = otherSize(this.originalStep())
        Pair(f1(low), high?.let(f1))
    }
}

public fun <Item, I : Iterator<I, Item>> StepBy<I>.specNth(n: Usize): Item? {
    var n1 = n
    if (this.firstTake) {
        this.firstTake = false
        val first = (this.iter.next() ?: return null)
        if (n1 == Usize.ZERO) {
            return first
        }
        n1 -= Usize.ONE
    }
    // n and self.stepMinusOne are indices, we need to add 1 to get the amount of elements
    // When calling `.nth`, we need to subtract 1 again to convert back to an index
    var step = this.originalStep().get()
    // n + 1 could overflow
    // thus, if n is usize.Max, instead of adding one, we call .nth(step)
    if (n1 == Usize.MAX) {
        (this.iter.nth(step - Usize.ONE) ?: return null)
    } else {
        n1 += Usize.ONE
    }
    // overflow handling
    while (true) {
        val mul = n1.checkedMul(step)
        if (mul != null) {
            return this.iter.nth(mul - Usize.ONE)
        }
        val divN = Usize.MAX / n1
        val divStep = Usize.MAX / step
        val nthN = divN * n1
        val nthStep = divStep * step
        val nth =
            if (nthN > nthStep) {
                step -= divN
                nthN
            } else {
                n1 -= divStep
                nthStep
            }
        (this.iter.nth(nth - Usize.ONE) ?: return null)
    }
}

public fun <Item, Residual, I : Iterator<I, Item>, Acc, R> StepBy<I>.specTryFold(acc: Acc, f: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var acc1 = acc
    fun <Item, I : Iterator<I, Item>> nth(iter: I, stepMinusOne: Usize): () -> Item? = { iter.nth(stepMinusOne) }
    if (this.firstTake) {
        this.firstTake = false
        when (val matchVal = this.iter.next()) {
            null -> {
                return fromOutputRFn(acc1)
            }
            else -> {
                val x = matchVal
                acc1 =
                    when (val tryBranch = f(acc1, x).branch()) {
                        is ControlFlow.Continue -> tryBranch.value
                        is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                    }
            }
        }
    }
    return fromFn(nth(this.iter, this.stepMinusOne)).asIterator().tryFold(acc1, f, fromOutputRFn, fromResidualRFn)
}

public fun <Item, I : Iterator<I, Item>, Acc> StepBy<I>.specFold(acc: Acc, f: (Acc, Item) -> Acc): Acc {
    var acc1 = acc
    fun <Item, I : Iterator<I, Item>> nth(iter: I, stepMinusOne: Usize): () -> Item? = { iter.nth(stepMinusOne) }
    if (this.firstTake) {
        this.firstTake = false
        when (val matchVal = this.iter.next()) {
            null -> {
                return acc1
            }
            else -> {
                val x = matchVal
                acc1 = f(acc1, x)
            }
        }
    }
    return fromFn(nth(this.iter, this.stepMinusOne)).asIterator().fold(acc1, f)
}

public fun <Item, I> StepBy<I>.specNextBack(): Item? where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = this.iter.nthBack(this.nextBackIndex())

public fun <Item, I> StepBy<I>.specNthBack(n: Usize): Item? where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    // `self.iter.nthBack(Usize.MAX)` does the right thing here when `n`
    // is out of bounds because the length of `self.iter` does not exceed
    // `Usize.MAX` (because `I: ExactSizeIterator`) and `nthBack` is
    // zero-indexed
    val n1 = n.saturatingMul(this.originalStep().get()).saturatingAdd(this.nextBackIndex())
    return this.iter.nthBack(n1)
}

public fun <Item, Residual, I, Acc, R> StepBy<I>.specTryRfold(init: Acc, f: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item>, R : Try<R, Acc, Residual> {
    fun <Item, I : DoubleEndedIterator<I, Item>> nthBack(iter: I, stepMinusOne: Usize): () -> Item? = { iter.nthBack(stepMinusOne) }
    return when (val matchVal = this.nextBack()) {
        null -> fromOutputRFn(init)
        else -> {
            val x = matchVal
            val acc =
                when (val tryBranch = f(init, x).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            fromFn(nthBack(this.iter, this.stepMinusOne)).asIterator().tryFold(acc, f, fromOutputRFn, fromResidualRFn)
        }
    }
}

public fun <Item, I, Acc> StepBy<I>.specRfold(init: Acc, f: (Acc, Item) -> Acc): Acc where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    fun <Item, I : DoubleEndedIterator<I, Item>> nthBack(iter: I, stepMinusOne: Usize): () -> Item? = { iter.nthBack(stepMinusOne) }
    return when (val matchVal = this.nextBack()) {
        null -> init
        else -> {
            val x = matchVal
            val acc = f(init, x)
            fromFn(nthBack(this.iter, this.stepMinusOne)).asIterator().fold(acc, f)
        }
    }
}

/**
 * For these implementations, `SpecRangeSetup` calculates the number
 * of iterations that will be needed and stores that in `iter.end`.
 *
 * The various iterator implementations then rely on that to not need
 * overflow checking, letting loops just be counted instead.
 *
 * These only work for unsigned types, and will need to be reworked
 * if you want to use it to specialize on signed types.
 *
 * Currently these are only implemented for integers up to `Int` due to
 * correctness issues around `ExactSizeIterator` impls on 16bit platforms.
 * And since `ExactSizeIterator` is a prerequisite for backwards iteration
 * and we must consistently specialize backwards and forwards iteration
 * that makes the situation complicated enough that it's not covered
 * for now.
 *
 * After `SpecRangeSetup.setup`, both `Range<T>` and its new-range wrapper
 * `RangeIter<T>` carry the cursor and countdown in the same underlying legacy
 * `Range`. This accessor exposes that shared range so one specialization can
 * serve both: it is an identity for `Range<T>` and unwraps the newtype for
 * `RangeIter<T>`, so it compiles away.
 */
public interface AsLegacyRange<T> {
    public fun asLegacyRange(): Range<T>

    public fun asLegacyRangeMut(): Range<T>
}

public fun <T> Range<T>.asLegacyRange(): Range<T> = this

public fun <T> Range<T>.asLegacyRangeMut(): Range<T> = this

public fun <T> RangeIter<T>.asLegacyRange(): Range<T> = this.value

public fun <T> RangeIter<T>.asLegacyRangeMut(): Range<T> = this.value

public fun specRangeSetupSetupRangeUByte(r: Range<UByte>, step: Usize): Range<UByte> {
    val innerLen =
        run {
            val rangeHint0 = r
            val diff = if (rangeHint0.start < rangeHint0.end) (rangeHint0.end.toULong() - rangeHint0.start.toULong()) else 0uL
            Pair(diff.coerceAtMost(Usize.MAX.toULong()).toUsize(), if (diff <= Usize.MAX.toULong()) diff.toUsize() else null)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount.toUByte()
    return r
}

public fun StepBy<Range<UByte>>.specNextRangeUByte(): UByte? {
    val step = UByte.tryFrom(this.originalStep().get()).unwrapOr(UByte.MAX_VALUE)
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u.toUByte()) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = (remaining - 1u.toUByte()).toUByte()
        value
    } else {
        null
    }
}

public fun StepBy<Range<UByte>>.specSizeHintRangeUByte(): Pair<Usize, Usize?> {
    val remaining = (this.iter.asLegacyRange().end).toUsize()
    return Pair(remaining, remaining)
}

public fun StepBy<Range<UByte>>.specNthRangeUByte(n: Usize): UByte? {
    (
        run advBlock1@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeUByte() == null) return@advBlock1 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeUByte()
}

public fun <Residual, Acc, R> StepBy<Range<UByte>>.specTryFoldRangeUByte(init: Acc, f: (Acc, UByte) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeUByte()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<Range<UByte>>.specFoldRangeUByte(init: Acc, f: (Acc, UByte) -> Acc): Acc {
    val step = UByte.tryFrom(this.originalStep().get()).unwrapOr(UByte.MAX_VALUE)
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    repeat(remaining.toInt()) {
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun specRangeSetupSetupRangeUShort(r: Range<UShort>, step: Usize): Range<UShort> {
    val innerLen =
        run {
            val rangeHint4 = r
            val diff = if (rangeHint4.start < rangeHint4.end) (rangeHint4.end.toULong() - rangeHint4.start.toULong()) else 0uL
            Pair(diff.coerceAtMost(Usize.MAX.toULong()).toUsize(), if (diff <= Usize.MAX.toULong()) diff.toUsize() else null)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount.toUShort()
    return r
}

public fun StepBy<Range<UShort>>.specNextRangeUShort(): UShort? {
    val step = UShort.tryFrom(this.originalStep().get()).unwrapOr(UShort.MAX_VALUE)
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u.toUShort()) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = (remaining - 1u.toUShort()).toUShort()
        value
    } else {
        null
    }
}

public fun StepBy<Range<UShort>>.specSizeHintRangeUShort(): Pair<Usize, Usize?> {
    val remaining = (this.iter.asLegacyRange().end).toUsize()
    return Pair(remaining, remaining)
}

public fun StepBy<Range<UShort>>.specNthRangeUShort(n: Usize): UShort? {
    (
        run advBlock5@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeUShort() == null) return@advBlock5 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeUShort()
}

public fun <Residual, Acc, R> StepBy<Range<UShort>>.specTryFoldRangeUShort(init: Acc, f: (Acc, UShort) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeUShort()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<Range<UShort>>.specFoldRangeUShort(init: Acc, f: (Acc, UShort) -> Acc): Acc {
    val step = UShort.tryFrom(this.originalStep().get()).unwrapOr(UShort.MAX_VALUE)
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    repeat(remaining.toInt()) {
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun specRangeSetupSetupRangeUInt(r: Range<UInt>, step: Usize): Range<UInt> {
    val innerLen =
        run {
            val rangeHint8 = r
            val diff = if (rangeHint8.start < rangeHint8.end) (rangeHint8.end.toULong() - rangeHint8.start.toULong()) else 0uL
            Pair(diff.coerceAtMost(Usize.MAX.toULong()).toUsize(), if (diff <= Usize.MAX.toULong()) diff.toUsize() else null)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount.toUInt()
    return r
}

public fun StepBy<Range<UInt>>.specNextRangeUInt(): UInt? {
    val step = UInt.tryFrom(this.originalStep().get()).unwrapOr(UInt.MAX_VALUE)
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = remaining - 1u
        value
    } else {
        null
    }
}

public fun StepBy<Range<UInt>>.specSizeHintRangeUInt(): Pair<Usize, Usize?> {
    val remaining = (this.iter.asLegacyRange().end).toUsize()
    return Pair(remaining, remaining)
}

public fun StepBy<Range<UInt>>.specNthRangeUInt(n: Usize): UInt? {
    (
        run advBlock9@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeUInt() == null) return@advBlock9 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeUInt()
}

public fun <Residual, Acc, R> StepBy<Range<UInt>>.specTryFoldRangeUInt(init: Acc, f: (Acc, UInt) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeUInt()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<Range<UInt>>.specFoldRangeUInt(init: Acc, f: (Acc, UInt) -> Acc): Acc {
    val step = UInt.tryFrom(this.originalStep().get()).unwrapOr(UInt.MAX_VALUE)
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    var remCount = remaining
    while (remCount > 0u) {
        remCount -= 1u
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun specRangeSetupSetupRangeULong(r: Range<ULong>, step: Usize): Range<ULong> {
    val innerLen =
        run {
            val rangeHint12 = r
            val diff = if (rangeHint12.start < rangeHint12.end) (rangeHint12.end - rangeHint12.start) else 0uL
            Pair(diff.coerceAtMost(Usize.MAX.toULong()).toUsize(), if (diff <= Usize.MAX.toULong()) diff.toUsize() else null)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount.toULong()
    return r
}

public fun StepBy<Range<ULong>>.specNextRangeULong(): ULong? {
    val step = this.originalStep().get().toULong()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0uL) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = remaining - 1uL
        value
    } else {
        null
    }
}

public fun StepBy<Range<ULong>>.specSizeHintRangeULong(): Pair<Usize, Usize?> {
    val remaining = (this.iter.asLegacyRange().end).toUsize()
    return Pair(remaining, remaining)
}

public fun StepBy<Range<ULong>>.specNthRangeULong(n: Usize): ULong? {
    (
        run advBlock13@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeULong() == null) return@advBlock13 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeULong()
}

public fun <Residual, Acc, R> StepBy<Range<ULong>>.specTryFoldRangeULong(init: Acc, f: (Acc, ULong) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeULong()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<Range<ULong>>.specFoldRangeULong(init: Acc, f: (Acc, ULong) -> Acc): Acc {
    val step = this.originalStep().get().toULong()
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    var remCount = remaining
    while (remCount > 0uL) {
        remCount -= 1uL
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun specRangeSetupSetupRangeUsize(r: Range<Usize>, step: Usize): Range<Usize> {
    val innerLen =
        run {
            val rangeHint16 = r
            val diff = if (rangeHint16.start < rangeHint16.end) (rangeHint16.end - rangeHint16.start) else Usize.ZERO
            Pair(diff, diff)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount
    return r
}

public fun StepBy<Range<Usize>>.specNextRangeUsize(): Usize? {
    val step = this.originalStep().get()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > Usize.ZERO) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = remaining - Usize.ONE
        value
    } else {
        null
    }
}

public fun StepBy<Range<Usize>>.specSizeHintRangeUsize(): Pair<Usize, Usize?> {
    val remaining = this.iter.asLegacyRange().end
    return Pair(remaining, remaining)
}

public fun StepBy<Range<Usize>>.specNthRangeUsize(n: Usize): Usize? {
    (
        run advBlock17@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeUsize() == null) return@advBlock17 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeUsize()
}

public fun <Residual, Acc, R> StepBy<Range<Usize>>.specTryFoldRangeUsize(init: Acc, f: (Acc, Usize) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeUsize()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<Range<Usize>>.specFoldRangeUsize(init: Acc, f: (Acc, Usize) -> Acc): Acc {
    val step = this.originalStep().get()
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    var remCount = remaining
    while (remCount > Usize.ZERO) {
        remCount -= Usize.ONE
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun specRangeSetupSetupRangeIterUByte(r: RangeIter<UByte>, step: Usize): RangeIter<UByte> {
    val innerLen =
        run {
            val rangeHint20 = r.value
            val diff = if (rangeHint20.start < rangeHint20.end) (rangeHint20.end.toULong() - rangeHint20.start.toULong()) else 0uL
            Pair(diff.coerceAtMost(Usize.MAX.toULong()).toUsize(), if (diff <= Usize.MAX.toULong()) diff.toUsize() else null)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount.toUByte()
    return r
}

public fun StepBy<RangeIter<UByte>>.specNextRangeIterUByte(): UByte? {
    val step = UByte.tryFrom(this.originalStep().get()).unwrapOr(UByte.MAX_VALUE)
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u.toUByte()) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = (remaining - 1u.toUByte()).toUByte()
        value
    } else {
        null
    }
}

public fun StepBy<RangeIter<UByte>>.specSizeHintRangeIterUByte(): Pair<Usize, Usize?> {
    val remaining = (this.iter.asLegacyRange().end).toUsize()
    return Pair(remaining, remaining)
}

public fun StepBy<RangeIter<UByte>>.specNthRangeIterUByte(n: Usize): UByte? {
    (
        run advBlock21@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeIterUByte() == null) return@advBlock21 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeIterUByte()
}

public fun <Residual, Acc, R> StepBy<RangeIter<UByte>>.specTryFoldRangeIterUByte(init: Acc, f: (Acc, UByte) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeIterUByte()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<RangeIter<UByte>>.specFoldRangeIterUByte(init: Acc, f: (Acc, UByte) -> Acc): Acc {
    val step = UByte.tryFrom(this.originalStep().get()).unwrapOr(UByte.MAX_VALUE)
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    repeat(remaining.toInt()) {
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun specRangeSetupSetupRangeIterUShort(r: RangeIter<UShort>, step: Usize): RangeIter<UShort> {
    val innerLen =
        run {
            val rangeHint24 = r.value
            val diff = if (rangeHint24.start < rangeHint24.end) (rangeHint24.end.toULong() - rangeHint24.start.toULong()) else 0uL
            Pair(diff.coerceAtMost(Usize.MAX.toULong()).toUsize(), if (diff <= Usize.MAX.toULong()) diff.toUsize() else null)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount.toUShort()
    return r
}

public fun StepBy<RangeIter<UShort>>.specNextRangeIterUShort(): UShort? {
    val step = UShort.tryFrom(this.originalStep().get()).unwrapOr(UShort.MAX_VALUE)
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u.toUShort()) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = (remaining - 1u.toUShort()).toUShort()
        value
    } else {
        null
    }
}

public fun StepBy<RangeIter<UShort>>.specSizeHintRangeIterUShort(): Pair<Usize, Usize?> {
    val remaining = (this.iter.asLegacyRange().end).toUsize()
    return Pair(remaining, remaining)
}

public fun StepBy<RangeIter<UShort>>.specNthRangeIterUShort(n: Usize): UShort? {
    (
        run advBlock25@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeIterUShort() == null) return@advBlock25 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeIterUShort()
}

public fun <Residual, Acc, R> StepBy<RangeIter<UShort>>.specTryFoldRangeIterUShort(init: Acc, f: (Acc, UShort) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeIterUShort()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<RangeIter<UShort>>.specFoldRangeIterUShort(init: Acc, f: (Acc, UShort) -> Acc): Acc {
    val step = UShort.tryFrom(this.originalStep().get()).unwrapOr(UShort.MAX_VALUE)
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    repeat(remaining.toInt()) {
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun specRangeSetupSetupRangeIterUInt(r: RangeIter<UInt>, step: Usize): RangeIter<UInt> {
    val innerLen =
        run {
            val rangeHint28 = r.value
            val diff = if (rangeHint28.start < rangeHint28.end) (rangeHint28.end.toULong() - rangeHint28.start.toULong()) else 0uL
            Pair(diff.coerceAtMost(Usize.MAX.toULong()).toUsize(), if (diff <= Usize.MAX.toULong()) diff.toUsize() else null)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount.toUInt()
    return r
}

public fun StepBy<RangeIter<UInt>>.specNextRangeIterUInt(): UInt? {
    val step = UInt.tryFrom(this.originalStep().get()).unwrapOr(UInt.MAX_VALUE)
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = remaining - 1u
        value
    } else {
        null
    }
}

public fun StepBy<RangeIter<UInt>>.specSizeHintRangeIterUInt(): Pair<Usize, Usize?> {
    val remaining = (this.iter.asLegacyRange().end).toUsize()
    return Pair(remaining, remaining)
}

public fun StepBy<RangeIter<UInt>>.specNthRangeIterUInt(n: Usize): UInt? {
    (
        run advBlock29@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeIterUInt() == null) return@advBlock29 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeIterUInt()
}

public fun <Residual, Acc, R> StepBy<RangeIter<UInt>>.specTryFoldRangeIterUInt(init: Acc, f: (Acc, UInt) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeIterUInt()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<RangeIter<UInt>>.specFoldRangeIterUInt(init: Acc, f: (Acc, UInt) -> Acc): Acc {
    val step = UInt.tryFrom(this.originalStep().get()).unwrapOr(UInt.MAX_VALUE)
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    var remCount = remaining
    while (remCount > 0u) {
        remCount -= 1u
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun specRangeSetupSetupRangeIterULong(r: RangeIter<ULong>, step: Usize): RangeIter<ULong> {
    val innerLen =
        run {
            val rangeHint32 = r.value
            val diff = if (rangeHint32.start < rangeHint32.end) (rangeHint32.end - rangeHint32.start) else 0uL
            Pair(diff.coerceAtMost(Usize.MAX.toULong()).toUsize(), if (diff <= Usize.MAX.toULong()) diff.toUsize() else null)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount.toULong()
    return r
}

public fun StepBy<RangeIter<ULong>>.specNextRangeIterULong(): ULong? {
    val step = this.originalStep().get().toULong()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0uL) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = remaining - 1uL
        value
    } else {
        null
    }
}

public fun StepBy<RangeIter<ULong>>.specSizeHintRangeIterULong(): Pair<Usize, Usize?> {
    val remaining = (this.iter.asLegacyRange().end).toUsize()
    return Pair(remaining, remaining)
}

public fun StepBy<RangeIter<ULong>>.specNthRangeIterULong(n: Usize): ULong? {
    (
        run advBlock33@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeIterULong() == null) return@advBlock33 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeIterULong()
}

public fun <Residual, Acc, R> StepBy<RangeIter<ULong>>.specTryFoldRangeIterULong(init: Acc, f: (Acc, ULong) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeIterULong()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<RangeIter<ULong>>.specFoldRangeIterULong(init: Acc, f: (Acc, ULong) -> Acc): Acc {
    val step = this.originalStep().get().toULong()
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    var remCount = remaining
    while (remCount > 0uL) {
        remCount -= 1uL
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun specRangeSetupSetupRangeIterUsize(r: RangeIter<Usize>, step: Usize): RangeIter<Usize> {
    val innerLen =
        run {
            val rangeHint36 = r.value
            val diff = if (rangeHint36.start < rangeHint36.end) (rangeHint36.end - rangeHint36.start) else Usize.ZERO
            Pair(diff, diff)
        }.first
    val yieldCount = innerLen.divCeil(step)
    r.asLegacyRangeMut().end = yieldCount
    return r
}

public fun StepBy<RangeIter<Usize>>.specNextRangeIterUsize(): Usize? {
    val step = this.originalStep().get()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > Usize.ZERO) {
        val value = r.start
        r.start = value.wrappingAdd(step)
        r.end = remaining - Usize.ONE
        value
    } else {
        null
    }
}

public fun StepBy<RangeIter<Usize>>.specSizeHintRangeIterUsize(): Pair<Usize, Usize?> {
    val remaining = this.iter.asLegacyRange().end
    return Pair(remaining, remaining)
}

public fun StepBy<RangeIter<Usize>>.specNthRangeIterUsize(n: Usize): Usize? {
    (
        run advBlock37@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextRangeIterUsize() == null) return@advBlock37 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.ok() ?: return null
    )
    return this.specNextRangeIterUsize()
}

public fun <Residual, Acc, R> StepBy<RangeIter<Usize>>.specTryFoldRangeIterUsize(init: Acc, f: (Acc, Usize) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextRangeIterUsize()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<RangeIter<Usize>>.specFoldRangeIterUsize(init: Acc, f: (Acc, Usize) -> Acc): Acc {
    val step = this.originalStep().get()
    val r = this.iter.asLegacyRange()
    val remaining = r.end
    var acc = init
    var value = r.start
    var remCount = remaining
    while (remCount > Usize.ZERO) {
        remCount -= Usize.ONE
        acc = f(acc, value)
        value = value.wrappingAdd(step)
    }
    return acc
}

public fun StepBy<Range<UByte>>.specNextBackRangeUByte(): UByte? {
    val step = this.originalStep().get().toUByte()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u.toUByte()) {
        val start = r.start
        r.end = (remaining - 1u.toUByte()).toUByte()
        (start + (step * (remaining - 1u.toUByte())).toUByte()).toUByte()
    } else {
        null
    }
}

public fun StepBy<Range<UByte>>.specNthBackRangeUByte(n: Usize): UByte? {
    if (run advBlock40@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextBackRangeUByte() == null) return@advBlock40 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.isErr()
    ) {
        return null
    }
    return this.specNextBackRangeUByte()
}

public fun <Residual, Acc, R> StepBy<Range<UByte>>.specTryRfoldRangeUByte(init: Acc, f: (Acc, UByte) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeUByte()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<Range<UByte>>.specRfoldRangeUByte(init: Acc, f: (Acc, UByte) -> Acc): Acc {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeUByte()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

public fun StepBy<Range<UShort>>.specNextBackRangeUShort(): UShort? {
    val step = this.originalStep().get().toUShort()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u.toUShort()) {
        val start = r.start
        r.end = (remaining - 1u.toUShort()).toUShort()
        (start + (step * (remaining - 1u.toUShort())).toUShort()).toUShort()
    } else {
        null
    }
}

public fun StepBy<Range<UShort>>.specNthBackRangeUShort(n: Usize): UShort? {
    if (run advBlock43@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextBackRangeUShort() == null) return@advBlock43 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.isErr()
    ) {
        return null
    }
    return this.specNextBackRangeUShort()
}

public fun <Residual, Acc, R> StepBy<Range<UShort>>.specTryRfoldRangeUShort(init: Acc, f: (Acc, UShort) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeUShort()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<Range<UShort>>.specRfoldRangeUShort(init: Acc, f: (Acc, UShort) -> Acc): Acc {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeUShort()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

public fun StepBy<Range<UInt>>.specNextBackRangeUInt(): UInt? {
    val step = this.originalStep().get().toUInt()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u) {
        val start = r.start
        r.end = remaining - 1u
        start + step * (remaining - 1u)
    } else {
        null
    }
}

public fun StepBy<Range<UInt>>.specNthBackRangeUInt(n: Usize): UInt? {
    if (run advBlock46@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextBackRangeUInt() == null) return@advBlock46 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.isErr()
    ) {
        return null
    }
    return this.specNextBackRangeUInt()
}

public fun <Residual, Acc, R> StepBy<Range<UInt>>.specTryRfoldRangeUInt(init: Acc, f: (Acc, UInt) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeUInt()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<Range<UInt>>.specRfoldRangeUInt(init: Acc, f: (Acc, UInt) -> Acc): Acc {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeUInt()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

public fun StepBy<Range<Usize>>.specNextBackRangeUsize(): Usize? {
    val step = this.originalStep().get()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > Usize.ZERO) {
        val start = r.start
        r.end = remaining - Usize.ONE
        start + step * (remaining - Usize.ONE)
    } else {
        null
    }
}

public fun StepBy<Range<Usize>>.specNthBackRangeUsize(n: Usize): Usize? {
    if (run advBlock49@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextBackRangeUsize() == null) return@advBlock49 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.isErr()
    ) {
        return null
    }
    return this.specNextBackRangeUsize()
}

public fun <Residual, Acc, R> StepBy<Range<Usize>>.specTryRfoldRangeUsize(init: Acc, f: (Acc, Usize) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeUsize()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<Range<Usize>>.specRfoldRangeUsize(init: Acc, f: (Acc, Usize) -> Acc): Acc {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeUsize()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

public fun StepBy<RangeIter<UByte>>.specNextBackRangeIterUByte(): UByte? {
    val step = this.originalStep().get().toUByte()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u.toUByte()) {
        val start = r.start
        r.end = (remaining - 1u.toUByte()).toUByte()
        (start + (step * (remaining - 1u.toUByte())).toUByte()).toUByte()
    } else {
        null
    }
}

public fun StepBy<RangeIter<UByte>>.specNthBackRangeIterUByte(n: Usize): UByte? {
    if (run advBlock52@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextBackRangeIterUByte() == null) return@advBlock52 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.isErr()
    ) {
        return null
    }
    return this.specNextBackRangeIterUByte()
}

public fun <Residual, Acc, R> StepBy<RangeIter<UByte>>.specTryRfoldRangeIterUByte(init: Acc, f: (Acc, UByte) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeIterUByte()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<RangeIter<UByte>>.specRfoldRangeIterUByte(init: Acc, f: (Acc, UByte) -> Acc): Acc {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeIterUByte()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

public fun StepBy<RangeIter<UShort>>.specNextBackRangeIterUShort(): UShort? {
    val step = this.originalStep().get().toUShort()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > 0u.toUShort()) {
        val start = r.start
        r.end = (remaining - 1u.toUShort()).toUShort()
        (start + (step * (remaining - 1u.toUShort())).toUShort()).toUShort()
    } else {
        null
    }
}

public fun StepBy<RangeIter<UShort>>.specNthBackRangeIterUShort(n: Usize): UShort? {
    if (run advBlock55@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextBackRangeIterUShort() == null) return@advBlock55 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.isErr()
    ) {
        return null
    }
    return this.specNextBackRangeIterUShort()
}

public fun <Residual, Acc, R> StepBy<RangeIter<UShort>>.specTryRfoldRangeIterUShort(init: Acc, f: (Acc, UShort) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeIterUShort()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<RangeIter<UShort>>.specRfoldRangeIterUShort(init: Acc, f: (Acc, UShort) -> Acc): Acc {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeIterUShort()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

public fun StepBy<RangeIter<Usize>>.specNextBackRangeIterUsize(): Usize? {
    val step = this.originalStep().get()
    val r = this.iter.asLegacyRangeMut()
    val remaining = r.end
    return if (remaining > Usize.ZERO) {
        val start = r.start
        r.end = remaining - Usize.ONE
        start + step * (remaining - Usize.ONE)
    } else {
        null
    }
}

public fun StepBy<RangeIter<Usize>>.specNthBackRangeIterUsize(n: Usize): Usize? {
    if (run advBlock58@{
            var rem = n
            while (rem > Usize.ZERO) {
                if (this.specNextBackRangeIterUsize() == null) return@advBlock58 Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(rem))
                rem -= Usize.ONE
            }
            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }.isErr()
    ) {
        return null
    }
    return this.specNextBackRangeIterUsize()
}

public fun <Residual, Acc, R> StepBy<RangeIter<Usize>>.specTryRfoldRangeIterUsize(init: Acc, f: (Acc, Usize) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeIterUsize()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

public fun <Acc> StepBy<RangeIter<Usize>>.specRfoldRangeIterUsize(init: Acc, f: (Acc, Usize) -> Acc): Acc {
    var accum = init
    while (true) {
        val matchVal = this.specNextBackRangeIterUsize()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}
