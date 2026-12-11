// port-lint: source iter/adapters/map_windows.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.mapwindows

import io.github.kotlinmania.rustlang.core.array.iterNextChunk
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.manuallydrop.ManuallyDrop
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.transpose
import io.github.kotlinmania.rustlang.core.mem.rustDerefPtr
import io.github.kotlinmania.rustlang.core.num.checkedMul
import io.github.kotlinmania.rustlang.core.num.saturatingSub
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.constptr.add
import io.github.kotlinmania.rustlang.core.ptr.constptr.cast
import io.github.kotlinmania.rustlang.core.ptr.constptr.castInit
import io.github.kotlinmania.rustlang.core.ptr.constptr.castSlice
import io.github.kotlinmania.rustlang.core.ptr.copyNonoverlapping
import io.github.kotlinmania.rustlang.core.ptr.dropInPlace
import io.github.kotlinmania.rustlang.core.ptr.mutptr.add
import io.github.kotlinmania.rustlang.core.ptr.mutptr.cast
import io.github.kotlinmania.rustlang.core.ptr.mutptr.castInit
import io.github.kotlinmania.rustlang.core.ptr.mutptr.castSlice
import io.github.kotlinmania.rustlang.core.ptr.mutptr.write
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asMutPtr
import io.github.kotlinmania.rustlang.core.slice.asPtr

/**
 * An iterator over the mapped windows of another iterator.
 *
 * This `class` is created by the [Iterator.mapWindows]. See its
 * documentation for more information.
 */
public open class MapWindows<I : Iterator<I, Item>, F, Item> internal constructor(
    public var f: F,
    innerCtorArg: MapWindowsInner<I, Item>,
) {
    public var inner: MapWindowsInner<I, Item> = innerCtorArg
        internal set

    public val n: Int = 0

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "MapWindows").field("iter", this.inner.iter).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public operator fun <I : Iterator<I, Item>, F, Item> invoke(
            f: F,
            inner: MapWindowsInner<I, Item>,
        ): MapWindows<I, F, Item> =
            MapWindows<I, F, Item>(
                f = f,
                innerCtorArg = inner,
            )

        public fun <Item, I : Iterator<I, Item>, F> new(iter: I, f: F, n: Int = 0, typeLayoutI: TypeLayout<I> = UnresolvedTypeLayout()): MapWindows<I, F, Item> {
            check(n != 0) { "array in `Iterator::map_windows` must contain more than 0 elements" }
            // Only ZST arrays' length can be so large.
            if (((UnresolvedTypeLayout<Item>()).sizeBytes == 0L)) {
                check(n.checkedMul(2) != null) { "array size of `Iterator::map_windows` is too large" }
            }
            return MapWindows(inner = MapWindowsInner.new(iter, n), f = f)
        }
    }
}

public open class MapWindowsInner<I : Iterator<I, Item>, Item> internal constructor(
    public var iter: I,
    bufferCtorArg: Buffer<Item>?,
) {
    // Since iterators are assumed lazy, i.e. it only yields an item when
    // `Iterator.next()` is called, and `MapWindows` is not an exception.
    //
    // Before the first iteration, we keep the buffer `None`. When the user
    // first call `next` or other methods that makes the iterator advance,
    // we collect the first `N` items yielded from the inner iterator and
    // put it into the buffer.
    //
    // When the inner iterator has returned a `None`, we take
    // away this `buffer` and leave it `None` to reclaim its resources.
    //
    // Note: should we shrink the size of `buffer` using niche optimization?
    public var buffer: Buffer<Item>? = bufferCtorArg
        internal set

    public val n: Int = 0

    public open fun nextWindow(): List<Item>? {
        when (val matchVal = this.buffer) {
            // It is the first time to advance. We collect
            // the first `N` items from `self.iter` to initialize `self.buffer`.
            null -> this.buffer = Buffer.tryFromIter(this.iter, n)
            else -> {
                var buffer = matchVal
                when (val matchVal1 = this.iter.next()) {
                    null -> {
                        this.buffer.also { this.buffer = null }
                    }
                    // Advance the iterator. We first call `next` before changing our buffer
                    // at all. This means that if `next` panics, our invariant is upheld and
                    // our `Drop` impl drops the correct elements.
                    else -> {
                        val item = matchVal1
                        buffer.push(item)
                    }
                }
            }
        }
        return this.buffer?.let({ it.asArrayRef() })
    }

    public open fun sizeHint(): Pair<Int, Int?> {
        val (lo, hi) = this.iter.sizeHint()
        return if (this.buffer != null) {
            // If the first `N` items are already yielded by the inner iterator,
            // the size hint is then equal to the that of the inner iterator's.
            Pair(lo, hi)
        } else {
            // If the first `N` items are not yet yielded by the inner iterator,
            // the first `N` elements should be counted as one window, so both bounds
            // should subtract `N - 1`.
            Pair(lo.saturatingSub(n - 1), hi?.let({ hi1 -> hi1.saturatingSub(n - 1) }))
        }
    }

    public companion object {
        public operator fun <I : Iterator<I, Item>, Item> invoke(
            iter: I,
            buffer: Buffer<Item>?,
        ): MapWindowsInner<I, Item> =
            MapWindowsInner<I, Item>(
                iter = iter,
                bufferCtorArg = buffer,
            )

        public fun <Item, I : Iterator<I, Item>> new(iter: I, n: Int = 0): MapWindowsInner<I, Item> = MapWindowsInner(iter = iter, buffer = null)
    }
}

/**
 * `Buffer<T, N>` is semantically `[MaybeUninit<T>; 2 * N]`. This helps
 * reduce moves while iterating. However, due
 * to limitations of const generics, we use this different type. Note that
 * it has the same underlying memory layout.
 *
 * # Safety invariant
 *
 * `self.buffer[self.start .. self.start + N]` must be initialized,
 * with all other elements being uninitialized. This also
 * implies that `self.start <= N`.
 */
public open class Buffer<T>(
    public var buffer: MutableList<MutableList<MaybeUninit<T>>>,
    public var start: Int,
) : Drop,
    AutoCloseable {
    public val n: Int = 0

    override fun close() {
        this.drop()
    }

    public open fun bufferPtr(): ConstPtr = this.buffer.asPtr().cast()

    public open fun bufferMutPtr(): MutPtr = this.buffer.asMutPtr().cast()

    public open fun asArrayRef(): List<T> {
        if (false) {
            check(this.start + n <= 2 * n)
        }
        // SAFETY: our invariant guarantees these elements are initialized.
        return rustDerefPtr<List<T>>(this.bufferPtr().add(this.start, UnresolvedTypeLayout<MaybeUninit<T>>()).cast())
    }

    public open fun asUninitArrayMut(): MaybeUninit<List<T>> {
        if (false) {
            check(this.start + n <= 2 * n)
        }
        // SAFETY: our invariant guarantees these elements are in bounds.
        return rustDerefPtr<MaybeUninit<List<T>>>(this.bufferMutPtr().add(this.start, UnresolvedTypeLayout<MaybeUninit<T>>()).cast())
    }

    /**
     * Pushes a new item `next` to the back, and pops the front-most one.
     *
     * All the elements will be shifted to the front end when pushing reaches
     * the back end.
     */
    public open fun push(next: T) {
        val bufferMutPtr = this.bufferMutPtr()
        if (false) {
            check(this.start + n <= 2 * n)
        }
        val toDrop2 =
            if (this.start == n) {
                // We have reached the end of our buffer and have to copy
                // everything to the start. Example layout for N = 3.
                //
                // 0   1   2   3   4   5            0   1   2   3   4   5
                // ┌───┬───┬───┬───┬───┬───┐        ┌───┬───┬───┬───┬───┬───┐
                // │ - │ - │ - │ a │ b │ c │   ->   │ b │ c │ n │ - │ - │ - │
                // └───┴───┴───┴───┴───┴───┘        └───┴───┴───┴───┴───┴───┘
                // ↑                    ↑
                // start                start
                // SAFETY: the two pointers are valid for reads/writes of N -1
                // elements because our array's size is semantically 2 * N. The
                // regions also don't overlap for the same reason.
                //
                // We leave the old elements in place. As soon as `start` is set
                // to 0, we treat them as uninitialized and treat their copies
                // as initialized.
                val toDrop =
                    run {
                        copyNonoverlapping<MaybeUninit<T>>((bufferMutPtr.add(this.start + 1, UnresolvedTypeLayout<MaybeUninit<T>>())).asConstPtr(), bufferMutPtr, n - 1, typeLayoutT = UnresolvedTypeLayout<MaybeUninit<T>>())
                        rustDerefPtr<MaybeUninit<T>>(bufferMutPtr.add(n - 1, UnresolvedTypeLayout<MaybeUninit<T>>())).write(next)
                        bufferMutPtr.add(this.start, UnresolvedTypeLayout<MaybeUninit<T>>())
                    }
                this.start = 0
                toDrop
            } else {
                // SAFETY: `self.start` is < N as guaranteed by the invariant
                // plus the check above. Even if the drop at the end panics,
                // the invariant is upheld.
                //
                // Example layout for N = 3:
                //
                // 0   1   2   3   4   5            0   1   2   3   4   5
                // ┌───┬───┬───┬───┬───┬───┐        ┌───┬───┬───┬───┬───┬───┐
                // │ - │ a │ b │ c │ - │ - │   ->   │ - │ - │ b │ c │ n │ - │
                // └───┴───┴───┴───┴───┴───┘        └───┴───┴───┴───┴───┴───┘
                // ↑                                    ↑
                // start                                start
                //
                val toDrop1 =
                    run {
                        rustDerefPtr<MaybeUninit<T>>(bufferMutPtr.add(this.start + n, UnresolvedTypeLayout<MaybeUninit<T>>())).write(next)
                        bufferMutPtr.add(this.start, UnresolvedTypeLayout<MaybeUninit<T>>())
                    }
                this.start += 1
                toDrop1
            }
        // SAFETY: the index is valid and this is element `a` in the
        // diagram above and has not been dropped yet.
        dropInPlace<T>(toDrop2.castInit())
    }

    public override fun drop() {
        // SAFETY: our invariant guarantees that N elements starting from
        // `self.start` are initialized. We drop them here.
        run {
            val initializedPart: MutPtr =
                this
                    .bufferMutPtr()
                    .add(this.start, UnresolvedTypeLayout<MaybeUninit<T>>())
                    .cast()
                    .castSlice(n)
            dropInPlace<List<T>>(initializedPart)
        }
    }

    public companion object {
        public fun <T, ImplI : Iterator<ImplI, T>> tryFromIter(iter: ImplI, n: Int = 0): Buffer<T>? {
            val firstHalf = (iterNextChunk(iter, n).ok() ?: return null)
            val buffer = mutableListOf(MaybeUninit.new(firstHalf, UnresolvedTypeLayout()).transpose().toMutableList(), MutableList(n) { MaybeUninit.uninit(UnresolvedTypeLayout<T>()) })
            return Buffer(buffer = buffer, start = 0)
        }
    }
}

public fun <T : Clone<T>> Buffer<T>.clone(n: Int = 0): Buffer<T> {
    // Use `ManuallyDrop` until buffer is fully written to avoid dropping uninitialized elements on panic.
    // (See `Buffer` rustdoc for safety invariant)
    val buffer = ManuallyDrop.new(Buffer(buffer = mutableListOf(MutableList(n) { MaybeUninit.uninit(UnresolvedTypeLayout<T>()) }, MutableList(n) { MaybeUninit.uninit(UnresolvedTypeLayout<T>()) }), start = this.start))
    // `clone()` could panic; `ManuallyDrop` guards against that.
    buffer.deref().asUninitArrayMut().write(this.asArrayRef().clone())
    // We initialized the buffer above, so we are good now
    return ManuallyDrop.intoInner(buffer)
}

public fun <Item, I> MapWindowsInner<I, Item>.clone(n: Int = 0): MapWindowsInner<I, Item> where I : Iterator<I, Item>, I : Clone<I>, Item : Clone<Item> = MapWindowsInner(iter = this.iter.clone(), buffer = this.buffer)

public fun <Item, I, R> (MapWindows<I, (List<Item>) -> R, Item>).next(n: Int = 0): R? where I : Iterator<I, Item> {
    val window = (this.inner.nextWindow() ?: return null)
    val out = (this.f)(window)
    return out
}

public fun <Item, I, R> (MapWindows<I, (List<Item>) -> R, Item>).sizeHint(n: Int = 0): Pair<Int, Int?> where I : Iterator<I, Item> = this.inner.sizeHint()

public fun <Item, I, F> MapWindows<I, F, Item>.clone(n: Int = 0): MapWindows<I, F, Item> where I : Iterator<I, Item>, I : Clone<I>, F : Clone<F>, Item : Clone<Item> = MapWindows(f = this.f.clone(), inner = this.inner.clone())
