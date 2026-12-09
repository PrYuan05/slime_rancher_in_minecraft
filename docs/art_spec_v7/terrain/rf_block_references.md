# 彩虹原野方塊：SR2 與原版參考對照

對照圖：`run/rf_refs/rf_refs_1.png`、`rf_refs_2.png`（每列依序是現在的材質、原版參考、SR2 原始貼圖、SR2 實機畫面）。
SR2 貼圖路徑以 `sr2_resource/Assets/` 為根目錄。`Fields/` 指 `Environment/Prefab/Fields/Mesh/Materials/Textures/`，`Mat/` 指 `Environment/Material/Texture/`，`Res/` 指 `Actor/Resource/Mesh/Materials/Textures/`。SR2 貼圖只當內部參考，不打包進 mod。

| 方塊 | 用途 | SR2 參考 | 原版參考（借結構） | 對照後的重點 |
|---|---|---|---|---|
| `rainbow_grass_top` | 全島草地頂面（依位置染色） | `Fields/envFieldsGrass01`（灰階草細節）、`envFieldsGrass_Rainbow`（染色色帶） | `grass_block_top` | SR2 是低對比的柔和草葉筆觸，現在的是白色高對比噴點。顏色交給染色，貼圖只放柔和的葉片簇。 |
| `rainbow_grass_side_overlay` | 草側面（染色） | 同上 | `grass_block_side_overlay` | 已改成垂下 9~14 列、下緣參差（PR #32）。 |
| `rainbow_short_grass` | 草海短草（染色） | `Fields/objFieldsGrass01`（草片） | `short_grass` | SR2 的草葉寬、葉尖圓、像羽毛或扇形彎曲，不是細針。現在的鋸齒太碎、黑白對比太高。 |
| `rainbow_tall_grass_*` | 草海高草（染色） | `Fields/objFieldsGrass01` | `tall_grass_bottom`、`tall_grass_top` | 同短草；高草是大片羽狀葉，上半往外彎。 |
| `sr2_soft_rock` | 灰紫麵包狀巨岩主岩、平原岩座 | `Fields/envRockWall01`（岩壁）、`objDecoFieldsRocks01`（小岩） | `tuff`（密度）、`calcite`（柔和亮面） | SR2 是淡紫灰、低對比的**水平層理**；現在是隨機方塊斑，沒有層理。 |
| `sr2_soft_rock_light` | 巨岩淺色岩帶 | `Fields/envRockWall02` | `calcite` | 淡丁香紫水平薄層，對比比主岩更低。 |
| `sr2_soft_rock_dark` | 巨岩深處暗色岩（熔岩谷也借用） | `Mat/envRocky08`、`envQuarGround01` | `smooth_basalt`、`tuff` | 偏藍紫，大片多邊形板塊加細裂縫；現在的偏灰紫碎塊。 |
| `sr2_soil` | 草下面的土（各島共用） | `Fields/envFieldsDirt01`（原野土，藍紫色）、`Mat/envSoil01`（一般棕土） | `dirt`、`rooted_dirt` | SR2 原野的土是**藍紫色**，其他區是棕色。這個方塊各島共用，要不要給彩虹原野一款紫土待決定。 |
| `sr2_sand` | 海岸沙 | `Mat/envSand01B`、`envSand01C` | `sand` | SR2 是灰粉米色、極低對比；現在的偏黃。 |
| `sr2_sandstone_*` | 海岸平滑砂岩（頂／側／底） | `Mat/strat_banding`（岩層遮罩）＋沙色 | `sandstone_top`、`sandstone`、`sandstone_bottom` | SR2 沒有專用砂岩，用沙色加水平岩層；側面照原版砂岩分層。 |
| `rf_coral_rock` | 海岸粉紅珊瑚柱 | `Mat/envCoralTiling01`、`objplatformReefCoral01` | `tube_coral_block`（孔洞結構）、`brain_coral_block`（粉色） | SR2 是珊瑚紅粉底上大小不一的**圓孔**；現在的是斜條紋，沒有孔。 |
| `rf_coral_rock_light` | 珊瑚柱頂與受光面 | `Mat/envCoralTiling01`（局部） | `tube_coral_block` | 同上，亮一階。 |
| `rf_cypress_leaves` | 水滴形柏樹樹冠 | `Fields/objFieldsTree01`（樹冠） | `azalea_leaves`（密、透空少）、`spruce_leaves` | SR2 的柏樹是**青藍綠（teal）**大片柔和葉瓣，不是祖母綠；現在的偏綠又碎。 |
| `rf_cypress_log` | 柏樹樹幹 | `Fields/objFieldsTree01`（左側樹皮） | `spruce_log`、`spruce_log_top` | 暖棕長直纖維、夾橘色細條。 |
| `rf_bonsai_leaves` | 高崖 S 型盆景巨樹粉紅樹冠 | `Fields/objFieldsTree01_Blue`（葉瓣結構）、`Mat/objPopClusterPink`（粉色） | `cherry_leaves` | SR2 原野沒有粉紅樹冠貼圖：結構借原野樹冠的大葉瓣，顏色借粉色。 |
| `rf_bonsai_log` | 盆景巨樹樹幹 | `Fields/objFieldsTree01`（樹皮）、`Mat/objTreeBark03` | `cherry_log`、`cherry_log_top` | 暖棕直紋，不要現在的玫瑰色碎裂紋。 |
| `rf_glow_vine*` | 盆景樹冠垂下的發光花藤 | `Fields/objdecoFieldsFlowers03`（藤與燈花） | `cave_vines_lit`、`cave_vines_plant_lit` | SR2 是紫褐藤、成簇葉片加琥珀色發光球；現在的是粉色細藤。 |
| `gordo_geyser_top` | Gordo 洞噴泉口 | `Mat/objRockGeyser` | `chiseled_tuff_top`、`tuff` | SR2 是一整塊圓形石板，中央噴口、放射狀裂縫；現在每格各一個青色圓點，平鋪後像點陣。 |
| `cuberry_log`（果樹，可選） | 野生 Cuberry 果樹樹幹 | `Res/objCuberryTree01` | `jungle_log`、`jungle_log_top` | SR2 是金棕扭曲木紋；現在的是深藍直條紋。 |
| `pogofruit_log`（果樹，可選） | 野生 Pogofruit 果樹樹幹 | `Res/objPogoTree01` | `oak_log`、`oak_log_top` | SR2 是淺褐木；現在的是紫色。 |

不在這份表的：原版花（蒲公英、鬱金香等，`texture_todo.md` 二-B 建議換成彩虹原野自己的花）；果樹樹葉與樹苗（不在材質範圍）。
