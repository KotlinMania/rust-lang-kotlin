#if defined(__aarch64__) || defined(_M_ARM64)

#if defined(__APPLE__)
#define KM_SYM(name) _##name
#else
#define KM_SYM(name) name
#endif

#if defined(__ELF__)
#define KM_BTI_C hint #34
#else
#define KM_BTI_C
#endif

.text
.p2align 2

.globl KM_SYM(kmSpinLoopHint)
KM_SYM(kmSpinLoopHint):
    KM_BTI_C
    yield
    ret

.globl KM_SYM(kmBlackBoxU64)
KM_SYM(kmBlackBoxU64):
    KM_BTI_C
    ret

.globl KM_SYM(kmUmulhU64)
KM_SYM(kmUmulhU64):
    KM_BTI_C
    umulh x0, x0, x1
    ret

.globl KM_SYM(kmSmulhI64)
KM_SYM(kmSmulhI64):
    KM_BTI_C
    smulh x0, x0, x1
    ret

/* uint8_t kmAtomicCxchgU128(addr=x0, expLo=x1, expHi=x2, desLo=x3, desHi=x4, outLo=x5, outHi=x6) */
.globl KM_SYM(kmAtomicCxchgU128)
KM_SYM(kmAtomicCxchgU128):
    KM_BTI_C
1:
    ldaxp x8, x9, [x0]
    cmp x8, x1
    ccmp x9, x2, #0, eq
    b.ne 2f
    stlxp w10, x3, x4, [x0]
    cbnz w10, 1b
    str x8, [x5]
    str x9, [x6]
    mov w0, #1
    ret
2:
    clrex
    str x8, [x5]
    str x9, [x6]
    mov w0, #0
    ret

.globl KM_SYM(kmCpuidCount)
KM_SYM(kmCpuidCount):
    KM_BTI_C
    str wzr, [x2]
    str wzr, [x3]
    str wzr, [x4]
    str wzr, [x5]
    ret

.globl KM_SYM(kmXgetbv)
KM_SYM(kmXgetbv):
    KM_BTI_C
    mov x0, #0
    ret

#if defined(__ELF__)
.section .note.GNU-stack,"",%progbits

/* Advertise GNU_PROPERTY_AARCH64_FEATURE_1_BTI (1) | PAC (2) for ELF linkers:
 * every entry point begins with `hint #34` (`bti c`) and no leaf function spills LR. */
.pushsection .note.gnu.property,"a",%note
.p2align 3
.long 4
.long 16
.long 5
.asciz "GNU"
.long 0xc0000000
.long 4
.long 3
.long 0
.popsection
#endif

#endif
