"""What stands round the Waterworks' steel gates (WaterworksGateBlock): the opening's sides, the arch before the wall, the sill, and for the
great one its shoulders, the round lamps on them and the disc over the crown. As SR2 has gate 7 (sheet 63) and the smaller gate 3. Pieces go
into a building's Lining, and every one is a box of whole pixels.

Both gates look along x. A place is (u, y, d) in px: u south from the gate's middle, y up from the floor, d out of the wall's face, towards +x.
"""
import numpy as np
import ww_lining as lin
from ww_lining import Round

TEX = '!mcslime:block/waterworks_'
E = np.array((1., 0, 0))
FRONT, IN, OUT, BACK, ENDS = 'east', 'down', 'up', 'west', ('north', 'south')           # the faces of a piece whose y points away from an arch's middle


class Gate:
    """wall: x of the face the gate's front looks out of; back: x of the wall's other face; leaf: the cells' x; z: its middle; floor: y; great: which size"""

    def __init__(self, wall, back, leaf, z, floor, great):
        self.wall, self.back, self.leaf, self.z, self.floor, self.great = wall, back, leaf, z, floor, great
        self.r, self.spring, self.sill = (53, 70, 8) if great else (35, 38, 6)             # WaterworksGateBlock.Size
        self.name = 'waterworks_gate' + ('' if great else '_small')

    # --- its cells

    def parts(self):
        """{cell: state}, shut, as WaterworksGateBlock.cells has them"""
        out = {}
        for part in range(64):
            a, up = part % 8 - 4, part // 8
            far, high = 16 * (-a if a < 0 else a + 1), max(0, 16 * (up + 1) - self.spring)
            if far ** 2 + high ** 2 <= self.r ** 2:
                out[self.leaf, self.floor + up, self.z + a] = f'mcslime:{self.name}[axis=z,gate=shut,part={part}]'
        return out

    def rounds(self, step):
        """the opening: before the gate, where it stands, behind it. The middle one is not to be looked at: the gate fills it"""
        at = (self.back, self.floor + self.spring / 16, self.z)
        runs = [('gate', self.leaf + 1, self.wall), ('gate slot', self.leaf, self.leaf + 1), ('gate back', self.back, self.leaf)]
        return [Round(n, at, E, 'x', self.r / 16, a, b, step, long=1, clip=(((0, -1, 0), -self.floor),)) for n, a, b in runs if b > a]

    def front_cells(self):
        """the open cells its pieces need: of the sill in the opening, and before the wall"""
        half = int(np.ceil(self.r / 16))
        out = {(x, self.floor, self.z + a) for x in range(self.back, self.wall) if x != self.leaf for a in range(-half, half)}
        if not self.great:
            return out | {(self.wall, self.floor + y, self.z + a) for y in range(6) for a in range(-3, 3) if y == 0 or np.hypot(min(abs(a), abs(a + 1)) * 16, max(0, 16 * y + 16 - self.spring)) > 20}
        n = range(-9, 9)
        v = (.02, .5, .98)
        return out | {(self.wall, self.floor + y, self.z + a) for y in range(11) for a in n if self.solid(np.array([[self.wall + d, self.floor + y + f, self.z + a + w] for d in (.02, .3) for f in v for w in v])).any()}

    def solid(self, p):
        """where its pieces stop you: its sill, what stands before the wall, and in the wall's own cells the edge of the leaf (its cells are only those that lie wholly in the opening)"""
        d, y, u = (p[..., 0] - self.wall) * 16, (p[..., 1] - self.floor) * 16, np.abs(p[..., 2] - self.z) * 16
        over = np.hypot(u, y - self.spring)
        inside = np.where(y < self.spring, u, over) < self.r
        lie = (d > (self.back - self.wall) * 16) & (d < (16 if self.great else 6)) & (u < np.where(d < 0, self.r, 70 if self.great else 48)) & (y > 0) & (y < self.sill)
        slot = (p[..., 0] > self.leaf + .2) & (p[..., 0] < self.leaf + .8) & inside & (y > 0)
        if not self.great:
            return lie | slot
        plate = (d > 0) & (d < 10) & (y > 0) & ~inside & (np.where(y < self.spring, u, over) < 122)
        shoulder = (d > 0) & (d < 14) & (u > 63) & (u < 130) & (y > 0) & (y < 64)
        disc = (d > 0) & (d < 23) & (np.hypot(u, y - 114) < 31)
        return lie | slot | plate | shoulder | disc

    def bits(self, c):
        """what of the cell c its pieces fill, as in lin.solid_bits"""
        return lin.solid_bits([c], lambda p: ~self.solid(p))[tuple(c)]

    # --- pieces

    def at(self, u, y, d):
        return np.array((self.wall * 16 + d, self.floor * 16 + y, self.z * 16 + u), float)

    def piece(self, L_, deg, r, back, size, faces, own=False, middle=(0, 0)):
        """a box r px from the middle (u, y) of a round, deg degrees from +u up, its back d = back; size: deep, outward, along"""
        a = np.radians(deg)
        out, m = np.array((0, np.sin(a), np.cos(a))), self.at(middle[0] + r * np.cos(a), middle[1] + r * np.sin(a), back + size[0] / 2)
        level = {k: v for k, v in faces.items() if not own and (k in (FRONT, BACK) or '#pale' not in v['texture'])}
        for some in (level, {k: v for k, v in faces.items() if k not in level}):
            for c, _ in L_.box(m, np.stack([E, out, np.cross(E, out)], 1), size, some, m, 0) if some else ():
                if some is level:
                    del L_.els[c][-1]['shade_direction_override']        # what looks along x: the game's own light on it is right, as on the wall's whole blocks

    def ring(self, L_, middle, r0, r1, back, front, a0, a1, n, skin, faces, own=False):
        """n boxes round a middle, every other one a px less proud. skin(size, i): how a face of so many px is painted"""
        for i in range(n):
            deep, in_ = front - back - (i + 1) % 2, int(BACK in faces and i % 2)      # a back that shows: every other one a px in
            deep -= in_
            along = int(np.ceil(2 * r1 * np.tan(np.radians((a1 - a0) / n / 2)) - .02))
            deg = a0 + (i + .5) * (a1 - a0) / n
            along += along % 2 if abs(deg / 90 - round(deg / 90)) < 1e-6 else 0
            self.piece(L_, deg, (r0 + r1) / 2, back + in_, (deep, r1 - r0, along), {f: skin(f, (deep, r1 - r0, along), i, deg) for f in faces}, own, middle)

    def flat(self, L_, inside, d, paint, face=FRONT, box=(-144, 144, 0, 176)):
        """a level face before or in the wall at d px, wherever inside(u, y) says, in strips 2 px high that end under something round"""
        layer = self.wall if d >= 0 else self.wall - 1
        g = np.arange(16) + .5
        for c in sorted(L_.cut):
            u0, y0 = (c[2] - self.z) * 16, (c[1] - self.floor) * 16
            if c[0] != layer or not (box[0] <= u0 < box[1] and box[2] <= y0 < box[3]):
                continue
            S = inside(u0 + g[None] + 0 * g[:, None], y0 + g[:, None] + 0 * g[None])
            x = d if d >= 0 else d + 16
            for y1, y2, z1, z2 in lin.strips(S):
                f, to = ([x - 1, y1, z1], [x, y2, z2]) if face == FRONT else ([x, y1, z1], [x + 1, y2, z2])
                L_.els[c].append({'from': f, 'to': to, 'faces': {face: paint(u0, y0, z1, z2, y1, y2)}})

    def block(self, L_, u0, u1, y0, y1, d0, d1, faces, paint):
        """a straight box, cut along the cells' sides"""
        lo, hi = self.at(u0, y0, d0), self.at(u1, y1, d1)
        cuts = [sorted({v for v in range(int(a // 16) * 16 + 16, int(np.ceil(b / 16)) * 16, 16)} | {int(a), int(b)}) for a, b in zip(lo, hi)]
        for x0, x1 in zip(cuts[0], cuts[0][1:]):
            for a0, a1 in zip(cuts[1], cuts[1][1:]):
                for z0, z1 in zip(cuts[2], cuts[2][1:]):
                    c, move = (x0 // 16, a0 // 16, z0 // 16), 0
                    if c not in L_.cut and (c[0] - 1, *c[1:]) in L_.cut and x1 - c[0] * 16 <= 16:           # it stands out of the wall into a cell of nobody's
                        c, move = (c[0] - 1, *c[1:]), 16
                    show = {'west': x0 == lo[0], 'east': x1 == hi[0], 'down': a0 == lo[1], 'up': a1 == hi[1], 'north': z0 == lo[2], 'south': z1 == hi[2]}
                    e = {f: paint(f, (x0, a0, z0), (x1, a1, z1)) for f in faces if show[f]}
                    if not e:
                        continue
                    if c not in L_.cut:
                        for q in ((0, 0, -1), (0, 0, 1)):                                               # beside it
                            n = (c[0] + q[0], c[1], c[2] + q[2])
                            if n in L_.cut:
                                break
                            n = (n[0] - 1, *n[1:])
                            if n in L_.cut:
                                break
                        else:
                            self.lost.add(c)
                            continue
                        c = n
                    o = np.array(c) * 16
                    L_.els[c].append({'from': [int(v) for v in np.array((x0, a0, z0)) - o], 'to': [int(v) for v in np.array((x1, a1, z1)) - o], 'faces': e})

    lost = set()

    def surround(self, L_):
        """everything round the leaf"""
        self.lost = set()
        r, s, sill = self.r, self.spring, self.sill
        # the opening's straight sides, in courses: the round pieces above them have them, too
        for way in (-1, 1):
            a, b = sorted((way * r, way * (r + 2)))
            self.block(L_, a, b, 0, s, (self.back - self.wall) * 16, 0, ('south' if way < 0 else 'north',), pale_flat)
        if self.great:
            u_ = lambda u: np.abs(u)
            reach = lambda u, y: np.where(y < s, u_(u), np.hypot(u, y - s))
            on = lambda u, y: (reach(u, y) < 119.5) & (reach(u, y) > r + 5) & ~((u_(u) > 64) & (y < 64)) & ~((np.hypot(u, y - 114) < 28))
            self.flat(L_, on, 9, pale_face)
            self.ring(L_, (0, s), 117, 122, 0, 13, -3, 183, 30, steel, (FRONT, IN, OUT))
            for way in (-1, 1):
                a, b = sorted((way * 63, way * 130))
                self.block(L_, a, b, 0, 64, 0, 14, ('east', 'up', 'north', 'south'), pale_flat)
            stone, front, base = (r, r + 11), 16, 0
        else:
            stone, front, base = (r, r + 13), 4, 0
        self.ring(L_, (0, s), *stone, base, front, 0, 180, 15, pale, (FRONT, IN, OUT))
        for way in (-1, 1):
            a, b = sorted((way * stone[0], way * stone[1]))
            self.block(L_, a, b, sill, s, base, front, ('east', 'north', 'south'), pale_flat)
        if not self.great:                                      # the wall behind the ring, where cells are cut
            self.flat(L_, lambda u, y: np.where(y < s, np.abs(u), np.hypot(u, y - s)) > r + 7, 0, pale_face)
        # the sill: through the opening but for the gate's own cells, and a broad step before it
        in_ = (self.back - self.wall) * 16
        g0, g1 = (self.leaf - self.wall) * 16, (self.leaf - self.wall) * 16 + 16
        own = 48 if self.great else 32
        wide, out = (70, 16) if self.great else (48, 5)
        for a, b, d0, d1 in ((-r, r, in_, g0), (-r, r, g1, 0), (-r, -own, g0, g1), (own, r, g0, g1)):
            if d1 > d0:
                self.block(L_, a, b, 0, sill, d0, d1, ('up',) + (('west',) if d0 == in_ else ()), steel_flat)
        self.block(L_, -wide, wide, 0, sill, 0, out, ('up', 'east', 'north', 'south'), steel_flat)
        self.block(L_, -wide, wide, sill - 3, sill, out, out + 1, ('up', 'east', 'down', 'north', 'south'), steel_flat)
        if self.great:
            self.disc(L_)
            for way in (-1, 1):
                lamp(L_, self.at(way * 95, 38, 0) / 16, E, 14)
        assert not self.lost, sorted(self.lost)

    def disc(self, L_):
        m = (0, 114)
        self.ring(L_, m, 18, 28, -16, 23, 0, 360, 16, pale, (FRONT, BACK, IN, OUT))
        self.ring(L_, m, 27, 31, -13, 20, 0, 360, 16, pale, (FRONT, BACK, OUT))
        self.ring(L_, m, 30, 38, 0, 18, 18, 162, 12, pale, (FRONT, OUT))
        near = lambda u, y: np.hypot(u, y - 114) < 20
        self.flat(L_, near, 18, small('disc'))
        for c in sorted(L_.cut):                                 # its back, seen through the gate from the other side
            u0, y0 = (c[2] - self.z) * 16, (c[1] - self.floor) * 16
            if c[0] == self.wall and -32 <= u0 < 32 and 80 <= y0 < 144:
                k = np.arange(16) + .5
                for y1, y2, z1, z2 in lin.strips(near(u0 + k[None] + 0 * k[:, None], y0 + k[:, None] + 0 * k[None])):
                    L_.els[c].append({'from': [-14, y1, z1], 'to': [-13, y2, z2], 'faces': {BACK: small('disc')(u0, y0, z1, z2, y1, y2)}})
        n = 0
        for line, w in ((((-12, 117), (-7, 119), (-3, 116), (1, 112), (6, 110), (11, 112)), 3), (((-10, 112), (-6, 113), (-2, 109), (3, 106), (9, 107)), 2),
                        (((-2, 121), (2, 122), (7, 121), (10, 117), (8, 114), (4, 114)), 2)):
            for p, q in zip(line, line[1:]):
                self.stroke(L_, p, q, w, 18, 1 + n % 2, 'glow', True, mirror=True)
                n += 1

    def stroke(self, L_, p, q, w, back, deep, name, own, mirror=False):
        """a straight stroke from p to q (u, y) on a face at d = back. mirror: +u as one looks at the front, where south is to the left"""
        p, q = (np.array((-v[0] if mirror else v[0], v[1]), float) for v in (p, q))
        long, deg = np.hypot(*(q - p)), np.degrees(np.arctan2(q[1] - p[1], q[0] - p[0]))
        size = (deep, int(np.ceil(long)) + 1, w)
        self.piece(L_, deg, 0, back, size, {f: {'uv': [0, 0, min(16, size[1]) if f in ENDS or f == FRONT else w, w if f == FRONT else deep], 'texture': TEX + name, **({'rotation': 90} if f == FRONT else {})}
                                            for f in (FRONT, IN, OUT, *ENDS)}, own, tuple((p + q) / 2))


def lamp(L_, c, n, back=0):
    """SR2's round lamp on a wall: a bronze rim round a lit disc, three waves over it. c: its middle on the wall, blocks; n: along x or z, the way it looks; back: px the wall stands out there"""
    c, n, up = np.array(c, float) * 16, np.array(n, float), np.array((0, 1., 0))
    k, w = int(np.argmax(np.abs(n))), np.cross(up, n)
    axis = np.abs(n)
    front = {(0, 1): 'east', (0, -1): 'west', (2, 1): 'south', (2, -1): 'north'}[k, int(n[k])]

    def piece(m, out, size, faces):
        """size: deep, outward, along; m: the middle of its back"""
        deep, high, wide = size
        Q = np.stack([axis, out, np.cross(axis, out)] if k == 0 else [np.cross(out, axis), out, axis], 1)
        got = L_.box(m + n * deep / 2, Q, (deep, high, wide) if k == 0 else (wide, high, deep), faces, m + n, 0)
        for q, _ in got:
            del L_.els[q][-1]['shade_direction_override']

    ends = ('north', 'south') if k == 0 else ('west', 'east')
    side = lambda deep, along, seed: {'uv': [0, seed, deep, seed + along], 'texture': TEX + 'bronze', **({} if k == 0 else {'rotation': 90})}
    for i in range(16):
        a = np.radians((i + .5) * 22.5)
        out, deep = np.cos(a) * w + np.sin(a) * up, 6 - i % 2
        piece(c + out * 15 + n * back, out, (deep, 4, 7), {front: {'uv': [i % 8, i % 5, i % 8 + 7, i % 5 + 4], 'texture': TEX + 'bronze'}, 'up': side(deep, 7, i % 8), 'down': side(deep, 7, i % 8)})
    g = np.arange(16) + .5
    j = 2 if k == 0 else 0
    face = c[k] + n[k] * (back + 2)                              # the lit disc, a cell at a time, its edge under the rim
    layer = int(np.floor((face - n[k] * .5) / 16))
    for q in sorted(L_.cut):
        if q[k] != layer or abs(q[j] * 16 + 8 - c[j]) > 26 or abs(q[1] * 16 + 8 - c[1]) > 26:
            continue
        for y1, y2, z1, z2 in lin.strips(np.hypot(q[j] * 16 + g[None] - c[j], q[1] * 16 + g[:, None] - c[1]) < 15):
            f, to = [0, y1, 0], [0, y2, 0]
            f[j], to[j] = z1, z2
            f[k], to[k] = (int(v) for v in sorted((face - layer * 16, face - layer * 16 - n[k])))
            L_.els[q].append({'from': f, 'to': to, 'shade_direction_override': 'up', 'faces': {front: {'uv': [z1, 16 - y2, z2, 16 - y1], 'texture': TEX + 'lamp'}}})
    m = 0
    for dy in (6, 0, -6):
        line = [np.array((v, dy + h), float) for v, h in ((-11, 0), (-6, 3), (0, 0), (6, -2), (11, 0))]
        for a, b in zip(line, line[1:]):
            if max(np.hypot(*a), np.hypot(*b)) >= 14:
                continue
            d = (b - a) / np.hypot(*(b - a))
            out, long, deep = -d[1] * w + d[0] * up, int(np.ceil(np.hypot(*(b - a)))) + 1, 1 + m % 2
            mid = (a + b) / 2
            piece(c + mid[0] * w + mid[1] * up + n * (back + 2), out, (deep, 2, long), {front: {'uv': [0, 0, long, 2], 'texture': TEX + 'bronze'}, 'up': side(deep, long, 2), 'down': side(deep, long, 2),
                                                                                       **{f: {'uv': [0, 0, deep, 2], 'texture': TEX + 'bronze'} for f in ends}})
            m += 1


def lamp_cells(c, n):
    """the cells before the wall that hold a round lamp: they shine"""
    w, out = np.cross((0, 1., 0), n), set()
    for a in (-1, 0, 1):
        for b in (-1, 0, 1):
            q = np.array(c, float) + np.array(n) * .1 + a * .9 * np.array((0, 1., 0)) + b * .9 * w
            out.add(tuple(int(v) for v in np.floor(q)))
    return out


def lit(els):
    """whether a cell has any of a lamp's disc in it: those shine"""
    return any(f['texture'] == TEX + 'lamp' for e in els for f in e['faces'].values())


# --- how faces are painted: from the smooth sheets, 128 px, or a small one of 16

def pale(face, size, i, deg):
    a = np.radians(deg)
    n = {FRONT: E, BACK: -E, OUT: np.array((0, np.sin(a), np.cos(a))), IN: np.array((0, -np.sin(a), -np.cos(a)))}[face]
    return turned(face, size, i, '#pale@100' if face in (FRONT, BACK) else f'#pale@{lin.light(n)}')


def turned(face, size, i, texture):
    """a window as big as the face, so many px on for every piece"""
    w, h = (size[2], size[1]) if face in (FRONT, BACK) else (size[2], size[0])
    x, y = i * 23 % (128 - w), i * 41 % (128 - h)
    return {'uv': lin.uv8([x, y, x + w, y + h] if face in (FRONT, BACK) else [x, y, x + h, y + w]), 'texture': texture}


def steel(face, size, i, deg):
    return turned(face, size, i, TEX + 'steel_smooth')


def pale_face(u0, y0, z1, z2, y1, y2):
    """as the whole blocks of a wall that looks along x show it: by where it is"""
    return window(-(u0 + z2), -(y0 + y2), z2 - z1, y2 - y1, '#pale@100')


def window(x, y, w, h, texture):
    x, y = x % 128, y % 128
    x, y = min(x, 128 - w), min(y, 128 - h)
    return {'uv': lin.uv8([x, y, x + w, y + h]), 'texture': texture}


def small(name):
    return lambda u0, y0, z1, z2, y1, y2: {'uv': [16 - z2, 16 - y2, 16 - z1, 16 - y1], 'texture': TEX + name}


def straight(face, lo, hi, texture):
    w = {'west': 2, 'east': 2, 'north': 0, 'south': 0, 'up': 0, 'down': 0}[face]
    h = 1 if face not in ('up', 'down') else 2
    return window(lo[w], -hi[h] if h == 1 else lo[h], hi[w] - lo[w], hi[h] - lo[h], texture)


def pale_flat(face, lo, hi):
    return straight(face, lo, hi, '#pale@100')


def steel_flat(face, lo, hi):
    return straight(face, lo, hi, TEX + 'steel_smooth')
