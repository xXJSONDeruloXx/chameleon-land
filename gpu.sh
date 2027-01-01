#!/bin/bash
set -euo pipefail
repo=$PWD
target=aarch64-linux-gnu
dest="$repo/out/system/gpu"
if [ "${1:-64}" = 32 ]; then
 CHAM_SYSROOT=${CHAM_SYSROOT32:-}
 target=arm-linux-gnueabihf
 dest+=32
fi
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
archive="$repo/out/sources/DD-Turnip-v1.8.0-source.tar.xz"
echo "2daa393bc4ffbd6593ab129042196da77fdd19b00061445904e9554762fc5801  $archive" | sha256sum -c -
cd "$work"
tar xf "$archive"
src=$work/DD-Turnip-v1.8.0-source
(
 cd "$src"
 python3 drivers/scripts/apply_patches.py linux "$src/mesa"
 patch -p1 -d mesa < "$repo/offscreen.patch"
)
sysroot=${CHAM_SYSROOT:-$work/sysroot}
if [ -z "${CHAM_SYSROOT:-}" ]; then
 if [ "$target" = arm-linux-gnueabihf ]; then
    sed 's/arm64/armhf/g' "$src/drivers/scripts/linux_sysroot.sh" >sysroot.sh
 else
    cp "$src/drivers/scripts/linux_sysroot.sh" sysroot.sh
 fi
 bash sysroot.sh "$sysroot"
fi
awk '/^INI$/{p=0} /^\[binaries\]/{p=1} p' "$src/drivers/scripts/build_linux.sh" |
 sed "s|\$\(sysroot\)|$sysroot|g;s|\$(command -v wayland-scanner)|$(command -v wayland-scanner)|g" >cross.ini
if [ "$target" = arm-linux-gnueabihf ]; then
 sed -i "s/aarch64-linux-gnu/$target/g;s/'aarch64'/'arm'/g;s|_link_args = \\[|_link_args = ['-L$sysroot/usr/lib/$target',|" cross.ini
fi
meson setup gpu-release "$src/mesa" --cross-file cross.ini --buildtype=release -Dvulkan-drivers=freedreno -Dfreedreno-kmds=kgsl -Dgallium-drivers=zink -Dplatforms= -Dopengl=true -Dgbm=disabled -Dglx=disabled -Degl=enabled -Dgles1=enabled -Dgles2=enabled -Dllvm=disabled -Dvulkan-layers= -Dtools= -Dvideo-codecs= -Dxmlconfig=disabled -Dglvnd=disabled -Dshared-glapi=enabled
ninja -C gpu-release -j"${JOBS:-6}"
mkdir -p gputest
src=$PWD/gpu-release/src
for f in "$src"/egl/libEGL.so.1.0.0 "$src"/mesa/glapi/es?api/libGLES*.so.*.0 "$src"/gallium/targets/dri/libgallium-*.so "$src"/freedreno/vulkan/libvulkan_freedreno.so;do
 name=$(readelf -d "$f"|awk -F'[][]' '/SONAME/{print $2}')
 $target-strip "$f" -o "gputest/${name:-$(basename "$f")}"
done
$target-gcc ${CHAM_CFLAGS:-} -O2 "$repo/eglcheck.c" -Wl,--allow-shlib-undefined -L gputest -l:libEGL.so.1 -l:libGLESv2.so.2 -o gputest/check
echo '{"file_format_version":"1.0.0","ICD":{"library_path":"libvulkan_freedreno.so","api_version":"1.4.0"}}' >gputest/kgsl.json
mkdir -p "$dest"
cp gputest/* "$dest/"
