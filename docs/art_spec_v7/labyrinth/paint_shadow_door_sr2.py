"""The SR2 Shadow door (8:14 and the user's close-up): a 5 x 6 block arched door painted as one picture.

Material brief
1. What: the treasure-vault door of the Grey Labyrinth's Impossible Sky, set in a grey stone arch splashed with
   set gold. Its top is a lunette with a yellow sunburst, a round stone emblem with a glowing green ring and eight
   green points sits on a thick crossbar, and below it a grille of stone bars you can see through.
2. Surface: matte carved stone (bars, crossbar, emblem ring): soft clusters, no hard specular; the sunburst and the
   green ring read as glowing: high value, warm-shifted lights.
3. Real world: a Romanesque portal's tympanum sunburst over an iron-less stone grille (a cloister screen).
4. Vanilla anchor: block/iron_bars (cutout grille, 2 px planes, gaps fully clear) for the bars;
   block/ochre_froglight_side for the glow values of the sunburst.

The picture is 80 x 96 px (16 px a block): column c (0..4) runs along the door, row r (0..5) from the top. It is
laid into a 128 x 128 sheet at (0, 0). Outside the arch the top corners are filled with the frame's own stone
(sr2_soft_rock, tiled per block), so they melt into the arch blocks around them. Run from the worktree root:

    python -I docs/art_spec_v7/labyrinth/paint_shadow_door_sr2.py

Writes the texture, the 30 part models, the open (empty) model and the door's blockstate (part 0 keeps the old
cube door that Dream Land uses).
"""
import json
import math
import os
from PIL import Image

ROOT = os.getcwd()
TEX = os.path.join(ROOT, "src/main/resources/assets/mcslime/textures/block")
MODELS = os.path.join(ROOT, "src/main/resources/assets/mcslime/models/block")
STATES = os.path.join(ROOT, "src/main/resources/assets/mcslime/blockstates")

W, H = 80, 96
CX, CY, R_ARCH = 40.0, 40.0, 34.0      # the lunette's circle
EX, EY = 40.0, 42.0                     # the emblem's centre

# brown-grey carved stone, hue-shifted: lights warm, darks toward plum
STONE = {"hi": (176, 146, 120), "light": (160, 128, 104), "base": (138, 106, 87), "grain": (126, 96, 80),
         "mid": (110, 82, 70), "dark": (82, 58, 53), "line": (58, 38, 41)}
# the sunburst: glow background in three radius bands, rays with a lit left flank
GLOW_BG = [(214, 196, 92), (196, 178, 80), (172, 156, 70)]
RAY = {"light": (255, 238, 150), "base": (244, 212, 62), "dark": (206, 166, 42)}
GREEN = {"light": (182, 244, 122), "base": (122, 222, 74), "dark": (78, 166, 58)}
DISC = (42, 46, 44)
DISC_RIM = (30, 33, 34)
GOLD = {"light": (232, 150, 52), "base": (198, 108, 34), "dark": (150, 74, 30)}


def h(x, y, s=0):
    """A stable per-pixel hash in [0, 1)."""
    n = (x * 374761393 + y * 668265263 + s * 2147483647) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65536.0


def stone(x, y, lit):
    """Carved stone with small vertical grain clusters (2-4 px), lit = -1 dark side .. 1 light side."""
    if lit > 0:
        return STONE["light"]
    if lit < 0:
        return STONE["mid"]
    return STONE["grain"] if h(x // 2, y // 3, 7) < 0.3 else STONE["base"]


def paint():
    rock = Image.open(os.path.join(TEX, "sr2_soft_rock.png")).convert("RGBA")
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    for y in range(H):
        for x in range(W):
            fx, fy = x + 0.5, y + 0.5
            ra = math.hypot(fx - CX, fy - CY)
            re = math.hypot(fx - EX, fy - EY)
            in_arch = fy >= CY or ra <= R_ARCH
            c = None
            if not in_arch:
                c = rock.getpixel((x % 16, y % 16))[:3]
            elif fy < CY and ra > R_ARCH - 2.2:
                # the arch's own stone rim
                c = STONE["dark"] if ra > R_ARCH - 1.1 else STONE["mid"]
            # the emblem's little pointed cap
            elif 23 <= y <= 29 and abs(fx - EX) <= (y - 23) * 0.75 + 0.5:
                c = STONE["light"] if fx < EX else STONE["mid"]
                if y == 23:
                    c = STONE["hi"]
            elif re <= 13.2:
                c = emblem(fx, fy, re)
            elif 38 <= y <= 44:
                # the crossbar
                c = STONE["hi"] if y == 38 else STONE["dark"] if y == 44 else STONE["mid"] if y == 43 else stone(x, y, 0)
            elif fy < 38:
                c = lunette(fx, fy, re)
            else:
                c = grille(x, y)
            if c is not None:
                px[x, y] = (*c[:3], 255)
    return img


def emblem(fx, fy, r):
    ang = math.atan2(fy - EY, fx - EX)
    if r > 11.0:
        # the stone ring, lit from the top left
        lit = math.cos(ang + math.pi * 0.75)
        return STONE["hi"] if lit > 0.6 else STONE["light"] if lit > 0.1 else STONE["base"] if lit > -0.5 else STONE["mid"]
    if r > 9.8:
        return STONE["line"]
    # eight green points, pointing outward
    k = round(ang / (math.pi / 4))
    off = abs(ang - k * math.pi / 4) * r
    if 7.0 <= r <= 9.4 and off <= 1.9 * (9.4 - r) / 2.4 + 0.25:
        return GREEN["light"] if fy < EY - 2 else GREEN["base"]
    if 3.4 <= r <= 5.2:
        lit = math.cos(ang + math.pi * 0.75)
        return GREEN["light"] if lit > 0.5 else GREEN["dark"] if lit < -0.5 else GREEN["base"]
    return DISC_RIM if r > 8.8 or r < 2.0 else DISC


def lunette(fx, fy, r):
    ang = math.atan2(fy - EY, fx - EX)          # -pi (left) .. 0 (right), -pi/2 straight up
    for k in range(9):
        a = -math.pi + math.pi * (k + 0.5) / 9
        top = k == 4
        length = 33.0 if top else 29.0 if k % 2 == 0 else 23.0
        if r < 12.5 or r > length:
            continue
        hw = (4.6 if top else 3.6) * (1.0 - (r - 12.5) / (length - 12.5)) + 0.35
        off = (ang - a) * r
        if abs(off) <= hw:
            if abs(off) > hw - 0.9:
                return RAY["dark"]
            return RAY["light"] if off < 0 else RAY["base"]
    band = 0 if r < 19 else 1 if r < 27 else 2
    # soft glow clusters so the bands are not flat
    if h(int(fx) // 2, int(fy) // 2, 3) < 0.18 and band > 0:
        band -= 1
    return GLOW_BG[band]


def grille(x, y):
    """Below the crossbar: posts at the door's edges and five bars, clear gaps between them, set gold at the foot."""
    if y >= 91:
        c = STONE["hi"] if y == 91 else STONE["dark"] if y == 95 else stone(x, y, 0)
        return gold(x, y, c, 0.35)
    if x <= 2 or x >= 77:
        lit = 1 if x == 0 else -1 if x == 79 else 0
        return gold(x, y, STONE["line"] if x in (2, 77) else stone(x, y, lit), 0.0)
    for bx in (10, 25, 40, 55, 70):
        d = x - bx
        if -3 <= d <= 3:
            if y == 45:
                return STONE["line"]
            c = STONE["light"] if d == -3 else STONE["dark"] if d == 3 else STONE["mid"] if d == 2 else stone(x, y, 0)
            return gold(x, y, c, 0.0)
    return None


def gold(x, y, c, extra):
    """Set gold climbing the foot of the grille from the floor, in rounded tongues."""
    reach = 90 - 3 * h(x // 4, 0, 11) - 2 * h(x // 2, 1, 12) - 6 * extra
    if y >= reach:
        edge = y - reach
        return GOLD["light"] if edge < 1.0 else GOLD["dark"] if h(x // 2, y // 2, 13) < 0.25 else GOLD["base"]
    return c


def write_assets(img):
    sheet = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    sheet.paste(img, (0, 0))
    sheet.save(os.path.join(TEX, "shadow_sundial_door_sr2.png"))
    for part in range(1, 31):
        c, r = (part - 1) % 5, (part - 1) // 5
        uv = lambda col: [col * 2, r * 2, col * 2 + 2, r * 2 + 2]
        model = {
            "parent": "minecraft:block/block",
            "render_type": "minecraft:cutout",
            "textures": {"door": "mcslime:block/shadow_sundial_door_sr2", "particle": "mcslime:block/shadow_sundial_door_sr2"},
            "elements": [{
                "from": [0, 0, 7], "to": [16, 16, 9],
                "faces": {
                    # seen from the south, the picture runs west to east; from the north it is the mirrored column
                    "south": {"uv": uv(c), "texture": "#door"},
                    "north": {"uv": uv(4 - c), "texture": "#door"},
                },
            }],
        }
        with open(os.path.join(MODELS, f"shadow_sundial_door_sr2_{part}.json"), "w", encoding="utf-8") as f:
            json.dump(model, f, indent=2)
            f.write("\n")
    with open(os.path.join(MODELS, "shadow_sundial_door_sr2_open.json"), "w", encoding="utf-8") as f:
        json.dump({"textures": {"particle": "mcslime:block/shadow_sundial_door_sr2"}, "elements": []}, f, indent=2)
        f.write("\n")
    variants = {}
    for axis in ("x", "z"):
        for opened in ("false", "true"):
            for part in range(31):
                key = f"axis={axis},open={opened},part={part}"
                if part == 0:
                    variants[key] = {"model": f"mcslime:block/shadow_sundial_door_{'on' if opened == 'true' else 'off'}"}
                elif opened == "true":
                    variants[key] = {"model": "mcslime:block/shadow_sundial_door_sr2_open"}
                else:
                    v = {"model": f"mcslime:block/shadow_sundial_door_sr2_{part}"}
                    if axis == "z":
                        v["y"] = 90
                    variants[key] = v
    with open(os.path.join(STATES, "shadow_sundial_door.json"), "w", encoding="utf-8") as f:
        json.dump({"variants": variants}, f, indent=2)
        f.write("\n")


if __name__ == "__main__":
    picture = paint()
    write_assets(picture)
    preview = Image.new("RGBA", (W * 6 + 20, H * 6 + 20), (40, 44, 60, 255))
    big = picture.resize((W * 6, H * 6), Image.NEAREST)
    preview.alpha_composite(big, (10, 10))
    out = os.environ.get("PREVIEW", os.path.join(ROOT, "build/shadow_door_sr2_preview.png"))
    os.makedirs(os.path.dirname(out), exist_ok=True)
    preview.save(out)
    print("wrote", out)
