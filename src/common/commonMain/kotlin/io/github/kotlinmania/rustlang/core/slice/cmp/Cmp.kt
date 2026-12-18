// rust-kotlin: manual
// port-lint: source slice/cmp.rs
package io.github.kotlinmania.rustlang.core.slice.cmp

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.cmp.Ord
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.cmp.PartialEq
import io.github.kotlinmania.rustlang.core.cmp.PartialOrd
import io.github.kotlinmania.rustlang.core.cmp.chainingGreater
import io.github.kotlinmania.rustlang.core.cmp.chainingLess
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemchr
import io.github.kotlinmania.rustlang.core.intrinsics.kmNeonMemcmp
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.UnresolvedTypeLayout
import io.github.kotlinmania.rustlang.core.mem.kmCompareValues
import io.github.kotlinmania.rustlang.core.mem.kmPartialCompareValues
import io.github.kotlinmania.rustlang.core.mem.linearSliceView
import io.github.kotlinmania.rustlang.core.mem.sizeOf
import io.github.kotlinmania.rustlang.core.mem.transmuteCopy
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.SliceRef
import io.github.kotlinmania.rustlang.core.ptr.constptr.add
import io.github.kotlinmania.rustlang.core.ptr.constptr.cast
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.chunksExact
import io.github.kotlinmania.rustlang.core.slice.memchr.memchr
import io.github.kotlinmania.rustlang.core.toUsize

// Comparison traits for `[T]`.

public fun <T, U> List<T>.eq(other: List<U>): Boolean where T : PartialEq<U> {
    val len = this.size
    if (len != other.size) return false
    for (i in 0 until len) {
        if (!this[i].eq(other[i])) return false
    }
    return true
}

/**
 * Implements comparison of slices [lexicographically](Ord#lexicographical-comparison).
 */
public fun <T : Ord<T>> List<T>.cmp(other: List<T>): Ordering = sliceOrdCompareA(this, other)

internal fun asUnderlying(x: ControlFlow<Boolean, Unit>): UByte =
    when (x) {
        is ControlFlow.Break -> if (x.cfBreakValue()) 1u.toUByte() else 0u.toUByte()
        is ControlFlow.Continue -> 2u.toUByte()
    }

/**
 * Implements comparison of slices [lexicographically](Ord#lexicographical-comparison).
 */
public fun <T : PartialOrd<T>> List<T>.partialCmp(other: List<T>): Ordering? = slicePartialOrdPartialCompareA(this, other)

public fun <T : PartialOrd<T>> List<T>.lt(other: List<T>): Boolean {
    // This is certainly not the obvious way to implement these methods.
    // Unfortunately, using anything that looks at the discriminant means that
    // LLVM sees a check for `2` (aka `ControlFlow<Boolean>.Continue(())`) and
    // gets very distracted by that, ending up generating extraneous code.
    // This should be changed to something simpler once either LLVM is smarter,
    // see <https://github.com/llvm/llvm-project/issues/132678>, or we generate
    // niche discriminant checks in a way that doesn't trigger it.
    return asUnderlying(this.chainingLess(other)) == 1u.toUByte()
}

public fun <T : PartialOrd<T>> List<T>.le(other: List<T>): Boolean = asUnderlying(this.chainingLess(other)) != 0u.toUByte()

public fun <T : PartialOrd<T>> List<T>.gt(other: List<T>): Boolean = asUnderlying(this.chainingGreater(other)) == 1u.toUByte()

public fun <T : PartialOrd<T>> List<T>.ge(other: List<T>): Boolean = asUnderlying(this.chainingGreater(other)) != 0u.toUByte()

public fun <T : PartialOrd<T>> List<T>.chainingLess(other: List<T>): ControlFlow<Boolean, Unit> = sliceChainChainingLessA(this, other)

public fun <T : PartialOrd<T>> List<T>.chainingGreater(other: List<T>): ControlFlow<Boolean, Unit> = sliceChainChainingGreaterA(this, other)

// intermediate trait for specialization of slice's PartialEq
public interface SlicePartialEq<B, T> {
    /**
     * # Safety
     * `lhs` and `rhs` are both readable for `len` elements
     */
    public fun equalSameLength(lhs: ConstPtr, rhs: ConstPtr, len: Usize): Boolean
}

public fun <A, B> slicePartialEqEqualSameLengthA(
    lhs: ConstPtr,
    rhs: ConstPtr,
    len: Usize,
    typeLayoutA: TypeLayout<A>,
    typeLayoutB: TypeLayout<B>,
): Boolean where A : PartialEq<B> {
    require(typeLayoutA !is UnresolvedTypeLayout<*> && typeLayoutB !is UnresolvedTypeLayout<*>) {
        "slicePartialEqEqualSameLengthA requires concrete TypeLayout instances"
    }
    var idx = Usize.ZERO
    while (idx < len) {
        val left = typeLayoutA.readNative(lhs.add(idx, typeLayoutA).rawAddress)
        val right = typeLayoutB.readNative(rhs.add(idx, typeLayoutB).rawAddress)
        if (!left.eq(right)) {
            return false
        }
        idx += Usize.ONE
    }
    return true
}

public fun <A> slicePartialEqEqualSameLengthBytes(
    lhs: ConstPtr,
    rhs: ConstPtr,
    len: Usize,
    typeLayoutA: TypeLayout<A>,
): Boolean {
    require(typeLayoutA !is UnresolvedTypeLayout<*>) {
        "slicePartialEqEqualSameLengthBytes requires a concrete TypeLayout"
    }
    val byteSize = len.toLong() * typeLayoutA.strideBytes
    return kmNeonMemcmp(lhs.rawAddress, rhs.rawAddress, byteSize) == 0
}

public interface SlicePartialOrd<T> {
    public fun partialCompare(left: List<T>, right: List<T>): Ordering?
}

public interface SliceChain<T> {
    public fun chainingLess(left: List<T>, right: List<T>): ControlFlow<Boolean, Unit>

    public fun chainingGreater(left: List<T>, right: List<T>): ControlFlow<Boolean, Unit>
}

public typealias AlwaysBreak<B> = ControlFlow<B, Nothing>

public fun <A : PartialOrd<A>> slicePartialOrdPartialCompareA(left: List<A>, right: List<A>): Ordering? {
    val elemChain =
        { a: A, b: A ->
            when (
                val matchVal =
                    kmPartialCompareValues(a, b)?.let { cmpSign ->
                        when {
                            cmpSign < 0 -> Ordering.Less
                            cmpSign > 0 -> Ordering.Greater
                            else -> Ordering.Equal
                        }
                    }
            ) {
                Ordering.Equal -> ControlFlow.Continue<Ordering?, Unit>(Unit)
                else -> {
                    val nonEq = matchVal
                    ControlFlow.Break<Ordering?, Unit>(nonEq)
                }
            }
        }
    val lenChain = { a: Int, b: Int ->
        ControlFlow.Break<Ordering?, Nothing>(
            kmPartialCompareValues(a, b)?.let { cmpSign ->
                when {
                    cmpSign < 0 -> Ordering.Less
                    cmpSign > 0 -> Ordering.Greater
                    else -> Ordering.Equal
                }
            },
        )
    }
    val tupleStructVal = chainingImpl(left, right, elemChain, lenChain)
    val b = tupleStructVal.cfBreakValue()
    return b
}

public fun <A : PartialOrd<A>> sliceChainChainingLessA(left: List<A>, right: List<A>): ControlFlow<Boolean, Unit> = chainingImpl(left, right, { p0: A, p1: A -> p0.chainingLess(p1) }, { p0: Int, p1: Int -> p0.chainingLess(p1) })

public fun <A : PartialOrd<A>> sliceChainChainingGreaterA(left: List<A>, right: List<A>): ControlFlow<Boolean, Unit> = chainingImpl(left, right, { p0: A, p1: A -> p0.chainingGreater(p1) }, { p0: Int, p1: Int -> p0.chainingGreater(p1) })

internal fun <A : PartialOrd<A>, B, C> chainingImpl(left: List<A>, right: List<A>, elemChain: (A, A) -> ControlFlow<B, Unit>, lenChain: (Int, Int) -> ControlFlow<B, C>): ControlFlow<B, C> {
    val l = min(left.size, right.size)
    // Slice to the loop iteration range to enable bound check
    // elimination in the compiler
    val lhs = ((left).subList(0, l))
    val rhs = ((right).subList(0, l))
    for (i in 0 until l) {
        when (val tryResult = elemChain(lhs[i], rhs[i])) {
            is ControlFlow.Continue -> tryResult.cfContinueValue()
            is ControlFlow.Break -> return ControlFlow.Break<B, C>(tryResult.cfBreakValue())
        }
    }
    return lenChain(left.size, right.size)
}

// This is the impl that we would like to have. Unfortunately it's not sound.
// See `partialOrdSlice.rs`.
//
// impl<A> SlicePartialOrd for A
// where
// A: Ord,
// (
// default fn partialCompare(left: &[A], right: &[A]) -> Option<Ordering> (
// Some(SliceOrd.compare(left, right))
// )
// )
//
public fun <A : AlwaysApplicableOrd<A>> slicePartialOrdPartialCompareASlicePartialOrd(left: List<A>, right: List<A>): Ordering? = sliceOrdCompareA(left, right)

public interface AlwaysApplicableOrd<T : AlwaysApplicableOrd<T>> : Ord<T>

public interface SliceOrd<T> {
    public fun compare(left: List<T>, right: List<T>): Ordering
}

public fun <A : Ord<A>> sliceOrdCompareA(left: List<A>, right: List<A>): Ordering {
    val elemChain =
        { a: A, b: A ->
            when (
                val matchVal =
                    kmCompareValues(a, b).let { cmpSign ->
                        when {
                            cmpSign < 0 -> Ordering.Less
                            cmpSign > 0 -> Ordering.Greater
                            else -> Ordering.Equal
                        }
                    }
            ) {
                Ordering.Equal -> ControlFlow.Continue<Ordering, Unit>(Unit)
                else -> {
                    val nonEq = matchVal
                    ControlFlow.Break<Ordering, Unit>(nonEq)
                }
            }
        }
    val lenChain = { a: Int, b: Int ->
        ControlFlow.Break<Ordering, Nothing>(
            kmCompareValues(a, b).let { cmpSign ->
                when {
                    cmpSign < 0 -> Ordering.Less
                    cmpSign > 0 -> Ordering.Greater
                    else -> Ordering.Equal
                }
            },
        )
    }
    val tupleStructVal = chainingImpl(left, right, elemChain, lenChain)
    val b = tupleStructVal.cfBreakValue()
    return b
}

/**
 * Marks that a type should be treated as an unsigned byte for comparisons.
 *
 * # Safety
 * * The type must be readable as an `UByte`, meaning it has to have the same
 *   layout as `UByte` and always be initialized.
 * * For every `x` and `y` of this type, `Ord(x, y)` must return the same
 *   value as `Ord.cmp(reinterpret<_, UByte>(x), reinterpret<_, UByte>(y))`.
 */
public interface UnsignedBytewiseOrd<T : UnsignedBytewiseOrd<T>> : Ord<T>

// `compareBytes` compares a sequence of unsigned bytes lexicographically, so
// use it if the requirements for `UnsignedBytewiseOrd` are fulfilled.
public fun <A> sliceOrdCompareASliceOrd(left: List<A>, right: List<A>): Ordering where A : Ord<A> {
    // Since the length of a slice is always less than or equal to
    // isize.Max, this never underflows.
    val diff = left.size - right.size
    // This comparison gets optimized away (on x8664 and ARM) because the
    // subtraction updates flags.
    val len =
        if (left.size < right.size) {
            left.size
        } else {
            right.size
        }
    val left1 = left.asPtr()
    val right1 = right.asPtr()
    // SAFETY: `left` and `right` are references and are thus guaranteed to
    // be valid. `UnsignedBytewiseOrd` is only implemented for types that
    // are valid u8s and can be compared the same way. We use the minimum
    // of both lengths which guarantees that both regions are valid for
    // reads in that interval.
    var order = kmNeonMemcmp(left1.rawAddress, right1.rawAddress, (len).toLong())
    if (order == 0) {
        order = diff
    }
    return kmCompareValues(order, 0).let { cmpSign ->
        when {
            cmpSign < 0 -> Ordering.Less
            cmpSign > 0 -> Ordering.Greater
            else -> Ordering.Equal
        }
    }
}

// Don't generate our own chaining loops for `memcmp`-able things either.
public fun <A> sliceChainChainingLessASliceChain(left: List<A>, right: List<A>): ControlFlow<Boolean, Unit> where A : PartialOrd<A>, A : Ord<A> =
    when (val matchVal = sliceOrdCompareA(left, right)) {
        Ordering.Equal -> ControlFlow.Continue<Boolean, Unit>(Unit)
        else -> {
            val ne = matchVal
            ControlFlow.Break<Boolean, Unit>(ne.isLt())
        }
    }

public fun <A> sliceChainChainingGreaterASliceChain(left: List<A>, right: List<A>): ControlFlow<Boolean, Unit> where A : PartialOrd<A>, A : Ord<A> =
    when (val matchVal = sliceOrdCompareA(left, right)) {
        Ordering.Equal -> ControlFlow.Continue<Boolean, Unit>(Unit)
        else -> {
            val ne = matchVal
            ControlFlow.Break<Boolean, Unit>(ne.isGt())
        }
    }

public interface SliceContains<T> {
    public fun sliceContains(x: List<T>): Boolean
}

public fun <T> T.sliceContains(x: List<T>): Boolean where T : PartialEq<T> = x.any({ y -> y == this })

public fun <T : PartialEq<T>> T.sliceContains(x: List<T>, typeLayoutT: TypeLayout<T> = UnresolvedTypeLayout()): Boolean =
    if (typeLayoutT !is UnresolvedTypeLayout<*> && sizeOf<T>(typeLayoutT = typeLayoutT).toInt() == 1) {
        val byte = transmuteCopy<T, UByte>(this, typeLayoutSrc = typeLayoutT, typeLayoutDst = PrimitiveLayouts.U8)
        val bytes = linearSliceView(x.asPtr().cast(), x.size.toUsize(), PrimitiveLayouts.U8)
        memchr(byte, bytes) != null
    } else {
        x.any({ y -> y == this })
    }

public fun UShort.sliceContains(arr: List<UShort>): Boolean {
    val LANE_COUNT: Int = 4 * (128 / (sizeOf<UShort>(typeLayoutT = PrimitiveLayouts.U16).toInt() * 8))
    val chunks = arr.chunksExact(LANE_COUNT.toUsize())
    for (chunk in chunks) {
        if (chunk.fold(false, { acc, x -> acc or (x == this) })) {
            return true
        }
    }
    return chunks.remainder().any({ x -> x == this })
}

public fun UInt.sliceContains(arr: List<UInt>): Boolean {
    val LANE_COUNT: Int = 4 * (128 / (sizeOf<UInt>(typeLayoutT = PrimitiveLayouts.U32).toInt() * 8))
    val chunks = arr.chunksExact(LANE_COUNT.toUsize())
    for (chunk in chunks) {
        if (chunk.fold(false, { acc, x -> acc or (x == this) })) {
            return true
        }
    }
    return chunks.remainder().any({ x -> x == this })
}

public fun ULong.sliceContains(arr: List<ULong>): Boolean {
    val LANE_COUNT: Int = 4 * (128 / (sizeOf<ULong>(typeLayoutT = PrimitiveLayouts.U64).toInt() * 8))
    val chunks = arr.chunksExact(LANE_COUNT.toUsize())
    for (chunk in chunks) {
        if (chunk.fold(false, { acc, x -> acc or (x == this) })) {
            return true
        }
    }
    return chunks.remainder().any({ x -> x == this })
}

public fun Short.sliceContains(arr: List<Short>): Boolean {
    val LANE_COUNT: Int = 4 * (128 / (sizeOf<Short>(typeLayoutT = PrimitiveLayouts.I16).toInt() * 8))
    val chunks = arr.chunksExact(LANE_COUNT.toUsize())
    for (chunk in chunks) {
        if (chunk.fold(false, { acc, x -> acc or (x == this) })) {
            return true
        }
    }
    return chunks.remainder().any({ x -> x == this })
}

public fun Int.sliceContains(arr: List<Int>): Boolean {
    val LANE_COUNT: Int = 4 * (128 / (sizeOf<Int>(typeLayoutT = PrimitiveLayouts.I32).toInt() * 8))
    val chunks = arr.chunksExact(LANE_COUNT.toUsize())
    for (chunk in chunks) {
        if (chunk.fold(false, { acc, x -> acc or (x == this) })) {
            return true
        }
    }
    return chunks.remainder().any({ x -> x == this })
}

public fun Long.sliceContains(arr: List<Long>): Boolean {
    val LANE_COUNT: Int = 4 * (128 / (sizeOf<Long>(typeLayoutT = PrimitiveLayouts.I64).toInt() * 8))
    val chunks = arr.chunksExact(LANE_COUNT.toUsize())
    for (chunk in chunks) {
        if (chunk.fold(false, { acc, x -> acc or (x == this) })) {
            return true
        }
    }
    return chunks.remainder().any({ x -> x == this })
}

public fun kotlin.Float.sliceContains(arr: List<kotlin.Float>): Boolean {
    val LANE_COUNT: Int = 4 * (128 / (sizeOf<kotlin.Float>(typeLayoutT = PrimitiveLayouts.F32).toInt() * 8))
    val chunks = arr.chunksExact(LANE_COUNT.toUsize())
    for (chunk in chunks) {
        if (chunk.fold(false, { acc, x -> acc or (x == this) })) {
            return true
        }
    }
    return chunks.remainder().any({ x -> x == this })
}

public fun Double.sliceContains(arr: List<Double>): Boolean {
    val LANE_COUNT: Int = 4 * (128 / (sizeOf<Double>(typeLayoutT = PrimitiveLayouts.F64).toInt() * 8))
    val chunks = arr.chunksExact(LANE_COUNT.toUsize())
    for (chunk in chunks) {
        if (chunk.fold(false, { acc, x -> acc or (x == this) })) {
            return true
        }
    }
    return chunks.remainder().any({ x -> x == this })
}

public fun Char.sliceContainsChar(arr: List<Char>): Boolean {
    val LANE_COUNT: Int = 4 * (128 / (sizeOf<Char>(typeLayoutT = PrimitiveLayouts.CHAR).toInt() * 8))
    val chunks = arr.chunksExact(LANE_COUNT.toUsize())
    for (chunk in chunks) {
        if (chunk.fold(false, { acc, x -> acc or (x == this) })) {
            return true
        }
    }
    return chunks.remainder().any({ x -> x == this })
}

/**
 * SIMD-accelerated equality for contiguous byte slices (`kmNeonMemcmp`).
 */
public fun SliceRef<UByte>.eqBytes(other: SliceRef<UByte>): Boolean =
    len == other.len && kmNeonMemcmp(rawAddress, other.rawAddress, len.toLong()) == 0

/**
 * SIMD-accelerated unsigned lexicographical comparison for contiguous byte slices (`kmNeonMemcmp`).
 */
public fun SliceRef<UByte>.cmpBytes(other: SliceRef<UByte>): Ordering {
    val minLen = minOf(len, other.len)
    val order = kmNeonMemcmp(rawAddress, other.rawAddress, minLen.toLong())
    return when {
        order < 0 -> Ordering.Less
        order > 0 -> Ordering.Greater
        len < other.len -> Ordering.Less
        len > other.len -> Ordering.Greater
        else -> Ordering.Equal
    }
}

/**
 * SIMD-accelerated byte membership test (`kmNeonMemchr`).
 */
public fun SliceRef<UByte>.containsByte(needle: UByte): Boolean =
    len > Usize.ZERO && kmNeonMemchr(rawAddress, needle, len.toLong()) >= 0L

/**
 * Contiguous linear-memory slice equality over arbitrary [TypeLayout] elements.
 */
public fun <T> SliceRef<T>.eqSlice(other: SliceRef<T>): Boolean {
    if (len != other.len) return false
    var i = Usize.ZERO
    while (i < len) {
        if (this[i] != other[i]) return false
        i += Usize.ONE
    }
    return true
}

/**
 * Contiguous linear-memory lexicographical comparison over arbitrary [TypeLayout] elements.
 */
public fun <T> SliceRef<T>.cmpSlice(other: SliceRef<T>): Ordering {
    val minLen = minOf(len, other.len)
    var i = Usize.ZERO
    while (i < minLen) {
        val c = kmCompareValues(this[i], other[i])
        if (c < 0) return Ordering.Less
        if (c > 0) return Ordering.Greater
        i += Usize.ONE
    }
    return when {
        len < other.len -> Ordering.Less
        len > other.len -> Ordering.Greater
        else -> Ordering.Equal
    }
}

/**
 * Contiguous linear-memory membership check for 4-byte [RustChar] slices.
 */
public fun RustChar.sliceContainsRustChar(haystack: SliceRef<RustChar>): Boolean {
    var i = Usize.ZERO
    while (i < haystack.len) {
        if (haystack[i] == this) return true
        i += Usize.ONE
    }
    return false
}
