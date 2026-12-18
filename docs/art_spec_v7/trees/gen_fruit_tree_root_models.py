"""Fruit-tree root models (user 2026-12-18: 「根加長加粗」「也可以不用這麼十字」).

A root lies in the cell beside the trunk and points away from it, south in the model; blockstate y turns it to the other
three sides, and each model is yawed -22.5 / 0 / 22.5 / 45 degrees round the trunk's centre, so a tree's roots point
16 ways. Three parts, each thinner: a thick foot from inside the trunk, a part along the ground, then a tip sloping down
22.5 degrees into the soil (skill G-2, no rescale). Styles: normal, slender (Phase Lemon, Mint Mango), wide (Prickle Pear,
Pomegranite). Lengths: short (about 1.3 blocks from the trunk) and long (about 2). Light and shade are baked into the
texture by row (paint_fruit_tree_roots.py: rows 0-7 tops, 8-12 thick sides, 13-15 thin sides).
"""
import json, math, os

OUT = os.path.join(os.path.dirname(__file__), '..', '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime')
M = os.path.join(OUT, 'models', 'block')
B = os.path.join(OUT, 'blockstates')
C = (8.0, 0.0, -8.0)       # the trunk's centre, seen from the cell south of it
PITCH = 22.5
SPECIES = {'pogofruit': 'normal', 'mint_mango': 'slender', 'cuberry': 'normal', 'phase_lemon': 'slender',
           'pomegranite': 'wide', 'prickle_pear': 'wide', 'polaricherry': 'normal', 'kookadoba': 'normal'}
# per style and length: (x0, x1, height, z0, z1) of the foot, the ground part and the tip.
# The foot slopes 22.5 degrees from high on the trunk down to the ground part (pivot at the trunk's surface on the
# ground); the tip slopes 22.5 degrees down into the soil from its near top edge. No two parts of a root share a plane
# (each is narrower than the one before, the foot is tilted), and two roots of a tree never point within 67.5 degrees of
# each other (FruitTreeSaplingBlock.planRoots), so their flat ground parts never overlap and their tilted feet are never
# parallel: nothing to flicker (user 2026-12-18: 「不要讓方塊會有閃爍的問題」).
PARTS = {
    'normal':  {'long':  [(4, 12, 8, -8, 5), (5, 11, 3, 3, 14), (6, 10, 3, 13, 27)],
                'short': [(4, 12, 8, -8, 5), (5, 11, 3, 3, 10), (6, 10, 3, 9, 20)]},
    'slender': {'long':  [(5, 11, 7, -8, 5), (6, 10, 3, 3, 16), (7, 9, 2, 15, 30)],
                'short': [(5, 11, 7, -8, 5), (6, 10, 3, 3, 11), (7, 9, 2, 10, 22)]},
    'wide':    {'long':  [(4, 12, 7, -8, 6), (5, 11, 3, 4, 16), (6, 10, 3, 15, 30)],
                'short': [(4, 12, 7, -8, 6), (5, 11, 3, 4, 12), (6, 10, 3, 11, 24)]},
}
YAWS = [-22.5, 0.0, 22.5, 45.0]
V = 2.0   # the texture is 32 x 32: one pixel is half a uv unit either way


def rot_x(v, deg):
    a = math.radians(deg); x, y, z = v
    return (x, y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a))


def rows(r0, n):
    return [r0 / V, (r0 + n) / V]


def element(part, yaw, kind):
    x0, x1, h, z0, z1 = part
    w, L = x1 - x0, z1 - z0
    frm, to = [x0, 0, z0], [x1, h, z1]
    pitch, pivot = 0.0, None
    if kind == 'foot': pitch, pivot = PITCH, (8.0, 0.0, -5.0)
    if kind == 'tip': pitch, pivot = PITCH, (8.0, float(h), float(z0))
    if pivot:   # a pitch about the pivot, written as a pitch about the trunk's centre plus a shift
        d = tuple(C[i] - pivot[i] for i in range(3))
        back = rot_x(d, -pitch)
        t = [round(d[i] - back[i], 3) for i in range(3)]
        frm = [round(frm[i] + t[i], 3) for i in range(3)]
        to = [round(to[i] + t[i], 3) for i in range(3)]
    top = (8 - w) // 2
    side = {'foot': 8, 'ground': 16, 'tip': 19}[kind]
    faces = {
        'up': {'texture': '#root', 'uv': [0, rows(top, w)[0], L / V, rows(top, w)[1]], 'rotation': 90},
        'east': {'texture': '#root', 'uv': [(32 - L) / V, rows(side, h)[0], 16, rows(side, h)[1]]},
        'west': {'texture': '#root', 'uv': [0, rows(side, h)[0], L / V, rows(side, h)[1]]},
    }
    if kind == 'foot': faces['north'] = {'texture': '#end', 'uv': [4, 4, 4 + w, 4 + h]}   # the end-grain where the tilted foot leaves the trunk
    if kind != 'ground': faces['south'] = {'texture': '#end', 'uv': [6, 4, 6 + w, 4 + h] if kind == 'foot' else [6, 6, 6 + w, 6 + h]}
    e = {'from': frm, 'to': to, 'faces': faces}
    if yaw or pitch:
        e['rotation'] = {'x': pitch, 'y': yaw, 'z': 0, 'origin': list(C)}
    return e


def main():
    for f in os.listdir(M):   # the first try's single root model
        if f == 'fruit_tree_root.json' or f.endswith('_log_root.json'): os.remove(os.path.join(M, f))
    for style, lens in PARTS.items():
        for length, parts in lens.items():
            for b, yaw in enumerate(YAWS):
                m = {'parent': 'minecraft:block/block', 'textures': {'particle': '#root'},
                     'elements': [element(p, yaw, ('foot', 'ground', 'tip')[i]) for i, p in enumerate(parts)]}
                with open(os.path.join(M, f'fruit_tree_root_{style}_{length}_{b}.json'), 'w', encoding='utf-8', newline='\n') as fh:
                    fh.write(json.dumps(m, indent=2) + '\n')
    for sp, style in SPECIES.items():
        log = json.load(open(os.path.join(M, f'{sp}_log.json'), encoding='utf-8'))['textures']
        bs = json.load(open(os.path.join(B, f'{sp}_log.json'), encoding='utf-8'))['variants']
        plain = {ax: bs.get(f'axis={ax},root=none') or bs.get(f'axis={ax},long=false,root=none') or bs[f'axis={ax}'] for ax in 'xyz'}
        for length in ('long', 'short'):
            for b in range(4):
                child = {'parent': f'mcslime:block/fruit_tree_root_{style}_{length}_{b}',
                         'textures': {'particle': log.get('particle', log['side']), 'root': f'mcslime:block/{sp}_log_root', 'end': log['end']}}
                with open(os.path.join(M, f'{sp}_log_root_{length}_{b}.json'), 'w', encoding='utf-8', newline='\n') as fh:
                    fh.write(json.dumps(child, indent=2) + '\n')
        var = {}
        for ax in 'xyz':
            for lg in ('false', 'true'):
                var[f'axis={ax},long={lg},root=none'] = plain[ax]
                for k in range(16):   # heading k: side k // 4 (south, west, north, east), yaw k % 4
                    v = {'model': f'mcslime:block/{sp}_log_root_{"long" if lg == "true" else "short"}_{k % 4}'}
                    if k // 4: v['y'] = 90 * (k // 4)
                    var[f'axis={ax},long={lg},root=h{k}'] = v
        with open(os.path.join(B, f'{sp}_log.json'), 'w', encoding='utf-8', newline='\n') as fh:
            fh.write(json.dumps({'variants': var}, indent=2) + '\n')


if __name__ == '__main__':
    main()
