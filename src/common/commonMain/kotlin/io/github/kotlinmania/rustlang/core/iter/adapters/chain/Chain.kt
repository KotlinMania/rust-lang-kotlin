// port-lint: source iter/adapters/chain.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.chain

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.default.Default
import io.github.kotlinmania.rustlang.core.iter.traits.collect.IntoIterator
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator that links two iterators together, in a chain.
 *
 * This `class` is created by [chain] or [Iterator.chain]. See their
 * documentation for more.
 *
 * # Examples
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.Chain
 * import io.github.kotlinmania.rustlang.std.slice.Iter
 *
 * val a1 = listOf(1, 2, 3)
 * val a2 = listOf(4, 5, 6)
 * val iter = a1.iter().chain(a2.iter())
 * ```
 */
public open class Chain<A, B>(
    // These are "fused" with `Option` so we don't need separate state to track which part is
    // already exhausted, and we may also get niche layout for `None`. We don't use the real `Fuse`
    // adapter because its specialization for `FusedIterator` unconditionally descends into the
    // iterator, and that could be expensive to keep revisiting stuff like nested chains. It also
    // hurts compiler performance to add more iterator layers to `Chain`.
    //
    // Only the "first" iterator is actually set `None` when exhausted, depending on whether you
    // iterate forward or backward. If you mix directions, then both sides may be `None`.
    public var a: A?,
    public var b: B?,
) {
    public open fun clone(): Chain<A, B> = Chain(a, b)

    public companion object {
        public fun <A, B> new(a: A, b: B): Chain<A, B> = Chain(a = a, b = b)
    }
}

/**
 * Converts the arguments to iterators and links them together, in a chain.
 *
 * See the documentation of [Iterator.chain] for more.
 *
 * # Examples
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.chain
 *
 * val a = listOf(1, 2, 3)
 * val b = listOf(4, 5, 6)
 * var iter = chain(a, b)
 * check(iter.next() == 1)
 * check(iter.next() == 2)
 * check(iter.next() == 3)
 * check(iter.next() == 4)
 * check(iter.next() == 5)
 * check(iter.next() == 6)
 * check(iter.next() == null)
 * ```
 */
public fun <Item, IntoIterA, IntoIterB, A, B> chain(a: A, b: B): Chain<IntoIterA, IntoIterB> where A : IntoIterator<Item, IntoIterA>, B : IntoIterator<Item, IntoIterB>, IntoIterA : Iterator<IntoIterA, Item>, IntoIterB : Iterator<IntoIterB, Item> = Chain.new(a.intoIter(), b.intoIter())

public fun <Item, A, B> Chain<A, B>.next(): Item? where A : Iterator<A, Item>, B : Iterator<B, Item> {
    return (andThenOrClear(this.a, { it.next() }) ?: run closure@{ (this.b ?: return@closure null).next() })
}

public fun <Item, A, B> Chain<A, B>.count(): Usize where A : Iterator<A, Item>, B : Iterator<B, Item> {
    val aCount =
        when (val matchVal = this.a) {
            null -> Usize.ZERO
            else -> {
                val a = matchVal
                a.count()
            }
        }
    val bCount =
        when (val matchVal1 = this.b) {
            null -> Usize.ZERO
            else -> {
                val b = matchVal1
                b.count()
            }
        }
    return aCount + bCount
}

public fun <Item, Residual, A, B, Acc, R> Chain<A, B>.tryFold(acc: Acc, f: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where A : Iterator<A, Item>, B : Iterator<B, Item>, R : Try<R, Acc, Residual> {
    var acc1 = acc
    when (val matchVal = this.a) {
        null -> {}
        else -> {
            val a = matchVal
            acc1 =
                when (val tryBranch = a.tryFold(acc1, f, fromOutputRFn, fromResidualRFn).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            this.a = null
        }
    }
    when (val matchVal1 = this.b) {
        null -> {}
        else -> {
            val b = matchVal1
            acc1 =
                when (val tryBranch = b.tryFold(acc1, f, fromOutputRFn, fromResidualRFn).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            // we don't fuse the second iterator
        }
    }
    return fromOutputRFn(acc1)
}

public fun <Item, A, B, Acc> Chain<A, B>.fold(acc: Acc, f: (Acc, Item) -> Acc): Acc where A : Iterator<A, Item>, B : Iterator<B, Item> {
    var acc1 = acc
    when (val matchVal = this.a) {
        null -> {}
        else -> {
            val a = matchVal
            acc1 = a.fold(acc1, f)
        }
    }
    when (val matchVal1 = this.b) {
        null -> {}
        else -> {
            val b = matchVal1
            acc1 = b.fold(acc1, f)
        }
    }
    return acc1
}

public fun <Item, A, B> Chain<A, B>.advanceBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where A : Iterator<A, Item>, B : Iterator<B, Item> {
    var n1 = n
    when (val matchVal = this.a) {
        null -> {}
        else -> {
            val a = matchVal
            n1 =
                run {
                    val matchVal1 = a.advanceBy(n1)
                    when (matchVal1) {
                        is Result.Ok<*, *> -> {
                            return Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                        }
                        is Result.Err<*, *> -> {
                            val k = matchVal1.errValue()
                            k.get()
                        }
                    }
                }
            this.a = null
        }
    }
    when (val matchVal2 = this.b) {
        null -> {}
        else -> {
            val b = matchVal2
            return b.advanceBy(n1)
            // we don't fuse the second iterator
        }
    }
    return run {
        val optRecv1 = NonZero.new<NonZeroUsizeInner, Usize>(n1)
        val optDefault1 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        if (optRecv1 != null) optRecv1.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) }) else optDefault1
    }
}

public fun <Item, A, B> Chain<A, B>.nth(n: Usize): Item? where A : Iterator<A, Item>, B : Iterator<B, Item> {
    var n1 = n
    when (val matchVal = this.a) {
        null -> {}
        else -> {
            val a = matchVal
            n1 =
                run {
                    val matchVal1 = a.advanceBy(n1)
                    when (matchVal1) {
                        is Result.Ok<*, *> -> {
                            when (val matchVal2 = a.next()) {
                                null -> Usize.ZERO
                                else -> {
                                    val x = matchVal2
                                    return x
                                }
                            }
                        }
                        is Result.Err<*, *> -> {
                            val k = matchVal1.errValue()
                            k.get()
                        }
                    }
                }
            this.a = null
        }
    }
    return (this.b ?: return null).nth(n1)
}

public fun <Item, A, B> Chain<A, B>.find(predicate: (Item) -> Boolean): Item? where A : Iterator<A, Item>, B : Iterator<B, Item> {
    return (andThenOrClear(this.a, { a -> a.find(predicate) }) ?: run closure2@{ (this.b ?: return@closure2 null).find(predicate) })
}

public fun <Item, A, B> Chain<A, B>.last(): Item? where A : Iterator<A, Item>, B : Iterator<B, Item> {
    // Must exhaust a before b.
    val aLast = this.a?.let({ it.last() })
    val bLast = this.b?.let({ it.last() })
    return (bLast ?: aLast)
}

public fun <Item, A, B> Chain<A, B>.sizeHint(): Pair<Usize, Usize?> where A : Iterator<A, Item>, B : Iterator<B, Item> =
    when {
        this.a != null && this.b != null -> {
            val a = this.a!!
            val b = this.b!!
            val (aLower, aUpper) = a.sizeHint()
            val (bLower, bUpper) = b.sizeHint()
            val lower = aLower.saturatingAdd(bLower)
            val upper =
                run {
                    val matchVal = Pair(aUpper, bUpper)
                    when {
                        matchVal.first != null && matchVal.second != null -> {
                            val x = matchVal.first!!
                            val y = matchVal.second!!
                            x.checkedAdd(y)
                        }
                        else -> null
                    }
                }
            Pair(lower, upper)
        }
        this.a != null && this.b == null -> {
            val a1 = this.a!!
            a1.sizeHint()
        }
        this.a == null && this.b != null -> {
            val b1 = this.b!!
            b1.sizeHint()
        }
        else -> Pair(Usize.ZERO, Usize.ZERO)
    }

public class ChainIteratorAdapter<Item, A, B>(
    public val value: Chain<A, B>,
) : Iterator<ChainIteratorAdapter<Item, A, B>, Item> where A : Iterator<A, Item>, B : Iterator<B, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, A, B> Chain<A, B>.asIterator(): ChainIteratorAdapter<Item, A, B> where A : Iterator<A, Item>, B : Iterator<B, Item> = ChainIteratorAdapter<Item, A, B>(this)

public fun <Item, A, B> Chain<A, B>.nextBack(): Item? where A : DoubleEndedIterator<A, Item>, B : DoubleEndedIterator<B, Item> {
    return (andThenOrClear(this.b, { b -> b.nextBack() }) ?: run closure3@{ (this.a ?: return@closure3 null).nextBack() })
}

public fun <Item, A, B> Chain<A, B>.advanceBackBy(n: Usize): Result<Unit, NonZero<Usize, NonZeroUsizeInner>> where A : DoubleEndedIterator<A, Item>, B : DoubleEndedIterator<B, Item> {
    var n1 = n
    when (val matchVal = this.b) {
        null -> {}
        else -> {
            val b = matchVal
            n1 =
                run {
                    val matchVal1 = b.advanceBackBy(n1)
                    when (matchVal1) {
                        is Result.Ok<*, *> -> {
                            return Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
                        }
                        is Result.Err<*, *> -> {
                            val k = matchVal1.errValue()
                            k.get()
                        }
                    }
                }
            this.b = null
        }
    }
    when (val matchVal2 = this.a) {
        null -> {}
        else -> {
            val a = matchVal2
            return a.advanceBackBy(n1)
            // we don't fuse the second iterator
        }
    }
    return run {
        val optRecv4 = NonZero.new<NonZeroUsizeInner, Usize>(n1)
        val optDefault4 = Result.Ok<Unit, NonZero<Usize, NonZeroUsizeInner>>(Unit)
        if (optRecv4 != null) optRecv4.let({ Result.Err<Unit, NonZero<Usize, NonZeroUsizeInner>>(it) }) else optDefault4
    }
}

public fun <Item, A, B> Chain<A, B>.nthBack(n: Usize): Item? where A : DoubleEndedIterator<A, Item>, B : DoubleEndedIterator<B, Item> {
    var n1 = n
    when (val matchVal = this.b) {
        null -> {}
        else -> {
            val b = matchVal
            n1 =
                run {
                    val matchVal1 = b.advanceBackBy(n1)
                    when (matchVal1) {
                        is Result.Ok<*, *> -> {
                            when (val matchVal2 = b.nextBack()) {
                                null -> Usize.ZERO
                                else -> {
                                    val x = matchVal2
                                    return x
                                }
                            }
                        }
                        is Result.Err<*, *> -> {
                            val k = matchVal1.errValue()
                            k.get()
                        }
                    }
                }
            this.b = null
        }
    }
    return (this.a ?: return null).nthBack(n1)
}

public fun <Item, A, B> Chain<A, B>.rfind(predicate: (Item) -> Boolean): Item? where A : DoubleEndedIterator<A, Item>, B : DoubleEndedIterator<B, Item> {
    return (andThenOrClear(this.b, { b -> b.rfind(predicate) }) ?: run closure5@{ (this.a ?: return@closure5 null).rfind(predicate) })
}

public fun <Item, Residual, A, B, Acc, R> Chain<A, B>.tryRfold(acc: Acc, f: (Acc, Item) -> R, fromOutputRFn: (Acc) -> R, fromResidualRFn: (Residual) -> R): R where A : DoubleEndedIterator<A, Item>, B : DoubleEndedIterator<B, Item>, R : Try<R, Acc, Residual> {
    var acc1 = acc
    when (val matchVal = this.b) {
        null -> {}
        else -> {
            val b = matchVal
            acc1 =
                when (val tryBranch = b.tryRfold(acc1, f, fromOutputRFn, fromResidualRFn).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            this.b = null
        }
    }
    when (val matchVal1 = this.a) {
        null -> {}
        else -> {
            val a = matchVal1
            acc1 =
                when (val tryBranch = a.tryRfold(acc1, f, fromOutputRFn, fromResidualRFn).branch()) {
                    is ControlFlow.Continue -> tryBranch.value
                    is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                }
            // we don't fuse the second iterator
        }
    }
    return fromOutputRFn(acc1)
}

public fun <Item, A, B, Acc> Chain<A, B>.rfold(acc: Acc, f: (Acc, Item) -> Acc): Acc where A : DoubleEndedIterator<A, Item>, B : DoubleEndedIterator<B, Item> {
    var acc1 = acc
    when (val matchVal = this.b) {
        null -> {}
        else -> {
            val b = matchVal
            acc1 = b.rfold(acc1, f)
        }
    }
    when (val matchVal1 = this.a) {
        null -> {}
        else -> {
            val a = matchVal1
            acc1 = a.rfold(acc1, f)
        }
    }
    return acc1
}

public class ChainDoubleEndedIteratorAdapter<Item, A, B>(
    public val value: Chain<A, B>,
) : DoubleEndedIterator<ChainDoubleEndedIteratorAdapter<Item, A, B>, Item> where A : DoubleEndedIterator<A, Item>, B : DoubleEndedIterator<B, Item> {
    public override fun next(): Item? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): Item? = this.value.nextBack()
}

public fun <Item, A, B> Chain<A, B>.asDoubleEndedIterator(): ChainDoubleEndedIteratorAdapter<Item, A, B> where A : DoubleEndedIterator<A, Item>, B : DoubleEndedIterator<B, Item> = ChainDoubleEndedIteratorAdapter<Item, A, B>(this)

// Note: *both* must be fused to handle double-ended iterators.

/**
 * Creates a `Chain` from the default values for `A` and `B`.
 *
 * ```kotlin
 * import mem.take
 * import slice.Iter
 *
 * open class Foo(public var value: Chain<ArrayDeque<UByte>, btreeset.Iter<UByte>>) {
 *     public var field0: Chain<ArrayDeque<UByte>, btreeset.Iter<UByte>>
 *         get() = value
 *         set(v) {
 *             value = v
 *         }
 * }
 * val set = BTreeSet.new()
 * val slice: List<UByte> = listOf()
 * var foo = Foo(ArrayDeque((ArrayDeque(slice)) + (set.iter())))
 * // take requires `Default`
 * run<Chain> { take(foo.first) }
 * ```
 */
public fun <A : Default<A>, B : Default<B>> defaultChainAB(defaultAFn: () -> A, defaultBFn: () -> B): Chain<A, B> = Chain.new(defaultAFn(), defaultBFn())

internal fun <T, U> andThenOrClear(opt: T?, f: (T) -> U?): U? {
    var opt1 = opt
    val x = f((opt1 ?: return null))
    if (x == null) {
        opt1 = null
    }
    return x
}
