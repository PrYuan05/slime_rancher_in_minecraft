"""琪琪對話視窗的像素立繪：身體幾款、臉的零件分層，全部排在一張 512x512 的貼圖。1 格貼圖 = 1 格介面像素。

使用者 2026-12-27 看過樣本（圖 80）說「照這樣做」。輪廓和配色由 SR2 的立繪縮成大像素、收進固定色盤（每格取最多的那個顏色，不混色）；
眼鏡、眼睛、眉毛、嘴巴是逐格畫的。托下巴照錄影 3:12 的位置擺：手肘在下、前臂往上、拳頭靠下巴。

兩種尺寸，都直接從 SR2 的圖取樣、臉各自逐格畫，不是互相縮放。大的是使用者 12-27 看過圖 81 說「人再大一點」後加的；視窗太窄時用小的。
貼圖排法（GigiLook 用同一組數字）：
            身體（一排四個）   臉的零件   貼圖            正面的頭那一列，側一點的頭在下一列
  小        118x186            32x24      512x512         y 372
  大        164x258            44x32      1024x1024       y 516
  身體順序：calm wave0 wave1 wave2 / think fix think 的手 fix 的手。手畫在臉的前面。臉的零件左到右：眼 5、眉 4、嘴 5。

python -X utf8 docs/art_spec_v7/ui/paint_gigi_portrait.py [預覽圖的開頭]     需要主 checkout 的 sr2_resource/
"""
import glob
import json
import math
import pathlib
import sys

import numpy as np
from PIL import Image

HERE = pathlib.Path(__file__).resolve()
OUT = HERE.parents[3] / "src/main/resources/assets/mcslime/textures/gui"
SR2 = next(p / "sr2_resource/Assets" for p in HERE.parents if (p / "sr2_resource/Assets/Texture2D").is_dir())
T, D = f"{SR2.as_posix()}/Texture2D/", f"{SR2.as_posix()}/UI/Textures/dialogue/portraits/SR2/Gigi/"

EYES, BROWS, MOUTHS = ("open", "side", "wide", "shut", "happy"), ("calm", "up", "think", "glad"), ("line", "talk", "o", "slant", "grin")
BODIES, FRONT = ("calm", "wave0", "wave1", "wave2", "think", "fix"), ("calm", "think")
HAZE = (28, 120, 34)   # 投影的綠光，從腰往下越來越濃

A=Image.open(D+'gigi_portrait.png').convert('RGBA')
def spr(n):
    r=json.load(open(D+n+'.json'))['m_Rect']; X,Y,W,H=r['m_X'],r['m_Y'],r['m_Width'],r['m_Height']
    return A.crop((round(X),round(A.height-Y-H),round(X+W),round(A.height-Y)))
neutral=Image.open(T+'GigiNeutral_Loop_0000.png').convert('RGBA')
wl=sorted(glob.glob(T + 'GigiWave_Loop*.png')); wave=[Image.open(wl[i]).convert('RGBA').crop((256,0,768,1024)) for i in (0,len(wl)//4,len(wl)//2)]


# 彎起來的手臂：揮手的上臂，前臂往內轉，換一隻手
def bent(hand,ang,hang,off,flip=False,hs=.8,shift=(0,0)):
    im=wave[0].copy(); a=np.array(im); yy,xx=np.mgrid[0:1024,0:512]
    cut=(xx>366)&(yy<400-(xx-366)*.12)
    fore=a.copy(); fore[~((xx>385)&(yy>326)&(yy<425))]=0; a[cut]=0
    im=Image.fromarray(a); el=(418,408)
    f=Image.fromarray(fore).rotate(ang,Image.BICUBIC,center=el); 
    h=spr(hand); h=h.resize((int(h.width*hs),int(h.height*hs)),Image.LANCZOS)
    if flip: h=h.transpose(Image.FLIP_LEFT_RIGHT)
    h=h.rotate(hang,Image.BICUBIC,expand=True)
    L=95; t=math.radians(90+ang); w=(el[0]+L*math.cos(t)+off[0],el[1]-L*math.sin(t)+off[1])
    im.alpha_composite(f); im.alpha_composite(h,(int(w[0]-h.width/2),int(w[1]-h.height/2))); return im


def put(im, name, turn, middle, size=.70):
    """把一個 SR2 零件轉好放上去，中心在 middle。"""
    h = spr(name)
    h = h.resize((round(h.width * size), round(h.height * size)), Image.LANCZOS).rotate(turn, Image.BICUBIC, expand=True)
    im.alpha_composite(h, (round(middle[0] - h.width / 2), round(middle[1] - h.height / 2)))


def without_the_arm():
    """平常的站姿，拿掉垂下的手臂和領巾的結（托下巴時都被手擋住）。"""
    a = np.array(neutral)
    yy, xx = np.mgrid[0:1024, 0:512]
    edge = np.interp(yy, [293, 340, 365, 395, 420, 480, 495, 560], [336, 346, 354, 354, 340, 344, 356, 362])   # 手臂和身體的交界
    a[(yy > 293) & (yy < 620) & (xx > edge)] = 0
    return Image.fromarray(a)


bare = without_the_arm()
thinking = bare.copy()
put(thinking, 'forearmR2', 202, (371, 404))
put(thinking, 'handR6', 205, (334, 316))


src={'calm':neutral,'wave0':wave[0],'wave1':wave[1],'wave2':wave[2],'think':thinking,'fix':bent('handR3',24,190,(-20,-38))}
flat=Image.new('RGB',(512*len(src),1024)); 
for i,v in enumerate(src.values()): flat.paste(v.convert('RGB'),(512*i,0),v)
pal=flat.quantize(44,Image.MEDIANCUT,dither=Image.NONE)
_e=[(176,98,64),(150,80,54),(204,132,102),(255,246,130),(178,140,240),(120,214,150)]
_l=pal.getpalette()[:44*3]+[c for e in _e for c in e]; pal=Image.new('P',(1,1)); pal.putpalette(_l+_l[:3]*(256-50)); P=np.array(_l).reshape(-1,3); P=np.vstack([P,np.repeat(P[:1],206,0)])
OX, OY = 40, 28   # 原圖的左上角


class Size:
    """一種尺寸：原圖 1 格變成 k 格。"""
    def __init__(self, name, k, w, h, face, haze, picture, corner):
        self.name, self.k, self.w, self.h, self.face, self.haze, self.picture, self.corner = name, k, w, h, face, haze, picture, corner
        self.px = {key: self.cells(im) for key, im in src.items()}

    def cells(self, im):
        """縮成大像素：每格取最多的那個顏色。"""
        q=np.array(im.convert('RGB').quantize(palette=pal,dither=Image.NONE)); al=np.array(im)[...,3]; out=np.zeros((self.h,self.w,4),np.uint8)
        for y in range(self.h):
            for x in range(self.w):
                x0,x1=int(OX+x/self.k),int(OX+(x+1)/self.k); y0,y1=int(OY+y/self.k),int(OY+(y+1)/self.k)
                a=al[y0:y1,x0:x1]
                if a.size and (a>128).mean()>.5: out[y,x,:3]=P[np.bincount(q[y0:y1,x0:x1][a>128]).argmax()]; out[y,x,3]=255
        return out

    def at(self, x, y): return round((x-OX)*self.k-.5),round((y-OY)*self.k-.5)

    def anchors(self, key):
        """左眼鏡、右眼鏡、嘴的中心。"""
        return [self.at(*q) for q in (((243, 239), (307, 239), (272, 271)) if key in FRONT else ((234, 245), (299, 239), (268, 275)))]

    def place(self, key):
        """臉的零件那一小塊放在身體的哪裡。"""
        (x, y), _, _ = self.anchors(key)
        return x - self.corner[0], y - self.corner[1]


INK=(20,26,36); SKIN=(196,130,103); SHADE=(168,96,70); BROW=(84,24,58); WHITE=(250,246,240); TAPE=(214,200,186); LIP=(140,66,48)
RING=[(-2,-5),(-1,-5),(0,-5),(1,-5),(2,-5),(3,-4),(4,-3),(5,-2),(5,-1),(5,0),(5,1),(5,2),(4,3),(3,4),(2,5),(1,5),(0,5),(-1,5),(-2,5),(-3,4),(-4,3),(-5,2),(-5,1),(-5,0),(-5,-1),(-5,-2),(-4,-3),(-3,-4)]


def small_face(size, key, eyes=None, brow=None, mouth=None):
    """一個身體加上臉。沒給的零件留空皮膚，眼鏡一定有。"""
    a=size.px[key].copy()
    gl, gr, mo = size.anchors(key)
    def p(x,y,c):
        if 0<=x<size.w and 0<=y<size.h and a[y,x,3]: a[y,x]=(*c,255)
    # old glasses and features away: dark cells take their neighbour's colour
    dark=lambda c:int(c[0])<45 and int(c[1])<50 and int(c[2])<60
    for _ in range(4):
        b=a.copy()
        for y in range(gl[1]-9,gl[1]+9):
            for x in range(gl[0]-10,gr[0]+11):
                if a[y,x,3] and dark(a[y,x]):
                    for dx,dy in ((-1,0),(1,0),(0,-1),(0,1)):
                        c=a[y+dy,x+dx]
                        if c[3] and not dark(c): b[y,x]=c; break
        a=b
    for (cx,cy),s in ((gl,-1),(gr,1)):
        for dy in range(-4,5):
            for dx in range(-4,5):
                if dx*dx+dy*dy<=20: p(cx+dx,cy+dy,SKIN)
    for y in range(mo[1]-1,mo[1]+3):
        for x in range(mo[0]-7,mo[0]+7): 
            if a[y,x,3] and int(a[y,x,0])>110: p(x,y,SKIN)
    for (cx,cy),s in ((gl,-1),(gr,1)):
        if eyes in('open','side','wide'):
            o={'open':0,'side':1,'wide':0}[eyes]; t=-2 if eyes=='wide' else -1
            for dy in range(t,3):
                for dx in (0,1,2) if s<0 else (-2,-1,0): p(cx+dx+o,cy+dy,INK)
            p(cx+(0 if s<0 else -2)+o,cy+t,WHITE)
            if eyes=='wide': p(cx+(1 if s<0 else -1),cy+t,WHITE)
        elif eyes=='shut':
            for dx in range(-2,3): p(cx+dx,cy+1,INK)
        elif eyes=='happy':
            for dx,dy in ((-2,1),(-1,0),(0,-1),(1,0),(2,1)): p(cx+dx,cy+dy,INK)
        b={None:(), 'calm':(-4,-4,-3,-3) if s<0 else (-3,-3,-4,-4),'up':(-6,-7,-7,-6),'think':(-4,-4,-3,-2) if s<0 else (-6,-7,-7,-6),'glad':(-5,-6,-6,-5)}[brow]
        for i,dy in enumerate(b):
            for k in (0,1) if dy<-4 else (0,1): p(cx-1+i-(1 if s>0 else 0),cy+dy+k,BROW)
        for dx,dy in RING: p(cx+dx,cy+dy,INK)
        for i in (6,7): p(cx+s*i,cy-1,INK)
    m=(gl[1]+gr[1])//2
    for x in range(gl[0]+6,gr[0]-5):
        for y in (m-1,m): p(x,y,TAPE)
    for x,y in ((gl[0]+6,m),(gr[0]-6,m-1)): p(x,y,SHADE)
    nx=(gl[0]+gr[0])//2+1
    for x,y in ((nx-1,m+4),(nx,m+5),(nx+1,m+5)): p(x,y,SHADE)
    for q in ((-3,-2),(-2,-3)): p(gl[0]+q[0],gl[1]+q[1],(196,140,250))
    X,Y=mo
    if mouth=='line':
        for x in range(-3,3): p(X+x,Y,LIP)
        p(X+3,Y-1,LIP); p(X-4,Y-1,LIP)
    elif mouth=='o':
        for y in range(-1,3):
            for x in range(-1,2): p(X+x,Y+y,INK)
        p(X,Y+2,LIP)
    elif mouth=='talk':
        for x in range(-3,4): p(X+x,Y-1,LIP); 
        for x in range(-2,3): p(X+x,Y,WHITE); p(X+x,Y+1,INK if abs(x)<2 else LIP)
    elif mouth=='slant':
        for x in range(-3,4): p(X+x,Y+(1 if x<-1 else 0),LIP)
    elif mouth=='grin':
        for x in range(-5,6): p(X+x,Y-1,LIP)
        for x in range(-4,5): p(X+x,Y,WHITE)
        for x in range(-3,4): p(X+x,Y+1,WHITE)
        for x in range(-2,3): p(X+x,Y+2,LIP)
    return Image.fromarray(a)


# ---- 大尺寸的臉。每張小圖一個字一格，左上角是 (dx, dy)，對著眼鏡的中心（嘴對著嘴的中心）。
#      # 深色  W 白  B 眉毛  L 唇線  P 舌頭  . 不動
CIRCLE = [(x, y) for x in range(-7, 8) for y in range(-7, 8) if (abs(x), abs(y)) in {(0, 7), (1, 7), (2, 7), (3, 6), (4, 6), (5, 5), (6, 4), (6, 3), (7, 2), (7, 1), (7, 0)}]
OPEN, WIDE = (".###.", "#WW##", "#WW##", ".####", "..##."), (".###.", "#WW##", "#WW##", "#####", "###W#", ".###.")
LARGE_EYES = {   # 左眼、右眼：左上角和小圖
    "open": ((-1, -2, OPEN), (-4, -2, OPEN)), "side": ((1, -2, OPEN), (-2, -2, OPEN)), "wide": ((-1, -3, WIDE), (-4, -3, WIDE)),
    "shut": ((-2, 0, ("#.....#", ".#####.")), (-5, 0, ("#.....#", ".#####."))),
    "happy": ((-2, -2, ("..###..", ".##.##.", "##...##", "#.....#")), (-5, -2, ("..###..", ".##.##.", "##...##", "#.....#")))}
LARGE_BROWS = {   # 左眉的左上角和小圖；右眉照著翻過來。想事情時一高一低，右眉另外畫
    "calm": (-7, ("....BBB.", "..BBBBBB", ".BBBBBBB", ".....BB."), None),
    "up": (-10, ("..BBBB..", ".BBBBBB.", "BBB..BBB"), None),
    "think": (-6, ("BB......", "BBBBB...", ".BBBBBBB", "....BBBB"), (-10, (".BBBBB..", "BBBBBBB.", "BB...BBB"))),
    "glad": (-9, ("..BBBB..", ".BBBBBB.", "BBB...BB"), None)}
LARGE_MOUTHS = {
    "line": (-5, -1, ("L........L", ".LLLLLLLL.")),
    "talk": (-4, -1, ("LLLLLLLLL", ".WWWWWWW.", ".#######.", "..#PPP#..", "...LLL...")),
    "o": (-2, -2, (".##.", "####", "####", "#PP#", ".LL.")),
    "slant": (-5, -1, ("........LL", "....LLLL..", "LLLL......")),
    "grin": (-6, -2, ("L...........L", ".LLLLLLLLLLL.", ".WWWWWWWWWWW.", "..WWWWWWWWW..", "...WWWWWWW...", "....LLLLL...."))}
LETTER = {"#": INK, "W": WHITE, "B": BROW, "L": LIP, "P": (196, 92, 88), "T": TAPE, "D": (170, 156, 154), "S": SHADE}
TAPED = ("DTTTDT", "TDTDTT", "TTDTTT", "TTTDTT")
NOSE = ("....S", "S...S", ".SSS.")
GLINT = [(3, -5), (2, -4), (1, -4), (0, -5), (0, -4), (-1, -4), (-2, -3), (-3, -2), (-3, -1), (-3, 0)]


def large_face(size, key, eyes=None, brow=None, mouth=None):
    """一個身體加上臉，大尺寸。"""
    a = size.px[key].copy()
    gl, gr, mo = size.anchors(key)

    def p(x, y, c):
        if 0 <= x < size.w and 0 <= y < size.h and a[y, x, 3]:
            a[y, x] = (*c, 255)

    def draw(x, y, rows):
        for j, row in enumerate(rows):
            for i, c in enumerate(row):
                if c != ".":
                    p(x + i, y + j, LETTER[c])
    dark = lambda c: int(c[0]) < 45 and int(c[1]) < 50 and int(c[2]) < 60
    hair = lambda c: int(c[0]) < 125 and int(c[1]) < 60
    for _ in range(6):   # 原圖的眼鏡和眼睛先拿掉，換成旁邊的顏色
        b = a.copy()
        for y in range(gl[1] - 11, gl[1] + 11):
            for x in range(gl[0] - 14, gr[0] + 14):
                if a[y, x, 3] and dark(a[y, x]):
                    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                        c = a[y + dy, x + dx]
                        if c[3] and not dark(c):
                            b[y, x] = c
                            break
        a = b
    for (cx, cy), s in ((gl, -1), (gr, 1)):
        for dy in range(-6, 7):
            for dx in range(-6, 7):
                if dx * dx + dy * dy <= 42 and not (s > 0 and dx > 3 and hair(a[cy + dy, cx + dx])):   # 右邊鏡片後面的那束頭髮留著
                    p(cx + dx, cy + dy, SKIN)
        for dx in (-1, 0, 1):
            p(cx + dx + (0 if s < 0 else 1), cy + 4, (184, 112, 84))
    nx, ny = size.at(275, 256) if key in FRONT else size.at(268, 259)
    for x, y, w, h in ((nx - 4, ny - 3, 9, 7), (mo[0] - 8, mo[1] - 2, 17, 6)):
        for j in range(y, y + h):
            for i in range(x, x + w):
                if a[j, i, 3] and int(a[j, i, 0]) > 110:
                    p(i, j, SKIN)
    draw(nx - 2, ny, NOSE)
    if brow:
        top, left, right = LARGE_BROWS[brow]
        draw(gl[0] - 1, gl[1] + top, left)
        top, right = right or (top, [row[::-1] for row in left])
        draw(gr[0] - 6, gr[1] + top, right)
    if eyes:
        for (cx, cy), (dx, dy, rows) in zip((gl, gr), LARGE_EYES[eyes]):
            draw(cx + dx, cy + dy, rows)
    for (cx, cy), s in ((gl, -1), (gr, 1)):
        for dx, dy in CIRCLE:
            p(cx + dx, cy + dy, INK)
        for dx in (8, 9, 10):
            for dy in (-3, -2, -1):
                p(cx + s * dx, cy + dy, INK)
    draw(gl[0] + 8, (gl[1] + gr[1]) // 2 - 2, TAPED)
    for dx, dy in GLINT:
        p(gl[0] + dx, gl[1] + dy, (190, 148, 250))
    for dx, dy in ((-4, 2), (-4, 3)):
        p(gl[0] + dx, gl[1] + dy, (232, 178, 140))
    if mouth:
        dx, dy, rows = LARGE_MOUTHS[mouth]
        draw(mo[0] + dx, mo[1] + dy, rows)
    return Image.fromarray(a)


def face(size, key, **parts):
    return (small_face if size.name == "small" else large_face)(size, key, **parts)


def only(im, base):
    """im 比 base 多出來的那些格。"""
    a, b = np.array(im), np.array(base)
    a[(a.astype(int) == b.astype(int)).all(-1)] = 0
    return Image.fromarray(a)


def hazed(size, im):
    a = np.array(im).astype(float)
    start, step = size.haze
    for y in range(start, size.h):
        t = min(.75, ((y - start) // step) * .11)
        a[y, :, :3] = a[y, :, :3] * (1 - t) + np.array(HAZE) * t
    a[a[..., 3] == 0] = 0
    return Image.fromarray(a.astype(np.uint8))


def hands(size):
    """在臉前面的手，和沒有那隻手的身體。"""
    raised = np.array(wave[0])
    yy, xx = np.mgrid[0:1024, 0:512]
    raised[(xx > 366) & (yy < 400 - (xx - 366) * .12)] = 0
    out = {}
    for key, whole, without in (('think', thinking, bare), ('fix', src['fix'], Image.fromarray(raised))):
        body = size.cells(without)
        out[key] = only(size.cells(whole), body), body
    return out


def sheet(size):
    im = Image.new("RGBA", (size.picture, size.picture))
    front = hands(size)
    for k, body in size.px.items():
        assert not body[:, -1, 3].any() and not body[:, 0, 3].any(), (size.name, k, "切到了")
    for k, (_, body) in front.items():
        size.px[k] = np.array(body)
    cells = [hazed(size, face(size, k)) for k in BODIES] + [hazed(size, Image.fromarray(np.array(front[k][0]))) for k in ('think', 'fix')]
    for i, c in enumerate(cells):
        im.paste(c, (i % 4 * size.w, i // 4 * size.h))
    fw, fh = size.face
    for row, key in enumerate(('calm', 'wave0')):
        plain, (x, y) = face(size, key), size.place(key)
        parts = [dict(eyes=e) for e in EYES] + [dict(brow=b) for b in BROWS] + [dict(mouth=m) for m in MOUTHS]
        for i, part in enumerate(parts):
            p = only(face(size, key, **part), plain)
            box = p.getbbox()
            assert box[0] >= x and box[1] >= y and box[2] <= x + fw and box[3] <= y + fh, (key, part, box, x, y)
            im.paste(p.crop((x, y, x + fw, y + fh)), (i * fw, 2 * size.h + row * fh))
    return im


def her(size, im, body, eyes, brow, mouth):
    """照遊戲的疊法從貼圖拼出一張，給預覽用。"""
    cell = lambda i: im.crop((i % 4 * size.w, i // 4 * size.h, i % 4 * size.w + size.w, i // 4 * size.h + size.h))
    fw, fh = size.face
    o = cell(BODIES.index(body))
    row = 2 * size.h + (0 if body in FRONT else fh)
    for n in (EYES.index(eyes), 5 + BROWS.index(brow), 9 + MOUTHS.index(mouth)):
        o.alpha_composite(im.crop((n * fw, row, (n + 1) * fw, row + fh)), size.place(body))
    if body in ('think', 'fix'):
        o.alpha_composite(cell(6 + ('think', 'fix').index(body)))
    return o


def main():
    looks = [('calm', 'open', 'calm', 'line'), ('calm', 'shut', 'calm', 'talk'), ('calm', 'happy', 'glad', 'grin'), ('wave0', 'open', 'glad', 'talk'), ('wave1', 'happy', 'glad', 'grin'),
             ('wave2', 'open', 'glad', 'line'), ('think', 'side', 'think', 'slant'), ('calm', 'open', 'think', 'slant'), ('fix', 'wide', 'up', 'o'), ('fix', 'open', 'calm', 'talk')]
    for size, name in ((Size("small", .23, 118, 186, (32, 24), (118, 6), 512, (8, 9)), "gigi_portrait"), (Size("large", .32, 164, 258, (44, 32), (164, 8), 1024, (11, 12)), "gigi_portrait_large")):
        im = sheet(size)
        im.save(OUT / f"{name}.png")
        top = im.crop((0, 0, size.w, size.h)).getbbox()[1]
        print(name, "face at: front", size.place('calm'), "turned", size.place('wave0'), "hair starts at row", top, "colours", len(im.getcolors(9999)))
        if len(sys.argv) > 1:
            shown, zoom = size.haze[0] + 12, 3 if size.name == "small" else 2
            p = Image.new("RGB", (size.w * 5, shown * 2), (92, 110, 130))
            for i, l in enumerate(looks):
                o = her(size, im, *l).crop((0, 0, size.w, shown))
                p.paste(o, (i % 5 * size.w, i // 5 * shown), o)
            p.resize((p.width * zoom, p.height * zoom), Image.NEAREST).save(f"{sys.argv[1]}_{size.name}.png")


if __name__ == "__main__":
    main()
