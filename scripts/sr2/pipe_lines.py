"""Lays whole pipe lines out of the round pipes' blocks (labyrinth_pipe_med, labyrinth_pipe_large and their kit), for a building's structure file.

The cells and turns come from LabyrinthPipeKitData.java, so a line laid here is the same as one put down by hand.

  s = Laid()
  s.seat((68, 113, 85), '+y')                       # a wall seat: every line ends on one where it meets stone
  s.piece('s_long', (68, 114, 85), '+y', '-z')      # name, first opening, the way the pipe goes, the way it leans off to
  s.straight((68, 123, 81), (68, 125, 81))          # wide=True: the 5-wide pipe; its pieces are 'large_elbow' and 'large_tee'
  s is then {(x, y, z): block state}, s.joints the seats, s.supports the supports (both to be checked against the walls)

Run from the root of the repo (it reads the Java file).
"""
import re, collections
import numpy as np

_JAVA = open('src/main/java/com/pryuan/mcslime/block/LabyrinthPipeKitData.java', encoding='utf-8').read()
_nums = lambda s: [int(v) for v in s.split(',')]
TURNS = np.array(_nums(re.search(r'TURNS = \{([^}]*)\}', _JAVA)[1])).reshape(24, 3, 3)
SLANT_NEXT = np.array(_nums(re.search(r'SLANT_NEXT = \{([^}]*)\}', _JAVA)[1])).reshape(-1, 3)
CELLS = {m[1].lower(): np.array(_nums(m[2])).reshape(-1, 3)
         for m in re.finditer(r'Shape (\w+) = new Shape\(\s*new int\[\] \{([^}]*)\}', _JAVA)}
WAY = {'+x': (1, 0, 0), '-x': (-1, 0, 0), '+y': (0, 1, 0), '-y': (0, -1, 0), '+z': (0, 0, 1), '-z': (0, 0, -1)}
ROUND = ((0, 0), (1, 0), (2, 0), (2, 1), (2, 2), (1, 2), (0, 2), (0, 1))   # the straight pipe's eight cells, part 0..7
WIDE = tuple([(i, 0) for i in range(5)] + [(4, i) for i in range(1, 5)] + [(i, 4) for i in (3, 2, 1, 0)] + [(0, i) for i in (3, 2, 1)])   # the 5-wide one's sixteen


def turn_of(out, lean):
    return next(t for t in range(24) if tuple(TURNS[t][:, 1]) == WAY[out] and tuple(TURNS[t][:, 0]) == WAY[lean])


def back(way):
    return ('-' if way[0] == '+' else '+') + way[1]


def cell(v):
    return tuple(int(a) for a in v)


class Laid(dict):
    def __init__(self):
        super().__init__()
        self.count, self.joints, self.supports = collections.Counter(), [], []

    def piece(self, name, o, out, lean='+x'):
        """out: the way the pipe goes from its first opening at o; lean: where it goes off to (a support: away from its feet; a window:
        where its glass is; a torn end: where its longest tongue is)"""
        if WAY[lean][[abs(v) for v in WAY[out]].index(1)]:
            lean = '+y' if out[1] != 'y' else '+x'
        t = turn_of(out, lean)
        for p, c in enumerate(CELLS[name]):
            self[cell(np.array(o) + TURNS[t] @ c)] = f'mcslime:labyrinth_pipe_{"" if name.startswith("large") else "med_"}{name}[part={p},turn={t}]'
        self.count[name] += 1
        if name == 'wall_seat':
            self.joints.append((o, WAY[out]))
        if name == 'round_support':
            self.supports.append((o, WAY[out], WAY[lean]))
        return t

    def seat(self, o, out):
        self.piece('wall_seat', o, out)

    def straight(self, a, b, rings=(), axis=None, wide=False):
        """from a to b, both ends included; rings: where along the axis a brass ring sits; axis (0..2) only when a = b"""
        ax = next((i for i in range(3) if a[i] != b[i]), axis)
        u, v = [i for i in range(3) if i != ax]
        for n in range(min(a[ax], b[ax]), max(a[ax], b[ax]) + 1):
            for k, (i, j) in enumerate(WIDE if wide else ROUND):
                i, j, p = i - wide, j - wide, list(a)
                p[ax] = n
                if ax == 0:
                    p[2] += i - 1
                    p[1] += j - 1
                else:
                    p[u] += i - 1
                    p[v] += j - 1
                self[tuple(p)] = f'mcslime:labyrinth_pipe_{"large" if wide else "med"}[axis={"xyz"[ax]},part={k},ring={"true" if n in rings else "false"}]'
        self.count['straight cells'] += abs(a[ax] - b[ax]) + 1

    def slanted(self, o, out, lean, length):
        """a 45 degree bend at o, the slanted pipe until its axis is `length` cells on, the bend back; gives where the straight way goes on"""
        d, l = np.array(WAY[out]), np.array(WAY[lean])
        t, t2 = self.piece('elbow45', o, out, lean), turn_of(back(out), back(lean))
        o2 = np.array(o) + (d + l) * length + d
        far = {cell(o2 + TURNS[t2] @ c) for c in CELLS['elbow45']}
        last, met = {cell(o2 + TURNS[t2] @ c) for c in SLANT_NEXT}, set()
        for p, c in enumerate(SLANT_NEXT):
            q = np.array(o) + TURNS[t] @ c
            for _ in range(60):
                assert cell(q) not in far
                self[cell(q)] = f'mcslime:labyrinth_pipe_med_slant[part={p},turn={t}]'
                if cell(q) in last:
                    met.add(cell(q))
                    break
                q = q + TURNS[t] @ (1, 1, 0)
            else:
                raise AssertionError(f'part {p} never meets the second bend')
        assert met == last, (len(met), len(last))
        self.piece('elbow45', cell(o2), back(out), back(lean))
        self.count['slanted runs'] += 1
        return cell(o2)


def footing(joint, r=2):
    """The flat face a seat sits on: for each cell of it, how far it is from the middle, the eight cells into the wall and
    the three before it."""
    o, d = joint
    u, v = [i for i in range(3) if not d[i]]
    for i in range(-r, r + 1):
        for j in range(-r, r + 1):
            if abs(i) == r and abs(j) == r:
                continue
            c = list(o)
            c[u] += i
            c[v] += j
            yield (max(abs(i), abs(j)), [tuple(c[k] - d[k] * n for k in range(3)) for n in range(1, 9)],
                   [tuple(c[k] + d[k] * n for k in range(3)) for n in range(3)])
