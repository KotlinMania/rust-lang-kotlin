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

private val jsGetEnvFn: dynamic =
    js(
        "(function(name) { " +
            "if (typeof process !== 'undefined' && process.env && Object.prototype.hasOwnProperty.call(process.env, name)) { " +
            "return String(process.env[name]); " +
            "} " +
            "return null; " +
            "})",
    )

private val jsReadFileFn: dynamic =
    js(
        "(function(p) { " +
            "if (typeof process === 'undefined' || !process.versions || !process.versions.node) { " +
            "return { ok: false, unsupported: true }; " +
            "} " +
            "var mod = process.getBuiltinModule ? process.getBuiltinModule('module') : (process.mainModule && process.mainModule.constructor); " +
            "var req = (mod && mod.createRequire) ? mod.createRequire((process.cwd ? process.cwd() : '.') + '/package.json') : (process.mainModule ? process.mainModule.require : null); " +
            "if (!req) return { ok: false, unsupported: true }; " +
            "var fs = req('fs'); " +
            "try { " +
            "var buf = fs.readFileSync(p); " +
            "var arr = new Array(buf.length); " +
            "for (var i = 0; i < buf.length; i++) arr[i] = buf[i]; " +
            "return { ok: true, data: arr }; " +
            "} catch (e) { " +
            "var errNo = (e && typeof e.errno === 'number') ? Math.abs(e.errno) : 5; " +
            "return { ok: false, unsupported: false, errNo: errNo }; " +
            "} " +
            "})",
    )

internal actual fun stdOsGetEnv(name: String): String? = jsGetEnvFn(name) as String?

internal actual fun stdOsReadFile(path: String): Result<List<UByte>, Error> {
    val res = jsReadFileFn(path)
    if (res.ok == true) {
        val arr = res.data.unsafeCast<Array<Int>>()
        val list = List(arr.size) { idx -> arr[idx].toUByte() }
        return Result.Ok(list)
    }
    if (res.unsupported == true) {
        return Result.Err(Error.UNSUPPORTED_PLATFORM)
    }
    val errNo = (res.errNo as? Int) ?: 5
    return Result.Err(Error.fromRawOsError(errNo))
}
