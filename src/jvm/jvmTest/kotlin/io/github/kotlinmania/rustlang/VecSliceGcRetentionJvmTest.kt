package io.github.kotlinmania.rustlang

import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.toUsize
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalUnsignedTypes::class)
class VecSliceGcRetentionJvmTest {
    @Test
    fun asSliceAndSubListRetainVecBufferAcrossGc() {
        val heldSlices = mutableListOf<List<UByte>>()
        val heldMutSlices = mutableListOf<MutableList<UByte>>()
        for (i in 0 until 64) {
            val expected = List(64) { idx -> ((i + idx) and 0xFF).toUByte() }
            val v1 = Vec.from(expected, PrimitiveLayouts.U8)
            heldSlices += v1.asSlice().subList(4, 60)

            val v2 = Vec.from(expected, PrimitiveLayouts.U8)
            heldMutSlices += v2.asMutSlice().subList(4, 60)
        }
        repeat(4) {
            System.gc()
            Thread.sleep(25)
            // Allocate and drop fresh Vecs so any prematurely freed addresses get reused/overwritten.
            val scratch = Vec.fromElem(0xA5u.toUByte(), 64u.toUsize(), PrimitiveLayouts.U8)
            scratch.drop()
        }
        for (i in 0 until 64) {
            val expectedSub = List(56) { off -> ((i + 4 + off) and 0xFF).toUByte() }
            assertEquals(expectedSub, heldSlices[i], "GC freed Vec backing slice at $i")
            assertEquals(expectedSub, heldMutSlices[i], "GC freed Vec backing mut slice at $i")
        }
    }
}
