#!/bin/bash
set -euo pipefail
repo=$PWD
mkdir -p out/sources out/system/sdl3 out/system/licenses
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
archive=$repo/out/sources/sdl3.tar.gz
if [ ! -f "$archive" ]; then
    git clone --depth 1 --branch release-3.4.22 https://github.com/libsdl-org/SDL.git upstream
    git -C upstream archive --format=tar.gz HEAD -o "$archive"
fi
gzip -dc "$archive" >source.tar
echo "cec4545496eeb4ce1368ff4e09acb2492b101938ebdfdbeac8a947cf45bb1b05  source.tar" | sha256sum -c -
mkdir SDL3
tar xf source.tar -C SDL3
patch -d SDL3 -p1 < "$repo/sdl-clock.patch"
cmake -S SDL3 -B sdlbuild -G Ninja \
    -DCMAKE_SYSTEM_NAME=Linux \
    -DCMAKE_SYSTEM_PROCESSOR=aarch64 \
    -DCMAKE_C_COMPILER=aarch64-linux-gnu-gcc \
    -DCMAKE_BUILD_TYPE=Release \
    -DSDL_UNIX_CONSOLE_BUILD=ON \
    -DSDL_SHARED=ON \
    -DSDL_STATIC=OFF \
    -DSDL_OFFSCREEN=ON \
    -DSDL_X11=OFF \
    -DSDL_WAYLAND=OFF \
    -DSDL_KMSDRM=OFF \
    -DSDL_ALSA=OFF \
    -DSDL_PIPEWIRE=OFF \
    -DSDL_PULSEAUDIO=OFF \
    -DSDL_OPENGL=OFF \
    -DSDL_OPENGLES=ON \
    -DSDL_VULKAN=OFF \
    -DSDL_TEST_LIBRARY=OFF \
    -DSDL_EXAMPLES=OFF \
    -DSDL_TESTS=OFF \
    -DSDL_HIDAPI=OFF \
    -DSDL_LIBUDEV=OFF \
    -DSDL_IBUS=OFF \
    -DSDL_DBUS=OFF \
    -DSDL_JACK=OFF \
    -DSDL_SNDIO=OFF \
    -DCMAKE_DISABLE_FIND_PACKAGE_PkgConfig=ON
ninja -C sdlbuild -j6
cp SDL3/LICENSE.txt "$repo/out/system/licenses/SDL3.txt"
aarch64-linux-gnu-strip sdlbuild/libSDL3.so -o "$repo/out/system/sdl3/libSDL3.so.0"
