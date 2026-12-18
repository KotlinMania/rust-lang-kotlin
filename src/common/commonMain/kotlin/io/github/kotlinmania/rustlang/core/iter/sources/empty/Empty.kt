// port-lint: source iter/sources/empty.rs
package io.github.kotlinmania.rustlang.core.iter.sources.empty

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.FusedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.marker.PhantomData
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Creates an iterator that yields nothing.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.empty
 *
 * // this could have been an iterator over i32, but alas, it's just not.
 * var nope = empty<Int>()
 * check(null == nope.next())
 * ```
 */
public fun <T> empty(): Empty<T> = Empty(PhantomData())

/**
 * An iterator that yields nothing.
 *
 * This `class` is created by the [empty] function. See its documentation for more.
 */
public open class Empty<T> internal constructor(
    valueCtorArg: PhantomData<() -> T>,
) : Iterator<Empty<T>, T>,
    DoubleEndedIterator<Empty<T>, T>,
    ExactSizeIterator<Empty<T>, T>,
    TrustedLen,
    FusedIterator,
    Clone<Empty<T>>,
    Default<Empty<T>>,
    Iterable<T> {
    public var value: PhantomData<() -> T> = valueCtorArg
        internal set

    public var field0: PhantomData<() -> T>
        get() = value
        set(v) {
            value = v
        }

    override fun iterator(): kotlin.collections.Iterator<T> =
        object : AbstractIterator<T>() {
            override fun computeNext() {
                when (val v = this@Empty.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "Empty").finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public override fun next(): T? = null

    public override fun sizeHint(): Pair<Usize, Usize?> = Pair(Usize.ZERO, Usize.ZERO)

    public override fun nextBack(): T? = null

    public override fun len(): Usize = Usize.ZERO

    // not @derive because that adds a Clone bound on T,
    // which isn't necessary.
    public override fun clone(): Empty<T> = Empty(PhantomData())

    // not @derive because that adds a Default bound on T,
    // which isn't necessary.
    public override fun default(): Empty<T> = Companion.default<T>()

    public companion object {
        public operator fun <T> invoke(
            value: PhantomData<() -> T>,
        ): Empty<T> =
            Empty<T>(
                valueCtorArg = value,
            )

        public fun <T> default(): Empty<T> = Empty(PhantomData())
    }
}
