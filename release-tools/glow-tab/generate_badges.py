"""Build the 9x8 tab badge font and its restrained metallic shimmer."""
import json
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
    data = b"".join(b"\x00" + b"".join(glyph[y] for glyph in symbols) for y in range(height))
    png = b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", struct.pack(">IIBBBBB", width * len(symbols), height, 8, 6, 0, 0, 0))
    png += png_chunk(b"IDAT", zlib.compress(data, level=9)) + png_chunk(b"IEND", b"")
    out = FONT_ROOT / "textures/font/badges.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(png)
    providers = [{"type": "bitmap", "file": "glow_tab:font/badges.png", "ascent": 7, "height": 8,
                  "chars": ["".join(chr(0xE100 + i) for i in range(len(symbols)))]}]
    (FONT_ROOT / "font").mkdir(parents=True, exist_ok=True)
    (FONT_ROOT / "font/badges.json").write_text(json.dumps({"providers": providers}, indent=2) + "\n")


if __name__ == "__main__":
    main()
