// port-lint: source array/iter.rs
package io.github.kotlinmania.rustlang.core.array.iter

import io.github.kotlinmania.rustlang.core.array.iter.iterinner.PolymorphicIter
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.advanceBackBy
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.advanceBy
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.asMutSlice
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.asSlice
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.empty
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.fmt
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.fold
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.newUnchecked
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.next
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.nextBack
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.rfold
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.sizeHint
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.tryFold
import io.github.kotlinmania.rustlang.core.array.iter.iterinner.tryRfold
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.default.default
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.fmt.fmt
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.FusedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.manuallydrop.ManuallyDrop
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.needsDrop
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ops.indexrange.IndexRange
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.ptr.constptr.len
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.ptr.read
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

// Defines the `IntoIter` owned iterator for arrays.

public typealias InnerSized<T> = PolymorphicIter<MutableList<MaybeUninit<T>>>

public typealias InnerUnsized<T> = PolymorphicIter<MutableList<MaybeUninit<T>>>

/**
 * A by-value [array] iterator.
 */
public open class IntoIter<T> internal constructor(
    innerCtorArg: ManuallyDrop<InnerSized<T>>,
) : Default<IntoIter<T>>,
    Iterator<IntoIter<T>, T>,
    DoubleEndedIterator<IntoIter<T>, T>,
    Drop,
    ExactSizeIterator<IntoIter<T>, T>,
    FusedIterator,
    TrustedLen,
    Iterable<T>,
    AutoCloseable {
    public var inner: ManuallyDrop<InnerSized<T>> = innerCtorArg
        internal set

    public val n: Int = 0

    override fun iterator(): kotlin.collections.Iterator<T> =
        object : AbstractIterator<T>() {
            override fun computeNext() {
                when (val v = this@IntoIter.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    public open fun clone(): IntoIter<T> = IntoIter(inner)

    override fun close() {
        this.drop()
    }

    public open fun unsize(): InnerUnsized<T> = this.inner.deref()

    public open fun unsizeMut(): InnerUnsized<T> = this.inner.derefMut()

    /**
     * Returns an immutable slice of all elements that have not been yielded
     * yet.
     */
    public open fun asSlice(): List<T> = this.unsize().asSlice()

    /**
     * Returns a mutable slice of all elements that have not been yielded yet.
     */
    public open fun asMutSlice(): MutableList<T> = this.unsizeMut().asMutSlice()

    public override fun default(): IntoIter<T> = Companion.default<T>()

    public override fun next(): T? = this.unsizeMut().next()

    public override fun sizeHint(): Pair<Int, Int?> = this.unsize().sizeHint()

    public override fun <Acc> fold(init: Acc, f: (Acc, T) -> Acc): Acc = this.unsizeMut().fold(init, f)

    public override fun <Residual, B, R> tryFold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> = this.unsizeMut().tryFold(init, f, fromOutputRFn, fromResidualRFn)

    public override fun count(): Int = this.len()

    public override fun last(): T? = this.nextBack()

    public override fun advanceBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> = this.unsizeMut().advanceBy(n)

    public override fun iteratorGetUnchecked(idx: Int): T {
        // SAFETY: The caller must provide an idx that is in bound of the remainder.
        val elemRef = this.asMutSlice()[idx]
        // SAFETY: We only implement `TrustedRandomAccessNoCoerce` for types
        // which are actually `Copy`, so cannot have multiple-drop issues.
        return read<T>(NonNull.from(elemRef).asPtr().asConstPtr())
    }

    public override fun nextBack(): T? = this.unsizeMut().nextBack()

    public override fun <Acc> rfold(init: Acc, f: (Acc, T) -> Acc): Acc = this.unsizeMut().rfold(init, f)

    public override fun <Residual, B, R> tryRfold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> = this.unsizeMut().tryRfold(init, f, fromOutputRFn, fromResidualRFn)

    public override fun advanceBackBy(n: Int): Result<Unit, NonZero<Int, NonZeroUsizeInner>> = this.unsizeMut().advanceBackBy(n)

    // Even though all the Drop logic could be completely handled by
    // PolymorphicIter, this impl still serves two purposes:
    // - Drop has been part of the public API, so we can't remove it
    // - the partialDrop function doesn't always get fully optimized away
    // for !Drop types and ends up as dead code in the final binary.
    // Branching on needsDrop higher in the call-tree allows it to be
    // removed by earlier optimization passes.
    public override fun drop() {
        if (needsDrop<T>()) {
            // SAFETY: This is the only place where we drop this field.
            ManuallyDrop.drop(this.inner)
        }
    }

    public override fun len(): Int = this.inner.deref().len()

    public override fun isEmpty(): Boolean = this.inner.deref().len() == 0

    // The iterator indeed reports the correct length. The number of "alive"
    // elements (that will still be yielded) is the length of the range `alive`.
    // This range is decremented in length in either `next` or `nextBack`. It is
    // always decremented by 1 in those methods, but only if `Some(_)` is returned.

    public open fun fmt(f: StringBuilder): Result<Unit, Error> = this.unsize().fmt(f)

    public companion object {
        public operator fun <T> invoke(
            inner: ManuallyDrop<InnerSized<T>>,
        ): IntoIter<T> =
            IntoIter<T>(
                innerCtorArg = inner,
            )

        /**
         * Creates a new iterator over the given `array`.
         */
        public fun <T> new(array: List<T>, n: Int = array.size): IntoIter<T> = array.intoIterFromTArrayn(n)

        /**
         * Creates an iterator over the elements in a partially-initialized buffer.
         *
         * If you have a fully-initialized array, then use [IntoIterator].
         * But this is useful for returning partial results from unchecked code.
         *
         * # Safety
         *
         * - The `buffer[initialized]` elements must all be initialized.
         * - The range must be canonical, with `initialized.start <= initialized.end`.
         * - The range must be in-bounds for the buffer, with `initialized.end <= N`.
         *   (Like how indexing `[0][100 .. 100]` fails despite the range being empty.)
         *
         * It's sound to have more elements initialized than mentioned, though that
         * will most likely result in them being leaked.
         *
         * # Examples
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
         * import io.github.kotlinmania.rustlang.core.result.Result
         * import io.github.kotlinmania.rustlang.std.array.IntoIter
         *
         * @feature(arrayIntoIterConstructors)
         * @feature(maybeUninitUninitArrayTranspose)
         * internal fun doctestEntry() {
         *     fun <T> nextChunk(it: Iterator<T>, n: Int = 0): Result<List<T>, IntoIter<T>> {
         *         val buffer = MutableList(n) { MaybeUninit.uninit(UnresolvedTypeLayout<Result<List<T>, IntoIter<T>>>()) }
         *         var i = 0
         *         while (i < n) {
         *             when (val matchVal = if (it.hasNext()) it.next() else null) {
         *                 null -> {
         *                     // SAFETY: We've initialized the first `i` items
         *                     run {
         *                         return Result.Err<List<T>, IntoIter<T>>(IntoIter.newUnchecked(buffer, 0 until i))
         *                     }
         *                 }
         *                 else -> {
         *                     val x = matchVal
         *                     buffer[i].write(x)
         *                     i += 1
         *                 }
         *             }
         *         }
         *         // SAFETY: We've initialized all N items
         *         return Result.Ok<List<T>, IntoIter<T>>(buffer.transpose().assumeInit())
         *     }
         *     val r = nextChunk((10 until 16)).unwrap()
         *     check(r == listOf(10, 11, 12, 13))
         *     val r1 = nextChunk((10 until 16)).unwrapErr()
         *     check(r1.collect<Vec>() == Vec.from(listOf(10, 11, 12, 13, 14, 15)))
         * }
         * ```
         */
        public fun <T> newUnchecked(buffer: MutableList<MaybeUninit<T>>, initialized: Range<Int>, n: Int = buffer.size): IntoIter<T> {
            // SAFETY: one of our safety conditions is that the range is canonical.
            val alive = IndexRange.newUnchecked(initialized.start, initialized.end)
            // SAFETY: one of our safety condition is that these items are initialized.
            val inner = PolymorphicIter.newUnchecked(alive, buffer, n)
            return IntoIter(inner = ManuallyDrop.new(inner))
        }

        /**
         * Creates an iterator over `T` which returns no elements.
         *
         * If you just need an empty iterator, then use
         * [`iter.empty`](iter.empty) instead.
         * And if you need an empty array, use `[]`.
         *
         * But this is useful when you need an `array.IntoIter<T, N>` *specifically*.
         *
         * # Examples
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.std.array.IntoIter
         *
         * @feature(arrayIntoIterConstructors)
         * internal fun doctestEntry() {
         *     val empty = IntoIter.empty()
         *     check(empty.len() == 0)
         *     check(empty.asSlice() == listOf())
         *     val empty1 = IntoIter.empty()
         *     check(empty1.len() == 0)
         * }
         * ```
         *
         * `[1, 2].intoIter()` and `[].intoIter()` have different types
         * ```kotlin
         * import io.github.kotlinmania.rustlang.std.array.IntoIter
         *
         * @feature(arrayIntoIterConstructors)
         * internal fun doctestEntry() {
         *     fun getBytes(b: Boolean): IntoIter<Byte> {
         *         return if (b) {
         *             listOf(1, 2, 3, 4).intoIter()
         *         } else {
         *             listOf().intoIter()
         *             // error[E0308]: mismatched types
         *         }
         *     }
         * }
         * ```
         *
         * But using this method you can get an empty iterator of appropriate size:
         * ```kotlin
         * import io.github.kotlinmania.rustlang.std.array.IntoIter
         *
         * @feature(arrayIntoIterConstructors)
         * internal fun doctestEntry() {
         *     fun getBytes(b: Boolean): IntoIter<Byte> {
         *         return if (b) {
         *             listOf(1, 2, 3, 4).intoIter()
         *         } else {
         *             IntoIter.empty()
         *         }
         *     }
         *     check(getBytes(true).collect<Vec>() == Vec.from(listOf(1, 2, 3, 4)))
         *     check(getBytes(false).collect<Vec>() == Vec.new())
         * }
         * ```
         */
        public fun <T> empty(
            n: Int = 0,
            typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
        ): IntoIter<T> {
            val inner = PolymorphicIter.empty<T>(n, typeLayoutT)
            return IntoIter(inner = ManuallyDrop.new(inner))
        }

        public val MAY_HAVE_SIDE_EFFECT: Boolean
            get() = false

        public fun <T> default(
            n: Int = 0,
            typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
        ): IntoIter<T> = IntoIter.empty<T>(n, typeLayoutT)
    }
}

// Note: the `@rustcSkipDuringMethodDispatch(array)` on `interface IntoIterator`
// hides this implementation from explicit `.intoIter()` calls on editions < 2021,
// so those calls will still resolve to the slice implementation, by reference.

/**
 * Creates a consuming iterator, that is, one that moves each value out of
 * the array (from start to end).
 *
 * The array cannot be used after calling this unless `T` implements
 * `Copy`, so the whole array is copied.
 *
 * Arrays have special behavior when calling `.intoIter()` prior to the
 * 2021 edition -- see the [array] Editions section for more information.
 *
 * [array]: prim@array
 */
public fun <T> List<T>.intoIterFromTArrayn(
    n: Int = this.size,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): IntoIter<T> {
    val count = minOf(n, this.size)
    val data: MutableList<MaybeUninit<T>> = MutableList(count) { idx -> MaybeUninit.new(this[idx], typeLayoutT) }
    val inner = PolymorphicIter.newUnchecked(IndexRange.zeroTo(count), data, count)
    return IntoIter(inner = ManuallyDrop.new(inner))
}

public interface NonDrop

// T: Copy as approximation for !Drop since getUnchecked does not advance self.alive
// and thus we can't implement drop-handling
