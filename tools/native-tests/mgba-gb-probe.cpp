// Original synthetic test cartridges; no commercial ROM or BIOS is used.
#include "GbCandidate.h"
#include <array>
#include <cstdlib>
#include <iostream>
#include <fstream>
#include <iterator>
#include <string>
#include <stdexcept>
#include <vector>
extern "C" {
#include <mgba/core/core.h>
#include <mgba/core/timing.h>
#include <mgba/internal/gb/gb.h>
#include <mgba/internal/gb/io.h>
#include <mgba/internal/gb/sio.h>
#include <mgba-util/vfs.h>
}
using mochi::migration::GbCandidate;
static void require(bool ok, const char* message) { if (!ok) throw std::runtime_error(message); }

static std::vector<uint8_t> cartridge(bool color = false, bool battery = false, int serial = 0, bool rtc = false, bool fastSerial = false) {
    std::vector<uint8_t> rom(32768);
    VFile* vf = VFileMemChunk(rom.data(), rom.size());
    require(vf != nullptr, "synthetic ROM allocation");
    GBSynthesizeROM(vf); // upstream diagnostic header, not a game dump
    vf->seek(vf, 0, SEEK_SET);
    require(vf->read(vf, rom.data(), rom.size()) == static_cast<ssize_t>(rom.size()), "synthetic header");
    vf->close(vf);
    rom[0x100] = 0xc3; rom[0x101] = 0x50; rom[0x102] = 1;
    if (color) rom[0x143] = 0x80;
    if (battery) { rom[0x147] = rtc ? 0x10 : 0x03; rom[0x149] = 0x02; }
    uint8_t checksum = 0;
    for (int i = 0x134; i <= 0x14c; ++i) checksum = checksum - rom[i] - 1;
    rom[0x14d] = checksum;
    size_t pc = 0x150;
    auto emit = [&](std::initializer_list<uint8_t> bytes) { for (auto v : bytes) rom[pc++] = v; };
    auto out = [&](uint8_t port, uint8_t value) { emit({0x3e, value, 0xe0, port}); };
    emit({0xf3}); // DI
    out(0x40, 0x91); // LCD on
    out(0x47, 0);
    if (serial) {
        const bool master = serial == 1;
        out(1, master ? 0x36 : 0x42);
        if (master) emit({6, 255, 5, 0x20, 0xfd});
        out(2, master ? (fastSerial ? 0x83 : 0x81) : 0x80);
        emit({0xf0, 2, 0xe6, 128, 0x20, 0xfa, 0xf0, 1, 0xea, 0, 0xc0, 0x18, 0xfe});
    } else {
        out(0x26, 128); out(0x24, 0x77); out(0x25, 0x11);
        out(0x11, 128); out(0x12, 0xf0); out(0x13, 0); out(0x14, 0x84);
        out(0, 0x10);
        // Sample the A button and select a background shade. Also record its
        // state in WRAM so the color-mode assertion is palette-independent.
        emit({0xf0, 0, 0xe6, 1, 0xea, 0, 0xc0, 0x28, 3, 0xaf, 0x18, 2, 0x3e, 255, 0xe0, 0x47, 0x18, 0xee});
    }
    return rom;
}

static void frameProbe(bool color) {
    GbCandidate gb;
    auto rom = cartridge(color, true);
    require(gb.load(rom.data(), rom.size()), "load GB/GBC candidate");
    require(gb.colorMode() == color, "correct hardware mode");
    std::array<uint32_t, GbCandidate::Width*GbCandidate::Height> pixels{};
    std::array<int16_t, GbCandidate::AudioFrames*2> audio{};
    require(gb.frame(0, pixels.data(), pixels.size()-1, audio.data(), audio.size()) == -1, "reject short video buffer");
    auto advance = [&](unsigned keys) {
        int count = 0; bool sound = false;
        for (int i = 0; i < 8; ++i) {
            count = gb.frame(keys, pixels.data(), pixels.size(), audio.data(), audio.size());
            require(count >= 0 && count <= 1024, "bounded audio frame");
            if (count) for (int j = 0; j < count*2; ++j) sound |= audio[j] != 0;
        }
        require(sound, "generated audible samples");
        require((pixels[pixels.size()/2] & 0xFF000000u) == 0xFF000000u, "opaque frame");
        return pixels[pixels.size()/2];
    };
    auto idle = advance(0);
    auto* core = gb.nativeCoreForTest();
    require((core->busRead8(core, 0xc000)&1) == 1, "idle button state");
    auto pressed = advance(1);
    require((core->busRead8(core, 0xc000)&1) == 0, "A button received");
    if (!color) require(idle != pressed, "GB background changes on input");
    auto saved = gb.saveState();
    require(!saved.empty(), "mGBA state captured");
    advance(0);
    require((core->busRead8(core, 0xc000)&1) == 1, "state changed after save");
    require(gb.restoreOwnState(saved) && (core->busRead8(core, 0xc000)&1) == 0, "mGBA state roundtrip");
    require(!gb.restoreOwnState(std::vector<uint8_t>{1,2,3}), "reject invalid state size");
    auto sram = gb.saveRam();
    require(sram.size() == 8192, "8KiB MBC1 SRAM");
    for (size_t i = 0; i < sram.size(); ++i) sram[i] = static_cast<uint8_t>(i * 13 + 19);
    require(gb.importLegacyRam(sram) && gb.saveRam() == sram, "exact raw SRAM import and export");
    require(!gb.importLegacyRam(std::vector<uint8_t>(8191)), "reject truncated SRAM");
    require(gb.saveRam() == sram, "invalid import leaves SRAM unchanged");
    GbCandidate reopened;
    require(reopened.load(rom.data(), rom.size()) && reopened.importLegacyRam(sram), "restore after reopening");
    require(reopened.saveRam() == sram, "SRAM persists across candidate instances");
    std::cout << (color ? "GBC" : "GB") << ": video, input, audio, state and SRAM verified\n";
}

// A deliberately small diagnostic driver, not a production scheduler or
// transport. It exercises two real mGBA serial controllers against original
// test cartridges with fixed master/slave roles and one byte at a time.
struct Endpoint { GBSIODriver driver{}; Endpoint* peer = nullptr; };
static void writeSB(GBSIODriver*, uint8_t) {}
static uint8_t writeSC(GBSIODriver* driver, uint8_t value) {
    auto* e = reinterpret_cast<Endpoint*>(driver);
    auto* local = driver->p;
    auto* remote = e->peer->driver.p;
    if (!(value & 0x80) || !(value & 1) || !remote) return value;
    if ((remote->p->memory.io[GB_REG_SC] & 0x81) != 0x80) return value;
    local->pendingSB = remote->p->memory.io[GB_REG_SB];
    remote->pendingSB = local->p->memory.io[GB_REG_SB];
    remote->period = local->period;
    remote->remainingBits = 8;
    mTimingDeschedule(&remote->p->timing, &remote->event);
    mTimingSchedule(&remote->p->timing, &remote->event, remote->period * (2 - remote->p->doubleSpeed));
    return value;
}
static void serialProbe(bool color, bool fast = false) {
    GbCandidate master, slave;
    auto a = cartridge(color, false, 1, false, fast), b = cartridge(color, false, 2);
    require(master.load(a.data(), a.size()) && slave.load(b.data(), b.size()), "load two test cartridges");
    auto* ma = master.nativeCoreForTest(); auto* sl = slave.nativeCoreForTest();
    auto* mg = static_cast<GB*>(ma->board); auto* sg = static_cast<GB*>(sl->board);
    Endpoint x, y; x.peer = &y; y.peer = &x;
    x.driver.writeSB = y.driver.writeSB = writeSB;
    x.driver.writeSC = y.driver.writeSC = writeSC;
    GBSIOSetDriver(&mg->sio, &x.driver); GBSIOSetDriver(&sg->sio, &y.driver);
    bool exchanged = false;
    // Advance both test programs instruction-by-instruction. The synthetic
    // master waits before starting. This does not claim cycle-accurate
    // scheduling for real games; that is a separate migration gate.
    for (unsigned i = 0; i < 100000; ++i) {
        sl->step(sl);
        ma->step(ma);
        if (ma->busRead8(ma, 0xc000) == 0x42 && sl->busRead8(sl, 0xc000) == 0x36) {
            exchanged = true; break;
        }
    }
    GBSIOSetDriver(&mg->sio, nullptr); GBSIOSetDriver(&sg->sio, nullptr);
    require(exchanged, "two native GB serial controllers exchange expected bytes");
    std::cout << (color ? "GBC" : "GB") << (fast ? " fast" : " standard") << " serial diagnostic: master 0x36 and slave 0x42 exchanged both bytes\n";
}
int main(int argc, char** argv) {
    try {
        // Optional cross-core migration test exchanges only generated ROM and
        // SRAM files with a separately executed legacy core. No core is linked
        // against the other emulator and no commercial data is read.
        if (argc == 3 && std::string(argv[1]) == "--write-probe-rom") {
            auto rom = cartridge(false, true);
            std::ofstream out(argv[2], std::ios::binary);
            out.write(reinterpret_cast<const char*>(rom.data()), rom.size());
            require(static_cast<bool>(out), "write synthetic probe cartridge");
            return 0;
        }
        if (argc == 3 && std::string(argv[1]) == "--verify-legacy-sram") {
            std::ifstream in(argv[2], std::ios::binary);
            require(static_cast<bool>(in), "read synthetic legacy SRAM");
            std::vector<uint8_t> bytes{std::istreambuf_iterator<char>(in), std::istreambuf_iterator<char>()};
            require(bytes.size() == 8192, "legacy MBC1 SRAM length");
            for (size_t i = 0; i < bytes.size(); ++i)
                require(bytes[i] == static_cast<uint8_t>(i * 13 + 19), "legacy data matches expected synthetic pattern");
            GbCandidate gb;
            auto rom = cartridge(false, true);
            require(gb.load(rom.data(), rom.size()) && gb.importLegacyRam(bytes), "import legacy Gambatte SRAM");
            require(gb.saveRam() == bytes, "mGBA reads the exact Gambatte bytes");
            std::cout << "Gambatte-to-mGBA synthetic MBC1 SRAM migration passed (8192 bytes)\n";
            return 0;
        }
        require(argc == 1, "unrecognized test argument");
        frameProbe(false); frameProbe(true); serialProbe(false); serialProbe(true); serialProbe(true, true);
        GbCandidate rtc;
        auto rom = cartridge(false, true, 0, true);
        require(rtc.load(rom.data(), rom.size()) && rtc.requiresRtcMigration(), "identify MBC3 RTC");
        require(rtc.saveRam().empty() && !rtc.importLegacyRam(std::vector<uint8_t>(8192)), "do not overwrite RTC saves");
        GbCandidate malformed;
        require(!malformed.load(nullptr, 0), "reject invalid ROM");
        std::vector<uint8_t> invalid(32768);
        require(!malformed.load(invalid.data(), invalid.size()) && !malformed.loaded(), "reject malformed header");
        mCore* gba = mCoreCreate(mPLATFORM_GBA);
        require(gba && gba->init(gba), "GBA core remains buildable"); gba->deinit(gba);
        std::cout << "RTC safeguard and existing GBA core initialization verified\n";
        return 0;
    } catch (const std::exception& e) { std::cerr << "FAIL: " << e.what() << '\n'; return 1; }
}
