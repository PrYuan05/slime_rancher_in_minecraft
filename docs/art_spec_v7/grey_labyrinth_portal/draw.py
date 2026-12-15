import math, os, sys
from PIL import Image, ImageDraw, ImageFont
S = os.environ['SP']
PAL = {'.': None, 'N': (46,53,71), 'n': (33,40,56), 'G': (90,93,101), 'g': (120,124,134), 'B': (35,115,167),
       'C': (140,255,247), 'c': (90,195,214), 'W': (246,242,255), 'P': (254,190,255), 'L': (150,160,240),
       'D': (82,154,255), 'd': (90,120,230), 'K': (255,238,255), 'O': (250,248,255)}
CX, CY = 256, 268
def tri(px, py):
    # rounded triangle: top (256,78), bottom-left (82,392), bottom-right (430,392); round by inset + distance
    A, Bv, Cv = (256, 96), (100, 380), (412, 380)
    def side(p, a, b): return (b[0]-a[0])*(p[1]-a[1]) - (b[1]-a[1])*(p[0]-a[0])
    def dist_seg(p, a, b):
        ax, ay = a; bx, by = b; t = max(0, min(1, ((p[0]-ax)*(bx-ax)+(p[1]-ay)*(by-ay))/((bx-ax)**2+(by-ay)**2)))
        return math.hypot(p[0]-ax-t*(bx-ax), p[1]-ay-t*(by-ay))
    p = (px, py)
    inside = side(p, A, Bv) <= 0 and side(p, Bv, Cv) <= 0 and side(p, Cv, A) <= 0
    if inside: return True
    return min(dist_seg(p, A, Bv), dist_seg(p, Bv, Cv), dist_seg(p, Cv, A)) < 18
def hexin(px, py, r=88):
    dx, dy = abs(px-CX), abs(py-CY)
    w = r*math.cos(math.pi/6)
    return dx <= w and dy <= r - dx*math.tan(math.pi/6)
def ang(px, py): return math.degrees(math.atan2(py-CY, px-CX))
def letter(px, py, v):
    L = '.'
    if tri(px, py): L = 'N'
    r = math.hypot(px-CX, py-CY)
    if r <= 146: L = 'G'
    if 96 < r <= 146:
        a = ang(px, py)
        if -62 <= a <= 0 or 118 <= a <= 180: L = 'B'
    if r <= 96: L = 'W'
    if hexin(px, py, v.get('hex', 88)):
        L = 'P'
        if py > CY + 10 and abs(px-CX) > 30: L = 'L'
        if py < CY + 40 and math.hypot(px-CX, py-(CY+40)) < v.get('dome', 46):
            L = 'D' if px < CX + 14 else 'd'
        if py > CY + 46: L = 'K'
    for nx in (134, 378):
        rr = math.hypot(px-nx, py-CY)
        if rr <= 28: L = 'B'
        if rr <= v.get('node', 16): L = 'C'
    return L
def raster(v, n=16, cell=24, x0=64, y0=64):
    g = [['.']*n for _ in range(n)]
    for j in range(n):
        for i in range(n):
            cnt = {}
            for sy in range(8):
                for sx in range(8):
                    L = letter(x0 + (i + (sx+.5)/8)*cell, y0 + (j + (sy+.5)/8)*cell, v)
                    cnt[L] = cnt.get(L, 0) + 1
            g[j][i] = max(cnt, key=cnt.get)
    return g
def frame(g):
    n = len(g); out = [r[:] for r in g]
    for j in range(n):
        for i in range(n):
            if g[j][i] == '.':
                if any(0 <= j+dj < n and 0 <= i+di < n and g[j+dj][i+di] != '.' for dj, di in ((0,1),(0,-1),(1,0),(-1,0))):
                    out[j][i] = 'O'
    return out
def to_img(g):
    n = len(g); im = Image.new('RGBA', (n, n), (0,0,0,0))
    for j in range(n):
        for i in range(n):
            c = PAL[g[j][i]]
            if c: im.putpixel((i, j), c + (255,))
    return im
if __name__ == '__main__':
    V = {'v1': {}}
    for k, v in V.items():
        g = frame(raster(v))
        print(k); print('\n'.join(''.join(r) for r in g))
        to_img(g).save(f'{S}/{k}.png')
def sheet(imgs, labels, out):
    from PIL import ImageFont
    F = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 22)
    ref = Image.open('C:/Users/hoeyl/Documents/Minecraft Modding/slime_rancher_in_minecraft/sr2_resource/Assets/UI/Textures/iconGadget/iconGadgetTeleportGreyLabyrinth.png').convert('RGBA').crop((40,40,472,472)).resize((320,320), Image.LANCZOS)
    W = 50 + 350 + len(imgs)*(350 + 230)
    sh = Image.new('RGBA', (W, 420), (34,34,42,255)); d = ImageDraw.Draw(sh)
    d.text((30, 14), 'SR2 iconGadgetTeleportGreyLabyrinth', font=F, fill=(255,225,150))
    sh.alpha_composite(ref, (30, 60)); x = 420
    for im, lab in zip(imgs, labels):
        d.text((x, 14), lab + ' ×20', font=F, fill=(170,230,255))
        sh.alpha_composite(im.resize((320,320), Image.NEAREST), (x, 60)); x += 350
        d.text((x, 14), '×4 / ×2 / ×1', font=F, fill=(220,220,220))
        bg = Image.new('RGBA', (200, 300), (139,139,139,255)); bd = ImageDraw.Draw(bg)
        for k, (sz, yy) in enumerate(((64, 10), (32, 100), (16, 160))):
            bd.rectangle([20, yy, 20+sz+3, yy+sz+3], fill=(55,55,55,255)); bg.alpha_composite(im.resize((sz, sz), Image.NEAREST), (22, yy+2))
        bg.alpha_composite(im.resize((64,64), Image.NEAREST), (110, 10))
        sh.alpha_composite(bg, (x, 60)); x += 230
    sh.convert('RGB').save(out)
