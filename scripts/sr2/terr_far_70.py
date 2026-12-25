"""Terrarium 19, the scenery (SR2 cellTerrarium_GatesOfGold's Mountains/tower1 and skyboxWalls, cellT_ExteriorWall's Main Nav/backTower and sideBridge and
Mountains/tower (1)) at 70%: two domed towers beside the golden gate, the high curved wall behind it, the great domed tower behind the round window, the
thin and the tall tower with the arched bridge between them, and the dome on the roof of the hall of knowledge. No one gets there: only their outsides, thin flat pieces on true circles, nothing within.

Middles stand on half blocks and two rows are three blocks high, so that a tower's quarters and storeys share their parts.

Run from the root of the repo, after building 18: python -I scripts/sr2/terr_far_70.py
"""
import json
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_building
import copper_trim as trim
import dream_kit as kit
import terr_play_70 as play
from dream_kit import G, LOG_ as log, SMOOTH
from terr_hall_70 import X, Z
from terr_play_70 import unit
from terr_wall_70 import UP

NAME = 'terr_far'
EAST, NORTH, BACK, THIN, TALL = (np.array([x, 0, z]) for x, z in ((296.5, -82.5), (291.5, -205.5), (187.5, -177.5), (159.5, -185.5), (247.5, -238.5)))
HALL = np.array([349.5, 0, -139.5])                                                         # the dome on the hall's roof
WALL, WR = np.array([238.5, 0, -185.5]), 41.0                                                # the high wall's middle and inner radius
ALONG = np.array([23, 0, -14]) / np.hypot(23, 14)                                            # the bridge: a span is 23, 14 blocks on, so that its spans share their parts
ACROSS = np.array([14, 0, 23]) / np.hypot(23, 14)
SPAN, HOLE = np.hypot(23, 14), 11.7
BRIDGE = np.array([165.5, 0, -195.5]) + ALONG * 12.0                                         # the middle of its first opening
TOP = 255                                                                                    # the world ends there
load = lambda kind: json.load(open(f'{kit.HERE}/{NAME}_{kind}.json', encoding='utf-8'))


def shade(n):
    return 'wall%d' % (60 if abs(n[1]) > .5 or abs(n[0]) > .88 else 80 if abs(n[2]) > .88 else 70)


BODIES = [(BACK, 24.4, 68, 176, 72, 252)] + [(np.array([x, 0, z]), 14.2, 70, y, 0, 360) for x, z, y in ((181.5, -165.5, 168), (194.5, -171.5, 164), (191.5, -183.5, 164))] \
    + [(BACK, 23.6, 161, 182, 0, 360), (THIN, 10.5, 54, 176, 0, 360), (THIN, 12.6, 78, 112, 0, 360), (THIN, 12.6, 175, 199, 0, 360), (TALL, 11.9, 46, 164, 0, 360), (TALL, 12.5, 163, 186, 0, 360),
       (TALL, 14.2, 185, 210, 0, 360), (TALL, 16.2, 213, 247, 0, 360), (NORTH, 15.4, 128, 212, 0, 360), (EAST, 15.4, 108, 191, 0, 360)]


def hidden(p):
    """whether a point lies within one of the towers"""
    for c, r, y0, y1, a0, a1 in BODIES:
        if y0 < p[1] < y1 and np.hypot(p[0] - c[0], p[2] - c[2]) < r - .35:
            if a1 - a0 == 360 or (np.degrees(np.arctan2(p[2] - c[2], p[0] - c[0])) - a0) % 360 < a1 - a0:
                return True
    return False


def plate(m, t, h, n, wide, high, mat=None):
    if hidden(m):
        return
    trim.box(m - n * .0625, t, h, n, (wide / 2 - .0002, high / 2 - .0002, .0625), mat or shade(n), (0, 0, 0, 0, 0, 1))


def turned(c, profile, a0=0, a1=360, mat=None, step=1.5, inward=False):
    """a surface of revolution out of flat pieces that look out (inward: in); profile: (radius, height) from below"""
    n = max(4, round(np.radians(a1 - a0) * max(r for r, _ in profile) / step / 4) * 4)
    A = np.radians(np.linspace(a0, a1, n + 1))
    for (r0, y0), (r1, y1) in zip(profile, profile[1:]):
        for a, b in zip(A, A[1:]):
            m = (a + b) / 2
            d, k = np.array([np.cos(m), 0, np.sin(m)]), np.cos((b - a) / 2)
            p, q = c + d * r0 * k + UP * y0, c + d * r1 * k + UP * y1
            t, h = np.cross(UP, d), q - p
            o = np.cross(t, h)
            o = unit(o if o @ (d + UP * .01) > 0 else -o) * (-1 if inward else 1)
            wide = 2 * np.sin((b - a) / 2) * (max(r0, r1) if abs(o[1]) < .85 else min(r0, r1))
            more = .06 if mat in ('glow', 'stone') else 0                                               # one colour: its pieces may lie on one another
            plate((p + q) / 2, t, h, o, wide + (.028 if abs(o[1]) < .85 else 0) + more, np.linalg.norm(h) + more, mat)


def shaft(c, r, y0, y1, **k):
    turned(c, [(r, y0 + 1.5 * i) for i in range(round((y1 - y0) / 1.5) + 1)], step=1.85, **k)


def hoop(c, r, y, wide, high, mat='stone', a0=0, a1=360, step=1.6):
    """a flat ring whose outside is at radius r, its underside at y"""
    k = int(np.ceil(wide / 1.5))
    for i in range(k):
        q = r - wide * (i + .5) / k
        trim.arc(c + UP * (y + high / 2), X * q, Z * q, UP, a0, a1, wide / k, high, mat, step=step)


def ledge(c, r, y0, y1, inner, **k):
    """SR2's labyPlatform_02: two lips and a hollow between them"""
    lip = min(1.4, (y1 - y0) * .3)
    hoop(c, r, y0, r - inner + .3, lip, **k)
    hoop(c, r, y1 - lip, r - inner + .3, lip, **k)
    n = int(np.ceil((y1 - y0 - 2 * lip) / 1.5))
    turned(c, [(r - .7, y0 + lip + (y1 - y0 - 2 * lip) * i / n) for i in range(n + 1)], **k)


def dome(c, r, y, high, ribs, first, mat='glow', top=.18, a0=0, a1=360):
    """a dome of white glass with bronze ribs, a ring and a stone lid"""
    e = np.arcsin(top)
    n = int(np.ceil(np.pi / 2 * (r + high) / 2 / 1.4))
    turned(c, [(r * np.cos(f), y + high * np.sin(f)) for f in np.linspace(0, np.pi / 2 - e, n + 1)], mat=mat, a0=a0, a1=a1)
    f = np.linspace(.02, np.pi / 2 - e, int(r * 1.3))
    for k in range(ribs):
        a = np.radians(first + 360 * k / ribs)
        d, s = np.array([np.cos(a), 0, np.sin(a)]), np.array([-np.sin(a), 0, np.cos(a)])
        if a0 <= (first + 360 * k / ribs - a0) % 360 + a0 <= a1:
            trim.line([c + d * (r + .15) * np.cos(v) + UP * (y + (high + .15) * np.sin(v)) for v in f], [s] * len(f), [unit(d * np.cos(v) / r + UP * np.sin(v) / high) for v in f], r * .07, .5)
    hoop(c, r + .55, y, .9, .9, 'copper', step=1.4)
    q, t = r * top + .6, y + high * np.cos(e)
    hoop(c, q + .4, t - .3, .9, .9, 'copper', step=1.2)
    play.drum(c, q, t - .4, min(TOP, t + .4))


def window(c, r, a, y, half=1.9, w=.75):
    """a small round-ended window in a tower: dark glass in a frame of stone"""
    d = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
    t, m = np.cross(UP, d), c + d * (r + .05) + UP * y
    trim.box(m, UP, t, d, (half, w, .06), 'steel', (0, 0, 0, 0, 0, 1))
    for s in (-1, 1):
        trim.box(m + UP * s * (half + w * .3) - d * .01, t, UP, d, (w * .8, w * .3, .06), 'steel', (0, 0, 0, 0, 0, 1))
        trim.arc(m + UP * s * half, t * w, UP * s * w, d, 0, 180, .4, .5, 'stone', step=.7)
        trim.bar(m + t * s * w - UP * half, m + t * s * w + UP * half, d, .4, .5, 'stone', step=1.3)


def towers():
    for c, foot, low, lid in ((EAST, 108, 161, 190), (NORTH, 128, 182, 211)):                # beside the golden gate
        shaft(c, 15.4, foot, lid + (lid - foot) % 2)
        hoop(c, 16.4, foot, 1.6, 1.2)
        ledge(c, 16.4, low, low + 6, 15.2)
        ledge(c, 17.4, lid, lid + 6, 15.0)
        hoop(c, 16.6, lid - 1.4, 1.3, 1.0, 'copper', step=1.5)
        dome(c, 15.6, lid + 6, 13.4, 6, 20)
        for a in ((-137, -158, 180) if c is EAST else (-158, 158, 180)):
            window(c, 15.4, a, lid - 5.8)
    for c, r, y0, y1, a0, a1 in BODIES[:4]:                                                  # behind the round window: half a great cylinder, three smaller ones before it
        shaft(c, r, y0, y1, a0=a0, a1=a1)
    shaft(BACK, 24.4, 165, 177, a0=72 - 180, a1=72)
    ledge(BACK, 25.2, 160.6, 165.4, 23.6)
    ledge(BACK, 26.1, 176, 181.3, 23.0)
    for a in range(-150, 200, 20):
        window(BACK, 24.4, a, 171)
    dome(BACK, 23.4, 181.3, 20.2, 6, 20)
    shaft(THIN, 10.5, 54, 176)                                                               # the thin one
    shaft(THIN, 12.6, 78, 112)
    ledge(THIN, 12.9, 112, 118, 10.4)
    ledge(THIN, 12.2, 169, 175, 10.4)
    shaft(THIN, 12.6, 176, 198)
    hoop(THIN, 13.1, 175.1, 2.6, 1.6)
    hoop(THIN, 13.1, 196.6, 1.2, 1.7)
    dome(THIN, 12.4, 198.3, 10.7, 6, 20)
    shaft(TALL, 11.9, 46, 164)                                                               # the tall one
    ledge(TALL, 12.8, 123.5, 130.5, 11.7)
    hoop(TALL, 12.7, 163, 1.2, 1.2)
    shaft(TALL, 12.5, 164, 186)
    hoop(TALL, 14.4, 185, 2.2, 1.0)
    shaft(TALL, 14.2, 186, 206)
    ledge(TALL, 17.2, 206, 215.6, 14.0)
    shaft(TALL, 16.2, 214, 244)
    for y in (215.4, 242.6):
        hoop(TALL, 16.9, y, 1.0, 2.2)
    ledge(TALL, 17.9, 245, 249, 16.0)
    turned(TALL, [(16.5 * np.cos(f), 249 + 5.6 * np.sin(f)) for f in np.linspace(0, 1.45, 12)], mat='stone')
    play.drum(TALL, 2.3, 254, TOP - .1)
    for a in (-159, -130, 173):
        window(TALL, 16.2, a, 230, 3.2, 1.1)


def hall_roof():
    """the stone dome on the hall of knowledge's roof (SR2 labyMiniature_towerRoof02), with bronze round-topped windows"""
    c, r = HALL, 10.1
    shaft(c, r, 162, 169.5)
    hoop(c, 10.6, 169.5, 1.0, 1.5)
    turned(c, [(r * np.cos(f), 171 + 7.3 * np.sin(f)) for f in np.linspace(0, 1.42, 11)], mat='stone')
    hoop(c, 1.7, 178, .9, .4, step=1)
    for a in range(-172, 180, 40):
        d = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
        t, m = np.cross(UP, d), c + d * (r + .1) + UP * 166.2
        trim.box(m, UP, t, d, (1.3, .55, .06), 'steel', (0, 0, 0, 0, 0, 1))
        for s in (-1, 1):
            trim.box(m + UP * s * 1.5 - d * .01, t, UP, d, (.42, .2, .06), 'steel', (0, 0, 0, 0, 0, 1))
            trim.arc(m + UP * s * 1.3, t * .75, UP * s * .75, d, 0, 180, .4, .5, 'copper', step=.7)
            trim.bar(m + t * s * .75 - UP * 1.3, m + t * s * .75 + UP * 1.3, d, .4, .5, 'copper', step=1.3)
        trim.bar(m - UP * 1.6, m + UP * 1.6, d, .22, .3, 'copper', step=1.1)


def pokes(p):
    """whether a piece of a tower or of the bridge behind the high wall would come out of the wall's front"""
    d = p - WALL
    return 82 < p[1] < 179 and WR - 4 < np.hypot(d[0], d[2]) < WR + .6 and -77 < np.degrees(np.arctan2(d[2], d[0])) < 9


def high_wall():
    """the curved wall behind the gate: three storeys, a ledge on each, its two ends and its top"""
    a0, a1 = -78, 10
    shaft(WALL, WR, 82, 178, a0=a0, a1=a1, inward=True)
    for y in (113, 144.4, 176.3):
        for r, h in ((WR + .3, 1.2), (WR + .3, 1.2)):
            trim.arc(WALL + UP * (y + (0 if h else 0) + .6), X * WR, Z * WR, UP, a0, a1, 1.2, h, 'stone', step=1.6)
            y += 2.4
    for r in np.arange(WR + 1, WR + 12, 1.9):
        trim.arc(WALL + UP * 179.8, X * r, Z * r, UP, a0, a1, 1.9, .3, 'stone', step=1.7)
    for a, s in ((a0, 1), (a1, -1)):
        d = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
        out = np.cross(UP, d) * s
        for j in range(65):
            for k in range(7):
                plate(WALL + d * (WR + 1.7 * (k + .5)) + UP * (82.75 + 1.5 * j), d, UP, out, 1.7, 1.5)


def bridge():
    """a wall with tall round-ended openings, on its top a deck"""
    y0, y1 = 102.0, 147.0                                                                    # where the openings turn round
    at = lambda s, u, y: BRIDGE + ALONG * s + ACROSS * u + UP * y
    gap = lambda s, y: np.hypot((s + SPAN / 2) % SPAN - SPAN / 2, max(0, y0 - y, y - y1))

    def lay(s, y, w, h, u, n, deep=0):
        far = [gap(s + a * w / 2, y + b * h / 2) for a in (-.98, 0, .98) for b in (-1, 0, 1)]
        if max(far) < HOLE + .1:
            return
        if min(far) < HOLE - .1 and deep < 2:
            for a in (-1, 1):
                for b in (-1, 1):
                    lay(s + a * w / 4, y + b * h / 4, w / 2, h / 2, u, n, deep + 1)
        elif gap(s, y) > HOLE:
            plate(at(s, u, y), ALONG, UP, n, w, h)
    ends = -SPAN + 2, 3 * SPAN
    w = SPAN / 18
    for i in range(int(ends[0] / w), int(ends[1] / w)):
        for j in range(52):
            lay((i + .5) * w, 84.75 + 1.5 * j, w, 1.5, 14.5, ACROSS)
            lay((i + .5) * w, 84.75 + 1.5 * j, w, 1.5, -2.0, -ACROSS)
    n = 26
    for k in range(-1, 4):
        c = k * SPAN
        for u in np.arange(-2, 14.4, 1.5):
            m = u + .75
            for sgn, y in ((1, y1), (-1, y0)):                                               # the round ends
                for j in range(n):
                    a = np.pi * (j + .5) / n
                    o = ALONG * np.cos(a) + UP * np.sin(a) * sgn
                    if ends[0] < c + HOLE * np.cos(a) < ends[1]:
                        plate(at(c, m, y) + o * HOLE * np.cos(np.pi / n / 2), ACROSS, np.cross(o, ACROSS), -o, 1.5, 2 * HOLE * np.sin(np.pi / n / 2))
            for s in (-1, 1):
                if ends[0] < c + s * HOLE < ends[1]:
                    for y in np.arange(y0, y1, 1.5):
                        plate(at(c + s * HOLE, m, y + .75), ACROSS, UP, -ALONG * s, 1.5, 1.5)
        for u, o in ((14.5, ACROSS), (-2.0, -ACROSS)):                                       # a frame round each opening
            for sgn, y in ((1, y1), (-1, y0)):
                pts = [at(c + (HOLE + .45) * np.cos(a), u, y + (HOLE + .45) * np.sin(a) * sgn) for a in np.linspace(0, np.pi, n + 1)]
                pts = [p for p in pts if ends[0] < (p - BRIDGE) @ ALONG < ends[1]]
                if len(pts) > 2:
                    trim.line(pts, [np.cross(o, g) for g in np.gradient(np.array(pts), axis=0)], [o] * len(pts), 1.0, .5, 'stone')
            for s in (-1, 1):
                if ends[0] < c + s * HOLE < ends[1]:
                    for y in np.arange(y0, y1, 1.5):
                        trim.box(at(c + s * (HOLE + .45), u, y + .75), UP, ALONG, o, (.75, .5, .25), 'stone', (0, 0, 1, 1, 0, 1))
    for i in range(int(ends[0] / w), int(ends[1] / w)):                                      # the deck
        for u in (-1.7, .1, 1.9, 3.7, 5.5, 7.3, 9.1, 10.9, 12.7, 14.2):
            edge = u in (-1.7, 14.2)
            trim.box(at((i + .5) * w, u, 162.6 if edge else 163.9), ALONG, ACROSS, UP, (w / 2, .9 if not edge else .92, 1.8 if edge else .3), 'stone', (0, 0, 1, 1, 0, 1))


def pipes():
    for t in load('trims'):
        if 'ring' not in t['kind']:
            trim.sr2(t)


def inside(names):
    """whether a cell lies within a building that stands already: something of it on all six sides"""
    ends = []
    for n in names:
        o = np.array(json.load(open(f'{kit.BLD}/{n}_mechs.json', encoding='utf-8'))['origin_mod_y100'])
        P = check_building.load(f'{kit.BLD}/{n}.nbt')[1] + o
        ends.append([])
        for k in range(3):
            i, j = [v for v in range(3) if v != k]
            lo, hi = {}, {}
            for p in P.tolist():
                q = p[i], p[j]
                lo[q], hi[q] = min(lo.get(q, 999), p[k]), max(hi.get(q, -999), p[k])
            ends[-1].append((k, i, j, lo, hi))
        log['cells of ' + n] = len(P)
    return lambda c: any(all(lo.get((c[i], c[j]), 999) <= c[k] <= hi.get((c[i], c[j]), -999) for k, i, j, lo, hi in e) for e in ends)


def build():
    random.seed(119)
    kit.KEEP.clear()
    towers()
    hall_roof()
    bridge()
    trim.WAITING[:] = [w for w in trim.WAITING if not pokes(w[0])]
    high_wall()
    pipes()
    within = inside(('terr_wall', 'terr_gate', 'terr_hall', 'terr_pillars'))
    held = trim.place(G, only=lambda c: not within(c) and 45 <= c[1] < TOP)
    G.update(held)
    log['cells of trims'] = len(held)


def lists():
    return {
        'sr2_cell': 'cellTerrarium_GatesOfGold（Mountains/tower1、skyboxWalls）和 cellT_ExteriorWall（Main Nav/backTower、sideBridge、Mountains/tower (1)）；知識大廳屋頂的 labyMiniature_towerRoof02',
        'build_note': 'scripts/sr2/terr_far_70.py。走不到的遠景，只有外皮，裡面是空的。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。最高的塔照 SR2 到 y 261，超過世界上限，塔頂壓扁到 y 255。',
        'joints': {},
        'mechs': []}


def main():
    build()
    print(dict(log))
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
