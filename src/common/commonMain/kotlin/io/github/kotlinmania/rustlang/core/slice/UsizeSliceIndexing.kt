// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core.slice

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.toUsize

public operator fun <T> List<T>.get(index: Usize): T = this[index.toIndex()]

public fun <T> List<T>.getOrNull(index: Usize): T? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun <T> MutableList<T>.set(index: Usize, value: T): T = this.set(index.toIndex(), value)

public operator fun <T> Array<T>.get(index: Usize): T = this[index.toIndex()]

public fun <T> Array<T>.getOrNull(index: Usize): T? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun <T> Array<T>.set(index: Usize, value: T) {
    this[index.toIndex()] = value
}

public fun <T> Array<T>.len(): Usize = this.size.toUsize()

public operator fun String.get(index: Usize): Char = this[index.toIndex()]

public operator fun ByteArray.get(index: Usize): Byte = this[index.toIndex()]

public fun ByteArray.getOrNull(index: Usize): Byte? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun ByteArray.set(index: Usize, value: Byte) {
    this[index.toIndex()] = value
}

public fun ByteArray.len(): Usize = this.size.toUsize()

public operator fun UByteArray.get(index: Usize): UByte = this[index.toIndex()]

public fun UByteArray.getOrNull(index: Usize): UByte? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun UByteArray.set(index: Usize, value: UByte) {
    this[index.toIndex()] = value
}

public fun UByteArray.len(): Usize = this.size.toUsize()

public operator fun ShortArray.get(index: Usize): Short = this[index.toIndex()]

public fun ShortArray.getOrNull(index: Usize): Short? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun ShortArray.set(index: Usize, value: Short) {
    this[index.toIndex()] = value
}

public fun ShortArray.len(): Usize = this.size.toUsize()

public operator fun UShortArray.get(index: Usize): UShort = this[index.toIndex()]

public fun UShortArray.getOrNull(index: Usize): UShort? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun UShortArray.set(index: Usize, value: UShort) {
    this[index.toIndex()] = value
}

public fun UShortArray.len(): Usize = this.size.toUsize()

public operator fun IntArray.get(index: Usize): Int = this[index.toIndex()]

public fun IntArray.getOrNull(index: Usize): Int? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun IntArray.set(index: Usize, value: Int) {
    this[index.toIndex()] = value
}

public fun IntArray.len(): Usize = this.size.toUsize()

public operator fun UIntArray.get(index: Usize): UInt = this[index.toIndex()]

public fun UIntArray.getOrNull(index: Usize): UInt? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun UIntArray.set(index: Usize, value: UInt) {
    this[index.toIndex()] = value
}

public fun UIntArray.len(): Usize = this.size.toUsize()

public operator fun LongArray.get(index: Usize): Long = this[index.toIndex()]

public fun LongArray.getOrNull(index: Usize): Long? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun LongArray.set(index: Usize, value: Long) {
    this[index.toIndex()] = value
}

public fun LongArray.len(): Usize = this.size.toUsize()

public operator fun ULongArray.get(index: Usize): ULong = this[index.toIndex()]

public fun ULongArray.getOrNull(index: Usize): ULong? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun ULongArray.set(index: Usize, value: ULong) {
    this[index.toIndex()] = value
}

public fun ULongArray.len(): Usize = this.size.toUsize()

public operator fun FloatArray.get(index: Usize): Float = this[index.toIndex()]

public fun FloatArray.getOrNull(index: Usize): Float? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun FloatArray.set(index: Usize, value: Float) {
    this[index.toIndex()] = value
}

public fun FloatArray.len(): Usize = this.size.toUsize()

public operator fun DoubleArray.get(index: Usize): Double = this[index.toIndex()]

public fun DoubleArray.getOrNull(index: Usize): Double? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun DoubleArray.set(index: Usize, value: Double) {
    this[index.toIndex()] = value
}

public fun DoubleArray.len(): Usize = this.size.toUsize()

public operator fun BooleanArray.get(index: Usize): Boolean = this[index.toIndex()]

public fun BooleanArray.getOrNull(index: Usize): Boolean? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun BooleanArray.set(index: Usize, value: Boolean) {
    this[index.toIndex()] = value
}

public fun BooleanArray.len(): Usize = this.size.toUsize()

public operator fun CharArray.get(index: Usize): Char = this[index.toIndex()]

public fun CharArray.getOrNull(index: Usize): Char? =
    if (index.toULong() < this.size.toULong()) this[index.toInt()] else null

public operator fun CharArray.set(index: Usize, value: Char) {
    this[index.toIndex()] = value
}

public fun CharArray.len(): Usize = this.size.toUsize()
