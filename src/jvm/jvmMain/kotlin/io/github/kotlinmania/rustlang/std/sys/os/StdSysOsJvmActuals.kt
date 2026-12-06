// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.sys.os

import io.github.kotlinmania.rustlang.core.intrinsics.KmCoreJniBridge
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.result.Result

internal object StdSysOsJniBridge {
    init {
        KmCoreJniBridge.hashCode()
    }

    @JvmStatic
    external fun kmStdOsFutexWait(
        addr: Long,
        expected: Int,
        timeoutNs: Long,
    ): Int

    @JvmStatic
    external fun kmStdOsFutexWakeOne(addr: Long): Int

    @JvmStatic
    external fun kmStdOsFutexWakeAll(addr: Long): Int

    @JvmStatic
    external fun kmStdOsMonotonicNow(
        outSecAddr: Long,
        outNsecAddr: Long,
    )

    @JvmStatic
    external fun kmStdOsRealtimeNow(
        outSecAddr: Long,
        outNsecAddr: Long,
    )

    @JvmStatic
    external fun kmStdOsCurrentThreadId(): Long

    @JvmStatic
    external fun kmStdOsSleepNanos(
        secs: Long,
        nanos: Int,
    )

    @JvmStatic
    external fun kmStdOsGetEnv(name: String): String?

    @JvmStatic
    external fun kmStdOsReadFile(
        path: String,
        outErrno: IntArray,
    ): ByteArray?
}

internal actual fun stdOsFutexWait(
    addr: Long,
    expected: UInt,
    timeoutNs: Long,
): Int = StdSysOsJniBridge.kmStdOsFutexWait(addr, expected.toInt(), timeoutNs)

internal actual fun stdOsFutexWakeOne(addr: Long): Int = StdSysOsJniBridge.kmStdOsFutexWakeOne(addr)

internal actual fun stdOsFutexWakeAll(addr: Long): Int = StdSysOsJniBridge.kmStdOsFutexWakeAll(addr)

internal actual fun stdOsMonotonicNow(): OsTimestamp {
    val buf = kmAlloc(16L, 8L)
    return try {
        StdSysOsJniBridge.kmStdOsMonotonicNow(buf, buf + 8L)
        OsTimestamp(kmLoadU64(buf).toLong(), kmLoadU32(buf + 8L).toInt())
    } finally {
        kmDealloc(buf, 16L, 8L)
    }
}

internal actual fun stdOsRealtimeNow(): OsTimestamp {
    val buf = kmAlloc(16L, 8L)
    return try {
        StdSysOsJniBridge.kmStdOsRealtimeNow(buf, buf + 8L)
        OsTimestamp(kmLoadU64(buf).toLong(), kmLoadU32(buf + 8L).toInt())
    } finally {
        kmDealloc(buf, 16L, 8L)
    }
}

internal actual fun stdOsCurrentThreadId(): Long = StdSysOsJniBridge.kmStdOsCurrentThreadId()

internal actual fun stdOsSleepNanos(
    secs: Long,
    nanos: Int,
) {
    StdSysOsJniBridge.kmStdOsSleepNanos(secs, nanos)
}

internal actual fun stdOsGetEnv(name: String): String? = StdSysOsJniBridge.kmStdOsGetEnv(name)

internal actual fun stdOsReadFile(path: String): Result<List<UByte>, Error> {
    val outErrno = IntArray(1)
    val bytes =
        StdSysOsJniBridge.kmStdOsReadFile(path, outErrno)
            ?: return Result.Err(Error.fromRawOsError(outErrno[0]))
    val list = List(bytes.size) { idx -> bytes[idx].toUByte() }
    return Result.Ok(list)
}
