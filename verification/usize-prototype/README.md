# Usize prototype

A pointer-sized integer as a value class over 64 bits, whose width each target gives as a constant. It is not part of
the library's build: copy it into a project made from the template to run it.

| Checked | Result |
|---|---|
| JVM, JS (Node), Wasm JS (Node), WASI, macOS arm64 | 3 tests pass on each |
| Windows x64, Linux arm64, Android native arm64, Android | main code compiles |
| Swift Export, Kotlin 2.4.21 | `Usize` and `CLong` are Swift classes of their own; the Swift test passes |

A loop of 30 million steps, development builds: JVM 17 ms against 9 ms for `Int`; Wasm 125 ms against 8 ms; JS 1,363 ms
against 8 ms, because Kotlin emulates 64-bit integers there; macOS debug 2,840 ms against 67 ms. No release build was
timed.

The prototype gives both Wasm targets 32 bits. The library needs 64 on Wasm JS for as long as its memory is the Node
add-on's, whose addresses are 64 bits wide.
