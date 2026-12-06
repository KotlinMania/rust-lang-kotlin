// port-lint: source fs.rs
package io.github.kotlinmania.rustlang.std.fs

import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.core.str.fromUtf8
import io.github.kotlinmania.rustlang.std.path.Path
import io.github.kotlinmania.rustlang.std.sys.os.stdOsReadFile
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

/**
 * Reads the entire contents of a file into a bytes vector.
 */
public fun read(path: Path): Result<MutableList<UByte>> = read(path.toStringLossy())

/**
 * Reads the entire contents of a file into a bytes vector.
 */
public fun read(path: String): Result<MutableList<UByte>> =
    when (val res = stdOsReadFile(path)) {
        is RustResult.Ok<*, *> -> RustResult.Ok(res.okValue().toMutableList())
        is RustResult.Err<*, *> -> RustResult.Err(res.errValue())
    }

/**
 * Reads the entire contents of a file into a string.
 */
public fun readToString(path: Path): Result<String> = readToString(path.toStringLossy())

/**
 * Reads the entire contents of a file into a string.
 */
public fun readToString(path: String): Result<String> =
    when (val res = stdOsReadFile(path)) {
        is RustResult.Ok<*, *> -> {
            when (val utf8 = fromUtf8(res.okValue())) {
                is RustResult.Ok<*, *> -> RustResult.Ok(utf8.okValue())
                is RustResult.Err<*, *> -> RustResult.Err(Error.INVALID_UTF8)
            }
        }
        is RustResult.Err<*, *> -> RustResult.Err(res.errValue())
    }
