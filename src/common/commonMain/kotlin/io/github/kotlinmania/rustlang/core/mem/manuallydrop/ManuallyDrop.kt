// rust-kotlin: manual
// port-lint: source mem/manually_drop.rs
package io.github.kotlinmania.rustlang.core.mem.manuallydrop

import io.github.kotlinmania.rustlang.core.intrinsics.KmResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmRegisterResourceCleaner
import io.github.kotlinmania.rustlang.core.mem.KmStackFrame
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.mem.TransparentTypeLayout
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.ops.deref.DerefPure
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.MutRef
import io.github.kotlinmania.rustlang.core.ptr.Ref

/**
 * A wrapper to inhibit the compiler from automatically calling `T`'s destructor.
 *
 * `ManuallyDrop<T>` is `#[repr(transparent)]` over `T` and is backed strictly by native/linear
 * memory (`fieldStorage` + concrete `fieldLayout`) with zero GC fallback path.
 */
public open class ManuallyDrop<T> internal constructor(
    public val fieldStorage: MutPtr,
    public val fieldLayout: TypeLayout<T>,
    private var ownedCleaner: KmResourceCleaner? = null,
) : DerefPure,
    AutoCloseable {
    init {
        require(fieldLayout !is UnresolvedTypeLayout<*>) {
            "ManuallyDrop requires a concrete TypeLayout"
        }
        require(fieldStorage.rawAddress != 0L) {
            "ManuallyDrop fieldStorage pointer must be non-null"
        }
    }

    public var value: T
        get() = fieldLayout.readNative(fieldStorage.rawAddress)
        set(newValue) {
            fieldLayout.writeNative(fieldStorage.rawAddress, newValue)
        }

    public constructor(
        value: T,
        fieldLayout: TypeLayout<T> = NativeHandleTypeLayout(),
    ) : this(
        fieldStorage = allocNativeSlot(value, fieldLayout),
        fieldLayout = fieldLayout,
        ownedCleaner = null,
    ) {
        if (fieldLayout.sizeBytes > 0L) {
            val addr = fieldStorage.rawAddress
            val size = fieldLayout.sizeBytes
            val align = maxOf(1L, fieldLayout.alignBytes)
            ownedCleaner = kmRegisterResourceCleaner(this) { kmDealloc(addr, size, align) }
        }
    }

    public override fun close() {
        ownedCleaner?.cleanNow()
        ownedCleaner = null
    }

    public fun asRawPtr(): MutPtr = fieldStorage

    public fun asRef(): Ref<T> = Ref(fieldStorage.rawAddress, fieldLayout)

    public fun asMutRef(): MutRef<T> = MutRef(fieldStorage.rawAddress, fieldLayout)

    public fun pointerLayout(): TypeLayout<ManuallyDrop<T>> =
        typeLayout(fieldLayout)

    public open fun clone(): ManuallyDrop<T> {
        if (fieldLayout.sizeBytes == 0L) {
            return ManuallyDrop(fieldStorage, fieldLayout)
        }
        val size = fieldLayout.sizeBytes
        val align = maxOf(1L, fieldLayout.alignBytes)
        val addr = kmAlloc(size, align)
        kmNeonMemcpy(addr, fieldStorage.rawAddress, size)
        val copy = ManuallyDrop(MutPtr(addr), fieldLayout)
        copy.ownedCleaner = kmRegisterResourceCleaner(copy) { kmDealloc(addr, size, align) }
        return copy
    }

    public open fun deref(): T = this.value

    public open fun derefMut(): T = this.value

    public override fun equals(other: Any?): Boolean =
        other is ManuallyDrop<*> && this.value == other.value

    public override fun hashCode(): Int = this.value?.hashCode() ?: 0

    public companion object {
        private fun <T> allocNativeSlot(
            value: T,
            layout: TypeLayout<T>,
        ): MutPtr {
            require(layout !is UnresolvedTypeLayout<*>) {
                "ManuallyDrop requires a concrete TypeLayout"
            }
            val align = maxOf(1L, layout.alignBytes)
            if (layout.sizeBytes == 0L) {
                layout.writeNative(align, value)
                return MutPtr(align)
            }
            val addr = kmAlloc(layout.sizeBytes, align)
            layout.writeNative(addr, value)
            return MutPtr(addr)
        }

        /**
         * Returns the `#[repr(transparent)]` [TypeLayout] for `ManuallyDrop<T>`.
         */
        public fun <T> typeLayout(inner: TypeLayout<T>): TypeLayout<ManuallyDrop<T>> {
            require(inner !is UnresolvedTypeLayout<*>) {
                "ManuallyDrop.typeLayout requires a concrete TypeLayout"
            }
            return TransparentTypeLayout(
                inner,
                { ptr, layout -> ManuallyDrop<T>(ptr, layout) },
                { it.value },
            )
        }

        /**
         * Wrap a value to be manually dropped in real native/linear memory.
         */
        public fun <T> new(
            value: T,
            fieldLayout: TypeLayout<T> = NativeHandleTypeLayout(),
        ): ManuallyDrop<T> = ManuallyDrop(value = value, fieldLayout = fieldLayout)

        /**
         * Allocates a [ManuallyDrop] slot inside a LIFO [KmStackFrame].
         */
        public fun <T> allocIn(
            frame: KmStackFrame,
            value: T,
            fieldLayout: TypeLayout<T>,
        ): ManuallyDrop<T> {
            require(fieldLayout !is UnresolvedTypeLayout<*>) {
                "ManuallyDrop.allocIn requires a concrete TypeLayout"
            }
            val ref = frame.alloc(fieldLayout, value)
            return ManuallyDrop(ref.asMutPtr(), fieldLayout)
        }

        /**
         * Zero-copy projection over an existing mutable pointer and concrete [TypeLayout].
         */
        public fun <T> fromMutPtr(
            ptr: MutPtr,
            fieldLayout: TypeLayout<T>,
        ): ManuallyDrop<T> = ManuallyDrop(ptr, fieldLayout)

        /**
         * Zero-copy `#[repr(transparent)]` projection of a [MutRef] into a [ManuallyDrop].
         */
        public fun <T> fromMutRef(ref: MutRef<T>): ManuallyDrop<T> =
            ManuallyDrop(ref.asMutPtr(), ref.layout)

        /**
         * Extracts the value from the `ManuallyDrop` container.
         */
        public fun <T> intoInner(slot: ManuallyDrop<T>): T = slot.value

        /**
         * Takes the value out of a mutable reference to `ManuallyDrop<T>`.
         */
        public fun <T> take(slot: RustMutableReference<ManuallyDrop<T>>): T = slot.read().value

        public fun <T> take(slot: MutRef<ManuallyDrop<T>>): T = slot.read().value

        public fun <T> take(slot: ManuallyDrop<T>): T = slot.value

        /**
         * Manually drops the contained value in-place.
         */
        public fun <T> drop(slot: RustMutableReference<ManuallyDrop<T>>) {
            drop(slot.read())
        }

        public fun <T> drop(slot: MutRef<ManuallyDrop<T>>) {
            drop(slot.read())
        }

        public fun <T> drop(slot: ManuallyDrop<T>) {
            when (val inner = slot.value) {
                is Drop -> inner.drop()
                is AutoCloseable -> inner.close()
            }
        }
    }
}
