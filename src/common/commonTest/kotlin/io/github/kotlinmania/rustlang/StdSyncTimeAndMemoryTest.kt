// rust-kotlin: manual
package io.github.kotlinmania.rustlang

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.rcs.arc.Arc
import io.github.kotlinmania.rustlang.alloc.rcs.arc.UniqueArc
import io.github.kotlinmania.rustlang.alloc.rcs.arc.assumeInit
import io.github.kotlinmania.rustlang.alloc.rcs.arc.new
import io.github.kotlinmania.rustlang.alloc.rcs.arc.newCyclic
import io.github.kotlinmania.rustlang.alloc.rcs.arc.newUninit
import io.github.kotlinmania.rustlang.alloc.rcs.rc.Rc
import io.github.kotlinmania.rustlang.alloc.rcs.rc.UniqueRc
import io.github.kotlinmania.rustlang.alloc.rcs.rc.assumeInit
import io.github.kotlinmania.rustlang.alloc.rcs.rc.new
import io.github.kotlinmania.rustlang.alloc.rcs.rc.newCyclic
import io.github.kotlinmania.rustlang.alloc.rcs.rc.newUninit
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.cell.RefCell
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.future.future.Future
import io.github.kotlinmania.rustlang.core.future.future.poll
import io.github.kotlinmania.rustlang.core.intrinsics.KmForgettableResource
import io.github.kotlinmania.rustlang.core.mem.forget
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.pin.Pin
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.task.poll.Poll
import io.github.kotlinmania.rustlang.core.task.wake.Context
import io.github.kotlinmania.rustlang.core.task.wake.Waker
import io.github.kotlinmania.rustlang.core.time.Duration
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.std.sync.barrier.Barrier
import io.github.kotlinmania.rustlang.std.sync.lazylock.LazyLock
import io.github.kotlinmania.rustlang.std.sync.lazylock.deref
import io.github.kotlinmania.rustlang.std.sync.nonpoison.WouldBlock
import io.github.kotlinmania.rustlang.std.sync.once.Once
import io.github.kotlinmania.rustlang.std.sync.oncelock.OnceLock
import io.github.kotlinmania.rustlang.std.sync.oncelock.OnceLockInsertError
import io.github.kotlinmania.rustlang.std.sync.poison.TryLockError
import io.github.kotlinmania.rustlang.std.sync.reentrantlock.ReentrantLock
import io.github.kotlinmania.rustlang.std.thread.current.currentId
import io.github.kotlinmania.rustlang.std.thread.functions.panicking
import io.github.kotlinmania.rustlang.std.thread.functions.sleep
import io.github.kotlinmania.rustlang.std.thread.functions.yieldNow
import io.github.kotlinmania.rustlang.std.thread.id.ThreadId
import io.github.kotlinmania.rustlang.std.time.Instant
import io.github.kotlinmania.rustlang.std.time.SystemTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import io.github.kotlinmania.rustlang.alloc.rcs.arc.Weak as ArcWeak
import io.github.kotlinmania.rustlang.alloc.rcs.rc.Weak as RcWeak
import io.github.kotlinmania.rustlang.std.sync.nonpoison.condvar.Condvar as NonpoisonCondvar
import io.github.kotlinmania.rustlang.std.sync.nonpoison.mutex.Mutex as NonpoisonMutex
import io.github.kotlinmania.rustlang.std.sync.nonpoison.mutex.MutexGuard as NonpoisonMutexGuard
import io.github.kotlinmania.rustlang.std.sync.nonpoison.rwlock.RwLock as NonpoisonRwLock
import io.github.kotlinmania.rustlang.std.sync.nonpoison.rwlock.RwLockWriteGuard as NonpoisonRwLockWriteGuard
import io.github.kotlinmania.rustlang.std.sync.poison.condvar.Condvar as PoisonCondvar
import io.github.kotlinmania.rustlang.std.sync.poison.mutex.Mutex as PoisonMutex
import io.github.kotlinmania.rustlang.std.sync.poison.rwlock.RwLock as PoisonRwLock
import io.github.kotlinmania.rustlang.std.sync.poison.rwlock.RwLockWriteGuard as PoisonRwLockWriteGuard

private class TrackedDropResource(
    val name: String,
    val log: MutableList<String>,
) : Drop,
    KmForgettableResource {
    var droppedCount: Int = 0
    var cleanerDisarmed: Boolean = false

    override fun drop() {
        droppedCount++
        log.add("drop:$name")
    }

    override fun disarmCleaner() {
        cleanerDisarmed = true
        log.add("disarm:$name")
    }

    override fun close() {
        drop()
    }
}

private class TestCloneBox(
    var value: Int,
) : Clone<TestCloneBox> {
    override fun clone(): TestCloneBox = TestCloneBox(value)

    override fun equals(other: Any?): Boolean = other is TestCloneBox && value == other.value

    override fun hashCode(): Int = value
}

private class TestStruct(
    var a: Int,
    var b: String,
)

private class CountdownFuture(
    var remaining: Int,
) : Future<Int> {
    var wakeCalls: Int = 0

    override fun poll(cx: Context): Poll<Int> {
        if (remaining > 0) {
            remaining--
            wakeCalls++
            cx.waker().wakeByRef()
            return Poll.Pending()
        }
        return Poll.Ready(42)
    }
}

private class CyclicRcNode(
    val label: String,
    val selfWeak: RcWeak<CyclicRcNode, Global>,
)

private class CyclicArcNode(
    val label: String,
    val selfWeak: ArcWeak<CyclicArcNode, Global>,
)

class StdSyncTimeAndMemoryTest {
    @Test
    fun refCellNegativeBorrowConflictsAndRelease() {
        val cell = RefCell.new(10)

        val r1 = cell.borrow()
        val r2 = cell.tryBorrow()
        assertTrue(r2 is Result.Ok)
        assertEquals(10, r1.value)
        assertEquals(10, r2.unwrap().value)

        // Mutable borrows must fail while shared borrows are active.
        assertTrue(cell.tryBorrowMut() is Result.Err)
        assertFailsWith<IllegalStateException> {
            cell.borrowMut()
        }

        r1.drop()
        r2.unwrap().close()

        // Exclusive mutable borrow conflicts with both shared and mutable borrows.
        val mutGuard = cell.borrowMut()
        mutGuard.set(42)
        assertTrue(cell.tryBorrow() is Result.Err)
        assertTrue(cell.tryBorrowMut() is Result.Err)
        assertFailsWith<IllegalStateException> {
            cell.borrow()
        }
        assertFailsWith<IllegalStateException> {
            cell.borrowMut()
        }

        mutGuard.drop()

        val after = cell.borrow()
        assertEquals(42, after.deref())
        after.drop()
    }

    @Test
    fun dropOrderAndMemForgetBehavior() {
        val events = mutableListOf<String>()
        val first = TrackedDropResource("first", events)
        val second = TrackedDropResource("second", events)

        first.close()
        forget(second)

        assertEquals(1, first.droppedCount)
        assertEquals(0, second.droppedCount)
        assertTrue(second.cleanerDisarmed)
        assertEquals(listOf("drop:first", "disarm:second"), events)
    }

    @Test
    fun durationInstantSystemTimeAndPreEpochMath() {
        val d1 = Duration.fromSecs(2uL)
        val d2 = Duration.fromMillis(1500uL)
        val d3 = Duration.fromNanos(500_000_000uL)
        assertEquals(2uL, d1.asSecs())
        assertEquals(Duration.new(2uL, 0u), d2 + d3)

        val t0 = Instant.now()
        sleep(Duration.fromMillis(5uL))
        val t1 = Instant.now()
        assertTrue(t1 >= t0)
        assertTrue(t0.elapsed() >= Duration.ZERO)
        val dt = t1.durationSince(t0)
        assertEquals(dt, t1.checkedDurationSince(t0))
        assertEquals(Duration.ZERO, t0.saturatingDurationSince(t1))

        val later = t0.checkedAdd(Duration.fromMillis(125uL))
        assertNotNull(later)
        assertEquals(Duration.fromMillis(125uL), later.durationSince(t0))
        assertEquals(t0, later.checkedSub(Duration.fromMillis(125uL)))

        val now = SystemTime.now()
        assertTrue(now.durationSince(SystemTime.UNIX_EPOCH) is Result.Ok)

        // Pre-epoch signed SystemTime arithmetic (tvSec < 0, canonical non-negative tvNsec).
        val beforeEpoch = SystemTime.UNIX_EPOCH.checkedSub(Duration.fromSecs(5uL))
        assertNotNull(beforeEpoch)
        assertEquals(-5L, beforeEpoch.value.tvSec)
        assertEquals(0, beforeEpoch.value.tvNsec)

        val beforePlus = beforeEpoch.checkedAdd(Duration.fromMillis(250uL))
        assertNotNull(beforePlus)
        assertEquals(Duration.fromMillis(250uL), beforePlus.durationSince(beforeEpoch).unwrap())

        val reverseErr = beforeEpoch.durationSince(beforePlus)
        assertTrue(reverseErr is Result.Err)
        assertEquals(Duration.fromMillis(250uL), reverseErr.errValue().duration())

        val gapToEpoch = SystemTime.UNIX_EPOCH.durationSince(beforePlus).unwrap()
        assertEquals(Duration.fromMillis(4750uL), gapToEpoch)
    }

    @Test
    fun rcWeakUniqueRcLifecycle() {
        val rc1 = Rc.new(123)
        assertEquals(Usize.ONE, Rc.strongCount(rc1))
        assertEquals(Usize.ZERO, Rc.weakCount(rc1))
        assertTrue(Rc.isUnique(rc1))

        val weak1 = Rc.downgrade(rc1)
        assertEquals(Usize.ONE, Rc.weakCount(rc1))
        assertFalse(Rc.isUnique(rc1))

        val upgraded = weak1.upgrade()
        assertNotNull(upgraded)
        assertEquals(123, upgraded.deref())
        assertEquals(2.toUsize(), Rc.strongCount(rc1))
        upgraded.drop()
        assertEquals(Usize.ONE, Rc.strongCount(rc1))

        val rc2 = rc1.clone()
        assertEquals(2.toUsize(), Rc.strongCount(rc1))
        assertTrue(Rc.tryUnwrap(rc2) is Result.Err)
        rc1.drop()
        assertEquals(Usize.ONE, Rc.strongCount(rc2))
        val unwrapped = Rc.tryUnwrap(rc2)
        assertTrue(unwrapped is Result.Ok)
        assertEquals(123, unwrapped.unwrap())
        assertNull(weak1.upgrade())
        weak1.drop()

        // Rc.intoInner returns value only for last strong owner.
        val rInto = Rc.new(77)
        val rCopy = rInto.clone()
        assertNull(Rc.intoInner(rInto))
        assertEquals(77, Rc.intoInner(rCopy))

        // Rc.getMut & Rc.makeMut copy-on-write on shared CloneBox.
        val cowA = Rc.new(TestCloneBox(10))
        val cowB = cowA.clone()
        assertNull(Rc.getMut(cowA))
        Rc.makeMut(cowB).value = 99
        assertEquals(10, cowA.deref().value)
        assertEquals(99, cowB.deref().value)
        assertNotNull(Rc.getMut(cowA))
        assertNotNull(Rc.getMut(cowB))
        cowA.drop()
        cowB.drop()

        // Rc.newUninit + assumeInit and UniqueRc -> Rc.
        val uninitRc = Rc.newUninit<Int>()
        uninitRc.deref().write(55)
        val initRc = uninitRc.assumeInit()
        assertEquals(55, initRc.deref())
        initRc.drop()

        val u = UniqueRc.new(10)
        val uWeak = UniqueRc.downgrade(u)
        assertNull(uWeak.upgrade())
        val uMapped = UniqueRc.map(u, { x -> x + 7 })
        assertNull(uWeak.upgrade())
        val uMappedWeak = UniqueRc.downgrade(uMapped)
        assertNull(uMappedWeak.upgrade())
        val convertedRc = UniqueRc.intoRc(uMapped)
        assertEquals(17, convertedRc.deref())
        val uUp = uMappedWeak.upgrade()
        assertNotNull(uUp)
        assertEquals(17, uUp.deref())
        uUp.drop()
        uMappedWeak.drop()
        uWeak.drop()
        convertedRc.drop()

        // Rc.newCyclic creates self-referential weak handle.
        var weakDuringCtor = true
        val cyclic =
            Rc.newCyclic { weak ->
                weakDuringCtor = weak.upgrade() == null
                CyclicRcNode("node", weak)
            }
        assertTrue(weakDuringCtor)
        val cyclicUp = cyclic.deref().selfWeak.upgrade()
        assertNotNull(cyclicUp)
        assertEquals("node", cyclicUp.deref().label)
        cyclicUp.drop()
        cyclic.drop()
    }

    @Test
    fun arcWeakUniqueArcLifecycle() {
        val arc1 = Arc.new(256)
        assertEquals(Usize.ONE, Arc.strongCount(arc1))
        assertEquals(Usize.ZERO, Arc.weakCount(arc1))

        val weak1 = Arc.downgrade(arc1)
        assertEquals(Usize.ONE, Arc.weakCount(arc1))
        val up = weak1.upgrade()
        assertNotNull(up)
        assertEquals(256, up.deref())
        assertEquals(2.toUsize(), Arc.strongCount(arc1))
        up.drop()

        val arc2 = arc1.clone()
        assertEquals(2.toUsize(), Arc.strongCount(arc1))
        assertTrue(Arc.tryUnwrap(arc2) is Result.Err)
        arc1.drop()
        assertEquals(256, Arc.tryUnwrap(arc2).unwrap())
        assertNull(weak1.upgrade())
        weak1.drop()

        val aInto = Arc.new(88)
        val aCopy = aInto.clone()
        assertNull(Arc.intoInner(aInto))
        assertEquals(88, Arc.intoInner(aCopy))

        val cowA = Arc.new(TestCloneBox(5))
        val cowB = cowA.clone()
        assertNull(Arc.getMut(cowA))
        Arc.makeMut(cowB).value = 44
        assertEquals(5, cowA.deref().value)
        assertEquals(44, cowB.deref().value)
        cowA.drop()
        cowB.drop()

        val uninitArc = Arc.newUninit<Int>()
        uninitArc.deref().write(33)
        val initArc = uninitArc.assumeInit()
        assertEquals(33, initArc.deref())
        initArc.drop()

        val ua = UniqueArc.new(12)
        val uaWeak = UniqueArc.downgrade(ua)
        assertNull(uaWeak.upgrade())
        val uaMapped = UniqueArc.map(ua, { x -> x * 2 })
        assertNull(uaWeak.upgrade())
        val uaMappedWeak = UniqueArc.downgrade(uaMapped)
        assertNull(uaMappedWeak.upgrade())
        val convertedArc = UniqueArc.intoArc(uaMapped)
        assertEquals(24, convertedArc.deref())
        val uaUp = uaMappedWeak.upgrade()
        assertNotNull(uaUp)
        assertEquals(24, uaUp.deref())
        uaUp.drop()
        uaMappedWeak.drop()
        uaWeak.drop()
        convertedArc.drop()

        var weakDuringCtor = true
        val cyclic =
            Arc.newCyclic { weak ->
                weakDuringCtor = weak.upgrade() == null
                CyclicArcNode("arc-node", weak)
            }
        assertTrue(weakDuringCtor)
        val cyclicUp = cyclic.deref().selfWeak.upgrade()
        assertNotNull(cyclicUp)
        assertEquals("arc-node", cyclicUp.deref().label)
        cyclicUp.drop()
        cyclic.drop()
    }

    @Test
    fun nonpoisonMutexRwLockCondvarOperations() {
        val m = NonpoisonMutex.new(10)
        assertEquals(10, m.getCloned())
        m.set(20)
        assertEquals(20, m.replace(30))
        m.lock().use { guard ->
            assertEquals(30, guard.deref())
            val blocked = m.tryLock()
            assertTrue(blocked is Result.Err)
            assertEquals(WouldBlock(), blocked.errValue())
            guard.set(35)
        }
        assertEquals(35, m.getCloned())

        val structMutex = NonpoisonMutex.new(TestStruct(1, "init"))
        val guard = structMutex.lock()
        val mapped = NonpoisonMutexGuard.map(guard, { s -> s.a })
        assertEquals(1, mapped.deref())
        assertTrue(structMutex.tryLock() is Result.Err)
        mapped.drop()
        assertTrue(
            structMutex.tryLock().let { res ->
                if (res is Result.Ok) {
                    res.unwrap().drop()
                    true
                } else {
                    false
                }
            },
        )

        // Condvar single-threaded timed wait must time out cleanly and preserve lock ownership.
        val cvar = NonpoisonCondvar.new()
        val cGuard = m.lock()
        val waitRes = cvar.waitTimeout(cGuard, Duration.fromMillis(5uL))
        assertTrue(waitRes.timedOut())
        assertEquals(35, cGuard.deref())
        cGuard.drop()
        assertEquals(35, m.intoInner())

        // Nonpoison RwLock readers, writers, and write-to-read downgrade.
        val rw = NonpoisonRwLock.new(100)
        val r1 = rw.read()
        val r2 = rw.tryRead()
        assertTrue(r2 is Result.Ok)
        assertEquals(100, r1.deref())
        assertEquals(100, r2.unwrap().deref())
        assertTrue(rw.tryWrite() is Result.Err)
        r1.drop()
        r2.unwrap().drop()

        val w = rw.write()
        w.set(200)
        assertTrue(rw.tryRead() is Result.Err)
        val downgraded = NonpoisonRwLockWriteGuard.downgrade(w)
        assertEquals(200, downgraded.deref())
        val concurrentR = rw.tryRead()
        assertTrue(concurrentR is Result.Ok)
        assertEquals(200, concurrentR.unwrap().deref())
        concurrentR.unwrap().drop()
        downgraded.drop()
        assertEquals(200, rw.intoInner())
    }

    @Test
    fun poisonMutexRwLockCondvarOperations() {
        val pm = PoisonMutex.new(55)
        assertFalse(pm.isPoisoned())
        pm.lock().unwrap().use { g -> g.set(77) }
        assertFalse(pm.isPoisoned())

        assertFailsWith<IllegalStateException> {
            pm.lock().unwrap().use { g ->
                g.set(99)
                error("panic while holding PoisonMutex")
            }
        }
        assertTrue(pm.isPoisoned())

        val tryErr = pm.tryLock()
        assertTrue(tryErr is Result.Err)
        val tryLockErr = tryErr.errValue()
        assertTrue(tryLockErr is TryLockError.Poisoned)
        tryLockErr.value.intoInner().drop()

        val poisonedLockRes = pm.lock()
        assertTrue(poisonedLockRes is Result.Err)
        val poisonGuard = poisonedLockRes.errValue().intoInner()
        assertEquals(99, poisonGuard.deref())
        poisonGuard.drop()

        pm.clearPoison()
        assertFalse(pm.isPoisoned())
        assertEquals(99, pm.intoInner().unwrap())

        // Poison Condvar single-threaded timed wait (waitTimeout and waitTimeoutMs).
        val pm2 = PoisonMutex.new(12)
        val pcvar = PoisonCondvar.new()
        val pg = pm2.lock().unwrap()
        val waitRes = pcvar.waitTimeout(pg, Duration.fromMillis(5uL)).unwrap()
        assertTrue(waitRes.waitTimeoutResult.timedOut())
        val waitMsRes = pcvar.waitTimeoutMs(waitRes.guard, 5u).unwrap()
        assertFalse(waitMsRes.woken)
        waitMsRes.guard.drop()

        // Poison RwLock: reader panic does NOT poison; writer panic DOES poison.
        val prw = PoisonRwLock.new(10)
        assertFailsWith<IllegalStateException> {
            prw.read().unwrap().use {
                error("reader panic")
            }
        }
        assertFalse(prw.isPoisoned())

        assertFailsWith<IllegalStateException> {
            prw.write().unwrap().use { g ->
                g.set(22)
                error("writer panic")
            }
        }
        assertTrue(prw.isPoisoned())
        val readErr = prw.read()
        assertTrue(readErr is Result.Err)
        val recoveredRead = readErr.errValue().intoInner()
        assertEquals(22, recoveredRead.deref())
        recoveredRead.drop()

        val rwDowngrade = prw.write().errValue().intoInner()
        val downRead = PoisonRwLockWriteGuard.downgrade(rwDowngrade)
        assertEquals(22, downRead.deref())
        downRead.drop()

        prw.clearPoison()
        assertFalse(prw.isPoisoned())
        assertEquals(22, prw.intoInner().unwrap())
    }

    @Test
    fun onceOnceLockLazyLockBarrierReentrantLockAndThread() {
        var calls = 0
        val once = Once.new()
        assertFalse(once.isCompleted())
        once.callOnce { calls++ }
        once.callOnce { calls++ }
        assertTrue(once.isCompleted())
        assertEquals(1, calls)

        val poisonedOnce = Once.new()
        assertFailsWith<IllegalStateException> {
            poisonedOnce.callOnce { error("fail once") }
        }
        assertFalse(poisonedOnce.isCompleted())
        var forcedPoisonSeen = false
        poisonedOnce.callOnceForce { state ->
            forcedPoisonSeen = state.isPoisoned()
        }
        assertTrue(forcedPoisonSeen)
        assertTrue(poisonedOnce.isCompleted())

        val cell = OnceLock.new<Int>()
        assertNull(cell.get())
        assertTrue(cell.set(10) is Result.Ok)
        assertEquals(Result.Err(20), cell.set(20))
        assertEquals(Result.Err(OnceLockInsertError(10, 30)), cell.tryInsert(30))
        assertEquals(10, cell.get())
        assertEquals(10, cell.take())
        assertNull(cell.get())

        val errInit = cell.getOrTryInit { Result.Err<Int, String>("nope") }
        assertTrue(errInit is Result.Err)
        assertNull(cell.get())
        assertEquals(55, cell.getOrInit { 55 })
        assertEquals(55, cell.intoInner())

        var lazyRuns = 0
        val lazy =
            LazyLock.new {
                lazyRuns++
                88
            }
        assertNull(LazyLock.get(lazy))
        assertEquals(88, LazyLock.force(lazy))
        assertEquals(1, lazyRuns)
        assertEquals(88, lazy.deref())
        assertEquals(88, LazyLock.get(lazy))
        assertEquals(88, LazyLock.intoInner(lazy).unwrap())

        val singleBarrier = Barrier.new(Usize.ONE)
        assertTrue(singleBarrier.wait().isLeader())
        assertTrue(singleBarrier.wait().isLeader())

        val rl = ReentrantLock.new(TestStruct(3, "ok"))
        rl.lock().use { g1 ->
            assertEquals(3, g1.deref().a)
            val g2 = rl.tryLock()
            assertNotNull(g2)
            g2.use { nested ->
                nested.deref().a = 9
            }
            assertEquals(9, g1.deref().a)
        }
        assertEquals(9, rl.intoInner().a)

        val tidA = ThreadId.new()
        val tidB = ThreadId.new()
        assertNotEquals(tidA, tidB)
        assertEquals(currentId(), currentId())
        assertFalse(panicking())
        yieldNow()
        sleep(Duration.fromMillis(2uL))
    }

    @Test
    fun futurePollContextAndWakerRoundTrip() {
        val waker = Waker.noop()
        val cx = Context.fromWaker(waker)
        val fut = CountdownFuture(remaining = 1)
        val pinned = Pin.new(fut)

        val p1 = pinned.poll(cx)
        assertTrue(p1.isPending())
        assertEquals(1, fut.wakeCalls)

        val p2 = pinned.poll(cx)
        assertTrue(p2.isReady())
        assertEquals(Poll.Ready(42), p2)
    }
}
