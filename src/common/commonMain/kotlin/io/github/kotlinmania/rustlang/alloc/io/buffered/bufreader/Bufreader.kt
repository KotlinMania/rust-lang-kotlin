// port-lint: source io/buffered/bufreader.rs
package io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.buffer.Buffer
import io.github.kotlinmania.rustlang.alloc.io.error.fromError
import io.github.kotlinmania.rustlang.alloc.io.impls.read
import io.github.kotlinmania.rustlang.alloc.io.impls.readBuf
import io.github.kotlinmania.rustlang.alloc.io.impls.readVectored
import io.github.kotlinmania.rustlang.alloc.io.read.DEFAULT_BUF_SIZE
import io.github.kotlinmania.rustlang.alloc.io.read.Read
import io.github.kotlinmania.rustlang.alloc.io.read.appendToString
import io.github.kotlinmania.rustlang.alloc.io.read.defaultReadBufExact
import io.github.kotlinmania.rustlang.alloc.io.read.defaultReadExact
import io.github.kotlinmania.rustlang.alloc.io.util.SpecReadByte
import io.github.kotlinmania.rustlang.alloc.io.util.uninlinedSlowReadByte
import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.alloc.vec.tryExtendFromSliceOfBytes
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedCursor
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSliceMut
import io.github.kotlinmania.rustlang.core.io.seek.Seek
import io.github.kotlinmania.rustlang.core.io.seek.SeekFrom
import io.github.kotlinmania.rustlang.core.io.sizehint.lowerBound
import io.github.kotlinmania.rustlang.core.io.sizehint.upperBound
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.drop
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedSub
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.str.fromUtf8
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.rustlang.core.toUsize

// Note(#74481): Hard-links required to link from `alloc` to `std`

/**
 * The `BufReader<R>` struct adds buffering to any reader.
 *
 * It can be excessively inefficient to work directly with a [Read] instance.
 * For example, every call to [`read`][TcpStream.read] on [TcpStream]
 * results in a system call. A `BufReader<R>` performs large, infrequent reads on
 * the underlying [Read] and maintains an in-memory buffer of the results.
 *
 * `BufReader<R>` can improve the speed of programs that make *small* and
 * *repeated* read calls to the same file or network socket. It does not
 * help when reading very large amounts at once, or reading just one or a few
 * times. It also provides no advantage when reading from a source that is
 * already in memory, like a <code>[Vec]\<u8></code>.
 *
 * When the `BufReader<R>` is dropped, the contents of its buffer will be
 * discarded. Creating multiple instances of a `BufReader<R>` on the same
 * stream can cause data loss. Reading from the underlying reader after
 * unwrapping the `BufReader<R>` with [BufReader.intoInner] can also cause
 * data loss.
 *
 * [TcpStream.read]: ../../std/net/struct.TcpStream.html#method.read
 * [TcpStream]: ../../std/net/struct.TcpStream.html
 *
 * # Examples
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 * import io.github.kotlinmania.rustlang.core.io.error.Error
 * import io.github.kotlinmania.rustlang.core.result.Result
 * import io.github.kotlinmania.rustlang.std.fs.File
 * import io.github.kotlinmania.rustlang.std.io.prelude.*
 *
 * fun main(): Result<Unit, Error> {
 *     val f = when (val tryResult = File.open("log.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     var reader = BufReader.new(f)
 *     var line = RustAllocString.new()
 *     val len = when (val tryResult = reader.readLine(line)) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     println("First line is $len bytes long")
 *     return Result.Ok<Unit, Error>(Unit)
 * }
 * return Result.Ok<Unit, Error>(Unit)
 * ```
 */
public open class BufReader<R>(
    public var buf: Buffer,
    public var inner: R,
) {
    /**
     * Gets a reference to the underlying reader.
     *
     * It is inadvisable to directly read from the underlying reader.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
     * import io.github.kotlinmania.rustlang.core.io.error.Error
     * import io.github.kotlinmania.rustlang.core.result.Result
     * import io.github.kotlinmania.rustlang.std.fs.File
     *
     * fun main(): Result<Unit, Error> {
     *     val f1 = when (val tryResult = File.open("log.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     val reader = BufReader.new(f1)
     *     val f2 = reader.getRef()
     *     return Result.Ok<Unit, Error>(Unit)
     * }
     * return Result.Ok<Unit, Error>(Unit)
     * ```
     */
    public open fun getRef(): R = this.inner

    /**
     * Gets a mutable reference to the underlying reader.
     *
     * It is inadvisable to directly read from the underlying reader.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
     * import io.github.kotlinmania.rustlang.core.io.error.Error
     * import io.github.kotlinmania.rustlang.core.result.Result
     * import io.github.kotlinmania.rustlang.std.fs.File
     *
     * fun main(): Result<Unit, Error> {
     *     val f1 = when (val tryResult = File.open("log.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     var reader = BufReader.new(f1)
     *     val f2 = reader.getMut()
     *     return Result.Ok<Unit, Error>(Unit)
     * }
     * return Result.Ok<Unit, Error>(Unit)
     * ```
     */
    public open fun getMut(): kotlin.reflect.KMutableProperty0<R> = this::inner

    /**
     * Returns a reference to the internally buffered data.
     *
     * Unlike [fillBuf], this will not attempt to fill the buffer if it is empty.
     *
     * [fillBuf]: BufRead.fillBuf
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
     * import io.github.kotlinmania.rustlang.alloc.io.bufread.BufRead
     * import io.github.kotlinmania.rustlang.core.io.error.Error
     * import io.github.kotlinmania.rustlang.core.result.Result
     * import io.github.kotlinmania.rustlang.std.fs.File
     *
     * fun main(): Result<Unit, Error> {
     *     val f = when (val tryResult = File.open("log.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     var reader = BufReader.new(f)
     *     check(reader.buffer().isEmpty())
     *     if (when (val tryResult = reader.fillBuf()) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }.len() > 0) {
     *         check(!reader.buffer().isEmpty())
     *     }
     *     return Result.Ok<Unit, Error>(Unit)
     * }
     * return Result.Ok<Unit, Error>(Unit)
     * ```
     */
    public open fun buffer(): List<UByte> = this.buf.buffer()

    /**
     * Returns the number of bytes the internal buffer can hold at once.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
     * import io.github.kotlinmania.rustlang.alloc.io.bufread.BufRead
     * import io.github.kotlinmania.rustlang.core.io.error.Error
     * import io.github.kotlinmania.rustlang.core.result.Result
     * import io.github.kotlinmania.rustlang.std.fs.File
     *
     * fun main(): Result<Unit, Error> {
     *     val f = when (val tryResult = File.open("log.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     var reader = BufReader.new(f)
     *     val capacity = reader.capacity()
     *     val buffer = when (val tryResult = reader.fillBuf()) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     check(buffer.len() <= capacity)
     *     return Result.Ok<Unit, Error>(Unit)
     * }
     * return Result.Ok<Unit, Error>(Unit)
     * ```
     */
    public open fun capacity(): Usize = this.buf.capacity()

    /**
     * Unwraps this `BufReader<R>`, returning the underlying reader.
     *
     * Note that any leftover data in the internal buffer is lost. Therefore,
     * a following read from the underlying reader may lead to data loss.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
     * import io.github.kotlinmania.rustlang.core.io.error.Error
     * import io.github.kotlinmania.rustlang.core.result.Result
     * import io.github.kotlinmania.rustlang.std.fs.File
     *
     * fun main(): Result<Unit, Error> {
     *     val f1 = when (val tryResult = File.open("log.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     val reader = BufReader.new(f1)
     *     val f2 = reader.intoInner()
     *     return Result.Ok<Unit, Error>(Unit)
     * }
     * return Result.Ok<Unit, Error>(Unit)
     * ```
     */
    public open fun intoInner(): R = this.inner

    /**
     * Invalidates all data in the internal buffer.
     */
    public open fun discardBuffer() {
        this.buf.discardBuffer()
    }

    // This is only used by a test which asserts that the initialization-tracking is correct.
    public open fun initialized(): Boolean = this.buf.initialized()

    public open fun fmt(fmt: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(fmt, "BufReader").field("reader", this.inner).field("buffer", "${this.buf.filled() - this.buf.pos()}/${this.capacity()}").finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        /**
         * Creates a new `BufReader<R>` with a default buffer capacity. The default is currently 8 KiB,
         * but may change in the future.
         *
         * # Examples
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
         * import io.github.kotlinmania.rustlang.core.io.error.Error
         * import io.github.kotlinmania.rustlang.core.result.Result
         * import io.github.kotlinmania.rustlang.std.fs.File
         *
         * fun main(): Result<Unit, Error> {
         *     val f = when (val tryResult = File.open("log.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
         *     val reader = BufReader.new(f)
         *     return Result.Ok<Unit, Error>(Unit)
         * }
         * return Result.Ok<Unit, Error>(Unit)
         * ```
         */
        public fun <R : Read<R>> new(inner: R): BufReader<R> = BufReader.withCapacity(DEFAULT_BUF_SIZE, inner)

        /**
         * Attempts to allocate an internal buffer, _then_ calls the provided function
         * to retrieve the inner reader `R`.
         */
        public fun <R : Read<R>> tryNewWith(f: () -> io.github.kotlinmania.rustlang.core.io.error.Result<R>): io.github.kotlinmania.rustlang.core.io.error.Result<BufReader<R>> {
            val buf =
                when (val tryResult = Buffer.tryWithCapacity(DEFAULT_BUF_SIZE)) {
                    is Result.Ok -> tryResult.okValue()
                    is Result.Err -> return Result.Err<BufReader<R>, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
            val inner =
                when (val tryResult = f()) {
                    is Result.Ok -> tryResult.okValue()
                    is Result.Err -> return Result.Err<BufReader<R>, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
            return Result.Ok<BufReader<R>, io.github.kotlinmania.rustlang.core.io.error.Error>(BufReader(inner = inner, buf = buf))
        }

        /**
         * Creates a new `BufReader<R>` with the specified buffer capacity.
         *
         * # Examples
         *
         * Creating a buffer with ten bytes of capacity:
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
         * import io.github.kotlinmania.rustlang.core.io.error.Error
         * import io.github.kotlinmania.rustlang.core.result.Result
         * import io.github.kotlinmania.rustlang.std.fs.File
         *
         * fun main(): Result<Unit, Error> {
         *     val f = when (val tryResult = File.open("log.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
         *     val reader = BufReader.withCapacity(10, f)
         *     return Result.Ok<Unit, Error>(Unit)
         * }
         * return Result.Ok<Unit, Error>(Unit)
         * ```
         */
        public fun <R : Read<R>> withCapacity(capacity: Usize, inner: R): BufReader<R> = BufReader(inner = inner, buf = Buffer.withCapacity(capacity))
    }
}

/**
 * Attempt to look ahead `n` bytes.
 *
 * `n` must be less than or equal to `capacity`.
 *
 * The returned slice may be less than `n` bytes long if
 * end of file is reached.
 *
 * After calling this method, you may call [`consume`](BufRead.consume)
 * with a value less than or equal to `n` to advance over some or all of
 * the returned bytes.
 *
 * ## Examples
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
 * import io.github.kotlinmania.rustlang.alloc.io.read.Read
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 *
 * @feature(bufreaderPeek)
 * internal fun doctestEntry() {
 *     var bytes = "oh, hello there".encodeToByteArray()
 *     var rdr = BufReader.withCapacity(6, bytes)
 *     check(rdr.peek(2).unwrap() == "oh".encodeToByteArray())
 *     val buf = MutableList(4) { 0 }
 *     rdr.read(buf).unwrap()
 *     check(buf == "oh, ".encodeToByteArray())
 *     check(rdr.peek(5).unwrap() == "hello".encodeToByteArray())
 *     var s = RustAllocString.new()
 *     rdr.readToString(s).unwrap()
 *     check(s == "hello there")
 *     check(rdr.peek(1).unwrap().len() == 0)
 * }
 * ```
 */
public fun <R : Read<R>> BufReader<R>.peek(n: Usize): io.github.kotlinmania.rustlang.core.io.error.Result<List<UByte>> {
    check(n <= this.capacity())
    while (n >
        this.buf
            .buffer()
            .size
            .toUsize()
    ) {
        if (this.buf.pos() > Usize.ZERO) {
            this.buf.backshift()
        }
        val new =
            when (val tryResult = this.buf.readMore(this.inner)) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        if (new == Usize.ZERO) {
            // end of file, no more bytes to read
            return Result.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(this.buf.buffer())
        }
        check(this.buf.pos() == Usize.ZERO)
    }
    return Result.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(((this.buf.buffer()).subList(0, n.toCount())))
}

/**
 * Seeks relative to the current position. If the new position lies within the buffer,
 * the buffer will not be flushed, allowing for more efficient seeks.
 * This method does not return the location of the underlying reader, so the caller
 * must track this information themselves if it is required.
 */
public fun <R : Seek> BufReader<R>.seekRelative(offset: Long): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    val pos = this.buf.pos().toULong()
    if (offset < 0L) {
        when (pos.checkedSub((-offset).toULong())) {
            null -> {}
            else -> {
                this.buf.unconsume((-offset).toULong().toUsize())
                return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
            }
        }
    } else {
        when (val matchVal1 = pos.checkedAdd(offset.toULong())) {
            null -> {}
            else -> {
                val newPos = matchVal1
                if (newPos <= this.buf.filled().toULong()) {
                    this.buf.consume(offset.toULong().toUsize())
                    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
                }
            }
        }
    }
    return this.seek(SeekFrom.Current(offset)).map({ drop(it) })
}

public fun <R : Read<R>> BufReader<R>.specReadByte(): io.github.kotlinmania.rustlang.core.io.error.Result<UByte>? {
    var byte = 0u.toUByte()
    if (this.buf.consumeWith(Usize.ONE, { claimed -> byte = claimed[0] })) {
        return Result.Ok<UByte, io.github.kotlinmania.rustlang.core.io.error.Error>(byte)
    }
    // Fallback case, only reached once per buffer refill.
    return uninlinedSlowReadByte(this.asRead())
}

public class BufReaderSpecReadByteAdapter<R : Read<R>>(
    public val value: BufReader<R>,
) : SpecReadByte {
    public override fun specReadByte(): io.github.kotlinmania.rustlang.core.io.error.Result<UByte>? = this.value.specReadByte()
}

public fun <R : Read<R>> BufReader<R>.asSpecReadByte(): SpecReadByte = BufReaderSpecReadByteAdapter<R>(this)

public fun <R : Read<R>> BufReader<R>.read(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    // If we don't have any buffered data and we're doing a massive read
    // (larger than our internal buffer), bypass our internal buffer
    // entirely.
    if (this.buf.pos() == this.buf.filled() && buf.size.toUsize() >= this.capacity()) {
        this.discardBuffer()
        return this.inner.read(buf)
    }
    var rem =
        when (val tryResult = this.fillBuf()) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    val nread =
        kotlin.run {
            val tryResult =
                (
                    (
                        object {
                            @Suppress("VarCouldBeVal")
                            var borrowedSlice: List<UByte>
                                get() = rem
                                set(newSlice) {
                                    rem = newSlice
                                }
                        }
                    )::borrowedSlice
                ).read(buf)
            ; when (tryResult) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        }
    this.consume(nread)
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(nread)
}

public fun <R : Read<R>> BufReader<R>.readBuf(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    // If we don't have any buffered data and we're doing a massive read
    // (larger than our internal buffer), bypass our internal buffer
    // entirely.
    if (this.buf.pos() == this.buf.filled() && cursor.capacity() >= this.capacity()) {
        this.discardBuffer()
        return this.inner.readBuf(cursor)
    }
    val prev = cursor.written()
    var rem =
        when (val tryResult = this.fillBuf()) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    kotlin.run {
        val tryResult =
            (
                (
                    object {
                        @Suppress("VarCouldBeVal")
                        var borrowedSlice: List<UByte>
                            get() = rem
                            set(newSlice) {
                                rem = newSlice
                            }
                    }
                )::borrowedSlice
            ).readBuf(cursor.reborrow())
        ; when (tryResult) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    }
    // actually never fails
    this.consume(cursor.written() - prev)
    // slice impl of readBuf known to never unfill buf
    return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

// Small readExacts from a BufReader are extremely common when used with a deserializer.
// The default implementation calls read in a loop, which results in surprisingly poor code
// generation for the common path where the buffer has enough bytes to fill the passed-in
// buffer.
public fun <R : Read<R>> BufReader<R>.readExact(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    if (this.buf.consumeWith(buf.size.toUsize(), { claimed ->
            run {
                val dstTmp1 = buf
                val srcTmp1 = claimed
                for (idxTmp1 in srcTmp1.indices) dstTmp1[idxTmp1] = srcTmp1[idxTmp1]
            }
        })
    ) {
        return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }
    return defaultReadExact(this.asRead(), buf)
}

public fun <R : Read<R>> BufReader<R>.readBufExact(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
    if (this.buf.consumeWith(cursor.capacity(), { claimed -> cursor.append(claimed) })) {
        return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }
    return defaultReadBufExact(this.asRead(), cursor)
}

public fun <R : Read<R>> BufReader<R>.readVectored(bufs: MutableList<IoSliceMut>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    val totalLen = bufs.map({ b -> b.deref().size }).sum().toUsize()
    if (this.buf.pos() == this.buf.filled() && totalLen >= this.capacity()) {
        this.discardBuffer()
        return this.inner.readVectored(bufs)
    }
    var rem =
        when (val tryResult = this.fillBuf()) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    val nread =
        kotlin.run {
            val tryResult =
                (
                    (
                        object {
                            @Suppress("VarCouldBeVal")
                            var borrowedSlice: List<UByte>
                                get() = rem
                                set(newSlice) {
                                    rem = newSlice
                                }
                        }
                    )::borrowedSlice
                ).readVectored(bufs)
            ; when (tryResult) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        }
    this.consume(nread)
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(nread)
}

public fun <R : Read<R>> BufReader<R>.isReadVectored(): Boolean = this.inner.isReadVectored()

// The inner reader might have an optimized `readToEnd`. Drain our buffer and then
// delegate to the inner implementation.
public fun <R : Read<R>> BufReader<R>.readToEnd(buf: Vec<UByte, Global>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    val innerBuf = this.buffer()
    when (val tryResult = buf.tryReserve(innerBuf.size.toUsize())) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    when (val tryResult = buf.tryExtendFromSliceOfBytes(innerBuf)) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
    }
    val nread = innerBuf.size.toUsize()
    this.discardBuffer()
    return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(
        nread +
            when (val tryResult = this.inner.readToEnd(buf)) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            },
    )
}

// The inner reader might have an optimized `readToEnd`. Drain our buffer and then
// delegate to the inner implementation.
public fun <R : Read<R>> BufReader<R>.readToString(buf: RustAllocString): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
    // In the general `else` case below we must read bytes into a side buffer, check
    // that they are valid UTF-8, and then append them to `buf`. This requires a
    // potentially large memcpy.
    //
    // If `buf` is empty--the most common case--we can leverage `appendToString`
    // to read directly into `buf`s internal byte buffer, saving an allocation and
    // a memcpy.
    return if (buf.isEmpty()) {
        // `appendToString`s safety relies on the buffer only being appended to since
        // it only checks the UTF-8 validity of new data. If there were existing content in
        // `buf` then an untrustworthy reader (i.e. `self.inner`) could not only append
        // bytes but also modify existing bytes and render them invalid. On the other hand,
        // if `buf` is empty then by definition any writes must be appends and
        // `appendToString` will validate all of the new bytes.
        // ignore-tidy-undocumented-unchecked
        appendToString(buf, { b: Vec<UByte, Global> -> this.readToEnd(b) })
    } else {
        // We cannot append our byte buffer directly onto the `buf` String as there could
        // be an incomplete UTF-8 sequence that has only been partially read. We must read
        // everything into a side buffer first and then call `fromUtf8` on the complete
        // buffer.
        val bytes = Vec.new<UByte>(PrimitiveLayouts.U8)
        when (val tryResult = this.readToEnd(bytes)) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
        val string =
            when (val tryResult = fromUtf8(bytes.deref()).mapErr({ io.github.kotlinmania.rustlang.core.io.error.Error.INVALID_UTF8 })) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        when (val tryResult = buf.tryPushStr(string)) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(fromError(tryResult.errValue()))
        }
        Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(string.len())
    }
}

internal class BufReaderReadAdapter<R : Read<R>>(
    private val value: BufReader<R>,
) : Read<BufReaderReadAdapter<R>> {
    public override fun read(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.value.read(buf)

    public override fun readBuf(buf: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.value.readBuf(buf)

    public override fun readExact(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.value.readExact(buf)

    public override fun readBufExact(cursor: BorrowedCursor<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.value.readBufExact(cursor)

    public override fun readVectored(bufs: MutableList<IoSliceMut>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.value.readVectored(bufs)

    public override fun isReadVectored(): Boolean = this.value.isReadVectored()

    public override fun readToEnd(buf: Vec<UByte, Global>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.value.readToEnd(buf)

    public override fun readToString(buf: RustAllocString): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = this.value.readToString(buf)
}

internal fun <R : Read<R>> BufReader<R>.asRead(): BufReaderReadAdapter<R> = BufReaderReadAdapter<R>(this)

public fun <R : Read<R>> BufReader<R>.fillBuf(): io.github.kotlinmania.rustlang.core.io.error.Result<List<UByte>> = this.buf.fillBuf(this.inner)

public fun <R : Read<R>> BufReader<R>.consume(amt: Usize) {
    this.buf.consume(amt)
}

/**
 * Seek to an offset, in bytes, in the underlying reader.
 *
 * The position used for seeking with <code>[SeekFrom.Current]\(_)</code> is the
 * position the underlying reader would be at if the `BufReader<R>` had no
 * internal buffer.
 *
 * Seeking always discards the internal buffer, even if the seek position
 * would otherwise fall within it. This guarantees that calling
 * [BufReader.intoInner] immediately after a seek yields the underlying reader
 * at the same position.
 *
 * To seek without discarding the internal buffer, use [BufReader.seekRelative].
 *
 * See [std.io.Seek] for more details.
 *
 * Note: In the edge case where you're seeking with <code>[SeekFrom.Current]\(n)</code>
 * where `n` minus the internal buffer length overflows an `Long`, two
 * seeks will be performed instead of one. If the second seek returns
 * [Err], the underlying reader will be left at the same position it would
 * have if you called `seek` with <code>[SeekFrom.Current]\(0)</code>.
 *
 * [std.io.Seek]: Seek
 */
public fun <R : Seek> BufReader<R>.seek(pos: SeekFrom): io.github.kotlinmania.rustlang.core.io.error.Result<ULong> {
    val result: ULong
    if (pos is SeekFrom.Current) {
        val (n) = pos
        val remainder = (this.buf.filled() - this.buf.pos()).toLong()
        // it should be safe to assume that remainder fits within an i64 as the alternative
        // means we managed to allocate 8 exbibytes and that's absurd.
        // But it's not out of the realm of possibility for some weird underlying reader to
        // support seeking by i64.Min so we need to handle underflow when subtracting
        // remainder.
        when (val matchVal = n.checkedSub(remainder)) {
            null -> {
                // seek backwards by our remainder, and then by the offset
                when (val tryResult = this.inner.seek(SeekFrom.Current(-remainder))) {
                    is Result.Ok -> tryResult.okValue()
                    is Result.Err -> return Result.Err<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
                this.discardBuffer()
                result =
                    when (val tryResult = this.inner.seek(SeekFrom.Current(n))) {
                        is Result.Ok -> tryResult.okValue()
                        is Result.Err -> return Result.Err<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                    }
            }
            else -> {
                val offset = matchVal
                result =
                    when (val tryResult = this.inner.seek(SeekFrom.Current(offset))) {
                        is Result.Ok -> tryResult.okValue()
                        is Result.Err -> return Result.Err<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                    }
            }
        }
    } else {
        // Seeking with Start/End doesn't care about our buffer length.
        result =
            when (val tryResult = this.inner.seek(pos)) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
    }
    this.discardBuffer()
    return Result.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(result)
}

/**
 * Returns the current seek position from the start of the stream.
 *
 * The value returned is equivalent to `self.seek(SeekFrom.Current(0))`
 * but does not flush the internal buffer. Due to this optimization the
 * function does not guarantee that calling `.intoInner()` immediately
 * afterwards will yield the underlying reader at the same position. Use
 * [BufReader.seek] instead if you require that guarantee.
 *
 * # Panics
 *
 * This function will panic if the position of the inner reader is smaller
 * than the amount of buffered data. That can happen if the inner reader
 * has an incorrect implementation of [Seek.streamPosition], or if the
 * position has gone out of sync due to calling [Seek.seek] directly on
 * the underlying reader.
 *
 * # Example
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
 * import io.github.kotlinmania.rustlang.alloc.io.bufread.BufRead
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 * import io.github.kotlinmania.rustlang.core.io.error.Error
 * import io.github.kotlinmania.rustlang.core.result.Result
 * import io.github.kotlinmania.rustlang.std.fs.File
 * import io.github.kotlinmania.rustlang.std.io.Seek
 *
 * fun main(): Result<Unit, Error> {
 *     var f = BufReader.new(when (val tryResult = File.open("foo.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) })
 *     val before = when (val tryResult = f.streamPosition()) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     when (val tryResult = f.readLine(RustAllocString.new())) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     val after = when (val tryResult = f.streamPosition()) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     println("The first line was ${after - before} bytes long")
 *     return Result.Ok<Unit, Error>(Unit)
 * }
 * return Result.Ok<Unit, Error>(Unit)
 * ```
 */
public fun <R : Seek> BufReader<R>.streamPosition(): io.github.kotlinmania.rustlang.core.io.error.Result<ULong> {
    val remainder = (this.buf.filled() - this.buf.pos()).toULong()
    return this.inner.streamPosition().map({ pos ->
        (pos.checkedSub(remainder) ?: error("overflow when subtracting remaining buffer size from inner stream position"))
    })
}

/**
 * Seeks relative to the current position.
 *
 * If the new position lies within the buffer, the buffer will not be
 * flushed, allowing for more efficient seeks. This method does not return
 * the location of the underlying reader, so the caller must track this
 * information themselves if it is required.
 */
public fun <R : Seek> BufReader<R>.seekRelativeSeek(offset: Long): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.seekRelative(offset)

public fun <T> BufReader<T>.lowerBound(): Usize = this.getRef().lowerBound() + this.buffer().size.toUsize()

public fun <T> BufReader<T>.upperBound(): Usize? =
    this.getRef().upperBound()?.let({ up ->
        this
            .buffer()
            .size
            .toUsize()
            .checkedAdd(up)
    })
