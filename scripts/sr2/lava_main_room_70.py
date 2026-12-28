"""Lava Depths 4, the Lava Prisma Main Room (SR2 zoneLabValleyEntrance / cellLavaPrismaMainRoom) at 70%.

A round theatre: the west half is a half circle around z = 87.5 with a gallery (feet 96), a round pit sunk in its middle (feet 90), two winding
flights down into it, and at the west end the way out under a great ring, with the slime's head above it that pours lava. The east half is a pool
of lava between two heaps of red rock; a hall of pillars (feet 95) looks over it, where one comes in from the Plort door hallway. Above the
cornice the room opens into a dome of cave rock under two stone ribs.

The measures are SR2's own (lava_main_room_rocks.npz: the height of its red rocks, made by lava_main_rocks.py).
Run from the root of the repo: python -I -X utf8 scripts/sr2/lava_main_room_70.py
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage as nd
import dream_kit as kit
import lava_flow
from dream_kit import G, L, SMOOTH, COURSING, PAVING, FULL, disc

NAME = 'lava_main_room'
CAVE, RED, DARK = 'mcslime:ss_cave_rock', 'mcslime:ember_clay_red', L + 'dark_brick'
STAIRS, SLAB, ROUND = L + 'sky_smooth_stairs', L + 'sky_smooth_slab', L + 'sky_round_corner'
FULL.update({CAVE, RED, DARK})
LO, HI = np.array((203, 83, 52)), np.array((274, 151, 123))                    # the box all of it stands in
MID = 87.5                                                                     # the room is the same on both sides of this z
GALLERY, PIT, HALL, POOL, OUT = 96, 90, 95, 88, 101                            # where one's feet are; POOL: the top of the lava
CORNICE = 110
FALL = (249.5, 73.5)                                                          # where the great fall comes down in the north

X, Y, Z = np.meshgrid(*(np.arange(a, b) + .5 for a, b in zip(LO, HI)), indexing='ij')
SIDE = np.abs(Z - MID)
drum = np.hypot(X - 242.5, Z - MID)                                            # from the middle of the half circle


def room():
    """what is open, and the shell around it"""
    low = np.where(X < 242.5, drum < 27, True) & (SIDE < 23.5) & (X < 260) & (Y > 84) & (Y < 116)
    bay = (X > 212) & (X < 222) & (SIDE < 8.5) & (Y > GALLERY - 1) & (Y < 116)
    hall = (X > 259) & (X < 267) & (SIDE < 13.5) & (Y > HALL) & (Y < 109)
    high = (((X - 240) / 35) ** 2 + ((Y - 116) / 31) ** 2 + ((Z - MID) / 29.5) ** 2 < 1) & (Y > 114) & (X > 212) & (X < 264)
    air = low | bay | hall | high
    shell = nd.binary_dilation(air, nd.generate_binary_structure(3, 3), iterations=2) & ~air
    stone = (Y < 116) | (X > 263) | ((X < 212) & (np.hypot(Y - 115, Z - MID) < 18))
    return air, shell, stone


def fill(mask, state):
    for i, j, k in np.argwhere(mask):
        G[int(i + LO[0]), int(j + LO[1]), int(k + LO[2])] = state


def clear(mask):
    for i, j, k in np.argwhere(mask):
        G.pop((int(i + LO[0]), int(j + LO[1]), int(k + LO[2])), None)


def facets(top):
    """the red rocks as SR2 has them: big stones with flat slanting faces, one face to every patch of about 5 x 5"""
    rng = np.random.default_rng(7)
    a, b = np.meshgrid(np.arange(top.shape[0]), np.arange(top.shape[1]), indexing='ij')
    seeds = np.array([(i + rng.uniform(0, 5), k + rng.uniform(0, 5)) for i in range(0, top.shape[0], 5) for k in range(0, top.shape[1], 5)])
    near = np.hypot(a[..., None] - seeds[:, 0], b[..., None] - seeds[:, 1]).argmin(-1)
    out = np.zeros(top.shape)
    for n in range(len(seeds)):
        here = (near == n) & (top > 0)
        if here.sum() < 6:
            continue
        A = np.c_[a[here], b[here], np.ones(here.sum())]
        face = np.linalg.lstsq(A, top[here], rcond=None)[0]
        out[here] = np.round((A @ face).clip(*np.percentile(top[here], (10, 90))))
    # the hollow the lava falls into, with its way out to the pool
    x, z = a + 200.5, b + 50.5
    d = np.hypot(x - FALL[0], z - FALL[1])
    out[d < 4.6] = out[d < 4.6].clip(98, 100)
    out[d < 3.2] = 96
    way = (np.abs(x - FALL[0]) < 1.1) & (z > FALL[1]) & (d < 6)
    out[way] = np.minimum(out[way], 96)
    return out


def ground(air):
    """the top of the floor in each column: gallery, pit, flights, the lava's bed and the red rocks"""
    x, z = X[:, 0, :], Z[:, 0, :]
    side = np.abs(z - MID)
    top = np.full(x.shape, float(GALLERY))
    kind = np.full(x.shape, 'p', object)                                       # p paving, l lava, r rock, s flight
    pit = np.hypot(x - 238.5, z - MID)
    top[pit < 11.5] = PIT
    # the flights: from the gallery at the pit's north and south, round its east side, down to the pit's floor
    r = np.hypot(x - 239, z - MID)
    turn = np.degrees(np.arctan2(x - 239, side))                               # 0 at the north (south) end, 90 due east
    way = (r > 8) & (r < 12.6) & (turn > 0) & (turn < 68)
    top[way] = np.round((GALLERY - (turn[way] - 5).clip(0, 60) / 60 * (GALLERY - PIT)) * 2) / 2
    rail = (r >= 12.6) & (r < 13.7) & (turn > 0) & (turn < 68) & (x > 239)                # the wall on the flights' outer side
    kind[way] = 's'
    east = (x > 239) & (r >= 12.6) & (x < 259) | (x > 247) & (x < 259) & ~way
    top[east], kind[east] = POOL, 'l'
    d = np.load(os.path.join(kit.HERE, 'lava_main_room_rocks.npz'))
    rocks = facets(d['top'].astype(float))[LO[0] - int(d['x0']):, LO[2] - int(d['z0']):][:x.shape[0], :x.shape[1]].astype(float)
    red = east & (rocks > POOL) & ((side > 8) | (rocks > 90) & (side > 6))
    top[red], kind[red] = rocks[red], 'r'
    top[rail] = np.round((GALLERY + 1 - (turn[rail] - 5).clip(0, 60) / 60 * (GALLERY - PIT)) * 2) / 2
    kind[rail] = 'w'
    ledge = east & ~rail & ~red & (side > 13.7) & (x < 248)                    # the gallery goes on beside the flights' heads
    top[ledge], kind[ledge] = GALLERY, 'p'
    # broken slabs lie from the pit's edge to the wall under the hall
    slab = east & ~rail & (side < 2.6) & ((np.floor(x) != 253) | (z > MID))
    top[slab], kind[slab] = POOL + 1, 'b'
    return top, kind, x, z


def floors(air, top, kind):
    lava = set()
    for i, k in np.argwhere(air[:, int(98 - LO[1]), :]):
        x, z = int(i + LO[0]), int(k + LO[2])
        if x >= 259:
            continue
        t, what = top[i, k], kind[i, k]
        for y in range(LO[1], int(math.floor(t))):
            last = y == int(math.floor(t)) - 1
            G[x, y, z] = {'r': RED, 'l': DARK, 'b': PAVING, 'w': SMOOTH}.get(what, (SMOOTH if what == 's' else PAVING) if last else COURSING)
        if what in 'sw' and t % 1:
            G[x, int(math.floor(t)), z] = SLAB + '[type=bottom]'
        if what == 'l':
            G.pop((x, POOL - 1, z))
            lava.add((x, POOL - 1, z))
    return lava


def round_shaft(mid, r, y0, y1, state=SMOOTH):
    for y in range(y0, y1):
        kit.rounded(disc(mid, r), y, state, ROUND)


def pillars():
    for x, z in ((234.5, 63.5), (234.5, 111.5), (220.5, 77.5), (220.5, 97.5)):
        round_shaft((x, z), 2.2, GALLERY, CORNICE)
        for y0, y1, r in ((GALLERY, GALLERY + 1, 3.3), (GALLERY + 1, GALLERY + 2, 2.8), (CORNICE - 3, CORNICE - 1, 2.8), (CORNICE - 1, CORNICE, 3.3)):
            round_shaft((x, z), r, y0, y1, COURSING if r > 3 else SMOOTH)
    for z in (75, 82, 92, 99):
        round_shaft((262.5, z + .5), 1.2, HALL, 109)
        for y0, y1 in ((HALL, HALL + 2), (107, 109)):
            round_shaft((262.5, z + .5), 1.9, y0, y1, COURSING)


def ends():
    """the slender pillars the ledge ends on"""
    round_shaft((245.5, 109.5), 1.5, GALLERY, CORNICE)                            # in the north it runs into the rocks


def cornice(air):
    """the ledge on the great pillars, all around the gallery but for the bay at the west end"""
    deep = np.where(X < 242.5, drum > 22.8, SIDE > 19.5) & (X < np.where(Z < MID, 251, 246))
    ring = air & deep & (Y > CORNICE) & (Y < 114) & ~((X < 224) & (SIDE < 8))
    fill(ring, SMOOTH)
    fill(ring & ((Y > 113) | (Y < CORNICE + 1)), COURSING)
    face = air & np.where(X < 242.5, drum > 22, SIDE > 18.7) & (X < np.where(Z < MID, 251, 246)) & (Y > 113) & (Y < 114) & ~((X < 224) & (SIDE < 8))
    fill(face, COURSING)
    fill(air & (X > 259) & (X < 264) & (SIDE < 13.5) & (Y > 107), SMOOTH)


def ribs(air):
    """labyBlock_Arch_B_03: two stone ribs under the dome"""
    r = np.hypot(Y - 114, SIDE)
    for x0, x1 in ((233, 237), (255, 259)):
        fill(air & (X > x0) & (X < x1) & (r > 26.2) & (Y > 113), SMOOTH)
        fill(air & (X > x0 + 1) & (X < x1 - 1) & (r > 25.2) & (r <= 26.2) & (Y > 113), COURSING)


def west():
    """the way out: steps, the great ring around it, the ledge the head stands on, and the lava that runs down over the ring"""
    ring = np.hypot(Y - 102.5, SIDE)
    fill((X > 211) & (X < 218) & (SIDE < 5) & (Y > 95) & (Y < OUT), PAVING)
    fill((X > 211) & (X < 218) & (ring < 7.1) & (Y > OUT), SMOOTH)
    fill((X > 211) & (X < 218) & (ring < 7.1) & (SIDE > 3.9) & (Y > 95) & (Y < OUT), SMOOTH)
    clear((X > 213) & (X < 219) & (ring < 5) & (Y > OUT))
    clear((X > LO[0]) & (X < 214) & (ring < 5) & (Y > OUT))                           # the tunnel behind is as wide
    for n, x in enumerate(range(222, 217, -1)):
        for z in range(85, 90):
            for y in range(GALLERY, GALLERY + n):
                G[x, y, z] = COURSING
            G[x, GALLERY + n, z] = STAIRS + '[facing=west,half=bottom]'
        for z in (84, 90):
            for y in range(GALLERY, GALLERY + n + 1):
                G[x, y, z] = COURSING
    kit.ring(11, (218, 102, 87), 'east')                                          # the mod's round frame makes the opening truly round
    # a basin on each side of the ring takes the lava up
    for z0, z1 in ((79, 81), (94, 96)):
        for x in range(212, 218):
            for z in range(z0, z1):
                G.pop((x, GALLERY - 1, z), None)
                G[x, GALLERY - 2, z] = DARK
    for z0, z1 in ((78, 82), (93, 97)):
        for z in range(z0, z1):
            G[218, GALLERY, z] = COURSING


def hall(air):
    """the wall behind the pillars with its three doors, and the round arch in the wall above"""
    wall = (X > 267) & (X < 270) & (SIDE < 15.5) & (Y > HALL - 1) & (Y < 111)
    fill(wall, SMOOTH)
    fill(wall & (X < 268) & ((Y < HALL + 1) | (Y > 108)), COURSING)
    clear((X > 266) & (X < 271) & (Z > 84) & (Z < 89) & (Y > HALL) & (Y < HALL + 5))
    for z in (78, 96):
        clear((X > 266) & (X < 269) & (np.abs(Z - z - .5) < 1.6) & (Y > HALL) & (Y < HALL + 5))
        fill((X > 268) & (X < 270) & (np.abs(Z - z - .5) < 1.6) & (Y > HALL) & (Y < HALL + 5), DARK)
    fill((X > 259) & (X < 271) & (SIDE < 13.5) & (Y > HALL - 1) & (Y < HALL), PAVING)
    r = np.hypot(Y - 114, SIDE)
    fill((X > 264) & (X < 269) & (r < 11) & (Y > 113), COURSING)
    clear((X > 263) & (X < 267) & (r < 9.5) & (Y > 114))
    fill((X > 263) & (X < 264) & (SIDE < 24) & (Y > 109) & (Y < 110), COURSING)
    fill((X > 262) & (X < 264) & (SIDE < 24) & (Y > 113) & (Y < 114), COURSING)
    fill((X > 262) & (X < 264) & (r >= 9.5) & (r < 11) & (Y > 114), COURSING)
    fill((X > 265) & (X < 267) & (r >= 7.5) & (r < 9.5) & (Y > 114), SMOOTH)
    for z in (77, 82, 87, 92, 97):                                              # the low arches over the lava
        clear((X > 259) & (X < 260) & (np.abs(Z - z - .5) < 1.6) & (Y > POOL - 1) & (Y < POOL + 3 + (np.abs(Z - z - .5) < .6)))
        fill((X > 260) & (X < 261) & (np.abs(Z - z - .5) < 1.6) & (Y > POOL - 1) & (Y < POOL + 4), DARK)


def tunnels():
    """the two ways into the lower tunnels, in the north wall behind the rocks"""
    clear((X > 242) & (X < 247) & (Y > 98) & (Y < 103) & (Z > 58) & (Z < 66))
    fill((X > 242) & (X < 247) & (Y > 97) & (Y < 98) & (Z > 58) & (Z < 66), PAVING)


def falls(lava, top):
    """where the lava comes in: over the two ledge basins, down the north rocks, down the south rocks, and out under the head"""
    solid = lambda p: p in G
    spring = set()
    for mid, r in ((FALL, 1.6), ((216.5, 70.5), 1.5), ((216.5, 104.5), 1.5)):
        for x, z in disc(mid, r):
            y = 120
            while (x, y, z) not in G and y < 150:
                y += 1
            G.pop((x, y, z), None)
            spring.add((x, y, z))
            for q in ((x, y + 1, z), (x + 1, y, z), (x - 1, y, z), (x, y, z + 1), (x, y, z - 1)):
                if q not in G and q not in spring and (q[0] - mid[0] + .5) ** 2 + (q[2] - mid[1] + .5) ** 2 > (r - .6) ** 2:
                    G[q] = CAVE
    for x in range(238, 253):                                                   # the south rocks reach up to where the lava comes over them
        off = max(243 - x, x - 247, 0)
        for z in range(107, 111):
            for y in range(95, 116 - 3 * off + (z - 108) - (x * 7 + z) % 3 * (off > 0)):
                if (x, y, z) not in G:
                    G[x, y, z] = RED
        if not off:
            G[x, 115, 108] = RED
            for y in (114, 115):
                G.pop((x, y, 107), None)
            spring.add((x, 114, 107))
    for z in range(86, 89):
        spring.add((212, 110, z))                                              # it comes out from under the head
    spring |= {(214, 111, 87), (214, 112, 87)}                                 # and out of its mouth
    # basins on the ledge
    for z in (70.5, 104.5):
        for x, zz in disc((216.5, z), 4.4):
            for y in (114, 115):
                if (x, y, zz) not in G and x > 211:
                    G[x, y, zz] = COURSING
            if math.hypot(x + .5 - 216.5, zz + .5 - z) < 3.2:
                G.pop((x, 115, zz), None)
                spring.add((x, 115, zz))
    # what is a full block holds lava up; everything else stands out of its way
    spring |= lava
    held = {p for p, s in G.items()}
    run = lava_flow.settle(held, spring, low=LO[1])
    for p, lv in run.items():
        G[p] = f'minecraft:lava[level={lv}]'
    out = [p for p in run if any(not LO[i] <= p[i] < HI[i] for i in range(3)) or p[1] <= LO[1]]
    print('lava cells', len(run), 'springs', len(spring), 'run out of the building', len(out), out[:5])
    return run


def walk():
    """how far one gets on foot (a jump of one block up, any way down that is not lava)"""
    foot = lambda p: 'lava' not in G.get(p, '') and p not in G
    high = lambda p: .5 if 'slab' in G.get(p, '') or 'stairs' in G.get(p, '') else 0
    stand = lambda x, y, z: G.get((x, y - 1, z), 'lava').find('lava') < 0 and (foot((x, y, z)) or high((x, y, z))) and foot((x, y + 1, z))
    def reach(start):
        seen, todo = {start}, [start]
        while todo:
            x, y, z = todo.pop()
            for a, b in kit.FLAT:
                for up in (1, 0, -1, -2, -3, -4, -5, -6):
                    q = (x + a, y + up, z + b)
                    if stand(*q) and (up < 1 or foot((x, y + 2, z))) and all(foot((q[0], h, q[2])) for h in range(q[1] + 1, y + 2)):
                        if q not in seen:
                            seen.add(q)
                            todo.append(q)
                        break
        return seen
    a = reach((265, HALL, 87))
    for name, p in (('pit', (234, PIT, 87)), ('gallery', (228, GALLERY, 100)), ('way out', (213, OUT, 87))):
        print('on foot from the hall to the', name, p in a, '| back to the hall', (265, HALL, 87) in reach(p))


def main():
    air, shell, stone = room()
    fill(shell & ~stone, CAVE)
    fill(shell & stone, SMOOTH)
    fill(shell & stone & (Y < GALLERY + 1), COURSING)
    top, kind, _, _ = ground(air)
    lava = floors(air, top, kind)
    fill((X > 259) & (X < 260) & (SIDE < 23.5) & (Y < HALL), COURSING)
    fill((X > 259) & (X < 267) & (SIDE > 13.5) & (SIDE < 23.5) & (Y < 114), SMOOTH)
    cornice(air)
    ribs(air)
    hall(air)
    pillars()
    ends()
    west()
    tunnels()
    # what the building beside this one already has stays its own
    mine = [p for p in G if p[0] > 270]
    for p in mine:
        del G[p]
    run = falls(lava, top)
    kit.no_pits()
    dry = {p for p, v in G.items() if 'minecraft:lava' not in v}
    again = lava_flow.settle(dry, {p for p, v in run.items() if v == 0}, low=LO[1])
    print('lava the same after the pits are filled:', again == run)
    G[210, 110, 87] = 'mcslime:ruin_slime_statue_laughing[pose=floor,rotation=12]{id:mcslime:ruin_slime_statue,Scale:9.5,Tilt:22}'      # SR2's width and lean; half of it in the wall
    walk()
    mechs = {'note': '空殼（外形）。西出口、東門、兩個北側隧道口的位置見 openings；雕像、花窗、銅邊、植物、鋼管還沒放。',
             'openings': {'east': [270, HALL, 86], 'west': [211, OUT, 87], 'tunnel_a': [244, 98, 62]}}
    kit.write(NAME, mechs)
    print('blocks', len(G), 'springs', len(run))


main()
