#!/bin/bash
set -euo pipefail
repo=$PWD
mkdir -p out/sources out/system/gpu out/system/licenses/vulkan
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
fetch(){
 local name=$1 project=$2 commit=$3 hash=$4
 shift 4
 local archive="$repo/out/sources/$name.tar.gz"
 if [ ! -f "$archive" ]; then
    git init -q "$name-git"
    git -C "$name-git" fetch --depth=1 "https://github.com/$project.git" "$commit"
    git -C "$name-git" archive --format=tar.gz -o "$archive" FETCH_HEAD "$@"
 fi
 gzip -dc "$archive" >source.tar
 echo "$hash  source.tar"|sha256sum -c -
 mkdir "$name"
 tar xf source.tar -C "$name"
}
fetch droiddeck-vk Droid-Deck/DroidDeck 6f77218de3b4ce67a74b8811eddc90b915aa0500 5d20dc4f5791e3a191dbe25fd178e8aa3ae37e70ae294d53f16ac65ed140e35b tools/snapshot/{vkshim,build.sh} LICENSE
fetch vulkan-headers KhronosGroup/Vulkan-Headers ca4ece43971296ea761ab4d80425b2bdc142db71 d5a64603b755e86af0b28692231d4415a7a5490ef21010b6e3d08e52bf296740 include registry/vk.xml LICENSE.md LICENSES
vk=$work/vulkan-headers
cp -r "$vk"/LICENSE* droiddeck-vk/LICENSE "$repo/out/system/licenses/vulkan/"
cp -r droiddeck-vk/tools/snapshot/vkshim .
# This section of the pinned build script provides just the display typedefs.
source <(sed -n '31,53p' droiddeck-vk/tools/snapshot/build.sh)
python3 vkshim/gen.py "$vk/registry/vk.xml" >/dev/null
patch -d vkshim -p1 < "$repo/vulkan.patch"
target=aarch64-linux-gnu
dest="$repo/out/system/gpu"
if [ "${1:-64}" = 32 ]; then
 target=arm-linux-gnueabihf
 dest+=32
 patch -d vkshim -p1 < "$repo/vulkan32.patch"
fi
mkdir -p "$dest"
$target-gcc ${CHAM_CFLAGS:-} -shared -fPIC -fvisibility=hidden -O2 -Wno-incompatible-pointer-types -Wno-discarded-qualifiers \
 -I"$vk/include" -Iplatform -Ivkshim vkshim/vkshim.c vkshim/vkshim_gen.c -ldl -lpthread -latomic -o libvkshim.so
$target-strip libvkshim.so -o "$dest/libvkshim.so"
