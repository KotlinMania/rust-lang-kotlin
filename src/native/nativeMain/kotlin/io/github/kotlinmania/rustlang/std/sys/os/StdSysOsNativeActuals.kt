// rust-kotlin: manual
@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinmania.rustlang.std.sys.os

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.LongVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value

internal actual fun stdOsFutexWait(
    addr: Long,
    expected: UInt,
    timeoutNs: Long,
): Int =
    io.github.kotlinmania.rustlang.std.sys.os.cinterop
        .kmStdOsFutexWait(addr, expected, timeoutNs)

internal actual fun stdOsFutexWakeOne(addr: Long): Int =
    io.github.kotlinmania.rustlang.std.sys.os.cinterop
        .kmStdOsFutexWakeOne(addr)

internal actual fun stdOsFutexWakeAll(addr: Long): Int =
    io.github.kotlinmania.rustlang.std.sys.os.cinterop
        .kmStdOsFutexWakeAll(addr)

internal actual fun stdOsMonotonicNow(): OsTimestamp =
    memScoped {
        val sec = alloc<LongVar>()
        val nsec = alloc<IntVar>()
        io.github.kotlinmania.rustlang.std.sys.os.cinterop
            .kmStdOsMonotonicNow(sec.ptr, nsec.ptr)
        OsTimestamp(sec.value, nsec.value)
    }

internal actual fun stdOsRealtimeNow(): OsTimestamp =
    memScoped {
        val sec = alloc<LongVar>()
        val nsec = alloc<IntVar>()
        io.github.kotlinmania.rustlang.std.sys.os.cinterop
            .kmStdOsRealtimeNow(sec.ptr, nsec.ptr)
        OsTimestamp(sec.value, nsec.value)
    }

internal actual fun stdOsCurrentThreadId(): Long =
    io.github.kotlinmania.rustlang.std.sys.os.cinterop
        .kmStdOsCurrentThreadId()

internal actual fun stdOsSleepNanos(
    secs: Long,
    nanos: Int,
) {
    io.github.kotlinmania.rustlang.std.sys.os.cinterop
        .kmStdOsSleepNanos(secs, nanos)
}
