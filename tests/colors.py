"""Build original NES and SNES input probes. Press A to latch a new color, B to reset."""
from pathlib import Path
import struct

def build(snes):
    rom = bytearray(32768)
    def emit(code):
        image.extend(bytes.fromhex(code))
    image = bytearray()
    emit("78 d8 a2 ff 9a")
    if snes:
        emit("a9 80 8d 00 21 a9 00 8d 2c 21 8d 2d 21 8d 00 42")
        emit("a9 1f 85 00 85 01")
    else:
        emit("a9 00 8d 00 20 8d 01 20 2c 02 20 10 fb 2c 02 20 10 fb")
        emit("a9 21 85 00")
    loop = len(image)
    emit("a9 01 8d 16 40 a9 00 8d 16 40")
    if snes:
        # SNES serial order B Y Select Start Up Down Left Right A
        emit("ad 16 40 29 01 f0 04 a9 1f 85 01 a2 07 ad 16 40 ca d0 fa")
        emit("ad 16 40 29 01 f0 04 a9 60 85 01")
        emit("2c 12 42 30 fb 2c 12 42 10 fb")
        emit("a9 00 8d 21 21 a5 00 8d 22 21 a5 01 8d 22 21 a9 0f 8d 00 21")
    else:
        emit("ad 16 40 29 01 f0 04 a9 26 85 00")
        emit("ad 16 40 29 01 f0 04 a9 21 85 00")
        emit("2c 02 20 10 fb a9 3f 8d 06 20 a9 00 8d 06 20 a5 00 8d 07 20")
    image.extend(struct.pack("<BH", 0x4c, 0x8000+loop))
    rom[:len(image)] = image
    rom[-6:] = b"\x00\x80"*3
    if snes:
        rom[0x7fc0:0x7fdc] = b"CHAMELEON INPUT TEST "+bytes([0x20,0,5,0,1,0,0])
        checksum = (sum(rom)+510)&65535
        struct.pack_into("<HH", rom, 0x7fdc, 65535-checksum, checksum)
        return rom
    return b"NES\x1a\x02\x01"+bytes(10)+rom+bytes(8192)

if __name__ == "__main__":
    for ext in ["nes", "sfc"]:
        Path("out/QA."+ext).write_bytes(build(ext=="sfc"))
