package io.github.kotlinmania.rustlang.core.array

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.array.iter.IntoIter
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.toUsize

public interface SpecArrayClone<T : SpecArrayClone<T>> : Clone<T> {
    public fun clone(array: List<T>, n: Usize = array.size.toUsize()): List<T>
}

public interface SpecNextChunk<T, SelfType : SpecNextChunk<T, SelfType>> : Iterator<SelfType, T> {
    public fun specNextChunk(): Result<List<T>, IntoIter<T>>
}

public interface SpecNextChunkBack<T, SelfType : SpecNextChunkBack<T, SelfType>> : DoubleEndedIterator<SelfType, T> {
    public fun specNextChunkBack(): Result<List<T>, IntoIter<T>>
}
