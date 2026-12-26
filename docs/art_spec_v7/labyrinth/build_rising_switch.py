"""The portal switch that comes up out of the ground and sinks into it (SR2's labyPortalSwitch, seen as ruinSwitch in the Labyrinth).

Step 0
1. What: the switch that opens a portal or a big gate. A round flagged step with a bronze ring; in the ring a hole with two half lids, out
   of which a stone foot with a bronze collar rises, and on it the head with a round button before and behind.
   white: the overworld's, pale stone, its head the white cube the user asked for (2026-12-11, stays). bronze: the Labyrinth's.
2. How it looks: dull stone in soft patches, bronze with a light upper edge; the ring round the button gives a soft light, a rainbow once pressed.
3. From: a millstone with an iron tyre, and a ship's compass on its stand.
4. SR2: shape and sizes from Environment/Prefab/Labyrinth/Mesh/labyPortalSwitch_*.glb (px at 70 %: flags r 24, bronze ring r 11.4 to 15.2,
   foot r 9.4, 32 high), colours from the user's recording (play5 seg_008 0:34, play4 seg_003 3:12) and docs/collab/reference_sr2_switch.
   Vanilla for texel size and contrast: block/polished_andesite, block/copper_block.

Writes the block states of portal_switch and labyrinth_portal_switch, models/block/portal_switch/<style>_up, _up_on (standing, pressed), _open (the hole,
while PortalSwitchRenderer draws the head and the lids) and _down.json (the lids shut), models/part/portal_switch_<style>_*.json (what moves),
the items' models and textures/block/portal_switch_<style>(_on).png.
usage: build_rising_switch.py [--check] [--to <assets folder>]"""
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np

import sky_kit as K
from sky_kit import El, Thing, arc, box, hexes, lid, num, post, rot, save, staves

PALE = hexes('#5f5d72', '#76748a', '#908ea2', '#a5a3b5', '#b6b4c3', '#c7c5d2', '#d8d6e1', '#e4e2ea', '#efedf2')              # portal_switch's own stone
LILAC = hexes('#584f6b', '#6b617e', '#7e7492', '#9287a5', '#a59ab5', '#b7adc5', '#c8bfd3', '#d8d0df', '#e8e2ea')             # the Labyrinth's foot
ROSE = hexes('#6b4a58', '#825f6c', '#99757f', '#ae8b91', '#c0a0a2', '#cfb3b0', '#dbc4bd', '#e5d3c9', '#eee1d6')              # its flags: mauve in the shade, cream in the light
SAND = hexes('#6a6577', '#7e788a', '#938d9c', '#a7a1ae', '#b8b2bd', '#c7c2cb', '#d5d0d6', '#e1dde1', '#ece9eb')              # the overworld's flags
PIT = hexes('#17121f', '#1e1829', '#272034', '#31283f')
PEARL = hexes('#a59ab8', '#bdb2cc', '#d2c8dc', '#e3dbe9', '#efe9f2', '#f8f4f8')
BOW = hexes('#ffe27a', '#ffb25e', '#ff8f92', '#e88fee', '#a6a6ff', '#8fe0f2', '#a8f0b4')                                    # round the button once pressed
GLASS = hexes('#e6f2c0', '#c0ebc4', '#9adfc6', '#8fd0d4', '#9dbdea', '#bfaae8', '#e6b2dc')                                  # the ball, from its top down
STYLES = {'white': (PALE, SAND, .5), 'bronze': (LILAC, ROSE, -.5)}            # stone, flags, how much lighter than the ramp's fourth
BLOCKS = {'portal_switch': ('white', False), 'labyrinth_portal_switch': ('bronze', True)}       # block: style, whether its head is SR2's ball
JOBS = [(*b, lit) for b in BLOCKS.values() for lit in (False, True)]
GLOW = {False: 6, True: 13}                                    # the light of the ring round the button (PortalSwitchRenderer has the same)
HOLE = 11.4                                                    # the bronze ring's inner side
SLIDE = 11.4                                                   # how far each lid slides away
PRESS = 1.0                                                    # how far a pressed button goes in
MID, FRONT = 24.0, 10.0                                        # the buttons' middle and how far they stand out: PortalSwitchRenderer draws its light there


def turned(els, m, at):
    """els turned by m round the point at."""
    at = np.array(at, float)
    for e in els:
        e.c, e.m = m @ (e.c - at) + at, m @ e.m
    return els


def step():
    """What stays on the ground: sixteen flags, one of every four small and lower, and the bronze ring."""
    e = staves(14, 24, 0, 1.6, 16, 'stone', 'south up', 180, tag='flag')
    for k, f in enumerate(e):
        if k % 4 == 2:
            f.c[1] -= .35
    return e + staves(HOLE, 15.2, 0, 2.8, 16, 'copper', 'south north up', 180, tag='ring')


def pit():
    return [El((8, .3 - .5, 8), (24, 1, 24), None, 'metal', 'up', tag='pit')]


def lids():
    """The two half lids, shut; the one before the middle first."""
    out = []
    for s in (1, -1):
        half = [box(8 - w / 2, 8 + w / 2, -.3, .7, 8 + a, 8 + b, 'stone', 'up', tag='lid') for a, b, w in ((0, 3, 24), (3, 6, 24), (6, 9, 22), (9, 12, 16))]
        half.append(box(-3, 19, -.95, 1.05, 8, 10, 'copper', 'up north south', tag='seam'))
        out += half if s > 0 else turned(half, rot(y=180), (8, 0, 8))
    return out


def button(z, y, front, pressed, faces):
    """The round button towards the south: its bronze rim from z on, the ring of light, and the button itself."""
    e = arc(y, 5.9, 7.54, z, 8 + front - .8, np.arange(16) * 22.5, 'copper', faces, tag='rim')
    e += arc(y, 4.6, 7, 6 + front - 1.4, 8 + front - 1.4, np.arange(16) * 22.5, 'glow', 'south', tag='light')
    disc = staves(2.5, 5.1, 0, 4, 16, 'metal', 'south up', 180, tag='button') + [lid(3, 0, 4, 'metal', tag='button')]
    for d in disc:                                             # it stood upright: now its top looks south
        d.c = rot(x=90) @ (d.c - (8, 0, 8)) + (8, y, 8 + front - 4 - PRESS * pressed)
        d.m = rot(x=90) @ d.m
    return e + disc


def head(ball, lit):
    y = MID - .5 if ball else MID
    e = staves(8, 9.4, .4, 4.6, 16, 'stone', 'south up', 180, tag='foot')
    low = staves(4.6, 6.6, 3.2, 7.2, 16, 'stone', 'south', 180, lean=48, tag='foot')
    for b in low:
        b.seams = (True, False)                                 # no light line where the next one stands on it
    e += low + staves(3.4, 5, 6.2, 12.2, 16, 'stone', 'south', 180, lean=20, tag='foot')
    e += staves(3.7, 5.6, 12, 17 if ball else 16, 16, 'copper', 'south down' + ' up' * ball, 180, tag='collar')
    one = button(13.8 if ball else 15.2, y, FRONT + .6 * ball, lit, 'south north up' if ball else 'south up') + [box(7, 9, 13.2, 15.2, 13, 14.7, 'copper', 'south east west up down', tag='stud')]
    if ball:                                                   # three rings of sixteen bars from rim to rim, lying like a barrel's staves
        R, h, axis = 8.5, 5, rot(x=90)
        for lat in (30, 0, -30):
            a = math.radians(lat)
            top, up = R * math.cos(a) - h / 2 * math.sin(a), R * math.sin(a) + h / 2 * math.cos(a)
            for b in staves(top - 2, top, up - h, up, 16, 'metal', 'south', 180, lean=lat, tag='ball'):
                b.c, b.m = axis @ (b.c - (8, 0, 8)) + (8, y, 8), axis @ b.m
                # written with its outer side up: as a stave that lies down, the topmost would begin past the 32 px a model may reach
                e.append(El(b.c, 2 * b.h[[0, 2, 1]], b.m @ rot(x=90), b.mat, 'up', tag=b.tag))
                if abs(b.c[1] - y) < .3:                       # the bronze band over the two sides
                    e.append(El(b.c + b.m @ np.array([0, 0, 1.1]) - (0, .2 * (lat != 0), 0), (3, 5, 1), b.m, 'copper', 'south east west', tag='band'))
    else:                                                      # the band runs from rim to rim over the two other sides
        cube = post(8, 16, 32, 2, 'stone', front=False, tag='cube')
        for b in cube:
            if 'south' not in b.faces:                          # their ends show over the lower corners
                b.faces = [*b.faces, 'north', 'south']
            elif abs(b.c[0] - 8) > 1:
                b.c[1] = 24 - .2
        e += cube + [b for b in post(8.7, 22.3, 25.3, 2.2, 'copper', front=False, down=True, tag='band') if abs(b.c[0] - 8) > 5]
    return e + one + turned([El(o.c.copy(), 2 * o.h, o.m.copy(), o.mat, ' '.join(o.faces), tag=o.tag) for o in one], rot(y=180), (8, 0, 8))


def bow(a):
    """The colour of the rainbow at a turns of the circle."""
    q = np.asarray(a) % 1 * len(BOW)
    i = q.astype(int) % len(BOW)
    f = (q - np.floor(q))[..., None]
    return np.array(BOW)[i] * (1 - f) + np.array(BOW)[(i + 1) % len(BOW)] * f


class Switch(Thing):
    def __init__(self, style, ball, lit):
        self.style, self.ball, self.lit = style, ball, lit
        parts = {'step': step(), 'pit': pit(), 'lids': lids(), 'head': head(ball, lit)}
        for k, v in parts.items():
            for e in v:
                e.part = k
                e.true = bool(np.any(np.abs(2 * e.h - np.round(2 * e.h)) > 1e-6))        # 16 texels a block on those too that are not whole px wide
        super().__init__('portal_switch_' + style, [e for v in parts.values() for e in v], seed=4, extra=self.tone, copper=K.ROSE)      # materials.json: the switch keeps the rose copper

    def tone(self, P, L, N, tags):
        u, v = P[..., 0] - 8, P[..., 2] - 8
        r, a = np.hypot(u, v), np.degrees(np.arctan2(u, v))
        up = N[..., 1] > .9
        s = np.floor((a + 11.25) / 22.5).astype(int) % 16
        small = s % 4 == 2
        edge = np.minimum(np.abs(r * np.sin(np.radians(a - 33.75 - 90 * np.round((a - 33.75) / 90)))), np.abs(r * np.sin(np.radians(a - 56.25 - 90 * np.round((a - 56.25) / 90)))))
        t = np.where(tags == 'flag', np.where(small, -1.5, .3) + np.where(up & (edge < .7), -2.0, 0) + np.where(up & (r > 22.9), .9, 0), 0.0)
        t = np.where((tags == 'ring') & up, np.where((r < 12.4) | (r > 14.2), 1.0, -.7), t)
        t = np.where((tags == 'lid') & up, np.where(np.abs(r - 8) < .6, -1.3, -.4), t)
        t = np.where(tags == 'seam', .6, t)
        c = np.maximum(np.abs(u), np.maximum(np.abs(v), np.abs(P[..., 1] - 24)))
        t = np.where((tags == 'rim') & (np.abs(N[..., 2]) > .9), np.where(np.hypot(u, P[..., 1] - MID + .5 * self.ball) < 6.7, -1.3, .5), t)
        two = np.sort(np.stack([np.abs(u), np.abs(v), np.abs(P[..., 1] - 24)], -1), -1)[..., 1]
        return np.where(tags == 'cube', np.where(two > 6.9, 1.4, np.where((two > 5.4) & (two < 6.4), -1.0, .3)), t)

    def paint(self):
        stone, flags, off = STYLES[self.style]
        old = dict(K.MATS)
        K.MATS['stone'] = (stone, off, *old['stone'][2:])
        try:
            super().paint()
        finally:
            K.MATS.clear()
            K.MATS.update(old)
        cv = self.cv
        row, col, _, _ = cv.face_rc()
        tags = np.where(cv.mask, np.array([e.tag for e in self.els] + [''], object)[cv.owner], '')
        P, rgb = cv.pos, cv.rgba[..., :3]
        u, v, y = P[..., 0] - 8, P[..., 2] - 8, P[..., 1]
        w = (tags == 'flag') | (tags == 'lid')                  # the same tones out of the flags' own ramp
        near = np.abs(rgb[w][:, None] - np.array(K.fine(stone))).sum(-1).argmin(1)
        rgb[w] = np.array(K.fine(flags))[near]
        w = tags == 'pit'
        r = np.maximum(np.abs(u), np.abs(v)) * .5 + np.hypot(u, v) * .5
        rgb[w] = np.array(PIT)[np.clip(np.round((r - 8.6) * 1.1 + .4 * self.soft((3, 3), .25)), 0, 3).astype(int)][w]
        mid = MID - .5 * self.ball
        rr, turn = np.hypot(u, y - mid), np.arctan2(u, y - mid) / (2 * np.pi)
        w = tags == 'button'
        lv = 3.7 - 1.3 * (rr > 4.3) - .9 * (np.abs(rr - 3.1) < .55) + .4 * self.soft((3, 3), .2)
        rgb[w] = np.array(PEARL)[np.clip(np.round(lv + .6 * self.lit), 0, 5).astype(int)][w]
        w = tags == 'light'
        rgb[w] = (bow(turn * np.sign(v)) if self.lit else np.broadcast_to(np.array(hexes('#f3e2f4')[0]), rgb.shape))[w]
        if self.lit:                                            # what the light falls on
            w = (tags == 'collar') | (tags == 'stud') | ((tags == 'rim') & (rr < 7.0))
            rgb[w] = rgb[w] * .45 + np.array(hexes('#ffd98a')[0]) * .55 * (.55 + .45 * rgb[w].mean(-1, keepdims=True) / .75)
        w = tags == 'ball'
        if w.any():
            self.glass(rgb, w, u, y - mid, v)

    def glass(self, rgb, w, u, h, v):
        """SR2's ball: pale rainbow glass that changes softly from its top down and towards the rims, with two raised lines."""
        q = np.clip(.5 - np.degrees(np.arctan2(h, np.abs(u))) / 180 + .16 * (np.abs(v) / 6) ** 2, 0, .999) * (len(GLASS) - 1) * 2
        i = np.floor(q) / 2
        c = (np.array(GLASS)[np.floor(i).astype(int)] + np.array(GLASS)[np.ceil(i).astype(int)]) / 2
        z = np.abs(v)
        c = np.where((np.abs(z - 3.5) < .5)[..., None], c * .15 + .85 * np.array([1, .985, .95]), np.where((np.abs(z - 4.5) < .5)[..., None], c * .82, c))
        rgb[w] = np.clip(c + .03 * self.lit, 0, 1)[w]

    # ---------------------------------------------------------------------------------------------- what the game reads

    def elements(self, part, light=None):
        """The part's elements; light: only the glowing rings, or all but them."""
        out = []
        for n, e in enumerate(self.els):
            if e.part != part or light is not None and light != (e.tag == 'light'):
                continue
            j = e.json()
            j['faces'] = {f: {'uv': self.uv[(n, f)], 'texture': '#0'} for f in e.faces}
            if e.tag == 'light':
                j['light_emission'] = GLOW[self.lit]
            out.append(j)
        return out

    def model(self, *elements):
        t = 'mcslime:block/' + self.name + '_on' * self.lit
        return {'ambientocclusion': False, 'textures': {'0': t, 'particle': t}, 'elements': [j for e in elements for j in e]}

    def icon(self):
        """The standing switch in the hand and in the menus, where the block model that was there before stood."""
        show = lambda s, turn=(0, 0, 0), up=0: {'rotation': list(turn), 'translation': [0, up, 0], 'scale': [s, s, s]}
        return {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': {'0': 'mcslime:block/' + self.name, 'particle': 'mcslime:block/' + self.name},
                'display': {'gui': show(.32, (30, 45, 0), -1.4), 'ground': show(.15, up=2), 'fixed': show(.3, up=-3), 'thirdperson_righthand': show(.15, (75, 45, 0), 2.5),
                            'firstperson_righthand': show(.2, (0, 45, 0))}, 'elements': self.elements('step') + self.elements('pit') + self.elements('head')}


def bake(job):
    return Switch(*job).bake()


def files():
    made = {}
    with ProcessPoolExecutor(4) as pool:
        t = dict(zip(JOBS, pool.map(bake, JOBS)))
    for block, (style, ball) in BLOCKS.items():
        off, on = t[style, ball, False], t[style, ball, True]
        at, still = f'models/block/portal_switch/{style}_', off.elements('step') + off.elements('pit')
        made[at + 'up.json'] = off.model(still, off.elements('head'))
        made[at + 'up_on.json'] = on.model(on.elements('step'), on.elements('pit'), on.elements('head'))
        made[at + 'open.json'] = off.model(still)
        made[at + 'down.json'] = off.model(off.elements('step'), off.elements('lids'))
        part = f'models/part/portal_switch_{style}_'
        for q in (off, on):
            made[part + 'head' + '_on' * q.lit + '.json'] = q.model(q.elements('head', False))
            made[part + 'light' + '_on' * q.lit + '.json'] = q.model(q.elements('head', True))
            made[f'textures/block/{q.name}{"_on" * q.lit}.png'] = q.rgba
        lid = off.elements('lids')
        made[part + 'lid_front.json'], made[part + 'lid_back.json'] = off.model(lid[:len(lid) // 2]), off.model(lid[len(lid) // 2:])
        made[f'models/item/{block}.json'] = off.icon()
        made[f'items/{block}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{block}'}}
        look = lambda active, lift: {'up': 'up_on' if active else 'up', 'down': 'down'}.get(lift, 'open')
        made[f'blockstates/{block}.json'] = {'variants': {f'active={str(a).lower()},facing={f},lift={m}': {'model': f'mcslime:block/portal_switch/{style}_{look(a, m)}', **({'y': y} if y else {})}
                                                          for f, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270)) for a in (False, True) for m in ('up', 'rising', 'sinking', 'down')}}
    for (style, ball, lit), q in t.items():
        n = {p: sum(len(e.faces) for e in q.els if e.part == p) for p in ('step', 'pit', 'lids', 'head')}
        print(f'{q.name}{"_on" * lit}: {len(q.els)} boxes, faces {n}, {q.rgba.shape[1]}x{q.rgba.shape[0]}, too near: {len(K.flicker(q.els))}')
    return made


if __name__ == '__main__':
    save(files(), *([Path(sys.argv[sys.argv.index('--to') + 1])] if '--to' in sys.argv else []))
