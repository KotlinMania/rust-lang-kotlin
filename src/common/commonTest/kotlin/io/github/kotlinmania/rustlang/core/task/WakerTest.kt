// port-lint: tests coretests/tests/waker.rs
package io.github.kotlinmania.rustlang.core.task

import io.github.kotlinmania.rustlang.core.future.future.Future
import io.github.kotlinmania.rustlang.core.pin.Pin
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.task.poll.Poll
import io.github.kotlinmania.rustlang.core.task.wake.Context
import io.github.kotlinmania.rustlang.core.task.wake.RawWaker
import io.github.kotlinmania.rustlang.core.task.wake.RawWakerVTable
import io.github.kotlinmania.rustlang.core.task.wake.Waker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

private class ReadyOnceFuture<T>(
    private val value: T,
) : Future<T> {
    override fun poll(cx: Context): Poll<T> = Poll.Ready(value)
}

class WakerTest {
    @Test
    fun testWakerGetters() {
        var wakerVtable: RawWakerVTable? = null
        val table =
            RawWakerVTable.new(
                { data -> RawWaker.new(ConstPtr(data.rawAddress + 1L), checkNotNull(wakerVtable)) },
                {},
                {},
                {},
            )
        wakerVtable = table

        val rawWaker = RawWaker.new(ConstPtr(42L), table)
        val waker = Waker.fromRaw(rawWaker)
        assertEquals(42L, waker.data().rawAddress)
        assertSame(table, waker.vtable())

        val waker2 = waker.clone()
        assertEquals(43L, waker2.data().rawAddress)
        assertSame(table, waker2.vtable())

        waker2.drop()
        waker.drop()
    }

    @Test
    fun testConstWaker() {
        var nopVtable: RawWakerVTable? = null
        val table =
            RawWakerVTable.new(
                { RawWaker.new(ConstPtr(0L), checkNotNull(nopVtable)) },
                {},
                {},
                {},
            )
        nopVtable = table
        val nopWaker = Waker.fromRaw(RawWaker.new(ConstPtr(0L), table))
        val nopContext = Context.fromWaker(nopWaker)

        val future = ReadyOnceFuture(1)
        val derefFuture = Pin.new(future).asMut().deref()
        val polled = derefFuture.poll(nopContext)
        assertEquals(Poll.Ready(1), polled)
        nopWaker.drop()
    }
}
