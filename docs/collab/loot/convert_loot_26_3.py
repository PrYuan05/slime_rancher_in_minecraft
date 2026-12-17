"""把 data/mcslime/loot_table 裡舊格式（functions／conditions／function／condition: "<id>"）的掉落表改成 26.3 格式。

26.3 的 loot table 只認 `modifier`（取代 functions／function）和 `condition`（取代 conditions，條件物件用 `type`）。
舊鍵不會讓表載入失敗，而是被默默忽略，所以舊表只剩「掉什麼」，條件和數量全失效。
寫法照原版同類表：slab 照 oak_slab、作物照 carrots、工具條件照 glass／seagrass／short_grass。
用法：python -I docs/collab/loot/convert_loot_26_3.py [--check]
"""
import glob, json, os, sys

ROOT = 'src/main/resources/data/mcslime/loot_table'
OLD_KEYS = ('functions', 'conditions', 'function')

SILK = {"predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}
SHEARS = {"items": "minecraft:shears"}


def cond(c):
    """舊條件物件 → 新條件（物件或原版 predicate 參照字串）。"""
    if isinstance(c, str):
        return c
    if 'type' in c and 'condition' not in c:
        return c
    t = c['condition']
    rest = {k: v for k, v in c.items() if k != 'condition'}
    if t == 'minecraft:match_tool':
        if rest.get('predicate') == SHEARS:
            return 'minecraft:tool/can_shear'
        if rest.get('predicate') == SILK:
            return 'minecraft:tool/can_silk_touch'
        return {'type': t, **rest}
    if t == 'minecraft:block_state_property':
        return {'type': 'minecraft:match_block', 'blocks': rest['block'], 'state': rest.get('properties', {})}
    if t in ('minecraft:any_of', 'minecraft:all_of'):
        return {'type': t, 'terms': [cond(x) for x in rest['terms']]}
    if t == 'minecraft:inverted':
        return {'type': t, 'term': cond(rest['term'])}
    return {'type': t, **rest}


def conds(lst):
    lst = [cond(c) for c in lst]
    if not lst:
        return None
    return lst[0] if len(lst) == 1 else {'type': 'minecraft:all_of', 'terms': lst}


def func(f):
    t = f['function']
    out = {'type': t}
    for k, v in f.items():
        if k in ('function', 'conditions'):
            continue
        if k == 'add' and v is False:
            continue
        out[k] = v
    c = conds(f.get('conditions', []))
    if c is not None:
        out['condition'] = c
    return out


def entry(e):
    out = {}
    for k, v in e.items():
        if k in ('functions', 'conditions'):
            continue
        out[k] = [entry(x) for x in v] if k == 'children' else v
    c = conds(e.get('conditions', []))
    if c is not None:
        out['condition'] = cond(c) if not isinstance(c, (str, dict)) else c
    if 'condition' in e and 'condition' not in out:
        out['condition'] = cond(e['condition'])
    fs = [func(f) for f in e.get('functions', [])]
    if fs:
        out['modifier'] = fs
    return order(out, ('type', 'condition', 'children', 'modifier', 'name'))


def pool(p):
    out = {}
    c = conds(p.get('conditions', []))
    if c is None and 'condition' in p:
        c = cond(p['condition'])
    if c is not None:
        out['condition'] = c
    out['entries'] = [entry(e) for e in p['entries']]
    fs = [func(f) for f in p.get('functions', [])]
    if fs:
        out['modifier'] = fs
    out['rolls'] = p.get('rolls', 1)
    if p.get('bonus_rolls', 0) not in (0, 0.0):
        out['bonus_rolls'] = p['bonus_rolls']
    return out


def order(d, keys):
    return {**{k: d[k] for k in keys if k in d}, **{k: v for k, v in d.items() if k not in keys}}


def table(o, rid):
    out = {'type': o.get('type', 'minecraft:block')}
    if 'functions' in o or 'modifier' in o:
        fs = [func(f) for f in o.get('functions', [])] or o['modifier']
        out['modifier'] = fs
    out['pools'] = [pool(p) for p in o.get('pools', [])]
    out['random_sequence'] = o.get('random_sequence', rid)
    return out


# ---- 原版同類表的寫法（結構和舊表不同的幾類） ----

def self_id(name):
    return 'mcslime:' + name


def crop(name, old):
    """照原版 carrots：未熟掉 1 個；熟了第二個池再掉 1～2 個；整張表爆炸會衰減。"""
    item = old['pools'][0]['entries'][0]['name']
    bonus = old['pools'][1]
    age = bonus['conditions'][0]['properties']['age']
    count = bonus['entries'][0]['functions'][0]['count']
    return {'type': 'minecraft:block', 'modifier': {'type': 'minecraft:explosion_decay'}, 'pools': [
        {'entries': [{'type': 'minecraft:item', 'name': item}], 'rolls': 1},
        {'condition': {'type': 'minecraft:match_block', 'blocks': self_id(name), 'state': {'age': age}},
         'entries': [{'type': 'minecraft:item', 'modifier': [{'type': 'minecraft:set_count', 'count': count}], 'name': item}],
         'rolls': 1}], 'random_sequence': 'mcslime:blocks/' + name}


def fruit_leaves(name, old):
    """照原版 oak_leaves：樹苗有機率掉、要撐過爆炸；用剪刀或絲綢之觸挖時不掉樹苗（原版這時掉樹葉本身，但果樹葉沒有物品，所以只是不掉樹苗）。
    熟的果實另一個池，1～2 個，和工具無關。"""
    p0, p1 = old['pools']
    sapling = p0['entries'][0]['name']
    chance = next(c['chance'] for c in p0['conditions'] if c['condition'] == 'minecraft:random_chance')
    fruit = p1['entries'][0]['name']
    age = p1['conditions'][0]['properties']['age']
    count = p1['entries'][0]['functions'][0]['count']
    shear_or_silk = {'type': 'minecraft:any_of', 'terms': ['minecraft:tool/can_shear', 'minecraft:tool/can_silk_touch']}
    return {'type': 'minecraft:block', 'pools': [
        {'condition': {'type': 'minecraft:inverted', 'term': shear_or_silk},
         'entries': [{'type': 'minecraft:item', 'condition': {'type': 'minecraft:all_of', 'terms': [
             {'type': 'minecraft:survives_explosion'}, {'type': 'minecraft:random_chance', 'chance': chance}]}, 'name': sapling}],
         'rolls': 1},
        {'condition': {'type': 'minecraft:match_block', 'blocks': self_id(name), 'state': {'age': age}},
         'entries': [{'type': 'minecraft:item', 'modifier': [{'type': 'minecraft:set_count', 'count': count},
                                                              {'type': 'minecraft:explosion_decay'}], 'name': fruit}],
         'rolls': 1}], 'random_sequence': 'mcslime:blocks/' + name}


def slab(name, old):
    """照原版 oak_slab。"""
    return {'type': 'minecraft:block', 'pools': [{'entries': [{'type': 'minecraft:item', 'modifier': [
        {'type': 'minecraft:set_count', 'condition': {'type': 'minecraft:match_block', 'blocks': self_id(name), 'state': {'type': 'double'}}, 'count': 2},
        {'type': 'minecraft:explosion_decay'}], 'name': self_id(name)}], 'rolls': 1}], 'random_sequence': 'mcslime:blocks/' + name}


def kind(name, old):
    s = json.dumps(old)
    if name.endswith('_crop') and len(old.get('pools', [])) == 2 and 'block_state_property' in s:
        return crop
    if name.endswith('_leaves') and 'random_chance' in s and len(old['pools']) == 2:
        return fruit_leaves
    if name.endswith('_slab') and '"double"' in s:
        return slab
    return None


def is_old(o):
    found = []

    def walk(x, path):
        if isinstance(x, dict):
            for k in OLD_KEYS:
                if k in x:
                    found.append(path + '.' + k)
            if isinstance(x.get('condition'), str) and 'type' not in x:
                found.append(path + '.condition（舊條件物件）')
            for k, v in x.items():
                walk(v, path + '.' + k)
        elif isinstance(x, list):
            for i, v in enumerate(x):
                walk(v, f'{path}[{i}]')
    walk(o, '$')
    return found


def main():
    check = '--check' in sys.argv
    changed = []
    for p in sorted(glob.glob(ROOT + '/**/*.json', recursive=True)):
        rel = os.path.relpath(p, ROOT).replace('\\', '/')[:-5]
        o = json.load(open(p, encoding='utf-8-sig'))
        if not is_old(o):
            continue
        changed.append(rel)
        if check:
            continue
        name = rel.split('/')[-1]
        k = kind(name, o)
        new = k(name, o) if k else table(o, 'mcslime:' + rel)
        assert not is_old(new), (rel, is_old(new))
        with open(p, 'w', encoding='utf-8', newline='\r\n') as f:
            f.write(json.dumps(new, indent=2, ensure_ascii=False) + '\n')
    print(('old format: ' if check else 'converted: ') + str(len(changed)))
    for r in changed:
        print('  ', r)


if __name__ == '__main__':
    main()
