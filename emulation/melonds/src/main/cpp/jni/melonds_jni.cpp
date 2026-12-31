#include <algorithm>
/**
 * melonDS JNI Wrapper for Mochi Emulator
 * Provides Java/Kotlin interface to melonDS Nintendo DS core
 */

#include <jni.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <fcntl.h>
#include <unistd.h>
#include <android/log.h>
#include <android/asset_manager.h>
#include <android/asset_manager_jni.h>
#include <string>
#include <vector>
#include <memory>
#include <mutex>
#include <cstdint>
#include <cstdio>
#include <cstring>

// melonDS core includes - C++ headers outside extern "C" (they have templates and C++ functions)
// NDS.h includes Savestate.h, SPU.h is separate (has C++ templates)
#include "NDS.h"
#include "SPU.h"
#include "GPU.h"
namespace Platform { extern std::vector<u8> cartridgeSave; }

// Note: We don't use extern "C" for melonDS headers because they are C++ headers
// with templates (NonStupidBitField, VRAMTrackingSet in SPU.h) and C++ functions

#define LOG_TAG "MelonDSJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)

// Input mapping for DS buttons
enum DSButtons {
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
    BTN_X = 0x0400,
    BTN_Y = 0x0800,
    BTN_DEBUG = 0x1000,
};

// Screen layout options
enum ScreenLayout {
    LAYOUT_AUTO = 0,
    LAYOUT_VERTICAL = 1,
    LAYOUT_HORIZONTAL = 2,
    LAYOUT_SIDE_BY_SIDE = 3,
    LAYOUT_TOP_LARGE = 4,
    LAYOUT_BOTTOM_LARGE = 5,
    LAYOUT_SINGLE_TOP = 6,
    LAYOUT_SINGLE_BOTTOM = 7,
};

// This version of melonDS serializes through FILE*, not virtual stream methods.
// Keep the backing descriptor private, unlinked and scoped to one core operation.
namespace Platform { extern int stateFd; extern std::string wifiDirectory; }
struct StateFile {
    StateFile() {
        if (Platform::wifiDirectory.empty()) return;
        auto name = Platform::wifiDirectory + "/state-XXXXXX";
        Platform::stateFd = mkstemp(name.data());
        if (Platform::stateFd >= 0) unlink(name.c_str());
    }
    ~StateFile() {
        if (Platform::stateFd >= 0) close(Platform::stateFd);
        Platform::stateFd = -1;
    }
};

// Wrapper class
class MelonDSCore {
public:
    MelonDSCore() :
        running_(false),
        paused_(false),
        fastForward_(false),
        fastForwardSpeed_(1.0f),
        rewind_(false),
        screenLayout_(LAYOUT_AUTO),
        swapScreens_(false),
        gapSize_(0),
        initialized_(false) {}

    ~MelonDSCore() {
        cleanup();
    }

    bool initialize(JNIEnv* env, jobject assetManager) {
        assetManager_ = AAssetManager_fromJava(env, assetManager);

        // Initialize melonDS
        if (!NDS::Init()) {
            LOGE("Failed to initialize melonDS");
            return false;
        }

        // NDS owns GPU and SPU. SetRenderSettings allocates both framebuffers.
        GPU::InitRenderer(0);
        GPU::RenderSettings settings{};
        settings.Soft_Threaded = true;
        GPU::SetRenderSettings(0, settings);

        initialized_ = true;
        LOGI("melonDS initialized successfully");
        return true;
    }

    bool loadGame(const std::string& path) {
        if (!initialized_) return false;

        int fd = open(path.c_str(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW);
        if (fd < 0) return false;
        struct stat st{};
        if (fstat(fd, &st) || !S_ISREG(st.st_mode) || st.st_size < 512 || st.st_size > 536870912) {
            close(fd);
            return false;
        }
        void* data = mmap(nullptr, st.st_size, PROT_READ, MAP_PRIVATE, fd, 0);
        close(fd);
        if (data == MAP_FAILED) return false;
        bool ok = loadGameFromMemory(static_cast<const uint8_t*>(data), st.st_size);
        munmap(data, st.st_size);
        return ok;
    }

    bool loadGameFromMemory(const uint8_t* data, size_t size) {
        if (!initialized_) return false;

        bool result = NDS::LoadCart(data, static_cast<u32>(size), nullptr, 0);

        if (result) {
            NDS::Reset();
            NDS::SetupDirectBoot("game.nds");
            NDS::Start();
            LOGI("Game loaded from memory successfully");
        } else {
            LOGE("Failed to load game from memory");
        }

        return result;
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
        if (!isGameLoaded()) return false;
        StateFile file;
        if (Platform::stateFd < 0) return false;
        {
            Savestate state("mochi.state", true);
            if (state.Error || !NDS::DoSavestate(&state) || state.Error) return false;
        }
        auto size = lseek(Platform::stateFd, 0, SEEK_END);
        if (size < 16 || size > 48 * 1024 * 1024) return false;
        outData.resize(size);
        if (pread(Platform::stateFd, outData.data(), size, 0) != size) return false;
        uint32_t length;
        memcpy(&length, outData.data() + 8, 4);
        return length == size && memcmp(outData.data(), "MELN", 4) == 0;
    }

    bool loadState(int slot, const std::vector<uint8_t>& data) {
        if (!isGameLoaded() || data.size() < 16 || data.size() > 48 * 1024 * 1024 ||
            memcmp(data.data(), "MELN", 4)) return false;
        StateFile file;
        if (Platform::stateFd < 0 ||
            pwrite(Platform::stateFd, data.data(), data.size(), 0) != static_cast<ssize_t>(data.size())) return false;
        Savestate state("mochi.state", false);
        return !state.Error && NDS::DoSavestate(&state) && !state.Error;
    }

    bool saveRam(std::vector<uint8_t>& outData) {
        if (Platform::cartridgeSave.empty()) return false;
        outData = Platform::cartridgeSave;
        return true;
    }

    bool loadRam(const std::vector<uint8_t>& data) {
        if (data.empty() || data.size() > 16777216) return false;
        Platform::cartridgeSave = data;
        NDS::LoadSave(data.data(), data.size());
        return true;
    }

    void setInput(int player, uint32_t buttons) {
        if (!initialized_) return;

        uint32_t dsButtons = 0;
        if (buttons & (1 << 0)) dsButtons |= BTN_A;        // A
        if (buttons & (1 << 1)) dsButtons |= BTN_B;        // B
        if (buttons & (1 << 2)) dsButtons |= BTN_SELECT;   // Select
        if (buttons & (1 << 3)) dsButtons |= BTN_START;    // Start
        if (buttons & (1 << 4)) dsButtons |= BTN_RIGHT;    // Right
        if (buttons & (1 << 5)) dsButtons |= BTN_LEFT;     // Left
        if (buttons & (1 << 6)) dsButtons |= BTN_UP;       // Up
        if (buttons & (1 << 7)) dsButtons |= BTN_DOWN;     // Down
        if (buttons & (1 << 8)) dsButtons |= BTN_R;        // R
        if (buttons & (1 << 9)) dsButtons |= BTN_L;        // L
        if (buttons & (1 << 10)) dsButtons |= BTN_X;       // X
        if (buttons & (1 << 11)) dsButtons |= BTN_Y;       // Y

        NDS::SetKeyMask(~dsButtons);
    }

    void setCoreOption(const std::string& key, const std::string& value) {
        if (!initialized_) return;

        if (key == "screen_layout") {
            screenLayout_ = std::stoi(value);
            applyScreenLayout();
        } else if (key == "swap_screens") {
            swapScreens_ = value == "true";
        } else if (key == "gap_size") {
            gapSize_ = std::stoi(value);
        } else if (key == "renderer") {
            GPU::Renderer = std::stoi(value);
            GPU::RenderSettings settings;
            settings.Soft_Threaded = true;
            GPU::SetRenderSettings(GPU::Renderer, settings);
        } else if (key == "jit_enabled") {
            // JIT not supported on Android in this build
        }
    }

    std::string getCoreOption(const std::string& key) {
        if (key == "screen_layout") return std::to_string(screenLayout_);
        if (key == "swap_screens") return swapScreens_ ? "true" : "false";
        if (key == "gap_size") return std::to_string(gapSize_);
        if (key == "renderer") return std::to_string(GPU::Renderer);
        return "";
    }

    void reset() {
        if (initialized_) NDS::Reset();
    }

    void hardReset() {
        if (initialized_) {
            NDS::Stop();
            NDS::Reset();
            NDS::SetupDirectBoot("game.nds");
            NDS::Start();
        }
    }

    void takeScreenshot(std::vector<uint8_t>& outData) {
        // Capture both screens
        outData.resize((256 * 192 * 2) * 4); // RGBA8888
        // Would need to copy framebuffer data
    }

    void setFastForward(bool enabled, float speed) {
        fastForward_ = enabled;
        fastForwardSpeed_ = speed;
    }

    void setRewind(bool enabled) {
        rewind_ = enabled;
    }

    void rewindStep() {
        // Step back using save state history
    }

    void getFrame(uint8_t* topBuffer, uint8_t* bottomBuffer, int width, int height) {
        if (!initialized_ || !topBuffer || !bottomBuffer) return;

        // Run frame if not paused
        if (running_ && !paused_) {
            bool apply = true;
            for (const auto& write : writes) {
                if (write.first == 0xd2000000u) { apply = true; continue; }
                if ((write.first >> 28) == 5) {
                    apply = NDS::ARM7Read32(write.first & 0x0fffffffu) == write.second;
                    continue;
                }
                if (!apply) continue;
                unsigned addr = write.first & 0x0fffffffu;
                switch (write.first >> 28) {
                    case 0: NDS::ARM7Write32(addr, write.second); break;
                    case 1: NDS::ARM7Write16(addr, write.second); break;
                    case 2: NDS::ARM7Write8(addr, write.second); break;
                }
            }
            NDS::RunFrame();
        }

        auto copy = [](uint32_t* dst, const u32* src) {
            if (!src) return;
            for (int i = 0; i < 256 * 192; ++i) {
                const auto color = src[i];
                dst[i] = 0xff000000u | ((color >> 16) & 255) | (color & 0xff00) | (color << 16);
            }
        };
        copy(reinterpret_cast<uint32_t*>(topBuffer), GPU::Framebuffer[GPU::FrontBuffer][0]);
        copy(reinterpret_cast<uint32_t*>(bottomBuffer), GPU::Framebuffer[GPU::FrontBuffer][1]);
    }

    void setScreenLayout(int layout) {
        screenLayout_ = layout;
        applyScreenLayout();
    }

    void swapScreens(bool swap) {
        swapScreens_ = swap;
    }

    void setGapSize(int gap) {
        gapSize_ = gap;
    }

    void setMicrophoneInput(bool enabled, const std::vector<uint8_t>& data) {
        // DS microphone input
        if (enabled && !data.empty()) {
            // Convert to s16 and pass to melonDS
            const int samples = data.size() / 2;
            if (samples > 0) {
                NDS::MicInputFrame(reinterpret_cast<s16*>(const_cast<uint8_t*>(data.data())), samples);
            }
        }
    }

    void setMotionData(float x, float y, float z) {
        // DS gyroscope/accelerometer - not commonly used
    }

    void setCheats(const std::vector<std::pair<std::string, std::string>>& cheats) {
        writes.clear();
        for (const auto& cheat : cheats) {
            unsigned op = 0, value = 0;
            if (sscanf(cheat.first.c_str(), "%8x %8x", &op, &value) != 2) continue;
            const auto address = op & 0x0fffffffu;
            const auto kind = op >> 28;
            if (op == 0xd2000000u && value == 0) {
                writes.emplace_back(op, value);
                continue;
            }
            const auto width = kind == 2 ? 1u : kind == 1 ? 2u : 4u;
            if ((kind > 2 && kind != 5) || address < 0x02000000 ||
                address > 0x02400000u - width || address % width != 0) {
                writes.clear();
                return;
            }
            writes.emplace_back(op, value);
        }
    }

    std::vector<std::pair<unsigned, unsigned>> writes;

    void setWiFiEnabled(bool enabled) {
        // WiFi emulation
    }

    bool isRunning() const { return running_; }
    bool isPaused() const { return paused_; }
    bool isGameLoaded() const { return initialized_ && NDS::CartInserted(); }

    void cleanup() {
        if (initialized_) {
            NDS::Stop();
            GPU::DeInitRenderer();
            NDS::DeInit();
            Platform::cartridgeSave.clear();
            initialized_ = false;
        }
        running_ = false;
        paused_ = false;
    }

    int getFPS() const { return 60; }

private:
    void applyScreenLayout() {
        // Apply screen layout settings to renderer
        GPU::RenderSettings settings;
        settings.Soft_Threaded = true;
        GPU::SetRenderSettings(GPU::Renderer, settings);
    }

    AAssetManager* assetManager_ = nullptr;
    std::vector<u32> topFramebuffer_;
    std::vector<u32> bottomFramebuffer_;
    bool running_;
    bool paused_;
    bool fastForward_;
    float fastForwardSpeed_;
    bool rewind_;
    int screenLayout_;
    bool swapScreens_;
    int gapSize_;
    bool initialized_;
    std::mutex mutex_;
};

// Global core instance
static std::unique_ptr<MelonDSCore> g_core;
static std::mutex g_core_mutex;

static MelonDSCore* getCore() {
    std::lock_guard<std::mutex> lock(g_core_mutex);
    if (!g_core) {
        g_core = std::make_unique<MelonDSCore>();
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
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeAudio(
    JNIEnv* env, jobject thiz, jobject audio) {
    if (env->GetDirectBufferCapacity(audio) < 4096) return -1;
    return SPU::ReadOutput(static_cast<s16*>(env->GetDirectBufferAddress(audio)), 1024);
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeInitialize(
    JNIEnv* env, jobject thiz, jobject assetManager, jstring biosPath, jstring firmwarePath) {

    MelonDSCore* core = getCore();
    return core->initialize(env, assetManager) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeLoadGame(
    JNIEnv* env, jobject thiz, jstring path) {

    MelonDSCore* core = getCore();
    const char* pathStr = env->GetStringUTFChars(path, nullptr);
    bool result = core->loadGame(pathStr);
    env->ReleaseStringUTFChars(path, pathStr);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeLoadGameFromBytes(
    JNIEnv* env, jobject thiz, jbyteArray data, jstring fileName) {

    MelonDSCore* core = getCore();
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);

    bool result = core->loadGameFromMemory(reinterpret_cast<const uint8_t*>(bytes), size);

    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeStart(
    JNIEnv* env, jobject thiz) {
    MelonDSCore* core = getCore();
    core->start();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativePause(
    JNIEnv* env, jobject thiz) {
    MelonDSCore* core = getCore();
    core->pause();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeResume(
    JNIEnv* env, jobject thiz) {
    MelonDSCore* core = getCore();
    core->resume();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeStop(
    JNIEnv* env, jobject thiz) {
    MelonDSCore* core = getCore();
    core->stop();
}

JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSaveState(
    JNIEnv* env, jobject thiz, jint slot) {

    MelonDSCore* core = getCore();
    std::vector<uint8_t> data;
    if (core->saveState(slot, data)) {
        jbyteArray result = env->NewByteArray(data.size());
        env->SetByteArrayRegion(result, 0, data.size(), reinterpret_cast<jbyte*>(data.data()));
        return result;
    }
    return nullptr;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeLoadState(
    JNIEnv* env, jobject thiz, jint slot, jbyteArray data) {

    MelonDSCore* core = getCore();
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);

    std::vector<uint8_t> stateData(bytes, bytes + size);
    bool result = core->loadState(slot, stateData);

    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSaveRam(
    JNIEnv* env, jobject thiz) {

    MelonDSCore* core = getCore();
    std::vector<uint8_t> data;
    if (core->saveRam(data)) {
        jbyteArray result = env->NewByteArray(data.size());
        env->SetByteArrayRegion(result, 0, data.size(), reinterpret_cast<jbyte*>(data.data()));
        return result;
    }
    return nullptr;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeLoadRam(
    JNIEnv* env, jobject thiz, jbyteArray data) {

    MelonDSCore* core = getCore();
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);

    std::vector<uint8_t> ramData(bytes, bytes + size);
    bool result = core->loadRam(ramData);

    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetInput(
    JNIEnv* env, jobject thiz, jint player, jint buttons, jint touchX, jint touchY, jint touchPressure) {

    MelonDSCore* core = getCore();
    core->setInput(player, static_cast<uint32_t>(buttons));
    if (touchPressure > 0 && touchX >= 0 && touchX < 256 && touchY >= 0 && touchY < 192)
        NDS::TouchScreen(touchX, touchY);
    else NDS::ReleaseScreen();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetCoreOption(
    JNIEnv* env, jobject thiz, jstring key, jstring value) {

    MelonDSCore* core = getCore();
    const char* keyStr = env->GetStringUTFChars(key, nullptr);
    const char* valueStr = env->GetStringUTFChars(value, nullptr);

    core->setCoreOption(keyStr, valueStr);

    env->ReleaseStringUTFChars(key, keyStr);
    env->ReleaseStringUTFChars(value, valueStr);
}

JNIEXPORT jstring JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeGetCoreOption(
    JNIEnv* env, jobject thiz, jstring key) {

    MelonDSCore* core = getCore();
    const char* keyStr = env->GetStringUTFChars(key, nullptr);
    std::string value = core->getCoreOption(keyStr);
    env->ReleaseStringUTFChars(key, keyStr);

    return env->NewStringUTF(value.c_str());
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeReset(
    JNIEnv* env, jobject thiz) {
    MelonDSCore* core = getCore();
    core->reset();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeHardReset(
    JNIEnv* env, jobject thiz) {
    MelonDSCore* core = getCore();
    core->hardReset();
}

JNIEXPORT jbyteArray JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeTakeScreenshot(
    JNIEnv* env, jobject thiz) {

    MelonDSCore* core = getCore();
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
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetFastForward(
    JNIEnv* env, jobject thiz, jboolean enabled, jfloat speed) {

    MelonDSCore* core = getCore();
    core->setFastForward(enabled == JNI_TRUE, speed);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetRewind(
    JNIEnv* env, jobject thiz, jboolean enabled) {

    MelonDSCore* core = getCore();
    core->setRewind(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeRewindStep(
    JNIEnv* env, jobject thiz) {

    MelonDSCore* core = getCore();
    core->rewindStep();
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeGetFrames(
    JNIEnv* env, jobject thiz, jobject topBuffer, jobject bottomBuffer, jint width, jint height) {

    MelonDSCore* core = getCore();
    uint8_t* topPixels = static_cast<uint8_t*>(env->GetDirectBufferAddress(topBuffer));
    uint8_t* bottomPixels = static_cast<uint8_t*>(env->GetDirectBufferAddress(bottomBuffer));

    if (topPixels && bottomPixels && width == 256 && height == 192 &&
        env->GetDirectBufferCapacity(topBuffer) >= 196608 &&
        env->GetDirectBufferCapacity(bottomBuffer) >= 196608) {
        core->getFrame(topPixels, bottomPixels, width, height);
    }
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetScreenLayout(
    JNIEnv* env, jobject thiz, jint layout) {

    MelonDSCore* core = getCore();
    core->setScreenLayout(layout);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSwapScreens(
    JNIEnv* env, jobject thiz, jboolean swap) {

    MelonDSCore* core = getCore();
    core->swapScreens(swap == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetGapSize(
    JNIEnv* env, jobject thiz, jint gap) {

    MelonDSCore* core = getCore();
    core->setGapSize(gap);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetMicrophoneInput(
    JNIEnv* env, jobject thiz, jboolean enabled, jbyteArray data) {

    MelonDSCore* core = getCore();

    std::vector<uint8_t> micData;
    if (data) {
        jsize size = env->GetArrayLength(data);
        jbyte* bytes = env->GetByteArrayElements(data, nullptr);
        micData.assign(bytes, bytes + size);
        env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    }

    core->setMicrophoneInput(enabled == JNI_TRUE, micData);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetMotionData(
    JNIEnv* env, jobject thiz, jfloat x, jfloat y, jfloat z) {

    MelonDSCore* core = getCore();
    core->setMotionData(x, y, z);
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetCheats(
    JNIEnv* env, jobject thiz, jobjectArray codes, jobjectArray descriptions, jbooleanArray enabled) {

    MelonDSCore* core = getCore();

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
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeSetWiFiEnabled(
    JNIEnv* env, jobject thiz, jboolean enabled) {

    MelonDSCore* core = getCore();
    core->setWiFiEnabled(enabled == JNI_TRUE);
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeIsRunning(
    JNIEnv* env, jobject thiz) {
    MelonDSCore* core = getCore();
    return core->isRunning() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeIsGameLoaded(
    JNIEnv* env, jobject thiz) {
    MelonDSCore* core = getCore();
    return core->isGameLoaded() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeRelease(
    JNIEnv* env, jobject thiz) {
    MelonDSCore* core = getCore();
    core->cleanup();
    releaseCore();
}

} // extern "C"
namespace Platform {
    extern std::string wifiDirectory;
    extern uint32_t wifiIdentity;
    void enableWifi(bool online);
    extern std::string firmwareName, firmwareMessage;
    extern int firmwareMonth, firmwareDay, firmwareColor, firmwareLanguage;
}

extern "C" JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeProfile(
    JNIEnv* env, jobject, jbyteArray name, jbyteArray message, jint month, jint day, jint color, jint language) {
    auto read = [env](jbyteArray field, int limit) {
        if (!field) return std::string{};
        const int length = env->GetArrayLength(field);
        if (length > limit) return std::string{};
        std::string value(length, '\0');
        env->GetByteArrayRegion(field, 0, length, reinterpret_cast<jbyte*>(value.data()));
        return value;
    };
    Platform::firmwareName = read(name, 40);
    Platform::firmwareMessage = read(message, 104);
    Platform::firmwareMonth = std::clamp<int>(month, 1, 12);
    Platform::firmwareDay = std::clamp<int>(day, 1, 31);
    Platform::firmwareColor = std::clamp<int>(color, 0, 15);
    Platform::firmwareLanguage = std::clamp<int>(language, 0, 5);
}

extern "C" JNIEXPORT void JNICALL
Java_com_mochi_emulator_emulation_melonds_MelondsCore_nativeWifi(
    JNIEnv* env, jobject thiz, jboolean online, jstring folder, jint identity) {
    Platform::enableWifi(online);
    const char* path = env->GetStringUTFChars(folder, nullptr);
    if (!path) return;
    Platform::wifiDirectory = path;
    env->ReleaseStringUTFChars(folder, path);
    Platform::wifiIdentity = identity;
}
