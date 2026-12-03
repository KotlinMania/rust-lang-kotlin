// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.fmt.builders

import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.result.Result

public class FromFn(
    public val f: (StringBuilder) -> Result<Unit, Error>,
) {
    override fun toString(): String = StringBuilder().also { f(it) }.toString()
}

public fun fromFn(f: (StringBuilder) -> Result<Unit, Error>): FromFn = FromFn(f)
