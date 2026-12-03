// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.num.nonzero

public operator fun <T : Comparable<T>, NonZeroInner> NonZero<T, NonZeroInner>.compareTo(
    other: NonZero<T, NonZeroInner>,
): Int = this.get().compareTo(other.get())
