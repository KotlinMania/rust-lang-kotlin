// rust-kotlin: manual
@file:OptIn(kotlin.native.concurrent.ObsoleteWorkersApi::class)

package io.github.kotlinmania.rustlang

import io.github.kotlinmania.rustlang.alloc.rcs.arc.Arc
import io.github.kotlinmania.rustlang.alloc.rcs.arc.new
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.time.Duration
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.std.sync.barrier.Barrier
import io.github.kotlinmania.rustlang.std.sync.once.Once
import io.github.kotlinmania.rustlang.std.sync.oncelock.OnceLock
import io.github.kotlinmania.rustlang.std.sync.reentrantlock.ReentrantLock
import io.github.kotlinmania.rustlang.std.thread.current.currentId
import io.github.kotlinmania.rustlang.std.thread.functions.sleep
import io.github.kotlinmania.rustlang.std.thread.functions.yieldNow
import io.github.kotlinmania.rustlang.std.thread.id.ThreadId
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.decrementAndFetch
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.native.concurrent.Worker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import io.github.kotlinmania.rustlang.std.sync.nonpoison.condvar.Condvar as NonpoisonCondvar
import io.github.kotlinmania.rustlang.std.sync.nonpoison.mutex.Mutex as NonpoisonMutex
import io.github.kotlinmania.rustlang.std.sync.nonpoison.rwlock.RwLock as NonpoisonRwLock
import io.github.kotlinmania.rustlang.std.sync.poison.condvar.Condvar as PoisonCondvar
import io.github.kotlinmania.rustlang.std.sync.poison.mutex.Mutex as PoisonMutex
import io.github.kotlinmania.rustlang.std.sync.poison.rwlock.RwLock as PoisonRwLock

private class NativeSharedQueueState<T>(
    var item: T? = null,
    var closed: Boolean = false,
)

private class NativeReentrantPair(
    var outer: Int = 0,
    var inner: Int = 0,
)

private fun runNativeWorkers(
    threadCount: Int,
    body: (Int) -> Unit,
) {
    val startBarrier = Barrier.new(threadCount.toUsize())
    val failure = AtomicReference<Throwable?>(null)
    val workers = List(threadCount) { idx -> Worker.start(errorReporting = true) }

    workers.forEachIndexed { idx, worker ->
        worker.executeAfter(0L) {
            try {
                startBarrier.wait()
                body(idx)
            } catch (t: Throwable) {
                failure.compareAndSet(null, t)
            }
        }
    }

    workers.forEach { worker ->
        worker.requestTermination(processScheduledJobs = true).result
    }
    failure.load()?.let { throw it }
}

class StdSyncMultithreadedNativeTest {
    @Test
    fun arcMultithreadedCloneAndDropStress() {
        val shared = Arc.new(AtomicInt(0))
        val threads = 8
        val iters = 200

        runNativeWorkers(threads) {
            repeat(iters) {
                val local = shared.clone()
                local.deref().fetchAndAdd(1)
                local.drop()
            }
        }

        assertEquals(threads * iters, shared.deref().load())
        assertEquals(Usize.ONE, Arc.strongCount(shared))
        shared.drop()
    }

    @Test
    fun mutexMultithreadedCounterContention() {
        val nonpoisonMutex = NonpoisonMutex.new(0)
        val poisonMutex = PoisonMutex.new(0)
        val threads = 8
        val iters = 300

        runNativeWorkers(threads) {
            repeat(iters) {
                nonpoisonMutex.lock().use { g ->
                    g.set(g.deref() + 1)
                }
                poisonMutex.lock().unwrap().use { g ->
                    g.set(g.deref() + 1)
                }
            }
        }

        assertEquals(threads * iters, nonpoisonMutex.intoInner())
        assertEquals(threads * iters, poisonMutex.intoInner().unwrap())
    }

    @Test
    fun rwLockMultithreadedReadersWritersAndMixedContention() {
        val rw = NonpoisonRwLock.new(0)
        val poisonRw = PoisonRwLock.new(0)
        val writers = 4
        val readers = 4
        val writesPerThread = 80
        val activeReaders = AtomicInt(0)
        val activeWriters = AtomicInt(0)

        runNativeWorkers(writers + readers) { idx ->
            if (idx < writers) {
                repeat(writesPerThread) {
                    rw.write().use { w ->
                        assertEquals(0, activeReaders.load())
                        assertEquals(1, activeWriters.incrementAndFetch())
                        w.set(w.deref() + 1)
                        assertEquals(0, activeWriters.decrementAndFetch())
                    }
                    poisonRw.write().unwrap().use { w ->
                        w.set(w.deref() + 1)
                    }
                }
            } else {
                var lastSeen = -1
                repeat(writesPerThread * 2) {
                    rw.read().use { r ->
                        activeReaders.incrementAndFetch()
                        assertEquals(0, activeWriters.load())
                        val cur = r.deref()
                        assertTrue(cur >= lastSeen)
                        lastSeen = cur
                        activeReaders.decrementAndFetch()
                    }
                    poisonRw.read().unwrap().use { r ->
                        assertTrue(r.deref() >= 0)
                    }
                }
            }
        }

        assertEquals(writers * writesPerThread, rw.intoInner())
        assertEquals(writers * writesPerThread, poisonRw.intoInner().unwrap())
    }

    @Test
    fun condvarProducerConsumerAndBroadcast() {
        val lock = PoisonMutex.new(NativeSharedQueueState<Int>())
        val notEmpty = PoisonCondvar.new()
        val notFull = PoisonCondvar.new()
        val totalItems = 40
        val producedSum = AtomicInt(0)
        val consumedSum = AtomicInt(0)

        runNativeWorkers(2) { idx ->
            if (idx == 0) {
                for (v in 1..totalItems) {
                    var g = lock.lock().unwrap()
                    while (g.deref().item != null) {
                        g = notFull.wait(g).unwrap()
                    }
                    g.deref().item = v
                    producedSum.fetchAndAdd(v)
                    notEmpty.notifyOne()
                    g.drop()
                }
                var closeG = lock.lock().unwrap()
                while (closeG.deref().item != null) {
                    closeG = notFull.wait(closeG).unwrap()
                }
                closeG.deref().closed = true
                notEmpty.notifyAll()
                closeG.drop()
            } else {
                while (true) {
                    var g = lock.lock().unwrap()
                    while (g.deref().item == null && !g.deref().closed) {
                        g = notEmpty.wait(g).unwrap()
                    }
                    val next = g.deref().item
                    if (next == null) {
                        g.drop()
                        break
                    }
                    consumedSum.fetchAndAdd(next)
                    g.deref().item = null
                    notFull.notifyOne()
                    g.drop()
                }
            }
        }

        assertEquals(producedSum.load(), consumedSum.load())
        assertEquals((totalItems * (totalItems + 1)) / 2, consumedSum.load())

        // Broadcast notifyAll test using NonpoisonCondvar across dedicated OS worker threads.
        val gate = NonpoisonMutex.new(false)
        val cvar = NonpoisonCondvar.new()
        val readyWorkers = AtomicInt(0)
        val wokenCount = AtomicInt(0)
        val failure = AtomicReference<Throwable?>(null)
        val workers = List(4) { Worker.start(errorReporting = true) }

        workers.forEach { w ->
            w.executeAfter(0L) {
                try {
                    val g = gate.lock()
                    readyWorkers.incrementAndFetch()
                    while (!g.deref()) {
                        cvar.wait(g)
                    }
                    wokenCount.incrementAndFetch()
                    g.drop()
                } catch (t: Throwable) {
                    failure.compareAndSet(null, t)
                }
            }
        }
        while (readyWorkers.load() < 4) {
            yieldNow()
        }
        gate.lock().use { g ->
            g.set(true)
            cvar.notifyAll()
        }
        workers.forEach { it.requestTermination(processScheduledJobs = true).result }
        failure.load()?.let { throw it }
        assertEquals(4, wokenCount.load())
    }

    @Test
    fun barrierMultiGenerationRendezvous() {
        val threadCount = 4
        val generations = 8
        val barrier = Barrier.new(threadCount.toUsize())
        val leaderCount = AtomicInt(0)
        val phaseCounters = Array(generations) { AtomicInt(0) }

        runNativeWorkers(threadCount) {
            repeat(generations) { gen ->
                phaseCounters[gen].incrementAndFetch()
                val res = barrier.wait()
                if (res.isLeader()) {
                    leaderCount.incrementAndFetch()
                }
                assertEquals(threadCount, phaseCounters[gen].load())
            }
        }

        assertEquals(generations, leaderCount.load())
    }

    @Test
    fun onceAndOnceLockConcurrentInitializationRace() {
        val once = Once.new()
        val onceInits = AtomicInt(0)
        val onceLock = OnceLock.new<Int>()
        val onceLockInits = AtomicInt(0)

        runNativeWorkers(8) {
            once.callOnce {
                sleep(Duration.fromMillis(2uL))
                onceInits.incrementAndFetch()
            }
            val value =
                onceLock.getOrInit {
                    sleep(Duration.fromMillis(2uL))
                    onceLockInits.incrementAndFetch()
                    777
                }
            assertEquals(777, value)
        }

        assertEquals(1, onceInits.load())
        assertEquals(1, onceLockInits.load())
        assertTrue(once.isCompleted())
        assertEquals(777, onceLock.get())
    }

    @Test
    fun reentrantLockCrossThreadExclusionAndDistinctThreadIds() {
        val rl = ReentrantLock.new(NativeReentrantPair())
        val seenIds = NonpoisonMutex.new(mutableSetOf<ThreadId>(currentId()))
        val threads = 4
        val iters = 60

        runNativeWorkers(threads) {
            val myId = currentId()
            assertEquals(myId, currentId())
            seenIds.lock().use { idGuard ->
                idGuard.deref().add(myId)
            }
            repeat(iters) {
                rl.lock().use { g1 ->
                    val beforeOuter = g1.deref().outer
                    g1.deref().outer = beforeOuter + 1
                    val nested = rl.tryLock()
                    assertNotNull(nested)
                    nested.use { g2 ->
                        g2.deref().inner += 1
                    }
                    assertEquals(beforeOuter + 1, g1.deref().outer)
                }
            }
        }

        assertEquals(threads + 1, seenIds.intoInner().size)
        val finalState = rl.intoInner()
        assertEquals(threads * iters, finalState.outer)
        assertEquals(threads * iters, finalState.inner)
        val m = PoisonMutex.new(1)
        val tryRes = m.tryLock()
        assertTrue(tryRes is Result.Ok)
        tryRes.unwrap().drop()
    }
}
