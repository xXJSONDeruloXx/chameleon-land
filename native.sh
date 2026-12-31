#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export NDK="${NDK:-$HOME/android-sdk/ndk/27.3.13750724}"
mkdir -p out/sources out/lib/arm64-v8a
rev=eabcfc7b74e34b364050c6449a3e233d9eb1b774
if ! test -f out/sources/tools/proot/build.sh; then
    git init -q out/dd
    git -C out/dd fetch --depth=1 --filter=blob:none https://github.com/Droid-Deck/DroidDeck.git "$rev"
    git -C out/dd archive "$rev" tools/proot | tar xf - -C out/sources
fi
bash out/sources/tools/proot/build.sh out/lib/arm64-v8a
