// rust-kotlin: manual
// port-lint: source slice/iter.rs
package io.github.kotlinmania.rustlang.core.slice.iter

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.fmt.DebugTuple
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.FusedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

private class SliceCursor<T, L : List<T>>(
    val slice: L,
    var start: Int,
    var end: Int,
) {
    fun len(): Usize = if (end <= start) Usize.ZERO else (end - start).toUsize()

    fun isEmpty(): Boolean = start >= end

    fun next(): T? = if (start >= end) null else slice[start++]

    fun nextBack(): T? = if (start >= end) null else slice[--end]

    fun last(): T? = nextBack()

    fun advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
        val rem = len()
        return if (n <= rem) {
            start += n.toCount()
            Result.Ok(Unit)
        } else {
            start = end
            Result.Err(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(n - rem))
        }
    }

    fun advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
        val rem = len()
        return if (n <= rem) {
            end -= n.toCount()
            Result.Ok(Unit)
        } else {
            end = start
            Result.Err(NonZero.newUnchecked<NonZeroUsizeInner, Usize>(n - rem))
        }
    }

    fun nth(n: Usize): T? {
        if (n >= len()) {
            start = end
            return null
        }
        start += n.toCount()
        return next()
    }

    fun nthBack(n: Usize): T? {
        if (n >= len()) {
            end = start
            return null
        }
        end -= n.toCount()
        return nextBack()
    }

    fun <B> fold(init: B, f: (B, T) -> B): B {
        var acc = init
        while (start < end) {
            acc = f(acc, slice[start++])
        }
        return acc
    }

    fun <B> rfold(init: B, f: (B, T) -> B): B {
        var acc = init
        while (start < end) {
            acc = f(acc, slice[--end])
        }
        return acc
    }
}

/**
 * Immutable slice iterator (`core::slice::Iter`).
 *
 * Created by `iter()` on slices, arrays, and `Vec`.
 */
public open class Iter<T> internal constructor(
    slice: List<T>,
    start: Int = 0,
    end: Int = slice.size,
) : Iterator<Iter<T>, T>,
    DoubleEndedIterator<Iter<T>, T>,
    ExactSizeIterator<Iter<T>, T>,
    FusedIterator,
    TrustedLen,
    Default<Iter<T>>,
    Clone<Iter<T>>,
    Iterable<T> {
    private val cursor = SliceCursor(slice, start, end)

    /** Views the remaining unyielded elements as a subslice. */
    public open fun asSlice(): List<T> = cursor.slice.subList(cursor.start, cursor.end)

    public open fun asRef(): List<T> = asSlice()

    public override fun clone(): Iter<T> = Iter(cursor.slice, cursor.start, cursor.end)

    public override fun default(): Iter<T> = Companion.default()

    public override fun next(): T? = cursor.next()

    public override fun nextBack(): T? = cursor.nextBack()

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val exact = cursor.len()
        return Pair(exact, exact)
    }

    public override fun len(): Usize = cursor.len()

    public override fun isEmpty(): Boolean = cursor.isEmpty()

    public override fun count(): Usize = cursor.len()

    public override fun last(): T? = cursor.last()

    public override fun nth(n: Usize): T? = cursor.nth(n)

    public override fun nthBack(n: Usize): T? = cursor.nthBack(n)

    public override fun advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = cursor.advanceBy(n)

    public override fun advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = cursor.advanceBackBy(n)

    public override fun <B> fold(init: B, f: (B, T) -> B): B = cursor.fold(init, f)

    public override fun <B> rfold(init: B, f: (B, T) -> B): B = cursor.rfold(init, f)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> {
        DebugTuple(f, "Iter").field(asSlice()).finish()
        return Result.Ok(Unit)
    }

    public override fun iterator(): kotlin.collections.Iterator<T> =
        object : AbstractIterator<T>() {
            override fun computeNext() {
                when (val v = this@Iter.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    public companion object {
        public fun <T> new(slice: List<T>): Iter<T> = Iter(slice)

        public fun <T> default(): Iter<T> = Iter(emptyList())
    }
}

/**
 * Mutable slice iterator (`core::slice::IterMut`).
 *
 * Created by `iterMut()` on mutable slices, arrays, and `Vec`.
 */
public open class IterMut<T> internal constructor(
    slice: MutableList<T>,
    start: Int = 0,
    end: Int = slice.size,
) : Iterator<IterMut<T>, T>,
    DoubleEndedIterator<IterMut<T>, T>,
    ExactSizeIterator<IterMut<T>, T>,
    FusedIterator,
    TrustedLen,
    Default<IterMut<T>>,
    Iterable<T> {
    private val cursor = SliceCursor(slice, start, end)

    /** Views the remaining unyielded elements as an immutable subslice. */
    public open fun asSlice(): List<T> = cursor.slice.subList(cursor.start, cursor.end)

    /** Views the remaining unyielded elements as a mutable subslice. */
    public open fun intoSlice(): MutableList<T> = cursor.slice.subList(cursor.start, cursor.end)

    public override fun default(): IterMut<T> = Companion.default()

    public override fun next(): T? = cursor.next()

    public override fun nextBack(): T? = cursor.nextBack()

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val exact = cursor.len()
        return Pair(exact, exact)
    }

    public override fun len(): Usize = cursor.len()

    public override fun isEmpty(): Boolean = cursor.isEmpty()

    public override fun count(): Usize = cursor.len()

    public override fun last(): T? = cursor.last()

    public override fun nth(n: Usize): T? = cursor.nth(n)

    public override fun nthBack(n: Usize): T? = cursor.nthBack(n)

    public override fun advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = cursor.advanceBy(n)

    public override fun advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = cursor.advanceBackBy(n)

    public override fun <B> fold(init: B, f: (B, T) -> B): B = cursor.fold(init, f)

    public override fun <B> rfold(init: B, f: (B, T) -> B): B = cursor.rfold(init, f)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> {
        DebugTuple(f, "IterMut").field(asSlice()).finish()
        return Result.Ok(Unit)
    }

    public override fun iterator(): kotlin.collections.Iterator<T> =
        object : AbstractIterator<T>() {
            override fun computeNext() {
                when (val v = this@IterMut.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    public companion object {
        public fun <T> new(slice: MutableList<T>): IterMut<T> = IterMut(slice)

        public fun <T> default(): IterMut<T> = IterMut(mutableListOf())
    }
}
