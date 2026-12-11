// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.thread.functions

import io.github.kotlinmania.rustlang.core.hint.spinLoop
import io.github.kotlinmania.rustlang.core.sync.atomic.AtomicU32
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering
import io.github.kotlinmania.rustlang.core.sync.atomic.compareExchange
import io.github.kotlinmania.rustlang.core.sync.atomic.new
import io.github.kotlinmania.rustlang.core.sync.atomic.store
import io.github.kotlinmania.rustlang.core.time.Duration
import io.github.kotlinmania.rustlang.std.sys.os.stdOsCurrentThreadId
import io.github.kotlinmania.rustlang.std.sys.os.stdOsSleepNanos
import io.github.kotlinmania.rustlang.std.thread.builder.Builder
import io.github.kotlinmania.rustlang.std.thread.joinhandle.JoinHandle

private val PANIC_MAP_LOCK: AtomicU32 = AtomicU32.new(0u)
private val PANIC_DEPTH_BY_OS_TID: MutableMap<Long, Int> = HashMap()

private inline fun <R> withPanicMapLock(block: () -> R): R {
    while (PANIC_MAP_LOCK.compareExchange(0u, 1u, Ordering.Acquire, Ordering.Relaxed).isErr()) {
        spinLoop()
    }
    return try {
        block()
    } finally {
        PANIC_MAP_LOCK.store(0u, Ordering.Release)
    }
}

public fun panicking(): Boolean {
    val osTid = stdOsCurrentThreadId()
    return withPanicMapLock {
        (PANIC_DEPTH_BY_OS_TID[osTid] ?: 0) > 0
    }
}

internal fun enterPanic() {
    val osTid = stdOsCurrentThreadId()
    withPanicMapLock {
        val depth = PANIC_DEPTH_BY_OS_TID[osTid] ?: 0
        PANIC_DEPTH_BY_OS_TID[osTid] = depth + 1
    }
}

internal fun exitPanic() {
    val osTid = stdOsCurrentThreadId()
    withPanicMapLock {
        val depth = PANIC_DEPTH_BY_OS_TID[osTid] ?: 0
        if (depth <= 1) {
            PANIC_DEPTH_BY_OS_TID.remove(osTid)
        } else {
            PANIC_DEPTH_BY_OS_TID[osTid] = depth - 1
        }
    }
}

public fun sleep(dur: Duration) {
    var remainingSecs = dur.asSecs()
    val maxSlice = Long.MAX_VALUE.toULong()
    while (remainingSecs > maxSlice) {
        stdOsSleepNanos(Long.MAX_VALUE, 0)
        remainingSecs -= maxSlice
    }
    stdOsSleepNanos(remainingSecs.toLong(), dur.subsecNanos().toInt())
}

public fun yieldNow() {
    stdOsSleepNanos(0L, 0)
}

public fun <T> spawn(f: () -> T): JoinHandle<T> =
    Builder.new().spawn(f).expect("failed to spawn thread")
