"""The small labyrinth geyser: labyrinth_geyser_model.py's, drawn 3 cells wide for the buildings at 70 % (user 2026-12-23).

The same parts at 0.6 of the size, 9 px high, with the texture still at 16 texels a block and the same 0.2 px between
neighbours' faces, so nothing flickers. It uses the big one's textures and writes none.

Run: python scripts/sr2/labyrinth_geyser_small_model.py            (models, blockstate, item; then the leak and flicker checks)
     python scripts/sr2/labyrinth_geyser_small_model.py --check    whether the files on disk are what it would write
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import labyrinth_geyser_model as big

NAME = 'labyrinth_geyser_small'
SCALE = 0.6


def build():
    big.STEP = 0.2 / SCALE
    return [(c * SCALE, tuple(v * SCALE for v in h), *rest) for c, h, *rest in big.build()]


def files():
    parts, cells, out = build(), {}, {}
    for p in parts:
        at = tuple(int(math.floor((p[0][i] + 8) / 16)) for i in (0, 2))
        cells.setdefault(at, []).append(big.element(p, at))
    assert set(cells) == {(x, z) for x in (-1, 0, 1) for z in (-1, 0, 1)}, sorted(cells)
    metal = {'false': 'mcslime:block/labyrinth_geyser_copper', 'true': 'mcslime:block/labyrinth_geyser_patina'}
    variants = {}
    for (dx, dz), els in sorted(cells.items(), key=lambda c: (c[0][1], c[0][0])):
        n = (dz + 1) * 3 + dx + 1
        assert all(-16 <= v <= 32 for e in els for v in e['from'] + e['to']), (dx, dz)
        out[f'models/block/{NAME}/c{n}.json'] = {'ambientocclusion': False, 'textures': {**big.lit('metal', metal['false']), **big.lit('stone', big.STONE),
                                                 'water': big.WATER, 'particle': big.STONE}, 'elements': els}
        out[f'models/block/{NAME}/c{n}_patina.json'] = {'parent': f'mcslime:block/{NAME}/c{n}', 'textures': big.lit('metal', metal['true'])}
        for v in metal:
            variants[f'cell={n},patina={v}'] = {'model': f'mcslime:block/{NAME}/c{n}' + ('_patina' if v == 'true' else '')}
    out[f'blockstates/{NAME}.json'] = {'variants': variants}
    out[f'models/item/{NAME}.json'] = {'parent': 'mcslime:item/labyrinth_geyser', 'display': {'gui': {'rotation': [30, 225, 0], 'scale': [0.44, 0.44, 0.44]}}}
    out[f'items/{NAME}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{NAME}'}}
    return parts, out, {k: len(v) for k, v in sorted(cells.items())}


def main():
    parts, out, count = files()
    if '--check' in sys.argv:
        bad = []
        for path, d in out.items():
            p = os.path.join(big.ROOT, path)
            if not os.path.exists(p) or open(p, encoding='utf-8').read() != json.dumps(d, ensure_ascii=False, indent=1) + '\n':
                bad.append(path)
        print(len(out), 'files', len(bad), 'differ', bad[:5])
        return
    for path, d in out.items():
        big.dump(path, d)
    print(len(parts), 'elements;', count)
    big.check(parts)


if __name__ == '__main__':
    main()
