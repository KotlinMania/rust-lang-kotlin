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

static const char** km_jni_extract_str_array(JNIEnv* env, jobjectArray arr, jsize* outCount, jstring** outJStrings, int* outFailed) {
    *outFailed = 0;
    jsize count = (arr != NULL) ? (*env)->GetArrayLength(env, arr) : 0;
    *outCount = count;
    if (count == 0) {
        *outJStrings = NULL;
        return NULL;
    }
    const char** cStrs = (const char**)calloc((size_t)count, sizeof(char*));
    jstring* jStrs = (jstring*)calloc((size_t)count, sizeof(jstring));
    if (cStrs == NULL || jStrs == NULL) {
        free(cStrs);
        free(jStrs);
        *outFailed = 1;
        return NULL;
    }
    for (jsize i = 0; i < count; ++i) {
        jstring s = (jstring)(*env)->GetObjectArrayElement(env, arr, i);
        jStrs[i] = s;
        if (s != NULL) {
            cStrs[i] = (*env)->GetStringUTFChars(env, s, NULL);
            if (cStrs[i] == NULL) {
                *outFailed = 1;
                break;
            }
        }
    }
    *outJStrings = jStrs;
    return cStrs;
}

static void km_jni_release_str_array(JNIEnv* env, const char** cStrs, jstring* jStrs, jsize count) {
    if (cStrs != NULL && jStrs != NULL) {
        for (jsize i = 0; i < count; ++i) {
            if (jStrs[i] != NULL) {
                if (cStrs[i] != NULL) {
                    (*env)->ReleaseStringUTFChars(env, jStrs[i], cStrs[i]);
                }
                (*env)->DeleteLocalRef(env, jStrs[i]);
            }
        }
    }
    free(cStrs);
    free(jStrs);
}

JNIEXPORT jboolean JNICALL KM_OS_JNI_FN(kmStdOsRunCommand)(
    JNIEnv* env,
    jclass clazz,
    jstring program,
    jobjectArray args,
    jstring currentDir,
    jboolean envClear,
    jobjectArray envSetKeys,
    jobjectArray envSetVals,
    jobjectArray envRemoveKeys,
    jintArray outMeta,
    jobjectArray outStreams
) {
    (void)clazz;
    jint meta[3] = { 1, 0, (jint)EINVAL };
    if (program == NULL) {
        if (outMeta != NULL) (*env)->SetIntArrayRegion(env, outMeta, 0, 3, meta);
        return JNI_FALSE;
    }
    const char* cProgram = (*env)->GetStringUTFChars(env, program, NULL);
    const char* cDir = (currentDir != NULL) ? (*env)->GetStringUTFChars(env, currentDir, NULL) : NULL;

    jsize argCount = 0, envSetKeyCount = 0, envSetValCount = 0, envRemoveCount = 0;
    jstring *argJ = NULL, *setKeyJ = NULL, *setValJ = NULL, *remKeyJ = NULL;
    int failed = 0;
    const char** cArgs = km_jni_extract_str_array(env, args, &argCount, &argJ, &failed);
    const char** cSetKeys = failed ? NULL : km_jni_extract_str_array(env, envSetKeys, &envSetKeyCount, &setKeyJ, &failed);
    const char** cSetVals = failed ? NULL : km_jni_extract_str_array(env, envSetVals, &envSetValCount, &setValJ, &failed);
    const char** cRemKeys = failed ? NULL : km_jni_extract_str_array(env, envRemoveKeys, &envRemoveCount, &remKeyJ, &failed);

    if (cProgram == NULL || (currentDir != NULL && cDir == NULL) || failed || envSetKeyCount != envSetValCount) {
        km_jni_release_str_array(env, cArgs, argJ, argCount);
        km_jni_release_str_array(env, cSetKeys, setKeyJ, envSetKeyCount);
        km_jni_release_str_array(env, cSetVals, setValJ, envSetValCount);
        km_jni_release_str_array(env, cRemKeys, remKeyJ, envRemoveCount);
        if (cDir != NULL) (*env)->ReleaseStringUTFChars(env, currentDir, cDir);
        if (cProgram != NULL) (*env)->ReleaseStringUTFChars(env, program, cProgram);
        meta[2] = (jint)ENOMEM;
        if (outMeta != NULL) (*env)->SetIntArrayRegion(env, outMeta, 0, 3, meta);
        return JNI_FALSE;
    }

    int32_t exitCode = 1;
    int32_t signaled = 0;
    uint8_t* stdoutBuf = NULL;
    int64_t stdoutLen = 0;
    uint8_t* stderrBuf = NULL;
    int64_t stderrLen = 0;
    int32_t err = 0;
    int32_t ok = km_std_os_run_command_impl(
        cProgram,
        cArgs,
        (int32_t)argCount,
        cDir,
        envClear ? 1 : 0,
        cSetKeys,
        cSetVals,
        (int32_t)envSetKeyCount,
        cRemKeys,
        (int32_t)envRemoveCount,
        &exitCode,
        &signaled,
        &stdoutBuf,
        &stdoutLen,
        &stderrBuf,
        &stderrLen,
        &err
    );

    km_jni_release_str_array(env, cArgs, argJ, argCount);
    km_jni_release_str_array(env, cSetKeys, setKeyJ, envSetKeyCount);
    km_jni_release_str_array(env, cSetVals, setValJ, envSetValCount);
    km_jni_release_str_array(env, cRemKeys, remKeyJ, envRemoveCount);
    if (cDir != NULL) (*env)->ReleaseStringUTFChars(env, currentDir, cDir);
    (*env)->ReleaseStringUTFChars(env, program, cProgram);

    if (!ok) {
        km_std_os_free_buf_impl(stdoutBuf);
        km_std_os_free_buf_impl(stderrBuf);
        meta[2] = (jint)err;
        if (outMeta != NULL) (*env)->SetIntArrayRegion(env, outMeta, 0, 3, meta);
        return JNI_FALSE;
    }

    meta[0] = (jint)exitCode;
    meta[1] = (jint)signaled;
    meta[2] = 0;
    if (outMeta != NULL) (*env)->SetIntArrayRegion(env, outMeta, 0, 3, meta);

    if (outStreams != NULL) {
        jbyteArray jOut = (*env)->NewByteArray(env, (jsize)stdoutLen);
        if (jOut != NULL && stdoutLen > 0 && stdoutBuf != NULL) {
            (*env)->SetByteArrayRegion(env, jOut, 0, (jsize)stdoutLen, (const jbyte*)stdoutBuf);
        }
        if (jOut != NULL) {
            (*env)->SetObjectArrayElement(env, outStreams, 0, jOut);
            (*env)->DeleteLocalRef(env, jOut);
        }
        jbyteArray jErr = (*env)->NewByteArray(env, (jsize)stderrLen);
        if (jErr != NULL && stderrLen > 0 && stderrBuf != NULL) {
            (*env)->SetByteArrayRegion(env, jErr, 0, (jsize)stderrLen, (const jbyte*)stderrBuf);
        }
        if (jErr != NULL) {
            (*env)->SetObjectArrayElement(env, outStreams, 1, jErr);
            (*env)->DeleteLocalRef(env, jErr);
        }
    }

    km_std_os_free_buf_impl(stdoutBuf);
    km_std_os_free_buf_impl(stderrBuf);
    return JNI_TRUE;
}
