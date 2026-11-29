#!/usr/bin/env python3
"""mcslime art_spec_v7 — single source of truth for SR2 Batch 1-4 slime model specs.

Generates (run from repo root:  python3 docs/art_spec_v7/work/build_slime_specs.py):
  docs/art_spec_v7/slime_specs.json          machine-readable spec (palette / size / slots / largo)
  docs/art_spec_v7/SPECIES_TABLES.md         generated per-species tables (included by slime_models_plan.md)
  docs/art_spec_v7/largo_pair_matrix.md      all fusable pairs, slot conflicts and the resolution applied
  docs/art_spec_v7/palette_swatches.png      colour swatches per species (main..ink)

Coordinates: model pixels, Pink shell = 12 x 12 x 12, origin = bottom centre.
Anchors are given in body-relative form (azimuth deg, h = height / 12) so they follow the deformable mesh
and scale with Largo (1.8x) automatically.  azimuth 0 = face front, +90 = slime's left (viewer's right), 180 = back.
"""
from __future__ import annotations

import colorsys
import itertools
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "docs" / "art_spec_v7"

# ---------------------------------------------------------------- colour helpers

def hx(c: str):
    c = c.lstrip("#")
    return tuple(int(c[i:i + 2], 16) / 255 for i in (0, 2, 4))


def to_hex(rgb):
    return "#" + "".join(f"{max(0, min(255, round(v * 255))):02X}" for v in rgb)


def hsv(c):
    return colorsys.rgb_to_hsv(*hx(c))


def from_hsv(h, s, v):
    return to_hex(colorsys.hsv_to_rgb(h % 1.0, max(0, min(1, s)), max(0, min(1, v))))


def cool_shift(h, deg):
    """Shift hue toward blue (240 deg) by at most `deg` (art_spec §1.2: shadows <= 10 deg cooler)."""
    hd = h * 360
    d = ((240 - hd + 540) % 360) - 180
    step = max(-deg, min(deg, d))
    return ((hd + step) % 360) / 360


def derive(icon_main: str, *, neutral=False, v_floor=0.75, s_gain=1.3, s_cap=0.88):
    """Calibrate a wiki icon colour to in-game mcslime body colour and derive the 4-6 step ramp.

    Calibration measured on Pink: icon #F45D8C (H341 S62 V96)  ->  SlimeFace.PINK_BODY #FF2F78 (H339 S82 V100)
    i.e. saturation x1.3 (cap .88), value +4%.  Neutral (grey/brown) species keep their saturation.
    """
    h, s, v = hsv(icon_main)
    if not neutral:
        s = min(s_cap, s * s_gain)
    v = max(v_floor, min(1.0, v + 0.04))
    return {
        "sheen":   from_hsv(h, s * 0.15, 1.0),                       # top gloss layer (Pink #FFE0EC)
        "light":   from_hsv(h, s * 0.45, min(1, v + 0.08)),          # bounce / rim / halo (Pink #FFA6C6)
        "main":    from_hsv(h, s, v),
        "shadow":  from_hsv(cool_shift(h, 6), min(1, s * 1.05), v * 0.80),
        "core":    from_hsv(cool_shift(h, 8), min(1, s * 1.08), v * 0.66),
        "outline": from_hsv(cool_shift(h, 10), min(1, s * 1.1), v * 0.50),
        "ink":     from_hsv(h, min(0.86, s + 0.12) if not neutral else min(0.6, s + 0.25), 0.28),
        "mouthIn": mix(from_hsv(h, min(0.86, s + 0.08) if not neutral else 0.45, 0.43), "#5A0F24", 0.5),  # SR2 mouths stay maroon (art_spec §2.6.4)
    }


def mix(c1, c2, t):
    a, b = hx(c1), hx(c2)
    return to_hex(tuple(x + (y - x) * t for x, y in zip(a, b)))


# ---------------------------------------------------------------- slots
SLOTS = {
    "CROWN":    "頭頂中央（h 0.88–1.05，方位任意）：棘刺、晶簇、花冠、背鰭、火焰、蜂巢",
    "EARS":     "頭頂兩側（h 0.80–0.98，方位 ±35–60°）：貓耳、兔耳、蝙蝠耳、熊耳",
    "ANTENNAE": "頭頂前方（h 0.92–1.0，方位 ±0–25°）：觸角、誘餌燈",
    "WINGS":    "身側後方（h 0.50–0.75，方位 ±95–130°）：昆蟲翅、蝙蝠翼、蝶翼",
    "TAIL":     "背後（h 0.15–0.50，方位 180°）：貓尾、蓬尾、環尾、尾鰭",
    "FACE":     "臉部附加（由 SlimeFace 繪製）：眼型、獠牙、劍齒、鬍鬚、面罩、貓嘴",
    "PATTERN":  "外殼貼圖疊層（第二張 64×64 overlay）：條紋、裂紋、馬賽克、雙色漩渦",
    "CORE":     "內核材質／自發光",
    "AURA":     "加法光暈／粒子／殘影（RenderType.eyes 或粒子）",
    "BASE":     "貼地一圈（h 0–0.18）：蛋白裙、雲朵、碎石、晶片、胸鰭、漣漪",
    "BELT":     "腰部赤道環（h 0.30–0.45）：土星環",
}

# ---------------------------------------------------------------- species data
# size: body scale vs Pink (xz, y); hitbox in blocks (Pink 0.75 x 0.75); hover = blocks above ground (fliers)
# slots: slot -> dict(kind, shape, anchor, size px (w,h,d) on Pink scale, colours, notes)
# prio: per-slot priority used by the Largo resolver (higher wins); computed from SLOT_PRIORITY below.

S = {}

def species(key, **kw):
    S[key] = kw


species("tabby", batch=1, name_zh="虎斑史萊姆", sr2=True, icon="icons/tabby_slime_sr2.png",
        refs=["icons/tabby_slime_sr2.png", "icons/tabby_gordo_sr2.png", "steam/sr2_steam_07.jpg（近景白色貓耳 Largo：耳朵比例）"],
        icon_main="#979E9F", neutral=True, v_floor=0.68,
        size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Meat", fav="Stony Hen", behaviour="Steal（叼走不吃的食物）、Pounce（撲向玩家）",
        slots={
            "EARS": dict(kind="POINTED", shape="貓耳：底 3.2×高 3.0×厚 1.0 的三角錐（2 段倒角），內耳 1.8×1.8 淺粉灰", anchor=(48, 0.90), tilt="外傾 15°、後仰 8°", color="main / 內耳 #D9C3C3"),
            "TAIL": dict(kind="LONG", shape="細長貓尾：6 節 1.6×1.6 圓角盒鏈，總長 9，上翹 S 形，帶 3 道深灰環紋", anchor=(180, 0.25), anim="sin 擺動 1.2 Hz ±25°", color="main + shadow 環紋"),
            "PATTERN": dict(kind="STRIPES", shape="頭頂到背部 5 道深灰虎斑（寬 1–1.5 px，前額 3 道短紋）", color="outline 60%"),
            "FACE": dict(kind="CAT_MOUTH", shape="貓嘴「ω」：mouthX 0、mouthW 1.6，嘴線用 2 段相連弧；開心時瞇眼（預設 happy）"),
        })

species("rock", batch=1, name_zh="岩石史萊姆", sr2=True, icon="icons/rock_slime_sr2.png",
        refs=["icons/rock_slime_sr2.png", "icons/rock_gordo_sr2.png", "steam/sr2_steam_05.jpg（晶石與岩刺質感參考）"],
        icon_main="#4F70C3", size=(1.0, 0.95), hitbox=(0.75, 0.72),
        diet="Veggie", fav="Heart Beet", behaviour="滾動衝撞，碰到會受傷",
        extra_colors={"rock": "#556170", "rockLight": "#6F809A", "rockDark": "#303C55"},
        slots={
            "CROWN": dict(kind="RING", shape="7 根岩刺：中央 1 根高 5、周圍 6 根高 3–4，底寬 2.5–3，四面錐＋1 px 倒角；平頂碎面（低多邊形感）", anchor=(0, 1.0), ring_r=3.0, color="rock / rockLight 頂面 / rockDark 底"),
            "BASE": dict(kind="ITEMS", shape="左右下側各 1 塊岩塊（2.5×2×2），像小手", anchor=(110, 0.12), color="rock"),
            "FACE": dict(kind="EYE_BAR", shape="橫條眼：eyeR 0.5 改為 1.6×0.7 圓角矩形（濃眉沉眼），mouthW 1.2 平直 mouthCurve 0", ),
        })

species("phosphor", batch=1, name_zh="磷光史萊姆", sr2=True, icon="icons/phosphor_slime_sr2.png",
        refs=["icons/phosphor_slime_sr2.png", "icons/phosphor_gordo_sr2.png", "steam/sr2_steam_11.jpg（觸角＋昆蟲翅 Largo，雷暴夜光）", "steam/sr2_steam_01.jpg"],
        icon_main="#787CE1", size=(0.92, 0.92), hitbox=(0.7, 0.7), hover=1.2,
        diet="Fruit", fav="Cuberry", behaviour="夜行；白天在陽光下會蒸發（需遮蔽）；飛行",
        emissive={"coreGlow": "#F3E2B8", "night": True},
        slots={
            "ANTENNAE": dict(kind="PAIR", shape="2 根細觸角：0.5×0.5 鏈 4 節，長 4，末端 1.4 直徑發光球", anchor=(14, 0.97), color="light / 球 coreGlow（emissive）"),
            "WINGS": dict(kind="INSECT", shape="1 對半透明橢圓翅：5×3.5 平面四邊形（雙面），alpha 45%，邊緣 light", anchor=(115, 0.70), anim="拍動 9 Hz ±35°", color="#C9C6F2 alpha .45"),
            "CORE": dict(kind="GLOW", shape="內核換成發光奶油黃球（直徑 7，正面可見），夜間 eyes 層亮度 1.0、白天 0.35", color="coreGlow"),
            "AURA": dict(kind="SOFT_GLOW", shape="夜間 halo 常開，顏色 coreGlow，脈動 0.5 Hz", color="coreGlow"),
        })

species("cotton", batch=1, name_zh="棉花史萊姆", sr2=True, icon="icons/cotton_slime_sr2.png",
        refs=["icons/cotton_slime_sr2.png", "icons/cotton_gordo_sr2.png", "steam/sr2_steam_02.jpg（兔耳 Largo）", "steam/sr2_steam_03.jpg（發光兔耳 Largo）", "steam/sr2_steam_09.jpg"],
        icon_main="#ECC473", size=(0.95, 0.95), hitbox=(0.72, 0.72),
        diet="Veggie", fav="Water Lettuce", behaviour="超高跳躍（跳躍高度 ×2）",
        slots={
            "EARS": dict(kind="LONG", shape="長兔耳：2 節（2.2×5 + 1.8×3），總高 8，上半段可彎折 20°；內耳 light", anchor=(30, 0.95), anim="跳躍時後甩", color="main / 內耳 light"),
            "TAIL": dict(kind="PUFF", shape="棉花球尾：直徑 3.5 的雙階倒角立方，比 main 亮一階", anchor=(180, 0.22), color="light"),
            "FACE": dict(kind="WHISKERS", shape="鬍鬚 2×3 條（每側 3 條，0.12 寬，長 2.2）＋ 2 顆兔門牙（張嘴時）", color="ink"),
        })

species("angler", batch=2, name_zh="鮟鱇史萊姆", sr2=True, icon="icons/angler_slime_sr2.png",
        refs=["icons/angler_slime_sr2.png", "ingame/AnglerEating1.png", "ingame/AnglerEating2.png", "ingame/HappyAnglerSlime.png",
              "ingame/AnglerStunned.png", "ingame/FeralAngler.png", "ingame/AnglerSparkle.png（Angler×Phosphor Largo）", "steam/sr2_steam_10.jpg"],
        icon_main="#319EE9", size=(1.05, 0.95), hitbox=(0.8, 0.72),
        diet="Meat", fav="Sea Hen", behaviour="誘餌燈閃光使玩家暫時眩光；張大口吞雞",
        emissive={"lure": "#FFC23A", "lureCore": "#FFF4C8"},
        extra_colors={"fin": "#2055AB", "finDark": "#243D6D", "mouthRed": "#C3243A"},
        slots={
            "ANTENNAE": dict(kind="SINGLE", shape="誘餌燈：從額頭前上方伸出 1 根彎桿（0.5 粗、長 5，2 段 30° 前彎），末端 2.2 八角發光球（core lureCore）", anchor=(0, 0.96), color="fin 桿 / lure（emissive，eyes 層）"),
            "CROWN": dict(kind="CENTER", shape="背鰭：沿頭頂中線從前到後的扇形鰭 7×3.5×0.8，3 道鰭條，深藍", anchor=(180, 1.0), color="fin / finDark"),
            "TAIL": dict(kind="FIN", shape="尾鰭：Y 形 4×3.5×0.6 平板，後方", anchor=(180, 0.30), anim="擺動 1.5 Hz ±15°", color="fin"),
            "BASE": dict(kind="ITEMS", shape="兩片胸鰭 2.5×1.5×0.5，下側斜貼", anchor=(110, 0.10), color="fin"),
            "FACE": dict(kind="BIG_MOUTH", shape="嘴寬係數 ×1.35；O 嘴內 mouthRed，上緣 4 顆小尖牙（teeth 0.6 預設）", color="mouthIn = #5A0F24, 牙 #FFF6E8"),
        })

species("batty", batch=2, name_zh="蝙蝠史萊姆", sr2=True, icon="icons/batty_slime_sr2.png",
        refs=["icons/batty_slime_sr2.png", "icons/batty_gordo_sr2.png", "steam/sr2_steam_03.jpg（紫色 Batty Largo：大耳）"],
        icon_main="#6537A5", size=(0.92, 0.92), hitbox=(0.7, 0.7), hover=1.0,
        diet="Fruit", fav="Pomegranite", behaviour="倒掛洞頂、俯衝嚇人；夜行飛行",
        emissive={"eye": "#FF4A5E"},
        slots={
            "EARS": dict(kind="POINTED_TALL", shape="大蝙蝠耳：底 3.5×高 4.5，薄 0.8，內耳 #D06981", anchor=(40, 0.92), color="main / 內 #D06981"),
            "WINGS": dict(kind="BAT", shape="蝙蝠翼：3 根骨（0.4 粗）＋翼膜，展開 6×4，膜 shadow 色 alpha 90%，扇形 3 尖", anchor=(105, 0.62), anim="拍動 6 Hz ±40°；停棲時收合", color="shadow 膜 / outline 骨"),
            "FACE": dict(kind="GLOW_EYES_FANGS", shape="紅色發光小眼（eye，emissive，eyeR 0.55）＋ 2 顆小獠牙（0.35×0.55 白三角，嘴兩側下緣）", color="eye / 牙 #FFF0F4"),
        })

species("flutter", batch=2, name_zh="蝴蝶史萊姆", sr2=True, icon="icons/flutter_slime_sr2.png",
        refs=["icons/flutter_slime_sr2.png", "icons/flutter_gordo_sr2.png", "steam/sr2_steam_01.jpg（中央蝶翼）"],
        icon_main="#E95239", size=(0.9, 0.9), hitbox=(0.68, 0.68), hover=1.5,
        diet="Nectar", fav="Moondew Nectar", behaviour="只吃花蜜；飛行；Largo 翅膀會染成另一親代顏色（SR2 Wiki 原文）",
        extra_colors={"wingVein": "#302B49", "wingInner": "#F0A370"},
        slots={
            "ANTENNAE": dict(kind="PAIR_LONG", shape="2 根細長捲觸角：0.45 粗，長 6，末端向外捲 1 圈（6 節）", anchor=(18, 0.97), color="wingVein"),
            "WINGS": dict(kind="BUTTERFLY", shape="蝶翼：上翅 5×4.5、下翅 3.5×3，平面雙面；黑色翅脈（wingVein 0.4 px）＋ 內側 wingInner 漸層 ＋ 邊緣 3 個白點", anchor=(120, 0.66), anim="拍動 4 Hz ±50°", color="main / wingInner / wingVein"),
            "PATTERN": dict(kind="RIM", shape="身體下半部亮橘漸層（wingInner 30%）", color="wingInner"),
        })

species("ringtail", batch=2, name_zh="環尾史萊姆", sr2=True, icon="icons/ringtail_slime_sr2.png",
        refs=["icons/ringtail_slime_sr2.png", "icons/ringtail_gordo_sr2.png", "youtube/ringtail_8PO9nCrpzOY.jpg（3D 側面：直立膠囊尾＋石化對照）", "youtube/ringtail_rHj-enyAU1k.jpg（實機背面：尾巴位置）", "youtube/ringtail_CtvFroyB0GE.jpg（實機正面近景）", "youtube/ringtail_eekNd-TvUEY.jpg（夜間＋石化）", "youtube/ringtail_qwG9lf2HenA.jpg（實機）", "youtube/ringtail_Y1E8MzFJx6k.jpg（官方插畫）"],
        icon_main="#734C37", neutral=True, v_floor=0.58,
        size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Everything", fav="—", behaviour="夜間偷竊；白天石化（Petrification：貼圖換石灰色、停止形變）",
        extra_colors={"muzzle": "#B78C6C", "mask": "#493124", "stone": "#8C8C8C"},
        slots={
            "EARS": dict(kind="ROUND", shape="圓熊耳：2.6×2.4×1.0 雙階倒角，內耳 muzzle", anchor=(45, 0.90), color="main / muzzle"),
            "TAIL": dict(kind="HUGE_BUSHY", shape="直立膠囊大尾：從背後下方往上立起，長 11（≈ 身高 0.9）、截面直徑 5（兩端圓頭），向後傾 15°、不越過頭頂；4 道 mask 色環（等距）", anchor=(180, 0.30), anim="慢擺 0.6 Hz ±10°；石化時凍結", color="main / mask 環"),
            "FACE": dict(kind="MASK", shape="浣熊眼罩：橫跨兩眼 9×2.2 深色帶（PATTERN 層繪製）＋ 下半臉 muzzle 色口吻區（橢圓 7×4）", color="mask / muzzle"),
            "PATTERN": dict(kind="PETRIFY", shape="日間石化：整體換 stone 色階、加 1 px 裂紋，SlimeBodyMesh 形變凍結", color="stone"),
        })

species("boom", batch=3, name_zh="爆炸史萊姆", sr2=True, icon="icons/boom_slime_sr2.png",
        refs=["icons/boom_slime_sr2.png", "icons/boom_gordo_sr2.png", "steam/sr2_steam_06.jpg（左側紅色爆炸史萊姆＋爆炸）"],
        icon_main="#EC2E31", size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Meat", fav="Briar Hen", behaviour="充能 → 爆炸擊退，之後暈眩",
        emissive={"crack": "#FFDF5C"},
        slots={
            "PATTERN": dict(kind="CRACKS", shape="全身黃色發光裂紋（0.8 px 寬，分支網狀，約 14 條），充能時亮度 0.4→1.0、閃爍 6 Hz", color="crack（emissive overlay，eyes 層）"),
            "FACE": dict(kind="WIDE_EYES", shape="大白眼：eyeR 1.1 白色圓＋ 0.5 黑瞳（驚嚇感），暈眩時瞳孔畫螺旋", color="白 #FFF8EE / 瞳 ink"),
            "AURA": dict(kind="SPARK", shape="充能粒子：黃色小火花＋爆炸後 2 秒煙圈", color="crack"),
        })

species("rad", batch=3, name_zh="輻射史萊姆", sr2=False, icon="icons/rad_slime_sr1.png",
        refs=["icons/rad_slime_sr1.png", "icons/rad_gordo_sr1.png", "（SR2 尚未收錄：依 SR1 造型以 SR2 材質重製）"],
        icon_main="#158B16", size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Veggie", fav="Oca Oca", behaviour="輻射光環：靠近玩家造成輻射傷害",
        emissive={"aura": "#5AFF9C", "mouth": "#9CFF2E"},
        extra_colors={"blotch": "#3ED364"},
        slots={
            "PATTERN": dict(kind="BLOTCH", shape="不規則亮綠斑塊 6–8 塊（blotch），像放射性黏液", color="blotch"),
            "CORE": dict(kind="GLOW", shape="內核螢光綠（aura），夜間發光", color="aura"),
            "AURA": dict(kind="RAD_SHELL", shape="輻射球殼：半徑 1.45× 外殼的透明綠球（eyes 層 alpha 25%）＋ 外緣一圈亮環，旋轉 0.2 Hz", color="aura"),
            "FACE": dict(kind="GLOW_MOUTH", shape="張嘴時嘴內發光（mouth emissive）", color="mouth"),
        })

species("crystal", batch=3, name_zh="水晶史萊姆", sr2=True, icon="icons/crystal_slime_sr2.png",
        refs=["icons/crystal_slime_sr2.png", "icons/crystal_gordo_sr2.png", "steam/sr2_steam_05.jpg（紅色史萊姆旁的藍色晶簇）"],
        icon_main="#5247C2", size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Veggie", fav="Odd Onion", behaviour="身旁生成晶刺陷阱",
        extra_colors={"crystal": "#5DCBC7", "crystalDeep": "#1470CB", "glint": "#FF8A3C"},
        slots={
            "CROWN": dict(kind="RING", shape="晶簇冠：6–8 根六角柱晶（1.6–2.2 粗，高 3–5.5），放射狀外傾 20–35°，半透明 crystal→crystalDeep 漸層＋ 1 px glint 橘色底邊", anchor=(0, 1.0), ring_r=3.2, color="crystal / crystalDeep / glint"),
            "BASE": dict(kind="ITEMS", shape="下緣 3–4 根小晶刺（高 2）斜插", anchor=(140, 0.10), color="crystal"),
            "AURA": dict(kind="GLINT", shape="晶尖閃光粒子（每 3 秒一次）", color="#E8FFFF"),
        })

species("hunter", batch=3, name_zh="獵人史萊姆", sr2=True, icon="icons/hunter_slime_sr2.png",
        refs=["icons/hunter_slime_sr2.png", "icons/hunter_gordo_sr2.png", "youtube/hunter_i1d99_x40nA.jpg（SR1 實機背面：頭罩繞頭一圈、耳朵）", "youtube/hunter_7U-MQIHgT5E.jpg（SR1 實機正面）", "youtube/hunter_PG7ZEaSLKKI.jpg（SR1 Hunter Largo）", "youtube/hunter_LG7begUB9Zc.jpg（SR2 實機）", "youtube/hunter_vQ1R8jD2z94.jpg（SR2 Gordo）", "youtube/hunter_zEpGFBpc8os.jpg（隱身狀態，草叢中）"],
        icon_main="#84594F", neutral=True, v_floor=0.58,
        size=(1.05, 1.0), hitbox=(0.8, 0.75),
        diet="Meat", fav="Roostro", behaviour="隱身（Cloak）：靠近獵物時身體 alpha→0.12，只剩發光杏眼；野性會傳給 Largo",
        emissive={"eye": "#E8D45E"},
        extra_colors={"mask": "#2F3246", "maskDark": "#23272F"},
        slots={
            "EARS": dict(kind="POINTED_TUFT", shape="山貓耳：底 3×高 4，頂端 0.5×2 黑毛簇", anchor=(46, 0.92), color="mask / 簇 maskDark"),
            "TAIL": dict(kind="LONG", shape="短粗尾：4 節 2×2，長 6，3 道 mask 環", anchor=(180, 0.25), color="main / mask"),
            "FACE": dict(kind="ALMOND_EYES_MASK", shape="大杏眼：2.4×1.4 黃色發光杏仁形（eye，emissive）＋ 0.4 直立瞳；額頭到眼的 mask 頭罩，寬 2.5 px 的帶子繞頭一整圈（背面也看得到，PATTERN 繪製）", color="eye / mask"),
            "AURA": dict(kind="CLOAK", shape="隱身：外殼、內核、飾件 alpha 漸變到 0.12；只留眼睛", color="—"),
        })

species("fire", batch=4, name_zh="火焰史萊姆", sr2=True, icon="icons/fire_slime_sr2.png",
        refs=["icons/fire_slime_sr2.png", "icons/fire_plort_sr2.png"],
        icon_main="#EC2E31", size=(1.0, 1.0), hitbox=(0.75, 0.75), largo=False,
        diet="Ash", fav="—", behaviour="只吃灰燼；離開灰燼槽會熄滅；接觸點燃；不能成為 Largo（鐵律）",
        emissive={"flame": "#F7780D", "flameCore": "#FDD059"},
        slots={
            "CROWN": dict(kind="FLAME", shape="火焰冠：從身體後上方包覆的火舌（3 層 billboard 四邊形，外 flame、內 flameCore），總高 +7，頂端 1 顆跳躍火星", anchor=(180, 0.9), color="flame / flameCore（emissive）"),
            "AURA": dict(kind="FLAME_SHELL", shape="全身火焰光暈 halo ×1.6 強度＋上升火星粒子", color="flame"),
            "CORE": dict(kind="GLOW", shape="內核 flameCore 發光", color="flameCore"),
        })

species("quantum", batch=4, name_zh="量子史萊姆", sr2=False, icon="icons/quantum_slime_sr1.png",
        refs=["icons/quantum_slime_sr1.png", "icons/quantum_gordo_sr1.png", "（SR2 尚未收錄：依 SR1 造型以 SR2 材質重製）"],
        icon_main="#E0C344", size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Fruit", fav="Phase Lemon", behaviour="產生「幽靈」殘影並瞬移到殘影位置",
        emissive={"ghost": "#FFF772"},
        extra_colors={"swirl": "#AF6D1C"},
        slots={
            "PATTERN": dict(kind="SWIRL", shape="頭頂 1 個琥珀色漩渦紋（swirl，半徑 3）＋ 身體半透明度提高 15%", color="swirl"),
            "BASE": dict(kind="SKIRT", shape="底部波紋流痕：3 段向下滴落的扁平波紋盤（寬 1.3× 身體，高 1）", anchor=(0, 0.0), color="shadow"),
            "AURA": dict(kind="GHOST", shape="殘影：同網格以 ghost 色、alpha 30% 偏移 0.5–1.5 格繪製 1–2 隻，0.5 秒淡出", color="ghost"),
        })

species("dervish", batch=4, name_zh="旋風史萊姆", sr2=True, icon="icons/dervish_slime_sr2.png",
        refs=["icons/dervish_slime_sr2.png", "icons/dervish_gordo_sr2.png", "steam/sr2_steam_09.jpg（左上土星環＋龍捲風）"],
        icon_main="#7E4A89", size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Fruit", fav="Prickle Pear", behaviour="乘龍捲風高速移動",
        extra_colors={"ring": "#8B86A9", "ringDark": "#573C5D"},
        slots={
            "BELT": dict(kind="SATURN_RING", shape="土星環：外徑 1.75×身體、內徑 1.05×、厚 1.2 的扁環（32 段），上面 ring、下面 ringDark，2 道同心深紋；繞 y 軸自轉 0.5 Hz", anchor=(0, 0.38), color="ring / ringDark"),
            "PATTERN": dict(kind="BANDS", shape="身體 2 道水平深紫帶（像行星帶）", color="shadow"),
            "AURA": dict(kind="CYCLONE", shape="移動時腳下白色旋風粒子柱（高 2 格）", color="#F0F0FF"),
        })

species("tangle", batch=4, name_zh="藤蔓史萊姆", sr2=True, icon="icons/tangle_slime_sr2.png",
        refs=["icons/tangle_slime_sr2.png", "icons/tangle_gordo_sr2.png", "steam/sr2_steam_03.jpg（左上綠色頭頂花）", "youtube/tangle_G_D0GkBS2yw.jpg（3D 三隻：花瓣層次）", "youtube/tangle_lqHzXPCKKHI.jpg（實機）", "youtube/tangle_pjpV8b1TbtE.jpg（3D）"],
        icon_main="#26D083", size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Meat", fav="Painted Hen", behaviour="甩出藤蔓抓取物品",
        extra_colors={"petal": "#F3C635", "petalLight": "#EBE469", "vine": "#358752"},
        slots={
            "CROWN": dict(kind="CENTER", shape="頭頂大花：2 層，外層 6 片葉綠色長葉（3.5×1.6×0.4）、內層 6 片黃花瓣（3×1.8×0.4），兩層錯開 30°、幾乎平貼頭頂（上仰 10°），花心 2 直徑 vine 色", anchor=(0, 1.0), color="petal / petalLight / vine"),
            "AURA": dict(kind="VINES", shape="抓取時從身體甩出 2–3 條藤蔓（0.6 粗貝茲鏈 12 節，帶葉）", color="vine"),
            "FACE": dict(kind="WIDE_SMILE", shape="寬笑：mouthW 2.4、mouthCurve 0.9、mouthX 0（原作 caption：wide smile）", color="ink"),
        })

species("mosaic", batch=4, name_zh="馬賽克史萊姆", sr2=False, icon="icons/mosaic_slime_sr1.png",
        refs=["icons/mosaic_slime_sr1.png", "icons/mosaic_gordo_sr1.png", "（SR2 尚未收錄：依 SR1 造型以 SR2 材質重製）"],
        icon_main="#336396", size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Veggie", fav="Silver Parsnip", behaviour="玻璃磚反光造成眩光／傷害",
        extra_colors={"tileA": "#65E58A", "tileB": "#E1A861", "tileC": "#2F9196", "tileD": "#2F308C", "glass": "#C0F1F2"},
        slots={
            "PATTERN": dict(kind="TILES", shape="全身彩色玻璃磚：3×3～4×4 px 不規則多邊形磚，tileA–D 隨機 + 1 px glass 白縫；外殼 alpha 提高到 75%", color="tileA–D / glass"),
            "AURA": dict(kind="GLINT", shape="四角星閃光（2 個，左上與右下，每 1.5 秒交替）", color="#FFFFFF"),
        })

species("saber", batch=4, name_zh="劍齒史萊姆", sr2=True, icon="icons/saber_slime_sr2.png",
        refs=["icons/saber_slime_sr2.png", "icons/saber_gordo_sr2.png", "icons/saber_sketch_sr1.png", "youtube/saber_yevHIZWwBL0.jpg（官方 3D 主視覺：劍齒、眉丘）", "youtube/saber_tTuGuDD7Ta8.jpg（Gordo 3D 近景）"],
        icon_main="#C89A68", neutral=True, v_floor=0.75,
        size=(1.08, 1.0), hitbox=(0.82, 0.75),
        diet="Meat", fav="Thundercluck", behaviour="高敏捷撲擊；會叼起食物",
        extra_colors={"muzzle": "#9C6F44", "tusk": "#F4E6CC", "tuskShade": "#C9B48F"},
        slots={
            "FACE": dict(kind="TUSKS", shape="2 根劍齒：從上唇兩端（mouthX ±0.9）往下垂在下唇外側，0.9 粗、長 3.5、微內彎錐體；眼睛上方 2 個小眉丘（1.4×0.6×0.5 的凸塊，main 亮一階）；下半臉 muzzle 色口吻。3D 原作沒有耳朵（圖示上像耳朵的是眉丘）", color="tusk / tuskShade / muzzle"),
            "PATTERN": dict(kind="STRIPES", shape="背部 3 道短 muzzle 色條紋（SR1 劍齒虎紋）", color="muzzle"),
        })

species("yolky", batch=4, name_zh="蛋黃史萊姆", sr2=True, icon="icons/yolky_slime_sr2.png",
        refs=["icons/yolky_slime_sr2.png", "icons/yolky_plort_sr2.png", "youtube/yolky_KTF6gDR0SiQ.jpg（3D 側面：蛋白裙厚度）", "youtube/yolky_po3N6ef4kTA.jpg（3D 正面：琥珀蛋黃）", "youtube/yolky_rpBA8xMO8Ik.jpg（實機）", "youtube/yolky_2BuvC4JI47g.jpg（實機）", "youtube/yolky_o21iNNxiUjc.jpg（實機群體）"],
        icon_main="#F0A830", size=(0.95, 0.85), hitbox=(0.72, 0.6), largo=False,
        diet="None", fav="—", behaviour="從雞窩出生、不進食；讓附近母雞產下巨蛋；不能成為 Largo（使用者 2026-11-29 決定，同原作）",
        emissive={"warm": "#FFE680"},
        extra_colors={"white": "#FFF3CB", "whiteEdge": "#F6DD89"},
        slots={
            "BASE": dict(kind="SKIRT", shape="荷包蛋白裙：直徑 1.9×蛋黃、厚 1.2、外緣圓角半徑 0.6 的不規則扁圓盤（12 段外緣隨機 ±0.6），white，外緣 whiteEdge；蛋黃是半透明琥珀色圓頂，只有兩顆小黑點眼、平常不畫嘴", anchor=(0, 0.0), color="white / whiteEdge"),
            "CORE": dict(kind="GLOW", shape="溫暖金色蛋黃核（warm，弱發光 0.4）", color="warm"),
            "FACE": dict(kind="SLEEPY", shape="預設 happy 瞇眼＋ mouthW 1.2", color="ink"),
        })

species("twin", batch=4, name_zh="雙子史萊姆", sr2=True, icon="icons/twin_slime_sr2.png",
        refs=["icons/twin_slime_sr2.png", "icons/twin_gordo_sr2.png", "youtube/twin_sNGHsa9tA98.jpg（官方 3D：新月分色、公轉球）", "youtube/twin_WYNMekGNwGI.jpg（右側 3D）"],
        icon_main="#EF4355", size=(1.0, 1.0), hitbox=(0.75, 0.75),
        diet="Fruit", fav="Polaricherry", behaviour="雙子傳送門：在兩個相位間切換",
        extra_colors={"blue": "#78D2F7", "blueDeep": "#3FA8E8", "orbPale": "#E8F6FF"},
        slots={
            "PATTERN": dict(kind="SPLIT_SWIRL", shape="紅身體＋一側淡青色新月：分界是從頭頂偏右往下的弧線，青色約佔身體 35%（貼圖 overlay，分界 1 px 柔邊）；眼睛一顆在紅區、一顆在青區，青區的眼睛用紅色、紅區的用藍色", color="main / blue / blueDeep"),
            "AURA": dict(kind="ORBITERS", shape="2 顆小球（直徑 2.5，一顆 main 紅、一顆 orbPale 淡白藍，有高光）繞身體公轉 0.4 Hz，高度 h 0.9 與 0.3 交錯；相位切換時互換顏色", color="main / blue"),
        })

species("sloomber", batch=4, name_zh="睡眠史萊姆", sr2=True, icon="icons/sloomber_slime_sr2.png",
        refs=["icons/sloomber_slime_sr2.png", "icons/sloomber_gordo_sr2.png", "steam/sr2_steam_08.jpg（夢境色調參考）", "youtube/sloomber_evcJbHD397A.jpg（3D 鐘形側面）", "youtube/sloomber_dYgyOjZSFjc.jpg（實機近景）", "youtube/sloomber_VBSTS6yFiuA.jpg（實機群體）", "youtube/sloomber_T7GHqmXT9Vg.jpg（實機）", "youtube/sloomber_RzcZ3pWjVnw.jpg（實機）", "youtube/sloomber_6aLiwRAJRa8.jpg（夜間群體）"],
        icon_main="#DEAFFF", size=(1.0, 1.15), hitbox=(0.75, 0.85),
        diet="Meat", fav="Candied Hen", behaviour="睡眠光環（Sleep Aura）：使附近生物昏睡",
        emissive={"sparkle": "#FFFFFF", "dream": "#F4A3FC"},
        extra_colors={"cloud": "#EFCBFF", "cloudShade": "#AE97F3", "topBlue": "#99B5FF"},
        slots={
            "BASE": dict(kind="SKIRT", shape="夢雲：底部 7–9 顆雲朵球（直徑 2.5–4）環繞，cloud → cloudShade", anchor=(0, 0.05), color="cloud / cloudShade"),
            "PATTERN": dict(kind="GRADIENT", shape="身體上藍（topBlue）→ 下粉（dream）垂直漸層；鐘形（水母狀）：頂部 DOME_UP ×1.6、外殼不透明度 −10%", color="topBlue / dream"),
            "AURA": dict(kind="SLEEP", shape="四角星 sparkle 與「z」粒子；Sleep Aura 半徑 4 格淡紫光暈（eyes 層 alpha 15%）", color="sparkle / dream"),
            "FACE": dict(kind="SLEEPY", shape="預設 sleeping 表情（eyeOpen 0、eyeArc −0.8）", color="ink"),
        })

# fix the rock BASE anchor typo-safe
S["rock"]["slots"]["BASE"]["anchor"] = (110, 0.12)

# ---------------------------------------------------------------- existing species (for pair matrix completeness)
EXISTING = {
    "pink": dict(slots={}, largo=True),
    "honey": dict(slots={"CROWN": dict(kind="CENTER", shape="3 格六角蜂巢冠（已實作）")}, largo=True),
}

# ---------------------------------------------------------------- Largo resolver
# Per-slot priority: earlier in list = higher priority (wins shape).  Ties never happen because lists are total.
SLOT_PRIORITY = {
    "CROWN":    ["fire", "crystal", "rock", "tangle", "honey", "angler"],
    "EARS":     ["cotton", "batty", "hunter", "tabby", "ringtail"],
    "ANTENNAE": ["angler", "flutter", "phosphor"],
    "WINGS":    ["flutter", "batty", "phosphor"],
    "TAIL":     ["ringtail", "tabby", "hunter", "angler", "cotton"],
    "PATTERN":  ["twin", "mosaic", "boom", "rad", "tabby", "saber", "ringtail", "dervish", "quantum", "sloomber", "flutter"],
    "CORE":     ["phosphor", "rad", "fire", "yolky"],
    "AURA":     ["rad", "sloomber", "hunter", "quantum", "twin", "fire", "boom", "phosphor", "crystal", "mosaic", "tangle", "dervish"],
    "BASE":     ["yolky", "sloomber", "quantum", "rock", "crystal", "angler"],
    "BELT":     ["dervish"],
}
FACE_SUB = {  # FACE is split into sub-slots so most face features stack
    "EYES":  {"BIG_MOUTH": None, "EYE_BAR": "EYES", "GLOW_EYES_FANGS": "EYES", "WIDE_EYES": "EYES", "ALMOND_EYES_MASK": "EYES", "SLEEPY": "EYES"},
}
FACE_PARTS = {
    "CAT_MOUTH": {"MOUTH"}, "EYE_BAR": {"EYES", "MOUTH"}, "WHISKERS": {"CHEEK"}, "BIG_MOUTH": {"MOUTH"},
    "GLOW_EYES_FANGS": {"EYES", "FANGS"}, "MASK": {"MASK", "MUZZLE"}, "WIDE_EYES": {"EYES"}, "GLOW_MOUTH": {"MOUTH_FX"},
    "ALMOND_EYES_MASK": {"EYES", "MASK"}, "WIDE_SMILE": {"MOUTH"}, "TUSKS": {"FANGS", "MUZZLE"}, "SLEEPY": {"EYES"},
}
FACE_PRIORITY = ["hunter", "batty", "boom", "rock", "saber", "ringtail", "angler", "tangle", "tabby", "cotton", "rad", "sloomber", "yolky"]

# How two items in the same slot are combined
def resolve(slot, a, b, ka, kb):
    """Return (rule_id, description, winner).  a,b = species keys; ka,kb = kinds."""
    pr = SLOT_PRIORITY.get(slot, [])
    win, lose = (a, b) if pr.index(a) < pr.index(b) else (b, a)
    kw, kl = (ka, kb) if win == a else (kb, ka)
    if slot == "CROWN":
        if {kw, kl} == {"RING"}:
            return "CROWN_INTERLEAVE", f"兩圈棘刺交錯：{win} 刺在偶數位、{lose} 刺在奇數位，同半徑 3.1，各縮 0.85", win
        if "RING" in (kw, kl):
            center = win if kw != "RING" else lose
            ring = lose if center == win else win
            return "CROWN_CENTER_RING", f"{center} 置中（×0.9），{ring} 棘刺改為外圈半徑 3.8 並外傾 +10°", win
        return "CROWN_SPLIT", f"左右分置：{win} 在左（x −2.2，×0.8），{lose} 在右（x +2.2，×0.8）；若有背鰭（angler）改沿中線往後退 2", win
    if slot == "EARS":
        return "SHAPE_WIN_TINT_LOSE", f"保留 {win} 耳形，耳色改為 {lose} 的 main（內耳保留 {win}）", win
    if slot == "ANTENNAE":
        if "SINGLE" in (kw, kl):
            return "LURE_CENTER_PAIR_OUT", "誘餌燈置中；成對觸角方位外推到 ±32°、×0.85", win
        return "SHAPE_WIN_TINT_LOSE", f"保留 {win} 觸角形，末端色用 {lose} 的 light/emissive", win
    if slot == "WINGS":
        return "SHAPE_WIN_TINT_LOSE", f"保留 {win} 翅形，翅膜染成 {lose} 的 main（SR2 Flutter Largo 原作規則）", win
    if slot == "TAIL":
        if "PUFF" in (kw, kl):
            puff = a if ka == "PUFF" else b
            other = b if puff == a else a
            return "PUFF_UNDER_LONG", f"{puff} 毛球貼在尾根，{other} 尾巴從毛球上方 +1 px 長出（h +0.08）", win
        return "SHAPE_WIN_TINT_LOSE", f"保留 {win} 尾形，環紋／條紋改用 {lose} 的 main", win
    if slot == "PATTERN":
        return "PATTERN_HEMISPHERE", f"{win} 圖樣佔上半球（h > 0.45）、{lose} 圖樣佔下半球，交界 1.5 px 羽化；兩者都是 FULL 時 {lose} 圖樣 alpha ×0.6", win
    if slot == "CORE":
        return "CORE_WIN_MIX", f"{win} 內核材質；顏色混入 {lose} 內核 30%", win
    if slot == "AURA":
        return "AURA_STACK", f"兩者疊加，各自 alpha ×0.7；粒子總量上限 1.0×；{win} 先算", win
    if slot == "BASE":
        if "SKIRT" in (kw, kl) and not (kw == "SKIRT" and kl == "SKIRT"):
            skirt = win if kw == "SKIRT" else lose
            items = lose if skirt == win else win
            return "ITEMS_ON_SKIRT", f"{skirt} 裙／雲貼地，{items} 的小件放到裙面上（y +0.8，半徑 ×1.15）", win
        if kw == "SKIRT" and kl == "SKIRT":
            return "SHAPE_WIN_TINT_LOSE", f"保留 {win} 底座形狀，外緣 1/3 改為 {lose} 顏色", win
        return "ITEMS_ALTERNATE", f"小件左右交錯：{win} 在 ±110°，{lose} 在 ±150°", win
    return "STACK", "疊加", win


def resolve_face(a, b):
    ka, kb = S[a]["slots"]["FACE"]["kind"], S[b]["slots"]["FACE"]["kind"]
    pa, pb = FACE_PARTS[ka], FACE_PARTS[kb]
    clash = pa & pb
    if not clash:
        return "FACE_STACK", f"臉部元件互不重疊（{'+'.join(sorted(pa))} / {'+'.join(sorted(pb))}），全部保留"
    win = a if FACE_PRIORITY.index(a) < FACE_PRIORITY.index(b) else b
    lose = b if win == a else a
    return "FACE_PART_WIN", f"衝突部位 {'+'.join(sorted(clash))} 用 {win}；{lose} 其餘部位保留（眼睛顏色改用 {lose} 的 ink）"


def all_species():
    d = {k: v for k, v in S.items()}
    return d


def build():
    specs = {}
    for k, v in S.items():
        pal = derive(v["icon_main"], neutral=v.get("neutral", False), v_floor=v.get("v_floor", 0.75))
        pal.update(v.get("extra_colors", {}))
        specs[k] = {
            "batch": v["batch"], "name_zh": v["name_zh"], "in_sr2": v["sr2"],
            "largo": v.get("largo", True),
            "size_vs_pink": {"xz": v["size"][0], "y": v["size"][1]},
            "hitbox_blocks": {"w": v["hitbox"][0], "h": v["hitbox"][1]},
            "largo_hitbox_blocks": {"w": round(v["hitbox"][0] * 1.8, 2), "h": round(v["hitbox"][1] * 1.8, 2)} if v.get("largo", True) else None,
            "hover_blocks": v.get("hover", 0),
            "diet": v["diet"], "favorite": v["fav"], "behaviour": v["behaviour"],
            "icon_sample": v["icon_main"],
            "palette": pal,
            "emissive": v.get("emissive", {}),
            "slots": {s: {kk: (list(vv) if isinstance(vv, tuple) else vv) for kk, vv in d.items()} for s, d in v["slots"].items()},
            "refs": v["refs"],
        }
    return specs


def _has(sp, slot, kinds=None):
    d = S[sp]["slots"].get(slot)
    return d is not None and (kinds is None or d["kind"] in kinds)


def cross_rules(a, b):
    """Cross-slot adjacency rules (X-rules): different slots whose volumes can touch after fusion."""
    out = []
    either = lambda f: f(a, b) or f(b, a)
    if either(lambda p, q: _has(p, "EARS") and _has(q, "ANTENNAE")):
        out.append(("X1_EARS_ANTENNAE", "觸角方位收到 ±8°（雙觸角）／誘餌燈不動；耳朵方位 ≥ 40°"))
    if either(lambda p, q: _has(p, "EARS") and _has(q, "CROWN", {"RING"})):
        out.append(("X2_EARS_RINGCROWN", "棘刺／晶簇外圈半徑上限 3.2、外傾 ≤ 20°；耳朵外傾 +8°"))
    if either(lambda p, q: _has(p, "BELT") and _has(q, "TAIL")):
        out.append(("X3_BELT_TAIL", "土星環在 180° 開 50° 缺口；尾根下移到 h 0.18 從缺口穿出"))
    if either(lambda p, q: _has(p, "BELT") and _has(q, "WINGS")):
        out.append(("X4_BELT_WINGS", "翅膀錨點 h +0.10；拍動下限角 −20°（不掃到環面）"))
    if either(lambda p, q: _has(p, "TAIL", {"HUGE_BUSHY"}) and (_has(q, "CROWN") or _has(q, "ANTENNAE"))):
        out.append(("X5_BUSHYTAIL_TOP", "環尾保持在頭頂後方 ≥ 4.5 px（z）；冠飾後緣、觸角不得往後超過 z +3；Largo 時尾巴可以視覺超出 hitbox（使用者決定）"))
    if either(lambda p, q: _has(p, "FACE", {"TUSKS"}) and _has(q, "BASE", {"SKIRT"})):
        out.append(("X6_TUSKS_SKIRT", "劍齒長度 ×0.85，尖端高於裙面 0.3 px"))
    if either(lambda p, q: _has(p, "AURA", {"ORBITERS"}) and (_has(q, "WINGS") or _has(q, "TAIL", {"HUGE_BUSHY"}) or _has(q, "BELT"))):
        out.append(("X7_ORBIT_CLEARANCE", "公轉小球半徑 = max(9, 最遠飾件距離 + 2) px"))
    if either(lambda p, q: _has(p, "AURA", {"CLOAK"}) and _has(q, "AURA")):
        out.append(("X8_CLOAK_FX", "隱身時另一方光暈／粒子 alpha 一併 ×0.12（只留發光眼）"))
    if either(lambda p, q: _has(p, "PATTERN", {"PETRIFY"})):
        out.append(("X9_PETRIFY_STATE", "白天石化是「狀態」：覆蓋整體貼圖與所有飾件色（石灰階），晚上恢復雙親外觀"))
    return out


def pair_matrix(specs):
    fus = [k for k, v in specs.items() if v["largo"]]
    keys = fus  # batch slimes; pink/honey handled in plan text
    rows, stats = [], {}
    for a, b in itertools.combinations(keys, 2):
        sa, sb = S[a]["slots"], S[b]["slots"]
        conflicts = []
        for slot in sorted(set(sa) & set(sb)):
            if slot == "FACE":
                rid, desc = resolve_face(a, b)
            else:
                rid, desc, _ = resolve(slot, a, b, sa[slot]["kind"], sb[slot]["kind"])
            conflicts.append((slot, rid, desc))
            stats[rid] = stats.get(rid, 0) + 1
        for rid, desc in cross_rules(a, b):
            conflicts.append(("X", rid, desc))
            stats[rid] = stats.get(rid, 0) + 1
        flight = "飛行（繼承）" if (specs[a]["hover_blocks"] or specs[b]["hover_blocks"]) else ""
        rows.append((a, b, conflicts, flight))
    return rows, stats


def write_all():
    specs = build()
    OUT.mkdir(parents=True, exist_ok=True)
    meta = {
        "version": "art_spec_v7 / slime_models_plan r1",
        "units": "model px; Pink shell 12x12x12; Pink hitbox 0.75 blocks; Largo = 1.8x",
        "anchor": "[azimuth_deg, h]; azimuth 0 = face front, +90 = slime's left (viewer's right), 180 = back; h = height/12 on the deformed shell",
        "slots": SLOTS,
        "slot_priority": SLOT_PRIORITY,
        "face_priority": FACE_PRIORITY,
        "face_parts": {k: sorted(v) for k, v in FACE_PARTS.items()},
        "palette_keys": "sheen=top gloss, light=bounce/rim/halo, main=shell, shadow=-20%V cool<=6deg, core=-34%V, outline=-50%V, ink=non-black face ink (V28), mouthIn",
    }
    (OUT / "slime_specs.json").write_text(json.dumps({"meta": meta, "species": specs}, ensure_ascii=False, indent=2), encoding="utf-8")

    # ---- species tables
    L = ["<!-- GENERATED by docs/art_spec_v7/work/build_slime_specs.py — do not edit by hand -->", ""]
    for b in (1, 2, 3, 4):
        L.append(f"## Batch {b}\n")
        for k, v in specs.items():
            if v["batch"] != b:
                continue
            p = v["palette"]
            L.append(f"### {k.capitalize()} — {v['name_zh']}{'' if v['in_sr2'] else '（SR1 來源，SR2 化重製）'}\n")
            L.append(f"![{k}](../art_spec_v7/references/{S[k]['icon']})\n")
            L.append(f"- **體型**：xz ×{v['size_vs_pink']['xz']}、y ×{v['size_vs_pink']['y']}（相對 Pink）｜hitbox {v['hitbox_blocks']['w']}×{v['hitbox_blocks']['h']}"
                     + (f"｜Largo {v['largo_hitbox_blocks']['w']}×{v['largo_hitbox_blocks']['h']}" if v['largo'] else "")
                     + (f"｜懸浮 {v['hover_blocks']} 格" if v['hover_blocks'] else ""))
            L.append(f"- **Largo**：{'✅ 可融合' if v['largo'] else '❌ 不可融合（鐵律）'}")
            L.append(f"- **食性／最愛**：{v['diet']} / {v['favorite']}；**行為**：{v['behaviour']}")
            L.append(f"- **參考圖**：" + "；".join(f"`{r}`" for r in v["refs"]))
            L.append("")
            L.append("| sheen | light | main | shadow | core | outline | ink | mouthIn |")
            L.append("| :-- | :-- | :-- | :-- | :-- | :-- | :-- | :-- |")
            L.append("| " + " | ".join(f"`{p[x]}`" for x in ("sheen", "light", "main", "shadow", "core", "outline", "ink", "mouthIn")) + " |")
            ex = {kk: vv for kk, vv in p.items() if kk not in ("sheen", "light", "main", "shadow", "core", "outline", "ink", "mouthIn")}
            if ex:
                L.append("\n- 特徵件色：" + "、".join(f"{kk} `{vv}`" for kk, vv in ex.items()))
            if v["emissive"]:
                L.append("- 自發光（`RenderType.eyes` / FULL_BRIGHT）：" + "、".join(f"{kk} `{vv}`" for kk, vv in v["emissive"].items() if isinstance(vv, str)))
            L.append("")
            L.append("| 槽位 | 類型 | 造型與尺寸（Pink 比例，模型 px） | 錨點 (方位°, h) | 顏色／備註 |")
            L.append("| :-- | :-- | :-- | :-- | :-- |")
            for s, d in v["slots"].items():
                anc = d.get("anchor")
                extra = "；".join(x for x in (d.get("anim"), d.get("tilt")) if x)
                L.append(f"| {s} | `{d['kind']}` | {d['shape']} | {('(' + str(anc[0]) + '°, ' + str(anc[1]) + ')') if anc else '—'} | {d.get('color', '')}{('；' + extra) if extra else ''} |")
            L.append("")
    (OUT / "SPECIES_TABLES.md").write_text("\n".join(L), encoding="utf-8")

    # ---- pair matrix
    rows, stats = pair_matrix(specs)
    M = ["<!-- GENERATED by docs/art_spec_v7/work/build_slime_specs.py — do not edit by hand -->",
         "# Largo 兩兩融合衝突矩陣（Batch 1–4 可融合種，共 %d 組）\n" % len(rows),
         "規則定義見 `docs/collab/slime_models_plan.md` §5。每列只列出**同槽位衝突**；沒列出的槽位直接各自保留（只有一方有）。\n",
         "## 規則使用統計\n", "| 規則 | 次數 |", "| :-- | --: |"]
    M += [f"| `{k}` | {v} |" for k, v in sorted(stats.items(), key=lambda x: -x[1])]
    M += ["", "## 全部配對\n", "| A × B | 同槽位衝突與解法 | 備註 |", "| :-- | :-- | :-- |"]
    for a, b, conf, fl in rows:
        c = "<br>".join(f"**{s}** `{r}`：{d}" for s, r, d in conf) or "無衝突（槽位互補）"
        M.append(f"| {a} × {b} | {c} | {fl} |")
    (OUT / "largo_pair_matrix.md").write_text("\n".join(M) + "\n", encoding="utf-8")

    # ---- swatches
    try:
        from PIL import Image, ImageDraw
        keys = ("sheen", "light", "main", "shadow", "core", "outline", "ink", "mouthIn")
        cw, rh = 64, 40
        im = Image.new("RGB", (140 + cw * len(keys), rh * (len(specs) + 1)), (36, 36, 44))
        d = ImageDraw.Draw(im)
        for j, kk in enumerate(keys):
            d.text((140 + j * cw + 4, 12), kk, fill="white")
        for i, (k, v) in enumerate(specs.items(), start=1):
            d.text((6, i * rh + 14), f"{k}{'' if v['largo'] else ' (no largo)'}", fill="white")
            for j, kk in enumerate(keys):
                d.rectangle([140 + j * cw, i * rh + 2, 140 + (j + 1) * cw - 3, (i + 1) * rh - 3], fill=v["palette"][kk])
        im.save(OUT / "palette_swatches.png", optimize=True)
    except ImportError:
        pass
    print(f"species={len(specs)} pairs={len(rows)} stats={stats}")


if __name__ == "__main__":
    write_all()
