// port-lint: source task/poll.rs
package io.github.kotlinmania.rustlang.core.task.poll

import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Indicates whether a value is available or if the current task has been
 * scheduled to receive a wakeup instead.
 *
 * This is returned by [`Future.poll`](core.future.Future.poll).
 */
public sealed class Poll<T> {
    /**
     * Represents that a value is immediately ready.
     */
    public data class Ready<T>(public var value: T) : Poll<T>()
    /**
     * Represents that a value is not ready yet.
     *
     * When a function returns `Pending`, the function *must* also
     * ensure that the current task is scheduled to be awoken when
     * progress can be made.
     */
    public class Pending<T>() : Poll<T>()

    public fun rustEquals(other: Poll<T>): Boolean = this == other

    /**
     * Maps a `Poll<T>` to `Poll<U>` by applying a function to a contained value.
     *
     * # Examples
     *
     * Converts a <code>Poll<[String]></code> into a <code>Poll<[Int]></code>, consuming
     * the original:
     *
     * [String]: ../../std/string/struct.String.html "String"
     * ```kotlin
     * val pollSomeString = Poll.Ready("Hello, World!")
     * // `Poll.map` takes self *by value*, consuming `pollSomeString`
     * val pollSomeLen = pollSomeString.map({ s -> s.len() })
     * check(pollSomeLen == Poll.Ready(13))
     * ```
     */
    public open fun <U> map(f: (T) -> U): Poll<U> {
        return when (this) {
            is Poll.Ready<*> -> {
                @Suppress("UNCHECKED_CAST")
                val t = value as T
                Poll.Ready(f(t))
            }
            is Poll.Pending<*> -> Poll.Pending()
        }
    }

    /**
     * Returns `true` if the poll is a [Poll.Ready] value.
     *
     * # Examples
     *
     * ```kotlin
     * val x: Poll<UInt> = Poll.Ready(2)
     * check(x.isReady() == true)
     * val x1: Poll<UInt> = Poll.Pending
     * check(x1.isReady() == false)
     * ```
     */
    public open fun isReady(): Boolean {
        return when (this) {
            is Poll.Ready<*> -> true
            else -> false
        }
    }

    /**
     * Returns `true` if the poll is a [Pending] value.
     *
     * [Pending]: Poll.Pending
     *
     * # Examples
     *
     * ```kotlin
     * val x: Poll<UInt> = Poll.Ready(2)
     * check(x.isPending() == false)
     * val x1: Poll<UInt> = Poll.Pending
     * check(x1.isPending() == true)
     * ```
     */
    public open fun isPending(): Boolean {
        return !this.isReady()
    }

    public companion object {
        /**
         * Moves the value into a [Poll.Ready] to make a `Poll<T>`.
         *
         * # Example
         *
         * ```kotlin
         * check(Poll.from(true) == Poll.Ready(true))
         * ```
         */
        public fun <T> from(t: T): Poll<T> {
            return Poll.Ready(t)
        }
    }
}

/**
 * Maps a `Poll<Result<T, E>>` to `Poll<Result<U, E>>` by applying a
 * function to a contained `Poll.Ready(Ok)` value, leaving all other
 * variants untouched.
 *
 * This function can be used to compose the results of two functions.
 *
 * # Examples
 *
 * ```kotlin
 * val res: Poll<Result<UByte>> = Poll.Ready("12".parse())
 * val squared = res.mapOk({ n -> n * n })
 * check(squared == Poll.Ready(Result.success(144)))
 * ```
 */
public fun <T, E, U> Poll<Result<T, E>>.mapOk(f: (T) -> U): Poll<Result<U, E>> {
    return when (this) {
        is Poll.Ready<*> -> {
            when (val res = value) {
                is Result.Ok<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    Poll.Ready(Result.Ok(f(res.okValue() as T)))
                }
                is Result.Err<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    Poll.Ready(Result.Err(res.errValue() as E))
                }
                else -> error("unexpected value in Poll<Result>")
            }
        }
        is Poll.Pending<*> -> Poll.Pending()
    }
}

/**
 * Maps a `Poll.Ready<Result<T, E>>` to `Poll.Ready<Result<T, U>>` by
 * applying a function to a contained `Poll.Ready(Err)` value, leaving all other
 * variants untouched.
 *
 * This function can be used to pass through a successful result while handling
 * an error.
 *
 * # Examples
 *
 * ```kotlin
 * val res: Poll<Result<UByte>> = Poll.Ready("oops".parse())
 * val res1 = res.mapErr({ 0u.toUByte() })
 * check(res1 == Poll.Ready(Result.failure(0)))
 * ```
 */
public fun <T, E, U> Poll<Result<T, E>>.mapErr(f: (E) -> U): Poll<Result<T, U>> {
    return when (this) {
        is Poll.Ready<*> -> {
            when (val res = value) {
                is Result.Ok<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    Poll.Ready(Result.Ok(res.okValue() as T))
                }
                is Result.Err<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    Poll.Ready(Result.Err(f(res.errValue() as E)))
                }
                else -> error("unexpected value in Poll<Result>")
            }
        }
        is Poll.Pending<*> -> Poll.Pending()
    }
}

public fun <T, E> tryFromOutputPollResultTE(c: Poll<T>): Poll<Result<T, E>> {
    return c.map({ Result.Ok(it) })
}

public fun <T, E> Poll<Result<T, E>>.branch(): ControlFlow<Result<Nothing, E>, Poll<T>> {
    return when (this) {
        is Poll.Ready<*> -> {
            when (val res = value) {
                is Result.Ok<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    ControlFlow.Continue(Poll.Ready(res.okValue() as T))
                }
                is Result.Err<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    ControlFlow.Break(Result.Err(res.errValue() as E))
                }
                else -> error("unexpected value in Poll<Result>")
            }
        }
        is Poll.Pending<*> -> ControlFlow.Continue(Poll.Pending())
    }
}

public fun <T, E, F> fromResidualPollResultTF(
    x: Result<Nothing, E>,
    fromErrFn: (E) -> F,
): Poll<Result<T, F>> {
    return when (x) {
        is Result.Ok<*, *> -> error("unreachable Result.Ok<Nothing, E>")
        is Result.Err<*, *> -> {
            @Suppress("UNCHECKED_CAST")
            val e = x.errValue() as E
            Poll.Ready(Result.Err(fromErrFn(e)))
        }
    }
}

public fun <T, E> tryFromOutputPollOptionResultTE(c: Poll<T?>): Poll<Result<T, E>?> {
    return c.map({ x -> x?.let { Result.Ok<T, E>(it) } })
}

public fun <T, E, F> fromResidualPollOptionResultTF(
    x: Result<Nothing, E>,
    fromErrFn: (E) -> F,
): Poll<Result<T, F>?> {
    return when (x) {
        is Result.Ok<*, *> -> error("unreachable Result.Ok<Nothing, E>")
        is Result.Err<*, *> -> {
            @Suppress("UNCHECKED_CAST")
            val e = x.errValue() as E
            Poll.Ready(Result.Err(fromErrFn(e)))
        }
    }
}
