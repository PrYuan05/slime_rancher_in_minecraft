"""琪琪對話視窗的像素立繪：身體幾款、臉的零件分層，全部排在一張 512x512 的貼圖。1 格貼圖 = 1 格介面像素。

使用者 2026-12-27 看過樣本（圖 80）說「照這樣做」。輪廓和配色由 SR2 的立繪縮成大像素、收進固定色盤（每格取最多的那個顏色，不混色）；
眼鏡、眼睛、眉毛、嘴巴是逐格畫的。托下巴照錄影 3:12 的位置擺：手肘在下、前臂往上、拳頭靠下巴。

貼圖排法（GigiPortrait 用同一組數字）：
  身體 118x186，一排四個：calm wave0 wave1 wave2 / think fix think 的手 fix 的手。手畫在臉的前面。
  臉   32x24，y 372 是正面的頭（calm、think），y 396 是側一點的頭（wave、fix）。左到右：眼 5、眉 4、嘴 5。

python -X utf8 docs/art_spec_v7/ui/paint_gigi_portrait.py [預覽圖.png]     需要主 checkout 的 sr2_resource/
"""
import glob
import json
import math
import pathlib
import sys

import numpy as np
from PIL import Image

HERE = pathlib.Path(__file__).resolve()
OUT = HERE.parents[3] / "src/main/resources/assets/mcslime/textures/gui/gigi_portrait.png"
SR2 = next(p / "sr2_resource/Assets" for p in HERE.parents if (p / "sr2_resource/Assets/Texture2D").is_dir())
T, D = f"{SR2.as_posix()}/Texture2D/", f"{SR2.as_posix()}/UI/Textures/dialogue/portraits/SR2/Gigi/"

EYES, BROWS, MOUTHS = ("open", "side", "wide", "shut", "happy"), ("calm", "up", "think", "glad"), ("line", "talk", "o", "slant", "grin")
BODIES, FRONT = ("calm", "wave0", "wave1", "wave2", "think", "fix"), ("calm", "think")
SIZE, FACE_W, FACE_H, FACE_Y = 512, 32, 24, 372
HAZE = (28, 120, 34)   # 投影的綠光，從腰往下越來越濃

K=.23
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
W,H=118,186; OX,OY=40,28   # source corner
def small(im):
    q=np.array(im.convert('RGB').quantize(palette=pal,dither=Image.NONE)); al=np.array(im)[...,3]; out=np.zeros((H,W,4),np.uint8)
    for y in range(H):
        for x in range(W):
            x0,x1=int(OX+x/K),int(OX+(x+1)/K); y0,y1=int(OY+y/K),int(OY+(y+1)/K)
            a=al[y0:y1,x0:x1]
            if a.size and (a>128).mean()>.5: out[y,x,:3]=P[np.bincount(q[y0:y1,x0:x1][a>128]).argmax()]; out[y,x,3]=255
    return out
px={k:small(v) for k,v in src.items()}
def at(x,y): return round((x-OX)*K-.5),round((y-OY)*K-.5)
INK=(20,26,36); SKIN=(196,130,103); SHADE=(168,96,70); BROW=(84,24,58); WHITE=(250,246,240); TAPE=(214,200,186); LIP=(140,66,48)
RING=[(-2,-5),(-1,-5),(0,-5),(1,-5),(2,-5),(3,-4),(4,-3),(5,-2),(5,-1),(5,0),(5,1),(5,2),(4,3),(3,4),(2,5),(1,5),(0,5),(-1,5),(-2,5),(-3,4),(-4,3),(-5,2),(-5,1),(-5,0),(-5,-1),(-5,-2),(-4,-3),(-3,-4)]


def face(key, eyes=None, brow=None, mouth=None):
    """一個身體加上臉。沒給的零件留空皮膚，眼鏡一定有。"""
    a=px[key].copy()
    gl, gr, mo = anchors(key)
    def p(x,y,c):
        if 0<=x<W and 0<=y<H and a[y,x,3]: a[y,x]=(*c,255)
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
        b={None:(), 'calm':(-4,-4,-3,-3) if s<0 else (-3,-3,-4,-4),'up':(-6,-7,-7,-6),'think':(-3,-3,-2,-2) if s<0 else (-6,-7,-7,-6),'glad':(-5,-6,-6,-5)}[brow]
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


def only(im, base):
    """im 比 base 多出來的那些格。"""
    a, b = np.array(im), np.array(base)
    a[(a.astype(int) == b.astype(int)).all(-1)] = 0
    return Image.fromarray(a)


def hazed(im):
    a = np.array(im).astype(float)
    for y in range(118, H):
        t = min(.75, ((y - 118) // 6) * .11)
        a[y, :, :3] = a[y, :, :3] * (1 - t) + np.array(HAZE) * t
    a[a[..., 3] == 0] = 0
    return Image.fromarray(a.astype(np.uint8))


def anchors(key):
    """左眼、右眼、嘴的中心。"""
    return (at(243, 239), at(307, 239), at(272, 271)) if key in FRONT else (at(234, 245), at(299, 239), at(268, 275))


def corner(key):
    """臉的零件那一小塊放在身體的哪裡。"""
    (x, y), _, _ = anchors(key)
    return x - 8, y - 9


def hands():
    """在臉前面的手，和沒有那隻手的身體。"""
    raised = np.array(wave[0])
    yy, xx = np.mgrid[0:1024, 0:512]
    raised[(xx > 366) & (yy < 400 - (xx - 366) * .12)] = 0
    return {'think': (only(small(thinking), small(bare)), small(bare)), 'fix': (only(small(src['fix']), small(Image.fromarray(raised))), small(Image.fromarray(raised)))}


def sheet():
    im = Image.new("RGBA", (SIZE, SIZE))
    front = hands()
    for k, (_, body) in front.items():
        px[k] = np.array(body)
    cells = [hazed(face(k)) for k in BODIES] + [hazed(Image.fromarray(np.array(front[k][0]))) for k in ('think', 'fix')]
    for i, c in enumerate(cells):
        im.paste(c, (i % 4 * W, i // 4 * H))
    for row, key in enumerate(('calm', 'wave0')):
        plain, (x, y) = face(key), corner(key)
        parts = [dict(eyes=e) for e in EYES] + [dict(brow=b) for b in BROWS] + [dict(mouth=m) for m in MOUTHS]
        for i, part in enumerate(parts):
            p = only(face(key, **part), plain)
            box = p.getbbox()
            assert box[0] >= x and box[1] >= y and box[2] <= x + FACE_W and box[3] <= y + FACE_H, (key, part, box, x, y)
            im.paste(p.crop((x, y, x + FACE_W, y + FACE_H)), (i * FACE_W, FACE_Y + row * FACE_H))
    return im


def her(im, body, eyes, brow, mouth):
    """照遊戲的疊法從貼圖拼出一張，給預覽用。"""
    i = BODIES.index(body)
    o = im.crop((i % 4 * W, i // 4 * H, i % 4 * W + W, i // 4 * H + H))
    row = FACE_Y + (0 if body in FRONT else FACE_H)
    for n in (EYES.index(eyes), 5 + BROWS.index(brow), 9 + MOUTHS.index(mouth)):
        o.alpha_composite(im.crop((n * FACE_W, row, (n + 1) * FACE_W, row + FACE_H)), corner(body))
    if body in ('think', 'fix'):
        j = 6 + ('think', 'fix').index(body)
        o.alpha_composite(im.crop((j % 4 * W, j // 4 * H, j % 4 * W + W, j // 4 * H + H)))
    return o


def main():
    im = sheet()
    im.save(OUT)
    print(OUT.name, "face corners: front", corner('calm'), "turned", corner('wave0'), "colours", len(im.getcolors(9999)))
    if len(sys.argv) > 1:
        looks = [('calm', 'open', 'calm', 'line'), ('calm', 'shut', 'calm', 'talk'), ('calm', 'happy', 'glad', 'grin'), ('wave0', 'open', 'glad', 'talk'), ('wave1', 'happy', 'glad', 'grin'),
                 ('wave2', 'open', 'glad', 'line'), ('think', 'side', 'think', 'slant'), ('think', 'shut', 'calm', 'talk'), ('fix', 'wide', 'up', 'o'), ('fix', 'open', 'calm', 'talk')]
        p = Image.new("RGB", (W * 5, 124 * 2), (92, 110, 130))
        for i, l in enumerate(looks):
            o = her(im, *l).crop((0, 0, W, 122))
            p.paste(o, (i % 5 * W, i // 5 * 124), o)
        p.resize((p.width * 3, p.height * 3), Image.NEAREST).save(sys.argv[1])


if __name__ == "__main__":
    main()
