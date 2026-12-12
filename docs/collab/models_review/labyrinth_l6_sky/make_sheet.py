"""L6 review sheet: SR2 | before | after for the Impossible Sky (spec 8.2), plus before | after for the shots SR2's
reference row has no match for. Run: python -I make_sheet.py <before_dir> <after_dir> (the labyrinth_l1_NN_l6_*.png
captures). Writes sheet_sr2.jpg and sheet_extra.jpg next to this script."""
import glob
import os
import sys

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
REF = os.path.join(HERE, "..", "..", "grey_labyrinth", "zones_ref.jpg")
W, H = 640, 360
# SR2 sky row tiles (zones_ref.jpg: 4 tiles of ~427 x 240 at y 288) and the shot that answers each
PAIRS = [(0, "8:14 Shadow 門（日月，30）", "l6_sundial_gate"), (1, "8:17 奶油色廢墟（雕像大道）", "l6_statue_avenue"),
         (2, "10:06 白塔與綠柏", "l6_white_tower"), (3, "10:09 圓形鋪面廣場", "l6_twin_island")]
EXTRA = [("整區俯視（東南）", "l6_overview_se"), ("整區俯視（西南）", "l6_overview_sw"), ("Twin Gordo 與回程台", "l6_twin_gordo"),
         ("Grey Labyrinth Portal 落地平台", "l6_portal_landing"), ("從 Twin 島看廣場", "l6_plaza_from_twin"),
         ("Shadow 門（東，20）", "l6_shadow_door_east"), ("Shadow 門（南，25）", "l6_shadow_door_south"), ("Shadow 門（西，40）", "l6_shadow_door_west"),
         ("Twin 雕像（大道上）", "l6_statue_twin")]

# round 2 (the user's review of #94): every Sky Shadow door straight on, and the avenue statue beside a villager
ROUND2 = [(0, "Shadow 門（日月，30）正面", "l6_door_front_sun"), (0, "Shadow 門（東，20）正面", "l6_door_front_east"),
          (0, "Shadow 門（南，25）正面", "l6_door_front_south"), (0, "Shadow 門（西，40）正面", "l6_door_front_west"),
          (None, "Twin 雕像與村民（人的高度）", "l6_statue_scale")]


def font(size):
    for f in ("C:/Windows/Fonts/msjh.ttc", "C:/Windows/Fonts/msyh.ttc", "C:/Windows/Fonts/arial.ttf"):
        if os.path.exists(f):
            return ImageFont.truetype(f, size)
    return ImageFont.load_default()


def shot(d, name):
    hits = sorted(glob.glob(os.path.join(d, "*_" + name + ".png")))
    if not hits:
        im = Image.new("RGB", (W, H), (40, 40, 48))
        ImageDraw.Draw(im).text((20, 20), "（沒有這張）", fill=(200, 200, 200), font=font(28))
        return im
    return Image.open(hits[-1]).convert("RGB").resize((W, H), Image.LANCZOS)


def sheet(rows, cols, out):
    f, small = font(30), font(24)
    top = 50
    img = Image.new("RGB", (len(cols) * (W + 10) + 10, top + len(rows) * (H + 46) + 10), (24, 24, 30))
    d = ImageDraw.Draw(img)
    for i, c in enumerate(cols):
        d.text((10 + i * (W + 10) + 8, 10), c, fill=(255, 230, 160), font=f)
    for r, (label, tiles) in enumerate(rows):
        y = top + r * (H + 46)
        d.text((18, y + 4), label, fill=(235, 235, 235), font=small)
        for i, t in enumerate(tiles):
            img.paste(t, (10 + i * (W + 10), y + 38))
    img.save(out, quality=90)
    print(out, img.size)


def main():
    before, after = sys.argv[1], sys.argv[2]
    ref = Image.open(REF).convert("RGB")
    rows = []
    for k, label, name in PAIRS:
        x0 = round(k * 1708 / 4)
        sr2 = ref.crop((x0 + 2, 290, x0 + 425, 528)).resize((W, H), Image.LANCZOS)
        rows.append((label, [sr2, shot(before, name), shot(after, name)]))
    sheet(rows, ["SR2", "改之前", "改之後"], os.path.join(HERE, "sheet_sr2.jpg"))
    sheet([(label, [shot(before, n), shot(after, n)]) for label, n in EXTRA], ["改之前", "改之後"], os.path.join(HERE, "sheet_extra.jpg"))
    if len(sys.argv) > 3:
        # python -I make_sheet.py <before> <after> <before_round2> <after_round2>
        b2, a2 = sys.argv[3], sys.argv[4]
        rows = []
        for k, label, name in ROUND2:
            if k is None:
                sr2 = Image.new("RGB", (W, H), (40, 40, 48))
                ImageDraw.Draw(sr2).text((20, 20), "（SR2 沒有這個角度）", fill=(200, 200, 200), font=font(28))
            else:
                x0 = round(k * 1708 / 4)
                sr2 = ref.crop((x0 + 2, 290, x0 + 425, 528)).resize((W, H), Image.LANCZOS)
            rows.append((label, [sr2, shot(b2, name), shot(a2, name)]))
        sheet(rows, ["SR2", "改之前（#94 第一版）", "改之後"], os.path.join(HERE, "sheet_round2.jpg"))


if __name__ == "__main__":
    main()
