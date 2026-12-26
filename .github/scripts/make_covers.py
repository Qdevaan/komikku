"""Draws covers for the test library. Usage: make_covers.py <folder> <count>"""

import colorsys
import struct
import sys
import zlib

WIDTH, HEIGHT = 200, 300


def chunk(kind: bytes, data: bytes) -> bytes:
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


def make_cover(index: int) -> bytes:
    rows = bytearray()
    for y in range(HEIGHT):
        part = y / HEIGHT
        color = colorsys.hls_to_rgb((index * 30 + 40 * part) / 360 % 1, 0.5 - 0.3 * part, 0.65)
        rows += b"\0" + bytes(int(value * 255) for value in color) * WIDTH
    header = struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(rows))) + chunk(b"IEND", b"")


for number in range(1, int(sys.argv[2]) + 1):
    with open(f"{sys.argv[1]}/{number}.png", "wb") as file:
        file.write(make_cover(number))
