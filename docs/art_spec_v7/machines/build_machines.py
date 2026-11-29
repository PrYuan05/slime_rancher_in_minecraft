#!/usr/bin/env python3
"""mcslime art_spec_v7 — 多格機器（工作檯／販賣機／精煉爐…）的方塊外型定義與等角預覽產生器。

執行（repo 根目錄）：python3 docs/art_spec_v7/machines/build_machines.py
輸出：
  docs/art_spec_v7/machines/machines.json        每台機器：佔地、部件方塊清單（px，16 px = 1 格）、互動熱點
  docs/art_spec_v7/machines/previews/<id>.png    等角預覽（灰模＋色塊，左上光源；不是最終貼圖）
  docs/art_spec_v7/machines/previews/_all.png    總覽

座標：x 往機器右側、y 往上、z 往機器正面（玩家站的那一側）。原點是佔地的左後下角。
每個 op 依序套用到體素格：後面的覆蓋前面的；color = None 表示挖空。
"""
from __future__ import annotations

import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent

# ---------------------------------------------------------------- 色盤（SR2 牧場科技風）
P = {
    "cream": "#F3EEE4", "cream2": "#DCD5C7", "cream3": "#B9B1A2",
    "navy": "#33406A", "navy2": "#252F50", "navy3": "#151B30",
    "lime": "#BDF53F", "lime2": "#7FCB2C",
    "cyan": "#5BE6F5", "blue": "#3F7FE3", "blue2": "#2C5AB0",
    "orange": "#FF8C2E", "flame": "#FFB347", "ember": "#FF5A1F",
    "metal": "#9097A5", "metal2": "#606777",
    "glass": "#BFE9F5", "pink": "#FF6FAE", "purple": "#A86BFF", "yellow": "#FFD34A",
    "dirt": "#8A5A3B", "dirt2": "#6E4530", "grass": "#6FBF4A", "grass2": "#4E9A36",
    "water": "#4FB6E8", "water2": "#2F8FCB", "ash": "#5C5552", "brown": "#7A4E35",
    "plort_pink": "#FF5C9A", "plort_honey": "#FFB020", "plort_puddle": "#3EC6FF", "plort_rock": "#4E70C4",
    "plort_tabby": "#A5ACAD", "plort_phos": "#7C80F0", "plort_cotton": "#F6C052", "plort_boom": "#F62E31",
}
GLOW = {"lime", "cyan", "flame", "ember", "yellow"}   # 發光材質：預覽不加明暗；遊戲內用 emissive


class M:
    """一台機器的體素定義。"""

    def __init__(self, mid, name_zh, w, d, h, *, kind, sr2_ref, notes, hotspots, anim, existing=None):
        self.id, self.name_zh = mid, name_zh
        self.w, self.d, self.h = w, d, h          # 佔地（格）
        self.kind, self.sr2_ref, self.notes = kind, sr2_ref, notes
        self.hotspots, self.anim, self.existing = hotspots, anim, existing
        self.ops = []

    # 基本形
    def box(self, x0, y0, z0, x1, y1, z1, c):
        self.ops.append(("box", [x0, y0, z0, x1, y1, z1], c))
        return self

    def cyl(self, cx, cz, r, y0, y1, c):
        """方塊感的圓柱：在體素格上取 |dx|,|dz| 的圓（Minecraft 式的階梯圓）。"""
        self.ops.append(("cyl", [cx, cz, r, y0, y1], c))
        return self

    def ring(self, cx, cz, r_out, r_in, y0, y1, c):
        self.ops.append(("ring", [cx, cz, r_out, r_in, y0, y1], c))
        return self

    # 體素化
    def voxels(self):
        W, H, D = self.w * 16, self.h * 16, self.d * 16
        g = np.full((W, H, D), -1, dtype=np.int16)
        names = list(P)
        xs, zs = np.meshgrid(np.arange(W) + 0.5, np.arange(D) + 0.5, indexing="ij")
        for op, a, c in self.ops:
            v = -1 if c is None else names.index(c)
            if op == "box":
                x0, y0, z0, x1, y1, z1 = [int(round(t)) for t in a]
                g[max(0, x0):min(W, x1), max(0, y0):min(H, y1), max(0, z0):min(D, z1)] = v
            else:
                if op == "cyl":
                    cx, cz, r, y0, y1 = a
                    m = (xs - cx) ** 2 + (zs - cz) ** 2 <= r * r
                else:
                    cx, cz, ro, ri, y0, y1 = a
                    dd = (xs - cx) ** 2 + (zs - cz) ** 2
                    m = (dd <= ro * ro) & (dd > ri * ri)
                for y in range(max(0, int(y0)), min(H, int(y1))):
                    g[:, y, :][m] = v
        return g, names


# ---------------------------------------------------------------- 機器定義
MACHINES: list[M] = []


def machine(*a, **k):
    m = M(*a, **k)
    MACHINES.append(m)
    return m


# 1. 精煉爐 Refinery（已存在：refinery）
m = machine("refinery", "精煉爐 Refinery", 3, 3, 3, kind="lab", existing="refinery",
            sr2_ref=["fandom_Refinery_SR2.jpg（圖示）", "yt_QV_qhp5ZLOM.jpg（實驗室：右後方圓頂＋萊姆綠環）"],
            notes="實驗室的核心。圓頂儲槽＋正面觀察窗（裡面看得到資源在轉）、左側投料斗、正面下方狀態螢幕。",
            hotspots={"左側投料斗": "對著它吸入／丟入晶粉與資源", "正面螢幕": "開啟精煉爐 GUI（庫存、兌換）", "右側出料口": "取出成品"},
            anim="觀察窗內 2–3 個資源圖示繞圈（BER）；腰部萊姆綠環呼吸 0.5 Hz；投料時頂部天線閃一下")
m.box(0, 0, 0, 48, 4, 48, "navy").box(2, 4, 2, 46, 5, 46, "lime").box(4, 4, 4, 44, 5, 44, "navy2")
m.cyl(24, 24, 18, 5, 36, "cream").cyl(24, 24, 18.6, 18, 21, "lime").cyl(24, 24, 18, 5, 8, "cream3")
m.box(15, 11, 38, 33, 30, 43, "glass").box(17, 13, 41, 31, 28, 43, "navy3")
m.box(19, 19, 42, 29, 21, 43, "cyan").box(23, 15, 42, 25, 25, 43, "cyan").box(20, 15, 42, 22, 17, 43, "plort_pink").box(26, 24, 42, 28, 26, 43, "plort_honey")
m.cyl(24, 24, 14, 36, 41, "cream2").cyl(24, 24, 8, 41, 45, "navy").box(23, 45, 23, 25, 48, 25, "lime")
m.box(0, 18, 15, 7, 32, 33, "navy").box(0, 32, 15, 7, 33, 33, "lime").box(1, 26, 17, 6, 33, 31, None)
m.box(41, 8, 18, 48, 17, 30, "metal").box(45, 9, 20, 48, 15, 28, "navy3")
m.box(15, 4, 42, 33, 11, 48, "navy2").box(17, 6, 47, 31, 10, 48, "cyan")

# 2. 製造台 Fabricator（規劃）
m = machine("fabricator", "製造台 Fabricator", 3, 2, 3, kind="lab",
            sr2_ref=["fandom_Fabricator_SR2.jpg（圖示）", "yt_QV_qhp5ZLOM.jpg（實驗室：左側深色控制台＋螢幕）"],
            notes="L 形工作桌：後方直立控制台與大螢幕，桌面鍵盤，右側列印艙（成品從這裡跳出）。",
            hotspots={"螢幕／鍵盤": "開啟製造 GUI（藍圖、材料）", "右側列印艙": "取出製造好的道具"},
            anim="螢幕捲動藍圖線條；製造中列印艙門口的萊姆綠框閃爍，完成時噴出白色粒子")
m.box(0, 0, 6, 48, 18, 32, "cream").box(0, 0, 29, 48, 3, 32, "navy").box(0, 17, 31, 48, 18, 32, "lime")
m.box(0, 18, 8, 48, 20, 32, "cream2")
m.box(2, 20, 2, 46, 40, 12, "navy").box(6, 24, 12, 34, 38, 13, "cyan").box(8, 26, 12, 32, 36, 13, "navy3")
m.box(10, 28, 12, 26, 29, 13, "lime").box(10, 31, 12, 22, 32, 13, "cyan").box(10, 34, 12, 28, 35, 13, "cyan")
m.box(0, 40, 0, 48, 44, 14, "cream").box(4, 42, 13, 44, 43, 14, "lime")
m.box(8, 20, 16, 30, 22, 26, "navy2")
for kx in range(10, 29, 4):
    for kz in (18, 22):
        m.box(kx, 22, kz, kx + 2, 23, kz + 2, "cream3")
m.box(35, 20, 14, 48, 36, 32, "cream").box(37, 22, 30, 46, 33, 32, "lime").box(39, 24, 26, 44, 31, 32, "navy3")
m.box(36, 36, 16, 47, 38, 30, "cream2")

# 3. 晶粉市場 Plort Market（已存在：plort_market_board）
m = machine("plort_market", "晶粉市場 Plort Market", 5, 2, 4, kind="lab", existing="plort_market_board",
            sr2_ref=["fandom_SR2PlortMarket.jpg（整面價格牆＋中央投入口）", "yt_pdG1_LBpdGc.jpg（Market Link 立牌）"],
            notes="一整面價格看板牆：每格是一種晶粉的圖示與價格；正前方中央是投入口小亭，晶粉吸進去就賣掉。",
            hotspots={"中央投入口": "用真空槍射入晶粉即販賣", "看板任一格": "顯示該晶粉今日價格與走勢（tooltip）"},
            anim="價格變動時對應的格子翻牌（上下翻 0.3 秒）；投入口萊姆綠環在收到晶粉時亮起")
m.box(0, 0, 0, 80, 3, 32, "navy2").box(2, 3, 0, 78, 54, 6, "navy")
m.box(0, 3, 0, 4, 58, 8, "cream").box(76, 3, 0, 80, 58, 8, "cream").box(0, 54, 0, 80, 60, 8, "cream").box(0, 58, 2, 80, 59, 8, "lime")
cols = ["plort_pink", "plort_honey", "plort_puddle", "plort_rock", "plort_tabby", "plort_phos", "plort_cotton", "plort_boom"]
for r_, y in enumerate((42, 30, 18)):
    for c_, x in enumerate(range(7, 73, 8)):
        m.box(x, y, 6, x + 7, y + 10, 7, "cream2").box(x + 1, y + 4, 7, x + 6, y + 9, 8, cols[(c_ + r_ * 3) % 8]).box(x + 1, y + 1, 7, x + 6, y + 2, 8, "lime" if (c_ + r_) % 3 else "ember")
m.box(30, 3, 8, 50, 30, 22, "cream").box(31, 3, 8, 49, 8, 22, "blue")
m.box(33, 18, 21, 47, 28, 22, "lime").box(35, 20, 21, 45, 26, 22, "navy3").box(36, 21, 20, 44, 25, 22, None)
m.box(38, 10, 21, 42, 15, 23, "lime").box(37, 13, 21, 43, 14, 23, "lime")
m.box(28, 30, 8, 52, 33, 22, "cream2").box(18, 60, 2, 62, 64, 6, "navy2").box(22, 61, 5, 58, 63, 6, "yellow")

# 4. Market／Refinery Link 連結站（規劃）
for mid, nm, accent in (("market_link", "市場連結站 Market Link", "lime"), ("refinery_link", "精煉連結站 Refinery Link", "cyan")):
    m = machine(mid, nm, 2, 2, 2, kind="link",
                sr2_ref=["yt_AfWMC2YKcoM.jpg（Refinery Link 3D：圓形艙體＋漩渦傳送口＋側邊儲槽）", "yt_IV8P-knHWSE.jpg（實機）"],
                notes="遠端版本：放在牧場或野外，把晶粉或資源直接送進市場或精煉爐。圓形底座＋膠囊艙體＋正面漩渦傳送口＋右側小儲槽。",
                hotspots={"正面漩渦口": "射入晶粉／資源即傳送", "側邊儲槽": "顯示累積數量"},
                anim="漩渦口持續旋轉（貼圖 UV 旋轉）；送出時儲槽的 3 道燈條由下往上依序亮")
    m.cyl(16, 16, 15.5, 0, 3, "navy").ring(16, 16, 15.5, 13, 3, 4, accent).cyl(16, 16, 13, 3, 4, "navy2")
    m.cyl(13, 15, 8.5, 4, 26, "cream").cyl(13, 15, 8.5, 4, 7, "cream3").cyl(13, 15, 7, 26, 29, "navy")
    m.box(7, 10, 22, 19, 21, 24, "navy3").box(9, 12, 23, 17, 19, 24, accent).box(11, 14, 23, 15, 17, 25, "navy3").box(12, 15, 24, 14, 16, 25, accent)
    m.cyl(25.5, 20, 4.5, 4, 22, "cream2")
    for y in (8, 12, 16):
        m.cyl(25.5, 20, 4.8, y, y + 1, accent)
    m.cyl(25.5, 20, 3, 22, 24, "navy")

# 5. 寶藏艙 Treasure Pod（已存在：treasure_pod）
m = machine("treasure_pod", "寶藏艙 Treasure Pod", 1, 1, 2, kind="world", existing="treasure_pod",
            sr2_ref=["fandom_TreasurePod1SR2.jpg（圖示：灰框＋彩虹斜紋窗）"],
            notes="野外的獎勵艙：灰色金屬底座、藍色膠囊身體、正面一個彩虹斜紋的玻璃窗，開啟後窗片往上滑開。",
            hotspots={"正面窗": "開啟（需要對應等級的破解器）"},
            anim="未開啟時窗內彩虹斜紋緩慢流動；開啟時窗片上滑、噴出星星粒子；開過後窗變暗")
m.cyl(8, 8, 7.5, 0, 3, "metal2").cyl(8, 8, 6.5, 3, 20, "blue").cyl(8, 8, 6.5, 3, 5, "blue2").cyl(8, 8, 4.5, 20, 24, "metal")
m.box(3, 8, 13, 13, 17, 15, "metal").box(4, 9, 14, 7, 16, 15, "pink").box(7, 9, 14, 10, 16, 15, "purple").box(10, 9, 14, 12, 16, 15, "blue")
m.box(7, 24, 7, 9, 26, 9, "cyan")

# 6–8. 圍欄升級塔（已存在：plort_collector / auto_feeder / slime_music_box）
def tower(mid, nm, existing, panel, extra, hot, anim, ref):
    m = machine(mid, nm, 1, 1, 3, kind="corral_upgrade", existing=existing, sr2_ref=ref,
                notes="圍欄升級都是同一個「立塔」家族：深藍底座、米白塔身、藍色下段、正面功能面板、萊姆綠燈。放在圍欄邊緣，作用範圍顯示在圍欄框上（見 corral_frame）。",
                hotspots=hot, anim=anim)
    m.box(0, 0, 0, 16, 4, 16, "navy").box(2, 4, 2, 14, 40, 14, "cream").box(2, 4, 2, 14, 11, 14, "blue").box(1, 11, 1, 15, 12, 15, "lime")
    m.box(1, 40, 1, 15, 44, 15, "cream2").box(6, 44, 6, 10, 45, 10, "lime")
    panel(m)
    extra(m)
    return m


def p_collector(m):
    m.box(4, 26, 13, 12, 37, 15, "navy2").box(6, 29, 14, 10, 34, 16, "plort_pink").box(5, 27, 14, 11, 28, 15, "cyan")
    m.box(4, 13, 13, 12, 22, 15, "lime").box(5, 14, 14, 11, 21, 16, "navy3")


def p_feeder(m):
    m.box(4, 26, 13, 12, 37, 15, "navy2").box(5, 33, 14, 7, 35, 15, "cream").box(9, 28, 14, 11, 30, 15, "cream")
    m.box(5, 13, 13, 11, 21, 15, "navy3").ring(8, 15, 3.5, 2, 13, 21, "lime")


def p_music(m):
    m.box(4, 28, 13, 12, 36, 15, "navy3").box(6, 30, 14, 10, 34, 16, "metal").box(5, 15, 13, 11, 22, 15, "navy3").box(7, 17, 14, 9, 20, 16, "metal")


tower("plort_collector", "晶粉收集器 Plort Collector", "plort_collector", p_collector,
      lambda m: m.box(0, 38, 0, 16, 40, 16, "navy"),
      {"正面螢幕": "顯示已收集數量；空手右鍵＝一次全部吸出", "下方艙口": "晶粉從這裡跳出"},
      "收集時艙口萊姆綠環亮、晶粉被吸往塔頂的粒子線；螢幕數字跳動",
      ["fandom_SR2CorralPlortCollector.jpg", "yt_ewZHjTz-X2Q.jpg（實機：顯示 x22）"])
tower("auto_feeder", "自動餵食器 Auto-Feeder", "auto_feeder", p_feeder,
      lambda m: m.box(0, 40, 0, 16, 46, 16, "navy").box(2, 44, 2, 14, 46, 14, "navy3").ring(8, 8, 6, 5, 45, 46, "lime"),
      {"頂部漏斗": "丟入食物補貨", "正面面板": "切換餵食速度（慢／標準／快）"},
      "出餌時下方圓口的萊姆綠環轉一圈並彈出食物；漏斗內食物堆高度跟著庫存變",
      ["fandom_SR2CorralAutofeeder.jpg"])
tower("slime_music_box", "音樂盒 Music Box", "slime_music_box", p_music,
      lambda m: None,
      {"正面喇叭": "開關音樂／換曲"},
      "喇叭錐隨節拍前後彈 1 px；頭頂飄音符粒子",
      ["fandom_SR2CorralMusicBox.jpg"])

# 9. 圍欄框 Corral frame（展示 air_net / solar_shield 的作用範圍）
m = machine("corral_frame", "圍欄框（區域範圍顯示）", 5, 5, 3, kind="zone_frame",
            existing="air_net_projector / solar_shield / plort_collector …（DynamicZoneBlock 的範圍）",
            sr2_ref=["fandom_SR2CorralDefault.jpg", "fandom_SR2CorralHighWalls.jpg", "fandom_SR2CorralAirNet.jpg", "fandom_SR2CorralSolarShield.jpg", "fandom_CorralFullUpgradesSR2.jpg"],
            notes="不是一個方塊，而是由區域裝置的半徑自動畫出來的框（BER，純視覺）：四角藍色燈柱＋萊姆綠燈條＋米白底座、柱間半透明玻璃牆。Air Net 加一張頂部的網、Solar Shield 加一張橘黃色的半透明遮陽頂。預覽圖省略近側兩面玻璃以看見內部。",
            hotspots={"任一燈柱": "開啟該區域的升級／範圍設定 GUI（轉給區域裝置）"},
            anim="玻璃牆被史萊姆撞到時該面閃一下青光；空網、遮陽頂緩慢呼吸透明度")
m.box(0, 0, 0, 80, 1, 80, "grass").box(4, 1, 4, 76, 2, 76, "grass2")
for cx, cz in ((2, 2), (78, 2), (2, 78), (78, 78)):
    m.box(cx - 3, 0, cz - 3, cx + 3, 4, cz + 3, "cream").box(cx - 2, 4, cz - 2, cx + 2, 40, cz + 2, "blue").box(cx - 1, 8, cz + 1, cx + 1, 36, cz + 3, "lime").box(cx - 3, 40, cz - 3, cx + 3, 44, cz + 3, "cream")
m.box(4, 1, 1, 76, 34, 2, "glass").box(1, 1, 4, 2, 34, 76, "glass")
m.box(4, 2, 0, 76, 4, 3, "cream").box(0, 2, 4, 3, 4, 76, "cream").box(4, 2, 77, 76, 4, 80, "cream").box(77, 2, 4, 80, 4, 76, "cream")
for t in range(4, 77, 8):
    m.box(t, 46, 4, t + 1, 47, 76, "cyan").box(4, 46, t, 76, 47, t + 1, "cyan")

# 10. 灑水器 Sprinkler（已存在：sprinkler）
m = machine("sprinkler", "灑水器 Sprinkler", 1, 1, 2, kind="garden_upgrade", existing="sprinkler",
            sr2_ref=["fandom_GardenSprinkler_SR2.jpg"],
            notes="菜園中央的細桿＋旋轉噴頭。底座埋在土裡、只露出一點。",
            hotspots={"噴頭": "開關"},
            anim="噴頭每 2 秒轉一圈、四向噴出水粒子")
m.cyl(8, 8, 5, 0, 3, "navy").box(7, 3, 7, 9, 22, 9, "metal").cyl(8, 8, 4, 22, 25, "cream").box(2, 23, 7, 14, 24, 9, "blue").box(7, 23, 2, 9, 24, 14, "blue").box(7, 25, 7, 9, 27, 9, "lime")

# 11. 菜園 Garden（已存在：nutrient_soil；規劃成 5×5 地塊）
m = machine("garden_plot", "菜園地塊 Garden", 5, 5, 1, kind="plot", existing="nutrient_soil",
            sr2_ref=["fandom_GardenDefault_SR2.jpg", "fandom_GardenNutrientSoil_SR2.jpg", "fandom_GardenScareslime_SR2.jpg"],
            notes="米白低框＋土壤，右前角是投放用的白色圓頂（萊姆綠環），種子丟進圓頂就種下。營養土升級時土壤出現藍色亮點。",
            hotspots={"角落圓頂": "丟入作物＝種植／更換作物", "土壤": "收成"},
            anim="種下時圓頂萊姆綠環轉一圈；營養土上的藍色亮點緩慢閃爍")
m.box(0, 0, 0, 80, 4, 80, "cream").box(3, 1, 3, 77, 4, 77, "dirt").box(3, 3, 3, 77, 4, 77, "dirt2")
for i in range(9, 74, 10):
    for j in range(9, 74, 10):
        if i > 60 and j > 60:
            continue
        m.box(i, 4, j, i + 3, 7, j + 3, "grass").box(i + 1, 7, j + 1, i + 2, 9, j + 2, "grass2")
m.cyl(70, 70, 9, 4, 13, "cream").cyl(70, 70, 6, 13, 16, "cream2").ring(70, 70, 9.4, 8.5, 9, 11, "lime").box(68, 6, 78, 72, 10, 80, "navy3")

# 12. 水池 Pond（規劃）
m = machine("pond_plot", "水池地塊 Pond", 5, 5, 2, kind="plot",
            sr2_ref=["fandom_SR2PondDefault.jpg", "fandom_SR2PondPlortCollector.jpg"],
            notes="深藍石框的方形水池（往下挖 1 格的感覺用框高做出來），框上一圈米白邊；水面略低於框。Puddle 史萊姆的家。",
            hotspots={"水面": "用真空槍裝水", "框邊收集塔（升級）": "同圍欄升級塔"},
            anim="水面貼圖 UV 緩慢流動＋邊緣小漣漪")
m.box(0, 0, 0, 80, 12, 80, "navy").box(0, 12, 0, 80, 14, 80, "cream").box(5, 3, 5, 75, 14, 75, None).box(5, 3, 5, 75, 10, 75, "water2").box(5, 9, 5, 75, 10, 75, "water")
m.box(4, 12, 4, 76, 13, 76, "lime").box(5, 12, 5, 75, 14, 75, None)

# 13. 雞舍 Coop（規劃）
m = machine("coop_plot", "雞舍地塊 Coop", 5, 5, 2, kind="plot",
            sr2_ref=["fandom_SR2CoopDefault.jpg", "fandom_CoopFullUpgradesSR2.jpg"],
            notes="和圍欄同一套框（較矮的玻璃牆），地面是草地，後側一排 3 個米白雞窩（屋頂橘色）。",
            hotspots={"雞窩": "撿蛋", "任一燈柱": "雞舍升級 GUI"},
            anim="雞窩有蛋時屋頂小燈亮")
m.box(0, 0, 0, 80, 1, 80, "grass").box(4, 1, 4, 76, 2, 76, "grass2")
for cx, cz in ((2, 2), (78, 2), (2, 78), (78, 78)):
    m.box(cx - 3, 0, cz - 3, cx + 3, 4, cz + 3, "cream").box(cx - 2, 4, cz - 2, cx + 2, 24, cz + 2, "blue").box(cx - 1, 6, cz + 1, cx + 1, 22, cz + 3, "lime").box(cx - 3, 24, cz - 3, cx + 3, 27, cz + 3, "cream")
m.box(4, 1, 1, 76, 20, 2, "glass").box(1, 1, 4, 2, 20, 76, "glass")
for x in (14, 34, 54):
    m.box(x, 2, 8, x + 14, 12, 20, "cream").box(x + 2, 3, 19, x + 12, 9, 20, "navy3").box(x - 1, 12, 7, x + 15, 15, 21, "orange").box(x + 6, 15, 13, x + 8, 16, 15, "lime")

# 14. 焚化爐 Incinerator（規劃）
m = machine("incinerator", "焚化爐 Incinerator", 4, 4, 3, kind="ranch",
            sr2_ref=["fandom_SR2_Incinerator_Default.jpg", "fandom_SR2_Incinerator_AshTrough.jpg", "fandom_SR2_Incinerator_Plort_Collector.jpg"],
            notes="米白方框水槽，槽底是發紅的灰燼，中央一根發光的玻璃火柱（底座深藍、頂蓋米白）。灰燼槽升級時框加高；收集塔放在角落。",
            hotspots={"槽內": "丟進任何東西燒成灰燼", "火柱": "顯示燃燒中"},
            anim="火柱內火焰貼圖往上捲動＋火星粒子；燒東西時火柱變亮 0.5 秒")
m.box(0, 0, 0, 64, 10, 64, "cream").box(0, 0, 0, 64, 3, 64, "navy").box(4, 4, 4, 60, 10, 60, None).box(4, 3, 4, 60, 5, 60, "ash")
for i in range(7, 58, 6):
    for j in range(7 + (i % 12 == 1) * 3, 58, 9):
        m.box(i, 5, j, i + 2, 6, j + 2, "ember")
m.box(24, 5, 24, 40, 10, 40, "navy").cyl(32, 32, 5, 10, 40, "flame").cyl(32, 32, 2.8, 10, 40, "yellow").ring(32, 32, 5.5, 4.5, 10, 13, "metal").ring(32, 32, 5.5, 4.5, 24, 25, "metal")
m.cyl(32, 32, 7, 40, 44, "cream").cyl(32, 32, 4, 44, 46, "navy")
m.box(16, 6, 63, 48, 9, 64, "navy3").box(18, 7, 64, 46, 8, 64, "ember")

# 15. 筒倉 Silo（規劃）
m = machine("silo", "筒倉 Silo", 2, 2, 4, kind="ranch",
            sr2_ref=["fandom_SR2SiloTier1.jpg", "fandom_SR2SiloTier4.jpg"],
            notes="方形底座上的深色金屬圓筒，正面 4 個存取口（每個一格，對應一個儲存欄），頂部米白圓頂。等級越高，圓筒越高、存取口越多。",
            hotspots={"每個存取口": "存入／取出對應欄位"},
            anim="存入時對應存取口的萊姆綠環閃一下；頂部燈依填滿程度由綠變黃")
m.box(0, 0, 0, 32, 4, 32, "navy").box(1, 4, 1, 31, 5, 31, "lime").cyl(16, 16, 13, 5, 58, "navy2")
for y in (5, 18, 31, 44, 57):
    m.cyl(16, 16, 13.6, y, y + 2, "metal")
for y in (8, 21, 34, 47):
    m.box(11, y, 26, 21, y + 9, 30, "metal2").ring(16, 30, 4, 2.5, y + 1, y + 8, "lime")
    m.box(13, y + 2, 28, 19, y + 7, 30, "navy3").box(14, y + 3, 29, 18, y + 6, 31, "lime")
m.cyl(16, 16, 12, 58, 62, "cream").cyl(16, 16, 6, 62, 64, "cream2").box(15, 62, 15, 17, 64, 17, "lime")

# 16. 傳送器 Teleporter（規劃）
m = machine("teleporter", "傳送器 Teleporter", 3, 3, 1, kind="world",
            sr2_ref=["fandom_BlueTeleporterUnlinked.jpg"],
            notes="貼地的三爪平台：深藍中央圓盤＋三支米白爪臂＋中央發光核心（顏色＝傳送器顏色：藍、紫、灰、紅…）。",
            hotspots={"中央核心": "站上去傳送；手持另一端時右鍵連結"},
            anim="未連結：核心暗、慢閃；已連結：核心亮、上方有一圈上升的光環粒子")
m.cyl(24, 24, 11, 0, 4, "navy").cyl(24, 24, 9, 4, 5, "navy2").cyl(24, 24, 5, 4, 9, "cyan").cyl(24, 24, 3, 9, 10, "glass")
for ang in (90, 210, 330):
    a = math.radians(ang)
    for t in range(9, 23):
        x, z = 24 + math.cos(a) * t, 24 + math.sin(a) * t
        m.box(x - 2.5, 0, z - 2.5, x + 2.5, 3, z + 2.5, "cream")
    x, z = 24 + math.cos(a) * 21, 24 + math.sin(a) * 21
    m.box(x - 1.5, 3, z - 1.5, x + 1.5, 4, z + 1.5, "cyan")

# 17. 跨區儲物站 Warp Depot（規劃）
m = machine("warp_depot", "跨區儲物站 Warp Depot", 1, 1, 2, kind="world",
            sr2_ref=["fandom_BlueWarpDepotUnlinked.jpg"],
            notes="一根細立柱上的小終端：深藍機身、米白邊框、正面漩渦圖示螢幕。同色的兩台共用庫存。",
            hotspots={"正面螢幕": "存入／取出"},
            anim="螢幕漩渦旋轉；連結後螢幕邊框亮起對應顏色")
m.box(4, 0, 4, 12, 2, 12, "navy").box(7, 2, 7, 9, 10, 9, "metal").box(3, 10, 4, 13, 28, 13, "navy").box(3, 10, 12, 13, 28, 13, "cream")
m.box(5, 14, 12, 11, 24, 14, "navy3").box(7, 16, 13, 9, 22, 14, "cyan").box(6, 18, 13, 10, 20, 14, "cyan").box(4, 28, 5, 12, 30, 12, "cream2")

# 18. 無人機站 Drone Station（規劃）
m = machine("drone_station", "無人機站 Drone Station", 2, 2, 3, kind="ranch",
            sr2_ref=["fandom_SR2QuantumDrone.jpg", "fandom_DroneStationModule.jpg"],
            notes="圓形底座上的米白機身，兩側深色喇叭狀推進器，頂部全息投影（無人機待機時漂在上面）。",
            hotspots={"正面面板": "設定無人機任務", "頂部": "無人機停靠點"},
            anim="頂部全息投影緩慢旋轉；派出無人機時萊姆綠燈條往上流動")
m.cyl(16, 16, 15, 0, 4, "brown").cyl(16, 16, 13, 4, 6, "navy").box(8, 6, 9, 24, 30, 25, "cream").box(8, 6, 9, 24, 9, 25, "cream3")
m.box(12, 12, 24, 20, 22, 26, "navy2").box(14, 15, 25, 18, 19, 27, "lime").box(15, 6, 24, 17, 12, 26, "lime")
m.cyl(5, 17, 4.5, 8, 24, "navy").cyl(27, 17, 4.5, 8, 24, "navy").cyl(5, 17, 2.5, 8, 24, "metal").cyl(27, 17, 2.5, 8, 24, "metal")
m.box(10, 30, 10, 22, 33, 24, "cream2").box(11, 36, 13, 21, 44, 21, "cyan").box(13, 38, 15, 19, 42, 19, "glass")


# ---------------------------------------------------------------- 等角渲染（體素畫家演算法；左上光源）
def hex_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def render(m: M, s=4):
    g, names = m.voxels()
    W, H, D = g.shape
    c30, s30 = math.cos(math.radians(30)), math.sin(math.radians(30))

    def proj(x, y, z):
        return ((x - z) * c30 * s, (x + z) * s30 * s - y * s)

    pts = [proj(x, y, z) for x in (0, W) for y in (0, H) for z in (0, D)]
    minx, maxx = min(p[0] for p in pts), max(p[0] for p in pts)
    miny, maxy = min(p[1] for p in pts), max(p[1] for p in pts)
    pad = 12
    img = Image.new("RGB", (int(maxx - minx) + 2 * pad, int(maxy - miny) + 2 * pad), (40, 44, 56))
    dr = ImageDraw.Draw(img)
    ox, oy = -minx + pad, -miny + pad
    filled = g >= 0
    # 只畫看得到的面：+y（頂）、+z（正面，左側）、+x（右側）
    vis = []
    for axis, sh in ((1, "top"), (2, "front"), (0, "side")):
        nb = np.zeros_like(filled)
        sl = [slice(None)] * 3
        sl2 = [slice(None)] * 3
        sl[axis] = slice(0, -1)
        sl2[axis] = slice(1, None)
        nb[tuple(sl)] = filled[tuple(sl2)]
        face = filled & ~nb
        for x, y, z in zip(*np.nonzero(face)):
            vis.append((x + y + z, axis, x, y, z))
    vis.sort()
    shade = {1: 1.0, 2: 0.84, 0: 0.68}
    rng = np.random.default_rng(7)
    for _, axis, x, y, z in vis:
        name = names[g[x, y, z]]
        r, gg, b = hex_rgb(P[name])
        k = 1.0 if name in GLOW else shade[axis] * (1 + rng.uniform(-0.035, 0.035))
        col = (min(255, int(r * k)), min(255, int(gg * k)), min(255, int(b * k)))
        if axis == 1:
            q = [(x, y + 1, z), (x + 1, y + 1, z), (x + 1, y + 1, z + 1), (x, y + 1, z + 1)]
        elif axis == 2:
            q = [(x, y, z + 1), (x + 1, y, z + 1), (x + 1, y + 1, z + 1), (x, y + 1, z + 1)]
        else:
            q = [(x + 1, y, z), (x + 1, y, z + 1), (x + 1, y + 1, z + 1), (x + 1, y + 1, z)]
        dr.polygon([(px + ox, py + oy) for px, py in (proj(*p) for p in q)], fill=col)
    return img


def main():
    out = HERE / "previews"
    out.mkdir(exist_ok=True)
    data = {"meta": {"unit": "px，16 px = 1 格；x 右、y 上、z 正面；原點＝佔地左後下角",
                     "palette": P, "emissive": sorted(GLOW)}, "machines": []}
    tiles = []
    for m in MACHINES:
        img = render(m, s=4 if max(m.w, m.d) <= 3 else 3)
        img.save(out / f"{m.id}.png", optimize=True)
        tiles.append((m, img))
        data["machines"].append({
            "id": m.id, "name_zh": m.name_zh, "footprint_blocks": {"w": m.w, "d": m.d, "h": m.h},
            "kind": m.kind, "existing_block": m.existing, "sr2_refs": m.sr2_ref, "notes": m.notes,
            "hotspots": m.hotspots, "animation": m.anim,
            "ops": [{"op": o, "args": [round(float(v), 2) for v in a], "mat": c} for o, a, c in m.ops],
        })
    (HERE / "machines.json").write_text(json.dumps(data, ensure_ascii=False, indent=1), encoding="utf-8")
    # 總覽
    cw, ch, cols = 420, 400, 4
    rows = (len(tiles) + cols - 1) // cols
    sheet = Image.new("RGB", (cw * cols, ch * rows), (30, 33, 42))
    d = ImageDraw.Draw(sheet)
    for i, (m, img) in enumerate(tiles):
        im = img.copy()
        im.thumbnail((cw - 10, ch - 40))
        x, y = (i % cols) * cw, (i // cols) * ch
        sheet.paste(im, (x + (cw - im.width) // 2, y + 6))
        d.text((x + 8, y + ch - 30), f"{m.id}  {m.w}x{m.d}x{m.h}", fill="white")
    sheet.save(out / "_all.png", optimize=True)
    print("machines:", len(MACHINES))


if __name__ == "__main__":
    main()
