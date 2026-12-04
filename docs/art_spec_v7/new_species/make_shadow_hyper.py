"""Shadow / Hyper 的貼圖產生器（由既有 Yolky 身體貼圖、Twin 結晶與生怪蛋重新上色）。

SR2 維基頁面（wiki.gg）只寫 Shadow＝黑色、微半透明、白色眼睛；Hyper 的外觀頁面是空的，
所以 Hyper 的配色是本專案自行設計（電光黃綠），不是原作考據。
用法：python3 docs/art_spec_v7/new_species/make_shadow_hyper.py   （從專案根目錄）
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
A = ROOT / "src/main/resources/assets/mcslime/textures"

RAMPS = {
    # (暗, 中, 亮) —— Shadow：近黑帶一點藍紫；Hyper：電光萊姆黃
    "shadow": [(0x02, 0x02, 0x05), (0x08, 0x07, 0x12), (0x1A, 0x16, 0x2C), (0x4A, 0x42, 0x68)],
    "hyper": [(0x1E, 0x6A, 0x1E), (0x4C, 0xC8, 0x2C), (0xB6, 0xF0, 0x3C), (0xFA, 0xFF, 0x9A)],
}
ALPHA_MULT = {"shadow": 0.78, "hyper": 1.0}


def ramp(name, t):
    r = RAMPS[name]
    t = max(0.0, min(1.0, t)) * (len(r) - 1)
    i = min(int(t), len(r) - 2)
    f = t - i
    return tuple(round(r[i][k] * (1 - f) + r[i + 1][k] * f) for k in range(3))


def recolor(src, dst, name, alpha_floor=0):
    im = Image.open(src).convert("RGBA")
    px = im.load()
    lums = [max(px[x, y][:3]) / 255 for y in range(im.height) for x in range(im.width) if px[x, y][3]]
    lo, hi = min(lums), max(lums)
    span = max(1e-3, hi - lo)
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if not a:
                continue
            t = (max(r, g, b) / 255 - lo) / span
            c = ramp(name, t)
            px[x, y] = (*c, max(alpha_floor, round(a * ALPHA_MULT[name])) if a < 255 else a)
    dst.parent.mkdir(parents=True, exist_ok=True)
    im.save(dst)


for name in ("shadow", "hyper"):
    recolor(A / "entity/slime/yolky_slime.png", A / f"entity/slime/{name}_slime.png", name, 110)
    recolor(A / "item/twin_plort.png", A / f"item/{name}_plort.png", name)
    recolor(A / "item/plort3d/twin_plort.png", A / f"item/plort3d/{name}_plort.png", name)
    recolor(A / "item/twin_slime_spawn_egg.png", A / f"item/{name}_slime_spawn_egg.png", name)
    print("wrote", name)
