package io.github.kotlinmania.rustlang.alloc.collections.vecdeque

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.fmt.fmt
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TransparentTypeLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.allocateNativeCell
import io.github.kotlinmania.rustlang.core.mem.kmPartialCompareValues
import io.github.kotlinmania.rustlang.core.num.absDiff
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Associated functions have the following preconditions:
 *
 * - `src` needs to be a valid range: `src.start <= src.end <= self.len()`.
 * - The buffer must have enough spare capacity: `self.capacity() - self.len() >= src.len()`.
 */
public interface SpecExtendFromWithin {
    public fun specExtendFromWithin(src: Range<Usize>)

    public fun specPrependFromWithin(src: Range<Usize>)
}

/**
 * Returns the index in the underlying buffer for a given logical element index.
 */
public fun wrapIndex(logicalIndex: Usize, capacity: Usize): WrappedIndex {
    check((logicalIndex == Usize.ZERO && capacity == Usize.ZERO) || logicalIndex < capacity || (logicalIndex - capacity) < capacity)
    return if (logicalIndex >= capacity) {
        WrappedIndex(logicalIndex - capacity, fieldLayout = PrimitiveLayouts.USIZE)
    } else {
        WrappedIndex(logicalIndex, fieldLayout = PrimitiveLayouts.USIZE)
    }
}

/**
 * Represents an index that can be safely used to index the VecDeque buffer.
 * It exists as a separate type to avoid passing logical (unwrapped) indices to various
 * VecDeque functions by accident.
 *
 * The invariant of this index is that it is always < VecDeque capacity, unless the VecDeque
 * is empty (in that case the index can be 0 when the capacity is 0).
 */
public open class WrappedIndex internal constructor(
    public val fieldStorage: MutPtr,
    public val fieldLayout: TypeLayout<Usize> = PrimitiveLayouts.USIZE,
) {
    public var field0: Usize
        get() = value
        set(v) {
            value = v
        }

    public var value: Usize
        get() = fieldLayout.readNative(fieldStorage.rawAddress)
        set(value) {
            fieldLayout.writeNative(fieldStorage.rawAddress, value)
        }

    internal constructor(value: Usize, fieldLayout: TypeLayout<Usize> = PrimitiveLayouts.USIZE) : this(allocateNativeCell(value, fieldLayout), fieldLayout)

    public fun pointerLayout(): TypeLayout<WrappedIndex> = TransparentTypeLayout(fieldLayout, { ptr, layout -> WrappedIndex(ptr, layout) }, { it.value })

    public open fun clone(): WrappedIndex = WrappedIndex(value, fieldLayout)

    /**
     * Safety invariant: the newly constructed index must still be in-bounds for the VecDeque
     */
    public open fun add(offset: Usize): WrappedIndex = WrappedIndex(this.value + offset, fieldLayout = PrimitiveLayouts.USIZE)

    /**
     * Safety invariant: the newly constructed index must still be in-bounds for the VecDeque
     */
    public open fun sub(offset: Usize): WrappedIndex {
        check(this.value >= offset)
        return WrappedIndex(this.value - offset, fieldLayout = PrimitiveLayouts.USIZE)
    }

    public open fun absDiff(other: WrappedIndex): Usize = this.value.absDiff(other.value)

    public open fun asIndex(): Usize = this.value

    public open fun isZero(): Boolean = this.value == Usize.ZERO

    public open fun addUsize(rhs: Usize): Usize = this.value + rhs

    public open fun fmt(f: StringBuilder): Result<Unit, Error> = this.value.fmt(f)

    public open fun eq(other: Usize): Boolean = (this.value == other)

    public open fun partialCmp(other: Usize): Ordering? =
        kmPartialCompareValues(this.value, other)?.let { cmpSign ->
            when {
                cmpSign < 0 -> Ordering.Less
                cmpSign > 0 -> Ordering.Greater
                else -> Ordering.Equal
            }
        }

    public open operator fun plus(rhs: Usize): Usize = this.addUsize(rhs)

    public open operator fun compareTo(other: Usize): Int =
        when (this.partialCmp(other)) {
            Ordering.Less -> -1
            Ordering.Greater -> 1
            else -> 0
        }

    public companion object {
        public operator fun invoke(value: Usize, fieldLayout: TypeLayout<Usize> = PrimitiveLayouts.USIZE): WrappedIndex = WrappedIndex(value, fieldLayout)

        public fun fromFieldStorage(fieldStorage: MutPtr, fieldLayout: TypeLayout<Usize> = PrimitiveLayouts.USIZE): WrappedIndex = WrappedIndex(fieldStorage, fieldLayout)

        /**
         * The newly constructed index has to be in-bounds for the VecDeque
         * that uses the index.
         */
        public fun fromArbitraryNumber(index: Usize, fieldLayout: TypeLayout<Usize> = PrimitiveLayouts.USIZE): WrappedIndex = WrappedIndex(index, fieldLayout = fieldLayout)

        public fun zero(fieldLayout: TypeLayout<Usize> = PrimitiveLayouts.USIZE): WrappedIndex = WrappedIndex(Usize.ZERO, fieldLayout = fieldLayout)
    }
}
