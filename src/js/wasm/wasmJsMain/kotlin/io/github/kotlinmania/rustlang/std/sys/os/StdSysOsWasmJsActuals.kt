// rust-kotlin: manual
@file:OptIn(ExperimentalWasmJsInterop::class)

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

@JsFun("(name) => (typeof process !== 'undefined' && process.env && Object.prototype.hasOwnProperty.call(process.env, name))")
private external fun wasmHasEnv(name: String): Boolean

@JsFun("(name) => String(process.env[name])")
private external fun wasmGetEnvValue(name: String): String

@JsFun(
    "(p) => { " +
        "if (typeof process === 'undefined' || !process.versions || !process.versions.node) { globalThis.__kmReadErr = -1; return -2; } " +
        "var mod = process.getBuiltinModule ? process.getBuiltinModule('module') : (process.mainModule && process.mainModule.constructor); " +
        "var req = (mod && mod.createRequire) ? mod.createRequire((process.cwd ? process.cwd() : '.') + '/package.json') : (process.mainModule ? process.mainModule.require : null); " +
        "if (!req) { globalThis.__kmReadErr = -1; return -2; } " +
        "var fs = req('fs'); " +
        "try { " +
        "var buf = fs.readFileSync(p); " +
        "globalThis.__kmReadBuf = buf; " +
        "return buf.length; " +
        "} catch (e) { " +
        "globalThis.__kmReadBuf = null; " +
        "globalThis.__kmReadErr = (e && typeof e.errno === 'number') ? Math.abs(e.errno) : 5; " +
        "return -1; " +
        "} " +
        "}",
)
private external fun wasmReadFileOpen(path: String): Int

@JsFun("() => (typeof globalThis.__kmReadErr === 'number') ? globalThis.__kmReadErr : 5")
private external fun wasmReadFileLastErr(): Int

@JsFun("(idx) => globalThis.__kmReadBuf[idx]")
private external fun wasmReadFileByte(idx: Int): Int

@JsFun("() => { globalThis.__kmReadBuf = null; }")
private external fun wasmReadFileClear()

internal actual fun stdOsGetEnv(name: String): String? =
    if (wasmHasEnv(name)) {
        wasmGetEnvValue(name)
    } else {
        null
    }

internal actual fun stdOsReadFile(path: String): Result<List<UByte>, Error> {
    val len = wasmReadFileOpen(path)
    if (len == -2) {
        return Result.Err(Error.UNSUPPORTED_PLATFORM)
    }
    if (len < 0) {
        return Result.Err(Error.fromRawOsError(wasmReadFileLastErr()))
    }
    return try {
        val list = List(len) { idx -> wasmReadFileByte(idx).toUByte() }
        Result.Ok(list)
    } finally {
        wasmReadFileClear()
    }
}
