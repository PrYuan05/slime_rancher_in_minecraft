# 地形草、葉、石、原木：材質設定卡（Step 0）

腳本：[`paint_terrain.py`](paint_terrain.py)（工法 C：原版骨架排名重映射＋色相偏移色階）。2026-12-08。

**原則：生成用的方塊要和生成時的上下、周圍方塊一起看。** 下表「生成時的鄰居」是從
`world/RainbowIslandSurfaceRules.java` 與 `world/terrain/TerrainKits.java`（新群島地形）讀出來的。

| 方塊 | 這是什麼 | 物理特性與明度策略 | 現實參照 | 原版骨架（借什麼） | 生成時的鄰居 → 決定 |
|---|---|---|---|---|---|
| 星光粉／藍草 `starlight_*_grass` | Starlight Strand 的發光草原，粉與藍兩區 | 柔軟、啞光短草；頂面窄跨度（V 0.64~0.95），點綴 2 px 星光亮點 | 粉紅芒草（Muhlenbergia）、藍羊茅 | `grass_block_top`（雜訊草簇）、`grass_block_side(_overlay)`（下垂草邊） | 下面是**原版泥土**，岸邊紅沙／黏土，岩層是粉、洋紅、淺藍、白陶瓦，峭壁方解石 → 側面泥土帶**直接用原版泥土的排列**（和下面那格無縫接），`starlight_dirt` 用原版泥土色盤；草色保持高明度，和陶瓦的暗粉紫拉開 |
| 星光粉／藍葉 `starlight_*_leaves` | 同區樹冠 | 花瓣般的葉叢，cutout 透空 | 櫻花、藍花楹 | `cherry_leaves`（團塊花瓣與透空） | 長在星光草上 → 與草同色系、暗部往紫／藍 |
| 餘燼橘草 `ember_grass` | Ember Valley 乾燥焦草 | 乾硬、啞光；焦黑小簇 | 乾旱草原的枯黃禾草、野火後的焦土 | `grass_block_top`、`grass_block_side` | 新地形下面 1~2 格是**原版 coarse_dirt**，周圍凝灰岩、玄武岩、黑石、岩漿 → 側面泥土帶與 `ember_soil` 用 coarse_dirt；草色壓在 V 0.44~0.82，不比黑石更搶眼 |
| 餘燼青草 `ember_teal_grass` | 火山北側的青綠草 | 同上 | 地熱區的藻綠苔原 | 同上 | 同上 |
| 餘燼柏葉 `ember_cypress_leaves` | 金橘色柏樹冠 | 細碎團塊，亮部往黃、暗部往紅 | 秋天的落羽松 | `azalea_leaves`（細碎團塊；`mangrove_leaves` 的垂條不像柏樹，換掉） | 種在餘燼草上 → 比草亮、更黃 |
| 凍石 `frozen_stone` | Powderfall 的主岩層 | 堅硬、層狀；中窄跨度，左上霜簇 | 凍結的板岩／片麻岩 | `deepslate`（水平層理） | 周圍是雪塊、浮冰、藍冰、冰河石 → 用**水平層理**和浮冰／藍冰的斜向冰紋分開；色相藍灰、比浮冰暗 |
| 冰河石 `icy_glacier_stone` | 冰河冰夾著石的帶狀岩 | 半透光感、亮；低飽和青白 | 冰河冰（藍綠白） | `calcite`（柔和團塊） | 和浮冰同一帶出現 → 色相偏青（H≈190）、更白，和浮冰的紫藍明確區分 |
| 凍石磚 `frozen_stone_bricks` | 凍石的建材 | 切割石磚 | 花崗岩磚 | `stone_bricks`（2 層錯縫） | 和凍石同色階 |
| 紅木 `redwood_log/_top/_leaves` | Powderfall 的巨木 | 纖維狀深溝樹皮、淺鮭色木心；深青針葉 | 北美紅杉 | `spruce_log(_top)`、`spruce_leaves` | 種在雪地 → 樹皮暗紅褐、葉深青，和雪的白形成高對比 |
| 極光松 `aurora_pine_log/_top/_leaves` | 會發光（光度 9）的極光松 | 藍灰樹皮；葉為低飽和青綠＋少量粉紅光點（80/20） | 藍雲杉＋極光 | `dark_oak_log(_top)`、`spruce_leaves` | 種在雪地 → 冷色系；粉紅點只佔葉面約 5% |
| 彩虹草 `rainbow_*` | Rainbow Fields 依位置染色的草 | tintindex 灰階，只負責明暗；保持高明度讓染色鮮豔 | — | `grass_block_top`、`grass_block_side_overlay`、`short_grass`、`tall_grass_*` | 下面是**原版泥土**（模型本來就用原版泥土）、周圍方解石與沙 → 只重排灰階結構 |

## 檢核結果（`inspect_vanilla_texture.py`）

重畫後剩下的警告都**不多於同類原版貼圖**（「不比原版差」）：

- 草側面 `[12]`、`starlight_dirt` `[2,12]`、`ember_soil`／餘燼草側面 `[10,11,12]`：泥土帶刻意沿用原版 dirt／coarse_dirt 的顏色去接生成時的下層方塊；原版 dirt `[2,12]`、coarse_dirt `[2,10,11,12]` 本身就是這樣。
- 草頂面、紅木葉、極光松葉 `[4]` 孤兒像素：原版 `grass_block_top` 與 `spruce_leaves` 的雜訊結構，原版 spruce_leaves 也有 `[4]`。
- 原木頂面 `[15]` 直線：年輪的方框是刻意的直線（原版 spruce／dark_oak 的頂面也是 `[15]`）。
- 彩虹草 `[2,11,15,16]`：灰階染色貼圖沒有色相；植物剪影規則和原版 `short_grass` `[11,15,16]` 相同。

## Powderfall 冰川重塑：四種低噪冰方塊（2026-12-09）

腳本：[`paint_glacier_blocks.py`](paint_glacier_blocks.py)。參考：Norma Martínez 的 Powderfall 環境藝術（融冰外殼、冰浪、冰柱）、Kate Probeck 的 Powderfall 關卡美術（切角冰巨石、雪坡小徑）。

| 方塊 | 這是什麼 | 物理特性與明度策略 | 現實參照 | 原版骨架 | 生成時的鄰居 → 決定 |
|---|---|---|---|---|---|
| 冰川雪冠 `glacier_snow_cap` | 冰浪、冰牙、冰巨石頂上 2~3 格厚的圓潤雪冠 | 鬆軟壓實的粉雪，V 0.86~0.97 大淡圓簇；側面上緣雪、下緣圓弧雪簷 | 冰川雪簷（cornice） | `calcite` | 疊在冰芯／冰巨石上 → 比 `sr2_snow` 白，雪冠才讀得出來；頂面隨機轉向 |
| 冰川冰芯 `glacier_ice_core` | 冰浪、冰牙、冰柱本體 | 半透明（α 204~232）、模型 `light_emission` 15 自發光（低光度被光照圖染黃，15 才中性），不放真光源 | 冰川藍冰、冰洞透光冰壁 | `ice`（斜向高光條） | 天空與暗色崖壁前 → 冰藍、低噪大色帶 |
| 雕琢冰巨石 `chiseled_monolith_ice` | 內圈層層錯落的切角冰巨石 | 堅硬鈷藍（V 0.50~0.92），縱向切面色帶；約 2/7 的方塊有乳白裂紋（blockstate 隨機變體） | 冰山斷面藍冰、南極藍冰原 | `blue_ice`（明度跨度） | 整片同方塊 → 不畫外框，避免網格 |
| 龜裂地冰 `cracked_ground_ice` | 低平台、冰階的青色龜裂硬冰 | 環面 Voronoi 冰片，裂縫亮白＋右下 1 px 深青 | 貝加爾湖龜裂冰面 | `packed_ice`（色相、明度） | 接雪坡與冰川石 → 青色、比雪暗；四向隨機轉向 |

檢核：`[18]` 平滑度與 `[12]` 色相偏移的提醒是刻意的（規格要求低噪、SR2 的平滑手繪感），其餘通過。
