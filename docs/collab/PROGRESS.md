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

- [ ] **Stage 3.4**：Largo 可組合融合引擎（`1.8x` 雙種族色盤與可組合特徵插槽，排除 Puddle & Fire）
- [ ] **Stage 3.5**：Radiant 變異特效與 Gordo 巨型史萊姆
- [ ] **Stage 4**：SR2 Chickens（原版骨架＋高辨識度變種貼圖與生態）
- [ ] **Stage 5**：Items & Machines（Vacpack、Plort Market、Refinery、Slimepedia UI）
- [ ] **Future**：SR2 Slimes Batch 1–4

---

## 3. 里程碑紀錄（Milestone Log）

- `2026-11-29`：建立多 AI 協作架構（`docs/collab/`、`scripts/collab/`、`.githooks/post-commit`），完成 Stage 1 ~ Stage 3.3 狀態盤點。
<!-- MILESTONE-LOG:END -->

---

## 4. 自動同步遙測（Auto-Sync Telemetry）

<!-- AUTO-SYNC:START -->
- **Last Auto-Sync (UTC)**: `2026-11-29 06:20:32 UTC`
- **Active Branch**: `main` (Telemetry Ref: `main`)
- **Latest Commit**: `42ee294` (`42ee2947177377fdefb7355c41a0265b6195f2c5`)
- **Commit Timestamp**: `2026-11-29 03:16:50 +0000`
- **Commit Author**: `PrYuan05`
- **Commit Subject**: docs: art spec v6 handoff package (SR2 jelly slimes, vector faces, gravity-sag body)
- **Tracked Status**: `## main` (staged: 0, modified/unstaged: 25, untracked: 13)
- **GOAL.md Check**: OK (`docs/collab/GOAL.md` present)

### Latest Commit Changed Files
```text
docs/art_spec_v6/HANDOFF.md                      | 116 +++++++
 docs/art_spec_v6/MCSLIME_ART_SPEC.md             | 334 ++++++++++++++++++++
 docs/art_spec_v6/examples/README_examples.md     | 312 +++++++++++++++++++
 docs/art_spec_v6/examples/SlimeBodyMesh.java     | 435 ++++++++++++++++++++++++++
 docs/art_spec_v6/examples/SlimeFace.java         | 604 ++++++++++++++++++++++++++++++++++++
 docs/art_spec_v6/examples/body_sag.gif           | Bin 0 -> 379021 bytes
 docs/art_spec_v6/examples/body_sag.png           | Bin 0 -> 618272 bytes
 docs/art_spec_v6/examples/face_expressions.png   | Bin 0 -> 652137 bytes
 docs/art_spec_v6/examples/face_feral.gif         | Bin 0 -> 213654 bytes
 docs/art_spec_v6/examples/face_feral.png         | Bin 0 -> 1225222 bytes
 docs/art_spec_v6/examples/face_morph.gif         | Bin 0 -> 183047 bytes
 docs/art_spec_v6/examples/face_morph.png         | Bin 0 -> 171367 bytes
 docs/art_spec_v6/examples/face_white.png         | Bin 0 -> 70 bytes
 docs/art_spec_v6/examples/feral_eyes.png         | Bin 0 -> 123567 bytes
 docs/art_spec_v6/examples/feral_eyes_on_pink.png | Bin 0 -> 198474 bytes
 docs/art_spec_v6/examples/pink_plort.png         | Bin 0 -> 295 bytes
 docs/art_spec_v6/examples/pink_slime.geo.json    | 315 +++++++++++++++++++
 docs/art_spec_v6/examples/pink_slime.png         | Bin 0 -> 710 bytes
 docs/art_spec_v6/examples/pink_slime_halo.png    | Bin 0 -> 370 bytes
 docs/art_spec_v6/examples/preview_plort.png      | Bin 0 -> 59048 bytes
 docs/art_spec_v6/examples/preview_slime.png      | Bin 0 -> 400301 bytes
 docs/art_spec_v6/examples/preview_textures.png   | Bin 0 -> 127584 bytes
 docs/art_spec_v6/references/sr2_face_1.png       | Bin 0 -> 12517 bytes
 docs/art_spec_v6/references/sr2_face_2.png       | Bin 0 -> 48237 bytes
 docs/art_spec_v6/references/sr2_face_3.png       | Bin 0 -> 92900 bytes
 docs/art_spec_v6/references/sr2_face_4.png       | Bin 0 -> 28394 bytes
 docs/art_spec_v6/references/sr2_face_5.png       | Bin 0 -> 74364 bytes
 docs/art_spec_v6/references/sr2_feral.png        | Bin 0 -> 223101 bytes
 docs/art_spec_v6/work/body_mesh.py               | 641 ++++++++++++++++++++++++++++++++++++++
 docs/art_spec_v6/work/body_previews.py           | 245 +++++++++++++++
 docs/art_spec_v6/work/build_assets.py            | 352 +++++++++++++++++++++
 docs/art_spec_v6/work/face.py                    | 720 +++++++++++++++++++++++++++++++++++++++++++
 docs/art_spec_v6/work/face_previews.py           | 282 +++++++++++++++++
 docs/art_spec_v6/work/feral_previews.py          | 254 +++++++++++++++
 docs/art_spec_v6/work/g2.txt                     |  16 +
 docs/art_spec_v6/work/geo_render.py              | 218 +++++++++++++
 docs/art_spec_v6/work/make_previews.py           | 263 ++++++++++++++++
 37 files changed, 5107 insertions(+)
```

### Recent Commits (`git log -n 10`)
- `42ee294` (2026-11-29) docs: art spec v6 handoff package (SR2 jelly slimes, vector faces, gravity-sag body) — PrYuan05
- `a7dd88d` (2026-11-28) art(textures): v3 SR2-authentic overhaul (candy palette, chunky vacpack, slime/chicken eggs, functional ranch machines, bright jelly slimes) — PrYuan05
- `3f327e8` (2026-11-28) art(textures): overhaul all 71 mcslime textures to Jappa Vanilla+ style & add translucent face/chicken 3D layers — PrYuan05
- `e8f38f5` (2026-11-28) feat(mcslime): implement & verify Phase 1 Slime Rancher mod for Minecraft 26.3 NeoForge — PrYuan05
<!-- AUTO-SYNC:END -->
