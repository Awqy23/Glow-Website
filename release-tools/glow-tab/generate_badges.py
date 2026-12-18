"""Build the 9x8 tab badge font and its restrained metallic shimmer."""
import json
import math
import struct
import zlib
from pathlib import Path

SIZE = (9, 8)
GLOW = (
    "..HHHHH..",
    ".HLWWWWS.",
    "HLWSSSS..",
    "HWL......",
    "HWL..WWWL",
    "HWL...HLW",
    ".HWLLLLWS",
    "..SSSSSS.",
)
FOUNDER = (
    "L...H...L",
    "WL.LWL.LW",
    "HWWWLWWWH",
    ".LHSSSHL.",
    ".LWW.SSL.",
    "..WL.WL..",
    "..LWWSL..",
    "...SLS...",
)
OWNER = (
    "H...H...H",
    "WH.HWH.HW",
    "WHWWLWWLW",
    ".WHHRHLW.",
    ".LHRWRLL.",
    "..LRRLL..",
    "..SSSSS..",
    "...S.S...",
)
SILVER = {"H": (244, 250, 255), "W": (255, 255, 255), "L": (205, 221, 246), "S": (126, 145, 180)}
GOLD = {"H": (255, 228, 149), "W": (255, 203, 91), "L": (229, 153, 43), "S": (152, 90, 30)}
VIOLET = {"H": (232, 206, 255), "W": (209, 146, 255), "L": (158, 95, 231), "S": (99, 50, 165)}
CROWN = {"H": (255, 242, 179), "W": (255, 187, 54), "L": (224, 113, 30),
         "R": (251, 67, 103), "S": (134, 54, 35)}
FONT_ROOT = Path(__file__).parent / "src/main/resources/assets/glow_tab"


def icon(pattern, palette, glint=None):
    rows = []
    for y, row in enumerate(pattern):
        pixels = []
        for x, token in enumerate(row):
            if token == ".":
                pixels.append(b"\x00\x00\x00\x00")
                continue
            rgb = palette[token]
            if glint is not None:
                distance = abs(x + y * 0.6 - glint)
                amount = 0.68 if distance < 0.72 else 0.23 if distance < 1.65 else 0
                finish = (255, 254, 228)
                rgb = tuple(round(channel + (target - channel) * amount) for channel, target in zip(rgb, finish))
            pixels.append(bytes((*rgb, 255)))
        rows.append(b"".join(pixels))
    return rows


def png_chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


def write_png(path, width, height, rows):
    data = b"".join(b"\x00" + row for row in rows)
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", header)
                     + png_chunk(b"IDAT", zlib.compress(data, level=9)) + png_chunk(b"IEND", b""))


def window_icon(size):
    scale = size // 12
    left = (size - SIZE[0] * scale) // 2
    top = (size - SIZE[1] * scale) // 2
    radius = max(3, size // 6)
    rows = []
    for y in range(size):
        row = bytearray()
        for x in range(size):
            corner_x = max(radius - x, x - (size - radius - 1), 0)
            corner_y = max(radius - y, y - (size - radius - 1), 0)
            distance = corner_x ** 2 + corner_y ** 2
            if distance > radius ** 2:
                row.extend((0, 0, 0, 0))
                continue
            symbol_x, symbol_y = (x - left) // scale, (y - top) // scale
            mark = GLOW[symbol_y][symbol_x] if 0 <= symbol_x < SIZE[0] and 0 <= symbol_y < SIZE[1] else "."
            if mark != ".":
                row.extend((*VIOLET[mark], 255))
            elif distance > (radius - 1) ** 2 or x in (0, size - 1) or y in (0, size - 1):
                row.extend((112, 78, 162, 255))
            else:
                row.extend((25 + (size - y) // 4, 17, 47 + (size - y) // 3, 255))
        rows.append(row)
    write_png(FONT_ROOT / f"textures/gui/window-{size}.png", size, size, rows)


def enchantment_glint(name, tint):
    size = 64
    rows = []
    for y in range(size):
        row = bytearray()
        for x in range(size):
            wave = (math.sin((2 * x + y) * math.tau / size) + 1) / 2
            thin = (math.sin((3 * x + 2 * y) * math.tau / size) + 1) / 2
            value = .10 + .67 * wave ** 3 + .22 * thin ** 9
            row.extend((*(round(channel * value) for channel in tint), 255))
        rows.append(row)
    write_png(FONT_ROOT / f"textures/gui/glint-{name}.png", size, size, rows)


def main():
    phases = list(range(0, 14, 2))
    symbols = [icon(GLOW, SILVER)]
    symbols += [icon(GLOW, GOLD, glint) for glint in [None, *phases]]
    symbols += [icon(FOUNDER, VIOLET)]
    tempered = {**VIOLET, "H": GOLD["H"], "W": GOLD["W"]}
    symbols += [icon(FOUNDER, tempered, glint) for glint in [None, *phases]]
    symbols.append(icon(OWNER, CROWN))
    width, height = SIZE
    for glyph in symbols:
        assert len(glyph) == height and all(len(row) == width * 4 for row in glyph)
    out = FONT_ROOT / "textures/font/badges.png"
    write_png(out, width * len(symbols), height, (b"".join(glyph[y] for glyph in symbols) for y in range(height)))
    for size in (16, 32, 48):
        window_icon(size)
    enchantment_glint("aurora", (199, 110, 255))
    enchantment_glint("gold", (255, 197, 92))
    enchantment_glint("ice", (92, 207, 255))
    providers = [{"type": "bitmap", "file": "glow_tab:font/badges.png", "ascent": 7, "height": 8,
                  "chars": ["".join(chr(0xE100 + i) for i in range(len(symbols)))]}]
    (FONT_ROOT / "font").mkdir(parents=True, exist_ok=True)
    (FONT_ROOT / "font/badges.json").write_text(json.dumps({"providers": providers}, indent=2) + "\n")


if __name__ == "__main__":
    main()
