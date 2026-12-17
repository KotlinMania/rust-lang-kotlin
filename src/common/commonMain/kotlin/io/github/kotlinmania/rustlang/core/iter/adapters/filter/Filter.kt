// port-lint: source iter/adapters/filter.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.filter

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.array.iter.IntoIter
import io.github.kotlinmania.rustlang.core.array.iterNextChunk
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.hint.assertUnchecked
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.adapters.map.fold
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.alignUpBytes
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.needsDrop
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * An iterator that filters the elements of `iter` with `predicate`.
 *
 * This `class` is created by the [filter] method on [Iterator]. See its
 * documentation for more.
 *
 * [filter]: Iterator.filter
 * [Iterator]: trait.Iterator.html
 */
public open class Filter<I, P>(
    // Used for `SplitWhitespace` and `SplitAsciiWhitespace` `asStr` methods
    public var iter: I,
    public var predicate: P,
) {
    public open fun clone(): Filter<I, P> = Filter(iter, predicate)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "Filter").field("iter", this.iter).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <I, P> typeLayout(typeLayoutI: TypeLayout<I>, typeLayoutP: TypeLayout<P>): TypeLayout<Filter<I, P>> =
            object : TypeLayout<Filter<I, P>> {
                override val alignBytes: Long = listOf(1L, typeLayoutI.alignBytes, typeLayoutP.alignBytes).max()
                private val off1: Long = alignUpBytes(typeLayoutI.sizeBytes, typeLayoutP.alignBytes)
                override val sizeBytes: Long = alignUpBytes((off1 + typeLayoutP.sizeBytes), alignBytes)
                override fun readNative(addr: Long): Filter<I, P> =
                    Filter(
                        (typeLayoutI).readNative(addr),
                        (typeLayoutP).readNative(addr + off1),
                    )
                override fun writeNative(addr: Long, value: Filter<I, P>) {
                    (typeLayoutI).writeNative(addr, value.iter)
                    (typeLayoutP).writeNative(addr + off1, value.predicate)
                }
                override fun readBytes(buf: ByteArray, offset: Int): Filter<I, P> =
                    Filter(
                        (typeLayoutI).readBytes(buf, offset),
                        (typeLayoutP).readBytes(buf, offset + off1.toInt()),
                    )
                override fun writeBytes(buf: ByteArray, offset: Int, value: Filter<I, P>) {
                    (typeLayoutI).writeBytes(buf, offset, value.iter)
                    (typeLayoutP).writeBytes(buf, offset + off1.toInt(), value.predicate)
                }
            }

        public fun <I, P> new(iter: I, predicate: P): Filter<I, P> = Filter(iter = iter, predicate = predicate)
    }
}

public fun <Item, I> (Filter<I, (Item) -> Boolean>).nextChunkDropless(n: Usize = Usize.ZERO): Result<List<Item>, IntoIter<Item>> where I : Iterator<I, Item> {
    val nCount = n.toIndex()
    val array: MutableList<MaybeUninit<Item>> = MutableList(nCount) { MaybeUninit.uninit(UnresolvedTypeLayout<Item>()) }
    var initialized = 0
    val result =
        this.iter.tryForEach({ element ->
            val idx = initialized
            // branchless index update combined with unconditionally copying the value even when
            // it is filtered reduces branching and dependencies in the loop.
            initialized = idx + (if ((this.predicate)(element)) 1 else 0)
            // SAFETY: Loop conditions ensure the index is in bounds.
            array[idx].write(element)
            if (initialized < nCount) {
                ControlFlow.Continue(Unit)
            } else {
                ControlFlow.Break(Unit)
            }
        }, { wArg0: Unit -> ControlFlow.fromOutput<Unit, Unit>(wArg0) }, { wArg0: ControlFlow<Unit, Nothing> -> ControlFlow.fromResidual<Unit, Unit>(wArg0) })
    return when (result) {
        is ControlFlow.Break -> {
            // SAFETY: The loop above is only explicitly broken when the array has been fully initialized
            Result.Ok<List<Item>, IntoIter<Item>>(MaybeUninit.arrayAssumeInit(array, nCount))
        }
        is ControlFlow.Continue -> {
            // SAFETY: The range is in bounds since the loop breaks when reaching N elements.
            Result.Err<List<Item>, IntoIter<Item>>(IntoIter.newUnchecked(array, Range(start = Usize.ZERO, end = initialized.toUsize()), n))
        }
    }
}

internal fun <T, Acc> filterFold(predicate: (T) -> Boolean, fold: (Acc, T) -> Acc): (Acc, T) -> Acc =
    { acc, item ->
        if (predicate(item)) {
            fold(acc, item)
        } else {
            acc
        }
    }

internal fun <Residual, T, Acc, R : Try<R, Acc, Residual>> filterTryFold(predicate: (T) -> Boolean, fold: (Acc, T) -> R, fromOutputRFn: (Acc) -> R): (Acc, T) -> R =
    { acc, item ->
        if (predicate(item)) {
            fold(acc, item)
        } else {
            fromOutputRFn(acc)
        }
    }

public fun <Item, I : Iterator<I, Item>> (Filter<I, (Item) -> Boolean>).next(): Item? = this.iter.find(this.predicate)

public fun <Item, I : Iterator<I, Item>> (Filter<I, (Item) -> Boolean>).nextChunk(n: Usize = Usize.ZERO): Result<List<Item>, IntoIter<Item>> {
    // avoid codegen for the dead branch
    val fn =
        if (needsDrop<Item>()) {
            { filterIter: Filter<I, (Item) -> Boolean> -> iterNextChunk<Item, _>(filterIter.asIterator(), n) }
        } else {
            { self0: Filter<I, (Item) -> Boolean> -> self0.nextChunkDropless(n) }
        }
    return fn(this)
}

public fun <Item, I : Iterator<I, Item>> (Filter<I, (Item) -> Boolean>).sizeHint(): Pair<Usize, Usize?> {
    val (_, upper) = this.iter.sizeHint()
    return Pair(Usize.ZERO, upper)
    // can't know a lower bound, due to the predicate
}

// this special case allows the compiler to make `.filter(_).count()`
// branchless. Barring perfect branch prediction (which is unattainable in
// the general case), this will be much faster in >90% of cases (containing
// virtually all real workloads) and only a tiny bit slower in the rest.
//
// Having this specialization thus allows us to write `.filter(p).count()`
// where we would otherwise write `.map(| x | p(x) as Usize).sum()`, which is
// less readable and also less backwards-compatible to Rust before 1.10.
//
// Using the branchless version will also simplify the LLVM byte code, thus
// leaving more budget for LLVM optimizations.
public fun <Item, I : Iterator<I, Item>> (Filter<I, (Item) -> Boolean>).count(assumeCountLeUpperBoundIFn: (Usize, Usize) -> Unit): Usize {
    fun <T> toUsize(predicate: (T) -> Boolean): (T) -> Usize = { x -> if (predicate(x)) Usize.ONE else Usize.ZERO }
    val before = (this.iter.sizeHint().second ?: Usize.MAX)
    val total = this.iter.map(toUsize(this.predicate)).fold(Usize.ZERO, { acc, x -> acc + x })
    // SAFETY: `total` and `before` came from the same iterator of type `I`
    run {
        assumeCountLeUpperBoundIFn(total, before)
    }
    return total
}

public fun <Item, Residual, I : Iterator<I, Item>, Acc, R> (Filter<I, (Item) -> Boolean>).tryFold(init: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> = this.iter.tryFold(init, filterTryFold(this.predicate, fold, fromOutputRFn), fromOutputRFn, fromResidualRFn)

public fun <Item, I : Iterator<I, Item>, Acc> (Filter<I, (Item) -> Boolean>).fold(init: Acc, fold: (Acc, Item) -> Acc): Acc = this.iter.fold(init, filterFold(this.predicate, fold))

public class FilterIteratorAdapter<Item, I : Iterator<I, Item>>(
    public val value: Filter<I, (Item) -> Boolean>,
) : Iterator<FilterIteratorAdapter<Item, I>, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I : Iterator<I, Item>> (Filter<I, (Item) -> Boolean>).asIterator(): FilterIteratorAdapter<Item, I> = FilterIteratorAdapter<Item, I>(this)

public fun <Item, I : DoubleEndedIterator<I, Item>> (Filter<I, (Item) -> Boolean>).nextBack(): Item? = this.iter.rfind(this.predicate)

public fun <Item, Residual, I : DoubleEndedIterator<I, Item>, Acc, R> (Filter<I, (Item) -> Boolean>).tryRfold(init: Acc, fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> = this.iter.tryRfold(init, filterTryFold(this.predicate, fold, fromOutputRFn), fromOutputRFn, fromResidualRFn)

public fun <Item, I : DoubleEndedIterator<I, Item>, Acc> (Filter<I, (Item) -> Boolean>).rfold(init: Acc, fold: (Acc, Item) -> Acc): Acc = this.iter.rfold(init, filterFold(this.predicate, fold))

public class FilterDoubleEndedIteratorAdapter<Item, I : DoubleEndedIterator<I, Item>>(
    public val value: Filter<I, (Item) -> Boolean>,
) : DoubleEndedIterator<FilterDoubleEndedIteratorAdapter<Item, I>, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): Item? = this.value.nextBack()
}

public fun <Item, I : DoubleEndedIterator<I, Item>> (Filter<I, (Item) -> Boolean>).asDoubleEndedIterator(): FilterDoubleEndedIteratorAdapter<Item, I> = FilterDoubleEndedIteratorAdapter<Item, I>(this)

public class FilterTrustedFusedAdapter<I : TrustedFused, F>(
    public val value: Filter<I, F>,
) : TrustedFused

public fun <I : TrustedFused, F> Filter<I, F>.asTrustedFused(): TrustedFused = FilterTrustedFusedAdapter<I, F>(this)

public fun <Source, P, I> Filter<I, P>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}

public interface SpecAssumeCount {
    /**
     * # Safety
     *
     * `count` must be an number of items actually read from the iterator.
     *
     * `upper` must either:
     * - have come from `sizeHint().1` on the iterator, or
     * - be `Int.MAX` which will vacuously do nothing.
     */
    public fun assumeCountLeUpperBound(count: Usize, upper: Usize)
}

public fun <Item, I : Iterator<I, Item>> specAssumeCountAssumeCountLeUpperBoundI(count: Usize, upper: Usize) {
    // In the default we can't trust the `upper` for soundness
    // because it came from an untrusted `sizeHint`.
    // In debug mode we might as well check that the sizeHint wasn't too small
    upper - count
}

public fun <I : TrustedLen> specAssumeCountAssumeCountLeUpperBoundISpecAssumeCount(count: Usize, upper: Usize) {
    // SAFETY: The `upper` is trusted because it came from a `TrustedLen` iterator.
    assertUnchecked(count <= upper)
}
