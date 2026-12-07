// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.sys.os

import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.result.Result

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

internal expect fun stdOsGetEnv(name: String): String?

internal data class OsCommandOutput(
    val exitCode: Int,
    val terminatedBySignal: Boolean,
    val stdout: List<UByte>,
    val stderr: List<UByte>,
)

internal interface OsThreadHandle<T> {
    fun join(): Result<T, Any>

    fun isFinished(): Boolean
}

internal expect fun stdOsReadFile(path: String): Result<List<UByte>, Error>

internal expect fun <T> stdOsSpawnThread(
    name: String?,
    stackSize: Int?,
    f: () -> T,
): Result<OsThreadHandle<T>, Error>

internal expect fun stdOsRunCommand(
    program: String,
    args: List<String>,
    currentDir: String?,
    envClear: Boolean,
    envSet: List<Pair<String, String>>,
    envRemove: List<String>,
): Result<OsCommandOutput, Error>
