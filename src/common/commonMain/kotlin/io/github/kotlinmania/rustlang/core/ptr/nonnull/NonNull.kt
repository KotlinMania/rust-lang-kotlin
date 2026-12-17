// rust-kotlin: manual
// port-lint: source ptr/non_null.rs
package io.github.kotlinmania.rustlang.core.ptr.nonnull

import io.github.kotlinmania.rustlang.core.Isize
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.TrivialClone
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.cmp.cmp
import io.github.kotlinmania.rustlang.core.intrinsics.kmCopy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemset
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.alignOf
import io.github.kotlinmania.rustlang.core.mem.alignment.Alignment
import io.github.kotlinmania.rustlang.core.mem.constPtrFromRustCast
import io.github.kotlinmania.rustlang.core.mem.linearMutSliceView
import io.github.kotlinmania.rustlang.core.mem.linearSliceView
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.mutPtrFromRustCast
import io.github.kotlinmania.rustlang.core.num.isPowerOfTwo
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.MutRef
import io.github.kotlinmania.rustlang.core.ptr.Ref
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.ptr.constptr.asRefUnchecked
import io.github.kotlinmania.rustlang.core.ptr.constptr.byteOffsetFromUnsigned
import io.github.kotlinmania.rustlang.core.ptr.dropInPlace
import io.github.kotlinmania.rustlang.core.ptr.metadata.Metadata
import io.github.kotlinmania.rustlang.core.ptr.metadata.metadata
import io.github.kotlinmania.rustlang.core.ptr.mutptr.addr
import io.github.kotlinmania.rustlang.core.ptr.mutptr.asMutUnchecked
import io.github.kotlinmania.rustlang.core.ptr.mutptr.byteAdd
import io.github.kotlinmania.rustlang.core.ptr.mutptr.byteOffset
import io.github.kotlinmania.rustlang.core.ptr.mutptr.byteOffsetFrom
import io.github.kotlinmania.rustlang.core.ptr.mutptr.byteSub
import io.github.kotlinmania.rustlang.core.ptr.mutptr.castConst
import io.github.kotlinmania.rustlang.core.ptr.mutptr.castSlice
import io.github.kotlinmania.rustlang.core.ptr.mutptr.exposeProvenance
import io.github.kotlinmania.rustlang.core.ptr.mutptr.isAligned
import io.github.kotlinmania.rustlang.core.ptr.mutptr.isAlignedTo
import io.github.kotlinmania.rustlang.core.ptr.mutptr.len
import io.github.kotlinmania.rustlang.core.ptr.mutptr.offsetFrom
import io.github.kotlinmania.rustlang.core.ptr.mutptr.offsetFromUnsigned
import io.github.kotlinmania.rustlang.core.ptr.mutptr.withAddr
import io.github.kotlinmania.rustlang.core.ptr.withExposedProvenanceMut
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * `*mut T` but non-zero and covariant over `T`.
 *
 * All layout-sensitive operations require a concrete [TypeLayout] (zero `UnresolvedTypeLayout`
 * defaults) and project directly over real native/linear memory addresses.
 */
public open class NonNull(
    public var pointer: ConstPtr,
) : TrivialClone<NonNull> {
    public val rawAddress: Long
        get() = pointer.rawAddress

    public val rawMeta: Long
        get() = pointer.rawMeta

    /**
     * Zero-copy projection to a shared [MaybeUninit] at this pointer's address.
     */
    public open fun <T> asUninitRef(typeLayoutT: TypeLayout<T>): MaybeUninit<T> {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asUninitRef requires a concrete TypeLayout" }
        return MaybeUninit.fromMutPtr(asPtr(), typeLayoutT)
    }

    /**
     * Zero-copy projection to a mutable [MaybeUninit] at this pointer's address.
     */
    public open fun <T> asUninitMut(typeLayoutT: TypeLayout<T>): MaybeUninit<T> {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asUninitMut requires a concrete TypeLayout" }
        return MaybeUninit.fromMutPtr(asPtr(), typeLayoutT)
    }

    public open fun castArray(n: Usize = Usize.ZERO): NonNull = this.cast()

    public open fun toRawParts(): Pair<NonNull, Metadata> = Pair(this.cast(), metadata(this.asPtr()))

    public open fun addr(): NonZero<Usize, NonZeroUsizeInner> =
        NonZero.newUnchecked<NonZeroUsizeInner, Usize>(this.asPtr().addr())

    public open fun exposeProvenance(): NonZero<Usize, NonZeroUsizeInner> =
        NonZero.newUnchecked<NonZeroUsizeInner, Usize>(this.asPtr().exposeProvenance())

    public open fun withAddr(addr: NonZero<Usize, NonZeroUsizeInner>): NonNull =
        NonNull.newUnchecked(mutPtrFromRustCast(this.asPtr().withAddr(addr.get())))

    public open fun mapAddr(f: (NonZero<Usize, NonZeroUsizeInner>) -> NonZero<Usize, NonZeroUsizeInner>): NonNull =
        this.withAddr(f(this.addr()))

    /**
     * Acquires the underlying mutable raw pointer in O(1) without allocation, preserving metadata.
     */
    public open fun asPtr(): MutPtr = MutPtr(pointer.rawAddress, pointer.rawMeta)

    /**
     * Zero-copy typed shared reference [Ref] at this pointer's address.
     */
    public open fun <T> asTypedRef(typeLayoutT: TypeLayout<T>): Ref<T> {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asTypedRef requires a concrete TypeLayout" }
        return Ref(rawAddress, typeLayoutT)
    }

    /**
     * Zero-copy typed mutable reference [MutRef] at this pointer's address.
     */
    public open fun <T> asTypedMutRef(typeLayoutT: TypeLayout<T>): MutRef<T> {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asTypedMutRef requires a concrete TypeLayout" }
        return MutRef(rawAddress, typeLayoutT)
    }

    /**
     * Zero-copy typed [SliceRef] using this fat pointer's element length metadata.
     */
    public open fun <T> asSliceRef(typeLayoutT: TypeLayout<T>): SliceRef<T> =
        asSliceRef(this.len().toIndex(), typeLayoutT)

    /**
     * Zero-copy typed [SliceRef] with explicit element length [len].
     */
    public open fun <T> asSliceRef(
        len: Int,
        typeLayoutT: TypeLayout<T>,
    ): SliceRef<T> {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asSliceRef requires a concrete TypeLayout" }
        return SliceRef(rawAddress, len, typeLayoutT)
    }

    /**
     * Zero-copy typed [SliceMut] using this fat pointer's element length metadata.
     */
    public open fun <T> asSliceMut(typeLayoutT: TypeLayout<T>): SliceMut<T> =
        asSliceMut(this.len().toIndex(), typeLayoutT)

    /**
     * Zero-copy typed [SliceMut] with explicit element length [len].
     */
    public open fun <T> asSliceMut(
        len: Int,
        typeLayoutT: TypeLayout<T>,
    ): SliceMut<T> {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asSliceMut requires a concrete TypeLayout" }
        return SliceMut(rawAddress, len, typeLayoutT)
    }

    public open fun <T> asRef(typeLayoutT: TypeLayout<T>): T {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asRef requires a concrete TypeLayout" }
        return this.asPtr().castConst().asRefUnchecked(typeLayoutT)
    }

    public open fun <T> asMut(typeLayoutT: TypeLayout<T>): T {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asMut requires a concrete TypeLayout" }
        return this.asPtr().asMutUnchecked(typeLayoutT)
    }

    public open fun cast(): NonNull = this

    public open fun <U> tryCastAligned(typeLayoutU: TypeLayout<U>): NonNull? {
        require(typeLayoutU !is UnresolvedTypeLayout<*>) { "NonNull.tryCastAligned requires a concrete TypeLayout" }
        return if (this.isAlignedTo(alignOf<U>(typeLayoutT = typeLayoutU))) {
            this.cast()
        } else {
            null
        }
    }

    public open fun <T> offset(
        count: Isize,
        typeLayoutT: TypeLayout<T>,
    ): NonNull {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.offset requires a concrete TypeLayout" }
        return NonNull(ConstPtr(rawAddress + count.toLong() * typeLayoutT.strideBytes, rawMeta))
    }

    public open fun offset(count: Isize): NonNull =
        NonNull(ConstPtr(rawAddress + count.toLong(), rawMeta))

    public open fun byteOffset(count: Isize): NonNull {
        val p = this.asPtr().byteOffset(count)
        return NonNull(ConstPtr(p.rawAddress, p.rawMeta))
    }

    public open fun <T> add(
        count: Usize,
        typeLayoutT: TypeLayout<T>,
    ): NonNull {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.add requires a concrete TypeLayout" }
        return NonNull(ConstPtr(rawAddress + count.toLong() * typeLayoutT.strideBytes, rawMeta))
    }

    public open fun add(count: Usize): NonNull =
        NonNull(ConstPtr(rawAddress + count.toLong(), rawMeta))

    public open fun byteAdd(count: Usize): NonNull {
        val p = this.asPtr().byteAdd(count)
        return NonNull(ConstPtr(p.rawAddress, p.rawMeta))
    }

    public open fun <T> sub(
        count: Usize,
        typeLayoutT: TypeLayout<T>,
    ): NonNull {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.sub requires a concrete TypeLayout" }
        return if (typeLayoutT.sizeBytes == 0L) {
            this
        } else {
            NonNull(ConstPtr(rawAddress - count.toLong() * typeLayoutT.strideBytes, rawMeta))
        }
    }

    public open fun sub(count: Usize): NonNull =
        NonNull(ConstPtr(rawAddress - count.toLong(), rawMeta))

    public open fun byteSub(count: Usize): NonNull {
        val p = this.asPtr().byteSub(count)
        return NonNull(ConstPtr(p.rawAddress, p.rawMeta))
    }

    public open fun <T> offsetFrom(
        origin: NonNull,
        typeLayoutT: TypeLayout<T>,
    ): Isize {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.offsetFrom requires a concrete TypeLayout" }
        return this.asPtr().offsetFrom(origin.asPtr().castConst(), typeLayoutT)
    }

    public open fun byteOffsetFrom(origin: NonNull): Isize =
        this.asPtr().byteOffsetFrom(origin.asPtr().castConst())

    public open fun <T> offsetFromUnsigned(
        subtracted: NonNull,
        typeLayoutT: TypeLayout<T>,
    ): Usize {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.offsetFromUnsigned requires a concrete TypeLayout" }
        return this.asPtr().offsetFromUnsigned(subtracted.asPtr().castConst(), typeLayoutT)
    }

    public open fun byteOffsetFromUnsigned(origin: NonNull): Usize =
        this.asPtr().castConst().byteOffsetFromUnsigned(origin.asPtr().castConst())

    public open fun <T> read(typeLayoutT: TypeLayout<T>): T {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.read requires a concrete TypeLayout" }
        return io.github.kotlinmania.rustlang.core.ptr
            .read(this.asPtr().castConst(), typeLayoutT)
    }

    public open fun <T> readVolatile(typeLayoutT: TypeLayout<T>): T {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.readVolatile requires a concrete TypeLayout" }
        return io.github.kotlinmania.rustlang.core.ptr
            .readVolatile(this.asPtr().castConst(), typeLayoutT)
    }

    public open fun <T> readUnaligned(typeLayoutT: TypeLayout<T>): T {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.readUnaligned requires a concrete TypeLayout" }
        return io.github.kotlinmania.rustlang.core.ptr
            .readUnaligned(this.asPtr().castConst(), typeLayoutT)
    }

    public open fun <T> copyTo(
        dest: NonNull,
        count: Usize,
        typeLayoutT: TypeLayout<T>,
    ) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.copyTo requires a concrete TypeLayout" }
        val bytes = count.toLong() * typeLayoutT.strideBytes
        if (bytes > 0L) {
            kmCopy(dest.rawAddress, rawAddress, bytes)
        }
    }

    public open fun <T> copyToNonoverlapping(
        dest: NonNull,
        count: Usize,
        typeLayoutT: TypeLayout<T>,
    ) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.copyToNonoverlapping requires a concrete TypeLayout" }
        val bytes = count.toLong() * typeLayoutT.strideBytes
        if (bytes > 0L && dest.rawAddress != rawAddress) {
            kmNeonMemcpy(dest.rawAddress, rawAddress, bytes)
        }
    }

    public open fun <T> copyFrom(
        src: NonNull,
        count: Usize,
        typeLayoutT: TypeLayout<T>,
    ) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.copyFrom requires a concrete TypeLayout" }
        val bytes = count.toLong() * typeLayoutT.strideBytes
        if (bytes > 0L) {
            kmCopy(rawAddress, src.rawAddress, bytes)
        }
    }

    public open fun <T> copyFromNonoverlapping(
        src: NonNull,
        count: Usize,
        typeLayoutT: TypeLayout<T>,
    ) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.copyFromNonoverlapping requires a concrete TypeLayout" }
        val bytes = count.toLong() * typeLayoutT.strideBytes
        if (bytes > 0L && rawAddress != src.rawAddress) {
            kmNeonMemcpy(rawAddress, src.rawAddress, bytes)
        }
    }

    public open fun <T> dropInPlace(typeLayoutT: TypeLayout<T>) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.dropInPlace requires a concrete TypeLayout" }
        dropInPlace(this.asPtr(), typeLayoutT)
    }

    public open fun dropInPlace() {
        dropInPlace(this.asPtr(), PrimitiveLayouts.UNIT)
    }

    public open fun <T> write(
        value: T,
        typeLayoutT: TypeLayout<T>,
    ) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.write requires a concrete TypeLayout" }
        io.github.kotlinmania.rustlang.core.ptr
            .write(this.asPtr(), value, typeLayoutT)
    }

    public open fun <T> writeBytes(
        value: UByte,
        count: Usize,
        typeLayoutT: TypeLayout<T>,
    ) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.writeBytes requires a concrete TypeLayout" }
        val bytes = count.toLong() * typeLayoutT.strideBytes
        if (bytes > 0L) {
            kmNeonMemset(rawAddress, value, bytes)
        }
    }

    public open fun <T> writeVolatile(
        value: T,
        typeLayoutT: TypeLayout<T>,
    ) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.writeVolatile requires a concrete TypeLayout" }
        io.github.kotlinmania.rustlang.core.ptr
            .writeVolatile(this.asPtr(), value, typeLayoutT)
    }

    public open fun <T> writeUnaligned(
        value: T,
        typeLayoutT: TypeLayout<T>,
    ) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.writeUnaligned requires a concrete TypeLayout" }
        io.github.kotlinmania.rustlang.core.ptr
            .writeUnaligned(this.asPtr(), value, typeLayoutT)
    }

    public open fun <T> replace(
        src: T,
        typeLayoutT: TypeLayout<T>,
    ): T {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.replace requires a concrete TypeLayout" }
        return io.github.kotlinmania.rustlang.core.ptr
            .replace(this.asPtr(), src, typeLayoutT)
    }

    public open fun <T> swap(
        with: NonNull,
        typeLayoutT: TypeLayout<T>,
    ) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.swap requires a concrete TypeLayout" }
        io.github.kotlinmania.rustlang.core.ptr
            .swap(this.asPtr(), with.asPtr(), typeLayoutT)
    }

    public open fun alignOffset(align: Usize): Usize {
        if (!align.isPowerOfTwo()) {
            error("align_offset: align is not a power-of-two")
        }
        return io.github.kotlinmania.rustlang.core.ptr
            .alignOffset<UByte>(this.asPtr().castConst(), align, PrimitiveLayouts.U8)
    }

    public open fun isAligned(): Boolean = this.asPtr().isAligned<UByte>(PrimitiveLayouts.U8)

    public open fun isAlignedTo(align: Usize): Boolean = this.asPtr().isAlignedTo(align)

    public open fun castUninit(): NonNull = this.cast()

    public open fun castSlice(len: Usize): NonNull = NonNull.sliceFromRawParts(this, len)

    public override fun clone(): NonNull = NonNull(this.pointer)

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append((this.asPtr()).toString())
            Result.Ok(Unit)
        }

    public open fun fmtPointer(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append((this.asPtr()).toString())
            Result.Ok(Unit)
        }

    public open fun eq(other: NonNull): Boolean = this.asPtr() == other.asPtr()

    public open fun cmp(other: NonNull): Ordering = this.asPtr().rawAddress.cmp(other.asPtr().rawAddress)

    public open fun partialCmp(other: NonNull): Ordering? = this.cmp(other)

    public override fun equals(other: Any?): Boolean =
        other is NonNull && this.pointer == other.pointer

    public override fun hashCode(): Int {
        var state = 0
        state = 31 * state + (this.asPtr()).hashCode()
        return state
    }

    public companion object {
        public fun typeLayout(): TypeLayout<NonNull> =
            object : TypeLayout<NonNull> {
                override val alignBytes: Long = PrimitiveLayouts.CONST_PTR.alignBytes
                override val sizeBytes: Long = PrimitiveLayouts.CONST_PTR.sizeBytes

                override fun readNative(addr: Long): NonNull =
                    NonNull(
                        PrimitiveLayouts.CONST_PTR.readNative(addr),
                    )

                override fun writeNative(
                    addr: Long,
                    value: NonNull,
                ) {
                    PrimitiveLayouts.CONST_PTR.writeNative(addr, value.pointer)
                }

                override fun readBytes(
                    buf: ByteArray,
                    offset: Int,
                ): NonNull =
                    NonNull(
                        PrimitiveLayouts.CONST_PTR.readBytes(buf, offset),
                    )

                override fun writeBytes(
                    buf: ByteArray,
                    offset: Int,
                    value: NonNull,
                ) {
                    PrimitiveLayouts.CONST_PTR.writeBytes(buf, offset, value.pointer)
                }
            }

        public fun withoutProvenance(addr: NonZero<Usize, NonZeroUsizeInner>): NonNull =
            NonNull(ConstPtr(addr.get().toULong().toLong()))

        public fun <T> dangling(typeLayoutT: TypeLayout<T>): NonNull {
            require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.dangling requires a concrete TypeLayout" }
            val align = Alignment.of<T>(typeLayoutT)
            return NonNull.withoutProvenance(align.asNonzeroUsize())
        }

        public fun dangling(): NonNull = NonNull.dangling<UByte>(PrimitiveLayouts.U8)

        public fun withExposedProvenance(addr: NonZero<Usize, NonZeroUsizeInner>): NonNull {
            val ptr = withExposedProvenanceMut(addr.get())
            return NonNull.newUnchecked(ptr)
        }

        public fun newUnchecked(ptr: MutPtr): NonNull =
            NonNull(ConstPtr(ptr.rawAddress, ptr.rawMeta))

        public fun new(ptr: MutPtr): NonNull? =
            if (ptr.rawAddress != 0L) {
                NonNull.newUnchecked(ptr)
            } else {
                null
            }

        /**
         * Zero-copy construction from a typed shared [Ref].
         */
        public fun <T> fromTypedRef(r: Ref<T>): NonNull =
            NonNull(ConstPtr(r.rawAddress))

        /**
         * Zero-copy construction from a typed mutable [MutRef].
         */
        public fun <T> fromTypedMutRef(r: MutRef<T>): NonNull =
            NonNull(ConstPtr(r.rawAddress))

        /**
         * Zero-copy construction from a typed [SliceRef], preserving element length in fat-pointer metadata.
         */
        public fun <T> fromSliceRef(slice: SliceRef<T>): NonNull =
            NonNull(ConstPtr(slice.rawAddress, slice.len.toLong()))

        /**
         * Zero-copy construction from a typed [SliceMut], preserving element length in fat-pointer metadata.
         */
        public fun <T> fromSliceMut(slice: SliceMut<T>): NonNull =
            NonNull(ConstPtr(slice.rawAddress, slice.len.toLong()))

        public fun <T> fromRef(r: T): NonNull =
            NonNull(constPtrFromRustCast(r))

        public fun <T> fromMut(r: T): NonNull {
            val p = mutPtrFromRustCast(r)
            return NonNull(ConstPtr(p.rawAddress, p.rawMeta))
        }

        public fun fromRawParts(
            dataPointer: NonNull,
            metadata: Metadata,
        ): NonNull = NonNull.newUnchecked(MutPtr(dataPointer.rawAddress, metadata.toLong()))

        public fun <T> from(r: T): NonNull = NonNull.fromMut(r)

        public fun <T> fromT(r: T): NonNull = NonNull.fromRef(r)
    }
}

public fun NonNull.castInit(): NonNull = this.cast()

public fun NonNull.Companion.sliceFromRawParts(
    data: NonNull,
    len: Usize,
): NonNull = NonNull.newUnchecked(data.asPtr().castSlice(len))

public fun NonNull.len(): Usize = this.asPtr().len()

public fun NonNull.isEmpty(): Boolean = this.len() == Usize.ZERO

public fun NonNull.asNonNullPtr(): NonNull = this.cast()

public fun NonNull.asMutPtr(): MutPtr = this.asNonNullPtr().asPtr()

public fun <T> NonNull.asUninitSlice(typeLayoutT: TypeLayout<T>): List<MaybeUninit<T>> {
    require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asUninitSlice requires a concrete TypeLayout" }
    return linearSliceView(this.cast().asPtr().castConst(), this.len().toIndex(), MaybeUninit.typeLayout(typeLayoutT))
}

public fun <T> NonNull.asUninitSliceMut(typeLayoutT: TypeLayout<T>): MutableList<MaybeUninit<T>> {
    require(typeLayoutT !is UnresolvedTypeLayout<*>) { "NonNull.asUninitSliceMut requires a concrete TypeLayout" }
    return linearMutSliceView(this.cast().asPtr(), this.len().toIndex(), MaybeUninit.typeLayout(typeLayoutT))
}
