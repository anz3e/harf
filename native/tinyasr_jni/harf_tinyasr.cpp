// JNI over tinyasr's C API (native/tinyasr/include/tinyasr.h) for voice typing that writes while
// you speak. Every call comes from one dedicated thread, see TinyAsrEngine.kt.
#include <jni.h>
#include <sched.h>
#include <android/log.h>

#include <cstdio>
#include <cstring>
#include <vector>

#include "tinyasr.h"

#define LOG_TAG "HarfTinyAsr"

namespace {

// Keeps this thread, and the threads tinyasr starts from it, on the fastest cores. Steps wait for
// their slowest thread, so a little core in the mix slows everything down.
int pinToBigCores() {
    int cap[CPU_SETSIZE];
    int n = 0, max = 0, big = 0;
    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        snprintf(path, sizeof path, "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (f == nullptr) break;
        if (fscanf(f, "%d", &cap[n]) != 1) cap[n] = 0;
        fclose(f);
        if (cap[n] > max) max = cap[n];
    }
    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) {
        if (max > 0 && cap[i] * 10 >= max * 9) {
            CPU_SET(i, &set);
            big++;
        }
    }
    if (big > 0 && sched_setaffinity(0, sizeof set, &set) != 0) return 0;
    return big;
}

// The library's strings are standard UTF-8, which NewStringUTF does not take, so bytes go up.
jbyteArray bytes(JNIEnv *env, const char *s) {
    if (s == nullptr) return nullptr;
    auto n = static_cast<jsize>(strlen(s));
    jbyteArray out = env->NewByteArray(n);
    if (out != nullptr) env->SetByteArrayRegion(out, 0, n, reinterpret_cast<const jbyte *>(s));
    return out;
}

class Chars {
public:
    Chars(JNIEnv *env, jstring s) : env(env), s(s), c(env->GetStringUTFChars(s, nullptr)) {}
    ~Chars() { if (c != nullptr) env->ReleaseStringUTFChars(s, c); }
    Chars(const Chars &) = delete;
    Chars &operator=(const Chars &) = delete;
    const char *get() const { return c; }
private:
    JNIEnv *env;
    jstring s;
    const char *c;
};

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_org_futo_inputmethod_latin_tinyasr_TinyAsrNative_load(JNIEnv *env, jobject, jstring asr, jstring vad) {
    Chars asrPath(env, asr);
    Chars vadPath(env, vad);
    char err[512] = {0};
    tinyasr_models *m = tinyasr_load_file(asrPath.get(), vadPath.get(), err, sizeof err);
    if (m == nullptr) {
        __android_log_print(ANDROID_LOG_WARN, LOG_TAG, "Could not load the model: %s", err);
        return 0;
    }
    int big = pinToBigCores();
    tinyasr_set_threads(m, big > 4 ? 4 : (big > 0 ? big : 1));
    return reinterpret_cast<jlong>(m);
}

JNIEXPORT void JNICALL
Java_org_futo_inputmethod_latin_tinyasr_TinyAsrNative_free(JNIEnv *, jobject, jlong models) {
    tinyasr_free(reinterpret_cast<tinyasr_models *>(models));
}

JNIEXPORT jlong JNICALL
Java_org_futo_inputmethod_latin_tinyasr_TinyAsrNative_sessionNew(JNIEnv *env, jobject, jlong models, jstring lang) {
    Chars code(env, lang);
    char err[512] = {0};
    tinyasr_session *s = tinyasr_session_new(
            reinterpret_cast<tinyasr_models *>(models), code.get(), nullptr, 0, 0, err, sizeof err);
    if (s == nullptr) {
        __android_log_print(ANDROID_LOG_WARN, LOG_TAG, "Could not start recognition: %s", err);
    }
    return reinterpret_cast<jlong>(s);
}

JNIEXPORT jbyteArray JNICALL
Java_org_futo_inputmethod_latin_tinyasr_TinyAsrNative_push(JNIEnv *env, jobject, jlong session, jfloatArray pcm) {
    jsize n = env->GetArrayLength(pcm);
    std::vector<float> samples(static_cast<size_t>(n));
    env->GetFloatArrayRegion(pcm, 0, n, samples.data());
    return bytes(env, tinyasr_session_push(
            reinterpret_cast<tinyasr_session *>(session), samples.data(), samples.size()));
}

JNIEXPORT jbyteArray JNICALL
Java_org_futo_inputmethod_latin_tinyasr_TinyAsrNative_finish(JNIEnv *env, jobject, jlong session) {
    return bytes(env, tinyasr_session_finish(reinterpret_cast<tinyasr_session *>(session)));
}

JNIEXPORT void JNICALL
Java_org_futo_inputmethod_latin_tinyasr_TinyAsrNative_sessionFree(JNIEnv *, jobject, jlong session) {
    tinyasr_session_free(reinterpret_cast<tinyasr_session *>(session));
}

}  // extern "C"
