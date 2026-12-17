// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.slice

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.toUsize

public operator fun <T> List<T>.get(index: Usize): T = this[index.toIndex()]

public operator fun <T> MutableList<T>.set(index: Usize, value: T): T = this.set(index.toIndex(), value)

public operator fun String.get(index: Usize): Char = this[index.toIndex()]

public operator fun ByteArray.get(index: Usize): Byte = this[index.toIndex()]

public operator fun ByteArray.set(index: Usize, value: Byte) {
    this[index.toIndex()] = value
}

public fun ByteArray.len(): Usize = this.size.toUsize()

public operator fun UByteArray.get(index: Usize): UByte = this[index.toIndex()]

public operator fun UByteArray.set(index: Usize, value: UByte) {
    this[index.toIndex()] = value
}

public fun UByteArray.len(): Usize = this.size.toUsize()

public operator fun ShortArray.get(index: Usize): Short = this[index.toIndex()]

public operator fun ShortArray.set(index: Usize, value: Short) {
    this[index.toIndex()] = value
}

public fun ShortArray.len(): Usize = this.size.toUsize()

public operator fun UShortArray.get(index: Usize): UShort = this[index.toIndex()]

public operator fun UShortArray.set(index: Usize, value: UShort) {
    this[index.toIndex()] = value
}

public fun UShortArray.len(): Usize = this.size.toUsize()

public operator fun IntArray.get(index: Usize): Int = this[index.toIndex()]

public operator fun IntArray.set(index: Usize, value: Int) {
    this[index.toIndex()] = value
}

public fun IntArray.len(): Usize = this.size.toUsize()

public operator fun UIntArray.get(index: Usize): UInt = this[index.toIndex()]

public operator fun UIntArray.set(index: Usize, value: UInt) {
    this[index.toIndex()] = value
}

public fun UIntArray.len(): Usize = this.size.toUsize()

public operator fun LongArray.get(index: Usize): Long = this[index.toIndex()]

public operator fun LongArray.set(index: Usize, value: Long) {
    this[index.toIndex()] = value
}

public fun LongArray.len(): Usize = this.size.toUsize()

public operator fun ULongArray.get(index: Usize): ULong = this[index.toIndex()]

public operator fun ULongArray.set(index: Usize, value: ULong) {
    this[index.toIndex()] = value
}

public fun ULongArray.len(): Usize = this.size.toUsize()

public operator fun FloatArray.get(index: Usize): Float = this[index.toIndex()]

public operator fun FloatArray.set(index: Usize, value: Float) {
    this[index.toIndex()] = value
}

public fun FloatArray.len(): Usize = this.size.toUsize()

public operator fun DoubleArray.get(index: Usize): Double = this[index.toIndex()]

public operator fun DoubleArray.set(index: Usize, value: Double) {
    this[index.toIndex()] = value
}

public fun DoubleArray.len(): Usize = this.size.toUsize()

public operator fun BooleanArray.get(index: Usize): Boolean = this[index.toIndex()]

public operator fun BooleanArray.set(index: Usize, value: Boolean) {
    this[index.toIndex()] = value
}

public fun BooleanArray.len(): Usize = this.size.toUsize()

public operator fun CharArray.get(index: Usize): Char = this[index.toIndex()]

public operator fun CharArray.set(index: Usize, value: Char) {
    this[index.toIndex()] = value
}

public fun CharArray.len(): Usize = this.size.toUsize()
