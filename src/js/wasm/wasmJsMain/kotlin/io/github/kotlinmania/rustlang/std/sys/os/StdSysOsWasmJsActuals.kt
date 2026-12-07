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

@JsFun("() => { globalThis.__kmCmdArgs = []; globalThis.__kmCmdSetK = []; globalThis.__kmCmdSetV = []; globalThis.__kmCmdRemK = []; }")
private external fun wasmCmdReset()

@JsFun("(arg) => { globalThis.__kmCmdArgs.push(arg); }")
private external fun wasmCmdPushArg(arg: String)

@JsFun("(k, v) => { globalThis.__kmCmdSetK.push(k); globalThis.__kmCmdSetV.push(v); }")
private external fun wasmCmdPushEnv(
    k: String,
    v: String,
)

@JsFun("(k) => { globalThis.__kmCmdRemK.push(k); }")
private external fun wasmCmdPushRemoveEnv(k: String)

@JsFun(
    "(program, dir, hasDir, envClear) => { " +
        "if (typeof process === 'undefined' || !process.versions || !process.versions.node) { globalThis.__kmCmdErr = -1; return -2; } " +
        "var mod = process.getBuiltinModule ? process.getBuiltinModule('module') : (process.mainModule && process.mainModule.constructor); " +
        "var req = (mod && mod.createRequire) ? mod.createRequire((process.cwd ? process.cwd() : '.') + '/package.json') : (process.mainModule ? process.mainModule.require : null); " +
        "if (!req) { globalThis.__kmCmdErr = -1; return -2; } " +
        "var cp = req('child_process'); " +
        "var envObj = envClear ? {} : Object.assign({}, process.env); " +
        "var remK = globalThis.__kmCmdRemK || []; " +
        "for (var i = 0; i < remK.length; i++) delete envObj[remK[i]]; " +
        "var setK = globalThis.__kmCmdSetK || []; var setV = globalThis.__kmCmdSetV || []; " +
        "for (var j = 0; j < setK.length; j++) envObj[setK[j]] = setV[j]; " +
        "var opts = { encoding: 'buffer', env: envObj }; " +
        "if (hasDir) opts.cwd = dir; " +
        "var r = cp.spawnSync(program, globalThis.__kmCmdArgs || [], opts); " +
        "if (r.error) { " +
        "globalThis.__kmCmdOut = null; globalThis.__kmCmdErrBuf = null; " +
        "globalThis.__kmCmdErr = (typeof r.error.errno === 'number') ? Math.abs(r.error.errno) : (r.error.code === 'ENOENT' ? 2 : 5); " +
        "return -1; " +
        "} " +
        "globalThis.__kmCmdOut = r.stdout || []; " +
        "globalThis.__kmCmdErrBuf = r.stderr || []; " +
        "var sig = (r.signal !== null && r.signal !== undefined); " +
        "globalThis.__kmCmdSignaled = sig ? 1 : 0; " +
        "globalThis.__kmCmdCode = sig ? 1 : ((typeof r.status === 'number') ? r.status : 0); " +
        "return 0; " +
        "}",
)
private external fun wasmCmdExec(
    program: String,
    dir: String,
    hasDir: Boolean,
    envClear: Boolean,
): Int

@JsFun("() => (typeof globalThis.__kmCmdErr === 'number') ? globalThis.__kmCmdErr : 5")
private external fun wasmCmdLastErr(): Int

@JsFun("() => globalThis.__kmCmdCode | 0")
private external fun wasmCmdExitCode(): Int

@JsFun("() => (globalThis.__kmCmdSignaled | 0) !== 0")
private external fun wasmCmdSignaled(): Boolean

@JsFun("() => globalThis.__kmCmdOut ? globalThis.__kmCmdOut.length : 0")
private external fun wasmCmdStdoutLen(): Int

@JsFun("(idx) => globalThis.__kmCmdOut[idx]")
private external fun wasmCmdStdoutByte(idx: Int): Int

@JsFun("() => globalThis.__kmCmdErrBuf ? globalThis.__kmCmdErrBuf.length : 0")
private external fun wasmCmdStderrLen(): Int

@JsFun("(idx) => globalThis.__kmCmdErrBuf[idx]")
private external fun wasmCmdStderrByte(idx: Int): Int

@JsFun("() => { globalThis.__kmCmdArgs = null; globalThis.__kmCmdSetK = null; globalThis.__kmCmdSetV = null; globalThis.__kmCmdRemK = null; globalThis.__kmCmdOut = null; globalThis.__kmCmdErrBuf = null; }")
private external fun wasmCmdClear()

internal actual fun stdOsRunCommand(
    program: String,
    args: List<String>,
    currentDir: String?,
    envClear: Boolean,
    envSet: List<Pair<String, String>>,
    envRemove: List<String>,
): Result<OsCommandOutput, Error> {
    wasmCmdReset()
    return try {
        args.forEach { wasmCmdPushArg(it) }
        envSet.forEach { (k, v) -> wasmCmdPushEnv(k, v) }
        envRemove.forEach { wasmCmdPushRemoveEnv(it) }
        val rc = wasmCmdExec(program, currentDir.orEmpty(), currentDir != null, envClear)
        if (rc == -2) {
            return Result.Err(Error.UNSUPPORTED_PLATFORM)
        }
        if (rc < 0) {
            return Result.Err(Error.fromRawOsError(wasmCmdLastErr()))
        }
        val outLen = wasmCmdStdoutLen()
        val errLen = wasmCmdStderrLen()
        val stdoutList = if (outLen <= 0) emptyList() else List(outLen) { idx -> wasmCmdStdoutByte(idx).toUByte() }
        val stderrList = if (errLen <= 0) emptyList() else List(errLen) { idx -> wasmCmdStderrByte(idx).toUByte() }
        Result.Ok(
            OsCommandOutput(
                exitCode = wasmCmdExitCode(),
                terminatedBySignal = wasmCmdSignaled(),
                stdout = stdoutList,
                stderr = stderrList,
            ),
        )
    } finally {
        wasmCmdClear()
    }
}
