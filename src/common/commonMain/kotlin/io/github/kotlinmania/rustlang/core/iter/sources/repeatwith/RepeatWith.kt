// port-lint: source iter/sources/repeat_with.rs
package io.github.kotlinmania.rustlang.core.iter.sources.repeatwith

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Creates a new iterator that repeats elements of type `A` endlessly by
 * applying the provided closure, the repeater, `F: FnMut() -> A`.
 *
 * The `repeatWith()` function calls the repeater over and over again.
 *
 * Infinite iterators like `repeatWith()` are often used with adapters like
 * [Iterator.take], in order to make them finite.
 *
 * If the element type of the iterator you need implements [Clone], and
 * it is OK to keep the source element in memory, you should instead use
 * the [repeat] function.
 *
 * An iterator produced by `repeatWith()` is not a [DoubleEndedIterator].
 * If you need `repeatWith()` to return a [DoubleEndedIterator],
 * please open a GitHub issue explaining your use case.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.repeatWith
 *
 * // let's assume we have some value of a type that is not `Clone`
 * // or which we don't want to have in memory just yet because it is expensive:
 * open class Expensive
 * // a particular value forever:
 * var things = repeatWith({ Expensive() })
 * check(Expensive() == things.next())
 * check(Expensive() == things.next())
 * check(Expensive() == things.next())
 * check(Expensive() == things.next())
 * check(Expensive() == things.next())
 * ```
 *
 * Using mutation and going finite:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.repeatWith
 *
 * // From the zeroth to the third power of two:
 * var curr = 1
 * var pow2 = repeatWith({
 *     val tmp = curr
 *     curr *= 2
 *     tmp
 * }).take(4)
 * check(1 == pow2.next())
 * check(2 == pow2.next())
 * check(4 == pow2.next())
 * check(8 == pow2.next())
 * // ... and now we're done
 * check(null == pow2.next())
 * ```
 */
public fun <A> repeatWith(repeater: () -> A): RepeatWith<() -> A> = RepeatWith(repeater = repeater)

/**
 * An iterator that repeats elements of type `A` endlessly by
 * applying the provided closure `F: FnMut() -> A`.
 *
 * This `class` is created by the [repeatWith] function.
 * See its documentation for more.
 */
public open class RepeatWith<F>(
    public var repeater: F,
) {
    public open fun clone(): RepeatWith<F> = RepeatWith(repeater)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "RepeatWith").finishNonExhaustive()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object
}

public fun <A> (RepeatWith<() -> A>).next(): A? = (this.repeater)()

public fun <A> (RepeatWith<() -> A>).sizeHint(): Pair<Usize, Usize?> = Pair(Usize.MAX, null)

public fun <Residual, A, Acc, R> (RepeatWith<() -> A>).tryFold(init: Acc, fold: (Acc, A) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> {
    var init1 = init
    // This override isn't strictly needed, but avoids the need to optimize
    // away the `next`-always-returns-`Some` and emphasizes that the `?`
    // is the only way to exit the loop.
    while (true) {
        val item = (this.repeater)()
        init1 =
            when (val tryBranch = fold(init1, item).branch()) {
                is ControlFlow.Continue -> tryBranch.value
                is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
            }
    }
}

public class RepeatWithIteratorAdapter<A>(
    public val value: RepeatWith<() -> A>,
) : Iterator<RepeatWithIteratorAdapter<A>, A> {
    public override fun next(): A? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <A> (RepeatWith<() -> A>).asIterator(): RepeatWithIteratorAdapter<A> = RepeatWithIteratorAdapter<A>(this)
