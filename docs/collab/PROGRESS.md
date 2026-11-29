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
- [ ] **Stage 5**：Items & Machines（對接 Partner AI 實作的 9 種牧場機器與道具）

---

## 3. 里程碑紀錄（Milestone Log）

- `2026-11-29`：建立多 AI 協作架構（`docs/collab/`、`scripts/collab/`、`.githooks/post-commit`），完成 Stage 1 ~ Stage 3.3 狀態盤點。
- `2026-11-29`：完成 Batch 1–4 全部 24 種 SR2/SR1 史萊姆（包含壓軸 9 種：`Fire` 半透明水窪岩漿+火焰粒子、`Quantum` 量子幻影分身+波紋裙、`Dervish` 0.5 Hz 自轉土星環、`Tangle` 雙層花冠、`Mosaic` 半透明玻璃外殼+內部彩色多面體核心、`Saber` 無耳彎曲劍齒、`Yolky` 荷包蛋蛋白底盤、`Twin` 陰陽雙色+雙軌公轉星球、`Sloomber` 藍紫鐘罩+粉紅內核+雲朵裙）。請 **Partner AI (Claude)** 審核外觀表現與細節並依需求進行微調／修改！
- `2026-11-29`：合併 `partner/ai-collab` 並完成 `BATCH4_FOLLOWUP.md` 全部 9 種精修與專屬表情（`Twin` 改為 SR2 實機半透明發光粉紅／淡青＋大圓嘴、`Sloomber` 新增 `Shape.SLOOMBER` 鐘形＋睡臉小 o 嘴＋夜間柔光、`Quantum` 同網格半透明殘影＋深褐大張嘴＋深琥珀內核、`Fire` 連片火焰披風＋窄距小點眼、`Saber/Tabby/Hunter` 貓嘴 `w` 暨 Saber 劍齒與嘴角無縫黏合、`Tangle` 8 瓣寬大黃花＋`^ ^` 寬笑、`Yolky` 預設瞇眼無嘴＋20 段不規則蛋白、`Dervish` 旋風粒子、`Mosaic` 12 面體足球狀大塊六色彩繪玻璃），已通過實機五視角＋特寫驗收並推送 `origin/main`！
<!-- MILESTONE-LOG:END -->

---

## 4. 自動同步遙測（Auto-Sync Telemetry）

<!-- AUTO-SYNC:START -->
- **Last Auto-Sync (UTC)**: `2026-11-29 16:30:25 UTC`
- **Active Branch**: `main` (Telemetry Ref: `main`)
- **Latest Commit**: `aaa594a` (`aaa594a87ce6a93922cfb288e97ea24c4f0a7c6f`)
- **Commit Timestamp**: `2026-11-29 16:30:24 +0000`
- **Commit Author**: `PrYuan05`
- **Commit Subject**: merge: integrate partner/ai-collab Batch 4 base & reference library
- **Tracked Status**: `## main` (staged: 0, modified/unstaged: 1, untracked: 0)
- **GOAL.md Check**: OK (`docs/collab/GOAL.md` present)

### Latest Commit Changed Files
```text
.gitignore                                                      |    1 +
 docs/art_spec_v7/foods/README_water_lettuce.md                  |   19 +
 .../art_spec_v7/foods/generated/blockstates/cuberry_leaves.json |  207 +++++
 .../foods/generated/blockstates/heart_beet_crop.json            |   72 ++
 .../foods/generated/blockstates/mint_mango_leaves.json          |  207 +++++
 docs/art_spec_v7/foods/generated/blockstates/oca_oca_crop.json  |   72 ++
 .../art_spec_v7/foods/generated/blockstates/odd_onion_crop.json |   72 ++
 .../foods/generated/blockstates/phase_lemon_leaves.json         |  207 +++++
 .../foods/generated/blockstates/pogofruit_leaves.json           |  207 +++++
 .../foods/generated/blockstates/polaricherry_leaves.json        |  207 +++++
 .../foods/generated/blockstates/pomegranite_leaves.json         |  207 +++++
 .../foods/generated/blockstates/prickle_pear_leaves.json        |  207 +++++
 .../foods/generated/blockstates/silver_parsnip_crop.json        |   72 ++
 .../foods/generated/blockstates/water_lettuce_crop.json         |   72 ++
 .../foods/generated/models/block/cuberry_leaves_stage0_0.json   |   87 ++
 .../foods/generated/models/block/cuberry_leaves_stage1_0.json   |  133 +++
 .../foods/generated/models/block/cuberry_leaves_stage1_1.json   |  133 +++
 .../foods/generated/models/block/cuberry_leaves_stage1_2.json   |  110 +++
 .../foods/generated/models/block/cuberry_leaves_stage1_3.json   |  133 +++
 .../foods/generated/models/block/cuberry_leaves_stage2_0.json   |  291 +++++++
 .../foods/generated/models/block/cuberry_leaves_stage2_1.json   |  291 +++++++
 .../foods/generated/models/block/cuberry_leaves_stage2_2.json   |  291 +++++++
 .../foods/generated/models/block/cuberry_leaves_stage2_3.json   |  291 +++++++
 .../foods/generated/models/block/cuberry_leaves_stage3_0.json   |  291 +++++++
 .../foods/generated/models/block/cuberry_leaves_stage3_1.json   |  427 ++++++++++
 .../foods/generated/models/block/cuberry_leaves_stage3_2.json   |  291 +++++++
 .../foods/generated/models/block/cuberry_leaves_stage3_3.json   |  427 ++++++++++
 .../foods/generated/models/block/heart_beet_crop_stage0.json    |  143 ++++
 .../foods/generated/models/block/heart_beet_crop_stage1.json    |  143 ++++
 .../foods/generated/models/block/heart_beet_crop_stage2.json    |  202 +++++
 .../foods/generated/models/block/heart_beet_crop_stage3.json    |  202 +++++
 .../generated/models/block/mint_mango_leaves_stage0_0.json      |   87 ++
 .../generated/models/block/mint_mango_leaves_stage1_0.json      |  133 +++
 .../generated/models/block/mint_mango_leaves_stage1_1.json      |  133 +++
 .../generated/models/block/mint_mango_leaves_stage1_2.json      |  110 +++
 .../generated/models/block/mint_mango_leaves_stage1_3.json      |  133 +++
 .../generated/models/block/mint_mango_leaves_stage2_0.json      |  291 +++++++
 .../generated/models/block/mint_mango_leaves_stage2_1.json      |  291 +++++++
 .../generated/models/block/mint_mango_leaves_stage2_2.json      |  291 +++++++
 .../generated/models/block/mint_mango_leaves_stage2_3.json      |  291 +++++++
 .../generated/models/block/mint_mango_leaves_stage3_0.json      |  291 +++++++
 .../generated/models/block/mint_mango_leaves_stage3_1.json      |  427 ++++++++++
 .../generated/models/block/mint_mango_leaves_stage3_2.json      |  291 +++++++
 .../generated/models/block/mint_mango_leaves_stage3_3.json      |  427 ++++++++++
 .../foods/generated/models/block/oca_oca_crop_stage0.json       |  143 ++++
 .../foods/generated/models/block/oca_oca_crop_stage1.json       |  143 ++++
 .../foods/generated/models/block/oca_oca_crop_stage2.json       |  202 +++++
 .../foods/generated/models/block/oca_oca_crop_stage3.json       |  320 +++++++
 .../foods/generated/models/block/odd_onion_crop_stage0.json     |  143 ++++
 .../foods/generated/models/block/odd_onion_crop_stage1.json     |  143 ++++
 .../foods/generated/models/block/odd_onion_crop_stage2.json     |  202 +++++
 .../foods/generated/models/block/odd_onion_crop_stage3.json     |  202 +++++
 .../generated/models/block/phase_lemon_leaves_stage0_0.json     |   87 ++
 .../generated/models/block/phase_lemon_leaves_stage1_0.json     |  133 +++
 .../generated/models/block/phase_lemon_leaves_stage1_1.json     |  133 +++
 .../generated/models/block/phase_lemon_leaves_stage1_2.json     |  110 +++
 .../generated/models/block/phase_lemon_leaves_stage1_3.json     |  133 +++
 .../generated/models/block/phase_lemon_leaves_stage2_0.json     |  291 +++++++
 .../generated/models/block/phase_lemon_leaves_stage2_1.json     |  291 +++++++
 .../generated/models/block/phase_lemon_leaves_stage2_2.json     |  291 +++++++
 .../generated/models/block/phase_lemon_leaves_stage2_3.json     |  291 +++++++
 .../generated/models/block/phase_lemon_leaves_stage3_0.json     |  291 +++++++
 .../generated/models/block/phase_lemon_leaves_stage3_1.json     |  427 ++++++++++
 .../generated/models/block/phase_lemon_leaves_stage3_2.json     |  291 +++++++
 .../generated/models/block/phase_lemon_leaves_stage3_3.json     |  427 ++++++++++
 .../foods/generated/models/block/pogofruit_leaves_stage0_0.json |   87 ++
 .../foods/generated/models/block/pogofruit_leaves_stage1_0.json |  133 +++
 .../foods/generated/models/block/pogofruit_leaves_stage1_1.json |  133 +++
 .../foods/generated/models/block/pogofruit_leaves_stage1_2.json |  110 +++
 .../foods/generated/models/block/pogofruit_leaves_stage1_3.json |  133 +++
 .../foods/generated/models/block/pogofruit_leaves_stage2_0.json |  291 +++++++
 .../foods/generated/models/block/pogofruit_leaves_stage2_1.json |  291 +++++++
 .../foods/generated/models/block/pogofruit_leaves_stage2_2.json |  291 +++++++
 .../foods/generated/models/block/pogofruit_leaves_stage2_3.json |  291 +++++++
 .../foods/generated/models/block/pogofruit_leaves_stage3_0.json |  291 +++++++
 .../foods/generated/models/block/pogofruit_leaves_stage3_1.json |  427 ++++++++++
 .../foods/generated/models/block/pogofruit_leaves_stage3_2.json |  291 +++++++
 .../foods/generated/models/block/pogofruit_leaves_stage3_3.json |  427 ++++++++++
 .../generated/models/block/polaricherry_leaves_stage0_0.json    |   87 ++
 .../generated/models/block/polaricherry_leaves_stage1_0.json    |  133 +++
 .../generated/models/block/polaricherry_leaves_stage1_1.json    |  133 +++
 .../generated/models/block/polaricherry_leaves_stage1_2.json    |  110 +++
 .../generated/models/block/polaricherry_leaves_stage1_3.json    |  133 +++
 .../generated/models/block/polaricherry_leaves_stage2_0.json    |  291 +++++++
 .../generated/models/block/polaricherry_leaves_stage2_1.json    |  291 +++++++
 .../generated/models/block/polaricherry_leaves_stage2_2.json    |  291 +++++++
 .../generated/models/block/polaricherry_leaves_stage2_3.json    |  291 +++++++
 .../generated/models/block/polaricherry_leaves_stage3_0.json    |  291 +++++++
 .../generated/models/block/polaricherry_leaves_stage3_1.json    |  427 ++++++++++
 .../generated/models/block/polaricherry_leaves_stage3_2.json    |  291 +++++++
 .../generated/models/block/polaricherry_leaves_stage3_3.json    |  427 ++++++++++
 .../generated/models/block/pomegranite_leaves_stage0_0.json     |   87 ++
 .../generated/models/block/pomegranite_leaves_stage1_0.json     |  133 +++
 .../generated/models/block/pomegranite_leaves_stage1_1.json     |  133 +++
 .../generated/models/block/pomegranite_leaves_stage1_2.json     |  110 +++
 .../generated/models/block/pomegranite_leaves_stage1_3.json     |  133 +++
 .../generated/models/block/pomegranite_leaves_stage2_0.json     |  291 +++++++
 .../generated/models/block/pomegranite_leaves_stage2_1.json     |  291 +++++++
 .../generated/models/block/pomegranite_leaves_stage2_2.json     |  291 +++++++
 .../generated/models/block/pomegranite_leaves_stage2_3.json     |  291 +++++++
 .../generated/models/block/pomegranite_leaves_stage3_0.json     |  291 +++++++
 .../generated/models/block/pomegranite_leaves_stage3_1.json     |  427 ++++++++++
 .../generated/models/block/pomegranite_leaves_stage3_2.json     |  291 +++++++
 .../generated/models/block/pomegranite_leaves_stage3_3.json     |  427 ++++++++++
 .../generated/models/block/prickle_pear_leaves_stage0_0.json    |   87 ++
 .../generated/models/block/prickle_pear_leaves_stage1_0.json    |  133 +++
 .../generated/models/block/prickle_pear_leaves_stage1_1.json    |  133 +++
 .../generated/models/block/prickle_pear_leaves_stage1_2.json    |  110 +++
 .../generated/models/block/prickle_pear_leaves_stage1_3.json    |  133 +++
 .../generated/models/block/prickle_pear_leaves_stage2_0.json    |  291 +++++++
 .../generated/models/block/prickle_pear_leaves_stage2_1.json    |  291 +++++++
 .../generated/models/block/prickle_pear_leaves_stage2_2.json    |  291 +++++++
 .../generated/models/block/prickle_pear_leaves_stage2_3.json    |  291 +++++++
 .../generated/models/block/prickle_pear_leaves_stage3_0.json    |  291 +++++++
 .../generated/models/block/prickle_pear_leaves_stage3_1.json    |  427 ++++++++++
 .../generated/models/block/prickle_pear_leaves_stage3_2.json    |  291 +++++++
 .../generated/models/block/prickle_pear_leaves_stage3_3.json    |  427 ++++++++++
 .../generated/models/block/silver_parsnip_crop_stage0.json      |  143 ++++
 .../generated/models/block/silver_parsnip_crop_stage1.json      |  143 ++++
 .../generated/models/block/silver_parsnip_crop_stage2.json      |  202 +++++
 .../generated/models/block/silver_parsnip_crop_stage3.json      |  202 +++++
 .../foods/generated/models/block/water_lettuce_crop_stage0.json |   95 +++
 .../foods/generated/models/block/water_lettuce_crop_stage1.json |  236 ++++++
 .../foods/generated/models/block/water_lettuce_crop_stage2.json |  318 +++++++
 .../foods/generated/models/block/water_lettuce_crop_stage3.json |  318 +++++++
 .../foods/generated/textures/block/cuberry_blossom.png          |  Bin 0 -> 192 bytes
 .../foods/generated/textures/block/cuberry_fruit.png            |  Bin 0 -> 428 bytes
 .../foods/generated/textures/block/cuberry_leaves.png           |  Bin 0 -> 489 bytes
 docs/art_spec_v7/foods/generated/textures/block/cuberry_log.png |  Bin 0 -> 349 bytes
 .../foods/generated/textures/block/cuberry_log_top.png          |  Bin 0 -> 345 bytes
 .../foods/generated/textures/block/cuberry_sapling.png          |  Bin 0 -> 443 bytes
 .../foods/generated/textures/block/heart_beet_produce.png       |  Bin 0 -> 308 bytes
 .../foods/generated/textures/block/heart_beet_stage0.png        |  Bin 0 -> 139 bytes
 .../foods/generated/textures/block/heart_beet_stage1.png        |  Bin 0 -> 248 bytes
 .../foods/generated/textures/block/heart_beet_stage2.png        |  Bin 0 -> 328 bytes
 .../foods/generated/textures/block/heart_beet_stage3.png        |  Bin 0 -> 392 bytes
 .../foods/generated/textures/block/mint_mango_blossom.png       |  Bin 0 -> 192 bytes
 .../foods/generated/textures/block/mint_mango_fruit.png         |  Bin 0 -> 282 bytes
 .../foods/generated/textures/block/mint_mango_leaves.png        |  Bin 0 -> 506 bytes
 .../foods/generated/textures/block/mint_mango_log.png           |  Bin 0 -> 367 bytes
 .../foods/generated/textures/block/mint_mango_log_top.png       |  Bin 0 -> 350 bytes
 .../foods/generated/textures/block/mint_mango_sapling.png       |  Bin 0 -> 459 bytes
 .../foods/generated/textures/block/oca_oca_produce.png          |  Bin 0 -> 308 bytes
 .../foods/generated/textures/block/oca_oca_stage0.png           |  Bin 0 -> 150 bytes
 .../foods/generated/textures/block/oca_oca_stage1.png           |  Bin 0 -> 188 bytes
 .../foods/generated/textures/block/oca_oca_stage2.png           |  Bin 0 -> 246 bytes
 .../foods/generated/textures/block/oca_oca_stage3.png           |  Bin 0 -> 351 bytes
 .../foods/generated/textures/block/odd_onion_produce.png        |  Bin 0 -> 335 bytes
 .../foods/generated/textures/block/odd_onion_stage0.png         |  Bin 0 -> 126 bytes
 .../foods/generated/textures/block/odd_onion_stage1.png         |  Bin 0 -> 233 bytes
 .../foods/generated/textures/block/odd_onion_stage2.png         |  Bin 0 -> 309 bytes
 .../foods/generated/textures/block/odd_onion_stage3.png         |  Bin 0 -> 300 bytes
 .../foods/generated/textures/block/phase_lemon_blossom.png      |  Bin 0 -> 192 bytes
 .../foods/generated/textures/block/phase_lemon_fruit.png        |  Bin 0 -> 315 bytes
 .../foods/generated/textures/block/phase_lemon_leaves.png       |  Bin 0 -> 503 bytes
 .../foods/generated/textures/block/phase_lemon_log.png          |  Bin 0 -> 370 bytes
 .../foods/generated/textures/block/phase_lemon_log_top.png      |  Bin 0 -> 371 bytes
 .../foods/generated/textures/block/phase_lemon_sapling.png      |  Bin 0 -> 450 bytes
 .../foods/generated/textures/block/pogofruit_blossom.png        |  Bin 0 -> 192 bytes
 .../foods/generated/textures/block/pogofruit_fruit.png          |  Bin 0 -> 358 bytes
 .../foods/generated/textures/block/pogofruit_leaves.png         |  Bin 0 -> 493 bytes
 .../foods/generated/textures/block/pogofruit_log.png            |  Bin 0 -> 349 bytes
 .../foods/generated/textures/block/pogofruit_log_top.png        |  Bin 0 -> 345 bytes
 .../foods/generated/textures/block/pogofruit_sapling.png        |  Bin 0 -> 447 bytes
 .../foods/generated/textures/block/polaricherry_blossom.png     |  Bin 0 -> 192 bytes
 .../foods/generated/textures/block/polaricherry_fruit.png       |  Bin 0 -> 305 bytes
 .../foods/generated/textures/block/polaricherry_leaves.png      |  Bin 0 -> 496 bytes
 .../foods/generated/textures/block/polaricherry_log.png         |  Bin 0 -> 358 bytes
 .../foods/generated/textures/block/polaricherry_log_top.png     |  Bin 0 -> 364 bytes
 .../foods/generated/textures/block/polaricherry_sapling.png     |  Bin 0 -> 466 bytes
 .../foods/generated/textures/block/pomegranite_blossom.png      |  Bin 0 -> 192 bytes
 .../foods/generated/textures/block/pomegranite_fruit.png        |  Bin 0 -> 383 bytes
 .../foods/generated/textures/block/pomegranite_leaves.png       |  Bin 0 -> 513 bytes
 .../foods/generated/textures/block/pomegranite_log.png          |  Bin 0 -> 346 bytes
 .../foods/generated/textures/block/pomegranite_log_top.png      |  Bin 0 -> 333 bytes
 .../foods/generated/textures/block/pomegranite_sapling.png      |  Bin 0 -> 465 bytes
 .../foods/generated/textures/block/prickle_pear_blossom.png     |  Bin 0 -> 192 bytes
 .../foods/generated/textures/block/prickle_pear_fruit.png       |  Bin 0 -> 377 bytes
 .../foods/generated/textures/block/prickle_pear_leaves.png      |  Bin 0 -> 500 bytes
 .../foods/generated/textures/block/prickle_pear_log.png         |  Bin 0 -> 368 bytes
 .../foods/generated/textures/block/prickle_pear_log_top.png     |  Bin 0 -> 354 bytes
 .../foods/generated/textures/block/prickle_pear_sapling.png     |  Bin 0 -> 477 bytes
 .../foods/generated/textures/block/silver_parsnip_produce.png   |  Bin 0 -> 293 bytes
 .../foods/generated/textures/block/silver_parsnip_stage0.png    |  Bin 0 -> 126 bytes
 .../foods/generated/textures/block/silver_parsnip_stage1.png    |  Bin 0 -> 233 bytes
 .../foods/generated/textures/block/silver_parsnip_stage2.png    |  Bin 0 -> 311 bytes
 .../foods/generated/textures/block/silver_parsnip_stage3.png    |  Bin 0 -> 305 bytes
 .../generated/textures/block/water_lettuce_head_stage1.png      |  Bin 0 -> 326 bytes
 .../generated/textures/block/water_lettuce_head_stage2.png      |  Bin 0 -> 359 bytes
 .../generated/textures/block/water_lettuce_head_stage3.png      |  Bin 0 -> 351 bytes
 .../generated/textures/block/water_lettuce_head_top_stage1.png  |  Bin 0 -> 234 bytes
 .../generated/textures/block/water_lettuce_head_top_stage2.png  |  Bin 0 -> 296 bytes
 .../generated/textures/block/water_lettuce_head_top_stage3.png  |  Bin 0 -> 324 bytes
 .../generated/textures/block/water_lettuce_leaf2_stage2.png     |  Bin 0 -> 205 bytes
 .../generated/textures/block/water_lettuce_leaf2_stage3.png     |  Bin 0 -> 224 bytes
 .../generated/textures/block/water_lettuce_leaf_stage0.png      |  Bin 0 -> 135 bytes
 .../generated/textures/block/water_lettuce_leaf_stage1.png      |  Bin 0 -> 214 bytes
 .../generated/textures/block/water_lettuce_leaf_stage2.png      |  Bin 0 -> 236 bytes
 .../generated/textures/block/water_lettuce_leaf_stage3.png      |  Bin 0 -> 280 bytes
 docs/art_spec_v7/foods/generated/textures/item/cuberry.png      |  Bin 0 -> 335 bytes
 docs/art_spec_v7/foods/generated/textures/item/heart_beet.png   |  Bin 0 -> 366 bytes
 docs/art_spec_v7/foods/generated/textures/item/mint_mango.png   |  Bin 0 -> 318 bytes
 .../foods/generated/textures/item/moondew_nectar.png            |  Bin 0 -> 298 bytes
 docs/art_spec_v7/foods/generated/textures/item/oca_oca.png      |  Bin 0 -> 350 bytes
 docs/art_spec_v7/foods/generated/textures/item/odd_onion.png    |  Bin 0 -> 345 bytes
 docs/art_spec_v7/foods/generated/textures/item/phase_lemon.png  |  Bin 0 -> 313 bytes
 docs/art_spec_v7/foods/generated/textures/item/pogofruit.png    |  Bin 0 -> 350 bytes
 docs/art_spec_v7/foods/generated/textures/item/polaricherry.png |  Bin 0 -> 262 bytes
 docs/art_spec_v7/foods/generated/textures/item/pomegranite.png  |  Bin 0 -> 335 bytes
 docs/art_spec_v7/foods/generated/textures/item/prickle_pear.png |  Bin 0 -> 340 bytes
 .../foods/generated/textures/item/silver_parsnip.png            |  Bin 0 -> 273 bytes
 .../art_spec_v7/foods/generated/textures/item/water_lettuce.png |  Bin 0 -> 331 bytes
 docs/art_spec_v7/foods/paint_foods.py                           | 1191 +++++++++++++++++++++++++++
 docs/art_spec_v7/foods/previews/cuberry_tree.png                |  Bin 0 -> 508693 bytes
 docs/art_spec_v7/foods/previews/fruit_items.png                 |  Bin 0 -> 82700 bytes
 docs/art_spec_v7/foods/previews/mint_mango_tree.png             |  Bin 0 -> 454255 bytes
 docs/art_spec_v7/foods/previews/phase_lemon_tree.png            |  Bin 0 -> 502647 bytes
 docs/art_spec_v7/foods/previews/pogofruit_tree.png              |  Bin 0 -> 432881 bytes
 docs/art_spec_v7/foods/previews/polaricherry_tree.png           |  Bin 0 -> 462793 bytes
 docs/art_spec_v7/foods/previews/pomegranite_tree.png            |  Bin 0 -> 533787 bytes
 docs/art_spec_v7/foods/previews/prickle_pear_tree.png           |  Bin 0 -> 507627 bytes
 docs/art_spec_v7/foods/previews/trees_all.png                   |  Bin 0 -> 1269608 bytes
 docs/art_spec_v7/foods/previews/veg_crops.png                   |  Bin 0 -> 480816 bytes
 docs/art_spec_v7/foods/previews/veg_items.png                   |  Bin 0 -> 70091 bytes
 docs/art_spec_v7/machines/build_machines.py                     |  265 +++++-
 docs/art_spec_v7/machines/machines.json                         |  810 ++++++++++++------
 docs/art_spec_v7/machines/paint_textures.py                     |   77 +-
 docs/art_spec_v7/machines/previews/_all.png                     |  Bin 1356444 -> 1507331 bytes
 docs/art_spec_v7/machines/previews/plort_intake.png             |  Bin 0 -> 27985 bytes
 docs/art_spec_v7/machines/previews/plort_market.png             |  Bin 114265 -> 174892 bytes
 docs/art_spec_v7/machines/previews/plort_price_board.png        |  Bin 0 -> 13953 bytes
 docs/art_spec_v7/machines/previews/plort_price_board_wall.png   |  Bin 0 -> 57233 bytes
 docs/art_spec_v7/machines/previews/plort_price_sign.png         |  Bin 0 -> 15046 bytes
 docs/art_spec_v7/machines/textures/README.md                    |   14 +-
 .../machines/textures/audit/texture_audit_market_chalk.png      |  Bin 0 -> 26436 bytes
 .../machines/textures/audit/texture_audit_market_chalk_tile.png |  Bin 0 -> 23401 bytes
 .../machines/textures/audit/texture_audit_market_sign.png       |  Bin 0 -> 24068 bytes
 .../machines/textures/audit/texture_audit_nutrient_crystal.png  |  Bin 25779 -> 25930 bytes
 docs/art_spec_v7/machines/textures/examples/board_1x1_pink.png  |  Bin 0 -> 12528 bytes
 docs/art_spec_v7/machines/textures/examples/board_3x1_stall.png |  Bin 0 -> 5305 bytes
 docs/art_spec_v7/machines/textures/examples/board_3x2_list.png  |  Bin 0 -> 13684 bytes
 docs/art_spec_v7/machines/textures/examples/sign_honey.png      |  Bin 0 -> 11948 bytes
 docs/art_spec_v7/machines/textures/examples/sign_pink.png       |  Bin 0 -> 11521 bytes
 docs/art_spec_v7/machines/textures/market_chalk.png             |  Bin 0 -> 379 bytes
 docs/art_spec_v7/machines/textures/market_chalk_tile.png        |  Bin 0 -> 300 bytes
 docs/art_spec_v7/machines/textures/market_sign.png              |  Bin 0 -> 288 bytes
 docs/art_spec_v7/machines/textures/nutrient_crystal.png         |  Bin 424 -> 444 bytes
 docs/art_spec_v7/plorts/README.md                               |   42 +
 docs/art_spec_v7/plorts/audit/texture_audit_angler_plort.png    |  Bin 0 -> 20308 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_batty_plort.png     |  Bin 0 -> 19013 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_boom_plort.png      |  Bin 0 -> 19887 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_cotton_plort.png    |  Bin 0 -> 19118 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_crystal_plort.png   |  Bin 0 -> 20325 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_dervish_plort.png   |  Bin 0 -> 19895 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_fire_plort.png      |  Bin 0 -> 20276 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_flutter_plort.png   |  Bin 0 -> 19787 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_honey_plort.png     |  Bin 0 -> 19026 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_hunter_plort.png    |  Bin 0 -> 18594 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_mosaic_plort.png    |  Bin 0 -> 21929 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_phosphor_plort.png  |  Bin 0 -> 19496 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_pink_plort.png      |  Bin 0 -> 18831 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_puddle_plort.png    |  Bin 0 -> 19583 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_quantum_plort.png   |  Bin 0 -> 20134 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_rad_plort.png       |  Bin 0 -> 19412 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_ringtail_plort.png  |  Bin 0 -> 20225 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_rock_plort.png      |  Bin 0 -> 19475 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_saber_plort.png     |  Bin 0 -> 18978 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_sloomber_plort.png  |  Bin 0 -> 19523 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_tabby_plort.png     |  Bin 0 -> 20757 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_tangle_plort.png    |  Bin 0 -> 20092 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_twin_plort.png      |  Bin 0 -> 20376 bytes
 docs/art_spec_v7/plorts/audit/texture_audit_yolky_plort.png     |  Bin 0 -> 19162 bytes
 docs/art_spec_v7/plorts/paint_plorts.py                         |  318 +++++++
 docs/art_spec_v7/plorts/plorts_sheet.png                        |  Bin 0 -> 256485 bytes
 docs/art_spec_v7/references/batch4/README.md                    |   17 +
 docs/art_spec_v7/references/batch4/dervish/SOURCES.txt          |   10 +
 docs/art_spec_v7/references/batch4/dervish/_index.jpg           |  Bin 0 -> 183831 bytes
 .../batch4/dervish/expressions/yt_ZBVbflIRXp0_maxresdefault.jpg |  Bin 0 -> 87797 bytes
 .../batch4/dervish/expressions/yt_yNoQzUNl8j4_maxresdefault.jpg |  Bin 0 -> 159249 bytes
 .../batch4/dervish/front/yt_4eL4rwnuC6k_maxresdefault.jpg       |  Bin 0 -> 116466 bytes
 .../batch4/dervish/front/yt_bULTzHVeY4I_maxresdefault.jpg       |  Bin 0 -> 128229 bytes
 .../batch4/dervish/front/yt_vdiFm6UzItk_maxresdefault.jpg       |  Bin 0 -> 132297 bytes
 .../dervish/group_angles/yt_c4huEnPDdYg_maxresdefault.jpg       |  Bin 0 -> 130927 bytes
 .../dervish/group_angles/yt_znC7rWoXrcg_maxresdefault.jpg       |  Bin 0 -> 149049 bytes
 .../references/batch4/dervish/ingame/yt_NXMShB4gSdU_hq1.jpg     |  Bin 0 -> 18781 bytes
 .../references/batch4/dervish/ingame/yt_znC7rWoXrcg_hq1.jpg     |  Bin 0 -> 15354 bytes
 docs/art_spec_v7/references/batch4/fire/SOURCES.txt             |   10 +
 docs/art_spec_v7/references/batch4/fire/_index.jpg              |  Bin 0 -> 198153 bytes
 .../batch4/fire/expressions/yt_kVKJmbH9pM8_maxresdefault.jpg    |  Bin 0 -> 129033 bytes
 .../batch4/fire/expressions/yt_rBOOLOz8Dbc_maxresdefault.jpg    |  Bin 0 -> 160670 bytes
 .../batch4/fire/front/yt_2HxzrVurUYc_maxresdefault.jpg          |  Bin 0 -> 122807 bytes
 .../batch4/fire/front/yt_4ZwTlwpHnjo_maxresdefault.jpg          |  Bin 0 -> 113721 bytes
 .../batch4/fire/front/yt_Sfcqozc_TJE_maxresdefault.jpg          |  Bin 0 -> 131615 bytes
 .../batch4/fire/front/yt_buKGjzaCQGs_maxresdefault.jpg          |  Bin 0 -> 132706 bytes
 .../batch4/fire/ingame/yt_RmZotb37_B8_maxresdefault.jpg         |  Bin 0 -> 133135 bytes
 .../references/batch4/fire/ingame/yt_Sfcqozc_TJE_hq2.jpg        |  Bin 0 -> 17357 bytes
 .../references/batch4/fire/ingame/yt_SgbXyFgXAx0_hq1.jpg        |  Bin 0 -> 15433 bytes
 .../references/batch4/fire/ingame/yt_SgbXyFgXAx0_hq2.jpg        |  Bin 0 -> 16383 bytes
 .../references/batch4/fire/ingame/yt_UiC-2h0bQVM_hq3.jpg        |  Bin 0 -> 14108 bytes
 docs/art_spec_v7/references/batch4/mosaic/SOURCES.txt           |   10 +
 docs/art_spec_v7/references/batch4/mosaic/_index.jpg            |  Bin 0 -> 154727 bytes
 .../batch4/mosaic/expressions/yt_IS0qhcQCOfg_maxresdefault.jpg  |  Bin 0 -> 192363 bytes
 .../batch4/mosaic/expressions/yt_OILaRFlEL3Q_maxresdefault.jpg  |  Bin 0 -> 189776 bytes
 .../batch4/mosaic/front/yt_F0_hLgGTXQE_maxresdefault.jpg        |  Bin 0 -> 107869 bytes
 .../batch4/mosaic/front/yt_InVLARgpRLE_maxresdefault.jpg        |  Bin 0 -> 160884 bytes
 .../batch4/mosaic/front/yt_ucqFtyvN5cU_maxresdefault.jpg        |  Bin 0 -> 136809 bytes
 .../references/batch4/mosaic/ingame/yt_IS0qhcQCOfg_hq1.jpg      |  Bin 0 -> 17448 bytes
 .../batch4/mosaic/ingame/yt_kAOrfGz0jg0_maxresdefault.jpg       |  Bin 0 -> 145339 bytes
 docs/art_spec_v7/references/batch4/quantum/SOURCES.txt          |   10 +
 docs/art_spec_v7/references/batch4/quantum/_index.jpg           |  Bin 0 -> 154585 bytes
 .../batch4/quantum/expressions/yt_n4SEfW-SNQo_maxresdefault.jpg |  Bin 0 -> 103803 bytes
 .../batch4/quantum/expressions/yt_tJmRX1W8BkI_maxresdefault.jpg |  Bin 0 -> 150340 bytes
 .../batch4/quantum/front/yt_WtV5n6Xoj9I_maxresdefault.jpg       |  Bin 0 -> 115760 bytes
 .../batch4/quantum/front/yt_sWKlfD4ID6U_maxresdefault.jpg       |  Bin 0 -> 115471 bytes
 .../references/batch4/quantum/ingame/yt_5NW-N8A0hU8_hq1.jpg     |  Bin 0 -> 16227 bytes
 .../references/batch4/quantum/ingame/yt_5NW-N8A0hU8_hq2.jpg     |  Bin 0 -> 17242 bytes
 .../references/batch4/quantum/ingame/yt_a8Cg7ybwuXo_hq2.jpg     |  Bin 0 -> 14145 bytes
 .../references/batch4/quantum/ingame/yt_a8Cg7ybwuXo_hq3.jpg     |  Bin 0 -> 15686 bytes
 .../references/batch4/quantum/ingame/yt_zxjEFsNHR2s_hq3.jpg     |  Bin 0 -> 15790 bytes
 docs/art_spec_v7/references/batch4/saber/SOURCES.txt            |   10 +
 docs/art_spec_v7/references/batch4/saber/_index.jpg             |  Bin 0 -> 172199 bytes
 .../batch4/saber/expressions/yt_O58zNalIKcw_maxresdefault.jpg   |  Bin 0 -> 132969 bytes
 .../batch4/saber/expressions/yt_Si_wyyLWvug_maxresdefault.jpg   |  Bin 0 -> 130384 bytes
 .../batch4/saber/expressions/yt_SvOr8SXRKTM_maxresdefault.jpg   |  Bin 0 -> 224650 bytes
 .../references/batch4/saber/front/yt_SMJM7WMUdxE_hq1.jpg        |  Bin 0 -> 13820 bytes
 .../batch4/saber/front/yt_Si_wyyLWvug_maxresdefault.jpg         |  Bin 0 -> 130384 bytes
 .../references/batch4/saber/front/yt_r17SZRZiqR4_hq3.jpg        |  Bin 0 -> 15275 bytes
 .../batch4/saber/group_angles/yt_yevHIZWwBL0_maxresdefault.jpg  |  Bin 0 -> 178277 bytes
 .../references/batch4/saber/ingame/yt_SMJM7WMUdxE_hq1.jpg       |  Bin 0 -> 13820 bytes
 .../references/batch4/saber/ingame/yt_r17SZRZiqR4_hq3.jpg       |  Bin 0 -> 15275 bytes
 .../references/batch4/saber/user_ingame_happy_front.png         |  Bin 0 -> 2134307 bytes
 .../references/batch4/saber/user_ingame_neutral_3q.png          |  Bin 0 -> 2021813 bytes
 docs/art_spec_v7/references/batch4/sloomber/SOURCES.txt         |   10 +
 docs/art_spec_v7/references/batch4/sloomber/_index.jpg          |  Bin 0 -> 197568 bytes
 .../sloomber/expressions/yt_SIVQZvaX1fg_maxresdefault.jpg       |  Bin 0 -> 83740 bytes
 .../batch4/sloomber/expressions/yt_T7GHqmXT9Vg_hq1.jpg          |  Bin 0 -> 12689 bytes
 .../sloomber/expressions/yt_dC60ah9LRMA_maxresdefault.jpg       |  Bin 0 -> 49782 bytes
 .../sloomber/expressions/yt_evcJbHD397A_maxresdefault.jpg       |  Bin 0 -> 102885 bytes
 .../batch4/sloomber/front/yt_SIVQZvaX1fg_maxresdefault.jpg      |  Bin 0 -> 83740 bytes
 .../batch4/sloomber/front/yt_dYgyOjZSFjc_maxresdefault.jpg      |  Bin 0 -> 133988 bytes
 .../sloomber/group_angles/yt_6aLiwRAJRa8_maxresdefault.jpg      |  Bin 0 -> 133769 bytes
 .../sloomber/group_angles/yt_evcJbHD397A_maxresdefault.jpg      |  Bin 0 -> 102885 bytes
 .../references/batch4/sloomber/ingame/yt_6aLiwRAJRa8_hq1.jpg    |  Bin 0 -> 15210 bytes
 .../references/batch4/sloomber/ingame/yt_6aLiwRAJRa8_hq2.jpg    |  Bin 0 -> 13077 bytes
 .../references/batch4/sloomber/ingame/yt_6aLiwRAJRa8_hq3.jpg    |  Bin 0 -> 12243 bytes
 .../batch4/sloomber/ingame/yt_6aLiwRAJRa8_maxresdefault.jpg     |  Bin 0 -> 133769 bytes
 docs/art_spec_v7/references/batch4/tangle/SOURCES.txt           |   10 +
 docs/art_spec_v7/references/batch4/tangle/_index.jpg            |  Bin 0 -> 162370 bytes
 .../batch4/tangle/expressions/yt_G_D0GkBS2yw_maxresdefault.jpg  |  Bin 0 -> 166855 bytes
 .../batch4/tangle/expressions/yt_S71dtV_dzg8_maxresdefault.jpg  |  Bin 0 -> 144552 bytes
 .../batch4/tangle/expressions/yt_ntbv3UPn4NE_maxresdefault.jpg  |  Bin 0 -> 126499 bytes
 .../batch4/tangle/front/yt_IqHzXPCKKHI_maxresdefault.jpg        |  Bin 0 -> 125288 bytes
 .../batch4/tangle/front/yt_RxVVpYGAgBM_maxresdefault.jpg        |  Bin 0 -> 124988 bytes
 .../references/batch4/tangle/front/yt_ntbv3UPn4NE_hq1.jpg       |  Bin 0 -> 7635 bytes
 .../references/batch4/tangle/ingame/yt_G_D0GkBS2yw_hq3.jpg      |  Bin 0 -> 53184 bytes
 .../references/batch4/tangle/ingame/yt_Z9qVNFqDufg_hq2.jpg      |  Bin 0 -> 14052 bytes
 .../references/batch4/tangle/ingame/yt_Z9qVNFqDufg_hq3.jpg      |  Bin 0 -> 17379 bytes
 docs/art_spec_v7/references/batch4/twin/SOURCES.txt             |   10 +
 docs/art_spec_v7/references/batch4/twin/_index.jpg              |  Bin 0 -> 211062 bytes
 .../batch4/twin/expressions/yt_BjfL2uWE6H8_maxresdefault.jpg    |  Bin 0 -> 149247 bytes
 .../batch4/twin/expressions/yt_WYNMekGNwGI_maxresdefault.jpg    |  Bin 0 -> 155823 bytes
 .../batch4/twin/front/yt_-DSfZkDcI84_maxresdefault.jpg          |  Bin 0 -> 120018 bytes
 .../batch4/twin/front/yt_9IfXRnfHokY_maxresdefault.jpg          |  Bin 0 -> 133685 bytes
 .../batch4/twin/front/yt_S2f5PHmlt0Y_maxresdefault.jpg          |  Bin 0 -> 68576 bytes
 .../batch4/twin/gordo/yt_BjfL2uWE6H8_maxresdefault.jpg          |  Bin 0 -> 149247 bytes
 .../batch4/twin/gordo/yt_WwgL-gwdoJY_maxresdefault.jpg          |  Bin 0 -> 139345 bytes
 .../references/batch4/twin/ingame/yt_-DSfZkDcI84_hq1.jpg        |  Bin 0 -> 14926 bytes
 .../references/batch4/twin/ingame/yt_-DSfZkDcI84_hq2.jpg        |  Bin 0 -> 13720 bytes
 .../references/batch4/twin/ingame/yt_S2f5PHmlt0Y_hq2.jpg        |  Bin 0 -> 14040 bytes
 .../references/batch4/twin/ingame/yt_S2f5PHmlt0Y_hq3.jpg        |  Bin 0 -> 13052 bytes
 .../batch4/twin/statues_angles/yt_HqubfnNsaCc_hq1.jpg           |  Bin 0 -> 13999 bytes
 .../batch4/twin/statues_angles/yt_HqubfnNsaCc_hq2.jpg           |  Bin 0 -> 15125 bytes
 docs/art_spec_v7/references/batch4/yolky/SOURCES.txt            |   10 +
 docs/art_spec_v7/references/batch4/yolky/_index.jpg             |  Bin 0 -> 197250 bytes
 .../batch4/yolky/expressions/yt_3ALS6I54vS0_maxresdefault.jpg   |  Bin 0 -> 78842 bytes
 .../batch4/yolky/expressions/yt_KTF6gDR0SiQ_maxresdefault.jpg   |  Bin 0 -> 112270 bytes
 .../batch4/yolky/expressions/yt_haNLqr5eTEE_maxresdefault.jpg   |  Bin 0 -> 120988 bytes
 .../batch4/yolky/expressions/yt_pH1yI7CCzFI_maxresdefault.jpg   |  Bin 0 -> 102929 bytes
 .../batch4/yolky/expressions/yt_po3N6ef4kTA_maxresdefault.jpg   |  Bin 0 -> 133020 bytes
 .../batch4/yolky/front/yt_2BuvC4Jl47g_maxresdefault.jpg         |  Bin 0 -> 117548 bytes
 .../references/batch4/yolky/front/yt_lN1jHVoy9fA_hq1.jpg        |  Bin 0 -> 12964 bytes
 .../batch4/yolky/front/yt_lN1jHVoy9fA_maxresdefault.jpg         |  Bin 0 -> 118065 bytes
 .../batch4/yolky/ingame/yt_I1rD5_oDhRU_maxresdefault.jpg        |  Bin 0 -> 179188 bytes
 .../references/batch4/yolky/ingame/yt_JbDWOJVl_gE_hq1.jpg       |  Bin 0 -> 14707 bytes
 .../references/batch4/yolky/ingame/yt_qB4glJqTDlk_hq3.jpg       |  Bin 0 -> 15756 bytes
 docs/art_spec_v7/references/foods/SOURCES.txt                   |   15 +
 docs/art_spec_v7/references/foods/carrot_sr2.png                |  Bin 0 -> 72572 bytes
 docs/art_spec_v7/references/foods/cuberry_sr2.png               |  Bin 0 -> 82974 bytes
 docs/art_spec_v7/references/foods/heartbeet_sr2.png             |  Bin 0 -> 64348 bytes
 docs/art_spec_v7/references/foods/mintmango_sr2.png             |  Bin 0 -> 38613 bytes
 docs/art_spec_v7/references/foods/moondewnectar_sr2.png         |  Bin 0 -> 48778 bytes
 docs/art_spec_v7/references/foods/ocaoca_sr2.png                |  Bin 0 -> 30587 bytes
 docs/art_spec_v7/references/foods/oddonion_sr2.png              |  Bin 0 -> 86258 bytes
 docs/art_spec_v7/references/foods/phaselemon_sr2.png            |  Bin 0 -> 23868 bytes
 docs/art_spec_v7/references/foods/pogofruit_sr2.png             |  Bin 0 -> 64229 bytes
 docs/art_spec_v7/references/foods/polaricherry_sr2.png          |  Bin 0 -> 49567 bytes
 docs/art_spec_v7/references/foods/pomegranite_sr2.png           |  Bin 0 -> 62151 bytes
 docs/art_spec_v7/references/foods/pricklepear_sr2.png           |  Bin 0 -> 49856 bytes
 docs/art_spec_v7/references/foods/silverparsnip_sr2.png         |  Bin 0 -> 21276 bytes
 docs/art_spec_v7/references/foods/waterlettuce_sr2.png          |  Bin 0 -> 56157 bytes
 docs/art_spec_v7/references/fruit_trees/SOURCES.txt             |   25 +
 docs/art_spec_v7/references/fruit_trees/cuberry_nkvdmLERZlM.jpg |  Bin 0 -> 18602 bytes
 docs/art_spec_v7/references/fruit_trees/cuberry_yrk7JLTu20A.jpg |  Bin 0 -> 37015 bytes
 docs/art_spec_v7/references/fruit_trees/cuberry_zjY00ifJhxM.jpg |  Bin 0 -> 32732 bytes
 .../references/fruit_trees/cuberry_zjY00ifJhxM_max.jpg          |  Bin 0 -> 135771 bytes
 docs/art_spec_v7/references/fruit_trees/garden_JwT4DvS6U-Y.jpg  |  Bin 0 -> 43057 bytes
 docs/art_spec_v7/references/fruit_trees/garden_Q7VA0loH7vc.jpg  |  Bin 0 -> 43803 bytes
 docs/art_spec_v7/references/fruit_trees/garden_qybH8fu3l9Y.jpg  |  Bin 0 -> 41456 bytes
 .../references/fruit_trees/mint_mango_GrsfwpaR3TA.jpg           |  Bin 0 -> 17188 bytes
 .../references/fruit_trees/mint_mango_KwiRxG1VvEA.jpg           |  Bin 0 -> 34095 bytes
 .../references/fruit_trees/mint_mango_KwiRxG1VvEA_max.jpg       |  Bin 0 -> 135927 bytes
 .../references/fruit_trees/mint_mango_OfEkz2pntMQ.jpg           |  Bin 0 -> 33844 bytes
 .../references/fruit_trees/phase_lemon_CiRPNB0JTwo.jpg          |  Bin 0 -> 44858 bytes
 .../references/fruit_trees/phase_lemon_L6a9Xy3Agvk.jpg          |  Bin 0 -> 34886 bytes
 .../references/fruit_trees/phase_lemon_dKgIIaInYHQ.jpg          |  Bin 0 -> 17058 bytes
 .../references/fruit_trees/phase_lemon_dKgIIaInYHQ_max.jpg      |  Bin 0 -> 1097 bytes
 .../references/fruit_trees/pogofruit_IbJzf3mYwn8.jpg            |  Bin 0 -> 16610 bytes
 .../references/fruit_trees/pogofruit_IbJzf3mYwn8_max.jpg        |  Bin 0 -> 119290 bytes
 .../references/fruit_trees/pogofruit_Q7VA0loH7vc.jpg            |  Bin 0 -> 43803 bytes
 .../references/fruit_trees/pogofruit_vvlEkQb-GGo.jpg            |  Bin 0 -> 36467 bytes
 .../references/fruit_trees/polaricherry_NiOYOLiM220.jpg         |  Bin 0 -> 42029 bytes
 .../references/fruit_trees/polaricherry_vXA5nT7aQRE.jpg         |  Bin 0 -> 32671 bytes
 .../references/fruit_trees/polaricherry_vXA5nT7aQRE_max.jpg     |  Bin 0 -> 132691 bytes
 .../references/fruit_trees/polaricherry_vvlEkQb-GGo.jpg         |  Bin 0 -> 36467 bytes
 .../references/fruit_trees/pomegranite_NiOYOLiM220.jpg          |  Bin 0 -> 42029 bytes
 .../references/fruit_trees/pomegranite_hd4pGymu6M8.jpg          |  Bin 0 -> 33015 bytes
 .../references/fruit_trees/pomegranite_hd4pGymu6M8_max.jpg      |  Bin 0 -> 130935 bytes
 .../references/fruit_trees/pomegranite_v9Dcu5M-wso.jpg          |  Bin 0 -> 37277 bytes
 .../references/fruit_trees/prickle_pear_-sS-O9vmmr4.jpg         |  Bin 0 -> 35621 bytes
 .../references/fruit_trees/prickle_pear_3xGRF2rpsdY.jpg         |  Bin 0 -> 34838 bytes
 .../references/fruit_trees/prickle_pear_3xGRF2rpsdY_max.jpg     |  Bin 0 -> 140702 bytes
 .../references/fruit_trees/prickle_pear_f_p45lLdYGg.jpg         |  Bin 0 -> 36818 bytes
 docs/art_spec_v7/references/veg_crops/SOURCES.txt               |   29 +
 docs/art_spec_v7/references/veg_crops/carrot_Q7VA0loH7vc.jpg    |  Bin 0 -> 43803 bytes
 docs/art_spec_v7/references/veg_crops/carrot_RPOdy1XP2WI.jpg    |  Bin 0 -> 26164 bytes
 docs/art_spec_v7/references/veg_crops/carrot_iDCsG-ChF58.jpg    |  Bin 0 -> 23744 bytes
 docs/art_spec_v7/references/veg_crops/carrot_qybH8fu3l9Y.jpg    |  Bin 0 -> 41456 bytes
 docs/art_spec_v7/references/veg_crops/garden_3yXQaOzsJwI.jpg    |  Bin 0 -> 43027 bytes
 .../art_spec_v7/references/veg_crops/garden_3yXQaOzsJwI_max.jpg |  Bin 0 -> 181066 bytes
 docs/art_spec_v7/references/veg_crops/garden_NO6jN6XRjMg.jpg    |  Bin 0 -> 42952 bytes
 docs/art_spec_v7/references/veg_crops/garden_Q7VA0loH7vc.jpg    |  Bin 0 -> 43803 bytes
 docs/art_spec_v7/references/veg_crops/garden_qybH8fu3l9Y.jpg    |  Bin 0 -> 41456 bytes
 .../art_spec_v7/references/veg_crops/heart_beet_AoyBkT59opk.jpg |  Bin 0 -> 37516 bytes
 .../references/veg_crops/heart_beet_AoyBkT59opk_max.jpg         |  Bin 0 -> 135284 bytes
 .../art_spec_v7/references/veg_crops/heart_beet_XopgyeHB18g.jpg |  Bin 0 -> 33096 bytes
 .../references/veg_crops/heart_beet_XopgyeHB18g_max.jpg         |  Bin 0 -> 114340 bytes
 .../art_spec_v7/references/veg_crops/heart_beet_kb_xNMqZchs.jpg |  Bin 0 -> 17502 bytes
 .../art_spec_v7/references/veg_crops/heart_beet_wBhEWmaMmIw.jpg |  Bin 0 -> 34731 bytes
 docs/art_spec_v7/references/veg_crops/oca_oca_8TkcCEfMlmI.jpg   |  Bin 0 -> 33313 bytes
 .../references/veg_crops/oca_oca_8TkcCEfMlmI_max.jpg            |  Bin 0 -> 117508 bytes
 docs/art_spec_v7/references/veg_crops/oca_oca_N9CZx4gsP58.jpg   |  Bin 0 -> 41069 bytes
 docs/art_spec_v7/references/veg_crops/oca_oca_Q7VA0loH7vc.jpg   |  Bin 0 -> 43803 bytes
 docs/art_spec_v7/references/veg_crops/oca_oca_qybH8fu3l9Y.jpg   |  Bin 0 -> 41456 bytes
 docs/art_spec_v7/references/veg_crops/odd_onion_YD11j1toFQ8.jpg |  Bin 0 -> 46101 bytes
 docs/art_spec_v7/references/veg_crops/odd_onion__0lQxMfyaOs.jpg |  Bin 0 -> 32708 bytes
 .../references/veg_crops/odd_onion__0lQxMfyaOs_max.jpg          |  Bin 0 -> 112066 bytes
 docs/art_spec_v7/references/veg_crops/odd_onion_bg9NesSmCgE.jpg |  Bin 0 -> 45200 bytes
 docs/art_spec_v7/references/veg_crops/odd_onion_rnkqPJa36H0.jpg |  Bin 0 -> 36961 bytes
 .../references/veg_crops/silver_parsnip_6FGUjGK9occ.jpg         |  Bin 0 -> 37814 bytes
 .../references/veg_crops/silver_parsnip_NndMY--ot78.jpg         |  Bin 0 -> 36526 bytes
 .../references/veg_crops/silver_parsnip_oeJyVynNnWs.jpg         |  Bin 0 -> 24264 bytes
 .../references/veg_crops/silver_parsnip_puCJH1FeZSs.jpg         |  Bin 0 -> 26258 bytes
 .../references/veg_crops/water_lettuce_6CqKsrjCOVI.jpg          |  Bin 0 -> 37391 bytes
 .../references/veg_crops/water_lettuce_6CqKsrjCOVI_max.jpg      |  Bin 0 -> 150495 bytes
 .../references/veg_crops/water_lettuce_ROe8SuW6XCM.jpg          |  Bin 0 -> 14861 bytes
 .../references/veg_crops/water_lettuce_ROe8SuW6XCM_f1.jpg       |  Bin 0 -> 15165 bytes
 .../references/veg_crops/water_lettuce_ROe8SuW6XCM_f2.jpg       |  Bin 0 -> 14257 bytes
 .../references/veg_crops/water_lettuce_ROe8SuW6XCM_f3.jpg       |  Bin 0 -> 11947 bytes
 .../references/veg_crops/water_lettuce_ROe8SuW6XCM_max.jpg      |  Bin 0 -> 40428 bytes
 .../references/veg_crops/water_lettuce_meE8WZT9QcU.jpg          |  Bin 0 -> 35781 bytes
 .../references/veg_crops/water_lettuce_meE8WZT9QcU_f1.jpg       |  Bin 0 -> 13985 bytes
 .../references/veg_crops/water_lettuce_meE8WZT9QcU_f2.jpg       |  Bin 0 -> 16355 bytes
 .../references/veg_crops/water_lettuce_meE8WZT9QcU_f3.jpg       |  Bin 0 -> 13294 bytes
 .../references/veg_crops/water_lettuce_meE8WZT9QcU_max.jpg      |  Bin 0 -> 127547 bytes
 .../references/veg_crops/water_lettuce_uK2dHvVg4v4.jpg          |  Bin 0 -> 32246 bytes
 .../references/veg_crops/water_lettuce_uK2dHvVg4v4_f1.jpg       |  Bin 0 -> 14380 bytes
 .../references/veg_crops/water_lettuce_uK2dHvVg4v4_f2.jpg       |  Bin 0 -> 15526 bytes
 .../references/veg_crops/water_lettuce_uK2dHvVg4v4_f3.jpg       |  Bin 0 -> 17075 bytes
 .../references/veg_crops/water_lettuce_uK2dHvVg4v4_max.jpg      |  Bin 0 -> 107259 bytes
 docs/art_spec_v7/review/SLIME_REVIEW.md                         |   36 +
 docs/art_spec_v7/review/batch1_ingame.png                       |  Bin 0 -> 541017 bytes
 docs/art_spec_v7/review/batch2_ingame.png                       |  Bin 0 -> 540696 bytes
 docs/art_spec_v7/review/batch3_ingame.png                       |  Bin 0 -> 552159 bytes
 docs/art_spec_v7/review/batch4_night.png                        |  Bin 0 -> 309113 bytes
 docs/art_spec_v7/review/batch4_shapes_v3.png                    |  Bin 0 -> 857041 bytes
 docs/art_spec_v7/review/batch4_shapes_v3_vs_sr2.png             |  Bin 0 -> 549138 bytes
 docs/art_spec_v7/review/batch4_vs_sr2.png                       |  Bin 0 -> 678793 bytes
 docs/art_spec_v7/review/body_textures_before_after.png          |  Bin 0 -> 933142 bytes
 docs/art_spec_v7/review/body_textures_new_all.png               |  Bin 0 -> 1561041 bytes
 docs/art_spec_v7/review/saber_ingame_style_boom_original.png    |  Bin 0 -> 358640 bytes
 docs/art_spec_v7/review/saber_twin_fire_closeup.png             |  Bin 0 -> 419209 bytes
 docs/art_spec_v7/review/slimes_before_after_v2.png              |  Bin 0 -> 947424 bytes
 docs/art_spec_v7/review/slimes_new_v2.png                       |  Bin 0 -> 1569178 bytes
 docs/art_spec_v7/review/twin_shape_boom_mosaic_hard.png         |  Bin 0 -> 833294 bytes
 docs/art_spec_v7/review/veg_crops_cabbage.png                   |  Bin 0 -> 483458 bytes
 docs/art_spec_v7/slime_tex/compare_old_new.png                  |  Bin 0 -> 92573 bytes
 docs/art_spec_v7/slime_tex/paint_slime_textures.py              |  304 +++++++
 docs/collab/BATCH4_FOLLOWUP.md                                  |   47 ++
 docs/collab/PARTNER_PROGRESS.md                                 |  775 ++++++++++-------
 docs/collab/machines_plan.md                                    |   41 +-
 src/main/java/com/pryuan/mcslime/client/StageCaptureHelper.java |   35 +-
 .../java/com/pryuan/mcslime/client/render/SlimeBodyMesh.java    |   39 +-
 src/main/java/com/pryuan/mcslime/client/render/SlimeFace.java   |   33 +-
 .../java/com/pryuan/mcslime/client/render/SlimeTraitMeshes.java |  250 +++---
 src/main/java/com/pryuan/mcslime/gametest/McSlimeGameTests.java |    4 +-
 src/main/java/com/pryuan/mcslime/ranch/RanchZoneTier.java       |    6 +-
 src/main/java/com/pryuan/mcslime/slime/SlimeSpecies.java        |    2 +-
 .../com/pryuan/mcslime/slimepedia/SlimepediaEntryCatalog.java   |    2 +-
 .../resources/assets/mcslime/blockstates/nutrient_soil.json     |   21 +-
 .../resources/assets/mcslime/models/block/nutrient_soil.json    |  734 ++++++++++++++++-
 .../assets/mcslime/models/block/nutrient_soil_alt.json          |  654 +++++++++++++++
 .../assets/mcslime/textures/block/nutrient_crystal.png          |  Bin 0 -> 444 bytes
 .../assets/mcslime/textures/block/nutrient_overlay.png          |  Bin 0 -> 140 bytes
 .../resources/assets/mcslime/textures/block/nutrient_soil.png   |  Bin 445 -> 224 bytes
 .../assets/mcslime/textures/block/nutrient_soil_side.png        |  Bin 0 -> 339 bytes
 .../assets/mcslime/textures/entity/slime/angler_slime.png       |  Bin 1117 -> 2241 bytes
 .../assets/mcslime/textures/entity/slime/batty_slime.png        |  Bin 688 -> 2014 bytes
 .../assets/mcslime/textures/entity/slime/cotton_slime.png       |  Bin 522 -> 1943 bytes
 .../assets/mcslime/textures/entity/slime/crystal_slime.png      |  Bin 753 -> 2001 bytes
 .../assets/mcslime/textures/entity/slime/dervish_slime.png      |  Bin 376 -> 2147 bytes
 .../assets/mcslime/textures/entity/slime/fire_slime.png         |  Bin 419 -> 1920 bytes
 .../assets/mcslime/textures/entity/slime/flutter_slime.png      |  Bin 735 -> 2052 bytes
 .../assets/mcslime/textures/entity/slime/hunter_slime.png       |  Bin 811 -> 2025 bytes
 .../assets/mcslime/textures/entity/slime/mosaic_slime.png       |  Bin 1324 -> 2162 bytes
 .../assets/mcslime/textures/entity/slime/phosphor_slime.png     |  Bin 612 -> 2075 bytes
 .../assets/mcslime/textures/entity/slime/quantum_slime.png      |  Bin 545 -> 2260 bytes
 .../assets/mcslime/textures/entity/slime/rad_slime.png          |  Bin 869 -> 1912 bytes
 .../assets/mcslime/textures/entity/slime/ringtail_slime.png     |  Bin 799 -> 2061 bytes
 .../assets/mcslime/textures/entity/slime/rock_slime.png         |  Bin 609 -> 2038 bytes
 .../assets/mcslime/textures/entity/slime/saber_slime.png        |  Bin 337 -> 2070 bytes
 .../assets/mcslime/textures/entity/slime/sloomber_slime.png     |  Bin 383 -> 2086 bytes
 .../assets/mcslime/textures/entity/slime/tabby_slime.png        |  Bin 597 -> 1934 bytes
 .../assets/mcslime/textures/entity/slime/tangle_slime.png       |  Bin 398 -> 1964 bytes
 .../assets/mcslime/textures/entity/slime/twin_slime.png         |  Bin 572 -> 2153 bytes
 .../assets/mcslime/textures/entity/slime/yolky_slime.png        |  Bin 427 -> 1966 bytes
 .../resources/assets/mcslime/textures/item/angler_plort.png     |  Bin 214 -> 288 bytes
 src/main/resources/assets/mcslime/textures/item/batty_plort.png |  Bin 238 -> 273 bytes
 src/main/resources/assets/mcslime/textures/item/boom_plort.png  |  Bin 214 -> 315 bytes
 .../resources/assets/mcslime/textures/item/cotton_plort.png     |  Bin 265 -> 256 bytes
 .../resources/assets/mcslime/textures/item/crystal_plort.png    |  Bin 238 -> 303 bytes
 .../resources/assets/mcslime/textures/item/dervish_plort.png    |  Bin 181 -> 307 bytes
 src/main/resources/assets/mcslime/textures/item/fire_plort.png  |  Bin 188 -> 286 bytes
 .../resources/assets/mcslime/textures/item/flutter_plort.png    |  Bin 215 -> 297 bytes
 src/main/resources/assets/mcslime/textures/item/honey_plort.png |  Bin 271 -> 260 bytes
 .../resources/assets/mcslime/textures/item/hunter_plort.png     |  Bin 239 -> 242 bytes
 .../resources/assets/mcslime/textures/item/mosaic_plort.png     |  Bin 181 -> 433 bytes
 .../resources/assets/mcslime/textures/item/phosphor_plort.png   |  Bin 264 -> 299 bytes
 src/main/resources/assets/mcslime/textures/item/pink_plort.png  |  Bin 270 -> 247 bytes
 .../resources/assets/mcslime/textures/item/puddle_plort.png     |  Bin 253 -> 297 bytes
 .../resources/assets/mcslime/textures/item/quantum_plort.png    |  Bin 187 -> 296 bytes
 src/main/resources/assets/mcslime/textures/item/rad_plort.png   |  Bin 234 -> 313 bytes
 .../resources/assets/mcslime/textures/item/ringtail_plort.png   |  Bin 217 -> 283 bytes
 src/main/resources/assets/mcslime/textures/item/rock_plort.png  |  Bin 264 -> 293 bytes
 src/main/resources/assets/mcslime/textures/item/saber_plort.png |  Bin 188 -> 285 bytes
 .../resources/assets/mcslime/textures/item/sloomber_plort.png   |  Bin 186 -> 284 bytes
 src/main/resources/assets/mcslime/textures/item/tabby_plort.png |  Bin 263 -> 286 bytes
 .../resources/assets/mcslime/textures/item/tangle_plort.png     |  Bin 182 -> 312 bytes
 src/main/resources/assets/mcslime/textures/item/twin_plort.png  |  Bin 185 -> 299 bytes
 src/main/resources/assets/mcslime/textures/item/yolky_plort.png |  Bin 187 -> 280 bytes
 tools/texture_audit/inspect_texture.py                          |  379 +++++++++
 560 files changed, 33550 insertions(+), 751 deletions(-)
```

### Recent Commits (`git log -n 10`)
- `aaa594a` (2026-11-29) merge: integrate partner/ai-collab Batch 4 base & reference library — PrYuan05
- `a701018` (2026-11-29) docs(batch4): reference library (front / expressions / in-game / angles) and follow-up sheet for Antigravity — Claude
- `9f34698` (2026-11-29) wip(slime): Saber after the user's in-game screenshots; Boom back to Antigravity's crack texture — Claude
- `c6f3f0e` (2026-11-29) wip(slime): Twin back to the original standard shape; Boom cracks and Mosaic tiles hard-edged (no gradient) — Claude
- `dedb86e` (2026-11-29) wip(slime): Saber walrus face, Twin split through the mouth with opposite-colour eyes, tilted Twin orbits — Claude
- `c30eb11` (2026-11-29) wip(slime): special body shapes for Saber (walrus dome + muzzle) and Twin (leaning egg); Fire back to liquid puddle — Claude
- `1b66d21` (2026-11-29) wip(slime): smooth colour transitions on all body textures (only Twin keeps a hard split); blob normals; Dervish ring tilt — Claude
- `84e90b2` (2026-11-29) wip(slime): Batch 4/1-3 model fixes (pending review): round Twin orbs outside body, Fire flame mantle + STANDARD body, Sloomber round clouds, Quantum ripple rings, bigger Tangle flower, Yolky egg white, Dervish two-tone ring, Saber tusks, Hunter tail, Phosphor wings; shared emitBlob helper — Claude
- `c47b32c` (2026-11-29) wip(art): water lettuce colours blend naturally along a 7-step band (pink-purple > violet > blue > light blue > pale cyan) — Claude
- `fadd0b7` (2026-11-29) wip(art): water lettuce heart cube larger (4/6/8 px by stage) — Claude
<!-- AUTO-SYNC:END -->
