// port-lint: tests std/tests/sync/lazy_lock.rs
package io.github.kotlinmania.rustlang.std.sync

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.cell.lazy.LazyCell
import io.github.kotlinmania.rustlang.core.sync.atomic.AtomicUsize
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchAdd
import io.github.kotlinmania.rustlang.core.sync.atomic.load
import io.github.kotlinmania.rustlang.core.sync.atomic.new
import io.github.kotlinmania.rustlang.std.sync.lazylock.LazyLock
import io.github.kotlinmania.rustlang.std.sync.lazylock.defaultLazyLockT
import io.github.kotlinmania.rustlang.std.sync.lazylock.deref
import io.github.kotlinmania.rustlang.std.sync.oncelock.OnceLock
import io.github.kotlinmania.rustlang.std.sync.poison.mutex.Mutex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private class LazyDefaultFoo(
    var value: UByte,
)

class LazyLockTest {
    @Test
    fun lazyDefault() {
        val called = AtomicUsize.new(Usize.ZERO)
        val lazy =
            LazyCell.new {
                called.fetchAdd(Usize.ONE, Ordering.SeqCst)
                Mutex.new(LazyDefaultFoo(42u))
            }

        assertEquals(Usize.ZERO, called.load(Ordering.SeqCst))

        LazyCell.force(lazy).lock().unwrap().use { guard ->
            assertEquals(42u.toUByte(), guard.deref().value)
        }
        assertEquals(Usize.ONE, called.load(Ordering.SeqCst))

        LazyCell.force(lazy).lock().unwrap().use { guard ->
            guard.deref().value = 21u
        }

        LazyCell.force(lazy).lock().unwrap().use { guard ->
            assertEquals(21u.toUByte(), guard.deref().value)
        }
        assertEquals(Usize.ONE, called.load(Ordering.SeqCst))
    }

    @Test
    fun constLazyDefault() {
        val x = defaultLazyLockT { 0u.toUByte() }
        val y = LazyCell.new { 0u.toUByte() }
        assertEquals(0u.toUByte(), x.deref())
        assertEquals(0u.toUByte(), LazyCell.force(y))
        x.drop()
    }

    @Test
    fun syncLazyNew() {
        val called = AtomicUsize.new(Usize.ZERO)
        val syncLazy =
            LazyLock.new {
                called.fetchAdd(Usize.ONE, Ordering.SeqCst)
                92
            }

        assertEquals(Usize.ZERO, called.load(Ordering.SeqCst))

        val first = syncLazy.deref() - 30
        assertEquals(62, first)
        assertEquals(Usize.ONE, called.load(Ordering.SeqCst))

        val second = syncLazy.deref() - 30
        assertEquals(62, second)
        assertEquals(Usize.ONE, called.load(Ordering.SeqCst))
        syncLazy.drop()
    }

    @Test
    fun syncLazyDefault() {
        val called = AtomicUsize.new(Usize.ZERO)
        val lazy =
            defaultLazyLockT {
                called.fetchAdd(Usize.ONE, Ordering.SeqCst)
                Mutex.new(LazyDefaultFoo(42u))
            }

        assertEquals(Usize.ZERO, called.load(Ordering.SeqCst))

        lazy.deref().lock().unwrap().use { guard ->
            assertEquals(42u.toUByte(), guard.deref().value)
        }
        assertEquals(Usize.ONE, called.load(Ordering.SeqCst))

        lazy.deref().lock().unwrap().use { guard ->
            guard.deref().value = 21u
        }

        lazy.deref().lock().unwrap().use { guard ->
            assertEquals(21u.toUByte(), guard.deref().value)
        }
        assertEquals(Usize.ONE, called.load(Ordering.SeqCst))
        lazy.drop()
    }

    @Test
    fun staticSyncLazyViaFn() {
        val storage = OnceLock.new<List<Int>>()

        fun xs(): List<Int> =
            storage.getOrInit {
                val out = mutableListOf<Int>()
                out.add(1)
                out.add(2)
                out.add(3)
                out
            }

        assertEquals(listOf(1, 2, 3), xs())
        assertEquals(listOf(1, 2, 3), xs())
        storage.drop()
    }

    @Test
    fun lazyTypeInference() {
        val cell = LazyCell.new { Unit }
        assertEquals(Unit, LazyCell.force(cell))
    }

    @Test
    fun lazyForceMut() {
        val lazy = LazyLock.new { StringBuilder("abc") }
        LazyLock.forceMut(lazy)
        val p = LazyLock.forceMut(lazy)
        p.clear()
        assertEquals("", LazyLock.forceMut(lazy).toString())
        lazy.drop()
    }

    @Test
    fun lazyPoisoning() {
        val x = LazyCell.new<String> { error("kaboom") }
        repeat(2) {
            assertFailsWith<IllegalStateException> {
                LazyCell.force(x).length
            }
        }
    }

    @Test
    fun lazyLockDerefPanic() {
        val lazy = LazyLock.new<String> { error("initialization failed") }
        assertFailsWith<IllegalStateException> {
            lazy.deref()
        }
        val second =
            assertFailsWith<IllegalStateException> {
                lazy.deref()
            }
        assertTrue(second.message?.contains("LazyLock instance has previously been poisoned") == true)
    }

    @Test
    fun lazyLockDerefMutPanic() {
        val lazy = LazyLock.new<String> { error("initialization failed") }
        assertFailsWith<IllegalStateException> {
            LazyLock.forceMut(lazy)
        }
        val second =
            assertFailsWith<IllegalStateException> {
                lazy.deref()
            }
        assertTrue(second.message?.contains("LazyLock instance has previously been poisoned") == true)
    }

    @Test
    fun lazyLockPreservesClosurePanicMessage() {
        val lazy = LazyLock.new<String> { error("custom panic message from closure") }
        val thrown =
            assertFailsWith<IllegalStateException> {
                lazy.deref()
            }
        assertTrue(thrown.message?.contains("custom panic message from closure") == true)
    }
}
