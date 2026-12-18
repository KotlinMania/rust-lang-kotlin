// port-lint: source net/display_buffer.rs
package io.github.kotlinmania.rustlang.core.net.displaybuffer

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.assumeInitRef
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.writeCopyOfSlice
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.getMut
import io.github.kotlinmania.rustlang.core.str.fromUtf8Unchecked
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Used for slow path in `Display` implementations when alignment is required.
 */
public open class DisplayBuffer internal constructor(
    bufCtorArg: MutableList<MaybeUninit<UByte>>,
    public var len: Usize,
) : Appendable {
    public var buf: MutableList<MaybeUninit<UByte>> = bufCtorArg
        internal set

    public override fun append(value: CharSequence?): Appendable {
        this.writeStr(value?.toString() ?: "null")
        return this
    }

    public override fun append(value: CharSequence?, startIndex: Int, endIndex: Int): Appendable {
        this.writeStr((value ?: "null").subSequence(startIndex, endIndex).toString())
        return this
    }

    public override fun append(value: Char): Appendable {
        this.writeStr(value.toString())
        return this
    }

    public open fun writeFmt(s: String): Result<Unit, Error> = this.writeStr(s)

    public open fun asStr(): String {
        // SAFETY: `buf` is only written to by the `fmt.Write.writeStr` implementation
        // which writes a valid UTF-8 string to `buf` and correctly sets `len`.
        return run {
            val s = ((this.buf).subList(0, this.len.toIndex())).assumeInitRef()
            fromUtf8Unchecked(s)
        }
    }

    public open fun writeStr(s: String): Result<Unit, Error> {
        val bytes = s.encodeToByteArray().map { it.toUByte() }
        return when (val matchVal = this.buf.getMut(this.len until (this.len + bytes.size.toUsize()))) {
            null -> {
                Result.Err<Unit, Error>(Error())
            }
            else -> {
                val buf = matchVal
                buf.writeCopyOfSlice(bytes)
                this.len += bytes.size.toUsize()
                Result.Ok<Unit, Error>(Unit)
            }
        }
    }

    public companion object {
        public operator fun invoke(
            buf: MutableList<MaybeUninit<UByte>>,
            len: Usize,
        ): DisplayBuffer =
            DisplayBuffer(
                bufCtorArg = buf,
                len = len,
            )

        public fun new(buf: MutableList<MaybeUninit<UByte>>): DisplayBuffer = DisplayBuffer(buf = buf, len = Usize.ZERO)

        public fun buffer(size: Usize = Usize.ZERO): MutableList<MaybeUninit<UByte>> =
            run {
                val repeatElem0 = MaybeUninit.uninit(PrimitiveLayouts.U8)
                MutableList(size.toCount()) { repeatElem0 }
            }
    }
}
