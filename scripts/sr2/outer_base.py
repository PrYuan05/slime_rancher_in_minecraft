"""What the buildings of the Grey Labyrinth stand on.

The rebuilt buildings ended in flat undersides high over the cloud sea. This script carries them down into it:
  stone houses    a shaft as wide as the house, set back by one block, with piers and flush copper bands (no ledge on it: nobody
                  can climb past a shut door on the outside)
  rock            mountains out of the clouds under the caves, the Dreamland's hills and the Terrarium; the lava caves are
                  closed up to one mountain with peaks over them, the glacier and the slimes' sanctuary get peaks too
SR2 has none of this (ours, asked for by the user on 2027-01-02).

Only air outside is filled; nothing is put before a window, where one walks, or where anything moves. It all goes into one file,
labyrinth/base.bin (LabyrinthBase.java reads it), solid: what cannot be seen is filled, so that the game draws no insides. Run this
after the buildings have changed, and outer_dress.py again afterwards.

  python -X utf8 -W ignore scripts/sr2/outer_base.py             write the file
  python -X utf8 -W ignore scripts/sr2/outer_base.py --list=F    only write the cells to F: [[x, y, z, state, building], ...]
  python -X utf8 -W ignore scripts/sr2/outer_base.py --again     after outer_dress.py: fill the hollows its walls have shut
  afterwards: outer_base_finish.py wells write, then bands write
  ... --from=DIR    take the world from DIR (kept by an earlier look at it) for quick trials
"""
import os, sys, re, json, glob, time, collections
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import numpy as np
from scipy import ndimage as nd
import check_joins as J
import outer_dress as O
from outer_dress import sh, noise, SMOOTH, COURSE, COPPER, ROUND, CROUND, CAVE, RED, WW, FACING, BLD, MAP, LAVA, say

FOOT = 20                                                           # the lowest row; the cloud sea lies at 28 and 31.5
PALE, VIOLET, ICE, DEEP, SNOW = 'mcslime:ss_ruin_stone_pale', 'mcslime:labyrinth_violet_rock', 'mcslime:labyrinth_glacier_ice', 'mcslime:labyrinth_deep_glacier_ice', 'mcslime:sr2_snow'
LILAC, TEAL = 'mcslime:labyrinth_lilac_moss', 'mcslime:labyrinth_teal_moss'
ROCK = re.compile(r'ss_ruin_stone_pale|sr2_cave|soft_rock|ss_cave_rock|boulder_rock|ash_rock|glacier_ice|violet_rock|moss|sr2_snow')

SHAFTS = dict(
    sky='tower_a tower_b tower_c tower_d tower_e sky_puzzle_tower lower_courtyard_a sky_mid_courtyard sky_lower_courtyard_b strand_exit_courtyard prisma_garden '
        'dream_vista_mills dream_huge_windmill dream_vista_gate dream_bells dream_main_court dream_entry_court dream_garden_entrance dream_windfarm dream_vista_windfarm dream_lost_lighthouse '
        'core_hall switchroom strand_hub_connection sky_broken_tower main_bridge dream_garden_hall dream_path_a dream_path_b dream_stabilizer dream_stabilizer_b dream_vista_bridge terr_far terr_hall'.split(),
    ww='ww_corridor ww_tower ww_pavilion ww_courtyard ww_lower_a ww_lower_b ww_lower_c ww_steel ww_water ww_upper'.split())
ROCK_TOO = ['ww_courtyard']                                          # its basin has a bed of rock, and no mountain stands under it
LEGS = dict(dream_vista_bridge=116, main_bridge=84)                  # bridges: only what stands at this height goes down, not what spans between
DREAM = ('dream_vista_hills dream_vista_windfarm dream_windfarm dream_windfarm_side dream_windfarm_front dream_pathway dream_lost_lighthouse dream_lighthouse_landing dream_lighthouse_gate dream_rotunda '
         'dream_main_court dream_entry_court dream_garden_entrance dream_small_courtyard dream_small_tower dream_switch_hut dream_gate dream_lighthouse_mid dream_maze dream_slime_sanctuary terr_gate').split()
GREEN = 'terr_museum terr_foyer terr_gazebo terr_bell terr_weeds terr_play terr_secrets terr_jungle terr_lab terr_gold terr_music'.split()
# (x, z, height of the peak, how far it reaches, how steep) over the roofs
PEAKS = dict(lava=[(384, 78, 184, 94), (370, 64, 168, 80), (238, -36, 172, 86), (250, -20, 160, 74), (322, 34, 148, 70), (352, 92, 142, 64), (262, 20, 130, 58)],
             ice=[(508, -46, 290, 112), (532, -30, 222, 66), (488, -58, 214, 56)],
             dream=[(-492, -462, 250, 74), (-476, -480, 236, 56)], strand=[(-280, 122, 172, 84), (-262, 104, 150, 60)])

def disk(r):
    a = np.hypot(*np.ogrid[-r:r + 1, -r:r + 1]); return a <= r + .3


class Base:
    def __init__(s, D):
        s.D, s.lo, s.names, s.states = D, np.array(D.lo), list(D.names), list(D.states)
        s.kind, s.own, s.sid, s.O = D.kind, D.own, D.sid, D.O
        s.y0 = FOOT - int(s.lo[1]); s.H, s.Z, s.X = s.kind.shape
        solid = s.own < 255; s.any = solid.any(0); s.bot = np.where(s.any, solid.argmax(0), 0); s.who = np.take_along_axis(np.asarray(s.own), s.bot[None], 0)[0]; s.who[~s.any] = 255
        st = np.take_along_axis(np.asarray(s.sid), s.bot[None], 0)[0]; rocky = np.array([bool(ROCK.search(v)) for v in s.states]); s.rocky = s.any & rocky[np.maximum(st, 0)]
        s.hard = ~np.asarray(D.free); s.ok = np.asarray(D.O) & np.asarray(D.clear) & (np.asarray(s.kind) == J.AIR) & ~np.asarray(D.no)
        # a court that hangs over the clouds without a floor stays open below
        first = np.zeros_like(s.any); gone = np.zeros_like(s.any)
        for y in range(s.y0, s.H): first |= ~gone & ~s.O[y] & ~s.hard[y] & ~s.any_hard(y); gone |= s.hard[y]
        s.open = first & ~s.any | first & (s.bot > s.y0 + 60) & False
        # before what one looks through, and where one walks in the open
        f = np.zeros_like(s.hard); P = np.asarray(D.floors) - s.lo; P = P[(P >= 0).all(1) & (P[:, 1] < s.H) & (P[:, 2] < s.Z) & (P[:, 0] < s.X)]; P = P[s.O[P[:, 1], P[:, 2], P[:, 0]]]; f[P[:, 1], P[:, 2], P[:, 0]] = True
        say('floors in the open', len(P)); s.keep = nd.maximum_filter(f, (1, 13, 13)); up = s.keep.copy()
        for h in range(1, 9): up[h:] |= s.keep[:-h]
        up[:-1] |= s.keep[1:]; s.keep = up; glass = np.asarray(s.kind) == J.CLEAR; glass &= ~np.array([bool(re.search('ice|grate|leaves', v.split('[')[0])) for v in s.states])[np.asarray(s.sid)]; near = nd.maximum_filter(glass, (7, 7, 7)); s.near_glass = near
        ray = glass.copy()
        for d in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            a = glass.copy()
            for _ in range(18): a = sh(a, 0, -d[0], -d[1]) & np.asarray(D.free); near |= a
        s.glass = nd.maximum_filter(near, (3, 3, 3)); s.out = {}; s.inside = np.zeros_like(s.hard); s.full = s.hard.copy(); s.count = collections.Counter()
        gone = np.zeros_like(s.any); mouth = np.zeros_like(s.any)   # rooms that lie open to the clouds below: what falls in there is to come out below
        for y in range(s.y0, s.H): gone |= s.hard[y]; mouth |= ~gone & np.asarray(D.room[y])
        s.mouth = nd.binary_dilation(mouth, iterations=2); s.chimney = np.zeros_like(s.any)

    def any_hard(s, y): return s.hard[:y].any(0) if y < 0 else np.zeros_like(s.any)

    def of(s, names): return np.isin(s.who, [s.names.index(n) for n in names])

    def owner(s, want):
        """the building each column belongs to, for the files"""
        i = nd.distance_transform_edt(~want, return_distances=False, return_indices=True); return s.who[i[0], i[1]]

    def lay(s, tag, body, state, own, glass):
        """the cells of `body` that can be seen; body(y) -> mask, state(y, mask) -> names"""
        rows = range(s.y0, min(s.H, 255 - int(s.lo[1]))); put = np.zeros_like(s.hard); keep = s.keep | (s.glass if glass else s.near_glass)
        for y in rows: put[y] = body(y) & s.ok[y] & ~keep[y]
        lab, c = nd.label(put); n = np.bincount(lab.ravel()); small = n < 1500; small[np.unique(lab[s.y0])] = False; small |= n < 30; small[0] = False; put &= ~small[lab]; del lab       # crumbs in the air
        full = s.full | put; s.full = full; seen = np.zeros_like(put)
        for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)): seen |= ~sh(full, *d, fill=True)
        seen[s.y0] &= False; seen &= put; s.inside |= put & ~seen; s.count[tag] += int(seen.sum())
        for y in rows:
            z, x = np.nonzero(seen[y])
            if not len(z): continue
            for X, Z, v, o in zip((x + s.lo[0]).tolist(), (z + s.lo[2]).tolist(), state(y, z, x, full), own[z, x].tolist()): s.out[X, int(y + s.lo[1]), Z] = (s.names[o], v)
        say(tag, 'filled', int(put.sum()), 'seen', int(seen.sum()))

    def rock(s, tag, names, mats, close, peaks=(), fill=False, seed=1, talus=46, least=40, wide=0., ribs=0., glass=False, abyss=False):
        """a mountain under `names` (fill: up to their roofs and between them). wide: blocks it has gained at the foot; ribs: how far its
        buttresses stand out; abyss: what lies open below stays so, the mountain goes round it; peaks: (x, z, height, how far its slopes reach in the clouds)"""
        w = s.of(names) & s.rocky if tag == 'dream' else s.of(names); w &= s.bot > s.y0 + 8; w = nd.binary_opening(w, np.ones((3, 3)))
        lab, c = nd.label(w, np.ones((3, 3))); n = np.bincount(lab.ravel()); w &= n[lab] >= least
        idx = [s.names.index(n) for n in names]; roof = np.zeros((s.Z, s.X), np.int32)
        if fill:
            m = np.isin(s.own, idx) & s.hard
            roof = np.where(m.any(0), s.H - 1 - m[::-1].argmax(0), 0); del m
        R = w | (roof > 0) if fill else w
        if close: R = R | nd.binary_closing(np.pad(R, close + 2), disk(close))[close + 2:-close - 2, close + 2:-close - 2]
        R &= ~s.open
        big = np.where(w, s.bot, 9999); k = max(close, 2); low = nd.minimum_filter(big, footprint=disk(k))
        top = np.where(w, s.bot - 1, np.where(R & (low < 9000), low - 3, 0)).astype(float)
        shape = w.shape; rough = noise(shape, 13, seed + 3); fine = noise(shape, 5, seed + 4); broad = noise(shape, 26, seed + 6)
        if fill:
            g = nd.minimum_filter(nd.maximum_filter(roof, footprint=disk(close)), footprint=disk(close)); g = nd.gaussian_filter(g.astype(float), 2); top = np.where(R, np.maximum(top, np.where(roof > 0, roof, g + 2 * noise(shape, 9, seed + 7))), 0)
        zz, xx = np.ogrid[:s.Z, :s.X]; high = np.zeros(shape)
        for px, pz, apex, far in peaks:                             # steep above, flatter towards the clouds, with ridges running down
            dx, dz = xx - (px - s.lo[0]), zz - (pz - s.lo[2]); a = np.arctan2(dz, dx); d = np.hypot(dx, dz) * (1 + .16 * broad)
            ridge = .5 * np.abs(np.sin(a * 2.5 + px + .035 * d)) + .5 * np.abs(np.sin(a * 4.5 + pz - .05 * d)); d = d * (1 + .34 * ridge)
            t = np.clip(1 - d / far, 0, 1); p = s.y0 + (apex - s.lo[1] - s.y0) * np.minimum(.4 * t ** 1.8 + .6 * t, .9 + .3 * (.4 * t ** 1.8 + .6 * t - .9)) + (6 * rough + 3 * fine + 5 * broad) * np.minimum(1, t * 4); high = np.maximum(high, np.where(t > 0, p, 0))
        other = s.any & ~np.isin(s.who, idx + [255]); high = np.where(nd.maximum_filter(other, (3, 3)) | s.open, 0, np.minimum(high, 252 - s.lo[1]))
        sd = np.where(R, -nd.distance_transform_edt(R), nd.distance_transform_edt(~R)); i = nd.distance_transform_edt(~R, return_distances=False, return_indices=True); rim = np.where(w, s.bot, low)[i[0], i[1]]; rim = np.where(rim > 9000, s.y0 + 60, rim)
        coarse = [noise(shape, 11, seed + 20 + j) for j in range(s.H // 24 + 3)]; flute = 1.5 * noise(shape, 7, seed + 1) + .9 * noise(shape, 3, seed + 2); rib = ribs * np.clip(1.15 - 2.2 * np.abs(broad + .35 * rough), -.35, 1)
        slope = np.minimum(talus - s.lo[1] + 11 * noise(shape, 24, seed + 5), rim - 14) + 4 * fine - 1.25 * np.maximum(sd - wide * .7, 0)
        say(tag, 'columns', int(w.sum()), 'closed', int(R.sum())); pipe = np.where(R & s.mouth & abyss, np.where(s.any, s.bot, s.H), 0); s.chimney |= pipe > 0
        def body(y):
            a, b = divmod(y, 24); wave = coarse[a] * (1 - b / 24) + coarse[a + 1] * b / 24; down = np.clip((rim - y - 5) / np.maximum(rim - s.y0, 1), 0, 1)
            edge = np.minimum(flute + 1.6 * wave - .6, 1.6) + (wide * down ** 1.2 + rib * np.minimum(1, down * 5)) * 1.; groove = .9 * (((y * 7 + 3 * (fine * 3).astype(int)) % 23) == 0)
            return ((sd <= edge - groove) & (y <= np.where(sd > 0, rim - 2 - 2.2 * np.maximum(sd - wide - ribs, 0) - 2 * (sd > 0), top)) | (sd > -6) & (y <= slope) | (y <= high)) & (y >= pipe)
        mottle = noise(shape, 8, seed + 9); soft = np.maximum(slope, high) + 1
        def state(y, z, x, full):
            up = ~full[min(y + 1, s.H - 1), z, x] & (y <= soft[z, x]); return mats(y + int(s.lo[1]), up, mottle[z, x], rough[z, x], fine[z, x])
        s.lay(tag, body, state, s.owner(R & s.of(names)), fill or bool(peaks))

    def shafts(s, kind, names):
        """piers and bands down to the clouds under the stone houses"""
        w = s.of(names) & (~s.rocky | s.of([n for n in ROCK_TOO if n in names])) & (s.bot > s.y0 + 8)
        for n in LEGS.keys() & set(names): w &= ~s.of([n]) | nd.binary_fill_holes(np.asarray(s.own[LEGS[n] - int(s.lo[1])]) == s.names.index(n))
        w = nd.binary_opening(w, np.ones((5, 5))); w = nd.binary_closing(np.pad(w, 4), np.ones((3, 3)))[4:-4, 4:-4] & ~s.open
        lab, c = nd.label(w); n = np.bincount(lab.ravel()); w &= n[lab] >= 60
        rim = np.where(w & s.any, s.bot, 9999); rim = np.where(w, np.minimum(rim, nd.minimum_filter(rim, 3)), 0); inner = nd.binary_erosion(w, np.ones((3, 3))); ring = w & ~inner; pier = np.zeros_like(w); lab, c = nd.label(w, np.ones((3, 3)))
        for j, q in enumerate(nd.find_objects(lab), 1):
            m = np.pad(lab[q] == j, 1)
            for path in outlines(m):
                n = len(path); k = max(3, round(n / 9)); 
                for t in range(k):
                    at = round(t * n / k)
                    for h in (-1, 0, 1): z, x = path[(at + h) % n]; pier[q[0].start + z - 1, q[1].start + x - 1] = True
        pier &= ring; say(kind, 'shafts', int(w.sum()), 'columns', int(pier.sum()), 'of', int(ring.sum()), 'in piers'); plan = inner | pier
        body = lambda y: plan & (y < np.where(w & s.any & (s.bot < 9999), np.maximum(s.bot, 0), rim))
        edge = w & ~nd.binary_erosion(w, np.ones((5, 5))); flat = np.zeros_like(w)                                         # a copper edge right under the house only where its foot is level for a stretch
        for v in np.unique(rim[edge]).tolist():
            lab, c = nd.label(edge & (rim == v), np.ones((3, 3))); n = np.bincount(lab.ravel()); n[0] = 0; flat |= n[lab] >= 24
        main = {}
        for n in names:
            o = s.names.index(n); m = (np.asarray(s.own[:, :, :]) == o); c = collections.Counter(s.states[i].split('[')[0] for i in np.asarray(s.sid)[m][::7].tolist()); main[o] = next((v for v, _ in c.most_common() if v in O.PLAIN['ww' if kind == 'ww' else 'sky'] or v == SMOOTH), SMOOTH); del m
        own = s.owner(w & s.of(names)); side = dict(sky=(COPPER, SMOOTH, CROUND, ROUND), ww=(COPPER, WW + 'wine_stone', CROUND, WW + 'wine_stone'))[kind]
        def state(y, z, x, full):
            out = []; p = pier[z, x]; f = {d: ~full[y, np.clip(z + d[1], 0, s.Z - 1), np.clip(x + d[0], 0, s.X - 1)] for d in O.DIRS}; under = np.where(flat[z, x] | (rim[z, x] - y > 2), rim[z, x] - y, 3); h = y + int(s.lo[1])
            bands = np.where((under == 2) | (h % 18 == 9) & (under > 6), 0, np.where((under == 1) | (h % 18 == 10) & (under > 5), 1, 2))
            for v in (0, 1):                                               # no crumbs of a band
                q = np.zeros((s.Z, s.X), bool); k = bands == v; q[z[k], x[k]] = True; lab, c = nd.label(q, np.ones((3, 3))); n = np.bincount(lab.ravel()); bands[k & (n[lab[z, x]] < 12)] = 2
            for i in range(len(z)):
                band = None if bands[i] == 2 else int(bands[i]); open_ = [d for d in O.DIRS if f[d][i]]; turn = None
                if p[i] and len(open_) == 2 and open_[0][0] and open_[1][1]: turn = FACING[open_[0][0], open_[1][1]]
                if band is None: v = (ROUND if turn else SMOOTH) if kind == 'sky' and p[i] else WW + 'lilac_stone' if p[i] else main.get(int(own[z[i], x[i]]), SMOOTH)
                else: v = side[band + 2] if turn else side[band]
                out.append(v + '[facing=%s]' % turn if turn and 'round_corner' in v else v)
            return out
        s.lay(kind + ' shafts', body, state, own, False)


    def skirt(s, tag, name, high, mats):
        """the lower edge of a court that stays open to the clouds goes down into them: what ends below `high` is carried on, or one could slip out under it, round every door"""
        w = s.of([name]) & (s.bot <= high - int(s.lo[1])) & (s.bot > s.y0); w = nd.binary_closing(np.pad(w, 2), np.ones((3, 3)))[2:-2, 2:-2]; rim = np.where(w & s.any, s.bot, high - int(s.lo[1])); flat = np.zeros(w.shape)
        s.chimney &= ~w; s.lay(tag, lambda y: w & (y < rim), lambda y, z, x, full: mats(y + int(s.lo[1]), np.zeros(len(z), bool), flat[z, x], flat[z, x], flat[z, x]), s.owner(w), False); return w, rim

    def pits(s, times=60):
        """fills what one could fall into between a mountain and a wall and not get out of again on foot, up to where one can"""
        from scipy.sparse import csr_matrix
        from scipy.sparse.csgraph import breadth_first_order
        H, Z, X = s.hard.shape; full = s.full; flat = full.reshape(H, -1); shut = ~np.asarray(s.D.free); may = (np.asarray(s.kind) == J.AIR) & ~np.asarray(s.D.no) & ~s.chimney & ~nd.maximum_filter(np.asarray(s.kind) == J.CLEAR, (3, 5, 5))
        based = (full & shut ^ full).reshape(H, -1).copy(); safe = np.zeros(H * Z * X, bool); P = np.asarray(s.D.floors) - s.lo; P = P[(P >= 0).all(1) & (P[:, 1] < H) & (P[:, 2] < Z) & (P[:, 0] < X)]; safe[P[:, 1] * (Z * X) + P[:, 2] * X + P[:, 0]] = True; w = nd.maximum_filter(safe.reshape(H, Z, X), (1, 5, 5)); w[1:] |= w[:-1]; w[2:] |= w[:-2]; may = (may & ~w).reshape(H, -1); del w; low = 24 - int(s.lo[1])
        for turn in range(times):
            y, c = np.nonzero(flat[:-2] & ~flat[1:-1] & ~flat[2:]); y = y + 1; o = np.lexsort((y, c)); y, c = y[o], c[o]; key = c.astype(np.int64) * 512 + y; n = len(y); free = lambda yy, cc: ~flat[np.minimum(yy, H - 1), cc]; src, dst = [], []; gone = (y <= low) | safe[y * (Z * X) + c]
            for d in (1, -1, X, -X):
                k = c + d; fine = (k >= 0) & (k < Z * X) & ((d % X == 0) | ((k // X) == (c // X)))
                for up in (0, 1):
                    m = fine & (free(y + 2, c) if up else True); i = np.flatnonzero(m); i = i[free(y[i] + up, k[i]) & free(y[i] + up + 1, k[i])]; j = np.searchsorted(key, k[i].astype(np.int64) * 512 + y[i] + up, 'right') - 1; hit = (j >= 0) & (c[np.maximum(j, 0)] == k[i]); gone[i[~hit]] = True      # nothing below: into the clouds
                    src.append(i[hit]); dst.append(j[hit])
            src, dst = np.concatenate(src), np.concatenate(dst); g = np.flatnonzero(gone); back = csr_matrix((np.ones(len(src) + len(g), np.int8), (np.r_[dst, np.full(len(g), n)], np.r_[src, g])), shape=(n + 1, n + 1)); got = breadth_first_order(back, n, return_predecessors=False); ok = np.zeros(n + 1, bool); ok[got] = True
            bad = ~ok[:n]; both = csr_matrix((np.ones(len(src), np.int8), (src, dst)), shape=(n, n)); b = np.flatnonzero(bad)
            if not len(b): break
            from scipy.sparse.csgraph import connected_components
            lab = connected_components(both[b][:, b], directed=False)[1]; ours = np.zeros(lab.max() + 1, bool); ours[lab[based[y[b] - 1, c[b]]]] = True; b = b[ours[lab]]; can = b[may[y[b], c[b]]]
            if turn % 5 == 0 or not len(can): say('pits, turn', turn, 'cells one cannot leave', len(b), 'to fill', len(can))
            if not len(can): break
            for yy, cc in zip(y[can].tolist(), c[can].tolist()):
                below = (cc % X + int(s.lo[0]), yy - 1 + int(s.lo[1]), cc // X + int(s.lo[2])); v = s.out.get(below)
                if v is None: v = next((s.out[q] for q in ((below[0] + a, below[1] + h, below[2] + e) for h in (1, 0) for a, e in ((1, 0), (-1, 0), (0, 1), (0, -1))) if q in s.out), None)
                if v is None: i = int(np.asarray(s.own).reshape(H, -1)[yy - 1, cc]); v = (s.names[i] if i < len(s.names) else s.names[0], PALE)
                s.out[below[0], below[1] + 1, below[2]] = (v[0], v[1].split('[')[0] if 'round_corner' not in v[1] else SMOOTH)
            flat[y[can], c[can]] = True; based[y[can], c[can]] = True; s.count['pits'] += len(can)
        left = collections.Counter(); ex = {}
        for yy, cc in zip(y[b].tolist(), c[b].tolist()): k = (cc % X // 12, cc // X // 12); left[k] += 1; ex.setdefault(k, (cc % X + int(s.lo[0]), yy + int(s.lo[1]), cc // X + int(s.lo[2])))
        say('pits left', sum(left.values()) if len(b) else 0, [(ex[k], n) for k, n in left.most_common(20)])


def outlines(m):
    """the cells right inside the outline of a shape, in order round it (Moore's way), for the outside only"""
    z, x = np.argwhere(m)[0]; ring = [(0, -1), (-1, -1), (-1, 0), (-1, 1), (0, 1), (1, 1), (1, 0), (1, -1)]; path = [(z, x)]; came = 0; start = None
    for _ in range(20000):
        for t in range(1, 9):
            k = (came + t) % 8; a, b = path[-1][0] + ring[k][0], path[-1][1] + ring[k][1]
            if 0 <= a < m.shape[0] and 0 <= b < m.shape[1] and m[a, b]: break
        else: return [path]
        if start is None: start = (path[0], (a, b))
        elif (path[-1], (a, b)) == start: path.pop(); return [path]
        path.append((a, b)); came = (k + 5) % 8 if k % 2 == 0 else (k + 4 + 1) % 8 - 0
        came = (k + 4) % 8
    return [path]


def lava(y, up, mottle, rough, fine):
    red = (y < 66 + 12 * rough + 6 * fine) | (mottle > .62); return [RED if r else CAVE for r in red]
def pale(moss):
    return lambda y, up, mottle, rough, fine: [moss if u and m > -.35 else PALE for u, m in zip(up, mottle)]
def violet(y, up, mottle, rough, fine): return [TEAL if u and m > -.2 else VIOLET for u, m in zip(up, mottle)]
def cave(y, up, mottle, rough, fine): return ['mcslime:ss_cave_rock'] * len(up)
def ice(y, up, mottle, rough, fine):
    return [SNOW if u and (y > 150 or m > .1) else PALE if y < 104 + 16 * r + 7 * f else DEEP if m > .15 + .5 * (y < 150) else ICE for u, m, r, f in zip(up, mottle, rough, fine)]


def base(D):
    """{(x, y, z): (building, state)}"""
    B = Base(D); glacier = ['terr_glacier', 'terr_iceage', 'terr_ice_hall']
    for k, names in SHAFTS.items(): B.shafts(k, names)
    B.rock('lava', [n for n in LAVA if n != 'lava_exit_tunnel'], lava, 9, PEAKS['lava'], fill=True, seed=100, wide=7, ribs=2)
    B.rock('exit', ['sky_lava_exit'], cave, 4, seed=600, wide=5, ribs=3)
    B.rock('strand', ['ww_strand'], violet, 3, PEAKS['strand'], seed=200, wide=4, ribs=2, abyss=True); B.skirt('strand skirt', 'ww_strand', 48, violet)
    B.rock('ice', glacier, ice, 4, PEAKS['ice'], fill=True, seed=400, wide=10, ribs=3)
    B.rock('green', GREEN, pale(TEAL), 8, seed=300, talus=62, wide=14, ribs=6)
    B.rock('dream', DREAM, pale(LILAC), 4, PEAKS['dream'], seed=500, wide=7, ribs=4)
    B.pits(); say(len(B.out), 'cells', dict(B.count)); return B


def write(B):
    """base.bin: number of blocks, their names (0 is the filling); number of chunks; each its x, z, number of runs, and the runs as
    block << 24 | height << 16 | lowest y << 8 | z << 4 | x"""
    import gzip, struct
    names = [SMOOTH] + sorted({v[1] for v in B.out.values()}); num = {n: i for i, n in enumerate(names)}; V = np.zeros(B.hard.shape, np.uint8); V[B.inside] = 1
    P = np.array(list(B.out)) - B.lo; V[P[:, 1], P[:, 2], P[:, 0]] = [num[v[1]] + 1 for v in B.out.values()]
    z, x = np.nonzero(V.any(0)); C = np.pad(V[:, z, x], ((1, 1), (0, 0))).T; i, a = np.nonzero(C[:, 1:] != C[:, :-1]); last = np.r_[i[1:] != i[:-1], True]; v = C[i, a + 1]; high = np.r_[a[1:], 0] - a; ok = ~last & (v > 0)
    i, a, v, high = i[ok], a[ok], v[ok].astype(np.int64) - 1, high[ok]; X, Z = x[i] + int(B.lo[0]), z[i] + int(B.lo[2]); r = v << 24 | high << 16 | (a + int(B.lo[1])) << 8 | (Z & 15) << 4 | X & 15; assert high.max() < 256 and (a + B.lo[1]).min() >= 0
    k = (X >> 4) * 4096 + (Z >> 4); o = np.lexsort((r & 65535, k)); k, r, X, Z = k[o], r[o], X[o] >> 4, Z[o] >> 4; cut = np.r_[np.flatnonzero(np.r_[True, k[1:] != k[:-1]]), len(k)]
    raw = bytes([len(names)]) + b''.join(struct.pack('>H', len(n)) + n.encode() for n in names) + struct.pack('>i', len(cut) - 1) + b''.join(struct.pack('>hhi', int(X[p]), int(Z[p]), int(q - p)) + r[p:q].astype('>u4').tobytes() for p, q in zip(cut, cut[1:]))
    open(J.BASE, 'wb').write(gzip.compress(raw, 9, mtime=0)); say('base.bin', os.path.getsize(J.BASE), 'bytes,', len(r), 'runs,', len(cut) - 1, 'chunks,', names)


def again(turns=8):
    """once the outer walls stand (outer_dress.py) some gaps are shut that one could leave a hollow by: fills the hollows beside the mountains that one
    cannot get out of on foot, each up to one below the lowest edge one falls in from. By the joint checker's own walk, on the whole world"""
    from scipy.sparse import csr_matrix
    from scipy.sparse.csgraph import breadth_first_order, connected_components
    spots = json.load(open(MAP, encoding='utf-8')); spots = {(x + a, z + b): y for k in ('slimes', 'forage') for x, y, z in (v['at'] for v in spots[k]) for a in (-1, 0, 1) for b in (-1, 0, 1)}      # where slimes come up or something grows: never filled
    for turn in range(turns):
        w = J.World(); J.door_cells(w); s, _ = J.whole(w); g = s.steps(); n, k = connected_components(g, connection='strong'); a, b = g.nonzero(); across = k[a] != k[b]
        good = np.unique(np.r_[np.flatnonzero(s.void | (s.xyz[:, 1] <= 24)), np.concatenate(list(J.main_floor(w, s).values()))]).astype(int)          # one gets away where one comes to a way or falls into the clouds
        m = len(s.xyz); back = csr_matrix((np.ones(len(a) + len(good), np.int8), (np.r_[b, np.full(len(good), m)], np.r_[a, good])), shape=(m + 1, m + 1)); got = breadth_first_order(back, m, return_predecessors=False)
        leaves = np.zeros(n, bool); leaves[k[got[got < m]]] = True; pit = ~leaves; drop = np.full(n, np.inf); i = np.flatnonzero(across & pit[k[b]]); np.minimum.at(drop, k[b[i]], (s.h[a[i]] - s.h[b[i]]) / 2)
        up = np.full(n, np.inf)
        for _ in range(200):                                        # how high a hollow would fill before it runs over to where one gets away, through other hollows too
            was = up.copy(); np.minimum.at(up, k[b[i]], np.maximum(s.h[a[i]] / 2, np.where(pit[k[a[i]]], up[k[a[i]]], -np.inf)))
            if (was == up).all(): break
        Q, C, pal = J.base_cells(); mine = dict(zip(map(tuple, Q.tolist()), C.tolist())); inner = set(map(tuple, J.base_cells(True)[0].tolist())); full = set(map(tuple, w.pos[w.kind != J.AIR].tolist())) | inner; P = s.xyz; by = lambda x, y, z: next((mine[q] for q in ((x, y - 1, z), (x - 1, y, z), (x + 1, y, z), (x, y, z - 1), (x, y, z + 1)) if q in mine), None)
        on = np.zeros(len(P), bool); q = np.flatnonzero(pit[k]); on[q] = [by(*v) is not None and tuple(v) not in inner for v in P[q].tolist()]   # on the mountain or right beside it
        share = np.bincount(k, on, n) / np.bincount(k, minlength=n); todo = np.flatnonzero(pit[k] & on & (share[k] > .3)); new = {}; groups, open_ = collections.Counter(), collections.Counter()
        for j in todo.tolist():
            x, y, z = P[j].tolist(); c = int(k[j]); top = int(np.ceil(up[c])) - 1 if np.isfinite(up[c]) else next((h for h in range(y + 1, y + 13) if (x, h, z) in full), None); what = pal[by(x, y, z)]; groups[c] += 1
            what = SMOOTH if 'round_corner' in what or 'copper' in what else what
            if top is None: open_[c] += 1; continue                  # nobody falls in on foot and nothing closes it above: stones put in would only grow into a thin tower
            for h in range(y, max(top, y + 1)):
                if (x, h, z) in full or -2 < h - spots.get((x, z), 999) < 3: break
                new[x, h, z] = what
        say('again, turn', turn, 'hollows', len(groups), 'places', len(todo), 'cells to fill', len(new), 'left open', len(open_), sum(open_.values()), [tuple(P[np.flatnonzero(k == c)[0]].tolist()) for c, _ in open_.most_common(6)], [(tuple(P[np.flatnonzero(k == c)[0]].tolist()), v, None if np.isinf(drop[c]) else float(drop[c])) for c, v in groups.most_common(8)])
        if not new or len(new) > 200000: break                      # more than that is no hollow: something is wrong
        add(new)


def add(new, over=False):
    """puts more cells into base.bin; over=True also changes cells that are there already"""
    import gzip, struct
    raw = gzip.decompress(open(J.BASE, 'rb').read()); i, pal = 1, []
    for _ in range(raw[0]): n = int.from_bytes(raw[i:i + 2], 'big'); pal.append(raw[i + 2:i + 2 + n].decode()); i += 2 + n
    n, i, runs = int.from_bytes(raw[i:i + 4], 'big'), i + 4, {}
    for _ in range(n): cx, cz, k = struct.unpack_from('>hhi', raw, i); runs[cx, cz] = np.frombuffer(raw, '>u4', k, i + 8).astype(np.int64); i += 8 + 4 * k
    by = collections.defaultdict(list)
    for (x, y, z), v in new.items():
        if v not in pal[1:]: pal.append(v)
        by[x >> 4, z >> 4].append((x & 15, y, z & 15, pal.index(v, 1)))
    for c, cells in by.items():
        V = np.zeros((258, 256), np.int32); r = runs.get(c, np.zeros(0, np.int64))
        for v in r.tolist(): V[(v >> 8 & 255) + 1:(v >> 8 & 255) + (v >> 16 & 255) + 1, v & 255] = (v >> 24) + 1
        for x, y, z, v in cells: V[y + 1, z << 4 | x] = (0 if over else V[y + 1, z << 4 | x]) or v + 1
        out = []
        for col in np.flatnonzero(V.any(0)).tolist():
            a = np.flatnonzero(np.diff(V[:, col])); out += [(int(V[p + 1, col]) - 1) << 24 | (q - p) << 16 | p << 8 | col for p, q in zip(a[:-1].tolist(), a[1:].tolist()) if V[p + 1, col]]
        runs[c] = np.array(sorted(out, key=lambda v: v & 65535), np.int64)
    raw = bytes([len(pal)]) + b''.join(struct.pack('>H', len(v)) + v.encode() for v in pal) + struct.pack('>i', len(runs)) + b''.join(struct.pack('>hhi', *c, len(r)) + r.astype('>u4').tobytes() for c, r in sorted(runs.items()))
    open(J.BASE, 'wb').write(gzip.compress(raw, 9, mtime=0)); say('base.bin', os.path.getsize(J.BASE), 'bytes,', len(new), 'cells more')


class Kept:
    """the world as an earlier run kept it"""
    def __init__(s, folder):
        m = json.load(open(os.path.join(folder, 'meta.json'))); s.lo, s.names, s.states = m['lo'], m['names'], m['states']
        for n in ('kind', 'own', 'sid', 'free', 'O', 'clear', 'no', 'room', 'floors'): setattr(s, n, np.load(os.path.join(folder, n + '.npy'), mmap_mode=None if n != 'sid' else 'r'))


def fresh():
    w = J.World(dress=False, base=False); J.door_cells(w); D = O.Dress(w); D.names, D.states = w.names, w.states.tolist(); s, _ = J.whole(w)
    D.floors = s.xyz[s.walk_from(np.array(sorted({int(i) for v in J.main_floor(w, s).values() for i in v})))]; return D


if __name__ == '__main__':
    arg = {a.split('=')[0]: a.split('=', 1)[-1] for a in sys.argv[1:]}
    if '--again' in arg: again(); sys.exit()
    B = base(Kept(arg['--from']) if '--from' in arg else fresh())
    if '--list' in arg: json.dump([[*c, v[1], v[0]] for c, v in sorted(B.out.items())], open(arg['--list'], 'w'))
    else: write(B)
