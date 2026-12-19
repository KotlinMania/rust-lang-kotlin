// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.array

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.intrinsics.KmForgettableResource
import io.github.kotlinmania.rustlang.core.intrinsics.KmResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmAllocZeroed
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcpy
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemset
import io.github.kotlinmania.rustlang.core.intrinsics.kmRegisterResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8
import io.github.kotlinmania.rustlang.core.mem.KmStackFrame
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.rustArrayTypeLayout
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.ptr.isBitwiseCopyableLayout
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Fixed-length contiguous array (`[T; N]`) backed directly by native/linear memory
 * with deterministic cleanup via [close] and GC-safety-net [KmResourceCleaner].
 */
public open class RustArray<T> internal constructor(
    rawAddress: Long,
    len: Usize,
    elementLayout: TypeLayout<T>,
    private var ownedCleaner: KmResourceCleaner? = null,
    ownerPin: Any? = null,
) : SliceMut<T>(rawAddress, len, elementLayout, ownerPin),
    AutoCloseable,
    KmForgettableResource {
    override fun effectiveOwnerPin(): Any? = ownerPin ?: this

    public override fun close() {
        ownedCleaner?.cleanNow()
        ownedCleaner = null
    }

    public override fun disarmCleaner() {
        ownedCleaner?.disarmCleaner()
        ownedCleaner = null
    }

    public open fun copy(): RustArray<T> = fromSliceCopy(this)

    public open fun clone(): RustArray<T> = fromSliceCopy(this)

    public companion object {
        private fun <T> allocOwned(
            len: Usize,
            layout: TypeLayout<T>,
            zeroed: Boolean,
        ): RustArray<T> {
            val totalBytes = len.toLong() * layout.strideBytes
            val align = maxOf(1L, layout.alignBytes)
            if (totalBytes == 0L) {
                return RustArray(align, len, layout, ownedCleaner = null, ownerPin = null)
            }
            val addr = if (zeroed) kmAllocZeroed(totalBytes, align) else kmAlloc(totalBytes, align)
            val arr = RustArray(addr, len, layout, ownedCleaner = null, ownerPin = null)
            arr.ownedCleaner = kmRegisterResourceCleaner(arr) { kmDealloc(addr, totalBytes, align) }
            return arr
        }

        public fun <T> allocate(
            len: Usize,
            layout: TypeLayout<T>,
            init: (Usize) -> T,
        ): RustArray<T> {
            val arr = allocOwned(len, layout, zeroed = false)
            val stride = layout.strideBytes
            var i = Usize.ZERO
            while (i < len) {
                layout.writeNative(arr.rawAddress + i.toLong() * stride, init(i))
                i += Usize.ONE
            }
            return arr
        }

        public fun <T> allocate(
            len: Int,
            layout: TypeLayout<T>,
            init: (Int) -> T,
        ): RustArray<T> {
            require(len >= 0) { "RustArray length must be >= 0, got $len" }
            val uLen = len.toUsize()
            val arr = allocOwned(uLen, layout, zeroed = false)
            val stride = layout.strideBytes
            for (i in 0 until len) {
                layout.writeNative(arr.rawAddress + i.toLong() * stride, init(i))
            }
            return arr
        }

        public fun <T> zeroed(
            len: Usize,
            layout: TypeLayout<T>,
        ): RustArray<T> = allocOwned(len, layout, zeroed = true)

        public fun <T> zeroed(
            len: Int,
            layout: TypeLayout<T>,
        ): RustArray<T> {
            require(len >= 0) { "RustArray length must be >= 0, got $len" }
            return allocOwned(len.toUsize(), layout, zeroed = true)
        }

        public fun <T> filled(
            len: Usize,
            value: T,
            layout: TypeLayout<T>,
        ): RustArray<T> {
            if (len == Usize.ZERO) return allocOwned(len, layout, zeroed = true)
            if (value is UByte && layout.sizeBytes == 1L && layout.strideBytes == 1L) {
                if (value == 0u.toUByte()) return allocOwned(len, layout, zeroed = true)
                val arr = allocOwned(len, layout, zeroed = false)
                kmNeonMemset(arr.rawAddress, value, len.toLong())
                return arr
            }
            if (value is Byte && layout.sizeBytes == 1L && layout.strideBytes == 1L) {
                if (value == 0.toByte()) return allocOwned(len, layout, zeroed = true)
                val arr = allocOwned(len, layout, zeroed = false)
                kmNeonMemset(arr.rawAddress, value.toUByte(), len.toLong())
                return arr
            }
            if (isZeroNumeric(value)) {
                return allocOwned(len, layout, zeroed = true)
            }
            val arr = allocOwned(len, layout, zeroed = false)
            val stride = layout.strideBytes
            val count = len.toLong()
            var i = 0L
            while (i < count) {
                layout.writeNative(arr.rawAddress + i * stride, value)
                i += 1L
            }
            return arr
        }

        public fun <T> filled(
            len: Int,
            value: T,
            layout: TypeLayout<T>,
        ): RustArray<T> {
            require(len >= 0) { "RustArray length must be >= 0, got $len" }
            return filled(len.toUsize(), value, layout)
        }

        private fun isZeroNumeric(value: Any?): Boolean =
            when (value) {
                is Byte -> value == 0.toByte()
                is UByte -> value == 0u.toUByte()
                is Short -> value == 0.toShort()
                is UShort -> value == 0u.toUShort()
                is Int -> value == 0
                is UInt -> value == 0u
                is Long -> value == 0L
                is ULong -> value == 0uL
                is Boolean -> !value
                else -> false
            }

        public fun <T> of(
            layout: TypeLayout<T>,
            vararg elements: T,
        ): RustArray<T> = allocate(elements.size, layout) { idx -> elements[idx] }

        public fun fromBytes(bytes: ByteArray): RustArray<UByte> {
            val arr = allocOwned(bytes.size.toUsize(), PrimitiveLayouts.U8, zeroed = false)
            for (i in bytes.indices) {
                kmStoreU8(arr.rawAddress + i.toLong(), bytes[i].toUByte())
            }
            return arr
        }

        public fun fromUByteArray(bytes: UByteArray): RustArray<UByte> {
            val arr = allocOwned(bytes.size.toUsize(), PrimitiveLayouts.U8, zeroed = false)
            for (i in bytes.indices) {
                kmStoreU8(arr.rawAddress + i.toLong(), bytes[i])
            }
            return arr
        }

        public fun fromUtf8(text: String): RustArray<UByte> = fromBytes(text.encodeToByteArray())

        public fun <T> fromList(
            items: List<T>,
            layout: TypeLayout<T>,
        ): RustArray<T> = allocate(items.size, layout) { idx -> items[idx] }

        public fun <T> fromSliceCopy(src: SliceRef<T>): RustArray<T> {
            val layout = src.elementLayout
            val arr = allocOwned(src.len, layout, zeroed = false)
            val totalBytes = src.byteLength
            if (totalBytes == 0L) return arr
            if (isBitwiseCopyableLayout(layout)) {
                kmNeonMemcpy(arr.rawAddress, src.rawAddress, totalBytes)
                return arr
            }
            val stride = layout.strideBytes
            val count = src.len.toLong()
            var i = 0L
            while (i < count) {
                layout.writeNative(arr.rawAddress + i * stride, layout.readNative(src.rawAddress + i * stride))
                i += 1L
            }
            return arr
        }

        public fun <T> fromStackFrame(
            frame: KmStackFrame,
            len: Usize,
            layout: TypeLayout<T>,
            init: (Usize) -> T,
        ): RustArray<T> {
            val totalBytes = len.toLong() * layout.strideBytes
            val align = maxOf(1L, layout.alignBytes)
            val ptr = frame.allocRaw(totalBytes, align)
            val stride = layout.strideBytes
            var i = Usize.ZERO
            while (i < len) {
                layout.writeNative(ptr.rawAddress + i.toLong() * stride, init(i))
                i += Usize.ONE
            }
            return RustArray(ptr.rawAddress, len, layout, ownedCleaner = null, ownerPin = null)
        }

        public fun <T> typeLayout(
            elementLayout: TypeLayout<T>,
            length: Int,
        ): TypeLayout<RustArray<T>> = rustArrayTypeLayout(elementLayout, length)
    }
}
