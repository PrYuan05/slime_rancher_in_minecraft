"""Terrarium 8, the hall of the big bell (SR2 zoneLabyrinthTerrarium_FoyerGazebo/cellTerrarium_DiscordantSwitchSecret) at 70%: behind the
gazebo's unstable wall a vaulted porch, then a round hall with a pool in it, half of it glass, the bell over the middle of the water; to the
west, behind glass, a round room with a stone slime; to the east a barrel vault with a garden, which one walks into from the porch.

Run from the root of the repo, after the gazebo: python -I scripts/sr2/terr_bell_70.py
The user's recordings do not go in here: shapes and colours are SR2's model's.
"""
import json
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import copper_trim as trim
import dream_kit as kit
import terr_foyer_70 as foyer
import terr_gate_70 as gate
import terr_gazebo_70 as gaz
import terr_hall_70 as hall
import terr_museum_70 as mus
import terr_wall_70 as wall
import terr_trees as trees
from dream_kit import G, HERE, LOG_ as log, MOSS, SMOOTH, disc
from terr_gate_70 import CLEAR
from terr_gazebo_70 import LIGHT, SLAB, r_to, angle, solid
from terr_hall_70 import SKY, TUFT, X, Z, parts
from terr_museum_70 import WATER, curve, face
from terr_wall_70 import POPPY, UP, round_level

NAME = 'terr_bell'
TRIMS, STONES = (json.load(open(f'{HERE}/{NAME}_{k}.json', encoding='utf-8')) for k in ('trims', 'stones'))
C = (514.6, -228.8)                                                                         # the middle of the pool
APSE = (491.9, -220.5)                                                                      # of the round room in the west
FEET, CEIL, HIGH = 155, 164, 168                                                            # the ceiling in front of the bell and behind it
POOL, GLASS_R = 9.7, 10.2
BELL = (514, 155, -229)                                                                     # LabyrinthBigBellBlock: 3 x 6 x 3 cells, this is the middle of the lowest
SLANT = {-1: [(504.35, -229.0), (506.7, -235.2)], 1: [(524.85, -229.0), (522.5, -235.2)]}   # the walls between the last pillars and the round glass
AIR = gaz.AIR
AIR.clear()
gaz.TOP.clear()
gaz.C, gaz.DECK = C, 999
mus.air = foyer.air = air = gaz.air


def fill(xs, ys, zs, state=SMOOTH):
    for x in xs:
        for y in ys:
            for z in zs:
                G[x, y, z] = state


def carve(xs, ys, zs, inside=lambda x, y, z: True):
    for x in xs:
        for y in ys:
            for z in zs:
                if inside(x + .5, y + .5, z + .5):
                    G.pop((x, y, z), None)
                    AIR.add((x, y, z))


def behind(x, z):
    """whether a cell's middle lies behind one of the slanted walls"""
    s = -1 if x < C[0] else 1
    (a, b), (c, d) = SLANT[s]
    return -235.2 < z < -229 and (x - a - (c - a) * (z - b) / (d - b)) * s > 0


def hall_():
    """the hall: a horseshoe of floor round the pool, the round glass behind it, the ceiling in two heights"""
    fill(range(502, 527), range(150, FEET), range(-229, -212))
    fill(range(502, 527), range(CEIL, 166), range(-230, -212))
    for p in disc(C, 14.2):
        r = r_to(p)
        if p[1] < -229:
            for y in range(150, 154):
                G[p[0], y, p[1]] = SMOOTH
            if r > 9.7:
                for y in range(CEIL, HIGH):
                    G[p[0], y, p[1]] = SMOOTH
            G[p[0], HIGH, p[1]] = SMOOTH
            if behind(p[0] + .5, p[1] + .5):
                for y in range(154, CEIL):
                    G[p[0], y, p[1]] = SMOOTH
            elif r < 9.9:
                AIR.update((p[0], y, p[1]) for y in range(153, HIGH if r < 9.7 else CEIL))
    AIR.update((x, y, z) for x in range(504, 525) for z in range(-229, -213) for y in range(FEET, CEIL))
    for x, z in disc(C, POOL):
        way = z >= -223 and x in (509, 510, 518, 519)
        if way or behind(x + .5, z + .5):
            continue
        G.pop((x, 154, z), None)
        AIR.update(((x, 153, z), (x, 154, z)))
    for x, z in disc(C, 10.3):                                                               # the water goes on a little under the round edge
        if not (z >= -223 and x in (509, 510, 518, 519)) and not all(behind(x + a, z + b) for a in (.05, .95) for b in (.05, .95)):
            G[x, 153, z] = WATER
    for x in range(511, 518):                                                                # the steps down into it
        fill((x,), (152, 153, 154), (-219,))
        G[x, 153, -220], G[x, 154, -220] = SMOOTH, SLAB
        G[x, 153, -221] = SMOOTH
        G[x, 153, -222] = SLAB.replace('=false', '=true')
        for y in (154,):
            for z in (-221, -222):
                G.pop((x, y, z), None)
    for a0, a1 in ((0, 62), (118, 180)):                                                     # the pool's round edge: smooth stone with two steel lines and a rim
        curve((C, POOL, POOL, a1, a0, False, 154, 154, False))
        trim.arc((C[0], 154.96, C[1]), X * 10.05, Z * 10.05, UP, a0, a1, .8, .3, 'stone', step=1.4)
        for y in (154.2, 154.75):
            trim.arc((C[0], y, C[1]), X * 9.62, Z * 9.62, UP, a0, a1, .14, .14, 'steel', step=1.3)
        n = round((a1 - a0) / 7.5)
        for k in range(n):                                                                   # SR2's railing: a wave between them
            a, b = np.radians(a0 + (a1 - a0) * (k + np.array([0, 1])) / n)
            p, q = (np.array([C[0] + 9.6 * np.cos(v), 154.47 + s * .2, C[1] + 9.6 * np.sin(v)]) for v, s in ((a, (-1) ** k), (b, -(-1) ** k)))
            m = -np.array([np.cos((a + b) / 2), 0, np.sin((a + b) / 2)])
            trim.bar(p, q, m, .1, .1, 'steel', step=1.6)
    for s, (p, q) in SLANT.items():
        p, q = np.array(p), np.array(q)
        P = [tuple(p + (q - p) * t) for t in np.linspace(0, 1, 7)]
        face(P, lambda m, s=s: np.array([-s * 6.2, 0, 2.35 * -1]), 154, CEIL - 1)
    n, rows = 18, 6                                                                          # the round glass
    for k in range(n):
        a = np.radians(218 + 104 * (k + .5) / n)
        d = np.array([np.cos(a), 0, np.sin(a)])
        for i in range(rows):
            h = (CEIL - 154) / rows
            trim.pane(np.array([C[0], 154 + h * (i + .5), C[1]]) + d * GLASS_R, np.cross(UP, d), UP, d, 2 * GLASS_R * np.tan(np.radians(104 / n / 2)), h)
    for k in range(0, n + 1, 3):
        a = np.radians(218 + 104 * k / n)
        d = np.array([np.cos(a), 0, np.sin(a)])
        trim.bar(np.array([C[0], 154, C[1]]) + d * GLASS_R, np.array([C[0], CEIL, C[1]]) + d * GLASS_R, d, .22, .3, 'steel', step=1.7)
    for y in (157.5, 161):
        trim.arc((C[0], y, C[1]), X * GLASS_R, Z * GLASS_R, UP, 218, 322, .3, .18, 'steel', step=1.4)
    trim.arc((514.5, CEIL - .06, -230.0), X * 11.2, Z * 11.2, UP, 20, 160, .9, .26, 'steel', step=1.5)      # the line round the lower ceiling
    curve((C, 9.7, 9.7, 322, 218, False, CEIL, HIGH - 1, False))                             # the stone ring over it
    for y, r in ((CEIL + .12, 9.6), (HIGH - .2, 9.55)):
        trim.arc((C[0], y, C[1]), X * r, Z * r, UP, 218, 322, .35, .35, 'steel', step=1.3)
    fill(range(503, 527), range(CEIL, HIGH), (-230,))
    trim.bar((505, CEIL + .02, -230.05), (524.2, CEIL + .02, -230.05), -Z, .5, .5, 'stone', step=1.8)   # the rounded edge between the two ceilings
    for side, r in ((0, 3.4), (-3.65, 1.5), (3.65, 1.5)):                                    # bronze petals on it: SR2's bellFlowerTrim round flat discs
        m = np.array([514.6 + side, 0, 0])
        for q in ((r * .75, r * .25) if r > 2 else (r * .5,)):
            w = r * .5 if r > 2 else r
            trim.arc(m + UP * (CEIL - .05) + Z * -229.6, X * q, Z * q, -UP, 0, 180, w, .1, 'copper', step=1.0)
            trim.arc(m + UP * (CEIL + .4) + Z * -230.08, X * q, UP * q, -Z, 0, 180, w, .1, 'copper', step=1.0)
        trim.arc(m + UP * (CEIL - .1) + Z * -229.6, X * r, Z * r, -UP, 0, 180, .3, .3, 'copper', step=1.0)
        trim.arc(m + UP * (CEIL + .4) + Z * -230.12, X * r, UP * r, -Z, 0, 180, .3, .3, 'copper', step=1.0)
    for i, y in enumerate((162.2, 162.9, 163.55)):                                           # the chain the bell hangs from
        u, v = (X, Z) if i % 2 else (Z, X)
        trim.arc((BELL[0] + .5, y, BELL[2] + .5), u * .26, UP * .38, v, 0, 360, .14, .14, 'copper', step=.35)


def front():
    """the wall between the hall and the porch: an arch seven wide, glass to the east of it"""
    fill(range(502, 527), range(FEET, HIGH + 1), (-213,))
    carve(range(511, 518), range(FEET, CEIL), (-213,), lambda x, y, z: y < 159 or np.hypot(x - 514.5, y - 159) < 3.75)
    CLEAR.update((x, y, -213) for x in range(511, 518) for y in range(FEET, 158))
    trim.arc((514.5, 159, -212.5), X * 3.75, UP * 3.75, Z, 0, 180, .5, 1.02, 'stone', step=1.2)
    for z, d in ((-213, -Z), (-212, Z)):
        trim.arc((514.5, 159, z), X * 3.95, UP * 3.95, d, 0, 180, .8, .3, 'stone', step=1.3)
        for x in (510.6, 518.4):
            trim.bar((x, FEET, z), (x, 159, z), d, .8, .3, 'stone', step=1.8)
    fill(range(520, 525), range(156, 163), (-213,), SKY)
    for x in (503, 525):                                                                     # the pillars, and glass between them
        for z in (-229, -221, -213):
            for y in range(FEET, CEIL):
                G.pop((x, y, z), None)
            gate.pillar((x, z), FEET, CEIL - 1)
        for z in range(-228, -213):
            for y in range(FEET, CEIL):
                G.setdefault((x, y, z), SKY)


def porch():
    """the vault behind the unstable wall: a quarter round on the west, open to the garden on the east"""
    m = (518.0, 158.6)
    fill(range(504, 527), range(150, HIGH + 1), range(-212, -206))
    carve(range(505, 526), range(FEET, HIGH), range(-212, -206), lambda x, y, z: x > 508 and (x > 518 or y < 158.6 or np.hypot(x - m[0], y - m[1]) < 10.4))
    fill(range(524, 527), range(150, HIGH + 1), (-206,))
    for z in (-211.05, -209.15, -207.25):
        trim.arc((*m, z), X * 10.25, UP * 10.25, Z, 90, 180, .9, 1.9, 'stone', step=1.5)
    CLEAR.update((x, y, z) for x in range(510, 518) for y in range(FEET, 159) for z in range(-212, -206))
    for xs in ((508, 509), (518, 519, 520)):                                                 # SR2's flat blocks on both sides of the way
        fill(xs, (FEET,), range(-212, -206), SLAB)
    fill((525,), range(CEIL, HIGH), range(-212, -206))


def west():
    """the round room behind the glass: a stone slime on a round stand, two beds along the wall, a niche with an arch in the south"""
    c = APSE
    for x in range(480, 503):
        for z in range(-231, -210):
            r = r_to((x, z), c)
            if x < c[0] and r > 11 or x >= c[0] and not -230 <= z < -212:
                continue
            for y in range(150, 166):
                G[x, y, z] = SMOOTH
            if FEET and (r < 8.35 if x < c[0] else -229 <= z < -213):
                for y in range(FEET, CEIL):
                    del G[x, y, z]
                    AIR.add((x, y, z))
    curve((c, 8.2, 8.2, 270, 90, False, FEET, CEIL - 1, False))
    for a0, a1 in ((112, 165), (195, 248)):                                                  # the beds
        for p in disc(c, 9):
            r, a = r_to(p, c), angle(p, c) % 360
            if 5.6 < r and a0 < a < a1 and (p[0], FEET, p[1]) in AIR and (p[0], FEET, p[1]) not in G:
                G[p[0], FEET, p[1]] = SMOOTH
                G[p[0], FEET + 1, p[1]] = MOSS
        curve((c, 5.7, 5.7, a0, a1, False, FEET, FEET + 1, False))
        for y in (156.0, 157.0):
            trim.arc((c[0], y, c[1]), X * 5.62, Z * 5.62, UP, a0, a1, .3, .3 if y > 156.5 else .16, 'stone' if y > 156.5 else 'copper', step=1.2)
        for a in (a0, a1):
            d = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
            trim.box(np.array([c[0], 156, c[1]]) + d * 6.6, d, UP, np.cross(UP, d), (.95, 1.05, .2), 'stone')
    for x, z in ((486.2, -226.3), (486.2, -214.7)):
        d = trim.unit(np.array([c[0] - x, 0, c[1] - z]))
        lit(np.array([c[0], 160.4, c[1]]) - d * 8.12, d)
    m = (493.0, -220.6)
    round_level(m, 2.7, FEET, SMOOTH)
    curve((m, 2.95, 2.95, 0, 360, True, FEET, FEET, False))
    trim.arc((m[0], 156.0, m[1]), X * 2.6, Z * 2.6, UP, 0, 360, .7, .4, 'stone', step=1.1)
    G[492, 156, -221] = 'mcslime:ruin_slime_statue_laughing[pose=floor,rotation=12]{id:mcslime:ruin_slime_statue,Scale:4.6,Tilt:0}'
    for k, high in ((1.1, .3), (.8, .2)):                                                    # the round lamp over it
        trim.arc((492.8, CEIL - .15 * (1.1 / k) ** 2, -220.8), X * k, Z * k, UP, 0, 360, .3, high, 'steel', step=.7)
    trim.box((492.8, CEIL - .3, -220.8), X, Z, UP, (.6, .6, .2), 'lamp')
    fill(range(493, 504), range(150, 165), range(-212, -206))                                # the niche behind the arch
    carve(range(495, 502), range(FEET, 163), range(-212, -207))
    carve(range(495, 501), range(FEET, CEIL), (-213,), lambda x, y, z: y < 159.4 or np.hypot(x - 498, y - 159.4) < 3.2)
    trim.arc((498, 159.4, -212.5), X * 3.25, UP * 3.25, Z, 0, 180, .5, 1.02, 'stone', step=1.1)
    trim.arc((498, 159.4, -213), X * 3.5, UP * 3.5, -Z, 0, 180, .9, .3, 'stone', step=1.3)
    for x in (494.5, 501.5):
        trim.bar((x, FEET, -213), (x, 159.4, -213), -Z, .9, .3, 'stone', step=1.8)
    for x, z in ((491, -229), (491, -213), (483, -221)):
        for y in range(FEET, CEIL):
            G.pop((x, y, z), None)
        gate.pillar((x, z), FEET, CEIL - 1)


def garden():
    """the barrel vault in the east with a wild garden on the ground"""
    c, spring = 530.0, 164.0
    fill(range(526, 536), range(150, 171), range(-230, -206))
    carve(range(526, 533), range(FEET, 169), range(-229, -207), lambda x, y, z: y < spring or np.hypot(x - c, y - spring) < 4.0)
    for z in np.arange(-228.05, -207, 1.9):
        trim.arc((c, spring, z), X * 3.72, UP * 3.72, Z, 0, 180, .5, 1.9, 'stone', step=1.2)
    for z in (-228.7, -223.2, -217.7, -212.2, -207.4):
        trim.arc((c, spring, z), X * 3.4, UP * 3.4, Z, 0, 180, .3, .4, 'steel', step=1.2)
    for x in (526, 533):                                                                     # half a cell of wall shows under the vault's ends
        fill((x,), (163,), range(-229, -207))
    carve(range(527, 533), range(156, CEIL), (-230,), lambda x, y, z: y < 159.3 or np.hypot(x - c, y - 159.3) < 3.2)
    fill(range(526, 534), range(156, CEIL), (-231,), SKY)
    fill(range(527, 533), range(158, 168), (-207,), SKY)
    trim.arc((c, 159.3, -229.5), X * 3.25, UP * 3.25, Z, 0, 180, .5, 1.02, 'stone', step=1.1)
    trim.arc((c, 159.3, -229), X * 3.5, UP * 3.5, Z, 0, 180, .9, .3, 'stone', step=1.3)
    for x in (526.5, 533.4):
        trim.bar((x, FEET, -229), (x, 159.3, -229), Z, .9, .3, 'stone', step=1.8)
    for x in range(526, 533):
        for z in range(-229, -207):
            h = 155 + max(2.6 * np.exp(-((x - 532.5) / 3.6) ** 2 - ((z + 213.5) / 5.5) ** 2), 1.7 * np.exp(-((x - 531.5) / 3.4) ** 2 - ((z + 224.5) / 5) ** 2))
            top = int(np.floor(h + .5))
            for y in range(153, top):
                G[x, y, z] = MOSS
            gaz.TOP[x, z] = [top, 'grass']
    for z in (-226.5, -218.6, -211.2):                                                       # the lit windows
        lit(np.array([533.0, 160.4, z]), -X)


def lit(c, d):
    t = np.cross(UP, d)
    for q in (-1, 1):
        trim.arc(c + UP * q * .9, t * .65, UP * q * .65, d, 0, 180, .35, .4, 'steel', step=.7)
        trim.bar(c + t * q * .65 - UP * .9, c + t * q * .65 + UP * .9, d, .35, .4, 'steel', step=1.6)
    trim.box(c + d * .03, t, UP, d, (.6, .95, .04), 'lamp', (0, 0, 0, 0, 0, 1))
    log['lit windows'] += 1


# SR2's ruinBlock04, ruinBlockPile03, moved to the east wall so that one can walk past: middle, size (length, height, depth), degrees round, slope of the length, lean of the depth
RUINS = (((530.9, 157.2, -215.9), (2.5, 1.9, 2.7), 28, 6, 8), ((530.9, 161.0, -209.4), (2.9, 2.4, 2.8), 40, 24, 12), ((531.2, 158.4, -209.2), (2.6, 2.4, 2.6), 15, 8, 5),
         ((531.3, 156.8, -211.6), (2.5, 1.9, 2.0), 62, 11, 14), ((529.5, 158.6, -208.9), (2.2, 1.7, 1.8), 35, 18, 6), ((531.2, 156.9, -213.6), (1.7, 1.2, 1.5), 12, 9, 3))


def ruins():
    for m, size, yaw, slope, lean in RUINS:
        y, s, l = np.radians((yaw, slope, lean))
        u = np.array([np.cos(y) * np.cos(s), np.sin(s), np.sin(y) * np.cos(s)])
        w = trim.unit(np.cross(u, UP + .001 * X))
        v = np.cross(w, u)
        v, w = v * np.cos(l) + w * np.sin(l), w * np.cos(l) - v * np.sin(l)
        solid(np.array(m), (u, v, w), np.array(size) / 2)
        log['fallen stones'] += 1


def under(t, m):
    """SR2's trims of the front ceiling: up or down until they hang right below ours"""
    M = np.array(t['m'])
    if not 162.6 < t['at'][1] < 163.5 or abs(M[1, 1]) < .9 * np.linalg.norm(M[:, 1]) or t['kind'].startswith('archCurved'):
        return None
    kind = trim.KINDS.get(t['kind']) or trim.BOXES.get(t['kind'])
    return UP * (CEIL - .02 - t['at'][1] - np.linalg.norm(M[:, 1]) * kind[-1]) if kind else None


def lamps():
    for x, z, foot in ((510, -233, 160), (518, -233, 159), (507, -225, 158), (510, -223, 160), (521, -225, 158)):
        gate.lamp(x, z, 162, foot)
    for x, z in ((521.4, -222.7), (523.4, -226.7), (523.1, -232.1), (506.1, -232.1), (505.8, -226.7), (507.8, -222.7)):   # half globes along the edge of the pool
        d = trim.unit(np.array([C[0] - x, 0, C[1] - z]))
        m = np.array([x, 154.45, z]) if z < -229 else np.array([C[0], 154.45, C[1]]) - d * 9.5
        t = np.cross(UP, d)
        trim.arc(m + d * .1, t * .42, UP * .42, d, 0, 360, .14, .24, 'steel', step=.5)
        trim.box(m + d * .16, t, UP, d, (.33, .33, .16), 'lamp')
        log['lamps at the pool'] += 1


def planter(p):
    """labyHangingPlanter01: a stone bowl with a blue flower on a steel chain"""
    x, z, y = p[0], p[2], p[1]
    up = CEIL if z > -230 else HIGH
    for r, h, tall in ((.62, .28, .3), (.42, 0, .3)):
        trim.arc((x, y + h, z), X * r * .5, Z * r * .5, UP, 0, 360, r, tall, 'stone', step=.6)
    trim.arc((x, y + .45, z), X * .66, Z * .66, UP, 0, 360, .16, .14, 'steel', step=.6)
    trim.arc((x, y + .46, z), X * .27, Z * .27, UP, 0, 360, .54, .12, 'stem', step=.5)
    for a in (30, 150, 270):
        d = np.array([np.cos(np.radians(a)), 0, np.sin(np.radians(a))])
        trim.bar(np.array([x, y + .5, z]) + d * .62, np.array([x, y + 1.7, z]) + d * .05, np.cross(d, UP), .08, .08, 'steel', step=1.5)
        a = np.radians(a + 50)
        d = np.array([np.cos(a), 0, np.sin(a)])
        q = np.array([x, y + .5, z])
        gaz.stem([q + d * .5, q + d * .85 - UP * .1, q + d * .95 - UP * .6, q + d * .9 - UP * 1.1], np.cross(UP, d), .13)
    trim.bar((x, y + 1.6, z), (x, up, z), X, .1, .1, 'steel', step=1.8)
    m = np.array([x, y + .75, z])
    for k in range(5):
        a = 2 * np.pi * k / 5
        d = np.array([np.cos(a), 0, np.sin(a)])
        t = np.cross(UP, d)
        u = trim.unit(d + UP * .5)
        trim.box(m + u * .26, u, t, np.cross(u, t), (.24, .15, .04), 'petal')
    trim.box(m + UP * .06, X, Z, UP, (.1, .1, .1), 'lamp')
    log['hanging planters'] += 1


def shoots():
    """labyTerrariumTree_branch: green stems that climb round the arch or lie over the edge, rolled in at the tip"""
    seen = set()
    for p in parts(r'labyTerrariumTree_branch0\d.*'):
        lo, hi = np.array(p['lo']), np.array(p['hi'])
        m, s = (lo + hi) / 2, hi - lo
        if tuple(np.round(m)) in seen:
            continue
        seen.add(tuple(np.round(m)))
        d = X if s[0] >= s[2] else Z
        d = d * (1 if (C[0 if s[0] >= s[2] else 1] - m[0 if s[0] >= s[2] else 2]) > 0 else -1)
        n = np.cross(d, UP)
        long, tall = max(s[0], s[2]), s[1]
        r = min(.5, tall * .2)
        top = lo + UP * 0
        foot = np.array([m[0], lo[1], m[2]]) - d * long * .42
        foot[1] = max(foot[1], 154.2)
        f = np.linspace(0, 1, max(5, round((long + tall) / 1.2)))
        pts = [foot + d * long * .8 * v ** 1.4 + UP * (hi[1] - r - foot[1]) * np.sin(v * np.pi / 2) + n * .35 * np.sin(v * 5) for v in f]
        fat = .22 if tall < 4 else .36
        gaz.stem(pts, n, fat)
        c = pts[-1] - UP * r
        trim.arc(c, UP * r, d * r, n, 0, 285, fat * .85, fat * .85, 'stem', step=.4)
        log['shoots'] += 1


def plants():
    clear = lambda p: 483 < p['mid'][0] < 534 and -240 < p['mid'][2] < -205 and p['mid'][1] > 152 and 'iniature' not in p['path']
    for p in parts(r'FieldsTree0\d(_0)?', lambda p: clear(p) and p['size'][1] > 3):
        x, z = int(np.floor(p['mid'][0])), int(np.floor(p['mid'][2]))
        trees.cypress((min(x, 531), gaz.TOP.get((x, z), (157,))[0], z), min(6, round(p['size'][1])), 1.4 if x > 525 else 2.0, p['size'])
    for p in parts(r'fieldsBush0\d(_0)?(_LOD0)?', lambda p: clear(p) and any(G.get((int(np.floor(p['mid'][0])), y, int(np.floor(p['mid'][2])))) == MOSS for y in range(154, 158))):
        kit.bush((int(np.floor(p['mid'][0])), int(round(p['lo'][1] + .4)), int(np.floor(p['mid'][2]))), min(3.2, max(p['size'][0], p['size'][2])))
    for p in parts(r'laby[Ll]ilypad01.*', lambda p: clear(p) and p['size'][0] > 2.4):        # the nearest free place to SR2's
        x, z = p['mid'][0] - 1.5, p['mid'][2] - 1.5
        for a, b in sorted(((a, b) for a in range(-3, 4) for b in range(-3, 4)), key=lambda q: np.hypot(*q)):
            cells = [(round(x) + a + i, 154, round(z) + b + j) for j in range(3) for i in range(3)]
            if all(q not in G and G.get((q[0], 153, q[2])) == WATER for q in cells):
                G.update({q: f'mcslime:giant_lily_pad[part={i}]' for i, q in enumerate(cells)})
                log['big lily pads'] += 1
                break
    for p in parts(r'decoOvergrownLilyPad0\d.*', clear):
        q = int(np.floor(p['mid'][0])), 154, int(np.floor(p['mid'][2]))
        if q not in G and G.get((q[0], 153, q[2])) == WATER:
            G[q] = 'mcslime:giant_lilypad'
    for x, y, z in sorted(p for p, v in G.items() if v == MOSS):
        p = (x, y + 1, z)
        if p in G or p in kit.KEEP or p not in AIR:
            continue
        v = random.random()
        if v < .55:
            G[p] = POPPY if v < .05 else 'mcslime:ss_pink_tuft' if v < .1 else TUFT
    for p in parts(r'decoFieldsVines(Thin)?\d\d[BC]?(_\w*)?', clear):
        if p['size'][1] > 1.2:
            wide = max(p['size'][0], p['size'][2])
            kit.drape('blue_ivy' if 'Purple' in p['material'] else 'ivy', int(np.floor(p['mid'][0])), min(int(round(p['hi'][1])), CEIL - 1), int(np.floor(p['mid'][2])), round(p['size'][1]) + 1, 1.4 if 'Thin' in p['mesh'] else max(2.0, wide * .9))


def build():
    random.seed(18)
    kit.measured(NAME)
    gate.CLEAR.clear()
    built = hall.built('terr_gazebo')
    hall_()
    west()
    porch()
    garden()
    front()
    CLEAR.update((x, y, z) for x in range(511, 518) for z in range(-219, -212) for y in range(FEET, 158))
    CLEAR.update((x, y, -210) for x in range(518, 527) for y in range(157, 159))
    kit.KEEP.update(CLEAR)
    kit.KEEP.update((BELL[0] + a, BELL[1] + h, BELL[2] + b) for a in (-1, 0, 1) for b in (-1, 0, 1) for h in range(7))
    ruins()
    wall.tidy_seams()
    trims = [t for t in TRIMS if 481 < t['at'][0] < 535 and -243 < t['at'][2] < -205 and (152.8 if t['kind'] != 'box01_b' else 151) < t['at'][1] < 172 and not re.search('iniature|Vista', t['path'])
             and not (t['kind'] == 'box01_b' and t['at'][1] > 169) and not (t['kind'] == 'arch01_a')]
    foyer.lay_trims(trims, [(153.5, 154.0, 154), (154.6, 155.4, FEET), (155.4, 155.7, FEET)], under)
    lamps()
    gaz.curls()
    shoots()
    seen = set()
    for p in parts(r'labyHangingPlanter01.*', lambda p: p['size'][1] > .9):
        k = tuple(np.round(p['mid']))
        if k not in seen:
            seen.add(k)
            planter((p['mid'][0], p['mid'][1] - .4, p['mid'][2]))
    for p in parts(r'(rockFields0\d|rockFieldsGrp0\d).*', lambda p: 500 < p['mid'][0] < 533 and -238 < p['mid'][2] < -205 and p['size'][0] > 1.5):
        gaz.rock(p)
    for p in [p for p in G if p in built]:
        del G[p]
    held = {p: v for p, v in trim.place(G).items() if p not in built and G.get(p) != WATER}
    G.update(held)
    log['cells of trims and panes'] = len(held)
    for x, y, z in sorted(AIR):
        if x % 5 == 2 and z % 5 == 0 and y in (157, 161) and (x, y, z) not in G and (x, y, z) not in kit.KEEP:
            G[x, y, z] = LIGHT
    for _ in range(3):
        while kit.bumps():
            for p in kit.bumps():
                del G[p]
        while holes := walk()[1]:
            for x, y, z in holes:
                G[x, int(y), z] = SMOOTH
                log['slits filled'] += 1
    for p in [p for p, v in G.items() if v == WATER]:                                       # the water stays in its pool
        if any(q not in G or 'light[' in G[q] or 'copper_trim' in G[q] for q in ((p[0] + a, p[1], p[2] + b) for a, b in kit.FLAT)):
            log['open water'] += 1
            G[p] = SMOOTH
    plants()
    while holes := walk()[1]:
        for x, y, z in holes:
            G[x, int(y), z] = SMOOTH
            log['slits filled'] += 1
    for p in [p for p in G if p in built]:
        del G[p]


def walk():
    """kit.reach: one swims in the pool and walks over thin lines in the floor"""
    keep = dict(G)
    for p, v in keep.items():
        if v == WATER:
            G[p] = SMOOTH
        elif 'copper_trim[' in v and not trim.mask(json.loads(trim.book()[int(re.search(r'part=(\d+)', v)[1])])):
            del G[p]
    G.update({(x, 154, z): SMOOTH for x in range(510, 518) for z in (-206, -205)})
    out = kit.reach((514, 155, -207), lambda x, z: z < -206 and x < 533)
    G.clear()
    G.update(keep)
    return out


def lists():
    return {
        'sr2_cell': 'zoneLabyrinthTerrarium_FoyerGazebo/cellTerrarium_DiscordantSwitchSecret（窗外的小城市遠景沒做）',
        'build_note': 'scripts/sr2/terr_bell_70.py。使用者的錄影沒有拍到裡面，形狀和顏色照 SR2 模型檔。',
        'note': '結構座標 = mod − origin；錨點 y100、比例 0.7。機關不放進 nbt，由 LabyrinthLayout 加進 mechs。',
        'joints': {'南': '接第 7 棟涼亭的不穩定牆：x 510..517、z -206/-205、腳高 155。這間是死路，從原路回去。'},
        'mechs': [
            {'kind': 'big_bell（溫室的大鐘，葉子符號）', 'sr2_node': 'discordantBell', 'at': BELL, 'block': 'mcslime:labyrinth_big_bell[color=emerald,active=false,facing=south]',
             'cells': '3×6×3：x 513..515、y 155..160、z -230..-228；用 LabyrinthBigBellBlock.cells(...) 寫滿。'},
            {'kind': 'plort_statue（暗影 Plort 收集器）', 'sr2_node': 'objLabyShadowPlortCollector_bronze', 'at': (514, 154, -237), 'note': '站在水池後面的大睡蓮葉上，面向鐘（南）。'},
            {'kind': 'node_slime ×4（史萊姆出生點）', 'sr2_node': 'nodeSlime', 'at': (514, 155, -216), 'note': '收集器放滿 Plort 後出現的史萊姆；要不要做，上地圖時再決定。'}]}


def check():
    print('in the way:', [(p, G[p][:40]) for p in sorted(CLEAR) if p in G and not any(w in G[p] for w in (*kit.THROUGH, 'brass_ring', 'light[', 'copper_trim'))][:12])
    loose = [(n, p, G[p][8:44]) for n, p in kit.pieces() if not re.search('light|ivy|lily|water', G[p])]
    print('loose pieces', len(loose), loose[:20])
    print('single blocks that stick out', len(kit.bumps()), kit.bumps()[:12])
    try:
        kit.stands()
    except AssertionError as e:
        print('stands:', str(e)[:300])
    seen, lost = walk()
    print('not back:', sorted(lost)[:12])
    print('from the unstable wall one can walk to', len(seen), 'and not back from', len(lost), 'the pool:', any(np.hypot(p[0] - 514, p[2] + 229) < 4 for p in seen), 'the garden:', sorted({p[2] for p in seen if p[0] in (527, 528)})[:1],
          'the west room (behind glass):', any(p[0] < 503 for p in seen))


def main():
    build()
    trees.swap(NAME, lists()['mechs'])
    print(dict(log))
    check()
    kit.write(NAME, lists())
    trim.write()


if __name__ == '__main__':
    main()
