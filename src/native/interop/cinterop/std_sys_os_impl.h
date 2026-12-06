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

#endif
