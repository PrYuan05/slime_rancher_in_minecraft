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
- [ ] **Stage 6（Wave 2）**：晶粉看板／價格牌 BER 牌面即時寫字＋連體外框、1×1×3 圍欄升級塔、9×9 菜園欄杆＋投放圓頂、自由多邊形／圓形圍欄與物理阻擋史萊姆

---

## 3. 里程碑紀錄（Milestone Log）

- `2026-11-29`：建立多 AI 協作架構（`docs/collab/`、`scripts/collab/`、`.githooks/post-commit`），完成 Stage 1 ~ Stage 3.3 狀態盤點。
- `2026-11-29`：完成 Batch 1–4 全部 24 種 SR2/SR1 史萊姆（包含壓軸 9 種：`Fire` 半透明水窪岩漿+火焰粒子、`Quantum` 量子幻影分身+波紋裙、`Dervish` 0.5 Hz 自轉土星環、`Tangle` 雙層花冠、`Mosaic` 半透明玻璃外殼+內部彩色多面體核心、`Saber` 無耳彎曲劍齒、`Yolky` 荷包蛋蛋白底盤、`Twin` 陰陽雙色+雙軌公轉星球、`Sloomber` 藍紫鐘罩+粉紅內核+雲朵裙）。請 **Partner AI (Claude)** 審核外觀表現與細節並依需求進行微調／修改！
- `2026-11-29`：合併 `partner/ai-collab` 並完成 `BATCH4_FOLLOWUP.md` 全部 9 種精修與專屬表情（`Twin` 改為 SR2 實機半透明發光粉紅／淡青＋大圓嘴、`Sloomber` 新增 `Shape.SLOOMBER` 鐘形＋睡臉小 o 嘴＋夜間柔光、`Quantum` 同網格半透明殘影＋深褐大張嘴＋深琥珀內核、`Fire` 連片火焰披風＋窄距小點眼、`Saber/Tabby/Hunter` 貓嘴 `w` 暨 Saber 劍齒與嘴角無縫黏合、`Tangle` 8 瓣寬大黃花＋`^ ^` 寬笑、`Yolky` 預設瞇眼無嘴＋20 段不規則蛋白、`Dervish` 旋風粒子、`Mosaic` 12 面體足球狀大塊六色彩繪玻璃），已通過實機五視角＋特寫驗收並推送 `origin/main`！
- `2026-11-29`：完成 **Stage 5（Wave 1）** — 全面整合 Partner 作物、7 種 6 px 細樹幹 4–5 格專屬樹冠果樹（`FruitTreeLogBlock`＋`FruitingLeavesBlock`＋灑水器催熟／T3 自動落果）、10 項史萊姆最愛食物串接、3×3×3 多方塊精煉爐實機 3D 轉化為 16 邊形球形精煉爐與三支煙囪、3D 晶粉市場（投入口村莊收購加成最高 +25%、1 px 掛牆看板、2 px 價格牌）、3D 灑水器／寶藏艙與完整合成配方／掉落表／標籤，通過 `./gradlew test` 與 Minecraft 26.3 實機截圖驗收！
<!-- MILESTONE-LOG:END -->

---

## 4. 自動同步遙測（Auto-Sync Telemetry）

<!-- AUTO-SYNC:START -->
- **Last Auto-Sync (UTC)**: `2026-11-29 17:39:02 UTC`
- **Active Branch**: `main` (Telemetry Ref: `main`)
- **Latest Commit**: `25579b5` (`25579b5f2f1f71bb377cba77ff80b51120ae37aa`)
- **Commit Timestamp**: `2026-11-29 17:39:01 +0000`
- **Commit Author**: `PrYuan05`
- **Commit Subject**: art(mobs): vanilla-calibrate all 31 entity textures via inspect_mob_texture.py (30/31 zero-warning)
- **Tracked Status**: `## main` (staged: 0, modified/unstaged: 1, untracked: 0)
- **GOAL.md Check**: OK (`docs/collab/GOAL.md` present)

### Latest Commit Changed Files
```text
docs/art_spec_v7/slime_tex/paint_slime_textures.py                        |  14 +++++++++++++-
 src/main/resources/assets/mcslime/textures/entity/chicken/roostro.png     | Bin 1675 -> 1627 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/angler_slime.png  | Bin 2241 -> 1649 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/batty_slime.png   | Bin 2014 -> 1567 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/cotton_slime.png  | Bin 1943 -> 1633 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/crystal_slime.png | Bin 2001 -> 1630 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/dervish_slime.png | Bin 2147 -> 1778 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/fire_slime.png    | Bin 1920 -> 1574 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/flutter_slime.png | Bin 2052 -> 1646 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/honey_slime.png   | Bin 711 -> 1252 bytes
 .../assets/mcslime/textures/entity/slime/honey_slime_radiant.png          | Bin 707 -> 1238 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/hunter_slime.png  | Bin 2025 -> 1616 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/mosaic_slime.png  | Bin 2134 -> 1541 bytes
 .../resources/assets/mcslime/textures/entity/slime/phosphor_slime.png     | Bin 2075 -> 1661 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/pink_slime.png    | Bin 710 -> 1270 bytes
 .../resources/assets/mcslime/textures/entity/slime/pink_slime_radiant.png | Bin 699 -> 1267 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/puddle_slime.png  | Bin 713 -> 1275 bytes
 .../assets/mcslime/textures/entity/slime/puddle_slime_radiant.png         | Bin 707 -> 1260 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/quantum_slime.png | Bin 2260 -> 1810 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/rad_slime.png     | Bin 1912 -> 1593 bytes
 .../resources/assets/mcslime/textures/entity/slime/ringtail_slime.png     | Bin 2061 -> 1731 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/rock_slime.png    | Bin 2038 -> 1609 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/saber_slime.png   | Bin 2070 -> 1651 bytes
 .../resources/assets/mcslime/textures/entity/slime/sloomber_slime.png     | Bin 2086 -> 1723 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/tabby_slime.png   | Bin 1934 -> 1782 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/tangle_slime.png  | Bin 1964 -> 1605 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/tarr_slime.png    | Bin 3853 -> 2055 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/twin_slime.png    | Bin 2102 -> 1715 bytes
 src/main/resources/assets/mcslime/textures/entity/slime/yolky_slime.png   | Bin 1966 -> 1613 bytes
 29 files changed, 13 insertions(+), 1 deletion(-)
```

### Recent Commits (`git log -n 10`)
- `25579b5` (2026-11-29) art(mobs): vanilla-calibrate all 31 entity textures via inspect_mob_texture.py (30/31 zero-warning) — PrYuan05
- `59974b9` (2026-11-29) feat(slimes): complete BATCH4_FOLLOWUP (cat 'w' mouth, glued Saber tusks, glowing pink/cyan Twin, Sloomber bell, Quantum mesh ghosts, Mosaic hex glass) — PrYuan05
- `aaa594a` (2026-11-29) merge: integrate partner/ai-collab Batch 4 base & reference library — PrYuan05
- `a701018` (2026-11-29) docs(batch4): reference library (front / expressions / in-game / angles) and follow-up sheet for Antigravity — Claude
- `9f34698` (2026-11-29) wip(slime): Saber after the user's in-game screenshots; Boom back to Antigravity's crack texture — Claude
- `c6f3f0e` (2026-11-29) wip(slime): Twin back to the original standard shape; Boom cracks and Mosaic tiles hard-edged (no gradient) — Claude
- `dedb86e` (2026-11-29) wip(slime): Saber walrus face, Twin split through the mouth with opposite-colour eyes, tilted Twin orbits — Claude
- `c30eb11` (2026-11-29) wip(slime): special body shapes for Saber (walrus dome + muzzle) and Twin (leaning egg); Fire back to liquid puddle — Claude
- `1b66d21` (2026-11-29) wip(slime): smooth colour transitions on all body textures (only Twin keeps a hard split); blob normals; Dervish ring tilt — Claude
- `84e90b2` (2026-11-29) wip(slime): Batch 4/1-3 model fixes (pending review): round Twin orbs outside body, Fire flame mantle + STANDARD body, Sloomber round clouds, Quantum ripple rings, bigger Tangle flower, Yolky egg white, Dervish two-tone ring, Saber tusks, Hunter tail, Phosphor wings; shared emitBlob helper — Claude
<!-- AUTO-SYNC:END -->
