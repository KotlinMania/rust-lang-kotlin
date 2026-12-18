// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.slice

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.intrinsics.kmCopy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonIsAscii
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemchr
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcmp
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemset
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.withStackFrame
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ptr.MutRef
import io.github.kotlinmania.rustlang.core.ptr.Ref
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

public fun <T> SliceRef<T>.firstRef(): Ref<T>? =
    if (len == Usize.ZERO) null else refAt(Usize.ZERO)

public fun <T> SliceMut<T>.firstMutRef(): MutRef<T>? =
    if (len == Usize.ZERO) null else mutRefAt(Usize.ZERO)

public fun <T> SliceRef<T>.lastRef(): Ref<T>? =
    if (len == Usize.ZERO) null else refAt(len - Usize.ONE)

public fun <T> SliceMut<T>.lastMutRef(): MutRef<T>? =
    if (len == Usize.ZERO) null else mutRefAt(len - Usize.ONE)

public fun <T> SliceRef<T>.getRef(index: Usize): Ref<T>? =
    if (index < len) refAt(index) else null

public fun <T> SliceMut<T>.getMutRef(index: Usize): MutRef<T>? =
    if (index < len) mutRefAt(index) else null

public fun <T> SliceRef<T>.splitFirst(): Pair<Ref<T>, SliceRef<T>>? =
    if (len == Usize.ZERO) null else Pair(refAt(Usize.ZERO), subslice(Usize.ONE, len))

public fun <T> SliceMut<T>.splitFirstMut(): Pair<MutRef<T>, SliceMut<T>>? =
    if (len == Usize.ZERO) null else Pair(mutRefAt(Usize.ZERO), subsliceMut(Usize.ONE, len))

public fun <T> SliceRef<T>.splitLast(): Pair<Ref<T>, SliceRef<T>>? =
    if (len == Usize.ZERO) null else Pair(refAt(len - Usize.ONE), subslice(Usize.ZERO, len - Usize.ONE))

public fun <T> SliceMut<T>.splitLastMut(): Pair<MutRef<T>, SliceMut<T>>? =
    if (len == Usize.ZERO) null else Pair(mutRefAt(len - Usize.ONE), subsliceMut(Usize.ZERO, len - Usize.ONE))

public fun <T> SliceRef<T>.splitAt(mid: Usize): Pair<SliceRef<T>, SliceRef<T>> {
    require(mid <= len) { "splitAt mid $mid out of bounds for length $len" }
    return Pair(subslice(Usize.ZERO, mid), subslice(mid, len))
}

public fun <T> SliceMut<T>.splitAtMut(mid: Usize): Pair<SliceMut<T>, SliceMut<T>> {
    require(mid <= len) { "splitAtMut mid $mid out of bounds for length $len" }
    return Pair(subsliceMut(Usize.ZERO, mid), subsliceMut(mid, len))
}

public fun <T> SliceMut<T>.swap(
    a: Usize,
    b: Usize,
) {
    if (a >= len) throw IndexOutOfBoundsException("swap index $a out of bounds for length $len")
    if (b >= len) throw IndexOutOfBoundsException("swap index $b out of bounds for length $len")
    if (a == b) return
    val stride = elementLayout.strideBytes
    val size = elementLayout.sizeBytes
    if (size == 0L) return
    val addrA = rawAddress + a.toLong() * stride
    val addrB = rawAddress + b.toLong() * stride
    withStackFrame { frame ->
        val tmp = frame.allocRaw(size, maxOf(1L, elementLayout.alignBytes))
        kmNeonMemcpy(tmp.rawAddress, addrA, size)
        kmNeonMemcpy(addrA, addrB, size)
        kmNeonMemcpy(addrB, tmp.rawAddress, size)
    }
}

public fun <T> SliceMut<T>.reverse() {
    if (len <= Usize.ONE) return
    var lo = Usize.ZERO
    var hi = len - Usize.ONE
    while (lo < hi) {
        swap(lo, hi)
        lo += Usize.ONE
        hi -= Usize.ONE
    }
}

public fun <T> SliceMut<T>.rotateLeft(mid: Usize) {
    require(mid <= len) { "rotateLeft mid $mid out of bounds for length $len" }
    if (mid == Usize.ZERO || mid == len) return
    subsliceMut(Usize.ZERO, mid).reverse()
    subsliceMut(mid, len).reverse()
    reverse()
}

public fun <T> SliceMut<T>.rotateRight(k: Usize) {
    require(k <= len) { "rotateRight k $k out of bounds for length $len" }
    if (k == Usize.ZERO || k == len) return
    rotateLeft(len - k)
}

public fun <T> SliceMut<T>.copyWithin(
    srcStart: Usize,
    srcEnd: Usize,
    dest: Usize,
) {
    require(srcStart <= srcEnd && srcEnd <= len) {
        "copyWithin src range $srcStart..<$srcEnd out of bounds for length $len"
    }
    val count = srcEnd - srcStart
    require(dest <= len - count) {
        "copyWithin dest $dest with count $count out of bounds for length $len"
    }
    val stride = elementLayout.strideBytes
    val bytes = count.toLong() * stride
    if (bytes > 0L && srcStart != dest) {
        kmCopy(
            rawAddress + dest.toLong() * stride,
            rawAddress + srcStart.toLong() * stride,
            bytes,
        )
    }
}

public fun <T> SliceMut<T>.fill(value: T) {
    if (len == Usize.ZERO) return
    if (value is UByte && elementLayout.sizeBytes == 1L && elementLayout.strideBytes == 1L) {
        kmNeonMemset(rawAddress, value, len.toLong())
        return
    }
    if (value is Byte && elementLayout.sizeBytes == 1L && elementLayout.strideBytes == 1L) {
        kmNeonMemset(rawAddress, value.toUByte(), len.toLong())
        return
    }
    val stride = elementLayout.strideBytes
    var i = 0L
    val n = len.toLong()
    while (i < n) {
        elementLayout.writeNative(rawAddress + i * stride, value)
        i += 1L
    }
}

public fun <T> SliceMut<T>.fillWith(f: () -> T) {
    val stride = elementLayout.strideBytes
    var i = 0L
    val n = len.toLong()
    while (i < n) {
        elementLayout.writeNative(rawAddress + i * stride, f())
        i += 1L
    }
}

public fun SliceRef<UByte>.startsWithBytes(needle: SliceRef<UByte>): Boolean {
    if (needle.len > len) return false
    return kmNeonMemcmp(rawAddress, needle.rawAddress, needle.len.toLong()) == 0
}

public fun SliceRef<UByte>.endsWithBytes(needle: SliceRef<UByte>): Boolean {
    if (needle.len > len) return false
    val offset = (len - needle.len).toLong()
    return kmNeonMemcmp(rawAddress + offset, needle.rawAddress, needle.len.toLong()) == 0
}

public fun SliceRef<UByte>.stripPrefixBytes(prefix: SliceRef<UByte>): SliceRef<UByte>? =
    if (startsWithBytes(prefix)) subslice(prefix.len, len) else null

public fun SliceRef<UByte>.stripSuffixBytes(suffix: SliceRef<UByte>): SliceRef<UByte>? =
    if (endsWithBytes(suffix)) subslice(Usize.ZERO, len - suffix.len) else null

public fun SliceRef<UByte>.findByte(needle: UByte): Usize? {
    if (len == Usize.ZERO) return null
    val pos = kmNeonMemchr(rawAddress, needle, len.toLong())
    return if (pos < 0L) null else pos.toUsize()
}

public fun SliceRef<UByte>.isAsciiBytes(): Boolean =
    kmNeonIsAscii(rawAddress, len.toLong())

public fun <T> SliceRef<T>.binarySearchBy(f: (T) -> Ordering): Result<Usize, Usize> {
    var size = len
    var left = Usize.ZERO
    var right = size
    while (left < right) {
        val mid = left + (size shr 1)
        when (f(this[mid])) {
            Ordering.Less -> left = mid + Usize.ONE
            Ordering.Greater -> right = mid
            Ordering.Equal -> return Result.Ok(mid)
        }
        size = right - left
    }
    return Result.Err(left)
}

public fun <T> SliceRef<T>.partitionPoint(pred: (T) -> Boolean): Usize =
    when (
        val res =
            binarySearchBy { x ->
                if (pred(x)) Ordering.Less else Ordering.Greater
            }
    ) {
        is Result.Ok -> res.value
        is Result.Err -> res.value
    }

/**
 * Reinterprets a contiguous linear-memory [SliceRef] of `T` into `(prefix, alignedMiddle, suffix)`
 * for target layout `U` using exact pointer alignment math.
 */
public fun <T, U> SliceRef<T>.alignTo(targetLayout: TypeLayout<U>): Triple<SliceRef<T>, SliceRef<U>, SliceRef<T>> {
    require(targetLayout !is UnresolvedTypeLayout<*>) { "alignTo requires a concrete target TypeLayout" }
    val tSize = elementLayout.strideBytes
    val uSize = targetLayout.strideBytes
    val uAlign = maxOf(1L, targetLayout.alignBytes)
    if (tSize == 0L || uSize == 0L || len == Usize.ZERO) {
        return Triple(this, SliceRef(rawAddress, Usize.ZERO, targetLayout), SliceRef(rawAddress + byteLength, Usize.ZERO, elementLayout))
    }
    val totalBytes = byteLength
    val rem = (rawAddress.toULong() % uAlign.toULong()).toLong()
    val byteOffset = if (rem == 0L) 0L else (uAlign - rem)
    if (byteOffset > totalBytes || (byteOffset % tSize) != 0L) {
        return Triple(this, SliceRef(rawAddress, Usize.ZERO, targetLayout), SliceRef(rawAddress + totalBytes, Usize.ZERO, elementLayout))
    }
    val prefixElems = (byteOffset.toULong() / tSize.toULong()).toUsize()
    val remainingBytes = totalBytes - byteOffset
    val middleElems = (remainingBytes.toULong() / uSize.toULong()).toUsize()
    val middleBytes = middleElems.toLong() * uSize
    val suffixBytes = remainingBytes - middleBytes
    if ((suffixBytes % tSize) != 0L) {
        return Triple(this, SliceRef(rawAddress, Usize.ZERO, targetLayout), SliceRef(rawAddress + totalBytes, Usize.ZERO, elementLayout))
    }
    val suffixElems = (suffixBytes.toULong() / tSize.toULong()).toUsize()
    val middleAddr = rawAddress + byteOffset
    val suffixAddr = middleAddr + middleBytes
    return Triple(
        SliceRef(rawAddress, prefixElems, elementLayout),
        SliceRef(middleAddr, middleElems, targetLayout),
        SliceRef(suffixAddr, suffixElems, elementLayout),
    )
}

/**
 * Reinterprets a contiguous mutable linear-memory [SliceMut] of `T` into `(prefix, alignedMiddle, suffix)`.
 */
public fun <T, U> SliceMut<T>.alignToMut(targetLayout: TypeLayout<U>): Triple<SliceMut<T>, SliceMut<U>, SliceMut<T>> {
    val (prefix, middle, suffix) = asSliceRef().alignTo(targetLayout)
    return Triple(
        SliceMut(prefix.rawAddress, prefix.len, elementLayout),
        SliceMut(middle.rawAddress, middle.len, targetLayout),
        SliceMut(suffix.rawAddress, suffix.len, elementLayout),
    )
}

/**
 * Computes the element index of [element] inside this slice via exact pointer subtraction.
 */
public fun <T> SliceRef<T>.elementOffset(element: Ref<T>): Usize? {
    val stride = elementLayout.strideBytes
    require(stride > 0L) { "elements are zero-sized" }
    val diff = element.rawAddress - rawAddress
    if (diff < 0L || (diff % stride) != 0L) return null
    val index = diff.toULong() / stride.toULong()
    return if (index < len.toULong()) index.toUsize() else null
}

/**
 * Computes the element index range of [subslice] within this slice via exact pointer subtraction.
 */
public fun <T> SliceRef<T>.subsliceRange(subslice: SliceRef<T>): Range<Usize>? {
    val stride = elementLayout.strideBytes
    require(stride > 0L) { "elements are zero-sized" }
    val diff = subslice.rawAddress - rawAddress
    if (diff < 0L || (diff % stride) != 0L) return null
    val start = (diff.toULong() / stride.toULong()).toUsize()
    if (start > len || subslice.len > len - start) return null
    return Range(start = start, end = start + subslice.len)
}
