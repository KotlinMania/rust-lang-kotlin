// port-lint: source mem/drop_guard.rs
package io.github.kotlinmania.rustlang.core.mem.dropguard

import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.mem.manuallydrop.ManuallyDrop
import io.github.kotlinmania.rustlang.core.ops.deref.Deref
import io.github.kotlinmania.rustlang.core.ops.deref.DerefMut
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.result.Result

/**
 * Wrap a value and run a closure when dropped.
 *
 * This is useful for quickly creating destructors inline.
 *
 * # Examples
 *
 * ```kotlin
 * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
 * import io.github.kotlinmania.rustlang.std.mem.DropGuard
 *
 * run {
 *     // Create a new guard around a string that will
 *     // print its value when dropped.
 *     val s = RustAllocString.from("Chashu likes tuna")
 *     var s1 = DropGuard.new(s, { s1 -> println("$s1") })
 *     // Modify the string contained in the guard.
 *     s1.pushStr("!!!")
 *     // The guard will be dropped here, printing:
 *     // "Chashu likes tuna!!!"
 * }
 * ```
 */
public open class DropGuard<T, F> internal constructor(
    public var inner: ManuallyDrop<T>,
    fCtorArg: ManuallyDrop<F>,
) : Deref<T>,
    DerefMut<T>,
    Drop,
    AutoCloseable where F : (T) -> Any? {
    public var f: ManuallyDrop<F> = fCtorArg
        internal set

    override fun close() {
        this.drop()
    }

    public override fun deref(): T = this.inner.deref()

    public override fun derefMut(): T = this.inner.deref()

    public override fun drop() {
        // SAFETY: `DropGuard` is in the process of being dropped.
        val inner = ManuallyDrop.take(this.inner)
        // SAFETY: `DropGuard` is in the process of being dropped.
        val f = ManuallyDrop.take(this.f)
        f(inner)
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Error> =
        run {
            f.append((this.deref()).toString())
            Result.Ok<Unit, Error>(Unit)
        }

    public companion object {
        public operator fun <T, F> invoke(
            inner: ManuallyDrop<T>,
            f: ManuallyDrop<F>,
        ): DropGuard<T, F> where F : (T) -> Any? =
            DropGuard<T, F>(
                inner = inner,
                fCtorArg = f,
            )

        /**
         * Create a new instance of `DropGuard`.
         *
         * # Example
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
         * import io.github.kotlinmania.rustlang.std.mem.DropGuard
         *
         * val value = RustAllocString.from("Chashu likes tuna")
         * val guard = DropGuard.new(value, { s -> println("$s") })
         * ```
         */
        public fun <T> new(inner: T, f: (T) -> Unit): DropGuard<T, (T) -> Unit> = DropGuard(inner = ManuallyDrop.new(inner), f = ManuallyDrop.new(f))

        /**
         * Consumes the `DropGuard`, returning the wrapped value.
         *
         * This will not execute the closure. It is typically preferred to call
         * this function instead of `mem.forget` because it will return the stored
         * value and drop variables captured by the closure instead of leaking their
         * owned resources.
         *
         * # Example
         *
         * ```kotlin
         * import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
         * import io.github.kotlinmania.rustlang.std.mem.DropGuard
         *
         * val value = RustAllocString.from("Nori likes chicken")
         * val guard = DropGuard.new(value, { s -> println("$s") })
         * check(DropGuard.dismiss(guard) == "Nori likes chicken")
         * ```
         */
        public fun <T> dismiss(guard: DropGuard<T, (T) -> Unit>): T {
            // First we ensure that dropping the guard will not trigger
            // its destructor
            val guard1 = ManuallyDrop.new(guard)
            // Next we manually read the stored value from the guard.
            //
            // SAFETY: this is safe because we've taken ownership of the guard.
            val value = ManuallyDrop.take((guard1).deref().inner)
            // Finally we drop the stored closure. We do this *after* having read
            // the value, so that even if the closure's `drop` function panics,
            // unwinding still tries to drop the value.
            //
            // SAFETY: this is safe because we've taken ownership of the guard.
            ManuallyDrop.drop((guard1).deref().f)
            return value
        }
    }
}
