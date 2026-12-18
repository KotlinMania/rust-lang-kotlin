package io.github.kotlinmania.rustlang.core.iter.adapters

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.rustlang.core.ops.controlflow.fromTry
import io.github.kotlinmania.rustlang.core.ops.controlflow.intoTry
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuit
import io.github.kotlinmania.rustlang.core.ops.trytrait.NeverShortCircuitResidual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Residual
import io.github.kotlinmania.rustlang.core.ops.trytrait.Try

/**
 * An iterator adapter that produces output as long as the underlying
 * iterator produces values where `Try.branch` says to `ControlFlow.Continue`.
 *
 * If a `ControlFlow.Break` is encountered, the iterator stops and the
 * residual is stored.
 */
public open class GenericShunt<I, R>(
    public var iter: I,
    public var residual: R?,
) {
    public companion object
}

public fun <Item, Output, I, R> GenericShunt<I, R>.next(): Output? where I : Iterator<I, Item>, Item : Try<Item, Output, R> = this.tryForEach({ ControlFlow.Break(it) }, { wArg0 -> wArg0.branch() }, { wArg0: Unit -> ControlFlow.fromOutput<Output, Unit>(wArg0) }, { wArg0: ControlFlow<Output, Nothing> -> ControlFlow.fromResidual<Output, Unit>(wArg0) }).breakValue()

public fun <Item, Output, I, R> GenericShunt<I, R>.sizeHint(): Pair<Usize, Usize?> where I : Iterator<I, Item>, Item : Try<Item, Output, R> =
    if (this.residual != null) {
        Pair(Usize.ZERO, Usize.ZERO)
    } else {
        val (_, upper) = this.iter.sizeHint()
        Pair(Usize.ZERO, upper)
    }

public fun <Item, Output, Residual, I, R, B, T> GenericShunt<I, R>.tryFold(init: B, f: (B, Output) -> T, branchTFn: (T) -> ControlFlow<Residual, B>, fromOutputTFn: (B) -> T, fromResidualTFn: (Residual) -> T): T where I : Iterator<I, Item>, T : Try<T, B, Residual>, Item : Try<Item, Output, R> =
    this.iter
        .tryFold(init, { acc, x ->
            when (val matchVal = x.branch()) {
                is ControlFlow.Continue -> {
                    val x1 = matchVal.cfContinueValue()
                    ControlFlow.fromTry(f(acc, x1), branchTFn, fromResidualTFn)
                }
                is ControlFlow.Break -> {
                    val r = matchVal.cfBreakValue()
                    this.residual = r
                    ControlFlow.Break(fromOutputTFn(acc))
                }
            }
        }, { wArg0: B -> ControlFlow.fromOutput<T, B>(wArg0) }, { wArg0: ControlFlow<T, Nothing> -> ControlFlow.fromResidual<T, B>(wArg0) })
        .intoTry(fromOutputTFn)

public fun <Item, Output, I, R, Aaa> GenericShunt<I, R>.fold(init: Aaa, fold: (Aaa, Output) -> Aaa): Aaa where I : Iterator<I, Item>, Item : Try<Item, Output, R> = this.tryFold(init, NeverShortCircuit.wrapMut2(fold), { wArg0 -> wArg0.branch() }, { wArg0: Aaa -> NeverShortCircuit.fromOutput(wArg0) }, { wArg0: NeverShortCircuitResidual -> NeverShortCircuit.fromResidual<Aaa>(wArg0) }).value

/**
 * An iterator method that applies a fallible function to each item in the
 * iterator, stopping at the first error and returning that error.
 *
 * This can also be thought of as the fallible form of [forEach]
 * or as the stateless version of [tryFold].
 *
 * [forEach]: Iterator.forEach
 * [tryFold]: Iterator.tryFold
 *
 * # Examples
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.fs.rename
 * import io.github.kotlinmania.rustlang.std.io.stdout
 * import io.github.kotlinmania.rustlang.std.path.Path
 *
 * val data = listOf("noTea.txt", "staleBread.json", "torrentialRain.png")
 * val res = ArrayDeque(data).tryForEach({ x -> stdout().appendLine("$x") })
 * check(res.isOk())
 * var it = ArrayDeque(data)
 * val res1 = it.tryForEach({ x -> rename(x, Path.new(x).withExtension("old")) })
 * check(res1.isErr())
 * // It short-circuited, so the remaining items are still in the iterator:
 * check(it.removeFirstOrNull() == "staleBread.json")
 * ```
 *
 * The [ControlFlow] type can be used with this method for the situations
 * in which you'd use `break` and `continue` in a normal loop:
 *
 * ```kotlin
 * import ops.ControlFlow
 *
 * val r = (2 until 100).tryForEach(closure@{ x ->
 *     if (323 % x == 0) {
 *         return@closure ControlFlow.Break(x)
 *     }
 *     ControlFlow.Continue(Unit)
 * }, { wArg0: Unit -> ControlFlow.fromOutput<Unit, Unit>(wArg0) }, { wArg0: ControlFlow<Unit, Nothing> -> ControlFlow.fromResidual<Unit, Unit>(wArg0) })
 * check(r == ControlFlow.Break(17))
 * ```
 */
public fun <Item, Output, Residual, I, R, R1> GenericShunt<I, R>.tryForEach(f: (Output) -> R1, branchR1Fn: (R1) -> ControlFlow<Residual, Unit>, fromOutputR1Fn: (Unit) -> R1, fromResidualR1Fn: (Residual) -> R1): R1 where I : Iterator<I, Item>, R1 : Try<R1, Unit, Residual>, Item : Try<Item, Output, R> {
    fun <T, R1> call(f1: (T) -> R1): (Unit, T) -> R1 = { _, x -> f1(x) }
    return this.tryFold(Unit, call(f), branchR1Fn, fromOutputR1Fn, fromResidualR1Fn)
}

public class GenericShuntIteratorAdapter<Item, Output, I, R>(
    public val value: GenericShunt<I, R>,
) : Iterator<GenericShuntIteratorAdapter<Item, Output, I, R>, Output> where I : Iterator<I, Item>, Item : Try<Item, Output, R> {
    public override fun next(): Output? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <Item, Output, I, R> GenericShunt<I, R>.asIterator(): GenericShuntIteratorAdapter<Item, Output, I, R> where I : Iterator<I, Item>, Item : Try<Item, Output, R> = GenericShuntIteratorAdapter<Item, Output, I, R>(this)

public fun <Source, I, R> GenericShunt<I, R>.asInner(): Source where I : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.iter.asInner()
}

// SAFETY: GenericShunt.next calls `I.tryForEach`, which has to advance `iter`
// in order to return `Some(_)`. Since `iter` has type `I: InPlaceIterable` it's
// guaranteed that at least one item will be moved out from the underlying source.
