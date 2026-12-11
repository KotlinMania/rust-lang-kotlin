// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core.mem

import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU16
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmLoadU8
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU16
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU32
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU64
import io.github.kotlinmania.rustlang.core.intrinsics.kmStoreU8

public enum class ReprKind {
    C,
    RUST,
    TRANSPARENT,
}

public data class FieldSpec(
    public val name: String,
    public val sizeBytes: Long,
    public val alignBytes: Long,
) {
    init {
        require(sizeBytes >= 0L) { "Field '$name' sizeBytes must be >= 0, got $sizeBytes" }
        require(alignBytes >= 1L && (alignBytes and (alignBytes - 1L)) == 0L) {
            "Field '$name' alignBytes must be a power of two >= 1, got $alignBytes"
        }
    }
}

public data class FieldLayout(
    public val name: String,
    public val offsetBytes: Long,
    public val sizeBytes: Long,
    public val alignBytes: Long,
)

public data class BitfieldLayout(
    public val name: String,
    public val byteOffset: Long,
    public val storageSizeBytes: Long,
    public val bitOffset: Int,
    public val bitWidth: Int,
    public val signed: Boolean = false,
) {
    init {
        require(byteOffset >= 0L) { "Bitfield '$name' byteOffset must be >= 0, got $byteOffset" }
        require(storageSizeBytes in 1L..8L) {
            "Bitfield '$name' storageSizeBytes must be in 1..8, got $storageSizeBytes"
        }
        require(bitOffset >= 0) { "Bitfield '$name' bitOffset must be >= 0, got $bitOffset" }
        require(bitWidth in 1..64) { "Bitfield '$name' bitWidth must be in 1..64, got $bitWidth" }
        require(bitOffset + bitWidth <= (storageSizeBytes * 8L).toInt()) {
            "Bitfield '$name' [$bitOffset, ${bitOffset + bitWidth}) exceeds ${storageSizeBytes * 8L}-bit storage"
        }
    }

    private val valueMask: ULong =
        if (bitWidth == 64) {
            ULong.MAX_VALUE
        } else {
            (1uL shl bitWidth) - 1uL
        }

    private fun readStorageLe(baseAddr: Long): ULong {
        val addr = baseAddr + byteOffset
        return when (storageSizeBytes) {
            1L -> kmLoadU8(addr).toULong()
            2L -> kmLoadU16(addr).toULong()
            4L -> kmLoadU32(addr).toULong()
            8L -> kmLoadU64(addr)
            else -> error("Unsupported bitfield storage size: $storageSizeBytes")
        }
    }

    private fun writeStorageLe(
        baseAddr: Long,
        word: ULong,
    ) {
        val addr = baseAddr + byteOffset
        when (storageSizeBytes) {
            1L -> kmStoreU8(addr, word.toUByte())
            2L -> kmStoreU16(addr, word.toUShort())
            4L -> kmStoreU32(addr, word.toUInt())
            8L -> kmStoreU64(addr, word)
            else -> error("Unsupported bitfield storage size: $storageSizeBytes")
        }
    }

    public fun readUnsigned(baseAddr: Long): ULong =
        (readStorageLe(baseAddr) shr bitOffset) and valueMask

    public fun readSigned(baseAddr: Long): Long {
        val raw = readUnsigned(baseAddr)
        if (bitWidth == 64) return raw.toLong()
        val signBit = 1uL shl (bitWidth - 1)
        return if ((raw and signBit) != 0uL) {
            (raw or (ULong.MAX_VALUE shl bitWidth)).toLong()
        } else {
            raw.toLong()
        }
    }

    public fun writeUnsigned(
        baseAddr: Long,
        value: ULong,
    ) {
        val shiftedMask = valueMask shl bitOffset
        val existing = readStorageLe(baseAddr)
        val updated = (existing and shiftedMask.inv()) or ((value and valueMask) shl bitOffset)
        writeStorageLe(baseAddr, updated)
    }

    public fun writeSigned(
        baseAddr: Long,
        value: Long,
    ) {
        writeUnsigned(baseAddr, value.toULong())
    }
}

public open class StructLayout(
    public val name: String,
    public val repr: ReprKind = ReprKind.C,
    public val packedAlign: Long? = null,
    public val explicitAlign: Long? = null,
    public val fields: List<FieldLayout>,
    public val bitfields: List<BitfieldLayout> = emptyList(),
    public val sizeBytes: Long,
    public val alignBytes: Long,
) {
    private val fieldIndex: Map<String, FieldLayout> = fields.associateBy { it.name }
    private val bitfieldIndex: Map<String, BitfieldLayout> = bitfields.associateBy { it.name }

    public val strideBytes: Long
        get() = alignUpBytes(sizeBytes, alignBytes)

    public fun offsetOf(fieldName: String): Long = field(fieldName).offsetBytes

    public fun field(fieldName: String): FieldLayout =
        fieldIndex[fieldName] ?: throw IllegalArgumentException("Unknown field '$fieldName' in struct '$name'")

    public fun bitfield(bitfieldName: String): BitfieldLayout =
        bitfieldIndex[bitfieldName]
            ?: throw IllegalArgumentException("Unknown bitfield '$bitfieldName' in struct '$name'")

    public companion object {
        private fun requirePowerOfTwo(
            label: String,
            value: Long,
        ) {
            require(value >= 1L && (value and (value - 1L)) == 0L) {
                "$label must be a power of two >= 1, got $value"
            }
        }

        public fun compute(
            name: String,
            fields: List<FieldSpec>,
            repr: ReprKind = ReprKind.C,
            packedAlign: Long? = null,
            explicitAlign: Long? = null,
            bitfields: List<BitfieldLayout> = emptyList(),
        ): StructLayout {
            if (packedAlign != null) requirePowerOfTwo("packedAlign", packedAlign)
            if (explicitAlign != null) requirePowerOfTwo("explicitAlign", explicitAlign)
            require(packedAlign == null || explicitAlign == null) {
                "Struct '$name' cannot combine repr(packed) and repr(align)"
            }

            if (repr == ReprKind.TRANSPARENT) {
                require(packedAlign == null) {
                    "Struct '$name' with repr(transparent) cannot specify packedAlign"
                }
                val nonZst = fields.filter { it.sizeBytes > 0L || it.alignBytes > 1L }
                require(nonZst.size <= 1) {
                    "Struct '$name' with repr(transparent) may have at most one non-1-ZST field, found ${nonZst.size}"
                }
                val inner = nonZst.firstOrNull()
                val laidOut =
                    fields.map { spec ->
                        FieldLayout(
                            name = spec.name,
                            offsetBytes = 0L,
                            sizeBytes = spec.sizeBytes,
                            alignBytes = spec.alignBytes,
                        )
                    }
                val align = maxOf(1L, inner?.alignBytes ?: 1L, explicitAlign ?: 1L)
                val size = alignUpBytes(inner?.sizeBytes ?: 0L, align)
                return StructLayout(
                    name = name,
                    repr = repr,
                    packedAlign = null,
                    explicitAlign = explicitAlign,
                    fields = laidOut,
                    bitfields = bitfields,
                    sizeBytes = size,
                    alignBytes = align,
                )
            }

            var cursor = 0L
            var maxAlign = 1L
            val laidOut = ArrayList<FieldLayout>(fields.size)
            for (spec in fields) {
                val effAlign =
                    if (packedAlign != null) {
                        minOf(spec.alignBytes, packedAlign)
                    } else {
                        spec.alignBytes
                    }
                val offset = alignUpBytes(cursor, effAlign)
                laidOut.add(
                    FieldLayout(
                        name = spec.name,
                        offsetBytes = offset,
                        sizeBytes = spec.sizeBytes,
                        alignBytes = effAlign,
                    ),
                )
                cursor = offset + spec.sizeBytes
                if (effAlign > maxAlign) {
                    maxAlign = effAlign
                }
            }
            val finalAlign = maxOf(maxAlign, explicitAlign ?: 1L)
            val finalSize = alignUpBytes(cursor, finalAlign)
            return StructLayout(
                name = name,
                repr = repr,
                packedAlign = packedAlign,
                explicitAlign = explicitAlign,
                fields = laidOut,
                bitfields = bitfields,
                sizeBytes = finalSize,
                alignBytes = finalAlign,
            )
        }
    }
}

public class StructTypeLayout<T>(
    public val structLayout: StructLayout,
    private val reader: (Long) -> T,
    private val writer: (Long, T) -> Unit,
) : TypeLayout<T> {
    override val sizeBytes: Long
        get() = structLayout.sizeBytes

    override val alignBytes: Long
        get() = structLayout.alignBytes

    override fun readNative(addr: Long): T = reader(addr)

    override fun writeNative(
        addr: Long,
        value: T,
    ) {
        writer(addr, value)
    }
}
