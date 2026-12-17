// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.std

import io.github.kotlinmania.rustlang.alloc.io.read.Read
import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.io.error.Error
import io.github.kotlinmania.rustlang.core.io.error.ErrorKind
import io.github.kotlinmania.rustlang.core.io.error.Result
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSliceMut
import io.github.kotlinmania.rustlang.core.iter.traits.collect.Extend
import io.github.kotlinmania.rustlang.core.iter.traits.collect.IntoIterator
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.option.expect
import io.github.kotlinmania.rustlang.core.toUsize
import io.github.kotlinmania.rustlang.std.env.VarError
import io.github.kotlinmania.rustlang.std.env.varOs
import io.github.kotlinmania.rustlang.std.env.varStr
import io.github.kotlinmania.rustlang.std.ffi.OsStr
import io.github.kotlinmania.rustlang.std.ffi.OsString
import io.github.kotlinmania.rustlang.std.fs.read
import io.github.kotlinmania.rustlang.std.fs.readToString
import io.github.kotlinmania.rustlang.std.path.Path
import io.github.kotlinmania.rustlang.std.path.PathBuf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator as RustIterator
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

private class ChunkedMemoryReader(
    private val data: List<UByte>,
    private val maxChunk: Int,
    private val interruptOnce: Boolean = false,
) : Read<ChunkedMemoryReader> {
    private var offset: Int = 0
    private var interrupted: Boolean = false

    override fun read(buf: MutableList<UByte>): Result<Usize> {
        if (interruptOnce && !interrupted) {
            interrupted = true
            return RustResult.Err(Error.from(ErrorKind.Interrupted))
        }
        if (offset >= data.size || buf.isEmpty()) {
            return RustResult.Ok(Usize.ZERO)
        }
        val toRead = minOf(maxChunk, buf.size, data.size - offset)
        for (i in 0 until toRead) {
            buf[i] = data[offset + i]
        }
        offset += toRead
        return RustResult.Ok(toRead.toUsize())
    }
}

private class ListAppender<A> : Extend<A> {
    val items: MutableList<A> = mutableListOf()

    override fun <IntoIter : RustIterator<IntoIter, A>, I : IntoIterator<A, IntoIter>> extend(iter: I) {
        val it = iter.intoIter()
        while (true) {
            val next = it.next() ?: break
            items.add(next)
        }
    }
}

private class SimpleRustIter<A>(
    private val source: List<A>,
) : RustIterator<SimpleRustIter<A>, A>,
    IntoIterator<A, SimpleRustIter<A>> {
    private var idx = 0
    override fun next(): A? = if (idx < source.size) source[idx++] else null
    override fun intoIter(): SimpleRustIter<A> = this
}

class StdPathEnvFsAndIoReadTest {
    @Test
    fun errorFromRawOsErrorPreservesCode() {
        val err = Error.fromRawOsError(2)
        assertEquals(2, err.rawOsError())
    }

    @Test
    fun readDefaultMethodsHandleChunksInterruptsAndEof() {
        val payload = "hello-rust-kotlin".encodeToByteArray().map { it.toUByte() }
        val reader = ChunkedMemoryReader(payload, maxChunk = 4, interruptOnce = true)
        val out = Vec.new(PrimitiveLayouts.U8)
        val n = reader.readToEnd(out).unwrap()
        assertEquals(payload.size.toUsize(), n)
        assertEquals(payload, out.asSlice())
        out.drop()

        val strReader = ChunkedMemoryReader(payload, maxChunk = 5, interruptOnce = true)
        val sb = RustAllocString()
        val strBytes = strReader.readToString(sb).unwrap()
        assertEquals(payload.size.toUsize(), strBytes)
        assertEquals("hello-rust-kotlin", sb.asStr())
        sb.drop()

        val invalidUtf8Reader = ChunkedMemoryReader(listOf(0xFFu.toUByte(), 0xFEu.toUByte()), maxChunk = 2)
        val invalidBuf = RustAllocString()
        val invalidRes = invalidUtf8Reader.readToString(invalidBuf)
        assertTrue(invalidRes.isErr())
        assertEquals(ErrorKind.InvalidData, invalidRes.unwrapErr().kind())
        invalidBuf.drop()

        val exactReader = ChunkedMemoryReader(payload, maxChunk = 3, interruptOnce = true)
        val exactBuf = MutableList(payload.size) { 0u.toUByte() }
        assertTrue(exactReader.readExact(exactBuf).isOk())
        assertEquals(payload, exactBuf)

        val shortReader = ChunkedMemoryReader(listOf(1u.toUByte(), 2u.toUByte()), maxChunk = 2)
        val tooBig = MutableList(5) { 0u.toUByte() }
        val eofErr = shortReader.readExact(tooBig)
        assertTrue(eofErr.isErr())
        assertEquals(ErrorKind.UnexpectedEof, eofErr.unwrapErr().kind())

        val vectoredReader = ChunkedMemoryReader(payload, maxChunk = 10)
        val s1 = mutableListOf<UByte>()
        val s2 = MutableList(4) { 0u.toUByte() }
        val slices = mutableListOf(IoSliceMut.new(s1), IoSliceMut.new(s2))
        val vectoredN = vectoredReader.readVectored(slices).unwrap()
        assertEquals(4.toUsize(), vectoredN)
    }

    @Test
    fun extendTraitSupportsExtendAndExtendOne() {
        val appender = ListAppender<Int>()
        appender.extendReserve(4.toUsize())
        appender.extend(SimpleRustIter(listOf(1, 2)))
        appender.extendOne(3)
        assertEquals(listOf(1, 2, 3), appender.items)
    }

    @Test
    fun osStrAndOsStringConversions() {
        val osStr = OsStr.new("SystemVersion")
        assertEquals("SystemVersion", osStr.toStr())
        assertEquals(13.toUsize(), osStr.len())
        assertFalse(osStr.isEmpty())
        assertTrue(osStr.isAscii())

        val owned = OsString.from("alpha")
        owned.push("-beta")
        assertEquals("alpha-beta", owned.intoString().unwrap())
        val ownedVec = owned.intoVec()
        assertEquals("alpha-beta".encodeToByteArray().map { it.toUByte() }, ownedVec.asSlice())
        assertEquals("alpha-beta", OsString.fromVec(ownedVec).toStr())

        val bad = OsString.fromVec(listOf(0x61u.toUByte(), 0xFFu.toUByte()))
        assertNull(bad.toStr())
        assertTrue(bad.toStringLossy().startsWith("a"))
        assertTrue(bad.intoString().isErr())

        owned.clear()
        assertTrue(owned.isEmpty())
    }

    @Test
    fun pathAndPathBufBehavior() {
        fun acceptPath(p: Path): String = p.toStringLossy()

        val root = PathBuf.from("/")
        val plist = root.join("System/Library/CoreServices/SystemVersion.plist")
        assertTrue(plist.isAbsolute())
        assertEquals("/System/Library/CoreServices/SystemVersion.plist", acceptPath(plist))
        assertEquals("SystemVersion.plist", plist.fileName()?.toStr())
        assertEquals("SystemVersion", plist.fileStem()?.toStr())
        assertEquals("plist", plist.extension()?.toStr())
        assertEquals("/System/Library/CoreServices", plist.parent()?.toStr())

        val withExt = plist.withExtension("json")
        assertEquals("/System/Library/CoreServices/SystemVersion.json", withExt.toStr())
        val withName = plist.withFileName("PlatformVersion.plist")
        assertEquals("/System/Library/CoreServices/PlatformVersion.plist", withName.toStr())

        val rel = PathBuf.from("a/b")
        assertTrue(rel.isRelative())
        rel.push("c")
        assertEquals("a/b/c", rel.toStr())
        rel.push("/override")
        assertEquals("/override", rel.toStr())
        assertTrue(rel.pop())
        assertEquals("/", rel.toStr())
        assertFalse(rel.pop())

        val stripped = plist.stripPrefix("/System/Library").unwrap()
        assertEquals("CoreServices/SystemVersion.plist", stripped.toStr())
        assertFalse(plist.intoOsString().intoVec().isEmpty())
    }

    @Test
    fun nullableExpectAndEnvAndFsRead() {
        val present: String? = "ok"
        assertEquals("ok", present.expect("present"))
        val absent: String? = null
        assertFailsWith<RuntimeException> {
            absent.expect("missing value")
        }

        val missingKey = "KOTLINMANIA_NONEXISTENT_ENV_VAR_20261205"
        assertNull(varOs(missingKey))
        val strErr = varStr(missingKey)
        assertEquals(RustResult.Err<String, VarError>(VarError.NotPresent), strErr)

        val envPath = varOs("PATH") ?: varOs("HOME")
        if (envPath != null) {
            assertFalse(envPath.isEmpty())
        }

        val missingFile = read(Path.new("/kotlinmania_nonexistent_path_20261205"))
        assertTrue(missingFile.isErr())
        val err = missingFile.unwrapErr()
        assertTrue(err.rawOsError() != null || err.kind() == ErrorKind.Unsupported)

        val hosts = read("/etc/hosts")
        if (hosts.isOk()) {
            assertFalse(hosts.unwrap().isEmpty())
            assertTrue(readToString("/etc/hosts").isOk())
        }
    }
}
