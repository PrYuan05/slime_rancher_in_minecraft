"""Writes the copper gate's block state (LabyrinthCopperGateBlock): which of its models each cell shows.

The models are the art script's (docs/art_spec_v7/labyrinth/build_copper_gate.py): models/block/labyrinth_copper_gate/
straight_<column>_<row> for a gate along x, diagonal_<column>_<row> for one from the south-west to the north-east; the
other two ways are those turned by a quarter. A cell without a model of its own is drawn by a neighbour's. From the straight ones this also
puts together the small whole gate that the renderer draws while it sinks (models/part) and the item.

  python -I scripts/sr2/labyrinth_copper_gate.py
"""
import json
import os

ROOT = os.environ.get('MCSLIME_ROOT') or os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mcslime')
NAME = 'labyrinth_copper_gate'


def state():
    out = {}
    for turn in range(4):
        n, kind = (3, 'diagonal') if turn % 2 else (4, 'straight')
        for part in range(16):
            model = f'{NAME}/{kind}_{part % n}_{part // n}'
            if part >= 4 * n or not os.path.exists(os.path.join(ASSETS, 'models', 'block', *f'{model}.json'.split('/'))):
                model = f'{NAME}/empty'
            v = {'model': f'mcslime:block/{model}'}
            if turn > 1 and not model.endswith('empty'):
                v['y'] = 270
            out[f'part={part},turn={turn}'] = v
    return {'variants': out}


def whole():
    """The gate in one piece, straight, its middle at x = z = 8 px, a quarter of its size: a model may not reach past -16..32 px."""
    out = {}
    for name in sorted(os.listdir(os.path.join(ASSETS, 'models', 'block', NAME))):
        if not name.startswith('straight_'):
            continue
        col, row = (int(v) for v in name[:-5].split('_')[1:])
        with open(os.path.join(ASSETS, 'models', 'block', NAME, name), encoding='utf-8') as f:
            m = json.load(f)
        put = lambda p: [round(8 + (p[0] + 16 * col - 32) / 4, 5), round((p[1] + 16 * row) / 4, 5), round(8 + (p[2] - 8) / 4, 5)]
        for e in m['elements']:
            e['from'], e['to'] = put(e['from']), put(e['to'])
            if 'rotation' in e:
                e['rotation']['origin'] = put(e['rotation']['origin'])
        out.setdefault('textures', m['textures'])
        out.setdefault('elements', []).extend(m['elements'])
    return out


def item():
    show = lambda turn, up, size: {'rotation': turn, 'translation': [0, up, 0], 'scale': [size] * 3}
    return {'display': {'gui': show([12, 25, 0], 0, 0.9), 'ground': show([0, 0, 0], 3, 0.6), 'fixed': show([0, 0, 0], 0, 1.0),
                        'thirdperson_righthand': show([75, 45, 0], 2.5, 0.6), 'firstperson_righthand': show([0, 45, 0], 0, 0.6)}, **whole()}


def write(path, d):
    path = os.path.join(ASSETS, *path.split('/'))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='') as f:
        f.write((json.dumps(d, indent=1) + '\n').replace('\n', '\r\n'))


def main():
    s = state()
    used = {v['model'] for v in s['variants'].values()}
    write(f'blockstates/{NAME}.json', s)
    write(f'models/part/{NAME}.json', whole())
    write(f'models/item/{NAME}.json', item())
    write(f'items/{NAME}.json', {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{NAME}'}})
    print(len(s['variants']), 'states,', len(used) - 1, 'models')


if __name__ == '__main__':
    main()
