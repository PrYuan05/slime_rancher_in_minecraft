# 世界生成用到的模組方塊：用途與材質問題（2026-12-09）

依據：`TerrainKitBuilder` 的調色盤（後寫的覆蓋先寫的）、`TerrainKits` 各島地形、`GlacierSkyline`／`IceSculpture`、`SpawnPlateau`、
`LabyrinthChunkGenerator`／`ArchKit`、`data/mcslime/worldgen` 與結構 NBT。

每座島一張材質總表（每張貼圖平鋪 3×3，下方的「雜」是雜訊值）：`run/block_audit/1_彩虹原野.png` … `5_灰色迷宮.png`。
「雜」是相鄰像素的平均亮度差。原版參考值：石頭 3.9、沙 4.5、方解石 5.2、草頂 8.3、泥土 10.3、橡樹葉 11.3、
櫻花葉 11.5、雲杉葉 16.9。

---

## 一、生成時不符合設定（已修，`paint_worldgen_fixes.py` 與 13 個新方塊）

1–7 都已修正：刪掉蓋回原版的兩行；星光改用 `ss_pink_tuft`／`ss_blue_tuft`／`ss_dune_tuft`、`ss_golden_sand`、`ss_sandstone`（含 `_amber`、`_rose`）、`ss_cave_rock`；粉雪崖改用 `pb_spire_leaves`、`pb_frost_shrub`、`pb_frost_flower`；彩虹原野改用 `rf_bonsai_log`、`rf_cypress_log`；星光草底面改成 `ss_white_rock`；`ruby_grass_block_side` 重畫。下表保留當初的問題紀錄。

| # | 問題 | 影響的地方 | 建議 |
|---|---|---|---|
| 1 | `ev_amber_tuft`（琥珀乾草叢）**從來沒有被生成**。調色盤第 207–208 行把乾草、枯灌木指到它，但第 249–250 行又指回原版 `short_dry_grass`、`dead_bush`，後寫的蓋掉前面的。 | 熔岩谷現在是原版乾草與枯灌木；星光海濱的金色草叢是原版乾草。 | 刪掉第 249–250 行。星光海濱另外畫偏金的 `ss_dune_tuft`。 |
| 2 | 星光海濱的草毯、北端短草用 `rainbow_short_grass`。它會依位置染成彩虹色。 | 星光海濱草地上一片片薄荷綠、青綠的草叢，不是粉、藍色。 | 新增星光專用的粉／藍草叢，或改用不染色的草叢。 |
| 3 | 粉雪崖借用熔岩谷的暖色植物：`ember_cypress_leaves`（尖塔樹冠）、`ember_red_shrub`（綠洲灌木）、`ember_spike_flower`（綠洲花）。 | 雪地裡出現金橘、暗紅色。 | 各畫一張粉雪崖的冷色版。 |
| 4 | 彩虹原野盆景巨樹的樹幹用 `polaricherry_log`（粉雪崖果樹原木），柏樹樹幹用 `cuberry_log`（果樹原木）。 | 彩虹原野的盆景樹、柏樹。 | 畫彩虹原野專用的樹幹（玫瑰褐盆景幹、柏樹幹）。 |
| 5 | 星光海濱北端借用其他島的方塊：金沙用 `sr2_sand`，砂岩色帶用 `ember_clay_red`／`ember_clay_yellow`，海蝕洞用 `sr2_soft_rock_dark`。 | 星光海濱北端金沙地、海蝕洞。 | 已列在 `texture_todo.md` 四-B：`ss_golden_sand`、星光金黃砂岩兩色。 |
| 6 | 星光草方塊的底面還是棕色的 `starlight_dirt`。側面已經改成淡色岩石，底面沒跟著改。 | 從下面看懸空的草（崖邊、洞頂）。 | 底面改用 `ss_white_rock` 或新的淡色岩。 |
| 7 | `ruby_grass_block` 側面幾乎全是棕土，只有最上面一條紅線。這跟熔岩谷草側面原本的問題一樣：一格台階就像直切的等高線。 | 粉雪崖溫泉綠洲。 | 草皮垂下 9–14 列、下緣參差（照熔岩谷草側面的做法）。 |

## 二、材質太雜亂（雜訊明顯高於同類原版）

| 方塊 | 用在哪 | 雜 | 對照原版 | 問題 |
|---|---|---|---|---|
| `ember_grass`（頂／側） | 熔岩谷全島草地 | 19.6／16.1 | 草頂 8.3 | 紅橘單點噴點，遠看像雜訊 |
| `ember_teal_grass`（頂／側） | 熔岩谷北側草地 | 15.7／13.8 | 草頂 8.3 | 同上 |
| `starlight_blue_grass`（頂） | 星光海濱藍側草地 | 20.2 | 草頂 8.3 | 藍白單點噴點；粉紅側 12.7 也偏高 |
| `starlight_blue_leaves` | 星光藍側樹冠 | 20.5 | 櫻花葉 11.5 | 噴點加上網格狀暗線 |
| `starlight_pink_leaves` | 星光粉紅側樹冠 | 15.4 | 櫻花葉 11.5 | 偏碎 |
| `ember_cypress_leaves` | 熔岩谷柏樹、粉雪崖尖塔樹 | 19.6 | 杜鵑葉 6.7 | 黃黑碎點 |
| `aurora_pine_leaves` | 粉雪崖極光松 | 23.3 | 雲杉葉 16.9 | 彩色碎紙花，是整份表裡最雜的一張 |
| `redwood_leaves` | 粉雪崖巨木 | 18.2 | 雲杉葉 16.9 | 綠藍碎點 |
| `ss_blue_rock`／`ss_cyan_rock` | 星光藍側岩石 | 14.7／16.6 | 石頭 3.9 | 魚鱗圓坑太密、太亮；粉紅、洋紅 11.6 也偏高 |
| `frozen_stone` | 粉雪崖主岩層 | 12.7 | 深板岩 6.5 | 白點碎塊，看不出設定卡要的水平層理 |
| `ev_magma_crack` | 熔岩谷火山高地岩板 | 13.0 | — | **不符設定**：設定卡寫「不要蜂巢」，現在是整齊的六角蜂巢格 |
| `ev_palm_log` | 熔岩谷棕櫚樹幹 | 15.1 | 叢林原木 | 葉痕環太密、太亮 |
| `aurora_pine_log`（側／頂） | 粉雪崖極光松 | 11.9／15.0 | 雲杉原木 3.6 | 樹皮直條雜點；頂面方格太硬 |
| `ash_layer` | 熔岩谷地面灰燼層 | 9.8 | — | 黑白胡椒鹽噴點 |
| `rf_cypress_leaves` | 彩虹原野柏樹 | 11.3 | 杜鵑葉 6.7 | 偏碎（設定是「細密鱗片，透空少」） |

其他看起來偏硬或像圖案的（雜訊不高，但平鋪後會看到重複格線）：
- `giant_lilypad`：斜格線，像磁磚。
- `cracked_ground_ice`：龜裂格子太規則。
- `labyrinth_void_crack`：鋸齒裂縫每格一樣。
- `cuberry_log`：深藍直條紋，和葉子不搭。

## 三、目前沒問題的

- 彩虹原野：`sr2_soft_rock` 三色、`sr2_sand`、`sr2_sandstone`、`rf_coral_rock` 兩色、`gordo_geyser`。
- 熔岩谷：`ember_clay` 三色、`ember_boulder_rock` 兩色、`ember_ash_rock`、`ev_amber_glow`、各種花。
- 星光海濱：`ss_white_rock`、兩種沙、`ss_mangrove_wood`、遺跡石五種、`ss_star_glow`、各種菇與花。
- 粉雪崖：`sr2_snow`、`icy_glacier_stone`、冰川冰系列、`aurora_flower`、`aurora_bridge`。
- 灰色迷宮：磚、青銅、鋼、雲。

## 四、生成時也會放、但不在地形材質範圍的方塊

這些依規則不改材質，只列出來：
- 出生平台：`story_portal`、`guide_beacon`。
- 野生作物、果樹苗、資源點（各島）：`*_crop`、`*_sapling`、`resource_node_*`。
- 果樹的果實與花：`*_fruit`、`*_blossom`，跟在樹葉上。
- Gordo 神龕：`treasure_pod`。
- 村莊市集攤位：`plort_*`。
- 灰色迷宮的機關：`harmonizer_*`、`energy_conduit`、`light_orb`、`light_source`、`prisma_*`、`radiant_projector`、
  `shadow_sundial_door`、`stabilizing_gate`、`unstable_wall`、`plort_door`。
