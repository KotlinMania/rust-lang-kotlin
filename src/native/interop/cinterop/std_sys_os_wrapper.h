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
int32_t kmStdOsRunCommand(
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
);
void kmStdOsFreeBuf(void* buf);

#ifdef __cplusplus
}
#endif

#endif
