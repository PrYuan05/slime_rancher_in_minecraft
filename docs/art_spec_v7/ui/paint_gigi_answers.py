"""琪琪對話的選項按鈕：平常、選到、和選到時左邊的三角。自己畫的像素，形狀和配色照 SR2 對話選項。

參考：使用者錄影 2026-12-20 033259，3:09.5 和 3:14.0（琪琪本人和兩個選項）。
SR2 量到的：選到時底 #126752、邊 #60f991、三角 #d03782 加白邊、字 #2b4053；選單的奶油色 #eddec8。
按鈕高 100 px、圓角 50 px、綠邊 12 px、三角 48x72 px。這裡一格介面像素約 5 px。

python -X utf8 -I docs/art_spec_v7/ui/paint_gigi_answers.py
"""
import json
import pathlib

from PIL import Image

OUT = pathlib.Path(__file__).resolve().parents[3] / "src/main/resources/assets/mcslime/textures/gui/sprites/gigi"
W, H, BORDER = 40, 20, 9
# 圓角：由上往下每一列往內縮幾格，左右、上下都對稱
INSET = [6, 4, 3, 2, 1, 1, 0, 0, 0, 0]

# 奶油色和模組其他介面的按鈕同一個（client/screen/CreamButton）
CREAM = dict(edge="#c8b27c", edge_low="#a68a63", light="#fffae6", base="#f6ebcb", low="#eaddb9", deep="#d8c79f")
GREEN = dict(edge="#60f991", edge_light="#a4ffb4", edge_low="#35c983", light="#1b7a5b", base="#126752", low="#0f584d", deep="#0c4745")
PINK = dict(rim="#fbf6ee", rim_low="#dfd3d6", light="#e25795", base="#d03782", low="#b02d7b")


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def inside(x, y, ring):
    """在往內縮 ring 圈的膠囊裡。"""
    def pill(px, py):
        if not (0 <= py < H):
            return False
        i = INSET[min(py, H - 1 - py)]
        return i <= px < W - i
    return all(pill(x + dx, y + dy) for dx in range(-ring, ring + 1) for dy in range(-ring, ring + 1) if abs(dx) + abs(dy) <= ring)


def pill(rim, colour):
    im = Image.new("RGBA", (W, H))
    for y in range(H):
        for x in range(W):
            if inside(x, y, 0):
                im.putpixel((x, y), rgb(colour(x, y, inside(x, y, rim))))
    return im


def cream(x, y, body):
    c = CREAM
    if not body:
        return c["edge"] if y < H - 4 else c["edge_low"]
    if not inside(x, y - 1, 1) or y == 1:
        return c["light"]
    if not inside(x, y + 1, 1):
        return c["deep"]
    return c["low"] if not inside(x, y + 2, 1) else c["base"]


def green(x, y, body):
    c = GREEN
    if not body:
        if not inside(x, y - 1, 0):
            return c["edge_light"]
        return c["edge_low"] if not inside(x, y + 1, 0) else c["edge"]
    if not inside(x, y - 1, 2):
        return c["deep"]
    if not inside(x, y + 1, 2):
        return c["light"]
    return c["base"]


def pointer():
    """朝右的三角，白邊 1 格。"""
    rows = [2, 4, 5, 7, 8, 9, 10, 10, 9, 8, 7, 5, 4, 2]
    im = Image.new("RGBA", (10, len(rows)))
    full = lambda x, y: 0 <= y < len(rows) and (1 if y in (0, len(rows) - 1) else 0) <= x < rows[y]
    core_at = lambda x, y: all(full(x + dx, y + dy) for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)))
    for y, w in enumerate(rows):
        for x in range(w):
            if not full(x, y):
                continue
            if core_at(x, y):
                c = PINK["light"] if not core_at(x, y - 1) else PINK["low"] if not core_at(x, y + 1) else PINK["base"]
            else:
                c = PINK["rim"] if full(x, y + 1) else PINK["rim_low"]
            im.putpixel((x, y), rgb(c))
    return im


def panel(w, h, inset, edge, low, light, base, deep):
    """圓角的框：外框、上緣亮、下緣暗。"""
    im = Image.new("RGBA", (w, h))
    n = len(inset)

    def ok(x, y):
        if not 0 <= y < h:
            return False
        i = inset[y] if y < n else inset[h - 1 - y] if h - 1 - y < n else 0
        return i <= x < w - i
    for y in range(h):
        for x in range(w):
            if ok(x, y):
                rim = not all(ok(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                c = (low if y > h // 2 and not ok(x, y + 1) else edge) if rim else light if not ok(x, y - 2) else deep if not ok(x, y + 2) else base
                im.putpixel((x, y), rgb(c))
    return im


def more():
    """右下角朝下的小三角：還有下一頁。"""
    im = Image.new("RGBA", (9, 6))
    for y in range(5):
        for x in range(y, 9 - y):
            im.putpixel((x, y), rgb(PINK["base"] if y else PINK["light"]))
    return im


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    slices = {"gui": {"scaling": {"type": "nine_slice", "width": W, "height": H, "border": BORDER, "stretch_inner": True}}}
    for name, im in (("answer", pill(1, cream)), ("answer_chosen", pill(2, green))):
        im.save(OUT / f"{name}.png")
        (OUT / f"{name}.png.mcmeta").write_bytes((json.dumps(slices, indent=2) + "\n").replace("\n", "\r\n").encode())
    pointer().save(OUT / "pointer.png")
    # 對話框和名牌（使用者 2026-12-27 看過的樣本，圖 80）
    c = CREAM
    for name, im, border in (("box", panel(32, 32, [9, 6, 4, 3, 2, 2, 1, 1, 1], c["edge"], c["edge_low"], c["light"], c["base"], c["deep"]), 10),
                             ("name", panel(24, 17, [6, 4, 3, 2, 1, 1], "#1c205c", "#16184a", "#5c66c4", "#343c8c", "#262c70"), 7)):
        im.save(OUT / f"{name}.png")
        cut = {"gui": {"scaling": {"type": "nine_slice", "width": im.width, "height": im.height, "border": border, "stretch_inner": True}}}
        (OUT / f"{name}.png.mcmeta").write_bytes((json.dumps(cut, indent=2) + "\n").replace("\n", "\r\n").encode())
    more().save(OUT / "more.png")


if __name__ == "__main__":
    main()
