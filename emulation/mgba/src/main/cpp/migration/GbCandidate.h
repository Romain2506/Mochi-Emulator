#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <vector>

struct mCore;

namespace mochi::migration {
// Candidate, not connected to the Android player yet. One instance owns one
// cartridge. It has no dependency on Gambatte or on process-global JNI state.
class GbCandidate final {
public:
    static constexpr unsigned Width = 160;
    static constexpr unsigned Height = 144;
    static constexpr unsigned AudioRate = 32768;
    static constexpr unsigned AudioFrames = 1024;
    GbCandidate() = default;
    ~GbCandidate();
    GbCandidate(const GbCandidate&) = delete;
    GbCandidate& operator=(const GbCandidate&) = delete;

    bool load(const uint8_t* rom, size_t size);
    bool loaded() const { return core_ != nullptr; }
    bool colorMode() const;
    int frame(unsigned keys, uint32_t* pixels, size_t pixelCount,
              int16_t* audio, size_t sampleCount);

    // Exact-size raw cartridge SRAM. Import is permitted only for the
    // tested MBC1 battery format. Other formats need separate validation.
    std::vector<uint8_t> saveRam() const;
    bool importLegacyRam(const std::vector<uint8_t>& bytes);
    bool requiresRtcMigration() const { return rtc_; }

    // mGBA state bytes are not interchangeable with Gambatte states. These
    // functions are for the candidate's own state tests, not legacy imports.
    std::vector<uint8_t> saveState() const;
    bool restoreOwnState(const std::vector<uint8_t>& bytes);

    // Exposed only for the native serial integration test. The Android player
    // must not use this until a link scheduler/transport has been validated.
    mCore* nativeCoreForTest() const { return core_; }
private:
    void close();
    mCore* core_ = nullptr;
    bool rtc_ = false;
    bool legacyRamCompatible_ = false;
    std::array<uint32_t, Width*Height> frame_{};
};
}
