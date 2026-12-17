"""迷宮 2x2 水管的三種銅配件模型（SR2 sr2_resource 實測，場景檔 zoneLab* 統計）：
  labyrinth_pipe_cap     管口銅蓋 labyPipeDecoCap_01（324 處）：寬邊、階梯圓頂、頂上小方凸
  labyrinth_pipe_grate   管口圓格柵 labyPipeGrate_01/02（138 處）：圓框＋直柵＋一道橫檔
  labyrinth_pipe_flange  牆面管座圓盤 labyPipeConnectorWall_01（143 處）：貼牆的大圓盤、外圈凸緣、六顆螺栓、包住管子的套環
每個配件是管子中心線周圍 4x4 格（part = a + 4b，a、b 是從管子低角外一格起算的橫向格）、一層厚的多方塊，
方塊屬性 axis（管子方向）、positive（配件從分界面往 + 還是 - 長）、part。幾何寫在以管子中心為原點的像素座標（pa, pb, d），
切到每一格後輸出整數座標的模型，UV 用原版自動 UV（16 texel/格，工法 G）。"""
import json, math, os

ROOT = 'src/main/resources/assets/mcslime'
TEX = 'mcslime:block/labyrinth_pipe_fitting'
TEXS = {'t': TEX, 'l': TEX + '_light', 'd': TEX + '_dark'}   # 本體、亮帶（外緣、凸緣、螺栓、套環）、暗面


def rows(r_out, r_in=None):
    """以 2 px 一列把圓（或圓環）切成長方形 [(pa0, pa1, pb0, pb1)]。"""
    out = []
    R = int(math.ceil(r_out))
    for v in range(-R - (R % 2), R + 1, 2):
        vc = v + 1
        if abs(vc) >= r_out: continue
        wo = int(math.sqrt(r_out * r_out - vc * vc) + 0.5)
        if r_in is not None and abs(vc) < r_in:
            wi = int(math.sqrt(r_in * r_in - vc * vc) + 0.5)
            if wo > wi:
                out += [(-wo, -wi, v, v + 2), (wi, wo, v, v + 2)]
        elif wo > 0:
            out.append((-wo, wo, v, v + 2))
    return out


def cap():
    L = []
    # 寬邊亮帶、本體、階梯的亮緣、頂面，各一圈；圓周上一圈一種亮度
    for r, d0, d1, t in [(15, 0, 3, 'l'), (14, 3, 6, 't'), (11, 6, 8, 'l'), (8, 8, 10, 't')]:
        L += [(b, d0, d1, t) for b in rows(r)]
    L.append(((-3, 3, -3, 3), 10, 13, 'l'))   # 頂上的小方凸（SR2 蓋頂的方塊）
    return L


def grate(bars_along_a):
    L = [(b, 0, 3, 'l') for b in rows(16, 12.5)]
    for x in (-10, -6, -2, 2, 6, 10):           # 直柵：寬 2，長到圓框內
        h = int(math.sqrt(13 * 13 - (x + 1) ** 2))
        r = (-h, h, x - 1, x + 1)
        L.append((r if bars_along_a else (r[2], r[3], r[0], r[1]), 1, 3, 't'))
    r = (-1, 1, -13, 13)                         # 橫檔
    L.append((r if bars_along_a else (r[2], r[3], r[0], r[1]), 0, 2, 'd'))
    return L


def flange():
    L = [(b, 0, 15, 'l') for b in rows(16, 13)]      # 包住管子的套環（這一格 15 深）
    L += [(b, 0, 2, 't') for b in rows(26, 16)]      # 貼牆的大圓盤
    L += [(b, 2, 4, 'l') for b in rows(26, 22.5)]    # 外圈凸緣（亮帶）
    for k in range(6):                               # 六顆螺栓
        t = math.radians(30 + 60 * k)
        cx, cy = round(19 * math.cos(t)), round(19 * math.sin(t))
        L.append(((cx - 2, cx + 2, cy - 2, cy + 2), 2, 5, 'l'))
    return L


CROSS = {'x': ('y', 'z'), 'y': ('x', 'z'), 'z': ('x', 'y')}


def cell_model(boxes, axis, positive, a, b):
    lo_a, lo_b = (a - 2) * 16, (b - 2) * 16
    els = []
    for (pa0, pa1, pb0, pb1), d0, d1, tex in boxes:
        x0, x1 = max(pa0 - lo_a, 0), min(pa1 - lo_a, 16)
        y0, y1 = max(pb0 - lo_b, 0), min(pb1 - lo_b, 16)
        if x0 >= x1 or y0 >= y1 or d0 >= d1: continue
        lo, hi = {}, {}
        c0, c1 = CROSS[axis]
        lo[c0], hi[c0] = x0, x1
        lo[c1], hi[c1] = y0, y1
        lo[axis], hi[axis] = (d0, d1) if positive else (16 - d1, 16 - d0)
        f = [lo['x'], lo['y'], lo['z']]
        t = [hi['x'], hi['y'], hi['z']]
        els.append({'from': f, 'to': t, 'faces': {s: {'texture': '#' + tex} for s in ('north', 'south', 'east', 'west', 'up', 'down')}})
    return els


def main():
    os.makedirs(f'{ROOT}/models/block/pipe_fitting', exist_ok=True)
    empty = 'mcslime:block/pipe_fitting/empty'
    json.dump({'textures': {'particle': TEX}}, open(f'{ROOT}/models/block/pipe_fitting/empty.json', 'w'), indent=1)
    for kind in ('cap', 'grate', 'flange'):
        variants = {}
        for axis in 'xyz':
            for positive in (False, True):
                if kind == 'cap': boxes = cap()
                elif kind == 'grate': boxes = grate(bars_along_a=(axis == 'x' or axis == 'y'))
                else: boxes = flange()
                for part in range(16):
                    a, b = part % 4, part // 4
                    key = f'axis={axis},part={part},positive={str(positive).lower()}'
                    els = cell_model(boxes, axis, positive, a, b)
                    if not els:
                        variants[key] = {'model': empty}
                        continue
                    name = f'{kind}_{axis}{"p" if positive else "n"}_{part}'
                    json.dump({'parent': 'minecraft:block/block', 'textures': dict(TEXS, particle=TEX), 'elements': els},
                              open(f'{ROOT}/models/block/pipe_fitting/{name}.json', 'w'), indent=1)
                    variants[key] = {'model': f'mcslime:block/pipe_fitting/{name}'}
        json.dump({'variants': variants}, open(f'{ROOT}/blockstates/labyrinth_pipe_{kind}.json', 'w'), indent=1)
    print('ok')


if __name__ == '__main__':
    main()
