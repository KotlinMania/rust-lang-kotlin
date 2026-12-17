// port-lint: source io/buffered/bufreader/buffer.rs
package io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.buffer

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.io.read.Read
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.tryWithCapacity
import io.github.kotlinmania.rustlang.alloc.vec.withCapacity
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedBuf
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.ErrorKind
import io.github.kotlinmania.rustlang.core.io.error.SimpleMessage
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.assumeInitRef
import io.github.kotlinmania.rustlang.core.num.saturatingSub
import io.github.kotlinmania.rustlang.core.ops.range.Bound
import io.github.kotlinmania.rustlang.core.ops.range.RangeBounds
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.copyWithin
import io.github.kotlinmania.rustlang.core.toUsize

// An encapsulation of `BufReader`s buffer management logic.
//
// This module factors out the basic functionality of `BufReader` in order to protect two core
// invariants:
// * `filled` bytes of `buf` are always initialized
// * `pos` is always <= `filled`
// Since this module encapsulates the buffer management logic, we can ensure that the range
// `pos .. filled` is always a valid index into the initialized region of the buffer. This means
// that user code which wants to do reads from a `BufReader` via `buffer` + `consume` can do so
// without encountering any runtime bounds checks.

public open class Buffer internal constructor(
    bufCtorArg: MutableList<MaybeUninit<UByte>>,
    // The current seek offset into `buf`, must always be <= `filled`.
    internal var pos: Usize,
    // Each call to `fillBuf` sets `filled` to indicate how many bytes at the start of `buf` are
    // initialized with bytes from a read.
    internal var filled: Usize,
    // Whether `buf` has been fully initialized. We track this so that we can accurately tell
    // `readBuf` how many bytes of buf are initialized, to bypass as much of its defensive
    // initialization as possible. Calls to `fillBuf` are not required to actually fill the buffer,
    // and omitting this is a huge perf regression for `Read` impls that do not.
    internal var initialized: Boolean,
    private val backingOwner: Vec<UByte, Global>? = null,
) {
    // The buffer.
    public var buf: MutableList<MaybeUninit<UByte>> = bufCtorArg
        internal set

    public open fun drop() {
        backingOwner?.drop()
    }

    public open fun buffer(): List<UByte> {
        // SAFETY: self.pos and self.filled are valid, and self.filled >= self.pos, and
        // that region is initialized because those are all invariants of this type.
        return this.buf.subList(this.pos.toCount(), this.filled.toCount()).assumeInitRef()
    }

    public open fun capacity(): Usize = this.buf.size.toUsize()

    public open fun filled(): Usize = this.filled

    public open fun pos(): Usize = this.pos

    // This is only used by a test which asserts that the initialization-tracking is correct.
    public open fun initialized(): Boolean = this.initialized

    public open fun discardBuffer() {
        this.pos = Usize.ZERO
        this.filled = Usize.ZERO
    }

    public open fun consume(amt: Usize) {
        this.pos = min(this.pos + amt, this.filled)
    }

    /**
     * If there are `amt` bytes available in the buffer, pass a slice containing those bytes to
     * `visitor` and return true. If there are not enough bytes available, return false.
     */
    public open fun consumeWith(amt: Usize, visitor: (List<UByte>) -> Unit): Boolean =
        when (
            val matchVal =
                run {
                    val rRecv = this.buffer()
                    val rRng = 0 until amt.toCount()
                    if (rRng.first >= 0 && rRng.last + 1 <= rRecv.size && rRng.first <= rRng.last + 1) rRecv.subList(rRng.first, rRng.last + 1) else null
                }
        ) {
            null -> {
                false
            }
            else -> {
                val claimed = matchVal
                visitor(claimed)
                // If the indexing into self.buffer() succeeds, amt must be a valid increment.
                this.pos += amt
                true
            }
        }

    public open fun unconsume(amt: Usize) {
        this.pos = this.pos.saturatingSub(amt)
    }

    /**
     * Read more bytes into the buffer without discarding any of its contents
     */
    public open fun <ImplI : Read<ImplI>> readMore(reader: ImplI): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
        val buf = BorrowedBuf.from(this.buf.subList(this.filled.toCount(), this.buf.size))
        if (this.initialized) {
            // SAFETY: `self.initialized` is only set after `self.buf` was
            // fully initialized, and once `self.buf` is fully initialized
            // no part will become uninitialized.
            buf.setInit()
        }
        when (val tryResult = reader.readBuf(buf.unfilled())) {
            is Result.Ok -> tryResult.okValue()
            is Result.Err -> return Result.Err<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
        }
        this.filled += buf.len()
        this.initialized = buf.isInit()
        return Result.Ok<Usize, io.github.kotlinmania.rustlang.core.io.error.Error>(buf.len())
    }

    /**
     * Remove bytes that have already been read from the buffer.
     */
    public open fun backshift() {
        this.buf.copyWithin(
            run {
                val rStart: Usize = this.pos
                val rEnd: Usize = this.filled
                object : RangeBounds<Usize> {
                    override fun startBound(): Bound<Usize> = Bound.Included(rStart)
                    override fun endBound(): Bound<Usize> = Bound.Excluded(rEnd)
                }
            },
            Usize.ZERO,
        )
        this.filled -= this.pos
        this.pos = Usize.ZERO
    }

    public open fun <ImplI : Read<ImplI>> fillBuf(reader: ImplI): io.github.kotlinmania.rustlang.core.io.error.Result<List<UByte>> {
        // If we've reached the end of our internal buffer then we need to fetch
        // some more data from the reader.
        // Branch using `>=` instead of the more correct `==`
        // to tell the compiler that the pos..cap slice is always valid.
        if (this.pos >= this.filled) {
            check(this.pos == this.filled)
            val buf = BorrowedBuf.from(this.buf)
            if (this.initialized) {
                // SAFETY: `self.initialized` is only set after `self.buf` was
                // fully initialized, and once `self.buf` is fully initialized
                // no part will become uninitialized.
                buf.setInit()
            }
            val result = reader.readBuf(buf.unfilled())
            this.pos = Usize.ZERO
            this.filled = buf.len()
            this.initialized = buf.isInit()
            when (val tryResult = result) {
                is Result.Ok -> tryResult.okValue()
                is Result.Err -> return Result.Err<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(tryResult.errValue())
            }
        }
        return Result.Ok<List<UByte>, io.github.kotlinmania.rustlang.core.io.error.Error>(this.buffer())
    }

    public companion object {
        public operator fun invoke(
            buf: MutableList<MaybeUninit<UByte>>,
            pos: Usize,
            filled: Usize,
            initialized: Boolean,
        ): Buffer =
            Buffer(
                bufCtorArg = buf,
                pos = pos,
                filled = filled,
                initialized = initialized,
            )

        public fun withCapacity(capacity: Usize): Buffer {
            val owner = Vec.withCapacity<UByte>(capacity, PrimitiveLayouts.U8)
            val buf = owner.spareCapacityMut().subList(0, capacity.toCount())
            return Buffer(
                bufCtorArg = buf,
                pos = Usize.ZERO,
                filled = Usize.ZERO,
                initialized = false,
                backingOwner = owner,
            )
        }

        public fun tryWithCapacity(capacity: Usize): io.github.kotlinmania.rustlang.core.io.error.Result<Buffer> =
            when (val matchVal = Vec.tryWithCapacity<UByte>(capacity, PrimitiveLayouts.U8)) {
                is Result.Ok -> {
                    val owner = matchVal.okValue()
                    val buf = owner.spareCapacityMut().subList(0, capacity.toCount())
                    Result.Ok<Buffer, io.github.kotlinmania.rustlang.core.io.error.Error>(
                        Buffer(
                            bufCtorArg = buf,
                            pos = Usize.ZERO,
                            filled = Usize.ZERO,
                            initialized = false,
                            backingOwner = owner,
                        ),
                    )
                }
                is Result.Err -> {
                    Result.Err<Buffer, io.github.kotlinmania.rustlang.core.io.error.Error>(Error.fromStaticMessage(SimpleMessage(kind = ErrorKind.OutOfMemory, message = "failed to allocate read buffer")))
                }
            }
    }
}
