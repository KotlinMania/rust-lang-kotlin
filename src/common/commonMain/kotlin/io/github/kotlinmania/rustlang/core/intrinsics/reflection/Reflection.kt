// rust-kotlin: manual
// port-lint: source intrinsics/reflection.rs
package io.github.kotlinmania.rustlang.core.intrinsics.reflection

import io.github.kotlinmania.rustlang.core.RustTypeId
import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.any.TypeId
import io.github.kotlinmania.rustlang.core.mem.typeinfo.Type
import io.github.kotlinmania.rustlang.core.mem.typeinfo.TypeKind
import io.github.kotlinmania.rustlang.core.ptr.ConstPtr
import io.github.kotlinmania.rustlang.core.ptr.metadata.DynMetadata

/**
 * Compares two compile-time/runtime [TypeId] values for equality.
 */
public fun typeIdEq(a: TypeId, b: TypeId): Boolean = a.data == b.data

/**
 * Checks if a type represented by [id] implements a trait represented by [traitId].
 * Returns `null` at runtime when compiler vtable metadata is not materialized.
 */
public fun typeIdVtable(id: TypeId, traitId: TypeId): DynMetadata<ConstPtr>? = null

/**
 * Gets the size of the type represented by [id], or `null` if unknown/unsized.
 */
public fun typeIdSizeOf(id: TypeId): Usize? = null

/**
 * Computes structural reflection information for a [TypeId].
 */
public fun typeIdTypeOf(id: TypeId): Type = Type(TypeKind.Other)

@PublishedApi
internal fun typeIdFromTag(tag: String): TypeId {
    var lo = -3750763034362895579L // FNV-1a 64-bit offset basis
    var hi = -7046029254386353131L // golden ratio seed
    for (ch in tag) {
        val code = ch.code.toLong()
        lo = (lo xor code) * 1099511628211L
        hi = (hi xor (code * -7046029254386353131L)) * -4265267296055464877L
    }
    return TypeId(listOf(ConstPtr(lo), ConstPtr(hi)))
}

/**
 * Computes the unique [TypeId] for reified type [T].
 */
public inline fun <reified T> typeId(): TypeId = typeIdFromTag(RustTypeId.of<T>().tag)
