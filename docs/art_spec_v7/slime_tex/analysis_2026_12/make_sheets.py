"""Build the slime appearance analysis sheets (run from the repo root):
    python -I docs/art_spec_v7/slime_tex/analysis_2026_12/make_sheets.py <out_dir>
Rows: SR2 in-game | SR2 wiki icon | mod in-game (front) | mod texture on the 3D body (3/4, back, top) | issues.
Needs run/shots_audit/front/audit_<id>_slime.png (MCSLIME_CAPTURE_STAGE=audit_all).
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent))
import findings as FD  # noqa: E402
import slime_body_preview as BP  # noqa: E402

TEX = Path('src/main/resources/assets/mcslime/textures/entity/slime')
SHOTS = Path('run/shots_audit/front')
FONT = 'C:/Windows/Fonts/msjh.ttc'
FB = 'C:/Windows/Fonts/msjhbd.ttc'
C = 200          # cell size
TW = 560         # issue text width
PRI = {'A': (235, 90, 90), 'B': (240, 180, 70), 'C': (120, 190, 120)}


def fit(im, w, h, bg=(24, 22, 30)):
    im = im.convert('RGBA')
    im.thumbnail((w, h), Image.LANCZOS)
    out = Image.new('RGB', (w, h), bg)
    out.paste(im, ((w - im.width) // 2, (h - im.height) // 2), im)
    return out


def wrap(d, text, font, width):
    lines, cur = [], ''
    for ch in text:
        if d.textlength(cur + ch, font=font) > width:
            lines.append(cur)
            cur = ch
        else:
            cur += ch
    lines.append(cur)
    return lines


def row_image(sp):
    pri, zh, issues = FD.FINDINGS[sp]
    f = ImageFont.truetype(FONT, 17)
    fs = ImageFont.truetype(FONT, 14)
    fb = ImageFont.truetype(FB, 24)
    W = 6 * C + TW + 24
    row = Image.new('RGB', (W, C + 26), (32, 30, 38))
    d = ImageDraw.Draw(row)
    cells = []
    if sp in FD.INGAME:
        p, b, src = FD.INGAME[sp]
        im = Image.open(p).convert('RGB')
        w, h = im.size
        cells.append((fit(im.crop((int(b[0] * w), int(b[1] * h), int(b[2] * w), int(b[3] * h))), C, C), src))
    else:
        blank = Image.new('RGB', (C, C), (24, 22, 30))
        ImageDraw.Draw(blank).text((C // 2 - 12, C // 2 - 14), '無', font=fb, fill=(150, 150, 150))
        cells.append((blank, ''))
    ic = FD.icon(sp)
    cells.append((fit(Image.open(ic), C, C) if ic else Image.new('RGB', (C, C)), 'SR1 圖示' if ic and 'sr1' in ic else ''))
    shot = SHOTS / f'audit_{sp}_slime.png'
    cells.append((fit(Image.open(shot).convert('RGB').crop((280, 250, 574, 480)), C, C) if shot.exists() else Image.new('RGB', (C, C)), ''))
    tex = Image.open(TEX / ('twin_slime_pink.png' if sp == 'twin' else f'{sp}_slime.png'))   # Twin's shell is the pink/blue pair
    for v in ('q34', 'back', 'top'):
        cells.append((BP.render(tex, *BP.VIEWS[v], px=C), ''))
    for i, (im, note) in enumerate(cells):
        row.paste(im, (i * C, 26))
        if note:
            d.rectangle([i * C, 26 + C - 20, i * C + C, 26 + C], fill=(0, 0, 0))
            d.text((i * C + 4, 26 + C - 19), note, font=fs, fill=(230, 230, 230))
    d.rectangle([0, 0, W, 25], fill=(18, 16, 22))
    d.text((6, 1), f'{zh} {sp}', font=f, fill=(255, 235, 160))
    x0 = 6 * C + 12
    d.rounded_rectangle([x0, 32, x0 + 34, 66], 6, fill=PRI[pri])
    d.text((x0 + 9, 33), pri, font=fb, fill=(20, 20, 20))
    y = 32
    for t in issues:
        for k, ln in enumerate(wrap(d, '・' + t, f, TW - 50)):
            d.text((x0 + 44, y), ln if k == 0 else '　' + ln, font=f, fill=(235, 235, 235))
            y += 23
        y += 4
    return row


HEAD = ['SR2 遊戲內', 'SR2 wiki 圖示', '模組遊戲內（正面）', '模組貼圖 3D：斜前', '3D：背面', '3D：上方', '問題（A 最優先）']


def sheet(species, title):
    f = ImageFont.truetype(FONT, 18)
    fb = ImageFont.truetype(FB, 26)
    rows = [row_image(s) for s in species]
    W = rows[0].width
    H = 84 + sum(r.height + 6 for r in rows) + 34
    out = Image.new('RGB', (W, H), (22, 20, 26))
    d = ImageDraw.Draw(out)
    d.text((8, 8), title, font=fb, fill=(255, 235, 160))
    for i, h in enumerate(HEAD):
        d.text((8 + i * C if i < 6 else 6 * C + 12, 52), h, font=f, fill=(200, 220, 255))
    y = 84
    for r in rows:
        out.paste(r, (0, y))
        y += r.height + 6
    d.text((8, y + 4), '3D 預覽只放貼圖本身（靜止網格，沒有臉、配件、反光層，也沒有遊戲裡的下垂變形，所以比實機方一點）。', font=f, fill=(190, 190, 200))
    return out


def main(out_dir):
    out = Path(out_dir)
    out.mkdir(parents=True, exist_ok=True)
    order = sorted(FD.FINDINGS, key=lambda s: ('ABC'.index(FD.FINDINGS[s][0]), s))
    groups = [order[i:i + 7] for i in range(0, len(order), 7)]
    for n, g in enumerate(groups, 1):
        pris = ''.join(sorted({FD.FINDINGS[s][0] for s in g}))
        sheet(g, f'史萊姆外觀分析 {n}/{len(groups)}（優先 {"、".join(pris)}）').save(out / f'slime_analysis_{n}.jpg', quality=88)
    # overview: every species, mod 3/4 3D view vs SR2 icon, priority colour
    f = ImageFont.truetype(FONT, 16)
    cols, cw, ch = 7, 260, 160
    ov = Image.new('RGB', (cols * cw, ((len(order) + cols - 1) // cols) * ch + 50), (22, 20, 26))
    d = ImageDraw.Draw(ov)
    d.text((8, 8), '總覽：左 SR2 wiki 圖示、右 模組遊戲內正面；框色 = 優先（紅 A、橘 B、綠 C）', font=ImageFont.truetype(FB, 22), fill=(255, 235, 160))
    for i, s in enumerate(order):
        x, y = (i % cols) * cw, 50 + (i // cols) * ch
        pri, zh, _ = FD.FINDINGS[s]
        d.rectangle([x + 2, y + 2, x + cw - 3, y + ch - 3], outline=PRI[pri], width=3)
        ic = FD.icon(s)
        if ic:
            ov.paste(fit(Image.open(ic), 120, 120), (x + 6, y + 30))
        shot = SHOTS / f'audit_{s}_slime.png'
        if shot.exists():
            ov.paste(fit(Image.open(shot).convert('RGB').crop((280, 250, 574, 480)), 124, 120), (x + 130, y + 30))
        d.text((x + 8, y + 6), f'{pri}  {zh} {s}', font=f, fill=PRI[pri])
    ov.save(out / 'slime_analysis_overview.jpg', quality=88)


if __name__ == '__main__':
    main(sys.argv[1])
