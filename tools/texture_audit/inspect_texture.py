#!/usr/bin/env python3
"""mcslime 貼圖檢核（minecraft-texture-crafter 技能 Step 4 的 18 項檢核，依 SKILL.md 的門檻重新實作）。

技能原本附帶的 inspect_vanilla_texture.py 不在本專案環境裡，所以依 SKILL.md 寫明的規則與數值重做一支。
用法：
  python3 -I tools/texture_audit/inspect_texture.py <png> [--kind auto|item|block|planks|bricks|chiseled|overlay] [--out DIR]
  python3 -I tools/texture_audit/inspect_texture.py --vanilla <jar> block/iron_block.png --kind chiseled   # 用原版貼圖校準
kind：
  block     自然／無縫方塊（全部規則，含環面直線、四象限平衡）
  chiseled  面板、雕紋、機器面（1 px 斜面外框＋中央鏡像對稱；不查環面直線）
  planks    橫向 4 列條帶（金屬環帶、木板）
  overlay   發光層（_glow）與半透明覆蓋層：只查色彩規則，不查拓撲與反平塗
結果：✅ 通過／⚠️ 建議修／❌ 必須修。有任何 ❌ 時結束碼為 1。
"""
from __future__ import annotations

import argparse
import colorsys
import io
import math
import sys
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw


# ---------------------------------------------------------------- 色彩工具
def lum(c):
    r, g, b = (v / 255 for v in c[:3])
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def hsv(c):
    return colorsys.rgb_to_hsv(*(v / 255 for v in c[:3]))


def angdist(a, b):
    d = abs(a - b) % 360
    return min(d, 360 - d)


def chroma(c):
    return (max(c[:3]) - min(c[:3])) / 255


# ---------------------------------------------------------------- 色階分組
def is_neutral(c):
    h, s, v = hsv(c)
    return s < 0.16 or (v < 0.15 and chroma(c) < 0.08)


def ramps(colors, adj=None):
    """把色盤分成「材質色階」（技能：複合材質每種各算一條）。
    兩個顏色在圖上實際相鄰，且色相接近（≤34°）、明度差 ≤0.22，才算同一條色階；
    低彩度色（S<0.16）只和色相相近（或 S<0.05）的低彩度色串連。沒有相鄰資訊時退回只看色相。"""
    parent = {c: c for c in colors}

    def find(c):
        while parent[c] != c:
            parent[c] = parent[parent[c]]
            c = parent[c]
        return c

    def linkable(a, b):
        (ha, sa, va), (hb, sb, vb) = hsv(a), hsv(b)
        na, nb = is_neutral(a), is_neutral(b)
        if na != nb:
            return False
        if abs(va - vb) > 0.22:
            return False
        if na:
            return sa < 0.05 or sb < 0.05 or angdist(ha * 360, hb * 360) <= 40
        return angdist(ha * 360, hb * 360) <= 34

    pairs = adj if adj is not None else [(a, b) for i, a in enumerate(colors) for b in colors[i + 1:]]
    for a, b in pairs:
        if linkable(a, b):
            parent[find(a)] = find(b)
    comps = {}
    for c in colors:
        comps.setdefault(find(c), []).append(c)
    return [("neutral" if all(is_neutral(c) for c in g) else "chromatic", g) for g in comps.values()]


# ---------------------------------------------------------------- 檢核
class Report:
    def __init__(self):
        self.rows = []

    def add(self, n, title, level, msg):
        self.rows.append((n, title, level, msg))

    @property
    def failed(self):
        return any(l == "❌" for _, _, l, _ in self.rows)

    def text(self):
        return "\n".join(f"[{n:>2}] {l} {t}：{m}" for n, t, l, m in self.rows)


def audit(img: Image.Image, kind: str) -> tuple[Report, dict]:
    img = img.convert("RGBA")
    W, H = img.size
    px = img.load()
    opaque = [(x, y) for y in range(H) for x in range(W) if px[x, y][3] > 0]
    full = len(opaque) == W * H
    if kind == "auto":
        kind = "block" if full else "item"
    is_block = kind in ("block", "planks", "bricks", "chiseled")
    block_palette = is_block or kind == "overlay"          # 發光層也是方塊貼圖：色階規則照方塊
    cols = {}
    for x, y in opaque:
        c = px[x, y][:3]
        cols[c] = cols.get(c, 0) + 1
    n = len(opaque) or 1
    lums = {c: lum(c) for c in cols}
    meanL = sum(lums[c] * k for c, k in cols.items()) / n
    dark = meanL <= 0.25
    R = Report()
    info = {"kind": kind, "colors": len(cols), "meanLum": round(meanL, 3), "dark": dark}

    # 1 灰階跨度
    span = max(lums.values()) - min(lums.values())
    need = 0.11 if dark else 0.22
    if kind == "overlay":
        need = 0.08
    R.add(1, "灰階跨度", "✅" if span >= need else "❌", f"ΔLum={span:.3f}（需 ≥ {need}）")

    # 3 純黑純白
    bad = [c for c in cols if c in ((0, 0, 0), (255, 255, 255))]
    R.add(3, "無純黑／純白", "❌" if bad else "✅", "有 " + str(bad) if bad else "無")

    # 9 尺寸
    p2 = lambda v: v & (v - 1) == 0
    R.add(9, "2 的次方尺寸", "✅" if p2(W) and (p2(H) or H % W == 0) else "❌", f"{W}×{H}")

    # 10–13 色階
    adj = set()
    for y in range(H):
        for x in range(W):
            a = px[x, y]
            for b in (px[(x + 1) % W, y], px[x, (y + 1) % H]):
                if a[3] and b[3] and a[:3] != b[:3]:
                    adj.add((a[:3], b[:3]))
    groups = ramps(list(cols), list(adj))
    lo_, hi_ = (4, 8) if block_palette else (3, 7)
    if dark:
        hi_ += 1
    msgs10, lvl10 = [], "✅"
    msgs11, lvl11 = [], "✅"
    msgs12, lvl12 = [], "✅"
    msgs13, lvl13 = [], "✅"
    for gk, g in groups:
        g = sorted(g, key=lambda c: hsv(c)[2])
        vs = [hsv(c)[2] for c in g]
        area = sum(cols[c] for c in g) / n
        accent = area < 0.12 or len(g) <= 2
        tag = f"{gk}×{len(g)}（{area:.0%}）"
        if not accent and not (lo_ <= len(g) <= hi_):
            lvl10 = "⚠️"
            msgs10.append(f"{tag} 色數不在 {lo_}–{hi_}")
        else:
            msgs10.append(tag)
        steps = [round((b - a) * 100, 1) for a, b in zip(vs, vs[1:])]
        micro = sum(1 for s in steps if s < 5)
        mid = sum(1 for s in steps if 5 <= s < 8)
        allow_micro = (6 if dark else 4) if block_palette else (3 if dark else 0)
        if not accent and (micro > allow_micro or (mid > 1 and block_palette) or (not block_palette and mid)):
            lvl11 = "⚠️"
        msgs11.append(f"{gk}:ΔV {steps}")
        if gk == "chromatic" and len(g) >= 3:
            hs = [hsv(c)[0] * 360 for c in g]
            hm = hs[len(hs) // 2]
            sd = lambda a, b: ((a - b + 540) % 360) - 180          # 有號色相差
            warm = angdist(hm, 55) - angdist(hs[-1], 55)              # 亮部往黃靠近多少
            dl, dd = sd(hs[-1], hm), sd(hs[0], hm)
            cool = abs(dd) if (dl == 0 or dd * dl < 0) else -abs(dd)  # 暗部要往亮部的反方向轉
            ok_w = warm >= 4 or hsv(g[-1])[1] < 0.2
            ok_c = cool >= 8 or (dark and cool >= 0)
            if not (ok_w and ok_c) and not accent:
                lvl12 = "⚠️"
            msgs12.append(f"亮部往暖 {warm:+.0f}°、暗部往冷 {cool:+.0f}°")
            ss = [hsv(c)[1] for c in g]
            if not any(ss[i] < max(ss) - 0.04 for i in range(1, len(ss) - 1)) and len(g) >= 4 and not accent:
                lvl13 = "⚠️"
                msgs13.append("缺降飽和的中間調")
        elif gk == "neutral" and len(g) >= 3:
            hl, sl, _ = hsv(g[-1])
            hd, sd, _ = hsv(g[0])
            hm = hsv(g[len(g) // 2])[0] * 360
            # 中性色：亮部帶一點暖灰、暗部帶一點冷灰（往藍紫或往紅紫離開黃色都算）；彩度 <3% 視為純灰，不要求
            ok_w = sl < 0.03 or angdist(hl * 360, 50) <= 45
            ok_c = sd < 0.03 or angdist(hd * 360, 55) >= angdist(hm, 55) + 8 or angdist(hd * 360, 240) <= 75
            if not (ok_w and ok_c) and not accent:
                lvl12 = "⚠️"
            msgs12.append(f"中性：亮部 H{hl*360:.0f}、暗部 H{hd*360:.0f}")
    for c in cols:
        h, s, v = hsv(c)
        if s >= 0.98 and not (v < 0.15 and chroma(c) < 0.08):
            lvl13 = "❌"
            msgs13.append(f"純飽和色 #{c[0]:02X}{c[1]:02X}{c[2]:02X}")
    R.add(10, "每條色階色數", lvl10, "；".join(msgs10))
    R.add(11, "相鄰色階明度差", lvl11, "；".join(msgs11))
    R.add(12, "相對色相偏移", lvl12, "；".join(msgs12) or "（無 ≥3 色的色階）")
    R.add(13, "中間調橋接／飽和上限", lvl13, "；".join(msgs13) or "OK")

    # 14 棋盤格
    cb = 0
    for y in range(H - 2):
        for x in range(W - 2):
            a, b = px[x, y][:3], px[x + 1, y][:3]
            if a == b:
                continue
            if all(px[x + i, y + j][:3] == (a if (i + j) % 2 == 0 else b) for i in range(3) for j in range(3)):
                cb += 1
    R.add(14, "無棋盤格混色", "❌" if cb else "✅", f"{cb} 處")

    if kind == "overlay":
        return R, info

    # 4 孤兒像素
    def nb8(x, y):
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                if dx or dy:
                    yield (x + dx) % W, (y + dy) % H
    orph = [(x, y) for x, y in opaque if not any(px[a, b][:3] == px[x, y][:3] for a, b in nb8(x, y))]
    lim = 3 if kind in ("chiseled",) else 1
    R.add(4, "孤兒像素", "✅" if len(orph) <= lim else ("⚠️" if len(orph) <= lim + 4 else "❌"), f"{len(orph)} 個（上限 {lim}）{orph[:6]}")

    # 5 光源
    ls = sorted(lums[px[p][:3]] for p in opaque)
    k = max(1, len(ls) // 10)
    lo_t, hi_t = ls[k - 1], ls[-k]                                   # 取百分位門檻，避免同亮度平手時偏向某一側
    dk = [p for p in opaque if lums[px[p][:3]] <= lo_t]
    br = [p for p in opaque if lums[px[p][:3]] >= hi_t]
    cx = lambda ps: (sum(p[0] for p in ps) / len(ps), sum(p[1] for p in ps) / len(ps))
    (bx, by), (dx_, dy_) = cx(br), cx(dk)
    ok5 = (bx - dx_) <= 0.5 and (by - dy_) <= 0.5 and (bx < dx_ or by < dy_)
    R.add(5, "左上光源", "✅" if ok5 else "⚠️", f"最亮 10% 重心 ({bx:.1f},{by:.1f}) vs 最暗 10% ({dx_:.1f},{dy_:.1f})")

    if not is_block:
        return R, info

    # 7 無縫、8 網格效應
    def dL(a, b):
        ca, cb = px[a], px[b]
        if ca[3] == 0 or cb[3] == 0:
            return 0.0
        return abs(lums[ca[:3]] - lums[cb[:3]])
    inner = [dL((x, y), (x + 1, y)) for y in range(H) for x in range(W - 1)] + [dL((x, y), (x, y + 1)) for y in range(H - 1) for x in range(W)]
    edge = [dL((W - 1, y), (0, y)) for y in range(H)] + [dL((x, H - 1), (x, 0)) for x in range(W)]
    mi, me = sum(inner) / len(inner), sum(edge) / len(edge)
    if kind == "block":
        R.add(7, "無縫平鋪", "✅" if me <= 1.6 * mi + 0.01 else "❌", f"邊界 ΔLum {me:.3f} vs 內部 {mi:.3f}")
        q = []
        for qx in (0, W // 2):
            for qy in (0, H // 2):
                v = [lums[px[x, y][:3]] for x in range(qx, qx + W // 2) for y in range(qy, qy + H // 2)]
                q.append(sum(v) / len(v))
        sd = (sum((a - sum(q) / 4) ** 2 for a in q) / 4) ** 0.5
        R.add(8, "四象限平衡", "✅" if sd <= 0.035 else "⚠️", f"象限平均明度標準差 {sd:.3f}")

    # 15 環面直線（自然方塊）
    if kind == "block":
        longest = 0
        for y in range(H):
            run = 0
            for x in range(2 * W):
                a, b = px[x % W, y][:3], px[x % W, (y + 1) % H][:3]
                a0, b0 = px[(x - 1) % W, y][:3], px[(x - 1) % W, (y + 1) % H][:3]
                run = run + 1 if a != b and a == a0 and b == b0 else (1 if a != b else 0)
                longest = max(longest, min(run, W))
        for x in range(W):
            run = 0
            for y in range(2 * H):
                a, b = px[x, y % H][:3], px[(x + 1) % W, y % H][:3]
                a0, b0 = px[x, (y - 1) % H][:3], px[(x + 1) % W, (y - 1) % H][:3]
                run = run + 1 if a != b and a == a0 and b == b0 else (1 if a != b else 0)
                longest = max(longest, min(run, H))
        R.add(15, "無長環面直線", "✅" if longest <= 4 else "⚠️", f"最長筆直邊界 {longest} px")

    # 16 拓撲
    if kind == "chiseled":
        top = (sum(lums[px[x, 0][:3]] for x in range(W)) + sum(lums[px[0, y][:3]] for y in range(H))) / (W + H)
        bot = (sum(lums[px[x, H - 1][:3]] for x in range(W)) + sum(lums[px[W - 1, y][:3]] for y in range(H))) / (W + H)
        a = 2
        cells = [(x, y) for y in range(a, H - a) for x in range(a, W - a)]
        def sym(f):
            return sum(1 for x, y in cells if abs(lums[px[x, y][:3]] - lums[px[f(x, y)][:3]]) < 0.06) / len(cells)
        s = {"左右": sym(lambda x, y: (W - 1 - x, y)), "上下": sym(lambda x, y: (x, H - 1 - y)),
             "對角\\": sym(lambda x, y: (y, x)), "對角/": sym(lambda x, y: (W - 1 - y, H - 1 - x))}
        best = max(s, key=s.get)
        ok = top - bot >= 0.06 and s[best] >= 0.70
        R.add(16, "斜面外框＋中央對稱", "✅" if ok else "❌", f"外框亮邊−暗邊 {top - bot:+.3f}（需 ≥ 0.06）；最佳對稱軸 {best} {s[best]:.0%}（需 ≥ 70%）")
    elif kind == "planks":
        rowL = [sum(lums[px[x, y][:3]] for x in range(W)) / W for y in range(H)]
        seams = all(rowL[r * 4 + 3] < min(rowL[r * 4:r * 4 + 3]) for r in range(4))
        R.add(16, "4 列條帶＋底部接縫", "✅" if seams else "❌", "每列最下一行最暗" if seams else "接縫位置不對")

    # 18 反平塗
    mx = max(cols.values()) / n
    pairs = [((x, y), ((x + 1) % W, y)) for y in range(H) for x in range(W)] + [((x, y), (x, (y + 1) % H)) for y in range(H) for x in range(W)]
    diff = [(a, b) for a, b in pairs if px[a][:3] != px[b][:3]]
    rate = len(diff) / len(pairs)
    soft = sum(1 for a, b in diff if dL(a, b) < 0.10) / max(1, len(diff))
    ok18 = mx <= 0.55 and rate >= 0.45 and soft >= 0.20
    R.add(18, "反平塗與柔和過渡", "✅" if ok18 else ("⚠️" if mx <= 0.55 and soft >= 0.20 else "❌"),
          f"最大單色 {mx:.0%}（≤55%）、紋理變化率 {rate:.0%}（≥45%）、柔和邊界 {soft:.0%}（≥20%）")
    return R, info


# ---------------------------------------------------------------- 預覽
def preview(img: Image.Image, path: Path, title: str, report: Report):
    img = img.convert("RGBA")
    W, H = img.size
    z = 12
    big = img.resize((W * z, H * z), Image.NEAREST)
    gray = img.convert("LA").convert("RGBA").resize((W * z, H * z), Image.NEAREST)
    tile = Image.new("RGBA", (W * 3, H * 3))
    for i in range(3):
        for j in range(3):
            tile.paste(img, (i * W, j * H))
    tile = tile.resize((W * 3 * 4, H * 3 * 4), Image.NEAREST)
    small = Image.new("RGBA", (W * 4, H * 4))
    for i in range(4):
        for j in range(4):
            small.paste(img, (i * W, j * H))
    cols = sorted({img.getpixel((x, y))[:3] for y in range(H) for x in range(W) if img.getpixel((x, y))[3] > 0}, key=lum)
    pw = 28
    cw = big.width * 2 + tile.width + small.width + 70
    canvas = Image.new("RGBA", (cw, max(big.height, tile.height) + 60 + pw + 14 * (len(report.rows) + 2)), (34, 36, 44, 255))
    bgc = Image.new("RGBA", big.size, (90, 90, 96, 255))
    canvas.paste(Image.alpha_composite(bgc, big), (10, 30))
    canvas.paste(Image.alpha_composite(bgc, gray), (20 + big.width, 30))
    bgt = Image.new("RGBA", tile.size, (90, 90, 96, 255))
    canvas.paste(Image.alpha_composite(bgt, tile), (30 + 2 * big.width, 30))
    bgs = Image.new("RGBA", small.size, (90, 90, 96, 255))
    canvas.paste(Image.alpha_composite(bgs, small), (40 + 2 * big.width + tile.width, 30))
    d = ImageDraw.Draw(canvas)
    d.text((10, 8), title + "  （原圖 ×12｜灰階｜3×3 平鋪｜4×4 原尺寸）", fill="white")
    y0 = 40 + max(big.height, tile.height)
    for i, c in enumerate(cols):
        d.rectangle([10 + i * pw, y0, 10 + (i + 1) * pw - 3, y0 + pw - 3], fill=c)
    y = y0 + pw + 6
    for row in report.text().split("\n"):
        d.text((10, y), row, fill=(255, 120, 120) if "❌" in row else ((255, 210, 120) if "⚠️" in row else (190, 230, 190)))
        y += 14
    canvas.save(path)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("png")
    ap.add_argument("--kind", default="auto")
    ap.add_argument("--vanilla", default=None, help="原版 client jar；png 改成 jar 內的 block/xxx.png")
    ap.add_argument("--out", default="build/previews")
    a = ap.parse_args()
    if a.vanilla:
        with zipfile.ZipFile(a.vanilla) as z:
            img = Image.open(io.BytesIO(z.read("assets/minecraft/textures/" + a.png)))
        name = "vanilla_" + Path(a.png).stem
    else:
        img = Image.open(a.png)
        name = Path(a.png).stem
    img.load()
    rep, info = audit(img, a.kind)
    out = Path(a.out)
    out.mkdir(parents=True, exist_ok=True)
    preview(img, out / f"texture_audit_{name}.png", f"{name}  kind={info['kind']}", rep)
    print(f"== {name}  kind={info['kind']}  colors={info['colors']}  meanLum={info['meanLum']}{'（深色）' if info['dark'] else ''}")
    print(rep.text())
    print(f"預覽：{out / f'texture_audit_{name}.png'}")
    sys.exit(1 if rep.failed else 0)


if __name__ == "__main__":
    main()
