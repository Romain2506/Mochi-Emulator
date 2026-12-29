/**
 * Gambatte JNI Wrapper for Mochi Emulator
 * Provides Java/Kotlin interface to Gambatte Game Boy/Game Boy Color core
 */

#include <jni.h>
#include <android/log.h>
#include <android/asset_manager.h>
#include <android/asset_manager_jni.h>
#include <string>
#include <vector>
#include <memory>
#include <mutex>
#include <cstdint>
#include <cstring>

#include "gambatte.h"

#define LOG_TAG "GambatteJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

// Input mapping for Game Boy buttons
enum GBButtons {
    BTN_A = 0x01,
    BTN_B = 0x02,
    BTN_SELECT = 0x04,
    BTN_START = 0x08,
    BTN_RIGHT = 0x10,
    BTN_LEFT = 0x20,
    BTN_UP = 0x40,
    BTN_DOWN = 0x80,
};

// Custom InputGetter for JNI
class JNIInputGetter : public gambatte::InputGetter {
public:
    JNIInputGetter() : buttons_(0) {}

    virtual unsigned operator()() override {
        return buttons_;
    }

    void setButtons(uint32_t buttons) {
        buttons_ = buttons;
    }

private:
    uint32_t buttons_;
};

// Wrapper class
class GambatteCore {
public:
    GambatteCore() : gb_(nullptr), inputGetter_(nullptr), running_(false), paused_(false) {}

    ~GambatteCore() {
        cleanup();
    }

    bool initialize(JNIEnv* env, jobject assetManager) {
        assetManager_ = AAssetManager_fromJava(env, assetManager);
        inputGetter_ = new JNIInputGetter();
        gb_ = new gambatte::GB();
        gb_->setInputGetter(inputGetter_);
        return true;
    }

    bool loadGame(const std::string& path) {
        if (!gb_) return false;

        // Read ROM file using Android AssetManager or direct file access
        AAsset* asset = AAssetManager_open(assetManager_, path.c_str(), AASSET_MODE_BUFFER);
        if (!asset) {
            // Try as regular file
            FILE* file = fopen(path.c_str(), "rb");
            if (!file) return false;
            fseek(file, 0, SEEK_END);
            long size = ftell(file);
            fseek(file, 0, SEEK_SET);
            std::vector<uint8_t> buffer(size);
            fread(buffer.data(), 1, size, file);
            fclose(file);

            int result = gb_->load(buffer.data(), buffer.size());
            return result == 0;
        }

        off_t size = AAsset_getLength(asset);
        const void* buffer = AAsset_getBuffer(asset);
        int result = gb_->load(buffer, static_cast<unsigned>(size));
        AAsset_close(asset);
        return result == 0;
    }

    bool loadGameFromMemory(const uint8_t* data, size_t size) {
        if (!gb_) return false;
        if (size < 0x150 || size > 8388608) return false;
        int result = gb_->load(data, static_cast<unsigned>(size));
        if (result == 0) palette(*gb_);
        return result == 0;
    }

    void start() {
        running_ = true;
        paused_ = false;
    }

    void pause() {
        paused_ = true;
    }

    void resume() {
        paused_ = false;
    }

    void stop() {
        running_ = false;
        paused_ = false;
    }

    bool saveState(int slot, std::vector<uint8_t>& outData) {
        if (!gb_ || !gb_->isLoaded()) return false;

        size_t stateSize = gb_->stateSize();
        outData.resize(stateSize);
        gb_->saveState(outData.data());
        return true;
    }

    bool loadState(int slot, const std::vector<uint8_t>& data) {
        if (!gb_ || !gb_->isLoaded()) return false;
        return gb_->loadState(data.data(), data.size());
    }

    bool saveRam(std::vector<uint8_t>& outData) {
        if (!gb_ || !gb_->isLoaded()) return false;

        void* saveData = gb_->savedata_ptr();
        unsigned saveSize = gb_->savedata_size();
        if (saveData && saveSize > 0) {
            outData.assign(static_cast<uint8_t*>(saveData), static_cast<uint8_t*>(saveData) + saveSize);
            return true;
        }
        return false;
    }

    bool loadRam(const std::vector<uint8_t>& data) {
        if (!gb_ || !gb_->isLoaded()) return false;
        if (!gb_ || !gb_->isLoaded() || !gb_->savedata_ptr() || data.size() != gb_->savedata_size()) return false;
        memcpy(gb_->savedata_ptr(), data.data(), data.size());
        return true;
    }

    void setInput(int player, uint32_t buttons) {
        if (inputGetter_ && player == 0) {
            // Map Android input to GB buttons
            uint32_t gbButtons = 0;
            if (buttons & (1 << 0)) gbButtons |= BTN_A;       // A
            if (buttons & (1 << 1)) gbButtons |= BTN_B;       // B
            if (buttons & (1 << 2)) gbButtons |= BTN_SELECT;  // Select
            if (buttons & (1 << 3)) gbButtons |= BTN_START;   // Start
            if (buttons & (1 << 4)) gbButtons |= BTN_RIGHT;   // Right
            if (buttons & (1 << 5)) gbButtons |= BTN_LEFT;    // Left
            if (buttons & (1 << 6)) gbButtons |= BTN_UP;      // Up
            if (buttons & (1 << 7)) gbButtons |= BTN_DOWN;    // Down
            inputGetter_->setButtons(gbButtons);
        }
    }

    void setCoreOption(const std::string& key, const std::string& value) {
        if (!gb_) return;

        if (key == "color_correction") {
            gb_->setColorCorrection(value == "true");
        } else if (key == "color_correction_mode") {
            gb_->setColorCorrectionMode(std::stoi(value));
        } else if (key == "dark_filter") {
            gb_->setDarkFilterLevel(std::stoi(value));
        } else if (key == "game_genie") {
            gb_->setGameGenie(value);
        } else if (key == "game_shark") {
            gb_->setGameShark(value);
        } else if (key == "clear_cheats") {
            gb_->clearCheats();
        } else if (key == "force_dmg") {
            // Would need to reload ROM with flag
        } else if (key == "gba_cgb") {
            // Would need to reload ROM with flag
        }
    }

    std::string getCoreOption(const std::string& key) {
        // Return current option values
        return "";
    }

    void reset() {
        if (gb_) gb_->reset();
    }

    void hardReset() {
        if (gb_) gb_->reset();
    }

    void takeScreenshot(std::vector<uint8_t>& outData) {
        // Screenshot would be taken from the video buffer during rendering
    }

    void setFastForward(bool enabled, float speed) {
        // Fast forward would be implemented by running multiple frames per render
    }

    void setRewind(bool enabled) {
        // Rewind would need save state history buffer
    }

    void rewindStep() {
        // Step back using saved states
    }

    // Each endpoint represents the serial port of one cartridge. Both CPUs
    // advance in small alternating slices on the same emulation thread.
    struct Remote : gambatte::SerialIO {
        JNIEnv* env = nullptr;
        jobject stream = nullptr;
        jmethodID sendWord = nullptr, pollWord = nullptr;
        bool check(unsigned char out, unsigned char& in, bool& fast) override {
            if (!stream) return false;
            jint result = env->CallIntMethod(stream, pollWord, static_cast<jint>(out));
            if (env->ExceptionCheck() || result < 0) return false;
            in = result & 255;
            fast = (result & 256) != 0;
            return true;
        }
        unsigned char send(unsigned char out, bool fast) override {
            if (!stream) return 255;
            jint result = env->CallIntMethod(stream, sendWord, static_cast<jint>(out | (fast ? 256 : 0)));
            return env->ExceptionCheck() ? 255 : result & 255;
        }
    } remote;

    bool attach(JNIEnv* env, jobject stream) {
        if (!isGameLoaded() || second || !stream) return false;
        if (!remote.sendWord) {
            auto type = env->GetObjectClass(stream);
            remote.sendWord = env->GetMethodID(type, "exchange", "(I)I");
            remote.pollWord = env->GetMethodID(type, "answer", "(I)I");
            if (!remote.sendWord || !remote.pollWord) return false;
            gb_->setSerialIO(&remote);
        }
        remote.env = env;
        remote.stream = stream;
        return true;
    }

    struct Port : gambatte::SerialIO {
        Port* peer = nullptr;
        bool ready = false, pending = false, fast = false;
        unsigned char outgoing = 255, incoming = 255;
        bool check(unsigned char out, unsigned char& in, bool& fastCgb) override {
            ready = true;
            outgoing = out;
            if (!pending) return false;
            in = incoming;
            fastCgb = fast;
            ready = pending = false;
            return true;
        }
        unsigned char send(unsigned char data, bool fastCgb) override {
            if (!peer || !peer->ready || peer->pending) return 255;
            peer->incoming = data;
            peer->pending = true;
            peer->fast = fastCgb;
            return peer->outgoing;
        }
    };
    Port ports[2];
    JNIInputGetter secondPad;
    std::unique_ptr<gambatte::GB> second;
    uint16_t screen[2][160 * 144] = {};
    gambatte::uint_least32_t sound[4200] = {};
    int left = 0, right = 0, phase = 0;

    static void palette(gambatte::GB& gb) {
        for (int p = 0; p < 3; p++) {
            for (int i = 0; i < 4; i++) {
                unsigned lum = (3 - i) * 31 / 3;
                gb.setDmgPaletteColor(p, i, gb.gbcToRgb32(lum * 0x421));
            }
        }
    }

    bool link(const uint8_t* data, int length) {
        if (!isGameLoaded() || length < 0x150 || length > 8388608) return false;
        second = std::make_unique<gambatte::GB>();
        second->setInputGetter(&secondPad);
        if (second->load(data, length) != 0) { second.reset(); return false; }
        palette(*second);
        ports[0].peer = &ports[1];
        ports[1].peer = &ports[0];
        gb_->setSerialIO(&ports[0]);
        second->setSerialIO(&ports[1]);
        return true;
    }

    int step(uint16_t* video, int16_t* pcm, int keys, int keys2) {
        if (!isGameLoaded()) return -1;
        inputGetter_->setButtons(keys);
        secondPad.setButtons(keys2);
        unsigned elapsed[2] = {};
        bool done[2] = {false, !second};
        int frames = 0;
        // Gambatte generates stereo at 2^21 Hz. Integrate 64 samples per
        // output pair and retain the fractional group across video frames.
        for (int guard = 0; guard < 1400 && !(done[0] && done[1]); ++guard) {
            int i = done[0] || (!done[1] && elapsed[1] < elapsed[0]) ? 1 : 0;
            unsigned samples = second ? 96 : 2064;
            auto& gb = i ? *second : *gb_;
            long frame = gb.runFor(screen[i], 160, sound, 4200, samples);
            if (samples > 4200) return -1;
            elapsed[i] += samples;
            if (!i && pcm) {
                for (unsigned j = 0; j < samples; j++) {
                    left += static_cast<int16_t>(sound[j]);
                    right += static_cast<int16_t>(sound[j] >> 16);
                    if (++phase == 64) {
                        if (frames >= 1024) return -1;
                        pcm[frames*2] = left / 64;
                        pcm[frames*2+1] = right / 64;
                        ++frames;
                        left = right = phase = 0;
                    }
                }
            }
            done[i] = frame >= 0 || elapsed[i] >= 37000;
        }
        if (!done[0] || !done[1]) return -1;
        memcpy(video, screen, sizeof(screen[0]) * (second ? 2 : 1));
        return frames;
    }

    void getFrame(uint8_t* buffer, int width, int height) {
        if (!isGameLoaded() || width != 160 || height != 144) return;
        uint16_t pixels[160 * 144 * 2];
        step(pixels, nullptr, (*inputGetter_)(), secondPad());
        for (int i = 0; i < 160 * 144; ++i) {
            const uint16_t v = pixels[i];
            buffer[4*i] = (v >> 11) * 255 / 31;
            buffer[4*i+1] = ((v >> 5) & 63) * 255 / 63;
            buffer[4*i+2] = (v & 31) * 255 / 31;
            buffer[4*i+3] = 255;
        }
    }

    void setCheats(const std::vector<std::pair<std::string, std::string>>& cheats) {
        if (!gb_) return;
        std::string codes;
        for (const auto& cheat : cheats) {
            if (!codes.empty()) codes += ";";
            codes += cheat.first;
        }
        gb_->setGameShark(codes); // Or Game Genie depending on format
    }

    bool isRunning() const { return running_; }
    bool isPaused() const { return paused_; }
    bool isGameLoaded() const { return gb_ && gb_->isLoaded(); }

    void cleanup() {
        delete gb_;
        gb_ = nullptr;
        delete inputGetter_;
        inputGetter_ = nullptr;
        running_ = false;
        paused_ = false;
    }

    bool isCGB() const { return gb_ && gb_->isCgb(); }

private:
    gambatte::GB* gb_;
    JNIInputGetter* inputGetter_;
    AAssetManager* assetManager_ = nullptr;
    bool running_;
    bool paused_;
    std::mutex mutex_;
};

// Global core instance (in practice, use proper instance management)
static std::unique_ptr<GambatteCore> g_core;
static std::mutex g_core_mutex;

static GambatteCore* getCore() {
    std::lock_guard<std::mutex> lock(g_core_mutex);
    if (!g_core) {
        g_core = std::make_unique<GambatteCore>();
    }
    return g_core.get();
}

static void releaseCore() {
    std::lock_guard<std::mutex> lock(g_core_mutex);
    g_core.reset();
}

// JNI Functions
extern "C" {
JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativePeerSave(
    JNIEnv* env, jobject thiz) {
    auto& gb = getCore()->second;
    if (!gb || !gb->savedata_ptr() || !gb->savedata_size()) return nullptr;
    auto bytes = env->NewByteArray(gb->savedata_size());
    if (bytes) env->SetByteArrayRegion(bytes, 0, gb->savedata_size(), static_cast<jbyte*>(gb->savedata_ptr()));
    return bytes;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativePeerLoad(
    JNIEnv* env, jobject thiz, jbyteArray bytes) {
    auto& gb = getCore()->second;
    if (!gb || !gb->savedata_ptr() || gb->savedata_size() != env->GetArrayLength(bytes)) return JNI_FALSE;
    env->GetByteArrayRegion(bytes, 0, gb->savedata_size(), static_cast<jbyte*>(gb->savedata_ptr()));
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeLink(
    JNIEnv* env, jobject thiz, jbyteArray rom) {
    auto size = env->GetArrayLength(rom);
    auto bytes = env->GetByteArrayElements(rom, nullptr);
    if (!bytes) return JNI_FALSE;
    bool ok = getCore()->link(reinterpret_cast<uint8_t*>(bytes), size);
    env->ReleaseByteArrayElements(rom, bytes, JNI_ABORT);
    return ok;
}

JNIEXPORT jint JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeStep(
    JNIEnv* env, jobject thiz, jobject screen, jobject audio, jint keys, jint keys2) {
    if (env->GetDirectBufferCapacity(screen) < 160*144*4 ||
        env->GetDirectBufferCapacity(audio) < 4096) return -1;
    return getCore()->step(static_cast<uint16_t*>(env->GetDirectBufferAddress(screen)),
        static_cast<int16_t*>(env->GetDirectBufferAddress(audio)), keys, keys2);
}



JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeInitialize(
    JNIEnv* env, jobject thiz, jobject assetManager) {

    GambatteCore* core = getCore();
    return core->initialize(env, assetManager) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeLoadGame(
    JNIEnv* env, jobject thiz, jstring path) {

    GambatteCore* core = getCore();
    const char* pathStr = env->GetStringUTFChars(path, nullptr);
    bool result = core->loadGame(pathStr);
    env->ReleaseStringUTFChars(path, pathStr);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeLoadGameFromBytes(
    JNIEnv* env, jobject thiz, jbyteArray data, jstring fileName) {

    GambatteCore* core = getCore();
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);

    bool result = core->loadGameFromMemory(reinterpret_cast<const uint8_t*>(bytes), size);

    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeStart(
    JNIEnv* env, jobject thiz) {
    GambatteCore* core = getCore();
    core->start();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativePause(
    JNIEnv* env, jobject thiz) {
    GambatteCore* core = getCore();
    core->pause();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeResume(
    JNIEnv* env, jobject thiz) {
    GambatteCore* core = getCore();
    core->resume();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeStop(
    JNIEnv* env, jobject thiz) {
    GambatteCore* core = getCore();
    core->stop();
}

JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeSaveState(
    JNIEnv* env, jobject thiz, jint slot) {

    GambatteCore* core = getCore();
    std::vector<uint8_t> data;
    if (core->saveState(slot, data)) {
        jbyteArray result = env->NewByteArray(data.size());
        env->SetByteArrayRegion(result, 0, data.size(), reinterpret_cast<jbyte*>(data.data()));
        return result;
    }
    return nullptr;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeLoadState(
    JNIEnv* env, jobject thiz, jint slot, jbyteArray data) {

    GambatteCore* core = getCore();
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);

    std::vector<uint8_t> stateData(bytes, bytes + size);
    bool result = core->loadState(slot, stateData);

    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeSaveRam(
    JNIEnv* env, jobject thiz) {

    GambatteCore* core = getCore();
    std::vector<uint8_t> data;
    if (core->saveRam(data)) {
        jbyteArray result = env->NewByteArray(data.size());
        env->SetByteArrayRegion(result, 0, data.size(), reinterpret_cast<jbyte*>(data.data()));
        return result;
    }
    return nullptr;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeLoadRam(
    JNIEnv* env, jobject thiz, jbyteArray data) {

    GambatteCore* core = getCore();
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);

    std::vector<uint8_t> ramData(bytes, bytes + size);
    bool result = core->loadRam(ramData);

    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeSetInput(
    JNIEnv* env, jobject thiz, jint player, jint buttons) {

    GambatteCore* core = getCore();
    core->setInput(player, static_cast<uint32_t>(buttons));
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeSetCoreOption(
    JNIEnv* env, jobject thiz, jstring key, jstring value) {

    GambatteCore* core = getCore();
    const char* keyStr = env->GetStringUTFChars(key, nullptr);
    const char* valueStr = env->GetStringUTFChars(value, nullptr);

    core->setCoreOption(keyStr, valueStr);

    env->ReleaseStringUTFChars(key, keyStr);
    env->ReleaseStringUTFChars(value, valueStr);
}

JNIEXPORT jstring JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeGetCoreOption(
    JNIEnv* env, jobject thiz, jstring key) {

    GambatteCore* core = getCore();
    const char* keyStr = env->GetStringUTFChars(key, nullptr);
    std::string value = core->getCoreOption(keyStr);
    env->ReleaseStringUTFChars(key, keyStr);

    return env->NewStringUTF(value.c_str());
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeReset(
    JNIEnv* env, jobject thiz) {
    GambatteCore* core = getCore();
    core->reset();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeHardReset(
    JNIEnv* env, jobject thiz) {
    GambatteCore* core = getCore();
    core->hardReset();
}

JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeTakeScreenshot(
    JNIEnv* env, jobject thiz) {

    GambatteCore* core = getCore();
    std::vector<uint8_t> data;
    core->takeScreenshot(data);

    if (!data.empty()) {
        jbyteArray result = env->NewByteArray(data.size());
        env->SetByteArrayRegion(result, 0, data.size(), reinterpret_cast<jbyte*>(data.data()));
        return result;
    }
    return nullptr;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeSetFastForward(
    JNIEnv* env, jobject thiz, jboolean enabled, jfloat speed) {

    GambatteCore* core = getCore();
    core->setFastForward(enabled == JNI_TRUE, speed);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeSetRewind(
    JNIEnv* env, jobject thiz, jboolean enabled) {

    GambatteCore* core = getCore();
    core->setRewind(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeRewindStep(
    JNIEnv* env, jobject thiz) {

    GambatteCore* core = getCore();
    core->rewindStep();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeGetFrame(
    JNIEnv* env, jobject thiz, jobject buffer, jint width, jint height) {

    GambatteCore* core = getCore();
    uint8_t* pixels = static_cast<uint8_t*>(env->GetDirectBufferAddress(buffer));
    if (pixels && env->GetDirectBufferCapacity(buffer) >= 160*144*4) {
        core->getFrame(pixels, width, height);
    }
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeSetCheats(
    JNIEnv* env, jobject thiz, jobjectArray codes, jobjectArray descriptions, jbooleanArray enabled) {

    GambatteCore* core = getCore();

    const jsize count = env->GetArrayLength(codes);
    if (env->GetArrayLength(descriptions) != count || env->GetArrayLength(enabled) != count) {
        env->ThrowNew(env->FindClass("java/lang/IllegalArgumentException"), "Mismatched cheat arrays");
        return;
    }
    std::vector<jboolean> flags(count);
    if (count > 0) env->GetBooleanArrayRegion(enabled, 0, count, flags.data());
    if (env->ExceptionCheck()) return;
    std::vector<std::pair<std::string, std::string>> cheats;

    for (jsize i = 0; i < count; i++) {
        if (!flags[i]) continue;
        jstring codeStr = static_cast<jstring>(env->GetObjectArrayElement(codes, i));
        jstring descStr = static_cast<jstring>(env->GetObjectArrayElement(descriptions, i));

        const char* code = env->GetStringUTFChars(codeStr, nullptr);
        const char* desc = env->GetStringUTFChars(descStr, nullptr);

        cheats.emplace_back(code, desc);

        env->ReleaseStringUTFChars(codeStr, code);
        env->ReleaseStringUTFChars(descStr, desc);
        env->DeleteLocalRef(codeStr);
        env->DeleteLocalRef(descStr);
    }

    core->setCheats(cheats);
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeIsRunning(
    JNIEnv* env, jobject thiz) {
    GambatteCore* core = getCore();
    return core->isRunning() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeIsGameLoaded(
    JNIEnv* env, jobject thiz) {
    GambatteCore* core = getCore();
    return core->isGameLoaded() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeRelease(
    JNIEnv* env, jobject thiz) {
    GambatteCore* core = getCore();
    core->cleanup();
    releaseCore();
}

JNIEXPORT jint JNICALL
Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeCableStep(
    JNIEnv* env, jobject thiz, jobject screen, jobject audio, jint keys, jobject cable) {
    auto* core = getCore();
    if (!core->attach(env, cable)) return -1;
    auto frames = Java_com_mochi_emulator_emulation_gambatte_GambatteCore_nativeStep(
        env, thiz, screen, audio, keys, 0);
    core->remote.stream = nullptr;
    core->remote.env = nullptr;
    return frames;
}

} // extern "C"
