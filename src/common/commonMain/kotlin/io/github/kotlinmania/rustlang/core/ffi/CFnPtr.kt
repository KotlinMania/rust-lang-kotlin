// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.ffi

/**
 * Opaque handle to a bound C function symbol (`&symbol`).
 *
 * Non-generic so it exports cleanly through Kotlin/Native Swift Export on `public expect fun`
 * declarations (`qsort`, `atexit`, `pthread_create`, `signal`, etc.). Because it is a concrete
 * class (not a `fun interface`), passing a plain Kotlin lambda where C requires a native function
 * address is rejected at compile time.
 *
 * [rawAddress] is a computed property matching `ConstPtr.rawAddress` and `MutPtr.rawAddress`,
 * keeping symbol-address resolution lazy until the address is actually read.
 */
public open class CFnPtr(
    private val addressProvider: () -> Long,
) {
    public val rawAddress: Long
        get() = addressProvider()

    override fun equals(other: Any?): Boolean =
        other is CFnPtr && rawAddress == other.rawAddress

    override fun hashCode(): Int = rawAddress.hashCode()

    override fun toString(): String = "CFnPtr(0x" + rawAddress.toULong().toString(16) + ")"

    public companion object {
        public fun fromRawAddress(rawAddress: Long): CFnPtr = CFnPtr { rawAddress }
    }
}
