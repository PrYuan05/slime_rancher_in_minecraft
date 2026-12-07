"""Generate textures/block/node_res_<id>.png for resource-node contents.

Each 16x16 texture is a faceted crystal/fluid pattern painted with a 4-tone palette
pulled from the resource's own item sprite, so a charged node visibly shows what it holds.
Usage: python -I scripts/textures/gen_node_resource_textures.py <assets/mcslime dir>
"""
import sys, colorsys
from pathlib import Path
from PIL import Image

IDS = ["jellystone", "radiant_ore", "strange_diamond", "black_indigonium", "aqua_glass", "tin_petal",
       "lava_dust", "slime_fossil", "perfect_snowflake", "drift_crystal", "silky_sand", "dream_bubble",
       "primordy_oil", "deep_brine", "magma_comb", "buzz_wax", "sun_sap", "royal_jelly", "wild_honey"]

def palette(img):
    import statistics
    px = [p[:3] for p in img.convert("RGBA").getdata() if p[3] > 200]
    hls = [colorsys.rgb_to_hls(*[c / 255 for c in p]) for p in px]
    # body colour = median of the saturated, non-outline, non-highlight pixels
    body = [c for c in hls if c[2] > 0.25 and 0.18 < c[1] < 0.88] or [c for c in hls if 0.12 < c[1] < 0.92] or hls
    body.sort(key=lambda c: c[1])
    h, l, s = body[len(body) // 2]
    def tone(dh, dl, ds):
        r = colorsys.hls_to_rgb((h + dh) % 1, max(0.05, min(0.95, l + dl)), max(0, min(1, s * ds)))
        return tuple(int(255 * v) for v in r)
    # hue-shifted ramp: shadows cooler, highlights warmer (Watt style)
    return tone(0.03, -0.20, 1.05), tone(0, -0.06, 1.0), tone(-0.02, 0.08, 0.95), tone(-0.04, 0.22, 0.75)

# 0=dark 1=mid 2=light 3=highlight ; diagonal facet layout, tiles seamlessly
PATTERN = [
    "1111222221111110",
    "1112222322111100",
    "1122223322211000",
    "1222233222111001",
    "2222332221110011",
    "2223322211100111",
    "2233222111001112",
    "2332221110011122",
    "3322211100111222",
    "3222111001112223",
    "2221110011122233",
    "2211100111222332",
    "2111001112223322",
    "1110011122233221",
    "1100111222332211",
    "1001112223322111",
]

def main(assets):
    assets = Path(assets)
    out = assets / "textures" / "block"
    for rid in IDS:
        pal = palette(Image.open(assets / "textures" / "item" / f"{rid}.png"))
        img = Image.new("RGBA", (16, 16))
        for y, row in enumerate(PATTERN):
            for x, ch in enumerate(row):
                img.putpixel((x, y), pal[int(ch)] + (255,))
        img.save(out / f"node_res_{rid}.png")
        print("wrote", rid, pal)

if __name__ == "__main__":
    main(sys.argv[1])
