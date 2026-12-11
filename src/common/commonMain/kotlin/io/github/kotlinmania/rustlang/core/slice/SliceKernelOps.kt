// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.slice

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

public fun <T> SliceRef<T>.firstRef(): Ref<T>? =
    if (len == 0) null else refAt(0)

public fun <T> SliceMut<T>.firstMutRef(): MutRef<T>? =
    if (len == 0) null else mutRefAt(0)

public fun <T> SliceRef<T>.lastRef(): Ref<T>? =
    if (len == 0) null else refAt(len - 1)

public fun <T> SliceMut<T>.lastMutRef(): MutRef<T>? =
    if (len == 0) null else mutRefAt(len - 1)

public fun <T> SliceRef<T>.getRef(index: Int): Ref<T>? =
    if (index in 0 until len) refAt(index) else null

public fun <T> SliceMut<T>.getMutRef(index: Int): MutRef<T>? =
    if (index in 0 until len) mutRefAt(index) else null

public fun <T> SliceRef<T>.splitFirst(): Pair<Ref<T>, SliceRef<T>>? =
    if (len == 0) null else Pair(refAt(0), subslice(1, len))

public fun <T> SliceMut<T>.splitFirstMut(): Pair<MutRef<T>, SliceMut<T>>? =
    if (len == 0) null else Pair(mutRefAt(0), subsliceMut(1, len))

public fun <T> SliceRef<T>.splitLast(): Pair<Ref<T>, SliceRef<T>>? =
    if (len == 0) null else Pair(refAt(len - 1), subslice(0, len - 1))

public fun <T> SliceMut<T>.splitLastMut(): Pair<MutRef<T>, SliceMut<T>>? =
    if (len == 0) null else Pair(mutRefAt(len - 1), subsliceMut(0, len - 1))

public fun <T> SliceRef<T>.splitAt(mid: Int): Pair<SliceRef<T>, SliceRef<T>> {
    require(mid in 0..len) { "splitAt mid $mid out of bounds for length $len" }
    return Pair(subslice(0, mid), subslice(mid, len))
}

public fun <T> SliceMut<T>.splitAtMut(mid: Int): Pair<SliceMut<T>, SliceMut<T>> {
    require(mid in 0..len) { "splitAtMut mid $mid out of bounds for length $len" }
    return Pair(subsliceMut(0, mid), subsliceMut(mid, len))
}

public fun <T> SliceMut<T>.swap(
    a: Int,
    b: Int,
) {
    if (a < 0 || a >= len) throw IndexOutOfBoundsException("swap index $a out of bounds for length $len")
    if (b < 0 || b >= len) throw IndexOutOfBoundsException("swap index $b out of bounds for length $len")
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
    var lo = 0
    var hi = len - 1
    while (lo < hi) {
        swap(lo, hi)
        lo += 1
        hi -= 1
    }
}

public fun <T> SliceMut<T>.rotateLeft(mid: Int) {
    require(mid in 0..len) { "rotateLeft mid $mid out of bounds for length $len" }
    if (mid == 0 || mid == len) return
    subsliceMut(0, mid).reverse()
    subsliceMut(mid, len).reverse()
    reverse()
}

public fun <T> SliceMut<T>.rotateRight(k: Int) {
    require(k in 0..len) { "rotateRight k $k out of bounds for length $len" }
    if (k == 0 || k == len) return
    rotateLeft(len - k)
}

public fun <T> SliceMut<T>.copyWithin(
    srcStart: Int,
    srcEnd: Int,
    dest: Int,
) {
    require(srcStart in 0..srcEnd && srcEnd <= len) {
        "copyWithin src range $srcStart..<$srcEnd out of bounds for length $len"
    }
    val count = srcEnd - srcStart
    require(dest >= 0 && dest <= len - count) {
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
    if (len == 0) return
    if (value is UByte && elementLayout.sizeBytes == 1L && elementLayout.strideBytes == 1L) {
        kmNeonMemset(rawAddress, value, len.toLong())
        return
    }
    if (value is Byte && elementLayout.sizeBytes == 1L && elementLayout.strideBytes == 1L) {
        kmNeonMemset(rawAddress, value.toUByte(), len.toLong())
        return
    }
    val stride = elementLayout.strideBytes
    for (i in 0 until len) {
        elementLayout.writeNative(rawAddress + i.toLong() * stride, value)
    }
}

public fun <T> SliceMut<T>.fillWith(f: () -> T) {
    val stride = elementLayout.strideBytes
    for (i in 0 until len) {
        elementLayout.writeNative(rawAddress + i.toLong() * stride, f())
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
    if (endsWithBytes(suffix)) subslice(0, len - suffix.len) else null

public fun SliceRef<UByte>.findByte(needle: UByte): Int? {
    if (len <= 0) return null
    val pos = kmNeonMemchr(rawAddress, needle, len.toLong())
    return if (pos < 0L) null else pos.toInt()
}

public fun SliceRef<UByte>.isAsciiBytes(): Boolean =
    kmNeonIsAscii(rawAddress, len.toLong())

public fun <T> SliceRef<T>.binarySearchBy(f: (T) -> Ordering): Result<Int, Int> {
    var size = len
    var left = 0
    var right = size
    while (left < right) {
        val mid = left + size / 2
        when (f(this[mid])) {
            Ordering.Less -> left = mid + 1
            Ordering.Greater -> right = mid
            Ordering.Equal -> return Result.Ok(mid)
        }
        size = right - left
    }
    return Result.Err(left)
}

public fun <T> SliceRef<T>.partitionPoint(pred: (T) -> Boolean): Int =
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
    if (tSize == 0L || uSize == 0L || len == 0) {
        return Triple(this, SliceRef(rawAddress, 0, targetLayout), SliceRef(rawAddress + byteLength, 0, elementLayout))
    }
    val totalBytes = byteLength
    val rem = (rawAddress.toULong() % uAlign.toULong()).toLong()
    val byteOffset = if (rem == 0L) 0L else (uAlign - rem)
    if (byteOffset > totalBytes || (byteOffset % tSize) != 0L) {
        return Triple(this, SliceRef(rawAddress, 0, targetLayout), SliceRef(rawAddress + totalBytes, 0, elementLayout))
    }
    val prefixElems = (byteOffset / tSize).toInt()
    val remainingBytes = totalBytes - byteOffset
    val middleElems = (remainingBytes / uSize).toInt()
    val middleBytes = middleElems.toLong() * uSize
    val suffixBytes = remainingBytes - middleBytes
    if ((suffixBytes % tSize) != 0L) {
        return Triple(this, SliceRef(rawAddress, 0, targetLayout), SliceRef(rawAddress + totalBytes, 0, elementLayout))
    }
    val suffixElems = (suffixBytes / tSize).toInt()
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
public fun <T> SliceRef<T>.elementOffset(element: Ref<T>): Int? {
    val stride = elementLayout.strideBytes
    require(stride > 0L) { "elements are zero-sized" }
    val diff = element.rawAddress - rawAddress
    if (diff < 0L || (diff % stride) != 0L) return null
    val index = diff / stride
    return if (index < len.toLong()) index.toInt() else null
}

/**
 * Computes the element index range of [subslice] within this slice via exact pointer subtraction.
 */
public fun <T> SliceRef<T>.subsliceRange(subslice: SliceRef<T>): Range<Int>? {
    val stride = elementLayout.strideBytes
    require(stride > 0L) { "elements are zero-sized" }
    val diff = subslice.rawAddress - rawAddress
    if (diff < 0L || (diff % stride) != 0L) return null
    val start = (diff / stride).toInt()
    val end = start + subslice.len
    return if (start <= len && end <= len) Range(start = start, end = end) else null
}
