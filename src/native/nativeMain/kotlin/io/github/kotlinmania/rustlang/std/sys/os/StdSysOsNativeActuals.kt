// rust-kotlin: manual
@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinmania.rustlang.std.sys.os

import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.result.Result
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.LongVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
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

internal actual fun stdOsGetEnv(name: String): String? {
    val ptr =
        io.github.kotlinmania.rustlang.std.sys.os.cinterop
            .kmStdOsGetEnv(name) ?: return null
    return try {
        ptr.toKString()
    } finally {
        io.github.kotlinmania.rustlang.std.sys.os.cinterop
            .kmStdOsFreeBuf(ptr)
    }
}

internal actual fun stdOsReadFile(path: String): Result<List<UByte>, Error> =
    memScoped {
        val lenVar = alloc<LongVar>()
        val errVar = alloc<IntVar>()
        val ptr =
            io.github.kotlinmania.rustlang.std.sys.os.cinterop
                .kmStdOsReadFile(path, lenVar.ptr, errVar.ptr)
        if (ptr == null) {
            return@memScoped Result.Err(Error.fromRawOsError(errVar.value))
        }
        try {
            val len = lenVar.value.toInt()
            val list = List(len) { idx -> ptr[idx] }
            Result.Ok(list)
        } finally {
            io.github.kotlinmania.rustlang.std.sys.os.cinterop
                .kmStdOsFreeBuf(ptr)
        }
    }
