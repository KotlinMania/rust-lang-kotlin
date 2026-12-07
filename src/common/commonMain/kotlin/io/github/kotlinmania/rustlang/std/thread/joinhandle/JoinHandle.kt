// port-lint: source thread/join_handle.rs
package io.github.kotlinmania.rustlang.std.thread.joinhandle

import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.std.sys.os.OsThreadHandle
import io.github.kotlinmania.rustlang.std.thread.thread.Thread

/**
 * An owned permission to join on a thread (block on its termination).
 */
public open class JoinHandle<T> internal constructor(
    private val handle: OsThreadHandle<T>,
    private val threadInfo: Thread,
) {
    /**
     * Extracts a handle to the underlying thread.
     */
    public open fun thread(): Thread = threadInfo

    /**
     * Waits for the associated thread to finish.
     */
    public open fun join(): Result<T, Any> = handle.join()

    /**
     * Checks if the associated thread has finished running its main function.
     */
    public open fun isFinished(): Boolean = handle.isFinished()
}
