"""Prism curtain (labyrinth_prism_curtain): the iridescent sheet filling a Grey Labyrinth entry portal.

Material brief
  1. Identity: the face of the labyrinth entry portal (SR2 footage RPOdy1XP2WI, gameplay: 9:10:13 t=33013 close-up
     at frame centre, 9:10:11 t=33011 and 9:10:07 t=33007 further back). A glowing, slightly see-through sheet that
     fills the stepped cross-shaped portal opening; scenery, always lit.
  2. Surface: liquid light. Mostly aqua and mint, lime-yellow light pools, and a band of magenta / lilac marbled
     streaks that slowly flow (the close-up's left half). Soft value contrast (the whole sheet glows), big shapes:
     one swirl spans several blocks, as in the footage where the pattern spans the whole opening.
  3. Real-world analogue: an oil film / soap bubble (thin-film interference bands of cyan, magenta and yellow) and
     marbled paper (suminagashi streaks).
  4. Vanilla anchor: block/nether_portal.png (animated full-bright translucent sheet, strip of frames, frametime),
     scaled up the way this mod's rainbow_arch_veil is: one picture over 8 x 8 blocks.

Layout (same as rainbow_arch_veil, so a cell's state can be copied over from a veil cell): one frame is 128 x 128,
8 x 8 tiles of 16 px (16 texels per block); a cell's COL / ROW (0..7) pick its tile; models are written by
gen_prism_curtain_models.py. The picture wraps seamlessly every 8 blocks (whole-number frequencies over 128 px) and
the 32-frame loop closes (whole multiples of the phase).

Palette sampled from the 9:10:13 crop (median cut): aqua #76f8e8, cyan #6fd4df, mint #8ffced, sky #83a8e4,
pale lilac #b6a2d5, violet #b180d9 / #9476c9; plus the lime pools and the hot magenta of the streaks it shows.
Outputs textures/block/labyrinth_prism_curtain.png (+ .mcmeta) and textures/item/labyrinth_prism_curtain.png.
Run from the repo root: python -I docs/art_spec_v7/labyrinth_entry/paint_prism_curtain.py [--write]
"""
import datetime
import json
import shutil
import sys
from math import pi
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path('.')
TEX = ROOT / 'src/main/resources/assets/mcslime/textures'
PREVIEW = ROOT / 'build/previews/labyrinth_entry'
NAME = 'labyrinth_prism_curtain'
S = 128          # picture size in px (8 blocks)
N = 32           # frames in the loop
FRAMETIME = 3    # ticks per frame: one loop every 4.8 s
ALPHA = 214      # mostly opaque light; a little of the hall shows through

# body ramp, low (bluer) to high (lime) end of the field
BODY = ['#80b2ea', '#72e0e8', '#84f6e8', '#9cfadc', '#b8f8b6', '#d4f59e']
STREAK = ['#b6a2d5', '#b884dc', '#d679d3']   # streak rim, streak, hot core


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], dtype=np.int16)


def fields(t):
    y, x = np.mgrid[0:S, 0:S].astype(float) + 0.5
    u, v, tau = 2 * pi * x / S, 2 * pi * y / S, 2 * pi * t / N
    # body: two big domain-warped swirls per picture, a finer ripple on top
    warp = 1.2 * np.sin(v + tau) + 0.8 * np.cos(2 * u - v - tau)
    f = np.sin(u + warp) + 0.5 * np.sin(2 * v - u + 0.6 * warp + tau) + 0.18 * np.sin(3 * u + 2 * v - 2 * tau)
    # (whole multiples of u and v only, or the streaks are cut off flat where the picture starts again, 8 blocks up)
    # streak band: where a slow wave is high, thin marbled filaments (a fast warped wave's crests) turn magenta
    band = np.sin(u - v + 0.9 * np.sin(v - tau) + tau)
    fil = np.sin(7 * v + 3 * u + 2.4 * np.sin(2 * u + 3 * v + tau) + 2.0 * warp - 2 * tau)
    return f, band, fil


def frame(t):
    f, band, fil = fields(t)
    img = np.zeros((S, S, 4), dtype=np.uint8)
    k = np.clip(((f + 1.35) / 2.9 * len(BODY)).astype(int), 0, len(BODY) - 1)   # blue only in the deepest troughs
    for i, h in enumerate(BODY):
        img[k == i, :3] = rgb(h)
    strength = 1.25 * band + 0.75 * fil          # filaments widen where the band is strong
    img[strength > 1.0, :3] = rgb(STREAK[0])
    img[strength > 1.22, :3] = rgb(STREAK[1])
    img[strength > 1.48, :3] = rgb(STREAK[2])
    img[..., 3] = ALPHA
    img[strength > 1.22, 3] = ALPHA + 16
    return img


def strip():
    return Image.fromarray(np.concatenate([frame(t) for t in range(N)], axis=0), 'RGBA')


def opening(fr, col0=0):
    """Frame `fr` over the 5 x 8 stepped opening (corners cut on the foot and top rows), cells using the veil's
    COL = -x mod 8 and ROW = height - 1 mod 8, as the gateway datagen sets them; transparent outside."""
    out = Image.new('RGBA', (5 * 16, 8 * 16), (0, 0, 0, 0))
    for cy in range(8):
        for cx in range(5):
            if cy in (0, 7) and cx in (0, 4):
                continue
            col, row = (-(cx + col0)) % 8, cy % 8
            # model u = 2*col + (16 - x)/8 of 16, i.e. the tile's px run right to left across the cell (north face)
            tile = fr.crop((16 * col, 16 * (7 - row), 16 * col + 16, 16 * (7 - row) + 16)).transpose(Image.FLIP_LEFT_RIGHT)
            out.alpha_composite(tile, (cx * 16, (7 - cy) * 16))
    return out


def item_icon(fr):
    """The portal as an icon: a 10 x 14 stepped cross (2 x 2 corners cut, like the 5 x 8 opening), filled with the
    opening's picture box-averaged down and snapped to a short ramp with item-sized value steps; 1 px teal rim."""
    small = np.array(opening(fr).convert('RGBA').resize((10, 14), Image.BOX))[..., :3].astype(int)
    mask = np.ones((14, 10), bool)
    mask[0:2, 0:2] = mask[0:2, 8:10] = mask[12:14, 0:2] = mask[12:14, 8:10] = False
    icon = [rgb(h) for h in ('#4a9cc8', '#6cd6d8', '#d2f7aa', '#9a5ec4', '#e08ade')]
    d = np.stack([((small - c) ** 2).sum(-1) for c in icon], -1)
    body = np.array(icon)[d.argmin(-1)]
    a = np.zeros((16, 16, 4), np.uint8)
    a[1:15, 3:13, :3] = body
    a[1:15, 3:13, 3] = np.where(mask, 255, 0)
    full = a[..., 3] > 0
    edge = full & ~(np.roll(full, 1, 0) & np.roll(full, -1, 0) & np.roll(full, 1, 1) & np.roll(full, -1, 1))
    for yy, xx in zip(*np.nonzero(edge)):   # lit rim upper left, darker rim lower right
        a[yy, xx, :3] = rgb('#3f8aa8') if (yy + xx < 16) else rgb('#335e88')
    return Image.fromarray(a, 'RGBA')


def save(img, rel, write):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    img.save(PREVIEW / ('curtain_' + rel.replace('/', '_')))
    if not write:
        return
    p = TEX / rel
    if p.exists():
        bk = ROOT / '.texture_backups' / (datetime.date.today().isoformat() + '_labyrinth_prism_curtain') / rel
        bk.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(p, bk)
    p.parent.mkdir(parents=True, exist_ok=True)
    img.save(p)
    print('wrote', p)


def main():
    write = '--write' in sys.argv
    s = strip()
    f0 = s.crop((0, 0, S, S))
    save(s, 'block/' + NAME + '.png', write)
    save(item_icon(f0), 'item/' + NAME + '.png', write)
    prev = Image.new('RGBA', (3 * 88, 136), (120, 110, 150, 255))
    for j, (t, c0) in enumerate(((0, 0), (10, 0), (0, 3))):   # two moments, and another x offset
        prev.alpha_composite(opening(s.crop((0, S * t, S, S * t + S)), c0), (4 + 88 * j, 4))
    prev.resize((prev.width * 3, prev.height * 3), Image.NEAREST).save(PREVIEW / 'curtain_wall_preview.png')
    if write:
        meta = {'animation': {'frametime': FRAMETIME, 'interpolate': True}}
        (TEX / 'block' / (NAME + '.png.mcmeta')).write_text(json.dumps(meta, indent=2) + '\n', encoding='utf-8')
    print('strip', s.size)


if __name__ == '__main__':
    main()
