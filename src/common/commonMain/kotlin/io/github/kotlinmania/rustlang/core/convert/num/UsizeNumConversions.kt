// rust-kotlin: manual
// port-lint: source convert/num.rs
package io.github.kotlinmania.rustlang.core.convert.num

import io.github.kotlinmania.rustlang.core.I128
import io.github.kotlinmania.rustlang.core.Isize
import io.github.kotlinmania.rustlang.core.U128
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.num.error.IntErrorKind
import io.github.kotlinmania.rustlang.core.num.error.TryFromIntError
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toIsize
import io.github.kotlinmania.rustlang.core.toUsize

// ---- Lossless From for Usize and Isize ----

public fun Usize.Companion.from(value: Boolean): Usize = if (value) Usize.ONE else Usize.ZERO

public fun Usize.Companion.from(value: UByte): Usize = value.toUsize()

public fun Usize.Companion.from(value: UShort): Usize = value.toUsize()

public fun Isize.Companion.from(value: Boolean): Isize = if (value) Isize.ONE else Isize.ZERO

public fun Isize.Companion.from(value: Byte): Isize = value.toIsize()

public fun Isize.Companion.from(value: UByte): Isize = value.toIsize()

public fun Isize.Companion.from(value: Short): Isize = value.toIsize()

// ---- Fallible TryFrom -> Usize ----

public fun Usize.Companion.tryFrom(value: Byte): Result<Usize, TryFromIntError> =
    if (value < 0) {
        Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
    } else {
        Result.Ok(value.toUsize())
    }

public fun Usize.Companion.tryFrom(value: Short): Result<Usize, TryFromIntError> =
    if (value < 0) {
        Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
    } else {
        Result.Ok(value.toUsize())
    }

public fun Usize.Companion.tryFrom(value: Int): Result<Usize, TryFromIntError> =
    if (value < 0) {
        Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
    } else {
        Result.Ok(value.toUsize())
    }

public fun Usize.Companion.tryFrom(value: Long): Result<Usize, TryFromIntError> =
    when {
        value < 0L -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value.toULong() > Usize.MAX.toULong() -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toUsize())
    }

public fun Usize.Companion.tryFrom(value: I128): Result<Usize, TryFromIntError> =
    when {
        value < I128.ZERO -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value > I128.fromULong(Usize.MAX.toULong()) -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toUsize())
    }

public fun Usize.Companion.tryFrom(value: Isize): Result<Usize, TryFromIntError> =
    if (value < Isize.ZERO) {
        Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
    } else {
        Result.Ok(value.toUsize())
    }

public fun Usize.Companion.tryFrom(value: UByte): Result<Usize, TryFromIntError> = Result.Ok(value.toUsize())

public fun Usize.Companion.tryFrom(value: UShort): Result<Usize, TryFromIntError> = Result.Ok(value.toUsize())

public fun Usize.Companion.tryFrom(value: UInt): Result<Usize, TryFromIntError> = Result.Ok(value.toUsize())

public fun Usize.Companion.tryFrom(value: ULong): Result<Usize, TryFromIntError> =
    if (value > Usize.MAX.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toUsize())
    }

public fun Usize.Companion.tryFrom(value: U128): Result<Usize, TryFromIntError> =
    if (value > U128.fromULong(Usize.MAX.toULong())) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toUsize())
    }

public fun Usize.Companion.tryFrom(value: Usize): Result<Usize, TryFromIntError> = Result.Ok(value)

// ---- Fallible TryFrom -> Isize ----

public fun Isize.Companion.tryFrom(value: Byte): Result<Isize, TryFromIntError> = Result.Ok(value.toIsize())

public fun Isize.Companion.tryFrom(value: Short): Result<Isize, TryFromIntError> = Result.Ok(value.toIsize())

public fun Isize.Companion.tryFrom(value: Int): Result<Isize, TryFromIntError> = Result.Ok(value.toIsize())

public fun Isize.Companion.tryFrom(value: Long): Result<Isize, TryFromIntError> =
    when {
        value < Isize.MIN.toLong() -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value > Isize.MAX.toLong() -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toIsize())
    }

public fun Isize.Companion.tryFrom(value: I128): Result<Isize, TryFromIntError> =
    when {
        value < I128.fromLong(Isize.MIN.toLong()) -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value > I128.fromLong(Isize.MAX.toLong()) -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toIsize())
    }

public fun Isize.Companion.tryFrom(value: Isize): Result<Isize, TryFromIntError> = Result.Ok(value)

public fun Isize.Companion.tryFrom(value: UByte): Result<Isize, TryFromIntError> = Result.Ok(value.toIsize())

public fun Isize.Companion.tryFrom(value: UShort): Result<Isize, TryFromIntError> =
    if (value.toULong() > Isize.MAX.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toIsize())
    }

public fun Isize.Companion.tryFrom(value: UInt): Result<Isize, TryFromIntError> =
    if (value.toULong() > Isize.MAX.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toIsize())
    }

public fun Isize.Companion.tryFrom(value: ULong): Result<Isize, TryFromIntError> =
    if (value > Isize.MAX.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toIsize())
    }

public fun Isize.Companion.tryFrom(value: U128): Result<Isize, TryFromIntError> =
    if (value > U128.fromULong(Isize.MAX.toULong())) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toIsize())
    }

public fun Isize.Companion.tryFrom(value: Usize): Result<Isize, TryFromIntError> =
    if (value.toULong() > Isize.MAX.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toIsize())
    }

// ---- Fallible TryFrom(Usize) -> target primitives ----

public fun UByte.Companion.tryFrom(value: Usize): Result<UByte, TryFromIntError> =
    if (value.toULong() > UByte.MAX_VALUE.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toUByte())
    }

public fun UShort.Companion.tryFrom(value: Usize): Result<UShort, TryFromIntError> =
    if (value.toULong() > UShort.MAX_VALUE.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toUShort())
    }

public fun UInt.Companion.tryFrom(value: Usize): Result<UInt, TryFromIntError> =
    if (value.toULong() > UInt.MAX_VALUE.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toUInt())
    }

public fun ULong.Companion.tryFrom(value: Usize): Result<ULong, TryFromIntError> = Result.Ok(value.toULong())

public fun U128.Companion.tryFrom(value: Usize): Result<U128, TryFromIntError> = Result.Ok(value.toU128())

public fun Byte.Companion.tryFrom(value: Usize): Result<Byte, TryFromIntError> =
    if (value.toULong() > Byte.MAX_VALUE.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toByte())
    }

public fun Short.Companion.tryFrom(value: Usize): Result<Short, TryFromIntError> =
    if (value.toULong() > Short.MAX_VALUE.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toShort())
    }

public fun Int.Companion.tryFrom(value: Usize): Result<Int, TryFromIntError> =
    if (value.toULong() > Int.MAX_VALUE.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toInt())
    }

public fun Long.Companion.tryFrom(value: Usize): Result<Long, TryFromIntError> =
    if (value.toULong() > Long.MAX_VALUE.toULong()) {
        Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
    } else {
        Result.Ok(value.toLong())
    }

public fun I128.Companion.tryFrom(value: Usize): Result<I128, TryFromIntError> = Result.Ok(value.toI128())

// ---- Fallible TryFrom(Isize) -> target primitives ----

public fun UByte.Companion.tryFrom(value: Isize): Result<UByte, TryFromIntError> =
    when {
        value < Isize.ZERO -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value.toULong() > UByte.MAX_VALUE.toULong() -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toUByte())
    }

public fun UShort.Companion.tryFrom(value: Isize): Result<UShort, TryFromIntError> =
    when {
        value < Isize.ZERO -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value.toULong() > UShort.MAX_VALUE.toULong() -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toUShort())
    }

public fun UInt.Companion.tryFrom(value: Isize): Result<UInt, TryFromIntError> =
    when {
        value < Isize.ZERO -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value.toULong() > UInt.MAX_VALUE.toULong() -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toUInt())
    }

public fun ULong.Companion.tryFrom(value: Isize): Result<ULong, TryFromIntError> =
    if (value < Isize.ZERO) {
        Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
    } else {
        Result.Ok(value.toULong())
    }

public fun U128.Companion.tryFrom(value: Isize): Result<U128, TryFromIntError> =
    if (value < Isize.ZERO) {
        Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
    } else {
        Result.Ok(value.toU128())
    }

public fun Byte.Companion.tryFrom(value: Isize): Result<Byte, TryFromIntError> =
    when {
        value.toLong() < Byte.MIN_VALUE.toLong() -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value.toLong() > Byte.MAX_VALUE.toLong() -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toByte())
    }

public fun Short.Companion.tryFrom(value: Isize): Result<Short, TryFromIntError> =
    when {
        value.toLong() < Short.MIN_VALUE.toLong() -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value.toLong() > Short.MAX_VALUE.toLong() -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toShort())
    }

public fun Int.Companion.tryFrom(value: Isize): Result<Int, TryFromIntError> =
    when {
        value.toLong() < Int.MIN_VALUE.toLong() -> Result.Err(TryFromIntError(IntErrorKind.NegOverflow))
        value.toLong() > Int.MAX_VALUE.toLong() -> Result.Err(TryFromIntError(IntErrorKind.PosOverflow))
        else -> Result.Ok(value.toInt())
    }

public fun Long.Companion.tryFrom(value: Isize): Result<Long, TryFromIntError> = Result.Ok(value.toLong())

public fun I128.Companion.tryFrom(value: Isize): Result<I128, TryFromIntError> = Result.Ok(value.toI128())
