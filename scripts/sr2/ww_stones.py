"""The Waterworks' own stone and steel (user 2026-12-25, sheet 63): large smooth blocks with faint joints, as SR2's envLabyrinthWallBrick01 and
envLabSteelTrim01. The buildings' scripts go on naming the Labyrinth's shared bricks, which look otherwise and are used elsewhere too; what they
write goes through ours(). The sheets are painted by docs/art_spec_v7/waterworks/paint_ww_stones.py.

Run from the root of the repo to write the blocks' states, models and items again: python -I scripts/sr2/ww_stones.py
"""
import glob, json, os, re

KINDS = {'pale': 'pale', 'lilac': 'lilac', 'stone': 'grey', 'indigo': 'indigo', 'dusk': 'dusk', 'wine': 'wine', 'blush': 'blush'}      # the shared brick: ours
A = 'src/main/resources/assets/mcslime/'
_BLOCK = re.compile(r'mcslime:labyrinth_(%s)_brick(?=$|\[|_slab|_stairs|_wall)' % '|'.join(KINDS))
_STEEL = re.compile(r'mcslime:labyrinth_steel(?=$|\[)')
_SHEET = re.compile(r'^mcslime:block/labyrinth_(%s)_brick(?:_ctm(?:_v\d)?(?:_shade(\d+))?)?$' % '|'.join(KINDS))


def block(state):
    """a block's state, ours in the shared one's place"""
    return _STEEL.sub('mcslime:waterworks_steel', _BLOCK.sub(lambda m: f'mcslime:waterworks_{KINDS[m[1]]}_stone', state))


def ours(cells):
    return {p: block(s) for p, s in cells.items()}


def texts(v):
    """the same for whatever a mechs.json is made of"""
    if isinstance(v, str):
        return re.sub(r'mcslime:labyrinth_\w+(\[[^\]]*\])?', lambda m: block(m[0]), v)
    if isinstance(v, dict):
        return {k: texts(w) for k, w in v.items()}
    return [texts(w) for w in v] if isinstance(v, (list, tuple)) else v


def sheet(name):
    """a texture's name, for the turned pieces: they are cut from sheets without joints"""
    m = _SHEET.match(name)
    if m:
        return f'mcslime:block/waterworks_{KINDS[m[1]]}_stone' + ('' if '_ctm' not in name else f'_shade{m[2]}' if m[2] else '_smooth')
    return re.sub(r'^mcslime:block/labyrinth_steel(?=$|_flat_)', 'mcslime:block/waterworks_steel', name)


def main():
    def put(path, v):
        with open(A + path + '.json', 'w', encoding='utf-8', newline='\n') as f:
            f.write(json.dumps(v, indent=2) + '\n')

    get = lambda path: open(A + path + '.json', encoding='utf-8').read()
    for old, new in [(f'labyrinth_{a}_brick', f'waterworks_{b}_stone') for a, b in KINDS.items()] + [('labyrinth_steel', 'waterworks_steel')]:
        s = f'mcslime:block/{new}_ctm'
        put('blockstates/' + new, {'variants': {'': {'type': 'mcslime:position_tiled', 'size': 8, 'template': 'mcslime:block/ctm/cube8', 'maps': [{'side': s, 'top': s, 'bottom': s}]}}})
        put('models/block/' + new, {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'mcslime:block/{new}'}})
        put('items/' + new, {'model': {'type': 'minecraft:model', 'model': f'mcslime:block/{new}'}})
        if new == 'waterworks_steel':
            continue
        for part, models in (('slab', ('', '_top')), ('stairs', ('', '_inner', '_outer')), ('wall', ('_inventory', '_post', '_side', '_side_tall'))):
            plain = 'labyrinth_pale_brick'                       # two of the old stones have shapes cut out of four sheets, 64 models each; these have not
            put(f'blockstates/{new}_{part}', json.loads(get(f'blockstates/{plain}_{part}').replace(plain, new)))
            put(f'items/{new}_{part}', json.loads(get(f'items/{old}_{part}').replace(old, new)))
            for m in models:
                put(f'models/block/{new}_{part}{m}', json.loads(get(f'models/block/{old}_{part}{m}').replace(old, new)))
    n = 0
    for f in glob.glob(A + 'models/block/labyrinth_waterworks_lining/*.json'):
        with open(f, encoding='utf-8', newline='') as h:
            t = h.read()
        d = json.loads(t)
        d['textures'] = {k: sheet(v) for k, v in d['textures'].items()}
        new = json.dumps(d, separators=(',', ':')) + '\n'
        if new != t:
            n += 1
            with open(f, 'w', encoding='utf-8', newline='') as h:
                h.write(new)
    print('turned pieces with new sheets:', n)


if __name__ == '__main__':
    main()
