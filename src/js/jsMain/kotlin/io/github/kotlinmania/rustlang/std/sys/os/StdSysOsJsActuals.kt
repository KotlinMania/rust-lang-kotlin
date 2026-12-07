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

private val jsRunCommandFn: dynamic =
    js(
        "(function(program, args, currentDir, envClear, setKeys, setVals, remKeys) { " +
            "if (typeof process === 'undefined' || !process.versions || !process.versions.node) { " +
            "return { ok: false, unsupported: true }; " +
            "} " +
            "var mod = process.getBuiltinModule ? process.getBuiltinModule('module') : (process.mainModule && process.mainModule.constructor); " +
            "var req = (mod && mod.createRequire) ? mod.createRequire((process.cwd ? process.cwd() : '.') + '/package.json') : (process.mainModule ? process.mainModule.require : null); " +
            "if (!req) return { ok: false, unsupported: true }; " +
            "var cp = req('child_process'); " +
            "var envObj = envClear ? {} : Object.assign({}, process.env); " +
            "for (var i = 0; i < remKeys.length; i++) delete envObj[remKeys[i]]; " +
            "for (var j = 0; j < setKeys.length; j++) envObj[setKeys[j]] = setVals[j]; " +
            "var opts = { encoding: 'buffer', env: envObj }; " +
            "if (currentDir !== null && currentDir !== undefined) opts.cwd = currentDir; " +
            "var r = cp.spawnSync(program, args, opts); " +
            "if (r.error) { " +
            "var errno = (typeof r.error.errno === 'number') ? Math.abs(r.error.errno) : (r.error.code === 'ENOENT' ? 2 : 5); " +
            "return { ok: false, unsupported: false, errNo: errno }; " +
            "} " +
            "var outBuf = r.stdout || []; " +
            "var errBuf = r.stderr || []; " +
            "var outArr = new Array(outBuf.length); " +
            "for (var a = 0; a < outBuf.length; a++) outArr[a] = outBuf[a]; " +
            "var errArr = new Array(errBuf.length); " +
            "for (var b = 0; b < errBuf.length; b++) errArr[b] = errBuf[b]; " +
            "var signaled = (r.signal !== null && r.signal !== undefined); " +
            "var code = signaled ? 1 : ((typeof r.status === 'number') ? r.status : 0); " +
            "return { ok: true, exitCode: code, signaled: signaled, stdout: outArr, stderr: errArr }; " +
            "})",
    )

internal actual fun stdOsRunCommand(
    program: String,
    args: List<String>,
    currentDir: String?,
    envClear: Boolean,
    envSet: List<Pair<String, String>>,
    envRemove: List<String>,
): Result<OsCommandOutput, Error> {
    val res =
        jsRunCommandFn(
            program,
            args.toTypedArray(),
            currentDir,
            envClear,
            Array(envSet.size) { idx -> envSet[idx].first },
            Array(envSet.size) { idx -> envSet[idx].second },
            envRemove.toTypedArray(),
        )
    if (res.ok == true) {
        val outArr = res.stdout.unsafeCast<Array<Int>>()
        val errArr = res.stderr.unsafeCast<Array<Int>>()
        val stdoutList = if (outArr.isEmpty()) emptyList() else List(outArr.size) { idx -> outArr[idx].toUByte() }
        val stderrList = if (errArr.isEmpty()) emptyList() else List(errArr.size) { idx -> errArr[idx].toUByte() }
        return Result.Ok(
            OsCommandOutput(
                exitCode = res.exitCode as Int,
                terminatedBySignal = res.signaled as Boolean,
                stdout = stdoutList,
                stderr = stderrList,
            ),
        )
    }
    if (res.unsupported == true) {
        return Result.Err(Error.UNSUPPORTED_PLATFORM)
    }
    val errNo = (res.errNo as? Int) ?: 5
    return Result.Err(Error.fromRawOsError(errNo))
}
