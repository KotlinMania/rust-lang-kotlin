// port-lint: source io/buffered/bufwriter.rs
package io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.io.buffered.IntoInnerError
import io.github.kotlinmania.rustlang.alloc.io.impls.isWriteVectored
import io.github.kotlinmania.rustlang.alloc.io.impls.writeAll
import io.github.kotlinmania.rustlang.alloc.io.impls.writeVectored
import io.github.kotlinmania.rustlang.alloc.io.read.DEFAULT_BUF_SIZE
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.alloc.vec.tryWithCapacity
import io.github.kotlinmania.rustlang.alloc.vec.withCapacity
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.fmt
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.ErrorKind
import io.github.kotlinmania.rustlang.core.io.error.SimpleMessage
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.io.seek.Seek
import io.github.kotlinmania.rustlang.core.io.seek.SeekFrom
import io.github.kotlinmania.rustlang.core.io.write.Write
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.manuallydrop.ManuallyDrop
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.ops.range.Bound
import io.github.kotlinmania.rustlang.core.ops.range.RangeBounds
import io.github.kotlinmania.rustlang.core.ptr.constptr.add
import io.github.kotlinmania.rustlang.core.ptr.constptr.len
import io.github.kotlinmania.rustlang.core.ptr.copyNonoverlapping
import io.github.kotlinmania.rustlang.core.ptr.mutptr.add
import io.github.kotlinmania.rustlang.core.ptr.mutptr.len
import io.github.kotlinmania.rustlang.core.ptr.mutptr.write
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.ptr.read
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asMutPtr
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.copyWithin
import io.github.kotlinmania.rustlang.core.slice.getMut
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

// Note(#74481): Hard-links required to link from `alloc` to `std`

/**
 * Wraps a writer and buffers its output.
 *
 * It can be excessively inefficient to work directly with something that
 * implements [Write]. For example, every call to
 * [`write`][TcpStream.write] on [TcpStream] results in a system call. A
 * `BufWriter<W>` keeps an in-memory buffer of data and writes it to an underlying
 * writer in large, infrequent batches.
 *
 * `BufWriter<W>` can improve the speed of programs that make *small* and
 * *repeated* write calls to the same file or network socket. It does not
 * help when writing very large amounts at once, or writing just one or a few
 * times. It also provides no advantage when writing to a destination that is
 * in memory, like a <code>[Vec]\<u8></code>.
 *
 * It is critical to call [flush] before `BufWriter<W>` is dropped. Though
 * dropping will attempt to flush the contents of the buffer, any errors
 * that happen in the process of dropping will be ignored. Calling [flush]
 * ensures that the buffer is empty and thus dropping will not even attempt
 * file operations.
 *
 * # Examples
 *
 * Let's write the numbers one through ten to a [TcpStream]:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.io.prelude.*
 * import io.github.kotlinmania.rustlang.std.net.TcpStream
 *
 * var stream = TcpStream.connect("127.0.0.1:34254").unwrap()
 * for (i in 0 until 10) {
 *     stream.write(intArrayOf(i + 1)).unwrap()
 * }
 * ```
 *
 * Because we're not buffering, we write each one in turn, incurring the
 * overhead of a system call per byte written. We can fix this with a
 * `BufWriter<W>`:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
 * import io.github.kotlinmania.rustlang.std.io.prelude.*
 * import io.github.kotlinmania.rustlang.std.net.TcpStream
 *
 * var stream = BufWriter.new(TcpStream.connect("127.0.0.1:34254").unwrap())
 * for (i in 0 until 10) {
 *     stream.write(intArrayOf(i + 1)).unwrap()
 * }
 * stream.flush().unwrap()
 * ```
 *
 * By wrapping the stream with a `BufWriter<W>`, these ten writes are all grouped
 * together by the buffer and will all be written out in one system call when
 * the `stream` is flushed.
 *
 * [TcpStream.write]: ../../std/net/struct.TcpStream.html#method.write
 * [TcpStream]: ../../std/net/struct.TcpStream.html
 * [flush]: BufWriter.flush
 */
public open class BufWriter<W : Write<W>> internal constructor(
    bufCtorArg: Vec<UByte, Global>,
    // #30888: If the inner writer panics in a call to write, we don't want to
    // write the buffered data a second time in BufWriter's destructor. This
    // flag tells the Drop impl if it should skip the flush.
    public var panicked: Boolean,
    public var inner: W,
) : Write<BufWriter<W>>,
    AutoCloseable {
    // The buffer. Avoid using this like a normal `Vec` in common code paths.
    // That is, don't use `buf.push`, `buf.extendFromSlice`, or any other
    // methods that require bounds checking or the like. This makes an enormous
    // difference to performance (we may want to stop using a `Vec` entirely).
    public var buf: Vec<UByte, Global> = bufCtorArg
        internal set

    override fun close() {
        this.drop()
    }

    /**
     * Unwraps this `BufWriter<W>`, returning the underlying writer.
     *
     * The buffer is written out before returning the writer.
     *
     * # Errors
     *
     * An [Err] will be returned if an error occurs while flushing the buffer.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
     * import io.github.kotlinmania.rustlang.std.net.TcpStream
     *
     * var buffer = BufWriter.new(TcpStream.connect("127.0.0.1:34254").unwrap())
     * // unwrap the TcpStream and flush the buffer
     * val stream = buffer.intoInner().unwrap()
     * ```
     */
    public open fun intoInner(): Result<W, IntoInnerError<BufWriter<W>>> =
        run {
            val matchVal = this.flushBuf()
            when (matchVal) {
                is Result.Ok -> {
                    Result.Ok<W, IntoInnerError<BufWriter<W>>>(this.intoParts().first)
                }
                is Result.Err -> {
                    val e = matchVal.errValue()
                    Result.Err<W, IntoInnerError<BufWriter<W>>>(IntoInnerError.new(this, e))
                }
            }
        }

    /**
     * Disassembles this `BufWriter<W>`, returning the underlying writer, and any buffered but
     * unwritten data.
     *
     * If the underlying writer panicked, it is not known what portion of the data was written.
     * In this case, we return `WriterPanicked` for the buffered data (from which the buffer
     * contents can still be recovered).
     *
     * `intoParts` makes no attempt to flush data and cannot fail.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
     * import io.github.kotlinmania.rustlang.std.io.Write
     *
     * var buffer = UByteArray(10) { 0u.toUByte() }
     * var stream = BufWriter.new(buffer.asMut())
     * stream.append("too much data")
     * stream.flush().expectErr("it doesn't fit")
     * val (recoveredWriter, bufferedData) = stream.intoParts()
     * check(recoveredWriter.len() == 0)
     * check(bufferedData.unwrap() == "ata".encodeToByteArray())
     * ```
     */
    public open fun intoParts(): Pair<W, Result<Vec<UByte, Global>, WriterPanicked>> {
        val thisRef = ManuallyDrop.new(this)
        val buf = ((thisRef).deref().buf).also { (thisRef).deref().buf = Vec.new(PrimitiveLayouts.U8) }
        val buf1 =
            if (!(thisRef).deref().panicked) {
                Result.Ok<Vec<UByte, Global>, WriterPanicked>(buf)
            } else {
                Result.Err<Vec<UByte, Global>, WriterPanicked>(WriterPanicked(buf = buf))
            }
        // SAFETY: double-drops are prevented by putting `this` in a ManuallyDrop that is never dropped
        val inner = read<W>(NonNull.from((thisRef).deref().inner).asPtr().asConstPtr())
        return Pair(inner, buf1)
    }

    /**
     * Send data in our local buffer into the inner writer, looping as
     * necessary until either it's all been sent or an error occurs.
     *
     * Because all the data in the buffer has been reported to our owner as
     * "successfully written" (by returning nonzero success values from
     * `write`), any 0-length writes from `inner` must be reported as i/o
     * errors from this method.
     */
    public open fun flushBuf(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
        // SAFETY: `<BufWriter as BufferedWriterSpec>.copyFrom` assumes that
        // this will not de-initialize any elements of `self.buf`s spare
        // capacity.

        /**
         * Helper struct to ensure the buffer is updated after all the writes
         * are complete. It tracks the number of written bytes and drains them
         * all from the front of the buffer when dropped.
         */
        open class BufGuard(
            public var buffer: Vec<UByte, Global>,
            public var written: Int,
        ) {
            /**
             * The unwritten part of the buffer
             */
            public open fun remaining(): List<UByte> = ((this.buffer).asSlice().subList(this.written, (this.buffer).len()))

            /**
             * Flag some bytes as removed from the front of the buffer
             */
            public open fun consume(amt: Int) {
                this.written += amt
            }

            /**
             * true if all of the bytes have been written
             */
            public open fun done(): Boolean = this.written >= this.buffer.len()

            public open fun drop() {
                if (this.written > 0) {
                    // Like `self.buffer.drain(.. self.written)` but more obviously
                    // preserving the spare capacity; see note above.
                    val newLen = this.buffer.len() - this.written
                    // SAFETY: Assumes `Vec.asMutSlice` will not
                    // de-initialize any elements of `self.buf`s spare capacity,
                    // and that `<[UByte]>.copyWithin` will not do so either.
                    this.buffer.asSlice().copyWithin(
                        run {
                            val rStart: Int = this.written
                            object : RangeBounds<Int> {
                                override fun startBound(): Bound<Int> = Bound.Included(rStart)
                                override fun endBound(): Bound<Int> = Bound.Unbounded()
                            }
                        },
                        0,
                    )
                    // SAFETY: Assumes `Vec.truncate` will not de-initialize
                    // any elements of `self.buf`s spare capacity,
                    this.buffer.truncate(newLen)
                }
            }
        }
        fun bufGuardNew(buffer: Vec<UByte, Global>): BufGuard = BufGuard(buffer = buffer, written = 0)
        val guard = bufGuardNew(this.buf)
        while (!guard.done()) {
            this.panicked = true
            val r = this.inner.write(guard.remaining())
            this.panicked = false
            when {
                r is Result.Ok && r.okValue() == 0 -> {
                    return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.fromStaticMessage(SimpleMessage(kind = ErrorKind.WriteZero, message = "failed to write the buffered data")))
                }
                r is Result.Ok -> {
                    val n = r.okValue()
                    guard.consume(n)
                }
                r is Result.Err && r.errValue().isInterrupted() -> {}
                r is Result.Err -> {
                    val e = r.errValue()
                    return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(e)
                }
                else -> error("unreachable")
            }
        }
        return Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }

    /**
     * Buffer some data without flushing it, regardless of the size of the
     * data. Writes as much as possible without exceeding capacity. Returns
     * the number of bytes written.
     */
    public open fun writeToBuf(buf: List<UByte>): Int {
        val available = this.spareCapacity()
        val amtToBuffer = available.min(buf.size)
        // SAFETY: `amtToBuffer` is <= buffer's spare capacity by construction.
        run {
            this.writeToBufferUnchecked(((buf).subList(0, amtToBuffer)))
        }
        return amtToBuffer
    }

    /**
     * Gets a reference to the underlying writer.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
     * import io.github.kotlinmania.rustlang.std.net.TcpStream
     *
     * var buffer = BufWriter.new(TcpStream.connect("127.0.0.1:34254").unwrap())
     * // we can use reference just like buffer
     * val reference = buffer.getRef()
     * ```
     */
    public open fun getRef(): W = this.inner

    /**
     * Gets a mutable reference to the underlying writer.
     *
     * It is inadvisable to directly write to the underlying writer.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
     * import io.github.kotlinmania.rustlang.std.net.TcpStream
     *
     * var buffer = BufWriter.new(TcpStream.connect("127.0.0.1:34254").unwrap())
     * // we can use reference just like buffer
     * val reference = buffer.getMut()
     * ```
     */
    public open fun getMut(): kotlin.reflect.KMutableProperty0<W> = this::inner

    /**
     * Returns a reference to the internally buffered data.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
     * import io.github.kotlinmania.rustlang.std.net.TcpStream
     *
     * val bufWriter = BufWriter.new(TcpStream.connect("127.0.0.1:34254").unwrap())
     * // See how many bytes are currently buffered
     * val bytesBuffered = bufWriter.buffer().len()
     * ```
     */
    public open fun buffer(): List<UByte> = this.buf.deref()

    /**
     * Returns a mutable reference to the internal buffer.
     *
     * This can be used to write data directly into the buffer without triggering writers
     * to the underlying writer.
     *
     * That the buffer is a `Vec` is an implementation detail.
     * Callers should not modify the capacity as there currently is no public API to do so
     * and thus any capacity changes would be unexpected by the user.
     */
    public open fun bufferMut(): Vec<UByte, Global> = this.buf

    /**
     * Returns the number of bytes the internal buffer can hold without flushing.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
     * import io.github.kotlinmania.rustlang.std.net.TcpStream
     *
     * val bufWriter = BufWriter.new(TcpStream.connect("127.0.0.1:34254").unwrap())
     * // Check the capacity of the inner buffer
     * val capacity = bufWriter.capacity()
     * // Calculate how many bytes can be written without flushing
     * val withoutFlush = capacity - bufWriter.buffer().len()
     * ```
     */
    public open fun capacity(): Int = this.buf.capacity()

    // Ensure this function does not get inlined into `write`, so that it
    // remains inlineable and its common path remains as short as possible.
    // If this function ends up being called frequently relative to `write`,
    // it's likely a sign that the client is using an improperly sized buffer
    // or their write patterns are somewhat pathological.
    public open fun writeCold(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Int> {
        if (buf.size > this.spareCapacity()) {
            when (val tryResult = this.flushBuf()) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        }
        // Why not len > capacity? To avoid a needless trip through the buffer when the input
        // exactly fills it. We'd just need to flush it to the underlying writer anyway.
        return if (buf.size >= this.buf.capacity()) {
            this.panicked = true
            val r = this.getMut().get().write(buf)
            this.panicked = false
            r
        } else {
            // Write to the buffer. In this case, we write to the buffer even if it fills it
            // exactly. Doing otherwise would mean flushing the buffer, then writing this
            // input to the inner writer, which in many cases would be a worse strategy.
            // SAFETY: There was either enough spare capacity already, or there wasn't and we
            // flushed the buffer to ensure that there is. In the latter case, we know that there
            // is because flushing ensured that our entire buffer is spare capacity, and we entered
            // this block because the input buffer length is less than that capacity. In either
            // case, it's safe to write the input buffer to our buffer.
            run {
                this.writeToBufferUnchecked(buf)
            }
            Result.Ok<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(buf.size)
        }
    }

    // Ensure this function does not get inlined into `writeAll`, so that it
    // remains inlineable and its common path remains as short as possible.
    // If this function ends up being called frequently relative to `writeAll`,
    // it's likely a sign that the client is using an improperly sized buffer
    // or their write patterns are somewhat pathological.
    public open fun writeAllCold(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
        // Normally, `writeAll` just calls `write` in a loop. We can do better
        // by calling `self.getMut().writeAll()` directly, which avoids
        // round trips through the buffer in the event of a series of partial
        // writes in some circumstances.
        if (buf.size > this.spareCapacity()) {
            when (val tryResult = this.flushBuf()) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        }
        // Why not len > capacity? To avoid a needless trip through the buffer when the input
        // exactly fills it. We'd just need to flush it to the underlying writer anyway.
        return if (buf.size >= this.buf.capacity()) {
            this.panicked = true
            val r = this.getMut().get().writeAll(buf)
            this.panicked = false
            r
        } else {
            // Write to the buffer. In this case, we write to the buffer even if it fills it
            // exactly. Doing otherwise would mean flushing the buffer, then writing this
            // input to the inner writer, which in many cases would be a worse strategy.
            // SAFETY: There was either enough spare capacity already, or there wasn't and we
            // flushed the buffer to ensure that there is. In the latter case, we know that there
            // is because flushing ensured that our entire buffer is spare capacity, and we entered
            // this block because the input buffer length is less than that capacity. In either
            // case, it's safe to write the input buffer to our buffer.
            run {
                this.writeToBufferUnchecked(buf)
            }
            Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
        }
    }

    // SAFETY: Requires `buf.len() <= self.buf.capacity() - self.buf.len()`,
    // i.e., that input buffer length is less than or equal to spare capacity.
    public open fun writeToBufferUnchecked(buf: List<UByte>) {
        check(buf.size <= this.spareCapacity())
        val oldLen = this.buf.len()
        val bufLen = buf.size
        val src = buf.asPtr()
        // ignore-tidy-undocumented-unchecked
        run {
            val dst = this.buf.asMutPtr().add(oldLen, PrimitiveLayouts.U8)
            copyNonoverlapping<UByte>(src, dst, bufLen, typeLayoutT = PrimitiveLayouts.U8)
            this.buf.setLen(oldLen + bufLen)
        }
    }

    public open fun spareCapacity(): Int = this.buf.capacity() - this.buf.len()

    public override fun write(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Int> {
        // Use < instead of <= to avoid a needless trip through the buffer in some cases.
        // See `writeCold` for details.
        return if (buf.size < this.spareCapacity()) {
            // SAFETY: safe by above conditional.
            run {
                this.writeToBufferUnchecked(buf)
            }
            Result.Ok<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(buf.size)
        } else {
            this.writeCold(buf)
        }
    }

    public override fun writeAll(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
        // Use < instead of <= to avoid a needless trip through the buffer in some cases.
        // See `writeAllCold` for details.
        return if (buf.size < this.spareCapacity()) {
            // SAFETY: safe by above conditional.
            run {
                this.writeToBufferUnchecked(buf)
            }
            Result.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
        } else {
            this.writeAllCold(buf)
        }
    }

    public override fun writeVectored(bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Int> {
        // Note: Consider applying `@inline` / `@inline(never)` optimizations already applied
        // to `write` and `writeAll`. The performance benefits can be significant. See #79930.
        return if (this.getRef().isWriteVectored()) {
            // We have to handle the possibility that the total length of the buffers overflows
            // `Int` (even though this can only happen if multiple `IoSlice`s reference the
            // same underlying buffer, as otherwise the buffers wouldn't fit in memory). If the
            // computation overflows, then surely the input cannot fit in our buffer, so we forward
            // to the inner writer's `writeVectored` method to let it handle it appropriately.
            var saturatedTotalLen: Int = 0
            for (buf in bufs) {
                saturatedTotalLen = saturatedTotalLen.saturatingAdd(buf.deref().size)
                if (saturatedTotalLen > this.spareCapacity() && !this.buf.isEmpty()) {
                    // Flush if the total length of the input exceeds our buffer's spare capacity.
                    // If we would have overflowed, this condition also holds, and we need to flush.
                    when (val tryResult = this.flushBuf()) {
                        is Result.Ok -> tryResult.okValue()
                        is Result.Err -> return Result.Err<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                    }
                }
                if (saturatedTotalLen >= this.buf.capacity()) {
                    // Forward to our inner writer if the total length of the input is greater than or
                    // equal to our buffer capacity. If we would have overflowed, this condition also
                    // holds, and we punt to the inner writer.
                    this.panicked = true
                    val r = this.getMut().get().writeVectored(bufs)
                    this.panicked = false
                    return r
                }
            }
            // `saturatedTotalLen<self.buf.capacity()` implies that we did not saturate.
            // SAFETY: We checked whether or not the spare capacity was large enough above. If
            // it was, then we're safe already. If it wasn't, we flushed, making sufficient
            // room for any input <= the buffer size, which includes this input.
            run {
                bufs.forEach({ b -> this.writeToBufferUnchecked(b.deref()) })
            }
            Result.Ok<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(saturatedTotalLen)
        } else {
            val iter = ArrayDeque(bufs)
            var totalWritten =
                run {
                    val matchVal =
                        run {
                            var foundItem0: IoSlice? = null
                            while (iter.isNotEmpty()) {
                                val curItem1 = iter.removeFirst()
                                if (({ buf1: IoSlice -> !buf1.deref().isEmpty() })(curItem1)) {
                                    foundItem0 = curItem1
                                    break
                                }
                            }
                            foundItem0
                        }
                    when (matchVal) {
                        null -> {
                            return Result.Ok<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(0)
                        }
                        else -> {
                            val buf1 = matchVal
                            // This is the first non-empty slice to write, so if it does
                            // not fit in the buffer, we still get to flush and proceed.
                            if (buf1.deref().size > this.spareCapacity()) {
                                when (val tryResult = this.flushBuf()) {
                                    is Result.Ok -> tryResult.okValue()
                                    is Result.Err -> return Result.Err<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                                }
                            }
                            if (buf1.deref().size >= this.buf.capacity()) {
                                // The slice is at least as large as the buffering capacity,
                                // so it's better to write it directly, bypassing the buffer.
                                this.panicked = true
                                val r1 = this.getMut().get().write(buf1.deref())
                                this.panicked = false
                                return r1
                            } else {
                                // SAFETY: We checked whether or not the spare capacity was large enough above.
                                // If it was, then we're safe already. If it wasn't, we flushed, making
                                // sufficient room for any input <= the buffer size, which includes this input.
                                run {
                                    this.writeToBufferUnchecked(buf1.deref())
                                }
                                buf1.deref().size
                            }
                        }
                    }
                }
            check(totalWritten != 0)
            for (buf2 in iter) {
                if (buf2.deref().size <= this.spareCapacity()) {
                    // SAFETY: safe by above conditional.
                    run {
                        this.writeToBufferUnchecked(buf2.deref())
                    }
                    // This cannot overflow `Int`. If we are here, we've written all of the bytes
                    // so far to our buffer, and we've ensured that we never exceed the buffer's
                    // capacity. Therefore, `totalWritten` <= `self.buf.capacity()` <= `Int.MAX`.
                    totalWritten += buf2.deref().size
                } else {
                    break
                }
            }
            Result.Ok<Int, io.github.kotlinmania.rustlang.core.io.error.Error>(totalWritten)
        }
    }

    public override fun isWriteVectored(): Boolean = true

    public override fun flush(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> {
        when (val tryResult = this.flushBuf()) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
        return this.getMut().get().flush()
    }

    public open fun fmt(fmt: StringBuilder): Result<Unit, io.github.kotlinmania.rustlang.core.fmt.Error> =
        run {
            DebugStruct(fmt, "BufWriter").field("writer", this.inner).field("buffer", "${this.buf.len()}/${this.buf.capacity()}").finish()
            Result.Ok<Unit, io.github.kotlinmania.rustlang.core.fmt.Error>(Unit)
        }

    public open fun drop() {
        if (!this.panicked) {
            // dtors should not panic, so we ignore a failed flush
            this.flushBuf()
        }
    }

    public companion object {
        public operator fun <W : Write<W>> invoke(
            buf: Vec<UByte, Global>,
            panicked: Boolean,
            inner: W,
        ): BufWriter<W> =
            BufWriter<W>(
                bufCtorArg = buf,
                panicked = panicked,
                inner = inner,
            )

        /**
         * Creates a new `BufWriter<W>` with a default buffer capacity. The default is currently 8 KiB,
         * but may change in the future.
         *
         * # Examples
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
         * import io.github.kotlinmania.rustlang.std.net.TcpStream
         *
         * var buffer = BufWriter.new(TcpStream.connect("127.0.0.1:34254").unwrap())
         * ```
         */
        public fun <W : Write<W>> new(inner: W): BufWriter<W> = BufWriter.withCapacity(DEFAULT_BUF_SIZE, inner)

        /**
         * Attempts to allocate an internal buffer, _then_ calls the provided function
         * to retrieve the inner writer `W`.
         */
        public fun <W : Write<W>> tryNewWith(f: () -> io.github.kotlinmania.rustlang.core.io.error.Result<W>): io.github.kotlinmania.rustlang.core.io.error.Result<BufWriter<W>> {
            val buf =
                when (
                    val tryResult =
                        Vec.tryWithCapacity<UByte>(DEFAULT_BUF_SIZE, PrimitiveLayouts.U8).mapErr({
                            Error.fromStaticMessage(SimpleMessage(kind = ErrorKind.OutOfMemory, message = "failed to allocate write buffer"))
                        })
                ) {
                    is Result.Ok -> tryResult.okValue()
                    is Result.Err -> return Result.Err<BufWriter<W>, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
            val inner =
                when (val tryResult = f()) {
                    is Result.Ok -> tryResult.okValue()
                    is Result.Err -> return Result.Err<BufWriter<W>, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
                }
            return Result.Ok<BufWriter<W>, io.github.kotlinmania.rustlang.core.io.error.Error>(BufWriter(inner = inner, buf = buf, panicked = false))
        }

        /**
         * Creates a new `BufWriter<W>` with at least the specified buffer capacity.
         *
         * # Examples
         *
         * Creating a buffer with a buffer of at least a hundred bytes.
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
         * import io.github.kotlinmania.rustlang.std.net.TcpStream
         *
         * val stream = TcpStream.connect("127.0.0.1:34254").unwrap()
         * var buffer = BufWriter.withCapacity(100, stream)
         * ```
         */
        public fun <W : Write<W>> withCapacity(capacity: Int, inner: W): BufWriter<W> = BufWriter(inner = inner, buf = Vec.withCapacity(capacity, PrimitiveLayouts.U8), panicked = false)
    }
}

/**
 * Error returned for the buffered data from `BufWriter.intoParts`, when the underlying
 * writer has previously panicked.  Contains the (possibly partly written) buffered data.
 *
 * # Example
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
 * import io.github.kotlinmania.rustlang.core.io.error.Error
 * import io.github.kotlinmania.rustlang.core.result.Result
 * import io.github.kotlinmania.rustlang.std.io.Write
 * import io.github.kotlinmania.rustlang.std.panic.AssertUnwindSafe
 * import io.github.kotlinmania.rustlang.std.panic.catchUnwind
 *
 * open class PanickingWriter : Write<PanickingWriter> {
 *     public override fun write(buf: List<UByte>): Result<Int, Error> {
 *         return error("panic")
 *     }
 *
 *     public override fun flush(): Result<Unit, Error> {
 *         return error("panic")
 *     }
 * }
 * var stream = BufWriter.new(PanickingWriter())
 * stream.append("some data")
 * val result = try { Result.Ok<Any?, Throwable>((AssertUnwindSafe({
 *     stream.flush().unwrap()
 * }))()) } catch (e: Throwable) { Result.Err<Any?, Throwable>(e) }
 * check(result.isErr())
 * val (recoveredWriter, bufferedData) = stream.intoParts()
 * check(when (recoveredWriter) {
 *     PanickingWriter -> true
 *     else -> false
 * })
 * check(bufferedData.unwrapErr().intoInner() == "some data".encodeToByteArray())
 * ```
 */
public open class WriterPanicked internal constructor(
    bufCtorArg: Vec<UByte, Global>,
) : io.github.kotlinmania.rustlang.core.error.Error {
    public var buf: Vec<UByte, Global> = bufCtorArg
        internal set

    /**
     * Returns the perhaps-unwritten data.  Some of this data may have been written by the
     * panicking call(s) to the underlying writer, so simply writing it again is not a good idea.
     */
    public open fun intoInner(): Vec<UByte, Global> = this.buf

    public open fun fmt(f: StringBuilder): Result<Unit, io.github.kotlinmania.rustlang.core.fmt.Error> =
        run {
            f.append("BufWriter inner writer panicked, what data remains unwritten is not known")
            Result.Ok<Unit, io.github.kotlinmania.rustlang.core.fmt.Error>(Unit)
        }

    public open fun fmtDebug(f: StringBuilder): Result<Unit, io.github.kotlinmania.rustlang.core.fmt.Error> =
        run {
            DebugStruct(f, "WriterPanicked").field("buffer", "${this.buf.len()}/${this.buf.capacity()}").finish()
            Result.Ok<Unit, io.github.kotlinmania.rustlang.core.fmt.Error>(Unit)
        }

    public companion object {
        public operator fun invoke(
            buf: Vec<UByte, Global>,
        ): WriterPanicked =
            WriterPanicked(
                bufCtorArg = buf,
            )
    }
}

/**
 * Seek to the offset, in bytes, in the underlying writer.
 *
 * Seeking always writes out the internal buffer before seeking.
 */
public fun <W> BufWriter<W>.seek(pos: SeekFrom): io.github.kotlinmania.rustlang.core.io.error.Result<ULong> where W : Write<W>, W : Seek {
    when (val tryResult = this.flushBuf()) {
        is Result.Ok -> tryResult.okValue()
        is Result.Err -> return Result.Err<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
    }
    return this.getMut().get().seek(pos)
}
