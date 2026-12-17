// port-lint: source escape.rs
package io.github.kotlinmania.rustlang.core.escape

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.ascii.asciichar.AsciiChar
import io.github.kotlinmania.rustlang.core.ascii.asciichar.asStr
import io.github.kotlinmania.rustlang.core.convert.num.from
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.range.advanceBackBy
import io.github.kotlinmania.rustlang.core.iter.range.advanceBy
import io.github.kotlinmania.rustlang.core.iter.range.next
import io.github.kotlinmania.rustlang.core.iter.range.nextBack
import io.github.kotlinmania.rustlang.core.num.leadingZeros
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asAscii
import io.github.kotlinmania.rustlang.core.slice.getUnchecked
import io.github.kotlinmania.rustlang.core.toUsize

// Helper code for character escaping.

public val HEX_DIGITS: List<AsciiChar> = "0123456789abcdef".encodeToByteArray().asAscii()!!

/**
 * Escapes a character with `\x` representation.
 *
 * Returns a buffer with the escaped representation and its corresponding range.
 */
public fun backslash(a: AsciiChar, n: Usize = Usize.ZERO): Pair<List<AsciiChar>, Range<UByte>> {
    check(n >= 2u)
    val output = MutableList<AsciiChar>(n.toIndex()) { AsciiChar.Null }
    output[0] = AsciiChar.ReverseSolidus
    output[1] = a
    return Pair(output, Range(start = 0u.toUByte(), end = 2u.toUByte()))
}

/**
 * Escapes a character with `\xNN` representation.
 *
 * Returns a buffer with the escaped representation and its corresponding range.
 */
public fun hexEscape(byte: UByte, n: Usize = Usize.ZERO): Pair<List<AsciiChar>, Range<UByte>> {
    check(n >= 4u)
    val output = MutableList<AsciiChar>(n.toIndex()) { AsciiChar.Null }
    val hi = HEX_DIGITS[((byte.toUInt() shr 4).toUByte()).toInt()]
    val lo = HEX_DIGITS[(byte and 0xfu.toUByte()).toInt()]
    output[0] = AsciiChar.ReverseSolidus
    output[1] = AsciiChar.SmallX
    output[2] = hi
    output[3] = lo
    return Pair(output, Range(start = 0u.toUByte(), end = 4u.toUByte()))
}

/**
 * Returns a buffer with the verbatim character and its corresponding range.
 */
public fun verbatim(a: AsciiChar, n: Usize = Usize.ZERO): Pair<List<AsciiChar>, Range<UByte>> {
    check(n >= 1u)
    val output = MutableList<AsciiChar>(n.toIndex()) { AsciiChar.Null }
    output[0] = a
    return Pair(output, Range(start = 0u.toUByte(), end = 1u.toUByte()))
}

/**
 * Escapes an ASCII character.
 *
 * Returns a buffer with the escaped representation and its corresponding range.
 */
public fun escapeAscii(byte: UByte, n: Usize = Usize.ZERO): Pair<List<AsciiChar>, Range<UByte>> {
    check(n >= 4u)
    return when (byte) {
        9u.toUByte() -> backslash(AsciiChar.SmallT, n)
        13u.toUByte() -> backslash(AsciiChar.SmallR, n)
        10u.toUByte() -> backslash(AsciiChar.SmallN, n)
        92u.toUByte() -> backslash(AsciiChar.ReverseSolidus, n)
        39u.toUByte() -> backslash(AsciiChar.Apostrophe, n)
        34u.toUByte() -> {
            backslash(AsciiChar.QuotationMark, n)
        }
        in 0x00u.toUByte()..0x1Fu.toUByte(), 0x7Fu.toUByte() -> hexEscape(byte, n)
        else ->
            when (val matchVal = AsciiChar.fromU8(byte)) {
                null -> hexEscape(byte, n)
                else -> {
                    val a = matchVal
                    verbatim(a, n)
                }
            }
    }
}

/**
 * Escapes a character with `\u(NNNN)` representation.
 *
 * Returns a buffer with the escaped representation and its corresponding range.
 */
public fun escapeUnicode(c: Char, n: Usize = Usize.ZERO): Pair<List<AsciiChar>, Range<UByte>> {
    check(n >= 10u && n < UByte.MAX_VALUE.toUsize())
    val c1 = c.code.toUInt()
    // OR-ing `1` ensures that for `c == 0` the code computes that
    // one digit should be printed.
    val start = (c1 or 1u).leadingZeros().toInt() / 4 - 2
    val output = MutableList<AsciiChar>(n.toIndex()) { AsciiChar.Null }
    output[3] = HEX_DIGITS[((c1 shr 20) and 15u).toInt()]
    output[4] = HEX_DIGITS[((c1 shr 16) and 15u).toInt()]
    output[5] = HEX_DIGITS[((c1 shr 12) and 15u).toInt()]
    output[6] = HEX_DIGITS[((c1 shr 8) and 15u).toInt()]
    output[7] = HEX_DIGITS[((c1 shr 4) and 15u).toInt()]
    output[8] = HEX_DIGITS[((c1 shr 0) and 15u).toInt()]
    output[9] = AsciiChar.RightCurlyBracket
    output[start + 0] = AsciiChar.ReverseSolidus
    output[start + 1] = AsciiChar.SmallU
    output[start + 2] = AsciiChar.LeftCurlyBracket
    return Pair(output, Range(start = (start.toUByte()), end = (n.toUByte())))
}

public open class MaybeEscapedCharacter(
    public var escapeSeq: List<AsciiChar>? = null,
    public var literal: Char? = null,
)

/**
 * Marker type to indicate that the character is always escaped,
 * used to optimize the iterator implementation.
 */
public open class AlwaysEscaped {
    public open fun clone(): AlwaysEscaped = AlwaysEscaped()

    public companion object
}

/**
 * Marker type to indicate that the character may be escaped,
 * used to optimize the iterator implementation.
 */
public open class MaybeEscaped {
    public open fun clone(): MaybeEscaped = MaybeEscaped()

    public companion object
}

/**
 * An iterator over a possibly escaped character.
 */
public open class EscapeIterInner<Escaping> internal constructor(
    // Invariant:
    //
    // If `alive.end <= Self.LITERAL_ESCAPE_START`, `data` must contain
    // printable ASCII characters in the `alive` range of its `escapeSeq` variant.
    //
    // If `alive.end> Self.LITERAL_ESCAPE_START`, `data` must contain a
    // `char` in its `literal` variant, and the `alive` range must have a
    // length of at most `1`.
    public var data: MaybeEscapedCharacter,
    aliveCtorArg: Range<UByte>,
    public var escaping: Unit,
) {
    public var alive: Range<UByte> = aliveCtorArg
        internal set

    public val n: Usize = Usize.ZERO

    public open fun clone(): EscapeIterInner<Escaping> = EscapeIterInner(data, alive, escaping)

    public companion object {
        public operator fun <Escaping> invoke(
            data: MaybeEscapedCharacter,
            alive: Range<UByte>,
            escaping: Unit,
        ): EscapeIterInner<Escaping> =
            EscapeIterInner<Escaping>(
                data = data,
                aliveCtorArg = alive,
                escaping = escaping,
            )
    }
}

public val EscapeIterInner.Companion.LITERAL_ESCAPE_START: UByte get() = 128u.toUByte()

/**
 * # Safety
 *
 * `data.escapeSeq` must contain an escape sequence in the range given by `alive`.
 */
public fun <Escaping> EscapeIterInner.Companion.new(data: MaybeEscapedCharacter, alive: Range<UByte>, n: Usize = Usize.ZERO): EscapeIterInner<Escaping> {
    // Longer escape sequences are not useful given `alive.end` is at most
    // `Self.LITERAL_ESCAPE_START`.
    check(n < EscapeIterInner.LITERAL_ESCAPE_START.toUsize())
    if (false) {
        check(alive.end <= (n.toUInt() + 1u).toUByte())
    }
    return EscapeIterInner<Escaping>(data = data, alive = alive, escaping = Unit)
}

public fun <Escaping> EscapeIterInner.Companion.backslash(c: AsciiChar, n: Usize = Usize.ZERO): EscapeIterInner<Escaping> {
    val (escapeSeq, alive) =
        io.github.kotlinmania.rustlang.core.escape
            .backslash(c, n)
    // SAFETY: `escapeSeq` contains an escape sequence in the range given by `alive`.
    return EscapeIterInner.new(MaybeEscapedCharacter(escapeSeq = escapeSeq), alive, n)
}

public fun <Escaping> EscapeIterInner.Companion.ascii(c: UByte, n: Usize = Usize.ZERO): EscapeIterInner<Escaping> {
    val (escapeSeq, alive) = escapeAscii(c, n)
    // SAFETY: `escapeSeq` contains an escape sequence in the range given by `alive`.
    return EscapeIterInner.new(MaybeEscapedCharacter(escapeSeq = escapeSeq), alive, n)
}

public fun <Escaping> EscapeIterInner.Companion.unicode(c: Char, n: Usize = Usize.ZERO): EscapeIterInner<Escaping> {
    val (escapeSeq, alive) = escapeUnicode(c, n)
    // SAFETY: `escapeSeq` contains an escape sequence in the range given by `alive`.
    return EscapeIterInner.new(MaybeEscapedCharacter(escapeSeq = escapeSeq), alive, n)
}

public fun <Escaping> EscapeIterInner.Companion.empty(n: Usize = Usize.ZERO): EscapeIterInner<Escaping> {
    // SAFETY: `0 .. 0` ensures an empty escape sequence.
    return EscapeIterInner.new(MaybeEscapedCharacter(escapeSeq = List<AsciiChar>(n.toIndex()) { AsciiChar.Null }), Range(start = 0u.toUByte(), end = 0u.toUByte()), n)
}

public fun <Escaping> EscapeIterInner<Escaping>.len(n: Usize = Usize.ZERO): Usize = Usize.from((this.alive.end - this.alive.start).toUByte())

public fun <Escaping> EscapeIterInner<Escaping>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = this.alive.advanceBy(n)

public fun <Escaping> EscapeIterInner<Escaping>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> = this.alive.advanceBackBy(n)

/**
 * Returns a `char` if `self.data` contains one in its `literal` variant.
 */
public fun <Escaping> EscapeIterInner<Escaping>.toChar(n: Usize = Usize.ZERO): Char? {
    if (this.alive.end > EscapeIterInner.LITERAL_ESCAPE_START) {
        // SAFETY: We just checked that `self.data` contains a `char` in
        // its `literal` variant.
        return this.data.literal
    }
    return null
}

/**
 * Returns the printable ASCII characters in the `escapeSeq` variant of `self.data`
 * as a string.
 *
 * # Safety
 *
 * - `self.data` must contain printable ASCII characters in its `escapeSeq` variant.
 * - `self.alive` must be a valid range for `self.data.escapeSeq`.
 */
public fun <Escaping> EscapeIterInner<Escaping>.toStrUnchecked(n: Usize = Usize.ZERO): String {
    if (false) {
        check(this.alive.end <= EscapeIterInner.LITERAL_ESCAPE_START)
    }
    // SAFETY: The caller guarantees `self.data` contains printable ASCII
    // characters in its `escapeSeq` variant, and `self.alive` is
    // a valid range for `self.data.escapeSeq`.
    return this.data.escapeSeq!!
        .getUnchecked(this.alive.start.toUsize() until this.alive.end.toUsize())
        .asStr()
}

public fun EscapeIterInner<AlwaysEscaped>.next(n: Usize = Usize.ZERO): UByte? {
    val i = (this.alive.next() ?: return null)
    // SAFETY: The `AlwaysEscaped` marker guarantees that `self.data`
    // contains printable ASCII characters in its `escapeSeq`
    // variant, and `i` is guaranteed to be a valid index for
    // `self.data.escapeSeq`.
    return this.data.escapeSeq!!
        .getUnchecked(i.toUsize())
        .toU8()
}

public fun EscapeIterInner<AlwaysEscaped>.nextBack(n: Usize = Usize.ZERO): UByte? {
    val i = (this.alive.nextBack() ?: return null)
    // SAFETY: The `AlwaysEscaped` marker guarantees that `self.data`
    // contains printable ASCII characters in its `escapeSeq`
    // variant, and `i` is guaranteed to be a valid index for
    // `self.data.escapeSeq`.
    return this.data.escapeSeq!!
        .getUnchecked(i.toUsize())
        .toU8()
}

// This is the only way to create any `EscapeIterInner` containing a `char` in
// the `literal` variant of its `self.data`, meaning the `AlwaysEscaped` marker
// guarantees that `self.data` contains printable ASCII characters in its
// `escapeSeq` variant.
public fun EscapeIterInner.Companion.printable(c: Char, n: Usize = Usize.ZERO): EscapeIterInner<MaybeEscaped> = EscapeIterInner<MaybeEscaped>(data = MaybeEscapedCharacter(literal = c), alive = Range(start = EscapeIterInner.LITERAL_ESCAPE_START, end = (EscapeIterInner.LITERAL_ESCAPE_START + 1u.toUByte()).toUByte()), escaping = Unit)

public fun EscapeIterInner<AlwaysEscaped>.fmt(f: StringBuilder, n: Usize = Usize.ZERO): Result<Unit, Error> {
    // SAFETY: The `AlwaysEscaped` marker guarantees that `self.data`
    // contains printable ASCII chars, and `self.alive` is
    // guaranteed to be a valid range for `self.data`.
    return run {
        f.append(this.toStrUnchecked(n))
        Result.Ok<Unit, Error>(Unit)
    }
}
