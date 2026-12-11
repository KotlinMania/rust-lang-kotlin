// port-lint: source collections/vec_deque/into_iter.rs
package io.github.kotlinmania.rustlang.alloc.collections.vecdeque.intoiter

import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.VecDeque
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.WrappedIndex
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.fmt.DebugTuple
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.range.Bound
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeBounds
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.ptr.constptr.add
import io.github.kotlinmania.rustlang.core.ptr.constptr.len
import io.github.kotlinmania.rustlang.core.ptr.copyNonoverlapping
import io.github.kotlinmania.rustlang.core.ptr.mutptr.add
import io.github.kotlinmania.rustlang.core.ptr.mutptr.len
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.ptr.read
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asMutPtr
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * An owning iterator over the elements of a `VecDeque`.
 *
 * This `class` is created by the [intoIter] method on [VecDeque]
 * (provided by the [IntoIterator] trait). See its documentation for more.
 *
 * [intoIter]: VecDeque.intoIter
 */
public open class IntoIter<T, A : Allocator> internal constructor(
    innerCtorArg: VecDeque<T, A>,
) : TrustedLen,
    Iterable<T> {
    public var inner: VecDeque<T, A> = innerCtorArg
        internal set

    override fun iterator(): Iterator<T> =
        object : AbstractIterator<T>() {
            override fun computeNext() {
                when (val v = this@IntoIter.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    public open fun clone(): IntoIter<T, A> = IntoIter(inner)

    public open fun intoVecdeque(): VecDeque<T, A> = this.inner

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugTuple(f, "IntoIter").field(this.inner).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public open fun next(): T? = this.inner.popFront()

    public open fun sizeHint(): Pair<Int, Int?> {
        val len = this.inner.len()
        return Pair(len, len)
    }

    public open fun advanceBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
        val len = this.inner.len
        val rem =
            if (len < n) {
                this.inner.clear()
                n - len
            } else {
                this.inner.drain(
                    run {
                        val rEnd: Int = n
                        object : RangeBounds<Int> {
                            override fun startBound(): Bound<Int> = Bound.Unbounded()
                            override fun endBound(): Bound<Int> = Bound.Excluded(rEnd)
                        }
                    },
                )
                0
            }
        return run {
            val optRecv0 = NonZero.new<NonZeroUsizeInner, Int>(rem)
            val optDefault0 = Result.Ok<Unit, NonZero<Int, NonZeroUsizeInner>>(Unit)
            if (optRecv0 != null) optRecv0.let({ Result.Err<Unit, NonZero<Int, NonZeroUsizeInner>>(it) }) else optDefault0
        }
    }

    public open fun count(): Int = this.inner.len

    public open fun <Residual, B, R> tryFold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> {
        var init1 = init
        open class Guard<T, A : Allocator>(
            public var deque: VecDeque<T, A>,
            // `consumed <= deque.len` always holds.
            public var consumed: Int,
        ) {
            public open fun drop() {
                this.deque.len -= this.consumed
                this.deque.head = this.deque.toWrappedIndex(this.consumed)
            }
        }
        val guard = Guard(deque = this.inner, consumed = 0)
        val (head, tail) = guard.deque.asSlices()
        init1 =
            run {
                val tryBranch =
                    (
                        run<R> {
                            var tryFoldAcc1 = init1
                            for (tryFoldItem2 in head.map({ elem ->
                                guard.consumed += 1
                                elem
                            })) {
                                tryFoldAcc1 =
                                    when (val tryBranch3 = f(tryFoldAcc1, tryFoldItem2).branch()) {
                                        is ControlFlow.Continue -> tryBranch3.value
                                        is ControlFlow.Break -> return@run (fromResidualRFn)(tryBranch3.value)
                                    }
                            }
                            (fromOutputRFn)(tryFoldAcc1)
                        }
                    ).branch()
                ; when (tryBranch) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            }
        return run<R> {
            var tryFoldAcc4 = init1
            for (tryFoldItem5 in tail.map({ elem ->
                guard.consumed += 1
                elem
            })) {
                tryFoldAcc4 =
                    when (val tryBranch6 = f(tryFoldAcc4, tryFoldItem5).branch()) {
                        is ControlFlow.Continue -> tryBranch6.value
                        is ControlFlow.Break -> return@run (fromResidualRFn)(tryBranch6.value)
                    }
            }
            (fromOutputRFn)(tryFoldAcc4)
        }
    }

    public open fun <B> fold(init: B, f: (B, T) -> B): B =
        when (val matchVal = this.tryFold(init, { b, item -> Result.Ok<B, Nothing>(f(b, item)) }, { wArg0: B -> Result.fromOutput<B, Nothing>(wArg0) }, { wArg0: Result<Nothing, Nothing> -> Result.fromResidual<B, Nothing>(wArg0) })) {
            is Result.Ok -> {
                val b = matchVal.okValue()
                b
            }
            else -> error("unreachable")
        }

    public open fun last(): T? = this.inner.popBack()

    public open fun nextChunk(n: Int = 0): Result<List<T>, io.github.kotlinmania.rustlang.core.array.iter.IntoIter<T>> {
        val layout = this.inner.elemLayout
        val rawArr = MutableList(n) { MaybeUninit.uninit(layout) }
        val (head, tail) = this.inner.asSlices()
        if (head.size >= n) {
            for (i in 0 until n) {
                rawArr[i].write(head[i])
            }
            this.inner.head = this.inner.toWrappedIndex(n)
            this.inner.len -= n
            return Result.Ok<List<T>, io.github.kotlinmania.rustlang.core.array.iter.IntoIter<T>>(rawArr.map { it.assumeInit() })
        }
        for (i in head.indices) {
            rawArr[i].write(head[i])
        }
        val remaining = n - head.size
        return if (tail.size >= remaining) {
            for (i in 0 until remaining) {
                rawArr[head.size + i].write(tail[i])
            }
            this.inner.head = this.inner.toWrappedIndex(n)
            this.inner.len -= n
            Result.Ok<List<T>, io.github.kotlinmania.rustlang.core.array.iter.IntoIter<T>>(rawArr.map { it.assumeInit() })
        } else {
            for (i in tail.indices) {
                rawArr[head.size + i].write(tail[i])
            }
            val init = head.size + tail.size
            this.inner.head = WrappedIndex.zero()
            this.inner.len = 0
            Result.Err<List<T>, io.github.kotlinmania.rustlang.core.array.iter.IntoIter<T>>(
                io.github.kotlinmania.rustlang.core.array.iter.IntoIter
                    .newUnchecked(rawArr, Range(start = 0, end = init)),
            )
        }
    }

    public open fun nextBack(): T? = this.inner.popBack()

    public open fun advanceBackBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> {
        val len = this.inner.len
        val rem =
            if (len < n) {
                this.inner.clear()
                n - len
            } else {
                this.inner.truncate(len - n)
                0
            }
        return run {
            val optRecv7 = NonZero.new<NonZeroUsizeInner, Int>(rem)
            val optDefault7 = Result.Ok<Unit, NonZero<Int, NonZeroUsizeInner>>(Unit)
            if (optRecv7 != null) optRecv7.let({ Result.Err<Unit, NonZero<Int, NonZeroUsizeInner>>(it) }) else optDefault7
        }
    }

    public open fun <Residual, B, R> tryRfold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> {
        var init1 = init
        open class Guard<T, A : Allocator>(
            public var deque: VecDeque<T, A>,
            // `consumed <= deque.len` always holds.
            public var consumed: Int,
        ) {
            public open fun drop() {
                this.deque.len -= this.consumed
            }
        }
        val guard = Guard(deque = this.inner, consumed = 0)
        val (head, tail) = guard.deque.asSlices()
        init1 =
            run {
                val tryBranch =
                    (
                        run<R> {
                            var tryFoldAcc8 = init1
                            for (tryFoldItem9 in tail
                                .map({ elem ->
                                    guard.consumed += 1
                                    elem
                                })
                                .asReversed()) {
                                tryFoldAcc8 =
                                    when (val tryBranch10 = f(tryFoldAcc8, tryFoldItem9).branch()) {
                                        is ControlFlow.Continue -> tryBranch10.value
                                        is ControlFlow.Break -> return@run (fromResidualRFn)(tryBranch10.value)
                                    }
                            }
                            (fromOutputRFn)(tryFoldAcc8)
                        }
                    ).branch()
                ; when (tryBranch) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            }
        return run<R> {
            var tryFoldAcc11 = init1
            for (tryFoldItem12 in head
                .map({ elem ->
                    guard.consumed += 1
                    elem
                })
                .asReversed()) {
                tryFoldAcc11 =
                    when (val tryBranch13 = f(tryFoldAcc11, tryFoldItem12).branch()) {
                        is ControlFlow.Continue -> tryBranch13.value
                        is ControlFlow.Break -> return@run (fromResidualRFn)(tryBranch13.value)
                    }
            }
            (fromOutputRFn)(tryFoldAcc11)
        }
    }

    public open fun <B> rfold(init: B, f: (B, T) -> B): B =
        when (val matchVal = this.tryRfold(init, { b, item -> Result.Ok<B, Nothing>(f(b, item)) }, { wArg0: B -> Result.fromOutput<B, Nothing>(wArg0) }, { wArg0: Result<Nothing, Nothing> -> Result.fromResidual<B, Nothing>(wArg0) })) {
            is Result.Ok -> {
                val b = matchVal.okValue()
                b
            }
            else -> error("unreachable")
        }

    public open fun isEmpty(): Boolean = this.inner.isEmpty()

    public companion object {
        public operator fun <T, A : Allocator> invoke(
            inner: VecDeque<T, A>,
        ): IntoIter<T, A> =
            IntoIter<T, A>(
                innerCtorArg = inner,
            )

        public fun <T, A : Allocator> new(inner: VecDeque<T, A>): IntoIter<T, A> = IntoIter(inner = inner)
    }
}
