// port-lint: source io/impls.rs
package io.github.kotlinmania.rustlang.core.io.impls

import io.github.kotlinmania.rustlang.core.fmt.Arguments
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedCursor
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.append
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.capacity
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.io.write.defaultWriteFmt
import io.github.kotlinmania.rustlang.core.mem.take
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.slice.splitAtMut
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

// =============================================================================
// Forwarding implementations
public fun <T> T.lowerBound(): Int = this.lowerBound()

public fun <T> T.upperBound(): Int? = this.upperBound()

// =============================================================================
// In-memory buffer implementations
public fun List<UByte>.lowerBound(): Int = this.size

public fun List<UByte>.upperBound(): Int? = this.size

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
public fun MutableList<UByte>.write(data: List<UByte>): Result<Int> {
    var selfMut = this
    val amt = minOf(data.size, selfMut.size)
    val (a, b) = take(selfMut).splitAtMut(amt)
    a.copyFromSlice(((data).subList(0, amt)))
    selfMut = b
    return RustResult.Ok<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(amt)
}

public fun MutableList<UByte>.writeVectored(bufs: List<IoSlice>): Result<Int> {
    var nwritten = 0
    for (buf in bufs) {
        nwritten +=
            when (val tryResult = this.write(buf)) {
                is RustResult.Ok<*, *> -> tryResult.okValue()
                is RustResult.Err<*, *> -> return RustResult.Err<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        if (this.isEmpty()) {
            break
        }
    }
    return RustResult.Ok<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(nwritten)
}

public fun MutableList<UByte>.isWriteVectored(): Boolean = true

public fun MutableList<UByte>.writeAll(data: List<UByte>): Result<Unit> {
    return if (when (val tryResult = this.write(data)) {
            is RustResult.Ok<*, *> -> tryResult.okValue()
            is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        } < data.size
    ) {
        RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
    } else {
        RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }
}

public fun MutableList<UByte>.writeAllVectored(bufs: MutableList<IoSlice>): Result<Unit> {
    for (buf in bufs) {
        if (when (val tryResult = this.write(buf)) {
                is RustResult.Ok<*, *> -> tryResult.okValue()
                is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            } < buf.len()
        ) {
            return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
        }
    }
    return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun MutableList<UByte>.flush(): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

public fun BorrowedCursor<UByte>.write(buf: List<UByte>): Result<Int> {
    val amt = minOf(buf.size, this.capacity())
    this.append(((buf).subList(0, amt)))
    return RustResult.Ok<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(amt)
}

public fun BorrowedCursor<UByte>.writeVectored(bufs: List<IoSlice>): Result<Int> {
    var nwritten = 0
    for (buf in bufs) {
        val n =
            when (val tryResult = this.write(buf)) {
                is RustResult.Ok<*, *> -> tryResult.okValue()
                is RustResult.Err<*, *> -> return RustResult.Err<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        nwritten += n
        if (n < buf.len()) {
            break
        }
    }
    return RustResult.Ok<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(nwritten)
}

public fun BorrowedCursor<UByte>.isWriteVectored(): Boolean = true

public fun BorrowedCursor<UByte>.writeAll(buf: List<UByte>): Result<Unit> {
    return if (when (val tryResult = this.write(buf)) {
            is RustResult.Ok<*, *> -> tryResult.okValue()
            is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        } < buf.size
    ) {
        RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
    } else {
        RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }
}

public fun BorrowedCursor<UByte>.writeAllVectored(bufs: MutableList<IoSlice>): Result<Unit> {
    for (buf in bufs) {
        if (when (val tryResult = this.write(buf)) {
                is RustResult.Ok<*, *> -> tryResult.okValue()
                is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            } < buf.len()
        ) {
            return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
        }
    }
    return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun BorrowedCursor<UByte>.flush(): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

/**
 * Writes a formatted string into this writer, returning any error
 * encountered.
 *
 * This method is primarily used to interface with the
 * [formatArgs] macro, and it is rare that this should
 * explicitly be called. The [write] macro should be favored to
 * invoke this method instead.
 *
 * This function internally uses the [writeAll] method on
 * this trait and hence will continuously write data so long as no errors
 * are received. This also means that partial writes are not indicated in
 * this signature.
 *
 * [writeAll]: Write.writeAll
 *
 * # Errors
 *
 * This function will return any I/O error reported while formatting.
 *
 * # Examples
 *
 * ```kotlin
 * import std.fs.File
 * import std.io.prelude.*
 *
 * fun main(): Result<Unit> {
 *     var buffer = File.create("foo.txt").getOrElse { return Result.failure(it) }
 *     // this call
 *     buffer.append("${2}")
 *     // turns into this:
 *     buffer.writeFmt("${2}").getOrElse { return Result.failure(it) }
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun BorrowedCursor<UByte>.writeFmt(args: Arguments): Result<Unit> =
    when (val matchVal = args.asStaticallyKnownStr()) {
        null -> {
            defaultWriteFmt(this, args)
        }
        else -> {
            val s = matchVal
            this.writeAll(s.encodeToByteArray().map { it.toUByte() })
        }
    }

/**
 * Creates a "by reference" adapter for this instance of `Write`.
 *
 * The returned adapter also implements `Write` and will simply borrow this
 * current writer.
 *
 * # Examples
 *
 * ```kotlin
 * import std.fs.File
 * import std.io.Write
 *
 * fun main(): Result<Unit> {
 *     var buffer = File.create("foo.txt").getOrElse { return Result.failure(it) }
 *     val reference = buffer.byRef()
 *     // we can use reference just like our original buffer
 *     reference.writeAll("some bytes".encodeToByteArray()).getOrElse { return Result.failure(it) }
 *     return Result.success(Unit)
 * }
 * ```
 */
public fun BorrowedCursor<UByte>.byRef(): BorrowedCursor<UByte> = this
