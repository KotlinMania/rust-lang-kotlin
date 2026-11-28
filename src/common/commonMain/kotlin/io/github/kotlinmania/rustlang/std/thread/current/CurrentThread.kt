// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std.thread.current

import io.github.kotlinmania.rustlang.core.hint.spinLoop
import io.github.kotlinmania.rustlang.core.sync.atomic.AtomicU32
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering
import io.github.kotlinmania.rustlang.core.sync.atomic.compareExchange
import io.github.kotlinmania.rustlang.core.sync.atomic.new
import io.github.kotlinmania.rustlang.core.sync.atomic.store
import io.github.kotlinmania.rustlang.std.sys.os.stdOsCurrentThreadId
import io.github.kotlinmania.rustlang.std.thread.id.ThreadId

private val THREAD_MAP_LOCK: AtomicU32 = AtomicU32.new(0u)
private val THREAD_IDS_BY_OS_TID: MutableMap<Long, ThreadId> = HashMap()

public fun currentId(): ThreadId {
    val osTid = stdOsCurrentThreadId()
    while (THREAD_MAP_LOCK.compareExchange(0u, 1u, Ordering.Acquire, Ordering.Relaxed).isErr()) {
        spinLoop()
    }
    return try {
        val existing = THREAD_IDS_BY_OS_TID[osTid]
        if (existing != null) {
            existing
        } else {
            val created = ThreadId.new()
            THREAD_IDS_BY_OS_TID[osTid] = created
            created
        }
    } finally {
        THREAD_MAP_LOCK.store(0u, Ordering.Release)
    }
}
