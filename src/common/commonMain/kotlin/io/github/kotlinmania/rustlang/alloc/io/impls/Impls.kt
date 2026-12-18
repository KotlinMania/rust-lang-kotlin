// port-lint: source io/impls.rs
package io.github.kotlinmania.rustlang.alloc.io.impls

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.boxed.Box
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.VecDeque
import io.github.kotlinmania.rustlang.alloc.io.bufread.BufRead
import io.github.kotlinmania.rustlang.alloc.io.error.fromError
import io.github.kotlinmania.rustlang.alloc.io.read.Read
import io.github.kotlinmania.rustlang.alloc.io.read.appendToString
import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.tryExtendFromSliceOfBytes
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.fmt.Arguments
import io.github.kotlinmania.rustlang.core.io.IoHandle
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedCursor
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSliceMut
import io.github.kotlinmania.rustlang.core.io.seek.Seek
import io.github.kotlinmania.rustlang.core.io.seek.SeekFrom
import io.github.kotlinmania.rustlang.core.io.sizehint.SizeHint
import io.github.kotlinmania.rustlang.core.io.write.Write
import io.github.kotlinmania.rustlang.core.ops.range.Bound
import io.github.kotlinmania.rustlang.core.ops.range.RangeBounds
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.slice.splitAt
import io.github.kotlinmania.rustlang.core.slice.splitAtChecked
import io.github.kotlinmania.rustlang.core.slice.splitAtMutChecked
import io.github.kotlinmania.rustlang.core.str.fromUtf8
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.rustlang.core.toUsize

public fun <R : Read<R>, A : Allocator> Box<R, A>.read(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.deref().read(buf)

public fun <R : Read<R>, A : Allocator> Box<R, A>.readBuf(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.deref().readBuf(cursor)

public fun <R : Read<R>, A : Allocator> Box<R, A>.readVectored(bufs: MutableList<IoSliceMut>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.deref().readVectored(bufs)

public fun <R : Read<R>, A : Allocator> Box<R, A>.isReadVectored(): Boolean = this.deref().isReadVectored()

public fun <R : Read<R>, A : Allocator> Box<R, A>.readToEnd(buf: Vec<UByte, Global>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.deref().readToEnd(buf)

public fun <R : Read<R>, A : Allocator> Box<R, A>.readToString(buf: RustAllocString): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.deref().readToString(buf)

public fun <R : Read<R>, A : Allocator> Box<R, A>.readExact(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.deref().readExact(buf)

public fun <R : Read<R>, A : Allocator> Box<R, A>.readBufExact(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.deref().readBufExact(cursor)

public fun <T : SizeHint, A : Allocator> Box<T, A>.lowerBound(): Usize = this.deref().lowerBound()

public fun <T : SizeHint, A : Allocator> Box<T, A>.upperBound(): Usize? = this.deref().upperBound()

public fun <W : Write<W>, A : Allocator> Box<W, A>.write(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.deref().write(buf)

public fun <W : Write<W>, A : Allocator> Box<W, A>.writeVectored(bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.deref().writeVectored(bufs)

public fun <W : Write<W>, A : Allocator> Box<W, A>.isWriteVectored(): Boolean = this.deref().isWriteVectored()

public fun <W : Write<W>, A : Allocator> Box<W, A>.flush(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.deref().flush()

public fun <W : Write<W>, A : Allocator> Box<W, A>.writeAll(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.deref().writeAll(buf)

public fun <W : Write<W>, A : Allocator> Box<W, A>.writeAllVectored(bufs: MutableList<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.deref().writeAllVectored(bufs)

public fun <W : Write<W>, A : Allocator> Box<W, A>.writeFmt(fmt: Arguments): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.deref().writeFmt(fmt)

public fun <S : Seek, A : Allocator> Box<S, A>.seek(pos: SeekFrom): io.github.kotlinmania.rustlang.core.io.error.Result<ULong> = this.deref().seek(pos)

public fun <S : Seek, A : Allocator> Box<S, A>.rewind(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.deref().rewind()

public fun <S : Seek, A : Allocator> Box<S, A>.streamLen(): io.github.kotlinmania.rustlang.core.io.error.Result<ULong> = this.deref().streamLen()

public fun <S : Seek, A : Allocator> Box<S, A>.streamPosition(): io.github.kotlinmania.rustlang.core.io.error.Result<ULong> = this.deref().streamPosition()

public fun <S : Seek, A : Allocator> Box<S, A>.seekRelative(offset: Long): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.deref().seekRelative(offset)

public fun <B : BufRead<B>, A : Allocator> Box<B, A>.fillBuf(): io.github.kotlinmania.rustlang.core.io.error.Result<List<UByte>> = this.deref().fillBuf()

public fun <B : BufRead<B>, A : Allocator> Box<B, A>.consume(amt: Usize) {
    this.deref().consume(amt)
}

public fun <B : BufRead<B>, A : Allocator> Box<B, A>.hasDataLeft(): io.github.kotlinmania.rustlang.core.io.error.Result<Boolean> = this.deref().hasDataLeft()

public fun <B : BufRead<B>, A : Allocator> Box<B, A>.readUntil(byte: UByte, buf: Vec<UByte, Global>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.deref().readUntil(byte, buf)

public fun <B : BufRead<B>, A : Allocator> Box<B, A>.skipUntil(byte: UByte): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.deref().skipUntil(byte)

public fun <B : BufRead<B>, A : Allocator> Box<B, A>.readLine(buf: RustAllocString): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.deref().readLine(buf)

// =============================================================================
// In-memory buffer implementations

/**
 * Read is implemented for `[UByte]` by copying from the slice.
 *
 * Note that reading updates the slice to point to the yet unread part.
 * The slice will be empty when EOF is reached.
 */
public fun kotlin.reflect.KMutableProperty0<List<UByte>>.read(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    var selfMut by this
    val amt = min(buf.size, selfMut.size).toUsize()
    val (a, b) = selfMut.splitAt(amt)
    // First check if the amount of bytes we want to read is small:
    // `copyFromSlice` will generally expand to a call to `memcpy`, and
    // for a single byte the overhead is significant.
    if (amt == Usize.ONE) {
        buf[0] = a[0]
    } else {
        run {
            val dstTmp0 = buf
            val srcTmp0 = a
            for (idxTmp0 in srcTmp0.indices) dstTmp0[idxTmp0] = srcTmp0[idxTmp0]
        }
    }
    selfMut = b
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(amt)
}

public fun kotlin.reflect.KMutableProperty0<List<UByte>>.readBuf(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    var selfMut by this
    val amt = minOf(cursor.capacity(), selfMut.size.toUsize())
    val (a, b) = selfMut.splitAt(amt)
    cursor.append(a)
    selfMut = b
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun kotlin.reflect.KMutableProperty0<List<UByte>>.readVectored(bufs: MutableList<IoSliceMut>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    var selfMut by this
    var nread = Usize.ZERO
    for (buf in bufs) {
        nread +=
            kotlin.run {
                val tryResult =
                    (
                        (
                            object {
                                @Suppress("VarCouldBeVal")
                                var borrowedSlice: List<UByte>
                                    get() = selfMut
                                    set(newSlice) {
                                        selfMut = newSlice
                                    }
                            }
                        )::borrowedSlice
                    ).read(buf.derefMut())
                ; when (tryResult) {
                    is Result.Ok -> tryResult.okValue()
                    is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
            }
        if (selfMut.isEmpty()) {
            break
        }
    }
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(nread)
}

public fun List<UByte>.isReadVectored(): Boolean = true

public fun kotlin.reflect.KMutableProperty0<List<UByte>>.readExact(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    var selfMut by this
    if (buf.size > selfMut.size) {
        // `readExact` makes no promise about the content of `buf` if it
        // fails so don't bother about that.
        selfMut = ((selfMut).subList(selfMut.size, (selfMut).size))
        return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.READ_EXACT_EOF)
    }
    val (a, b) = selfMut.splitAt(buf.size.toUsize())
    // First check if the amount of bytes we want to read is small:
    // `copyFromSlice` will generally expand to a call to `memcpy`, and
    // for a single byte the overhead is significant.
    if (buf.size == 1) {
        buf[0] = a[0]
    } else {
        run {
            val dstTmp1 = buf
            val srcTmp1 = a
            for (idxTmp1 in srcTmp1.indices) dstTmp1[idxTmp1] = srcTmp1[idxTmp1]
        }
    }
    selfMut = b
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun kotlin.reflect.KMutableProperty0<List<UByte>>.readBufExact(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    var selfMut by this
    if (cursor.capacity() > selfMut.size.toUsize()) {
        // Append everything we can to the cursor.
        cursor.append(selfMut)
        selfMut = ((selfMut).subList(selfMut.size, (selfMut).size))
        return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.READ_EXACT_EOF)
    }
    val (a, b) = selfMut.splitAt(cursor.capacity())
    cursor.append(a)
    selfMut = b
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun kotlin.reflect.KMutableProperty0<List<UByte>>.readToEnd(buf: Vec<UByte, Global>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    var selfMut by this
    val len = selfMut.size.toUsize()
    when (val tryResult = buf.tryReserve(len)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    when (val tryResult = buf.tryExtendFromSliceOfBytes(selfMut)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    selfMut = ((selfMut).subList(len.toCount(), (selfMut).size))
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(len)
}

public fun kotlin.reflect.KMutableProperty0<List<UByte>>.readToString(buf: RustAllocString): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    var selfMut by this
    val content =
        when (val tryResult = fromUtf8(selfMut).mapErr({ Error.INVALID_UTF8 })) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    val len = selfMut.size.toUsize()
    when (val tryResult = buf.tryReserve(len)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    when (val tryResult = buf.tryPushStr(content)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    selfMut = ((selfMut).subList(len.toCount(), (selfMut).size))
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(len)
}

public fun List<UByte>.fillBuf(): io.github.kotlinmania.rustlang.core.io.error.Result<List<UByte>> = Result.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(this)

public fun kotlin.reflect.KMutableProperty0<List<UByte>>.consume(amt: Usize) {
    var selfMut by this
    selfMut = ((selfMut).subList(amt.toCount(), (selfMut).size))
}

/**
 * Write is implemented for `Vec<UByte>` by appending to the vector.
 * The vector will grow as needed.
 */
public fun <A : Allocator> Vec<UByte, A>.write(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    when (val tryResult = this.writeAll(buf)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
    }
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(buf.size.toUsize())
}

public fun <A : Allocator> Vec<UByte, A>.writeVectored(bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    val len = bufs.map({ b -> b.deref().size }).sum().toUsize()
    when (val tryResult = this.tryReserve(len)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    for (buf in bufs) {
        when (val tryResult = this.writeAll(buf.deref())) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    }
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(len)
}

public fun <A : Allocator> Vec<UByte, A>.isWriteVectored(): Boolean = true

public fun <A : Allocator> Vec<UByte, A>.writeAll(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    when (val tryResult = this.tryExtendFromSliceOfBytes(buf)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A : Allocator> Vec<UByte, A>.writeAllVectored(bufs: MutableList<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    when (val tryResult = this.writeVectored(bufs)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
    }
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A : Allocator> Vec<UByte, A>.flush(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

/**
 * Read is implemented for `VecDeque<UByte>` by consuming bytes from the front of the `VecDeque`.
 */

/**
 * Fill `buf` with the contents of the "front" slice as returned by
 * [`asSlices`][VecDeque.asSlices]. If the contained byte slices of the `VecDeque` are
 * discontiguous, multiple calls to `read` will be needed to read the entire content.
 */
public fun <A : Allocator> VecDeque<UByte, A>.read(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    var (front, _) = this.asSlices()
    val n =
        kotlin.run {
            val tryResult =
                run {
                    val mutSliceRef2 =
                        object {
                            @Suppress("VarCouldBeVal")
                            var value: List<UByte> = front
                        }
                    val mutSliceRes3 = mutSliceRef2::value.read(buf)
                    front = mutSliceRef2.value
                    mutSliceRes3
                }
            when (tryResult) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        }
    this.drain(
        run {
            val rEnd: Usize = n
            object : RangeBounds<Usize> {
                override fun startBound(): Bound<Usize> = Bound.Unbounded()
                override fun endBound(): Bound<Usize> = Bound.Excluded(rEnd)
            }
        },
    )
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(n)
}

public fun <A : Allocator> VecDeque<UByte, A>.readExact(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    val (front, back) = this.asSlices()
    // Use only the front buffer if it is big enough to fill `buf`, else use
    // the back buffer too.
    when (val matchVal = buf.splitAtMutChecked(front.size.toUsize())) {
        null ->
            run {
                val dstTmp4 = buf
                val srcTmp4 = ((front).subList(0, buf.size))
                for (idxTmp4 in srcTmp4.indices) dstTmp4[idxTmp4] = srcTmp4[idxTmp4]
            }
        else -> {
            val bufFront = matchVal.first
            val bufBack = matchVal.second
            when (val matchVal1 = back.splitAtChecked(bufBack.size.toUsize())) {
                null -> {
                    this.clear()
                    return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.READ_EXACT_EOF)
                }
                else -> {
                    val back1 = matchVal1.first
                    run {
                        val dstTmp5 = bufFront
                        val srcTmp5 = front
                        for (idxTmp5 in srcTmp5.indices) dstTmp5[idxTmp5] = srcTmp5[idxTmp5]
                    }
                    run {
                        val dstTmp6 = bufBack
                        val srcTmp6 = back1
                        for (idxTmp6 in srcTmp6.indices) dstTmp6[idxTmp6] = srcTmp6[idxTmp6]
                    }
                }
            }
        }
    }
    this.drain(
        run {
            val rEnd: Usize = buf.size.toUsize()
            object : RangeBounds<Usize> {
                override fun startBound(): Bound<Usize> = Bound.Unbounded()
                override fun endBound(): Bound<Usize> = Bound.Excluded(rEnd)
            }
        },
    )
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A : Allocator> VecDeque<UByte, A>.readBuf(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    var (front, _) = this.asSlices()
    val n = minOf(cursor.capacity(), front.size.toUsize())
    kotlin.run {
        val tryResult =
            run {
                val mutSliceRef7 =
                    object {
                        @Suppress("VarCouldBeVal")
                        var value: List<UByte> = front
                    }
                val mutSliceRes8 = mutSliceRef7::value.readBuf(cursor)
                front = mutSliceRef7.value
                mutSliceRes8
            }
        when (tryResult) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    }
    this.drain(
        run {
            val rEnd: Usize = n
            object : RangeBounds<Usize> {
                override fun startBound(): Bound<Usize> = Bound.Unbounded()
                override fun endBound(): Bound<Usize> = Bound.Excluded(rEnd)
            }
        },
    )
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A : Allocator> VecDeque<UByte, A>.readBufExact(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    val len = cursor.capacity()
    val (front, back) = this.asSlices()
    when (val matchVal = front.splitAtChecked(cursor.capacity())) {
        null -> {
            cursor.append(front)
            when (val matchVal1 = back.splitAtChecked(cursor.capacity())) {
                null -> {
                    cursor.append(back)
                    this.clear()
                    return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.READ_EXACT_EOF)
                }
                else -> {
                    val back1 = matchVal1.first
                    cursor.append(back1)
                }
            }
        }
        else -> {
            val front1 = matchVal.first
            cursor.append(front1)
        }
    }
    this.drain(
        run {
            val rEnd: Usize = len
            object : RangeBounds<Usize> {
                override fun startBound(): Bound<Usize> = Bound.Unbounded()
                override fun endBound(): Bound<Usize> = Bound.Excluded(rEnd)
            }
        },
    )
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A : Allocator> VecDeque<UByte, A>.readToEnd(buf: Vec<UByte, Global>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    // The total len is known upfront so we can reserve it in a single call.
    val len = this.len()
    when (val tryResult = buf.tryReserve(len)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    val (front, back) = this.asSlices()
    buf.extendFromSlice(front)
    buf.extendFromSlice(back)
    this.clear()
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(len)
}

public fun <A : Allocator> VecDeque<UByte, A>.readToString(buf: RustAllocString): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    // SAFETY: We only append to the buffer
    return appendToString(buf, { buf1: Vec<UByte, Global> -> this.readToEnd(buf1) })
}

/**
 * BufRead is implemented for `VecDeque<UByte>` by reading bytes from the front of the `VecDeque`.
 */

/**
 * Returns the contents of the "front" slice as returned by
 * [`asSlices`][VecDeque.asSlices]. If the contained byte slices of the `VecDeque` are
 * discontiguous, multiple calls to `fillBuf` will be needed to read the entire content.
 */
public fun <A : Allocator> VecDeque<UByte, A>.fillBuf(): io.github.kotlinmania.rustlang.core.io.error.Result<List<UByte>> {
    val (front, _) = this.asSlices()
    return Result.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(front)
}

public fun <A : Allocator> VecDeque<UByte, A>.consume(amt: Usize) {
    this.drain(
        run {
            val rEnd: Usize = amt
            object : RangeBounds<Usize> {
                override fun startBound(): Bound<Usize> = Bound.Unbounded()
                override fun endBound(): Bound<Usize> = Bound.Excluded(rEnd)
            }
        },
    )
}

/**
 * Write is implemented for `VecDeque<UByte>` by appending to the `VecDeque`, growing it as needed.
 */
public fun <A : Allocator> VecDeque<UByte, A>.write(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    this.extend(buf)
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(buf.size.toUsize())
}

public fun <A : Allocator> VecDeque<UByte, A>.writeVectored(bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    val len = bufs.map({ b -> b.deref().size }).sum().toUsize()
    this.reserve(len)
    for (buf in bufs) {
        this.extend(buf.deref())
    }
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(len)
}

public fun <A : Allocator> VecDeque<UByte, A>.isWriteVectored(): Boolean = true

public fun <A : Allocator> VecDeque<UByte, A>.writeAll(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    this.extend(buf)
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A : Allocator> VecDeque<UByte, A>.writeAllVectored(bufs: MutableList<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    when (val tryResult = this.writeVectored(bufs)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
    }
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A : Allocator> VecDeque<UByte, A>.flush(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

public fun <W> W.write(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where W : Write<W>, W : IoHandle = (this).write(buf)

public fun <W> W.writeVectored(bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where W : Write<W>, W : IoHandle = (this).writeVectored(bufs)

public fun <W> W.isWriteVectored(): Boolean where W : Write<W>, W : IoHandle = this.isWriteVectored()

public fun <W> W.flush(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where W : Write<W>, W : IoHandle = (this).flush()

public fun <W> W.writeAll(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where W : Write<W>, W : IoHandle = (this).writeAll(buf)

public fun <W> W.writeAllVectored(bufs: MutableList<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where W : Write<W>, W : IoHandle = (this).writeAllVectored(bufs)

public fun <W> W.writeFmt(fmt: Arguments): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where W : Write<W>, W : IoHandle = (this).writeFmt(fmt)

public fun <S> S.seek(pos: SeekFrom): io.github.kotlinmania.rustlang.core.io.error.Result<ULong> where S : Seek, S : IoHandle = (this).seek(pos)

public fun <S> S.rewind(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where S : Seek, S : IoHandle = (this).rewind()

public fun <S> S.streamLen(): io.github.kotlinmania.rustlang.core.io.error.Result<ULong> where S : Seek, S : IoHandle = (this).streamLen()

public fun <S> S.streamPosition(): io.github.kotlinmania.rustlang.core.io.error.Result<ULong> where S : Seek, S : IoHandle = (this).streamPosition()

public fun <S> S.seekRelative(offset: Long): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where S : Seek, S : IoHandle = (this).seekRelative(offset)
