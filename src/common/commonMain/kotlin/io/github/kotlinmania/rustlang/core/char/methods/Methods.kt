// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.char.methods

import io.github.kotlinmania.rustlang.core.char.RustChar

private fun isAsciiCodePoint(cp: UInt): Boolean = cp <= 0x7Fu

private fun isAsciiAlphabeticCodePoint(cp: UInt): Boolean =
    (cp in 0x41u..0x5Au) || (cp in 0x61u..0x7Au)

private fun isAsciiUppercaseCodePoint(cp: UInt): Boolean = cp in 0x41u..0x5Au

private fun isAsciiLowercaseCodePoint(cp: UInt): Boolean = cp in 0x61u..0x7Au

private fun isAsciiDigitCodePoint(cp: UInt): Boolean = cp in 0x30u..0x39u

private fun isAsciiAlphanumericCodePoint(cp: UInt): Boolean =
    isAsciiDigitCodePoint(cp) || isAsciiAlphabeticCodePoint(cp)

private fun isAsciiHexdigitCodePoint(cp: UInt): Boolean =
    isAsciiDigitCodePoint(cp) || (cp in 0x41u..0x46u) || (cp in 0x61u..0x66u)

private fun isAsciiOctdigitCodePoint(cp: UInt): Boolean = cp in 0x30u..0x37u

private fun isAsciiPunctuationCodePoint(cp: UInt): Boolean =
    (cp in 0x21u..0x2Fu) || (cp in 0x3Au..0x40u) || (cp in 0x5Bu..0x60u) || (cp in 0x7Bu..0x7Eu)

private fun isAsciiGraphicCodePoint(cp: UInt): Boolean = cp in 0x21u..0x7Eu

private fun isAsciiWhitespaceCodePoint(cp: UInt): Boolean =
    cp == 0x09u || cp == 0x0Au || cp == 0x0Cu || cp == 0x0Du || cp == 0x20u

private fun isAsciiControlCodePoint(cp: UInt): Boolean = cp <= 0x1Fu || cp == 0x7Fu

private fun toAsciiLowercaseCodePoint(cp: UInt): UInt =
    if (cp in 0x41u..0x5Au) cp or 0x20u else cp

private fun toAsciiUppercaseCodePoint(cp: UInt): UInt =
    if (cp in 0x61u..0x7Au) cp and 0x5Fu else cp

private fun toDigitCodePoint(cp: UInt, radix: UInt): UInt? {
    require(radix in 2u..36u) {
        "to_digit: invalid radix -- radix must be in the range 2 to 36 inclusive"
    }
    val digit =
        when {
            cp in 0x30u..0x39u -> cp - 0x30u
            cp in 0x41u..0x5Au -> cp - 0x41u + 10u
            cp in 0x61u..0x7Au -> cp - 0x61u + 10u
            else -> return null
        }
    return if (digit < radix) digit else null
}

/**
 * Checks if the value is within the ASCII range (`U+0000..=U+007F`).
 */
public fun Char.isAscii(): Boolean = isAsciiCodePoint(code.toUInt())

/**
 * Checks if the byte is within the ASCII range (`0x00..=0x7F`).
 */
public fun UByte.isAscii(): Boolean = isAsciiCodePoint(toUInt())

/**
 * Checks if all characters in this string are within the ASCII range.
 */
public fun String.isAscii(): Boolean = all { it.code <= 0x7F }

/**
 * Checks if the value is an ASCII alphabetic character (`A..=Z` or `a..=z`).
 */
public fun RustChar.isAsciiAlphabetic(): Boolean = isAsciiAlphabeticCodePoint(value)

/**
 * Checks if the value is an ASCII alphabetic character (`A..=Z` or `a..=z`).
 */
public fun Char.isAsciiAlphabetic(): Boolean = isAsciiAlphabeticCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII alphabetic character (`b'A'..=b'Z'` or `b'a'..=b'z'`).
 */
public fun UByte.isAsciiAlphabetic(): Boolean = isAsciiAlphabeticCodePoint(toUInt())

/**
 * Checks if the value is an ASCII alphanumeric character (`0..=9`, `A..=Z`, or `a..=z`).
 */
public fun RustChar.isAsciiAlphanumeric(): Boolean = isAsciiAlphanumericCodePoint(value)

/**
 * Checks if the value is an ASCII alphanumeric character (`0..=9`, `A..=Z`, or `a..=z`).
 */
public fun Char.isAsciiAlphanumeric(): Boolean = isAsciiAlphanumericCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII alphanumeric character (`b'0'..=b'9'`, `b'A'..=b'Z'`, or `b'a'..=b'z'`).
 */
public fun UByte.isAsciiAlphanumeric(): Boolean = isAsciiAlphanumericCodePoint(toUInt())

/**
 * Checks if the value is an ASCII decimal digit (`0..=9`).
 */
public fun RustChar.isAsciiDigit(): Boolean = isAsciiDigitCodePoint(value)

/**
 * Checks if the value is an ASCII decimal digit (`0..=9`).
 */
public fun Char.isAsciiDigit(): Boolean = isAsciiDigitCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII decimal digit (`b'0'..=b'9'`).
 */
public fun UByte.isAsciiDigit(): Boolean = isAsciiDigitCodePoint(toUInt())

/**
 * Checks if the value is an ASCII hexadecimal digit (`0..=9`, `A..=F`, or `a..=f`).
 */
public fun RustChar.isAsciiHexdigit(): Boolean = isAsciiHexdigitCodePoint(value)

/**
 * Checks if the value is an ASCII hexadecimal digit (`0..=9`, `A..=F`, or `a..=f`).
 */
public fun Char.isAsciiHexdigit(): Boolean = isAsciiHexdigitCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII hexadecimal digit (`b'0'..=b'9'`, `b'A'..=b'F'`, or `b'a'..=b'f'`).
 */
public fun UByte.isAsciiHexdigit(): Boolean = isAsciiHexdigitCodePoint(toUInt())

/**
 * Checks if the value is an ASCII octal digit (`0..=7`).
 */
public fun RustChar.isAsciiOctdigit(): Boolean = isAsciiOctdigitCodePoint(value)

/**
 * Checks if the value is an ASCII octal digit (`0..=7`).
 */
public fun Char.isAsciiOctdigit(): Boolean = isAsciiOctdigitCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII octal digit (`b'0'..=b'7'`).
 */
public fun UByte.isAsciiOctdigit(): Boolean = isAsciiOctdigitCodePoint(toUInt())

/**
 * Checks if the value is an ASCII lowercase character (`a..=z`).
 */
public fun RustChar.isAsciiLowercase(): Boolean = isAsciiLowercaseCodePoint(value)

/**
 * Checks if the value is an ASCII lowercase character (`a..=z`).
 */
public fun Char.isAsciiLowercase(): Boolean = isAsciiLowercaseCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII lowercase character (`b'a'..=b'z'`).
 */
public fun UByte.isAsciiLowercase(): Boolean = isAsciiLowercaseCodePoint(toUInt())

/**
 * Checks if the value is an ASCII uppercase character (`A..=Z`).
 */
public fun RustChar.isAsciiUppercase(): Boolean = isAsciiUppercaseCodePoint(value)

/**
 * Checks if the value is an ASCII uppercase character (`A..=Z`).
 */
public fun Char.isAsciiUppercase(): Boolean = isAsciiUppercaseCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII uppercase character (`b'A'..=b'Z'`).
 */
public fun UByte.isAsciiUppercase(): Boolean = isAsciiUppercaseCodePoint(toUInt())

/**
 * Checks if the value is an ASCII whitespace character (`\t`, `\n`, `\u000C`, `\r`, or `' '`).
 */
public fun RustChar.isAsciiWhitespace(): Boolean = isAsciiWhitespaceCodePoint(value)

/**
 * Checks if the value is an ASCII whitespace character (`\t`, `\n`, `\u000C`, `\r`, or `' '`).
 */
public fun Char.isAsciiWhitespace(): Boolean = isAsciiWhitespaceCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII whitespace character (`b'\t'`, `b'\n'`, `0x0C`, `b'\r'`, or `b' '`).
 */
public fun UByte.isAsciiWhitespace(): Boolean = isAsciiWhitespaceCodePoint(toUInt())

/**
 * Checks if the value is an ASCII punctuation character (`0x21..=0x2F`, `0x3A..=0x40`, `0x5B..=0x60`, `0x7B..=0x7E`).
 */
public fun RustChar.isAsciiPunctuation(): Boolean = isAsciiPunctuationCodePoint(value)

/**
 * Checks if the value is an ASCII punctuation character (`0x21..=0x2F`, `0x3A..=0x40`, `0x5B..=0x60`, `0x7B..=0x7E`).
 */
public fun Char.isAsciiPunctuation(): Boolean = isAsciiPunctuationCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII punctuation character (`0x21..=0x2F`, `0x3A..=0x40`, `0x5B..=0x60`, `0x7B..=0x7E`).
 */
public fun UByte.isAsciiPunctuation(): Boolean = isAsciiPunctuationCodePoint(toUInt())

/**
 * Checks if the value is an ASCII graphic character (`0x21..=0x7E`).
 */
public fun RustChar.isAsciiGraphic(): Boolean = isAsciiGraphicCodePoint(value)

/**
 * Checks if the value is an ASCII graphic character (`0x21..=0x7E`).
 */
public fun Char.isAsciiGraphic(): Boolean = isAsciiGraphicCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII graphic character (`0x21..=0x7E`).
 */
public fun UByte.isAsciiGraphic(): Boolean = isAsciiGraphicCodePoint(toUInt())

/**
 * Checks if the value is an ASCII control character (`0x00..=0x1F` or `0x7F`).
 */
public fun RustChar.isAsciiControl(): Boolean = isAsciiControlCodePoint(value)

/**
 * Checks if the value is an ASCII control character (`0x00..=0x1F` or `0x7F`).
 */
public fun Char.isAsciiControl(): Boolean = isAsciiControlCodePoint(code.toUInt())

/**
 * Checks if the byte is an ASCII control character (`0x00..=0x1F` or `0x7F`).
 */
public fun UByte.isAsciiControl(): Boolean = isAsciiControlCodePoint(toUInt())

/**
 * Makes a copy of the value in its ASCII lower case equivalent.
 */
public fun RustChar.toAsciiLowercase(): RustChar =
    RustChar.fromU32Unchecked(toAsciiLowercaseCodePoint(value))

/**
 * Makes a copy of the value in its ASCII lower case equivalent.
 */
public fun Char.toAsciiLowercase(): Char =
    toAsciiLowercaseCodePoint(code.toUInt()).toInt().toChar()

/**
 * Makes a copy of the byte in its ASCII lower case equivalent.
 */
public fun UByte.toAsciiLowercase(): UByte =
    toAsciiLowercaseCodePoint(toUInt()).toUByte()

/**
 * Returns a copy of this string where each ASCII uppercase character is mapped to lowercase.
 */
public fun String.toAsciiLowercase(): String {
    if (none { it in 'A'..'Z' }) return this
    val out = CharArray(length) { idx -> this[idx].toAsciiLowercase() }
    return out.concatToString()
}

/**
 * Makes a copy of the value in its ASCII upper case equivalent.
 */
public fun RustChar.toAsciiUppercase(): RustChar =
    RustChar.fromU32Unchecked(toAsciiUppercaseCodePoint(value))

/**
 * Makes a copy of the value in its ASCII upper case equivalent.
 */
public fun Char.toAsciiUppercase(): Char =
    toAsciiUppercaseCodePoint(code.toUInt()).toInt().toChar()

/**
 * Makes a copy of the byte in its ASCII upper case equivalent.
 */
public fun UByte.toAsciiUppercase(): UByte =
    toAsciiUppercaseCodePoint(toUInt()).toUByte()

/**
 * Returns a copy of this string where each ASCII lowercase character is mapped to uppercase.
 */
public fun String.toAsciiUppercase(): String {
    if (none { it in 'a'..'z' }) return this
    val out = CharArray(length) { idx -> this[idx].toAsciiUppercase() }
    return out.concatToString()
}

/**
 * Checks that two values are an ASCII case-insensitive match.
 */
public fun RustChar.eqIgnoreAsciiCase(other: RustChar): Boolean =
    toAsciiLowercaseCodePoint(value) == toAsciiLowercaseCodePoint(other.value)

/**
 * Checks that two characters are an ASCII case-insensitive match.
 */
public fun Char.eqIgnoreAsciiCase(other: Char): Boolean =
    toAsciiLowercaseCodePoint(code.toUInt()) == toAsciiLowercaseCodePoint(other.code.toUInt())

/**
 * Checks that two bytes are an ASCII case-insensitive match.
 */
public fun UByte.eqIgnoreAsciiCase(other: UByte): Boolean =
    toAsciiLowercaseCodePoint(toUInt()) == toAsciiLowercaseCodePoint(other.toUInt())

/**
 * Checks that two strings are an ASCII case-insensitive match.
 */
public fun String.eqIgnoreAsciiCase(other: String): Boolean {
    if (length != other.length) return false
    for (i in indices) {
        if (!this[i].eqIgnoreAsciiCase(other[i])) return false
    }
    return true
}

/**
 * Converts a [RustChar] to a digit in the given radix (`2..=36`).
 */
public fun RustChar.toDigit(radix: UInt): UInt? = toDigitCodePoint(value, radix)

/**
 * Converts a [Char] to a digit in the given radix (`2..=36`).
 */
public fun Char.toDigit(radix: UInt): UInt? = toDigitCodePoint(code.toUInt(), radix)
