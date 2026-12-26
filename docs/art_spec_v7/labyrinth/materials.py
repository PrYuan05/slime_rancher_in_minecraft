"""迷宮的金屬色票：每種材質的色階、每張貼圖是哪一種材質，都在旁邊的 materials.json。

繪圖腳本這樣拿顏色（不要在腳本裡另外寫一份色碼）：
    from materials import ramp, tones
    ramp('bronze_kit')      由暗到亮，每個顏色是 0..1 的 (r, g, b)，和 sky_kit.hexes() 給的一樣
    tones('bronze')         由暗到亮的 '#rrggbb'

檢查貼圖（LabyrinthMaterialsTest 做同樣的檢查，跑測試時會自動抓）：
    python -X utf8 docs/art_spec_v7/labyrinth/materials.py [--check] [貼圖名字的一段…]
    python -X utf8 docs/art_spec_v7/labyrinth/materials.py --what <一張 png>      這張圖的顏色落在哪些色階上，各佔多少
    python -X utf8 docs/art_spec_v7/labyrinth/materials.py --table                 重寫 MATERIALS.md

新做一種金屬的東西：在 materials.json 的 textures 加一列。檢查報錯時先看是不是拿錯色階；真的是新材質，先問協調 session 再加新的色階。
一列的欄位：what 名字；textures 貼圖（可以用 *，物品圖寫 item/…，先符合的那列算數）；ramps 用哪些色階（空白＝不檢查顏色）；sr2 依據；state 狀態；say 說明。
有需要才寫：with 圖裡其他的顏色，每條色階用 | 隔開；thin 蓋在上面的薄鏽是哪條色階；lamp 自己的燈照在金屬上；whole 不像銅的顏色也檢查（鋼、綠鏽）；
few 容許百分之幾不在色階上（平常 0.5）；later 這張圖在還沒合併的哪個 PR。
"""
import json
import re
import sys
from fnmatch import fnmatchcase
from pathlib import Path

HERE = Path(__file__).resolve().parent
DATA = json.loads((HERE / 'materials.json').read_text('utf-8'))
TEXTURES = HERE.parents[2] / 'src' / 'main' / 'resources' / 'assets' / 'mcslime' / 'textures'
STATES = {'ok': '一致', 'keep': '維持', 'exception': '例外', 'ask': '等使用者', 'old': '舊圖', 'other': '不是金屬'}


def tones(name):
    return DATA['ramps'][name]['tones'].split()


def ints(hexes):
    return [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in hexes]


def ramp(name):
    """Dark to light, 0..1. A ramp made from others (darkened: "from", "times"; mixed: "mix") is computed, not read, so that nothing is rounded twice."""
    r = DATA['ramps'][name]
    out = [tuple(v / 255 for v in c) for c in ints(tones(name))]
    made = []
    if 'from' in r:
        made = [tuple(c * k for c in rgb) for rgb, k in zip(ramp(r['from']), r['times'])]
    if 'mix' in r:
        a, b, k = r['mix']
        made = [tuple(u + (v - u) * k for u, v in zip(p, q)) for p, q in zip(ramp(a), ramp(b))]
    assert all(abs(u - v) < 0.6 / 255 for p, q in zip(made, out) for u, v in zip(p, q)), name
    return made + out[len(made):]


# ------------------------------------------------------------------------------------------------ the check
NEAR, FEW, MANY = 4.0, 0.5, 5.0         # how far from a ramp a colour may lie (Lab); how many % of a picture may be off (a row's own "few" goes first); how much metal makes a picture need a row
LAMP = (0.05, -0.03, -0.15)             # what sky_kit's lamps do to the metal round them, at their brightest


def lab(rgb):
    import numpy as np
    a = np.asarray(rgb, float) / 255
    a = np.where(a > 0.04045, ((a + 0.055) / 1.055) ** 2.4, a / 12.92)
    x = a @ np.array([[0.4124, 0.2126, 0.0193], [0.3576, 0.7152, 0.1192], [0.1805, 0.0722, 0.9505]]) / np.array([0.9505, 1.0, 1.089])
    f = np.where(x > 0.008856, np.cbrt(x), 7.787 * x + 16 / 116)
    return np.stack([116 * f[..., 1] - 16, 500 * (f[..., 0] - f[..., 1]), 200 * (f[..., 1] - f[..., 2])], -1)


def away(p, colours):
    """Lab distance of every colour to the line through a ramp's tones."""
    import numpy as np
    r = lab(colours)
    best = np.linalg.norm(p - r[0], axis=1)
    for a, b in zip(r, r[1:]):
        t = np.clip((p - a) @ (b - a) / max((b - a) @ (b - a), 1e-9), 0, 1)
        best = np.minimum(best, np.linalg.norm(p - a - t[:, None] * (b - a), axis=1))
    return best


def metal(p):
    """Which colours look like bronze, brass or copper: warm, neither grey nor nearly black nor white."""
    import numpy as np
    c, h = np.hypot(p[:, 1], p[:, 2]), np.degrees(np.arctan2(p[:, 2], p[:, 1])) % 360
    return (h >= 28) & (h <= 88) & (c >= 14) & (p[:, 0] >= 18) & (p[:, 0] <= 92)


def colours(path):
    """The picture's own colours and how many texels have each; a _shadeNN picture is taken back to full light first."""
    import numpy as np
    from PIL import Image
    a = np.asarray(Image.open(path).convert('RGBA')).reshape(-1, 4)
    u, n = np.unique(a[a[:, 3] > 40][:, :3], axis=0, return_counts=True)
    k = re.search(r'_shade(\d\d)$', path.stem)
    return (np.minimum(255, np.round(u.astype(float) * 100 / int(k[1]))) if k else u), n


def name_of(path):
    n = path.relative_to(TEXTURES).with_suffix('').as_posix()
    return n[6:] if n.startswith('block/') else n


def row_of(name):
    return next((r for r in DATA['textures'] if any(fnmatchcase(name, p) for p in r['textures'].split())), None)


def nearest(p):
    every = {**{k: v['tones'] for k, v in DATA['ramps'].items()}, **DATA['retired']}
    d = {k: float(away(p[None], ints(t.split()))[0]) for k, t in every.items()}
    k = min(d, key=d.get)
    return f'{k}（差 {d[k]:.0f}）'


def look(path):
    """What is wrong with a picture, or None."""
    name, row = name_of(path), row_of(name_of(path))
    rgb, n = colours(path)
    if not len(n):
        return None
    p = lab(rgb)
    warm = metal(p)
    if row is None:
        share = 100 * n[warm].sum() / n.sum()
        return f'{name}：{share:.0f}% 是金屬的顏色，但是 materials.json 沒有這張圖。加一列，寫是哪種材質和 SR2 的依據' if share > MANY else None
    if not row.get('ramps'):
        return None
    off = far(p, row) if row.get('whole') else warm & far(p, row)
    if 100 * n[off].sum() / n.sum() <= row.get('few', FEW):
        return None
    worst = sorted(((int(n[i]), i) for i in off.nonzero()[0]), reverse=True)[:4]
    return (f'{name}（{row["what"]}）：{n[off].sum() / n.sum():.0%} 的顏色不在 {row["ramps"]} 裡：'
            + '、'.join('#%02x%02x%02x' % tuple(int(v) for v in rgb[i]) + f' ×{k}，最像 {nearest(p[i])}' for k, i in worst))


def allowed(row):
    """Every line of colours a picture may use: its ramps, those ramps in its own lamp's light or under a thin skin of verdigris, and what else is in the picture."""
    import numpy as np
    out = [ints(tones(n)) for n in row['ramps'].split()]
    out += [np.minimum(255, np.array(r) * (1 + np.array(LAMP) * k / 3)) for r in list(out) if row.get('lamp') for k in (1, 2, 3)]
    skin = row.get('thin') and np.array(ints(tones(row['thin'])), float)
    for r in list(out) if row.get('thin') else []:
        at = np.linspace(0, len(skin) - 1, len(r))
        green = np.stack([np.interp(at, range(len(skin)), skin[:, k]) for k in range(3)], 1)
        out += [np.array(r) + (green - r) * k for k in (0.25, 0.5, 0.75)]
    return out + ([ints(tones(row['thin']))] if row.get('thin') else []) + [ints(w.split()) for w in row.get('with', '').split('|') if w.strip()]


def far(p, row):
    import numpy as np
    return np.min([away(p, a) for a in allowed(row)], axis=0) > NEAR


def watched():
    for kind in ('block', 'item'):
        for path in sorted((TEXTURES / kind).glob('*.png')):
            if path.stem.startswith(tuple(DATA['watch'].split())):
                yield path


def check(parts=()):
    paths = [p for p in watched() if not parts or any(a in name_of(p) for a in parts)]
    wrong = [w for w in map(look, paths) if w]
    names = {name_of(p) for p in watched()}
    if not parts:
        wrong += [f'{r["what"]}：沒有叫 {p} 的貼圖' for r in DATA['textures'] for p in r['textures'].split() if not any(fnmatchcase(n, p) for n in names) and 'later' not in r]
    return paths, wrong


def table():
    """MATERIALS.md: what each material looks like and which picture is which."""
    out = ['# 迷宮的金屬：色票和對照表', '', '這一頁由 `python -X utf8 docs/art_spec_v7/labyrinth/materials.py --table` 產生，不要直接改；要改的是旁邊的 `materials.json`。', '',
           '每種金屬只有這一份色階。繪圖腳本用 `materials.ramp(名字)` 拿顏色，`LabyrinthMaterialsTest` 會檢查貼圖：用了別的金屬色、或新貼圖沒有寫進表裡，測試就會失敗。', '', '## 材質', '',
           '| 材質 | SR2 | 說明 |', '| --- | --- | --- |']
    for text in DATA['materials'].values():
        out.append('| ' + ' | '.join(text.split('｜')) + ' |')
    out += ['', '## 色階（由暗到亮）', '', '| 名字 | 材質 | 用在哪 | 色碼 |', '| --- | --- | --- | --- |']
    for k, r in DATA['ramps'].items():
        out.append(f'| `{k}` | {DATA["materials"][r["of"]].split("｜")[0]} | {r["for"]} | {" ".join(h[1:] for h in r["tones"].split())} |')
    out += ['', '停用的色階（檢查時會認出來）：' + '；'.join(f'`{k}` {" ".join(h[1:] for h in t.split())}' for k, t in DATA['retired'].items())]
    out += ['', '## 貼圖', '', '| 東西 | 貼圖 | 狀態 | 色階 | SR2 的依據 | 說明 |', '| --- | --- | --- | --- | --- | --- |']
    for r in DATA['textures']:
        out.append(f'| {r["what"]} | {"、".join(f"`{t}`" for t in r["textures"].split())} | {STATES[r["state"]]} | {" ".join(f"`{t}`" for t in r.get("ramps", "").split())} | {r.get("sr2", "")} | {r.get("say", "")} |')
    return '\n'.join(out) + '\n'


def main(args):
    if '--what' in args:
        path = Path(args[args.index('--what') + 1]).resolve()
        rgb, n = colours(path)
        p = lab(rgb)
        every = list(DATA['ramps'])
        import numpy as np
        d = np.stack([away(p, ints(tones(k))) for k in every])
        for k in sorted(range(len(every)), key=lambda k: -n[d[k] <= NEAR].sum()):
            if n[d[k] <= NEAR].sum() / n.sum() > 0.02:
                print(f'{every[k]:22s}{n[d[k] <= NEAR].sum() / n.sum():6.0%}')
        return 0
    page = HERE / 'MATERIALS.md'
    if '--table' in args:
        page.write_text(table(), 'utf-8', newline='\n')
        print('wrote', page.name)
        return 0
    paths, wrong = check([a for a in args if not a.startswith('--')])
    if not page.exists() or page.read_text('utf-8') != table():
        wrong.append('MATERIALS.md 和 materials.json 不一致：跑一次 --table')
    print('\n'.join(wrong))
    print(len(paths), '張貼圖，', len(wrong), '個問題')
    return 1 if wrong else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
