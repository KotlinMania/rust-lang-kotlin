// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.fmt

public class Arguments internal constructor(
    private val staticStr: String?,
    private val render: () -> String,
) {
    public fun asStaticallyKnownStr(): String? = staticStr

    override fun toString(): String = staticStr ?: render()

    public companion object {
        public fun fromStr(s: String): Arguments = Arguments(staticStr = s, render = { s })
    }
}
