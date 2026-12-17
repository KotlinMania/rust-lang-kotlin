// port-lint: source iter/adapters/zip.rs
package io.github.kotlinmania.rustlang.core.iter.adapters.zip

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.fmt.DebugStruct
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.iter.adapters.SourceIter
import io.github.kotlinmania.rustlang.core.iter.traits.collect.IntoIterator
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator
import io.github.kotlinmania.rustlang.core.iter.traits.marker.TrustedFused
import io.github.kotlinmania.rustlang.core.num.nonzero.compareTo
import io.github.kotlinmania.rustlang.core.panicking.AssertKind
import io.github.kotlinmania.rustlang.core.panicking.assertFailed
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len

/**
 * An iterator that iterates two other iterators simultaneously.
 *
 * This `class` is created by [zip] or [Iterator.zip].
 * See their documentation for more.
 */
public open class Zip<A, B>(
    public var a: A,
    public var b: B,
    // index, len and aLen are only used by the specialized version of zip
    public var index: Usize,
    public var len: Usize,
) : ZipFmt<A, B> {
    public open fun clone(): Zip<A, B> = Zip(a, b, index, len)

    public override fun fmt(f: StringBuilder): Result<Unit, Error> = this.fmtAB(f)

    public open fun fmtAB(f: StringBuilder): Result<Unit, Error> =
        run {
            DebugStruct(f, "Zip").field("a", this.a).field("b", this.b).finish()
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public fun <ItemA, ItemB, A : Iterator<A, ItemA>, B : Iterator<B, ItemB>> new(a: A, b: B): Zip<A, B> = zipImplNewZipAB(a, b)
    }
}

public fun <ItemA, ItemB, A : Iterator<A, ItemA>, B : Iterator<B, ItemB>> Zip<A, B>.superNth(n: Usize): Pair<ItemA, ItemB>? {
    var n1 = n
    while (true) {
        val matchVal = this.next()
        if (matchVal == null) break
        val x = matchVal
        if (n1 == Usize.ZERO) {
            return x
        }
        n1 -= Usize.ONE
    }
    return null
}

/**
 * Converts the arguments to iterators and zips them.
 *
 * See the documentation of [Iterator.zip] for more.
 *
 * # Examples
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.std.iter.zip
 *
 * val xs = listOf(1, 2, 3)
 * val ys = listOf(4, 5, 6)
 * var iter = zip(xs, ys)
 * check(iter.next()!! == Pair(1, 4))
 * check(iter.next()!! == Pair(2, 5))
 * check(iter.next()!! == Pair(3, 6))
 * check(iter.next() == null)
 * // Nested zips are also possible:
 * val zs = listOf(7, 8, 9)
 * var iter1 = zip(zip(xs, ys), zs)
 * check(iter1.next()!! == Pair(Pair(1, 4), 7))
 * check(iter1.next()!! == Pair(Pair(2, 5), 8))
 * check(iter1.next()!! == Pair(Pair(3, 6), 9))
 * check(iter1.next() == null)
 * ```
 */
public fun <ItemA, IntoIterA, ItemB, IntoIterB, A, B> zip(a: A, b: B): Zip<IntoIterA, IntoIterB> where A : IntoIterator<ItemA, IntoIterA>, B : IntoIterator<ItemB, IntoIterB>, IntoIterA : Iterator<IntoIterA, ItemA>, IntoIterB : Iterator<IntoIterB, ItemB> = zipImplNewZipAB(a.intoIter(), b.intoIter())

public fun <ItemA, ItemB, A, B> Zip<A, B>.next(): Pair<ItemA, ItemB>? where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> = this.nextAB()

public fun <ItemA, ItemB, A, B> Zip<A, B>.sizeHint(): Pair<Usize, Usize?> where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> = this.sizeHintAB()

public fun <ItemA, ItemB, A, B> Zip<A, B>.nth(n: Usize): Pair<ItemA, ItemB>? where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> = this.nthAB(n)

public fun <ItemA, ItemB, A, B, Acc> Zip<A, B>.fold(init: Acc, f: (Acc, Pair<ItemA, ItemB>) -> Acc): Acc where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> = this.foldAB(init, f)

public fun <ItemA, ItemB, A, B> Zip<A, B>.iteratorGetUnchecked(idx: Usize): Pair<ItemA, ItemB> where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> {
    // SAFETY: `ZipImpl.__iterator_get_unchecked` has same safety
    // requirements as `Iterator.__iterator_get_unchecked`.
    return this.getUnchecked(idx)
}

public class ZipIteratorAdapter<ItemA, ItemB, A, B>(
    public val value: Zip<A, B>,
) : Iterator<ZipIteratorAdapter<ItemA, ItemB, A, B>, Pair<ItemA, ItemB>> where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> {
    public override fun next(): Pair<ItemA, ItemB>? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()
}

public fun <ItemA, ItemB, A, B> Zip<A, B>.asIterator(): ZipIteratorAdapter<ItemA, ItemB, A, B> where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> = ZipIteratorAdapter<ItemA, ItemB, A, B>(this)

public fun <ItemA, ItemB, A, B> Zip<A, B>.nextBack(): Pair<ItemA, ItemB>? where A : DoubleEndedIterator<A, ItemA>, A : ExactSizeIterator<A, ItemA>, B : DoubleEndedIterator<B, ItemB>, B : ExactSizeIterator<B, ItemB> = this.nextBackAB()

public class ZipDoubleEndedIteratorAdapter<ItemA, ItemB, A, B>(
    public val value: Zip<A, B>,
) : DoubleEndedIterator<ZipDoubleEndedIteratorAdapter<ItemA, ItemB, A, B>, Pair<ItemA, ItemB>> where A : DoubleEndedIterator<A, ItemA>, A : ExactSizeIterator<A, ItemA>, B : DoubleEndedIterator<B, ItemB>, B : ExactSizeIterator<B, ItemB> {
    public override fun next(): Pair<ItemA, ItemB>? = this.value.next()

    public override fun sizeHint(): Pair<Usize, Usize?> = this.value.sizeHint()

    public override fun nextBack(): Pair<ItemA, ItemB>? = this.value.nextBack()
}

public fun <ItemA, ItemB, A, B> Zip<A, B>.asDoubleEndedIterator(): ZipDoubleEndedIteratorAdapter<ItemA, ItemB, A, B> where A : DoubleEndedIterator<A, ItemA>, A : ExactSizeIterator<A, ItemA>, B : DoubleEndedIterator<B, ItemB>, B : ExactSizeIterator<B, ItemB> = ZipDoubleEndedIteratorAdapter<ItemA, ItemB, A, B>(this)

// Zip specialization trait
public interface ZipImpl<A, B, T, Item> {
    public fun new(a: A, b: B): T

    public fun next(): Item?

    public fun sizeHint(): Pair<Usize, Usize?>

    public fun nth(n: Usize): Item?

    public fun <ItemA, ItemB> nextBack(): Item?

    public fun <Acc> fold(init: Acc, f: (Acc, Item) -> Acc): Acc

    public fun getUnchecked(idx: Usize): Item
}

// General Zip impl
public fun <ItemA, ItemB, A, B> zipImplNewZipAB(a: A, b: B): Zip<A, B> where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> = Zip(a = a, b = b, index = Usize.ZERO, len = Usize.ZERO)

public fun <ItemA, ItemB, A, B> Zip<A, B>.nextAB(): Pair<ItemA, ItemB>? where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> {
    val x = (this.a.next() ?: return null)
    val y = (this.b.next() ?: return null)
    return Pair(x, y)
}

public fun <ItemA, ItemB, A, B> Zip<A, B>.nthAB(n: Usize): Pair<ItemA, ItemB>? where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> = this.superNth(n)

public fun <ItemA, ItemB, A, B> Zip<A, B>.nextBackAB(): Pair<ItemA, ItemB>? where A : Iterator<A, ItemA>, B : Iterator<B, ItemB>, A : DoubleEndedIterator<A, ItemA>, A : ExactSizeIterator<A, ItemA>, B : DoubleEndedIterator<B, ItemB>, B : ExactSizeIterator<B, ItemB> {
    val aSz = this.a.len()
    val bSz = this.b.len()
    if (aSz != bSz) {
        if (aSz > bSz) {
            var rem = aSz - bSz
            while (rem > Usize.ZERO) {
                this.a.nextBack()
                rem -= Usize.ONE
            }
        } else {
            var rem = bSz - aSz
            while (rem > Usize.ZERO) {
                this.b.nextBack()
                rem -= Usize.ONE
            }
        }
    }
    return run {
        val matchVal = Pair(this.a.nextBack(), this.b.nextBack())
        when {
            matchVal.first != null && matchVal.second != null -> {
                val x = matchVal.first!!
                val y = matchVal.second!!
                Pair(x, y)
            }
            matchVal.first == null && matchVal.second == null -> null
            else -> error("unreachable")
        }
    }
}

public fun <ItemA, ItemB, A, B> Zip<A, B>.sizeHintAB(): Pair<Usize, Usize?> where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> {
    val (aLower, aUpper) = this.a.sizeHint()
    val (bLower, bUpper) = this.b.sizeHint()
    val lower = min(aLower, bLower)
    val upper =
        run {
            val matchVal = Pair(aUpper, bUpper)
            when {
                matchVal.first != null && matchVal.second != null -> {
                    val x = matchVal.first!!
                    val y = matchVal.second!!
                    min(x, y)
                }
                matchVal.first != null && matchVal.second == null -> {
                    val x1 = matchVal.first!!
                    x1
                }
                matchVal.first == null && matchVal.second != null -> {
                    val y1 = matchVal.second!!
                    y1
                }
                else -> null
            }
        }
    return Pair(lower, upper)
}

public fun <ItemA, ItemB, A, B> Zip<A, B>.getUnchecked(idx: Usize): Pair<ItemA, ItemB> where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> {
    error("Always specialized")
}

public fun <ItemA, ItemB, A, B, Acc> Zip<A, B>.foldAB(init: Acc, f: (Acc, Pair<ItemA, ItemB>) -> Acc): Acc where A : Iterator<A, ItemA>, B : Iterator<B, ItemB> = this.specFold(init, f)

public fun <ItemA, ItemB, A, B> zipImplNewZipABAB(a: A, b: B): Zip<A, B> where A : TrustedRandomAccessNoCoerce, A : Iterator<A, ItemA>, B : TrustedRandomAccessNoCoerce, B : Iterator<B, ItemB> = Zip(a = a, b = b, index = Usize.ZERO, len = Usize.ZERO)

public fun <ItemA, ItemB, A, B> Zip<A, B>.getUncheckedAB(idx: Usize): Pair<ItemA, ItemB> where A : TrustedRandomAccessNoCoerce, A : Iterator<A, ItemA>, B : TrustedRandomAccessNoCoerce, B : Iterator<B, ItemB> {
    val idx1 = this.index + idx
    // SAFETY: the caller must uphold the contract for
    // `Iterator.__iterator_get_unchecked`.
    return Pair(this.a.iteratorGetUnchecked(idx1), this.b.iteratorGetUnchecked(idx1))
}

public fun <ItemA, ItemB, A, B> Zip<A, B>.nth(n: Usize, mayHaveSideEffectAVal: Boolean = false, mayHaveSideEffectBVal: Boolean = false): Pair<ItemA, ItemB>? where A : TrustedRandomAccess, A : Iterator<A, ItemA>, B : TrustedRandomAccess, B : Iterator<B, ItemB> {
    val delta = min(n, this.len - this.index)
    val end = this.index + delta
    while (this.index < end) {
        val i = this.index
        // since getUnchecked executes code which can panic we increment the counters beforehand
        // so that the same index won't be accessed twice, as required by TrustedRandomAccess
        this.index += Usize.ONE
        if (mayHaveSideEffectAVal) {
            // SAFETY: the usage of `cmp.min` to calculate `delta`
            // ensures that `end` is smaller than or equal to `self.len`,
            // so `i` is also smaller than `self.len`.
            run {
                this.a.iteratorGetUnchecked(i)
            }
        }
        if (mayHaveSideEffectBVal) {
            // SAFETY: same as above.
            run {
                this.b.iteratorGetUnchecked(i)
            }
        }
    }
    return this.superNth(n - delta)
}

public fun <ItemA, ItemB, A, B> Zip<A, B>.nextBack(mayHaveSideEffectAVal: Boolean = false, mayHaveSideEffectBVal: Boolean = false): Pair<ItemA, ItemB>? where A : TrustedRandomAccess, A : Iterator<A, ItemA>, B : TrustedRandomAccess, B : Iterator<B, ItemB>, A : DoubleEndedIterator<A, ItemA>, A : ExactSizeIterator<A, ItemA>, B : DoubleEndedIterator<B, ItemB>, B : ExactSizeIterator<B, ItemB> {
    // No effects when the iterator is exhausted, to reduce the number of
    // cases the unchecked code has to handle.
    // See #137255 for a case where where too many epicycles lead to unsoundness.
    return if (this.index < this.len) {
        val oldLen = this.len
        // since getUnchecked and the side-effecting code can execute user code
        // which can panic we decrement the counter beforehand
        // so that the same index won't be accessed twice, as required by TrustedRandomAccess.
        // Additionally this will ensure that the side-effects code won't run a second time.
        this.len -= Usize.ONE
        // Adjust a, b to equal length if we're iterating backwards.
        if (mayHaveSideEffectAVal || mayHaveSideEffectBVal) {
            // note if some forward-iteration already happened then these aren't the real
            // remaining lengths of the inner iterators, so we have to relate them to
            // Zip's internal length-tracking.
            val szA = this.a.size()
            val szB = this.b.size()
            // This condition can and must only be true on the first `nextBack` call,
            // otherwise we will break the restriction on calls to `self.nextBack()`
            // after calling `getUnchecked()`.
            if (szA != szB && (oldLen == szA || oldLen == szB)) {
                if (mayHaveSideEffectAVal && szA > oldLen) {
                    var rem = szA - oldLen
                    while (rem > Usize.ZERO) {
                        this.a.nextBack()
                        rem -= Usize.ONE
                    }
                }
                if (mayHaveSideEffectBVal && szB > oldLen) {
                    var rem = szB - oldLen
                    while (rem > Usize.ZERO) {
                        this.b.nextBack()
                        rem -= Usize.ONE
                    }
                }
                if (false) {
                    when (val matchVal = Pair(this.a.size(), this.b.size())) {
                        else -> {
                            val leftVal = matchVal.first
                            val rightVal = matchVal.second
                            if (!(leftVal == rightVal)) {
                                val kind = AssertKind.Eq
                                assertFailed(kind, leftVal, rightVal, null)
                            }
                        }
                    }
                }
            }
        }
        val i = this.len
        // SAFETY: `i` is smaller than the previous value of `self.len`,
        // which is also smaller than or equal to `self.a.len()` and `self.b.len()`
        Pair(this.a.iteratorGetUnchecked(i), this.b.iteratorGetUnchecked(i))
    } else {
        null
    }
}

public class ZipTrustedFusedAdapter<A, B>(
    public val value: Zip<A, B>,
) : TrustedFused where A : TrustedFused, B : TrustedFused

public fun <A, B> Zip<A, B>.asTrustedFused(): TrustedFused where A : TrustedFused, B : TrustedFused = ZipTrustedFusedAdapter<A, B>(this)

// Arbitrarily selects the left side of the zip iteration as extractable "source"
// it would require negative trait bounds to be able to try both
public fun <Source, A, B> Zip<A, B>.asInner(): Source where A : SourceIter<Source> {
    // SAFETY: unchecked function forwarding to unchecked function with the same requirements
    return this.a.asInner()
}

// Since SourceIter forwards the left hand side we do the same here

public interface ZipFmt<A, B> {
    public fun fmt(f: StringBuilder): Result<Unit, Error>
}

public fun <A : TrustedRandomAccessNoCoerce, B : TrustedRandomAccessNoCoerce> Zip<A, B>.fmt(f: StringBuilder): Result<Unit, Error> {
    // It's *not safe* to call fmt on the contained iterators, since once
    // we start iterating they're in strange, potentially unchecked, states.
    return run {
        DebugStruct(f, "Zip").finish()
        Result.Ok<Unit, Error>(Unit)
    }
}

public class ZipZipFmtAdapter<A : TrustedRandomAccessNoCoerce, B : TrustedRandomAccessNoCoerce>(
    public val value: Zip<A, B>,
) : ZipFmt<A, B> {
    public override fun fmt(f: StringBuilder): Result<Unit, Error> = this.value.fmt(f)
}

public fun <A : TrustedRandomAccessNoCoerce, B : TrustedRandomAccessNoCoerce> Zip<A, B>.asZipFmt(): ZipFmt<A, B> = ZipZipFmtAdapter<A, B>(this)

//
// Note: Clarify interaction with SourceIter/InPlaceIterable. Calling `SourceIter.asInner`
// after `__iterator_get_unchecked` is supposed to be allowed.

/**
 * An iterator whose items are random-accessible efficiently
 *
 * # Safety
 *
 * The iterator's `sizeHint` must be exact and cheap to call.
 *
 * `TrustedRandomAccessNoCoerce.size` may not be overridden.
 *
 * All subtypes and all supertypes of `Self` must also implement `TrustedRandomAccess`.
 * In particular, this means that types with non-invariant parameters usually can not have
 * an impl for `TrustedRandomAccess` that depends on any trait bounds on such parameters, except
 * for bounds that come from the respective struct/enum definition itself, or bounds involving
 * traits that themselves come with a guarantee similar to this one.
 *
 * If `Self: ExactSizeIterator` then `self.len()` must always produce results consistent
 * with `self.size()`.
 *
 * If `Self: Iterator`, then `<Self as Iterator>.__iterator_get_unchecked(self, idx)`
 * must be safe to call provided the following conditions are met.
 *
 * 1. `0 <= idx` and `idx<self.size()`.
 * 2. If `Self: !Clone`, then `self.__iterator_get_unchecked(idx)` is never called with the same
 *    index on `self` more than once.
 * 3. After `self.__iterator_get_unchecked(idx)` has been called, then `self.nextBack()` will
 *    only be called at most `self.size() - idx - 1` times. If `Self: Clone` and `self` is cloned,
 *    then this number is calculated for `self` and its clone individually,
 *    but `self.nextBack()` calls that happened before the cloning count for both `self` and the clone.
 * 4. After `self.__iterator_get_unchecked(idx)` has been called, then only the following methods
 *    will be called on `self` or on any new clones of `self`:
 *     * `std.clone.Clone.clone`
 *     * `std.iter.Iterator.sizeHint`
 *     * `std.iter.DoubleEndedIterator.nextBack`
 *     * `std.iter.ExactSizeIterator.len`
 *     * `std.iter.Iterator.__iterator_get_unchecked`
 *     * `std.iter.TrustedRandomAccessNoCoerce.size`
 * 5. If `Self` is a subtype of `T`, then `self` is allowed to be coerced
 *    to `T`. If `self` is coerced to `T` after `self.__iterator_get_unchecked(idx)` has already
 *    been called, then no methods except for the ones listed under 4. are allowed to be called
 *    on the resulting value of type `T`, either. Multiple such coercion steps are allowed.
 *    Regarding 2. and 3., the number of times `__iterator_get_unchecked(idx)` or `nextBack()` is
 *    called on `self` and the resulting value of type `T` (and on further coercion results with
 *    super-supertypes) are added together and their sums must not exceed the specified bounds.
 *
 * Further, given that these conditions are met, it must guarantee that:
 *
 * * It does not change the value returned from `sizeHint`
 * * It must be safe to call the methods listed above on `self` after calling
 *   `self.__iterator_get_unchecked(idx)`, assuming that the required traits are implemented.
 * * It must also be safe to drop `self` after calling `self.__iterator_get_unchecked(idx)`.
 * * If `Self` is a subtype of `T`, then it must be safe to coerce `self` to `T`.
 */
public interface TrustedRandomAccess : TrustedRandomAccessNoCoerce

/**
 * Like [TrustedRandomAccess] but without any of the requirements / guarantees around
 * coercions to supertypes after `__iterator_get_unchecked` (they aren’t allowed here!), and
 * without the requirement that subtypes / supertypes implement `TrustedRandomAccessNoCoerce`.
 *
 * This trait was created in PR #85874 to fix soundness issue #85873 without performance regressions.
 * It is subject to change as we might want to build a more generally useful (for performance
 * optimizations) and more sophisticated trait or trait hierarchy that replaces or extends
 * [TrustedRandomAccess] and `TrustedRandomAccessNoCoerce`.
 */
public interface TrustedRandomAccessNoCoerce {
    /**
     * `true` if getting an iterator element may have side effects.
     * Remember to take inner iterators into account.
     */
    public val MAY_HAVE_SIDE_EFFECT: Boolean
}

public fun <Item, SelfType> SelfType.size(): Usize where SelfType : TrustedRandomAccessNoCoerce, SelfType : Iterator<SelfType, Item> = this.sizeHint().first

/**
 * Like `Iterator.__iterator_get_unchecked`, but doesn't require the compiler to
 * know that `U: TrustedRandomAccess`.
 *
 * ## Safety
 *
 * Same requirements calling `getUnchecked` directly.
 */
public fun <Item, I> tryGetUnchecked(it: I, idx: Usize): Item where I : Iterator<I, Item> {
    // SAFETY: the caller must uphold the contract for
    // `Iterator.__iterator_get_unchecked`.
    return it.tryGetUnchecked(idx)
}

public interface SpecTrustedRandomAccess<T : SpecTrustedRandomAccess<T, Item>, Item> : Iterator<T, Item> {
    /**
     * If `Self: TrustedRandomAccess`, it must be safe to call
     * `Iterator.__iterator_get_unchecked(self, index)`.
     */
    public fun tryGetUnchecked(index: Usize): Item
}

@kotlin.jvm.JvmName("iteratorTryGetUnchecked")
public fun <Item, I : Iterator<I, Item>> I.tryGetUnchecked(arg0: Usize): Item {
    error("Should only be called on TrustedRandomAccess iterators")
}

public interface SpecFold<T : SpecFold<T, Item>, Item> : Iterator<T, Item> {
    public fun <B> specFold(init: B, f: (B, Item) -> B): B
}

// Adapted from default impl from the Iterator trait
public fun <ItemA, ItemB, A : Iterator<A, ItemA>, B : Iterator<B, ItemB>, Acc> Zip<A, B>.specFold(init: Acc, f: (Acc, Pair<ItemA, ItemB>) -> Acc): Acc {
    var accum = init
    while (true) {
        val matchVal = this.nextAB()
        if (matchVal == null) break
        val x = matchVal
        accum = f(accum, x)
    }
    return accum
}
