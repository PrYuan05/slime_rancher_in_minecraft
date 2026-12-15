"""SR2 風格表情離線設計稿（凹進去的嘴、淡舌頭、珠子眼）。python -I design_faces.py <out.jpg> [sr2_raw_dir]"""
import math, sys, os
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageChops

SS = 4; CELL = 170
MOUTH_DEEP = (0x4A, 0x04, 0x0C)    # 上緣內陰影
MOUTH_IN = (0x6E, 0x08, 0x12)      # 嘴內
MOUTH_WALL = (0xB4, 0x22, 0x36)    # 下緣內壁（看得到凹進去的那一圈）
TONGUE = (0x88, 0x12, 0x1E)        # 舌頭：只比嘴內亮一點
EYE = (0x3A, 0x18, 0x10); EYE_HI = (0x7A, 0x3A, 0x24)
LINE = (0x5A, 0x08, 0x14)          # 閉嘴線
BLUSH = (0xF0, 0x30, 0x48)

def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def body(c, sp):
    w = CELL * SS; im = Image.new('RGB', (w, w), (52, 52, 60)); d = ImageDraw.Draw(im)
    top, bot = sp['top'], sp['bot']
    mask = Image.new('L', (w, w), 0); ImageDraw.Draw(mask).rounded_rectangle((14*SS, 22*SS, w-14*SS, w-10*SS), radius=46*SS, fill=255)
    grad = Image.new('RGB', (w, w))
    gd = ImageDraw.Draw(grad)
    for y in range(w): gd.line((0, y, w, y), fill=lerp(top, bot, y / w))
    im.paste(grad, (0, 0), mask)
    hl = Image.new('L', (w, w), 0); ImageDraw.Draw(hl).ellipse((60*SS, 34*SS, 100*SS, 56*SS), fill=120)
    im.paste((255, 255, 255), (0, 0), hl.filter(ImageFilter.GaussianBlur(6*SS)))
    return im, mask

def poly_mouth(pts):
    return [(x*SS, y*SS) for x, y in pts]

def recessed_mouth(im, shape_pts, tongue=True):
    """凹進去的嘴：形狀 → 填嘴內 → 上緣暗 → 下緣內壁淺紅新月 → 淡舌頭"""
    w = im.size[0]
    m = Image.new('L', im.size, 0); ImageDraw.Draw(m).polygon(poly_mouth(shape_pts), fill=255)
    # 內壁：形狀往上移一點後相減 → 下緣新月
    up = ImageChops.offset(m, -int(1.5*SS), -int(4.5*SS))
    wall = ImageChops.subtract(m, up)
    inner = ImageChops.multiply(m, up.point(lambda v: v))
    im.paste(MOUTH_WALL, (0, 0), m)
    im.paste(MOUTH_IN, (0, 0), inner)
    # 上緣陰影：嘴內上方 35%
    ys = [p[1] for p in shape_pts]; y0, y1 = min(ys), max(ys)
    sh = Image.new('L', im.size, 0); sd = ImageDraw.Draw(sh)
    for y in range(int(y0*SS), int((y0 + (y1-y0)*0.45)*SS)):
        sd.line((0, y, w, y), fill=int(200 * (1 - (y/SS - y0) / ((y1-y0)*0.45))))
    im.paste(MOUTH_DEEP, (0, 0), ImageChops.multiply(sh, inner))
    if tongue and (y1 - y0) > 6:
        cx = sum(p[0] for p in shape_pts) / len(shape_pts)
        t = Image.new('L', im.size, 0)
        ImageDraw.Draw(t).ellipse(((cx-(y1-y0)*0.55)*SS, (y1-(y1-y0)*0.45)*SS, (cx+(y1-y0)*0.55)*SS, (y1+(y1-y0)*0.1)*SS), fill=170)
        im.paste(TONGUE, (0, 0), ImageChops.multiply(t.filter(ImageFilter.GaussianBlur(3*SS)), up))

def bead_eye(d, x, y, r, col=EYE, hi=True, big=False):
    d.ellipse(((x-r)*SS, (y-r*1.15)*SS, (x+r)*SS, (y+r*1.15)*SS), fill=col)
    d.ellipse(((x-r*0.6)*SS, (y-r*0.9)*SS, (x+r*0.3)*SS, (y-r*0.1)*SS), fill=lerp(col, (255, 255, 255), 0.18))
    if hi:
        hr = r * (0.42 if big else 0.3)
        d.ellipse(((x+r*0.15)*SS, (y-r*0.75)*SS, (x+r*0.15+hr*2)*SS, (y-r*0.75+hr*2)*SS), fill=(255, 250, 245))

def arc(d, cx, cy, w, h, col, lw, up=True):
    pts = []
    for i in range(21):
        t = i / 20; x = cx - w/2 + w*t; y = cy + (-1 if up else 1) * h * math.sin(math.pi * t)
        pts.append((x*SS, y*SS))
    d.line(pts, fill=col, width=int(lw*SS), joint='curve')
    for p in (pts[0], pts[-1]): d.ellipse((p[0]-lw*SS/2, p[1]-lw*SS/2, p[0]+lw*SS/2, p[1]+lw*SS/2), fill=col)

def blob(cx, cy, rx, ry, n=40, top_dip=0.0, wob=0.0, ph=0.0):
    pts = []
    for i in range(n):
        a = 2*math.pi*i/n; x = math.cos(a); y = math.sin(a)
        r = 1 + wob*math.sin(3*a+ph)
        yy = y*ry*r
        if y < 0: yy = y*ry*r*(1 - top_dip*(1-abs(x))**2)   # 上緣中間往下凹（SR2 大張嘴的上唇）
        pts.append((cx + x*rx*r, cy + yy))
    return pts

def face(im, ex, sp):
    d = ImageDraw.Draw(im); C = CELL/2
    ey = 80; gap = 40; er = 5.6
    eyecol = sp.get('eye', EYE)
    cat = sp.get('cat', False)
    def eyes(kind='dot', big=False):
        for s in (-1, 1):
            x = C + s*gap
            if kind == 'dot': bead_eye(d, x, ey, er*(1.15 if big else 1), eyecol, True, big)
            elif kind == 'closed': arc(d, x, ey+2, 16, 5, eyecol, 3.2, up=True)
            elif kind == 'sleep': arc(d, x, ey, 16, 4, eyecol, 3.0, up=False)
            elif kind == 'angry':   # SR2：斜的短眉眼，沒有眼珠；左眼左高右低（\），右眼右高左低（/）
                d.line(((x + s*8)*SS, (ey-6)*SS, (x - s*7)*SS, (ey+2)*SS), fill=eyecol, width=int(3.6*SS))
                for (px, py) in ((x + s*8, ey-6), (x - s*7, ey+2)):
                    d.ellipse(((px-1.8)*SS, (py-1.8)*SS, (px+1.8)*SS, (py+1.8)*SS), fill=eyecol)
            elif kind == 'feral':   # 眼睛本身就是被斜眼瞼切掉上半的半月形（外眼角高、內眼角低），一圈圈往內亮
                def lid(xx, off): return ey - 2 + off - 0.55 * s * (xx - x)
                rings = [((40, 6, 14), 0, 0, 10.5, 8.5, -1.5), ((200, 30, 60), -s*0.6, 1.2, 8.2, 6.4, 0.4),
                         ((255, 150, 175), -s*1.0, 2.0, 6.0, 4.6, 1.6), ((236, 40, 72), -s*1.2, 2.6, 4.4, 3.4, 2.4),
                         ((255, 238, 242), -s*1.4, 3.2, 2.6, 2.0, 3.2)]
                for col, dx, dy, rx, ry, off in rings:
                    pts = []
                    for i in range(48):
                        a = 2*math.pi*i/48; px = x + dx + rx*math.cos(a); py = ey + dy + ry*math.sin(a)
                        pts.append((px*SS, max(py, lid(px, off))*SS))
                    d.polygon(pts, fill=col)
    def smile(w=26, h=6, y=102):
        if cat:   # Tabby：紅色 ω 貓嘴
            arc(d, C-7, y-1, 14, h*0.9, sp['line'], 3.0, up=False); arc(d, C+7, y-1, 14, h*0.9, sp['line'], 3.0, up=False)
        else: arc(d, C, y, w, h, sp['line'], 3.0, up=False)
    if sp.get('nomouth'):   # Puddle、Fire：SR2 所有表情都沒有嘴，只靠眼睛（和害羞的腮紅）
        er_save = er
        if ex in ('NEUTRAL',): eyes()
        elif ex in ('HAPPY', 'FEEDING'): eyes('closed')
        elif ex == 'EXCITED': eyes(big=True)
        elif ex == 'HUNGRY':   # SR2 Starving：一眼瞇、一眼閉
            bead_eye(d, C - gap, ey, er, eyecol, True); arc(d, C + gap, ey, 14, 3, eyecol, 3.0, up=True)
        elif ex == 'SURPRISED':
            for sx in (-1, 1):
                x = C + sx*gap; d.ellipse(((x-7)*SS, (ey-8)*SS, (x+7)*SS, (ey+8)*SS), fill=(250, 245, 240)); bead_eye(d, x, ey, 4.6, eyecol, True)
        elif ex == 'SHY':
            st = Image.new('L', im.size, 0); sd = ImageDraw.Draw(st)
            for k in range(5):
                x = C - 20 + k*8.5; sd.line(((x)*SS, (ey+12)*SS, (x+8)*SS, (ey-4)*SS), fill=200, width=int(3.6*SS))
            im.paste(BLUSH, (0, 0), st.filter(ImageFilter.GaussianBlur(2.2*SS))); d = ImageDraw.Draw(im); eyes()
        elif ex == 'AGITATED': eyes('angry')
        elif ex == 'SLEEPING': eyes('sleep')
        elif ex == 'FERAL':
            sh = Image.new('L', im.size, 0); ImageDraw.Draw(sh).ellipse(((C-56)*SS, (ey-18)*SS, (C+56)*SS, (ey+30)*SS), fill=150)
            im.paste((0x2A, 0x06, 0x10), (0, 0), sh.filter(ImageFilter.GaussianBlur(9*SS))); d = ImageDraw.Draw(im); eyes('feral')
        return
    if ex == 'NEUTRAL': eyes(); smile()
    elif ex == 'HAPPY': eyes('closed'); recessed_mouth(im, blob(C, 103, 14, 9, top_dip=0.5)); d = ImageDraw.Draw(im)
    elif ex == 'EXCITED': eyes(); recessed_mouth(im, blob(C, 107, 30, 17, top_dip=0.45))
    elif ex == 'HUNGRY':
        eyes(big=True)
        # SR2 Hungry：歪扭的一團小嘴，上緣起伏、左邊比較寬，中間偏右垂下一滴（口水連在嘴上）
        HUNG = [(-19, -3), (-17, -9), (-11, -12), (-5, -11), (-1, -9), (3, -11), (9, -12), (15, -10), (19, -5), (19, 1), (16, 5),
                (12, 6), (9, 8), (8, 13), (7, 17), (5, 19), (3, 17), (2.5, 12), (1, 8), (-4, 8), (-11, 7), (-17, 4)]
        recessed_mouth(im, [(C + dx, 101 + dy) for dx, dy in HUNG], tongue=False); d = ImageDraw.Draw(im)
    elif ex == 'FEEDING': eyes('closed'); recessed_mouth(im, blob(C, 107, 29, 18, top_dip=0.4))
    elif ex == 'SURPRISED': eyes(big=True); recessed_mouth(im, blob(C, 110, 9.5, 17))
    elif ex == 'SHY':
        st = Image.new('L', im.size, 0); sd = ImageDraw.Draw(st)
        for k in range(5):   # 只有中間一條：兩眼之間、嘴巴上方的斜線腮紅
            x = C - 20 + k*8.5
            sd.line(((x)*SS, (ey+12)*SS, (x+8)*SS, (ey-4)*SS), fill=200, width=int(3.6*SS))
        im.paste(BLUSH, (0, 0), st.filter(ImageFilter.GaussianBlur(2.2*SS))); d = ImageDraw.Draw(im)
        eyes(); recessed_mouth(im, blob(C, 108, 8.5, 15))
    elif ex == 'AGITATED':
        eyes('angry')
        if cat:   # 貓嘴生氣：倒過來的 w
            arc(d, C-6, 104, 12, 4, sp['line'], 3.0, up=True); arc(d, C+6, 104, 12, 4, sp['line'], 3.0, up=True)
        else: arc(d, C, 104, 22, 3, sp['line'], 3.0, up=True)
    elif ex == 'SLEEPING':
        eyes('sleep')
        if cat: smile(w=0, h=3.5, y=102)
        else: arc(d, C, 103, 10, 2, sp['line'], 2.6, up=False)
    elif ex == 'FERAL':
        sh = Image.new('L', im.size, 0); ImageDraw.Draw(sh).ellipse(((C-56)*SS, (ey-18)*SS, (C+56)*SS, (ey+36)*SS), fill=150)
        im.paste((0x2A, 0x06, 0x10), (0, 0), sh.filter(ImageFilter.GaussianBlur(9*SS))); d = ImageDraw.Draw(im)
        eyes('feral'); arc(d, C, 106, 22, 3, sp['line'], 3.0, up=True)

SPECIES = {
    'Pink':   dict(top=(0xFF, 0x6E, 0x9E), bot=(0xC8, 0x1E, 0x5A), line=LINE),
    'Tabby':  dict(top=(0xC8, 0xC2, 0xB6), bot=(0x86, 0x80, 0x76), line=(0xB4, 0x14, 0x24), cat=True),
    'Hunter': dict(top=(0x8A, 0x52, 0x48), bot=(0x4A, 0x22, 0x20), line=(0xC8, 0x18, 0x28), eye=(0xF2, 0xD8, 0x30), cat=True),
    'Cotton': dict(top=(0xF8, 0xEC, 0xD0), bot=(0xD8, 0xBC, 0x8C), line=(0xB4, 0x14, 0x24), cat=True),
    'Lucky':  dict(top=(0xF2, 0xF2, 0xEE), bot=(0xB8, 0xBC, 0xC0), line=(0xB4, 0x14, 0x24), cat=True),
    'Rock':   dict(top=(0x3A, 0xA8, 0xEE), bot=(0x10, 0x4A, 0xB0), line=LINE),
    'Mosaic': dict(top=(0x7A, 0xC8, 0x58), bot=(0xF4, 0x9A, 0x48), line=LINE),
    'Puddle': dict(top=(0x5C, 0xC8, 0xF0), bot=(0x1C, 0x7C, 0xC8), line=LINE, nomouth=True),
    'Fire':   dict(top=(0xFF, 0x9A, 0x38), bot=(0xC8, 0x34, 0x10), line=LINE, eye=(0x2A, 0x0A, 0x06), nomouth=True),
}
EXS = [('NEUTRAL', '平常'), ('HAPPY', '開心'), ('EXCITED', '興奮'), ('HUNGRY', '餓'), ('FEEDING', '進食'),
       ('SURPRISED', '驚訝'), ('SHY', '害羞'), ('AGITATED', '生氣'), ('SLEEPING', '睡覺'), ('FERAL', '野化')]
SR2 = {'NEUTRAL': 'Happy', 'EXCITED': 'Elated', 'HUNGRY': 'Hungry', 'FEEDING': 'ChompOpen', 'SURPRISED': 'Awe',
       'SHY': 'Blush', 'AGITATED': 'Angry', 'FERAL': 'Feral'}

def main(out, raw=None):
    fb = ImageFont.truetype('C:/Windows/Fonts/msjhbd.ttc', 22); f = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 16)
    LW = 110; rows = [('SR2 Pink', None)] + [(k, v) for k, v in SPECIES.items()]
    W = Image.new('RGB', (LW + len(EXS)*CELL, 36 + len(rows)*CELL), (30, 30, 36)); dd = ImageDraw.Draw(W)
    for j, (k, zh) in enumerate(EXS): dd.text((LW + j*CELL + 60, 6), zh, font=fb, fill=(255, 230, 140))
    for i, (name, sp) in enumerate(rows):
        y = 36 + i*CELL; dd.text((8, y + 70), name, font=fb if sp else f, fill=(255, 255, 255) if sp else (140, 200, 255))
        for j, (k, zh) in enumerate(EXS):
            if sp is None:
                p = raw and os.path.join(raw, f'PINK_SLIME-{SR2.get(k, "")}_.img')
                if p and k in SR2 and os.path.exists(p):
                    im = Image.open(p).convert('RGBA').resize((CELL, CELL)); bg = Image.new('RGBA', (CELL, CELL), (52, 52, 60, 255)); bg.alpha_composite(im)
                    W.paste(bg.convert('RGB'), (LW + j*CELL, y))
                else: dd.text((LW + j*CELL + 72, y + 70), '無', font=fb, fill=(110, 110, 120))
                continue
            im, mask = body(CELL, sp); face(im, k, sp)
            W.paste(im.resize((CELL, CELL), Image.LANCZOS), (LW + j*CELL, y))
    # 放大：Pink 興奮／驚訝／餓 和 SR2 並排，看嘴巴凹進去的深度
    Z = 290; zs = [('HUNGRY', 'Hungry'), ('SHY', 'Blush'), ('FERAL', 'Feral')]
    ZW = Image.new('RGB', (W.width, 50 + Z), (30, 30, 36)); zd = ImageDraw.Draw(ZW)
    zd.text((10, 10), '放大（左 SR2、右設計稿）：這次改的餓、害羞、野化', font=f, fill=(255, 230, 140))
    for i, (k, m) in enumerate(zs):
        x0 = 10 + i * (2 * Z // 1 + 20) // 1 * 0 + i * (W.width // 3)
        p = raw and os.path.join(raw, f'PINK_SLIME-{m}_.img')
        if p and os.path.exists(p):
            im = Image.open(p).convert('RGBA').crop((96, 150, 416, 470)).resize((Z, Z)); bg = Image.new('RGBA', (Z, Z), (52, 52, 60, 255)); bg.alpha_composite(im)
            ZW.paste(bg.convert('RGB'), (x0, 44))
        im, _ = body(CELL, SPECIES['Pink']); face(im, k, SPECIES['Pink'])
        ZW.paste(im.crop((20 * SS, 40 * SS, 150 * SS, 170 * SS)).resize((Z, Z), Image.LANCZOS), (x0 + Z + 8, 44))
    OUT = Image.new('RGB', (W.width, W.height + ZW.height)); OUT.paste(W, (0, 0)); OUT.paste(ZW, (0, W.height))
    OUT.save(out, quality=88)

if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
