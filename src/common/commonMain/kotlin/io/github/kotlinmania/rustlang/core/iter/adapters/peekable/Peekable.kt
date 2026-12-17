// port-lint: source iter/adapters/peekable.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.peekable

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try
import io.github.kotlinmania.rustlang.core.option.Option
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * An iterator with a `peek()` that returns an optional reference to the next
 * element.
 *
 * This `class` is created by the [peekable] method on [Iterator]. See its
 * documentation for more.
 *
 * [peekable]: Iterator.peekable
 * [Iterator]: trait.Iterator.html
 */
public open class Peekable<I : Iterator<*, Item>, Item> internal constructor(
    public var iter: I,
    peekedCtorArg: Option<Item?>,
) : Iterator<Peekable<I, Item>, Item>,
    Clone<Peekable<I, Item>>,
    Iterable<Item> {
    /**
     * Remember a peeked value, even if it was None.
     */
    public var peeked: Option<Item?> = peekedCtorArg
        internal set

    override fun iterator(): kotlin.collections.Iterator<Item> =
        object : AbstractIterator<Item>() {
            override fun computeNext() {
                when (val v = this@Peekable.next()) {
                    null -> done()
                    else -> setNext(v)
                }
            }
        }

    @Suppress("UNCHECKED_CAST")
    public override fun clone(): Peekable<I, Item> =
        Peekable(
            iter = if (iter is Clone<*>) (iter as Clone<I>).clone() else iter,
            peeked = peeked,
        )

    // Peekable must remember if a None has been seen in the `.peek()` method.
    // It ensures that `.peek();.peek();` or `.peek();.next();` only advances the
    // underlying iterator at most once. This does not by itself make the iterator
    // fused.
    public override fun next(): Item? =
        when (val matchVal = this.peeked.also { this.peeked = Option.None<Item?>() }) {
            is Option.Some -> {
                val v = matchVal.value
                v
            }
            is Option.None -> this.iter.next()
        }

    public override fun count(): Usize =
        run {
            val matchVal = this.peeked.also { this.peeked = Option.None<Item?>() }
            when {
                matchVal is Option.Some && matchVal.value == null -> Usize.ZERO
                matchVal is Option.Some && matchVal.value != null -> Usize.ONE + this.iter.count()
                else -> this.iter.count()
            }
        }

    public override fun nth(n: Usize): Item? =
        run {
            val matchVal = this.peeked.also { this.peeked = Option.None<Item?>() }
            when {
                matchVal is Option.Some && matchVal.value == null -> null
                matchVal is Option.Some && matchVal.value != null && n == Usize.ZERO -> {
                    val v = matchVal.value
                    v
                }
                matchVal is Option.Some && matchVal.value != null -> this.iter.nth(n - Usize.ONE)
                else -> this.iter.nth(n)
            }
        }

    public override fun last(): Item? {
        val peekOpt =
            run {
                val matchVal = this.peeked.also { this.peeked = Option.None<Item?>() }
                when {
                    matchVal is Option.Some && matchVal.value == null -> {
                        return null
                    }
                    matchVal is Option.Some -> {
                        val v = matchVal.value
                        v
                    }
                    else -> null
                }
            }
        return (this.iter.last() ?: peekOpt)
    }

    public override fun sizeHint(): Pair<Usize, Usize?> {
        val peekLen =
            run {
                val matchVal = this.peeked
                when {
                    matchVal is Option.Some && matchVal.value == null -> {
                        return Pair(Usize.ZERO, Usize.ZERO)
                    }
                    matchVal is Option.Some && matchVal.value != null -> Usize.ONE
                    else -> Usize.ZERO
                }
            }
        val (lo, hi) = this.iter.sizeHint()
        val lo1 = lo.saturatingAdd(peekLen)
        val hi1 =
            when (hi) {
                null -> null
                else -> {
                    val x = hi
                    x.checkedAdd(peekLen)
                }
            }
        return Pair(lo1, hi1)
    }

    public override fun <Residual, B, R> tryFold(init: B, f: (B, Item) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where R : Try<R, B, Residual> {
        val acc =
            run {
                val matchVal = this.peeked.also { this.peeked = Option.None<Item?>() }
                when {
                    matchVal is Option.Some && matchVal.value == null -> {
                        return fromOutputRFn(init)
                    }
                    matchVal is Option.Some && matchVal.value != null -> {
                        val v = matchVal.value!!
                        when (val tryBranch = f(init, v).branch()) {
                            is ControlFlow.Continue -> tryBranch.value
                            is ControlFlow.Break -> return fromResidualRFn(tryBranch.value)
                        }
                    }
                    else -> init
                }
            }
        return this.iter.tryFold(acc, f, fromOutputRFn, fromResidualRFn)
    }

    public override fun <Acc> fold(init: Acc, f: (Acc, Item) -> Acc): Acc {
        val acc =
            run {
                val matchVal = this.peeked
                when {
                    matchVal is Option.Some && matchVal.value == null -> {
                        return init
                    }
                    matchVal is Option.Some && matchVal.value != null -> {
                        val v = matchVal.value!!
                        f(init, v)
                    }
                    else -> init
                }
            }
        return this.iter.fold(acc, f)
    }

    /**
     * Returns a reference to the next() value without advancing the iterator.
     *
     * Like [next], if there is a value, it is wrapped in a `Some(T)`.
     * But if the iteration is over, `None` is returned.
     *
     * [next]: Iterator.next
     *
     * Because `peek()` returns a reference, and many iterators iterate over
     * references, there can be a possibly confusing situation where the
     * return value is a double reference. You can see this effect in the
     * examples below.
     *
     * # Examples
     *
     * Basic usage:
     *
     * ```kotlin
     * val xs = listOf(1, 2, 3)
     * var iter = xs.iter().peekable()
     * // peek() lets us see into the future
     * check(iter.peek() == 1)
     * check(iter.next() == 1)
     * check(iter.next() == 2)
     * // The iterator does not advance even if we `peek` multiple times
     * check(iter.peek() == 3)
     * check(iter.peek() == 3)
     * check(iter.next() == 3)
     * // After the iterator is finished, so is `peek()`
     * check(iter.peek() == null)
     * check(iter.next() == null)
     * ```
     */
    public open fun peek(): Item? {
        val iter = this.iter
        return this.peeked.getOrInsertWith({ iter.next() })
    }

    /**
     * Returns a mutable reference to the next() value without advancing the iterator.
     *
     * Like [next], if there is a value, it is wrapped in a `Some(T)`.
     * But if the iteration is over, `None` is returned.
     *
     * Because `peekMut()` returns a reference, and many iterators iterate over
     * references, there can be a possibly confusing situation where the
     * return value is a double reference. You can see this effect in the examples
     * below.
     *
     * [next]: Iterator.next
     *
     * # Examples
     *
     * Basic usage:
     *
     * ```kotlin
     * var iter = listOf(1, 2, 3).iter().peekable()
     * // Like with `peek()`, we can see into the future without advancing the iterator.
     * check(iter.peekMut() == 1)
     * check(iter.peekMut() == 1)
     * check(iter.next() == 1)
     * // Peek into the iterator and set the value behind the mutable reference.
     * when (val matchVal = iter.peekMut()) {
     *     null -> {}
     *     else -> {
     *         val p = matchVal
     *         check(p == 2)
     *         p = 5
     *     }
     * }
     * // The value we put in reappears as the iterator continues.
     * check(iter.collect<Vec>() == Vec.from(listOf(5, 3)))
     * ```
     */
    public open fun peekMut(): Item? {
        val iter = this.iter
        return this.peeked.getOrInsertWith({ iter.next() })
    }

    /**
     * Consume and return the next value of this iterator if a condition is true.
     *
     * If `func` returns `true` for the next value of this iterator, consume and return it.
     * Otherwise, return `None`.
     *
     * # Examples
     * Consume a number if it's equal to 0.
     * ```kotlin
     * var iter = (0 until 5).peekable()
     * // The first item of the iterator is 0; consume it.
     * check(iter.nextIf({ x -> x == 0 }) == 0)
     * // The next item returned is now 1, so `nextIf` will return `None`.
     * check(iter.nextIf({ x -> x == 0 }) == null)
     * // `nextIf` retains the next item if the predicate evaluates to `false` for it.
     * check(iter.next() == 1)
     * ```
     *
     * Consume any number less than 10.
     * ```kotlin
     * var iter = (1 until 20).peekable()
     * // Consume all numbers less than 10
     * while (iter.nextIf({ x -> x < 10 }) != null) {}
     * // The next value returned will be 10
     * check(iter.next() == 10)
     * ```
     */
    public open fun nextIf(func: (Item) -> Boolean): Item? =
        run {
            val matchVal = this.next()
            when {
                matchVal != null && func(matchVal) -> {
                    val matched = matchVal
                    matched
                }
                else -> {
                    val other = matchVal
                    // Since we called `self.next()`, we consumed `self.peeked`.
                    check(this.peeked.isNone())
                    this.peeked = Option.Some<Item?>(other)
                    null
                }
            }
        }

    /**
     * Consume and return the next item if it is equal to `expected`.
     *
     * # Example
     * Consume a number if it's equal to 0.
     * ```kotlin
     * var iter = (0 until 5).peekable()
     * // The first item of the iterator is 0; consume it.
     * check(iter.nextIfEq(0) == 0)
     * // The next item returned is now 1, so `nextIfEq` will return `None`.
     * check(iter.nextIfEq(0) == null)
     * // `nextIfEq` retains the next item if it was not equal to `expected`.
     * check(iter.next() == 1)
     * ```
     */
    public open fun <T> nextIfEq(expected: T): Item? = this.nextIf({ next -> next == expected })

    /**
     * Consumes the next value of this iterator and applies a function `f` on it,
     * returning the result if the closure returns `Ok`.
     *
     * Otherwise if the closure returns `Err` the value is put back for the next iteration.
     *
     * The content of the `Err` variant is typically the original value of the closure,
     * but this is not required. If a different value is returned,
     * the next `peek()` or `next()` call will result in this new value.
     * This is similar to modifying the output of `peekMut()`.
     *
     * If the closure panics, the next value will always be consumed and dropped
     * even if the panic is caught, because the closure never returned an `Err` value to put back.
     *
     * See also: [`nextIfMapMut`](Self.nextIfMapMut).
     *
     * # Examples
     *
     * Parse the leading decimal number from an iterator of characters.
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
     *
     * var iter = ("125 GOTO 10").rustChars().peekable()
     * var lineNum = 0u
     * while (true) {
     *     val matchVal = iter.nextIfMap({ c -> c.toDigit(10u).okOr(c) })
     *     if (matchVal == null) break
     *     val digit = matchVal
     *     lineNum = lineNum * 10u + digit
     * }
     * check(lineNum == 125u)
     * check(iter.collect<RustAllocString>() == " GOTO 10")
     * ```
     *
     * Matching custom types.
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
     * import io.github.kotlinmania.rustlang.core.result.Result
     *
     * sealed class Node {
     *     public data class Comment(public var value: RustAllocString) : Node()
     *     public data class Red(public var value: RustAllocString) : Node()
     *     public data class Green(public var value: RustAllocString) : Node()
     *     public data class Blue(public var value: RustAllocString) : Node()
     *
     *     public fun rustEquals(other: Node): Boolean = this == other
     * }
     * / **
     *  * Combines all consecutive `Comment` nodes into a single one.
     *  * /
     * fun combineComments(nodes: Vec<Node, Global>): Vec<Node, Global> {
     *     val result = Vec.withCapacity<Node>(nodes.len())
     *     var iter = ArrayDeque(nodes.asSlice()).peekable()
     *     var commentText: RustAllocString? = null
     *     while (true) {
     *         // Typically the closure in .nextIfMap() matches on the input,
     *         // extracts the desired pattern into an `Ok`,
     *         // and puts the rest into an `Err`.
     *         while (true) {
     *             val matchVal = iter.nextIfMap({ node -> when (node) {
     *                 is Node.Comment -> {
     *                     val (text) = node
     *                     Result.Ok(text)
     *                 }
     *                 else -> {
     *                     val other = node
     *                     Result.Err(other)
     *                 }
     *             } })
     *             if (matchVal == null) break
     *             val text = matchVal
     *             commentText.getOrInsertDefault().pushStr(text)
     *         }
     *         when (val matchVal1 = commentText.also { commentText = null }) {
     *             null -> {}
     *             else -> {
     *                 val text1 = matchVal1
     *                 result.push(Node.Comment(text1))
     *             }
     *         }
     *         when (val matchVal2 = iter.next()) {
     *             null -> {
     *                 break
     *             }
     *             else -> {
     *                 val node = matchVal2
     *                 result.push(node)
     *             }
     *         }
     *     }
     *     return result
     * }
     * ```
     */
    public open fun <R> nextIfMap(f: (Item) -> Result<R, Item>): R? {
        val unpeek =
            when (val matchVal = this.next()) {
                null -> {
                    null
                }
                else -> {
                    val item = matchVal
                    run {
                        val matchVal1 = f(item)
                        when (matchVal1) {
                            is Result.Ok<*, *> -> {
                                val result = matchVal1.okValue()
                                return result
                            }
                            is Result.Err<*, *> -> {
                                val item1 = matchVal1.errValue()
                                item1
                            }
                        }
                    }
                }
            }
        this.peeked = Option.Some<Item?>(unpeek)
        return null
    }

    /**
     * Gives a mutable reference to the next value of the iterator and applies a function `f` to it,
     * returning the result and advancing the iterator if `f` returns `Some`.
     *
     * Otherwise, if `f` returns `None`, the next value is kept for the next iteration.
     *
     * If `f` panics, the item that is consumed from the iterator as if `Some` was returned from `f`.
     * The value will be dropped.
     *
     * This is similar to [`nextIfMap`](Self.nextIfMap), except ownership of the item is not given to `f`.
     * This can be preferable if `f` would copy the item anyway.
     *
     * # Examples
     *
     * Parse the leading decimal number from an iterator of characters.
     * ```kotlin
     * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
     *
     * var iter = ("125 GOTO 10").rustChars().peekable()
     * var lineNum = 0u
     * while (true) {
     *     val matchVal = iter.nextIfMapMut({ c -> c.toDigit(10u) })
     *     if (matchVal == null) break
     *     val digit = matchVal
     *     lineNum = lineNum * 10u + digit
     * }
     * check(lineNum == 125u)
     * check(iter.collect<RustAllocString>() == " GOTO 10")
     * ```
     */
    public open fun <R> nextIfMapMut(f: (Item) -> R?): R? {
        val unpeek =
            when (val matchVal = this.next()) {
                null -> {
                    null
                }
                else -> {
                    val item = matchVal
                    when (val matchVal1 = f(item)) {
                        null -> item
                        else -> {
                            val result = matchVal1
                            return result
                        }
                    }
                }
            }
        this.peeked = Option.Some<Item?>(unpeek)
        return null
    }

    public companion object {
        public operator fun <I : Iterator<*, Item>, Item> invoke(
            iter: I,
            peeked: Option<Item?>,
        ): Peekable<I, Item> =
            Peekable<I, Item>(
                iter = iter,
                peekedCtorArg = peeked,
            )

        public fun <Item, I : Iterator<*, Item>> new(iter: I): Peekable<I, Item> = Peekable(iter = iter, peeked = Option.None<Item?>())
    }
}

public fun <Item, I> Peekable<I, Item>.nextBack(): Item? where I : DoubleEndedIterator<I, Item> =
    run {
        val matchVal = this.peeked.asMut()
        when {
            matchVal is Option.Some && matchVal.value != null -> {
                var v = matchVal.value
                try {
                    (this.iter.nextBack() ?: v.also { v = null })
                } finally {
                    matchVal.value = v
                }
            }
            matchVal is Option.Some && matchVal.value == null -> null
            else -> this.iter.nextBack()
        }
    }

public fun <Item, Residual, I, B, R> Peekable<I, Item>.tryRfold(init: B, f: (B, Item) -> R, fromOutputRFn: (B) -> R, fromResidualRFn: (Residual) -> R): R where I : DoubleEndedIterator<I, Item>, R : Try<R, B, Residual> =
    run {
        val matchVal = this.peeked.also { this.peeked = Option.None<Item?>() }
        when {
            matchVal is Option.Some && matchVal.value == null -> fromOutputRFn(init)
            matchVal is Option.Some && matchVal.value != null -> {
                val v = matchVal.value!!
                when (val matchVal1 = this.iter.tryRfold(init, f, fromOutputRFn, fromResidualRFn).branch()) {
                    is ControlFlow.Continue -> {
                        val acc = matchVal1.cfContinueValue()
                        f(acc, v)
                    }
                    is ControlFlow.Break -> {
                        val r = matchVal1.cfBreakValue()
                        this.peeked = Option.Some<Item?>(v)
                        fromResidualRFn(r)
                    }
                }
            }
            else -> this.iter.tryRfold(init, f, fromOutputRFn, fromResidualRFn)
        }
    }

public fun <Item, I, Acc> Peekable<I, Item>.rfold(init: Acc, fold: (Acc, Item) -> Acc): Acc where I : DoubleEndedIterator<I, Item> =
    run {
        val matchVal = this.peeked
        when {
            matchVal is Option.Some && matchVal.value == null -> init
            matchVal is Option.Some && matchVal.value != null -> {
                val v = matchVal.value!!
                val acc = this.iter.rfold(init, fold)
                fold(acc, v)
            }
            else -> this.iter.rfold(init, fold)
        }
    }

public fun <Item, Source, I> Peekable<I, Item>.asInner(): Source where I : Iterator<I, Item>, I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}

public fun <Item, I : Iterator<*, Item>> I.peekable(): Peekable<I, Item> = Peekable.new(this)

public fun <Item, I : ExactSizeIterator<*, Item>> Peekable<I, Item>.len(): Usize {
    val (lo, hi) = this.sizeHint()
    check(hi == lo) { "ExactSizeIterator sizeHint mismatch: ($lo, $hi)" }
    return lo
}

public fun <Item, I : ExactSizeIterator<*, Item>> Peekable<I, Item>.isEmpty(): Boolean = this.len() == Usize.ZERO
