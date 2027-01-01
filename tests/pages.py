"""Check ELF program headers of Android entry points and packaged ARM64 guest binaries."""
import struct
import sys
import zipfile


def check(name, data):
    if data[:4] != b"\x7fELF":
        return 0
    wide = data[4] == 2
    if not wide and not name.startswith("lib/"):
        return 0
    assert data[5] == 1, name
    table, = struct.unpack_from("<Q" if wide else "<I", data, 32 if wide else 28)
    stride, count = struct.unpack_from("<HH", data, 54 if wide else 42)
    found = False
    for i in range(count):
        row = struct.unpack_from("<IIQQQQQQ" if wide else "<8I", data, table + i * stride)
        if row[0] != 1:
            continue
        offset, address = row[2:4] if wide else row[1:3]
        assert row[-1] >= 16384 and (address - offset) % 16384 == 0, (name, row)
        found = True
    assert found, name
    return 1


with zipfile.ZipFile(sys.argv[1]) as apk:
    for name in ("libproot", "libproot-loader", "libproot-loader32", "libsupervise"):
        assert check("lib/" + name + ".so", apk.read("lib/arm64-v8a/" + name + ".so"))
    for component in ("mtcp_restart", "libdmtcp.so", "dmtcp_restart", "dmtcp_launch",
                      "dmtcp_coordinator", "dmtcp_command", "waitgpu"):
        a, b = (apk.read("assets/suspend" + suffix + "/" + component) for suffix in ("", "16"))
        if component == "libdmtcp.so":
            assert a != b, "expected separate checkpoint builds"
    total = sum(check(p, apk.read(p)) for p in apk.namelist() if p.startswith(("lib/", "assets/")))
    print(total, "aligned ELF files")
