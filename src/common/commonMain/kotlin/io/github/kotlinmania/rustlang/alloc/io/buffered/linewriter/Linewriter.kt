// port-lint: source io/buffered/linewriter.rs
package io.github.kotlinmania.rustlang.alloc.io.buffered.linewriter

import io.github.kotlinmania.rustlang.alloc.io.buffered.IntoInnerError
import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
import io.github.kotlinmania.rustlang.alloc.io.buffered.linewritershim.LineWriterShim
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.fmt.Arguments
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.io.write.Write
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Wraps a writer and buffers output to it, flushing whenever a newline
 * (`0x0a`, `'\n'`) is detected.
 *
 * The [BufWriter] struct wraps a writer and buffers its output.
 * But it only does this batched write when it goes out of scope, or when the
 * internal buffer is full. Sometimes, you'd prefer to write each line as it's
 * completed, rather than the entire buffer at once. Enter `LineWriter`. It
 * does exactly that.
 *
 * Like [BufWriter], a `LineWriter`’s buffer will also be flushed when the
 * `LineWriter` goes out of scope or when its internal buffer is full.
 *
 * If there's still a partial line in the buffer when the `LineWriter` is
 * dropped, it will flush those contents.
 *
 * # Examples
 *
 * We can use `LineWriter` to write one line at a time, significantly
 * reducing the number of actual writes to the file.
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.io.buffered.linewriter.LineWriter
 * import io.github.kotlinmania.rustlang.core.io.error.Error
 * import io.github.kotlinmania.rustlang.core.result.Result
 * import io.github.kotlinmania.rustlang.std.fs.File
 * import io.github.kotlinmania.rustlang.std.fs.read
 * import io.github.kotlinmania.rustlang.std.fs.readToString
 * import io.github.kotlinmania.rustlang.std.io.prelude.*
 *
 * fun main(): Result<Unit, Error> {
 *     val roadNotTaken = "I shall be telling this with a sigh\nSomewhere ages and ages hence:\nTwo roads diverged in a wood, and I -\nI took the one less traveled by,\nAnd that has made all the difference.".encodeToByteArray()
 *     val file = when (val tryResult = File.create("poem.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     var file1 = LineWriter.new(file)
 *     when (val tryResult = file1.writeAll("I shall be telling this with a sigh".encodeToByteArray())) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     // No bytes are written until a newline is encountered (or
 *     // the internal buffer is filled).
 *     check(when (val tryResult = readToString("poem.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) } == "")
 *     when (val tryResult = file1.writeAll("\n".encodeToByteArray())) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     check(when (val tryResult = readToString("poem.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) } == "I shall be telling this with a sigh\n")
 *     // Write the rest of the poem.
 *     when (val tryResult = file1.writeAll("Somewhere ages and ages hence:\nTwo roads diverged in a wood, and I -\nI took the one less traveled by,\nAnd that has made all the difference.".encodeToByteArray())) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     // The last line of the poem doesn't end in a newline, so
 *     // we have to flush or drop the `LineWriter` to finish
 *     // writing.
 *     when (val tryResult = file1.flush()) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
 *     // Confirm the whole poem was written.
 *     check(when (val tryResult = read("poem.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) } == roadNotTaken)
 *     return Result.Ok<Unit, Error>(Unit)
 * }
 * return Result.Ok<Unit, Error>(Unit)
 * ```
 */
public open class LineWriter<W : Write<W>> internal constructor(
    innerCtorArg: BufWriter<W>,
) : Write<LineWriter<W>> {
    public var inner: BufWriter<W> = innerCtorArg
        internal set

    /**
     * Gets a mutable reference to the underlying writer.
     *
     * Caution must be taken when calling methods on the mutable reference
     * returned as extra writes could corrupt the output stream.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.linewriter.LineWriter
     * import io.github.kotlinmania.rustlang.core.io.error.Error
     * import io.github.kotlinmania.rustlang.core.result.Result
     * import io.github.kotlinmania.rustlang.std.fs.File
     *
     * fun main(): Result<Unit, Error> {
     *     val file = when (val tryResult = File.create("poem.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     var file1 = LineWriter.new(file)
     *     // we can use reference just like file
     *     val reference = file1.getMut()
     *     return Result.Ok<Unit, Error>(Unit)
     * }
     * return Result.Ok<Unit, Error>(Unit)
     * ```
     */
    public open fun getMut(): W = this.inner.getMut().get()

    /**
     * Unwraps this `LineWriter`, returning the underlying writer.
     *
     * The internal buffer is written out before returning the writer.
     *
     * # Errors
     *
     * An [Err] will be returned if an error occurs while flushing the buffer.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.linewriter.LineWriter
     * import io.github.kotlinmania.rustlang.core.io.error.Error
     * import io.github.kotlinmania.rustlang.core.result.Result
     * import io.github.kotlinmania.rustlang.std.fs.File
     *
     * fun main(): Result<Unit, Error> {
     *     val file = when (val tryResult = File.create("poem.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     val writer: LineWriter<File> = LineWriter.new(file)
     *     val file1: File = when (val tryResult = writer.intoInner()) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     return Result.Ok<Unit, Error>(Unit)
     * }
     * return Result.Ok<Unit, Error>(Unit)
     * ```
     */
    public open fun intoInner(): Result<W, IntoInnerError<LineWriter<W>>> = this.inner.intoInner().mapErr({ err -> err.newWrapped({ inner -> LineWriter(inner = inner) }) })

    /**
     * Gets a reference to the underlying writer.
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.io.buffered.linewriter.LineWriter
     * import io.github.kotlinmania.rustlang.core.io.error.Error
     * import io.github.kotlinmania.rustlang.core.result.Result
     * import io.github.kotlinmania.rustlang.std.fs.File
     *
     * fun main(): Result<Unit, Error> {
     *     val file = when (val tryResult = File.create("poem.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
     *     val file1 = LineWriter.new(file)
     *     val reference = file1.getRef()
     *     return Result.Ok<Unit, Error>(Unit)
     * }
     * return Result.Ok<Unit, Error>(Unit)
     * ```
     */
    public open fun getRef(): W = this.inner.getRef()

    public override fun write(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = LineWriterShim.new(this.inner).write(buf)

    public override fun flush(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = this.inner.flush()

    public override fun writeVectored(bufs: List<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> = LineWriterShim.new(this.inner).writeVectored(bufs)

    public override fun isWriteVectored(): Boolean = this.inner.isWriteVectored()

    public override fun writeAll(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = LineWriterShim.new(this.inner).writeAll(buf)

    public override fun writeAllVectored(bufs: MutableList<IoSlice>): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = LineWriterShim.new(this.inner).writeAllVectored(bufs)

    public override fun writeFmt(args: Arguments): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = LineWriterShim.new(this.inner).writeFmt(args)

    public open fun fmt(fmt: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(fmt, "LineWriter").field("writer", this.getRef()).field("buffer", "${this.inner.buffer().size}/${this.inner.capacity()}").finishNonExhaustive()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public operator fun <W : Write<W>> invoke(
            inner: BufWriter<W>,
        ): LineWriter<W> =
            LineWriter<W>(
                innerCtorArg = inner,
            )

        /**
         * Creates a new `LineWriter`.
         *
         * # Examples
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.alloc.io.buffered.linewriter.LineWriter
         * import io.github.kotlinmania.rustlang.core.io.error.Error
         * import io.github.kotlinmania.rustlang.core.result.Result
         * import io.github.kotlinmania.rustlang.std.fs.File
         *
         * fun main(): Result<Unit, Error> {
         *     val file = when (val tryResult = File.create("poem.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
         *     val file1 = LineWriter.new(file)
         *     return Result.Ok<Unit, Error>(Unit)
         * }
         * return Result.Ok<Unit, Error>(Unit)
         * ```
         */
        public fun <W : Write<W>> new(inner: W): LineWriter<W> {
            // Lines typically aren't that long, don't use a giant buffer
            return LineWriter.withCapacity(1024u.toUsize(), inner)
        }

        /**
         * Creates a new `LineWriter` with at least the specified capacity for the
         * internal buffer.
         *
         * # Examples
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.alloc.io.buffered.linewriter.LineWriter
         * import io.github.kotlinmania.rustlang.core.io.error.Error
         * import io.github.kotlinmania.rustlang.core.result.Result
         * import io.github.kotlinmania.rustlang.std.fs.File
         *
         * fun main(): Result<Unit, Error> {
         *     val file = when (val tryResult = File.create("poem.txt")) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err<Unit, Error>(tryResult.errValue()) }
         *     val file1 = LineWriter.withCapacity(100, file)
         *     return Result.Ok<Unit, Error>(Unit)
         * }
         * return Result.Ok<Unit, Error>(Unit)
         * ```
         */
        public fun <W : Write<W>> withCapacity(capacity: Usize, inner: W): LineWriter<W> = LineWriter(inner = BufWriter.withCapacity(capacity, inner))
    }
}
