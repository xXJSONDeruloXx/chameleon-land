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
# Apply the link flags to both the Android executable and its freestanding loader.
dir=out/sources/tools/proot
sed -e 's|-z,noexecstack|-z,noexecstack,-z,max-page-size=16384|' \
    -e '/^PATH=.*make -C/i sed -i "s/-z,noexecstack/-z,noexecstack,-z,max-page-size=16384/" "$WORK/proot/src/GNUmakefile"' \
    -e '/local name=.*primary=/a\  if [[ -f "$HERE/../../$name" ]]; then primary="file://$HERE/../../$name"; fi' \
    "$dir/build.sh" >"$dir/build-pages.sh"
bash "$dir/build-pages.sh" out/lib/arm64-v8a
rm -f "$dir/build-pages.sh"
