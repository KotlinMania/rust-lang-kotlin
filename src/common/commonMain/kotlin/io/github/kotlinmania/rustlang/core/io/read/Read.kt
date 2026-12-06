// port-lint: source io/read.rs
package io.github.kotlinmania.rustlang.core.io.read

import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSliceMut
import io.github.kotlinmania.rustlang.core.str.fromUtf8
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

private const val READ_CHUNK_SIZE: Int = 4096

/**
 * The `Read` trait allows for reading bytes from a source.
 *
 * Implementors of the `Read` trait are called 'readers'.
 * Readers are defined by one required method, [read]. Each call to [read]
 * will attempt to pull bytes from this source into a provided buffer.
 */
public interface Read<T> {
    /**
     * Pull some bytes from this source into the specified buffer, returning
     * how many bytes were read.
     */
    public fun read(buf: MutableList<UByte>): Result<Int>

    /**
     * Like [read], except that it reads into a slice of buffers.
     *
     * Data is copied to fill each buffer in order, with the final buffer
     * written to possibly being only partially filled.
     */
    public fun readVectored(bufs: MutableList<IoSliceMut>): Result<Int> =
        defaultReadVectored({ b -> this.read(b) }, bufs)

    /**
     * Determines if this reader has an efficient [readVectored] implementation.
     */
    public fun isReadVectored(): Boolean = false

    /**
     * Read all bytes until EOF in this source, placing them into [buf].
     */
    public fun readToEnd(buf: MutableList<UByte>): Result<Int> =
        defaultReadToEnd({ b -> this.read(b) }, buf)

    /**
     * Read all bytes until EOF in this source, appending them to [buf].
     */
    public fun readToString(buf: StringBuilder): Result<Int> =
        defaultReadToString({ b -> this.readToEnd(b) }, buf)

    /**
     * Read all bytes until EOF in this source and validate UTF-8.
     */
    public fun readToString(buf: String): Result<Int> {
        val bytes = mutableListOf<UByte>()
        val result = this.readToEnd(bytes)
        return when (result) {
            is RustResult.Ok<*, *> -> {
                if (fromUtf8(bytes).isOk()) {
                    RustResult.Ok<Int, Error>(bytes.size)
                } else {
                    RustResult.Err<Int, Error>(Error.INVALID_UTF8)
                }
            }
            is RustResult.Err<*, *> -> {
                RustResult.Err<Int, Error>(result.errValue())
            }
        }
    }

    /**
     * Read the exact number of bytes required to fill [buf].
     */
    public fun readExact(buf: MutableList<UByte>): Result<Unit> =
        defaultReadExact({ b -> this.read(b) }, buf)

    /**
     * Creates a "by reference" adaptor for this instance of `Read`.
     */
    @Suppress("UNCHECKED_CAST")
    public fun byRef(): T = (this as T)
}

/**
 * Default implementation of [Read.readVectored].
 */
public fun defaultReadVectored(
    read: (MutableList<UByte>) -> Result<Int>,
    bufs: MutableList<IoSliceMut>,
): Result<Int> {
    val firstNonEmpty = bufs.firstOrNull { b -> b.deref().isNotEmpty() }
    val slice = firstNonEmpty?.derefMut() ?: mutableListOf()
    return read(slice)
}

/**
 * Default implementation of [Read.readToEnd].
 */
public fun defaultReadToEnd(
    read: (MutableList<UByte>) -> Result<Int>,
    buf: MutableList<UByte>,
): Result<Int> {
    var total = 0
    while (true) {
        val chunk = MutableList(READ_CHUNK_SIZE) { 0u.toUByte() }
        val result = read(chunk)
        when {
            result is RustResult.Ok<*, *> -> {
                val n = result.okValue()
                if (n == 0) {
                    return RustResult.Ok<Int, Error>(total)
                }
                for (i in 0 until n) {
                    buf.add(chunk[i])
                }
                total += n
            }
            result is RustResult.Err<*, *> && result.errValue().isInterrupted() -> Unit
            else -> {
                return RustResult.Err<Int, Error>(result.errValue())
            }
        }
    }
}

/**
 * Default implementation of [Read.readToString].
 */
public fun defaultReadToString(
    readToEnd: (MutableList<UByte>) -> Result<Int>,
    buf: StringBuilder,
): Result<Int> {
    val bytes = mutableListOf<UByte>()
    val result = readToEnd(bytes)
    return when (result) {
        is RustResult.Ok<*, *> -> {
            when (val utf8 = fromUtf8(bytes)) {
                is RustResult.Ok<*, *> -> {
                    buf.append(utf8.okValue())
                    RustResult.Ok<Int, Error>(bytes.size)
                }
                is RustResult.Err<*, *> -> {
                    RustResult.Err<Int, Error>(Error.INVALID_UTF8)
                }
            }
        }
        is RustResult.Err<*, *> -> {
            RustResult.Err<Int, Error>(result.errValue())
        }
    }
}

/**
 * Default implementation of [Read.readExact].
 */
public fun defaultReadExact(
    read: (MutableList<UByte>) -> Result<Int>,
    buf: MutableList<UByte>,
): Result<Unit> {
    var pos = 0
    val len = buf.size
    while (pos < len) {
        val remaining = len - pos
        val chunk = MutableList(remaining) { 0u.toUByte() }
        val result = read(chunk)
        when {
            result is RustResult.Ok<*, *> -> {
                val n = result.okValue()
                if (n == 0) {
                    return RustResult.Err<Unit, Error>(Error.READ_EXACT_EOF)
                }
                for (i in 0 until n) {
                    buf[pos + i] = chunk[i]
                }
                pos += n
            }
            result is RustResult.Err<*, *> && result.errValue().isInterrupted() -> Unit
            else -> {
                return RustResult.Err<Unit, Error>(result.errValue())
            }
        }
    }
    return RustResult.Ok<Unit, Error>(Unit)
}
