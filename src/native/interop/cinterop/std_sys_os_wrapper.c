#include "std_sys_os_wrapper.h"
#include "std_sys_os_impl.h"

int32_t kmStdOsFutexWait(int64_t addr, uint32_t expected, int64_t timeoutNs) {
    return km_std_os_futex_wait_impl(addr, expected, timeoutNs);
}

int32_t kmStdOsFutexWakeOne(int64_t addr) {
    return km_std_os_futex_wake_one_impl(addr);
}

int32_t kmStdOsFutexWakeAll(int64_t addr) {
    return km_std_os_futex_wake_all_impl(addr);
}

void kmStdOsMonotonicNow(int64_t* outSec, int32_t* outNsec) {
    km_std_os_monotonic_now_impl(outSec, outNsec);
}

void kmStdOsRealtimeNow(int64_t* outSec, int32_t* outNsec) {
    km_std_os_realtime_now_impl(outSec, outNsec);
}

int64_t kmStdOsCurrentThreadId(void) {
    return km_std_os_current_thread_id_impl();
}

void kmStdOsSleepNanos(int64_t secs, int32_t nanos) {
    km_std_os_sleep_nanos_impl(secs, nanos);
}

char* kmStdOsGetEnv(const char* name) {
    return km_std_os_getenv_impl(name);
}

uint8_t* kmStdOsReadFile(const char* path, int64_t* outLen, int32_t* outErrno) {
    return km_std_os_read_file_impl(path, outLen, outErrno);
}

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
) {
    return km_std_os_run_command_impl(
        program,
        args,
        argCount,
        currentDir,
        envClear,
        envSetKeys,
        envSetVals,
        envSetCount,
        envRemoveKeys,
        envRemoveCount,
        outExitCode,
        outSignaled,
        outStdout,
        outStdoutLen,
        outStderr,
        outStderrLen,
        outErrno
    );
}

void kmStdOsFreeBuf(void* buf) {
    km_std_os_free_buf_impl(buf);
}
