#include "AudioEngine.h"
#include "AudioAnalyzer.h"

#include <jni.h>
#include <string>
#include <vector>

using lyricdaw::AudioEngine;

namespace {
std::string jstringToStdString(JNIEnv* env, jstring jstr) {
    if (!jstr) return {};
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return result;
}
} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeOpenStreams(JNIEnv*, jclass) {
    return AudioEngine::getInstance().openStreams() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeCloseStreams(JNIEnv*, jclass) {
    AudioEngine::getInstance().closeStreams();
}

JNIEXPORT jint JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeLoadTrack(
    JNIEnv* env,
    jclass,
    jstring wavPath,
    jlong offsetMs
) {
    const std::string path = jstringToStdString(env, wavPath);
    if (path.empty()) return -1;
    return static_cast<jint>(AudioEngine::getInstance().loadTrack(path, static_cast<int64_t>(offsetMs)));
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeUnloadTrack(JNIEnv*, jclass, jint handle) {
    AudioEngine::getInstance().unloadTrack(static_cast<int32_t>(handle));
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeClearTracks(JNIEnv*, jclass) {
    AudioEngine::getInstance().clearTracks();
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetTrackVolumeDb(
    JNIEnv*,
    jclass,
    jint handle,
    jfloat volumeDb
) {
    AudioEngine::getInstance().setTrackVolumeDb(static_cast<int32_t>(handle), static_cast<float>(volumeDb));
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetTrackPan(
    JNIEnv*,
    jclass,
    jint handle,
    jfloat pan
) {
    AudioEngine::getInstance().setTrackPan(static_cast<int32_t>(handle), static_cast<float>(pan));
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetTrackMute(
    JNIEnv*,
    jclass,
    jint handle,
    jboolean muted
) {
    AudioEngine::getInstance().setTrackMute(static_cast<int32_t>(handle), muted == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetTrackSolo(
    JNIEnv*,
    jclass,
    jint handle,
    jboolean solo
) {
    AudioEngine::getInstance().setTrackSolo(static_cast<int32_t>(handle), solo == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetTrackOffsetMs(
    JNIEnv*,
    jclass,
    jint handle,
    jlong offsetMs
) {
    AudioEngine::getInstance().setTrackOffsetMs(static_cast<int32_t>(handle), static_cast<int64_t>(offsetMs));
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetTrackNoiseReducer(
    JNIEnv*,
    jclass,
    jint handle,
    jboolean enabled,
    jfloat thresholdDb
) {
    AudioEngine::getInstance().setTrackNoiseReducer(
        static_cast<int32_t>(handle),
        enabled == JNI_TRUE,
        static_cast<float>(thresholdDb)
    );
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetTrackEq(
    JNIEnv*,
    jclass,
    jint handle,
    jfloat lowDb,
    jfloat midDb,
    jfloat highDb
) {
    AudioEngine::getInstance().setTrackEq(
        static_cast<int32_t>(handle),
        static_cast<float>(lowDb),
        static_cast<float>(midDb),
        static_cast<float>(highDb)
    );
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetTrackCompressor(
    JNIEnv*,
    jclass,
    jint handle,
    jboolean enabled,
    jfloat thresholdDb,
    jfloat ratio,
    jfloat attackMs,
    jfloat releaseMs,
    jfloat makeupDb
) {
    AudioEngine::getInstance().setTrackCompressor(
        static_cast<int32_t>(handle),
        enabled == JNI_TRUE,
        static_cast<float>(thresholdDb),
        static_cast<float>(ratio),
        static_cast<float>(attackMs),
        static_cast<float>(releaseMs),
        static_cast<float>(makeupDb)
    );
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetTrackReverb(
    JNIEnv*,
    jclass,
    jint handle,
    jboolean enabled,
    jfloat roomSize,
    jfloat damping,
    jfloat wet
) {
    AudioEngine::getInstance().setTrackReverb(
        static_cast<int32_t>(handle),
        enabled == JNI_TRUE,
        static_cast<float>(roomSize),
        static_cast<float>(damping),
        static_cast<float>(wet)
    );
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativePlay(JNIEnv*, jclass) {
    AudioEngine::getInstance().play();
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativePause(JNIEnv*, jclass) {
    AudioEngine::getInstance().pause();
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeStop(JNIEnv*, jclass) {
    AudioEngine::getInstance().stop();
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSeekToMs(JNIEnv*, jclass, jlong positionMs) {
    AudioEngine::getInstance().seekToMs(static_cast<int64_t>(positionMs));
}

JNIEXPORT jboolean JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeIsPlaying(JNIEnv*, jclass) {
    return AudioEngine::getInstance().isPlaying() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jlong JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeGetCurrentPositionMs(JNIEnv*, jclass) {
    return static_cast<jlong>(AudioEngine::getInstance().getCurrentPositionMs());
}

JNIEXPORT jint JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeGetPeakLevels(
    JNIEnv* env,
    jclass,
    jfloatArray outArray
) {
    if (!outArray) return 0;
    const jsize len = env->GetArrayLength(outArray);
    if (len <= 0) return 0;

    jfloat* buf = env->GetFloatArrayElements(outArray, nullptr);
    if (!buf) return 0;

    const int32_t written = AudioEngine::getInstance().getPeakLevels(buf, static_cast<int32_t>(len));
    env->ReleaseFloatArrayElements(outArray, buf, 0);
    return static_cast<jint>(written);
}

JNIEXPORT jboolean JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeStartRecording(
    JNIEnv* env,
    jclass,
    jstring outputPath
) {
    const std::string path = jstringToStdString(env, outputPath);
    if (path.empty()) return JNI_FALSE;
    return AudioEngine::getInstance().startRecording(path) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jlong JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeStopRecording(JNIEnv*, jclass) {
    return static_cast<jlong>(AudioEngine::getInstance().stopRecording());
}

JNIEXPORT jboolean JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeIsRecording(JNIEnv*, jclass) {
    return AudioEngine::getInstance().isRecording() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetLatencyCompensationMs(
    JNIEnv*,
    jclass,
    jint latencyMs
) {
    AudioEngine::getInstance().setLatencyCompensationMs(static_cast<int32_t>(latencyMs));
}

JNIEXPORT void JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeSetBluetoothLiveMode(
    JNIEnv*,
    jclass,
    jboolean enabled
) {
    AudioEngine::getInstance().setBluetoothLiveMode(enabled == JNI_TRUE);
}

JNIEXPORT jint JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeGetSampleRate(JNIEnv*, jclass) {
    return static_cast<jint>(AudioEngine::getInstance().getSampleRate());
}

JNIEXPORT jfloatArray JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeGetTrackWaveform(
    JNIEnv* env,
    jclass,
    jint handle,
    jint buckets
) {
    const std::vector<float> waveform = AudioEngine::getInstance().getTrackWaveform(
        static_cast<int32_t>(handle),
        static_cast<int32_t>(buckets)
    );
    jfloatArray result = env->NewFloatArray(static_cast<jsize>(waveform.size()));
    if (result && !waveform.empty()) {
        env->SetFloatArrayRegion(result, 0, static_cast<jsize>(waveform.size()), waveform.data());
    }
    return result;
}

JNIEXPORT jfloatArray JNICALL
Java_com_lyricdaw_core_audio_NativeAudioBridge_nativeAnalyzeAudioFile(
    JNIEnv* env,
    jclass,
    jstring wavPath
) {
    const std::string path = jstringToStdString(env, wavPath);
    if (path.empty()) {
        return env->NewFloatArray(0);
    }

    const lyricdaw::AnalysisResult res = lyricdaw::analyzeWavFile(path);
    if (!res.valid) {
        return env->NewFloatArray(0);
    }

    const jfloat values[5] = {
        static_cast<jfloat>(res.bpm),
        static_cast<jfloat>(res.keyIndex),
        res.isMinor ? 1.0f : 0.0f,
        static_cast<jfloat>(res.durationMs),
        static_cast<jfloat>(res.confidence)
    };
    jfloatArray out = env->NewFloatArray(5);
    if (out) {
        env->SetFloatArrayRegion(out, 0, 5, values);
    }
    return out;
}

} // extern "C"
