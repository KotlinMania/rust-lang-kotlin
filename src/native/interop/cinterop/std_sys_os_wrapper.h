#ifndef KM_STD_SYS_OS_WRAPPER_H
#define KM_STD_SYS_OS_WRAPPER_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

int32_t kmStdOsFutexWait(int64_t addr, uint32_t expected, int64_t timeoutNs);
int32_t kmStdOsFutexWakeOne(int64_t addr);
int32_t kmStdOsFutexWakeAll(int64_t addr);
void kmStdOsMonotonicNow(int64_t* outSec, int32_t* outNsec);
void kmStdOsRealtimeNow(int64_t* outSec, int32_t* outNsec);
int64_t kmStdOsCurrentThreadId(void);
void kmStdOsSleepNanos(int64_t secs, int32_t nanos);
char* kmStdOsGetEnv(const char* name);
uint8_t* kmStdOsReadFile(const char* path, int64_t* outLen, int32_t* outErrno);
void kmStdOsFreeBuf(void* buf);

#ifdef __cplusplus
}
#endif

#endif
