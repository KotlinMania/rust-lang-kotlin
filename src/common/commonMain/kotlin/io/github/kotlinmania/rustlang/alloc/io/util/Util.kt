// port-lint: source io/util.rs
package io.github.kotlinmania.rustlang.alloc.io.util

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.io.bufread.BufRead
import io.github.kotlinmania.rustlang.alloc.io.read.Read
import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedBuf
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedCursor
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.ErrorKind
import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSliceMut
import io.github.kotlinmania.rustlang.core.io.sizehint.lowerBound
import io.github.kotlinmania.rustlang.core.io.sizehint.upperBound
import io.github.kotlinmania.rustlang.core.io.util.Chain
import io.github.kotlinmania.rustlang.core.io.util.Empty
import io.github.kotlinmania.rustlang.core.io.util.Repeat
import io.github.kotlinmania.rustlang.core.io.util.Take
import io.github.kotlinmania.rustlang.core.mem.AddressableLocal
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.get
import io.github.kotlinmania.rustlang.core.mem.linearMutSliceView
import io.github.kotlinmania.rustlang.core.ptr.mutptr.read
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

public fun Empty.read(buf: MutableList<UByte>): Result<Usize> = RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Usize.ZERO)

public fun Empty.readBuf(cursor: BorrowedCursor<UByte>): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

public fun Empty.readVectored(bufs: MutableList<IoSliceMut>): Result<Usize> = RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Usize.ZERO)

public fun Empty.isReadVectored(): Boolean {
    // Do not force `Chain<Empty, T>` or `Chain<T, Empty>` to use vectored
    // reads, unless the other reader is vectored.
    return false
}

public fun Empty.readExact(buf: MutableList<UByte>): Result<Unit> =
    if (!buf.isEmpty()) {
        RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.READ_EXACT_EOF)
    } else {
        RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }

public fun Empty.readBufExact(cursor: BorrowedCursor<UByte>): Result<Unit> =
    if (cursor.capacity() != Usize.ZERO) {
        RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.READ_EXACT_EOF)
    } else {
        RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }

public fun Empty.readToEnd(buf: Vec<UByte, Global>): Result<Usize> = RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Usize.ZERO)

public fun Empty.readToString(buf: RustAllocString): Result<Usize> = RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Usize.ZERO)

public fun Empty.fillBuf(): Result<List<UByte>> = RustResult.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(listOf())

public fun Empty.consume(n: Usize) {}

public fun Empty.hasDataLeft(): Result<Boolean> = RustResult.Ok<Boolean, io.github.kotlinmania.rustlang.core.io.error.Error>(false)

public fun Empty.readUntil(byte: UByte, buf: Vec<UByte, Global>): Result<Usize> = RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Usize.ZERO)

public fun Empty.skipUntil(byte: UByte): Result<Usize> = RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Usize.ZERO)

public fun Empty.readLine(buf: RustAllocString): Result<Usize> = RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Usize.ZERO)

public fun Repeat.read(buf: MutableList<UByte>): Result<Usize> {
    buf.fill(this.byte)
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(buf.size.toUsize())
}

public fun Repeat.readExact(buf: MutableList<UByte>): Result<Unit> {
    buf.fill(this.byte)
    return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun Repeat.readBuf(buf: BorrowedCursor<UByte>): Result<Unit> {
    // SAFETY: No uninit bytes are being written.
    run {
        val fillVal1: UByte = this.byte
        for (fillSlot0 in (buf.asMut())) fillSlot0.write(fillVal1)
    }
    // SAFETY: the entire unfilled portion of buf has been initialized.
    buf.advance(buf.capacity())
    return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun Repeat.readBufExact(buf: BorrowedCursor<UByte>): Result<Unit> = this.readBuf(buf)

/**
 * This function is not supported by `io.Repeat`, because there's no end of its data
 */
public fun Repeat.readToEnd(arg0: Vec<UByte, Global>): Result<Usize> = RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.from(ErrorKind.OutOfMemory))

/**
 * This function is not supported by `io.Repeat`, because there's no end of its data
 */
public fun Repeat.readToString(arg0: RustAllocString): Result<Usize> = RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.from(ErrorKind.OutOfMemory))

public fun Repeat.readVectored(bufs: MutableList<IoSliceMut>): Result<Usize> {
    var nwritten = Usize.ZERO
    for (buf in bufs) {
        nwritten +=
            when (val tryResult = this.read(buf.derefMut())) {
                is RustResult.Ok -> tryResult.okValue()
                is RustResult.Err -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
    }
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(nwritten)
}

public fun Repeat.isReadVectored(): Boolean = true

public fun <T : Read<T>, U : Read<U>> Chain<T, U>.read(buf: MutableList<UByte>): Result<Usize> {
    if (!this.doneFirst) {
        run {
            val matchVal =
                when (val tryResult = this.first.read(buf)) {
                    is RustResult.Ok -> tryResult.okValue()
                    is RustResult.Err -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
            when {
                matchVal == Usize.ZERO && !buf.isEmpty() -> this.doneFirst = true
                else -> {
                    val n = matchVal
                    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(n)
                }
            }
        }
    }
    return this.second.read(buf)
}

public fun <T : Read<T>, U : Read<U>> Chain<T, U>.readVectored(bufs: MutableList<IoSliceMut>): Result<Usize> {
    if (!this.doneFirst) {
        run {
            val matchVal =
                when (val tryResult = this.first.readVectored(bufs)) {
                    is RustResult.Ok -> tryResult.okValue()
                    is RustResult.Err -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
            when {
                matchVal == Usize.ZERO && bufs.any({ b -> !b.deref().isEmpty() }) -> this.doneFirst = true
                else -> {
                    val n = matchVal
                    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(n)
                }
            }
        }
    }
    return this.second.readVectored(bufs)
}

public fun <T : Read<T>, U : Read<U>> Chain<T, U>.isReadVectored(): Boolean = this.first.isReadVectored() || this.second.isReadVectored()

public fun <T : Read<T>, U : Read<U>> Chain<T, U>.readToEnd(buf: Vec<UByte, Global>): Result<Usize> {
    var read = Usize.ZERO
    if (!this.doneFirst) {
        read +=
            when (val tryResult = this.first.readToEnd(buf)) {
                is RustResult.Ok -> tryResult.okValue()
                is RustResult.Err -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        this.doneFirst = true
    }
    read +=
        when (val tryResult = this.second.readToEnd(buf)) {
            is RustResult.Ok -> tryResult.okValue()
            is RustResult.Err -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(read)
}

// We don't override `readToString` here because an UTF-8 sequence could
// be split between the two parts of the chain
public fun <T : Read<T>, U : Read<U>> Chain<T, U>.readBuf(buf: BorrowedCursor<UByte>): Result<Unit> {
    if (buf.capacity() == Usize.ZERO) {
        return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }
    if (!this.doneFirst) {
        val oldLen = buf.written()
        when (val tryResult = this.first.readBuf(buf.reborrow())) {
            is RustResult.Ok -> tryResult.okValue()
            is RustResult.Err -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
        if (buf.written() != oldLen) {
            return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
        } else {
            this.doneFirst = true
        }
    }
    return this.second.readBuf(buf)
}

public fun <T : BufRead<T>, U : BufRead<U>> Chain<T, U>.fillBuf(): Result<List<UByte>> {
    if (!this.doneFirst) {
        run {
            val matchVal =
                when (val tryResult = this.first.fillBuf()) {
                    is RustResult.Ok -> tryResult.okValue()
                    is RustResult.Err -> return RustResult.Err<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
            when {
                matchVal.isEmpty() -> this.doneFirst = true
                else -> {
                    val buf = matchVal
                    return RustResult.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(buf)
                }
            }
        }
    }
    return this.second.fillBuf()
}

public fun <T : BufRead<T>, U : BufRead<U>> Chain<T, U>.consume(amt: Usize) {
    if (!this.doneFirst) {
        this.first.consume(amt)
    } else {
        this.second.consume(amt)
    }
}

public fun <T : BufRead<T>, U : BufRead<U>> Chain<T, U>.readUntil(byte: UByte, buf: Vec<UByte, Global>): Result<Usize> {
    var read = Usize.ZERO
    if (!this.doneFirst) {
        val n =
            when (val tryResult = this.first.readUntil(byte, buf)) {
                is RustResult.Ok -> tryResult.okValue()
                is RustResult.Err -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        read += n
        run {
            val matchVal = buf.deref().lastOrNull()
            when {
                matchVal != null && matchVal == byte && n != Usize.ZERO -> {
                    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(read)
                }
                else -> this.doneFirst = true
            }
        }
    }
    read +=
        when (val tryResult = this.second.readUntil(byte, buf)) {
            is RustResult.Ok -> tryResult.okValue()
            is RustResult.Err -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(read)
}

public fun <T : Read<T>> Take<T>.read(buf: MutableList<UByte>): Result<Usize> {
    // Don't call into inner reader at all at EOF because it may still block
    if (this.limit == 0uL) {
        return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(Usize.ZERO)
    }
    val max = min(buf.size.toULong(), this.limit).toInt()
    val n =
        when (val tryResult = this.inner.read(buf.subList(0, max))) {
            is RustResult.Ok -> tryResult.okValue()
            is RustResult.Err -> return RustResult.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    check(n.toULong() <= this.limit) { "number of read bytes exceeds limit" }
    this.limit -= n.toULong()
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(n)
}

public fun <T : Read<T>> Take<T>.readBuf(buf: BorrowedCursor<UByte>): Result<Unit> {
    // Don't call into inner reader at all at EOF because it may still block
    if (this.limit == 0uL) {
        return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }
    return if (this.limit < buf.capacity().toULong()) {
        // The condition above guarantees that `self.limit` fits in `Int`.
        val limit = this.limit.toInt()
        val isInit = buf.isInit()
        // SAFETY: no uninit data is written to ibuf
        val slicedBuf = BorrowedBuf.from(buf.asMut().subList(0, limit))
        if (isInit) {
            // SAFETY: `slicedBuf` is a subslice of `buf`, so if `buf` was initialized then
            // `slicedBuf` is.
            slicedBuf.setInit()
        }
        val result = this.inner.readBuf(slicedBuf.unfilled())
        val didInitUpToLimit = slicedBuf.isInit()
        val filled = slicedBuf.len()
        // slicedBuf must drop here
        // Avoid accidentally quadratic behaviour by initializing the whole
        // cursor if only part of it was initialized.
        if (didInitUpToLimit && !isInit) {
            // SAFETY: No uninit data will be written.
            val unfilledBeforeAdvance = buf.asMut()
            run {
                val fillVal3: UByte = 0u.toUByte()
                for (fillSlot2 in ((unfilledBeforeAdvance).subList(limit, (unfilledBeforeAdvance).size))) fillSlot2.write(fillVal3)
            }
            // SAFETY: `unfilledBeforeAdvance[.. limit]` was initialized by `T.readBuf`, and
            // `unfilledBeforeAdvance[limit ..]` was just initialized.
            buf.setInit()
        }
        // SAFETY: filled bytes have been filled
        run {
            buf.advance(filled)
        }
        this.limit -= filled.toULong()
        result
    } else {
        val written = buf.written()
        val result1 = this.inner.readBuf(buf.reborrow())
        this.limit -= (buf.written() - written).toULong()
        result1
    }
}

public fun <T : BufRead<T>> Take<T>.fillBuf(): Result<List<UByte>> {
    // Don't call into inner reader at all at EOF because it may still block
    if (this.limit == 0uL) {
        return RustResult.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(listOf())
    }
    val buf =
        when (val tryResult = this.inner.fillBuf()) {
            is RustResult.Ok -> tryResult.okValue()
            is RustResult.Err -> return RustResult.Err<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    val cap = min(buf.len().toULong(), this.limit).toInt()
    return RustResult.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(buf[0 until cap])
}

public fun <T : BufRead<T>> Take<T>.consume(amt: Usize) {
    // Don't let callers reset the limit by passing an overlarge value
    val amt1 = min(amt.toULong(), this.limit).toUsize()
    this.limit -= amt1.toULong()
    this.inner.consume(amt1)
}

/**
 * An iterator over `UByte` values of a reader.
 *
 * This struct is generally created by calling [bytes] on a reader.
 * Please see the documentation of [bytes] for more details.
 *
 * [bytes]: Read.bytes
 */
public open class Bytes<R>(
    public var inner: R,
) {
    public companion object
}

// Not `@inline`. This function gets inlined even without it, but having
// the inline annotation can result in worse code generation. See #116785.
public fun <R : Read<R>> Bytes<R>.next(): Result<UByte>? = this.inner.specReadByte()

public fun <R : Read<R>> Bytes<R>.sizeHint(): Pair<Usize, Usize?> = Pair(this.inner.lowerBound(), this.inner.upperBound())

/**
 * For the specialization of `Bytes.next`.
 */
public interface SpecReadByte {
    public fun specReadByte(): Result<UByte>?
}

public fun <R> R.specReadByte(): Result<UByte>? where R : Read<R> = inlinedSlowReadByte(this)

/**
 * Reads a single byte in a slow, generic way. This is used by the default
 * `specReadByte`.
 */
internal fun <R : Read<R>> inlinedSlowReadByte(reader: R): Result<UByte>? {
    val localStorageL377C4 = AddressableLocal(0u.toUByte(), PrimitiveLayouts.U8)
    val byte by localStorageL377C4
    while (true) {
        return run {
            val matchVal = reader.read(linearMutSliceView(localStorageL377C4.asMutPtr(), 1u.toUsize(), localStorageL377C4.layout))
            when {
                matchVal is RustResult.Ok && matchVal.okValue() == Usize.ZERO -> null
                matchVal is RustResult.Ok -> RustResult.Ok<UByte, io.github.kotlinmania.rustlang.core.io.error.Error>(byte)
                matchVal is RustResult.Err && matchVal.errValue().isInterrupted() -> {
                    continue
                }
                matchVal is RustResult.Err -> {
                    val e = matchVal.errValue()
                    RustResult.Err<UByte, io.github.kotlinmania.rustlang.core.io.error.Error>(e)
                }
                else -> error("unreachable")
            }
        }
    }
}

// Used by `BufReader.specReadByte`, for which the `inline(never)` is
// important.
public fun <R : Read<R>> uninlinedSlowReadByte(reader: R): Result<UByte>? = inlinedSlowReadByte(reader)

public fun <R> bytes(inner: R): Bytes<R> = Bytes(inner = inner)

/**
 * An iterator over the contents of an instance of `BufRead` split on a
 * particular byte.
 *
 * This struct is generally created by calling [split] on a `BufRead`.
 * Please see the documentation of [split] for more details.
 *
 * [split]: BufRead.split
 */
public open class Split<B>(
    public var buf: B,
    public var delim: UByte,
) {
    public companion object
}

public fun <B : BufRead<B>> Split<B>.next(): Result<Vec<UByte, Global>>? {
    val buf = Vec.new<UByte>(PrimitiveLayouts.U8)
    return run {
        val matchVal = this.buf.readUntil(this.delim, buf)
        when {
            matchVal is RustResult.Ok && matchVal.okValue() == Usize.ZERO -> null
            matchVal is RustResult.Ok -> {
                if (buf.get(buf.len() - Usize.ONE) == this.delim) {
                    buf.pop()
                }
                RustResult.Ok<Vec<UByte, Global>, io.github.kotlinmania.rustlang.core.io.error.Error>(buf)
            }
            matchVal is RustResult.Err -> {
                val e = matchVal.errValue()
                RustResult.Err<Vec<UByte, Global>, io.github.kotlinmania.rustlang.core.io.error.Error>(e)
            }
            else -> error("unreachable")
        }
    }
}

public fun <B> split(buf: B, delim: UByte): Split<B> = Split(buf = buf, delim = delim)

/**
 * An iterator over the lines of an instance of [BufRead].
 *
 * This struct is generally created by calling [lines] on a [BufRead].
 * Please see the documentation of [lines] for more details.
 *
 * [lines]: BufRead.lines
 */
public open class Lines<B>(
    public var buf: B,
) {
    public companion object
}

public fun <B : BufRead<B>> Lines<B>.next(): Result<RustAllocString>? {
    val buf = RustAllocString.new()
    return run {
        val matchVal = this.buf.readLine(buf)
        when {
            matchVal is RustResult.Ok && matchVal.okValue() == Usize.ZERO -> null
            matchVal is RustResult.Ok -> {
                if (buf.asStr().endsWith('\n')) {
                    buf.pop()
                    if (buf.asStr().endsWith('\r')) {
                        buf.pop()
                    }
                }
                RustResult.Ok<RustAllocString, io.github.kotlinmania.rustlang.core.io.error.Error>(buf)
            }
            matchVal is RustResult.Err -> {
                val e = matchVal.errValue()
                RustResult.Err<RustAllocString, io.github.kotlinmania.rustlang.core.io.error.Error>(e)
            }
            else -> error("unreachable")
        }
    }
}

public fun <B> lines(buf: B): Lines<B> = Lines(buf = buf)
