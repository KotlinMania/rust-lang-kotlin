package io.github.kotlinmania.rustlang.core.fmt

/**
 * The error type returned if formatting a message into a stream fails.
 */
public class Error : io.github.kotlinmania.rustlang.core.error.Error {
    public fun clone(): Error = Error()

    override fun equals(other: Any?): Boolean = other is Error

    override fun hashCode(): Int = 0

    override fun toString(): String = "an error occurred when formatting an argument"

    public companion object {
        public fun default(): Error = Error()
    }
}
