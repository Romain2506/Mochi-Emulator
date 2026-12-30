#include "GbCandidate.h"
#include <algorithm>
#include <cstdlib>
#include <memory>

extern "C" {
#include <mgba/core/core.h>
#include <mgba/core/blip_buf.h>
#include <mgba/core/config.h>
#include <mgba/internal/gb/gb.h>
#include <mgba-util/vfs.h>
}

namespace mochi::migration {
static_assert(sizeof(color_t) == sizeof(uint32_t), "Candidate expects 32-bit mGBA color");
GbCandidate::~GbCandidate() { close(); }

void GbCandidate::close() {
    if (core_) {
        core_->unloadROM(core_);
        mCoreConfigDeinit(&core_->config);
        core_->deinit(core_);
        core_ = nullptr;
    }
    rtc_ = false;
    legacyRamCompatible_ = false;
    frame_.fill(0);
}
bool GbCandidate::load(const uint8_t* rom, size_t size) {
    if (loaded() || !rom || size < 32768 || size > 8388608) return false;
    mCore* candidate = mCoreCreate(mPLATFORM_GB);
    if (!candidate) return false;
    if (!candidate->init(candidate)) { free(candidate); return false; }
    core_ = candidate;
    mCoreInitConfig(core_, "mochi-gb-candidate");
    mCoreConfigSetDefaultIntValue(&core_->config, "volume", 0x100);
    mCoreConfigSetDefaultIntValue(&core_->config, "skipBios", 1);
    mCoreConfigSetDefaultIntValue(&core_->config, "useBios", 0);
    mCoreConfigSetDefaultIntValue(&core_->config, "sgb.borders", 0);
    mCoreLoadForeignConfig(core_, &core_->config);
    VFile* file = VFileMemChunk(rom, size);
    if (!file) { close(); return false; }
    if (!core_->isROM(file)) { file->close(file); close(); return false; }
    file->seek(file, 0, SEEK_SET);
    // GBLoadROM takes ownership of the VFile, including if mapping fails.
    if (!core_->loadROM(core_, file)) { close(); return false; }
    // MBC3 timers and additional controller types with a clock require their
    // own format migration; do not silently overwrite legacy saves.
    const uint8_t type = rom[0x147];
    rtc_ = type == 0x0F || type == 0x10 || type == 0xFE || type == 0xFD;
    legacyRamCompatible_ = type == 0x03 && rom[0x149] == 0x02; // tested 8 KiB MBC1+RAM+BATTERY
    // Use fixed 160x144 software video output with SGB borders disabled.
    core_->setVideoBuffer(core_, frame_.data(), Width);
    core_->reset(core_);
    unsigned width = 0, height = 0;
    core_->desiredVideoDimensions(core_, &width, &height);
    if (width != Width || height != Height) { close(); return false; }
    core_->setAudioBufferSize(core_, 2048);
    for (int channel = 0; channel < 2; ++channel)
        blip_set_rates(core_->getAudioChannel(core_, channel), core_->frequency(core_), AudioRate);
    return true;
}

bool GbCandidate::colorMode() const {
    return core_ && (static_cast<const GB*>(core_->board)->model & GB_MODEL_CGB);
}

int GbCandidate::frame(unsigned keys, uint32_t* pixels, size_t pixelCount,
                      int16_t* audio, size_t sampleCount) {
    if (!core_ || !pixels || !audio || pixelCount < frame_.size() || sampleCount < AudioFrames * 2) return -1;
    core_->setKeys(core_, keys & 0xFFu);
    core_->runFrame(core_);
    std::transform(frame_.begin(), frame_.end(), pixels, [](uint32_t pixel) { return pixel | 0xFF000000u; });
    auto* left = core_->getAudioChannel(core_, 0);
    auto* right = core_->getAudioChannel(core_, 1);
    const int frames = std::min<int>(AudioFrames, std::min(blip_samples_avail(left), blip_samples_avail(right)));
    blip_read_samples(left, audio, frames, 1);
    blip_read_samples(right, audio + 1, frames, 1);
    return frames;
}

std::vector<uint8_t> GbCandidate::saveRam() const {
    if (!core_ || rtc_) return {};
    void* buffer = nullptr;
    size_t size = core_->savedataClone(core_, &buffer);
    std::unique_ptr<void, decltype(&free)> owner(buffer, free);
    if (!buffer || size == 0 || size > 0x20000) return {};
    auto* bytes = static_cast<uint8_t*>(buffer);
    return {bytes, bytes + size};
}
bool GbCandidate::importLegacyRam(const std::vector<uint8_t>& bytes) {
    if (!core_ || rtc_ || !legacyRamCompatible_ || bytes.empty()) return false;
    // mGBA's restore API can resize or truncate SRAM. Never allow that for
    // migration; compare the exact existing SRAM size before importing.
    const auto expected = saveRam().size();
    if (expected == 0 || bytes.size() != expected) return false;
    return core_->savedataRestore(core_, bytes.data(), bytes.size(), true);
}
std::vector<uint8_t> GbCandidate::saveState() const {
    if (!core_) return {};
    std::vector<uint8_t> bytes(core_->stateSize(core_));
    if (bytes.empty() || !core_->saveState(core_, bytes.data())) return {};
    return bytes;
}
bool GbCandidate::restoreOwnState(const std::vector<uint8_t>& bytes) {
    return core_ && bytes.size() == core_->stateSize(core_) && core_->loadState(core_, bytes.data());
}
}
