package io.github.kotlinmania.rustlang.core.array

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.convert.From
import io.github.kotlinmania.rustlang.core.convert.Infallible
import io.github.kotlinmania.rustlang.core.error.Error
import io.github.kotlinmania.rustlang.core.fmt.fmt
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.assumeInitDrop
import io.github.kotlinmania.rustlang.core.num.uncheckedAdd
import io.github.kotlinmania.rustlang.core.num.uncheckedSub
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * The error type returned when a conversion from a slice to an array fails.
 */
public open class TryFromSliceError(
    public var value: Unit,
) : Error,
    From<Infallible, TryFromSliceError> {
    public var field0: Unit
        get() = value
        set(v) {
            value = v
        }

    public open fun clone(): TryFromSliceError = TryFromSliceError(value)

    public open fun fmt(f: StringBuilder): Result<Unit, io.github.kotlinmania.rustlang.core.fmt.Error> =
        run {
            f.append("could not convert slice to array")
            Result.Ok<Unit, io.github.kotlinmania.rustlang.core.fmt.Error>(Unit)
        }

    public override fun from(value: Infallible): TryFromSliceError = Companion.from(value)

    public companion object {
        public fun typeLayout(): TypeLayout<TryFromSliceError> =
            object : TypeLayout<TryFromSliceError> {
                override val alignBytes: Long = 1L
                override val sizeBytes: Long = 0L
                override fun readNative(addr: Long): TryFromSliceError =
                    TryFromSliceError(
                        (PrimitiveLayouts.UNIT).readNative(addr),
                    )
                override fun writeNative(addr: Long, value: TryFromSliceError) {
                    (PrimitiveLayouts.UNIT).writeNative(addr, value.value)
                }
                override fun readBytes(buf: ByteArray, offset: Int): TryFromSliceError =
                    TryFromSliceError(
                        (PrimitiveLayouts.UNIT).readBytes(buf, offset),
                    )
                override fun writeBytes(buf: ByteArray, offset: Int, value: TryFromSliceError) {
                    (PrimitiveLayouts.UNIT).writeBytes(buf, offset, value.value)
                }
            }

        public fun from(x: Infallible): TryFromSliceError {
            error("unreachable")
        }
    }
}

/**
 * Panic guard for incremental initialization of arrays.
 *
 * Disarm the guard with `mem.forget` once the array has been initialized.
 *
 * # Safety
 *
 * All write accesses to this structure are unchecked and must maintain a correct
 * count of `initialized` elements.
 *
 * To minimize indirection, fields are still pub but callers should at least use
 * `pushUnchecked` to signal that something unchecked is going on.
 */
public open class Guard<T>(
    /**
     * The array to be initialized.
     */
    public var arrayMut: MutableList<MaybeUninit<T>>,
    /**
     * The number of items that have been initialized so far.
     */
    public var initialized: Usize,
) : Drop,
    AutoCloseable {
    override fun close() {
        this.drop()
    }

    /**
     * Adds an item to the array and updates the initialized item counter.
     *
     * # Safety
     *
     * No more than N elements must be initialized.
     */
    public open fun pushUnchecked(item: T) {
        // SAFETY: If `initialized` was correct before and the caller does not
        // invoke this method more than N times, then writes will be in-bounds
        // and slots will not be initialized more than once.
        run {
            this.arrayMut[this.initialized.toIndex()].write(item)
            this.initialized = this.initialized.uncheckedAdd(Usize.ONE)
        }
    }

    public override fun drop() {
        if (false) {
            check(this.initialized <= this.arrayMut.size.toUsize())
        }
        // SAFETY: this slice will contain only initialized objects.
        run {
            this.arrayMut.subList(0, this.initialized.toIndex()).assumeInitDrop()
        }
    }

    public companion object
}

/**
 * Panic guard for incremental initialization of arrays from the back.
 *
 * Elements of the array are populated starting from the end towards the beginning.
 * Disarm the guard with `mem.forget` once the array has been fully initialized.
 *
 * # Safety
 *
 * All write accesses to this structure are unchecked and must maintain a correct
 * count of `initialized` elements.
 */
public open class GuardBack<T>(
    /**
     * The array to be initialized (will be filled from the end).
     */
    public var arrayMut: MutableList<MaybeUninit<T>>,
    /**
     * The number of items that have been initialized so far.
     */
    public var initialized: Usize,
) : Drop,
    AutoCloseable {
    override fun close() {
        this.drop()
    }

    /**
     * Adds an item to the array and updates the initialized item counter.
     *
     * # Safety
     *
     * No more than N elements must be initialized.
     */
    public open fun pushUnchecked(item: T) {
        // SAFETY: If `initialized` was correct before and the caller does not
        // invoke this method more than N times, then writes will be in-bounds
        // and slots will not be initialized more than once.
        run {
            val offset = this.initialized.uncheckedAdd(Usize.ONE)
            val index =
                this.arrayMut.size
                    .toUsize()
                    .uncheckedSub(offset)
            this.arrayMut[index.toIndex()].write(item)
            this.initialized = offset
        }
    }

    public override fun drop() {
        if (false) {
            check(this.initialized <= this.arrayMut.size.toUsize())
        }
        val len = this.arrayMut.size.toUsize()
        // SAFETY: this slice will contain only initialized objects.
        run {
            this.arrayMut.subList((len - this.initialized).toIndex(), len.toIndex()).assumeInitDrop()
        }
    }

    public companion object
}
