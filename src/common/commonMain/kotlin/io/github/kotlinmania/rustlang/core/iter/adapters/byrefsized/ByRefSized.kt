// port-lint: source iter/adapters/by_ref_sized.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.byrefsized

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuitResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Like `Iterator.byRef`, but requiring `Sized` so it can forward generics.
 *
 * Ideally this will no longer be required, eventually, but as can be seen in
 * the benchmarks (as of Feb 2022 at least) `byRef` can have performance cost.
 */
public open class ByRefSized<I>(
    public var value: I,
) {
    public var field0: I
        get() = value
        set(v) {
            value = v
        }

    public companion object
}

// The following implementations use UFCS-style, rather than trusting autoderef,
// to avoid accidentally calling the `Iterator` implementations.
public fun <Item, I : Iterator<I, Item>> ByRefSized<I>.next(): Item? = this.value.next()

public fun <Item, I : Iterator<I, Item>> ByRefSized<I>.sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

public fun <Item, I : Iterator<I, Item>> ByRefSized<I>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = this.value.advanceBy(n)

public fun <Item, I : Iterator<I, Item>> ByRefSized<I>.nth(n: Usize): Item? = this.value.nth(n)

public fun <Item, I : Iterator<I, Item>, B> ByRefSized<I>.fold(init: B, f: (B, Item) -> B): B {
    // `fold` needs ownership, so this can't forward directly.
    return this.value.tryFold(init, NeverShortCircuit.wrapMut2(f), { wArg0: B -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<B>(wArg0) }).value
}

public fun <Item, Residual, I : Iterator<I, Item>, B, R> ByRefSized<I>.tryFold(init: B, f: (B, Item) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> = this.value.tryFold(init, f, fromOutputRFn, fromResidualRFn)

public class ByRefSizedIteratorAdapter<Item, I : Iterator<I, Item>>(
    public val value: ByRefSized<I>,
) : Iterator<ByRefSizedIteratorAdapter<Item, I>, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I : Iterator<I, Item>> ByRefSized<I>.asIterator(): ByRefSizedIteratorAdapter<Item, I> = ByRefSizedIteratorAdapter<Item, I>(this)

public fun <Item, I : DoubleEndedIterator<I, Item>> ByRefSized<I>.nextBack(): Item? = this.value.nextBack()

public fun <Item, I : DoubleEndedIterator<I, Item>> ByRefSized<I>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = this.value.advanceBackBy(n)

public fun <Item, I : DoubleEndedIterator<I, Item>> ByRefSized<I>.nthBack(n: Usize): Item? = this.value.nthBack(n)

public fun <Item, I : DoubleEndedIterator<I, Item>, B> ByRefSized<I>.rfold(init: B, f: (B, Item) -> B): B {
    // `rfold` needs ownership, so this can't forward directly.
    return this.value.tryRfold(init, NeverShortCircuit.wrapMut2(f), { wArg0: B -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<B>(wArg0) }).value
}

public fun <Item, Residual, I : DoubleEndedIterator<I, Item>, B, R> ByRefSized<I>.tryRfold(init: B, f: (B, Item) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> = this.value.tryRfold(init, f, fromOutputRFn, fromResidualRFn)

public class ByRefSizedDoubleEndedIteratorAdapter<Item, I : DoubleEndedIterator<I, Item>>(
    public val value: ByRefSized<I>,
) : DoubleEndedIterator<ByRefSizedDoubleEndedIteratorAdapter<Item, I>, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): Item? = this.value.nextBack()
}

public fun <Item, I : DoubleEndedIterator<I, Item>> ByRefSized<I>.asDoubleEndedIterator(): ByRefSizedDoubleEndedIteratorAdapter<Item, I> = ByRefSizedDoubleEndedIteratorAdapter<Item, I>(this)
