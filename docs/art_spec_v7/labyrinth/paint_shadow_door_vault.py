"""The Shadow vaults' door (user: 「門不好看 要畫就要做整面牆的方塊」): one picture over the 5 x 6 round-topped arch in
front of each vault's gate wall, as the Sky's door, instead of a grid of 13 little door cubes.

Material brief
1. What: SR2's labyDoorShadow_bronze, the bronze Shadow door of the Hub and the Terrarium vaults: the same door as
   the Sky's (paint_shadow_door_sr2.py: sunburst lunette, green-ringed emblem on a crossbar, a grille of bars) cast
   in bronze, standing in the vault's own arch of voussoirs.
2. Surface: cast bronze, the labyrinth_brass ramp B0..B6 (as the Strand court doors' rings): lit edges on the bars
   and rim, darker grain clusters; the sunburst and the green ring glow as on the Sky door. Open: the grille is drawn
   up, the lunette, emblem and crossbar stay (rows 0..2) and the green ring brightens.
3. Real world: a cast-bronze church portal grille with a tympanum.
4. Vanilla anchor: block/iron_bars (cutout bars, gaps clear), block/copper_grate for bronze values.

Run from the worktree root (add --write to write the textures, models and the door's blockstate):

    python -I docs/art_spec_v7/labyrinth/paint_shadow_door_vault.py [--write]
"""
import importlib.util
import json
import math
import os
import sys
from PIL import Image

ROOT = os.getcwd()
HERE = os.path.join(ROOT, "docs/art_spec_v7/labyrinth")


def load(name):
    spec = importlib.util.spec_from_file_location(name, os.path.join(HERE, name + ".py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


sr2 = load("paint_shadow_door_sr2")
sty = load("paint_shadow_door_styles")
B0, B1, B2, B3, B3b, B4, B5 = sty.B0, sty.B1, sty.B2, sty.B3, sty.B3b, sty.B4, sty.B5
# the Sky door's carved stone becomes bronze; no gold spilt at its foot
sr2.STONE = {"hi": B5, "light": B4, "base": B3, "grain": B3b, "mid": B2, "dark": B1, "line": B0}
sr2.gold = lambda x, y, c, extra: c
W, H = sr2.W, sr2.H


def in_arch(x, y):
    """The picture's own outline: the lunette's circle over the square below (outside it the cells are cut away, user:
    「上角改透明」, so the stone of the reveal behind shows round the round top). ShadowSundialDoorBlock's shapes follow
    the same outline."""
    return y + 0.5 >= sr2.CY or math.hypot(x + 0.5 - sr2.CX, y + 0.5 - sr2.CY) <= sr2.R_ARCH


def paint(opened):
    img = sr2.paint()
    px = img.load()
    for y in range(H):
        for x in range(W):
            fx, fy = x + 0.5, y + 0.5
            if not in_arch(x, y):
                px[x, y] = (0, 0, 0, 0)   # cutout: clear, never half-clear
            elif opened and y >= 45 and math.hypot(fx - sr2.EX, fy - sr2.EY) > 13.2:   # the emblem stays whole
                px[x, y] = (0, 0, 0, 0)
            elif opened and px[x, y][:3] in (sr2.GREEN["base"], sr2.GREEN["dark"]):
                px[x, y] = (*sr2.GREEN["light"], 255)
    return img


def dump_crlf(path, obj):
    with open(path, "w", encoding="utf-8", newline="") as f:
        f.write((json.dumps(obj, indent=2) + "\n").replace("\n", "\r\n"))


def write():
    tex, models, states = (os.path.join(ROOT, "src/main/resources/assets/mcslime", d) for d in ("textures/block", "models/block", "blockstates"))
    for opened in (False, True):
        name = "shadow_sundial_door_vault" + ("_open" if opened else "")
        sheet = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
        sheet.paste(paint(opened), (0, 0))
        sheet.save(os.path.join(tex, name + ".png"))
        for part in range(1, 31):
            c, r = (part - 1) % 5, (part - 1) // 5
            uv = lambda col: [col * 2, r * 2, col * 2 + 2, r * 2 + 2]
            dump_crlf(os.path.join(models, f"{name}_{part}.json"), {
                "parent": "minecraft:block/block",
                "render_type": "minecraft:cutout",
                "textures": {"door": f"mcslime:block/{name}", "particle": f"mcslime:block/{name}"},
                "elements": [{"from": [0, 0, 7], "to": [16, 16, 9], "faces": {
                    "south": {"uv": uv(c), "texture": "#door"},
                    "north": {"uv": uv(4 - c), "texture": "#door"}}}]})
    path = os.path.join(states, "shadow_sundial_door.json")
    with open(path, encoding="utf-8") as f:
        variants = json.load(f)["variants"]
    for axis in ("x", "z"):
        for opened in ("false", "true"):
            for part in range(31):
                key = f"axis={axis},open={opened},part={part},style=vault"
                if part == 0:
                    variants[key] = {"model": f"mcslime:block/shadow_sundial_door_{'on' if opened == 'true' else 'off'}"}
                    continue
                v = {"model": f"mcslime:block/shadow_sundial_door_vault{'_open' if opened == 'true' else ''}_{part}"}
                if axis == "z":
                    v["y"] = 90
                variants[key] = v
    dump_crlf(path, {"variants": variants})
    print("variants", len(variants))


if __name__ == "__main__":
    if "--write" in sys.argv:
        write()
    prev = Image.new("RGBA", (W * 12 + 30, H * 6 + 20), (40, 44, 60, 255))
    for i, o in enumerate((False, True)):
        prev.alpha_composite(paint(o).resize((W * 6, H * 6), Image.NEAREST), (10 + i * (W * 6 + 10), 10))
    out = os.path.join(ROOT, "build/previews/shadow_door_vault.png")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    prev.save(out)
    print("wrote", out)
