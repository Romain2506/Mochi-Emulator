# Release checklist

Official releases are not yet open. Keep development artifacts separate from public downloadable releases.

## Validation

- Compile the debug APK, release APK, and app bundle.
- Pass the unit, lint, JNI consistency, and Android instrumentation checks.
- Verify startup in portrait and landscape, native libraries, save persistence, and input.
- Test multiplayer with two real devices, including the supported GB/GBC/GBA link modes and Nintendo DS WFC where applicable.
- Review dependency and CodeQL findings. Repair confirmed issues or document evidence for any specific false positive; do not disable the security gates.
- Resolve the [licensing review](LICENSING.md), retain notices, and prepare the corresponding source.

## Android signing and upgrades

Keep the existing package IDs, signing keys, and Android version-code sequence.

| Channel | Package ID | Signed CI artifact |
| --- | --- | --- |
| Development | `com.mochi.emulator.debug` | `mochi-debug-updates` |
| Release | `com.mochi.emulator` | `mochi-release-updates` |

The isolated signing job runs only after the required Android checks. The release channel also requires the remaining release gates to pass. Verify the signed APK's certificate fingerprint, package ID, version code and checksum before distribution. The unsigned files in `mochi-packages` are diagnostic outputs, not official installers.

## Publish only when approved

1. Confirm all validation and licensing gates are satisfied.
2. Select the version and prepare release notes.
3. Attach only the verified signed assets and provide corresponding source as required.
4. Verify the published download and in-place update on the matching channel.

Never publish signing keys, passwords, private logs, or protected game files. A temporary development signing key must not be used for production releases.
