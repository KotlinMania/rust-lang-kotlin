// rust-kotlin: manual
package io.github.kotlinmania.rustlang.std

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.io.error.ErrorKind
import io.github.kotlinmania.rustlang.core.str.fromUtf8
import io.github.kotlinmania.rustlang.std.ffi.OsStr
import io.github.kotlinmania.rustlang.std.path.Path
import io.github.kotlinmania.rustlang.std.process.Command
import io.github.kotlinmania.rustlang.std.thread.builder.Builder
import io.github.kotlinmania.rustlang.std.thread.current.currentId
import io.github.kotlinmania.rustlang.std.thread.functions.spawn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

class StdProcessAndThreadSpawnTest {
    @Test
    fun threadBuilderAndSpawnExecuteOnDistinctThreadWhenSupported() {
        val callerId = currentId()
        val res =
            Builder
                .new()
                .name("km-worker")
                .stackSize(Usize.ZERO)
                .spawn { currentId() }
        when (res) {
            is RustResult.Ok<*, *> -> {
                val handle = res.okValue()
                assertEquals("km-worker", handle.thread().name())
                val spawnedId = handle.join().unwrap()
                assertTrue(handle.isFinished())
                assertNotEquals(callerId, spawnedId)
                assertNotEquals(handle.thread().id(), callerId)

                val direct = spawn { 40 + 2 }.join().unwrap()
                assertEquals(42, direct)
            }
            is RustResult.Err<*, *> -> {
                assertEquals(ErrorKind.Unsupported, res.errValue().kind())
            }
        }
    }

    @Test
    fun commandBuilderAndOutputCaptureWhenSupported() {
        val cmd =
            Command
                .new(Path.new("/bin/echo"))
                .arg(OsStr.new("hello-process"))
                .env("KM_PROCESS_TEST_KEY", "ok")
                .envRemove("KM_PROCESS_UNUSED_KEY")
        assertEquals("/bin/echo", cmd.getProgram())
        assertEquals(listOf("hello-process"), cmd.getArgs())
        assertNull(cmd.getCurrentDir())

        when (val outRes = cmd.output()) {
            is RustResult.Ok<*, *> -> {
                val out = outRes.okValue()
                assertTrue(out.status.success())
                assertEquals(0, out.status.code())
                assertEquals("hello-process", fromUtf8(out.stdout).unwrap().trim())
                assertTrue(out.stderr.isEmpty())
            }
            is RustResult.Err<*, *> -> {
                val err = outRes.errValue()
                assertTrue(err.rawOsError() != null || err.kind() == ErrorKind.Unsupported)
            }
        }

        val missing = Command.new("/kotlinmania_nonexistent_program_20261206").status()
        assertTrue(missing.isErr())
    }
}
