// port-lint: source env.rs
package io.github.kotlinmania.rustlang.std.env

import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.std.ffi.OsStr
import io.github.kotlinmania.rustlang.std.ffi.OsString
import io.github.kotlinmania.rustlang.std.sys.os.stdOsGetEnv

/**
 * The error type for operations interacting with environment variables.
 */
public sealed class VarError {
    /**
     * The specified environment variable was not present in the current process's environment.
     */
    public data object NotPresent : VarError()

    /**
     * The specified environment variable was found, but it did not contain valid Unicode data.
     */
    public data class NotUnicode(
        public val value: OsString,
    ) : VarError()
}

/**
 * Fetches the environment variable [key] from the current process, returning
 * `null` if the variable isn't set.
 */
public fun varOs(key: String): OsString? = stdOsGetEnv(key)?.let { OsString.from(it) }

/**
 * Fetches the environment variable [key] from the current process, returning
 * `null` if the variable isn't set.
 */
public fun varOs(key: OsStr): OsString? = key.toStr()?.let { varOs(it) }

/**
 * Fetches the environment variable [key] from the current process.
 */
public fun varStr(key: String): Result<String, VarError> {
    val raw = stdOsGetEnv(key) ?: return Result.Err(VarError.NotPresent)
    return Result.Ok(raw)
}
