// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.fmt

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.result.Result

public fun write(output: Any, args: Arguments): Result<Unit, Error> {
    if (output is Appendable) {
        output.append(args.toString())
    }
    return Result.Ok<Unit, Error>(Unit)
}

public fun format(args: Arguments): String = args.toString()

public fun StringBuilder.width(): Usize? = null

public fun StringBuilder.precision(): Usize? = null

public fun Appendable.writeFmt(args: Arguments): Result<Unit, Error> = write(this, args)

public fun StringBuilder.writeFmt(args: Arguments): Result<Unit, Error> = write(this, args)

public fun StringBuilder.writeFmt(s: String): Result<Unit, Error> {
    append(s)
    return Result.Ok<Unit, Error>(Unit)
}

public fun Any?.fmt(f: StringBuilder): Result<Unit, Error> {
    f.append(toString())
    return Result.Ok<Unit, Error>(Unit)
}

public fun String.Companion.fmt(s: String, f: StringBuilder): Result<Unit, Error> {
    f.append(s)
    return Result.Ok<Unit, Error>(Unit)
}
