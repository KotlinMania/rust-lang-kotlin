// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.sys.os

internal data class OsTimestamp(
    val secs: Long,
    val nsecs: Int,
)

internal expect fun stdOsFutexWait(
    addr: Long,
    expected: UInt,
    timeoutNs: Long,
): Int

internal expect fun stdOsFutexWakeOne(addr: Long): Int

internal expect fun stdOsFutexWakeAll(addr: Long): Int

internal expect fun stdOsMonotonicNow(): OsTimestamp

internal expect fun stdOsRealtimeNow(): OsTimestamp

internal expect fun stdOsCurrentThreadId(): Long

internal expect fun stdOsSleepNanos(
    secs: Long,
    nanos: Int,
)
