// port-lint: source hash/sip.rs
package io.github.kotlinmania.rustlang.core.hash.sip

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.mem.AddressableLocal
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.sizeOf
import io.github.kotlinmania.rustlang.core.num.rotateLeft
import io.github.kotlinmania.rustlang.core.num.toLe
import io.github.kotlinmania.rustlang.core.num.wrappingAdd
import io.github.kotlinmania.rustlang.core.panicking.AssertKind
import io.github.kotlinmania.rustlang.core.panicking.assertFailed
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.constptr.add
import io.github.kotlinmania.rustlang.core.ptr.copyNonoverlapping
import io.github.kotlinmania.rustlang.core.slice.asPtr
import io.github.kotlinmania.rustlang.core.slice.getUnchecked
import io.github.kotlinmania.rustlang.core.toUsize

// An implementation of SipHash.
//
// Loads an integer of the desired type from a byte stream, in LE order. Uses
// `copyNonoverlapping` to let the compiler generate the most efficient way
// to load it from a possibly unaligned address.
//
// Safety: this performs unchecked indexing of `$ buf` at
// `$ i .. $ i + sizeOf<$ intTy>()`, so that must be in-bounds.

/**
 * An implementation of SipHash 1-3.
 *
 * This is currently the default hashing function used by standard library
 * (e.g., `collections.HashMap` uses it by default).
 *
 * See: <https://github.com/veorq/SipHash>
 */
public open class SipHasher13 internal constructor(
    hasherCtorArg: Hasher<Sip13Rounds>,
) {
    public var hasher: Hasher<Sip13Rounds> = hasherCtorArg
        internal set

    public open fun clone(): SipHasher13 = SipHasher13(hasher)

    public open fun write(msg: List<UByte>) {
        this.hasher.write(msg, { wArg0 -> Sip13Rounds.cRounds(wArg0) })
    }

    public open fun writeStr(s: String) {
        this.hasher.writeStr(s, { wArg0 -> Sip13Rounds.cRounds(wArg0) })
    }

    public open fun finish(): ULong = this.hasher.finish({ wArg0 -> Sip13Rounds.cRounds(wArg0) }, { wArg0 -> Sip13Rounds.dRounds(wArg0) })

    public companion object {
        public operator fun invoke(
            hasher: Hasher<Sip13Rounds>,
        ): SipHasher13 =
            SipHasher13(
                hasherCtorArg = hasher,
            )

        /**
         * Creates a new `SipHasher13` with the two initial keys set to 0.
         */
        public fun new(): SipHasher13 = SipHasher13.newWithKeys(0uL, 0uL)

        /**
         * Creates a `SipHasher13` that is keyed off the provided keys.
         */
        public fun newWithKeys(key0: ULong, key1: ULong): SipHasher13 = SipHasher13(hasher = Hasher.newWithKeys(key0, key1))
    }
}

/**
 * An implementation of SipHash 2-4.
 *
 * See: <https://github.com/veorq/SipHash>
 */
public open class SipHasher24 internal constructor(
    hasherCtorArg: Hasher<Sip24Rounds>,
) {
    public var hasher: Hasher<Sip24Rounds> = hasherCtorArg
        internal set

    public open fun clone(): SipHasher24 = SipHasher24(hasher)

    public companion object {
        public operator fun invoke(
            hasher: Hasher<Sip24Rounds>,
        ): SipHasher24 =
            SipHasher24(
                hasherCtorArg = hasher,
            )
    }
}

/**
 * An implementation of SipHash 2-4.
 *
 * See: <https://github.com/veorq/SipHash>
 *
 * SipHash is a general-purpose hashing function: it runs at a good
 * speed (competitive with Spooky and City) and permits strong _keyed_
 * hashing. This lets you key your hash tables from a strong RNG, such as
 * [`rand.os.OsRng`](https://docs.rs/rand/latest/rand/rngs/struct.OsRng.html).
 *
 * Although the SipHash algorithm is considered to be generally strong,
 * it is not intended for cryptographic purposes. As such, all
 * cryptographic uses of this implementation are _strongly discouraged_.
 */
public open class SipHasher(
    public var value: SipHasher24,
) {
    public var field0: SipHasher24
        get() = value
        set(v) {
            value = v
        }

    public open fun clone(): SipHasher = SipHasher(value)

    public open fun write(msg: List<UByte>) {
        this.value.hasher.write(msg, { wArg0 -> Sip24Rounds.cRounds(wArg0) })
    }

    public open fun writeStr(s: String) {
        this.value.hasher.writeStr(s, { wArg0 -> Sip24Rounds.cRounds(wArg0) })
    }

    public open fun finish(): ULong = this.value.hasher.finish({ wArg0 -> Sip24Rounds.cRounds(wArg0) }, { wArg0 -> Sip24Rounds.dRounds(wArg0) })

    public companion object {
        /**
         * Creates a new `SipHasher` with the two initial keys set to 0.
         */
        public fun new(): SipHasher = SipHasher.newWithKeys(0uL, 0uL)

        /**
         * Creates a `SipHasher` that is keyed off the provided keys.
         */
        public fun newWithKeys(key0: ULong, key1: ULong): SipHasher = SipHasher(SipHasher24(hasher = Hasher.newWithKeys(key0, key1)))
    }
}

public open class Hasher<S : Sip>(
    public var k0: ULong,
    public var k1: ULong,
    public var length: Usize,
    // how many bytes we've processed
    public var state: State,
    // hash State
    public var tail: ULong,
    // unprocessed bytes le
    public var ntail: Usize,
    // how many bytes in tail are valid
    public var marker: Unit,
) {
    public open fun reset() {
        this.length = Usize.ZERO
        this.state.v0 = this.k0 xor 0x736f6d6570736575uL
        this.state.v1 = this.k1 xor 0x646f72616e646f6duL
        this.state.v2 = this.k0 xor 0x6c7967656e657261uL
        this.state.v3 = this.k1 xor 0x7465646279746573uL
        this.ntail = Usize.ZERO
    }

    // Note: no integer hashing methods (`writeU *`, `writeI *`) are defined
    // for this type. We could add them, copy the `shortWrite` implementation
    // in librustcDataStructures/sip128.rs, and add `writeU *`/`writeI *`
    // methods to `SipHasher`, `SipHasher13`, and `DefaultHasher`. This would
    // greatly speed up integer hashing by those hashers, at the cost of
    // slightly slowing down compile speeds on some benchmarks. See #69152 for
    // details.
    public open fun write(msg: List<UByte>, cRoundsSFn: (State) -> Unit) {
        val length = msg.size.toUsize()
        this.length += length
        var needed = Usize.ZERO
        if (this.ntail != Usize.ZERO) {
            needed = 8.toUsize() - this.ntail
            // SAFETY: `cmp.min(length, needed)` is guaranteed to not be over `length`
            this.tail = this.tail or (u8to64Le(msg, Usize.ZERO, minOf(length, needed)) shl (8 * this.ntail.toIndex()))
            if (length < needed) {
                this.ntail += length
                return
            } else {
                this.state.v3 = this.state.v3 xor this.tail
                cRoundsSFn(this.state)
                this.state.v0 = this.state.v0 xor this.tail
                this.ntail = Usize.ZERO
            }
        }
        // Buffered tail is now flushed, process new input.
        val len = length - needed
        val left = len and 0x7u.toUsize()
        // len % 8
        var i = needed
        while (i < len - left) {
            // SAFETY: because `len - left` is the biggest multiple of 8 under
            // `len`, and because `i` starts at `needed` where `len` is `length - needed`,
            // `i + 8` is guaranteed to be less than or equal to `length`.
            val mi =
                run {
                    if (false) {
                        check(i + sizeOf<ULong>(typeLayoutT = PrimitiveLayouts.U64) <= msg.size.toUsize())
                    }
                    val localStorageL1C0 = AddressableLocal(0.toULong(), PrimitiveLayouts.U64)
                    val data by localStorageL1C0
                    copyNonoverlapping<UByte>(msg.asPtr().add(i, PrimitiveLayouts.U8), (MutPtr(localStorageL1C0.asMutPtr().rawAddress)).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, sizeOf<ULong>(typeLayoutT = PrimitiveLayouts.U64), typeLayoutT = PrimitiveLayouts.U8)
                    data.toLe()
                }
            this.state.v3 = this.state.v3 xor mi
            cRoundsSFn(this.state)
            this.state.v0 = this.state.v0 xor mi
            i += 8.toUsize()
        }
        // SAFETY: `i` is now `needed + len.divEuclid(8) * 8`,
        // so `i + left` = `needed + len` = `length`, which is by
        // definition equal to `msg.len()`.
        this.tail = u8to64Le(msg, i, left)
        this.ntail = left
    }

    public open fun writeStr(s: String, cRoundsSFn: (State) -> Unit) {
        // This hasher works byte-wise, and `0xFF` cannot show up in a `String`,
        // so just hashing the one extra byte is enough to be prefix-free.
        this.write(s.encodeToByteArray().map { it.toUByte() }, cRoundsSFn)
        this.writeU8(0xFFu.toUByte(), cRoundsSFn)
    }

    public open fun finish(cRoundsSFn: (State) -> Unit, dRoundsSFn: (State) -> Unit): ULong {
        val state = this.state
        val b: ULong = ((this.length.toULong() and 0xffuL) shl 56) or this.tail
        state.v3 = state.v3 xor b
        cRoundsSFn(state)
        state.v0 = state.v0 xor b
        state.v2 = state.v2 xor 0xffuL
        dRoundsSFn(state)
        return state.v0 xor state.v1 xor state.v2 xor state.v3
    }

    /**
     * Writes a single `UByte` into this hasher.
     */
    public open fun writeU8(i: UByte, cRoundsSFn: (State) -> Unit) {
        this.write(listOf(i), cRoundsSFn)
    }

    public open fun clone(): Hasher<S> = Hasher<S>(k0 = this.k0, k1 = this.k1, length = this.length, state = this.state, tail = this.tail, ntail = this.ntail, marker = this.marker)

    public companion object {
        public fun <S : Sip> typeLayout(): TypeLayout<Hasher<S>> =
            object : TypeLayout<Hasher<S>> {
                override val alignBytes: Long = 8L
                override val sizeBytes: Long = 64L + PrimitiveLayouts.USIZE.sizeBytes
                override fun readNative(addr: Long): Hasher<S> =
                    Hasher(
                        (PrimitiveLayouts.U64).readNative(addr),
                        (PrimitiveLayouts.U64).readNative(addr + 8L),
                        (PrimitiveLayouts.USIZE).readNative(addr + 16L),
                        (State.typeLayout()).readNative(addr + 24L),
                        (PrimitiveLayouts.U64).readNative(addr + 56L),
                        (PrimitiveLayouts.USIZE).readNative(addr + 64L),
                        (PrimitiveLayouts.UNIT).readNative(addr + 64L + PrimitiveLayouts.USIZE.sizeBytes),
                    )
                override fun writeNative(addr: Long, value: Hasher<S>) {
                    (PrimitiveLayouts.U64).writeNative(addr, value.k0)
                    (PrimitiveLayouts.U64).writeNative(addr + 8L, value.k1)
                    (PrimitiveLayouts.USIZE).writeNative(addr + 16L, value.length)
                    (State.typeLayout()).writeNative(addr + 24L, value.state)
                    (PrimitiveLayouts.U64).writeNative(addr + 56L, value.tail)
                    (PrimitiveLayouts.USIZE).writeNative(addr + 64L, value.ntail)
                    (PrimitiveLayouts.UNIT).writeNative(addr + 64L + PrimitiveLayouts.USIZE.sizeBytes, value.marker)
                }
                override fun readBytes(buf: ByteArray, offset: Int): Hasher<S> =
                    Hasher(
                        (PrimitiveLayouts.U64).readBytes(buf, offset),
                        (PrimitiveLayouts.U64).readBytes(buf, offset + 8),
                        (PrimitiveLayouts.USIZE).readBytes(buf, offset + 16),
                        (State.typeLayout()).readBytes(buf, offset + 24),
                        (PrimitiveLayouts.U64).readBytes(buf, offset + 56),
                        (PrimitiveLayouts.USIZE).readBytes(buf, offset + 64),
                        (PrimitiveLayouts.UNIT).readBytes(buf, offset + 64 + PrimitiveLayouts.USIZE.sizeBytes.toInt()),
                    )
                override fun writeBytes(buf: ByteArray, offset: Int, value: Hasher<S>) {
                    (PrimitiveLayouts.U64).writeBytes(buf, offset, value.k0)
                    (PrimitiveLayouts.U64).writeBytes(buf, offset + 8, value.k1)
                    (PrimitiveLayouts.USIZE).writeBytes(buf, offset + 16, value.length)
                    (State.typeLayout()).writeBytes(buf, offset + 24, value.state)
                    (PrimitiveLayouts.U64).writeBytes(buf, offset + 56, value.tail)
                    (PrimitiveLayouts.USIZE).writeBytes(buf, offset + 64, value.ntail)
                    (PrimitiveLayouts.UNIT).writeBytes(buf, offset + 64 + PrimitiveLayouts.USIZE.sizeBytes.toInt(), value.marker)
                }
            }

        public fun <S : Sip> newWithKeys(key0: ULong, key1: ULong): Hasher<S> {
            val state = Hasher<S>(k0 = key0, k1 = key1, length = Usize.ZERO, state = State(v0 = 0uL, v1 = 0uL, v2 = 0uL, v3 = 0uL), tail = 0uL, ntail = Usize.ZERO, marker = Unit)
            state.reset()
            return state
        }

        /**
         * Creates a `Hasher<S>` with the two initial keys set to 0.
         */
        public fun <S : Sip> default(): Hasher<S> = Hasher.newWithKeys(0uL, 0uL)
    }
}

public open class State(
    // v0, v2 and v1, v3 show up in pairs in the algorithm,
    // and simd implementations of SipHash will use vectors
    // of v02 and v13. By placing them in this order in the struct,
    // the compiler can pick up on just a few simd optimizations by itself.
    public var v0: ULong,
    public var v2: ULong,
    public var v1: ULong,
    public var v3: ULong,
) {
    public open fun clone(): State = State(v0, v2, v1, v3)

    public companion object {
        public fun typeLayout(): TypeLayout<State> =
            object : TypeLayout<State> {
                override val alignBytes: Long = 8L
                override val sizeBytes: Long = 32L
                override fun readNative(addr: Long): State =
                    State(
                        (PrimitiveLayouts.U64).readNative(addr),
                        (PrimitiveLayouts.U64).readNative(addr + 8L),
                        (PrimitiveLayouts.U64).readNative(addr + 16L),
                        (PrimitiveLayouts.U64).readNative(addr + 24L),
                    )
                override fun writeNative(addr: Long, value: State) {
                    (PrimitiveLayouts.U64).writeNative(addr, value.v0)
                    (PrimitiveLayouts.U64).writeNative(addr + 8L, value.v2)
                    (PrimitiveLayouts.U64).writeNative(addr + 16L, value.v1)
                    (PrimitiveLayouts.U64).writeNative(addr + 24L, value.v3)
                }
                override fun readBytes(buf: ByteArray, offset: Int): State =
                    State(
                        (PrimitiveLayouts.U64).readBytes(buf, offset),
                        (PrimitiveLayouts.U64).readBytes(buf, offset + 8),
                        (PrimitiveLayouts.U64).readBytes(buf, offset + 16),
                        (PrimitiveLayouts.U64).readBytes(buf, offset + 24),
                    )
                override fun writeBytes(buf: ByteArray, offset: Int, value: State) {
                    (PrimitiveLayouts.U64).writeBytes(buf, offset, value.v0)
                    (PrimitiveLayouts.U64).writeBytes(buf, offset + 8, value.v2)
                    (PrimitiveLayouts.U64).writeBytes(buf, offset + 16, value.v1)
                    (PrimitiveLayouts.U64).writeBytes(buf, offset + 24, value.v3)
                }
            }
    }
}

/**
 * Loads a u64 using up to 7 bytes of a byte slice. It looks clumsy but the
 * `copyNonoverlapping` calls that occur (via `loadIntLe`) all have fixed
 * sizes and avoid calling `memcpy`, which is good for speed.
 *
 * Safety: this performs unchecked indexing of `buf` at `start .. start + len`, so
 * that must be in-bounds.
 */
public fun u8to64Le(buf: List<UByte>, start: Usize, len: Usize): ULong {
    if (false) {
        check(len < 8.toUsize())
    }
    var i = Usize.ZERO
    // current byte index (from LSB) in the output u64
    var out = 0uL
    if (i + 3.toUsize() < len) {
        // SAFETY: `i` cannot be greater than `len`, and the caller must guarantee
        // that the index start..start+len is in bounds.
        out =
            (
                run {
                    if (false) {
                        check(start + i + sizeOf<UInt>(typeLayoutT = PrimitiveLayouts.U32) <= buf.size.toUsize())
                    }
                    val localStorageL1C0 = AddressableLocal(0.toUInt(), PrimitiveLayouts.U32)
                    val data by localStorageL1C0
                    copyNonoverlapping<UByte>(buf.asPtr().add(start + i, PrimitiveLayouts.U8), (MutPtr(localStorageL1C0.asMutPtr().rawAddress)).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, sizeOf<UInt>(typeLayoutT = PrimitiveLayouts.U32), typeLayoutT = PrimitiveLayouts.U8)
                    data.toLe()
                }
            ).toULong()
        i += 4.toUsize()
    }
    if (i + 1.toUsize() < len) {
        // SAFETY: same as above.
        out = out or (
            (
                (
                    run {
                        if (false) {
                            check(start + i + sizeOf<UShort>(typeLayoutT = PrimitiveLayouts.U16) <= buf.size.toUsize())
                        }
                        val localStorageL1C0 = AddressableLocal(0.toUShort(), PrimitiveLayouts.U16)
                        val data1 by localStorageL1C0
                        copyNonoverlapping<UByte>(buf.asPtr().add(start + i, PrimitiveLayouts.U8), (MutPtr(localStorageL1C0.asMutPtr().rawAddress)).let { ptrSrc -> MutPtr(ptrSrc.rawAddress, ptrSrc.rawMeta) }, sizeOf<UShort>(typeLayoutT = PrimitiveLayouts.U16), typeLayoutT = PrimitiveLayouts.U8)
                        data1.toLe()
                    }
                ).toULong()
            ) shl (i.toIndex() * 8)
        )
        i += 2.toUsize()
    }
    if (i < len) {
        // SAFETY: same as above.
        out = out or (((buf.getUnchecked(start + i)).toULong()) shl (i.toIndex() * 8))
        i += Usize.ONE
    }
    if (false) {
        when (val matchVal = Pair(i, len)) {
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
    return out
}

public interface Sip {
    public fun cRounds(arg0: State)

    public fun dRounds(arg0: State)
}

public open class Sip13Rounds : Sip {
    public open fun clone(): Sip13Rounds = Sip13Rounds()

    public override fun cRounds(arg0: State) {
        Companion.cRounds(arg0)
    }

    public override fun dRounds(arg0: State) {
        Companion.dRounds(arg0)
    }

    public companion object {
        public fun typeLayout(): TypeLayout<Sip13Rounds> =
            object : TypeLayout<Sip13Rounds> {
                override val alignBytes: Long = 1L
                override val sizeBytes: Long = 0L
                override fun readNative(addr: Long): Sip13Rounds =
                    Sip13Rounds()
                override fun writeNative(addr: Long, value: Sip13Rounds) {
                }
                override fun readBytes(buf: ByteArray, offset: Int): Sip13Rounds =
                    Sip13Rounds()
                override fun writeBytes(buf: ByteArray, offset: Int, value: Sip13Rounds) {
                }
            }

        public fun cRounds(state: State) {
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
        }

        public fun dRounds(state: State) {
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
        }
    }
}

public open class Sip24Rounds : Sip {
    public open fun clone(): Sip24Rounds = Sip24Rounds()

    public override fun cRounds(arg0: State) {
        Companion.cRounds(arg0)
    }

    public override fun dRounds(arg0: State) {
        Companion.dRounds(arg0)
    }

    public companion object {
        public fun typeLayout(): TypeLayout<Sip24Rounds> =
            object : TypeLayout<Sip24Rounds> {
                override val alignBytes: Long = 1L
                override val sizeBytes: Long = 0L
                override fun readNative(addr: Long): Sip24Rounds =
                    Sip24Rounds()
                override fun writeNative(addr: Long, value: Sip24Rounds) {
                }
                override fun readBytes(buf: ByteArray, offset: Int): Sip24Rounds =
                    Sip24Rounds()
                override fun writeBytes(buf: ByteArray, offset: Int, value: Sip24Rounds) {
                }
            }

        public fun cRounds(state: State) {
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
        }

        public fun dRounds(state: State) {
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
            run {
                state.v0 = state.v0.wrappingAdd(state.v1)
                state.v2 = state.v2.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(13u)
                state.v1 = state.v1 xor state.v0
                state.v3 = state.v3.rotateLeft(16u)
                state.v3 = state.v3 xor state.v2
                state.v0 = state.v0.rotateLeft(32u)
                state.v2 = state.v2.wrappingAdd(state.v1)
                state.v0 = state.v0.wrappingAdd(state.v3)
                state.v1 = state.v1.rotateLeft(17u)
                state.v1 = state.v1 xor state.v2
                state.v3 = state.v3.rotateLeft(21u)
                state.v3 = state.v3 xor state.v0
                state.v2 = state.v2.rotateLeft(32u)
            }
        }
    }
}
