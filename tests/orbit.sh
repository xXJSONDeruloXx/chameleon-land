#!/bin/sh
set -eu
mkdir -p out
echo 'SECTIONS { . = 0x08000000; .text : { *(.start) *(.text*) *(.rodata*) } }' > out/orbit.ld
arm-none-eabi-gcc -mcpu=arm7tdmi -marm -O2 -ffreestanding -nostdlib -Wl,-T,out/orbit.ld tests/orbit.c -o out/orbit.elf
arm-none-eabi-objcopy -O binary out/orbit.elf out/QA.gba
python3 -c "p='out/QA.gba'; b=bytearray(open(p,'rb').read()); b[189]=(-sum(b[160:189])-25)%256; open(p,'wb').write(b.ljust(32768,b'\xff'))"
