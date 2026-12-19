// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.alloc

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.alloc.global.GlobalAlloc
import io.github.kotlinmania.rustlang.core.alloc.layout.Layout
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmAllocZeroed
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmRealloc
import io.github.kotlinmania.rustlang.core.ptr.MutPtr

/**
 * Default memory allocator backed by the platform native heap (`kmAlloc`/`kmAllocZeroed`/`kmRealloc`/`kmDealloc`).
 */
public open class System : GlobalAlloc {
    public override fun alloc(layout: Layout): MutPtr {
        val size = layout.size().toLong()
        if (size <= 0L) return MutPtr(maxOf(1L, layout.align().toLong()))
        return MutPtr(kmAlloc(size, maxOf(1L, layout.align().toLong())))
    }

    public override fun allocZeroed(layout: Layout): MutPtr {
        val size = layout.size().toLong()
        if (size <= 0L) return MutPtr(maxOf(1L, layout.align().toLong()))
        return MutPtr(kmAllocZeroed(size, maxOf(1L, layout.align().toLong())))
    }

    public override fun dealloc(
        ptr: MutPtr,
        layout: Layout,
    ) {
        val size = layout.size().toLong()
        if (size <= 0L || ptr.rawAddress == 0L) return
        kmDealloc(ptr.rawAddress, size, maxOf(1L, layout.align().toLong()))
    }

    public override fun realloc(
        ptr: MutPtr,
        layout: Layout,
        newSize: Usize,
    ): MutPtr {
        val newBytes = newSize.toLong()
        val align = maxOf(1L, layout.align().toLong())
        if (newBytes <= 0L) {
            dealloc(ptr, layout)
            return MutPtr(align)
        }
        val oldBytes = layout.size().toLong()
        if (oldBytes <= 0L || ptr.rawAddress == 0L) {
            return MutPtr(kmAlloc(newBytes, align))
        }
        return MutPtr(kmRealloc(ptr.rawAddress, oldBytes, align, newBytes))
    }
}
