// port-lint: source ops/index_range.rs
package io.github.kotlinmania.rustlang.core.ops.indexrange

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.hint.assertUnchecked
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.FusedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.uncheckedAdd
import io.github.kotlinmania.rustlang.core.num.uncheckedSub
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuitResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Like a `Range<Usize>`, but with a safety invariant that `start <= end`.
 *
 * This means that `end - start` cannot overflow, allowing some μoptimizations.
 *
 * (Normal `Range` code needs to handle degenerate ranges like `10 .. 0`,
 *  which takes extra checks compared to only handling the canonical form.)
 */
public open class IndexRange(
    internal var start: Usize,
    internal var end: Usize,
) : Iterator<IndexRange, Usize>,
    DoubleEndedIterator<IndexRange, Usize>,
    ExactSizeIterator<IndexRange, Usize>,
    TrustedLen,
    FusedIterator,
    Iterable<Usize> {
    override fun iterator(): kotlin.collections.Iterator<Usize> =
        object : AbstractIterator<Usize>() {
            override fun computeNext() {
                when (val v = this@IndexRange.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    public open fun clone(): IndexRange = IndexRange(start, end)

    public open fun start(): Usize = this.start

    public open fun end(): Usize = this.end

    public override fun len(): Usize {
        // SAFETY: By invariant, this cannot wrap
        // Using the intrinsic because a UB check here impedes LLVM optimization. (#131563)
        return this.end - this.start
    }

    /**
     * # Safety
     * - Can only be called when `start<end`, aka when `len> 0`.
     */
    public open fun nextUnchecked(): Usize {
        if (false) {
            check(this.start < this.end)
        }
        val value = this.start
        // SAFETY: The range isn't empty, so this cannot overflow
        this.start = value.uncheckedAdd(Usize.ONE)
        return value
    }

    /**
     * # Safety
     * - Can only be called when `start<end`, aka when `len> 0`.
     */
    public open fun nextBackUnchecked(): Usize {
        if (false) {
            check(this.start < this.end)
        }
        // SAFETY: The range isn't empty, so this cannot overflow
        val value = this.end.uncheckedSub(Usize.ONE)
        this.end = value
        return value
    }

    /**
     * Removes the first `n` items from this range, returning them as an `IndexRange`.
     * If there are fewer than `n`, then the whole range is returned and
     * `self` is left empty.
     *
     * This is designed to help implement `Iterator.advanceBy`.
     */
    public open fun takePrefix(n: Usize): IndexRange {
        val mid =
            if (n <= this.len()) {
                // SAFETY: We just checked that this will be between start and end,
                // and thus the addition cannot overflow.
                // Using the intrinsic avoids a superfluous UB check.
                this.start + n
            } else {
                this.end
            }
        val prefix = IndexRange(start = this.start, end = mid)
        this.start = mid
        return prefix
    }

    /**
     * Removes the last `n` items from this range, returning them as an `IndexRange`.
     * If there are fewer than `n`, then the whole range is returned and
     * `self` is left empty.
     *
     * This is designed to help implement `Iterator.advanceBackBy`.
     */
    public open fun takeSuffix(n: Usize): IndexRange {
        val mid =
            if (n <= this.len()) {
                // SAFETY: We just checked that this will be between start and end,
                // and thus the subtraction cannot overflow.
                // Using the intrinsic avoids a superfluous UB check.
                this.end - n
            } else {
                this.start
            }
        val suffix = IndexRange(start = mid, end = this.end)
        this.end = mid
        return suffix
    }

    public open fun assumeRange() {
        // SAFETY: This is the type invariant
        assertUnchecked(this.start <= this.end)
    }

    public override fun next(): Usize? =
        if (this.len() > Usize.ZERO) {
            // SAFETY: We just checked that the range is non-empty
            this.nextUnchecked()
        } else {
            null
        }

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val len = this.len()
        return Pair(len, len)
    }

    public override fun advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
        val taken = this.takePrefix(n)
        return run {
            val optRecv0 = NonZero.new<NonZeroUsizeInner, Usize>(n - taken.len())
            val optDefault0 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
            if (optRecv0 != null) optRecv0.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) }) else optDefault0
        }
    }

    public override fun <B> fold(init: B, f: (B, Usize) -> B): B = this.tryFold(init, NeverShortCircuit.wrapMut2(f), { wArg0: B -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<B>(wArg0) }).value

    public override fun <Residual, B, R> tryFold(init: B, f: (B, Usize) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> {
        var init1 = init
        // `Range` needs to check `start<end`, but thanks to our type invariant
        // we can loop on the stricter `start != end`.
        this.assumeRange()
        while (this.start != this.end) {
            // SAFETY: We just checked that the range is non-empty
            val i = this.nextUnchecked()
            init1 =
                when (val tryBranch = f(init1, i).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
        }
        return fromOutputRFn(init1)
    }

    public override fun nextBack(): Usize? =
        if (this.len() > Usize.ZERO) {
            // SAFETY: We just checked that the range is non-empty
            this.nextBackUnchecked()
        } else {
            null
        }

    public override fun advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
        val taken = this.takeSuffix(n)
        return run {
            val optRecv1 = NonZero.new<NonZeroUsizeInner, Usize>(n - taken.len())
            val optDefault1 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
            if (optRecv1 != null) optRecv1.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) }) else optDefault1
        }
    }

    public override fun <B> rfold(init: B, f: (B, Usize) -> B): B = this.tryRfold(init, NeverShortCircuit.wrapMut2(f), { wArg0: B -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<B>(wArg0) }).value

    public override fun <Residual, B, R> tryRfold(init: B, f: (B, Usize) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> {
        var init1 = init
        // `Range` needs to check `start<end`, but thanks to our type invariant
        // we can loop on the stricter `start != end`.
        this.assumeRange()
        while (this.start != this.end) {
            // SAFETY: We just checked that the range is non-empty
            val i = this.nextBackUnchecked()
            init1 =
                when (val tryBranch = f(init1, i).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
        }
        return fromOutputRFn(init1)
    }

    public open fun lenExactSizeIterator(): Usize = this.len()

    // SAFETY: Because we only deal in `Usize`, our `len` is always perfect.

    public companion object {
        /**
         * # Safety
         * - `start <= end`
         */
        public fun newUnchecked(start: Usize, end: Usize): IndexRange = IndexRange(start = start, end = end)

        public fun zeroTo(end: Usize): IndexRange = IndexRange(start = Usize.ZERO, end = end)
    }
}
