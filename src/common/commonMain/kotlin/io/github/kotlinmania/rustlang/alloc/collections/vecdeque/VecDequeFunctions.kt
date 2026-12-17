package io.github.kotlinmania.rustlang.alloc.collections.vecdeque

import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.intrinsics.kmCopy

public fun <T, A : Allocator> fromVecTA(other: VecDeque<T, A>): Vec<T, A> {
    other.makeContiguous()
    val elemLayout = other.elemLayout
    val buf = other.buf.ptr()
    val len = other.len()
    val cap = other.capacity()
    val alloc = other.allocator()
    if (!other.head.isZero() && len > Usize.ZERO && elemLayout.sizeBytes > 0L) {
        val stride = elemLayout.strideBytes
        kmCopy(buf.rawAddress, buf.rawAddress + other.head.asIndex().toLong() * stride, len.toLong() * stride)
    }
    other.buf.disarmCleaner()
    other.len = Usize.ZERO
    return Vec.fromRawPartsIn(buf, len, cap, alloc, elemLayout)
}
