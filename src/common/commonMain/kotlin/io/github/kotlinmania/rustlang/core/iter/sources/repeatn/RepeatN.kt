// port-lint: source iter/sources/repeat_n.rs
package io.github.kotlinmania.rustlang.core.iter.sources.repeatn

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.num.checkedSub
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * Creates a new iterator that repeats a single element a given number of times.
 *
 * The `repeatN()` function repeats a single value exactly `n` times.
 *
 * This is very similar to using [repeat] with [Iterator.take],
 * but `repeatN()` can return the original value, rather than always cloning.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.repeatN
 *
 * // four of the number four:
 * var fourFours = repeatN(4, 4)
 * check(4 == fourFours.next())
 * check(4 == fourFours.next())
 * check(4 == fourFours.next())
 * check(4 == fourFours.next())
 * // no more fours
 * check(null == fourFours.next())
 * ```
 *
 * For non-`Copy` types,
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.repeatN
 *
 * val v: Vec<Int, Global> = Vec.withCapacity(123)
 * var it = repeatN(v, 5)
 * for (i in 0 until 4) {
 *     // It starts by cloning things
 *     val cloned = it.next()!!
 *     check(cloned.len() == 0)
 *     check(cloned.capacity() == 0)
 * }
 * // ... but the last item is the original one
 * val last = it.next()!!
 * check(last.len() == 0)
 * check(last.capacity() == 123)
 * // ... and now we're done
 * check(null == it.next())
 * ```
 */
public fun <T : Clone<T>> repeatN(element: T, count: Usize): RepeatN<T> = RepeatN(inner = RepeatNInner.new(element, count))

public open class RepeatNInner<T> internal constructor(
    countCtorArg: NonZero<Usize, NonZeroUsizeInner>,
    public var element: T,
) {
    public var count: NonZero<Usize, NonZeroUsizeInner> = countCtorArg
        internal set

    public open fun clone(): RepeatNInner<T> = RepeatNInner(count, element)

    public companion object {
        public operator fun <T> invoke(
            count: NonZero<Usize, NonZeroUsizeInner>,
            element: T,
        ): RepeatNInner<T> =
            RepeatNInner<T>(
                countCtorArg = count,
                element = element,
            )

        public fun <T> new(element: T, count: Usize): RepeatNInner<T>? {
            val count1 = (NonZero.new<NonZeroUsizeInner, Usize>(count) ?: return null)
            return RepeatNInner(element = element, count = count1)
        }
    }
}

/**
 * An iterator that repeats an element an exact number of times.
 *
 * This `class` is created by the [repeatN] function.
 * See its documentation for more.
 */
public open class RepeatN<A>(
    public var inner: RepeatNInner<A>?,
) : Default<RepeatN<A>> {
    public open fun clone(): RepeatN<A> = RepeatN(inner)

    /**
     * If we haven't already dropped the element, return it in an option.
     */
    public open fun takeElement(): A? = (this.inner.also { this.inner = null })?.let({ inner -> inner.element })

    public open fun fmt(f: StringBuilder): Result<Unit, Error> {
        val (count, element) =
            when (val matchVal = this.inner) {
                null -> Pair(Usize.ZERO, null)
                else -> {
                    val inner = matchVal
                    Pair(inner.count.get(), inner.element)
                }
            }
        return run {
            DebugStruct(f, "RepeatN").field("count", count).field("element", element).finish()
            Result.Ok<Unit, Error>(Unit)
        }
    }

    /**
     * Creates an empty iterator, like [`repeatN`][repeatN]
     * but without needing any such value at hand.
     */
    public override fun default(): RepeatN<A> = Companion.default<A>()

    public companion object {
        public fun <A> default(): RepeatN<A> = RepeatN(inner = null)
    }
}

public fun <A : Clone<A>> RepeatN<A>.next(): A? {
    val inner = (this.inner ?: return null)
    val count = inner.count.get()
    when (val matchVal = NonZero.new<NonZeroUsizeInner, Usize>(count - Usize.ONE)) {
        null -> {}
        else -> {
            val decremented = matchVal
            // Order of these is important for optimization
            val tmp = inner.element.clone()
            inner.count = decremented
            return tmp
        }
    }
    return this.takeElement()
}

public fun <A : Clone<A>> RepeatN<A>.sizeHint(): Pair<Usize, Usize?> {
    val len = this.len()
    return Pair(len, len)
}

public fun <A : Clone<A>> RepeatN<A>.advanceBy(skip: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> {
    val inner =
        this.inner ?: return run {
            val optRecv0 = (NonZero.new<NonZeroUsizeInner, Usize>(skip))?.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) })
            val optDefault0 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
            optRecv0 ?: optDefault0
        }
    val len = inner.count.get()
    when (val matchVal = len.checkedSub(skip)?.let({ NonZero.new<NonZeroUsizeInner, Usize>(it) })) {
        null -> {}
        else -> {
            val newLen = matchVal
            inner.count = newLen
            return Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        }
    }
    this.inner = null
    return run {
        val optRecv1 = (NonZero.new<NonZeroUsizeInner, Usize>(skip - len))?.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) })
        val optDefault1 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        optRecv1 ?: optDefault1
    }
}

public fun <A : Clone<A>> RepeatN<A>.last(): A? = this.takeElement()

public fun <A : Clone<A>> RepeatN<A>.count(): Usize = this.len()

/**
 * Returns the `n`th element of the iterator.
 *
 * Like most indexing operations, the count starts from zero, so `nth(0)`
 * returns the first value, `nth(1)` the second, and so on.
 *
 * Note that all preceding elements, as well as the returned element, will be
 * consumed from the iterator. That means that the preceding elements will be
 * discarded, and also that calling `nth(0)` multiple times on the same iterator
 * will return different elements.
 *
 * `nth()` will return [None] if `n` is greater than or equal to the length of the
 * iterator.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().nth(1) == 2)
 * ```
 *
 * Calling `nth()` multiple times doesn't rewind the iterator:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * var iter = a.intoIter()
 * check(iter.nth(1) == 2)
 * check(iter.nth(1) == null)
 * ```
 *
 * Returning `None` if there are less than `n + 1` elements:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * check(a.intoIter().nth(10) == null)
 * ```
 */
public fun <A : Clone<A>> RepeatN<A>.nth(n: Usize): A? {
    (this.advanceBy(n).ok() ?: return null)
    return this.next()
}

/**
 * An iterator method that applies a function as long as it returns
 * successfully, producing a single, final value.
 *
 * `tryFold()` takes two arguments: an initial value, and a closure with
 * two arguments: an `accumulator`, and an element. The closure either
 * returns successfully, with the value that the accumulator should have
 * for the next iteration, or it returns failure, with an error value that
 * is propagated back to the caller immediately (short-circuiting).
 *
 * The initial value is the value the accumulator will have on the first
 * call. If applying the closure succeeded against every element of the
 * iterator, `tryFold()` returns the final accumulator as success.
 *
 * Folding is useful whenever you have a collection of something, and want
 * to produce a single value from it.
 *
 * # Note to Implementors
 *
 * Several of the other (forward) methods have default implementations in
 * terms of this one, so try to implement this explicitly if it can
 * do something better than the default `for` loop implementation.
 *
 * In particular, try to have this call `tryFold()` on the internal parts
 * from which this iterator is composed. If multiple calls are needed,
 * the `?` operator may be convenient for chaining the accumulator value
 * along, but beware any invariants that need to be upheld before those
 * early returns. This is a `self` method, so iteration needs to be
 * resumable after hitting an error here.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // the checked sum of all of the elements of the array
 * val sum = a.intoIter().tryFold(0, { acc, x -> acc.checkedAdd(x) })
 * check(sum == 6)
 * ```
 *
 * Short-circuiting:
 *
 * ```kotlin
 * val a = listOf(10, 20, 30, 100, 40, 50)
 * var iter = a.intoIter()
 * // This sum overflows when adding the 100 element
 * val sum = iter.tryFold(0, { acc, x -> acc.checkedAdd(x) })
 * check(sum == null)
 * // Because it short-circuited, the remaining elements are still
 * // available through the iterator.
 * check(iter.len() == 2)
 * check(iter.next() == 40)
 * ```
 *
 * While you cannot `break` from a closure, the [ControlFlow] type allows
 * a similar idea:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
 *
 * val triangular = (1 until 30).tryFold(0, { prev, x ->
 *     when (val matchVal = prev.checkedAdd(x)) {
 *         null -> {
 *             ControlFlow.Break(prev)
 *         }
 *         else -> {
 *             val next = matchVal
 *             ControlFlow.Continue(next)
 *         }
 *     }
 * }, { wArg0 -> ControlFlow.fromOutput(wArg0) }, { wArg0 -> ControlFlow.fromResidual(wArg0) })
 * check(triangular == ControlFlow.Break(120))
 * val triangular1 = (1 until 30).tryFold(0uL, { prev, x ->
 *     when (val matchVal = prev.checkedAdd(x)) {
 *         null -> {
 *             ControlFlow.Break(prev)
 *         }
 *         else -> {
 *             val next = matchVal
 *             ControlFlow.Continue(next)
 *         }
 *     }
 * }, { wArg0 -> ControlFlow.fromOutput(wArg0) }, { wArg0 -> ControlFlow.fromResidual(wArg0) })
 * check(triangular1 == ControlFlow.Continue(435))
 * ```
 */
public fun <Residual, A : Clone<A>, B, R> RepeatN<A>.tryFold(init: B, f: (B, A) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> {
    var accum = init
    while (true) {
        val matchVal = this.next()
        if (matchVal == null) break
        val x = matchVal
        accum =
            when (val tryBranch = f(accum, x).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
    return fromOutputRFn(accum)
}

/**
 * Folds every element into an accumulator by applying an operation,
 * returning the final result.
 *
 * `fold()` takes two arguments: an initial value, and a closure with two
 * arguments: an `accumulator`, and an element. The closure returns the value that
 * the accumulator should have for the next iteration.
 *
 * The initial value is the value the accumulator will have on the first
 * call.
 *
 * After applying this closure to every element of the iterator, `fold()`
 * returns the accumulator.
 *
 * This operation is sometimes called `reduce` or `inject`.
 *
 * Folding is useful whenever you have a collection of something, and want
 * to produce a single value from it.
 *
 * Note: `fold()`, and similar methods that traverse the entire iterator,
 * might not terminate for infinite iterators, even on traits for which a
 * result is determinable in finite time.
 *
 * Note: [reduce] can be used to use the first element as the initial
 * value, if the accumulator type and item type is the same.
 *
 * Note: `fold()` combines elements in a *left-associative* fashion. For associative
 * operators like `+`, the order the elements are combined in is not important, but for non-associative
 * operators like `-` the order will affect the final result.
 * For a *right-associative* version of `fold()`, see [DoubleEndedIterator.rfold].
 *
 * # Note to Implementors
 *
 * Several of the other (forward) methods have default implementations in
 * terms of this one, so try to implement this explicitly if it can
 * do something better than the default `for` loop implementation.
 *
 * In particular, try to have this call `fold()` on the internal parts
 * from which this iterator is composed.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val a = listOf(1, 2, 3)
 * // the sum of all of the elements of the array
 * val sum = a.iter().fold(0, { acc, x -> acc + x })
 * check(sum == 6)
 * ```
 *
 * Let's walk through each step of the iteration here:
 *
 * | element | acc | x | result |
 * |---------|-----|---|--------|
 * |         | 0   |   |        |
 * | 1       | 0   | 1 | 1      |
 * | 2       | 1   | 2 | 3      |
 * | 3       | 3   | 3 | 6      |
 *
 * And so, our final result, `6`.
 *
 * This example demonstrates the left-associative nature of `fold()`:
 * it builds a string, starting with an initial value
 * and continuing with each element from the front until the back:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 *
 * val numbers = listOf(1, 2, 3, 4, 5)
 * val zero = RustAllocString.from("0")
 * val result = numbers.iter().fold(zero, { acc, x ->
 *     RustAllocString.from("($acc + $x)")
 * })
 * check(result == "(((((0 + 1) + 2) + 3) + 4) + 5)")
 * ```
 * It's common for people who haven't used iterators a lot to
 * use a `for` loop with a list of things to build up a result. Those
 * can be turned into `fold()`s:
 *
 * [forLoop]: ../../book/ch03-05-control-flow.html#looping-through-a-collection-with-for
 *
 * ```kotlin
 * val numbers = listOf(1, 2, 3, 4, 5)
 * var result = 0
 * // for loop:
 * for (i in numbers) {
 *     result = result + i
 * }
 * // fold:
 * val result2 = numbers.iter().fold(0, { acc, x -> acc + x })
 * // they're the same
 * check(result == result2)
 * ```
 *
 * [reduce]: Iterator.reduce
 */
public fun <A : Clone<A>, B> RepeatN<A>.fold(init: B, f: (B, A) -> B): B {
    var accum = init
    while (true) {
        val matchVal = this.next()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}

public class RepeatNIteratorAdapter<A : Clone<A>>(
    public val value: RepeatN<A>,
) : Iterator<RepeatNIteratorAdapter<A>, A> {
    public override fun next(): A? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <A : Clone<A>> RepeatN<A>.asIterator(): RepeatNIteratorAdapter<A> = RepeatNIteratorAdapter<A>(this)

public fun <A : Clone<A>> RepeatN<A>.len(): Usize = (this.inner?.let({ inner -> inner.count.get() }) ?: Usize.ZERO)

public fun <A : Clone<A>> RepeatN<A>.nextBack(): A? = this.next()

public fun <A : Clone<A>> RepeatN<A>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = this.advanceBy(n)

public fun <A : Clone<A>> RepeatN<A>.nthBack(n: Usize): A? = this.nth(n)

public fun <Residual, A : Clone<A>, B, R> RepeatN<A>.tryRfold(init: B, f: (B, A) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> = this.tryFold(init, f, fromOutputRFn, fromResidualRFn)

public fun <A : Clone<A>, B> RepeatN<A>.rfold(init: B, f: (B, A) -> B): B = this.fold(init, f)

public class RepeatNDoubleEndedIteratorAdapter<A : Clone<A>>(
    public val value: RepeatN<A>,
) : DoubleEndedIterator<RepeatNDoubleEndedIteratorAdapter<A>, A> {
    public override fun next(): A? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): A? = this.value.nextBack()
}

public fun <A : Clone<A>> RepeatN<A>.asDoubleEndedIterator(): RepeatNDoubleEndedIteratorAdapter<A> = RepeatNDoubleEndedIteratorAdapter<A>(this)
