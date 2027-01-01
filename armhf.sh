#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
ndk=${NDK:-$HOME/android-sdk/ndk/27.3.13750724}
tools="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
base=out/armhf
mkdir -p "$base/sys" "$base/proot" out/system out/lib/arm64-v8a
. out/sources/tools/proot/source.env
if ! test -f out/sources/proot.tar.gz; then
    curl -fsSL "https://github.com/termux/proot/archive/$PROOT_COMMIT.tar.gz" -o out/sources/proot.tar.gz
fi
echo "$PROOT_SHA256  out/sources/proot.tar.gz" | sha256sum -c -
tar -xzf out/sources/proot.tar.gz -C "$base/proot" --strip-components=1
src="$base/proot/src"
"$tools/armv7a-linux-androideabi26-clang" -I"$src" -O2 -fPIC -ffreestanding -fno-stack-protector -static -nostdlib \
    -Wl,--build-id=none,-Ttext=0x20000000,--rosegment,-z,noexecstack,-z,max-page-size=16384 -Wno-inline-asm \
    "$src/loader/loader.c" "$src/loader/assembly.S" -o out/lib/arm64-v8a/libproot-loader32.so
headers(){
    local file="$base/$1"
    if ! test -f "$file"; then
        curl -fsSL "https://archive.ubuntu.com/ubuntu/pool/main/c/cross-toolchain-base/$1" -o "$file"
    fi
    echo "$2  $file" | sha256sum -c -
    dpkg-deb -x "$file" "$base/sys"
}
headers libc6-dev-armhf-cross_2.39-0ubuntu8cross1_all.deb 31bb0a43b89d9e6e9d4f2b81d53376ad01e397653e6a834e00ac4129e0e48c44
headers linux-libc-dev-armhf-cross_6.8.0-25.25cross1_all.deb 1f83b9a486063b2daef0f21baf856b0cbb0b64eecf83b180434ab9190f6be8d8
bridge(){
    "$tools/clang" --target=armv7-linux-gnueabihf --sysroot="$PWD/$base/sys/usr/arm-linux-gnueabihf" -shared -fuse-ld=lld -fPIC -O3 -nostdlib \
        "$1" "$("$tools/armv7a-linux-androideabi28-clang" -print-libgcc-file-name)" -o "out/system/$2"
}
bridge sdl2.c sdl32.so
bridge miyoo.c miyoo.so
"$tools/clang" --target=armv7-linux-gnueabihf --sysroot="$PWD/$base/sys/usr/arm-linux-gnueabihf" -shared -fuse-ld=lld -fPIC -O3 -nostdlib \
    -idirafter "$tools/../sysroot/usr/include" mini_gl.c -Lout/system/gpu32 -l:libEGL.so.1 -l:libGLESv2.so.2 -o out/system/gpu32/mini_gl.so
