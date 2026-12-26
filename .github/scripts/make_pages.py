"""Draws the pages of a comic for the test library. Usage: make_pages.py <folder> <count>"""

import struct
import sys
import zlib

WIDTH, HEIGHT = 600, 900


def chunk(kind: bytes, data: bytes) -> bytes:
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


def make_page(number: int) -> bytes:
    pixels = bytearray(b"\xff" * (WIDTH * HEIGHT))
    middle = 280 + number * 10
    # Left, top, right and bottom. The two in the middle are next to each other.
    panels = [
        (30, 30, 570, 280),
        (middle + 10, 300, 570, 580),
        (30, 300, middle - 10, 580),
        (30, 600, 570, 870),
    ]
    for order, (left, top, right, bottom) in enumerate(panels, 1):
        for y in range(top, bottom):
            start = y * WIDTH
            if y < top + 3 or y >= bottom - 3:
                pixels[start + left : start + right] = bytes(right - left)
            else:
                pixels[start + left : start + left + 3] = bytes(3)
                pixels[start + right - 3 : start + right] = bytes(3)
        # As many circles as the place of the panel in the order to read them
        for index in range(order):
            center_x, center_y, radius = left + 40 + index * 50, (top + bottom) // 2, 20
            for y in range(center_y - radius, center_y + radius):
                half = int((radius**2 - (y - center_y) ** 2) ** 0.5)
                start = y * WIDTH + center_x
                pixels[start - half : start + half] = bytes(2 * half)
    rows = b"".join(b"\0" + bytes(pixels[y * WIDTH : (y + 1) * WIDTH]) for y in range(HEIGHT))
    header = struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 0, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b"")


for number in range(1, int(sys.argv[2]) + 1):
    with open(f"{sys.argv[1]}/{number:03}.png", "wb") as file:
        file.write(make_page(number))
