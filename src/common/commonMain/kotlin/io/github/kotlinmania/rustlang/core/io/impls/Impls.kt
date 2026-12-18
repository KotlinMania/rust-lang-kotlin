// port-lint: source io/impls.rs
package io.github.kotlinmania.rustlang.core.io.impls

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedCursor
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.mem.take
import io.github.kotlinmania.rustlang.core.slice.copyFromSlice
import io.github.kotlinmania.rustlang.core.slice.splitAtMut
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

// =============================================================================
// In-memory buffer implementations
public fun List<UByte>.lowerBound(): Usize = this.size.toUsize()

public fun List<UByte>.upperBound(): Usize? = this.size.toUsize()

/**
 * Write is implemented for `[UByte]` by copying into the slice, overwriting
 * its data.
 *
 * Note that writing updates the slice to point to the yet unwritten part.
 * The slice will be empty when it has been completely overwritten.
 *
 * If the number of bytes to be written exceeds the size of the slice, write operations will
 * return short writes: ultimately, `Ok(0)`; in this situation, `writeAll` returns an error of
 * kind `ErrorKind.WriteZero`.
 */
public fun MutableList<UByte>.write(data: List<UByte>): Result<Usize> {
    var selfMut = this
    val amt = minOf(data.size, selfMut.size)
    val (a, b) = take(selfMut, { mutableListOf() }).splitAtMut(amt.toUsize())
    a.copyFromSlice(((data).subList(0, amt)))
    selfMut = b
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(amt.toUsize())
}

public fun MutableList<UByte>.writeVectored(bufs: List<IoSlice>): Result<Usize> {
    var nwritten = Usize.ZERO
    for (buf in bufs) {
        nwritten +=
            when (val tryResult = this.write(buf.deref())) {
                is RustResult.Ok<*, *> -> tryResult.okValue()
                is RustResult.Err<*, *> -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        if (this.isEmpty()) {
            break
        }
    }
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(nwritten)
}

public fun MutableList<UByte>.isWriteVectored(): Boolean = true

public fun MutableList<UByte>.writeAll(data: List<UByte>): Result<Unit> {
    return if (when (val tryResult = this.write(data)) {
            is RustResult.Ok<*, *> -> tryResult.okValue()
            is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        } < data.size.toUsize()
    ) {
        RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
    } else {
        RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }
}

public fun MutableList<UByte>.writeAllVectored(bufs: MutableList<IoSlice>): Result<Unit> {
    for (buf in bufs) {
        if (when (val tryResult = this.write(buf.deref())) {
                is RustResult.Ok<*, *> -> tryResult.okValue()
                is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            } <
            buf
                .deref()
                .size
                .toUsize()
                .toUsize()
        ) {
            return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
        }
    }
    return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun MutableList<UByte>.flush(): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

public fun BorrowedCursor<UByte>.write(buf: List<UByte>): Result<Usize> {
    val amt = minOf(buf.size.toUsize(), this.capacity())
    this.append(((buf).subList(0, amt.toCount())))
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(amt)
}

public fun BorrowedCursor<UByte>.writeVectored(bufs: List<IoSlice>): Result<Usize> {
    var nwritten = Usize.ZERO
    for (buf in bufs) {
        val n =
            when (val tryResult = this.write(buf.deref())) {
                is RustResult.Ok<*, *> -> tryResult.okValue()
                is RustResult.Err<*, *> -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        nwritten += n
        if (n < buf.deref().size.toUsize()) {
            break
        }
    }
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(nwritten)
}

public fun BorrowedCursor<UByte>.isWriteVectored(): Boolean = true

public fun BorrowedCursor<UByte>.writeAll(buf: List<UByte>): Result<Unit> {
    return if (when (val tryResult = this.write(buf)) {
            is RustResult.Ok<*, *> -> tryResult.okValue()
            is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        } < buf.size.toUsize()
    ) {
        RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
    } else {
        RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }
}

public fun BorrowedCursor<UByte>.writeAllVectored(bufs: MutableList<IoSlice>): Result<Unit> {
    for (buf in bufs) {
        if (when (val tryResult = this.write(buf.deref())) {
                is RustResult.Ok<*, *> -> tryResult.okValue()
                is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            } < buf.deref().size.toUsize()
        ) {
            return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
        }
    }
    return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun BorrowedCursor<UByte>.flush(): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
