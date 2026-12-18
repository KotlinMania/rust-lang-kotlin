package io.github.kotlinmania.rustlang.core.array

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.array.drain.Drain
import io.github.kotlinmania.rustlang.core.array.drain.callMut
import io.github.kotlinmania.rustlang.core.array.drain.new
import io.github.kotlinmania.rustlang.core.array.iter.IntoIter
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.clone.TrivialClone
import io.github.kotlinmania.rustlang.core.cmp.Ord
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.cmp.PartialOrd
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.hash.Hash
import io.github.kotlinmania.rustlang.core.hash.Hasher
import io.github.kotlinmania.rustlang.core.hash.hashFromTSlice
import io.github.kotlinmania.rustlang.core.iter.sources.repeatn.next
import io.github.kotlinmania.rustlang.core.iter.sources.repeatn.repeatN
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.marker.Copy
import io.github.kotlinmania.rustlang.core.mem.FixedArrayTypeLayout
import io.github.kotlinmania.rustlang.core.mem.NativeHandleTypeLayout
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.addrOf
import io.github.kotlinmania.rustlang.core.mem.addrOfMut
import io.github.kotlinmania.rustlang.core.mem.constPtrFromRustCast
import io.github.kotlinmania.rustlang.core.mem.fixedListTypeLayout
import io.github.kotlinmania.rustlang.core.mem.forget
import io.github.kotlinmania.rustlang.core.mem.manuallydrop.ManuallyDrop
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.mutPtrFromRustCast
import io.github.kotlinmania.rustlang.core.mem.rustDerefPtr
import io.github.kotlinmania.rustlang.core.mem.transmuteWithLayouts
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuitResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Residual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.constptr.add
import io.github.kotlinmania.rustlang.core.ptr.constptr.cast
import io.github.kotlinmania.rustlang.core.ptr.mutptr.cast
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.ptr.read
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.result.copied
import io.github.kotlinmania.rustlang.core.slice.asArray
import io.github.kotlinmania.rustlang.core.slice.asMutArray
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.cloneFromSlice
import io.github.kotlinmania.rustlang.core.slice.cmp.chainingGreater
import io.github.kotlinmania.rustlang.core.slice.cmp.chainingLess
import io.github.kotlinmania.rustlang.core.slice.cmp.ge
import io.github.kotlinmania.rustlang.core.slice.cmp.gt
import io.github.kotlinmania.rustlang.core.slice.cmp.le
import io.github.kotlinmania.rustlang.core.slice.cmp.lt
import io.github.kotlinmania.rustlang.core.slice.cmp.partialCmp
import io.github.kotlinmania.rustlang.core.slice.splitFirstChunk
import io.github.kotlinmania.rustlang.core.slice.splitFirstChunkMut
import io.github.kotlinmania.rustlang.core.slice.splitLastChunk
import io.github.kotlinmania.rustlang.core.slice.splitLastChunkMut
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Creates an array of type `[T; N]` by repeatedly cloning a value.
 *
 * This is the same as `[val; N]`, but it also works for types that do not
 * implement [Copy].
 *
 * The provided value will be used as an element of the resulting array and
 * will be cloned N - 1 times to fill up the rest. If N is zero, the value
 * will be dropped.
 *
 * # Example
 *
 * Creating multiple copies of a `String`:
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 *
 * val string = RustAllocString.from("Hello there!")
 * val strings = io.github.kotlinmania.rustlang.std.array.repeat(string)
 * check(strings == listOf("Hello there!", "Hello there!"))
 * ```
 */
public fun <T : Clone<T>> repeat(value: T, n: Usize = Usize.ZERO): List<T> {
    val iter = repeatN(value, n)
    // SAFETY: Unless a panic occurs, fromFn will call the closure N times,
    // and repeatN's next() will return Some for N times.
    return fromFn({ iter.next()!! }, n)
}

/**
 * Creates an array where each element is produced by calling `f` with
 * that element's index while walking forward through the array.
 *
 * This is essentially the same as writing
 * ```text
 * [f(0), f(1), f(2), …, f(N - 2), f(N - 1)]
 * ```
 * and is similar to `(0 .. i).map(f)`, just for arrays not iterators.
 *
 * If `N == 0`, this produces an empty array without ever calling `f`.
 *
 * # Example
 *
 * ```kotlin
 * // type inference is helping us here, the way `fromFn` knows how many
 * // elements to produce is the length of array down there: only arrays of
 * // equal lengths can be compared, so the const generic parameter `N` is
 * // inferred to be 5, thus creating array of 5 elements.
 * val array = io.github.kotlinmania.rustlang.core.array.fromFn({ i -> i })
 * // indexes are:    0  1  2  3  4
 * check(array == listOf(0, 1, 2, 3, 4))
 * val array2: IntArray = io.github.kotlinmania.rustlang.core.array.fromFn({ i -> i * 2 })
 * // indexes are:     0  1  2  3  4  5   6   7
 * check(array2 == intArrayOf(0, 2, 4, 6, 8, 10, 12, 14))
 * val boolArr = io.github.kotlinmania.rustlang.core.array.fromFn({ i -> i % 2 == 0 }, 5)
 * // indexes are:       0     1      2     3      4
 * check(boolArr == booleanArrayOf(true, false, true, false, true))
 * ```
 *
 * You can also capture things, for example to create an array full of clones
 * where you can't just use `[item; N]` because it's not `Copy`:
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 *
 * val myString: List<RustAllocString> = io.github.kotlinmania.rustlang.std.array.fromFn({ i -> RustAllocString.from("Hello $i") })
 * check(myString == listOf("Hello 0", "Hello 1"))
 * ```
 *
 * The array is generated in ascending index order, starting from the front
 * and going towards the back, so you can use closures with mutable state:
 * ```kotlin
 * var state = 1
 * val a = io.github.kotlinmania.rustlang.std.array.fromFn({
 *     val x = state
 *     state *= 2
 *     x
 * })
 * check(a == listOf(1, 2, 4, 8, 16, 32))
 * ```
 */
public fun <T> fromFn(f: (Usize) -> T, n: Usize = Usize.ZERO): List<T> = tryFromFn(NeverShortCircuit.wrapMut1(f), n, fromOutputTryTypeFn = { wArg0: List<T> -> NeverShortCircuit.fromOutput(wArg0) }, fromResidualTryTypeFn = { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<List<T>>(wArg0) }).value

/**
 * Creates an array `[T; N]` where each fallible array element `T` is returned by the `cb` call.
 * Unlike [fromFn], where the element creation can't fail, this version will return an error
 * if any element creation was unsuccessful.
 *
 * The return type of this function depends on the return type of the closure.
 * If you return `Result<T, E>` from the closure, you'll get a `Result<[T; N], E>`.
 * If you return `Option<T>` from the closure, you'll get an `Option<[T; N]>`.
 *
 * # Arguments
 *
 * * `cb`: Callback where the passed argument is the current array index.
 *
 * # Example
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.result.Result
 *
 * @feature(arrayTryFromFn)
 * internal fun doctestEntry() {
 *     val array = io.github.kotlinmania.rustlang.std.array.tryFromFn({ i -> i.tryInto() })
 *     check((array).rustEquals(Result.Ok(listOf(0, 1, 2, 3, 4))))
 *     val array1 = io.github.kotlinmania.rustlang.std.array.tryFromFn({ i -> i.tryInto() })
 *     check(array1.isErr())
 *     val array2 = io.github.kotlinmania.rustlang.std.array.tryFromFn({ i -> i.checkedAdd(100) })
 *     check(array2 == listOf(100, 101, 102, 103))
 *     val array3 = io.github.kotlinmania.rustlang.std.array.tryFromFn({ i -> i.checkedSub(100) })
 *     check(array3 == null)
 * }
 * ```
 */
public fun <Output, Residual, TryType, R> tryFromFn(
    cb: (Usize) -> R,
    n: Usize = Usize.ZERO,
    fromOutputTryTypeFn: (List<Output>) -> TryType,
    fromResidualTryTypeFn: (Residual) -> TryType,
    typeLayoutOutput: TypeLayout<Output> = NativeHandleTypeLayout(),
): TryType where R : Try<R, Output, Residual>, TryType : Try<TryType, List<Output>, Residual> {
    val array = MutableList(n.toIndex()) { MaybeUninit.uninit(typeLayoutOutput) }
    return when (val matchVal = tryFromFnErased(array, cb)) {
        is ControlFlow.Break -> {
            val r = matchVal.cfBreakValue()
            fromResidualTryTypeFn(r)
        }
        is ControlFlow.Continue -> {
            // SAFETY: All elements of the array were populated.
            fromOutputTryTypeFn(MaybeUninit.arrayAssumeInit(array, n.toIndex()))
        }
    }
}

/**
 * Converts a reference to `T` into a reference to an array of length 1 (without copying).
 */
public fun <T> fromRef(s: T): List<T> {
    // SAFETY: Converting `T` to `[T; 1]` is sound.
    return rustDerefPtr<List<T>>((constPtrFromRustCast(s)).cast())
}

/**
 * Converts a mutable reference to `T` into a mutable reference to an array of length 1 (without copying).
 */
public fun <T> fromMut(s: T): List<T> {
    // SAFETY: Converting `T` to `[T; 1]` is sound.
    return rustDerefPtr<List<T>>((mutPtrFromRustCast(s)).cast())
}

/**
 * Version of [tryFromFn] using a passed-in slice in order to avoid
 * needing to monomorphize for every array length.
 *
 * This takes a generator rather than an iterator so that *at the type level*
 * it never needs to worry about running out of items.  When combined with
 * an infallible `Try` type, that means the loop canonicalizes easily, allowing
 * it to optimize well.
 *
 * It would be *possible* to unify this and [iterNextChunkErased] into one
 * function that does the union of both things, but last time it was that way
 * it resulted in poor codegen from the "are there enough source items?" checks
 * not optimizing away.  So if you give it a shot, make sure to watch what
 * happens in the codegen tests.
 */
internal fun <Output, Residual, R : Try<R, Output, Residual>> tryFromFnErased(buffer: MutableList<MaybeUninit<Output>>, generator: (Usize) -> R): ControlFlow<Residual, Unit> {
    val guard = Guard(arrayMut = buffer, initialized = Usize.ZERO)
    while (guard.initialized < guard.arrayMut.size.toUsize()) {
        val item =
            when (val tryResult = generator(guard.initialized).branch()) {
                is ControlFlow.Continue -> tryResult.cfContinueValue()
                is ControlFlow.Break -> return ControlFlow.Break<Residual, Unit>(tryResult.cfBreakValue())
            }
        // SAFETY: The loop condition ensures we have space to push the item
        guard.pushUnchecked(item)
    }
    forget(guard)
    return ControlFlow.Continue(Unit)
}

/**
 * Pulls `N` items from `iter` and returns them as an array. If the iterator
 * yields fewer than `N` items, `Err` is returned containing an iterator over
 * the already yielded items.
 *
 * Since the iterator is passed as a mutable reference and this function calls
 * `next` at most `N` times, the iterator can still be used afterwards to
 * retrieve the remaining items.
 *
 * If `iter.next()` panics, all items already yielded by the iterator are
 * dropped.
 *
 * Used for [Iterator.nextChunk].
 */
public fun <T, ImplI : Iterator<ImplI, T>> iterNextChunk(
    iter: ImplI,
    n: Usize = Usize.ZERO,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): Result<List<T>, IntoIter<T>> = iter.specNextChunk(n, typeLayoutT)

// SAFETY: `from` must have len items, and len items must be < N.
internal fun <T, ImplI : Iterator<ImplI, T>> write(to: MutableList<MaybeUninit<T>>, from: ImplI, len: Usize, n: Usize = to.size.toUsize()) {
    val guard = Guard(arrayMut = to, initialized = Usize.ZERO)
    while (guard.initialized < len) {
        // SAFETY: caller has guaranteed, from has len items.
        val item = from.next()!!
        // SAFETY: guard.initialized < len < N
        guard.pushUnchecked(item)
    }
    forget(guard)
}

/**
 * Version of [iterNextChunk] using a passed-in slice in order to avoid
 * needing to monomorphize for every array length.
 *
 * Unfortunately this loop has two exit conditions, the buffer filling up
 * or the iterator running out of items, making it tend to optimize poorly.
 */
internal fun <T, ImplI : Iterator<ImplI, T>> iterNextChunkErased(buffer: MutableList<MaybeUninit<T>>, iter: ImplI): Result<Unit, Usize> {
    // if `Iterator.next` panics, this guard will drop already initialized items
    val guard = Guard(arrayMut = buffer, initialized = Usize.ZERO)
    while (guard.initialized < guard.arrayMut.size.toUsize()) {
        val item =
            iter.next() ?: run {
                // Unlike `tryFromFnErased`, we want to keep the partial results,
                // so we need to defuse the guard instead of using `?`.
                val initialized = guard.initialized
                forget(guard)
                return Result.Err<Unit, Usize>(initialized)
            }
        // SAFETY: The loop condition ensures we have space to push the item
        guard.pushUnchecked(item)
    }
    forget(guard)
    return Result.Ok<Unit, Usize>(Unit)
}

/**
 * Pulls `N` items from the back of `iter` and returns them as an array.
 * If the iterator yields fewer than `N` items, `Err` is returned containing
 * an iterator over the already yielded items.
 *
 * Since the iterator is passed as a mutable reference and this function calls
 * `nextBack` at most `N` times, the iterator can still be used afterwards to
 * retrieve the remaining items.
 *
 * If `iter.nextBack()` panics, all items already yielded by the iterator are
 * dropped.
 *
 * Used for [DoubleEndedIterator.nextChunkBack].
 */
public fun <T, ImplI : DoubleEndedIterator<ImplI, T>> iterNextChunkBack(
    iter: ImplI,
    n: Usize = Usize.ZERO,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): Result<List<T>, IntoIter<T>> = iter.specNextChunkBack(n, typeLayoutT)

// SAFETY: `from` must have len items, and len items must be < N.
internal fun <T, ImplI : DoubleEndedIterator<ImplI, T>> writeBack(to: MutableList<MaybeUninit<T>>, from: ImplI, len: Usize, n: Usize = to.size.toUsize()) {
    val guard = GuardBack(arrayMut = to, initialized = Usize.ZERO)
    while (guard.initialized < len) {
        // SAFETY: caller has guaranteed, from has len items.
        val item = from.nextBack()!!
        // SAFETY: guard.initialized < len < N
        guard.pushUnchecked(item)
    }
    forget(guard)
}

/**
 * Version of [iterNextChunkBack] using a passed-in slice
 * in order to avoid needing to monomorphize for every array length.
 *
 * Unfortunately this loop has two exit conditions, the buffer filling up
 * or the iterator running out of items, making it tend to optimize poorly.
 */
internal fun <T, ImplI : DoubleEndedIterator<ImplI, T>> iterNextChunkBackErased(buffer: MutableList<MaybeUninit<T>>, iter: ImplI): Result<Unit, Usize> {
    // if `Iterator.nextBack` panics, this guard will drop already initialized items
    val guard = GuardBack(arrayMut = buffer, initialized = Usize.ZERO)
    while (guard.initialized < guard.arrayMut.size.toUsize()) {
        val item =
            iter.nextBack() ?: run {
                val initialized = guard.initialized
                forget(guard)
                return Result.Err<Unit, Usize>(initialized)
            }
        // SAFETY: The loop condition ensures we have space to push the item
        guard.pushUnchecked(item)
    }
    forget(guard)
    return Result.Ok<Unit, Usize>(Unit)
}

public fun <T> List<T>.asRefTSliceFromTArrayn(n: Usize = Usize.ZERO): List<T> = this

public fun <T> MutableList<T>.asMutTSliceFromTArrayn(n: Usize = Usize.ZERO): MutableList<T> = this

public fun <T> List<T>.borrowTSliceFromTArrayn(n: Usize = Usize.ZERO): List<T> = this

public fun <T> MutableList<T>.borrowMutTSliceFromTArrayn(n: Usize = Usize.ZERO): MutableList<T> = this

/**
 * Tries to create an array `[T; N]` by copying from a slice `[T]`.
 * Succeeds if `slice.len() == N`.
 *
 * ```kotlin
 * val bytes: UByteArray = ubyteArrayOf(1u.toUByte(), 0u.toUByte(), 2u.toUByte())
 * val bytesHead: UByteArray = UByteArray.tryFrom(((bytes).sliceArray(0 until 2))).unwrap()
 * check(1u.toUShort() == run { val bytesTmp0 = bytesHead; ((bytesTmp0[1].toInt() shl 8) or bytesTmp0[0].toInt()).toUShort() })
 * val bytesTail: UByteArray = ((bytes).sliceArray(1 until 3))
 * check(512u.toUShort() == run { val bytesTmp1 = bytesTail; ((bytesTmp1[1].toInt() shl 8) or bytesTmp1[0].toInt()).toUShort() })
 * ```
 */
public fun <T> tryFromTArrayn(slice: List<T>, n: Usize = Usize.ZERO): Result<List<T>, TryFromSliceError> where T : Copy = tryFromTArraynTSlice(slice, n).copied()

/**
 * Tries to create an array `[T; N]` by copying from a mutable slice `[T]`.
 * Succeeds if `slice.len() == N`.
 *
 * ```kotlin
 * var bytes: UByteArray = ubyteArrayOf(1u.toUByte(), 0u.toUByte(), 2u.toUByte())
 * val bytesHead: UByteArray = run { val subSlice0 = bytes.sliceArray(0 until 2); val subCall0 = UByteArray.tryFrom(subSlice0); subSlice0.copyInto(bytes, destinationOffset = 0); subCall0 }.unwrap()
 * check(1u.toUShort() == run { val bytesTmp0 = bytesHead; ((bytesTmp0[1].toInt() shl 8) or bytesTmp0[0].toInt()).toUShort() })
 * val bytesTail: UByteArray = (((bytes).sliceArray(1 until 3)))
 * check(512u.toUShort() == run { val bytesTmp1 = bytesTail; ((bytesTmp1[1].toInt() shl 8) or bytesTmp1[0].toInt()).toUShort() })
 * ```
 */
@kotlin.jvm.JvmName("tryFromTArraynMutable")
public fun <T> tryFromTArrayn(slice: MutableList<T>, n: Usize = Usize.ZERO): Result<List<T>, TryFromSliceError> where T : Copy = tryFromTArrayn((slice as List<T>), n)

/**
 * Tries to create an array ref `[T; N]` from a slice ref `[T]`. Succeeds if
 * `slice.len() == N`.
 *
 * ```kotlin
 * val bytes: UByteArray = ubyteArrayOf(1u.toUByte(), 0u.toUByte(), 2u.toUByte())
 * val bytesHead: UByteArray = UByteArray.tryFrom(((bytes).sliceArray(0 until 2))).unwrap()
 * check(1u.toUShort() == run { val bytesTmp0 = bytesHead; ((bytesTmp0[1].toInt() shl 8) or bytesTmp0[0].toInt()).toUShort() })
 * val bytesTail: UByteArray = ((bytes).sliceArray(1 until 3))
 * check(512u.toUShort() == run { val bytesTmp1 = bytesTail; ((bytesTmp1[1].toInt() shl 8) or bytesTmp1[0].toInt()).toUShort() })
 * ```
 */
public fun <T> tryFromTArraynTSlice(slice: List<T>, n: Usize = Usize.ZERO): Result<List<T>, TryFromSliceError> =
    run {
        val optRecv0 = slice.asArray()
        val optErr0 = TryFromSliceError(Unit)
        if (optRecv0 != null) Result.Ok<List<T>, TryFromSliceError>(optRecv0) else Result.Err<List<T>, TryFromSliceError>(optErr0)
    }

/**
 * Tries to create a mutable array ref `[T; N]` from a mutable slice ref
 * `[T]`. Succeeds if `slice.len() == N`.
 *
 * ```kotlin
 * var bytes: UByteArray = ubyteArrayOf(1u.toUByte(), 0u.toUByte(), 2u.toUByte())
 * val bytesHead: UByteArray = run { val subSlice0 = bytes.sliceArray(0 until 2); val subCall0 = UByteArray.tryFrom(subSlice0); subSlice0.copyInto(bytes, destinationOffset = 0); subCall0 }.unwrap()
 * check(1u.toUShort() == run { val bytesTmp0 = bytesHead; ((bytesTmp0[1].toInt() shl 8) or bytesTmp0[0].toInt()).toUShort() })
 * val bytesTail: UByteArray = (((bytes).sliceArray(1 until 3)))
 * check(512u.toUShort() == run { val bytesTmp1 = bytesTail; ((bytesTmp1[1].toInt() shl 8) or bytesTmp1[0].toInt()).toUShort() })
 * ```
 */
@kotlin.jvm.JvmName("tryFromTArraynTSliceMutable")
public fun <T> tryFromTArraynTSlice(slice: MutableList<T>, n: Usize = Usize.ZERO): Result<List<T>, TryFromSliceError> =
    run {
        val optRecv1 = slice.asMutArray()
        val optErr1 = TryFromSliceError(Unit)
        if (optRecv1 != null) Result.Ok<List<T>, TryFromSliceError>(optRecv1) else Result.Err<List<T>, TryFromSliceError>(optErr1)
    }

/**
 * The hash of an array is the same as that of the corresponding slice,
 * as required by the `Borrow` implementation.
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.hash.RandomState
 *
 * val b = RandomState.new()
 * val a: UByteArray = ubyteArrayOf(0xa8u.toUByte(), 0x3cu.toUByte(), 0x09u.toUByte())
 * val s: List<UByte> = listOf(0xa8u.toUByte(), 0x3cu.toUByte(), 0x09u.toUByte())
 * check(b.hashOne(a) == b.hashOne(s))
 * ```
 */
public fun <T : Hash<*>, H : Hasher> List<T>.hashFromTArrayn(state: H, n: Usize = Usize.ZERO) {
    this.hashFromTSlice(state)
}

public fun <T> List<T>.fmtFromTArrayn(f: StringBuilder, n: Usize = Usize.ZERO): Result<Unit, io.github.kotlinmania.rustlang.core.fmt.Error> =
    run {
        f.append((this).toString())
        Result.Ok<Unit, io.github.kotlinmania.rustlang.core.fmt.Error>(Unit)
    }

/**
 * Implements comparison of arrays [lexicographically](Ord#lexicographical-comparison).
 */
public fun <T : PartialOrd<T>> List<T>.partialCmpFromTArrayn(other: List<T>, n: Usize = other.size.toUsize()): Ordering? = this.partialCmp(other)

public fun <T : PartialOrd<T>> List<T>.ltFromTArrayn(other: List<T>, n: Usize = other.size.toUsize()): Boolean = this.lt(other)

public fun <T : PartialOrd<T>> List<T>.leFromTArrayn(other: List<T>, n: Usize = other.size.toUsize()): Boolean = this.le(other)

public fun <T : PartialOrd<T>> List<T>.geFromTArrayn(other: List<T>, n: Usize = other.size.toUsize()): Boolean = this.ge(other)

public fun <T : PartialOrd<T>> List<T>.gtFromTArrayn(other: List<T>, n: Usize = other.size.toUsize()): Boolean = this.gt(other)

public fun <T : PartialOrd<T>> List<T>.chainingLessFromTArrayn(other: List<T>, n: Usize = other.size.toUsize()): ControlFlow<Boolean, Unit> = this.chainingLess(other)

public fun <T : PartialOrd<T>> List<T>.chainingGreaterFromTArrayn(other: List<T>, n: Usize = other.size.toUsize()): ControlFlow<Boolean, Unit> = this.chainingGreater(other)

/**
 * Implements comparison of arrays [lexicographically](Ord#lexicographical-comparison).
 */
public fun <T : Ord<T>> List<T>.cmpFromTArrayn(other: List<T>, n: Usize = other.size.toUsize()): Ordering = this.cmpFromTArrayn(other, n)

public fun <T : Clone<T>> List<T>.cloneFromTArrayn(n: Usize = Usize.ZERO): List<T> = specArrayCloneCloneT(this)

public fun <T : Clone<T>> MutableList<T>.cloneFromFromTArrayn(other: List<T>, n: Usize = Usize.ZERO) {
    this.cloneFromSlice(other)
}

public fun <T : Clone<T>> specArrayCloneCloneT(
    array: List<T>,
    n: Usize = array.size.toUsize(),
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): List<T> {
    var ptr: ConstPtr = array.asPtr()
    // SAFETY: Unless a panic occurs, fromFn will call the closure N times,
    // so our pointer arithmetic will be in bounds for the N-element array.
    // This works even for ZSTs, since in that case, add() is a no-op.
    return fromFn({
        run {
            val old = ptr
            ptr = ptr.add(Usize.ONE, typeLayoutT)
            (rustDerefPtr<T>(old)).clone()
        }
    }, n)
}

public fun <T : TrivialClone<T>> specArrayCloneCloneTSpecArrayClone(
    array: List<T>,
    n: Usize = array.size.toUsize(),
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): List<T> {
    // SAFETY: `TrivialClone` implies that this is equivalent to calling
    // `Clone` on every element.
    return read<List<T>>(NonNull.from(array).asPtr().asConstPtr(), typeLayoutT = FixedArrayTypeLayout(typeLayoutT, n.toIndex()))
}

public fun <T> defaultTArray32(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211111111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111111111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111111111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray3211111111111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn(), defaultTFn())

public fun <T> defaultTArray32111111111111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn(), defaultTFn())

public fun <T> defaultTArray321111111111111111111111111111111(defaultTFn: () -> T): List<T> where T : Default<T> = listOf(defaultTFn())

public fun <T> defaultTArray3211111111111111111111111111111111(): List<T> = listOf()

/**
 * Returns an array of the same size as `self`, with function `f` applied to each element
 * in order.
 *
 * If you don't necessarily need a new fixed-size array, consider using
 * [Iterator.map] instead.
 *
 * # Note on performance and stack usage
 *
 * Note that this method is *eager*.  It evaluates `f` all `N` times before
 * returning the new array.
 *
 * That means that `arr.map(f).map(g)` is, in general, *not* equivalent to
 * `array.map(| x | g(f(x)))`, as the former calls `f` 4 times then `g` 4 times,
 * whereas the latter interleaves the calls (`fgfgfgfg`).
 *
 * A consequence of this is that it can have fairly-high stack usage, especially
 * in debug mode or for long arrays.  The backend may be able to optimize it
 * away, but especially for complicated mappings it might not be able to.
 *
 * If you're doing a one-step `map` and really want an array as the result,
 * then absolutely use this method.  Its implementation uses a bunch of tricks
 * to help the optimizer handle it well.  Particularly for simple arrays,
 * like `[UByte; 3]` or `[Float; 4]`, there's nothing to be concerned about.
 *
 * However, if you don't actually need an *array* of the results specifically,
 * just to process them, then you likely want [Iterator.map] instead.
 *
 * For example, rather than doing an array-to-array map of all the elements
 * in the array up-front and only iterating after that completes,
 *
 * ```kotlin
 * for (x in myArray.map(f)) {
 *     // ...
 * }
 * ```
 *
 * It's often better to use an iterator along the lines of
 *
 * ```kotlin
 * for (x in myArray.intoIter().map(f)) {
 *     // ...
 * }
 * ```
 *
 * as that's more likely to avoid large temporaries.
 *
 * # Examples
 *
 * ```kotlin
 * val x = listOf(1, 2, 3)
 * val y = x.map({ v -> v + 1 })
 * check(y == listOf(2, 3, 4))
 * val x1 = listOf(1, 2, 3)
 * var temp = 0
 * val y1 = x1.map({ v ->
 *     temp += 1
 *     v * temp
 * })
 * check(y1 == listOf(1, 4, 9))
 * val x2 = listOf("Ferris", "Bueller's", "Day", "Off")
 * val y2 = x2.map({ v -> v.length })
 * check(y2 == listOf(6, 9, 3, 3))
 * ```
 */
public fun <T, U> List<T>.map(f: (T) -> U, n: Usize = Usize.ZERO): List<U> = this.tryMap(NeverShortCircuit.wrapMut1(f), n, fromOutputTryTypeFn = { wArg0: List<U> -> NeverShortCircuit.fromOutput(wArg0) }, fromResidualTryTypeFn = { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<List<U>>(wArg0) }).value

/**
 * A fallible function `f` applied to each element on array `self` in order to
 * return an array the same size as `self` or the first error encountered.
 *
 * The return type of this function depends on the return type of the closure.
 * If you return `Result<T, E>` from the closure, you'll get a `Result<[T; N], E>`.
 * If you return `Option<T>` from the closure, you'll get an `Option<[T; N]>`.
 *
 * # Examples
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.num.NonZero
 *
 * @feature(arrayTryMap)
 * internal fun doctestEntry() {
 *     val a = listOf("1", "2", "3")
 *     val b = a.tryMap({ v -> v.parse<UInt>() }).unwrap().map({ v -> v + 1 })
 *     check(b == listOf(2, 3, 4))
 *     val a1 = listOf("1", "2a", "3")
 *     val b1 = a1.tryMap({ v -> v.parse<UInt>() })
 *     check(b1.isErr())
 *     val z = listOf(1, 2, 0, 3, 4)
 *     check(z.tryMap(NonZero.new) == null)
 *     val a2 = listOf(1, 2, 3)
 *     val b2 = a2.tryMap(NonZero.new)
 *     val c = b2.map({ x -> x.map(NonZero.get) })
 *     check(c == a2)
 * }
 * ```
 */
public fun <Output, Residual, TryType, T, R> List<T>.tryMap(f: (T) -> R, n: Usize = Usize.ZERO, fromOutputTryTypeFn: (List<Output>) -> TryType, fromResidualTryTypeFn: (Residual) -> TryType): TryType where R : Try<R, Output, Residual>, TryType : Try<TryType, List<Output>, Residual> {
    val me = ManuallyDrop.new(this)
    // SAFETY: tryFromFn calls `f` N times.
    val f1 = Drain.new(me, f, n)
    return tryFromFn({ fnArg0 -> f1.callMut(fnArg0) }, n, fromOutputTryTypeFn = fromOutputTryTypeFn, fromResidualTryTypeFn = fromResidualTryTypeFn)
}

/**
 * Returns a slice containing the entire array. Equivalent to `s[..]`.
 */
public fun <T> List<T>.asSlice(n: Usize = Usize.ZERO): List<T> = this

/**
 * Returns a mutable slice containing the entire array. Equivalent to
 * `s[..]`.
 */
public fun <T> MutableList<T>.asMutSlice(n: Usize = Usize.ZERO): MutableList<T> = this

/**
 * Borrows each element and returns an array of references with the same
 * size as `self`.
 *
 * # Example
 *
 * ```kotlin
 * val floats = listOf(3.1, 2.7, -1.0)
 * val floatRefs: DoubleArray = floats.eachRef()
 * check(floatRefs == doubleArrayOf(3.1, 2.7, -1.0))
 * ```
 *
 * This method is particularly useful if combined with other methods, like
 * [`map`](#method.map). This way, you can avoid moving the original
 * array if its elements are not [Copy].
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 *
 * val strings = listOf(RustAllocString.from("Ferris"), RustAllocString.from("♥"), RustAllocString.from("Rust"))
 * val isAscii = strings.eachRef().map({ s -> s.isAscii() })
 * check(isAscii == listOf(true, false, true))
 * // We can still access the original array: it has not been moved.
 * check(strings.size == 3)
 * ```
 */
public fun <T> List<T>.eachRef(
    n: Usize = this.size.toUsize(),
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): List<T> {
    val buf =
        run {
            val repeatElem2 = ConstPtr(0L)
            MutableList(n.toIndex()) { repeatElem2 }
        }
    // Note(constTraitImpl): We would like to simply use iterators for this (as in the original implementation), but this is not allowed in constant expressions.
    var i = Usize.ZERO
    while (i < n) {
        buf[i.toIndex()] = addrOf(this[i.toIndex()])
        i += Usize.ONE
    }
    // SAFETY: `* const T` has the same layout as `T`, and we've also initialised each pointer as a valid reference.
    return transmuteWithLayouts<List<ConstPtr>, List<T>>(
        buf,
        fixedListTypeLayout(PrimitiveLayouts.constPtrLayout(64L), n.toIndex()),
        FixedArrayTypeLayout(typeLayoutT, n.toIndex()),
    )
}

/**
 * Borrows each element mutably and returns an array of mutable references
 * with the same size as `self`.
 *
 * # Example
 *
 * ```kotlin
 * val floats = mutableListOf(3.1, 2.7, -1.0)
 * val floatRefs: List<RustMutableReference<Double>> = floats.eachMut()
 * (floatRefs[0]).write(0.0)
 * check(floatRefs == listOf(RustMutableReference(allocateNativeCell(0.0, PrimitiveLayouts.F64), PrimitiveLayouts.F64), RustMutableReference(allocateNativeCell(2.7, PrimitiveLayouts.F64), PrimitiveLayouts.F64), RustMutableReference(allocateNativeCell(-1.0, PrimitiveLayouts.F64), PrimitiveLayouts.F64)))
 * check(floats == listOf(0.0, 2.7, -1.0))
 * ```
 */
public fun <T> MutableList<T>.eachMut(
    n: Usize = this.size.toUsize(),
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): List<T> {
    val buf =
        run {
            val repeatElem3 = MutPtr(0L)
            MutableList(n.toIndex()) { repeatElem3 }
        }
    // Note(constTraitImpl): We would like to simply use iterators for this (as in the original implementation), but this is not allowed in constant expressions.
    var i = Usize.ZERO
    while (i < n) {
        buf[i.toIndex()] = addrOfMut(this[i.toIndex()])
        i += Usize.ONE
    }
    // SAFETY: `* T` has the same layout as `T`, and we've also initialised each pointer as a valid reference.
    return transmuteWithLayouts<List<MutPtr>, List<T>>(
        buf,
        fixedListTypeLayout(PrimitiveLayouts.mutPtrLayout(64L), n.toIndex()),
        FixedArrayTypeLayout(typeLayoutT, n.toIndex()),
    )
}

/**
 * Divides one array reference into two at an index.
 *
 * The first will contain all indices from `[0, M)` (excluding
 * the index `M` itself) and the second will contain all
 * indices from `[M, N)` (excluding the index `N` itself).
 *
 * # Panics
 *
 * Panics if `M> N`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(splitArray)
 * internal fun doctestEntry() {
 *     val v = listOf(1, 2, 3, 4, 5, 6)
 *     run {
 *         val (left, right) = v.splitArrayRef(0)
 *         check(left == listOf())
 *         check(right == listOf(1, 2, 3, 4, 5, 6))
 *     }
 *     run {
 *         val (left1, right1) = v.splitArrayRef(2)
 *         check(left1 == listOf(1, 2))
 *         check(right1 == listOf(3, 4, 5, 6))
 *     }
 *     run {
 *         val (left2, right2) = v.splitArrayRef(6)
 *         check(left2 == listOf(1, 2, 3, 4, 5, 6))
 *         check(right2 == listOf())
 *     }
 * }
 * ```
 */
public fun <T> List<T>.splitArrayRef(n: Usize = Usize.ZERO, m: Usize = Usize.ZERO): Pair<List<T>, List<T>> = this.splitFirstChunk(m)!!

/**
 * Divides one mutable array reference into two at an index.
 *
 * The first will contain all indices from `[0, M)` (excluding
 * the index `M` itself) and the second will contain all
 * indices from `[M, N)` (excluding the index `N` itself).
 *
 * # Panics
 *
 * Panics if `M> N`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(splitArray)
 * internal fun doctestEntry() {
 *     val v = mutableListOf(1, 0, 3, 0, 5, 6)
 *     val (left, right) = v.splitArrayMut(2)
 *     check(left == listOf(1, 0))
 *     check(right == listOf(3, 0, 5, 6))
 *     left[1] = 2
 *     right[1] = 4
 *     check(v == listOf(1, 2, 3, 4, 5, 6))
 * }
 * ```
 */
public fun <T> MutableList<T>.splitArrayMut(n: Usize = Usize.ZERO, m: Usize = Usize.ZERO): Pair<List<T>, MutableList<T>> = this.splitFirstChunkMut(m)!!

/**
 * Divides one array reference into two at an index from the end.
 *
 * The first will contain all indices from `[0, N - M)` (excluding
 * the index `N - M` itself) and the second will contain all
 * indices from `[N - M, N)` (excluding the index `N` itself).
 *
 * # Panics
 *
 * Panics if `M> N`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(splitArray)
 * internal fun doctestEntry() {
 *     val v = listOf(1, 2, 3, 4, 5, 6)
 *     run {
 *         val (left, right) = v.rsplitArrayRef(0)
 *         check(left == listOf(1, 2, 3, 4, 5, 6))
 *         check(right == listOf())
 *     }
 *     run {
 *         val (left1, right1) = v.rsplitArrayRef(2)
 *         check(left1 == listOf(1, 2, 3, 4))
 *         check(right1 == listOf(5, 6))
 *     }
 *     run {
 *         val (left2, right2) = v.rsplitArrayRef(6)
 *         check(left2 == listOf())
 *         check(right2 == listOf(1, 2, 3, 4, 5, 6))
 *     }
 * }
 * ```
 */
public fun <T> List<T>.rsplitArrayRef(n: Usize = Usize.ZERO, m: Usize = Usize.ZERO): Pair<List<T>, List<T>> = this.splitLastChunk(m)!!

/**
 * Divides one mutable array reference into two at an index from the end.
 *
 * The first will contain all indices from `[0, N - M)` (excluding
 * the index `N - M` itself) and the second will contain all
 * indices from `[N - M, N)` (excluding the index `N` itself).
 *
 * # Panics
 *
 * Panics if `M> N`.
 *
 * # Examples
 *
 * ```kotlin
 * @feature(splitArray)
 * internal fun doctestEntry() {
 *     val v = mutableListOf(1, 0, 3, 0, 5, 6)
 *     val (left, right) = v.rsplitArrayMut(4)
 *     check(left == listOf(1, 0))
 *     check(right == listOf(3, 0, 5, 6))
 *     left[1] = 2
 *     right[1] = 4
 *     check(v == listOf(1, 2, 3, 4, 5, 6))
 * }
 * ```
 */
public fun <T> MutableList<T>.rsplitArrayMut(n: Usize = Usize.ZERO, m: Usize = Usize.ZERO): Pair<MutableList<T>, List<T>> = this.splitLastChunkMut(m)!!

public fun <I : Iterator<I, T>, T> I.specNextChunk(
    n: Usize = Usize.ZERO,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): Result<List<T>, IntoIter<T>> {
    val array = MutableList(n.toIndex()) { MaybeUninit.uninit(typeLayoutT) }
    val r = iterNextChunkErased(array, this)
    return when (r) {
        is Result.Ok<*, *> -> {
            Result.Ok<List<T>, IntoIter<T>>(MaybeUninit.arrayAssumeInit(array, n.toIndex()))
        }
        is Result.Err<*, *> -> {
            val initialized = r.errValue()
            Result.Err<List<T>, IntoIter<T>>(IntoIter.newUnchecked(array, Range(start = Usize.ZERO, end = initialized), n))
        }
    }
}

public fun <I, T> I.specNextChunkTN(
    n: Usize = Usize.ZERO,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): Result<List<T>, IntoIter<T>> where I : Iterator<I, T>, I : TrustedLen {
    val len = this.sizeHint().first
    val array = MutableList(n.toIndex()) { MaybeUninit.uninit(typeLayoutT) }
    return if (len < n) {
        write(array, this, len, n)
        Result.Err<List<T>, IntoIter<T>>(IntoIter.newUnchecked(array, Range(start = Usize.ZERO, end = len), n))
    } else {
        write(array, this, n, n)
        Result.Ok<List<T>, IntoIter<T>>(MaybeUninit.arrayAssumeInit(array, n.toIndex()))
    }
}

public fun <I : DoubleEndedIterator<I, T>, T> I.specNextChunkBack(
    n: Usize = Usize.ZERO,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): Result<List<T>, IntoIter<T>> {
    val array = MutableList(n.toIndex()) { MaybeUninit.uninit(typeLayoutT) }
    val r = iterNextChunkBackErased(array, this)
    return when (r) {
        is Result.Ok<*, *> -> {
            Result.Ok<List<T>, IntoIter<T>>(MaybeUninit.arrayAssumeInit(array, n.toIndex()))
        }
        is Result.Err<*, *> -> {
            val initialized = r.errValue()
            Result.Err<List<T>, IntoIter<T>>(IntoIter.newUnchecked(array, Range(start = n - initialized, end = n), n))
        }
    }
}

public fun <I, T> I.specNextChunkBackTN(
    n: Usize = Usize.ZERO,
    typeLayoutT: TypeLayout<T> = NativeHandleTypeLayout(),
): Result<List<T>, IntoIter<T>> where I : DoubleEndedIterator<I, T>, I : TrustedLen {
    val len = this.sizeHint().first
    val array = MutableList(n.toIndex()) { MaybeUninit.uninit(typeLayoutT) }
    return if (len < n) {
        writeBack(array, this, len, n)
        Result.Err<List<T>, IntoIter<T>>(IntoIter.newUnchecked(array, Range(start = n - len, end = n), n))
    } else {
        writeBack(array, this, n, n)
        Result.Ok<List<T>, IntoIter<T>>(MaybeUninit.arrayAssumeInit(array, n.toIndex()))
    }
}
