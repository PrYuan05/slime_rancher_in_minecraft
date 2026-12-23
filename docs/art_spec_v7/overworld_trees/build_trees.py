"""主世界四區的戶外樹：圓的樹幹、樹枝、樹根（樹葉用原本的樹葉方塊）。

繪製前設定卡
1. 這是什麼：四區野生樹的木頭部分，每個樹形拆成一格一格的方塊，每格一個模型，可以單獨砍。
2. 特性：樹皮順著樹幹走的直紋，腳邊粗、梢頭細，彎的地方是斜放的長條，不是階梯。
3. 參照：SR2 場景檔的樹（FieldsTree、fieldsTreeBonsai、magmaTree、overgrownTree、icetree、magmaPalmTree），70%，1 m = 11.2 px。
   中心線和樹冠佔到的格子存在 trees.json。
4. 原版基準：粗細只用原版的三種寬度：1 格（16 px）、半格（8 px）、柵欄寬（4 px）。
樹皮：每種樹直接用它自己的原木樹皮（rf_bonsai_log 等，五個深淺的紋），順著樹幹一路接下去，16 texel／格。

    python docs/art_spec_v7/overworld_trees/build_trees.py [--check]
"""
import importlib.util
import json
import math
import re
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path[:0] = [str(HERE.parent / 'labyrinth')]
s = importlib.util.spec_from_file_location('ember_parts', HERE.parent / 'ember_gate/build_gate_parts.py')
ember = importlib.util.module_from_spec(s)
s.loader.exec_module(ember)
from sky_kit import El, flicker, rot, save  # noqa: E402

JAVA = ROOT / 'src/main/java/com/pryuan/mcslime/world/terrain/TreeShapesData.java'
# block: (its log, how much lighter, [shapes]); the shapes' order is the order of the block's parts
KINDS = {
    'rf_bonsai_tree': ('rf_bonsai_log', 0, ['bonsai_1', 'bonsai_2', 'bonsai_3']),
    'ev_charwood_tree': ('ev_charwood_log', 0.6, ['ash_1', 'ash_2']),
    'ss_umbrella_tree': ('ss_mangrove_wood', -0.6, ['umbrella_1', 'umbrella_2', 'umbrella_3']),
    'crimson_spruce_tree': ('crimson_spruce_log', 0, ['spruce_1', 'spruce_2', 'spruce_3', 'spruce_4']),
    'rf_cypress_tree': ('rf_cypress_log', 0, ['cypress_1', 'cypress_2', 'cypress_3']),
    'ev_amber_tree': ('ev_amber_log', 0, ['cypress_1', 'cypress_2', 'cypress_3']),
    'ev_palm_tree': ('ev_palm_log', 0, ['palm_1', 'palm_2']),
    'magma_palm_tree': ('magma_palm_log', 0, ['palm_3', 'palm_4', 'dwarf_1']),
    'redwood_tree': ('redwood_log', 0, ['spire_1', 'spire_2', 'round_1', 'round_2']),
    'aurora_pine_tree': ('aurora_pine_log', 0, ['aurora_1']),
}
DROPS = {'ss_umbrella_tree': 'ss_puffball_log'}                       # the others drop the log they are painted after
SOLID = {'ev_charwood_tree'}                                      # their leaves hide each other's faces already
GRAIN = lambda P, L, N, tags: 0.8 * np.sin(np.round(L[..., 0] + L[..., 2]) * 2.1 + 0.25 * np.sin(P[..., 1] * 0.33)) - 0.3


def bark(t, log, seed):
    """The log's own bark on every face, running on along the trunk from bar to bar (the baked tones only had two shades)."""
    src = np.asarray(Image.open(ROOT / f'src/main/resources/assets/mcslime/textures/block/{log}.png').convert('RGB'))
    for r in t.rects:
        e = t.els[r.cube.idx]
        turn = ('north', 'east', 'south', 'west').index(r.face) if r.face in ('north', 'east', 'south', 'west') else 0
        if r.face in ('up', 'down'):
            v = np.arange(-1, r.ph + 1)
        else:
            v = np.round(-(e.at + e.h[1]) + np.arange(-1, r.ph + 1)).astype(int)
        u = np.arange(-1, r.pw + 1) + (turn * 2 + e.side) * 5 + seed * 3
        t.rgba[r.py - 1:r.py + r.ph + 1, r.px - 1:r.px + r.pw + 1, :3] = src[np.ix_(v % len(src), u % src.shape[1])]


def width(r):
    """A vanilla width: a whole block, half of one, or a fence post's."""
    return 16 if r >= 6 else 8 if r >= 2.7 else 4


def simple(p, eps):
    """The fewest points that keep the line within eps."""
    if len(p) < 3:
        return p
    a, d = p[0, :3], p[-1, :3] - p[0, :3]
    t = np.clip((p[:, :3] - a) @ d / (d @ d + 1e-9), 0, 1)
    e = np.linalg.norm(p[:, :3] - a - t[:, None] * d, axis=1)
    i = e.argmax()
    return np.array([p[0], p[-1]]) if e[i] < eps else np.r_[simple(p[:i + 1], eps)[:-1], simple(p[i:], eps)]


def curve(p):
    """A smooth line through the points, one every px or so, with its thickness."""
    q, r = p[:, :3], p[:, 3]
    if len(p) < 3:
        return p
    t = np.r_[0, np.cumsum(np.sqrt(np.linalg.norm(np.diff(q, axis=0), axis=1)))]
    sl, out = np.gradient(q, t, axis=0), []
    for i in range(len(q) - 1):
        f, h = np.linspace(0, 1, 30, endpoint=False)[:, None], t[i + 1] - t[i]
        c = (1 + 2 * f) * (1 - f) ** 2 * q[i] + f * (1 - f) ** 2 * h * sl[i] + f * f * (3 - 2 * f) * q[i + 1] + f * f * (f - 1) * h * sl[i + 1]
        out.append(np.c_[c, r[i] + (r[i + 1] - r[i]) * f])
    return np.vstack(out + [p[-1:]])


def tube(p, first):
    """Bars along the line: a fence post's width is one square bar, wider ones two crossed ones (eight sides)."""
    c = curve(np.array(p, float))
    c = c[np.r_[True, np.linalg.norm(np.diff(c[:, :3], axis=0), axis=1) > 1e-6]]
    w = [width(r) for r in c[:, 3]]
    if first:                                                       # a trunk only gets thinner on its way up
        for i in range(len(w) - 2, -1, -1):
            w[i] = max(w[i], w[i + 1])
    s = np.r_[0, np.cumsum(np.linalg.norm(np.diff(c[:, :3], axis=0), axis=1))]
    if sum(b - a for a, b, v in zip(s, s[1:], w) if v == 16) < 28:      # a whole block's width for less than a block reads as a stump under a pole
        w = [min(v, 8) for v in w]
    runs, a = [], 0
    for i in range(1, len(c) + 1):
        if i == len(c) or w[i] != w[a]:
            runs.append((w[a], a, min(i, len(c) - 1)))
            a = i
    P, W = [c[0, :3]], []
    for wide, a, b in runs:
        if b <= a:
            continue
        line = simple(c[a:b + 1], 1.2 if wide > 4 else 2.4)
        for u, v in zip(line, line[1:]):
            n = max(1, math.ceil(np.linalg.norm(v[:3] - u[:3]) / (15 if wide > 4 else 27)))
            for k in range(n):
                P.append(u[:3] + (v[:3] - u[:3]) * (k + 1) / n)
                W.append(wide)
    out, side = [], None
    S = np.r_[0, np.cumsum(np.linalg.norm(np.diff(np.array(P), axis=0), axis=1))]
    D = [(P[i + 1] - P[i]) / max(np.linalg.norm(P[i + 1] - P[i]), 1e-9) for i in range(len(W))]
    for i, wide in enumerate(W):
        d, ln = D[i], np.linalg.norm(P[i + 1] - P[i])
        if ln < 0.6:
            continue
        side = (np.cross(d, (0, 0, 1)) if abs(d[2]) < .8 else np.cross(d, (1, 0, 0))) if side is None else side
        side = side - d * (side @ d)
        side /= np.linalg.norm(side)
        m = np.column_stack([side, d, np.cross(side, d)])
        over = wide * 0.3
        L = min(31, math.ceil(ln + over))
        at = P[i] + d * (ln / 2) + (8, 0, 8)
        bend = lambda j: not 0 <= j < len(W) or W[j] != wide or D[j] @ d < 0.985
        faces = 'north south east west' + (' down' if bend(i - 1) and i else '') + (' up' if bend(i + 1) else '')
        thin = 0.35 * (i % 2)                                       # neighbours' faces never lie in one plane
        if wide == 4:
            out.append(El(at, (4 - thin, L, 4 - thin), m, 'stone', faces, tag='4'))
            out[-1].at, out[-1].side = (S[i] + S[i + 1]) / 2, 0      # how far along the line, which of the crossed bars: for the bark
            continue
        a = {8: 7.4, 16: 14.8}[wide] - thin
        for b in range(2):
            out.append(El(at, (a - .3 * b, L - .6 * b, a - .3 * b), m @ rot(y=45 * b), 'stone', faces, tag=str(wide)))
            out[-1].at, out[-1].side = (S[i] + S[i + 1]) / 2, b
    return out


def reach(e):
    """The box round a turned bar."""
    h = np.abs(e.m) @ e.h
    return e.c - h, e.c + h


def joined(leaves, wood, around):
    """The leaves that hold on to the wood, side to side: a sprig that does not is dropped, a bigger piece gets a bridge of leaves."""
    leaves = set(leaves)
    while True:
        on = {c for c in leaves if any(n in wood for n in around(c))}
        new = set(on)
        while new:
            new = {n for c in new for n in around(c) if n in leaves} - on
            on |= new
        loose = leaves - on
        if not loose:
            return leaves
        piece = {min(loose)}
        new = set(piece)
        while new:
            new = {n for c in new for n in around(c) if n in loose} - piece
            piece |= new
        if len(piece) < 4:
            leaves -= piece
            continue
        way, new = {c: None for c in sorted(piece)}, sorted(piece)
        end = None
        while end is None:
            nxt = []
            for c in new:
                for n in around(c):
                    if n[1] < 1 or n in way:
                        continue
                    way[n] = c
                    nxt.append(n)
                    if n in on or n in wood:
                        end = end or n
            new = nxt
        while end is not None:
            if end not in wood:
                leaves.add(end)
            end = way[end]


def one(job):
    """One shape in one wood: (its files, its cells [x, y, z, log or not, box], numbers to print)."""
    kind, log, off, name, first = job
    d = json.loads((HERE / 'trees.json').read_text(encoding='utf-8'))[name]
    leaves = {tuple(c) for c in d['leaves'] if c[1] >= (2 if name.startswith('cypress') else 1)}
    els = []
    for i, p in enumerate(d['lines']):
        long = sum(math.dist(a[:3], b[:3]) for a, b in zip(p, p[1:]))
        if i and long < (14 if min(q[1] for q in p) < 24 else 32):
            continue                                                # a twig: the leaves hide it, and every bar costs four to six faces
        els += tube(p, i == 0)
    els = [e for e in els if reach(e)[1][1] > 0.5]                  # what is under the ground is not there
    held = {}                                                       # bars that hang on another cell than the one their middle is in
    spot = lambda p: (lambda c: (c[0], max(0, c[1]), c[2]))(tuple(int(v) for v in np.floor(p / 16)))
    cell = lambda e: held.get(id(e)) or spot(e.c)
    todo = set(leaves)                                              # sprigs of a few leaves that touch nothing are not there
    while todo:
        piece, new = set(), {todo.pop()}
        while new:
            piece |= new
            new = {(x + a, y + b, z + c) for x, y, z in new for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))} & todo
            todo -= new
        if len(piece) < 4:
            leaves -= piece
    around = lambda c: [(c[0] + x, c[1] + y, c[2] + z) for x, y, z in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))]
    wood = {cell(e) for e in els}
    thick = {c for c in wood if any(cell(e) == c and e.tag != '4' for e in els)}
    # inside the crown the leaf stays: where nothing would show, and where thin wood would leave a hole in its outside
    gone = {c for c in wood & leaves if c not in thick or not all(n in leaves or n in wood for n in around(c)) or all(n in leaves for n in around(c))}
    for e in [e for e in els if cell(e) in gone]:                   # a bar that goes on into the leaves belongs to the wood under or over them
        for end in (-1, 1):
            c = spot(e.c + end * e.m[:, 1] * (e.h[1] - 1.5))
            if c in wood - gone and all(-16 <= v <= 32 for v in (*(e.c - e.h - 16. * np.array(c)), *(e.c + e.h - 16. * np.array(c)))):
                held[id(e)] = c
                break
    els = [e for e in els if cell(e) not in gone]
    for turn in range(40):                                          # faces that would flicker: one of the two a little thinner
        bad = flicker(els)
        if not bad:
            break
        for b in {max(b[0], b[2]) for b in bad}:
            els[b].h = els[b].h - np.array([.1, .07, .1])
    t = ember.made(f'{kind}_{first}', els, log, None, off, 45 + first, GRAIN)
    if ember.BAD:
        raise SystemExit(ember.BAD[0])
    bark(t, log, first)
    out = {}
    for n, e in enumerate(t.els):
        c = cell(e)
        j = e.json(c)
        if min(j['from'] + j['to']) < -16 or max(j['from'] + j['to']) > 32:
            raise SystemExit(f'{kind} {name}: element {n} does not fit its cell: {j["from"]} {j["to"]}')
        j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
        lo, hi = reach(e)
        o = out.setdefault(c, [[], 4, np.full(3, 16.), np.zeros(3)])
        o[0].append(j)
        o[1] = max(o[1], int(e.tag))
        base = np.array(c) * 16.
        o[2], o[3] = np.minimum(o[2], np.clip(lo - base, 0, 16)), np.maximum(o[3], np.clip(hi - base, 0, 16))
    files = {f'textures/block/tree/{t.name}.png': t.rgba}
    maps = {'0': f'mcslime:block/tree/{t.name}', 'particle': f'mcslime:block/{log}'}
    cells = []
    for i, (c, (js, wide, lo, hi)) in enumerate(sorted(out.items(), key=lambda q: (q[0][1], q[0]))):
        files[f'models/block/tree/{kind}/{first}_{i}.json'] = {'ambientocclusion': False, 'textures': maps, 'elements': js}
        lo, hi = np.floor(lo).astype(int), np.ceil(hi).astype(int)
        for a in range(3):                                          # never thinner than a fence post
            if hi[a] - lo[a] < 4:
                lo[a] = min(lo[a], 12)
                hi[a] = lo[a] + 4
        cells.append([*c, wide, *lo.tolist(), *hi.tolist()])
    held_up = {tuple(c[:3]) for c in cells}
    leaves = joined(leaves - held_up, held_up, around)
    # a leaf shut in by leaves on all sides is not seen, but where leaves do not hide their neighbours' faces it costs six: left out
    # (one at a time, unless that would cut a piece of the crown loose)
    inner = [] if kind in SOLID or name.startswith('round') else [c for c in sorted(leaves) if all(n in leaves for n in around(c))]
    keep = set(leaves)
    for c in inner:
        if joined(keep - {c}, held_up, around) == keep - {c}:
            keep.remove(c)
    keep = sorted(keep)
    top = max((q for p in d['lines'][:1] for q in p), key=lambda q: q[1])
    return kind, name, files, cells, keep, [round(top[0] / 16 + .5, 2), round(top[1] / 16, 2), round(top[2] / 16 + .5, 2)], (*t.counts(), t.tw, t.th)


def java(kinds):
    q = lambda rows: '"' + ';'.join(' '.join(map(str, r)) for r in rows) + '"'
    body = ',\n'.join(f'        {{"{n}", {q(cells)},\n                {q(leaves)}, "{" ".join(map(str, tip))}"}}' for k in kinds.values() for n, cells, leaves, tip in k)
    return f'''package com.pryuan.mcslime.world.terrain;

/**
 * The outdoor trees' shapes, written by docs/art_spec_v7/overworld_trees/build_trees.py with their models: change them there.
 * Each row: "block/shape", its wood (x y z, width in px, box from and to in px), its leaves (x y z), where its trunk ends.
 */
final class TreeShapesData {{
    static final String[][] ROWS = {{
{body}
    }};

    private TreeShapesData() {{}}
}}
'''


if __name__ == '__main__':
    only = [a for a in sys.argv[1:] if not a.startswith('-')]
    jobs = [(k, log, off, n, i) for k, (log, off, ns) in KINDS.items() for i, n in enumerate(ns) if not only or n in only]
    files, kinds = {}, {}
    with ProcessPoolExecutor(7) as ex:
        for kind, name, fs, cells, leaves, tip, num in ex.map(one, jobs):
            files |= fs
            kinds.setdefault(kind, []).append((f'{kind}/{name}', cells, leaves, tip))
            print(f'{kind} {name}: {num[0]} elements, {num[1]} faces, {num[2]}x{num[3]}, {len(cells)} wood, {len(leaves)} leaves')
    for kind, rows in kinds.items():
        variants, part = {}, 0
        for i, (_, cells, _, _) in enumerate(rows):
            for j in range(len(cells)):
                for face, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
                    variants[f'facing={face},part={part}'] = {'model': f'mcslime:block/tree/{kind}/{i}_{j}', **({'y': y} if y else {})}
                part += 1
        files[f'blockstates/{kind}.json'] = {'variants': dict(sorted(variants.items()))}
        drop = DROPS.get(kind, KINDS[kind][0])
        files[f'../../data/mcslime/loot_table/blocks/{kind}.json'] = {**json.loads((ROOT / f'src/main/resources/data/mcslime/loot_table/blocks/{drop}.json').read_text(encoding='utf-8')), 'random_sequence': f'mcslime:blocks/{kind}'}
        print(kind, part, 'parts')
    if only:
        sys.exit(0)
    known = {p.as_posix() for d in ('models', 'textures') for p in (ROOT / f'src/main/resources/assets/mcslime/{d}/block/tree').rglob('*.*')}
    extra = [p for p in known if p.split('assets/mcslime/')[1] not in files]
    want = java(kinds).replace('\n', '\r\n').encode('utf-8')
    same = JAVA.exists() and JAVA.read_bytes() == want
    if '--check' not in sys.argv:
        for p in extra:
            Path(p).unlink()
        if not same:
            JAVA.write_bytes(want)
    elif extra:
        print('left over:', extra[:5])
    sys.exit(1 if (save(files) or extra or not same) and '--check' in sys.argv else 0)
