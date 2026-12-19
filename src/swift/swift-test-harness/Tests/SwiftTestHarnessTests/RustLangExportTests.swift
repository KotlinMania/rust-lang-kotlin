import Testing
import RustLang

@Suite("RustLang Swift Export Behavioral Suite")
struct RustLangExportTests {
    @Test("Inline C memory intrinsics and AArch64 assembly 128-bit helpers work across Swift")
    func testInlineCAndAssemblyIntrinsics() throws {
        typealias Intrinsics = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.intrinsics

        let addr = Intrinsics.kmAlloc(size: 16, align: 16)
        #expect(addr != 0)
        defer {
            Intrinsics.kmDealloc(ptr: addr, size: 16, align: 16)
        }

        Intrinsics.kmStoreU64(addr: addr, value: 0x0102030405060708)
        #expect(Intrinsics.kmLoadU64(addr: addr) == 0x0102030405060708)

        let hi = Intrinsics.kmUmulhU64(a: UInt64.max, b: 2)
        #expect(hi == 1)

        Intrinsics.kmStoreU64(addr: addr, value: 11)
        Intrinsics.kmStoreU64(addr: addr + 8, value: 22)
        let cas = Intrinsics.kmAtomicCxchgU128Pair(
            addr: addr,
            expLo: 11,
            expHi: 22,
            desLo: 33,
            desHi: 44
        )
        #expect(cas.succeeded == true)
        #expect(Intrinsics.kmLoadU64(addr: addr) == 33)
        #expect(Intrinsics.kmLoadU64(addr: addr + 8) == 44)
        #expect(Intrinsics.kmSqrtf64(x: 9.0) == 3.0)
    }

    @Test("Exported U128, F16, Layout, AtomicU64, and RustAllocString behave faithfully from Swift")
    func testExportedCoreAndAllocTypes() throws {
        typealias Intrinsics = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.intrinsics
        typealias CorePkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core
        typealias AllocLayoutPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.alloc.layout
        typealias AtomicPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.sync.atomic
        typealias StringPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.alloc.string

        let u128Max64 = CorePkg.U128(high: 0, low: UInt64.max)
        let u128Two = CorePkg.U128.Companion.shared.fromULong(v: 2)
        let u128Prod = u128Max64 * u128Two
        #expect(u128Prod.high == 1)
        #expect(u128Prod.low == UInt64.max - 1)

        let half = CorePkg.F16.Companion.shared.fromFloat(value: 1.5)
        #expect(half.toFloat() == 1.5)

        let layout = AllocLayoutPkg.Layout.Companion.shared.fromSizeAlignUnchecked(
            size: CorePkg.toUsize(UInt32(32)),
            align: CorePkg.toUsize(UInt32(16))
        )
        #expect(layout.size() == CorePkg.toUsize(UInt32(32)))
        #expect(layout.align() == CorePkg.toUsize(UInt32(16)))

        let atomic = AtomicPkg.AtomicU64.Companion.shared.new(v: 100)
        defer { Intrinsics.kmDealloc(ptr: atomic.fieldStorage.rawAddress, size: 8, align: 8) }
        let prev = atomic.fetchAdd(value: 25, order: AtomicPkg.Ordering.SeqCst)
        #expect(prev == 100)
        #expect(atomic.load(order: AtomicPkg.Ordering.SeqCst) == 125)

        let rustStr = StringPkg.RustAllocString(vec: [])
        rustStr.pushStr(string: "swift-core")
        rustStr.pushStr(string: "-alloc")
        #expect(rustStr.len() == CorePkg.toUsize(UInt32(16)))
        #expect(rustStr.asStr() == "swift-core-alloc")
        #expect(rustStr.isEmpty() == false)
    }

    @Test("Concrete ConstPtr, MutPtr, AtomicPtr, CString, and FFI memory functions export cleanly to Swift")
    func testConcretePointersAndFfiSurface() throws {
        typealias Intrinsics = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.intrinsics
        typealias CorePkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core
        typealias PtrPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.ptr
        typealias FfiPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.ffi
        typealias FfiPrimPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.ffi.primitives
        typealias FfiCstrPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.ffi.cstr
        typealias AllocFfiCstrPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.alloc.ffi.cstr
        typealias AtomicPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.sync.atomic

        let nulBytes: [UInt8] = Array("swift-ptr-abi".utf8) + [0]
        let cstr = AllocFfiCstrPkg.CString.Companion.shared.fromVecWithNulUnchecked(v: nulBytes)
        let ptr: PtrPkg.ConstPtr = cstr.asPtr()
        #expect(ptr.rawAddress != 0)
        #expect(FfiCstrPkg.strlen(ptr: ptr).value == CorePkg.toUsize(UInt32(13)))
        #expect(FfiCstrPkg.CStr.Companion.shared.fromPtr(ptr: ptr).countBytes() == CorePkg.toUsize(UInt32(13)))

        let bufA = PtrPkg.MutPtr(rawAddress: Intrinsics.kmAlloc(size: 8, align: 8), rawMeta: 0)
        let bufB = PtrPkg.MutPtr(rawAddress: Intrinsics.kmAlloc(size: 8, align: 8), rawMeta: 0)
        defer {
            Intrinsics.kmDealloc(ptr: bufA.rawAddress, size: 8, align: 8)
            Intrinsics.kmDealloc(ptr: bufB.rawAddress, size: 8, align: 8)
        }
        let n8 = CorePkg.toUsize(UInt32(8))
        _ = FfiPkg.memset(s: bufA, c: FfiPrimPkg.toCInt(Int32(0x5A)), n: n8)
        _ = FfiPkg.memcpy(dest: bufB, src: PtrPkg.ConstPtr(rawAddress: bufA.rawAddress, rawMeta: bufA.rawMeta), n: n8)
        #expect(FfiPkg.memcmp(s1: PtrPkg.ConstPtr(rawAddress: bufA.rawAddress, rawMeta: 0), s2: PtrPkg.ConstPtr(rawAddress: bufB.rawAddress, rawMeta: 0), n: n8).toInt() == 0)

        let atomicPtr = AtomicPkg.AtomicPtr.Companion.shared.new(p: bufA)
        defer { Intrinsics.kmDealloc(ptr: atomicPtr.fieldStorage.rawAddress, size: 8, align: 8) }
        let swapped = atomicPtr.swap(ptr: bufB, order: AtomicPkg.Ordering.SeqCst)
        #expect(swapped.rawAddress == bufA.rawAddress)
        #expect(atomicPtr.load(order: AtomicPkg.Ordering.SeqCst).rawAddress == bufB.rawAddress)

        var providerCalls = 0
        let lazyFnPtr = FfiPkg.CFnPtr(addressProvider: {
            providerCalls += 1
            return 0x1234_5678
        })
        #expect(providerCalls == 0)
        #expect(lazyFnPtr.rawAddress == 0x1234_5678)
        #expect(providerCalls == 1)
        let directFnPtr = FfiPkg.CFnPtr.Companion.shared.fromRawAddress(rawAddress: 0x1234_5678)
        #expect(directFnPtr.rawAddress == 0x1234_5678)
        #expect(lazyFnPtr == directFnPtr)
    }

    @Test("C-FFI linear memory ops and Core F64 classify/sign exports bridge cleanly to Swift")
    func testLinearMemoryAndNumF64Exports() throws {
        typealias Intrinsics = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.intrinsics
        typealias NumPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.num
        typealias F64Pkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.num.f64
        typealias CorePkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core

        let buf = Intrinsics.kmAlloc(size: 16, align: 4)
        #expect(buf != 0)
        defer { Intrinsics.kmDealloc(ptr: buf, size: 16, align: 4) }
        Intrinsics.kmStoreU32(addr: buf, value: 10)
        Intrinsics.kmStoreU32(addr: buf + 4, value: 20)
        Intrinsics.kmStoreU32(addr: buf + 8, value: 30)
        #expect(Intrinsics.kmLoadU32(addr: buf + 4) == 20)

        #expect(F64Pkg.classify(Double.nan) == NumPkg.FpCategory.Nan.shared)
        #expect(F64Pkg.classify(-0.0) == NumPkg.FpCategory.Zero.shared)
        #expect(F64Pkg.isSignNegative(-0.0) == true)

        let maxU128 = CorePkg.U128.Companion.shared.MAX
        #expect(maxU128.toFloat().isInfinite)
        #expect(maxU128.countOnes() == 128)
        let two = CorePkg.I128.Companion.shared.fromInt(v: 2)
        #expect(two.pow(exp: 10).toInt() == 1024)
    }

    @Test("std time, thread, Once, Barrier, and WaitTimeoutResult exports bridge to Swift")
    func testStdSyncTimeAndThreadExports() throws {
        typealias CorePkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core
        typealias TimeCore = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.time
        typealias TimeStd = ExportedKotlinPackages.io.github.kotlinmania.rustlang.std.time
        typealias SyncPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.std.sync
        typealias OncePkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.std.sync.once
        typealias BarrierPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.std.sync.barrier
        typealias ThreadIdPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.std.thread.id
        typealias ThreadCurrentPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.std.thread.current
        typealias ThreadFnsPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.std.thread.functions

        let dur = TimeCore.Duration.Companion.shared.fromMillis(millis: 10)
        let t0 = TimeStd.Instant.Companion.shared.now()
        ThreadFnsPkg.sleep(dur: dur)
        let t1 = TimeStd.Instant.Companion.shared.now()
        #expect(t1.durationSince(earlier: t0).asSecs() == 0)

        let sysNow = TimeStd.SystemTime.Companion.shared.now()
        let epoch = TimeStd.SystemTime.Companion.shared.UNIX_EPOCH
        #expect(sysNow.saturatingDurationSince(earlier: epoch).asSecs() > 0)

        let waitResult = SyncPkg.WaitTimeoutResult(value: true)
        #expect(waitResult.timedOut() == true)

        let once = OncePkg.Once.Companion.shared.new()
        #expect(once.isCompleted() == false)
        var calls = 0
        once.callOnce(f: { calls += 1 })
        once.callOnce(f: { calls += 1 })
        #expect(calls == 1)
        #expect(once.isCompleted() == true)

        let barrier = BarrierPkg.Barrier.Companion.shared.new(n: CorePkg.Usize.Companion.shared.ONE)
        #expect(barrier.wait().isLeader() == true)

        let tid1 = ThreadIdPkg.ThreadId.Companion.shared.new()
        let tid2 = ThreadIdPkg.ThreadId.Companion.shared.new()
        #expect(tid1 != tid2)
        #expect(ThreadCurrentPkg.currentId() == ThreadCurrentPkg.currentId())
        #expect(ThreadFnsPkg.panicking() == false)
    }

    @Test("core.task.wake Context/Waker and core.fmt.Error export cleanly to Swift")
    func testTaskWakeAndFmtExports() throws {
        typealias WakePkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.task.wake
        typealias FmtPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.fmt

        let noopWaker = WakePkg.Waker.Companion.shared.noop()
        let cx = WakePkg.Context.Companion.shared.fromWaker(waker: noopWaker)
        cx.waker().wakeByRef()
        cx.localWaker().wakeByRef()

        let fmtErr = FmtPkg.Error.Companion.shared.default()
        #expect(fmtErr.clone() == fmtErr)

        typealias AccumPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.iter.traits.accum
        typealias TimeCore = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.time
        #expect(AccumPkg.sumInt(items: [1, 2, 3, 4]) == 10)
        #expect(AccumPkg.productInt(items: [2, 3, 4]) == 24)
        let summedDur = TimeCore.Duration.Companion.shared.sum(items: [
            TimeCore.Duration.Companion.shared.fromSecs(secs: 2),
            TimeCore.Duration.Companion.shared.fromMillis(millis: 500)
        ])
        #expect(summedDur.asSecs() == 2)
        #expect(summedDur.subsecMillis() == 500)
    }

    @Test("Usize, Isize, C scalar value classes, and PrimitiveLayouts cross Swift Export as distinct types")
    func testUsizeIsizeAndCTypesExport() throws {
        typealias CorePkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core
        typealias MemPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.mem
        typealias FfiPrimPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.ffi.primitives

        let one = CorePkg.toUsize(UInt32(1))
        let shifted = one.shl(bitCount: 32)
        #expect(shifted.toULong() == 4_294_967_296)
        #expect(CorePkg.Usize.Companion.shared.MAX.toULong() == UInt64.max)

        let neg = CorePkg.toIsize(Int32(-7))
        #expect(neg.toLong() == -7)
        #expect(CorePkg.Isize.Companion.shared.BITS == 64)

        #expect(FfiPrimPkg.CLong.Companion.shared.BITS == 64)
        #expect(FfiPrimPkg.CChar.Companion.shared.MIN.toInt() == -128)
        #expect(MemPkg.PrimitiveLayouts.shared.USIZE.sizeBytes == MemPkg.PrimitiveLayouts.shared.CONST_PTR.sizeBytes)
        #expect(MemPkg.PrimitiveLayouts.shared.C_LONG.sizeBytes == 8)

        typealias AlignPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.mem.alignment
        typealias AllocLayoutPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.alloc.layout
        typealias PtrPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.ptr
        #expect(AlignPkg.Alignment.Companion.shared.new(align: CorePkg.toUsize(UInt32(16)))?.asUsize() == CorePkg.toUsize(UInt32(16)))
        #expect(AllocLayoutPkg.Layout.Companion.shared.fromSizeAlign(size: CorePkg.toUsize(UInt32(24)), align: CorePkg.toUsize(UInt32(8))).isOk() == true)

        let rawPtr = PtrPkg.withoutProvenance(addr: CorePkg.toUsize(UInt32(0x1000)))
        #expect(PtrPkg.constptr.addr(PtrPkg.constptr.byteAdd(rawPtr, count: CorePkg.toUsize(UInt32(16)))) == CorePkg.toUsize(UInt32(0x1010)))
        let reversedRange = CorePkg.UsizeRange(start: CorePkg.toUsize(UInt32(1)), endInclusive: CorePkg.toUsize(UInt32(4))).reversed()
        #expect(reversedRange.first.toULong() == 4)
        #expect(reversedRange.last.toULong() == 1)

        typealias NumPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.num
        typealias CharPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.char
        typealias StrErrPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.str.error
        #expect(CorePkg.toUsize(UInt32(42)).toCount() == 42)
        #expect(CorePkg.Usize.Companion.shared.MAX.toCount() == Int32.max)
        #expect(NumPkg.pow(CorePkg.toUsize(UInt32(2)), exp: 10) == CorePkg.toUsize(UInt32(1024)))
        #expect(CharPkg.RustChar.Companion.shared.fromU32(i: 0x20AC)!.lenUtf8() == CorePkg.toUsize(UInt32(3)))
        #expect(StrErrPkg.Utf8Error(validUpTo: CorePkg.toUsize(UInt32(2)), errorLen: 1).validUpTo() == CorePkg.toUsize(UInt32(2)))

        typealias AsciiPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.ascii
        let esc = AsciiPkg.escapeDefault(c: 9)
        #expect(esc.len() == CorePkg.toUsize(UInt32(2)))
        #expect(esc.count() == CorePkg.toUsize(UInt32(2)))

        let esc2 = AsciiPkg.escapeDefault(c: 9)
        #expect(esc2.next() == 92)
        #expect(esc2.nextBack() == 116)
        #expect(esc2.len() == CorePkg.Usize.Companion.shared.ZERO)

        typealias Intrinsics = ExportedKotlinPackages.io.github.kotlinmania.rustlang.core.intrinsics
        typealias StdAllocPkg = ExportedKotlinPackages.io.github.kotlinmania.rustlang.std.alloc
        let sysAlloc = StdAllocPkg.System()
        let sysLayout = AllocLayoutPkg.Layout.Companion.shared.fromSizeAlignUnchecked(
            size: CorePkg.toUsize(UInt32(16)),
            align: CorePkg.toUsize(UInt32(8))
        )
        let sysPtr = sysAlloc.allocZeroed(layout: sysLayout)
        #expect(sysPtr.rawAddress != 0)
        #expect(Intrinsics.kmLoadU64(addr: sysPtr.rawAddress) == 0)
        Intrinsics.kmStoreU64(addr: sysPtr.rawAddress, value: 0x0123_4567_89AB_CDEF)
        #expect(Intrinsics.kmLoadU64(addr: sysPtr.rawAddress) == 0x0123_4567_89AB_CDEF)
        sysAlloc.dealloc(ptr: sysPtr, layout: sysLayout)
    }
}
