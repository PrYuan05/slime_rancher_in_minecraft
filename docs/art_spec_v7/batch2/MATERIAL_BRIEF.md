# 第二批設定卡：資源節點與 Prisma 機關（2026-12-08，模型材質 session）

腳本：[`paint_nodes_prisma.py`](paint_nodes_prisma.py)（貼圖）、[`../models/rebuild_resource_nodes.py`](../models/rebuild_resource_nodes.py)（節點模型）。
原檔備份：`.texture_backups/2026-12-08_batch2_nodes_prisma/`。遊戲內前後截圖：`docs/collab/models_review/batch2_before/`、`batch2_after/`。

## 資源節點（resource_node_mineral／geyser／hive）

| 問題 | 定義 |
|---|---|
| 是什麼 | SR2 野外的資源採集點：礦堆長晶體、間歇泉噴液體、蜂巢滲出蜜。採完只剩外殼（`_base`），充能後長出內容物（`_contents_<資源>`）。 |
| 物理特性 | 岩堆：啞光、柔和窄跨度。晶體：高反光，亮暗緊鄰但總跨度限制在 ≤ 0.55，避免深縫直接貼著最亮點。液體與蜜：溫潤漸層、流動紋。粉末：細顆粒。 |
| 現實參照 | 礦堆＝晶洞與石英簇；間歇泉＝黃石國家公園的矽華泉口（圓丘＋口緣）；蜂巢＝胡蜂紙巢掛在樹樁上，蜜從縫隙滲出。 |
| 原版骨架 | 見下表 |

| 貼圖 | 原版骨架 | 說明 |
|---|---|---|
| `sr2_part_rock` | `tuff` | 偏暖淺灰褐，比周圍石頭亮一點，讓節點在地面上看得出來 |
| `sr2_part_hive` | `bee_nest_side` | 米褐色水平紙層，和橘色的蜜分開 |
| `sr2_part_wood` | `oak_log` | 深褐樹皮（`slime_bait` 也用這張） |
| `sr2_part_amber_crystal` | `amethyst_block` | 礦物節點還沒決定資源時的琥珀色晶體 |
| 晶體類 `node_res_`：aqua_glass、black_indigonium、drift_crystal、jellystone、radiant_ore、strange_diamond、tin_petal | `amethyst_block` | 色階的固有色取自原本貼圖的中位色，保住每種資源原來的顏色 |
| `node_res_perfect_snowflake` | `packed_ice` | 冰晶的斜紋 |
| `node_res_slime_fossil` | `calcite` | 骨質化石塊 |
| `node_res_deep_brine`、`primordy_oil`、`wild_honey` | `honey_block_side` | 液體流紋 |
| `node_res_dream_bubble`、`sun_sap`、`royal_jelly` | `honey_block_top` | 較圓的流紋 |
| `node_res_buzz_wax`、`magma_comb` | `honeycomb_block` | 六角蜂巢格 |
| `node_res_silky_sand` | `sand` | 細沙 |
| `node_res_lava_dust` | `magma`（第一格） | 熔岩裂紋 |

**模型（工法 G）**：
- 原本用四個 22.5° 旋轉方塊拼成八角柱，尺寸是 10.748、4.5、0.4 這類非整數，貼圖落在半個像素上，旋轉面的像素也是斜的。
- 現在岩堆、泉丘、蜂巢都改成軸對齊、階梯狀的整數方塊，像原版蜂巢和滴石那樣。只有礦物節點的 5 根晶體保留傾斜（22.5°／45°，不開 rescale）。
- `McSlimeM3Data.java` 的 `baseElements`／`contentElements` 已經同步。

## Prisma 機關（Grey Labyrinth）

| 問題 | 定義 |
|---|---|
| 是什麼 | Grey Labyrinth 深處的古代機關：光束發射器、反射稜鏡、受光球、穩定閘門、不穩定牆、五色和聲器、能量導管、Tarr 侵蝕物、Prisma 核心控制台與紀念獎盃、暗影日晷門。 |
| 物理特性 | 灰藍古石（啞光）＋黃銅飾條（金屬，高對比）＋發光的焦點（鏡片、晶體、導管、螢幕）。依 80／20 法則，發光部分約佔 20% 面積。 |
| 現實參照 | 古代神殿的黃銅鑲嵌石板；燈塔的菲涅耳透鏡（light_source）；三稜鏡（radiant_projector）；音叉與編鐘（harmonizer）；日晷（shadow_sundial_door）；Tarr 是黑色油膜上的彩虹干涉光。 |
| 原版骨架 | 石底：`polished_deepslate`（日晷門用 `polished_blackstone`）；頂面：`lodestone_top`；Tarr：`sculk`；不穩定牆：`amethyst_block` 的明度；獎盃：`gold_block`。框線照工法 B-2「雕紋／金屬方塊」：外圈 1 px 斜面（上、左亮，下、右暗），中央圖樣左右對稱。 |

- `light_source`、`radiant_projector` 改成 `minecraft:block/orientable`（新增 `_side`、`_top`）。正面（鏡片）朝 `FACING`，也就是光束射出的方向。blockstate 原本就依 FACING 旋轉。
- `stabilizing_gate`、`unstable_wall` 是 translucent：閘門的能量場 alpha 150～205、外框不透明；不穩定牆是對角彩虹帶（週期 16，平鋪無縫），alpha 170～230。
- `energy_conduit` 的十字導管貫穿整格，相鄰的導管方塊會接成一條線。

## 檢核

- 執行 `inspect_vanilla_texture.py`：Prisma 用 `--kind chiseled`（框線是刻意的直線），節點用 `--kind block`。第二批的警告數大多比原檔少；`node_res_perfect_snowflake` 和原版 `packed_ice` 一樣是 2 條。
- 執行 `inspect_model_uv.py`：34 個節點模型加上 2 個 orientable 模型，問題 0。
