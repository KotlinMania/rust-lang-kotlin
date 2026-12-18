// port-lint: source iter/adapters/intersperse.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.intersperse

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingSub
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator adapter that places a separator between all elements.
 *
 * This `class` is created by [Iterator.intersperse]. See its documentation
 * for more information.
 */
public open class Intersperse<I : Iterator<I, Item>, Item>(
    public var started: Boolean,
    public var separator: Item,
    public var nextItem: Item?,
    public var iter: I,
) : Iterator<Intersperse<I, Item>, Item>,
    Iterable<Item> where Item : Clone<Item> {
    override fun iterator(): kotlin.collections.Iterator<Item> =
        object : AbstractIterator<Item>() {
            override fun computeNext() {
                when (val v = this@Intersperse.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    public open fun clone(): Intersperse<I, Item> = Intersperse(started, separator, nextItem, iter)

    public override fun next(): Item? =
        if (this.started) {
            when (val matchVal = this.nextItem.also { this.nextItem = null }) {
                null -> {
                    val nextItem = this.iter.next()
                    if (nextItem != null) {
                        this.nextItem = nextItem
                        this.separator.clone()
                    } else {
                        null
                    }
                }
                else -> {
                    val v = matchVal
                    v
                }
            }
        } else {
            val item = this.iter.next()
            this.started = item != null
            item
        }

    public override fun sizeHint(): Pair<Usize, Usize?> = intersperseSizeHint(this.iter, this.started, this.nextItem != null)

    public override fun <B> fold(init: B, f: (B, Item) -> B): B {
        val separator = this.separator
        return intersperseFold(this.iter, init, f, { separator.clone() }, this.started, this.nextItem)
    }

    public companion object {
        public fun <Item, I : Iterator<I, Item>> new(iter: I, separator: Item): Intersperse<I, Item> where Item : Clone<Item> = Intersperse(started = false, separator = separator, nextItem = null, iter = iter)
    }
}

/**
 * An iterator adapter that places a separator between all elements.
 *
 * This `class` is created by [Iterator.intersperseWith]. See its
 * documentation for more information.
 */
public open class IntersperseWith<I, G, Item>(
    public var started: Boolean,
    public var separator: G,
    public var nextItem: Item?,
    public var iter: I,
) where I : Iterator<I, Item> {
    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "IntersperseWith")
                .field("started", this.started)
                .field("separator", this.separator)
                .field("iter", this.iter)
                .field("next_item", this.nextItem)
                .finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <Item, I> new(iter: I, separator: () -> Item): IntersperseWith<I, () -> Item, Item> where I : Iterator<I, Item> = IntersperseWith(started = false, separator = separator, nextItem = null, iter = iter)
    }
}

public fun <Item, I, G> IntersperseWith<I, G, Item>.clone(): IntersperseWith<I, G, Item> where I : Iterator<I, Item>, I : Clone<I>, Item : Clone<Item>, G : Clone<G> = IntersperseWith(started = this.started, separator = this.separator.clone(), iter = this.iter.clone(), nextItem = this.nextItem)

public fun <Item, I> (IntersperseWith<I, () -> Item, Item>).next(): Item? where I : Iterator<I, Item> =
    if (this.started) {
        when (val matchVal = this.nextItem.also { this.nextItem = null }) {
            null -> {
                val nextItem = this.iter.next()
                if (nextItem != null) {
                    this.nextItem = nextItem
                    (this.separator)()
                } else {
                    null
                }
            }
            else -> {
                val v = matchVal
                v
            }
        }
    } else {
        val item = this.iter.next()
        this.started = item != null
        item
    }

public fun <Item, I> (IntersperseWith<I, () -> Item, Item>).sizeHint(): Pair<Usize, Usize?> where I : Iterator<I, Item> = intersperseSizeHint(this.iter, this.started, this.nextItem != null)

public fun <Item, I, B> (IntersperseWith<I, () -> Item, Item>).fold(init: B, f: (B, Item) -> B): B where I : Iterator<I, Item> = intersperseFold(this.iter, init, f, this.separator, this.started, this.nextItem)

public class IntersperseWithIteratorAdapter<Item, I>(
    public val value: IntersperseWith<I, () -> Item, Item>,
) : Iterator<IntersperseWithIteratorAdapter<Item, I>, Item> where I : Iterator<I, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, I> (IntersperseWith<I, () -> Item, Item>).asIterator(): IntersperseWithIteratorAdapter<Item, I> where I : Iterator<I, Item> = IntersperseWithIteratorAdapter<Item, I>(this)

internal fun <Item, I> intersperseSizeHint(iter: I, started: Boolean, nextIsSome: Boolean): Pair<Usize, Usize?> where I : Iterator<I, Item> {
    val (lo, hi) = iter.sizeHint()
    return Pair(
        lo.saturatingSub(if (!started) Usize.ONE else Usize.ZERO).saturatingAdd(if (nextIsSome) Usize.ONE else Usize.ZERO).saturatingAdd(lo),
        hi?.let({ hi1 ->
            hi1.saturatingSub(if (!started) Usize.ONE else Usize.ZERO).saturatingAdd(if (nextIsSome) Usize.ONE else Usize.ZERO).checkedAdd(hi1)
        }),
    )
}

internal fun <Item, I, B> intersperseFold(iter: I, init: B, f: (B, Item) -> B, separator: () -> Item, started: Boolean, nextItem: Item?): B where I : Iterator<I, Item> {
    var nextItem1 = nextItem
    var accum = init
    val first =
        if (started) {
            nextItem1.also { nextItem1 = null }
        } else {
            val n = iter.next()
            // skip invoking fold() for empty iterators
            if (n == null) {
                return accum
            }
            n
        }
    if (first != null) {
        val x = first
        accum = f(accum, x)
    }
    return iter.fold(accum, { accum1Init, x1 ->
        var accum1 = accum1Init
        accum1 = f(accum1, separator())
        accum1 = f(accum1, x1)
        accum1
    })
}
