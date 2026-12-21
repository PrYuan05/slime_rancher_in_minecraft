# 灰色迷宮「天空區（Hub / Impossible Sky）」建築材質對照表

> **用途**：提供給負責建造天空區建築的 Claude session 作為統一選材依據。  
> **範圍**：依使用者 2026-12-20 遊玩順序整理天空區全部建築（含 Waterworks 連接道；不含屬於 Waterworks `CentralPavilion` 的「Hub 大廳」）。  
> **參考圖庫**：本文件引用的 640px 寬縮圖全部位於同層目錄 [`sky_material_refs/`](./sky_material_refs/)。

---

## 一、全區色彩校準與三大關鍵觀察

### 1. 迷宮天空光偏粉校準原則
灰色迷宮天空區的大氣散射與晨昏光照（特別是遊戲時間 `05:00–06:30` 日出與 `17:00–19:30` 黃昏）會替整個畫面疊上一層強烈的**粉紅／粉紫濾鏡**。若直接看黃昏畫面，所有冷白／米灰石牆都會看起來偏粉紅。

本表所有色彩判斷均優先採用**中午至上午中性日光（遊戲時間 `07:30–12:30`）**或無 HUD 清晰日光錄影為基準：
- `螢幕錄製 2026-12-20 033259.mp4`（`06:04–07:45`，正午無 HUD，涵蓋連接道、Prisma 房 A/B/C/D、塔 B、塔 A）
- `play4/seg_003.mkv`（`00:25–04:55`，日光清晰，涵蓋 Prisma 房、塔 B、塔 A 門口）
- `play5/seg_002.mkv`（`02:00–03:50`，遊戲時間 `10:50–12:30` 正午強日光，涵蓋塔 A 上層、溫室謎題塔、塔 D 寶石門、塔 C）
- `play5/seg_008.mkv`（`00:10–00:55`，正午日光，涵蓋開關房內部與外觀）
- `play5/auto/163807_1316_123_-1066.jpg`（中性白光，涵蓋橋面砌石護欄與平滑主牆對比）

**校準結論**：SR2 天空區建築的本體石材**並不是粉紅色**，而是**冷調淺灰白～中性淺灰（略帶極微冷薰衣草灰或暖米白）**，搭配**溫潤霧面紅銅／古銅飾帶（陰影帶微青綠銅鏽感）**、**深炭灰／橄欖灰圓形金屬水管**、**藍綠色（Teal）苔蘚草地**，唯有**開關房**破例加入大面積**耀眼金黃色包板、純白柱與藍玻璃圓頂**。

> **對現有 `labyrinth_sky_*` 貼圖的提醒**：目前模組的 `labyrinth_sky_smooth`、`labyrinth_sky_ashlar`、`labyrinth_sky_coursing`（以及同系 `labyrinth_sky_pilaster` / `cornice` / `arch` / `voussoir` / `keystone`）貼圖本體皆帶有明顯的**暖粉褐／淡玫瑰色偏**（實機加上天空霧後會雙重偏粉）。若建築 session 希望貼近 SR2 中性日光色感，可優先混用 `mcslime:labyrinth_cream_brick`、`mcslime:labyrinth_pale_brick`、`mcslime:labyrinth_stone_brick` 與原版冷白／淺灰石材，或等材質 session 調整 `labyrinth_sky_*` 色偏（見第五節待畫／調整清單）。

---

### 2. 「光滑大石板」vs「一層層砌石」分布與 `labyrinth_sky_coursing` 像木頭的問題

使用者反映 `mcslime:labyrinth_sky_coursing` 看起來像木頭。檢視貼圖 `labyrinth_sky_coursing.png` 後確認原因如下：
- **現有貼圖問題**：`labyrinth_sky_coursing.png` 在 16×16 px 內切了 **4 條細長水平條紋**（每條僅 3–4 px，換算 ≈ 0.25 格高），且帶米白偏粉褐底色，比例扁細、橫縫過密，視覺上高度接近木板（planks）。
- **SR2 實際石工分為三類，且用途壁壘分明**：

| SR2 石工類型 | 實際出現部位 | 石塊尺寸與縫的樣子 | 證據縮圖 | 建議現有方塊對應 |
|---|---|---|---|---|
| **① 光滑大石板（Smooth Monolithic Slab）** | **絕大多數主結構**：全部圓柱塔主牆（塔 A/B/C/D/E、謎題塔、開關房）、拱廊立柱與拱面、花台弧牆、圓管內壁、室內弧牆 | 極大塊整面平滑曲面石板，幾乎無紋理顆粒；偶爾每隔 2–4 m 才有一道**極淺極細的直線拼縫**，遠看接近一體成形灰白石膏／石灰岩 | `1a_prisma_garden_stairs.jpg`、`4_tower_c_underside_hanging_pipes.jpg`、`7_tower_d_gem_door_day.jpg`、`8_puzzle_tower_daylight.jpg` | `mcslime:labyrinth_sky_smooth`（現有最平滑，但偏粉；若要冷灰白可改用 `minecraft:smooth_quartz` / `minecraft:calcite` / `minecraft:light_gray_concrete`；建議列冷灰白平滑石至待畫） |
| **② 大塊平整砌石（Large Smooth Ashlar）** | Prisma 房旁高塔外殼、圓頂花園外圍大高牆、部分塔身局部 | 單塊**高度約 0.7–1.0 m（近 1 格高）**、寬度約 **2–3 m**；表面光滑平整，接縫為**極淺的髮絲線**，絕非深溝密橫條 | `1a_prisma_garden_dome.jpg`（右牆）、`1b_prisma_tower_ext.jpg`（左塔身） | `mcslime:labyrinth_sky_ashlar`（偏粉）或 `mcslime:labyrinth_sky_smooth` 混少量 `mcslime:labyrinth_cream_brick` |
| **③ 厚實工字砌石（Chunky Coursed Masonry）** | **僅限於**：橋樑與露台的**低矮護欄／女牆（parapets）**、塔頂殘垣邊緣、階梯側牆、塔 C 內部局部殘牆、開關房階梯旁低矮殘石牆 | 單塊**高度約 0.45–0.65 m（約半格高，1 格堆 2 層）**、寬度約 **1.0–1.5 m（長寬比約 2:1～2.5:1）**；標準**工字交錯砌（running bond）**，石塊邊緣具明確**立體倒角（bevel）與陰影灰縫**，色調為**冷中灰～藍灰白** | `6_lower_bridge_masonry_day.jpg`、`4_tower_c_pipes_underside.jpg`、`2_tower_b_exterior.jpg`、`7_tower_d_gem_door_day.jpg`、`9_switch_room_button_day.jpg` | **`mcslime:labyrinth_stone_brick`**（中冷灰）或 **`mcslime:labyrinth_pale_brick`**（淺冷灰）或 **`mcslime:labyrinth_cream_brick`**（淺白灰），搭配對應 `*_slab` / `*_stairs` / `*_wall`；**避免用 `labyrinth_sky_coursing` 鋪大面牆** |

---

### 3. 建築下方垂吊細長柱與建築旁大圓管（灰色圓形水管）
SR2 天空區建築底部常有垂直下垂入雲海的細長柱體，以及穿插在塔身之間的粗大彎管，兩者都是**圓形灰色水管**而非石柱：
1. **建築旁粗徑主水管（直徑約 2–3 m）**：深炭灰偏微橄欖綠的霧面金屬圓管，帶**雕紋環箍與厚法蘭盤**（見 `3_tower_a_door_pipe.jpg`、`3_tower_a_exterior_pipes.jpg`、`2_tower_b_corridor_lattice.jpg`、`8_puzzle_tower_exterior.jpg`）。
   - 現有對應：直徑 2 格圓管直接用 4 格一組的 **`mcslime:labyrinth_pipe`**（2×2 拼管，`corner=0..3`）搭配 `mcslime:labyrinth_pipe_bend`（2×2×2 彎頭）／`labyrinth_pipe_ring`（2×2 銅環段）／`labyrinth_pipe_flange`（4×4 法蘭盤）；需 3 格粗體素或更偏橄欖灰綠時，主體用 `minecraft:cyan_terracotta` 或 `minecraft:gray_concrete` / `minecraft:deepslate`，法蘭環箍用 `mcslime:labyrinth_steel` 或 `mcslime:labyrinth_bronze`。
2. **建築下方垂吊／支撐用細長圓形水管（直徑約 1–1.5 m）**：表面平滑的**冷中灰～淺灰色圓管**，中段隔一段距離有細金屬環帶（見 `4_tower_c_underside_hanging_pipes.jpg`、`6_lower_bridge_masonry_day.jpg`、`9_switch_room_exterior_day.jpg`、`7_tower_d_overhead_day.jpg`）。
   - 現有對應：**不可單放 1 格 `mcslime:labyrinth_pipe`**（該方塊是 2×2 圓管的 1/4 切片，單放會缺 3/4 圓）；1 格細長垂吊管請用 `minecraft:light_gray_concrete` / `minecraft:andesite` / `minecraft:andesite_wall` / `minecraft:polished_andesite`，環帶用 `mcslime:labyrinth_sky_copper_band` 或 `mcslime:labyrinth_steel`；若採 2×2 格粗圓管才用 4 格一組的 `mcslime:labyrinth_pipe` + `mcslime:labyrinth_pipe_ring`。

---

## 二、現有可用方塊速查（已查證存在於 `blockstates/` 與原版）

以下僅列出經 repo 查證真實存在的 `mcslime:*` 方塊與原版方塊，後續各棟表格直接引用其 ID：

| 視覺類別 | 已查證現有 `mcslime:*` 方塊 | 可搭配原版 `minecraft:*` 方塊 | 備註 |
|---|---|---|---|
| **冷白／淺灰平滑石** | `mcslime:labyrinth_sky_smooth`（含 `_slab/_stairs/_wall`）、`mcslime:labyrinth_sky_ashlar`（含 `_slab/_stairs/_wall`） | `minecraft:smooth_quartz`（含階梯/半磚）、`minecraft:calcite`、`minecraft:light_gray_concrete`、`minecraft:white_concrete`、`minecraft:polished_diorite` | `labyrinth_sky_smooth` 目前貼圖偏粉褐；要最貼近 SR2 正午冷灰白可混用 `smooth_quartz` / `calcite` / `light_gray_concrete` |
| **厚實工字砌石（護欄/殘牆）** | `mcslime:labyrinth_cream_brick`、`mcslime:labyrinth_pale_brick`、`mcslime:labyrinth_stone_brick`、`mcslime:labyrinth_dusk_brick`、`mcslime:labyrinth_dark_brick`（深紫灰暗底／背盤）（皆含 `_slab/_stairs/_wall`） | `minecraft:stone_bricks`、`minecraft:polished_andesite`、`minecraft:tuff_bricks`、`minecraft:mud_bricks` | 前四款 `labyrinth_*_brick` 皆為 2 層厚磚比例，不會像木頭；`labyrinth_cream_brick` 最冷白（`#C8D0DB`），`labyrinth_dark_brick` 偏深紫灰（`#534E65`） |
| **柱體／拱石／線腳** | `mcslime:labyrinth_sky_pilaster`（整格直槽柱 `axis`）、`mcslime:labyrinth_sky_cornice`（整格齒飾簷口）、`mcslime:labyrinth_sky_arch`（1/4 圓缺口拱肩 `part=r1/r2_side/r2_top`）、`mcslime:labyrinth_sky_voussoir`（整格拱石 `axis`）、`mcslime:labyrinth_sky_keystone`（整格拱心石）、`mcslime:chiseled_labyrinth_brick`（整格中紫灰史萊姆臉浮雕 `#7F7B97`） | `minecraft:quartz_pillar`、`minecraft:smooth_quartz_slab`、`minecraft:andesite_wall` | `labyrinth_sky_pilaster` 表面帶直槽且同系偏粉；要無槽純冷白細圓柱（D 涼亭、開關房）優先用 `quartz_pillar` |
| **鋪面地板／階梯** | `mcslime:labyrinth_sky_paving`（藍灰鋪石 `#93A9B4`，僅含 `_slab/_stairs`，無 `_wall`）、`mcslime:labyrinth_stone_brick`、`mcslime:labyrinth_pale_brick`；另備 `mcslime:garden_rail`（牧場用整格鋪石＋頂部 5 px 灰白矮護欄，自動連轉角） | `minecraft:smooth_stone`、`minecraft:smooth_stone_slab`、`minecraft:polished_andesite`、`minecraft:stone_brick_stairs`、`minecraft:cut_copper_slab`（暖銅步道） | `labyrinth_sky_paving` 藍灰色調與 SR2 天空鋪石非常契合 |
| **銅色環帶／肋條／門框** | `mcslime:labyrinth_sky_copper_band`（整格 CTM，現色偏淡粉褐銅 `#C9A49C`）、`mcslime:labyrinth_bronze`（整格暗褐銅 `#6F5044`）、`mcslime:labyrinth_brass_block`（整格暖金銅 `#B58453`；對應變體為 `mcslime:labyrinth_brass_slab` / `_stairs` / `_wall`，**不含 `_block`**）、`mcslime:labyrinth_brass_band`（4 px 厚貼牆直／轉角箍帶 `width=4..14`，**非鏤空窗格**）、`mcslime:labyrinth_brass_ring_d2`～`d9`、`d11`、`d13`、`d15`、`d17`（**無 `d10/d12/d14/d16`**；4 px 厚多格拼環）、`mcslime:labyrinth_swirl_medallion`（3 px 厚貼牆圓盤，**實為氧化青綠銅 `#3D6A5F`、不透光**）、`mcslime:labyrinth_bronze_grille`（**5×6 格靜態日晷直條門切片 `part=1..30`**，模型 `shadow_sundial_door_sr2`，4 px 薄片，**不可當圓窗或單格出水口**） | `minecraft:exposed_copper`、`minecraft:exposed_cut_copper`、`minecraft:exposed_copper_grate`（整格鏤空氧化銅格柵，適合作圓窗／鏤空窗暫代）、`minecraft:weathered_copper`（陰影青銅窗框）、`minecraft:copper_block`、`minecraft:waxed_exposed_cut_copper_slab` | `labyrinth_bronze` 偏暗褐銅；`exposed_copper` 帶微氧化青銅感，最像 SR2 圓頂肋條與窗框；透空小圓窗／出水口請用 `exposed_copper_grate` 而非 `labyrinth_bronze_grille` |
| **金黃牆面／裝飾（開關房）** | `mcslime:gilded_labyrinth_brick`（整格：上半灰紫磚＋下半金銅帶，非整面純金）、`mcslime:labyrinth_brass_block` | `minecraft:gold_block`、`minecraft:raw_gold_block`、`minecraft:yellow_terracotta`、`minecraft:smooth_sandstone`、`minecraft:ochre_froglight` | 開關房專用整面平滑金黃包板見第五節待畫清單 |
| **深灰金屬／圓形水管** | `mcslime:labyrinth_steel`（整格鉚釘灰鋼 `#556970`）、`mcslime:labyrinth_pipe`（**2×2 圓管 1/4 塊** `#4E4B64`）、`mcslime:labyrinth_pipe_ring`（**2×2 銅環管 1/4 塊**）、`mcslime:labyrinth_pipe_bend`（**2×2×2 彎頭 1/8 塊**）、`mcslime:labyrinth_pipe_port`（**2×2 水平管頂玻璃水窗**）、`mcslime:labyrinth_pipe_flange` / `labyrinth_pipe_support` / `labyrinth_pipe_grate`（**4×4 管口配件** `part=0..15`）、`mcslime:labyrinth_pipe_trough`（開放式半圓水槽，上下合圍成 4×4 大管） | `minecraft:gray_concrete`、`minecraft:light_gray_concrete`、`minecraft:cyan_terracotta`、`minecraft:tuff`、`minecraft:andesite_wall`、`minecraft:deepslate_tiles` | `labyrinth_pipe` 全家皆為 **2×2 起跳的多格管件**，**不可單放 1 格當細管**；建築側粗管偏深灰綠（`cyan_terracotta` / `gray_concrete`），底部 1 格垂吊細管用淺中灰實心塊／牆 |
| **玻璃（圓頂／圓窗）** | `mcslime:terrarium_glass`（4×4 CTM 淡紫白框清透玻璃 `#C8C2D8`，81% 透明） | `minecraft:light_blue_stained_glass`、`minecraft:cyan_stained_glass`、`minecraft:blue_stained_glass`、`minecraft:light_blue_stained_glass_pane` | Prisma 圓頂偏清透淡青藍（`light_blue` / `cyan`）；開關房圓頂偏純天藍（`light_blue` / `blue`）。註：`terrarium_display` 為內含紫色植物之展示櫃，不可鋪圓頂 |
| **綠地／苔蘚底座／花台土** | `mcslime:labyrinth_teal_moss`（`#3D8481`，含 `_carpet`）、`mcslime:labyrinth_terrarium_moss`（`#2B6B5A`，含 `_carpet`）、`mcslime:labyrinth_cobalt_grass`（**鮮鈷藍色草地 `#5286C2`**，偏藍非青綠）、`mcslime:labyrinth_cobalt_leaves`、`mcslime:rf_cypress_leaves`、`mcslime:rf_cypress_log`、`mcslime:sr2_soil` | `minecraft:warped_nylium`（太藍，少用）、`minecraft:moss_block`、`minecraft:moss_carpet`、`minecraft:vine`、`minecraft:glow_lichen` | 天空區草地為偏藍的青綠色（`labyrinth_teal_moss` 最準；`labyrinth_cobalt_grass` 為純鈷藍草，不宜直接混作青綠草地） |
| **燈具／機關裝飾** | `mcslime:labyrinth_capsule_lamp`（**壁掛式膠囊燈**，須貼實心側面否則掉落）、`mcslime:labyrinth_lamp_bloom`（地面感應藍紫花燈）、`mcslime:terrarium_display`（生態缸展示櫃，含紫色植物）、`mcslime:portal_switch`（單格錨點、模型 3×2×3 含圓石座）、`mcslime:plort_door`（3×3／5×5 下沉石門錨點，BER 繪製）、`mcslime:plort_statue`（雕像 BER）、`mcslime:shadow_plort_collector`（3×3×3 收集器）、`mcslime:labyrinth_wheel_door`（1×1 光束開啟輪門拼塊：`glass=false` 暗銅塊／`glass=true` 淡藍玻璃）、`mcslime:stabilizing_gate`（1×1 黃光力場門） | `minecraft:lantern`、`minecraft:iron_chain`（MC 26.3 鎖鏈 ID，非 `chain`）、`minecraft:copper_bulb`、`minecraft:shroomlight`、`minecraft:water` | `labyrinth_capsule_lamp` **僅限壁掛於實心牆／柱面，無法懸空掛在鎖鏈下**；天花板垂吊鎖鏈燈請用 `minecraft:iron_chain` + `minecraft:lantern` |

---

## 三、逐棟材質對照表（依 12-20 遊玩順序）

---

### 0. Waterworks → 天空區連接道（`cellStrandEntry_TowerHubConnectionB`）
**定位**：從 Waterworks 主塔頂出發，經雙流水壁飾廳與銅色圓環門，穿過圓形石管（兩側圓窗／水下珊瑚窗景、地上一條水道），由圓拱出口進入 Prisma 房花園。  
**證據縮圖**：
- `00_conn_ring_door.jpg`（`螢幕錄製 2026-12-20 033259.mp4` @ `06:10`，入口前廳與銅色圓環門）
- `00_conn_tube_inside.jpg`（`play4/seg_002.mkv` @ `04:30`，圓石管內、兩側圓窗波浪銅柵與中央水道）
- `00_conn_exit_arch.jpg`（`螢幕錄製 2026-12-20 033259.mp4` @ `06:16`，管內水下珊瑚視窗與往 Prisma 花園拱門出口）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（圓形石管內壁與入口廳牆）** | 光滑淺冷灰白曲面石板，具極淡大型方塊拼縫；畫面中偏藍紫係因水下濾光與 Waterworks 餘光，出口接日光處呈中性淺灰白 | **光滑大石板** | `mcslime:labyrinth_sky_smooth`（若要更冷白：`minecraft:smooth_quartz` 或 `mcslime:labyrinth_cream_brick` 搭平滑面） | `00_conn_tube_inside.jpg`、`00_conn_exit_arch.jpg` |
| **柱（前廳壁柱）** | 前廳兩側平滑淺灰白方形壁柱，帶極簡倒角柱頭 | 光滑大石板 | `mcslime:labyrinth_sky_pilaster` 或 `minecraft:quartz_pillar` | `00_conn_ring_door.jpg` |
| **飾帶（銅色圓環門與管內環箍）** | 醒目的暖霧面紅銅／赤銅雙層同心圓環，略帶磨砂金屬光澤 | 金屬飾帶 | `mcslime:labyrinth_brass_ring_d*` / `mcslime:labyrinth_sky_copper_band` / `minecraft:exposed_copper` | `00_conn_ring_door.jpg`、`00_conn_tube_inside.jpg` |
| **底座（前廳踢腳與水盆）** | 深藍灰～深石板灰厚實底座與弧形矮水盆 | 光滑石座 | `mcslime:labyrinth_steel` 或 `minecraft:deepslate` / `mcslime:labyrinth_dark_brick` | `00_conn_ring_door.jpg` |
| **屋頂／管頂** | 圓管上半圓為連續光滑淺灰白石拱，前廳為弧形穹頂配深灰水平收邊帶 | **光滑大石板** | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_steel`（收邊線） | `00_conn_ring_door.jpg`、`00_conn_tube_inside.jpg` |
| **窗框（兩側圓窗／水下玻璃窗）** | 圓管兩側嵌入式**圓形紅銅波浪紋透光小窗**；中段左右另有大型透明淡藍玻璃觀景窗（外見珊瑚與水流） | 金屬圓框＋清透藍玻璃 | 圓窗暫代：`minecraft:exposed_copper_grate`（整格氧化銅鏤空格柵）+ `minecraft:copper_bulb`（背面發光），大圓框可搭 `mcslime:labyrinth_brass_ring_d2`/`d3`（註：原寫 `labyrinth_bronze_grille` 實為 5×6 日晷直條門切片，不可當圓窗；`labyrinth_swirl_medallion` 實為 3 px 貼牆氧化青綠銅 `#3D6A5F` 不透光浮雕圓盤，僅適作青銅壁飾）；水下大窗：`minecraft:light_blue_stained_glass` | `00_conn_tube_inside.jpg`、`00_conn_exit_arch.jpg` |
| **地板與水道** | 兩側淺灰白大石板鋪面（縫線寬鬆），中央下凹一條**淺水水道**，水道邊緣鑲深灰石板壓條 | 大塊平滑地磚＋水道 | 走道：`mcslime:labyrinth_sky_paving` / `minecraft:smooth_stone`；水道緣：`mcslime:labyrinth_steel` / `minecraft:polished_deepslate_slab`；水道：`minecraft:water` | `00_conn_tube_inside.jpg`、`00_conn_exit_arch.jpg` |
| **欄杆** | 無獨立欄杆（由圓管管壁封閉） | — | — | `00_conn_tube_inside.jpg` |
| **水管／壁掛出水口** | 前廳左右各一大型深灰雲紋石盤中央嵌紅銅波浪圓格出水口，水流入矮盆 | 裝飾出水口 | `mcslime:labyrinth_dark_brick`（背盤）+ `minecraft:exposed_copper_grate`（氧化銅格柵出水口暫代，可外包 `mcslime:labyrinth_brass_ring_d2`；若為 2×2 水管口則用 `mcslime:labyrinth_pipe_grate`）+ `minecraft:water` | `00_conn_ring_door.jpg` |

---

### 1A. Prisma 房一帶 — A 玻璃圓頂花園（圓柱花台群，`cellHubPrismaRoom` 主體）
**定位**：出 Waterworks 連接道後第一個大型開放花園，外圍為多層凹凸圓柱形石花台，上方罩巨型銅肋玻璃圓頂。  
**證據縮圖**：
- `1a_prisma_garden_dome.jpg`（`play4/seg_003.mkv` @ `00:49`，日光下大弧牆、氧化銅窗框、玻璃圓頂與大水管）
- `1a_prisma_garden_planters.jpg`（`play4/seg_003.mkv` @ `01:24`，階梯狀圓柱花台群、青綠草地、方形土床）
- `1a_prisma_garden_stairs.jpg`（`螢幕錄製 2026-12-20 033259.mp4` @ `06:21`，近距平滑圓柱花台牆與弧形大牆大砌石接縫）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（花台弧牆與花園圍牆）** | **圓柱花台側壁**：完全平滑的淺冷灰／米灰石板，僅偶有垂直分縫。<br>**外圍高大弧牆**：寬大平整的淺冷灰大石塊（高約 0.8–1.0 m，寬 2–3 m，極淺髮絲縫） | **花台＝光滑大石板**<br>**外圍高牆＝大塊平整砌石（非細木條）** | 花台：`mcslime:labyrinth_sky_smooth`（或待調冷灰平滑石）<br>外圍高牆：`mcslime:labyrinth_sky_ashlar` 混 `mcslime:labyrinth_sky_smooth` | `1a_prisma_garden_dome.jpg`、`1a_prisma_garden_stairs.jpg` |
| **柱（牆面附壁圓柱與門柱）** | 平滑冷灰白圓柱，帶多階寬大平盤柱頭與柱礎（無深凹槽） | 光滑大石板 | 優先 `minecraft:quartz_pillar` + `minecraft:smooth_quartz_slab`（`mcslime:labyrinth_sky_pilaster` 帶直槽且偏粉，僅備用） | `1a_prisma_garden_dome.jpg` |
| **飾帶（花台頂緣與牆腰帶）** | 霧面**氧化橄欖銅／暗青褐銅**水平寬帶，陰影處呈深灰綠銅、向陽面透暖銅褐 | 氧化銅金屬 | `mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_bronze` / `minecraft:exposed_copper`（最接近 SR2 帶微綠的氧化銅） | `1a_prisma_garden_dome.jpg`、`1a_prisma_garden_stairs.jpg` |
| **底座（花園山體與層級台基）** | 層疊平滑冷灰白圓筒座，頂緣覆蓋厚實藍綠草皮並垂掛亮綠藤蔓 | 光滑大石板＋青綠苔 | `mcslime:labyrinth_sky_smooth` + 頂面 `mcslime:labyrinth_teal_moss` + `minecraft:vine` | `1a_prisma_garden_planters.jpg` |
| **屋頂／圓頂（巨型溫室玻璃穹頂）** | 6 條寬大**氧化暗青銅／暖銅弧形主肋**＋頂端圓環與發光圓心燈；玻璃為**清透極淡青綠色（pale cyan-teal）** | 金屬肋＋清透青藍玻璃 | 肋條：`mcslime:labyrinth_bronze` / `minecraft:exposed_copper`；底環：`mcslime:labyrinth_sky_copper_band`；玻璃：`minecraft:light_blue_stained_glass` 或 `mcslime:terrarium_glass` | `1a_prisma_garden_dome.jpg`、`1b_prisma_tower_ext.jpg`、`1c_prisma_arcade_dome_ribs.jpg` |
| **窗框（二層圓拱長窗與花台狹窗）** | **深氧化青綠銅（verdigris dark bronze）**浮雕弧形窗框，內嵌亮青藍色半透明玻璃；花台小塔上的窄長豎窗為深橄欖銅暗凹框 | 氧化青銅框＋青藍玻璃 | 窗框：`minecraft:weathered_copper` / `mcslime:labyrinth_steel`（偏青灰）或列待畫「氧化青銅窗框」；玻璃：`minecraft:cyan_stained_glass` | `1a_prisma_garden_dome.jpg`、`1a_prisma_garden_stairs.jpg` |
| **地板／階梯／花床** | 地面大面積**藍綠色短草（teal-blue grass）**、局部淺灰白平滑大塊石階、淺暖黃沙堆，花台上鑲暖褐銅邊框＋淺褐泥土床 | 平滑石階＋青綠草 | 草地：`mcslime:labyrinth_teal_moss` / `mcslime:labyrinth_terrarium_moss`（註：`labyrinth_cobalt_grass` 實為鮮鈷藍色草皮 `#5286C2`，不適合青綠草地）；階梯：`mcslime:labyrinth_sky_smooth_stairs` / `mcslime:labyrinth_pale_brick_stairs`；土床：`mcslime:sr2_soil` + `mcslime:labyrinth_bronze` 框 | `1a_prisma_garden_planters.jpg` |
| **欄杆** | 無獨立細欄杆，由圓柱花台微凸的氧化銅壓頂邊充當矮緣 | 銅壓頂矮緣 | `mcslime:labyrinth_sky_copper_band` / `minecraft:exposed_cut_copper_slab` | `1a_prisma_garden_planters.jpg` |
| **水管** | 牆角垂直轉彎的**深炭灰偏橄欖色粗圓管**（直徑 ~2 m），帶厚重雙層法蘭環 | 粗徑灰色圓管 | `mcslime:labyrinth_pipe`（2×2 拼管）或 `minecraft:cyan_terracotta` + `mcslime:labyrinth_steel` 環箍 | `1a_prisma_garden_dome.jpg`（中左）、`1b_prisma_tower_top.jpg`（右） |

---

### 1B. Prisma 房一帶 — Prisma 房旁的高塔（`cellHubPrismaRoom` 東側／中央高塔群）
**定位**：緊鄰玻璃圓頂花園、矗立於花台群旁的高大白石圓柱塔（含掛暖橘膠囊燈的中央白石柱塔與外圍圓柱塔身）。  
**證據縮圖**：
- `1b_prisma_tower_ext.jpg`（`play4/seg_003.mkv` @ `00:37`，高塔外部圓柱大塊平整砌石牆與相鄰玻璃圓頂外殼）
- `1b_prisma_tower_top.jpg`（`螢幕錄製 2026-12-20 033259.mp4` @ `06:25`，日光下圓柱塔體、長圓暗窗、銅色寬帶、瀑布出水口與粗圓彎管）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（高塔圓柱主體）** | 中性淺冷灰白（陽光直射時略呈淡暖米白）；下部平滑，外圍大圓筒高段可見**大塊平整長方砌石（高 ~0.8 m，極淺細縫）** | **平滑石板為主，外部高段為大塊平整砌石** | `mcslime:labyrinth_sky_smooth` 為主，高段外殼混 `mcslime:labyrinth_sky_ashlar` 或 `mcslime:labyrinth_cream_brick` | `1b_prisma_tower_ext.jpg`、`1b_prisma_tower_top.jpg` |
| **柱（塔身與拱廊交接處）** | 粗壯平滑淺灰白半圓附柱，附掛深銅色長鏈暖橘膠囊燈 | 光滑大石板 | `mcslime:labyrinth_sky_pilaster` + 壁掛 `mcslime:labyrinth_capsule_lamp`（若要拉長鏈懸空垂吊，因 `labyrinth_capsule_lamp` 必須背貼實心面，請改用 `minecraft:iron_chain` + `minecraft:lantern`） | `1a_prisma_garden_planters.jpg`（中央白柱） |
| **飾帶（層間水平環帶）** | 寬厚霧面暖古銅／暗銅色水平突出腰帶（略微外挑 0.3 m） | 銅色環帶 | `mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_bronze` / `minecraft:exposed_cut_copper_slab` | `1b_prisma_tower_top.jpg` |
| **底座** | 圓弧形平滑淺灰白石座與大拱洞，底部覆蓋青綠苔草與弧形石階 | 光滑大石板 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_sky_arch` + `mcslime:labyrinth_teal_moss` | `1b_prisma_tower_top.jpg` |
| **屋頂／塔頂** | 圓筒頂端微收成平頂花台，種青綠灌木與藍冠圓樹（無獨立尖頂） | 綠化平頂 | `mcslime:labyrinth_teal_moss` + `mcslime:labyrinth_cobalt_leaves` | `1b_prisma_tower_top.jpg` |
| **窗框（塔身豎長圓角窗）** | 一圈等距排列的**豎向膠囊形小窗**，外框為深橄欖銅／暗青銅厚框，窗內深暗（部分不透光） | 暗銅膠囊窗框 | 外框 `mcslime:labyrinth_bronze` / `minecraft:weathered_copper` + 內凹 `minecraft:deepslate` 或 `minecraft:tinted_glass` | `1b_prisma_tower_top.jpg` |
| **地板／階梯** | 順著塔身盤繞的平滑淺灰白石階，無複雜地紋 | 光滑石階 | `mcslime:labyrinth_sky_smooth_stairs` / `mcslime:labyrinth_pale_brick_stairs` | `1b_prisma_tower_top.jpg` |
| **欄杆** | 塔身外挑層以微凸銅色寬帶收邊，無獨立透空欄杆 | 銅帶收邊 | `mcslime:labyrinth_sky_copper_band` | `1b_prisma_tower_top.jpg` |
| **水管** | 塔身旁緊貼牆面升起的**深灰褐／橄欖灰雕紋大彎管**，並有一處圓盤紅銅波浪紋壁掛瀑布出水口 | 粗徑灰色圓管 | `mcslime:labyrinth_pipe`（2×2 拼管）或 `minecraft:cyan_terracotta`；出水口用 `minecraft:exposed_copper_grate`（或 2×2 管口用 `mcslime:labyrinth_pipe_grate`，不可用 `labyrinth_bronze_grille`） | `1b_prisma_tower_top.jpg` |

---

### 1C. Prisma 房一帶 — C 玻璃圓頂拱廊（`cellHubPrismaRoom` 周邊與 `z>400` 拱廊）
**定位**：環繞 Prisma 房花園周圍的兩層連續圓拱迴廊，以及支撐上方巨型玻璃穹頂的拱圈與圓形走廊。  
**證據縮圖**：
- `1c_prisma_arcade_gallery.jpg`（`play4/seg_003.mkv` @ `02:56`，兩層拱廊正面：下層大圓拱門洞、上層深青銅框圓拱窗、圓柱與吊燈）
- `1c_prisma_arcade_dome_ribs.jpg`（`play4/seg_003.mkv` @ `02:45`，仰視拱廊頂緣承接 6 條銅肋玻璃穹頂與中央發光圓心環）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（拱廊上下層立面）** | 淺冷灰白（略帶微暖米灰）平整石面，拱洞周圍為大型光滑拱券石塊，表面乾淨無碎磚噪點 | **光滑大石板（局部大塊平整砌石）** | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_sky_arch` / `labyrinth_sky_voussoir` | `1c_prisma_arcade_gallery.jpg` |
| **柱（拱間附壁圓柱）** | 淺灰白平滑細長圓柱，上下各配寬大兩階圓盤柱頭與柱礎，柱頭下方懸掛細鏈暖橘膠囊燈 | 光滑圓柱 | `minecraft:quartz_pillar` 或 `mcslime:labyrinth_sky_pilaster` + 貼柱壁掛 `mcslime:labyrinth_capsule_lamp`（若自柱頭懸空垂吊則改用 `minecraft:iron_chain` + `minecraft:lantern`） | `1c_prisma_arcade_gallery.jpg`、`1c_prisma_arcade_dome_ribs.jpg` |
| **飾帶（層間簷口與拱頂環帶）** | 上下層之間為細長的**深氧化青銅／暗橄欖銅水平線腳**，上方承接圓頂處為較寬的暖氧化銅環帶 | 氧化銅飾帶 | `mcslime:labyrinth_sky_copper_band` / `minecraft:exposed_copper` + `mcslime:labyrinth_sky_cornice` | `1c_prisma_arcade_gallery.jpg`、`1c_prisma_arcade_dome_ribs.jpg` |
| **底座** | 連續淺灰白石座直接沒入青綠草地，無獨立深色高基座 | 光滑石座 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_teal_moss` | `1c_prisma_arcade_gallery.jpg` |
| **屋頂／圓頂** | 承接 6 條氧化青銅弧形主肋、中段同心銅環、中央灰白石盤＋紅銅框暖白圓燈，玻璃為清透淡青藍色 | 銅肋玻璃頂 | 肋與環：`mcslime:labyrinth_bronze` / `minecraft:exposed_copper`；玻璃：`minecraft:light_blue_stained_glass`；中心燈：`minecraft:ochre_froglight` / `minecraft:shroomlight` | `1c_prisma_arcade_dome_ribs.jpg` |
| **窗框（二層三連圓拱窗）** | **深氧化青綠銅（weathered bronze）**雕花拱形窗框，內嵌青綠色半透明玻璃；拱頂上方另有一排小巧深銅色豎槽氣窗 | 氧化青銅框＋青藍玻璃 | 窗框：`minecraft:weathered_copper` / `mcslime:labyrinth_bronze`；玻璃：`minecraft:cyan_stained_glass` | `1c_prisma_arcade_gallery.jpg`、`1c_prisma_arcade_dome_ribs.jpg` |
| **地板** | 拱廊下走道為藍綠草地夾平滑藍灰／淺灰石板步道 | 平滑鋪石＋草地 | `mcslime:labyrinth_sky_paving` + `mcslime:labyrinth_teal_moss` | `1c_prisma_arcade_gallery.jpg` |
| **欄杆** | 門洞前兩側偶有帶史萊姆圓臉浮雕的淺灰白石矮碑／矮柱 | 雕刻石碑 | `mcslime:chiseled_labyrinth_brick` + `mcslime:labyrinth_sky_pilaster` | `1c_prisma_arcade_gallery.jpg`（中央偏左） |
| **水管** | 拱廊轉角內嵌粗大深灰綠圓形立管（與 1A 同款） | 粗徑灰色圓管 | `mcslime:labyrinth_pipe`（2×2 拼管）或 `minecraft:cyan_terracotta` | `1c_prisma_arcade_gallery.jpg`（左後） |

---

### 1D. Prisma 房一帶 — D 按鈕小房間（`cellHubEntrance_Courtyard` / StrandExitDoor 涼亭）
**定位**：連接 Prisma 房北門的圓形涼亭小房間，正中央為圓形按鈕台座（`labyPortalSwitch`），北側出口為華麗紅銅圓環旋轉門（`StrandExitDoor`），周圍環繞 6 根細圓柱與大面積弧形銅捲紋鏤空窗。  
**證據縮圖**：
- `1d_button_room_pavilion.jpg`（`螢幕錄製 2026-12-20 033259.mp4` @ `06:31`，正午正面全景：按鈕台座、銅捲紋大窗、StrandExitDoor 與細圓柱）
- `1d_button_room_columns_ceiling.jpg`（`螢幕錄製 2026-12-20 033259.mp4` @ `06:35`，近距特寫細圓柱造型、圓拱穹頂雙銅環、懸吊膠囊燈與背後大石板牆）
- `1d_button_room_door.jpg`（`play4/seg_003.mkv` @ `03:12`，從拱門內望入涼亭、門框內側石工與開門後的 StrandExitDoor）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（實心背牆與拱門框）** | 光滑淺灰白～極淡暖白大石板，具稀疏的大方塊淺線分割（非細磚）；門拱內緣平滑微倒角 | **光滑大石板（大塊淺縫）** | `mcslime:labyrinth_sky_smooth`（或 `minecraft:smooth_quartz` 搭 `mcslime:labyrinth_sky_arch`） | `1d_button_room_columns_ceiling.jpg`、`1d_button_room_door.jpg` |
| **柱（涼亭 6 根細圓柱）** | **上細下略寬的優雅平滑冷白／淺灰白細圓柱**，配多層圓環凸起的柱礎與外張圓盤柱頭（無深凹直槽） | 光滑細圓柱 | `minecraft:quartz_pillar`（1 格細圓柱最乾淨）或 `mcslime:labyrinth_sky_pilaster`；柱頭柱礎用 `minecraft:smooth_quartz_slab` / `mcslime:labyrinth_sky_cornice` | `1d_button_room_columns_ceiling.jpg`、`1d_button_room_pavilion.jpg` |
| **飾帶（涼亭內頂環與門框）** | 穹頂下緣有**兩道同心暖金銅／氧化青銅細環帶**；門框為巨型雙層同心暖紅銅捲紋圓環（`StrandExitDoor`） | 銅色環帶＋華麗銅門 | 頂環：`mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_brass_block`；門框：`mcslime:labyrinth_brass_ring_d*`（如 `d7`/`d9`）+ `mcslime:labyrinth_bronze` / `labyrinth_brass_block`（註：`mcslime:labyrinth_wheel_door` 實為 1×1 光束解鎖消失拼塊，`glass=false` 暗銅塊／`glass=true` 淡藍玻璃，僅在需要機關開啟門心時使用） | `1d_button_room_pavilion.jpg`、`1d_button_room_columns_ceiling.jpg` |
| **底座（涼亭外基與中央按鈕台）** | 涼亭地台為平滑淺冷灰白圓台；中央圓形按鈕台座為**光滑淺白石台＋一圈亮金銅色圓環邊＋淺灰白石座** | 光滑石台＋金銅環 | 石台：`minecraft:smooth_quartz_slab` / `mcslime:labyrinth_sky_smooth_slab`；金銅環：`mcslime:labyrinth_brass_block` / `mcslime:labyrinth_brass_band`（4 px 貼側箍帶）；按鈕：`mcslime:portal_switch`（單格錨點模型會自動延伸成 3×2×3 圓石座＋上方 `portal_switch_top`，放置時須預留空間） | `1d_button_room_pavilion.jpg`、`1d_button_room_door.jpg` |
| **屋頂／圓頂（涼亭穹頂）** | 淺灰白平滑圓頂內壁，帶放射狀淺石肋與同心氧化銅環，垂掛數盞細銅鏈暖橘膠囊燈 | 光滑石圓頂 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_sky_copper_band` + `minecraft:iron_chain` + `minecraft:lantern`（註：`labyrinth_capsule_lamp` 為壁掛燈，懸掛於穹頂鎖鏈下會因背後無實心面而掉落） | `1d_button_room_columns_ceiling.jpg`、`1d_button_room_door.jpg` |
| **窗框（兩側大型半圓鏤空窗）** | **暖古銅色同心捲紋弧形金屬窗格**（半圓大拱內含多層同心弧線與渦紋），鏤空透視戶外天空（無厚實深色玻璃，或為極淡無色透明玻璃） | 銅色捲紋大窗格 | 現有暫代：`minecraft:exposed_copper_grate`（整格氧化銅鏤空格柵）+ `mcslime:labyrinth_brass_ring_d*`（外圍弧形圓環框）；**不可用 `labyrinth_bronze_grille`（實為 5×6 日晷直條門切片）或 `labyrinth_brass_band`（實為 4 px 貼牆直條帶）**；建議列「大弧形銅捲紋格柵」至第五節待畫清單 | `1d_button_room_pavilion.jpg`、`1d_button_room_columns_ceiling.jpg` |
| **地板** | 外圈藍綠草地，中央一圈**光滑淺灰白～淡紫灰扇形大石板環道**，環道中心為淺水池包圍按鈕台座；門前 4 階淺灰白平滑石階 | 平滑環形大石板＋淺水池 | 環道與階梯：`mcslime:labyrinth_sky_paving` / `mcslime:labyrinth_pale_brick_slab` / `mcslime:labyrinth_pale_brick_stairs`；草地：`mcslime:labyrinth_teal_moss`；中心水池：`minecraft:water` | `1d_button_room_pavilion.jpg`、`1d_button_room_door.jpg` |
| **欄杆** | 大窗底部以一道低矮的暖銅色弧形壓條收邊，無額外直立欄杆 | 矮銅壓條 | `mcslime:labyrinth_sky_copper_band` / `minecraft:exposed_cut_copper_slab` | `1d_button_room_pavilion.jpg` |
| **水管** | 涼亭外側（對外庭院與圓柱下）接有深灰橄欖色粗圓管與底柱灰色細水管（詳見塔 A 門口圖 `3_tower_a_door_pipe.jpg` 與交接筆記） | 灰色圓形水管 | 2×2 粗圓管：`mcslime:labyrinth_pipe` + `mcslime:labyrinth_pipe_ring`（4 格成圓）或 `minecraft:cyan_terracotta`；1 格細圓管：`minecraft:light_gray_concrete` / `minecraft:andesite` | `3_tower_a_door_pipe.jpg`（右側接涼亭外牆） |

---

### 2. 中樞塔 B（三層、裡面有果樹，`cellHub_Tower_B`）
**定位**：出 Prisma 房後左手邊的三層圓柱高塔，外觀帶銅色捲紋裝飾環與殘破砌石女牆，內部種植多種果樹（Pogofruit、Mint Mango、Prickle Pear、Polaricherry、Cuberry），正上方懸吊旋轉銅齒輪／雙環。  
**證據縮圖**：
- `2_tower_b_exterior.jpg`（`play4/seg_003.mkv` @ `03:44`，塔 B 三層圓筒外觀、平滑主牆、銅色捲紋扣環與相連拱橋的厚實砌石殘牆）
- `2_tower_b_corridor_lattice.jpg`（`play4/seg_003.mkv` @ `03:55`，塔 B 下層入口、中段銅捲紋拱窗、頂緣厚實砌石殘垣與左側巨大暗灰彎管）
- `2_tower_b_interior_trees.jpg`（`play4/seg_003.mkv` @ `04:17`，內部果樹庭院、平滑弧形內牆、壁掛銅圓框氣窗、中央新月石環與青綠草地）
- `2_tower_b_gear_ring.jpg`（`play4/seg_003.mkv` @ `04:11`，仰視塔內旋轉紅銅齒輪與淺灰白石環結構）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（圓柱主體內外牆）** | **內外圓筒主牆**皆為**光滑冷淺灰～淺灰白大石板**，表面極乾淨，僅偶見大塊縱向拼縫；絕非密條砌石 | **光滑大石板** | `mcslime:labyrinth_sky_smooth`（或 `minecraft:light_gray_concrete` / `mcslime:labyrinth_pale_brick`） | `2_tower_b_exterior.jpg`、`2_tower_b_interior_trees.jpg` |
| **柱（塔外附壁方柱與橋墩）** | 方形平滑淺冷灰壁柱，帶寬平柱頭，與大拱門連成一體 | 光滑大石板 | `mcslime:labyrinth_sky_pilaster` 或 `minecraft:polished_andesite` / `mcslime:labyrinth_pale_brick` | `2_tower_b_corridor_lattice.jpg`、`2_tower_b_exterior.jpg` |
| **飾帶（層間銅環帶與中段捲紋飾）** | 寬厚暖褐銅色水平腰帶（部分帶微氧化青綠光澤），塔身外側有**紅銅色交錯捲紋裝飾框（嵌青藍小圓珠）** | 暖銅環帶＋銅捲紋 | `mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_bronze`；青藍圓珠點綴可用 `minecraft:prismarine` / `minecraft:waxed_oxidized_copper` | `2_tower_b_exterior.jpg`、`2_tower_b_corridor_lattice.jpg` |
| **底座** | 實心平滑冷灰白圓柱基座，外緣鋪藍綠草地與垂藤 | 光滑大石板 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_teal_moss` | `2_tower_b_corridor_lattice.jpg` |
| **屋頂／上部旋轉結構** | 塔頂敞開（殘破冠部），內部高空懸吊**淺灰白雙石環＋暖橘紅銅旋轉大齒輪** | 開放塔頂＋石環銅齒輪 | 石環：`mcslime:labyrinth_sky_smooth` / `minecraft:smooth_quartz`；銅齒輪：`mcslime:labyrinth_brass_block` / `minecraft:copper_block` / `mcslime:labyrinth_bronze` | `2_tower_b_gear_ring.jpg` |
| **窗框（室內高環圓孔窗與外壁大捲紋窗）** | **室內高牆**：一圈**凸起淺灰石外環＋厚實暖銅內環**的圓形洞窗。<br>**外壁中層**：深古銅色同心捲紋鏤空大圓窗 | 石外環＋銅內環圓窗 | 室內圓窗：`mcslime:labyrinth_brass_ring_d3` + `mcslime:labyrinth_sky_smooth`；外壁捲紋窗：`mcslime:labyrinth_brass_ring_d*`（外框）+ `minecraft:exposed_copper_grate`（鏤空銅格柵暫代，不可用 `labyrinth_bronze_grille`） | `2_tower_b_interior_trees.jpg`、`2_tower_b_corridor_lattice.jpg` |
| **地板／果樹花盆** | 室內為大片**藍綠草地（teal grass）**，每棵果樹立於**淺灰白圓石盤＋銅色細邊框**的低矮圓台座上；中央有立式淺灰白新月形石環雕塑 | 青綠草地＋平滑石台 | 草地：`mcslime:labyrinth_teal_moss`；果樹台座：`mcslime:labyrinth_sky_smooth_slab` + `mcslime:labyrinth_sky_copper_band`；走廊地面：`mcslime:labyrinth_sky_paving` | `2_tower_b_interior_trees.jpg` |
| **欄杆（塔頂殘垣與橋邊女牆）** | **明顯的厚實工字砌石殘牆**！塊高約 0.5–0.6 m、長約 1.2 m，冷淺灰色，邊角倒角清晰，配單薄石拱門框與垂藤 | **厚實工字砌石（非木條）** | `mcslime:labyrinth_stone_brick` / `mcslime:labyrinth_pale_brick`（搭 `*_slab`、`*_wall`） | `2_tower_b_exterior.jpg`、`2_tower_b_corridor_lattice.jpg` |
| **水管** | 塔身左側斜穿入壁的**巨型深炭灰／暗橄欖灰圓形大水管**（直徑 ~2.5–3 m），帶環狀接頭 | 粗徑灰色圓管 | 3 格粗管用 `minecraft:cyan_terracotta` / `minecraft:gray_concrete` + `mcslime:labyrinth_steel`（環箍）；2×2 圓管用 `mcslime:labyrinth_pipe`（4 格成圓） | `2_tower_b_corridor_lattice.jpg`（左側） |

---

### 3. 塔 A（Lava 方向的路在它後面，`cellHub_Tower_A`）
**定位**：與塔 B 相鄰的高大主塔（內有地圖節點、上層接 MainBridge 的 Sloomber 旋轉雕像），入口為醒目的拱形直條銅木門，後方（東側）延伸出通往熔岩區（LavaExit）的紅樹與拱橋路徑。  
**證據縮圖**：
- `3_tower_a_door_pipe.jpg`（`螢幕錄製 2026-12-20 033259.mp4` @ `06:44`，正午特寫塔 A 拱形直條銅框門、壁龕橘燈、兩根深橄欖灰粗圓管與砌石矮邊）
- `3_tower_a_exterior_pipes.jpg`（`螢幕錄製 2026-12-20 033259.mp4` @ `07:24`，正午塔 A 外觀圓筒、拱廊、左側粗大垂直與水平灰綠圓管、右側大石階與銅圓盤、左下紅樹）
- `3_tower_a_lava_back.jpg`（`play4/seg_004.mkv` @ `00:15`，塔 A 後方往 Lava 方向：紅橘樹、拱廊白柱、垂直深灰大圓管與遠處熔岩發光拱門）
- `3_tower_a_upper_bridge.jpg`（`play5/seg_002.mkv` @ `02:15`，正午塔 A 上層內壁：暖光平滑石牆、雙道水平銅帶、暗紅銅膠囊小窗、懸空石階與銅大圓環）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（主塔圓筒與大弧牆）** | 中性淺灰白～極淡暖灰白**光滑大石板**，僅偶有寬闊縱向／水平分塊線；上層內壁受日光反光略暖，但本體仍是平滑淺石板 | **光滑大石板** | `mcslime:labyrinth_sky_smooth`（大面）；大石台轉角可用 `mcslime:labyrinth_sky_ashlar` | `3_tower_a_door_pipe.jpg`、`3_tower_a_exterior_pipes.jpg`、`3_tower_a_upper_bridge.jpg` |
| **柱（外圍拱廊方柱與粗圓支撐柱）** | 拱廊為修長淺冷灰白方柱接流線半圓拱；平台下為粗壯淺米白階梯圓柱（帶銅色細箍環） | 光滑石柱 | 拱柱：`mcslime:labyrinth_sky_pilaster` + `mcslime:labyrinth_sky_arch`；圓柱：`minecraft:quartz_pillar` / `mcslime:labyrinth_sky_smooth` | `3_tower_a_exterior_pipes.jpg`、`3_tower_a_lava_back.jpg` |
| **飾帶（雙層水平銅帶與門側壁龕）** | 暖赤銅／亮古銅色細長水平雙環帶（上層內牆尤為明顯）；門旁拱形壁龕嵌亮橘色水滴火炬燈 | 暖銅環帶 | `mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_brass_block`；壁燈：`minecraft:lantern` / `mcslime:labyrinth_capsule_lamp` | `3_tower_a_upper_bridge.jpg`、`3_tower_a_door_pipe.jpg` |
| **底座** | 寬大平滑淺灰白圓弧基台，頂緣鑲嵌銅色圓環地紋（往 Lava 側階梯平台），再往下為冷灰平滑圓筒基座 | 光滑大石板 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_sky_copper_band` + `mcslime:labyrinth_teal_moss` | `3_tower_a_exterior_pipes.jpg`、`3_tower_a_lava_back.jpg` |
| **屋頂／門洞** | 塔頂開放接上層拱橋；入口為**深紅銅／暖木色拱形直條柵門**（垂直粗圓條＋頂端小銅環） | 銅木直條拱門 | 拱框：`mcslime:labyrinth_bronze`；柵門：`minecraft:dark_oak_fence` / `minecraft:exposed_copper_grate`，或僅取 `mcslime:labyrinth_bronze_grille` 下半部直條 `part` 拼接（註：完整 5×6 `labyrinth_bronze_grille` 頂部帶日晷與綠色 Shadow 轉盤圖案；另原寫 `labyrinth_water_gate` 實為 11.6×16.5 格巨型 Waterworks 動態水閘門，已移除） | `3_tower_a_door_pipe.jpg` |
| **窗框（上層豎長膠囊窗與大銅環窗）** | 上層牆面為等距**豎向深暗銅色膠囊小窗**（紅褐～暗青銅框）；下層透空處有大直徑暖銅捲紋圓環 | 暗銅膠囊窗＋銅大環 | 小窗：`mcslime:labyrinth_bronze` 框 + `minecraft:deepslate`；大環：`mcslime:labyrinth_brass_ring_d*` | `3_tower_a_upper_bridge.jpg` |
| **地板／階梯** | 淺灰藍／淺灰白大石階與大塊鋪面，圓形轉角廣場嵌暖銅色放射紋大圓盤，草坪為藍綠草（往 Lava 側過渡為紅橘樹與暖紫褐岩） | 平滑石階＋銅紋圓盤 | 鋪面：`mcslime:labyrinth_sky_paving`；石階：`mcslime:labyrinth_pale_brick_stairs` / `mcslime:labyrinth_sky_smooth_stairs`；銅圓盤：`mcslime:labyrinth_brass_block` / `minecraft:exposed_cut_copper` | `3_tower_a_exterior_pipes.jpg`、`3_tower_a_lava_back.jpg` |
| **欄杆（矮牆與殘垣）** | 門口與後方平台邊緣皆為**厚實冷灰工字砌石矮牆**（1–2 層，每塊厚約 0.5 m、倒角分明） | **厚實工字砌石** | `mcslime:labyrinth_stone_brick` / `mcslime:labyrinth_pale_brick`（含 `_slab` / `_wall`） | `3_tower_a_door_pipe.jpg`（右下）、`3_tower_a_exterior_pipes.jpg`（中上殘垣） |
| **水管** | **極具代表性**：塔 A 周圍遍布**深橄欖灰／暗灰綠表面雕紋粗圓管**（水平橫跨、垂直沿牆攀升、90° 彎頭＋厚圓環法蘭盤），直徑約 1.5–2.5 m | 粗徑深灰綠圓管 | 2×2 圓管：`mcslime:labyrinth_pipe`（2×2）/ `labyrinth_pipe_bend`（2×2×2）/ `labyrinth_pipe_flange`（4×4）；3 格粗管體素：`minecraft:cyan_terracotta` / `minecraft:gray_concrete` + `mcslime:labyrinth_steel` | `3_tower_a_door_pipe.jpg`、`3_tower_a_exterior_pipes.jpg`、`3_tower_a_lava_back.jpg` |

---

### 4. 塔 C（`cellHub_Tower_C`）
**定位**：中樞西側核心高塔，內有螺旋樓梯、Shadow Plort 雕像與 Shadow 收集器，外側接平台群往塔 E 與 Dreamland，底層接下層橋往塔 D。  
**證據縮圖**：
- `4_tower_c_exterior_day.jpg`（`play5/seg_002.mkv` @ `03:25`，正午日光塔 C 外側弧牆、突出螺旋石階底面、雙銅帶與遠處拱橋）
- `4_tower_c_pipes_underside.jpg`（`play5/seg_002.mkv` @ `03:35`，正午特寫塔 C 平滑冷灰白圓柱主體、銅帶與前景清晰交錯砌石護欄）
- `4_tower_c_interior_day.jpg`（`play5/seg_002.mkv` @ `02:55`，正午塔 C 內部 Shadow 收集器室：左側平滑彎管與牆、右側厚實大塊砌石壁）
- `4_tower_c_spiral_stairs_day.jpg`（`play5/seg_002.mkv` @ `03:40`，正午塔 C 平台、彩虹稜鏡火焰、銅大拱圈與厚實砌石圍欄）
- `4_tower_c_underside_hanging_pipes.jpg`（`play5/seg_002.mkv` @ `03:46`，正午特寫塔 C 外牆光滑石板、下段細長豎窗與**支撐圓盤平台的圓形灰色水管柱**）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（塔身圓筒與內牆）** | **主圓筒外壁**：極光滑的**冷淺灰白～極淡薰衣草灰大石板**，幾乎無碎縫，局部可見極細大區塊縫與極少數牆面微裂缺口。<br>**內部收集器室局部**：右側為厚實大塊交錯砌石，左側為光滑弧面 | **主體＝光滑大石板**<br>**內室局部＝厚實砌石** | 主體：`mcslime:labyrinth_sky_smooth`（冷灰白替代：`minecraft:light_gray_concrete` / `minecraft:smooth_quartz`）；內室局部砌石：`mcslime:labyrinth_stone_brick` / `mcslime:labyrinth_pale_brick` | `4_tower_c_pipes_underside.jpg`、`4_tower_c_underside_hanging_pipes.jpg`、`4_tower_c_interior_day.jpg` |
| **柱（塔外支撐柱與懸空跳台柱）** | 跳台圓盤下方皆為**光滑冷中灰圓形柱管**（帶圓盤狀托頭與細金屬環），非方形石柱 | 灰色圓形水管柱 | 1 格細圓柱：`minecraft:light_gray_concrete` / `minecraft:andesite` / `minecraft:andesite_wall` + `mcslime:labyrinth_sky_copper_band`；若採 2×2 圓管柱才用 `mcslime:labyrinth_pipe`（4 格成圓） | `4_tower_c_underside_hanging_pipes.jpg` |
| **飾帶** | 細緻的**暖霧面紅銅／褐銅水平環帶**環繞圓筒分層，平台圓盤外圈鑲寬厚暖銅包邊 | 暖銅環帶 | `mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_bronze` / `minecraft:exposed_copper` | `4_tower_c_pipes_underside.jpg`、`4_tower_c_underside_hanging_pipes.jpg` |
| **底座** | 圓柱塔底收斂成多階平滑淺灰白石座，下段鑲一圈細長銅框豎槽窗，再往下沒入雲海 | 光滑大石板 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_sky_copper_band` | `4_tower_c_underside_hanging_pipes.jpg` |
| **屋頂／頂層露台** | 開放式圓形露台與弧形步道，配銅色大圓拱框（無封閉玻璃圓頂） | 開放石露台 | `mcslime:labyrinth_sky_paving` + `mcslime:labyrinth_teal_moss` + `mcslime:labyrinth_brass_ring_d*` | `4_tower_c_spiral_stairs_day.jpg` |
| **窗框（下段豎向膠囊窄窗）** | 塔身下層環繞一圈細長豎向**暖銅／暗銅窄框盲窗（膠囊形凹槽）** | 細長銅框凹窗 | `mcslime:labyrinth_bronze` / `mcslime:labyrinth_sky_copper_band`（框）+ `mcslime:labyrinth_dark_brick`（凹槽底） | `4_tower_c_underside_hanging_pipes.jpg` |
| **地板／螺旋樓梯** | **懸挑式光滑淺灰白石階**（一片片厚石板順圓筒螺旋而上）；圓盤平台頂面為平滑藍灰鋪石，露台混藍綠草地 | 平滑石階＋藍灰鋪石 | 階梯：`mcslime:labyrinth_pale_brick_stairs` / `mcslime:labyrinth_sky_smooth_stairs`；平台面：`mcslime:labyrinth_sky_paving` + `mcslime:labyrinth_teal_moss` | `4_tower_c_exterior_day.jpg`、`4_tower_c_underside_hanging_pipes.jpg` |
| **欄杆（步道與露台護牆）** | **經典的厚實冷中灰工字砌石矮護欄**（2 層交錯大石塊，高約 0.5 m/塊、寬 1.2 m，深倒角灰縫，底壓一道暖銅條） | **厚實工字砌石（非木條）** | `mcslime:labyrinth_stone_brick` / `mcslime:labyrinth_pale_brick`（含 `_slab` / `_wall`）+ 底部 `mcslime:labyrinth_sky_copper_band` | `4_tower_c_pipes_underside.jpg`、`4_tower_c_spiral_stairs_day.jpg` |
| **水管** | 室內有貼牆 90° 彎折的**淺中灰平滑圓管**（直徑 ~1 m）；塔外與平台下有多根**垂直灰色圓形水管柱**伸向雲海 | 淺中灰圓形水管 | 1 格細圓管：`minecraft:light_gray_concrete` / `minecraft:andesite`；2×2 圓管：`mcslime:labyrinth_pipe` / `labyrinth_pipe_bend`（4 格成圓） | `4_tower_c_interior_day.jpg`、`4_tower_c_underside_hanging_pipes.jpg` |

---

### 5. 塔 E（`cellHub_Tower_E`）
**定位**：位於塔 C 西南／往 Dreamland 方向、需經平台飛越抵達的獨立高圓塔，內部中央有大型雙子史萊姆（Twin）plort 雕像、石環柱廊、輻條圓頂與牆面浮雕史萊姆臉。  
> **光照提醒**：現有 12-20 錄影經過塔 E 時為夜間～拂曉（遊戲時間 `04:20–05:40`），外牆受強烈粉紫晨曦染色，室內受冷藍夜光影響；下列材質已扣除晨昏色偏並比對同系列天空圓塔結構判讀，但**外牆細部確切冷暖色調仍列於第六節「顏色不確定項目彙整」**。

**證據縮圖**：
- `5_tower_e_exterior.jpg`（`play5/seg_001.mkv` @ `00:49`，拂曉塔 E 圓筒外觀、頂端一圈豎長圓角窗、平滑圓蓋、雙銅腰帶與左側水平灰色圓管）
- `5_tower_e_interior_ring.jpg`（`play5/seg_000.mkv` @ `04:26`，塔 E 內部雙層圓柱石台、細長弧柱、青綠草地、粉紅花與牆面發光狹長壁燈）
- `5_tower_e_twin_statue.jpg`（`play5/seg_000.mkv` @ `04:51`，仰視塔 E 內部輻條石穹頂、雙銅環、懸吊銅鏈膠囊燈、Twin 雕像與嵌入式圓石史萊姆臉）

| 部位 | SR2 顏色與質感（扣除晨昏色偏判讀） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（圓筒內外牆）** | 與塔 C／塔 D 同系列之**光滑淺冷灰白大石板**，外牆整體平滑、幾乎無碎磚縫，覆垂掛綠藤；內牆鑲嵌數顆立體圓石史萊姆臉浮雕 | **光滑大石板** | `mcslime:labyrinth_sky_smooth`（冷灰替代：`minecraft:light_gray_concrete` / `mcslime:labyrinth_pale_brick`）；史萊姆臉：`mcslime:chiseled_labyrinth_brick` | `5_tower_e_exterior.jpg`、`5_tower_e_twin_statue.jpg` |
| **柱（內部細長弧柱）** | 中央雙層台座四周立著上窄下寬的**平滑淺灰白細長石柱**，承托上方環樑 | 光滑石柱 | `mcslime:labyrinth_sky_pilaster` 或 `minecraft:quartz_pillar` | `5_tower_e_interior_ring.jpg` |
| **飾帶（內外銅環帶）** | 外牆兩道細緻暖褐銅色水平腰帶；室內牆身與頂環為**雙道並排暖銅金屬細環** | 暖銅環帶 | `mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_bronze` | `5_tower_e_exterior.jpg`、`5_tower_e_twin_statue.jpg` |
| **底座（塔基與室內中央台座）** | 室內中央為多層階梯式平滑淺灰白圓台座（底部圍繞青綠草與粉紅小花） | 光滑大石板 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_teal_moss` | `5_tower_e_interior_ring.jpg` |
| **屋頂／圓頂（塔蓋與室內輻條頂）** | 外觀為**光滑淺灰白階梯狀半球實心石蓋**（非玻璃圓頂）；室內頂部為**6 條寬厚淺灰白放射狀石樑（輻條輪）**，中心銅環垂吊成束細銅鏈與暖橘膠囊燈 | 光滑實心石蓋＋石輻條頂 | 屋頂與輻條：`mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_sky_copper_band`；吊燈：`minecraft:iron_chain` + `minecraft:lantern`（註：`labyrinth_capsule_lamp` 為壁掛燈，懸掛於鎖鏈下會掉落） | `5_tower_e_exterior.jpg`、`5_tower_e_twin_statue.jpg` |
| **窗框（塔頂一圈膠囊豎窗）** | 塔身上端環繞一圈等距**豎長膠囊形暗洞窗**（外緣平滑微內凹，無複雜雕花窗格） | 平滑石框豎窗 | `mcslime:labyrinth_sky_smooth` 留 1×2 豎窗洞（內襯暗處用 `mcslime:labyrinth_dark_brick` 或鏤空） | `5_tower_e_exterior.jpg` |
| **地板** | 內部地面為藍綠草地夾淺灰白石板環道，入口外有平滑弧形石階 | 青綠草＋平滑石階 | `mcslime:labyrinth_teal_moss` + `mcslime:labyrinth_sky_paving` + `mcslime:labyrinth_pale_brick_stairs` | `5_tower_e_interior_ring.jpg` |
| **欄杆** | 內部上層平台外緣為低矮平滑圓弧石牆（無雕花細欄杆） | 平滑矮牆 | `mcslime:labyrinth_sky_smooth_slab` / `mcslime:labyrinth_pale_brick_wall` | `5_tower_e_interior_ring.jpg` |
| **水管** | 塔身中段左側向外水平伸出粗大**灰色圓形水管**（斷端朝外）；左下跳台亦由灰色圓形水管柱支撐 | 灰色圓形水管 | 2×2 粗管：`mcslime:labyrinth_pipe`（4 格成圓）或 `minecraft:gray_concrete` + `mcslime:labyrinth_steel`；1 格細管柱：`minecraft:andesite` / `minecraft:light_gray_concrete` | `5_tower_e_exterior.jpg`（左側） |

---

### 6. 塔 C 下層橋（`cellHub_LowerBridge`，塔 C → 塔 D 連接橋）
**定位**：自塔 C 下層延伸跨越雲海通往塔 D 的高架石拱橋與露台步道，是全天空區**「平滑主體＋厚實工字砌石護欄＋垂吊灰色水管柱」對比最清楚**的範本。  
**證據縮圖**：
- `6_lower_bridge_masonry_day.jpg`（`play5/auto/163807_1316_123_-1066.jpg`，**全區最清晰中性白光砌石樣本**：橋體平滑下樑、暖銅腰帶、上緣厚實冷灰工字砌石護欄、中柱與左下暗灰圓水管）
- `6_lower_bridge_walkway.jpg`（`play4/seg_005.mkv` @ `02:28`，俯看橋接圓形露台：青綠草地、厚實砌石圍邊、平滑石牆與底部深灰管）
- `6_lower_bridge_arches.jpg`（`play5/seg_001.mkv` @ `01:28`，側面遠景：高架拱橋、單薄拱門框、垂藤、中央帶球燈的細圓管柱與左側塔 D）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（橋身側腹／主樑）** | 橋板側面（銅帶以下）為整面**光滑冷淺灰～淺藍灰大石板**，完全無細密磚紋 | **光滑大石板** | `mcslime:labyrinth_sky_smooth`（冷灰替代：`minecraft:light_gray_concrete` / `mcslime:labyrinth_pale_brick`） | `6_lower_bridge_masonry_day.jpg` |
| **柱（橋墩圓柱）** | 高聳細長的**平滑淺灰白圓柱**（中段繞 2 道細金銅箍環），向下沒入雲海 | 光滑細圓柱＋銅箍 | `minecraft:quartz_pillar` / `minecraft:light_gray_concrete` + `mcslime:labyrinth_brass_block` / `mcslime:labyrinth_sky_copper_band` | `6_lower_bridge_masonry_day.jpg`（正中） |
| **飾帶（橋身水平銅腰帶）** | 緊貼橋樑主體與上方砌石護欄之間的一道連續**暖褐銅／赤銅水平條帶**，帶微氧化青銅斑駁 | 暖銅腰帶 | `mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_bronze` / `minecraft:exposed_copper` | `6_lower_bridge_masonry_day.jpg` |
| **底座** | 圓柱橋墩底部落於小型覆苔圓石座上，四周雲海環繞 | 平滑石座＋苔 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_teal_moss` | `6_lower_bridge_masonry_day.jpg` |
| **屋頂／跨橋裝飾拱** | 無屋頂；橋面每隔一段跨立一座**薄片狀淺灰白單純石拱門框**，垂掛翠綠藤蔓 | 光滑石拱 | `mcslime:labyrinth_sky_arch` + `mcslime:labyrinth_pale_brick_wall` + `minecraft:vine` | `6_lower_bridge_arches.jpg` |
| **窗框** | 無窗戶（開放式天橋）；橋面偶有獨立小拱龕橘色燈柱 | — | 橋燈：`mcslime:labyrinth_capsule_lamp` / `minecraft:lantern` | `6_lower_bridge_masonry_day.jpg`（中上） |
| **地板** | 橋面與轉角露台以**藍綠草皮**為主，鋪設平滑淺冷灰／藍灰大石板與寬石階 | 青綠草＋藍灰鋪石 | `mcslime:labyrinth_teal_moss` + `mcslime:labyrinth_sky_paving` + `mcslime:labyrinth_pale_brick_stairs` | `6_lower_bridge_walkway.jpg`、`6_lower_bridge_masonry_day.jpg`（左下階梯） |
| **欄杆（橋邊矮女牆）** | **標準厚實工字砌石護欄**：2 層不規則高低錯落的**冷藍灰／中淺灰方塊大石磚**（每塊高 ~0.45–0.55 m、長 ~1.1–1.4 m，邊角倒角清晰、深灰勾縫），呈現微殘破古蹟感 | **厚實工字砌石（核心範本）** | **`mcslime:labyrinth_stone_brick`** 混 **`mcslime:labyrinth_pale_brick`**（搭 `*_slab` 做出殘缺高低差），**切勿用 `labyrinth_sky_coursing`** | `6_lower_bridge_masonry_day.jpg` |
| **水管** | 橋下方與角落配有**深炭灰綠圓形粗水管**（帶水柱玻璃視窗，見左下）與垂直下垂的**灰色細長圓管柱** | 灰色圓形水管 | 2×2 粗管＋水窗：`mcslime:labyrinth_pipe` + `mcslime:labyrinth_pipe_port`（4 格成圓，`pipe_port` 為管頂玻璃水窗）；1 格細長垂吊管：`minecraft:light_gray_concrete` / `minecraft:gray_concrete` | `6_lower_bridge_masonry_day.jpg`（左下與中柱旁）、`6_lower_bridge_arches.jpg` |

---

### 7. 塔 D（寶石門，`cellHub_Tower_D`）
**定位**：開關房唯一正常入口所在之圓塔，塔身正面嵌著需要三座雕像解鎖的「三顆寶石圓門（`objLabyrinthPlortDoor02Small`）」，門後為通往開關房的通道與上升噴泉。  
**證據縮圖**：
- `7_tower_d_gem_door_day.jpg`（`play5/seg_002.mkv` @ `02:37`，**正午 11:23 清晰近照**：平滑冷灰白主牆、雙銅帶、暖銅三寶石門框、菱形彩虹門心與前方厚實砌石橋欄）
- `7_tower_d_overhead_day.jpg`（`play5/seg_002.mkv` @ `03:24`，**正午 12:07 俯視照**：開門狀態、銅帶上下大石板壓塊、門前橋台與背景白塔／垂吊細灰管）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（圓柱主體）** | **極為平整光滑的冷淺灰白（極淡冷薰衣草白）大石板**；銅腰帶上方與下方各夾一圈寬厚平滑的大石箍塊（塊高約 1 m，偶見極淺直縫） | **光滑大石板（上下配大石箍塊）** | `mcslime:labyrinth_sky_smooth`（冷灰白可混 `minecraft:light_gray_concrete` / `minecraft:smooth_quartz`）；石箍塊用 `mcslime:labyrinth_sky_ashlar` | `7_tower_d_gem_door_day.jpg`、`7_tower_d_overhead_day.jpg` |
| **柱（鄰近塔側細柱與入口拱）** | 入口右側跨有一道**平滑冷灰白圓弧拱樑**；遠側配平滑米白圓柱帶金銅雙環 | 光滑石拱與圓柱 | `mcslime:labyrinth_sky_arch` + `minecraft:quartz_pillar` + `mcslime:labyrinth_brass_block` | `7_tower_d_gem_door_day.jpg`（右側） |
| **飾帶（腰帶與寶石門管狀銅框）** | **溫潤霧面紅銅／古銅色**水平圓環帶，並由上下兩道銅帶分岔出對稱的弧形管狀銅線，匯聚成**圓形寶石門框**與三個圓形寶石鑲座（左粉藍、上粉白、右青藍） | 霧面紅銅飾帶＋三寶石座 | 銅帶與門框：`mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_bronze` / `minecraft:exposed_copper`；機關門：`mcslime:plort_door`（3×3 下沉石門底部中心錨點，由 BER 繪製整面石門；3 寶石發光指示座暫用 `minecraft:sea_lantern` / 彩色玻璃，並列入第五節待畫清單） | `7_tower_d_gem_door_day.jpg`、`7_tower_d_overhead_day.jpg` |
| **底座** | 圓柱體向下延伸為平滑冷灰白實心圓基，配底層銅環帶，下方逐漸收束進雲海 | 光滑大石板 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_sky_copper_band` | `7_tower_d_overhead_day.jpg`、`6_lower_bridge_arches.jpg` |
| **屋頂／塔頂** | 圓筒頂端覆蓋**光滑淺灰白低平圓蓋**（頂緣鑲一圈銅帶，並鄰接銅肋圓頂構造） | 光滑石蓋＋銅緣 | `mcslime:labyrinth_sky_smooth` + `mcslime:labyrinth_sky_copper_band` | `6_lower_bridge_arches.jpg`（左上） |
| **窗框（寶石門本身與圓洞）** | 關門時為平滑淺冷灰白圓形石門板，中央嵌一顆**彩虹菱形寶石標誌**；開門後露出深色平滑圓洞通道 | 圓形寶石石門 | 門板：`mcslime:plort_door`（單格底部中心錨點自動生成 3×3 `plort_door_part`；或純裝飾用 `mcslime:labyrinth_sky_smooth` 搭配寶石發光鑲座，見第五節待畫清單） | `7_tower_d_gem_door_day.jpg`、`7_tower_d_overhead_day.jpg` |
| **地板（門前引橋）** | 平滑藍灰色石板橋面（`labyrinth_sky_paving` 色調） | 平滑藍灰鋪石 | `mcslime:labyrinth_sky_paving`（含 `_slab`） | `7_tower_d_gem_door_day.jpg`、`7_tower_d_overhead_day.jpg` |
| **欄杆（門前引橋矮牆）** | 引橋兩側為**2 層厚實冷中灰工字砌石矮欄**（單塊厚 ~0.5 m、倒角明顯，下方承一條細銅邊） | **厚實工字砌石（非木條）** | `mcslime:labyrinth_stone_brick` / `mcslime:labyrinth_pale_brick`（含 `_slab`）+ `mcslime:labyrinth_sky_copper_band` | `7_tower_d_gem_door_day.jpg`、`7_tower_d_overhead_day.jpg` |
| **水管** | 塔 D 旁與背側立有多根**淺中灰／白灰色平滑圓形垂直水管**（帶銅色細箍環），向下垂入雲海 | 灰色圓形水管 | 1 格細長垂直管：`minecraft:light_gray_concrete` / `minecraft:andesite` / `minecraft:andesite_wall` + 銅環帶；2×2 圓管：`mcslime:labyrinth_pipe` + `mcslime:labyrinth_pipe_ring`（4 格成圓） | `7_tower_d_overhead_day.jpg`（右後）、`4_tower_c_exterior_day.jpg` |

---

### 8. 溫室謎題塔（`cellHub_TerrariumPuzzleTower`）
**定位**：中樞東側（開關房與塔 D 旁）的多層高大溫室光束謎題塔，外觀有圓頂溫室冠部與雷射發射口，內部有旋轉石梯與光束解謎層，塔外深坑上方延伸出 4 座圓柱頂跳台，對面連接帶大型青綠玻璃圓窗的平台。  
**證據縮圖**：
- `8_puzzle_tower_daylight.jpg`（`play5/seg_002.mkv` @ `02:25`，**正午 11:12 清晰日光**：謎題塔平滑冷白圓筒主體、銅帶、雷射射出拱窗、銅肋圓頂、下方暗灰基座與垂直灰圓管）
- `8_puzzle_tower_exterior.jpg`（`play4/seg_005.mkv` @ `04:06`，夜間近照：底部粗大深灰綠圓水管與氧化銅法蘭、高挑石拱柱與雲霧）
- `8_puzzle_tower_entrance.jpg`（`play4/seg_005.mkv` @ `04:23`，夜間入口：拱形直條門、橘色火炬壁龕、大塊厚實砌石階牆與青綠柏樹）
- `8_puzzle_tower_platforms.jpg`（`sr2_capture/puzzle_tower_platforms_1530.jpg`，夜間全景：4 座圓柱跳台、對面大青綠玻璃圓窗、白色雲柱瀑布與紅色光束）
- `8_puzzle_tower_skylight_dawn.jpg`（`play4/seg_007.mkv` @ `04:04`，晨光：跳台銅邊石盤、圓柱支撐與後方高塔圓管）

| 部位 | SR2 顏色與質感（中性光判斷） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（主塔身與對面大圓窗牆）** | **正午實測（`8_puzzle_tower_daylight.jpg`）**：上中層為**極平滑的冷白～淡冷灰白圓柱石板**；最下層底座過渡為略深的**冷灰／微綠灰平滑石面** | **光滑大石板** | 上中層：`mcslime:labyrinth_sky_smooth` / `minecraft:smooth_quartz` / `minecraft:light_gray_concrete`；下層微暗石座：`minecraft:andesite` / `mcslime:labyrinth_stone_brick` | `8_puzzle_tower_daylight.jpg`、`8_puzzle_tower_platforms.jpg` |
| **柱（塔外高拱柱與跳台圓柱）** | 塔底高拱為修長冷灰平滑圓柱（帶微張柱頭）；4 座跳台下方為**光滑中灰圓柱管（帶雙道銅箍環）**，頂端以弧形石托架承起圓盤 | 光滑圓柱／灰色圓管柱 | 高拱柱：`minecraft:quartz_pillar` / `mcslime:labyrinth_sky_pilaster`；跳台柱：`minecraft:andesite` / `minecraft:light_gray_concrete` + `mcslime:labyrinth_sky_copper_band` | `8_puzzle_tower_exterior.jpg`、`8_puzzle_tower_platforms.jpg`、`8_puzzle_tower_skylight_dawn.jpg` |
| **飾帶（水平銅帶與跳台盤緣）** | 塔身每層以細長**暖古銅／亮銅色水平環帶**收束；跳台圓盤外緣包一圈寬厚**暖赤銅弧形包邊** | 暖銅環帶 | `mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_bronze` / `minecraft:exposed_copper` | `8_puzzle_tower_daylight.jpg`、`8_puzzle_tower_skylight_dawn.jpg` |
| **底座** | 塔底圓筒比上層略深（冷灰帶極微暖灰綠調），頂緣與外圍平台鋪青綠草皮並垂藤 | 光滑大石板 | `minecraft:andesite` / `mcslime:labyrinth_pale_brick` + `mcslime:labyrinth_teal_moss` | `8_puzzle_tower_daylight.jpg` |
| **屋頂／圓頂（塔頂溫室穹頂）** | 寬厚**暖銅／古銅弧形肋條**支撐的淡青白半透明玻璃圓頂（日光下偏乳白透青藍，無開關房那種深藍） | 銅肋玻璃圓頂 | 肋條：`mcslime:labyrinth_bronze` / `minecraft:exposed_copper`；玻璃：`mcslime:terrarium_glass` / `minecraft:light_blue_stained_glass` / `minecraft:white_stained_glass` | `8_puzzle_tower_daylight.jpg` |
| **窗框（雷射拱窗、對面大型青綠圓窗與小壁窗）** | **塔身拱窗**：淺白平滑拱洞底襯銅檻。<br>**跳台對面巨型圓窗**：寬大**暖銅色同心雙圓＋放射肋框**，內嵌**青綠色（emerald-teal）半透明玻璃**。<br>**牆面小窗**：深銅框青綠玻璃小拱窗 | 銅同心圓窗框＋青綠玻璃 | 窗框：`mcslime:labyrinth_bronze` / `mcslime:labyrinth_brass_ring_d*`；玻璃：`minecraft:cyan_stained_glass` / `minecraft:green_stained_glass`（夜光下偏綠，日間確切色度列不確定項） | `8_puzzle_tower_daylight.jpg`、`8_puzzle_tower_platforms.jpg` |
| **地板／旋轉樓梯／跳台面** | 入口與旋轉梯為平滑冷灰石階；跳台圓盤頂面為**平滑冷灰藍石盤**；周邊平台覆青綠草地 | 平滑石板＋石階 | `mcslime:labyrinth_sky_paving` + `mcslime:labyrinth_pale_brick_stairs` + `mcslime:labyrinth_teal_moss` | `8_puzzle_tower_platforms.jpg`、`8_puzzle_tower_skylight_dawn.jpg` |
| **欄杆（跳台弧形矮欄與入口厚石牆）** | **跳台邊緣**：半圈平滑淺冷灰弧形矮石欄（下帶小弧孔裝飾）。<br>**入口外圍**：厚實冷灰大塊砌石矮牆與厚石擋牆 | 跳台＝平滑帶孔矮欄<br>入口＝厚實工字砌石 | 跳台矮欄：`mcslime:labyrinth_pale_brick_slab` / `mcslime:labyrinth_sky_smooth_wall`；入口砌石：`mcslime:labyrinth_stone_brick` | `8_puzzle_tower_platforms.jpg`、`8_puzzle_tower_entrance.jpg` |
| **水管** | 塔身右側（日光圖）有修長**中灰色平滑垂直圓管**；塔底（夜圖）有直徑 ~2 m 的**深橄欖灰粗圓管＋寬厚氧化銅法蘭箍** | 灰色圓形水管 | 1 格細長管：`minecraft:andesite` / `minecraft:light_gray_concrete` / `minecraft:andesite_wall`；2×2 粗管：`mcslime:labyrinth_pipe`（4 格成圓）或 `minecraft:cyan_terracotta` / `minecraft:gray_concrete` + `mcslime:labyrinth_bronze` 環箍 | `8_puzzle_tower_daylight.jpg`（中右）、`8_puzzle_tower_exterior.jpg`（右） |

---

### 9. 開關房（`cellHubSwitchRoom`）
**定位**：天空區最高處的標誌性神殿式圓頂建築（由塔 D 寶石門後噴泉上升進入），內有 Twin Gordo、下傳傳送門、華麗銅門、中樞開關按鈕，並向北通往稜晶核心方向長廊。**全天空區唯一大量採用「金黃包板＋純白柱與飾帶＋綠色底座＋銅色環肋＋藍色玻璃圓頂」高貴配色的建築。**  
**證據縮圖**：
- `9_switch_room_approach.jpg`（`play5/seg_001.mkv` @ `02:40`，晨光 `07:21` 前庭：青綠草地底座、紅藍樹、Twin Gordo、白石牆柱、階梯與華麗銅門）
- `9_switch_room_exterior_day.jpg`（`play5/seg_001.mkv` @ `03:10`，上午 `07:49` 清晰外觀：**金黃主牆與中央金黃圓柱、銅色環帶與肋條、藍色玻璃圓頂、左側超長細灰色垂直圓形水管**）
- `9_switch_room_button_day.jpg`（`play5/seg_008.mkv` @ `00:25`，正午清晰內部：**純冷白平滑石階與鋪面、白柱、厚實白灰工字砌石殘牆、青綠草地底座、金黃飾邊與開關按鈕**）
- `9_switch_room_upper_gold_day.jpg`（`play5/seg_008.mkv` @ `00:41`，正午特寫開關房上部：**純白平滑石筒覆蓋大片亮金黃金屬包板、暖銅水平帶、金色草頂與下方綠苔圓台**）

| 部位 | SR2 顏色與質感（中性光判斷，與已知線索 100% 吻合） | 石工類型 | 建議對應現有方塊 | 證據 |
|---|---|---|---|---|
| **牆（主塔外觀金黃牆＋內部白牆）** | **外觀主牆**：平滑純白石牆外大面積貼覆**亮金黃／暖琥珀金金屬包板（`GoldBlending` 質感）**，日光下呈飽滿霧光金黃色。<br>**內庭與前庭圍牆**：純淨**冷白色～極淡奶白平滑大石板** | **光滑大石板＋金黃金屬包板** | 金黃牆（現有暫代）：`mcslime:labyrinth_brass_block` 混 `minecraft:gold_block` / `mcslime:gilded_labyrinth_brick`（建議新畫「平滑金黃石壁／金箔牆」，見待畫清單）<br>白牆：`minecraft:smooth_quartz` / `minecraft:white_concrete` / `minecraft:calcite` | `9_switch_room_exterior_day.jpg`、`9_switch_room_upper_gold_day.jpg`、`9_switch_room_approach.jpg` |
| **柱（中央金黃主柱＋前庭／上層純白柱）** | **塔底核心支撐大圓柱**：包覆**金黃色平滑金屬／金石**配銅環箍。<br>**前庭圍牆附壁柱與開關層列柱**：純淨**亮白～冷灰白圓柱**，配寬平階梯白石柱頭 | 金黃圓柱＋純白圓柱 | 金黃主柱：`mcslime:labyrinth_brass_block` / `minecraft:gold_block` + `mcslime:labyrinth_sky_copper_band`；白柱：`minecraft:quartz_pillar` + `minecraft:smooth_quartz_slab` | `9_switch_room_exterior_day.jpg`、`9_switch_room_button_day.jpg`、`9_switch_room_approach.jpg` |
| **飾帶（純白頂部飾帶＋銅色環帶）** | 圓頂下方外挑一圈**純白頂部飾帶／簷口**，緊鄰寬厚的**暖紅銅／赤銅水平環帶**；前庭牆頂以細長暖銅條壓邊 | 純白飾帶＋銅色環帶 | 白飾帶：`minecraft:smooth_quartz` / `mcslime:labyrinth_sky_cornice`（若重調冷白）；銅環帶：`mcslime:labyrinth_sky_copper_band` / `mcslime:labyrinth_bronze` / `minecraft:copper_block` | `9_switch_room_exterior_day.jpg`、`9_switch_room_approach.jpg`、`9_switch_room_button_day.jpg` |
| **底座（綠色底座）** | 開關房下方與前庭圍繞多層**翠綠～藍綠色苔蘚草地階梯基座**，搭配青綠松樹與粉紅／藍冠樹 | 綠色苔蘚階梯座 | `mcslime:labyrinth_teal_moss` + `mcslime:labyrinth_terrarium_moss`（外圍草地階梯）+ `minecraft:moss_block` | `9_switch_room_approach.jpg`、`9_switch_room_button_day.jpg`、`9_switch_room_upper_gold_day.jpg` |
| **屋頂／圓頂（藍色玻璃圓頂＋銅色肋條）** | 巨型半球形**清透天藍～淺海藍色玻璃圓頂**，由粗壯**暖銅／赤銅色弧形肋條**與頂環支撐（比 Prisma 房更偏純藍） | 銅肋＋藍色玻璃圓頂 | 肋條：`mcslime:labyrinth_bronze` / `minecraft:exposed_copper` / `mcslime:labyrinth_brass_block`；玻璃：`minecraft:light_blue_stained_glass` 混 `minecraft:blue_stained_glass` | `9_switch_room_exterior_day.jpg`、`9_switch_room_button_day.jpg`（左上背景） |
| **窗框／正門（華麗銅門 OrnateDoor）** | 塔身底部小拱門為暗銅深凹拱框；前庭主入口為巨型**同心紅銅＋亮金捲紋圓環華麗銅門**；右側另有一道發光金黃圓環傳送門 | 華麗紅銅門＋暗銅小拱 | 華麗銅門框：`mcslime:labyrinth_brass_ring_d*` + `mcslime:labyrinth_bronze` / `mcslime:labyrinth_brass_block`（註：`mcslime:labyrinth_wheel_door` 為 1×1 光束解鎖消失拼塊，`glass=false` 暗銅塊／`glass=true` 淡藍玻璃，僅在需要機關門心時填入）；傳送門框：`minecraft:gold_block` / `mcslime:labyrinth_brass_block` | `9_switch_room_approach.jpg`、`9_switch_room_exterior_day.jpg` |
| **地板／階梯** | 開關高台與寬大階梯為**極乾淨的純冷白色平滑大石板與石階**（略帶微細長方拼縫）；通往稜晶核心的步道鋪設**暖赤銅／金褐木紋狀長板鋪面** | 純白平滑石板＋暖銅步道 | 主廳階梯與地面：`minecraft:smooth_quartz` + `minecraft:smooth_quartz_stairs` + `minecraft:smooth_quartz_slab`；北向步道：`minecraft:cut_copper` / `mcslime:labyrinth_brass_slab` | `9_switch_room_button_day.jpg`、`9_switch_room_approach.jpg` |
| **欄杆（階梯旁低矮殘牆）** | 主廳階梯左側為**厚實純冷白／淺灰工字砌石殘牆**（2 層大石塊，每塊高 ~0.5 m、倒角利落、白灰分明） | **厚實工字砌石** | `mcslime:labyrinth_cream_brick`（最接近純冷白厚砌石！）搭 `mcslime:labyrinth_cream_brick_slab` / `minecraft:quartz_bricks` | `9_switch_room_button_day.jpg`（中左） |
| **水管（下垂超長細圓形灰色水管）** | 開關房主體底部與外側垂下數根**極細長的圓形冷中灰／深灰水管**（直徑 ~1–1.5 m），筆直垂入雲海，上端帶銅色頂箍與彎管 | 垂吊細長灰色圓管 | 1 格細長垂吊管：`minecraft:light_gray_concrete` / `minecraft:gray_concrete` / `minecraft:andesite_wall` + `mcslime:labyrinth_sky_copper_band`；若做 2×2 圓管則用 4 格一組的 `mcslime:labyrinth_pipe` + `mcslime:labyrinth_pipe_ring` | `9_switch_room_exterior_day.jpg`（中左貫穿整張畫面） |

---

## 四、全天空區「光滑大石板 vs 砌石」速查總表

給建築 session 程式化貼材（如 `sr2_building.py` 材質分類）直接對照：

| 建築 | 光滑大石板（Smooth Slab）部位 | 大塊平整砌石（Large Ashlar，縫極淺）部位 | 厚實工字砌石（Chunky Coursed，高 ~0.5m）部位 |
|---|---|---|---|
| **0. Waterworks 連接道** | 圓石管內壁、前廳主牆與穹頂 | — | — |
| **1A. Prisma 玻璃圓頂花園** | 全部圓柱花台側壁、階梯 | 外圍高大弧形圍牆（高 ~0.8–1m 寬板） | — |
| **1B. Prisma 旁高塔** | 下段圓柱塔身、附壁柱 | 高段外殼大圓筒 | — |
| **1C. Prisma 玻璃圓頂拱廊** | 拱廊立面、拱洞、圓柱 | 上層拱間局部 | — |
| **1D. 按鈕小房間（涼亭）** | 實心背牆（大塊淺縫）、細圓柱、圓頂 | — | — |
| **2. 中樞塔 B** | 三層圓筒主體內外牆、圓柱 | — | 塔頂殘垣女牆、外接拱橋護欄 |
| **3. 塔 A** | 圓筒主牆、拱廊柱、上層內壁 | 大石台轉角 | 門口階旁矮牆、高處殘破女牆 |
| **4. 塔 C** | 圓筒主體外壁、懸挑螺旋梯 | — | 步道與露台 2 層矮護欄、內室收集器右側壁 |
| **5. 塔 E** | 圓筒主體內外牆、頂蓋、輻條樑、細柱 | — | — |
| **6. 塔 C 下層橋** | 橋身側腹主樑、圓柱橋墩、跨橋拱框 | — | **整條橋面兩側 2 層殘破矮護欄（最具代表性）** |
| **7. 塔 D（寶石門）** | 圓柱塔身主體、寶石門板 | 銅帶上下大石箍塊 | 門前引橋兩側 2 層矮護欄 |
| **8. 溫室謎題塔** | 圓筒主體（上冷白、下微灰）、跳台矮欄 | — | 入口階梯旁厚石擋牆與矮牆 |
| **9. 開關房** | 內部純白主牆與階梯、外觀金黃包板 | — | 開關階梯左側純白冷灰 2 層矮殘牆 |

---

## 五、待畫／建議調整材質清單（Wishlist）

以下分成**「目前真的沒有合適方塊、建議新增」**與**「已有方塊但貼圖偏色或比例失真、建議微調」**兩類（本任務不改貼圖，僅列規格交給材質 session）：

### A. 真的缺材質（建議新增或待畫）
1. **開關房平滑金黃牆／金箔包板（`labyrinth_sky_gold_panel` 或 `labyrinth_gold_wall`）**
   - **用途**：開關房主塔外觀金黃牆與金黃中央大圓柱（對應 SR2 `GoldBlending_*`）。
   - **顏色與質感**：暖飽滿的**霧光琥珀金黃（`#D6A54B`～`#E8BC5D`）**，大塊平滑金屬石板質感、極細微直縫，不可像原版 `gold_block` 過於刺眼像素亮塊，也不可像 `gilded_labyrinth_brick` 只有細金縫夾深灰磚。
   - **目前暫代**：`mcslime:labyrinth_brass_block` 混 `minecraft:gold_block`。
2. **天空區冷灰白平滑大石板（`labyrinth_sky_smooth` 去粉冷調版，或新增冷調平滑石）**
   - **用途**：全天空區 80% 以上的圓柱塔主牆、花台、拱廊、圓石管內壁。
   - **顏色與質感**：**冷中性淺灰白（`#C4C7CE`～`#D5D7DC`，極微冷灰調，幾乎不帶粉褐）**，表面溫潤平滑、每塊僅極淡微細框線，在迷宮粉紅天空光下才不會雙重偏粉變肉色。
   - **目前暫代**：`mcslime:labyrinth_sky_smooth`（偏粉褐）或原版 `minecraft:smooth_quartz` / `minecraft:light_gray_concrete`。
3. **氧化青銅雕花窗框／大弧形銅捲紋格柵（`labyrinth_sky_window_frame` / `labyrinth_copper_lattice`）**
   - **用途**：Prisma 房 1A/1C 二層圓拱長窗（深氧化青綠銅框）、1D 涼亭兩側大弧形銅捲紋透空窗、塔 B 外壁銅捲紋大窗。
   - **顏色與質感**：兩種相近金屬——窗框偏**氧化青綠暗銅（`#4D6B5E` 夾 `#7A6347` 銅鏽）**；涼亭鏤空大窗格偏**暖古銅弧線捲紋（`#9A7654`）**，具通透鏤空感。
   - **目前暫代**：`minecraft:exposed_copper_grate` / `minecraft:weathered_copper` / `mcslime:labyrinth_brass_ring_d*`（原列 `mcslime:labyrinth_bronze_grille` 實為 5×6 日晷直條門切片，已移除）。
4. **塔 D 三寶石發光鑲座方塊（`labyrinth_gem_socket` 或由機關方塊整合）**
   - **用途**：塔 D 寶石門上方 3 顆圓形彩色發光寶石指示燈（粉藍、粉白、青藍，亮起時表示對應雕像已解鎖）。
   - **顏色與質感**：暖銅圓形外框中央嵌柔和珠光寶石（`#7EC8E3`、`#E9B6D2`、`#F5D9E8`）。
   - **目前暫代**：`mcslime:plort_door` 搭配原版 `minecraft:sea_lantern` 或彩色玻璃點綴。

### B. 既有貼圖建議調整（供材質 session 參考）
1. **`mcslime:labyrinth_sky_coursing`（優先調整）**：目前 4 條細橫紋＋偏粉褐，視覺像木板；建議改畫為 **2 層厚實工字石塊（每層 8 px，帶立體倒角與陰影灰縫）**，並降粉偏色轉為**冷淺灰（`#B8BCC4`～`#C9CCD2`）**，即可完美對應 SR2 橋邊與露台的厚實砌石護欄。
2. **`mcslime:labyrinth_sky_copper_band` & `mcslime:labyrinth_steel`**（交接筆記已知使用者要改）：SR2 的銅色環帶為連續、乾淨的霧面暖古銅～微氧化青銅，無雜亂格紋噪點；大水管與深灰收邊則為乾淨的霧面深炭灰／橄欖灰。
3. **`mcslime:labyrinth_sky_smooth` & `mcslime:labyrinth_sky_ashlar`**：建議將底色從偏粉褐調回**中性冷淺灰白**，避免與天空區粉色環境光疊加後顯得過紅過暗。

---

## 六、顏色不確定項目彙整

以下項目受限於現有 12-20 錄影時段或拍攝距離，無法 100% 鎖定中性日光原色，建議建築／材質 session 後續如有機會重錄正午近照可再複核：

1. **塔 E（`cellHub_Tower_E`）外牆與頂蓋確切色調**：
   - 錄影經過塔 E 時為夜間至拂曉（`play5/seg_000 04:20–04:55`、`play5/seg_001 00:00–00:55`，遊戲時間 `04:20–05:40`），外牆全面籠罩強烈粉紫晨光，室內受藍夜光影響。雖從建築套件一致性高度推測與塔 C／塔 D 相同（平滑冷淺灰白大石板＋暖銅環帶），但**未能取得正午日光直射畫面直接驗證**。
2. **溫室謎題塔（`cellHub_TerrariumPuzzleTower`）對面巨型圓窗與小拱窗的玻璃色相**：
   - 跳台對面大圓窗僅在夜間下雨畫面拍清（`8_puzzle_tower_platforms.jpg`，`02:23`），呈現明顯**青綠色（emerald-teal）**；白天是否為偏青綠抑或與 Prisma 房相同的淡青藍（受夜光＋室內綠植透光顯綠）仍有輕微不確定性。
3. **溫室謎題塔內部旋轉樓梯與解謎層牆面在正午的原色**：
   - 內部解謎段落錄於 `21:40–02:16`（夜間）及 `05:25–06:14`（紅粉晨光），正午畫面（`8_puzzle_tower_daylight.jpg`）僅拍到塔身外觀與拱窗，內部牆色係由外觀平滑冷白石推論。
4. **Prisma 房 1A/1C 銅飾帶與窗框的氧化程度**：
   - 在 `1a_prisma_garden_dome.jpg`（陰影背光）中窗框與腰帶顯出明顯**深氧化青綠銅（verdigris）**，但在 `1b_prisma_tower_top.jpg`（向陽面）同材質腰帶則呈現**暖褐古銅**。不確定 SR2 是單一帶綠色環境反射的暗銅材質，或窗框獨立使用較綠的氧化青銅貼圖（目前建議窗框偏青銅 `weathered_copper`、腰帶偏暖古銅 `exposed_copper` / `labyrinth_sky_copper_band`）。
5. **開關房外部下層「下層雲海出口門」附近牆色**：
   - 該區域錄影多為雲海俯視或高空飛掠，近距正面光照畫面較少，目前依主塔底部結構推論為同款白石＋金黃包板＋青綠基座。

---

## 更正紀錄（2026-12-21）

本次逐一核對本表出現的全部 `mcslime:*` 方塊 ID（共 **61 項引用**：59 個具名方塊 ID ＋ `labyrinth_brass_ring_d*` / `d2..d17` 兩個通配／區間寫法，並連帶查驗所有隱含 `_slab` / `_stairs` / `_wall` / `_carpet` 與圓環直徑變體，合計實查 **90 個具體 ID**），比對 `assets/mcslime/blockstates/*.json`、`models/block/**/*.json`、貼圖 PNG 實色與 `src/main/java/com/pryuan/mcslime/block/*.java`，並同步核對原版 `minecraft:*` 方塊 ID，發現並修正以下項目：

| # | 位置 | 原寫法 | 實際檢查結果（blockstate / model / 貼圖 / Java） | 改後寫法 |
|---|---|---|---|---|
| 1 | §二、§0、§1B、§1D、§2、§3、§五 A.3 | 多處把圓窗、波浪圓格出水口、半圓捲紋鏤空大窗格寫成 `mcslime:labyrinth_bronze_grille` | `LabyrinthBronzeGrilleBlock`（`part=1..30, axis=x/z`）對應模型 `shadow_sundial_door_sr2_1..30`、貼圖 `shadow_sundial_door_sr2.png`，實為 **5×6 格靜態日晷／直條青銅柵門的局部薄片（厚 4 px）**，頂部帶黃銅日芒與綠色 Shadow 轉盤，並非圓窗、出水口格柵或弧形捲紋窗 | 圓窗／出水口／鏤空窗改以 `minecraft:exposed_copper_grate`（整格氧化銅格柵）或搭 `mcslime:labyrinth_brass_ring_d*` 暫代（2×2 水管口可用 `mcslime:labyrinth_pipe_grate`）；§3 塔 A 直條拱門改主推 `minecraft:dark_oak_fence` / `minecraft:exposed_copper_grate`，並於 §二、§3 註明 `labyrinth_bronze_grille` 實際為 5×6 日晷直條門切塊 |
| 2 | §0（窗框）、§二 | 圓形紅銅波浪紋透光小窗寫成 `mcslime:labyrinth_swirl_medallion` | `LabyrinthWallMountBlock`，模型 `bbox=[1,1,13]->[15,15,16]`（3 px 厚貼牆浮雕圓盤，須背貼實心面、不透光），貼圖 `labyrinth_swirl_medallion.png` 均色為 **`#3D6A5F`（深氧化青綠銅）**，非暖紅銅色透光窗 | 圓窗改以 `minecraft:exposed_copper_grate` + `minecraft:copper_bulb`（大圓框搭 `labyrinth_brass_ring_d2`/`d3`）暫代，並註明 `labyrinth_swirl_medallion` 僅適作不透光氧化青綠銅壁掛浮雕 |
| 3 | §二（銅色列） | `mcslime:labyrinth_brass_block`（含 `_slab/_stairs/_wall`） | `labyrinth_brass_block_slab` / `_stairs` / `_wall` **皆不存在**；實際註冊 ID 為 `mcslime:labyrinth_brass_slab`、`mcslime:labyrinth_brass_stairs`、`mcslime:labyrinth_brass_wall`（不含 `_block`） | 改為明列 `mcslime:labyrinth_brass_slab` / `_stairs` / `_wall`，並加註不含 `_block` |
| 4 | §二（銅色列） | `mcslime:labyrinth_brass_ring_d2..d17` | 僅存在 `d2`～`d9`、`d11`、`d13`、`d15`、`d17` 共 12 種，**偶數 `d10`、`d12`、`d14`、`d16` 不存在**；且為 4 px 厚貼背多格拼環（`cell=0..N`） | 改為明列 `d2`～`d9`、`d11`、`d13`、`d15`、`d17`（無 `d10/d12/d14/d16`；4 px 厚多格拼環） |
| 5 | §1D（窗框）、§二 | 把 `mcslime:labyrinth_brass_band` 列為兩側大型半圓鏤空窗暫代 | `LabyrinthBrassBandBlock` 是貼牆 **4 px 厚實心直線／轉角箍帶**（`width=4..14` px，`shape=straight/inner_*/outer_*`），非鏤空窗格 | 從 §1D 鏤空窗暫代清單移除（僅保留於 §1D 按鈕台側環與 §二，並標註實際形狀為 4 px 貼牆箍帶） |
| 6 | §3（塔 A 門洞） | 塔 A 入口拱形直條柵門列了 `mcslime:labyrinth_water_gate` | `LabyrinthWaterGateBlock` 為 `RenderShape.INVISIBLE` 錨點，由 BER 繪製 **寬 11.6 × 高 16.5 格巨型 Waterworks 黃銅青綠玻璃動態開合水閘門**，與塔 A 靜態拱形直條門完全無關 | 自 §3 塔 A 門洞移除 `mcslime:labyrinth_water_gate` |
| 7 | §二、§1D、§9 | 把 `mcslime:labyrinth_wheel_door` 當作華麗同心圓環銅門（`StrandExitDoor` / `OrnateDoor`）本體 | `LabyrinthWheelDoorBlock` 實為 **1×1×1 機關拼塊**（`glass=false` 為 `labyrinth_bronze` 暗銅方塊，`glass=true` 為 `light_blue_stained_glass` 淡藍玻璃），綁定光束充能旗標後整片消失，並非單格華麗旋轉門 | 於 §二、§1D、§9 更正說明：華麗門框主用 `labyrinth_brass_ring_d*` + `labyrinth_bronze` / `labyrinth_brass_block`，僅在需要光束開啟門心時才填入 `labyrinth_wheel_door` |
| 8 | §二、§1B、§1C、§1D、§5 | 將 `mcslime:labyrinth_capsule_lamp` 當作懸吊膠囊燈，並寫成 `minecraft:chain + mcslime:labyrinth_capsule_lamp` | ① `LabyrinthWallMountBlock`（`Capsule Wall Lamp`）之 `canSurvive()` 強制要求背面有實心方塊，**無法懸空掛在鎖鏈下否則會直接掉落**；② 在 Minecraft 26.3 中原版鎖鏈 ID 已改為 **`minecraft:iron_chain`**（`minecraft:chain` 不存在） | 明確標註 `labyrinth_capsule_lamp` 僅限壁掛於實心牆／柱側面；凡穹頂／輻條中心／長鏈懸空吊燈一律改為 `minecraft:iron_chain` + `minecraft:lantern` |
| 9 | §一.3、§二、§1A–§9 水管列 | 將 `mcslime:labyrinth_pipe` / `labyrinth_pipe_ring` 寫作「細管／1 格粗細圓管」 | `LabyrinthPipeBlock` 為 **2×2 圓管的 1/4 切片**（`corner=0..3`，4 格拼成直徑 2 格圓管，貼圖 `#4E4B64` 深紫灰），單放 1 格會缺 3/4 圓；`labyrinth_pipe_bend` 為 2×2×2 彎頭、`labyrinth_pipe_flange`/`grate`/`support` 為 4×4 配件、`labyrinth_pipe_port` 為 2×2 水平管頂玻璃水窗（原 §二 漏列） | 全文更正：`labyrinth_pipe` 系列明確標註 2×2／2×2×2／4×4 多格尺寸並於 §二補列 `labyrinth_pipe_port`；1 格細長垂吊管改用 `minecraft:light_gray_concrete` / `minecraft:andesite` / `minecraft:andesite_wall` |
| 10 | §二（玻璃列） | 把 `mcslime:terrarium_display` 列在「玻璃（圓頂／圓窗）」 | `models/block/terrarium_display.json` 為含底座（`#8D869E`）、玻璃罩與內部紫色 `dream_tuft` 植物（`#A250BE`）的**生態缸展示櫃**，不可用來鋪設圓頂或窗戶 | 自「玻璃（圓頂／圓窗）」移除並移正至「燈具／機關裝飾」註明為生態缸展示櫃 |
| 11 | §二（燈具／機關列） | 把 `mcslime:garden_rail` 列在「燈具／機關裝飾」 | `GardenRailBlock`（`Garden Rail Paver`）為牧場農田用**整格鋪面石磚＋上方 5 px 灰白矮護欄**（`bbox=[0,0,0]->[16,21,16]`），非燈具亦非迷宮機關 | 自「燈具／機關裝飾」移正至「鋪面地板／階梯」作為備註 |
| 12 | §二（綠地列）、§1A | 把 `mcslime:labyrinth_cobalt_grass` 作為天空區藍綠色（teal）短草選項 | `labyrinth_cobalt_grass_top.png` 均色為 **`#5286C2`（鮮鈷藍色）**，非青綠色草地 | §1A 草地改用 `labyrinth_teal_moss` / `labyrinth_terrarium_moss`；§二加註 `labyrinth_cobalt_grass` 實為鮮鈷藍草皮 |
| 13 | §一.1、§二、§1A、§1D、§7 | 漏註部分 `mcslime:*` 實際幾何／貼圖與機關尺寸（`labyrinth_sky_pilaster` 帶直槽且偏粉、`labyrinth_sky_paving` 無 `_wall`、`labyrinth_dark_brick` §二漏列、`portal_switch` 3×2×3、`plort_door` 3×3/5×5 BER 錨點、`shadow_plort_collector` 3×3×3、`gilded_labyrinth_brick` 半灰磚半金帶） | 逐一檢查對應 blockstate、model 與 Java 類別確認 | 於 §一.1、§二、§1A、§1D、§7 補齊實際形狀、貼圖色調與佔地提醒 |
| 14 | §二（柱體列）、§0（水道）、§一.1、§5 | 原版方塊 ID `minecraft:polished_andesite_wall`（L58）、`minecraft:deepslate_slab`（L88）及節號筆誤「第六節／第七節」 | 原版無 `polished_andesite_wall` 與 `deepslate_slab`；待畫清單實際為第五節、不確定清單為第六節 | 分別改為 `minecraft:andesite_wall`、`minecraft:polished_deepslate_slab`，並修正節號引用為第五節／第六節 |
