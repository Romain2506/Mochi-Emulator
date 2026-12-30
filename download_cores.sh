#!/usr/bin/env bash
set -euo pipefail
export GIT_TERMINAL_PROMPT=0
cd "$(dirname "$0")"

fetch_core() {
    local name=$1 repo=$2 revision=$3
    local dir="${4:-emulation/$name/src/main/cpp/$name}"
    if [[ -e "$dir" || -L "$dir" ]]; then
        if [[ -d "$dir/.git" && "$(git -C "$dir" rev-parse HEAD)" == "$revision" ]]; then
            if [[ "${GITHUB_ACTIONS:-}" == true ]]; then
                test -z "$(git -C "$dir" status --porcelain --ignored --untracked-files=all)" || {
                    echo "Unexpected changes in cached $name checkout" >&2
                    return 1
                }
                echo "Verified $name at $revision"
            else
                echo "Keeping existing checkout of $name including local edits"
            fi
            return
        fi
        echo "Preserving existing sources at $dir. Cannot verify revision $revision." >&2
        return 1
    fi
    mkdir -p "$dir"
    git -C "$dir" init -q
    for attempt in 1 2 3; do
        if git -C "$dir" -c credential.helper= fetch --no-tags --depth=1 "https://github.com/$repo.git" "$revision"; then
            git -C "$dir" checkout --detach "$revision"
            return
        fi
        sleep 5
    done
    echo "Fetch failed for $name" >&2
    return 1
}

fetch_core gambatte libretro/gambatte-libretro 5ab5012179b54dd2f8c142f324d3e714c98cecac
fetch_core mgba mgba-emu/mgba 1c61b54208ca6266129d0f2394c04bd8c44f98c5
fetch_core melonds melonDS-emu/melonDS 430de6b2702bb93faa8c2004aff3fbd084db4a1e

net=emulation/melonds/src/main/cpp/net
fetch_core libslirp qemu/libslirp 822342ad49160b59d73de802f2b93cb9d6ed0acc "$net/libslirp"
fetch_core shim rafaelvcaetano/melonDS-android-lib 240e514e9978a1bd3c9c50e00230075f5bf85072 "$net/shim"
