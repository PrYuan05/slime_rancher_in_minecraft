"""把點陣的黃銅雕花（遮罩）轉成「斜放長條」：細化成中心線、追成折線、簡化，每一段變成一條沿著線方向轉的長條，
寬度取那裡的筆畫寬。弧線變成一串小角度的斜條，不再是階梯（使用者：這些也都要改斜放）。
給 gen_water_gate.py 用。"""
import math
import numpy as np
from scipy import ndimage


def thin(img):
    """Zhang-Suen 細化（8 連通中心線）。"""
    im = np.pad(img.astype(np.uint8), 1)
    changed = True
    while changed:
        changed = False
        for step in (0, 1):
            P = [np.roll(np.roll(im, dy, 0), dx, 1) for dy, dx in
                 ((1, 0), (1, -1), (0, -1), (-1, -1), (-1, 0), (-1, 1), (0, 1), (1, 1))]
            # P2 (北) 起順時針：(y-1,x) ... ；np.roll(+1) 取到的是上一列
            B = sum(P)
            A = sum(((P[k] == 0) & (P[(k + 1) % 8] == 1)).astype(int) for k in range(8))
            if step == 0:
                c = (P[0] * P[2] * P[4] == 0) & (P[2] * P[4] * P[6] == 0)
            else:
                c = (P[0] * P[2] * P[6] == 0) & (P[0] * P[4] * P[6] == 0)
            rm = (im == 1) & (B >= 2) & (B <= 6) & (A == 1) & c
            if rm.any():
                im[rm] = 0
                changed = True
    return im[1:-1, 1:-1].astype(bool)


NB = [(-1, -1), (-1, 0), (-1, 1), (0, -1), (0, 1), (1, -1), (1, 0), (1, 1)]


def trace(sk):
    """中心線 -> 折線（像素座標 (列, 行) 的串）。交叉點、端點切開；純環也收。"""
    H, W = sk.shape
    pts = set(zip(*np.nonzero(sk)))
    def nbrs(p):
        return [(p[0] + a, p[1] + b) for a, b in NB if (p[0] + a, p[1] + b) in pts]
    deg = {p: len(nbrs(p)) for p in pts}
    nodes = {p for p in pts if deg[p] != 2}
    used = set()
    lines = []
    def edge(a, b): return (a, b) if a <= b else (b, a)
    for n in nodes:
        for q in nbrs(n):
            if edge(n, q) in used: continue
            line = [n, q]; used.add(edge(n, q)); prev, cur = n, q
            while cur not in nodes:
                nxt = [r for r in nbrs(cur) if r != prev and edge(cur, r) not in used]
                if not nxt: break
                used.add(edge(cur, nxt[0])); prev, cur = cur, nxt[0]; line.append(cur)
            lines.append(line)
    for p in pts:                                  # 沒有節點的環
        for q in nbrs(p):
            if edge(p, q) in used: continue
            line = [p, q]; used.add(edge(p, q)); prev, cur = p, q
            while True:
                nxt = [r for r in nbrs(cur) if r != prev and edge(cur, r) not in used]
                if not nxt: break
                used.add(edge(cur, nxt[0])); prev, cur = cur, nxt[0]; line.append(cur)
            lines.append(line)
    return lines, deg


def simplify(line, eps):
    """Douglas-Peucker。"""
    if len(line) < 3: return line
    a, b = np.array(line[0], float), np.array(line[-1], float)
    d = b - a; L = np.hypot(*d)
    P = np.array(line, float)
    dist = np.abs(d[0] * (P[:, 1] - a[1]) - d[1] * (P[:, 0] - a[0])) / L if L > 1e-9 else np.hypot(*(P - a).T)
    i = int(np.argmax(dist))
    if dist[i] > eps:
        return simplify(line[:i + 1], eps)[:-1] + simplify(line[i:], eps)
    return [line[0], line[-1]]


def bars(mask, eps=0.9):
    """遮罩（[列 由下往上][行]，1 px）-> [(cx, cy, L, w, 角度)]（px，x 往右、y 往上；角度逆時針，度；中心是精確值）。
    一條線用同一個寬。相鄰兩段在轉折點用「斜接」：各自往轉角延伸 w/2·tan(轉角/2)，外側的兩個角剛好碰在一起，
    不會有缺口也不會突出小刺；分岔點往裡延伸到筆畫半寬，藏進交會的那一團裡。"""
    edt = ndimage.distance_transform_edt(mask)
    sk = thin(mask)
    for _ in range(6):                              # 修小刺：比接點半寬 + 3 還短的懸空分支剪掉
        lines, deg = trace(sk)
        cut = 0
        for line in lines:
            a_, b_ = deg[line[0]] == 1, deg[line[-1]] == 1
            if a_ == b_: continue
            root = line[-1] if a_ else line[0]
            if len(line) < edt[root] + 3:
                for r in line:
                    if r != root: sk[r] = False
                cut += 1
        if not cut: break
    lines, deg = trace(sk)
    out = []
    for line in lines:
        if len(line) < 2: continue
        h = float(np.median([edt[r] for r in line]))
        w = max(2, int(round(2 * h - 1)))
        closed = len(line) > 3 and max(abs(line[0][0] - line[-1][0]), abs(line[0][1] - line[-1][1])) <= 1 \
            and deg[line[0]] == 2 and deg[line[-1]] == 2
        sl = simplify(line + ([line[0]] if closed else []), eps)
        P = [np.array((q[1] + 0.5, q[0] + 0.5)) for q in sl]          # (x, y)
        n = len(P) - 1
        dirs = [(P[i + 1] - P[i]) for i in range(n)]
        def turn(i, j):
            a = math.atan2(dirs[i][1], dirs[i][0]); b = math.atan2(dirs[j][1], dirs[j][0])
            return abs((b - a + math.pi) % (2 * math.pi) - math.pi)
        def end_ext(node, other_seg, at_start):
            if other_seg is not None:
                t = turn(*((other_seg, at_start) if True else ()))
                return w / 2 * math.tan(min(t, math.radians(70)) / 2)
            if deg[node] >= 3: return min(float(edt[node]), w)     # 分岔點：伸進交會處
            return min(w / 2, float(edt[node]))                    # 懸空端：補回細化吃掉的那段
        for i in range(n):
            d = dirs[i]; Ln = float(np.hypot(*d))
            if Ln < 1e-6: continue
            u = d / Ln
            prev = i - 1 if i > 0 else (n - 1 if closed else None)
            nxt = i + 1 if i < n - 1 else (0 if closed else None)
            e0 = w / 2 * math.tan(min(turn(prev, i), math.radians(70)) / 2) if prev is not None else \
                (min(float(edt[sl[0]]), w) if deg[sl[0]] >= 3 else min(w / 2, float(edt[sl[0]])))
            e1 = w / 2 * math.tan(min(turn(i, nxt), math.radians(70)) / 2) if nxt is not None else \
                (min(float(edt[sl[-1]]), w) if deg[sl[-1]] >= 3 else min(w / 2, float(edt[sl[-1]])))
            a = P[i] - u * e0; b = P[i + 1] + u * e1
            c = (a + b) / 2
            out.append((float(c[0]), float(c[1]), float(np.hypot(*(b - a))), w, math.degrees(math.atan2(u[1], u[0]))))
    return out


def small_holes_filled(mask, area=30):
    """面積小於 area px 的小洞補滿（光柵化留下的針孔，外框條蓋不住）。"""
    holes = ndimage.binary_fill_holes(mask) & ~mask
    lab, n = ndimage.label(holes)
    if n == 0: return mask
    sizes = ndimage.sum(holes, lab, range(1, n + 1))
    small = np.isin(lab, [i + 1 for i, v in enumerate(sizes) if v < area])
    return mask | small


def outline_bars(mask, W=4, eps=0.6, smooth=2, with_normal=False):
    """遮罩的外框與每個洞的邊線 -> 沿著邊的斜放長條（寬 W，外緣剛好在平滑後的輪廓上）。
    裡面用縮 2 px 的方格填滿（階梯藏在長條後面），所以從外面看只看得到平滑的斜邊。
    回傳 [(cx, cy, L, W, 角度)]（px，x 右 y 上，中心精確）；with_normal 時再加一欄：指向實心那邊的單位法線
    (nx, ny)，凹角的補塊是 None。"""
    import cv2
    mask = small_holes_filled(mask)
    mask = mask | ~ndimage.binary_opening(~mask, np.ones((3, 3)))   # 洞的尖端細到 3 px 以下的部分補起來（外框條包不住）
    img = np.ascontiguousarray(mask.astype(np.uint8))
    cs, _ = cv2.findContours(img, cv2.RETR_CCOMP, cv2.CHAIN_APPROX_NONE)
    out = []
    for c in cs:
        P = c[:, 0, :].astype(float)                   # (x=行, y=列)，像素中心
        n = len(P)
        if n < 6: continue
        k = 2 * smooth + 1                              # 環狀移動平均：把階梯抹成斜線
        Q = sum(np.roll(P, s, 0) for s in range(-smooth, smooth + 1)) / k
        poly = cv2.approxPolyDP(Q.astype(np.float32).reshape(-1, 1, 2), eps, True)[:, 0, :].astype(float)
        m = len(poly)
        if m < 3: continue
        # 每段往外推 0.5 px（像素中心 -> 像素邊），再往內放長條
        def inside(pt):
            x, y = int(math.floor(pt[0] + 0.5)), int(math.floor(pt[1] + 0.5))
            return 0 <= y < mask.shape[0] and 0 <= x < mask.shape[1] and mask[y, x]
        segs = []
        for i in range(m):
            a, b = poly[i], poly[(i + 1) % m]
            d = b - a; L = float(np.hypot(*d))
            if L < 1e-6: continue
            u = d / L; nrm = np.array((-u[1], u[0]))
            mid = (a + b) / 2
            if not inside(mid + nrm * 1.5): nrm = -nrm     # nrm 指向實心那一邊
            segs.append((a - nrm * 0.5, b - nrm * 0.5, u, nrm))
        ns = len(segs)
        for i, (a, b, u, nrm) in enumerate(segs):
            c0 = (a + b) / 2 + nrm * (W / 2)
            L = float(np.hypot(*(b - a)))
            out.append((float(c0[0]) + 0.5, float(c0[1]) + 0.5, L, W, math.degrees(math.atan2(u[1], u[0])))
                       + (((float(nrm[0]), float(nrm[1])),) if with_normal else ()))
            # 下一段：實心這邊是凹角（往空的那邊彎）時，兩條長條在角上會留一個缺口，放一個沿角平分線的方塊補起來；
            # 凸角兩條長條本來就疊在一起，不放（放了會突出去）
            a2, b2, u2, n2 = segs[(i + 1) % ns]
            if np.dot(u2, nrm) < -1e-6:
                bis = u + u2; bis /= max(1e-9, np.hypot(*bis))
                bn = np.array((-bis[1], bis[0]))
                if np.dot(bn, nrm + n2) < 0: bn = -bn
                cc = b + bn * (W / 2)
                out.append((float(cc[0]) + 0.5, float(cc[1]) + 0.5, float(W), W, math.degrees(math.atan2(bis[1], bis[0])))
                           + ((None,) if with_normal else ()))
    return out
