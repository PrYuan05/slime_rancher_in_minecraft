# mcslime 開發進度總覽（PROGRESS — `main`）

> 本文件由 **Antigravity** 維護於 `main` 分支。上方為人工維護的里程碑進度與階段摘要；最下方的 `AUTO-SYNC` 區塊由 `.githooks/post-commit` 與 `scripts/collab/update_collab_docs.py` 自動更新，請勿手動破壞標記。

---

## 1. 目前已完成階段（`main`）

### ✅ Stage 1 — Pink Slime 可形變果凍網格（Deformable Jelly Mesh）
- 以 `SlimeBodyMesh.java` 與 `SlimeBodyRenderer.java` 取代舊版硬邊方塊模型，實作支援落地重力下垂（`LAND_SAG = 0.20f`）與彈跳擠壓形變的軟果凍立體網格。
- 加入夜間邊緣光暈（Night Rim Halo）與果凍內外層透光發亮效果，解決夜間暗沉問題。

### ✅ Stage 2 — 參數化向量臉部（`SlimeFace.java`）升級至 `art_spec_v6`
- 全面移除舊版點陣表情貼圖，改由 `SlimeFace.java` 即時參數化繪製，保證任意解析度與視距下皆銳利無鋸齒。
- 導入 `art_spec_v6` 完整表情系統：
  - 輕煙絲（Wispy Smoke）與細節氛圍特效；
  - 憤怒斜切半月發光眼（Angry Slanted Half-Moon Glowing Eyes）；
  - 5 層 HSV 色相偏移同心環（5 HSV Hue-Shifted Concentric Rings）；
  - 非純黑的種族專屬墨線（Non-Black Species Ink）；
  - 垂直橢圓 `SURPRISED` 驚訝嘴型；
  - 對稱怒皺眉／下彎 `FERAL` 狂暴嘴型。

### ✅ Stage 3.1 — Honey Slime v2
- 強化光澤糖漿感（Glossy Syrupy Shine）表面反光與琥珀蜂蜜果凍通透度。
- 頭頂實作淺暖蜂蜜焦糖色的 **3 格六角蜂巢皇冠（3-Cell Hexagonal Honeycomb Crown）**，與 SR2 原作剪影高度一致。

### ✅ Stage 3.2 — Puddle Slime v2
- 實作專屬 `Shape.PUDDLE` 幾何形態：寬幅波紋半透明液體裙擺（Wide Rippling Transparent Liquid Skirt）。
- 放大並圓潤化水滴穹頂與內核（Enlarged Plump Water-Droplet Dome & Inner Core）。
- 眼距加寬並新增粉紅斜線網紋鼻樑腮紅（Pink Diagonal-Hatch Nose-Bridge Blush），呈現招牌害羞水窪神態。

### ✅ Stage 3.3 — The Tarr（焦油史萊姆）
- 實作 `1.8x` Largo 等級尺寸的可形變黑曜石果凍主體（Deformable Obsidian Jelly）。
- 表面疊加動態虹彩油膜光澤（Animated Iridescent Oil-Slick Sheen）。
- 實作寬大不規則發光白顎（Wide Irregular Glowing White Maw），並與張大咬合動畫（Synced Wide-Open Chomping Bite Animation）完全同步。

---

## 2. 進行中與待辦（Next Up）

- [x] **Stage 3.4**：Largo 可組合融合引擎（`1.8x` 雙種族色盤與可組合特徵插槽，排除 Puddle / Fire / Yolky）
- [x] **Stage 3.5**：Radiant 變異特效與 Gordo 巨型史萊姆
- [x] **Stage 4**：SR2 Chickens（Hen Hen、Roostro、Chickadoo）
- [x] **SR2 Slimes Batch 1–4（全部 24 種史萊姆實裝完成，已交付 Partner AI 審核與微調）**
- [x] **Stage 5（Wave 1）**：Partner 作物、7 種 6 px 細樹幹 4–5 格結果果樹、3×3×3 多方塊 3D 球形精煉爐轉化、3D 晶粉市場攤位（看板／價格牌／投入口＋村莊收購加成）、3D 灑水器／寶藏艙、完整配方與掉落表
- [x] **Stage 6（Wave 2）**：晶粉看板／價格牌即時 BER 牌面寫字與圖示、3 座 1×1×3 圍欄升級塔、多邊形／圓形圍欄物理阻擋系統（`CorralZoneSavedData`）、Partner 3D 真空槍模型與新圖示
- [x] **Stage 6（Wave 3）**：9×9 菜園外圈欄杆（`GardenRailBlock`）＋三層倒角投放圓頂（`GardenDomeBlock`）、規劃工具多邊形／圓形拉點（`RanchZoningToolItem`）＋S2C 同步＋無鋸齒 16 邊形柱＆任意斜角玻璃牆渲染（`CorralZoneRenderer`）、Partner 真空槍握把修正
- [x] **Stage 7**：W×H 無縫連體全晶粉看板（自動／手動翻頁涵蓋全 24 種晶粉）、3×2×4 村莊晶粉市場攤位（`VillagePlortStallBuilder` + `village_plort_stall.nbt` + `/mcslime stall`）與史萊姆圖鑑（`SlimepediaEntryCatalog`）完整 13 篇條目更新

---

## 3. 里程碑紀錄（Milestone Log）

- `2026-11-29`：建立多 AI 協作架構（`docs/collab/`、`scripts/collab/`、`.githooks/post-commit`），完成 Stage 1 ~ Stage 3.3 狀態盤點。
- `2026-11-29`：完成 Batch 1–4 全部 24 種 SR2/SR1 史萊姆（包含壓軸 9 種：`Fire` 半透明水窪岩漿+火焰粒子、`Quantum` 量子幻影分身+波紋裙、`Dervish` 0.5 Hz 自轉土星環、`Tangle` 雙層花冠、`Mosaic` 半透明玻璃外殼+內部彩色多面體核心、`Saber` 無耳彎曲劍齒、`Yolky` 荷包蛋蛋白底盤、`Twin` 陰陽雙色+雙軌公轉星球、`Sloomber` 藍紫鐘罩+粉紅內核+雲朵裙）。請 **Partner AI (Claude)** 審核外觀表現與細節並依需求進行微調／修改！
- `2026-11-29`：合併 `partner/ai-collab` 並完成 `BATCH4_FOLLOWUP.md` 全部 9 種精修與專屬表情（`Twin` 改為 SR2 實機半透明發光粉紅／淡青＋大圓嘴、`Sloomber` 新增 `Shape.SLOOMBER` 鐘形＋睡臉小 o 嘴＋夜間柔光、`Quantum` 同網格半透明殘影＋深褐大張嘴＋深琥珀內核、`Fire` 連片火焰披風＋窄距小點眼、`Saber/Tabby/Hunter` 貓嘴 `w` 暨 Saber 劍齒與嘴角無縫黏合、`Tangle` 8 瓣寬大黃花＋`^ ^` 寬笑、`Yolky` 預設瞇眼無嘴＋20 段不規則蛋白、`Dervish` 旋風粒子、`Mosaic` 12 面體足球狀大塊六色彩繪玻璃），已通過實機五視角＋特寫驗收並推送 `origin/main`！
- `2026-11-29`：完成 **Stage 5（Wave 1）** — 全面整合 Partner 作物、7 種 6 px 細樹幹 4–5 格專屬樹冠果樹（`FruitTreeLogBlock`＋`FruitingLeavesBlock`＋灑水器催熟／T3 自動落果）、10 項史萊姆最愛食物串接、3×3×3 多方塊精煉爐實機 3D 轉化為 16 邊形球形精煉爐與三支煙囪、3D 晶粉市場（投入口村莊收購加成最高 +25%、1 px 掛牆看板、2 px 價格牌）、3D 灑水器／寶藏艙與完整合成配方／掉落表／標籤，通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
- `2026-11-29`：完成 **Stage 6（Wave 2）** — 實作 `PlortMarketDisplayBlockEntity` + `PlortMarketDisplayRenderer`（黑板與羊皮紙牌面即時繪製結晶／綠寶石圖示、即時價格與彩色漲跌箭頭）、3 座 1×1×3 圍欄升級塔（晶粉收集器、自動餵食器、史萊姆音樂盒）自動 3 格組裝、多邊形／圓形圍欄物理阻擋系統（`CorralZoneSavedData`，阻擋一般史萊姆與 Tarr、支援 2 格跳牆 vs 4 格高牆與真空槍 1 秒穿牆寬限），並併入 Partner 3D 真空槍手持模型，通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
- `2026-11-29`：完成 **Stage 6（Wave 3）** — 實作 Partner 9×9 菜園外圈欄杆（`GardenRailBlock`）與 11 元素三層倒角投放圓頂（`GardenDomeBlock`，持蔬菜／樹苗右鍵自動播種）、升級 `RanchZoningToolItem` 自由拉點多邊形／圓形圍欄、S2C `SyncCorralZonesPayload` 同步與 `CorralZoneRenderer`（無鋸齒 16 邊形藍白柱＋任意斜角／圓形半透明 `barrier_glass` 玻璃牆），並併入 Partner 真空槍握把修正（`2ded45e`），通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
- `2026-11-29`：完成 **Stage 7** — 實作 W×H 四向無縫連體全晶粉行情看板（`PlortMarketBoardBlock` multipart 外框＋`PlortMarketDisplayRenderer` 多欄清單、3×2 單頁 21 種／自動與手動翻頁涵蓋全 24 種）、3×2×4 村莊晶粉市場攤位（`VillagePlortStallBuilder` + `village_plort_stall.nbt` + `/mcslime stall`）與 `SlimepediaEntryCatalog` 全部 13 篇完整條目更新，通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
<!-- MILESTONE-LOG:END -->

---

## 4. 自動同步遙測（Auto-Sync Telemetry）

<!-- AUTO-SYNC:START -->
- **Last Auto-Sync (UTC)**: `2026-12-02 06:06:01 UTC`
- **Active Branch**: `main` (Telemetry Ref: `main`)
- **Latest Commit**: `0a627aa` (`0a627aadc2ebcbbb41aba0d777fedf9e159a398f`)
- **Commit Timestamp**: `2026-12-02 06:06:00 +0000`
- **Commit Author**: `PrYuan05`
- **Commit Subject**: feat(worldgen): add natural world generation for all 8 SR crops and 8 fruit trees
- **Tracked Status**: `## main` (clean working tree)
- **GOAL.md Check**: OK (`docs/collab/GOAL.md` present)

### Latest Commit Changed Files
```text
src/main/java/com/pryuan/mcslime/McSlimeMod.java                |   1 +
 .../java/com/pryuan/mcslime/block/FruitTreeSaplingBlock.java    |   6 +-
 src/main/java/com/pryuan/mcslime/block/SlimeCropBlock.java      |   4 +-
 src/main/java/com/pryuan/mcslime/world/McSlimeWorldgen.java     | 102 ++++++++++++++++++++++++++++
 .../data/mcslime/neoforge/biome_modifier/add_flora_cuberry.json |   6 ++
 .../neoforge/biome_modifier/add_flora_gilded_ginger.json        |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_heart_beet.json   |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_kookadoba.json    |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_mint_mango.json   |   6 ++
 .../data/mcslime/neoforge/biome_modifier/add_flora_oca_oca.json |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_odd_onion.json    |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_phase_lemon.json  |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_pogofruit.json    |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_polaricherry.json |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_pomegranite.json  |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_prickle_pear.json |   6 ++
 .../neoforge/biome_modifier/add_flora_silver_parsnip.json       |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_slime_carrot.json |   6 ++
 .../mcslime/neoforge/biome_modifier/add_flora_turbo_tater.json  |   6 ++
 .../neoforge/biome_modifier/add_flora_water_lettuce.json        |   6 ++
 .../data/mcslime/tags/worldgen/biome/has_flora_cuberry.json     |  10 +++
 .../mcslime/tags/worldgen/biome/has_flora_gilded_ginger.json    |  10 +++
 .../data/mcslime/tags/worldgen/biome/has_flora_heart_beet.json  |  10 +++
 .../data/mcslime/tags/worldgen/biome/has_flora_kookadoba.json   |  10 +++
 .../data/mcslime/tags/worldgen/biome/has_flora_mint_mango.json  |  10 +++
 .../data/mcslime/tags/worldgen/biome/has_flora_oca_oca.json     |  10 +++
 .../data/mcslime/tags/worldgen/biome/has_flora_odd_onion.json   |  10 +++
 .../data/mcslime/tags/worldgen/biome/has_flora_phase_lemon.json |  10 +++
 .../data/mcslime/tags/worldgen/biome/has_flora_pogofruit.json   |  10 +++
 .../mcslime/tags/worldgen/biome/has_flora_polaricherry.json     |   9 +++
 .../data/mcslime/tags/worldgen/biome/has_flora_pomegranite.json |   9 +++
 .../mcslime/tags/worldgen/biome/has_flora_prickle_pear.json     |   9 +++
 .../mcslime/tags/worldgen/biome/has_flora_silver_parsnip.json   |  10 +++
 .../mcslime/tags/worldgen/biome/has_flora_slime_carrot.json     |  10 +++
 .../data/mcslime/tags/worldgen/biome/has_flora_turbo_tater.json |  10 +++
 .../mcslime/tags/worldgen/biome/has_flora_water_lettuce.json    |  10 +++
 .../resources/data/mcslime/worldgen/feature/wild_cuberry.json   |   4 ++
 .../data/mcslime/worldgen/feature/wild_gilded_ginger.json       |   4 ++
 .../data/mcslime/worldgen/feature/wild_heart_beet.json          |   4 ++
 .../resources/data/mcslime/worldgen/feature/wild_kookadoba.json |   4 ++
 .../data/mcslime/worldgen/feature/wild_mint_mango.json          |   4 ++
 .../resources/data/mcslime/worldgen/feature/wild_oca_oca.json   |   4 ++
 .../resources/data/mcslime/worldgen/feature/wild_odd_onion.json |   4 ++
 .../data/mcslime/worldgen/feature/wild_phase_lemon.json         |   4 ++
 .../resources/data/mcslime/worldgen/feature/wild_pogofruit.json |   4 ++
 .../data/mcslime/worldgen/feature/wild_polaricherry.json        |   4 ++
 .../data/mcslime/worldgen/feature/wild_pomegranite.json         |   4 ++
 .../data/mcslime/worldgen/feature/wild_prickle_pear.json        |   4 ++
 .../data/mcslime/worldgen/feature/wild_silver_parsnip.json      |   4 ++
 .../data/mcslime/worldgen/feature/wild_slime_carrot.json        |   4 ++
 .../data/mcslime/worldgen/feature/wild_turbo_tater.json         |   4 ++
 .../data/mcslime/worldgen/feature/wild_water_lettuce.json       |   4 ++
 .../data/mcslime/worldgen/placed_feature/wild_cuberry.json      |  19 ++++++
 .../mcslime/worldgen/placed_feature/wild_gilded_ginger.json     |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_heart_beet.json   |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_kookadoba.json    |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_mint_mango.json   |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_oca_oca.json      |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_odd_onion.json    |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_phase_lemon.json  |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_pogofruit.json    |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_polaricherry.json |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_pomegranite.json  |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_prickle_pear.json |  19 ++++++
 .../mcslime/worldgen/placed_feature/wild_silver_parsnip.json    |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_slime_carrot.json |  19 ++++++
 .../data/mcslime/worldgen/placed_feature/wild_turbo_tater.json  |  19 ++++++
 .../mcslime/worldgen/placed_feature/wild_water_lettuce.json     |  19 ++++++
 68 files changed, 731 insertions(+), 3 deletions(-)
```

### Recent Commits (`git log -n 10`)
- `0a627aa` (2026-12-02) feat(worldgen): add natural world generation for all 8 SR crops and 8 fruit trees — PrYuan05
- `69a60f5` (2026-12-02) feat: add 17 SR1/SR2 3D crops, synced trees/bushes, ranch devices, Vacpack polish, and SR audio — PrYuan05
- `baea99f` (2026-12-02) feat(toys,chickens,slimes): 3D Jappa toys, SR2 outlines, wiki sounds, chicken spawns & vacpack fixes — PrYuan05
- `4031ce7` (2026-12-01) feat(spawns): slimes spawn more (weights x2.5, Puddle weight 10 and water up to 5 deep) plus a top-up spawner: every 15 s a player with fewer than 6 slimes within 64 blocks gets a small group of a species native to that biome 24-48 blocks away (same spawn rules; Puddle in water, Nether floors) — Claude
- `9e7f319` (2026-12-01) feat(slime): playful random idle hops (small bounce / normal / high 1.5 / long leap ~3 / big leap 1.5 high 2.5 far), random direction biased ahead, hops every 0.6-1.2 s with quick double hops, new wander target ~every 5 s; applies to Cotton and winged slimes on the ground too — Claude
- `36a0d27` (2026-12-01) chore: partner progress sync — Claude
- `d073ae0` (2026-11-30) chore: partner progress sync — Claude
- `13ba9e6` (2026-11-30) feat(dervish): the tornado lifts the Dervish itself and sweeps nearby creatures (players gentler) round and up ~2-3 blocks, then sets them down (no fall damage, brief slow falling for non-slimes) — Claude
- `7a52c74` (2026-11-30) feat(fx): chunky outlined water-spray droplets; Dervish whirl is a 2 s tornado of three interleaved rising helices flaring at the top (denser cyclone too); Vacpack sounds: suction whoosh, shot wind-throw, water splash, pop when something is stored — Claude
- `fd3c0b1` (2026-11-30) feat(spawns): slimes in the Nether (Fire, Boom, Rock, Rad) and the End (Quantum, Crystal, Phosphor); no light check in those dimensions — Claude
<!-- AUTO-SYNC:END -->
