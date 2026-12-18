// port-lint: source rcs/rc.rs
package io.github.kotlinmania.rustlang.alloc.rcs.rc

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.alloc.handleAllocError
import io.github.kotlinmania.rustlang.alloc.borrow.Cow
import io.github.kotlinmania.rustlang.alloc.borrow.ToOwned
import io.github.kotlinmania.rustlang.alloc.boxed.Box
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
import io.github.kotlinmania.rustlang.core.cell.Cell
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.clone.CloneToUninit
import io.github.kotlinmania.rustlang.core.clone.Share
import io.github.kotlinmania.rustlang.core.clone.UseCloned
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.convert.AsMut
import io.github.kotlinmania.rustlang.core.convert.AsRef
import io.github.kotlinmania.rustlang.core.hint.assertUnchecked
import io.github.kotlinmania.rustlang.core.intrinsics.KmForgettableResource
import io.github.kotlinmania.rustlang.core.intrinsics.KmResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmAbort
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmAtomicCxchgU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmAtomicStoreU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmRegisterResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmSpinLoopHint
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU64
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.alignOf
import io.github.kotlinmania.rustlang.core.mem.alignment.Alignment
import io.github.kotlinmania.rustlang.core.mem.forget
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
import io.github.kotlinmania.rustlang.core.ptr.dropInPlace
import io.github.kotlinmania.rustlang.core.ptr.mutptr.byteAdd
import io.github.kotlinmania.rustlang.core.ptr.mutptr.cast
import io.github.kotlinmania.rustlang.core.ptr.mutptr.castSlice
import io.github.kotlinmania.rustlang.core.ptr.mutptr.withMetadataOf
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.ptr.nonnull.asNonNullPtr
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

// Single-threaded reference-counting pointers. `Rc` stands for Reference
// Counted'.
//
// The type [`Rc.T`][Rc] provides shared ownership of a value of type `T`,
// allocated in the heap. Invoking [`clone`][clone] on [Rc] produces a new
// pointer to the same allocation in the heap. When the last [Rc] pointer to a
// given allocation is destroyed, the value stored in that allocation (often
// referred to as "inner value") is also dropped.
//
// Shared references in Rust disallow mutation by default, and [Rc]
// is no exception: you cannot generally obtain a mutable reference to
// something inside an [Rc]. If you need mutability, put a [Cell]
// or [RefCell] inside the [Rc]; see [an example of mutability
// inside an `Rc`][mutability].
//
// [Rc] uses non-atomic reference counting. This means that overhead is very
// low, but an [Rc] cannot be sent between threads, and consequently [Rc]
// does not implement [Send]. As a result, the Rust compiler
// will check *at compile time* that you are not sending [Rc]s between
// threads. If you need multi-threaded, atomic reference counting, use
// [`sync.Arc`][arc].
//
// The [`downgrade`][downgrade] method can be used to create a non-owning
// [Weak] pointer. A [Weak] pointer can be [`upgrade`][upgrade]d
// to an [Rc], but this will return [None] if the value stored in the allocation has
// already been dropped. In other words, `Weak` pointers do not keep the value
// inside the allocation alive; however, they *do* keep the allocation
// (the backing store for the inner value) alive.
//
// A cycle between [Rc] pointers will never be deallocated. For this reason,
// [Weak] is used to break cycles. For example, a tree could have strong
// [Rc] pointers from parent nodes to children, and [Weak] pointers from
// children back to their parents.
//
// `Rc<T>` automatically dereferences to `T` (via the [Deref] trait),
// so you can call `T`s methods on a value of type [`Rc.T`][Rc]. To avoid name
// clashes with `T`s methods, the methods of [`Rc.T`][Rc] itself are associated
// functions, called using [fully qualified syntax]:
//
// ```kotlin
// val myRc = Rc.new(Unit)
// val myWeak = Rc.downgrade(myRc)
// ```
//
// `Rc<T>`s implementations of traits like `Clone` may also be called using
// fully qualified syntax. Some people prefer to use fully qualified syntax,
// while others prefer using method-call syntax.
//
// ```kotlin
// val rc = Rc.new(Unit)
// // Method-call syntax
// val rc2 = rc.clone()
// // Fully qualified syntax
// val rc3 = rc
// ```
//
// [`Weak.T`][Weak] does not auto-dereference to `T`, because the inner value may have
// already been dropped.
//
// # Cloning references
//
// Creating a new reference to the same allocation as an existing reference counted pointer
// is done using the `Clone` trait implemented for [`Rc.T`][Rc] and [`Weak.T`][Weak].
//
// ```kotlin
// val foo = mutableListOf(1.0, 2.0, 3.0)
// // The two syntaxes below are equivalent.
// val a = foo.toMutableList()
// val b = foo
// // a and b both point to the same memory location as foo.
// ```
//
// The `Rc.clone(from)` syntax is the most idiomatic because it conveys more explicitly
// the meaning of the code. In the example above, this syntax makes it easier to see that
// this code is creating a new reference rather than copying the whole content of foo.
//
// # Examples
//
// Consider a scenario where a set of `Gadget`s are owned by a given `Owner`.
// We want to have our `Gadget`s point to their `Owner`. We can't do this with
// unique ownership, because more than one gadget may belong to the same
// `Owner`. [Rc] allows us to share an `Owner` between multiple `Gadget`s,
// and have the `Owner` remain allocated as long as any `Gadget` points at it.
//
// ```kotlin
// open class Owner(public var name: String)
// open class Gadget(public var id: Int, public var owner: Owner)
// fun main() {
//     // Create a reference-counted `Owner`.
//     val gadgetOwner: Owner = Owner(name = "Gadget Man".toString())
//     // Create `Gadget`s belonging to `gadgetOwner`. Cloning the `Rc<Owner>`
//     // gives us a new pointer to the same `Owner` allocation, incrementing
//     // the reference count in the process.
//     val gadget1 = Gadget(id = 1, owner = gadgetOwner)
//     val gadget2 = Gadget(id = 2, owner = gadgetOwner)
//     // Dispose of our local variable `gadgetOwner`.
//     (gadgetOwner).let { }
//     // Despite dropping `gadgetOwner`, we're still able to print out the name
//     // of the `Owner` of the `Gadget`s. This is because we've only dropped a
//     // single `Rc<Owner>`, not the `Owner` it points to. As long as there are
//     // other `Rc<Owner>` pointing at the same `Owner` allocation, it will remain
//     // live. The field projection `gadget1.owner.name` works because
//     // `Rc<Owner>` automatically dereferences to `Owner`.
//     println("Gadget ${gadget1.id} owned by ${gadget1.owner.name}")
//     println("Gadget ${gadget2.id} owned by ${gadget2.owner.name}")
//     // At the end of the function, `gadget1` and `gadget2` are destroyed, and
//     // with them the last counted references to our `Owner`. Gadget Man now
//     // gets destroyed as well.
// }
// ```
//
// If our requirements change, and we also need to be able to traverse from
// `Owner` to `Gadget`, we will run into problems. An [Rc] pointer from `Owner`
// to `Gadget` introduces a cycle. This means that their
// reference counts can never reach 0, and the allocation will never be destroyed:
// a memory leak. In order to get around this, we can use [Weak]
// pointers.
//
// Rust actually makes it somewhat difficult to produce this loop in the first
// place. In order to end up with two values that point at each other, one of
// them needs to be mutable. This is difficult because [Rc] enforces
// memory safety by only giving out shared references to the value it wraps,
// and these don't allow direct mutation. We need to wrap the part of the
// value we wish to mutate in a [RefCell], which provides *interior
// mutability*: a method to achieve mutability through a shared reference.
// [RefCell] enforces Rust's borrowing rules at runtime.
//
// ```kotlin
// import std.cell.RefCell
// import std.rc.Weak
//
// open class Owner(public var name: String, public var gadgets: RefCell<List<Weak<Gadget>>>)
// open class Gadget(public var id: Int, public var owner: Owner)
// fun main() {
//     // Create a reference-counted `Owner`. Note that we've put the `Owner`s
//     // vector of `Gadget`s inside a `RefCell` so that we can mutate it through
//     // a shared reference.
//     val gadgetOwner: Owner = Owner(name = "Gadget Man".toString(), gadgets = RefCell.new(mutableListOf()))
//     // Create `Gadget`s belonging to `gadgetOwner`, as before.
//     val gadget1 = Gadget(id = 1, owner = gadgetOwner)
//     val gadget2 = Gadget(id = 2, owner = gadgetOwner)
//     // Add the `Gadget`s to their `Owner`.
//     run {
//         gadgetOwner.gadgets.borrowMut().use { gadgets ->
//             gadgets.push(Rc.downgrade(gadget1))
//             gadgets.push(Rc.downgrade(gadget2))
//         }
//         // `RefCell` dynamic borrow ends here.
//     }
//     // Iterate over our `Gadget`s, printing their details out.
//     for (gadgetWeak in gadgetOwner.gadgets.borrow().iter()) {
//         // `gadgetWeak` is a `Weak<Gadget>`. Since `Weak` pointers can't
//         // guarantee the allocation still exists, we need to call
//         // `upgrade`, which returns an `Option<Rc<Gadget>>`.
//         //
//         // In this case we know the allocation still exists, so we simply
//         // `unwrap` the `Option`. In a more complicated program, you might
//         // need graceful error handling for a `None` result.
//         val gadget = gadgetWeak.upgrade().unwrap()
//         println("Gadget ${gadget.id} owned by ${gadget.owner.name}")
//     }
//     // At the end of the function, `gadgetOwner`, `gadget1`, and `gadget2`
//     // are destroyed. There are now no strong (`Rc`) pointers to the
//     // gadgets, so they are destroyed. This zeroes the reference count on
//     // Gadget Man, so he gets destroyed as well.
// }
// ```
//
// [clone]: Clone.clone
// [downgrade]: Rc.downgrade
// [upgrade]: Weak.upgrade
// [fully qualified syntax]: https://doc.rust-lang.org/book/ch19-03-advanced-traits.html#fully-qualified-syntax-for-disambiguation-calling-methods-with-the-same-name

// This is repr(C) to future-proof against possible field-reordering, which
// would interfere with otherwise safe [into|from]_raw() of transmutable
// inner types.
// repr(align(2)) (forcing alignment to at least 2) is required because Int
// has 1-byte alignment on AVR.
internal const val RC_HEADER_BYTES: Int = 16
private val RC_DANGLING_ADDR: Long = Usize.MAX.toLong()
private val RC_HEADER_LAYOUT: Layout = Layout.fromSizeAlignUnchecked(RC_HEADER_BYTES.toUsize(), RC_HEADER_BYTES.toUsize())

private fun rcOrderingFromCmpInt(cmp: Int): Ordering =
    when {
        cmp < 0 -> Ordering.Less
        cmp > 0 -> Ordering.Greater
        else -> Ordering.Equal
    }

private fun <A : Allocator> kmCloneAlloc(alloc: A): A =
    when (alloc) {
        is Global -> {
            @Suppress("UNCHECKED_CAST")
            (alloc.clone() as A)
        }
        is Clone<*> -> {
            @Suppress("UNCHECKED_CAST")
            (alloc as Clone<A>).clone()
        }
        else -> alloc
    }

private fun <T, U> hasMatchingConcreteLayout(a: TypeLayout<T>, b: TypeLayout<U>): Boolean =
    a !is UnresolvedTypeLayout &&
        b !is UnresolvedTypeLayout &&
        sizeOf(typeLayoutT = a) == sizeOf(typeLayoutT = b) &&
        alignOf(typeLayoutT = a) == alignOf(typeLayoutT = b)

private fun <T> safeValueLayout(typeLayout: TypeLayout<T>): Layout =
    if (typeLayout !is UnresolvedTypeLayout) {
        Layout.new(typeLayoutT = typeLayout)
    } else {
        Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
    }

internal class RcSlotEntry<T>(
    val baseAddr: Long,
    val allocLayout: Layout,
    val dataOffset: Usize,
    val inner: RcInner<T>,
    var typeLayout: TypeLayout<T>,
    var sliceLen: Usize? = null,
) {
    fun syncCountsToNative() {
        if (baseAddr != 0L && baseAddr != RC_DANGLING_ADDR) {
            kmStoreU64(baseAddr, inner.strong().toULong())
            kmStoreU64(baseAddr + 8L, inner.weak().toULong())
        }
    }

    fun dataAddr(): Long = baseAddr + dataOffset.toLong()
}

internal object RcInnerSlotTable {
    private val lockAddr: Long = kmAlloc(4L, 4L).also { kmStoreU32(it, 0u) }
    private val slots: MutableMap<Long, RcSlotEntry<*>> = linkedMapOf()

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

    fun <T> put(entry: RcSlotEntry<T>) {
        withLock {
            slots[entry.baseAddr] = entry
            entry.syncCountsToNative()
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getUnlocked(baseAddr: Long): RcSlotEntry<T>? = slots[baseAddr] as RcSlotEntry<T>?

    fun removeUnlocked(baseAddr: Long): RcSlotEntry<*>? = slots.remove(baseAddr)

    fun <T> get(baseAddr: Long): RcSlotEntry<T>? = withLock { getUnlocked(baseAddr) }

    fun resolveBaseAddr(ptr: ConstPtr): Long =
        withLock {
            val addr = ptr.rawAddress
            if (slots.containsKey(addr)) {
                return@withLock addr
            }
            val directCandidate = addr - RC_HEADER_BYTES.toLong()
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

internal enum class RcHandleKind {
    STRONG,
    WEAK,
    UNIQUE,
    UNIQUE_UNINIT,
}

internal class RcHandleState<A : Allocator>(
    var baseAddr: Long,
    var alloc: A?,
    val kind: RcHandleKind,
    var armed: Boolean = true,
    var fallbackLayout: Layout? = null,
) {
    fun release() {
        if (!armed) return
        armed = false
        val currentAlloc = alloc ?: return
        when (kind) {
            RcHandleKind.STRONG -> releaseStrongRef(baseAddr, currentAlloc)
            RcHandleKind.WEAK -> releaseWeakRef(baseAddr, currentAlloc)
            RcHandleKind.UNIQUE -> releaseUniqueRef(baseAddr, currentAlloc)
            RcHandleKind.UNIQUE_UNINIT -> releaseUniqueUninitRef(baseAddr, currentAlloc, fallbackLayout)
        }
    }
}

private fun <T> dropValueIfNeeded(value: T) {
    if (value is Drop) {
        value.drop()
    }
}

internal fun <A : Allocator> releaseWeakRef(baseAddr: Long, alloc: A) {
    if (baseAddr == 0L || baseAddr == RC_DANGLING_ADDR) return
    val deallocTarget =
        RcInnerSlotTable.withLock {
            val entry = RcInnerSlotTable.getUnlocked<Any?>(baseAddr) ?: return@withLock null
            entry.inner.decWeak()
            entry.syncCountsToNative()
            if (entry.inner.weak() == Usize.ZERO) {
                RcInnerSlotTable.removeUnlocked(baseAddr)
                Pair(entry.baseAddr, entry.allocLayout)
            } else {
                null
            }
        }
    if (deallocTarget != null && deallocTarget.first != 0L && deallocTarget.second.size() > Usize.ZERO) {
        alloc.deallocate(NonNull.newUnchecked(MutPtr(deallocTarget.first)), deallocTarget.second)
    }
}

internal fun <A : Allocator> releaseStrongRef(baseAddr: Long, alloc: A) {
    if (baseAddr == 0L || baseAddr == RC_DANGLING_ADDR) return
    var shouldDrop = false
    var valueToDrop: Any? = null
    RcInnerSlotTable.withLock {
        val entry = RcInnerSlotTable.getUnlocked<Any?>(baseAddr) ?: return@withLock
        entry.inner.decStrong()
        entry.syncCountsToNative()
        if (entry.inner.strong() == Usize.ZERO) {
            shouldDrop = true
            valueToDrop = entry.inner.value
        }
    }
    if (shouldDrop) {
        try {
            dropValueIfNeeded(valueToDrop)
        } finally {
            releaseWeakRef(baseAddr, alloc)
        }
    }
}

internal fun <A : Allocator> releaseUniqueRef(baseAddr: Long, alloc: A) {
    if (baseAddr == 0L || baseAddr == RC_DANGLING_ADDR) return
    val valueToDrop =
        RcInnerSlotTable.withLock {
            val entry = RcInnerSlotTable.getUnlocked<Any?>(baseAddr) ?: return@withLock null
            entry.inner.value
        }
    try {
        dropValueIfNeeded(valueToDrop)
    } finally {
        releaseWeakRef(baseAddr, alloc)
    }
}

internal fun <A : Allocator> releaseUniqueUninitRef(baseAddr: Long, alloc: A, fallbackLayout: Layout?) {
    if (baseAddr == 0L || baseAddr == RC_DANGLING_ADDR) return
    val removed =
        RcInnerSlotTable.withLock {
            RcInnerSlotTable.removeUnlocked(baseAddr)
        }
    val layout = removed?.allocLayout ?: fallbackLayout
    if (layout != null && layout.size() > Usize.ZERO) {
        alloc.deallocate(NonNull.newUnchecked(MutPtr(baseAddr)), layout)
    }
}

internal fun <T, A : Allocator> allocateRcInnerEntry(
    strong: Usize,
    weak: Usize,
    value: T,
    alloc: A,
    valueLayout: Layout = Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE),
    typeLayout: TypeLayout<T> = UnresolvedTypeLayout(),
    sliceLen: Usize? = null,
): Result<Pair<NonNull, A>, AllocError> {
    val (allocLayout, dataOffset) = rcInnerLayoutAndOffsetForValueLayout(valueLayout)
    val nonNull =
        when (val tryResult = alloc.allocate(allocLayout)) {
            is Result.Ok -> tryResult.value
            is Result.Err -> return Result.Err(tryResult.value)
        }
    val baseAddr = nonNull.rawAddress
    if (typeLayout !is UnresolvedTypeLayout && valueLayout.size() > Usize.ZERO) {
        typeLayout.writeNative(baseAddr + dataOffset.toLong(), value)
    }
    val inner = RcInner(strong = Cell.new(strong), weak = Cell.new(weak), value = value)
    RcInnerSlotTable.put(
        RcSlotEntry(
            baseAddr = baseAddr,
            allocLayout = allocLayout,
            dataOffset = dataOffset,
            inner = inner,
            typeLayout = typeLayout,
            sliceLen = sliceLen,
        ),
    )
    return Result.Ok(Pair(nonNull, alloc))
}

public open class RcInner<T> internal constructor(
    strongCtorArg: Cell<Usize>,
    weakCtorArg: Cell<Usize>,
    public var value: T,
) : RcInnerPtr {
    public var strong: Cell<Usize> = strongCtorArg
        internal set

    public var weak: Cell<Usize> = weakCtorArg
        internal set

    public override fun weakRef(): Cell<Usize> = this.weak

    public override fun strongRef(): Cell<Usize> = this.strong

    public companion object {
        public operator fun <T> invoke(
            strong: Cell<Usize>,
            weak: Cell<Usize>,
            value: T,
        ): RcInner<T> =
            RcInner<T>(
                strongCtorArg = strong,
                weakCtorArg = weak,
                value = value,
            )
    }
}

public fun rcInnerLayoutAndOffsetForValueLayout(layout: Layout): Pair<Layout, Usize> {
    val (combined, offset) = RC_HEADER_LAYOUT.extend(layout).unwrapOrElse({ error("capacity overflow") })
    return Pair(combined.padToAlign(), offset)
}

/**
 * Calculate layout for `RcInner<T>` using the inner value's layout
 */
public fun rcInnerLayoutForValueLayout(layout: Layout): Layout = rcInnerLayoutAndOffsetForValueLayout(layout).first

// Note: When stabilizing this parameter, the `AllocatorNightly`
// bound on the `From<Holder>` impl *must* be weaked to `Allocator`,
// as `Holder` is fundamental!

/**
 * A single-threaded reference-counting pointer. `Rc` stands for Reference
 * Counted'.
 *
 * See the [module-level documentation](./index.html) for more details.
 *
 * The inherent methods of `Rc` are all associated functions, which means
 * that you have to call them as e.g., [`Rc.getMut`][getMut] instead of
 * `value.getMut()`. This avoids conflicts with methods of the inner type `T`.
 *
 * [getMut]: Rc.getMut
 */
public open class Rc<T, A : Allocator> internal constructor(
    ptrCtorArg: NonNull,
    public var phantom: Unit,
    public var alloc: A,
) : Deref<T>,
    PinSafePointer,
    DerefPure,
    UseCloned<Rc<T, A>>,
    Share<Rc<T, A>>,
    RcEqIdent<T, A>,
    Borrow<T>,
    AsRef<T>,
    Drop,
    KmForgettableResource {
    public var ptr: NonNull = ptrCtorArg
        internal set

    internal val handleState: RcHandleState<A> =
        RcHandleState(
            baseAddr = ptrCtorArg.rawAddress,
            alloc = alloc,
            kind = RcHandleKind.STRONG,
            armed = ptrCtorArg.rawAddress != 0L && ptrCtorArg.rawAddress != RC_DANGLING_ADDR,
        )

    private val cleaner: KmResourceCleaner =
        handleState.let { state ->
            kmRegisterResourceCleaner(this) { state.release() }
        }

    public override fun close() {
        this.drop()
    }

    public override fun disarmCleaner() {
        this.handleState.armed = false
        this.cleaner.disarm()
    }

    // Note that this negative impl isn't strictly necessary for correctness,
    // as `Rc` transitively contains a `Cell`, which is itself `!Sync`.
    // However, given how important `Rc`s `!Sync`-ness is,
    // having an explicit negative impl is nice for documentation purposes
    // and results in nicer error messages.

    public open fun inner(): RcInner<T> {
        // SAFETY: While this Rc is alive we're guaranteed
        // that the inner pointer is valid.
        val entry = RcInnerSlotTable.get<T>(this.ptr.rawAddress)
        if (entry != null) {
            return entry.inner
        }
        return this.ptr.asRef(NativeHandleTypeLayout("RcInner"))
    }

    // Non-inlined part of `drop`.
    public open fun dropSlow() {
        // Reconstruct the "strong weak" pointer and drop it when this
        // variable goes out of scope. This ensures that the memory is
        // deallocated even if the destructor of `T` panics.
        // Destroy the contained object.
        // We cannot use `getMutUnchecked` here, because `self.alloc` is borrowed.
        // SAFETY: `self.ptr` is *not* borrowed.
        val entry = RcInnerSlotTable.get<T>(this.ptr.rawAddress)
        try {
            if (entry != null) {
                dropValueIfNeeded(entry.inner.value)
            } else {
                dropInPlace<T>(this.ptr.asPtr())
            }
        } finally {
            releaseWeakRef(this.ptr.rawAddress, this.alloc)
        }
    }

    public override fun deref(): T {
        val entry = RcInnerSlotTable.get<T>(this.ptr.rawAddress)
        if (entry != null) {
            if (entry.typeLayout !is UnresolvedTypeLayout && entry.allocLayout.size() > RC_HEADER_BYTES.toUsize()) {
                return entry.typeLayout.readNative(entry.dataAddr())
            }
            return entry.inner.value
        }
        return this.ptr.asRef<RcInner<T>>(NativeHandleTypeLayout("RcInner")).value
    }

    // The API of this pointer type enforces that if the `T` is pinned, then *all*
    // clones of this `Rc<T>` are wrapped as `Pin<Rc<T>>`. Since an `Rc<T>` could
    // be used to obtain an `Rc<T>` that is not wrapped in `Pin` (and later used
    // with `Rc.getMut`), this means that this type treats `Rc<T>` as evidence
    // that the `T` is not pinned. The implementations of various traits are written
    // accordingly. Since this type is not fundamental, downstream crates cannot
    // provide malicious implementations of any of the traits relevant for `Pin`.

    /**
     * Drops the `Rc`.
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
        if (!this.handleState.armed) return
        this.disarmCleaner()
        releaseStrongRef(this.ptr.rawAddress, this.alloc)
    }

    /**
     * Makes a clone of the `Rc` pointer.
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
    public override fun clone(): Rc<T, A> {
        // ignore-tidy-undocumented-unchecked
        return run {
            RcInnerSlotTable.withLock {
                val entry = RcInnerSlotTable.getUnlocked<T>(this.ptr.rawAddress)
                if (entry != null) {
                    entry.inner.incStrong()
                    entry.syncCountsToNative()
                } else {
                    this.inner().incStrong()
                }
            }
            Rc.fromInnerIn(this.ptr, kmCloneAlloc(this.alloc))
        }
    }

    public override fun eq(other: Rc<T, A>): Boolean = this.deref() == other.deref()

    public override fun ne(other: Rc<T, A>): Boolean = this.deref() != other.deref()

    /**
     * Equality for two `Rc`s.
     *
     * Two `Rc`s are equal if their inner values are equal, even if they are
     * stored in different allocation.
     *
     * If `T` also implements `Eq` (implying reflexivity of equality),
     * two `Rc`s that point to the same allocation are
     * always equal.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * check(five == 5)
     * ```
     */
    public open fun eqPartialEq(other: Rc<T, A>): Boolean = this.eq(other)

    /**
     * Inequality for two `Rc`s.
     *
     * Two `Rc`s are not equal if their inner values are not equal.
     *
     * If `T` also implements `Eq` (implying reflexivity of equality),
     * two `Rc`s that point to the same allocation are
     * always equal.
     *
     * # Examples
     *
     * ```kotlin
     * val five = 5
     * check(five != 6)
     * ```
     */
    public open fun nePartialEq(other: Rc<T, A>): Boolean = this.ne(other)

    /**
     * Partial comparison for two `Rc`s.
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
    public open fun partialCmp(other: Rc<T, A>): Ordering? =
        kmPartialCompareValues(this.deref(), other.deref())?.let(::rcOrderingFromCmpInt)

    /**
     * Less-than comparison for two `Rc`s.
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
    public open fun lt(other: Rc<T, A>): Boolean = this.partialCmp(other) == Ordering.Less

    /**
     * Less than or equal to' comparison for two `Rc`s.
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
    public open fun le(other: Rc<T, A>): Boolean =
        when (this.partialCmp(other)) {
            Ordering.Less, Ordering.Equal -> true
            else -> false
        }

    /**
     * Greater-than comparison for two `Rc`s.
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
    public open fun gt(other: Rc<T, A>): Boolean = this.partialCmp(other) == Ordering.Greater

    /**
     * Greater than or equal to' comparison for two `Rc`s.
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
    public open fun ge(other: Rc<T, A>): Boolean =
        when (this.partialCmp(other)) {
            Ordering.Greater, Ordering.Equal -> true
            else -> false
        }

    /**
     * Comparison for two `Rc`s.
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
    public open fun cmp(other: Rc<T, A>): Ordering =
        rcOrderingFromCmpInt(kmCompareValues(this.deref(), other.deref()))

    public override fun equals(other: Any?): Boolean =
        other is Rc<*, *> && this.deref() == other.deref()

    public override fun hashCode(): Int = this.deref()?.hashCode() ?: 0

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.deref().toString())
            Result.Ok(Unit)
        }

    public open fun fmtDebug(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.deref().toString())
            Result.Ok(Unit)
        }

    public open fun fmtPointer(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(Rc.asPtr(this).toString())
            Result.Ok(Unit)
        }

    public override fun borrow(): T = this.deref()

    public override fun asRef(): T = this.deref()

    public companion object {
        public operator fun <T, A : Allocator> invoke(
            ptr: NonNull,
            phantom: Unit,
            alloc: A,
        ): Rc<T, A> =
            Rc<T, A>(
                ptrCtorArg = ptr,
                phantom = phantom,
                alloc = alloc,
            )

        public fun <T, A : Allocator> intoInnerWithAllocator(thisRef: Rc<T, A>): Pair<NonNull, A> {
            val ptr = thisRef.ptr
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            return Pair(ptr, alloc)
        }

        public fun <T, A : Allocator> fromInnerIn(ptr: NonNull, alloc: A): Rc<T, A> = Rc(ptr = ptr, phantom = Unit, alloc = alloc)

        public fun <T, A : Allocator> fromPtrIn(ptr: MutPtr, alloc: A): Rc<T, A> {
            // SAFETY: Upheld by caller.
            return Rc.fromInnerIn(NonNull.newUnchecked(ptr), alloc)
        }

        /**
         * Constructs a new `Rc` in the provided allocator.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val five = Rc.newIn(5, System)
         * }
         * ```
         */
        public fun <T, A : Allocator> newIn(value: T, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Rc<T, A> {
            // NOTE: Prefer match over unwrapOrElse since closure sometimes not inlineable.
            // That would make code size bigger.
            return when (val matchVal = Rc.tryNewIn(value, alloc, typeLayoutT)) {
                is Result.Ok -> matchVal.value
                is Result.Err -> {
                    val layout =
                        if (typeLayoutT !is UnresolvedTypeLayout) {
                            rcInnerLayoutForValueLayout(Layout.fromSizeAlignUnchecked(typeLayoutT.sizeBytes.toUsize(), typeLayoutT.alignBytes.toUsize()))
                        } else {
                            RC_HEADER_LAYOUT
                        }
                    handleAllocError(layout)
                }
            }
        }

        /**
         * Constructs a new `Rc` with uninitialized contents in the provided allocator.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(getMutUnchecked)
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     var five = Rc.newUninitIn(System)
         *     val five1 = run {
         *         // Deferred initialization:
         *         Rc.getMutUnchecked(five).asMutPtr().write(5)
         *         five.assumeInit()
         *     }
         *     check(five1 == 5)
         * }
         * ```
         */
        public fun <T, A : Allocator> newUninitIn(alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Rc<MaybeUninit<T>, A> {
            // ignore-tidy-undocumented-unchecked
            val ptr = Rc.allocateForLayout(safeValueLayout(typeLayoutT), { layout -> alloc.allocate(layout) }, { mem -> mem.cast() })
            val resolvedLayout = if (typeLayoutT is UnresolvedTypeLayout<*>) NativeHandleTypeLayout("T") else typeLayoutT
            RcInnerSlotTable.withLock {
                RcInnerSlotTable.getUnlocked<MaybeUninit<T>>(ptr.rawAddress)?.inner?.value = MaybeUninit.uninit(resolvedLayout)
            }
            return Rc.fromPtrIn(ptr, alloc)
        }

        /**
         * Constructs a new `Rc` with uninitialized contents, with the memory
         * being filled with `0` bytes, in the provided allocator.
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
         *     val zero = Rc.newZeroedIn(System)
         *     val zero1 = zero.assumeInit()
         *     check(zero1 == 0)
         * }
         * ```
         *
         * [zeroed]: mem.MaybeUninit.zeroed
         */
        public fun <T, A : Allocator> newZeroedIn(alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Rc<MaybeUninit<T>, A> {
            // ignore-tidy-undocumented-unchecked
            val ptr = Rc.allocateForLayout(safeValueLayout(typeLayoutT), { layout -> alloc.allocateZeroed(layout) }, { mem -> mem.cast() })
            val resolvedLayout = if (typeLayoutT is UnresolvedTypeLayout<*>) NativeHandleTypeLayout("T") else typeLayoutT
            RcInnerSlotTable.withLock {
                RcInnerSlotTable.getUnlocked<MaybeUninit<T>>(ptr.rawAddress)?.inner?.value = MaybeUninit.zeroed(resolvedLayout)
            }
            return Rc.fromPtrIn(ptr, alloc)
        }

        /**
         * Constructs a new `Rc<T, A>` in the given allocator while giving you a `Weak<T, A>` to the allocation,
         * to allow you to construct a `T` which holds a weak pointer to itself.
         *
         * Generally, a structure circularly referencing itself, either directly or
         * indirectly, should not hold a strong reference to itself to prevent a memory leak.
         * Using this function, you get access to the weak pointer during the
         * initialization of `T`, before the `Rc<T, A>` is created, such that you can
         * clone and store it inside the `T`.
         *
         * `newCyclicIn` first allocates the managed allocation for the `Rc<T, A>`,
         * then calls your closure, giving it a `Weak<T, A>` to this allocation,
         * and only afterwards completes the construction of the `Rc<T, A>` by placing
         * the `T` returned from your closure into the allocation.
         *
         * Since the new `Rc<T, A>` is not fully-constructed until `Rc<T, A>.newCyclicIn`
         * returns, calling [upgrade] on the weak reference inside your closure will
         * fail and result in a `None` value.
         *
         * # Panics
         *
         * If `dataFn` panics, the panic is propagated to the caller, and the
         * temporary [Weak.T.A] is dropped normally.
         *
         * # Examples
         *
         * See [newCyclic].
         *
         * [newCyclic]: Rc.newCyclic
         * [upgrade]: Weak.upgrade
         */
        public fun <T, A : Allocator> newCyclicIn(dataFn: (Weak<T, A>) -> T, alloc: A): Rc<T, A> {
            // Construct the inner in the "uninitialized" state with a single
            // weak reference.
            val (uninitPtr, alloc1) =
                when (
                    val res =
                        allocateRcInnerEntry(
                            strong = Usize.ZERO,
                            weak = Usize.ONE,
                            value = MaybeUninit.uninit<T>(NativeHandleTypeLayout("T")),
                            alloc = alloc,
                        )
                ) {
                    is Result.Ok -> res.value
                    is Result.Err -> handleAllocError(RC_HEADER_LAYOUT)
                }
            val initPtr: NonNull = uninitPtr.cast()
            val weak = Weak<T, A>(ptr = initPtr, alloc = alloc1)
            val data =
                try {
                    dataFn(weak)
                } catch (t: Throwable) {
                    weak.drop()
                    throw t
                }
            // ignore-tidy-undocumented-unchecked
            return run {
                RcInnerSlotTable.withLock {
                    @Suppress("UNCHECKED_CAST")
                    val entry = RcInnerSlotTable.getUnlocked<Any?>(initPtr.rawAddress) as RcSlotEntry<T>?
                    if (entry != null) {
                        entry.inner.value = data
                        val prevValue = entry.inner.strong.get()
                        check(prevValue == Usize.ZERO)
                        entry.inner.strong.set(Usize.ONE)
                        entry.syncCountsToNative()
                    }
                }
                // Strong references should collectively own a shared weak reference,
                // so don't run the destructor for our old weak reference.
                // Calling intoRawWithAllocator has the double effect of giving us back the allocator,
                // and forgetting the weak reference.
                val alloc2 = weak.intoRawWithAllocator().second
                Rc.fromInnerIn(initPtr, alloc2)
            }
        }

        /**
         * Constructs a new `Rc<T>` in the provided allocator, returning an error if the allocation
         * fails
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val five = Rc.tryNewIn(5, System)
         * }
         * ```
         */
        public fun <T, A : Allocator> tryNewIn(value: T, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Rc<T, A>, AllocError> {
            // There is an implicit weak pointer owned by all the strong
            // pointers, which ensures that the weak destructor never frees
            // the allocation while the strong destructor is running, even
            // if the weak pointer is stored inside the strong one.
            val valueLayout =
                if (typeLayoutT !is UnresolvedTypeLayout) {
                    Layout.fromSizeAlignUnchecked(typeLayoutT.sizeBytes.toUsize(), typeLayoutT.alignBytes.toUsize())
                } else {
                    Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
                }
            val (ptr, alloc1) =
                when (val tryResult = allocateRcInnerEntry(strong = Usize.ONE, weak = Usize.ONE, value = value, alloc = alloc, valueLayout = valueLayout, typeLayout = typeLayoutT)) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            // SAFETY: Pointer is valid.
            return Result.Ok(Rc.fromInnerIn(ptr, alloc1))
        }

        /**
         * Constructs a new `Rc` with uninitialized contents, in the provided allocator, returning an
         * error if the allocation fails
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * @feature(getMutUnchecked)
         * public fun doctestEntry(): Result<Unit> {
         *     var five = Rc.tryNewUninitIn(System).getOrElse { return Result.failure(it) }
         *     val five1 = run {
         *         // Deferred initialization:
         *         Rc.getMutUnchecked(five).asMutPtr().write(5)
         *         five.assumeInit()
         *     }
         *     check(five1 == 5)
         *     return Result.success(Unit)
         * }
         * ```
         */
        public fun <T, A : Allocator> tryNewUninitIn(alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Rc<MaybeUninit<T>, A>, AllocError> {
            // ignore-tidy-undocumented-unchecked
            val ptr =
                when (val tryResult = Rc.tryAllocateForLayout<MaybeUninit<T>>(safeValueLayout(typeLayoutT), { layout -> alloc.allocate(layout) }, { mem -> mem.cast() })) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            val resolvedLayout = if (typeLayoutT is UnresolvedTypeLayout<*>) NativeHandleTypeLayout("T") else typeLayoutT
            RcInnerSlotTable.withLock {
                RcInnerSlotTable.getUnlocked<MaybeUninit<T>>(ptr.rawAddress)?.inner?.value = MaybeUninit.uninit(resolvedLayout)
            }
            return Result.Ok(Rc.fromPtrIn(ptr, alloc))
        }

        /**
         * Constructs a new `Rc` with uninitialized contents, with the memory
         * being filled with `0` bytes, in the provided allocator, returning an error if the allocation
         * fails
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
         * public fun doctestEntry(): Result<Unit> {
         *     val zero = Rc.tryNewZeroedIn(System).getOrElse { return Result.failure(it) }
         *     val zero1 = zero.assumeInit()
         *     check(zero1 == 0)
         *     return Result.success(Unit)
         * }
         * ```
         *
         * [zeroed]: mem.MaybeUninit.zeroed
         */
        public fun <T, A : Allocator> tryNewZeroedIn(alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Rc<MaybeUninit<T>, A>, AllocError> {
            // ignore-tidy-undocumented-unchecked
            val ptr =
                when (val tryResult = Rc.tryAllocateForLayout<MaybeUninit<T>>(safeValueLayout(typeLayoutT), { layout -> alloc.allocateZeroed(layout) }, { mem -> mem.cast() })) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            val resolvedLayout = if (typeLayoutT is UnresolvedTypeLayout<*>) NativeHandleTypeLayout("T") else typeLayoutT
            RcInnerSlotTable.withLock {
                RcInnerSlotTable.getUnlocked<MaybeUninit<T>>(ptr.rawAddress)?.inner?.value = MaybeUninit.zeroed(resolvedLayout)
            }
            return Result.Ok(Rc.fromPtrIn(ptr, alloc))
        }

        /**
         * Constructs a new `Pin<Rc<T>>` in the provided allocator. If `T` does not implement `Unpin`, then
         * `value` will be pinned in memory and unable to be moved.
         */
        public fun <T, A : StaticAllocator> pinIn(value: T, alloc: A): Pin<Rc<T, A>> {
            // SAFETY: We own and create the pinned pointer.
            return Pin.newUnchecked(Rc.newIn(value, alloc))
        }

        /**
         * Returns the inner value, if the `Rc` has exactly one strong reference.
         *
         * Otherwise, an [Err] is returned with the same `Rc` that was
         * passed in.
         *
         * This will succeed even if there are outstanding weak references.
         *
         * # Examples
         *
         * ```kotlin
         * val x = 3
         * check(Rc.tryUnwrap(x) == Result.success(3))
         * val x1 = 4
         * val y = x1
         * check(Rc.tryUnwrap(x1).unwrapErr() == 4)
         * ```
         */
        public fun <T, A : Allocator> tryUnwrap(thisRef: Rc<T, A>): Result<T, Rc<T, A>> =
            if (Rc.strongCount(thisRef) == Usize.ONE) {
                val value: T = thisRef.deref()
                val baseAddr = thisRef.ptr.rawAddress
                val alloc = thisRef.alloc
                thisRef.disarmCleaner()
                RcInnerSlotTable.withLock {
                    val entry = RcInnerSlotTable.getUnlocked<T>(baseAddr)
                    if (entry != null) {
                        entry.inner.decStrong()
                        entry.syncCountsToNative()
                    }
                }
                releaseWeakRef(baseAddr, alloc)
                Result.Ok(value)
            } else {
                Result.Err(thisRef)
            }

        /**
         * Returns the inner value, if the `Rc` has exactly one strong reference.
         *
         * Otherwise, [None] is returned and the `Rc` is dropped.
         *
         * This will succeed even if there are outstanding weak references.
         *
         * If `Rc.intoInner` is called on every clone of this `Rc`,
         * it is guaranteed that exactly one of the calls returns the inner value.
         * This means in particular that the inner value is not dropped.
         *
         * [Rc.tryUnwrap] is conceptually similar to `Rc.intoInner`.
         * And while they are meant for different use-cases, `Rc.intoInner(this)`
         * is in fact equivalent to <code>[Rc.tryUnwrap]\(this).[ok][Result.ok]()</code>.
         * (Note that the same kind of equivalence does **not** hold true for
         * [`Arc`](sync.Arc), due to race conditions that do not apply to `Rc`!)
         *
         * # Examples
         *
         * ```kotlin
         * val x = 3
         * check(Rc.intoInner(x) == 3)
         * val x1 = 4
         * val y = x1
         * check(Rc.intoInner(y) == null)
         * check(Rc.intoInner(x1) == 4)
         * ```
         */
        public fun <T, A : Allocator> intoInner(thisRef: Rc<T, A>): T? =
            when (val res = Rc.tryUnwrap(thisRef)) {
                is Result.Ok -> res.value
                is Result.Err -> {
                    res.value.drop()
                    null
                }
            }

        /**
         * Maps the value in an `Rc`, reusing the allocation if possible.
         *
         * `f` is called on a reference to the value in the `Rc`, and the result is returned, also in
         * an `Rc`.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `Rc.map(r, f)` instead of `r.map(f)`. This
         * is so that there is no conflict with a method on the inner type.
         *
         * # Examples
         *
         * ```kotlin
         * val r = 7
         * val new = Rc.map(r, { i -> i + 7 })
         * check(new == 14)
         * ```
         */
        public fun <T, A : Allocator, U> map(thisRef: Rc<T, A>, f: (T) -> U, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(), typeLayoutU: TypeLayout<U> = UnresolvedTypeLayout()): Rc<U, A> =
            if (hasMatchingConcreteLayout(typeLayoutT, typeLayoutU) && Rc.isUnique(thisRef)) {
                // ignore-tidy-undocumented-unchecked
                run {
                    val value = thisRef.deref()
                    val mapped = f(value)
                    val (ptr, alloc) = Rc.intoInnerWithAllocator(thisRef)
                    RcInnerSlotTable.withLock {
                        @Suppress("UNCHECKED_CAST")
                        val slot = RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress) as RcSlotEntry<U>?
                        if (slot != null) {
                            slot.inner.value = mapped
                            slot.typeLayout = typeLayoutU
                            if (typeLayoutU !is UnresolvedTypeLayout && slot.allocLayout.size() > slot.dataOffset) {
                                typeLayoutU.writeNative(slot.dataAddr(), mapped)
                            }
                        }
                    }
                    Rc.fromInnerIn(ptr, alloc)
                }
            } else {
                val output = f(thisRef.deref())
                val (ptr1, alloc1) = Rc.intoRawWithAllocator(thisRef)
                // ignore-tidy-undocumented-unchecked
                Rc.decrementStrongCountIn(ptr1, alloc1)
                Rc.newIn(output, alloc1, typeLayoutU)
            }

        /**
         * Attempts to map the value in an `Rc`, reusing the allocation if possible.
         *
         * `f` is called on a reference to the value in the `Rc`, and if the operation succeeds, the
         * result is returned, also in an `Rc`.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `Rc.tryMap(r, f)` instead of `r.tryMap(f)`. This
         * is so that there is no conflict with a method on the inner type.
         *
         * # Examples
         *
         * ```kotlin
         * @feature(smartPointerTryMap)
         * public fun doctestEntry() {
         *     val b = 7
         *     val new = Rc.tryMap(b, { i -> UInt.tryFrom(i) }).unwrap()
         *     check(new == 7)
         * }
         * ```
         */
        @Suppress("UNCHECKED_CAST")
        public fun <Output, Residual, T, A : Allocator> tryMap(
            thisRef: Rc<T, A>,
            f: (T) -> Result<Output, Residual>,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
            typeLayoutOutput: TypeLayout<Output> = UnresolvedTypeLayout(),
        ): Result<Rc<Output, A>, Residual> {
            val mapped: Output =
                when (val tryResult = f(thisRef.deref())) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> {
                        thisRef.drop()
                        return Result.Err(tryResult.value)
                    }
                }
            return if (hasMatchingConcreteLayout(typeLayoutT, typeLayoutOutput) && Rc.isUnique(thisRef)) {
                val (ptr, alloc) = Rc.intoInnerWithAllocator(thisRef)
                RcInnerSlotTable.withLock {
                    val slot = RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress) as RcSlotEntry<Output>?
                    if (slot != null) {
                        slot.inner.value = mapped
                        slot.typeLayout = typeLayoutOutput
                        if (typeLayoutOutput !is UnresolvedTypeLayout && slot.allocLayout.size() > slot.dataOffset) {
                            typeLayoutOutput.writeNative(slot.dataAddr(), mapped)
                        }
                    }
                }
                Result.Ok(Rc.fromInnerIn(ptr, alloc))
            } else {
                val (ptr1, alloc1) = Rc.intoRawWithAllocator(thisRef)
                Rc.decrementStrongCountIn(ptr1, alloc1)
                Result.Ok(Rc.newIn(mapped, alloc1, typeLayoutOutput))
            }
        }

        // @unstable(feature = "allocatorExt", issue = "163177", impliedBy = "allocatorApi")

        /**
         * Constructs a new `Rc<T>` with a clone of `value` in the provided allocator.
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(cloneFromRef)
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val hello: String = Rc.cloneFromRefIn("hello", System)
         * }
         * ```
         */
        public fun <T, A : Allocator> cloneFromRefIn(value: T, alloc: A): Rc<T, A> {
            // `inProgress` drops the allocation if we panic before finishing initializing it.
            val inProgress: UniqueRcUninit<T, A> = UniqueRcUninit.new(value, alloc)
            // Initialize with clone of value.
            // ignore-tidy-undocumented-unchecked
            return run {
                // Clone. If the clone panics, `inProgress` will be dropped and clean up.
                if (value is CloneToUninit) {
                    value.cloneToUninit(inProgress.dataPtr().cast())
                }
                val clonedValue: T =
                    when (value) {
                        is Clone<*> -> {
                            @Suppress("UNCHECKED_CAST")
                            (value as Clone<T>).clone()
                        }
                        is List<*> -> {
                            @Suppress("UNCHECKED_CAST")
                            value.toList() as T
                        }
                        else -> value
                    }
                RcInnerSlotTable.withLock {
                    @Suppress("UNCHECKED_CAST")
                    (RcInnerSlotTable.getUnlocked<Any?>(inProgress.ptr.rawAddress) as RcSlotEntry<T>?)?.inner?.value = clonedValue
                }
                // Cast type of pointer, now that it is initialized.
                inProgress.intoRc()
            }
        }

        // @unstable(feature = "allocatorExt", issue = "163177", impliedBy = "allocatorApi")

        /**
         * Constructs a new `Rc<T>` with a clone of `value` in the provided allocator, returning an error if allocation fails
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(cloneFromRef)
         * @feature(allocatorExt)
         * public fun doctestEntry(): Result<Unit> {
         *     val hello: String = Rc.tryCloneFromRefIn("hello", System).getOrElse { return Result.failure(it) }
         *     return Result.success(Unit)
         * }
         * ```
         */
        public fun <T, A : Allocator> tryCloneFromRefIn(value: T, alloc: A): Result<Rc<T, A>, AllocError> {
            // `inProgress` drops the allocation if we panic before finishing initializing it.
            val inProgress: UniqueRcUninit<T, A> =
                when (val tryResult = UniqueRcUninit.tryNew(value, alloc)) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            // Initialize with clone of value.
            // ignore-tidy-undocumented-unchecked
            val initializedClone =
                run {
                    // Clone. If the clone panics, `inProgress` will be dropped and clean up.
                    if (value is CloneToUninit) {
                        value.cloneToUninit(inProgress.dataPtr().cast())
                    }
                    val clonedValue: T =
                        when (value) {
                            is Clone<*> -> {
                                @Suppress("UNCHECKED_CAST")
                                (value as Clone<T>).clone()
                            }
                            is List<*> -> {
                                @Suppress("UNCHECKED_CAST")
                                value.toList() as T
                            }
                            else -> value
                        }
                    RcInnerSlotTable.withLock {
                        @Suppress("UNCHECKED_CAST")
                        (RcInnerSlotTable.getUnlocked<Any?>(inProgress.ptr.rawAddress) as RcSlotEntry<T>?)?.inner?.value = clonedValue
                    }
                    // Cast type of pointer, now that it is initialized.
                    inProgress.intoRc()
                }
            return Result.Ok(initializedClone)
        }

        /**
         * Returns a reference to the underlying allocator.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `Rc.allocator(r)` instead of `r.allocator()`. This
         * is so that there is no conflict with a method on the inner type.
         */
        public fun <T, A : Allocator> allocator(thisRef: Rc<T, A>): A = thisRef.alloc

        /**
         * Consumes the `Rc`, returning the wrapped pointer and allocator.
         *
         * To avoid a memory leak the pointer must be converted back to an `Rc` using
         * [Rc.fromRawIn].
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val x = Rc.newIn("hello".toOwned(), System)
         *     val (ptr, alloc) = Rc.intoRawWithAllocator(x)
         *     check(ptr == "hello")
         *     val x1 = Rc.fromRawIn(ptr, alloc)
         *     check(x1 == "hello")
         * }
         * ```
         */
        public fun <T, A : Allocator> intoRawWithAllocator(thisRef: Rc<T, A>): Pair<ConstPtr, A> {
            val ptr = Rc.asPtr(thisRef)
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            return Pair(ptr, alloc)
        }

        /**
         * Provides a raw pointer to the data.
         *
         * The counts are not affected in any way and the `Rc` is not consumed. The pointer is valid
         * for as long as there are strong counts in the `Rc`.
         *
         * # Examples
         *
         * ```kotlin
         * val x = 0
         * val y = x
         * val xPtr = Rc.asPtr(x)
         * check(xPtr == Rc.asPtr(y))
         * check(xPtr == 0)
         * ```
         */
        public fun <T, A : Allocator> asPtr(thisRef: Rc<T, A>): ConstPtr {
            val entry = RcInnerSlotTable.get<T>(thisRef.ptr.rawAddress)
            if (entry != null) {
                return ConstPtr(entry.dataAddr(), thisRef.ptr.rawMeta)
            }
            return ConstPtr(thisRef.ptr.rawAddress + RC_HEADER_BYTES.toLong(), thisRef.ptr.rawMeta)
        }

        /**
         * Constructs an `Rc<T, A>` from a raw pointer in the provided allocator.
         *
         * The raw pointer must have been previously returned by a call to [`Rc<U,
         * A>::intoRaw`][intoRaw] or [`Rc<U, A>::intoRawWithAllocator`][intoRawWithAllocator].
         *
         * # Safety
         *
         * * Creating a `Rc<T, A>` from a pointer other than one returned from
         *   [`Rc.U.A.intoRaw`][intoRaw] or [`Rc.U.A.intoRawWithAllocator`][intoRawWithAllocator]
         *   is undefined behavior.
         * * If `U` is sized, it must have the same size and alignment as `T`. This
         *   is trivially true if `U` is `T`.
         * * If `U` is unsized, its data pointer must have the same size and
         *   alignment as `T`. This is trivially true if `Rc<U, A>` was constructed
         *   through `Rc<T, A>` and then converted to `Rc<U, A>` through an [unsized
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
         * even if the returned `Rc<T, A>` is never accessed.
         *
         * [intoRaw]: Rc.intoRaw
         * [intoRawWithAllocator]: Rc.intoRawWithAllocator
         * [unsized coercion]: https://doc.rust-lang.org/reference/type-coercions.html#unsized-coercions
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val x = Rc.newIn("hello".toOwned(), System)
         *     val (xPtr, alloc) = Rc.intoRawWithAllocator(x)
         *     run {
         *         // Convert back to an `Rc` to prevent leak.
         *         val x1 = Rc.fromRawIn(xPtr, System)
         *         check(x1 == "hello")
         *         // Further calls to `Rc.fromRaw(xPtr)` would be memory-unchecked.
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
         *     val x: List<UInt> = Rc.newIn(listOf(1, 2, 3), System)
         *     val xPtr: ConstPtr = Rc.intoRawWithAllocator(x).first
         *     run {
         *         val x1: UIntArray = Rc.fromRawIn(ConstPtr((xPtr).rawAddress), System)
         *         check(x1 == listOf(1, 2, 3))
         *     }
         * }
         * ```
         */
        public fun <T, A : Allocator> fromRawIn(ptr: ConstPtr, alloc: A): Rc<T, A> {
            // ignore-tidy-undocumented-unchecked
            val baseAddr = RcInnerSlotTable.resolveBaseAddr(ptr)
            val rcPtr = MutPtr(baseAddr, ptr.rawMeta)
            // ignore-tidy-undocumented-unchecked
            return Rc.fromPtrIn(rcPtr, alloc)
        }

        /**
         * Creates a new [Weak] pointer to this allocation.
         *
         * # Examples
         *
         * ```kotlin
         * val five = 5
         * val weakFive = Rc.downgrade(five)
         * ```
         */
        public fun <T, A : AllocatorClone> downgrade(thisRef: Rc<T, A>): Weak<T, A> {
            RcInnerSlotTable.withLock {
                val entry = RcInnerSlotTable.getUnlocked<T>(thisRef.ptr.rawAddress)
                if (entry != null) {
                    entry.inner.incWeak()
                    entry.syncCountsToNative()
                } else {
                    thisRef.inner().incWeak()
                }
            }
            // Make sure we do not create a dangling Weak
            check(!isDangling(thisRef.ptr.asPtr().asConstPtr()))
            return Weak(ptr = thisRef.ptr, alloc = kmCloneAlloc(thisRef.alloc))
        }

        /**
         * Gets the number of [Weak] pointers to this allocation.
         *
         * # Examples
         *
         * ```kotlin
         * val five = 5
         * val weakFive = Rc.downgrade(five)
         * check(1 == Rc.weakCount(five))
         * ```
         */
        public fun <T, A : Allocator> weakCount(thisRef: Rc<T, A>): Usize = thisRef.inner().weak() - Usize.ONE

        /**
         * Gets the number of strong (`Rc`) pointers to this allocation.
         *
         * # Examples
         *
         * ```kotlin
         * val five = 5
         * val alsoFive = five
         * check(2 == Rc.strongCount(five))
         * ```
         */
        public fun <T, A : Allocator> strongCount(thisRef: Rc<T, A>): Usize = thisRef.inner().strong()

        /**
         * Increments the strong reference count on the `Rc<T>` associated with the
         * provided pointer by one.
         *
         * # Safety
         *
         * The pointer must have been obtained through `Rc.intoRaw` and must satisfy the
         * same layout requirements specified in [`Rc.fromRawIn`][fromRawIn].
         * The associated `Rc` instance must be valid (i.e. the strong count must be at
         * least 1) for the duration of this method, and `ptr` must point to a block of memory
         * allocated by `alloc`.
         *
         * [fromRawIn]: Rc.fromRawIn
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val five = Rc.newIn(5, System)
         *     run {
         *         val (ptr, alloc) = Rc.intoRawWithAllocator(five)
         *         Rc.incrementStrongCountIn(ptr, System)
         *         val five1 = Rc.fromRawIn(ptr, System)
         *         check(2 == Rc.strongCount(five1))
         *     }
         * }
         * ```
         */
        public fun <A : AllocatorClone> incrementStrongCountIn(ptr: ConstPtr, alloc: A) {
            // Retain Rc, but don't touch refcount by wrapping in ManuallyDrop
            // ignore-tidy-undocumented-unchecked
            val r: Rc<Any?, A> = Rc.fromRawIn(ptr, alloc)
            val clone = r.clone()
            forget(r)
            forget(clone)
        }

        /**
         * Decrements the strong reference count on the `Rc<T>` associated with the
         * provided pointer by one.
         *
         * # Safety
         *
         * The pointer must have been obtained through `Rc.intoRaw`and must satisfy the
         * same layout requirements specified in [`Rc.fromRawIn`][fromRawIn].
         * The associated `Rc` instance must be valid (i.e. the strong count must be at
         * least 1) when invoking this method, and `ptr` must point to a block of memory
         * allocated by `alloc`. This method can be used to release the final `Rc` and
         * backing storage, but **should not** be called after the final `Rc` has been released.
         *
         * [fromRawIn]: Rc.fromRawIn
         *
         * # Examples
         *
         * ```kotlin
         * import std.alloc.System
         *
         * @feature(allocatorExt)
         * public fun doctestEntry() {
         *     val five = Rc.newIn(5, System)
         *     run {
         *         val (ptr, alloc) = Rc.intoRawWithAllocator(five)
         *         Rc.incrementStrongCountIn(ptr, System)
         *         val five1 = Rc.fromRawIn(ptr, System)
         *         check(2 == Rc.strongCount(five1))
         *         Rc.decrementStrongCountIn(ptr, System)
         *         check(1 == Rc.strongCount(five1))
         *     }
         * }
         * ```
         */
        public fun <A : Allocator> decrementStrongCountIn(ptr: ConstPtr, alloc: A) {
            // SAFETY: Upheld by caller.
            Rc.fromRawIn<Any?, A>(ptr, alloc).drop()
        }

        /**
         * Determine whether this is the unique reference to the underlying data.
         *
         * Returns `true` if there are no other `Rc` or [Weak] pointers to the same allocation;
         * returns `false` otherwise.
         *
         * If this function returns `true`, then it is guaranteed to be safe to call
         * [getMutUnchecked] on this `Rc`, as long as no clones occur in between.
         *
         * The result can become stale if the `Rc` is cloned or downgraded between
         * the check and its use. Make sure no new `Rc` or `Weak` pointers are created
         * in between.
         *
         * # Examples
         *
         * ```kotlin
         * val x = 3
         * check(Rc.isUnique(x))
         * val y = x
         * check(!Rc.isUnique(x))
         * (y).let { }
         * // Weak references also count, because they could be upgraded at any time.
         * val z = Rc.downgrade(x)
         * check(!Rc.isUnique(x))
         * ```
         *
         * # Pointer invalidation
         *
         * This function will always return the same value as `Rc.getMut(rc).isSome()`. However,
         * unlike that operation it does not produce any mutable references to the underlying data,
         * meaning no pointers to the data inside the `Rc` are invalidated by the call. Thus, the
         * following code is valid:
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
         * import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
         *
         * val rc = 5
         * val pointer: ConstPtr = rc
         * check(Rc.isUnique(rc))
         * check((PrimitiveLayouts.I32).readNative((pointer).rawAddress) == 5)
         * ```
         *
         * The following changes would make the example unsound:
         *
         * - Using `Rc.getMut` to create a mutable reference while also accessing the value
         *   through `pointer`.
         * - Dropping `rc` before dereferencing `pointer`, leaving it dangling.
         *
         * [getMutUnchecked]: Self.getMutUnchecked
         */
        public fun <T, A : Allocator> isUnique(thisRef: Rc<T, A>): Boolean = Rc.weakCount(thisRef) == Usize.ZERO && Rc.strongCount(thisRef) == Usize.ONE

        /**
         * Returns a mutable reference into the given `Rc`, if there are
         * no other `Rc` or [Weak] pointers to the same allocation.
         *
         * Returns [None] otherwise, because it is not safe to
         * mutate a shared value.
         *
         * See also [`makeMut`][makeMut], which will [`clone`][clone]
         * the inner value when there are other `Rc` pointers.
         *
         * [makeMut]: Rc.makeMut
         * [clone]: Clone.clone
         *
         * # Examples
         *
         * ```kotlin
         * var x = 3
         * Rc.getMut(x).unwrap() = 4
         * check(x == 4)
         * val y = x
         * check(Rc.getMut(x) == null)
         * ```
         */
        public fun <T, A : Allocator> getMut(thisRef: Rc<T, A>): T? {
            // SAFETY: Ensured by uniqueness check.
            return if (Rc.isUnique(thisRef)) {
                Rc.getMutUnchecked(thisRef)
            } else {
                null
            }
        }

        /**
         * Returns a mutable reference into the given `Rc`,
         * without any check.
         *
         * See also [getMut], which is safe and does appropriate checks.
         *
         * [getMut]: Rc.getMut
         *
         * # Safety
         *
         * If any other `Rc` or [Weak] pointers to the same allocation exist, then
         * they must not be dereferenced or have active borrows for the duration
         * of the returned borrow, and their inner type must be exactly the same as the
         * inner type of this Rc (including scopes). This is trivially the case if no
         * such pointers exist, for example immediately after `Rc.new`.
         *
         * # Examples
         *
         * ```kotlin
         * @feature(getMutUnchecked)
         * public fun doctestEntry() {
         *     var x = ""
         *     Rc.getMutUnchecked(x).pushStr("foo")
         *     check(x == "foo")
         * }
         * ```
         * Other `Rc` pointers to the same allocation must be to the same type.
         * ```kotlin
         * @feature(getMutUnchecked)
         * public fun doctestEntry() {
         *     val x: String = Rc.from("Hello, world!")
         *     var y: List<UByte> = x.clone().into()
         *     run {
         *         // this is Undefined Behavior, because x's inner type is str, not [u8]
         *         Rc.getMutUnchecked(y).fill(0xff)
         *         // 0xff is invalid in UTF-8
         *     }
         *     println("$x")
         *     // Invalid UTF-8 in a str
         * }
         * ```
         * Other `Rc` pointers to the same allocation must be to the exact same type, including scopes.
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
         *             Rc.getMutUnchecked(y) = s
         *         }
         *     }
         *     println("$x")
         *     // Use-after-free
         * }
         * ```
         */
        public fun <T, A : Allocator> getMutUnchecked(thisRef: Rc<T, A>): T {
            // We are careful to *not* create a reference covering the "count" fields, as
            // this would conflict with accesses to the reference counts (e.g. by `Weak`).
            // ignore-tidy-undocumented-unchecked
            return thisRef.deref()
        }

        /**
         * Returns `true` if the two `Rc`s point to the same allocation in a vein similar to
         * [ptr.eq]. This function ignores the metadata of  `dynamic Trait` pointers.
         *
         * # Examples
         *
         * ```kotlin
         * val five = 5
         * val sameFive = five
         * val otherFive = 5
         * check(Rc.ptrEq(five, sameFive))
         * check(!Rc.ptrEq(five, otherFive))
         * ```
         */
        public fun <T, A : Allocator> ptrEq(thisRef: Rc<T, A>, other: Rc<T, A>): Boolean = addrEq(thisRef.ptr.asPtr().asConstPtr(), other.ptr.asPtr().asConstPtr())

        /**
         * Makes a mutable reference into the given `Rc`.
         *
         * If there are other `Rc` pointers to the same allocation, then `makeMut` will
         * [clone] the inner value to a new allocation to ensure unique ownership.  This is also
         * referred to as clone-on-write.
         *
         * However, if there are no other `Rc` pointers to this allocation, but some [Weak]
         * pointers, then the [Weak] pointers will be disassociated and the inner value will not
         * be cloned.
         *
         * See also [getMut], which will fail rather than cloning the inner value
         * or disassociating [Weak] pointers.
         *
         * [clone]: Clone.clone
         * [getMut]: Rc.getMut
         *
         * # Examples
         *
         * ```kotlin
         * var data = 5
         * Rc.makeMut(data) += 1
         * // Won't clone anything
         * var otherData = data
         * // Won't clone inner data
         * Rc.makeMut(data) += 1
         * // Clones inner data
         * Rc.makeMut(data) += 1
         * // Won't clone anything
         * Rc.makeMut(otherData) *= 2
         * // Won't clone anything
         * // Now `data` and `otherData` point to different allocations.
         * check(data == 8)
         * check(otherData == 12)
         * ```
         *
         * [Weak] pointers will be disassociated:
         *
         * ```kotlin
         * var data = 75
         * val weak = Rc.downgrade(data)
         * check(75 == data)
         * check(75 == weak.upgrade().unwrap())
         * Rc.makeMut(data) += 1
         * check(76 == data)
         * check(weak.upgrade() == null)
         * ```
         */
        public fun <T, A : Allocator> makeMut(thisRef: Rc<T, A>): T {
            if (Rc.strongCount(thisRef) != Usize.ONE) {
                // Gotta clone the data, there are other Rcs.
                val oldAddr = thisRef.ptr.rawAddress
                val oldAlloc = thisRef.alloc
                val cloned = Rc.cloneFromRefIn(thisRef.deref(), kmCloneAlloc(oldAlloc))
                val newPtr = cloned.ptr
                val newAlloc = cloned.alloc
                cloned.disarmCleaner()
                thisRef.ptr = newPtr
                thisRef.alloc = newAlloc
                thisRef.handleState.baseAddr = newPtr.rawAddress
                thisRef.handleState.alloc = newAlloc
                releaseStrongRef(oldAddr, oldAlloc)
            } else if (Rc.weakCount(thisRef) != Usize.ZERO) {
                // Can just steal the data, all that's left is Weaks
                val oldAddr = thisRef.ptr.rawAddress
                val oldAlloc = thisRef.alloc
                val existingEntry = RcInnerSlotTable.get<T>(oldAddr)
                val movedValue = thisRef.deref()
                val valueLayout = existingEntry?.allocLayout ?: RC_HEADER_LAYOUT
                val innerLayout =
                    if (valueLayout.size() > RC_HEADER_BYTES.toUsize()) {
                        Layout.fromSizeAlignUnchecked(valueLayout.size() - RC_HEADER_BYTES.toUsize(), valueLayout.align())
                    } else {
                        Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
                    }
                val (newPtr, newAlloc) =
                    when (
                        val res =
                            allocateRcInnerEntry(
                                strong = Usize.ONE,
                                weak = Usize.ONE,
                                value = movedValue,
                                alloc = kmCloneAlloc(oldAlloc),
                                valueLayout = innerLayout,
                                typeLayout = existingEntry?.typeLayout ?: UnresolvedTypeLayout(),
                                sliceLen = existingEntry?.sliceLen,
                            )
                    ) {
                        is Result.Ok -> res.value
                        is Result.Err -> handleAllocError(RC_HEADER_LAYOUT)
                    }
                RcInnerSlotTable.withLock {
                    val oldSlot = RcInnerSlotTable.getUnlocked<T>(oldAddr)
                    if (oldSlot != null) {
                        oldSlot.inner.decStrong()
                        oldSlot.syncCountsToNative()
                    }
                }
                releaseWeakRef(oldAddr, oldAlloc)
                thisRef.ptr = newPtr
                thisRef.alloc = newAlloc
                thisRef.handleState.baseAddr = newPtr.rawAddress
                thisRef.handleState.alloc = newAlloc
            }
            return thisRef.deref()
        }

        /**
         * If we have the only reference to `T` then unwrap it. Otherwise, clone `T` and return the
         * clone.
         *
         * Assuming `rcT` is of type `Rc<T>`, this function is functionally equivalent to
         * `(* rcT).clone()`, but will avoid cloning the inner value where possible.
         *
         * # Examples
         *
         * ```kotlin
         * val inner = "test"
         * val ptr = inner.asPtr()
         * val rc = inner
         * val inner1 = Rc.unwrapOrClone(rc)
         * // The inner value was not cloned
         * check(eq(ptr, inner1.asPtr()))
         * val rc1 = inner1
         * val rc2 = rc1.clone()
         * val inner2 = Rc.unwrapOrClone(rc1)
         * // Because there were 2 references, we had to clone the inner value.
         * check(!eq(ptr, inner2.asPtr()))
         * // `rc2` is the last reference, so when we unwrap it we get back
         * // the original `String`.
         * val inner3 = Rc.unwrapOrClone(rc2)
         * check(eq(ptr, inner3.asPtr()))
         * ```
         */
        public fun <T, A : Allocator> unwrapOrClone(thisRef: Rc<T, A>): T =
            when (val res = Rc.tryUnwrap(thisRef)) {
                is Result.Ok -> res.value
                is Result.Err -> {
                    val value = res.value.deref()
                    val cloned: T =
                        when (value) {
                            is Clone<*> -> {
                                @Suppress("UNCHECKED_CAST")
                                (value as Clone<T>).clone()
                            }
                            is List<*> -> {
                                @Suppress("UNCHECKED_CAST")
                                value.toList() as T
                            }
                            else -> value
                        }
                    res.value.drop()
                    cloned
                }
            }

        /**
         * Allocates an `RcInner<T>` with sufficient space for an unsized inner value
         */
        public fun <A : Allocator> allocateForPtrIn(ptr: ConstPtr, alloc: A): MutPtr {
            // Allocate for the `RcInner<T>` using the given value.
            // ignore-tidy-undocumented-unchecked
            return Rc.allocateForLayout(Layout.forValueRaw(ptr), { layout -> alloc.allocate(layout) }, { mem -> mem.withMetadataOf(ConstPtr(ptr.rawAddress, ptr.rawMeta)) })
        }

        public fun <T, A : Allocator> fromBoxIn(src: Box<T, A>): Rc<T, A> {
            val value = src.deref()
            val layout = src.allocState.layout
            val typeLayout = src.typeLayout
            val (bptr, alloc) = Box.intoRawWithAllocator(src)
            if (layout.size() > Usize.ZERO && bptr.rawAddress != 0L) {
                alloc.deallocate(NonNull.newUnchecked(bptr), layout)
            }
            return Rc.newIn(value, alloc, typeLayout)
        }

        /**
         * Move a boxed object to a new, reference counted, allocation.
         *
         * # Example
         *
         * ```kotlin
         * val original: Int = 1
         * val shared: Int = Rc.from(original)
         * check(1 == shared)
         * ```
         */
        public fun <T, A : Allocator> from(v: Box<T, A>): Rc<T, A> = Rc.fromBoxIn(v)

        public fun <T, A : Allocator> clone(thisRef: Rc<T, A>): Rc<T, A> = thisRef.clone()
    }
}

// SAFETY: `Rc.clone` doesn't access any `Cell`s which could contain the `Rc` being cloned.

public fun <T> Rc.Companion.fromInner(ptr: NonNull): Rc<T, Global> {
    // SAFETY: Upheld by caller.
    return Rc.fromInnerIn(ptr, Global())
}

public fun <T> Rc.Companion.fromPtr(ptr: MutPtr): Rc<T, Global> {
    // SAFETY: Upheld by caller.
    return Rc.fromInner(NonNull.newUnchecked(ptr))
}

/**
 * Constructs a new `Rc<T>`.
 *
 * # Examples
 *
 * ```kotlin
 * val five = 5
 * ```
 */
public fun <T> Rc.Companion.new(value: T, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Rc<T, Global> {
    // SAFETY: There is an implicit weak pointer owned by all the strong
    // pointers, which ensures that the weak destructor never frees
    // the allocation while the strong destructor is running, even
    // if the weak pointer is stored inside the strong one.
    return Rc.newIn(value, Global(), typeLayoutT)
}

/**
 * Constructs a new `Rc<T>` while giving you a `Weak<T>` to the allocation,
 * to allow you to construct a `T` which holds a weak pointer to itself.
 *
 * Generally, a structure circularly referencing itself, either directly or
 * indirectly, should not hold a strong reference to itself to prevent a memory leak.
 * Using this function, you get access to the weak pointer during the
 * initialization of `T`, before the `Rc<T>` is created, such that you can
 * clone and store it inside the `T`.
 *
 * `newCyclic` first allocates the managed allocation for the `Rc<T>`,
 * then calls your closure, giving it a `Weak<T>` to this allocation,
 * and only afterwards completes the construction of the `Rc<T>` by placing
 * the `T` returned from your closure into the allocation.
 *
 * Since the new `Rc<T>` is not fully-constructed until `Rc<T>.newCyclic`
 * returns, calling [upgrade] on the weak reference inside your closure will
 * fail and result in a `None` value.
 *
 * # Panics
 *
 * If `dataFn` panics, the panic is propagated to the caller, and the
 * temporary [Weak.T] is dropped normally.
 *
 * # Examples
 *
 * ```kotlin
 * import std.rc.Weak
 *
 * open class Gadget(public var me: Weak<Gadget>) {
 *     / **
 *      * Constructs a reference counted Gadget.
 *      * /
 *     public open fun new(): Gadget {
 *         // `me` is a `Weak<Gadget>` pointing at the new allocation of the
 *         // `Rc` we're constructing.
 *         return Rc.newCyclic({ me ->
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
public fun <T> Rc.Companion.newCyclic(dataFn: (Weak<T, Global>) -> T): Rc<T, Global> = Rc.newCyclicIn(dataFn, Global())

/**
 * Constructs a new `Rc` with uninitialized contents.
 *
 * # Examples
 *
 * ```kotlin
 * var five = Rc.newUninit()
 * // Deferred initialization:
 * Rc.getMut(five).unwrap().write(5)
 * val five1 = five.assumeInit()
 * check(five1 == 5)
 * ```
 */
public fun <T> Rc.Companion.newUninit(typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Rc<MaybeUninit<T>, Global> =
    Rc.newUninitIn(Global(), typeLayoutT)

/**
 * Constructs a new `Rc` with uninitialized contents, with the memory
 * being filled with `0` bytes.
 *
 * See [`MaybeUninit.zeroed`][zeroed] for examples of correct and
 * incorrect usage of this method.
 *
 * # Examples
 *
 * ```kotlin
 * val zero = Rc.newZeroed()
 * val zero1 = zero.assumeInit()
 * check(zero1 == 0)
 * ```
 *
 * [zeroed]: mem.MaybeUninit.zeroed
 */
public fun <T> Rc.Companion.newZeroed(typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Rc<MaybeUninit<T>, Global> =
    Rc.newZeroedIn(Global(), typeLayoutT)

/**
 * Constructs a new `Rc<T>`, returning an error if the allocation fails
 *
 * # Examples
 *
 * ```kotlin
 * @feature(allocatorExt)
 * public fun doctestEntry() {
 *     val five = Rc.tryNew(5)
 * }
 * ```
 */
public fun <T> Rc.Companion.tryNew(value: T, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Rc<T, Global>, AllocError> =
    Rc.tryNewIn(value, Global(), typeLayoutT)

/**
 * Constructs a new `Rc` with uninitialized contents, returning an error if the allocation fails
 *
 * # Examples
 *
 * ```kotlin
 * @feature(allocatorExt)
 * public fun doctestEntry(): Result<Unit> {
 *     var five = Rc.tryNewUninit().getOrElse { return Result.failure(it) }
 *     // Deferred initialization:
 *     Rc.getMut(five).unwrap().write(5)
 *     val five1 = five.assumeInit()
 *     check(five1 == 5)
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun <T> Rc.Companion.tryNewUninit(typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Rc<MaybeUninit<T>, Global>, AllocError> =
    Rc.tryNewUninitIn(Global(), typeLayoutT)

/**
 * Constructs a new `Rc` with uninitialized contents, with the memory
 * being filled with `0` bytes, returning an error if the allocation fails
 *
 * See [`MaybeUninit.zeroed`][zeroed] for examples of correct and
 * incorrect usage of this method.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(allocatorExt)
 * public fun doctestEntry(): Result<Unit> {
 *     val zero = Rc.tryNewZeroed().getOrElse { return Result.failure(it) }
 *     val zero1 = zero.assumeInit()
 *     check(zero1 == 0)
 *     return Result.success(Unit)
 * }
 * ```
 *
 * [zeroed]: mem.MaybeUninit.zeroed
 */
public fun <T> Rc.Companion.tryNewZeroed(typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<Rc<MaybeUninit<T>, Global>, AllocError> =
    Rc.tryNewZeroedIn(Global(), typeLayoutT)

/**
 * Constructs a new `Pin<Rc<T>>`. If `T` does not implement `Unpin`, then
 * `value` will be pinned in memory and unable to be moved.
 */
public fun <T> Rc.Companion.pin(value: T): Pin<Rc<T, Global>> {
    // SAFETY: We own and create the pinned pointer.
    return Pin.newUnchecked(Rc.new(value))
}

/**
 * Constructs a new reference-counted slice with uninitialized contents.
 *
 * # Examples
 *
 * ```kotlin
 * var values = Rc.newUninitSlice(3)
 * // Deferred initialization:
 * val data = Rc.getMut(values).unwrap()
 * data[0].write(1)
 * data[1].write(2)
 * data[2].write(3)
 * val values1 = values.assumeInit()
 * check(values1 == listOf(1, 2, 3))
 * ```
 */
public fun <T> Rc.Companion.newUninitSlice(len: Usize): Rc<List<MaybeUninit<T>>, Global> =
    Rc.newUninitSliceIn(len, Global())

/**
 * Constructs a new reference-counted slice with uninitialized contents, with the memory being
 * filled with `0` bytes.
 *
 * See [`MaybeUninit.zeroed`][zeroed] for examples of correct and
 * incorrect usage of this method.
 *
 * # Examples
 *
 * ```kotlin
 * val values = Rc.newZeroedSlice(3)
 * val values1 = values.assumeInit()
 * check(values1 == listOf(0, 0, 0))
 * ```
 *
 * [zeroed]: mem.MaybeUninit.zeroed
 */
public fun <T> Rc.Companion.newZeroedSlice(len: Usize, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Rc<List<MaybeUninit<T>>, Global> =
    Rc.newZeroedSliceIn(len, Global(), typeLayoutT)

/**
 * Constructs a new reference-counted slice with uninitialized contents.
 *
 * # Examples
 *
 * ```kotlin
 * import std.alloc.System
 *
 * @feature(getMutUnchecked)
 * @feature(allocatorExt)
 * public fun doctestEntry() {
 *     var values = Rc.newUninitSliceIn(3, System)
 *     val values1 = run {
 *         // Deferred initialization:
 *         Rc.getMutUnchecked(values)[0].asMutPtr().write(1)
 *         Rc.getMutUnchecked(values)[1].asMutPtr().write(2)
 *         Rc.getMutUnchecked(values)[2].asMutPtr().write(3)
 *         values.assumeInit()
 *     }
 *     check(values1 == listOf(1, 2, 3))
 * }
 * ```
 */
public fun <T, A : Allocator> Rc.Companion.newUninitSliceIn(len: Usize, alloc: A): Rc<List<MaybeUninit<T>>, A> {
    // ignore-tidy-undocumented-unchecked
    val ptr = Rc.allocateForSliceIn<MaybeUninit<T>, A>(len, alloc)
    val initial = MutableList(len.toIndex()) { MaybeUninit.uninit<T>(NativeHandleTypeLayout("T")) }
    RcInnerSlotTable.withLock {
        @Suppress("UNCHECKED_CAST")
        (RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress) as RcSlotEntry<List<MaybeUninit<T>>>?)?.inner?.value = initial
    }
    return Rc.fromPtrIn(ptr, alloc)
}

/**
 * Constructs a new reference-counted slice with uninitialized contents, with the memory being
 * filled with `0` bytes.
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
 *     val values = Rc.newZeroedSliceIn(3, System)
 *     val values1 = values.assumeInit()
 *     check(values1 == listOf(0, 0, 0))
 * }
 * ```
 *
 * [zeroed]: mem.MaybeUninit.zeroed
 */
public fun <T, A : Allocator> Rc.Companion.newZeroedSliceIn(len: Usize, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Rc<List<MaybeUninit<T>>, A> {
    // ignore-tidy-undocumented-unchecked
    val ptr = Rc.allocateForLayout(Layout.array<T>(len, typeLayoutT = typeLayoutT).unwrap(), { layout -> alloc.allocateZeroed(layout) }, { mem -> mutPtrFromRustCast(mem.cast().castSlice(len)) })
    val resolvedLayout = if (typeLayoutT is UnresolvedTypeLayout<*>) NativeHandleTypeLayout("T") else typeLayoutT
    val initial = MutableList(len.toIndex()) { MaybeUninit.zeroed<T>(resolvedLayout) }
    RcInnerSlotTable.withLock {
        @Suppress("UNCHECKED_CAST")
        val slot = RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress) as RcSlotEntry<List<MaybeUninit<T>>>?
        if (slot != null) {
            slot.inner.value = initial
            slot.sliceLen = len
        }
    }
    return Rc.fromPtrIn(ptr, alloc)
}

/**
 * Converts the reference-counted slice into a reference-counted array.
 *
 * This operation does not reallocate; the underlying array of the slice is simply reinterpreted as an array type.
 *
 * # Errors
 *
 * Returns the original `Rc<[T]>` in the `Err` variant if `self.len()` does not equal `N`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(allocSliceIntoArray)
 * public fun doctestEntry() {
 *     val rcSlice: List<Int> = listOf(1, 2, 3)
 *     val rcArray: IntArray = rcSlice.intoArray().unwrap()
 * }
 * ```
 */
public fun <T, A : Allocator> Rc<List<T>, A>.intoArray(n: Usize = Usize.ZERO): Result<Rc<List<T>, A>, Rc<List<T>, A>> =
    if (this.deref().size.toUsize() == n) {
        val (ptr, alloc) = Rc.intoInnerWithAllocator(this)
        // SAFETY: The underlying array of a slice has the exact same layout as an actual array `[T; N]` if `N` is equal to the slice's length.
        val me = Rc.fromInnerIn<List<T>, A>(ptr, alloc)
        Result.Ok(me)
    } else {
        Result.Err(this)
    }

/**
 * Converts to `Rc<T>`.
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
 * var five = Rc.newUninit()
 * // Deferred initialization:
 * Rc.getMut(five).unwrap().write(5)
 * val five1 = five.assumeInit()
 * check(five1 == 5)
 * ```
 */
public fun <T, A : Allocator> Rc<MaybeUninit<T>, A>.assumeInit(): Rc<T, A> {
    val (ptr, alloc) = Rc.intoInnerWithAllocator(this)
    RcInnerSlotTable.withLock {
        val slot = RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress)
        val innerValue = slot?.inner?.value
        if (slot != null && innerValue is MaybeUninit<*>) {
            slot.inner.value = innerValue.assumeInit()
        }
    }
    // ignore-tidy-undocumented-unchecked
    return Rc.fromInnerIn(ptr.cast(), alloc)
}

@kotlin.jvm.JvmName("assumeInitSlice")
public fun <T, A : Allocator> Rc<List<MaybeUninit<T>>, A>.assumeInit(): Rc<List<T>, A> {
    val (ptr, alloc) = Rc.intoInnerWithAllocator(this)
    RcInnerSlotTable.withLock {
        val slot = RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress)
        val innerValue = slot?.inner?.value
        if (slot != null && innerValue is List<*>) {
            val items = innerValue.map { elem -> (elem as MaybeUninit<*>).assumeInit() }
            slot.inner.value = items
        }
    }
    return Rc.fromInnerIn(ptr.cast(), alloc)
}

/**
 * Constructs a new `Rc<T>` with a clone of `value`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(cloneFromRef)
 * public fun doctestEntry() {
 *     val hello: String = Rc.cloneFromRef("hello")
 * }
 * ```
 */
public fun <T : CloneToUninit> Rc.Companion.cloneFromRef(value: T): Rc<T, Global> = Rc.cloneFromRefIn(value, Global())

// @unstable(feature = "allocatorExt", issue = "163177", impliedBy = "allocatorApi")

/**
 * Constructs a new `Rc<T>` with a clone of `value`, returning an error if allocation fails
 *
 * # Examples
 *
 * ```kotlin
 * @feature(cloneFromRef)
 * public fun doctestEntry(): Result<Unit> {
 *     val hello: String = Rc.tryCloneFromRef("hello").getOrElse { return Result.failure(it) }
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun <T : CloneToUninit> Rc.Companion.tryCloneFromRef(value: T): Result<Rc<T, Global>, AllocError> = Rc.tryCloneFromRefIn(value, Global())

/**
 * Constructs an `Rc<T>` from a raw pointer.
 *
 * The raw pointer must have been previously returned by a call to
 * [`Rc.U.intoRaw`][intoRaw] or [`Rc.U.intoRawWithAllocator`][intoRawWithAllocator].
 *
 * # Safety
 *
 * * Creating a `Rc<T>` from a pointer other than one returned from
 *   [`Rc.U.intoRaw`][intoRaw] or [`Rc.U.intoRawWithAllocator`][intoRawWithAllocator]
 *   is undefined behavior.
 * * If `U` is sized, it must have the same size and alignment as `T`. This
 *   is trivially true if `U` is `T`.
 * * If `U` is unsized, its data pointer must have the same size and
 *   alignment as `T`. This is trivially true if `Rc<U>` was constructed
 *   through `Rc<T>` and then converted to `Rc<U>` through an [unsized
 *   coercion].
 * * Note that if `U` or `U`s data pointer is not `T` but has the same size
 *   and alignment, this is basically like transmuting references of
 *   different types. See [`mem.transmute`][reinterpret] for more information
 *   on what restrictions apply in this case.
 * * The raw pointer must point to a block of memory allocated by the global allocator
 * * The user of `fromRaw` has to make sure a specific value of `T` is only
 *   dropped once.
 *
 * This function is unchecked because improper use may lead to memory unsafety,
 * even if the returned `Rc<T>` is never accessed.
 *
 * [intoRaw]: Rc.intoRaw
 * [intoRawWithAllocator]: Rc.intoRawWithAllocator
 * [unsized coercion]: https://doc.rust-lang.org/reference/type-coercions.html#unsized-coercions
 *
 * # Examples
 *
 * ```kotlin
 * val x = "hello".toOwned()
 * val xPtr = Rc.intoRaw(x)
 * run {
 *     // Convert back to an `Rc` to prevent leak.
 *     val x1 = Rc.fromRaw(xPtr)
 *     check(x1 == "hello")
 *     // Further calls to `Rc.fromRaw(xPtr)` would be memory-unchecked.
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
 *     val xPtr: ConstPtr = Rc.intoRaw(x)
 *     run {
 *         val x1: UIntArray = Rc.fromRaw(ConstPtr((xPtr).rawAddress))
 *         check(x1 == listOf(1, 2, 3))
 *     }
 * }
 * ```
 */
public fun <T> Rc.Companion.fromRaw(ptr: ConstPtr): Rc<T, Global> {
    // ignore-tidy-undocumented-unchecked
    return Rc.fromRawIn(ptr, Global())
}

/**
 * Consumes the `Rc`, returning the wrapped pointer.
 *
 * To avoid a memory leak the pointer must be converted back to an `Rc` using
 * [Rc.fromRaw].
 *
 * # Examples
 *
 * ```kotlin
 * val x = "hello".toOwned()
 * val xPtr = Rc.intoRaw(x)
 * check(xPtr == "hello")
 * ```
 */
public fun <T> Rc.Companion.intoRaw(thisRef: Rc<T, Global>): ConstPtr =
    Rc.intoRawWithAllocator(thisRef).first

/**
 * Increments the strong reference count on the `Rc<T>` associated with the
 * provided pointer by one.
 *
 * # Safety
 *
 * The pointer must have been obtained through [Rc.intoRaw] and must satisfy the
 * same layout requirements specified in [Rc.fromRawIn].
 * The associated `Rc` instance must be valid (i.e. the strong count must be at
 * least 1) for the duration of this method, and `ptr` must point to a block of memory
 * allocated by the global allocator.
 *
 * # Examples
 *
 * ```kotlin
 * val five = 5
 * run {
 *     val ptr = Rc.intoRaw(five)
 *     Rc.incrementStrongCount(ptr)
 *     val five1 = Rc.fromRaw(ptr)
 *     check(2 == Rc.strongCount(five1))
 * }
 * ```
 */
public fun Rc.Companion.incrementStrongCount(ptr: ConstPtr) {
    // ignore-tidy-undocumented-unchecked
    Rc.incrementStrongCountIn(ptr, Global())
}

/**
 * Decrements the strong reference count on the `Rc<T>` associated with the
 * provided pointer by one.
 *
 * # Safety
 *
 * The pointer must have been obtained through `Rc.intoRaw` and must satisfy the
 * same layout requirements specified in [`Rc.fromRawIn`][fromRawIn].
 * The associated `Rc` instance must be valid (i.e. the strong count must be at
 * least 1) when invoking this method, and `ptr` must point to a block of memory
 * allocated by the global allocator. This method can be used to release the final `Rc` and
 * backing storage, but **should not** be called after the final `Rc` has been released.
 *
 * [fromRawIn]: Rc.fromRawIn
 *
 * # Examples
 *
 * ```kotlin
 * val five = 5
 * run {
 *     val ptr = Rc.intoRaw(five)
 *     Rc.incrementStrongCount(ptr)
 *     val five1 = Rc.fromRaw(ptr)
 *     check(2 == Rc.strongCount(five1))
 *     Rc.decrementStrongCount(ptr)
 *     check(1 == Rc.strongCount(five1))
 * }
 * ```
 */
public fun Rc.Companion.decrementStrongCount(ptr: ConstPtr) {
    // ignore-tidy-undocumented-unchecked
    Rc.decrementStrongCountIn(ptr, Global())
}

/**
 * Gets the number of strong (`Rc`) pointers to the allocation behind the given raw pointer.
 *
 * This method does not consume or drop the `Rc` behind this pointer.
 *
 * # Safety
 *
 * The pointer must point to (and have valid metadata for) the value inside a live `Rc`
 * allocation, such as a pointer returned by [Rc.intoRaw],
 * [Rc.intoRawWithAllocator], or [Rc.asPtr].
 * `T` must have the same alignment as that value.
 * The associated `Rc` instance must be valid (i.e. the strong count must be at
 * least 1) for the duration of this method.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(arcRawGetStrong)
 * public fun doctestEntry() {
 *     val five = 5
 *     val alsoFive = five
 *     val ptr = Rc.intoRaw(five)
 *     run {
 *         check(2 == Rc.strongCountFromRaw(ptr))
 *         // Convert back to an `Rc` to avoid leaking memory.
 *         val five1 = Rc.fromRaw(ptr)
 *         check(2 == Rc.strongCount(five1))
 *     }
 * }
 * ```
 */
public fun <T> Rc.Companion.strongCountFromRaw(ptr: ConstPtr): Usize {
    // SAFETY: Upheld by caller.
    val baseAddr = RcInnerSlotTable.resolveBaseAddr(ptr)
    val entry = RcInnerSlotTable.get<T>(baseAddr)
    if (entry != null) {
        return entry.inner.strong()
    }
    return Usize.ZERO
}

/**
 * Attempts to downcast the `Rc<dynamic Any>` to a concrete type.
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
internal fun <A : Allocator, T> Rc<RustAny, A>.downcastChecked(castValue: T): Rc<T, A> {
    val (ptr, alloc) = Rc.intoInnerWithAllocator(this)
    val entry = RcInnerSlotTable.get<RustAny>(ptr.rawAddress)
    if (entry != null) {
        val typedSlot = entry as RcSlotEntry<T>
        typedSlot.inner.value = castValue
    }
    return Rc.fromInnerIn(ptr.cast(), alloc)
}

@Suppress("UNCHECKED_CAST")
public inline fun <A : Allocator, reified T> Rc<RustAny, A>.downcast(): Result<Rc<T, A>, Rc<RustAny, A>> =
    if (this.deref().isType<T>()) {
        // SAFETY: Check ensures typecast is correct.
        Result.Ok(this.downcastChecked(this.deref().rawValue as T))
    } else {
        Result.Err(this)
    }

/**
 * Downcasts the `Rc<dynamic Any>` to a concrete type.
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
public fun <A : Allocator, T> Rc<RustAny, A>.downcastUnchecked(): Rc<T, A> {
    // SAFETY: Caller ensures typecast is correct.
    return run {
        val (ptr, alloc) = Rc.intoInnerWithAllocator(this)
        val entry = RcInnerSlotTable.get<RustAny>(ptr.rawAddress)
        if (entry != null) {
            @Suppress("UNCHECKED_CAST")
            val rawVal = entry.inner.value.rawValue as T

            @Suppress("UNCHECKED_CAST")
            val typedSlot = entry as RcSlotEntry<T>
            typedSlot.inner.value = rawVal
        }
        Rc.fromInnerIn(ptr.cast(), alloc)
    }
}

/**
 * Allocates an `RcInner<T>` with sufficient space for
 * a possibly-unsized inner value where the value has the layout provided.
 *
 * The function `memToRcInner` is called with the data pointer
 * and must return back a (potentially fat)-pointer for the `RcInner<T>`.
 */
public fun Rc.Companion.allocateForLayout(valueLayout: Layout, allocate: (Layout) -> Result<NonNull, AllocError>, memToRcInner: (MutPtr) -> MutPtr): MutPtr {
    val layout = rcInnerLayoutForValueLayout(valueLayout)
    // ignore-tidy-undocumented-unchecked
    return Rc.tryAllocateForLayout<Any?>(valueLayout, allocate, memToRcInner).unwrapOrElse({ handleAllocError(layout) })
}

/**
 * Allocates an `RcInner<T>` with sufficient space for
 * a possibly-unsized inner value where the value has the layout provided,
 * returning an error if allocation fails.
 *
 * The function `memToRcInner` is called with the data pointer
 * and must return back a (potentially fat)-pointer for the `RcInner<T>`.
 */
public fun <T> Rc.Companion.tryAllocateForLayout(valueLayout: Layout, allocate: (Layout) -> Result<NonNull, AllocError>, memToRcInner: (MutPtr) -> MutPtr): Result<MutPtr, AllocError> {
    val (layout, dataOffset) = rcInnerLayoutAndOffsetForValueLayout(valueLayout)
    // Allocate for the layout.
    val ptr =
        when (val tryResult = allocate(layout)) {
            is Result.Ok -> tryResult.value
            is Result.Err -> return Result.Err(tryResult.value)
        }
    // Initialize the RcInner
    val inner = memToRcInner(ptr.asNonNullPtr().asPtr())

    // ignore-tidy-undocumented-unchecked
    @Suppress("UNCHECKED_CAST")
    val emptyValue = null as T
    RcInnerSlotTable.put(
        RcSlotEntry(
            baseAddr = inner.rawAddress,
            allocLayout = layout,
            dataOffset = dataOffset,
            inner = RcInner(strong = Cell.new(Usize.ONE), weak = Cell.new(Usize.ONE), value = emptyValue),
            typeLayout = UnresolvedTypeLayout(),
        ),
    )
    return Result.Ok(inner)
}

/**
 * Allocates an `RcInner<[T]>` with the given length.
 */
public fun <T> Rc.Companion.allocateForSlice(len: Usize, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): MutPtr {
    // ignore-tidy-undocumented-unchecked
    val ptr = Rc.allocateForLayout(Layout.array<T>(len, typeLayoutT = typeLayoutT).unwrap(), { layout -> Global().allocate(layout) }, { mem -> mutPtrFromRustCast(mem.cast().castSlice(len)) })
    RcInnerSlotTable.withLock {
        RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress)?.sliceLen = len
    }
    return ptr
}

/**
 * Copy elements from slice into newly allocated `Rc<[T]>`
 *
 * Unsafe because the caller must either take ownership, bind `T: Copy` or
 * bind `T: TrivialClone`.
 */
public fun <T> Rc.Companion.copyFromSlice(v: List<T>): Rc<List<T>, Global> {
    // ignore-tidy-undocumented-unchecked
    return run {
        val ptr = Rc.allocateForSlice<T>(v.size.toUsize())
        val copied = v.toList()
        RcInnerSlotTable.withLock {
            @Suppress("UNCHECKED_CAST")
            (RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress) as RcSlotEntry<List<T>>?)?.inner?.value = copied
        }
        Rc.fromPtr(ptr)
    }
}

/**
 * Constructs an `Rc<[T]>` from an iterator known to be of a certain size.
 *
 * Behavior is undefined should the size be wrong.
 */
public fun <T> Rc.Companion.fromIterExact(iter: Iterator<T>, len: Usize): Rc<List<T>, Global> {
    // Panic guard while cloning T elements.
    val items = ArrayList<T>(len.toIndex())
    for (item in iter) {
        if (items.size.toUsize() >= len) break
        items.add(item)
    }
    val ptr = Rc.allocateForSlice<T>(items.size.toUsize())
    RcInnerSlotTable.withLock {
        @Suppress("UNCHECKED_CAST")
        (RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress) as RcSlotEntry<List<T>>?)?.inner?.value = items.toList()
    }
    return Rc.fromPtr(ptr)
}

/**
 * Allocates an `RcInner<[T]>` with the given length.
 */
public fun <T, A : Allocator> Rc.Companion.allocateForSliceIn(len: Usize, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): MutPtr {
    // ignore-tidy-undocumented-unchecked
    val ptr = Rc.allocateForLayout(Layout.array<T>(len, typeLayoutT = typeLayoutT).unwrap(), { layout -> alloc.allocate(layout) }, { mem -> mutPtrFromRustCast(mem.cast().castSlice(len)) })
    RcInnerSlotTable.withLock {
        RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress)?.sliceLen = len
    }
    return ptr
}

/**
 * Specialization trait used for `From<[T]>`.
 */
public interface RcFromSlice<T, SelfType> {
    public fun fromSlice(slice: List<T>): SelfType
}

public fun <T> rcFromSliceFromSliceRcTSlice(v: List<T>): Rc<List<T>, Global> {
    // ignore-tidy-undocumented-unchecked
    return Rc.fromIterExact(v.iterator(), v.size.toUsize())
}

/**
 * Creates a new `Rc<T>`, with the `Default` value for `T`.
 *
 * # Examples
 *
 * ```kotlin
 * val x: Int = 0
 * check(x == 0)
 * ```
 */
public fun <T> defaultRcT(defaultTFn: () -> T): Rc<T, Global> {
    // ignore-tidy-undocumented-unchecked
    return Rc.new(defaultTFn())
}

/**
 * Creates an empty `String` inside an `Rc`.
 *
 * This may or may not share an allocation with other Rcs on the same thread.
 */
public fun defaultRcString(): Rc<String, Global> = Rc.new("")

/**
 * Creates an empty `[T]` inside an `Rc`.
 *
 * This may or may not share an allocation with other Rcs on the same thread.
 */
public fun <T> defaultRcTSlice(): Rc<List<T>, Global> {
    val arr: List<T> = listOf()
    return Rc.copyFromSlice(arr)
}

public fun <T> defaultPinRcT(defaultTFn: () -> T): Pin<Rc<T, Global>> {
    // SAFETY: We own and create the pinned pointer.
    return Pin.newUnchecked(Rc.new(defaultTFn()))
}

public interface RcEqIdent<T, A : Allocator> {
    public fun eq(other: Rc<T, A>): Boolean

    public fun ne(other: Rc<T, A>): Boolean
}

// Note to allow specializing on `Eq` even though `Eq` has a method.
public interface MarkerEq

/**
 * Converts a generic type `T` into an `Rc<T>`
 *
 * The conversion allocates on the heap and moves `t`
 * from the stack into it.
 *
 * # Example
 * ```kotlin
 * val x = 5
 * val rc = 5
 * check(Rc.from(x) == rc)
 * ```
 */
public fun <T> fromRcT(t: T): Rc<T, Global> = Rc.new(t)

/**
 * Converts a [`[T; N]`](prim@array) into an `Rc<[T]>`.
 *
 * The conversion moves the array into a newly allocated `Rc`.
 *
 * # Example
 *
 * ```kotlin
 * val original: IntArray = intArrayOf(1, 2, 3)
 * val shared: List<Int> = Rc.from(original)
 * check(listOf(1, 2, 3) == shared)
 * ```
 */
public fun <T> fromRcTSlice(v: List<T>, n: Usize = Usize.ZERO): Rc<List<T>, Global> = Rc.copyFromSlice(v)

/**
 * Allocates a reference-counted slice and fills it by cloning `v`s items.
 *
 * # Example
 *
 * ```kotlin
 * val original: List<Int> = listOf(1, 2, 3)
 * val shared: List<Int> = Rc.from(original)
 * check(listOf(1, 2, 3) == shared)
 * ```
 */
public fun <T> fromRcTSlice(v: List<T>): Rc<List<T>, Global> = Rc.copyFromSlice(v)

/**
 * Allocates a reference-counted slice and fills it by cloning `v`s items.
 *
 * # Example
 *
 * ```kotlin
 * var original = mutableListOf(1, 2, 3)
 * val original1: MutableList<Int> = original
 * val shared: List<Int> = Rc.from(original1)
 * check(listOf(1, 2, 3) == shared)
 * ```
 */
@kotlin.jvm.JvmName("fromRcTSliceMut")
public fun <T> fromRcTSlice(v: MutableList<T>): Rc<List<T>, Global> = Rc.copyFromSlice(v.toList())

/**
 * Allocates a reference-counted string slice and copies `v` into it.
 *
 * # Example
 *
 * ```kotlin
 * val shared: String = Rc.from("statue")
 * check("statue" == shared)
 * ```
 */
public fun fromRcString(v: String): Rc<String, Global> = Rc.new(v)

/**
 * Allocates a reference-counted slice and moves `v`s items into it.
 *
 * # Example
 *
 * ```kotlin
 * val unique: List<Int> = mutableListOf(1, 2, 3)
 * val shared: List<Int> = Rc.from(unique)
 * check(listOf(1, 2, 3) == shared)
 * ```
 */
@Suppress("UNCHECKED_CAST")
public fun <T, A : AllocatorNightly> fromRcTSliceA(v: Vec<T, A>): Rc<List<T>, A> {
    // ignore-tidy-undocumented-unchecked
    val items = v.asSlice().toList()
    val elemLayout = v.elemLayout
    val parts = v.intoRawPartsWithAllocator()
    val vecPtr = parts[0] as MutPtr
    val len = parts[1] as Usize
    val cap = parts[2] as Usize
    val alloc = parts[3] as A
    val rcPtr = Rc.allocateForSliceIn<T, A>(len, alloc)
    RcInnerSlotTable.withLock {
        (RcInnerSlotTable.getUnlocked<Any?>(rcPtr.rawAddress) as RcSlotEntry<List<T>>?)?.inner?.value = items
    }
    Vec.fromRawPartsIn<T, A>(vecPtr, Usize.ZERO, cap, alloc, elemLayout).drop()
    return Rc.fromPtrIn(rcPtr, alloc)
}

/**
 * Creates a reference-counted pointer from a clone-on-write pointer by
 * copying its content.
 *
 * # Example
 *
 * ```kotlin
 * val cow: String = "eggplant"
 * val shared: String = Rc.from(cow)
 * check("eggplant" == shared)
 * ```
 */
@Suppress("UNCHECKED_CAST")
public fun <Owned, B> fromRcB(cow: Cow<B, Owned>): Rc<B, Global> where B : ToOwned<Owned> =
    when (cow) {
        is Cow.Borrowed -> Rc.new(cow.value)
        is Cow.Owned ->
            when (val owned = cow.value) {
                is Vec<*, *> -> Rc.copyFromSlice(owned.asSlice()) as Rc<B, Global>
                else -> Rc.new(owned as B)
            }
    }

/**
 * Converts a reference-counted string slice into a byte slice.
 *
 * # Example
 *
 * ```kotlin
 * val string: String = Rc.from("eggplant")
 * val bytes: List<UByte> = Rc.from(string)
 * check("eggplant".encodeToByteArray().map { it.toUByte() } == bytes)
 * ```
 */
public fun fromRcUByteSlice(rc: Rc<String, Global>): Rc<List<UByte>, Global> =
    Rc.copyFromSlice(rc.deref().encodeToByteArray().map { it.toUByte() })

public fun <T, A : Allocator> tryFromRcTArraynA(boxedSlice: Rc<List<T>, A>, n: Usize = Usize.ZERO): Result<Rc<List<T>, A>, Rc<List<T>, A>> =
    if (boxedSlice.deref().size.toUsize() == n) {
        val (ptr, alloc) = Rc.intoInnerWithAllocator(boxedSlice)
        // ignore-tidy-undocumented-unchecked
        Result.Ok(Rc.fromInnerIn(ptr.cast(), alloc))
    } else {
        Result.Err(boxedSlice)
    }

/**
 * Takes each element in the `Iterator` and collects it into an `Rc<[T]>`.
 *
 * # Performance characteristics
 *
 * ## The general case
 *
 * In the general case, collecting into `Rc<[T]>` is done by first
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
 * // A second allocation for `Rc<[T]>` happens here.
 * ```
 *
 * This will allocate as many times as needed for constructing the `List<T>`
 * and then it will allocate once for turning the `List<T>` into the `Rc<[T]>`.
 *
 * ## Iterators of known length
 *
 * When your `Iterator` implements `TrustedLen` and is of an exact size,
 * a single allocation will be made for the `Rc<[T]>`. For example:
 *
 * ```kotlin
 * val evens: List<UByte> = (0 until 10).toMutableList()
 * // Just a single allocation happens here.
 * ```
 */
public fun <T, I : Iterable<T>> fromIteratorFromIterRcTSlice(iter: I): Rc<List<T>, Global> = iter.iterator().toRcSlice()

/**
 * Specialization trait used for collecting into `Rc<[T]>`.
 */
public interface ToRcSlice<T> : Iterator<T> {
    public fun toRcSlice(): Rc<List<T>, Global>
}

public fun <T, I : Iterator<T>> I.toRcSlice(): Rc<List<T>, Global> = Rc.copyFromSlice(this.asSequence().toList())

public fun <T, I : Iterator<T>> I.toRcSliceT(): Rc<List<T>, Global> = this.toRcSlice()

/**
 * `Weak` is a version of [Rc] that holds a non-owning reference to the
 * managed allocation.
 *
 * The allocation is accessed by calling [upgrade] on the `Weak`
 * pointer, which returns an <code>[Option]<[Rc]\<T>></code>.
 *
 * Since a `Weak` reference does not count towards ownership, it will not
 * prevent the value stored in the allocation from being dropped, and `Weak` itself makes no
 * guarantees about the value still being present. Thus it may return [None]
 * when [upgrade]d. Note however that a `Weak` reference *does* prevent the allocation
 * itself (the backing store) from being deallocated.
 *
 * A `Weak` pointer is useful for keeping a temporary reference to the allocation
 * managed by [Rc] without preventing its inner value from being dropped. It is also used to
 * prevent circular references between [Rc] pointers, since mutual owning references
 * would never allow either [Rc] to be dropped. For example, a tree could
 * have strong [Rc] pointers from parent nodes to children, and `Weak`
 * pointers from children back to their parents.
 *
 * The typical way to obtain a `Weak` pointer is to call [Rc.downgrade].
 *
 * [upgrade]: Weak.upgrade
 */
public open class Weak<T, A : Allocator> internal constructor(
    ptrCtorArg: NonNull,
    public var alloc: A,
) : UseCloned<Weak<T, A>>,
    Drop,
    KmForgettableResource {
    // This is a `NonNull` to allow optimizing the size of this type in enums,
    // but it is not necessarily a valid pointer.
    // `Weak.new` sets this to `Int.MAX` so that it doesn’t need
    // to allocate space on the heap. That's not a value a real pointer
    // will ever have because RcInner has alignment at least 2.
    public var ptr: NonNull = ptrCtorArg
        internal set

    internal val handleState: RcHandleState<A> =
        RcHandleState(
            baseAddr = ptrCtorArg.rawAddress,
            alloc = alloc,
            kind = RcHandleKind.WEAK,
            armed = !isDangling(ptrCtorArg.asPtr().asConstPtr()) && ptrCtorArg.rawAddress != 0L,
        )

    private val cleaner: KmResourceCleaner =
        handleState.let { state ->
            kmRegisterResourceCleaner(this) { state.release() }
        }

    public override fun close() {
        this.drop()
    }

    public override fun disarmCleaner() {
        this.handleState.armed = false
        this.cleaner.disarm()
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
     * val weak = Rc.downgrade(strong)
     * // Both point to the same object
     * check(ptr.eq(strong, weak.asPtr()))
     * // The strong here keeps it alive, so we can still access the object.
     * check("hello" == weak.asPtr())
     * (strong).let { }
     * // But not any more. We can do weak.asPtr(), but accessing the pointer would lead to
     * // undefined behavior.
     * // assertEq("hello", unchecked ( &*weak.asPtr() ));
     * ```
     *
     * [nullVal]: ptr.nullVal
     */
    public open fun asPtr(): ConstPtr {
        val ptr: MutPtr = this.ptr.asPtr()
        return if (isDangling(ptr.asConstPtr())) {
            // If the pointer is dangling, we return the sentinel directly. This cannot be
            // a valid payload address, as the payload is at least as aligned as RcInner (Int).
            ConstPtr(ptr.rawAddress, ptr.rawMeta)
        } else {
            val entry = RcInnerSlotTable.get<T>(ptr.rawAddress)
            if (entry != null) {
                ConstPtr(entry.dataAddr(), ptr.rawMeta)
            } else {
                ConstPtr(ptr.rawAddress + RC_HEADER_BYTES.toLong(), ptr.rawMeta)
            }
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
     * import std.rc.Weak
     *
     * @feature(allocatorExt)
     * public fun doctestEntry() {
     *     val strong = Rc.newIn("hello".toOwned(), System)
     *     val weak = Rc.downgrade(strong)
     *     val (raw, alloc) = weak.intoRawWithAllocator()
     *     check(1 == Rc.weakCount(strong))
     *     check("hello" == raw)
     *     (Weak.fromRawIn(raw, alloc)).let { }
     *     check(0 == Rc.weakCount(strong))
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
     * Attempts to upgrade the `Weak` pointer to an [Rc], delaying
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
     * val weakFive = Rc.downgrade(five)
     * val strongFive: Rc? = weakFive.upgrade()
     * check(strongFive != null)
     * // Destroy all strong pointers.
     * (strongFive).let { }
     * (five).let { }
     * check(weakFive.upgrade() == null)
     * ```
     */
    public open fun upgrade(): Rc<T, A>? {
        if (isDangling(this.ptr.asPtr().asConstPtr())) {
            return null
        }
        val upgraded =
            RcInnerSlotTable.withLock {
                val slot = RcInnerSlotTable.getUnlocked<T>(this.ptr.rawAddress) ?: return@withLock false
                if (slot.inner.strong() == Usize.ZERO) {
                    false
                } else {
                    slot.inner.incStrong()
                    slot.syncCountsToNative()
                    true
                }
            }
        return if (upgraded) {
            Rc.fromInnerIn(this.ptr, kmCloneAlloc(this.alloc))
        } else {
            val inner = this.inner() ?: return null
            if (inner.strong() == Usize.ZERO) {
                null
            } else {
                inner.incStrong()
                Rc.fromInnerIn(this.ptr, kmCloneAlloc(this.alloc))
            }
        }
    }

    /**
     * Gets the number of strong (`Rc`) pointers pointing to this allocation.
     *
     * If `self` was created using [Weak.new], this will return 0.
     */
    public open fun strongCount(): Usize =
        when (val matchVal = this.inner()) {
            null -> {
                Usize.ZERO
            }
            else -> {
                matchVal.strong()
            }
        }

    /**
     * Gets the number of `Weak` pointers pointing to this allocation.
     *
     * If no strong pointers remain, this will return zero.
     */
    public open fun weakCount(): Usize =
        when (val matchVal = this.inner()) {
            null -> {
                Usize.ZERO
            }
            else -> {
                if (matchVal.strong() > Usize.ZERO) {
                    matchVal.weak() - Usize.ONE
                    // subtract the implicit weak ptr
                } else {
                    Usize.ZERO
                }
            }
        }

    /**
     * Returns `None` when the pointer is dangling and there is no allocated `RcInner`,
     * (i.e., when this `Weak` was created by `Weak.new`).
     */
    public open fun inner(): WeakInner? =
        if (isDangling(this.ptr.asPtr().asConstPtr())) {
            null
        } else {
            val slot = RcInnerSlotTable.get<T>(this.ptr.rawAddress)
            if (slot != null) {
                WeakInner(strong = slot.inner.strong, weak = slot.inner.weak)
            } else {
                null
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
     * val first = Rc.downgrade(firstRc)
     * val second = Rc.downgrade(firstRc)
     * check(first.ptrEq(second))
     * val thirdRc = 5
     * val third = Rc.downgrade(thirdRc)
     * check(!first.ptrEq(third))
     * ```
     *
     * Comparing `Weak.new`.
     *
     * ```kotlin
     * import std.rc.Weak
     *
     * val first = Weak.new()
     * val second = Weak.new()
     * check(first.ptrEq(second))
     * val thirdRc = Rc.new(Unit)
     * val third = Rc.downgrade(thirdRc)
     * check(!first.ptrEq(third))
     * ```
     */
    public open fun ptrEq(other: Weak<T, A>): Boolean = addrEq(this.ptr.asPtr().asConstPtr(), other.ptr.asPtr().asConstPtr())

    /**
     * Drops the `Weak` pointer.
     *
     * # Examples
     *
     * ```kotlin
     * import std.rc.Weak
     *
     * open class Foo {
     *     public open fun drop() {
     *         println("dropped!")
     *     }
     * }
     * val foo = Foo()
     * val weakFoo = Rc.downgrade(foo)
     * val otherWeakFoo = Weak.clone(weakFoo)
     * (weakFoo).let { }
     * // Doesn't print anything
     * (foo).let { }
     * // Prints "dropped!"
     * check(otherWeakFoo.upgrade() == null)
     * ```
     */
    public override fun drop() {
        if (!this.handleState.armed) return
        this.disarmCleaner()
        releaseWeakRef(this.ptr.rawAddress, this.alloc)
    }

    /**
     * Makes a clone of the `Weak` pointer that points to the same allocation.
     *
     * # Examples
     *
     * ```kotlin
     * import std.rc.Weak
     *
     * val weakFive = Rc.downgrade(5)
     * Weak.clone(weakFive)
     * ```
     */
    public override fun clone(): Weak<T, A> {
        if (!isDangling(this.ptr.asPtr().asConstPtr())) {
            RcInnerSlotTable.withLock {
                val slot = RcInnerSlotTable.getUnlocked<T>(this.ptr.rawAddress)
                if (slot != null) {
                    slot.inner.incWeak()
                    slot.syncCountsToNative()
                }
            }
        }
        return Weak(ptr = this.ptr, alloc = kmCloneAlloc(this.alloc))
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append("(Weak)")
            Result.Ok(Unit)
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
         * Constructs a new `Weak<T>`, without allocating any memory, technically in the provided
         * allocator.
         * Calling [upgrade] on the return value always gives [None].
         *
         * [upgrade]: Weak.upgrade
         *
         * # Examples
         *
         * ```kotlin
         * import std.rc.Weak
         *
         * val empty: Weak<Long> = Weak.new()
         * check(empty.upgrade() == null)
         * ```
         */
        public fun <T, A : Allocator> newIn(alloc: A): Weak<T, A> = Weak(ptr = NonNull.withoutProvenance(NonZeroUsize(Usize.MAX)), alloc = alloc)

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
         * weak reference, and `ptr` must point to a block of memory allocated by `alloc`.
         *
         * It is allowed for the strong count to be 0 at the time of calling this. Nevertheless, this
         * takes ownership of one weak reference currently represented as a raw pointer (the weak
         * count is not modified by this operation) and therefore it must be paired with a previous
         * call to [intoRaw].
         *
         * # Examples
         *
         * ```kotlin
         * import std.rc.Weak
         *
         * val strong = "hello".toOwned()
         * val raw1 = Rc.downgrade(strong).intoRaw()
         * val raw2 = Rc.downgrade(strong).intoRaw()
         * check(2 == Rc.weakCount(strong))
         * check("hello" == Weak.fromRaw(raw1).upgrade().unwrap())
         * check(1 == Rc.weakCount(strong))
         * (strong).let { }
         * // Decrement the last weak count.
         * check(Weak.fromRaw(raw2).upgrade() == null)
         * ```
         *
         * [intoRaw]: Weak.intoRaw
         * [upgrade]: Weak.upgrade
         * [new]: Weak.new
         */
        public fun <T, A : Allocator> fromRawIn(ptr: ConstPtr, alloc: A): Weak<T, A> {
            // See Weak.asPtr for context on how the input pointer is derived.
            val ptr1 =
                if (isDangling(ptr)) {
                    // This is a dangling Weak.
                    MutPtr(ptr.rawAddress, ptr.rawMeta)
                } else {
                    MutPtr(RcInnerSlotTable.resolveBaseAddr(ptr), ptr.rawMeta)
                }
            // SAFETY: we now have recovered the original Weak pointer, so can create the Weak.
            return Weak(ptr = NonNull.newUnchecked(ptr1), alloc = alloc)
        }
    }
}

// SAFETY: `Weak.clone` doesn't access any `Cell`s which could contain the `Weak` being cloned.

/**
 * Constructs a new `Weak<T>`, without allocating any memory.
 * Calling [upgrade] on the return value always gives [None].
 *
 * [upgrade]: Weak.upgrade
 *
 * # Examples
 *
 * ```kotlin
 * import std.rc.Weak
 *
 * val empty: Weak<Long> = Weak.new()
 * check(empty.upgrade() == null)
 * ```
 */
public fun <T> Weak.Companion.new(): Weak<T, Global> = Weak(ptr = NonNull.withoutProvenance(NonZeroUsize(Usize.MAX)), alloc = Global())

public fun isDangling(ptr: ConstPtr): Boolean = ptr.rawAddress == RC_DANGLING_ADDR

/**
 * Helper type to allow accessing the reference counts without
 * making any assertions about the data field.
 */
public open class WeakInner internal constructor(
    weakCtorArg: Cell<Usize>,
    strongCtorArg: Cell<Usize>,
) : RcInnerPtr {
    public var weak: Cell<Usize> = weakCtorArg
        internal set

    public var strong: Cell<Usize> = strongCtorArg
        internal set

    public override fun weakRef(): Cell<Usize> = this.weak

    public override fun strongRef(): Cell<Usize> = this.strong

    public companion object {
        public operator fun invoke(
            weak: Cell<Usize>,
            strong: Cell<Usize>,
        ): WeakInner =
            WeakInner(
                weakCtorArg = weak,
                strongCtorArg = strong,
            )
    }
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
 * weak reference, and `ptr` must point to a block of memory allocated by the global allocator.
 *
 * It is allowed for the strong count to be 0 at the time of calling this. Nevertheless, this
 * takes ownership of one weak reference currently represented as a raw pointer (the weak
 * count is not modified by this operation) and therefore it must be paired with a previous
 * call to [intoRaw].
 *
 * # Examples
 *
 * ```kotlin
 * import std.rc.Weak
 *
 * val strong = "hello".toOwned()
 * val raw1 = Rc.downgrade(strong).intoRaw()
 * val raw2 = Rc.downgrade(strong).intoRaw()
 * check(2 == Rc.weakCount(strong))
 * check("hello" == Weak.fromRaw(raw1).upgrade().unwrap())
 * check(1 == Rc.weakCount(strong))
 * (strong).let { }
 * // Decrement the last weak count.
 * check(Weak.fromRaw(raw2).upgrade() == null)
 * ```
 *
 * [intoRaw]: Weak.intoRaw
 * [upgrade]: Weak.upgrade
 * [new]: Weak.new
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
 * import std.rc.Weak
 *
 * val strong = "hello".toOwned()
 * val weak = Rc.downgrade(strong)
 * val raw = weak.intoRaw()
 * check(1 == Rc.weakCount(strong))
 * check("hello" == raw)
 * (Weak.fromRaw(raw)).let { }
 * check(0 == Rc.weakCount(strong))
 * ```
 *
 * [fromRaw]: Weak.fromRaw
 * [asPtr]: Weak.asPtr
 */
public fun <T> Weak<T, Global>.intoRaw(): ConstPtr = this.intoRawWithAllocator().first

/**
 * Constructs a new `Weak<T>`, without allocating any memory.
 * Calling [upgrade] on the return value always gives [None].
 *
 * [upgrade]: Weak.upgrade
 *
 * # Examples
 *
 * ```kotlin
 * import std.rc.Weak
 *
 * val empty: Weak<Long> = Default.default()
 * check(empty.upgrade() == null)
 * ```
 */
public fun <T> defaultWeakT(): Weak<T, Global> = Weak.new()

// NOTE: If you mem.forget Rcs (or Weaks), drop is skipped and the ref-count
// is not decremented, meaning the ref-count can overflow, and then you can
// free the allocation while outstanding Rcs (or Weaks) exist, which would be
// unsound. We abort because this is such a degenerate scenario that we don't
// care about what happens -- no real program should ever experience this.
//
// This should have negligible overhead since you don't actually need to
// clone these much in Rust thanks to ownership and move-semantics.
public interface RcInnerPtr {
    public fun weakRef(): Cell<Usize>

    public fun strongRef(): Cell<Usize>

    public fun strong(): Usize = this.strongRef().get()

    public fun incStrong() {
        val strong = this.strong()
        // We insert an `assume` here to hint LLVM at an otherwise
        // missed optimization.
        // SAFETY: The reference count will never be zero when this is
        // called.
        run {
            assertUnchecked(strong != Usize.ZERO)
        }
        val strong1 = strong + Usize.ONE
        this.strongRef().set(strong1)
        // We want to abort on overflow instead of dropping the value.
        // Checking for overflow after the store instead of before
        // allows for slightly better code generation.
        if (strong1 == Usize.ZERO) {
            kmAbort()
        }
    }

    public fun decStrong() {
        this.strongRef().set(this.strong() - Usize.ONE)
    }

    public fun weak(): Usize = this.weakRef().get()

    public fun incWeak() {
        val weak = this.weak()
        // We insert an `assume` here to hint LLVM at an otherwise
        // missed optimization.
        // SAFETY: The reference count will never be zero when this is
        // called.
        run {
            assertUnchecked(weak != Usize.ZERO)
        }
        val weak1 = weak + Usize.ONE
        this.weakRef().set(weak1)
        // We want to abort on overflow instead of dropping the value.
        // Checking for overflow after the store instead of before
        // allows for slightly better code generation.
        if (weak1 == Usize.ZERO) {
            kmAbort()
        }
    }

    public fun decWeak() {
        this.weakRef().set(this.weak() - Usize.ONE)
    }
}

/**
 * Gets the offset within an `RcInner` for the payload behind a pointer.
 *
 * # Safety
 *
 * The pointer must point to (and have valid metadata for) a previously
 * valid instance of T, but the T is allowed to be dropped.
 */
public fun dataOffset(ptr: ConstPtr): Usize {
    // Align the unsized value to the end of the RcInner.
    // Because RcInner is repr(C), it will always be the last field in memory.
    // SAFETY: since the only unsized types possible are slices, trait objects,
    // and extern types, the input safety requirement is currently enough to
    // satisfy the requirements of Alignment.ofValRaw; this is an implementation
    // detail of the language that must not be relied upon outside of std.
    return dataOffsetAlignment(Alignment.ofValRaw(ptr))
}

public fun dataOffsetAlignment(alignment: Alignment): Usize = RC_HEADER_LAYOUT.size() + RC_HEADER_LAYOUT.paddingNeededFor(alignment)

/**
 * A uniquely owned [Rc].
 *
 * This represents an `Rc` that is known to be uniquely owned -- that is, have exactly one strong
 * reference. Multiple weak pointers can be created, but attempts to upgrade those to strong
 * references will fail unless the `UniqueRc` they point to has been converted into a regular `Rc`.
 *
 * Because they are uniquely owned, the contents of a `UniqueRc` can be freely mutated. A common
 * use case is to have an object be mutable during its initialization phase but then have it become
 * immutable and converted to a normal `Rc`.
 *
 * This can be used as a flexible way to create cyclic data structures, as in the example below.
 *
 * ```kotlin
 * import std.rc.UniqueRc
 * import std.rc.Weak
 *
 * @feature(uniqueRcArc)
 * public fun doctestEntry() {
 *     open class Gadget(public var me: Weak<Gadget>)
 *     fun createGadget(): Gadget? {
 *         var rc = UniqueRc.new(Gadget(me = Weak.new()))
 *         rc.me = UniqueRc.downgrade(rc)
 *         return UniqueRc.intoRc(rc)
 *     }
 *     createGadget()!!
 * }
 * ```
 *
 * An advantage of using `UniqueRc` over [Rc.newCyclic] to build cyclic data structures is that
 * [Rc.newCyclic]s `dataFn` parameter cannot be async or return a [Result]. As shown in the
 * previous example, `UniqueRc` allows for more flexibility in the construction of cyclic data,
 * including fallible or async constructors.
 */
public open class UniqueRc<T, A : Allocator> internal constructor(
    ptrCtorArg: NonNull,
    // Define the ownership of `RcInner<T>` for drop-check
    public var marker: Unit,
    // Invariance is necessary for soundness: once other `Weak`
    // references exist, we already have a form of shared mutability!
    public var marker2: Unit,
    public var alloc: A,
) : DerefMut<T>,
    PinSafePointer,
    DerefPure,
    BorrowMut<T>,
    AsRef<T>,
    AsMut<T>,
    Drop,
    KmForgettableResource {
    public var ptr: NonNull = ptrCtorArg
        internal set

    internal val handleState: RcHandleState<A> =
        RcHandleState(
            baseAddr = ptrCtorArg.rawAddress,
            alloc = alloc,
            kind = RcHandleKind.UNIQUE,
            armed = ptrCtorArg.rawAddress != 0L && ptrCtorArg.rawAddress != RC_DANGLING_ADDR,
        )

    private val cleaner: KmResourceCleaner =
        handleState.let { state ->
            kmRegisterResourceCleaner(this) { state.release() }
        }

    public override fun close() {
        this.drop()
    }

    public override fun disarmCleaner() {
        this.handleState.armed = false
        this.cleaner.disarm()
    }

    // @unstable(feature = "uniqueRcArc", issue = "112566")

    // @unstable(feature = "uniqueRcArc", issue = "112566")

    // Not necessary for correctness since `UniqueRc` contains `NonNull`,
    // but having an explicit negative impl is nice for documentation purposes
    // and results in nicer error messages.

    // Not necessary for correctness since `UniqueRc` contains `NonNull`,
    // but having an explicit negative impl is nice for documentation purposes
    // and results in nicer error messages.

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.deref().toString())
            Result.Ok(Unit)
        }

    public open fun fmtDebug(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.deref().toString())
            Result.Ok(Unit)
        }

    public open fun fmtPointer(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(UniqueRc.asPtr(this).toString())
            Result.Ok(Unit)
        }

    public override fun borrow(): T = this.deref()

    public override fun borrowMut(): T = this.derefMut()

    public override fun asRef(): T = this.deref()

    public override fun asMut(): T = this.derefMut()

    /**
     * Equality for two `UniqueRc`s.
     *
     * Two `UniqueRc`s are equal if their inner values are equal.
     *
     * # Examples
     *
     * ```kotlin
     * import std.rc.UniqueRc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueRc.new(5)
     *     check(five == UniqueRc.new(5))
     * }
     * ```
     */
    public open fun eq(other: UniqueRc<T, A>): Boolean = this.deref() == other.deref()

    /**
     * Inequality for two `UniqueRc`s.
     *
     * Two `UniqueRc`s are not equal if their inner values are not equal.
     *
     * # Examples
     *
     * ```kotlin
     * import std.rc.UniqueRc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueRc.new(5)
     *     check(five != UniqueRc.new(6))
     * }
     * ```
     */
    public open fun ne(other: UniqueRc<T, A>): Boolean = this.deref() != other.deref()

    /**
     * Partial comparison for two `UniqueRc`s.
     *
     * The two are compared by calling `partialCmp()` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.cmp.Ordering
     * import std.rc.UniqueRc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueRc.new(5)
     *     check(Ordering.Less == five.partialCmp(UniqueRc.new(6)))
     * }
     * ```
     */
    public open fun partialCmp(other: UniqueRc<T, A>): Ordering? =
        kmPartialCompareValues(this.deref(), other.deref())?.let(::rcOrderingFromCmpInt)

    /**
     * Less-than comparison for two `UniqueRc`s.
     *
     * The two are compared by calling `<` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.rc.UniqueRc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueRc.new(5)
     *     check(five < UniqueRc.new(6))
     * }
     * ```
     */
    public open fun lt(other: UniqueRc<T, A>): Boolean = this.partialCmp(other) == Ordering.Less

    /**
     * Less than or equal to' comparison for two `UniqueRc`s.
     *
     * The two are compared by calling `<=` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.rc.UniqueRc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueRc.new(5)
     *     check(five <= UniqueRc.new(5))
     * }
     * ```
     */
    public open fun le(other: UniqueRc<T, A>): Boolean =
        when (this.partialCmp(other)) {
            Ordering.Less, Ordering.Equal -> true
            else -> false
        }

    /**
     * Greater-than comparison for two `UniqueRc`s.
     *
     * The two are compared by calling `>` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.rc.UniqueRc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueRc.new(5)
     *     check(five > UniqueRc.new(4))
     * }
     * ```
     */
    public open fun gt(other: UniqueRc<T, A>): Boolean = this.partialCmp(other) == Ordering.Greater

    /**
     * Greater than or equal to' comparison for two `UniqueRc`s.
     *
     * The two are compared by calling `>=` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.rc.UniqueRc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueRc.new(5)
     *     check(five >= UniqueRc.new(5))
     * }
     * ```
     */
    public open fun ge(other: UniqueRc<T, A>): Boolean =
        when (this.partialCmp(other)) {
            Ordering.Greater, Ordering.Equal -> true
            else -> false
        }

    /**
     * Comparison for two `UniqueRc`s.
     *
     * The two are compared by calling `cmp()` on their inner values.
     *
     * # Examples
     *
     * ```kotlin
     * import std.cmp.Ordering
     * import std.rc.UniqueRc
     *
     * @feature(uniqueRcArc)
     * public fun doctestEntry() {
     *     val five = UniqueRc.new(5)
     *     check(Ordering.Less == five.cmp(UniqueRc.new(6)))
     * }
     * ```
     */
    public open fun cmp(other: UniqueRc<T, A>): Ordering =
        rcOrderingFromCmpInt(kmCompareValues(this.deref(), other.deref()))

    public override fun equals(other: Any?): Boolean =
        other is UniqueRc<*, *> && this.deref() == other.deref()

    public override fun hashCode(): Int = this.deref()?.hashCode() ?: 0

    public open fun inner(): RcInner<T> {
        // SAFETY: while this UniqueRc is alive we're guaranteed that the inner pointer is valid.
        val entry = RcInnerSlotTable.get<T>(this.ptr.rawAddress)
        if (entry != null) {
            return entry.inner
        }
        return this.ptr.asRef(NativeHandleTypeLayout("RcInner"))
    }

    public override fun deref(): T {
        // SAFETY: This pointer was allocated at creation time so we know it is valid.
        val entry = RcInnerSlotTable.get<T>(this.ptr.rawAddress)
        if (entry != null) {
            if (entry.typeLayout !is UnresolvedTypeLayout && entry.allocLayout.size() > RC_HEADER_BYTES.toUsize()) {
                return entry.typeLayout.readNative(entry.dataAddr())
            }
            return entry.inner.value
        }
        return this.ptr.asRef<RcInner<T>>(NativeHandleTypeLayout("RcInner")).value
    }

    public override fun derefMut(): T {
        // SAFETY: This pointer was allocated at creation time so we know it is valid. We know we
        // have unique ownership and therefore it's safe to make a mutable reference because
        // `UniqueRc` owns the only strong reference to itself.
        return this.deref()
    }

    public override fun drop() {
        // ignore-tidy-undocumented-unchecked
        if (!this.handleState.armed) return
        this.disarmCleaner()
        releaseUniqueRef(this.ptr.rawAddress, this.alloc)
    }

    public companion object {
        public operator fun <T, A : Allocator> invoke(
            ptr: NonNull,
            marker: Unit,
            marker2: Unit,
            alloc: A,
        ): UniqueRc<T, A> =
            UniqueRc<T, A>(
                ptrCtorArg = ptr,
                marker = marker,
                marker2 = marker2,
                alloc = alloc,
            )

        // @unstable(feature = "allocatorApi", issue = "163177")

        /**
         * Creates a new `UniqueRc` in the provided allocator.
         *
         * Weak references to this `UniqueRc` can be created with [UniqueRc.downgrade]. Upgrading
         * these weak references will fail before the `UniqueRc` has been converted into an [Rc].
         * After converting the `UniqueRc` into an [Rc], any weak references created beforehand will
         * point to the new [Rc].
         */
        public fun <T, A : Allocator> newIn(value: T, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): UniqueRc<T, A> =
            when (val res = UniqueRc.tryNewIn(value, alloc, typeLayoutT)) {
                is Result.Ok -> res.value
                is Result.Err -> handleAllocError(RC_HEADER_LAYOUT)
            }

        // @unstable(feature = "allocatorApi", issue = "163177")

        /**
         * Like [`newIn`](Self.newIn), but returns an error if the allocation
         * fails, instead of calling [handleAllocError].
         */
        public fun <T, A : Allocator> tryNewIn(value: T, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<UniqueRc<T, A>, AllocError> {
            val valueLayout =
                if (typeLayoutT !is UnresolvedTypeLayout) {
                    Layout.fromSizeAlignUnchecked(typeLayoutT.sizeBytes.toUsize(), typeLayoutT.alignBytes.toUsize())
                } else {
                    Layout.fromSizeAlignUnchecked(Usize.ZERO, Usize.ONE)
                }
            val (ptr, alloc1) =
                when (val tryResult = allocateRcInnerEntry(strong = Usize.ZERO, weak = Usize.ONE, value = value, alloc = alloc, valueLayout = valueLayout, typeLayout = typeLayoutT)) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            return Result.Ok(UniqueRc(ptr = ptr, marker = Unit, marker2 = Unit, alloc = alloc1))
        }

        // @unstable(feature = "allocatorApi", issue = "163177")

        /**
         * Consumes the `UniqueRc`, returning its wrapped value and allocator.
         */
        public fun <T, A : Allocator> unwrapWithAllocator(thisRef: UniqueRc<T, A>): Pair<T, A> {
            val value = thisRef.deref()
            val baseAddr = thisRef.ptr.rawAddress
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            releaseWeakRef(baseAddr, alloc)
            return Pair(value, alloc)
        }

        /**
         * Consumes the `UniqueRc`, returning its wrapped value.
         */
        public fun <T, A : Allocator> unwrap(thisRef: UniqueRc<T, A>): T = UniqueRc.unwrapWithAllocator(thisRef).first

        /**
         * Maps the value in a `UniqueRc`, reusing the allocation if possible.
         *
         * `f` is called on a reference to the value in the `UniqueRc`, and the result is returned,
         * also in a `UniqueRc`.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `UniqueRc.map(u, f)` instead of `u.map(f)`. This
         * is so that there is no conflict with a method on the inner type.
         *
         * # Examples
         *
         * ```kotlin
         * import std.rc.UniqueRc
         *
         * @feature(uniqueRcArc)
         * public fun doctestEntry() {
         *     val r = UniqueRc.new(7)
         *     val new = UniqueRc.map(r, { i -> i + 7 })
         *     check(new == 14)
         * }
         * ```
         */
        public fun <T, A : Allocator, U> map(thisRef: UniqueRc<T, A>, f: (T) -> U, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(), typeLayoutU: TypeLayout<U> = UnresolvedTypeLayout()): UniqueRc<U, A> =
            if (hasMatchingConcreteLayout(typeLayoutT, typeLayoutU) && UniqueRc.weakCount(thisRef) == Usize.ZERO) {
                // ignore-tidy-undocumented-unchecked
                run {
                    val mapped = f(thisRef.deref())
                    val (ptr, alloc) = UniqueRc.intoInnerWithAllocator(thisRef)
                    RcInnerSlotTable.withLock {
                        @Suppress("UNCHECKED_CAST")
                        val slot = RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress) as RcSlotEntry<U>?
                        if (slot != null) {
                            slot.inner.value = mapped
                            slot.typeLayout = typeLayoutU
                            if (typeLayoutU !is UnresolvedTypeLayout && slot.allocLayout.size() > slot.dataOffset) {
                                typeLayoutU.writeNative(slot.dataAddr(), mapped)
                            }
                        }
                    }
                    UniqueRc.fromInnerIn(ptr.cast(), alloc)
                }
            } else {
                val (value, alloc1) = UniqueRc.unwrapWithAllocator(thisRef)
                UniqueRc.newIn(f(value), alloc1, typeLayoutU)
            }

        /**
         * Attempts to map the value in a `UniqueRc`, reusing the allocation if possible.
         *
         * `f` is called on a reference to the value in the `UniqueRc`, and if the operation succeeds,
         * the result is returned, also in a `UniqueRc`.
         *
         * Note: this is an associated function, which means that you have
         * to call it as `UniqueRc.tryMap(u, f)` instead of `u.tryMap(f)`. This
         * is so that there is no conflict with a method on the inner type.
         *
         * # Examples
         *
         * ```kotlin
         * import std.rc.UniqueRc
         *
         * @feature(smartPointerTryMap)
         * @feature(uniqueRcArc)
         * public fun doctestEntry() {
         *     val b = UniqueRc.new(7)
         *     val new = UniqueRc.tryMap(b, UInt.tryFrom).unwrap()
         *     check(new == 7)
         * }
         * ```
         */
        @Suppress("UNCHECKED_CAST")
        public fun <Output, Residual, T, A : Allocator> tryMap(
            thisRef: UniqueRc<T, A>,
            f: (T) -> Result<Output, Residual>,
            typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout(),
            typeLayoutOutput: TypeLayout<Output> = UnresolvedTypeLayout(),
        ): Result<UniqueRc<Output, A>, Residual> {
            val mapped: Output =
                when (val tryResult = f(thisRef.deref())) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> {
                        thisRef.drop()
                        return Result.Err(tryResult.value)
                    }
                }
            return if (hasMatchingConcreteLayout(typeLayoutT, typeLayoutOutput) && UniqueRc.weakCount(thisRef) == Usize.ZERO) {
                val (ptr, alloc) = UniqueRc.intoInnerWithAllocator(thisRef)
                RcInnerSlotTable.withLock {
                    val slot = RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress) as RcSlotEntry<Output>?
                    if (slot != null) {
                        slot.inner.value = mapped
                        slot.typeLayout = typeLayoutOutput
                        if (typeLayoutOutput !is UnresolvedTypeLayout && slot.allocLayout.size() > slot.dataOffset) {
                            typeLayoutOutput.writeNative(slot.dataAddr(), mapped)
                        }
                    }
                }
                Result.Ok(UniqueRc.fromInnerIn(ptr.cast(), alloc))
            } else {
                val (_, alloc1) = UniqueRc.unwrapWithAllocator(thisRef)
                Result.Ok(UniqueRc.newIn(mapped, alloc1, typeLayoutOutput))
            }
        }

        public fun <T, A : Allocator> fromRawWithAllocator(ptr: ConstPtr, alloc: A): UniqueRc<T, A> {
            // SAFETY: Upheld by caller
            val baseAddr = RcInnerSlotTable.resolveBaseAddr(ptr)
            val rcPtr = MutPtr(baseAddr, ptr.rawMeta)
            return UniqueRc(ptr = NonNull.newUnchecked(rcPtr), marker = Unit, marker2 = Unit, alloc = alloc)
        }

        public fun <T, A : Allocator> intoRawWithAllocator(thisRef: UniqueRc<T, A>): Pair<ConstPtr, A> {
            val rawPtr = UniqueRc.asPtr(thisRef)
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            return Pair(rawPtr, alloc)
        }

        /**
         * Converts the `UniqueRc` into a regular [Rc].
         *
         * This consumes the `UniqueRc` and returns a regular [Rc] that contains the `value` that
         * is passed to `intoRc`.
         *
         * Any weak references created before this method is called can now be upgraded to strong
         * references.
         */
        public fun <T, A : Allocator> intoRc(thisRef: UniqueRc<T, A>): Rc<T, A> {
            val alloc: A = thisRef.alloc
            val ptr = thisRef.ptr
            thisRef.disarmCleaner()
            // SAFETY: This pointer was allocated at creation time so we know it is valid.
            RcInnerSlotTable.withLock {
                val slot = RcInnerSlotTable.getUnlocked<T>(ptr.rawAddress)
                if (slot != null) {
                    slot.inner.strong.set(Usize.ONE)
                    slot.syncCountsToNative()
                }
            }
            return Rc.fromInnerIn(ptr, alloc)
        }

        public fun <T, A : Allocator> weakCount(thisRef: UniqueRc<T, A>): Usize = thisRef.inner().weak() - Usize.ONE

        public fun <T, A : Allocator> asPtr(thisRef: UniqueRc<T, A>): ConstPtr {
            val entry = RcInnerSlotTable.get<T>(thisRef.ptr.rawAddress)
            if (entry != null) {
                return ConstPtr(entry.dataAddr(), thisRef.ptr.rawMeta)
            }
            return ConstPtr(thisRef.ptr.rawAddress + RC_HEADER_BYTES.toLong(), thisRef.ptr.rawMeta)
        }

        public fun <T, A : Allocator> intoInnerWithAllocator(thisRef: UniqueRc<T, A>): Pair<NonNull, A> {
            val ptr = thisRef.ptr
            val alloc = thisRef.alloc
            thisRef.disarmCleaner()
            return Pair(ptr, alloc)
        }

        public fun <T, A : Allocator> fromInnerIn(ptr: NonNull, alloc: A): UniqueRc<T, A> = UniqueRc(ptr = ptr, marker = Unit, marker2 = Unit, alloc = alloc)

        /**
         * Creates a new weak reference to the `UniqueRc`.
         *
         * Attempting to upgrade this weak reference will fail before the `UniqueRc` has been converted
         * to a [Rc] using [UniqueRc.intoRc].
         */
        public fun <T, A : Allocator> downgrade(thisRef: UniqueRc<T, A>): Weak<T, A> {
            // SAFETY: This pointer was allocated at creation time and we guarantee that we only have
            // one strong reference before converting to a regular Rc.
            RcInnerSlotTable.withLock {
                val slot = RcInnerSlotTable.getUnlocked<T>(thisRef.ptr.rawAddress)
                if (slot != null) {
                    slot.inner.incWeak()
                    slot.syncCountsToNative()
                }
            }
            return Weak(ptr = thisRef.ptr, alloc = kmCloneAlloc(thisRef.alloc))
        }
    }
}

// @unstable(feature = "uniqueRcArc", issue = "112566")

public fun <T> fromUniqueRcT(value: T): UniqueRc<T, Global> = UniqueRc.new(value)

// Depends on A = Global

/**
 * Creates a new `UniqueRc`.
 *
 * Weak references to this `UniqueRc` can be created with [UniqueRc.downgrade]. Upgrading
 * these weak references will fail before the `UniqueRc` has been converted into an [Rc].
 * After converting the `UniqueRc` into an [Rc], any weak references created beforehand will
 * point to the new [Rc].
 */
public fun <T> UniqueRc.Companion.new(value: T): UniqueRc<T, Global> = UniqueRc.newIn(value, Global())

/**
 * Like [`new`](Self.new), but returns an error if the allocation
 * fails, instead of calling [handleAllocError].
 */
public fun <T> UniqueRc.Companion.tryNew(value: T): Result<UniqueRc<T, Global>, AllocError> = UniqueRc.tryNewIn(value, Global())

/**
 * Writes the value and converts to `UniqueRc<T, A>`.
 *
 * This method converts similarly to [`assumeInit`](Self.assumeInit) but
 * writes `value` into it before conversion, thus guaranteeing safety.
 */
public fun <T, A : Allocator> UniqueRc.Companion.write(thisRef: UniqueRc<MaybeUninit<T>, A>, value: T): UniqueRc<T, A> {
    // SAFETY: Writing initialises the wrapped value.
    thisRef.derefMut().write(value)
    return thisRef.assumeInit()
}

/**
 * Converts to `UniqueRc<T, A>`.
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
public fun <T, A : Allocator> UniqueRc<MaybeUninit<T>, A>.assumeInit(): UniqueRc<T, A> {
    val (ptr, alloc) = UniqueRc.intoInnerWithAllocator(this)
    RcInnerSlotTable.withLock {
        val slot = RcInnerSlotTable.getUnlocked<Any?>(ptr.rawAddress)
        val innerValue = slot?.inner?.value
        if (slot != null && innerValue is MaybeUninit<*>) {
            slot.inner.value = innerValue.assumeInit()
        }
    }
    // SAFETY: Upheld by caller.
    return UniqueRc.fromInnerIn(ptr.cast(), alloc)
}

/**
 * A unique owning pointer to a [RcInner] **that does not imply the contents are initialized,**
 * but will deallocate it (without dropping the value) when dropped.
 *
 * This is a helper for [Rc.makeMut] to ensure correct cleanup on panic.
 * It is nearly a duplicate of `UniqueRc<MaybeUninit<T>, A>` except that it allows `T: !Sized`,
 * which `MaybeUninit` does not.
 */
public open class UniqueRcUninit<T, A : Allocator> internal constructor(
    ptrCtorArg: NonNull,
    public var layoutForValue: Layout,
    public var alloc: A?,
) : Drop,
    KmForgettableResource {
    public var ptr: NonNull = ptrCtorArg
        internal set

    internal val handleState: RcHandleState<A> =
        RcHandleState(
            baseAddr = ptrCtorArg.rawAddress,
            alloc = alloc,
            kind = RcHandleKind.UNIQUE_UNINIT,
            armed = alloc != null && ptrCtorArg.rawAddress != 0L,
            fallbackLayout = rcInnerLayoutForValueLayout(layoutForValue),
        )

    private val cleaner: KmResourceCleaner =
        handleState.let { state ->
            kmRegisterResourceCleaner(this) { state.release() }
        }

    public override fun close() {
        this.drop()
    }

    public override fun disarmCleaner() {
        this.handleState.armed = false
        this.cleaner.disarm()
    }

    /**
     * Returns the pointer to be written into to initialize the [Rc].
     */
    public open fun dataPtr(): MutPtr {
        val entry = RcInnerSlotTable.get<T>(this.ptr.rawAddress)
        if (entry != null) {
            return MutPtr(entry.dataAddr(), this.ptr.rawMeta)
        }
        val offset = dataOffsetAlignment(this.layoutForValue.alignment())
        // ignore-tidy-undocumented-unchecked
        return mutPtrFromRustCast(this.ptr.asPtr().byteAdd(offset))
    }

    /**
     * Upgrade this into a normal [Rc].
     *
     * # Safety
     *
     * The data must have been initialized (by writing to [Self.dataPtr]).
     */
    public open fun intoRc(): Rc<T, A> {
        val ptr = this.ptr
        val alloc = (this.alloc.also { this.alloc = null })!!
        this.disarmCleaner()
        // SAFETY: The pointer is valid as per `UniqueRcUninit.new`, and the caller is responsible
        // for having initialized the data.
        return Rc.fromPtrIn(ptr.asPtr(), alloc)
    }

    public override fun drop() {
        // SAFETY:
        // * new() produced a pointer safe to deallocate.
        // * We own the pointer unless intoRc() was called, which forgets us.
        if (!this.handleState.armed) return
        this.disarmCleaner()
        val currentAlloc = this.alloc.also { this.alloc = null } ?: return
        releaseUniqueUninitRef(this.ptr.rawAddress, currentAlloc, rcInnerLayoutForValueLayout(this.layoutForValue))
    }

    public companion object {
        public operator fun <T, A : Allocator> invoke(
            ptr: NonNull,
            layoutForValue: Layout,
            alloc: A?,
        ): UniqueRcUninit<T, A> =
            UniqueRcUninit<T, A>(
                ptrCtorArg = ptr,
                layoutForValue = layoutForValue,
                alloc = alloc,
            )

        /**
         * Allocates a RcInner with layout suitable to contain `forValue` or a clone of it.
         */
        public fun <T, A : Allocator> new(forValue: T, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): UniqueRcUninit<T, A> {
            val layout = safeValueLayout(typeLayoutT)
            // ignore-tidy-undocumented-unchecked
            val ptr = Rc.allocateForLayout(layout, { layoutForRcInner -> alloc.allocate(layoutForRcInner) }, { mem -> mem.cast() })
            return UniqueRcUninit(ptr = NonNull.new(ptr)!!, layoutForValue = layout, alloc = alloc)
        }

        /**
         * Allocates a RcInner with layout suitable to contain `forValue` or a clone of it,
         * returning an error if allocation fails.
         */
        @Suppress("UNUSED_PARAMETER")
        public fun <T, A : Allocator> tryNew(forValue: T, alloc: A, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Result<UniqueRcUninit<T, A>, AllocError> {
            val layout = safeValueLayout(typeLayoutT)
            // ignore-tidy-undocumented-unchecked
            val ptr =
                when (val tryResult = Rc.tryAllocateForLayout<T>(layout, { layoutForRcInner -> alloc.allocate(layoutForRcInner) }, { mem -> mem.cast() })) {
                    is Result.Ok -> tryResult.value
                    is Result.Err -> return Result.Err(tryResult.value)
                }
            return Result.Ok(UniqueRcUninit(ptr = NonNull.new(ptr)!!, layoutForValue = layout, alloc = alloc))
        }
    }
}

public fun <T : Allocator, A : Allocator> Rc<T, A>.allocate(layout: Layout): Result<NonNull, AllocError> = this.deref().allocate(layout)

public fun <T : Allocator, A : Allocator> Rc<T, A>.allocateZeroed(layout: Layout): Result<NonNull, AllocError> = this.deref().allocateZeroed(layout)

public fun <T : Allocator, A : Allocator> Rc<T, A>.deallocate(ptr: NonNull, layout: Layout) {
    // SAFETY: the safety contract must be upheld by the caller
    this.deref().deallocate(ptr, layout)
}

public fun <T : Allocator, A : Allocator> Rc<T, A>.grow(ptr: NonNull, oldLayout: Layout, newLayout: Layout): Result<NonNull, AllocError> {
    // SAFETY: the safety contract must be upheld by the caller
    return this.deref().grow(ptr, oldLayout, newLayout)
}

public fun <T : Allocator, A : Allocator> Rc<T, A>.growZeroed(ptr: NonNull, oldLayout: Layout, newLayout: Layout): Result<NonNull, AllocError> {
    // SAFETY: the safety contract must be upheld by the caller
    return this.deref().growZeroed(ptr, oldLayout, newLayout)
}

public fun <T : Allocator, A : Allocator> Rc<T, A>.shrink(ptr: NonNull, oldLayout: Layout, newLayout: Layout): Result<NonNull, AllocError> {
    // SAFETY: the safety contract must be upheld by the caller
    return this.deref().shrink(ptr, oldLayout, newLayout)
}

/**
 * This trait impl is unstable and only usable on nightly with `feature(allocatorExt)`.
 */
