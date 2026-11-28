// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.sys.sync.futex

import io.github.kotlinmania.rustlang.core.sync.atomic.AtomicU32
import io.github.kotlinmania.rustlang.core.sync.atomic.asPtr
import io.github.kotlinmania.rustlang.core.time.Duration
import io.github.kotlinmania.rustlang.std.sys.os.stdOsFutexWait
import io.github.kotlinmania.rustlang.std.sys.os.stdOsFutexWakeAll
import io.github.kotlinmania.rustlang.std.sys.os.stdOsFutexWakeOne

public typealias Futex = AtomicU32

public typealias Primitive = UInt

public typealias SmallFutex = AtomicU32

public typealias SmallPrimitive = UInt

private const val MAX_SAFE_WAIT_SECS: ULong = 9_223_372_036uL
private const val NANOS_PER_SEC: Long = 1_000_000_000L

public fun futexWait(
    futex: AtomicU32,
    expected: UInt,
    timeout: Duration?,
): Boolean {
    val timeoutNs =
        if (timeout == null) {
            -1L
        } else {
            val secs = timeout.asSecs()
            if (secs >= MAX_SAFE_WAIT_SECS) {
                Long.MAX_VALUE
            } else {
                secs.toLong() * NANOS_PER_SEC + timeout.subsecNanos().toLong()
            }
        }
    return stdOsFutexWait(futex.asPtr().rawAddress, expected, timeoutNs) != 0
}

public fun futexWake(futex: AtomicU32): Boolean = stdOsFutexWakeOne(futex.asPtr().rawAddress) != 0

public fun futexWakeAll(futex: AtomicU32) {
    stdOsFutexWakeAll(futex.asPtr().rawAddress)
}
