#ifndef KM_STD_SYS_OS_IMPL_H
#define KM_STD_SYS_OS_IMPL_H

#include <stdint.h>
#include <stddef.h>
#include <string.h>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>

static uint64_t km_win_mul_div_u64(uint64_t value, uint64_t numer, uint64_t denom) {
    uint64_t q = value / denom;
    uint64_t r = value % denom;
    return (q * numer) + ((r * numer) / denom);
}

static int32_t km_std_os_futex_wait_impl(int64_t addr, uint32_t expected, int64_t timeoutNs) {
    typedef BOOL (WINAPI *KmWaitOnAddressFn)(volatile VOID*, PVOID, SIZE_T, DWORD);
    static KmWaitOnAddressFn waitFn = NULL;
    static LONG initialized = 0;
    if (InterlockedCompareExchange(&initialized, 1, 1) == 0) {
        HMODULE hSynch = GetModuleHandleA("api-ms-win-core-synch-l1-2-0.dll");
        if (hSynch == NULL) hSynch = LoadLibraryA("api-ms-win-core-synch-l1-2-0.dll");
        if (hSynch != NULL) {
            FARPROC p = GetProcAddress(hSynch, "WaitOnAddress");
            if (p != NULL) {
                memcpy(&waitFn, &p, sizeof(waitFn));
            }
        }
        if (waitFn == NULL) {
            HMODULE hKernel = GetModuleHandleA("kernel32.dll");
            if (hKernel != NULL) {
                FARPROC p = GetProcAddress(hKernel, "WaitOnAddress");
                if (p != NULL) {
                    memcpy(&waitFn, &p, sizeof(waitFn));
                }
            }
        }
        InterlockedExchange(&initialized, 1);
    }
    uint32_t cur = __atomic_load_n((uint32_t*)(uintptr_t)addr, __ATOMIC_SEQ_CST);
    if (cur != expected) {
        return 1;
    }
    if (timeoutNs == 0) {
        return 0;
    }
    DWORD ms = INFINITE;
    if (timeoutNs > 0) {
        uint64_t ums = (uint64_t)timeoutNs / 1000000ULL;
        if (ums == 0) ums = 1;
        if (ums >= (uint64_t)INFINITE) {
            ms = INFINITE - 1U;
        } else {
            ms = (DWORD)ums;
        }
    }
    if (waitFn != NULL) {
        uint32_t expCopy = expected;
        BOOL ok = waitFn((volatile VOID*)(uintptr_t)addr, &expCopy, sizeof(uint32_t), ms);
        if (!ok && GetLastError() == ERROR_TIMEOUT) {
            return 0;
        }
        return 1;
    }
    if (ms != INFINITE) {
        Sleep(ms < 10 ? ms : 10);
        return 0;
    }
    Sleep(1);
    return 1;
}

static int32_t km_std_os_futex_wake_one_impl(int64_t addr) {
    typedef VOID (WINAPI *KmWakeSingleFn)(PVOID);
    static KmWakeSingleFn wakeFn = NULL;
    static LONG initialized = 0;
    if (InterlockedCompareExchange(&initialized, 1, 1) == 0) {
        HMODULE hSynch = GetModuleHandleA("api-ms-win-core-synch-l1-2-0.dll");
        if (hSynch == NULL) hSynch = LoadLibraryA("api-ms-win-core-synch-l1-2-0.dll");
        if (hSynch != NULL) {
            FARPROC p = GetProcAddress(hSynch, "WakeByAddressSingle");
            if (p != NULL) {
                memcpy(&wakeFn, &p, sizeof(wakeFn));
            }
        }
        if (wakeFn == NULL) {
            HMODULE hKernel = GetModuleHandleA("kernel32.dll");
            if (hKernel != NULL) {
                FARPROC p = GetProcAddress(hKernel, "WakeByAddressSingle");
                if (p != NULL) {
                    memcpy(&wakeFn, &p, sizeof(wakeFn));
                }
            }
        }
        InterlockedExchange(&initialized, 1);
    }
    if (wakeFn != NULL) {
        wakeFn((PVOID)(uintptr_t)addr);
        return 0;
    }
    return 0;
}

static int32_t km_std_os_futex_wake_all_impl(int64_t addr) {
    typedef VOID (WINAPI *KmWakeAllFn)(PVOID);
    static KmWakeAllFn wakeAllFn = NULL;
    static LONG initialized = 0;
    if (InterlockedCompareExchange(&initialized, 1, 1) == 0) {
        HMODULE hSynch = GetModuleHandleA("api-ms-win-core-synch-l1-2-0.dll");
        if (hSynch == NULL) hSynch = LoadLibraryA("api-ms-win-core-synch-l1-2-0.dll");
        if (hSynch != NULL) {
            FARPROC p = GetProcAddress(hSynch, "WakeByAddressAll");
            if (p != NULL) {
                memcpy(&wakeAllFn, &p, sizeof(wakeAllFn));
            }
        }
        if (wakeAllFn == NULL) {
            HMODULE hKernel = GetModuleHandleA("kernel32.dll");
            if (hKernel != NULL) {
                FARPROC p = GetProcAddress(hKernel, "WakeByAddressAll");
                if (p != NULL) {
                    memcpy(&wakeAllFn, &p, sizeof(wakeAllFn));
                }
            }
        }
        InterlockedExchange(&initialized, 1);
    }
    if (wakeAllFn != NULL) {
        wakeAllFn((PVOID)(uintptr_t)addr);
        return 1;
    }
    return 0;
}

static void km_std_os_monotonic_now_impl(int64_t* outSec, int32_t* outNsec) {
    LARGE_INTEGER freqLi;
    LARGE_INTEGER cntLi;
    QueryPerformanceFrequency(&freqLi);
    QueryPerformanceCounter(&cntLi);
    uint64_t freq = (uint64_t)freqLi.QuadPart;
    uint64_t ticks = (uint64_t)cntLi.QuadPart;
    if (freq == 0) {
        *outSec = 0;
        *outNsec = 0;
        return;
    }
    uint64_t secs = ticks / freq;
    uint64_t rem = ticks % freq;
    uint64_t nsec = km_win_mul_div_u64(rem, 1000000000ULL, freq);
    *outSec = (int64_t)secs;
    *outNsec = (int32_t)nsec;
}

static void km_std_os_realtime_now_impl(int64_t* outSec, int32_t* outNsec) {
    typedef VOID (WINAPI *KmGetSysTimeFn)(LPFILETIME);
    static KmGetSysTimeFn preciseFn = NULL;
    static LONG initialized = 0;
    if (InterlockedCompareExchange(&initialized, 1, 1) == 0) {
        HMODULE hKernel = GetModuleHandleA("kernel32.dll");
        if (hKernel != NULL) {
            FARPROC p = GetProcAddress(hKernel, "GetSystemTimePreciseAsFileTime");
            if (p != NULL) {
                memcpy(&preciseFn, &p, sizeof(preciseFn));
            }
        }
        InterlockedExchange(&initialized, 1);
    }
    FILETIME ft;
    if (preciseFn != NULL) {
        preciseFn(&ft);
    } else {
        GetSystemTimeAsFileTime(&ft);
    }
    uint64_t intervals = (((uint64_t)ft.dwHighDateTime) << 32) | (uint64_t)ft.dwLowDateTime;
    const uint64_t epochDiff = 116444736000000000ULL;
    if (intervals >= epochDiff) {
        uint64_t adjusted = intervals - epochDiff;
        *outSec = (int64_t)(adjusted / 10000000ULL);
        *outNsec = (int32_t)((adjusted % 10000000ULL) * 100ULL);
    } else {
        *outSec = 0;
        *outNsec = 0;
    }
}

static int64_t km_std_os_current_thread_id_impl(void) {
    return (int64_t)GetCurrentThreadId();
}

static void km_std_os_sleep_nanos_impl(int64_t secs, int32_t nanos) {
    if (secs < 0) secs = 0;
    if (nanos < 0) nanos = 0;
    uint64_t ms = (uint64_t)secs * 1000ULL + ((uint64_t)nanos + 999999ULL) / 1000000ULL;
    if (ms == 0 && (secs > 0 || nanos > 0)) ms = 1;
    while (ms > 0) {
        DWORD slice = (ms > 0x7FFFFFFFULL) ? 0x7FFFFFFFU : (DWORD)ms;
        Sleep(slice);
        ms -= (uint64_t)slice;
    }
}

#elif defined(__linux__) || defined(__ANDROID__)
#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include <errno.h>
#include <time.h>
#include <unistd.h>
#include <sys/syscall.h>
#include <linux/futex.h>

#ifndef FUTEX_WAIT_BITSET
#define FUTEX_WAIT_BITSET 9
#endif
#ifndef FUTEX_WAKE
#define FUTEX_WAKE 1
#endif
#ifndef FUTEX_PRIVATE_FLAG
#define FUTEX_PRIVATE_FLAG 128
#endif
#ifndef FUTEX_BITSET_MATCH_ANY
#define FUTEX_BITSET_MATCH_ANY 0xffffffffU
#endif

static int32_t km_std_os_futex_wait_impl(int64_t addr, uint32_t expected, int64_t timeoutNs) {
    struct timespec deadline;
    struct timespec* tsPtr = NULL;
    if (timeoutNs == 0) {
        uint32_t cur = __atomic_load_n((uint32_t*)(uintptr_t)addr, __ATOMIC_SEQ_CST);
        return (cur != expected) ? 1 : 0;
    }
    if (timeoutNs > 0) {
        struct timespec now;
        clock_gettime(CLOCK_MONOTONIC, &now);
        int64_t addSecs = timeoutNs / 1000000000LL;
        if (addSecs > 1000000000LL) addSecs = 1000000000LL;
        deadline.tv_sec = now.tv_sec + (time_t)addSecs;
        long nsec = now.tv_nsec + (long)(timeoutNs % 1000000000LL);
        if (nsec >= 1000000000L) {
            deadline.tv_sec += 1;
            nsec -= 1000000000L;
        }
        deadline.tv_nsec = nsec;
        tsPtr = &deadline;
    }
    while (1) {
        uint32_t cur = __atomic_load_n((uint32_t*)(uintptr_t)addr, __ATOMIC_RELAXED);
        if (cur != expected) {
            return 1;
        }
        long rc = syscall(
            SYS_futex,
            (uint32_t*)(uintptr_t)addr,
            (int)(FUTEX_WAIT_BITSET | FUTEX_PRIVATE_FLAG),
            expected,
            tsPtr,
            NULL,
            FUTEX_BITSET_MATCH_ANY
        );
        if (rc == 0) {
            return 1;
        }
        int err = errno;
        if (err == EINTR) {
            continue;
        }
        if (err == ETIMEDOUT) {
            return 0;
        }
        return 1;
    }
}

static int32_t km_std_os_futex_wake_one_impl(int64_t addr) {
    long rc = syscall(
        SYS_futex,
        (uint32_t*)(uintptr_t)addr,
        (int)(FUTEX_WAKE | FUTEX_PRIVATE_FLAG),
        1,
        NULL,
        NULL,
        0
    );
    return (rc > 0) ? 1 : 0;
}

static int32_t km_std_os_futex_wake_all_impl(int64_t addr) {
    long rc = syscall(
        SYS_futex,
        (uint32_t*)(uintptr_t)addr,
        (int)(FUTEX_WAKE | FUTEX_PRIVATE_FLAG),
        INT32_MAX,
        NULL,
        NULL,
        0
    );
    return (rc > 0) ? 1 : 0;
}

static void km_std_os_monotonic_now_impl(int64_t* outSec, int32_t* outNsec) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    *outSec = (int64_t)ts.tv_sec;
    *outNsec = (int32_t)ts.tv_nsec;
}

static void km_std_os_realtime_now_impl(int64_t* outSec, int32_t* outNsec) {
    struct timespec ts;
    clock_gettime(CLOCK_REALTIME, &ts);
    *outSec = (int64_t)ts.tv_sec;
    *outNsec = (int32_t)ts.tv_nsec;
}

static int64_t km_std_os_current_thread_id_impl(void) {
#ifdef SYS_gettid
    return (int64_t)syscall(SYS_gettid);
#else
    return (int64_t)gettid();
#endif
}

static void km_std_os_sleep_nanos_impl(int64_t secs, int32_t nanos) {
    if (secs < 0) secs = 0;
    if (nanos < 0) nanos = 0;
    struct timespec req;
    struct timespec rem;
    req.tv_sec = (time_t)secs;
    req.tv_nsec = (long)nanos;
    while (nanosleep(&req, &rem) == -1 && errno == EINTR) {
        req = rem;
    }
}

#else
#include <errno.h>
#include <pthread.h>
#include <time.h>

typedef struct KmFutexWaiter {
    int64_t addr;
    int woken;
    struct KmFutexWaiter* prev;
    struct KmFutexWaiter* next;
} KmFutexWaiter;

typedef struct KmStdFutexBucket {
    pthread_mutex_t mu;
    pthread_cond_t cv;
    KmFutexWaiter* head;
    KmFutexWaiter* tail;
} KmStdFutexBucket;

#define KM_FUTEX_BUCKET_COUNT 256U
#define KM_B1 { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER, NULL, NULL }
#define KM_B4 KM_B1, KM_B1, KM_B1, KM_B1
#define KM_B16 KM_B4, KM_B4, KM_B4, KM_B4
#define KM_B64 KM_B16, KM_B16, KM_B16, KM_B16

static KmStdFutexBucket km_std_futex_buckets[KM_FUTEX_BUCKET_COUNT] = {
    KM_B64, KM_B64, KM_B64, KM_B64
};

static KmStdFutexBucket* km_bucket_for_addr(int64_t addr) {
    size_t idx = (size_t)(((((uint64_t)addr) >> 2) * 2654435761ULL) & (KM_FUTEX_BUCKET_COUNT - 1U));
    return &km_std_futex_buckets[idx];
}

static void km_futex_unlink(KmStdFutexBucket* b, KmFutexWaiter* w) {
    if (w->prev != NULL) {
        w->prev->next = w->next;
    } else if (b->head == w) {
        b->head = w->next;
    }
    if (w->next != NULL) {
        w->next->prev = w->prev;
    } else if (b->tail == w) {
        b->tail = w->prev;
    }
    w->prev = NULL;
    w->next = NULL;
}

static void km_std_os_monotonic_now_impl(int64_t* outSec, int32_t* outNsec) {
    struct timespec ts;
#ifdef __APPLE__
    clock_gettime(CLOCK_UPTIME_RAW, &ts);
#else
    clock_gettime(CLOCK_MONOTONIC, &ts);
#endif
    *outSec = (int64_t)ts.tv_sec;
    *outNsec = (int32_t)ts.tv_nsec;
}

static int32_t km_std_os_futex_wait_impl(int64_t addr, uint32_t expected, int64_t timeoutNs) {
    KmStdFutexBucket* b = km_bucket_for_addr(addr);
    pthread_mutex_lock(&b->mu);
    uint32_t cur = __atomic_load_n((uint32_t*)(uintptr_t)addr, __ATOMIC_SEQ_CST);
    if (cur != expected) {
        pthread_mutex_unlock(&b->mu);
        return 1;
    }
    if (timeoutNs == 0) {
        pthread_mutex_unlock(&b->mu);
        return 0;
    }

    KmFutexWaiter w;
    w.addr = addr;
    w.woken = 0;
    w.prev = b->tail;
    w.next = NULL;
    if (b->tail != NULL) {
        b->tail->next = &w;
    } else {
        b->head = &w;
    }
    b->tail = &w;

    int64_t deadlineSec = 0;
    int32_t deadlineNsec = 0;
    if (timeoutNs > 0) {
        km_std_os_monotonic_now_impl(&deadlineSec, &deadlineNsec);
        int64_t addSecs = timeoutNs / 1000000000LL;
        int32_t addNsec = (int32_t)(timeoutNs % 1000000000LL);
        if (addSecs > 1000000000LL) addSecs = 1000000000LL;
        deadlineSec += addSecs;
        deadlineNsec += addNsec;
        if (deadlineNsec >= 1000000000) {
            deadlineSec += 1;
            deadlineNsec -= 1000000000;
        }
    }

    while (!w.woken) {
        if (timeoutNs < 0) {
            pthread_cond_wait(&b->cv, &b->mu);
        } else {
            int64_t curSec = 0;
            int32_t curNsec = 0;
            km_std_os_monotonic_now_impl(&curSec, &curNsec);
            int64_t remSec = deadlineSec - curSec;
            int32_t remNsec = deadlineNsec - curNsec;
            if (remNsec < 0) {
                remSec -= 1;
                remNsec += 1000000000;
            }
            if (remSec < 0 || (remSec == 0 && remNsec <= 0)) {
                break;
            }
            int rc = 0;
#ifdef __APPLE__
            struct timespec rel;
            rel.tv_sec = (time_t)remSec;
            rel.tv_nsec = (long)remNsec;
            rc = pthread_cond_timedwait_relative_np(&b->cv, &b->mu, &rel);
#else
            struct timespec now;
            clock_gettime(CLOCK_REALTIME, &now);
            struct timespec absTs;
            absTs.tv_sec = now.tv_sec + (time_t)remSec;
            long nsec = now.tv_nsec + (long)remNsec;
            if (nsec >= 1000000000L) {
                absTs.tv_sec += 1;
                nsec -= 1000000000L;
            }
            absTs.tv_nsec = nsec;
            rc = pthread_cond_timedwait(&b->cv, &b->mu, &absTs);
#endif
            if (rc == ETIMEDOUT && !w.woken) {
                break;
            }
        }
    }

    int woken = w.woken;
    if (!woken) {
        km_futex_unlink(b, &w);
    }
    pthread_mutex_unlock(&b->mu);
    return woken ? 1 : 0;
}

static int32_t km_std_os_futex_wake_one_impl(int64_t addr) {
    KmStdFutexBucket* b = km_bucket_for_addr(addr);
    pthread_mutex_lock(&b->mu);
    KmFutexWaiter* cur = b->head;
    while (cur != NULL) {
        if (cur->addr == addr) {
            km_futex_unlink(b, cur);
            cur->woken = 1;
            pthread_cond_broadcast(&b->cv);
            pthread_mutex_unlock(&b->mu);
            return 1;
        }
        cur = cur->next;
    }
    pthread_mutex_unlock(&b->mu);
    return 0;
}

static int32_t km_std_os_futex_wake_all_impl(int64_t addr) {
    KmStdFutexBucket* b = km_bucket_for_addr(addr);
    pthread_mutex_lock(&b->mu);
    int wokeAny = 0;
    KmFutexWaiter* cur = b->head;
    while (cur != NULL) {
        KmFutexWaiter* next = cur->next;
        if (cur->addr == addr) {
            km_futex_unlink(b, cur);
            cur->woken = 1;
            wokeAny = 1;
        }
        cur = next;
    }
    if (wokeAny) {
        pthread_cond_broadcast(&b->cv);
    }
    pthread_mutex_unlock(&b->mu);
    return wokeAny;
}

static void km_std_os_realtime_now_impl(int64_t* outSec, int32_t* outNsec) {
    struct timespec ts;
    clock_gettime(CLOCK_REALTIME, &ts);
    *outSec = (int64_t)ts.tv_sec;
    *outNsec = (int32_t)ts.tv_nsec;
}

static int64_t km_std_os_current_thread_id_impl(void) {
#ifdef __APPLE__
    uint64_t tid = 0;
    pthread_threadid_np(NULL, &tid);
    return (int64_t)tid;
#else
    return (int64_t)(uintptr_t)pthread_self();
#endif
}

static void km_std_os_sleep_nanos_impl(int64_t secs, int32_t nanos) {
    if (secs < 0) secs = 0;
    if (nanos < 0) nanos = 0;
    struct timespec req;
    struct timespec rem;
    req.tv_sec = (time_t)secs;
    req.tv_nsec = (long)nanos;
    while (nanosleep(&req, &rem) == -1 && errno == EINTR) {
        req = rem;
    }
}

#endif

#include <errno.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>

static char* km_std_os_getenv_impl(const char* name) {
    if (name == NULL) {
        return NULL;
    }
#ifdef _MSC_VER
    char* val = NULL;
    size_t len = 0;
    if (_dupenv_s(&val, &len, name) != 0 || val == NULL) {
        return NULL;
    }
    return val;
#else
    const char* val = getenv(name);
    if (val == NULL) {
        return NULL;
    }
    size_t len = strlen(val) + 1U;
    char* copy = (char*)malloc(len);
    if (copy == NULL) {
        return NULL;
    }
    memcpy(copy, val, len);
    return copy;
#endif
}

static uint8_t* km_std_os_read_file_impl(const char* path, int64_t* outLen, int32_t* outErrno) {
    *outLen = 0;
    *outErrno = 0;
    if (path == NULL) {
        *outErrno = EINVAL;
        return NULL;
    }
#ifdef _MSC_VER
    FILE* f = NULL;
    if (fopen_s(&f, path, "rb") != 0 || f == NULL) {
        *outErrno = errno != 0 ? errno : EIO;
        return NULL;
    }
#else
    FILE* f = fopen(path, "rb");
    if (f == NULL) {
        *outErrno = errno != 0 ? errno : EIO;
        return NULL;
    }
#endif
    size_t cap = 4096U;
    size_t len = 0U;
    uint8_t* buf = (uint8_t*)malloc(cap);
    if (buf == NULL) {
        *outErrno = errno != 0 ? errno : ENOMEM;
        fclose(f);
        return NULL;
    }
    while (1) {
        if (len == cap) {
            size_t nextCap = cap * 2U;
            if (nextCap <= cap) {
                *outErrno = ENOMEM;
                free(buf);
                fclose(f);
                return NULL;
            }
            uint8_t* nextBuf = (uint8_t*)realloc(buf, nextCap);
            if (nextBuf == NULL) {
                *outErrno = errno != 0 ? errno : ENOMEM;
                free(buf);
                fclose(f);
                return NULL;
            }
            buf = nextBuf;
            cap = nextCap;
        }
        size_t n = fread(buf + len, 1U, cap - len, f);
        len += n;
        if (n == 0U) {
            if (ferror(f)) {
                *outErrno = errno != 0 ? errno : EIO;
                free(buf);
                fclose(f);
                return NULL;
            }
            break;
        }
    }
    fclose(f);
    *outLen = (int64_t)len;
    return buf;
}

static void km_std_os_free_buf_impl(void* buf) {
    free(buf);
}

#ifdef __APPLE__
#include <TargetConditionals.h>
#endif

#if defined(_WIN32) || (defined(__APPLE__) && defined(TARGET_OS_OSX) && TARGET_OS_OSX) || defined(__linux__) || defined(__ANDROID__)
static int32_t km_cmd_grow_append(
    uint8_t** buf,
    size_t* len,
    size_t* cap,
    const uint8_t* chunk,
    size_t chunkLen
) {
    if (chunkLen == 0U) {
        return 1;
    }
    if (*len + chunkLen > *cap) {
        size_t nextCap = (*cap == 0U) ? 4096U : (*cap * 2U);
        while (nextCap < *len + chunkLen) {
            if (nextCap > ((size_t)-1) / 2U) {
                return 0;
            }
            nextCap *= 2U;
        }
        uint8_t* nextBuf = (uint8_t*)realloc(*buf, nextCap);
        if (nextBuf == NULL) {
            return 0;
        }
        *buf = nextBuf;
        *cap = nextCap;
    }
    memcpy(*buf + *len, chunk, chunkLen);
    *len += chunkLen;
    return 1;
}
#endif

#ifdef _WIN32

static int32_t km_cmd_win_err_to_errno(DWORD err) {
    switch (err) {
        case ERROR_FILE_NOT_FOUND:
        case ERROR_PATH_NOT_FOUND:
            return 2;
        case ERROR_ACCESS_DENIED:
            return 13;
        case ERROR_DIRECTORY:
            return 20;
        default:
            return 5;
    }
}

static int32_t km_cmd_win_append_str(char** buf, size_t* len, size_t* cap, const char* s, size_t sLen) {
    return km_cmd_grow_append((uint8_t**)buf, len, cap, (const uint8_t*)s, sLen);
}

static int32_t km_cmd_win_append_quoted(char** buf, size_t* len, size_t* cap, const char* arg) {
    int needsQuotes = (arg[0] == '\0');
    for (const char* p = arg; *p != '\0'; ++p) {
        if (*p == ' ' || *p == '\t' || *p == '\n' || *p == '\v' || *p == '"') {
            needsQuotes = 1;
            break;
        }
    }
    if (!needsQuotes) {
        return km_cmd_win_append_str(buf, len, cap, arg, strlen(arg));
    }
    if (!km_cmd_win_append_str(buf, len, cap, "\"", 1U)) return 0;
    size_t backslashes = 0U;
    for (const char* p = arg; *p != '\0'; ++p) {
        if (*p == '\\') {
            backslashes += 1U;
        } else if (*p == '"') {
            for (size_t i = 0U; i < (backslashes * 2U) + 1U; ++i) {
                if (!km_cmd_win_append_str(buf, len, cap, "\\", 1U)) return 0;
            }
            if (!km_cmd_win_append_str(buf, len, cap, "\"", 1U)) return 0;
            backslashes = 0U;
        } else {
            for (size_t i = 0U; i < backslashes; ++i) {
                if (!km_cmd_win_append_str(buf, len, cap, "\\", 1U)) return 0;
            }
            if (!km_cmd_win_append_str(buf, len, cap, p, 1U)) return 0;
            backslashes = 0U;
        }
    }
    for (size_t i = 0U; i < backslashes * 2U; ++i) {
        if (!km_cmd_win_append_str(buf, len, cap, "\\", 1U)) return 0;
    }
    return km_cmd_win_append_str(buf, len, cap, "\"", 1U);
}

static int32_t km_cmd_key_matches_ci(const char* entry, size_t keyLen, const char* key) {
    if (strlen(key) != keyLen) return 0;
    for (size_t i = 0U; i < keyLen; ++i) {
        char a = entry[i];
        char b = key[i];
        if (a >= 'A' && a <= 'Z') a = (char)(a - 'A' + 'a');
        if (b >= 'A' && b <= 'Z') b = (char)(b - 'A' + 'a');
        if (a != b) return 0;
    }
    return 1;
}

static char* km_cmd_win_build_env_block(
    int32_t envClear,
    const char* const* envSetKeys,
    const char* const* envSetVals,
    int32_t envSetCount,
    const char* const* envRemoveKeys,
    int32_t envRemoveCount
) {
    char* block = NULL;
    size_t len = 0U;
    size_t cap = 0U;
    if (!envClear) {
        LPCH envStrings = GetEnvironmentStringsA();
        if (envStrings != NULL) {
            const char* p = envStrings;
            while (*p != '\0') {
                size_t entryLen = strlen(p);
                const char* eq = strchr(p, '=');
                int keep = 1;
                if (eq != NULL && eq > p) {
                    size_t kLen = (size_t)(eq - p);
                    for (int32_t i = 0; i < envRemoveCount; ++i) {
                        if (km_cmd_key_matches_ci(p, kLen, envRemoveKeys[i])) {
                            keep = 0;
                            break;
                        }
                    }
                    if (keep) {
                        for (int32_t i = 0; i < envSetCount; ++i) {
                            if (km_cmd_key_matches_ci(p, kLen, envSetKeys[i])) {
                                keep = 0;
                                break;
                            }
                        }
                    }
                }
                if (keep) {
                    if (!km_cmd_win_append_str(&block, &len, &cap, p, entryLen + 1U)) {
                        FreeEnvironmentStringsA(envStrings);
                        free(block);
                        return NULL;
                    }
                }
                p += entryLen + 1U;
            }
            FreeEnvironmentStringsA(envStrings);
        }
    }
    for (int32_t i = 0; i < envSetCount; ++i) {
        size_t kLen = strlen(envSetKeys[i]);
        size_t vLen = strlen(envSetVals[i]);
        if (!km_cmd_win_append_str(&block, &len, &cap, envSetKeys[i], kLen) ||
            !km_cmd_win_append_str(&block, &len, &cap, "=", 1U) ||
            !km_cmd_win_append_str(&block, &len, &cap, envSetVals[i], vLen + 1U)) {
            free(block);
            return NULL;
        }
    }
    if (!km_cmd_win_append_str(&block, &len, &cap, "", 1U)) {
        free(block);
        return NULL;
    }
    return block;
}

static int32_t km_std_os_run_command_impl(
    const char* program,
    const char* const* args,
    int32_t argCount,
    const char* currentDir,
    int32_t envClear,
    const char* const* envSetKeys,
    const char* const* envSetVals,
    int32_t envSetCount,
    const char* const* envRemoveKeys,
    int32_t envRemoveCount,
    int32_t* outExitCode,
    int32_t* outSignaled,
    uint8_t** outStdout,
    int64_t* outStdoutLen,
    uint8_t** outStderr,
    int64_t* outStderrLen,
    int32_t* outErrno
) {
    *outExitCode = 1;
    *outSignaled = 0;
    *outStdout = NULL;
    *outStdoutLen = 0;
    *outStderr = NULL;
    *outStderrLen = 0;
    *outErrno = 0;
    if (program == NULL) {
        *outErrno = EINVAL;
        return 0;
    }

    char* cmdLine = NULL;
    size_t cmdLen = 0U;
    size_t cmdCap = 0U;
    if (!km_cmd_win_append_quoted(&cmdLine, &cmdLen, &cmdCap, program)) {
        free(cmdLine);
        *outErrno = ENOMEM;
        return 0;
    }
    for (int32_t i = 0; i < argCount; ++i) {
        if (!km_cmd_win_append_str(&cmdLine, &cmdLen, &cmdCap, " ", 1U) ||
            !km_cmd_win_append_quoted(&cmdLine, &cmdLen, &cmdCap, args[i])) {
            free(cmdLine);
            *outErrno = ENOMEM;
            return 0;
        }
    }
    if (!km_cmd_win_append_str(&cmdLine, &cmdLen, &cmdCap, "", 1U)) {
        free(cmdLine);
        *outErrno = ENOMEM;
        return 0;
    }

    char* envBlock = NULL;
    if (envClear || envSetCount > 0 || envRemoveCount > 0) {
        envBlock = km_cmd_win_build_env_block(
            envClear, envSetKeys, envSetVals, envSetCount, envRemoveKeys, envRemoveCount
        );
        if (envBlock == NULL) {
            free(cmdLine);
            *outErrno = ENOMEM;
            return 0;
        }
    }

    SECURITY_ATTRIBUTES sa;
    memset(&sa, 0, sizeof(sa));
    sa.nLength = sizeof(sa);
    sa.bInheritHandle = TRUE;

    HANDLE outRd = NULL, outWr = NULL, errRd = NULL, errWr = NULL;
    if (!CreatePipe(&outRd, &outWr, &sa, 0) ||
        !CreatePipe(&errRd, &errWr, &sa, 0)) {
        DWORD le = GetLastError();
        if (outRd) CloseHandle(outRd);
        if (outWr) CloseHandle(outWr);
        if (errRd) CloseHandle(errRd);
        if (errWr) CloseHandle(errWr);
        free(envBlock);
        free(cmdLine);
        *outErrno = km_cmd_win_err_to_errno(le);
        return 0;
    }
    SetHandleInformation(outRd, HANDLE_FLAG_INHERIT, 0);
    SetHandleInformation(errRd, HANDLE_FLAG_INHERIT, 0);

    STARTUPINFOA si;
    PROCESS_INFORMATION pi;
    memset(&si, 0, sizeof(si));
    memset(&pi, 0, sizeof(pi));
    si.cb = sizeof(si);
    si.dwFlags = STARTF_USESTDHANDLES;
    si.hStdInput = GetStdHandle(STD_INPUT_HANDLE);
    si.hStdOutput = outWr;
    si.hStdError = errWr;

    BOOL ok = CreateProcessA(
        NULL,
        cmdLine,
        NULL,
        NULL,
        TRUE,
        0,
        envBlock,
        currentDir,
        &si,
        &pi
    );
    DWORD spawnErr = ok ? 0 : GetLastError();
    CloseHandle(outWr);
    CloseHandle(errWr);
    free(envBlock);
    free(cmdLine);

    if (!ok) {
        CloseHandle(outRd);
        CloseHandle(errRd);
        *outErrno = km_cmd_win_err_to_errno(spawnErr);
        return 0;
    }
    CloseHandle(pi.hThread);

    uint8_t* stdoutBuf = NULL;
    size_t stdoutLen = 0U;
    size_t stdoutCap = 0U;
    uint8_t* stderrBuf = NULL;
    size_t stderrLen = 0U;
    size_t stderrCap = 0U;
    uint8_t chunk[4096];

    for (;;) {
        DWORD availOut = 0;
        DWORD availErr = 0;
        BOOL hasOutPipe = PeekNamedPipe(outRd, NULL, 0, NULL, &availOut, NULL);
        BOOL hasErrPipe = PeekNamedPipe(errRd, NULL, 0, NULL, &availErr, NULL);
        int didRead = 0;
        if (hasOutPipe && availOut > 0) {
            DWORD nRead = 0;
            if (ReadFile(outRd, chunk, sizeof(chunk), &nRead, NULL) && nRead > 0) {
                if (!km_cmd_grow_append(&stdoutBuf, &stdoutLen, &stdoutCap, chunk, (size_t)nRead)) {
                    free(stdoutBuf);
                    free(stderrBuf);
                    CloseHandle(outRd);
                    CloseHandle(errRd);
                    WaitForSingleObject(pi.hProcess, INFINITE);
                    CloseHandle(pi.hProcess);
                    *outErrno = ENOMEM;
                    return 0;
                }
                didRead = 1;
            }
        }
        if (hasErrPipe && availErr > 0) {
            DWORD nRead = 0;
            if (ReadFile(errRd, chunk, sizeof(chunk), &nRead, NULL) && nRead > 0) {
                if (!km_cmd_grow_append(&stderrBuf, &stderrLen, &stderrCap, chunk, (size_t)nRead)) {
                    free(stdoutBuf);
                    free(stderrBuf);
                    CloseHandle(outRd);
                    CloseHandle(errRd);
                    WaitForSingleObject(pi.hProcess, INFINITE);
                    CloseHandle(pi.hProcess);
                    *outErrno = ENOMEM;
                    return 0;
                }
                didRead = 1;
            }
        }
        DWORD waitRc = WaitForSingleObject(pi.hProcess, didRead ? 0 : 1);
        if (waitRc == WAIT_OBJECT_0) {
            DWORD rem = 0;
            while (PeekNamedPipe(outRd, NULL, 0, NULL, &rem, NULL) && rem > 0) {
                DWORD nRead = 0;
                if (!ReadFile(outRd, chunk, sizeof(chunk), &nRead, NULL) || nRead == 0) break;
                if (!km_cmd_grow_append(&stdoutBuf, &stdoutLen, &stdoutCap, chunk, (size_t)nRead)) {
                    free(stdoutBuf);
                    free(stderrBuf);
                    CloseHandle(outRd);
                    CloseHandle(errRd);
                    CloseHandle(pi.hProcess);
                    *outErrno = ENOMEM;
                    return 0;
                }
            }
            while (PeekNamedPipe(errRd, NULL, 0, NULL, &rem, NULL) && rem > 0) {
                DWORD nRead = 0;
                if (!ReadFile(errRd, chunk, sizeof(chunk), &nRead, NULL) || nRead == 0) break;
                if (!km_cmd_grow_append(&stderrBuf, &stderrLen, &stderrCap, chunk, (size_t)nRead)) {
                    free(stdoutBuf);
                    free(stderrBuf);
                    CloseHandle(outRd);
                    CloseHandle(errRd);
                    CloseHandle(pi.hProcess);
                    *outErrno = ENOMEM;
                    return 0;
                }
            }
            break;
        }
    }

    CloseHandle(outRd);
    CloseHandle(errRd);
    DWORD code = 0;
    GetExitCodeProcess(pi.hProcess, &code);
    CloseHandle(pi.hProcess);

    *outExitCode = (int32_t)code;
    *outSignaled = 0;
    *outStdout = stdoutBuf;
    *outStdoutLen = (int64_t)stdoutLen;
    *outStderr = stderrBuf;
    *outStderrLen = (int64_t)stderrLen;
    return 1;
}

#else

#if (defined(__APPLE__) && defined(TARGET_OS_OSX) && TARGET_OS_OSX) || defined(__linux__) || defined(__ANDROID__)

#include <fcntl.h>
#include <poll.h>
#include <sys/wait.h>
#include <unistd.h>
#ifdef __APPLE__
#include <crt_externs.h>
#include <spawn.h>
#else
extern char** environ;
#endif

static char* km_cmd_strdup(const char* s) {
    if (s == NULL) {
        return NULL;
    }
    size_t len = strlen(s) + 1U;
    char* copy = (char*)malloc(len);
    if (copy != NULL) {
        memcpy(copy, s, len);
    }
    return copy;
}

static int32_t km_cmd_key_matches_cs(const char* entry, size_t keyLen, const char* key) {
    return strlen(key) == keyLen && memcmp(entry, key, keyLen) == 0;
}

static void km_cmd_free_strv(char** vec) {
    if (vec == NULL) return;
    for (size_t i = 0U; vec[i] != NULL; ++i) {
        free(vec[i]);
    }
    free(vec);
}

static char** km_cmd_build_argv(const char* program, const char* const* args, int32_t argCount) {
    size_t total = (size_t)argCount + 2U;
    char** argv = (char**)calloc(total, sizeof(char*));
    if (argv == NULL) return NULL;
    argv[0] = km_cmd_strdup(program);
    if (argv[0] == NULL) {
        free(argv);
        return NULL;
    }
    for (int32_t i = 0; i < argCount; ++i) {
        argv[i + 1] = km_cmd_strdup(args[i]);
        if (argv[i + 1] == NULL) {
            km_cmd_free_strv(argv);
            return NULL;
        }
    }
    return argv;
}

static char** km_cmd_build_envp(
    char* const* baseEnv,
    int32_t envClear,
    const char* const* envSetKeys,
    const char* const* envSetVals,
    int32_t envSetCount,
    const char* const* envRemoveKeys,
    int32_t envRemoveCount
) {
    size_t cap = (size_t)envSetCount + 8U;
    if (!envClear && baseEnv != NULL) {
        for (size_t i = 0U; baseEnv[i] != NULL; ++i) {
            cap += 1U;
        }
    }
    char** envp = (char**)calloc(cap, sizeof(char*));
    if (envp == NULL) return NULL;
    size_t count = 0U;
    if (!envClear && baseEnv != NULL) {
        for (size_t i = 0U; baseEnv[i] != NULL; ++i) {
            const char* entry = baseEnv[i];
            const char* eq = strchr(entry, '=');
            int keep = 1;
            if (eq != NULL) {
                size_t kLen = (size_t)(eq - entry);
                for (int32_t r = 0; r < envRemoveCount; ++r) {
                    if (km_cmd_key_matches_cs(entry, kLen, envRemoveKeys[r])) {
                        keep = 0;
                        break;
                    }
                }
                if (keep) {
                    for (int32_t s = 0; s < envSetCount; ++s) {
                        if (km_cmd_key_matches_cs(entry, kLen, envSetKeys[s])) {
                            keep = 0;
                            break;
                        }
                    }
                }
            }
            if (keep) {
                envp[count] = km_cmd_strdup(entry);
                if (envp[count] == NULL) {
                    km_cmd_free_strv(envp);
                    return NULL;
                }
                count += 1U;
            }
        }
    }
    for (int32_t s = 0; s < envSetCount; ++s) {
        size_t kLen = strlen(envSetKeys[s]);
        size_t vLen = strlen(envSetVals[s]);
        char* kv = (char*)malloc(kLen + 1U + vLen + 1U);
        if (kv == NULL) {
            km_cmd_free_strv(envp);
            return NULL;
        }
        memcpy(kv, envSetKeys[s], kLen);
        kv[kLen] = '=';
        memcpy(kv + kLen + 1U, envSetVals[s], vLen + 1U);
        envp[count] = kv;
        count += 1U;
    }
    return envp;
}

static int32_t km_cmd_drain_pipes(
    int outFd,
    int errFd,
    uint8_t** outStdout,
    size_t* outStdoutLen,
    uint8_t** outStderr,
    size_t* outStderrLen,
    int32_t* outErrno
) {
    uint8_t* stdoutBuf = NULL;
    size_t stdoutLen = 0U;
    size_t stdoutCap = 0U;
    uint8_t* stderrBuf = NULL;
    size_t stderrLen = 0U;
    size_t stderrCap = 0U;
    int outOpen = 1;
    int errOpen = 1;
    uint8_t chunk[4096];

    while (outOpen || errOpen) {
        struct pollfd fds[2];
        int kinds[2];
        nfds_t nfds = 0;
        if (outOpen) {
            fds[nfds].fd = outFd;
            fds[nfds].events = POLLIN;
            fds[nfds].revents = 0;
            kinds[nfds] = 0;
            nfds += 1;
        }
        if (errOpen) {
            fds[nfds].fd = errFd;
            fds[nfds].events = POLLIN;
            fds[nfds].revents = 0;
            kinds[nfds] = 1;
            nfds += 1;
        }
        int prc = poll(fds, nfds, -1);
        if (prc < 0) {
            if (errno == EINTR) continue;
            *outErrno = errno;
            free(stdoutBuf);
            free(stderrBuf);
            return 0;
        }
        for (nfds_t i = 0; i < nfds; ++i) {
            if ((fds[i].revents & (POLLIN | POLLHUP | POLLERR | POLLNVAL)) == 0) {
                continue;
            }
            ssize_t n = read(fds[i].fd, chunk, sizeof(chunk));
            if (n > 0) {
                int okAppend = (kinds[i] == 0)
                    ? km_cmd_grow_append(&stdoutBuf, &stdoutLen, &stdoutCap, chunk, (size_t)n)
                    : km_cmd_grow_append(&stderrBuf, &stderrLen, &stderrCap, chunk, (size_t)n);
                if (!okAppend) {
                    *outErrno = ENOMEM;
                    free(stdoutBuf);
                    free(stderrBuf);
                    return 0;
                }
            } else if (n == 0 || (n < 0 && errno != EINTR)) {
                if (kinds[i] == 0) {
                    outOpen = 0;
                } else {
                    errOpen = 0;
                }
            }
        }
    }
    *outStdout = stdoutBuf;
    *outStdoutLen = stdoutLen;
    *outStderr = stderrBuf;
    *outStderrLen = stderrLen;
    return 1;
}

static int32_t km_std_os_run_command_impl(
    const char* program,
    const char* const* args,
    int32_t argCount,
    const char* currentDir,
    int32_t envClear,
    const char* const* envSetKeys,
    const char* const* envSetVals,
    int32_t envSetCount,
    const char* const* envRemoveKeys,
    int32_t envRemoveCount,
    int32_t* outExitCode,
    int32_t* outSignaled,
    uint8_t** outStdout,
    int64_t* outStdoutLen,
    uint8_t** outStderr,
    int64_t* outStderrLen,
    int32_t* outErrno
) {
    *outExitCode = 1;
    *outSignaled = 0;
    *outStdout = NULL;
    *outStdoutLen = 0;
    *outStderr = NULL;
    *outStderrLen = 0;
    *outErrno = 0;
    if (program == NULL) {
        *outErrno = EINVAL;
        return 0;
    }

    char** argv = km_cmd_build_argv(program, args, argCount);
    if (argv == NULL) {
        *outErrno = ENOMEM;
        return 0;
    }
#ifdef __APPLE__
    char* const* hostEnv = *(_NSGetEnviron());
#else
    char* const* hostEnv = environ;
#endif
    char** customEnv = NULL;
    if (envClear || envSetCount > 0 || envRemoveCount > 0) {
        customEnv = km_cmd_build_envp(
            hostEnv, envClear, envSetKeys, envSetVals, envSetCount, envRemoveKeys, envRemoveCount
        );
        if (customEnv == NULL) {
            km_cmd_free_strv(argv);
            *outErrno = ENOMEM;
            return 0;
        }
    }
    char* const* spawnEnv = (customEnv != NULL) ? customEnv : hostEnv;

    int outPipe[2] = { -1, -1 };
    int errPipe[2] = { -1, -1 };
    if (pipe(outPipe) != 0 || pipe(errPipe) != 0) {
        *outErrno = errno;
        if (outPipe[0] >= 0) close(outPipe[0]);
        if (outPipe[1] >= 0) close(outPipe[1]);
        if (errPipe[0] >= 0) close(errPipe[0]);
        if (errPipe[1] >= 0) close(errPipe[1]);
        km_cmd_free_strv(customEnv);
        km_cmd_free_strv(argv);
        return 0;
    }
    fcntl(outPipe[0], F_SETFD, FD_CLOEXEC);
    fcntl(errPipe[0], F_SETFD, FD_CLOEXEC);

    pid_t pid = -1;
#ifdef __APPLE__
    posix_spawn_file_actions_t actions;
    posix_spawn_file_actions_init(&actions);
    posix_spawn_file_actions_adddup2(&actions, outPipe[1], STDOUT_FILENO);
    posix_spawn_file_actions_adddup2(&actions, errPipe[1], STDERR_FILENO);
    posix_spawn_file_actions_addclose(&actions, outPipe[0]);
    posix_spawn_file_actions_addclose(&actions, outPipe[1]);
    posix_spawn_file_actions_addclose(&actions, errPipe[0]);
    posix_spawn_file_actions_addclose(&actions, errPipe[1]);
    if (currentDir != NULL) {
        posix_spawn_file_actions_addchdir_np(&actions, currentDir);
    }
    int spawnRc = posix_spawnp(&pid, program, &actions, NULL, argv, spawnEnv);
    posix_spawn_file_actions_destroy(&actions);
    close(outPipe[1]);
    close(errPipe[1]);
    km_cmd_free_strv(customEnv);
    km_cmd_free_strv(argv);
    if (spawnRc != 0) {
        close(outPipe[0]);
        close(errPipe[0]);
        *outErrno = spawnRc;
        return 0;
    }
#else
    int execErrPipe[2] = { -1, -1 };
    if (pipe(execErrPipe) != 0) {
        *outErrno = errno;
        close(outPipe[0]);
        close(outPipe[1]);
        close(errPipe[0]);
        close(errPipe[1]);
        km_cmd_free_strv(customEnv);
        km_cmd_free_strv(argv);
        return 0;
    }
    fcntl(execErrPipe[0], F_SETFD, FD_CLOEXEC);
    fcntl(execErrPipe[1], F_SETFD, FD_CLOEXEC);

    pid = fork();
    if (pid < 0) {
        *outErrno = errno;
        close(outPipe[0]);
        close(outPipe[1]);
        close(errPipe[0]);
        close(errPipe[1]);
        close(execErrPipe[0]);
        close(execErrPipe[1]);
        km_cmd_free_strv(customEnv);
        km_cmd_free_strv(argv);
        return 0;
    }
    if (pid == 0) {
        close(outPipe[0]);
        close(errPipe[0]);
        close(execErrPipe[0]);
        dup2(outPipe[1], STDOUT_FILENO);
        dup2(errPipe[1], STDERR_FILENO);
        close(outPipe[1]);
        close(errPipe[1]);
        if (currentDir != NULL && chdir(currentDir) != 0) {
            int e = errno;
            ssize_t ignored = write(execErrPipe[1], &e, sizeof(e));
            (void)ignored;
            _exit(127);
        }
        environ = customEnv != NULL ? customEnv : (char**)hostEnv;
        execvp(program, argv);
        {
            int e = errno;
            ssize_t ignored = write(execErrPipe[1], &e, sizeof(e));
            (void)ignored;
        }
        _exit(127);
    }
    close(outPipe[1]);
    close(errPipe[1]);
    close(execErrPipe[1]);
    km_cmd_free_strv(customEnv);
    km_cmd_free_strv(argv);
    (void)spawnEnv;
    int childExecErrno = 0;
    ssize_t errRead = -1;
    while ((errRead = read(execErrPipe[0], &childExecErrno, sizeof(childExecErrno))) < 0 && errno == EINTR) {}
    close(execErrPipe[0]);
    if (errRead == (ssize_t)sizeof(childExecErrno)) {
        int ignoredStatus = 0;
        close(outPipe[0]);
        close(errPipe[0]);
        while (waitpid(pid, &ignoredStatus, 0) < 0 && errno == EINTR) {}
        *outErrno = childExecErrno;
        return 0;
    }
#endif

    uint8_t* stdoutBuf = NULL;
    size_t stdoutLen = 0U;
    uint8_t* stderrBuf = NULL;
    size_t stderrLen = 0U;
    int32_t drainOk = km_cmd_drain_pipes(
        outPipe[0], errPipe[0], &stdoutBuf, &stdoutLen, &stderrBuf, &stderrLen, outErrno
    );
    close(outPipe[0]);
    close(errPipe[0]);

    int status = 0;
    while (waitpid(pid, &status, 0) < 0 && errno == EINTR) {}
    if (!drainOk) {
        return 0;
    }
    if (WIFEXITED(status)) {
        *outExitCode = WEXITSTATUS(status);
        *outSignaled = 0;
    } else if (WIFSIGNALED(status)) {
        *outExitCode = 128 + WTERMSIG(status);
        *outSignaled = 1;
    } else {
        *outExitCode = 1;
        *outSignaled = 0;
    }
    *outStdout = stdoutBuf;
    *outStdoutLen = (int64_t)stdoutLen;
    *outStderr = stderrBuf;
    *outStderrLen = (int64_t)stderrLen;
    return 1;
}

#else

static int32_t km_std_os_run_command_impl(
    const char* program,
    const char* const* args,
    int32_t argCount,
    const char* currentDir,
    int32_t envClear,
    const char* const* envSetKeys,
    const char* const* envSetVals,
    int32_t envSetCount,
    const char* const* envRemoveKeys,
    int32_t envRemoveCount,
    int32_t* outExitCode,
    int32_t* outSignaled,
    uint8_t** outStdout,
    int64_t* outStdoutLen,
    uint8_t** outStderr,
    int64_t* outStderrLen,
    int32_t* outErrno
) {
    (void)program;
    (void)args;
    (void)argCount;
    (void)currentDir;
    (void)envClear;
    (void)envSetKeys;
    (void)envSetVals;
    (void)envSetCount;
    (void)envRemoveKeys;
    (void)envRemoveCount;
    *outExitCode = 1;
    *outSignaled = 0;
    *outStdout = NULL;
    *outStdoutLen = 0;
    *outStderr = NULL;
    *outStderrLen = 0;
    *outErrno = ENOSYS;
    return 0;
}

#endif
#endif

#endif
