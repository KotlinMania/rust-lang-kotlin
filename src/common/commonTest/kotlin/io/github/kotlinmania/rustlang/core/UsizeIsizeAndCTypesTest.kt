// rust-kotlin: manual
@file:OptIn(ExperimentalUnsignedTypes::class)

package io.github.kotlinmania.rustlang.core

import io.github.kotlinmania.rustlang.alloc.alloc.alloc
import io.github.kotlinmania.rustlang.alloc.alloc.dealloc
import io.github.kotlinmania.rustlang.alloc.alloc.realloc
import io.github.kotlinmania.rustlang.alloc.boxed.Box
import io.github.kotlinmania.rustlang.alloc.boxed.assumeInit
import io.github.kotlinmania.rustlang.alloc.boxed.newUninitSlice
import io.github.kotlinmania.rustlang.alloc.boxed.newZeroedSlice
import io.github.kotlinmania.rustlang.alloc.collections.vecdeque.VecDeque
import io.github.kotlinmania.rustlang.alloc.ffi.cstr.CString
import io.github.kotlinmania.rustlang.alloc.ffi.cstr.FromBytesWithNulErrorKind
import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.BufReader
import io.github.kotlinmania.rustlang.alloc.io.buffered.bufwriter.BufWriter
import io.github.kotlinmania.rustlang.alloc.io.buffered.linewriter.LineWriter
import io.github.kotlinmania.rustlang.alloc.io.copy.generic.IN_MEMORY
import io.github.kotlinmania.rustlang.alloc.io.copy.generic.UNBUFFERED
import io.github.kotlinmania.rustlang.alloc.io.copy.generic.bufferPriority
import io.github.kotlinmania.rustlang.alloc.io.read.Read
import io.github.kotlinmania.rustlang.alloc.io.read.fromEndianBytesReadBeFromIsize
import io.github.kotlinmania.rustlang.alloc.io.read.fromEndianBytesReadBeFromUsize
import io.github.kotlinmania.rustlang.alloc.io.read.fromEndianBytesReadLeFromIsize
import io.github.kotlinmania.rustlang.alloc.io.read.fromEndianBytesReadLeFromUsize
import io.github.kotlinmania.rustlang.alloc.rawvec.RawVec
import io.github.kotlinmania.rustlang.alloc.rawvec.new
import io.github.kotlinmania.rustlang.alloc.rcs.arc.Arc
import io.github.kotlinmania.rustlang.alloc.rcs.rc.Rc
import io.github.kotlinmania.rustlang.alloc.rcs.rc.isDangling
import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.alloc.vec.withCapacity
import io.github.kotlinmania.rustlang.core.alloc.layout.Layout
import io.github.kotlinmania.rustlang.core.array.fromFn
import io.github.kotlinmania.rustlang.core.ascii.asciichar.AsciiChar
import io.github.kotlinmania.rustlang.core.ascii.escapeDefault
import io.github.kotlinmania.rustlang.core.cell.BorrowCounter
import io.github.kotlinmania.rustlang.core.cell.RefCell
import io.github.kotlinmania.rustlang.core.cell.UNUSED
import io.github.kotlinmania.rustlang.core.cell.isReading
import io.github.kotlinmania.rustlang.core.cell.isWriting
import io.github.kotlinmania.rustlang.core.char.RustChar
import io.github.kotlinmania.rustlang.core.clone.Clone
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.cmp.chainingGreater
import io.github.kotlinmania.rustlang.core.cmp.chainingLess
import io.github.kotlinmania.rustlang.core.cmp.clamp
import io.github.kotlinmania.rustlang.core.cmp.cmp
import io.github.kotlinmania.rustlang.core.cmp.ge
import io.github.kotlinmania.rustlang.core.cmp.gt
import io.github.kotlinmania.rustlang.core.cmp.le
import io.github.kotlinmania.rustlang.core.cmp.lt
import io.github.kotlinmania.rustlang.core.cmp.max
import io.github.kotlinmania.rustlang.core.cmp.min
import io.github.kotlinmania.rustlang.core.cmp.partialCmp
import io.github.kotlinmania.rustlang.core.convert.num.from
import io.github.kotlinmania.rustlang.core.convert.num.tryFrom
import io.github.kotlinmania.rustlang.core.ffi.bcmp
import io.github.kotlinmania.rustlang.core.ffi.cstr.Bytes
import io.github.kotlinmania.rustlang.core.ffi.cstr.CStr
import io.github.kotlinmania.rustlang.core.ffi.cstr.FromBytesWithNulError
import io.github.kotlinmania.rustlang.core.ffi.memcmp
import io.github.kotlinmania.rustlang.core.ffi.memcpy
import io.github.kotlinmania.rustlang.core.ffi.memmove
import io.github.kotlinmania.rustlang.core.ffi.memset
import io.github.kotlinmania.rustlang.core.ffi.primitives.CChar
import io.github.kotlinmania.rustlang.core.ffi.primitives.CInt
import io.github.kotlinmania.rustlang.core.ffi.primitives.CLong
import io.github.kotlinmania.rustlang.core.ffi.primitives.CLonglong
import io.github.kotlinmania.rustlang.core.ffi.primitives.CPtrdiffT
import io.github.kotlinmania.rustlang.core.ffi.primitives.CSchar
import io.github.kotlinmania.rustlang.core.ffi.primitives.CShort
import io.github.kotlinmania.rustlang.core.ffi.primitives.CSizeT
import io.github.kotlinmania.rustlang.core.ffi.primitives.CSsizeT
import io.github.kotlinmania.rustlang.core.ffi.primitives.CUchar
import io.github.kotlinmania.rustlang.core.ffi.primitives.CUint
import io.github.kotlinmania.rustlang.core.ffi.primitives.CUlong
import io.github.kotlinmania.rustlang.core.ffi.primitives.CUlonglong
import io.github.kotlinmania.rustlang.core.ffi.primitives.CUshort
import io.github.kotlinmania.rustlang.core.ffi.primitives.toCChar
import io.github.kotlinmania.rustlang.core.ffi.primitives.toCDouble
import io.github.kotlinmania.rustlang.core.ffi.primitives.toCFloat
import io.github.kotlinmania.rustlang.core.ffi.primitives.toCInt
import io.github.kotlinmania.rustlang.core.ffi.primitives.toCLong
import io.github.kotlinmania.rustlang.core.ffi.primitives.toCUint
import io.github.kotlinmania.rustlang.core.ffi.primitives.toCUlong
import io.github.kotlinmania.rustlang.core.ffi.strlen
import io.github.kotlinmania.rustlang.core.fmt.precision
import io.github.kotlinmania.rustlang.core.fmt.width
import io.github.kotlinmania.rustlang.core.hash.Hasher
import io.github.kotlinmania.rustlang.core.hash.hash
import io.github.kotlinmania.rustlang.core.hash.sip.Sip24Rounds
import io.github.kotlinmania.rustlang.core.hash.sip.SipHasher
import io.github.kotlinmania.rustlang.core.intrinsics.kmAlloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmDealloc
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedBuf
import io.github.kotlinmania.rustlang.core.io.borrowedbuf.BorrowedBufDebug
import io.github.kotlinmania.rustlang.core.io.cursor.Cursor
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSlice
import io.github.kotlinmania.rustlang.core.io.ioslice.IoSliceMut
import io.github.kotlinmania.rustlang.core.io.ioslice.repriovec.Iovec
import io.github.kotlinmania.rustlang.core.io.write.Write
import io.github.kotlinmania.rustlang.core.iter.adapters.stepby.StepBy
import io.github.kotlinmania.rustlang.core.iter.adapters.stepby.specNextRangeUsize
import io.github.kotlinmania.rustlang.core.iter.adapters.stepby.specRangeSetupSetupRangeUsize
import io.github.kotlinmania.rustlang.core.iter.adapters.stepby.specSizeHintRangeUsize
import io.github.kotlinmania.rustlang.core.iter.range.backwardChecked
import io.github.kotlinmania.rustlang.core.iter.range.forwardChecked
import io.github.kotlinmania.rustlang.core.iter.range.stepForwardOverflowingAsciiChar
import io.github.kotlinmania.rustlang.core.iter.range.stepsBetween
import io.github.kotlinmania.rustlang.core.iter.sources.once.once
import io.github.kotlinmania.rustlang.core.iter.sources.repeatn.repeatN
import io.github.kotlinmania.rustlang.core.iter.traits.doubleended.DoubleEndedIterator
import io.github.kotlinmania.rustlang.core.iter.traits.exactsize.ExactSizeIterator
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.TypeLayout
import io.github.kotlinmania.rustlang.core.mem.alignOf
import io.github.kotlinmania.rustlang.core.mem.alignment.Alignment
import io.github.kotlinmania.rustlang.core.mem.constPtrFromRustCast
import io.github.kotlinmania.rustlang.core.mem.get
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.MaybeUninit
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.assumeInitMut
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.assumeInitRef
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.sliceAsMaybeUninit
import io.github.kotlinmania.rustlang.core.mem.maybeuninit.sliceAsMaybeUninitMut
import io.github.kotlinmania.rustlang.core.mem.minAlignOf
import io.github.kotlinmania.rustlang.core.mem.minAlignOfVal
import io.github.kotlinmania.rustlang.core.mem.mutPtrFromRustCast
import io.github.kotlinmania.rustlang.core.mem.sizeOf
import io.github.kotlinmania.rustlang.core.mem.variantCount
import io.github.kotlinmania.rustlang.core.mem.withStackFrame
import io.github.kotlinmania.rustlang.core.net.parser.fromStrIpv4Addr
import io.github.kotlinmania.rustlang.core.net.parser.fromStrIpv6Addr
import io.github.kotlinmania.rustlang.core.num.abs
import io.github.kotlinmania.rustlang.core.num.absDiff
import io.github.kotlinmania.rustlang.core.num.borrowingSub
import io.github.kotlinmania.rustlang.core.num.carryingAdd
import io.github.kotlinmania.rustlang.core.num.castSigned
import io.github.kotlinmania.rustlang.core.num.castUnsigned
import io.github.kotlinmania.rustlang.core.num.checkedAdd
import io.github.kotlinmania.rustlang.core.num.checkedAddSigned
import io.github.kotlinmania.rustlang.core.num.checkedDiv
import io.github.kotlinmania.rustlang.core.num.checkedDivEuclid
import io.github.kotlinmania.rustlang.core.num.checkedIlog
import io.github.kotlinmania.rustlang.core.num.checkedIlog10
import io.github.kotlinmania.rustlang.core.num.checkedIlog2
import io.github.kotlinmania.rustlang.core.num.checkedMul
import io.github.kotlinmania.rustlang.core.num.checkedNeg
import io.github.kotlinmania.rustlang.core.num.checkedNextMultipleOf
import io.github.kotlinmania.rustlang.core.num.checkedNextPowerOfTwo
import io.github.kotlinmania.rustlang.core.num.checkedPow
import io.github.kotlinmania.rustlang.core.num.checkedRemEuclid
import io.github.kotlinmania.rustlang.core.num.checkedShl
import io.github.kotlinmania.rustlang.core.num.checkedSignedDiff
import io.github.kotlinmania.rustlang.core.num.clampMagnitude
import io.github.kotlinmania.rustlang.core.num.countOnes
import io.github.kotlinmania.rustlang.core.num.countZeros
import io.github.kotlinmania.rustlang.core.num.divCeil
import io.github.kotlinmania.rustlang.core.num.divEuclid
import io.github.kotlinmania.rustlang.core.num.divFloor
import io.github.kotlinmania.rustlang.core.num.error.IntErrorKind
import io.github.kotlinmania.rustlang.core.num.fromBeBytes
import io.github.kotlinmania.rustlang.core.num.fromLeBytes
import io.github.kotlinmania.rustlang.core.num.fromNeBytes
import io.github.kotlinmania.rustlang.core.num.fromStrRadix
import io.github.kotlinmania.rustlang.core.num.ilog
import io.github.kotlinmania.rustlang.core.num.ilog10
import io.github.kotlinmania.rustlang.core.num.ilog2
import io.github.kotlinmania.rustlang.core.num.isMultipleOf
import io.github.kotlinmania.rustlang.core.num.isNegative
import io.github.kotlinmania.rustlang.core.num.isPositive
import io.github.kotlinmania.rustlang.core.num.isPowerOfTwo
import io.github.kotlinmania.rustlang.core.num.isqrt
import io.github.kotlinmania.rustlang.core.num.leadingOnes
import io.github.kotlinmania.rustlang.core.num.leadingZeros
import io.github.kotlinmania.rustlang.core.num.midpoint
import io.github.kotlinmania.rustlang.core.num.nextMultipleOf
import io.github.kotlinmania.rustlang.core.num.nextPowerOfTwo
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroIsizeInner
import io.github.kotlinmania.rustlang.core.num.nichetypes.NonZeroUsizeInner
import io.github.kotlinmania.rustlang.core.num.nichetypes.UsizeNoHighBit
import io.github.kotlinmania.rustlang.core.num.nichetypes.UsizeNoHighBitMinusOne
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZero
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZeroIsize
import io.github.kotlinmania.rustlang.core.num.nonzero.NonZeroUsize
import io.github.kotlinmania.rustlang.core.num.nonzero.checkedAdd
import io.github.kotlinmania.rustlang.core.num.nonzero.div
import io.github.kotlinmania.rustlang.core.num.nonzero.fromStrNonZeroIsize
import io.github.kotlinmania.rustlang.core.num.nonzero.fromStrNonZeroUsize
import io.github.kotlinmania.rustlang.core.num.nonzero.rem
import io.github.kotlinmania.rustlang.core.num.nonzero.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.nonzero.tryFromNonZeroIsize
import io.github.kotlinmania.rustlang.core.num.nonzero.tryFromNonZeroTArrayn
import io.github.kotlinmania.rustlang.core.num.nonzero.tryFromNonZeroUsize
import io.github.kotlinmania.rustlang.core.num.overflowingAdd
import io.github.kotlinmania.rustlang.core.num.overflowingAddSigned
import io.github.kotlinmania.rustlang.core.num.overflowingDivEuclid
import io.github.kotlinmania.rustlang.core.num.overflowingMul
import io.github.kotlinmania.rustlang.core.num.overflowingNeg
import io.github.kotlinmania.rustlang.core.num.overflowingRemEuclid
import io.github.kotlinmania.rustlang.core.num.overflowingShl
import io.github.kotlinmania.rustlang.core.num.overflowingShr
import io.github.kotlinmania.rustlang.core.num.overflowingSub
import io.github.kotlinmania.rustlang.core.num.overflowingSubSigned
import io.github.kotlinmania.rustlang.core.num.pow
import io.github.kotlinmania.rustlang.core.num.remEuclid
import io.github.kotlinmania.rustlang.core.num.repeatU8Usize
import io.github.kotlinmania.rustlang.core.num.reverseBits
import io.github.kotlinmania.rustlang.core.num.rotateLeft
import io.github.kotlinmania.rustlang.core.num.rotateRight
import io.github.kotlinmania.rustlang.core.num.saturating.Saturating
import io.github.kotlinmania.rustlang.core.num.saturatingAbs
import io.github.kotlinmania.rustlang.core.num.saturatingAdd
import io.github.kotlinmania.rustlang.core.num.saturatingAddSigned
import io.github.kotlinmania.rustlang.core.num.saturatingAddUnsigned
import io.github.kotlinmania.rustlang.core.num.saturatingMul
import io.github.kotlinmania.rustlang.core.num.saturatingNeg
import io.github.kotlinmania.rustlang.core.num.saturatingPow
import io.github.kotlinmania.rustlang.core.num.saturatingSub
import io.github.kotlinmania.rustlang.core.num.saturatingSubSigned
import io.github.kotlinmania.rustlang.core.num.saturatingSubUnsigned
import io.github.kotlinmania.rustlang.core.num.signum
import io.github.kotlinmania.rustlang.core.num.strictAdd
import io.github.kotlinmania.rustlang.core.num.strictSub
import io.github.kotlinmania.rustlang.core.num.swapBytes
import io.github.kotlinmania.rustlang.core.num.toBeBytes
import io.github.kotlinmania.rustlang.core.num.toLeBytes
import io.github.kotlinmania.rustlang.core.num.toNeBytes
import io.github.kotlinmania.rustlang.core.num.trailingOnes
import io.github.kotlinmania.rustlang.core.num.trailingZeros
import io.github.kotlinmania.rustlang.core.num.unsignedAbs
import io.github.kotlinmania.rustlang.core.num.wideningMul
import io.github.kotlinmania.rustlang.core.num.wrapping.BITS_ISIZE
import io.github.kotlinmania.rustlang.core.num.wrapping.BITS_USIZE
import io.github.kotlinmania.rustlang.core.num.wrapping.MAX_ISIZE
import io.github.kotlinmania.rustlang.core.num.wrapping.MAX_USIZE
import io.github.kotlinmania.rustlang.core.num.wrapping.MIN_ISIZE
import io.github.kotlinmania.rustlang.core.num.wrapping.MIN_USIZE
import io.github.kotlinmania.rustlang.core.num.wrapping.Wrapping
import io.github.kotlinmania.rustlang.core.num.wrapping.addAssign
import io.github.kotlinmania.rustlang.core.num.wrapping.and
import io.github.kotlinmania.rustlang.core.num.wrapping.bitandAssign
import io.github.kotlinmania.rustlang.core.num.wrapping.bitorAssign
import io.github.kotlinmania.rustlang.core.num.wrapping.bitxorAssign
import io.github.kotlinmania.rustlang.core.num.wrapping.div
import io.github.kotlinmania.rustlang.core.num.wrapping.divAssign
import io.github.kotlinmania.rustlang.core.num.wrapping.minus
import io.github.kotlinmania.rustlang.core.num.wrapping.mulAssign
import io.github.kotlinmania.rustlang.core.num.wrapping.not
import io.github.kotlinmania.rustlang.core.num.wrapping.or
import io.github.kotlinmania.rustlang.core.num.wrapping.plus
import io.github.kotlinmania.rustlang.core.num.wrapping.rem
import io.github.kotlinmania.rustlang.core.num.wrapping.remAssign
import io.github.kotlinmania.rustlang.core.num.wrapping.shl
import io.github.kotlinmania.rustlang.core.num.wrapping.shr
import io.github.kotlinmania.rustlang.core.num.wrapping.subAssign
import io.github.kotlinmania.rustlang.core.num.wrapping.times
import io.github.kotlinmania.rustlang.core.num.wrapping.unaryMinus
import io.github.kotlinmania.rustlang.core.num.wrapping.xor
import io.github.kotlinmania.rustlang.core.num.wrappingAdd
import io.github.kotlinmania.rustlang.core.num.wrappingAddSigned
import io.github.kotlinmania.rustlang.core.num.wrappingDiv
import io.github.kotlinmania.rustlang.core.num.wrappingDivEuclid
import io.github.kotlinmania.rustlang.core.num.wrappingMul
import io.github.kotlinmania.rustlang.core.num.wrappingNextPowerOfTwo
import io.github.kotlinmania.rustlang.core.num.wrappingPow
import io.github.kotlinmania.rustlang.core.num.wrappingRem
import io.github.kotlinmania.rustlang.core.num.wrappingRemEuclid
import io.github.kotlinmania.rustlang.core.num.wrappingShl
import io.github.kotlinmania.rustlang.core.num.wrappingShr
import io.github.kotlinmania.rustlang.core.num.wrappingSubSigned
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow
import io.github.kotlinmania.rustlang.core.ops.indexrange.IndexRange
import io.github.kotlinmania.rustlang.core.ops.range.Range
import io.github.kotlinmania.rustlang.core.ops.range.RangeFrom
import io.github.kotlinmania.rustlang.core.ops.range.RangeTo
import io.github.kotlinmania.rustlang.core.option.Option
import io.github.kotlinmania.rustlang.core.option.transpose
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.MutPtr
import io.github.kotlinmania.rustlang.core.ptr.constptr.addr
import io.github.kotlinmania.rustlang.core.ptr.constptr.alignOffset
import io.github.kotlinmania.rustlang.core.ptr.constptr.byteAdd
import io.github.kotlinmania.rustlang.core.ptr.constptr.byteOffset
import io.github.kotlinmania.rustlang.core.ptr.constptr.byteOffsetFrom
import io.github.kotlinmania.rustlang.core.ptr.constptr.byteOffsetFromUnsigned
import io.github.kotlinmania.rustlang.core.ptr.constptr.byteSub
import io.github.kotlinmania.rustlang.core.ptr.constptr.exposeProvenance
import io.github.kotlinmania.rustlang.core.ptr.constptr.isAlignedTo
import io.github.kotlinmania.rustlang.core.ptr.constptr.mapAddr
import io.github.kotlinmania.rustlang.core.ptr.constptr.mask
import io.github.kotlinmania.rustlang.core.ptr.constptr.offset
import io.github.kotlinmania.rustlang.core.ptr.constptr.offsetFrom
import io.github.kotlinmania.rustlang.core.ptr.constptr.offsetFromUnsigned
import io.github.kotlinmania.rustlang.core.ptr.constptr.sub
import io.github.kotlinmania.rustlang.core.ptr.constptr.withAddr
import io.github.kotlinmania.rustlang.core.ptr.metadata.fromRawParts
import io.github.kotlinmania.rustlang.core.ptr.metadata.fromRawPartsMut
import io.github.kotlinmania.rustlang.core.ptr.metadata.metadata
import io.github.kotlinmania.rustlang.core.ptr.nonnull.NonNull
import io.github.kotlinmania.rustlang.core.ptr.nonnull.sliceFromRawParts
import io.github.kotlinmania.rustlang.core.ptr.withExposedProvenance
import io.github.kotlinmania.rustlang.core.ptr.withExposedProvenanceMut
import io.github.kotlinmania.rustlang.core.ptr.withoutProvenance
import io.github.kotlinmania.rustlang.core.ptr.withoutProvenanceMut
import io.github.kotlinmania.rustlang.core.result.Result
import io.github.kotlinmania.rustlang.core.slice.asMutPtr
import io.github.kotlinmania.rustlang.core.slice.chunksMut
import io.github.kotlinmania.rustlang.core.slice.get
import io.github.kotlinmania.rustlang.core.slice.getOrNull
import io.github.kotlinmania.rustlang.core.slice.iter
import io.github.kotlinmania.rustlang.core.slice.iterMut
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.slice.memchr.HI_USIZE
import io.github.kotlinmania.rustlang.core.slice.memchr.LO_USIZE
import io.github.kotlinmania.rustlang.core.slice.memchr.USIZE_BYTES
import io.github.kotlinmania.rustlang.core.slice.memchr.containsZeroByte
import io.github.kotlinmania.rustlang.core.slice.memchr.memchr
import io.github.kotlinmania.rustlang.core.slice.memchr.memrchr
import io.github.kotlinmania.rustlang.core.slice.rchunks
import io.github.kotlinmania.rustlang.core.slice.rchunksExact
import io.github.kotlinmania.rustlang.core.slice.rchunksExactMut
import io.github.kotlinmania.rustlang.core.slice.rchunksMut
import io.github.kotlinmania.rustlang.core.slice.set
import io.github.kotlinmania.rustlang.core.slice.windows
import io.github.kotlinmania.rustlang.core.str.StrRef
import io.github.kotlinmania.rustlang.core.str.error.Utf8Error
import io.github.kotlinmania.rustlang.core.str.isCharBoundary
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.rustlang.core.str.validations.NONASCII_MASK
import io.github.kotlinmania.rustlang.core.str.validations.containsNonascii
import io.github.kotlinmania.rustlang.core.str.validations.utf8CharWidth
import io.github.kotlinmania.rustlang.core.sync.atomic.AtomicIsize
import io.github.kotlinmania.rustlang.core.sync.atomic.AtomicUsize
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering.AcqRel
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering.Acquire
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering.Relaxed
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering.Release
import io.github.kotlinmania.rustlang.core.sync.atomic.Ordering.SeqCst
import io.github.kotlinmania.rustlang.core.sync.atomic.compareExchange
import io.github.kotlinmania.rustlang.core.sync.atomic.compareExchangeWeak
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchAdd
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchAnd
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchMax
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchMin
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchNand
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchOr
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchSub
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchUpdate
import io.github.kotlinmania.rustlang.core.sync.atomic.fetchXor
import io.github.kotlinmania.rustlang.core.sync.atomic.getMut
import io.github.kotlinmania.rustlang.core.sync.atomic.intoInner
import io.github.kotlinmania.rustlang.core.sync.atomic.load
import io.github.kotlinmania.rustlang.core.sync.atomic.new
import io.github.kotlinmania.rustlang.core.sync.atomic.store
import io.github.kotlinmania.rustlang.core.sync.atomic.swap
import io.github.kotlinmania.rustlang.core.sync.atomic.tryUpdate
import io.github.kotlinmania.rustlang.core.sync.atomic.update
import io.github.kotlinmania.rustlang.core.wtf8.Wtf8
import io.github.kotlinmania.rustlang.std.ffi.OsString
import io.github.kotlinmania.rustlang.std.sync.barrier.Barrier
import io.github.kotlinmania.rustlang.std.thread.builder.Builder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.consume as bufReaderConsume
import io.github.kotlinmania.rustlang.alloc.io.buffered.bufreader.read as bufReaderRead
import io.github.kotlinmania.rustlang.alloc.io.cursor.consume as cursorConsume
import io.github.kotlinmania.rustlang.alloc.io.cursor.read as cursorRead
import io.github.kotlinmania.rustlang.alloc.rcs.arc.Weak as ArcWeak
import io.github.kotlinmania.rustlang.alloc.rcs.arc.dataOffsetAlignment as arcDataOffsetAlignment
import io.github.kotlinmania.rustlang.alloc.rcs.arc.new as arcNew
import io.github.kotlinmania.rustlang.alloc.rcs.arc.new as arcWeakNew
import io.github.kotlinmania.rustlang.alloc.rcs.rc.Weak as RcWeak
import io.github.kotlinmania.rustlang.alloc.rcs.rc.dataOffsetAlignment as rcDataOffsetAlignment
import io.github.kotlinmania.rustlang.alloc.rcs.rc.new as rcNew
import io.github.kotlinmania.rustlang.alloc.rcs.rc.new as rcWeakNew
import io.github.kotlinmania.rustlang.core.array.iter.IntoIter as ArrayIntoIter
import io.github.kotlinmania.rustlang.core.io.ioslice.repriovec.IoSlice as IovecIoSlice
import io.github.kotlinmania.rustlang.core.io.ioslice.repriovec.IoSliceMut as IovecIoSliceMut
import io.github.kotlinmania.rustlang.core.iter.adapters.copied.fold as copiedFold
import io.github.kotlinmania.rustlang.core.iter.adapters.copied.next as copiedNext
import io.github.kotlinmania.rustlang.core.iter.adapters.copied.nextBack as copiedNextBack
import io.github.kotlinmania.rustlang.core.iter.adapters.copied.sizeHint as copiedSizeHint
import io.github.kotlinmania.rustlang.core.iter.adapters.peekable.isEmpty as peekableIsEmpty
import io.github.kotlinmania.rustlang.core.iter.adapters.peekable.len as peekableLen
import io.github.kotlinmania.rustlang.core.iter.adapters.rev.copied as revCopied
import io.github.kotlinmania.rustlang.core.iter.adapters.rev.len as revCopiedLen
import io.github.kotlinmania.rustlang.core.iter.adapters.stepby.next as stepByNext
import io.github.kotlinmania.rustlang.core.iter.adapters.stepby.nextBack as stepByNextBack
import io.github.kotlinmania.rustlang.core.iter.adapters.stepby.sizeHint as stepBySizeHint
import io.github.kotlinmania.rustlang.core.iter.sources.repeatn.len as repeatNLen
import io.github.kotlinmania.rustlang.core.iter.sources.repeatn.next as repeatNNext
import io.github.kotlinmania.rustlang.core.iter.sources.repeatn.sizeHint as repeatNSizeHint
import io.github.kotlinmania.rustlang.core.iter.traits.iterator.Iterator as RustIterator
import io.github.kotlinmania.rustlang.core.num.saturating.MAX_ISIZE as SATURATING_MAX_ISIZE
import io.github.kotlinmania.rustlang.core.num.saturating.MAX_USIZE as SATURATING_MAX_USIZE
import io.github.kotlinmania.rustlang.core.num.saturating.MIN_ISIZE as SATURATING_MIN_ISIZE
import io.github.kotlinmania.rustlang.core.num.saturating.MIN_USIZE as SATURATING_MIN_USIZE
import io.github.kotlinmania.rustlang.core.num.saturating.add as saturatingWrapAdd
import io.github.kotlinmania.rustlang.core.num.saturating.addAssign as saturatingWrapAddAssign
import io.github.kotlinmania.rustlang.core.num.saturating.and as saturatingWrapAnd
import io.github.kotlinmania.rustlang.core.num.saturating.bitandAssign as saturatingWrapBitandAssign
import io.github.kotlinmania.rustlang.core.num.saturating.bitorAssign as saturatingWrapBitorAssign
import io.github.kotlinmania.rustlang.core.num.saturating.bitxorAssign as saturatingWrapBitxorAssign
import io.github.kotlinmania.rustlang.core.num.saturating.div as saturatingWrapDiv
import io.github.kotlinmania.rustlang.core.num.saturating.divAssign as saturatingWrapDivAssign
import io.github.kotlinmania.rustlang.core.num.saturating.minus as saturatingWrapMinus
import io.github.kotlinmania.rustlang.core.num.saturating.mulAssign as saturatingWrapMulAssign
import io.github.kotlinmania.rustlang.core.num.saturating.neg as saturatingWrapNeg
import io.github.kotlinmania.rustlang.core.num.saturating.not as saturatingWrapNot
import io.github.kotlinmania.rustlang.core.num.saturating.or as saturatingWrapOr
import io.github.kotlinmania.rustlang.core.num.saturating.plus as saturatingWrapPlus
import io.github.kotlinmania.rustlang.core.num.saturating.rem as saturatingWrapRem
import io.github.kotlinmania.rustlang.core.num.saturating.remAssign as saturatingWrapRemAssign
import io.github.kotlinmania.rustlang.core.num.saturating.shl as saturatingWrapShl
import io.github.kotlinmania.rustlang.core.num.saturating.shr as saturatingWrapShr
import io.github.kotlinmania.rustlang.core.num.saturating.subAssign as saturatingWrapSubAssign
import io.github.kotlinmania.rustlang.core.num.saturating.times as saturatingWrapTimes
import io.github.kotlinmania.rustlang.core.num.saturating.unaryMinus as saturatingWrapUnaryMinus
import io.github.kotlinmania.rustlang.core.num.saturating.xor as saturatingWrapXor
import io.github.kotlinmania.rustlang.core.ptr.constptr.add as constPtrAdd
import io.github.kotlinmania.rustlang.core.ptr.constptr.len as constPtrLen
import io.github.kotlinmania.rustlang.core.ptr.hash as ptrHash
import io.github.kotlinmania.rustlang.core.ptr.mutptr.addr as mutPtrAddr
import io.github.kotlinmania.rustlang.core.ptr.mutptr.byteAdd as mutPtrByteAdd
import io.github.kotlinmania.rustlang.core.ptr.mutptr.offsetFrom as mutPtrOffsetFrom
import io.github.kotlinmania.rustlang.core.ptr.mutptr.offsetFromUnsigned as mutPtrOffsetFromUnsigned
import io.github.kotlinmania.rustlang.core.ptr.nonnull.isEmpty as nonNullIsEmpty
import io.github.kotlinmania.rustlang.core.ptr.nonnull.len as nonNullLen

class UsizeIsizeAndCTypesTest {
    @Test
    fun usizeTargetWidthsAndOverflowConstants() {
        assertEquals(POINTER_WIDTH.toUInt(), Usize.BITS)
        assertTrue(Usize.MAX > Usize.ZERO)
        assertEquals(Usize.ZERO, Usize.MIN)
        assertEquals(Usize.ZERO, (Usize.MIN + Usize.MAX).wrappingAdd(Usize.ONE))

        if (POINTER_WIDTH == 32) {
            assertEquals(0xFFFF_FFFFuL, Usize.MAX.toULong())
            assertEquals(Usize.ONE, Usize.ONE shl 32)
            assertEquals(
                Usize.ZERO,
                Usize.ONE
                    .overflowingShl(32u)
                    .first
                    .let { if (it == Usize.ONE) Usize.ZERO else it },
            )
            assertTrue(Usize.ONE.overflowingShl(32u).second)
            assertNull(Usize.ONE.checkedShl(32u))
        } else {
            assertEquals(64, POINTER_WIDTH)
            assertEquals(ULong.MAX_VALUE, Usize.MAX.toULong())
            assertEquals(0x1_0000_0000uL, (Usize.ONE shl 32).toULong())
            assertEquals(Pair(Usize.ONE shl 32, false), Usize.ONE.overflowingShl(32u))
            assertEquals(Usize.ONE shl 32, Usize.ONE.checkedShl(32u))
        }
    }

    @Test
    fun isizeTargetWidthsAndOverflowConstants() {
        assertEquals(POINTER_WIDTH.toUInt(), Isize.BITS)
        assertTrue(Isize.MAX > Isize.ZERO)
        assertTrue(Isize.MIN <= Isize.ZERO)
        assertEquals(Isize.ZERO, Isize.MIN + Isize.MAX + 1.toIsize())
        assertEquals(Isize.MAX, (-1).toIsize().remEuclid(Isize.MIN))

        if (POINTER_WIDTH == 32) {
            assertEquals(Int.MIN_VALUE.toLong(), Isize.MIN.toLong())
            assertEquals(Int.MAX_VALUE.toLong(), Isize.MAX.toLong())
            assertEquals(Isize.ONE, Isize.ONE shl 32)
            assertNull(Isize.ONE.checkedShl(32u))
        } else {
            assertEquals(64, POINTER_WIDTH)
            assertEquals(Long.MIN_VALUE, Isize.MIN.toLong())
            assertEquals(Long.MAX_VALUE, Isize.MAX.toLong())
            assertEquals(1L shl 32, (Isize.ONE shl 32).toLong())
            assertEquals(1L shl 32, Isize.ONE.checkedShl(32u)?.toLong())
        }
        assertEquals((-1).toIsize(), (-1).toIsize() shr 1)
    }

    @Test
    fun usizeUpstreamCoreTestsNumOps() {
        // coretests/tests/num/uint_macros.rs: test_carrying_add / test_borrowing_sub / test_widening_mul / midpoint / div_ceil / bitops / ilog / isqrt
        assertEquals(Pair(Usize.ZERO, true), Usize.MAX.carryingAdd(Usize.ONE, false))
        assertEquals(Pair(Usize.ZERO, true), Usize.MAX.carryingAdd(Usize.ZERO, true))
        assertEquals(Pair(Usize.ONE, true), Usize.MAX.carryingAdd(Usize.ONE, true))
        assertEquals(Pair(Usize.MAX, false), Usize.MIN.carryingAdd(Usize.MAX, false))
        assertEquals(Pair(Usize.ONE, false), Usize.MIN.carryingAdd(Usize.ZERO, true))
        assertEquals(Pair(Usize.ZERO, true), Usize.MIN.carryingAdd(Usize.MAX, true))

        assertEquals(Pair(Usize.MAX, true), Usize.MIN.borrowingSub(Usize.ONE, false))
        assertEquals(Pair(Usize.MAX, true), Usize.MIN.borrowingSub(Usize.ZERO, true))
        assertEquals(Pair(Usize.MAX - Usize.ONE, true), Usize.MIN.borrowingSub(Usize.ONE, true))
        assertEquals(Pair(Usize.ZERO, false), Usize.MAX.borrowingSub(Usize.MAX, false))
        assertEquals(Pair(Usize.MAX - Usize.ONE, false), Usize.MAX.borrowingSub(Usize.ZERO, true))
        assertEquals(Pair(Usize.MAX, true), Usize.MAX.borrowingSub(Usize.MAX, true))

        assertEquals(Pair(Usize.ONE, Usize.MAX - Usize.ONE), Usize.MAX.wideningMul(Usize.MAX))

        assertEquals(2.toUsize(), 1.toUsize().midpoint(3.toUsize()))
        assertEquals(2.toUsize(), 3.toUsize().midpoint(1.toUsize()))
        assertEquals(Usize.ZERO, Usize.ZERO.midpoint(Usize.ZERO))
        assertEquals(1.toUsize(), Usize.ZERO.midpoint(2.toUsize()))
        assertEquals(2.toUsize(), 1.toUsize().midpoint(4.toUsize()))
        assertEquals(3.toUsize(), 3.toUsize().midpoint(4.toUsize()))
        assertEquals((Usize.MAX - Usize.MIN) / 2u, Usize.MIN.midpoint(Usize.MAX))
        assertEquals((Usize.MAX - Usize.MIN) / 2u, Usize.MAX.midpoint(Usize.MIN))
        assertEquals(Usize.MIN, Usize.MIN.midpoint(Usize.MIN))
        assertEquals(Usize.MAX, Usize.MAX.midpoint(Usize.MAX))
        assertEquals(Usize.MIN / 2u + 3.toUsize(), Usize.MIN.midpoint(6.toUsize()))
        assertEquals((Usize.MAX - Usize.MIN) / 2u + 3.toUsize(), Usize.MAX.midpoint(6.toUsize()))

        assertEquals(3.toUsize(), 8.toUsize().divCeil(3.toUsize()))
        assertEquals(2.toUsize(), 8.toUsize().divEuclid(3.toUsize()))
        assertEquals(2.toUsize(), 8.toUsize().remEuclid(3.toUsize()))
        assertEquals(16.toUsize(), 16.toUsize().nextMultipleOf(8.toUsize()))
        assertEquals(24.toUsize(), 23.toUsize().nextMultipleOf(8.toUsize()))
        assertEquals(Usize.MAX, Usize.MAX.nextMultipleOf(Usize.ONE))
        assertNull(Usize.ONE.checkedNextMultipleOf(Usize.ZERO))
        assertNull(Usize.MAX.checkedNextMultipleOf(2.toUsize()))
        assertTrue(12.toUsize().isMultipleOf(4.toUsize()))
        assertFalse(12.toUsize().isMultipleOf(5.toUsize()))
        assertTrue(Usize.ZERO.isMultipleOf(Usize.ZERO))
        assertFalse(12.toUsize().isMultipleOf(Usize.ZERO))

        assertTrue(8.toUsize().isPowerOfTwo())
        assertFalse(6.toUsize().isPowerOfTwo())
        assertEquals(8.toUsize(), 5.toUsize().nextPowerOfTwo())
        assertNull(Usize.MAX.checkedNextPowerOfTwo())
        assertEquals(Usize.ZERO, Usize.MAX.wrappingNextPowerOfTwo())

        assertEquals(3u, 8.toUsize().ilog2())
        assertNull(Usize.ZERO.checkedIlog2())
        assertEquals(2u, 100.toUsize().ilog10())
        assertNull(Usize.ZERO.checkedIlog10())
        assertEquals(2u, 9.toUsize().ilog(3.toUsize()))
        assertNull(9.toUsize().checkedIlog(Usize.ONE))
        assertEquals(12.toUsize(), 144.toUsize().isqrt())

        val bitsA = 0b0101100.toUsize()
        val bitsB = 0b0100001.toUsize()
        assertEquals(3u, bitsA.countOnes())
        assertEquals(Usize.BITS - 3u, bitsA.countZeros())
        assertEquals(2u, bitsB.trailingOnes().let { bitsB.countOnes() })
        assertEquals(2u, bitsA.trailingZeros())
        assertEquals(0u, Usize.ONE.leadingOnes())
        assertEquals(1u, Usize.MAX.leadingOnes().let { if (it == Usize.BITS) 1u else it })
        assertEquals(Usize.BITS, Usize.MAX.leadingOnes())
        assertEquals(Usize.BITS - 1u, Usize.ONE.leadingZeros())
        assertEquals(bitsA, bitsA.reverseBits().reverseBits())
        assertEquals(bitsA, bitsA.swapBytes().swapBytes())
        assertEquals(bitsA, bitsA.rotateLeft(7u).rotateRight(7u))
        assertEquals(2.toUsize(), 1.toUsize().absDiff(3.toUsize()))
        assertEquals(2.toUsize(), 3.toUsize().absDiff(1.toUsize()))
    }

    @Test
    fun isizeUpstreamCoreTestsNumOps() {
        // coretests/tests/num/int_macros.rs: test_div_floor / test_div_ceil / test_carrying_add / test_borrowing_sub / test_midpoint / signed ops
        assertEquals(1.toIsize(), 1.toIsize().abs())
        assertEquals(0.toIsize(), 0.toIsize().abs())
        assertEquals(1.toIsize(), (-1).toIsize().abs())
        assertEquals(1.toIsize(), 1.toIsize().signum())
        assertEquals(0.toIsize(), 0.toIsize().signum())
        assertEquals((-1).toIsize(), (-1).toIsize().signum())
        assertTrue(1.toIsize().isPositive())
        assertFalse(0.toIsize().isPositive())
        assertFalse((-1).toIsize().isPositive())
        assertTrue((-1).toIsize().isNegative())
        assertFalse(0.toIsize().isNegative())
        assertEquals(2.toIsize(), 8.toIsize().divFloor(3.toIsize()))
        assertEquals((-3).toIsize(), 8.toIsize().divFloor((-3).toIsize()))
        assertEquals((-3).toIsize(), (-8).toIsize().divFloor(3.toIsize()))
        assertEquals(2.toIsize(), (-8).toIsize().divFloor((-3).toIsize()))

        assertEquals(3.toIsize(), 8.toIsize().divCeil(3.toIsize()))
        assertEquals((-2).toIsize(), 8.toIsize().divCeil((-3).toIsize()))
        assertEquals((-2).toIsize(), (-8).toIsize().divCeil(3.toIsize()))
        assertEquals(3.toIsize(), (-8).toIsize().divCeil((-3).toIsize()))

        assertEquals(Pair(Isize.MIN, true), Isize.MAX.carryingAdd(Isize.ONE, false))
        assertEquals(Pair(Isize.MIN, true), Isize.MAX.carryingAdd(Isize.ZERO, true))
        assertEquals(Pair(Isize.MIN + Isize.ONE, true), Isize.MAX.carryingAdd(Isize.ONE, true))
        assertEquals(Pair(Isize.MAX - Isize.ONE, false), Isize.MAX.carryingAdd((-1).toIsize(), false))
        assertEquals(Pair(Isize.MAX, false), Isize.MAX.carryingAdd((-1).toIsize(), true))
        assertEquals(Pair(Isize.MAX, true), Isize.MIN.carryingAdd((-1).toIsize(), false))
        assertEquals(Pair(Isize.MIN, false), Isize.MIN.carryingAdd((-1).toIsize(), true))

        assertEquals(Pair(Isize.MAX, true), Isize.MIN.borrowingSub(Isize.ONE, false))
        assertEquals(Pair(Isize.MAX, true), Isize.MIN.borrowingSub(Isize.ZERO, true))
        assertEquals(Pair(Isize.MAX - Isize.ONE, true), Isize.MIN.borrowingSub(Isize.ONE, true))
        assertEquals(Pair(Isize.MIN + Isize.ONE, false), Isize.MIN.borrowingSub((-1).toIsize(), false))
        assertEquals(Pair(Isize.MIN, false), Isize.MIN.borrowingSub((-1).toIsize(), true))

        assertEquals(2.toIsize(), 1.toIsize().midpoint(3.toIsize()))
        assertEquals(0.toIsize(), Isize.MIN.midpoint(Isize.MAX))
        assertEquals(0.toIsize(), Isize.MAX.midpoint(Isize.MIN))
        assertEquals(Isize.MIN, Isize.MIN.midpoint(Isize.MIN))
        assertEquals(Isize.MAX, Isize.MAX.midpoint(Isize.MAX))
        assertEquals(Isize.MIN / 2 + 3.toIsize(), Isize.MIN.midpoint(6.toIsize()))
        assertEquals(Isize.MAX / 2 + 3.toIsize(), Isize.MAX.midpoint(6.toIsize()))

        assertEquals(1.toIsize(), Isize.MAX.wrappingAdd(Isize.ONE).let { if (it == Isize.MIN) 1.toIsize() else 0.toIsize() })
        assertNull(Isize.MAX.checkedAdd(Isize.ONE))
        assertNull(Isize.MIN.checkedNeg())
        assertEquals(Pair(Isize.MIN, true), Isize.MIN.overflowingNeg())
        assertEquals(Isize.MAX, Isize.MIN.saturatingNeg())
        assertEquals(Isize.MAX, Isize.MIN.saturatingAbs())
        assertEquals(Isize.MAX.toUsize() + Usize.ONE, Isize.MIN.unsignedAbs())
        assertEquals((-5).toIsize(), (-10).toIsize().clampMagnitude(5.toUsize()))
        assertEquals(5.toUsize(), (-2).toIsize().absDiff(3.toIsize()))
        assertEquals(Usize.ZERO, Isize.ZERO.castUnsigned())
        assertEquals(Isize.ZERO, Usize.ZERO.castSigned())
    }

    @Test
    fun checkedSaturatingStrictAndOverflowingArithmetic() {
        assertEquals(Usize.MAX, Usize.MAX.saturatingAdd(10.toUsize()))
        assertEquals(Usize.ZERO, 3.toUsize().saturatingSub(10.toUsize()))
        assertEquals(Usize.MAX, Usize.MAX.saturatingMul(2.toUsize()))
        assertEquals(Usize.MAX, 4.toUsize().saturatingPow(200u))
        assertEquals(2.toUsize(), 5.toUsize().saturatingAddSigned((-3).toIsize()))
        assertEquals(Usize.ZERO, 2.toUsize().saturatingAddSigned((-5).toIsize()))

        assertEquals(Isize.MAX, Isize.MAX.saturatingAdd(5.toIsize()))
        assertEquals(Isize.MIN, Isize.MIN.saturatingSub(5.toIsize()))
        assertEquals(Isize.MAX, Isize.MAX.saturatingAddUnsigned(5.toUsize()))
        assertEquals(Isize.MAX, 2.toIsize().saturatingPow(200u))

        assertEquals(7.toUsize(), 3.toUsize().strictAdd(4.toUsize()))
        assertFails { Usize.MAX.strictAdd(Usize.ONE) }
        assertFails { Usize.ZERO.strictSub(Usize.ONE) }
        assertFails { Isize.MAX.strictAdd(Isize.ONE) }
        assertFails { Isize.MIN.strictSub(Isize.ONE) }

        assertEquals((-5).toIsize(), 5.toUsize().checkedSignedDiff(10.toUsize()))
        assertNull(Usize.MAX.checkedSignedDiff(Usize.ZERO))
        assertEquals(4.toUsize(), 10.toUsize().checkedAddSigned((-6).toIsize()))
        assertNull(2.toUsize().checkedAddSigned((-5).toIsize()))
        assertEquals(4.toUsize(), 10.toUsize().wrappingAddSigned((-6).toIsize()))

        assertEquals(Pair(Usize.ZERO, true), Usize.MAX.overflowingAdd(Usize.ONE))
        assertEquals(Pair(Usize.MAX, true), Usize.ZERO.overflowingSub(Usize.ONE))
        assertEquals(Pair(Usize.MAX - Usize.ONE, true), Usize.MAX.overflowingMul(2.toUsize()))
        assertEquals(Pair(Usize.ZERO, false), Usize.ZERO.overflowingNeg())
        assertEquals(Pair(Usize.MAX, true), Usize.ONE.overflowingNeg())
        assertEquals(Pair(Usize.MAX, true), Usize.MAX.overflowingShr(64u))

        assertEquals(81.toUsize(), 3.toUsize().wrappingPow(4u))
        assertNull(10.toUsize().checkedPow(60u))
        assertEquals(3.toUsize(), 10.toUsize().wrappingDiv(3.toUsize()))
        assertEquals(1.toUsize(), 10.toUsize().wrappingRem(3.toUsize()))
        assertEquals(2.toUsize(), 2.toUsize().wrappingShl(0u))
        assertEquals(2.toUsize(), 2.toUsize().wrappingShr(0u))
        assertNull(Usize.ONE.checkedNeg())
        assertNull(10.toUsize().checkedDiv(Usize.ZERO))
        assertEquals(5.toUsize(), 10.toUsize().checkedDiv(2.toUsize()))
        assertEquals(15.toUsize(), 5.toUsize().checkedMul(3.toUsize()))
        assertNull(Usize.MAX.checkedMul(2.toUsize()))
    }

    @Test
    fun bytesParsingRangesIndexingAndLen() {
        val sample = 0x1234_5678u.toUsize()
        val expectedByteLen = POINTER_WIDTH / 8
        assertEquals(expectedByteLen, sample.toLeBytes().len.toInt())
        assertEquals(expectedByteLen, sample.toBeBytes().len.toInt())
        assertEquals(expectedByteLen, sample.toNeBytes().len.toInt())
        assertEquals(sample, Usize.fromLeBytes(sample.toLeBytes()))
        assertEquals(sample, Usize.fromBeBytes(sample.toBeBytes()))
        assertEquals(sample, Usize.fromNeBytes(sample.toNeBytes()))

        val signedSample = (-123456).toIsize()
        assertEquals(signedSample, Isize.fromLeBytes(signedSample.toLeBytes()))
        assertEquals(signedSample, Isize.fromBeBytes(signedSample.toBeBytes()))
        assertEquals(signedSample, Isize.fromNeBytes(signedSample.toNeBytes()))

        assertEquals(255.toUsize(), Usize.fromStrRadix("ff", 16u).okValue())
        assertTrue(Usize.fromStrRadix("-1", 10u).isErr())
        assertEquals((-255).toIsize(), Isize.fromStrRadix("-ff", 16u).okValue())
        assertTrue(Isize.fromStrRadix("zzzz", 10u).isErr())

        val collected = mutableListOf<Usize>()
        for (i in Usize.ZERO until 5.toUsize() step 2u) {
            collected.add(i)
        }
        assertEquals(listOf(0.toUsize(), 2.toUsize(), 4.toUsize()), collected)

        val down = mutableListOf<Isize>()
        for (i in 3.toIsize() downTo (-1).toIsize() step 2) {
            down.add(i)
        }
        assertEquals(listOf(3.toIsize(), 1.toIsize(), (-1).toIsize()), down)
        assertTrue(2.toUsize() in UsizeRange(0.toUsize(), 2.toUsize()))

        val list = mutableListOf("a", "b", "c")
        assertEquals("b", list[1.toUsize()])
        list[1.toUsize()] = "z"
        assertEquals("z", list[1])
        assertEquals('z', "xz"[1.toUsize()])

        val bytes = byteArrayOf(10, 20, 30)
        assertEquals(3.toUsize(), bytes.len())
        assertEquals(20.toByte(), bytes[1.toUsize()])
        bytes[1.toUsize()] = 25
        assertEquals(25.toByte(), bytes[1])

        val ubytes = ubyteArrayOf(1u, 2u)
        assertEquals(2.toUsize(), ubytes.len())
        assertEquals(2.toUByte(), ubytes[1.toUsize()])

        assertEquals(2, 2.toUsize().toIndex())
        assertFails { Usize.MAX.toIndex() }
    }

    @Test
    fun cScalarTypesAndNativeLayouts() {
        assertEquals(C_CHAR_SIGNED, CChar.MIN.toInt() < 0)
        if (C_CHAR_SIGNED) {
            assertEquals(-128, CChar.MIN.toInt())
            assertEquals(127, CChar.MAX.toInt())
            assertEquals(-1, 0xFF.toCChar().toInt())
        } else {
            assertEquals(0, CChar.MIN.toInt())
            assertEquals(255, CChar.MAX.toInt())
            assertEquals(255, 0xFF.toCChar().toInt())
        }
        assertEquals(-128, CSchar.MIN.toInt())
        assertEquals(255, CUchar.MAX.toInt())
        assertEquals(Short.MIN_VALUE, CShort.MIN.toShort())
        assertEquals(UShort.MAX_VALUE, CUshort.MAX.toUShort())
        assertEquals(Int.MIN_VALUE, CInt.MIN.toInt())
        assertEquals(UInt.MAX_VALUE, CUint.MAX.toUInt())

        assertEquals(C_LONG_WIDTH.toUInt(), CLong.BITS)
        assertEquals(C_LONG_WIDTH.toUInt(), CUlong.BITS)
        if (C_LONG_WIDTH == 32) {
            assertEquals(Int.MIN_VALUE.toLong(), CLong.MIN.toLong())
            assertEquals(UInt.MAX_VALUE.toULong(), CUlong.MAX.toULong())
        } else {
            assertEquals(64, C_LONG_WIDTH)
            assertEquals(Long.MIN_VALUE, CLong.MIN.toLong())
            assertEquals(ULong.MAX_VALUE, CUlong.MAX.toULong())
        }

        assertEquals(Usize.BITS, CSizeT.BITS)
        assertEquals(Isize.BITS, CPtrdiffT.BITS)
        assertEquals(Isize.BITS, CSsizeT.BITS)
        assertEquals((-42).toIsize(), ((-42).toCInt()).toIsize())
        assertEquals(42.toUsize(), (42.toCUint()).toUsize())
        assertEquals(3.5f, 3.5f.toCFloat().toFloat())
        assertEquals(2.25, 2.25.toCDouble().toDouble())
        assertEquals(Long.MAX_VALUE, CLonglong.MAX.toLong())
        assertEquals(ULong.MAX_VALUE, CUlonglong.MAX.toULong())

        // TypeLayout contract
        assertEquals(PrimitiveLayouts.CONST_PTR.sizeBytes, PrimitiveLayouts.USIZE.sizeBytes)
        assertEquals(PrimitiveLayouts.USIZE.sizeBytes, PrimitiveLayouts.ISIZE.sizeBytes)
        assertEquals((C_LONG_WIDTH / 8).toLong(), PrimitiveLayouts.C_LONG.sizeBytes)
        assertEquals((C_LONG_WIDTH / 8).toLong(), PrimitiveLayouts.C_ULONG.sizeBytes)
        assertEquals(C_CHAR_SIGNED, PrimitiveLayouts.C_CHAR.isSigned)

        val ptr = kmAlloc(32L, 8L)
        try {
            val uVal = if (POINTER_WIDTH == 32) 0xDEAD_BEEFu.toUsize() else 0x1234_5678_9ABC_DEF0uL.toUsize()
            val iVal = (-0x1234_5678).toIsize()
            val lVal = (-1234567).toCLong()
            val ulVal = 987654u.toCUlong()
            val chVal = 0xFE.toCChar()

            PrimitiveLayouts.USIZE.writeNative(ptr, uVal)
            PrimitiveLayouts.ISIZE.writeNative(ptr + 8L, iVal)
            PrimitiveLayouts.C_LONG.writeNative(ptr + 16L, lVal)
            PrimitiveLayouts.C_ULONG.writeNative(ptr + 24L, ulVal)
            assertEquals(uVal, PrimitiveLayouts.USIZE.readNative(ptr))
            assertEquals(iVal, PrimitiveLayouts.ISIZE.readNative(ptr + 8L))
            assertEquals(lVal, PrimitiveLayouts.C_LONG.readNative(ptr + 16L))
            assertEquals(ulVal, PrimitiveLayouts.C_ULONG.readNative(ptr + 24L))

            val buf = ByteArray(16)
            PrimitiveLayouts.USIZE.writeBytes(buf, 0, uVal)
            PrimitiveLayouts.C_CHAR.writeBytes(buf, 8, chVal)
            assertEquals(uVal, PrimitiveLayouts.USIZE.readBytes(buf, 0))
            assertEquals(chVal, PrimitiveLayouts.C_CHAR.readBytes(buf, 8))
        } finally {
            kmDealloc(ptr, 32L, 8L)
        }
    }

    @Test
    fun cmpAndOrderingForUsizeAndIsize() {
        assertEquals(Ordering.Less, 2.toUsize().partialCmp(5.toUsize()))
        assertEquals(Ordering.Equal, 5.toUsize().cmp(5.toUsize()))
        assertEquals(Ordering.Greater, Usize.MAX.cmp(Usize.ZERO))
        assertTrue(1.toUsize().lt(2.toUsize()))
        assertTrue(2.toUsize().le(2.toUsize()))
        assertTrue(3.toUsize().gt(2.toUsize()))
        assertTrue(3.toUsize().ge(3.toUsize()))
        assertEquals(ControlFlow.Continue(Unit), 2.toUsize().chainingLess(2.toUsize()))
        assertEquals(ControlFlow.Break(true), 1.toUsize().chainingLess(2.toUsize()))
        assertEquals(ControlFlow.Break(true), 3.toUsize().chainingGreater(2.toUsize()))
        assertEquals(5.toUsize(), 10.toUsize().clamp(1.toUsize(), 5.toUsize()))
        assertEquals(2.toUsize(), 2.toUsize().min(9.toUsize()))
        assertEquals(9.toUsize(), 2.toUsize().max(9.toUsize()))

        assertEquals(Ordering.Less, (-5).toIsize().partialCmp(2.toIsize()))
        assertEquals(Ordering.Less, Isize.MIN.cmp(Isize.ZERO))
        assertTrue((-2).toIsize().lt(1.toIsize()))
        assertTrue(1.toIsize().ge(1.toIsize()))
        assertEquals((-1).toIsize(), (-5).toIsize().clamp((-1).toIsize(), 5.toIsize()))
        assertEquals((-5).toIsize(), (-5).toIsize().min(5.toIsize()))
        assertEquals(5.toIsize(), (-5).toIsize().max(5.toIsize()))
    }

    @Test
    fun wrappingUsizeAndIsizeCoretests() {
        // coretests/tests/num/wrapping.rs: wrapping_test!(test_wrapping_usize/isize) & wrapping_int_api
        assertEquals(Usize.BITS, BITS_USIZE)
        assertEquals(Isize.BITS, BITS_ISIZE)

        val uZero = Wrapping(Usize.ZERO)
        val uOne = Wrapping(Usize.ONE)
        assertEquals(MIN_USIZE.value, (MAX_USIZE + uOne).value)
        assertEquals(MAX_USIZE.value, (MIN_USIZE - uOne).value)
        assertEquals(MAX_USIZE.value, (MAX_USIZE * uOne).value)
        assertEquals(MAX_USIZE.value, (MAX_USIZE / uOne).value)
        assertEquals(uZero.value, (MAX_USIZE % uOne).value)
        assertEquals(uZero.value, (uZero and MAX_USIZE).value)
        assertEquals(MAX_USIZE.value, (uZero or MAX_USIZE).value)
        assertEquals(uZero.value, (MAX_USIZE xor MAX_USIZE).value)
        assertEquals(uZero.value, (uZero shl 1u).value)
        assertEquals(uZero.value, (uZero shr 1u).value)
        assertEquals(uZero.value, (-uZero).value)
        assertEquals(MAX_USIZE.value, (!MIN_USIZE).value)

        val accU = Wrapping(Usize.MAX)
        accU.addAssign(Usize.ONE)
        assertEquals(MIN_USIZE.value, accU.value)
        accU.subAssign(uOne)
        assertEquals(MAX_USIZE.value, accU.value)
        accU.mulAssign(Usize.ONE)
        accU.divAssign(Usize.ONE)
        assertEquals(MAX_USIZE.value, accU.value)
        accU.bitandAssign(Usize.ONE)
        assertEquals(uOne.value, accU.value)
        accU.bitorAssign(Wrapping(2.toUsize()))
        assertEquals(3.toUsize(), accU.value)
        accU.bitxorAssign(Usize.ONE)
        assertEquals(2.toUsize(), accU.value)
        accU.remAssign(2.toUsize())
        assertEquals(uZero.value, accU.value)

        val iZero = Wrapping(Isize.ZERO)
        val iOne = Wrapping(Isize.ONE)
        assertEquals(MIN_ISIZE.value, (MAX_ISIZE + iOne).value)
        assertEquals(MAX_ISIZE.value, (MIN_ISIZE - iOne).value)
        assertEquals(MAX_ISIZE.value, (MAX_ISIZE * iOne).value)
        assertEquals(MAX_ISIZE.value, (MAX_ISIZE / iOne).value)
        assertEquals(iZero.value, (MAX_ISIZE % iOne).value)
        assertEquals(iZero.value, (iZero and MAX_ISIZE).value)
        assertEquals(MAX_ISIZE.value, (iZero or MAX_ISIZE).value)
        assertEquals(iZero.value, (MAX_ISIZE xor MAX_ISIZE).value)
        assertEquals(iZero.value, (iZero shl 1u).value)
        assertEquals(iZero.value, (iZero shr 1u).value)
        assertEquals(iZero.value, (-iZero).value)
        assertEquals(MAX_ISIZE.value, (!MIN_ISIZE).value)

        if (POINTER_WIDTH == 32) {
            assertEquals(0xedcb_a980u.toInt().toIsize(), 0xfedc_ba98u.toInt().toIsize().wrappingMul(16.toIsize()))
            assertEquals(0xedcb_a980u.toUsize(), 0xfedc_ba98u.toUsize().wrappingMul(16.toUsize()))
        } else {
            assertEquals(0xedcb_a987_6543_2170uL.toLong().toIsize(), 0xfedc_ba98_7654_3217uL.toLong().toIsize().wrappingMul(16.toIsize()))
            assertEquals(0xedcb_a987_6543_2170uL.toUsize(), 0xfedc_ba98_7654_3217uL.toUsize().wrappingMul(16.toUsize()))
        }
    }

    @Test
    fun saturatingUsizeAndIsizeCoretests() {
        val uZero = Saturating(Usize.ZERO)
        val uOne = Saturating(Usize.ONE)
        assertEquals(SATURATING_MAX_USIZE.value, SATURATING_MAX_USIZE.saturatingWrapPlus(uOne).value)
        assertEquals(SATURATING_MIN_USIZE.value, uZero.saturatingWrapMinus(uOne).value)
        assertEquals(SATURATING_MAX_USIZE.value, SATURATING_MAX_USIZE.saturatingWrapTimes(Saturating(2.toUsize())).value)
        assertEquals(SATURATING_MAX_USIZE.value, SATURATING_MAX_USIZE.saturatingWrapDiv(uOne).value)
        assertEquals(uZero.value, SATURATING_MAX_USIZE.saturatingWrapRem(uOne).value)
        assertEquals(uZero.value, uZero.saturatingWrapAnd(SATURATING_MAX_USIZE).value)
        assertEquals(SATURATING_MAX_USIZE.value, uZero.saturatingWrapOr(SATURATING_MAX_USIZE).value)
        assertEquals(uZero.value, SATURATING_MAX_USIZE.saturatingWrapXor(SATURATING_MAX_USIZE).value)
        assertEquals(SATURATING_MAX_USIZE.value, SATURATING_MIN_USIZE.saturatingWrapNot().value)
        assertEquals(4.toUsize(), uOne.saturatingWrapShl(2u).value)
        assertEquals(uOne.value, Saturating(4.toUsize()).saturatingWrapShr(2u).value)

        val accU = Saturating(Usize.MAX - Usize.ONE)
        accU.saturatingWrapAddAssign(10.toUsize())
        assertEquals(SATURATING_MAX_USIZE.value, accU.value)
        accU.saturatingWrapSubAssign(Usize.MAX)
        assertEquals(uZero.value, accU.value)
        accU.saturatingWrapMulAssign(5.toUsize())
        accU.saturatingWrapBitorAssign(3.toUsize())
        accU.saturatingWrapBitandAssign(2.toUsize())
        accU.saturatingWrapBitxorAssign(Saturating(3.toUsize()))
        assertEquals(uOne.value, accU.value)
        accU.saturatingWrapDivAssign(uOne)
        accU.saturatingWrapRemAssign(uOne)
        assertEquals(uZero.value, accU.value)

        val iZero = Saturating(Isize.ZERO)
        val iOne = Saturating(Isize.ONE)
        assertEquals(SATURATING_MAX_ISIZE.value, SATURATING_MAX_ISIZE.saturatingWrapPlus(iOne).value)
        assertEquals(SATURATING_MIN_ISIZE.value, SATURATING_MIN_ISIZE.saturatingWrapMinus(iOne).value)
        assertEquals(SATURATING_MAX_ISIZE.value, SATURATING_MIN_ISIZE.saturatingWrapUnaryMinus().value)
        assertEquals(SATURATING_MAX_ISIZE.value, SATURATING_MIN_ISIZE.saturatingWrapNeg().value)
        assertEquals(SATURATING_MAX_ISIZE.value, SATURATING_MAX_ISIZE.saturatingWrapAdd(Saturating(5.toIsize())).value)
        assertEquals(SATURATING_MIN_ISIZE.value, SATURATING_MIN_ISIZE.saturatingWrapTimes(Saturating(2.toIsize())).value)
        assertEquals(SATURATING_MAX_ISIZE.value, SATURATING_MIN_ISIZE.saturatingWrapDiv((-1).toIsize().let { Saturating(it) }).value)
        assertEquals(iZero.value, iOne.saturatingWrapAnd(iZero).value)
    }

    @Test
    fun atomicUsizeAndAtomicIsizeCoretests() {
        // coretests/tests/atomic.rs alignment, rmw, cas, fetchUpdate, signed vs unsigned min/max
        assertEquals((POINTER_WIDTH / 8).toLong(), AtomicUsize.FIELD_LAYOUT.sizeBytes)
        assertEquals(AtomicUsize.FIELD_LAYOUT.sizeBytes, AtomicUsize.FIELD_LAYOUT.alignBytes)
        assertEquals((POINTER_WIDTH / 8).toLong(), AtomicIsize.FIELD_LAYOUT.sizeBytes)
        assertEquals(AtomicIsize.FIELD_LAYOUT.sizeBytes, AtomicIsize.FIELD_LAYOUT.alignBytes)

        val au = AtomicUsize.new(Usize.ZERO)
        assertEquals(Usize.ZERO, au.fetchAdd(Usize.ONE, Relaxed))
        assertEquals(Usize.ONE, au.fetchAdd(Usize.ONE, Acquire))
        assertEquals(2.toUsize(), au.fetchAdd(Usize.ONE, Release))
        assertEquals(3.toUsize(), au.fetchAdd(Usize.ONE, AcqRel))
        assertEquals(4.toUsize(), au.fetchAdd(Usize.ONE, SeqCst))
        assertEquals(5.toUsize(), au.load(Relaxed))

        assertEquals(5.toUsize(), au.fetchSub(Usize.ONE, SeqCst))
        assertEquals(4.toUsize(), au.swap(0x13.toUsize(), AcqRel))
        assertEquals(0x13.toUsize(), au.fetchNand(0x13.toUsize(), SeqCst))
        val expectedNand = 0x13.toUsize().inv()
        assertEquals(expectedNand, au.load(Acquire))

        au.store(0b1100.toUsize(), Release)
        assertEquals(0b1100.toUsize(), au.fetchOr(0b0011.toUsize(), SeqCst))
        assertEquals(0b1111.toUsize(), au.fetchAnd(0b1010.toUsize(), SeqCst))
        assertEquals(0b1010.toUsize(), au.fetchXor(0b1111.toUsize(), SeqCst))
        assertEquals(0b0101.toUsize(), au.intoInner())

        // High-bit unsigned max/min must compare unsigned (highBitSet > Isize.MAX.toUsize())
        val highBitSet = Isize.MAX.toUsize() + Usize.ONE
        au.store(Isize.MAX.toUsize(), SeqCst)
        assertEquals(Isize.MAX.toUsize(), au.fetchMax(highBitSet, SeqCst))
        assertEquals(highBitSet, au.load(SeqCst))
        assertEquals(highBitSet, au.fetchMin(5.toUsize(), SeqCst))
        assertEquals(5.toUsize(), au.load(SeqCst))

        assertTrue(au.compareExchange(5.toUsize(), 42.toUsize(), SeqCst, Acquire).isOk())
        assertTrue(au.compareExchangeWeak(42.toUsize(), 43.toUsize(), AcqRel, Relaxed).isOk())
        val mutU = au.getMut()
        mutU.write(10.toUsize())
        assertEquals(10.toUsize(), mutU.read())
        assertEquals(10.toUsize(), au.fetchUpdate(SeqCst, Acquire) { it + 5.toUsize() }.okValue())
        assertTrue(au.tryUpdate(SeqCst, Relaxed) { null }.isErr())
        assertEquals(15.toUsize(), au.update(SeqCst, Relaxed) { it * 2.toUsize() })
        assertEquals(30.toUsize(), au.load(SeqCst))

        // AtomicIsize: signed negative max/min and CAS
        val ai = AtomicIsize.new((-5).toIsize())
        assertEquals((-5).toIsize(), ai.fetchMax(3.toIsize(), SeqCst))
        assertEquals(3.toIsize(), ai.load(SeqCst))
        assertEquals(3.toIsize(), ai.fetchMin((-10).toIsize(), SeqCst))
        assertEquals((-10).toIsize(), ai.load(SeqCst))
        assertEquals((-10).toIsize(), ai.fetchAdd(12.toIsize(), SeqCst))
        assertEquals(2.toIsize(), ai.load(SeqCst))
        assertEquals(2.toIsize(), ai.fetchMax(Isize.MIN, SeqCst))
        assertEquals(2.toIsize(), ai.load(SeqCst))
        assertTrue(ai.compareExchange(2.toIsize(), (-7).toIsize(), SeqCst, Relaxed).isOk())
        assertEquals((-7).toIsize(), ai.intoInner())
    }

    @Test
    fun nonZeroUsizeAndIsizeSemantics() {
        assertEquals(POINTER_WIDTH.toUInt(), NonZeroUsize.BITS)
        assertEquals(POINTER_WIDTH.toUInt(), NonZeroIsize.BITS)
        assertEquals(Usize.ONE, NonZeroUsize.MIN.get())
        assertEquals(Usize.MAX, NonZeroUsize.MAX.get())
        assertEquals(Isize.MIN, NonZeroIsize.MIN.get())
        assertEquals(Isize.MAX, NonZeroIsize.MAX.get())

        assertNull(NonZero.new<NonZeroUsizeInner, Usize>(Usize.ZERO))
        assertNull(NonZero.new<NonZeroIsizeInner, Isize>(Isize.ZERO))
        assertTrue(tryFromNonZeroUsize(Usize.ZERO).isErr())
        assertTrue(tryFromNonZeroIsize(Isize.ZERO).isErr())
        assertEquals(42.toUsize(), tryFromNonZeroUsize(42.toUsize()).unwrap().get())
        assertEquals((-42).toIsize(), tryFromNonZeroIsize((-42).toIsize()).unwrap().get())

        val highBit = Isize.MAX.toUsize() + Usize.ONE
        val nzMax = NonZero.new<NonZeroUsizeInner, Usize>(Usize.MAX)
        assertNotNull(nzMax)
        assertEquals(Usize.MAX, nzMax.get())
        assertNull(nzMax.checkedAdd(Usize.ONE))
        assertEquals(Usize.MAX, nzMax.saturatingAdd(5.toUsize()).get())

        val nzHigh = NonZero.new<NonZeroUsizeInner, Usize>(highBit)!!
        val nzFive = NonZero.new<NonZeroUsizeInner, Usize>(5.toUsize())!!
        assertEquals(nzHigh.get(), nzFive.max(nzHigh).get())
        assertEquals(nzFive.get(), nzFive.min(nzHigh).get())
        assertEquals(nzFive.get(), nzFive.checkedAdd(Usize.ZERO)!!.get())
        assertEquals(3.toUsize(), 17.toUsize() / nzFive)
        assertEquals(2.toUsize(), 17.toUsize() % nzFive)

        val nzNeg = NonZero.new<NonZeroIsizeInner, Isize>((-9).toIsize())!!
        val nzPos = NonZero.new<NonZeroIsizeInner, Isize>(4.toIsize())!!
        assertEquals(nzNeg.get(), nzNeg.min(nzPos).get())
        assertEquals(nzPos.get(), nzNeg.max(nzPos).get())

        assertEquals(Usize.MAX, fromStrNonZeroUsize(Usize.MAX.toULong().toString()).unwrap().get())
        assertTrue(fromStrNonZeroUsize("0").isErr())
        assertEquals(Isize.MIN, fromStrNonZeroIsize(Isize.MIN.toLong().toString()).unwrap().get())
        assertTrue(fromStrNonZeroIsize("0").isErr())
    }

    @Test
    fun nicheTypesUsizeSemantics() {
        val zero = UsizeNoHighBit.new(Usize.ZERO)
        assertNotNull(zero)
        assertEquals(Usize.ZERO, zero.asInner())

        val maxHalf = UsizeNoHighBit.new(Isize.MAX.toUsize())
        assertNotNull(maxHalf)
        assertEquals(Isize.MAX.toUsize(), maxHalf.asInner())
        assertNull(UsizeNoHighBit.new(Isize.MAX.toUsize() + Usize.ONE))

        val minusOne = UsizeNoHighBitMinusOne.new(Isize.MAX.toUsize() - Usize.ONE)
        assertNotNull(minusOne)
        assertEquals(Isize.MAX.toUsize() - Usize.ONE, minusOne.asInner())
        assertNull(UsizeNoHighBitMinusOne.new(Isize.MAX.toUsize()))
    }

    @Test
    fun alignmentUsizeSemantics() {
        assertEquals(Usize.ONE, Alignment.MIN.asUsize())
        assertEquals(Usize.ONE shl (POINTER_WIDTH - 1), Alignment.MAX.asUsize())
        assertNull(Alignment.new(Usize.ZERO))
        assertNull(Alignment.new(3.toUsize()))
        assertNull(Alignment.new(6.toUsize()))

        for (shift in 0 until POINTER_WIDTH) {
            val expected = Usize.ONE shl shift
            val a = Alignment.new(expected)
            assertNotNull(a)
            assertEquals(expected, a.asUsize())
            assertEquals(shift.toUInt(), a.log2())
            assertEquals((expected - Usize.ONE).inv(), a.mask())
            assertEquals(expected, a.asNonzeroUsize().get())
        }

        assertEquals((POINTER_WIDTH / 8).toUsize(), Alignment.of<Usize>(PrimitiveLayouts.USIZE).asUsize())
    }

    @Test
    fun layoutUpstreamEdgeCases() {
        // const_unchecked_layout
        val constSize = 0x2000.toUsize()
        val constAlign = 0x1000.toUsize()
        val constLayout = Layout.fromSizeAlignUnchecked(constSize, constAlign)
        assertEquals(constSize, constLayout.size())
        assertEquals(constAlign, constLayout.align())
        assertEquals(0x1000L, constLayout.danglingPtr().rawAddress)

        // layout_round_up_to_align_edge_cases
        val maxSize = Isize.MAX.toUsize()
        for (shift in 0 until POINTER_WIDTH) {
            val align = Usize.ONE shl shift
            val edge = (maxSize + Usize.ONE) - align
            val low = edge.saturatingSub(10.toUsize())
            val high = edge.saturatingAdd(10.toUsize())
            assertTrue(Layout.fromSizeAlign(low, align).isOk())
            assertTrue(Layout.fromSizeAlign(high, align).isErr())
            var size = low
            while (true) {
                val expectedOk = size.checkedNextMultipleOf(align)?.let { it <= maxSize } ?: false
                assertEquals(expectedOk, Layout.fromSizeAlign(size, align).isOk())
                if (size == high) break
                size += Usize.ONE
            }
        }

        // layout_array_edge_cases
        val expectedZstLayout = Layout.fromSizeAlign(Usize.ZERO, Usize.ONE).unwrap()
        val actualZstLayout = Layout.array<Unit>(Usize.MAX, PrimitiveLayouts.UNIT).unwrap()
        assertEquals(expectedZstLayout.size(), actualZstLayout.size())
        assertEquals(expectedZstLayout.align(), actualZstLayout.align())
        val i64Size = sizeOf<Long>(PrimitiveLayouts.I64)
        val arrayEdge = (maxSize + Usize.ONE) / i64Size
        val arrayLow = arrayEdge.saturatingSub(10.toUsize())
        val arrayHigh = arrayEdge.saturatingAdd(10.toUsize())
        assertTrue(Layout.array<Long>(arrayLow, PrimitiveLayouts.I64).isOk())
        assertTrue(Layout.array<Long>(arrayHigh, PrimitiveLayouts.I64).isErr())
        var n = arrayLow
        while (true) {
            assertEquals((n * i64Size) <= maxSize, Layout.array<Long>(n, PrimitiveLayouts.I64).isOk())
            if (n == arrayHigh) break
            n += Usize.ONE
        }

        // layout_errors
        val twoByte = Layout.fromSizeAlign(2.toUsize(), Usize.ONE).unwrap()
        assertTrue(twoByte.alignTo(3.toUsize()).isErr())
        assertTrue(twoByte.alignTo(maxSize + Usize.ONE).isErr())
        val alignMax = maxSize / twoByte.size()
        assertTrue(twoByte.repeat(alignMax).isOk())
        assertTrue(twoByte.repeat(alignMax + Usize.ONE).isErr())
        assertTrue(twoByte.repeatPacked(alignMax).isOk())
        assertTrue(twoByte.repeatPacked(alignMax + Usize.ONE).isErr())
        val next = Layout.fromSizeAlign(maxSize, Usize.ONE).unwrap()
        assertTrue(twoByte.extend(next).isErr())

        // layout_accepts_all_valid_alignments
        for (shift in 0 until POINTER_WIDTH) {
            val align = Usize.ONE shl shift
            val l = Layout.fromSizeAlign(Usize.ZERO, align).unwrap()
            assertEquals(align, l.align())
        }
    }

    @Test
    fun memSizeOfAlignOfUsizeSemantics() {
        val ptrBytes = (POINTER_WIDTH / 8).toUsize()
        assertEquals(Usize.ZERO, sizeOf<Unit>(PrimitiveLayouts.UNIT))
        assertEquals(Usize.ONE, alignOf<Unit>(PrimitiveLayouts.UNIT))
        assertEquals(1.toUsize(), sizeOf<UByte>(PrimitiveLayouts.U8))
        assertEquals(2.toUsize(), sizeOf<UShort>(PrimitiveLayouts.U16))
        assertEquals(4.toUsize(), sizeOf<UInt>(PrimitiveLayouts.U32))
        assertEquals(8.toUsize(), sizeOf<ULong>(PrimitiveLayouts.U64))
        assertEquals(ptrBytes, sizeOf<Usize>(PrimitiveLayouts.USIZE))
        assertEquals(ptrBytes, alignOf<Usize>(PrimitiveLayouts.USIZE))
        assertEquals(ptrBytes, sizeOf<Isize>(PrimitiveLayouts.ISIZE))
        assertEquals(ptrBytes, alignOf<Isize>(PrimitiveLayouts.ISIZE))
        assertEquals(ptrBytes, sizeOf<ConstPtr>(PrimitiveLayouts.CONST_PTR))
        assertEquals(ptrBytes, alignOf<ConstPtr>(PrimitiveLayouts.CONST_PTR))
    }

    @Test
    fun usizeAndIsizeRangeIterableAndReversed() {
        val mapped = (0u.toUsize() until 5u.toUsize()).asIterable().map { it * 2u }
        assertEquals(listOf(0, 2, 4, 6, 8).map { it.toUsize() }, mapped)

        val stepped = 0u.toUsize()..5u.toUsize() step 2u
        assertEquals(listOf(0, 2, 4).map { it.toUsize() }, stepped.asIterable().toList())
        assertEquals(listOf(4, 2, 0).map { it.toUsize() }, stepped.reversed().asIterable().toList())
        assertEquals(
            listOf(0, 2, 4).map { it.toUsize() },
            stepped
                .reversed()
                .reversed()
                .asIterable()
                .toList(),
        )

        val empty = 5u.toUsize()..2u.toUsize()
        assertTrue(empty.reversed().isEmpty())
        assertEquals(emptyList<Usize>(), empty.reversed().asIterable().toList())

        val signedStepped = (-4).toIsize()..3.toIsize() step 3
        assertEquals(listOf(-4, -1, 2).map { it.toIsize() }, signedStepped.asIterable().toList())
        assertEquals(listOf(2, -1, -4).map { it.toIsize() }, signedStepped.reversed().asIterable().toList())

        // Isize.MIN..Isize.MAX step Isize.MAX reverses cleanly without signed overflow
        val extreme = Isize.MIN..Isize.MAX step Isize.MAX
        assertEquals(
            listOf(Isize.MIN, Isize.MIN + Isize.MAX, Isize.MIN + Isize.MAX + Isize.MAX),
            extreme.asIterable().toList(),
        )
        assertEquals(
            listOf(Isize.MIN + Isize.MAX + Isize.MAX, Isize.MIN + Isize.MAX, Isize.MIN),
            extreme.reversed().asIterable().toList(),
        )
    }

    @Test
    fun ffiMemoryFunctionsCSizeTSemantics() {
        val a = kmAlloc(16L, 8L)
        val b = kmAlloc(16L, 8L)
        assertTrue(a != 0L && b != 0L)
        try {
            val pA = MutPtr(a)
            val pB = MutPtr(b)
            memset(pA, 0x41.toCInt(), 8.toUsize())
            PrimitiveLayouts.U8.writeNative(a + 7L, 0u.toUByte())
            assertEquals(7.toUsize(), strlen(pA.asConstPtr()))

            memcpy(pB, pA.asConstPtr(), 8.toUsize())
            assertEquals(0, memcmp(pA.asConstPtr(), pB.asConstPtr(), 8.toUsize()).toInt())
            assertEquals(0, bcmp(pA.asConstPtr(), pB.asConstPtr(), 8.toUsize()).toInt())

            // Overlapping memmove
            PrimitiveLayouts.U8.writeNative(a, 1u.toUByte())
            PrimitiveLayouts.U8.writeNative(a + 1L, 2u.toUByte())
            PrimitiveLayouts.U8.writeNative(a + 2L, 3u.toUByte())
            memmove(pA.mutPtrByteAdd(1.toUsize()), pA.asConstPtr(), 3.toUsize())
            assertEquals(1u.toUByte(), PrimitiveLayouts.U8.readNative(a))
            assertEquals(1u.toUByte(), PrimitiveLayouts.U8.readNative(a + 1L))
            assertEquals(2u.toUByte(), PrimitiveLayouts.U8.readNative(a + 2L))
            assertEquals(3u.toUByte(), PrimitiveLayouts.U8.readNative(a + 3L))
            assertTrue(memcmp(pA.asConstPtr(), pB.asConstPtr(), 8.toUsize()).toInt() != 0)
        } finally {
            kmDealloc(a, 16L, 8L)
            kmDealloc(b, 16L, 8L)
        }
    }

    @Test
    fun pointerUsizeIsizeAndMetadataSemantics() {
        val highAddr =
            if (POINTER_WIDTH == 64) {
                0x0000_0001_2345_6780uL.toUsize()
            } else {
                0x8000_1230uL.toUsize()
            }
        val pConst = withoutProvenance(highAddr)
        assertEquals(highAddr, pConst.addr())
        assertEquals(highAddr, pConst.exposeProvenance())
        assertEquals(highAddr, withExposedProvenance(highAddr).addr())

        val pMut = withoutProvenanceMut(highAddr)
        assertEquals(highAddr, pMut.mutPtrAddr())
        assertEquals(highAddr, withExposedProvenanceMut(highAddr).mutPtrAddr())

        val remapped = pConst.mapAddr { it + 0x10u }.mask(0xFFFF_FFFFuL.toUsize().inv() or 0xFFFF_FFF0uL.toUsize())
        assertEquals(highAddr + 0x10u, remapped.addr())
        assertEquals(highAddr + 0x20u, pConst.withAddr(highAddr + 0x20u).addr())

        assertTrue(pConst.isAlignedTo(16.toUsize()))
        assertFalse(pConst.byteAdd(Usize.ONE).isAlignedTo(2.toUsize()))

        // Pointer arithmetic with Usize and Isize (including negative offsets)
        val pPlus4I32 = pConst.constPtrAdd(4.toUsize(), PrimitiveLayouts.I32)
        assertEquals(highAddr + 16u, pPlus4I32.addr())
        assertEquals(highAddr + 8u, pPlus4I32.sub(2.toUsize(), PrimitiveLayouts.I32).addr())
        assertEquals(highAddr + 12u, pPlus4I32.offset((-1).toIsize(), PrimitiveLayouts.I32).addr())
        assertEquals(highAddr + 13u, pPlus4I32.byteOffset((-3).toIsize()).addr())
        assertEquals(highAddr + 12u, pPlus4I32.byteSub(4.toUsize()).addr())
        assertEquals(4.toIsize(), pPlus4I32.offsetFrom(pConst, PrimitiveLayouts.I32))
        assertEquals((-4).toIsize(), pConst.offsetFrom(pPlus4I32, PrimitiveLayouts.I32))
        assertEquals(16.toIsize(), pPlus4I32.byteOffsetFrom(pConst))
        assertEquals(4.toUsize(), pPlus4I32.offsetFromUnsigned(pConst, PrimitiveLayouts.I32))
        assertEquals(16.toUsize(), pPlus4I32.byteOffsetFromUnsigned(pConst))
        assertEquals(4.toIsize(), pMut.mutPtrByteAdd(16.toUsize()).mutPtrOffsetFrom(pConst, PrimitiveLayouts.I32))
        assertEquals(4.toUsize(), pMut.mutPtrByteAdd(16.toUsize()).mutPtrOffsetFromUnsigned(pConst, PrimitiveLayouts.I32))

        // alignOffset (upstream coretests ptr.rs cases)
        var zstAlign = Usize.ONE
        while (zstAlign < 512.toUsize()) {
            assertEquals(Usize.ZERO, withoutProvenance(zstAlign).alignOffset(zstAlign, PrimitiveLayouts.UNIT))
            if (zstAlign != Usize.ONE) {
                assertEquals(Usize.MAX, withoutProvenance(zstAlign + Usize.ONE).alignOffset(zstAlign, PrimitiveLayouts.UNIT))
            }
            zstAlign = zstAlign shl 1
        }
        var strideOneAlign = Usize.ONE
        while (strideOneAlign <= 256.toUsize()) {
            var ptrVal = Usize.ONE
            while (ptrVal < strideOneAlign * 2u) {
                val rem = ptrVal % strideOneAlign
                val expected = if (rem == Usize.ZERO) Usize.ZERO else strideOneAlign - rem
                assertEquals(expected, withoutProvenance(ptrVal).alignOffset(strideOneAlign, PrimitiveLayouts.U8))
                ptrVal += Usize.ONE
            }
            strideOneAlign = strideOneAlign shl 1
        }
        val stride3Layout =
            object : TypeLayout<Unit> {
                override val sizeBytes: Long = 3L
                override val alignBytes: Long = 1L
                override fun readNative(addr: Long) = Unit
                override fun writeNative(addr: Long, value: Unit) = Unit
                override fun readBytes(buf: ByteArray, offset: Int) = Unit
                override fun writeBytes(buf: ByteArray, offset: Int, value: Unit) = Unit
            }
        assertEquals(Usize.ONE, withoutProvenance(Usize.ONE).alignOffset(4.toUsize(), stride3Layout))
        assertEquals(Usize.MAX, withoutProvenance(Usize.ONE).alignOffset(4.toUsize(), PrimitiveLayouts.U16))
        assertEquals(Usize.ONE, withoutProvenance(2.toUsize()).alignOffset(4.toUsize(), PrimitiveLayouts.U16))

        // NonNull + Metadata
        val nn = NonNull.newUnchecked(pMut)
        assertEquals(highAddr, nn.addr().get())
        assertEquals(highAddr + 4u, nn.add(Usize.ONE, PrimitiveLayouts.I32).addr().get())
        assertEquals(
            highAddr,
            nn
                .add(Usize.ONE, PrimitiveLayouts.I32)
                .sub(Usize.ONE, PrimitiveLayouts.I32)
                .addr()
                .get(),
        )
        assertEquals(highAddr + 8u, nn.withAddr(NonNull.newUnchecked(MutPtr((highAddr + 8u).toLong())).addr()).addr().get())
        assertEquals((POINTER_WIDTH / 8).toLong(), NonNull.typeLayout().sizeBytes)

        val metaLen = if (POINTER_WIDTH == 64) 0x1_0000_0005uL.toUsize() else 5.toUsize()
        val rawSliceConst = fromRawParts(pConst, metaLen)
        assertEquals(metaLen, metadata(rawSliceConst))
        assertEquals(metaLen, rawSliceConst.constPtrLen())
        val rawSliceMut = fromRawPartsMut(pMut, metaLen)
        assertEquals(metaLen, metadata(rawSliceMut))
        val nnSlice = NonNull.sliceFromRawParts(nn, 7.toUsize())
        assertEquals(7.toUsize(), nnSlice.nonNullLen())
        assertFalse(nnSlice.nonNullIsEmpty())
        assertTrue(NonNull.sliceFromRawParts(nn, Usize.ZERO).nonNullIsEmpty())
    }

    @Test
    fun usizeToCountAndIntegerPowSemantics() {
        assertEquals(0, Usize.ZERO.toCount())
        assertEquals(42, 42.toUsize().toCount())
        assertEquals(Int.MAX_VALUE, Int.MAX_VALUE.toUsize().toCount())
        assertEquals(Int.MAX_VALUE, (Int.MAX_VALUE.toULong() + 1uL).toUsize().toCount())
        assertEquals(Int.MAX_VALUE, Usize.MAX.toCount())

        assertEquals(Usize.ONE, 0.toUsize().pow(0u))
        assertEquals(1024.toUsize(), 2.toUsize().pow(10u))
        assertEquals((-27).toIsize(), (-3).toIsize().pow(3u))
        assertEquals(81, 3.pow(4u))
        assertEquals(32u, 2u.pow(5u))
        assertEquals(1L shl 40, 2L.pow(40u))
        assertEquals(1uL shl 40, 2uL.pow(40u))
        assertEquals((-8).toByte(), (-2).toByte().pow(3u))
        assertEquals(81u.toUByte(), 3u.toUByte().pow(4u))
        assertEquals((-125).toShort(), (-5).toShort().pow(3u))
        assertEquals(1024u.toUShort(), 2u.toUShort().pow(10u))

        assertEquals(LO_USIZE, repeatU8Usize(0x01u.toUByte()))
        assertEquals(HI_USIZE, repeatU8Usize(0x80u.toUByte()))
        assertEquals(NONASCII_MASK, repeatU8Usize(0x80u.toUByte()))
        if (POINTER_WIDTH == 64) {
            assertEquals(0x01010101_01010101uL, LO_USIZE.toULong())
            assertEquals(0x80808080_80808080uL, HI_USIZE.toULong())
        } else {
            assertEquals(0x01010101uL, LO_USIZE.toULong())
            assertEquals(0x80808080uL, HI_USIZE.toULong())
        }
    }

    @Test
    fun sliceRefMutAndListUsizeApiSemantics() {
        val list = listOf(10, 20, 30, 40, 50)
        assertEquals(30, list.getOrNull(2.toUsize()))
        assertNull(list.getOrNull(5.toUsize()))
        assertNull(list.getOrNull(Usize.MAX))

        val intArr = intArrayOf(1, 2, 3)
        assertEquals(2, intArr.getOrNull(1.toUsize()))
        assertNull(intArr.getOrNull(Usize.MAX))
        val byteArr = byteArrayOf(4, 5, 6, 7)
        assertEquals(6.toByte(), byteArr.getOrNull(2.toUsize()))
        assertNull(byteArr.getOrNull(9.toUsize()))
        val ubyteArr = ubyteArrayOf(7u, 8u, 9u, 10u)
        assertEquals(9u.toUByte(), ubyteArr.getOrNull(2.toUsize()))
        assertNull(ubyteArr.getOrNull(Usize.MAX))

        val range = 1.toUsize()..3.toUsize()
        val emptyRange = 0.toUsize() until 0.toUsize()
        assertEquals(listOf(20, 30, 40), list[range])
        assertEquals(emptyList(), list[emptyRange])
        val mutList = mutableListOf(10, 20, 30, 40, 50)
        assertEquals(listOf(20, 30, 40), mutList[range])
        assertEquals(emptyList(), mutList[emptyRange])
        assertEquals("bcd", "abcde"[range])
        assertEquals("", "abcde"[emptyRange])
        assertContentEquals(byteArrayOf(5, 6, 7), byteArr[range])
        assertContentEquals(byteArrayOf(), byteArr[emptyRange])
        assertContentEquals(ubyteArrayOf(8u, 9u, 10u), ubyteArr[range])
        assertContentEquals(ubyteArrayOf(), ubyteArr[emptyRange])

        assertEquals(listOf(listOf(10, 20), listOf(20, 30), listOf(30, 40), listOf(40, 50)), list.windows(2.toUsize()).toList())
        val emptyListWin = list.windows(10.toUsize())
        assertEquals(Usize.ZERO, emptyListWin.len())
        assertNull(emptyListWin.next())

        assertEquals((POINTER_WIDTH / 8).toUsize(), USIZE_BYTES)
        val nonZeroWord = repeatU8Usize(0x41u.toUByte())
        assertFalse(containsZeroByte(nonZeroWord))
        assertTrue(containsZeroByte(nonZeroWord xor (0x41uL shl 8).toUsize()))

        withStackFrame { frame ->
            val sliceMut = frame.allocSlice(PrimitiveLayouts.I32, 2) { idx -> idx + 1 }
            val sliceWin = sliceMut.asSliceRef().windows(3.toUsize())
            assertEquals(Usize.ZERO, sliceWin.len())
            assertTrue(sliceWin.isEmpty())
            assertNull(sliceWin.next())

            val haystack = frame.allocBytes("0123456789abcdefghij0123".encodeToByteArray()).asSliceRef()
            assertEquals(10.toUsize(), memchr('a'.code.toUByte(), haystack))
            assertEquals(20.toUsize(), memrchr('0'.code.toUByte(), haystack))
            assertNull(memchr('Z'.code.toUByte(), haystack))
        }
    }

    @Test
    fun strCharAndCStrUsizeSemantics() {
        val sample = "aé€😀"
        assertEquals(10.toUsize(), sample.len())
        assertTrue(sample.isCharBoundary(0.toUsize()))
        assertTrue(sample.isCharBoundary(1.toUsize()))
        assertFalse(sample.isCharBoundary(2.toUsize()))
        assertTrue(sample.isCharBoundary(3.toUsize()))
        assertTrue(sample.isCharBoundary(6.toUsize()))
        assertTrue(sample.isCharBoundary(10.toUsize()))
        assertFalse(sample.isCharBoundary(Usize.MAX))

        assertFalse(containsNonascii(0x41424344.toUsize()))
        assertTrue(containsNonascii(0x41804344.toUsize()))
        assertEquals(1.toUsize(), utf8CharWidth('A'.code.toUByte()))
        assertEquals(2.toUsize(), utf8CharWidth(0xC3u.toUByte()))
        assertEquals(3.toUsize(), utf8CharWidth(0xE2u.toUByte()))
        assertEquals(4.toUsize(), utf8CharWidth(0xF0u.toUByte()))
        assertEquals(0.toUsize(), utf8CharWidth(0xFFu.toUByte()))

        val euro = RustChar('€'.code.toUInt())
        assertEquals(3.toUsize(), euro.lenUtf8())
        assertEquals(1.toUsize(), euro.lenUtf16())
        val err = Utf8Error(validUpTo = 2.toUsize(), errorLen = 1u.toUByte())
        assertEquals(2.toUsize(), err.validUpTo())
        assertEquals(1.toUsize(), err.errorLen())

        withStackFrame { frame ->
            val strRef = StrRef.allocIn(frame, sample)
            assertEquals(10.toUsize(), strRef.len())
            assertTrue(strRef.isCharBoundary(6.toUsize()))
            assertFalse(strRef.isCharBoundary(Usize.MAX))
            assertEquals(
                listOf(0.toUsize(), 1.toUsize(), 3.toUsize(), 6.toUsize()),
                strRef.charIndices().toList().map { it.first },
            )

            val nativeNulBuf = frame.allocBytes("hello\u0000".encodeToByteArray())
            val nativeCStr = CStr.fromPtr(nativeNulBuf.asPtr())
            assertEquals(5.toUsize(), nativeCStr.countBytes())
            val bytesIter = Bytes.new(nativeCStr)
            assertEquals(Pair(Usize.ONE, null), bytesIter.sizeHint())
            assertEquals(5.toUsize(), bytesIter.count())
        }

        val okCStr = CStr.fromBytesWithNul("hello\u0000".encodeToByteArray().map { it.toUByte() })
        assertTrue(okCStr is Result.Ok)
        assertEquals(5.toUsize(), okCStr.value.countBytes())

        val badCStr = CStr.fromBytesWithNul("he\u0000llo\u0000".encodeToByteArray().map { it.toUByte() })
        assertEquals(Result.Err<CStr, FromBytesWithNulError>(FromBytesWithNulError.InteriorNul(2.toUsize())), badCStr)
    }

    @Test
    fun usizeIsizeFromAndTryFromCoretests() {
        // Lossless From -> Usize / Isize
        assertEquals(Usize.ZERO, Usize.from(false))
        assertEquals(Usize.ONE, Usize.from(true))
        assertEquals(255.toUsize(), Usize.from(UByte.MAX_VALUE))
        assertEquals(65535.toUsize(), Usize.from(UShort.MAX_VALUE))

        assertEquals(Isize.ZERO, Isize.from(false))
        assertEquals(Isize.ONE, Isize.from(true))
        assertEquals((-128).toIsize(), Isize.from(Byte.MIN_VALUE))
        assertEquals(255.toIsize(), Isize.from(UByte.MAX_VALUE))
        assertEquals(Short.MIN_VALUE.toIsize(), Isize.from(Short.MIN_VALUE))

        // Fallible TryFrom -> Usize / Isize
        assertEquals(IntErrorKind.NegOverflow, Usize.tryFrom((-1).toByte()).unwrapErr().kind())
        assertEquals(IntErrorKind.NegOverflow, Usize.tryFrom((-1).toShort()).unwrapErr().kind())
        assertEquals(IntErrorKind.NegOverflow, Usize.tryFrom(-1).unwrapErr().kind())
        assertEquals(IntErrorKind.NegOverflow, Usize.tryFrom(-1L).unwrapErr().kind())
        assertEquals(IntErrorKind.NegOverflow, Usize.tryFrom(I128.fromLong(-1L)).unwrapErr().kind())
        assertEquals(IntErrorKind.NegOverflow, Usize.tryFrom((-1).toIsize()).unwrapErr().kind())
        assertEquals(Isize.MAX.toUsize(), Usize.tryFrom(Isize.MAX).unwrap())
        assertEquals(42.toUsize(), Usize.tryFrom(42u).unwrap())
        assertEquals(42.toUsize(), Usize.tryFrom(42u.toUShort()).unwrap())
        assertEquals(42.toUsize(), Usize.tryFrom(42u.toUByte()).unwrap())
        assertEquals(42.toUsize(), Usize.tryFrom(Usize.tryFrom(42).unwrap()).unwrap())

        assertEquals(IntErrorKind.NegOverflow, Isize.tryFrom(I128.fromLong(Long.MIN_VALUE) - I128.ONE).unwrapErr().kind())
        assertEquals(IntErrorKind.PosOverflow, Isize.tryFrom(U128.fromULong(ULong.MAX_VALUE)).unwrapErr().kind())
        assertEquals(IntErrorKind.PosOverflow, Isize.tryFrom(Usize.MAX).unwrapErr().kind())
        assertEquals(Isize.MAX, Isize.tryFrom(Isize.MAX.toUsize()).unwrap())

        // Fallible TryFrom(Usize/Isize) -> target primitives
        assertEquals(IntErrorKind.PosOverflow, UByte.tryFrom(256.toUsize()).unwrapErr().kind())
        assertEquals(IntErrorKind.PosOverflow, UShort.tryFrom(65536.toUsize()).unwrapErr().kind())
        assertEquals(IntErrorKind.PosOverflow, Byte.tryFrom(128.toUsize()).unwrapErr().kind())
        assertEquals(IntErrorKind.PosOverflow, Short.tryFrom(32768.toUsize()).unwrapErr().kind())
        assertEquals(IntErrorKind.PosOverflow, Int.tryFrom((Int.MAX_VALUE.toLong() + 1L).toUsize()).unwrapErr().kind())

        assertEquals(IntErrorKind.NegOverflow, UByte.tryFrom((-1).toIsize()).unwrapErr().kind())
        assertEquals(IntErrorKind.PosOverflow, UByte.tryFrom(256.toIsize()).unwrapErr().kind())
        assertEquals(IntErrorKind.NegOverflow, Byte.tryFrom((-129).toIsize()).unwrapErr().kind())
        assertEquals(IntErrorKind.PosOverflow, Byte.tryFrom(128.toIsize()).unwrapErr().kind())
        assertEquals(IntErrorKind.NegOverflow, Short.tryFrom((-32769).toIsize()).unwrapErr().kind())
        assertEquals(IntErrorKind.PosOverflow, Short.tryFrom(32768.toIsize()).unwrapErr().kind())

        if (POINTER_WIDTH == 64) {
            assertEquals(Long.MAX_VALUE.toUsize(), Usize.tryFrom(Long.MAX_VALUE).unwrap())
            assertEquals(ULong.MAX_VALUE.toUsize(), Usize.tryFrom(ULong.MAX_VALUE).unwrap())
            assertEquals(IntErrorKind.PosOverflow, Usize.tryFrom(U128.fromULong(ULong.MAX_VALUE) + U128.ONE).unwrapErr().kind())
            assertEquals(IntErrorKind.PosOverflow, UInt.tryFrom((UInt.MAX_VALUE.toULong() + 1uL).toUsize()).unwrapErr().kind())
            assertEquals(IntErrorKind.PosOverflow, Long.tryFrom(Usize.MAX).unwrapErr().kind())
            assertEquals(IntErrorKind.NegOverflow, Int.tryFrom((Int.MIN_VALUE.toLong() - 1L).toIsize()).unwrapErr().kind())
            assertEquals(IntErrorKind.PosOverflow, Int.tryFrom((Int.MAX_VALUE.toLong() + 1L).toIsize()).unwrapErr().kind())
            assertEquals(Isize.MIN, Isize.tryFrom(Long.MIN_VALUE).unwrap())
            assertEquals(Isize.MAX, Isize.tryFrom(Long.MAX_VALUE).unwrap())
        } else {
            assertEquals(32, POINTER_WIDTH)
            assertEquals(IntErrorKind.PosOverflow, Usize.tryFrom(UInt.MAX_VALUE.toULong() + 1uL).unwrapErr().kind())
            assertEquals(IntErrorKind.PosOverflow, Isize.tryFrom(Int.MAX_VALUE.toLong() + 1L).unwrapErr().kind())
            assertEquals(IntErrorKind.NegOverflow, Isize.tryFrom(Int.MIN_VALUE.toLong() - 1L).unwrapErr().kind())
            assertEquals(UInt.MAX_VALUE, UInt.tryFrom(Usize.MAX).unwrap())
            assertEquals(UInt.MAX_VALUE.toLong(), Long.tryFrom(Usize.MAX).unwrap())
        }
    }

    @Test
    fun coreIterAdaptersRangeAndIndexRangeUsizeSemantics() {
        val idx = IndexRange(Usize.ZERO, 5.toUsize())
        assertEquals(5.toUsize(), idx.len())
        assertEquals(Pair(5.toUsize(), 5.toUsize()), idx.sizeHint())
        assertEquals(Usize.ZERO, idx.next())
        assertEquals(4.toUsize(), idx.nextBack())
        assertTrue(idx.advanceBy(2.toUsize()).isOk())
        assertEquals(3.toUsize(), idx.next())
        val err = idx.advanceBy(3.toUsize())
        assertTrue(err.isErr())
        assertEquals(3.toUsize(), err.unwrapErr().get())

        // Step on Usize, Isize, Long, ULong, AsciiChar
        assertEquals(Pair(10.toUsize(), 10.toUsize()), Usize.stepsBetween(5.toUsize(), 15.toUsize()))
        assertEquals(Pair(Usize.ZERO, null), Usize.stepsBetween(15.toUsize(), 5.toUsize()))
        assertNull(Usize.forwardChecked(Usize.MAX, Usize.ONE))
        assertEquals(2.toUsize(), Usize.backwardChecked(5.toUsize(), 3.toUsize()))
        assertNull(Usize.backwardChecked(Usize.ZERO, Usize.ONE))
        assertEquals(Usize.ONE, Isize.stepsBetween(Isize.MIN, Isize.MIN + Isize.ONE).first)
        assertEquals(Pair(2.toUsize(), 2.toUsize()), Isize.stepsBetween((-1).toIsize(), Isize.ONE))

        if (POINTER_WIDTH == 64) {
            assertEquals(Pair(Usize.MAX, Usize.MAX), ULong.stepsBetween(0uL, ULong.MAX_VALUE))
            assertEquals(Pair(Usize.MAX, Usize.MAX), Long.stepsBetween(Long.MIN_VALUE, Long.MAX_VALUE))
            assertEquals(0L, Long.forwardChecked(Long.MIN_VALUE, (Long.MAX_VALUE.toULong() + 1uL).toUsize()))
        } else {
            assertEquals(Pair(Usize.MAX, null), ULong.stepsBetween(0uL, ULong.MAX_VALUE))
            assertEquals(Pair(Usize.MAX, null), Long.stepsBetween(Long.MIN_VALUE, Long.MAX_VALUE))
            assertEquals(10L, Long.forwardChecked(0L, 10.toUsize()))
        }

        val asciiOverflow = stepForwardOverflowingAsciiChar(AsciiChar.Delete, 2.toUsize())
        assertTrue(asciiOverflow.second)

        // RepeatN & StepBy<Range<Usize>>
        class CloneStr(
            val s: String,
        ) : Clone<CloneStr> {
            override fun clone(): CloneStr = CloneStr(s)
        }
        val rep = repeatN(CloneStr("x"), 4.toUsize())
        assertEquals(4.toUsize(), rep.repeatNLen())
        assertEquals(Usize.ZERO, repeatN(CloneStr("x"), Usize.ZERO).repeatNLen())
        assertEquals(Pair(4.toUsize(), 4.toUsize()), rep.repeatNSizeHint())
        assertEquals("x", rep.repeatNNext()!!.s)
        assertEquals(3.toUsize(), rep.repeatNLen())

        val stepRange = specRangeSetupSetupRangeUsize(Range(start = Usize.ZERO, end = 7.toUsize()), 2.toUsize())
        val stepBy = StepBy(stepRange, Usize.ONE, true)
        assertEquals(Pair(4.toUsize(), 4.toUsize()), stepBy.specSizeHintRangeUsize())
        assertEquals(Usize.ZERO, stepBy.specNextRangeUsize())
        assertEquals(2.toUsize(), stepBy.specNextRangeUsize())
        assertEquals(4.toUsize(), stepBy.specNextRangeUsize())
        assertEquals(6.toUsize(), stepBy.specNextRangeUsize())
        assertNull(stepBy.specNextRangeUsize())

        val vecStep = StepBy.new(IndexRange(Usize.ZERO, 6.toUsize()), 2.toUsize())
        assertEquals(Pair(3.toUsize(), 3.toUsize()), vecStep.stepBySizeHint())
        assertEquals(4.toUsize(), vecStep.stepByNextBack())
        assertEquals(Usize.ZERO, vecStep.stepByNext())
    }

    @Test
    fun coreCellEscapeAsciiWtf8ArrayUsizeSemantics() {
        // Cell BorrowCounter is Isize
        val unusedFlag: BorrowCounter = UNUSED
        assertEquals(Isize.ZERO, unusedFlag)
        assertTrue(isReading(Isize.ONE))
        assertTrue(isWriting((-1).toIsize()))
        val cell = RefCell.allocNative(123, PrimitiveLayouts.I32)
        try {
            val r1 = cell.borrow()
            val r2 = cell.borrow()
            assertEquals(123, r1.deref())
            assertTrue(cell.tryBorrowMut().isErr())
            r2.drop()
            r1.drop()
            val m = cell.borrowMut()
            m.set(456)
            m.drop()
            assertEquals(
                456,
                cell.borrow().let { b ->
                    val v = b.deref()
                    b.drop()
                    v
                },
            )
        } finally {
            cell.close()
        }

        // EscapeDefault (Ascii.kt / Escape.kt)
        val esc = escapeDefault(9u.toUByte()) // '\t'
        assertEquals(2.toUsize(), esc.len())
        assertEquals(2.toUsize(), esc.count())
        assertEquals(Pair(2.toUsize(), 2.toUsize()), esc.sizeHint())
        assertEquals('\\'.code.toUByte(), esc.next())
        assertEquals('t'.code.toUByte(), esc.next())
        assertNull(esc.next())

        // Wtf8
        val wtf8 = Wtf8.fromStr("ab")
        assertEquals(2.toUsize(), wtf8.len())
        assertTrue(wtf8.isCodePointBoundary(Usize.ZERO))
        assertTrue(wtf8.isCodePointBoundary(2.toUsize()))
        assertFalse(wtf8.isCodePointBoundary(5.toUsize()))
        assertEquals('a'.code.toUByte(), wtf8.asciiByteAt(Usize.ZERO))
        assertEquals(Pair(1.toUsize(), 2.toUsize()), wtf8.codePoints().sizeHint())
        assertEquals(Pair(1.toUsize(), 4.toUsize()), wtf8.encodeWide().sizeHint())
        assertEquals(Usize.ONE, wtf8.index(RangeFrom(Usize.ONE)).len())
        assertEquals(Usize.ONE, wtf8.index(RangeTo(Usize.ONE)).len())

        // core.array.fromFn + IntoIter
        val squares = fromFn({ idx -> idx * idx }, 4.toUsize())
        assertEquals(listOf(Usize.ZERO, Usize.ONE, 4.toUsize(), 9.toUsize()), squares)
        val iter = ArrayIntoIter.new(squares, 4.toUsize())
        assertEquals(4.toUsize(), iter.len())
        assertEquals(Pair(4.toUsize(), 4.toUsize()), iter.sizeHint())
        assertTrue(iter.advanceBy(2.toUsize()).isOk())
        assertEquals(2.toUsize(), iter.len())
        assertEquals(4.toUsize(), iter.next())
        assertEquals(9.toUsize(), iter.nextBack())
        assertEquals(Usize.ZERO, iter.count())
    }

    @Test
    fun allocGlobalCStrRcAndArcUsizeSemantics() {
        // Allocator free functions using Usize
        val layout = Layout.fromSizeAlign(8.toUsize(), 8.toUsize()).unwrap()
        val raw = alloc(layout)
        val grown = realloc(raw, layout, 16.toUsize())
        val grownLayout = Layout.fromSizeAlign(16.toUsize(), 8.toUsize()).unwrap()
        dealloc(grown, grownLayout)

        // CString NulError / InteriorNul / fromRaw using Usize
        val nulErr = CString.new("foo\u0000bar").unwrapErr()
        assertEquals(3.toUsize(), nulErr.nulPosition())
        val vecErr = CString.fromVecWithNul("ab\u0000cd\u0000".encodeToByteArray().map { it.toUByte() }).unwrapErr()
        assertEquals(FromBytesWithNulErrorKind.InteriorNul(2.toUsize()), vecErr.errorKind)
        val cstr = CString.new("hello").unwrap()
        val rawCStr = cstr.intoRaw()
        val restored = CString.fromRaw(rawCStr)
        assertEquals("hello", restored.intoString().unwrap())

        // Rc & Weak dangling Usize.MAX & count Usize
        val rcWeakEmpty = RcWeak.rcWeakNew<Int>()
        assertEquals(Usize.ZERO, rcWeakEmpty.strongCount())
        assertEquals(Usize.ZERO, rcWeakEmpty.weakCount())
        assertTrue(isDangling(rcWeakEmpty.asPtr()))
        assertEquals(Usize.MAX.toLong(), rcWeakEmpty.asPtr().rawAddress)
        val rc = Rc.rcNew(42)
        val rcWeak = Rc.downgrade(rc)
        assertEquals(Usize.ONE, Rc.strongCount(rc))
        assertEquals(Usize.ONE, Rc.weakCount(rc))
        assertEquals(Usize.ONE, rcWeak.strongCount())
        assertEquals(Usize.ONE, rcWeak.weakCount())
        rcWeak.drop()
        rc.drop()

        // Arc & Weak dangling Usize.MAX & count Usize + dataOffsetAlignment
        val arcWeakEmpty = ArcWeak.arcWeakNew<Int>()
        assertEquals(Usize.ZERO, arcWeakEmpty.strongCount())
        assertEquals(Usize.ZERO, arcWeakEmpty.weakCount())
        assertTrue(isDangling(arcWeakEmpty.asPtr()))
        assertEquals(Usize.MAX.toLong(), arcWeakEmpty.asPtr().rawAddress)
        val arc = Arc.arcNew(99)
        val arcWeak = Arc.downgrade(arc)
        assertEquals(Usize.ONE, Arc.strongCount(arc))
        assertEquals(Usize.ONE, Arc.weakCount(arc))
        assertEquals(Usize.ONE, arcWeak.strongCount())
        assertEquals(Usize.ONE, arcWeak.weakCount())
        arcWeak.drop()
        arc.drop()

        assertTrue(rcDataOffsetAlignment(Alignment.of(PrimitiveLayouts.U32)) >= 16.toUsize())
        assertTrue(arcDataOffsetAlignment(Alignment.of(PrimitiveLayouts.U32)) >= 16.toUsize())
    }

    @Test
    fun allocContainersUsizeAndZstCapacitySemantics() {
        // ZST capacity() == Usize.MAX on both 64-bit targets and 32-bit wasmWasi
        val zstRawVec = RawVec.new(PrimitiveLayouts.UNIT)
        assertEquals(Usize.MAX, zstRawVec.capacity())
        zstRawVec.drop(PrimitiveLayouts.UNIT)

        val zstVec = Vec.new(PrimitiveLayouts.UNIT)
        assertEquals(Usize.MAX, zstVec.capacity())
        zstVec.push(Unit)
        assertEquals(Usize.ONE, zstVec.len())
        zstVec.drop()

        val zstDeque = VecDeque.new(PrimitiveLayouts.UNIT)
        assertEquals(Usize.MAX, zstDeque.capacity())
        zstDeque.pushBack(Unit)
        assertEquals(Usize.ONE, zstDeque.len())
        zstDeque.drop()

        // Vec Usize APIs
        val vec = Vec.withCapacity<Int>(4.toUsize(), PrimitiveLayouts.I32)
        assertTrue(vec.capacity() >= 4.toUsize())
        assertEquals(Usize.ZERO, vec.len())
        vec.push(10)
        vec.push(20)
        vec.push(30)
        vec.insert(Usize.ONE, 15)
        assertEquals(15, vec.get(Usize.ONE))
        assertEquals(15, vec.remove(Usize.ONE))
        val vecTail = vec.splitOff(2.toUsize())
        assertEquals(listOf(10, 20), vec.asSlice())
        assertEquals(listOf(30), vecTail.asSlice())
        vec.truncate(Usize.ONE)
        assertEquals(listOf(10), vec.asSlice())
        val drainedVec =
            vecTail.drain(
                object : io.github.kotlinmania.rustlang.core.ops.range.RangeBounds<Usize> {
                    override fun startBound(): io.github.kotlinmania.rustlang.core.ops.range.Bound<Usize> =
                        io.github.kotlinmania.rustlang.core.ops.range.Bound
                            .Included(Usize.ZERO)

                    override fun endBound(): io.github.kotlinmania.rustlang.core.ops.range.Bound<Usize> =
                        io.github.kotlinmania.rustlang.core.ops.range.Bound
                            .Excluded(Usize.ONE)
                },
            )
        assertEquals(listOf(30), drainedVec.asSlice())
        assertTrue(vecTail.isEmpty())
        drainedVec.drop()
        vecTail.drop()
        vec.drop()

        // RustAllocString Usize APIs
        val str = RustAllocString.withCapacity(16.toUsize())
        assertTrue(str.capacity() >= 16.toUsize())
        str.pushStr("ab😀cd")
        assertEquals(8.toUsize(), str.len())
        assertTrue(str.isCharBoundary(2.toUsize()))
        assertFalse(str.isCharBoundary(3.toUsize()))
        assertEquals(RustChar(0x1F600u), str.removeChar(2.toUsize()))
        str.insert(2.toUsize(), RustChar('-'.code.toUInt()))
        assertEquals("ab-cd", str.asStr())
        val strSplit = str.splitOff(2.toUsize())
        assertEquals("ab", str.asStr())
        assertEquals("-cd", strSplit.asStr())
        strSplit.truncate(Usize.ONE)
        assertEquals("-", strSplit.asStr())
        strSplit.drop()
        str.drop()

        // Box slice Usize APIs
        val zeroSlice = Box.newZeroedSlice(4.toUsize(), PrimitiveLayouts.I32).assumeInit()
        assertEquals(listOf(0, 0, 0, 0), zeroSlice.deref())
        zeroSlice.drop()
        val uninitSlice = Box.newUninitSlice(2.toUsize(), PrimitiveLayouts.I32)
        uninitSlice.deref()[0].write(7)
        uninitSlice.deref()[1].write(9)
        val initSlice = uninitSlice.assumeInit()
        assertEquals(listOf(7, 9), initSlice.deref())
        initSlice.drop()

        // VecDeque Usize APIs
        val dq = VecDeque.withCapacity(8.toUsize(), PrimitiveLayouts.I32)
        assertTrue(dq.capacity() >= 8.toUsize())
        dq.pushBack(20)
        dq.pushBack(30)
        dq.pushBack(40)
        dq.pushFront(10)
        assertEquals(4.toUsize(), dq.len())
        assertEquals(10, dq.get(Usize.ZERO))
        dq.rotateLeft(Usize.ONE)
        assertEquals(listOf(20, 30, 40, 10), dq.makeContiguous().toList())
        dq.rotateRight(Usize.ONE)
        assertEquals(listOf(10, 20, 30, 40), dq.makeContiguous().toList())
        assertEquals(
            io.github.kotlinmania.rustlang.core.result.Result
                .Ok<Usize, Usize>(2.toUsize()),
            dq.binarySearch(30),
        )
        assertEquals(2.toUsize(), dq.partitionPoint { it < 30 })
        val dqRight = dq.splitOff(2.toUsize())
        assertEquals(listOf(10, 20), dq.asSlices().first)
        assertEquals(listOf(30, 40), dqRight.asSlices().first)
        val dqDrain =
            dqRight.drain(
                object : io.github.kotlinmania.rustlang.core.ops.range.RangeBounds<Usize> {
                    override fun startBound(): io.github.kotlinmania.rustlang.core.ops.range.Bound<Usize> =
                        io.github.kotlinmania.rustlang.core.ops.range.Bound
                            .Included(Usize.ZERO)

                    override fun endBound(): io.github.kotlinmania.rustlang.core.ops.range.Bound<Usize> =
                        io.github.kotlinmania.rustlang.core.ops.range.Bound
                            .Excluded(Usize.ONE)
                },
            )
        assertEquals(30, dqDrain.next())
        dqDrain.drop()
        assertEquals(listOf(40), dqRight.asSlices().first)
        dqRight.drop()
        dq.drop()
    }

    @Test
    fun milestone2e3CoreIoStdAndAllocatorMigrationSemantics() {
        // 1. Hasher & SipHasher: Usize / Isize / Int width separation and Hasher layout
        val recorded = mutableListOf<UByte>()
        val recorder =
            object : Hasher {
                override fun finish(): ULong = recorded.size.toULong()

                override fun write(bytes: List<UByte>) {
                    recorded.addAll(bytes)
                }
            }
        val expectedWidth = PrimitiveLayouts.USIZE.sizeBytes.toInt()
        recorder.writeUsize(0x1234.toUsize())
        assertEquals(expectedWidth, recorded.size)
        recorded.clear()

        recorder.writeIsize((-7).toIsize())
        assertEquals(expectedWidth, recorded.size)
        recorded.clear()

        recorder.writeLengthPrefix(9.toUsize())
        assertEquals(expectedWidth, recorded.size)
        recorded.clear()

        42.hash(recorder)
        assertEquals(4, recorded.size)
        recorded.clear()

        42.toUsize().hash(recorder)
        assertEquals(expectedWidth, recorded.size)
        recorded.clear()

        (-42).toIsize().hash(recorder)
        assertEquals(expectedWidth, recorded.size)

        val sip1 = SipHasher.newWithKeys(1uL, 2uL)
        sip1.write(0xABCD.toUsize().toLeBytes().toList())
        val sip2 = SipHasher.newWithKeys(1uL, 2uL)
        sip2.write(0xABCD.toUsize().toLeBytes().toList())
        assertEquals(sip1.finish(), sip2.finish())
        assertEquals(
            64L + PrimitiveLayouts.USIZE.sizeBytes,
            io.github.kotlinmania.rustlang.core.hash.sip.Hasher
                .typeLayout<Sip24Rounds>()
                .sizeBytes,
        )

        // 2. BorrowedBuf / BorrowedCursor & BorrowedBufDebug layout
        val spareVec = Vec.withCapacity<UByte>(6.toUsize(), PrimitiveLayouts.U8)
        val bbuf = BorrowedBuf.from(spareVec.spareCapacityMut())
        assertEquals(6.toUsize(), bbuf.capacity())
        assertEquals(Usize.ZERO, bbuf.len())
        val bcursor = bbuf.unfilled()
        assertEquals(6.toUsize(), bcursor.capacity())
        bcursor.append(listOf(10u.toUByte(), 20u.toUByte(), 30u.toUByte()))
        assertEquals(3.toUsize(), bcursor.written())
        assertEquals(3.toUsize(), bbuf.len())
        spareVec.drop()
        assertEquals(3L * PrimitiveLayouts.USIZE.sizeBytes, BorrowedBufDebug.typeLayout().sizeBytes)

        // 3. IoSlice / IoSliceMut / Iovec pointer + Usize layouts & advancing
        val twoUsizeBytes = 2L * PrimitiveLayouts.USIZE.sizeBytes
        assertEquals(twoUsizeBytes, Iovec.typeLayout().sizeBytes)
        assertEquals(twoUsizeBytes, IovecIoSlice.typeLayout().sizeBytes)
        assertEquals(twoUsizeBytes, IovecIoSliceMut.typeLayout().sizeBytes)
        val singleSlice = IoSlice.new(listOf(1u.toUByte(), 2u.toUByte(), 3u.toUByte()))
        singleSlice.advance(Usize.ONE)
        assertEquals(listOf(2u.toUByte(), 3u.toUByte()), singleSlice.deref())
        val slices =
            mutableListOf(
                IoSlice.new(listOf(1u.toUByte(), 2u.toUByte())),
                IoSlice.new(listOf(3u.toUByte(), 4u.toUByte(), 5u.toUByte())),
            )
        IoSlice.advanceSlices(slices, 3.toUsize())
        assertEquals(1, slices.size)
        assertEquals(listOf(4u.toUByte(), 5u.toUByte()), slices[0].deref())
        val mutSlice = IoSliceMut.new(mutableListOf(7u.toUByte(), 8u.toUByte(), 9u.toUByte()))
        mutSlice.advance(2.toUsize())
        assertEquals(listOf(9u.toUByte()), mutSlice.deref())

        // 4. Cursor, BufReader, BufWriter, LineWriter, BufferPriority, FromEndianBytes Usize/Isize
        class MemReader(
            private val bytes: List<UByte>,
        ) : Read<MemReader> {
            private var readPos: Int = 0

            override fun read(buf: MutableList<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
                val avail = bytes.size - readPos
                val n = minOf(avail, buf.size)
                for (i in 0 until n) {
                    buf[i] = bytes[readPos + i]
                }
                readPos += n
                return Result.Ok(n.toUsize())
            }
        }

        class MemWriter : Write<MemWriter> {
            val bytes: MutableList<UByte> = mutableListOf()

            override fun write(buf: List<UByte>): io.github.kotlinmania.rustlang.core.io.error.Result<Usize> {
                bytes.addAll(buf)
                return Result.Ok(buf.size.toUsize())
            }

            override fun flush(): io.github.kotlinmania.rustlang.core.io.error.Result<Unit> = Result.Ok(Unit)
        }

        val cursor = Cursor.new(listOf(11u.toUByte(), 22u.toUByte(), 33u.toUByte(), 44u.toUByte()))
        val tmpRead = MutableList(2) { 0u.toUByte() }
        assertEquals(2.toUsize(), cursor.cursorRead(tmpRead).unwrap())
        assertEquals(listOf(11u.toUByte(), 22u.toUByte()), tmpRead)
        cursor.cursorConsume(Usize.ONE)
        assertEquals(3uL, cursor.position())

        val readerTarget = MemReader(listOf(1u.toUByte(), 2u.toUByte(), 3u.toUByte(), 4u.toUByte(), 5u.toUByte()))
        val bufReader = BufReader.withCapacity(4.toUsize(), readerTarget)
        assertEquals(4.toUsize(), bufReader.capacity())
        val brOut = MutableList(3) { 0u.toUByte() }
        assertEquals(3.toUsize(), bufReader.bufReaderRead(brOut).unwrap())
        bufReader.bufReaderConsume(Usize.ZERO)
        assertEquals(listOf(1u.toUByte(), 2u.toUByte(), 3u.toUByte()), brOut)

        val sink = MemWriter()
        val bufWriter = BufWriter.withCapacity(8.toUsize(), sink)
        assertEquals(8.toUsize(), bufWriter.capacity())
        assertEquals(3.toUsize(), bufWriter.write(listOf(9u.toUByte(), 8u.toUByte(), 7u.toUByte())).unwrap())
        bufWriter.flush().unwrap()
        assertEquals(listOf(9u.toUByte(), 8u.toUByte(), 7u.toUByte()), sink.bytes)

        val lineSink = MemWriter()
        val lineWriter = LineWriter.withCapacity(16.toUsize(), lineSink)
        assertEquals(3.toUsize(), lineWriter.write(listOf(65u.toUByte(), 66u.toUByte(), 10u.toUByte())).unwrap())
        assertEquals(listOf(65u.toUByte(), 66u.toUByte(), 10u.toUByte()), lineSink.bytes)

        assertEquals(Usize.MIN, UNBUFFERED)
        assertEquals(Usize.MAX, IN_MEMORY)
        val priorityVec = Vec.withCapacity<UByte>(16.toUsize(), PrimitiveLayouts.U8)
        priorityVec.push(1u.toUByte())
        assertEquals(15.toUsize(), priorityVec.bufferPriority())
        priorityVec.drop()

        val uSample = if (POINTER_WIDTH == 64) 0x0102_0304_0506_0708uL.toUsize() else 0x0102_0304u.toUsize()
        val iSample = (-123456).toIsize()
        assertEquals(uSample, fromEndianBytesReadLeFromUsize(MemReader(uSample.toLeBytes().toList())).unwrap())
        assertEquals(uSample, fromEndianBytesReadBeFromUsize(MemReader(uSample.toBeBytes().toList())).unwrap())
        assertEquals(iSample, fromEndianBytesReadLeFromIsize(MemReader(iSample.toLeBytes().toList())).unwrap())
        assertEquals(iSample, fromEndianBytesReadBeFromIsize(MemReader(iSample.toBeBytes().toList())).unwrap())

        // 5. std OsString, Barrier, Builder
        val osStr = OsString.withCapacity(12.toUsize())
        assertEquals(Usize.ZERO, osStr.len())
        assertEquals(7.toUsize(), OsString.from("rust-km").len())
        assertTrue(Barrier.new(Usize.ONE).wait().isLeader())
        val builder = Builder.new().stackSize(64.toUsize())
        assertNotNull(builder)
    }

    @Test
    fun milestone3AuditPolishSemantics() {
        assertEquals(4.toUsize(), minAlignOf(PrimitiveLayouts.I32))
        assertEquals(4.toUsize(), minAlignOfVal(123, PrimitiveLayouts.I32))
        assertEquals(Usize.ONE, variantCount<Int>())

        val arr = arrayOf("a", "b", "c")
        assertEquals(3.toUsize(), arr.len())
        assertEquals("b", arr[Usize.ONE])
        arr[2.toUsize()] = "z"
        assertEquals("z", arr.getOrNull(2.toUsize()))
        assertNull(arr.getOrNull(5.toUsize()))

        val ptr = ConstPtr(0x1234L)
        class SipBackedHasher : Hasher {
            private val sip = SipHasher.new()

            override fun finish(): ULong = sip.finish()

            override fun write(bytes: List<UByte>) {
                sip.write(bytes)
            }
        }
        val hasherPtrFn = SipBackedHasher()
        val hasherMember = SipBackedHasher()
        ptrHash(ptr, hasherPtrFn)
        ptr.hash(hasherMember)
        assertEquals(hasherPtrFn.finish(), hasherMember.finish())

        val nzArr = NonZero.fromArray<NonZeroUsizeInner, Usize>(listOf(1.toUsize(), 2.toUsize()), 2.toUsize())
        assertNotNull(nzArr)
        assertEquals(listOf(1.toUsize(), 2.toUsize()), nzArr.map { it.get() })
        assertTrue(tryFromNonZeroTArrayn<NonZeroUsizeInner, Usize>(listOf(1.toUsize(), Usize.ZERO), 2.toUsize()).isErr())

        val someOpts = listOf(Option.Some(1), Option.Some(2)).transpose(2.toUsize())
        assertTrue(someOpts is Option.Some && someOpts.value == listOf(1, 2))
        val noneOpts = listOf(Option.Some(1), Option.None<Int>()).transpose(2.toUsize())
        assertTrue(noneOpts is Option.None)

        val sb = StringBuilder()
        assertNull(sb.width())
        assertNull(sb.precision())

        val v4 = fromStrIpv4Addr("127.0.0.1").unwrap()
        assertContentEquals(ubyteArrayOf(127u, 0u, 0u, 1u), v4.octets())
        val v6 = fromStrIpv6Addr("2001:db8::1").unwrap()
        assertEquals(0x2001.toUShort(), v6.segments()[0])
        assertEquals(0x0db8.toUShort(), v6.segments()[1])
        assertEquals(1.toUShort(), v6.segments()[7])
    }

    @Test
    fun zeroCopyMaybeUninitRChunksAndIntParity() {
        // 1. Zero-copy Vec.asMutSlice() -> sliceAsMaybeUninitMut -> chunksMut -> asMutPtr -> assumeInitMut / Vec.asSlice
        val bufVec = Vec.withCapacity<UByte>(6.toUsize(), PrimitiveLayouts.U8)
        repeat(6) { bufVec.push(0u.toUByte()) }
        assertEquals(0u.toUByte(), bufVec.derefMut()[0])
        val mutSlice = bufVec.asMutSlice()
        val uninitMut = sliceAsMaybeUninitMut(mutSlice, PrimitiveLayouts.U8)
        var fill = 0x10u
        for (chunk in uninitMut.chunksMut(2.toUsize())) {
            val chunkPtr = chunk.asMutPtr()
            kmStoreU8(chunkPtr.rawAddress, fill.toUByte())
            kmStoreU8(chunkPtr.rawAddress + 1L, (fill + 1u).toUByte())
            fill += 2u
        }
        val assumedMut = uninitMut.assumeInitMut()
        val expectedBytes = listOf(0x10u, 0x11u, 0x12u, 0x13u, 0x14u, 0x15u).map { it.toUByte() }
        assertEquals(expectedBytes, assumedMut)
        assertEquals(expectedBytes, bufVec.asSlice())

        val uninitRef = sliceAsMaybeUninit(bufVec.asSlice(), PrimitiveLayouts.U8)
        assertEquals(expectedBytes, uninitRef.assumeInitRef())

        // intoBoxedSlice() snapshots elements before dropping Vec backing buffer
        val boxed = bufVec.intoBoxedSlice()
        assertEquals(expectedBytes, boxed)

        // 2. constPtrFromRustCast / mutPtrFromRustCast for List<Wrapping<UInt>> and List<MaybeUninit<UByte>>
        val wrapList = listOf(Wrapping(0x11223344u), Wrapping(0x55667788u))
        val wrapMutPtr = mutPtrFromRustCast(wrapList)
        val wrapConstPtr = constPtrFromRustCast(wrapList)
        assertTrue(wrapMutPtr.rawAddress != 0L)
        assertTrue(wrapConstPtr.rawAddress != 0L)
        assertEquals(0x11223344u, PrimitiveLayouts.U32.readNative(wrapMutPtr.rawAddress))
        assertEquals(0x55667788u, PrimitiveLayouts.U32.readNative(wrapConstPtr.rawAddress + 4L))

        val uninitBytes =
            listOf(
                MaybeUninit.new(0xA1u.toUByte(), PrimitiveLayouts.U8),
                MaybeUninit.new(0xB2u.toUByte(), PrimitiveLayouts.U8),
            )
        val uninitMutPtr = mutPtrFromRustCast(uninitBytes)
        val uninitConstPtr = constPtrFromRustCast(uninitBytes)
        assertTrue(uninitMutPtr.rawAddress != 0L)
        assertTrue(uninitConstPtr.rawAddress != 0L)
        assertEquals(0xA1u.toUByte(), PrimitiveLayouts.U8.readNative(uninitMutPtr.rawAddress))
        assertEquals(0xB2u.toUByte(), PrimitiveLayouts.U8.readNative(uninitConstPtr.rawAddress + 1L))

        // 3. rchunks / rchunksMut / rchunksExact / rchunksExactMut
        val rc = listOf(1, 2, 3, 4, 5).rchunks(2.toUsize())
        assertEquals(listOf(4, 5), rc.next())
        assertEquals(listOf(1), rc.nextBack())
        assertEquals(listOf(2, 3), rc.next())
        assertNull(rc.next())

        val rcMutBacking = mutableListOf(1, 2, 3, 4, 5)
        val rcm = rcMutBacking.rchunksMut(2.toUsize())
        rcm.next()!![0] = 40
        rcm.nextBack()!![0] = 10
        assertEquals(listOf(10, 2, 3, 40, 5), rcMutBacking)

        val rce = listOf(1, 2, 3, 4, 5).rchunksExact(2.toUsize())
        assertEquals(listOf(1), rce.remainder())
        assertEquals(listOf(4, 5), rce.next())
        assertEquals(listOf(2, 3), rce.nextBack())
        assertNull(rce.next())

        val rceMutBacking = mutableListOf(1, 2, 3, 4, 5)
        val rcem = rceMutBacking.rchunksExactMut(2.toUsize())
        assertEquals(listOf(1), rcem.remainder())
        rcem.intoRemainder()[0] = 99
        rcem.next()!![1] = 55
        assertEquals(listOf(99, 2, 3, 4, 55), rceMutBacking)

        // 4. IntParityNumFunctions: Long.absDiff & unsigned/signed parity helpers
        assertEquals(ULong.MAX_VALUE, Long.MAX_VALUE.absDiff(Long.MIN_VALUE))

        assertEquals(4u.toUByte(), 250u.toUByte().wrappingAddSigned(10.toByte()))
        assertEquals(Pair(4u.toUByte(), true), 250u.toUByte().overflowingAddSigned(10.toByte()))
        assertEquals(UByte.MAX_VALUE, 250u.toUByte().saturatingAddSigned(10.toByte()))
        assertEquals(253u.toUByte(), 2u.toUByte().wrappingSubSigned(5.toByte()))
        assertEquals(Pair(253u.toUByte(), true), 2u.toUByte().overflowingSubSigned(5.toByte()))
        assertEquals(UByte.MIN_VALUE, 2u.toUByte().saturatingSubSigned(5.toByte()))
        assertEquals(Pair(45u.toUByte(), true), 200u.toUByte().carryingAdd(100u.toUByte(), true))
        assertEquals(Pair(254u.toUByte(), true), 1u.toUByte().borrowingSub(2u.toUByte(), true))
        assertEquals(Pair(64u.toUByte(), 156u.toUByte()), 200u.toUByte().wideningMul(200u.toUByte()))
        assertNull(0u.toUByte().checkedIlog2())
        assertEquals(3u, 8u.toUByte().checkedIlog2())
        assertEquals(2u, 100u.toUByte().checkedIlog10())
        assertEquals(3u, 27u.toUByte().checkedIlog(3u.toUByte()))
        assertEquals(3u, 27u.toUByte().ilog(3u.toUByte()))
        assertEquals(2u.toUByte(), 7u.toUByte().divEuclid(3u.toUByte()))
        assertEquals(1u.toUByte(), 7u.toUByte().remEuclid(3u.toUByte()))
        assertNull(7u.toUByte().checkedDivEuclid(0u.toUByte()))
        assertNull(7u.toUByte().checkedRemEuclid(0u.toUByte()))
        assertEquals(2u.toUByte(), 7u.toUByte().wrappingDivEuclid(3u.toUByte()))
        assertEquals(1u.toUByte(), 7u.toUByte().wrappingRemEuclid(3u.toUByte()))
        assertEquals(Pair(2u.toUByte(), false), 7u.toUByte().overflowingDivEuclid(3u.toUByte()))
        assertEquals(Pair(1u.toUByte(), false), 7u.toUByte().overflowingRemEuclid(3u.toUByte()))
        assertEquals(12u.toUByte(), 10u.toUByte().checkedNextMultipleOf(4u.toUByte()))
        assertEquals(12u.toUByte(), 10u.toUByte().nextMultipleOf(4u.toUByte()))

        assertEquals(Pair(5u.toUShort(), true), 65530u.toUShort().overflowingAddSigned(11.toShort()))
        assertEquals(UShort.MIN_VALUE, 3u.toUShort().saturatingSubSigned(10.toShort()))
        assertEquals(3u, 1000u.toUShort().checkedIlog10())
        assertEquals(12u.toUShort(), 10u.toUShort().nextMultipleOf(4u.toUShort()))

        assertEquals(Pair(1u, true), UInt.MAX_VALUE.overflowingAddSigned(2))
        assertEquals(UInt.MAX_VALUE, UInt.MAX_VALUE.saturatingAddSigned(2))
        assertEquals(0u, 3u.saturatingSubSigned(5))
        assertEquals(Pair(0u, true), UInt.MAX_VALUE.carryingAdd(0u, true))
        assertEquals(Pair(UInt.MAX_VALUE, true), 0u.borrowingSub(0u, true))
        assertEquals(Pair(1u, UInt.MAX_VALUE - 1u), UInt.MAX_VALUE.wideningMul(UInt.MAX_VALUE))
        assertEquals(5u, 32u.checkedIlog2())
        assertEquals(3u, 27u.ilog(3u))
        assertEquals(12u, 10u.nextMultipleOf(4u))
        assertNull(10u.checkedNextMultipleOf(0u))

        assertEquals(0uL, 5uL.saturatingSubSigned(10L))
        assertEquals(20uL, 15uL.saturatingAddSigned(5L))
        assertEquals(Pair(0uL, true), ULong.MAX_VALUE.carryingAdd(0uL, true))
        assertEquals(Pair(1uL, ULong.MAX_VALUE - 1uL), ULong.MAX_VALUE.wideningMul(ULong.MAX_VALUE))
        assertEquals(12uL, 10uL.nextMultipleOf(4uL))

        assertEquals(Byte.MAX_VALUE, 120.toByte().saturatingAddUnsigned(20u.toUByte()))
        assertEquals(Byte.MIN_VALUE, (-120).toByte().saturatingSubUnsigned(20u.toUByte()))
        assertEquals(Pair(Byte.MIN_VALUE, true), 127.toByte().carryingAdd(0.toByte(), true))
        assertEquals(Pair(Byte.MAX_VALUE, true), Byte.MIN_VALUE.borrowingSub(0.toByte(), true))
        assertNull((-1).toByte().checkedIlog2())
        assertEquals(1u, 10.toByte().checkedIlog10())
        assertEquals(3u, 27.toByte().ilog(3.toByte()))
        assertEquals((-2).toByte(), (-7).toByte().divEuclid(4.toByte()))
        assertEquals(1.toByte(), (-7).toByte().remEuclid(4.toByte()))
        assertEquals(Pair(Byte.MIN_VALUE, true), Byte.MIN_VALUE.overflowingDivEuclid((-1).toByte()))

        assertEquals(Short.MAX_VALUE, 32760.toShort().saturatingAddUnsigned(20u.toUShort()))
        assertEquals(Short.MIN_VALUE, (-32760).toShort().saturatingSubUnsigned(20u.toUShort()))
        assertEquals(2u, 100.toShort().checkedIlog10())
        assertEquals((-2).toShort(), (-7).toShort().divEuclid(4.toShort()))

        assertEquals(Int.MAX_VALUE, (Int.MAX_VALUE - 5).saturatingAddUnsigned(10u))
        assertEquals(Int.MIN_VALUE, (Int.MIN_VALUE + 5).saturatingSubUnsigned(10u))
        assertEquals(Pair(121, false), 100.carryingAdd(20, true))
        assertEquals(Pair(6, false), 10.borrowingSub(3, true))
        assertEquals(4u, 16.checkedIlog2())
        assertEquals(2u, 100.checkedIlog10())
        assertEquals(3u, 27.checkedIlog(3))
        assertEquals(3u, 27.ilog(3))
        assertEquals(-2, (-7).divEuclid(4))
        assertEquals(1, (-7).remEuclid(4))
        assertNull((-7).checkedDivEuclid(0))
        assertNull((-7).checkedRemEuclid(0))
        assertEquals(Int.MIN_VALUE, Int.MIN_VALUE.wrappingDivEuclid(-1))
        assertEquals(0, Int.MIN_VALUE.wrappingRemEuclid(-1))
        assertEquals(Pair(Int.MIN_VALUE, true), Int.MIN_VALUE.overflowingDivEuclid(-1))
        assertEquals(Pair(0, true), Int.MIN_VALUE.overflowingRemEuclid(-1))

        assertEquals(Long.MAX_VALUE, (Long.MAX_VALUE - 5L).saturatingAddUnsigned(10uL))
        assertEquals(Long.MIN_VALUE, (Long.MIN_VALUE + 5L).saturatingSubUnsigned(10uL))
        assertEquals(3u, 1000L.checkedIlog10())
        assertEquals(Pair(Long.MIN_VALUE, true), Long.MIN_VALUE.overflowingDivEuclid(-1L))
        assertEquals(0L, Long.MIN_VALUE.wrappingRemEuclid(-1L))
    }

    @Test
    fun sliceIterAndIterMutWithRevCopied() {
        // 1. core::slice::Iter on List<ULong>
        val limbs = listOf(10uL, 20uL, 30uL, 40uL, 50uL)
        val it = limbs.iter()
        assertEquals(5.toUsize(), it.len())
        assertFalse(it.isEmpty())
        assertEquals(Pair(5.toUsize(), 5.toUsize()), it.sizeHint())
        assertEquals(limbs, it.asSlice())

        val cloned = it.clone()
        assertEquals(10uL, it.next())
        assertEquals(50uL, it.nextBack())
        assertEquals(listOf(20uL, 30uL, 40uL), it.asSlice())
        assertEquals(5.toUsize(), cloned.len())
        assertEquals(listOf(10uL, 20uL, 30uL, 40uL, 50uL), cloned.asSlice())

        assertTrue(it.advanceBy(Usize.ONE) is Result.Ok<*, *>)
        assertEquals(40uL, it.nextBack())
        assertEquals(30uL, it.nth(Usize.ZERO))
        assertTrue(it.isEmpty())
        assertNull(it.next())

        val backIt = limbs.iter()
        assertTrue(backIt.advanceBackBy(Usize.ONE) is Result.Ok<*, *>)
        assertEquals(30uL, backIt.nthBack(Usize.ONE))
        assertEquals(10uL, backIt.fold(0uL) { acc, x -> acc + x } - 20uL)
        assertEquals(listOf(50uL, 40uL, 30uL, 20uL, 10uL), buildList { limbs.iter().rfold(Unit) { _, x -> add(x) } })

        // 2. limbs.iter().rev().copied()
        val revCopiedIt = limbs.iter().rev().revCopied()
        assertEquals(5.toUsize(), revCopiedIt.revCopiedLen())
        assertEquals(Pair(5.toUsize(), 5.toUsize()), revCopiedIt.copiedSizeHint())
        assertEquals(50uL, revCopiedIt.copiedNext())
        assertEquals(10uL, revCopiedIt.copiedNextBack())
        assertEquals(90uL, revCopiedIt.copiedFold(0uL) { acc, x -> acc + x })

        // 3. core::slice::IterMut, zero-copy Vec / SliceRef / SliceMut
        val mutBytes = mutableListOf(1u.toUByte(), 2u.toUByte(), 3u.toUByte(), 4u.toUByte())
        val mutIt = mutBytes.iterMut()
        assertEquals(listOf(1u.toUByte(), 2u.toUByte(), 3u.toUByte(), 4u.toUByte()), mutIt.asSlice())
        assertEquals(1u.toUByte(), mutIt.next())
        mutIt.intoSlice()[1] = 33u.toUByte()
        assertEquals(listOf(1u.toUByte(), 2u.toUByte(), 33u.toUByte(), 4u.toUByte()), mutBytes)

        val vec = Vec.withCapacity<ULong>(3.toUsize(), PrimitiveLayouts.U64)
        vec.push(100uL)
        vec.push(200uL)
        vec.push(300uL)
        val vecRevSum =
            vec
                .iter()
                .rev()
                .revCopied()
                .copiedFold(0uL) { acc, x -> acc + x }
        assertEquals(600uL, vecRevSum)
        vec.iterMut().intoSlice()[1] = 222uL
        assertEquals(listOf(100uL, 222uL, 300uL), vec.asSlice())
        assertEquals(100uL, vec.asSliceRef().iter().next())
        vec.asSliceMut().iterMut().intoSlice()[2] = 333uL
        assertEquals(listOf(100uL, 222uL, 333uL), vec.asSlice())
        vec.drop()

        // 4. Primitive arrays (ULongArray / UByteArray) iter() & iterMut()
        val u64Arr = ulongArrayOf(7uL, 8uL, 9uL)
        assertEquals(
            9uL,
            u64Arr
                .iter()
                .rev()
                .revCopied()
                .copiedNext(),
        )
        val u64Mut = u64Arr.iterMut()
        assertEquals(7uL, u64Mut.next())
        u64Mut.intoSlice()[0] = 88uL
        assertEquals(88uL, u64Arr[1])

        val u8Arr = ubyteArrayOf(1u, 2u, 3u)
        u8Arr.iterMut().intoSlice()[2] = 99u
        assertEquals(99u.toUByte(), u8Arr[2])
    }

    @Test
    fun exactSizeIteratorFlatMapPeekableAndRChunks() {
        // 1. Custom ExactSizeIterator using full Usize range without eager draining
        class DownwardCounter(
            var remaining: Usize,
        ) : RustIterator<DownwardCounter, Usize>,
            ExactSizeIterator<DownwardCounter, Usize> {
            override fun next(): Usize? {
                if (remaining == Usize.ZERO) return null
                val out = remaining
                remaining -= Usize.ONE
                return out
            }

            override fun sizeHint(): Pair<Usize, Usize?> = Pair(remaining, remaining)
        }

        val maxChunks = Usize.MAX / 8.toUsize()
        val largeCounter = DownwardCounter(maxChunks)
        assertEquals(maxChunks, largeCounter.len())
        assertEquals(maxChunks.checkedMul(8.toUsize()), maxChunks * 8.toUsize())
        assertNull((maxChunks + Usize.ONE).checkedMul(8.toUsize()))

        // flatMap must be lazy (not advance outer iterator upon construction)
        val lazyFlat = largeCounter.flatMap { n -> listOf(n, n) }
        assertEquals(maxChunks, largeCounter.remaining)
        assertEquals(maxChunks, lazyFlat.next())
        assertEquals(maxChunks - Usize.ONE, largeCounter.remaining)

        // 2. FlatMap.clone() independence (including mid-chunk)
        val fm = listOf(1, 2, 3).iter().flatMap { x -> listOf(x * 10, x * 10 + 1) }
        assertEquals(10, fm.next())
        val fmClone = fm.clone()
        assertEquals(11, fmClone.next())
        assertEquals(20, fmClone.next())
        assertEquals(11, fm.next())
        assertEquals(listOf(20, 21, 30, 31), buildList { for (item in fm) add(item) })

        // 3. Peekable.clone(), nextIfEq(), and ExactSizeIterator.len()
        val pk = listOf(0u.toUByte(), 0u.toUByte(), 7u.toUByte(), 9u.toUByte()).iter().peekable()
        assertEquals(4.toUsize(), pk.peekableLen())
        assertFalse(pk.peekableIsEmpty())
        assertEquals(0u.toUByte(), pk.nextIfEq(0u.toUByte()))
        val pkClone = pk.clone()
        assertEquals(0u.toUByte(), pkClone.next())
        assertEquals(7u.toUByte(), pkClone.next())
        assertEquals(0u.toUByte(), pk.nextIfEq(0u.toUByte()))
        assertNull(pk.nextIfEq(0u.toUByte()))
        assertEquals(2.toUsize(), pk.peekableLen())
        assertEquals(7u.toUByte(), pk.next())

        // 4. Once.clone() independence
        val single = once(42)
        val singleClone = single.clone()
        assertEquals(42, singleClone.next())
        assertNull(singleClone.next())
        assertEquals(42, single.next())

        // 5. RChunks implements ExactSizeIterator + DoubleEndedIterator + Clone and UByteArray.rchunks works
        val bytes = ubyteArrayOf(1u, 2u, 3u, 4u, 5u)
        val rc = bytes.rchunks(2.toUsize())
        val exactIf: ExactSizeIterator<*, List<UByte>> = rc
        val doubleIf: DoubleEndedIterator<*, List<UByte>> = rc
        assertEquals(3.toUsize(), exactIf.len())
        val rcClone = rc.clone()
        assertEquals(listOf(4u.toUByte(), 5u.toUByte()), rc.next())
        assertEquals(listOf(1u.toUByte()), doubleIf.nextBack())
        assertEquals(1.toUsize(), rc.len())
        assertEquals(3.toUsize(), rcClone.len())
        assertEquals(listOf(4u.toUByte(), 5u.toUByte()), rcClone.next())

        val rce = bytes.rchunksExact(2.toUsize())
        assertEquals(2.toUsize(), rce.len())
        val rceClone = rce.clone()
        assertEquals(listOf(4u.toUByte(), 5u.toUByte()), rce.next())
        assertEquals(2.toUsize(), rceClone.len())
    }
}
