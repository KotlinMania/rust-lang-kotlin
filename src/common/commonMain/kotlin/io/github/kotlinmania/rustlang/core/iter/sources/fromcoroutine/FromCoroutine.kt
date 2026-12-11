// port-lint: source iter/sources/from_coroutine.rs
package io.github.kotlinmania.rustlang.core.iter.sources.fromcoroutine

import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.ops.coroutine.Coroutine
import io.github.kotlinmania.rustlang.core.ops.coroutine.CoroutineState
import io.github.kotlinmania.rustlang.core.ops.coroutine.resume
import io.github.kotlinmania.rustlang.core.pin.Pin
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Creates a new iterator where each iteration calls the provided coroutine.
 *
 * Similar to [iter.fromFn].
 *
 * # Examples
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.fromCoroutine
 *
 * @feature(coroutines)
 * @feature(iterFromCoroutine)
 * internal fun doctestEntry() {
 *     val it = fromCoroutine({
 *         yield(1)
 *         yield(2)
 *         yield(3)
 *     })
 *     val v = it.collect()
 *     check(v == listOf(1, 2, 3))
 * }
 * ```
 */
public fun <Yield, G : Coroutine<Unit, Yield, Unit>> fromCoroutine(coroutine: G): FromCoroutine<G> = FromCoroutine(coroutine)

/**
 * An iterator over the values yielded by an underlying coroutine.
 *
 * This `class` is created by the [iter.fromCoroutine] function. See its documentation for
 * more.
 *
 * [iter.fromCoroutine]: fromCoroutine
 */
public open class FromCoroutine<G>(
    public var value: G,
) {
    public var field0: G
        get() = value
        set(v) {
            value = v
        }

    public open fun clone(): FromCoroutine<G> = FromCoroutine(value)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "FromCoroutine").finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object
}

public fun <Yield, G : Coroutine<Unit, Yield, Unit>> FromCoroutine<G>.next(): Yield? =
    when (val matchVal = Pin.new(this.value).resume(Unit)) {
        is CoroutineState.Yielded -> {
            val (n) = matchVal
            n
        }
        is CoroutineState.Complete -> null
    }

public class FromCoroutineIteratorAdapter<Yield, G : Coroutine<Unit, Yield, Unit>>(
    public val value: FromCoroutine<G>,
) : Iterator<FromCoroutineIteratorAdapter<Yield, G>, Yield> {
    public override fun next(): Yield? = this.value.next()
}

public fun <Yield, G : Coroutine<Unit, Yield, Unit>> FromCoroutine<G>.asIterator(): FromCoroutineIteratorAdapter<Yield, G> = FromCoroutineIteratorAdapter<Yield, G>(this)
