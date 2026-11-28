// port-lint: tests coretests/tests/lazy.rs
package io.github.kotlinmania.rustlang.core.cell

import io.github.kotlinmania.rustlang.core.cell.lazy.LazyCell
import io.github.kotlinmania.rustlang.core.cell.once.OnceCell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class MutableCounterBox(
    var count: Int,
)

class LazyTest {
    @Test
    fun onceCell() {
        val c = OnceCell.new<Int>()
        assertNull(c.get())
        c.getOrInit { 92 }
        assertEquals(92, c.get())

        c.getOrInit { error("Kaboom!") }
        assertEquals(92, c.get())
    }

    @Test
    fun onceCellGetMut() {
        val c = OnceCell.new<MutableCounterBox>()
        assertNull(c.getMut())
        c.set(MutableCounterBox(90)).unwrap()
        c.getMut()!!.count += 2
        assertEquals(92, c.getMut()?.count)
    }

    // Automatic scope-exit destructor tracking on OnceCell relies on deterministic Rust Drop without GC.

    @Test
    fun unsyncOnceCellDropEmpty() {
        val x = OnceCell.new<String>()
        assertNull(x.intoInner())
    }

    @Test
    fun cloneCell() {
        val s = OnceCell.new<String>()
        val emptyClone = s.clone()
        assertNull(emptyClone.get())

        s.set("hello").unwrap()
        val initializedClone = s.clone()
        assertEquals("hello", initializedClone.get())
    }

    @Test
    fun fromImpl() {
        assertEquals("value", OnceCell.from("value").get())
        assertFalse(OnceCell.from("foo").get() == "bar")
    }

    @Test
    fun partialeqImpl() {
        assertTrue(OnceCell.from("value").eq(OnceCell.from("value")))
        assertFalse(OnceCell.from("foo").eq(OnceCell.from("bar")))

        assertTrue(OnceCell.new<String>().eq(OnceCell.new()))
        assertFalse(OnceCell.new<String>().eq(OnceCell.from("value")))
    }

    @Test
    fun intoInner() {
        val emptyCell = OnceCell.new<String>()
        assertNull(emptyCell.intoInner())
        val filledCell = OnceCell.new<String>()
        filledCell.set("hello").unwrap()
        assertEquals("hello", filledCell.intoInner())
    }

    @Test
    fun lazyNew() {
        val called = Cell.new(0)
        val x =
            LazyCell.new {
                called.set(called.get() + 1)
                92
            }

        assertEquals(0, called.get())

        val first = LazyCell.force(x) - 30
        assertEquals(62, first)
        assertEquals(1, called.get())

        val second = LazyCell.force(x) - 30
        assertEquals(62, second)
        assertEquals(1, called.get())
    }

    @Test
    fun lazyTypeInference() {
        val unitLazy = LazyCell.new { Unit }
        assertEquals(Unit, LazyCell.force(unitLazy))
    }

    @Test
    fun lazyForceMutPanic() {
        val lazy = LazyCell.new<String> { error("init failure") }
        assertFailsWith<IllegalStateException> {
            LazyCell.forceMut(lazy)
        }
        val secondErr =
            assertFailsWith<IllegalStateException> {
                LazyCell.force(lazy)
            }
        assertTrue(secondErr.message?.contains("LazyCell instance has previously been poisoned") == true)
    }

    @Test
    fun lazyForceMut() {
        val lazy = LazyCell.new { StringBuilder("abc") }
        LazyCell.forceMut(lazy)
        val p = LazyCell.forceMut(lazy)
        p.clear()
        assertEquals("", LazyCell.forceMut(lazy).toString())
    }

    @Test
    fun aliasingInGet() {
        val x = OnceCell.new<Int>()
        x.set(42).unwrap()
        val atX = x.get()
        val rejected = x.set(27)
        assertTrue(rejected.isErr())
        assertEquals(42, atX)
    }

    @Test
    fun reentrantInit() {
        val x = OnceCell.new<Int>()
        val err =
            assertFailsWith<IllegalStateException> {
                x.getOrInit {
                    x.getOrInit { 92 }
                    62
                }
            }
        assertTrue(err.message?.contains("reentrant init") == true)
    }

    // Lifetime drop-check verification is a compile-time Rust borrow-checker invariant.
}
