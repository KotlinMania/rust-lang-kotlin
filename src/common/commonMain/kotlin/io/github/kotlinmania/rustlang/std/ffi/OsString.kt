// port-lint: source ffi/os_str.rs
package io.github.kotlinmania.rustlang.std.ffi

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.borrow.Borrow
import io.github.kotlinmania.rustlang.core.convert.AsRef
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.str.fromUtf8
import io.github.kotlinmania.rustlang.core.str.fromUtf8Lossy
import io.github.kotlinmania.rustlang.core.toUsize

/**
 * Borrowed reference to an OS string.
 */
public open class OsStr internal constructor(
    internal open val bytes: List<UByte>,
) : AsRef<OsStr>,
    Borrow<OsStr> {
    /**
     * Returns the underlying byte representation of this [OsStr].
     */
    public open fun asEncodedBytes(): List<UByte> = bytes

    /**
     * Returns the length of this [OsStr] in bytes.
     */
    public open fun len(): Usize = bytes.size.toUsize()

    /**
     * Returns `true` if this [OsStr] has a length of zero.
     */
    public open fun isEmpty(): Boolean = bytes.isEmpty()

    /**
     * Yields a `String` slice if the `OsStr` is valid Unicode.
     */
    public open fun toStr(): String? = fromUtf8(bytes).ok()

    /**
     * Converts an `OsStr` to a `String`, replacing invalid UTF-8 sequences.
     */
    public open fun toStringLossy(): String = fromUtf8Lossy(bytes)

    /**
     * Converts an `OsStr` into an owned [OsString].
     */
    public open fun toOsString(): OsString = OsString.fromVec(bytes)

    /**
     * Returns `true` if this [OsStr] contains only ASCII characters.
     */
    public open fun isAscii(): Boolean = bytes.all { it <= 0x7Fu.toUByte() }

    override fun asRef(): OsStr = this

    override fun borrow(): OsStr = this

    override fun equals(other: Any?): Boolean = other is OsStr && this.bytes == other.bytes

    override fun hashCode(): Int = bytes.hashCode()

    override fun toString(): String = toStringLossy()

    public companion object {
        /**
         * Creates an [OsStr] from a UTF-8 Kotlin [String].
         */
        public fun new(s: String): OsStr = OsStr(s.encodeToByteArray().map { it.toUByte() })

        /**
         * Creates an [OsStr] directly from encoded bytes.
         */
        public fun fromEncodedBytesUnchecked(bytes: List<UByte>): OsStr = OsStr(bytes.toList())
    }
}

/**
 * Owned, mutable platform-native string.
 */
public open class OsString private constructor(
    private val backing: MutableList<UByte>,
) : OsStr(backing) {
    override val bytes: List<UByte>
        get() = backing

    /**
     * Returns a borrowed [OsStr] view of this [OsString].
     */
    public open fun asOsStr(): OsStr = this

    /**
     * Appends a string slice to the end of this [OsString].
     */
    public open fun push(s: OsStr) {
        backing.addAll(s.asEncodedBytes())
    }

    /**
     * Appends a UTF-8 Kotlin [String] to the end of this [OsString].
     */
    public open fun push(s: String) {
        for (b in s.encodeToByteArray()) {
            backing.add(b.toUByte())
        }
    }

    /**
     * Truncates the [OsString] to zero length.
     */
    public open fun clear() {
        backing.clear()
    }

    /**
     * Converts an [OsString] into a [String] if valid UTF-8, otherwise returning `Err(this)`.
     */
    public open fun intoString(): Result<String, OsString> {
        val utf8 = fromUtf8(backing)
        return when (utf8) {
            is Result.Ok<*, *> -> Result.Ok(utf8.okValue())
            is Result.Err<*, *> -> Result.Err(this)
        }
    }

    /**
     * Consumes the [OsString], returning the underlying byte vector.
     */
    public open fun intoVec(): Vec<UByte, Global> = Vec.fromList(backing, PrimitiveLayouts.U8)

    public companion object {
        /**
         * Constructs a new empty [OsString].
         */
        public fun new(): OsString = OsString(mutableListOf())

        /**
         * Constructs an [OsString] with at least the specified capacity.
         */
        public fun withCapacity(capacity: Usize): OsString = OsString(ArrayList(capacity.toCount()))

        /**
         * Converts a Kotlin [String] into an [OsString].
         */
        public fun from(s: String): OsString =
            OsString(s.encodeToByteArray().mapTo(mutableListOf()) { it.toUByte() })

        /**
         * Clones a borrowed [OsStr] into an owned [OsString].
         */
        public fun from(s: OsStr): OsString = fromVec(s.asEncodedBytes())

        /**
         * Creates an [OsString] from an encoded byte vector.
         */
        public fun fromVec(vec: List<UByte>): OsString = OsString(vec.toMutableList())

        /**
         * Creates an [OsString] from a Rust [Vec] of encoded bytes.
         */
        public fun fromVec(vec: Vec<UByte, Global>): OsString = OsString(vec.asSlice().toMutableList())

        /**
         * Creates an [OsString] directly from encoded bytes.
         */
        public fun fromEncodedBytesUnchecked(bytes: List<UByte>): OsString = OsString(bytes.toMutableList())
    }
}
