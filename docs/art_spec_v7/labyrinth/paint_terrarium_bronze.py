"""The Terrarium's old gold-bronze: its wide band (labyrinth_terrarium_bronze_band) and the five plain tones of the thin trims
(labyrinth_copper_flat_*, what labyrinth_copper_trim is coloured with). One ramp for both, so a trim that runs into a band is the same metal.

Step 0 (material brief)
1. What it is: the cast bronze trim round the Terrarium's terraces, balconies, pillar heads and feet, arches and round windows.
2. Its surface: hard and glossy. The two raised rims are rubbed bright, long glints run along them; the sunk middle has gone a deep
   red-brown with clouds of olive tarnish; every four blocks two plates meet, and the tarnish gathers there.
3. In the world: statuary bronze on old glasshouses and church doors, bright where hands and rain pass over it.
   In SR2: envLabyBrickTrim01_bronze, looked at for its rims, seams and colours, not copied.
4. In vanilla: block/copper_block for the steps between its tones (8 colours, a span of 0.25 in brightness), block/exposed_copper
   for the olive spots (#7f7257) between the warm ones.
Never a copper brick: no frame round each block, the lines only run along the band.

    python -X utf8 docs/art_spec_v7/labyrinth/paint_terrarium_bronze.py --out <folder> [--look gold]    pictures only, nothing in the mod changes
    python -X utf8 docs/art_spec_v7/labyrinth/paint_terrarium_bronze.py --write                         into the mod's textures
"""
import argparse
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))
from hand_painted import locked  # noqa: E402  a picture finished by hand is not painted over

TEXTURES = os.path.join(HERE, '..', '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime', 'textures', 'block')
BAND = 'labyrinth_terrarium_bronze_band'
N, B = 128, 16                                                       # the connected sheet: 8 x 8 blocks

# dark to light; 'olive' lies between dark and low, 'warm' between low and mid (the two small steps that keep the planes from looking flat)
RAMPS = {
    'orange': dict(groove='#4a211c', deep='#6b3325', dark='#87452f', low='#a15a37', mid='#bf7a45', light='#e09a50', shine='#fbbf6a',
                   olive='#7b6d47', warm='#ae6a3e'),
    'gold': dict(groove='#4a281c', deep='#6e3d21', dark='#8f572a', low='#ae7535', mid='#cd9746', light='#e8b85c', shine='#fddb80',
                 olive='#7d7249', warm='#bd863d'),
}
# SR2's bronze is 0.8 times as bright as the stone round it. A trim's faces are drawn at full brightness, the band's sides at 0.6 and 0.8:
# the trims' plain tones are the ramp a little darker, so that the two meet as one metal
FLAT, FLAT_LIGHT = dict(deep='deep', dark='dark', mid='low', light='mid', hi='light'), .92


def cloud(seed, wide, high):
    """smooth noise 0..1, evenly spread, that repeats over the sheet: spots about wide x high pixels"""
    rng = np.random.default_rng(seed)
    gx, gy = N // wide, N // high
    g = rng.random((gy, gx))
    y, x = np.meshgrid(np.arange(N) / N * gy, np.arange(N) / N * gx, indexing='ij')
    j, i = y.astype(int), x.astype(int)
    ease = lambda t: t * t * (3 - 2 * t)
    v, u = ease(y - j), ease(x - i)
    at = lambda b, a: g[b % gy, a % gx]
    n = (at(j, i) * (1 - u) + at(j, i + 1) * u) * (1 - v) + (at(j + 1, i) * (1 - u) + at(j + 1, i + 1) * u) * v
    return n.ravel().argsort().argsort().reshape(n.shape) / n.size


def mixed(*parts):
    """several clouds laid over each other, (weight, cloud), evenly spread again"""
    n = sum(w * c for w, c in parts)
    return n.ravel().argsort().argsort().reshape(n.shape) / n.size


def settle(tone, where, rounds=3):
    """no pixel stands alone: one without a neighbour of its own tone takes the commonest tone round it"""
    for _ in range(rounds):
        near = np.stack([np.roll(tone, s, a) for a, s in ((0, 1), (0, -1), (1, 1), (1, -1))])
        alone = (near != tone).all(0) & where
        if not alone.any():
            break
        for y, x in zip(*np.nonzero(alone)):
            names, count = np.unique(near[:, y, x], return_counts=True)
            tone[y, x] = names[count.argmax()]
    return tone


def seams(row):
    """where two plates meet in a row of blocks: every four blocks, the next row's half way between"""
    return [(32 * (row % 2) + 64 * k + 24) % N for k in range(2)]


def side():
    t = np.full((N, N), 'dark', dtype=object)
    blotch, stain = mixed((.5, cloud(11, 16, 4)), (.5, cloud(12, 4, 2))), mixed((.55, cloud(23, 16, 8)), (.45, cloud(24, 4, 2)))
    x = np.arange(N)
    for row in range(N // B):
        y = row * B
        upper, lower = cloud(100 + row, 8, 64)[0], cloud(200 + row, 8, 64)[0]          # how brightly each rim is rubbed along the band
        near = np.min([np.minimum((x - s) % N, (s - x) % N) for s in seams(row)], 0)
        t[y] = np.select([upper > .40, upper > .06], ['shine', 'light'], 'mid')
        t[y + 1] = np.select([upper > .58, upper > .16], ['light', 'mid'], 'low')
        t[y + 2] = np.select([upper > .74, upper > .30], ['mid', 'low'], 'dark')
        t[y + 3] = np.where(upper > .80, 'deep', 'groove')
        for k in range(4, 12):
            b, s = blotch[y + k], stain[y + k] + np.clip(1 - near / 9, 0, 1) * .22
            t[y + k] = np.select([s > .92, b < .27, b > .74], ['olive', 'deep', 'low'], 'dark')
            if k == 4:                                                                  # the upper rim's shadow
                t[y + k] = np.where(t[y + k] == 'low', 'dark', 'deep')
        t[y + 12] = np.select([lower > .46, lower > .06], ['light', 'mid'], 'low')
        t[y + 13] = np.select([lower > .52, lower > .10], ['mid', 'low'], 'dark')
        t[y + 14] = np.where(lower > .36, 'low', 'dark')
        t[y + 15] = np.where(lower > .72, 'deep', 'groove')
    t = settle(t, np.isin(np.arange(N) % B, range(5, 12))[:, None] & np.ones((N, N), bool))
    for row in range(N // B):
        y = row * B
        for s in seams(row):
            t[y:y + 3, s] = ['mid', 'dark', 'deep']
            t[y + 3:y + 12, s] = 'groove'
            t[y + 12:y + 16, s] = ['dark', 'deep', 'deep', 'groove']
            t[y:y + 3, (s + 1) % N] = ['shine', 'light', 'mid']
            t[y + 4:y + 12, (s + 1) % N] = 'mid'
            t[y + 12:y + 15, (s + 1) % N] = ['light', 'mid', 'low']
    return t


def top():
    """the band from above, 4 x 4 blocks to a plate, seen as a ledge a few pixels deep"""
    n, stain = mixed((.34, cloud(31, 16, 16)), (.33, cloud(37, 8, 8)), (.33, cloud(43, 4, 4))), mixed((.5, cloud(41, 8, 8)), (.5, cloud(42, 4, 4)))
    t = np.select([n < .16, n < .56, n < .93], ['dark', 'low', 'warm'], 'mid').astype(object)      # darker than the rim's edge, so that the edge shines
    y, x = np.meshgrid(np.arange(N), np.arange(N), indexing='ij')
    sx, sy = (x + 32 * ((y // 64) % 2)) % 64, y % 64
    near = np.minimum(np.minimum(sx, 63 - sx), np.minimum(sy, 63 - sy))
    t[(stain + np.clip(1 - near / 6, 0, 1) * .05 > .985) & (n < .7)] = 'olive'
    t = settle(t, np.ones((N, N), bool))
    lit = (sx == 0) | (sy == 0)
    t[lit] = np.where(n[lit] > .3, 'mid', 'warm')
    t[(sx == 63) | (sy == 63)] = 'deep'
    return t


def one(t, rows=range(N // B)):
    """the block of the sheet that best meets itself, without a seam: for the round corner, the item, breaking"""
    best = None
    for j in rows:
        for i in range(N // B):
            b = t[j * B:j * B + B, i * B:i * B + B]
            if any(s // B == i or (s + 1) % N // B == i for s in seams(j)):
                continue
            off = (b[:, 0] != b[:, -1]).sum() + 40 * abs((b == 'olive').mean() - .03) + 12 * abs((b == 'deep').mean() - .2)
            if best is None or off < best[0]:
                best = off, b
    return best[1]


def one_top(t):
    """the most even block out of the middle of a plate"""
    share = lambda b: abs((b == 'dark').mean() - .16) + abs((b == 'low').mean() - .4) + abs((b == 'mid').mean() - .07) + 2 * (b == 'olive').mean()
    return min((t[y:y + B, x:x + B] for y in (16, 32) for x in (16, 32, 80, 96)), key=share)


def picture(t, ramp, light=1.):
    rgb = {k: [round(int(v[i:i + 2], 16) * light) for i in (1, 3, 5)] for k, v in ramp.items()}
    return Image.fromarray(np.array([[rgb[c] for c in line] for line in t], np.uint8))


def pictures(look):
    ramp, s, u = RAMPS[look], side(), top()
    return {BAND + '_ctm': picture(s, ramp), BAND + '_top_ctm': picture(u, ramp), BAND: picture(one(s), ramp), BAND + '_top': picture(one_top(u), ramp),
            **{f'labyrinth_copper_flat_{k}': picture(np.full((B, B), v, dtype=object), ramp, FLAT_LIGHT) for k, v in FLAT.items()}}


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--look', choices=RAMPS, default='orange')
    p.add_argument('--out')
    p.add_argument('--write', action='store_true')
    a = p.parse_args()
    folder = TEXTURES if a.write else a.out
    if not folder:
        p.error('--out <folder> or --write')
    os.makedirs(folder, exist_ok=True)
    for name, im in pictures(a.look).items():
        path = os.path.join(folder, name + '.png')
        if a.write and locked(path):
            continue
        im.save(path)
        print(name, im.size, len(im.getcolors()), 'colours')


if __name__ == '__main__':
    main()
