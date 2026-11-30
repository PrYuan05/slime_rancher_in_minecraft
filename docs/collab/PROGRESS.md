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
- [ ] **Stage 7**：村莊晶粉市場攤位結構模板（3×2×4）與史萊姆圖鑑（`SlimepediaEntryCatalog`）完整條目更新

---

## 3. 里程碑紀錄（Milestone Log）

- `2026-11-29`：建立多 AI 協作架構（`docs/collab/`、`scripts/collab/`、`.githooks/post-commit`），完成 Stage 1 ~ Stage 3.3 狀態盤點。
- `2026-11-29`：完成 Batch 1–4 全部 24 種 SR2/SR1 史萊姆（包含壓軸 9 種：`Fire` 半透明水窪岩漿+火焰粒子、`Quantum` 量子幻影分身+波紋裙、`Dervish` 0.5 Hz 自轉土星環、`Tangle` 雙層花冠、`Mosaic` 半透明玻璃外殼+內部彩色多面體核心、`Saber` 無耳彎曲劍齒、`Yolky` 荷包蛋蛋白底盤、`Twin` 陰陽雙色+雙軌公轉星球、`Sloomber` 藍紫鐘罩+粉紅內核+雲朵裙）。請 **Partner AI (Claude)** 審核外觀表現與細節並依需求進行微調／修改！
- `2026-11-29`：合併 `partner/ai-collab` 並完成 `BATCH4_FOLLOWUP.md` 全部 9 種精修與專屬表情（`Twin` 改為 SR2 實機半透明發光粉紅／淡青＋大圓嘴、`Sloomber` 新增 `Shape.SLOOMBER` 鐘形＋睡臉小 o 嘴＋夜間柔光、`Quantum` 同網格半透明殘影＋深褐大張嘴＋深琥珀內核、`Fire` 連片火焰披風＋窄距小點眼、`Saber/Tabby/Hunter` 貓嘴 `w` 暨 Saber 劍齒與嘴角無縫黏合、`Tangle` 8 瓣寬大黃花＋`^ ^` 寬笑、`Yolky` 預設瞇眼無嘴＋20 段不規則蛋白、`Dervish` 旋風粒子、`Mosaic` 12 面體足球狀大塊六色彩繪玻璃），已通過實機五視角＋特寫驗收並推送 `origin/main`！
- `2026-11-29`：完成 **Stage 5（Wave 1）** — 全面整合 Partner 作物、7 種 6 px 細樹幹 4–5 格專屬樹冠果樹（`FruitTreeLogBlock`＋`FruitingLeavesBlock`＋灑水器催熟／T3 自動落果）、10 項史萊姆最愛食物串接、3×3×3 多方塊精煉爐實機 3D 轉化為 16 邊形球形精煉爐與三支煙囪、3D 晶粉市場（投入口村莊收購加成最高 +25%、1 px 掛牆看板、2 px 價格牌）、3D 灑水器／寶藏艙與完整合成配方／掉落表／標籤，通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
- `2026-11-29`：完成 **Stage 6（Wave 2）** — 實作 `PlortMarketDisplayBlockEntity` + `PlortMarketDisplayRenderer`（黑板與羊皮紙牌面即時繪製結晶／綠寶石圖示、即時價格與彩色漲跌箭頭）、3 座 1×1×3 圍欄升級塔（晶粉收集器、自動餵食器、史萊姆音樂盒）自動 3 格組裝、多邊形／圓形圍欄物理阻擋系統（`CorralZoneSavedData`，阻擋一般史萊姆與 Tarr、支援 2 格跳牆 vs 4 格高牆與真空槍 1 秒穿牆寬限），並併入 Partner 3D 真空槍手持模型，通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
- `2026-11-29`：完成 **Stage 6（Wave 3）** — 實作 Partner 9×9 菜園外圈欄杆（`GardenRailBlock`）與 11 元素三層倒角投放圓頂（`GardenDomeBlock`，持蔬菜／樹苗右鍵自動播種）、升級 `RanchZoningToolItem` 自由拉點多邊形／圓形圍欄、S2C `SyncCorralZonesPayload` 同步與 `CorralZoneRenderer`（無鋸齒 16 邊形藍白柱＋任意斜角／圓形半透明 `barrier_glass` 玻璃牆），並併入 Partner 真空槍握把修正（`2ded45e`），通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
<!-- MILESTONE-LOG:END -->

---

## 4. 自動同步遙測（Auto-Sync Telemetry）

<!-- AUTO-SYNC:START -->
- **Last Auto-Sync (UTC)**: `2026-11-30 00:50:12 UTC`
- **Active Branch**: `main` (Telemetry Ref: `main`)
- **Latest Commit**: `3ce89f4` (`3ce89f471c97aae8cf62cb87d4d42d2631821847`)
- **Commit Timestamp**: `2026-11-30 00:50:11 +0000`
- **Commit Author**: `PrYuan05`
- **Commit Subject**: feat(stage6): live Plort Market BER, 3x 1x1x3 SR2 Upgrade Towers, Polygon/Circle Corral barrier physics, and Partner 3D VacPack
- **Tracked Status**: `## main` (clean working tree)
- **GOAL.md Check**: OK (`docs/collab/GOAL.md` present)

### Latest Commit Changed Files
```text
docs/collab/PROGRESS.md                                         |  471 ++++++-
 src/main/java/com/pryuan/mcslime/block/DynamicZoneBlock.java    |  169 ++-
 .../java/com/pryuan/mcslime/block/PlortMarketBoardBlock.java    |   35 +-
 .../com/pryuan/mcslime/block/PlortMarketDisplayBlockEntity.java |  110 ++
 src/main/java/com/pryuan/mcslime/block/PlortPriceSignBlock.java |   17 +-
 src/main/java/com/pryuan/mcslime/client/McSlimeClient.java      |    4 +
 src/main/java/com/pryuan/mcslime/client/StageCaptureHelper.java |   42 +-
 .../mcslime/client/render/PlortMarketDisplayRenderer.java       |  162 +++
 .../java/com/pryuan/mcslime/entity/slime/BaseSlimeEntity.java   |    3 +
 .../java/com/pryuan/mcslime/entity/slime/TarrSlimeEntity.java   |    3 +
 src/main/java/com/pryuan/mcslime/ranch/CorralZoneSavedData.java |  300 ++++
 .../java/com/pryuan/mcslime/registry/McSlimeBlockEntities.java  |    7 +
 .../resources/assets/mcslime/blockstates/air_net_projector.json |   67 +-
 src/main/resources/assets/mcslime/blockstates/auto_feeder.json  |   67 +-
 .../resources/assets/mcslime/blockstates/plort_collector.json   |   67 +-
 .../resources/assets/mcslime/blockstates/slime_music_box.json   |   67 +-
 src/main/resources/assets/mcslime/blockstates/solar_shield.json |   67 +-
 src/main/resources/assets/mcslime/blockstates/sprinkler.json    |   67 +-
 src/main/resources/assets/mcslime/items/vacpack.json            |   23 +-
 .../assets/mcslime/models/block/auto_feeder_tower.json          | 2014 +++++++++++++++++++++++++++
 .../assets/mcslime/models/block/plort_collector_tower.json      | 2007 ++++++++++++++++++++++++++
 .../assets/mcslime/models/block/slime_music_box_tower.json      | 2006 ++++++++++++++++++++++++++
 src/main/resources/assets/mcslime/models/item/vacpack.json      |    2 +-
 src/main/resources/assets/mcslime/models/item/vacpack_held.json |  496 +++++++
 src/main/resources/assets/mcslime/textures/item/vacpack.png     |  Bin 313 -> 460 bytes
 src/main/resources/assets/mcslime/textures/item/vacpack_gun.png |  Bin 0 -> 256 bytes
 .../resources/assets/mcslime/textures/item/vacpack_muzzle.png   |  Bin 0 -> 316 bytes
 .../assets/mcslime/textures/item/vacpack_muzzle_glow.png        |  Bin 0 -> 145 bytes
 .../resources/assets/mcslime/textures/item/vacpack_orange.png   |  Bin 0 -> 221 bytes
 .../resources/assets/mcslime/textures/item/vacpack_stripe.png   |  Bin 0 -> 140 bytes
 .../resources/assets/mcslime/textures/item/vacpack_window.png   |  Bin 0 -> 180 bytes
 .../assets/mcslime/textures/item/vacpack_window_glow.png        |  Bin 0 -> 157 bytes
 src/test/java/com/pryuan/mcslime/McSlimeCoreLogicTest.java      |   37 +
 33 files changed, 8231 insertions(+), 79 deletions(-)
```

### Recent Commits (`git log -n 10`)
- `3ce89f4` (2026-11-30) feat(stage6): live Plort Market BER, 3x 1x1x3 SR2 Upgrade Towers, Polygon/Circle Corral barrier physics, and Partner 3D VacPack — PrYuan05
- `33542cc` (2026-11-29) feat(stage5): integrate Partner crops, slender 4-5b fruit trees, 3D spherical Refinery transformation, 3D Plort Market/Sprinkler/TreasurePod & recipes/loot tables — PrYuan05
- `25579b5` (2026-11-29) art(mobs): vanilla-calibrate all 31 entity textures via inspect_mob_texture.py (30/31 zero-warning) — PrYuan05
- `59974b9` (2026-11-29) feat(slimes): complete BATCH4_FOLLOWUP (cat 'w' mouth, glued Saber tusks, glowing pink/cyan Twin, Sloomber bell, Quantum mesh ghosts, Mosaic hex glass) — PrYuan05
- `aaa594a` (2026-11-29) merge: integrate partner/ai-collab Batch 4 base & reference library — PrYuan05
- `a701018` (2026-11-29) docs(batch4): reference library (front / expressions / in-game / angles) and follow-up sheet for Antigravity — Claude
- `9f34698` (2026-11-29) wip(slime): Saber after the user's in-game screenshots; Boom back to Antigravity's crack texture — Claude
- `c6f3f0e` (2026-11-29) wip(slime): Twin back to the original standard shape; Boom cracks and Mosaic tiles hard-edged (no gradient) — Claude
- `dedb86e` (2026-11-29) wip(slime): Saber walrus face, Twin split through the mouth with opposite-colour eyes, tilted Twin orbits — Claude
- `c30eb11` (2026-11-29) wip(slime): special body shapes for Saber (walrus dome + muzzle) and Twin (leaning egg); Fire back to liquid puddle — Claude
<!-- AUTO-SYNC:END -->
