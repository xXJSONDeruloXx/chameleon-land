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
python3 "$repo/cross.py"
bash configure-arm --host=aarch64-linux-gnu --build=x86_64-linux-gnu --prefix=/cham-snap
sed -i 's|^#define ELF_INTERPRETER .*|#define ELF_INTERPRETER "/lib/ld-linux-aarch64.so.1"|' include/config.h
make -j6 HOST_IS_AARCH64=aarch64 LIBS=-latomic
# RetroArch is ET_EXEC at 0x400000.
touch src/mtcp/main.c
make -C src/mtcp HOST_IS_AARCH64=aarch64 LDFLAGS=-Wl,-Ttext-segment=0x100000
make HOST_IS_AARCH64=aarch64 LIBS=-latomic install DESTDIR="$work/install"
out="$repo/out/system/suspend"
cp COPYING COPYING.LESSER "$out"
cd "$work/install/cham-snap"
for f in bin/dmtcp_{command,coordinator,launch,restart} bin/mtcp_restart lib/dmtcp/libdmtcp.so;do
 aarch64-linux-gnu-strip "$f" -o "$out/${f##*/}"
done
