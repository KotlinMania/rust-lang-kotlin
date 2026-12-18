// port-lint: source iter/sources/once_with.rs
package io.github.kotlinmania.rustlang.core.iter.sources.oncewith

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Creates an iterator that lazily generates a value exactly once by invoking
 * the provided closure.
 *
 * This is commonly used to adapt a single value coroutine into a [chain] of
 * other kinds of iteration. Maybe you have an iterator that covers almost
 * everything, but you need an extra special case. Maybe you have a function
 * which works on iterators, but you only need to process one value.
 *
 * Unlike [once], this function will lazily generate the value on request.
 *
 * [chain]: Iterator.chain
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.onceWith
 *
 * // one is the loneliest number
 * var one = onceWith({ 1 })
 * check(1 == one.next())
 * // just one, that's all we get
 * check(null == one.next())
 * ```
 *
 * Chaining together with another iterator. Let's say that we want to iterate
 * over each file of the `.foo` directory, but also a configuration file,
 * `.foorc`:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.fs.readDir
 * import io.github.kotlinmania.rustlang.std.iter.onceWith
 * import io.github.kotlinmania.rustlang.std.path.PathBuf
 *
 * val dirs = readDir(".foo").unwrap()
 * // we need to convert from an iterator of DirEntry-s to an iterator of
 * // PathBufs, so we use map
 * val dirs1 = dirs.map({ file -> file.unwrap().path() })
 * // now, our iterator just for our config file
 * val config = onceWith({ PathBuf.from(".foorc") })
 * // chain the two iterators together into one big iterator
 * val files = dirs1.chain(config)
 * // this will give us all of the files in .foo as well as .foorc
 * for (f in files) {
 *     println("$f")
 * }
 * ```
 */
public fun <A> onceWith(make: () -> A): OnceWith<() -> A> = OnceWith(make = make)

/**
 * An iterator that yields a single element of type `A` by
 * applying the provided closure `F: FnOnce() -> A`.
 *
 * This `class` is created by the [onceWith] function.
 * See its documentation for more.
 */
public open class OnceWith<F>(
    public var make: F?,
) {
    public open fun clone(): OnceWith<F> = OnceWith(make)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        if (this.make != null) {
            run {
                f.append("OnceWith(Some(_))")
                Result.Ok<Unit, Error>(Unit)
            }
        } else {
            run {
                f.append("OnceWith(None)")
                Result.Ok<Unit, Error>(Unit)
            }
        }

    public companion object
}

public fun <A> (OnceWith<() -> A>).next(): A? {
    val f = (this.make.also { this.make = null } ?: return null)
    return f()
}

public fun <A> (OnceWith<() -> A>).sizeHint(): Pair<Usize, Usize?> =
    run {
        val n = ArrayDeque(listOfNotNull(this.make)).size.toUsize()
        Pair(n, n)
    }

public class OnceWithIteratorAdapter<A>(
    public val value: OnceWith<() -> A>,
) : Iterator<OnceWithIteratorAdapter<A>, A> {
    public override fun next(): A? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <A> (OnceWith<() -> A>).asIterator(): OnceWithIteratorAdapter<A> = OnceWithIteratorAdapter<A>(this)

public fun <A> (OnceWith<() -> A>).nextBack(): A? = this.next()

public class OnceWithDoubleEndedIteratorAdapter<A>(
    public val value: OnceWith<() -> A>,
) : DoubleEndedIterator<OnceWithDoubleEndedIteratorAdapter<A>, A> {
    public override fun next(): A? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): A? = this.value.nextBack()
}

public fun <A> (OnceWith<() -> A>).asDoubleEndedIterator(): OnceWithDoubleEndedIteratorAdapter<A> = OnceWithDoubleEndedIteratorAdapter<A>(this)

public fun <A> (OnceWith<() -> A>).len(): Usize = ArrayDeque(listOfNotNull(this.make)).size.toUsize()
