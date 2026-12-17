// rust-kotlin: manual
// port-lint: source boxed.rs
package io.github.kotlinmania.rustlang.alloc.boxed

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.alloc.handleAllocError
import io.github.kotlinmania.rustlang.alloc.vec.OwningNativeTypeLayout
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.isTrivialCopyLayout
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.alloc.AllocError
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.alloc.StaticAllocator
import io.github.kotlinmania.rustlang.core.alloc.layout.Layout
import io.github.kotlinmania.rustlang.core.borrow.Borrow
import io.github.kotlinmania.rustlang.core.borrow.BorrowMut
import io.github.kotlinmania.rustlang.core.clone.CloneToUninit
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.convert.AsMut
import io.github.kotlinmania.rustlang.core.convert.AsRef
import io.github.kotlinmania.rustlang.core.intrinsics.KmForgettableResource
import io.github.kotlinmania.rustlang.core.intrinsics.KmResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmRegisterResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU64
import io.github.kotlinmania.rustlang.core.mem.FieldSpec
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.ReprKind
import io.github.kotlinmania.rustlang.core.mem.StructLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.alignOf
import io.github.kotlinmania.rustlang.core.mem.forget
import io.github.kotlinmania.rustlang.core.mem.kmCompareValues
import io.github.kotlinmania.rustlang.core.mem.kmPartialCompareValues
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.sizeOf
import io.github.kotlinmania.rustlang.core.ops.deref.DerefPure
import io.github.kotlinmania.rustlang.core.ops.deref.LegacyReceiver
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.pin.Pin
import io.github.kotlinmania.rustlang.core.pin.PinSafePointer
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.MutRef
import io.github.kotlinmania.rustlang.core.ptr.Ref
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

private fun <T> requireBoxLayout(typeLayoutT: TypeLayout<T>): TypeLayout<T> {
    require(typeLayoutT !is UnresolvedTypeLayout) {
        "Box requires a concrete TypeLayout<T> (UnresolvedTypeLayout is forbidden)"
    }
    return typeLayoutT
}

private fun runtimeBoxLayout(typeLayoutT: TypeLayout<*>): Layout =
    Layout.fromSizeAlignUnchecked(typeLayoutT.strideBytes.toUsize(), typeLayoutT.alignBytes.toUsize())

internal class NativeMaybeUninitLayout<T>(
    public val innerLayout: TypeLayout<T>,
) : TypeLayout<MaybeUninit<T>> {
    init {
        requireBoxLayout(innerLayout)
    }

    override val sizeBytes: Long
        get() = innerLayout.sizeBytes

    override val alignBytes: Long
        get() = innerLayout.alignBytes

    fun readNativePinned(
        addr: Long,
        ownerPin: Any?,
    ): MaybeUninit<T> = MaybeUninit.fromMutPtr(MutPtr(addr), innerLayout, ownerPin)

    override fun readNative(addr: Long): MaybeUninit<T> = readNativePinned(addr, null)

    override fun writeNative(
        addr: Long,
        value: MaybeUninit<T>,
    ) {
        val bytes = innerLayout.sizeBytes
        if (bytes > 0L) {
            kmNeonMemcpy(addr, value.asPtr().rawAddress, bytes)
        }
    }
}

internal class NativeSliceLayout<T>(
    public val elemLayout: TypeLayout<T>,
    public val len: Usize,
) : TypeLayout<List<T>> {
    init {
        requireBoxLayout(elemLayout)
    }

    override val sizeBytes: Long
        get() = len.toLong() * elemLayout.strideBytes

    override val alignBytes: Long
        get() = elemLayout.alignBytes

    override fun readNative(addr: Long): List<T> {
        if (len == Usize.ZERO) return emptyList()
        val stride = elemLayout.strideBytes
        return List(len.toIndex()) { idx ->
            elemLayout.readNative(addr + idx.toLong() * stride)
        }
    }

    override fun writeNative(
        addr: Long,
        value: List<T>,
    ) {
        val stride = elemLayout.strideBytes
        val count = minOf(len.toIndex(), value.size)
        for (idx in 0 until count) {
            elemLayout.writeNative(addr + idx.toLong() * stride, value[idx])
        }
    }
}

internal class NativeUninitSliceLayout<T>(
    public val elemLayout: TypeLayout<T>,
    public val len: Usize,
) : TypeLayout<List<MaybeUninit<T>>> {
    init {
        requireBoxLayout(elemLayout)
    }

    override val sizeBytes: Long
        get() = len.toLong() * elemLayout.strideBytes

    override val alignBytes: Long
        get() = elemLayout.alignBytes

    fun readNativePinned(
        addr: Long,
        ownerPin: Any?,
    ): List<MaybeUninit<T>> {
        if (len == Usize.ZERO) return emptyList()
        val stride = elemLayout.strideBytes
        return List(len.toIndex()) { idx ->
            MaybeUninit.fromMutPtr(MutPtr(addr + idx.toLong() * stride), elemLayout, ownerPin)
        }
    }

    override fun readNative(addr: Long): List<MaybeUninit<T>> = readNativePinned(addr, null)

    override fun writeNative(
        addr: Long,
        value: List<MaybeUninit<T>>,
    ) {
        val stride = elemLayout.strideBytes
        val bytes = elemLayout.sizeBytes
        val count = minOf(len.toIndex(), value.size)
        if (bytes > 0L) {
            for (idx in 0 until count) {
                kmNeonMemcpy(addr + idx.toLong() * stride, value[idx].asPtr().rawAddress, bytes)
            }
        }
    }
}

/**
 * An internal wrapper for the pointer + `PhantomData` inside a `Box`.
 */
public open class BoxRaw<T>(
    public var pointer: NonNull,
) {
    public open fun <U> cast(): BoxRaw<U> = BoxRaw(pointer = this.pointer.cast())

    public open fun asNonNullPtr(): NonNull = this.pointer

    public open fun asPtr(): MutPtr = this.pointer.asPtr()

    public open fun clone(): BoxRaw<T> = BoxRaw(this.pointer)

    public companion object {
        public fun <T> newUnchecked(ptr: MutPtr): BoxRaw<T> =
            BoxRaw(pointer = NonNull.newUnchecked(ptr))

        public fun <T> dangling(): BoxRaw<T> = BoxRaw(pointer = NonNull.dangling())
    }
}

public fun <T> fromNonNullT(value: BoxRaw<T>): NonNull = value.asNonNullPtr()

internal class BoxAllocState<A : Allocator>(
    var addr: Long,
    var layout: Layout,
    var alloc: A,
    var owned: Boolean,
) {
    fun deallocIfOwned() {
        val currentAddr = addr
        val currentLayout = layout
        if (owned && currentAddr != 0L && currentLayout.size() != Usize.ZERO) {
            owned = false
            addr = 0L
            alloc.deallocate(NonNull.newUnchecked(MutPtr(currentAddr)), currentLayout)
        } else {
            owned = false
            addr = 0L
        }
    }
}

private fun <T, U, A : Allocator> reuseAllocationAs(
    allocation: Box<MaybeUninit<T>, A>,
    value: U,
    typeLayoutU: TypeLayout<U>,
): Box<U, A> {
    val resolvedU = requireBoxLayout(typeLayoutU)
    val raw = allocation.field0.cast<U>()
    val alloc = allocation.field1
    val layout = allocation.allocState.layout
    val owned = allocation.allocState.owned
    if (resolvedU.sizeBytes > 0L) {
        val addr = raw.asPtr().rawAddress
        check(addr != 0L) { "Cannot reuse null Box allocation" }
        resolvedU.writeNative(addr, value)
    } else {
        resolvedU.writeNative(raw.asPtr().rawAddress, value)
    }
    allocation.disarmCleaner()
    return Box(
        field0 = raw,
        field1 = alloc,
        valueLayout = layout,
        typeLayoutArg = resolvedU,
        ownedNative = owned,
    )
}

private fun orderingFromCmpInt(cmp: Int): Ordering =
    when {
        cmp < 0 -> Ordering.Less
        cmp > 0 -> Ordering.Greater
        else -> Ordering.Equal
    }

/**
 * A pointer type that uniquely owns a native heap allocation of type `T`.
 *
 * 100% backed by real allocator memory (`Allocator` + `TypeLayout<T>`).
 */
public open class Box<T, A : Allocator> internal constructor(
    public var field0: BoxRaw<T>,
    public var field1: A,
    valueLayout: Layout,
    typeLayoutArg: TypeLayout<T>,
    ownedNative: Boolean,
) : DerefPure,
    LegacyReceiver,
    PinSafePointer,
    Borrow<T>,
    BorrowMut<T>,
    AsRef<T>,
    AsMut<T>,
    Drop,
    KmForgettableResource {
    public val typeLayout: TypeLayout<T> = requireBoxLayout(typeLayoutArg)

    internal val allocState: BoxAllocState<A> =
        BoxAllocState(
            addr = field0.asPtr().rawAddress,
            layout = valueLayout,
            alloc = field1,
            owned = ownedNative,
        )

    internal val cleaner: KmResourceCleaner =
        allocState.let { state ->
            kmRegisterResourceCleaner(this) { state.deallocIfOwned() }
        }

    public constructor(
        field0: BoxRaw<T>,
        field1: A,
        typeLayoutT: TypeLayout<T>,
    ) : this(
        field0 = field0,
        field1 = field1,
        valueLayout = runtimeBoxLayout(requireBoxLayout(typeLayoutT)),
        typeLayoutArg = requireBoxLayout(typeLayoutT),
        ownedNative = typeLayoutT.sizeBytes > 0L && field0.asPtr().rawAddress != 0L,
    )

    internal fun readValue(): T {
        val addr = this.field0.asPtr().rawAddress
        val layout = this.typeLayout
        if (layout is NativeMaybeUninitLayout<*>) {
            @Suppress("UNCHECKED_CAST")
            return layout.readNativePinned(addr, this) as T
        }
        if (layout is NativeUninitSliceLayout<*>) {
            @Suppress("UNCHECKED_CAST")
            return layout.readNativePinned(addr, this) as T
        }
        if (layout.sizeBytes > 0L) {
            check(addr != 0L) { "Attempted to dereference null Box pointer" }
        }
        return layout.readNative(addr)
    }

    internal fun writeValue(v: T) {
        val addr = this.field0.asPtr().rawAddress
        val layout = this.typeLayout
        if (layout.sizeBytes > 0L) {
            check(addr != 0L) { "Attempted to write to null Box pointer" }
        }
        if (layout is NativeHandleTypeLayout<*>) {
            layout.releaseAt(addr)
        }
        layout.writeNative(addr, v)
    }

    internal fun readOwnedValue(): T {
        val addr = this.field0.asPtr().rawAddress
        val layout = this.typeLayout
        if (layout is OwningNativeTypeLayout<*>) {
            @Suppress("UNCHECKED_CAST")
            return layout.readOwnedNative(addr) as T
        }
        return this.readValue()
    }

    public open fun asRefPtr(): Ref<T> = Ref(this.field0.asPtr().rawAddress, this.typeLayout)

    public open fun asMutRefPtr(): MutRef<T> = MutRef(this.field0.asPtr().rawAddress, this.typeLayout)

    public override fun close() {
        this.drop()
    }

    public override fun disarmCleaner() {
        this.allocState.owned = false
        this.cleaner.disarm()
    }

    public override fun drop() {
        val layout = this.typeLayout
        val addr = this.allocState.addr
        val wasOwned = this.allocState.owned
        if (wasOwned && layout !is NativeMaybeUninitLayout<*> && layout !is NativeUninitSliceLayout<*>) {
            if (!isTrivialCopyLayout(layout)) {
                if (layout is NativeSliceLayout<*>) {
                    val elemLayout = layout.elemLayout
                    if (!isTrivialCopyLayout(elemLayout)) {
                        val stride = elemLayout.strideBytes
                        for (i in 0 until layout.len.toCount()) {
                            val elemAddr = addr + i.toLong() * stride
                            val elem = elemLayout.readNative(elemAddr)
                            if (elem is Drop) {
                                elem.drop()
                            }
                            if (elemLayout is NativeHandleTypeLayout<*>) {
                                elemLayout.releaseAt(elemAddr)
                            }
                        }
                    }
                } else if (layout is OwningNativeTypeLayout<*>) {
                    layout.dropAtNative(addr)
                } else {
                    val v = layout.readNative(addr)
                    if (v is Drop) {
                        v.drop()
                    }
                    if (layout is NativeHandleTypeLayout<*>) {
                        layout.releaseAt(addr)
                    }
                }
            }
        }
        this.allocState.deallocIfOwned()
        this.cleaner.disarm()
    }

    public open fun clone(): Box<T, A> = Box.newIn(this.readValue(), this.field1, this.typeLayout)

    public open fun cloneFrom(source: Box<T, A>) {
        this.writeValue(source.readValue())
    }

    public open fun eq(other: Box<T, A>): Boolean = this.readValue() == other.readValue()

    public open fun ne(other: Box<T, A>): Boolean = !this.eq(other)

    public open fun partialCmp(other: Box<T, A>): Ordering? =
        kmPartialCompareValues(this.readValue(), other.readValue())?.let(::orderingFromCmpInt)

    public open fun lt(other: Box<T, A>): Boolean = this.partialCmp(other) == Ordering.Less

    public open fun le(other: Box<T, A>): Boolean =
        when (this.partialCmp(other)) {
            Ordering.Less, Ordering.Equal -> true
            else -> false
        }

    public open fun ge(other: Box<T, A>): Boolean =
        when (this.partialCmp(other)) {
            Ordering.Greater, Ordering.Equal -> true
            else -> false
        }

    public open fun gt(other: Box<T, A>): Boolean = this.partialCmp(other) == Ordering.Greater

    public open fun cmp(other: Box<T, A>): Ordering =
        orderingFromCmpInt(kmCompareValues(this.readValue(), other.readValue()))

    public override fun equals(other: Any?): Boolean =
        other is Box<*, *> && this.readValue() == other.readValue()

    public override fun hashCode(): Int = this.readValue()?.hashCode() ?: 0

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.readValue().toString())
            Result.Ok(Unit)
        }

    public open fun fmtDebug(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.readValue().toString())
            Result.Ok(Unit)
        }

    public open fun fmtPointer(f: StringBuilder): Result<Unit, Unit> {
        val ptr: ConstPtr = Box.asPtr(this)
        return run {
            f.append(ptr.toString())
            Result.Ok(Unit)
        }
    }

    public open fun deref(): T = this.readValue()

    public open fun derefMut(): T = this.readValue()

    public override fun borrow(): T = this.readValue()

    public override fun borrowMut(): T = this.readValue()

    public override fun asRef(): T = this.readValue()

    public override fun asMut(): T = this.readValue()

    public companion object {
        public val STRUCT_LAYOUT: StructLayout =
            StructLayout.compute(
                name = "Box",
                fields = listOf(FieldSpec("ptr", 8L, 8L)),
                repr = ReprKind.TRANSPARENT,
            )

        public fun <T> typeLayout(elemLayout: TypeLayout<T>): TypeLayout<Box<T, Global>> {
            val resolved = requireBoxLayout(elemLayout)
            return object : OwningNativeTypeLayout<Box<T, Global>> {
                override val sizeBytes: Long
                    get() = STRUCT_LAYOUT.sizeBytes

                override val alignBytes: Long
                    get() = STRUCT_LAYOUT.alignBytes

                override fun readNative(addr: Long): Box<T, Global> =
                    readOwnedNative(addr).also { it.disarmCleaner() }

                override fun readOwnedNative(addr: Long): Box<T, Global> =
                    Box.fromRaw(MutPtr(kmLoadU64(addr).toLong()), resolved)

                override fun writeNative(
                    addr: Long,
                    value: Box<T, Global>,
                ) {
                    val raw = Box.intoRaw(value)
                    kmStoreU64(addr, raw.rawAddress.toULong())
                }

                override fun dropAtNative(addr: Long) {
                    readOwnedNative(addr).drop()
                }
            }
        }

        public fun <T> from(
            value: T,
            typeLayoutT: TypeLayout<T>,
        ): Box<T, Global> = newIn(value, Global(), typeLayoutT)

        public fun <T, A : Allocator> newIn(
            x: T,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Box<T, A> {
            val resolved = requireBoxLayout(typeLayoutT)
            val boxed = Box.newUninitIn<T, A>(alloc, resolved)
            return Box.write(boxed, x, resolved)
        }

        public fun <T, A : Allocator> tryNewIn(
            x: T,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Result<Box<T, A>, AllocError> {
            val resolved = requireBoxLayout(typeLayoutT)
            val boxed =
                when (val tryResult = Box.tryNewUninitIn<T, A>(alloc, resolved)) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            return Result.Ok(Box.write(boxed, x, resolved))
        }

        public fun <T, A : Allocator> newUninitIn(
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Box<MaybeUninit<T>, A> {
            val resolved = requireBoxLayout(typeLayoutT)
            return when (val matchVal = Box.tryNewUninitIn<T, A>(alloc, resolved)) {
                is Result.Ok -> matchVal.value
                is Result.Err -> handleAllocError(runtimeBoxLayout(resolved))
            }
        }

        public fun <T, A : Allocator> tryNewUninitIn(
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Result<Box<MaybeUninit<T>, A>, AllocError> {
            val resolved = requireBoxLayout(typeLayoutT)
            val uninitLayout = NativeMaybeUninitLayout(resolved)
            val layout = runtimeBoxLayout(resolved)
            if (layout.size() == Usize.ZERO) {
                val ptr = layout.danglingPtr()
                return Result.Ok(
                    Box(
                        field0 = BoxRaw.newUnchecked(ptr.asPtr()),
                        field1 = alloc,
                        valueLayout = layout,
                        typeLayoutArg = uninitLayout,
                        ownedNative = false,
                    ),
                )
            }
            val ptr =
                when (val tryResult = alloc.allocate(layout)) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            return Result.Ok(
                Box(
                    field0 = BoxRaw.newUnchecked(ptr.asPtr()),
                    field1 = alloc,
                    valueLayout = layout,
                    typeLayoutArg = uninitLayout,
                    ownedNative = true,
                ),
            )
        }

        public fun <T, A : Allocator> newZeroedIn(
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Box<MaybeUninit<T>, A> {
            val resolved = requireBoxLayout(typeLayoutT)
            return when (val matchVal = Box.tryNewZeroedIn<T, A>(alloc, resolved)) {
                is Result.Ok -> matchVal.value
                is Result.Err -> handleAllocError(runtimeBoxLayout(resolved))
            }
        }

        public fun <T, A : Allocator> tryNewZeroedIn(
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Result<Box<MaybeUninit<T>, A>, AllocError> {
            val resolved = requireBoxLayout(typeLayoutT)
            val uninitLayout = NativeMaybeUninitLayout(resolved)
            val layout = runtimeBoxLayout(resolved)
            if (layout.size() == Usize.ZERO) {
                val ptr = layout.danglingPtr()
                return Result.Ok(
                    Box(
                        field0 = BoxRaw.newUnchecked(ptr.asPtr()),
                        field1 = alloc,
                        valueLayout = layout,
                        typeLayoutArg = uninitLayout,
                        ownedNative = false,
                    ),
                )
            }
            val ptr =
                when (val tryResult = alloc.allocateZeroed(layout)) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            return Result.Ok(
                Box(
                    field0 = BoxRaw.newUnchecked(ptr.asPtr()),
                    field1 = alloc,
                    valueLayout = layout,
                    typeLayoutArg = uninitLayout,
                    ownedNative = true,
                ),
            )
        }

        public fun <T, A : StaticAllocator> pinIn(
            x: T,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Pin<Box<T, A>> = Box.intoPin(Box.newIn(x, alloc, typeLayoutT))

        public fun <T, A : Allocator> intoBoxedSlice(boxed: Box<T, A>): Box<List<T>, A> {
            val elemLayout = boxed.typeLayout
            val raw =
                boxed.field0
                    .asNonNullPtr()
                    .castSlice(Usize.ONE)
                    .asPtr()
            val alloc = boxed.field1
            val layout = boxed.allocState.layout
            val owned = boxed.allocState.owned
            boxed.disarmCleaner()
            return Box(
                field0 = BoxRaw.newUnchecked(raw),
                field1 = alloc,
                valueLayout = layout,
                typeLayoutArg = NativeSliceLayout(elemLayout, Usize.ONE),
                ownedNative = owned,
            )
        }

        public fun <T, A : Allocator> intoInner(boxed: Box<T, A>): T {
            val value = boxed.readOwnedValue()
            val layout = boxed.typeLayout
            val addr = boxed.allocState.addr
            if (layout is NativeHandleTypeLayout<*> && addr != 0L) {
                layout.releaseAt(addr)
            }
            boxed.allocState.deallocIfOwned()
            boxed.cleaner.disarm()
            return value
        }

        public fun <T, A : Allocator> take(boxed: Box<T, A>): Pair<T, Box<MaybeUninit<T>, A>> {
            val value = boxed.readOwnedValue()
            val elemLayout = boxed.typeLayout
            val addr = boxed.allocState.addr
            if (elemLayout is NativeHandleTypeLayout<*> && addr != 0L) {
                elemLayout.releaseAt(addr)
            }
            val raw = boxed.field0.cast<MaybeUninit<T>>()
            val alloc = boxed.field1
            val layout = boxed.allocState.layout
            val owned = boxed.allocState.owned
            boxed.disarmCleaner()
            val uninit =
                Box(
                    field0 = raw,
                    field1 = alloc,
                    valueLayout = layout,
                    typeLayoutArg = NativeMaybeUninitLayout(elemLayout),
                    ownedNative = owned,
                )
            return Pair(value, uninit)
        }

        public fun <T, A : Allocator, U> map(
            thisRef: Box<T, A>,
            f: (T) -> U,
            typeLayoutT: TypeLayout<T> = thisRef.typeLayout,
            typeLayoutU: TypeLayout<U>,
        ): Box<U, A> {
            val resolvedT = requireBoxLayout(typeLayoutT)
            val resolvedU = requireBoxLayout(typeLayoutU)
            val (value, allocation) = Box.take(thisRef)
            val canReuse =
                sizeOf<T>(typeLayoutT = resolvedT) == sizeOf<U>(typeLayoutT = resolvedU) &&
                    alignOf<T>(typeLayoutT = resolvedT) == alignOf<U>(typeLayoutT = resolvedU)
            if (canReuse) {
                return reuseAllocationAs(allocation, f(value), resolvedU)
            }
            val alloc = allocation.field1
            allocation.drop()
            return Box.newIn(f(value), alloc, resolvedU)
        }

        public fun <U, E, T, A : Allocator> tryMap(
            thisRef: Box<T, A>,
            f: (T) -> Result<U, E>,
            typeLayoutT: TypeLayout<T> = thisRef.typeLayout,
            typeLayoutU: TypeLayout<U>,
        ): Result<Box<U, A>, E> {
            val resolvedT = requireBoxLayout(typeLayoutT)
            val resolvedU = requireBoxLayout(typeLayoutU)
            val (value, allocation) = Box.take(thisRef)
            val mapped =
                when (val tryResult = f(value)) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> {
                        allocation.drop()
                        return Result.Err(tryResult.value)
                    }
                }
            val canReuse =
                sizeOf<T>(typeLayoutT = resolvedT) == sizeOf<U>(typeLayoutT = resolvedU) &&
                    alignOf<T>(typeLayoutT = resolvedT) == alignOf<U>(typeLayoutT = resolvedU)
            if (canReuse) {
                return Result.Ok(reuseAllocationAs(allocation, mapped, resolvedU))
            }
            val alloc = allocation.field1
            allocation.drop()
            return Result.Ok(Box.newIn(mapped, alloc, resolvedU))
        }

        public fun <T, A : Allocator> cloneFromRefIn(
            src: T,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
            cloneToUninitTFn: (T, MutPtr) -> Unit = { s, dst ->
                if (dst.rawAddress != 0L) {
                    typeLayoutT.writeNative(dst.rawAddress, s)
                }
            },
        ): Box<T, A> {
            val resolved = requireBoxLayout(typeLayoutT)
            val layout = runtimeBoxLayout(resolved)
            return when (val matchVal = Box.tryCloneFromRefIn(src, alloc, resolved, cloneToUninitTFn)) {
                is Result.Ok -> matchVal.value
                is Result.Err -> handleAllocError(layout)
            }
        }

        public fun <T, A : Allocator> tryCloneFromRefIn(
            src: T,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
            cloneToUninitTFn: (T, MutPtr) -> Unit = { s, dst ->
                if (dst.rawAddress != 0L) {
                    typeLayoutT.writeNative(dst.rawAddress, s)
                }
            },
        ): Result<Box<T, A>, AllocError> {
            val resolved = requireBoxLayout(typeLayoutT)
            val layout = runtimeBoxLayout(resolved)
            if (layout.size() == Usize.ZERO) {
                val ptr = layout.danglingPtr().asPtr()
                return Result.Ok(
                    Box(
                        field0 = BoxRaw.newUnchecked(ptr),
                        field1 = alloc,
                        valueLayout = layout,
                        typeLayoutArg = resolved,
                        ownedNative = false,
                    ),
                )
            }
            val ptr =
                when (val tryResult = alloc.allocate(layout)) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            val rawPtr = ptr.asPtr()
            cloneToUninitTFn(src, rawPtr)
            return Result.Ok(
                Box(
                    field0 = BoxRaw.newUnchecked(rawPtr),
                    field1 = alloc,
                    valueLayout = layout,
                    typeLayoutArg = resolved,
                    ownedNative = true,
                ),
            )
        }

        public fun <T, A : Allocator> fromRawIn(
            raw: MutPtr,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Box<T, A> {
            val resolved = requireBoxLayout(typeLayoutT)
            val layout = runtimeBoxLayout(resolved)
            val owned = layout.size() != Usize.ZERO && raw.rawAddress != 0L
            return Box(
                field0 = BoxRaw.newUnchecked(raw),
                field1 = alloc,
                valueLayout = layout,
                typeLayoutArg = resolved,
                ownedNative = owned,
            )
        }

        public fun <T, A : Allocator> fromRawUninitSliceIn(
            raw: MutPtr,
            len: Usize,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Box<List<MaybeUninit<T>>, A> {
            val resolved = requireBoxLayout(typeLayoutT)
            val sliceLayout = NativeUninitSliceLayout(resolved, len)
            val runtimeLayout =
                if (len == Usize.ZERO || resolved.strideBytes == 0L) {
                    Layout.fromSizeAlignUnchecked(Usize.ZERO, resolved.alignBytes.toUsize())
                } else {
                    when (val lr = Layout.array<T>(len, resolved)) {
                        is Result.Ok -> lr.value
                        is Result.Err -> handleAllocError(Layout.fromSizeAlignUnchecked(Usize.ZERO, resolved.alignBytes.toUsize()))
                    }
                }
            val owned = runtimeLayout.size() != Usize.ZERO && raw.rawAddress != 0L
            return Box(
                field0 = BoxRaw.newUnchecked(raw),
                field1 = alloc,
                valueLayout = runtimeLayout,
                typeLayoutArg = sliceLayout,
                ownedNative = owned,
            )
        }

        public fun <T, A : Allocator> fromNonNullIn(
            raw: NonNull,
            alloc: A,
            typeLayoutT: TypeLayout<T>,
        ): Box<T, A> = Box.fromRawIn(raw.asPtr(), alloc, typeLayoutT)

        public fun <T, A : Allocator> intoRawWithAllocator(b: Box<T, A>): Pair<MutPtr, A> {
            val ptr = b.field0.asPtr()
            val alloc = b.field1
            b.disarmCleaner()
            return Pair(ptr, alloc)
        }

        public fun <T, A : Allocator> intoNonNullWithAllocator(b: Box<T, A>): Pair<NonNull, A> {
            val (ptr, alloc) = Box.intoRawWithAllocator(b)
            return Pair(NonNull.newUnchecked(ptr), alloc)
        }

        public fun <T, A : Allocator> asMutPtr(b: Box<T, A>): MutPtr = b.field0.asPtr()

        public fun <T, A : Allocator> asPtr(b: Box<T, A>): ConstPtr = b.field0.asPtr().asConstPtr()

        public fun <T, A : Allocator> asNonNull(b: Box<T, A>): NonNull = NonNull.newUnchecked(Box.asMutPtr(b))

        public fun <T, A : Allocator> allocator(b: Box<T, A>): A = b.field1

        public fun <T, A : Allocator> leak(b: Box<T, A>): T {
            val value = b.readValue()
            b.disarmCleaner()
            forget(b.field1)
            return value
        }

        public fun <T, A : StaticAllocator> intoPin(boxed: Box<T, A>): Pin<Box<T, A>> =
            Pin.newUnchecked(boxed)
    }
}

public fun boxNewUninit(layout: Layout): MutPtr {
    if (layout.size() == Usize.ZERO) {
        return layout.danglingPtr().asPtr()
    }
    return when (val matchVal = Global().allocate(layout)) {
        is Result.Ok -> matchVal.value.asPtr()
        is Result.Err -> handleAllocError(layout)
    }
}

public fun <T> boxAssumeInitIntoVecUnsafe(
    b: Box<MaybeUninit<List<T>>, Global>,
    n: Usize = Usize.ZERO,
    typeLayoutT: TypeLayout<T>,
): Vec<T, Global> {
    val resolved = requireBoxLayout(typeLayoutT)
    val len =
        if (n > Usize.ZERO) {
            n
        } else {
            b
                .readValue()
                .assumeInit()
                .size
                .toUsize()
        }
    val (ptr, alloc) = Box.intoRawWithAllocator(b)
    return Vec.fromRawPartsIn(ptr, len, len, alloc, resolved)
}

public fun <T> Box.Companion.new(
    x: T,
    typeLayoutT: TypeLayout<T>,
): Box<T, Global> = Box.newIn(x, Global(), typeLayoutT)

public fun <T> Box.Companion.newUninit(typeLayoutT: TypeLayout<T>): Box<MaybeUninit<T>, Global> =
    Box.newUninitIn(Global(), typeLayoutT)

public fun <T> Box.Companion.newZeroed(typeLayoutT: TypeLayout<T>): Box<MaybeUninit<T>, Global> =
    Box.newZeroedIn(Global(), typeLayoutT)

public fun <T> Box.Companion.pin(
    x: T,
    typeLayoutT: TypeLayout<T>,
): Pin<Box<T, Global>> = Box.intoPin(Box.new(x, typeLayoutT))

public fun <T> Box.Companion.tryNew(
    x: T,
    typeLayoutT: TypeLayout<T>,
): Result<Box<T, Global>, AllocError> = Box.tryNewIn(x, Global(), typeLayoutT)

public fun <T> Box.Companion.tryNewUninit(typeLayoutT: TypeLayout<T>): Result<Box<MaybeUninit<T>, Global>, AllocError> =
    Box.tryNewUninitIn(Global(), typeLayoutT)

public fun <T> Box.Companion.tryNewZeroed(typeLayoutT: TypeLayout<T>): Result<Box<MaybeUninit<T>, Global>, AllocError> =
    Box.tryNewZeroedIn(Global(), typeLayoutT)

public fun <T : CloneToUninit> Box.Companion.cloneFromRef(
    src: T,
    typeLayoutT: TypeLayout<T>,
): Box<T, Global> = Box.cloneFromRefIn(src, Global(), typeLayoutT) { s, dst -> s.cloneToUninit(dst) }

public fun <T : CloneToUninit> Box.Companion.tryCloneFromRef(
    src: T,
    typeLayoutT: TypeLayout<T>,
): Result<Box<T, Global>, AllocError> =
    Box.tryCloneFromRefIn(src, Global(), typeLayoutT) { s, dst -> s.cloneToUninit(dst) }

public fun <T> Box.Companion.newUninitSlice(
    len: Usize,
    typeLayoutT: TypeLayout<T>,
): Box<List<MaybeUninit<T>>, Global> = Box.newUninitSliceIn(len, Global(), typeLayoutT)

public fun <T> Box.Companion.newZeroedSlice(
    len: Usize,
    typeLayoutT: TypeLayout<T>,
): Box<List<MaybeUninit<T>>, Global> = Box.newZeroedSliceIn(len, Global(), typeLayoutT)

public fun <T> Box.Companion.tryNewUninitSlice(
    len: Usize,
    typeLayoutT: TypeLayout<T>,
): Result<Box<List<MaybeUninit<T>>, Global>, AllocError> = Box.tryNewUninitSliceIn(len, Global(), typeLayoutT)

public fun <T> Box.Companion.tryNewZeroedSlice(
    len: Usize,
    typeLayoutT: TypeLayout<T>,
): Result<Box<List<MaybeUninit<T>>, Global>, AllocError> = Box.tryNewZeroedSliceIn(len, Global(), typeLayoutT)

public fun <T, A : Allocator> Box.Companion.newUninitSliceIn(
    len: Usize,
    alloc: A,
    typeLayoutT: TypeLayout<T>,
): Box<List<MaybeUninit<T>>, A> {
    val resolved = requireBoxLayout(typeLayoutT)
    val layout =
        if (len > Usize.ZERO && resolved.strideBytes > 0L) {
            when (val lr = Layout.array<T>(len, resolved)) {
                is Result.Ok -> lr.value
                is Result.Err -> handleAllocError(Layout.fromSizeAlignUnchecked(Usize.ZERO, resolved.alignBytes.toUsize()))
            }
        } else {
            Layout.fromSizeAlignUnchecked(Usize.ZERO, resolved.alignBytes.toUsize())
        }
    return when (val matchVal = Box.tryNewUninitSliceIn(len, alloc, resolved)) {
        is Result.Ok -> matchVal.value
        is Result.Err -> handleAllocError(layout)
    }
}

public fun <T, A : Allocator> Box.Companion.newZeroedSliceIn(
    len: Usize,
    alloc: A,
    typeLayoutT: TypeLayout<T>,
): Box<List<MaybeUninit<T>>, A> {
    val resolved = requireBoxLayout(typeLayoutT)
    val layout =
        if (len > Usize.ZERO && resolved.strideBytes > 0L) {
            when (val lr = Layout.array<T>(len, resolved)) {
                is Result.Ok -> lr.value
                is Result.Err -> handleAllocError(Layout.fromSizeAlignUnchecked(Usize.ZERO, resolved.alignBytes.toUsize()))
            }
        } else {
            Layout.fromSizeAlignUnchecked(Usize.ZERO, resolved.alignBytes.toUsize())
        }
    return when (val matchVal = Box.tryNewZeroedSliceIn(len, alloc, resolved)) {
        is Result.Ok -> matchVal.value
        is Result.Err -> handleAllocError(layout)
    }
}

public fun <T, A : Allocator> Box.Companion.tryNewUninitSliceIn(
    len: Usize,
    alloc: A,
    typeLayoutT: TypeLayout<T>,
): Result<Box<List<MaybeUninit<T>>, A>, AllocError> {
    val resolved = requireBoxLayout(typeLayoutT)
    val sliceLayout = NativeUninitSliceLayout(resolved, len)
    if (resolved.strideBytes == 0L || len == Usize.ZERO) {
        val runtimeLayout = Layout.fromSizeAlignUnchecked(Usize.ZERO, resolved.alignBytes.toUsize())
        val ptr = runtimeLayout.danglingPtr().castSlice(len).asPtr()
        return Result.Ok(
            Box(
                field0 = BoxRaw.newUnchecked(ptr),
                field1 = alloc,
                valueLayout = runtimeLayout,
                typeLayoutArg = sliceLayout,
                ownedNative = false,
            ),
        )
    }
    val layout =
        when (val matchVal = Layout.array<T>(len, resolved)) {
            is Result.Ok -> matchVal.value
            is Result.Err -> return Result.Err(AllocError())
        }
    val ptr =
        when (val tryResult = alloc.allocate(layout)) {
            is Result.Ok -> tryResult.value
            is Result.Err -> return Result.Err(tryResult.value)
        }
    return Result.Ok(
        Box(
            field0 = BoxRaw.newUnchecked(ptr.castSlice(len).asPtr()),
            field1 = alloc,
            valueLayout = layout,
            typeLayoutArg = sliceLayout,
            ownedNative = true,
        ),
    )
}

public fun <T, A : Allocator> Box.Companion.tryNewZeroedSliceIn(
    len: Usize,
    alloc: A,
    typeLayoutT: TypeLayout<T>,
): Result<Box<List<MaybeUninit<T>>, A>, AllocError> {
    val resolved = requireBoxLayout(typeLayoutT)
    val sliceLayout = NativeUninitSliceLayout(resolved, len)
    if (resolved.strideBytes == 0L || len == Usize.ZERO) {
        val runtimeLayout = Layout.fromSizeAlignUnchecked(Usize.ZERO, resolved.alignBytes.toUsize())
        val ptr = runtimeLayout.danglingPtr().castSlice(len).asPtr()
        return Result.Ok(
            Box(
                field0 = BoxRaw.newUnchecked(ptr),
                field1 = alloc,
                valueLayout = runtimeLayout,
                typeLayoutArg = sliceLayout,
                ownedNative = false,
            ),
        )
    }
    val layout =
        when (val matchVal = Layout.array<T>(len, resolved)) {
            is Result.Ok -> matchVal.value
            is Result.Err -> return Result.Err(AllocError())
        }
    val ptr =
        when (val tryResult = alloc.allocateZeroed(layout)) {
            is Result.Ok -> tryResult.value
            is Result.Err -> return Result.Err(tryResult.value)
        }
    return Result.Ok(
        Box(
            field0 = BoxRaw.newUnchecked(ptr.castSlice(len).asPtr()),
            field1 = alloc,
            valueLayout = layout,
            typeLayoutArg = sliceLayout,
            ownedNative = true,
        ),
    )
}

public fun <T, A : Allocator> Box<List<T>, A>.intoArray(n: Usize = Usize.ZERO): Result<Box<List<T>, A>, Box<List<T>, A>> {
    val currentLayout = this.typeLayout
    val currentLen =
        if (currentLayout is NativeSliceLayout<*>) {
            currentLayout.len
        } else {
            this.readValue().size.toUsize()
        }
    return if (currentLen == n) {
        val raw = this.field0.asPtr()
        val alloc = this.field1
        val layout = this.allocState.layout
        val owned = this.allocState.owned
        this.disarmCleaner()
        Result.Ok(
            Box(
                field0 = BoxRaw.newUnchecked(raw),
                field1 = alloc,
                valueLayout = layout,
                typeLayoutArg = currentLayout,
                ownedNative = owned,
            ),
        )
    } else {
        Result.Err(this)
    }
}

public fun <T, A : Allocator> Box<MaybeUninit<T>, A>.assumeInit(
    typeLayoutT: TypeLayout<T>? = null,
): Box<T, A> {
    val resolved: TypeLayout<T> =
        when {
            typeLayoutT != null -> requireBoxLayout(typeLayoutT)
            this.typeLayout is NativeMaybeUninitLayout<*> -> {
                @Suppress("UNCHECKED_CAST")
                (this.typeLayout as NativeMaybeUninitLayout<T>).innerLayout
            }
            else -> error("Box<MaybeUninit<T>>.assumeInit requires concrete inner TypeLayout<T>")
        }
    val raw = this.field0.cast<T>()
    val alloc = this.field1
    val layout = this.allocState.layout
    val owned = this.allocState.owned
    this.disarmCleaner()
    return Box(
        field0 = raw,
        field1 = alloc,
        valueLayout = layout,
        typeLayoutArg = resolved,
        ownedNative = owned,
    )
}

public fun <T, A : Allocator> Box.Companion.write(
    boxed: Box<MaybeUninit<T>, A>,
    value: T,
    typeLayoutT: TypeLayout<T>? = null,
): Box<T, A> {
    val resolved: TypeLayout<T> =
        when {
            typeLayoutT != null -> requireBoxLayout(typeLayoutT)
            boxed.typeLayout is NativeMaybeUninitLayout<*> -> {
                @Suppress("UNCHECKED_CAST")
                (boxed.typeLayout as NativeMaybeUninitLayout<T>).innerLayout
            }
            else -> error("Box.write requires concrete inner TypeLayout<T>")
        }
    val addr = boxed.allocState.addr
    if (resolved.sizeBytes > 0L) {
        check(addr != 0L) { "Box.write target native address is null" }
    }
    resolved.writeNative(addr, value)
    val raw = boxed.field0.cast<T>()
    val alloc = boxed.field1
    val layout = boxed.allocState.layout
    val owned = boxed.allocState.owned
    boxed.disarmCleaner()
    return Box(
        field0 = raw,
        field1 = alloc,
        valueLayout = layout,
        typeLayoutArg = resolved,
        ownedNative = owned,
    )
}

public fun <T, A : Allocator> Box<List<MaybeUninit<T>>, A>.assumeInit(): Box<List<T>, A> {
    val uninitSliceLayout = this.typeLayout
    require(uninitSliceLayout is NativeUninitSliceLayout<*>) {
        "Box<List<MaybeUninit<T>>>.assumeInit requires NativeUninitSliceLayout"
    }
    @Suppress("UNCHECKED_CAST")
    val elemLayout = uninitSliceLayout.elemLayout as TypeLayout<T>
    val raw = this.field0.cast<List<T>>()
    val alloc = this.field1
    val layout = this.allocState.layout
    val owned = this.allocState.owned
    this.disarmCleaner()
    return Box(
        field0 = raw,
        field1 = alloc,
        valueLayout = layout,
        typeLayoutArg = NativeSliceLayout(elemLayout, uninitSliceLayout.len),
        ownedNative = owned,
    )
}

public fun <T> Box.Companion.fromRaw(
    raw: MutPtr,
    typeLayoutT: TypeLayout<T>,
): Box<T, Global> = Box.fromRawIn(raw, Global(), typeLayoutT)

public fun <T> Box.Companion.fromNonNull(
    ptr: NonNull,
    typeLayoutT: TypeLayout<T>,
): Box<T, Global> = Box.fromRaw(ptr.asPtr(), typeLayoutT)

public fun <T> Box.Companion.intoRaw(b: Box<T, Global>): MutPtr {
    val (ptr, _) = Box.intoRawWithAllocator(b)
    return ptr
}

public fun <T> Box.Companion.intoNonNull(b: Box<T, Global>): NonNull =
    NonNull.newUnchecked(Box.intoRaw(b))

public fun <T> defaultBoxT(
    typeLayoutT: TypeLayout<T>,
    defaultTFn: () -> T,
): Box<T, Global> = Box.new(defaultTFn(), typeLayoutT = typeLayoutT)

public fun <T> defaultBoxTSlice(typeLayoutT: TypeLayout<T>): Box<List<T>, Global> =
    Box.newUninitSlice(Usize.ZERO, typeLayoutT).assumeInit()

public fun defaultBoxString(): Box<String, Global> =
    Box.new("", NativeHandleTypeLayout("String"))

public fun <T> defaultPinBoxT(
    typeLayoutT: TypeLayout<T>,
    defaultTFn: () -> T,
): Pin<Box<T, Global>> = Box.intoPin(defaultBoxT(typeLayoutT = typeLayoutT, defaultTFn = defaultTFn))

public fun <T : Allocator, A : Allocator> Box<T, A>.allocate(layout: Layout): Result<NonNull, AllocError> =
    this.deref().allocate(layout)

public fun <T : Allocator, A : Allocator> Box<T, A>.allocateZeroed(layout: Layout): Result<NonNull, AllocError> =
    this.deref().allocateZeroed(layout)

public fun <T : Allocator, A : Allocator> Box<T, A>.deallocate(
    ptr: NonNull,
    layout: Layout,
) {
    this.deref().deallocate(ptr, layout)
}

public fun <T : Allocator, A : Allocator> Box<T, A>.grow(
    ptr: NonNull,
    oldLayout: Layout,
    newLayout: Layout,
): Result<NonNull, AllocError> = this.deref().grow(ptr, oldLayout, newLayout)

public fun <T : Allocator, A : Allocator> Box<T, A>.growZeroed(
    ptr: NonNull,
    oldLayout: Layout,
    newLayout: Layout,
): Result<NonNull, AllocError> = this.deref().growZeroed(ptr, oldLayout, newLayout)

public fun <T : Allocator, A : Allocator> Box<T, A>.shrink(
    ptr: NonNull,
    oldLayout: Layout,
    newLayout: Layout,
): Result<NonNull, AllocError> = this.deref().shrink(ptr, oldLayout, newLayout)
