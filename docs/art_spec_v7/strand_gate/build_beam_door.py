"""星光海岸的圓形光束門（SR2 labyDoorEnergyBeam_bronze 加 labyTrim_ring01，都是 70%，1 m = 11.2 px）。

繪製前設定卡
1. 這是什麼
     strand_beam_door   不會動的門框，貼在門兩面的牆上：一圈厚銅環（外徑 11.8 格）、淺白紫石拱、拱頂的圓牌。
                        圓牌是銅盤，上面浮著三瓣結（三角框加三個圈），中間一顆三角晶體。
     strand_beam_gate   會沉進地板的銅柵門：圓拱銅框、四根直條、下面兩角各一個彎角，背後是整片銅板。
     strand_beam_light  三角晶體，由 PlortDoorRenderer 畫：鎖著時暗，開門後亮。
2. 特性：舊銅，玫瑰棕，邊緣磨亮，有些地方發綠；石頭和深淵上的大白拱同一種。晶體發光。
3. 參照：SR2 影片 7:39 到 7:41 的門（銅環、石拱、門兩側的高燈）；形狀照場景檔的模型。
4. 原版基準：copper_grate、weathered_copper；石頭照 stone_bricks 的磨亮上緣。
色階：門框上的銅（圓環、圓牌、門檻）用天空區的淡青銅（build_sky_bronze.py 的 RAMP，使用者 2026-12-25 要求和旁邊的銅邊一致）；
     銅柵門還是 sky_kit 的 COPPER 和 PATINA（和迷宮的銅柵門同一套）。石頭取自 labyrinth_pale_brick。
圓的、斜的都用斜放元素，不用階梯。

    python docs/art_spec_v7/strand_gate/build_beam_door.py [--check]
"""
import importlib.util
import math
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE.parent / 'labyrinth')]


def load(name, path):
    s = importlib.util.spec_from_file_location(name, path)
    m = importlib.util.module_from_spec(s)
    s.loader.exec_module(m)
    return m


ember = load('ember_parts', HERE.parent / 'ember_gate/build_gate_parts.py')
copper = load('copper_gate', HERE.parent / 'labyrinth/build_copper_gate.py')
import sky_kit as kit  # noqa: E402
from sky_kit import El, Thing, arc, box, flicker, rot, save  # noqa: E402

DEEP = kit.MATS['copper'], kit.PATINA
import build_sky_pendants  # noqa: E402,F401  gives the kit the sky zone's pale bronze
PALE = kit.MATS['copper'], kit.PATINA
kit.MATS['copper'], kit.PATINA = DEEP

JAVA = HERE.parents[2] / 'src/main/java/com/pryuan/mcslime/block/StrandBeamDoorData.java'
X = 8.0                                                            # the door's middle, px; y = 0 is the top of the floor, z = 0 the wall's face
SPRING, INNER, OUTER = 48, 39.6, 58                                # the stone arch
RING_Y, RING0, RING1 = 56, 80, 94                                  # the copper ring
SEAL = 90                                                          # the round seal's middle


def ring():
    out = []
    for r0, r1, z in ((RING0, RING1, 9), (RING0 + 3, RING1 - 3, 13)):
        out += arc(RING_Y, r0, r1, 0, z, [11.25 * i for i in range(-12, 13)], 'copper', 'south up down east west', step=11.25, tag='ring')
    return out


def frame():
    side, e = 'south north up down', []
    for s in (-1, 1):
        x0, x1 = sorted((X + s * (INNER + 0.3), X + s * (OUTER - 0.3)))
        e.append(box(x0, x1, 0, SPRING, 0, 15.7, 'stone', 'south east west up', tag='leg'))
        e.append(box(x0 - 1.2, x1 + 1.2, 0, 5, 0, 17.2, 'stone', 'south east west up', tag='foot'))
    e += arc(SPRING, INNER, OUTER, -16, 16, [11.25 * i for i in range(-8, 9)], 'stone', side, step=11.25, tag='arch')
    e += arc(SEAL + 2, 28, 38, 0, 13, [11.25 * i for i in range(-8, 9)], 'stone', side, step=11.25, tag='hump')
    return e


def seal():
    side = 'south north up down'
    e = arc(SEAL, 17, 26, -15.4, 20, [22.5 * i for i in range(16)], 'stone', side, tag='seal')
    e.append(box(X - 17, X + 17, SEAL - 17, SEAL + 17, -15, 17, 'copper', 'south north', tag='disc'))
    for x, y, z in ((-10.5, 5.5, 19.0), (10.5, 5.5, 19.0), (0, -11, 19.0)):                    # the three loops
        loop = arc(SEAL + y, 2.2, 5.2, 16, z, [45 * i for i in range(8)], 'copper', 'south up down', x=X + x, step=45, tag='loop')
        for q in loop:
            q.h[0] = 2                                             # no longer than the hole is wide: a bar must not reach over the one beside its neighbour
        e += loop
    for i, a in enumerate((0, 120, 240)):                                                       # the three-cornered frame over them
        m = rot(z=a)
        e.append(El(np.array([X, SEAL, 18 + 0.2 * i]) + m @ np.array([0, -5.4, 0]), (21, 5, 5), m, 'copper', 'south up down east west', tag='tri'))
    for x0, x1 in ((X - 39.8, X), (X, X + 39.8)):                                               # the sill, up to the slot the gate sinks into
        e.append(box(x0, x1, 0, 1, -16, 21, 'copper', 'up south', tag='sill'))
    return e


def gate():
    """Its middle at z = 8: 80 px wide, 88 high, 15 thick."""
    k = 'south north up down east west'
    e = [box(X - 38, X + 38, 0, 50, 5, 11, 'copper', 'south north', tag='plate'), box(X - 33, X + 33, 50, 66, 5, 11, 'copper', 'south north', tag='plate'),
         box(X - 24, X + 24, 66, 80, 5, 11, 'copper', 'south north', tag='plate')]
    for s in (-1, 1):
        x0, x1 = sorted((X + s * 30.2, X + s * 39.8))
        e.append(box(x0, x1, 0, SPRING, 0.9, 15.1, 'copper', k, tag='rim'))
    e += arc(SPRING, 30, 40, 0.5, 15.5, [11.25 * i for i in range(-8, 9)], 'copper', 'south north up down', step=11.25, tag='rim')
    for x, y0, y1 in ((-20.5, 14, 74), (-7.5, 0, 82), (7.5, 0, 82), (20.5, 14, 74)):
        e.append(box(X + x - 3.5, X + x + 3.5, y0, y1, 2, 14, 'copper', 'south north east west', tag='bar'))
    for s in (-1, 1):                                              # the curls in the lower corners
        x = X + s * 30
        e += arc(9.0, 9, 14, 1.5, 14.5, [-s * a for a in (0, 22.5, 45, 67.5, 90)], 'copper', 'south north up down', tag='curl', x=x)
        x0, x1 = sorted((x - s * 9.2, x - s * 13.8))
        e.append(box(x0, x1, 0, 10, 1.3, 14.7, 'copper', 'south north east west', tag='curl'))
    return e


def light():
    """The crystal, behind the three-cornered frame's edges: rows as wide as what they fill."""
    return [box(X - w, X + w, SEAL + y, SEAL + y + 2, 17, 18.2 + 0.6 * i, 'crystal', 'south', tag='light') for i, (y, w) in enumerate(((-4, 7), (-2, 6), (0, 5), (2, 4), (4, 3)))]


def tones(P, L, N, tags):
    front = np.abs(N[..., 2]) > 0.9
    across = np.where(P[..., 1] < SPRING, np.abs(P[..., 0] - X), np.hypot(P[..., 0] - X, P[..., 1] - SPRING)) - 35
    rubbed = np.where(front & (tags == 'bar'), np.where(np.abs(L[..., 0]) < 1.6, 1.3, 0.0) - np.where(L[..., 0] * np.sign(L[..., 2]) > 2.4, 0.9, 0.0), 0.0) + np.where((tags == 'tri') & front, 1.9, 0.0) + np.where((tags == 'loop') & front, 0.9, 0.0)
    ringed = np.where(tags == 'ring', -0.4 + np.where(front & (np.abs(L[..., 1]) > 3), 0.8, 0.0), 0.0)
    dark = np.where(tags == 'plate', -2.6, 0.0) + np.where(tags == 'disc', -2.0, 0.0) + np.where(front & (tags == 'rim'), 0.4 + np.where(np.abs(across) < 2, 1.0, 0.0) - np.where(np.abs(across) > 4, 0.9, 0.0), 0.0)
    r = np.hypot(P[..., 0] - X, P[..., 1] - SPRING)
    edge = np.where((tags == 'arch') & front & ((r < INNER + 2) | (r > OUTER - 2)), 0.9, 0.0) - np.where((tags == 'arch') & front & (np.abs(r - INNER - 4) < 0.7), 1.2, 0.0)
    joint = -np.where((tags == 'leg') & front & (np.round(P[..., 1] - 0.5) % 16 == 0), 1.4, 0.0) - np.where((tags == 'arch') & (np.abs(L[..., 0]) > 5.1), 1.2, 0.0)
    pale = np.where(tags == 'sill', 0.5, 0.0) + np.where((tags == 'tri') | (tags == 'loop'), 0.9, 0.0)      # the pale bronze is lighter: as bright as the bands on the wall beside it
    return rubbed + ringed + dark + edge + joint - pale


def green(P, tags):
    x, y = np.floor(P[..., 0] / 2) * 2 + 0.7 * np.floor(P[..., 2] / 3), np.floor(P[..., 1])
    n = 0.65 * copper.cloud(x, y, 13, 5.0) + 0.35 * copper.cloud(x, y, 5, 2.0)
    return n > np.select([tags == 'ring', tags == 'sill', tags == 'plate', tags == 'disc', (tags == 'tri') | (tags == 'loop')], [0.77, 0.80, 0.66, 0.72, 2.0], 0.74)


def made(name, els, seed, pale=False):
    was, patina = dict(kit.MATS), kit.PATINA
    if pale:
        kit.MATS['copper'], kit.PATINA = PALE
    kit.MATS['stone'] = (ember.ramp('labyrinth_pale_brick'), 0.4, 0.0, 1.4, 0.6)
    try:
        bad = flicker(els)
        if bad:
            raise SystemExit(f'{name}: {len(bad)} faces flicker: {sorted({(els[b[0]].tag, els[b[2]].tag) for b in bad})}')
        return Thing(name, els, seed=seed, extra=tones, patina=green).bake()
    finally:
        kit.MATS.clear()
        kit.MATS.update(was)
        kit.PATINA = patina


def cells_of(*things):
    """{cell: model}, each element in the cell its middle is in, or the nearest at or over the floor that can hold it."""
    out = {}
    for k, t, n, e in ((k, t, n, e) for k, t in enumerate(things) for n, e in enumerate(t.els)):
        at = e.c / 16
        near = sorted(((x, y, 0) for x in range(-6, 7) for y in range(0, 11)), key=lambda c: (c[0] + 0.5 - at[0]) ** 2 + (c[1] + 0.5 - at[1]) ** 2)
        for c in near[:9]:
            j = e.json(c)
            if -16 <= min(j['from'] + j['to']) and max(j['from'] + j['to']) <= 32:
                break
        else:
            raise SystemExit(f'{t.name}: no cell holds element {n} {e.tag} {e.c} {e.h}')
        j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': f'#{k}'} for f in e.faces}
        out.setdefault(c, []).append(j)
    maps = {**{str(k): f'mcslime:block/{t.name}' for k, t in enumerate(things)}, 'particle': f'mcslime:block/{things[0].name}'}
    return {c: {'ambientocclusion': False, 'textures': maps, 'elements': v} for c, v in sorted(out.items(), key=lambda i: (i[0][1], i[0][0]))}


def part(t, size=4.0, z=0.0):
    """The whole thing a quarter of its size with its foot at y = 0, x = z = 8 its middle: what a renderer draws (PartModel)."""
    els = []
    for n, e in enumerate(t.els):
        j = e.json()
        put = lambda p: [round(8 + (p[0] - 8) / size, 5), round(p[1] / size, 5), round(8 + (p[2] - z) / size, 5)]
        j['from'], j['to'] = put(j['from']), put(j['to'])
        if 'rotation' in j:
            j['rotation']['origin'] = put(j['rotation']['origin'])
        j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
        els.append(j)
    return {'textures': t.maps(), 'elements': els}


def java(cells):
    return f'''package com.pryuan.mcslime.block;

/** Where the parts of the Strand beam door's frame stand, written by docs/art_spec_v7/strand_gate/build_beam_door.py with their models: change them there. */
public final class StrandBeamDoorData {{
    /** From the cell over the floor in the door's middle: to the right as one looks at the front, and up. */
    public static final int[][] CELLS = {{{', '.join('{%d, %d}' % c[:2] for c in cells)}}};

    private StrandBeamDoorData() {{}}
}}
'''


if __name__ == '__main__':
    f, o, s, g, l = made('strand_beam_door', frame(), 51), made('strand_beam_door_ring', ring(), 52, True), made('strand_beam_door_seal', seal(), 54, True), made('strand_beam_gate', gate(), 53), made('strand_beam_light', light(), 55)
    cells = cells_of(f, o, s)
    files = {f'textures/block/{t.name}.png': t.rgba for t in (f, o, s, g, l)}
    files |= {'models/part/strand_beam_gate.json': part(g, z=8.0), 'models/part/strand_beam_light.json': part(l)}
    variants = {}
    for i, m in enumerate(cells.values()):
        files[f'models/block/strand_beam_door/{i}.json'] = m
        for face, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270)):
            variants[f'facing={face},part={i}'] = {'model': f'mcslime:block/strand_beam_door/{i}', **({'y': y} if y else {})}
    files['blockstates/strand_beam_door.json'] = {'variants': dict(sorted(variants.items()))}
    for t in (f, o, s, g, l):
        print(f'{t.name}: {len(t.els)} elements, {sum(len(e.faces) for e in t.els)} faces, {t.tw}x{t.th}')
    print(len(cells), 'cells')
    want = java(cells).replace('\n', '\r\n').encode('utf-8')
    same = JAVA.exists() and JAVA.read_bytes() == want
    if not same and '--check' not in sys.argv:
        JAVA.write_bytes(want)
    sys.exit(1 if (save(files) or not same) and '--check' in sys.argv else 0)
