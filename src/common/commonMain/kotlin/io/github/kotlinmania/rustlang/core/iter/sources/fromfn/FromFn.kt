// port-lint: source iter/sources/from_fn.rs
package io.github.kotlinmania.rustlang.core.iter.sources.fromfn

import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Creates an iterator with the provided closure
 * `F: FnMut() -> Option<T>` as its [`next`](Iterator.next) method.
 *
 * The iterator will yield the `T`s returned from the closure.
 *
 * This allows creating a custom iterator with any behavior
 * without using the more verbose syntax of creating a dedicated type
 * and implementing the [Iterator] trait for it.
 *
 * Note that the `FromFn` iterator doesn’t make assumptions about the behavior of the closure,
 * and therefore conservatively does not implement [FusedIterator],
 * or override [Iterator.sizeHint] from its default `(0, None)`.
 *
 * The closure can use captures and its environment to track state across iterations. Depending on
 * how the iterator is used, this may require specifying the [move] keyword on the closure.
 *
 * [move]: ../../std/keyword.move.html
 *
 * # Examples
 *
 * Let’s re-implement the counter iterator from [module-level documentation]:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.fromFn
 *
 * var count = 0
 * val counter = fromFn({
 *     // Increment our count. This is why we started at zero.
 *     count += 1
 *     // Check to see if we've finished counting or not.
 *     if (count < 6) {
 *         count
 *     } else {
 *         null
 *     }
 * })
 * check(counter.collect<Vec>() == listOf(1, 2, 3, 4, 5))
 * ```
 */
public fun <T> fromFn(f: () -> T?): FromFn<() -> T?> = FromFn(f)

/**
 * An iterator where each iteration calls the provided closure `F: FnMut() -> Option<T>`.
 *
 * This `class` is created by the [iter.fromFn] function.
 * See its documentation for more.
 *
 * [iter.fromFn]: fromFn
 */
public open class FromFn<F>(
    public var value: F,
) {
    public var field0: F
        get() = value
        set(v) {
            value = v
        }

    public open fun clone(): FromFn<F> = FromFn(value)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "FromFn").finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object
}

public fun <T> (FromFn<() -> T?>).next(): T? = (this.value)()

public class FromFnIteratorAdapter<T>(
    public val value: FromFn<() -> T?>,
) : Iterator<FromFnIteratorAdapter<T>, T> {
    public override fun next(): T? = this.value.next()
}

public fun <T> (FromFn<() -> T?>).asIterator(): FromFnIteratorAdapter<T> = FromFnIteratorAdapter<T>(this)
