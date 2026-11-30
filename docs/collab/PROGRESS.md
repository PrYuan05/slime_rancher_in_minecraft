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
- [ ] **Stage 6（Wave 3）**：9×9 菜園外圈欄杆＋投放圓頂、規劃工具拉點拖曳與圍欄玻璃牆 BER

---

## 3. 里程碑紀錄（Milestone Log）

- `2026-11-29`：建立多 AI 協作架構（`docs/collab/`、`scripts/collab/`、`.githooks/post-commit`），完成 Stage 1 ~ Stage 3.3 狀態盤點。
- `2026-11-29`：完成 Batch 1–4 全部 24 種 SR2/SR1 史萊姆（包含壓軸 9 種：`Fire` 半透明水窪岩漿+火焰粒子、`Quantum` 量子幻影分身+波紋裙、`Dervish` 0.5 Hz 自轉土星環、`Tangle` 雙層花冠、`Mosaic` 半透明玻璃外殼+內部彩色多面體核心、`Saber` 無耳彎曲劍齒、`Yolky` 荷包蛋蛋白底盤、`Twin` 陰陽雙色+雙軌公轉星球、`Sloomber` 藍紫鐘罩+粉紅內核+雲朵裙）。請 **Partner AI (Claude)** 審核外觀表現與細節並依需求進行微調／修改！
- `2026-11-29`：合併 `partner/ai-collab` 並完成 `BATCH4_FOLLOWUP.md` 全部 9 種精修與專屬表情（`Twin` 改為 SR2 實機半透明發光粉紅／淡青＋大圓嘴、`Sloomber` 新增 `Shape.SLOOMBER` 鐘形＋睡臉小 o 嘴＋夜間柔光、`Quantum` 同網格半透明殘影＋深褐大張嘴＋深琥珀內核、`Fire` 連片火焰披風＋窄距小點眼、`Saber/Tabby/Hunter` 貓嘴 `w` 暨 Saber 劍齒與嘴角無縫黏合、`Tangle` 8 瓣寬大黃花＋`^ ^` 寬笑、`Yolky` 預設瞇眼無嘴＋20 段不規則蛋白、`Dervish` 旋風粒子、`Mosaic` 12 面體足球狀大塊六色彩繪玻璃），已通過實機五視角＋特寫驗收並推送 `origin/main`！
- `2026-11-29`：完成 **Stage 5（Wave 1）** — 全面整合 Partner 作物、7 種 6 px 細樹幹 4–5 格專屬樹冠果樹（`FruitTreeLogBlock`＋`FruitingLeavesBlock`＋灑水器催熟／T3 自動落果）、10 項史萊姆最愛食物串接、3×3×3 多方塊精煉爐實機 3D 轉化為 16 邊形球形精煉爐與三支煙囪、3D 晶粉市場（投入口村莊收購加成最高 +25%、1 px 掛牆看板、2 px 價格牌）、3D 灑水器／寶藏艙與完整合成配方／掉落表／標籤，通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
- `2026-11-29`：完成 **Stage 6（Wave 2）** — 實作 `PlortMarketDisplayBlockEntity` + `PlortMarketDisplayRenderer`（黑板與羊皮紙牌面即時繪製結晶／綠寶石圖示、即時價格與彩色漲跌箭頭）、3 座 1×1×3 圍欄升級塔（晶粉收集器、自動餵食器、史萊姆音樂盒）自動 3 格組裝、多邊形／圓形圍欄物理阻擋系統（`CorralZoneSavedData`，阻擋一般史萊姆與 Tarr、支援 2 格跳牆 vs 4 格高牆與真空槍 1 秒穿牆寬限），並併入 Partner 3D 真空槍手持模型，通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
<!-- MILESTONE-LOG:END -->

---

## 4. 自動同步遙測（Auto-Sync Telemetry）

<!-- AUTO-SYNC:START -->
- **Last Auto-Sync (UTC)**: `2026-11-29 18:50:09 UTC`
- **Active Branch**: `main` (Telemetry Ref: `main`)
- **Latest Commit**: `33542cc` (`33542ccfc52f021959cddcf4aa0f21f142f2904c`)
- **Commit Timestamp**: `2026-11-29 18:50:08 +0000`
- **Commit Author**: `PrYuan05`
- **Commit Subject**: feat(stage5): integrate Partner crops, slender 4-5b fruit trees, 3D spherical Refinery transformation, 3D Plort Market/Sprinkler/TreasurePod & recipes/loot tables
- **Tracked Status**: `## main` (clean working tree)
- **GOAL.md Check**: OK (`docs/collab/GOAL.md` present)

### Latest Commit Changed Files
```text
docs/collab/PROGRESS.md                                         |  607 +-
 src/main/java/com/pryuan/mcslime/block/DynamicZoneBlock.java    |    2 +-
 .../java/com/pryuan/mcslime/block/DynamicZoneBlockEntity.java   |    9 +
 src/main/java/com/pryuan/mcslime/block/FruitTreeLogBlock.java   |   33 +
 .../java/com/pryuan/mcslime/block/FruitTreeSaplingBlock.java    |  177 +-
 src/main/java/com/pryuan/mcslime/block/FruitingLeavesBlock.java |   88 +
 src/main/java/com/pryuan/mcslime/block/PlortIntakeBlock.java    |  131 +
 .../java/com/pryuan/mcslime/block/PlortMarketBoardBlock.java    |   61 +-
 src/main/java/com/pryuan/mcslime/block/PlortPriceSignBlock.java |  112 +
 src/main/java/com/pryuan/mcslime/block/RefineryBlock.java       |  314 +-
 src/main/java/com/pryuan/mcslime/block/RefineryPartBlock.java   |  112 +
 src/main/java/com/pryuan/mcslime/block/TreasurePodBlock.java    |    2 +-
 src/main/java/com/pryuan/mcslime/client/StageCaptureHelper.java |  113 +-
 src/main/java/com/pryuan/mcslime/registry/McSlimeBlocks.java    |   79 +-
 .../java/com/pryuan/mcslime/registry/McSlimeCreativeTabs.java   |   26 +
 src/main/java/com/pryuan/mcslime/registry/McSlimeItems.java     |   40 +
 src/main/java/com/pryuan/mcslime/slime/SlimeFoodRegistry.java   |   20 +-
 src/main/java/com/pryuan/mcslime/slime/SlimeSpecies.java        |   20 +-
 .../resources/assets/mcslime/blockstates/cuberry_leaves.json    |  207 +
 src/main/resources/assets/mcslime/blockstates/cuberry_log.json  |   16 +
 .../resources/assets/mcslime/blockstates/cuberry_sapling.json   |    7 +
 .../resources/assets/mcslime/blockstates/heart_beet_crop.json   |   72 +
 .../resources/assets/mcslime/blockstates/mint_mango_leaves.json |  207 +
 .../resources/assets/mcslime/blockstates/mint_mango_log.json    |   16 +
 .../assets/mcslime/blockstates/mint_mango_sapling.json          |    2 +-
 src/main/resources/assets/mcslime/blockstates/oca_oca_crop.json |   72 +
 .../resources/assets/mcslime/blockstates/odd_onion_crop.json    |   72 +
 .../assets/mcslime/blockstates/phase_lemon_leaves.json          |  207 +
 .../resources/assets/mcslime/blockstates/phase_lemon_log.json   |   16 +
 .../assets/mcslime/blockstates/phase_lemon_sapling.json         |    7 +
 src/main/resources/assets/mcslime/blockstates/plort_intake.json |   20 +
 .../assets/mcslime/blockstates/plort_market_board.json          |   19 +-
 .../resources/assets/mcslime/blockstates/plort_price_sign.json  |   20 +
 .../resources/assets/mcslime/blockstates/pogofruit_leaves.json  |  207 +
 .../resources/assets/mcslime/blockstates/pogofruit_log.json     |   16 +
 .../resources/assets/mcslime/blockstates/pogofruit_sapling.json |    2 +-
 .../assets/mcslime/blockstates/polaricherry_leaves.json         |  207 +
 .../resources/assets/mcslime/blockstates/polaricherry_log.json  |   16 +
 .../assets/mcslime/blockstates/polaricherry_sapling.json        |    7 +
 .../assets/mcslime/blockstates/pomegranite_leaves.json          |  207 +
 .../resources/assets/mcslime/blockstates/pomegranite_log.json   |   16 +
 .../assets/mcslime/blockstates/pomegranite_sapling.json         |    7 +
 .../assets/mcslime/blockstates/prickle_pear_leaves.json         |  207 +
 .../resources/assets/mcslime/blockstates/prickle_pear_log.json  |   16 +
 .../assets/mcslime/blockstates/prickle_pear_sapling.json        |    7 +
 src/main/resources/assets/mcslime/blockstates/refinery.json     |   35 +-
 .../resources/assets/mcslime/blockstates/refinery_base.json     |   60 +
 .../resources/assets/mcslime/blockstates/refinery_casing.json   |   60 +
 .../assets/mcslime/blockstates/silver_parsnip_crop.json         |   72 +
 .../assets/mcslime/blockstates/water_lettuce_crop.json          |   86 +-
 src/main/resources/assets/mcslime/items/cuberry.json            |    6 +
 src/main/resources/assets/mcslime/items/cuberry_log.json        |    6 +
 src/main/resources/assets/mcslime/items/cuberry_sapling.json    |    6 +
 src/main/resources/assets/mcslime/items/heart_beet.json         |    6 +
 src/main/resources/assets/mcslime/items/mint_mango.json         |    2 +-
 src/main/resources/assets/mcslime/items/mint_mango_log.json     |    6 +
 src/main/resources/assets/mcslime/items/mint_mango_sapling.json |    2 +-
 src/main/resources/assets/mcslime/items/moondew_nectar.json     |    6 +
 src/main/resources/assets/mcslime/items/oca_oca.json            |    6 +
 src/main/resources/assets/mcslime/items/odd_onion.json          |    6 +
 src/main/resources/assets/mcslime/items/phase_lemon.json        |    6 +
 src/main/resources/assets/mcslime/items/phase_lemon_log.json    |    6 +
 .../resources/assets/mcslime/items/phase_lemon_sapling.json     |    6 +
 src/main/resources/assets/mcslime/items/plort_intake.json       |    6 +
 src/main/resources/assets/mcslime/items/plort_market_board.json |    2 +-
 src/main/resources/assets/mcslime/items/plort_price_sign.json   |    6 +
 src/main/resources/assets/mcslime/items/pogofruit.json          |    2 +-
 src/main/resources/assets/mcslime/items/pogofruit_log.json      |    6 +
 src/main/resources/assets/mcslime/items/pogofruit_sapling.json  |    2 +-
 src/main/resources/assets/mcslime/items/polaricherry.json       |    6 +
 src/main/resources/assets/mcslime/items/polaricherry_log.json   |    6 +
 .../resources/assets/mcslime/items/polaricherry_sapling.json    |    6 +
 src/main/resources/assets/mcslime/items/pomegranite.json        |    6 +
 src/main/resources/assets/mcslime/items/pomegranite_log.json    |    6 +
 .../resources/assets/mcslime/items/pomegranite_sapling.json     |    6 +
 src/main/resources/assets/mcslime/items/prickle_pear.json       |    6 +
 src/main/resources/assets/mcslime/items/prickle_pear_log.json   |    6 +
 .../resources/assets/mcslime/items/prickle_pear_sapling.json    |    6 +
 src/main/resources/assets/mcslime/items/refinery.json           |    2 +-
 src/main/resources/assets/mcslime/items/refinery_base.json      |    6 +
 src/main/resources/assets/mcslime/items/refinery_casing.json    |    6 +
 src/main/resources/assets/mcslime/items/silver_parsnip.json     |    6 +
 src/main/resources/assets/mcslime/lang/en_us.json               |   50 +-
 src/main/resources/assets/mcslime/lang/zh_tw.json               |   50 +-
 .../assets/mcslime/models/block/cuberry_leaves_stage0_0.json    |   87 +
 .../assets/mcslime/models/block/cuberry_leaves_stage1_0.json    |  133 +
 .../assets/mcslime/models/block/cuberry_leaves_stage1_1.json    |  133 +
 .../assets/mcslime/models/block/cuberry_leaves_stage1_2.json    |  110 +
 .../assets/mcslime/models/block/cuberry_leaves_stage1_3.json    |  133 +
 .../assets/mcslime/models/block/cuberry_leaves_stage2_0.json    |  291 +
 .../assets/mcslime/models/block/cuberry_leaves_stage2_1.json    |  291 +
 .../assets/mcslime/models/block/cuberry_leaves_stage2_2.json    |  291 +
 .../assets/mcslime/models/block/cuberry_leaves_stage2_3.json    |  291 +
 .../assets/mcslime/models/block/cuberry_leaves_stage3_0.json    |  291 +
 .../assets/mcslime/models/block/cuberry_leaves_stage3_1.json    |  427 ++
 .../assets/mcslime/models/block/cuberry_leaves_stage3_2.json    |  291 +
 .../assets/mcslime/models/block/cuberry_leaves_stage3_3.json    |  427 ++
 src/main/resources/assets/mcslime/models/block/cuberry_log.json |   78 +
 .../resources/assets/mcslime/models/block/cuberry_sapling.json  |    7 +
 .../assets/mcslime/models/block/heart_beet_crop_stage0.json     |  143 +
 .../assets/mcslime/models/block/heart_beet_crop_stage1.json     |  143 +
 .../assets/mcslime/models/block/heart_beet_crop_stage2.json     |  202 +
 .../assets/mcslime/models/block/heart_beet_crop_stage3.json     |  202 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage0_0.json |   87 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage1_0.json |  133 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage1_1.json |  133 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage1_2.json |  110 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage1_3.json |  133 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage2_0.json |  291 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage2_1.json |  291 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage2_2.json |  291 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage2_3.json |  291 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage3_0.json |  291 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage3_1.json |  427 ++
 .../assets/mcslime/models/block/mint_mango_leaves_stage3_2.json |  291 +
 .../assets/mcslime/models/block/mint_mango_leaves_stage3_3.json |  427 ++
 .../resources/assets/mcslime/models/block/mint_mango_log.json   |   78 +
 .../assets/mcslime/models/block/mint_mango_sapling.json         |    2 +-
 .../assets/mcslime/models/block/oca_oca_crop_stage0.json        |  143 +
 .../assets/mcslime/models/block/oca_oca_crop_stage1.json        |  143 +
 .../assets/mcslime/models/block/oca_oca_crop_stage2.json        |  202 +
 .../assets/mcslime/models/block/oca_oca_crop_stage3.json        |  320 +
 .../assets/mcslime/models/block/odd_onion_crop_stage0.json      |  143 +
 .../assets/mcslime/models/block/odd_onion_crop_stage1.json      |  143 +
 .../assets/mcslime/models/block/odd_onion_crop_stage2.json      |  202 +
 .../assets/mcslime/models/block/odd_onion_crop_stage3.json      |  202 +
 .../mcslime/models/block/phase_lemon_leaves_stage0_0.json       |   87 +
 .../mcslime/models/block/phase_lemon_leaves_stage1_0.json       |  133 +
 .../mcslime/models/block/phase_lemon_leaves_stage1_1.json       |  133 +
 .../mcslime/models/block/phase_lemon_leaves_stage1_2.json       |  110 +
 .../mcslime/models/block/phase_lemon_leaves_stage1_3.json       |  133 +
 .../mcslime/models/block/phase_lemon_leaves_stage2_0.json       |  291 +
 .../mcslime/models/block/phase_lemon_leaves_stage2_1.json       |  291 +
 .../mcslime/models/block/phase_lemon_leaves_stage2_2.json       |  291 +
 .../mcslime/models/block/phase_lemon_leaves_stage2_3.json       |  291 +
 .../mcslime/models/block/phase_lemon_leaves_stage3_0.json       |  291 +
 .../mcslime/models/block/phase_lemon_leaves_stage3_1.json       |  427 ++
 .../mcslime/models/block/phase_lemon_leaves_stage3_2.json       |  291 +
 .../mcslime/models/block/phase_lemon_leaves_stage3_3.json       |  427 ++
 .../resources/assets/mcslime/models/block/phase_lemon_log.json  |   78 +
 .../assets/mcslime/models/block/phase_lemon_sapling.json        |    7 +
 .../resources/assets/mcslime/models/block/plort_intake.json     |  194 +
 .../assets/mcslime/models/block/plort_market_board.json         |   80 +-
 .../resources/assets/mcslime/models/block/plort_price_sign.json |   78 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage0_0.json  |   87 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage1_0.json  |  133 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage1_1.json  |  133 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage1_2.json  |  110 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage1_3.json  |  133 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage2_0.json  |  291 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage2_1.json  |  291 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage2_2.json  |  291 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage2_3.json  |  291 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage3_0.json  |  291 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage3_1.json  |  427 ++
 .../assets/mcslime/models/block/pogofruit_leaves_stage3_2.json  |  291 +
 .../assets/mcslime/models/block/pogofruit_leaves_stage3_3.json  |  427 ++
 .../resources/assets/mcslime/models/block/pogofruit_log.json    |   78 +
 .../assets/mcslime/models/block/pogofruit_sapling.json          |    2 +-
 .../mcslime/models/block/polaricherry_leaves_stage0_0.json      |   87 +
 .../mcslime/models/block/polaricherry_leaves_stage1_0.json      |  133 +
 .../mcslime/models/block/polaricherry_leaves_stage1_1.json      |  133 +
 .../mcslime/models/block/polaricherry_leaves_stage1_2.json      |  110 +
 .../mcslime/models/block/polaricherry_leaves_stage1_3.json      |  133 +
 .../mcslime/models/block/polaricherry_leaves_stage2_0.json      |  291 +
 .../mcslime/models/block/polaricherry_leaves_stage2_1.json      |  291 +
 .../mcslime/models/block/polaricherry_leaves_stage2_2.json      |  291 +
 .../mcslime/models/block/polaricherry_leaves_stage2_3.json      |  291 +
 .../mcslime/models/block/polaricherry_leaves_stage3_0.json      |  291 +
 .../mcslime/models/block/polaricherry_leaves_stage3_1.json      |  427 ++
 .../mcslime/models/block/polaricherry_leaves_stage3_2.json      |  291 +
 .../mcslime/models/block/polaricherry_leaves_stage3_3.json      |  427 ++
 .../resources/assets/mcslime/models/block/polaricherry_log.json |   78 +
 .../assets/mcslime/models/block/polaricherry_sapling.json       |    7 +
 .../mcslime/models/block/pomegranite_leaves_stage0_0.json       |   87 +
 .../mcslime/models/block/pomegranite_leaves_stage1_0.json       |  133 +
 .../mcslime/models/block/pomegranite_leaves_stage1_1.json       |  133 +
 .../mcslime/models/block/pomegranite_leaves_stage1_2.json       |  110 +
 .../mcslime/models/block/pomegranite_leaves_stage1_3.json       |  133 +
 .../mcslime/models/block/pomegranite_leaves_stage2_0.json       |  291 +
 .../mcslime/models/block/pomegranite_leaves_stage2_1.json       |  291 +
 .../mcslime/models/block/pomegranite_leaves_stage2_2.json       |  291 +
 .../mcslime/models/block/pomegranite_leaves_stage2_3.json       |  291 +
 .../mcslime/models/block/pomegranite_leaves_stage3_0.json       |  291 +
 .../mcslime/models/block/pomegranite_leaves_stage3_1.json       |  427 ++
 .../mcslime/models/block/pomegranite_leaves_stage3_2.json       |  291 +
 .../mcslime/models/block/pomegranite_leaves_stage3_3.json       |  427 ++
 .../resources/assets/mcslime/models/block/pomegranite_log.json  |   78 +
 .../assets/mcslime/models/block/pomegranite_sapling.json        |    7 +
 .../mcslime/models/block/prickle_pear_leaves_stage0_0.json      |   87 +
 .../mcslime/models/block/prickle_pear_leaves_stage1_0.json      |  133 +
 .../mcslime/models/block/prickle_pear_leaves_stage1_1.json      |  133 +
 .../mcslime/models/block/prickle_pear_leaves_stage1_2.json      |  110 +
 .../mcslime/models/block/prickle_pear_leaves_stage1_3.json      |  133 +
 .../mcslime/models/block/prickle_pear_leaves_stage2_0.json      |  291 +
 .../mcslime/models/block/prickle_pear_leaves_stage2_1.json      |  291 +
 .../mcslime/models/block/prickle_pear_leaves_stage2_2.json      |  291 +
 .../mcslime/models/block/prickle_pear_leaves_stage2_3.json      |  291 +
 .../mcslime/models/block/prickle_pear_leaves_stage3_0.json      |  291 +
 .../mcslime/models/block/prickle_pear_leaves_stage3_1.json      |  427 ++
 .../mcslime/models/block/prickle_pear_leaves_stage3_2.json      |  291 +
 .../mcslime/models/block/prickle_pear_leaves_stage3_3.json      |  427 ++
 .../resources/assets/mcslime/models/block/prickle_pear_log.json |   78 +
 .../assets/mcslime/models/block/prickle_pear_sapling.json       |    7 +
 src/main/resources/assets/mcslime/models/block/refinery.json    |   12 +-
 .../resources/assets/mcslime/models/block/refinery_base.json    |    8 +
 .../resources/assets/mcslime/models/block/refinery_casing.json  |    6 +
 .../resources/assets/mcslime/models/block/refinery_formed.json  |    8 +
 .../assets/mcslime/models/block/refinery_formed_body.json       | 9331 +++++++++++++++++++++++++++
 .../assets/mcslime/models/block/refinery_formed_chimneys.json   | 3617 +++++++++++
 .../assets/mcslime/models/block/silver_parsnip_crop_stage0.json |  143 +
 .../assets/mcslime/models/block/silver_parsnip_crop_stage1.json |  143 +
 .../assets/mcslime/models/block/silver_parsnip_crop_stage2.json |  202 +
 .../assets/mcslime/models/block/silver_parsnip_crop_stage3.json |  202 +
 src/main/resources/assets/mcslime/models/block/sprinkler.json   |  991 ++-
 .../resources/assets/mcslime/models/block/treasure_pod.json     | 1331 +++-
 .../assets/mcslime/models/block/water_lettuce_crop_stage0.json  |   98 +-
 .../assets/mcslime/models/block/water_lettuce_crop_stage1.json  |  239 +-
 .../assets/mcslime/models/block/water_lettuce_crop_stage2.json  |  321 +-
 .../assets/mcslime/models/block/water_lettuce_crop_stage3.json  |  321 +-
 src/main/resources/assets/mcslime/models/item/cuberry.json      |    6 +
 src/main/resources/assets/mcslime/models/item/cuberry_log.json  |    3 +
 .../resources/assets/mcslime/models/item/cuberry_sapling.json   |    6 +
 src/main/resources/assets/mcslime/models/item/heart_beet.json   |    6 +
 src/main/resources/assets/mcslime/models/item/mint_mango.json   |    2 +-
 .../resources/assets/mcslime/models/item/mint_mango_log.json    |    3 +
 .../assets/mcslime/models/item/mint_mango_sapling.json          |    2 +-
 .../resources/assets/mcslime/models/item/moondew_nectar.json    |    6 +
 src/main/resources/assets/mcslime/models/item/oca_oca.json      |    6 +
 src/main/resources/assets/mcslime/models/item/odd_onion.json    |    6 +
 src/main/resources/assets/mcslime/models/item/phase_lemon.json  |    6 +
 .../resources/assets/mcslime/models/item/phase_lemon_log.json   |    3 +
 .../assets/mcslime/models/item/phase_lemon_sapling.json         |    6 +
 src/main/resources/assets/mcslime/models/item/plort_intake.json |    3 +
 .../assets/mcslime/models/item/plort_market_board.json          |    2 +-
 .../resources/assets/mcslime/models/item/plort_price_sign.json  |    3 +
 src/main/resources/assets/mcslime/models/item/pogofruit.json    |    2 +-
 .../resources/assets/mcslime/models/item/pogofruit_log.json     |    3 +
 .../resources/assets/mcslime/models/item/pogofruit_sapling.json |    2 +-
 src/main/resources/assets/mcslime/models/item/polaricherry.json |    6 +
 .../resources/assets/mcslime/models/item/polaricherry_log.json  |    3 +
 .../assets/mcslime/models/item/polaricherry_sapling.json        |    6 +
 src/main/resources/assets/mcslime/models/item/pomegranite.json  |    6 +
 .../resources/assets/mcslime/models/item/pomegranite_log.json   |    3 +
 .../assets/mcslime/models/item/pomegranite_sapling.json         |    6 +
 src/main/resources/assets/mcslime/models/item/prickle_pear.json |    6 +
 .../resources/assets/mcslime/models/item/prickle_pear_log.json  |    3 +
 .../assets/mcslime/models/item/prickle_pear_sapling.json        |    6 +
 src/main/resources/assets/mcslime/models/item/refinery.json     |    2 +-
 .../resources/assets/mcslime/models/item/refinery_base.json     |    3 +
 .../resources/assets/mcslime/models/item/refinery_casing.json   |    3 +
 .../resources/assets/mcslime/models/item/silver_parsnip.json    |    6 +
 .../resources/assets/mcslime/textures/block/barrier_glass.png   |  Bin 0 -> 134 bytes
 .../resources/assets/mcslime/textures/block/corral_post.png     |  Bin 0 -> 235 bytes
 .../assets/mcslime/textures/block/corral_post_glow.png          |  Bin 0 -> 124 bytes
 .../resources/assets/mcslime/textures/block/cream_panel.png     |  Bin 0 -> 276 bytes
 .../resources/assets/mcslime/textures/block/cream_stave.png     |  Bin 0 -> 238 bytes
 .../resources/assets/mcslime/textures/block/cuberry_blossom.png |  Bin 0 -> 192 bytes
 .../resources/assets/mcslime/textures/block/cuberry_fruit.png   |  Bin 0 -> 428 bytes
 .../resources/assets/mcslime/textures/block/cuberry_leaves.png  |  Bin 0 -> 489 bytes
 .../resources/assets/mcslime/textures/block/cuberry_log.png     |  Bin 0 -> 349 bytes
 .../resources/assets/mcslime/textures/block/cuberry_log_top.png |  Bin 0 -> 345 bytes
 .../resources/assets/mcslime/textures/block/cuberry_sapling.png |  Bin 0 -> 443 bytes
 .../resources/assets/mcslime/textures/block/feeder_panel.png    |  Bin 0 -> 394 bytes
 .../assets/mcslime/textures/block/garden_dome_front.png         |  Bin 0 -> 405 bytes
 .../assets/mcslime/textures/block/garden_dome_front_glow.png    |  Bin 0 -> 166 bytes
 .../assets/mcslime/textures/block/garden_dome_side.png          |  Bin 0 -> 201 bytes
 .../resources/assets/mcslime/textures/block/garden_dome_top.png |  Bin 0 -> 270 bytes
 .../resources/assets/mcslime/textures/block/garden_paver.png    |  Bin 0 -> 247 bytes
 .../assets/mcslime/textures/block/garden_rail_side.png          |  Bin 0 -> 217 bytes
 .../resources/assets/mcslime/textures/block/garden_rail_top.png |  Bin 0 -> 264 bytes
 src/main/resources/assets/mcslime/textures/block/glass.png      |  Bin 0 -> 244 bytes
 .../assets/mcslime/textures/block/heart_beet_produce.png        |  Bin 0 -> 308 bytes
 .../assets/mcslime/textures/block/heart_beet_stage0.png         |  Bin 0 -> 139 bytes
 .../assets/mcslime/textures/block/heart_beet_stage1.png         |  Bin 0 -> 248 bytes
 .../assets/mcslime/textures/block/heart_beet_stage2.png         |  Bin 0 -> 328 bytes
 .../assets/mcslime/textures/block/heart_beet_stage3.png         |  Bin 0 -> 392 bytes
 .../resources/assets/mcslime/textures/block/lamp_yellow.png     |  Bin 0 -> 317 bytes
 .../assets/mcslime/textures/block/lamp_yellow_glow.png          |  Bin 0 -> 317 bytes
 src/main/resources/assets/mcslime/textures/block/lime_light.png |  Bin 0 -> 292 bytes
 .../resources/assets/mcslime/textures/block/lime_light_glow.png |  Bin 0 -> 145 bytes
 .../resources/assets/mcslime/textures/block/market_chalk.png    |  Bin 0 -> 379 bytes
 .../assets/mcslime/textures/block/market_chalk_tile.png         |  Bin 0 -> 300 bytes
 .../resources/assets/mcslime/textures/block/market_sign.png     |  Bin 0 -> 288 bytes
 .../resources/assets/mcslime/textures/block/market_tile.png     |  Bin 0 -> 260 bytes
 src/main/resources/assets/mcslime/textures/block/metal_band.png |  Bin 0 -> 284 bytes
 .../assets/mcslime/textures/block/mint_mango_blossom.png        |  Bin 0 -> 192 bytes
 .../assets/mcslime/textures/block/mint_mango_fruit.png          |  Bin 0 -> 282 bytes
 .../assets/mcslime/textures/block/mint_mango_leaves.png         |  Bin 0 -> 506 bytes
 .../resources/assets/mcslime/textures/block/mint_mango_log.png  |  Bin 0 -> 367 bytes
 .../assets/mcslime/textures/block/mint_mango_log_top.png        |  Bin 0 -> 350 bytes
 .../assets/mcslime/textures/block/mint_mango_sapling.png        |  Bin 319 -> 459 bytes
 src/main/resources/assets/mcslime/textures/block/navy_panel.png |  Bin 0 -> 247 bytes
 src/main/resources/assets/mcslime/textures/block/navy_vent.png  |  Bin 0 -> 204 bytes
 .../assets/mcslime/textures/block/nutrient_overlay_glow.png     |  Bin 0 -> 105 bytes
 .../resources/assets/mcslime/textures/block/oca_oca_produce.png |  Bin 0 -> 308 bytes
 .../resources/assets/mcslime/textures/block/oca_oca_stage0.png  |  Bin 0 -> 150 bytes
 .../resources/assets/mcslime/textures/block/oca_oca_stage1.png  |  Bin 0 -> 188 bytes
 .../resources/assets/mcslime/textures/block/oca_oca_stage2.png  |  Bin 0 -> 246 bytes
 .../resources/assets/mcslime/textures/block/oca_oca_stage3.png  |  Bin 0 -> 351 bytes
 .../assets/mcslime/textures/block/odd_onion_produce.png         |  Bin 0 -> 335 bytes
 .../assets/mcslime/textures/block/odd_onion_stage0.png          |  Bin 0 -> 126 bytes
 .../assets/mcslime/textures/block/odd_onion_stage1.png          |  Bin 0 -> 233 bytes
 .../assets/mcslime/textures/block/odd_onion_stage2.png          |  Bin 0 -> 309 bytes
 .../assets/mcslime/textures/block/odd_onion_stage3.png          |  Bin 0 -> 300 bytes
 .../assets/mcslime/textures/block/phase_lemon_blossom.png       |  Bin 0 -> 192 bytes
 .../assets/mcslime/textures/block/phase_lemon_fruit.png         |  Bin 0 -> 315 bytes
 .../assets/mcslime/textures/block/phase_lemon_leaves.png        |  Bin 0 -> 503 bytes
 .../resources/assets/mcslime/textures/block/phase_lemon_log.png |  Bin 0 -> 370 bytes
 .../assets/mcslime/textures/block/phase_lemon_log_top.png       |  Bin 0 -> 371 bytes
 .../assets/mcslime/textures/block/phase_lemon_sapling.png       |  Bin 0 -> 450 bytes
 src/main/resources/assets/mcslime/textures/block/pod_window.png |  Bin 0 -> 238 bytes
 .../assets/mcslime/textures/block/pogofruit_blossom.png         |  Bin 0 -> 192 bytes
 .../resources/assets/mcslime/textures/block/pogofruit_fruit.png |  Bin 0 -> 358 bytes
 .../assets/mcslime/textures/block/pogofruit_leaves.png          |  Bin 0 -> 493 bytes
 .../resources/assets/mcslime/textures/block/pogofruit_log.png   |  Bin 0 -> 349 bytes
 .../assets/mcslime/textures/block/pogofruit_log_top.png         |  Bin 0 -> 345 bytes
 .../assets/mcslime/textures/block/pogofruit_sapling.png         |  Bin 340 -> 447 bytes
 .../assets/mcslime/textures/block/polaricherry_blossom.png      |  Bin 0 -> 192 bytes
 .../assets/mcslime/textures/block/polaricherry_fruit.png        |  Bin 0 -> 305 bytes
 .../assets/mcslime/textures/block/polaricherry_leaves.png       |  Bin 0 -> 496 bytes
 .../assets/mcslime/textures/block/polaricherry_log.png          |  Bin 0 -> 358 bytes
 .../assets/mcslime/textures/block/polaricherry_log_top.png      |  Bin 0 -> 364 bytes
 .../assets/mcslime/textures/block/polaricherry_sapling.png      |  Bin 0 -> 466 bytes
 .../assets/mcslime/textures/block/pomegranite_blossom.png       |  Bin 0 -> 192 bytes
 .../assets/mcslime/textures/block/pomegranite_fruit.png         |  Bin 0 -> 383 bytes
 .../assets/mcslime/textures/block/pomegranite_leaves.png        |  Bin 0 -> 513 bytes
 .../resources/assets/mcslime/textures/block/pomegranite_log.png |  Bin 0 -> 346 bytes
 .../assets/mcslime/textures/block/pomegranite_log_top.png       |  Bin 0 -> 333 bytes
 .../assets/mcslime/textures/block/pomegranite_sapling.png       |  Bin 0 -> 465 bytes
 src/main/resources/assets/mcslime/textures/block/port_ring.png  |  Bin 0 -> 350 bytes
 .../resources/assets/mcslime/textures/block/port_ring_glow.png  |  Bin 0 -> 227 bytes
 .../assets/mcslime/textures/block/prickle_pear_blossom.png      |  Bin 0 -> 192 bytes
 .../assets/mcslime/textures/block/prickle_pear_fruit.png        |  Bin 0 -> 377 bytes
 .../assets/mcslime/textures/block/prickle_pear_leaves.png       |  Bin 0 -> 500 bytes
 .../assets/mcslime/textures/block/prickle_pear_log.png          |  Bin 0 -> 368 bytes
 .../assets/mcslime/textures/block/prickle_pear_log_top.png      |  Bin 0 -> 354 bytes
 .../assets/mcslime/textures/block/prickle_pear_sapling.png      |  Bin 0 -> 477 bytes
 .../assets/mcslime/textures/block/refinery_base_side.png        |  Bin 0 -> 253 bytes
 .../assets/mcslime/textures/block/refinery_base_top.png         |  Bin 0 -> 307 bytes
 .../resources/assets/mcslime/textures/block/refinery_casing.png |  Bin 0 -> 289 bytes
 .../resources/assets/mcslime/textures/block/refinery_hatch.png  |  Bin 0 -> 364 bytes
 .../assets/mcslime/textures/block/refinery_hatch_glow.png       |  Bin 0 -> 190 bytes
 .../resources/assets/mcslime/textures/block/refinery_shell.png  |  Bin 0 -> 249 bytes
 .../assets/mcslime/textures/block/refinery_terminal_front.png   |  Bin 0 -> 378 bytes
 .../mcslime/textures/block/refinery_terminal_front_glow.png     |  Bin 0 -> 198 bytes
 src/main/resources/assets/mcslime/textures/block/screen.png     |  Bin 0 -> 256 bytes
 .../resources/assets/mcslime/textures/block/screen_glow.png     |  Bin 0 -> 179 bytes
 .../assets/mcslime/textures/block/silver_parsnip_produce.png    |  Bin 0 -> 293 bytes
 .../assets/mcslime/textures/block/silver_parsnip_stage0.png     |  Bin 0 -> 126 bytes
 .../assets/mcslime/textures/block/silver_parsnip_stage1.png     |  Bin 0 -> 233 bytes
 .../assets/mcslime/textures/block/silver_parsnip_stage2.png     |  Bin 0 -> 311 bytes
 .../assets/mcslime/textures/block/silver_parsnip_stage3.png     |  Bin 0 -> 305 bytes
 src/main/resources/assets/mcslime/textures/block/speaker.png    |  Bin 0 -> 386 bytes
 .../assets/mcslime/textures/block/water_lettuce_head_stage1.png |  Bin 0 -> 326 bytes
 .../assets/mcslime/textures/block/water_lettuce_head_stage2.png |  Bin 0 -> 359 bytes
 .../assets/mcslime/textures/block/water_lettuce_head_stage3.png |  Bin 0 -> 351 bytes
 .../mcslime/textures/block/water_lettuce_head_top_stage1.png    |  Bin 0 -> 234 bytes
 .../mcslime/textures/block/water_lettuce_head_top_stage2.png    |  Bin 0 -> 296 bytes
 .../mcslime/textures/block/water_lettuce_head_top_stage3.png    |  Bin 0 -> 324 bytes
 .../mcslime/textures/block/water_lettuce_leaf2_stage2.png       |  Bin 0 -> 205 bytes
 .../mcslime/textures/block/water_lettuce_leaf2_stage3.png       |  Bin 0 -> 224 bytes
 .../assets/mcslime/textures/block/water_lettuce_leaf_stage0.png |  Bin 0 -> 135 bytes
 .../assets/mcslime/textures/block/water_lettuce_leaf_stage1.png |  Bin 0 -> 214 bytes
 .../assets/mcslime/textures/block/water_lettuce_leaf_stage2.png |  Bin 0 -> 236 bytes
 .../assets/mcslime/textures/block/water_lettuce_leaf_stage3.png |  Bin 0 -> 280 bytes
 .../resources/assets/mcslime/textures/block/window_frame.png    |  Bin 0 -> 335 bytes
 src/main/resources/assets/mcslime/textures/item/cuberry.png     |  Bin 0 -> 335 bytes
 src/main/resources/assets/mcslime/textures/item/heart_beet.png  |  Bin 0 -> 366 bytes
 src/main/resources/assets/mcslime/textures/item/mint_mango.png  |  Bin 260 -> 318 bytes
 .../resources/assets/mcslime/textures/item/moondew_nectar.png   |  Bin 0 -> 298 bytes
 src/main/resources/assets/mcslime/textures/item/oca_oca.png     |  Bin 0 -> 350 bytes
 src/main/resources/assets/mcslime/textures/item/odd_onion.png   |  Bin 0 -> 345 bytes
 src/main/resources/assets/mcslime/textures/item/phase_lemon.png |  Bin 0 -> 313 bytes
 src/main/resources/assets/mcslime/textures/item/pogofruit.png   |  Bin 267 -> 350 bytes
 .../resources/assets/mcslime/textures/item/polaricherry.png     |  Bin 0 -> 262 bytes
 src/main/resources/assets/mcslime/textures/item/pomegranite.png |  Bin 0 -> 335 bytes
 .../resources/assets/mcslime/textures/item/prickle_pear.png     |  Bin 0 -> 340 bytes
 .../resources/assets/mcslime/textures/item/silver_parsnip.png   |  Bin 0 -> 273 bytes
 .../resources/assets/mcslime/textures/item/water_lettuce.png    |  Bin 271 -> 331 bytes
 .../data/mcslime/loot_table/blocks/cuberry_leaves.json          |   53 +
 .../resources/data/mcslime/loot_table/blocks/cuberry_log.json   |   20 +
 .../data/mcslime/loot_table/blocks/cuberry_sapling.json         |   20 +
 .../data/mcslime/loot_table/blocks/heart_beet_crop.json         |   42 +
 .../data/mcslime/loot_table/blocks/mint_mango_leaves.json       |   53 +
 .../data/mcslime/loot_table/blocks/mint_mango_log.json          |   20 +
 .../resources/data/mcslime/loot_table/blocks/oca_oca_crop.json  |   42 +
 .../data/mcslime/loot_table/blocks/odd_onion_crop.json          |   42 +
 .../data/mcslime/loot_table/blocks/phase_lemon_leaves.json      |   53 +
 .../data/mcslime/loot_table/blocks/phase_lemon_log.json         |   20 +
 .../data/mcslime/loot_table/blocks/phase_lemon_sapling.json     |   20 +
 .../resources/data/mcslime/loot_table/blocks/plort_intake.json  |   20 +
 .../data/mcslime/loot_table/blocks/plort_price_sign.json        |   20 +
 .../data/mcslime/loot_table/blocks/pogofruit_leaves.json        |   53 +
 .../resources/data/mcslime/loot_table/blocks/pogofruit_log.json |   20 +
 .../data/mcslime/loot_table/blocks/polaricherry_leaves.json     |   53 +
 .../data/mcslime/loot_table/blocks/polaricherry_log.json        |   20 +
 .../data/mcslime/loot_table/blocks/polaricherry_sapling.json    |   20 +
 .../data/mcslime/loot_table/blocks/pomegranite_leaves.json      |   53 +
 .../data/mcslime/loot_table/blocks/pomegranite_log.json         |   20 +
 .../data/mcslime/loot_table/blocks/pomegranite_sapling.json     |   20 +
 .../data/mcslime/loot_table/blocks/prickle_pear_leaves.json     |   53 +
 .../data/mcslime/loot_table/blocks/prickle_pear_log.json        |   20 +
 .../data/mcslime/loot_table/blocks/prickle_pear_sapling.json    |   20 +
 .../resources/data/mcslime/loot_table/blocks/refinery_base.json |   20 +
 .../data/mcslime/loot_table/blocks/refinery_casing.json         |   20 +
 .../data/mcslime/loot_table/blocks/silver_parsnip_crop.json     |   42 +
 src/main/resources/data/mcslime/recipe/cuberry_sapling.json     |   12 +
 src/main/resources/data/mcslime/recipe/phase_lemon_sapling.json |   12 +
 src/main/resources/data/mcslime/recipe/plort_intake.json        |   20 +
 src/main/resources/data/mcslime/recipe/plort_price_sign.json    |   19 +
 .../resources/data/mcslime/recipe/polaricherry_sapling.json     |   12 +
 src/main/resources/data/mcslime/recipe/pomegranite_sapling.json |   12 +
 .../resources/data/mcslime/recipe/prickle_pear_sapling.json     |   12 +
 src/main/resources/data/mcslime/recipe/refinery_base.json       |   18 +
 src/main/resources/data/mcslime/recipe/refinery_casing.json     |   17 +
 src/main/resources/data/mcslime/tags/item/fruits.json           |    9 +-
 src/main/resources/data/mcslime/tags/item/veggies.json          |    8 +-
 src/main/resources/data/minecraft/tags/block/leaves.json        |   12 +
 src/main/resources/data/minecraft/tags/block/logs.json          |   12 +
 src/main/resources/data/minecraft/tags/block/mineable/axe.json  |   14 +
 src/main/resources/data/minecraft/tags/block/mineable/hoe.json  |   12 +
 .../resources/data/minecraft/tags/block/mineable/pickaxe.json   |   16 +
 src/main/resources/data/minecraft/tags/block/saplings.json      |   12 +
 424 files changed, 47356 insertions(+), 739 deletions(-)
```

### Recent Commits (`git log -n 10`)
- `33542cc` (2026-11-29) feat(stage5): integrate Partner crops, slender 4-5b fruit trees, 3D spherical Refinery transformation, 3D Plort Market/Sprinkler/TreasurePod & recipes/loot tables — PrYuan05
- `25579b5` (2026-11-29) art(mobs): vanilla-calibrate all 31 entity textures via inspect_mob_texture.py (30/31 zero-warning) — PrYuan05
- `59974b9` (2026-11-29) feat(slimes): complete BATCH4_FOLLOWUP (cat 'w' mouth, glued Saber tusks, glowing pink/cyan Twin, Sloomber bell, Quantum mesh ghosts, Mosaic hex glass) — PrYuan05
- `aaa594a` (2026-11-29) merge: integrate partner/ai-collab Batch 4 base & reference library — PrYuan05
- `a701018` (2026-11-29) docs(batch4): reference library (front / expressions / in-game / angles) and follow-up sheet for Antigravity — Claude
- `9f34698` (2026-11-29) wip(slime): Saber after the user's in-game screenshots; Boom back to Antigravity's crack texture — Claude
- `c6f3f0e` (2026-11-29) wip(slime): Twin back to the original standard shape; Boom cracks and Mosaic tiles hard-edged (no gradient) — Claude
- `dedb86e` (2026-11-29) wip(slime): Saber walrus face, Twin split through the mouth with opposite-colour eyes, tilted Twin orbits — Claude
- `c30eb11` (2026-11-29) wip(slime): special body shapes for Saber (walrus dome + muzzle) and Twin (leaning egg); Fire back to liquid puddle — Claude
- `1b66d21` (2026-11-29) wip(slime): smooth colour transitions on all body textures (only Twin keeps a hard split); blob normals; Dervish ring tilt — Claude
<!-- AUTO-SYNC:END -->
