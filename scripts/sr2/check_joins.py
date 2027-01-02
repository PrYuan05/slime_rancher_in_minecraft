"""Checks where the rebuilt SR2 buildings (sr2_bld/*.nbt) meet: all of them in one world, one joint after the other.

  walk    can one get through each joint, there and back: on foot, by a jump, or with the jetpack (12 blocks over the
          take-off, sideways as far as one likes), how much climb it takes; the long ways between the zones, leg by leg;
          what can be reached from the two entrances and what has no way back; pits and pools one cannot leave without a
          jetpack; tunnel mouths that end in the open and that no joint knows of
  doors   every door: what opens it, is that near enough, can it be reached while the door is shut, does the door close
          the way at all; what is not placed yet comes in a list of its own
  seams   within 3 blocks of where two buildings meet: slits, pipes and copper bands cut off, blocks in the air, steps,
          a sudden other material, cells both buildings claim
  sight   from both sides of each joint: rays that leave a roofed way within 3 blocks of the seam, and what they see there

Each line ends up as 通過 (fine), 有問題 (wrong) or 看不出來 (this check cannot tell - never counted as fine).
Nothing is changed: no structure file, no map. The world is put together in the order the buildings are laid down (a later
one wins), the moving parts in the place they have once everything is solved.

Run: python -X utf8 -I scripts/sr2/check_joins.py [walk|doors|seams|sight|all] [--only=<word in a joint's name>] [--json=<file>]
     `all` (or nothing) runs the four side by side. A part takes up to a minute; the merged world is kept in the temp folder
     and made again when a file changes. Exit code 1 when something is wrong.
"""
import sys, os, re, json, time, glob, gzip, struct, heapq, hashlib, tempfile, subprocess, collections
from concurrent.futures import ProcessPoolExecutor
import numpy as np
from scipy import ndimage
from scipy.sparse import csr_matrix
from scipy.sparse.csgraph import connected_components, breadth_first_order
from scipy.spatial import cKDTree
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import check_building
from check_joins_table import JOINTS, ROUTES, ONE_WAY, DOORS, GEYSERS, STARTS, TEMPORARY, NO_GAP, LOOKED

BLD = check_building.BLD
MAP = os.path.join(HERE, '../../src/main/resources/data/mcslime/labyrinth/map.json')
BASE = os.path.join(HERE, '../../src/main/resources/data/mcslime/labyrinth/base.bin')
CLIMB = 12                                                          # JetpackClimb.BASE_CLIMB
RESCUE = 24                                                         # CloudSeaSafetyHandler.RESCUE_TRIGGER_Y: who falls this low is taken back up
OK, BAD, DIM = '通過', '有問題', '看不出來'
AIR, FULL, LOW, TALL, WATER, LAVA, SOFT, VINE, DOOR, CLEAR, THIN = range(11)  # CLEAR: as hard as FULL, but one sees through it; THIN: hard, but only a strip of it
HARD = np.array([c in (FULL, LOW, TALL, CLEAR) for c in range(11)])
OPAQUE = np.array([c in (FULL, LOW, TALL) for c in range(11)])
DOOR_BLOCKS = re.compile(r'labyrinth_(copper_gate|bronze_door|tower_gem_door|round_door)|waterworks_gate|ss_rift_seal')
THROUGH = re.compile(r'tuft|ivy$|short_grass|tall_grass|blue_grass|broad_grass|bud_grass|violet_grass|labyrinth_ruby_grass|poppy|_flower|daisy|petals'
                     r'|anemone|labyrinth_coral$|coral_fan|finger_coral|seaweed|kelp|seagrass|curl_plant|lava_plant|pebbles|crop|sign$|wisteria'
                     r'|chain|pendant|lamp|lantern$|^light$|light_source|labyrinth_sound|_stream|prism_curtain|moon_ring|gear_ring|lining|copper_trim'
                     r'|medallion|symbol_plate|slime_face|brass_ring|brass_band|floor_button|portal_switch|beam_door|water_gate|water_disc|fungus|glow_vine|_kelp|crack$|moondew|pipe_support|tower_gem_(twin|sloomber|shadow)')
STRIPS = re.compile(r'lining|copper_trim|medallion|symbol_plate|slime_face|brass_ring|brass_band|gear_ring|moon_ring|curl_plant|lamp$')
SEE_THROUGH = re.compile(r'glass|_grate|gate|pane|window|barrier|ice$')
LOOSE = re.compile(r'leaves|canopy|cypress_tree|umbrella_tree|redwood_tree|violet_boulder|pot$|planter')     # stands before a wall, is none
GROUP = (('木葉', r'leaves|canopy|shrub|moss|grass_block'), ('銅', r'copper|bronze|brass|steel'), ('玻璃', r'glass|pane|window'))


# ------------------------------------------------------------------ the world

def kind_of(state):
    name = state.split('[')[0].split(':')[1]
    if name == 'water':
        return WATER
    if name == 'lava':
        return LAVA
    if name == 'vine':
        return VINE
    if name == 'air':
        return AIR
    if DOOR_BLOCKS.match(name):
        return DOOR if 'gate=open' not in state else AIR
    solid = filled(name, state)
    if solid is not None:                                           # a part of copper, stone or glass that fills some of its cell
        mid = solid[:, 1:3, 1:3].any((1, 2))                        # does it stand where a body goes, and up to where
        up = solid.any(0)                                           # a body is 0.6 wide: three of the four strips have to be free
        if not mid.any() and not all(up[i:i + 3, j:j + 3].any() for i in (0, 1) for j in (0, 1)):
            return THIN
        if not mid[2:].any():
            return LOW
        return FULL if solid.sum() >= 32 and 'glass' not in state else CLEAR
    if THROUGH.search(name):
        return THIN if STRIPS.search(name) else SOFT
    if name.endswith('_slab') and 'type=bottom' in state or 'lily' in name:
        return LOW
    if name.endswith('_wall'):
        return TALL
    return CLEAR if SEE_THROUGH.search(name) else FULL


JAVA = os.path.join(HERE, '..', '..', 'src', 'main', 'java', 'com', 'pryuan', 'mcslime')
SHAPES = {}


def filled(name, state):
    """[y, z, x] of the 4 px cubes that a part of the three blocks with thousands of shapes fills, from the tables the game itself reads"""
    if name not in ('labyrinth_copper_trim', 'labyrinth_waterworks_lining', 'labyrinth_round_lining'):
        return None
    if not SHAPES:
        text = lambda n: open(os.path.join(JAVA, 'block', n + '.java'), encoding='utf8').read()
        SHAPES['labyrinth_copper_trim'] = ''.join(re.findall(r'"([0-9a-f]+)"', text('LabyrinthCopperTrimData')))
        SHAPES['labyrinth_waterworks_lining'] = re.sub(r'\s', '', ''.join(re.findall(r'"([0-9a-f]+)"', text('LabyrinthWaterworksLiningData'))))
        t = text('LabyrinthRoundLiningData')
        number = lambda v: [int(n) for n in re.findall(r'-?\d+', v)]
        SHAPES['labyrinth_round_lining'] = (np.array(number(t.split('SECTIONS = ')[1].split(';')[0])).reshape(-1, 5), np.array(number(t.split('PARTS = ')[1].split(';')[0])).reshape(-1, 4))
    part = int(re.search(r'part=(\d+)', state)[1])
    bits = lambda v: np.array([int(v, 16) >> i & 1 for i in range(64)], bool).reshape(4, 4, 4)
    if name == 'labyrinth_copper_trim':
        return bits(SHAPES[name][part * 16:part * 16 + 16])         # x + 4 z + 16 y
    if name == 'labyrinth_waterworks_lining':
        return bits(SHAPES[name][part * 17:part * 17 + 16]).transpose(1, 0, 2)  # x + 4 y + 16 z
    sections, parts = SHAPES[name]
    (k, along, a, u), c = parts[part], np.arange(4) * 4 + 2
    r, am, um, what, thick = sections[k]
    out = np.zeros((4, 4, 4), bool)
    if what >= 5:
        out[:4 if what == 5 else max(int(u) // 4, 0)] = True
        return out
    across = c + a * 16 - am
    if what == 4:                                                   # one level of a dome: what lies over it
        up = c[::-1] + u * 16 - um                                  # by z
        low = np.sqrt(np.maximum(0, r * r - across[None] ** 2 - up[:, None] ** 2)) - thick
        return c[:, None, None] >= low[None]
    up = c + u * 16 - um
    flat = (across[None] ** 2 + up[:, None] ** 2 >= r * r) != (what == 3)   # [up, across]
    if along == 1:
        return np.repeat(flat[:, :, None], 4, 2)
    return np.repeat(flat[::-1][None], 4, 0) if along == 2 else np.repeat(flat[:, None], 4, 1)


NOT_LAID = re.compile(r'^dress_|_lift_|_after$|^terr_pillars$|_platform$|beam_door$|^terr_(hunter|angler)_door$|^terr_gold_pillar$|^terr_(pool|ceiling)_emitter$|^core_road_bell$')
FIRST = ['terr_gold', 'terr_secrets']
NEXT = ('tower_a tower_b tower_c tower_d tower_e lower_courtyard_a sky_broken_tower sky_mid_courtyard sky_lower_courtyard_b sky_right_pathway '
        'sky_lava_exit dream_maze dream_pathway dream_lost_lighthouse').split()
LAST = ('dream_vista_hills dream_vista_gate dream_vista_bridge dream_vista_mills dream_vista_windfarm core_road core_road_scenery '
        'core_road_bridge1 core_road_bridge2 core_hall core_hall_core ww_court_mills ww_court_route').split()
# (the building that holds the part, file, low corner, moved by, take these cells away first): where a part stands once it has moved
MOVED = [('dream_pathway', 'dream_pathway_lift_lowered', (-101, 113, -39), (0, 0, 0)), ('dream_gate', 'dream_gate_lift_lowered', (-94, 135, -64), (0, 0, 0)),
         ('dream_lighthouse_gate', 'dream_lighthouse_gate_lift_lowered', (-224, 149, -114), (0, 0, 0)),
         ('dream_central_tower', 'dream_central_tower_lift_lowered', (-122, 159, -151), (0, 0, 0)),
         ('sky_puzzle_tower', 'sky_puzzle_tower_lift_lowered', (111, 115, -11), (0, 0, 0)),
         ('terr_gold_pillar', 'terr_gold_pillar', (381, 143, -14), (0, -40, 0)), ('ww_tower_platform', 'ww_tower_platform', (-6, 107, 277), (0, 0, 0))]


def files():
    """The buildings in the order they are laid down."""
    names = sorted(os.path.basename(f)[:-4] for f in glob.glob(os.path.join(BLD, '*.nbt')))
    names = [n for n in names if not NOT_LAID.search(n)]
    lava = sorted((n for n in names if n.startswith('lava_')), key=lambda n: -os.path.getsize(os.path.join(BLD, n + '.nbt')))
    own = [n for n in names if n not in FIRST + NEXT + LAST + lava]
    return [n for n in FIRST + lava + NEXT + own + LAST if n in names]


def read_one(job):
    name, file, low, by = job
    path = os.path.join(BLD, file + '.nbt')
    if low is None:
        low = check_building.origin_of(path if file != 'core_hall_core' else os.path.join(BLD, 'core_hall.nbt'))
    _, P, C, pal, _ = check_building.load(path)
    return name, (P + np.array(low) + np.array(by)).astype(np.int32), C.astype(np.int32), pal


def base_cells(filling=False):
    """(places, number of the block, blocks) of the mountains and shafts, or of their filling (the first block of the list), which nobody sees"""
    raw = gzip.decompress(open(BASE, 'rb').read())
    i, pal = 1, []
    for _ in range(raw[0]):
        n = int.from_bytes(raw[i:i + 2], 'big')
        pal.append(raw[i + 2:i + 2 + n].decode()), (i := i + 2 + n)
    n, i, out = int.from_bytes(raw[i:i + 4], 'big'), i + 4, []
    for _ in range(n):
        cx, cz, k = struct.unpack_from('>hhi', raw, i)
        r = np.frombuffer(raw, '>u4', k, i + 8).astype(np.int64)
        i += 8 + 4 * k
        r = r[(r >> 24 > 0) != filling]
        high = r >> 16 & 255
        y = np.repeat(r >> 8 & 255, high) + np.arange(high.sum()) - np.repeat(np.cumsum(high) - high, high)
        out.append(np.stack([np.repeat((cx << 4) + (r & 15), high), y, np.repeat((cz << 4) + (r >> 4 & 15), high), np.repeat(r >> 24, high)], 1))
    out = np.concatenate(out).astype(np.int32)
    return out[:, :3], out[:, 3], pal


def pack(P):
    return ((P[:, 1].astype(np.int64) - Y0) * 4096 + (P[:, 2] - Z0)) * 4096 + (P[:, 0] - X0)


X0, Y0, Z0 = -700, 0, -720                                          # the corner keys count from


class World:
    """Every block there is: `key` sorted, with its state, kind and building; `lost` holds the cells another building has too."""

    def __init__(self, dress=True, base=True):
        """dress: with the outer walls of outer_dress.py, as part of the buildings they stand before; base: with the mountains and shafts
        of outer_base.py, as a building of its own, 'base' (without their insides, which nobody sees)"""
        names = files()
        lifts = {}
        for n in {m[1].split('_lift_')[0] for m in MOVED if '_lift_' in m[1]}:
            lifts[n] = json.load(open(os.path.join(HERE, 'dream_lifts.json'), encoding='utf8'))['lifts'][n]
        jobs = [(n, n, None, (0, 0, 0)) for n in names] + [m for m in MOVED]
        if dress:
            at = {b['name']: b['at'] for b in json.load(open(MAP, encoding='utf-8'))['buildings']}
            jobs += [(n[6:], n, tuple(at[n]), (0, 0, 0)) for n in sorted(at) if n.startswith('dress_')]
        stamp = hashlib.md5(json.dumps([['how it is kept', 2]] + [[j[1], os.stat(os.path.join(BLD, j[1] + '.nbt')).st_mtime_ns, j[2], j[3]] for j in jobs] + ([os.stat(BASE).st_mtime_ns] if base and os.path.exists(BASE) else [])).encode()).hexdigest()
        self.names = names + [m[0] for m in MOVED if m[0] not in names] + ['base']
        keep = os.path.join(tempfile.gettempdir(), 'mcslime_check_joins%s.npz' % (('' if dress else '_bare') + ('' if base else '_hung')))
        try:
            d = np.load(keep)
            fresh = str(d['stamp']) == stamp
        except Exception:
            fresh = False
        if not fresh:
            with ProcessPoolExecutor(min(10, os.cpu_count() or 4)) as pool:
                got = list(pool.map(read_one, jobs, chunksize=4))
            states, key, sid, own, rank = {}, [], [], [], []
            for r, (n, P, C, pal) in enumerate(got):
                j = jobs[r]
                if '_lift_' in j[1]:                                # clear the whole box first
                    low, size = j[2], lifts[j[1].split('_lift_')[0]]['size']
                    box = np.stack(np.meshgrid(*[np.arange(s) for s in size], indexing='ij'), -1).reshape(-1, 3) + np.array(low)
                    key.append(pack(box)), sid.append(np.full(len(box), states.setdefault('minecraft:air', len(states))))
                    own.append(np.full(len(box), self.names.index(n))), rank.append(np.full(len(box), r * 2))
                t = np.array([states.setdefault(p, len(states)) for p in pal])
                key.append(pack(P)), sid.append(t[C]), own.append(np.full(len(P), self.names.index(n))), rank.append(np.full(len(P), r * 2 + 1))
            if base and os.path.exists(BASE):
                P, C, pal = base_cells()
                t = np.array([states.setdefault(p, len(states)) for p in pal])
                key.append(pack(P)), sid.append(t[C]), own.append(np.full(len(P), self.names.index('base'))), rank.append(np.full(len(P), -1))
            key, sid, own, rank = (np.concatenate(v) for v in (key, sid, own, rank))
            order = np.lexsort((rank, key))
            key, sid, own, rank = key[order], sid[order], own[order], rank[order]
            last = np.r_[key[1:] != key[:-1], True]
            same = ~last & np.r_[own[1:] != own[:-1], False]         # covered by another building's block
            lost = np.stack([key[same], own[same], own[np.r_[False, same[:-1]]], sid[same] != sid[np.r_[False, same[:-1]]]], 1)
            air = np.array([s == 'minecraft:air' for s in states])
            last &= ~air[sid]
            d = dict(stamp=np.array(stamp), key=key[last], sid=sid[last].astype(np.int32), own=own[last].astype(np.uint8), lost=lost, states=np.array(list(states)))
            part = keep + '.%d.npz' % os.getpid()
            np.savez(part, **d)
            try:
                os.replace(part, keep)
            except OSError:                                         # another part is reading it
                os.remove(part)
        self.key, self.sid, self.own, self.lost, self.states = (d[k] for k in ('key', 'sid', 'own', 'lost', 'states'))
        self.kinds = np.array([kind_of(s) for s in self.states], np.uint8)
        self.short = np.array([re.sub(r'^\w+:(labyrinth_)?', '', s.split('[')[0]) for s in self.states])
        self.door_of = {}
        P = self.pos = np.stack([(self.key & 4095) + X0, (self.key >> 24) + Y0, (self.key >> 12 & 4095) + Z0], 1).astype(np.int32)
        self.box = {n: (P[self.own == i].min(0), P[self.own == i].max(0)) for i, n in enumerate(self.names) if (self.own == i).any()}

    def view(self, lo, hi, shut=(), roof=0):
        """(kind, building or 255, state) as [y, z, x] arrays from lo to hi; the cells of the doors in `shut` are closed, all others open."""
        lo, hi = np.array(lo), np.array(hi)
        a, b = np.searchsorted(self.key, [int(max(lo[1] - Y0, 0)) << 24, int(hi[1] + 1 - Y0) << 24])
        P = self.pos[a:b]
        m = (P[:, 0] >= lo[0]) & (P[:, 0] <= hi[0]) & (P[:, 2] >= lo[2]) & (P[:, 2] <= hi[2])
        size = (hi[1] - lo[1] + 1 + roof, hi[2] - lo[2] + 1, hi[0] - lo[0] + 1)
        kind, own, sid = np.zeros(size, np.uint8), np.full(size, 255, np.uint8), np.zeros(size, np.int32)
        q = P[m] - lo
        at = q[:, 1], q[:, 2], q[:, 0]
        kind[at], own[at], sid[at] = self.kind[a:b][m], self.own[a:b][m], self.sid[a:b][m]
        for _, p, lift in GEYSERS:                                  # a geyser's own block closes the shaft under it
            w = 2 if lift >= 22 else 1
            c = np.array([(p[0] + dx, p[1] - 1, p[2] + dz) for dx in range(-w, w + 1) for dz in range(-w, w + 1)]) - lo
            c = c[((c >= 0) & (c <= hi - lo)).all(1)]
            free = ~HARD[kind[c[:, 1], c[:, 2], c[:, 0]]]
            kind[c[free, 1], c[free, 2], c[free, 0]] = FULL
        for d in shut:
            c = DOORS_AT[d] - lo
            c = c[((c >= 0) & (c <= hi - lo)).all(1)]
            at = c[:, 1], c[:, 2], c[:, 0]
            free = ~HARD[kind[at]]
            kind[at[0][free], at[1][free], at[2][free]] = DOOR
        return kind, own, sid

    def tops(self):
        """[z, x]: how high the topmost hard block stands; `low` is its first x and z, 60 blocks outside the world"""
        if not hasattr(self, 'top'):
            m = HARD[self.kind]
            P = self.pos[m]
            self.low = self.pos[:, [0, 2]].min(0) - 60
            size = self.pos[:, [0, 2]].max(0) + 61 - self.low
            self.top = np.full((size[1], size[0]), -999, np.int32)
            np.maximum.at(self.top, (P[:, 2] - self.low[1], P[:, 0] - self.low[0]), P[:, 1])
        return self.top


DOORS_AT = {}                                                       # name -> its cells


def panes(world):
    """A thin plate along the side of its cell lets a body into the cell but not across it. Where there is open space on both sides
    of such a plate (a window, a lattice) it counts as a wall; the ones that lie on a wall stay open."""
    thin = np.flatnonzero(world.kinds == THIN)
    shut = np.zeros((len(world.states), 2), bool)                   # does it close the way along x, along z
    for i in thin:
        solid = filled(str(world.states[i]).split('[')[0].split(':')[1], str(world.states[i]))
        if solid is not None:
            up = solid[1:].any(0)                                   # [z, x] above the first 4 px, which one steps over
            shut[i] = [all(up[j:j + 3].any() for j in (0, 1)), all(up[:, j:j + 3].any() for j in (0, 1))]
    hard = HARD[world.kind]
    wall = np.zeros(len(world.kind), bool)
    for k, d in ((0, (1, 0, 0)), (1, (0, 0, 1))):
        c = np.flatnonzero(shut[world.sid, k] & (world.kind == THIN))
        free = np.ones(len(c), bool)
        for side in (1, -1):
            key = pack(world.pos[c] + np.array(d) * side)
            n = np.minimum(np.searchsorted(world.key, key), len(world.key) - 1)
            free &= ~((world.key[n] == key) & hard[n])
        wall[c[free]] = True
    world.kind[wall] = CLEAR
    return int(wall.sum())


def told_cells(name, lo, hi):
    """the cells a building's file gives for the door that lies in this box"""
    m = json.load(open(os.path.join(BLD, name + '_mechs.json'), encoding='utf8')).get('mechs') or []
    for e in m.values() if isinstance(m, dict) else m:
        for k in ('closed_cells', 'cells_mod'):
            c = isinstance(e, dict) and re.search('門|牆|gate|door|wall', str(e.get('kind'))) and e.get(k)
            if c:
                c = np.array([q[:3] for q in c], int)
                if ((c >= lo - 2) & (c <= hi + 2)).all(1).mean() > .8:
                    return np.unique(c, axis=0)
    return []


def across(P, d):
    """how far each place lies in front of (+) or behind (-) a door at 45 degrees, and how far to its side"""
    lo, hi = np.array(d['box'][:3]), np.array(d['box'][3:])
    q = P - (lo + hi) / 2
    n = np.array(d['slant']) / 2 ** .5
    return q[:, 0] * n[0] + q[:, 2] * n[1], q[:, 0] * -n[1] + q[:, 2] * n[0]


def door_cells(world):
    """The cells each door of the table fills: the door blocks in the files where there are any, else every free cell of its box."""
    is_door = world.kinds[world.sid] == DOOR
    P = world.pos[is_door]
    for name, d in DOORS.items():
        if d['box'] is None:                                        # a gate that stands open in the file and has no block to shut it
            d['placed'], DOORS_AT[name] = False, np.zeros((0, 3), int)
            continue
        lo, hi = np.array(d['box'][:3]), np.array(d['box'][3:])
        mine = P[((P >= lo - 1) & (P <= hi + 1)).all(1)]
        d['placed'] = len(mine) > 0
        told = told_cells(d['of'], lo, hi) if not len(mine) else []
        if len(told):                                               # the file of the building has the list of its cells
            DOORS_AT[name] = told
            continue
        if 'slant' in d:                                            # across a corner: a plate at 45 degrees through the middle of the box
            box = np.stack(np.meshgrid(*[np.arange(a, b + 1) for a, b in zip(lo - [2, 0, 2], hi + [2, 1, 2])], indexing='ij'), -1).reshape(-1, 3)
            t, along = across(box, d)
            DOORS_AT[name] = box[(np.abs(t) <= 1.1) & (np.abs(along) <= 3)]
            continue
        if not len(mine):                                           # the table has its middle and size only: a cell more all round, in the door's plane
            grow = np.array([1, 0, 1])
            if max(hi[0] - lo[0], hi[2] - lo[2]) > min(hi[0] - lo[0], hi[2] - lo[2]) + 1:
                grow[0 if hi[0] - lo[0] < hi[2] - lo[2] else 2] = 0
            lo, hi = lo - grow, hi + grow + [0, 1, 0]
        box = np.stack(np.meshgrid(*[np.arange(a, b + 1) for a, b in zip(lo, hi)], indexing='ij'), -1).reshape(-1, 3)
        DOORS_AT[name] = np.unique(np.concatenate([mine, box]), axis=0)
    at = pack(np.concatenate(list(DOORS_AT.values())))
    at = at[np.isin(at, world.key[is_door])]                       # these blocks open; a door block that no door of the table has stays shut
    i = np.searchsorted(world.key, at)
    world.kind = np.where(world.kinds[world.sid] == DOOR, FULL, world.kinds[world.sid]).astype(np.uint8)
    world.kind[i] = AIR
    for t in TEMPORARY:                                             # walls that only stand there until the map is put together
        lo, hi = np.array(t['box'][:3]), np.array(t['box'][3:])
        m = ((world.pos >= lo) & (world.pos <= hi)).all(1) & (world.own == world.names.index(t['of']))
        m &= np.array([n == t['block'] for n in world.short])[world.sid]
        world.kind[m] = AIR
        t['cells'] = int(m.sum())
    panes(world)


# ------------------------------------------------------------------ getting about

class Space:
    """A box of the world one can walk and fly in. A place is where the feet are; the body is 1 x 1 x 2."""

    def __init__(self, kind, lo, door_id=None):
        self.lo = np.array(lo)                                      # x, y, z
        kind = np.pad(kind, ((1, 2), (1, 1), (1, 1)))
        self.off = self.lo - 1
        hard, self.kind = HARD[kind] | (kind == DOOR) if door_id is None else HARD[kind], kind
        if door_id is not None:
            door_id = np.pad(door_id, ((1, 2), (1, 1), (1, 1)))
        burn = kind == LAVA
        body = np.zeros(kind.shape, bool)
        body[:-1] = ~hard[:-1] & ~hard[1:] & ~burn[:-1] & ~burn[1:]
        body[0] = body[-2:] = body[:, 0] = body[:, -1] = body[:, :, 0] = body[:, :, -1] = False     # closed all round, the top too
        wet = (kind == WATER) | (kind == VINE)
        stand = np.zeros(kind.shape, bool)
        stand[1:] = hard[:-1]
        stand = body & (stand | wet)
        stand[:max(RESCUE + 1 - int(self.off[1]), 0)] = False
        self.body, self.stand, self.wet, self.hard, self.door_id = body, stand, wet & body, hard, door_id
        self.at = np.argwhere(stand)                                # y, z, x
        self.row = np.ravel_multi_index(self.at.T, kind.shape)      # sorted
        self.xyz = self.at[:, [2, 0, 1]] + self.off
        below = kind[self.at[:, 0] - 1, self.at[:, 1], self.at[:, 2]]
        self.h = 2 * self.at[:, 0] + np.where(self.wet[stand], 0, np.where(below == LOW, -1, np.where(below == TALL, 1, 0)))
        self._walk = self._fly = None

    def find(self, rows):
        i = np.searchsorted(self.row, rows)
        i[i == len(self.row)] = 0
        return np.where(self.row[i] == rows, i, -1) if len(self.row) else np.full(len(rows), -1)

    # -- on foot
    def steps(self):
        """(from, to) for every move on foot: a step up of one block, a fall of any height, a jump over one or two missing blocks"""
        if self._walk is not None:
            return self._walk
        body, stand, hard, h = self.body, self.stand, self.hard, self.h
        Y, Z, X = body.shape
        land = np.zeros(body.shape, np.int16)                       # the y one comes down on from here; 0 = nothing below
        for y in range(1, Y):
            land[y] = np.where(stand[y], y, np.where(body[y], land[y - 1], 0))
        y, z, x = self.at.T
        high = ~hard[np.minimum(y + 2, Y - 1), z, x]
        me = np.arange(len(y))
        src, dst = [], []

        def go(i, rows):
            j = self.find(rows)
            ok = j >= 0
            src.append(i[ok]), dst.append(j[ok])
        self.void = np.zeros(len(y), bool)
        for dz, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            clear = np.ones(len(y), bool)
            for k in (1, 2, 3):
                u, w = z + k * dz, x + k * dx
                inside = (u > 0) & (u < Z - 1) & (w > 0) & (w < X - 1)
                u, w = np.where(inside, u, 0), np.where(inside, w, 0)
                free = inside & clear & body[y, u, w]
                to = land[y, u, w]
                if k == 1:
                    self.void |= free & (to == 0)
                m = free & (to > 0)
                i = me[m]
                go(i, np.ravel_multi_index((to[m], u[m], w[m]), body.shape))
                m = inside & clear & high & stand[np.minimum(y + 1, Y - 1), u, w]
                i, rows = me[m], np.ravel_multi_index((y[m] + 1, u[m], w[m]), body.shape)
                j = self.find(rows)
                ok = (j >= 0) & (h[np.maximum(j, 0)] - h[i] <= 2)
                src.append(i[ok]), dst.append(j[ok])
                clear &= free & high & ~hard[np.minimum(y + 2, Y - 1), u, w] & ~stand[y, u, w]        # only over a gap
        m = self.wet[y, z, x]
        up = m & body[np.minimum(y + 1, Y - 1), z, x] & stand[np.minimum(y + 1, Y - 1), z, x]
        go(me[up], np.ravel_multi_index((y[up] + 1, z[up], x[up]), body.shape))
        dn = m & (land[y - 1, z, x] > 0)
        go(me[dn], np.ravel_multi_index((land[y[dn] - 1, z[dn], x[dn]].astype(int), z[dn], x[dn]), body.shape))
        src, dst = np.concatenate(src), np.concatenate(dst)
        self._walk = csr_matrix((np.ones(len(src), bool), (src, dst)), (len(y),) * 2)
        return self._walk

    def walk_from(self, starts):
        """bool per standing place: can one get there on foot from any of these"""
        got = np.zeros(len(self.row), bool)
        if not len(starts):
            return got
        g, n = self.steps(), len(self.row)
        hub = csr_matrix((np.ones(len(starts), bool), (np.zeros(len(starts), int), starts)), (1, n))
        from scipy.sparse import vstack, hstack
        g = vstack([hstack([g, csr_matrix((n, 1), dtype=bool)]), hstack([hub, csr_matrix((1, 1), dtype=bool)])]).tocsr()
        seen = breadth_first_order(g, n, return_predecessors=False)
        got[seen[seen < n]] = True
        return got

    # -- with the jetpack
    def air(self):
        """The layers of open space: each connected patch at one height is a node, the ones over each other are linked"""
        if self._fly is not None:
            return self._fly
        body, stand = self.body, self.stand
        Y = len(body)
        count, edges, node_y, node_stand, node_door, self.node = 0, [], [], [], [], np.zeros(len(self.row), np.int32)
        before, first = None, np.searchsorted(self.at[:, 0], np.arange(Y + 1))
        self.layer = {}
        for y in range(Y):
            if not body[y].any():
                before = None
                continue
            if self.door_id is not None:
                d = np.maximum(self.door_id[y], self.door_id[y + 1]) if y + 1 < Y else self.door_id[y]
                is_door = d > 0
            else:
                is_door = None
            if is_door is not None and is_door.any():
                lab, n = ndimage.label(body[y] & ~is_door)
                more, k = ndimage.label(body[y] & is_door)
                lab = np.where(more > 0, more + n, lab)
                doors = np.r_[np.zeros(n, int), ndimage.maximum(d, more, np.arange(1, k + 1)).astype(int) if k else []].astype(int)
                for dz, dx in ((0, 1), (1, 0)):
                    a, b = lab[:lab.shape[0] - dz, :lab.shape[1] - dx], lab[dz:, dx:]
                    m = (a > 0) & (b > 0) & (a != b)
                    if m.any():
                        edges.append(np.unique(np.stack([a[m], b[m]], 1), axis=0) + count)
                n += k
            else:
                lab, n = ndimage.label(body[y])
                doors = np.zeros(n, int)
            lab = np.where(lab > 0, lab + count, 0)
            s, e = first[y], first[y + 1]
            mine = lab[self.at[s:e, 1], self.at[s:e, 2]]
            self.node[s:e] = mine
            on = np.zeros(n + 1, bool)
            on[mine - count] = True
            node_stand.append(on[1:]), node_door.append(doors), node_y.append(np.full(n, y))
            if before is not None:
                a, b = before.ravel(), lab.ravel()
                m = (a > 0) & (b > 0)
                code = a[m].astype(np.int64) << 32 | b[m]
                if len(code):
                    code = code[np.r_[True, code[1:] != code[:-1]]]
                    code = np.unique(code)
                    edges.append(np.stack([code >> 32, code & 0xffffffff], 1))
            before, count = lab, count + n
            if self.keep_layers:
                self.layer[y] = lab
        edges = np.concatenate(edges).astype(np.int64) if edges else np.zeros((0, 2), np.int64)
        edges -= 1
        self.node -= 1
        g = csr_matrix((np.ones(2 * len(edges), np.int8), (np.r_[edges[:, 0], edges[:, 1]], np.r_[edges[:, 1], edges[:, 0]])), (count, count))
        cat = lambda v, t: np.concatenate(v).astype(t) if v else np.zeros(0, t)
        self._fly = g.indptr.tolist(), g.indices.tolist(), cat(node_y, int).tolist(), cat(node_stand, bool).tolist(), cat(node_door, int).tolist()
        return self._fly

    keep_layers = False

    def fly_from(self, starts, climb=CLIMB, thrown=(), is_open=None, best=None, seeds=None):
        """{patch: the highest take-off one can have there}; `thrown` {patch: [(patch, take-off)]} are the geysers"""
        ptr, adj, ys, on, door = self.air()
        best = {} if best is None else best
        heap = []
        for n in {int(self.node[i]) for i in starts}:
            if best.get(n, -1) < ys[n]:
                best[n] = ys[n]
                heap.append((-ys[n], n))
        for n in seeds or ():
            if n in best:
                heap.append((-best[n], n))
        heapq.heapify(heap)
        thrown = thrown or {}
        while heap:
            t, c = heapq.heappop(heap)
            t = -t
            if best[c] > t:
                continue
            for n in adj[ptr[c]:ptr[c + 1]]:
                y = ys[n]
                if y > t + climb or door[n] and (is_open is None or not is_open[door[n]]):
                    continue
                u = y if on[n] and y > t else t
                if u > best.get(n, -1):
                    best[n] = u
                    heapq.heappush(heap, (-u, n))
            for n, u in thrown.get(c, ()):
                if u > best.get(n, -1):
                    best[n] = u
                    heapq.heappush(heap, (-u, n))
        return best

    def fly_back(self, goals, climb=CLIMB, thrown=None):
        """{patch: the lowest take-off with which one still gets to a goal}"""
        ptr, adj, ys, on, door = self.air()
        back = collections.defaultdict(list)
        for c, v in (thrown or {}).items():
            for n, u in v:
                back[n].append((c, u))
        need = {int(self.node[i]): -99 for i in goals}
        heap = [(-99, n) for n in need]
        while heap:
            t, n = heapq.heappop(heap)
            if need[n] < t:
                continue
            y = ys[n]
            inner = -99 if on[n] and y >= t else t                   # landing there is enough
            want = max(y - climb, inner)
            for c in adj[ptr[n]:ptr[n + 1]]:
                w = want if y > ys[c] else max(inner, -99)
                if w < need.get(c, 9999):
                    need[c] = w
                    heapq.heappush(heap, (w, c))
            for c, u in back.get(n, ()):
                if u >= inner and need.get(c, 9999) > -99:
                    need[c] = -99
                    heapq.heappush(heap, (-99, c))
        return need

    def near(self, p, flat=5, up=3, own=None):
        """the standing places near a point, the closest first"""
        d = self.xyz - np.array(p)
        m = (np.abs(d[:, 1]) <= up) & (np.hypot(d[:, 0], d[:, 2]) <= flat)
        i = np.flatnonzero(m)
        return i[np.argsort(np.hypot(d[i, 0], d[i, 2]) + 2 * np.abs(d[i, 1]), kind='stable')]


def throws(space, geysers):
    """{patch: [(patch, take-off)]}: one that stands on a geyser may climb on from where it has thrown them"""
    space.air()
    out = collections.defaultdict(list)
    for _, p, lift in geysers:
        on = space.near(p, 2.5, 1)
        q = np.array(p) - space.off
        if not len(on) or (q < 2).any():
            continue
        high = 0
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                col = space.hard[q[1] + 1:q[1] + lift + 2, q[2] + dz, q[0] + dx]
                high = max(high, lift if not col.any() else int(col.argmax()) - 1)
        for n in {int(space.node[i]) for i in on}:
            out[n].append((n, p[1] + high - int(space.off[1])))
    return dict(out)


def reach(space, a, b, geysers=(), limit=40):
    """how one gets from the places a to the places b: ('走', 0), ('飛', blocks of climb), ('噴泉', climb after it) or ('不通', None)"""
    if not len(a) or not len(b):
        return '不通', None
    if space.walk_from(a)[b].any():
        return '走', 0
    space.air()
    nb = {int(space.node[i]) for i in b}
    hit = lambda c, t=None: not nb.isdisjoint(space.fly_from(a, c, t))
    if not hit(CLIMB):
        thrown = throws(space, geysers)
        if thrown and hit(CLIMB, thrown):
            return '噴泉', CLIMB
    if not hit(limit):
        return '不通', None
    lo, hi = -1, limit                                              # the smallest climb that does
    while hi - lo > 1:
        mid = (lo + hi) // 2
        lo, hi = (lo, mid) if hit(mid) else (mid, hi)
    return '飛', hi


# ------------------------------------------------------------------ one joint

class Joint:
    """One row of JOINTS with the piece of world around it."""

    def __init__(self, world, row, wide=26, tall=22):
        self.row, self.world = row, world
        self.a, self.b, self.way, self.pa, pb, self.door, self.note = row
        self.pb = pb or self.pa
        p = np.array([self.pa, self.pb])
        self.lo, self.hi = p.min(0) - [wide, tall, wide], p.max(0) + [wide, tall, wide]
        self.ia, self.ib = (world.names.index(n) for n in (self.a, self.b))
        self.name = f'{self.a} ↔ {self.b}' + (f'（{self.note}）' if self.note and sum(j[:2] == row[:2] for j in JOINTS) > 1 else '')

    def space(self, shut=()):
        kind, own, sid = self.world.view(self.lo, self.hi, shut)
        s = Space(kind, self.lo)
        own = np.pad(own, ((1, 2), (1, 1), (1, 1)), constant_values=255)
        y, z, x = s.at.T
        s.owner = np.where(own[y - 1, z, x] == 255, own[y, z, x], own[y - 1, z, x])
        return s

    def sides(self, s, flat=7, up=2):
        """the standing places of each building around its end of the joint; the ground one can walk about on, not a ledge"""
        out = []
        for i, p in ((self.ia, self.pa), (self.ib, self.pb)):
            n = s.near(p, flat, up)
            out.append(n[s.owner[n] == i])
        return out


def one_joint(world, row, geysers=()):
    """{there, back: (how, climb), ...} for one joint with every door open"""
    j = Joint(world, row)
    if j.way == 'gate':
        return dict(joint=j, there=('傳送', 0), back=('傳送', 0))
    s = j.space()
    a, b = j.sides(s)
    out = dict(joint=j, sides=(len(a), len(b)), space=s, a=a, b=b)
    if not len(a) or not len(b):
        return out | dict(there=('不通', None), back=('不通', None))
    return out | dict(there=reach(s, a, b), back=reach(s, b, a))


def how(r):
    return {'走': '走得過', '噴泉': '靠噴泉再飛', '傳送': '傳送', '不通': '不通'}.get(r[0]) or f'要飛，往上 {max(r[1], 1)} 格'


def passes(r):
    return r[0] in ('走', '噴泉', '傳送') or r[0] == '飛' and r[1] <= CLIMB


def say(rows, verdict, where, text, tip='', **more):
    rows.append(dict(verdict=verdict, where=where, text=text, tip=tip, **more))


def at(p):
    return '(' + ', '.join(str(int(v)) for v in p) + ')'


def looked(kind, j, P):
    """whether somebody looked at this place already and found nothing wrong"""
    return any(g['kind'] == kind and [j.a, j.b] == list(g['of']) and ((P >= g['box'][:3]) & (P <= g['box'][3:])).all() for g in LOOKED)


def part_joints(world, rows, only=''):
    for t in TEMPORARY:
        if t['cells'] and (not only or only in t['of']):
            say(rows, BAD, f'{t["name"]}（{t["of"]}）{box_of(np.array(t["box"]).reshape(2, 3))}', f'還有 {t["cells"]} 格 {t["block"]} 擋在路上（{t["why"]}）；下面其他項目都當成已經拿掉來算', '放進地圖時拿掉', part='暫封的牆')
    for row in JOINTS:
        if only and only not in row[0] + row[1]:
            continue
        r = one_joint(world, row)
        j, where = r['joint'], f"{r['joint'].name} {at(r['joint'].pa)}"
        if j.way == 'gate':
            say(rows, DIM, where, '用傳送面相接，離線看不出傳送對不對', '', part='接口', joint=j)
            continue
        if j.way == 'none':
            say(rows, OK, where, f'本來就不通（{j.note}）', '', part='接口', joint=j)
            continue
        if not r['sides'][0] or not r['sides'][1]:
            text, tip = nothing_there(world, j, r)
            say(rows, BAD, where, text, tip, part='接口', joint=j)
            continue
        there, back = r['there'], r['back']
        if j.way == 'drop':
            good = passes(there)
            say(rows, OK if good else BAD, where, f'去：{how(there)}；回：{how(back)}（本來就是單程，回程走別的路）', '', part='接口', joint=j)
        elif there[0] == back[0] == '走':
            say(rows, OK, where, '兩邊都走得過', '', part='接口', joint=j)
        elif passes(there) and passes(back):
            need = j.way != 'fly'
            say(rows, BAD if need else OK, where, f'去：{how(there)}；回：{how(back)}' + ('，這裡本來應該用走的' + in_the_way(world, r) if need else ''),
                '補台階，或拿掉擋路的方塊' if need else '', part='接口', joint=j)
        else:
            say(rows, BAD, where, f'去：{how(there)}；回：{how(back)}' + in_the_way(world, r), '打通接口，或拿掉擋路的方塊', part='接口', joint=j)


def in_the_way(world, r):
    """The blocks straight between the two floors at a joint, at the height of a body, and the step between them"""
    s = r['space']
    d, i = cKDTree(s.xyz[r['b']]).query(s.xyz[r['a']])
    k = int(np.argmin(d))
    u, v = s.xyz[r['a']][k], s.xyz[r['b']][i[k]]
    hit = collections.Counter()
    for t in np.linspace(0, 1, 4 * int(d[k] + 1)):
        p = np.round(u + (v - u) * t).astype(int)
        for up in (0, 1):
            q = p + [0, max(u[1], v[1]) - p[1] + up, 0]
            n = np.searchsorted(world.key, pack(q[None])[0])
            if n < len(world.key) and (world.pos[n] == q).all() and HARD[world.kind[n]]:
                hit[world.names[world.own[n]], world.short[world.sid[n]], at(q)] += 1
    text = f'；兩邊最近的地面是 {at(u)} 和 {at(v)}'
    if hit:
        return text + '，中間擋著 ' + '、'.join(f'{n} 的 {b} {p}' for (n, b, p), _ in hit.most_common(2))
    return text + (f'，差 {abs(u[1] - v[1])} 格高' if u[1] != v[1] else f'，相隔 {d[k]:.0f} 格')


def nothing_there(world, j, r):
    """What lies beyond a joint where only one building has any floor"""
    s = r['space']
    mine, other, p = (r['a'], j.ib, j.pa) if r['sides'][0] else (r['b'], j.ia, j.pb)
    name = world.names[other]
    if not len(mine):
        return f'兩邊在 {at(p)} 附近都沒有地面', '查這個接口的位置'
    low, high = world.box[name]
    wide = Joint(world, j.row, 60, 60).space()
    q = np.flatnonzero(wide.owner == other)
    if not len(q):
        return f'對面 {name} 在 60 格內沒有可以站的地方', '補接過去的路'
    d, i = cKDTree(wide.xyz[q]).query(s.xyz[mine])
    k = int(np.argmin(d))
    u, v = s.xyz[mine][k], wide.xyz[q][i[k]]
    flat = int(round(np.hypot(*(u - v)[[0, 2]])))
    a, b = wide.near(u, 1, 0), wide.near(v, 1, 0)
    there, back = reach(wide, a, b), reach(wide, b, a)
    return (f'洞口停在半空：{world.names[j.ia if mine is r["a"] else j.ib]} 的地面到 {at(u)} 為止，{name} 最近能站的地方在 {at(v)}，低 {u[1] - v[1]} 格、水平 {flat} 格。'
            f'去：{how(there)}；回：{how(back)}', '補一段路，或把洞口接到對面')


def whole(world):
    """The whole world as one Space, the doors as patches of their own; (space, {door: its number})"""
    lo, hi = world.pos.min(0) - 3, world.pos.max(0) + 3
    kind, own, _ = world.view(lo, hi, (), CLIMB + 2)
    ids, number = np.zeros(kind.shape, np.uint8), {}
    for i, (n, c) in enumerate(DOORS_AT.items(), 1):
        number[n] = i
        q = c - lo
        q = q[~HARD[kind[q[:, 1], q[:, 2], q[:, 0]]]] if len(q) else q
        ids[q[:, 1], q[:, 2], q[:, 0]] = i
    s = Space(kind, lo, ids)
    own = np.pad(own, ((1, 2), (1, 1), (1, 1)), constant_values=255)
    y, z, x = s.at.T
    s.owner = np.where(own[y - 1, z, x] == 255, own[y, z, x], own[y - 1, z, x])
    return s, number


def main_floor(world, s):
    """{building: standing places that matter}: the ones around its joints"""
    out = collections.defaultdict(list)
    for a, b, way, pa, pb, _, _ in JOINTS:
        for n, p in ((a, pa), (b, pb or pa)):
            i = s.near(p, 7, 2)
            out[n].extend(i[s.owner[i] == world.names.index(n)].tolist())
    return {n: np.array(sorted(set(v)), int) for n, v in out.items()}


def clumps(P, gap=1.8):
    """the places P in groups whose members lie next to each other, the largest first: [indices]"""
    if not len(P):
        return []
    t = cKDTree(P).query_pairs(gap, output_type='ndarray')
    _, k = connected_components(csr_matrix((np.ones(len(t), bool), (t[:, 0], t[:, 1])), (len(P),) * 2), directed=False)
    return sorted((np.flatnonzero(k == i) for i in range(k.max() + 1)), key=len, reverse=True) if k.max() < 3000 else [np.arange(len(P))]


def box_of(P):
    a, b = P.min(0), P.max(0)
    return at(a) if (a == b).all() else f'x {a[0]}..{b[0]}、y {a[1]}..{b[1]}、z {a[2]}..{b[2]}'


def whose(world, s, i):
    c = collections.Counter(s.owner[i].tolist())
    c.pop(255, None)
    return '、'.join(world.names[k] for k, _ in c.most_common(2)) or '不確定'


def near_joint(p, r=10):
    for row in JOINTS:
        for q in (row[3], row[4] or row[3]):
            if np.hypot(p[0] - q[0], p[2] - q[2]) <= r and abs(p[1] - q[1]) <= 8:
                return f'{row[0]} ↔ {row[1]}'


def part_reach(world, s, rows):
    """From the two entrances with the jetpack and every door open: what is never reached, and where one cannot get back from"""
    floors, thrown, doors = main_floor(world, s), throws(s, GEYSERS), [True] * (len(DOORS) + 1)
    for name, p in STARTS.items():
        start = s.near(p, 4, 2)[:4]
        if not len(start):
            say(rows, BAD, f'{name} {at(p)}', '落點沒有可以站的地方', '查落點的座標', part='走得到')
            continue
        best = s.fly_from(start, thrown=thrown, is_open=doors)
        need = s.fly_back(start, thrown=thrown)
        got = np.array([int(n) in best for n in s.node])
        back = np.array([need.get(int(n), 9999) for n in s.node]) <= s.at[:, 0]
        lost = [n for n, v in floors.items() if not got[v].any()]
        stuck = [n for n, v in floors.items() if got[v].any() and not back[v].any()]
        say(rows, BAD if lost or stuck else OK, f'{name} {at(p)}', f'門全開、背著噴射背包：{len(floors)} 棟有接口的建築，走得到 {len(floors) - len(lost)} 棟，回得來 {len(floors) - len(lost) - len(stuck)} 棟'
            + (f'；到不了 {"、".join(lost)}' if lost else '') + (f'；回不來 {"、".join(stuck)}' if stuck else ''), '', part='走得到')
    return got, back


def part_sealed(world, s, got, rows):
    """Joints that only looked fine because their point lies in a closed hollow nobody gets into"""
    for r in rows:
        j = r.get('joint')
        if j is None or r['verdict'] != OK or j.way in ('gate', 'none'):
            continue
        for i, p in ((j.ia, j.pa), (j.ib, j.pb)):
            n = s.near(p, 7, 2)
            n = n[s.owner[n] == i]
            if len(n) and not got[n].any():
                r.update(verdict=DIM, text=r['text'] + f'；但是 {world.names[i]} 那一側的點在走不到的封閉空間裡，這一條不算數', tip='查接口表裡的位置')


def part_stuck(world, s, got, back, rows):
    """Places the jetpack gets into and not out of again"""
    i = np.flatnonzero(got & ~back)
    for c in clumps(s.xyz[i], 8):
        P = s.xyz[i[c]]
        if len(c) < 4:
            say(rows, DIM, f'{whose(world, s, i[c])} {at(P[0])}', f'{len(c)} 格的小縫，進得去、照算飛不出來', '', part='有背包也出不來')
        else:
            say(rows, BAD, f'{whose(world, s, i[c])} {box_of(P)}', f'掉進去以後，有背包（一次 {CLIMB} 格）也飛不回來，{len(c)} 格', '加踏腳的地方或噴泉，或把開口封起來', part='有背包也出不來')
    return got & ~back


def things():
    """[(place, what, building)] of the mechanisms the files of the buildings list"""
    out = []
    for f in sorted(glob.glob(os.path.join(BLD, '*_mechs.json'))):
        m = json.load(open(f, encoding='utf8')).get('mechs') or []
        for e in m.values() if isinstance(m, dict) else m:
            p = isinstance(e, dict) and (e.get('mod') or e.get('centre'))
            if p and len(p) == 3 and all(isinstance(v, (int, float)) for v in p):
                out.append((np.array(p, float), re.split('[（(，]', str(e.get('kind')))[0], os.path.basename(f)[:-11]))
    return out


def part_pits(world, s, got, deep, rows):
    """Where one without a jetpack falls in and cannot walk out of: groups of places with a way in from where one walks, and none out"""
    g = s.steps()
    floors = np.unique(np.concatenate([v for v in main_floor(world, s).values()] + [s.near(p, 4, 2)[:4] for p in STARTS.values()]))
    walked = s.walk_from(floors)
    n, k = connected_components(g, connection='strong')
    size = np.bincount(k, minlength=n)
    a, b = g.nonzero()
    across = k[a] != k[b]
    leaves = np.zeros(n, bool)
    leaves[k[a[across]]] = True                                     # one gets out of these on foot
    leaves[k[s.void]] = True                                        # or falls off into the open: an edge, not a pit
    enter = np.zeros(n, bool)
    enter[k[b[across & walked[a]]]] = True
    jet = {int(k[i]): (p, lift) for n, p, lift in GEYSERS for i in s.near(p, 3, 2)[:9]}
    pit = enter & ~leaves
    into = np.flatnonzero(across & walked[a] & pit[k[b]])
    drop, edge = collections.defaultdict(lambda: 99), {}
    for u, v in zip(a[into], b[into]):
        c, d = int(k[v]), (s.h[u] - s.h[v]) / 2
        if d < drop[c]:
            drop[c], edge[c] = d, at(s.xyz[u])
    small, listed = collections.defaultdict(list), things()
    cells = collections.defaultdict(list)
    for i in np.flatnonzero(pit[k] & got & ~deep):                  # the ones in `deep` are listed already
        cells[int(k[i])].append(i)
    for c, v in sorted(cells.items(), key=lambda t: -len(t[1])):
        v = np.array(v)
        P = s.xyz[v]
        wet = int(s.wet[tuple(s.at[v].T)].sum())
        where = f'{whose(world, s, v)} {box_of(P)}'
        text = f'{len(v)} 格' + (f'（{wet} 格是水）' if wet else '') + f'，從 {edge[c]} 掉下去，低 {drop[c]:g} 格以上'
        inside = [k for q, k, _ in listed if (q >= P.min(0) - 1).all() and (q <= P.max(0) + [1, 2, 1]).all()]
        text += f'；裡面放了{"、".join(dict.fromkeys(inside[:3]))}' if inside and len(v) < 400 else ''
        y, z, x = s.at[v].T
        fire = sum(int((s.kind[y + 1, z + dz, x + dx] == LAVA).sum() + (s.kind[y, z + dz, x + dx] == LAVA).sum()) for dz, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)))
        if c in jet:
            p, lift = jet[c]
            out = s.near((p[0], p[1] + lift // 2, p[2]), 8, lift // 2)
            out = out[(k[out] != c) & (s.xyz[out, 1] > p[1] + 2)]
            say(rows, OK if len(out) else DIM, where, text + f'；裡面有噴泉 {at(p)}，推 {lift} 格' + ('，出得來' if len(out) else '，但是噴泉旁邊 8 格內沒有看到可以落腳的高處'), '', part='沒背包的坑')
        elif len(v) < 4:
            small[whose(world, s, v)].append(at(P[0]))
        elif fire * 4 > len(v):
            say(rows, DIM, where, text + '；旁邊是岩漿，沒有背包只能踩岩漿出來，不確定算不算困住', '看岩漿區掉下去要怎麼處理', part='沒背包的坑')
        elif drop[c] < 2 or out_over_strips(world, P):
            say(rows, DIM, where, text + '；旁邊有薄的裝飾（銅條、襯邊、燈），踩得上去就出得來，離線看不準', '進遊戲走一次', part='沒背包的坑')
        else:
            say(rows, BAD, where, text + '；沒有背包出不來', '加階梯、藤蔓或噴泉，或把洞封起來', part='沒背包的坑')
    for n, v in small.items():
        say(rows, DIM, f'{n} {len(v)} 處', f'1～3 格的小坑（花盆、縫、裝飾之間），例如 {"、".join(v[:3])}', '進遊戲走一次', part='沒背包的坑')
    return walked


def out_over_strips(world, P):
    """Does one get out of the pit P when the thin trims around it count as whole blocks (as check_pits.py has it)?"""
    lo, hi = P.min(0) - [10, 3, 10], P.max(0) + [10, 8, 10]
    kind, _, _ = world.view(lo, hi)
    s = Space(np.where(kind == THIN, FULL, kind), lo)
    inside = set(map(tuple, P.tolist()))
    i = np.array([n for n, p in enumerate(s.xyz.tolist()) if tuple(p) in inside], int)
    if not len(i):
        return True
    got = s.walk_from(i)
    return bool((s.xyz[got, 1] > P[:, 1].max() + 1).any())


def part_mouths(world, s, walked, rows):
    """Roofed ways that run out into the open: a floor at least three wide, walls left and right and a roof within eight blocks back,
    and at its edge nothing of the building to step on for 12 blocks down and 3 out. The ones a joint knows of are left out."""
    y, z, x = s.at.T
    Y, Z, X = s.hard.shape
    roof = np.zeros(len(y), bool)
    for d in range(2, 9):
        roof |= s.hard[np.minimum(y + d, Y - 1), z, x]
    flat = np.zeros((len(y), 2), bool)                              # walls on both sides, along x / along z
    for axis, (dz, dx) in enumerate(((0, 1), (1, 0))):
        both = np.ones(len(y), bool)
        for side in (1, -1):
            wall = np.zeros(len(y), bool)
            for k in range(1, 6):
                wall |= s.hard[y + 1, np.clip(z + side * k * dz, 0, Z - 1), np.clip(x + side * k * dx, 0, X - 1)]
            both &= wall
        flat[:, axis] = both
    spots = []
    for dz, dx, axis in ((0, 1, 1), (0, -1, 1), (1, 0, 0), (-1, 0, 0)):
        edge = walked & ~s.wet[y, z, x] & s.body[y, np.clip(z + dz, 0, Z - 1), np.clip(x + dx, 0, X - 1)]
        for k in (1, 2, 3):
            u, w = np.clip(z + k * dz, 0, Z - 1), np.clip(x + k * dx, 0, X - 1)
            for d in range(-1, 12):
                edge &= ~s.hard[np.maximum(y - 1 - d, 0), u, w]
        i = np.flatnonzero(edge)
        ok = np.zeros(len(i), bool)
        line = np.ones(len(i), bool)
        for k in range(0, 9):                                       # back along the floor to a roofed, walled piece of it
            j = s.find(np.ravel_multi_index((y[i], np.clip(z[i] - k * dz, 0, Z - 1), np.clip(x[i] - k * dx, 0, X - 1)), s.hard.shape))
            line &= j >= 0
            j = np.maximum(j, 0)
            ok |= line & roof[j] & flat[j, axis]
        for c in clumps(s.xyz[i[ok]], 1.5):
            if len(c) >= 3:
                spots.append(i[ok][c])
    spots = np.unique(np.concatenate(spots)) if spots else np.zeros(0, int)
    for c in clumps(s.xyz[spots], 6):
        v, P = spots[c], s.xyz[spots[c]]
        if near_joint(P.mean(0), 14) or re.search('vista|scenery', whose(world, s, v)):
            continue
        below = [world.names[o] for o in {int(o) for p in P[::2] for o in world.own[(world.pos[:, 0] == p[0]) & (world.pos[:, 2] == p[2]) & (world.pos[:, 1] < p[1] - 11)]}]
        say(rows, DIM, f'{whose(world, s, v)} {box_of(P)}', f'有頂有牆的路在這裡到頭，外面 12 格內沒有地面（下面是{"、".join(below) or "雲海"}）；沒有登記成接口，可能是窗口或陽台', '看一眼是不是漏接的路', part='沒登記的洞口')


def part_routes(world, rows, only=''):
    for name, points in ROUTES:
        if only and only not in name:
            continue
        legs, worst = [], OK
        for (na, a), (nb, b) in zip(points, points[1:]):
            for more in (24, 64):                                   # the way may swing wide of the straight line
                lo, hi = np.minimum(a, b) - [more, 14 + more // 2, more], np.maximum(a, b) + [more, more, more]
                s = Space(world.view(lo, hi)[0], lo)
                ia, ib = s.near(a, 4, 3)[:6], s.near(b, 4, 3)[:6]
                box = [g for g in GEYSERS if (np.array(g[1]) > lo + 2).all() and (np.array(g[1]) < hi - 2).all()]
                there, back = (reach(s, ia, ib, box), reach(s, ib, ia, box)) if len(ia) and len(ib) else ((None, None),) * 2
                if there[0] and passes(there) and passes(back):
                    break
            if not len(ia) or not len(ib):
                say(rows, DIM, f'{name}：{na} → {nb}', f'{na if not len(ia) else nb} {at(a if not len(ia) else b)} 附近沒有可以站的地方', '', part='各區的路')
                worst = worst if worst == BAD else DIM
                continue
            single = ONE_WAY.get((na, nb))
            v = OK if passes(there) and (passes(back) or single) else BAD
            worst = BAD if v == BAD else worst
            text = f'去：{how(there)}；回：{how(back)}' + (f'（{single}）' if single else '') + (in_the_way(world, dict(space=s, a=ia, b=ib)) if v == BAD else '')
            say(rows, v, f'{name}：{na} {at(a)} → {nb} {at(b)}', text, '' if v == OK else '補落腳的地方、噴泉，或打通', part='各區的路')
        say(rows, worst, name, f'{len(points) - 1} 段' + ('都過得去也回得來' if worst == OK else '，有過不去或看不出來的段'), '', part='各區的路（總結）')


def part_unlisted(rows):
    """Buildings whose file speaks of joints while the table has none of theirs"""
    have = {n for r in JOINTS for n in r[:2]}
    for f in sorted(glob.glob(os.path.join(BLD, '*_mechs.json'))):
        n = os.path.basename(f)[:-11]
        d = json.load(open(f, encoding='utf8'))
        if n not in have and not NOT_LAID.search(n) and any(d.get(k) for k in ('joints', 'joins', 'interfaces')):
            say(rows, DIM, n, '檔案裡寫了接口，但是這支檢查的表裡沒有它', '補進 check_joins_table.py', part='接口')


def check_walk(world, only=''):
    rows = []
    part_joints(world, rows, only)
    part_routes(world, rows, only)
    if only:
        return rows
    part_unlisted(rows)
    s, _ = whole(world)
    got, back = part_reach(world, s, rows)
    part_sealed(world, s, got, rows)
    deep = part_stuck(world, s, got, back, rows)
    walked = part_pits(world, s, got, deep, rows)
    part_mouths(world, s, walked, rows)
    return rows


# ------------------------------------------------------------------ doors

ROUTE = os.path.join(JAVA, 'mechanic', 'rising', 'RisingRoute.java')
REACH = 24                                                          # LabyrinthCopperGateBlock.REACH: a switch opens the doors that are nearer than this
OPENERS = re.compile(r'floor_button|portal_switch|switch|statue|plort_(door|dial|collector)|gem_door|orb|beam|receiver|lamp|gordo|slime_(rock|boom)')


def in_code():
    """Where RisingRoute.java has its switches (and receivers) and its doors. What is placed with a GateId of its own (the orbs
    and the statues) has its place in the buildings' files; it counts when the route knows that flag."""
    text = open(ROUTE, encoding='utf8').read()
    take = lambda words: [tuple(map(int, m)) for m in re.findall(r'new (?:%s)\((?:McSlimeMod\.id\("[^"]*"\), )?new BlockPos\((-?\d+), (-?\d+), (-?\d+)\)' % words, text)]
    switches = take('Switch|Ball')
    for up, x, y, z in re.findall(r'new Lift\(.*?BlockPos\([^)]*\), (-?\d+), .*?new Orb\(new BlockPos\((-?\d+), (-?\d+), (-?\d+)\)', text):
        switches.append((int(x), int(y) + int(up), int(z)))         # the orb comes up with its pillar
    for f in glob.glob(os.path.join(BLD, '*_mechs.json')):
        m = json.load(open(f, encoding='utf8')).get('mechs') or []
        for e in m.values() if isinstance(m, dict) else m:
            flag = isinstance(e, dict) and e.get('mod') and re.match('gate:[a-z_]+', str(e.get('gate_id')))
            if flag and f'"{flag[0]}"' in text and len(np.shape(e['mod'])) == 1:
                switches.append(tuple(int(v) for v in e['mod'][:3]))
    return switches, take('Door|Gate|Leaf')


def both_sides(s, d):
    """the standing places just before and just behind a door of the table"""
    lo, hi = np.array(d['box'][:3]), np.array(d['box'][3:])
    P = s.xyz
    high = (P[:, 1] >= lo[1] - 3) & (P[:, 1] <= lo[1] + 1)
    if 'slant' in d:
        t, along = across(P, d)
        high &= np.abs(along) <= 2.2
        return [np.flatnonzero(high & (t < -1.5) & (t > -6)), np.flatnonzero(high & (t > 1.5) & (t < 6))]
    k = 0 if hi[0] - lo[0] < hi[2] - lo[2] else 2
    o = 2 - k
    m = (P[:, o] >= lo[o] - 1) & (P[:, o] <= hi[o] + 1) & high
    return [np.flatnonzero(m & (P[:, k] >= lo[k] - 6) & (P[:, k] < lo[k])), np.flatnonzero(m & (P[:, k] > hi[k]) & (P[:, k] <= hi[k] + 6))]


def door_here(world, name):
    """(the way through once open, the way round while shut close by the door, the same within 20 blocks, places on each side)"""
    box = DOORS[name]['box']
    lo, hi = np.array(box[:3]), np.array(box[3:])
    k = np.array([7, 0, 4] if hi[0] - lo[0] < hi[2] - lo[2] else [4, 0, 7])
    out = []
    for shut, more in (((), [20, 12, 20]), ((name,), k + [0, 4, 0]), ((name,), [20, 12, 20])):
        a = lo - more
        s = Space(world.view(a, hi + more, shut)[0], a)
        one, two = both_sides(s, DOORS[name])
        out.append((reach(s, one, two), reach(s, two, one)))
        if not shut:
            n = len(one), len(two)
    return *out, n


def unlock(s, number, start, thrown):
    """{door: the round it opens in} when one sets out from `start` with all doors shut. A door whose switch is too far off, or
    of which nobody knows what opens it, is taken as open once nothing else moves (round 100 and more)."""
    is_open, best, when = [True] + [False] * len(DOORS), None, {}
    for turn in range(1, 40):
        best = s.fly_from(start, thrown=thrown, is_open=is_open, best=best, seeds=list(best) if best else None)
        seen = lambda p: any(int(s.node[i]) in best for i in s.near(p, 5, 5))
        fed = lambda p: seen(p) or any(int(s.node[i]) in best for i in s.near((p[0], p[1] - 6, p[2]), 6, 6))     # some hang up on a wall: one flies up to them
        beside = lambda n: any(int(s.node[i]) in best for side in both_sides(s, DOORS[n]) for i in side)
        new, wait = [], []
        for n, d in DOORS.items():
            if n in when:
                continue
            by = [p for _, p in d['by']]
            if d['rule'] in ('null', 'near', '?'):
                hit, sure = beside(n), d['rule'] != '?'
            else:
                hit = (all if d['rule'] in ('feed', 'link') else any)((fed if d['rule'] == 'feed' else seen)(p) for p in by)
                sure = d['rule'] != 24 or min(far(n, p) for p in by) < REACH
            if hit:
                (new if sure else wait).append(n)
        for n in new or wait:
            when[n] = turn if new else 100 + turn
            is_open[number[n]] = True
        if not new and not wait:
            return when, best
    return when, best


def far(name, p):
    return float(np.sqrt(((DOORS_AT[name] - np.array(p)) ** 2).sum(1)).min())


RULES = {24: '附近的開關', 'link': '按旗標連線', 'feed': '餵雕像或受光', 'self': '門上自己的轉盤', 'near': '走近自動開', 'null': '要放瓦解器（Nullifier，2 格內）', '?': '不知道由什麼打開'}


def check_doors(world, only=''):
    rows = []
    s, number = whole(world)
    thrown = throws(s, GEYSERS)
    plans = {n: unlock(s, number, s.near(p, 4, 2)[:4], thrown)[0] for n, p in STARTS.items()}
    switches, doors = in_code()
    near = lambda p, v, r: any(max(abs(a - b) for a, b in zip(p, q)) <= r for q in v)
    for name, d in DOORS.items():
        if only and only not in name + d['of']:
            continue
        box, by = d['box'], d['by']
        where = f'{name}（{d["of"]}）' + (at(box[:3]) if box else '')
        text = [RULES[d['rule']] + ('：' + '、'.join(f'{n} {at(p)}' for n, p in by) if by else '')]
        bad, dim, tip = [], [], []
        if d['rule'] == 24:
            f = min(far(name, p) for _, p in by)
            text.append(f'距離 {f:.0f} 格（上限 {REACH}）')
            if f >= REACH:
                bad.append(f'開關太遠，按了也不會開'), tip.append('改成按旗標連線（RisingRoute），或把開關移近')
        if d['rule'] == 'link':
            lost = [n for n, p in by if not near(p, switches, 4)]
            if lost:
                dim.append(f'RisingRoute.java 裡找不到 {"、".join(lost)} 的位置')
            if box and not any(all(box[k] - 2 <= q[k] <= box[k + 3] + 2 for k in range(3)) for q in doors) and not d.get('portal'):
                dim.append('RisingRoute.java 裡找不到這扇門的位置')
        if d['rule'] == '?':
            dim.append('不確定由什麼打開'), tip.append('查 SR2 或問使用者')
        turns = [p.get(name) for p in plans.values()]
        if box is None:
            say(rows, DIM, where, '；'.join(text + ['這個門洞現在是開著的，沒有門的方塊']), '放進地圖時由機關補上', part='還沒擺的門')
            continue
        if all(t is None for t in turns):
            bad.append('門關著的時候走不到打開它的東西'), tip.append('把開關移到門外，或另外開一條路')
        elif None in turns:
            text.append(f'只有從{[n for n, t in zip(plans, turns) if t is not None][0]}出發才打得開')
        elif max(turns) < 100:
            text.append('門關著也走得到開關')
        opened, shut, wide, n = door_here(world, name)
        if min(n) == 0:
            bad.append(f'開了以後{"兩" if max(n) == 0 else "一"}邊沒有地面可以走'), tip.append('補門後的路')
        elif not (passes(opened[0]) and passes(opened[1])):
            bad.append(f'開了也不通（去：{how(opened[0])}；回：{how(opened[1])}）'), tip.append('打通門後的路')
        else:
            text.append('開了以後' + ('兩邊都走得過' if opened[0][0] == opened[1][0] == '走' else f'去：{how(opened[0])}；回：{how(opened[1])}'))
            if d.get('portal'):
                pass
            elif '走' in (shut[0][0], shut[1][0]):
                (bad if d['placed'] else dim).append('關著的時候，門旁邊還有空隙走得過去' if d['placed'] else '照清單的尺寸放上門（外加一圈），旁邊還有空隙走得過去'), tip.append('把門框補滿' if d['placed'] else '放門的時候把門框補滿；清單的門比門洞小')
            elif passes(shut[0]):
                dim.append(f'關著也能從門邊飛過去（{how(shut[0])}）'), tip.append('不要緊就不用改，要擋就把上面或旁邊封起來')
            elif wide[0][0] == '走':
                text.append('20 格內有別的路走得到門後')
            elif passes(wide[0]):
                text.append(f'20 格內可以飛到門後（{how(wide[0])}）')
            else:
                text.append('關著真的擋得住')
        v = BAD if bad else DIM if dim else OK
        if not d['placed']:
            v = BAD if bad else DIM
        say(rows, v, where, '；'.join(bad + dim + text), '；'.join(tip), part='門' if d['placed'] else '還沒擺的門')
    if not only:
        part_things(world, rows)
    return rows


def part_things(world, rows):
    """The mechanisms the files of the buildings list, and which of them no block stands for yet"""
    for f in sorted(glob.glob(os.path.join(BLD, '*_mechs.json'))):
        n = os.path.basename(f)[:-11]
        m = json.load(open(f, encoding='utf8')).get('mechs') or []
        gone = collections.defaultdict(list)
        here = 0
        for e in m.values() if isinstance(m, dict) else m:
            if not isinstance(e, dict):
                continue
            kind, block = str(e.get('kind', '')), str(e.get('block') or '')
            b = re.search(r'mcslime:(\w+)', block) or re.match(r'(\w*_\w+)', kind)
            p = e.get('mod') or e.get('centre') or e.get('sr2_centre_mod')
            if b and p and has(world, p, b[1]):
                here += 1
            else:
                label = re.split(r'[（(，：]', re.sub(r'^\w+（([^）]*)）?', r'\1', kind))[0][:16] or '沒寫名稱'
                gone[label].append(at(p) if p else '沒寫位置')
        if gone:
            say(rows, DIM, n, f'清單上 {here + sum(map(len, gone.values()))} 件，結構檔裡找得到 {here} 件；沒有的：' + '、'.join(f'{k} {" ".join(v[:4])}' + (f' 等 {len(v)} 件' if len(v) > 4 else '') for k, v in gone.items()),
                '放進地圖時由 LabyrinthLayout 補上', part='還沒擺的機關')


def has(world, p, block, r=2):
    p = np.round(np.array(p, float)).astype(int)
    q = np.stack(np.meshgrid(*[np.arange(-r, r + 1)] * 3, indexing='ij'), -1).reshape(-1, 3) + p
    k = pack(q)
    i = np.minimum(np.searchsorted(world.key, k), len(world.key) - 1)
    i = i[world.key[i] == k]
    return any(world.states[j].split('[')[0].split(':')[1] == block for j in set(world.sid[i].tolist()))


# ------------------------------------------------------------------ what one sees at a joint

EYE = 1.62
WIDE = 16                                                           # an opening of this many cells is a window or an arch rather than a hole


def sphere(n):
    i = np.arange(n) + .5
    y, t = 1 - 2 * i / n, np.pi * (1 + 5 ** .5) * i
    return np.stack([np.sqrt(1 - y * y) * np.cos(t), y, np.sqrt(1 - y * y) * np.sin(t)], 1)


class Look:
    """Rays from up to six places on each side of a joint, 55 blocks far, in a box of 40 blocks around it"""
    RAYS, FAR, STEP = 1500, 55, .34

    def __init__(self, world, row, zone=12):
        self.world = world
        self.j = j = Joint(world, row, 40, 30)
        self.kind, self.own, self.sid = world.view(j.lo, j.hi)
        s = j.space()
        self.a, self.b = (s.xyz[v] for v in j.sides(s))
        mine = [self.own == i for i in (j.ia, j.ib)]
        box = [slice(max(int(min(j.pa[k], j.pb[k]) - zone - j.lo[k]), 0), int(max(j.pa[k], j.pb[k]) + zone - j.lo[k]) + 1) for k in (1, 2, 0)]
        self.zone = np.zeros(self.kind.shape, bool)                  # within 3 blocks of both buildings
        self.zone[tuple(box)] = ndimage.maximum_filter(mine[0][tuple(box)], 7) & ndimage.maximum_filter(mine[1][tuple(box)], 7)
        hard = HARD[self.kind]
        up = np.maximum.accumulate(hard[::-1], 0)[::-1]
        up |= world.tops()[j.lo[2] - world.low[1]:, j.lo[0] - world.low[0]:][:hard.shape[1], :hard.shape[2]] > j.hi[1]        # a dome over the box
        self.roof = up
        walls = sum(np.maximum.accumulate(hard[:, ::d] if k == 1 else hard[:, :, ::d], k)[(slice(None),) * k + (slice(None, None, d),)].astype(np.int8)
                    for k in (1, 2) for d in (1, -1))
        self.inside = up & (walls >= 3)

    def covered(self, P):
        q = P - self.j.lo
        return float(self.inside[q[:, 1] + 1, q[:, 2], q[:, 0]].mean()) if len(P) else 0.

    @staticmethod
    def spread(P, n=6):
        """n of the places, far from each other"""
        if len(P) <= n:
            return P
        got, d = [0], ((P - P[0]) ** 2).sum(1)
        while len(got) < n:
            got.append(int(d.argmax()))
            d = np.minimum(d, ((P - P[got[-1]]) ** 2).sum(1))
        return P[got]

    def cast(self, P):
        """(cells of every step [ray, step, 3] as y z x, index of the step that hits or the length, outside the box) for the places P"""
        t = np.arange(0, self.FAR, self.STEP)
        eyes = np.repeat(P + [.5, EYE, .5], self.RAYS, 0)
        d = np.tile(sphere(self.RAYS), (len(P), 1))
        q = np.floor(eyes[:, None] + d[:, None] * t[None, :, None]).astype(np.int32) - self.j.lo.astype(np.int32)
        q = q[..., [1, 2, 0]]
        out = ((q < 0) | (q >= np.array(self.kind.shape))).any(-1)
        q = np.clip(q, 0, np.array(self.kind.shape) - 1)
        k = self.kind[q[..., 0], q[..., 1], q[..., 2]]
        stop = HARD[k] | (k == DOOR) | out
        hit = np.where(stop.any(1), stop.argmax(1), len(t))
        return q, hit, np.take_along_axis(out, np.minimum(hit, len(t) - 1)[:, None], 1)[:, 0] | (hit == len(t))


def check_sight(world, only=''):
    rows = []
    for row in JOINTS:
        if only and only not in row[0] + row[1] or row[2] == 'none':
            continue
        look = Look(world, row)
        j, where = look.j, f'{look.j.name} {at(look.j.pa)}'
        if row[2] == 'gate':
            say(rows, DIM, where, '傳送面兩邊不是連著的空間，離線看不出來', '進遊戲看', part='視線')
            continue
        if not len(look.a) or not len(look.b):
            say(rows, BAD, where, '一邊沒有地面：站在洞口看出去就是空的', '先把路接好', part='視線')
            continue
        ca, cb = look.covered(look.a), look.covered(look.b)
        if min(ca, cb) < .6:
            say(rows, DIM, where, ('兩邊都在室外' if max(ca, cb) < .6 else f'{j.a if ca < .6 else j.b} 那一側在室外') + '，沒有「漏出去」可以量，牆背面離線看不出來', '進遊戲看一眼', part='視線')
            continue
        P = np.concatenate([look.spread(look.a), look.spread(look.b)])
        q, hit, free = look.cast(P)
        n = np.arange(q.shape[1])[None] < hit[:, None]
        roof = look.roof[q[..., 0], q[..., 1], q[..., 2]]
        bare = n & ~roof
        first = np.where(bare.any(1), bare.argmax(1), 0)
        ray = np.flatnonzero(first > 0)
        e = q[ray, first[ray] - 1]                                  # the last cell under a roof
        m = look.zone[tuple(e.T)]
        ray, e = ray[m], e[m]
        if len(ray) < 3:
            say(rows, OK, where, '兩邊都在室內，從 %d 個位置往四面八方看，交界 3 格內沒有漏到外面' % len(P), '', part='視線')
            continue
        patch = np.zeros(look.kind.shape, bool)
        patch[tuple(e.T)] = True
        small, wide = [], []
        for c in groups(patch):
            m = np.isin(np.ravel_multi_index(e.T, patch.shape), np.ravel_multi_index(c.T, patch.shape))
            if m.sum() < 3:
                continue
            if len(c) < WIDE and looked('視線', j, c[:, [2, 0, 1]] + j.lo):
                continue
            names = collections.Counter(look.own[tuple(q[r, hit[r]])] for r in ray[m & ~free[ray]])
            names.pop(255, None)
            text = f'{box_of(c[:, [2, 0, 1]] + j.lo)}（{len(c)} 格，{free[ray[m]].mean():.0%} 的視線看到天空或虛空' + (
                f'，其餘看到 {"、".join(world.names[k] for k, _ in names.most_common(2))} 的外側' if names else '') + '）'
            (wide if len(c) >= WIDE else small).append(text)
        if small:
            say(rows, BAD, where, f'從交界的小洞看得到外面，{len(small)} 處：' + '、'.join(small[:3]), '把洞補起來；如果本來就是小窗，可以不管', part='視線')
        if wide:
            say(rows, DIM, where, f'交界有大開口看得到外面，{len(wide)} 處：' + '、'.join(wide[:3]), '不確定是窗、拱門還是漏蓋的牆，進遊戲看一眼', part='視線')
        if not small and not wide:
            say(rows, OK, where, '兩邊都在室內，只有一兩條視線擦過方塊的角，沒有洞', '', part='視線')
    return rows


# ------------------------------------------------------------------ seams

PIPE = re.compile(r'^pipe_(med|large|thin)')
BAND = re.compile(r'copper_band|bronze_band|copper_trim')
UNSEEN = re.compile(r'^(light|barrier)$|sound')
PLAIN = re.compile(r'_(stairs|slab|wall|round_corner|corner|coursing|smooth|paving|brick|tiles?)+$')


def groups(mask, full=True):
    """the patches of a [y, z, x] mask as lists of cells, the largest first"""
    lab, n = ndimage.label(mask, np.ones((3, 3, 3)) if full else None)
    c = np.argwhere(mask)
    k = lab[mask]
    return sorted((c[k == i] for i in range(1, n + 1)), key=len, reverse=True)


def moved(a, d, k):
    """a[... + d] along axis k, False past the edge"""
    out = np.zeros_like(a)
    n = a.shape[k]
    src, dst = [slice(None)] * 3, [slice(None)] * 3
    src[k], dst[k] = (slice(d, n), slice(0, n - d)) if d > 0 else (slice(0, n + d), slice(-d, n))
    out[tuple(dst)] = a[tuple(src)]
    return out


def check_seams(world, only=''):
    rows = []
    lost, pairs = world.lost, collections.Counter()
    for u, v in np.unique(lost[:, 1:3], axis=0):
        m = (lost[:, 1] == u) & (lost[:, 2] == v)
        pairs[frozenset((int(u), int(v)))] = (int(m.sum()), int(lost[m, 3].sum()), np.stack([(lost[m, 0] & 4095) + X0, (lost[m, 0] >> 24) + Y0, (lost[m, 0] >> 12 & 4095) + Z0], 1))
    told = set()
    for row in JOINTS:
        if only and only not in row[0] + row[1] or row[2] in ('gate', 'none'):
            continue
        look = Look(world, row)
        j, where, lo = look.j, f'{look.j.name} {at(look.j.pa)}', look.j.lo
        both = frozenset((j.ia, j.ib))
        if both in pairs and both not in told:
            told.add(both)
            n, other, P = pairs[both]
            say(rows, DIM if other else OK, where, f'兩棟重疊 {n} 格，其中 {other} 格放的方塊不一樣（後放的蓋掉先放的），{box_of(P)}', '看一眼蓋掉的地方' if other else '', part='重疊')
        zone = look.zone
        if not zone.any():
            d = '要飛過去' if row[2] in ('fly', 'drop') else '本來應該接在一起'
            say(rows, OK if row[2] in ('fly', 'drop') else BAD, where, f'兩棟相隔 6 格以上，沒有接縫（{d}）', '', part='接縫')
            continue
        found = []
        found += seam_floor(world, look) + seam_slit(look) + seam_loose(world, look) + seam_pipes(world, look) + seam_looks(world, look)
        for v, text, tip in found:
            say(rows, v, where, text, tip, part='接縫')
        if not found:
            say(rows, OK, where, '交界 3 格內沒有縫、斷頭、懸空方塊或高低差，兩邊用的材質也接得起來', '', part='接縫')
    for both, (n, other, P) in sorted(pairs.items(), key=lambda t: -t[1][1]):
        if both not in told and not only:
            say(rows, DIM if other else OK, ' ↔ '.join(world.names[i] for i in both), f'沒有接口的兩棟重疊 {n} 格，其中 {other} 格不一樣，{box_of(P)}', '看一眼蓋掉的地方' if other else '', part='重疊')
    return rows


def seam_floor(world, look):
    """Steps and gaps between the two floors"""
    out, j = [], look.j
    if not len(look.a) or not len(look.b) or j.way in ('fly', 'drop'):
        return out
    d, i = cKDTree(look.b[:, [0, 2]] * 1.).query(look.a[:, [0, 2]] * 1.)
    k = np.flatnonzero(d <= d.min() + .01)
    u, v = look.a[k], look.b[i[k]]
    step = np.abs(u[:, 1] - v[:, 1])
    if d.min() > 1.01 or step.min() > 1:                            # the nearest two places may be a plinth or the side of a stair: can one walk across beside them
        s = j.space()
        a, b = j.sides(s)
        if len(a) and len(b) and s.walk_from(a)[b].any() and s.walk_from(b)[a].any():
            return out
    if d.min() > 1.01:
        out.append((BAD if d.min() > 2 else DIM, f'兩邊的地面沒有碰到，最近的 {at(u[0])} 和 {at(v[0])} 水平相隔 {d.min():.0f} 格', '補地板'))
    elif step.min() >= 1:
        n = int(step.min())
        out.append((BAD if n > 1 else DIM, f'兩邊的地面差 {n} 格高：{at(u[step.argmin()])} 和 {at(v[step.argmin()])}', '加半磚或台階' if n > 1 else '要跳一下；看是不是本來就有一階'))
    return out


def seam_slit(look):
    """One-block gaps between a block of the one building and a block of the other that one can look into"""
    kind, own, j = look.kind, look.own, look.j
    hard, free = HARD[kind], (kind == AIR) | (kind == SOFT)
    wall = hard & ~np.array([bool(LOOSE.search(n)) for n in look.world.short])[look.sid]
    A, B = wall & (own == j.ia), wall & (own == j.ib)
    slit = np.zeros(kind.shape, bool)
    for k in (0, 1, 2):
        slit |= free & (moved(A, 1, k) & moved(B, -1, k) | moved(B, 1, k) & moved(A, -1, k))
    for t in TEMPORARY:                                             # where such a wall goes, a door comes: no slit
        lo, hi = np.array(t['box'][:3]) - j.lo, np.array(t['box'][3:]) - j.lo + 1
        slit[tuple(slice(max(int(lo[k]), 0), max(int(hi[k]), 0)) for k in (1, 2, 0))] = False
    slit &= look.zone
    if not slit.any() or not len(look.a) + len(look.b):
        return []
    q, hit, _ = look.cast(np.concatenate([look.spread(v) for v in (look.a, look.b) if len(v)]))
    seen = np.zeros(kind.shape, bool)
    n = np.arange(q.shape[1])[None] < hit[:, None]
    seen[tuple(q[n].T)] = True
    out = []
    for c in groups(slit):
        P = c[:, [2, 0, 1]] + j.lo
        known = [g for g in NO_GAP if {j.a, j.b} == set(g['of']) and ((P >= g['box'][:3]) & (P <= g['box'][3:])).all()]
        if not known and (kind[tuple(c.T)] == AIR).sum() >= 3 and seen[tuple(c.T)].sum() >= 2:       # ivy or a tuft in it hides it
            out.append(f'{box_of(c[:, [2, 0, 1]] + j.lo)}（{len(c)} 格）')
    return [(BAD, f'兩棟之間有 1 格寬的縫，{len(out)} 處：' + '、'.join(out[:8]), '填起來')] if out else []


def seam_loose(world, look):
    """Pieces that touch nothing"""
    kind, sid, j = look.kind, look.sid, look.j
    c = (np.minimum(j.pa, j.pb) - j.lo, np.maximum(j.pa, j.pb) - j.lo)
    box = tuple(slice(max(int(c[0][k]) - 22, 0), int(c[1][k]) + 23) for k in (1, 2, 0))
    there = (kind != AIR) & (kind != WATER) & (kind != LAVA)
    there &= ~np.array([bool(UNSEEN.search(n)) for n in world.short])[sid]
    there, zone = there[box], look.zone[box]
    lab, n = ndimage.label(there, np.ones((3, 3, 3)))
    edge = np.unique(np.concatenate([lab[0].ravel(), lab[-1].ravel(), lab[:, 0].ravel(), lab[:, -1].ravel(), lab[:, :, 0].ravel(), lab[:, :, -1].ravel()]))
    out = []
    for i in np.setdiff1d(np.unique(lab[zone & there]), np.r_[0, edge]):
        p = np.argwhere(lab == i)
        if len(p) > 400:
            continue
        P = p[:, [2, 0, 1]] + [box[2].start, box[0].start, box[1].start] + j.lo
        if looked('懸空', j, P):
            continue
        names = collections.Counter(world.short[sid[box][tuple(p.T)]].tolist())
        out.append((BAD if len(p) <= 12 else DIM, f'懸空的一塊，{len(p)} 格（{"、".join(k for k, _ in names.most_common(2))}），{box_of(P)}', '拿掉或接到牆上'))
    return out


def seam_pipes(world, look):
    """Pipes that end in the air, and copper bands that stop where the other building begins while its wall goes on"""
    kind, own, sid, j, zone = look.kind, look.own, look.sid, look.j, look.zone
    near = np.argwhere(zone & (kind != AIR))
    short = world.short[sid[tuple(near.T)]]
    out = []
    pipe = np.array([bool(PIPE.match(n)) for n in world.short])[sid]
    ends = []
    for p, n in zip(near, short):
        if not PIPE.match(n) or 'end_cap' in n:
            continue
        axis = re.search(r'axis=(\w)', world.states[sid[tuple(p)]])
        if not axis:
            continue
        k = {'y': 0, 'z': 1, 'x': 2}[axis[1]]
        for d in (1, -1):
            q = p.copy()
            q[k] += d
            r = q.copy()
            r[k] += d
            if ((r >= 0) & (r < kind.shape)).all() and kind[tuple(q)] in (AIR, SOFT) and kind[tuple(r)] == AIR:
                side = [slice(max(v - 2, 0), v + 3) for v in q]
                side[k] = slice(q[k], q[k] + 1)
                if not pipe[tuple(side)].any():
                    ends.append(p)
    if ends:
        m = np.zeros(kind.shape, bool)
        m[tuple(np.array(ends).T)] = True
        for c in groups(m):
            if not looked('水管', j, c[:, [2, 0, 1]] + j.lo):
                out.append((DIM if len(c) < 3 else BAD, f'水管在交界斷頭，{box_of(c[:, [2, 0, 1]] + j.lo)}', '接到對面的水管，或加管口、轉進牆裡'))
    band = np.array([bool(BAND.search(n)) for n in world.short])[sid]
    solid = HARD[kind]
    for one, two in ((j.ia, j.ib), (j.ib, j.ia)):
        cut = np.zeros(kind.shape, bool)
        for k in (1, 2):
            for d in (1, -1):
                run = band & (own == one) & moved(band, -d, k) & moved(band, -2 * d, k)
                on = moved(solid & (own == two), d, k) & ~moved(band, d, k) & ~moved(band, 2 * d, k)
                air = np.zeros(kind.shape, bool)                    # the other wall's face has to show
                for o in (1, 2):
                    if o != k:
                        for e in (1, -1):
                            air |= moved(moved(~solid, d, k), e, o)
                cut |= run & on & air
        cut &= zone
        c = np.argwhere(cut)
        if len(c) >= 2:
            out.append((DIM, f'{world.names[one]} 的銅條到 {world.names[two]} 就停了，{len(c)} 處，{box_of(c[:, [2, 0, 1]] + j.lo)}', '看要不要接過去或轉角收尾'))
    return out


def seam_looks(world, look):
    """A floor or wall of wholly other blocks on the other side"""
    kind, own, sid, j = look.kind, look.own, look.sid, look.j
    if j.way in ('fly', 'drop') or not len(look.a) or not len(look.b):
        return []
    near = ndimage.maximum_filter(look.zone, 5)
    hard, air = HARD[kind], ~HARD[kind]
    top = hard & moved(air, 1, 0) & moved(air, 2, 0) & near
    side = hard & near & (moved(air, 1, 1) | moved(air, -1, 1) | moved(air, 1, 2) | moved(air, -1, 2))
    out = []
    for what, m in (('地板', top), ('牆面', side)):
        names = []
        for i in (j.ia, j.ib):
            c = collections.Counter()
            for n, k in zip(*np.unique(sid[m & (own == i)], return_counts=True)):
                c[world.short[n]] += int(k)
            names.append(c)
        if min(sum(c.values()) for c in names) < 12:
            continue
        fam = [collections.Counter() for _ in names]
        for c, f in zip(names, fam):
            for n, k in c.items():
                f[PLAIN.sub('', n)] += k
        share = sum(min(fam[0][n] / sum(fam[0].values()), fam[1][n] / sum(fam[1].values())) for n in fam[0])
        if share < .15:
            a, b = (c.most_common(1)[0][0] for c in names)
            out.append((DIM, f'{what}的材質在交界換掉：{j.a} 是 {a}，{j.b} 是 {b}', '看是不是兩區本來就不同'))
    return out


# ------------------------------------------------------------------ the command line

PARTS = dict(walk=check_walk, doors=check_doors, seams=check_seams, sight=check_sight)
TITLE = dict(walk='走得通', doors='門和機關', seams='接縫', sight='視線')


def show(name, rows, took):
    n = collections.Counter(r['verdict'] for r in rows)
    print(f'== {TITLE[name]}：通過 {n[OK]}、有問題 {n[BAD]}、看不出來 {n[DIM]}（{took:.0f} 秒）')
    for part in dict.fromkeys(r['part'] for r in rows):
        for v in (BAD, DIM, OK):
            for r in rows:
                if r['part'] == part and r['verdict'] == v:
                    print(f'{v}  [{part}] {r["where"]}｜{r["text"]}' + (f'｜建議：{r["tip"]}' if r['tip'] else ''))
    print(flush=True)


def main():
    sys.stdout.reconfigure(encoding='utf8')
    words = [a for a in sys.argv[1:] if not a.startswith('--')]
    opts = dict(a[2:].partition('=')[::2] for a in sys.argv[1:] if a.startswith('--'))
    if len(words) > 1 or set(words) - set(PARTS) - {'all'} or set(opts) - {'only', 'json'}:
        sys.exit(__doc__)
    began = time.time()
    todo = list(PARTS) if words in ([], ['all']) else words
    world = World(dress=set(todo) != {'seams'} and set(todo) != {'sight'})     # those two look at the walls behind the outer ones; `all` only makes sure of the file the others read
    if len(todo) == 1:
        door_cells(world)
        rows = PARTS[todo[0]](world, opts.get('only', ''))
        for r in rows:
            r.pop('joint', None)
        show(todo[0], rows, time.time() - began)
        out = {todo[0]: rows}
    else:
        del world
        World(dress=False)
        out, ran = {}, []
        for p in todo:
            f = os.path.join(tempfile.gettempdir(), f'mcslime_check_joins_{os.getpid()}_{p}.json')
            ran.append((p, f, subprocess.Popen([sys.executable, '-X', 'utf8', '-I', os.path.abspath(__file__), p, f'--json={f}'] + ([f'--only={opts["only"]}'] if 'only' in opts else []),
                                               stdout=subprocess.PIPE)))
        for p, f, run in ran:
            sys.stdout.write(run.communicate()[0].decode('utf8').replace('\r\n', '\n'))
            sys.stdout.flush()
            if not os.path.exists(f):
                sys.exit(f'{p} 沒有跑完')
            out.update(json.load(open(f, encoding='utf8')))
            os.remove(f)
        print(f'全部 {time.time() - began:.0f} 秒')
    if 'json' in opts:
        json.dump(out, open(opts['json'], 'w', encoding='utf8'), ensure_ascii=False, indent=1)
    sys.exit(int(any(r['verdict'] == BAD for rows in out.values() for r in rows)))


if __name__ == '__main__':
    main()
