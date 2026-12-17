// port-lint: source iter/adapters/copied.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.copied

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.array.iter.IntoIter
import io.github.kotlinmania.rustlang.core.array.iterNextChunk
import io.github.kotlinmania.rustlang.core.array.specNextChunk
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.adapters.zip.tryGetUnchecked
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.copied
import io.github.kotlinmania.rustlang.core.marker.Copy
import io.github.kotlinmania.rustlang.core.mem.AddressableArrayLocal
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.alignUpBytes
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.constptr.len
import io.github.kotlinmania.rustlang.core.ptr.copyNonoverlapping
import io.github.kotlinmania.rustlang.core.ptr.mutptr.len
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * An iterator that copies the elements of an underlying iterator.
 *
 * This `class` is created by the [copied] method on [Iterator]. See its
 * documentation for more.
 *
 * [copied]: Iterator.copied
 * [Iterator]: trait.Iterator.html
 */
public open class Copied<I>(
    public var it: I,
) {
    public open fun clone(): Copied<I> = Copied(it)

    public open fun intoInner(): I = this.it

    public companion object {
        public fun <I> typeLayout(typeLayoutI: TypeLayout<I>): TypeLayout<Copied<I>> =
            object : TypeLayout<Copied<I>> {
                override val alignBytes: Long = listOf(1L, typeLayoutI.alignBytes).max()
                override val sizeBytes: Long = alignUpBytes(typeLayoutI.sizeBytes, alignBytes)
                override fun readNative(addr: Long): Copied<I> =
                    Copied(
                        (typeLayoutI).readNative(addr),
                    )
                override fun writeNative(addr: Long, value: Copied<I>) {
                    (typeLayoutI).writeNative(addr, value.it)
                }
                override fun readBytes(buf: ByteArray, offset: Int): Copied<I> =
                    Copied(
                        (typeLayoutI).readBytes(buf, offset),
                    )
                override fun writeBytes(buf: ByteArray, offset: Int, value: Copied<I>) {
                    (typeLayoutI).writeBytes(buf, offset, value.it)
                }
            }

        public fun <I> new(it: I): Copied<I> = Copied(it = it)
    }
}

internal fun <T : Copy, Acc> copyFold(f: (Acc, T) -> Acc): (Acc, T) -> Acc = { acc, elt -> f(acc, elt) }

internal fun <T : Copy, Acc, R> copyTryFold(f: (Acc, T) -> R): (Acc, T) -> R = { acc, elt -> f(acc, elt) }

public fun <I, T> Copied<I>.next(): T? where I : Iterator<I, T>, T : Copy = this.it.next()

public fun <I, T> Copied<I>.nextChunk(n: Usize = Usize.ZERO, specNextChunkIFn: (I) -> Result<List<T>, IntoIter<T>>): Result<List<T>, IntoIter<T>> where I : Iterator<I, T>, T : Copy = this.it.specNextChunk()

public fun <I, T> Copied<I>.sizeHint(): Pair<Usize, Usize?> where I : Iterator<I, T>, T : Copy = this.it.sizeHint()

public fun <Residual, I, T, B, R> Copied<I>.tryFold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where I : Iterator<I, T>, T : Copy, R : Try<R, B, Residual> = this.it.tryFold(init, copyTryFold(f), fromOutputRFn, fromResidualRFn)

public fun <I, T, Acc> Copied<I>.fold(init: Acc, f: (Acc, T) -> Acc): Acc where I : Iterator<I, T>, T : Copy = this.it.fold(init, copyFold(f))

public fun <I, T> Copied<I>.nth(n: Usize): T? where I : Iterator<I, T>, T : Copy = this.it.nth(n)

public fun <I, T> Copied<I>.last(): T? where I : Iterator<I, T>, T : Copy = this.it.last()

public fun <I, T> Copied<I>.count(): Usize where I : Iterator<I, T>, T : Copy = this.it.count()

public fun <I, T> Copied<I>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : Iterator<I, T>, T : Copy = this.it.advanceBy(n)

public fun <I, T> Copied<I>.iteratorGetUnchecked(idx: Usize): T where I : Iterator<I, T>, T : Copy {
    // SAFETY: the caller must uphold the contract for
    // `Iterator.__iterator_get_unchecked`.
    return tryGetUnchecked(this.it, idx)
}

public class CopiedIteratorAdapter<I, T>(
    public val value: Copied<I>,
) : Iterator<CopiedIteratorAdapter<I, T>, T> where I : Iterator<I, T>, T : Copy {
    public override fun next(): T? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <I, T> Copied<I>.asIterator(): CopiedIteratorAdapter<I, T> where I : Iterator<I, T>, T : Copy = CopiedIteratorAdapter<I, T>(this)

public fun <I, T> Copied<I>.nextBack(): T? where I : DoubleEndedIterator<I, T>, T : Copy = this.it.nextBack()

public fun <Residual, I, T, B, R> Copied<I>.tryRfold(init: B, f: (B, T) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, T>, T : Copy, R : Try<R, B, Residual> = this.it.tryRfold(init, copyTryFold(f), fromOutputRFn, fromResidualRFn)

public fun <I, T, Acc> Copied<I>.rfold(init: Acc, f: (Acc, T) -> Acc): Acc where I : DoubleEndedIterator<I, T>, T : Copy = this.it.rfold(init, copyFold(f))

public fun <I, T> Copied<I>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where I : DoubleEndedIterator<I, T>, T : Copy = this.it.advanceBackBy(n)

public class CopiedDoubleEndedIteratorAdapter<I, T>(
    public val value: Copied<I>,
) : DoubleEndedIterator<CopiedDoubleEndedIteratorAdapter<I, T>, T> where I : DoubleEndedIterator<I, T>, T : Copy {
    public override fun next(): T? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): T? = this.value.nextBack()
}

public fun <I, T> Copied<I>.asDoubleEndedIterator(): CopiedDoubleEndedIteratorAdapter<I, T> where I : DoubleEndedIterator<I, T>, T : Copy = CopiedDoubleEndedIteratorAdapter<I, T>(this)

public fun <I, T> Copied<I>.len(): Usize where I : ExactSizeIterator<I, T>, T : Copy = this.it.len()

public fun <I, T> Copied<I>.isEmpty(): Boolean where I : ExactSizeIterator<I, T>, T : Copy = this.it.isEmpty()

public interface SpecNextChunk<T, SelfType : SpecNextChunk<T, SelfType>> : Iterator<SelfType, T> where T : Copy {
    public fun specNextChunk(): Result<List<T>, IntoIter<T>>
}

public fun <I, T> I.specNextChunk(n: Usize = Usize.ZERO): Result<List<T>, IntoIter<T>> where I : Iterator<I, T>, T : Copy = iterNextChunk(this.copied().asIterator(), n)

public fun <T> ArrayDeque<T>.specNextChunk(n: Usize = Usize.ZERO, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<List<T>, IntoIter<T>> where T : Copy {
    val nCount = n.toIndex()
    val localStorageL213C8 = AddressableArrayLocal.fromList(MutableList(nCount) { MaybeUninit.uninit(typeLayoutT) }, UnresolvedTypeLayout<MaybeUninit<T>>())
    val rawArray by localStorageL213C8
    val lenCount = this.size
    val len = lenCount.toUsize()
    if (((typeLayoutT).sizeBytes == 0L)) {
        if (len < n) {
            repeat(minOf(lenCount, this.size)) { this.removeFirst() }
            // SAFETY: ZSTs can be conjured ex nihilo; only the amount has to be correct
            return Result.Err<List<T>, IntoIter<T>>(IntoIter.newUnchecked(rawArray.toMutableList(), Range(start = Usize.ZERO, end = len), n))
        }
        repeat(minOf(nCount, this.size)) { this.removeFirst() }
        // SAFETY: ditto
        return Result.Ok<List<T>, IntoIter<T>>(MaybeUninit.arrayAssumeInit(rawArray.toMutableList(), nCount))
    }
    if (len < n) {
        // SAFETY: `len` indicates that this many elements are available and we just checked that
        // it fits into the array.
        run {
            copyNonoverlapping<T>(this.toList().asPtr(), (localStorageL213C8.elementMutPtr(0)).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, len)
            repeat(minOf(lenCount, this.size)) { this.removeFirst() }
            return Result.Err<List<T>, IntoIter<T>>(IntoIter.newUnchecked(rawArray.toMutableList(), Range(start = Usize.ZERO, end = len), n))
        }
    }
    // SAFETY: `len` is larger than the array size. Copy a fixed amount here to fully initialize
    // the array.
    return run {
        copyNonoverlapping<T>(this.toList().asPtr(), (localStorageL213C8.elementMutPtr(0)).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, n)
        repeat(minOf(nCount, this.size)) { this.removeFirst() }
        Result.Ok<List<T>, IntoIter<T>>(MaybeUninit.arrayAssumeInit(rawArray.toMutableList(), nCount))
    }
}

/**
 * Creates a `Copied` iterator from the default value of `I`
 * ```kotlin
 * val iter: Copied<ArrayDeque<UByte>> = Default.default()
 * check(iter.len() == 0)
 * ```
 */
public fun <I : Default<I>> defaultCopiedI(defaultIFn: () -> I): Copied<I> = Copied.new(defaultIFn())

public fun <Source, I> Copied<I>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.it.asInner()
}
