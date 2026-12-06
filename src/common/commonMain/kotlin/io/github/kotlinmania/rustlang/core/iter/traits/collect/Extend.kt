// port-lint: source iter/traits/collect.rs
package io.github.kotlinmania.rustlang.core.iter.traits.collect

/**
 * Extend a collection with the contents of an iterator.
 *
 * Iterators produce a series of values, and collections can also be thought
 * of as a sequence of values. The `Extend` trait bridges this gap, allowing
 * you to extend a collection by including the contents of that iterator.
 */
public interface Extend<A> {
    /**
     * Extends a collection with the contents of an iterator.
     */
    public fun <T : Iterable<A>> extend(iter: T)

    /**
     * Extends a collection with exactly one element.
     */
    public fun extendOne(item: A) {
        this.extend(listOf(item))
    }

    /**
     * Reserves capacity in a collection for the given number of additional elements.
     */
    public fun extendReserve(additional: Int) {
        if (additional < 0) {
            return
        }
    }
}
