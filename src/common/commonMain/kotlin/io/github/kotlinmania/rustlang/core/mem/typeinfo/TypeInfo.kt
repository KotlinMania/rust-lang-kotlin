// rust-kotlin: manual
// port-lint: source mem/type_info.rs
package io.github.kotlinmania.rustlang.core.mem.typeinfo

import io.github.kotlinmania.rustlang.core.Usize
import io.github.kotlinmania.rustlang.core.any.TypeId
import io.github.kotlinmania.rustlang.core.intrinsics.reflection.typeIdSizeOf
import io.github.kotlinmania.rustlang.core.intrinsics.reflection.typeIdTypeOf
import io.github.kotlinmania.rustlang.core.ptr.metadata.DynMetadata

/**
 * Compile-time type information.
 */
public open class Type(
    public var kind: TypeKind,
)

/**
 * Info of a trait implementation, exposing its vtable via [getVtable].
 */
public open class TraitImpl<T>(
    @get:kotlin.jvm.JvmName("vtableField")
    public var vtable: DynMetadata<T>,
) {
    /**
     * Gets the raw vtable for type reflection mapping.
     */
    public open fun getVtable(): DynMetadata<T> = this.vtable
}

/**
 * Compile-time type information about a trait.
 */
public open class TraitInfo(
    public var ty: TypeId,
    public var isAuto: Boolean,
)

/**
 * Compile-time type information about a dynamic trait predicate.
 */
public open class DynTraitPredicate(
    public var traitTy: TraitInfo,
)

/**
 * Compile-time type information about dynamic traits.
 */
public open class DynTraitInfo(
    public var predicates: List<DynTraitPredicate> = emptyList(),
)

/**
 * Compile-time type kind descriptor.
 */
public sealed class TypeKind {
    public class DynTrait(
        public var value: DynTraitInfo,
    ) : TypeKind()

    public data object Tuple : TypeKind()

    public data object Array : TypeKind()

    public data object Slice : TypeKind()

    public data object Struct : TypeKind()

    public data object Enum : TypeKind()

    public data object Union : TypeKind()

    public data object Bool : TypeKind()

    public data object Char : TypeKind()

    public data object Int : TypeKind()

    public data object Float : TypeKind()

    public data object Str : TypeKind()

    public data object Reference : TypeKind()

    public data object Pointer : TypeKind()

    public data object FnPtr : TypeKind()

    public data object Other : TypeKind()
}

/**
 * Computes structural [Type] metadata for this [TypeId].
 */
public fun TypeId.info(): Type = typeIdTypeOf(this)

/**
 * Returns the byte size for this [TypeId], or `null` if unknown/unsized.
 */
public fun TypeId.size(): Usize? = typeIdSizeOf(this)
