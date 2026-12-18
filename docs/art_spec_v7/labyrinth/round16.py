"""圓形零件共用的 16 邊形產生器（2026-12-18，使用者：「用斜的方塊的側面當作弧形……也只在他側面畫圖」）。

圓周就是斜放元素自己的側面，不另外貼一片正面圓盤，正面和側面就不會大小對不準：
  disc(R)      實心圓盤：16 根從圓心伸到邊的長條（0°、±22.5°、45° 斜放，另一組長寬互換），每根的外端面正好是
               16 邊形的一條邊（邊心距 R，寬 W = 2R·tan11.25°），末端角落都在同一個外接圓上。16 根加起來剛好填滿
               16 邊形（扇形 [θ−11.25°, θ+11.25°] 裡的每一點都在第 θ 根裡），不用另外填心，也不會超出去。
  ring(Ro, T)  圓環：16 段切線方向的短條，外側面是外圈 16 邊形的邊（邊心距 Ro），內側面是內圈的邊。
半徑取整數、W 取偶數（旋轉中心在整數上，from/to 才是整數，工法 G-2）。半徑 5 的倍數時 W 幾乎剛好
（R5→2、R10→4、R15→6、R25→10），末端角落誤差 < 0.05 px。
每塊回傳 (a, b) 平面（以圓心為原點、a 轉向 b 為正）的未旋轉方塊和旋轉角，加上哪一面是外圈（rim）、哪一面朝圓心（hub）。
畫法：只有 rim（和圓環的 hub）畫拉絲、明暗、亮邊；正面全部用同一張單色平面貼圖、同一個深度；長邊的兩個側面藏在
相鄰長條裡，不畫。"""
import math

TAN = math.tan(math.radians(11.25))


def width(R):
    """邊長 2R·tan11.25° 取偶數（往上取，差 0.03 以內往下），讓 16 根剛好填滿、不留缺口。"""
    return 2 * math.ceil(2 * R * TAN / 2 - 0.03)


def _base(theta):
    """θ（度，從 +a 轉向 +b）最接近的軸向 β 和斜放角 rot = θ − β（−45..45）；回傳 (軸 0/1, 正負, rot)。"""
    beta = 90 * round(theta / 90.0)
    rot = theta - beta
    if rot > 45: beta += 90; rot -= 90
    if rot < -45: beta -= 90; rot += 90
    b = beta % 360
    idx, sign = {0: (0, 1), 90: (1, 1), 180: (0, -1), 270: (1, -1)}[b]
    return idx, sign, rot


def _piece(theta, r0, r1, half):
    """沿 θ 方向、從 r0 到 r1、寬 2·half 的方塊（未旋轉時沿 β 軸）。"""
    idx, sign, rot = _base(theta)
    if idx == 0:
        lo, hi = (min(sign * r0, sign * r1), -half), (max(sign * r0, sign * r1), half)
    else:
        lo, hi = (-half, min(sign * r0, sign * r1)), (half, max(sign * r0, sign * r1))
    return {'theta': theta, 'lo': lo, 'hi': hi, 'rot': rot, 'rim': (idx, sign)}


def disc(R):
    """實心圓盤（邊心距 R）的 16 塊。"""
    W = width(R)
    return [dict(_piece(22.5 * k, 0, R, W / 2), kind='disc') for k in range(16)]


def ring(Ro, T, half_turn=False):
    """圓環（外圈邊心距 Ro、厚 T）的 16 段（half_turn：只要 0°..180° 那 9 段）。"""
    W = width(Ro)
    ks = range(9) if half_turn else range(16)
    return [dict(_piece(22.5 * k, Ro - T, Ro, W / 2), kind='ring') for k in ks]
