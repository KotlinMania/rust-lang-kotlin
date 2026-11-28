// port-lint: tests coretests/tests/task.rs
package io.github.kotlinmania.rustlang.core.task

import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.task.poll.Poll
import io.github.kotlinmania.rustlang.core.task.wake.RawWaker
import io.github.kotlinmania.rustlang.core.task.wake.RawWakerVTable
import io.github.kotlinmania.rustlang.core.task.wake.Waker
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskTest {
    @Test
    fun pollConst() {
        val poll: Poll<Int> = Poll.Pending()
        val isReady: Boolean = poll.isReady()
        assertFalse(isReady)

        val isPending: Boolean = poll.isPending()
        assertTrue(isPending)

        val readyPoll: Poll<Int> = Poll.Ready(7)
        assertTrue(readyPoll.isReady())
        assertFalse(readyPoll.isPending())
    }

    @Test
    fun wakerConst() {
        var wakeByRefCalled = false
        var voidTable: RawWakerVTable? = null
        val table =
            RawWakerVTable.new(
                { RawWaker.new(ConstPtr(0L), checkNotNull(voidTable)) },
                {},
                { wakeByRefCalled = true },
                {},
            )
        voidTable = table
        val voidWaker = RawWaker.new(ConstPtr(0L), table)
        val waker = Waker.fromRaw(voidWaker)
        waker.wakeByRef()
        assertTrue(wakeByRefCalled)
        waker.drop()
    }
}
