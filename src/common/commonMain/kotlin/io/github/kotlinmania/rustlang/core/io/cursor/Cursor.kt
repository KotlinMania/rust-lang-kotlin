// port-lint: source io/cursor.rs
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.io.cursor

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.convert.AsMut
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.ErrorKind
import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.core.io.error.SimpleMessage
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.io.seek.SeekFrom
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.mem.allocateNativeCell
import io.github.kotlinmania.rustlang.core.num.checkedAddSigned
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.slice.splitAt
import io.github.kotlinmania.rustlang.core.slice.splitAtMut
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

// Note(#74481): Hard-links required to link from `core` to `std`

/**
 * A `Cursor` wraps an in-memory buffer and provides it with a
 * [Seek] implementation.
 *
 * `Cursor`s are used with in-memory buffers, anything implementing
 * <code>[AsRef]<\[u8]></code>, to allow them to implement [Read] and/or [Write],
 * allowing these buffers to be used anywhere you might use a reader or writer
 * that does actual I/O.
 *
 * The standard library implements some I/O traits on various types which
 * are commonly used as a buffer, like <code>Cursor<[Vec]\<u8>></code> and
 * <code>Cursor<[&\[u8\]][bytes]></code>.
 *
 * # Examples
 *
 * We may want to write bytes to a [File] in our production
 * code, but use an in-memory buffer in our tests. We can do this with
 * `Cursor`:
 *
 * [File]: ../../std/fs/struct.File.html
 * [Read]: ../../std/io/trait.Read.html
 * [Vec]: ../../alloc/vec/struct.Vec.html
 *
 * ```kotlin
 * import std.fs.File
 * import std.io.SeekFrom
 * import std.io.prelude.*
 *
 * // a library function we've written
 * fun <W> writeTenBytesAtEnd(writer: W): io.Result<Unit> where W : Write<W>, W : Seek {
 *     writer.seek(SeekFrom.End(-10)).getOrElse { return Result.failure(it) }
 *     for (i in 0 until 10) {
 *         writer.write(listOf(i)).getOrElse { return Result.failure(it) }
 *     }
 *     // all went well
 *     return Result.success(Unit)
 * }
 * // Here's some code that uses this library function.
 * //
 * // We might want to use a BufReader here for efficiency, but let's
 * // keep this example focused.
 * var file = File.create("foo.txt").getOrElse { return Result.failure(it) }
 * // First, we need to allocate 10 bytes to be able to write into.
 * file.setLen(10).getOrElse { return Result.failure(it) }
 * writeTenBytesAtEnd(file).getOrElse { return Result.failure(it) }
 * ```
 */
public open class Cursor<T>(
    public var inner: T,
    public var pos: ULong,
) {
    /**
     * Consumes this cursor, returning the underlying value.
     *
     * # Examples
     *
     * ```kotlin
     * import std.io.Cursor
     *
     * val buff = Cursor.new(mutableListOf())
     * val vec = buff.intoInner()
     * ```
     */
    public open fun intoInner(): T = this.inner

    /**
     * Gets a reference to the underlying value in this cursor.
     *
     * # Examples
     *
     * ```kotlin
     * import std.io.Cursor
     *
     * val buff = Cursor.new(mutableListOf())
     * val reference = buff.getRef()
     * ```
     */
    public open fun getRef(): T = this.inner

    /**
     * Gets a mutable reference to the underlying value in this cursor.
     *
     * Care should be taken to avoid modifying the internal I/O state of the
     * underlying value as it may corrupt this cursor's position.
     *
     * # Examples
     *
     * ```kotlin
     * import std.io.Cursor
     *
     * var buff = Cursor.new(mutableListOf())
     * val reference = buff.getMut()
     * ```
     */
    public open fun getMut(): kotlin.reflect.KMutableProperty0<T> = this::inner

    /**
     * Returns the current position of this cursor.
     *
     * # Examples
     *
     * ```kotlin
     * import std.io.Cursor
     * import std.io.SeekFrom
     * import std.io.prelude.*
     *
     * var buff = Cursor.new(mutableListOf(1, 2, 3, 4, 5))
     * check(buff.position() == 0)
     * buff.seek(SeekFrom.Current(2)).unwrap()
     * check(buff.position() == 2)
     * buff.seek(SeekFrom.Current(-1)).unwrap()
     * check(buff.position() == 1)
     * ```
     */
    public open fun position(): ULong = this.pos

    /**
     * Sets the position of this cursor.
     *
     * # Examples
     *
     * ```kotlin
     * import std.io.Cursor
     *
     * var buff = Cursor.new(mutableListOf(1, 2, 3, 4, 5))
     * check(buff.position() == 0)
     * buff.setPosition(2)
     * check(buff.position() == 2)
     * buff.setPosition(4)
     * check(buff.position() == 4)
     * ```
     */
    public open fun setPosition(pos: ULong) {
        this.pos = pos
    }

    public open fun intoPartsMut(): Pair<RustMutableReference<ULong>, T> = Pair(RustMutableReference(allocateNativeCell(this.pos, PrimitiveLayouts.U64), PrimitiveLayouts.U64), this.inner)

    public open fun clone(): Cursor<T> = Cursor(inner = this.inner.clone(), pos = this.pos)

    public open fun cloneFrom(other: Cursor<T>) {
        this.inner = other.inner
        this.pos = other.pos
    }

    public companion object {
        // Note(#74481): Hard-links required to link from `core` to `alloc`

        /**
         * Creates a new cursor wrapping the provided underlying in-memory buffer.
         *
         * Cursor initial position is `0` even if underlying buffer (e.g., [Vec])
         * is not empty. So writing to cursor starts with overwriting [Vec]
         * content, not with appending to it.
         *
         * [Vec]: ../../alloc/vec/struct.Vec.html
         *
         * # Examples
         *
         * ```kotlin
         * import std.io.Cursor
         *
         * val buff = Cursor.new(mutableListOf())
         * ```
         */
        public fun <T> new(inner: T): Cursor<T> = Cursor(pos = 0uL, inner = inner)
    }
}

/**
 * Splits the underlying slice at the cursor position and returns them.
 *
 * # Examples
 *
 * ```kotlin
 * import std.io.Cursor
 *
 * @feature(cursorSplit)
 * public fun doctestEntry() {
 *     var buff = Cursor.new(mutableListOf(1, 2, 3, 4, 5))
 *     check(buff.split() == Pair(listOf().asSlice(), listOf(1, 2, 3, 4, 5).asSlice()))
 *     buff.setPosition(2)
 *     check(buff.split() == Pair(listOf(1, 2).asSlice(), listOf(3, 4, 5).asSlice()))
 *     buff.setPosition(6)
 *     check(buff.split() == Pair(listOf(1, 2, 3, 4, 5).asSlice(), listOf().asSlice()))
 * }
 * ```
 */
public fun Cursor<List<UByte>>.split(): Pair<List<UByte>, List<UByte>> {
    val slice = this.inner
    val pos = this.pos.min(slice.len().toULong())
    return slice.splitAt(pos.toUsize())
}

/**
 * Splits the underlying slice at the cursor position and returns them
 * mutably.
 *
 * # Examples
 *
 * ```kotlin
 * import std.io.Cursor
 *
 * @feature(cursorSplit)
 * public fun doctestEntry() {
 *     var buff = Cursor.new(mutableListOf(1, 2, 3, 4, 5))
 *     check(buff.splitMut() == Pair(listOf().asMutSlice(), listOf(1, 2, 3, 4, 5).asMutSlice()))
 *     buff.setPosition(2)
 *     check(buff.splitMut() == Pair(listOf(1, 2).asMutSlice(), listOf(3, 4, 5).asMutSlice()))
 *     buff.setPosition(6)
 *     check(buff.splitMut() == Pair(listOf(1, 2, 3, 4, 5).asMutSlice(), listOf().asMutSlice()))
 * }
 * ```
 */
public fun <T> Cursor<T>.splitMut(): Pair<MutableList<UByte>, MutableList<UByte>> where T : AsMut<List<UByte>> {
    val slice = this.inner.asMut()
    val pos = this.pos.min(slice.len().toULong())
    return slice.splitAtMut(pos.toUsize())
}

/**
 * Non-resizing [Write.write] implementation for slices.
 * Exported for `Cursor<Holder<[UByte], A >>`s implementation of [Write].
 */
public fun sliceWrite(posMut: RustMutableReference<ULong>, slice: MutableList<UByte>, buf: List<UByte>): Result<Usize> {
    val posMut1 = posMut
    val pos = minOf((posMut1).read(), slice.size.toULong())
    val dst = slice.subList((pos.toInt()), slice.size)
    val amt = minOf(buf.size, dst.size)
    run {
        val dstTmp0 = dst
        val srcTmp0 = ((buf).subList(0, amt))
        for (idxTmp0 in srcTmp0.indices) dstTmp0[idxTmp0] = srcTmp0[idxTmp0]
    }
    (posMut1).let { targetPlace ->
        var currentValue = targetPlace.read()
        currentValue += (amt.toULong())
        targetPlace.write(currentValue)
    }
    return RustResult.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(amt.toUsize())
}

/**
 * Non-resizing [Write.writeVectored] implementation for slices.
 * Exported for `Cursor<Holder<[UByte], A >>`s implementation of [Write].
 */
public fun sliceWriteVectored(posMut: RustMutableReference<ULong>, slice: MutableList<UByte>, bufs: List<IoSlice>): Result<Usize> {
    var nwritten = Usize.ZERO
    for (buf in bufs) {
        val n =
            when (val tryResult = sliceWrite(posMut, slice, buf.deref())) {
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

/**
 * Non-resizing [Write.writeAll] implementation for slices.
 * Exported for `Cursor<Holder<[UByte], A >>`s implementation of [Write].
 */
public fun sliceWriteAll(posMut: RustMutableReference<ULong>, slice: MutableList<UByte>, buf: List<UByte>): Result<Unit> {
    val n =
        when (val tryResult = sliceWrite(posMut, slice, buf)) {
            is RustResult.Ok<*, *> -> tryResult.okValue()
            is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
    return if (n < buf.size.toUsize()) {
        RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
    } else {
        RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
    }
}

/**
 * Non-resizing [Write.writeAllVectored] implementation for slices.
 * Exported for `Cursor<Holder<[UByte], A >>`s implementation of [Write].
 */
public fun sliceWriteAllVectored(posMut: RustMutableReference<ULong>, slice: MutableList<UByte>, bufs: List<IoSlice>): Result<Unit> {
    for (buf in bufs) {
        val n =
            when (val tryResult = sliceWrite(posMut, slice, buf.deref())) {
                is RustResult.Ok<*, *> -> tryResult.okValue()
                is RustResult.Err<*, *> -> return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        if (n < buf.deref().size.toUsize()) {
            return RustResult.Err<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.WRITE_ALL_EOF)
        }
    }
    return RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)
}

public fun Cursor<MutableList<UByte>>.write(buf: List<UByte>): Result<Usize> {
    val (pos, inner) = this.intoPartsMut()
    return sliceWrite(pos, inner, buf)
}

public fun Cursor<MutableList<UByte>>.writeVectored(bufs: List<IoSlice>): Result<Usize> {
    val (pos, inner) = this.intoPartsMut()
    return sliceWriteVectored(pos, inner, bufs)
}

public fun Cursor<MutableList<UByte>>.isWriteVectored(): Boolean = true

public fun Cursor<MutableList<UByte>>.writeAll(buf: List<UByte>): Result<Unit> {
    val (pos, inner) = this.intoPartsMut()
    return sliceWriteAll(pos, inner, buf)
}

public fun Cursor<MutableList<UByte>>.writeAllVectored(bufs: MutableList<IoSlice>): Result<Unit> {
    val (pos, inner) = this.intoPartsMut()
    return sliceWriteAllVectored(pos, inner, bufs)
}

public fun Cursor<MutableList<UByte>>.flush(): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

public fun Cursor<UByteArray>.write(buf: List<UByte>, n: Usize = Usize.ZERO): Result<Usize> {
    val (pos, inner) = this.intoPartsMut()
    return sliceWrite(pos, inner.toMutableList(), buf)
}

public fun Cursor<UByteArray>.writeVectored(bufs: List<IoSlice>, n: Usize = Usize.ZERO): Result<Usize> {
    val (pos, inner) = this.intoPartsMut()
    return sliceWriteVectored(pos, inner.toMutableList(), bufs)
}

public fun Cursor<UByteArray>.isWriteVectored(n: Usize = Usize.ZERO): Boolean = true

public fun Cursor<UByteArray>.writeAll(buf: List<UByte>, n: Usize = Usize.ZERO): Result<Unit> {
    val (pos, inner) = this.intoPartsMut()
    return sliceWriteAll(pos, inner.toMutableList(), buf)
}

public fun Cursor<UByteArray>.writeAllVectored(bufs: MutableList<IoSlice>, n: Usize = Usize.ZERO): Result<Unit> {
    val (pos, inner) = this.intoPartsMut()
    return sliceWriteAllVectored(pos, inner.toMutableList(), bufs)
}

public fun Cursor<UByteArray>.flush(n: Usize = Usize.ZERO): Result<Unit> = RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.io.error.Error>(Unit)

public fun Cursor<List<UByte>>.seek(style: SeekFrom): Result<ULong> {
    val (basePos, offset) =
        when (style) {
            is SeekFrom.Start -> {
                val (n) = style
                this.setPosition(n)
                return RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(n)
            }
            is SeekFrom.End -> {
                val (n1) = style
                Pair(this.getRef().len().toULong(), n1)
            }
            is SeekFrom.Current -> {
                val (n2) = style
                Pair(this.position(), n2)
            }
        }
    return when (val matchVal = basePos.checkedAddSigned(offset)) {
        null -> RustResult.Err<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.fromStaticMessage(SimpleMessage(kind = ErrorKind.InvalidInput, message = "invalid seek to a negative or overflowing position")))
        else -> {
            val n3 = matchVal
            this.setPosition(n3)
            RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(n3)
        }
    }
}

public fun Cursor<List<UByte>>.streamLen(): Result<ULong> = RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(this.getRef().len().toULong())

public fun Cursor<List<UByte>>.streamPosition(): Result<ULong> = RustResult.Ok<ULong, io.github.kotlinmania.rustlang.core.io.error.Error>(this.position())

/**
 * Trait used to allow indirect implementation of `Write` for `Cursor<Self>`.
 * Since [Cursor] is not a foundational type, it is not possible to implement
 * `Write` for `Cursor<T>` if `Write` is defined in `libcore` and `T` is in a
 * downstream crate (e.g., `liballoc` or `libstd`).
 *
 * Methods are identical in purpose and meaning to their `Write` namesakes.
 */
public interface WriteThroughCursor<T> {
    public fun write(thisRef: Cursor<T>, buf: List<UByte>): Result<Usize>

    public fun writeVectored(thisRef: Cursor<T>, bufs: List<IoSlice>): Result<Usize>

    public fun isWriteVectored(thisRef: Cursor<T>): Boolean

    public fun writeAll(thisRef: Cursor<T>, buf: List<UByte>): Result<Unit>

    public fun writeAllVectored(thisRef: Cursor<T>, bufs: MutableList<IoSlice>): Result<Unit>

    public fun flush(thisRef: Cursor<T>): Result<Unit>
}
