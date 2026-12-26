"""What stands still in the last battle (mechanic/corefight), at 70 % of SR2's size: the plort intake with its gauge, the round water stand, the
shower under the dome; and the tar of the growths and of the great barrier.

Step 0:
  intake    SR2's slime intake of the core hall (zoneLabyrinthCoreBase.glb): a ranch machine, enamelled white and blue, with a screen, a round
            mouth below it and a two-armed aerial. Here it takes plorts (使用者 2026-12-24:「投指定的結晶」): the screen shows which kind. Beside
            it a glass tube whose bars light up one by one.
  stand     SR2's mesh_labyGeyser02: a round step of stone, bronze over it, green in places; in the middle water under a bronze star, and
            round it five dishes with the signs of the five zones, all of them on every stand.
  shower    the great shower head under the dome, in the intake's white and blue (SR2's video does not show its colours well).
  tar       the Tarr's own black skin with its flakes of colour (slime_tex/paint_tarr_skin.py); struck by water it glows red with white veins.
  made of   enamel: smooth, soft light, no grain; bronze: the shared ramps of materials.json, bronze_kit and patina_door (sky_kit.COPPER, PATINA)
  vanilla   white_concrete / iron_block (few soft tones), blue_concrete, copper_block / exposed_copper
  frames    54kTuh6IKoQ 11:36:26 (the mouth's cross), 11:36:56 (machine and tube); the user's word: sheets 77c and 79

16 texels a block everywhere, nothing scaled. In px from the low corner of block part 0, the front to +z.
Run from the repository's root: python -I -X utf8 docs/art_spec_v7/labyrinth/build_core_fight.py [--check] [--to assets]
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path[:0] = [str(Path(__file__).resolve().parent), str(Path(__file__).resolve().parents[1] / 'slime_tex')]
import sky_kit as K  # noqa: E402
import paint_tarr_skin as skin  # noqa: E402
from build_big_bell import SIGNS as BELLS  # noqa: E402
from sky_kit import El, Thing, arc, box, flicker, hexes, lid, post, rot, save, staves, within  # noqa: E402

WHITE = hexes('#5d6390', '#7a80ab', '#999fc4', '#b7bdd9', '#cfd4e8', '#e0e4f1', '#edeff8', '#f5f6fb', '#fafafd')
NAVY = hexes('#0f1229', '#171b3a', '#20264d', '#2b3361', '#394377', '#4b578f', '#6271a8', '#8392c2', '#a9b6d9')
BLUE = hexes('#12305f', '#1a4582', '#235ea6', '#3079c4', '#4594db', '#64afea', '#8bc8f4', '#b5defa', '#d9effd')
ENAMEL = {'stone': WHITE, 'metal': NAVY, 'copper': BLUE}
WATER = hexes('#1d4f9c', '#2a6cc4', '#3f8be2', '#62aaf2', '#93caf9', '#c6e5fd')
SCREEN = hexes('#1c57b8', '#2a78dc', '#3f97f2', '#6fbcff', '#a9dcff')
GREEN = hexes('#0f7a48', '#17a85d', '#22d873', '#5cf59a', '#a8ffc9')
DARK = hexes('#0b0e22', '#121633', '#1a2045', '#252d5a', '#323c70')

CROSS = ('x.....x', 'xx...xx', '.xx.xx.', '..xxx..', '.xx.xx.', 'xx...xx', 'x.....x')
SMILE = ('.......', '.x...x.', '.x...x.', '.......', 'x.....x', '.x...x.', '..xxx..')
# the five zones' signs, as on their bells (build_big_bell.py), in SR2's order round the stand: degrees from the front towards +x.
# lava, greenhouse, dream, waterworks, and the sky for SR2's hub
SIGNS = {'red': (0, '#fb7423'), 'emerald': (72, '#ffd60a'), 'violet': (144, '#964fff'), 'blue': (-144, '#498dff'), 'gold': (-72, '#59ff4f')}
WANTS = ('none', 'pink', 'tabby', 'rock', 'phosphor', 'cotton')
FULL = 6


class Machine(Thing):
    """A Thing in other colours than the kit's; art(cv, tags, P, row, col) paints on it when all else is done."""

    def __init__(self, *a, look=None, art=None, **k):
        super().__init__(*a, **k)
        self.look, self.art = look or {}, art

    def paint(self):
        old = dict(K.MATS)
        for m, ramp in self.look.items():
            K.MATS[m] = (ramp, *old[m][1:])
        try:
            super().paint()
        finally:
            K.MATS.clear()
            K.MATS.update(old)
        if self.art:
            row, col, _, _ = self.cv.face_rc()
            tags = np.array([e.tag for e in self.els] + [''], object)[self.cv.owner]
            self.art(self.cv, np.where(self.cv.mask, tags, ''), self.cv.pos, row, col)

    def named(self, n, e):
        return {f: {'uv': self.uv[(n, f)], 'texture': '#0'} for f in e.faces}

    def split(self, places, main=None):
        """{place: block model}. An element goes to the block nearest to its middle that can hold it, or to main if that one can."""
        out = {q: [] for q in places}
        for n, e in enumerate(self.els):
            order = sorted(out, key=lambda q: (q != main, np.abs((e.c - 8) / 16 - q).sum()))
            j = next((e.json(q) | {'at': q} for q in order if all(-16 <= v <= 32 for v in (*e.json(q)['from'], *e.json(q)['to']))), None)
            j = j or next((k | {'at': q} for q in order if (k := within(e.json(q)))), None)
            if not j:
                raise SystemExit(f'{self.name}: no block can hold element {n} {e.c} {e.h}')
            out[j.pop('at')].append(j | {'faces': self.named(n, e)})
        return {q: {'ambientocclusion': False, **({'render_type': 'minecraft:cutout'} if self.cut.any() else {}), 'textures': self.maps(), 'elements': v} for q, v in out.items()}


# ------------------------------------------------------------------------------------------------ the intake

X, Z = 16.0, 16.0                                              # the middle of the machine's round front
TUBE = (6.0, 9.0)                                              # the gauge's axis in its own block
SCREEN_AT = (X - 7, 24, 13.5)                                  # the screen's low left corner: 14 x 14 px
MOUTH_AT = (X - 4.5, 8, 26.8)                                  # the mouth's: 9 x 9
STRIP_AT = (X - 6, 41.6, 13.8)                                 # the line of light over the screen: 12 x 1


def intake():
    e = [box(4, 7, 0, 42, 0, 16, 'stone', 'south west east', tag='case'), box(25, 28, 0, 42, 0, 16, 'stone', 'south west east', tag='case')]
    e += arc(44.5, 9, 12, 0, 16, [22.5 * k for k in range(-4, 5)], 'copper', 'south north up down', x=X, tag='case')
    e += [box(7, 25, 12, 48, 0, 12, 'metal', 'south', tag='back')]
    e += [box(X - 9, X + 9, 41, 51, 12, 13.4, 'copper', 'south', tag='brow'), box(X - 7, X + 7, 51, 54, 12, 13.4, 'copper', 'south', tag='brow')]
    e += [box(X - 8, X + 8, 23, 39, 12, 13, 'metal', 'south up down east west', tag='frame')]
    # seen from behind
    e += [box(4, 28, 0, 42, 0, 1, 'stone', 'north', tag='behind'), box(X - 9, X + 9, 41, 51, 0.4, 1.4, 'stone', 'north', tag='behind'), box(X - 7, X + 7, 51, 54, 0.4, 1.4, 'stone', 'north', tag='behind')]
    # the round front with the mouth
    e += staves(7, 11, 0, 3, 16, 'copper', 'south up', 90, X, Z, tag='foot') + staves(7, 10, 3, 14, 16, 'stone', 'south', 90, X, Z, tag='body')
    e += staves(4.5, 7.5, 13.4, 19.4, 16, 'stone', 'south', 112.5, X, Z, 25, tag='body') + staves(0.4, 3.4, 16.75, 21.75, 16, 'stone', 'south', 180, X, Z, 62, tag='body')
    e += [El((X, 21.0, Z), (7, 1, 7), None, 'copper', 'up', tag='cap')]
    e += arc(12.5, 5, 7, 23, 29, [45 * k for k in range(8)], 'stone', 'south up down', x=X, step=45, tag='ring')
    # the aerial
    e += staves(0.6, 2.6, 55.5, 58.5, 8, 'stone', 'south', 180, X, 9, 30, tag='knob') + [El((X, 58.6, 9), (3, 1, 3), None, 'stone', 'up north south east west', tag='knob')]
    e += [box(X - .5, X + .5, 59.1, 65.1, 8.5, 9.5, 'metal', 'north south east west up', tag='pole'), El((X, 63.7, 9), (11, 1, 1), rot(y=22.5), 'metal', 'north south up down', tag='arm')]
    for s in (-1, 1):
        e += [El(np.array([X, 62.9, 9]) + rot(y=22.5) @ np.array([s * 5.8, 0, s * 0.6]), (1, 5, 4), rot(y=22.5) @ rot(z=s * 22.5), 'copper', tag='cup')]

    def art(cv, tags, P, row, col):
        up = (tags == 'body') & (cv.nrm[..., 2] > .97) & (P[..., 1] < 6.4)       # the arrow under the mouth
        up &= (np.abs(P[..., 0] - X) < 1) | ((P[..., 1] > 4.4) & (np.abs(P[..., 0] - X) < 2))
        cv.rgba[..., :3][up] = hexes('#4594db')[0]

    return Machine('core_plort_intake', e, seed=3, look=ENAMEL, art=art).bake()


def gauge():
    x, z = TUBE
    e = staves(5.5, 9.5, 0, 2, 16, 'copper', 'south up', 180, x, z, tag='foot') + staves(5.4, 8.4, 2, 13, 16, 'stone', 'south up', 180, x, z, tag='tube')
    e += [s for i, s in enumerate(staves(4.4, 7.4, 13, 42, 16, 'stone', 'south', 180, x, z, tag='tube')) if min(i, 16 - i) > 1]
    for y0, y1 in ((13, 15), (40, 42)):
        e += staves(4.4, 7.4, y0, y1, 16, 'stone', 'south up down', 22.5, x, z, tag='tube')
    e += [box(x - 5, x + 5, 14, 41, z, z + 4.2, 'metal', 'south', tag='back')]
    e += staves(1.6, 4.6, 41.2, 47.2, 16, 'stone', 'south', 180, x, z, 30, tag='tube') + staves(2.6, 4.6, 46.8, 49.8, 16, 'copper', 'south up', 180, x, z, tag='cap') + [lid(3, 46.8, 49.8, 'copper', x, z, tag='cap')]
    return Machine('core_plort_gauge', e, seed=4, look=ENAMEL).bake()


def shine(ramp, w, h, rows=None, colour=None, at=(1, 1)):
    """A lit plate w x h: light above, dark below, a small drawing on it."""
    r = np.arange(h)
    v = np.clip(2 + (r < 2) * 1 + (r == 0) * 1 - (r == h - 1) * 1, 0, len(ramp) - 1)
    out = np.repeat(np.array(ramp)[v][:, None], w, 1)
    if rows:
        for j, line in enumerate(rows):
            for i, c in enumerate(line):
                if c == 'x':
                    out[at[0] + j, at[1] + i] = hexes(colour)[0]
    return out


def plort(kind):
    """The screen: nothing asked for, or that slime's plort as its item shows it."""
    if kind == 'none':
        return shine(DARK, 14, 14, CROSS, '#7888be', (3, 3))
    out = shine(SCREEN, 14, 14)
    i = Image.open(K.ASSETS / 'textures' / 'item' / f'{kind}_plort.png').convert('RGBA')
    i = i.crop(i.getbbox())
    i = np.array(i if max(i.size) <= 14 else i.resize([max(1, round(v * 14 / max(i.size))) for v in i.size], Image.NEAREST))
    y, x = (14 - i.shape[0]) // 2, (14 - i.shape[1]) // 2
    on = i[..., 3] > 127
    out[y:y + i.shape[0], x:x + i.shape[1]][on] = i[..., :3][on] / 255
    return out


# what is on or off, as (x, y) on its picture: the mouth, the line of light over the screen, a bar of the gauge
LIT = {'mouth': ((1, 1), (17, 1), shine(DARK, 9, 9, CROSS, '#ff5a92'), shine(GREEN, 9, 9, SMILE, '#c9ffe0')), 'strip': ((1, 13), (17, 13), shine(DARK, 12, 1), shine(SCREEN[2:], 12, 1)),
       'bar': ((1, 17), (17, 17), shine(DARK, 8, 3), shine(GREEN, 8, 3))}


def picture(size, plates):
    """A square picture with plates at their places, each with a rim of its own edge."""
    im = np.zeros((size, size, 3)) + np.array(DARK[0])
    for (x, y), p in plates:
        h, w = p.shape[:2]
        im[y - 1:y + h + 1, x - 1:x + w + 1] = np.pad(p, ((1, 1), (1, 1), (0, 0)), 'edge')
    return np.dstack([(im * 255).round(), np.full((size, size), 255)]).astype(np.uint8)


def plate(at, w, h, uv, size):
    """A lit face to the front, as an element of a block model; uv: its corner on a picture of that size, px."""
    x, y, z = at
    u, v, w1, h1 = (n * 16 / size for n in (*uv, w, h))
    return {'from': [K.num(q) for q in (x, y, z - 0.4)], 'to': [K.num(q) for q in (x + w, y + h, z)], 'shade_direction_override': 'up', 'light_emission': 15,
            'faces': {'south': {'uv': [K.num(q, 4) for q in (u, v, u + w1, v + h1)], 'texture': '#0'}}}


def plates(texture, *els):
    return {'ambientocclusion': False, 'textures': {'0': f'mcslime:block/{texture}', 'particle': f'mcslime:block/{texture}'}, 'elements': list(els)}


def low(at, up):
    """A place as seen from the block up cells higher."""
    return at[0], at[1] - 16 * up, at[2]


# ------------------------------------------------------------------------------------------------ the stand

DISH = 15.5                                                    # how far the five dishes' middles lie from the stand's


def inside(P, c, m):
    """How far within the edge of the dish round c, turned by m, a point lies, seen from above."""
    q = np.abs((P - c) @ m)
    return np.minimum(np.minimum(7 - q[..., 0], 7 - q[..., 2]), (10 - q[..., 0] - q[..., 2]) / math.sqrt(2))


def stand():
    e = staves(22, 26, 0, 2, 16, 'wall', 'south up', 180, tag='step') + staves(17, 24, 0, 5, 16, 'copper', 'south up', 180, tag='low') + staves(10, 18, 4, 8, 16, 'copper', 'south up', 180, tag='top')
    e += [El((8, 6.6, 8), (20, 1, 20), None, 'copper', 'up', tag='pool')]
    turns = [rot(y=a) for a, _ in SIGNS.values()]
    middles = [m @ np.array([0, 9, DISH]) + K.AX for m in turns]
    for m in turns:
        for d in post(7, 7, 9, 4, 'copper', 8, 8, front=False, tag='dish'):
            d.c, d.m = m @ (d.c - K.AX + (0, 0, DISH)) + K.AX, m @ d.m
            e.append(d)
    e += [El(m @ np.array([0, 9.3 - .5, DISH]) + K.AX, (9, 1, 9), m, 'glow', 'up', tag='sign_' + c) for c, m in zip(SIGNS, turns)]
    drawn = {c: np.array([[ch == 'X' for ch in line] for line in rows]) for c, (_, rows) in BELLS.items()}

    def tone(P, L, N, tags):
        r, up = np.hypot(P[..., 0] - 8, P[..., 2] - 8), N[..., 1] > .9
        t = np.where(up & (tags == 'low') & (np.abs(r - 21.4) < .55), -1.4, 0.0)
        d = np.max([inside(P, c, m) for c, m in zip(middles, turns)], 0)                            # how far within the nearest dish's edge
        t = np.where(up & (tags == 'dish'), np.where(d < 1, 1.4, np.where(d < 2, -1.6, -.5)), t)   # a light rim, a dark line, and the bed the sign lies in
        return np.where(up & (tags == 'top'), np.where((d > -1.3) | (np.abs(r - 11) < .6), -1.4, .2), t)

    def art(cv, tags, P, row, col):
        u, v = P[..., 0] - 8, P[..., 2] - 8
        r, a = np.hypot(u, v), np.degrees(np.arctan2(u, v))
        w = tags == 'pool'                                     # water under a bronze star with five arms, which point between the dishes
        near = np.abs((a + 36 + 36) % 72 - 36)
        star = (r * np.sin(np.radians(near)) < 1.0) | (np.abs(r - 3) < .8) & (r < 3.8)
        n = np.clip(2 + np.round(1.2 * np.sin(u * .9 + 1.3 * np.sin(v * .6)) * np.cos(v * .8)), 0, len(WATER) - 1).astype(int)
        cv.rgba[..., :3][w & ~star] = np.array(WATER)[n][w & ~star]
        under = w & ~star & np.roll(w & star, 1, 0)
        cv.rgba[..., :3][under] = np.array(WATER)[0]
        for c, (_, light) in SIGNS.items():
            w = tags == 'sign_' + c
            on = np.zeros_like(w)
            on[w] = drawn[c][row[w], col[w]]
            cv.rgba[..., :3][w] = np.array(hexes(light)[0]) * .72 + .28
            t.cut |= w & ~on

    t = Machine('core_water_stand', e, seed=5, extra=tone, art=art, patina=lambda P, tags: (tags == 'low') & (np.sin(P[..., 0] * .33) * np.cos(P[..., 2] * .29) > .72))
    return t.bake()


# ------------------------------------------------------------------------------------------------ the shower

def shower():
    """y 0 is the ceiling: the top of its block."""
    e = staves(24, 39, -8, 0, 16, 'stone', 'south down', 180, tag='rim') + staves(33, 38, -24, -8, 16, 'stone', 'south', 180, lean=-35, tag='dome') + staves(24.8, 28.8, -35.1, -21.1, 16, 'stone', 'south', 180, lean=-60, tag='dome')
    e += staves(10, 17, -34, -27, 16, 'copper', 'south down', 180, tag='neck') + [lid(10, -34, -27, 'copper', up=False, down=True, tag='neck')] + staves(2, 6, -52, -33, 8, 'metal', 'south', 180, tag='pipe')
    c, R = -68.0, 20.0
    for lat in (67.5, 45, 22.5, 0, -22.5, -45, -67.5):
        a = math.radians(lat)
        top, y = R * math.cos(a) - 4 * math.sin(a), c + R * math.sin(a) + 4 * math.cos(a)
        e += staves(max(.5, top - 3), top, y - 8, y, 16, 'copper' if lat == 0 else 'stone', 'south', 180, lean=lat, tag='ball')
    e += staves(10, 14, -101.6, -85.6, 16, 'stone', 'south', 180, lean=45, tag='dish') + staves(24, 30, -107, -97, 16, 'copper', 'south north up down', 180, tag='edge')
    e += [El((8, -103.5 - K.STEP * k, 8), (20, 1, 48), rot(y=22.5 * k + 11.25), 'metal', 'down', tag='sieve') for k in range(8)]

    def art(cv, tags, P, row, col):
        w = tags == 'sieve'
        cv.rgba[..., :3][w & holes(P[..., 0] - 8, P[..., 2] - 8)] = hexes('#64afea')[0]

    return Machine('core_sprinkler', e, seed=7, look=ENAMEL, art=art).bake()


def holes(u, v):
    """The shower's holes: rings 6 px apart."""
    r = np.hypot(u, v)
    ring = np.round(r / 6) * 6
    n = np.maximum(1, ring)
    k = np.round(np.arctan2(v, u) / (2 * np.pi / n)) * (2 * np.pi / n)
    return (np.hypot(u - ring * np.cos(k), v - ring * np.sin(k)) < 1.3) & (ring < 20)


# ------------------------------------------------------------------------------------------------ tar and water

def noise(p, f, seed=0):
    """Smooth noise from -1 to 1 at the points p. The barrier's shape (CoreBarrierMesh) uses the same."""
    q = np.asarray(p, float) * f + 37.7 * seed + 100
    i = np.floor(q).astype(np.int64)
    t = q - i
    t, s = t * t * (3 - 2 * t), 0
    for a, b, c in np.ndindex(2, 2, 2):
        h = ((i[..., 0] + a) * 73856093) ^ ((i[..., 1] + b) * 19349663) ^ ((i[..., 2] + c) * 83492791)
        h = (h ^ (h >> 13)) * 1274126177
        s = s + (((h ^ (h >> 16)) & 0xffff) / 32767.5 - 1) * (t[..., 0] if a else 1 - t[..., 0]) * (t[..., 1] if b else 1 - t[..., 1]) * (t[..., 2] if c else 1 - t[..., 2])
    return s


def red_tar(n, seed):
    """An n x n tile that goes on over its edges: tar that water has hit, glowing red with white veins."""
    a, b = np.meshgrid(np.arange(n), np.arange(n))
    t = 2 * np.pi / n
    p = np.stack([np.cos(a * t) * 1.6 + 3, np.sin(a * t) * 1.6 + np.cos(b * t) * 1.6, np.sin(b * t) * 1.6 + 5], -1)
    w = p + .55 * np.stack([noise(p, 1.3, k + seed) for k in (1, 2, 3)], -1)
    ramp = np.array(hexes('#8f1840', '#b8204c', '#dc2f58', '#f04a69', '#ff6f86', '#ff93a8'))
    im = ramp[np.clip(np.round((noise(w, 1.5, seed) + .8) * 3.4), 0, 5).astype(int)]
    vein = np.abs(noise(w, 1.15, seed + 7))
    for most, c in ((.17, '#ff9ec8'), (.10, '#ffd0e4'), (.045, '#fff4fa')):
        im[vein < most] = hexes(c)[0]
    return solid(im)


def solid(im):
    return np.dstack([np.round(im * 255), np.full(im.shape[:2], 255)]).astype(np.uint8)


def ball():
    """The skin of the ball of water, see-through."""
    a, b = np.meshgrid(np.arange(32), np.arange(32))
    q = noise(np.stack([a, b, a * 0], -1), .16, 3)
    im = np.zeros((32, 32, 4), np.uint8) + np.array((86, 176, 246, 150), np.uint8)
    for w, c in ((q > .25, (140, 214, 255, 175)), (q > .55, (214, 244, 255, 215)), (q < -.45, (52, 128, 224, 160))):
        im[w] = c
    return im


def ribbon():
    """The ring of water round the ball: three rows, light at both edges."""
    im = np.zeros((16, 16, 4), np.uint8) + np.array((206, 240, 255, 200), np.uint8)
    im[1::3] = (120, 206, 255, 150)
    return im


def stream():
    """What falls from the shower: eight threads two px wide, each with a brighter stretch, over 64 px and on from there."""
    im = np.zeros((64, 16, 4), np.uint8) + np.array((176, 226, 255, 120), np.uint8)
    for k in range(8):
        for i in range(3):
            at = (k * 23 + i * 21 + 5 * (k % 3) * i) % 64
            im[np.arange(at, at + 6 + (k + i) % 4) % 64, 2 * k:2 * k + 2] = (226, 246, 255, 170)
    return im


# ------------------------------------------------------------------------------------------------ files

TURNS = {'south': 0, 'west': 90, 'north': 180, 'east': 270}
NOTHING = {'model': 'mcslime:block/core_fight_part'}           # no more than the dust of breaking


def turned(when, model):
    """For all four ways it can face, when holds: this model."""
    return [{'when': when | {'facing': f}, 'apply': {'model': f'mcslime:block/{model}', **({'y': y} if y else {})}} for f, y in TURNS.items()]


def files():
    made = [intake(), gauge(), stand(), shower()]
    a, b, c, d = made
    out = {f'textures/block/{t.name}.png': t.rgba for t in (a, b, c)}

    # the intake: its eight blocks, and on the third the screen and what is on or off
    whole = []
    for (x, y, _), m in a.split([(x, y, 0) for y in range(4) for x in range(2)]).items():
        out[f'models/block/{a.name}_{x + 2 * y}.json'] = m
        whole += turned({'part': str(x + 2 * y)}, f'{a.name}_{x + 2 * y}')
    out['textures/block/core_plort_lights.png'] = picture(32, [(at, p) for q in LIT.values() for at, p in ((q[0], q[2]), (q[1], q[3]))])
    out['textures/block/core_plort_screens.png'] = picture(64, [((1 + 16 * (i % 4), 1 + 16 * (i // 4)), plort(k)) for i, k in enumerate(WANTS)])
    for i, k in enumerate(WANTS):
        out[f'models/block/core_plort_screen_{k}.json'] = plates('core_plort_screens', plate(low(SCREEN_AT, 1), 14, 14, (1 + 16 * (i % 4), 1 + 16 * (i // 4)), 64))
        whole += turned({'part': '2', 'want': k}, f'core_plort_screen_{k}')
    for on, k in enumerate(('false', 'true')):
        out[f'models/block/{a.name}_lit_{k}.json'] = plates('core_plort_lights', plate(low(MOUTH_AT, 1), 9, 9, LIT['mouth'][on], 32), plate(low(STRIP_AT, 1), 12, 1, LIT['strip'][on], 32))
        whole += turned({'part': '2', 'lit': k}, f'{a.name}_lit_{k}')
    out[f'blockstates/{a.name}.json'] = {'multipart': whole}

    # the gauge: its four blocks, and on the second its bars
    whole = []
    for (_, y, _), m in b.split([(0, y, 0) for y in range(4)]).items():
        out[f'models/block/{b.name}_{y}.json'] = m
        whole += turned({'part': str(y)}, f'{b.name}_{y}')
    for n in range(FULL + 1):
        out[f'models/block/{b.name}_fill_{n}.json'] = plates('core_plort_lights', *(plate((TUBE[0] - 4, 15.7 + 4 * i - 16, TUBE[1] + 4.7), 8, 3, LIT['bar'][i < n], 32) for i in range(FULL)))
        whole += turned({'part': '1', 'fill': str(n)}, f'{b.name}_fill_{n}')
    out[f'blockstates/{b.name}.json'] = {'multipart': whole}

    parts = c.split([(x, 0, z) for z in (-1, 0, 1) for x in (-1, 0, 1)], (0, 0, 0))
    state = {}
    for (x, _, z), m in parts.items():
        n = x + 1 + 3 * (z + 1)
        state[f'part={n}'] = {'model': f'mcslime:block/{c.name}_{n}'} if m['elements'] else NOTHING
        if m['elements']:
            out[f'models/block/{c.name}_{n}.json'] = m
    out[f'blockstates/{c.name}.json'] = {'variants': state}

    out[f'textures/effect/{d.name}.png'] = d.rgba
    out[f'part_models/{d.name}.json'] = {'textures': {'0': f'mcslime:effect/{d.name}', 'particle': f'mcslime:effect/{d.name}'}, 'elements': [e.json() | {'faces': d.named(n, e)} for n, e in enumerate(d.els)]}
    for name in ('core_sprinkler', 'core_tarr_growth'):
        out[f'blockstates/{name}.json'] = {'variants': {'': NOTHING}}
    out |= {'textures/entity/slime/core_barrier.png': solid(skin.skin(256, 256, False, 16, (3, 3), 13)[..., :3]), 'textures/entity/slime/core_tar_red.png': red_tar(64, 1), 'textures/entity/slime/core_barrier_red.png': red_tar(256, 5),
            'textures/effect/core_water_ball.png': ball(), 'textures/effect/core_water_ribbon.png': ribbon(), 'textures/effect/core_water_stream.png': stream()}
    return made, out


def tell(made):
    for t in made:
        bad = flicker(t.els)
        print(f'{t.name:18} {t.counts()[0]:4} boxes {t.counts()[1]:4} faces; sheet {t.tw} x {t.th}, {t.area():.0%} full; {len(bad)} pairs too near')
        for i, g, j, h, apart, px in bad[:12]:
            print('   ', t.els[i].tag, g, t.els[j].tag, h, apart, px)


if __name__ == '__main__':
    things, everything = files()
    tell(things)
    off = save(everything, *([Path(sys.argv[sys.argv.index('--to') + 1])] if '--to' in sys.argv else []))
    sys.exit('--check' in sys.argv and bool(off))
