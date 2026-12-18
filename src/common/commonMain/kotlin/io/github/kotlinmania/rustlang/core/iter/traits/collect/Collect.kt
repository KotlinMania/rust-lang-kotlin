// port-lint: source iter/traits/collect.rs
@file:Suppress("UNCHECKED_CAST", "PARAMETER_NAME_CHANGED_ON_OVERRIDE")

package io.github.kotlinmania.rustlang.core.iter.traits.collect

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.iter.adapters.map.asIterator
import io.github.kotlinmania.rustlang.core.iter.sources.once.once
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedLen
import io.github.kotlinmania.rustlang.core.mem.drop

// Specialize on `TrustedLen` and call `extendOneUnchecked` where
// applicable.
internal interface SpecExtend<I> {
    public fun extend(iter1: I)
}

/**
 * Conversion from an [Iterator].
 *
 * By implementing `FromIterator` for a type, you define how it will be
 * created from an iterator. This is common for types which describe a
 * collection of some kind.
 *
 * If you want to create a collection from the contents of an iterator, the
 * [Iterator.collect] method is preferred. However, when you need to
 * specify the container type, [FromIterator.fromIter] can be more
 * readable than using a turbofish (e.g. `<Vec<_ >>()`). See the
 * [Iterator.collect] documentation for more examples of its use.
 *
 * See also: [IntoIterator].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val fiveFives = List(5) { 5 }
 * val v = Vec.fromIter(fiveFives)
 * check(v == Vec.from(listOf(5, 5, 5, 5, 5)))
 * ```
 *
 * Using [Iterator.collect] to implicitly use `FromIterator`:
 *
 * ```kotlin
 * val fiveFives = List(5) { 5 }
 * val v: Vec<Int, Global> = Vec.from(fiveFives.toList())
 * check(v == Vec.from(listOf(5, 5, 5, 5, 5)))
 * ```
 *
 * Using [FromIterator.fromIter] as a more readable alternative to
 * [Iterator.collect]:
 *
 * ```kotlin
 * val first = (0 until 10).collect<VecDeque<Int>>()
 * val second = VecDeque.fromIter(0 until 10)
 * check(first == second)
 * ```
 *
 * Implementing `FromIterator` for your type:
 *
 * ```kotlin
 * // A sample collection, that's just a wrapper over Vec<T>
 * open class MyCollection(public var value: Vec<Int, Global>) {
 *     public var field0: Vec<Int, Global>
 *         get() = value
 *         set(v) {
 *             value = v
 *         }
 *
 *     // Let's give it some methods so we can create one and add things
 *     // to it.
 *     public open fun new(): MyCollection {
 *         return MyCollection(Vec.new())
 *     }
 *
 *     public open fun add(elem: Int) {
 *         this.value.push(elem)
 *     }
 *
 *     // and we'll implement FromIterator
 *     public open fun <I : Iterable<Int>> fromIter(iter: I): MyCollection {
 *         var c = MyCollection.new()
 *         for (i in iter) {
 *             c.add(i)
 *         }
 *         return c
 *     }
 * }
 * // Now we can make a new iterator...
 * val iter = (0 until 5).intoIter()
 * // ... and make a MyCollection out of it
 * val c = MyCollection.fromIter(iter)
 * check(c.first == Vec.from(listOf(0, 1, 2, 3, 4)))
 * // collect works too!
 * val iter1 = (0 until 5).intoIter()
 * val c1: MyCollection = iter1.collect()
 * check(c1.value == Vec.from(listOf(0, 1, 2, 3, 4)))
 * ```
 */
public interface FromIterator<T, SelfType> {
    /**
     * Creates a value from an iterator.
     *
     * See the [module-level documentation] for more.
     *
     * # Examples
     *
     * ```kotlin
     * val fiveFives = List(5) { 5 }
     * val v = Vec.fromIter(fiveFives)
     * check(v == Vec.from(listOf(5, 5, 5, 5, 5)))
     * ```
     */
    public fun <IntoIter, I : IntoIterator<T, IntoIter>> fromIter(iter: I): SelfType where IntoIter : Iterator<IntoIter, T>
}

/**
 * Conversion into an [Iterator].
 *
 * By implementing `IntoIterator` for a type, you define how it will be
 * converted to an iterator. This is common for types which describe a
 * collection of some kind.
 *
 * One benefit of implementing `IntoIterator` is that your type will [work
 * with Rust's `for` loop syntax](iter#for-loops-and-intoiterator).
 *
 * See also: [FromIterator].
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * val v = listOf(1, 2, 3)
 * var iter = v.intoIter()
 * check(1 == iter.next())
 * check(2 == iter.next())
 * check(3 == iter.next())
 * check(null == iter.next())
 * ```
 * Implementing `IntoIterator` for your type:
 *
 * ```kotlin
 * public typealias Item = Int
 *
 * internal fun doctestEntry() {
 *     // A sample collection, that's just a wrapper over Vec<T>
 *     open class MyCollection(public var value: Vec<Int, Global>) : Iterable<Int> {
 *         public var field0: Vec<Int, Global>
 *             get() = value
 *             set(v) {
 *                 value = v
 *             }
 *
 *         override fun iterator(): Iterator<Int> = this.intoIter().iterator()
 *
 *         // Let's give it some methods so we can create one and add things
 *         // to it.
 *         public open fun new(): MyCollection {
 *             return MyCollection(Vec.new())
 *         }
 *
 *         public open fun add(elem: Int) {
 *             this.value.push(elem)
 *         }
 *
 *         // and we'll implement IntoIterator
 *         public open fun intoIter(): ArrayDeque<Int> {
 *             return ArrayDeque(this.value.asSlice())
 *         }
 *     }
 *     // Now we can make a new collection...
 *     var c = MyCollection.new()
 *     // ... add some stuff to it ...
 *     c.add(0)
 *     c.add(1)
 *     c.add(2)
 *     // ... and then turn it into an Iterator:
 *     for ((i, n) in c.intoIter().mapIndexed { index, item -> Pair(index, item) }) {
 *         check(i.toInt() == n)
 *     }
 * }
 * ```
 *
 * It is common to use `IntoIterator` as a trait bound. This allows
 * the input collection type to change, so long as it is still an
 * iterator. Additional bounds can be specified by restricting on
 * `Item`:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 *
 * fun <T> collectAsStrings(collection: T): Vec<RustAllocString, Global> {
 *     return Vec.from(collection.map({ item -> RustAllocString.from("$item") }).toList())
 * }
 * ```
 */
public interface IntoIterator<Item, out IntoIter> {
    /**
     * Creates an iterator from a value.
     *
     * See the [module-level documentation] for more.
     *
     * # Examples
     *
     * ```kotlin
     * val v = listOf(1, 2, 3)
     * var iter = v.intoIter()
     * check(1 == iter.next())
     * check(2 == iter.next())
     * check(3 == iter.next())
     * check(null == iter.next())
     * ```
     */
    public fun intoIter(): IntoIter
}

/**
 * Extend a collection with the contents of an iterator.
 *
 * Iterators produce a series of values, and collections can also be thought
 * of as a series of values. The `Extend` trait bridges this gap, allowing you
 * to extend a collection by including the contents of that iterator. When
 * extending a collection with an already existing key, that entry is updated
 * or, in the case of collections that permit multiple entries with equal
 * keys, that entry is inserted.
 *
 * # Examples
 *
 * Basic usage:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 *
 * // You can extend a String with some chars:
 * var message = RustAllocString.from("The first three letters are: ")
 * message.extend(listOf('a', 'b', 'c'))
 * check("abc" == message[29 until 32])
 * ```
 *
 * Implementing `Extend`:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 *
 * // A sample collection, that's just a wrapper over Vec<T>
 * open class MyCollection(public var value: Vec<Int, Global>) : Extend<Int> {
 *     public var field0: Vec<Int, Global>
 *         get() = value
 *         set(v) {
 *             value = v
 *         }
 *
 *     // Let's give it some methods so we can create one and add things
 *     // to it.
 *     public open fun new(): MyCollection {
 *         return MyCollection(Vec.new())
 *     }
 *
 *     public open fun add(elem: Int) {
 *         this.value.push(elem)
 *     }
 *
 *     // since MyCollection has a list of i32s, we implement Extend for i32
 *     // This is a bit simpler with the concrete type signature: we can call
 *     // extend on anything which can be turned into an Iterator which gives
 *     // us i32s. Because we need i32s to put into MyCollection.
 *     public override fun <I : Iterable<Int>> extend(iter: I) {
 *         // The implementation is very straightforward: loop through the
 *         // iterator, and add() each element to ourselves.
 *         for (elem in iter) {
 *             this.add(elem)
 *         }
 *     }
 * }
 * var c = MyCollection.new()
 * c.add(5)
 * c.add(6)
 * c.add(7)
 * // let's extend our collection with three more numbers
 * c.extend(Vec.from(listOf(1, 2, 3)))
 * // we've added these elements onto the end
 * check("MyCollection([5, 6, 7, 1, 2, 3])" == RustAllocString.from("$c"))
 * ```
 */
public interface Extend<T> {
    /**
     * Extends a collection with the contents of an iterator.
     *
     * As this is the only required method for this trait, the [trait-level] docs
     * contain more details.
     *
     * [trait-level]: Extend
     *
     * # Examples
     *
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
     *
     * // You can extend a String with some chars:
     * var message = RustAllocString.from("abc")
     * message.extend(listOf('d', 'e', 'f').iter())
     * check("abcdef" == message)
     * ```
     */
    public fun <IntoIter, I : IntoIterator<T, IntoIter>> extend(iter: I) where IntoIter : Iterator<IntoIter, T>

    /**
     * Extends a collection with exactly one element.
     */
    public fun extendOne(item: T) {
        this.extend(once(item))
    }

    /**
     * Reserves capacity in a collection for the given number of additional elements.
     *
     * The default implementation does nothing.
     */
    public fun extendReserve(additional: Usize) {}

    /**
     * Extends a collection with one element, without checking there is enough capacity for it.
     *
     * # Safety
     *
     * **For callers:** This must only be called when we know the collection has enough capacity
     * to contain the new item, for example because we previously called `extendReserve`.
     *
     * **For implementors:** For a collection to unsafely rely on this method's safety precondition (that is,
     * invoke UB if they are violated), it must implement `extendReserve` correctly. In other words,
     * callers may assume that if they `extendReserve`ed enough space they can call this method.
     */
    public fun extendOneUnchecked(item: T) {
        this.extendOne(item)
    }
}

public fun <IntoIter, I : IntoIterator<Unit, IntoIter>> Unit.extend(iter: I) where IntoIter : Iterator<IntoIter, Unit> {
    iter.intoIter().forEach({ drop(it) })
}

public fun Unit.extendOne(item: Unit) {}

// the other implementations are below.

/**
 * This implementation turns an iterator of tuples into a tuple of types which implement
 * [Default] and [Extend].
 *
 * This is similar to [Iterator.unzip], but is also composable with other [FromIterator]
 * implementations:
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.core.result.Result
 *
 * val string = "1,2,123,4"
 * // Example given for a 2-tuple, but 1- through 12-tuples are supported
 * val (numbers: Vec, lengths: Vec) = when (val tryResult = string.split(',').map({ s -> s.parse().map({ n: UInt -> Pair(n, s.len()) }) }).collect<Result>()) { is Result.Ok -> tryResult.okValue(); is Result.Err -> return Result.Err(tryResult.errValue()) }
 * check(numbers.asSlice() == listOf(1, 2, 123, 4))
 * check(lengths.asSlice() == listOf(1, 1, 3, 1))
 * return Result.Ok(Unit)
 * ```
 */
public fun <IntoIter, T, ExtendT, Iter : IntoIterator<T, IntoIter>> fromIteratorFromIterExtendT(iter: Iter, defaultExtendTFn: () -> ExtendT): ExtendT where ExtendT : Default<ExtendT>, ExtendT : Extend<T>, IntoIter : Iterator<IntoIter, T> {
    val res = defaultExtendTFn()
    res.extend(iter.intoIter().map({ t -> t }).asIterator())
    return res
}

/**
 * An implementation of [`extend`](Extend.extend) that calls `extendOne` or
 * `extendOneUnchecked` for each element of the iterator.
 */
internal fun <IntoIter, ExtendT, I, T> defaultExtend(collection: ExtendT, iter: I) where ExtendT : Extend<T>, I : IntoIterator<T, IntoIter>, IntoIter : Iterator<IntoIter, T> {
    // Extracting these to separate functions avoid monomorphising the closures
    // for every iterator type.
    fun <ExtendT, T> extender(collection1: ExtendT): (T) -> Unit where ExtendT : Extend<T> = { item -> collection1.extendOne(item) }
    fun <ExtendT, T> uncheckedExtender(collection1: ExtendT): (T) -> Unit where ExtendT : Extend<T> {
        // SAFETY: we make sure that there is enough space at the callsite of
        // this function.
        return { item -> collection1.extendOneUnchecked(item) }
    }
    fun <ExtendT, I, T> ExtendT.extend(iter1: I) where ExtendT : Extend<T>, I : Iterator<I, T> {
        val (lowerBound, _) = iter1.sizeHint()
        if (lowerBound > Usize.ZERO) {
            this.extendReserve(lowerBound)
        }
        iter1.forEach(extender(this))
    }
    fun <ExtendT, I, T> ExtendT.extendI(iter1: I) where ExtendT : Extend<T>, I : TrustedLen, I : Iterator<I, T> {
        val (lowerBound, upperBound) = iter1.sizeHint()
        if (lowerBound > Usize.ZERO) {
            this.extendReserve(lowerBound)
        }
        if (upperBound == null) {
            // We cannot reserve more than `Usize.MAX` items, and this is likely to go out of memory anyway.
            iter1.forEach(extender(this))
        } else {
            // SAFETY: We reserve enough space for the `sizeHint`, and the iterator is
            // `TrustedLen` so its `sizeHint` is exact.
            iter1.forEach(uncheckedExtender(this))
        }
    }
    collection.extend(iter.intoIter())
}

public fun <IntoIter, A, B, ExA, ExB, Iter : IntoIterator<Pair<A, B>, IntoIter>> Pair<ExA, ExB>.extend(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, IntoIter : Iterator<IntoIter, Pair<A, B>> {
    defaultExtend(
        object : Extend<Pair<A, B>> {
            public override fun <IntoIter, I : IntoIterator<Pair<A, B>, IntoIter>> extend(iter1: I) where IntoIter : Iterator<IntoIter, Pair<A, B>> = this@extend.extend(iter1)
            public override fun extendOne(item: Pair<A, B>) = this@extend.extendOne(item)
            public override fun extendReserve(additional: Usize) = this@extend.extendReserve(additional)
            public override fun extendOneUnchecked(item: Pair<A, B>) = this@extend.extendOneUnchecked(item)
        },
        iter,
    )
}

public fun <A, B, ExA, ExB> Pair<ExA, ExB>.extendOne(item: Pair<A, B>) where ExA : Extend<A>, ExB : Extend<B> {
    this.first.extendOne(item.first)
    this.second.extendOne(item.second)
}

public fun <A, B, ExA, ExB> Pair<ExA, ExB>.extendReserve(additional: Usize) where ExA : Extend<A>, ExB : Extend<B> {
    this.first.extendReserve(additional)
    this.second.extendReserve(additional)
}

public fun <A, B, ExA, ExB> Pair<ExA, ExB>.extendOneUnchecked(item: Pair<A, B>) where ExA : Extend<A>, ExB : Extend<B> {
    run {
        this.first.extendOneUnchecked(item.first)
        this.second.extendOneUnchecked(item.second)
    }
}

public fun <IntoIter, A, B, ExA, ExB, Iter : IntoIterator<Pair<A, B>, IntoIter>> fromIteratorFromIterExAExB(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB): Pair<ExA, ExB> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, IntoIter : Iterator<IntoIter, Pair<A, B>> {
    val res = Pair(defaultExAFn(), defaultExBFn())
    res.extend(iter)
    return res
}

public fun <IntoIter, A, B, C, ExA, ExB, ExC, Iter : IntoIterator<Triple<A, B, C>, IntoIter>> Triple<ExA, ExB, ExC>.extend(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, IntoIter : Iterator<IntoIter, Triple<A, B, C>> {
    defaultExtend(
        object : Extend<Triple<A, B, C>> {
            public override fun <IntoIter, I : IntoIterator<Triple<A, B, C>, IntoIter>> extend(iter1: I) where IntoIter : Iterator<IntoIter, Triple<A, B, C>> = this@extend.extend(iter1)
            public override fun extendOne(item: Triple<A, B, C>) = this@extend.extendOne(item)
            public override fun extendReserve(additional: Usize) = this@extend.extendReserve(additional)
            public override fun extendOneUnchecked(item: Triple<A, B, C>) = this@extend.extendOneUnchecked(item)
        },
        iter,
    )
}

public fun <A, B, C, ExA, ExB, ExC> Triple<ExA, ExB, ExC>.extendOne(item: Triple<A, B, C>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C> {
    this.first.extendOne(item.first)
    this.second.extendOne(item.second)
    this.third.extendOne(item.third)
}

public fun <A, B, C, ExA, ExB, ExC> Triple<ExA, ExB, ExC>.extendReserve(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C> {
    this.first.extendReserve(additional)
    this.second.extendReserve(additional)
    this.third.extendReserve(additional)
}

public fun <A, B, C, ExA, ExB, ExC> Triple<ExA, ExB, ExC>.extendOneUnchecked(item: Triple<A, B, C>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C> {
    run {
        this.first.extendOneUnchecked(item.first)
        this.second.extendOneUnchecked(item.second)
        this.third.extendOneUnchecked(item.third)
    }
}

public fun <IntoIter, A, B, C, ExA, ExB, ExC, Iter : IntoIterator<Triple<A, B, C>, IntoIter>> fromIteratorFromIterExAExBExC(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC): Triple<ExA, ExB, ExC> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, IntoIter : Iterator<IntoIter, Triple<A, B, C>> {
    val res = Triple(defaultExAFn(), defaultExBFn(), defaultExCFn())
    res.extend(iter)
    return res
}

public fun <IntoIter, A, B, C, D, ExA, ExB, ExC, ExD, Iter : IntoIterator<List<Any?>, IntoIter>> List<Any?>.extend(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, IntoIter : Iterator<IntoIter, List<Any?>> {
    defaultExtend(
        object : Extend<List<Any?>> {
            public override fun <IntoIter, I : IntoIterator<List<Any?>, IntoIter>> extend(iter1: I) where IntoIter : Iterator<IntoIter, List<Any?>> = this@extend.extend<IntoIter, A, B, C, D, ExA, ExB, ExC, ExD, I>(iter1)
            public override fun extendOne(item: List<Any?>) = this@extend.extendOne<A, B, C, D, ExA, ExB, ExC, ExD>(item)
            public override fun extendReserve(additional: Usize) = this@extend.extendReserve<A, B, C, D, ExA, ExB, ExC, ExD>(additional)
            public override fun extendOneUnchecked(item: List<Any?>) = this@extend.extendOneUnchecked<A, B, C, D, ExA, ExB, ExC, ExD>(item)
        },
        iter,
    )
}

public fun <A, B, C, D, ExA, ExB, ExC, ExD> List<Any?>.extendOne(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D> {
    (this[0] as ExA).extendOne((item[0] as A))
    (this[1] as ExB).extendOne((item[1] as B))
    (this[2] as ExC).extendOne((item[2] as C))
    (this[3] as ExD).extendOne((item[3] as D))
}

public fun <A, B, C, D, ExA, ExB, ExC, ExD> List<Any?>.extendReserve(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D> {
    (this[0] as ExA).extendReserve(additional)
    (this[1] as ExB).extendReserve(additional)
    (this[2] as ExC).extendReserve(additional)
    (this[3] as ExD).extendReserve(additional)
}

public fun <A, B, C, D, ExA, ExB, ExC, ExD> List<Any?>.extendOneUnchecked(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D> {
    run {
        (this[0] as ExA).extendOneUnchecked((item[0] as A))
        (this[1] as ExB).extendOneUnchecked((item[1] as B))
        (this[2] as ExC).extendOneUnchecked((item[2] as C))
        (this[3] as ExD).extendOneUnchecked((item[3] as D))
    }
}

public fun <IntoIter, A, B, C, D, ExA, ExB, ExC, ExD, Iter : IntoIterator<List<Any?>, IntoIter>> fromIteratorFromIterExAExBExCExD(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC, defaultExDFn: () -> ExD): List<Any?> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, ExD : Default<ExD>, ExD : Extend<D>, IntoIter : Iterator<IntoIter, List<Any?>> {
    val res = listOf(defaultExAFn(), defaultExBFn(), defaultExCFn(), defaultExDFn())
    res.extend<IntoIter, A, B, C, D, ExA, ExB, ExC, ExD, Iter>(iter)
    return res
}

public fun <IntoIter, A, B, C, D, E, ExA, ExB, ExC, ExD, ExE, Iter : IntoIterator<List<Any?>, IntoIter>> List<Any?>.extendABCDE(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, IntoIter : Iterator<IntoIter, List<Any?>> {
    defaultExtend(
        object : Extend<List<Any?>> {
            public override fun <IntoIter, I : IntoIterator<List<Any?>, IntoIter>> extend(iter1: I) where IntoIter : Iterator<IntoIter, List<Any?>> = this@extendABCDE.extendABCDE<IntoIter, A, B, C, D, E, ExA, ExB, ExC, ExD, ExE, I>(iter1)
            public override fun extendOne(item: List<Any?>) = this@extendABCDE.extendOneABCDE<A, B, C, D, E, ExA, ExB, ExC, ExD, ExE>(item)
            public override fun extendReserve(additional: Usize) = this@extendABCDE.extendReserveABCDE<A, B, C, D, E, ExA, ExB, ExC, ExD, ExE>(additional)
            public override fun extendOneUnchecked(item: List<Any?>) = this@extendABCDE.extendOneUncheckedABCDE<A, B, C, D, E, ExA, ExB, ExC, ExD, ExE>(item)
        },
        iter,
    )
}

public fun <A, B, C, D, E, ExA, ExB, ExC, ExD, ExE> List<Any?>.extendOneABCDE(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E> {
    (this[0] as ExA).extendOne((item[0] as A))
    (this[1] as ExB).extendOne((item[1] as B))
    (this[2] as ExC).extendOne((item[2] as C))
    (this[3] as ExD).extendOne((item[3] as D))
    (this[4] as ExE).extendOne((item[4] as E))
}

public fun <A, B, C, D, E, ExA, ExB, ExC, ExD, ExE> List<Any?>.extendReserveABCDE(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E> {
    (this[0] as ExA).extendReserve(additional)
    (this[1] as ExB).extendReserve(additional)
    (this[2] as ExC).extendReserve(additional)
    (this[3] as ExD).extendReserve(additional)
    (this[4] as ExE).extendReserve(additional)
}

public fun <A, B, C, D, E, ExA, ExB, ExC, ExD, ExE> List<Any?>.extendOneUncheckedABCDE(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E> {
    run {
        (this[0] as ExA).extendOneUnchecked((item[0] as A))
        (this[1] as ExB).extendOneUnchecked((item[1] as B))
        (this[2] as ExC).extendOneUnchecked((item[2] as C))
        (this[3] as ExD).extendOneUnchecked((item[3] as D))
        (this[4] as ExE).extendOneUnchecked((item[4] as E))
    }
}

public fun <IntoIter, A, B, C, D, E, ExA, ExB, ExC, ExD, ExE, Iter : IntoIterator<List<Any?>, IntoIter>> fromIteratorFromIterExAExBExCExDExE(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC, defaultExDFn: () -> ExD, defaultExEFn: () -> ExE): List<Any?> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, ExD : Default<ExD>, ExD : Extend<D>, ExE : Default<ExE>, ExE : Extend<E>, IntoIter : Iterator<IntoIter, List<Any?>> {
    val res = listOf(defaultExAFn(), defaultExBFn(), defaultExCFn(), defaultExDFn(), defaultExEFn())
    res.extendABCDE<IntoIter, A, B, C, D, E, ExA, ExB, ExC, ExD, ExE, Iter>(iter)
    return res
}

public fun <IntoIter, A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF, Iter : IntoIterator<List<Any?>, IntoIter>> List<Any?>.extendABCDEF(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, IntoIter : Iterator<IntoIter, List<Any?>> {
    defaultExtend(
        object : Extend<List<Any?>> {
            public override fun <IntoIter, I : IntoIterator<List<Any?>, IntoIter>> extend(iter1: I) where IntoIter : Iterator<IntoIter, List<Any?>> = this@extendABCDEF.extendABCDEF<IntoIter, A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF, I>(iter1)
            public override fun extendOne(item: List<Any?>) = this@extendABCDEF.extendOneABCDEF<A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF>(item)
            public override fun extendReserve(additional: Usize) = this@extendABCDEF.extendReserveABCDEF<A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF>(additional)
            public override fun extendOneUnchecked(item: List<Any?>) = this@extendABCDEF.extendOneUncheckedABCDEF<A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF>(item)
        },
        iter,
    )
}

public fun <A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF> List<Any?>.extendOneABCDEF(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F> {
    (this[0] as ExA).extendOne((item[0] as A))
    (this[1] as ExB).extendOne((item[1] as B))
    (this[2] as ExC).extendOne((item[2] as C))
    (this[3] as ExD).extendOne((item[3] as D))
    (this[4] as ExE).extendOne((item[4] as E))
    (this[5] as ExF).extendOne((item[5] as F))
}

public fun <A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF> List<Any?>.extendReserveABCDEF(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F> {
    (this[0] as ExA).extendReserve(additional)
    (this[1] as ExB).extendReserve(additional)
    (this[2] as ExC).extendReserve(additional)
    (this[3] as ExD).extendReserve(additional)
    (this[4] as ExE).extendReserve(additional)
    (this[5] as ExF).extendReserve(additional)
}

public fun <A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF> List<Any?>.extendOneUncheckedABCDEF(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F> {
    run {
        (this[0] as ExA).extendOneUnchecked((item[0] as A))
        (this[1] as ExB).extendOneUnchecked((item[1] as B))
        (this[2] as ExC).extendOneUnchecked((item[2] as C))
        (this[3] as ExD).extendOneUnchecked((item[3] as D))
        (this[4] as ExE).extendOneUnchecked((item[4] as E))
        (this[5] as ExF).extendOneUnchecked((item[5] as F))
    }
}

public fun <IntoIter, A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF, Iter : IntoIterator<List<Any?>, IntoIter>> fromIteratorFromIterExAExBExCExDExEExF(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC, defaultExDFn: () -> ExD, defaultExEFn: () -> ExE, defaultExFFn: () -> ExF): List<Any?> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, ExD : Default<ExD>, ExD : Extend<D>, ExE : Default<ExE>, ExE : Extend<E>, ExF : Default<ExF>, ExF : Extend<F>, IntoIter : Iterator<IntoIter, List<Any?>> {
    val res = listOf(defaultExAFn(), defaultExBFn(), defaultExCFn(), defaultExDFn(), defaultExEFn(), defaultExFFn())
    res.extendABCDEF<IntoIter, A, B, C, D, E, F, ExA, ExB, ExC, ExD, ExE, ExF, Iter>(iter)
    return res
}

public fun <IntoIter, A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG, Iter : IntoIterator<List<Any?>, IntoIter>> List<Any?>.extendABCDEFG(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, IntoIter : Iterator<IntoIter, List<Any?>> {
    defaultExtend(
        object : Extend<List<Any?>> {
            public override fun <IntoIter, I : IntoIterator<List<Any?>, IntoIter>> extend(iter1: I) where IntoIter : Iterator<IntoIter, List<Any?>> = this@extendABCDEFG.extendABCDEFG<IntoIter, A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG, I>(iter1)
            public override fun extendOne(item: List<Any?>) = this@extendABCDEFG.extendOneABCDEFG<A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG>(item)
            public override fun extendReserve(additional: Usize) = this@extendABCDEFG.extendReserveABCDEFG<A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG>(additional)
            public override fun extendOneUnchecked(item: List<Any?>) = this@extendABCDEFG.extendOneUncheckedABCDEFG<A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG>(item)
        },
        iter,
    )
}

public fun <A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG> List<Any?>.extendOneABCDEFG(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G> {
    (this[0] as ExA).extendOne((item[0] as A))
    (this[1] as ExB).extendOne((item[1] as B))
    (this[2] as ExC).extendOne((item[2] as C))
    (this[3] as ExD).extendOne((item[3] as D))
    (this[4] as ExE).extendOne((item[4] as E))
    (this[5] as ExF).extendOne((item[5] as F))
    (this[6] as ExG).extendOne((item[6] as G))
}

public fun <A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG> List<Any?>.extendReserveABCDEFG(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G> {
    (this[0] as ExA).extendReserve(additional)
    (this[1] as ExB).extendReserve(additional)
    (this[2] as ExC).extendReserve(additional)
    (this[3] as ExD).extendReserve(additional)
    (this[4] as ExE).extendReserve(additional)
    (this[5] as ExF).extendReserve(additional)
    (this[6] as ExG).extendReserve(additional)
}

public fun <A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG> List<Any?>.extendOneUncheckedABCDEFG(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G> {
    run {
        (this[0] as ExA).extendOneUnchecked((item[0] as A))
        (this[1] as ExB).extendOneUnchecked((item[1] as B))
        (this[2] as ExC).extendOneUnchecked((item[2] as C))
        (this[3] as ExD).extendOneUnchecked((item[3] as D))
        (this[4] as ExE).extendOneUnchecked((item[4] as E))
        (this[5] as ExF).extendOneUnchecked((item[5] as F))
        (this[6] as ExG).extendOneUnchecked((item[6] as G))
    }
}

public fun <IntoIter, A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG, Iter : IntoIterator<List<Any?>, IntoIter>> fromIteratorFromIterExAExBExCExDExEExFExG(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC, defaultExDFn: () -> ExD, defaultExEFn: () -> ExE, defaultExFFn: () -> ExF, defaultExGFn: () -> ExG): List<Any?> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, ExD : Default<ExD>, ExD : Extend<D>, ExE : Default<ExE>, ExE : Extend<E>, ExF : Default<ExF>, ExF : Extend<F>, ExG : Default<ExG>, ExG : Extend<G>, IntoIter : Iterator<IntoIter, List<Any?>> {
    val res = listOf(defaultExAFn(), defaultExBFn(), defaultExCFn(), defaultExDFn(), defaultExEFn(), defaultExFFn(), defaultExGFn())
    res.extendABCDEFG<IntoIter, A, B, C, D, E, F, G, ExA, ExB, ExC, ExD, ExE, ExF, ExG, Iter>(iter)
    return res
}

public fun <IntoIter, A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, Iter : IntoIterator<List<Any?>, IntoIter>> List<Any?>.extendABCDEFGH(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, IntoIter : Iterator<IntoIter, List<Any?>> {
    defaultExtend(
        object : Extend<List<Any?>> {
            public override fun <IntoIter, I : IntoIterator<List<Any?>, IntoIter>> extend(iter1: I) where IntoIter : Iterator<IntoIter, List<Any?>> = this@extendABCDEFGH.extendABCDEFGH<IntoIter, A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, I>(iter1)
            public override fun extendOne(item: List<Any?>) = this@extendABCDEFGH.extendOneABCDEFGH<A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH>(item)
            public override fun extendReserve(additional: Usize) = this@extendABCDEFGH.extendReserveABCDEFGH<A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH>(additional)
            public override fun extendOneUnchecked(item: List<Any?>) = this@extendABCDEFGH.extendOneUncheckedABCDEFGH<A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH>(item)
        },
        iter,
    )
}

public fun <A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH> List<Any?>.extendOneABCDEFGH(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H> {
    (this[0] as ExA).extendOne((item[0] as A))
    (this[1] as ExB).extendOne((item[1] as B))
    (this[2] as ExC).extendOne((item[2] as C))
    (this[3] as ExD).extendOne((item[3] as D))
    (this[4] as ExE).extendOne((item[4] as E))
    (this[5] as ExF).extendOne((item[5] as F))
    (this[6] as ExG).extendOne((item[6] as G))
    (this[7] as ExH).extendOne((item[7] as H))
}

public fun <A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH> List<Any?>.extendReserveABCDEFGH(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H> {
    (this[0] as ExA).extendReserve(additional)
    (this[1] as ExB).extendReserve(additional)
    (this[2] as ExC).extendReserve(additional)
    (this[3] as ExD).extendReserve(additional)
    (this[4] as ExE).extendReserve(additional)
    (this[5] as ExF).extendReserve(additional)
    (this[6] as ExG).extendReserve(additional)
    (this[7] as ExH).extendReserve(additional)
}

public fun <A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH> List<Any?>.extendOneUncheckedABCDEFGH(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H> {
    run {
        (this[0] as ExA).extendOneUnchecked((item[0] as A))
        (this[1] as ExB).extendOneUnchecked((item[1] as B))
        (this[2] as ExC).extendOneUnchecked((item[2] as C))
        (this[3] as ExD).extendOneUnchecked((item[3] as D))
        (this[4] as ExE).extendOneUnchecked((item[4] as E))
        (this[5] as ExF).extendOneUnchecked((item[5] as F))
        (this[6] as ExG).extendOneUnchecked((item[6] as G))
        (this[7] as ExH).extendOneUnchecked((item[7] as H))
    }
}

public fun <IntoIter, A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, Iter : IntoIterator<List<Any?>, IntoIter>> fromIteratorFromIterExAExBExCExDExEExFExGExH(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC, defaultExDFn: () -> ExD, defaultExEFn: () -> ExE, defaultExFFn: () -> ExF, defaultExGFn: () -> ExG, defaultExHFn: () -> ExH): List<Any?> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, ExD : Default<ExD>, ExD : Extend<D>, ExE : Default<ExE>, ExE : Extend<E>, ExF : Default<ExF>, ExF : Extend<F>, ExG : Default<ExG>, ExG : Extend<G>, ExH : Default<ExH>, ExH : Extend<H>, IntoIter : Iterator<IntoIter, List<Any?>> {
    val res = listOf(defaultExAFn(), defaultExBFn(), defaultExCFn(), defaultExDFn(), defaultExEFn(), defaultExFFn(), defaultExGFn(), defaultExHFn())
    res.extendABCDEFGH<IntoIter, A, B, C, D, E, F, G, H, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, Iter>(iter)
    return res
}

public fun <IntoIter, A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, Iter : IntoIterator<List<Any?>, IntoIter>> List<Any?>.extendABCDEFGHI(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, IntoIter : Iterator<IntoIter, List<Any?>> {
    defaultExtend(
        object : Extend<List<Any?>> {
            public override fun <IntoIter, I1 : IntoIterator<List<Any?>, IntoIter>> extend(iter1: I1) where IntoIter : Iterator<IntoIter, List<Any?>> = this@extendABCDEFGHI.extendABCDEFGHI<IntoIter, A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, I1>(iter1)
            public override fun extendOne(item: List<Any?>) = this@extendABCDEFGHI.extendOneABCDEFGHI<A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI>(item)
            public override fun extendReserve(additional: Usize) = this@extendABCDEFGHI.extendReserveABCDEFGHI<A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI>(additional)
            public override fun extendOneUnchecked(item: List<Any?>) = this@extendABCDEFGHI.extendOneUncheckedABCDEFGHI<A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI>(item)
        },
        iter,
    )
}

public fun <A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI> List<Any?>.extendOneABCDEFGHI(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I> {
    (this[0] as ExA).extendOne((item[0] as A))
    (this[1] as ExB).extendOne((item[1] as B))
    (this[2] as ExC).extendOne((item[2] as C))
    (this[3] as ExD).extendOne((item[3] as D))
    (this[4] as ExE).extendOne((item[4] as E))
    (this[5] as ExF).extendOne((item[5] as F))
    (this[6] as ExG).extendOne((item[6] as G))
    (this[7] as ExH).extendOne((item[7] as H))
    (this[8] as ExI).extendOne((item[8] as I))
}

public fun <A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI> List<Any?>.extendReserveABCDEFGHI(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I> {
    (this[0] as ExA).extendReserve(additional)
    (this[1] as ExB).extendReserve(additional)
    (this[2] as ExC).extendReserve(additional)
    (this[3] as ExD).extendReserve(additional)
    (this[4] as ExE).extendReserve(additional)
    (this[5] as ExF).extendReserve(additional)
    (this[6] as ExG).extendReserve(additional)
    (this[7] as ExH).extendReserve(additional)
    (this[8] as ExI).extendReserve(additional)
}

public fun <A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI> List<Any?>.extendOneUncheckedABCDEFGHI(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I> {
    run {
        (this[0] as ExA).extendOneUnchecked((item[0] as A))
        (this[1] as ExB).extendOneUnchecked((item[1] as B))
        (this[2] as ExC).extendOneUnchecked((item[2] as C))
        (this[3] as ExD).extendOneUnchecked((item[3] as D))
        (this[4] as ExE).extendOneUnchecked((item[4] as E))
        (this[5] as ExF).extendOneUnchecked((item[5] as F))
        (this[6] as ExG).extendOneUnchecked((item[6] as G))
        (this[7] as ExH).extendOneUnchecked((item[7] as H))
        (this[8] as ExI).extendOneUnchecked((item[8] as I))
    }
}

public fun <IntoIter, A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, Iter : IntoIterator<List<Any?>, IntoIter>> fromIteratorFromIterExAExBExCExDExEExFExGExHExI(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC, defaultExDFn: () -> ExD, defaultExEFn: () -> ExE, defaultExFFn: () -> ExF, defaultExGFn: () -> ExG, defaultExHFn: () -> ExH, defaultExIFn: () -> ExI): List<Any?> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, ExD : Default<ExD>, ExD : Extend<D>, ExE : Default<ExE>, ExE : Extend<E>, ExF : Default<ExF>, ExF : Extend<F>, ExG : Default<ExG>, ExG : Extend<G>, ExH : Default<ExH>, ExH : Extend<H>, ExI : Default<ExI>, ExI : Extend<I>, IntoIter : Iterator<IntoIter, List<Any?>> {
    val res = listOf(defaultExAFn(), defaultExBFn(), defaultExCFn(), defaultExDFn(), defaultExEFn(), defaultExFFn(), defaultExGFn(), defaultExHFn(), defaultExIFn())
    res.extendABCDEFGHI<IntoIter, A, B, C, D, E, F, G, H, I, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, Iter>(iter)
    return res
}

public fun <IntoIter, A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, Iter : IntoIterator<List<Any?>, IntoIter>> List<Any?>.extendABCDEFGHIJ(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J>, IntoIter : Iterator<IntoIter, List<Any?>> {
    defaultExtend(
        object : Extend<List<Any?>> {
            public override fun <IntoIter, I1 : IntoIterator<List<Any?>, IntoIter>> extend(iter1: I1) where IntoIter : Iterator<IntoIter, List<Any?>> = this@extendABCDEFGHIJ.extendABCDEFGHIJ<IntoIter, A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, I1>(iter1)
            public override fun extendOne(item: List<Any?>) = this@extendABCDEFGHIJ.extendOneABCDEFGHIJ<A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ>(item)
            public override fun extendReserve(additional: Usize) = this@extendABCDEFGHIJ.extendReserveABCDEFGHIJ<A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ>(additional)
            public override fun extendOneUnchecked(item: List<Any?>) = this@extendABCDEFGHIJ.extendOneUncheckedABCDEFGHIJ<A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ>(item)
        },
        iter,
    )
}

public fun <A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ> List<Any?>.extendOneABCDEFGHIJ(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J> {
    (this[0] as ExA).extendOne((item[0] as A))
    (this[1] as ExB).extendOne((item[1] as B))
    (this[2] as ExC).extendOne((item[2] as C))
    (this[3] as ExD).extendOne((item[3] as D))
    (this[4] as ExE).extendOne((item[4] as E))
    (this[5] as ExF).extendOne((item[5] as F))
    (this[6] as ExG).extendOne((item[6] as G))
    (this[7] as ExH).extendOne((item[7] as H))
    (this[8] as ExI).extendOne((item[8] as I))
    (this[9] as ExJ).extendOne((item[9] as J))
}

public fun <A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ> List<Any?>.extendReserveABCDEFGHIJ(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J> {
    (this[0] as ExA).extendReserve(additional)
    (this[1] as ExB).extendReserve(additional)
    (this[2] as ExC).extendReserve(additional)
    (this[3] as ExD).extendReserve(additional)
    (this[4] as ExE).extendReserve(additional)
    (this[5] as ExF).extendReserve(additional)
    (this[6] as ExG).extendReserve(additional)
    (this[7] as ExH).extendReserve(additional)
    (this[8] as ExI).extendReserve(additional)
    (this[9] as ExJ).extendReserve(additional)
}

public fun <A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ> List<Any?>.extendOneUncheckedABCDEFGHIJ(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J> {
    run {
        (this[0] as ExA).extendOneUnchecked((item[0] as A))
        (this[1] as ExB).extendOneUnchecked((item[1] as B))
        (this[2] as ExC).extendOneUnchecked((item[2] as C))
        (this[3] as ExD).extendOneUnchecked((item[3] as D))
        (this[4] as ExE).extendOneUnchecked((item[4] as E))
        (this[5] as ExF).extendOneUnchecked((item[5] as F))
        (this[6] as ExG).extendOneUnchecked((item[6] as G))
        (this[7] as ExH).extendOneUnchecked((item[7] as H))
        (this[8] as ExI).extendOneUnchecked((item[8] as I))
        (this[9] as ExJ).extendOneUnchecked((item[9] as J))
    }
}

public fun <IntoIter, A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, Iter : IntoIterator<List<Any?>, IntoIter>> fromIteratorFromIterExAExBExCExDExEExFExGExHExIExJ(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC, defaultExDFn: () -> ExD, defaultExEFn: () -> ExE, defaultExFFn: () -> ExF, defaultExGFn: () -> ExG, defaultExHFn: () -> ExH, defaultExIFn: () -> ExI, defaultExJFn: () -> ExJ): List<Any?> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, ExD : Default<ExD>, ExD : Extend<D>, ExE : Default<ExE>, ExE : Extend<E>, ExF : Default<ExF>, ExF : Extend<F>, ExG : Default<ExG>, ExG : Extend<G>, ExH : Default<ExH>, ExH : Extend<H>, ExI : Default<ExI>, ExI : Extend<I>, ExJ : Default<ExJ>, ExJ : Extend<J>, IntoIter : Iterator<IntoIter, List<Any?>> {
    val res = listOf(defaultExAFn(), defaultExBFn(), defaultExCFn(), defaultExDFn(), defaultExEFn(), defaultExFFn(), defaultExGFn(), defaultExHFn(), defaultExIFn(), defaultExJFn())
    res.extendABCDEFGHIJ<IntoIter, A, B, C, D, E, F, G, H, I, J, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, Iter>(iter)
    return res
}

public fun <IntoIter, A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, Iter : IntoIterator<List<Any?>, IntoIter>> List<Any?>.extendABCDEFGHIJK(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J>, ExK : Extend<K>, IntoIter : Iterator<IntoIter, List<Any?>> {
    defaultExtend(
        object : Extend<List<Any?>> {
            public override fun <IntoIter, I1 : IntoIterator<List<Any?>, IntoIter>> extend(iter1: I1) where IntoIter : Iterator<IntoIter, List<Any?>> = this@extendABCDEFGHIJK.extendABCDEFGHIJK<IntoIter, A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, I1>(iter1)
            public override fun extendOne(item: List<Any?>) = this@extendABCDEFGHIJK.extendOneABCDEFGHIJK<A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK>(item)
            public override fun extendReserve(additional: Usize) = this@extendABCDEFGHIJK.extendReserveABCDEFGHIJK<A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK>(additional)
            public override fun extendOneUnchecked(item: List<Any?>) = this@extendABCDEFGHIJK.extendOneUncheckedABCDEFGHIJK<A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK>(item)
        },
        iter,
    )
}

public fun <A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK> List<Any?>.extendOneABCDEFGHIJK(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J>, ExK : Extend<K> {
    (this[0] as ExA).extendOne((item[0] as A))
    (this[1] as ExB).extendOne((item[1] as B))
    (this[2] as ExC).extendOne((item[2] as C))
    (this[3] as ExD).extendOne((item[3] as D))
    (this[4] as ExE).extendOne((item[4] as E))
    (this[5] as ExF).extendOne((item[5] as F))
    (this[6] as ExG).extendOne((item[6] as G))
    (this[7] as ExH).extendOne((item[7] as H))
    (this[8] as ExI).extendOne((item[8] as I))
    (this[9] as ExJ).extendOne((item[9] as J))
    (this[10] as ExK).extendOne((item[10] as K))
}

public fun <A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK> List<Any?>.extendReserveABCDEFGHIJK(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J>, ExK : Extend<K> {
    (this[0] as ExA).extendReserve(additional)
    (this[1] as ExB).extendReserve(additional)
    (this[2] as ExC).extendReserve(additional)
    (this[3] as ExD).extendReserve(additional)
    (this[4] as ExE).extendReserve(additional)
    (this[5] as ExF).extendReserve(additional)
    (this[6] as ExG).extendReserve(additional)
    (this[7] as ExH).extendReserve(additional)
    (this[8] as ExI).extendReserve(additional)
    (this[9] as ExJ).extendReserve(additional)
    (this[10] as ExK).extendReserve(additional)
}

public fun <A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK> List<Any?>.extendOneUncheckedABCDEFGHIJK(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J>, ExK : Extend<K> {
    run {
        (this[0] as ExA).extendOneUnchecked((item[0] as A))
        (this[1] as ExB).extendOneUnchecked((item[1] as B))
        (this[2] as ExC).extendOneUnchecked((item[2] as C))
        (this[3] as ExD).extendOneUnchecked((item[3] as D))
        (this[4] as ExE).extendOneUnchecked((item[4] as E))
        (this[5] as ExF).extendOneUnchecked((item[5] as F))
        (this[6] as ExG).extendOneUnchecked((item[6] as G))
        (this[7] as ExH).extendOneUnchecked((item[7] as H))
        (this[8] as ExI).extendOneUnchecked((item[8] as I))
        (this[9] as ExJ).extendOneUnchecked((item[9] as J))
        (this[10] as ExK).extendOneUnchecked((item[10] as K))
    }
}

public fun <IntoIter, A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, Iter : IntoIterator<List<Any?>, IntoIter>> fromIteratorFromIterExAExBExCExDExEExFExGExHExIExJExK(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC, defaultExDFn: () -> ExD, defaultExEFn: () -> ExE, defaultExFFn: () -> ExF, defaultExGFn: () -> ExG, defaultExHFn: () -> ExH, defaultExIFn: () -> ExI, defaultExJFn: () -> ExJ, defaultExKFn: () -> ExK): List<Any?> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, ExD : Default<ExD>, ExD : Extend<D>, ExE : Default<ExE>, ExE : Extend<E>, ExF : Default<ExF>, ExF : Extend<F>, ExG : Default<ExG>, ExG : Extend<G>, ExH : Default<ExH>, ExH : Extend<H>, ExI : Default<ExI>, ExI : Extend<I>, ExJ : Default<ExJ>, ExJ : Extend<J>, ExK : Default<ExK>, ExK : Extend<K>, IntoIter : Iterator<IntoIter, List<Any?>> {
    val res = listOf(defaultExAFn(), defaultExBFn(), defaultExCFn(), defaultExDFn(), defaultExEFn(), defaultExFFn(), defaultExGFn(), defaultExHFn(), defaultExIFn(), defaultExJFn(), defaultExKFn())
    res.extendABCDEFGHIJK<IntoIter, A, B, C, D, E, F, G, H, I, J, K, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, Iter>(iter)
    return res
}

public fun <IntoIter, A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL, Iter : IntoIterator<List<Any?>, IntoIter>> List<Any?>.extendABCDEFGHIJKL(iter: Iter) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J>, ExK : Extend<K>, ExL : Extend<L>, IntoIter : Iterator<IntoIter, List<Any?>> {
    defaultExtend(
        object : Extend<List<Any?>> {
            public override fun <IntoIter, I1 : IntoIterator<List<Any?>, IntoIter>> extend(iter1: I1) where IntoIter : Iterator<IntoIter, List<Any?>> = this@extendABCDEFGHIJKL.extendABCDEFGHIJKL<IntoIter, A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL, I1>(iter1)
            public override fun extendOne(item: List<Any?>) = this@extendABCDEFGHIJKL.extendOneABCDEFGHIJKL<A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL>(item)
            public override fun extendReserve(additional: Usize) = this@extendABCDEFGHIJKL.extendReserveABCDEFGHIJKL<A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL>(additional)
            public override fun extendOneUnchecked(item: List<Any?>) = this@extendABCDEFGHIJKL.extendOneUncheckedABCDEFGHIJKL<A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL>(item)
        },
        iter,
    )
}

public fun <A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL> List<Any?>.extendOneABCDEFGHIJKL(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J>, ExK : Extend<K>, ExL : Extend<L> {
    (this[0] as ExA).extendOne((item[0] as A))
    (this[1] as ExB).extendOne((item[1] as B))
    (this[2] as ExC).extendOne((item[2] as C))
    (this[3] as ExD).extendOne((item[3] as D))
    (this[4] as ExE).extendOne((item[4] as E))
    (this[5] as ExF).extendOne((item[5] as F))
    (this[6] as ExG).extendOne((item[6] as G))
    (this[7] as ExH).extendOne((item[7] as H))
    (this[8] as ExI).extendOne((item[8] as I))
    (this[9] as ExJ).extendOne((item[9] as J))
    (this[10] as ExK).extendOne((item[10] as K))
    (this[11] as ExL).extendOne((item[11] as L))
}

public fun <A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL> List<Any?>.extendReserveABCDEFGHIJKL(additional: Usize) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J>, ExK : Extend<K>, ExL : Extend<L> {
    (this[0] as ExA).extendReserve(additional)
    (this[1] as ExB).extendReserve(additional)
    (this[2] as ExC).extendReserve(additional)
    (this[3] as ExD).extendReserve(additional)
    (this[4] as ExE).extendReserve(additional)
    (this[5] as ExF).extendReserve(additional)
    (this[6] as ExG).extendReserve(additional)
    (this[7] as ExH).extendReserve(additional)
    (this[8] as ExI).extendReserve(additional)
    (this[9] as ExJ).extendReserve(additional)
    (this[10] as ExK).extendReserve(additional)
    (this[11] as ExL).extendReserve(additional)
}

public fun <A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL> List<Any?>.extendOneUncheckedABCDEFGHIJKL(item: List<Any?>) where ExA : Extend<A>, ExB : Extend<B>, ExC : Extend<C>, ExD : Extend<D>, ExE : Extend<E>, ExF : Extend<F>, ExG : Extend<G>, ExH : Extend<H>, ExI : Extend<I>, ExJ : Extend<J>, ExK : Extend<K>, ExL : Extend<L> {
    run {
        (this[0] as ExA).extendOneUnchecked((item[0] as A))
        (this[1] as ExB).extendOneUnchecked((item[1] as B))
        (this[2] as ExC).extendOneUnchecked((item[2] as C))
        (this[3] as ExD).extendOneUnchecked((item[3] as D))
        (this[4] as ExE).extendOneUnchecked((item[4] as E))
        (this[5] as ExF).extendOneUnchecked((item[5] as F))
        (this[6] as ExG).extendOneUnchecked((item[6] as G))
        (this[7] as ExH).extendOneUnchecked((item[7] as H))
        (this[8] as ExI).extendOneUnchecked((item[8] as I))
        (this[9] as ExJ).extendOneUnchecked((item[9] as J))
        (this[10] as ExK).extendOneUnchecked((item[10] as K))
        (this[11] as ExL).extendOneUnchecked((item[11] as L))
    }
}

public fun <IntoIter, A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL, Iter : IntoIterator<List<Any?>, IntoIter>> fromIteratorFromIterExAExBExCExDExEExFExGExHExIExJExKExL(iter: Iter, defaultExAFn: () -> ExA, defaultExBFn: () -> ExB, defaultExCFn: () -> ExC, defaultExDFn: () -> ExD, defaultExEFn: () -> ExE, defaultExFFn: () -> ExF, defaultExGFn: () -> ExG, defaultExHFn: () -> ExH, defaultExIFn: () -> ExI, defaultExJFn: () -> ExJ, defaultExKFn: () -> ExK, defaultExLFn: () -> ExL): List<Any?> where ExA : Default<ExA>, ExA : Extend<A>, ExB : Default<ExB>, ExB : Extend<B>, ExC : Default<ExC>, ExC : Extend<C>, ExD : Default<ExD>, ExD : Extend<D>, ExE : Default<ExE>, ExE : Extend<E>, ExF : Default<ExF>, ExF : Extend<F>, ExG : Default<ExG>, ExG : Extend<G>, ExH : Default<ExH>, ExH : Extend<H>, ExI : Default<ExI>, ExI : Extend<I>, ExJ : Default<ExJ>, ExJ : Extend<J>, ExK : Default<ExK>, ExK : Extend<K>, ExL : Default<ExL>, ExL : Extend<L>, IntoIter : Iterator<IntoIter, List<Any?>> {
    val res = listOf(defaultExAFn(), defaultExBFn(), defaultExCFn(), defaultExDFn(), defaultExEFn(), defaultExFFn(), defaultExGFn(), defaultExHFn(), defaultExIFn(), defaultExJFn(), defaultExKFn(), defaultExLFn())
    res.extendABCDEFGHIJKL<IntoIter, A, B, C, D, E, F, G, H, I, J, K, L, ExA, ExB, ExC, ExD, ExE, ExF, ExG, ExH, ExI, ExJ, ExK, ExL, Iter>(iter)
    return res
}
