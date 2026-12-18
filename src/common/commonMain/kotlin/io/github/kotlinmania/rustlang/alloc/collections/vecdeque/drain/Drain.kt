// port-lint: source collections/vec_deque/drain.rs
package io.github.kotlinmania.rustlang.alloc.collections.vecdeque.drain

import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.VecDeque
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.WrappedIndex
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.fmt.DebugTuple
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.marker.PhantomData
import io.github.kotlinmania.rustlang.core.mem.needsDrop
import io.github.kotlinmania.rustlang.core.ops.range.Bound
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeBounds
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.dropInPlace
import io.github.kotlinmania.rustlang.core.ptr.mutptr.len
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * A draining iterator over the elements of a `VecDeque`.
 *
 * This `class` is created by the [drain] method on [VecDeque]. See its
 * documentation for more.
 *
 * [drain]: VecDeque.drain
 */
public open class Drain<T, A : Allocator> internal constructor(
    dequeCtorArg: NonNull,
    internal val dequeRef: VecDeque<T, A>,
    // drainStart is stored in deque.len
    public var drainLen: Usize,
    // index into the logical array, not the physical one (always lies in [0..deque.len))
    public var idx: Usize,
    // number of elements after the drained range
    public var tailLen: Usize,
    public var remaining: Usize,
    // Needed to make Drain covariant over T
    public var marker: PhantomData<T>,
) : Iterable<T>,
    AutoCloseable {
    // We can't just use a VecDeque<T, A>, as that would make Drain invariant over T
    // and we want it to be covariant instead
    public var deque: NonNull = dequeCtorArg
        internal set

    override fun iterator(): Iterator<T> =
        object : AbstractIterator<T>() {
            override fun computeNext() {
                when (val v = this@Drain.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    override fun close() {
        this.drop()
    }

    // Only returns pointers to the slices, as that's all we need
    // to drop them. May only be called if `self.remaining != 0`.
    public open fun asSlices(): Pair<MutPtr, MutPtr> {
        val deque = this.dequeRef
        val logicalRemainingRange = Range(start = this.idx, end = this.idx + this.remaining)
        val (aRange, bRange) =
            deque.sliceRanges(
                (logicalRemainingRange.clone()).let { rbRange0 ->
                    object : RangeBounds<Usize> {
                        override fun startBound(): Bound<Usize> = Bound.Included(rbRange0.start)
                        override fun endBound(): Bound<Usize> = Bound.Excluded(rbRange0.end)
                    }
                },
                logicalRemainingRange.end,
            )
        return Pair(deque.bufferRange(aRange), deque.bufferRange(bRange))
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugTuple(f, "Drain")
                .field(this.drainLen)
                .field(this.idx)
                .field(this.tailLen)
                .field(this.remaining)
                .finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public open fun drop() {
        open class DropGuard<T, A : Allocator>(
            public var value: Drain<T, A>,
        ) {
            public var field0: Drain<T, A>
                get() = value
                set(v) {
                    value = v
                }

            // Dropping `guard` handles moving the remaining elements into place.
            public open fun drop() {
                if (needsDrop<T>() && this.value.remaining != Usize.ZERO) {
                    // SAFETY: We just checked that `self.remaining != 0`.
                    run {
                        val (front, back) = this.value.asSlices()
                        dropInPlace<MutableList<T>>(front)
                        dropInPlace<MutableList<T>>(back)
                    }
                }
                // ignore-tidy-undocumented-unchecked
                val sourceDeque = this.value.dequeRef
                val drainLen = this.value.drainLen
                val headLen = sourceDeque.len
                // #elements in front of the drain
                val tailLen = this.value.tailLen
                // #elements behind the drain
                val newLen = headLen + tailLen
                if (sourceDeque.elemLayout.sizeBytes == 0L) {
                    // no need to copy around any memory if T is a ZST
                    sourceDeque.len = newLen
                    return
                }
                // Next, we will fill the hole left by the drain with as few writes as possible.
                // The code below handles the following control flow and reduces the amount of
                // branches under the assumption that `headLen == 0 || tailLen == 0`, i.e.
                // draining at the front or at the back of the dequeue is especially common.
                //
                // H = "head index" = `deque.head`
                // h = elements in front of the drain
                // d = elements in the drain
                // t = elements behind the drain
                //
                // Note that the buffer may wrap at any point and the wrapping is handled by
                // `wrapCopy` and `toPhysicalIdx`.
                //
                // Case 1: if `headLen == 0 && tailLen == 0`
                // Everything was drained, reset the head index back to 0.
                // H
                // [ . . . . . d d d d . . . . . ]
                // H
                // [ . . . . . . . . . . . . . . ]
                //
                // Case 2: else if `tailLen == 0`
                // Don't move data or the head index.
                // H
                // [ . . . h h h h d d d d . . . ]
                // H
                // [ . . . h h h h . . . . . . . ]
                //
                // Case 3: else if `headLen == 0`
                // Don't move data, but move the head index.
                // H
                // [ . . . d d d d t t t t . . . ]
                // H
                // [ . . . . . . . t t t t . . . ]
                //
                // Case 4: else if `tailLen <= headLen`
                // Move data, but not the head index.
                // H
                // [ . . h h h h d d d d t t . . ]
                // H
                // [ . . h h h h t t . . . . . . ]
                //
                // Case 5: else
                // Move data and the head index.
                // H
                // [ . . h h d d d d t t t t . . ]
                // H
                // [ . . . . . . h h t t t t . . ]
                // When draining at the front (`.drain(.. n)`) or at the back (`.drain(n ..)`),
                // we don't need to copy any data. The number of elements copied would be 0.
                if (headLen != Usize.ZERO && tailLen != Usize.ZERO) {
                    // Marking this function as cold helps LLVM to eliminate it entirely if
                    // this branch is never taken.
                    // We use `@cold` instead of `@inline(never)`, because inlining this
                    // function into the general case (`.drain(n .. m)`) is fine.
                    // See `tests / codegen - llvm / vecdeque - drain.rs` for a test.
                    fun <T, A : Allocator> joinHeadAndTailWrapping(
                        sourceDeque1: VecDeque<T, A>,
                        drainLen1: Usize,
                        headLen1: Usize,
                        tailLen1: Usize,
                    ) {
                        // Pick whether to move the head or the tail here.
                        val src: WrappedIndex
                        val dst: WrappedIndex
                        val len: Usize
                        if (headLen1 < tailLen1) {
                            src = sourceDeque1.head
                            dst = sourceDeque1.toWrappedIndex(drainLen1)
                            len = headLen1
                        } else {
                            src = sourceDeque1.toWrappedIndex(headLen1 + drainLen1)
                            dst = sourceDeque1.toWrappedIndex(headLen1)
                            len = tailLen1
                        }
                        // ignore-tidy-undocumented-unchecked
                        run {
                            sourceDeque1.wrapCopy(src, dst, len)
                        }
                    }
                    joinHeadAndTailWrapping(sourceDeque, drainLen, headLen, tailLen)
                }
                if (newLen == Usize.ZERO) {
                    // Special case: If the entire deque was drained, reset the head back to 0,
                    // like `.clear()` does.
                    sourceDeque.head = WrappedIndex.zero()
                } else if (headLen < tailLen) {
                    // If we moved the head above, then we need to adjust the head index here.
                    sourceDeque.head = sourceDeque.toWrappedIndex(drainLen)
                }
                sourceDeque.len = newLen
            }
        }
        val guard = DropGuard(this)
        try {
            if (needsDrop<T>() && guard.value.remaining != Usize.ZERO) {
                // SAFETY: We just checked that `self.remaining != 0`.
                val (front, back) = guard.value.asSlices()
                // since idx is a logical index, we don't need to worry about wrapping.
                guard.value.idx += front.len()
                guard.value.remaining -= front.len()
                // SAFETY: This can't have been dropped before since
                // `idx` & `remaining` track what's been dropped.
                dropInPlace<MutableList<T>>(front)
                guard.value.remaining = Usize.ZERO
                // SAFETY: Ditto.
                dropInPlace<MutableList<T>>(back)
            }
        } finally {
            guard.drop()
        }
    }

    public open fun next(): T? {
        if (this.remaining == Usize.ZERO) {
            return null
        }
        val wrappedIdx = this.dequeRef.toWrappedIndex(this.idx)
        this.idx += Usize.ONE
        this.remaining -= Usize.ONE
        return this.dequeRef.bufferRead(wrappedIdx)
    }

    public open fun sizeHint(): Pair<Usize, Usize?> {
        val len = this.remaining
        return Pair(len, len)
    }

    public open fun nextBack(): T? {
        if (this.remaining == Usize.ZERO) {
            return null
        }
        this.remaining -= Usize.ONE
        val wrappedIdx = this.dequeRef.toWrappedIndex(this.idx + this.remaining)
        return this.dequeRef.bufferRead(wrappedIdx)
    }

    public companion object {
        public fun <T, A : Allocator> new(deque: VecDeque<T, A>, drainStart: Usize, drainLen: Usize): Drain<T, A> {
            val origLen = (deque.len).also { deque.len = drainStart }
            val tailLen = origLen - drainStart - drainLen
            return Drain<T, A>(
                dequeCtorArg = NonNull.from(deque),
                dequeRef = deque,
                drainLen = drainLen,
                idx = drainStart,
                tailLen = tailLen,
                remaining = drainLen,
                marker = PhantomData(),
            )
        }
    }
}
