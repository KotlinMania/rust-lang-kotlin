// port-lint: source thread/builder.rs
package io.github.kotlinmania.rustlang.std.thread.builder

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.std.sys.os.stdOsSpawnThread
import io.github.kotlinmania.rustlang.std.thread.id.ThreadId
import io.github.kotlinmania.rustlang.std.thread.joinhandle.JoinHandle
import io.github.kotlinmania.rustlang.std.thread.thread.Thread
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

/**
 * Thread factory, which can be used in order to configure the properties of a new thread.
 */
public open class Builder internal constructor(
    private var threadName: String? = null,
    private var threadStackSize: Usize? = null,
) {
    /**
     * Names the thread-to-be. Currently the name is used for identification only in panic messages.
     */
    public open fun name(name: String): Builder {
        threadName = name
        return this
    }

    /**
     * Sets the size of the stack (in bytes) for the new thread.
     */
    public open fun stackSize(size: Usize): Builder {
        threadStackSize = size
        return this
    }

    /**
     * Spawns a new thread by taking ownership of the [Builder], and returns an [Result] to its [JoinHandle].
     */
    public open fun <T> spawn(f: () -> T): Result<JoinHandle<T>> {
        val id = ThreadId.new()
        val info = Thread(id, threadName)
        return when (val res = stdOsSpawnThread(threadName, threadStackSize?.toCount(), f)) {
            is RustResult.Ok<*, *> -> RustResult.Ok(JoinHandle(res.okValue(), info))
            is RustResult.Err<*, *> -> RustResult.Err(res.errValue())
        }
    }

    public companion object {
        /**
         * Generates the base configuration for spawning a thread, from which configuration methods can be chained.
         */
        public fun new(): Builder = Builder()
    }
}
