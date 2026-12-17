"""Grey Labyrinth Portal comparison sheet: SR2 (mesh + icons) on the left, in game on the right.
Run from the repo root: python -I docs/collab/models_review/grey_labyrinth_portal/make_sheet.py <pad_both.png>"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

SR2 = Path('../../../sr2_resource/Assets')
SHOTS = Path('run/screenshots')
OUT = Path('docs/collab/models_review/grey_labyrinth_portal/compare_grey_labyrinth_portal.jpg')
F = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 20)
FS = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 16)
pad = Image.open(sys.argv[1]).convert('RGB')   # scratch render of mesh_telepadOneWay.glb: row 2 = shading only

W, H = 520, 293
def cell(im, w=W, h=H, nearest=False):
    im = im.convert('RGBA')
    bg = Image.new('RGBA', im.size, (40, 42, 52, 255)); bg.alpha_composite(im)
    im = bg.convert('RGB')
    r = min(w / im.width, h / im.height)
    im = im.resize((max(1, int(im.width * r)), max(1, int(im.height * r))), Image.NEAREST if nearest else Image.LANCZOS)
    c = Image.new('RGB', (w, h), (40, 42, 52)); c.paste(im, ((w - im.width) // 2, (h - im.height) // 2)); return c

rows = [
    ('外形（正面）', cell(pad.crop((0, 470, 360, 600))), 'SR2 mesh_telepadOneWay 正面（只有形狀，沒有材質）', cell(Image.open(SHOTS / 'glp_front.png')), '遊戲：正面，中央 1 格是方塊，三片格板蓋在周圍 3×3 上'),
    ('外形（斜上）', cell(pad.crop((1440, 360, 1800, 720))), 'SR2 斜上：三片三角格板、中央圓頂、浮環', cell(Image.open(SHOTS / 'glp_iso.png')), '遊戲：三片格板＋圓頂，環與光球沿用傳送器渲染（第 9 色）'),
    ('外形（正上）', cell(pad.crop((1080, 360, 1440, 720))), 'SR2 正上', cell(Image.open(SHOTS / 'glp_top.png')), '遊戲：正上'),
    ('大小', cell(Image.open(SR2 / 'UI/Textures/iconGadget/iconGadgetTeleportGreyLabyrinth.png')), 'SR2 圖示（顏色來源：深石板、灰環、青色節點）', cell(Image.open(SHOTS / 'glp_scale.png')), '遊戲：左 粉紅傳送器、中 本傳送門（約 3 格寬，SR2 約 2.8 m）、右 home portal'),
    ('物品圖示', cell(Image.open(SR2 / 'Texture2D/iconPediaHomeBlueprint.png')), 'SR2 藍圖圖示', cell(Image.open(SHOTS / 'glp_hotbar.png').crop((240, 428, 372, 476)), nearest=True), '遊戲快捷欄：傳送門（沿用 SR2 圖示）、藍圖（新畫 16 px）、home portal'),
    ('抵達', cell(Image.new('RGB', (16, 9), (40, 42, 52))), '（SR2 落點：灰色迷宮 Impossible Sky）', cell(Image.open(SHOTS / 'glp_landing.png')), '遊戲：站 1.5 秒後傳到不可能天空落點 (-21, 81, 108)'),
]
LW = 130
sheet = Image.new('RGB', (LW + W * 2 + 30, 50 + len(rows) * (H + 34)), (24, 24, 30))
d = ImageDraw.Draw(sheet)
d.text((LW + 10, 12), 'SR2 參考', font=F, fill=(255, 230, 120))
d.text((LW + W + 20, 12), '遊戲內（灰色迷宮傳送門）', font=F, fill=(140, 255, 170))
for i, (lab, a, ca, b, cb) in enumerate(rows):
    y = 50 + i * (H + 34)
    d.text((10, y + H // 2 - 10), lab, font=F, fill=(230, 230, 230))
    sheet.paste(a, (LW + 10, y)); sheet.paste(b, (LW + W + 20, y))
    d.text((LW + 10, y + H + 6), ca, font=FS, fill=(200, 200, 200))
    d.text((LW + W + 20, y + H + 6), cb, font=FS, fill=(200, 200, 200))
OUT.parent.mkdir(parents=True, exist_ok=True)
sheet.save(OUT, quality=88)
print(OUT, sheet.size)
