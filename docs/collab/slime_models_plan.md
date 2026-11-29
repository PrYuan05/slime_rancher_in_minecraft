# SR2 Batch 1–4 史萊姆模型規劃書（slime_models_plan）

> Partner AI → Antigravity 交付文件｜分支 `partner/ai-collab`｜基準 `origin/main` `9e0a423`｜2026-11-29
> 依據：`docs/collab/GOAL.md` 鐵律 1–3、`docs/art_spec_v6/MCSLIME_ART_SPEC.md`、`src/main/java/.../SlimeBodyMesh.java`／`SlimeFace.java` 現有資料結構。

## 0. 交付物索引

| 檔案 | 內容 | 給誰用 |
| :-- | :-- | :-- |
| **本檔** `docs/collab/slime_models_plan.md` | 總則：座標、槽位系統、色盤推導、Largo 融合規則、實作建議、驗收清單 | 先讀這份 |
| `docs/art_spec_v7/SPECIES_TABLES.md` | 21 種逐一規格：體型／hitbox、8 階色盤、特徵件色、自發光、每個槽位的造型尺寸與錨點、參考圖 | 建模、畫貼圖 |
| `docs/art_spec_v7/slime_specs.json` | 上一份的機器可讀版本（可直接轉成 Java 常數或 datagen） | 寫程式 |
| `docs/art_spec_v7/largo_pair_matrix.md` | 171 組可融合配對逐一列出同槽位衝突與跨槽位規則 | 實作與測試 Largo |
| `docs/art_spec_v7/palette_swatches.png` | 21 種色盤色票 | 看色 |
| `docs/art_spec_v7/references/` | SR2 參考圖（圖示 65 張、實機截圖 20 張、YouTube 實況縮圖 31 張）＋ 來源索引 `README.md` | 鐵律 3 |
| `docs/art_spec_v7/work/build_slime_specs.py` | 以上 4 份產物的**唯一資料來源**；改規格請改這支再執行 | 維護 |

```bash
python3 docs/art_spec_v7/work/build_slime_specs.py
```

---

## 1. 參考圖蒐集結果（鐵律 3）

- **來源**：slimerancher.wiki.gg 的 Slimepedia 圖示（每種的史萊姆、晶粉、Gordo）；wiki 頁面圖庫裡的玩家實機截圖（Angler 7 張）；Steam 商店 13 張官方實機截圖。索引與每張截圖看得到哪些種族，見 `docs/art_spec_v7/references/README.md`。
- **原作實例佐證本規劃的槽位設計**：`steam_02` 有一隻「兔耳＋誘餌燈」的 Largo，`steam_11` 有一隻「貓耳＋觸角＋昆蟲翅」的 Largo。也就是說，SR2 的 Largo 本來就是把兩邊親代的飾件**疊加**，而不是二選一。另外 wiki 原文寫明：Flutter 的 Largo 會保留蝶翼，但翅膀會**染成另一親代的顏色**（就算另一方也有翅膀）。§5 的「形狀取勝方、顏色取敗方」規則就是從這裡來的。
- **三種不在 SR2**：Rad、Quantum、Mosaic 目前只出現在 SR1（wiki.gg 的 `Category:Slimes (SR2)` 沒有它們）。照 SR1 的造型、套 SR2 的果凍材質重製，在表格裡標成「SR1 來源」（使用者 2026-11-29 確認）。
- **YouTube 實況補圖（第 2 輪）**：Hunter、Saber、Sloomber、Twin、Yolky、Tangle、Ringtail 原本只有正面圖示，已從 YouTube 實況影片的縮圖（多半是遊戲內畫面）補了 31 張到 `references/youtube/`。修正了 6 處推估錯誤：Ringtail 的尾巴是直立膠囊、不會捲過頭頂；Saber 沒有耳朵（是眉丘），劍齒從上唇垂下；Twin 的藍色是淡青色新月，不是太極漩渦；Sloomber 是比較高的鐘形；Yolky 的蛋黃是琥珀色，蛋白裙寬 1.9 倍；Hunter 的頭罩繞頭一圈（背面也看得到）。

## 2. 共通約定

### 2.1 單位、尺寸
- 模型像素，Pink 的外殼是 12×12×12，原點在底面中心（同 art_spec_v6 §2.2）。
- **尺寸係數**是相對於 Pink 的 `xz × y`，直接乘在 `SlimeBodyMesh` 的 p₀ 上；飾件尺寸寫的都是 Pink 比例下的值，跟著同一個係數縮放。
- Hitbox 以 Pink 的 `0.75 × 0.75` 格為基準；Largo 一律 ×1.8（與現有 `LARGO_SLIME` 的 1.35 一致）。Largo 的 hitbox 取兩個親代中較大的寬與高再 ×1.8，但**不超過** `1.5 × 1.5`（避免卡在 2 格高的通道）。
- **飛行種**（Phosphor、Batty、Flutter）懸浮高度寫在表格裡，碰撞箱跟著本體走，不包含翅膀。

### 2.2 錨點：貼在變形網格上
飾件不能用固定座標，否則果凍壓扁、拉長時會浮空或陷進去。錨點一律寫成 `(方位°, h)`：
- 方位：0° 是臉的正前方，+90° 是史萊姆自己的左邊（觀看者的右邊），180° 是正後方；成對的飾件會鏡像到 −方位。
- h：在外殼上的高度比例（0 是底，1 是頂），和 `SlimeBodyMesh` 的 h 相同。
- 求法：在**未變形**的外殼上，沿方位方向的射線在高度 h 打到的那一點，記下所在的格子和重心座標（barycentric）。每一幀用變形後的同一組頂點重建這一點與法線，飾件的局部座標系是 (法線, 世界上方, 兩者的外積)，再沿法線往外推 0.1 px。這樣飾件會跟著呼吸、跳躍一起動，而且永遠貼著表面。
- 飾件本身是剛體（不跟著網格變形），但要乘上該點的局部水平縮放（壓扁時跟著變寬一點），最多 ±12%。

### 2.3 臉部保留區
臉在正面 `方位 −45°～+45°、h 0.25～0.70`。除了 `FACE`、`PATTERN` 槽位，任何飾件的投影都不能進到這個區域。下面 §5.4 的碰撞防護會強制檢查。

### 2.4 色盤推導（對齊 art_spec_v6 §1）
每種的 `main` 是從 SR2 圖示取的主色（`references/palette_samples.txt`），再依 Pink 校準：圖示 `#F45D8C` 對到遊戲內 `SlimeFace.PINK_BODY #FF2F78`，也就是飽和度 ×1.3（上限 0.88）、明度 +4%，明度至少 75%。灰色、棕色系（Tabby、Ringtail、Hunter、Saber）不加飽和，明度下限放寬到 58～75%，否則會失去辨識度。其餘各階由程式推出：

| 階 | 用途（對到現有程式） | 推法 |
| :-- | :-- | :-- |
| `sheen` | 頂部光澤層（`Style.sheenRgb`） | S ×0.15、V 100%（Pink → `#FFE0EC` 附近） |
| `light` | 反射光、邊緣光、光暈（`bounceRgb`／`haloRgb`） | S ×0.45、V +8% |
| `main` | 外殼主色（`SlimeFace` 的 body） | 校準後的圖示主色 |
| `shadow` | 下緣暗帶、側面 | V ×0.80，色相往藍偏 ≤ 6° |
| `core` | 內核 | V ×0.66，往藍偏 ≤ 8° |
| `outline` | 貼圖最外圈（選擇性外框） | V ×0.50 |
| `ink` | **非黑的種族墨線**：眼睛、嘴線（`Palette.ink`） | 同色相、V 28%（Pink 推出來約是現有的 `#480A26`） |
| `mouthIn` | O 嘴內部 | 同色相的暗色與 `#5A0F24` 各半（SR2 的嘴裡都是暗酒紅） |

特徵件專用的顏色（岩石、晶體、花瓣、翅脈等）與自發光色（`RenderType.eyes` 或 `FULL_BRIGHT`）在 `SPECIES_TABLES.md` 每一種下面另外列出。

## 3. 槽位系統（Composable Trait Slots）

11 個互相正交的槽位。每個飾件屬於且只屬於一個槽位，有一個 `kind`（決定融合時怎麼合併）。

| 槽位 | 區域 | 會用到的種族（kind） |
| :-- | :-- | :-- |
| `CROWN` | 頭頂中央，h 0.88–1.05 | Rock（RING）、Crystal（RING）、Tangle（CENTER）、Angler 背鰭（CENTER）、Fire（FLAME）、既有 Honey 蜂巢（CENTER） |
| `EARS` | 頭頂兩側，h 0.80–0.98，±35–60° | Tabby（POINTED）、Cotton（LONG）、Batty（POINTED_TALL）、Ringtail（ROUND）、Hunter（POINTED_TUFT）、Saber（SMALL） |
| `ANTENNAE` | 頭頂前方，h 0.92–1.0，±0–25° | Phosphor（PAIR）、Flutter（PAIR_LONG）、Angler 誘餌燈（SINGLE） |
| `WINGS` | 身側偏後，h 0.50–0.75，±95–130° | Phosphor（INSECT）、Batty（BAT）、Flutter（BUTTERFLY） |
| `TAIL` | 背後，h 0.15–0.50，180° | Tabby（LONG）、Cotton（PUFF）、Ringtail（HUGE_BUSHY）、Hunter（LONG）、Angler（FIN） |
| `FACE` | 臉部附加件，由 `SlimeFace` 畫 | 細分成部位：EYES／MOUTH／FANGS／CHEEK／MASK／MUZZLE／MOUTH_FX |
| `PATTERN` | 外殼的第二張 64×64 疊層貼圖 | Tabby 條紋、Boom 裂紋、Mosaic 玻璃磚、Twin 雙色漩渦、Rad 斑塊、Dervish 色帶、Sloomber 漸層…… |
| `CORE` | 內核材質、自發光 | Phosphor、Rad、Fire、Yolky |
| `AURA` | 加法光暈、粒子、殘影 | Rad、Sloomber、Hunter 隱身、Quantum 殘影、Twin 公轉球、Boom 火花…… |
| `BASE` | 貼地一圈，h 0–0.18 | Yolky 蛋白、Sloomber 雲（SKIRT）、Quantum 波紋（SKIRT）、Rock 岩塊、Crystal 小晶刺、Angler 胸鰭（ITEMS） |
| `BELT` | 腰部赤道環，h 0.30–0.45 | Dervish 土星環 |

## 4. 21 種總覽

詳細規格（每個槽位的尺寸、錨點、色碼）見 **`docs/art_spec_v7/SPECIES_TABLES.md`**。

| 批 | 種族 | 主色 | 尺寸（xz×y） | hitbox | 主要槽位 | Largo |
| :-- | :-- | :-- | :-- | :-- | :-- | :-- |
| 1 | Tabby 虎斑 | 灰 `#A5ACAD` | 1.0×1.0 | 0.75×0.75 | 貓耳、長尾、條紋、ω 嘴 | ✅ |
| 1 | Rock 岩石 | 藍 `#2F5CCD` | 1.0×0.95 | 0.75×0.72 | 岩刺冠（RING）、底部岩塊、橫條眼 | ✅ |
| 1 | Phosphor 磷光 | 藍紫 `#5D62EB` | 0.92 | 0.70，懸浮 1.2 | 球頭觸角、昆蟲翅、發光內核 | ✅ |
| 1 | Cotton 棉花 | 奶油黃 `#F6C052` | 0.95 | 0.72 | 長兔耳、棉球尾、鬍鬚 | ✅ |
| 2 | Angler 鮟鱇 | 天藍 `#1D9CF3` | 1.05×0.95 | 0.80×0.72 | 誘餌燈、背鰭、尾鰭、胸鰭、大嘴 | ✅ |
| 2 | Batty 蝙蝠 | 紫 `#5F19BF` | 0.92 | 0.70，懸浮 1.0 | 大蝙蝠耳、蝙蝠翼、紅色發光眼＋獠牙 | ✅ |
| 2 | Flutter 蝴蝶 | 朱橘 `#F33C1D` | 0.90 | 0.68，懸浮 1.5 | 捲觸角、蝶翼（Largo 時會染色） | ✅ |
| 2 | Ringtail 環尾 | 棕 `#946247` | 1.0 | 0.75 | 圓耳、直立膠囊環尾、浣熊眼罩；白天石化 | ✅ |
| 3 | Boom 爆炸 | 紅 `#F61E21` | 1.0 | 0.75 | 發光裂紋、大白眼、火花 | ✅ |
| 3 | Rad 輻射（SR1） | 綠 `#17BF18` | 1.0 | 0.75 | 斑塊、發光內核、1.45 倍輻射球殼 | ✅ |
| 3 | Crystal 水晶 | 藍紫 `#3324CC` | 1.0 | 0.75 | 晶簇冠（RING）、底部晶刺、閃光 | ✅ |
| 3 | Hunter 獵人 | 紅棕 `#946459` | 1.05×1.0 | 0.80×0.75 | 山貓耳、短尾、發光杏眼＋頭罩、隱身 | ✅ |
| 4 | Fire 火焰 | 紅 `#F61E21` | 1.0 | 0.75 | 火焰冠、火焰光暈、發光內核 | ❌（鐵律） |
| 4 | Quantum 量子（SR1） | 金黃 `#EAC41C` | 1.0 | 0.75 | 漩渦紋、底部波紋、殘影 | ✅ |
| 4 | Dervish 旋風 | 紫 `#AB4DBF` | 1.0 | 0.75 | 土星環（BELT）、色帶、旋風粒子 | ✅ |
| 4 | Tangle 藤蔓 | 翠綠 `#1ADA83` | 1.0 | 0.75 | 頭頂大花（CENTER）、藤蔓、寬笑 | ✅ |
| 4 | Mosaic 馬賽克（SR1） | 藍 `#1B6BBF` | 1.0 | 0.75 | 全身玻璃磚、四角星閃光 | ✅ |
| 4 | Saber 劍齒 | 沙棕 `#D2A26D` | 1.08×1.0 | 0.82×0.75 | 劍齒（上唇垂下）、眉丘、背紋；沒有耳朵 | ✅ |
| 4 | Yolky 蛋黃 | 琥珀蛋黃 `#FAA81E` | 0.95×0.85 | 0.72×0.60 | 1.9 倍蛋白裙（SKIRT）、溫暖蛋黃核 | ❌（使用者決定） |
| 4 | Twin 雙子 | 紅 `#F91E35`＋淡青 `#78D2F7` | 1.0 | 0.75 | 紅身體＋一側淡青新月、公轉雙球 | ✅ |
| 4 | Sloomber 睡眠 | 粉紫 `#D497FF` | 1.0×1.15（鐘形） | 0.75×0.85 | 夢雲底座、上藍下粉漸層、睡眠光環 | ✅ |

主色與 `slime_specs.json` 一致（Twin 的藍色是特徵件色 `blue`）。

**Largo 可融合性**（鐵律 1）：
- 不能融合的有 **Puddle、Fire、Yolky**：牠們不會吃別種晶粉變成 Largo，牠們的晶粉被別種吃下也不會產生 Largo（不吃，或照一般食物處理）。
- **Yolky** 是 2026-11-29 使用者的決定，與原作一致（原作 Yolky 不進食）。**請 Antigravity 在 `GOAL.md` 鐵律 1 把 Yolky 加進例外**（GOAL.md 屬於 `main`，Partner 不改）。
- 其餘 18 種（含 Rad、Quantum、Mosaic）都可以和彼此、以及既有的 Pink、Honey 融合。

## 5. Largo 融合規則

### 5.1 基本
1. **對稱**：A 吃 B 的晶粉和 B 吃 A 的晶粉，結果一模一樣（原作就是這樣）。實作時把 (A, B) 依固定順序排好再組裝，順序用 `SlimeSpecies.ordinal()`。
2. **尺寸**：1.8 倍，飾件跟著一起放大（因為錨點和尺寸都是相對值）。
3. **身體顏色**：上下雙色漸層。排序在前的親代在上半（h > 0.55），另一方在下半（h < 0.35），中間用 smoothstep 漸變；`sheen`、`light` 取兩者的平均。內核取上方親代的 `core`，混入 30% 另一方的 `core`。
4. **墨線**：兩眼各用一方的 `ink` 不好看；統一用**兩個 ink 中較暗的那個**。
5. **只有一方有的槽位**：直接保留，不做任何調整（除了 §5.3 的跨槽位規則）。
6. **飛行**：只要有一方會飛，Largo 也會飛，但懸浮高度 ×0.6（太重了）。翅膀拍動頻率 ×0.7。
7. **狀態效果都會繼承**：Ringtail 白天石化、Hunter 隱身、Boom 充能爆炸、Quantum 瞬移殘影、Twin 相位切換、Sloomber 睡眠光環。Hunter 的野性也會傳給 Largo（wiki 原文）。

### 5.2 同槽位衝突（兩方都有同一個槽位）

每個槽位有一張**優先序**（`build_slime_specs.py` 的 `SLOT_PRIORITY`），排越前越容易「取勝」。勝方決定**形狀**，敗方的特徵也不能消失，要以顏色、位置或縮小的形式保留，讓兩個親代都認得出來。

| 規則 | 槽位 | 做法 |
| :-- | :-- | :-- |
| `SHAPE_WIN_TINT_LOSE` | EARS、WINGS、成對的 ANTENNAE、同型 TAIL、兩個 SKIRT | 保留勝方的形狀，顏色改成敗方的 `main`（耳朵內側、觸角末端保留勝方）。**依據：SR2 的 Flutter Largo 原作規則。** |
| `CROWN_INTERLEAVE` | CROWN：RING + RING（Rock × Crystal） | 兩圈棘刺交錯排在同一個半徑 3.1 上：勝方佔偶數位、敗方佔奇數位，各縮成 0.85 |
| `CROWN_CENTER_RING` | CROWN：CENTER + RING（例如 Tangle 的花 × Rock 的岩刺） | 中央件置中、縮成 0.9；棘刺改成外圈，半徑 3.8、多外傾 10°，像花被岩刺圍住 |
| `CROWN_SPLIT` | CROWN：CENTER + CENTER（例如 Tangle × Angler、Tangle × Honey） | 左右並排：勝方在 x −2.2、敗方在 x +2.2，各縮成 0.8；背鰭（Angler）例外，改成沿中線往後退 2 px |
| `LURE_CENTER_PAIR_OUT` | ANTENNAE：誘餌燈 + 成對觸角 | 誘餌燈留在中央，成對的觸角往外移到 ±32°、縮成 0.85 |
| `PUFF_UNDER_LONG` | TAIL：Cotton 棉球 + 長尾 | 棉球貼在尾根，長尾從棉球上方 1 px（h +0.08）長出 |
| `PATTERN_HEMISPHERE` | PATTERN | 勝方的圖樣在上半球（h > 0.45）、敗方在下半球，交界羽化 1.5 px；兩個都是全身圖樣時，敗方的 alpha ×0.6 |
| `CORE_WIN_MIX` | CORE | 勝方的內核材質，顏色混入 30% 敗方的內核色 |
| `AURA_STACK` | AURA | 兩個都保留，各自 alpha ×0.7；粒子總量不超過單一種族的 1.0 倍 |
| `ITEMS_ON_SKIRT` | BASE：SKIRT + 小件 | 裙或雲貼地，另一方的小件（岩塊、晶刺、胸鰭）放到裙面上（y +0.8，半徑 ×1.15） |
| `ITEMS_ALTERNATE` | BASE：小件 + 小件 | 左右交錯：勝方在 ±110°，敗方在 ±150° |
| `FACE_STACK` | FACE：部位不重疊 | 全部保留（例如 Tabby 的 ω 嘴 + Cotton 的鬍鬚） |
| `FACE_PART_WIN` | FACE：部位重疊 | 重疊的部位依 `FACE_PRIORITY` 取勝方，其餘部位保留；眼睛顏色改用敗方的 `ink`，敗方仍然看得出來 |

優先序的原則：**剪影越大、越有辨識度的排越前**（例如耳朵 Cotton > Batty > Hunter > Tabby，因為兔耳最高，貓耳換成兔耳的形狀但染成灰色，還是一眼看得出是 Tabby 的顏色）。

### 5.3 跨槽位規則（不同槽位但空間會碰到）

| 規則 | 條件 | 做法 |
| :-- | :-- | :-- |
| `X1_EARS_ANTENNAE` | 一方有 EARS、另一方有 ANTENNAE | 成對觸角收到 ±8°；誘餌燈不動；耳朵方位至少 40°。（原作 `steam_02`、`steam_11` 都是這種排法） |
| `X2_EARS_RINGCROWN` | EARS + RING 型冠 | 棘刺外圈半徑最多 3.2、外傾最多 20°；耳朵多外傾 8° |
| `X3_BELT_TAIL` | Dervish 的環 + 任何尾巴 | 土星環在 180° 開一個 50° 的缺口；尾根下移到 h 0.18，從缺口穿出 |
| `X4_BELT_WINGS` | Dervish 的環 + 翅膀 | 翅膀錨點 h +0.10；拍動的下限角 −20°，不會掃到環面 |
| `X5_BUSHYTAIL_TOP` | Ringtail 的大尾巴 + 冠或觸角 | 大尾巴的頂點限制在頭頂後方至少 4.5 px、高度不超過 h 1.10 |
| `X6_TUSKS_SKIRT` | Saber 的劍齒 + 裙或雲 | 劍齒長度 ×0.85，尖端比裙面高 0.3 px |
| `X7_ORBIT_CLEARANCE` | Twin 的公轉球 + 翅膀／大尾巴／環 | 公轉半徑 = max(9, 最遠的飾件距離 + 2) px |
| `X8_CLOAK_FX` | Hunter 隱身 + 另一方的 AURA | 隱身時另一方的光暈、粒子也一起 ×0.12，只留發光的眼睛 |
| `X9_PETRIFY_STATE` | Ringtail 的任何 Largo | 白天石化是「狀態」，不是圖樣：整體貼圖與所有飾件換成石灰色階、網格停止形變；晚上恢復雙親的外觀 |

`largo_pair_matrix.md` 已經把每一組配對會用到的規則全部列出來（171 組，對照表最上面有每條規則的使用次數）。

### 5.4 碰撞防護（最後一道保險）
規則是設計出來的，數值難免有漏。組裝完一隻 Largo 之後（只在建立時算一次，結果快取在用戶端）：
1. 每個飾件用未變形網格上的位置算出 AABB（含拍動、擺動的最大範圍）。
2. 兩兩檢查：重疊的話，**優先序低的那一個**沿自己槽位允許的方向（耳朵往外、觸角往前、底座小件往外）推開，每次 0.25 px，最多 1.5 px。
3. 推不開就縮小，每次 ×0.95，最小 0.8。
4. 還是不行就隱藏優先序低的那一個，並且寫一行 `LOGGER.warn`，讓 GameTest 抓得到。
5. 同時檢查 §2.3 的臉部保留區。

### 5.5 和既有種族的配對
- **Pink**：沒有飾件，只提供身體顏色，和任何種族都沒有衝突。
- **Honey**：蜂巢冠是 `CROWN/CENTER`，排在 Tangle 之後、Angler 之前。和 Rock、Crystal 用 `CROWN_CENTER_RING`；和 Tangle、Angler 用 `CROWN_SPLIT`。
- **Tarr**：不是 Largo，不受影響。

## 6. 實作建議（給 Antigravity）

### 6.1 資料結構（草案，不綁死）
```java
public enum TraitSlot { CROWN, EARS, ANTENNAE, WINGS, TAIL, FACE, PATTERN, CORE, AURA, BASE, BELT }

/** 一個飾件：槽位、kind、建模函式、錨點、相對尺寸。全部是 Pink 比例的值。 */
public record TraitPart(TraitSlot slot, String kind, float azimuthDeg, float h, boolean mirrored,
                        PartMesh mesh, int[] colors, @Nullable Animator anim) {}

/** 每個種族一組。直接從 docs/art_spec_v7/slime_specs.json 轉成常數，或用 datagen 讀 JSON。 */
public record SpeciesLook(SlimeSpecies species, float scaleXZ, float scaleY, float hoverBlocks,
                          Palette palette, Map<TraitSlot, TraitPart> parts, boolean canLargo) {}

/** 依 §5 規則組出 Largo 的外觀；結果在用戶端快取（key = 排序後的 (A, B)）。 */
public final class LargoComposer { public static SpeciesLook compose(SpeciesLook a, SpeciesLook b) { ... } }
```
- `SlimeSpecies` 現有的 `ModelFeature` 可以逐步換成 `SpeciesLook.parts`。Honey 的 `HONEYCOMB_CROWN` 就是第一個 `CROWN/CENTER`。
- `SlimeBodyMesh.Style` 的 `sheenRgb / bounceRgb / haloRgb` 分別對到本規劃的 `sheen / light / light`；`SlimeFace.Palette.create(body, ink, mouthIn, ...)` 的參數直接從 JSON 取。
- 飾件建模：盒鏈、錐、平面四邊形（翅膀）三種基本型就夠用。翅膀、花瓣用雙面的 `entityTranslucent`；誘餌燈、發光眼、裂紋、Rad 球殼用 `RenderType.eyes`。

### 6.2 建議的實作順序（每批都要走完鐵律 2 的 7 項檢核）
1. **先做 `LargoComposer` 與錨點系統**，用 Pink × Honey 驗證（現有 GameTest `largo_transformation` 已經有這組）。
2. **Batch 1**（Tabby、Rock、Phosphor、Cotton）：涵蓋 EARS、TAIL、CROWN/RING、ANTENNAE、WINGS、CORE，做完槽位系統就驗證了一大半。
3. **Batch 2**（Angler、Batty、Flutter、Ringtail）：加上 SINGLE 觸角、翅膀染色、石化狀態。
4. **Batch 3**（Boom、Rad、Crystal、Hunter）：主要是 PATTERN、AURA 與 emissive，以及 RING × RING 交錯。
5. **Batch 4**（9 種）：BELT、SKIRT、ORBITERS、殘影；Fire、Yolky 要確認不會進入 Largo 流程。

### 6.3 測試草案
- **對稱性**：對每一組 (A, B)，`compose(A, B)` 與 `compose(B, A)` 產生的飾件清單完全相同。
- **不穿模**：對全部 171 + 36（和 Pink、Honey 配）組，§5.4 第 4 步的「隱藏」次數必須是 0（推開與縮小可以發生）。
- **鐵律 1**：Puddle、Fire、Yolky 吃任何晶粉都不會產生 Largo；別的史萊姆吃這三種的晶粉也不會。
- **辨識度**：每一組 Largo 至少保留每個親代的 1 個可見飾件或圖樣（Pink 例外，Pink 只有顏色）。
- **實機截圖**：每批完成時，在 MC 26.3 裡白天、夜晚各截一張「21 種排成一排」與「隨機 10 組 Largo」，對照 `references/contact_sheet_slimes.png`。

## 7. 每種的參數一覽

→ **`docs/art_spec_v7/SPECIES_TABLES.md`**（由腳本產生，請不要手改）

## 8. 已決事項（2026-11-29 使用者回覆）

1. **Yolky 不可融合**（同原作）。已更新規格、配對矩陣與測試；GOAL.md 鐵律 1 的例外請 Antigravity 在 `main` 補上。
2. **Rad、Quantum、Mosaic 保留**，照 SR1 造型以 SR2 材質重製。
3. **7 種多角度參考已從 YouTube 補齊**，見 §1 與 `references/README.md`。限制：伺服器下載影片會被 YouTube 擋（要求登入驗證），所以用的是影片縮圖，不是逐格截圖；其中 Hunter 有 3 張是 SR1 的畫面，已標明。
4. **Largo 的飾件可以視覺超出 hitbox**，不做縮小。

目前沒有待決事項。
