// rust-kotlin: manual
package io.github.kotlinmania.rustlang.alloc.vec

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.collections.TryReserveError
import io.github.kotlinmania.rustlang.alloc.rawvec.RawVec
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.UsizeRange
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.convert.AsMut
import io.github.kotlinmania.rustlang.core.convert.AsRef
import io.github.kotlinmania.rustlang.core.intrinsics.KmForgettableResource
import io.github.kotlinmania.rustlang.core.intrinsics.kmCopy
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcmp
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemset
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8
import io.github.kotlinmania.rustlang.core.mem.FieldSpec
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.ReprKind
import io.github.kotlinmania.rustlang.core.mem.StructLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.kmCompareValues
import io.github.kotlinmania.rustlang.core.mem.kmPartialCompareValues
import io.github.kotlinmania.rustlang.core.mem.linearMutSliceView
import io.github.kotlinmania.rustlang.core.mem.linearSliceView
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.ops.deref.DerefPure
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ops.range.Bound
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeBounds
import io.github.kotlinmania.rustlang.core.ops.range.RangeFull
import io.github.kotlinmania.rustlang.core.ops.range.RangeInclusive
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.MutRef
import io.github.kotlinmania.rustlang.core.ptr.Ref
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.iter.Iter
import io.github.kotlinmania.rustlang.core.slice.iter.IterMut
import io.github.kotlinmania.rustlang.core.toUsize

private fun orderingFromCmpInt(cmp: Int): Ordering =
    when {
        cmp < 0 -> Ordering.Less
        cmp > 0 -> Ordering.Greater
        else -> Ordering.Equal
    }

private fun resolveRangeBounds(
    src: RangeBounds<Usize>,
    len: Usize,
): Range<Usize> {
    val start =
        when (val sb = src.startBound()) {
            is Bound.Included -> sb.value
            is Bound.Excluded -> sb.value + Usize.ONE
            is Bound.Unbounded -> Usize.ZERO
        }
    val endExclusive =
        when (val eb = src.endBound()) {
            is Bound.Included -> eb.value + Usize.ONE
            is Bound.Excluded -> eb.value
            is Bound.Unbounded -> len
        }
    check(endExclusive <= len && start <= endExclusive) {
        "range $start..<$endExclusive out of bounds for Vec of len $len"
    }
    return Range(start = start, end = endExclusive)
}

internal interface OwningNativeTypeLayout<T> : TypeLayout<T> {
    fun readOwnedNative(addr: Long): T

    fun dropAtNative(addr: Long)
}

private class VecNativeTypeLayout<T>(
    private val elemLayout: TypeLayout<T>,
) : OwningNativeTypeLayout<Vec<T, Global>> {
    override val sizeBytes: Long
        get() = Vec.STRUCT_LAYOUT.sizeBytes

    override val alignBytes: Long
        get() = Vec.STRUCT_LAYOUT.alignBytes

    override fun readNative(addr: Long): Vec<T, Global> =
        readOwnedNative(addr).also { it.disarmCleaner() }

    override fun readOwnedNative(addr: Long): Vec<T, Global> {
        val ptr = MutPtr(kmLoadU64(addr).toLong())
        val cap = kmLoadU64(addr + 8L).toUsize()
        val len = kmLoadU64(addr + 16L).toUsize()
        return Vec.fromRawParts(ptr, len, cap, elemLayout)
    }

    override fun writeNative(
        addr: Long,
        value: Vec<T, Global>,
    ) {
        val (ptr, len, cap) = value.intoRawParts()
        kmStoreU64(addr, ptr.rawAddress.toULong())
        kmStoreU64(addr + 8L, cap.toULong())
        kmStoreU64(addr + 16L, len.toULong())
    }

    override fun dropAtNative(addr: Long) {
        readOwnedNative(addr).drop()
    }
}

internal fun isTrivialCopyLayout(layout: TypeLayout<*>): Boolean =
    layout === PrimitiveLayouts.BOOL ||
        layout === PrimitiveLayouts.I8 ||
        layout === PrimitiveLayouts.U8 ||
        layout === PrimitiveLayouts.I16 ||
        layout === PrimitiveLayouts.U16 ||
        layout === PrimitiveLayouts.I32 ||
        layout === PrimitiveLayouts.U32 ||
        layout === PrimitiveLayouts.I64 ||
        layout === PrimitiveLayouts.U64 ||
        layout === PrimitiveLayouts.I128 ||
        layout === PrimitiveLayouts.U128 ||
        layout === PrimitiveLayouts.F32 ||
        layout === PrimitiveLayouts.F64 ||
        layout === PrimitiveLayouts.CHAR ||
        layout === PrimitiveLayouts.RUST_CHAR ||
        layout === PrimitiveLayouts.OPTION_RUST_CHAR ||
        layout === PrimitiveLayouts.UNIT ||
        layout === PrimitiveLayouts.CONST_PTR ||
        layout === PrimitiveLayouts.MUT_PTR ||
        layout === PrimitiveLayouts.NON_NULL

/**
 * A contiguous growable array type, written as `Vec<T, A>`, short for 'vector'.
 *
 * 100% backed by real allocator memory (`RawVec<T, A>` + `TypeLayout<T>`).
 */
public open class Vec<T, A : Allocator> internal constructor(
    bufCtorArg: RawVec<T, A>,
    lenCtorArg: Usize,
) : ExtendFromWithinSpec,
    DerefPure,
    AsRef<Vec<T, A>>,
    AsMut<Vec<T, A>>,
    Iterable<T>,
    Drop,
    KmForgettableResource {
    public var buf: RawVec<T, A> = bufCtorArg
        internal set

    internal var len: Usize = lenCtorArg

    public val elemLayout: TypeLayout<T>
        get() = this.buf.elemLayout

    private val elemStride: Long
        get() = this.buf.elemLayout.strideBytes

    private val isZst: Boolean
        get() = this.buf.elemLayout.sizeBytes == 0L

    private fun slotAddr(index: Int): Long {
        val base = this.buf.ptr().rawAddress
        if (this.isZst) return base
        check(base != 0L) { "Vec native buffer pointer is null at index $index" }
        return base + index.toLong() * this.elemStride
    }

    private fun readAt(index: Int): T = this.elemLayout.readNative(this.slotAddr(index))

    private fun writeUninitAt(
        index: Int,
        value: T,
    ) {
        this.elemLayout.writeNative(this.slotAddr(index), value)
    }

    private fun overwriteAt(
        index: Int,
        value: T,
    ) {
        val addr = this.slotAddr(index)
        val layout = this.elemLayout
        if (layout is NativeHandleTypeLayout<*>) {
            layout.releaseAt(addr)
        }
        layout.writeNative(addr, value)
    }

    private fun readOwnedAt(index: Int): T {
        val addr = this.slotAddr(index)
        val layout = this.elemLayout
        return if (layout is OwningNativeTypeLayout<*>) {
            @Suppress("UNCHECKED_CAST")
            layout.readOwnedNative(addr) as T
        } else {
            layout.readNative(addr)
        }
    }

    private fun releaseMovedOutAt(index: Int) {
        val layout = this.elemLayout
        if (layout is NativeHandleTypeLayout<*>) {
            layout.releaseAt(this.slotAddr(index))
        }
    }

    private fun dropElementAt(index: Int) {
        val layout = this.elemLayout
        if (isTrivialCopyLayout(layout)) {
            return
        }
        val addr = this.slotAddr(index)
        if (layout is OwningNativeTypeLayout<*>) {
            layout.dropAtNative(addr)
            return
        }
        val elem = layout.readNative(addr)
        if (elem is Drop) {
            elem.drop()
        }
        if (layout is NativeHandleTypeLayout<*>) {
            layout.releaseAt(addr)
        }
    }

    private fun shiftRight(
        fromIndex: Int,
        count: Int,
    ) {
        if (count <= 0 || this.isZst) return
        val stride = this.elemStride
        val base = this.buf.ptr().rawAddress
        check(base != 0L) { "Vec native buffer pointer is null during shiftRight" }
        kmCopy(
            base + (fromIndex + 1).toLong() * stride,
            base + fromIndex.toLong() * stride,
            count.toLong() * stride,
        )
    }

    private fun shiftLeft(
        fromIndex: Int,
        lenBefore: Int,
    ) {
        val count = lenBefore - fromIndex - 1
        if (count <= 0 || this.isZst) return
        val stride = this.elemStride
        val base = this.buf.ptr().rawAddress
        check(base != 0L) { "Vec native buffer pointer is null during shiftLeft" }
        kmCopy(
            base + fromIndex.toLong() * stride,
            base + (fromIndex + 1).toLong() * stride,
            count.toLong() * stride,
        )
    }

    public override fun iterator(): Iterator<T> = this.asSlice().iterator()

    public override fun close() {
        this.drop()
    }

    public override fun disarmCleaner() {
        this.buf.disarmCleaner()
    }

    public override fun drop() {
        val curLen = this.len.toIndex()
        if (curLen > 0 && !isTrivialCopyLayout(this.elemLayout)) {
            for (i in 0 until curLen) {
                this.dropElementAt(i)
            }
        }
        this.len = Usize.ZERO
        this.buf.drop()
    }

    public open fun intoRawPartsWithAllocator(): List<Any?> {
        val len = this.len()
        val capacity = this.capacity()
        val ptr = this.asMutPtr()
        val alloc = this.allocator()
        this.disarmCleaner()
        this.len = Usize.ZERO
        return listOf(ptr, len, capacity, alloc)
    }

    public open fun intoPartsWithAllocator(): List<Any?> {
        val len = this.len()
        val capacity = this.capacity()
        val ptr = this.asNonNull()
        val alloc = this.allocator()
        this.disarmCleaner()
        this.len = Usize.ZERO
        return listOf(ptr, len, capacity, alloc)
    }

    public open fun capacity(): Usize = this.buf.capacity()

    public open fun reserve(additional: Usize) {
        this.buf.reserve(this.len, additional)
    }

    public open fun reserveExact(additional: Usize) {
        this.buf.reserveExact(this.len, additional)
    }

    public open fun tryReserve(additional: Usize): Result<Unit, TryReserveError> =
        this.buf.tryReserve(this.len, additional)

    public open fun tryReserveExact(additional: Usize): Result<Unit, TryReserveError> =
        this.buf.tryReserveExact(this.len, additional)

    public open fun shrinkToFit() {
        if (this.capacity() > this.len) {
            this.buf.shrinkToFit(this.len)
        }
    }

    public open fun shrinkTo(minCapacity: Usize) {
        if (this.capacity() > minCapacity) {
            this.buf.shrinkToFit(maxOf(this.len, minCapacity))
        }
    }

    public open fun tryShrinkToFit(): Result<Unit, TryReserveError> =
        if (this.capacity() > this.len) {
            this.buf.tryShrinkToFit(this.len)
        } else {
            Result.Ok(Unit)
        }

    public open fun tryShrinkTo(minCapacity: Usize): Result<Unit, TryReserveError> =
        if (this.capacity() > minCapacity) {
            this.buf.tryShrinkToFit(maxOf(this.len, minCapacity))
        } else {
            Result.Ok(Unit)
        }

    public open fun intoBoxedSlice(): List<T> {
        val slice = this.asSlice().toList()
        this.drop()
        return slice
    }

    public open fun truncate(len: Usize) {
        val curLen = this.len
        if (len >= curLen) {
            return
        }
        val target = len.toIndex()
        if (!isTrivialCopyLayout(this.elemLayout)) {
            for (i in (curLen.toIndex() - 1) downTo target) {
                this.dropElementAt(i)
            }
        }
        this.len = len
    }

    public open fun clear() {
        this.truncate(Usize.ZERO)
    }

    public open fun asSliceRef(): SliceRef<T> = SliceRef(this.buf.ptr().rawAddress, this.len, this.elemLayout, ownerPin = this.buf)

    public open fun asSliceMut(): SliceMut<T> = SliceMut(this.buf.ptr().rawAddress, this.len, this.elemLayout, ownerPin = this.buf)

    public open fun spareCapacitySliceMut(): SliceMut<MaybeUninit<T>> {
        val spareLen = this.capacity() - this.len
        val spareAddr = if (this.isZst) this.buf.ptr().rawAddress else this.buf.ptr().rawAddress + this.len.toLong() * this.elemStride
        return SliceMut(spareAddr, spareLen, MaybeUninit.typeLayout(this.elemLayout), ownerPin = this.buf)
    }

    /**
     * Returns the remaining spare capacity of the vector as a slice of
     * `MaybeUninit<T>` backed directly by the vector's native allocation.
     */
    public open fun spareCapacityMut(): MutableList<MaybeUninit<T>> {
        val spareLen = this.capacity() - this.len
        val spareAddr = if (this.isZst) this.buf.ptr().rawAddress else this.buf.ptr().rawAddress + this.len.toLong() * this.elemStride
        return linearMutSliceView(MutPtr(spareAddr, spareLen.toLong()), spareLen, MaybeUninit.typeLayout(this.elemLayout), ownerPin = this.buf)
    }

    public open fun refAt(index: Usize): Ref<T> {
        check(index < this.len) { "index out of bounds: $index not in 0..<${this.len}" }
        return Ref(this.slotAddr(index.toIndex()), this.elemLayout)
    }

    public open fun mutRefAt(index: Usize): MutRef<T> {
        check(index < this.len) { "index out of bounds: $index not in 0..<${this.len}" }
        return MutRef(this.slotAddr(index.toIndex()), this.elemLayout)
    }

    public open fun asSlice(): List<T> =
        linearSliceView(this.buf.ptr().asConstPtr(), this.len, this.elemLayout, ownerPin = this.buf)

    public open fun asMutSlice(): MutableList<T> =
        linearMutSliceView(this.buf.ptr(), this.len, this.elemLayout, ownerPin = this.buf)

    public open fun iter(): Iter<T> = Iter.new(this.asSlice())

    public open fun iterMut(): IterMut<T> = IterMut.new(this.asMutSlice())

    public open fun derefMut(): MutableList<T> = this.asMutSlice()

    public open operator fun get(index: Usize): T {
        check(index < this.len) { "index out of bounds: $index not in 0..<${this.len}" }
        return this.readAt(index.toIndex())
    }

    public open fun getChecked(index: Usize): T? =
        if (index < this.len) {
            this.readAt(index.toIndex())
        } else {
            null
        }

    public open fun getMut(index: Usize): T? = this.getChecked(index)

    public open operator fun set(
        index: Usize,
        element: T,
    ): T {
        check(index < this.len) { "index out of bounds: $index not in 0..<${this.len}" }
        val idx = index.toIndex()
        val prev = this.readAt(idx)
        this.overwriteAt(idx, element)
        return prev
    }

    public open fun fill(value: T) {
        val curLen = this.len
        if (curLen == Usize.ZERO) return
        val layout = this.elemLayout
        if (layout === PrimitiveLayouts.U8) {
            kmNeonMemset(this.buf.ptr().rawAddress, value as UByte, curLen.toLong())
            return
        }
        if (layout === PrimitiveLayouts.I8) {
            kmNeonMemset(this.buf.ptr().rawAddress, (value as Byte).toUByte(), curLen.toLong())
            return
        }
        val curLenIdx = curLen.toIndex()
        for (i in 0 until curLenIdx) {
            this.overwriteAt(i, value)
        }
    }

    public open fun fillWith(f: () -> T) {
        val curLenIdx = this.len.toIndex()
        for (i in 0 until curLenIdx) {
            this.overwriteAt(i, f())
        }
    }

    public open fun swap(
        a: Usize,
        b: Usize,
    ) {
        check(a < this.len) { "swap index a (is $a) should be < len (is ${this.len})" }
        check(b < this.len) { "swap index b (is $b) should be < len (is ${this.len})" }
        if (a == b || this.isZst) return
        val addrA = this.slotAddr(a.toIndex())
        val addrB = this.slotAddr(b.toIndex())
        if (this.elemLayout is NativeHandleTypeLayout<*>) {
            val hA = kmLoadU64(addrA)
            val hB = kmLoadU64(addrB)
            kmStoreU64(addrA, hB)
            kmStoreU64(addrB, hA)
            return
        }
        val tmp = this.elemLayout.readNative(addrA)
        this.elemLayout.writeNative(addrA, this.elemLayout.readNative(addrB))
        this.elemLayout.writeNative(addrB, tmp)
    }

    public open fun reverse() {
        if (this.isZst || this.len <= Usize.ONE) return
        var lo = Usize.ZERO
        var hi = this.len - Usize.ONE
        while (lo < hi) {
            this.swap(lo, hi)
            lo += Usize.ONE
            hi -= Usize.ONE
        }
    }

    public open fun drain(): Vec<T, Global> = this.drain(Range(start = Usize.ZERO, end = this.len))

    public open fun drain(range: RangeFull): Vec<T, Global> = this.drain(Range(start = Usize.ZERO, end = this.len))

    public open fun drain(range: UsizeRange): Vec<T, Global> =
        if (range.isEmpty()) {
            this.drain(Range(start = Usize.ZERO, end = Usize.ZERO))
        } else {
            this.drain(Range(start = range.first, end = range.last + Usize.ONE))
        }

    public open fun drain(range: RangeInclusive<Usize>): Vec<T, Global> =
        if (range.exhausted) {
            Vec.new(this.elemLayout)
        } else {
            this.drain(Range(start = range.start(), end = range.end() + Usize.ONE))
        }

    public open fun drain(range: RangeBounds<Usize>): Vec<T, Global> =
        this.drain(resolveRangeBounds(range, this.len))

    public open fun drain(range: Range<Usize>): Vec<T, Global> {
        val start = range.start
        val endExclusive = range.end
        val curLen = this.len
        check(endExclusive <= curLen && start <= endExclusive) {
            "range $start..<$endExclusive out of bounds for Vec of len $curLen"
        }
        val count = endExclusive - start
        val drained = Vec.withCapacity(count, this.elemLayout)
        if (count == Usize.ZERO) {
            return drained
        }
        if (!this.isZst) {
            val stride = this.elemStride
            val srcBase = this.buf.ptr().rawAddress
            val dstBase = drained.buf.ptr().rawAddress
            kmNeonMemcpy(dstBase, srcBase + start.toLong() * stride, count.toLong() * stride)
            val tailLen = curLen - endExclusive
            if (tailLen > Usize.ZERO) {
                kmCopy(
                    srcBase + start.toLong() * stride,
                    srcBase + endExclusive.toLong() * stride,
                    tailLen.toLong() * stride,
                )
            }
        }
        drained.len = count
        this.len = curLen - count
        return drained
    }

    public open fun first(): T? = if (this.len > Usize.ZERO) this.readAt(0) else null

    public open fun last(): T? = if (this.len > Usize.ZERO) this.readAt((this.len - Usize.ONE).toIndex()) else null

    public open fun asPtr(): ConstPtr = this.buf.ptr().asConstPtr()

    public open fun asMutPtr(): MutPtr = this.buf.ptr()

    public open fun asNonNull(): NonNull = this.buf.nonNull()

    public open fun allocator(): A = this.buf.allocator()

    public open fun setLen(newLen: Usize) {
        this.len = newLen
    }

    public open fun swapRemove(index: Usize): T {
        val curLen = this.len
        check(index < curLen) { "swap_remove index (is $index) should be < len (is $curLen)" }
        val indexInt = index.toIndex()
        val value = this.readOwnedAt(indexInt)
        this.releaseMovedOutAt(indexInt)
        val lastIdx = curLen - Usize.ONE
        if (index != lastIdx && !this.isZst) {
            val stride = this.elemStride
            val base = this.buf.ptr().rawAddress
            kmNeonMemcpy(base + index.toLong() * stride, base + lastIdx.toLong() * stride, stride)
        }
        this.len = lastIdx
        return value
    }

    public open fun insert(
        index: Usize,
        element: T,
    ) {
        this.insertMut(index, element)
    }

    public open fun insertMut(
        index: Usize,
        element: T,
    ): T {
        val curLen = this.len
        check(index <= curLen) { "insertion index (is $index) should be <= len (is $curLen)" }
        if (curLen == this.capacity()) {
            this.buf.growOne()
        }
        val idxInt = index.toIndex()
        if (index < curLen) {
            this.shiftRight(idxInt, (curLen - index).toIndex())
        }
        this.writeUninitAt(idxInt, element)
        this.len = curLen + Usize.ONE
        return element
    }

    public open fun remove(index: Usize): T =
        this.tryRemove(index) ?: error("removal index (is $index) should be < len (is ${this.len})")

    public open fun tryRemove(index: Usize): T? {
        val curLen = this.len
        if (index >= curLen) {
            return null
        }
        val idxInt = index.toIndex()
        val ret = this.readOwnedAt(idxInt)
        this.releaseMovedOutAt(idxInt)
        this.shiftLeft(idxInt, curLen.toIndex())
        this.len = curLen - Usize.ONE
        return ret
    }

    public open fun retain(f: (T) -> Boolean) {
        this.retainMut(f)
    }

    public open fun retainMut(f: (T) -> Boolean) {
        var writeIdx = 0
        val curLen = this.len.toIndex()
        val stride = this.elemStride
        val base = if (this.isZst) 0L else this.buf.ptr().rawAddress
        for (readIdx in 0 until curLen) {
            val elem = this.readAt(readIdx)
            if (f(elem)) {
                if (writeIdx != readIdx && !this.isZst) {
                    kmNeonMemcpy(base + writeIdx.toLong() * stride, base + readIdx.toLong() * stride, stride)
                }
                writeIdx += 1
            } else {
                this.dropElementAt(readIdx)
            }
        }
        this.len = writeIdx.toUsize()
    }

    public open fun retainUnstable(f: (T) -> Boolean) {
        var idx = Usize.ZERO
        while (idx < this.len) {
            if (f(this.readAt(idx.toIndex()))) {
                idx += Usize.ONE
            } else {
                val removed = this.swapRemove(idx)
                if (removed is Drop) {
                    removed.drop()
                }
            }
        }
    }

    public open fun <K> dedupByKey(key: (T) -> K) {
        this.dedupBy { a, b -> key(a) == key(b) }
    }

    public open fun dedup() {
        this.dedupBy { a, b -> a == b }
    }

    public open fun dedupBy(sameBucket: (T, T) -> Boolean) {
        val curLen = this.len.toIndex()
        if (curLen <= 1) return
        var writeIdx = 1
        var prev = this.readAt(0)
        val stride = this.elemStride
        val base = if (this.isZst) 0L else this.buf.ptr().rawAddress
        for (readIdx in 1 until curLen) {
            val cur = this.readAt(readIdx)
            if (!sameBucket(cur, prev)) {
                if (writeIdx != readIdx && !this.isZst) {
                    kmNeonMemcpy(base + writeIdx.toLong() * stride, base + readIdx.toLong() * stride, stride)
                }
                prev = cur
                writeIdx += 1
            } else {
                this.dropElementAt(readIdx)
            }
        }
        this.len = writeIdx.toUsize()
    }

    public open fun push(value: T) {
        val curLen = this.len
        if (curLen == this.capacity()) {
            this.buf.growOne()
        }
        this.writeUninitAt(curLen.toIndex(), value)
        this.len = curLen + Usize.ONE
    }

    public open fun pushWithinCapacity(value: T): Result<Unit, T> {
        val curLen = this.len
        if (curLen == this.capacity()) {
            return Result.Err(value)
        }
        this.writeUninitAt(curLen.toIndex(), value)
        this.len = curLen + Usize.ONE
        return Result.Ok(Unit)
    }

    public open fun pop(): T? {
        val curLen = this.len
        if (curLen == Usize.ZERO) return null
        val nextLen = curLen - Usize.ONE
        val nextIdx = nextLen.toIndex()
        val ret = this.readOwnedAt(nextIdx)
        this.releaseMovedOutAt(nextIdx)
        this.len = nextLen
        return ret
    }

    public open fun popIf(predicate: (T) -> Boolean): T? {
        val lastVal = this.last() ?: return null
        return if (predicate(lastVal)) this.pop() else null
    }

    public open fun append(other: Vec<T, A>) {
        val otherLen = other.len
        if (otherLen == Usize.ZERO) return
        this.reserve(otherLen)
        if (!this.isZst) {
            val stride = this.elemStride
            val dstBase = this.buf.ptr().rawAddress
            val srcBase = other.buf.ptr().rawAddress
            kmNeonMemcpy(dstBase + this.len.toLong() * stride, srcBase, otherLen.toLong() * stride)
        }
        this.len += otherLen
        other.len = Usize.ZERO
    }

    public open fun splitOff(at: Usize): Vec<T, A> {
        val curLen = this.len
        check(at <= curLen) { "`at` split index (is $at) should be <= len (is $curLen)" }
        val otherLen = curLen - at
        val other = Vec.withCapacityIn(otherLen, this.allocator(), this.elemLayout)
        if (otherLen > Usize.ZERO && !this.isZst) {
            val stride = this.elemStride
            val srcBase = this.buf.ptr().rawAddress
            val dstBase = other.buf.ptr().rawAddress
            kmNeonMemcpy(dstBase, srcBase + at.toLong() * stride, otherLen.toLong() * stride)
        }
        other.len = otherLen
        this.len = at
        return other
    }

    public open fun resize(
        newLen: Usize,
        value: T,
    ) {
        val curLen = this.len
        if (newLen > curLen) {
            val additional = newLen - curLen
            this.reserve(additional)
            val layout = this.elemLayout
            if (layout === PrimitiveLayouts.U8) {
                kmNeonMemset(this.buf.ptr().rawAddress + curLen.toLong(), value as UByte, additional.toLong())
                this.len = newLen
                return
            }
            if (layout === PrimitiveLayouts.I8) {
                kmNeonMemset(this.buf.ptr().rawAddress + curLen.toLong(), (value as Byte).toUByte(), additional.toLong())
                this.len = newLen
                return
            }
            var i = Usize.ZERO
            while (i < additional) {
                this.push(value)
                i += Usize.ONE
            }
        } else {
            this.truncate(newLen)
        }
    }

    public open fun resizeWith(
        newLen: Usize,
        f: () -> T,
    ) {
        val curLen = this.len
        if (newLen > curLen) {
            val additional = newLen - curLen
            this.reserve(additional)
            var i = Usize.ZERO
            while (i < additional) {
                this.push(f())
                i += Usize.ONE
            }
        } else {
            this.truncate(newLen)
        }
    }

    public open fun leak(): List<T> {
        val snapshot = this.asSlice()
        this.disarmCleaner()
        return snapshot
    }

    public open fun extendFromSlice(other: List<T>) {
        if (other.isEmpty()) return
        this.reserve(other.size.toUsize())
        for (item in other) {
            this.push(item)
        }
    }

    public open fun extendFromSliceRef(other: SliceRef<T>) {
        val count = other.len
        if (count == Usize.ZERO) return
        this.reserve(count)
        if (!this.isZst && this.elemLayout !is NativeHandleTypeLayout<*>) {
            val stride = this.elemStride
            kmNeonMemcpy(this.buf.ptr().rawAddress + this.len.toLong() * stride, other.rawAddress, count.toLong() * stride)
            this.len += count
            return
        }
        var i = Usize.ZERO
        while (i < count) {
            this.push(other[i])
            i += Usize.ONE
        }
    }

    public open fun extendFromWithin(src: RangeBounds<Usize>) {
        this.specExtendFromWithin(resolveRangeBounds(src, this.len))
    }

    public open fun extendFromWithin(src: UsizeRange) {
        if (src.isEmpty()) return
        this.specExtendFromWithin(Range(start = src.first, end = src.last + Usize.ONE))
    }

    public open fun extendFromWithin(src: Range<Usize>) {
        this.specExtendFromWithin(src)
    }

    public override fun specExtendFromWithin(src: Range<Usize>) {
        val start = src.start
        val endExclusive = src.end
        check(endExclusive <= this.len && start <= endExclusive) {
            "range $start..<$endExclusive out of bounds for Vec of len ${this.len}"
        }
        val count = endExclusive - start
        if (count == Usize.ZERO) return
        this.reserve(count)
        if (!this.isZst && this.elemLayout !is NativeHandleTypeLayout<*>) {
            val stride = this.elemStride
            val base = this.buf.ptr().rawAddress
            kmNeonMemcpy(base + this.len.toLong() * stride, base + start.toLong() * stride, count.toLong() * stride)
            this.len += count
            return
        }
        val startIdx = start.toIndex()
        val countIdx = count.toIndex()
        for (offset in 0 until countIdx) {
            this.push(this.readAt(startIdx + offset))
        }
    }

    public open fun extendWith(
        n: Usize,
        value: T,
    ) {
        if (n == Usize.ZERO) return
        this.reserve(n)
        val layout = this.elemLayout
        if (layout === PrimitiveLayouts.U8) {
            kmNeonMemset(this.buf.ptr().rawAddress + this.len.toLong(), value as UByte, n.toLong())
            this.len += n
            return
        }
        if (layout === PrimitiveLayouts.I8) {
            kmNeonMemset(this.buf.ptr().rawAddress + this.len.toLong(), (value as Byte).toUByte(), n.toLong())
            this.len += n
            return
        }
        var i = Usize.ZERO
        while (i < n) {
            this.push(value)
            i += Usize.ONE
        }
    }

    public open fun <I : Iterable<T>> extend(iter: I) {
        for (item in iter) {
            this.push(item)
        }
    }

    public open fun extendOne(item: T) {
        this.push(item)
    }

    public open fun extendReserve(additional: Usize) {
        this.reserve(additional)
    }

    public open fun <U> recycle(typeLayoutU: TypeLayout<U>): Vec<U, A> where U : Recyclable<T> =
        Vec.withCapacityIn(Usize.ZERO, this.allocator(), typeLayoutU)

    public open fun deref(): List<T> = this.asSlice()

    public open fun len(): Usize = this.len

    public open fun isEmpty(): Boolean = this.len == Usize.ZERO

    public open fun clone(): Vec<T, A> {
        val curLen = this.len
        val out = Vec.withCapacityIn(curLen, this.allocator(), this.elemLayout)
        if (curLen == Usize.ZERO) return out
        if (!this.isZst && this.elemLayout !is NativeHandleTypeLayout<*>) {
            kmNeonMemcpy(out.buf.ptr().rawAddress, this.buf.ptr().rawAddress, curLen.toLong() * this.elemStride)
            out.len = curLen
            return out
        }
        val curLenIdx = curLen.toIndex()
        for (i in 0 until curLenIdx) {
            out.push(this.readAt(i))
        }
        return out
    }

    public open fun cloneFrom(source: Vec<T, A>) {
        this.clear()
        val srcLen = source.len
        if (srcLen == Usize.ZERO) return
        this.reserve(srcLen)
        if (!this.isZst && this.elemLayout !is NativeHandleTypeLayout<*>) {
            kmNeonMemcpy(this.buf.ptr().rawAddress, source.buf.ptr().rawAddress, srcLen.toLong() * this.elemStride)
            this.len = srcLen
            return
        }
        val srcLenIdx = srcLen.toIndex()
        for (i in 0 until srcLenIdx) {
            this.push(source.readAt(i))
        }
    }

    public open fun <A2 : Allocator> eq(other: Vec<T, A2>): Boolean {
        if (this.len != other.len) return false
        val curLen = this.len
        if (curLen == Usize.ZERO) return true
        val layout = this.elemLayout
        if (layout === PrimitiveLayouts.U8 || layout === PrimitiveLayouts.I8) {
            return kmNeonMemcmp(this.buf.ptr().rawAddress, other.buf.ptr().rawAddress, curLen.toLong()) == 0
        }
        val curLenIdx = curLen.toIndex()
        for (i in 0 until curLenIdx) {
            if (this.readAt(i) != other.readAt(i)) return false
        }
        return true
    }

    public open fun <A2 : Allocator> ne(other: Vec<T, A2>): Boolean = !this.eq(other)

    public open fun <A2 : Allocator> partialCmp(other: Vec<T, A2>): Ordering? =
        kmPartialCompareValues(this.asSlice(), other.asSlice())?.let(::orderingFromCmpInt)

    public open fun <A2 : Allocator> cmp(other: Vec<T, A2>): Ordering {
        val layout = this.elemLayout
        if (layout === PrimitiveLayouts.U8) {
            val minLen = minOf(this.len, other.len)
            if (minLen > Usize.ZERO) {
                val c = kmNeonMemcmp(this.buf.ptr().rawAddress, other.buf.ptr().rawAddress, minLen.toLong())
                if (c != 0) return orderingFromCmpInt(c)
            }
            return orderingFromCmpInt(this.len.compareTo(other.len))
        }
        return orderingFromCmpInt(kmCompareValues(this.asSlice(), other.asSlice()))
    }

    public override fun equals(other: Any?): Boolean =
        other is Vec<*, *> && this.asSlice() == other.asSlice()

    public override fun hashCode(): Int = this.asSlice().hashCode()

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        f.append(this.asSlice().toString())
        return Result.Ok(Unit)
    }

    public override fun asRef(): Vec<T, A> = this

    public override fun asMut(): Vec<T, A> = this

    public open fun asRefTSlice(): List<T> = this.asSlice()

    public companion object {
        public val STRUCT_LAYOUT: StructLayout =
            StructLayout.compute(
                name = "Vec",
                fields =
                    listOf(
                        FieldSpec("ptr", 8L, 8L),
                        FieldSpec("cap", 8L, 8L),
                        FieldSpec("len", 8L, 8L),
                    ),
                repr = ReprKind.C,
            )

        public fun <T> typeLayout(elemLayout: TypeLayout<T>): TypeLayout<Vec<T, Global>> {
            require(elemLayout !is UnresolvedTypeLayout) {
                "Vec.typeLayout requires concrete elemLayout"
            }
            return VecNativeTypeLayout(elemLayout)
        }

        public fun <T, A : Allocator> withCapacityIn(
            capacity: Usize,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, A> =
            Vec(
                bufCtorArg = RawVec.withCapacityIn(capacity, alloc, typeLayoutT),
                lenCtorArg = Usize.ZERO,
            )

        public fun <T, A : Allocator> newIn(
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, A> =
            Vec(
                bufCtorArg = RawVec.newIn(alloc, typeLayoutT),
                lenCtorArg = Usize.ZERO,
            )

        public fun <T, A : Allocator> tryWithCapacityIn(
            capacity: Usize,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Result<Vec<T, A>, TryReserveError> =
            when (val res = RawVec.tryWithCapacityIn(capacity, alloc, typeLayoutT)) {
                is Result.Ok ->
                    Result.Ok(
                        Vec(
                            bufCtorArg = res.value,
                            lenCtorArg = Usize.ZERO,
                        ),
                    )
                is Result.Err -> Result.Err(res.value)
            }

        public fun <T, A : Allocator> fromRawPartsIn(
            ptr: MutPtr,
            length: Usize,
            capacity: Usize,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, A> =
            Vec(
                bufCtorArg = RawVec.fromRawPartsIn(ptr, capacity, alloc, typeLayoutT),
                lenCtorArg = length,
            )

        public fun <T, A : Allocator> fromPartsIn(
            ptr: NonNull,
            length: Usize,
            capacity: Usize,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, A> =
            Vec(
                bufCtorArg = RawVec.fromNonnullIn(ptr, capacity, alloc, typeLayoutT),
                lenCtorArg = length,
            )

        public fun <T, A : Allocator> fromListIn(
            items: List<T>,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, A> {
            val out = withCapacityIn(items.size.toUsize(), alloc, typeLayoutT)
            out.extendFromSlice(items)
            return out
        }

        public fun <T, A : Allocator> fromElemIn(
            elem: T,
            n: Usize,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, A> {
            val out = withCapacityIn(n, alloc, typeLayoutT)
            out.extendWith(n, elem)
            return out
        }

        public fun <T> fromElem(
            elem: T,
            n: Usize,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, Global> = fromElemIn(elem, n, Global(), typeLayoutT)

        public fun <T> fromList(
            items: List<T>,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, Global> = fromListIn(items, Global(), typeLayoutT)

        public fun <T> from(
            s: List<T>,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, Global> = fromList(s, typeLayoutT)

        public fun <T> from(
            src: SliceRef<T>,
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, Global> {
            val out = withCapacityIn(src.len, Global(), typeLayoutT)
            out.extendFromSliceRef(src)
            return out
        }

        public fun <T> default(
            typeLayoutT: TypeLayout<T>,
        ): Vec<T, Global> = newIn(Global(), typeLayoutT)
    }
}

public fun <T> Vec.Companion.new(typeLayoutT: TypeLayout<T>): Vec<T, Global> =
    Vec.newIn(Global(), typeLayoutT)

public fun <T> Vec.Companion.withCapacity(
    capacity: Usize,
    typeLayoutT: TypeLayout<T>,
): Vec<T, Global> = Vec.withCapacityIn(capacity, Global(), typeLayoutT)

public fun <T> Vec.Companion.tryWithCapacity(
    capacity: Usize,
    typeLayoutT: TypeLayout<T>,
): Result<Vec<T, Global>, TryReserveError> = Vec.tryWithCapacityIn(capacity, Global(), typeLayoutT)

public fun <T> Vec.Companion.fromRawParts(
    ptr: MutPtr,
    length: Usize,
    capacity: Usize,
    typeLayoutT: TypeLayout<T>,
): Vec<T, Global> = Vec.fromRawPartsIn(ptr, length, capacity, Global(), typeLayoutT)

public fun <T> Vec.Companion.fromParts(
    ptr: NonNull,
    length: Usize,
    capacity: Usize,
    typeLayoutT: TypeLayout<T>,
): Vec<T, Global> = Vec.fromPartsIn(ptr, length, capacity, Global(), typeLayoutT)

public fun <T> Vec.Companion.fromFn(
    length: Usize,
    f: (Usize) -> T,
    typeLayoutT: TypeLayout<T>,
): Vec<T, Global> {
    val out = Vec.withCapacity(length, typeLayoutT)
    var i = Usize.ZERO
    while (i < length) {
        out.push(f(i))
        i += Usize.ONE
    }
    return out
}

public fun <T> Vec<T, Global>.intoRawParts(): Triple<MutPtr, Usize, Usize> {
    val len = this.len()
    val cap = this.capacity()
    val ptr = this.asMutPtr()
    this.disarmCleaner()
    this.len = Usize.ZERO
    return Triple(ptr, len, cap)
}

public fun <T> Vec<T, Global>.intoParts(): Triple<NonNull, Usize, Usize> {
    val len = this.len()
    val cap = this.capacity()
    val ptr = this.asNonNull()
    this.disarmCleaner()
    this.len = Usize.ZERO
    return Triple(ptr, len, cap)
}

public fun <A : Allocator> Vec<UByte, A>.tryExtendFromSliceOfBytes(other: List<UByte>): Result<Unit, TryReserveError> {
    val tryRes = this.tryReserve(other.size.toUsize())
    if (tryRes is Result.Err) return tryRes
    this.extendFromSlice(other)
    return Result.Ok(Unit)
}

public fun <T, A : Allocator> Vec<List<T>, A>.intoFlattened(typeLayoutT: TypeLayout<T>): Vec<T, A> {
    var total = Usize.ZERO
    val slices = this.asSlice()
    for (s in slices) {
        total += s.size.toUsize()
    }
    val out = Vec.withCapacityIn(total, this.allocator(), typeLayoutT)
    for (s in slices) {
        out.extendFromSlice(s)
    }
    this.drop()
    return out
}

public fun <T, I : Iterable<T>> fromIteratorFromIterVecT(
    iter: I,
    typeLayoutT: TypeLayout<T>,
): Vec<T, Global> {
    val out = Vec.new(typeLayoutT)
    out.extend(iter)
    return out
}

public fun <T> defaultVecT(typeLayoutT: TypeLayout<T>): Vec<T, Global> =
    Vec.new(typeLayoutT)

public fun <T> fromVecT(
    s: List<T>,
    typeLayoutT: TypeLayout<T>,
): Vec<T, Global> = Vec.fromList(s, typeLayoutT)

public fun fromVecUByte(s: String): Vec<UByte, Global> {
    val bytes = s.encodeToByteArray()
    val out = Vec.withCapacity(bytes.size.toUsize(), PrimitiveLayouts.U8)
    if (bytes.isNotEmpty()) {
        val base = out.asMutPtr().rawAddress
        for (i in bytes.indices) {
            kmStoreU8(base + i.toLong(), bytes[i].toUByte())
        }
        out.setLen(bytes.size.toUsize())
    }
    return out
}
