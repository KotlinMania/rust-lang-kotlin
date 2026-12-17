// port-lint: source iter/adapters/flatten.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.flatten

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.array.iter.IntoIter
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.Fuse
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.asInner
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.fold
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.next
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.nextBack
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.rfold
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.sizeHint
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.tryFold
import io.github.kotlinmania.rustlang.core.iter.adapters.fuse.tryRfold
import io.github.kotlinmania.rustlang.core.iter.adapters.map.Map
import io.github.kotlinmania.rustlang.core.iter.adapters.map.asDoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.adapters.map.asInner
import io.github.kotlinmania.rustlang.core.iter.adapters.map.asIterator
import io.github.kotlinmania.rustlang.core.iter.traits.collect.IntoIterator
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.mem.TransparentTypeLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.allocateNativeCell
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedMul
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingMul
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator that maps each element to an iterator, and yields the elements
 * of the produced iterators.
 *
 * This `class` is created by [Iterator.flatMap]. See its documentation
 * for more.
 */
public open class FlatMap<I, U : IntoIterator<Item, IntoIter>, F, Item, IntoIter> internal constructor(
    public val fieldStorage: MutPtr,
    public val fieldLayout: TypeLayout<FlattenCompat<Map<I, F>, IntoIter>> = UnresolvedTypeLayout(),
) {
    public var inner: FlattenCompat<Map<I, F>, IntoIter>
        get() = fieldLayout.readNative(fieldStorage.rawAddress)
        internal set(value) {
            fieldLayout.writeNative(fieldStorage.rawAddress, value)
        }

    internal constructor(inner: FlattenCompat<Map<I, F>, IntoIter>, fieldLayout: TypeLayout<FlattenCompat<Map<I, F>, IntoIter>> = UnresolvedTypeLayout()) : this(allocateNativeCell(inner, fieldLayout), fieldLayout)

    public fun pointerLayout(): TypeLayout<FlatMap<I, U, F, Item, IntoIter>> = TransparentTypeLayout(fieldLayout, { ptr, layout -> FlatMap<I, U, F, Item, IntoIter>(ptr, layout) }, { it.inner })

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "FlatMap").field("inner", this.inner).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public operator fun <I, U : IntoIterator<Item, IntoIter>, F, Item, IntoIter> invoke(inner: FlattenCompat<Map<I, F>, IntoIter>, fieldLayout: TypeLayout<FlattenCompat<Map<I, F>, IntoIter>> = UnresolvedTypeLayout()): FlatMap<I, U, F, Item, IntoIter> = FlatMap<I, U, F, Item, IntoIter>(inner, fieldLayout)

        public fun <I, U : IntoIterator<Item, IntoIter>, F, Item, IntoIter> fromFieldStorage(fieldStorage: MutPtr, fieldLayout: TypeLayout<FlattenCompat<Map<I, F>, IntoIter>> = UnresolvedTypeLayout()): FlatMap<I, U, F, Item, IntoIter> = FlatMap<I, U, F, Item, IntoIter>(fieldStorage, fieldLayout)

        public fun <ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>> new(iter: I, f: (ItemI) -> U, fieldLayout: TypeLayout<FlattenCompat<Map<I, (ItemI) -> U>, IntoIter>> = UnresolvedTypeLayout()): FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter> where IntoIter : Iterator<IntoIter, ItemU> = FlatMap(inner = FlattenCompat.new<_, _, IntoIter>(iter.map(f).asIterator()).let { adapted0 -> FlattenCompat(Fuse(adapted0.iter.iter?.value), adapted0.frontiter, adapted0.backiter) }, fieldLayout = fieldLayout)
    }
}

public fun <ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).intoParts(): Triple<IntoIter?, I?, IntoIter?> where IntoIter : Iterator<IntoIter, ItemU> =
    Triple(
        this.inner.frontiter,
        this.inner.iter
            .intoInner()
            ?.let({ it.intoInner() }),
        this.inner.backiter,
    )

public fun <Item, IntoIter, I : Clone<I>, U, F : Clone<F>> FlatMap<I, U, F, Item, IntoIter>.clone(): FlatMap<I, U, F, Item, IntoIter> where U : Clone<U>, U : IntoIterator<Item, IntoIter>, IntoIter : Clone<IntoIter>, IntoIter : Iterator<IntoIter, Item> = FlatMap(inner = this.inner.clone(), fieldLayout = this.fieldLayout)

public fun <ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).next(): ItemU? where IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv1 = this.inner
        val adapted2 = FlattenCompat(Fuse(recv1.iter.iter?.asIterator()), recv1.frontiter, recv1.backiter)
        try {
            adapted2.next()
        } finally {
            recv1.iter.iter = adapted2.iter.iter?.value
            recv1.frontiter = adapted2.frontiter
            recv1.backiter = adapted2.backiter
        }
    }

public fun <ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).sizeHint(sizeItemIFn: () -> Usize? = { null }): Pair<Usize, Usize?> where IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv3 = this.inner
        val adapted4 = FlattenCompat(Fuse(recv3.iter.iter?.asIterator()), recv3.frontiter, recv3.backiter)
        try {
            adapted4.sizeHint(sizeItemIFn)
        } finally {
            recv3.iter.iter = adapted4.iter.iter?.value
            recv3.frontiter = adapted4.frontiter
            recv3.backiter = adapted4.backiter
        }
    }

public fun <ItemI, ItemU, IntoIter, Residual, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>, Acc, R> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).tryFold(init: Acc, fold: (Acc, ItemU) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual>, IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv5 = this.inner
        val adapted6 = FlattenCompat(Fuse(recv5.iter.iter?.asIterator()), recv5.frontiter, recv5.backiter)
        try {
            adapted6.tryFold(init, fold, fromOutputRFn, fromResidualRFn)
        } finally {
            recv5.iter.iter = adapted6.iter.iter?.value
            recv5.frontiter = adapted6.frontiter
            recv5.backiter = adapted6.backiter
        }
    }

public fun <ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>, Acc> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).fold(init: Acc, fold: (Acc, ItemU) -> Acc): Acc where IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv7 = this.inner
        val adapted8 = FlattenCompat(Fuse(recv7.iter.iter?.asIterator()), recv7.frontiter, recv7.backiter)
        try {
            adapted8.fold(init, fold)
        } finally {
            recv7.iter.iter = adapted8.iter.iter?.value
            recv7.frontiter = adapted8.frontiter
            recv7.backiter = adapted8.backiter
        }
    }

public fun <ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv9 = this.inner
        val adapted10 = FlattenCompat(Fuse(recv9.iter.iter?.asIterator()), recv9.frontiter, recv9.backiter)
        try {
            adapted10.advanceBy(n)
        } finally {
            recv9.iter.iter = adapted10.iter.iter?.value
            recv9.frontiter = adapted10.frontiter
            recv9.backiter = adapted10.backiter
        }
    }

public fun <ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).count(): Usize where IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv11 = this.inner
        val adapted12 = FlattenCompat(Fuse(recv11.iter.iter?.asIterator()), recv11.frontiter, recv11.backiter)
        try {
            adapted12.count()
        } finally {
            recv11.iter.iter = adapted12.iter.iter?.value
            recv11.frontiter = adapted12.frontiter
            recv11.backiter = adapted12.backiter
        }
    }

public fun <ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).last(): ItemU? where IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv13 = this.inner
        val adapted14 = FlattenCompat(Fuse(recv13.iter.iter?.asIterator()), recv13.frontiter, recv13.backiter)
        try {
            adapted14.last()
        } finally {
            recv13.iter.iter = adapted14.iter.iter?.value
            recv13.frontiter = adapted14.frontiter
            recv13.backiter = adapted14.backiter
        }
    }

public class FlatMapIteratorAdapter<ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>>(
    public val value: FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>,
) : Iterator<FlatMapIteratorAdapter<ItemI, ItemU, IntoIter, I, U>, ItemU> where IntoIter : Iterator<IntoIter, ItemU> {
    public override fun next(): ItemU? = this.value.next()
}

public fun <ItemI, ItemU, IntoIter, I : Iterator<I, ItemI>, U : IntoIterator<ItemU, IntoIter>> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).asIterator(): FlatMapIteratorAdapter<ItemI, ItemU, IntoIter, I, U> where IntoIter : Iterator<IntoIter, ItemU> = FlatMapIteratorAdapter<ItemI, ItemU, IntoIter, I, U>(this)

public fun <ItemI, ItemU, IntoIter, I : DoubleEndedIterator<I, ItemI>, U> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).nextBack(): ItemU? where U : IntoIterator<ItemU, IntoIter>, IntoIter : DoubleEndedIterator<IntoIter, ItemU>, IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv15 = this.inner
        val adapted16 = FlattenCompat(Fuse(recv15.iter.iter?.asDoubleEndedIterator()), recv15.frontiter, recv15.backiter)
        try {
            adapted16.nextBack()
        } finally {
            recv15.iter.iter = adapted16.iter.iter?.value
            recv15.frontiter = adapted16.frontiter
            recv15.backiter = adapted16.backiter
        }
    }

public fun <ItemI, ItemU, IntoIter, Residual, I : DoubleEndedIterator<I, ItemI>, U, Acc, R> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).tryRfold(init: Acc, fold: (Acc, ItemU) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where U : IntoIterator<ItemU, IntoIter>, R : Try<R, Acc, Residual>, IntoIter : DoubleEndedIterator<IntoIter, ItemU>, IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv17 = this.inner
        val adapted18 = FlattenCompat(Fuse(recv17.iter.iter?.asDoubleEndedIterator()), recv17.frontiter, recv17.backiter)
        try {
            adapted18.tryRfold(init, fold, fromOutputRFn, fromResidualRFn)
        } finally {
            recv17.iter.iter = adapted18.iter.iter?.value
            recv17.frontiter = adapted18.frontiter
            recv17.backiter = adapted18.backiter
        }
    }

public fun <ItemI, ItemU, IntoIter, I : DoubleEndedIterator<I, ItemI>, U, Acc> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).rfold(init: Acc, fold: (Acc, ItemU) -> Acc): Acc where U : IntoIterator<ItemU, IntoIter>, IntoIter : DoubleEndedIterator<IntoIter, ItemU>, IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv19 = this.inner
        val adapted20 = FlattenCompat(Fuse(recv19.iter.iter?.asDoubleEndedIterator()), recv19.frontiter, recv19.backiter)
        try {
            adapted20.rfold(init, fold)
        } finally {
            recv19.iter.iter = adapted20.iter.iter?.value
            recv19.frontiter = adapted20.frontiter
            recv19.backiter = adapted20.backiter
        }
    }

public fun <ItemI, ItemU, IntoIter, I : DoubleEndedIterator<I, ItemI>, U> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where U : IntoIterator<ItemU, IntoIter>, IntoIter : DoubleEndedIterator<IntoIter, ItemU>, IntoIter : Iterator<IntoIter, ItemU> =
    run {
        val recv21 = this.inner
        val adapted22 = FlattenCompat(Fuse(recv21.iter.iter?.asDoubleEndedIterator()), recv21.frontiter, recv21.backiter)
        try {
            adapted22.advanceBackBy(n)
        } finally {
            recv21.iter.iter = adapted22.iter.iter?.value
            recv21.frontiter = adapted22.frontiter
            recv21.backiter = adapted22.backiter
        }
    }

public class FlatMapDoubleEndedIteratorAdapter<ItemI, ItemU, IntoIter, I : DoubleEndedIterator<I, ItemI>, U>(
    public val value: FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>,
) : DoubleEndedIterator<FlatMapDoubleEndedIteratorAdapter<ItemI, ItemU, IntoIter, I, U>, ItemU> where U : IntoIterator<ItemU, IntoIter>, IntoIter : DoubleEndedIterator<IntoIter, ItemU>, IntoIter : Iterator<IntoIter, ItemU> {
    public override fun next(): ItemU? = this.value.next()

    public override fun nextBack(): ItemU? = this.value.nextBack()
}

public fun <ItemI, ItemU, IntoIter, I : DoubleEndedIterator<I, ItemI>, U> (FlatMap<I, U, (ItemI) -> U, ItemU, IntoIter>).asDoubleEndedIterator(): FlatMapDoubleEndedIteratorAdapter<ItemI, ItemU, IntoIter, I, U> where U : IntoIterator<ItemU, IntoIter>, IntoIter : DoubleEndedIterator<IntoIter, ItemU>, IntoIter : Iterator<IntoIter, ItemU> = FlatMapDoubleEndedIteratorAdapter<ItemI, ItemU, IntoIter, I, U>(this)

public fun <Source, Item, IntoIter, I, U, F> FlatMap<I, U, F, Item, IntoIter>.asInner(): Source where I : SourceIter<Source>, I : TrustedFused, U : IntoIterator<Item, IntoIter>, IntoIter : Iterator<IntoIter, Item> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return Fuse(
        this.inner.iter.iter?.let { adaptedItem23 ->
            object : SourceIter<Source>, TrustedFused {
                public override fun asInner(): Source = adaptedItem23.asInner()
            }
        },
    ).asInner()
}

/**
 * An iterator that flattens one level of nesting in an iterator of things
 * that can be turned into iterators.
 *
 * This `class` is created by the [flatten] method on [Iterator]. See its
 * documentation for more.
 *
 * [flatten]: Iterator.flatten()
 */
public open class Flatten<I : Iterator<I, Item>, Item, IntoIter> internal constructor(
    public val fieldStorage: MutPtr,
    public val fieldLayout: TypeLayout<FlattenCompat<I, IntoIter>> = UnresolvedTypeLayout(),
) where Item : IntoIterator<*, IntoIter> {
    public var inner: FlattenCompat<I, IntoIter>
        get() = fieldLayout.readNative(fieldStorage.rawAddress)
        internal set(value) {
            fieldLayout.writeNative(fieldStorage.rawAddress, value)
        }

    internal constructor(inner: FlattenCompat<I, IntoIter>, fieldLayout: TypeLayout<FlattenCompat<I, IntoIter>> = UnresolvedTypeLayout()) : this(allocateNativeCell(inner, fieldLayout), fieldLayout)

    public fun pointerLayout(): TypeLayout<Flatten<I, Item, IntoIter>> = TransparentTypeLayout(fieldLayout, { ptr, layout -> Flatten<I, Item, IntoIter>(ptr, layout) }, { it.inner })

    public companion object {
        public operator fun <I : Iterator<I, Item>, Item, IntoIter> invoke(inner: FlattenCompat<I, IntoIter>, fieldLayout: TypeLayout<FlattenCompat<I, IntoIter>> = UnresolvedTypeLayout()): Flatten<I, Item, IntoIter> where Item : IntoIterator<*, IntoIter> = Flatten<I, Item, IntoIter>(inner, fieldLayout)

        public fun <I : Iterator<I, Item>, Item, IntoIter> fromFieldStorage(fieldStorage: MutPtr, fieldLayout: TypeLayout<FlattenCompat<I, IntoIter>> = UnresolvedTypeLayout()): Flatten<I, Item, IntoIter> where Item : IntoIterator<*, IntoIter> = Flatten<I, Item, IntoIter>(fieldStorage, fieldLayout)

        public fun <Item, IntoIter, I : Iterator<I, Item>> new(iter: I, fieldLayout: TypeLayout<FlattenCompat<I, IntoIter>> = UnresolvedTypeLayout()): Flatten<I, Item, IntoIter> where Item : IntoIterator<*, IntoIter> = Flatten(inner = FlattenCompat.new(iter), fieldLayout = fieldLayout)
    }
}

public fun <ItemI, ItemU, I, U> Flatten<I, ItemI, U>.fmt(f: StringBuilder): Result<Unit, Error> where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> =
    run {
        DebugStruct(f, "Flatten").field("inner", this.inner).finish()
        Result.Ok<Unit, Error>(Unit)
    }

public fun <ItemI, ItemU, I, U> Flatten<I, ItemI, U>.clone(): Flatten<I, ItemI, U> where I : Clone<I>, I : Iterator<I, ItemI>, U : Clone<U>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> = Flatten(inner = this.inner.clone(), fieldLayout = this.fieldLayout)

public fun <ItemI, ItemU, I, U> Flatten<I, ItemI, U>.next(): ItemU? where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> = this.inner.next()

public fun <ItemI, ItemU, I, U> Flatten<I, ItemI, U>.sizeHint(sizeItemIFn: () -> Usize? = { null }): Pair<Usize, Usize?> where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> = this.inner.sizeHint(sizeItemIFn)

public fun <ItemI, ItemU, Residual, I, U, Acc, R> Flatten<I, ItemI, U>.tryFold(init: Acc, fold: (Acc, ItemU) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, R : Try<R, Acc, Residual>, ItemI : IntoIterator<ItemU, U> = this.inner.tryFold(init, fold, fromOutputRFn, fromResidualRFn)

public fun <ItemI, ItemU, I, U, Acc> Flatten<I, ItemI, U>.fold(init: Acc, fold: (Acc, ItemU) -> Acc): Acc where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> = this.inner.fold(init, fold)

public fun <ItemI, ItemU, I, U> Flatten<I, ItemI, U>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> = this.inner.advanceBy(n)

public fun <ItemI, ItemU, I, U> Flatten<I, ItemI, U>.count(): Usize where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> = this.inner.count()

public fun <ItemI, ItemU, I, U> Flatten<I, ItemI, U>.last(): ItemU? where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> = this.inner.last()

public fun <ItemI, ItemU, I, U> Flatten<I, ItemI, U>.nextBack(): ItemU? where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> = this.inner.nextBack()

public fun <ItemI, ItemU, Residual, I, U, Acc, R> Flatten<I, ItemI, U>.tryRfold(init: Acc, fold: (Acc, ItemU) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, R : Try<R, Acc, Residual>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> = this.inner.tryRfold(init, fold, fromOutputRFn, fromResidualRFn)

public fun <ItemI, ItemU, I, U, Acc> Flatten<I, ItemI, U>.rfold(init: Acc, fold: (Acc, ItemU) -> Acc): Acc where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> = this.inner.rfold(init, fold)

public fun <ItemI, ItemU, I, U> Flatten<I, ItemI, U>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> = this.inner.advanceBackBy(n)

public fun <Source, Item, IntoIter, I> Flatten<I, Item, IntoIter>.asInner(): Source where I : SourceIter<Source>, I : TrustedFused, I : Iterator<I, Item>, Item : IntoIterator<*, IntoIter> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.inner.iter.asInner()
}

/**
 * Creates a `Flatten` iterator from the default value of `I`.
 *
 * ```kotlin
 * val iter: Flatten<ArrayDeque<UByteArray>> = Default.default()
 * check(iter.count() == 0)
 * ```
 */
public fun <Item, IntoIter, I> defaultFlattenI(fieldLayout: TypeLayout<FlattenCompat<I, IntoIter>> = UnresolvedTypeLayout(), defaultIFn: () -> I): Flatten<I, Item, IntoIter> where I : Default<I>, I : Iterator<I, Item>, Item : IntoIterator<*, IntoIter> = Flatten.new(defaultIFn(), fieldLayout = fieldLayout)

/**
 * Real logic of both `Flatten` and `FlatMap` which simply delegate to
 * this type.
 */
public open class FlattenCompat<I, U>(
    public var iter: Fuse<I>,
    public var frontiter: U?,
    public var backiter: U?,
) {
    public open fun clone(): FlattenCompat<I, U> = FlattenCompat(iter, frontiter, backiter)

    public companion object {
        /**
         * Adapts an iterator by flattening it, for use in `flatten()` and `flatMap()`.
         */
        public fun <Item, I, U> new(iter: I): FlattenCompat<I, U> where I : Iterator<I, Item> = FlattenCompat(iter = iter.fuse(), frontiter = null, backiter = null)
    }
}

/**
 * Folds the inner iterators into an accumulator by applying an operation.
 *
 * Folds over the inner iterators, not over their elements. Is used by the `fold`, `count`,
 * and `last` methods.
 */
public fun <ItemI, ItemU, I, U, Acc> FlattenCompat<I, U>.iterFold(acc: Acc, fold: (Acc, U) -> Acc): Acc where I : Iterator<I, ItemI>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> {
    var acc1 = acc
    fun <Item, IntoIter, T : IntoIterator<Item, IntoIter>, Acc> flatten(fold1: (Acc, IntoIter) -> Acc): (Acc, T) -> Acc where IntoIter : Iterator<IntoIter, Item> = { acc2, iter -> fold1(acc2, iter.intoIter()) }
    when (val matchVal = this.frontiter) {
        null -> {}
        else -> {
            val iter = matchVal
            acc1 = fold(acc1, iter)
        }
    }
    acc1 = this.iter.fold(acc1, flatten(fold))
    when (val matchVal1 = this.backiter) {
        null -> {}
        else -> {
            val iter1 = matchVal1
            acc1 = fold(acc1, iter1)
        }
    }
    return acc1
}

/**
 * Folds over the inner iterators as long as the given function returns successfully,
 * always storing the most recent inner iterator in `self.frontiter`.
 *
 * Folds over the inner iterators, not over their elements. Is used by the `tryFold` and
 * `advanceBy` methods.
 */
public fun <ItemI, ItemU, Residual, I, U, Acc, R> FlattenCompat<I, U>.iterTryFold(acc: Acc, fold: (Acc, U) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, ItemI>, R : Try<R, Acc, Residual>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> {
    var acc1 = acc
    fun <Item, IntoIter, Residual, T : IntoIterator<Item, IntoIter>, Acc, R : Try<R, Acc, Residual>> flatten(frontiter: IntoIter?, fold1: (Acc, IntoIter) -> R): (Acc, T) -> R where IntoIter : Iterator<IntoIter, Item> {
        var frontiter1 = frontiter
        return { acc2, iter -> fold1(acc2, (iter.intoIter()).also { frontiter1 = it }) }
    }
    when (val matchVal = this.frontiter) {
        null -> {}
        else -> {
            val iter = matchVal
            acc1 =
                when (val tryBranch = fold(acc1, iter).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
        }
    }
    this.frontiter = null
    acc1 =
        when (val tryBranch = this.iter.tryFold(acc1, flatten(this.frontiter, fold), fromOutputRFn, fromResidualRFn).branch()) {
            is ControlFlow.Continue -> tryBranch.value
            is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
        }
    this.frontiter = null
    when (val matchVal1 = this.backiter) {
        null -> {}
        else -> {
            val iter1 = matchVal1
            acc1 =
                when (val tryBranch = fold(acc1, iter1).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
        }
    }
    this.backiter = null
    return fromOutputRFn(acc1)
}

/**
 * Folds the inner iterators into an accumulator by applying an operation, starting form the
 * back.
 *
 * Folds over the inner iterators, not over their elements. Is used by the `rfold` method.
 */
public fun <ItemI, ItemU, I, U, Acc> FlattenCompat<I, U>.iterRfold(acc: Acc, fold: (Acc, U) -> Acc): Acc where I : DoubleEndedIterator<I, ItemI>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> {
    var acc1 = acc
    fun <Item, IntoIter, T : IntoIterator<Item, IntoIter>, Acc> flatten(fold1: (Acc, IntoIter) -> Acc): (Acc, T) -> Acc where IntoIter : Iterator<IntoIter, Item> = { acc2, iter -> fold1(acc2, iter.intoIter()) }
    when (val matchVal = this.backiter) {
        null -> {}
        else -> {
            val iter = matchVal
            acc1 = fold(acc1, iter)
        }
    }
    acc1 = this.iter.rfold(acc1, flatten(fold))
    when (val matchVal1 = this.frontiter) {
        null -> {}
        else -> {
            val iter1 = matchVal1
            acc1 = fold(acc1, iter1)
        }
    }
    return acc1
}

/**
 * Folds over the inner iterators in reverse order as long as the given function returns
 * successfully, always storing the most recent inner iterator in `self.backiter`.
 *
 * Folds over the inner iterators, not over their elements. Is used by the `tryRfold` and
 * `advanceBackBy` methods.
 */
public fun <ItemI, ItemU, Residual, I, U, Acc, R> FlattenCompat<I, U>.iterTryRfold(acc: Acc, fold: (Acc, U) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, ItemI>, R : Try<R, Acc, Residual>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> {
    var acc1 = acc
    fun <Item, IntoIter, Output, Residual, T : IntoIterator<Item, IntoIter>, Acc, R : Try<R, Output, Residual>> flatten(backiter: IntoIter?, fold1: (Acc, IntoIter) -> R): (Acc, T) -> R where IntoIter : Iterator<IntoIter, Item> {
        var backiter1 = backiter
        return { acc2, iter -> fold1(acc2, (iter.intoIter()).also { backiter1 = it }) }
    }
    when (val matchVal = this.backiter) {
        null -> {}
        else -> {
            val iter = matchVal
            acc1 =
                when (val tryBranch = fold(acc1, iter).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
        }
    }
    this.backiter = null
    acc1 =
        when (val tryBranch = this.iter.tryRfold(acc1, flatten(this.backiter, fold), fromOutputRFn, fromResidualRFn).branch()) {
            is ControlFlow.Continue -> tryBranch.value
            is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
        }
    this.backiter = null
    when (val matchVal1 = this.frontiter) {
        null -> {}
        else -> {
            val iter1 = matchVal1
            acc1 =
                when (val tryBranch = fold(acc1, iter1).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
        }
    }
    this.frontiter = null
    return fromOutputRFn(acc1)
}

// See also the `OneShot` specialization below.
public fun <ItemI, ItemU, I, U> FlattenCompat<I, U>.next(): ItemU? where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> {
    while (true) {
        if (andThenOrClear(this.frontiter, { it.next() }) != null) {
            val elt = andThenOrClear(this.frontiter, { it.next() })
            return elt
        }
        when (val matchVal = this.iter.next()) {
            null -> {
                return andThenOrClear(this.backiter, { it.next() })
            }
            else -> {
                val inner = matchVal
                this.frontiter = inner.intoIter()
            }
        }
    }
}

public fun <ItemI, ItemU, I, U> FlattenCompat<I, U>.sizeHint(sizeItemIFn: () -> Usize? = { null }): Pair<Usize, Usize?> where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> {
    val (flo, fhi) =
        run {
            val optRecv24 = this.frontiter
            val optDefault24 = Pair(Usize.ZERO, Usize.ZERO)
            if (optRecv24 != null) optRecv24.let({ it.sizeHint() }) else optDefault24
        }
    val (blo, bhi) =
        run {
            val optRecv25 = this.backiter
            val optDefault25 = Pair(Usize.ZERO, Usize.ZERO)
            if (optRecv25 != null) optRecv25.let({ it.sizeHint() }) else optDefault25
        }
    val lo = flo.saturatingAdd(blo)
    when (val matchVal = sizeItemIFn()) {
        null -> {}
        else -> {
            val fixedSize = matchVal
            val (lower, upper) = this.iter.sizeHint()
            val lower1 = lower.saturatingMul(fixedSize).saturatingAdd(lo)
            val upper1 = run tryBlock26@{ (((fhi ?: return@tryBlock26 null).checkedAdd((bhi ?: return@tryBlock26 null)) ?: return@tryBlock26 null).checkedAdd((fixedSize.checkedMul((upper ?: return@tryBlock26 null)) ?: return@tryBlock26 null)) ?: return@tryBlock26 null) }
            return Pair(lower1, upper1)
        }
    }
    return run {
        val matchVal1 = Triple(this.iter.sizeHint(), fhi, bhi)
        when {
            matchVal1.first.first == Usize.ZERO && matchVal1.first.second != null && matchVal1.first.second == Usize.ZERO && matchVal1.second != null && matchVal1.third != null -> {
                val a = matchVal1.second!!
                val b = matchVal1.third!!
                Pair(lo, a.checkedAdd(b))
            }
            else -> Pair(lo, null)
        }
    }
}

public fun <ItemI, ItemU, Residual, I, U, Acc, R> FlattenCompat<I, U>.tryFold(init: Acc, fold: (Acc, ItemU) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, R : Try<R, Acc, Residual>, ItemI : IntoIterator<ItemU, U> {
    fun <Item, Residual, U : Iterator<U, Item>, Acc, R : Try<R, Acc, Residual>> flatten(fold1: (Acc, Item) -> R, innerFromOutputRFn: (Acc) -> R, innerFromResidualRFn: (Residual) -> R): (Acc, U) -> R = { acc, iter -> iter.tryFold(acc, fold1, innerFromOutputRFn, innerFromResidualRFn) }
    return this.iterTryFold(init, flatten(fold, fromOutputRFn, fromResidualRFn), fromOutputRFn, fromResidualRFn)
}

public fun <ItemI, ItemU, I, U, Acc> FlattenCompat<I, U>.fold(init: Acc, fold: (Acc, ItemU) -> Acc): Acc where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> {
    fun <Item, U : Iterator<U, Item>, Acc> flatten(fold1: (Acc, Item) -> Acc): (Acc, U) -> Acc = { acc, iter -> iter.fold(acc, fold1) }
    return this.iterFold(init, flatten(fold))
}

public fun <ItemI, ItemU, I, U> FlattenCompat<I, U>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> {
    fun <Item, U : Iterator<U, Item>> advance(n1: Usize, iter: U): ControlFlow<Unit, Usize> =
        run {
            val matchVal = iter.advanceBy(n1)
            when (matchVal) {
                is Result.Ok<*, *> -> {
                    ControlFlow.Break(Unit)
                }
                is Result.Err<*, *> -> {
                    val remaining = matchVal.errValue()
                    ControlFlow.Continue(remaining.get())
                }
            }
        }
    return when (val matchVal = this.iterTryFold(n, ::advance, { wArg0: Usize -> ControlFlow.fromOutput<Unit, Usize>(wArg0) }, { wArg0: ControlFlow<Unit, Nothing> -> ControlFlow.fromResidual<Unit, Usize>(wArg0) })) {
        is ControlFlow.Continue -> {
            val remaining = matchVal.cfContinueValue()
            run {
                val optRecv27 = NonZero.new<NonZeroUsizeInner, Usize>(remaining)
                val optDefault27 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                if (optRecv27 != null) optRecv27.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) }) else optDefault27
            }
        }
        else -> Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
    }
}

public fun <ItemI, ItemU, I, U> FlattenCompat<I, U>.count(): Usize where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> {
    fun <Item, U : Iterator<U, Item>> count(acc: Usize, iter: U): Usize = acc + iter.count()
    return this.iterFold(Usize.ZERO, ::count)
}

public fun <ItemI, ItemU, I, U> FlattenCompat<I, U>.last(): ItemU? where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> {
    fun <Item, U : Iterator<U, Item>> last(last: Item?, iter: U): Item? = (iter.last() ?: last)
    return this.iterFold(null, ::last)
}

public class FlattenCompatIteratorAdapter<ItemI, ItemU, I, U>(
    public val value: FlattenCompat<I, U>,
) : Iterator<FlattenCompatIteratorAdapter<ItemI, ItemU, I, U>, ItemU> where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> {
    public override fun next(): ItemU? = this.value.next()
}

public fun <ItemI, ItemU, I, U> FlattenCompat<I, U>.asIterator(): FlattenCompatIteratorAdapter<ItemI, ItemU, I, U> where I : Iterator<I, ItemI>, U : Iterator<U, ItemU>, ItemI : IntoIterator<ItemU, U> = FlattenCompatIteratorAdapter<ItemI, ItemU, I, U>(this)

// See also the `OneShot` specialization below.
public fun <ItemI, ItemU, I, U> FlattenCompat<I, U>.nextBack(): ItemU? where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> {
    while (true) {
        if (andThenOrClear(this.backiter, { b -> b.nextBack() }) != null) {
            val elt = andThenOrClear(this.backiter, { b -> b.nextBack() })
            return elt
        }
        when (val matchVal = this.iter.nextBack()) {
            null -> {
                return andThenOrClear(this.frontiter, { f -> f.nextBack() })
            }
            else -> {
                val inner = matchVal
                this.backiter = inner.intoIter()
            }
        }
    }
}

public fun <ItemI, ItemU, Residual, I, U, Acc, R> FlattenCompat<I, U>.tryRfold(init: Acc, fold: (Acc, ItemU) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, R : Try<R, Acc, Residual>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> {
    fun <Item, Residual, U : DoubleEndedIterator<U, Item>, Acc, R : Try<R, Acc, Residual>> flatten(fold1: (Acc, Item) -> R, innerFromOutputRFn: (Acc) -> R, innerFromResidualRFn: (Residual) -> R): (Acc, U) -> R = { acc, iter -> iter.tryRfold(acc, fold1, innerFromOutputRFn, innerFromResidualRFn) }
    return this.iterTryRfold(init, flatten(fold, fromOutputRFn, fromResidualRFn), fromOutputRFn, fromResidualRFn)
}

public fun <ItemI, ItemU, I, U, Acc> FlattenCompat<I, U>.rfold(init: Acc, fold: (Acc, ItemU) -> Acc): Acc where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> {
    fun <Item, U : DoubleEndedIterator<U, Item>, Acc> flatten(fold1: (Acc, Item) -> Acc): (Acc, U) -> Acc = { acc, iter -> iter.rfold(acc, fold1) }
    return this.iterRfold(init, flatten(fold))
}

public fun <ItemI, ItemU, I, U> FlattenCompat<I, U>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> {
    fun <Item, U : DoubleEndedIterator<U, Item>> advance(n1: Usize, iter: U): ControlFlow<Unit, Usize> =
        run {
            val matchVal = iter.advanceBackBy(n1)
            when (matchVal) {
                is Result.Ok<*, *> -> {
                    ControlFlow.Break(Unit)
                }
                is Result.Err<*, *> -> {
                    val remaining = matchVal.errValue()
                    ControlFlow.Continue(remaining.get())
                }
            }
        }
    return when (val matchVal = this.iterTryRfold(n, ::advance, { wArg0: Usize -> ControlFlow.fromOutput<Unit, Usize>(wArg0) }, { wArg0: ControlFlow<Unit, Nothing> -> ControlFlow.fromResidual<Unit, Usize>(wArg0) })) {
        is ControlFlow.Continue -> {
            val remaining = matchVal.cfContinueValue()
            run {
                val optRecv28 = NonZero.new<NonZeroUsizeInner, Usize>(remaining)
                val optDefault28 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                if (optRecv28 != null) optRecv28.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) }) else optDefault28
            }
        }
        else -> Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
    }
}

public class FlattenCompatDoubleEndedIteratorAdapter<ItemI, ItemU, I, U>(
    public val value: FlattenCompat<I, U>,
) : DoubleEndedIterator<FlattenCompatDoubleEndedIteratorAdapter<ItemI, ItemU, I, U>, ItemU> where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> {
    public override fun next(): ItemU? = this.value.next()

    public override fun nextBack(): ItemU? = this.value.nextBack()
}

public fun <ItemI, ItemU, I, U> FlattenCompat<I, U>.asDoubleEndedIterator(): FlattenCompatDoubleEndedIteratorAdapter<ItemI, ItemU, I, U> where I : DoubleEndedIterator<I, ItemI>, U : DoubleEndedIterator<U, ItemU>, ItemI : IntoIterator<ItemU, U>, U : Iterator<U, ItemU> = FlattenCompatDoubleEndedIteratorAdapter<ItemI, ItemU, I, U>(this)

public interface ConstSizeIntoIterator<Item, out IntoIter> : IntoIterator<Item, IntoIter> {
    public fun size(): Usize?
}

public fun <Item, IntoIter, T> constSizeIntoIteratorSizeT(): Usize? where T : IntoIterator<Item, IntoIter>, IntoIter : Iterator<IntoIter, Item> = null

public fun <T> constSizeIntoIteratorSizeTArrayn(n: Usize = Usize.ZERO): Usize? = n

public fun <T> constSizeIntoIteratorSizeTArraynConstSizeIntoIterator(n: Usize = Usize.ZERO): Usize? = n

internal fun <T, U> andThenOrClear(opt: T?, f: (T) -> U?): U? {
    var opt1 = opt
    val x = f((opt1 ?: return null))
    if (x == null) {
        opt1 = null
    }
    return x
}

/**
 * Specialization trait for iterator types that never return more than one item.
 *
 * Note that we still have to deal with the possibility that the iterator was
 * already exhausted before it came into our control.
 */
public interface OneShot

// These all have exactly one item, if not already consumed.

// These are always empty, which is fine to optimize too.

// These adapters never increase the number of items.
// (There are more possible, but for now this matches BoundedSize above.)

internal fun <Item, IntoIter, I> intoItem(inner: I): Item? where I : IntoIterator<Item, IntoIter>, IntoIter : OneShot, IntoIter : Iterator<IntoIter, Item> = inner.intoIter().next()

internal fun <Item, IntoIter, I : IntoIterator<Item, IntoIter>, Acc> flattenOne(fold: (Acc, Item) -> Acc): (Acc, I) -> Acc where IntoIter : OneShot, IntoIter : Iterator<IntoIter, Item> =
    { acc, inner ->
        when (val matchVal = inner.intoIter().next()) {
            null -> acc
            else -> {
                val item = matchVal
                fold(acc, item)
            }
        }
    }

internal fun <Item, IntoIter, Residual, I : IntoIterator<Item, IntoIter>, Acc, R : Try<R, Acc, Residual>> tryFlattenOne(fold: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R): (Acc, I) -> R where IntoIter : OneShot, IntoIter : Iterator<IntoIter, Item> =
    { acc, inner ->
        when (val matchVal = inner.intoIter().next()) {
            null -> fromOutputRFn(acc)
            else -> {
                val item = matchVal
                fold(acc, item)
            }
        }
    }

internal fun <Item, IntoIter, I> advanceByOne(n: NonZero<Usize, NonZeroUsizeInner>, inner: I): NonZero<Usize, NonZeroUsizeInner>? where I : IntoIterator<Item, IntoIter>, IntoIter : OneShot, IntoIter : Iterator<IntoIter, Item> =
    when (inner.intoIter().next()) {
        null -> n
        else -> NonZero.new<NonZeroUsizeInner, Usize>(n.get() - Usize.ONE)
    }

// Specialization: When the inner iterator `U` never returns more than one item, the `frontiter` and
// `backiter` states are a waste, because they'll always have already consumed their item. So in
// this impl, we completely ignore them and just focus on `self.iter`, and we only call the inner
// `U.next()` one time.
//
// It's mostly fine if we accidentally mix this with the more generic impls, e.g. by forgetting to
// specialize one of the methods. If the other impl did set the front or back, we wouldn't see it
// here, but it would be empty anyway; and if the other impl looked for a front or back that we
// didn't bother setting, it would just see `None` (or a previous empty) and move on.
//
// An exception to that is `advanceBy(0)` and `advanceBackBy(0)`, where the generic impls may set
// `frontiter` or `backiter` without consuming the item, so we **must** override those.

// Note: We don't actually care about `U: DoubleEndedIterator`, since forward and backward are the
// same for a one-shot iterator, but we have to keep that to match the default specialization.
