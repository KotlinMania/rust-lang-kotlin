// port-lint: source collections/vec_deque/iter_mut.rs
package io.github.kotlinmania.rustlang.alloc.collections.vecdeque.itermut

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.fmt.DebugTuple
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.TrustedRandomAccess
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.TrustedRandomAccessNoCoerce
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.mem.swap
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * A mutable iterator over the elements of a `VecDeque`.
 *
 * This `class` is created by the [iterMut] method on [VecDeque]. See its
 * documentation for more.
 */
public open class IterMut<T>(
    public var i1: ArrayDeque<T>,
    public var i2: ArrayDeque<T>,
) : TrustedLen,
    TrustedRandomAccess,
    TrustedRandomAccessNoCoerce,
    Iterable<T> {
    override fun iterator(): Iterator<T> =
        object : AbstractIterator<T>() {
            override fun computeNext() {
                when (val v = this@IterMut.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    /**
     * Views the underlying data as a pair of subslices of the original data.
     *
     * The slices contain, in order, the contents of the deque not yet yielded
     * by the iterator.
     *
     * To avoid creating  references that alias, this is forced to
     * consume the iterator.
     *
     * # Examples
     *
     * ```kotlin
     * @feature(vecDequeIterAsSlices)
     * internal fun doctestEntry() {
     *     var deque = VecDeque.new()
     *     deque.addLast(0)
     *     deque.addLast(1)
     *     deque.addLast(2)
     *     deque.pushFront(10)
     *     deque.pushFront(9)
     *     deque.pushFront(8)
     *     var iter = deque.iterMut()
     *     iter.next()
     *     iter.nextBack()
     *     val slices = iter.intoSlices()
     *     slices.first[0] = 42
     *     slices.second[0] = 24
     *     check(deque.asSlices() == Pair(listOf(8, 42, 10), listOf(24, 1, 2)))
     * }
     * ```
     */
    public open fun intoSlices(): Pair<MutableList<T>, MutableList<T>> = Pair(this.i1.toMutableList(), this.i2.toMutableList())

    /**
     * Views the underlying data as a pair of subslices of the original data.
     *
     * The slices contain, in order, the contents of the deque not yet yielded
     * by the iterator.
     *
     * To avoid creating `[T]` references that alias, the returned slices
     * borrow their scopes from the iterator the method is applied on.
     *
     * # Examples
     *
     * ```kotlin
     * @feature(vecDequeIterAsSlices)
     * internal fun doctestEntry() {
     *     var deque = VecDeque.new()
     *     deque.addLast(0)
     *     deque.addLast(1)
     *     deque.addLast(2)
     *     deque.pushFront(10)
     *     deque.pushFront(9)
     *     deque.pushFront(8)
     *     var iter = deque.iterMut()
     *     iter.next()
     *     iter.nextBack()
     *     check(iter.asSlices() == Pair(listOf(9, 10), listOf(0, 1)))
     * }
     * ```
     */
    public open fun asSlices(): Pair<List<T>, List<T>> = Pair(this.i1.toList(), this.i2.toList())

    /**
     * Views the underlying data as a pair of subslices of the original data.
     *
     * The slices contain, in order, the contents of the deque not yet yielded
     * by the iterator.
     *
     * To avoid creating `[T]` references that alias, the returned slices
     * borrow their scopes from the iterator the method is applied on.
     *
     * # Examples
     *
     * ```kotlin
     * @feature(vecDequeIterAsSlices)
     * internal fun doctestEntry() {
     *     var deque = VecDeque.new()
     *     deque.addLast(0)
     *     deque.addLast(1)
     *     deque.addLast(2)
     *     deque.pushFront(10)
     *     deque.pushFront(9)
     *     deque.pushFront(8)
     *     var iter = deque.iterMut()
     *     iter.next()
     *     iter.nextBack()
     *     iter.asMutSlices().first[0] = 42
     *     iter.asMutSlices().second[0] = 24
     *     check(deque.asSlices() == Pair(listOf(8, 42, 10), listOf(24, 1, 2)))
     * }
     * ```
     */
    public open fun asMutSlices(): Pair<MutableList<T>, MutableList<T>> = Pair(this.i1.toMutableList(), this.i2.toMutableList())

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugTuple(f, "IterMut").field(this.i1.toList()).field(this.i2.toList()).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public open fun next(): T? =
        when (val matchVal = this.i1.removeFirstOrNull()) {
            null -> {
                // most of the time, the iterator will either always
                // call next(), or always call nextBack(). By swapping
                // the iterators once the first one is empty, we ensure
                // that the first branch is taken as often as possible,
                // without sacrificing correctness, as i1 is empty anyways
                swap(this.i1, this.i2)
                this.i1.removeFirstOrNull()
            }
            else -> {
                val value = matchVal
                value
            }
        }

    public open fun advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> =
        run {
            val matchVal =
                run {
                    val advN0 = n
                    val advAvail1 = this.i1.size.toUsize()
                    repeat(minOf(advN0, advAvail1).toIndex()) { this.i1.removeFirst() }
                    if (advN0 <= advAvail1) {
                        Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                    } else {
                        Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(
                            NonZero.newUnchecked<NonZeroUsizeInner, Usize>(advN0 - advAvail1),
                        )
                    }
                }
            when (matchVal) {
                is Result.Ok -> {
                    Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                }
                is Result.Err -> {
                    val remaining = matchVal.errValue()
                    swap(this.i1, this.i2)
                    run {
                        val advN2 = remaining.get()
                        val advAvail3 = this.i1.size.toUsize()
                        repeat(minOf(advN2, advAvail3).toIndex()) { this.i1.removeFirst() }
                        if (advN2 <= advAvail3) {
                            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                        } else {
                            Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(
                                NonZero.newUnchecked<NonZeroUsizeInner, Usize>(advN2 - advAvail3),
                            )
                        }
                    }
                }
            }
        }

    public open fun sizeHint(): Pair<Usize, Usize?> {
        val len = this.len()
        return Pair(len, len)
    }

    public open fun <Acc> fold(accum: Acc, f: (Acc, T) -> Acc): Acc {
        val accum1 = this.i1.fold(accum, f)
        return this.i2.fold(accum1, f)
    }

    public open fun <Residual, B, R> tryFold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> {
        val acc =
            run {
                val tryBranch =
                    (
                        run<R> {
                            var tryFoldAcc4 = init
                            for (tryFoldItem5 in this.i1) {
                                tryFoldAcc4 =
                                    when (val tryBranch6 = f(tryFoldAcc4, tryFoldItem5).branch()) {
                                        is ControlFlow.Continue -> tryBranch6.value
                                        is ControlFlow.Break -> return@run (fromResidualRFn)(tryBranch6.value)
                                    }
                            }
                            (fromOutputRFn)(tryFoldAcc4)
                        }
                    ).branch()
                when (tryBranch) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            }
        return run<R> {
            var tryFoldAcc7 = acc
            for (tryFoldItem8 in this.i2) {
                tryFoldAcc7 =
                    when (val tryBranch9 = f(tryFoldAcc7, tryFoldItem8).branch()) {
                        is ControlFlow.Continue -> tryBranch9.value
                        is ControlFlow.Break -> return@run (fromResidualRFn)(tryBranch9.value)
                    }
            }
            (fromOutputRFn)(tryFoldAcc7)
        }
    }

    public open fun last(): T? = this.nextBack()

    public open fun iteratorGetUnchecked(idx: Usize): T {
        // SAFETY: The TrustedRandomAccess contract requires that callers only pass an index
        // that is in bounds.
        return run {
            val idxInt = idx.toIndex()
            val i1Len = this.i1.size
            if (idxInt < i1Len) {
                this.i1[idxInt]
            } else {
                this.i2[idxInt - i1Len]
            }
        }
    }

    public open fun nextBack(): T? =
        when (val matchVal = this.i2.removeLastOrNull()) {
            null -> {
                // most of the time, the iterator will either always
                // call next(), or always call nextBack(). By swapping
                // the iterators once the first one is empty, we ensure
                // that the first branch is taken as often as possible,
                // without sacrificing correctness, as i2 is empty anyways
                swap(this.i1, this.i2)
                this.i2.removeLastOrNull()
            }
            else -> {
                val value = matchVal
                value
            }
        }

    public open fun advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> =
        run {
            val matchVal =
                run {
                    val advN10 = n
                    val advAvail11 = this.i2.size.toUsize()
                    repeat(minOf(advN10, advAvail11).toIndex()) { this.i2.removeLast() }
                    if (advN10 <= advAvail11) {
                        Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                    } else {
                        Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(
                            NonZero.newUnchecked<NonZeroUsizeInner, Usize>(advN10 - advAvail11),
                        )
                    }
                }
            when (matchVal) {
                is Result.Ok -> {
                    Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                }
                is Result.Err -> {
                    val remaining = matchVal.errValue()
                    swap(this.i1, this.i2)
                    run {
                        val advN12 = remaining.get()
                        val advAvail13 = this.i2.size.toUsize()
                        repeat(minOf(advN12, advAvail13).toIndex()) { this.i2.removeLast() }
                        if (advN12 <= advAvail13) {
                            Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                        } else {
                            Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(
                                NonZero.newUnchecked<NonZeroUsizeInner, Usize>(advN12 - advAvail13),
                            )
                        }
                    }
                }
            }
        }

    public open fun <Acc> rfold(accum: Acc, f: (Acc, T) -> Acc): Acc {
        val accum1 = this.i2.asReversed().fold(accum, f)
        return this.i1.asReversed().fold(accum1, f)
    }

    public open fun <Residual, B, R> tryRfold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> {
        val acc =
            run {
                val tryBranch =
                    (
                        run<R> {
                            var tryFoldAcc14 = init
                            for (tryFoldItem15 in this.i2.asReversed()) {
                                tryFoldAcc14 =
                                    when (val tryBranch16 = f(tryFoldAcc14, tryFoldItem15).branch()) {
                                        is ControlFlow.Continue -> tryBranch16.value
                                        is ControlFlow.Break -> return@run (fromResidualRFn)(tryBranch16.value)
                                    }
                            }
                            (fromOutputRFn)(tryFoldAcc14)
                        }
                    ).branch()
                when (tryBranch) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            }
        return run<R> {
            var tryFoldAcc17 = acc
            for (tryFoldItem18 in this.i1.asReversed()) {
                tryFoldAcc17 =
                    when (val tryBranch19 = f(tryFoldAcc17, tryFoldItem18).branch()) {
                        is ControlFlow.Continue -> tryBranch19.value
                        is ControlFlow.Break -> return@run (fromResidualRFn)(tryBranch19.value)
                    }
            }
            (fromOutputRFn)(tryFoldAcc17)
        }
    }

    public open fun len(): Usize = this.i1.size.toUsize() + this.i2.size.toUsize()

    public open fun isEmpty(): Boolean = this.i1.isEmpty() && this.i2.isEmpty()

    public override val MAY_HAVE_SIDE_EFFECT: Boolean
        get() = Companion.MAY_HAVE_SIDE_EFFECT

    public companion object {
        public fun <T> new(i1: ArrayDeque<T>, i2: ArrayDeque<T>): IterMut<T> = IterMut(i1 = i1, i2 = i2)

        /**
         * Creates an empty `vecDeque.IterMut`.
         *
         * ```kotlin
         * import vecdeque.IterMut
         *
         * val iter: IterMut<UByte> = Default.default()
         * check(iter.len() == 0)
         * ```
         */
        public fun <T> default(): IterMut<T> = IterMut(i1 = ArrayDeque(), i2 = ArrayDeque())

        public val MAY_HAVE_SIDE_EFFECT: Boolean = false
    }
}
