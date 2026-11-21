#ifndef KM_CORE_SYNC_IMPL_H
#define KM_CORE_SYNC_IMPL_H

#include <stdint.h>
#include <stddef.h>

#if defined(_WIN32)
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#if !defined(_WIN32_WINNT) || _WIN32_WINNT < 0x0600
#undef _WIN32_WINNT
#define _WIN32_WINNT 0x0600
#endif
#include <windows.h>
#elif defined(__linux__)
#include <errno.h>
#include <limits.h>
#include <linux/futex.h>
#include <sys/syscall.h>
#include <time.h>
#include <unistd.h>
#ifndef FUTEX_WAIT_PRIVATE
#define FUTEX_WAIT_PRIVATE (FUTEX_WAIT | FUTEX_PRIVATE_FLAG)
#endif
#ifndef FUTEX_WAKE_PRIVATE
#define FUTEX_WAKE_PRIVATE (FUTEX_WAKE | FUTEX_PRIVATE_FLAG)
#endif
#else
#include <errno.h>
#include <pthread.h>
#include <time.h>
#endif

#ifdef __cplusplus
extern "C" {
#endif

static inline uint64_t kmCoreSyncNowNanos(void) {
#if defined(_WIN32)
    LARGE_INTEGER freq;
    LARGE_INTEGER cnt;
    if (!QueryPerformanceFrequency(&freq) || freq.QuadPart <= 0 ||
        !QueryPerformanceCounter(&cnt) || cnt.QuadPart < 0) {
        return 0ULL;
    }
    uint64_t f = (uint64_t)freq.QuadPart;
    uint64_t c = (uint64_t)cnt.QuadPart;
    uint64_t secs = c / f;
    uint64_t rem = c % f;
    return secs * 1000000000ULL + (rem * 1000000000ULL) / f;
#else
    struct timespec ts;
    if (clock_gettime(CLOCK_MONOTONIC, &ts) != 0 || ts.tv_sec < 0 || ts.tv_nsec < 0) {
        return 0ULL;
    }
    return (uint64_t)ts.tv_sec * 1000000000ULL + (uint64_t)ts.tv_nsec;
#endif
}

uint64_t kmMonotonicNanos(void) {
    return kmCoreSyncNowNanos();
}

uint64_t kmCurrentThreadId(void) {
#if defined(_WIN32)
    return (uint64_t)GetCurrentThreadId();
#elif defined(__APPLE__)
    uint64_t tid = 0ULL;
    if (pthread_threadid_np(NULL, &tid) != 0 || tid == 0ULL) {
        return (uint64_t)(uintptr_t)pthread_self();
    }
    return tid;
#elif defined(__linux__)
    long tid = syscall(SYS_gettid);
    return tid > 0 ? (uint64_t)tid : 1ULL;
#else
    return (uint64_t)(uintptr_t)pthread_self();
#endif
}

#if defined(__linux__)

uint8_t kmFutexWait(int64_t addr, uint32_t expected, int64_t timeoutNs) {
    if (addr == 0) {
        return 1;
    }
    if (kmAtomicLoadU32(addr, 0) != expected) {
        return 1;
    }
    if (timeoutNs == 0) {
        return 0;
    }
    volatile uint32_t* futexAddr = (volatile uint32_t*)(uintptr_t)addr;
    if (timeoutNs < 0) {
        for (;;) {
            long rc = syscall(SYS_futex, futexAddr, FUTEX_WAIT_PRIVATE, expected, NULL, NULL, 0);
            if (rc == 0) {
                return 1;
            }
            if (errno == EAGAIN) {
                return 1;
            }
            if (errno == EINTR) {
                if (kmAtomicLoadU32(addr, 0) != expected) {
                    return 1;
                }
                continue;
            }
            return 1;
        }
    }
    uint64_t startNs = kmCoreSyncNowNanos();
    uint64_t clampedNs = (uint64_t)timeoutNs;
    const uint64_t maxWaitNs = 315360000000000000ULL; /* ~10 years */
    if (clampedNs > maxWaitNs) {
        clampedNs = maxWaitNs;
    }
    uint64_t deadlineNs = startNs + clampedNs;
    for (;;) {
        uint64_t nowNs = kmCoreSyncNowNanos();
        if (nowNs >= deadlineNs) {
            return (kmAtomicLoadU32(addr, 0) != expected) ? 1 : 0;
        }
        uint64_t remNs = deadlineNs - nowNs;
        struct timespec ts;
        ts.tv_sec = (time_t)(remNs / 1000000000ULL);
        ts.tv_nsec = (long)(remNs % 1000000000ULL);
        long rc = syscall(SYS_futex, futexAddr, FUTEX_WAIT_PRIVATE, expected, &ts, NULL, 0);
        if (rc == 0) {
            return 1;
        }
        if (errno == EAGAIN) {
            return 1;
        }
        if (errno == ETIMEDOUT) {
            return 0;
        }
        if (errno == EINTR) {
            if (kmAtomicLoadU32(addr, 0) != expected) {
                return 1;
            }
            continue;
        }
        return 1;
    }
}

void kmFutexWakeOne(int64_t addr) {
    if (addr == 0) {
        return;
    }
    (void)syscall(SYS_futex, (volatile uint32_t*)(uintptr_t)addr, FUTEX_WAKE_PRIVATE, 1, NULL, NULL, 0);
}

void kmFutexWakeAll(int64_t addr) {
    if (addr == 0) {
        return;
    }
    (void)syscall(SYS_futex, (volatile uint32_t*)(uintptr_t)addr, FUTEX_WAKE_PRIVATE, INT_MAX, NULL, NULL, 0);
}

#elif defined(_WIN32)

#define KM_SYNC_BUCKETS 64u

typedef struct KmSyncBucket {
    SRWLOCK lock;
    CONDITION_VARIABLE cv;
} KmSyncBucket;

static KmSyncBucket g_kmSyncBuckets[KM_SYNC_BUCKETS] = {
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT },
    { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }, { SRWLOCK_INIT, CONDITION_VARIABLE_INIT }
};

static inline KmSyncBucket* kmSyncBucketFor(int64_t addr) {
    uint64_t h = (((uint64_t)(uintptr_t)addr >> 2) * 11400714819323198485ULL) >> 58;
    return &g_kmSyncBuckets[(size_t)(h & (KM_SYNC_BUCKETS - 1u))];
}

uint8_t kmFutexWait(int64_t addr, uint32_t expected, int64_t timeoutNs) {
    if (addr == 0) {
        return 1;
    }
    if (kmAtomicLoadU32(addr, 0) != expected) {
        return 1;
    }
    if (timeoutNs == 0) {
        return 0;
    }
    KmSyncBucket* bucket = kmSyncBucketFor(addr);
    AcquireSRWLockExclusive(&bucket->lock);
    if (kmAtomicLoadU32(addr, 0) != expected) {
        ReleaseSRWLockExclusive(&bucket->lock);
        return 1;
    }
    uint8_t result = 1;
    if (timeoutNs < 0) {
        (void)SleepConditionVariableSRW(&bucket->cv, &bucket->lock, INFINITE, 0);
    } else {
        uint64_t waitMsU64 = ((uint64_t)timeoutNs + 999999ULL) / 1000000ULL;
        if (waitMsU64 == 0ULL) {
            waitMsU64 = 1ULL;
        } else if (waitMsU64 > 0xFFFFFFFEULL) {
            waitMsU64 = 0xFFFFFFFEULL;
        }
        BOOL ok = SleepConditionVariableSRW(&bucket->cv, &bucket->lock, (DWORD)waitMsU64, 0);
        if (!ok && GetLastError() == ERROR_TIMEOUT) {
            result = (kmAtomicLoadU32(addr, 0) != expected) ? 1 : 0;
        }
    }
    ReleaseSRWLockExclusive(&bucket->lock);
    return result;
}

void kmFutexWakeOne(int64_t addr) {
    if (addr == 0) {
        return;
    }
    KmSyncBucket* bucket = kmSyncBucketFor(addr);
    AcquireSRWLockExclusive(&bucket->lock);
    /* Multiple unrelated addresses hash into the same bucket; WakeAllConditionVariable avoids lost wakeups across collisions. */
    WakeAllConditionVariable(&bucket->cv);
    ReleaseSRWLockExclusive(&bucket->lock);
}

void kmFutexWakeAll(int64_t addr) {
    if (addr == 0) {
        return;
    }
    KmSyncBucket* bucket = kmSyncBucketFor(addr);
    AcquireSRWLockExclusive(&bucket->lock);
    WakeAllConditionVariable(&bucket->cv);
    ReleaseSRWLockExclusive(&bucket->lock);
}

#else

#define KM_SYNC_BUCKETS 64u

typedef struct KmSyncBucket {
    pthread_mutex_t lock;
    pthread_cond_t cv;
} KmSyncBucket;

static KmSyncBucket g_kmSyncBuckets[KM_SYNC_BUCKETS] = {
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER },
    { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }, { PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER }
};

static inline KmSyncBucket* kmSyncBucketFor(int64_t addr) {
    uint64_t h = (((uint64_t)(uintptr_t)addr >> 2) * 11400714819323198485ULL) >> 58;
    return &g_kmSyncBuckets[(size_t)(h & (KM_SYNC_BUCKETS - 1u))];
}

uint8_t kmFutexWait(int64_t addr, uint32_t expected, int64_t timeoutNs) {
    if (addr == 0) {
        return 1;
    }
    if (kmAtomicLoadU32(addr, 0) != expected) {
        return 1;
    }
    if (timeoutNs == 0) {
        return 0;
    }
    KmSyncBucket* bucket = kmSyncBucketFor(addr);
    (void)pthread_mutex_lock(&bucket->lock);
    if (kmAtomicLoadU32(addr, 0) != expected) {
        (void)pthread_mutex_unlock(&bucket->lock);
        return 1;
    }
    uint8_t result = 1;
    if (timeoutNs < 0) {
        (void)pthread_cond_wait(&bucket->cv, &bucket->lock);
    } else {
        uint64_t clampedNs = (uint64_t)timeoutNs;
        const uint64_t maxWaitNs = 315360000000000000ULL;
        if (clampedNs > maxWaitNs) {
            clampedNs = maxWaitNs;
        }
#if defined(__APPLE__)
        struct timespec relTs;
        relTs.tv_sec = (time_t)(clampedNs / 1000000000ULL);
        relTs.tv_nsec = (long)(clampedNs % 1000000000ULL);
        int rc = pthread_cond_timedwait_relative_np(&bucket->cv, &bucket->lock, &relTs);
#else
        struct timespec absTs;
        if (clock_gettime(CLOCK_REALTIME, &absTs) != 0) {
            (void)pthread_mutex_unlock(&bucket->lock);
            return 1;
        }
        uint64_t totalNs = (uint64_t)absTs.tv_nsec + (clampedNs % 1000000000ULL);
        absTs.tv_sec += (time_t)(clampedNs / 1000000000ULL) + (time_t)(totalNs / 1000000000ULL);
        absTs.tv_nsec = (long)(totalNs % 1000000000ULL);
        int rc = pthread_cond_timedwait(&bucket->cv, &bucket->lock, &absTs);
#endif
        if (rc == ETIMEDOUT) {
            result = (kmAtomicLoadU32(addr, 0) != expected) ? 1 : 0;
        }
    }
    (void)pthread_mutex_unlock(&bucket->lock);
    return result;
}

void kmFutexWakeOne(int64_t addr) {
    if (addr == 0) {
        return;
    }
    KmSyncBucket* bucket = kmSyncBucketFor(addr);
    (void)pthread_mutex_lock(&bucket->lock);
    /* Multiple unrelated addresses hash into the same bucket; broadcast prevents lost wakeups across collisions. */
    (void)pthread_cond_broadcast(&bucket->cv);
    (void)pthread_mutex_unlock(&bucket->lock);
}

void kmFutexWakeAll(int64_t addr) {
    if (addr == 0) {
        return;
    }
    KmSyncBucket* bucket = kmSyncBucketFor(addr);
    (void)pthread_mutex_lock(&bucket->lock);
    (void)pthread_cond_broadcast(&bucket->cv);
    (void)pthread_mutex_unlock(&bucket->lock);
}

#endif

#ifdef __cplusplus
}
#endif

#endif /* KM_CORE_SYNC_IMPL_H */
