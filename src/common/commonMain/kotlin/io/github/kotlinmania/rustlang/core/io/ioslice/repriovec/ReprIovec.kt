// port-lint: source io/io_slice/repr_iovec.rs
package io.github.kotlinmania.rustlang.core.io.ioslice.repriovec

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.linearMutSliceView
import io.github.kotlinmania.rustlang.core.mem.linearSliceView
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.ptr.mutptr.add
import io.github.kotlinmania.rustlang.core.slice.asMutPtr
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.toUsize

public open class Iovec internal constructor(
    iovBaseCtorArg: MutPtr,
    public var iovLen: Usize,
) {
    public var iovBase: MutPtr = iovBaseCtorArg
        internal set

    public open fun clone(): Iovec = Iovec(iovBase, iovLen)

    public companion object {
        public fun typeLayout(): TypeLayout<Iovec> =
            object : TypeLayout<Iovec> {
                private val ptrLayout = PrimitiveLayouts.MUT_PTR
                private val usizeLayout = PrimitiveLayouts.USIZE
                override val alignBytes: Long = usizeLayout.alignBytes
                override val sizeBytes: Long = ptrLayout.sizeBytes + usizeLayout.sizeBytes
                override fun readNative(addr: Long): Iovec =
                    Iovec(
                        ptrLayout.readNative(addr),
                        usizeLayout.readNative(addr + ptrLayout.sizeBytes),
                    )
                override fun writeNative(addr: Long, value: Iovec) {
                    ptrLayout.writeNative(addr, value.iovBase)
                    usizeLayout.writeNative(addr + ptrLayout.sizeBytes, value.iovLen)
                }
                override fun readBytes(buf: ByteArray, offset: Int): Iovec =
                    Iovec(
                        ptrLayout.readBytes(buf, offset),
                        usizeLayout.readBytes(buf, offset + ptrLayout.sizeBytes.toInt()),
                    )
                override fun writeBytes(buf: ByteArray, offset: Int, value: Iovec) {
                    ptrLayout.writeBytes(buf, offset, value.iovBase)
                    usizeLayout.writeBytes(buf, offset + ptrLayout.sizeBytes.toInt(), value.iovLen)
                }
            }

        public operator fun invoke(
            iovBase: MutPtr,
            iovLen: Usize,
        ): Iovec =
            Iovec(
                iovBaseCtorArg = iovBase,
                iovLen = iovLen,
            )
    }
}

public open class IoSlice(
    public var vec: Iovec,
    public var p: Unit,
) {
    public open fun clone(): IoSlice = IoSlice(vec, p)

    public open fun advance(n: Usize) {
        check(n <= this.vec.iovLen) { "advancing IoSlice beyond its length" }
        // SAFETY:
        // * `n <= iovLen` as asserted above.
        // * The allocation pointed to by `iovBase` is valid up to `iovBase + iovLen`.
        run {
            this.vec.iovLen -= n
            this.vec.iovBase = this.vec.iovBase.add(n, PrimitiveLayouts.U8)
        }
    }

    public open fun asSlice(): List<UByte> {
        // SAFETY:
        // * `iovBase` and `iovLen` come from a prior decomposition of a valid slice.
        return linearSliceView((this.vec.iovBase).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, this.vec.iovLen, PrimitiveLayouts.U8)
    }

    public open fun asSliceRef(): SliceRef<UByte> =
        SliceRef(this.vec.iovBase.rawAddress, this.vec.iovLen, PrimitiveLayouts.U8)

    public companion object {
        public fun typeLayout(): TypeLayout<IoSlice> =
            object : TypeLayout<IoSlice> {
                private val iovecLayout = Iovec.typeLayout()
                override val alignBytes: Long = iovecLayout.alignBytes
                override val sizeBytes: Long = iovecLayout.sizeBytes
                override fun readNative(addr: Long): IoSlice =
                    IoSlice(
                        iovecLayout.readNative(addr),
                        (PrimitiveLayouts.UNIT).readNative(addr + iovecLayout.sizeBytes),
                    )
                override fun writeNative(addr: Long, value: IoSlice) {
                    iovecLayout.writeNative(addr, value.vec)
                    (PrimitiveLayouts.UNIT).writeNative(addr + iovecLayout.sizeBytes, value.p)
                }
                override fun readBytes(buf: ByteArray, offset: Int): IoSlice =
                    IoSlice(
                        iovecLayout.readBytes(buf, offset),
                        (PrimitiveLayouts.UNIT).readBytes(buf, offset + iovecLayout.sizeBytes.toInt()),
                    )
                override fun writeBytes(buf: ByteArray, offset: Int, value: IoSlice) {
                    iovecLayout.writeBytes(buf, offset, value.vec)
                    (PrimitiveLayouts.UNIT).writeBytes(buf, offset + iovecLayout.sizeBytes.toInt(), value.p)
                }
            }

        public fun new(buf: List<UByte>): IoSlice = IoSlice(vec = Iovec(iovBase = ((buf.asPtr()).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, iovLen = buf.size.toUsize()), p = Unit)

        public fun fromSliceRef(buf: SliceRef<UByte>): IoSlice =
            IoSlice(vec = Iovec(iovBase = MutPtr(buf.rawAddress, buf.len.toLong()), iovLen = buf.len), p = Unit)
    }
}

public open class IoSliceMut(
    public var vec: Iovec,
    public var p: Unit,
) {
    public open fun advance(n: Usize) {
        check(n <= this.vec.iovLen) { "advancing IoSliceMut beyond its length" }
        // SAFETY:
        // * `n <= iovLen` as asserted above.
        // * The allocation pointed to by `iovBase` is valid up to `iovBase + iovLen`.
        run {
            this.vec.iovLen -= n
            this.vec.iovBase = this.vec.iovBase.add(n, PrimitiveLayouts.U8)
        }
    }

    public open fun asSlice(): List<UByte> {
        // SAFETY:
        // * `iovBase` and `iovLen` come from a prior decomposition of a valid slice.
        return linearSliceView((this.vec.iovBase).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, this.vec.iovLen, PrimitiveLayouts.U8)
    }

    public open fun intoSlice(): MutableList<UByte> {
        // SAFETY:
        // * `iovBase` and `iovLen` come from a prior decomposition of a valid slice.
        return linearMutSliceView((this.vec.iovBase).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, this.vec.iovLen, PrimitiveLayouts.U8)
    }

    public open fun asMutSlice(): MutableList<UByte> {
        // SAFETY:
        // * `iovBase` and `iovLen` come from a prior decomposition of a valid slice.
        return linearMutSliceView((this.vec.iovBase).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, this.vec.iovLen, PrimitiveLayouts.U8)
    }

    public open fun asSliceRef(): SliceRef<UByte> =
        SliceRef(this.vec.iovBase.rawAddress, this.vec.iovLen, PrimitiveLayouts.U8)

    public open fun asSliceMut(): SliceMut<UByte> =
        SliceMut(this.vec.iovBase.rawAddress, this.vec.iovLen, PrimitiveLayouts.U8)

    public companion object {
        public fun typeLayout(): TypeLayout<IoSliceMut> =
            object : TypeLayout<IoSliceMut> {
                private val iovecLayout = Iovec.typeLayout()
                override val alignBytes: Long = iovecLayout.alignBytes
                override val sizeBytes: Long = iovecLayout.sizeBytes
                override fun readNative(addr: Long): IoSliceMut =
                    IoSliceMut(
                        iovecLayout.readNative(addr),
                        (PrimitiveLayouts.UNIT).readNative(addr + iovecLayout.sizeBytes),
                    )
                override fun writeNative(addr: Long, value: IoSliceMut) {
                    iovecLayout.writeNative(addr, value.vec)
                    (PrimitiveLayouts.UNIT).writeNative(addr + iovecLayout.sizeBytes, value.p)
                }
                override fun readBytes(buf: ByteArray, offset: Int): IoSliceMut =
                    IoSliceMut(
                        iovecLayout.readBytes(buf, offset),
                        (PrimitiveLayouts.UNIT).readBytes(buf, offset + iovecLayout.sizeBytes.toInt()),
                    )
                override fun writeBytes(buf: ByteArray, offset: Int, value: IoSliceMut) {
                    iovecLayout.writeBytes(buf, offset, value.vec)
                    (PrimitiveLayouts.UNIT).writeBytes(buf, offset + iovecLayout.sizeBytes.toInt(), value.p)
                }
            }

        public fun new(buf: MutableList<UByte>): IoSliceMut = IoSliceMut(vec = Iovec(iovBase = (buf.asMutPtr()).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, iovLen = buf.size.toUsize()), p = Unit)

        public fun fromSliceMut(buf: SliceMut<UByte>): IoSliceMut =
            IoSliceMut(vec = Iovec(iovBase = MutPtr(buf.rawAddress, buf.len.toLong()), iovLen = buf.len), p = Unit)
    }
}
