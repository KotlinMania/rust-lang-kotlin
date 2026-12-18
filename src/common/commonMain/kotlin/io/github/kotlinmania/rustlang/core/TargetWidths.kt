// rust-kotlin: manual
package io.github.kotlinmania.rustlang.core

/** The width of an address (`usize` / `isize`) on this target, in bits (32 on wasmWasi, 64 elsewhere). */
internal expect val POINTER_WIDTH: Int

/** The width of C's `long` / `unsigned long` on this target, in bits (32 on mingwX64 and wasmWasi, 64 elsewhere). */
internal expect val C_LONG_WIDTH: Int

/** Whether C's `char` is signed on this target (false on linuxArm64, androidNativeArm64, and android; true elsewhere). */
internal expect val C_CHAR_SIGNED: Boolean
