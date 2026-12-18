// rust-kotlin: manual
package io.github.kotlinmania.rustlang.alloc.rawvec

import io.github.kotlinmania.rustlang.alloc.alloc.handleAllocError
import io.github.kotlinmania.rustlang.alloc.collections.TryReserveError
import io.github.kotlinmania.rustlang.alloc.collections.TryReserveErrorKind
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.alloc.layout.Layout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.num.nichetypes.UsizeNoHighBit
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

// One central function responsible for reporting capacity overflows. This'll
// ensure that the code generation related to these panics is minimal as there's
// only one location which panics rather than a bunch throughout the module.
public fun capacityOverflow(): Nothing {
    error("capacity overflow")
}

internal fun <T> requireResolvedElemLayout(typeLayoutT: TypeLayout<T>): TypeLayout<T> {
    require(typeLayoutT !is UnresolvedTypeLayout) {
        "Concrete TypeLayout<T> is required (UnresolvedTypeLayout is forbidden)"
    }
    return typeLayoutT
}

internal fun <T> runtimeLayoutFor(typeLayoutT: TypeLayout<T>): Layout {
    val resolved = requireResolvedElemLayout(typeLayoutT)
    return Layout.fromSizeAlignUnchecked(resolved.strideBytes.toUsize(), resolved.alignBytes.toUsize())
}

/**
 * `Cap(cap)`, except if `T` is a ZST then `Cap.ZERO`.
 *
 * # Safety: cap must be <= `Long.MAX`.
 */
public fun <T> newCap(cap: Usize, typeLayoutT: TypeLayout<T>): Cap {
    val resolved = requireResolvedElemLayout(typeLayoutT)
    // SAFETY: Upheld by caller.
    return if (resolved.sizeBytes == 0L) {
        ZERO_CAP
    } else {
        UsizeNoHighBit.newUnchecked(cap)
    }
}

// Tiny Vecs are dumb. Skip to:
// - 8 if the element size is 1, because any heap allocator is likely
// to round up a request of less than 8 bytes to at least 8 bytes.
// - 4 if elements are moderate-sized (<= 1 KiB).
// - 1 otherwise, to avoid wasting too much space for very short Vecs.
public fun minNonZeroCap(size: Usize): Usize =
    if (size == Usize.ONE) {
        8.toUsize()
    } else if (size <= 1024.toUsize()) {
        4.toUsize()
    } else {
        Usize.ONE
    }

// Central function for reserve error handling.
public fun handleError(e: TryReserveError): Nothing =
    when (val matchVal = e.kind()) {
        TryReserveErrorKind.CapacityOverflow -> capacityOverflow()
        is TryReserveErrorKind.AllocError -> {
            val layout = matchVal.layout
            handleAllocError(layout)
        }
    }

public fun layoutArray(cap: Usize, elemLayout: Layout): Result<Layout, TryReserveError> {
    // This is only used with `elemLayout`s which are those of real rust types,
    // which lets us use the much-simpler `repeatPacked`.
    check(elemLayout.size() == elemLayout.padToAlign().size())
    return elemLayout.repeatPacked(cap).mapErr { TryReserveError.from(TryReserveErrorKind.CapacityOverflow) }
}
