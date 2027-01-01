#!/bin/bash
set -euo pipefail
repo=$PWD
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p out/system/suspend out/sources
archive=$repo/out/sources/dmtcp.tar.gz
rev=5163a3d15e75b63341eba2e613434f455364ce8a
cd "$work"
if [ ! -e "$archive" ]; then
 git init -q upstream
 git -C upstream fetch --depth=1 https://github.com/dmtcp/dmtcp.git "$rev"
 git -C upstream archive --prefix=dmtcp/ --format=tar.gz -o "$archive" FETCH_HEAD
fi
gzip -cd "$archive" >source.tar
echo "3305ec4ebbb12f5fa9521fb8e7283bb1066de7a2d3359ebb4900f044485bf040  source.tar" | sha256sum -c -
tar xf source.tar
cd dmtcp
patch -p1 < "$repo/suspend.patch"
pages=4096
out="$repo/out/system/suspend"
if [ "${1:-64}" = 16k ]; then
 pages=16384
 out="$repo/out/system/suspend16"
 mkdir -p "$out"
 sed -i 's/stackArea.size + 4095/stackArea.size + (MTCP_PAGE_SIZE - 1)/;s/stackArea.size - 4095/stackArea.size - (MTCP_PAGE_SIZE - 1)/' src/processinfo.cpp
fi
python3 "$repo/cross.py" "$pages"
if [ "${1:-64}" = 32 ]; then
 # The ARMHF timer hooks resolve glibc's time64 entry points.
 export CPPFLAGS="${CPPFLAGS:-} -D_TIME_BITS=64 -D_FILE_OFFSET_BITS=64"
 patch -p1 < "$repo/suspend32.patch"
 out="$repo/out/system/suspend32"
 mkdir -p "$out"
 cc="arm-linux-gnueabihf-gcc ${CHAM_CFLAGS:-}"
 host=(--host=arm-linux-gnueabihf --build=x86_64-linux-gnu)
 bash configure-arm "${host[@]}" --prefix=/cham-snap CC="$cc" CXX="arm-linux-gnueabihf-g++ ${CHAM_CFLAGS:-}"
 sed -i 's|^#define ELF_INTERPRETER .*|#define ELF_INTERPRETER "/lib/ld-linux-armhf.so.3"|' include/config.h
 sed -i 's/-fno-stack-protector -g -O0/-fno-stack-protector -g -O2 -marm -fno-builtin/' src/mtcp/Makefile
 make -j6 ARM_HOST=yes LIBS=-latomic
 touch src/mtcp/main.c
 make -C src/mtcp ARM_HOST=yes LDFLAGS=-Wl,-Ttext-segment=0x100000
 for f in bin/dmtcp_{command,coordinator,launch,restart} bin/mtcp_restart lib/dmtcp/libdmtcp.so;do
    arm-linux-gnueabihf-strip "$f" -o "$out/${f##*/}"
 done
 $cc -O2 "$repo/waitgpu.c" -o "$out/waitgpu"
 dash="$repo/out/sources/dash.tar.gz"
 if [ ! -e "$dash" ]; then
    curl -fsSL https://deb.debian.org/debian/pool/main/d/dash/dash_0.5.12.orig.tar.gz -o "$dash"
 fi
 echo "6a474ac46e8b0b32916c4c60df694c82058d3297d8b385b74508030ca4a8f28a  $dash" | sha256sum -c -
 mkdir ../dash
 cd ../dash
 tar xf "$dash" --strip-components=1
 CC="$cc" ./configure "${host[@]}" --disable-lineno
 make -j6
 arm-linux-gnueabihf-strip src/dash -o "$out/dash"
 cp COPYING "$out/COPYING.dash"
 exit
fi
bash configure-arm --host=aarch64-linux-gnu --build=x86_64-linux-gnu --prefix=/cham-snap
sed -i 's|^#define ELF_INTERPRETER .*|#define ELF_INTERPRETER "/lib/ld-linux-aarch64.so.1"|' include/config.h
make -j6 HOST_IS_AARCH64=aarch64 LIBS=-latomic
# RetroArch is ET_EXEC at 0x400000.
touch src/mtcp/main.c
make -C src/mtcp HOST_IS_AARCH64=aarch64 LDFLAGS=-Wl,-Ttext-segment=0x100000
make HOST_IS_AARCH64=aarch64 LIBS=-latomic install DESTDIR="$work/install"
grep -qx "#define MTCP_PAGE_SIZE $pages" include/config.h
aarch64-linux-gnu-gcc -O2 "$repo/waitgpu.c" -o "$out/waitgpu"
cp COPYING COPYING.LESSER "$out"
cd "$work/install/cham-snap"
for f in bin/dmtcp_{command,coordinator,launch,restart} bin/mtcp_restart lib/dmtcp/libdmtcp.so;do
 aarch64-linux-gnu-strip "$f" -o "$out/${f##*/}"
done
