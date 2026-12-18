// port-lint: source iter/adapters/array_chunks.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.arraychunks

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.array.fromFn
import io.github.kotlinmania.rustlang.core.array.iter.IntoIter
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.adapters.rev.asIterator
import io.github.kotlinmania.rustlang.core.iter.adapters.take.asIterator
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.TrustedRandomAccessNoCoerce
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.size
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuitResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator over `N` elements of the iterator at a time.
 *
 * The chunks do not overlap. If `N` does not divide the length of the
 * iterator, then the last up to `N - 1` elements will be omitted.
 *
 * This `class` is created by the [`arrayChunks`][Iterator.arrayChunks]
 * method on [Iterator]. See its documentation for more.
 */
public open class ArrayChunks<I : Iterator<I, Item>, Item> internal constructor(
    public var iter: I,
    remainderCtorArg: IntoIter<Item>?,
) : Iterator<ArrayChunks<I, Item>, List<Item>>,
    SpecFold<ArrayChunks<I, Item>, List<Item>>,
    Iterable<List<Item>> {
    public var remainder: IntoIter<Item>? = remainderCtorArg
        internal set

    public val n: Usize = Usize.ZERO

    override fun iterator(): kotlin.collections.Iterator<List<Item>> =
        object : AbstractIterator<List<Item>>() {
            override fun computeNext() {
                when (val v = this@ArrayChunks.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    public open fun clone(): ArrayChunks<I, Item> = ArrayChunks(iter, remainder)

    /**
     * Returns an iterator over the remaining elements of the original iterator
     * that are not going to be returned by this iterator. The returned
     * iterator will yield at most `N - 1` elements.
     *
     * # Example
     * ```kotlin
     * val x = listOf(1, 2, 3, 4, 5).intoIter().arrayChunks(2)
     * var rem = x.intoRemainder()
     * check(rem.next() == 5)
     * check(rem.next() == null)
     * ```
     */
    public open fun intoRemainder(): IntoIter<Item> {
        if (this.remainder == null) {
            while (true) {
                val matchVal = this.next()
                if (matchVal == null) break
            }
        }
        return (this.remainder ?: IntoIter.default())
    }

    public override fun next(): List<Item>? = this.tryForEach({ ControlFlow.Break(it) }, fromOutputRFn = { wArg0: Unit -> ControlFlow.fromOutput<List<Item>, Unit>(wArg0) }, fromResidualRFn = { wArg0: ControlFlow<List<Item>, Nothing> -> ControlFlow.fromResidual<List<Item>, Unit>(wArg0) }).breakValue()

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val (lower, upper) = this.iter.sizeHint()
        return Pair(lower / n, upper?.let({ n1 -> n1 / n }))
    }

    public override fun count(): Usize = this.iter.count() / n

    public override fun <Residual, B, R> tryFold(init: B, f: (B, List<Item>) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> {
        var acc = init
        return run loopBlock0@{
            while (true) {
                run {
                    val matchVal = this.iter.nextChunk()
                    when (matchVal) {
                        is Result.Ok<*, *> -> {
                            val chunk = matchVal.okValue()
                            acc =
                                when (val tryBranch = f(acc, chunk).branch()) {
                                    is ControlFlow.Continue -> tryBranch.value
                                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                                }
                        }
                        is Result.Err<*, *> -> {
                            val remainder = matchVal.errValue()
                            // Make sure to not overwrite `self.remainder` with an empty array
                            // when `next` is called after `ArrayChunks` exhaustion.
                            (this.remainder ?: (remainder).also { this.remainder = it })
                            return@loopBlock0 fromOutputRFn(acc)
                        }
                    }
                }
            }
            @Suppress("UnreachableCode")
            error("unreachable")
        }
    }

    public override fun <B> fold(init: B, f: (B, List<Item>) -> B): B = this.fold(init, f)

    public open fun <B> foldSpecFold(init: B, f: (B, List<Item>) -> B): B = this.tryFold(init, NeverShortCircuit.wrapMut2(f), fromOutputRFn = { wArg0: B -> NeverShortCircuit.fromOutput(wArg0) }, fromResidualRFn = { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<B>(wArg0) }).value

    public companion object {
        public operator fun <I : Iterator<I, Item>, Item> invoke(
            iter: I,
            remainder: IntoIter<Item>?,
        ): ArrayChunks<I, Item> =
            ArrayChunks<I, Item>(
                iter = iter,
                remainderCtorArg = remainder,
            )

        public fun <Item, I> new(iter: I, n: Usize = Usize.ZERO): ArrayChunks<I, Item> where I : Iterator<I, Item> {
            check(n != Usize.ZERO) { "chunk size must be non-zero" }
            return ArrayChunks(iter = iter, remainder = null)
        }
    }
}

public fun <Item, I> ArrayChunks<I, Item>.nextBack(n: Usize = Usize.ZERO): List<Item>? where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = this.tryRfold(Unit, { _, x -> ControlFlow.Break(x) }, fromOutputRFn = { wArg0: Unit -> ControlFlow.fromOutput<List<Item>, Unit>(wArg0) }, fromResidualRFn = { wArg0: ControlFlow<List<Item>, Nothing> -> ControlFlow.fromResidual<List<Item>, Unit>(wArg0) }).breakValue()

public fun <Item, Residual, I, B, R> ArrayChunks<I, Item>.tryRfold(init: B, f: (B, List<Item>) -> R, n: Usize = Usize.ZERO, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item>, R : Try<R, B, Residual> {
    // We are iterating from the back we need to first handle the remainder.
    this.nextBackRemainder()
    var acc = init
    // NB remainder is handled by `nextBackRemainder`, so
    // `nextChunkBack` can't return `Err` with non-empty remainder
    // (assuming correct `I as ExactSizeIterator` impl).
    while (true) {
        val matchVal = this.iter.nextChunkBack()
        if (matchVal !is Result.Ok<*, *>) break
        val chunk = matchVal.okValue()
        acc =
            when (val tryBranch = f(acc, chunk).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(acc)
}

public fun <Item, I, Aaa> ArrayChunks<I, Item>.rfold(init: Aaa, fold: (Aaa, List<Item>) -> Aaa, n: Usize = Usize.ZERO): Aaa where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> = this.tryRfold(init, NeverShortCircuit.wrapMut2(fold), fromOutputRFn = { wArg0: Aaa -> NeverShortCircuit.fromOutput(wArg0) }, fromResidualRFn = { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<Aaa>(wArg0) }).value

/**
 * Updates `self.remainder` such that `self.iter.len` is divisible by `N`.
 */
public fun <Item, I> ArrayChunks<I, Item>.nextBackRemainder(n: Usize = Usize.ZERO) where I : DoubleEndedIterator<I, Item>, I : ExactSizeIterator<I, Item> {
    // Make sure to not override `self.remainder` with an empty array
    // when `nextBack` is called after `ArrayChunks` exhaustion.
    if (this.remainder != null) {
        return
    }
    // We use the `ExactSizeIterator` implementation of the underlying
    // iterator to know how many remaining elements there are.
    val rem = this.iter.len() % n
    // Take the last `rem` elements out of `self.iter`.
    val remainder =
        this.iter
            .byRef()
            .rev()
            .asIterator()
            .take(rem)
            .asIterator()
            .nextChunk()
            .unwrapErrUnchecked()
    // We used `.rev()` above, so we need to re-reverse the reminder
    remainder.asMutSlice().reverse()
    this.remainder = remainder
}

public fun <Item, I> ArrayChunks<I, Item>.len(n: Usize = Usize.ZERO): Usize where I : ExactSizeIterator<I, Item> = this.iter.len() / n

public fun <Item, I> ArrayChunks<I, Item>.isEmpty(n: Usize = Usize.ZERO): Boolean where I : ExactSizeIterator<I, Item> = this.iter.len() < n

public interface SpecFold<T : SpecFold<T, Item>, Item> : Iterator<T, Item> {
    public override fun <B> fold(init: B, f: (B, Item) -> B): B
}

public fun <Item, I, B> ArrayChunks<I, Item>.fold(init: B, f: (B, List<Item>) -> B, n: Usize = Usize.ZERO): B where I : Iterator<I, Item>, I : TrustedRandomAccessNoCoerce {
    var accum = init
    val innerLen = this.iter.size()
    var i = Usize.ZERO
    // Use a while loop because (0..len).stepBy(N) doesn't optimize well.
    while (innerLen - i >= n) {
        val chunk =
            fromFn({ local ->
                // SAFETY: The method consumes the iterator and the loop condition ensures that
                // all accesses are in bounds and only happen once.
                run {
                    val idx = i + local
                    this.iter.iteratorGetUnchecked(idx)
                }
            }, n)
        accum = f(accum, chunk)
        i += n
    }
    // unlike tryFold this method does not need to take care of the remainder
    // since `self` will be dropped
    return accum
}

public fun <Source, Item, I> ArrayChunks<I, Item>.asInner(n: Usize = Usize.ZERO): Source where I : SourceIter<Source>, I : Iterator<I, Item> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}
