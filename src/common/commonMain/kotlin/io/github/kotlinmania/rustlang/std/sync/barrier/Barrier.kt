// port-lint: source sync/barrier.rs
package io.github.kotlinmania.rustlang.std.sync.barrier

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.num.wrappingAdd
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.std.sync.nonpoison.condvar.Condvar
import io.github.kotlinmania.rustlang.std.sync.nonpoison.mutex.Mutex

/**
 * A barrier enables multiple threads to synchronize the beginning
 * of some computation.
 *
 * # Examples
 *
 * ```kotlin
 * import std.sync.Barrier
 * import std.thread
 *
 * val n = 10
 * val barrier = Barrier.new(n)
 * thread.scope({ s ->
 *     for (unused in 0 until n) {
 *         // The same messages will be printed together.
 *         // You will NOT see any interleaving.
 *         s.spawn({
 *             println("before wait")
 *             barrier.wait()
 *             println("after wait")
 *         })
 *     }
 * })
 * ```
 */
public open class Barrier internal constructor(
    lockCtorArg: Mutex<BarrierState>,
    public var cvar: Condvar,
    public var numThreads: Usize,
) {
    public var lock: Mutex<BarrierState> = lockCtorArg
        internal set

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            DebugStruct(f, "Barrier").finishNonExhaustive()
            Result.Ok(Unit)
        }

    /**
     * Blocks the current thread until all threads have rendezvoused here.
     *
     * Barriers are re-usable after all threads have rendezvoused once, and can
     * be used continuously.
     *
     * A single (arbitrary) thread will receive a [BarrierWaitResult] that
     * returns `true` from [BarrierWaitResult.isLeader] when returning
     * from this function, and all other threads will receive a result that
     * will return `false` from [BarrierWaitResult.isLeader].
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.Barrier
     * import std.thread
     *
     * val n = 10
     * val barrier = Barrier.new(n)
     * thread.scope({ s ->
     *     for (unused in 0 until n) {
     *         // The same messages will be printed together.
     *         // You will NOT see any interleaving.
     *         s.spawn({
     *             println("before wait")
     *             barrier.wait()
     *             println("after wait")
     *         })
     *     }
     * })
     * ```
     */
    public open fun wait(): BarrierWaitResult {
        val lock = this.lock.lock()
        return try {
            val state = lock.value
            val localGen = state.generationId
            state.count += Usize.ONE
            if (state.count < this.numThreads) {
                this.cvar.waitWhile(lock, { s -> localGen == s.generationId })
                BarrierWaitResult(false)
            } else {
                state.count = Usize.ZERO
                state.generationId = state.generationId.wrappingAdd(Usize.ONE)
                this.cvar.notifyAll()
                BarrierWaitResult(true)
            }
        } finally {
            lock.drop()
        }
    }

    public companion object {
        public operator fun invoke(
            lock: Mutex<BarrierState>,
            cvar: Condvar,
            numThreads: Usize,
        ): Barrier =
            Barrier(
                lockCtorArg = lock,
                cvar = cvar,
                numThreads = numThreads,
            )

        /**
         * Creates a new barrier that can block a given number of threads.
         *
         * A barrier will block all threads which call [wait] until the `n`th thread calls [wait],
         * and then wake up all threads at once.
         *
         * [wait]: Barrier.wait
         *
         * # Examples
         *
         * ```kotlin
         * import std.sync.Barrier
         *
         * val barrier = Barrier.new(10)
         * ```
         */
        public fun new(n: Usize): Barrier = Barrier(lock = Mutex.new(BarrierState(count = Usize.ZERO, generationId = Usize.ZERO)), cvar = Condvar.new(), numThreads = n)
    }
}

// The inner state of a double barrier
public open class BarrierState(
    public var count: Usize,
    public var generationId: Usize,
) {
    public companion object
}

/**
 * A `BarrierWaitResult` is returned by [Barrier.wait] when all threads
 * in the [Barrier] have rendezvoused.
 *
 * # Examples
 *
 * ```kotlin
 * import std.sync.Barrier
 *
 * val barrier = Barrier.new(1)
 * val barrierWaitResult = barrier.wait()
 * ```
 */
public open class BarrierWaitResult(
    public var value: Boolean,
) {
    public var field0: Boolean
        get() = value
        set(v) {
            value = v
        }

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            DebugStruct(f, "BarrierWaitResult").field("is_leader", this.isLeader()).finish()
            Result.Ok(Unit)
        }

    /**
     * Returns `true` if this thread is the "leader thread" for the call to
     * [Barrier.wait].
     *
     * Only one thread will have `true` returned from their result, all other
     * threads will have `false` returned.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.Barrier
     *
     * val barrier = Barrier.new(1)
     * val barrierWaitResult = barrier.wait()
     * println("${barrierWaitResult.isLeader()}")
     * ```
     */
    public open fun isLeader(): Boolean = this.value

    public companion object
}
