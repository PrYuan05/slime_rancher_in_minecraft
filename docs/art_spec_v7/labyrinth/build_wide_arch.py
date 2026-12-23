"""A quarter of a round arch 3 blocks in radius, in the wall's own bricks, laid of straight sides. Two make the whole arch over an opening
6 blocks wide.

Step 0:
  what      three blocks in the opening's top corner: the corner itself (part 0), the next one towards the opening's middle (part 1),
            the next one down (part 2). The last slip of the arch, 2.7 px at its thickest, reaches one cell further than parts 1 and 2:
            their models run on into it
  made of   the wall's own stone. Its front lies level with the wall and shows the very bricks a whole block would show there
            (mcslime:position_tiled), so the wall's joints run on over it. The arch's edge is rubbed light in a band 3 px wide that
            stands a hair out of the wall; its underside is a slab of the wall's own floors and ceilings to every side. What stands
            out is gone where another layer of the arch, or a whole block, lies against it (cullface)
  sides     22.5 degrees from one straight side to the next, as the two sky bridges have them: the user found the round one too round
            (2026-12-24). The sides touch the circle from outside, so the opening is nowhere narrower or lower than it was
  like      a doorway cut round into a thick wall, its edge worn by hands
  frames    SR2's labyArchway01 (Waterworks, zoneLabStrandEntrance): a half circle 3.3 blocks in radius at 70 % in sides of 12 degrees,
            its middle 3 blocks over the floor. waterworks_ref/frames/002_264.jpg, 001_051.jpg: level with the wall, a thin light
            line along the edge, no stones of its own
  vanilla   stone_bricks (light upper edge), smooth_stone

Usage: python -I docs/art_spec_v7/labyrinth/build_wide_arch.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sky_kit as kit  # noqa: E402
from sky_kit import El, STEP, Thing, box, flicker, hexes, num, rot, save, tiled  # noqa: E402

R, RIM, SIDE = 48, 3, 22.5                                      # the arch's radius and its rubbed band, px; degrees from one side to the next
# name: (the wall's 8 x 8 block sheet, its floors', its colours from dark to light with the commonest in the fifth place)
STONES = {'labyrinth_pale_wide_arch_corner': ('labyrinth_pale_brick_ctm', 'labyrinth_pale_brick_floor_ctm',
                                              hexes('#7f7896', '#938da8', '#a79fba', '#b9aec9', '#c5b8d4', '#d1c1de', '#dfcbe8', '#edd4f1'))}
# the left half, seen from the south: the corner cell is 0..16 by 0..16, the arch's middle 48 px to its right and 48 px under its top
MID, PARTS = np.array([R, 16 - R], float), [(0, 0, 0), (1, 0, 0), (0, -1, 0)]
TURNS = [-SIDE * k for k in range(round(90 / SIDE) + 1)]        # its sides, degrees from upright; the first and the last are half ones
PALE, RUBBED = 3.1, 2.1                                         # tones over the stone's: the wall's two lightest
CORNER = R * math.tan(math.radians(SIDE / 2))                   # px from a side's middle to where the next one begins
SLABS = ((83, 1), (43, 33), (11, 97))                           # three slabs of the floors' sheet, their first px; 29 px wide and high


def out_up(a):
    a = math.radians(a)
    return np.array([math.sin(a), math.cos(a)]), np.array([math.cos(a), -math.sin(a)])


def level():
    """The stone between the corner and the band, level with the wall: {cell: [(x0, x1, y0, y1)]} in strips as high as they can be. A
    strip's lower corner stays out of the opening, its upper one under the band. Cut where a cell ends."""
    sides = [out_up(a)[0] for a in TURNS[1:-1]]
    at = lambda y, far: max(MID[0] + (far - (y - MID[1]) * c) / s for s, c in sides)       # the x of the arch's outside at a height
    out, y1 = {}, 16
    while (reach := at(y1, R + RIM)) > 0:
        x1 = math.ceil(reach + 0.05)
        h = next(h for h in (6, 5, 4, 3, 2, 1) if x1 <= at(y1 - h, R) - 0.2 and not y1 - h < 0 < y1 and not y1 - h < -16 < y1)
        for x0 in range(0, x1, 16):
            cell, strip = (x0 // 16, (y1 - 1) // 16, 0), (x0, min(x1, x0 + 16), y1 - h, y1)
            above = out.setdefault(cell, [])
            if above and above[-1][:2] == strip[:2] and above[-1][2] == y1:
                above[-1] = (*strip[:3], above[-1][3])          # as wide as the one over it: one piece
            else:
                above.append(strip)
        y1 -= h
    return out


def arch(name):
    """The pieces of one side share their outline to the last digit, so that nothing shows between them, and every other side ends on the
    very line where the next one's underside comes out. (They once ran on past it with a hair between two layers: specks at each joint.)
    The half sides at the arch's top and at its foot lie in the wall's own faces: they have a band, and no underside or edges."""
    e, last = [], len(TURNS) - 1
    for i, a in enumerate(TURNS):
        up, down = CORNER * (i > 0), CORNER * (i < last)
        if i % 2 == 0:                                          # its band runs on behind the end of the next one's, which stands out further: that one's ends need no face
            up, down = up and up + 1.15, down and down + 1.15
        out, along = out_up(a)
        mid, size, stands = MID + out * (R + RIM / 2) + along * (up - down) / 2, (up + down, RIM), STEP * (1 + i % 2)
        for z0, z1, faces, side in ((0, 16, 'down', None), (-stands, 0, 'north', 'north'), (16, 16 + stands, 'south', 'south')):
            if side or 0 < i < last:
                e.append(El((*mid, (z0 + z1) / 2), (*size, z1 - z0), rot(z=-a), 'wall', faces, tag=f"{'band' if side else 'under'} {i}"))
                e[-1].true, e[-1].side = True, side
                e[-1].edges = 'down up' * (0 < i < last)
    for (cx, cy, _), strips in level().items():
        for x0, x1, y0, y1 in strips:
            e.append(box(x0, x1, y0, y1, 0, 16, 'wall', 'south north' + ' up' * (y1 == 16) + ' west' * (x0 == 0)))
            e[-1].tile, e[-1].side = STONES[name][0], None
    for q in e:
        q.seams = (True, True)
    return Arch(name, e, 1, seed=37, extra=worn)


class Arch(Thing):
    def bake(self):
        """The band's own edges, a hair wide: without them one looks past them into the stone from beside the wall. The lower one goes on
        with the row of the underside next to it. The upper one has one tone, in a patch of its own in the sheet's free places: the game
        lights each side its own way, and an edge lighter than the band breaks up into white specks from afar. So it comes out as bright
        as the front of an arch that looks east, and darker, as a joint does, on one that looks north."""
        super().bake()
        px, under = np.array([self.tw, self.th]) / 16, {e.tag[6:]: n for n, e in enumerate(self.els) if e.tag.startswith('under')}
        near = np.pad(self.cv.mask, 1)
        used = np.any([near[1 + y:1 + y + self.th, 1 + x:1 + x + self.tw] for y in (-1, 0, 1) for x in (-1, 0, 1)], axis=0)
        free = [(x, y) for y in range(0, self.th, 4) for x in range(0, self.tw, 4) if not used[y:y + 4, x:x + 4].any()]
        patches, band = {}, np.array(STONES[self.name][2][4])
        for n, e in enumerate(self.els):
            for f in e.edges.split() if e.side else ():
                hair = e.h[2]
                if f == 'down':
                    u0, v0, u1, v1 = np.array(self.uv[(under[e.tag[5:]], f)]) * [*px, *px]
                    row = v1 - 0.5 if e.side == 'north' else v0 + 0.5
                    uv = (u0, row - hair, u1, row + hair)
                else:
                    x, y, _ = e.m @ (0, 1, 0)
                    tone = tuple(int(v) for v in np.round(255 * band * 0.6 / (y * y + 0.8 * x * x)))       # the game's light: 0.6 east, 0.8 north, 1 up
                    if tone not in patches:
                        patches[tone] = x, y = free.pop()
                        self.rgba[y:y + 4, x:x + 4] = (*tone, 255)
                    x, y = patches[tone]
                    uv = (x + 1.8, y + 1.8, x + 2.2, y + 2.2)
                self.uv[(n, f)] = [num(v, 4) for v in np.array(uv) / [*px, *px]]
                e.faces.append(f)
        return self

    def paint(self):
        """Every side's underside is one slab out of the sheet of the wall's floors, a joint at each corner. Up the steep sides the runs
        of colour lie level, as they do in the wall below."""
        super().paint()
        sheet = np.array(Image.open(kit.ASSETS / f'textures/block/{STONES[self.name][1]}.png').convert('RGB')) / 255
        P, ramp = self.cv.pos, np.array(STONES[self.name][2])
        deep = np.clip(np.floor(P[..., 2]), 0, 15).astype(int) + 6
        for i, a in enumerate(TURNS):
            mine = self.cv.mask & np.array([e.tag.split()[-1:] == [str(i)] for e in self.els] + [False])[self.cv.owner] & (self.cv.nrm[..., :2] @ out_up(a)[0] < -0.9)
            along = (P[..., :2] - MID) @ out_up(a)[1]           # px from the side's middle, up towards the arch's top
            (x, y), run = SLABS[i % 3], np.clip(np.floor(14 - along), 0, 28).astype(int)
            u, v = (run, deep) if i < 3 else (deep, run)
            self.cv.rgba[mine, :3] = sheet[y + v, x + u][mine]
            if i < len(TURNS) - 1:
                self.cv.rgba[mine & (along < 1 - CORNER), :3] = ramp[2]
            if i:
                self.cv.rgba[mine & (along > CORNER - 1), :3] = ramp[6]


def worn(P, L, N, tags):
    """The band is rubbed light along the opening's edge, in runs. The bricks under the arch have no such edge: it fades out over them."""
    x, y = P[..., 0], P[..., 1]
    a = np.degrees(np.arctan2(x - MID[0], y - MID[1]))
    off = np.radians(a - SIDE * np.round(a / SIDE))             # from the middle of its side
    along, across = np.radians(a) * R, np.hypot(x - MID[0], y - MID[1]) * np.cos(off) - R
    run = lambda n, k: np.abs(np.sin(np.floor((along + 200 + k) / n) * 12.9898 + 4.1 * k) * 43758.5453) % 1.0      # 0 to 1, one for every n px along the edge
    front = (np.abs(N[..., 2]) > 0.9) & np.char.startswith(tags.astype(str), 'band')
    out = np.where(front & (across < 1), np.where(run(4, 0) < 0.6, PALE, RUBBED), 0.0)
    out = np.where(front & (across >= 1) & (across < 2), np.where(run(5, 2) < 0.45, RUBBED, 0.6), out)
    return np.minimum(out, 0.6 + 0.35 * (y - MID[1]))


def shared(t):
    """The thing's elements by part: each goes with the cell it lies in, what lies outside the three with the one next to it."""
    out = [[] for _ in PARTS]
    for n, e in enumerate(t.els):
        x, y = e.c[0] // 16, e.c[1] // 16
        part = 1 if x > 0 else 2 if y < 0 else 0
        j = e.json(PARTS[part])
        assert all(-16 <= v <= 32 for v in j['from'] + j['to']), (t.name, e.c)
        j['faces'] = {f: {'uv': tiled(e, f) if e.tile else t.uv[(n, f)], 'texture': '#2' if e.tile else '#0', **({'cullface': e.side} if e.side else {})} for f in e.faces}
        out[part].append(j)
    return out


def files(name, t):
    sheet, floor, _ = STONES[name]
    out, parts = {f'textures/block/{name}.png': t.rgba}, shared(t)
    for part, mine in enumerate(parts):
        for i in range(64):                                     # one for every place in the wall's sheet, counted as mcslime:position_tiled does
            els = []
            for j in mine:
                j = {**j, 'faces': {f: dict(d) for f, d in j['faces'].items()}}
                if any(d['texture'] == '#0' for d in j['faces'].values()):
                    j['neoforge_data'] = {'ambient_occlusion': False}      # what is turned cannot take the game's soft shade
                else:
                    for f, d in j['faces'].items():
                        u, v = i % 8, i // 8
                        d['uv'], d['texture'], d['cullface'] = [num(2 * k + q / 8, 4) for k, q in zip((u, v, u, v), d['uv'])], '#3' if f == 'up' else '#2', f
                els.append(j)
            used = {d['texture'][1:] for j in els for d in j['faces'].values()} | {'particle'}
            maps = {'0': name, '2': sheet, '3': floor, 'particle': sheet[:-4]}
            out[f'models/block/{name}/{part}_{i}.json'] = {'textures': {k: f'mcslime:block/{v}' for k, v in maps.items() if k in used}, 'elements': els}
    turned = lambda m, y: {'model': f'mcslime:block/{m}', **({'y': y} if y else {})}
    out[f'blockstates/{name}.json'] = {'variants': {f'facing={f},part={part}': {'type': 'mcslime:position_tiled', 'size': 8, 'tiles': [turned(f'{name}/{part}_{i}', 90 * k) for i in range(64)]}
                                                    for k, f in enumerate(('east', 'south', 'west', 'north')) for part in range(len(PARTS))}}
    out[f'models/item/{name}.json'] = m = t.item(13.0, (-18, -28, 0))
    m['textures']['1'] = m['textures']['particle'] = f'mcslime:block/{sheet[:-4]}'
    out[f'items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}
    return out


if __name__ == '__main__':
    bad, out = 0, {}
    for name, (_, _, ramp) in STONES.items():
        kit.MATS['wall'] = (ramp, *kit.MATS['wall'][1:])
        t = arch(name).bake()
        hits = flicker(t.els)
        bad += len(hits)
        print(f'{name}: {t.counts()[0]} elements, {t.counts()[1]} faces, atlas {t.tw}x{t.th} {t.area():.0%}, {len(hits)} faces that would flicker', hits[:4])
        out |= files(name, t)
    if bad or save(out) and '--check' in sys.argv:
        raise SystemExit(1)
