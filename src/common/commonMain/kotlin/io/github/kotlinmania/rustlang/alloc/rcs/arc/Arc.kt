// port-lint: source rcs/arc.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.alloc.rcs.arc

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.alloc.handleAllocError
import io.github.kotlinmania.rustlang.alloc.borrow.Cow
import io.github.kotlinmania.rustlang.alloc.borrow.ToOwned
import io.github.kotlinmania.rustlang.alloc.boxed.Box
import io.github.kotlinmania.rustlang.alloc.rcs.rc.isDangling
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.RustAny
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.alloc.AllocError
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.alloc.AllocatorClone
import io.github.kotlinmania.rustlang.core.alloc.AllocatorNightly
import io.github.kotlinmania.rustlang.core.alloc.StaticAllocator
import io.github.kotlinmania.rustlang.core.alloc.layout.Layout
import io.github.kotlinmania.rustlang.core.borrow.Borrow
import io.github.kotlinmania.rustlang.core.borrow.BorrowMut
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.clone.CloneToUninit
import io.github.kotlinmania.rustlang.core.clone.Share
import io.github.kotlinmania.rustlang.core.clone.UseCloned
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.convert.AsMut
import io.github.kotlinmania.rustlang.core.convert.AsRef
import io.github.kotlinmania.rustlang.core.error.Error
import io.github.kotlinmania.rustlang.core.error.Request
import io.github.kotlinmania.rustlang.core.ffi.cstr.CStr
import io.github.kotlinmania.rustlang.core.intrinsics.KmForgettableResource
import io.github.kotlinmania.rustlang.core.intrinsics.KmResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmAbort
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmAtomicCxchgU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmAtomicStoreU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmRegisterResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmSpinLoopHint
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU32
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.alignOf
import io.github.kotlinmania.rustlang.core.mem.alignment.Alignment
import io.github.kotlinmania.rustlang.core.mem.kmCompareValues
import io.github.kotlinmania.rustlang.core.mem.kmPartialCompareValues
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.mutPtrFromRustCast
import io.github.kotlinmania.rustlang.core.mem.sizeOf
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZeroUsize
import io.github.kotlinmania.rustlang.core.ops.deref.Deref
import io.github.kotlinmania.rustlang.core.ops.deref.DerefMut
import io.github.kotlinmania.rustlang.core.ops.deref.DerefPure
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.pin.Pin
import io.github.kotlinmania.rustlang.core.pin.PinSafePointer
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.addrEq
import io.github.kotlinmania.rustlang.core.ptr.mutptr.cast
import io.github.kotlinmania.rustlang.core.ptr.mutptr.castSlice
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.sync.atomic.AtomicUsize
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering.Acquire
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering.Relaxed
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering.Release
import io.github.kotlinmania.rustlang.core.sync.atomic.compareExchange
import io.github.kotlinmania.rustlang.core.sync.atomic.compareExchangeWeak
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchAdd
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchSub
import io.github.kotlinmania.rustlang.core.sync.atomic.fromPtr
import io.github.kotlinmania.rustlang.core.sync.atomic.load
import io.github.kotlinmania.rustlang.core.sync.atomic.store
import io.github.kotlinmania.rustlang.core.sync.atomic.tryUpdate
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * A soft limit on the amount of references that may be made to an `Arc`.
 *
 * Going above this limit will abort your program (although not
 * necessarily) at _exactly_ `MAX_REFCOUNT + 1` references.
 * Trying to go above it might call a `panic` (if not actually going above it).
 *
 * This is a global invariant, and also applies when using a compare-exchange loop.
 *
 * See comment in `Arc.clone`.
 */
public val MAX_REFCOUNT: Usize = Usize.MAX shr 1

public fun panicArcOverflow(): Nothing {
    error("Arc counter overflow")
}

// Note: When stabilizing this parameter, the `AllocatorNightly`
// bound on the `From<Holder>` impl *must* be weaked to `Allocator`,
// as `Holder` is fundamental!

/**
 * A thread-safe reference-counting pointer. `Arc` stands for Atomically
 * Reference Counted'.
 *
 * The type `Arc<T>` provides shared ownership of a value of type `T`,
 * allocated in the heap. Invoking [`clone`][clone] on `Arc` produces
 * a new `Arc` instance, which points to the same allocation on the heap as the
 * source `Arc`, while increasing a reference count. When the last `Arc`
 * pointer to a given allocation is destroyed, the value stored in that allocation (often
 * referred to as "inner value") is also dropped.
 *
 * Shared references in Rust disallow mutation by default, and `Arc` is no
 * exception: you cannot generally obtain a mutable reference to something
 * inside an `Arc`. If you do need to mutate through an `Arc`, you have several options:
 *
 * 1. Use interior mutability with synchronization primitives like [`Mutex`][mutex],
 *    [`RwLock`][rwlock], or one of the [`Atomic`][atomic] types.
 *
 * 2. Use clone-on-write semantics with [Arc.makeMut] which provides efficient mutation
 *    without requiring interior mutability. This approach clones the data only when
 *    needed (when there are multiple references) and can be more efficient when mutations
 *    are infrequent.
 *
 * 3. Use [Arc.getMut] when you know your `Arc` is not shared (has a reference count of 1),
 *    which provides direct mutable access to the inner value without any cloning.
 *
 * ```kotlin
 * var data = mutableListOf(1, 2, 3)
 * // This will clone the vector only if there are other references to it
 * Arc.makeMut(data).push(4)
 * check(data == mutableListOf(1, 2, 3, 4))
 * ```
 *
 * **Note**: This type is only available on platforms that support atomic
 * loads and stores of pointers, which includes all platforms that support
 * the `std` crate but not all those which only support [`alloc`](crate).
 * This may be detected at compile time using `@cfg(targetHasAtomic = "ptr")`.
 *
 * ## Thread Safety
 *
 * Unlike [Rc.T], `Arc<T>` uses atomic operations for its reference
 * counting. This means that it is thread-safe. The disadvantage is that
 * atomic operations are more expensive than ordinary memory accesses. If you
 * are not sharing reference-counted allocations between threads, consider using
 * [Rc.T] for lower overhead. [Rc.T] is a safe default, because the
 * compiler will catch any attempt to send an [Rc.T] between threads.
 * However, a library might choose `Arc<T>` in order to give library consumers
 * more flexibility.
 *
 * `Arc<T>` will implement [Send] and [Sync] as long as the `T` implements
 * [Send] and [Sync]. Why can't you put a non-thread-safe type `T` in an
 * `Arc<T>` to make it thread-safe? This may be a bit counter-intuitive at
 * first: after all, isn't the point of `Arc<T>` thread safety? The key is
 * this: `Arc<T>` makes it thread safe to have multiple ownership of the same
 * data, but it  doesn't add thread safety to its data. Consider
 * <code>Arc<[RefCell\<T>]></code>. [RefCell.T] isn't [Sync], and if `Arc<T>` was always
 * [Send], <code>Arc<[RefCell\<T>]></code> would be as well. But then we'd have a problem:
 * [RefCell.T] is not thread safe; it keeps track of the borrowing count using
 * non-atomic operations.
 *
 * In the end, this means that you may need to pair `Arc<T>` with some sort of
 * [std.sync] type, usually [`Mutex.T`][mutex].
 *
 * ## Breaking cycles with `Weak`
 *
 * The [`downgrade`][downgrade] method can be used to create a non-owning
 * [Weak] pointer. A [Weak] pointer can be [`upgrade`][upgrade]d
 * to an `Arc`, but this will return [None] if the value stored in the allocation has
 * already been dropped. In other words, `Weak` pointers do not keep the value
 * inside the allocation alive; however, they *do* keep the allocation
 * (the backing store for the value) alive.
 *
 * A cycle between `Arc` pointers will never be deallocated. For this reason,
 * [Weak] is used to break cycles. For example, a tree could have
 * strong `Arc` pointers from parent nodes to children, and [Weak]
 * pointers from children back to their parents.
 *
 * # Cloning references
 *
 * Creating a new reference from an existing reference-counted pointer is done using the
 * `Clone` trait implemented for [`Arc.T`][Arc] and [`Weak.T`][Weak].
 *
 * ```kotlin
 * val foo = mutableListOf(1.0, 2.0, 3.0)
 * // The two syntaxes below are equivalent.
 * val a = foo.toMutableList()
 * val b = foo
 * // a, b, and foo are all Arcs that point to the same memory location
 * ```
 *
 * ## `Deref` behavior
 *
 * `Arc<T>` automatically dereferences to `T` (via the [Deref] trait),
 * so you can call `T`s methods on a value of type `Arc<T>`. To avoid name
 * clashes with `T`s methods, the methods of `Arc<T>` itself are associated
 * functions, called using [fully qualified syntax]:
 *
 * ```kotlin
 * val myArc = Arc.new(Unit)
 * val myWeak = Arc.downgrade(myArc)
 * ```
 *
 * `Arc<T>`s implementations of traits like `Clone` may also be called using
 * fully qualified syntax. Some people prefer to use fully qualified syntax,
 * while others prefer using method-call syntax.
 *
 * ```kotlin
 * val arc = Arc.new(Unit)
 * // Method-call syntax
 * val arc2 = arc.clone()
 * // Fully qualified syntax
 * val arc3 = arc
 * ```
 *
 * [`Weak.T`][Weak] does not auto-dereference to `T`, because the inner value may have
 * already been dropped.
 *
 * [clone]: Clone.clone
 * [mutex]: ../../std/sync/struct.Mutex.html
 * [rwlock]: ../../std/sync/struct.RwLock.html
 * [downgrade]: Arc.downgrade
 * [upgrade]: Weak.upgrade
 * [std.sync]: ../../std/sync/index.html
 * [Arc.clone]: Arc.clone
 * [fully qualified syntax]: https://doc.rust-lang.org/book/ch19-03-advanced-traits.html#fully-qualified-syntax-for-disambiguation-calling-methods-with-the-same-name
 *
 * # Examples
 *
 * Sharing some immutable data between threads:
 *
 * ```ignore-wasm
 * use std.sync.Arc;
 * use std.thread;
 *
 * let five = Arc.new(5);
 *
 * for _ in 0..10 {
 *     let five = Arc.clone(&five);
 *
 *     thread.spawn(move || {
 *         println("{five:?}");
 *     });
 * }
 * ```
 *
 * Sharing a mutable [AtomicUsize]:
 *
 * ```ignore-wasm
 * use std.sync.Arc;
 * use std.sync.atomic::{AtomicUsize, Ordering};
 * use std.thread;
 *
 * let val = Arc.new(AtomicUsize.new(5));
 *
 * for _ in 0..10 {
 *     let val = Arc.clone(&val);
 *
 *     thread.spawn(move || {
 *         let v = val.fetchAdd(1, Ordering.Relaxed);
 *         println("{v:?}");
 *     });
 * }
 * ```
 *
 * See the [`rc` documentation][rcExamples] for more examples of reference
 * counting in general.
 */
internal const val ARC_HEADER_BYTES: Int = 16
private val ARC_DANGLING_ADDR: Long = Usize.MAX.toLong()
private val ARC_HEADER_LAYOUT: Layout = Layout.fromSizeAlignUnchecked(ARC_HEADER_BYTES.toUsize(), 8.toUsize())

private fun arcOrderingFromCmpInt(cmp: Int): Ordering =
    when {
        cmp < 0 -> Ordering.Less
        cmp > 0 -> Ordering.Greater
        else -> Ordering.Equal
    }

@Suppress("UNCHECKED_CAST")
private fun <A : Allocator> kmCloneAlloc(alloc: A): A =
    when (alloc) {
        is Global -> Global() as A
        is Clone<*> -> alloc.clone() as A
        else -> alloc
    }

@Suppress("UNCHECKED_CAST")
private fun <T, U> hasMatchingConcreteArcLayout(a: TypeLayout<T>, b: TypeLayout<U>): Boolean =
    a !is UnresolvedTypeLayout &&
        b !is UnresolvedTypeLayout &&
        sizeOf(typeLayoutT = a) == sizeOf(typeLayoutT = b) &&
        alignOf(typeLayoutT = a) == alignOf(typeLayoutT = b)

private fun <T> safeArcValueLayout(typeLayout: TypeLayout<T>): Layout =
    if (typeLayout !is UnresolvedTypeLayout) {
        Layout.new(typeLayoutT = typeLayout)
    } else {
        Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
    }

@Suppress("UNCHECKED_CAST")
private fun <T> kmCloneValue(value: T): T =
    when (value) {
        is Clone<*> -> value.clone() as T
        is List<*> -> value.toMutableList() as T
        else -> value
    }

internal class ArcSlotEntry<T>(
    val baseAddr: Long,
    val allocLayout: Layout,
    val dataOffset: Usize,
    val inner: ArcInner<T>,
    var typeLayout: TypeLayout<T>,
    var sliceLen: Usize? = null,
    val isStatic: Boolean = false,
) {
    fun dataAddr(): Long = baseAddr + dataOffset.toLong()
}

internal object ArcInnerSlotTable {
    private val lockAddr: Long = kmAlloc(4L, 4L).also { kmStoreU32(it, 0u) }
    private val slots: MutableMap<Long, ArcSlotEntry<*>> = linkedMapOf()

    inline fun <R> withLock(block: () -> R): R {
        while (!kmAtomicCxchgU32(lockAddr, 0u, 1u, 2, 0).succeeded) {
            kmSpinLoopHint()
        }
        try {
            return block()
        } finally {
            kmAtomicStoreU32(lockAddr, 0u, 1)
        }
    }

    fun <T> put(entry: ArcSlotEntry<T>) {
        withLock {
            slots[entry.baseAddr] = entry
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getUnlocked(baseAddr: Long): ArcSlotEntry<T>? = slots[baseAddr] as ArcSlotEntry<T>?

    fun removeUnlocked(baseAddr: Long): ArcSlotEntry<*>? = slots.remove(baseAddr)

    fun <T> get(baseAddr: Long): ArcSlotEntry<T>? = withLock { getUnlocked(baseAddr) }

    @Suppress("UNCHECKED_CAST")
    fun <T> replaceData(
        baseAddr: Long,
        newData: T,
        newTypeLayout: TypeLayout<T>? = null,
        sliceLen: Usize? = null,
    ): ArcSlotEntry<T>? =
        withLock {
            val old = slots[baseAddr] ?: return@withLock null
            val updated =
                ArcSlotEntry(
                    baseAddr = old.baseAddr,
                    allocLayout = old.allocLayout,
                    dataOffset = old.dataOffset,
                    inner = ArcInner(strong = old.inner.strong, weak = old.inner.weak, data = newData),
                    typeLayout = newTypeLayout ?: (old.typeLayout as TypeLayout<T>),
                    sliceLen = sliceLen ?: old.sliceLen,
                    isStatic = old.isStatic,
                )
            slots[baseAddr] = updated
            updated
        }

    fun resolveBaseAddr(ptr: ConstPtr): Long =
        withLock {
            val addr = ptr.rawAddress
            if (slots.containsKey(addr)) {
                return@withLock addr
            }
            val directCandidate = addr - ARC_HEADER_BYTES.toLong()
            if (slots.containsKey(directCandidate)) {
                return@withLock directCandidate
            }
            for ((base, entry) in slots) {
                if (entry.dataAddr() == addr) {
                    return@withLock base
                }
            }
            addr - dataOffset(ptr).toLong()
        }
}

internal enum class ArcHandleKind {
    STRONG,
    WEAK,
    UNIQUE,
    UNIQUE_UNINIT,
}

internal class ArcHandleState<A : Allocator>(
    var baseAddr: Long,
    var alloc: A?,
    val kind: ArcHandleKind,
    var armed: Boolean = true,
    var fallbackLayout: Layout? = null,
) {
    fun release() {
        if (!armed) return
        armed = false
        val currentAlloc = alloc ?: return
        when (kind) {
            ArcHandleKind.STRONG -> releaseStrongRef(baseAddr, currentAlloc)
            ArcHandleKind.WEAK -> releaseWeakRef(baseAddr, currentAlloc)
            ArcHandleKind.UNIQUE -> releaseUniqueRef(baseAddr, currentAlloc)
            ArcHandleKind.UNIQUE_UNINIT -> releaseUniqueUninitRef(baseAddr, currentAlloc, fallbackLayout)
        }
    }
}

private fun <T> dropValueIfNeeded(value: T) {
    if (value is Drop) {
        value.drop()
    }
}

internal fun <A : Allocator> releaseWeakRef(baseAddr: Long, alloc: A) {
    if (baseAddr == 0L || baseAddr == ARC_DANGLING_ADDR) return
    val entry = ArcInnerSlotTable.get<Any?>(baseAddr) ?: return
    if (entry.inner.weak.fetchSub(Usize.ONE, Release) == Usize.ONE) {
        entry.inner.weak.load(Acquire)
        check(!entry.isStatic) {
            "Arc/Weaks backed by a static should never be deallocated. Likely decrement_strong_count or from_raw were called too many times."
        }
        val removed = ArcInnerSlotTable.withLock { ArcInnerSlotTable.removeUnlocked(baseAddr) }
        val layoutToFree = removed?.allocLayout ?: entry.allocLayout
        alloc.deallocate(NonNull.newUnchecked(MutPtr(baseAddr)), layoutToFree)
    }
}

internal fun <A : Allocator> releaseStrongRef(baseAddr: Long, alloc: A) {
    if (baseAddr == 0L || baseAddr == ARC_DANGLING_ADDR) return
    val entry = ArcInnerSlotTable.get<Any?>(baseAddr) ?: return
    if (entry.inner.strong.fetchSub(Usize.ONE, Release) != Usize.ONE) {
        return
    }
    entry.inner.strong.load(Acquire)
    check(!entry.isStatic) {
        "Arcs backed by a static should never reach a strong count of 0. Likely decrement_strong_count or from_raw were called too many times."
    }
    try {
        dropValueIfNeeded(entry.inner.data)
    } finally {
        releaseWeakRef(baseAddr, alloc)
    }
}

internal fun <A : Allocator> releaseUniqueRef(baseAddr: Long, alloc: A) {
    if (baseAddr == 0L || baseAddr == ARC_DANGLING_ADDR) return
    val entry = ArcInnerSlotTable.get<Any?>(baseAddr)
    try {
        if (entry != null) {
            dropValueIfNeeded(entry.inner.data)
        }
    } finally {
        releaseWeakRef(baseAddr, alloc)
    }
}

internal fun <A : Allocator> releaseUniqueUninitRef(baseAddr: Long, alloc: A, fallbackLayout: Layout?) {
    if (baseAddr == 0L || baseAddr == ARC_DANGLING_ADDR) return
    val removed = ArcInnerSlotTable.withLock { ArcInnerSlotTable.removeUnlocked(baseAddr) }
    val layout = removed?.allocLayout ?: fallbackLayout ?: ARC_HEADER_LAYOUT
    alloc.deallocate(NonNull.newUnchecked(MutPtr(baseAddr)), layout)
}

internal fun <T, A : Allocator> allocateArcInnerEntry(
    alloc: A,
    valueLayout: Layout = Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE),
    zeroed: Boolean = false,
    strongInit: Int = 1,
    weakInit: Int = 1,
    dataInit: () -> T,
    typeLayout: TypeLayout<T> = UnresolvedTypeLayout(),
    sliceLen: Usize? = null,
): Result<ArcSlotEntry<T>, AllocError> {
    val totalLayout = arcinnerLayoutForValueLayout(valueLayout)
    val memResult = if (zeroed) alloc.allocateZeroed(totalLayout) else alloc.allocate(totalLayout)
    val nonNull =
        when (memResult) {
            is Result.Ok<*, *> -> memResult.okValue()
            is Result.Err<*, *> -> return Result.Err(memResult.errValue())
        }
    val baseAddr = nonNull.asPtr().rawAddress
    val dataOff = dataOffsetAlignment(valueLayout.alignment())
    PrimitiveLayouts.USIZE.writeNative(baseAddr, Usize(strongInit.toUInt().toULong()))
    PrimitiveLayouts.USIZE.writeNative(baseAddr + 8L, Usize(weakInit.toUInt().toULong()))
    val value =
        try {
            dataInit()
        } catch (t: Throwable) {
            alloc.deallocate(nonNull, totalLayout)
            throw t
        }
    val inner =
        ArcInner(
            strong = AtomicUsize.fromPtr(MutPtr(baseAddr)),
            weak = AtomicUsize.fromPtr(MutPtr(baseAddr + 8L)),
            data = value,
        )
    val entry =
        ArcSlotEntry(
            baseAddr = baseAddr,
            allocLayout = totalLayout,
            dataOffset = dataOff,
            inner = inner,
            typeLayout = typeLayout,
            sliceLen = sliceLen,
            isStatic = false,
        )
    ArcInnerSlotTable.put(entry)
    return Result.Ok(entry)
}

private fun <T> allocatePinnedStaticArcEntry(data: T, fixedBaseAddr: Long? = null): Long {
    val addr =
        fixedBaseAddr ?: kmAlloc(32L, 16L).also {
            PrimitiveLayouts.USIZE.writeNative(it, Usize.ONE)
            PrimitiveLayouts.USIZE.writeNative(it + 8L, Usize.ONE)
            kmStoreU32(it + 16L, 0u)
        }
    val entry =
        ArcSlotEntry(
            baseAddr = addr,
            allocLayout = ARC_HEADER_LAYOUT,
            dataOffset = ARC_HEADER_BYTES.toUsize(),
            inner =
                ArcInner(
                    strong = AtomicUsize.fromPtr(MutPtr(addr)),
                    weak = AtomicUsize.fromPtr(MutPtr(addr + 8L)),
                    data = data,
                ),
            typeLayout = UnresolvedTypeLayout(),
            isStatic = true,
        )
    ArcInnerSlotTable.put(entry)
    return addr
}

public open class Arc<T, A : Allocator> internal constructor(
    ptrCtorArg: NonNull,
    public var phantom: Unit,
    public var alloc: A,
) : UseCloned<Arc<T, A>>,
    Share<Arc<T, A>>,
    Clone<Arc<T, A>>,
    Deref<T>,
    Borrow<T>,
    AsRef<T>,
    PinSafePointer,
    DerefPure,
    ArcEqIdent<T, A>,
    Drop,
    KmForgettableResource {
    public var ptr: NonNull = ptrCtorArg
        internal set

    internal var handleState: ArcHandleState<A> =
        ArcHandleState(
            baseAddr = ptrCtorArg.asPtr().rawAddress,
            alloc = alloc,
            kind = ArcHandleKind.STRONG,
            armed = ptrCtorArg.asPtr().rawAddress != 0L && ptrCtorArg.asPtr().rawAddress != ARC_DANGLING_ADDR,
        )

    private var resourceCleaner: KmResourceCleaner =
        handleState.let { state ->
            kmRegisterResourceCleaner(this) { state.release() }
        }

    public override fun disarmCleaner() {
        handleState.armed = false
        resourceCleaner.disarmCleaner()
    }

    internal fun rebindHandle(newPtr: NonNull, newAlloc: A, releaseOldAsWeak: Boolean) {
        val oldBase = this.ptr.asPtr().rawAddress
        val oldAlloc = this.alloc
        this.disarmCleaner()
        this.ptr = newPtr
        this.alloc = newAlloc
        val newState =
            ArcHandleState(
                baseAddr = newPtr.asPtr().rawAddress,
                alloc = newAlloc,
                kind = ArcHandleKind.STRONG,
                armed = true,
            )
        this.handleState = newState
        this.resourceCleaner = kmRegisterResourceCleaner(this) { newState.release() }
        if (releaseOldAsWeak) {
            releaseWeakRef(oldBase, oldAlloc)
        } else {
            releaseStrongRef(oldBase, oldAlloc)
        }
    }

    override fun close() {
        this.drop()
    }

    public open fun inner(): ArcInner<T> {
        val baseAddr = this.ptr.asPtr().rawAddress
        return ArcInnerSlotTable.get<T>(baseAddr)?.inner
            ?: error("Arc points to unregistered or freed allocation at 0x${baseAddr.toString(16)}")
    }

    // Non-inlined part of `drop`.
    public open fun dropSlow() {
        val baseAddr = this.ptr.asPtr().rawAddress
        val entry = ArcInnerSlotTable.get<T>(baseAddr) ?: return
        try {
            dropValueIfNeeded(entry.inner.data)
        } finally {
            releaseWeakRef(baseAddr, this.alloc)
        }
    }

    /**
     * Makes a clone of the `Arc` pointer.
     *
     * This creates another pointer to the same allocation, increasing the
     * strong reference count.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * five
     * ```
     */
    public override fun clone(): Arc<T, A> {
        val oldSize = this.inner().strong.fetchAdd(Usize.ONE, Relaxed)
        if (oldSize > MAX_REFCOUNT) {
            kmAbort()
        }
        return Arc.fromInnerIn(this.ptr, kmCloneAlloc(this.alloc))
    }

    public override fun deref(): T = this.inner().data

    // The API of this pointer type enforces that if the `T` is pinned, then *all*
    // clones of this `Arc<T>` are wrapped as `Pin<Arc<T>>`. Since an `Arc<T>`
    // could be used to obtain an `Arc<T>` that is not wrapped in `Pin` (and later
    // used with `Arc.getMut`), this means that this type treats `Arc<T>` as
    // evidence that the `T` is not pinned. The implementations of various traits
    // are written accordingly. Since this type is not fundamental, downstream
    // crates cannot provide malicious implementations of any of the traits relevant
    // for `Pin`.

    /**
     * Drops the `Arc`.
     *
     * This will decrement the strong reference count. If the strong reference
     * count reaches zero then the only other references (if any) are
     * [Weak], so we `drop` the inner value.
     *
     * # Examples
     *
     * ```kotlin
     * open class Foo {
     *     public open fun drop() {
     *         println("dropped!")
     *     }
     * }
     * val foo = Foo()
     * val foo2 = foo
     * (foo).let { }
     * // Doesn't print anything
     * (foo2).let { }
     * // Prints "dropped!"
     * ```
     */
    public override fun drop() {
        if (!handleState.armed) return
        this.disarmCleaner()
        val baseAddr = this.ptr.asPtr().rawAddress
        val entry = ArcInnerSlotTable.get<T>(baseAddr) ?: return
        if (entry.inner.strong.fetchSub(Usize.ONE, Release) != Usize.ONE) {
            return
        }
        entry.inner.strong.load(Acquire)
        check(!entry.isStatic) {
            "Arcs backed by a static should never reach a strong count of 0. Likely decrement_strong_count or from_raw were called too many times."
        }
        this.dropSlow()
    }

    public override fun eq(other: Arc<T, A>): Boolean = this.deref() == other.deref()

    public override fun ne(other: Arc<T, A>): Boolean = !this.eq(other)

    /**
     * Equality for two `Arc`s.
     *
     * Two `Arc`s are equal if their inner values are equal, even if they are
     * stored in different allocation.
     *
     * If `T` also implements `Eq` (implying reflexivity of equality),
     * two `Arc`s that point to the same allocation are always equal.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * check(five == 5)
     * ```
     */
    public open fun eqPartialEq(other: Arc<T, A>): Boolean = this.eq(other)

    /**
     * Inequality for two `Arc`s.
     *
     * Two `Arc`s are not equal if their inner values are not equal.
     *
     * If `T` also implements `Eq` (implying reflexivity of equality),
     * two `Arc`s that point to the same value are always equal.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * check(five != 6)
     * ```
     */
    public open fun nePartialEq(other: Arc<T, A>): Boolean = this.ne(other)

    /**
     * Partial comparison for two `Arc`s.
     *
     * The two are compared by calling `partialCmp()` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.cmp.Ordering
     *
     * val five = 5
     * check(Ordering.Less == five.partialCmp(6))
     * ```
     */
    public open fun partialCmp(other: Arc<T, A>): Ordering? =
        kmPartialCompareValues(this.deref(), other.deref())?.let { arcOrderingFromCmpInt(it) }

    /**
     * Less-than comparison for two `Arc`s.
     *
     * The two are compared by calling `<` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * check(five < 6)
     * ```
     */
    public open fun lt(other: Arc<T, A>): Boolean = (this.partialCmp(other))?.isLt() == true

    /**
     * Less than or equal to' comparison for two `Arc`s.
     *
     * The two are compared by calling `<=` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * check(five <= 5)
     * ```
     */
    public open fun le(other: Arc<T, A>): Boolean = (this.partialCmp(other))?.isLe() == true

    /**
     * Greater-than comparison for two `Arc`s.
     *
     * The two are compared by calling `>` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * check(five > 4)
     * ```
     */
    public open fun gt(other: Arc<T, A>): Boolean = (this.partialCmp(other))?.isGt() == true

    /**
     * Greater than or equal to' comparison for two `Arc`s.
     *
     * The two are compared by calling `>=` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * check(five >= 5)
     * ```
     */
    public open fun ge(other: Arc<T, A>): Boolean = (this.partialCmp(other))?.isGe() == true

    /**
     * Comparison for two `Arc`s.
     *
     * The two are compared by calling `cmp()` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.cmp.Ordering
     *
     * val five = 5
     * check(Ordering.Less == five.cmp(6))
     * ```
     */
    public open fun cmp(other: Arc<T, A>): Ordering =
        arcOrderingFromCmpInt(kmCompareValues(this.deref(), other.deref()))

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        f.append(this.deref().toString())
        return Result.Ok(Unit)
    }

    public open fun fmtDebug(f: StringBuilder): Result<Unit, Unit> {
        f.append(this.deref().toString())
        return Result.Ok(Unit)
    }

    public open fun fmtPointer(f: StringBuilder): Result<Unit, Unit> {
        f.append(
            this.ptr
                .asPtr()
                .rawAddress
                .toString(16),
        )
        return Result.Ok(Unit)
    }

    public override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Arc<*, *>) return false
        return this.deref() == other.deref()
    }

    public override fun hashCode(): Int = this.deref()?.hashCode() ?: 0

    public override fun borrow(): T = this.deref()

    public override fun asRef(): T = this.deref()

    public companion object {
        public operator fun <T, A : Allocator> invoke(
            ptr: NonNull,
            phantom: Unit,
            alloc: A,
        ): Arc<T, A> =
            Arc<T, A>(
                ptrCtorArg = ptr,
                phantom = phantom,
                alloc = alloc,
            )

        public fun <T, A : Allocator> intoInnerWithAllocator(thisRef: Arc<T, A>): Pair<NonNull, A> {
            val ptr = thisRef.ptr
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            return Pair(ptr, alloc)
        }

        public fun <T, A : Allocator> fromInnerIn(ptr: NonNull, alloc: A): Arc<T, A> = Arc(ptr = ptr, phantom = Unit, alloc = alloc)

        public fun <T, A : Allocator> fromPtrIn(ptr: MutPtr, alloc: A): Arc<T, A> = Arc.fromInnerIn(NonNull.newUnchecked(ptr), alloc)

        /**
         * Constructs a new `Arc<T>` in the provided allocator.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val five = Arc.newIn(5, System)
         * }
         * ```
         */
        public fun <T, A : Allocator> newIn(
            data: T,
            alloc: A,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
        ): Arc<T, A> =
            when (val r = tryNewIn(data, alloc, typeLayoutT)) {
                is Result.Ok<*, *> -> r.okValue()
                is Result.Err<*, *> -> {
                    val layout =
                        if (typeLayoutT !is UnresolvedTypeLayout) {
                            arcinnerLayoutForValueLayout(Layout.fromSizeAlignUnchecked(typeLayoutT.sizeBytes.toUsize(), typeLayoutT.alignBytes.toUsize()))
                        } else {
                            ARC_HEADER_LAYOUT
                        }
                    handleAllocError(layout)
                }
            }

        /**
         * Constructs a new `Arc` with uninitialized contents in the provided allocator.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(getMutUnchecked)
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     var five = Arc.newUninitIn(System)
         *     val five1 = run {
         *         // Deferred initialization:
         *         Arc.getMutUnchecked(five).asMutPtr().write(5)
         *         five.assumeInit()
         *     }
         *     check(five1 == 5)
         * }
         * ```
         */
        public fun <T, A : Allocator> newUninitIn(alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Arc<MaybeUninit<T>, A> =
            when (val r = tryNewUninitIn(alloc, typeLayoutT)) {
                is Result.Ok<*, *> -> r.okValue()
                is Result.Err<*, *> -> handleAllocError(ARC_HEADER_LAYOUT)
            }

        /**
         * Constructs a new `Arc` with uninitialized contents, with the memory
         * being filled with `0` bytes, in the provided allocator.
         *
         * See [`MaybeUninit.zeroed`][zeroed] for examples of correct and incorrect usage
         * of this method.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val zero = Arc.newZeroedIn(System)
         *     val zero1 = zero.assumeInit()
         *     check(zero1 == 0)
         * }
         * ```
         *
         * [zeroed]: mem.MaybeUninit.zeroed
         */
        public fun <T, A : Allocator> newZeroedIn(alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Arc<MaybeUninit<T>, A> =
            when (val r = tryNewZeroedIn(alloc, typeLayoutT)) {
                is Result.Ok<*, *> -> r.okValue()
                is Result.Err<*, *> -> handleAllocError(ARC_HEADER_LAYOUT)
            }

        /**
         * Constructs a new `Arc<T, A>` in the given allocator while giving you a `Weak<T, A>` to the allocation,
         * to allow you to construct a `T` which holds a weak pointer to itself.
         *
         * Generally, a structure circularly referencing itself, either directly or
         * indirectly, should not hold a strong reference to itself to prevent a memory leak.
         * Using this function, you get access to the weak pointer during the
         * initialization of `T`, before the `Arc<T, A>` is created, such that you can
         * clone and store it inside the `T`.
         *
         * `newCyclicIn` first allocates the managed allocation for the `Arc<T, A>`,
         * then calls your closure, giving it a `Weak<T, A>` to this allocation,
         * and only afterwards completes the construction of the `Arc<T, A>` by placing
         * the `T` returned from your closure into the allocation.
         *
         * Since the new `Arc<T, A>` is not fully-constructed until `Arc<T, A>.newCyclicIn`
         * returns, calling [upgrade] on the weak reference inside your closure will
         * fail and result in a `None` value.
         *
         * # Panics
         *
         * If `dataFn` panics, the panic is propagated to the caller, and the
         * temporary [Weak.T] is dropped normally.
         *
         * # Example
         *
         * See [newCyclic]
         *
         * [newCyclic]: Arc.newCyclic
         * [upgrade]: Weak.upgrade
         */
        public fun <T, A : Allocator> newCyclicIn(dataFn: (Weak<T, A>) -> T, alloc: A): Arc<T, A> {
            val entryResult =
                allocateArcInnerEntry<MaybeUninit<T>, A>(
                    alloc = alloc,
                    valueLayout = Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE),
                    zeroed = false,
                    strongInit = 0,
                    weakInit = 1,
                    dataInit = { MaybeUninit.uninit(NativeHandleTypeLayout("T")) },
                )
            val entry =
                when (entryResult) {
                    is Result.Ok<*, *> -> entryResult.okValue()
                    is Result.Err<*, *> -> handleAllocError(ARC_HEADER_LAYOUT)
                }
            val baseAddr = entry.baseAddr
            val initPtr = NonNull.newUnchecked(MutPtr(baseAddr))
            val weak = Weak<T, A>(ptr = initPtr, alloc = kmCloneAlloc(alloc))
            weak.disarmCleaner()
            val data =
                try {
                    dataFn(weak)
                } catch (t: Throwable) {
                    releaseWeakRef(baseAddr, alloc)
                    throw t
                }
            ArcInnerSlotTable.replaceData(baseAddr, data)
            val prevValue = entry.inner.strong.fetchAdd(Usize.ONE, Release)
            check(prevValue == Usize.ZERO)
            return Arc.fromInnerIn(initPtr, alloc)
        }

        /**
         * Constructs a new `Pin<Arc<T, A>>` in the provided allocator. If `T` does not implement `Unpin`,
         * then `data` will be pinned in memory and unable to be moved.
         */
        public fun <T, A : StaticAllocator> pinIn(data: T, alloc: A): Pin<Arc<T, A>> {
            // SAFETY: We own and create the pinned pointer.
            return Pin.newUnchecked(Arc.newIn(data, alloc))
        }

        /**
         * Constructs a new `Pin<Arc<T, A>>` in the provided allocator, return an error if allocation
         * fails.
         */
        public fun <T, A : StaticAllocator> tryPinIn(data: T, alloc: A): Result<Pin<Arc<T, A>>, AllocError> {
            // SAFETY: We own and create the pinned pointer.
            return Result.Ok<Pin<Arc<T, A>>, AllocError>(
                Pin.newUnchecked(
                    when (val tryResult = Arc.tryNewIn(data, alloc)) {
                        is Result.Ok<*, *> -> tryResult.okValue()
                        is Result.Err<*, *> -> return Result.Err<Pin<Arc<T, A>>, AllocError>(tryResult.errValue())
                    },
                ),
            )
        }

        /**
         * Constructs a new `Arc<T, A>` in the provided allocator, returning an error if allocation fails.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry(): Result<Unit> {
         *     val five = Arc.tryNewIn(5, System).getOrElse { return Result.failure(it) }
         *     return Result.success(Unit)
         * }
         * ```
         */
        public fun <T, A : Allocator> tryNewIn(
            data: T,
            alloc: A,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
        ): Result<Arc<T, A>, AllocError> {
            val valueLayout =
                if (typeLayoutT !is UnresolvedTypeLayout) {
                    Layout.fromSizeAlignUnchecked(typeLayoutT.sizeBytes.toUsize(), typeLayoutT.alignBytes.toUsize())
                } else {
                    Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
                }
            val entryResult =
                allocateArcInnerEntry(
                    alloc = alloc,
                    valueLayout = valueLayout,
                    zeroed = false,
                    strongInit = 1,
                    weakInit = 1,
                    dataInit = { data },
                    typeLayout = typeLayoutT,
                )
            val entry =
                when (entryResult) {
                    is Result.Ok<*, *> -> entryResult.okValue()
                    is Result.Err<*, *> -> return Result.Err(entryResult.errValue())
                }
            return Result.Ok(Arc.fromInnerIn(NonNull.newUnchecked(MutPtr(entry.baseAddr)), alloc))
        }

        /**
         * Constructs a new `Arc` with uninitialized contents, in the provided allocator, returning an
         * error if allocation fails.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * @feature(getMutUnchecked)
         * public fun doctestEntry(): Result<Unit> {
         *     var five = Arc.tryNewUninitIn(System).getOrElse { return Result.failure(it) }
         *     val five1 = run {
         *         // Deferred initialization:
         *         Arc.getMutUnchecked(five).asMutPtr().write(5)
         *         five.assumeInit()
         *     }
         *     check(five1 == 5)
         *     return Result.success(Unit)
         * }
         * ```
         */
        public fun <T, A : Allocator> tryNewUninitIn(alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Arc<MaybeUninit<T>, A>, AllocError> {
            val valueLayout =
                if (typeLayoutT !is UnresolvedTypeLayout) {
                    Layout.fromSizeAlignUnchecked(typeLayoutT.sizeBytes.toUsize(), typeLayoutT.alignBytes.toUsize())
                } else {
                    Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
                }
            val entryResult =
                allocateArcInnerEntry<MaybeUninit<T>, A>(
                    alloc = alloc,
                    valueLayout = valueLayout,
                    zeroed = false,
                    strongInit = 1,
                    weakInit = 1,
                    dataInit = { MaybeUninit.uninit(NativeHandleTypeLayout("T")) },
                )
            val entry =
                when (entryResult) {
                    is Result.Ok<*, *> -> entryResult.okValue()
                    is Result.Err<*, *> -> return Result.Err(entryResult.errValue())
                }
            return Result.Ok(Arc.fromPtrIn(MutPtr(entry.baseAddr), alloc))
        }

        /**
         * Constructs a new `Arc` with uninitialized contents, with the memory
         * being filled with `0` bytes, in the provided allocator, returning an error if allocation
         * fails.
         *
         * See [`MaybeUninit.zeroed`][zeroed] for examples of correct and incorrect usage
         * of this method.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry(): Result<Unit> {
         *     val zero = Arc.tryNewZeroedIn(System).getOrElse { return Result.failure(it) }
         *     val zero1 = zero.assumeInit()
         *     check(zero1 == 0)
         *     return Result.success(Unit)
         * }
         * ```
         *
         * [zeroed]: mem.MaybeUninit.zeroed
         */
        public fun <T, A : Allocator> tryNewZeroedIn(alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Arc<MaybeUninit<T>, A>, AllocError> {
            val valueLayout =
                if (typeLayoutT !is UnresolvedTypeLayout) {
                    Layout.fromSizeAlignUnchecked(typeLayoutT.sizeBytes.toUsize(), typeLayoutT.alignBytes.toUsize())
                } else {
                    Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
                }
            val entryResult =
                allocateArcInnerEntry<MaybeUninit<T>, A>(
                    alloc = alloc,
                    valueLayout = valueLayout,
                    zeroed = true,
                    strongInit = 1,
                    weakInit = 1,
                    dataInit = { MaybeUninit.uninit(NativeHandleTypeLayout("T")) },
                )
            val entry =
                when (entryResult) {
                    is Result.Ok<*, *> -> entryResult.okValue()
                    is Result.Err<*, *> -> return Result.Err(entryResult.errValue())
                }
            return Result.Ok(Arc.fromPtrIn(MutPtr(entry.baseAddr), alloc))
        }

        /**
         * Returns the inner value, if the `Arc` has exactly one strong reference.
         *
         * Otherwise, an [Err] is returned with the same `Arc` that was
         * passed in.
         *
         * This will succeed even if there are outstanding weak references.
         *
         * It is strongly recommended to use [Arc.intoInner] instead if you don't
         * keep the `Arc` in the [Err] case.
         * Immediately dropping the [Err]-value, as the expression
         * `Arc.tryUnwrap(this).ok()` does, can cause the strong count to
         * drop to zero and the inner value of the `Arc` to be dropped.
         * For instance, if two threads execute such an expression in parallel,
         * there is a race condition without the possibility of unsafety:
         * The threads could first both check whether they own the last instance
         * in `Arc.tryUnwrap`, determine that they both do not, and then both
         * discard and drop their instance in the call to [`ok`][Result.ok].
         * In this scenario, the value inside the `Arc` is safely destroyed
         * by exactly one of the threads, but neither thread will ever be able
         * to use the value.
         *
         * # Examples
         *
         * ```kotlin
         * val x = 3
         * check(Arc.tryUnwrap(x) == Result.success(3))
         * val x1 = 4
         * val y = x1
         * check(Arc.tryUnwrap(x1).unwrapErr() == 4)
         * ```
         */
        public fun <T, A : Allocator> tryUnwrap(thisRef: Arc<T, A>): Result<T, Arc<T, A>> {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val entry =
                ArcInnerSlotTable.get<T>(baseAddr)
                    ?: error("Arc points to unregistered or freed allocation at 0x${baseAddr.toString(16)}")
            if (entry.inner.strong
                    .compareExchange(Usize.ONE, Usize.ZERO, Acquire, Relaxed)
                    .isErr()
            ) {
                return Result.Err(thisRef)
            }
            check(!entry.isStatic) {
                "Arcs backed by a static should never reach a strong count of 0."
            }
            val elem = entry.inner.data
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            releaseWeakRef(baseAddr, alloc)
            return Result.Ok(elem)
        }

        /**
         * Returns the inner value, if the `Arc` has exactly one strong reference.
         *
         * Otherwise, [None] is returned and the `Arc` is dropped.
         *
         * This will succeed even if there are outstanding weak references.
         *
         * If `Arc.intoInner` is called on every clone of this `Arc`,
         * it is guaranteed that exactly one of the calls returns the inner value.
         * This means in particular that the inner value is not dropped.
         *
         * [Arc.tryUnwrap] is conceptually similar to `Arc.intoInner`, but it
         * is meant for different use-cases. If used as a direct replacement
         * for `Arc.intoInner` anyway, such as with the expression
         * <code>[Arc.tryUnwrap]\(this).[ok][Result.ok]()</code>, then it does
         * **not** give the same guarantee as described in the previous paragraph.
         * For more information, see the examples below and read the documentation
         * of [Arc.tryUnwrap].
         *
         * # Examples
         *
         * Minimal example demonstrating the guarantee that `Arc.intoInner` gives.
         * ```ignore-wasm
         * use std.sync.Arc;
         *
         * let x = Arc.new(3);
         * let y = Arc.clone(&x);
         *
         * // Two threads calling `Arc.intoInner` on both clones of an `Arc`:
         * let xThread = std.thread.spawn(|| Arc.intoInner(x));
         * let yThread = std.thread.spawn(|| Arc.intoInner(y));
         *
         * let xInnerValue = xThread.join().unwrap();
         * let yInnerValue = yThread.join().unwrap();
         *
         * // One of the threads is guaranteed to receive the inner value:
         * assert(matches(
         *     (xInnerValue, yInnerValue),
         *     (None, Some(3)) | (Some(3), None)
         * ));
         * // The result could also be `(None, None)` if the threads called
         * // `Arc.tryUnwrap(x).ok()` and `Arc.tryUnwrap(y).ok()` instead.
         * ```
         *
         * A more practical example demonstrating the need for `Arc.intoInner`:
         * ```ignore-wasm
         * use std.sync.Arc;
         *
         * // Definition of a simple singly linked list using `Arc`:
         * @derive(Clone)
         * struct LinkedList<T>(Option<Arc<Node<T>>>);
         * struct Node<T>(T, Option<Arc<Node<T>>>);
         *
         * // Dropping a long `LinkedList<T>` relying on the destructor of `Arc`
         * // can cause a stack overflow. To prevent this, we can provide a
         * // manual `Drop` implementation that does the destruction in a loop:
         * impl<T> Drop for LinkedList<T> {
         *     fn drop(self) {
         *         let mut link = self.0.take();
         *         while let Some(arcNode) = link.take() {
         *             if let Some(Node(_value, next)) = Arc.intoInner(arcNode) {
         *                 link = next;
         *             }
         *         }
         *     }
         * }
         *
         * // Implementation of `new` and `push` omitted
         * impl<T> LinkedList<T> {
         *     / * ... * /
         * #   fn new() -> Self {
         * #       LinkedList(None)
         * #   }
         * #   fn push(self, x: T) {
         * #       self.0 = Some(Arc.new(Node(x, self.0.take())));
         * #   }
         * }
         *
         * // The following code could have still caused a stack overflow
         * // despite the manual `Drop` impl if that `Drop` impl had used
         * // `Arc.tryUnwrap(arc).ok()` instead of `Arc.intoInner(arc)`.
         *
         * // Create a long list and clone it
         * let mut x = LinkedList.new();
         * let size = 100000;
         * # let size = if cfg(miri) { 100 } else { size };
         * for i in 0..size {
         *     x.push(i); // Adds i to the front of x
         * }
         * let y = x.clone();
         *
         * // Drop the clones in parallel
         * let xThread = std.thread.spawn(|| drop(x));
         * let yThread = std.thread.spawn(|| drop(y));
         * xThread.join().unwrap();
         * yThread.join().unwrap();
         * ```
         */
        public fun <T, A : Allocator> intoInner(thisRef: Arc<T, A>): T? {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val entry = ArcInnerSlotTable.get<T>(baseAddr) ?: return null
            if (entry.inner.strong.fetchSub(Usize.ONE, Release) != Usize.ONE) {
                thisRef.disarmCleaner()
                return null
            }
            entry.inner.strong.load(Acquire)
            check(!entry.isStatic) {
                "Arcs backed by a static should never reach a strong count of 0."
            }
            val inner = entry.inner.data
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            releaseWeakRef(baseAddr, alloc)
            return inner
        }

        /**
         * Maps the value in an `Arc`, reusing the allocation if possible.
         *
         * `f` is called on a reference to the value in the `Arc`, and the result is returned, also in
         * an `Arc`.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `Arc.map(a, f)` instead of `r.map(a)`. This
         * is so that there is no conflict with a method on the inner type.
         *
         * # Examples
         *
         * ```kotlin
         * val r = 7
         * val new = Arc.map(r, { i -> i + 7 })
         * check(new == 14)
         * ```
         */
        public fun <T, A : Allocator, U> map(
            thisRef: Arc<T, A>,
            f: (T) -> U,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
            typeLayoutU: TypeLayout<U> = UnresolvedTypeLayout(),
        ): Arc<U, A> {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val slot = ArcInnerSlotTable.get<T>(baseAddr)
            if (slot != null &&
                hasMatchingConcreteArcLayout(typeLayoutT, typeLayoutU) &&
                Arc.isUnique(thisRef)
            ) {
                val (ptr, alloc) = Arc.intoInnerWithAllocator(thisRef)
                val mapped = f(slot.inner.data)
                ArcInnerSlotTable.replaceData(baseAddr, mapped, typeLayoutU)
                return Arc.fromInnerIn(ptr, alloc)
            }
            val output = f(thisRef.deref())
            val alloc1 = kmCloneAlloc(thisRef.alloc)
            thisRef.drop()
            return Arc.newIn(output, alloc1, typeLayoutU)
        }

        /**
         * Attempts to map the value in an `Arc`, reusing the allocation if possible.
         *
         * `f` is called on a reference to the value in the `Arc`, and if the operation succeeds, the
         * result is returned, also in an `Arc`.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `Arc.tryMap(a, f)` instead of `a.tryMap(f)`. This
         * is so that there is no conflict with a method on the inner type.
         *
         * # Examples
         *
         * ```kotlin
         * @feature(smartPointerTryMap)
         * public fun doctestEntry() {
         *     val b = 7
         *     val new = Arc.tryMap(b, { i -> UInt.tryFrom(i) }).unwrap()
         *     check(new == 7)
         * }
         * ```
         */
        public fun <Output, Residual, T, A : Allocator> tryMap(
            thisRef: Arc<T, A>,
            f: (T) -> Result<Output, Residual>,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
            typeLayoutOutput: TypeLayout<Output> = UnresolvedTypeLayout(),
        ): Result<Arc<Output, A>, Residual> {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val slot = ArcInnerSlotTable.get<T>(baseAddr)
            if (slot != null &&
                hasMatchingConcreteArcLayout(typeLayoutT, typeLayoutOutput) &&
                Arc.isUnique(thisRef)
            ) {
                val mapped: Output =
                    when (val tryResult = f(slot.inner.data)) {
                        is Result.Ok -> tryResult.value
                        is Result.Err -> {
                            thisRef.drop()
                            return Result.Err(tryResult.value)
                        }
                    }
                val (ptr, alloc) = Arc.intoInnerWithAllocator(thisRef)
                ArcInnerSlotTable.replaceData(baseAddr, mapped, typeLayoutOutput)
                return Result.Ok(Arc.fromInnerIn(ptr, alloc))
            }
            val output: Output =
                when (val tryResult = f(thisRef.deref())) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> {
                        thisRef.drop()
                        return Result.Err(tryResult.value)
                    }
                }
            val alloc1 = kmCloneAlloc(thisRef.alloc)
            thisRef.drop()
            return Result.Ok(Arc.newIn(output, alloc1, typeLayoutOutput))
        }

        // @unstable(feature = "allocatorExt", issue = "163177", impliedBy = "allocatorApi")

        /**
         * Constructs a new `Arc<T>` with a clone of `value` in the provided allocator.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(cloneFromRef)
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val hello: String = Arc.cloneFromRefIn("hello", System)
         * }
         * ```
         */
        public fun <T, A : Allocator> cloneFromRefIn(value: T, alloc: A): Arc<T, A> {
            val inProgress: UniqueArcUninit<T, A> = UniqueArcUninit.new(value, alloc)
            return try {
                if (value is CloneToUninit) {
                    value.cloneToUninit(inProgress.dataPtr().cast())
                }
                ArcInnerSlotTable.replaceData(inProgress.ptr.asPtr().rawAddress, kmCloneValue(value))
                inProgress.intoArc()
            } catch (t: Throwable) {
                inProgress.drop()
                throw t
            }
        }

        // @unstable(feature = "allocatorExt", issue = "163177", impliedBy = "allocatorApi")

        /**
         * Constructs a new `Arc<T>` with a clone of `value` in the provided allocator, returning an error if allocation fails
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(cloneFromRef)
         * @feature(allocatorExt)
         * public fun doctestEntry(): Result<Unit> {
         *     val hello: String = Arc.tryCloneFromRefIn("hello", System).getOrElse { return Result.failure(it) }
         *     return Result.success(Unit)
         * }
         * ```
         */
        public fun <T, A : Allocator> tryCloneFromRefIn(value: T, alloc: A): Result<Arc<T, A>, AllocError> {
            val inProgress: UniqueArcUninit<T, A> =
                when (val tryResult = UniqueArcUninit.tryNew(value, alloc)) {
                    is Result.Ok<*, *> -> tryResult.okValue()
                    is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
                }
            val initializedClone =
                try {
                    if (value is CloneToUninit) {
                        value.cloneToUninit(inProgress.dataPtr().cast())
                    }
                    ArcInnerSlotTable.replaceData(inProgress.ptr.asPtr().rawAddress, kmCloneValue(value))
                    inProgress.intoArc()
                } catch (t: Throwable) {
                    inProgress.drop()
                    throw t
                }
            return Result.Ok(initializedClone)
        }

        /**
         * Returns a reference to the underlying allocator.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `Arc.allocator(a)` instead of `a.allocator()`. This
         * is so that there is no conflict with a method on the inner type.
         */
        public fun <T, A : Allocator> allocator(thisRef: Arc<T, A>): A = thisRef.alloc

        /**
         * Consumes the `Arc`, returning the wrapped pointer and allocator.
         *
         * To avoid a memory leak the pointer must be converted back to an `Arc` using
         * [Arc.fromRawIn].
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val x = Arc.newIn("hello".toOwned(), System)
         *     val (ptr, alloc) = Arc.intoRawWithAllocator(x)
         *     check(ptr == "hello")
         *     val x1 = Arc.fromRawIn(ptr, alloc)
         *     check(x1 == "hello")
         * }
         * ```
         */
        public fun <T, A : Allocator> intoRawWithAllocator(thisRef: Arc<T, A>): Pair<ConstPtr, A> {
            val ptr = Arc.asPtr(thisRef)
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            return Pair(ptr, alloc)
        }

        /**
         * Provides a raw pointer to the data.
         *
         * The counts are not affected in any way and the `Arc` is not consumed. The pointer is valid for
         * as long as there are strong counts in the `Arc`.
         *
         * # Examples
         *
         * ```kotlin
         * val x = "hello".toOwned()
         * val y = x
         * val xPtr = Arc.asPtr(x)
         * check(xPtr == Arc.asPtr(y))
         * check(xPtr == "hello")
         * ```
         */
        public fun <T, A : Allocator> asPtr(thisRef: Arc<T, A>): ConstPtr {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val entry = ArcInnerSlotTable.get<T>(baseAddr)
            return ConstPtr(entry?.dataAddr() ?: (baseAddr + ARC_HEADER_BYTES.toLong()), thisRef.ptr.asPtr().rawMeta)
        }

        /**
         * Constructs an `Arc<T, A>` from a raw pointer.
         *
         * The raw pointer must have been previously returned by a call to [`Arc<U,
         * A>::intoRaw`][intoRaw] or [`Arc<U, A>::intoRawWithAllocator`][intoRawWithAllocator].
         *
         * # Safety
         *
         * * Creating a `Arc<T, A>` from a pointer other than one returned from
         *   [`Arc.U.A.intoRaw`][intoRaw] or [`Arc.U.A.intoRawWithAllocator`][intoRawWithAllocator]
         *   is undefined behavior.
         * * If `U` is sized, it must have the same size and alignment as `T`. This
         *   is trivially true if `U` is `T`.
         * * If `U` is unsized, its data pointer must have the same size and
         *   alignment as `T`. This is trivially true if `Arc<U, A>` was constructed
         *   through `Arc<T, A>` and then converted to `Arc<U, A>` through an [unsized
         *   coercion].
         * * Note that if `U` or `U`s data pointer is not `T` but has the same size
         *   and alignment, this is basically like transmuting references of
         *   different types. See [`mem.transmute`][reinterpret] for more information
         *   on what restrictions apply in this case.
         * * The raw pointer must point to a block of memory allocated by `alloc`
         * * The user of `fromRaw` has to make sure a specific value of `T` is only
         *   dropped once.
         *
         * This function is unchecked because improper use may lead to memory unsafety,
         * even if the returned `Arc<T>` is never accessed.
         *
         * [intoRaw]: Arc.intoRaw
         * [intoRawWithAllocator]: Arc.intoRawWithAllocator
         * [unsized coercion]: https://doc.rust-lang.org/reference/type-coercions.html#unsized-coercions
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val x = Arc.newIn("hello".toOwned(), System)
         *     val (xPtr, alloc) = Arc.intoRawWithAllocator(x)
         *     run {
         *         // Convert back to an `Arc` to prevent leak.
         *         val x1 = Arc.fromRawIn(xPtr, System)
         *         check(x1 == "hello")
         *         // Further calls to `Arc.fromRaw(xPtr)` would be memory-unchecked.
         *     }
         *     // The memory was freed when `x` went out of scope above, so `xPtr` is now dangling!
         * }
         * ```
         *
         * Convert a slice back into its original array:
         *
         * ```kotlin
         * @file:OptIn(ExperimentalUnsignedTypes.cls)
         *
         * import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val x: List<UInt> = Arc.newIn(listOf(1, 2, 3), System)
         *     val xPtr: ConstPtr = Arc.intoRawWithAllocator(x).first
         *     run {
         *         val x1: UIntArray = Arc.fromRawIn(ConstPtr((xPtr).rawAddress), System)
         *         check(x1 == listOf(1, 2, 3))
         *     }
         * }
         * ```
         */
        public fun <T, A : Allocator> fromRawIn(ptr: ConstPtr, alloc: A): Arc<T, A> {
            val baseAddr = ArcInnerSlotTable.resolveBaseAddr(ptr)
            return Arc.fromPtrIn(MutPtr(baseAddr, ptr.rawMeta), alloc)
        }

        /**
         * Creates a new [Weak] pointer to this allocation.
         *
         * # Examples
         *
         * ```kotlin
         * val five = 5
         * val weakFive = Arc.downgrade(five)
         * ```
         */
        public fun <T, A : AllocatorClone> downgrade(thisRef: Arc<T, A>): Weak<T, A> {
            var cur = thisRef.inner().weak.load(Relaxed)
            while (true) {
                if (cur == Usize.MAX) {
                    kmSpinLoopHint()
                    cur = thisRef.inner().weak.load(Relaxed)
                    continue
                }
                if (cur > MAX_REFCOUNT) {
                    panicArcOverflow()
                }
                when (val matchVal = thisRef.inner().weak.compareExchangeWeak(cur, cur + Usize.ONE, Acquire, Relaxed)) {
                    is Result.Ok<*, *> -> {
                        check(!isDangling((thisRef.ptr.asPtr()).asConstPtr()))
                        return Weak(ptr = thisRef.ptr, alloc = kmCloneAlloc(thisRef.alloc))
                    }
                    is Result.Err<*, *> -> {
                        cur = matchVal.errValue()
                    }
                }
            }
        }

        /**
         * Gets the number of [Weak] pointers to this allocation.
         *
         * # Safety
         *
         * This method by itself is safe, but using it correctly requires extra care.
         * Another thread can change the weak count at any time,
         * including potentially between calling this method and acting on the result.
         *
         * # Examples
         *
         * ```kotlin
         * val five = 5
         * val weakFive = Arc.downgrade(five)
         * // This assertion is deterministic because we haven't shared
         * // the `Arc` or `Weak` between threads.
         * check(1 == Arc.weakCount(five))
         * ```
         */
        public fun <T, A : Allocator> weakCount(thisRef: Arc<T, A>): Usize {
            val cnt = thisRef.inner().weak.load(Relaxed)
            // If the weak count is currently locked, the value of the
            // count was 0 just before taking the lock.
            return if (cnt == Usize.MAX) {
                Usize.ZERO
            } else {
                cnt - Usize.ONE
            }
        }

        /**
         * Gets the number of strong (`Arc`) pointers to this allocation.
         *
         * # Safety
         *
         * This method by itself is safe, but using it correctly requires extra care.
         * Another thread can change the strong count at any time,
         * including potentially between calling this method and acting on the result.
         *
         * # Examples
         *
         * ```kotlin
         * val five = 5
         * val alsoFive = five
         * // This assertion is deterministic because we haven't shared
         * // the `Arc` between threads.
         * check(2 == Arc.strongCount(five))
         * ```
         */
        public fun <T, A : Allocator> strongCount(thisRef: Arc<T, A>): Usize =
            thisRef
                .inner()
                .strong
                .load(Relaxed)

        /**
         * Increments the strong reference count on the `Arc<T>` associated with the
         * provided pointer by one.
         *
         * # Safety
         *
         * The pointer must have been obtained through `Arc.intoRaw` and must satisfy the
         * same layout requirements specified in [`Arc.fromRawIn`][fromRawIn].
         * The associated `Arc` instance must be valid (i.e. the strong count must be at
         * least 1) for the duration of this method, and `ptr` must point to a block of memory
         * allocated by `alloc`.
         *
         * [fromRawIn]: Arc.fromRawIn
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val five = Arc.newIn(5, System)
         *     run {
         *         val (ptr, alloc) = Arc.intoRawWithAllocator(five)
         *         Arc.incrementStrongCountIn(ptr, System)
         *         // This assertion is deterministic because we haven't shared
         *         // the `Arc` between threads.
         *         val five1 = Arc.fromRawIn(ptr, System)
         *         check(2 == Arc.strongCount(five1))
         *     }
         * }
         * ```
         */
        public fun <A : AllocatorClone> incrementStrongCountIn(ptr: ConstPtr, alloc: A) {
            val temp = Arc.fromRawIn<Any?, A>(ptr, alloc)
            val cloned = temp.clone()
            temp.disarmCleaner()
            cloned.disarmCleaner()
        }

        /**
         * Decrements the strong reference count on the `Arc<T>` associated with the
         * provided pointer by one.
         *
         * # Safety
         *
         * The pointer must have been obtained through `Arc.intoRaw` and must satisfy the
         * same layout requirements specified in [`Arc.fromRawIn`][fromRawIn].
         * The associated `Arc` instance must be valid (i.e. the strong count must be at
         * least 1) when invoking this method, and `ptr` must point to a block of memory
         * allocated by `alloc`. This method can be used to release the final
         * `Arc` and backing storage, but **should not** be called after the final `Arc` has been
         * released.
         *
         * [fromRawIn]: Arc.fromRawIn
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val five = Arc.newIn(5, System)
         *     run {
         *         val (ptr, alloc) = Arc.intoRawWithAllocator(five)
         *         Arc.incrementStrongCountIn(ptr, System)
         *         // Those assertions are deterministic because we haven't shared
         *         // the `Arc` between threads.
         *         val five1 = Arc.fromRawIn(ptr, System)
         *         check(2 == Arc.strongCount(five1))
         *         Arc.decrementStrongCountIn(ptr, System)
         *         check(1 == Arc.strongCount(five1))
         *     }
         * }
         * ```
         */
        public fun <A : Allocator> decrementStrongCountIn(ptr: ConstPtr, alloc: A) {
            Arc.fromRawIn<Any?, A>(ptr, alloc).drop()
        }

        /**
         * Returns `true` if the two `Arc`s point to the same allocation in a vein similar to
         * [ptr.eq]. This function ignores the metadata of  `dynamic Trait` pointers.
         *
         * # Examples
         *
         * ```kotlin
         * val five = 5
         * val sameFive = five
         * val otherFive = 5
         * check(Arc.ptrEq(five, sameFive))
         * check(!Arc.ptrEq(five, otherFive))
         * ```
         */
        public fun <T, A : Allocator> ptrEq(thisRef: Arc<T, A>, other: Arc<T, A>): Boolean = addrEq((thisRef.ptr.asPtr()).asConstPtr(), (other.ptr.asPtr()).asConstPtr())

        /**
         * Allocates an `ArcInner<T>` with sufficient space for an unsized inner value.
         */
        public fun <A : Allocator> allocateForPtrIn(ptr: ConstPtr, alloc: A): MutPtr = Arc.allocateForLayout(Layout.forValueRaw(ptr), { layout -> alloc.allocate(layout) }, { mem -> mem })

        public fun <T, A : Allocator> fromBoxIn(src: Box<T, A>): Arc<T, A> {
            val value = src.deref()
            val layout = src.allocState.layout
            val typeLayout = src.typeLayout
            val (bptr, alloc) = Box.intoRawWithAllocator(src)
            if (layout.size() > Usize.ZERO && bptr.rawAddress != 0L) {
                alloc.deallocate(NonNull.newUnchecked(bptr), layout)
            }
            return Arc.newIn(value, alloc, typeLayout)
        }

        /**
         * Makes a mutable reference into the given `Arc`.
         *
         * If there are other `Arc` pointers to the same allocation, then `makeMut` will
         * [clone] the inner value to a new allocation to ensure unique ownership.  This is also
         * referred to as clone-on-write.
         *
         * However, if there are no other `Arc` pointers to this allocation, but some [Weak]
         * pointers, then the [Weak] pointers will be dissociated and the inner value will not
         * be cloned.
         *
         * See also [getMut], which will fail rather than cloning the inner value
         * or dissociating [Weak] pointers.
         *
         * [clone]: Clone.clone
         * [getMut]: Arc.getMut
         *
         * # Examples
         *
         * ```kotlin
         * var data = 5
         * Arc.makeMut(data) += 1
         * // Won't clone anything
         * var otherData = data
         * // Won't clone inner data
         * Arc.makeMut(data) += 1
         * // Clones inner data
         * Arc.makeMut(data) += 1
         * // Won't clone anything
         * Arc.makeMut(otherData) *= 2
         * // Won't clone anything
         * // Now `data` and `otherData` point to different allocations.
         * check(data == 8)
         * check(otherData == 12)
         * ```
         *
         * [Weak] pointers will be dissociated:
         *
         * ```kotlin
         * var data = 75
         * val weak = Arc.downgrade(data)
         * check(75 == data)
         * check(75 == weak.upgrade().unwrap())
         * Arc.makeMut(data) += 1
         * check(76 == data)
         * check(weak.upgrade() == null)
         * ```
         */
        public fun <T, A : Allocator> makeMut(thisRef: Arc<T, A>): T {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val existingEntry =
                ArcInnerSlotTable.get<T>(baseAddr)
                    ?: error("Arc points to unregistered or freed allocation at 0x${baseAddr.toString(16)}")
            if (existingEntry.inner.strong
                    .compareExchange(Usize.ONE, Usize.ZERO, Acquire, Relaxed)
                    .isErr()
            ) {
                val clonedAlloc = kmCloneAlloc(thisRef.alloc)
                val clonedValue = kmCloneValue(existingEntry.inner.data)
                val valueLayout =
                    if (existingEntry.allocLayout.size() > existingEntry.dataOffset) {
                        Layout.fromSizeAlignUnchecked(existingEntry.allocLayout.size() - existingEntry.dataOffset, existingEntry.allocLayout.align())
                    } else {
                        Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
                    }
                val newEntryResult =
                    allocateArcInnerEntry(
                        alloc = clonedAlloc,
                        valueLayout = valueLayout,
                        zeroed = false,
                        strongInit = 1,
                        weakInit = 1,
                        dataInit = { clonedValue },
                        typeLayout = existingEntry.typeLayout,
                        sliceLen = existingEntry.sliceLen,
                    )
                val newEntry =
                    when (newEntryResult) {
                        is Result.Ok<*, *> -> newEntryResult.okValue()
                        is Result.Err<*, *> -> handleAllocError(arcinnerLayoutForValueLayout(valueLayout))
                    }
                thisRef.rebindHandle(NonNull.newUnchecked(MutPtr(newEntry.baseAddr)), clonedAlloc, releaseOldAsWeak = false)
            } else if (existingEntry.inner.weak.load(Relaxed) != Usize.ONE) {
                val movedValue = existingEntry.inner.data
                val valueLayout =
                    if (existingEntry.allocLayout.size() > existingEntry.dataOffset) {
                        Layout.fromSizeAlignUnchecked(existingEntry.allocLayout.size() - existingEntry.dataOffset, existingEntry.allocLayout.align())
                    } else {
                        Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
                    }
                val newEntry =
                    try {
                        val clonedAlloc = kmCloneAlloc(thisRef.alloc)
                        val res =
                            allocateArcInnerEntry(
                                alloc = clonedAlloc,
                                valueLayout = valueLayout,
                                zeroed = false,
                                strongInit = 1,
                                weakInit = 1,
                                dataInit = { movedValue },
                                typeLayout = existingEntry.typeLayout,
                                sliceLen = existingEntry.sliceLen,
                            )
                        val e =
                            when (res) {
                                is Result.Ok<*, *> -> res.okValue()
                                is Result.Err<*, *> -> handleAllocError(arcinnerLayoutForValueLayout(valueLayout))
                            }
                        Pair(e, clonedAlloc)
                    } catch (t: Throwable) {
                        existingEntry.inner.strong.store(Usize.ONE, Release)
                        throw t
                    }
                thisRef.rebindHandle(NonNull.newUnchecked(MutPtr(newEntry.first.baseAddr)), newEntry.second, releaseOldAsWeak = true)
            } else {
                existingEntry.inner.strong.store(Usize.ONE, Release)
            }
            return Arc.getMutUnchecked(thisRef)
        }

        /**
         * If we have the only reference to `T` then unwrap it. Otherwise, clone `T` and return the
         * clone.
         *
         * Assuming `arcT` is of type `Arc<T>`, this function is functionally equivalent to
         * `(* arcT).clone()`, but will avoid cloning the inner value where possible.
         *
         * # Examples
         *
         * ```kotlin
         * val inner = "test"
         * val ptr = inner.asPtr()
         * val arc = inner
         * val inner1 = Arc.unwrapOrClone(arc)
         * // The inner value was not cloned
         * check(eq(ptr, inner1.asPtr()))
         * val arc1 = inner1
         * val arc2 = arc1.clone()
         * val inner2 = Arc.unwrapOrClone(arc1)
         * // Because there were 2 references, we had to clone the inner value.
         * check(!eq(ptr, inner2.asPtr()))
         * // `arc2` is the last reference, so when we unwrap it we get back
         * // the original `String`.
         * val inner3 = Arc.unwrapOrClone(arc2)
         * check(eq(ptr, inner3.asPtr()))
         * ```
         */
        public fun <T, A : Allocator> unwrapOrClone(thisRef: Arc<T, A>): T =
            Arc.tryUnwrap(thisRef).unwrapOrElse({ arc ->
                val cloned = kmCloneValue(arc.deref())
                arc.drop()
                cloned
            })

        /**
         * Returns a mutable reference into the given `Arc`, if there are
         * no other `Arc` or [Weak] pointers to the same allocation.
         *
         * Returns [None] otherwise, because it is not safe to
         * mutate a shared value.
         *
         * See also [`makeMut`][makeMut], which will [`clone`][clone]
         * the inner value when there are other `Arc` pointers.
         *
         * [makeMut]: Arc.makeMut
         * [clone]: Clone.clone
         *
         * # Examples
         *
         * ```kotlin
         * var x = 3
         * Arc.getMut(x).unwrap() = 4
         * check(x == 4)
         * val y = x
         * check(Arc.getMut(x) == null)
         * ```
         */
        public fun <T, A : Allocator> getMut(thisRef: Arc<T, A>): T? =
            if (Arc.isUnique(thisRef)) {
                // SAFETY: We're guaranteed that the pointer
                // returned is the *only* pointer that will ever be returned to T. Our
                // reference count is guaranteed to be 1 at this point, and we required
                // the Arc itself to be , so we're returning the only possible
                // reference to the inner data.
                Arc.getMutUnchecked(thisRef)
            } else {
                null
            }

        /**
         * Returns a mutable reference into the given `Arc`,
         * without any check.
         *
         * See also [getMut], which is safe and does appropriate checks.
         *
         * [getMut]: Arc.getMut
         *
         * # Safety
         *
         * If any other `Arc` or [Weak] pointers to the same allocation exist, then
         * they must not be dereferenced or have active borrows for the duration
         * of the returned borrow, and their inner type must be exactly the same as the
         * inner type of this Arc (including scopes). This is trivially the case if no
         * such pointers exist, for example immediately after `Arc.new`.
         *
         * # Examples
         *
         * ```kotlin
         * @feature(getMutUnchecked)
         * public fun doctestEntry() {
         *     var x = ""
         *     Arc.getMutUnchecked(x).pushStr("foo")
         *     check(x == "foo")
         * }
         * ```
         * Other `Arc` pointers to the same allocation must be to the same type.
         * ```kotlin
         * @feature(getMutUnchecked)
         * public fun doctestEntry() {
         *     val x: String = Arc.from("Hello, world!")
         *     var y: List<UByte> = x.clone().into()
         *     run {
         *         // this is Undefined Behavior, because x's inner type is str, not [u8]
         *         Arc.getMutUnchecked(y).fill(0xff)
         *         // 0xff is invalid in UTF-8
         *     }
         *     println("$x")
         *     // Invalid UTF-8 in a str
         * }
         * ```
         * Other `Arc` pointers to the same allocation must be to the exact same type, including scopes.
         * ```kotlin
         * @feature(getMutUnchecked)
         * public fun doctestEntry() {
         *     val x: String = "Hello, world!"
         *     run {
         *         val s = "Oh, no!"
         *         var y: String = x.clone()
         *         run {
         *             // this is Undefined Behavior, because x's inner type
         *             // is &long str, not &short str
         *             Arc.getMutUnchecked(y) = s
         *         }
         *     }
         *     println("$x")
         *     // Use-after-free
         * }
         * ```
         */
        public fun <T, A : Allocator> getMutUnchecked(thisRef: Arc<T, A>): T = thisRef.inner().data

        /**
         * Determine whether this is the unique reference to the underlying data.
         *
         * Returns `true` if there are no other `Arc` or [Weak] pointers to the same allocation;
         * returns `false` otherwise.
         *
         * If this function returns `true`, then it is guaranteed to be safe to call [getMutUnchecked]
         * on this `Arc`, as long as no clones occur in between.
         *
         * The result can become stale if another thread can call `clone` or
         * `downgrade` through a shared reference. Make sure you have exclusive
         * access to the `Arc`.
         *
         * # Examples
         *
         * ```kotlin
         * val x = 3
         * check(Arc.isUnique(x))
         * val y = x
         * check(!Arc.isUnique(x))
         * (y).let { }
         * // Weak references also count, because they could be upgraded at any time.
         * val z = Arc.downgrade(x)
         * check(!Arc.isUnique(x))
         * ```
         *
         * # Pointer invalidation
         *
         * This function will always return the same value as `Arc.getMut(arc).isSome()`. However,
         * unlike that operation it does not produce any mutable references to the underlying data,
         * meaning no pointers to the data inside the `Arc` are invalidated by the call. Thus, the
         * following code is valid:
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
         * import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
         *
         * val arc = 5
         * val pointer: ConstPtr = arc
         * check(Arc.isUnique(arc))
         * check((PrimitiveLayouts.I32).readNative((pointer).rawAddress) == 5)
         * ```
         *
         * The following changes would make the example unsound:
         *
         * - Using `Arc.getMut` to create a mutable reference while also accessing the value
         *   through `pointer`.
         * - Dropping `arc` before dereferencing `pointer`, leaving it dangling.
         *
         * # Atomic orderings
         *
         * Concurrent drops to other `Arc` pointers to the same allocation will synchronize with this
         * call - that is, this call performs an `Acquire` operation on the underlying strong and weak
         * ref counts. This ensures that calling `getMutUnchecked` is safe.
         *
         * Note that this operation requires locking the weak ref count, so concurrent calls to
         * `downgrade` may spin-loop for a short period of time.
         *
         * [getMutUnchecked]: Self.getMutUnchecked
         */
        public fun <T, A : Allocator> isUnique(thisRef: Arc<T, A>): Boolean =
            if (thisRef
                    .inner()
                    .weak
                    .compareExchange(Usize.ONE, Usize.MAX, Acquire, Relaxed)
                    .isOk()
            ) {
                val unique = thisRef.inner().strong.load(Acquire) == Usize.ONE
                thisRef.inner().weak.store(Usize.ONE, Release)
                unique
            } else {
                false
            }

        /**
         * Move a boxed object to a new, reference-counted allocation.
         *
         * # Example
         *
         * ```kotlin
         * val unique: String = Holder.from("eggplant")
         * val shared: String = Arc.from(unique)
         * check("eggplant" == shared)
         * ```
         */
        public fun <T, A : Allocator> from(v: Box<T, A>): Arc<T, A> = Arc.fromBoxIn(v)

        public fun <T, A : Allocator> clone(thisRef: Arc<T, A>): Arc<T, A> = thisRef.clone()
    }
}

// SAFETY: `Arc.clone` doesn't access any `Cell`s which could contain the `Arc` being cloned.

public fun <T> Arc.Companion.fromInner(ptr: NonNull): Arc<T, Global> {
    // SAFETY: Upheld by caller.
    return Arc.fromInnerIn(ptr, Global())
}

public fun <T> Arc.Companion.fromPtr(ptr: MutPtr): Arc<T, Global> {
    // SAFETY: Upheld by caller.
    return Arc.fromPtrIn(ptr, Global())
}

/**
 * `Weak` is a version of [Arc] that holds a non-owning reference to the
 * managed allocation.
 *
 * The allocation is accessed by calling [upgrade] on the `Weak`
 * pointer, which returns an <code>[Option]<[Arc]\<T>></code>.
 *
 * Since a `Weak` reference does not count towards ownership, it will not
 * prevent the value stored in the allocation from being dropped, and `Weak` itself makes no
 * guarantees about the value still being present. Thus it may return [None]
 * when [upgrade]d. Note however that a `Weak` reference *does* prevent the allocation
 * itself (the backing store) from being deallocated.
 *
 * A `Weak` pointer is useful for keeping a temporary reference to the allocation
 * managed by [Arc] without preventing its inner value from being dropped. It is also used to
 * prevent circular references between [Arc] pointers, since mutual owning references
 * would never allow either [Arc] to be dropped. For example, a tree could
 * have strong [Arc] pointers from parent nodes to children, and `Weak`
 * pointers from children back to their parents.
 *
 * The typical way to obtain a `Weak` pointer is to call [Arc.downgrade].
 *
 * [upgrade]: Weak.upgrade
 */
public open class Weak<T, A : Allocator> internal constructor(
    ptrCtorArg: NonNull,
    public var alloc: A,
) : UseCloned<Weak<T, A>>,
    Clone<Weak<T, A>>,
    Drop,
    KmForgettableResource {
    // This is a `NonNull` to allow optimizing the size of this type in enums,
    // but it is not necessarily a valid pointer.
    // `Weak.new` sets this to `Int.MAX` so that it doesn’t need
    // to allocate space on the heap. That's not a value a real pointer
    // will ever have because ArcInner has alignment at least 2.
    public var ptr: NonNull = ptrCtorArg
        internal set

    internal val handleState: ArcHandleState<A> =
        ArcHandleState(
            baseAddr = ptrCtorArg.asPtr().rawAddress,
            alloc = alloc,
            kind = ArcHandleKind.WEAK,
            armed = ptrCtorArg.asPtr().rawAddress != 0L && ptrCtorArg.asPtr().rawAddress != ARC_DANGLING_ADDR,
        )

    private val resourceCleaner: KmResourceCleaner =
        handleState.let { state ->
            kmRegisterResourceCleaner(this) { state.release() }
        }

    public override fun disarmCleaner() {
        handleState.armed = false
        resourceCleaner.disarmCleaner()
    }

    override fun close() {
        this.drop()
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append("(Weak)")
            Result.Ok(Unit)
        }

    /**
     * Returns a reference to the underlying allocator.
     */
    public open fun allocator(): A = this.alloc

    /**
     * Returns a raw pointer to the object `T` pointed to by this `Weak<T>`.
     *
     * The pointer is valid only if there are some strong references. The pointer may be dangling,
     * unaligned or even [nullVal] otherwise.
     *
     * # Examples
     *
     * ```kotlin
     * import std.ptr
     *
     * val strong = "hello".toOwned()
     * val weak = Arc.downgrade(strong)
     * // Both point to the same object
     * check(ptr.eq(strong, weak.asPtr()))
     * // The strong here keeps it alive, so we can still access the object.
     * check("hello" == weak.asPtr())
     * (strong).let { }
     * // But not any more. We can do weak.asPtr(), but accessing the pointer would lead to
     * // undefined behavior.
     * // assertEq("hello", unchecked ( &*weak.asPtr() ));
     * ```
     */
    public open fun asPtr(): ConstPtr {
        val ptr: MutPtr = this.ptr.asPtr()
        return if (isDangling((ptr).asConstPtr())) {
            ConstPtr(ptr.rawAddress, ptr.rawMeta)
        } else {
            val baseAddr = ptr.rawAddress
            val entry = ArcInnerSlotTable.get<T>(baseAddr)
            ConstPtr(entry?.dataAddr() ?: (baseAddr + ARC_HEADER_BYTES.toLong()), ptr.rawMeta)
        }
    }

    /**
     * Consumes the `Weak<T>`, returning the wrapped pointer and allocator.
     *
     * This converts the weak pointer into a raw pointer, while still preserving the ownership of
     * one weak reference (the weak count is not modified by this operation). It can be turned
     * back into the `Weak<T>` with [fromRawIn].
     *
     * The same restrictions of accessing the target of the pointer as with
     * [asPtr] apply.
     *
     * # Examples
     *
     * ```kotlin
     * import std.alloc.System
     * import std.sync.Weak
     *
     * @feature(allocatorExt)
     * public fun doctestEntry() {
     *     val strong = Arc.newIn("hello".toOwned(), System)
     *     val weak = Arc.downgrade(strong)
     *     val (raw, alloc) = weak.intoRawWithAllocator()
     *     check(1 == Arc.weakCount(strong))
     *     check("hello" == raw)
     *     (Weak.fromRawIn(raw, alloc)).let { }
     *     check(0 == Arc.weakCount(strong))
     * }
     * ```
     *
     * [fromRawIn]: Weak.fromRawIn
     * [asPtr]: Weak.asPtr
     */
    public open fun intoRawWithAllocator(): Pair<ConstPtr, A> {
        val result = this.asPtr()
        val alloc = this.alloc
        this.disarmCleaner()
        return Pair(result, alloc)
    }

    /**
     * Attempts to upgrade the `Weak` pointer to an [Arc], delaying
     * dropping of the inner value if successful.
     *
     * Returns [None] in the following cases:
     *
     * 1. The inner value has since been dropped or moved out.
     *
     * 2. This `Weak` does not point to an allocation.
     *
     * 3. The owning reference this `Weak` is associated with is either not fully-constructed or does not allow an upgrade.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * val weakFive = Arc.downgrade(five)
     * val strongFive: Arc? = weakFive.upgrade()
     * check(strongFive != null)
     * // Destroy all strong pointers.
     * (strongFive).let { }
     * (five).let { }
     * check(weakFive.upgrade() == null)
     * ```
     */
    public open fun upgrade(): Arc<T, A>? {
        fun checkedIncrement(n: Usize): Usize? {
            if (n == Usize.ZERO) {
                return null
            }
            if (n > MAX_REFCOUNT) {
                panicArcOverflow()
            }
            return n + Usize.ONE
        }
        return if ((this.inner() ?: return null).strong.tryUpdate(Acquire, Relaxed, ::checkedIncrement).isOk()) {
            Arc.fromInnerIn(this.ptr, kmCloneAlloc(this.alloc))
        } else {
            null
        }
    }

    /**
     * Gets the number of strong (`Arc`) pointers pointing to this allocation.
     *
     * If `self` was created using [Weak.new], this will return 0.
     */
    public open fun strongCount(): Usize =
        when (val matchVal = this.inner()) {
            null -> {
                Usize.ZERO
            }
            else -> {
                val inner = matchVal
                inner.strong.load(Relaxed)
            }
        }

    /**
     * Gets an approximation of the number of `Weak` pointers pointing to this
     * allocation.
     *
     * If `self` was created using [Weak.new], or if there are no remaining
     * strong pointers, this will return 0.
     *
     * # Accuracy
     *
     * Due to implementation details, the returned value can be off by 1 in
     * either direction when other threads are manipulating any `Arc`s or
     * `Weak`s pointing to the same allocation.
     */
    public open fun weakCount(): Usize =
        when (val matchVal = this.inner()) {
            null -> {
                Usize.ZERO
            }
            else -> {
                val inner = matchVal
                val weak = inner.weak.load(Acquire)
                val strong = inner.strong.load(Relaxed)
                if (strong == Usize.ZERO) {
                    Usize.ZERO
                } else {
                    weak - Usize.ONE
                }
            }
        }

    /**
     * Returns `None` when the pointer is dangling and there is no allocated `ArcInner`,
     * (i.e., when this `Weak` was created by `Weak.new`).
     */
    public open fun inner(): WeakInner? {
        val ptr = this.ptr.asPtr()
        return if (isDangling((ptr).asConstPtr())) {
            null
        } else {
            val inner = ArcInnerSlotTable.get<T>(ptr.rawAddress)?.inner ?: return null
            WeakInner(weak = inner.weak, strong = inner.strong)
        }
    }

    /**
     * Returns `true` if the two `Weak`s point to the same allocation similar to [ptr.eq], or if
     * both don't point to any allocation (because they were created with `Weak.new()`). However,
     * this function ignores the metadata of  `dynamic Trait` pointers.
     *
     * # Notes
     *
     * Since this compares pointers it means that `Weak.new()` will equal each
     * other, even though they don't point to any allocation.
     *
     * # Examples
     *
     * ```kotlin
     * val firstRc = 5
     * val first = Arc.downgrade(firstRc)
     * val second = Arc.downgrade(firstRc)
     * check(first.ptrEq(second))
     * val thirdRc = 5
     * val third = Arc.downgrade(thirdRc)
     * check(!first.ptrEq(third))
     * ```
     *
     * Comparing `Weak.new`.
     *
     * ```kotlin
     * import std.sync.Weak
     *
     * val first = Weak.new()
     * val second = Weak.new()
     * check(first.ptrEq(second))
     * val thirdRc = Arc.new(Unit)
     * val third = Arc.downgrade(thirdRc)
     * check(!first.ptrEq(third))
     * ```
     */
    public open fun ptrEq(other: Weak<T, A>): Boolean = addrEq((this.ptr.asPtr()).asConstPtr(), (other.ptr.asPtr()).asConstPtr())

    /**
     * Makes a clone of the `Weak` pointer that points to the same allocation.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.Weak
     *
     * val weakFive = Arc.downgrade(5)
     * Weak.clone(weakFive)
     * ```
     */
    public override fun clone(): Weak<T, A> {
        val inner = this.inner()
        if (inner != null) {
            val oldSize = inner.weak.fetchAdd(Usize.ONE, Relaxed)
            if (oldSize > MAX_REFCOUNT) {
                kmAbort()
            }
        }
        return Weak(ptr = this.ptr, alloc = kmCloneAlloc(this.alloc))
    }

    /**
     * Drops the `Weak` pointer.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.Weak
     *
     * open class Foo {
     *     public open fun drop() {
     *         println("dropped!")
     *     }
     * }
     * val foo = Foo()
     * val weakFoo = Arc.downgrade(foo)
     * val otherWeakFoo = Weak.clone(weakFoo)
     * (weakFoo).let { }
     * // Doesn't print anything
     * (foo).let { }
     * // Prints "dropped!"
     * check(otherWeakFoo.upgrade() == null)
     * ```
     */
    public override fun drop() {
        if (!handleState.armed) return
        this.disarmCleaner()
        releaseWeakRef(this.ptr.asPtr().rawAddress, this.alloc)
    }

    public companion object {
        public operator fun <T, A : Allocator> invoke(
            ptr: NonNull,
            alloc: A,
        ): Weak<T, A> =
            Weak<T, A>(
                ptrCtorArg = ptr,
                alloc = alloc,
            )

        /**
         * Constructs a new `Weak<T, A>`, without allocating any memory, technically in the provided
         * allocator.
         * Calling [upgrade] on the return value always gives [None].
         *
         * [upgrade]: Weak.upgrade
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         * import std.sync.Weak
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val empty: Weak<Long> = Weak.newIn(System)
         *     check(empty.upgrade() == null)
         * }
         * ```
         */
        public fun <T, A : Allocator> newIn(alloc: A): Weak<T, A> = Weak(ptr = NonNull.withoutProvenance(NonZeroUsize(Usize.MAX)), alloc = alloc)

        /**
         * Converts a raw pointer previously created by [intoRaw] back into `Weak<T>` in the provided
         * allocator.
         *
         * This can be used to safely get a strong reference (by calling [upgrade]
         * later) or to deallocate the weak count by dropping the `Weak<T>`.
         *
         * It takes ownership of one weak reference (with the exception of pointers created by [new],
         * as these don't own anything; the method still works on them).
         *
         * # Safety
         *
         * The pointer must have originated from the [intoRaw] and must still own its potential
         * weak reference, and must point to a block of memory allocated by `alloc`.
         *
         * It is allowed for the strong count to be 0 at the time of calling this. Nevertheless, this
         * takes ownership of one weak reference currently represented as a raw pointer (the weak
         * count is not modified by this operation) and therefore it must be paired with a previous
         * call to [intoRaw].
         * # Examples
         *
         * ```kotlin
         * import std.sync.Weak
         *
         * val strong = "hello".toOwned()
         * val raw1 = Arc.downgrade(strong).intoRaw()
         * val raw2 = Arc.downgrade(strong).intoRaw()
         * check(2 == Arc.weakCount(strong))
         * check("hello" == Weak.fromRaw(raw1).upgrade().unwrap())
         * check(1 == Arc.weakCount(strong))
         * (strong).let { }
         * // Decrement the last weak count.
         * check(Weak.fromRaw(raw2).upgrade() == null)
         * ```
         *
         * [new]: Weak.new
         * [intoRaw]: Weak.intoRaw
         * [upgrade]: Weak.upgrade
         */
        public fun <T, A : Allocator> fromRawIn(ptr: ConstPtr, alloc: A): Weak<T, A> {
            val ptr1 =
                if (isDangling(ptr)) {
                    MutPtr(ptr.rawAddress, ptr.rawMeta)
                } else {
                    MutPtr(ArcInnerSlotTable.resolveBaseAddr(ptr), ptr.rawMeta)
                }
            return Weak(ptr = NonNull.newUnchecked(ptr1), alloc = alloc)
        }
    }
}

// SAFETY: `Weak.clone` doesn't access any `Cell`s which could contain the `Weak` being cloned.

// This is repr(C) to future-proof against possible field-reordering, which
// would interfere with otherwise safe [into|from]_raw() of transmutable
// inner types.
// Unlike RcInner, repr(align(2)) is not strictly required because atomic types
// have the alignment same as its size, but we use it for consistency and clarity.
public open class ArcInner<T>(
    public var strong: AtomicUsize,
    // the value Int.MAX_VALUE acts as a sentinel for temporarily "locking" the
    // weak count, preventing `Arc.downgrade` from racing to create new
    // `Weak` references. `Arc.isUnique` (which backs `Arc.getMut`)
    // needs to observe both the strong and weak counts as indicating
    // uniqueness in one logical atomic step; since they live in separate
    // atomic words, it locks the weak count while reading the strong
    // count to keep the two reads consistent.
    public var weak: AtomicUsize,
    public var data: T,
) {
    public companion object
}

/**
 * Calculate layout for `ArcInner<T>` using the inner value's layout
 */
public fun arcinnerLayoutForValueLayout(layout: Layout): Layout =
    ARC_HEADER_LAYOUT
        .extend(layout)
        .unwrapOrElse({ error("capacity overflow") })
        .first
        .padToAlign()

/**
 * Constructs a new `Arc<T>`.
 *
 * # Examples
 *
 * ```kotlin
 * val five = 5
 * ```
 */
public fun <T> Arc.Companion.new(data: T): Arc<T, Global> = Arc.newIn(data, Global())

/**
 * Constructs a new `Arc<T>` while giving you a `Weak<T>` to the allocation,
 * to allow you to construct a `T` which holds a weak pointer to itself.
 *
 * Generally, a structure circularly referencing itself, either directly or
 * indirectly, should not hold a strong reference to itself to prevent a memory leak.
 * Using this function, you get access to the weak pointer during the
 * initialization of `T`, before the `Arc<T>` is created, such that you can
 * clone and store it inside the `T`.
 *
 * `newCyclic` first allocates the managed allocation for the `Arc<T>`,
 * then calls your closure, giving it a `Weak<T>` to this allocation,
 * and only afterwards completes the construction of the `Arc<T>` by placing
 * the `T` returned from your closure into the allocation.
 *
 * Since the new `Arc<T>` is not fully-constructed until `Arc<T>.newCyclic`
 * returns, calling [upgrade] on the weak reference inside your closure will
 * fail and result in a `None` value.
 *
 * # Panics
 *
 * If `dataFn` panics, the panic is propagated to the caller, and the
 * temporary [Weak.T] is dropped normally.
 *
 * # Example
 *
 * ```kotlin
 * import std.sync.Weak
 *
 * open class Gadget(public var me: Weak<Gadget>) {
 *     / **
 *      * Constructs a reference counted Gadget.
 *      * /
 *     public open fun new(): Gadget {
 *         // `me` is a `Weak<Gadget>` pointing at the new allocation of the
 *         // `Arc` we're constructing.
 *         return Arc.newCyclic({ me ->
 *             // Create the actual struct here.
 *             Gadget(me = me.clone())
 *         })
 *     }
 *
 *     / **
 *      * Returns a reference counted pointer to Self.
 *      * /
 *     public open fun me(): Gadget {
 *         return this.me.upgrade().unwrap()
 *     }
 * }
 * ```
 * [upgrade]: Weak.upgrade
 */
public fun <T> Arc.Companion.newCyclic(dataFn: (Weak<T, Global>) -> T): Arc<T, Global> = Arc.newCyclicIn(dataFn, Global())

/**
 * Constructs a new `Arc` with uninitialized contents.
 *
 * # Examples
 *
 * ```kotlin
 * var five = Arc.newUninit()
 * // Deferred initialization:
 * Arc.getMut(five).unwrap().write(5)
 * val five1 = five.assumeInit()
 * check(five1 == 5)
 * ```
 */
public fun <T> Arc.Companion.newUninit(typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Arc<MaybeUninit<T>, Global> =
    Arc.newUninitIn(Global(), typeLayoutT = typeLayoutT)

/**
 * Constructs a new `Arc` with uninitialized contents, with the memory
 * being filled with `0` bytes.
 *
 * See [`MaybeUninit.zeroed`][zeroed] for examples of correct and incorrect usage
 * of this method.
 *
 * # Examples
 *
 * ```kotlin
 * val zero = Arc.newZeroed()
 * val zero1 = zero.assumeInit()
 * check(zero1 == 0)
 * ```
 *
 * [zeroed]: mem.MaybeUninit.zeroed
 */
public fun <T> Arc.Companion.newZeroed(typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Arc<MaybeUninit<T>, Global> =
    Arc.newZeroedIn(Global(), typeLayoutT = typeLayoutT)

/**
 * Constructs a new `Pin<Arc<T>>`. If `T` does not implement `Unpin`, then
 * `data` will be pinned in memory and unable to be moved.
 */
public fun <T> Arc.Companion.pin(data: T): Pin<Arc<T, Global>> {
    // SAFETY: We own and create the pinned pointer.
    return Pin.newUnchecked(Arc.new(data))
}

/**
 * Constructs a new `Pin<Arc<T>>`, return an error if allocation fails.
 */
public fun <T> Arc.Companion.tryPin(data: T): Result<Pin<Arc<T, Global>>, AllocError> {
    // SAFETY: We own and create the pinned pointer.
    return Result.Ok<Pin<Arc<T, Global>>, AllocError>(
        Pin.newUnchecked(
            when (val tryResult = Arc.tryNew(data)) {
                is Result.Ok<*, *> -> tryResult.okValue()
                is Result.Err<*, *> -> return Result.Err<Pin<Arc<T, Global>>, AllocError>(tryResult.errValue())
            },
        ),
    )
}

/**
 * Constructs a new `Arc<T>`, returning an error if allocation fails.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(allocatorExt)
 * public fun doctestEntry(): Result<Unit> {
 *     val five = Arc.tryNew(5).getOrElse { return Result.failure(it) }
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun <T> Arc.Companion.tryNew(data: T): Result<Arc<T, Global>, AllocError> = Arc.tryNewIn(data, Global())

/**
 * Constructs a new `Arc` with uninitialized contents, returning an error
 * if allocation fails.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(allocatorExt)
 * public fun doctestEntry(): Result<Unit> {
 *     var five = Arc.tryNewUninit().getOrElse { return Result.failure(it) }
 *     // Deferred initialization:
 *     Arc.getMut(five).unwrap().write(5)
 *     val five1 = five.assumeInit()
 *     check(five1 == 5)
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun <T> Arc.Companion.tryNewUninit(typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Arc<MaybeUninit<T>, Global>, AllocError> =
    Arc.tryNewUninitIn(Global(), typeLayoutT = typeLayoutT)

/**
 * Constructs a new `Arc` with uninitialized contents, with the memory
 * being filled with `0` bytes, returning an error if allocation fails.
 *
 * See [`MaybeUninit.zeroed`][zeroed] for examples of correct and incorrect usage
 * of this method.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(allocatorExt)
 * public fun doctestEntry(): Result<Unit> {
 *     val zero = Arc.tryNewZeroed().getOrElse { return Result.failure(it) }
 *     val zero1 = zero.assumeInit()
 *     check(zero1 == 0)
 *     return Result.success(Unit)
 * }
 * ```
 *
 * [zeroed]: mem.MaybeUninit.zeroed
 */
public fun <T> Arc.Companion.tryNewZeroed(typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Arc<MaybeUninit<T>, Global>, AllocError> =
    Arc.tryNewZeroedIn(Global(), typeLayoutT = typeLayoutT)

/**
 * Constructs a new atomically reference-counted slice with uninitialized contents.
 *
 * # Examples
 *
 * ```kotlin
 * var values = Arc.newUninitSlice(3)
 * // Deferred initialization:
 * val data = Arc.getMut(values).unwrap()
 * data[0].write(1)
 * data[1].write(2)
 * data[2].write(3)
 * val values1 = values.assumeInit()
 * check(values1 == listOf(1, 2, 3))
 * ```
 */
public fun <T> Arc.Companion.newUninitSlice(len: Usize): Arc<List<MaybeUninit<T>>, Global> =
    Arc.newUninitSliceIn(len, Global())

/**
 * Constructs a new atomically reference-counted slice with uninitialized contents, with the memory being
 * filled with `0` bytes.
 *
 * See [`MaybeUninit.zeroed`][zeroed] for examples of correct and
 * incorrect usage of this method.
 *
 * # Examples
 *
 * ```kotlin
 * val values = Arc.newZeroedSlice(3)
 * val values1 = values.assumeInit()
 * check(values1 == listOf(0, 0, 0))
 * ```
 *
 * [zeroed]: mem.MaybeUninit.zeroed
 */
public fun <T> Arc.Companion.newZeroedSlice(len: Usize, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Arc<List<MaybeUninit<T>>, Global> =
    Arc.newZeroedSliceIn(len, Global(), typeLayoutT = typeLayoutT)

/**
 * Constructs a new atomically reference-counted slice with uninitialized contents in the
 * provided allocator.
 *
 * # Examples
 *
 * ```kotlin
 * import std.alloc.System
 *
 * @feature(getMutUnchecked)
 * @feature(allocatorExt)
 * public fun doctestEntry() {
 *     var values = Arc.newUninitSliceIn(3, System)
 *     val values1 = run {
 *         // Deferred initialization:
 *         Arc.getMutUnchecked(values)[0].asMutPtr().write(1)
 *         Arc.getMutUnchecked(values)[1].asMutPtr().write(2)
 *         Arc.getMutUnchecked(values)[2].asMutPtr().write(3)
 *         values.assumeInit()
 *     }
 *     check(values1 == listOf(1, 2, 3))
 * }
 * ```
 */
public fun <T, A : Allocator> Arc.Companion.newUninitSliceIn(
    len: Usize,
    alloc: A,
    typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
): Arc<List<MaybeUninit<T>>, A> {
    val ptr = Arc.allocateForSliceIn<T, A>(len, alloc, typeLayoutT = typeLayoutT)
    val initial: MutableList<MaybeUninit<T>> = MutableList(len.toIndex()) { MaybeUninit.uninit(NativeHandleTypeLayout("T")) }
    ArcInnerSlotTable.replaceData(ptr.rawAddress, initial, UnresolvedTypeLayout(), sliceLen = len)
    return Arc.fromPtrIn(ptr, alloc)
}

/**
 * Constructs a new atomically reference-counted slice with uninitialized contents, with the memory being
 * filled with `0` bytes, in the provided allocator.
 *
 * See [`MaybeUninit.zeroed`][zeroed] for examples of correct and
 * incorrect usage of this method.
 *
 * # Examples
 *
 * ```kotlin
 * import std.alloc.System
 *
 * @feature(allocatorExt)
 * public fun doctestEntry() {
 *     val values = Arc.newZeroedSliceIn(3, System)
 *     val values1 = values.assumeInit()
 *     check(values1 == listOf(0, 0, 0))
 * }
 * ```
 *
 * [zeroed]: mem.MaybeUninit.zeroed
 */
public fun <T, A : Allocator> Arc.Companion.newZeroedSliceIn(
    len: Usize,
    alloc: A,
    typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
): Arc<List<MaybeUninit<T>>, A> {
    val valueLayout = Layout.array<T>(len, typeLayoutT = typeLayoutT).unwrap()
    val entryResult =
        allocateArcInnerEntry<List<MaybeUninit<T>>, A>(
            alloc = alloc,
            valueLayout = valueLayout,
            zeroed = true,
            strongInit = 1,
            weakInit = 1,
            dataInit = { MutableList(len.toIndex()) { MaybeUninit.uninit(NativeHandleTypeLayout("T")) } },
            sliceLen = len,
        )
    val entry =
        when (entryResult) {
            is Result.Ok<*, *> -> entryResult.okValue()
            is Result.Err<*, *> -> handleAllocError(arcinnerLayoutForValueLayout(valueLayout))
        }
    return Arc.fromPtrIn(MutPtr(entry.baseAddr), alloc)
}

/**
 * Converts the reference-counted slice into a reference-counted array.
 *
 * This operation does not reallocate; the underlying array of the slice is simply reinterpreted as an array type.
 *
 * # Errors
 *
 * Returns the original `Arc<[T]>` in the `Err` variant if `self.len()` does not equal `N`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(allocSliceIntoArray)
 * public fun doctestEntry() {
 *     val arcSlice: List<Int> = listOf(1, 2, 3)
 *     val arcArray: IntArray = arcSlice.intoArray().unwrap()
 * }
 * ```
 */
public fun <T, A : Allocator> Arc<List<T>, A>.intoArray(n: Usize = Usize.ZERO): Result<Arc<List<T>, A>, Arc<List<T>, A>> =
    if (this.deref().size.toUsize() == n) {
        val (ptr, alloc) = Arc.intoInnerWithAllocator(this)
        val me = Arc.fromInnerIn<List<T>, A>(ptr, alloc)
        Result.Ok(me)
    } else {
        Result.Err(this)
    }

/**
 * Converts to `Arc<T>`.
 *
 * # Safety
 *
 * As with [MaybeUninit.assumeInit],
 * it is up to the caller to guarantee that the inner value
 * really is in an initialized state.
 * Calling this when the content is not yet fully initialized
 * causes immediate undefined behavior.
 *
 * [MaybeUninit.assumeInit]: mem.MaybeUninit.assumeInit
 *
 * # Examples
 *
 * ```kotlin
 * var five = Arc.newUninit()
 * // Deferred initialization:
 * Arc.getMut(five).unwrap().write(5)
 * val five1 = five.assumeInit()
 * check(five1 == 5)
 * ```
 */
public fun <T, A : Allocator> Arc<MaybeUninit<T>, A>.assumeInit(): Arc<T, A> {
    val baseAddr = this.ptr.asPtr().rawAddress
    val entry = ArcInnerSlotTable.get<MaybeUninit<T>>(baseAddr)
    if (entry != null) {
        val initialized = entry.inner.data.assumeInit()
        ArcInnerSlotTable.replaceData(baseAddr, initialized)
    }
    val (ptr, alloc) = Arc.intoInnerWithAllocator(this)
    return Arc.fromInnerIn(ptr, alloc)
}

@kotlin.jvm.JvmName("assumeInitSlice")
public fun <T, A : Allocator> Arc<List<MaybeUninit<T>>, A>.assumeInit(): Arc<List<T>, A> {
    val baseAddr = this.ptr.asPtr().rawAddress
    val entry = ArcInnerSlotTable.get<List<MaybeUninit<T>>>(baseAddr)
    if (entry != null) {
        val initialized =
            entry.inner.data
                .map { it.assumeInit() }
                .toMutableList()
        ArcInnerSlotTable.replaceData(baseAddr, initialized, sliceLen = initialized.size.toUsize())
    }
    val (ptr, alloc) = Arc.intoInnerWithAllocator(this)
    return Arc.fromInnerIn(ptr, alloc)
}

/**
 * Constructs a new `Arc<T>` with a clone of `value`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(cloneFromRef)
 * public fun doctestEntry() {
 *     val hello: String = Arc.cloneFromRef("hello")
 * }
 * ```
 */
public fun <T : CloneToUninit> Arc.Companion.cloneFromRef(value: T): Arc<T, Global> = Arc.cloneFromRefIn(value, Global())

// @unstable(feature = "allocatorExt", issue = "163177", impliedBy = "allocatorApi")

/**
 * Constructs a new `Arc<T>` with a clone of `value`, returning an error if allocation fails
 *
 * # Examples
 *
 * ```kotlin
 * @feature(cloneFromRef)
 * public fun doctestEntry(): Result<Unit> {
 *     val hello: String = Arc.tryCloneFromRef("hello").getOrElse { return Result.failure(it) }
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun <T : CloneToUninit> Arc.Companion.tryCloneFromRef(value: T): Result<Arc<T, Global>, AllocError> = Arc.tryCloneFromRefIn(value, Global())

/**
 * Constructs an `Arc<T>` from a raw pointer.
 *
 * The raw pointer must have been previously returned by a call to
 * [`Arc.U.intoRaw`][intoRaw] or [`Arc.U.intoRawWithAllocator`][intoRawWithAllocator].
 *
 * # Safety
 *
 * * Creating a `Arc<T>` from a pointer other than one returned from
 *   [`Arc.U.intoRaw`][intoRaw] or [`Arc.U.intoRawWithAllocator`][intoRawWithAllocator]
 *   is undefined behavior.
 * * If `U` is sized, it must have the same size and alignment as `T`. This
 *   is trivially true if `U` is `T`.
 * * If `U` is unsized, its data pointer must have the same size and
 *   alignment as `T`. This is trivially true if `Arc<U>` was constructed
 *   through `Arc<T>` and then converted to `Arc<U>` through an [unsized
 *   coercion].
 * * Note that if `U` or `U`s data pointer is not `T` but has the same size
 *   and alignment, this is basically like transmuting references of
 *   different types. See [`mem.transmute`][reinterpret] for more information
 *   on what restrictions apply in this case.
 * * The raw pointer must point to a block of memory allocated by the global allocator.
 * * The user of `fromRaw` has to make sure a specific value of `T` is only
 *   dropped once.
 *
 * This function is unchecked because improper use may lead to memory unsafety,
 * even if the returned `Arc<T>` is never accessed.
 *
 * [intoRaw]: Arc.intoRaw
 * [intoRawWithAllocator]: Arc.intoRawWithAllocator
 * [unsized coercion]: https://doc.rust-lang.org/reference/type-coercions.html#unsized-coercions
 *
 * # Examples
 *
 * ```kotlin
 * val x = "hello".toOwned()
 * val xPtr = Arc.intoRaw(x)
 * run {
 *     // Convert back to an `Arc` to prevent leak.
 *     val x1 = Arc.fromRaw(xPtr)
 *     check(x1 == "hello")
 *     // Further calls to `Arc.fromRaw(xPtr)` would be memory-unchecked.
 * }
 * // The memory was freed when `x` went out of scope above, so `xPtr` is now dangling!
 * ```
 *
 * Convert a slice back into its original array:
 *
 * ```kotlin
 * @file:OptIn(ExperimentalUnsignedTypes.cls)
 *
 * import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
 *
 * public fun doctestEntry() {
 *     val x: List<UInt> = listOf(1u, 2u, 3u)
 *     val xPtr: ConstPtr = Arc.intoRaw(x)
 *     run {
 *         val x1: UIntArray = Arc.fromRaw(ConstPtr((xPtr).rawAddress))
 *         check(x1 == listOf(1, 2, 3))
 *     }
 * }
 * ```
 */
public fun <T> Arc.Companion.fromRaw(ptr: ConstPtr): Arc<T, Global> {
    // SAFETY: Upheld by caller.
    return Arc.fromRawIn(ptr, Global())
}

/**
 * Consumes the `Arc`, returning the wrapped pointer.
 *
 * To avoid a memory leak the pointer must be converted back to an `Arc` using
 * [Arc.fromRaw].
 *
 * # Examples
 *
 * ```kotlin
 * val x = "hello".toOwned()
 * val xPtr = Arc.intoRaw(x)
 * check(xPtr == "hello")
 * ```
 */
public fun <T> Arc.Companion.intoRaw(thisRef: Arc<T, Global>): ConstPtr {
    val rawPtr = Arc.asPtr(thisRef)
    thisRef.disarmCleaner()
    return rawPtr
}

/**
 * Increments the strong reference count on the `Arc<T>` associated with the
 * provided pointer by one.
 *
 * # Safety
 *
 * The pointer must have been obtained through `Arc.intoRaw` and must satisfy the
 * same layout requirements specified in [`Arc.fromRawIn`][fromRawIn].
 * The associated `Arc` instance must be valid (i.e. the strong count must be at
 * least 1) for the duration of this method, and `ptr` must point to a block of memory
 * allocated by the global allocator.
 *
 * [fromRawIn]: Arc.fromRawIn
 *
 * # Examples
 *
 * ```kotlin
 * val five = 5
 * run {
 *     val ptr = Arc.intoRaw(five)
 *     Arc.incrementStrongCount(ptr)
 *     // This assertion is deterministic because we haven't shared
 *     // the `Arc` between threads.
 *     val five1 = Arc.fromRaw(ptr)
 *     check(2 == Arc.strongCount(five1))
 * }
 * ```
 */
public fun Arc.Companion.incrementStrongCount(ptr: ConstPtr) {
    // SAFETY: Upheld by caller.
    Arc.incrementStrongCountIn(ptr, Global())
}

/**
 * Decrements the strong reference count on the `Arc<T>` associated with the
 * provided pointer by one.
 *
 * # Safety
 *
 * The pointer must have been obtained through `Arc.intoRaw` and must satisfy the
 * same layout requirements specified in [`Arc.fromRawIn`][fromRawIn].
 * The associated `Arc` instance must be valid (i.e. the strong count must be at
 * least 1) when invoking this method, and `ptr` must point to a block of memory
 * allocated by the global allocator. This method can be used to release the final
 * `Arc` and backing storage, but **should not** be called after the final `Arc` has been
 * released.
 *
 * [fromRawIn]: Arc.fromRawIn
 *
 * # Examples
 *
 * ```kotlin
 * val five = 5
 * run {
 *     val ptr = Arc.intoRaw(five)
 *     Arc.incrementStrongCount(ptr)
 *     // Those assertions are deterministic because we haven't shared
 *     // the `Arc` between threads.
 *     val five1 = Arc.fromRaw(ptr)
 *     check(2 == Arc.strongCount(five1))
 *     Arc.decrementStrongCount(ptr)
 *     check(1 == Arc.strongCount(five1))
 * }
 * ```
 */
public fun <T> Arc.Companion.decrementStrongCount(ptr: ConstPtr) {
    Arc.decrementStrongCountIn(ptr, Global())
}

/**
 * Gets the number of strong (`Arc`) pointers to the allocation behind the given raw
 * pointer.
 *
 * This method does not consume or drop the `Arc` behind this pointer.
 *
 * # Safety
 *
 * The pointer must point to (and have valid metadata for) the value inside a live `Arc`
 * allocation, such as a pointer returned by [Arc.intoRaw],
 * [Arc.intoRawWithAllocator], or [Arc.asPtr].
 * `T` must have the same alignment as that value.
 * The associated `Arc` instance must be valid (i.e. the strong count must be at
 * least 1) for the duration of this method.
 *
 * Using this method correctly also requires extra care: another thread can change the
 * strong count at any time, including between calling this method and acting on the
 * result.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(arcRawGetStrong)
 * public fun doctestEntry() {
 *     val five = 5
 *     val alsoFive = five
 *     val ptr = Arc.intoRaw(five)
 *     run {
 *         // This assertion is deterministic because we haven't shared
 *         // the `Arc` between threads.
 *         check(2 == Arc.strongCountFromRaw(ptr))
 *         // Convert back to an `Arc` to avoid leaking memory.
 *         val five1 = Arc.fromRaw(ptr)
 *         check(2 == Arc.strongCount(five1))
 *     }
 * }
 * ```
 */
public fun <T> Arc.Companion.strongCountFromRaw(ptr: ConstPtr): Usize {
    if (isDangling(ptr)) return Usize.ZERO
    val baseAddr = ArcInnerSlotTable.resolveBaseAddr(ptr)
    return ArcInnerSlotTable
        .get<T>(baseAddr)
        ?.inner
        ?.strong
        ?.load(Relaxed) ?: Usize.ZERO
}

/**
 * Allocates an `ArcInner<T>` with sufficient space for
 * a possibly-unsized inner value where the value has the layout provided.
 *
 * The function `memToArcinner` is called with the data pointer
 * and must return back a (potentially fat)-pointer for the `ArcInner<T>`.
 */
public fun Arc.Companion.allocateForLayout(valueLayout: Layout, allocate: (Layout) -> Result<NonNull, AllocError>, memToArcinner: (MutPtr) -> MutPtr): MutPtr {
    val layout = arcinnerLayoutForValueLayout(valueLayout)
    return Arc.tryAllocateForLayout<Any?>(valueLayout, allocate, memToArcinner).unwrapOrElse({ handleAllocError(layout) })
}

/**
 * Allocates an `ArcInner<T>` with sufficient space for
 * a possibly-unsized inner value where the value has the layout provided,
 * returning an error if allocation fails.
 *
 * The function `memToArcinner` is called with the data pointer
 * and must return back a (potentially fat)-pointer for the `ArcInner<T>`.
 */
public fun <T> Arc.Companion.tryAllocateForLayout(valueLayout: Layout, allocate: (Layout) -> Result<NonNull, AllocError>, memToArcinner: (MutPtr) -> MutPtr): Result<MutPtr, AllocError> {
    val layout = arcinnerLayoutForValueLayout(valueLayout)
    val ptr =
        when (val tryResult = allocate(layout)) {
            is Result.Ok<*, *> -> tryResult.okValue()
            is Result.Err<*, *> -> return Result.Err(tryResult.errValue())
        }
    val inner = Arc.initializeArcinner<T>(ptr, valueLayout, memToArcinner)
    return Result.Ok(inner)
}

public fun <T> Arc.Companion.initializeArcinner(ptr: NonNull, valueLayout: Layout, memToArcinner: (MutPtr) -> MutPtr): MutPtr {
    val innerPtr = memToArcinner(ptr.asPtr())
    val baseAddr = innerPtr.rawAddress
    PrimitiveLayouts.USIZE.writeNative(baseAddr, Usize.ONE)
    PrimitiveLayouts.USIZE.writeNative(baseAddr + 8L, Usize.ONE)
    val totalLayout = arcinnerLayoutForValueLayout(valueLayout)
    val dataOff = dataOffsetAlignment(valueLayout.alignment())
    val entry =
        ArcSlotEntry<Any?>(
            baseAddr = baseAddr,
            allocLayout = totalLayout,
            dataOffset = dataOff,
            inner =
                ArcInner(
                    strong = AtomicUsize.fromPtr(MutPtr(baseAddr)),
                    weak = AtomicUsize.fromPtr(MutPtr(baseAddr + 8L)),
                    data = null,
                ),
            typeLayout = UnresolvedTypeLayout(),
        )
    ArcInnerSlotTable.put(entry)
    return innerPtr
}

/**
 * Allocates an `ArcInner<[T]>` with the given length.
 */
public fun <T> Arc.Companion.allocateForSlice(len: Usize, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): MutPtr =
    Arc.allocateForSliceIn(len, Global(), typeLayoutT = typeLayoutT)

/**
 * Copy elements from slice into newly allocated `Arc<[T]>`
 *
 * Unsafe because the caller must either take ownership, bind `T: Copy` or
 * bind `T: TrivialClone`.
 */
public fun <T> Arc.Companion.copyFromSlice(v: List<T>): Arc<List<T>, Global> {
    val ptr = Arc.allocateForSlice<T>(v.size.toUsize())
    val copied = v.toList()
    ArcInnerSlotTable.replaceData(ptr.rawAddress, copied, sliceLen = copied.size.toUsize())
    return Arc.fromPtr(ptr)
}

/**
 * Constructs an `Arc<[T]>` from an iterator known to be of a certain size.
 *
 * Behavior is undefined should the size be wrong.
 */
public fun <T> Arc.Companion.fromIterExact(iter: Iterator<T>, len: Usize): Arc<List<T>, Global> {
    val items = ArrayList<T>(len.toIndex())
    for (item in iter) {
        if (items.size.toUsize() >= len) break
        items.add(item)
    }
    val ptr = Arc.allocateForSlice<T>(items.size.toUsize())
    val copied = items.toList()
    ArcInnerSlotTable.replaceData(ptr.rawAddress, copied, sliceLen = copied.size.toUsize())
    return Arc.fromPtr(ptr)
}

/**
 * Allocates an `ArcInner<[T]>` with the given length.
 */
public fun <T, A : Allocator> Arc.Companion.allocateForSliceIn(len: Usize, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): MutPtr {
    val elemLayout = Layout.array<T>(len, typeLayoutT = typeLayoutT).unwrap()
    val ptr = Arc.allocateForLayout(elemLayout, { layout -> alloc.allocate(layout) }, { mem -> mutPtrFromRustCast(mem.cast().castSlice(len)) })
    ArcInnerSlotTable.replaceData<List<T>>(ptr.rawAddress, emptyList(), sliceLen = len)
    return ptr
}

/**
 * Specialization trait used for `From<[T]>`.
 */
public interface ArcFromSlice<T, SelfType> {
    public fun fromSlice(slice: List<T>): SelfType
}

public fun <T> arcFromSliceFromSliceArcTSlice(v: List<T>): Arc<List<T>, Global> = Arc.copyFromSlice(v)

/**
 * Attempts to downcast the `Arc<dynamic Any + ThreadSafe>` to a concrete type.
 *
 * # Examples
 *
 * ```kotlin
 * fun printIfString(value: RustAny) {
 *     when (val matchVal = value.downcast<String>()) {
 *         is Ok -> {
 *             val (string) = matchVal
 *             println("String (${string.len()}): $string")
 *         }
 *         else -> {}
 *     }
 * }
 * val myString = "Hello World".toString()
 * printIfString(myString)
 * printIfString(0)
 * ```
 */
@PublishedApi
@Suppress("UNCHECKED_CAST")
internal fun <A : Allocator, T> Arc<RustAny, A>.downcastChecked(castValue: T): Arc<T, A> {
    val baseAddr = this.ptr.asPtr().rawAddress
    val entry = ArcInnerSlotTable.get<RustAny>(baseAddr)
    if (entry != null) {
        ArcInnerSlotTable.replaceData(baseAddr, castValue)
    }
    val (ptr, alloc) = Arc.intoInnerWithAllocator(this)
    return Arc.fromInnerIn(ptr, alloc)
}

@Suppress("UNCHECKED_CAST")
public inline fun <A : Allocator, reified T> Arc<RustAny, A>.downcast(): Result<Arc<T, A>, Arc<RustAny, A>> =
    if (this.deref().isType<T>()) {
        Result.Ok(this.downcastChecked(this.deref().rawValue as T))
    } else {
        Result.Err(this)
    }

/**
 * Downcasts the `Arc<dynamic Any + ThreadSafe>` to a concrete type.
 *
 * For a safe alternative see [downcast].
 *
 * # Examples
 *
 * ```kotlin
 * @feature(downcastUnchecked)
 * public fun doctestEntry() {
 *     val x: RustAny = RustAny.from(1)
 *     run {
 *         check(x.downcastUnchecked<Int>() == 1)
 *     }
 * }
 * ```
 *
 * # Safety
 *
 * The contained value must be of type `T`. Calling this method
 * with the incorrect type is *undefined behavior*.
 *
 * [downcast]: Self.downcast
 */
@Suppress("UNCHECKED_CAST")
public fun <A : Allocator, T> Arc<RustAny, A>.downcastUnchecked(): Arc<T, A> {
    val baseAddr = this.ptr.asPtr().rawAddress
    val entry = ArcInnerSlotTable.get<RustAny>(baseAddr)
    if (entry != null) {
        ArcInnerSlotTable.replaceData(baseAddr, entry.inner.data.rawValue as T)
    }
    val (ptr, alloc) = Arc.intoInnerWithAllocator(this)
    return Arc.fromInnerIn(ptr, alloc)
}

/**
 * Constructs a new `Weak<T>`, without allocating any memory.
 * Calling [upgrade] on the return value always gives [None].
 *
 * [upgrade]: Weak.upgrade
 *
 * # Examples
 *
 * ```kotlin
 * import std.sync.Weak
 *
 * val empty: Weak<Long> = Weak.new()
 * check(empty.upgrade() == null)
 * ```
 */
public fun <T> Weak.Companion.new(): Weak<T, Global> = Weak(ptr = NonNull.withoutProvenance(NonZeroUsize(Usize.MAX)), alloc = Global())

/**
 * Helper type to allow accessing the reference counts without
 * making any assertions about the data field.
 */
public open class WeakInner(
    public var weak: AtomicUsize,
    public var strong: AtomicUsize,
) {
    public companion object
}

/**
 * Converts a raw pointer previously created by [intoRaw] back into `Weak<T>`.
 *
 * This can be used to safely get a strong reference (by calling [upgrade]
 * later) or to deallocate the weak count by dropping the `Weak<T>`.
 *
 * It takes ownership of one weak reference (with the exception of pointers created by [new],
 * as these don't own anything; the method still works on them).
 *
 * # Safety
 *
 * The pointer must have originated from the [intoRaw] and must still own its potential
 * weak reference, and must point to a block of memory allocated by global allocator.
 *
 * It is allowed for the strong count to be 0 at the time of calling this. Nevertheless, this
 * takes ownership of one weak reference currently represented as a raw pointer (the weak
 * count is not modified by this operation) and therefore it must be paired with a previous
 * call to [intoRaw].
 * # Examples
 *
 * ```kotlin
 * import std.sync.Weak
 *
 * val strong = "hello".toOwned()
 * val raw1 = Arc.downgrade(strong).intoRaw()
 * val raw2 = Arc.downgrade(strong).intoRaw()
 * check(2 == Arc.weakCount(strong))
 * check("hello" == Weak.fromRaw(raw1).upgrade().unwrap())
 * check(1 == Arc.weakCount(strong))
 * (strong).let { }
 * // Decrement the last weak count.
 * check(Weak.fromRaw(raw2).upgrade() == null)
 * ```
 *
 * [new]: Weak.new
 * [intoRaw]: Weak.intoRaw
 * [upgrade]: Weak.upgrade
 */
public fun <T> Weak.Companion.fromRaw(ptr: ConstPtr): Weak<T, Global> {
    // SAFETY: Upheld by caller.
    return Weak.fromRawIn(ptr, Global())
}

/**
 * Consumes the `Weak<T>` and turns it into a raw pointer.
 *
 * This converts the weak pointer into a raw pointer, while still preserving the ownership of
 * one weak reference (the weak count is not modified by this operation). It can be turned
 * back into the `Weak<T>` with [fromRaw].
 *
 * The same restrictions of accessing the target of the pointer as with
 * [asPtr] apply.
 *
 * # Examples
 *
 * ```kotlin
 * import std.sync.Weak
 *
 * val strong = "hello".toOwned()
 * val weak = Arc.downgrade(strong)
 * val raw = weak.intoRaw()
 * check(1 == Arc.weakCount(strong))
 * check("hello" == raw)
 * (Weak.fromRaw(raw)).let { }
 * check(0 == Arc.weakCount(strong))
 * ```
 *
 * [fromRaw]: Weak.fromRaw
 * [asPtr]: Weak.asPtr
 */
public fun <T> Weak<T, Global>.intoRaw(): ConstPtr {
    val rawPtr = this.asPtr()
    this.disarmCleaner()
    return rawPtr
}

/**
 * Constructs a new `Weak<T>`, without allocating memory.
 * Calling [upgrade] on the return value always
 * gives [None].
 *
 * [upgrade]: Weak.upgrade
 *
 * # Examples
 *
 * ```kotlin
 * import std.sync.Weak
 *
 * val empty: Weak<Long> = Default.default()
 * check(empty.upgrade() == null)
 * ```
 */
public fun <T> defaultWeakT(): Weak<T, Global> = Weak.new()

public interface ArcEqIdent<T, A : Allocator> {
    public fun eq(other: Arc<T, A>): Boolean

    public fun ne(other: Arc<T, A>): Boolean
}

/**
 * We're doing this specialization here, and not as a more general optimization on `T`, because it
 * would otherwise add a cost to all equality checks on refs. We assume that `Arc`s are used to
 * store large values, that are slow to clone, but also heavy to check for equality, causing this
 * cost to pay off more easily. It's also more likely to have two `Arc` clones, that point to
 * the same value, than two `T`s.
 *
 * We can only do this when `T: Eq` as a `PartialEq` might be deliberately irreflexive.
 */
// Ptr-equality MarkerEq extension intentionally omitted because Arc implements ArcEqIdent<T, A> directly.

/**
 * Creates a new `Arc<T>`, with the `Default` value for `T`.
 *
 * # Examples
 *
 * ```kotlin
 * val x: Int = 0
 * check(x == 0)
 * ```
 */
public fun <T> defaultArcT(defaultTFn: () -> T): Arc<T, Global> = Arc.new(defaultTFn())

/**
 * Struct to hold the static `ArcInner` used for empty `Arc<String / CStr / [T]>` as
 * returned by `Default.default`.
 *
 * Layout notes:
 * * `repr(align(16))` so we can use it for `[T]` with `alignOf<T>() <= 16`.
 * * `repr(C)` so `inner` is at offset 0 (and thus guaranteed to actually be aligned to 16).
 * * `[UByte; 1]` (to be initialized with 0) so it can be used for `Arc<CStr>`.
 */
public open class SliceArcInnerForStatic internal constructor(
    public val fieldStorage: MutPtr,
) {
    public val inner: NonNull
        get() = NonNull.newUnchecked(MutPtr(fieldStorage.rawAddress))
}

public val MAX_STATIC_INNER_SLICE_ALIGNMENT: Int = 16

private val STATIC_INNER_SLICE_ADDR: Long =
    kmAlloc(32L, 16L).also { addr ->
        PrimitiveLayouts.USIZE.writeNative(addr, Usize.ONE)
        PrimitiveLayouts.USIZE.writeNative(addr + 8L, Usize.ONE)
        kmStoreU32(addr + 16L, 0u)
    }

private val STATIC_EMPTY_STRING_ADDR: Long = allocatePinnedStaticArcEntry("")

private val STATIC_EMPTY_CSTR_ADDR: Long = allocatePinnedStaticArcEntry(CStr.default())

private val STATIC_EMPTY_SLICE_ADDR: Long =
    allocatePinnedStaticArcEntry<List<Any?>>(emptyList(), fixedBaseAddr = STATIC_INNER_SLICE_ADDR)

public var STATIC_INNER_SLICE: SliceArcInnerForStatic =
    SliceArcInnerForStatic(fieldStorage = MutPtr(STATIC_EMPTY_SLICE_ADDR))

/**
 * Creates an empty str inside an Arc
 *
 * This may or may not share an allocation with other Arcs.
 */
public fun defaultArcString(): Arc<String, Global> {
    val staticPtr = NonNull.newUnchecked(MutPtr(STATIC_EMPTY_STRING_ADDR))
    val thisRef = Arc.fromInner<String>(staticPtr)
    thisRef.disarmCleaner()
    return thisRef.clone()
}

/**
 * Creates an empty CStr inside an Arc
 *
 * This may or may not share an allocation with other Arcs.
 */
public fun defaultArcCStr(): Arc<CStr, Global> {
    val staticPtr = NonNull.newUnchecked(MutPtr(STATIC_EMPTY_CSTR_ADDR))
    val thisRef = Arc.fromInner<CStr>(staticPtr)
    thisRef.disarmCleaner()
    return thisRef.clone()
}

/**
 * Creates an empty `[T]` inside an Arc
 *
 * This may or may not share an allocation with other Arcs.
 */
public fun <T> defaultArcTSlice(typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Arc<List<T>, Global> {
    if (typeLayoutT is UnresolvedTypeLayout || alignOf<T>(typeLayoutT = typeLayoutT) <= MAX_STATIC_INNER_SLICE_ALIGNMENT.toUsize()) {
        val staticPtr = NonNull.newUnchecked(MutPtr(STATIC_EMPTY_SLICE_ADDR))
        val thisRef = Arc.fromInner<List<T>>(staticPtr)
        thisRef.disarmCleaner()
        return thisRef.clone()
    }
    val arr: List<T> = listOf()
    return Arc.copyFromSlice(arr)
}

public fun <T> defaultPinArcT(defaultTFn: () -> T): Pin<Arc<T, Global>> {
    // SAFETY: We own and create the pinned pointer.
    return Pin.newUnchecked(Arc.new(defaultTFn()))
}

/**
 * Converts a `T` into an `Arc<T>`
 *
 * The conversion moves the value into a
 * newly allocated `Arc`. It is equivalent to
 * calling `Arc.new(t)`.
 *
 * # Example
 * ```kotlin
 * val x = 5
 * val arc = 5
 * check(Arc.from(x) == arc)
 * ```
 */
public fun <T> fromArcT(t: T): Arc<T, Global> = Arc.new(t)

/**
 * Converts a [`[T; N]`](prim@array) into an `Arc<[T]>`.
 *
 * The conversion moves the array into a newly allocated `Arc`.
 *
 * # Example
 *
 * ```kotlin
 * val original: IntArray = intArrayOf(1, 2, 3)
 * val shared: List<Int> = Arc.from(original)
 * check(listOf(1, 2, 3) == shared)
 * ```
 */
public fun <T> fromArcTSlice(v: List<T>, n: Usize = Usize.ZERO): Arc<List<T>, Global> = Arc.copyFromSlice(v)

/**
 * Allocates a reference-counted slice and fills it by cloning `v`s items.
 *
 * # Example
 *
 * ```kotlin
 * val original: List<Int> = listOf(1, 2, 3)
 * val shared: List<Int> = Arc.from(original)
 * check(listOf(1, 2, 3) == shared)
 * ```
 */
public fun <T> fromArcTSlice(v: List<T>): Arc<List<T>, Global> = Arc.copyFromSlice(v)

/**
 * Allocates a reference-counted slice and fills it by cloning `v`s items.
 *
 * # Example
 *
 * ```kotlin
 * var original = mutableListOf(1, 2, 3)
 * val original1: MutableList<Int> = original
 * val shared: List<Int> = Arc.from(original1)
 * check(listOf(1, 2, 3) == shared)
 * ```
 */
@kotlin.jvm.JvmName("fromArcTSliceMut")
public fun <T> fromArcTSlice(v: MutableList<T>): Arc<List<T>, Global> = Arc.copyFromSlice(v.toList())

/**
 * Allocates a reference-counted `String` and copies `v` into it.
 *
 * # Example
 *
 * ```kotlin
 * val shared: String = Arc.from("eggplant")
 * check("eggplant" == shared)
 * ```
 */
public fun fromArcString(v: String): Arc<String, Global> = Arc.new(v)

/**
 * Allocates a reference-counted slice and moves `v`s items into it.
 *
 * # Example
 *
 * ```kotlin
 * val unique: List<Int> = mutableListOf(1, 2, 3)
 * val shared: List<Int> = Arc.from(unique)
 * check(listOf(1, 2, 3) == shared)
 * ```
 */
@Suppress("UNCHECKED_CAST")
public fun <T, A : AllocatorNightly> fromArcTSliceA(v: Vec<T, A>): Arc<List<T>, A> {
    val items = v.asSlice().toList()
    val elemLayout = v.elemLayout
    val parts = v.intoRawPartsWithAllocator()
    val vecPtr = parts[0] as MutPtr
    val len = parts[1] as Usize
    val cap = parts[2] as Usize
    val alloc = parts[3] as A
    val rcPtr = Arc.allocateForSliceIn<T, A>(len, alloc)
    ArcInnerSlotTable.replaceData(rcPtr.rawAddress, items, sliceLen = items.size.toUsize())
    Vec.fromRawPartsIn<T, A>(vecPtr, Usize.ZERO, cap, kmCloneAlloc(alloc), elemLayout).drop()
    return Arc.fromPtrIn(rcPtr, alloc)
}

/**
 * Creates an atomically reference-counted pointer from a clone-on-write
 * pointer by copying its content.
 *
 * # Example
 *
 * ```kotlin
 * val cow: String = "eggplant"
 * val shared: String = Arc.from(cow)
 * check("eggplant" == shared)
 * ```
 */
@Suppress("UNCHECKED_CAST")
public fun <Owned, B> fromArcB(cow: Cow<B, Owned>): Arc<B, Global> where B : ToOwned<Owned> =
    when (cow) {
        is Cow.Borrowed -> Arc.new(cow.value)
        is Cow.Owned ->
            when (val owned = cow.value) {
                is Vec<*, *> -> Arc.copyFromSlice(owned.asSlice()) as Arc<B, Global>
                else -> Arc.new(owned as B)
            }
    }

/**
 * Converts an atomically reference-counted string slice into a byte slice.
 *
 * # Example
 *
 * ```kotlin
 * val string: String = Arc.from("eggplant")
 * val bytes: List<UByte> = Arc.from(string)
 * check("eggplant".encodeToByteArray().map { it.toUByte() } == bytes)
 * ```
 */
public fun fromArcUByteSlice(rc: Arc<String, Global>): Arc<List<UByte>, Global> {
    val bytes = rc.deref().encodeToByteArray().map { it.toUByte() }
    val (ptr, alloc) = Arc.intoInnerWithAllocator(rc)
    ArcInnerSlotTable.replaceData(ptr.asPtr().rawAddress, bytes)
    return Arc.fromInnerIn(ptr, alloc)
}

public fun <T, A : Allocator> tryFromArcTArraynA(boxedSlice: Arc<List<T>, A>, n: Usize = Usize.ZERO): Result<Arc<List<T>, A>, Arc<List<T>, A>> =
    if (boxedSlice.deref().size.toUsize() == n) {
        val (ptr, alloc) = Arc.intoInnerWithAllocator(boxedSlice)
        Result.Ok(Arc.fromInnerIn(ptr, alloc))
    } else {
        Result.Err(boxedSlice)
    }

/**
 * Takes each element in the `Iterator` and collects it into an `Arc<[T]>`.
 *
 * # Performance characteristics
 *
 * ## The general case
 *
 * In the general case, collecting into `Arc<[T]>` is done by first
 * collecting into a `List<T>`. That is, when writing the following:
 *
 * ```kotlin
 * val evens: List<UByte> = (0 until 10).filter({ x -> x % 2 == 0 }).toMutableList()
 * ```
 *
 * this behaves as if we wrote:
 *
 * ```kotlin
 * val evens: List<UByte> = (0 until 10).filter({ x -> x % 2 == 0 }).collect<Vec>().into()
 * // A second allocation for `Arc<[T]>` happens here.
 * ```
 *
 * This will allocate as many times as needed for constructing the `List<T>`
 * and then it will allocate once for turning the `List<T>` into the `Arc<[T]>`.
 *
 * ## Iterators of known length
 *
 * When your `Iterator` has a known exact size,
 * a single allocation will be made for the `Arc<[T]>`. For example:
 *
 * ```kotlin
 * val evens: List<UByte> = (0 until 10).toMutableList()
 * // Just a single allocation happens here.
 * ```
 */
public fun <T, I : Iterable<T>> fromIteratorFromIterArcTSlice(iter: I): Arc<List<T>, Global> = iter.iterator().toArcSlice()

/**
 * Specialization trait used for collecting into `Arc<[T]>`.
 */
public interface ToArcSlice<T> : Iterator<T> {
    public fun toArcSlice(): Arc<List<T>, Global>
}

public fun <T, I : Iterator<T>> I.toArcSlice(): Arc<List<T>, Global> = Arc.copyFromSlice(this.asSequence().toList())

public fun <T, I : Iterator<T>> I.toArcSliceT(): Arc<List<T>, Global> = this.toArcSlice()

/**
 * Gets the offset within an `ArcInner` for the payload behind a pointer.
 *
 * # Safety
 *
 * The pointer must point to (and have valid metadata for) a previously
 * valid instance of T, but the T is allowed to be dropped.
 */
public fun dataOffset(ptr: ConstPtr): Usize {
    // Align the unsized value to the end of the ArcInner.
    // Because ArcInner is repr(C), it will always be the last field in memory.
    // SAFETY: since the only unsized types possible are slices, trait objects,
    // and extern types, the input safety requirement is currently enough to
    // satisfy the requirements of Alignment.ofValRaw; this is an implementation
    // detail of the language that must not be relied upon outside of std.
    return dataOffsetAlignment(Alignment.ofValRaw(ptr))
}

public fun dataOffsetAlignment(alignment: Alignment): Usize = ARC_HEADER_LAYOUT.size() + ARC_HEADER_LAYOUT.paddingNeededFor(alignment)

/**
 * A unique owning pointer to an [ArcInner] **that does not imply the contents are initialized,**
 * but will deallocate it (without dropping the value) when dropped.
 *
 * This is a helper for [Arc.makeMut] to ensure correct cleanup on panic.
 */
public open class UniqueArcUninit<T, A : Allocator> internal constructor(
    ptrCtorArg: NonNull,
    public var layoutForValue: Layout,
    public var alloc: A?,
) : Drop,
    KmForgettableResource {
    public var ptr: NonNull = ptrCtorArg
        internal set

    internal val handleState: ArcHandleState<A> =
        ArcHandleState(
            baseAddr = ptrCtorArg.asPtr().rawAddress,
            alloc = alloc,
            kind = ArcHandleKind.UNIQUE_UNINIT,
            armed = alloc != null && ptrCtorArg.asPtr().rawAddress != 0L,
            fallbackLayout = arcinnerLayoutForValueLayout(layoutForValue),
        )

    private val resourceCleaner: KmResourceCleaner =
        handleState.let { state ->
            kmRegisterResourceCleaner(this) { state.release() }
        }

    public override fun disarmCleaner() {
        handleState.armed = false
        resourceCleaner.disarmCleaner()
    }

    override fun close() {
        this.drop()
    }

    /**
     * Returns the pointer to be written into to initialize the [Arc].
     */
    public open fun dataPtr(): MutPtr {
        val baseAddr = this.ptr.asPtr().rawAddress
        val entry = ArcInnerSlotTable.get<Any?>(baseAddr)
        if (entry != null) {
            return MutPtr(entry.dataAddr())
        }
        val offset = dataOffsetAlignment(this.layoutForValue.alignment())
        return MutPtr(baseAddr + offset.toLong())
    }

    /**
     * Upgrade this into a normal [Arc].
     *
     * # Safety
     *
     * The data must have been initialized (by writing to [Self.dataPtr]).
     */
    public open fun intoArc(): Arc<T, A> {
        val ptr = this.ptr.asPtr()
        val alloc = this.alloc.also { this.alloc = null }!!
        this.disarmCleaner()
        val baseAddr = ptr.rawAddress
        ArcInnerSlotTable
            .get<Any?>(baseAddr)
            ?.inner
            ?.strong
            ?.store(Usize.ONE, Release)
        return Arc.fromPtrIn(ptr, alloc)
    }

    public override fun drop() {
        val allocToFree = this.alloc.also { this.alloc = null }
        this.disarmCleaner()
        if (allocToFree != null) {
            releaseUniqueUninitRef(
                this.ptr.asPtr().rawAddress,
                allocToFree,
                arcinnerLayoutForValueLayout(this.layoutForValue),
            )
        }
    }

    public companion object {
        public operator fun <T, A : Allocator> invoke(
            ptr: NonNull,
            layoutForValue: Layout,
            alloc: A?,
        ): UniqueArcUninit<T, A> =
            UniqueArcUninit<T, A>(
                ptrCtorArg = ptr,
                layoutForValue = layoutForValue,
                alloc = alloc,
            )

        /**
         * Allocates an ArcInner with layout suitable to contain `forValue` or a clone of it.
         */
        public fun <T, A : Allocator> new(forValue: T, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): UniqueArcUninit<T, A> =
            when (val r = tryNew(forValue, alloc, typeLayoutT)) {
                is Result.Ok<*, *> -> r.okValue()
                is Result.Err<*, *> -> handleAllocError(arcinnerLayoutForValueLayout(safeArcValueLayout(typeLayoutT)))
            }

        /**
         * Allocates an ArcInner with layout suitable to contain `forValue` or a clone of it,
         * returning an error if allocation fails.
         */
        @Suppress("UNUSED_PARAMETER")
        public fun <T, A : Allocator> tryNew(forValue: T, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<UniqueArcUninit<T, A>, AllocError> {
            val layout = safeArcValueLayout(typeLayoutT)
            val entryResult =
                allocateArcInnerEntry(
                    alloc = alloc,
                    valueLayout = layout,
                    zeroed = false,
                    strongInit = 0,
                    weakInit = 1,
                    dataInit = { MaybeUninit.uninit<T>(NativeHandleTypeLayout("T")) },
                )
            val entry =
                when (entryResult) {
                    is Result.Ok<*, *> -> entryResult.okValue()
                    is Result.Err<*, *> -> return Result.Err(entryResult.errValue())
                }
            return Result.Ok(
                UniqueArcUninit(
                    ptr = NonNull.newUnchecked(MutPtr(entry.baseAddr)),
                    layoutForValue = layout,
                    alloc = alloc,
                ),
            )
        }
    }
}

public fun <T : Error> Arc<T, Global>.cause(): Error? = this.deref().cause()

public fun <T : Error> Arc<T, Global>.source(): Error? = this.deref().source()

public fun <T : Error> Arc<T, Global>.provide(req: Request) {
    this.deref().provide(req)
}

/**
 * A uniquely owned [Arc].
 *
 * This represents an `Arc` that is known to be uniquely owned -- that is, have exactly one strong
 * reference. Multiple weak pointers can be created, but attempts to upgrade those to strong
 * references will fail unless the `UniqueArc` they point to has been converted into a regular `Arc`.
 *
 * Because it is uniquely owned, the contents of a `UniqueArc` can be freely mutated. A common
 * use case is to have an object be mutable during its initialization phase but then have it become
 * immutable and converted to a normal `Arc`.
 *
 * This can be used as a flexible way to create cyclic data structures, as in the example below.
 *
 * ```kotlin
 * import std.sync.UniqueArc
 * import std.sync.Weak
 *
 * @feature(uniqueRcArc)
 * public fun doctestEntry() {
 *     open class Gadget(public var me: Weak<Gadget>)
 *     fun createGadget(): Gadget? {
 *         var rc = UniqueArc.new(Gadget(me = Weak.new()))
 *         rc.me = UniqueArc.downgrade(rc)
 *         return UniqueArc.intoArc(rc)
 *     }
 *     createGadget()!!
 * }
 * ```
 *
 * An advantage of using `UniqueArc` over [Arc.newCyclic] to build cyclic data structures is that
 * [Arc.newCyclic]s `dataFn` parameter cannot be async or return a [Result]. As shown in the
 * previous example, `UniqueArc` allows for more flexibility in the construction of cyclic data,
 * including fallible or async constructors.
 */
public open class UniqueArc<T, A : Allocator> internal constructor(
    ptrCtorArg: NonNull,
    // Define the ownership of `ArcInner<T>` for drop-check
    public var marker: Unit,
    // Invariance is necessary for soundness: once other `Weak`
    // references exist, we already have a form of shared mutability!
    public var marker2: Unit,
    public var alloc: A,
) : Deref<T>,
    DerefMut<T>,
    Borrow<T>,
    BorrowMut<T>,
    AsRef<T>,
    AsMut<T>,
    PinSafePointer,
    DerefPure,
    Drop,
    KmForgettableResource {
    public var ptr: NonNull = ptrCtorArg
        internal set

    internal val handleState: ArcHandleState<A> =
        ArcHandleState(
            baseAddr = ptrCtorArg.asPtr().rawAddress,
            alloc = alloc,
            kind = ArcHandleKind.UNIQUE,
            armed = ptrCtorArg.asPtr().rawAddress != 0L && ptrCtorArg.asPtr().rawAddress != ARC_DANGLING_ADDR,
        )

    private val resourceCleaner: KmResourceCleaner =
        handleState.let { state ->
            kmRegisterResourceCleaner(this) { state.release() }
        }

    public override fun disarmCleaner() {
        handleState.armed = false
        resourceCleaner.disarmCleaner()
    }

    override fun close() {
        this.drop()
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        f.append(this.deref().toString())
        return Result.Ok(Unit)
    }

    public open fun fmtDebug(f: StringBuilder): Result<Unit, Unit> {
        f.append(this.deref().toString())
        return Result.Ok(Unit)
    }

    public open fun fmtPointer(f: StringBuilder): Result<Unit, Unit> {
        f.append(
            this.ptr
                .asPtr()
                .rawAddress
                .toString(16),
        )
        return Result.Ok(Unit)
    }

    public override fun borrow(): T = this.deref()

    public override fun borrowMut(): T = this.derefMut()

    public override fun asRef(): T = this.deref()

    public override fun asMut(): T = this.derefMut()

    /**
     * Equality for two `UniqueArc`s.
     *
     * Two `UniqueArc`s are equal if their inner values are equal.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.UniqueArc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueArc.new(5)
     *     check(five == UniqueArc.new(5))
     * }
     * ```
     */
    public open fun eq(other: UniqueArc<T, A>): Boolean = this.deref() == other.deref()

    public open fun ne(other: UniqueArc<T, A>): Boolean = !this.eq(other)

    /**
     * Partial comparison for two `UniqueArc`s.
     *
     * The two are compared by calling `partialCmp()` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.cmp.Ordering
     * import std.sync.UniqueArc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueArc.new(5)
     *     check(Ordering.Less == five.partialCmp(UniqueArc.new(6)))
     * }
     * ```
     */
    public open fun partialCmp(other: UniqueArc<T, A>): Ordering? =
        kmPartialCompareValues(this.deref(), other.deref())?.let { arcOrderingFromCmpInt(it) }

    /**
     * Less-than comparison for two `UniqueArc`s.
     *
     * The two are compared by calling `<` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.UniqueArc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueArc.new(5)
     *     check(five < UniqueArc.new(6))
     * }
     * ```
     */
    public open fun lt(other: UniqueArc<T, A>): Boolean = (this.partialCmp(other))?.isLt() == true

    /**
     * Less than or equal to' comparison for two `UniqueArc`s.
     *
     * The two are compared by calling `<=` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.UniqueArc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueArc.new(5)
     *     check(five <= UniqueArc.new(5))
     * }
     * ```
     */
    public open fun le(other: UniqueArc<T, A>): Boolean = (this.partialCmp(other))?.isLe() == true

    /**
     * Greater-than comparison for two `UniqueArc`s.
     *
     * The two are compared by calling `>` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.UniqueArc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueArc.new(5)
     *     check(five > UniqueArc.new(4))
     * }
     * ```
     */
    public open fun gt(other: UniqueArc<T, A>): Boolean = (this.partialCmp(other))?.isGt() == true

    /**
     * Greater than or equal to' comparison for two `UniqueArc`s.
     *
     * The two are compared by calling `>=` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.UniqueArc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueArc.new(5)
     *     check(five >= UniqueArc.new(5))
     * }
     * ```
     */
    public open fun ge(other: UniqueArc<T, A>): Boolean = (this.partialCmp(other))?.isGe() == true

    /**
     * Comparison for two `UniqueArc`s.
     *
     * The two are compared by calling `cmp()` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.cmp.Ordering
     * import std.sync.UniqueArc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueArc.new(5)
     *     check(Ordering.Less == five.cmp(UniqueArc.new(6)))
     * }
     * ```
     */
    public open fun cmp(other: UniqueArc<T, A>): Ordering =
        arcOrderingFromCmpInt(kmCompareValues(this.deref(), other.deref()))

    public override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UniqueArc<*, *>) return false
        return this.deref() == other.deref()
    }

    public override fun hashCode(): Int = this.deref()?.hashCode() ?: 0

    public open fun inner(): ArcInner<T> {
        val baseAddr = this.ptr.asPtr().rawAddress
        return ArcInnerSlotTable.get<T>(baseAddr)?.inner
            ?: error("UniqueArc points to unregistered or freed allocation at 0x${baseAddr.toString(16)}")
    }

    public override fun deref(): T = this.inner().data

    // @unstable(feature = "uniqueRcArc", issue = "112566")

    public override fun derefMut(): T = this.inner().data

    // @unstable(feature = "derefPureTrait", issue = "87121")

    public override fun drop() {
        if (!handleState.armed) return
        this.disarmCleaner()
        releaseUniqueRef(this.ptr.asPtr().rawAddress, this.alloc)
    }

    public companion object {
        public operator fun <T, A : Allocator> invoke(
            ptr: NonNull,
            marker: Unit,
            marker2: Unit,
            alloc: A,
        ): UniqueArc<T, A> =
            UniqueArc<T, A>(
                ptrCtorArg = ptr,
                marker = marker,
                marker2 = marker2,
                alloc = alloc,
            )

        // @unstable(feature = "allocatorApi", issue = "163177")

        /**
         * Creates a new `UniqueArc` in the provided allocator.
         *
         * Weak references to this `UniqueArc` can be created with [UniqueArc.downgrade]. Upgrading
         * these weak references will fail before the `UniqueArc` has been converted into an [Arc].
         * After converting the `UniqueArc` into an [Arc], any weak references created beforehand will
         * point to the new [Arc].
         */
        public fun <T, A : Allocator> newIn(
            data: T,
            alloc: A,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
        ): UniqueArc<T, A> =
            when (val r = tryNewIn(data, alloc, typeLayoutT)) {
                is Result.Ok<*, *> -> r.okValue()
                is Result.Err<*, *> -> {
                    val layout =
                        if (typeLayoutT !is UnresolvedTypeLayout) {
                            arcinnerLayoutForValueLayout(Layout.fromSizeAlignUnchecked(typeLayoutT.sizeBytes.toUsize(), typeLayoutT.alignBytes.toUsize()))
                        } else {
                            ARC_HEADER_LAYOUT
                        }
                    handleAllocError(layout)
                }
            }

        // @unstable(feature = "allocatorApi", issue = "163177")

        /**
         * Like [`newIn`](Self.newIn), but returns an error if the allocation
         * fails, instead of calling [handleAllocError].
         */
        public fun <T, A : Allocator> tryNewIn(
            data: T,
            alloc: A,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
        ): Result<UniqueArc<T, A>, AllocError> {
            val valueLayout =
                if (typeLayoutT !is UnresolvedTypeLayout) {
                    Layout.fromSizeAlignUnchecked(typeLayoutT.sizeBytes.toUsize(), typeLayoutT.alignBytes.toUsize())
                } else {
                    Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
                }
            val entryResult =
                allocateArcInnerEntry(
                    alloc = alloc,
                    valueLayout = valueLayout,
                    zeroed = false,
                    strongInit = 0,
                    weakInit = 1,
                    dataInit = { data },
                    typeLayout = typeLayoutT,
                )
            val entry =
                when (entryResult) {
                    is Result.Ok<*, *> -> entryResult.okValue()
                    is Result.Err<*, *> -> return Result.Err(entryResult.errValue())
                }
            return Result.Ok(UniqueArc(ptr = NonNull.newUnchecked(MutPtr(entry.baseAddr)), marker = Unit, marker2 = Unit, alloc = alloc))
        }

        // @unstable(feature = "allocatorApi", issue = "163177")

        /**
         * Consumes the `UniqueArc`, returning its wrapped value and allocator.
         */
        public fun <T, A : Allocator> unwrapWithAllocator(thisRef: UniqueArc<T, A>): Pair<T, A> {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val entry =
                ArcInnerSlotTable.get<T>(baseAddr)
                    ?: error("UniqueArc points to unregistered or freed allocation at 0x${baseAddr.toString(16)}")
            val value = entry.inner.data
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            releaseWeakRef(baseAddr, alloc)
            return Pair(value, alloc)
        }

        /**
         * Consumes the `UniqueArc`, returning its wrapped value.
         */
        public fun <T, A : Allocator> unwrap(thisRef: UniqueArc<T, A>): T = UniqueArc.unwrapWithAllocator(thisRef).first

        /**
         * Maps the value in a `UniqueArc`, reusing the allocation if possible.
         *
         * `f` is called on a reference to the value in the `UniqueArc`, and the result is returned,
         * also in a `UniqueArc`.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `UniqueArc.map(u, f)` instead of `u.map(f)`. This
         * is so that there is no conflict with a method on the inner type.
         *
         * # Examples
         *
         * ```kotlin
         * import std.sync.UniqueArc
         *
         * @feature(uniqueRcArc)
         * public fun doctestEntry() {
         *     val r = UniqueArc.new(7)
         *     val new = UniqueArc.map(r, { i -> i + 7 })
         *     check(new == 14)
         * }
         * ```
         */
        public fun <T, A : Allocator, U> map(
            thisRef: UniqueArc<T, A>,
            f: (T) -> U,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
            typeLayoutU: TypeLayout<U> = UnresolvedTypeLayout(),
        ): UniqueArc<U, A> {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val slot = ArcInnerSlotTable.get<T>(baseAddr)
            if (slot != null &&
                hasMatchingConcreteArcLayout(typeLayoutT, typeLayoutU) &&
                UniqueArc.weakCount(thisRef) == Usize.ZERO
            ) {
                val (ptr, alloc) = UniqueArc.intoInnerWithAllocator(thisRef)
                val mapped = f(slot.inner.data)
                ArcInnerSlotTable.replaceData(baseAddr, mapped, typeLayoutU)
                return UniqueArc.fromInnerIn(ptr, alloc)
            }
            val (value, alloc1) = UniqueArc.unwrapWithAllocator(thisRef)
            return UniqueArc.newIn(f(value), alloc1, typeLayoutU)
        }

        /**
         * Attempts to map the value in a `UniqueArc`, reusing the allocation if possible.
         *
         * `f` is called on a reference to the value in the `UniqueArc`, and if the operation succeeds,
         * the result is returned, also in a `UniqueArc`.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `UniqueArc.tryMap(u, f)` instead of `u.tryMap(f)`. This
         * is so that there is no conflict with a method on the inner type.
         *
         * # Examples
         *
         * ```kotlin
         * import std.sync.UniqueArc
         *
         * @feature(smartPointerTryMap)
         * @feature(uniqueRcArc)
         * public fun doctestEntry() {
         *     val b = UniqueArc.new(7)
         *     val new = UniqueArc.tryMap(b, UInt.tryFrom).unwrap()
         *     check(new == 7)
         * }
         * ```
         */
        public fun <Output, Residual, T, A : Allocator> tryMap(
            thisRef: UniqueArc<T, A>,
            f: (T) -> Result<Output, Residual>,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
            typeLayoutOutput: TypeLayout<Output> = UnresolvedTypeLayout(),
        ): Result<UniqueArc<Output, A>, Residual> {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val slot = ArcInnerSlotTable.get<T>(baseAddr)
            if (slot != null &&
                hasMatchingConcreteArcLayout(typeLayoutT, typeLayoutOutput) &&
                UniqueArc.weakCount(thisRef) == Usize.ZERO
            ) {
                val (ptr, alloc) = UniqueArc.intoInnerWithAllocator(thisRef)
                val mapped: Output =
                    when (val tryResult = f(slot.inner.data)) {
                        is Result.Ok -> tryResult.value
                        is Result.Err -> {
                            releaseWeakRef(baseAddr, alloc)
                            return Result.Err(tryResult.value)
                        }
                    }
                ArcInnerSlotTable.replaceData(baseAddr, mapped, typeLayoutOutput)
                return Result.Ok(UniqueArc.fromInnerIn(ptr, alloc))
            }
            val (value, alloc1) = UniqueArc.unwrapWithAllocator(thisRef)
            val mapped: Output =
                when (val tryResult = f(value)) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            return Result.Ok(UniqueArc.newIn(mapped, alloc1, typeLayoutOutput))
        }

        public fun <T, A : Allocator> fromRawWithAllocator(ptr: ConstPtr, alloc: A): UniqueArc<T, A> {
            val baseAddr = ArcInnerSlotTable.resolveBaseAddr(ptr)
            return UniqueArc(ptr = NonNull.newUnchecked(MutPtr(baseAddr)), marker = Unit, marker2 = Unit, alloc = alloc)
        }

        public fun <T, A : Allocator> intoRawWithAllocator(thisRef: UniqueArc<T, A>): Pair<ConstPtr, A> {
            val rawPtr = UniqueArc.asPtr(thisRef)
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            return Pair(rawPtr, alloc)
        }

        /**
         * Converts the `UniqueArc` into a regular [Arc].
         *
         * This consumes the `UniqueArc` and returns a regular [Arc] that contains the `value` that
         * is passed to `intoArc`.
         *
         * Any weak references created before this method is called can now be upgraded to strong
         * references.
         */
        public fun <T, A : Allocator> intoArc(thisRef: UniqueArc<T, A>): Arc<T, A> {
            val ptr = thisRef.ptr
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            thisRef.inner().strong.store(Usize.ONE, Release)
            return Arc.fromInnerIn(ptr, alloc)
        }

        public fun <T, A : Allocator> weakCount(thisRef: UniqueArc<T, A>): Usize = thisRef.inner().weak.load(Acquire) - Usize.ONE

        public fun <T, A : Allocator> asPtr(thisRef: UniqueArc<T, A>): ConstPtr {
            val baseAddr = thisRef.ptr.asPtr().rawAddress
            val entry = ArcInnerSlotTable.get<T>(baseAddr)
            return ConstPtr(entry?.dataAddr() ?: (baseAddr + ARC_HEADER_BYTES.toLong()), thisRef.ptr.asPtr().rawMeta)
        }

        public fun <T, A : Allocator> intoInnerWithAllocator(thisRef: UniqueArc<T, A>): Pair<NonNull, A> {
            val ptr = thisRef.ptr
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            return Pair(ptr, alloc)
        }

        public fun <T, A : Allocator> fromInnerIn(ptr: NonNull, alloc: A): UniqueArc<T, A> = UniqueArc(ptr = ptr, marker = Unit, marker2 = Unit, alloc = alloc)

        /**
         * Creates a new weak reference to the `UniqueArc`.
         *
         * Attempting to upgrade this weak reference will fail before the `UniqueArc` has been converted
         * to a [Arc] using [UniqueArc.intoArc].
         */
        public fun <T, A : Allocator> downgrade(thisRef: UniqueArc<T, A>): Weak<T, A> {
            val oldSize = thisRef.inner().weak.fetchAdd(Usize.ONE, Relaxed)
            if (oldSize > MAX_REFCOUNT) {
                kmAbort()
            }
            return Weak(ptr = thisRef.ptr, alloc = kmCloneAlloc(thisRef.alloc))
        }
    }
}

// @unstable(feature = "coerceUnsized", issue = "18598")

// @unstable(feature = "uniqueRcArc", issue = "112566")

public fun <T> fromUniqueArcT(value: T): UniqueArc<T, Global> = UniqueArc.new(value)

/**
 * Creates a new `UniqueArc`.
 *
 * Weak references to this `UniqueArc` can be created with [UniqueArc.downgrade]. Upgrading
 * these weak references will fail before the `UniqueArc` has been converted into an [Arc].
 * After converting the `UniqueArc` into an [Arc], any weak references created beforehand will
 * point to the new [Arc].
 */
public fun <T> UniqueArc.Companion.new(value: T): UniqueArc<T, Global> = UniqueArc.newIn(value, Global())

/**
 * Like [`new`](Self.new), but returns an error if the allocation
 * fails, instead of calling [handleAllocError].
 */
public fun <T> UniqueArc.Companion.tryNew(value: T): Result<UniqueArc<T, Global>, AllocError> = UniqueArc.tryNewIn(value, Global())

/**
 * Writes the value and converts to `UniqueArc<T, A>`.
 *
 * This method converts similarly to [`assumeInit`](Self.assumeInit) but
 * writes `value` into it before conversion, thus guaranteeing safety.
 */
public fun <T, A : Allocator> UniqueArc.Companion.write(thisRef: UniqueArc<MaybeUninit<T>, A>, value: T): UniqueArc<T, A> {
    thisRef.derefMut().write(value)
    return thisRef.assumeInit()
}

/**
 * Converts to `UniqueArc<T, A>`.
 *
 * # Safety
 *
 * As with [MaybeUninit.assumeInit],
 * it is up to the caller to guarantee that the value
 * really is in an initialized state.
 * Calling this when the content is not yet fully initialized
 * causes immediate undefined behavior.
 *
 * [MaybeUninit.assumeInit]: mem.MaybeUninit.assumeInit
 */
@Suppress("UNCHECKED_CAST")
public fun <T, A : Allocator> UniqueArc<MaybeUninit<T>, A>.assumeInit(): UniqueArc<T, A> {
    val baseAddr = this.ptr.asPtr().rawAddress
    val entry = ArcInnerSlotTable.get<MaybeUninit<T>>(baseAddr)
    if (entry != null) {
        val initialized = entry.inner.data.assumeInit()
        ArcInnerSlotTable.replaceData(baseAddr, initialized)
    }
    val (ptr, alloc) = UniqueArc.intoInnerWithAllocator(this)
    return UniqueArc.fromInnerIn(ptr, alloc)
}

public fun <T : Allocator, A : Allocator> Arc<T, A>.allocate(layout: Layout): Result<NonNull, AllocError> = this.deref().allocate(layout)

public fun <T : Allocator, A : Allocator> Arc<T, A>.allocateZeroed(layout: Layout): Result<NonNull, AllocError> = this.deref().allocateZeroed(layout)

public fun <T : Allocator, A : Allocator> Arc<T, A>.deallocate(ptr: NonNull, layout: Layout) {
    this.deref().deallocate(ptr, layout)
}

public fun <T : Allocator, A : Allocator> Arc<T, A>.grow(ptr: NonNull, oldLayout: Layout, newLayout: Layout): Result<NonNull, AllocError> =
    this.deref().grow(ptr, oldLayout, newLayout)

public fun <T : Allocator, A : Allocator> Arc<T, A>.growZeroed(ptr: NonNull, oldLayout: Layout, newLayout: Layout): Result<NonNull, AllocError> =
    this.deref().growZeroed(ptr, oldLayout, newLayout)

public fun <T : Allocator, A : Allocator> Arc<T, A>.shrink(ptr: NonNull, oldLayout: Layout, newLayout: Layout): Result<NonNull, AllocError> =
    this.deref().shrink(ptr, oldLayout, newLayout)

/**
 * This trait impl is unstable and only usable on nightly with `feature(allocatorExt)`.
 */
