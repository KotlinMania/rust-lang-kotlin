// port-lint: source iter/sources/repeat.rs
package io.github.kotlinmania.rustlang.core.iter.sources.repeat

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Creates a new iterator that endlessly repeats a single element.
 *
 * The `repeat()` function repeats a single value over and over again.
 *
 * Infinite iterators like `repeat()` are often used with adapters like
 * [Iterator.take], in order to make them finite.
 *
 * If you know the number of repetitions in advance, consider using [repeatN]
 * instead, as it is more efficient and conveys the intent more clearly.
 *
 * Use [str.repeat] instead of this function if you just want to repeat
 * a char/string `n` times.
 *
 * If the element type of the iterator you need does not implement `Clone`,
 * or if you do not want to keep the repeated element in memory, you can
 * instead use the [repeatWith] function.
 *
 * [str.repeat]: ../../std/primitive.str.html#method.repeat
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.repeat
 *
 * // the number four 4ever:
 * var fours = repeat(4)
 * check(4 == fours.next())
 * check(4 == fours.next())
 * check(4 == fours.next())
 * check(4 == fours.next())
 * check(4 == fours.next())
 * // yup, still four
 * check(4 == fours.next())
 * ```
 *
 * Going finite with [Iterator.take]:
 *
 * ```kotlin
 * // that last example was too many fours. Let's only have four fours.
 * var fourFours = List(4) { 4 }
 * check(4 == fourFours.next())
 * check(4 == fourFours.next())
 * check(4 == fourFours.next())
 * check(4 == fourFours.next())
 * // ... and now we're done
 * check(null == fourFours.next())
 * ```
 */
public fun <T : Clone<T>> repeat(elt: T): Repeat<T> = Repeat(element = elt)

/**
 * An iterator that repeats an element endlessly.
 *
 * This `class` is created by the [repeat] function. See its documentation for more.
 */
public open class Repeat<A>(
    public var element: A,
) {
    public open fun clone(): Repeat<A> = Repeat(element)

    public companion object
}

public fun <A : Clone<A>> Repeat<A>.next(): A? = this.element.clone()

public fun <A : Clone<A>> Repeat<A>.sizeHint(): Pair<Usize, Usize?> = Pair(Usize.MAX, null)

public fun <A : Clone<A>> Repeat<A>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    // Advancing an infinite iterator of a single element is a no-op.
    return Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
}

public fun <A : Clone<A>> Repeat<A>.nth(n: Usize): A? = this.element.clone()

/**
 * Consumes the iterator and panics.
 *
 * # Panics
 *
 * This method always panics because `Repeat` is infinite.
 */
public fun <A : Clone<A>> Repeat<A>.last(): A? {
    error("iterator is infinite")
}

/**
 * Consumes the iterator and panics.
 *
 * # Panics
 *
 * This method always panics because `Repeat` is infinite.
 */
public fun <A : Clone<A>> Repeat<A>.count(): Usize {
    error("iterator is infinite")
}

public class RepeatIteratorAdapter<A : Clone<A>>(
    public val value: Repeat<A>,
) : Iterator<RepeatIteratorAdapter<A>, A> {
    public override fun next(): A? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <A : Clone<A>> Repeat<A>.asIterator(): RepeatIteratorAdapter<A> = RepeatIteratorAdapter<A>(this)

public fun <A : Clone<A>> Repeat<A>.nextBack(): A? = this.element.clone()

public fun <A : Clone<A>> Repeat<A>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    // Advancing an infinite iterator of a single element is a no-op.
    return Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
}

public fun <A : Clone<A>> Repeat<A>.nthBack(n: Usize): A? = this.element.clone()

public class RepeatDoubleEndedIteratorAdapter<A : Clone<A>>(
    public val value: Repeat<A>,
) : DoubleEndedIterator<RepeatDoubleEndedIteratorAdapter<A>, A> {
    public override fun next(): A? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): A? = this.value.nextBack()
}

public fun <A : Clone<A>> Repeat<A>.asDoubleEndedIterator(): RepeatDoubleEndedIteratorAdapter<A> = RepeatDoubleEndedIteratorAdapter<A>(this)
