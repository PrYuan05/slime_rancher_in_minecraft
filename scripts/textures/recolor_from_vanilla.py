"""Rank recolouring (texture-crafter method C): keep a vanilla texture's pixel structure and
replace its tones with a hue-shifted ramp built for the new material.

Every pixel's luminance rank in the vanilla image picks a tone from the target ramp, so the
vanilla clusters, cracks and light direction survive while the colour becomes ours.
Highlights rotate toward yellow and lose saturation; shadows rotate toward blue/violet.

Usage (repo root):  python -I scripts/textures/recolor_from_vanilla.py <client.jar>
Backs up every file it overwrites to .texture_backups/<timestamp>_recolor/.
"""
import colorsys, io, shutil, sys, time, zipfile
from pathlib import Path
from PIL import Image

TEX = Path("src/main/resources/assets/mcslime/textures/block")

# Offsets in HLS lightness for a 6-tone two-tier block ramp: 4 structural anchors + 2 micro tones.
BLOCK_STEPS = [-0.21, -0.13, -0.06, -0.02, 0.05, 0.12]
WARM, COOL = 55 / 360, 250 / 360


def toward(h, target, amount):
    d = ((target - h + 0.5) % 1) - 0.5
    step = min(abs(d), amount)
    return (h + step * (1 if d > 0 else -1)) % 1


def ramp(hex_mid, steps=BLOCK_STEPS, sat=1.0, cool_target=COOL):
    r, g, b = (int(hex_mid[i:i + 2], 16) / 255 for i in (1, 3, 5))
    h, l, s = colorsys.rgb_to_hls(r, g, b)
    out = []
    for dl in steps:
        t = dl / max(abs(x) for x in steps)            # -1 .. 1
        hh = toward(h, WARM, 15 / 360 * t) if t > 0 else toward(h, cool_target, 22 / 360 * -t)
        ss = s * sat * (1 - 0.22 * t) if t > 0 else min(0.9, s * sat * (1 + 0.15 * -t))
        ll = min(0.92, max(0.06, l + dl))
        rgb = colorsys.hls_to_rgb(hh, ll, max(0.0, min(0.9, ss)))
        out.append(tuple(max(8, min(247, int(round(v * 255)))) for v in rgb))
    return out


def lum(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def recolor(src: Image.Image, pal):
    src = src.convert("RGBA")
    if src.height > src.width:
        src = src.crop((0, 0, src.width, src.width))
    px = list(src.getdata())
    opaque = sorted({round(lum(p)) for p in px if p[3] > 0})
    n = len(pal)
    def tone(p):
        i = opaque.index(round(lum(p)))
        return pal[min(n - 1, int(i * n / len(opaque)))]
    out = Image.new("RGBA", src.size)
    out.putdata([tone(p) + (p[3],) if p[3] > 0 else (0, 0, 0, 0) for p in px])
    return out


# target -> (vanilla skeleton, base colour, saturation scale)
JOBS = {
    # fruit tree bark: side + top ring, each from its own vanilla species
    "cuberry_log": ("spruce_log", "#4C5E80", 1.0),
    "cuberry_log_top": ("spruce_log_top", "#8E86B8", 0.9),
    "mint_mango_log": ("jungle_log", "#7C8B58", 1.0),
    "mint_mango_log_top": ("jungle_log_top", "#C8D49A", 0.9),
    "pogofruit_log": ("cherry_log", "#6B4A70", 1.0),
    "pogofruit_log_top": ("cherry_log_top", "#C9A3C8", 0.9),
    "phase_lemon_log": ("birch_log", "#D2C9AE", 0.9),
    "phase_lemon_log_top": ("birch_log_top", "#EADFB4", 0.9),
    "polaricherry_log": ("pale_oak_log", "#98A6BA", 1.0),
    "polaricherry_log_top": ("pale_oak_log_top", "#D6E2EE", 0.9),
    "pomegranite_log": ("mangrove_log", "#7C3F37", 1.0),
    "pomegranite_log_top": ("mangrove_log_top", "#C98F78", 0.9),
    "prickle_pear_log": ("acacia_log", "#8C8650", 1.0),
    "prickle_pear_log_top": ("acacia_log_top", "#D6CC8C", 0.9),
    "kookadoba_log": ("dark_oak_log", "#47342A", 1.0),
    "kookadoba_log_top": ("dark_oak_log_top", "#9C7A58", 0.9),
    # resource-node shells
    "sr2_part_rock": ("tuff", "#8E8C92", 1.0),
    "sr2_part_dark": ("deepslate", "#3C3F4E", 1.0),
    "sr2_part_hive": ("honeycomb_block", "#D9992E", 1.0),
    "sr2_part_wood": ("oak_log", "#7A5434", 1.0),
}

# node contents: amethyst crystal facets in each resource's own colour
RESOURCE_BASE = {
    "jellystone": "#E9568E", "radiant_ore": "#5FCFD8", "strange_diamond": "#5AA4DC",
    "black_indigonium": "#2E4672", "aqua_glass": "#4FBBCB", "tin_petal": "#93A3BC",
    "lava_dust": "#D2702A", "slime_fossil": "#7A7598", "perfect_snowflake": "#6CCBEE",
    "drift_crystal": "#D9A6E8", "silky_sand": "#D9AE70", "dream_bubble": "#B394F0",
    "primordy_oil": "#9A4ACC", "deep_brine": "#2E9F98", "magma_comb": "#E06A1E",
    "buzz_wax": "#D8BE92", "sun_sap": "#E6A02A", "royal_jelly": "#6A3CB4", "wild_honey": "#E3A84E",
}
CRYSTAL_STEPS = [-0.24, -0.15, -0.07, 0.0, 0.08, 0.17]   # gems: higher contrast than rock


def main(jar):
    backup = Path(".texture_backups") / f"{time.strftime('%Y%m%d_%H%M%S')}_recolor"
    backup.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(jar) as z:
        def vanilla(name):
            return Image.open(io.BytesIO(z.read(f"assets/minecraft/textures/block/{name}.png")))
        def write(name, img):
            dst = TEX / f"{name}.png"
            if dst.exists():
                shutil.copy2(dst, backup / dst.name)
            img.save(dst)
            print("wrote", name)
        for name, (skel, base, sat) in JOBS.items():
            write(name, recolor(vanilla(skel), ramp(base, sat=sat)))
        crystal = vanilla("amethyst_block")
        for rid, base in RESOURCE_BASE.items():
            write(f"node_res_{rid}", recolor(crystal, ramp(base, CRYSTAL_STEPS)))
    print("backups in", backup)


if __name__ == "__main__":
    main(sys.argv[1])
