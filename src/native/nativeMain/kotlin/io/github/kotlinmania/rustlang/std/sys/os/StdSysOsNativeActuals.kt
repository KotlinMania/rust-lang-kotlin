// rust-kotlin: manual
@file:OptIn(ExperimentalForeignApi::class)

package io.github.kotlinmania.rustlang.std.sys.os

import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.result.Result
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.LongVar
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.cstr
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.Worker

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

@OptIn(ObsoleteWorkersApi::class)
internal actual fun <T> stdOsSpawnThread(
    name: String?,
    stackSize: Int?,
    f: () -> T,
): Result<OsThreadHandle<T>, Error> {
    if (stackSize != null && stackSize < 0) {
        return Result.Err(Error.fromRawOsError(22))
    }
    val worker = Worker.start(errorReporting = true, name = name)
    val finished = AtomicBoolean(false)
    val outcome = AtomicReference<Result<T, Any>?>(null)
    val joined = AtomicBoolean(false)
    worker.executeAfter(0L) {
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
                if (joined.compareAndSet(false, true)) {
                    worker.requestTermination(processScheduledJobs = true).result
                }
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
): Result<OsCommandOutput, Error> =
    memScoped {
        val argsPtr =
            if (args.isEmpty()) {
                null
            } else {
                allocArray<CPointerVar<ByteVar>>(args.size) { idx ->
                    value = args[idx].cstr.ptr
                }
            }
        val envSetKeysPtr =
            if (envSet.isEmpty()) {
                null
            } else {
                allocArray<CPointerVar<ByteVar>>(envSet.size) { idx ->
                    value = envSet[idx].first.cstr.ptr
                }
            }
        val envSetValsPtr =
            if (envSet.isEmpty()) {
                null
            } else {
                allocArray<CPointerVar<ByteVar>>(envSet.size) { idx ->
                    value = envSet[idx].second.cstr.ptr
                }
            }
        val envRemovePtr =
            if (envRemove.isEmpty()) {
                null
            } else {
                allocArray<CPointerVar<ByteVar>>(envRemove.size) { idx ->
                    value = envRemove[idx].cstr.ptr
                }
            }
        val exitCodeVar = alloc<IntVar>()
        val signaledVar = alloc<IntVar>()
        val stdoutPtrVar = alloc<CPointerVar<UByteVar>>()
        val stdoutLenVar = alloc<LongVar>()
        val stderrPtrVar = alloc<CPointerVar<UByteVar>>()
        val stderrLenVar = alloc<LongVar>()
        val errVar = alloc<IntVar>()
        try {
            val ok =
                io.github.kotlinmania.rustlang.std.sys.os.cinterop.kmStdOsRunCommand(
                    program = program,
                    args = argsPtr,
                    argCount = args.size,
                    currentDir = currentDir,
                    envClear = if (envClear) 1 else 0,
                    envSetKeys = envSetKeysPtr,
                    envSetVals = envSetValsPtr,
                    envSetCount = envSet.size,
                    envRemoveKeys = envRemovePtr,
                    envRemoveCount = envRemove.size,
                    outExitCode = exitCodeVar.ptr,
                    outSignaled = signaledVar.ptr,
                    outStdout = stdoutPtrVar.ptr,
                    outStdoutLen = stdoutLenVar.ptr,
                    outStderr = stderrPtrVar.ptr,
                    outStderrLen = stderrLenVar.ptr,
                    outErrno = errVar.ptr,
                )
            if (ok == 0) {
                return@memScoped Result.Err(Error.fromRawOsError(errVar.value))
            }
            val stdoutLen = stdoutLenVar.value.toInt()
            val stdoutPtr = stdoutPtrVar.value
            val stdoutList =
                if (stdoutLen <= 0 || stdoutPtr == null) {
                    emptyList()
                } else {
                    List(stdoutLen) { idx -> stdoutPtr[idx] }
                }
            val stderrLen = stderrLenVar.value.toInt()
            val stderrPtr = stderrPtrVar.value
            val stderrList =
                if (stderrLen <= 0 || stderrPtr == null) {
                    emptyList()
                } else {
                    List(stderrLen) { idx -> stderrPtr[idx] }
                }
            Result.Ok(
                OsCommandOutput(
                    exitCode = exitCodeVar.value,
                    terminatedBySignal = signaledVar.value != 0,
                    stdout = stdoutList,
                    stderr = stderrList,
                ),
            )
        } finally {
            stdoutPtrVar.value?.let {
                io.github.kotlinmania.rustlang.std.sys.os.cinterop
                    .kmStdOsFreeBuf(it)
            }
            stderrPtrVar.value?.let {
                io.github.kotlinmania.rustlang.std.sys.os.cinterop
                    .kmStdOsFreeBuf(it)
            }
        }
    }
