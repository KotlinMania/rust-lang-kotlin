// port-lint: source iter/adapters/filter_map.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.filtermap

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.array.iter.IntoIter
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.mem.AddressableLocal
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.alignUpBytes
import io.github.kotlinmania.rustlang.core.mem.forget
import io.github.kotlinmania.rustlang.core.mem.manuallydrop.ManuallyDrop
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.assumeInitDrop
import io.github.kotlinmania.rustlang.core.mem.needsDrop
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.constptr.byteAdd
import io.github.kotlinmania.rustlang.core.ptr.constptr.cast
import io.github.kotlinmania.rustlang.core.ptr.copyNonoverlapping
import io.github.kotlinmania.rustlang.core.ptr.mutptr.add
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asMutPtr
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * An iterator that uses `f` to both filter and map elements from `iter`.
 *
 * This `class` is created by the [filterMap] method on [Iterator]. See its
 * documentation for more.
 *
 * [filterMap]: Iterator.filterMap
 * [Iterator]: trait.Iterator.html
 */
public open class FilterMap<I, F>(
    public var iter: I,
    public var f: F,
) {
    public open fun clone(): FilterMap<I, F> = FilterMap(iter, f)

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "FilterMap").field("iter", this.iter).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <I, F> typeLayout(typeLayoutI: TypeLayout<I>, typeLayoutF: TypeLayout<F>): TypeLayout<FilterMap<I, F>> =
            object : TypeLayout<FilterMap<I, F>> {
                override val alignBytes: Long = listOf(1L, typeLayoutI.alignBytes, typeLayoutF.alignBytes).max()
                private val off1: Long = alignUpBytes(typeLayoutI.sizeBytes, typeLayoutF.alignBytes)
                override val sizeBytes: Long = alignUpBytes((off1 + typeLayoutF.sizeBytes), alignBytes)
                override fun readNative(addr: Long): FilterMap<I, F> =
                    FilterMap(
                        (typeLayoutI).readNative(addr),
                        (typeLayoutF).readNative(addr + off1),
                    )
                override fun writeNative(addr: Long, value: FilterMap<I, F>) {
                    (typeLayoutI).writeNative(addr, value.iter)
                    (typeLayoutF).writeNative(addr + off1, value.f)
                }
                override fun readBytes(buf: ByteArray, offset: Int): FilterMap<I, F> =
                    FilterMap(
                        (typeLayoutI).readBytes(buf, offset),
                        (typeLayoutF).readBytes(buf, offset + off1.toInt()),
                    )
                override fun writeBytes(buf: ByteArray, offset: Int, value: FilterMap<I, F>) {
                    (typeLayoutI).writeBytes(buf, offset, value.iter)
                    (typeLayoutF).writeBytes(buf, offset + off1.toInt(), value.f)
                }
            }

        public fun <I, F> new(iter: I, f: F): FilterMap<I, F> = FilterMap(iter = iter, f = f)
    }
}

internal fun <T, B, Acc> filterMapFold(f: (T) -> B?, fold: (Acc, B) -> Acc): (Acc, T) -> Acc =
    { acc, item ->
        when (val matchVal = f(item)) {
            null -> acc
            else -> {
                val x = matchVal
                fold(acc, x)
            }
        }
    }

internal fun <Residual, T, B, Acc, R : Try<R, Acc, Residual>> filterMapTryFold(f: (T) -> B?, fold: (Acc, B) -> R, fromOutputRFn: (Acc) -> R): (Acc, T) -> R =
    { acc, item ->
        when (val matchVal = f(item)) {
            null -> fromOutputRFn(acc)
            else -> {
                val x = matchVal
                fold(acc, x)
            }
        }
    }

public fun <Item, B, I : Iterator<I, Item>> (FilterMap<I, (Item) -> B?>).next(): B? = this.iter.findMap(this.f)

public fun <Item, B, I : Iterator<I, Item>> (FilterMap<I, (Item) -> B?>).nextChunk(n: Usize = Usize.ZERO): Result<List<B>, IntoIter<B>> {
    open class Guard<T>(
        public var array: MutableList<MaybeUninit<T>>,
        public var initialized: Int,
    ) : Drop {
        public override fun drop() {
            if (needsDrop<T>()) {
                // SAFETY: self.initialized is always <= N, which also is the length of the array.
                run {
                    this.array.subList(0, this.initialized).assumeInitDrop()
                }
            }
        }
    }
    val nCount = n.toIndex()
    val array: MutableList<MaybeUninit<B>> = MutableList(nCount) { MaybeUninit.uninit(UnresolvedTypeLayout<B>()) }
    val guard = Guard(array = array, initialized = 0)
    val result =
        this.iter.tryForEach({ element ->
            val idx = guard.initialized
            val localStorageL94C12 = AddressableLocal((this.f)(element), UnresolvedTypeLayout<B?>())
            val value by localStorageL94C12
            guard.initialized = idx + (if (value != null) 1 else 0)
            // SAFETY: Loop conditions ensure the index is in bounds.
            run {
                val optPayloadAt: ConstPtr = (localStorageL94C12.asConstPtr()).byteAdd(Usize.ZERO).cast()
                val dst = guard.array.asMutPtr().add(idx.toUsize(), UnresolvedTypeLayout<MaybeUninit<B>>())
                copyNonoverlapping<MaybeUninit<B>>(optPayloadAt, dst, Usize.ONE, typeLayoutT = UnresolvedTypeLayout<MaybeUninit<B>>())
                forget(value)
            }
            if (guard.initialized < nCount) {
                ControlFlow.Continue(Unit)
            } else {
                ControlFlow.Break(Unit)
            }
        }, { wArg0: Unit -> ControlFlow.fromOutput<Unit, Unit>(wArg0) }, { wArg0: ControlFlow<Unit, Nothing> -> ControlFlow.fromResidual<Unit, Unit>(wArg0) })
    val guard1 = ManuallyDrop.new(guard)
    return when (result) {
        is ControlFlow.Break -> {
            // SAFETY: The loop above is only explicitly broken when the array has been fully initialized
            Result.Ok<List<B>, IntoIter<B>>(MaybeUninit.arrayAssumeInit(array, nCount))
        }
        is ControlFlow.Continue -> {
            val initialized = (guard1).deref().initialized
            // SAFETY: The range is in bounds since the loop breaks when reaching N elements.
            Result.Err<List<B>, IntoIter<B>>(IntoIter.newUnchecked(array, Range(start = Usize.ZERO, end = initialized.toUsize()), n))
        }
    }
}

public fun <Item, B, I : Iterator<I, Item>> (FilterMap<I, (Item) -> B?>).sizeHint(): Pair<Usize, Usize?> {
    val (_, upper) = this.iter.sizeHint()
    return Pair(Usize.ZERO, upper)
    // can't know a lower bound, due to the predicate
}

public fun <Item, Residual, B, I : Iterator<I, Item>, Acc, R> (FilterMap<I, (Item) -> B?>).tryFold(init: Acc, fold: (Acc, B) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> = this.iter.tryFold(init, filterMapTryFold(this.f, fold, fromOutputRFn), fromOutputRFn, fromResidualRFn)

public fun <Item, B, I : Iterator<I, Item>, Acc> (FilterMap<I, (Item) -> B?>).fold(init: Acc, fold: (Acc, B) -> Acc): Acc = this.iter.fold(init, filterMapFold(this.f, fold))

public class FilterMapIteratorAdapter<Item, B, I : Iterator<I, Item>>(
    public val value: FilterMap<I, (Item) -> B?>,
) : Iterator<FilterMapIteratorAdapter<Item, B, I>, B> {
    public override fun next(): B? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, B, I : Iterator<I, Item>> (FilterMap<I, (Item) -> B?>).asIterator(): FilterMapIteratorAdapter<Item, B, I> = FilterMapIteratorAdapter<Item, B, I>(this)

public fun <Item, B, I : DoubleEndedIterator<I, Item>> (FilterMap<I, (Item) -> B?>).nextBack(): B? {
    fun <T, B> find(f: (T) -> B?): (Unit, T) -> ControlFlow<B, Unit> =
        { _, x ->
            when (val matchVal = f(x)) {
                null -> ControlFlow.Continue(Unit)
                else -> {
                    val x1 = matchVal
                    ControlFlow.Break(x1)
                }
            }
        }
    return this.iter.tryRfold(Unit, find(this.f), { wArg0: Unit -> ControlFlow.fromOutput<B, Unit>(wArg0) }, { wArg0: ControlFlow<B, Nothing> -> ControlFlow.fromResidual<B, Unit>(wArg0) }).breakValue()
}

public fun <Item, Residual, B, I : DoubleEndedIterator<I, Item>, Acc, R> (FilterMap<I, (Item) -> B?>).tryRfold(init: Acc, fold: (Acc, B) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, Acc, Residual> = this.iter.tryRfold(init, filterMapTryFold(this.f, fold, fromOutputRFn), fromOutputRFn, fromResidualRFn)

public fun <Item, B, I : DoubleEndedIterator<I, Item>, Acc> (FilterMap<I, (Item) -> B?>).rfold(init: Acc, fold: (Acc, B) -> Acc): Acc = this.iter.rfold(init, filterMapFold(this.f, fold))

public class FilterMapDoubleEndedIteratorAdapter<Item, B, I : DoubleEndedIterator<I, Item>>(
    public val value: FilterMap<I, (Item) -> B?>,
) : DoubleEndedIterator<FilterMapDoubleEndedIteratorAdapter<Item, B, I>, B> {
    public override fun next(): B? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): B? = this.value.nextBack()
}

public fun <Item, B, I : DoubleEndedIterator<I, Item>> (FilterMap<I, (Item) -> B?>).asDoubleEndedIterator(): FilterMapDoubleEndedIteratorAdapter<Item, B, I> = FilterMapDoubleEndedIteratorAdapter<Item, B, I>(this)

public class FilterMapTrustedFusedAdapter<I : TrustedFused, F>(
    public val value: FilterMap<I, F>,
) : TrustedFused

public fun <I : TrustedFused, F> FilterMap<I, F>.asTrustedFused(): TrustedFused = FilterMapTrustedFusedAdapter<I, F>(this)

public fun <Source, I, F> FilterMap<I, F>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}
