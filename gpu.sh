#!/bin/bash
set -euo pipefail
repo=$PWD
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
 bash "$src/drivers/scripts/linux_sysroot.sh" "$sysroot"
fi
awk '/^INI$/{p=0} /^\[binaries\]/{p=1} p' "$src/drivers/scripts/build_linux.sh" |
 sed "s|\$\(sysroot\)|$sysroot|g;s|\$(command -v wayland-scanner)|$(command -v wayland-scanner)|g" >cross.ini
meson setup gpu-release "$src/mesa" --cross-file cross.ini --buildtype=release -Dvulkan-drivers=freedreno -Dfreedreno-kmds=kgsl -Dgallium-drivers=zink -Dplatforms= -Dopengl=true -Dgbm=disabled -Dglx=disabled -Degl=enabled -Dgles1=enabled -Dgles2=enabled -Dllvm=disabled -Dvulkan-layers= -Dtools= -Dvideo-codecs= -Dxmlconfig=disabled -Dglvnd=disabled -Dshared-glapi=enabled
ninja -C gpu-release -j"${JOBS:-6}"
mkdir -p gputest
src=$PWD/gpu-release/src
for f in "$src"/egl/libEGL.so.1.0.0 "$src"/mesa/glapi/es?api/libGLES*.so.*.0 "$src"/gallium/targets/dri/libgallium-*.so "$src"/freedreno/vulkan/libvulkan_freedreno.so;do
 name=$(readelf -d "$f"|awk -F'[][]' '/SONAME/{print $2}')
 aarch64-linux-gnu-strip "$f" -o "gputest/${name:-$(basename "$f")}"
done
aarch64-linux-gnu-gcc -O2 "$repo/eglcheck.c" -Wl,--allow-shlib-undefined -L gputest -l:libEGL.so.1 -l:libGLESv2.so.2 -o gputest/check
echo '{"file_format_version":"1.0.0","ICD":{"library_path":"libvulkan_freedreno.so","api_version":"1.4.0"}}' >gputest/kgsl.json
mkdir -p "$repo/out/system/gpu"
cp gputest/* "$repo/out/system/gpu/"
