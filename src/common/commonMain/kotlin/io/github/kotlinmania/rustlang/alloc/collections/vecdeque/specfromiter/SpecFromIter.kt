// port-lint: source collections/vec_deque/spec_from_iter.rs
package io.github.kotlinmania.rustlang.alloc.collections.vecdeque.specfromiter

import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.VecDeque
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.fromVecDequeTA
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.intoiter.IntoIter
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.fromIteratorFromIterVecT
import io.github.kotlinmania.rustlang.core.mem.TypeLayout

/**
 * Specialization trait used for `VecDeque.fromIter`
 */
public interface SpecFromIter<T, I, SelfType> {
    public fun specFromIter(iter: I): SelfType
}

public fun <T, I> specFromIterVecDequeT(
    iterator: I,
    typeLayoutT: TypeLayout<T>,
): VecDeque<T, Global> where I : Iterator<T> =
    fromVecDequeTA(fromIteratorFromIterVecT(Iterable { iterator }, typeLayoutT))

public fun <T> specFromIterVecDequeT(
    iterator: ArrayDeque<T>,
    typeLayoutT: TypeLayout<T>,
): VecDeque<T, Global> = fromVecDequeTA(Vec.from(iterator.toList(), typeLayoutT))

public fun <T> specFromIterVecDequeT(iterator: IntoIter<T, Global>): VecDeque<T, Global> = iterator.intoVecdeque()
