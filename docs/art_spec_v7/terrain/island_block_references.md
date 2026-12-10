# 其他島嶼方塊與資源點：SR2 與原版參考對照（待確認清單，2026-12-10）

對照圖：`run/island_refs/island_refs_1.png`～`_3.png`。每列依序是：現在的貼圖（平鋪 3×3）、原版參考、SR2 原始貼圖。
SR2 貼圖只當內部參考，不打包進 mod。
- `Magma/`、`Ice/`、`Ruins/`、`Caves/` 是 `sr2_resource/Assets/Environment/Prefab/<區>/` 底下的貼圖。
- `Mat/` 是 `Environment/Material/Texture/`。
- `T2D/` 是 `Texture2D/`。

## 做法（全部方塊共用）

使用者 2026-12-10：除了樹幹側面，其他都要修；每張都要做連接與隨機，並且從多個機位量測。

1. **連接材質**：照彩虹原野的做法（`paint_rf_connected.py`、`PositionTiledBlockModel`）。
   - 一張 64×64 的無縫大圖切成 4×4 塊，每一面依方塊的世界座標取對應的一塊。
   - 這樣 4 格寬的岩壁、地面是一整片連續的岩層或沙地，不再是同一個 16 px 方格重複。
   - 原本的 16 px 貼圖保留給物品圖示和粒子。
2. **隨機材質**：每個方塊 4 款，用原版加權變體，不旋轉。
   - 每款最外 1 px 和基本款相同，任兩款相鄰都無縫。
   - 有連接材質的方塊，4 款是 4 張不同的 64×64 大圖。
   - 樹葉和樹幹頂面只做隨機，不做連接。
3. **原版借結構，SR2 借顏色和筆觸**。
   - SR2 的地形是低對比、柔和的手繪筆觸。
   - 原版只借密度、層理方向和孔洞比例（工法 B）。
4. **連貫性檢查**：每張自身平鋪、每對變體相鄰、64×64 大圖的環繞，以及鄰接方塊並排。
   - 跑 `audit_biomes.py`，接縫比 ≤ 1.15。
   - 最大單色 ≤ 40%，色數不少於 5。
5. **多機位量測**：每座島在改動前後各拍同一組機位，並排比較。
   - 機位：平視、高空俯瞰、近距離岩壁或地面、遠景。
   - 舞台：熔岩谷 `ev_reshape`，粉雪崖 `route_a_m2`，星光海濱 `ss_reshape`。

---

## 一、熔岩谷

| 方塊 | 用途 | SR2 參考 | 原版參考 | 對照後的重點 |
|---|---|---|---|---|
| `ember_ash_rock` | 火山灰岩 | `T2D/envAshCobbled01`、`Mat/envAshSand01` | `basalt_side` | SR2 是深灰藍、圓潤卵石狀的灰燼岩；現在的是紫黑底上有黑色橫條。改成低對比的圓卵石簇。 |
| `ember_boulder_rock` | 紫灰巨石 | `Magma/envMagmaRockHardened01`、`02` | `tuff` | SR2 是灰紫、大片平滑的硬化熔岩，帶細裂縫；現在的是粉紫鼓包、對比太高。降飽和、加大板塊、加細裂縫。 |
| `ember_boulder_rock_dark` | 暗色巨石 | `Magma/envMagmaRockHardened03`、`T2D/envDarkRockWall01` | `blackstone` | 同上，暗一階、偏藍紫。目前左右接縫 1.23 偏高。 |
| `ember_clay_orange`／`_red`／`_yellow` | 三色黏土層（側面） | `Mat/strat_banding`（岩層遮罩）；SR2 熔岩谷沒有專用黏土貼圖 | 原版陶土（`orange_`／`red_`／`yellow_terracotta`），惡地層理 | 保留水平層理。連接大圖讓層線跨格連續、時斷時續，不再每 16 px 重複同一條波浪。 |
| `ember_clay_*_top` | 黏土頂面 | `Magma/envMagmaRockHardened02` | `terracotta` | 頂面目前是重複的斑點，改成低對比的乾裂泥面。 |
| `ember_soil` | 熔岩谷的土 | `Mat/envSoil01`、`02` | `coarse_dirt` | SR2 是柔和的暖棕；現在的是灰橘碎噴點，太雜。 |
| `ember_grass_top`、`ember_teal_grass_top`（含 v1～v3） | 琥珀草、青綠草頂 | `T2D/envFieldsGrass_GreenMagma` | `grass_block_top` | 隨機款已經有了（PR #40）；再補 64×64 連接大圖。側面不動。 |
| `ev_magma_crack` | 裂紋熔岩岩 | `Magma/envMagmaLavaPool01`、`envMagmaDecal_RockCrack01_emissive` | `magma` | SR2 的裂縫是樹枝狀、斷續的；現在的是整齊的六角蜂巢，平鋪後是格網。改成跨格連續的分岔裂縫。 |
| `ev_amber_glow` | 琥珀發光岩 | 同上（發光裂紋） | `shroomlight` | 團塊太規則；連接大圖做大小不一的團塊。 |
| `ember_cypress_leaves` | 柏樹樹冠 | `T2D/objMagmaTreeCanopy01`、`objMagmaTrees01` | `spruce_leaves` | SR2 是暗紅、成片的柔和葉瓣；現在的是黃白高對比碎點。只做隨機。 |
| `ember_red_shrub` | 焦黑樹樹冠 | `Magma/objMagmaPlants01` | `mangrove_leaves` | 上下接縫 1.26 偏高；葉瓣加大。只做隨機。 |
| `ev_palm_leaves` | 棕櫚葉 | `Magma/objMagmaPalmTrees01`（葉片） | `jungle_leaves` | SR2 是寬大的綠色羽狀葉；現在的是綠白碎點。只做隨機。 |
| `ev_amber_log_top`、`ev_charwood_log_top`、`ev_palm_log_top` | 樹幹頂面（側面不動） | `T2D/objMagmaTrees01`、`Magma/objMagmaPalmTrees01` | `acacia_log_top`、`dark_oak_log_top`、`jungle_log_top` | 現在的頂面每格都是同一個方框年輪，平鋪後像磁磚。改成原版式的同心年輪加外圈樹皮，4 款隨機。 |

## 二、粉雪崖

| 方塊 | 用途 | SR2 參考 | 原版參考 | 對照後的重點 |
|---|---|---|---|---|
| `frozen_stone` | 冰凍岩 | `Ice/envIceRock01`、`envIceRock03` | `stone`（密度）、`packed_ice`（色） | SR2 是飽和的青藍冰岩，上面有網狀光紋；現在的是灰藍碎石。 |
| `frozen_stone_bricks` | 冰凍石磚 | `Ruins/envRuinBlocks`、`T2D/objRuinSlimeStatueIce01` | `stone_bricks` | 上下接縫 3.62，多半是磚縫，要進遊戲確認。磚面加柔和倒角；4 款隨機各自的裂紋不同。 |
| `icy_glacier_stone` | 冰川岩 | `Ice/envIceRock03_cracked`、`T2D/objIce_RockLayeredReef01` | `blue_ice` | SR2 有裂開的冰面和層狀冰岩；現在的是斜條紋。改成跨格的冰裂。 |
| `sr2_glacier_ice` | 冰川冰 | `Ice/strat_curlyIce`、`T2D/envIceRock03_soft` | `packed_ice` | 單色佔 47%，偏平。加捲曲的冰層紋。 |
| `sr2_snow` | 雪 | `Ice/envIceSnow01`、`02` | `snow` | SR2 的雪偏藍紫、有柔和起伏；現在的是青色斜紋。 |

## 三、星光海濱

| 方塊 | 用途 | SR2 參考 | 原版參考 | 對照後的重點 |
|---|---|---|---|---|
| `ss_blue_rock`、`ss_cyan_rock`、`ss_magenta_rock`、`ss_pink_rock`、`ss_white_rock` | 五色岩 | `Mat/mtnRockReef01`、`objRockLayeredReef01`～`03`、`T2D/mtnRock01_purple` | `calcite`（柔和亮面）、`tuff`（密度） | SR2 的岩石是層狀、帶柔和流紋；現在的是同一種氣泡紋換五種顏色。保留各自的顏色，結構改成層狀流紋，五色各自不同。 |
| `ss_cave_rock` | 洞穴岩 | `Caves/envCavesWalls01_dif`、`envCavesCeiling01_dif` | `deepslate` | SR2 是水平帶狀的洞壁。 |
| `ss_golden_sand`、`ss_blue_sand`、`ss_pink_sand` | 三色沙 | `Mat/envSand01B`、`C`、`D` | `sand` | SR2 是極低對比的細沙。藍沙、粉沙單色佔 42%，相鄰像素又幾乎都不同（雜點），改成柔和的沙粒簇。 |
| `ss_sandstone`（側、頂、底）、`ss_sandstone_amber`、`ss_sandstone_rose`（含頂） | 砂岩家族 | `Mat/strat_banding`＋沙色；SR2 沒有專用砂岩 | `sandstone` 家族、`red_sandstone` | 側面維持原版砂岩分層，連接大圖讓層線跨格；頂、底改得更柔和。 |
| `ss_ruin_stone`、`_pale`、`_rose` | 遺跡石 | `Ruins/envRuinBlocks`、`envRuinBlocks02`、`envRuinStone_pink`、`envRuinStone_tabby` | `smooth_stone` | 現在幾乎是一片純色。SR2 是大塊圓角石塊帶倒角；改成大塊石面，接縫落在 64×64 大圖裡。 |
| `ss_ruin_seam` | 遺跡石縫 | `Ruins/envRuinBlocks_detail` | `stone_bricks` | 同上，帶石縫。 |
| `ss_ruin_carving` | 遺跡刻紋 | `Ruins/envRuinBlocks_detail`、`T2D/envRuinStone_honey` | `chiseled_stone_bricks` | 刻紋要看得出來（照雕紋規則，用星光代表生物的頭像）。 |
| `ss_star_glow` | 星光發光岩 | `Mat/objPopClusterPink`、`spcGlitter` | `glowstone` | SR2 是深粉紫底上點點星光；現在的是淡粉圓泡。 |
| `ss_puffball_log_top` | 噗噗菇樹幹頂（側面不動） | `T2D/objOvergrownMushroom01` | `mushroom_stem` | 現在是 3×3 磁磚方框，平鋪成格子。改成年輪狀菌柄截面。 |
| `starlight_blue_grass_top`、`starlight_pink_grass_top`（含 v1～v3） | 藍、粉草頂 | `T2D/envFieldsGrass_Blue`、`_Pink` | `grass_block_top` | 隨機款已經有了；再補連接大圖。 |
| `starlight_blue_leaves`、`starlight_pink_leaves` | 藍、粉樹冠 | `Mat/treeReefSwirl01`、`objPopClusterPink` | `azalea_leaves`、`cherry_leaves` | 現在是高對比碎點；SR2 是柔和的大葉瓣。只做隨機。 |

不在這份表：`ss_mangrove_wood`（整塊都是樹皮，算樹幹側面）、各種樹幹側面。

SR2 參考比較弱、要再找的：
- 熔岩谷黏土：SR2 沒有黏土貼圖。
- 星光砂岩：SR2 沒有專用砂岩。
- 棕櫚樹幹頂：SR2 只有一張整棵樹的貼圖。

---

## 四、資源點尺寸（SR2 原始模型量測）

量法：讀 `sr2_resource/Assets/Actor/ResourceNodes/*/*.glb` 的頂點範圍，只算地面以上的部分。
換算：SR2 玩家模型 `Debug/playerMesh.glb` 高 2.04 m，對應 Minecraft 玩家 1.8 格，所以 1 m ≈ 0.88 格。

| 資源點 | SR2 模型 | SR2 地上尺寸（寬×高×深，m） | 換算（格） | 現在（格） | 要改 |
|---|---|---|---|---|---|
| 間歇泉（滿） | `resourceNode_spout` | 2.50 × 2.52 × 2.45 | 2.2 × 2.2 × 2.15 | 1.5 × 1.75 × 1.5 | 寬深各放大到 2.25 格（模型 -10..26 px），高到 2.2 格（要用上方那格）。 |
| 間歇泉（空殼） | `resourceNode_spoutBase` | 2.31 × 0.55 × 2.32 | 2.0 × 0.5 × 2.0 | 1.5 × 0.5 × 1.5 | 寬深放大到 2.0～2.25，高不變。 |
| 間歇泉內容：熔岩粉、原始油、絲沙、深海鹵水 | `resourceNode_Spout_LavaDust`／`_Primordy`／`_SilkySand`、`resourceNode_deepBrine` | 噴口 1.25～1.9 寬、1.7～1.9 高 | 1.1～1.65 寬 | 液面 0.5 寬 | 液面跟著外殼放大；各自的噴口寬度照 SR2。 |
| 間歇泉內容：夢幻泡泡 | `resourceNodeSpoutDreamBubble` | 2.91 × 0.70 | 2.55 × 0.6 | 同上 | SR2 是扁平寬池，不是高噴口。 |
| 間歇泉內容：完美雪花 | `resourceNodeSpoutPerfectSnowflake` | 4.80 × 4.80（平放雪花） | 4.2 寬 | 同上 | SR2 的雪花底座特別大；建議做 3 格寬以內的平放雪花，超出的部分用粒子。 |
| 礦脈（底座） | `resourceNode_ore`／`_base` | 2.07 × 1.89 × 2.58 | 1.8 × 1.65 × 2.25 | 1.88 × 1.88 × 1.44 | 深度放大到 2.25 格，高降到 1.65 格。 |
| 礦脈內容：光輝礦 | `resourceNode_radiantOre_top` | 1.80 × 1.32 × 1.73 | 1.6 × 1.15 × 1.5 | 0.94 × 1.56 × 0.69（全部內容同一個大小） | 每種內容照 SR2 各自的大小，不再共用一個晶簇。 |
| 礦脈內容：錫花瓣 | `resourceNode_tinpetal_top` | 1.77 × 1.24 × 1.83 | 1.55 × 1.1 × 1.6 | 同上 | 寬而扁的花瓣簇。 |
| 礦脈內容：果凍石 | `resourceNode_jellystone_top` | 0.91 × 0.98 × 1.18 | 0.8 × 0.85 × 1.05 | 同上 | 比現在矮小。 |
| 礦脈內容：奇異鑽石 | `resourceNode_diamond_top` | 1.08 × 1.12 × 1.24 | 0.95 × 1.0 × 1.1 | 同上 | |
| 礦脈內容：黑靛石 | `resourceNode_indigonium_top` | 1.13 × 1.46 × 1.23 | 1.0 × 1.3 × 1.1 | 同上 | |
| 礦脈內容：史萊姆化石 | `resourceNode_SlimeFossil` | 2.13 × 2.15 × 1.59（自帶底座） | 1.85 × 1.9 × 1.4 | 同上 | SR2 的化石是整塊岩石，不放在一般底座上。 |
| 礦脈內容：水晶玻璃、漂流水晶、熔岩粉、完美雪花、絲沙 | SR2 沒有礦脈版（這些在 SR2 是間歇泉或其他來源） | — | — | 同上 | 沿用通用晶簇，大小取上面的中間值（約 1.0 × 1.2 × 1.0）。 |
| 蜂巢 | `resourceNode_hive`、`resourceNodeHiveWild` | 1.39 × 1.48 × 1.43 | 1.2 × 1.3 × 1.25 | 0.69 × 1.44 × 0.69 | 寬深放大到 1.25 格（模型 -2..18 px），高大致不變。 |
| 蜂巢（吊掛空殼） | `mesh_resourceNode_hiveHoneyEmpty` | 0.62 × 0.24 × 0.47 | 0.55 × 0.2 × 0.4 | 0.25 × 0.25 × 0.25 | 放大到 0.55 寬。 |

巨蛋不改（使用者 2026-12-10）。

**定案（使用者 2026-12-10 晚）**：比例用 1 m ≈ 0.88 格，只算地面以上；礦脈底座改成 SR2 的圓石。
`sr2_nodes_reference.png` 標的高度含埋在地下的部分（SR2 模型原點＝地面，礦脈 BaseMesh 下緣在 −1 m），不要拿來直接換算。
重新量過的地上尺寸（`resourceNodeOre*.glb` 各零件）：

| 資源點 | SR2 地上（m） | 定案（px，1 格 = 16 px） |
|---|---|---|
| 礦脈底座 | 1.87 × 1.02 × 2.11（斜躺的蛋，+z 端翹起） | 再放大 1.3 倍（使用者：「去找一些圖 然後把它放大」）：約 32 × 19 × 33。現在照 SR2 BaseMesh 的截面做成斜躺的蛋（8 段 × 16 片斜板＋翹起端的端蓋，層線畫在貼圖上；見下方逐一量測） |
| 礦脈整體高（含礦） | 光輝礦 1.45、果凍石 1.48、錫花瓣 1.57、奇異鑽石 1.64、黑靛石 1.72 | × 1.3：26、27、29、30、31 |
| 間歇泉外殼 | spoutBase 寬 2.3、高 0.55 | 28 寬、8 高 |
| 間歇泉噴口＋液柱 | 頂端 2.3～2.5 | 液柱頂 33 px＋水冠（不變） |
| 蜂巢 | 1.36 × 1.43 | 20 寬（不變） |

**逐一量測（使用者 2026-12-10：「體感礦物太小 樣式也與遊戲中不同 請你一個一個去量」）**：
`docs/art_spec_v7/models/sr2_ore_reference.py` 讀 SR2 的 `resourceNodeOre*.glb`，用同一個換算（1 m = 0.88 × 16 × 1.3 ≈ 18.3 px，SR2 原點 → 方塊 (8, 0, 8)）把每種礦的 ReadyMesh 與碎片轉成元素，存進 `sr2_ore_boxes.json`：
全部用旋轉元素（使用者：「記得能斜著放的就斜著放」），不用 1 px 體素：小塊和方正的晶體（光輝礦）一塊一個三軸旋轉方塊；
黑靛石主晶簇在垂直主軸的平面上分群，拆成 4 根斜的晶柱；果凍球、奇異鑽石原石用斜板殼（和岩石同一種做法）；錫花瓣每朵拆成 1 px 厚的花瓣薄片；化石等其他塊在幾種做法裡取和 SR2 體積最吻合的。
每種礦一張自己的貼圖（「材質也不要過度單一」）：顏色取 SR2 貼圖在最近表面點的顏色（光輝礦頂面藍、側面洋紅），k-means 成 4 個固有色、各 5 階（暗冷亮暖），加 2 px 像素簇與頂面亮邊。
岩石底座也改成照 SR2 BaseMesh 沿長軸每 0.125 m 量一次截面（斜躺的蛋，沒有唇邊，層線畫在貼圖上）。並排比對圖在 `docs/collab/models_review/resource_nodes/ores/`（左 SR2 原模型、右方塊版，同一個相機和比例）。

| 礦 | SR2 礦本體（m，地上） | 方塊版 |
|---|---|---|
| 果凍石 | 1.74 × 1.38 × 1.76（含石頭上的小果凍） | 86 個元素（大果凍球斜板殼＋小果凍旋轉方塊），頂 28 px |
| 光輝礦 | 1.62 × 1.19 × 1.56 | 18 個旋轉方塊，頂 27 px |
| 奇異鑽石 | 1.64 × 1.42 × 1.53 | 101 個元素（原石斜板殼＋碎晶），頂 31 px |
| 黑靛石 | 1.53 × 1.49 × 1.60 | 14 個旋轉晶柱，頂 31 px |
| 錫花瓣 | 1.60 × 1.11 × 1.65 | 42 片旋轉花瓣／花莖，頂 29 px |
| 史萊姆化石 | 1.56 × 1.43 × 1.41 | 58 個元素，頂 33 px（SR2 的化石有自己的矮底座；這裡坐在共用的岩石上） |
| 熔岩粉、絲絨沙 | SR2 沒有礦脈版 | 圓錐沙堆：兩段、每段 16 片斜板（「粉堆也改成斜坡」），底 y 14、頂 27 |
| 水晶玻璃、漂流水晶、完美雪花 | SR2 沒有礦脈版 | 沿用通用晶簇／雪花 |

---

## 五、實作紀錄（2026-12-10）

腳本：`docs/art_spec_v7/terrain/paint_island_connected.py <ember|powderfall|starlight> [--dry]`。
共用工具在 `ctm_core.py`，各種材質的生成器在 `island_gens.py`。

- **連接＋隨機**：每個方塊 4 組 64×64 大圖，每組切成 4×4 塊，共 64 塊 16 px 貼圖。
  - `PositionTiledBlockModel` 的 template 模式：一個方塊狀態 JSON 指定 `template`（`models/block/ctm/{cube4,grass4,leaves4}_<i>`）和 4 組 `maps`。
  - 每一面依世界座標取塊，再依（座標、面）的雜湊取組。
  - 4 組共用同一個大結構，只有細節不同；交界是 1.2～4.2 px 的鋸齒帶，任兩組相鄰都接得上。
  - Java 必須自己烘焙幾何（`getTopGeometry().bake(...)`）：`ResolvedModel.bakeTopGeometry` 會不管貼圖、每個模型只快取一份，所有共用模板的方塊都會變成第一個方塊的貼圖。
- **9×9 鄰接預覽**：`build/previews/island_<島>_9x9.png`。
  - 照 worldgen 真正的鄰居排出 9×9：熔岩谷是黏土層＋草蓋，粉雪崖是雪＋冰凍岩，15% 冰川岩；星光海濱見下。
  - 每個方塊都檢查：大圖環繞、4 組隨機混拼 8×8 的格線強度（≤ 1.15）、最大單色、色數。
  - 草頂的格線拿原本已核可的 4 款當基準（+0.15 內算過）。
- **樹幹頂**：只做隨機，4 款。用 blockstate 加權變體，含 axis 旋轉；截面不做連接。
- **遺跡刻紋**（`ss_ruin_carving`）：每格一個完整的 Flutter 頭像浮雕＋斜面外框。外框是刻意的，所以不做格線檢查，也不做錯位。
- **資源點**：照第四節的 SR2 量測重做大小。
  - 斷面：內容物切在 16 px 格線上，UV 用世界座標 mod 16。
  - 礦脈底座與間歇泉外殼依腳下方塊頂面的平均色＋礦種顏色染色（`NodeGroundTint`）。
