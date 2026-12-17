// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.char

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.ptr.MutRef
import io.github.kotlinmania.rustlang.core.ptr.SliceMut
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * 32-bit Rust Unicode scalar value (`char`), valid in `0x0..=0xD7FF` or `0xE000..=0x10FFFF`.
 */
public data class RustChar(
    public val value: UInt,
) : Comparable<RustChar> {
    init {
        require(isValidCodePoint(value)) {
            "invalid Unicode scalar value: 0x${value.toString(16)}"
        }
    }

    public fun toInt(): Int = value.toInt()

    public fun toUInt(): UInt = value

    public fun toChar(): Char {
        require(value <= 0xFFFFu) {
            "Unicode scalar 0x${value.toString(16)} exceeds BMP UTF-16 Char"
        }
        return value.toInt().toChar()
    }

    public fun toBmpCharOrNull(): Char? =
        if (value <= 0xFFFFu) value.toInt().toChar() else null

    public fun toBmpCharOrThrow(): Char = toChar()

    public fun lenUtf8(): Usize =
        when {
            value < 0x80u -> 1u.toUsize()
            value < 0x800u -> 2u.toUsize()
            value < 0x10000u -> 3u.toUsize()
            else -> 4u.toUsize()
        }

    public fun lenUtf16(): Usize =
        if (value <= 0xFFFFu) 1u.toUsize() else 2u.toUsize()

    public fun encodeUtf8(dst: SliceMut<UByte>): SliceMut<UByte> {
        val code = value.toInt()
        val base = dst.rawAddress
        return when (lenUtf8().toInt()) {
            1 -> {
                require(dst.len >= 1u.toUsize()) { "encodeUtf8 needs at least 1 byte, got ${dst.len}" }
                kmStoreU8(base, code.toUByte())
                dst.subsliceMut(Usize.ZERO, 1u.toUsize())
            }
            2 -> {
                require(dst.len >= 2u.toUsize()) { "encodeUtf8 needs at least 2 bytes, got ${dst.len}" }
                kmStoreU8(base, (0xC0 or (code shr 6)).toUByte())
                kmStoreU8(base + 1L, (0x80 or (code and 0x3F)).toUByte())
                dst.subsliceMut(Usize.ZERO, 2u.toUsize())
            }
            3 -> {
                require(dst.len >= 3u.toUsize()) { "encodeUtf8 needs at least 3 bytes, got ${dst.len}" }
                kmStoreU8(base, (0xE0 or (code shr 12)).toUByte())
                kmStoreU8(base + 1L, (0x80 or ((code shr 6) and 0x3F)).toUByte())
                kmStoreU8(base + 2L, (0x80 or (code and 0x3F)).toUByte())
                dst.subsliceMut(Usize.ZERO, 3u.toUsize())
            }
            else -> {
                require(dst.len >= 4u.toUsize()) { "encodeUtf8 needs at least 4 bytes, got ${dst.len}" }
                kmStoreU8(base, (0xF0 or (code shr 18)).toUByte())
                kmStoreU8(base + 1L, (0x80 or ((code shr 12) and 0x3F)).toUByte())
                kmStoreU8(base + 2L, (0x80 or ((code shr 6) and 0x3F)).toUByte())
                kmStoreU8(base + 3L, (0x80 or (code and 0x3F)).toUByte())
                dst.subsliceMut(Usize.ZERO, 4u.toUsize())
            }
        }
    }

    public fun encodeUtf16(dst: SliceMut<UShort>): SliceMut<UShort> {
        if (value <= 0xFFFFu) {
            require(dst.len >= 1u.toUsize()) { "encodeUtf16 needs at least 1 code unit, got ${dst.len}" }
            dst[Usize.ZERO] = value.toUShort()
            return dst.subsliceMut(Usize.ZERO, 1u.toUsize())
        }
        require(dst.len >= 2u.toUsize()) { "encodeUtf16 needs at least 2 code units, got ${dst.len}" }
        val adjusted = value - 0x10000u
        dst[Usize.ZERO] = ((adjusted shr 10) or 0xD800u).toUShort()
        dst[Usize.ONE] = ((adjusted and 0x3FFu) or 0xDC00u).toUShort()
        return dst.subsliceMut(Usize.ZERO, 2u.toUsize())
    }

    public fun encodeUtf8(dst: MutableList<UByte>): List<UByte> {
        val code = value.toInt()
        when (lenUtf8().toInt()) {
            1 -> {
                require(dst.isNotEmpty())
                dst[0] = code.toUByte()
                return dst.subList(0, 1)
            }
            2 -> {
                require(dst.size >= 2)
                dst[0] = (0xC0 or (code shr 6)).toUByte()
                dst[1] = (0x80 or (code and 0x3F)).toUByte()
                return dst.subList(0, 2)
            }
            3 -> {
                require(dst.size >= 3)
                dst[0] = (0xE0 or (code shr 12)).toUByte()
                dst[1] = (0x80 or ((code shr 6) and 0x3F)).toUByte()
                dst[2] = (0x80 or (code and 0x3F)).toUByte()
                return dst.subList(0, 3)
            }
            else -> {
                require(dst.size >= 4)
                dst[0] = (0xF0 or (code shr 18)).toUByte()
                dst[1] = (0x80 or ((code shr 12) and 0x3F)).toUByte()
                dst[2] = (0x80 or ((code shr 6) and 0x3F)).toUByte()
                dst[3] = (0x80 or (code and 0x3F)).toUByte()
                return dst.subList(0, 4)
            }
        }
    }

    public fun isAscii(): Boolean = value <= 0x7Fu

    public fun escapeUnicode(): String = "\\u{${value.toString(16)}}"

    public fun writeNative(addr: Long) {
        kmStoreU32(addr, value)
    }

    public override fun compareTo(other: RustChar): Int = value.compareTo(other.value)

    public companion object {
        public const val SIZE_BYTES: Long = 4L
        public const val ALIGN_BYTES: Long = 4L
        public const val OPTION_NICHE_NONE: UInt = 0xFFFFFFFFu

        public val MAX: RustChar = RustChar(0x10FFFFu)
        public val REPLACEMENT_CHARACTER: RustChar = RustChar(0xFFFDu)

        public fun isValidCodePoint(code: UInt): Boolean =
            code <= 0xD7FFu || (code in 0xE000u..0x10FFFFu)

        public fun fromU32(i: UInt): RustChar? =
            if (isValidCodePoint(i)) RustChar(i) else null

        public fun fromU32Unchecked(i: UInt): RustChar = RustChar(i)

        public fun readNative(addr: Long): RustChar = RustChar(kmLoadU32(addr))

        public fun fromDigit(num: UInt, radix: UInt): RustChar? {
            if (radix !in 2u..36u || num >= radix) return null
            val cp =
                if (num < 10u) {
                    '0'.code.toUInt() + num
                } else {
                    'a'.code.toUInt() + (num - 10u)
                }
            return RustChar(cp)
        }
    }
}

/**
 * Real 4-byte aligned Rust `char` cell in native/linear memory (`size=4, align=4`, LE `u32`).
 * Strictly validates all 1,112,064 Unicode scalars and rejects all 2,048 surrogates and `> 0x10FFFF`.
 */
public open class RustCharCell(
    rawAddress: Long,
) : MutRef<RustChar>(rawAddress, PrimitiveLayouts.RUST_CHAR) {
    public fun readU32(): UInt = read().value

    public fun writeU32(codePoint: UInt) {
        write(RustChar(codePoint))
    }

    public fun readBmpCharOrNull(): Char? = read().toBmpCharOrNull()

    public fun readBmpCharOrThrow(): Char = read().toBmpCharOrThrow()
}

/**
 * Real 4-byte aligned Rust `Option<char>` cell in native/linear memory using the `0x110000u` niche.
 */
public open class OptionRustCharCell(
    rawAddress: Long,
) : MutRef<RustChar?>(rawAddress, PrimitiveLayouts.OPTION_RUST_CHAR) {
    public fun isNone(): Boolean = kmLoadU32(rawAddress) == RustChar.OPTION_NICHE_NONE

    public fun isSome(): Boolean = read() != null
}
