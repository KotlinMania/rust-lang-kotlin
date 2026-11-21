// port-lint: source num/imp/overflow_panic.rs
package io.github.kotlinmania.rustlang.core.num.imp.overflowpanic

// Functions for panicking on overflow.
//
// In particular, these are used by the `strict_` methods on integers.

internal fun add(): Nothing {
    return error("attempt to add with overflow")
}

internal fun sub(): Nothing {
    return error("attempt to subtract with overflow")
}

internal fun mul(): Nothing {
    return error("attempt to multiply with overflow")
}

internal fun rem(): Nothing {
    return error("attempt to calculate the remainder with overflow")
}

internal fun neg(): Nothing {
    return error("attempt to negate with overflow")
}

internal fun shr(): Nothing {
    return error("attempt to shift right with overflow")
}

internal fun shl(): Nothing {
    return error("attempt to shift left with overflow")
}

internal fun pow(): Nothing {
    return error("attempt to exponentiate with overflow")
}

internal fun castInteger(): Nothing {
    return error("attempt to cast integer with overflow")
}
