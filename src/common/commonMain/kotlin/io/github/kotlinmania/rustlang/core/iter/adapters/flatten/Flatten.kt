// port-lint: source iter/adapters/flatten.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.flatten

import io.github.kotlinmania.rustlang.core.Usize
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
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingMul
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * An iterator that maps each element to an iterator, and yields the elements
 * of the produced iterators.
 *
 * This `class` is created by [Iterator.flatMap]. See its documentation
 * for more.
 */
public open class FlatMap<I : Iterator<*, ItemI>, ItemI, ItemU> internal constructor(
    private var iter: I,
    private val f: (ItemI) -> Iterable<ItemU>,
    private var current: List<ItemU>? = null,
    private var currentIndex: Int = 0,
) : Iterator<FlatMap<I, ItemI, ItemU>, ItemU>,
    Clone<FlatMap<I, ItemI, ItemU>> {
    @Suppress("UNCHECKED_CAST")
    public override fun clone(): FlatMap<I, ItemI, ItemU> =
        FlatMap(
            iter = if (iter is Clone<*>) (iter as Clone<I>).clone() else iter,
            f = f,
            current = current,
            currentIndex = currentIndex,
        )

    public override fun next(): ItemU? {
        while (true) {
            val cur = current
            if (cur != null && currentIndex < cur.size) {
                return cur[currentIndex++]
            }
            val nextOuter =
                iter.next() ?: run {
                    current = null
                    currentIndex = 0
                    return null
                }
            val nextInner = f(nextOuter)
            current = if (nextInner is List<ItemU>) nextInner else nextInner.toList()
            currentIndex = 0
        }
    }

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val cur = current
        val curRem = if (cur != null && currentIndex < cur.size) (cur.size - currentIndex).toUsize() else Usize.ZERO
        val (_, outerHi) = iter.sizeHint()
        val hi = if (outerHi == Usize.ZERO) curRem else null
        return Pair(curRem, hi)
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "FlatMap").field("iter", this.iter).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <ItemI, ItemU, I : Iterator<*, ItemI>> new(
            iter: I,
            f: (ItemI) -> Iterable<ItemU>,
        ): FlatMap<I, ItemI, ItemU> = FlatMap(iter = iter, f = f)
    }
}

public fun <ItemI, ItemU, I : Iterator<*, ItemI>> I.flatMap(f: (ItemI) -> Iterable<ItemU>): FlatMap<I, ItemI, ItemU> = FlatMap.new(this, f)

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
