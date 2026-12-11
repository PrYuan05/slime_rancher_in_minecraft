"""Portal switch, 1:1 with SR2, as a real block model of big elements (user, 2026-12-11: keep the textures, build it
from big blocks, slanted ones are fine). Run: python -I build_model.py  (from this folder).

Material brief (minecraft-texture-crafter step 0)
1. What: SR2's ancient portal switch (objLabyrinthPortalSwitch): a low carved stone dais, a flared neck, and on it a
   stone ball with a round button front and back, framed in bronze. The user wants it white, and the centre cube to
   carry the design, so the ball becomes a 16 px cube. Placed in Rainbow Fields, lit by open sky.
2. Surface: matt, fine-grained white stone (soft, narrow contrast, 2-6 px clusters, no hot single highlights);
   carved grooves (SR2's swirl relief) one step darker; bronze is a polished metal band (high contrast, sheen along
   its length); the button ring is the only emissive part (dark when off, rainbow when on).
3. Real-world analogue: weathered white marble / Carrara with shallow carved relief; aged rose bronze.
4. Vanilla anchor: block/calcite.png and block/polished_diorite.png for the white stone's value span (0.4-0.9) and
   cluster size; block/chiseled_quartz_block.png for carved relief read as one-step darker lines.
Scale: the Rainbow Fields scene places the prefab at 0.3703 (1 SR2 metre = 1 block): the dais is about 2.75 blocks
across, the cube centre sits at 1.5 blocks (eye height). Density: 16 texels a block on every face.
Geometry: octagons from four boxes (two along the axes, two turned 45 degrees: exact for a regular octagon).
"""
import json, math, os
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '../../../../src/main/resources/assets/mcslime'))
SR2 = 'C:/Users/hoeyl/Documents/Minecraft Modding/slime_rancher_in_minecraft/sr2_resource/Assets/Environment/Prefab/Labyrinth/Mesh/Materials/Textures/'
TW, TH = 128, 64          # texture size; the right half (u + 64) is the lit copy used by the 'on' model

def hx(s): s = s.lstrip('#'); return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)])
STONE = [hx(c) for c in ('#76748A', '#908EA2', '#AAA8BA', '#C3C1CF', '#D8D6E1', '#E8E6ED')]   # cool shadow -> warm light
BRONZE = [hx(c) for c in ('#5E3F3E', '#7E5A55', '#9E766A', '#BA9282', '#D2AE9A', '#E6CBB6')]
PLUM = [hx(c) for c in ('#35263F', '#433149', '#513C55')]
BUTTON = [hx(c) for c in ('#B9A2BC', '#CBB6CC', '#DCC9DB', '#EADBE8')]

# ---------------------------------------------------------------- texture regions (u, v, w, h) in texels
REG = {
    'dais_top': (0, 0, 44, 44), 'dais_side': (0, 44, 44, 3), 'step_side': (0, 47, 30, 2),
    'neck1': (0, 49, 12, 3), 'neck2': (12, 49, 10, 3), 'neck3': (22, 49, 8, 4), 'collar': (30, 49, 10, 3),
    'cube_side': (44, 0, 16, 16), 'cube_top': (44, 16, 16, 16),
    'frame': (44, 32, 12, 12), 'ring': (44, 44, 10, 10), 'button': (54, 44, 8, 8), 'lug': (56, 32, 4, 4), 'sq': (60, 32, 2, 2),
}

def paint():
    tex = np.zeros((TH, TW, 4), np.uint8)
    src = np.asarray(Image.open(SR2 + 'objLabyPortalSwitch.png').convert('L')).astype(float) / 255
    msk = np.asarray(Image.open(SR2 + 'objLabyPortalSwitch_msk.png').convert('RGB')).astype(float) / 255
    rng = np.random.default_rng(11)

    def ramp_fill(region, lum, ramp, lo=0.6):
        u, v, w, h = REG[region]
        L = (lum - lum.mean()) / (lum.std() + 1e-6)
        idx = np.clip(np.round(L * lo + (len(ramp) - 1) / 2 + 0.4), 0, len(ramp) - 1).astype(int)
        tex[v:v + h, u:u + w, :3] = np.array(ramp)[idx]; tex[v:v + h, u:u + w, 3] = 255
        return idx

    def sample(box, w, h):
        """SR2 texture luminance in a box (fractions), resized to w x h with 2 px clusters kept."""
        x0, y0, x1, y1 = [int(t * 1024) for t in box]
        im = Image.fromarray((src[y0:y1, x0:x1] * 255).astype(np.uint8))
        small = im.resize((max(1, (w + 1) // 2), max(1, (h + 1) // 2)), Image.BOX)
        return np.asarray(small.resize((w, h), Image.NEAREST)).astype(float)

    # the dais top: SR2's carved swirl relief (upper half of its texture), plus concentric octagon rings at the step edges
    lum = sample((0.0, 0.0, 1.0, 0.45), 44, 44)
    ramp_fill('dais_top', lum, STONE[1:], 0.7)
    u, v, w, h = REG['dais_top']
    for y in range(44):
        for x in range(44):
            px, pz = x - 22 + 0.5, y - 22 + 0.5
            d = max(abs(px), abs(pz), (abs(px) + abs(pz)) / math.sqrt(2))
            if 20.5 <= d < 21.5 or 14.0 <= d < 15.0: tex[v + y, u + x, :3] = STONE[1]     # carved rings
            elif 21.5 <= d: tex[v + y, u + x, :3] = STONE[4]                               # the worn bevel on the rim
    for name, box, ramp in (('dais_side', (0.0, 0.66, 0.72, 0.72), STONE[:5]), ('step_side', (0.0, 0.70, 0.5, 0.74), STONE[1:]),
                            ('neck1', (0.2, 0.8, 0.5, 0.9), STONE[1:]), ('neck2', (0.3, 0.8, 0.55, 0.9), STONE[2:]),
                            ('neck3', (0.4, 0.8, 0.6, 0.9), STONE[2:])):
        u, v, w, h = REG[name]
        ramp_fill(name, sample(box, w, h) + rng.normal(0, 6, (h, w)), ramp, 0.6)
        tex[v, u:u + w, :3] = ramp[-1]; tex[v + h - 1, u:u + w, :3] = ramp[0]        # lit top edge, shaded foot
    # the cube: white stone, SR2's ball swirl (mask's orange lines) carved one step darker
    u, v, w, h = REG['cube_side']
    lum = sample((0.05, 0.05, 0.45, 0.45), 16, 16) + rng.normal(0, 5, (16, 16))
    idx = ramp_fill('cube_side', lum, STONE[2:], 0.55)
    g = np.asarray(Image.fromarray((np.clip(msk[:, :, 0] - msk[:, :, 2] + 0.5, 0, 1)[0:480, 0:480] * 255).astype(np.uint8)).resize((16, 16), Image.BOX)) > 150
    groove = g.copy()
    tex[v:v + h, u:u + w, :3][groove] = STONE[1]
    u2, v2, _, _ = REG['cube_top']
    ramp_fill('cube_top', sample((0.5, 0.05, 0.9, 0.45), 16, 16) + rng.normal(0, 5, (16, 16)), STONE[2:], 0.55)
    tex[v2:v2 + 16, u2:u2 + 16, :3][np.rot90(groove)] = STONE[1]
    for k in range(16):                                                    # a 1 px worn edge round the cube's faces
        for (uu, vv) in ((u, v), (u2, v2)):
            tex[vv, uu + k, :3] = STONE[5]; tex[vv + k, uu, :3] = STONE[4]
            tex[vv + 15, uu + k, :3] = STONE[2]; tex[vv + k, uu + 15, :3] = STONE[2]
    # bronze frame: polished band, sheen along the ring, dark inner lip
    u, v, w, h = REG['frame']
    for y in range(h):
        for x in range(w):
            ang = math.atan2(y - 5.5, x - 5.5); rr = math.hypot(x - 5.5, y - 5.5)
            k = 3 + (1 if -2.4 < ang < -0.8 else 0) - (1 if 0.8 < ang < 2.4 else 0) + (1 if rr > 5.2 else 0) - (2 if rr < 4.6 else 0)
            tex[v + y, u + x, :3] = BRONZE[int(np.clip(k, 0, 5))]; tex[v + y, u + x, 3] = 255
    u, v, w, h = REG['lug']; tex[v:v + h, u:u + w, :3] = BRONZE[2]; tex[v, u:u + w, :3] = BRONZE[4]; tex[v:v + h, u:u + w, 3] = 255
    u, v, w, h = REG['sq']; tex[v:v + h, u:u + w, :3] = BRONZE[3]; tex[v, u, :3] = BRONZE[5]; tex[v + 1, u + 1, :3] = BRONZE[1]; tex[v:v + h, u:u + w, 3] = 255
    u, v, w, h = REG['collar']; tex[v:v + h, u:u + w, :3] = BRONZE[1]; tex[v, u:u + w, :3] = BRONZE[3]; tex[v + h - 1, u:u + w, :3] = BRONZE[0]; tex[v:v + h, u:u + w, 3] = 255
    u, v, w, h = REG['ring']
    for y in range(h):
        for x in range(w):
            tex[v + y, u + x, :3] = PLUM[1 + (1 if (x + y) < 8 else 0) - (1 if (x + y) > 12 else 0)]; tex[v + y, u + x, 3] = 255
    u, v, w, h = REG['button']
    for y in range(h):
        for x in range(w):
            rr = math.hypot(x - 2.5, y - 2.5)
            tex[v + y, u + x, :3] = BUTTON[3 if rr < 1.3 else 2 if rr < 3.0 else 1 if rr < 4.4 else 0]; tex[v + y, u + x, 3] = 255

    # the lit copy (u + 64): ring as a rainbow by angle, button and grooves glowing, collar gold
    tex[:, 64:] = tex[:, :64]
    RAIN = [(255, 224, 122), (255, 176, 102), (255, 143, 153), (230, 143, 240), (168, 166, 255), (255, 224, 122)]
    u, v, w, h = REG['ring']
    for y in range(h):
        for x in range(w):
            t = (math.degrees(math.atan2(x - 4.5, -(y - 4.5))) + 360) % 360 / 360 * 5
            i = min(int(t), 4); f = t - i
            tex[v + y, 64 + u + x, :3] = [int(RAIN[i][c] * (1 - f) + RAIN[i + 1][c] * f) for c in range(3)]
    u, v, w, h = REG['button']
    tex[v:v + h, 64 + u:64 + u + w, :3] = (tex[v:v + h, u:u + w, :3] * 0.4 + np.array([255, 246, 252]) * 0.6).astype(np.uint8)
    u, v, w, h = REG['cube_side']; tex[v:v + h, 64 + u:64 + u + w, :3][groove] = (255, 196, 236)
    u, v, w, h = REG['cube_top']; tex[v:v + h, 64 + u:64 + u + w, :3][np.rot90(groove)] = (255, 196, 236)
    u, v, w, h = REG['sq']; tex[v:v + h, 64 + u:64 + u + w, :3] = (255, 214, 130); tex[v, 64 + u, :3] = (255, 238, 186)
    u, v, w, h = REG['collar']; tex[v:v + h, 64 + u:64 + u + w, :3] = (255, 214, 130); tex[v, 64 + u:64 + u + w, :3] = (255, 238, 186)
    return tex

# ---------------------------------------------------------------- geometry
FACES = ('north', 'south', 'west', 'east', 'up', 'down')

def uv(region, a, b, lit):
    """UV for a face whose texture spans texels a..b (local, (u0, v0, u1, v1)) inside the region; in 0..16 units."""
    u, v, w, h = REG[region]
    o = 64 if lit else 0
    u0, v0, u1, v1 = u + a[0] + o, v + a[1], u + b[0] + o, v + b[1]
    return [round(u0 * 16 / TW, 4), round(v0 * 16 / TH, 4), round(u1 * 16 / TW, 4), round(v1 * 16 / TH, 4)]

def box(frm, to, faces, rot=None, name=None):
    e = {'from': [round(x, 3) for x in frm], 'to': [round(x, 3) for x in to], 'faces': faces}
    if rot: e['rotation'] = rot
    if name: e['name'] = name
    return e

def octagon_y(r, y0, y1, top, side, lit, name, cx=8, cz=8):
    """A horizontal octagon (inradius r) as four boxes; tops step down 0.02 px each so they never z-fight."""
    a = round(r * math.tan(math.radians(22.5)))
    out = []
    for k, (hw, hd, rot) in enumerate(((r, a, 0), (a, r, 0), (r, a, 45), (a, r, 45))):
        dy = 0.02 * k
        x0, x1, z0, z1 = cx - hw, cx + hw, cz - hd, cz + hd
        f = {'up': {'uv': uv(top, (22 - hw, 22 - hd), (22 + hw, 22 + hd), lit) if top == 'dais_top' else uv(top, (0, 0), (2 * hw, 2 * hd), lit), 'texture': '#0'}}
        sw, sh = REG[side][2], REG[side][3]
        for fn, wdt in (('north', 2 * hw), ('south', 2 * hw), ('west', 2 * hd), ('east', 2 * hd)):
            s0 = (sw - wdt) / 2
            f[fn] = {'uv': uv(side, (s0, 0), (s0 + wdt, min(sh, y1 - y0)), lit), 'texture': '#0'}
        out.append(box((x0, y0, z0), (x1, y1 - dy, z1), f, {'origin': [cx, y0, cz], 'axis': 'y', 'angle': 45} if rot else None, f'{name}_{k}'))
    return out

def octagon_z(r, cy, z0, z1, region, lit, name, front):
    """A vertical octagon on the cube's front (+z, front=True) or back face, as four boxes; faces step back 0.02 px."""
    a = round(r * math.tan(math.radians(22.5)))
    out = []
    w = REG[region][2]
    for k, (hw, hh, rot) in enumerate(((r, a, 0), (a, r, 0), (r, a, 45), (a, r, 45))):
        d = 0.02 * k
        za, zb = (z0, z1 - d) if front else (z0 + d, z1)
        c = (w - 1) / 2
        t0, t1 = (c - hw + 0.5, c - hh + 0.5), (c + hw + 0.5, c + hh + 0.5)
        face = {'uv': uv(region, t0, t1, lit), 'texture': '#0'}
        thin = {'uv': uv(region, (c, c), (c + 1, c + 1), lit), 'texture': '#0'}
        f = {('south' if front else 'north'): face, 'west': thin, 'east': thin, 'up': thin, 'down': thin}
        out.append(box((8 - hw, cy - hh, za), (8 + hw, cy + hh, zb), f,
                       {'origin': [8, cy, (za + zb) / 2], 'axis': 'z', 'angle': 45} if rot else None, f'{name}_{k}'))
    return out

def model(lit):
    E = []
    E += octagon_y(22, -2, 1, 'dais_top', 'dais_side', lit, 'dais')        # SR2 base02: 2.75 blocks across, sunk 2 px
    E += octagon_y(15, 1, 3, 'dais_top', 'step_side', lit, 'step')         # SR2 base01
    E += octagon_y(6, 3, 6, 'cube_top', 'neck1', lit, 'neck_a')            # the flared neck, three tiers
    E += octagon_y(5, 6, 9, 'cube_top', 'neck2', lit, 'neck_b')
    E += octagon_y(4, 9, 13, 'cube_top', 'neck3', lit, 'neck_c')
    E += octagon_y(5, 13, 16, 'cube_top', 'collar', lit, 'collar')         # the collar that glows gold when on
    cs = {fn: {'uv': uv('cube_side', (0, 0), (16, 16), lit), 'texture': '#0'} for fn in ('north', 'south', 'west', 'east', 'down')}
    cs['up'] = {'uv': uv('cube_top', (0, 0), (16, 16), lit), 'texture': '#0'}
    E.append(box((0, 16, 0), (16, 32, 16), cs, name='cube'))              # the centre cube, in place of SR2's ball
    for front in (True, False):
        z = 16 if front else 0
        sgn = 1 if front else -1
        E += octagon_z(6, 24, *(sorted((z, z + 0.5 * sgn))), 'frame', lit, 'frame_' + ('f' if front else 'b'), front)
        E += octagon_z(5, 24, *(sorted((z, z + 1.0 * sgn))), 'ring', lit, 'ring_' + ('f' if front else 'b'), front)
        E += octagon_z(4, 24, *(sorted((z, z + 1.5 * sgn))), 'button', lit, 'button_' + ('f' if front else 'b'), front)
    # user: one square each above, below, left and right of the button (front and back), 2 x 2 px, 1 px proud
    sq = {fn: {'uv': uv('sq', (0, 0), (2, 2) if fn in ('north', 'south') else (2, 1) if fn in ('up', 'down') else (1, 2), lit), 'texture': '#0'} for fn in FACES}
    for front in (True, False):
        z0, z1 = (16, 17) if front else (-1, 0)
        for k, (x, y) in enumerate(((7, 30), (7, 16), (0, 23), (14, 23))):
            E.append(box((x, y, z0), (x + 2, y + 2, z1), sq, name=f'square_{"f" if front else "b"}{k}'))
    lug = {fn: {'uv': uv('lug', (0, 0), (4, 4) if fn in ('west', 'east') else (1, 4), lit), 'texture': '#0'} for fn in FACES}
    E.append(box((-1, 22, 6), (0, 26, 10), lug, name='lug_w'))             # the bronze trim's side lugs
    E.append(box((16, 22, 6), (17, 26, 10), lug, name='lug_e'))
    return {
        'textures': {'0': 'mcslime:block/portal_switch', 'particle': 'mcslime:block/portal_switch'},
        'elements': E,
        'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, -3, 0], 'scale': [0.3, 0.3, 0.3]},
                    'ground': {'translation': [0, 2, 0], 'scale': [0.15, 0.15, 0.15]},
                    'fixed': {'translation': [0, -3, 0], 'scale': [0.3, 0.3, 0.3]},
                    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.15, 0.15, 0.15]},
                    'firstperson_righthand': {'rotation': [0, 45, 0], 'scale': [0.2, 0.2, 0.2]}},
    }

if __name__ == '__main__':
    Image.fromarray(paint(), 'RGBA').save(ROOT + '/textures/block/portal_switch.png')
    for st, lit in (('off', False), ('on', True)):
        json.dump(model(lit), open(ROOT + f'/models/block/portal_switch_{st}.json', 'w'), indent=1)
    json.dump({'model': {'type': 'minecraft:model', 'model': 'mcslime:block/portal_switch_off'}}, open(ROOT + '/items/portal_switch.json', 'w'), indent=2)
    print('elements', len(model(False)['elements']))
