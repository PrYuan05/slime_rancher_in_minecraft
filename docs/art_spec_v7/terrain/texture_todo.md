# 主島地形：待畫材質清單（彩虹原野、熔岩谷、粉雪崖、星光海濱）

各島分開列；「腳本暫畫」是用 `docs/art_spec_v7/terrain/paint_*.py` 程式畫的，已經放進遊戲，也過了 skill 檢核，但還不是手繪定稿；「原版」是島上還在用的原版方塊，需要新畫一張並新增方塊。

---

# 一、熔岩谷（Ember Valley）

路徑都在 `src/main/resources/assets/mcslime/textures/block/`，16×16。
目前這些都是 `docs/art_spec_v7/terrain/paint_ember_reshape.py` 用腳本暫畫的版本：已經放進遊戲，也過了 skill 檢核，但還不是手繪定稿。
原圖備份在 `.texture_backups/2026-12-09_ember_reshape/`。
手繪定稿之後，請不要再跑腳本覆寫（或先把該項從腳本的 `build()` 拿掉）。

## A. 新方塊（取代島上最後的原版方塊）

| 檔名 | 方塊／用途 | 取代原版 | 現實參照 | 原版基準（只借結構） | 重點 |
|---|---|---|---|---|---|
| `ev_magma_crack.png` | 裂紋熔岩岩：西側火山高地的岩板 | magma_block | 夏威夷繩狀熔岩的裂縫 | block/magma（裂縫密度） | 80% 深灰紫岩殼 + 20% 發光裂縫；裂縫半封閉、不要蜂巢；外緣 1 px 暗紅緩衝。遠看目前太暗，裂縫可再亮一點 |
| `ev_charwood_log.png`／`_top.png` | 焦紅灰木：火山高地扭曲樹的樹幹 | dark_oak_log | 森林大火後的焦木（龜裂碳化鱗片） | dark_oak_log／_top | 方塊狀龜裂鱗片；縫裡帶少量暗紅餘燼色 |
| `ev_amber_log.png`／`_top.png` | 琥珀柏：東側高崖柏樹的樹幹 | acacia_log | 義大利柏樹皮 | acacia_log／_top | 暖琥珀褐、縱向纖維 |
| `ev_palm_log.png`／`_top.png` | 熔岩谷棕櫚：北側瀑布峽谷的樹幹 | jungle_log | 椰子樹幹葉痕環 | jungle_log（只借比例） | 每 4 px 一圈葉痕；上緣亮、下緣暗，相鄰欄錯開 1 px |
| `ev_amber_glow.png` | 琥珀發光岩：大洞穴與瀑布密室頂上的燈 | shroomlight | 琥珀、發光真菌團 | shroomlight | 團塊感；亮度 15 |
| `ev_ochre_poppy.png` | 赭黃罌粟：東側溪谷的花（十字模型） | orange_tulip | 加州罌粟 | block/poppy（花頭高度、莖長） | 杯狀四瓣、深褐花心、橄欖綠莖葉 |
| `ev_sun_daisy.png` | 烈陽雛菊：東側溪谷的花 | dandelion | 金盞菊／黃色雛菊 | block/oxeye_daisy | 一圈金黃花瓣、橘色花心 |
| `ev_teal_bell.png` | 青綠垂鈴花：北側青綠草上的花 | blue_orchid | 風鈴草 | block/blue_orchid（莖葉） | 兩朵下垂的青綠鈴鐺 |
| `ev_amber_tuft.png` | 琥珀乾草叢：取代乾草與枯灌木 | short_dry_grass、dead_bush | 秋天的芒草叢 | block/short_dry_grass | 6 片從中心扇開、彎向兩側的琥珀草葉 |

## B. 重畫的既有貼圖

| 檔名 | 用途 | 問題 | 重點 |
|---|---|---|---|
| `ember_grass_side.png` | 琥珀草方塊側面 | 原本草只蓋上 3~4 列，1 格台階會一圈圈露出棕土，看起來像直切等高線 | 草皮垂下 9~14 列、下緣參差滴垂（相鄰 2~3 欄共用長度），只在底部露土；顆粒和頂面接得上 |
| `ember_teal_grass_side.png` | 北側青綠草方塊側面 | 同上 | 同上 |

## C. 還沒做、之後要畫的（下一輪）

| 項目 | 現況 | 建議 |
|---|---|---|
| 焦黑樹的樹冠 | 用 `ember_red_shrub`，冠形偏方 | 冠形在地形程式裡改；貼圖可補一張焦紅灰專用樹葉（約 15% 透空） |
| 棕櫚葉 | 北側還沒有棕櫚樹 | 新增 `ev_palm_leaves.png`：翠綠、長條羽狀，參照原版 jungle_leaves 的透空率 |
| 瀑布密室的岩台 | 平滑砂岩配紫色條紋，看起來像圓柱 | 地形要先改；可能需要一張青綠峽谷用的岩壁貼圖 |

---

# 二、彩虹原野（Rainbow Fields）

### A. 腳本暫畫、待手繪定稿

| 檔名 | 用途 | 腳本 | 重點 |
|---|---|---|---|
| `rf_coral_rock.png`／`rf_coral_rock_light.png` | 海岸粉紅珊瑚柱 | paint_rainbow_reshape.py | 多孔珊瑚石；淺色版給柱頂與受光面 |
| `rf_cypress_leaves.png` | 修長水滴圓錐祖母綠柏樹 | paint_rainbow_reshape.py | 細密鱗片狀針葉，透空少 |
| `rf_bonsai_leaves.png` | 高崖 S 型盆景巨樹的粉紅樹冠 | paint_rainbow_reshape.py | 參照原版 cherry_leaves 的亮度；團簇加暗縫，約 16% 透空 |
| `rf_glow_vine.png`／`rf_glow_vine_top.png` | 從盆景樹冠垂下的發光花藤；_top 是接樹冠的第一節 | paint_rainbow_reshape.py | 玫瑰褐藤、粉葉、奶油色發光花；_top 上緣要接得上樹冠 |
| `rainbow_grass_side_overlay.png` | 彩虹草側面（灰階，遊戲依位置染色） | paint_rainbow_reshape.py | 草皮垂下 9~14 列、下緣參差；只畫明暗 |
| `sr2_soft_rock.png`／`_light`／`_dark` | 灰紫麵包狀巨岩的三層岩色（彩虹原野主岩，熔岩谷也借用暗色版） | paint_route_a_rf.py | 啞光軟岩、圓潤像素簇，不要直條紋 |
| `sr2_sand.png`／`sr2_sandstone.png` | 海岸暖米黃沙、平滑沙岩 | paint_route_a_rf.py | 柔和窄明度跨度 |
| `sr2_soil.png` | 各島共用的土 | paint_route_a_rf.py | 暖褐，跟各島草側面的下緣接得上 |
| `gordo_geyser_top.png` | Gordo 洞噴泉口 | paint_route_a_rf.py | 圓形噴口、青色水光 |

### B. 還在用原版、要新畫的

規格要「灌木與金瓣花緊貼巨岩岩腳成簇群聚」，目前花全是原版：

| 原版 | 建議新方塊 | 現實參照 | 重點 |
|---|---|---|---|
| dandelion、oxeye_daisy | `rf_gold_petal`（金瓣花，規格點名） | 金盞花、毛茛（亮面花瓣） | 十字模型；金黃杯狀花瓣、奶油高光 |
| pink_tulip | `rf_blossom_tulip`（櫻花鬱金香） | 粉色鬱金香 | 和盆景樹冠同一組粉色 |
| cornflower、blue_orchid | `rf_mint_bell`（薄荷鈴花） | 風鈴草 | 薄荷青，呼應草海的青色段 |
| allium | `rf_puff_ball`（紫絨球花） | 蔥花 | 灰紫，呼應巨岩 |

---

# 三、粉雪崖（Powderfall Bluffs）

這座島的完整重塑不在這次的規格「三」裡，下面只列目前的狀況。

### A. 腳本暫畫、待手繪定稿

| 檔名 | 用途 | 腳本 |
|---|---|---|
| `sr2_snow.png` | 島上的雪（帶青淡藍） | paint_route_a_m2.py |
| `sr2_glacier_ice.png` | 冰川冰（取代原版 packed_ice、blue_ice） | paint_route_a_m2.py |
| `ruby_grass_block_top.png`／`_side.png` | 溫泉綠洲的紅寶石草 | paint_route_a_m2.py |
| `glacier_snow_cap.png`／`_side.png`、`glacier_ice_core.png`、`glacier_deep_ice.png`、`glacier_icicle.png` | 冰川台地的雪帽、冰芯、深冰、冰柱 | paint_glacier_blocks.py |
| `chiseled_monolith_ice*.png`（3 張） | 冰雕紀念碑 | paint_glacier_blocks.py |
| `cracked_ground_ice.png`、`aurora_crack.png` | 地面裂冰、極光裂縫 | paint_glacier_blocks.py |

### B. 還在用原版、要新畫的

| 原版 | 用在哪 | 建議 |
|---|---|---|
| short_grass | 紅寶石草綠洲上的短草 | `pb_ruby_tuft`：紅寶石色草叢，跟 ruby_grass_block 同色 |
| oxeye_daisy | 綠洲的花 | `pb_frost_daisy`：白瓣、淡青花心的雪地小花 |
| pearlescent_froglight | 冰洞頂上的燈 | `pb_glacier_glow`：冰藍發光冰晶 |
| snow（雪片層） | 冰川地面的薄雪 | `pb_snow_layer`：用 sr2_snow 同一組色，否則薄雪和雪方塊顏色對不上 |

### C. 借用熔岩谷的方塊（建議換成粉雪崖專屬）

- `ember_cypress_leaves`：粉雪崖的尖塔狀樹。
- `ember_red_shrub`：綠洲灌木。
- `ember_spike_flower`：綠洲花。

在雪地裡會帶熔岩谷的暖橘色調，可以考慮各畫一張粉雪崖的冷色版。

# 四、星光海濱（Starlight Strand）

腳本：`docs/art_spec_v7/terrain/paint_starlight_reshape.py`（材質設定卡在檔頭）。備份在 `.texture_backups/2026-12-09_starlight_reshape/`。

### A. 新方塊，腳本暫畫、待手繪定稿

| 方塊 | 取代 | 用在哪 | 手繪重點 |
|---|---|---|---|
| `ss_pink_rock`／`ss_magenta_rock` | 粉紅／洋紅染色陶土 | 東半部（粉紅側）岩石、岩柱 | 水蝕石灰華的圓坑，粉紅帶白 |
| `ss_blue_rock`／`ss_cyan_rock` | 淡藍／藍染色陶土 | 西半部（藍側）岩石 | 同上，鈷藍與天藍 |
| `ss_white_rock` | 白染色陶土 | 兩側的粉筆白岩帶、大圓石 | 粉筆白、極淡紫灰陰影 |
| `ss_pink_sand`／`ss_blue_sand` | 紅沙／黏土 | 水底與水邊 | 極細珊瑚沙，跨度要很窄 |
| `ss_mangrove_wood` | 去皮櫻花木 | 紅樹林樹幹、氣根、根步道、巨樹 | 淡紫灰紅樹皮，縱向細纖維 |
| `ss_puffball_log`（＋`_top`） | 櫻花原木 | 泡芙樹樹幹 | 深莓紫縱裂樹皮 |
| `ss_star_glow` | 珠光蛙明燈 | 巨牆裂口、海蝕洞頂的發光石 | 淡粉藍螢石團塊 |
| `ss_spiral_shroom` | 原版花 | 岩腳、海蝕洞的紫羅蘭螺旋菇 | 3 層螺旋菌傘、淡粉褶緣（十字模型） |

### B. 還在用、建議之後換掉

- `sand`（北端金沙地面）目前指到彩虹原野的 `sr2_sand`；可另畫偏金橘的 `ss_golden_sand`。
- 北端砂岩用熔岩谷的 `ember_clay_yellow`／`ember_clay_red` 做色帶；可畫星光海濱專屬的金黃砂岩兩色。
- `dry_grass` 在北端金沙上指到熔岩谷的 `ev_amber_tuft`；可畫偏金的 `ss_dune_tuft`。
