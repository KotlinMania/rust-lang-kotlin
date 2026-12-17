// rust-kotlin: manual
// port-lint: source mem/maybe_uninit.rs
package io.github.kotlinmania.rustlang.core.mem.maybeuninit

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.TrivialClone
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.intrinsics.KmResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmAllocZeroed
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemset
import io.github.kotlinmania.rustlang.core.intrinsics.kmRegisterResourceCleaner
import io.github.kotlinmania.rustlang.core.mem.KmStackFrame
import io.github.kotlinmania.rustlang.core.mem.LinearMutSliceMeta
import io.github.kotlinmania.rustlang.core.mem.LinearSliceView
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.forget
import io.github.kotlinmania.rustlang.core.mem.linearMutSliceView
import io.github.kotlinmania.rustlang.core.mem.linearSliceView
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.option.Option
import io.github.kotlinmania.rustlang.core.panicking.AssertKind
import io.github.kotlinmania.rustlang.core.panicking.assertFailed
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.MutRef
import io.github.kotlinmania.rustlang.core.ptr.Ref
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * A wrapper type to construct uninitialized instances of `T` in real native/linear memory.
 *
 * `MaybeUninit<T>` has identical size and alignment to `T` and holds a non-null native/linear
 * address (`fieldStorage`) plus concrete `layout: TypeLayout<T>` with zero GC heap shadow.
 */
public open class MaybeUninit<T> internal constructor(
    public val fieldStorage: MutPtr,
    public val layout: TypeLayout<T>,
    private var ownedCleaner: KmResourceCleaner? = null,
    @Suppress("unused")
    private val ownerPin: Any? = null,
) : AutoCloseable {
    public constructor(
        fieldStorage: MutPtr,
        layout: TypeLayout<T>,
        ownerPin: Any? = null,
    ) : this(fieldStorage, layout, null, ownerPin)
    init {
        require(layout !is UnresolvedTypeLayout<*>) {
            "MaybeUninit requires a concrete TypeLayout"
        }
        require(fieldStorage.rawAddress != 0L) {
            "MaybeUninit fieldStorage pointer must be non-null"
        }
    }

    public override fun close() {
        ownedCleaner?.cleanNow()
        ownedCleaner = null
    }

    public open fun clone(): MaybeUninit<T> {
        // Bitwise copy of raw bytes without invoking `T.clone()`.
        if (layout.sizeBytes == 0L) {
            return MaybeUninit(fieldStorage, layout)
        }
        val size = layout.sizeBytes
        val align = maxOf(1L, layout.alignBytes)
        val addr = kmAlloc(size, align)
        kmNeonMemcpy(addr, fieldStorage.rawAddress, size)
        val copy = MaybeUninit(MutPtr(addr), layout)
        copy.ownedCleaner = kmRegisterResourceCleaner(copy) { kmDealloc(addr, size, align) }
        return copy
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        f.append("MaybeUninit")
        return Result.Ok(Unit)
    }

    /**
     * Writes `value` into the underlying native/linear memory slot without dropping any prior value.
     */
    public open fun write(value: T): T {
        layout.writeNative(fieldStorage.rawAddress, value)
        return value
    }

    /**
     * Writes `value` into the underlying native/linear memory slot and returns a typed [MutRef].
     */
    public open fun writeMutRef(value: T): MutRef<T> {
        layout.writeNative(fieldStorage.rawAddress, value)
        return MutRef(fieldStorage.rawAddress, layout)
    }

    /**
     * Gets a raw const pointer to the contained storage slot.
     */
    public open fun asPtr(): ConstPtr = ConstPtr(fieldStorage.rawAddress)

    /**
     * Gets a raw mutable pointer to the contained storage slot.
     */
    public open fun asMutPtr(): MutPtr = fieldStorage

    /**
     * Reads the initialized value directly from native/linear memory.
     */
    public open fun assumeInit(): T = layout.readNative(fieldStorage.rawAddress)

    /**
     * Reads a bitwise copy of the initialized value directly from native/linear memory.
     */
    public open fun assumeInitRead(): T = layout.readNative(fieldStorage.rawAddress)

    public open fun assumeInitRead(typeLayoutT: TypeLayout<T>): T {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) {
            "assumeInitRead requires a concrete TypeLayout"
        }
        return typeLayoutT.readNative(fieldStorage.rawAddress)
    }

    /**
     * Drops the contained initialized value in-place.
     */
    public open fun assumeInitDrop() {
        val current = assumeInit()
        when (current) {
            is Drop -> current.drop()
            is AutoCloseable -> current.close()
        }
    }

    public open fun assumeInitDrop(typeLayoutT: TypeLayout<T>) {
        require(typeLayoutT !is UnresolvedTypeLayout<*>) {
            "assumeInitDrop requires a concrete TypeLayout"
        }
        val current = typeLayoutT.readNative(fieldStorage.rawAddress)
        when (current) {
            is Drop -> current.drop()
            is AutoCloseable -> current.close()
        }
    }

    /**
     * Gets the initialized value by reading native/linear memory.
     */
    public open fun assumeInitRef(): T = assumeInit()

    /**
     * Gets a zero-copy typed shared [Ref] to the initialized value.
     */
    public open fun assumeInitRefPtr(): Ref<T> = Ref(fieldStorage.rawAddress, layout)

    /**
     * Gets the initialized value by reading native/linear memory.
     */
    public open fun assumeInitMut(): T = assumeInit()

    /**
     * Gets a zero-copy typed mutable [MutRef] to the initialized value.
     */
    public open fun assumeInitMutRef(): MutRef<T> = MutRef(fieldStorage.rawAddress, layout)

    /**
     * Views the raw bytes of this `MaybeUninit<T>` as a contiguous [SliceRef] of `UByte`.
     */
    public open fun asByteSlice(): SliceRef<UByte> =
        SliceRef(fieldStorage.rawAddress, layout.sizeBytes.toUsize(), PrimitiveLayouts.U8)

    /**
     * Views the raw bytes of this `MaybeUninit<T>` as a contiguous mutable [SliceMut] of `UByte`.
     */
    public open fun asByteSliceMut(): SliceMut<UByte> =
        SliceMut(fieldStorage.rawAddress, layout.sizeBytes.toUsize(), PrimitiveLayouts.U8)

    /**
     * Returns the contents of this `MaybeUninit<T>` as a list of `MaybeUninit<UByte>` views.
     */
    public open fun asBytes(): List<MaybeUninit<UByte>> =
        linearSliceView(
            ConstPtr(fieldStorage.rawAddress),
            layout.sizeBytes.toUsize(),
            MaybeUninit.typeLayout(PrimitiveLayouts.U8),
            ownerPin = this,
        )

    /**
     * Returns the contents of this `MaybeUninit<T>` as a mutable list of `MaybeUninit<UByte>` views.
     */
    public open fun asBytesMut(): MutableList<MaybeUninit<UByte>> =
        linearMutSliceView(
            fieldStorage,
            layout.sizeBytes.toUsize(),
            MaybeUninit.typeLayout(PrimitiveLayouts.U8),
            ownerPin = this,
        )

    public companion object {
        /**
         * Returns the `#[repr(transparent)]` [TypeLayout] for `MaybeUninit<T>`.
         */
        public fun <T> typeLayout(inner: TypeLayout<T>): TypeLayout<MaybeUninit<T>> {
            require(inner !is UnresolvedTypeLayout<*>) {
                "MaybeUninit.typeLayout requires a concrete TypeLayout"
            }
            return object : MaybeUninitLayoutView<T> {
                override val innerLayout: TypeLayout<T> = inner

                override val sizeBytes: Long
                    get() = inner.sizeBytes

                override val alignBytes: Long
                    get() = inner.alignBytes

                override fun readNative(addr: Long): MaybeUninit<T> =
                    MaybeUninit(MutPtr(addr), inner)

                override fun writeNative(
                    addr: Long,
                    value: MaybeUninit<T>,
                ) {
                    val bytes = inner.sizeBytes
                    if (bytes > 0L && addr != value.fieldStorage.rawAddress) {
                        kmNeonMemcpy(addr, value.fieldStorage.rawAddress, bytes)
                    }
                }
            }
        }

        /**
         * Creates a new `MaybeUninit<T>` initialized with `value` in native/linear memory.
         */
        public fun <T> new(
            value: T,
            typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
        ): MaybeUninit<T> {
            val slot = uninit(typeLayoutT)
            slot.write(value)
            return slot
        }

        /**
         * Creates a new `MaybeUninit<T>` in an uninitialized state in native/linear memory.
         */
        public fun <T> uninit(typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout()): MaybeUninit<T> {
            require(typeLayoutT !is UnresolvedTypeLayout<*>) {
                "MaybeUninit.uninit requires a concrete TypeLayout"
            }
            val align = maxOf(1L, typeLayoutT.alignBytes)
            if (typeLayoutT.sizeBytes == 0L) {
                return MaybeUninit(MutPtr(align), typeLayoutT)
            }
            val size = typeLayoutT.sizeBytes
            val addr = kmAlloc(size, align)
            val cell = MaybeUninit(MutPtr(addr), typeLayoutT)
            cell.ownedCleaner = kmRegisterResourceCleaner(cell) { kmDealloc(addr, size, align) }
            return cell
        }

        /**
         * Creates a new `MaybeUninit<T>` with all backing bytes zeroed in native/linear memory.
         */
        public fun <T> zeroed(typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout()): MaybeUninit<T> {
            require(typeLayoutT !is UnresolvedTypeLayout<*>) {
                "MaybeUninit.zeroed requires a concrete TypeLayout"
            }
            val align = maxOf(1L, typeLayoutT.alignBytes)
            if (typeLayoutT.sizeBytes == 0L) {
                return MaybeUninit(MutPtr(align), typeLayoutT)
            }
            val size = typeLayoutT.sizeBytes
            val addr = kmAllocZeroed(size, align)
            val cell = MaybeUninit(MutPtr(addr), typeLayoutT)
            cell.ownedCleaner = kmRegisterResourceCleaner(cell) { kmDealloc(addr, size, align) }
            return cell
        }

        /**
         * Zero-copy projection over an existing mutable pointer and concrete [TypeLayout].
         */
        public fun <T> fromMutPtr(
            ptr: MutPtr,
            layout: TypeLayout<T>,
            ownerPin: Any? = null,
        ): MaybeUninit<T> = MaybeUninit(ptr, layout, ownerPin)

        /**
         * Allocates an uninitialized [MaybeUninit] slot inside a LIFO [KmStackFrame].
         */
        public fun <T> allocUninitIn(
            frame: KmStackFrame,
            layout: TypeLayout<T>,
        ): MaybeUninit<T> {
            require(layout !is UnresolvedTypeLayout<*>) {
                "MaybeUninit.allocUninitIn requires a concrete TypeLayout"
            }
            val ptr = frame.allocUninit(layout)
            return MaybeUninit(ptr, layout)
        }

        /**
         * Allocates a zero-initialized [MaybeUninit] slot inside a LIFO [KmStackFrame].
         */
        public fun <T> allocZeroedIn(
            frame: KmStackFrame,
            layout: TypeLayout<T>,
        ): MaybeUninit<T> {
            require(layout !is UnresolvedTypeLayout<*>) {
                "MaybeUninit.allocZeroedIn requires a concrete TypeLayout"
            }
            val ptr = frame.allocUninit(layout)
            if (layout.sizeBytes > 0L) {
                kmNeonMemset(ptr.rawAddress, 0u, layout.sizeBytes)
            }
            return MaybeUninit(ptr, layout)
        }

        /**
         * Allocates an initialized [MaybeUninit] slot inside a LIFO [KmStackFrame].
         */
        public fun <T> allocIn(
            frame: KmStackFrame,
            value: T,
            layout: TypeLayout<T>,
        ): MaybeUninit<T> {
            val slot = allocUninitIn(frame, layout)
            slot.write(value)
            return slot
        }

        /**
         * Allocates a contiguous uninitialized slice of `count` elements inside a [KmStackFrame].
         */
        public fun <T> allocSliceUninitIn(
            frame: KmStackFrame,
            count: Int,
            layout: TypeLayout<T>,
        ): SliceMut<MaybeUninit<T>> {
            require(layout !is UnresolvedTypeLayout<*>) {
                "MaybeUninit.allocSliceUninitIn requires a concrete TypeLayout"
            }
            require(count >= 0) { "allocSliceUninitIn count must be >= 0, got $count" }
            val totalBytes = count.toLong() * layout.strideBytes
            val ptr = frame.allocRaw(totalBytes, maxOf(1L, layout.alignBytes))
            return SliceMut(ptr.rawAddress, count.toUsize(), typeLayout(layout))
        }

        /**
         * Allocates a contiguous zeroed slice of `count` elements inside a [KmStackFrame].
         */
        public fun <T> allocSliceZeroedIn(
            frame: KmStackFrame,
            count: Int,
            layout: TypeLayout<T>,
        ): SliceMut<MaybeUninit<T>> {
            val slice = allocSliceUninitIn(frame, count, layout)
            if (slice.byteLength > 0L) {
                kmNeonMemset(slice.rawAddress, 0u, slice.byteLength)
            }
            return slice
        }

        /**
         * Extracts the values from a list of `MaybeUninit<T>` containers.
         */
        public fun <T> arrayAssumeInit(
            array: List<MaybeUninit<T>>,
            n: Int = 0,
        ): List<T> {
            if (n > 0) {
                require(array.size == n) { "arrayAssumeInit length mismatch: expected $n, got ${array.size}" }
            }
            return array.map { it.assumeInit() }
        }

        /**
         * Zero-copy conversion from a typed [Ref] to a [MaybeUninit] viewing the same address.
         */
        public fun <T> fromTypedRef(r: Ref<T>): MaybeUninit<T> =
            MaybeUninit(MutPtr(r.rawAddress), r.layout)

        /**
         * Converts `T` into an initialized `MaybeUninit<T>` in native/linear memory.
         */
        public fun <T> fromRef(
            r: T,
            typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
        ): MaybeUninit<T> = MaybeUninit.new(r, typeLayoutT)
    }
}

/**
 * Copies contiguous native/linear-memory elements from [src] into this uninitialized slice via
 * `kmNeonMemcpy`, returning a zero-copy initialized [SliceMut].
 */
public fun <T> SliceMut<MaybeUninit<T>>.writeCopyOfSlice(src: SliceRef<T>): SliceMut<T> {
    require(len == src.len) { "writeCopyOfSlice length mismatch: dst=$len, src=${src.len}" }
    val bytes = src.byteLength
    if (bytes > 0L && rawAddress != src.rawAddress) {
        kmNeonMemcpy(rawAddress, src.rawAddress, bytes)
    }
    return SliceMut(rawAddress, len, src.elementLayout)
}

/**
 * Fills every slot in this uninitialized slice with [value], returning a zero-copy initialized [SliceMut].
 */
public fun <T> SliceMut<MaybeUninit<T>>.writeFilled(
    value: T,
    elemLayout: TypeLayout<T>,
): SliceMut<T> {
    require(elemLayout !is UnresolvedTypeLayout<*>) { "writeFilled requires a concrete TypeLayout" }
    val out = SliceMut(rawAddress, len, elemLayout)
    if (len > Usize.ZERO) {
        if (value is UByte && elemLayout.sizeBytes == 1L && elemLayout.strideBytes == 1L) {
            kmNeonMemset(rawAddress, value, len.toLong())
        } else if (value is Byte && elemLayout.sizeBytes == 1L && elemLayout.strideBytes == 1L) {
            kmNeonMemset(rawAddress, value.toUByte(), len.toLong())
        } else {
            val stride = elemLayout.strideBytes
            var i = 0L
            val n = len.toLong()
            while (i < n) {
                elemLayout.writeNative(rawAddress + i * stride, value)
                i += 1L
            }
        }
    }
    return out
}

/**
 * Zero-copy O(1) cast from `&[MaybeUninit<T>]` to `&[T]`.
 */
public fun <T> SliceRef<MaybeUninit<T>>.sliceAssumeInitRef(elemLayout: TypeLayout<T>): SliceRef<T> {
    require(elemLayout !is UnresolvedTypeLayout<*>) { "sliceAssumeInitRef requires a concrete TypeLayout" }
    return SliceRef(rawAddress, len, elemLayout)
}

/**
 * Zero-copy O(1) cast from `&mut [MaybeUninit<T>]` to `&mut [T]`.
 */
public fun <T> SliceMut<MaybeUninit<T>>.sliceAssumeInitMut(elemLayout: TypeLayout<T>): SliceMut<T> {
    require(elemLayout !is UnresolvedTypeLayout<*>) { "sliceAssumeInitMut requires a concrete TypeLayout" }
    return SliceMut(rawAddress, len, elemLayout)
}

/**
 * Zero-copy O(1) view of `&[MaybeUninit<T>]` as contiguous raw bytes.
 */
public fun <T> SliceRef<MaybeUninit<T>>.asByteSlice(): SliceRef<UByte> =
    SliceRef(rawAddress, byteLength.toUsize(), PrimitiveLayouts.U8)

/**
 * Zero-copy O(1) view of `&mut [MaybeUninit<T>]` as contiguous mutable raw bytes.
 */
public fun <T> SliceMut<MaybeUninit<T>>.asByteSliceMut(): SliceMut<UByte> =
    SliceMut(rawAddress, byteLength.toUsize(), PrimitiveLayouts.U8)

public fun <T> MutableList<MaybeUninit<T>>.writeCopyOfSlice(src: List<T>): MutableList<T> {
    require(this.size == src.size) { "destination and source slices have different lengths" }
    for (i in src.indices) {
        this[i].write(src[i])
    }
    return this.assumeInitMut()
}

public fun <T> MutableList<MaybeUninit<T>>.writeCloneOfSlice(src: List<T>): MutableList<T> {
    if (this.size != src.size) {
        assertFailed(AssertKind.Eq, this.size, src.size, Option.Some("destination and source slices have different lengths"))
    }
    val len = this.size
    val guard = Guard(slice = this, initialized = 0)
    for (i in 0 until len) {
        guard.slice[i].write(src[i].clone())
        guard.initialized += 1
    }
    forget(guard)
    return this.assumeInitMut()
}

public fun <T> MutableList<MaybeUninit<T>>.writeFilled(value: T): MutableList<T> {
    this.specFill(value)
    return this.assumeInitMut()
}

public fun <T> MutableList<MaybeUninit<T>>.writeWith(f: (Int) -> T): MutableList<T> {
    val guard = Guard(slice = this, initialized = 0)
    for ((idx, element) in guard.slice.withIndex()) {
        element.write(f(idx))
        guard.initialized += 1
    }
    forget(guard)
    return this.assumeInitMut()
}

public fun <T> MutableList<MaybeUninit<T>>.writeDefault(defaultTFn: () -> T): MutableList<T> {
    for (i in this.indices) {
        this[i].write(defaultTFn())
    }
    return this.assumeInitMut()
}

internal interface MaybeUninitLayoutView<T> : TypeLayout<MaybeUninit<T>> {
    val innerLayout: TypeLayout<T>
}

@Suppress("UNCHECKED_CAST")
private fun <T> resolveElementLayout(
    explicit: TypeLayout<T>,
    nativeElementLayout: TypeLayout<*>,
): TypeLayout<T> =
    if (explicit !is NativeHandleTypeLayout<*> && explicit !is UnresolvedTypeLayout<*>) {
        explicit
    } else {
        nativeElementLayout as TypeLayout<T>
    }

@Suppress("UNCHECKED_CAST")
private fun <T> resolveMaybeUninitInnerLayoutOrNull(
    explicit: TypeLayout<T>?,
    nativeElementLayout: TypeLayout<*>,
): TypeLayout<T>? {
    if (explicit != null && explicit !is NativeHandleTypeLayout<*> && explicit !is UnresolvedTypeLayout<*>) {
        return explicit
    }
    return (nativeElementLayout as? MaybeUninitLayoutView<*>)?.innerLayout as? TypeLayout<T>
}

public fun <T> sliceAsMaybeUninit(
    slice: List<T>,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): List<MaybeUninit<T>> {
    if (slice is LinearSliceView<*>) {
        val elemLayout = resolveElementLayout(typeLayoutT, slice.elementLayout)
        return linearSliceView(slice.pointer, slice.size.toUsize(), MaybeUninit.typeLayout(elemLayout), ownerPin = slice.ownerPin)
    }
    if (slice is LinearMutSliceMeta) {
        val elemLayout = resolveElementLayout(typeLayoutT, slice.elementLayout)
        return linearSliceView(slice.pointer.asConstPtr(), slice.sliceSize.toUsize(), MaybeUninit.typeLayout(elemLayout), ownerPin = slice.ownerPin)
    }
    return object : AbstractList<MaybeUninit<T>>() {
        override val size: Int get() = slice.size

        override fun get(index: Int): MaybeUninit<T> = MaybeUninit.new(slice[index], typeLayoutT)
    }
}

public fun <T> sliceAsMaybeUninitMut(
    slice: MutableList<T>,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): MutableList<MaybeUninit<T>> {
    if (slice is LinearMutSliceMeta) {
        val elemLayout = resolveElementLayout(typeLayoutT, slice.elementLayout)
        return linearMutSliceView(slice.pointer, slice.sliceSize.toUsize(), MaybeUninit.typeLayout(elemLayout), ownerPin = slice.ownerPin)
    }
    return object : AbstractMutableList<MaybeUninit<T>>() {
        override val size: Int get() = slice.size

        override fun get(index: Int): MaybeUninit<T> {
            val base = MaybeUninit.new(slice[index], typeLayoutT)
            return object : MaybeUninit<T>(base.fieldStorage, typeLayoutT, ownerPin = base) {
                override fun write(value: T): T {
                    super.write(value)
                    slice[index] = value
                    return value
                }
            }
        }

        override fun set(
            index: Int,
            element: MaybeUninit<T>,
        ): MaybeUninit<T> {
            val prev = MaybeUninit.new(slice[index], typeLayoutT)
            slice[index] = element.assumeInit()
            return prev
        }

        override fun add(
            index: Int,
            element: MaybeUninit<T>,
        ): Unit = throw UnsupportedOperationException("slice length is fixed")

        override fun removeAt(index: Int): MaybeUninit<T> =
            throw UnsupportedOperationException("slice length is fixed")
    }
}

public fun <T, I> MutableList<MaybeUninit<T>>.writeIter(it: I): Pair<MutableList<T>, MutableList<MaybeUninit<T>>> where I : Iterable<T> {
    val iter = it.iterator()
    val guard = Guard(slice = this, initialized = 0)
    var idx = 0
    while (idx < guard.slice.size && iter.hasNext()) {
        guard.slice[idx].write(iter.next())
        guard.initialized += 1
        idx += 1
    }
    val initializedLen = guard.initialized
    forget(guard)
    val initted = this.subList(0, initializedLen)
    val remainder = this.subList(initializedLen, this.size)
    return Pair(initted.assumeInitMut(), remainder)
}

public fun <T> List<MaybeUninit<T>>.assumeInitDrop() {
    for (elem in this) {
        elem.assumeInitDrop()
    }
}

public fun <T> List<MaybeUninit<T>>.assumeInitRef(): List<T> {
    if (this is LinearSliceView<*>) {
        val innerLayout = resolveMaybeUninitInnerLayoutOrNull<T>(null, this.elementLayout)
        if (innerLayout != null) {
            return linearSliceView(this.pointer, this.size.toUsize(), innerLayout, ownerPin = this.ownerPin)
        }
    }
    if (this is LinearMutSliceMeta) {
        val innerLayout = resolveMaybeUninitInnerLayoutOrNull<T>(null, this.elementLayout)
        if (innerLayout != null) {
            return linearSliceView(this.pointer.asConstPtr(), this.sliceSize.toUsize(), innerLayout, ownerPin = this.ownerPin)
        }
    }
    return this.map { it.assumeInit() }
}

public fun <T> List<MaybeUninit<T>>.assumeInitRef(typeLayoutT: TypeLayout<T>): List<T> {
    require(typeLayoutT !is UnresolvedTypeLayout<*>) { "assumeInitRef requires a concrete TypeLayout" }
    if (this is LinearSliceView<*>) {
        return linearSliceView(this.pointer, this.size.toUsize(), typeLayoutT, ownerPin = this.ownerPin)
    }
    if (this is LinearMutSliceMeta) {
        return linearSliceView(this.pointer.asConstPtr(), this.sliceSize.toUsize(), typeLayoutT, ownerPin = this.ownerPin)
    }
    return this.map { typeLayoutT.readNative(it.fieldStorage.rawAddress) }
}

public fun <T> List<MaybeUninit<T>>.assumeInitMut(): MutableList<T> {
    if (this is LinearMutSliceMeta) {
        val innerLayout = resolveMaybeUninitInnerLayoutOrNull<T>(null, this.elementLayout)
        if (innerLayout != null) {
            return linearMutSliceView(this.pointer, this.sliceSize.toUsize(), innerLayout, ownerPin = this.ownerPin)
        }
    }
    val backing = this
    return object : AbstractMutableList<T>() {
        override val size: Int get() = backing.size

        override fun get(index: Int): T = backing[index].assumeInit()

        override fun set(
            index: Int,
            element: T,
        ): T {
            val prev = backing[index].assumeInit()
            backing[index].write(element)
            return prev
        }

        override fun add(
            index: Int,
            element: T,
        ): Unit = throw UnsupportedOperationException("Rust slice assumeInitMut has fixed length")

        override fun removeAt(index: Int): T =
            throw UnsupportedOperationException("Rust slice assumeInitMut has fixed length")
    }
}

public fun <T> List<MaybeUninit<T>>.assumeInitMut(typeLayoutT: TypeLayout<T>): MutableList<T> {
    require(typeLayoutT !is UnresolvedTypeLayout<*>) { "assumeInitMut requires a concrete TypeLayout" }
    if (this is LinearMutSliceMeta) {
        return linearMutSliceView(this.pointer, this.sliceSize.toUsize(), typeLayoutT, ownerPin = this.ownerPin)
    }
    val backing = this
    return object : AbstractMutableList<T>() {
        override val size: Int get() = backing.size

        override fun get(index: Int): T = typeLayoutT.readNative(backing[index].fieldStorage.rawAddress)

        override fun set(
            index: Int,
            element: T,
        ): T {
            val addr = backing[index].fieldStorage.rawAddress
            val prev = typeLayoutT.readNative(addr)
            typeLayoutT.writeNative(addr, element)
            return prev
        }

        override fun add(
            index: Int,
            element: T,
        ): Unit = throw UnsupportedOperationException("Rust slice assumeInitMut has fixed length")

        override fun removeAt(index: Int): T =
            throw UnsupportedOperationException("Rust slice assumeInitMut has fixed length")
    }
}

public fun <T> MaybeUninit<List<T>>.transpose(
    n: Int = 0,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): List<MaybeUninit<T>> {
    require(typeLayoutT !is UnresolvedTypeLayout<*>) { "transpose requires a concrete TypeLayout" }
    val elems = this.assumeInit()
    if (n > 0) {
        require(elems.size == n) { "transpose length mismatch: expected $n, got ${elems.size}" }
    }
    return elems.map { MaybeUninit.new(it, typeLayoutT) }
}

public fun <T> List<MaybeUninit<T>>.transpose(
    n: Int = 0,
    typeLayoutList: TypeLayout<List<T>> = NativeHandleTypeLayout(),
): MaybeUninit<List<T>> {
    require(typeLayoutList !is UnresolvedTypeLayout<*>) { "transpose requires a concrete TypeLayout" }
    if (n > 0) {
        require(this.size == n) { "transpose length mismatch: expected $n, got ${this.size}" }
    }
    return MaybeUninit.new(this.map { it.assumeInit() }, typeLayoutList)
}

internal open class Guard<T>(
    public var slice: MutableList<MaybeUninit<T>>,
    public var initialized: Int,
) : AutoCloseable {
    override fun close() {
        this.drop()
    }

    public open fun drop() {
        val initializedPart = this.slice.subList(0, this.initialized)
        initializedPart.assumeInitDrop()
    }

    public companion object
}

public interface SpecFill<T> {
    public fun specFill(value: T)
}

public fun <T> MutableList<MaybeUninit<T>>.specFill(
    value: T,
    cloneTFn: (T) -> T = { it },
) {
    val guard = Guard(slice = this, initialized = 0)
    if (guard.slice.isNotEmpty()) {
        val last = guard.slice.last()
        val elems = guard.slice.subList(0, guard.slice.size - 1)
        for (el in elems) {
            el.write(cloneTFn(value))
            guard.initialized += 1
        }
        last.write(value)
    }
    forget(guard)
}

public fun <T : TrivialClone<*>> MutableList<MaybeUninit<T>>.specFill(value: T) {
    for (i in this.indices) {
        this[i].write(value)
    }
}
