#!/usr/bin/env python3
"""熔岩谷、粉雪崖、星光海濱方塊：連接（64×64、4×4）＋隨機（4 組共用塊邊框）材質（2026-12-10）。

使用者 2026-12-10：biome_audit.png 裡除了樹幹側面以外都要修，全部要做連接與隨機；畫的時候要考慮四周方塊，
以 9×9 格看隨機與連接，還有連續性。對照與重點見 island_block_references.md。

- 岩石、黏土、沙、雪、冰、遺跡石、發光岩、樹葉：連接＋隨機（PositionTiledBlockModel 的 template + maps）。
- 草頂：所有塊共用原本那一圈外框（才能和草側面接上），內部 4 組 × 16 塊都不同；草側面沿用原本 4 款。
- 樹幹頂面：一格就是一個截面，不能跨格連接，只做 4 款隨機（樹幹側面不動）。
- 16 px 單張保留給物品圖示與粒子。

用法（worktree 根目錄）：python -I docs/art_spec_v7/terrain/paint_island_connected.py <ember|powderfall|starlight> [--dry]
輸出：build/previews/island_<島>_9x9.png（9×9 場景＋連貫性報告）、island_<島>_maps.png（每個方塊 4 組大圖）。
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import ctm_core as C  # noqa: E402
import island_gens as G  # noqa: E402

DRY = '--dry' in sys.argv
ISLAND = next((a for a in sys.argv[1:] if not a.startswith('--')), 'ember')
W = C.Writer(Path(f'.texture_backups/2026-12-10_island_{ISLAND}'), DRY)


def tex(name: str) -> Image.Image:
    return Image.open(C.OUT / f'{name}.png').convert('RGBA')


# ---------------------------------------------------------------- palettes
def P(ramp, cold, **kw):
    return C.hs(ramp, cold, **kw)


EMBER = {
    'ember_ash_rock': dict(kind='cube', seed=401, pal=P(['#1f1d26', '#2a2732', '#35313e', '#403b49', '#4c4656', '#5e5768'], 250),
                           gen=G.cobbles(count=30, tones=(2, 3), speck=50)),
    'ember_boulder_rock': dict(kind='cube', seed=402, pal=P(['#55485f', '#63566e', '#71647c', '#7f7289', '#8d8097', '#a093a8'], 255),
                               gen=G.plates(count=11, aspect=1.25, tones=(2, 3, 3, 4), cracks=14, grains=((1, 380), (-1, 380)))),
    'ember_boulder_rock_dark': dict(kind='cube', seed=403, pal=P(['#353045', '#403a51', '#4b445d', '#564e68', '#625a74', '#726984'], 250),
                                    gen=G.plates(count=13, aspect=1.25, tones=(2, 3, 3, 4), cracks=12, grains=((1, 420), (-1, 420)))),
    'ember_clay_orange': dict(kind='column', seed=410,
                              pal=P(['#7b2a23', '#93402f', '#a7553a', '#b76b46', '#c78455', '#d79f69'], 345),
                              gen=G.strata(lines=13, amp=1.4, tones=(2, 3, 4, 3), seam_dark=.35, lip=.25, pockets=3, joints=2, band_mode=True, fade=(-.2, .4), grains=((1, 190), (-1, 190))),
                              end_gen=G.sandy(base=3, patch=1.0, cracks=9, crack_lit=.5, pits=10, hi=5)),
    'ember_clay_red': dict(kind='column', seed=411,
                           pal=P(['#5d1c28', '#72272d', '#863534', '#98463d', '#aa5a4a', '#bd735d'], 335),
                           gen=G.strata(lines=12, amp=1.6, tones=(2, 3, 4, 3, 4, 2), seam_dark=.35, lip=.25, pockets=3, joints=2, band_mode=True, fade=(-.2, .4), grains=((1, 190), (-1, 190))),
                           end_gen=G.sandy(base=3, patch=1.0, cracks=8, crack_lit=.5, pits=10, hi=5)),
    'ember_clay_yellow': dict(kind='column', seed=412,
                              pal=P(['#8a4c2e', '#a16538', '#b47c44', '#c49350', '#d3aa60', '#e1c177'], 15),
                              gen=G.strata(lines=14, amp=1.3, tones=(2, 3, 4, 3), seam_dark=.3, lip=.25, pockets=3, joints=2, band_mode=True, fade=(-.2, .4), grains=((1, 190), (-1, 190))),
                              end_gen=G.sandy(base=3, patch=1.0, cracks=9, crack_lit=.5, pits=10, hi=5)),
    'ember_soil': dict(kind='cube', seed=420, pal=P(['#4a3322', '#5b402b', '#6a4b33', '#78563b', '#866245', '#987452'], 330),
                       gen=G.sandy(base=3, patch=1.0, pebbles=14, pebble_tones=(1, 5), pits=8, grains=((1, 520), (-1, 520)))),
    'ev_magma_crack': dict(kind='cube', seed=430,
                           pal=P(['#1b1a21', '#24212b', '#2e2a36', '#383340', '#433d4c', '#524a5a'], 260) + ['#a8331a', '#e57a2c', '#ffcf6a', '#6a2418'],
                           gen=G.crack_net(dict(count=14, aspect=1.2, tones=(2, 3, 3, 4), cracks=6), mains=9, branches=3, side=14,
                                           line=6, hot=7, rim=9, rim_p=.6)),
    'ev_amber_glow': dict(kind='cube', seed=431, pal=P(['#7d3414', '#9c4b1d', '#ba6727', '#d18534', '#e4a647', '#f6cd6a'], 350, warm=8),
                          gen=G.clumps(count=34, r=(2.2, 4.6), bg=(2, 3), core=5, grains=((1, 330), (-1, 330)))),
    'ember_cypress_leaves': dict(kind='leaves', seed=440, pal=P(['#4f1c0d', '#6f3012', '#8f4a18', '#ac6620', '#c4832c', '#d9a242'], 340),
                                 gen=G.lobes(count=150, r=(2.3, 3.6), holes=.16, veins=60)),
    'ember_red_shrub': dict(kind='leaves', seed=441, pal=P(['#3f1230', '#561b38', '#6c243e', '#823044', '#983e4b', '#ad5458'], 320),
                            gen=G.lobes(count=140, r=(2.4, 3.8), holes=.10, veins=60)),
    'ev_palm_leaves': dict(kind='leaves', seed=442, pal=P(['#10382a', '#184b31', '#225f39', '#2f7541', '#438d4b', '#5fa65a'], 200),
                           gen=G.lobes(count=230, r=(1.2, 1.8), elong=2.6, angle=.55, tilt=.35, holes=.24, veins=60)),
    'ember_grass': dict(kind='grass', seed=450, top='ember_grass_top', side='ember_grass_side', soil='ember_soil'),
    'ember_teal_grass': dict(kind='grass', seed=451, top='ember_teal_grass_top', side='ember_teal_grass_side', soil='ember_soil'),
    'ev_amber_log': dict(kind='log', seed=460, pal=['#4c2213', '#612f1c', '#7c4a27', '#93622f', '#a87c3c', '#bd9650'],
                         top=dict(rings=4, bark=(0, 1), wood=(2, 3, 4, 5), square=.55)),
    'ev_charwood_log': dict(kind='log', seed=461, pal=['#241a1d', '#38282b', '#4a3536', '#5c4642', '#6e584f', '#80695e', '#8a2a18'],
                            top=dict(rings=4, bark=(0, 1), wood=(2, 3, 4, 5), square=.75, cracks=2), embers=True),
    'ev_palm_log': dict(kind='log', seed=462, pal=['#4e3122', '#5f3d2a', '#775239', '#8f6f4a', '#a68e61', '#bdae7d'],
                        top=dict(bark=(0, 1), wood=(2, 3, 4, 5), fibrous=True, cracks=0)),
}


POWDERFALL = {
    'frozen_stone': dict(kind='cube', seed=501, pal=P(['#2c4573', '#365686', '#416898', '#4d7ba9', '#5f91ba', '#8cc0d8'], 235),
                         gen=G.plates(count=17, aspect=1.15, tones=(2, 3, 3, 4), edge='light', cracks=8, grains=((1, 300), (-1, 300)))),
    'frozen_stone_bricks': dict(kind='cube', seed=502, pal=P(['#263453', '#34476a', '#44597f', '#556d93', '#6985a8', '#86a3c0'], 235),
                                gen=G.bricks(course=8, lmin=7, lmax=12, tones=(2, 3, 3), chips=10)),
    'icy_glacier_stone': dict(kind='cube', seed=503,
                              pal=P(['#4a72a0', '#5b88b4', '#6e9ec5', '#83b3d3', '#9bc8df', '#b6dcea'], 230) + ['#dff3f8', '#f0fbfd', '#41659a'],
                              gen=G.crack_net(dict(count=10, aspect=1.1, tones=(2, 3, 3, 4), edge='light', cracks=4, grains=((1, 260), (-1, 260))),
                                              mains=6, branches=3, side=10, line=6, hot=7, rim=8, rim_p=.3, under=8)),
    'sr2_glacier_ice': dict(kind='cube', seed=504, pal=P(['#3b6085', '#477396', '#5486a6', '#6299b5', '#73acc3', '#8fc4d4'], 225),
                            gen=G.strata(lines=8, amp=3.6, ks=(1, 2, 2), tones=(2, 3, 4, 3), seam_dark=.45, lip=.6, pockets=4, joints=0,
                                         wiggle=1.3, grains=((1, 240), (-1, 240)))),
    'sr2_snow': dict(kind='cube', seed=505, pal=P(['#a2b3d6', '#afc0df', '#bccce7', '#c9d8ee', '#d6e3f4', '#e3edf9'], 245, warm=6) + ['#f4f9fe'],
                     gen=G.sandy(base=3, patch=1.0, ripple=7, ripple_amp=1.6, sparkle=10, sparkle_idx=6, lo=1, hi=5)),
}


def rock(seed, ramp, cold, **kw):
    a = dict(lines=9, amp=2.8, ks=(1, 2), tones=(2, 3, 4, 3, 4, 2), seam_dark=.5, lip=.5, pockets=4, joints=1, wiggle=1.0,
             grains=((1, 380), (-1, 380)))
    a.update(kw)
    return dict(kind='cube', seed=seed, pal=P(ramp, cold), gen=G.strata(**a))


def sand(seed, ramp, cold, **kw):
    a = dict(base=3, patch=1.05, ripple=7, ripple_amp=1.3, pits=4, sparkle=5, sparkle_idx=5, hi=5, grains=((1, 520), (-1, 520)))
    a.update(kw)
    return dict(kind='cube', seed=seed, pal=P(ramp, cold, warm=8), gen=G.sandy(**a))


SS_STONE = dict(base=3, patch=1.05, pits=8, hair=3, hi=5, grains=((1, 560), (-1, 560)))
STARLIGHT = {
    'ss_white_rock': rock(601, ['#a69eb0', '#b4adbe', '#c2bbcb', '#cfc9d8', '#dbd6e3', '#e7e3ee'], 265, lines=11, amp=2.0),
    'ss_blue_rock': rock(602, ['#3d5690', '#4a69a3', '#587eb5', '#6894c5', '#7caad3', '#97c2e1'], 235),
    'ss_cyan_rock': rock(603, ['#253d8c', '#2e50a4', '#3965b8', '#497dc9', '#5e97d6', '#7bb2e2'], 240, lines=8, amp=3.4),
    'ss_magenta_rock': rock(604, ['#782d75', '#923888', '#a94897', '#bd5ca5', '#cf73b3', '#de8ec2'], 290, lines=10, amp=3.0, ks=(1, 1, 2), grains=((1, 520), (-1, 520))),
    'ss_pink_rock': rock(605, ['#814e6d', '#986081', '#ad7393', '#c087a4', '#d09db4', '#dfb6c5'], 300, lines=10, amp=2.4),
    'ss_cave_rock': rock(606, ['#272239', '#312b47', '#3c3555', '#474063', '#544c72', '#635b82'], 255, amp=1.3, ks=(1,),
                         tones=(1, 2, 3, 2, 3), seam_dark=.7, lines=12, grains=((1, 480), (-1, 480))),
    'ss_golden_sand': sand(611, ['#b78c4e', '#c79e5c', '#d4ae6b', '#dfbe7b', '#e9cd8e', '#f1dca5'], 25),
    'ss_blue_sand': sand(612, ['#7d98c0', '#8ca9cd', '#9bb9d8', '#aac8e1', '#bad6ea', '#cbe3f1'], 230),
    'ss_pink_sand': sand(613, ['#bb88a4', '#c797b0', '#d2a6bb', '#dcb4c5', '#e5c3cf', '#eed3db'], 320),
    'ss_sandstone': dict(kind='bottomtop', seed=620, pal=P(['#b98f56', '#c79f63', '#d3af72', '#dfbf82', '#e8cd94', '#f0dbaa'], 20, warm=8),
                         gen=G.strata(lines=16, amp=.9, ks=(1, 2), tones=(2, 3, 3, 4), seam_dark=.4, lip=.45, pockets=2, joints=1, wiggle=.4,
                                      grains=((1, 220), (-1, 220))),
                         end_gen=G.sandy(base=3, patch=1.0, pits=6, hi=5, grains=((1, 520), (-1, 520))),
                         bottom_gen=G.sandy(base=3, patch=1.2, pebbles=12, pebble_tones=(1, 5), hi=5, grains=((1, 560), (-1, 560)))),
    'ss_sandstone_amber': dict(kind='column', seed=621, pal=P(['#85532a', '#9b6531', '#b0793b', '#c28f48', '#d2a65a', '#e0bd73'], 10, warm=8),
                               gen=G.strata(lines=16, amp=.9, ks=(1, 2), tones=(2, 3, 3, 4), seam_dark=.4, lip=.45, pockets=2, joints=1, wiggle=.4,
                                            grains=((1, 220), (-1, 220))),
                               end_gen=G.sandy(base=3, patch=1.15, pits=6, hi=5, grains=((1, 640), (-1, 640)))),
    'ss_sandstone_rose': dict(kind='column', seed=622, pal=P(['#74374a', '#8a4559', '#a05769', '#b46b7b', '#c6838f', '#d69ea6'], 330, warm=8),
                              gen=G.strata(lines=16, amp=.9, ks=(1, 2), tones=(2, 3, 3, 4), seam_dark=.4, lip=.45, pockets=2, joints=1, wiggle=.4,
                                           grains=((1, 220), (-1, 220))),
                              end_gen=G.sandy(base=3, patch=1.15, pits=6, hi=5, grains=((1, 640), (-1, 640)))),
    'ss_ruin_stone': dict(kind='cube', seed=630, pal=P(['#8d87a7', '#9892b1', '#a39dbb', '#aea8c5', '#bab4cf', '#c7c1d9'], 255, warm=6),
                          gen=G.sandy(**SS_STONE)),
    'ss_ruin_stone_pale': dict(kind='cube', seed=631, pal=P(['#b1abc5', '#bbb5ce', '#c5bfd7', '#cec9df', '#d8d3e7', '#e2deee'], 255, warm=6),
                               gen=G.sandy(**SS_STONE)),
    'ss_ruin_stone_rose': dict(kind='cube', seed=632, pal=P(['#b695b4', '#c0a0be', '#c9abc8', '#d2b6d0', '#dbc2d8', '#e4cfe1'], 300, warm=6),
                               gen=G.sandy(**SS_STONE)),
    'ss_ruin_seam': dict(kind='cube', seed=633, pal=P(['#46435f', '#514d6b', '#5c5876', '#676381', '#736e8c', '#827c99'], 255),
                         gen=G.bricks(course=4, lmin=5, lmax=10, tones=(2, 3, 3), chips=6, grains=((1, 140), (-1, 140)))),
    'ss_ruin_carving': dict(kind='cube', seed=634, pal=P(['#6f6a8c', '#857fa1', '#a39dbb', '#aea8c5', '#bab4cf', '#c9c3da'], 255, warm=6),
                            gen=G.carving(), roll=False, warp=0),
    'ss_star_glow': dict(kind='cube', seed=640, pal=P(['#4a2152', '#5e2c68', '#74397c', '#8a4a8f', '#a160a3', '#ba7bb8'], 280, warm=6) + ['#f0b8ec', '#fff0fb'],
                         gen=G.clumps(count=22, r=(2.0, 4.4), bg=(1, 2, 3), core=5, stars=26, star_idx=(6, 7), grains=((1, 420), (-1, 420)))),
    'starlight_blue_leaves': dict(kind='leaves', seed=650, pal=P(['#14306a', '#1f4a86', '#2d67a1', '#4386bb', '#5fa7d0', '#82c6e0'], 230),
                                  gen=G.lobes(count=150, r=(2.3, 3.6), holes=.14, veins=60)),
    'starlight_pink_leaves': dict(kind='leaves', seed=651, pal=P(['#5e1d55', '#7f2c6b', '#a14180', '#bd5b93', '#d379a6', '#e59ab9'], 300),
                                  gen=G.lobes(count=150, r=(2.3, 3.6), holes=.14, veins=60)),
    'starlight_violet_leaves': dict(kind='leaves', seed=652, pal=P(['#331d58', '#4c2a78', '#673b95', '#8452ae', '#a06dc4', '#bd8ed6'], 265),
                                    gen=G.lobes(count=150, r=(2.3, 3.6), holes=.14, veins=60)),
    'starlight_blue_grass': dict(kind='grass', seed=660, top='starlight_blue_grass_top', side='starlight_blue_grass_side', soil='ss_white_rock'),
    'starlight_pink_grass': dict(kind='grass', seed=661, top='starlight_pink_grass_top', side='starlight_pink_grass_side', soil='ss_white_rock'),
    'ss_puffball_log': dict(kind='log', seed=670, pal=['#3f2540', '#55345a', '#8d6b8a', '#a8849f', '#bf9db3', '#d3b7c7'],
                            top=dict(rings=3, bark=(0, 1), wood=(2, 3, 4, 5), square=.3, cracks=0)),
}


SPECS = {'ember': EMBER, 'powderfall': POWDERFALL, 'starlight': STARLIGHT}


# ---------------------------------------------------------------- building one block
def ring_indices(top16: Image.Image, pal7) -> np.ndarray:
    a = np.array(top16.convert('RGB'))
    cols = np.array([C.hx(c) for c in pal7])
    d = ((a[:, :, None, :].astype(int) - cols[None, None, :, :]) ** 2).sum(-1)
    return d.argmin(-1)


def grass_palette(top: str) -> list[str]:
    a = np.concatenate([np.array(tex(top + s).convert('RGB')).reshape(-1, 3) for s in ('', '_v1', '_v2', '_v3')])
    cols = np.unique(a, axis=0)
    cols = cols[np.argsort(cols @ [.2126, .7152, .0722])]
    return ['#%02x%02x%02x' % tuple(c) for c in cols]


def grass_remix(top: str, pal, seed: int) -> list[np.ndarray]:
    """Grass tops keep the approved painting: every block starts from one of the 4 existing tops and takes 3~5
    rectangles from the others at the same place (all 4 share the outer ring, so the ring and the grass sides match)."""
    src = [ring_indices(tex(top + s), pal) for s in ('', '_v1', '_v2', '_v3')]
    r = random.Random(seed)
    sets = []
    for _ in range(C.NSETS):
        big = np.zeros((C.S, C.S), int)
        for j in range(C.T):
            for i in range(C.T):
                t = src[r.randrange(4)].copy()
                for _ in range(r.randint(2, 4)):
                    o = src[r.randrange(4)]
                    cx, cy, rx, ry = r.uniform(4, 11), r.uniform(4, 11), r.uniform(2, 3.6), r.uniform(2, 3.6)
                    for yy in range(1, 15):
                        for xx in range(1, 15):
                            if ((xx + .5 - cx) / rx) ** 2 + ((yy + .5 - cy) / ry) ** 2 <= 1:
                                t[yy, xx] = o[yy, xx]
                big[j * 16:j * 16 + 16, i * 16:i * 16 + 16] = t
        sets.append(C.deorphan(big, only=~C.ring_mask()))
    return sets


def best_small(g, seed: int, pal, alpha=None, roll=True) -> Image.Image:
    """The 16 px single texture (item icon, particles): the least flat of 6 seeds, rolled so its own edge is quiet."""
    best = None
    for k in range(6):
        im = C.render(g(16, random.Random(seed + 5 + 11 * k), random.Random(seed + 6 + 11 * k), False), pal, alpha)
        im = C.small_roll(im) if roll else im
        mx, nc = C.flat_stats(im)
        score = mx + max(C.seam(im, im, True), C.seam(im, im, False)) * .1 - nc * .01
        if best is None or score < best[0]:
            best = (score, im)
    return best[1]


def build(name: str, spec: dict) -> dict:
    """Returns {'maps': {slot: [4 images]}, 'small': {texname: image}, 'state': blockstate json, 'models': {path: json}}."""
    kind, seed = spec['kind'], spec['seed']
    res = {'maps': {}, 'small': {}, 'models': {}, 'lines': []}
    if kind == 'grass':
        pal = grass_palette(spec['top'])
        best = None
        for k in range(5):                              # keep the remix whose block lines are quietest
            maps = [C.render(s, pal) for s in grass_remix(spec['top'], pal, seed + 101 * k)]
            rr = random.Random(3)
            sc = max(C.line_score(C.mixed(maps, rr)) for _ in range(6))
            if best is None or sc < best[0]:
                best = (sc, maps)
        res['maps'][spec['top']] = best[1]
        soil = SOIL_MAPS[spec['soil']]
        sides = [spec['side']] + [f"{spec['side']}_v{k}" for k in (1, 2, 3)]
        tops = [f"{spec['top']}_ctm"] + [f"{spec['top']}_ctm_v{k}" for k in (1, 2, 3)]
        res['state'] = C.ctm_state('grass4', [{'top': f'mcslime:block/{t}', 'side': f'mcslime:block/{s}',
                                               'bottom': f'mcslime:block/{b}'} for t, s, b in zip(tops, sides, soil)])
        base_big = []
        for sfx in ('', '_v1', '_v2', '_v3'):
            b = Image.new('RGBA', (C.S, C.S))
            for i in range(C.T):
                for j in range(C.T):
                    b.paste(tex(spec['top'] + sfx), (i * 16, j * 16))
            base_big.append(b)
        rr = random.Random(3)
        ref = max(C.line_score(C.mixed(base_big, rr)) for _ in range(6))
        got = C.check_block(spec['top'] + '（共用外圈）', res['maps'][spec['top']])
        rr = random.Random(3)
        mix = max(C.line_score(C.mixed(res['maps'][spec['top']], rr)) for _ in range(6))
        if got[0].startswith('⚠') and mix <= ref + 0.15:
            got[0] = 'ok' + got[0][2:]
        got[0] += f'  （原本 4 款 {ref:.2f}）'
        res['lines'] += got
        top_rows = [np.array(m)[[k * 16 + 15 for k in range(4)]] for m in res['maps'][spec['top']]]
        side_rows = [np.array(tex(s))[0] for s in sides]
        worst = max(int(np.abs(tr[:, u * 16:(u + 1) * 16, :3].astype(int) - sr[:, :3].astype(int)).max())
                    for tr in top_rows for sr in side_rows for u in range(4))
        res['lines'].append(f'{"ok" if worst == 0 else "⚠":2}   └ 草頂每一塊南緣 ↔ 每款草側面最上列 最大色差 {worst}（0＝完全接上）')
        return res
    if kind == 'log':
        pal = spec['pal']
        tops = []
        for k in range(4):
            r = random.Random(seed * 3 + k)
            idx = G.log_top(seed * 3 + k, offset=(r.choice((-1, 0, 0, 1)) * .5, r.choice((-1, 0, 0, 1)) * .5), **spec['top'])
            if spec.get('embers'):
                rr = random.Random(seed + 50 + k)
                for _ in range(2 + k % 2):                 # a few ember-red specks in the char cracks
                    ys, xs = np.nonzero(idx[1:15, 1:15] == 2)
                    if len(xs):
                        j = rr.randrange(len(xs)); idx[ys[j] + 1, xs[j] + 1] = 6
            tops.append(C.render(idx, pal))
        top = f'{name}_top'
        res['small'][top] = tops[0]
        for k in (1, 2, 3):
            res['small'][f'{top}_v{k}'] = tops[k]
            res['models'][C.MODELS / f'{name}_v{k}.json'] = {
                'parent': 'minecraft:block/cube_column',
                'textures': {'side': f'mcslime:block/{name}', 'end': f'mcslime:block/{top}_v{k}', 'particle': f'mcslime:block/{name}'}}
        models = [f'mcslime:block/{name}'] + [f'mcslime:block/{name}_v{k}' for k in (1, 2, 3)]
        rot = {'axis=x': {'x': 90, 'y': 90}, 'axis=y': {}, 'axis=z': {'x': 90}}
        res['state'] = {'variants': {a: [dict({'model': m}, **r) for m in models] for a, r in rot.items()}}
        worst = max(max(C.seam(a, b, True), C.seam(a, b, False)) for a in tops for b in tops)
        res['lines'].append(f'{"ok":2} {top:26} 4 款截面（樹幹頂面只做隨機；鄰格之間是樹皮對樹皮） 最差接縫 {worst:.2f}')
        return res
    pal = spec['pal']
    alpha = 9 if kind == 'leaves' else None
    keep = (9,) if kind == 'leaves' else ()
    sets = C.make_sets(spec['gen'], seed, pal, keep=keep, warp=spec.get('warp', 1.6), roll=spec.get('roll', True))
    res['maps'][name] = [C.render(s, pal, alpha) for s in sets]
    small = best_small(spec['gen'], seed, pal, alpha, roll=spec.get('roll', True))
    res['small'][name] = small
    res['lines'] += C.check_block(name, res['maps'][name], small, holes=kind == 'leaves', designed=spec.get('roll', True) is False)
    slots = {'side': name, 'top': name, 'bottom': name}
    if kind == 'column':
        end = f'{name}_top'
        esets = C.make_sets(spec['end_gen'], seed + 100, pal)
        res['maps'][end] = [C.render(s, pal) for s in esets]
        res['small'][end] = best_small(spec['end_gen'], seed + 100, pal)
        res['lines'] += C.check_block(end, res['maps'][end], res['small'][end])
        slots = {'side': name, 'top': end, 'bottom': end}
    if kind == 'bottomtop':
        for key, g, off in (('top', spec['end_gen'], 100), ('bottom', spec['bottom_gen'], 200)):
            t = f'{name}_{key}'
            ts = C.make_sets(g, seed + off, pal)
            res['maps'][t] = [C.render(s, pal) for s in ts]
            res['small'][t] = best_small(g, seed + off, pal)
            res['lines'] += C.check_block(t, res['maps'][t], res['small'][t])
        slots = {'side': name, 'top': f'{name}_top', 'bottom': f'{name}_bottom'}
    names = lambda t: [f'{t}_ctm'] + [f'{t}_ctm_v{k}' for k in (1, 2, 3)]
    maps = [{s: f'mcslime:block/{names(t)[k]}' for s, t in slots.items()} for k in range(4)]
    res['state'] = C.ctm_state('leaves4' if kind == 'leaves' else 'cube4', maps)
    return res


SOIL_MAPS: dict[str, list[str]] = {}


def write(name: str, res: dict):
    for t, ims in res['maps'].items():
        for k, im in enumerate(ims):
            W.image(C.OUT / (f'{t}_ctm.png' if k == 0 else f'{t}_ctm_v{k}.png'), im)
    for t, im in res['small'].items():
        W.image(C.OUT / f'{t}.png', im)
    for p, m in res['models'].items():
        W.json(p, m)
    W.json(C.STATES / f'{name}.json', res['state'])


# ---------------------------------------------------------------- 9x9 scenes
def maps_of(results, t):
    for r in results.values():
        if t in r['maps']:
            return r['maps'][t]
    raise KeyError(t)


def ember_scenes(R) -> list:
    rng = random.Random(7)
    clay = {'o': maps_of(R, 'ember_clay_orange'), 'r': maps_of(R, 'ember_clay_red'), 'y': maps_of(R, 'ember_clay_yellow'),
            'b': maps_of(R, 'ember_boulder_rock')}
    sides = [tex('ember_grass_side')] + [tex(f'ember_grass_side_v{k}') for k in (1, 2, 3)]
    noise = [rng.uniform(-1, 1) for _ in range(9)]

    def cliff(x, y):                                   # grass cap, then clay bands as worldgen stacks them
        if y == 80:
            return sides[C.pick_set(x, y, 0, 3)]
        band = int((80 - y + 0.6 * noise[x % 9] + 1) / 2.5) % 5
        return clay['oyrob'[band]]
    boulder = maps_of(R, 'ember_boulder_rock'); dark = maps_of(R, 'ember_boulder_rock_dark')
    glow = maps_of(R, 'ev_amber_glow')

    def bwall(x, y):
        if y == 80:
            return sides[C.pick_set(x, y, 0, 3)]
        h = C.pick_set(x * 7, y * 3, 11, 0, 100)
        return glow if (x, y) in ((6, 75), (6, 74), (7, 75)) else dark if h < 12 else boulder
    ash = maps_of(R, 'ember_ash_rock'); magma = maps_of(R, 'ev_magma_crack')
    g1 = maps_of(R, 'ember_grass_top'); g2 = maps_of(R, 'ember_teal_grass_top')
    tops = {'o': maps_of(R, 'ember_clay_orange_top'), 'r': maps_of(R, 'ember_clay_red_top'), 'y': maps_of(R, 'ember_clay_yellow_top')}
    leaves = [(n, maps_of(R, n)) for n in ('ember_cypress_leaves', 'ember_red_shrub', 'ev_palm_leaves')]
    sky = (150, 120, 120, 255)

    def leaf_floor(m):
        im = Image.new('RGBA', (144, 144), sky)
        im.alpha_composite(C.wall(9, 9, lambda x, y: m))
        return im
    logs = Image.new('RGBA', (144, 144), (40, 40, 48, 255))
    for i, n in enumerate(('ev_amber_log', 'ev_charwood_log', 'ev_palm_log')):
        tops_ = [R[n]['small'][f'{n}_top']] + [R[n]['small'][f'{n}_top_v{k}'] for k in (1, 2, 3)]
        for k, t_ in enumerate(tops_):
            logs.alpha_composite(t_, (k * 18, i * 48))
            logs.alpha_composite(tex(n), (k * 18, i * 48 + 16))
        for c in range(4):                               # a 2x2 bundle of tops as they meet in a log pile
            logs.alpha_composite(tops_[C.pick_set(c % 2, 70, c // 2 + i * 9, 1)], (80 + (c % 2) * 16, i * 48 + (c // 2) * 16))
    return [
        ('黏土崖（南面，草＋橘黃紅黏土層）', C.wall(9, 9, cliff)),
        ('巨石牆＋暗色巨石 12%＋琥珀光岩', C.wall(9, 9, bwall)),
        ('灰燼岩地面＋裂紋熔岩（俯視）', C.floor(9, 9, lambda x, z: magma if (x - 5) ** 2 + (z - 4) ** 2 < 7 else ash)),
        ('琥珀草＋青綠草（俯視）', C.floor(9, 9, lambda x, z: g2 if x + z > 11 else g1)),
        ('黏土頂面三色（俯視）', C.floor(9, 9, lambda x, z: tops['oyr'[(x // 3 + z // 4) % 3]])),
        ('焦黑樹冠（紅灌木葉）', leaf_floor(leaves[1][1])),
        ('琥珀柏樹冠', leaf_floor(leaves[0][1])),
        ('棕櫚葉', leaf_floor(leaves[2][1])),
        ('樹幹頂面 4 款隨機（琥珀／焦木／棕櫚）', logs),
        ('土（草方塊底面）', C.floor(9, 9, lambda x, z: maps_of(R, 'ember_soil'))),
    ]


def powderfall_scenes(R) -> list:
    fs, gs, gi, sn, br = (maps_of(R, n) for n in ('frozen_stone', 'icy_glacier_stone', 'sr2_glacier_ice', 'sr2_snow', 'frozen_stone_bricks'))

    def cliff(x, y):                                   # snow on top, frozen stone with 15% glacier stone (worldgen hash)
        if y == 80:
            return sn
        return gs if C.pick_set(x * 5, y * 9, 3, 0, 100) < 15 else fs

    def glacier(x, y):                                 # wall bands: glacier ice / glacier stone, snow one deep
        if y == 80:
            return sn
        return [gi, gi, gs, gi][int((80 - y + (x % 3 == 0)) / 2) % 4]
    return [
        ('岩崖（雪＋冰凍岩，15% 冰川岩）', C.wall(9, 9, cliff)),
        ('冰川牆（冰川冰／冰川岩層＋雪）', C.wall(9, 9, glacier)),
        ('雪地（俯視）', C.floor(9, 9, lambda x, z: sn)),
        ('冰凍岩地面＋冰川岩（俯視）', C.floor(9, 9, lambda x, z: gs if (x - 3) ** 2 + (z - 5) ** 2 < 6 else fs)),
        ('冰凍石磚牆', C.wall(9, 9, lambda x, y: br)),
        ('冰川冰（俯視）', C.floor(9, 9, lambda x, z: gi)),
    ]


def starlight_scenes(R) -> list:
    m = {n: maps_of(R, n) for r in R.values() for n in r['maps']}
    bside = [tex('starlight_blue_grass_side')] + [tex(f'starlight_blue_grass_side_v{k}') for k in (1, 2, 3)]
    pside = [tex('starlight_pink_grass_side')] + [tex(f'starlight_pink_grass_side_v{k}') for k in (1, 2, 3)]

    def blue_cliff(x, y):
        if y == 80:
            return bside[C.pick_set(x, y, 0, 3)]
        if y == 79:
            return m['ss_white_rock']
        return [m['ss_white_rock'], m['ss_white_rock'], m['ss_blue_rock'], m['ss_white_rock'], m['ss_cyan_rock']][int((79 - y + (x % 4 == 1)) / 2) % 5]

    def pink_cliff(x, y):
        if y == 80:
            return pside[C.pick_set(x, y, 0, 3)]
        if y == 79:
            return m['ss_white_rock']
        return [m['ss_pink_rock'], m['ss_pink_rock'], m['ss_white_rock'], m['ss_magenta_rock']][int((79 - y + (x % 3 == 2)) / 2) % 4]

    def sand_cliff(x, y):
        if y == 80:
            return m['ss_golden_sand']
        return [m['ss_sandstone'], m['ss_sandstone_amber'], m['ss_sandstone'], m['ss_sandstone_rose']][int((80 - y) / 2.5) % 4]

    def beach(x, z):
        if z < 3:
            return m['ss_sandstone_top']
        if (x - 6) ** 2 + (z - 6) ** 2 < 5:
            return m['ss_pink_sand']
        return m['ss_blue_sand'] if x < 2 and z > 5 else m['ss_golden_sand']

    def ruin(x, y):                                    # stones 3 high: pale lit top row, seam course, some carvings
        fy = (80 - y) % 4
        if fy == 3:
            return m['ss_ruin_seam']
        if fy == 0:
            return m['ss_ruin_stone_pale']
        if fy == 1 and x in (2, 6):
            return m['ss_ruin_carving']
        return m['ss_ruin_stone_rose'] if C.pick_set(x // 3, y // 4, 1, 0, 10) < 2 else m['ss_ruin_stone']

    def cave(x, y):
        if y <= 73:
            return m['ss_golden_sand']
        return m['ss_star_glow'] if (x, y) in ((2, 77), (3, 77), (6, 75)) else m['ss_cave_rock']
    leaves = Image.new('RGBA', (144, 144), (150, 120, 150, 255))
    leaves.alpha_composite(C.wall(9, 9, lambda x, y: m['starlight_blue_leaves'] if x < 3 else m['starlight_pink_leaves'] if x < 6 else m['starlight_violet_leaves']))
    logs = Image.new('RGBA', (144, 64), (40, 40, 48, 255))
    tops_ = [R['ss_puffball_log']['small']['ss_puffball_log_top']] + [R['ss_puffball_log']['small'][f'ss_puffball_log_top_v{k}'] for k in (1, 2, 3)]
    for k, t_ in enumerate(tops_):
        logs.alpha_composite(t_, (k * 18, 0))
        logs.alpha_composite(tex('ss_puffball_log'), (k * 18, 16))
    for c in range(4):
        logs.alpha_composite(tops_[C.pick_set(c % 2, 70, c // 2, 1)], (80 + (c % 2) * 16, (c // 2) * 16))
    return [
        ('藍側岩崖（藍草＋白／藍／青岩層）', C.wall(9, 9, blue_cliff)),
        ('粉側岩崖（粉草＋粉／白／洋紅岩層）', C.wall(9, 9, pink_cliff)),
        ('砂岩崖（金沙＋砂岩／琥珀／玫瑰層）', C.wall(9, 9, sand_cliff)),
        ('海灘（俯視：砂岩頂、金沙、粉沙、藍沙）', C.floor(9, 9, beach)),
        ('遺跡牆（石、淺色頂列、石縫列、刻紋）', C.wall(9, 9, ruin)),
        ('洞穴（洞穴岩＋星光岩＋金沙）', C.wall(9, 9, cave)),
        ('藍草＋粉草（俯視）', C.floor(9, 9, lambda x, z: m['starlight_pink_grass_top'] if x > z else m['starlight_blue_grass_top'])),
        ('樹冠：藍｜粉｜紫', leaves),
        ('噗噗菇樹幹頂 4 款', logs),
    ]


SCENES = {'ember': ember_scenes, 'powderfall': powderfall_scenes, 'starlight': starlight_scenes}


def maps_sheet(R, path: Path):
    rows = [(t, ims) for r in R.values() for t, ims in r['maps'].items()]
    out = Image.new('RGB', (4 * 136 + 220, len(rows) * 136), (26, 26, 32))
    from PIL import ImageDraw
    d = ImageDraw.Draw(out)
    d.font = C.FONT
    for i, (t, ims) in enumerate(rows):
        for k, im in enumerate(ims):
            bg = Image.new('RGBA', im.size, (150, 120, 120, 255))
            bg.alpha_composite(im)
            out.paste(bg.resize((128, 128), Image.NEAREST).convert('RGB'), (k * 136, i * 136 + 4))
        d.text((4 * 136 + 6, i * 136 + 50), t, fill=(255, 230, 120))
    out.save(path)


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    spec = SPECS[ISLAND]
    R = {}
    for name, s in spec.items():                       # soils first: grass blocks use them as their bottom
        if name in {v.get('soil') for v in spec.values()}:
            R[name] = build(name, s)
            SOIL_MAPS[name] = [f'{name}_ctm'] + [f'{name}_ctm_v{k}' for k in (1, 2, 3)]
    for name, s in spec.items():
        if name not in R:
            R[name] = build(name, s)
    lines = [ln for r in R.values() for ln in r['lines']]
    bad = sum(ln.startswith('⚠') for ln in lines)
    lines.append(f'== 需要注意：{bad} 項（接縫門檻 {C.LIMIT}，格線強度 ≤ 1.6，最大單色 ≤ 40%，色數 ≥ 5）')
    print('\n'.join(lines))
    C.sheet(SCENES[ISLAND](R), Path(f'build/previews/island_{ISLAND}_9x9.png'), lines)
    maps_sheet(R, Path(f'build/previews/island_{ISLAND}_maps.png'))
    C.templates(W)
    for name, r in R.items():
        write(name, r)
    print(f'{len(W.written)} files', '(dry run)' if DRY else '')


if __name__ == '__main__':
    main()
