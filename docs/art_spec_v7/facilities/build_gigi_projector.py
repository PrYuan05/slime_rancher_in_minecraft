"""Gigi's projector, the low lamp on three claws that stands in many rooms of the Grey Labyrinth, and the picture of her that it throws up.

Step 0:
  what      a floor projector: a round tub on three claws with a lens on top. When somebody comes near, the lens lights up and Gigi stands over it, made
            of light
  made of   white enamel over blue, worn down to dark blue on one side; blue claws on dark rubber arms; a lens of glass, grey when it is off, yellow-green
            when it is on. The figure is light: flat colours without a sun of their own, all seen through green, a white line round her, dark lines across
  real      a theatre's floor lamp; a slide thrown on mist
  vanilla   white_concrete and quartz_block_top (few, soft tones), beacon (the glow in its middle); the paintings of whole people, 16 px a block
  SR2       the mesh model_projectorDevice in the scene zoneLabyrinthCoreBase (in the node nodeProjector, which makes it 1.4 times as big: 1.37 m wide,
            0.57 m high; at the labyrinth's 70% 15.3 x 6.4 x 14.8 px), and the game itself: a recording that shows her by the projector in the Dreamland
            maze (the lens, the dark ring round it, her colours, the lines, the glow behind her, the short dashes that rise)

SR2 shows her as a flat picture, 0.93 m x 2.48 m, that always turns to the player: 28 px high at 70%, as here. It is drawn anew, on 16 px a block, so her head
is larger than SR2's, as on every figure in Minecraft; nothing is copied. GigiRenderer lays the picture down row by row, which makes the lines and the
build-up; the last two cells of the picture hold the light behind her and the white of the dashes.

Shapes and painting of the lamp come from round_kit.py: 16 texels a block, nothing scaled, round things of plates that meet edge to edge.
Run from the repository's root: python -X utf8 docs/art_spec_v7/facilities/build_gigi_projector.py [names] [--check] [--to assets]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_small_gadgets as S  # noqa: E402
import round_kit as R  # noqa: E402
from round_kit import STEP, Group, lathe, turned  # noqa: E402
from sky_kit import El, box, hexes, rot  # noqa: E402

GLASS, GLOW = hexes('#4b4857', '#5d5a69', '#706c7b', '#837f8d', '#97939f'), hexes('#8fcf42', '#aee65a', '#c9f27a', '#dffaa0', '#f0fdc4', '#fbfee2')
R.RAMPS |= {'deep': (R.RAMPS['blue'][0], -1.3), 'rubber': (hexes('#12131f', '#1a1b2b', '#232438', '#2e3047', '#3b3e58'), -1.6),
            'worn': (hexes('#152c52', '#1b3861', '#224572', '#2b5586'), -2.2), 'ring': (hexes('#24232e', '#2e2d39', '#393845', '#464452', '#545160'), -2.6),
            'glass rim': (GLASS, -3.0), 'glass light': (GLASS, -2.0), 'glow rim': (GLOW, -2.6), 'glow light': (GLOW, -0.4)}
R.LIT = R.LIT + ('lens',)

# ------------------------------------------------------------------------------------------------ the lamp

BACK = 0.7                                                     # px that all of it stands before the block's middle, so that the claw behind stays in the block
LINE = [(4.7, 2.1), (5.9, 3.0), (6.1, 4.5), (5.8, 5.6), (4.7, 6.2), (3.9, 5.2)]     # radius and height, as SR2's
LENS = [(4.2, 5.3), (3.2, 5.42), (2.1, 5.62), (0, 5.88)]       # a dark ring, the glass, its middle


def claw(w=2.0, long=3.7, deep=1.3, tip=1.25):
    """One claw lying flat: a shield, its tip at y = 0, its upper side looking south. The two cut corners lie 0.2 px higher than the boards; what closes that
    step is lit like the upper side, or it would show as a dark hair."""
    out = [box(-w, w, tip, long, -deep, 0, 'deep', 'south north east west up', tag='claw'), box(tip - w, w - tip, 0, tip, -deep, 0, 'deep', 'south north down', tag='claw')]
    for x in (-1, 1):
        at = np.array([x * (w - tip / 2), tip / 2, 0]) + np.array([-x, 1, 0]) / math.sqrt(8)
        for z, thick, faces, top in ((-deep / 2, deep + 2 * STEP, 'south north down', None), (0, 2 * STEP, 'east west up', np.array([0, 0, 1.0]))):
            out.append(El(at + np.array([0, 0, z]), (tip * math.sqrt(2), 1, thick), rot(z=45 * x), 'deep', faces, tag='claw'))
            out[-1].true, out[-1].top = True, top
    return out


def stripe(yaw):
    """One of the two grey bands over the shell's edge, a hair before the corner of the two sides it lies on; its upper half is a little narrower."""
    out = []
    for (r0, y0), (r1, y1), a, b, wide, ends in ((LINE[2], LINE[3], 0, 0.13, 1.16, 'down'), (LINE[3], LINE[4], 0.13, 0, 0.84, 'up')):
        m, long = rot(x=math.degrees(math.atan2(r1 - r0, y1 - y0))), math.hypot(r1 - r0, y1 - y0)
        out.append(El(np.array([0, (y0 + y1) / 2, (r0 + r1) / 2]) + m @ np.array([0, (b - a) / 2, 0.02]), (wide, long + a + b, 0.5), m, 'grey', f'south east west {ends}', tag='stripe'))
        out[-1].true = True
    return turned(out, rot(y=yaw))


def lamp():
    """The tub and its shell, the ring that holds the glass, and the three claws, one of them behind."""
    out = lathe([(0, 2.6), LINE[0]], 16, 'rubber', tag='floor') + lathe(LINE[:3], 16, 'deep', tag='tub') + lathe(LINE[2:], 16, 'white', tag='shell')
    out += lathe(LENS[:2], 16, 'ring', tag='ring') + stripe(33) + stripe(-33)

    def look(Q, M, tags, mat):
        """What the shell wears. Colours change in the middle of a side, never where two sides meet: there each reaches a little over the other."""
        a = np.degrees(np.arctan2(Q[:, 0], Q[:, 2]))                                                          # 0 in front, 90 on the viewer's right
        inner = (tags == 'shell') & ((Q * M).sum(1) < Q[:, 1] * M[:, 1])                                      # the rim's inside: it looks towards the middle
        outer, top = (tags == 'shell') & ~inner & (Q[:, 1] < 5.6), (tags == 'shell') & ~inner & (Q[:, 1] >= 5.6)
        b, gone = np.abs(a), (a > 33.75) & (a < 180)                                                          # worn off, from a grey band round the right to the back
        mat[outer & ((b < 22.5) | (b > 90) & (b < 135))] = 'deep'                                             # the tub's edge rises between the claws
        mat[(inner | top) & gone | outer & (a > 90) & (a < 112.5)] = 'worn'
        return mat
    g = [Group(out, look)]
    slope = 25.0
    for turn in (180, 60, -60):
        foot = turned(claw(), rot(x=slope - 90), (0, 1.42, 8.6))
        arm = [El((0, 3.4, 6.0), (1.2, 1.6, 0.6), rot(x=-8), 'rubber', 'south up down east west', tag='arm'), El((0, 2.75, 6.6), (0.8, 0.9, 1.9), rot(x=42), 'rubber', 'south up east west', tag='arm')]
        g.append(Group(foot + arm).put(yaw=turn))
    return [q.put(z=BACK) for q in g]


def lens(kind):
    """The glass: glass while the lamp is off, glow when it shines."""
    els = lathe(LENS[1:], 16, 'lens' if kind == 'glow' else kind, tag='lens')
    return [Group(els, lambda Q, M, tags, mat: np.where(np.hypot(Q[:, 0], Q[:, 2]) > 2.05, f'{kind} rim', f'{kind} light').astype(object)).put(z=BACK)]


# ------------------------------------------------------------------------------------------------ the figure

#: one letter a colour, as SR2 shows them through its green light
COL = {
    'h': (62, 74, 48), 'H': (38, 46, 34), 'l': (98, 116, 72),                     # hair
    'P': (104, 24, 160), 'p': (146, 58, 206), 'Q': (66, 16, 112), 'b': (50, 112, 92),  # the tuft and its band
    'S': (150, 242, 82), 's': (110, 204, 62), 'L': (184, 252, 124),               # skin
    'g': (56, 104, 44), 'W': (232, 255, 214), 'e': (18, 48, 30), 'm': (84, 160, 48),  # glasses, eyes, mouth
    'R': (138, 118, 48), 'r': (98, 80, 30), 'O': (166, 146, 66), 'Y': (208, 204, 90),  # shawl
    'T': (126, 252, 120), 't': (86, 212, 94), 'U': (162, 255, 156),               # shirt
    'M': (146, 250, 170), 'N': (198, 255, 210), 'n': (92, 206, 124), 'j': (36, 112, 64), 'o': (238, 255, 120),  # the big glove
    'D': (34, 128, 66), 'd': (22, 98, 54), 'E': (48, 160, 74), 'F': (66, 208, 66), 'f': (46, 172, 60), 'c': (92, 176, 62),  # trousers
    'B': (18, 78, 48), 'a': (78, 186, 96), 'A': (46, 130, 74),                    # belt, bag
    'X': (138, 250, 86), 'x': (96, 210, 64), 'z': (60, 142, 46),                  # socks, boots
    'V': (54, 138, 50), 'v': (128, 196, 76), 'w': (176, 246, 134),                # the other glove, fingers, bandage
}
HEAD = ('..P..pP...',
        'P.PPpPPP..',
        '.PPpPPpPP.',
        '..QPPPbb..',
        '.hllhhhhh.',
        '.hlhhShhhh',
        '.hhSSSSShh',
        '.hSggSggSh',
        '.SgWegWegh',
        '.hSggSggSh',
        '.hsSSmmSsh',
        '.hHsSSsHhh')
WINK = {8: '.SgmmgmmgH'}
BODY = ('..OORRRRr.',
        '.YORRRrRrs',
        'ORYRRRRrSS',
        'RYRRRrTTTs',
        '.RRrrTTTTt',
        '..rrtTTTTt',
        '...rtTTTt.')
BIG = ('.NMMn....',
       'NMoMnj...',
       'MMMMjNMn.',
       '.nMnjMMMj',
       '...jnMnMj',
       '....jjjj.')
DOWN = ('S..',
        'SS.',
        '.SS',
        '.sS',
        '.sS',
        '.ww',
        '.VV',
        '.VV',
        '.vv')
UP = ('....v.v.',
      '..v.vvv.',
      '...vvvv.',
      '....VVV.',
      '....VV..',
      '....ww..',
      'S...SS..',
      'SS.SSS..',
      '.sSSs...',
      '..ss....')
LEGS = ('BBBBBBB.',
        'DEDDDaaA',
        'DEDDDaAA',
        'DEDdDDdA',
        'DED.dED.',
        'DDd..DDd',
        'FFf..FFf',
        'ccc..ccc',
        'XXx..XXx',
        'XXx..XXx',
        'XXXz.XXXz')
OUT = tuple(('.' + row)[:len(row)] for row in UP[:5]) + UP[5:]     # the same arm, its hand swung out
CELL, HIGH = 32, 30                                            # px of one picture, of her
#: her pictures, in the order GigiRenderer knows them by
POSES = ({}, {'breath': 1}, {'arm': UP}, {'arm': OUT}, {'arm': UP, 'shut': True}, {'arm': OUT, 'shut': True})


def figure(arm=DOWN, breath=0, shut=False):
    """32 x 32: she stands on the lowest row, the middle between her feet is the picture's. breath: how far her upper half has sunk; shut: her eyes."""
    im, x, y = np.zeros((CELL, CELL, 4), np.uint8), 11, CELL - HIGH
    head = [WINK.get(k, row) if shut else row for k, row in enumerate(HEAD)]
    for part, i, j in ((LEGS, 1, 19), (arm, 9, (13 if arm is DOWN else 7) + breath), (BODY, 0, 12 + breath), (head, 0, breath), (BIG, -2, 15 + breath)):
        for b, row in enumerate(part):
            for a, c in enumerate(row):
                if c != '.':
                    im[y + j + b, x + i + a] = (*COL[c], 255)
    return im


def glow():
    """The cone of light behind her, from the lens up to her waist. The renderer adds it to what is behind: it fades by its colour, since a thinness under a tenth is left out."""
    im = np.zeros((CELL, CELL, 4), np.uint8)
    for y in range(CELL):
        up = CELL - 1 - y
        for x in range(CELL):
            side = abs(x + 0.5 - CELL / 2) / min(10.5, 4.0 + 0.5 * up)
            f = max(0.0, 1 - up / 21) ** 0.9 * min(1.0, 2.6 * max(0.0, 1.05 - side))
            f = round(f * 12) / 12                                       # steps, not an airbrush
            if f > 0:
                im[y, x] = (*(round(c * f) for c in (66, 220, 186)), 172)
    return im


def picture():
    """128 x 128, 4 x 4 cells: her six pictures; the same as white shapes, for the line round her; the light behind her; a white cell for what has no pattern."""
    her = [figure(**how) for how in POSES]
    white = [np.where(im[..., 3:] > 0, np.uint8(255), np.uint8(0)).repeat(4, 2) for im in her]
    cells = her + white + [glow(), np.full((CELL, CELL, 4), 255, np.uint8)]
    out = np.zeros((4 * CELL, 4 * CELL, 4), np.uint8)
    for k, im in enumerate(cells):
        out[k // 4 * CELL:(k // 4 + 1) * CELL, k % 4 * CELL:(k % 4 + 1) * CELL] = im
    return out


BUILD = {'gigi_projector': lamp, 'gigi_projector_off': lambda: lens('glass'), 'gigi_projector_on': lambda: lens('glow'), 'gigi_hologram': None}


def build(name):
    if not BUILD[name]:
        return {f'textures/entity/{name}.png': picture()}, f'{name:28s} 128 x 128, {len(POSES)} poses of {HIGH} px'
    t = S.machine(name, BUILD[name]()).bake()
    P = S.corners(S.machine('gigi_projector', lamp())) - 8     # all are held and framed as one
    return {f'textures/block/{name}.png': t.rgba, f'models/block/{name}.json': t.model() | {'display': R.poses(P, 0, 0.4, 35, 40, lift=2)}}, S.told(name, t)


if __name__ == '__main__':
    raise SystemExit(1 if R.main(build, list(BUILD)) and '--check' in sys.argv else 0)
