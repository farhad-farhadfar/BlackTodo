#!/usr/bin/env python3
"""Package the final APK: merge aapt2 link output + classes.dex into one zip
with resources.arsc stored uncompressed and 4-byte aligned (API 30+ rule).

Writes the ZIP by hand so the arsc data offset is provably 4-aligned."""
import struct
import sys
import zipfile
import zlib

LFH_SIG = 0x04034B50
CDH_SIG = 0x02014B50
EOCD_SIG = 0x06054B50

def compress(data):
    co = zlib.compressobj(9, zlib.DEFLATED, -15)
    return co.compress(data) + co.flush()

def main(src_apk, dex_path, out_apk):
    entries = []
    with zipfile.ZipFile(src_apk) as z:
        for info in z.infolist():
            if info.is_dir():
                continue
            data = z.read(info.filename)
            ct = zipfile.ZIP_STORED if info.filename == "resources.arsc" else zipfile.ZIP_DEFLATED
            entries.append([info.filename, ct, data])

    with open(dex_path, "rb") as f:
        entries.append(["classes.dex", zipfile.ZIP_DEFLATED, f.read()])

    out_parts = []
    central = []
    offset = 0
    for name, ct, data in entries:
        raw_name = name.encode("utf-8")
        if ct == zipfile.ZIP_DEFLATED:
            blob = compress(data)
            method = 8
        else:
            blob = data
            method = 0
        crc = zlib.crc32(data) & 0xFFFFFFFF
        csize = len(blob)
        usize = len(data)

        extra = b""
        if method == 0 and name == "resources.arsc":
            pad = (4 - ((offset + 30 + len(raw_name)) % 4)) % 4
            extra = b"\x00" * pad

        header = struct.pack(
            "<IHHHHHIIIHH", LFH_SIG, 20, 0, method, 0, 0,
            crc, csize, usize, len(raw_name), len(extra))
        local = header + raw_name + extra + blob
        out_parts.append(local)

        central.append(struct.pack(
            "<IHHHHHHIIIHHHHHII", CDH_SIG, 20, 20, 0, method, 0, 0,
            crc, csize, usize, len(raw_name), 0, 0, 0, 0,
            (0o600 << 16), offset) + raw_name)
        offset += len(local)

    cd_start = offset
    cd = b"".join(central)
    out_parts.append(cd)
    out_parts.append(struct.pack(
        "<IHHHHIIH", EOCD_SIG, 0, 0, len(entries), len(entries), len(cd), cd_start, 0))

    with open(out_apk, "wb") as f:
        for part in out_parts:
            f.write(part)
    print(f"packaged {out_apk} ({len(entries)} entries, {sum(len(p) for p in out_parts)} bytes)")

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3])
