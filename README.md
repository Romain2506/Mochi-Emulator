<div align="center">
  <img src="docs/images/mochi-icon.png" alt="Mochi Emulator app icon" width="144">
  <h1>Mochi Emulator</h1>
  <p>A handheld console emulator for Android.</p>
  <p><strong>Game Boy · Game Boy Color · Game Boy Advance · Nintendo DS</strong></p>
  <p><a href="#features">Features</a> · <a href="#supported-systems">Supported systems</a> · <a href="#development">Development</a> · <a href="#licensing">Licensing</a></p>
</div>

---

Mochi brings classic handheld games into a single Android application, with a modern library, customizable touch controls, local saves, and experimental multiplayer.

**Project status:** active development. Official signed releases are not yet available. Compatibility, performance, and online multiplayer are still being validated.

## Preview

<div align="center">
  <img src="docs/images/library-portrait.png" alt="Mochi game library in portrait orientation" width="230">
  <p><sub>Development build running on an Android virtual device. The interface is shown in French.</sub></p>
</div>

## Supported systems

| System | Emulation core | Status |
| --- | --- | --- |
| Game Boy (GB) | mGBA | Development |
| Game Boy Color (GBC) | mGBA | Development |
| Game Boy Advance (GBA) | mGBA | Development |
| Nintendo DS (NDS) | melonDS | Experimental |

mGBA is the unified core for Game Boy, Game Boy Color, and Game Boy Advance. Gambatte is no longer included in the current source tree. Nintendo DSi and Nintendo DS local wireless multiplayer are not currently supported.

## Features

- Import individual ROM files or folders using Android's system file picker.
- Organize a local game library with automatic and manual cover artwork, search, favorites, and playtime tracking.
- Play in portrait or landscape with configurable on-screen controls.
- Save progress using in-game saves and offline quick saves.
- Customize colors, themes, opacity, and control size.
- Adjust audio, vibration, language, and FPS display.
- Experiment with multiplayer using supported link-cable games.

### Multiplayer

Link Cable emulation is experimental. Game Boy and Game Boy Color offer two-player play on one device using the new mGBA integration. Compatible GB, GBC, and GBA games can use direct Bluetooth or network connections between devices; physical-device testing of GB/GBC Link remains pending. Network sessions require a reachable address and an invitation code. There is no public relay or matchmaking service.

When upgrading from a Gambatte-based build, back up in-game saves for both players before testing. Older Gambatte save states are not compatible with mGBA.

Nintendo DS online play is experimental and opt-in through Nintendo Wi-Fi Connection compatibility using [Kaeru WFC](https://kaeru.world/projects/wfc). Games must support that service. Online sessions block cheat activation; Mochi also records cheat use per save and blocks WFC for marked saves. This cannot identify modifications made outside Mochi or before the protection was introduced.

## Requirements

- Android 7.0 (API 24) or later.
- ARM64 or ARMv7 device; x86-64 is included in designated CI test builds.
- OpenGL ES 3.0-compatible device.
- Game files that you are entitled to use and adequate local storage.

Mochi does not provide commercial games, ROM downloads, or copyrighted console firmware. Bring your own lawful game files.

## Installation

The project is currently in pre-release development. No official APK has been published.

When official releases become available, use the signed APK from the project's GitHub Releases page. A raw unsigned release APK cannot be installed on Android. Development and release packages use different application IDs, and updates must preserve the signing certificate. Do not uninstall an existing build before backing up any important local saves.

## Development

Mochi is written in Kotlin and Jetpack Compose, with C/C++ emulation cores integrated through JNI. Its Android project separates the application, shared services, UI features, and emulation implementations.

| Directory | Responsibility |
| --- | --- |
| `app/` | Android entry point, game library, and player integration |
| `core/` | Common types, preferences, database, input, and shared services |
| `features/` | Library, player, appearance, game details, and settings |
| `emulation/` | mGBA and melonDS integrations |
| `.github/` | CI and validation scripts |
| `docs/` | Project documentation and third-party license texts |

Build requirements include JDK 17 or 21, Android SDK 35, NDK 26.1.10909125, CMake 3.22.1, and the Gradle wrapper. Native sources are retrieved at pinned revisions by the source preparation scripts.

For complete setup, Windows workflows, CI, and troubleshooting, see [BUILDING.md](BUILDING.md) (French). Please review the [release checklist](docs/RELEASING.md) before distributing builds.

## Reporting issues

When opening an issue, include the build version, Android version, device model, console, expected behavior, and steps to reproduce. Avoid including private logs, save files, or ROMs unless they are essential and safe to share.

## Licensing

Mochi integrates independently developed emulation engines and libraries. See [Third-party notices](THIRD_PARTY_NOTICES) and the [license review](docs/LICENSING.md) for exact upstream revisions, notices, and outstanding distribution requirements.

The current source integrates mGBA and melonDS. The removal of Gambatte simplifies the licensing review, but a project-wide license and official binary distribution remain pending verification of the exact bundled dependencies and their distribution requirements.

Mochi is an independent project and is not affiliated with Nintendo. All third-party trademarks belong to their respective owners.
