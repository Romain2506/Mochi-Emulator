/**
 * mGBA JNI Wrapper for Mochi Emulator
 * Provides Java/Kotlin interface to mGBA Game Boy Advance core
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
#include <cstdio>
#include <algorithm>

// mGBA core includes
extern "C" {
#include <mgba/core/core.h>
#include <mgba/core/blip_buf.h>
#include <mgba/core/interface.h>
#include <mgba/core/cheats.h>
#include <mgba/core/config.h>
#include <mgba/core/serialize.h>
#include <mgba-util/vfs.h>
}

#define LOG_TAG "MgbaJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

// Cheat action types (match mgba's cheat.h)
#ifndef CHEAT_ACTION_REPLAY
#define CHEAT_ACTION_REPLAY 0
#endif

// Input mapping for GBA buttons (matches mGBA's mCoreKey enum)
enum GBAButtons {
    BTN_A = 0x0001,
    BTN_B = 0x0002,
    BTN_SELECT = 0x0004,
    BTN_START = 0x0008,
    BTN_RIGHT = 0x0010,
    BTN_LEFT = 0x0020,
    BTN_UP = 0x0040,
    BTN_DOWN = 0x0080,
    BTN_R = 0x0100,
    BTN_L = 0x0200,
};

extern "C" bool beginCableFrame(mCore*, JNIEnv*, jobject, bool);
extern "C" void endCableFrame();

// Wrapper class
class MgbaCore {
public:
    MgbaCore() : core_(nullptr), running_(false), paused_(false), fastForward_(false), fastForwardSpeed_(1.0f) {}

    ~MgbaCore() {
        cleanup();
    }

    bool initialize(JNIEnv* env, jobject assetManager) {
        assetManager_ = AAssetManager_fromJava(env, assetManager);
        return selectConsole(0);
    }

    bool selectConsole(int type) {
        if (type < 0 || type > 2 || running_) return false;
        const auto platform = type == 0 ? mPLATFORM_GBA : mPLATFORM_GB;
        if (core_ && core_->platform(core_) == platform) return true;
        cleanup();
        core_ = mCoreCreate(platform);
        if (!core_) return false;
        if (!core_->init(core_)) { free(core_); core_ = nullptr; return false; }
        mCoreInitConfig(core_, "android");
        mCoreConfigSetDefaultIntValue(&core_->config, "volume", 0x100);
        mCoreConfigSetDefaultIntValue(&core_->config, "skipBios", 1);
        mCoreConfigSetDefaultIntValue(&core_->config, "useBios", 0);
        mCoreConfigSetDefaultIntValue(&core_->config, "sgb.borders", 0);
        mCoreLoadForeignConfig(core_, &core_->config);
        const bool gb = platform == mPLATFORM_GB;
        videoBuffer_.resize(gb ? 160 * 144 : 240 * 160);
        core_->setVideoBuffer(core_, videoBuffer_.data(), gb ? 160 : 240);
        return true;
    }

    bool loadGame(const std::string& path) {
        if (!core_ || !mCoreLoadFile(core_, path.c_str())) return false;
        prepare();
        return true;
    }

    bool loadGameFromMemory(const uint8_t* data, size_t size) {
        if (!core_ || !data || size < 192 || size > 33554432) return false;
        VFile* vf = VFileMemChunk(data, size);
        if (!vf) return false;
        if (!core_->isROM(vf)) { vf->close(vf); return false; }
        vf->seek(vf, 0, SEEK_SET);
        if (!core_->loadROM(core_, vf)) return false;
        prepare();
        return true;
    }

    void prepare() {
        core_->reset(core_);
        core_->setAudioBufferSize(core_, 2048);
        for (int i = 0; i < 2; i++)
            blip_set_rates(core_->getAudioChannel(core_, i), core_->frequency(core_), 32768);
    }

    size_t screenBytes() const { return videoBuffer_.size() * sizeof(uint32_t); }
    mCore* instance() { return core_; }

    int step(uint32_t* video, int16_t* pcm, int keys) {
        if (!core_ || !running_) return -1;
        core_->setKeys(core_, keys);
        core_->runFrame(core_);
        for (size_t i = 0; i < videoBuffer_.size(); ++i)
            video[i] = videoBuffer_[i] | 0xff000000u;
        auto left = core_->getAudioChannel(core_, 0);
        auto right = core_->getAudioChannel(core_, 1);
        int n = std::min(1024, std::min(blip_samples_avail(left), blip_samples_avail(right)));
        blip_read_samples(left, pcm, n, 1);
        blip_read_samples(right, pcm + 1, n, 1);
        return n;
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
        if (!core_) return false;
        outData.resize(core_->stateSize(core_));
        return core_->saveState(core_, outData.data());
    }

    bool loadState(int slot, const std::vector<uint8_t>& data) {
        if (!core_) return false;
        return data.size() == core_->stateSize(core_) && core_->loadState(core_, data.data());
    }

    bool saveRam(std::vector<uint8_t>& outData) {
        if (!core_) return false;

        void* sram = nullptr;
        size_t size = core_->savedataClone(core_, &sram);
        if (sram && size > 0) {
            outData.assign(static_cast<uint8_t*>(sram), static_cast<uint8_t*>(sram) + size);
            free(sram);
            return true;
        }
        return false;
    }

    bool loadRam(const std::vector<uint8_t>& data) {
        if (!core_) return false;
        if (core_->platform(core_) == mPLATFORM_GB) {
            void* existing = nullptr;
            size_t expected = core_->savedataClone(core_, &existing);
            free(existing);
            if (!expected || expected != data.size()) return false;
        }
        return core_->savedataRestore(core_, data.data(), data.size(), true);
    }

    void setInput(int player, uint32_t buttons) {
        if (!core_ || player != 0) return;

        uint32_t gbaButtons = 0;
        if (buttons & (1 << 0)) gbaButtons |= BTN_A;       // A
        if (buttons & (1 << 1)) gbaButtons |= BTN_B;       // B
        if (buttons & (1 << 2)) gbaButtons |= BTN_SELECT;  // Select
        if (buttons & (1 << 3)) gbaButtons |= BTN_START;   // Start
        if (buttons & (1 << 4)) gbaButtons |= BTN_RIGHT;   // Right
        if (buttons & (1 << 5)) gbaButtons |= BTN_LEFT;    // Left
        if (buttons & (1 << 6)) gbaButtons |= BTN_UP;      // Up
        if (buttons & (1 << 7)) gbaButtons |= BTN_DOWN;    // Down
        if (buttons & (1 << 8)) gbaButtons |= BTN_R;       // R
        if (buttons & (1 << 9)) gbaButtons |= BTN_L;       // L

        core_->setKeys(core_, gbaButtons);
    }

    void setCoreOption(const std::string& key, const std::string& value) {
        if (!core_) return;
        core_->reloadConfigOption(core_, key.c_str(), &core_->config);
    }

    std::string getCoreOption(const std::string& key) {
        // Would need to query config
        return "";
    }

    void reset() {
        if (core_) core_->reset(core_);
    }

    void hardReset() {
        if (core_) core_->reset(core_);
    }

    void takeScreenshot(std::vector<uint8_t>& outData) {
        if (!core_) return;
        mCoreTakeScreenshot(core_);
    }

    void setFastForward(bool enabled, float speed) {
        fastForward_ = enabled;
        fastForwardSpeed_ = speed;
    }

    void setRewind(bool enabled) {
        // mGBA supports rewind
        if (core_) {
            // Enable/disable rewind in config
        }
    }

    void rewindStep() {
        // Step back using mGBA's rewind feature
    }

    void getFrame(uint8_t* buffer, int width, int height) {
        if (!core_ || !buffer) return;

        // Get pixels from mGBA
        const void* pixels = nullptr;
        size_t stride = 0;
        core_->getPixels(core_, &pixels, &stride);

        if (pixels) {
            // Convert from mGBA format (XBGR8) to RGBA8888
            const uint32_t* src = static_cast<const uint32_t*>(pixels);
            uint8_t* dst = buffer;
            int srcWidth = core_->platform(core_) == mPLATFORM_GB ? 160 : 240;
            int srcHeight = core_->platform(core_) == mPLATFORM_GB ? 144 : 160;

            for (int y = 0; y < height && y < srcHeight; ++y) {
                for (int x = 0; x < width && x < srcWidth; ++x) {
                    uint32_t pixel = src[y * stride + x];
                    // mGBA uses XBGR8, convert to RGBA8888
                    int idx = (y * width + x) * 4;
                    dst[idx] = (pixel >> 16) & 0xFF;     // R
                    dst[idx + 1] = (pixel >> 8) & 0xFF;  // G
                    dst[idx + 2] = pixel & 0xFF;         // B
                    dst[idx + 3] = 0xFF;                 // A
                }
            }
        }
    }

    void setCheats(const std::vector<std::pair<std::string, std::string>>& cheats) {
        if (!core_) return;

        struct mCheatDevice* cheatDevice = core_->cheatDevice(core_);
        if (!cheatDevice) return;

        mCheatDeviceClear(cheatDevice);
        if (cheats.empty()) return;
        struct mCheatSet* set = cheatDevice->createSet(cheatDevice, "Mochi Cheats");
        if (!set) return;

        for (const auto& cheat : cheats) {
            mCheatAddLine(set, cheat.first.c_str(), CHEAT_ACTION_REPLAY);
        }

        mCheatAddSet(cheatDevice, set);
        mCheatRefresh(cheatDevice, set);
    }

    void setMotionData(float x, float y, float z) {
        // GBA supports gyroscope via mPERIPH_ROTATION
    }

    void setRumble(bool enabled) {
        // GBA supports rumble via mPERIPH_RUMBLE
    }

    bool isRunning() const { return running_; }
    bool isPaused() const { return paused_; }
    bool isGameLoaded() const { return core_ && core_->romSize(core_) > 0; }

    void cleanup() {
        if (core_) {
            core_->unloadROM(core_);
            mCoreConfigDeinit(&core_->config);
            core_->deinit(core_);
            core_ = nullptr;
        }
        running_ = false;
        paused_ = false;
    }

    // Run one frame
    void runFrame() {
        if (core_ && running_ && !paused_) {
            core_->runFrame(core_);
        }
    }

    // Get current FPS
    int getFPS() const {
        if (!core_) return 0;
        return 60; // GBA runs at 60 FPS
    }

private:
    struct mCore* core_;
    AAssetManager* assetManager_ = nullptr;
    std::vector<uint32_t> videoBuffer_;
    bool running_;
    bool paused_;
    bool fastForward_;
    float fastForwardSpeed_;
    std::mutex mutex_;
};

// Global core instance
static std::unique_ptr<MgbaCore> g_core;
static std::unique_ptr<MgbaCore> peerCore;
extern "C" void pairPorts(mCore*, mCore*);
extern "C" bool pocketFrame(mCore*, JNIEnv*, jobject);
extern "C" void finishPocketFrame();
static std::mutex g_core_mutex;

static MgbaCore* getCore() {
    std::lock_guard<std::mutex> lock(g_core_mutex);
    if (!g_core) {
        g_core = std::make_unique<MgbaCore>();
    }
    return g_core.get();
}

static void releaseCore() {
    std::lock_guard<std::mutex> lock(g_core_mutex);
    g_core.reset();
}

// JNI Functions
extern "C" {

JNIEXPORT jint JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeStep(
    JNIEnv* env, jobject thiz, jobject screen, jobject audio, jint keys) {
    if (env->GetDirectBufferCapacity(screen) < static_cast<jlong>(getCore()->screenBytes()) ||
        env->GetDirectBufferCapacity(audio) < 4096) return -1;
    return getCore()->step(static_cast<uint32_t*>(env->GetDirectBufferAddress(screen)),
        static_cast<int16_t*>(env->GetDirectBufferAddress(audio)), keys);
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeInitialize(
    JNIEnv* env, jobject thiz, jobject assetManager) {

    MgbaCore* core = getCore();
    return core->initialize(env, assetManager) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeLoadGame(
    JNIEnv* env, jobject thiz, jstring path, jint consoleType) {

    MgbaCore* core = getCore();
    const char* pathStr = env->GetStringUTFChars(path, nullptr);
    bool result = core->selectConsole(consoleType) && core->loadGame(pathStr);
    env->ReleaseStringUTFChars(path, pathStr);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeLoadGameFromBytes(
    JNIEnv* env, jobject thiz, jbyteArray data, jstring fileName, jint consoleType) {

    MgbaCore* core = getCore();
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);

    bool result = core->selectConsole(consoleType) && core->loadGameFromMemory(reinterpret_cast<const uint8_t*>(bytes), size);

    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeStart(
    JNIEnv* env, jobject thiz) {
    MgbaCore* core = getCore();
    core->start();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativePause(
    JNIEnv* env, jobject thiz) {
    MgbaCore* core = getCore();
    core->pause();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeResume(
    JNIEnv* env, jobject thiz) {
    MgbaCore* core = getCore();
    core->resume();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeStop(
    JNIEnv* env, jobject thiz) {
    MgbaCore* core = getCore();
    core->stop();
}

JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeSaveState(
    JNIEnv* env, jobject thiz, jint slot) {

    MgbaCore* core = getCore();
    std::vector<uint8_t> data;
    if (core->saveState(slot, data)) {
        jbyteArray result = env->NewByteArray(data.size());
        env->SetByteArrayRegion(result, 0, data.size(), reinterpret_cast<jbyte*>(data.data()));
        return result;
    }
    return nullptr;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeLoadState(
    JNIEnv* env, jobject thiz, jint slot, jbyteArray data) {

    MgbaCore* core = getCore();
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);

    std::vector<uint8_t> stateData(bytes, bytes + size);
    bool result = core->loadState(slot, stateData);

    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeSaveRam(
    JNIEnv* env, jobject thiz) {

    MgbaCore* core = getCore();
    std::vector<uint8_t> data;
    if (core->saveRam(data)) {
        jbyteArray result = env->NewByteArray(data.size());
        env->SetByteArrayRegion(result, 0, data.size(), reinterpret_cast<jbyte*>(data.data()));
        return result;
    }
    return nullptr;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeLoadRam(
    JNIEnv* env, jobject thiz, jbyteArray data) {

    MgbaCore* core = getCore();
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);

    std::vector<uint8_t> ramData(bytes, bytes + size);
    bool result = core->loadRam(ramData);

    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeSetInput(
    JNIEnv* env, jobject thiz, jint player, jint buttons) {

    MgbaCore* core = getCore();
    core->setInput(player, static_cast<uint32_t>(buttons));
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeSetCoreOption(
    JNIEnv* env, jobject thiz, jstring key, jstring value) {

    MgbaCore* core = getCore();
    const char* keyStr = env->GetStringUTFChars(key, nullptr);
    const char* valueStr = env->GetStringUTFChars(value, nullptr);

    core->setCoreOption(keyStr, valueStr);

    env->ReleaseStringUTFChars(key, keyStr);
    env->ReleaseStringUTFChars(value, valueStr);
}

JNIEXPORT jstring JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeGetCoreOption(
    JNIEnv* env, jobject thiz, jstring key) {

    MgbaCore* core = getCore();
    const char* keyStr = env->GetStringUTFChars(key, nullptr);
    std::string value = core->getCoreOption(keyStr);
    env->ReleaseStringUTFChars(key, keyStr);

    return env->NewStringUTF(value.c_str());
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeReset(
    JNIEnv* env, jobject thiz) {
    MgbaCore* core = getCore();
    core->reset();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeHardReset(
    JNIEnv* env, jobject thiz) {
    MgbaCore* core = getCore();
    core->hardReset();
}

JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeTakeScreenshot(
    JNIEnv* env, jobject thiz) {

    MgbaCore* core = getCore();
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
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeSetFastForward(
    JNIEnv* env, jobject thiz, jboolean enabled, jfloat speed) {

    MgbaCore* core = getCore();
    core->setFastForward(enabled == JNI_TRUE, speed);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeSetRewind(
    JNIEnv* env, jobject thiz, jboolean enabled) {

    MgbaCore* core = getCore();
    core->setRewind(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeRewindStep(
    JNIEnv* env, jobject thiz) {

    MgbaCore* core = getCore();
    core->rewindStep();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeGetFrame(
    JNIEnv* env, jobject thiz, jobject buffer, jint width, jint height) {

    MgbaCore* core = getCore();
    uint8_t* pixels = static_cast<uint8_t*>(env->GetDirectBufferAddress(buffer));
    if (pixels) {
        core->getFrame(pixels, width, height);
    }
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeSetCheats(
    JNIEnv* env, jobject thiz, jobjectArray codes, jobjectArray descriptions, jintArray types, jbooleanArray enabled) {

    MgbaCore* core = getCore();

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

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeSetMotionData(
    JNIEnv* env, jobject thiz, jfloat x, jfloat y, jfloat z) {

    MgbaCore* core = getCore();
    core->setMotionData(x, y, z);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeSetRumble(
    JNIEnv* env, jobject thiz, jboolean enabled) {

    MgbaCore* core = getCore();
    core->setRumble(enabled == JNI_TRUE);
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeIsRunning(
    JNIEnv* env, jobject thiz) {
    MgbaCore* core = getCore();
    return core->isRunning() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeIsGameLoaded(
    JNIEnv* env, jobject thiz) {
    MgbaCore* core = getCore();
    return core->isGameLoaded() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeRelease(
    JNIEnv* env, jobject thiz) {
    MgbaCore* core = getCore();
    core->cleanup();
    peerCore.reset();
    releaseCore();
}

} // extern "C"

extern "C" JNIEXPORT jint JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeCableStep(
    JNIEnv* env, jobject thiz, jobject screen, jobject audio, jint keys, jobject cable, jboolean host) {
    mCore* board = getCore()->instance();
    if (!board || !cable) return -1;
    if (board->platform(board) == mPLATFORM_GB) {
        if (!pocketFrame(board, env, cable)) return -1;
        auto frames = Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeStep(env, thiz, screen, audio, keys);
        finishPocketFrame();
        return frames;
    }
    if (board->platform(board) != mPLATFORM_GBA) return -1;
    if (!beginCableFrame(getCore()->instance(), env, cable, host)) return -1;
    auto frames = Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeStep(env, thiz, screen, audio, keys);
    endCableFrame();
    return frames;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeLink(
    JNIEnv* env, jobject thiz, jbyteArray rom, jbyteArray ram) {
    auto* primary = getCore()->instance();
    if (!primary || primary->platform(primary) != mPLATFORM_GB || peerCore) return false;
    auto peer = std::unique_ptr<MgbaCore>(new MgbaCore());
    if (!peer->selectConsole(1)) return false;
    const auto length = env->GetArrayLength(rom);
    if (length < 32768 || length > 8388608) return false;
    std::vector<uint8_t> data(length);
    env->GetByteArrayRegion(rom, 0, length, reinterpret_cast<jbyte*>(data.data()));
    if (!peer->loadGameFromMemory(data.data(), data.size())) return false;
    if (ram) {
        data.resize(env->GetArrayLength(ram));
        env->GetByteArrayRegion(ram, 0, data.size(), reinterpret_cast<jbyte*>(data.data()));
        if (!peer->loadRam(data)) return false;
    }
    peer->start();
    pairPorts(primary, peer->instance());
    peerCore = std::move(peer);
    return true;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativePeerSave(JNIEnv* env, jobject thiz) {
    std::vector<uint8_t> bytes;
    if (!peerCore || !peerCore->saveRam(bytes)) return nullptr;
    auto out = env->NewByteArray(bytes.size());
    if (out) env->SetByteArrayRegion(out, 0, bytes.size(), reinterpret_cast<const jbyte*>(bytes.data()));
    return out;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativePairStep(
    JNIEnv* env, jobject thiz, jobject screen, jobject lower, jobject audio, jint keys, jint second) {
    if (!peerCore || env->GetDirectBufferCapacity(lower) < static_cast<jlong>(peerCore->screenBytes())) return -1;
    int16_t scratch[2048];
    if (peerCore->step(static_cast<uint32_t*>(env->GetDirectBufferAddress(lower)), scratch, second) < 0) return -1;
    return Java_com_mochi_emulator_emulation_mgba_MgbaCore_nativeStep(env, thiz, screen, audio, keys);
}
