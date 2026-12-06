"""Gordo shrine generator: writes data/mcslime/structure/gordo_shrine_<species>.nbt for every species with a Gordo.

Look: no brick ruins. The Gordo sits in a 1-block-deep crater whose ground is pressed flat, with a pushed-up rim of the
biome's ground and a few natural accents. The treasure pod faces the same way as the Gordo (north, yaw 180).
Placement (structure json start_height = -2): template y=0 is one block below the surface block, y=1 is surface level.

Run from the repo root:  python3 docs/art_spec_v7/gordo/make_shrines.py
"""
import gzip, io, json, math, os, random, struct, sys, zipfile

ROOT = 'src/main/resources'
OUT = f'{ROOT}/data/mcslime/structure'
SIZE = 13
C = 6  # centre block (6.5)

# ---------------------------------------------------------------- minimal NBT writer
def _s(b, v): b.write(struct.pack('>H', len(v.encode())) + v.encode())
def _w(b, t, v):
    if t == 1: b.write(struct.pack('>b', v))
    elif t == 3: b.write(struct.pack('>i', v))
    elif t == 5: b.write(struct.pack('>f', v))
    elif t == 6: b.write(struct.pack('>d', v))
    elif t == 8: _s(b, v)
    elif t == 9:
        it, items = v
        b.write(bytes([it])); b.write(struct.pack('>i', len(items)))
        for x in items: _w(b, it, x)
    elif t == 10:
        for k, (tt, vv) in v.items():
            b.write(bytes([tt])); _s(b, k); _w(b, tt, vv)
        b.write(b'\x00')
def nbt_bytes(root):
    b = io.BytesIO(); b.write(b'\x0a'); _s(b, ''); _w(b, 10, root); return gzip.compress(b.getvalue())

# ---------------------------------------------------------------- block names must exist
def vanilla_blocks():
    import glob
    jars = glob.glob('build/moddev/artifacts/minecraft-patched-*[0-9].jar')
    names = set()
    for j in jars:
        for n in zipfile.ZipFile(j).namelist():
            if n.startswith('assets/minecraft/blockstates/') and n.endswith('.json'):
                names.add('minecraft:' + n.split('/')[-1][:-5])
    return names
VANILLA = vanilla_blocks()

# ---------------------------------------------------------------- themes
THEMES = {
    'plains':   dict(floor='coarse_dirt', rim=['grass_block'] * 5 + ['coarse_dirt'], lump='grass_block', plants=['short_grass', 'dandelion', 'poppy', 'azure_bluet', 'oxeye_daisy']),
    'forest':   dict(floor='podzol', rim=['podzol', 'podzol', 'coarse_dirt', 'moss_block'], lump='podzol', plants=['fern', 'brown_mushroom', 'red_mushroom']),
    'mountain': dict(floor='gravel', rim=['stone', 'stone', 'cobblestone', 'andesite'], lump='cobblestone', plants=[]),
    'desert':   dict(floor='sandstone', rim=['sand'], lump='sand', plants=['dead_bush']),
    'badlands': dict(floor='terracotta', rim=['red_sand', 'red_sand', 'terracotta'], lump='red_sand', plants=['dead_bush']),
    'jungle':   dict(floor='mud', rim=['moss_block', 'moss_block', 'coarse_dirt'], lump='moss_block', plants=['fern', 'short_grass']),
    'snowy':    dict(floor='snow_block', rim=['snow_block', 'snow_block', 'stone'], lump='snow_block', plants=[]),
    'coast':    dict(floor='clay', rim=['sand', 'sand', 'gravel'], lump='sand', plants=[]),
}

# species -> (theme, accent function name)
SPECIES = {
    'pink': ('plains', 'flowers:pink_tulip'), 'cotton': ('plains', 'flowers:white_tulip'),
    'honey': ('forest', 'flowers:dandelion'), 'tabby': ('forest', 'flowers:fern'), 'flutter': ('forest', 'flowers:blue_orchid,allium,cornflower'),
    'rock': ('mountain', 'boulders'), 'crystal': ('mountain', 'amethyst'),
    'dervish': ('desert', 'dunes'), 'boom': ('badlands', 'magma'), 'quantum': ('desert', 'purple'),
    'tangle': ('jungle', 'flowers:fern,short_grass'), 'saber': ('snowy', 'icespikes'),
    'angler': ('coast', 'wet'), 'puddle': ('coast', 'wet'),
    'phosphor': ('coast', 'cavearch'), 'batty': ('badlands', 'batty'), 'hunter': ('forest', 'alcove'), 'ringtail': ('mountain', 'pillars'),
    'rad': ('mountain', 'radglow'), 'fire': ('badlands', 'fire'), 'mosaic': ('plains', 'tiles'),
    'yolky': ('plains', 'hay'), 'twin': ('forest', 'twinpillars'), 'sloomber': ('forest', 'dream'),
}

class Shrine:
    def __init__(self, species, theme, accent):
        self.species, self.accent = species, accent
        self.t = THEMES[theme]
        self.rng = random.Random(hash(species) & 0xffff + 17)
        self.rng.seed(sum(ord(c) * (i + 3) for i, c in enumerate(species)))
        self.blocks = {}   # (x,y,z) -> (name, props)
        self.pod = None

    def put(self, x, y, z, name, props=None):
        if 0 <= x < SIZE and 0 <= y < 9 and 0 <= z < SIZE:
            self.blocks[(x, y, z)] = (name, props or {})

    def build(self):
        t, rng = self.t, self.rng
        for x in range(SIZE):
            for z in range(SIZE):
                r = math.hypot(x - C, z - C)
                if r > 6.4: continue
                if r <= 3.7:                                   # the pressed-down crater (Gordo is ~3 blocks wide)
                    self.put(x, 0, z, t['floor'])
                    for y in range(1, 9): self.put(x, y, z, 'minecraft:air')
                else:                                          # ground-level rim with a few pushed-up lumps
                    self.put(x, 0, z, rng.choice(t['rim']))
                    self.put(x, 1, z, rng.choice(t['rim']))
                    if r > 4.6 and rng.random() < 0.38:
                        self.put(x, 2, z, t['lump'])
        # plants on the rim (only on blocks that can carry them)
        for (x, y, z), (n, _) in list(self.blocks.items()):
            if y == 1 and n in ('grass_block', 'podzol', 'moss_block', 'coarse_dirt', 'sand') and (x, 2, z) not in self.blocks and t['plants'] and rng.random() < 0.28:
                p = rng.choice(t['plants'])
                ok = (p in ('dead_bush',) and n == 'sand') or (p not in ('dead_bush',) and n != 'sand')
                if ok: self.put(x, 2, z, p)
        # default pod: inside the crater at the back (south) edge, window facing north like the Gordo
        self.pod = (C, 1, 9)
        getattr(self, 'acc_' + self.accent.split(':')[0])()
        px, py, pz = self.pod
        self.put(px, py, pz, 'mcslime:treasure_pod', {'facing': 'north'})

    # ---- accents --------------------------------------------------------------------------------
    def rim_cells(self, lo=5.0, hi=6.3):
        return [(x, z) for x in range(SIZE) for z in range(SIZE) if lo <= math.hypot(x - C, z - C) <= hi]

    def acc_flowers(self):
        kinds = self.accent.split(':')[1].split(',')
        for (x, z) in self.rim_cells(3.9, 6.3):
            if self.rng.random() < 0.3 and self.blocks.get((x, 1, z), ('',))[0] in ('grass_block', 'podzol', 'moss_block', 'coarse_dirt') and (x, 2, z) not in self.blocks:
                self.put(x, 2, z, 'minecraft:' + self.rng.choice(kinds) if False else self.rng.choice(kinds))
    def acc_boulders(self):
        for (x, z) in [(1, 4), (11, 8), (3, 11)]:
            for dx, dz in [(0, 0), (1, 0), (0, 1)]:
                self.put(x + dx, 2, z + dz, 'cobblestone'); 
            self.put(x, 3, z, 'stone')
    def acc_amethyst(self):
        for (x, z) in [(2, 4), (10, 4), (11, 8), (3, 10)]:
            self.put(x, 2, z, 'amethyst_block'); self.put(x, 3, z, 'amethyst_cluster', {'facing': 'up'})
    def acc_dunes(self):
        for (x, z) in self.rim_cells(5.2, 6.3):
            if self.rng.random() < 0.3: self.put(x, 2, z, 'sandstone')
    def acc_magma(self):
        for (x, z) in [(1, 7), (2, 9), (11, 5), (10, 3)]:
            self.put(x, 1, z, 'magma_block'); self.put(x, 2, z, 'blackstone')
    def acc_purple(self):
        for (x, z) in [(1, 5), (11, 6), (4, 11), (8, 1)]:
            self.put(x, 2, z, 'purple_terracotta'); self.put(x, 3, z, 'amethyst_cluster', {'facing': 'up'})
    def acc_icespikes(self):
        for (x, z, h) in [(1, 5, 3), (11, 7, 4), (3, 11, 2), (9, 1, 3)]:
            for y in range(2, 2 + h): self.put(x, y, z, 'packed_ice')
    def acc_wet(self):
        for (x, z) in self.rim_cells(5.0, 6.3):
            if self.rng.random() < 0.3: self.put(x, 1, z, 'light_blue_terracotta')
        for (x, z) in [(1, 6), (11, 6)]: self.put(x, 2, z, 'blue_ice')
    def acc_cavearch(self):          # Phosphor: a rocky cave mouth behind the Gordo, pod inside it
        for dy in range(1, 5):
            for x in (4, 8): self.put(x, dy, 11, 'stone')
        for x in range(4, 9): self.put(x, 5, 11, 'stone'); self.put(x, 5, 12, 'stone')
        for x in range(4, 9):
            for dy in range(1, 5): self.put(x, dy, 12, 'stone')
        for x in (3, 9): self.put(x, 1, 11, 'mossy_cobblestone'); self.put(x, 2, 11, 'mossy_cobblestone')
        for x in range(5, 8):
            for dy in range(1, 5): self.put(x, dy, 11, 'minecraft:air')
        self.put(5, 4, 11, 'moss_block'); self.put(7, 4, 11, 'moss_block')
        self.pod = (6, 1, 11)
    def acc_batty(self):             # Batty: scorched rock with magma, pod between blackstone
        for (x, z) in [(1, 6), (2, 8), (11, 6), (10, 8), (2, 3), (10, 3)]:
            self.put(x, 1, z, 'magma_block'); self.put(x, 2, z, 'blackstone')
        for (x, z) in [(1, 7), (11, 7)]:
            self.put(x, 2, z, 'blackstone'); self.put(x, 3, z, 'blackstone')
    def acc_alcove(self):            # Hunter: a rocky alcove on the west with small mushroom trees; pod tucked inside
        for z in range(3, 10):
            for y in range(1, 4): self.put(0, y, z, 'mossy_cobblestone'); self.put(1, y, z, 'stone' if y < 3 else 'mossy_cobblestone')
        for y in (1, 2): self.put(2, y, 3, 'stone'); self.put(2, y, 9, 'stone')
        for y in range(1, 4): self.put(2, y, 6, 'minecraft:air')
        for (x, z) in [(2, 11), (10, 2)]:
            self.put(x, 2, z, 'mushroom_stem'); self.put(x, 3, z, 'mushroom_stem')
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1): self.put(x + dx, 4, z + dz, 'red_mushroom_block')
        self.put(2, 2, 6, 'minecraft:air')
        self.pod = (2, 1, 6)
    def acc_pillars(self):           # Ringtail: a ring of stone pillars (it petrifies in daylight)
        for k in range(6):
            a = k * math.pi / 3 + 0.2
            x, z = C + round(5.6 * math.cos(a)), C + round(5.6 * math.sin(a))
            for y in range(2, 5): self.put(x, y, z, 'polished_andesite' if y < 4 else 'andesite')

    def acc_radglow(self):           # Rad: cracked stone with glowing green growth around the crater
        for (x, z) in [(1, 5), (2, 9), (11, 5), (10, 9), (6, 1)]:
            self.put(x, 2, z, 'moss_block'); self.put(x, 3, z, 'verdant_froglight')
        for (x, z) in self.rim_cells(4.7, 6.3):
            if self.rng.random() < 0.22: self.put(x, 1, z, 'green_terracotta')
    def acc_fire(self):              # Fire: scorched ground, magma veins and little campfires
        for (x, z) in [(1, 6), (2, 9), (11, 6), (10, 9), (6, 1)]:
            self.put(x, 1, z, 'magma_block'); self.put(x, 2, z, 'blackstone')
        for (x, z) in [(2, 4), (10, 4)]:
            self.put(x, 1, z, 'netherrack'); self.put(x, 2, z, 'campfire', {'lit': 'true', 'facing': 'north', 'signal_fire': 'false', 'waterlogged': 'false'})
        for (x, z) in self.rim_cells(4.7, 6.3):
            if self.rng.random() < 0.25: self.put(x, 1, z, 'basalt')
    def acc_tiles(self):             # Mosaic: a ring of coloured glazed-terracotta tiles pushed up out of the ground
        cols = ['red', 'yellow', 'lime', 'cyan', 'blue', 'magenta']
        for k in range(6):
            a = k * math.pi / 3 + 0.4
            x, z = C + round(5.3 * math.cos(a)), C + round(5.3 * math.sin(a))
            self.put(x, 2, z, cols[k] + '_glazed_terracotta')
            if k % 2 == 0: self.put(x, 3, z, cols[(k + 3) % 6] + '_stained_glass')
    def acc_hay(self):               # Yolky: a straw nest of hay bales around the crater
        for (x, z) in self.rim_cells(4.4, 6.0):
            if self.rng.random() < 0.55:
                self.put(x, 2, z, 'hay_block', {'axis': 'x' if (x + z) % 2 else 'z'})
        for (x, z) in [(2, 3), (10, 3)]: self.put(x, 3, z, 'hay_block', {'axis': 'y'})
    def acc_twinpillars(self):       # Twin: two birch pillars capped with pink and cyan glass (the twins)
        for (x, z, glass) in [(2, 5, 'pink_stained_glass'), (10, 5, 'light_blue_stained_glass')]:
            for y in range(2, 5): self.put(x, y, z, 'birch_log', {'axis': 'y'})
            self.put(x, 5, z, glass)
        for (x, z) in self.rim_cells(4.6, 6.3):
            if self.rng.random() < 0.18: self.put(x, 2, z, 'birch_leaves', {'persistent': 'true'})
    def acc_dream(self):             # Sloomber: soft wool clouds with purple glass, lanterns of sleep
        for (x, z) in [(1, 6), (11, 6), (3, 10), (9, 10), (6, 1)]:
            for dx, dz in [(0, 0), (1, 0), (0, 1)]: self.put(x + dx, 2, z + dz, 'white_wool')
            self.put(x, 3, z, 'purple_stained_glass')
        for (x, z) in self.rim_cells(4.7, 6.3):
            if self.rng.random() < 0.18: self.put(x, 2, z, 'lavender_placeholder' if False else 'purple_wool')

    # ---- output ---------------------------------------------------------------------------------
    def nbt(self):
        palette, index = [], {}
        def idx(name, props):
            full = name if ':' in name else 'minecraft:' + name
            key = (full, tuple(sorted((props or {}).items())))
            if key not in index:
                if full.startswith('minecraft:') and VANILLA and full not in VANILLA:
                    sys.exit(f'unknown vanilla block {full} ({self.species})')
                e = {'Name': (8, full)}
                if props: e['Properties'] = (10, {k: (8, v) for k, v in props.items()})
                index[key] = len(palette); palette.append(e)
            return index[key]
        blocks = []
        for (x, y, z), (n, p) in sorted(self.blocks.items()):
            blocks.append({'pos': (9, (3, [x, y, z])), 'state': (3, idx(n, p))})
        ent = {'pos': (9, (6, [C + 0.5, 1.0, C + 0.5])), 'blockPos': (9, (3, [C, 1, C])),
               'nbt': (10, {'id': (8, 'mcslime:gordo_slime'), 'Species': (8, self.species), 'Fed': (3, 0), 'Goal': (3, 30),
                            'PersistenceRequired': (1, 1), 'Rotation': (9, (5, [180.0, 0.0]))})}
        root = {'DataVersion': (3, 4325), 'size': (9, (3, [SIZE, 9, SIZE])),
                'palette': (9, (10, palette)),
                'blocks': (9, (10, [{k: v for k, v in b.items()} for b in blocks])),
                'entities': (9, (10, [{k: v for k, v in ent.items()}]))}
        return nbt_bytes(root)

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    only = sys.argv[1:] or list(SPECIES)
    for sp in only:
        theme, acc = SPECIES[sp]
        s = Shrine(sp, theme, acc); s.build()
        open(f'{OUT}/gordo_shrine_{sp}.nbt', 'wb').write(s.nbt())
        print(sp, theme, len(s.blocks), 'blocks')
