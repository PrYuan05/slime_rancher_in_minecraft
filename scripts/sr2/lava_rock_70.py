"""The rock of the Lava Depths' caves as SR2 has it: pale violet walls and roofs over a dark floor.

The building scripts lay it all in ss_cave_rock, the dark rock of the Starlight Strand's sea caves. The walls and roofs become sr2_cave_wall, the mod's own
rock after SR2's caves; the wide floors keep the dark rock (the user's recording of 12-20, play4 seg_009, 184 to 284 s).
The red clay of the Ember Valley becomes sr2_soft_rock_ember: by the lava SR2's earth is salmon pink (about #C76A86), not red. It lays every cell of the two anew,
so that it gives the same result when it runs again.
Run from the root of the repo, after lava_lamps_70.py: python -I -X utf8 scripts/sr2/lava_rock_70.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lava_deep as deep
import lava_lamps_70 as lamps
import lava_open_70 as opened
from lava_deep import span

DARK, PALE = 'mcslime:ss_cave_rock', 'mcslime:sr2_cave_wall'
CLAY, EARTH = 'mcslime:ember_clay_red', 'mcslime:sr2_soft_rock_ember'
WIDE, PATCH = 12, 16                                                           # of the 25 columns round a cell of floor; the smallest patch that stays dark


def main():
    z = lamps.Zone()
    top = {}
    for x, y, d in z.home:
        top[x, d] = max(top.get((x, d), -999), y)

    def floor(p):
        x, y, d = p
        return z.full(p) and not z.full((x, y + 1, d)) and top[x, d] > y + 2

    seen = {p for p in z.home if floor(p)}
    dark = {p for p in seen if z.at(p) in (DARK, PALE)
            and sum(any((p[0] + a, p[1] + h, p[2] + b) in seen for h in (0, -1, 1)) for a in span(-2, 2) for b in span(-2, 2)) >= WIDE}

    def round_about(p):
        return [q for a in (-1, 0, 1) for b in (-1, 0, 1) if a or b for h in (0, -1, 1) if (q := (p[0] + a, p[1] + h, p[2] + b)) in dark]
    while loose := {p for p in dark if len(round_about(p)) < 4}:               # no dark block by itself
        dark -= loose
    left = set(dark)
    while left:
        patch, todo = set(), [left.pop()]
        while todo:
            patch.add(p := todo.pop())
            new = [q for q in round_about(p) if q in left]
            left.difference_update(new)
            todo += new
        if len(patch) < PATCH:
            dark -= patch
    for n in lamps.NAMES:
        count = [0, 0, 0]

        def act(W):
            for p, v in W.items():
                if v in (DARK, PALE):
                    W[p] = DARK if p in dark else PALE
                    count[p in dark] += 1
                elif v == CLAY:
                    W[p] = EARTH
                    count[2] += 1
        opened.change(n, act)
        print(n, 'pale', count[0], 'dark floor', count[1], 'earth', count[2])


if __name__ == '__main__':
    main()
