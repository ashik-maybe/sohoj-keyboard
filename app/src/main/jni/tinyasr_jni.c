/*
 * Copyright (C) 2026 Ashik
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3.
 */
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

#include "tinyasr.h"

static const char *jstr_to_c(JNIEnv *env, jstring js, char *buf, size_t buf_len) {
    const char *s;
    if (js == NULL) {
        return NULL;
    }
    s = (*env)->GetStringUTFChars(env, js, NULL);
    if (s == NULL) {
        return NULL;
    }
    /* Caller must release with release_jstr. */
    (void)buf;
    (void)buf_len;
    return s;
}

static void release_jstr(JNIEnv *env, jstring js, const char *s) {
    if (js != NULL && s != NULL) {
        (*env)->ReleaseStringUTFChars(env, js, s);
    }
}

JNIEXPORT jlong JNICALL
Java_io_github_ashikmaybe_sohojkeyboard_latin_dictation_TinyAsrNative_loadModel(
        JNIEnv *env, jclass clazz, jstring jasrPath, jstring jvadPath) {
    const char *asr_path;
    const char *vad_path;
    char err[512];
    tinyasr_models *m;
    (void)clazz;
    err[0] = '\0';
    asr_path = jstr_to_c(env, jasrPath, NULL, 0);
    vad_path = jstr_to_c(env, jvadPath, NULL, 0);
    m = tinyasr_load_file(asr_path, vad_path, err, sizeof(err));
    release_jstr(env, jasrPath, asr_path);
    release_jstr(env, jvadPath, vad_path);
    if (m == NULL) {
        /* Best-effort: throw no Java exception here; caller sees 0 and can retry/fail gracefully. */
        return 0;
    }
    return (jlong)(intptr_t)m;
}

JNIEXPORT void JNICALL
Java_io_github_ashikmaybe_sohojkeyboard_latin_dictation_TinyAsrNative_freeModel(
        JNIEnv *env, jclass clazz, jlong model) {
    (void)env;
    (void)clazz;
    if (model != 0) {
        tinyasr_free((tinyasr_models *)(intptr_t)model);
    }
}

JNIEXPORT jlong JNICALL
Java_io_github_ashikmaybe_sohojkeyboard_latin_dictation_TinyAsrNative_createSession(
        JNIEnv *env, jclass clazz, jlong model, jstring jlang, jint beam) {
    const char *lang;
    char err[512];
    tinyasr_session *s;
    (void)clazz;
    err[0] = '\0';
    if (model == 0) return 0;
    lang = jstr_to_c(env, jlang, NULL, 0);
    s = tinyasr_session_new((const tinyasr_models *)(intptr_t)model, lang, NULL,
                            (uint32_t)beam, 0, err, sizeof(err));
    release_jstr(env, jlang, lang);
    return (jlong)(intptr_t)s;
}

JNIEXPORT jstring JNICALL
Java_io_github_ashikmaybe_sohojkeyboard_latin_dictation_TinyAsrNative_push(
        JNIEnv *env, jclass clazz, jlong session, jfloatArray samples, jint length) {
    jfloat *buf;
    const char *json;
    (void)clazz;
    if (session == 0 || samples == NULL || length <= 0) {
        return (*env)->NewStringUTF(env, "[]");
    }
    buf = (*env)->GetFloatArrayElements(env, samples, NULL);
    if (buf == NULL) {
        return (*env)->NewStringUTF(env, "[]");
    }
    json = tinyasr_session_push((tinyasr_session *)(intptr_t)session, (const float *)buf, (size_t)length);
    (*env)->ReleaseFloatArrayElements(env, samples, buf, JNI_ABORT);
    if (json == NULL) {
        return (*env)->NewStringUTF(env, "[]");
    }
    return (*env)->NewStringUTF(env, json);
}

JNIEXPORT jstring JNICALL
Java_io_github_ashikmaybe_sohojkeyboard_latin_dictation_TinyAsrNative_finish(
        JNIEnv *env, jclass clazz, jlong session) {
    const char *json;
    (void)clazz;
    if (session == 0) {
        return (*env)->NewStringUTF(env, "[]");
    }
    json = tinyasr_session_finish((tinyasr_session *)(intptr_t)session);
    if (json == NULL) {
        return (*env)->NewStringUTF(env, "[]");
    }
    return (*env)->NewStringUTF(env, json);
}

JNIEXPORT void JNICALL
Java_io_github_ashikmaybe_sohojkeyboard_latin_dictation_TinyAsrNative_freeSession(
        JNIEnv *env, jclass clazz, jlong session) {
    (void)env;
    (void)clazz;
    if (session != 0) {
        tinyasr_session_free((tinyasr_session *)(intptr_t)session);
    }
}
