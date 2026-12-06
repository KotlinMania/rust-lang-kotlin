#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include <jni.h>
#if __has_include("std_sys_os_impl.h")
#include "std_sys_os_impl.h"
#else
#include "../../../native/interop/cinterop/std_sys_os_impl.h"
#endif

#define KM_OS_JNI_FN(Name) Java_io_github_kotlinmania_rustlang_std_sys_os_StdSysOsJniBridge_##Name

JNIEXPORT jint JNICALL KM_OS_JNI_FN(kmStdOsFutexWait)(JNIEnv* env, jclass clazz, jlong addr, jint expected, jlong timeoutNs) {
    (void)env; (void)clazz;
    return (jint)km_std_os_futex_wait_impl((int64_t)addr, (uint32_t)expected, (int64_t)timeoutNs);
}

JNIEXPORT jint JNICALL KM_OS_JNI_FN(kmStdOsFutexWakeOne)(JNIEnv* env, jclass clazz, jlong addr) {
    (void)env; (void)clazz;
    return (jint)km_std_os_futex_wake_one_impl((int64_t)addr);
}

JNIEXPORT jint JNICALL KM_OS_JNI_FN(kmStdOsFutexWakeAll)(JNIEnv* env, jclass clazz, jlong addr) {
    (void)env; (void)clazz;
    return (jint)km_std_os_futex_wake_all_impl((int64_t)addr);
}

JNIEXPORT void JNICALL KM_OS_JNI_FN(kmStdOsMonotonicNow)(JNIEnv* env, jclass clazz, jlong outSecAddr, jlong outNsecAddr) {
    (void)env; (void)clazz;
    km_std_os_monotonic_now_impl((int64_t*)(uintptr_t)outSecAddr, (int32_t*)(uintptr_t)outNsecAddr);
}

JNIEXPORT void JNICALL KM_OS_JNI_FN(kmStdOsRealtimeNow)(JNIEnv* env, jclass clazz, jlong outSecAddr, jlong outNsecAddr) {
    (void)env; (void)clazz;
    km_std_os_realtime_now_impl((int64_t*)(uintptr_t)outSecAddr, (int32_t*)(uintptr_t)outNsecAddr);
}

JNIEXPORT jlong JNICALL KM_OS_JNI_FN(kmStdOsCurrentThreadId)(JNIEnv* env, jclass clazz) {
    (void)env; (void)clazz;
    return (jlong)km_std_os_current_thread_id_impl();
}

JNIEXPORT void JNICALL KM_OS_JNI_FN(kmStdOsSleepNanos)(JNIEnv* env, jclass clazz, jlong secs, jint nanos) {
    (void)env; (void)clazz;
    km_std_os_sleep_nanos_impl((int64_t)secs, (int32_t)nanos);
}

JNIEXPORT jstring JNICALL KM_OS_JNI_FN(kmStdOsGetEnv)(JNIEnv* env, jclass clazz, jstring name) {
    (void)clazz;
    if (name == NULL) {
        return NULL;
    }
    const char* cName = (*env)->GetStringUTFChars(env, name, NULL);
    if (cName == NULL) {
        return NULL;
    }
    char* val = km_std_os_getenv_impl(cName);
    (*env)->ReleaseStringUTFChars(env, name, cName);
    if (val == NULL) {
        return NULL;
    }
    jstring result = (*env)->NewStringUTF(env, val);
    km_std_os_free_buf_impl(val);
    return result;
}

JNIEXPORT jbyteArray JNICALL KM_OS_JNI_FN(kmStdOsReadFile)(JNIEnv* env, jclass clazz, jstring path, jintArray outErrno) {
    (void)clazz;
    jint errCode = (jint)EINVAL;
    if (path == NULL) {
        if (outErrno != NULL) {
            (*env)->SetIntArrayRegion(env, outErrno, 0, 1, &errCode);
        }
        return NULL;
    }
    const char* cPath = (*env)->GetStringUTFChars(env, path, NULL);
    if (cPath == NULL) {
        if (outErrno != NULL) {
            (*env)->SetIntArrayRegion(env, outErrno, 0, 1, &errCode);
        }
        return NULL;
    }
    int64_t len = 0;
    int32_t err = 0;
    uint8_t* buf = km_std_os_read_file_impl(cPath, &len, &err);
    (*env)->ReleaseStringUTFChars(env, path, cPath);
    if (buf == NULL) {
        errCode = (jint)err;
        if (outErrno != NULL) {
            (*env)->SetIntArrayRegion(env, outErrno, 0, 1, &errCode);
        }
        return NULL;
    }
    if (len > (int64_t)INT32_MAX) {
        km_std_os_free_buf_impl(buf);
        errCode = (jint)ENOMEM;
        if (outErrno != NULL) {
            (*env)->SetIntArrayRegion(env, outErrno, 0, 1, &errCode);
        }
        return NULL;
    }
    jbyteArray arr = (*env)->NewByteArray(env, (jsize)len);
    if (arr == NULL) {
        km_std_os_free_buf_impl(buf);
        errCode = (jint)ENOMEM;
        if (outErrno != NULL) {
            (*env)->SetIntArrayRegion(env, outErrno, 0, 1, &errCode);
        }
        return NULL;
    }
    if (len > 0) {
        (*env)->SetByteArrayRegion(env, arr, 0, (jsize)len, (const jbyte*)buf);
    }
    km_std_os_free_buf_impl(buf);
    return arr;
}
