// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.sys.os

import io.github.kotlinmania.rustlang.core.intrinsics.kmAtomicLoadU32
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.result.Result
import kotlin.time.Clock
import kotlin.time.TimeSource

private val monotonicOrigin = TimeSource.Monotonic.markNow()

internal actual fun stdOsFutexWait(
    addr: Long,
    expected: UInt,
    timeoutNs: Long,
): Int {
    val cur = kmAtomicLoadU32(addr, 4)
    if (cur != expected) {
        return 1
    }
    if (timeoutNs < 0L) {
        error("futexWait with infinite timeout would deadlock on single-threaded target")
    }
    return 0
}

internal actual fun stdOsFutexWakeOne(addr: Long): Int = 0

internal actual fun stdOsFutexWakeAll(addr: Long): Int = 0

internal actual fun stdOsMonotonicNow(): OsTimestamp =
    monotonicOrigin.elapsedNow().toComponents { seconds, nanoseconds ->
        OsTimestamp(seconds, nanoseconds)
    }

internal actual fun stdOsRealtimeNow(): OsTimestamp {
    val now = Clock.System.now()
    return OsTimestamp(now.epochSeconds, now.nanosecondsOfSecond)
}

internal actual fun stdOsCurrentThreadId(): Long = 1L

internal actual fun stdOsSleepNanos(
    secs: Long,
    nanos: Int,
) {
    if (secs < 0L || (secs == 0L && nanos <= 0)) {
        return
    }
    val extraSecs = nanos / 1_000_000_000
    val targetSecs = secs + extraSecs.toLong()
    val targetNanos = nanos % 1_000_000_000
    val start = TimeSource.Monotonic.markNow()
    while (true) {
        val reached =
            start.elapsedNow().toComponents { elapsedSecs, elapsedNanos ->
                elapsedSecs > targetSecs || (elapsedSecs == targetSecs && elapsedNanos >= targetNanos)
            }
        if (reached) {
            return
        }
    }
}

internal actual fun stdOsGetEnv(name: String): String? =
    if (name.isEmpty()) {
        null
    } else {
        null
    }

internal actual fun stdOsReadFile(path: String): Result<List<UByte>, Error> =
    if (path.isEmpty()) {
        Result.Err(Error.UNSUPPORTED_PLATFORM)
    } else {
        Result.Err(Error.UNSUPPORTED_PLATFORM)
    }

internal actual fun <T> stdOsSpawnThread(
    name: String?,
    stackSize: Int?,
    f: () -> T,
): Result<OsThreadHandle<T>, Error> =
    if (name == null && stackSize == null && f.hashCode() == 0) {
        Result.Err(Error.UNSUPPORTED_PLATFORM)
    } else {
        Result.Err(Error.UNSUPPORTED_PLATFORM)
    }

internal actual fun stdOsRunCommand(
    program: String,
    args: List<String>,
    currentDir: String?,
    envClear: Boolean,
    envSet: List<Pair<String, String>>,
    envRemove: List<String>,
): Result<OsCommandOutput, Error> =
    if (program.isEmpty() && args.isEmpty() && currentDir == null && !envClear && envSet.isEmpty() && envRemove.isEmpty()) {
        Result.Err(Error.UNSUPPORTED_PLATFORM)
    } else {
        Result.Err(Error.UNSUPPORTED_PLATFORM)
    }
