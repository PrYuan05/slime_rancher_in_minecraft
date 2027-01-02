"""The round window over the Prisma garden's south wall (world 36..40, 125..129, 194): its glass was a square of three blocks behind a round frame of five,
with the wall's stone between the two (the user, 2027-01-02: glass must sit in its frame). Here it is cut round behind the gold ring, and the lit niche
behind it opened as wide.

Run from the root of the repo: python -X utf8 scripts/sr2/prisma_window.py <plan.json>      (writes the models and a plan for joint_mend.py put)
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import check_joins as J
import round_pane
from dream_kit import GLASS, RING_WIDTH

NAME, MIDDLE, WALL, LAMP = 'prisma_garden', (38.5, 127.5), 194, 'minecraft:light[level=10,waterlogged=false]'


def main(out):
    w = J.World()
    near = (abs(w.pos[:, 0] - 38) <= 4) & (abs(w.pos[:, 1] - 127) <= 4) & (abs(w.pos[:, 2] - WALL) <= 1)
    was = {tuple(w.pos[i].tolist()): str(w.states[w.sid[i]]) for i in np.flatnonzero(near).tolist()}
    G = {p: s for p, s in was.items() if 'light[' not in s}
    wall = lambda h, v: next((s for s in (was.get((int(h // 1), int(v // 1), WALL)),) if s and 'glass' not in s and 'round_pane' not in s), 'mcslime:labyrinth_sky_smooth')
    far = lambda h, v: np.hypot(h - MIDDLE[0], v - MIDDLE[1])
    for x in range(36, 41):
        for y in range(125, 130):
            if far(x + .5, y + .5) < 2.5:
                G[x, y, WALL] = GLASS
                G[x, y, WALL + 1] = LAMP
    panes = round_pane.Panes(NAME)
    panes.cut(G, 'z', WALL, [round_pane.ring(5, MIDDLE)], lambda h, v: GLASS if far(h, v) < 2.5 - RING_WIDTH[5] / 32 else wall(h, v), '-+')
    print(panes.write())
    at = next(b['at'] for b in json.load(open(J.MAP, encoding='utf-8'))['buildings'] if b['name'] == NAME)
    o = json.load(open(os.path.join(J.BLD, NAME + '_mechs.json'), encoding='utf-8'))['origin_mod_y100']
    plan = [[*(a - b + c for a, b, c in zip(p, at, o)), s] for p, s in sorted(G.items()) if s != was.get(p)]
    json.dump({NAME: plan}, open(out, 'w'))
    print(len(plan), 'cells')


if __name__ == '__main__':
    main(sys.argv[1])
