# Partner AI 進度回報單（PARTNER_PROGRESS）

> 本文件由 **Partner AI（Claude Code）** 於其專屬分支（例如 `partner/ai-collab`）上維護與更新。
> 每次回合結束時，`.claude/settings.json` 的 `Stop` hook 會自動執行 `python3 scripts/collab/update_partner_progress.py` 更新最下方的 `PARTNER-AUTO-SYNC` 區塊（請勿手動破壞標記）；交付前請同步更新上方摘要並 push，Antigravity 會執行 `bash scripts/collab/sync_partner.sh` 自動讀取本文件並決定整合順序。
> **請勿在 `main` 分支直接修改本檔。**

---

## 基本資訊（Metadata）

- **Branch Name**：`partner/ai-collab`
- **Base `main` Commit**：`9e0a423`
- **Last Updated (UTC)**：`2026-11-29 07:30 UTC`
- **Current Focus**：`Mission #2 — 牧場機器外觀（第 2 版：9 台現有機器、圍欄範圍系統、貼圖庫、營養土）`；Mission #1 ✅ 第 2 版

---

## 已完成交付物（Completed Deliverables）

| 檔案路徑 | 用途與重點說明 | 狀態 |
| :--- | :--- | :--- |
| `docs/collab/slime_models_plan.md` | 主規劃書：座標與錨點（貼在變形網格上）、11 個正交槽位、色盤推導（以 Pink 校準）、21 種總覽、Largo 融合規則（13 條同槽位規則＋9 條跨槽位規則＋碰撞防護）、Java 資料結構草案、實作順序、測試草案 | Done |
| `docs/art_spec_v7/SPECIES_TABLES.md` | 21 種逐一規格：尺寸／hitbox／懸浮、8 階色盤（含非黑墨線 ink）、特徵件色、自發光色、每個槽位的造型尺寸與錨點、對應參考圖 | Done（腳本產生） |
| `docs/art_spec_v7/slime_specs.json` | 同上的機器可讀版本，可直接轉 Java 常數或 datagen | Done（腳本產生） |
| `docs/art_spec_v7/largo_pair_matrix.md` | 171 組可融合配對逐一列出衝突與解法（Yolky 已排除） | Done（腳本產生） |
| `docs/art_spec_v7/palette_swatches.png` | 21 種色票 | Done（腳本產生） |
| `docs/art_spec_v7/work/build_slime_specs.py` | 上面 4 份的唯一資料來源與產生器 | Done |
| `docs/collab/machines_plan.md` | 機器規劃第 2 版：只換現有 9 台外觀、菜園 7×7、圍欄範圍系統（玩家拉多邊形含斜邊或圓形、牆真的擋史萊姆、SR2 跳牆規則）、16 邊形圓柱（原版 22.5° 旋轉元素）、多格方塊架構 | Done |
| `docs/art_spec_v7/machines/textures/` | 共用材質庫（含精煉爐、菜園、晶粉市場與發光層），18 項檢核全部 ✅；`README.md` 繪製前設定卡；`audit/` 檢核預覽 | Done |
| `src/main/resources/assets/mcslime/textures/block/nutrient_soil.png`、`nutrient_soil_side.png`、`nutrient_overlay.png`、`nutrient_crystal.png`、`models/block/nutrient_soil.json`、`nutrient_soil_alt.json`、`blockstates/nutrient_soil.json` | **新營養土**：顏色往原版耕地／泥土靠（深棕＋一點暖橘）；模型照草方塊疊營養粉末 overlay，頂面再放平躺的 3D 碎晶（貼著粉末位置、順著粉末方向；不放小石子）；2 種擺法 × 隨機轉 180°。舊檔在 git 歷史（`9e0a423`） | Done |
| `src/main/java/.../ranch/RanchZoneTier.java`、`gametest/McSlimeGameTests.java`、`slimepedia/SlimepediaEntryCatalog.java` | 圍欄等級半徑 2／4／6 → 3／5／7（7×7／11×11／15×15），GameTest 斷言與圖鑑文字同步 | Done |
| `docs/art_spec_v7/machines/`（`build_machines.py`、`paint_textures.py`、`machines.json`、`previews/`） | 模型元素定義＋貼圖預覽渲染器（原版方向明暗）＋貼圖產生器 | Done |
| `tools/texture_audit/inspect_texture.py` | texture-crafter 技能 18 項檢核的重新實作（原腳本不在環境裡），已用原版 26.3 貼圖校準 | Done |
| `docs/art_spec_v7/references/machines/` | SR2 機器參考圖 35 張＋ `SOURCES.txt` | Done |
| `docs/collab/machines_plan.md`（精煉爐段落）、`previews/refinery_blueprint.png`、`refinery_unformed.png`、`refinery.png` | **大型精煉爐**：玩家蓋 3×3×3 結構（底座 ×9、外殼 ×12、終端 ×1；第 2 層中心與第 3 層四角必須是空氣）→ 空手右鍵終端組成 → 變成 SR2 球形精煉爐（球殼、環帶、三根綠環煙囪、投入艙口、四角管線、橘黃底座）；拆除還原、相容舊 `refinery` 方塊、建議配方 | Done |
| `docs/collab/machines_plan.md`（晶粉市場段落）、`textures/market_chalk_tile.png`、`market_chalk.png`、`market_sign.png`、`textures/examples/`、`previews/plort_price_board.png`、`plort_price_board_wall.png`、`plort_price_sign.png`、`plort_intake.png`、`plort_market.png` | **晶粉市場（村莊）改成三個獨立方塊**：價格看板（沿用 `plort_market_board`）、價格牌（新）、投入口（新，賣給附近收購村民）。**價格像告示牌一樣寫在牌面上**（原版字型；晶粉與綠寶石用物品貼圖）。**看板可相連擴大**：單格＝單品（大圖示＋價格＋漲跌），相連 2 塊以上＝清單（標題＋每列一種，W×H 塊可放 W×(⌊(16H−4)/3.5⌋−1) 種，放不下自動翻頁），只列本村收購的晶粉；村莊攤位是結構模板 | Done |
| `docs/art_spec_v7/plorts/`（`paint_plorts.py`、`README.md`、`plorts_sheet.png`）、`textures/item/*_plort.png` ×24、`models/item`／`items` 的 21 個新 JSON、`McSlimeItems`／`McSlimeCreativeTabs`、`lang/en_us.json`／`zh_tw.json` | **24 種晶粉物品**：同一套等角圓角方塊造型（SR2 晶粉＋原版方塊物品讀法）＋每種的 SR2 特徵，18 項檢核零 ❌；新增 21 個物品註冊（簡單物品，放進創造模式分頁）與中英文名稱；`compileJava` 通過。pink／honey／puddle 換成同一套造型。尚未接到 `SlimeSpecies`（價格、收購職業等由 Antigravity 決定） | Done |
| `docs/collab/BATCH4_FOLLOWUP.md`、`docs/art_spec_v7/references/batch4/`、`docs/art_spec_v7/review/`、史萊姆相關 Java 與貼圖 | **Batch 4 審核與修改**：遊戲內實拍審核（`StageCaptureHelper`），3D 繪製的身體貼圖（自然過渡）、Fire／Twin／Sloomber／Quantum／Tangle／Yolky／Dervish／Saber 的模型修改、Saber 海象體型與臉、Twin 雙色眼；Batch 4 參考資料庫（正面／表情／遊戲內／多角度，各種 `_index.jpg`）；給 Antigravity 的後續進度表（規格＋參考一起看） | In review |
| `docs/art_spec_v7/chickens/`（`CHICKEN_BREEDS_PLAN.md`、`paint_chickens.py`、`previews/`）、`entity/chicken/SRChickenBreed.java`、`SRChickenRenderer`、`McSlimeEntities.EXTRA_CHICKENS`、`McSlimeItems.CHICKEN_SPAWN_EGGS`、`textures/entity/chicken/*.png` ×17、生怪蛋 ×14、`review_chickens` 審核鏡頭 | **SR2 全部雞種**：Stony／Sea／Briar／Painted／Candied／Thundercluck／Elder 的母雞、小雞與 Elder Roostro，共新增 14 種實體；沿用原版 26.3 雞骨架，品種差異在嘴型（Sea 長嘴、Thundercluck 鋸齒嘴）、雞冠（石塊、紫冠羽、棒棒糖、恐龍刺、垂冠）、表情（Elder 瞇眼、Briar 眉、Thunder Chick 生氣眉）、毛色；同品種繁殖；Hen Hen／Roostro／Chickadoo 貼圖照圖示重畫 | In review |
| `docs/art_spec_v7/CHICKEN_REVIEW.md` | Hen Hen 雞群評價：三隻像「換了顏色的原版雞」；問題依嚴重度：體型直立（SR2 是橫向胖橢圓）、Roostro 配色顛倒（應為墨綠身體＋栗棕頭頸）、Chickadoo 太黃（應為杏橘）、Hen Hen 偏冷灰、雞冠方磚、嘴太大；附 SR2 取色與修改尺寸 | Done |
| `docs/art_spec_v7/TARR_REVISION.md` | Tarr 視覺修正提案：對照原作實機畫面，列出 6 個問題（白色強光、笑嘴被淹沒、身體不夠黑、眼睛太小太高、咬人時黑牙、外形像方塊）及其程式原因與具體參數修改，分 P0／P1／P2 | Done |
| `docs/art_spec_v7/references/tarr/` | Tarr 原作實機截圖 9 張、目前畫面、對照圖、`SOURCES.txt` | Done |
| `docs/art_spec_v7/references/youtube/` | 第 2 輪：7 種的 YouTube 實況縮圖 31 張＋ `SOURCES.txt`（網址、頻道、標題）；據此修正 Ringtail 尾巴、Saber 劍齒／眉丘、Twin 新月分色、Sloomber 鐘形、Yolky 蛋黃與蛋白、Hunter 頭罩 | Done |
| `docs/art_spec_v7/references/` | SR2 圖示 65 張（史萊姆／晶粉／Gordo）、Steam 官方實機截圖 13 張、Angler 實機截圖 7 張、總覽圖 2 張、取色結果、來源索引 `README.md` | Done |

---

## 待決事項與開放問題（Open Questions / Decisions Needed）

- [x] Yolky 不可融合（使用者決定）。**需要 Antigravity 在 `main` 的 `GOAL.md` 鐵律 1 加上 Yolky 例外。**
- [x] Rad、Quantum、Mosaic 照 SR1 造型以 SR2 材質重製。
- [x] 7 種多角度參考已補（YouTube 實況縮圖；伺服器下載影片會被擋，無法逐格截圖）。
- [x] Largo 飾件可以視覺超出 hitbox。
- [x] 機器：先換現有 9 台；地塊 7×7；圍欄真的擋史萊姆、範圍可自己拉。
- [x] 圍欄面積上限 7×7／11×11／15×15（已改 `RanchZoneTier`）；Tarr 也擋；營養土參考原版耕地。
- [ ] **晶粉市場的本村加成**：建議依附近收購村民的人數／等級加成（例如每位 +5%、上限 +25%），數值請 Antigravity 決定。
- [ ] **雞的路線**：維持自訂 `SRChickenModel`（建議，才做得出 SR2 的胖橢圓體型）還是回到 art_spec_v6 §5 的「原版雞＋變種貼圖」？決定後可畫新的三張雞貼圖。


---

## 建議 Antigravity 下一步整合動作（Recommended Next Steps）

0. **機器外觀**：依 `docs/collab/machines_plan.md` §6 順序：營養土已換好→共用材質庫＋升級塔→多格框架＋精煉爐→晶粉市場三個單格方塊＋數字 BER＋村莊攤位結構→圍欄範圍系統→菜園 7×7。
1. **優先**：依 `docs/art_spec_v7/TARR_REVISION.md` 的 P0 修正 Tarr（拿掉白色強光、放大笑嘴、身體壓黑、彩虹改細筆觸），再做 P1 咬人動作。
1. 先實作 `TraitSlot`／`TraitPart`／`SpeciesLook`／`LargoComposer` 與錨點系統（規劃書 §2.2、§6.1），用現有 Pink × Honey 的 GameTest 驗證 Honey 蜂巢冠走新系統。
2. 依 Batch 1 → 4 順序實作（規劃書 §6.2），每種從 `slime_specs.json` 取色盤與尺寸，並完成鐵律 2 的 7 項檢核。
3. 加入規劃書 §6.3 的測試：融合對稱性、207 組配對碰撞防護「隱藏」次數為 0、Puddle／Fire／Yolky 不融合。
4. 每批完成後在 MC 26.3 實機截日／夜圖，對照 `docs/art_spec_v7/references/contact_sheet_slimes.png`。

---

## 自動同步遙測（Partner Auto-Sync Telemetry）

<!-- PARTNER-AUTO-SYNC:START -->
- **Last Partner Auto-Sync (UTC)**: `2026-11-30 05:12:42 UTC`
- **Partner Branch**: `partner/ai-collab`
- **HEAD Commit**: `23feafc` (`23feafc339d2de90c916f3859155e0a7e1f3734c`)
- **Base `origin/main` Commit**: `3ce89f4` (merge-base with `origin/main`)

### Files Changed Relative to `origin/main` (`git diff --name-status`)
```text
A	.claude/skills/minecraft-texture-crafter/README.md
A	.claude/skills/minecraft-texture-crafter/SKILL.md
A	.claude/skills/minecraft-texture-crafter/references/mob_texture_guide.md
A	.claude/skills/minecraft-texture-crafter/references/texture_art_handbook.md
A	.claude/skills/minecraft-texture-crafter/references/vanilla_building_patterns.md
A	.claude/skills/minecraft-texture-crafter/references/vanilla_building_patterns.png
A	.claude/skills/minecraft-texture-crafter/scripts/inspect_mob_texture.py
A	.claude/skills/minecraft-texture-crafter/scripts/inspect_vanilla_texture.py
A	docs/art_spec_v7/chickens/CHICKEN_BREEDS_PLAN.md
A	docs/art_spec_v7/chickens/paint_chickens.py
A	docs/art_spec_v7/chickens/previews/adult_textures.png
A	docs/art_spec_v7/chickens/previews/chick_textures.png
A	docs/art_spec_v7/references/chickens/sr2/BriarChick.png
A	docs/art_spec_v7/references/chickens/sr2/BriarHen.png
A	docs/art_spec_v7/references/chickens/sr2/CandiedChick.png
A	docs/art_spec_v7/references/chickens/sr2/CandiedHen.png
A	docs/art_spec_v7/references/chickens/sr2/Chickadoo.png
A	docs/art_spec_v7/references/chickens/sr2/ElderHen.png
A	docs/art_spec_v7/references/chickens/sr2/ElderRoostro.png
A	docs/art_spec_v7/references/chickens/sr2/HenHen.png
A	docs/art_spec_v7/references/chickens/sr2/PaintedChick.png
A	docs/art_spec_v7/references/chickens/sr2/PaintedHen.png
A	docs/art_spec_v7/references/chickens/sr2/Roostro.png
A	docs/art_spec_v7/references/chickens/sr2/SOURCES.txt
A	docs/art_spec_v7/references/chickens/sr2/SeaChick.png
A	docs/art_spec_v7/references/chickens/sr2/SeaHen.png
A	docs/art_spec_v7/references/chickens/sr2/StonyChick.png
A	docs/art_spec_v7/references/chickens/sr2/StonyHen.png
A	docs/art_spec_v7/references/chickens/sr2/ThunderChick.png
A	docs/art_spec_v7/references/chickens/sr2/Thundercluck.png
A	docs/art_spec_v7/references/icons/honey_slime_sr2.png
A	docs/art_spec_v7/references/icons/puddle_slime_sr2.png
A	docs/art_spec_v7/references/icons/quantum_slime_sr2.png
A	docs/art_spec_v7/references/icons/rad_slime_sr2.png
A	docs/art_spec_v7/references/icons_SOURCES_extra.txt
A	docs/art_spec_v7/references/vacpack/IconVacPalette_Original.png
A	docs/art_spec_v7/references/vacpack/SOURCES.txt
A	docs/art_spec_v7/references/vacpack/VacTankIconSR2.png
A	docs/art_spec_v7/references/vacpack/yt_6tNBtUR98uQ.jpg
A	docs/art_spec_v7/references/vacpack/yt_I_yBHGhLMgc.jpg
A	docs/art_spec_v7/references/vacpack/yt_MDquHKKAETE.jpg
A	docs/art_spec_v7/references/vacpack/yt_VfmnPKtT5Fc.jpg
A	docs/art_spec_v7/references/vacpack/yt_kD6Wmd74IMQ.jpg
A	docs/art_spec_v7/references/vacpack/yt_lMXP8KFPy2c.jpg
A	docs/art_spec_v7/references/vacpack/yt_xqOmbpVBz2A.jpg
A	docs/art_spec_v7/references/vacpack/yt_yIQ-hadEUnQ.jpg
A	docs/art_spec_v7/review/batch4_expressions_v1.png
A	docs/art_spec_v7/review/batch4_mosaic_dervish_fire_twin.png
A	docs/art_spec_v7/review/chickens_v1.png
A	docs/art_spec_v7/review/chickens_v1_all_front.png
A	docs/art_spec_v7/review/chickens_v1_back.png
A	docs/art_spec_v7/review/chickens_v1_side.png
A	docs/art_spec_v7/review/chickens_v2_upgrade.png
A	docs/art_spec_v7/review/puddle_icon_v4.png
A	docs/art_spec_v7/review/quantum_trail.png
A	docs/art_spec_v7/review/slime_icons_final_user.png
A	docs/art_spec_v7/review/slime_icons_v1.png
A	docs/art_spec_v7/review/slime_icons_v2.png
A	docs/art_spec_v7/review/slime_icons_v3.png
A	docs/art_spec_v7/review/slime_icons_v4_downscaled.png
A	docs/art_spec_v7/review/slime_icons_v4_fixes.png
A	docs/art_spec_v7/review/sloomber_bell_quantum_ghosts.png
A	docs/art_spec_v7/review/thundercluck_beak_v3.png
A	docs/art_spec_v7/review/vacpack_noclip_slimes_stepped.png
A	docs/art_spec_v7/review/vacuum_v1.png
A	docs/art_spec_v7/slime_icons/downscale_icons.py
A	docs/art_spec_v7/slime_icons/hand_fixed/angler_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/batty_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/boom_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/cotton_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/crystal_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/dervish_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/fire_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/flutter_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/honey_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/hunter_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/mosaic_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/phosphor_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/pink_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/puddle_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/quantum_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/rad_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/ringtail_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/rock_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/saber_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/sloomber_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/tabby_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/tangle_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/tarr_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/twin_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/hand_fixed/yolky_slime_spawn_egg.png
A	docs/art_spec_v7/slime_icons/paint_slime_icons.py
A	docs/art_spec_v7/slime_icons/previews/slime_icons.png
A	docs/art_spec_v7/slime_icons/previews/slime_icons_downscaled.png
M	docs/art_spec_v7/slime_tex/compare_old_new.png
A	docs/art_spec_v7/vacpack/build_vacpack.py
A	docs/art_spec_v7/vacpack/generated/items/vacpack.json
A	docs/art_spec_v7/vacpack/generated/models/item/vacpack.json
A	docs/art_spec_v7/vacpack/generated/models/item/vacpack_held.json
A	docs/art_spec_v7/vacpack/generated/textures/item/vacpack.png
A	docs/art_spec_v7/vacpack/generated/textures/item/vacpack_gun.png
A	docs/art_spec_v7/vacpack/generated/textures/item/vacpack_muzzle.png
A	docs/art_spec_v7/vacpack/generated/textures/item/vacpack_muzzle_glow.png
A	docs/art_spec_v7/vacpack/generated/textures/item/vacpack_orange.png
A	docs/art_spec_v7/vacpack/generated/textures/item/vacpack_stripe.png
A	docs/art_spec_v7/vacpack/generated/textures/item/vacpack_window.png
A	docs/art_spec_v7/vacpack/generated/textures/item/vacpack_window_glow.png
A	docs/art_spec_v7/vacpack/previews/vacpack_3d.png
A	docs/art_spec_v7/vacpack/previews/vacpack_grip_v2.png
A	docs/art_spec_v7/vacpack/previews/vacpack_icon.png
A	docs/art_spec_v7/vacpack/previews/vacpack_overview.png
M	docs/collab/BATCH4_FOLLOWUP.md
M	docs/collab/PARTNER_PROGRESS.md
M	src/main/java/com/pryuan/mcslime/client/McSlimeClient.java
M	src/main/java/com/pryuan/mcslime/client/McSlimeHudOverlay.java
M	src/main/java/com/pryuan/mcslime/client/StageCaptureHelper.java
M	src/main/java/com/pryuan/mcslime/client/render/CubeSlimeRenderState.java
A	src/main/java/com/pryuan/mcslime/client/render/QuantumTrail.java
M	src/main/java/com/pryuan/mcslime/client/render/SRChickenRenderer.java
M	src/main/java/com/pryuan/mcslime/client/render/SlimeBodyRenderer.java
A	src/main/java/com/pryuan/mcslime/entity/chicken/SRChickenBreed.java
M	src/main/java/com/pryuan/mcslime/entity/chicken/SRChickenEntity.java
M	src/main/java/com/pryuan/mcslime/entity/slime/BaseSlimeEntity.java
M	src/main/java/com/pryuan/mcslime/item/VacpackItem.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeCreativeTabs.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeEntities.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeItems.java
M	src/main/java/com/pryuan/mcslime/slime/SlimeSpecies.java
A	src/main/java/com/pryuan/mcslime/vacpack/VacSuction.java
A	src/main/resources/assets/mcslime/items/briar_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/items/briar_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/items/candied_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/items/candied_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/items/elder_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/items/elder_roostro_spawn_egg.json
A	src/main/resources/assets/mcslime/items/painted_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/items/painted_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/items/sea_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/items/sea_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/items/stony_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/items/stony_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/items/thunder_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/items/thundercluck_spawn_egg.json
M	src/main/resources/assets/mcslime/lang/en_us.json
M	src/main/resources/assets/mcslime/lang/zh_tw.json
A	src/main/resources/assets/mcslime/models/item/briar_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/briar_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/candied_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/candied_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/elder_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/elder_roostro_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/painted_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/painted_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/sea_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/sea_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/stony_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/stony_hen_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/thunder_chick_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/thundercluck_spawn_egg.json
A	src/main/resources/assets/mcslime/textures/entity/chicken/briar_chick.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/briar_hen.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/candied_chick.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/candied_hen.png
M	src/main/resources/assets/mcslime/textures/entity/chicken/chickadoo.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/elder_hen.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/elder_roostro.png
M	src/main/resources/assets/mcslime/textures/entity/chicken/hen_hen.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/painted_chick.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/painted_hen.png
M	src/main/resources/assets/mcslime/textures/entity/chicken/roostro.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/sea_chick.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/sea_hen.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/stony_chick.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/stony_hen.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/thunder_chick.png
A	src/main/resources/assets/mcslime/textures/entity/chicken/thundercluck.png
M	src/main/resources/assets/mcslime/textures/item/angler_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/batty_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/boom_slime_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/briar_chick_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/briar_hen_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/candied_chick_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/candied_hen_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/cotton_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/crystal_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/dervish_slime_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/elder_hen_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/elder_roostro_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/fire_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/flutter_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/honey_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/hunter_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/mosaic_slime_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/painted_chick_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/painted_hen_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/phosphor_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/pink_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/puddle_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/quantum_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/rad_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/ringtail_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/rock_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/saber_slime_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/sea_chick_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/sea_hen_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/sloomber_slime_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/stony_chick_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/stony_hen_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/tabby_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/tangle_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/tarr_slime_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/thunder_chick_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/thundercluck_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/twin_slime_spawn_egg.png
M	src/main/resources/assets/mcslime/textures/item/yolky_slime_spawn_egg.png
M	src/main/resources/data/mcslime/worldgen/biome/rainbow_fields.json
M	src/main/resources/data/mcslime/worldgen/biome/starlight_strand.json
```

### Recent Commits on Partner Branch (`git log -n 10`)
- `23feafc` (2026-11-30) art(item): user's hand-finished 16x16 slime icons (all 25); generator now keeps hand_fixed/ icons — Claude
- `80cab8e` (2026-11-30) art(item): keep the shrunk SR2 expressions for Pink/Honey/Tabby/Phosphor/Batty/Flutter/Crystal/Twin and only strengthen the eyes (no white; Batty orange-red); Phosphor wings and Flutter antennae kept — Claude
- `7b797ca` (2026-11-30) art(item): no white glints on the fixed slime faces; Batty eyes and mouth orange-red — Claude
- `9f5dad9` (2026-11-30) art(item): fix faces of downscaled Pink, Honey, Tabby, Batty, Flutter, Crystal, Twin; Phosphor wings and thin antennae — Claude
- `e26a2f7` (2026-11-30) docs(review): Puddle icon comparison — Claude
- `0320272` (2026-11-30) art(item): Puddle icon keeps the SR2 icon's own eyes (no added face) — Claude
- `23d411e` (2026-11-30) art(item): outline around the downscaled slime icons; hand-drawn Cotton, Saber tusks and Puddle face restored — Claude
- `5e5a438` (2026-11-30) art(item): slime icons = SR2 Slimepedia icons shrunk to 16x16 (sticker border removed, feature-preserving block sampling, 14-colour palette, darker edge) — Claude
- `bea20f1` (2026-11-30) art(item): slime icons back to 16x16 stepped pixel art with the in-game face (ink 1x2 eyes, thin mouth, in-game mouth colours) and hand-placed features — Claude
- `09697de` (2026-11-30) art(item): slime icons v2 at 32x32, in-game face (ink oval eyes with glint, thin smile, in-game mouth colours) and finer species features — Claude
<!-- PARTNER-AUTO-SYNC:END -->
