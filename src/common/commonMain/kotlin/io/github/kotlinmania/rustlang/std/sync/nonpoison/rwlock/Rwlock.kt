// port-lint: source sync/nonpoison/rwlock.rs
package io.github.kotlinmania.rustlang.std.sync.nonpoison.rwlock

import io.github.kotlinmania.rustlang.core.cell.UnsafeCell
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.intrinsics.KmForgettableResource
import io.github.kotlinmania.rustlang.core.intrinsics.KmResourceCleaner
import io.github.kotlinmania.rustlang.core.intrinsics.kmRegisterResourceCleaner
import io.github.kotlinmania.rustlang.core.ops.drop.Drop
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.task.wake.DebugStruct
import io.github.kotlinmania.rustlang.std.sync.nonpoison.TryLockResult
import io.github.kotlinmania.rustlang.std.sync.nonpoison.WouldBlock

/**
 * A reader-writer lock that does not keep track of lock poisoning.
 *
 * For more information about reader-writer locks, check out the documentation for the poisoning
 * variant of this lock (which can be found at [poison.RwLock]).
 *
 * # Examples
 *
 * ```kotlin
 * import std.sync.nonpoison.RwLock
 *
 * @feature(nonpoisonRwlock)
 * public fun doctestEntry() {
 *     val lock = RwLock.new(5)
 *     // many reader locks can be held at once
 *     run {
 *         val r1 = lock.read()
 *         val r2 = lock.read()
 *         check(r1 == 5)
 *         check(r2 == 5)
 *     }
 *     // read locks are dropped at this point
 *     // only one write lock may be held, however
 *     run {
 *         var w = lock.write()
 *         w += 1
 *         check(w == 6)
 *     }
 *     // write lock is dropped here
 * }
 * ```
 */
public open class RwLock<T>(
    /**
     * The inner [sys.RwLock] that synchronizes thread access to the protected data.
     */
    public var inner: io.github.kotlinmania.rustlang.std.sys.sync.rwlock.futex.RwLock,
    /**
     * The lock-protected data.
     */
    public var data: UnsafeCell<T>,
) {
    // ///////////////////////////////////////////////////////////////////////////////////////////////
    // Implementations
    // ///////////////////////////////////////////////////////////////////////////////////////////////
    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    /**
     * Returns the contained value by cloning it.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(nonpoisonRwlock)
     * @feature(lockValueAccessors)
     * public fun doctestEntry() {
     *     var lock = RwLock.new(7)
     *     check(lock.getCloned() == 7)
     * }
     * ```
     */
    public open fun getCloned(): T {
        val guard = this.read()
        return try {
            guard.value.clone()
        } finally {
            guard.drop()
        }
    }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    /**
     * Sets the contained value.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(nonpoisonRwlock)
     * @feature(lockValueAccessors)
     * public fun doctestEntry() {
     *     var lock = RwLock.new(7)
     *     check(lock.getCloned() == 7)
     *     lock.set(11)
     *     check(lock.getCloned() == 11)
     * }
     * ```
     */
    public open fun set(value: T) {
        this.replace(value)
    }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    /**
     * Replaces the contained value with `value`, and returns the old contained value.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(nonpoisonRwlock)
     * @feature(lockValueAccessors)
     * public fun doctestEntry() {
     *     var lock = RwLock.new(7)
     *     check(lock.replace(11) == 7)
     *     check(lock.getCloned() == 11)
     * }
     * ```
     */
    public open fun replace(value: T): T {
        val guard = this.write()
        return try {
            val old = guard.value
            guard.value = value
            old
        } finally {
            guard.drop()
        }
    }

    /**
     * Locks this `RwLock` with shared read access, blocking the current thread
     * until it can be acquired.
     *
     * The calling thread will be blocked until there are no more writers which
     * hold the lock. There may be other readers currently inside the lock when
     * this method returns. This method does not provide any guarantees with
     * respect to the ordering of whether contentious readers or writers will
     * acquire the lock first.
     *
     * Returns an RAII guard which will release this thread's shared access
     * once it is dropped.
     *
     * # Panics
     *
     * This function might panic when called if the lock is already held by the current thread.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     * import std.thread
     *
     * @feature(nonpoisonRwlock)
     * public fun doctestEntry() {
     *     val lock = RwLock.new(1)
     *     val cLock = lock
     *     val n = lock.read()
     *     check(n == 1)
     *     thread.spawn({
     *         val r = cLock.read()
     *     }).join().unwrap()
     * }
     * ```
     */
    public open fun read(): RwLockReadGuard<T> =
        run {
            this.inner.read()
            RwLockReadGuard.new(this)
        }

    /**
     * Attempts to acquire this `RwLock` with shared read access.
     *
     * If the access could not be granted at this time, then `Err` is returned.
     * Otherwise, an RAII guard is returned which will release the shared access
     * when it is dropped.
     *
     * This function does not block.
     *
     * This function does not provide any guarantees with respect to the ordering
     * of whether contentious readers or writers will acquire the lock first.
     *
     * # Errors
     *
     * This function will return the [WouldBlock] error if the `RwLock` could
     * not be acquired because it was already locked exclusively.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(nonpoisonRwlock)
     * public fun doctestEntry() {
     *     val lock = RwLock.new(1)
     *     run {
     *         val matchVal = lock.tryRead()
     *         if (matchVal.isSuccess) {
     *             val n = matchVal.getOrThrow()
     *             check(n == 1)
     *         } else {
     *             error("unreachable")
     *         }
     *     }
     * }
     * ```
     */
    public open fun tryRead(): TryLockResult<RwLockReadGuard<T>> =
        if (this.inner.tryRead()) {
            Result.Ok(RwLockReadGuard.new(this))
        } else {
            Result.Err(WouldBlock())
        }

    /**
     * Locks this `RwLock` with exclusive write access, blocking the current
     * thread until it can be acquired.
     *
     * This function will not return while other writers or other readers
     * currently have access to the lock.
     *
     * Returns an RAII guard which will drop the write access of this `RwLock`
     * when dropped.
     *
     * # Panics
     *
     * This function might panic when called if the lock is already held by the current thread.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(nonpoisonRwlock)
     * public fun doctestEntry() {
     *     val lock = RwLock.new(1)
     *     var n = lock.write()
     *     n = 2
     *     check(lock.tryRead().isErr())
     * }
     * ```
     */
    public open fun write(): RwLockWriteGuard<T> =
        run {
            this.inner.write()
            RwLockWriteGuard.new(this)
        }

    /**
     * Attempts to lock this `RwLock` with exclusive write access.
     *
     * If the lock could not be acquired at this time, then `Err` is returned.
     * Otherwise, an RAII guard is returned which will release the lock when
     * it is dropped.
     *
     * This function does not block.
     *
     * This function does not provide any guarantees with respect to the ordering
     * of whether contentious readers or writers will acquire the lock first.
     *
     * # Errors
     *
     * This function will return the [WouldBlock] error if the `RwLock` could
     * not be acquired because it was already locked.
     *
     * [WouldBlock]: WouldBlock
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(nonpoisonRwlock)
     * public fun doctestEntry() {
     *     val lock = RwLock.new(1)
     *     val n = lock.read()
     *     check(n == 1)
     *     check(lock.tryWrite().isErr())
     * }
     * ```
     */
    public open fun tryWrite(): TryLockResult<RwLockWriteGuard<T>> =
        if (this.inner.tryWrite()) {
            Result.Ok(RwLockWriteGuard.new(this))
        } else {
            Result.Err(WouldBlock())
        }

    /**
     * Consumes this `RwLock`, returning the underlying data.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(nonpoisonRwlock)
     * public fun doctestEntry() {
     *     val lock = RwLock.new("")
     *     run {
     *         var s = lock.write()
     *         s = "modified".toOwned()
     *     }
     *     check(lock.intoInner() == "modified")
     * }
     * ```
     */
    public open fun intoInner(): T = this.data.intoInner()

    /**
     * Returns a mutable reference to the underlying data.
     *
     * Since this call borrows the `RwLock` mutably, no actual locking needs to
     * take place -- the mutable borrow statically guarantees no new locks can be acquired
     * while this reference exists. Note that this method does not clear any previously abandoned
     * locks (e.g., via [forget] on a [RwLockReadGuard] or [RwLockWriteGuard]).
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(nonpoisonRwlock)
     * public fun doctestEntry() {
     *     var lock = RwLock.new(0)
     *     lock.getMut() = 10
     *     check(lock.read() == 10)
     * }
     * ```
     */
    public open fun getMut(): kotlin.reflect.KMutableProperty0<T> = this.data.getMut()

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    /**
     * Returns a raw pointer to the underlying data.
     *
     * The returned pointer is always non-null and properly aligned, but it is
     * the user's responsibility to ensure that any reads and writes through it
     * are properly synchronized to avoid data races, and that it is not read
     * or written through after the lock is dropped.
     */
    public open fun dataPtr(): MutPtr = this.data.fieldStorage

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    /**
     * Locks this `RwLock` with shared read access to the underlying data by passing
     * a reference to the given closure.
     *
     * This method acquires the lock, calls the provided closure with a reference
     * to the data, and returns the result of the closure. The lock is released after
     * the closure completes, even if it panics.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(lockValueAccessors, nonpoisonRwlock)
     * public fun doctestEntry() {
     *     val rwlock = RwLock.new(2)
     *     val result = rwlock.with({ data -> data + 3 })
     *     check(result == 5)
     * }
     * ```
     */
    public open fun <R> with(f: (T) -> R): R {
        val guard = this.read()
        return try {
            f(guard.value)
        } finally {
            guard.drop()
        }
    }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    /**
     * Locks this `RwLock` with exclusive write access to the underlying data by passing
     * a mutable reference to the given closure.
     *
     * This method acquires the lock, calls the provided closure with a mutable reference
     * to the data, and returns the result of the closure. The lock is released after
     * the closure completes, even if it panics.
     *
     * # Examples
     *
     * ```kotlin
     * import std.sync.nonpoison.RwLock
     *
     * @feature(lockValueAccessors, nonpoisonRwlock)
     * public fun doctestEntry() {
     *     val rwlock = RwLock.new(2)
     *     val result = rwlock.withMut({ data ->
     *         data += 3
     *         data + 5
     *     })
     *     check(rwlock.read() == 5)
     *     check(result == 10)
     * }
     * ```
     */
    public open fun <R> withMut(f: (T) -> R): R {
        val guard = this.write()
        return try {
            f(guard.value)
        } finally {
            guard.drop()
        }
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> {
        val d = DebugStruct(f, "RwLock")
        when (val matchVal = this.tryRead()) {
            is Result.Ok<*, *> -> {
                val guard = matchVal.okValue()
                try {
                    d.field("data", guard.deref())
                } finally {
                    guard.drop()
                }
            }
            else -> {
                d.field("data", "<locked>")
            }
        }
        d.finishNonExhaustive()
        return Result.Ok(Unit)
    }

    public companion object {
        /**
         * Creates a new instance of an `RwLock<T>` which is unlocked.
         *
         * # Examples
         *
         * ```kotlin
         * import std.sync.nonpoison.RwLock
         *
         * @feature(nonpoisonRwlock)
         * public fun doctestEntry() {
         *     val lock = RwLock.new(5)
         * }
         * ```
         */
        public fun <T> new(t: T): RwLock<T> =
            RwLock(
                inner =
                    io.github.kotlinmania.rustlang.std.sys.sync.rwlock.futex.RwLock
                        .new(),
                data = UnsafeCell(t),
            )

        /**
         * Creates a new `RwLock<T>`, with the `Default` value for T.
         */
        public fun <T> default(defaultTFn: () -> T): RwLock<T> = RwLock.new(defaultTFn())

        /**
         * Creates a new instance of an `RwLock<T>` which is unlocked.
         * This is equivalent to [RwLock.new].
         */
        public fun <T> from(t: T): RwLock<T> = RwLock.new(t)
    }
}

// ///////////////////////////////////////////////////////////////////////////////////////////////
// Guards
// ///////////////////////////////////////////////////////////////////////////////////////////////

/**
 * RAII structure used to release the shared read access of a lock when
 * dropped.
 *
 * This structure is created by the [read] and [tryRead] methods on
 * [RwLock].
 *
 * [read]: RwLock.read
 * [tryRead]: RwLock.tryRead
 */
public open class RwLockReadGuard<T>(
    private val valueGetter: () -> T,
    /**
     * A reference to the internal [sys.RwLock] that we have read-locked.
     */
    public var innerLock: io.github.kotlinmania.rustlang.std.sys.sync.rwlock.futex.RwLock,
) : Drop,
    KmForgettableResource,
    AutoCloseable {
    private var released: Boolean = false
    private val cleaner: KmResourceCleaner =
        run {
            val inner = innerLock
            kmRegisterResourceCleaner(this) { inner.readUnlock() }
        }

    public val value: T
        get() = valueGetter()

    override fun close() {
        this.drop()
    }

    override fun disarmCleaner() {
        this.released = true
        this.cleaner.disarmCleaner()
    }

    public fun <R> use(block: (RwLockReadGuard<T>) -> R): R =
        try {
            block(this)
        } finally {
            this.drop()
        }

    public override fun drop() {
        if (!this.released) {
            this.released = true
            this.cleaner.disarmCleaner()
            this.innerLock.readUnlock()
        }
    }

    public open fun deref(): T = valueGetter()

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.deref().toString())
            Result.Ok(Unit)
        }

    public open fun fmtDisplay(f: StringBuilder): Result<Unit, Unit> = this.fmt(f)

    public companion object {
        /**
         * Creates a new instance of `RwLockReadGuard<T>` from a `RwLock<T>`.
         *
         * # Safety
         *
         * This function is safe if and only if the same thread has successfully and safely called
         * `lock.inner.read()`, `lock.inner.tryRead()`, or `lock.inner.downgrade()` before
         * instantiating this object.
         */
        public fun <T> new(lock: RwLock<T>): RwLockReadGuard<T> = RwLockReadGuard(valueGetter = { lock.data.value }, innerLock = lock.inner)

        // @unstable(feature = "nonpoisonRwlock", issue = "134645")

        /**
         * Makes a [MappedRwLockReadGuard] for a component of the borrowed data, e.g.
         * an enum variant.
         *
         * The `RwLock` is already locked for reading, so this cannot fail.
         *
         * This is an associated function that needs to be used as
         * `RwLockReadGuard.map(...)`. A method would interfere with methods of
         * the same name on the contents of the `RwLockReadGuard` used through
         * `Deref`.
         *
         * # Panics
         *
         * If the closure panics, the guard will be dropped (unlocked).
         */
        public fun <T, U> map(orig: RwLockReadGuard<T>, f: (T) -> U): MappedRwLockReadGuard<U> {
            val mapped =
                try {
                    f(orig.deref())
                } catch (t: Throwable) {
                    orig.drop()
                    throw t
                }
            val inner = orig.innerLock
            orig.disarmCleaner()
            return MappedRwLockReadGuard(valueGetter = { mapped }, innerLock = inner)
        }

        // @unstable(feature = "nonpoisonRwlock", issue = "134645")

        /**
         * Makes a [MappedRwLockReadGuard] for a component of the borrowed data. The
         * original guard is returned as an `Err(...)` if the closure returns
         * `None`.
         *
         * The `RwLock` is already locked for reading, so this cannot fail.
         *
         * This is an associated function that needs to be used as
         * `RwLockReadGuard.filterMap(...)`. A method would interfere with methods
         * of the same name on the contents of the `RwLockReadGuard` used through
         * `Deref`.
         *
         * # Panics
         *
         * If the closure panics, the guard will be dropped (unlocked).
         */
        public fun <T, U> filterMap(orig: RwLockReadGuard<T>, f: (T) -> U?): Result<MappedRwLockReadGuard<U>, RwLockReadGuard<T>> {
            val matched =
                try {
                    f(orig.deref())
                } catch (t: Throwable) {
                    orig.drop()
                    throw t
                }
            return if (matched == null) {
                Result.Err(orig)
            } else {
                val mapped: U = matched
                val inner = orig.innerLock
                orig.disarmCleaner()
                Result.Ok(MappedRwLockReadGuard(valueGetter = { mapped }, innerLock = inner))
            }
        }
    }
}

/**
 * RAII structure used to release the exclusive write access of a lock when
 * dropped.
 *
 * This structure is created by the [write] and [tryWrite] methods
 * on [RwLock].
 *
 * [write]: RwLock.write
 * [tryWrite]: RwLock.tryWrite
 */
public open class RwLockWriteGuard<T>(
    /**
     * A reference to the [RwLock] that we have write-locked.
     */
    public var lock: RwLock<T>,
) : Drop,
    KmForgettableResource,
    AutoCloseable {
    private var released: Boolean = false
    private val cleaner: KmResourceCleaner =
        run {
            val inner = lock.inner
            kmRegisterResourceCleaner(this) { inner.writeUnlock() }
        }

    public var value: T
        get() = this.lock.data.value
        set(v) {
            this.lock.data.value = v
        }

    override fun close() {
        this.drop()
    }

    override fun disarmCleaner() {
        this.released = true
        this.cleaner.disarmCleaner()
    }

    public fun <R> use(block: (RwLockWriteGuard<T>) -> R): R =
        try {
            block(this)
        } finally {
            this.drop()
        }

    public override fun drop() {
        if (!this.released) {
            this.released = true
            this.cleaner.disarmCleaner()
            this.lock.inner.writeUnlock()
        }
    }

    public open fun deref(): T = this.lock.data.value

    public open fun derefMut(): T = this.lock.data.value

    public open fun set(value: T) {
        this.lock.data.value = value
    }

    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.deref().toString())
            Result.Ok(Unit)
        }

    public open fun fmtDisplay(f: StringBuilder): Result<Unit, Unit> = this.fmt(f)

    public companion object {
        /**
         * Creates a new instance of `RwLockWriteGuard<T>` from a `RwLock<T>`.
         *
         * # Safety
         *
         * This function is safe if and only if the same thread has successfully and safely called
         * `lock.inner.write()`, `lock.inner.tryWrite()`, or `lock.inner.tryUpgrade` before
         * instantiating this object.
         */
        public fun <T> new(lock: RwLock<T>): RwLockWriteGuard<T> = RwLockWriteGuard(lock = lock)

        /**
         * Downgrades a write-locked `RwLockWriteGuard` into a read-locked [RwLockReadGuard].
         *
         * Since we have the `RwLockWriteGuard`, the [RwLock] must already be locked for writing, so
         * this method cannot fail.
         *
         * After downgrading, other readers will be allowed to read the protected data.
         *
         * # Examples
         *
         * `downgrade` takes ownership of the `RwLockWriteGuard` and returns a [RwLockReadGuard].
         *
         * ```kotlin
         * import std.sync.nonpoison.RwLock
         * import std.sync.nonpoison.RwLockWriteGuard
         *
         * @feature(nonpoisonRwlock)
         * public fun doctestEntry() {
         *     val rw = RwLock.new(0)
         *     var writeGuard = rw.write()
         *     writeGuard = 42
         *     val readGuard = RwLockWriteGuard.downgrade(writeGuard)
         *     check(42 == readGuard)
         * }
         * ```
         *
         * `downgrade` will _atomically_ change the state of the [RwLock] from exclusive mode into
         * shared mode. This means that it is impossible for another writing thread to get in between a
         * thread calling `downgrade` and any reads it performs after downgrading.
         *
         * ```kotlin
         * import std.sync.nonpoison.RwLock
         * import std.sync.nonpoison.RwLockWriteGuard
         *
         * @feature(nonpoisonRwlock)
         * public fun doctestEntry() {
         *     val rw = RwLock.new(1)
         *     // Put the lock in write mode.
         *     var mainWriteGuard = rw.write()
         *     val rwClone = rw.clone()
         *     val evilHandle = spawn({
         *         // This will not return until the main thread drops the `mainReadGuard`.
         *         var evilGuard = rwClone.write()
         *         check(evilGuard == 2)
         *         evilGuard = 3
         *     })
         *     mainWriteGuard = 2
         *     // Atomically downgrade the write guard into a read guard.
         *     val mainReadGuard = RwLockWriteGuard.downgrade(mainWriteGuard)
         *     // Since `downgrade` is atomic, the writer thread cannot have changed the protected data.
         *     check(mainReadGuard == 2)
         * }
         * ```
         */
        public fun <T> downgrade(s: RwLockWriteGuard<T>): RwLockReadGuard<T> {
            val lock = s.lock
            s.disarmCleaner()
            lock.inner.downgrade()
            return RwLockReadGuard.new(lock)
        }

        // @unstable(feature = "nonpoisonRwlock", issue = "134645")

        /**
         * Makes a [MappedRwLockWriteGuard] for a component of the borrowed data, e.g.
         * an enum variant.
         *
         * The `RwLock` is already locked for writing, so this cannot fail.
         *
         * This is an associated function that needs to be used as
         * `RwLockWriteGuard.map(...)`. A method would interfere with methods of
         * the same name on the contents of the `RwLockWriteGuard` used through
         * `Deref`.
         *
         * # Panics
         *
         * If the closure panics, the guard will be dropped (unlocked).
         */
        public fun <T, U> map(orig: RwLockWriteGuard<T>, f: (T) -> U): MappedRwLockWriteGuard<U> {
            var mapped =
                try {
                    f(orig.derefMut())
                } catch (t: Throwable) {
                    orig.drop()
                    throw t
                }
            val inner = orig.lock.inner
            orig.disarmCleaner()
            return MappedRwLockWriteGuard(valueGetter = { mapped }, valueSetter = { mapped = it }, innerLock = inner)
        }

        // @unstable(feature = "nonpoisonRwlock", issue = "134645")

        /**
         * Makes a [MappedRwLockWriteGuard] for a component of the borrowed data. The
         * original guard is returned as an `Err(...)` if the closure returns
         * `None`.
         *
         * The `RwLock` is already locked for writing, so this cannot fail.
         *
         * This is an associated function that needs to be used as
         * `RwLockWriteGuard.filterMap(...)`. A method would interfere with methods
         * of the same name on the contents of the `RwLockWriteGuard` used through
         * `Deref`.
         *
         * # Panics
         *
         * If the closure panics, the guard will be dropped (unlocked).
         */
        public fun <T, U> filterMap(orig: RwLockWriteGuard<T>, f: (T) -> U?): Result<MappedRwLockWriteGuard<U>, RwLockWriteGuard<T>> {
            val matched =
                try {
                    f(orig.derefMut())
                } catch (t: Throwable) {
                    orig.drop()
                    throw t
                }
            return if (matched == null) {
                Result.Err(orig)
            } else {
                var mapped: U = matched
                val inner = orig.lock.inner
                orig.disarmCleaner()
                Result.Ok(MappedRwLockWriteGuard(valueGetter = { mapped }, valueSetter = { mapped = it }, innerLock = inner))
            }
        }
    }
}

// @unstable(feature = "nonpoisonRwlock", issue = "134645")

/**
 * RAII structure used to release the shared read access of a lock when
 * dropped, which can point to a subfield of the protected data.
 *
 * This structure is created by the [map] and [filterMap] methods
 * on [RwLockReadGuard].
 *
 * [map]: RwLockReadGuard.map
 * [filterMap]: RwLockReadGuard.filterMap
 */
public open class MappedRwLockReadGuard<T>(
    private val valueGetter: () -> T,
    /**
     * A reference to the internal [sys.RwLock] that we have read-locked.
     */
    public var innerLock: io.github.kotlinmania.rustlang.std.sys.sync.rwlock.futex.RwLock,
) : Drop,
    KmForgettableResource,
    AutoCloseable {
    private var released: Boolean = false
    private val cleaner: KmResourceCleaner =
        run {
            val inner = innerLock
            kmRegisterResourceCleaner(this) { inner.readUnlock() }
        }

    public val value: T
        get() = valueGetter()

    override fun close() {
        this.drop()
    }

    override fun disarmCleaner() {
        this.released = true
        this.cleaner.disarmCleaner()
    }

    public fun <R> use(block: (MappedRwLockReadGuard<T>) -> R): R =
        try {
            block(this)
        } finally {
            this.drop()
        }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")
    public override fun drop() {
        if (!this.released) {
            this.released = true
            this.cleaner.disarmCleaner()
            this.innerLock.readUnlock()
        }
    }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")
    public open fun deref(): T = valueGetter()

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")
    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.deref().toString())
            Result.Ok(Unit)
        }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")
    public open fun fmtDisplay(f: StringBuilder): Result<Unit, Unit> = this.fmt(f)

    public companion object {
        // @unstable(feature = "nonpoisonRwlock", issue = "134645")

        /**
         * Makes a [MappedRwLockReadGuard] for a component of the borrowed data,
         * e.g. an enum variant.
         *
         * The `RwLock` is already locked for reading, so this cannot fail.
         *
         * This is an associated function that needs to be used as
         * `MappedRwLockReadGuard.map(...)`. A method would interfere with
         * methods of the same name on the contents of the `MappedRwLockReadGuard`
         * used through `Deref`.
         *
         * # Panics
         *
         * If the closure panics, the guard will be dropped (unlocked).
         */
        public fun <T, U> map(orig: MappedRwLockReadGuard<T>, f: (T) -> U): MappedRwLockReadGuard<U> {
            val mapped =
                try {
                    f(orig.deref())
                } catch (t: Throwable) {
                    orig.drop()
                    throw t
                }
            val inner = orig.innerLock
            orig.disarmCleaner()
            return MappedRwLockReadGuard(valueGetter = { mapped }, innerLock = inner)
        }

        // @unstable(feature = "nonpoisonRwlock", issue = "134645")

        /**
         * Makes a [MappedRwLockReadGuard] for a component of the borrowed data.
         * The original guard is returned as an `Err(...)` if the closure returns
         * `None`.
         *
         * The `RwLock` is already locked for reading, so this cannot fail.
         *
         * This is an associated function that needs to be used as
         * `MappedRwLockReadGuard.filterMap(...)`. A method would interfere with
         * methods of the same name on the contents of the `MappedRwLockReadGuard`
         * used through `Deref`.
         *
         * # Panics
         *
         * If the closure panics, the guard will be dropped (unlocked).
         */
        public fun <T, U> filterMap(orig: MappedRwLockReadGuard<T>, f: (T) -> U?): Result<MappedRwLockReadGuard<U>, MappedRwLockReadGuard<T>> {
            val matched =
                try {
                    f(orig.deref())
                } catch (t: Throwable) {
                    orig.drop()
                    throw t
                }
            return if (matched == null) {
                Result.Err(orig)
            } else {
                val mapped: U = matched
                val inner = orig.innerLock
                orig.disarmCleaner()
                Result.Ok(MappedRwLockReadGuard(valueGetter = { mapped }, innerLock = inner))
            }
        }
    }
}

// @unstable(feature = "nonpoisonRwlock", issue = "134645")

/**
 * RAII structure used to release the exclusive write access of a lock when
 * dropped, which can point to a subfield of the protected data.
 *
 * This structure is created by the [map] and [filterMap] methods
 * on [RwLockWriteGuard].
 *
 * [map]: RwLockWriteGuard.map
 * [filterMap]: RwLockWriteGuard.filterMap
 */
public open class MappedRwLockWriteGuard<T>(
    private val valueGetter: () -> T,
    private val valueSetter: (T) -> Unit,
    /**
     * A reference to the internal [sys.RwLock] that we have write-locked.
     */
    public var innerLock: io.github.kotlinmania.rustlang.std.sys.sync.rwlock.futex.RwLock,
) : Drop,
    KmForgettableResource,
    AutoCloseable {
    private var released: Boolean = false
    private val cleaner: KmResourceCleaner =
        run {
            val inner = innerLock
            kmRegisterResourceCleaner(this) { inner.writeUnlock() }
        }

    public var value: T
        get() = valueGetter()
        set(v) {
            valueSetter(v)
        }

    override fun close() {
        this.drop()
    }

    override fun disarmCleaner() {
        this.released = true
        this.cleaner.disarmCleaner()
    }

    public fun <R> use(block: (MappedRwLockWriteGuard<T>) -> R): R =
        try {
            block(this)
        } finally {
            this.drop()
        }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")
    public override fun drop() {
        if (!this.released) {
            this.released = true
            this.cleaner.disarmCleaner()
            this.innerLock.writeUnlock()
        }
    }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")
    public open fun deref(): T = valueGetter()

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")
    public open fun derefMut(): T = valueGetter()

    public open fun set(value: T) {
        valueSetter(value)
    }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")
    public open fun fmt(f: StringBuilder): Result<Unit, Unit> =
        run {
            f.append(this.deref().toString())
            Result.Ok(Unit)
        }

    // @unstable(feature = "nonpoisonRwlock", issue = "134645")
    public open fun fmtDisplay(f: StringBuilder): Result<Unit, Unit> = this.fmt(f)

    public companion object {
        // @unstable(feature = "nonpoisonRwlock", issue = "134645")

        /**
         * Makes a [MappedRwLockWriteGuard] for a component of the borrowed data,
         * e.g. an enum variant.
         *
         * The `RwLock` is already locked for writing, so this cannot fail.
         *
         * This is an associated function that needs to be used as
         * `MappedRwLockWriteGuard.map(...)`. A method would interfere with
         * methods of the same name on the contents of the `MappedRwLockWriteGuard`
         * used through `Deref`.
         *
         * # Panics
         *
         * If the closure panics, the guard will be dropped (unlocked).
         */
        public fun <T, U> map(orig: MappedRwLockWriteGuard<T>, f: (T) -> U): MappedRwLockWriteGuard<U> {
            var mapped =
                try {
                    f(orig.derefMut())
                } catch (t: Throwable) {
                    orig.drop()
                    throw t
                }
            val inner = orig.innerLock
            orig.disarmCleaner()
            return MappedRwLockWriteGuard(valueGetter = { mapped }, valueSetter = { mapped = it }, innerLock = inner)
        }

        // @unstable(feature = "nonpoisonRwlock", issue = "134645")

        /**
         * Makes a [MappedRwLockWriteGuard] for a component of the borrowed data.
         * The original guard is returned as an `Err(...)` if the closure returns
         * `None`.
         *
         * The `RwLock` is already locked for writing, so this cannot fail.
         *
         * This is an associated function that needs to be used as
         * `MappedRwLockWriteGuard.filterMap(...)`. A method would interfere with
         * methods of the same name on the contents of the `MappedRwLockWriteGuard`
         * used through `Deref`.
         *
         * # Panics
         *
         * If the closure panics, the guard will be dropped (unlocked).
         */
        public fun <T, U> filterMap(orig: MappedRwLockWriteGuard<T>, f: (T) -> U?): Result<MappedRwLockWriteGuard<U>, MappedRwLockWriteGuard<T>> {
            val matched =
                try {
                    f(orig.derefMut())
                } catch (t: Throwable) {
                    orig.drop()
                    throw t
                }
            return if (matched == null) {
                Result.Err(orig)
            } else {
                var mapped: U = matched
                val inner = orig.innerLock
                orig.disarmCleaner()
                Result.Ok(MappedRwLockWriteGuard(valueGetter = { mapped }, valueSetter = { mapped = it }, innerLock = inner))
            }
        }
    }
}
