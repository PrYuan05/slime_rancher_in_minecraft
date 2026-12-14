"""SR2 reference | before | after sheet, one row per subject, Traditional Chinese labels.
usage: python -I ref_sheet.py OUT.jpg TITLE NOTE row [row ...]
row = ref_png|ref_label|before_png|after_png|label   (ref_png may be '-' for "no SR2 frame"; before '-' for new)."""
import sys
from PIL import Image, ImageDraw, ImageFont

FONT = "C:/Windows/Fonts/msjh.ttc"


def font(sz):
    try:
        return ImageFont.truetype(FONT, sz)
    except OSError:
        return ImageFont.load_default()


out, title, note = sys.argv[1:4]
rows = [r.split("|") for r in sys.argv[4:]]
W, H = 620, 349
LBL, PAD = 58, 8
HEAD = 50 + 22 * len(note.split("\\n")) + 34
sheet = Image.new("RGB", (PAD * 4 + W * 3, HEAD + len(rows) * (H + LBL + PAD) + PAD), (24, 24, 30))
d = ImageDraw.Draw(sheet)
d.text((PAD, 8), title, font=font(30), fill=(240, 240, 240))
y0 = 50
for line in note.split("\\n"):
    d.text((PAD, y0), line, font=font(17), fill=(200, 200, 160))
    y0 += 22
for i, (h, c) in enumerate([("SR2 參考（裁切到主體）", (200, 200, 240)), ("改前", (220, 180, 180)), ("改後", (180, 220, 180))]):
    d.text((PAD + i * (W + PAD) + 8, HEAD - 26), h, font=font(20), fill=c)
y = HEAD
for ref, rlabel, before, after, label in rows:
    d.text((PAD, y + 2), label, font=font(20), fill=(235, 235, 235))
    d.text((PAD, y + 28), rlabel, font=font(15), fill=(170, 190, 230))
    for col, path in enumerate([ref, before, after]):
        x = PAD + col * (W + PAD)
        box = (x, y + LBL, x + W, y + LBL + H)
        if path and path != "-":
            im = Image.open(path).convert("RGB")
            s = min(W / im.width, H / im.height)
            im = im.resize((max(1, int(im.width * s)), max(1, int(im.height * s))))
            sheet.paste(im, (x + (W - im.width) // 2, y + LBL + (H - im.height) // 2))
        else:
            d.rectangle(box, outline=(90, 90, 90))
            msg = "沒有 SR2 畫面" if col == 0 else "（新增，改前沒有）"
            d.text((x + 20, y + LBL + H // 2 - 10), msg, font=font(18), fill=(150, 150, 150))
    y += H + LBL + PAD
sheet.save(out, quality=90)
print(out, sheet.size)
