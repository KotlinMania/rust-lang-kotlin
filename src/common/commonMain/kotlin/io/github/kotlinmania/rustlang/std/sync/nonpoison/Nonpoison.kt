// port-lint: source sync/nonpoison.rs
package io.github.kotlinmania.rustlang.std.sync.nonpoison

import io.github.kotlinmania.rustlang.core.result.Result

// Non-poisoning synchronous locks.
//
// The difference from the locks in the [poison] module is that the locks in this module will not
// become poisoned when a thread panics while holding a guard.

/**
 * A type alias for the result of a nonblocking locking method.
 */
public typealias TryLockResult<Guard> = Result<Guard, WouldBlock>

/**
 * A lock could not be acquired at this time because the operation would otherwise block.
 */
public open class WouldBlock {
    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append("WouldBlock")
            Result.Ok(Unit)
        }

    public open fun fmtDisplay(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append("try_lock failed because the operation would block")
            Result.Ok(Unit)
        }

    override fun equals(other: Any?): Boolean = other is WouldBlock

    override fun hashCode(): Int = 0

    override fun toString(): String = "WouldBlock"

    public companion object
}
