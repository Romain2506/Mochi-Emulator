# GB/GBC core migration: Gambatte to mGBA

Historical notes from the host prototype follow. Android now uses mGBA for solo GB/GBC and keeps Gambatte for link play. See BUILDING.md for the current behavior. The optional host executable remains separate from the APK.

Original status of the experimental host prototype. Do not merge this branch into the release line or use it to distribute an APK. Gambatte remains the active GB/GBC implementation; this is a deliberately non-invasive first migration stage. The current GBA and DS implementations, Android package IDs, signing configuration, build workflows, and user save files are unchanged.

## Why migrate?

Mochi already uses the pinned mGBA core (MPL 2.0) for GBA. Its source also includes GB/GBC emulation and serial I/O. Using mGBA for GB/GBC as well may remove a potential GPLv2-only/GPLv3 incompatibility involving Gambatte and melonDS. This does not by itself clear the final package for distribution: recompute the full dependency and license inventory after Gambatte is removed, check applicable MPL secondary-license conditions, and resolve the remaining licensing and release requirements in [LICENSING.md](LICENSING.md) and [RELEASING.md](RELEASING.md).

## Completed on this branch

- An opt-in CMake host target compiles the pinned mGBA GB and GBA factories together, including the GB software renderer and serial backends. Normal Android configuration remains GBA-only for mGBA.
- `GbCandidate` is a separate, non-global native GB/GBC adapter with memory ROM loading, 160x144 framebuffer, input bit mapping, stereo audio, exact-size SRAM import, and mGBA state round trips. It is not connected to the existing Android player.
- Original synthetic test cartridges verify both GB and GBC hardware modes, input, video, audio, state restore, MBC1 8 KiB SRAM, rejection of truncated SRAM, and isolation across instances. RTC-bearing cartridges are blocked from raw legacy-save imports; unsupported save formats are not silently converted.
- Native serial diagnostics exchange the exact test bytes (0x36 and 0x42) through two real mGBA GB serial controllers in GB standard, GBC standard and GBC fast modes. The diagnostic uses a limited fixed-role test driver, not a production scheduler or real network transport.
- A separate optional cross-core test generated 8192 bytes using the exact pinned Gambatte `savedata_ptr` / `savedata_size` accessors via its independently built libretro core. The mGBA candidate imported and exported all 8192 bytes identically. Only synthetic cartridges and temporary test data are used.
- The existing GBA core still initializes when GB support is compiled into the same native library.

Verified on Linux x86-64 with CMake 3.22.1 and GCC, in host Debug and Release configurations. Android NDK/JNI, actual Android playback, commercial game behavior, two-player graphical sessions, Bluetooth, network multiplayer and production update compatibility have **not** been validated by these host tests.

## Reproduce the host checks

Use a disposable checkout, with the exact native revision prepared by the existing source script (see [BUILDING.md](../BUILDING.md)). On Linux with CMake 3.22.1 or later, a C/C++ toolchain, zlib development files and Python 3 for the optional cross-core check:

```sh
cmake -S emulation/mgba/src/main/cpp -B /tmp/mochi-gb-probe \
  -DCMAKE_BUILD_TYPE=Release -DMOCHI_BUILD_GB_MIGRATION_TESTS=ON
cmake --build /tmp/mochi-gb-probe --target mochi_gb_probe -j 4
ctest --test-dir /tmp/mochi-gb-probe --output-on-failure -V
```

The optional legacy migration check requires an independently built Unix libretro library from the pinned [Gambatte revision](https://github.com/libretro/gambatte-libretro/tree/5ab5012179b54dd2f8c142f324d3e714c98cecac), built in a separate disposable directory (for example `make platform=unix`). It uses no existing user games or saves and does not link the two cores together:

```sh
python3 tools/native-tests/check_legacy_gambatte_sram.py \
  --gambatte-library /path/to/gambatte_libretro.so \
  --mgba-probe /tmp/mochi-gb-probe/mochi_gb_probe
```

## Remaining integration gates

1. Add an Android JNI adapter using instance handles rather than the present GBA singleton. Route GB/GBC to it only in a dedicated experimental configuration. Validate dimensions, RGB/ARGB buffer transfer, audio pacing, lifecycle, save/restore, and input on ARM64, ARMv7 and CI x86-64; retain the existing player until the new path works.
2. Implement and validate a cycle-correct two-core scheduler for GB/GBC. The mGBA upstream lockstep implementation is a starting point. The host byte-exchange test is intentionally only a diagnostic; it must not be used as evidence that real games or double-speed scheduling work. Preserve two-console controls and separate saves. Adapt the existing direct Bluetooth/TLS cable protocol with clear version negotiation, disconnect cleanup and timeout behavior; test real two-device exchanges and reconnects. A stable GBA cable test and DS WFC test are separate release gates.
3. Protect cartridge saves: keep the current original `.sav` untouched, create versioned copies for trial imports, validate expected RAM lengths and mapper-specific formats, retain independent peer saves and verify rollback. Only the tested 8 KiB MBC1 battery SRAM layout is currently eligible for automatic candidate import. Validate other MBC sizes and MBC3 RTC/time metadata explicitly before conversion. Gambatte quick states are engine-specific; preserve them, do not overwrite or pretend to convert them. Use a distinct mGBA state filename and only expose restore for verified matching game/core data.
4. Verify GB/GBC cheat semantics and preserve the existing Wiimmfi cheat policy. Do not disable cheat or networking guards to make tests pass.
5. After passing Android and real-device validation, update `Playback`, core factory bindings, Gradle module dependencies, source scripts, JNI checks, tests, and documentation; remove the now-unused Gambatte wrappers and build/download dependency in a single reviewed change. Review the APK contents to verify no Gambatte native library is distributed. Complete the license review and obtain an explicit release decision before publishing any binaries.

This plan is deliberately staged: the prototype demonstrates feasibility without risking the current app or user saves.
