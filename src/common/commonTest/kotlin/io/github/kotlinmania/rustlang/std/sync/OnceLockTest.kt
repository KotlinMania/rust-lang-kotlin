// port-lint: tests std/tests/sync/once_lock.rs
package io.github.kotlinmania.rustlang.std.sync

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.sync.atomic.AtomicUsize
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchAdd
import io.github.kotlinmania.rustlang.core.sync.atomic.load
import io.github.kotlinmania.rustlang.core.sync.atomic.new
import io.github.kotlinmania.rustlang.std.sync.oncelock.OnceLock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class OnceLockIntBox(
    var value: Int,
)

private class OnceLockDropper(
    private val counter: AtomicUsize,
) : Drop {
    override fun drop() {
        counter.fetchAdd(Usize.ONE, Ordering.SeqCst)
    }
}

class OnceLockTest {
    @Test
    fun syncOnceCell() {
        val onceCell = OnceLock.new<Int>()
        assertNull(onceCell.get())

        onceCell.getOrInit { 92 }
        assertEquals(92, onceCell.get())

        onceCell.getOrInit { error("Kaboom!") }
        assertEquals(92, onceCell.get())
        onceCell.drop()
    }

    @Test
    fun syncOnceCellGetMut() {
        val c = OnceLock.new<OnceLockIntBox>()
        assertNull(c.getMut())
        c.set(OnceLockIntBox(90)).unwrap()
        c.getMut()!!.value += 2
        assertEquals(92, c.getMut()?.value)
        c.drop()
    }

    @Test
    fun syncOnceCellDrop() {
        val dropCnt = AtomicUsize.new(Usize.ZERO)
        val x = OnceLock.new<OnceLockDropper>()
        x.getOrInit { OnceLockDropper(dropCnt) }
        assertEquals(Usize.ZERO, dropCnt.load(Ordering.SeqCst))
        x.drop()
        assertEquals(Usize.ONE, dropCnt.load(Ordering.SeqCst))
    }

    @Test
    fun syncOnceCellDropEmpty() {
        val x = OnceLock.new<String>()
        x.drop()
    }

    @Test
    fun cloneLock() {
        val s = OnceLock.new<String>()
        val emptyClone = s.clone()
        assertNull(emptyClone.get())
        emptyClone.drop()

        s.set("hello").unwrap()
        val filledClone = s.clone()
        assertEquals("hello", filledClone.get())
        filledClone.drop()
        s.drop()
    }

    @Test
    fun getOrTryInit() {
        val cell = OnceLock.new<String>()
        assertNull(cell.get())

        assertFailsWith<IllegalStateException> {
            cell.getOrTryInit<Unit> { error("init panic") }
        }
        assertNull(cell.get())

        assertEquals(Result.Err<String, Unit>(Unit), cell.getOrTryInit { Result.Err(Unit) })

        assertEquals(Result.Ok<String, Unit>("hello"), cell.getOrTryInit { Result.Ok("hello") })
        assertEquals("hello", cell.get())
        cell.drop()
    }

    @Test
    fun fromImpl() {
        val a = OnceLock.from("value")
        val b = OnceLock.from("foo")
        assertEquals("value", a.get())
        assertFalse(b.get() == "bar")
        a.drop()
        b.drop()
    }

    @Test
    fun partialeqImpl() {
        val v1 = OnceLock.from("value")
        val v2 = OnceLock.from("value")
        val foo = OnceLock.from("foo")
        val bar = OnceLock.from("bar")
        val e1 = OnceLock.new<String>()
        val e2 = OnceLock.new<String>()
        val v3 = OnceLock.from("value")

        assertTrue(v1 == v2)
        assertTrue(foo != bar)
        assertTrue(e1 == e2)
        assertTrue(e1 != v3)

        v1.drop()
        v2.drop()
        foo.drop()
        bar.drop()
        e1.drop()
        e2.drop()
        v3.drop()
    }

    @Test
    fun intoInner() {
        val empty = OnceLock.new<String>()
        assertNull(empty.intoInner())

        val filled = OnceLock.new<String>()
        filled.set("hello").unwrap()
        assertEquals("hello", filled.intoInner())
    }

    @Test
    fun evalOncePattern() {
        val onceCell = OnceLock.new<List<Int>>()
        val fib =
            onceCell.getOrInit {
                val res = mutableListOf(1, 1)
                for (i in 0 until 10) {
                    res.add(res[i] + res[i + 1])
                }
                res
            }
        assertEquals(8, fib[5])
        onceCell.drop()
    }

    // Multithreaded reader/writer OnceLock race test is covered in jvmTest and nativeTest worker suites; dropck is a Rust lifetime check.
}
