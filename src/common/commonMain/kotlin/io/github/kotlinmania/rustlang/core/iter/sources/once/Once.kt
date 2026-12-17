// port-lint: source iter/sources/once.rs
package io.github.kotlinmania.rustlang.core.iter.sources.once

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.FusedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Creates an iterator that yields an element exactly once.
 *
 * This is commonly used to adapt a single value into a [chain] of other
 * kinds of iteration. Maybe you have an iterator that covers almost
 * everything, but you need an extra special case. Maybe you have a function
 * which works on iterators, but you only need to process one value.
 *
 * [chain]: Iterator.chain
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * // one is the loneliest number
 * var one = listOf(1)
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
 * import io.github.kotlinmania.rustlang.core.result.Result
 * import io.github.kotlinmania.rustlang.std.fs.readDir
 * import io.github.kotlinmania.rustlang.std.path.PathBuf
 *
 * val dirs = when (val tryResult = readDir(".foo")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err(tryResult.errValue()) }
 * // we need to convert from an iterator of DirEntry-s to an iterator of
 * // PathBufs, so we use map
 * val dirs1 = dirs.map({ file -> file.unwrap().path() })
 * // now, our iterator just for our config file
 * val config = listOf(PathBuf.from(".foorc"))
 * // chain the two iterators together into one big iterator
 * val files = dirs1.chain(config)
 * // this will give us all of the files in .foo as well as .foorc
 * for (f in files) {
 *     println("$f")
 * }
 * return Result.Ok(Unit)
 * ```
 */
public fun <T> once(value: T): Once<T> = Once(inner = ArrayDeque(listOfNotNull(value)))

/**
 * An iterator that yields an element exactly once.
 *
 * This `class` is created by the [once] function. See its documentation for more.
 */
public open class Once<T>(
    public var inner: ArrayDeque<T>,
) : Iterator<Once<T>, T>,
    DoubleEndedIterator<Once<T>, T>,
    ExactSizeIterator<Once<T>, T>,
    TrustedLen,
    FusedIterator,
    Clone<Once<T>>,
    Iterable<T> {
    override fun iterator(): kotlin.collections.Iterator<T> =
        object : AbstractIterator<T>() {
            override fun computeNext() {
                when (val v = this@Once.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    public override fun clone(): Once<T> = Once(ArrayDeque(inner))

    public override fun next(): T? = this.inner.removeFirstOrNull()

    public override fun sizeHint(): Pair<Usize, Usize?> =
        run {
            val n = this.inner.size.toUsize()
            Pair(n, n)
        }

    public override fun nextBack(): T? = this.inner.removeLastOrNull()

    public override fun len(): Usize = this.inner.size.toUsize()

    public companion object
}
