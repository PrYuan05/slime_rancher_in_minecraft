"""資源節點（resource_node_mineral／geyser／hive）兩格高模型：工法 G，16 texel／格、整數格線。

第三批（2026-12-08）照 SR2 遊戲模型重做（參考圖 docs/collab/models_review/sr2_nodes_reference.png）：
- 礦物：圓石（約 14 px 高）＋長到 y≈30 的晶叢；依資源分 5 種造型（晶體、花瓣、化石、粉堆、雪花）。
- 間歇泉：帶口緣的岩盆＋水灘（烘焙模型）；液柱與傘狀水花由 ResourceNodeRenderer 畫（會起伏）。
- 蜂巢：彎鉤木架（烘焙模型）；吊著的條紋蜂巢與蜜由 ResourceNodeRenderer 畫（會擺動、滴蜜）。
  物品欄用的完整模型（resource_node_<kind>.json）把這些會動的部分以靜態方塊一起放進去。

方塊本身是上下兩格（HALF=lower/upper），模型都掛在下格、畫到 y=32；上格只有碰撞與外框。

2026-12-09（使用者：「礦物節點、間歇泉…的外觀可以凸出到旁邊的格子」「你的材質請用新工具 tools/ssbrush_baker.py」）：
- 礦物的圓石、間歇泉的石盆加寬到 24 px（往四周各凸 4 px，只有外觀；碰撞仍是 1×2 格）。
- 外殼（_shell）、物品用的完整模型（_full）、蜂巢本體（renderer 畫的零件 models/part/resource_node_hive_body）
  都用工法 H：零重疊 UV＋世界座標著色。內容物仍用動畫貼圖 node_res_*（不打包）。
- 外殼與完整模型是手寫資源（src/main/resources），datagen 的 _base 與物品模型只寫 {"parent": ...} 指過去。

內容物幾何的唯一來源是本檔；`McSlimeM3Data.java` 的對應方法要和這裡一致（`--java` 印出可貼上的 Java）。
本機不跑 runData（會重產整個 src/generated，可能蓋到其他 session 的產出），所以直接寫
src/generated 底下的 resource_node_* 模型與 blockstate。

2026-12-10（使用者：「間歇泉資源點要再大一點 看一下遊戲內的資源點大小與參考」「資源點也是要注意不同面的斷面問題
並且礦脈底座 或是間歇泉本人可以根據礦種與連接地面方塊顏色去改顏色」）：尺寸照 SR2 原始模型量測
（docs/art_spec_v7/terrain/island_block_references.md 第四節，1 m ≈ 0.88 格）：
- 礦脈底座 28 × 12 × 36 px（1.75 × 0.75 × 2.25 格），每種礦各自的大小（光輝礦寬 26、果凍石寬 13…），整體約 1.65 格高。
- 間歇泉外殼 32 px 寬（2 格），液柱與傘狀水花由 renderer 畫到約 2.2 格高；蜂巢 20 px 寬、吊掛的結 9 px 寬。
- 斷面：內容物在每個 16 px 格線切開，每一段的 UV 用「世界座標 mod 16」，所以跨格、跨元素的紋理是接續的，
  也不會再有超出 0..16 的 UV（以前取到圖集旁邊的貼圖）或被壓扁的面。
- 礦脈底座與間歇泉外殼的面帶 tintindex 0：顏色由 NodeGroundTint 依「腳下方塊頂面的平均色＋礦種顏色」決定，
  所以外殼貼圖存成偏中性的明暗（平均亮度 SHELL_LUM）。

2026-12-10 晚（使用者定案：比例「1 m ≈ 0.88 格」、只算地面以上；礦脈底座「改成 SR2 圓石」）：
- SR2 模型的原點就是地面：礦脈 BaseMesh 約 1 m 埋在地下，地上 1.87 × 1.02 × 2.11 m → 25 × 14 × 27 px。
- 礦脈底座改成 SR2 BaseMesh 地上部分的低多邊形斜躺圓石（三圈 8 片斜板＋平蓋，BOULDER_RINGS），不再是三層台座；
  著色用整顆橢球的假法線（亮面上方偏西北、暗面下方偏東南）＋側面兩道繞圈的溝紋（STRATA），苔少一點。
- 內容物從 y=8 長出來（埋在石頭裡），頂端照 SR2 整個資源點地上高度（ORE_TOP，20~24 px）。
- 間歇泉外殼 28 px（SR2 spoutBase 2.3 m）；液柱、蜂巢原本就接近 SR2，不改。

用法：
  python -I docs/art_spec_v7/models/rebuild_resource_nodes.py [--dry-run] [--java]
"""
from __future__ import annotations

import json
import shutil
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, 'tools')
import ssbrush_baker as sb  # noqa: E402

GEN = Path('src/generated/resources/assets/mcslime')
RES = Path('src/main/resources/assets/mcslime')
BACKUP = Path('.texture_backups/2026-12-10_nodes_boulder')
BACKUP_H = Path('.texture_backups/2026-12-10_nodes_boulder/hand')
PREVIEW = Path('build/previews/nodes_ssbrush')

# (x1, y1, z1, x2, y2, z2, 貼圖鍵[, 軸, 角度, ox, oy, oz])
BASE = {
    # 圓石：寬 24 px（往四周凸 4 px）的八角大石，往上收，頂上一塊小蓋，兩側小石
    'resource_node_mineral': [
        (-6, 0, -6, 22, 4, 22, 'rock'),
        (-4, 0, -9, 20, 4, -6, 'rock'),
        (-4, 0, 22, 20, 4, 25, 'rock'),
        (-2, 0, -10, 18, 3, -9, 'rock'),
        (-2, 0, 25, 18, 3, 26, 'rock'),
        (-4, 4, -5, 20, 8, 21, 'rock'),
        (-2, 4, -8, 18, 8, -5, 'rock'),
        (-2, 4, 21, 18, 8, 24, 'rock'),
        (-2, 8, -3, 18, 11, 19, 'rock'),
        (0, 8, -6, 16, 11, -3, 'rock'),
        (0, 8, 19, 16, 11, 22, 'rock'),
        (2, 11, 0, 14, 12, 16, 'rock'),
        (22, 0, -4, 26, 3, 0, 'rock'),
        (-9, 0, 14, -6, 2, 18, 'rock'),
    ],
    # 十字土丘（24 px）＋四面口壁＋口緣小凸起，口底暗色
    'resource_node_geyser': [
        (-4, 0, 2, 20, 3, 14, 'rock'),
        (-2, 0, -2, 18, 3, 2, 'rock'),
        (-2, 0, 14, 18, 3, 18, 'rock'),
        (2, 0, -4, 14, 3, -2, 'rock'),
        (2, 0, 18, 14, 3, 20, 'rock'),
        (0, 3, 1, 4, 7, 15, 'rock'),
        (12, 3, 1, 16, 7, 15, 'rock'),
        (4, 3, 0, 12, 7, 4, 'rock'),
        (4, 3, 12, 12, 7, 16, 'rock'),
        (0, 7, 4, 2, 8, 8, 'rock'),
        (14, 7, 9, 16, 8, 12, 'rock'),
        (5, 7, 0, 9, 8, 2, 'rock'),
        (8, 7, 14, 12, 8, 16, 'rock'),
        (4, 3, 4, 12, 4, 12, 'dark'),
    ],
    # 彎鉤木架（立在東側，蜂巢在旁邊吊著）：根、立柱、往西伸的橫臂、吊柄。蜂巢 20 px 寬（-2..18），立柱移到 19..22
    'resource_node_hive': [          # 木架（吊點 y=HIVE_HANG_Y=30，蜂巢 25 px 寬，立柱在 x=21..24）
        (20, 0, 5, 25, 2, 12, 'wood'),
        (21, 0, 3, 23, 1, 5, 'wood'),
        (22, 0, 12, 24, 1, 14, 'wood'),
        (21, 0, 7, 24, 32, 10, 'wood'),
        (6, 30, 7, 21, 32, 10, 'wood'),
    ],
}

def scale_xz(specs, k):
    """x、z 以 8 為中心放大 k 倍（取整數、左右對稱）；旋轉元素的軸心一起放大。"""
    f = lambda c: 8 + int(np.sign(c - 8) * np.floor(abs(c - 8) * k + 0.5))
    out = []
    for sp in specs:
        x1, y1, z1, x2, y2, z2 = sp[:6]
        n = (f(x1), y1, f(z1), max(f(x2), f(x1) + 1), y2, max(f(z2), f(z1) + 1)) + tuple(sp[6:7])
        if len(sp) > 7:
            ax, ang, ox, oy, oz = sp[7:]
            n += (ax, ang, 8 + (ox - 8) * k, oy, 8 + (oz - 8) * k)
        out.append(n)
    return out


BASE['resource_node_geyser'] = scale_xz(BASE['resource_node_geyser'], 7 / 6)   # 24 -> 28 px（SR2 spoutBase 地上 2.3 m × 0.88）

# 2026-12-10（使用者：比例「1 m ≈ 0.88 格」、底座「改成 SR2 圓石」；看過 1 px 一層的版本後：「看起來分太多層了 你可以用斜地的方式去做」）：
# 礦脈底座是 SR2 BaseMesh 地上部分（斜躺的蛋，地上 1.87 × 1.02 × 2.11 m → 25 × 14 × 27 px）的低多邊形版：
# 三圈橢圓（地面、腰、肩）之間各 8 片斜板＋頂上一塊平蓋，斜板用 26.3 的三軸旋轉（rotation x／y），不開 rescale，
# 所以每一面都還是 16 texel／格。圈的中心往 +z 移（SR2 的蛋 +z 端翹起，最高點偏 +z）。裡面一個實心核把板縫補起來。
# 每圈：(y, x 半徑, z 半徑, 中心 x, 中心 z)
# 使用者看過 SR2 實機後：「感覺你礦物的形狀不夠像原版 去找一些圖 然後把它放大」。SR2 wiki 的 Jellystone／Radiant Ore 實機圖：
# 灰紫色的大殼狀石頭，3~4 層厚板像瓦片一樣疊起來、每層下緣有一圈唇邊壓在下一層上，往後方翹高，礦長在頂上。
# 所以：每一段（tier）的下圈比下面那段的上圈大 BOULDER_LIP 倍（露出一圈唇邊），整顆放大 BOULDER_SCALE 倍、往 +z 翹。
BOULDER_SCALE = 1.3
BOULDER_LIP = 1.14
_RINGS_1X = (                                 # 1 倍大小的圈：(y, x 半徑, z 半徑, 中心 x, 中心 z)
    (0.0, 12.5, 13.5, 7.0, 6.0),
    (7.0, 10.5, 11.5, 7.0, 7.0),
    (11.0, 7.5, 8.5, 7.5, 9.0),
    (14.5, 3.5, 4.5, 7.5, 11.0),
)


def _scaled(r):
    y, a, b, cx, cz = r
    k = BOULDER_SCALE
    return (float(round(y * k)), a * k, b * k, 8 + (cx - 8) * k, 8 + (cz - 8) * k)


BOULDER_RINGS = tuple(_scaled(r) for r in _RINGS_1X)
BOULDER_TOP = BOULDER_RINGS[-1][0]
BOULDER_SECTORS = 16                         # 使用者：「盡量不要有尖刺圖出來」→ 每圈 16 片，上下弦長差不到 1 px
SLAB = 3.0                                   # 斜板厚度（px）


def ring_pt(r, th):
    y, a, b, cx, cz = r
    return np.array([cx + a * np.cos(th), y, cz + b * np.sin(th)])


def slab(p_lo_a, p_lo_b, p_hi_a, p_hi_b, key='rock', widen=0.3):
    """一片斜板：外側面通過下緣弦（p_lo_a→p_lo_b）和上緣弦的中點，往內傾；寬取兩條弦的平均（上角不會凸出成尖刺），長、寬、厚取整數。"""
    lo = (p_lo_a + p_lo_b) / 2
    hi = (p_hi_a + p_hi_b) / 2
    chord = p_lo_b - p_lo_a
    out = np.array([chord[2], 0.0, -chord[0]])
    out /= np.linalg.norm(out)
    if np.dot(out, lo - (p_hi_a + p_hi_b) / 2 * np.array([1, 0, 1])) < 0 and np.dot(out, hi - lo) > 0:
        out = -out
    rise = hi[1] - lo[1]
    run = np.dot(lo - hi, out)                    # 往內收多少（水平）
    length = float(np.ceil(np.hypot(rise, run)))
    width = float(np.ceil((np.linalg.norm(chord) + np.linalg.norm(p_hi_b - p_hi_a)) / 2 + widen))
    lean = np.degrees(np.arctan2(run, rise))        # 從垂直往內倒幾度
    heading = np.degrees(np.arctan2(out[0], out[2]))
    ox, oy, oz = lo
    frm = (ox - width / 2, oy, oz - SLAB)
    to = (ox + width / 2, oy + length, oz)
    return (frm[0], frm[1], frm[2], to[0], to[1], to[2], key, 'euler', (-lean, heading, 0.0), (ox, oy, oz))


def boulder():
    out = []
    n = BOULDER_SECTORS
    for i, (lo_r, hi_r) in enumerate(zip(BOULDER_RINGS[:-1], BOULDER_RINGS[1:])):
        if i:                                       # 唇邊：這一段的下圈比下面那段的上圈大一圈
            y, a, bb, cx, cz = lo_r
            lo_r = (y, a * BOULDER_LIP, bb * BOULDER_LIP, cx, cz)
        for k in range(n):
            t0, t1 = 2 * np.pi * (k - .5) / n, 2 * np.pi * (k + .5) / n
            out.append(slab(ring_pt(lo_r, t0), ring_pt(lo_r, t1), ring_pt(hi_r, t0), ring_pt(hi_r, t1)))
    # 頂蓋：頂圈內接的八角（十字兩塊＋中間一塊），角落剛好落在頂圈上，不會凸出成尖角
    y, a, b, cx, cz = BOULDER_RINGS[-1]
    for ka, kb in ((.92, .42), (.42, .92), (.7, .7)):
        out.append((round(cx - a * ka), y - 1, round(cz - b * kb), round(cx + a * ka), y, round(cz + b * kb), 'rock'))
    # 實心核：每一段用「上圈」半徑的 0.68 倍（盒角 0.96 倍），整個盒子都在斜板裡面，只負責補板縫
    for (ry, _, _, _, _), (ty, ra, rb, rcx, rcz) in zip(BOULDER_RINGS[:-1], BOULDER_RINGS[1:]):
        k = .68
        out.append((round(rcx - ra * k), ry, round(rcz - rb * k), round(rcx + ra * k), ty, round(rcz + rb * k), 'rock'))
    return out


# ------------------------------------------------------------------ 斜躺的蛋（使用者看了 SR2 並排比對）
# SR2 BaseMesh 主軸分析（公尺，原點＝地面中心）：中心 (−0.07, 0.10, −0.14)；長軸 (0.116, −0.697, −0.707) 從 −1.14 到 +1.35
# （往 +z 翹 45°，下半截埋在地下）；寬軸 (−0.991, −0.03, −0.133) ±0.9；厚軸 (0.072, 0.716, −0.694) −0.8～+0.67。
# 沿長軸放幾圈（垂直於長軸），圈與圈之間各 16 片斜板；每片斜板用三軸旋轉（x、y、z）貼在那一段的表面上。
EGG_C = np.array([-0.07, 0.096, -0.142])
EGG_AX = np.array([0.116, -0.697, -0.707])
EGG_W = np.array([-0.991, -0.03, -0.133])
EGG_H = np.array([0.072, 0.716, -0.694])
# 每圈：(沿長軸 t, 寬向中心偏移, 厚向中心偏移, 寬半徑, 厚半徑)，全部公尺。由 SR2 BaseMesh 每 0.125 m 一段的頂點範圍量出來
# （sr2_ore_reference.py 的量法；厚向 +＝朝上）。t 小（負）＝往上翹的那一端。不做唇邊（會凸出尖角），層線改用貼圖畫在 EGG_GROOVES。
EGG_RINGS = (
    (-1.14, -0.08, -0.085, 0.19, 0.235),
    (-1.02, -0.065, -0.055, 0.475, 0.385),
    (-0.77, -0.07, -0.075, 0.69, 0.515),
    (-0.52, -0.04, -0.075, 0.80, 0.635),
    (-0.15, -0.015, 0.0, 0.885, 0.66),
    (0.35, -0.01, -0.07, 0.89, 0.73),
    (0.73, -0.025, -0.07, 0.865, 0.67),
    (1.10, -0.05, 0.0, 0.61, 0.40),
    (1.35, -0.12, -0.01, 0.15, 0.21),
)
EGG_GROOVES = (-0.86, -0.55, -0.18, 0.25)       # 沿長軸幾公尺處畫一圈 1 px 的暗溝（SR2 殼上斜斜的層線）


def euler_zyx(Rm):
    """26.3 的 {"x","y","z"} 旋轉＝Rz·Ry·Rx（先 X 再 Y 再 Z）。回傳 (x, y, z) 度。"""
    b = -np.arcsin(np.clip(Rm[2, 0], -1, 1))
    a = np.arctan2(Rm[2, 1], Rm[2, 2])
    g = np.arctan2(Rm[1, 0], Rm[0, 0])
    return tuple(float(np.degrees(v)) for v in (a, b, g))


def slab3(pa, pb, qa, qb, axis_pt, key='rock', thick=SLAB):
    """一般方向的斜板：外面通過下緣弦 pa→pb 與上緣弦中點；局部 x＝弦、y＝往上緣、z＝往外。長寬厚取整數 px。"""
    lo, hi = (pa + pb) / 2, (qa + qb) / 2
    ex = pb - pa; ex /= np.linalg.norm(ex)
    up = hi - lo
    ey = up - ex * (up @ ex); ey /= np.linalg.norm(ey)
    ez = np.cross(ex, ey)
    if ez @ (lo - axis_pt) < 0:                     # 法向量朝外；翻 x 保持右手系
        ex, ez = -ex, -ez
    Rm = np.stack([ex, ey, ez], 1)
    length = float(np.ceil(up @ ey))
    width = float(np.ceil((np.linalg.norm(pb - pa) + np.linalg.norm(qb - qa)) / 2 + 0.3))
    ox, oy, oz = lo
    return (ox - width / 2, oy, oz - thick, ox + width / 2, oy + length, oz, key, 'euler', euler_zyx(Rm), (ox, oy, oz))


# 使用者：「保有這形狀但不要這麼圓」→ 切面少一點、每片大一點、不規則一點（SR2 BaseMesh 本來就是大切面低多邊形）：
# 只取 7 圈、每圈 8 片；每個頂點的半徑各自 ±EGG_JITTER（固定種子）；每圈轉 EGG_TWIST 片，相鄰兩圈的稜線錯開；
# 頂面（厚向 > EGG_FLAT_AT）壓平成一塊斜平台。殼紋照舊畫在貼圖上，會跨過切面。
EGG_FACET_RINGS = (0, 1, 3, 5, 6, 7, 8)
EGG_FACET_SECTORS = 8
EGG_JITTER = 0.035
EGG_TWIST = (0.0, 0.1, -0.05, 0.1, -0.05, 0.08, 0.0)
EGG_FLAT_AT = 0.85
EGG_SEED = 59


def egg_boulder():
    k = 0.88 * 16 * BOULDER_SCALE
    off = np.array([8.0, 0.0, 8.0])
    n = EGG_FACET_SECTORS
    egg_rings = [EGG_RINGS[i] for i in EGG_FACET_RINGS]
    rng = np.random.default_rng(EGG_SEED)
    rings = []
    for ri, (t, cw, ch, rw, rh) in enumerate(egg_rings):
        c = EGG_C + EGG_AX * t + EGG_W * cw + EGG_H * ch
        tip = ri in (0, len(egg_rings) - 1)
        jit = 1 + rng.uniform(-1, 1, n) * (EGG_JITTER * (0.4 if tip else 1))
        pts = []
        for j in range(n + 1):
            th = 2 * np.pi * (j - .5 + EGG_TWIST[ri]) / n
            s = np.sin(th)
            if s > EGG_FLAT_AT:                                  # 頂面壓平
                s = EGG_FLAT_AT + (s - EGG_FLAT_AT) * 0.3
            f = jit[j % n]
            pts.append((c + f * (rw * np.cos(th) * EGG_W + rh * s * EGG_H)) * k + off)
        rings.append(pts)
    out = []
    for i in range(len(rings) - 1):
        t0, t1 = egg_rings[i][0], egg_rings[i + 1][0]
        ap = (EGG_C + EGG_AX * (t0 + t1) / 2) * k + off
        for j in range(n):
            pa, pb, qa, qb = rings[i][j], rings[i][j + 1], rings[i + 1][j], rings[i + 1][j + 1]
            if max(p[1] for p in (pa, pb, qa, qb)) < 0.5:       # 整片在地下：不要
                continue
            if abs(t1 - t0) < 1e-6:                             # 唇邊：同一個位置的兩圈之間是一圈「台階面」
                pa, pb, qa, qb = qa, qb, pa, pb                 # 從大圈往小圈（往軸心）收
                out.append(slab3(pa, pb, qa, qb, ap))
                continue
            # 從大的一端往小的一端長（外面一定朝外）
            if egg_rings[i][3] >= egg_rings[i + 1][3]:
                out.append(slab3(pa, pb, qa, qb, ap))
            else:
                out.append(slab3(qb, qa, pb, pa, ap))
    # 翹起那一端（t 最小）的端蓋：垂直於長軸的一塊板，外面朝 −長軸，蓋住第一圈的開口
    t, cw, ch, rw, rh = egg_rings[0]
    c = (EGG_C + EGG_AX * t + EGG_W * cw + EGG_H * ch) * k + off
    ex, ey, ez = EGG_W.copy(), EGG_H.copy(), -EGG_AX
    if np.cross(ex, ey) @ ez < 0:
        ex = -ex
    w, l = float(np.ceil(2 * rw * k + 1)), float(np.ceil(2 * rh * k + 1))
    out.append((c[0] - w / 2, c[1] - l / 2, c[2] - SLAB, c[0] + w / 2, c[1] + l / 2, c[2], 'rock', 'euler',
                euler_zyx(np.stack([ex, ey, ez], 1)), tuple(c)))
    return out


def lathe(rings, sectors=8, key='rock', thick=SLAB, jitter=0.0, seed=0, caps=(True, True)):
    """水平的幾圈（由下往上）：(y, 半徑 x, 半徑 z, 中心 x, 中心 z)，px。圈與圈之間每格一片斜板（slab3，
    外面朝外），兩端可以加平蓋（內接八角＝十字兩塊＋中間一塊，角落不凸出）。jitter：每個頂點半徑 ±比例（固定種子）。"""
    rng = np.random.default_rng(seed)
    pts = []
    for i, (y, a, b, cx, cz) in enumerate(rings):
        f = 1 + rng.uniform(-1, 1, sectors) * jitter
        pts.append([np.array([cx + f[j % sectors] * a * np.cos(th), y, cz + f[j % sectors] * b * np.sin(th)])
                    for j, th in enumerate(2 * np.pi * (j - .5) / sectors for j in range(sectors + 1))])
    out = []
    for i in range(len(rings) - 1):
        (y0, a0, _, cx0, cz0), (y1, a1, _, cx1, cz1) = rings[i], rings[i + 1]
        ap = np.array([(cx0 + cx1) / 2, (y0 + y1) / 2, (cz0 + cz1) / 2])
        for j in range(sectors):
            pa, pb, qa, qb = pts[i][j], pts[i][j + 1], pts[i + 1][j], pts[i + 1][j + 1]
            if a0 >= a1:
                out.append(slab3(pa, pb, qa, qb, ap, key, thick))
            else:
                out.append(slab3(qb, qa, pb, pa, ap, key, thick))
    for (y, a, b, cx, cz), on, dy in ((rings[0], caps[0], 0.0), (rings[-1], caps[1], -1.0)):
        if not on:
            continue
        for ka, kb in ((.92, .42), (.42, .92), (.7, .7)):
            if a * ka >= 0.5 and b * kb >= 0.5:
                out.append((round(cx - a * ka), round(y + dy), round(cz - b * kb), round(cx + a * ka), round(y + dy) + 1,
                            round(cz + b * kb), key))
    return [recenter(e) for e in out]


def egg_floor(shell, inset=1.0, thick=2.0):
    """使用者：「使用者可以上下左右看，底部也不要漏圖」→ 在地面高度（y 0～thick）補一塊實心底板，
    形狀＝岩殼在地面的截面往內縮 inset px；邊緣藏在斜板厚度裡，從下面、從低角度都看不穿。"""
    from scipy.spatial import Delaunay
    pts = []
    for e in shell:
        if len(e) > 7 and e[7] == 'euler':
            rx, ry, rz = np.radians(e[8]); ox, oy, oz = e[9]
            cx_, sx_ = np.cos(rx), np.sin(rx); cy_, sy_ = np.cos(ry), np.sin(ry); cz_, sz_ = np.cos(rz), np.sin(rz)
            Rx = np.array([[1, 0, 0], [0, cx_, -sx_], [0, sx_, cx_]])
            Ry = np.array([[cy_, 0, sy_], [0, 1, 0], [-sy_, 0, cy_]])
            Rz = np.array([[cz_, -sz_, 0], [sz_, cz_, 0], [0, 0, 1]])
            Rm = Rz @ Ry @ Rx
            for x in (e[0], e[3]):
                for y in (e[1], e[4]):
                    for z in (e[2], e[5]):
                        pts.append(Rm @ (np.array([x, y, z]) - [ox, oy, oz]) + [ox, oy, oz])
    hull = Delaunay(np.array(pts))
    lo, hi = -16, 32
    xs = np.arange(lo, hi)
    inside = np.zeros((len(xs), len(xs)), bool)
    for i, x in enumerate(xs):
        for j, z in enumerate(xs):
            q = np.array([[x + dx, y, z + dz] for dx in (-inset, 1 + inset) for dz in (-inset, 1 + inset) for y in (0.0, thick)])
            inside[i, j] = (hull.find_simplex(q) >= 0).all()
    out = []
    used = np.zeros_like(inside)
    for i in range(len(xs)):                              # 貪婪長方形：先沿 z 拉長，再往 x 擴
        for j in range(len(xs)):
            if not inside[i, j] or used[i, j]:
                continue
            j2 = j
            while j2 + 1 < len(xs) and inside[i, j2 + 1] and not used[i, j2 + 1]:
                j2 += 1
            i2 = i
            while i2 + 1 < len(xs) and inside[i2 + 1, j:j2 + 1].all() and not used[i2 + 1, j:j2 + 1].any():
                i2 += 1
            used[i:i2 + 1, j:j2 + 1] = True
            out.append((float(xs[i]), 0.0, float(xs[j]), float(xs[i2] + 1), thick, float(xs[j2] + 1), 'rock'))
    return out


_EGG = egg_boulder()
BASE['resource_node_mineral'] = _EGG + egg_floor(_EGG)

# 礦物節點的內容物造型
MINERAL_SHAPES = {
    'crystal': [
        (6, 13, 6, 10, 27, 10, 'res'),
        (7, 27, 7, 9, 30, 9, 'res'),
        (2, 12, 7, 5, 22, 10, 'res', 'z', 22.5, 3.5, 12, 8.5),
        (11, 12, 5, 14, 21, 8, 'res', 'z', -22.5, 12.5, 12, 6.5),
        (6, 12, 10, 9, 20, 13, 'res', 'x', 22.5, 7.5, 12, 11.5),
        (8, 12, 2, 10, 18, 4, 'res', 'x', -22.5, 9, 12, 3),
        (0, 5, 6, 2, 9, 8, 'res', 'z', 22.5, 1, 5, 7),
        (13, 7, 11, 15, 11, 13, 'res'),
    ],
    'petal': [
        (7, 13, 7, 9, 21, 9, 'res'),
        (3, 12, 10, 4, 17, 11, 'res'),
        (12, 12, 3, 13, 16, 4, 'res'),
        (6, 21, 6, 10, 23, 10, 'res'),
        (1, 21, 7, 6, 22, 9, 'res', 'z', -22.5, 6, 21.5, 8),
        (10, 21, 7, 15, 22, 9, 'res', 'z', 22.5, 10, 21.5, 8),
        (7, 21, 1, 9, 22, 6, 'res', 'x', 22.5, 8, 21.5, 6),
        (7, 21, 10, 9, 22, 15, 'res', 'x', -22.5, 8, 21.5, 10),
        (2, 17, 9, 5, 19, 12, 'res'),
        (11, 16, 2, 14, 18, 5, 'res'),
    ],
    'fossil': [
        (4, 13, 5, 11, 18, 11, 'res'),
        (5, 18, 6, 10, 19, 10, 'res'),
        (12, 13, 4, 13, 19, 5, 'res'),
        (12, 13, 6, 13, 19, 7, 'res'),
        (12, 13, 8, 13, 19, 9, 'res'),
        (12, 13, 10, 13, 19, 11, 'res'),
        (11, 19, 3, 14, 20, 12, 'res'),
        (2, 13, 3, 9, 15, 5, 'res', 'y', -22.5, 5.5, 14, 4),
    ],
    'powder': [
        (3, 13, 3, 13, 16, 13, 'res'),
        (4, 16, 4, 12, 19, 12, 'res'),
        (6, 19, 6, 10, 21, 10, 'res'),
        (7, 21, 7, 9, 22, 9, 'res'),
    ],
    'flake': [
        (7, 13, 7, 9, 15, 9, 'res'),
        (7, 15, 7, 9, 25, 9, 'res'),
        (3, 19, 7, 7, 21, 9, 'res'),
        (9, 19, 7, 13, 21, 9, 'res'),
        (3, 19, 7, 7, 21, 9, 'res', 'z', 45, 8, 20, 8),
        (9, 19, 7, 13, 21, 9, 'res', 'z', 45, 8, 20, 8),
        (3, 19, 7, 7, 21, 9, 'res', 'z', -45, 8, 20, 8),
        (9, 19, 7, 13, 21, 9, 'res', 'z', -45, 8, 20, 8),
    ],
}
MINERAL_SHAPE_OF = {
    'tin_petal': 'petal', 'slime_fossil': 'fossil', 'silky_sand': 'powder', 'lava_dust': 'powder',
    'perfect_snowflake': 'flake',
}
# 每種礦自己的寬、深（px；SR2 ReadyMesh × 0.88 格/m × 16）和頂端離地高度 ORE_TOP（SR2 整個資源點地上的高度）。
# SR2 的礦從石頭裡面長出來（ReadyMesh 下緣在地上 0.3~0.6 m），所以內容物從 y=ORE_Y0 開始、埋在圓石裡，露出的是石頭斜面以上的部分。
ORE_Y0 = 10
_ORE_TOP_1X = {
    'unset': 22, 'radiant_ore': 20, 'tin_petal': 22, 'jellystone': 21, 'strange_diamond': 23, 'black_indigonium': 24,
    'slime_fossil': 24, 'aqua_glass': 22, 'drift_crystal': 22, 'lava_dust': 20, 'silky_sand': 20,
    'perfect_snowflake': 23,
}
_ORE_WD_1X = {
    'unset': (18, 18), 'radiant_ore': (23, 22), 'tin_petal': (23, 23), 'jellystone': (12, 15),
    'strange_diamond': (17, 19), 'black_indigonium': (15, 16), 'slime_fossil': (24, 20),
    'aqua_glass': (16, 16), 'drift_crystal': (16, 16), 'lava_dust': (20, 20), 'silky_sand': (20, 20),
    'perfect_snowflake': (16, 2),
}
ORE_TOP = {r: int(round(v * BOULDER_SCALE)) for r, v in _ORE_TOP_1X.items()}          # 跟圓石一起放大
ORE_WD = {r: (int(round(w * BOULDER_SCALE)), max(2, int(round(d * BOULDER_SCALE)))) for r, (w, d) in _ORE_WD_1X.items()}
ORE_SIZE = {r: (w, ORE_TOP[r] - ORE_Y0, d) for r, (w, d) in ORE_WD.items()}


def crystal(W, H, D):
    """晶簇：中間一根主晶（頂端收窄），四周四根往外斜 22.5° 的副晶，兩顆貼地小晶，全部落在 W × H × D 裡。"""
    w = max(4, int(round(W * .3 / 2)) * 2)
    ws = max(2, int(round(W * .16 / 2)) * 2)
    y0, h = ORE_Y0, H
    c0, c1 = 8 - w // 2, 8 + w // 2
    out = [(c0, y0, c0, c1, y0 + h - 3, c1, 'res'), (c0 + 1, y0 + h - 3, c0 + 1, c1 - 1, y0 + h, c1 - 1, 'res')]
    ox = max(c1 - 8, W // 2 - ws // 2 - 1)
    oz = max(c1 - 8, D // 2 - ws // 2 - 1)
    for (dx, dz, k, ax, ang) in ((-1, 0, .62, 'z', 22.5), (1, 0, .55, 'z', -22.5), (0, 1, .5, 'x', 22.5), (0, -1, .45, 'x', -22.5)):
        cx, cz = 8 + dx * ox, 8 + dz * oz * .8 + dx * 1.5
        cx, cz = int(round(cx)), int(round(cz))
        hh = max(3, int(round(h * k)))
        x1, z1 = cx - ws // 2, cz - ws // 2
        out.append((x1, y0, z1, x1 + ws, y0 + hh, z1 + ws, 'res', ax, ang, x1 + ws / 2, y0, z1 + ws / 2))
    for (dx, dz, k) in ((1, 1, .3), (-1, -1, .25)):
        cx, cz = int(round(8 + dx * ox * .7)), int(round(8 + dz * oz * .75))
        hh = max(2, int(round(h * k)))
        out.append((cx - 1, y0, cz - 1, cx + 1, y0 + hh, cz + 1, 'res'))
    return out


def fit(specs, W, H, D):
    """把舊的 16 px 造型（花瓣、化石、粉堆、雪花）縮放到 W × H × D，底部對齊 ORE_Y0。"""
    xs = [v for sp in specs for v in (sp[0], sp[3])]
    ys = [v for sp in specs for v in (sp[1], sp[4])]
    zs = [v for sp in specs for v in (sp[2], sp[5])]
    kx, ky, kz = W / (max(xs) - min(xs)), H / (max(ys) - min(ys)), D / (max(zs) - min(zs))
    cx, cz, by = (max(xs) + min(xs)) / 2, (max(zs) + min(zs)) / 2, min(ys)
    fx = lambda v: int(np.floor(8 + (v - cx) * kx + .5))
    fy = lambda v: int(np.floor(ORE_Y0 + (v - by) * ky + .5))
    fz = lambda v: int(np.floor(8 + (v - cz) * kz + .5))
    out = []
    for sp in specs:
        x1, y1, z1, x2, y2, z2 = sp[:6]
        n = (fx(x1), fy(y1), fz(z1), max(fx(x2), fx(x1) + 1), max(fy(y2), fy(y1) + 1), max(fz(z2), fz(z1) + 1), sp[6])
        if len(sp) > 7:
            ax, ang, ox, oy, oz = sp[7:]
            n += (ax, ang, 8 + (ox - cx) * kx, ORE_Y0 + (oy - by) * ky, 8 + (oz - cz) * kz)
        out.append(n)
    return out


# 使用者 2026-12-10：「體感礦物太小 樣式也與遊戲中不同 請你一個一個去量」→ SR2 有模型的 6 種礦，內容物直接由 SR2 的
# ReadyMesh 與碎片量出來（sr2_ore_reference.py --write → sr2_ore_boxes.json）：方正的晶體一塊一個三軸旋轉方塊，
# 圓的、融合的晶簇用 1 px 體素，位置、大小和 SR2 一樣（同一個 0.88 × 1.3 的換算，和岩石對齊）。
_SR2 = json.loads((Path(__file__).parent / 'sr2_ore_boxes.json').read_text(encoding='utf-8'))
SR2_ORE_BOXES = {o: [tuple(v[:7]) + (('euler', tuple(v[8]), tuple(v[9])) if len(v) > 7 else ()) for v in specs]
                 for o, specs in _SR2.get('boxes', {}).items()}
SR2_ORE_COLORS = {o: (np.array([c[:3] for c in v], float) + 0.5, np.array([[int(c[3][i:i + 2], 16) / 255 for i in (0, 2, 4)] for c in v]))
                  for o, v in _SR2.get('colors', {}).items()}

# 粉堆（熔岩粉、絲絨沙）：「粉堆也改成斜坡」→ 圓錐形的沙堆，每圈 16 片斜板（和岩石同一種做法），坐在岩石頂（約 y 18）上。
# 每圈：(y, 半徑 x, 半徑 z, 中心 x, 中心 z)；底圈埋進岩石裡。
POWDER_RINGS = ((14.0, 11.0, 10.0, 8.5, 10.0), (21.0, 7.5, 7.0, 8.5, 10.0), (26.0, 3.5, 3.5, 8.5, 10.0))


def powder_pile():
    out = []
    n = BOULDER_SECTORS
    for lo_r, hi_r in zip(POWDER_RINGS[:-1], POWDER_RINGS[1:]):
        for k in range(n):
            t0, t1 = 2 * np.pi * (k - .5) / n, 2 * np.pi * (k + .5) / n
            out.append(slab(ring_pt(lo_r, t0), ring_pt(lo_r, t1), ring_pt(hi_r, t0), ring_pt(hi_r, t1), key='res'))
    y, a, b, cx, cz = POWDER_RINGS[-1]
    for ka, kb in ((.92, .42), (.42, .92), (.7, .7)):         # 頂蓋（內接八角，不凸出）
        out.append((round(cx - a * ka), int(y) - 1, round(cz - b * kb), round(cx + a * ka), int(y), round(cz + b * kb), 'res'))
    for (ry, *_), (ty, ra, rb, rcx, rcz) in zip(POWDER_RINGS[:-1], POWDER_RINGS[1:]):      # 實心核補板縫
        out.append((round(rcx - ra * .68), int(ry), round(rcz - rb * .68), round(rcx + ra * .68), int(ty), round(rcz + rb * .68), 'res'))
    return out


def recenter(spec):
    """三軸旋轉的元素改用「盒子中心」當旋轉軸心：轉完的位置不變，但 from/to 落在實際位置附近（遊戲只收 −16..32）。"""
    if len(spec) <= 7 or spec[7] != 'euler':
        return spec
    f, t = np.array(spec[:3], float), np.array(spec[3:6], float)
    rx, ry, rz = spec[8]
    R = sb.rotation_of({'x': rx, 'y': ry, 'z': rz})
    o = np.array(spec[9], float)
    wc = R @ ((f + t) / 2 - o) + o
    h = (t - f) / 2
    if (wc - h).min() >= -16 and (wc + h).max() <= 32:
        return (*(wc - h), *(wc + h), spec[6], 'euler', spec[8], tuple(wc))
    # 長邊落在中心離 8 很遠的那一軸時會超出 −16..32：換一種局部軸的排法（同一個盒子、同一個朝向），讓長邊對到中心靠近 8 的軸
    import itertools
    best = None
    for perm in itertools.permutations(range(3)):
        for sg in ((1, 1, 1), (1, -1, -1), (-1, 1, -1), (-1, -1, 1)):
            P = np.zeros((3, 3))
            for i, j in enumerate(perm):
                P[j, i] = sg[i]
            if np.linalg.det(P) < 0:
                continue
            R2 = R @ P
            h2 = np.abs(P.T @ h)
            over = max(0.0, (-16 - (wc - h2)).max(), ((wc + h2) - 32).max())
            if best is None or over < best[0]:
                best = (over, R2, h2)
    _, R2, h2 = best
    return (*(wc - h2), *(wc + h2), spec[6], 'euler', euler_zyx(R2), tuple(wc))


def ore_shape(res):
    if res in SR2_ORE_BOXES:
        return [recenter(s) for s in SR2_ORE_BOXES[res]]
    kind = MINERAL_SHAPE_OF.get(res, 'crystal')
    if kind == 'powder':
        return [recenter(s) for s in powder_pile()]
    W, H, D = ORE_SIZE.get(res, ORE_SIZE['unset'])
    return crystal(W, H, D) if kind == 'crystal' else fit(MINERAL_SHAPES[kind], W, H, D)


# ------------------------------------------------------------------ 斷面：切在 16 px 格線上，UV 用世界座標 mod 16
def split16(spec):
    """把一個元素在 x、y、z 的 16 px 格線上切開（旋轉元素在自己的座標裡切，軸心不變），
    每一段的每一面用「座標 mod 16」的 UV（和原版自動 UV 同方向），跨段、跨元素的紋理是接續的；段與段之間的內面拿掉。"""
    x1, y1, z1, x2, y2, z2, key = spec[:7]
    euler = len(spec) > 7 and spec[7] == 'euler'
    # 三軸旋轉的元素起點不在格線上：改在「起點 + 16k」切，UV 從起點算（不落半像素）
    base = (x1, y1, z1) if euler else (0.0, 0.0, 0.0)
    cuts = []
    for (a, b), o in zip(((x1, x2), (y1, y2), (z1, z2)), base):
        pts = [a] + [o + 16 * k for k in range(int(np.floor((a - o) / 16)) + 1, int(np.ceil((b - o) / 16)))] + [b]
        cuts.append(list(zip(pts[:-1], pts[1:])))
    els = []
    for (ax1, ax2) in cuts[0]:
        for (ay1, ay2) in cuts[1]:
            for (az1, az2) in cuts[2]:
                bx, by, bz = (o + 16 * np.floor((v - o) / 16 + 1e-9) for v, o in zip((ax1, ay1, az1), base))
                lx1, lx2, ly1, ly2, lz1, lz2 = ax1 - bx, ax2 - bx, ay1 - by, ay2 - by, az1 - bz, az2 - bz
                uv = {'south': [lx1, 16 - ly2, lx2, 16 - ly1], 'north': [16 - lx2, 16 - ly2, 16 - lx1, 16 - ly1],
                      'east': [16 - lz2, 16 - ly2, 16 - lz1, 16 - ly1], 'west': [lz1, 16 - ly2, lz2, 16 - ly1],
                      'up': [lx1, lz1, lx2, lz2], 'down': [lx1, 16 - lz2, lx2, 16 - lz1]}
                inner = {'west': ax1 != x1, 'east': ax2 != x2, 'down': ay1 != y1, 'up': ay2 != y2,
                         'north': az1 != z1, 'south': az2 != z2}
                el = {'faces': {f: {'texture': '#' + key, 'uv': [round(float(v), 4) for v in uv[f]]} for f in FACES if not inner[f]},
                      'from': [round(float(v), 4) for v in (ax1, ay1, az1)], 'to': [round(float(v), 4) for v in (ax2, ay2, az2)]}
                if euler:
                    (rx, ry, rz), org = spec[8], spec[9]
                    el['rotation'] = {'origin': [round(float(v), 4) for v in org], 'x': round(float(rx), 3),
                                      'y': round(float(ry), 3), 'z': round(float(rz), 3)}
                elif len(spec) > 7:
                    axis, angle, ox, oy, oz = spec[7:]
                    el['rotation'] = {'angle': float(angle), 'axis': axis, 'origin': [float(ox), float(oy), float(oz)]}
                els.append(el)
    return els

# 間歇泉烘焙在方塊模型裡的部分：口內水灘
# ------------------------------------------------------------------ 間歇泉、蜂巢：SR2 逐一量測（sr2_node_reference.py → sr2_node_boxes.json）
# 使用者 2026-12-10：「再來是修改其他資源點，大小要跟遊戲一樣；如果是水什麼的，動畫可以再順一點」。
# 和礦物同一個換算（1 m ≈ 18.3 px），三種資源點之間的比例和 SR2 一樣。
_NB = json.loads((Path(__file__).parent / 'sr2_node_boxes.json').read_text(encoding='utf-8'))


def _spec(s):
    s = list(s)
    if len(s) > 7:
        return tuple(s[:7]) + ('euler', tuple(s[8]), tuple(s[9]))
    return tuple(s)


GEYSER_SHIFT = _NB['geyser_shift']                                     # 整個間歇泉往 −x 移（不移會超出 −16..32）
GEYSER_CX, GEYSER_CZ = 8 + GEYSER_SHIFT[0], 8 + GEYSER_SHIFT[2]        # 噴口中心（ResourceNodeRenderer 的 GEYSER_X／Z）
BASE['resource_node_geyser'] = [_spec(s) for s in _NB['geyser_rock']]  # 殼狀岩石＋4 顆圓石＋小石（每塊各自斜板殼）
GEYSER_PUDDLE = [_spec(s) for s in _NB['geyser_puddle']]               # 充能時地上的液體水窪（2.5 m 寬，1～2 px 高）
GEYSER_POOL = GEYSER_PUDDLE                                             # （舊名，--java 輸出用）
FLAT_RINGS = [(y, r, r, cx, cz) for y, r, cx, cz in _NB['flat_base']]
GEYSER_FLAT = lathe(FLAT_RINGS, 8, 'rock', jitter=0.03, seed=61)        # 夢泡泡／完美雪花：寬扁低丘（沒有岩石）
GEYSER_FLAT_RES = ('dream_bubble', 'perfect_snowflake')


def octagon_layer(cx, cz, r, y0, y1, key):
    """一層內接八角（十字兩塊＋中間一塊，整數 px）。"""
    out = []
    for ka, kb in ((.92, .42), (.42, .92), (.7, .7)):
        x0, x1 = round(cx - r * ka), round(cx + r * ka)
        z0, z1 = round(cz - r * kb), round(cz + r * kb)
        if x1 > x0 and z1 > z0:
            out.append((x0, y0, z0, x1, y1, z1, key))
    return out


# SR2 夢泡泡／雪花低丘中間那一灘深色的池（約 0.85 m 半徑，往中間微微隆起）：每 2 px 一層八角，蓋在低丘表面上
FLAT_POOL = [e for y, r in ((3, 15.5), (5, 11.0), (7, 6.5), (9, 3.0))
             for e in octagon_layer(8 + _NB['flat_base'][0][2] - 8, _NB['flat_base'][0][3], r, y, y + 2, 'res')]


BELL = {r: [tuple(v) for v in b] for r, b in _NB['bell'].items()}      # 鐘罩液團：每 2 px 一層 (y0, 半徑)
STREAM_R = _NB['stream']['r']
# 噴泉水傘（使用者 2026-12-10：「他衝到頂部只右上面是傘狀，然後下面收縮」）：細液柱往上衝，只有頂端散開成傘，
# 傘的下面往內收回液柱。每 2 px 一層 (離頂多少 px, 半徑 ÷ 最寬半徑)；和 ResourceNodeRenderer.UMBRELLA 一致。
UMBRELLA = [(2, .30), (4, .62), (6, .85), (8, 1.0), (10, .95), (12, .72), (14, .42)]
JET_R = 2.5
# 物品模型用的靜態樣子（深鹵水；模型只能到 y=32，所以傘頂放在 32，液柱跟著變短）
_JR, _JT = max(r for _, r in BELL['deep_brine']), 32
GEYSER_COLUMN_STATIC = [(round(GEYSER_CX - JET_R), 2, round(GEYSER_CZ - JET_R),
                         round(GEYSER_CX + JET_R), _JT - UMBRELLA[-1][0] + 1, round(GEYSER_CZ + JET_R), 'res')]
for _d, _f in UMBRELLA:
    GEYSER_COLUMN_STATIC += octagon_layer(GEYSER_CX, GEYSER_CZ, max(JET_R, _JR * _f), _JT - _d, _JT - _d + 2, 'res')

# 蜂巢：吊點＝hiveNub 頂。木架版吊點在 HIVE_HANG_Y，吊在樹下時主格的吊點在 y=16（緊貼樹枝底下）。
_HV = _NB['hive']
HIVE_HANG_Y = 30
HANG_DROP = HIVE_HANG_Y - 16                     # 和 ResourceNodeRenderer.HANG_DROP 一致
HIVE_RINGS = [(HIVE_HANG_Y - d, r, r, 8.0, 8.0) for d, r in sorted(_HV['body'], key=lambda v: -v[0])]
HIVE_BODY = lathe(HIVE_RINGS, 8, 'hive', thick=2.0, jitter=0.03, seed=57) + [
    (6, HIVE_HANG_Y - 6, 6, 10, HIVE_HANG_Y, 10, 'wood'),             # hiveNub 頂梗（SR2 0.22 m 粗）
]
HIVE_HANGING = [                                  # 吊在樹下：只有貼在樹枝底下的結（蜂巢本體由 renderer 畫，頂梗在本體上）
    (5, 14, 5, 11, 16, 11, 'wood'),
]


def _interp(prof, d):
    ds, rs = zip(*sorted(prof))
    return float(np.interp(d, ds, rs))


# 蜜（充能時）：SR2 hiveHoney 包住下半截，比本體大一點；每 2 px 一層八角。底下三條蜜絲（hiveHoneyGoop）
HIVE_HONEY = []
for d in range(int(_HV['honey'][-1][0]), int(_HV['body_bottom']) + 1, 2):
    r = max(_interp(_HV['honey'], d + 1), _interp(_HV['body'], d + 1)) + 0.8
    HIVE_HONEY += octagon_layer(8, 8, r, HIVE_HANG_Y - d - 2, HIVE_HANG_Y - d, 'res')
# 蜜的上緣是一圈往下滴的鋸齒（SR2 hiveHoney 的上緣）：最上層外緣每 45° 一顆 2 px 高的齒，交錯長短
_ht = int(_HV['honey'][-1][0])
_hr = max(_interp(_HV['honey'], _ht + 1), _interp(_HV['body'], _ht + 1)) + 0.8
for _i in range(8):
    _a = _i * np.pi / 4 + np.pi / 8
    _x, _z = 8 + np.cos(_a) * (_hr - 2.6), 8 + np.sin(_a) * (_hr - 2.6)
    _h = 2 if _i % 2 else 1
    HIVE_HONEY.append((int(round(_x - 1.5)), HIVE_HANG_Y - _ht, int(round(_z - 1.5)),
                       int(round(_x - 1.5)) + 3, HIVE_HANG_Y - _ht + _h, int(round(_z - 1.5)) + 3, 'res'))
_gb = int(round(_HV['body_bottom']))
for (gx, gz), extra in (((7, 7), 8), ((10, 6), 2), ((5, 10), 3)):
    HIVE_HONEY.append((gx, HIVE_HANG_Y - _gb - extra, gz, gx + 2, HIVE_HANG_Y - _gb + 1, gz + 2, 'res'))

NODE_CONTENTS = {
    'resource_node_mineral': ['jellystone', 'radiant_ore', 'strange_diamond', 'black_indigonium', 'aqua_glass',
                              'tin_petal', 'lava_dust', 'slime_fossil', 'perfect_snowflake', 'drift_crystal',
                              'silky_sand'],
    'resource_node_geyser': ['dream_bubble', 'aqua_glass', 'primordy_oil', 'lava_dust', 'perfect_snowflake',
                             'deep_brine', 'silky_sand'],
    'resource_node_hive': ['tin_petal', 'dream_bubble', 'magma_comb', 'buzz_wax', 'sun_sap', 'royal_jelly',
                           'wild_honey'],
}
BASE_TEX = {
    'resource_node_mineral': {'rock': 'sr2_part_rock', 'dark': 'sr2_part_dark'},
    'resource_node_geyser': {'rock': 'sr2_part_rock', 'dark': 'sr2_part_dark'},
    'resource_node_hive': {'wood': 'sr2_part_wood', 'hive': 'sr2_part_hive', 'dark': 'sr2_part_dark'},
}
DEFAULT_RES = {'resource_node_mineral': 'sr2_part_amber_crystal', 'resource_node_geyser': 'sr2_part_cyan_glow',
               'resource_node_hive': 'node_res_wild_honey'}
PARTICLE = {'resource_node_mineral': 'sr2_part_rock', 'resource_node_geyser': 'sr2_part_rock',
            'resource_node_hive': 'sr2_part_wood'}

FACES = ('down', 'east', 'north', 'south', 'up', 'west')


def contents(nid, res):
    """方塊模型裡的內容物（烘焙、不會動的部分）。"""
    if nid == 'resource_node_mineral':
        return ore_shape(res)
    if nid == 'resource_node_geyser':
        return FLAT_POOL if res in GEYSER_FLAT_RES else GEYSER_PUDDLE   # 夢泡泡／雪花：低丘中間的深色池（泡泡、雪花由 renderer 畫）
    return []  # 蜂巢的蜜全部由 renderer 畫


def item_elements(nid):
    if nid == 'resource_node_mineral':
        return BASE[nid] + MINERAL_SHAPES['crystal']
    if nid == 'resource_node_geyser':
        return BASE[nid] + GEYSER_PUDDLE + GEYSER_COLUMN_STATIC
    return BASE[nid] + HIVE_BODY + HIVE_HONEY


def element(spec):
    x1, y1, z1, x2, y2, z2, key = spec[:7]
    el = {'faces': {f: {'texture': '#' + key} for f in FACES},
          'from': [float(x1), float(y1), float(z1)]}
    if len(spec) > 7 and spec[7] == 'euler':
        (rx, ry, rz), org = spec[8], spec[9]
        el['rotation'] = {'origin': [round(float(v), 4) for v in org], 'x': round(float(rx), 3), 'y': round(float(ry), 3),
                          'z': round(float(rz), 3)}
    elif len(spec) > 7:
        axis, angle, ox, oy, oz = spec[7:]
        el['rotation'] = {'angle': float(angle), 'axis': axis, 'origin': [float(ox), float(oy), float(oz)]}
    el['to'] = [round(float(v), 4) for v in (x2, y2, z2)]
    el['from'] = [round(float(v), 4) for v in (x1, y1, z1)]
    return el


def model(particle, textures, specs):
    tex = {'particle': 'mcslime:block/' + particle}
    for k, v in textures.items():
        tex[k] = 'mcslime:block/' + v
    d = {'parent': 'minecraft:block/block', 'textures': dict(sorted(tex.items()))}
    d['elements'] = [el for s in specs for el in split16(s)]
    return d


def blockstate(nid):
    parts = [{'apply': {'model': f'mcslime:block/{nid}_base'}, 'when': {'half': 'lower'}},
             {'apply': {'model': f'mcslime:block/{nid}_upper'}, 'when': {'half': 'upper'}}]
    if nid == 'resource_node_hive':   # 和 McSlimeM3Data 一樣的順序：吊掛、木架、副格
        parts = [{'apply': {'model': f'mcslime:block/{nid}_hanging'}, 'when': {'half': 'lower', 'hanging': 'true'}},
                 {'apply': {'model': f'mcslime:block/{nid}_base'}, 'when': {'half': 'lower', 'hanging': 'false'}},
                 parts[1]]
    if nid == 'resource_node_geyser':   # 夢泡泡／完美雪花用寬扁低丘，其他用岩石堆（和 McSlimeM3Data 一樣）
        rock = '|'.join(r for r in ['unset'] + NODE_CONTENTS[nid] if r not in GEYSER_FLAT_RES)
        parts = [{'apply': {'model': f'mcslime:block/{nid}_base'}, 'when': {'half': 'lower', 'resource': rock}},
                 {'apply': {'model': f'mcslime:block/{nid}_flat'}, 'when': {'half': 'lower', 'resource': '|'.join(GEYSER_FLAT_RES)}},
                 parts[1]]
    if nid != 'resource_node_hive':
        for r in ['unset'] + NODE_CONTENTS[nid]:
            parts.append({'apply': {'model': f'mcslime:block/{nid}_contents_{r}'},
                          'when': {'charged': 'true', 'half': 'lower', 'resource': r}})
    return {'multipart': parts}


# ------------------------------------------------------------------ 工法 H：外殼與蜂巢本體
def rgb(hx):
    hx = hx.lstrip('#')
    return np.array([int(hx[i:i + 2], 16) / 255 for i in (0, 2, 4)])


sys.path.insert(0, 'docs/art_spec_v7/models')
import vanilla_paint as vp  # noqa: E402


def cell_hash(pos, cell, seed, axes=(0, 1, 2)):
    q = np.floor(pos / cell).astype(np.int64)
    k = (73856093, 19349663, 83492791)
    h = np.full(pos.shape[:-1], seed * 2654435761, dtype=np.int64)
    for a in axes:
        h ^= q[..., a] * k[a]
    return (h & 0xFFFF) / 65535.0


MOSS = 0.38   # 頂面長苔的比例（2 px 一格）


# 圓石的「假法線」橢球（中心、半徑，px）：整顆石頭當一個斜躺的蛋打光，亮面在上方偏西北、暗面在下方偏東南，
# 不會每一層台階各亮各的。STRATA：側面繞一圈的溝紋（SR2 底座的層狀溝），在這些高度（px）畫暗一階的 1 px 線。
BOULDER_CENTER, BOULDER_RADII = (7.0, -2.0, 6.0), (13.0, 16.0, 14.0)
STRATA = (4, 9)
BOULDER_MOSS = 0.2


def paint_parts(cv, keymap, seed, moss_ratio=MOSS, boulder=False):
    """原版式著色（vanilla_paint）：石頭頂上長苔、側面幾道裂縫；木頭直紋；蜂巢橫條紋。
    boulder：礦脈圓石，整顆用橢球假法線打光＋側面溝紋，苔少一點。"""
    ys = cv.pos[..., 1]
    keymap = keymap.copy()
    rock = cv.mask & (keymap == 'rock')
    MOSS = moss_ratio
    moss = rock & (cv.nrm[..., 1] > 0.5) & (cell_hash(cv.pos, 2.0, seed + 3) < MOSS)
    keymap[moss] = 'moss'
    # 使用者 2026-12-09：「資源點的苔癬也要過渡到側面」→ 頂面的苔從邊緣往側面垂下 1~3 px（每一行長度不同），
    # 垂下的最尾端和頂面苔塊的邊緣用「苔石」過渡色，不會一刀切。
    top_y = np.zeros(cv.mask.shape)
    for rid, r in enumerate(cv.rects):
        top_y[cv.face_id == rid] = r.cube.to[1]
    side = rock & (np.abs(cv.nrm[..., 1]) < 0.5) & (not boulder)
    depth = top_y - cv.pos[..., 1]                                   # 離元素頂邊幾 px（texel 中心 0.5、1.5…）
    edge = cv.pos.copy()
    edge[..., 1] = top_y                                             # 頂邊正上方那一格頂面的苔（同一個雜湊）
    edge -= cv.nrm * 0.5
    above_moss = cell_hash(edge, 2.0, seed + 3) < MOSS
    drip = np.floor(cell_hash(cv.pos, 1.0, seed + 13, axes=(0, 2)) * 5) - 1   # −1~3 px（−1＝這一行不垂）
    keymap[side & above_moss & (depth < drip)] = 'moss'
    keymap[side & above_moss & (depth >= drip) & (depth < drip + 1)] = 'mossrock'
    up = rock & (cv.nrm[..., 1] > 0.5) & (keymap == 'rock')
    near_moss = np.zeros(cv.mask.shape, bool)
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        near_moss |= cell_hash(cv.pos + np.array([dx, 0, dz]), 2.0, seed + 3) < MOSS
    keymap[up & near_moss & (cell_hash(cv.pos, 1.0, seed + 17) < 0.25)] = 'mossrock'
    wood = cv.mask & (keymap == 'wood')
    grain = np.where(wood & (cell_hash(cv.pos, 1.0, seed + 5, axes=(0, 2)) < 0.3) & (np.abs(cv.nrm[..., 1]) < 0.5), -1, 0)
    hive = cv.mask & (keymap == 'hive')
    stripes = np.where(hive & ((np.floor(ys / 4) % 2) == 0), -2, 0)       # SR2 條紋 0.2 m ≈ 4 px
    extra = {'wood': grain, 'hive': stripes}
    if boulder:
        n = (cv.pos - np.array(BOULDER_CENTER)) / np.array(BOULDER_RADII) ** 2
        shade = vp.form_steps(cv, n, levels=2, face_weight=0.35)
        kk = 0.88 * 16 * BOULDER_SCALE
        tt = ((cv.pos - np.array([8.0, 0.0, 8.0])) / kk - EGG_C) @ EGG_AX * kk     # 沿長軸的位置（px）
        groove = rock & np.zeros(rock.shape, bool)
        for g in EGG_GROOVES:
            groove |= rock & (np.abs(tt - g * kk) < 0.6)
        extra['rock'] = shade - 2 * groove
        extra['mossrock'] = shade
        extra['moss'] = shade
    vp.paint(cv, keymap, seed, extra_steps=extra)
    if rock.any() and not boulder:
        for eye in ((1, 0.4, 1), (-1, 0.4, -1), (1, 0.4, -1), (-1, 0.4, 1)):
            for (a, b) in (((-6, 1), (-2, 4)), ((3, -1), (6, 3))):
                cv.screen_space_brush(eye, (8, 5, 8), a, b, 0.55, vp.rgb('#463b33'), opacity=0.9, hardness=0.8,
                                      where=keymap == 'rock')
    vp.finish(cv, keymap, seed)


# ------------------------------------------------------------------ 礦的貼圖（使用者：「材質也不要過度單一」）
# 每種礦一張自己的貼圖（工法 H 零重疊 UV），不再整顆平鋪同一張 16 px 圖：
#   1. 底色：SR2 有模型的礦取 SR2 貼圖在最近表面點的顏色（例：光輝礦頂面藍、側面洋紅）；其他礦取 node_res 貼圖的色盤，
#      依高度由暗到亮分布。
#   2. 色盤：底色 k-means 成 ORE_HUES 個固有色，每個固有色展開成 5 階（暗部往冷、亮部往暖的色相偏移）。
#   3. 階數：2 px 像素簇 ±1，朝上那面的外圈亮一階（倒角感）。
ORE_HUES = 4


def _ramp(c):
    import colorsys
    h, l, sat = colorsys.rgb_to_hls(*np.clip(c, 0, 1))
    out = []
    for k in (-2, -1, 0, 1, 2):
        hh = h + (-0.045 * -k if k < 0 else 0.03 * k) * (1 if k > 0 else -1)      # 暗→冷（色相往藍）、亮→暖
        if k < 0:
            hh = h + (0.62 - h) * 0.08 * -k if abs(h - 0.62) < 0.5 else h
        ll = np.clip(l + 0.085 * k, 0.07, 0.9)
        ss = np.clip(sat * (1.0 - 0.08 * k if k > 0 else 1.0 + 0.05 * -k), 0, 0.92)
        out.append(colorsys.hls_to_rgb(hh % 1.0, ll, ss))
    return np.array(out)


def ore_base(cv, res):
    pos = cv.pos[cv.mask]
    if res in SR2_ORE_COLORS:
        P, C = SR2_ORE_COLORS[res]
        out = np.empty((len(pos), 3))
        for i in range(0, len(pos), 2048):
            d = ((pos[i:i + 2048, None, :] - P[None]) ** 2).sum(-1)
            out[i:i + 2048] = C[d.argmin(1)]
        return out
    from PIL import Image
    t = np.asarray(Image.open(RES / f'textures/block/node_res_{res}.png').convert('RGB')).astype(float)[:16] / 255
    px = t.reshape(-1, 3)
    order = np.argsort(px @ [.299, .587, .114])
    lo_y, hi_y = pos[:, 1].min(), pos[:, 1].max()
    f = np.clip((pos[:, 1] - lo_y) / max(1.0, hi_y - lo_y), 0, 1) * 0.6 + 0.2
    jitter = (cell_hash(pos, 2.0, 77) - 0.5) * 0.35
    return px[order[np.clip(((f + jitter) * (len(order) - 1)).astype(int), 0, len(order) - 1)]]


# 個別礦的畫法：寶石（奇異鑽石）用 2 個固有色、少量像素簇，每一面整面亮或暗一階（切面感）；使用者：「Strange diamond太雜亂」
ORE_PAINT = {'strange_diamond': {'hues': 2, 'cluster': 0.08, 'facets': True}}


def paint_ore(cv, res, seed):
    opt = ORE_PAINT.get(res, {})
    base = ore_base(cv, res)
    if opt.get('facets'):                                 # 不要 SR2 貼圖裡的暗灰切面：只取比平均亮的那一半
        lum = base @ np.array([.299, .587, .114])
        sat = base.max(1) - base.min(1)
        good = (sat > np.median(sat))
        base = np.where(good[:, None], base, base[good].mean(0))
    rng = np.random.default_rng(seed)
    n = min(opt.get('hues', ORE_HUES), max(1, len(np.unique(np.round(base * 20), axis=0))))
    cen = base[rng.choice(len(base), n, replace=False)]
    for _ in range(25):                                   # k-means（RGB）
        lab = ((base[:, None] - cen[None]) ** 2).sum(-1).argmin(1)
        cen = np.array([base[lab == j].mean(0) if (lab == j).any() else cen[j] for j in range(n)])
    ramps = [_ramp(c) for c in cen]
    rim = cv.rim_steps(min_side=4)
    rim = np.where((rim > 0) & (cv.nrm[..., 1] > 0.7), 1, 0)     # 只留朝上那面的外圈亮邊（側面的上亮下暗在斜板殼上會變成一圈圈橫紋）
    cl = opt.get('cluster', 0.24)
    steps = cv.cluster_steps(2.0, cl, cl, seed) + rim
    if opt.get('facets'):
        fh = np.where(cv.face_id >= 0, (cv.face_id.astype(np.int64) * 7919 + seed) % 3 - 1, 0)   # 每一面 −1／0／+1
        steps = steps + fh
    st = np.clip(2 + steps[cv.mask], 0, 4)
    col = np.array([ramps[l][s] for l, s in zip(lab, st)])
    cv.rgba[cv.mask, :3] = col
    cv.rgba[cv.mask, 3] = 1.0
    cv.share_horizontal(0.35, 0.1, seed)


def keymap_of(cv, specs):
    keys = np.array([s[6] for s in specs], dtype=object)
    return np.where(cv.owner >= 0, keys[np.maximum(cv.owner, 0)], '')


def bake(specs, seed, name, tex_ref, painter=None, return_cv=False, **paint_kw):
    white = {'parent': 'minecraft:block/block', 'elements': [element(s) for s in specs]}
    cubes = sb.parse_mc_model(white)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    if painter:
        painter(cv)
    else:
        paint_parts(cv, keymap_of(cv, specs), seed, **paint_kw)
    m = sb.write_uvs_back_to_model(white, rects, W, H, tex_ref, removed)
    sb.render_preview(cv, PREVIEW / f'{name}.png', f'{name} {W}x{H} faces={len(rects)} culled={len(removed)}',
                      center=(8, 12, 8), span=40, px_per_unit=6)
    if return_cv:
        return m, cv.to_image(), cv
    return m, cv.to_image()


TINTED = ('resource_node_mineral', 'resource_node_geyser')
SHELL_LUM = 0.74          # 和 NodeGroundTint.SHELL_LUM 一致
SHELL_TOP = 0.93          # 最亮不超過約 #EDEDED（不能有純白）
HUE_KEEP = 0.0            # 使用者 2026-12-10 晚「岩石顏色要與當地地表顏色相同」：外殼存成純灰階明暗，顏色全部來自地面（原本留 15%）


def neutral(img):
    """外殼貼圖改成偏中性的明暗（只留 HUE_KEEP 的原色相），平均亮度調到 SHELL_LUM；顏色交給 tint（腳下方塊）。"""
    a = np.asarray(img.convert('RGBA')).astype(float) / 255
    rgb, al = a[..., :3], a[..., 3]
    lum = rgb @ np.array([.299, .587, .114])
    g = lum[..., None] + (rgb - lum[..., None]) * HUE_KEEP
    m = al > .5
    # PR #59 審核：放大到平均 SHELL_LUM 時最亮的幾階會被截成 #FFFFFF。改成「膝蓋」壓縮：KNEE 以上用 tanh 收到 SHELL_TOP
    # （約 #EDEDED）以下，再反覆調整倍率讓平均仍是 SHELL_LUM；最亮那塊依 2 px 格子加 ±0.02 的微差副色，打散平塗。
    KNEE, TOP = 0.80, SHELL_TOP
    knee = lambda v: np.where(v <= KNEE, v, KNEE + (TOP - KNEE) * np.tanh((v - KNEE) / (TOP - KNEE)))
    k = SHELL_LUM / max(1e-3, lum[m].mean())
    for _ in range(30):
        k *= SHELL_LUM / max(1e-3, knee(lum[m] * k).mean())
    v = knee(g * k)
    yy, xx = np.mgrid[0:v.shape[0], 0:v.shape[1]]
    h = (((xx // 2) * 73856093) ^ ((yy // 2) * 19349663)) & 0xFF
    bright = (v.mean(-1) > KNEE + 0.04)[..., None]
    v = np.where(bright, v + np.where((h % 3 == 0)[..., None], -0.02, np.where((h % 3 == 1)[..., None], 0.015, 0.0)), v)
    out = np.concatenate([np.clip(v, 0, TOP), al[..., None]], -1)
    from PIL import Image
    return Image.fromarray((out * 255 + .5).astype(np.uint8), 'RGBA')


def mod16_uv(frm, to, face):
    x1, y1, z1 = frm
    x2, y2, z2 = to
    if face in ('east', 'west'):
        u0, w = z1 % 16, z2 - z1
    else:
        u0, w = x1 % 16, x2 - x1
    if face in ('up', 'down'):
        v0, h = z1 % 16, z2 - z1
    else:
        v0, h = (-y2) % 16, min(16, y2 - y1)
    u0, v0 = min(u0, 16 - w), min(v0, 16 - h)
    return [u0, v0, u0 + w, v0 + h]


# 使用者 2026-12-10「蜂巢有不同樣態」：SR2 四種蜂巢的 hiveBase 顏色各不相同（resourceNodeHive*.glb 量的顏色）。
# 野蜜是原本的樣子；其他三種把蜂巢殼（不含木頭頂梗）的色相、飽和度、明度照 SR2 對野蜜的比例換過去，條紋與明暗不變。
# 取蜂巢殼上半、較亮那一半的中位數（整顆平均會被深色條紋拉暗、拉灰：蜂王漿就從亮紫變成灰紫）
HIVE_SR2_WILD = (0.710, 0.588, 0.286)
HIVE_VARIANT_COLORS = {'buzz_wax': (0.396, 0.325, 0.290), 'royal_jelly': (0.518, 0.302, 0.624),
                       'magma_comb': (0.235, 0.235, 0.329)}


def hive_variant(img, hive_px, res):
    import colorsys
    from PIL import Image
    h0, l0, s0 = colorsys.rgb_to_hls(*HIVE_SR2_WILD)
    h1, l1, s1 = colorsys.rgb_to_hls(*HIVE_VARIANT_COLORS[res])
    a = np.asarray(img.convert('RGBA')).astype(float) / 255
    out = a.copy()
    for (y, x) in zip(*np.nonzero(hive_px & (a[..., 3] > 0))):
        h, l, sat = colorsys.rgb_to_hls(*a[y, x, :3])
        r, g, b = colorsys.hls_to_rgb((h + h1 - h0) % 1.0, np.clip(l * (l1 / l0) ** 0.8, 0.04, 0.9),
                                      np.clip(sat * s1 / s0, 0, 0.9))
        out[y, x, :3] = (r, g, b)
    return Image.fromarray((out * 255 + .5).astype(np.uint8), 'RGBA')


def hand_outputs():
    """src/main/resources 底下的手寫資源：外殼、蜂巢本體零件、物品用的完整模型。"""
    out = {}
    B = 'mcslime:block/'
    shells = {}
    for i, nid in enumerate(BASE):
        kw = {'moss_ratio': BOULDER_MOSS, 'boulder': True} if nid == 'resource_node_mineral' else {}
        m, img = bake(BASE[nid], 41 + i, f'{nid}_shell', B + f'{nid}_shell', **kw)
        if nid in TINTED:
            img = neutral(img)
            for el in m['elements']:
                for f in el['faces'].values():
                    f['tintindex'] = 0
        out[f'models/block/{nid}_shell.json'] = m
        out[f'textures/block/{nid}_shell.png'] = img
        shells[nid] = m
    m, img = bake(GEYSER_FLAT, 61, 'resource_node_geyser_flat_shell', B + 'resource_node_geyser_flat_shell')
    img = neutral(img)
    for el in m['elements']:
        for f in el['faces'].values():
            f['tintindex'] = 0
    out['models/block/resource_node_geyser_flat_shell.json'] = m
    out['textures/block/resource_node_geyser_flat_shell.png'] = img
    hang, hang_img = bake(HIVE_HANGING, 59, 'resource_node_hive_hanging_shell', B + 'resource_node_hive_hanging_shell')
    out['models/block/resource_node_hive_hanging_shell.json'] = hang
    out['textures/block/resource_node_hive_hanging_shell.png'] = hang_img
    body, body_img, body_cv = bake(HIVE_BODY, 57, 'resource_node_hive_body', B + 'resource_node_hive_body', return_cv=True)
    body.pop('parent', None)
    out['models/part/resource_node_hive_body.json'] = body
    out['textures/block/resource_node_hive_body.png'] = body_img
    hive_px = keymap_of(body_cv, HIVE_BODY) == 'hive'
    from scipy.ndimage import distance_transform_edt     # 面與面之間的溢色間隔也跟著最近的那一面換色（mipmap 才不會滲出原色）
    _, (iy, ix) = distance_transform_edt(body_cv.owner < 0, return_indices=True)
    hive_px = hive_px[iy, ix]
    for res in HIVE_VARIANT_COLORS:                        # 同一個零件模型、同一套 UV，只換蜂巢殼的顏色
        out[f'textures/block/resource_node_hive_body_{res}.png'] = hive_variant(body_img, hive_px, res)
    for nid in ('resource_node_mineral', 'resource_node_geyser'):
        for i, r in enumerate(['unset'] + NODE_CONTENTS[nid]):
            t = DEFAULT_RES[nid] if r == 'unset' else 'node_res_' + r
            if nid == 'resource_node_mineral' and r != 'unset':     # 每種礦一張自己的貼圖（零重疊 UV）
                tn = f'resource_node_ore_{r}'
                m, img = bake(contents(nid, r), 300 + i, tn, B + tn, painter=lambda cv, r=r, i=i: paint_ore(cv, r, 300 + i))
                m['textures']['particle'] = B + t
                out[f'models/block/{nid}_cnt_{r}.json'] = m
                out[f'textures/block/{tn}.png'] = img
            else:
                out[f'models/block/{nid}_cnt_{r}.json'] = model(t, {'res': t}, contents(nid, r))
    for nid in BASE:
        full = json.loads(json.dumps(shells[nid]))
        if nid == 'resource_node_hive':
            # 物品是吊掛的樣子（主要的樣子）：結＋柄放回木架座標（往上 HANG_DROP），蜂巢和蜜照原本的位置
            full = json.loads(json.dumps(hang))
            for el in full['elements']:
                el['from'][1] += HANG_DROP
                el['to'][1] += HANG_DROP
        full['textures']['res'] = B + DEFAULT_RES[nid]
        extra = {'resource_node_mineral': ore_shape('unset'),
                 'resource_node_geyser': GEYSER_PUDDLE + GEYSER_COLUMN_STATIC,
                 'resource_node_hive': HIVE_HONEY}[nid]
        for s in extra:
            full['elements'].extend(split16(s))
        if nid == 'resource_node_hive':
            full['textures']['body'] = B + 'resource_node_hive_body'
            for el in body['elements']:
                el = json.loads(json.dumps(el))
                for f in el['faces'].values():
                    f['texture'] = '#body'
                full['elements'].append(el)
        out[f'models/block/{nid}_full.json'] = full
    return out


def write_hand(files, dry):
    for rel, d in files.items():
        f = RES / rel
        if dry:
            continue
        if f.exists():
            b = BACKUP_H / rel
            if not b.exists():
                b.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(f, b)
        f.parent.mkdir(parents=True, exist_ok=True)
        if hasattr(d, 'save'):
            d.save(f)
        else:
            f.write_text(json.dumps(d, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def outputs():
    out = {}
    for nid in BASE:
        out[f'models/block/{nid}_base.json'] = {'parent': f'mcslime:block/{nid}_shell'}
        if nid == 'resource_node_hive':
            out[f'models/block/{nid}_hanging.json'] = {'parent': f'mcslime:block/{nid}_hanging_shell'}
        if nid == 'resource_node_geyser':
            out[f'models/block/{nid}_flat.json'] = {'parent': f'mcslime:block/{nid}_flat_shell'}
        out[f'models/block/{nid}_upper.json'] = model(PARTICLE[nid], {}, [])
        if nid != 'resource_node_hive':
            for r in ['unset'] + NODE_CONTENTS[nid]:
                out[f'models/block/{nid}_contents_{r}.json'] = {'parent': f'mcslime:block/{nid}_cnt_{r}'}
        out[f'models/block/{nid}.json'] = {'parent': f'mcslime:block/{nid}_full'}
        out[f'blockstates/{nid}.json'] = blockstate(nid)
    return out


def java(specs):
    out = []
    nums = lambda v: ', '.join(f'{n:g}' for n in v)
    for s in specs:
        if len(s) > 7:
            out.append(f'rotBox({nums(s[:6])}, "{s[6]}", "{s[7]}", {s[8]:g}, {nums(s[9:])})')
        else:
            out.append(f'box({nums(s[:6])}, "{s[6]}")')
    return out


def check():
    for specs in [ore_shape(r) for r in ORE_SIZE]:        # 內容物（SR2 量出來的）：只要在遊戲允許的 −16..32 內
        for s in specs:
            assert all(-16 <= v <= 32 for v in s[:6]), s
            assert all(abs(d - round(d)) < 1e-3 and d >= 0.999 for d in (float(s[3 + i] - s[i]) for i in range(3))), s
    groups = list(BASE.values()) + [GEYSER_PUDDLE, GEYSER_FLAT, GEYSER_COLUMN_STATIC, HIVE_BODY, HIVE_HONEY, HIVE_HANGING]
    for specs in groups:
        for s in specs:                                     # 外觀可以凸出到鄰格（碰撞仍是 1 × 2 格）
            euler = len(s) > 7 and s[7] == 'euler'
            for i, v in enumerate(s[:6]):
                lo, lim = -16, 32                           # 遊戲允許的範圍（SR2 大小的間歇泉水窪、蜂巢會凸出到鄰格）
                if euler:                                   # 旋轉前的盒子可以超出（轉完才落在 −10..26 內）；遊戲只允許 −16..32
                    lo, lim = -16, 32
                assert (euler or float(v).is_integer()) and lo <= v <= lim, s
            assert s[3] > s[0] and s[4] > s[1] and s[5] > s[2], s
            if euler:                                       # 斜板：長寬厚是整數（每面 16 texel／格、不落半像素）
                assert all(abs(d - round(d)) < 1e-6 for d in (float(s[3 + i] - s[i]) for i in range(3))), s
            elif len(s) > 7:
                assert s[8] in (-45, -22.5, 22.5, 45), s


def main():
    check()
    if '--java' in sys.argv:
        named = {'GEYSER_POOL': GEYSER_POOL}   # 外殼、蜂巢、物品模型是手寫資源，Java 只留內容物
        named.update({f'MINERAL_{k.upper()}': v for k, v in MINERAL_SHAPES.items()})
        for name, specs in named.items():
            print(f'    private static final List<JsonObject> {name} = List.of(')
            print(',\n'.join('            ' + j for j in java(specs)))
            print('    );')
        return
    dry = '--dry-run' in sys.argv
    PREVIEW.mkdir(parents=True, exist_ok=True)
    write_hand(hand_outputs(), dry)
    stale = [p for p in (GEN / 'models/block').glob('resource_node_hive_contents_*.json')]
    files = outputs()
    for rel, d in files.items():
        f = GEN / rel
        if not dry:
            if f.exists():
                b = BACKUP / 'gen' / rel
                if not b.exists():
                    b.parent.mkdir(parents=True, exist_ok=True)
                    shutil.copy2(f, b)
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_bytes(json.dumps(d, indent=2).encode('utf-8'))
    if not dry:
        for f in stale:  # 蜂巢的內容物改由 renderer 畫，舊的 contents 模型不再使用
            b = BACKUP / 'gen/models/block' / f.name
            if not b.exists():
                b.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(f, b)
            f.unlink()
    print(f'{"（dry-run）" if dry else ""}寫入 {len(files)} 個檔案，移除 {len(stale)} 個舊的蜂巢 contents 模型')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
