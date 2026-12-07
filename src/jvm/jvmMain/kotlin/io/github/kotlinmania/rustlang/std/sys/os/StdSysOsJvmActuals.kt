// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.sys.os

import io.github.kotlinmania.rustlang.core.intrinsics.KmCoreJniBridge
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.result.Result
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference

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

    @JvmStatic
    external fun kmStdOsRunCommand(
        program: String,
        args: Array<String>,
        currentDir: String?,
        envClear: Boolean,
        envSetKeys: Array<String>,
        envSetVals: Array<String>,
        envRemoveKeys: Array<String>,
        outMeta: IntArray,
        outStreams: Array<ByteArray?>,
    ): Boolean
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

internal actual fun <T> stdOsSpawnThread(
    name: String?,
    stackSize: Int?,
    f: () -> T,
): Result<OsThreadHandle<T>, Error> {
    if (stackSize != null && stackSize < 0) {
        return Result.Err(Error.fromRawOsError(22))
    }
    val finished = AtomicBoolean(false)
    val outcome = AtomicReference<Result<T, Any>?>(null)
    val thread =
        kotlin.concurrent.thread(start = true, name = name) {
            try {
                val value = f()
                outcome.store(Result.Ok(value))
            } catch (t: Throwable) {
                outcome.store(Result.Err(t))
            } finally {
                finished.store(true)
            }
        }
    return Result.Ok(
        object : OsThreadHandle<T> {
            override fun join(): Result<T, Any> {
                thread.join()
                return outcome.load() ?: Result.Err(IllegalStateException("thread exited without producing a result"))
            }

            override fun isFinished(): Boolean = finished.load()
        },
    )
}

internal actual fun stdOsRunCommand(
    program: String,
    args: List<String>,
    currentDir: String?,
    envClear: Boolean,
    envSet: List<Pair<String, String>>,
    envRemove: List<String>,
): Result<OsCommandOutput, Error> {
    val outMeta = IntArray(3)
    val outStreams = arrayOfNulls<ByteArray>(2)
    val ok =
        StdSysOsJniBridge.kmStdOsRunCommand(
            program = program,
            args = args.toTypedArray(),
            currentDir = currentDir,
            envClear = envClear,
            envSetKeys = Array(envSet.size) { idx -> envSet[idx].first },
            envSetVals = Array(envSet.size) { idx -> envSet[idx].second },
            envRemoveKeys = envRemove.toTypedArray(),
            outMeta = outMeta,
            outStreams = outStreams,
        )
    if (!ok) {
        return Result.Err(Error.fromRawOsError(outMeta[2]))
    }
    val stdoutBytes = outStreams[0]
    val stderrBytes = outStreams[1]
    val stdoutList = if (stdoutBytes == null || stdoutBytes.isEmpty()) emptyList() else List(stdoutBytes.size) { idx -> stdoutBytes[idx].toUByte() }
    val stderrList = if (stderrBytes == null || stderrBytes.isEmpty()) emptyList() else List(stderrBytes.size) { idx -> stderrBytes[idx].toUByte() }
    return Result.Ok(
        OsCommandOutput(
            exitCode = outMeta[0],
            terminatedBySignal = outMeta[1] != 0,
            stdout = stdoutList,
            stderr = stderrList,
        ),
    )
}
