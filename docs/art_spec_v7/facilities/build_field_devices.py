"""The devices one comes upon in the field: the treasure pod, the map data node and the guide beacon on the start plateau.

Step 0:
  what      pod: a ball that keeps a treasure until somebody opens it; node: a low instrument that gives the region's map; beacon: a lamp that throws
            the guiding crystal and its column of light into the air
  made of   pod: a pearl-white shell with a band of rainbow glass; node: blue enamel round a glass lens, on a rubber tub; beacon: white and blue enamel
            like the ranch's machines, a lens. All smooth, soft light, no grain; only the lenses glow
  real      a capsule toy's ball; a survey marker's instrument case; a theatre's floor projector
  vanilla   white_concrete, quartz_block_top (few soft tones), beacon (the glow in its middle)
  SR2       pod: Texture2D/iconTreasurePod.png (its bands, the seam in steps, the clasp) and the opened pod in RPOdy1XP2WI at 3:31:40 (white upper shell, a round
            lid, three dark bars down from it; there is no mesh, only the rig: lid, button, three pylons);
            node: the mesh model_journalDevice in the scene zoneLabyrinthHub, 1.0 m wide, with mask_ranchtech.png read through the second set of
            texture coordinates (blue shell, navy tub, three tubes, grey lens); beacon: ours, SR2 has none

What stays from before: the pod is a ball 14 px wide whose pattern runs on round it, with a clasp that does not shine (the user, December); it opens in its own
model (TreasurePodRenderer). The node is a low blue device with a cream plate in front and the hologram just above it (the user chose that height); its lens is
teal, once it is read green. The beacon is 14 px wide and 10 high, its crystal and light are drawn by GuideBeaconRenderer. Blocks, states and collision stay.

Shapes and painting come from build_ranch_machines.py: 16 texels a block, nothing scaled, round things of plates that meet edge to edge.
Run from the repository's root: python -X utf8 docs/art_spec_v7/facilities/build_field_devices.py [names] [--check] [--to assets]
"""
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_ranch_machines as R  # noqa: E402
import build_small_gadgets as S  # noqa: E402
from build_ranch_machines import Group, knob, lathe, plate  # noqa: E402
from build_small_gadgets import px  # noqa: E402
from sky_kit import El, box, hexes, rot  # noqa: E402

TEAL, GREEN = hexes('#0f6f78', '#178f96', '#24b1b4', '#3fd0cd', '#74e6de', '#aef5ea', '#dcfcf5'), hexes('#2f8f2c', '#4bb23a', '#6fd04c', '#97e666', '#bdf48c', '#dcfab8', '#f0fde0')
#: the band's glass from left to right, dark to light; the fourth of each is the icon's own colour
RAINBOW = {
    'coral': hexes('#b8524f', '#d46a5e', '#eb8571', '#ff9f88', '#ffb59f', '#ffccb9', '#ffe1d3'),
    'pink': hexes('#b0457c', '#cf5c92', '#e873a6', '#ff8bb8', '#ffa6c9', '#ffc0d9', '#ffdae8'),
    'orchid': hexes('#9440ae', '#b256c8', '#d06ce1', '#ee82f8', '#f39dfa', '#f7b8fc', '#fbd4fd'),
    'violet': hexes('#6538a6', '#7d4cc2', '#9960de', '#b575f7', '#c592f9', '#d5affb', '#e6cdfd'),
    'azure': hexes('#1f4f9c', '#2a66ba', '#3880d7', '#4b9af1', '#71b0f5', '#97c7f8', '#bfddfb'),
    'aqua': hexes('#1c7590', '#2792ab', '#37b1c9', '#4fd0e6', '#78dcec', '#a0e8f3', '#c8f3f9'),
    'mint': hexes('#3b8a6c', '#50a77e', '#69c591', '#86e3a4', '#a3ebba', '#c0f2d0', '#ddf9e6'),
}
R.RAMPS |= {k: (v, -1.0) for k, v in RAINBOW.items()} | {
    'pearl': (hexes('#6f7fa0', '#8797b6', '#a1b2cd', '#b8c9df', '#c9dbec', '#dae7f3', '#e9f1f8', '#f5f9fc'), 0.4),
    'tube': (hexes('#13265a', '#1a3273', '#24428c', '#3054a5', '#3f69bb', '#5a84cf', '#7fa3e0'), -0.8),
    'glint': (hexes('#0b5f86', '#0d79a6', '#1296c6', '#27b1de', '#58c8eb', '#92dff5', '#c8f1fb'), -1.0),
}
for name, ramp in (('teal', TEAL), ('read', GREEN)):           # a lens: its dark rim, its glass, the light in its middle
    R.RAMPS |= {f'{name} rim': (ramp, -4.0), f'{name} glass': (ramp, -2.4), f'{name} light': (ramp, -0.6)}
R.LIT = R.LIT + ('lens',)                                      # an element's light goes by its own colour
R.MEET = 0.01                                                  # the pod's seam is dark on light glass: where plates reach over their edge by more, it gets a hairline


# ------------------------------------------------------------------------------------------------ treasure pod

BALL, MIDST = 7.3, 7.7                                         # its radius, how high its middle is
RING = 2 * math.degrees(math.asin(1 / BALL))                   # a ring of plates is two px high, so that no plate ends in a sliver of a px
WIDE = 2 * math.pi * BALL / 14                                 # the rainbow runs twice round it


def on(k):
    """The ball's outline k rings above the lower edge of its glass, which is four rings high."""
    a = math.radians(-29.5 + RING * k)
    return BALL * math.cos(a), MIDST + BALL * math.sin(a)


def pod():
    """A ball on a short foot: a dark ring with the clasp, the rainbow's glass, the shell over it, a lid and the three bars that hold it."""
    out = lathe([(4.0, 0), (4.8, 1.5)], 16, 'lilac', tag='foot') + lathe([(4.8, 1.4), (5.5, 1.6), (5.6, 2.6), (5.1, 2.8)], 16, 'ink', tag='ring')
    out += lathe([on(-1), on(0)], 16, 'pearl', tag='shell') + lathe([on(k) for k in range(5)], 16, 'azure', tag='glass')
    out += lathe([on(k) for k in (4, 5, 6)], 16, 'pearl', tag='shell') + lathe([(3.6, 13.7), (3.3, 14.8), (0, 15.2)], 16, 'lilac', tag='lid')
    out += knob(14.8, 15.6, 1.6, 'ink', 'button')
    out += plate(3, 1.2, 4.2, 4.6, 6.6, 'ink', high=1, tag='clasp') + [box(-1.5, 1.5, 2, 3, 6.2, 6.9, 'glint', 'south up down east west', tag='light')]
    edge = np.array([on(k / 2)[1] for k in range(9)])

    def bands(Q, M, tags, mat):
        x, y, z = Q.T
        turn, g = np.arctan2(x, z), tags == 'glass'
        s = turn * BALL - 0.5 * (y - MIDST) + 9.5 * WIDE + 0.4                                                # they lean, as on the icon
        mat[g] = np.array(list(RAINBOW), object)[np.floor(s / WIDE).astype(int) % 7][g]
        row, a = np.searchsorted(edge, y) - 1, np.abs((np.degrees(turn) + 60) % 120 - 60)                     # the seam: three times up a step and down again
        mat[g & (((row == 4) & (a < 27)) | ((row == 3) & (a > 19) & (a < 35)) | ((row == 2) & (a > 27)))] = 'ink'
        mat[(tags == 'shell') & (y > on(4)[1]) & (y < on(4.5)[1])] = 'steel'                                  # the shell's edge over the glass
        return mat
    g = [Group(out, bands)]
    lean = -math.degrees(math.atan2(3, 2.9))
    for turn in (180, 60, -60):
        m = rot(x=lean)
        bar = El(np.array([0, 12.95, 5.0]) + m @ np.array([0, 0, 0.15]), (2, 4.4, 1.6), m, 'ink', 'south up down east west', tag='bar')

        def lamps(Q, M, tags, mat, m=m, c=bar.c.copy()):
            h = (Q - c) @ m
            mat[(np.abs(M @ m[:, 2]) > 0.9) & (np.abs(np.abs(h[:, 1]) - 1.2) < 0.5)] = 'steel'
            return mat
        g.append(Group([bar], lamps).put(yaw=turn))
    return g


# ------------------------------------------------------------------------------------------------ map data node

def lens(name, y, halves, rim, light):
    """A round glass that looks up, of boxes an even number of px wide, so that their px lie over one another: (the boxes, their painting). rim, light:
    how far from the middle its dark rim begins and the light in it ends."""
    def look(Q, M, tags, mat):
        d = np.hypot(Q[:, 0], Q[:, 2])
        mat[tags == 'lens'] = np.where(d > rim, f'{name} rim', np.where(d > light, f'{name} glass', f'{name} light'))[tags == 'lens']
        return mat
    return [box(-a, a, y - 1, y - q * R.STEP, -b, b, 'lens', 'up', tag='lens') for q, (a, b) in enumerate(halves)], look


def node(name):
    """A tub, the blue shell with the lens sunk into it, a cream plate in front and the three tubes under the shell's edge."""
    out = lathe([(4.7, 0), (5.3, 2.1)], 16, 'navy', tag='tub') + lathe([(5.5, 1.8), (5.8, 2.4), (5.6, 3.8), (4.5, 5.0), (3.4, 5.5), (3.0, 4.5)], 16, 'blue', tag='shell')
    glass, look = lens(name, 4.8, ((4, 2), (3, 3), (2, 4)), 2.3, 1.6)
    g = [Group(out + glass, look)]

    def slot(Q, M, tags, mat):
        mat[(M[:, 2] > 0.9) & (px(Q[:, 1]) == 3) & (np.abs(Q[:, 0]) < 1)] = 'navy'
        return mat
    g.append(Group([box(-2, 2, 2, 5, 3.4, 6.4, 'cream', 'south up down east west', tag='plate')], slot))
    for turn in (180, 60, -60):
        tube = [box(-1.8, 1.8, 0.9, 2.9, 4.6, 6.6, 'tube', 'south up down', tag='tube'), box(-2.4, 2.4, 1.2, 2.6, 4.9, 6.3, 'lilac', 'south up down east west', tag='ends')]
        g.append(Group(tube).put(yaw=turn))
    return g


# ------------------------------------------------------------------------------------------------ guide beacon

def beacon():
    """A floor projector: a blue foot, a dark neck with light in its slots, and a white bowl that holds the lens; four claws on its rim."""
    out = lathe([(6.7, 0), (7.0, 1.7), (4.3, 2.5)], 16, 'blue', tag='foot') + lathe([(4.8, 2.2), (4.6, 5.8)], 16, 'navy', tag='neck')
    out += lathe([(4.4, 5.2), (5.5, 6.2), (6.6, 7.6), (7.0, 9.2), (6.4, 10.0), (5.6, 9.8), (5.2, 8.6)], 16, ('white',) * 5 + ('grey',), tag='bowl')
    glass, look = lens('teal', 8.9, ((6, 3), (5, 4), (4, 5), (3, 6)), 4.6, 0)

    def signs(Q, M, tags, mat):
        x, y, z = Q.T
        look(Q, M, tags, mat)
        i, j = np.abs(x), np.abs(z)
        mat[(tags == 'lens') & (((np.minimum(i, j) < 1) & (np.maximum(i, j) < 4)) | (np.maximum(i, j) < 2))] = 'teal light'     # a compass's star
        side = np.round(np.arctan2(M[:, 0], M[:, 2]) / (math.pi / 8)).astype(int)
        mat[(tags == 'neck') & (side % 2 == 0) & (y > 3) & (y < 5)] = 'teal glass'                            # a slot in every other plate
        return mat
    g = [Group(out + glass, signs)]
    for k in range(4):
        claw = [El((0, 8.6, 6.6), (2, 3, 2), rot(x=12), 'blue', tag='claw'), El((0, 10.2, 6.1), (2 - 2 * R.STEP, 1, 2), rot(x=12), 'blue', tag='claw')]
        g.append(Group(claw).put(yaw=45 + 90 * k))
    return g


BUILD = {'treasure_pod': (lambda: S.machine('treasure_pod', pod()), 0, 30, 0.4), 'guide_beacon': (lambda: S.machine('guide_beacon', beacon()), 0, 30, 0.4)}
BUILD |= {f'map_data_node_{k}': (lambda k=k, n=n: S.machine(f'map_data_node_{k}', node(n)), 0, 40, 0.4) for k, n in (('locked', 'teal'), ('unlocked', 'read'))}
PICTURES = {f'map_data_node_{k}': f'map_data_node_shell_{k}' for k in ('locked', 'unlocked')}               # they keep the names they had


def build(name):
    """{file: what it holds} of one device, and a line about it."""
    make, front, tilt, hand = BUILD[name]
    t = make().bake()
    pic = PICTURES.get(name, name)
    return {f'textures/block/{pic}.png': t.rgba, f'models/block/{name}.json': t.model(texture=pic) | {'display': R.poses(S.corners(t) - 8, front, hand, tilt, lift=2)}}, S.told(name, t)


if __name__ == '__main__':
    raise SystemExit(1 if R.main(build, list(BUILD)) and '--check' in sys.argv else 0)
