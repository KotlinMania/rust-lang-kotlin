// port-lint: source io/util.rs
package io.github.kotlinmania.rustlang.core.io.util

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.convert.num.tryFrom
import io.github.kotlinmania.rustlang.core.fmt.Arguments
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.io.error.ErrorKind
import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.io.seek.Seek
import io.github.kotlinmania.rustlang.core.io.seek.SeekFrom
import io.github.kotlinmania.rustlang.core.io.sizehint.SizeHint
import io.github.kotlinmania.rustlang.core.io.sizehint.lowerBound
import io.github.kotlinmania.rustlang.core.io.sizehint.upperBound
import io.github.kotlinmania.rustlang.core.io.write.Write
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedAddSigned
import io.github.kotlinmania.rustlang.core.num.checkedSignedDiff
import io.github.kotlinmania.rustlang.core.num.wrappingSub
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

/**
 * `Empty` ignores any data written via [Write], and will always be empty
 * (returning zero bytes) when read via [Read].
 *
 * [Read]: ../../std/io/trait.Read.html
 *
 * This struct is generally created by calling [empty]. Please
 * see the documentation of [empty] for more details.
 */
public open class Empty :
    SizeHint,
    Write<Empty>,
    Seek {
    public open fun clone(): Empty = Empty()

    public override fun upperBound(): Usize? = Usize.ZERO

    public override fun write(buf: List<UByte>): Result<Usize> = RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(buf.size.toUsize())

    public override fun writeVectored(bufs: List<IoSlice>): Result<Usize> {
        val totalLen = bufs.map({ b -> b.deref().size }).sum().toUsize()
        return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(totalLen)
    }

    public override fun isWriteVectored(): Boolean = true

    public override fun writeAll(buf: List<UByte>): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

    public override fun writeAllVectored(bufs: MutableList<IoSlice>): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

    public override fun writeFmt(args: Arguments): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

    public override fun flush(): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

    public override fun seek(pos: SeekFrom): Result<ULong> = RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(0uL)

    public override fun streamLen(): Result<ULong> = RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(0uL)

    public override fun streamPosition(): Result<ULong> = RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(0uL)

    public companion object
}

/**
 * Creates a value that is always at EOF for reads, and ignores all data written.
 *
 * All calls to [write] on the returned instance will return [Ok]
 * and the contents of the buffer will not be inspected.
 *
 * All calls to [read] from the returned reader will return [Ok].
 *
 * [Ok]: Ok
 * [Ok]: Ok
 *
 * [read]: ../../std/io/trait.Read.html#method.read
 *
 * # Examples
 *
 * ```kotlin
 * import std.io.Write
 *
 * val buffer = mutableListOf(1, 2, 3, 5, 8)
 * val numBytes = io.empty().write(buffer).unwrap()
 * check(numBytes == 5)
 * ```
 *
 * ```kotlin
 * import std.io.Read
 *
 * var buffer = ""
 * io.empty().readToString(buffer).unwrap()
 * check(buffer.isEmpty())
 * ```
 */
public fun empty(): Empty = Empty()

/**
 * A reader which yields one byte over and over and over and over and over and...
 *
 * This struct is generally created by calling [repeat]. Please
 * see the documentation of [repeat] for more details.
 */
public open class Repeat(
    public var byte: UByte,
) : SizeHint {
    public override fun lowerBound(): Usize = Usize.MAX

    public override fun upperBound(): Usize? = null

    public open fun fmt(f: StringBuilder): RustResult<Unit, Error> =
        run {
            DebugStruct(f, "Repeat").finishNonExhaustive()
            RustResult.Ok<Unit, Error>(Unit)
        }

    public companion object
}

/**
 * Creates an instance of a reader that infinitely repeats one byte.
 *
 * All reads from this reader will succeed by filling the specified buffer with
 * the given byte.
 *
 * # Examples
 *
 * ```kotlin
 * import std.io.Read
 *
 * var buffer = MutableList(3) { 0 }
 * io.repeat(0x5).readExact(buffer).unwrap()
 * check(buffer == listOf(0x5, 0x5, 0x5))
 * ```
 */
public fun repeat(byte: UByte): Repeat = Repeat(byte = byte)

/**
 * A writer which will move data into the void.
 *
 * This struct is generally created by calling [sink]. Please
 * see the documentation of [sink] for more details.
 */
public open class Sink : Write<Sink> {
    public open fun clone(): Sink = Sink()

    public override fun write(buf: List<UByte>): Result<Usize> = RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(buf.size.toUsize())

    public override fun writeVectored(bufs: List<IoSlice>): Result<Usize> {
        val totalLen = bufs.map({ b -> b.deref().size }).sum().toUsize()
        return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(totalLen)
    }

    public override fun isWriteVectored(): Boolean = true

    public override fun writeAll(buf: List<UByte>): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

    public override fun writeAllVectored(bufs: MutableList<IoSlice>): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

    public override fun writeFmt(args: Arguments): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

    public override fun flush(): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

    public companion object
}

/**
 * Creates an instance of a writer which will successfully consume all data.
 *
 * All calls to [write] on the returned instance will return [Ok]
 * and the contents of the buffer will not be inspected.
 *
 * [Ok]: Ok
 *
 * # Examples
 *
 * ```kotlin
 * import std.io.Write
 *
 * val buffer = mutableListOf(1, 2, 3, 5, 8)
 * val numBytes = io.sink().write(buffer).unwrap()
 * check(numBytes == 5)
 * ```
 */
public fun sink(): Sink = Sink()

/**
 * Adapter to chain together two readers.
 *
 * This struct is generally created by calling [chain] on a reader.
 * Please see the documentation of [chain] for more details.
 *
 * [chain]: ../../std/io/trait.Read.html#method.chain
 */
public open class Chain<T, U>(
    public var first: T,
    public var second: U,
    public var doneFirst: Boolean,
) : SizeHint {
    public override fun lowerBound(): Usize = this.first.lowerBound() + this.second.lowerBound()

    public override fun upperBound(): Usize? =
        run {
            val matchVal = Pair(this.first.upperBound(), this.second.upperBound())
            when {
                matchVal.first != null && matchVal.second != null -> {
                    val first = matchVal.first!!
                    val second = matchVal.second!!
                    first.checkedAdd(second)
                }
                else -> null
            }
        }

    /**
     * Consumes the `Chain`, returning the wrapped readers.
     *
     * # Examples
     *
     * ```kotlin
     * import std.fs.File
     * import std.io
     * import std.io.prelude.*
     *
     * fun main(): io.Result<Unit> {
     *     var fooFile = File.open("foo.txt").getOrElse { return Result.failure(it) }
     *     var barFile = File.open("bar.txt").getOrElse { return Result.failure(it) }
     *     val chain = fooFile.chain(barFile)
     *     val (fooFile1, barFile1) = chain.intoInner()
     *     return Result.success(Unit)
     * }
     * ```
     */
    public open fun intoInner(): Pair<T, U> = Pair(this.first, this.second)

    /**
     * Gets references to the underlying readers in this `Chain`.
     *
     * Care should be taken to avoid modifying the internal I/O state of the
     * underlying readers as doing so may corrupt the internal state of this
     * `Chain`.
     *
     * # Examples
     *
     * ```kotlin
     * import std.fs.File
     * import std.io
     * import std.io.prelude.*
     *
     * fun main(): io.Result<Unit> {
     *     var fooFile = File.open("foo.txt").getOrElse { return Result.failure(it) }
     *     var barFile = File.open("bar.txt").getOrElse { return Result.failure(it) }
     *     val chain = fooFile.chain(barFile)
     *     val (fooFile1, barFile1) = chain.getRef()
     *     return Result.success(Unit)
     * }
     * ```
     */
    public open fun getRef(): Pair<T, U> = Pair(this.first, this.second)

    /**
     * Gets mutable references to the underlying readers in this `Chain`.
     *
     * Care should be taken to avoid modifying the internal I/O state of the
     * underlying readers as doing so may corrupt the internal state of this
     * `Chain`.
     *
     * # Examples
     *
     * ```kotlin
     * import std.fs.File
     * import std.io
     * import std.io.prelude.*
     *
     * fun main(): io.Result<Unit> {
     *     var fooFile = File.open("foo.txt").getOrElse { return Result.failure(it) }
     *     var barFile = File.open("bar.txt").getOrElse { return Result.failure(it) }
     *     var chain = fooFile.chain(barFile)
     *     val (fooFile1, barFile1) = chain.getMut()
     *     return Result.success(Unit)
     * }
     * ```
     */
    public open fun getMut(): Pair<T, U> = Pair(this.first, this.second)

    public companion object
}

public fun <T, U> chain(first: T, second: U): Chain<T, U> = Chain(first = first, second = second, doneFirst = false)

/**
 * Reader adapter which limits the bytes read from an underlying reader.
 *
 * This struct is generally created by calling [take] on a reader.
 * Please see the documentation of [take] for more details.
 *
 * [take]: ../../std/io/trait.Read.html#method.take
 */
public open class Take<T>(
    public var inner: T,
    public var len: ULong,
    internal var limit: ULong,
) : SizeHint {
    public override fun lowerBound(): Usize = minOf(this.inner.lowerBound().toULong(), this.limit).toUsize()

    public override fun upperBound(): Usize? =
        when (val matchVal = this.inner.upperBound()) {
            null -> Usize.tryFrom(this.limit).ok()
            else -> {
                val upperBound = matchVal
                minOf(upperBound.toULong(), this.limit).toUsize()
            }
        }

    /**
     * Returns the number of bytes that can be read before this instance will
     * return EOF.
     *
     * # Note
     *
     * This instance may reach `EOF` after reading fewer bytes than indicated by
     * this method if the underlying [Read] instance reaches EOF.
     *
     * [Read]: ../../std/io/trait.Read.html
     *
     * # Examples
     *
     * ```kotlin
     * import std.fs.File
     * import std.io
     * import std.io.prelude.*
     *
     * fun main(): io.Result<Unit> {
     *     val f = File.open("foo.txt").getOrElse { return Result.failure(it) }
     *     // read at most five bytes
     *     val handle = f.take(5)
     *     println("limit: ${handle.limit()}")
     *     return Result.success(Unit)
     * }
     * ```
     */
    public open fun limit(): ULong = this.limit

    /**
     * Returns the number of bytes read so far.
     */
    public open fun position(): ULong = this.len - this.limit

    /**
     * Sets the number of bytes that can be read before this instance will
     * return EOF. This is the same as constructing a new `Take` instance, so
     * the amount of bytes read and the previous limit value don't matter when
     * calling this method.
     *
     * # Examples
     *
     * ```kotlin
     * import std.fs.File
     * import std.io
     * import std.io.prelude.*
     *
     * fun main(): io.Result<Unit> {
     *     val f = File.open("foo.txt").getOrElse { return Result.failure(it) }
     *     // read at most five bytes
     *     var handle = f.take(5)
     *     handle.setLimit(10)
     *     check(handle.limit() == 10)
     *     return Result.success(Unit)
     * }
     * ```
     */
    public open fun setLimit(limit: ULong) {
        this.len = limit
        this.limit = limit
    }

    /**
     * Consumes the `Take`, returning the wrapped reader.
     *
     * # Examples
     *
     * ```kotlin
     * import std.fs.File
     * import std.io
     * import std.io.prelude.*
     *
     * fun main(): io.Result<Unit> {
     *     var file = File.open("foo.txt").getOrElse { return Result.failure(it) }
     *     var buffer = MutableList(5) { 0 }
     *     var handle = file.take(5)
     *     handle.read(buffer).getOrElse { return Result.failure(it) }
     *     val file1 = handle.intoInner()
     *     return Result.success(Unit)
     * }
     * ```
     */
    public open fun intoInner(): T = this.inner

    /**
     * Gets a reference to the underlying reader.
     *
     * Care should be taken to avoid modifying the internal I/O state of the
     * underlying reader as doing so may corrupt the internal limit of this
     * `Take`.
     *
     * # Examples
     *
     * ```kotlin
     * import std.fs.File
     * import std.io
     * import std.io.prelude.*
     *
     * fun main(): io.Result<Unit> {
     *     var file = File.open("foo.txt").getOrElse { return Result.failure(it) }
     *     var buffer = MutableList(5) { 0 }
     *     var handle = file.take(5)
     *     handle.read(buffer).getOrElse { return Result.failure(it) }
     *     val file1 = handle.getRef()
     *     return Result.success(Unit)
     * }
     * ```
     */
    public open fun getRef(): T = this.inner

    /**
     * Gets a mutable reference to the underlying reader.
     *
     * Care should be taken to avoid modifying the internal I/O state of the
     * underlying reader as doing so may corrupt the internal limit of this
     * `Take`.
     *
     * # Examples
     *
     * ```kotlin
     * import std.fs.File
     * import std.io
     * import std.io.prelude.*
     *
     * fun main(): io.Result<Unit> {
     *     var file = File.open("foo.txt").getOrElse { return Result.failure(it) }
     *     var buffer = MutableList(5) { 0 }
     *     var handle = file.take(5)
     *     handle.read(buffer).getOrElse { return Result.failure(it) }
     *     val file1 = handle.getMut()
     *     return Result.success(Unit)
     * }
     * ```
     */
    public open fun getMut(): kotlin.reflect.KMutableProperty0<T> = this::inner

    public companion object
}

public fun <T : Seek> Take<T>.seek(pos: SeekFrom): Result<ULong> {
    val newPosition =
        when (pos) {
            is SeekFrom.Start -> {
                val (v) = pos
                v
            }
            is SeekFrom.Current -> {
                val (v1) = pos
                this.position().checkedAddSigned(v1)
            }
            is SeekFrom.End -> {
                val (v2) = pos
                this.len.checkedAddSigned(v2)
            }
        }
    val newPosition1 =
        when {
            newPosition != null && newPosition <= this.len -> {
                val v3 = newPosition
                v3
            }
            else -> {
                return RustResult.Err<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(
                    io.github.kotlinmania.rustlang.core.io.error.Error
                        .from(ErrorKind.InvalidInput),
                )
            }
        }
    while (newPosition1 != this.position()) {
        when (val matchVal = newPosition1.checkedSignedDiff(this.position())) {
            null -> {}
            else -> {
                val offset = matchVal
                when (val tryResult = this.inner.seekRelative(offset)) {
                    is RustResult.Ok<*, *> -> tryResult.okValue()
                    is RustResult.Err<*, *> -> return RustResult.Err<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
                this.limit = this.limit.wrappingSub(offset.toULong())
                break
            }
        }
        val offset1 =
            if (newPosition1 > this.position()) {
                Long.MAX_VALUE
            } else {
                Long.MIN_VALUE
            }
        when (val tryResult = this.inner.seekRelative(offset1)) {
            is RustResult.Ok<*, *> -> tryResult.okValue()
            is RustResult.Err<*, *> -> return RustResult.Err<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
        this.limit = this.limit.wrappingSub(offset1.toULong())
    }
    return RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(newPosition1)
}

public fun <T : Seek> Take<T>.streamLen(): Result<ULong> = RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(this.len)

public fun <T : Seek> Take<T>.streamPosition(): Result<ULong> = RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(this.position())

public fun <T : Seek> Take<T>.seekRelative(offset: Long): Result<Unit> {
    if (!(this.position().checkedAddSigned(offset)?.let({ p -> p <= this.len }) == true)) {
        return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(
            io.github.kotlinmania.rustlang.core.io.error.Error
                .from(ErrorKind.InvalidInput),
        )
    }
    when (val tryResult = this.inner.seekRelative(offset)) {
        is RustResult.Ok<*, *> -> tryResult.okValue()
        is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
    }
    this.limit = this.limit.wrappingSub(offset.toULong())
    return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun <T> take(inner: T, limit: ULong): Take<T> = Take(inner = inner, limit = limit, len = limit)
