package io.github.kotlinmania.rustlang.core.iter.adapters

import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try

/**
 * Process the given iterator as if it yielded the item's `Try.Output`
 * type instead. Any `Try.Residual`s encountered will stop the inner iterator
 * and be propagated back to the overall result.
 */
public fun <Item, TryType, I, T, R, U> tryProcess(iter: I, f: (GenericShunt<I, R>) -> U, fromOutputTryTypeFn: (U) -> TryType, fromResidualTryTypeFn: (R) -> TryType): TryType where I : Iterator<I, Item>, Item : Try<Item, T, R>, TryType : Try<TryType, U, R> {
    // Note(#11084): we might be able to get rid of GenericShunt in favor of
    // Iterator.scan, as performance should be comparable
    val residual: R? = null
    val shunt = GenericShunt(iter = iter, residual = residual)
    val value = f(shunt)
    return when (residual) {
        null -> fromOutputTryTypeFn(value)
        else -> {
            val r = residual
            fromResidualTryTypeFn(r)
        }
    }
}
