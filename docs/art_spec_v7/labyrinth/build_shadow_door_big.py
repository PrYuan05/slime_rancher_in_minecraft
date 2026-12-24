"""The two big barred Shadow doors, 5 x 6 blocks, as solid models: style=vault (the vaults' bronze one) and style=sky (the Impossible
Sky's of carved stone, files named _sr2). Until 2026-12-24 each was a flat picture 2 px thick (paint_shadow_door_vault.py and
paint_shadow_door_sr2.py, see git); the picture, its size and what it does stay.

Step 0:
  what      SR2's shadow plort door (labyDoorShadow_bronze) in a taller doorway: a half-round window with a sun over a crossbar, on
            the bar's middle a round boss with a pointed cap and a green sign in its hole, under the bar five bars down to a foot
            rail. Fed enough, the vault's loses its bars and rail and the sign turns brighter; the sky's goes altogether
  made of   vault: cast bronze. sky: the same door cut in brown grey stone, the doorway's round top filled with sr2_soft_rock, at its
            foot the gold that was poured over the deck, set in lumps
  like      the door of an old stove; a church door's round window
  vanilla   cut_copper (light along worn edges), deepslate (stone in few tones), sea_lantern (light with only a few tones)
  frames    those of build_shadow_door_small.py, the same door at 70%
  shape     the flat pictures': the window 34 px round a point 56 over the floor, which just clears the doorway's stepped corners,
            the crossbar 51 to 58, the boss's middle at 54, bars 7 wide every 15. How far each part stands out is the small door's,
            by its size

It looks the same from both sides, for the block knows only the axis it stands along. Round parts are bars 22.5 degrees apart (the
user, 2026-12-23: decorations stay round).

Writes textures/block/shadow_sundial_door_{vault,sr2}.png and models/block/shadow_sundial_door_vault{,_open}_<part>.json and
shadow_sundial_door_sr2_<part>.json, parts 1 to 30 row by row from the top left, seen from the south (axis=x). Parts 1 and 5 are the
doorway's top corners, where the map has wall: nothing of the door may be drawn by them. Parts 21 to 25 of the sky's are also
labyrinth_bronze_grille, one cell at a time: each holds what lies in its own cell and nothing else.

Usage: python -I docs/art_spec_v7/labyrinth/build_shadow_door_big.py [--check] [--only vault] [--look gilt] [--to <folder like assets/mcslime>]
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_shadow_door_small as small  # noqa: E402
import sky_kit  # noqa: E402
from build_shadow_door_small import many  # noqa: E402
from sky_kit import ASSETS, STEP, T16, El, Thing, arc, box, flicker, hexes, rot, save  # noqa: E402

NAME = 'shadow_sundial_door_'
MID, R, RIM = 56, 34, 30                                       # the window's middle over the floor, its rim's outer and inner radius
BAR, RAIL = (51, 58), 5                                        # the crossbar's foot and top, the foot rail's top
EYE, BOSS, RING, HOLE = 54, 14, 12, 9                          # the boss's middle over the floor; radii
BARS = (-30, -15, 0, 15, 30)
LONG, SHORT = ((12, 18, 6), (18, 24, 4), (24, 29, 2)), ((12, 17, 5), (17, 23, 2))       # a ray's boxes: from, to, how wide
BRASS = [tuple(0.86 * v for v in c) for c in hexes('#401813', '#5e2d20', '#804930', '#a36c41', '#c7945a', '#e6c081', '#f7e6b2')]   # the gold rings' own, as bright as the game shows a wall
CARVED = hexes('#3a2629', '#523a35', '#6e5246', '#7e6050', '#8a6a57', '#a08068', '#b09278', '#c8ae92')
GOLD = hexes('#7a3a1c', '#964a1e', '#ae5c20', '#c66c22', '#d98029', '#e89634', '#f4b452')
SIGN = hexes('#4ea63a', '#7ade4a', '#b6f47a')
LIT = hexes('#7ade4a', '#b6f47a', '#dcffb0')
ROCK = np.array(Image.open(ASSETS / 'textures' / 'block' / 'sr2_soft_rock.png').convert('RGB')) / 255


def window():
    """The half-round window over the crossbar and its sun: nine rays, standing out of the window and narrower step by step."""
    e = arc(MID, RIM, R, 3, 13, [22.5 * i for i in range(-3, 4)], 'copper', 'south north up down', tag='rim')
    for b in e:
        b.h[0], b.true = R * T16, True
    for s in (-1, 1):
        at = lambda a, b: sorted((8 + s * a, 8 + s * b))
        e.append(box(*at(RIM, R), BAR[1] - 1, MID + R * T16, 3, 13, 'copper', 'south north east west', tag='leg'))
        e[-1].true = True
        e.append(box(*at(0, RIM + 2), BAR[1] - 1, MID + RIM + 2, 7.5, 8.5, 'stone', 'south north', tag='window'))
    for k in range(9):
        a = 20 * k - 80
        d = np.array([math.sin(math.radians(a)), math.cos(math.radians(a)), 0])
        for n, (r0, r1, w) in enumerate(SHORT if k % 2 else LONG):
            e.append(El(np.array([8, EYE, 8]) + d * (r0 + r1) / 2, (w, r1 - r0, 3 - 2 * STEP * (k % 2 + 2 * (n > 0))), rot(z=-a), 'glow', 'south north east west up', tag='ray'))
    return e


def boss():
    """The round boss on the crossbar: two steps, a pointed cap, in its hole the sign."""
    e = []
    for r0, r1, half, tag in ((RING - 1, BOSS, 4.5, 'boss'), (HOLE, RING, 6, 'ring')):
        ring = arc(EYE, r0, r1, 8 - half, 8 + half, [22.5 * i for i in range(16)], 'copper', 'south north up' + ' down' * (tag == 'ring'), tag=tag)
        for b in ring:
            b.h[0], b.true = r1 * T16, True
        e += ring
    e.append(El((8, EYE + 20 - 4 * math.sqrt(2), 8), (8, 8, 2 * 5), rot(z=45), 'copper', 'south north up east west', tag='cap'))
    for tag, mat, half in (('hole', 'metal', 2), ('sign', 'glow', 2 + STEP), ('lit', 'glow', 2 + STEP)):       # lit: the sign once the door is open
        e.append(box(8 - HOLE - 1, 8 + HOLE + 1, EYE - HOLE - 1, EYE + HOLE + 1, 8 - half, 8 + half, mat, 'south north', tag=tag))
    return e


def grille(cuts):
    """The crossbar, the bars, cut at these heights, the posts along the doorway's sides and the rail at the foot."""
    e, stays = [], []
    for s in (-1, 1):
        at = lambda a, b: sorted((8 + s * a, 8 + s * b))
        out, back = ('west', 'east') if s < 0 else ('east', 'west')
        stays.append(box(*at(HOLE + 1, 40), *BAR, 4, 12, 'copper', f'south north up down {out}', tag='cross'))
        e.append(box(*at(0, 40), 0, RAIL, 4, 12, 'copper', f'south north up down {out}', tag='rail'))
        for a, b in zip((RAIL, *cuts), (*cuts, BAR[0])):
            e.append(box(*at(37, 40), a, b, 5, 11, 'copper', f'south north {back} {out}', tag='post'))
    for x in BARS:
        for a, b in zip((RAIL, *cuts), (*cuts, BAR[0] + 1 if x else EYE - RING + 1)):       # the middle one ends behind the boss
            e.append(box(8 + x - 3.5, 8 + x + 3.5, a, b, 5.5, 10.5, 'copper', 'south north east west', tag='bar'))
    return e, stays


def rock():
    """What fills the sky's doorway round the window: plates whose inner edge ends behind the rim. The corner cells' stand alone."""
    e = [box(8 - 24, 8 + 24, 80, 96, 5, 11, 'wall', 'south north up', tag='rock')]
    for s in (-1, 1):
        at = lambda a, b: sorted((8 + s * a, 8 + s * b))
        out = 'west' if s < 0 else 'east'
        e.append(box(*at(24, 40), 80, 96, 5, 11, 'wall', f'south north up {out}', tag='corner'))
        e.append(box(*at(20, 40), BAR[1], 80, 5, 11, 'wall', f'south north {out}', tag='rock'))
    return e


def gold():
    """What was poured over the deck and has set along the sky's rail: the front's half, and the back's as the front's turned round."""
    e, x = [], -40
    for w, h, deep in ((9, 2, 2), (14, 3, 3), (10, 1, 2), (13, 3, 2), (11, 2, 3), (15, 1, 2), (8, 2, 3)):
        e.append(box(8 + x, 8 + x + w, 0, h, 12, 12 + deep, 'patina', 'south up east west down', tag='gold'))
        x += w
    return e + [El((16 - b.c[0], b.c[1], 16 - b.c[2]), 2 * b.h, None, 'patina', ' '.join(b.faces).replace('south', 'north'), tag='gold') for b in e]


def climbs(P):
    """How high it has set on the bars, in rounded tongues of different heights."""
    x, z = np.floor(P[..., 0]).astype(int), np.floor(P[..., 2]).astype(int)
    h = lambda n, s: ((n * 7919 + s * 104729 & 0xFFFF) * 40503 >> 7 & 0xFF) / 255
    return np.round(RAIL + 1 + 3.6 * h((x + 48) // 4 + 5 * (z // 4), 5) + 1.3 * h((x + 48) // 2 + 3 * (z // 2), 9))


def tones(P, L, N, tags):
    """Light from above, the same from both sides; the edges worn light, what lies behind a higher part dark beside it."""
    x, y = P[..., 0] - 8, P[..., 1]
    front, side = np.abs(N[..., 2]) > 0.9, np.sign(N[..., 2])
    arch, ring = many(x, y - MID, [22.5 * i for i in range(-4, 5)]), many(x, y - EYE, [22.5 * i for i in range(16)])
    is_ = lambda *t: np.isin(tags.astype(str), t)
    f = lambda *t: front & is_(*t)
    own = L[..., 0] * side
    out = -1.0 - 0.45 * N[..., 2] + np.where(is_('window', 'hole'), 0, 0.012 * (y - MID))
    out = out + np.where(f('rim', 'leg'), np.select([arch > R - 1, arch > R - 2, arch < RIM + 1], [0.2, 1.7, -0.4], 0.8), 0)
    h = y - BAR[0]
    out = out + np.where(f('cross'), np.select([h > 6, h > 5, h > 2, h > 1], [1.7, 0.6, 0.0, -0.6], -1.2), 0)
    out = out + np.where(f('rail'), np.select([y > 4, y > 3, y < 1], [1.7, 0.5, -0.9], 0.0), 0)
    under = np.where(y > BAR[0] - 2, 1.4, np.where(y > BAR[0] - 4, 0.6, 0))
    out = out + np.where(f('bar'), np.select([own < -2.5, own < -1.5, own > 2.5, own > 0.5], [0.8, 1.9, -1.4, -0.7], 0.2) - under, 0)
    out = out + np.where(f('post'), np.select([own < -0.5, own > 0.5], [0.9, -0.9], 0.0) - under, 0)
    out = out + np.where(f('boss'), np.select([ring > BOSS - 1, ring < RING + 1], [0.9 + 0.04 * (y - EYE), -1.3], 0.1), 0)
    out = out + np.where(f('ring'), 0.7 + np.select([ring > RING - 1, ring > RING - 2], [0.3 + 0.05 * (y - EYE), 1.9], 0.4), 0)
    out = out + np.where(f('cap'), np.select([L[..., 1] > 3, L[..., 0] * side > 3], [2.3, 0.0], 0.9), 0)
    out = out + np.where(is_('window'), 1.7 - 0.13 * (np.hypot(x, y - EYE) - BOSS) - np.where(arch > RIM - 1, 0.8, 0) - np.where(y < BAR[1] + 1, 0.5, 0), 0)
    out = out + np.where(is_('gold'), 0.3 + np.where(N[..., 1] > 0.9, 0.3, 0.25 * (y - 2)), 0)
    return out - np.where(is_('hole'), 1.6, 0) - np.where(~front & is_('rim', 'leg', 'cross', 'bar', 'post', 'rail'), 0.4, 0)


def green(P, tags):
    """Where the old bronze has gone green: soft patches, hardly any on the boss."""
    x, y, t = P[..., 0] - 8, P[..., 1], tags.astype(str)
    u, v = np.floor(x / 2) * 2 + 0.7 * np.floor((P[..., 2] - 8) / 3), np.floor(y)
    n = 0.5 * small.cloud(u, v, 13, 38.0) + 0.5 * small.cloud(u, v, 6, 4.0)
    return n > np.where(np.isin(t, ('boss', 'ring', 'cap')), 0.88, 0.66)


class Door(Thing):
    gilt = False                                               # gold at its foot

    def soft(self, cell, share):
        return super().soft((3, 4), 0.14 if self.gilt else 0.07) if cell == (7, 4) else super().soft(cell, share)       # finer: a bar is only 7 px wide

    def paint(self):
        super().paint()
        cv, P = self.cv, self.cv.pos
        tags = np.array([e.tag for e in self.els] + [''], object)[cv.owner]
        x, y, side = P[..., 0] - 8, P[..., 1], np.sign(cv.nrm[..., 2])
        L = np.einsum('...i,...ij->...j', P - np.array([e.c for e in self.els] + [np.zeros(3)])[cv.owner], np.array([e.m for e in self.els] + [np.eye(3)])[cv.owner])
        ray = cv.mask & (tags == 'ray')
        far = np.hypot(x, y - EYE)
        cv.paint_ramp(small.SUN, ray, 0, np.where(np.abs(cv.nrm[..., 2]) > 0.9, np.select([L[..., 0] < -0.9, L[..., 0] > 0.9], [3, 1], 2) - (far > 26), 0).astype(int))
        r, a = np.hypot(x, y - EYE), np.degrees(np.arctan2(x, y - EYE))
        point = np.abs((a + 22.5) % 45 - 22.5) * np.pi / 180 * r
        ring, tip = (r >= 3.2) & (r < 5.3), (r >= 6.2) & (r < 8.6) & (point < 1.9 * (8.8 - r) / 2.4 + 0.35)
        tone = np.where(ring, np.where(y - EYE - x > 2, 2, np.where(y - EYE - x < -3, 0, 1)), np.where(y > EYE + 2, 2, 1))
        for tag, ramp in (('sign', SIGN), ('lit', LIT)):
            w = cv.mask & (tags == tag)
            cv.paint_ramp(ramp, w, 0, tone)
            self.cut |= w & ~(ring | tip)
        self.cut |= cv.mask & (tags == 'hole') & (r > HOLE + 2)
        if self.gilt:
            top = climbs(P)
            w = cv.mask & np.isin(tags.astype(str), ('bar', 'post')) & (y < top)
            cv.paint_ramp(GOLD, w, 0, np.where(top - y < 1, 4, np.where(top - y < 2, 3, 2)) - (np.abs(cv.nrm[..., 0]) > 0.9) - (self.soft((2, 2), 0.2) > 0))
        arch = many(x, y - MID, [22.5 * i for i in range(-4, 5)])
        self.cut |= cv.mask & (tags == 'window') & (arch > R - 1)
        w = cv.mask & np.isin(tags.astype(str), ('rock', 'corner'))
        u, v = np.where(np.abs(cv.nrm[..., 0]) > 0.9, P[..., 2], P[..., 0]), np.where(cv.nrm[..., 1] > 0.9, P[..., 2], -y)
        cv.rgba[..., :3] = np.where(w[..., None], ROCK[np.floor(v).astype(int) % 16, np.floor(u).astype(int) % 16], cv.rgba[..., :3])
        self.cut |= w & (np.abs(cv.nrm[..., 2]) > 0.9) & (arch < RIM + 1.5)


LOOKS = {'vault': (sky_kit.MATS['copper'], green), 'gilt': ((BRASS, 0.5, 0.0, 0.0, 0.35), None), 'sr2': ((CARVED, 0.6, 0.0, 0.0, 0.35), None)}       # gilt: the vault's in the flat picture's gold bronze


def turned(b, els):
    """Which element b becomes when the door is turned round."""
    return next(k for k, o in enumerate(els) if o.tag == b.tag and np.allclose(o.c, b.c * (-1, 1, -1) + (16, 0, 16)) and np.allclose(o.h, b.h))


def make(door, look=None):
    """The back shows the front's texels, every element those of the one it becomes when the door is turned round, so that one sees the
    same door from either side. The right half's edges show the left half's too."""
    ramp, patina = LOOKS[look or door]
    sky_kit.MATS['copper'], sky_kit.MATS['patina'] = ramp, (GOLD, -0.7, 0.0, 0.0, 0.5)
    goes, stays = grille((16, 32) if door == 'sr2' else (28,))
    t, lent = Door(NAME + door, window() + boss() + stays + goes + (rock() + gold() if door == 'sr2' else []), seed=7, extra=tones, patina=patina), {}
    t.gilt = door == 'sr2'
    if t.gilt:
        t.els = [b for b in t.els if b.tag != 'lit']           # nothing of it is left when it is open
    t.stays = {'rim', 'leg', 'window', 'ray', 'boss', 'ring', 'cap', 'hole', 'lit', 'cross'}
    for b in t.els:
        b.seams = (True, True)                                 # every light and dark line is drawn in tones
        b.keep = b.tag in ('window', 'hole', 'lit')            # seen through the holes of what lies before them, or in its stead
    t.els = sky_kit.drop_unseen(t.els)
    if door == 'sr2':
        for b in t.els:
            b.mat = 'patina' if b.tag == 'rail' else b.mat       # it lies under the gold
    for b in t.els:
        lent[id(b)] = [f for f in b.faces if f == 'north' or f != 'south' and (b.c[0] > 8.01 if abs(b.c[2] - 8) < 0.01 else b.c[2] < 8)]
        b.faces = [f for f in b.faces if f not in lent[id(b)]]
        b.keep = True
    t.bake()
    more = {}
    for n, b in enumerate(t.els):
        for f in lent[id(b)]:
            g = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}.get(f, f)
            u0, v0, u1, v1 = t.uv[(turned(b, t.els), g)]
            more[(n, f)] = [u1, v1, u0, v0] if f in ('up', 'down') and abs(b.m[1, 1] - 1) < 1e-9 else [u0, v0, u1, v1]
    for (n, f), uv in more.items():
        t.uv[(n, f)] = uv
        t.els[n].faces.append(f)
    return t


def parts(t, only=None, skip=()):
    """{part: model json}, of the shut door or only of the elements with these tags: each goes to the nearest cell that can hold it, but for the
    two corners and, in the sky's, the grille's cells."""
    cell = {p: ((p - 1) % 5 - 2, 5 - (p - 1) // 5, 0) for p in range(1, 31)}
    out = {p: [] for p in cell}
    for n, e in enumerate(t.els):
        if e.tag not in only if only else e.tag == 'lit':
            continue
        near = sorted(cell, key=lambda p: (np.abs(e.c - 16 * np.array(cell[p]) - 8).max().round(3), p))
        own = e.tag in ('bar', 'post')
        free = [p for p in near if p in (1, 5)] if e.tag == 'corner' else [p for p in near if p not in (1, 5) and (own or p not in skip)]
        for p in free:
            j = e.json(cell[p])
            if all(-16 <= v <= 32 for v in j['from'] + j['to']):
                break
        else:
            raise SystemExit(f'no cell holds element {n} {e.tag} {e.c} {e.h}')
        j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
        for f, at, edge in (('down', e.c[1] - e.h[1], 0), ('up', e.c[1] + e.h[1], 96), ('west', e.c[0] - e.h[0], 8 - 40), ('east', e.c[0] + e.h[0], 8 + 40)):
            if f in e.faces and abs(at - edge) < 1e-6 and np.allclose(e.m, np.eye(3)):
                j['faces'][f]['cullface'] = f                  # what stands against the doorway
        out[p].append(j)
    if any(not 0 <= v <= 16 for p in skip for j in out[p] for v in j['from'] + j['to']):
        raise SystemExit('a cell that also stands alone as labyrinth_bronze_grille reaches out of itself')
    maps = {'0': f'mcslime:block/{t.name}', 'particle': f'mcslime:block/{t.name}'}
    return {p: {'ambientocclusion': False, 'render_type': 'minecraft:cutout', 'textures': maps, 'elements': v} for p, v in out.items()}


def files(door, look=None):
    t = make(door, look)
    grid = np.stack(np.meshgrid(*[np.linspace(-1, 1, 9)] * 3), -1).reshape(-1, 3)
    for e in t.els:
        P = e.c + (grid * e.h) @ e.m.T
        if e.tag not in ('corner', 'window') and ((np.abs(P[:, 0] - 8) > 24.1) & (P[:, 1] > 80.1)).any():       # the window's picture is cut away there
            raise SystemExit(f'the {e.tag} reaches into the doorway\'s top corners, where the map has wall')
    skip = range(21, 26) if door == 'sr2' else ()
    out = {f'textures/block/{t.name}.png': t.rgba} | {f'models/block/{t.name}_{p}.json': m for p, m in parts(t, None, skip).items()}
    if door == 'vault':
        out |= {f'models/block/{t.name}_open_{p}.json': m for p, m in parts(t, t.stays).items()}
    return t, out


if __name__ == '__main__':
    option = lambda name, default: sys.argv[sys.argv.index(name) + 1] if name in sys.argv else default
    wrong = 0
    for door in option('--only', 'vault sr2').split():
        t, out = files(door, option('--look', None))
        print(f'{t.name}: atlas {t.tw}x{t.th} ({t.area():.0%} full)')
        for state, part in (('shut', [e for e in t.els if e.tag != 'lit']), ('open', [e for e in t.els if e.tag in t.stays and door == 'vault'])):
            bad = flicker(part)
            print(f'  {state}: {len(part)} elements, {sum(len(e.faces) for e in part)} faces, {len(bad)} pairs of faces that would flicker',
                  [(part[i].tag, f, part[j].tag, g, d, q) for i, f, j, g, d, q in bad[:8]])
        wrong += len(save(out, Path(option('--to', ASSETS))))
    if wrong and '--check' in sys.argv:
        raise SystemExit(1)
