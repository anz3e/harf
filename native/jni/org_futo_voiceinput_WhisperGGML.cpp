#include <string>
#include <vector>
#include <map>
#include <algorithm>
#include <cmath>
#include <jni.h>
#include <bits/sysconf.h>
#include "ggml/whisper.h"
#include "defines.h"
#include "org_futo_voiceinput_WhisperGGML.h"
#include "jni_common.h"
#include "jni_utils.h"

struct WhisperModelState {
    JNIEnv *env;
    jobject partial_result_instance;
    jmethodID partial_result_method;
    int n_threads = 4;
    struct whisper_context *context = nullptr;

    std::vector<int> last_forbidden_languages;
    std::map<int, std::string> partial_results;

    volatile int cancel_flag = 0;
};

static jlong WhisperGGML_open(JNIEnv *env, jclass clazz, jstring model_dir) {
    std::string model_dir_str = jstring2string(env, model_dir);

    auto *state = new WhisperModelState();

    AKLOGI("Attempting to load model from file...");
    state->context = whisper_init_from_file_with_params(model_dir_str.c_str(), { .use_gpu = false });

    if(!state->context){
        AKLOGE("Failed to initialize whisper_context from path %s", model_dir_str.c_str());
        delete state;
        return 0L;
    }

    return reinterpret_cast<jlong>(state);
}

static jlong WhisperGGML_openFromBuffer(JNIEnv *env, jclass clazz, jobject buffer) {
    void* buffer_address = env->GetDirectBufferAddress(buffer);
    jlong buffer_capacity = env->GetDirectBufferCapacity(buffer);

    auto *state = new WhisperModelState();

    AKLOGI("Attempting to load model from buffer...");
    state->context = whisper_init_from_buffer_with_params(buffer_address, buffer_capacity, { .use_gpu = false });

    if(!state->context){
        AKLOGE("Failed to initialize whisper_context from direct buffer");
        delete state;
        return 0L;
    }

    return reinterpret_cast<jlong>(state);
}

// Number of threads to run a model with
static int get_num_threads() {
    long num_procs = sysconf(_SC_NPROCESSORS_ONLN);
    if(num_procs < 2 || num_procs > 16) num_procs = 6; // Make sure the number is sane
    return (int)num_procs;
}

// Returns the probability of each requested language, an empty array if the model couldn't tell,
// or null if cancelled.
static jfloatArray WhisperGGML_detectLanguages(JNIEnv *env, jobject instance, jlong handle, jfloatArray samples_array, jobjectArray languages) {
    auto *state = reinterpret_cast<WhisperModelState *>(handle);
    state->cancel_flag = 0;

    const jsize num_languages = env->GetArrayLength(languages);
    std::vector<jfloat> result;

    // Whisper only listens to the first 30 seconds. Under a fifth of a second there's nothing to hear.
    const int num_samples = std::min((int)env->GetArrayLength(samples_array), 16000 * 30);
    if(num_samples >= 3200 && whisper_is_multilingual(state->context)) {
        std::vector<float> samples(num_samples);
        env->GetFloatArrayRegion(samples_array, 0, num_samples, samples.data());

        const int num_threads = get_num_threads();
        const int audio_frames = (num_samples + 319) / 320;
        std::vector<float> probs(whisper_lang_max_id() + 1, 0.0f);

        // A window just past the end of the speech is several times faster than the full 30 s and
        // tells English and Urdu apart just as well.
        whisper_set_audio_ctx(state->context, std::max(160, std::min(1500, audio_frames + 32)));
        if(whisper_pcm_to_mel(state->context, samples.data(), num_samples, num_threads) == 0
                && whisper_lang_auto_detect(state->context, 0, num_threads, probs.data()) >= 0) {
            for (jsize i=0; i<num_languages; i++) {
                jstring jstr = static_cast<jstring>(env->GetObjectArrayElement(languages, i));
                const int id = whisper_lang_id(jstring2string(env, jstr).c_str());
                env->DeleteLocalRef(jstr);
                result.push_back(id >= 0 ? probs[id] : 0.0f);
            }
        }
    }

    if(state->cancel_flag) return nullptr;

    jfloatArray array = env->NewFloatArray((jsize)result.size());
    if(array && !result.empty()) env->SetFloatArrayRegion(array, 0, (jsize)result.size(), result.data());
    return array;
}

static jstring WhisperGGML_infer(JNIEnv *env, jobject instance, jlong handle, jfloatArray samples_array, jstring prompt, jobjectArray languages, jobjectArray bail_languages, jint decoding_mode, jboolean suppress_non_speech_tokens) {
    AKLOGI("Attempting to infer model...");

    auto *state = reinterpret_cast<WhisperModelState *>(handle);
    state->cancel_flag = 0;

    std::vector<int> allowed_languages;
    int num_languages = env->GetArrayLength(languages);
    for (int i=0; i<num_languages; i++) {
        jstring jstr = static_cast<jstring>(env->GetObjectArrayElement(languages, i));
        std::string str = jstring2string(env, jstr);

        allowed_languages.push_back(whisper_lang_id(str.c_str()));
    }


    std::vector<int> forbidden_languages;
    int num_bail_languages = env->GetArrayLength(bail_languages);
    for (int i=0; i<num_bail_languages; i++) {
        jstring jstr = static_cast<jstring>(env->GetObjectArrayElement(bail_languages, i));
        std::string str = jstring2string(env, jstr);

        forbidden_languages.push_back(whisper_lang_id(str.c_str()));
    }

    state->last_forbidden_languages = forbidden_languages;

    size_t num_samples = env->GetArrayLength(samples_array);
    jfloat *samples = env->GetFloatArrayElements(samples_array, nullptr);

    whisper_full_params wparams = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    wparams.print_progress = false;
    wparams.print_realtime = false;
    wparams.print_special = false;
    wparams.print_timestamps = false;
    wparams.max_tokens = 256;
    wparams.n_threads = get_num_threads();

    // A short audio window is only safe with models trained for it (FUTO's ACFT models). Urdu
    // fine-tunes are not, and repeat the whole sentence, so give Urdu a wider window.
    const bool is_urdu = std::find(allowed_languages.begin(), allowed_languages.end(),
                                   whisper_lang_id("ur")) != allowed_languages.end();
    const int audio_frames = (int)ceil((double)num_samples / (double)(320.0));
    wparams.audio_ctx = is_urdu ? std::max(768, std::min(1500, audio_frames + 256))
                                : std::max(160, std::min(1500, audio_frames + 32));
    wparams.temperature_inc = 0.0f;

    // Replicates old tflite behavior
    if(decoding_mode == 0) {
        wparams.strategy = WHISPER_SAMPLING_GREEDY;
        wparams.greedy.best_of = 1;
    } else {
        wparams.strategy = WHISPER_SAMPLING_BEAM_SEARCH;
        wparams.beam_search.beam_size = decoding_mode;
        wparams.greedy.best_of = decoding_mode;
    }


    wparams.suppress_blank = false;
    wparams.suppress_non_speech_tokens = (suppress_non_speech_tokens == JNI_TRUE);
    wparams.no_timestamps = num_samples < 16000 * 25;

    if(allowed_languages.size() == 0) {
        wparams.language = nullptr;
    }else if(allowed_languages.size() == 1) {
        wparams.language = whisper_lang_str(allowed_languages[0]);
    }else{
        wparams.language = nullptr;
        wparams.allowed_langs = allowed_languages.data();
        wparams.allowed_langs_size = allowed_languages.size();
    }

    std::string prompt_str = jstring2string(env, prompt);
    wparams.initial_prompt = prompt_str.c_str();
    AKLOGI("Initial prompt size: %d", prompt_str.size());

    state->env = env;
    state->partial_result_instance = instance;
    state->partial_result_method = env->GetMethodID(
            env->GetObjectClass(instance),
            "invokePartialResult",
            "(Ljava/lang/String;)V");

    wparams.partial_text_callback_user_data = state;
    wparams.partial_text_callback = [](struct whisper_context * ctx, struct whisper_state * state, const whisper_token_data *tokens, size_t n_tokens, void * user_data) {
        std::string partial;

        //AKLOGI(" -- - - - - -- ");
        for(size_t i=0; i < n_tokens; i++) {
            bool skipping = false;
            if(tokens[i].id == whisper_token_beg(ctx) ||
               tokens[i].id == whisper_token_eot(ctx) ||
               tokens[i].id == whisper_token_nosp(ctx) ||
               tokens[i].id == whisper_token_not(ctx) ||
               tokens[i].id == whisper_token_prev(ctx) ||
               tokens[i].id == whisper_token_solm(ctx) ||
               tokens[i].id == whisper_token_sot(ctx) ||
               tokens[i].id == whisper_token_transcribe(ctx) ||
               tokens[i].id == whisper_token_translate(ctx)) skipping = true;

            // Skip timestamp token
            if(tokens[i].id >= whisper_token_beg(ctx)
                    && tokens[i].id <= whisper_token_beg(ctx)+1500) {
                skipping = true;
            }

            //AKLOGI("[%d] %d: %d (%s) %c", whisper_full_n_segments_from_state(state), i, tokens[i].id, whisper_token_to_str(ctx, tokens[i].id), skipping ? '>' : ' ');

            if(skipping) continue;
            partial += whisper_token_to_str(ctx, tokens[i].id);
        }

        auto *wstate = reinterpret_cast<WhisperModelState *>(user_data);
        wstate->partial_results[whisper_full_n_segments_from_state(state)] = partial;

        // Add previous segment partials
        std::string final_partial;
        for(int i=0; i<whisper_full_n_segments_from_state(state); i++) {
            if(wstate->partial_results.count(i))
                final_partial.append(wstate->partial_results[i]);
        }

        final_partial.append(partial);

        jstring pjstr = string2jstring(wstate->env, final_partial.c_str());
        wstate->env->CallVoidMethod(wstate->partial_result_instance, wstate->partial_result_method, pjstr);
        wstate->env->DeleteLocalRef(pjstr);
    };

    wparams.abort_callback_user_data = state;
    wparams.abort_callback = [](void * user_data) -> bool {
        auto *wstate = reinterpret_cast<WhisperModelState *>(user_data);

        if(std::find(wstate->last_forbidden_languages.begin(),
                     wstate->last_forbidden_languages.end(),
                     whisper_full_lang_id(wstate->context)) != wstate->last_forbidden_languages.end()) {
            return true;
        }

        if(wstate->cancel_flag) {
            AKLOGI("cancel flag set! Aborting...");
            return true;
        }

        return false;
    };

    AKLOGI("Calling whisper_full");
    int res = whisper_full(state->context, wparams, samples, (int)num_samples);
    if(res != 0) {
        AKLOGE("WhisperGGML whisper_full failed with non-zero code %d", res);
    }
    AKLOGI("whisper_full finished");
    env->ReleaseFloatArrayElements(samples_array, samples, JNI_ABORT);

    whisper_print_timings(state->context);

    std::string output = "";
    const int n_segments = whisper_full_n_segments(state->context);

    for (int i = 0; i < n_segments; i++) {
        auto seg = std::string(whisper_full_get_segment_text(state->context, i));
        if(seg == " you" && i == n_segments - 1) continue;
        output.append(seg);

        //AKLOGI("Final segment [%d]: %s", i, seg.c_str());
    }

    if(std::find(forbidden_languages.begin(),
                 forbidden_languages.end(),
                 whisper_full_lang_id(state->context)) != forbidden_languages.end()) {
        output = "<>CANCELLED<> lang=" + std::string(whisper_lang_str(whisper_full_lang_id(state->context)));
    }

    if(state->cancel_flag) {
        output = "<>CANCELLED<> flag";
    }

    jstring jstr = string2jstring(env, output.c_str());
    return jstr;
}

// Average log probability of the tokens in the last result: near 0 when the model was sure of what
// it heard, lower the more it was guessing.
static jfloat WhisperGGML_getConfidence(JNIEnv *env, jclass clazz, jlong handle) {
    auto *state = reinterpret_cast<WhisperModelState *>(handle);

    double sum = 0.0;
    int count = 0;
    const int n_segments = whisper_full_n_segments(state->context);
    for (int i = 0; i < n_segments; i++) {
        const int n_tokens = whisper_full_n_tokens(state->context, i);
        for (int j = 0; j < n_tokens; j++) {
            sum += log(std::max(1e-9f, whisper_full_get_token_p(state->context, i, j)));
            count++;
        }
    }

    return count > 0 ? (jfloat)(sum / count) : -9.0f;
}

static void WhisperGGML_close(JNIEnv *env, jclass clazz, jlong handle) {
    auto *state = reinterpret_cast<WhisperModelState *>(handle);
    if(!state) return;

    whisper_free(state->context);

    delete state;
}

static void WhisperGGML_cancel(JNIEnv *env, jclass clazz, jlong handle) {
    auto *state = reinterpret_cast<WhisperModelState *>(handle);
    state->cancel_flag = 1;
}


static const JNINativeMethod sMethods[] = {
        {
                const_cast<char *>("openNative"),
                const_cast<char *>("(Ljava/lang/String;)J"),
                reinterpret_cast<void *>(WhisperGGML_open)
        },
        {
                const_cast<char *>("openFromBufferNative"),
                const_cast<char *>("(Ljava/nio/Buffer;)J"),
                reinterpret_cast<void *>(WhisperGGML_openFromBuffer)
        },
        {
                const_cast<char *>("inferNative"),
                const_cast<char *>("(J[FLjava/lang/String;[Ljava/lang/String;[Ljava/lang/String;IZ)Ljava/lang/String;"),
                reinterpret_cast<void *>(WhisperGGML_infer)
        },
        {
                const_cast<char *>("detectLanguagesNative"),
                const_cast<char *>("(J[F[Ljava/lang/String;)[F"),
                reinterpret_cast<void *>(WhisperGGML_detectLanguages)
        },
        {
                const_cast<char *>("getConfidenceNative"),
                const_cast<char *>("(J)F"),
                reinterpret_cast<void *>(WhisperGGML_getConfidence)
        },
        {
                const_cast<char *>("cancelNative"),
                const_cast<char *>("(J)V"),
                reinterpret_cast<void *>(WhisperGGML_cancel)
        },
        {
                const_cast<char *>("closeNative"),
                const_cast<char *>("(J)V"),
                reinterpret_cast<void *>(WhisperGGML_close)
        }
};

namespace voiceinput {
    int register_WhisperGGML(JNIEnv *env) {
        const char *const kClassPathName = "org/futo/voiceinput/shared/ggml/WhisperGGML";
        return latinime::registerNativeMethods(env, kClassPathName, sMethods, NELEMS(sMethods));
    }
}