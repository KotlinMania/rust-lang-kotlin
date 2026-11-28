// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.sys.os

import io.github.kotlinmania.rustlang.core.intrinsics.KmCoreJniBridge
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64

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
