// port-lint: source array/drain.rs
package io.github.kotlinmania.rustlang.core.array.drain

import io.github.kotlinmania.rustlang.core.marker.PhantomData
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.conjureZst
import io.github.kotlinmania.rustlang.core.mem.linearMutSliceView
import io.github.kotlinmania.rustlang.core.mem.manuallydrop.ManuallyDrop
import io.github.kotlinmania.rustlang.core.mem.transmuteWithLayouts
import io.github.kotlinmania.rustlang.core.num.uncheckedSub
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.constptr.add
import io.github.kotlinmania.rustlang.core.ptr.constptr.cast
import io.github.kotlinmania.rustlang.core.ptr.constptr.offsetFromUnsigned
import io.github.kotlinmania.rustlang.core.ptr.constptr.read
import io.github.kotlinmania.rustlang.core.ptr.dropInPlace
import io.github.kotlinmania.rustlang.core.ptr.mutptr.add
import io.github.kotlinmania.rustlang.core.ptr.mutptr.cast
import io.github.kotlinmania.rustlang.core.ptr.mutptr.offsetFromUnsigned
import io.github.kotlinmania.rustlang.core.ptr.mutptr.read
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.ptr.withoutProvenanceMut
import io.github.kotlinmania.rustlang.core.slice.asPtr

/**
 * This function returns a function that lets you index the given array in const.
 * As implemented it can optimize better than iterators, and can be constified.
 * It acts like a sort of guard (owns the array) and iterator combined, which can be implemented
 * as it is a struct that implements const fn.
 * The only method you're really allowed to call is `next()`,
 * anything else is more or less UB, hence this function being unchecked.
 * Moved elements will not be dropped.
 * This will also not actually store the array.
 *
 * SAFETY: must only be called `N` times. Thou shalt not drop the array either.
 */
public fun <T, U> Drain.Companion.new(
    array: ManuallyDrop<List<T>>,
    f: (T) -> U,
    n: Int = 0,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): Drain<T, (T) -> U> {
    // dont drop the array, transfers "ownership" to Self
    val ptr: NonNull = NonNull.fromMut(array).cast()
    // SAFETY:
    // Adding `slice.len()` to the starting pointer gives a pointer
    // at the end of `slice`. `end` will never be dereferenced, only checked
    // for direct pointer equality with `ptr` to check if the drainer is done.
    return run {
        val endOrLen =
            if (((typeLayoutT).sizeBytes == 0L)) {
                withoutProvenanceMut(n)
            } else {
                ptr.asPtr().add(n, typeLayoutT)
            }
        Drain<T, (T) -> U>(ptr = ptr, endOrLen = endOrLen, f = f, l = PhantomData(), elemLayout = typeLayoutT)
    }
}

/**
 * See [Drain.new]; this is our fake iterator.
 */
public open class Drain<T, F> internal constructor(
    // Note(const-Note): This is a slice.IterMut<l>, replace when possible.
    /**
     * The pointer to the next element to return, or the past-the-end location
     * if the drainer is empty.
     *
     * This address will be used for all ZST elements, never changed.
     * As we "own" this array, we dont need to store any scope.
     */
    public var ptr: NonNull,
    /**
     * For non-ZSTs, the non-null pointer to the past-the-end element.
     * For ZSTs, this is the number of unprocessed items.
     */
    public var endOrLen: MutPtr,
    public var f: F,
    lCtorArg: PhantomData<MutableList<T>>,
    public val elemLayout: TypeLayout<T> = NativeHandleTypeLayout(),
) : Drop,
    AutoCloseable {
    public var l: PhantomData<MutableList<T>> = lCtorArg
        internal set

    override fun close() {
        this.drop()
    }

    public override fun drop() {
        val slice =
            if ((this.elemLayout.sizeBytes == 0L)) {
                linearMutSliceView(
                    this.ptr.asPtr(),
                    transmuteWithLayouts<MutPtr, Int>(
                        this.endOrLen,
                        PrimitiveLayouts.mutPtrLayout(64L),
                        PrimitiveLayouts.USIZE32,
                    ),
                    this.elemLayout,
                )
            } else {
                // SAFETY: we cant read more than N elements
                linearMutSliceView(
                    this.ptr.asPtr(),
                    this.endOrLen.offsetFromUnsigned((this.ptr.asPtr()).asConstPtr(), this.elemLayout),
                    this.elemLayout,
                )
            }
        // SAFETY: By the type invariant, we're allowed to drop all these. (we own it, after all)
        dropInPlace<MutableList<T>>(NonNull.from(slice).asPtr())
    }

    public companion object {
        public operator fun <T, F> invoke(
            ptr: NonNull,
            endOrLen: MutPtr,
            f: F,
            l: PhantomData<MutableList<T>>,
            elemLayout: TypeLayout<T> = NativeHandleTypeLayout(),
        ): Drain<T, F> =
            Drain<T, F>(
                ptr = ptr,
                endOrLen = endOrLen,
                f = f,
                lCtorArg = l,
                elemLayout = elemLayout,
            )
    }
}

/**
 * This implementation is useless.
 */
public fun <T, U> (Drain<T, (T) -> U>).callOnce(args: Int): U = this.callMut(args, this.elemLayout)

// Note(const-Note): ideally this would be an unchecked fn `next()`, and to use it you would instead `| _ | unchecked ( drain.next() )`.
public fun <T, U> (Drain<T, (T) -> U>).callMut(
    tupleArg0: Int,
    typeLayoutT: TypeLayout<T> = this.elemLayout,
): U =
    if (((typeLayoutT).sizeBytes == 0L)) {
        val len = transmuteWithLayouts<MutPtr, Int>(this.endOrLen, PrimitiveLayouts.mutPtrLayout(64L), PrimitiveLayouts.USIZE32)
        // SAFETY:
        // The caller guarantees that this is never called more than N times
        // (see `Drain.new`), hence this cannot underflow.
        this.endOrLen = withoutProvenanceMut(len.uncheckedSub(1))
        // its UB to call this more than N times, so returning more ZSTs is valid.
        // SAFETY: its a ZST? we conjur.
        (this.f)(conjureZst<T>(typeLayoutT))
    } else {
        // increment before moving; if `f` panics, we drop the rest.
        val p = this.ptr
        // SAFETY: caller guarantees never called more than N times (see `Drain.new`)
        this.ptr = this.ptr.add(1, typeLayoutT)
        // SAFETY: we are allowed to move this.
        (this.f)(p.read(typeLayoutT))
    }
