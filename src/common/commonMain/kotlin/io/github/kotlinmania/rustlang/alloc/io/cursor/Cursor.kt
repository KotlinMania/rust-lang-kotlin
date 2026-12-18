// port-lint: source io/cursor.rs
package io.github.kotlinmania.rustlang.alloc.io.cursor

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.boxed.Box
import io.github.kotlinmania.rustlang.alloc.io.error.fromError
import io.github.kotlinmania.rustlang.alloc.io.impls.read
import io.github.kotlinmania.rustlang.alloc.io.impls.readBuf
import io.github.kotlinmania.rustlang.alloc.io.impls.readBufExact
import io.github.kotlinmania.rustlang.alloc.io.impls.readExact
import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.tryExtendFromSliceOfBytes
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.alloc.Allocator
import io.github.kotlinmania.rustlang.core.convert.num.tryFrom
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedCursor
import io.github.kotlinmania.rustlang.core.io.cursor.Cursor
import io.github.kotlinmania.rustlang.core.io.cursor.sliceWrite
import io.github.kotlinmania.rustlang.core.io.cursor.sliceWriteAll
import io.github.kotlinmania.rustlang.core.io.cursor.sliceWriteAllVectored
import io.github.kotlinmania.rustlang.core.io.cursor.sliceWriteVectored
import io.github.kotlinmania.rustlang.core.io.cursor.split
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.ErrorKind
import io.github.kotlinmania.rustlang.core.io.error.SimpleMessage
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSliceMut
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.ptr.constptr.len
import io.github.kotlinmania.rustlang.core.ptr.mutptr.add
import io.github.kotlinmania.rustlang.core.ptr.mutptr.copyFrom
import io.github.kotlinmania.rustlang.core.ptr.mutptr.len
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.fromUtf8
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.rustlang.core.toUsize

public fun Cursor<List<UByte>>.read(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    val n =
        kotlin.run {
            val tryResult =
                run {
                    val mutSliceInit0 = (this.split().second)
                    val mutSliceRef1 =
                        object {
                            @Suppress("VarCouldBeVal")
                            var value: List<UByte> = mutSliceInit0
                        }
                    mutSliceRef1::value.read(buf)
                }
            when (tryResult) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        }
    this.setPosition(this.position() + n.toULong())
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(n)
}

public fun Cursor<List<UByte>>.readBuf(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    val prevWritten = cursor.written()
    kotlin.run {
        val tryResult =
            run {
                val mutSliceInit3 = (this.split().second)
                val mutSliceRef4 =
                    object {
                        @Suppress("VarCouldBeVal")
                        var value: List<UByte> = mutSliceInit3
                    }
                mutSliceRef4::value.readBuf(cursor.reborrow())
            }
        when (tryResult) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    }
    this.setPosition(this.position() + (cursor.written() - prevWritten).toULong())
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun Cursor<List<UByte>>.readVectored(bufs: MutableList<IoSliceMut>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    var nread = Usize.ZERO
    for (buf in bufs) {
        val n =
            when (val tryResult = this.read(buf.derefMut())) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        nread += n
        if (n < buf.deref().size.toUsize()) {
            break
        }
    }
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(nread)
}

public fun Cursor<List<UByte>>.isReadVectored(): Boolean = true

public fun Cursor<List<UByte>>.readExact(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    val result =
        run {
            val mutSliceInit6 = (this.split().second)
            val mutSliceRef7 =
                object {
                    @Suppress("VarCouldBeVal")
                    var value: List<UByte> = mutSliceInit6
                }
            mutSliceRef7::value.readExact(buf)
        }
    when (result) {
        is Result.Ok -> {
            this.setPosition(this.position() + buf.size.toULong())
        }
        is Result.Err -> {
            this.setPosition(this.getRef().len().toULong())
        }
    }
    return result
}

public fun Cursor<List<UByte>>.readBufExact(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    val prevWritten = cursor.written()
    val result =
        run {
            val mutSliceInit9 = (this.split().second)
            val mutSliceRef10 =
                object {
                    @Suppress("VarCouldBeVal")
                    var value: List<UByte> = mutSliceInit9
                }
            mutSliceRef10::value.readBufExact(cursor.reborrow())
        }
    this.setPosition(this.position() + (cursor.written() - prevWritten).toULong())
    return result
}

public fun Cursor<List<UByte>>.readToEnd(buf: Vec<UByte, Global>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    val content = this.split().second
    val len = content.size.toUsize()
    when (val tryResult = buf.tryReserve(len)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    when (val tryResult = buf.tryExtendFromSliceOfBytes(content)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    this.setPosition(this.position() + len.toULong())
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(len)
}

public fun Cursor<List<UByte>>.readToString(buf: RustAllocString): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    val content =
        when (val tryResult = fromUtf8(this.split().second).mapErr({ Error.INVALID_UTF8 })) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    val len = content.len()
    when (val tryResult = buf.tryReserve(len)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    when (val tryResult = buf.tryPushStr(content)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    this.setPosition(this.position() + len.toULong())
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(len)
}

public fun Cursor<List<UByte>>.fillBuf(): io.github.kotlinmania.rustlang.core.io.error.Result<List<UByte>> = Result.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(this.split().second)

public fun Cursor<List<UByte>>.consume(amt: Usize) {
    this.setPosition(this.position() + amt.toULong())
}

/**
 * Reserves the required space, and pads the vec with 0s if necessary.
 */
internal fun <A : Allocator> reserveAndPad(posMut: RustMutableReference<ULong>, vec: Vec<UByte, A>, bufLen: Usize): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    val pos: Usize =
        when (
            val tryResult =
                Usize.tryFrom((posMut).read()).mapErr({
                    Error.fromStaticMessage(SimpleMessage(kind = ErrorKind.InvalidInput, message = "cursor position exceeds maximum possible vector length"))
                })
        ) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    // For safety reasons, we don't want these numbers to overflow
    // otherwise our allocation won't be enough
    val desiredCap = pos.saturatingAdd(bufLen)
    if (desiredCap > vec.capacity()) {
        when (val tryResult = vec.tryReserve(desiredCap - vec.len())) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
        }
    }
    // Pad if pos is above the current len.
    if (pos > vec.len()) {
        val diff = pos - vec.len()
        // Unfortunately, `resize()` would suffice but the optimiser does not
        // realise the `reserve` it does can be eliminated. So we do it manually
        // to eliminate that extra branch
        val spare = vec.spareCapacityMut()
        check(spare.size.toUsize() >= diff)
        // SAFETY: we have allocated enough capacity for this.
        // And we are only writing, not reading
        run {
            spare.subList(0, diff.toCount()).fill(MaybeUninit.new(0u.toUByte(), PrimitiveLayouts.U8))
            vec.setLen(pos)
        }
    }
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(pos)
}

/**
 * Writes the slice to the vec without allocating.
 *
 * # Safety
 *
 * `vec` must have `buf.len()` spare capacity.
 */
internal fun <A> vecWriteAllUnchecked(pos: Usize, vec: Vec<UByte, A>, buf: List<UByte>): Usize where A : Allocator {
    check(vec.capacity() >= pos + buf.size.toUsize())
    // SAFETY: Upheld by caller.
    vec.asMutPtr().add(pos, PrimitiveLayouts.U8).copyFrom(buf.asPtr(), buf.size.toUsize(), PrimitiveLayouts.U8)
    return pos + buf.size.toUsize()
}

/**
 * Resizing `writeAll` implementation for [Cursor].
 *
 * Cursor is allowed to have a pre-allocated and initialised
 * vector body, but with a position of 0. This means the [Write]
 * will overwrite the contents of the vec.
 *
 * This also allows for the vec body to be empty, but with a position of N.
 * This means that [Write] will pad the vec with 0 initially,
 * before writing anything from that point
 */
internal fun <A> vecWriteAll(posMut: RustMutableReference<ULong>, vec: Vec<UByte, A>, buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where A : Allocator {
    val posMut1 = posMut
    val bufLen = buf.size.toUsize()
    var pos =
        when (val tryResult = reserveAndPad(posMut1, vec, bufLen)) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    // Write the buf then progress the vec forward if necessary
    // SAFETY: we have ensured that the capacity is available
    // and that all bytes get written up to pos
    run {
        pos = vecWriteAllUnchecked(pos, vec, buf)
        if (pos > vec.len()) {
            vec.setLen(pos)
        }
    }
    // Bump us forward
    (posMut1).let { targetPlace ->
        var currentValue = targetPlace.read()
        currentValue += (bufLen.toULong())
        targetPlace.write(currentValue)
    }
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(bufLen)
}

/**
 * Resizing `writeAllVectored` implementation for [Cursor].
 *
 * Cursor is allowed to have a pre-allocated and initialised
 * vector body, but with a position of 0. This means the [Write]
 * will overwrite the contents of the vec.
 *
 * This also allows for the vec body to be empty, but with a position of N.
 * This means that [Write] will pad the vec with 0 initially,
 * before writing anything from that point
 */
internal fun <A> vecWriteAllVectored(posMut: RustMutableReference<ULong>, vec: Vec<UByte, A>, bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where A : Allocator {
    val posMut1 = posMut
    // For safety reasons, we don't want this sum to overflow ever.
    // If this saturates, the reserve should panic to avoid any unsound writing.
    val bufLen = bufs.fold(Usize.ZERO, { a, b -> a.saturatingAdd(b.deref().size.toUsize()) })
    var pos =
        when (val tryResult = reserveAndPad(posMut1, vec, bufLen)) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    // Write the buf then progress the vec forward if necessary.
    // SAFETY: We have ensured that the capacity is available
    // and that all bytes get written up to the last pos
    run {
        for (buf in bufs) {
            pos = vecWriteAllUnchecked(pos, vec, buf.deref())
        }
        if (pos > vec.len()) {
            vec.setLen(pos)
        }
    }
    // Bump us forward
    (posMut1).let { targetPlace ->
        var currentValue = targetPlace.read()
        currentValue += (bufLen.toULong())
        targetPlace.write(currentValue)
    }
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(bufLen)
}

public fun <A> writeThroughCursorWriteVecUByteA(thisRef: Cursor<Vec<UByte, A>>, buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    return vecWriteAll(pos, inner, buf)
}

public fun <A> writeThroughCursorWriteVectoredVecUByteA(thisRef: Cursor<Vec<UByte, A>>, bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    return vecWriteAllVectored(pos, inner, bufs)
}

public fun <A> writeThroughCursorIsWriteVectoredVecUByteA(thisRef: Cursor<Vec<UByte, A>>): Boolean where A : Allocator = true

public fun <A> writeThroughCursorWriteAllVecUByteA(thisRef: Cursor<Vec<UByte, A>>, buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    when (val tryResult = vecWriteAll(pos, inner, buf)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
    }
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A> writeThroughCursorWriteAllVectoredVecUByteA(thisRef: Cursor<Vec<UByte, A>>, bufs: MutableList<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    when (val tryResult = vecWriteAllVectored(pos, inner, bufs)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
    }
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A> writeThroughCursorFlushVecUByteA(thisRef: Cursor<Vec<UByte, A>>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where A : Allocator = Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

public fun <A> writeThroughCursorWriteVecUByteAWriteThroughCursor(thisRef: Cursor<Vec<UByte, A>>, buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    return vecWriteAll(pos, inner, buf)
}

public fun <A> writeThroughCursorWriteVectoredVecUByteAWriteThroughCursor(thisRef: Cursor<Vec<UByte, A>>, bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    return vecWriteAllVectored(pos, inner, bufs)
}

public fun <A> writeThroughCursorIsWriteVectoredVecUByteAWriteThroughCursor(thisRef: Cursor<Vec<UByte, A>>): Boolean where A : Allocator = true

public fun <A> writeThroughCursorWriteAllVecUByteAWriteThroughCursor(thisRef: Cursor<Vec<UByte, A>>, buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    when (val tryResult = vecWriteAll(pos, inner, buf)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
    }
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A> writeThroughCursorWriteAllVectoredVecUByteAWriteThroughCursor(thisRef: Cursor<Vec<UByte, A>>, bufs: MutableList<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    when (val tryResult = vecWriteAllVectored(pos, inner, bufs)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
    }
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <A> writeThroughCursorFlushVecUByteAWriteThroughCursor(thisRef: Cursor<Vec<UByte, A>>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where A : Allocator = Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

public fun <A> writeThroughCursorWriteBoxUByteSliceA(thisRef: Cursor<Box<List<UByte>, A>>, buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    return sliceWrite(pos, ((inner).derefMut() as MutableList<UByte>), buf)
}

public fun <A> writeThroughCursorWriteVectoredBoxUByteSliceA(thisRef: Cursor<Box<List<UByte>, A>>, bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    return sliceWriteVectored(pos, ((inner).derefMut() as MutableList<UByte>), bufs)
}

public fun <A> writeThroughCursorIsWriteVectoredBoxUByteSliceA(thisRef: Cursor<Box<List<UByte>, A>>): Boolean where A : Allocator = true

public fun <A> writeThroughCursorWriteAllBoxUByteSliceA(thisRef: Cursor<Box<List<UByte>, A>>, buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    return sliceWriteAll(pos, ((inner).derefMut() as MutableList<UByte>), buf)
}

public fun <A> writeThroughCursorWriteAllVectoredBoxUByteSliceA(thisRef: Cursor<Box<List<UByte>, A>>, bufs: MutableList<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where A : Allocator {
    val (pos, inner) = thisRef.intoPartsMut()
    return sliceWriteAllVectored(pos, ((inner).derefMut() as MutableList<UByte>), bufs)
}

public fun <A> writeThroughCursorFlushBoxUByteSliceA(thisRef: Cursor<Box<List<UByte>, A>>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> where A : Allocator = Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
