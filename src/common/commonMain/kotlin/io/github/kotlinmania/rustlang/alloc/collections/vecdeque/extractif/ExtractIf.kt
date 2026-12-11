// port-lint: source collections/vec_deque/extract_if.rs
package io.github.kotlinmania.rustlang.alloc.collections.vecdeque.extractif

import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.VecDeque
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.ops.range.Bound
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeBounds
import io.github.kotlinmania.rustlang.core.ptr.constptr.add
import io.github.kotlinmania.rustlang.core.ptr.constptr.len
import io.github.kotlinmania.rustlang.core.ptr.mutptr.add
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.ptr.read
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * An iterator which uses a closure to determine if an element should be removed.
 *
 * This struct is created by [VecDeque.extractIf].
 * See its documentation for more.
 *
 * # Example
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.collections.vecdeque.ExtractIf
 *
 * @feature(vecDequeExtractIf)
 * internal fun doctestEntry() {
 *     var v = ArrayDeque(listOf(0, 1, 2))
 *     val iter = v.extractIf(0 until 0, { x -> x % 2 == 0 })
 * }
 * ```
 */
public open class ExtractIf<T, F, A : Allocator> internal constructor(
    vecCtorArg: VecDeque<T, A>,
    /**
     * The index of the item that will be inspected by the next call to `next`.
     */
    public var idx: Int,
    /**
     * Elements at and beyond this point will be retained. Must be equal or smaller than `oldLen`.
     */
    public var end: Int,
    /**
     * The number of items that have been drained (removed) thus far.
     */
    public var del: Int,
    /**
     * The original length of `vec` prior to draining.
     */
    public var oldLen: Int,
    /**
     * The filter test predicate.
     */
    public var pred: F,
) : AutoCloseable {
    public var vec: VecDeque<T, A> = vecCtorArg
        internal set

    override fun close() {
        this.drop()
    }

    /**
     * Returns a reference to the underlying allocator.
     */
    public open fun allocator(): A = this.vec.allocator()

    public open fun drop() {
        if (this.del > 0) {
            val src = this.vec.toWrappedIndex(this.idx)
            val dst = this.vec.toWrappedIndex(this.idx - this.del)
            val len = this.oldLen - this.idx
            // SAFETY: Trailing unchecked items must be valid since we never touch them.
            this.vec.wrapCopy(src, dst, len)
        }
        this.vec.len = this.oldLen - this.del
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Error> {
        val peek =
            if (this.idx < this.end) {
                val idx = this.vec.toWrappedIndex(this.idx)
                // This has to use pointer arithmetic as `self.vec[self.idx]` or
                // `self.vec.getUnchecked(self.idx)` wouldn't work since we
                // temporarily set the length of `self.vec` to zero.
                //
                // SAFETY:
                // Since `self.idx` is smaller than `self.end` and `self.end` is
                // smaller than `self.oldLen`, `idx` is valid for indexing the
                // buffer. Also, per the invariant of `self.idx`, this element
                // has not been inspected/moved out yet.
                this.vec.bufferRead(idx)
            } else {
                null
            }
        return run {
            DebugStruct(f, "ExtractIf").field("peek", peek).finishNonExhaustive()
            Result.Ok<Unit, Error>(Unit)
        }
    }

    public companion object {
        public operator fun <T, F, A : Allocator> invoke(
            vec: VecDeque<T, A>,
            idx: Int,
            end: Int,
            del: Int,
            oldLen: Int,
            pred: F,
        ): ExtractIf<T, F, A> =
            ExtractIf<T, F, A>(
                vecCtorArg = vec,
                idx = idx,
                end = end,
                del = del,
                oldLen = oldLen,
                pred = pred,
            )

        public fun <T, F, A : Allocator, R : RangeBounds<Int>> new(vec: VecDeque<T, A>, pred: F, range: R): ExtractIf<T, F, A> {
            val oldLen = vec.len()
            val structVal =
                run {
                    val sliceBoundEnd = oldLen
                    val sliceStart =
                        when (val sb = (range).startBound()) {
                            is Bound.Included -> sb.value
                            is Bound.Excluded -> sb.value + 1
                            is Bound.Unbounded -> 0
                        }
                    val sliceEnd =
                        when (val eb = (range).endBound()) {
                            is Bound.Included -> eb.value + 1
                            is Bound.Excluded -> eb.value
                            is Bound.Unbounded -> sliceBoundEnd
                        }
                    check(sliceStart <= sliceEnd && sliceEnd <= sliceBoundEnd)
                    Range(sliceStart, sliceEnd)
                }
            val start = structVal.start
            val end = structVal.end
            // Guard against the deque getting leaked (leak amplification)
            vec.len = 0
            return ExtractIf(vec = vec, idx = start, del = 0, end = end, oldLen = oldLen, pred = pred)
        }
    }
}

public fun <T, A : Allocator> (ExtractIf<T, (T) -> Boolean, A>).next(): T? {
    while (this.idx < this.end) {
        val i = this.idx
        val idx = this.vec.toWrappedIndex(i)
        // SAFETY:
        // We know that `i<self.end` from the if guard and that `self.end <= self.oldLen` from
        // the validity of `Self`. Therefore `i` points to an element within `vec`.
        //
        // Additionally, the i-th element is valid because each element is visited at most once
        // and it is the first time we access vec[i].
        //
        // Note: we can't use `vec.getMut(i).unwrap()` here since the precondition for that
        // function is that i < vec.len, but we've set vec's length to zero.
        val cur = this.vec.bufferRead(idx)
        val drained = (this.pred)(cur)
        this.idx += 1
        if (drained) {
            this.del += 1
            return cur
        } else if (this.del > 0) {
            val holeSlot = this.vec.toWrappedIndex(i - this.del)
            // SAFETY: `self.del` > 0, so the hole slot must not overlap with current element.
            // We use copy for move, and never touch this element again.
            this.vec.wrapCopy(idx, holeSlot, 1)
        }
    }
    return null
}

public fun <T, A : Allocator> (ExtractIf<T, (T) -> Boolean, A>).sizeHint(): Pair<Int, Int?> = Pair(0, this.end - this.idx)
