"""七種果樹的葉片圖集 <種>_crown.png（128 x 128，16 texel／格）。葉子的模型由程式依樹幹位置擺（client/render/tree/LeafShape）。

繪製前設定卡
1. 這是什麼：果樹葉塊的葉片。每種一種葉形，顏色沿用原本的 <種>_leaves.png（使用者沒有要改顏色）。
2. 特性：一片片畫，上面的蓋住下面的，葉片旁留 1 px 小縫（使用者：「葉子間可以留小縫隙」），葉根收在圖的上緣，插進方塊裡（「葉片都要插在方塊裡」）。
3. 參照：SR2 的果樹葉。波哥果圓葉、芒果長葉、立方莓方葉、檸檬水滴葉、花崗石榴寬長葉、刺梨鋸齒葉、極地櫻桃一輪輪的小圓葉。
4. 原版基準：樹葉方塊，16 texel／格；每種 5 階色。

圖集（x, y, 寬, 高）：樹冠的大葉片 4 張 (26i, 0, 24, 22)；內層暗葉 (0, 42, 48, 48)；細枝 (104, 0, 4, 28)
單獨一塊葉子（使用者 2026-12-24：「單一一個的材質不太像遊戲內會有的葉子材質」）改用原本 <種>_leaves.png 的碎葉像素：
原圖 (50, 42, 16, 16)；補滿透空、壓暗的葉芯 (68, 42, 16, 16)；邊緣撕成不規則的葉片 4 張 (18i, 92, 16, 16)

    python -I docs/art_spec_v7/fruit_trees/leaves.py
"""
import json
import math
import random
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/mcslime'


def ramp(sp):
    """gap, then 1 dark .. 5 light: the colours of its present leaves"""
    t = np.asarray(Image.open(ASSETS / f'textures/block/{sp}_leaves.png').convert('RGBA'))
    u = np.unique(t[t[..., 3] > 0][:, :3].astype(float), axis=0)
    u = u[np.argsort(u @ [.3, .6, .1])]
    r = [u[int(round(i * (len(u) - 1) / 4))] for i in range(5)]
    return [r[0] * .72] + r


def blade(kind,s,w):
    """half width at s (0 root .. 1 tip)"""
    if kind=='round': return w*math.sqrt(max(0,1-(2*s-1.05)**2/1.12))
    if kind=='lance': return w*min(1,s*4.5+.25)*(1-max(0,s-.35)/.65)**.75
    if kind=='drop': return w*math.sin(math.pi*min(1,s*.86+.12))**.8*(1 if s<.7 else (1-s)/.3)**.8
    if kind=='square': return w*(1 if .1<s<.92 else .55)
    if kind=='holly': return w*(1-s)**.45*(1 if int(s*4.6)%2==0 else .58)*min(1,s*5+.4)
    if kind=='needle': return w*(1-s*.75)
GAP=0
def leaf(im,R,kind,x,y,ang,L,w,tone,wrap):
    H,W=im.shape[:2]; c,s=math.cos(ang),math.sin(ang)          # ang 0 hangs straight down
    for j in range(int(y-L-w-2),int(y+L+w+3)):
        for i in range(int(x-L-w-2),int(x+L+w+3)):
            if not wrap and not(0<=i<W and 0<=j<H): continue
            dx,dy=i+.5-x,j+.5-y; a=(dx*s+dy*c)/L; b=dx*c-dy*s
            if a<0 or a>1: continue
            h=blade(kind,a,w)
            if abs(b)>h:
                if GAP and abs(b)<=h+GAP and .3<a: im[j%H,i%W,3]=0                 # a small slit beside every leaf
                continue
            v=tone
            if abs(b)<.55 and w>=2 and .1<a<.85: v+=1                 # the midrib
            elif b>h-1.05 or a>.86: v-=1                              # the shaded edge
            elif b<-h+1.05 and w>=2.4 and a<.6: v+=.0
            v=max(1,min(5,int(round(v)))); im[j%H,i%W]=(*np.clip(R[v],0,255),255)
SP={ # shape, length, half width, leaves in a card, spread of the fan, shell leaves
 'pogofruit':('round',8,2.6,11,1.1,(6,2.2)),'mint_mango':('lance',14,2.5,7,.75,(9,2.0)),'cuberry':('square',6,2.5,13,.35,(5,2.4)),
 'phase_lemon':('drop',9,2.7,9,.8,(7,2.2)),'pomegranite':('lance',13,3.3,6,.35,(9,2.7)),'prickle_pear':('holly',10,3.6,8,.8,(7,2.8)),'polaricherry':('round',6,2.0,14,1.7,(5,1.9))}
def shelltile(sp,seed=5):
    """32 x 32, solid, wraps round both ways: rows of hanging leaves, upper rows over lower ones"""
    R=ramp(sp); kind,_,_,_,sp_,(L,w)=SP[sp]; r=random.Random(seed); im=np.zeros((32,32,4),np.uint8); im[:]=(*np.clip(R[0],0,255).astype(int),255)
    step=max(3,round(L*.55)); rows=32//step; pitch=2*w+.4; cols=round(32/pitch)
    for k in range(rows,-1,-1):
        if k==0: break
        y=k*32/rows; tones=[2,3,3,4,2,3,4]
        for i in range(cols): leaf(im,R,kind,(i+.5*(k%2))*32/cols+r.uniform(-.5,.5),y+r.uniform(-.8,.8),r.uniform(-.3,.3),L,w,r.choice(tones),True)
    return im
def cardset(sp,W=30,H=26,n=4,seed=7):
    R=ramp(sp); kind,L,w,cnt,fan,_=SP[sp]; cnt=int(cnt*1.35); o=[]
    for q in range(n):
        r=random.Random(seed*31+q); im=np.zeros((H,W,4),np.uint8)
        P=[]
        for i in range(cnt):
            u=(i+.5)/cnt*2-1; a=u*fan; row=i%3
            if sp=='polaricherry':                                   # rosettes of round leaves
                cx,cy=((W*.32,H*.27),(W*.68,H*.30),(W*.5,H*.58))[i%3]; a=i//3*2*math.pi/(cnt/3)+q; P.append((cy-9*(i%3!=2),cx,cy,a,L*.95,w)); continue
            x=W/2+u*(W/2-w-1.2); y=[H-L-1.2,H-L*1.45-1,H-L*1.95-1][row]-abs(u)*(3 if fan>.5 else 1.2)+r.uniform(-1,1); P.append((-row if kind!='x' else 0,x,max(0,y),a*(.6 if row==0 else .8)+r.uniform(-.12,.12),L*r.uniform(.88,1.06),w))
        for z,x,y,a,l,ww in sorted(P): leaf(im,R,kind,x,y,-a if sp!='polaricherry' else a,l,ww,r.choice([3,3,4,4]) if z<0 or sp=='polaricherry' else r.choice([2,3,3]),False)
        o.append(im)
    return o


def rooted(im,top=.42):
    """only what hangs together with the upper end of the picture stays: no loose bits"""
    H,W=im.shape[:2]; A=im[...,3]>0; y0=np.nonzero(A.any(1))[0][0]; top=(y0+H*top)/H; k=max(((x) for x in range(W) if A[y0:int(H*top),x].any()),key=lambda x:(A[y0:int(H*top),x].sum(),-abs(x-W/2))); S=[(y,k) for y in range(y0,int(H*top)) if A[y,k]][:1]; seen=set(S)
    while S:
        y,x=S.pop()
        for j in(-1,0,1):
            for i in(-1,0,1):
                q=(y+j,x+i)
                if 0<=q[0]<H and 0<=q[1]<W and A[q] and q not in seen: seen.add(q); S.append(q)
    o=im.copy(); [o.__setitem__((y,x,3),0) for y in range(H) for x in range(W) if (y,x) not in seen]; o[:]=np.roll(o,-y0,0); return o


def torn(tile, seed):
    """The leaf block's own picture with a ragged edge."""
    r = np.random.default_rng(seed)
    im = np.roll(tile, (int(r.integers(16)), int(r.integers(16))), (0, 1)).copy()
    y, x = np.mgrid[:16, :16] - 7.5
    a, turn = np.arctan2(y, x), r.uniform(0, 6.28, 3)
    im[np.hypot(x, y) > 7.1 + .9 * np.sin(3 * a + turn[0]) + .7 * np.sin(5 * a + turn[1]) + .5 * np.sin(8 * a + turn[2])] = 0
    return im


def sheet(sp):
    global GAP
    im = np.zeros((128, 128, 4), np.uint8)
    GAP = 1.0
    for i, card in enumerate(cardset(sp, W=24, H=22)):
        im[0:22, i * 26:i * 26 + 24] = rooted(card)
    GAP = .16
    im[42:90, 0:48] = np.tile(shelltile(sp), (2, 2, 1))[:48, :48]
    tile = np.asarray(Image.open(ASSETS / f'textures/block/{sp}_leaves.png').convert('RGBA'))
    im[42:58, 50:66] = tile
    im[42:58, 68:84] = np.where(tile[..., 3:] > 0, tile, np.array([*ramp(sp)[1], 255]).astype(np.uint8))
    for i in range(4):
        im[92:108, i * 18:i * 18 + 16] = torn(tile, zlib.crc32(f'{sp}{i}'.encode()))
    bark = np.asarray(Image.open(ASSETS / f'textures/block/{sp}_log.png').convert('RGBA'))
    im[0:28, 104:108] = np.tile(bark, (2, 1, 1))[:28, 6:10]
    return im



# a leaf block by itself, the same as LeafShape.BUSH: each torn leaf's turn, how far it looks up, how far from the middle (px), how much lower
BUSH = [(45, 38, 6.6, 0), (135, 38, 6.6, 0), (225, 38, 6.6, 0), (315, 38, 6.6, 0), (0, 14, 6.9, .5), (90, 14, 6.9, .5), (180, 14, 6.9, .5), (270, 14, 6.9, .5), (20, 82, 6.8, 0)]


def item(sp):
    """The leaf block in the hand: one bush (as a leaf block that stands by itself)."""
    def box(a, u):
        uv = [(u + a) / 8, (42 + a) / 8, (u + 16 - a) / 8, (58 - a) / 8]
        return {'from': [a] * 3, 'to': [16 - a] * 3, 'faces': {f: {'uv': uv, 'texture': '#leaf'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}

    out = [box(3, 68), box(2, 50)]
    for k, (yaw, lean, far, low) in enumerate(BUSH):
        n = [math.sin(math.radians(yaw)) * math.cos(math.radians(lean)), math.sin(math.radians(lean)), math.cos(math.radians(yaw)) * math.cos(math.radians(lean))]
        c = [round(8 + n[0] * far, 3), round(8 - low + n[1] * far, 3), round(8 + n[2] * far, 3)]
        uv = [k % 4 * 2.25, 11.5, k % 4 * 2.25 + 2, 13.5]
        out.append({'from': [c[0] - 8, c[1] - 8, c[2]], 'to': [c[0] + 8, c[1] + 8, c[2]], 'rotation': {'x': -lean, 'y': yaw, 'z': 0, 'origin': c},
                    'faces': {'south': {'uv': uv, 'texture': '#leaf'}, 'north': {'uv': [uv[2], uv[1], uv[0], uv[3]], 'texture': '#leaf'}}})
    show = {'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [.6, .6, .6]}}
    return {'parent': 'minecraft:block/block', 'textures': {'particle': f'mcslime:block/{sp}_leaves', 'leaf': f'mcslime:block/{sp}_crown'}, 'display': show, 'elements': out}


if __name__ == '__main__':
    for sp in SP:
        Image.fromarray(sheet(sp)).save(ASSETS / f'textures/block/{sp}_crown.png')
        (ASSETS / f'textures/block/{sp}_crown.png.mcmeta').write_text('{\n  "texture": {\n    "mipmap_strategy": "dark_cutout"\n  }\n}\n', encoding='utf-8', newline='\r\n')
        (ASSETS / f'models/item/{sp}_leaves.json').write_text(json.dumps(item(sp), indent=1) + '\n', encoding='utf-8', newline='\r\n')
