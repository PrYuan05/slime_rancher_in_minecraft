"""Home portal pad (user 2026-12-19: 小型 teleporter 如 home teleporter 改成 teleporter 的造型，但底部要修顏色與材質).

Since 2026-12-25 docs/art_spec_v7/facilities/build_small_gadgets.py paints the pad. This one is kept as a record; do not run it, it would paint over the new one.

The home portal now uses the teleporter's half-height pad model (teleporter_shell). Its texture is teleporter.png
recoloured, rank for rank, into the home portal's own material (home_portal_side/top.png): the navy frame becomes the
pale lavender stone, the grey metal trim a darker lilac-grey, and the pink accents the home portal's violet.

    python -I docs/art_spec_v7/gadgets/paint_home_portal_pad.py
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
TEX = ROOT / "src/main/resources/assets/mcslime/textures/block"

MAP = {
    # navy frame (dark -> light)  ->  home stone (dark -> light)
    "1f223e": "8f88a0", "2a2e45": "9b94aa", "2c3050": "c0b7c9", "3b4362": "d1c7d8",
    # grey metal trim  ->  darker lilac-grey, lightest edge to the stone's highlight
    "6a6c82": "6f6688", "7d8296": "827a9a", "9299aa": "aea6ba", "a7b0bf": "e2d7e7",
    # pink accents  ->  home violet
    "ea4cc4": "926bdb", "f263c2": "c08ef5", "f2ade0": "d8a7f5",
}


def hexrgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def main():
    src = Image.open(TEX / "teleporter.png").convert("RGBA")
    out = src.copy()
    px = out.load()
    missing = set()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            key = "%02x%02x%02x" % (r, g, b)
            if key not in MAP:
                missing.add(key)
                continue
            px[x, y] = hexrgb(MAP[key]) + (a,)
    assert not missing, "unmapped colours: %s" % sorted(missing)
    out.save(TEX / "home_portal_pad.png")
    print("wrote", TEX / "home_portal_pad.png")


if __name__ == "__main__":
    main()
