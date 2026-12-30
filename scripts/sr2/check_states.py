"""Do the blocks of a structure file exist, with those properties?  python scripts/sr2/check_states.py <file.nbt> ...

For a block of the mod the properties are the ones its Java class adds in createBlockStateDefinition (and the classes above it, the
game's own from the sources jar in build/moddev/artifacts, so build once first); for a block of the game, its class in Blocks.java.
Values are compared with the blockstate file, which need not name them all: those it does not know are listed for a look.
The game's own word is the GameTest waterworks_buildings; this finds the same mistakes before a build.
"""
import collections, glob, json, os, re, sys, zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_building as cb

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ART = os.path.join(ROOT, 'build', 'moddev', 'artifacts')
GAME = zipfile.ZipFile(next(p for p in glob.glob(ART + '/*-sources.jar')))
LOOKS = zipfile.ZipFile(next(p for p in glob.glob(ART + '/*-merged.jar')))
SRC = {}
for p in glob.glob(ROOT + '/src/main/java/**/*.java', recursive=True):
    SRC[os.path.basename(p)[:-5]] = p
INGAME = {os.path.basename(n)[:-5]: n for n in GAME.namelist() if n.startswith('net/minecraft/world/level/block/') and n.endswith('.java')}
text = lambda c: open(SRC[c], encoding='utf-8').read() if c in SRC else GAME.read(INGAME[c]).decode() if c in INGAME else ''
SHARED = dict(re.findall(r'(\w+) = \w+Property\.create\(\s*"(\w+)"', GAME.read(INGAME['BlockStateProperties']).decode()))


def constant(c, name):
    """the property that a constant of class c (or one it inherits) stands for"""
    if '.' in name:
        c, name = name.split('.')[-2:]
        if c == 'BlockStateProperties':
            return SHARED.get(name)
    while c:
        t = text(c)
        m = re.search(r'\b' + re.escape(name) + r'\s*=\s*([^;]+);', t)
        if m:
            s = re.search(r'\.create\(\s*"(\w+)"', m[1])
            return s[1] if s else constant(c, m[1].strip()) if re.fullmatch(r'[\w.]+', m[1].strip()) else None
        m = re.search(r'class ' + re.escape(c) + r'\b[^{]*?\bextends\s+([\w.]+)', t)
        c = m[1].split('.')[-1] if m else None


def properties(c):
    """names of the class's properties; '?x' for one that could not be made out"""
    out = set()
    while c and c != 'Block':
        t = text(c)
        if not t:
            return out | {'?class ' + c}
        m = re.search(r'void createBlockStateDefinition\([^)]*\)\s*\{(.*?)\n    \}', t, re.S)
        if m:
            for add in re.findall(r'\.add\((.*?)\);', m[1], re.S):
                for a in re.split(r',\s*', add.strip()):
                    out.add(constant(c, a) or '?' + a)
            if 'super.createBlockStateDefinition' not in m[1]:
                return out
        m = re.search(r'class ' + re.escape(c) + r'\b[^{]*?\bextends\s+([\w.]+)', t)
        c = m[1].split('.')[-1] if m else None
    return out


def classes():
    out = {}
    for t in (text('McSlimeBlocks'),):
        for c, n, made in re.findall(r'DeferredBlock<([\w.]+)>\s+\w+\s*=\s*[\w.]*\(\s*"(\w+)"\s*,?\s*(?:\w+\s*->\s*new ([\w.]+)\()?', t):
            out['mcslime:' + n] = (made if c == 'Block' and made else c).split('.')[-1]
    t = text('Blocks')
    for n, body in re.findall(r'public static final Block \w+ = register\w*\(\s*(?:BlockIds\.)?"?(\w+)"?,(.*?);\n', t, re.S):
        m = re.search(r'new (\w+)\(|(\w+)::new', body)
        out['minecraft:' + n.lower()] = (m[1] or m[2]) if m else 'Block'
    return out


def told_apart(name):
    """property -> values in the blockstate file"""
    ns, n = name.split(':')
    if ns == 'minecraft':
        doc = json.loads(LOOKS.read(f'assets/minecraft/blockstates/{n}.json')) if f'assets/minecraft/blockstates/{n}.json' in LOOKS.namelist() else None
    else:
        f = [p for d in ('main', 'generated') for p in glob.glob(f'{ROOT}/src/{d}/resources/assets/mcslime/blockstates/{n}.json')]
        doc = json.load(open(f[0], encoding='utf-8')) if f else None
    if doc is None:
        return None
    out = collections.defaultdict(set)

    def when(w):
        for k, v in w.items():
            if k in ('OR', 'AND'):
                for one in v:
                    when(one)
            else:
                out[k] |= set(str(v).lower().lstrip('!').split('|'))

    for key in doc.get('variants', {}):
        when(dict(one.split('=') for one in key.split(',') if one))
    for part in doc.get('multipart', []):
        when(part.get('when', {}))
    return out


def main(files):
    cls, seen = classes(), {}
    for f in files:
        wrong, look = set(), set()
        pal = cb.load(f)[3]
        for s in pal:
            name, _, props = s.rstrip(']').partition('[')
            if name not in seen:
                seen[name] = told_apart(name), cls.get(name), properties(cls[name]) if name in cls else {'?not found in the registry source'}
            values, c, has = seen[name]
            if values is None:
                wrong.add('no block ' + name)
                continue
            for k, v in (one.split('=') for one in props.split(',') if one):
                if k not in has and k not in values:
                    (look if any(h.startswith('?') for h in has) else wrong).add(f'{name} ({c}) has no {k}, only {sorted(has)}')
                elif k in values and v not in values[k] and not values[k] <= {'true', 'false'}:
                    look.add(f'{name} {k}={v}, the blockstate file has {sorted(values[k])}')
        print(f'{os.path.basename(f)}: {len(pal)} kinds of state, {len(wrong)} wrong')
        for w in sorted(wrong):
            print('   WRONG', w)
        for w in sorted(look):
            print('   look at', w)


main(sys.argv[1:])
