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
<!-- MILESTONE-LOG:END -->

---

## 4. 自動同步遙測（Auto-Sync Telemetry）

<!-- AUTO-SYNC:START -->
- **Last Auto-Sync (UTC)**: `2026-11-29 13:11:14 UTC`
- **Active Branch**: `main` (Telemetry Ref: `main`)
- **Latest Commit**: `fb241b4` (`fb241b406891e2acac799e1c122290067d907a8f`)
- **Commit Timestamp**: `2026-11-29 13:11:13 +0000`
- **Commit Author**: `PrYuan05`
- **Commit Subject**: feat(slime): add Batch 3 SR2 slimes (Boom, Rad, translucent prismatic Crystal, Hunter)
- **Tracked Status**: `## main` (staged: 0, modified/unstaged: 1, untracked: 2)
- **GOAL.md Check**: OK (`docs/collab/GOAL.md` present)

### Latest Commit Changed Files
```text
src/main/java/com/pryuan/mcslime/client/McSlimeClient.java      |   4 +
 src/main/java/com/pryuan/mcslime/client/StageCaptureHelper.java |  78 +++++-
 .../java/com/pryuan/mcslime/client/render/SlimeBodyMesh.java    |  40 +++
 .../com/pryuan/mcslime/client/render/SlimeBodyRenderer.java     |  26 +-
 src/main/java/com/pryuan/mcslime/client/render/SlimeFace.java   |  16 ++
 .../java/com/pryuan/mcslime/client/render/SlimeTraitMeshes.java | 363 ++++++++++++++++++++++++++--
 .../java/com/pryuan/mcslime/registry/McSlimeCreativeTabs.java   |   8 +
 src/main/java/com/pryuan/mcslime/registry/McSlimeEntities.java  |  36 +++
 src/main/java/com/pryuan/mcslime/registry/McSlimeItems.java     |  16 ++
 src/main/java/com/pryuan/mcslime/slime/SlimeSpecies.java        |  68 ++++++
 src/main/resources/assets/mcslime/items/boom_plort.json         |   6 +
 .../resources/assets/mcslime/items/boom_slime_spawn_egg.json    |   6 +
 src/main/resources/assets/mcslime/items/crystal_plort.json      |   6 +
 .../resources/assets/mcslime/items/crystal_slime_spawn_egg.json |   6 +
 src/main/resources/assets/mcslime/items/hunter_plort.json       |   6 +
 .../resources/assets/mcslime/items/hunter_slime_spawn_egg.json  |   6 +
 src/main/resources/assets/mcslime/items/rad_plort.json          |   6 +
 .../resources/assets/mcslime/items/rad_slime_spawn_egg.json     |   6 +
 src/main/resources/assets/mcslime/lang/en_us.json               |  14 +-
 src/main/resources/assets/mcslime/lang/zh_tw.json               |  14 +-
 src/main/resources/assets/mcslime/models/item/boom_plort.json   |   6 +
 .../assets/mcslime/models/item/boom_slime_spawn_egg.json        |   6 +
 .../resources/assets/mcslime/models/item/crystal_plort.json     |   6 +
 .../assets/mcslime/models/item/crystal_slime_spawn_egg.json     |   6 +
 src/main/resources/assets/mcslime/models/item/hunter_plort.json |   6 +
 .../assets/mcslime/models/item/hunter_slime_spawn_egg.json      |   6 +
 src/main/resources/assets/mcslime/models/item/rad_plort.json    |   6 +
 .../assets/mcslime/models/item/rad_slime_spawn_egg.json         |   6 +
 .../assets/mcslime/textures/entity/slime/boom_slime.png         | Bin 0 -> 1088 bytes
 .../assets/mcslime/textures/entity/slime/crystal_slime.png      | Bin 0 -> 753 bytes
 .../assets/mcslime/textures/entity/slime/hunter_slime.png       | Bin 0 -> 811 bytes
 .../assets/mcslime/textures/entity/slime/rad_slime.png          | Bin 0 -> 869 bytes
 src/main/resources/assets/mcslime/textures/item/boom_plort.png  | Bin 0 -> 214 bytes
 .../assets/mcslime/textures/item/boom_slime_spawn_egg.png       | Bin 0 -> 220 bytes
 .../resources/assets/mcslime/textures/item/crystal_plort.png    | Bin 0 -> 238 bytes
 .../assets/mcslime/textures/item/crystal_slime_spawn_egg.png    | Bin 0 -> 228 bytes
 .../resources/assets/mcslime/textures/item/hunter_plort.png     | Bin 0 -> 239 bytes
 .../assets/mcslime/textures/item/hunter_slime_spawn_egg.png     | Bin 0 -> 231 bytes
 src/main/resources/assets/mcslime/textures/item/rad_plort.png   | Bin 0 -> 234 bytes
 .../assets/mcslime/textures/item/rad_slime_spawn_egg.png        | Bin 0 -> 226 bytes
 40 files changed, 750 insertions(+), 29 deletions(-)
```

### Recent Commits (`git log -n 10`)
- `fb241b4` (2026-11-29) feat(slime): add Batch 3 SR2 slimes (Boom, Rad, translucent prismatic Crystal, Hunter) — PrYuan05
- `408344f` (2026-11-29) feat(slime): add Batch 2 SR2 slimes (Angler, Batty, Flutter, Ringtail) + rounded patterned wings & opacity tuning — PrYuan05
- `d5dadbd` (2026-11-29) feat(slime): add Batch 1 SR2 slimes (Tabby, Rock, Phosphor, Cotton) + composable 3D trait meshes — PrYuan05
- `a1676ab` (2026-11-29) feat(chickens): complete Stage 4 vanilla-native Temperate+3D comb/tail Hen Hen & Roostro and BabyChickenModel Chickadoo — PrYuan05
- `baa80c2` (2026-11-29) feat(slime): complete Stage 3.5 Radiant variants, body-matched honeycomb crown, and deformable jelly Gordo — PrYuan05
- `1a85814` (2026-11-29) feat(largo): add GeckoLib 5.5.7 and Stage 3.4 composable 1.85x Largo fusion engine — PrYuan05
- `cfebb85` (2026-11-29) feat(tarr): implement art_spec_v7 near-black body, thin rainbow streaks, and crisp zero-halo 3D bite maw — PrYuan05
- `9e0a423` (2026-11-29) feat(slime): Stage 1-3.3 deformable jelly slimes (Pink, Honey, Puddle, 1.8x Tarr with glowing rainbow bite maw) & art_spec_v6 feral faces — PrYuan05
- `43e0136` (2026-11-29) chore(collab): add multi-AI collab docs, git/Claude Code hooks, and partner sync scripts — PrYuan05
- `42ee294` (2026-11-29) docs: art spec v6 handoff package (SR2 jelly slimes, vector faces, gravity-sag body) — PrYuan05
<!-- AUTO-SYNC:END -->
