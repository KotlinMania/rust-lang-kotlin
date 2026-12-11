// port-lint: source thread/thread.rs
package io.github.kotlinmania.rustlang.std.thread.thread

import io.github.kotlinmania.rustlang.std.thread.id.ThreadId

/**
 * A handle to a thread.
 */
public open class Thread internal constructor(
    private val threadId: ThreadId,
    private val threadName: String?,
) {
    /**
     * Gets the thread's unique identifier.
     */
    public open fun id(): ThreadId = threadId

    /**
     * Gets the thread's name, if any.
     */
    public open fun name(): String? = threadName

    override fun equals(other: Any?): Boolean =
        other is Thread && threadId == other.threadId && threadName == other.threadName

    override fun hashCode(): Int = 31 * threadId.hashCode() + (threadName?.hashCode() ?: 0)

    override fun toString(): String = "Thread { id: $threadId, name: $threadName }"
}
