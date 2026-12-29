#!/usr/bin/env python3
"""Generate fallback PNG launcher icons for Future."""
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT_DIRS = [
    ROOT / "app/src/main/res/mipmap-mdpi",
    ROOT / "app/src/main/res/mipmap-hdpi",
    ROOT / "app/src/main/res/mipmap-xhdpi",
    ROOT / "app/src/main/res/mipmap-xxhdpi",
    ROOT / "app/src/main/res/mipmap-xxxhdpi",
]
SIZES = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}


def png(width, height, rgba_rows):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    raw = b"".join(b"\x00" + bytes(row) for row in rgba_rows)
    return (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(raw, 9))
        + chunk(b"IEND", b"")
    )


def lerp(a, b, t):
    return int(a + (b - a) * t)


def draw(size):
    rows = []
    cx = cy = size / 2
    for y in range(size):
        row = []
        for x in range(size):
            nx = (x + 0.5) / size
            ny = (y + 0.5) / size
            # midnight background
            r, g, b, a = 7, 11, 20, 255
            dx, dy = nx - 0.5, ny - 0.5
            dist = (dx * dx + dy * dy) ** 0.5
            if dist < 0.46:
                r, g, b = 16, 24, 44
            if dist < 0.30:
                r, g, b = 21, 32, 58
            # antenna
            if abs(nx - 0.5) < 0.018 and 0.16 < ny < 0.28:
                r, g, b = 103, 232, 249
            if (nx - 0.5) ** 2 + (ny - 0.16) ** 2 < 0.018 ** 2:
                r, g, b = 34, 211, 238
            # head
            if (nx - 0.5) ** 2 + (ny - 0.40) ** 2 < 0.13 ** 2:
                r, g, b = 226, 232, 240
            # visor
            if 0.36 < nx < 0.64 and 0.36 < ny < 0.46:
                r, g, b = 15, 23, 42
            if 0.38 < nx < 0.62 and 0.375 < ny < 0.445:
                r, g, b = 34, 211, 238
            if (nx - 0.44) ** 2 + (ny - 0.41) ** 2 < 0.018 ** 2:
                r, g, b = 236, 254, 255
            if (nx - 0.56) ** 2 + (ny - 0.41) ** 2 < 0.018 ** 2:
                r, g, b = 236, 254, 255
            # body
            if 0.38 < nx < 0.62 and 0.54 < ny < 0.78:
                r, g, b = 129, 140, 248
            if 0.46 < nx < 0.54 and 0.60 < ny < 0.64:
                r, g, b = 34, 211, 238
            # legs
            if 0.42 < nx < 0.48 and 0.76 < ny < 0.88:
                r, g, b = 99, 102, 241
            if 0.52 < nx < 0.58 and 0.76 < ny < 0.88:
                r, g, b = 99, 102, 241
            row.extend([r, g, b, a])
        rows.append(row)
    return png(size, size, rows)


def main():
    data_by_size = {}
    for folder, size in SIZES.items():
        out_dir = ROOT / "app/src/main/res" / folder
        out_dir.mkdir(parents=True, exist_ok=True)
        blob = draw(size)
        (out_dir / "ic_launcher.png").write_bytes(blob)
        (out_dir / "ic_launcher_round.png").write_bytes(blob)
        data_by_size[size] = blob
    print("generated launcher pngs")


if __name__ == "__main__":
    main()
