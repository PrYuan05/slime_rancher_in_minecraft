"""paint_radiant_slimes.py [--write] [name ...] : the textures of radiant slimes, from the normal ones by the colour table in
RadiantColors.java (measured on SR2's icons, a normal and a radiant one of each species in the same pose).
Texels keep their place and their alpha; only colours change. Without --write it only says which files are not up to date."""
import re, sys
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
TEX = ROOT / 'src/main/resources/assets/mcslime/textures/entity/slime'
JAVA = (ROOT / 'src/main/java/com/pryuan/mcslime/client/render/RadiantColors.java').read_text(encoding='utf-8')
TABLE = {}
for name, body, parts in re.findall(r'put\(SlimeSpecies\.(\w+), new int\[\]\{(.*?)\}, new int\[\]\{(.*?)\}\)', JAVA, re.S):
    n = [int(x, 0) for x in re.findall(r'0x[0-9A-F]+|\b\d+\b', body + ',' + parts)]
    TABLE[name] = [n[i:i + 3] for i in range(0, len(n), 3)]
# texture: the species whose colours it has. One more slime: one more line, and its name in RadiantColors.DONE
JOBS = {'cotton_slime': 'COTTON', 'tabby_slime': 'TABBY', 'tabby_parts': 'TABBY'}

M1 = np.array([[.4122214708, .5363325363, .0514459929], [.2119034982, .6806995451, .1073969566], [.0883024619, .2817188376, .6299787005]])
M2 = np.array([[.2104542553, .7936177850, -.0040720468], [1.9779984951, -2.4285922050, .4505937099], [.0259040371, .7827717662, -.8086757660]])


def lab(c):
    c = np.asarray(c, float) / 255
    c = np.where(c <= .04045, c / 12.92, ((c + .055) / 1.055) ** 2.4)
    return np.cbrt(c @ M1.T) @ M2.T


def back(l):
    c = np.clip((l @ np.linalg.inv(M2).T) ** 3 @ np.linalg.inv(M1).T, 0, 1)
    return np.clip(np.where(c <= .0031308, c * 12.92, 1.055 * c ** (1 / 2.4) - .055) * 255, 0, 255)


def turn(c, pairs, hue=.33, cap=1.6):
    """RadiantColors.work, for many colours at once"""
    rgb = lambda h: [h >> 16 & 255, h >> 8 & 255, h & 255]
    a, b = (lab([rgb(p[i]) for p in pairs]) for i in (0, 1))
    w, stays = np.array([p[2] / 10 for p in pairs]) ** .25, np.array([p[0] == p[1] for p in pairs])[None, :, None]
    x = lab(np.asarray(c, float).reshape(-1, 3))
    q = w / (np.linalg.norm((x[:, None] - a[None]) * [.6, 1, 1], axis=-1) ** 6 + 1e-9)
    q /= q.sum(1, keepdims=True)
    add = b[None, :, 1:] + (x[:, None, 1:] - a[None, :, 1:]) * hue
    z = lambda v: v[..., 1] + 1j * v[..., 2]
    r = z(x)[:, None] / (z(a)[None] + 1e-12)
    m = z(b)[None] * np.minimum(np.abs(r), cap) * np.exp(1j * hue * np.clip(np.angle(r), -.9, .9))
    k = np.clip((np.abs(z(a)) - .025) / .035, 0, 1)[None, :, None]
    new = np.concatenate([(b[None, :, 0] + x[:, None, 0] - a[None, :, 0])[..., None], add * (1 - k) + np.stack([m.real, m.imag], -1) * k], -1)
    return back((q[..., None] * np.where(stays, x[:, None], new)).sum(1)).reshape(np.shape(c))


def paint(name):
    a = np.asarray(Image.open(TEX / f'{name}.png').convert('RGBA')).copy()
    on = a[..., 3] > 0
    u, k = np.unique(a[on][:, :3], axis=0, return_inverse=True)
    a[..., :3][on] = np.rint(turn(u, TABLE[JOBS[name]])).astype(np.uint8)[k.ravel()]
    return a


if __name__ == '__main__':
    names, stale = [n for n in sys.argv[1:] if not n.startswith('-')] or list(JOBS), 0
    for name in names:
        new, f = paint(name), TEX / f'{name}_radiant.png'
        if f.exists() and np.array_equal(np.asarray(Image.open(f).convert('RGBA')), new):
            continue
        stale += 1
        if '--write' in sys.argv:       # back an existing one up to .texture_backups first
            Image.fromarray(new).save(f)
        print(('wrote ' if '--write' in sys.argv else 'not up to date: ') + f.name)
    print(f'{len(names)} textures, {stale} not up to date' + (' before' if '--write' in sys.argv else ''))
