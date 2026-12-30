# Licensing and distribution

Mochi is in development. This document records the current licensing review; it is not a new license grant or a statement that all combinations are cleared for binary redistribution.

## Pinned native dependencies

The exact versions used for Android builds come from [download_cores.sh](../download_cores.sh).

| Component | Upstream revision | License evidence |
| --- | --- | --- |
| Gambatte | [5ab5012](https://github.com/libretro/gambatte-libretro/tree/5ab5012179b54dd2f8c142f324d3e714c98cecac) | [GPL v2 license text](licenses/gambatte.txt); [core source header](https://github.com/libretro/gambatte-libretro/blob/5ab5012179b54dd2f8c142f324d3e714c98cecac/libgambatte/src/gambatte.cpp) specifies version 2 without an explicit later-version option |
| mGBA | [1c61b54](https://github.com/mgba-emu/mgba/tree/1c61b54208ca6266129d0f2394c04bd8c44f98c5) | [MPL 2.0](licenses/mgba.txt) |
| melonDS | [430de6b](https://github.com/melonDS-emu/melonDS/tree/430de6b2702bb93faa8c2004aff3fbd084db4a1e) | [GPL v3 license text](licenses/melonds.txt); [source header](https://github.com/melonDS-emu/melonDS/blob/430de6b2702bb93faa8c2004aff3fbd084db4a1e/src/NDS.cpp) permits version 3 or later |
| libslirp | [822342a](https://github.com/qemu/libslirp/tree/822342ad49160b59d73de802f2b93cb9d6ed0acc) | [Upstream license](licenses/libslirp.txt) and [copyright notice](licenses/libslirp-COPYRIGHT.txt) |
| melonDS Android library | [240e514](https://github.com/rafaelvcaetano/melonDS-android-lib/tree/240e514e9978a1bd3c9c50e00230075f5bf85072) | [GPL v3 license text](licenses/shim.txt); review the headers for the files actually incorporated |

The copied license texts are taken from the corresponding pinned upstream revisions. Individual files and bundled subcomponents may carry additional terms; retain the existing upstream copyright and license statements.

## Compatibility review

Gambatte includes source marked specifically GPL version 2, whereas melonDS includes source marked GPL version 3 or later. GPLv2-only and GPLv3 are incompatible for a single combined program without another grant or an applicable exception. See the [GNU license compatibility FAQ](https://www.gnu.org/licenses/gpl-faq.html#v2v3Compatibility). The use of separate Android native libraries does not by itself establish that the package is a mere aggregate.

Before an official distribution, establish which files and libraries are actually linked or combined, review the applicable grants and any exceptions, and decide on an appropriate licensing arrangement for Mochi's own code. If necessary, obtain permission from rights holders or change the affected component or integration. Do not assume that assigning GPLv3 to the entire current package resolves this issue.

## Release obligations

Before publishing an APK or AAB:

- Resolve the project-wide license and compatibility review.
- Preserve upstream notices and include the applicable license texts, including notices for transitive dependencies and packaged assets.
- Provide the required corresponding source for the exact distributed binary, with the build scripts, pinned revisions, local changes, and applicable installation information.
- Review changes to upstream files and identify their license terms.
- Check every packaged dependency and generated component against the final notices; this inventory is not yet a complete binary compliance audit.
- Do not distribute copyrighted ROMs, proprietary BIOS, or console firmware.

See [THIRD_PARTY_NOTICES](../THIRD_PARTY_NOTICES) for the existing dependency inventory and [RELEASING.md](RELEASING.md) for the other release gates.
