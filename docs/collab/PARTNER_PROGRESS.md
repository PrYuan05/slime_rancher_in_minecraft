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
- **Last Partner Auto-Sync (UTC)**: `2026-11-30 01:52:42 UTC`
- **Partner Branch**: `partner/ai-collab`
- **HEAD Commit**: `d29c3c0` (`d29c3c08ca697579123c7326d21437ffd5075e75`)
- **Base `origin/main` Commit**: `fc74377` (merge-base with `origin/main`)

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
M	.gitignore
A	docs/art_spec_v7/foods/README_water_lettuce.md
A	docs/art_spec_v7/foods/generated/blockstates/cuberry_leaves.json
A	docs/art_spec_v7/foods/generated/blockstates/heart_beet_crop.json
A	docs/art_spec_v7/foods/generated/blockstates/mint_mango_leaves.json
A	docs/art_spec_v7/foods/generated/blockstates/oca_oca_crop.json
A	docs/art_spec_v7/foods/generated/blockstates/odd_onion_crop.json
A	docs/art_spec_v7/foods/generated/blockstates/phase_lemon_leaves.json
A	docs/art_spec_v7/foods/generated/blockstates/pogofruit_leaves.json
A	docs/art_spec_v7/foods/generated/blockstates/polaricherry_leaves.json
A	docs/art_spec_v7/foods/generated/blockstates/pomegranite_leaves.json
A	docs/art_spec_v7/foods/generated/blockstates/prickle_pear_leaves.json
A	docs/art_spec_v7/foods/generated/blockstates/silver_parsnip_crop.json
A	docs/art_spec_v7/foods/generated/blockstates/water_lettuce_crop.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage0_0.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage1_0.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage1_1.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage1_2.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage1_3.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage2_0.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage2_1.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage2_2.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage2_3.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage3_0.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage3_1.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage3_2.json
A	docs/art_spec_v7/foods/generated/models/block/cuberry_leaves_stage3_3.json
A	docs/art_spec_v7/foods/generated/models/block/heart_beet_crop_stage0.json
A	docs/art_spec_v7/foods/generated/models/block/heart_beet_crop_stage1.json
A	docs/art_spec_v7/foods/generated/models/block/heart_beet_crop_stage2.json
A	docs/art_spec_v7/foods/generated/models/block/heart_beet_crop_stage3.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage0_0.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage1_0.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage1_1.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage1_2.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage1_3.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage2_0.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage2_1.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage2_2.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage2_3.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage3_0.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage3_1.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage3_2.json
A	docs/art_spec_v7/foods/generated/models/block/mint_mango_leaves_stage3_3.json
A	docs/art_spec_v7/foods/generated/models/block/oca_oca_crop_stage0.json
A	docs/art_spec_v7/foods/generated/models/block/oca_oca_crop_stage1.json
A	docs/art_spec_v7/foods/generated/models/block/oca_oca_crop_stage2.json
A	docs/art_spec_v7/foods/generated/models/block/oca_oca_crop_stage3.json
A	docs/art_spec_v7/foods/generated/models/block/odd_onion_crop_stage0.json
A	docs/art_spec_v7/foods/generated/models/block/odd_onion_crop_stage1.json
A	docs/art_spec_v7/foods/generated/models/block/odd_onion_crop_stage2.json
A	docs/art_spec_v7/foods/generated/models/block/odd_onion_crop_stage3.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage0_0.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage1_0.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage1_1.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage1_2.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage1_3.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage2_0.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage2_1.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage2_2.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage2_3.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage3_0.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage3_1.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage3_2.json
A	docs/art_spec_v7/foods/generated/models/block/phase_lemon_leaves_stage3_3.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage0_0.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage1_0.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage1_1.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage1_2.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage1_3.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage2_0.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage2_1.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage2_2.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage2_3.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage3_0.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage3_1.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage3_2.json
A	docs/art_spec_v7/foods/generated/models/block/pogofruit_leaves_stage3_3.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage0_0.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage1_0.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage1_1.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage1_2.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage1_3.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage2_0.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage2_1.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage2_2.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage2_3.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage3_0.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage3_1.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage3_2.json
A	docs/art_spec_v7/foods/generated/models/block/polaricherry_leaves_stage3_3.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage0_0.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage1_0.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage1_1.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage1_2.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage1_3.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage2_0.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage2_1.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage2_2.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage2_3.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage3_0.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage3_1.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage3_2.json
A	docs/art_spec_v7/foods/generated/models/block/pomegranite_leaves_stage3_3.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage0_0.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage1_0.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage1_1.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage1_2.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage1_3.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage2_0.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage2_1.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage2_2.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage2_3.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage3_0.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage3_1.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage3_2.json
A	docs/art_spec_v7/foods/generated/models/block/prickle_pear_leaves_stage3_3.json
A	docs/art_spec_v7/foods/generated/models/block/silver_parsnip_crop_stage0.json
A	docs/art_spec_v7/foods/generated/models/block/silver_parsnip_crop_stage1.json
A	docs/art_spec_v7/foods/generated/models/block/silver_parsnip_crop_stage2.json
A	docs/art_spec_v7/foods/generated/models/block/silver_parsnip_crop_stage3.json
A	docs/art_spec_v7/foods/generated/models/block/water_lettuce_crop_stage0.json
A	docs/art_spec_v7/foods/generated/models/block/water_lettuce_crop_stage1.json
A	docs/art_spec_v7/foods/generated/models/block/water_lettuce_crop_stage2.json
A	docs/art_spec_v7/foods/generated/models/block/water_lettuce_crop_stage3.json
A	docs/art_spec_v7/foods/generated/textures/block/cuberry_blossom.png
A	docs/art_spec_v7/foods/generated/textures/block/cuberry_fruit.png
A	docs/art_spec_v7/foods/generated/textures/block/cuberry_leaves.png
A	docs/art_spec_v7/foods/generated/textures/block/cuberry_log.png
A	docs/art_spec_v7/foods/generated/textures/block/cuberry_log_top.png
A	docs/art_spec_v7/foods/generated/textures/block/cuberry_sapling.png
A	docs/art_spec_v7/foods/generated/textures/block/heart_beet_produce.png
A	docs/art_spec_v7/foods/generated/textures/block/heart_beet_stage0.png
A	docs/art_spec_v7/foods/generated/textures/block/heart_beet_stage1.png
A	docs/art_spec_v7/foods/generated/textures/block/heart_beet_stage2.png
A	docs/art_spec_v7/foods/generated/textures/block/heart_beet_stage3.png
A	docs/art_spec_v7/foods/generated/textures/block/mint_mango_blossom.png
A	docs/art_spec_v7/foods/generated/textures/block/mint_mango_fruit.png
A	docs/art_spec_v7/foods/generated/textures/block/mint_mango_leaves.png
A	docs/art_spec_v7/foods/generated/textures/block/mint_mango_log.png
A	docs/art_spec_v7/foods/generated/textures/block/mint_mango_log_top.png
A	docs/art_spec_v7/foods/generated/textures/block/mint_mango_sapling.png
A	docs/art_spec_v7/foods/generated/textures/block/oca_oca_produce.png
A	docs/art_spec_v7/foods/generated/textures/block/oca_oca_stage0.png
A	docs/art_spec_v7/foods/generated/textures/block/oca_oca_stage1.png
A	docs/art_spec_v7/foods/generated/textures/block/oca_oca_stage2.png
A	docs/art_spec_v7/foods/generated/textures/block/oca_oca_stage3.png
A	docs/art_spec_v7/foods/generated/textures/block/odd_onion_produce.png
A	docs/art_spec_v7/foods/generated/textures/block/odd_onion_stage0.png
A	docs/art_spec_v7/foods/generated/textures/block/odd_onion_stage1.png
A	docs/art_spec_v7/foods/generated/textures/block/odd_onion_stage2.png
A	docs/art_spec_v7/foods/generated/textures/block/odd_onion_stage3.png
A	docs/art_spec_v7/foods/generated/textures/block/phase_lemon_blossom.png
A	docs/art_spec_v7/foods/generated/textures/block/phase_lemon_fruit.png
A	docs/art_spec_v7/foods/generated/textures/block/phase_lemon_leaves.png
A	docs/art_spec_v7/foods/generated/textures/block/phase_lemon_log.png
A	docs/art_spec_v7/foods/generated/textures/block/phase_lemon_log_top.png
A	docs/art_spec_v7/foods/generated/textures/block/phase_lemon_sapling.png
A	docs/art_spec_v7/foods/generated/textures/block/pogofruit_blossom.png
A	docs/art_spec_v7/foods/generated/textures/block/pogofruit_fruit.png
A	docs/art_spec_v7/foods/generated/textures/block/pogofruit_leaves.png
A	docs/art_spec_v7/foods/generated/textures/block/pogofruit_log.png
A	docs/art_spec_v7/foods/generated/textures/block/pogofruit_log_top.png
A	docs/art_spec_v7/foods/generated/textures/block/pogofruit_sapling.png
A	docs/art_spec_v7/foods/generated/textures/block/polaricherry_blossom.png
A	docs/art_spec_v7/foods/generated/textures/block/polaricherry_fruit.png
A	docs/art_spec_v7/foods/generated/textures/block/polaricherry_leaves.png
A	docs/art_spec_v7/foods/generated/textures/block/polaricherry_log.png
A	docs/art_spec_v7/foods/generated/textures/block/polaricherry_log_top.png
A	docs/art_spec_v7/foods/generated/textures/block/polaricherry_sapling.png
A	docs/art_spec_v7/foods/generated/textures/block/pomegranite_blossom.png
A	docs/art_spec_v7/foods/generated/textures/block/pomegranite_fruit.png
A	docs/art_spec_v7/foods/generated/textures/block/pomegranite_leaves.png
A	docs/art_spec_v7/foods/generated/textures/block/pomegranite_log.png
A	docs/art_spec_v7/foods/generated/textures/block/pomegranite_log_top.png
A	docs/art_spec_v7/foods/generated/textures/block/pomegranite_sapling.png
A	docs/art_spec_v7/foods/generated/textures/block/prickle_pear_blossom.png
A	docs/art_spec_v7/foods/generated/textures/block/prickle_pear_fruit.png
A	docs/art_spec_v7/foods/generated/textures/block/prickle_pear_leaves.png
A	docs/art_spec_v7/foods/generated/textures/block/prickle_pear_log.png
A	docs/art_spec_v7/foods/generated/textures/block/prickle_pear_log_top.png
A	docs/art_spec_v7/foods/generated/textures/block/prickle_pear_sapling.png
A	docs/art_spec_v7/foods/generated/textures/block/silver_parsnip_produce.png
A	docs/art_spec_v7/foods/generated/textures/block/silver_parsnip_stage0.png
A	docs/art_spec_v7/foods/generated/textures/block/silver_parsnip_stage1.png
A	docs/art_spec_v7/foods/generated/textures/block/silver_parsnip_stage2.png
A	docs/art_spec_v7/foods/generated/textures/block/silver_parsnip_stage3.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_head_stage1.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_head_stage2.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_head_stage3.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_head_top_stage1.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_head_top_stage2.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_head_top_stage3.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_leaf2_stage2.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_leaf2_stage3.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_leaf_stage0.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_leaf_stage1.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_leaf_stage2.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_leaf_stage3.png
A	docs/art_spec_v7/foods/generated/textures/item/cuberry.png
A	docs/art_spec_v7/foods/generated/textures/item/heart_beet.png
A	docs/art_spec_v7/foods/generated/textures/item/mint_mango.png
A	docs/art_spec_v7/foods/generated/textures/item/moondew_nectar.png
A	docs/art_spec_v7/foods/generated/textures/item/oca_oca.png
A	docs/art_spec_v7/foods/generated/textures/item/odd_onion.png
A	docs/art_spec_v7/foods/generated/textures/item/phase_lemon.png
A	docs/art_spec_v7/foods/generated/textures/item/pogofruit.png
A	docs/art_spec_v7/foods/generated/textures/item/polaricherry.png
A	docs/art_spec_v7/foods/generated/textures/item/pomegranite.png
A	docs/art_spec_v7/foods/generated/textures/item/prickle_pear.png
A	docs/art_spec_v7/foods/generated/textures/item/silver_parsnip.png
A	docs/art_spec_v7/foods/generated/textures/item/water_lettuce.png
A	docs/art_spec_v7/foods/paint_foods.py
A	docs/art_spec_v7/foods/previews/cuberry_tree.png
A	docs/art_spec_v7/foods/previews/fruit_items.png
A	docs/art_spec_v7/foods/previews/mint_mango_tree.png
A	docs/art_spec_v7/foods/previews/phase_lemon_tree.png
A	docs/art_spec_v7/foods/previews/pogofruit_tree.png
A	docs/art_spec_v7/foods/previews/polaricherry_tree.png
A	docs/art_spec_v7/foods/previews/pomegranite_tree.png
A	docs/art_spec_v7/foods/previews/prickle_pear_tree.png
A	docs/art_spec_v7/foods/previews/trees_all.png
A	docs/art_spec_v7/foods/previews/veg_crops.png
A	docs/art_spec_v7/foods/previews/veg_items.png
M	docs/art_spec_v7/machines/build_machines.py
M	docs/art_spec_v7/machines/machines.json
M	docs/art_spec_v7/machines/paint_textures.py
M	docs/art_spec_v7/machines/previews/_all.png
A	docs/art_spec_v7/machines/previews/plort_intake.png
M	docs/art_spec_v7/machines/previews/plort_market.png
A	docs/art_spec_v7/machines/previews/plort_price_board.png
A	docs/art_spec_v7/machines/previews/plort_price_board_wall.png
A	docs/art_spec_v7/machines/previews/plort_price_sign.png
M	docs/art_spec_v7/machines/textures/README.md
A	docs/art_spec_v7/machines/textures/audit/texture_audit_market_chalk.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_market_chalk_tile.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_market_sign.png
M	docs/art_spec_v7/machines/textures/audit/texture_audit_nutrient_crystal.png
A	docs/art_spec_v7/machines/textures/examples/board_1x1_pink.png
A	docs/art_spec_v7/machines/textures/examples/board_3x1_stall.png
A	docs/art_spec_v7/machines/textures/examples/board_3x2_list.png
A	docs/art_spec_v7/machines/textures/examples/sign_honey.png
A	docs/art_spec_v7/machines/textures/examples/sign_pink.png
A	docs/art_spec_v7/machines/textures/market_chalk.png
A	docs/art_spec_v7/machines/textures/market_chalk_tile.png
A	docs/art_spec_v7/machines/textures/market_sign.png
M	docs/art_spec_v7/machines/textures/nutrient_crystal.png
A	docs/art_spec_v7/plorts/README.md
A	docs/art_spec_v7/plorts/audit/texture_audit_angler_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_batty_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_boom_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_cotton_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_crystal_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_dervish_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_fire_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_flutter_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_honey_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_hunter_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_mosaic_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_phosphor_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_pink_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_puddle_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_quantum_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_rad_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_ringtail_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_rock_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_saber_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_sloomber_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_tabby_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_tangle_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_twin_plort.png
A	docs/art_spec_v7/plorts/audit/texture_audit_yolky_plort.png
A	docs/art_spec_v7/plorts/paint_plorts.py
A	docs/art_spec_v7/plorts/plorts_sheet.png
A	docs/art_spec_v7/references/batch4/README.md
A	docs/art_spec_v7/references/batch4/dervish/SOURCES.txt
A	docs/art_spec_v7/references/batch4/dervish/_index.jpg
A	docs/art_spec_v7/references/batch4/dervish/expressions/yt_ZBVbflIRXp0_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/dervish/expressions/yt_yNoQzUNl8j4_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/dervish/front/yt_4eL4rwnuC6k_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/dervish/front/yt_bULTzHVeY4I_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/dervish/front/yt_vdiFm6UzItk_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/dervish/group_angles/yt_c4huEnPDdYg_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/dervish/group_angles/yt_znC7rWoXrcg_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/dervish/ingame/yt_NXMShB4gSdU_hq1.jpg
A	docs/art_spec_v7/references/batch4/dervish/ingame/yt_znC7rWoXrcg_hq1.jpg
A	docs/art_spec_v7/references/batch4/fire/SOURCES.txt
A	docs/art_spec_v7/references/batch4/fire/_index.jpg
A	docs/art_spec_v7/references/batch4/fire/expressions/yt_kVKJmbH9pM8_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/fire/expressions/yt_rBOOLOz8Dbc_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/fire/front/yt_2HxzrVurUYc_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/fire/front/yt_4ZwTlwpHnjo_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/fire/front/yt_Sfcqozc_TJE_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/fire/front/yt_buKGjzaCQGs_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/fire/ingame/yt_RmZotb37_B8_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/fire/ingame/yt_Sfcqozc_TJE_hq2.jpg
A	docs/art_spec_v7/references/batch4/fire/ingame/yt_SgbXyFgXAx0_hq1.jpg
A	docs/art_spec_v7/references/batch4/fire/ingame/yt_SgbXyFgXAx0_hq2.jpg
A	docs/art_spec_v7/references/batch4/fire/ingame/yt_UiC-2h0bQVM_hq3.jpg
A	docs/art_spec_v7/references/batch4/mosaic/SOURCES.txt
A	docs/art_spec_v7/references/batch4/mosaic/_index.jpg
A	docs/art_spec_v7/references/batch4/mosaic/expressions/yt_IS0qhcQCOfg_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/mosaic/expressions/yt_OILaRFlEL3Q_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/mosaic/front/yt_F0_hLgGTXQE_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/mosaic/front/yt_InVLARgpRLE_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/mosaic/front/yt_ucqFtyvN5cU_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/mosaic/ingame/yt_IS0qhcQCOfg_hq1.jpg
A	docs/art_spec_v7/references/batch4/mosaic/ingame/yt_kAOrfGz0jg0_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/quantum/SOURCES.txt
A	docs/art_spec_v7/references/batch4/quantum/_index.jpg
A	docs/art_spec_v7/references/batch4/quantum/expressions/yt_n4SEfW-SNQo_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/quantum/expressions/yt_tJmRX1W8BkI_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/quantum/front/yt_WtV5n6Xoj9I_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/quantum/front/yt_sWKlfD4ID6U_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/quantum/ingame/yt_5NW-N8A0hU8_hq1.jpg
A	docs/art_spec_v7/references/batch4/quantum/ingame/yt_5NW-N8A0hU8_hq2.jpg
A	docs/art_spec_v7/references/batch4/quantum/ingame/yt_a8Cg7ybwuXo_hq2.jpg
A	docs/art_spec_v7/references/batch4/quantum/ingame/yt_a8Cg7ybwuXo_hq3.jpg
A	docs/art_spec_v7/references/batch4/quantum/ingame/yt_zxjEFsNHR2s_hq3.jpg
A	docs/art_spec_v7/references/batch4/saber/SOURCES.txt
A	docs/art_spec_v7/references/batch4/saber/_index.jpg
A	docs/art_spec_v7/references/batch4/saber/expressions/yt_O58zNalIKcw_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/saber/expressions/yt_Si_wyyLWvug_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/saber/expressions/yt_SvOr8SXRKTM_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/saber/front/yt_SMJM7WMUdxE_hq1.jpg
A	docs/art_spec_v7/references/batch4/saber/front/yt_Si_wyyLWvug_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/saber/front/yt_r17SZRZiqR4_hq3.jpg
A	docs/art_spec_v7/references/batch4/saber/group_angles/yt_yevHIZWwBL0_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/saber/ingame/yt_SMJM7WMUdxE_hq1.jpg
A	docs/art_spec_v7/references/batch4/saber/ingame/yt_r17SZRZiqR4_hq3.jpg
A	docs/art_spec_v7/references/batch4/saber/user_ingame_happy_front.png
A	docs/art_spec_v7/references/batch4/saber/user_ingame_neutral_3q.png
A	docs/art_spec_v7/references/batch4/sloomber/SOURCES.txt
A	docs/art_spec_v7/references/batch4/sloomber/_index.jpg
A	docs/art_spec_v7/references/batch4/sloomber/expressions/yt_SIVQZvaX1fg_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/sloomber/expressions/yt_T7GHqmXT9Vg_hq1.jpg
A	docs/art_spec_v7/references/batch4/sloomber/expressions/yt_dC60ah9LRMA_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/sloomber/expressions/yt_evcJbHD397A_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/sloomber/front/yt_SIVQZvaX1fg_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/sloomber/front/yt_dYgyOjZSFjc_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/sloomber/group_angles/yt_6aLiwRAJRa8_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/sloomber/group_angles/yt_evcJbHD397A_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/sloomber/ingame/yt_6aLiwRAJRa8_hq1.jpg
A	docs/art_spec_v7/references/batch4/sloomber/ingame/yt_6aLiwRAJRa8_hq2.jpg
A	docs/art_spec_v7/references/batch4/sloomber/ingame/yt_6aLiwRAJRa8_hq3.jpg
A	docs/art_spec_v7/references/batch4/sloomber/ingame/yt_6aLiwRAJRa8_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/tangle/SOURCES.txt
A	docs/art_spec_v7/references/batch4/tangle/_index.jpg
A	docs/art_spec_v7/references/batch4/tangle/expressions/yt_G_D0GkBS2yw_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/tangle/expressions/yt_S71dtV_dzg8_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/tangle/expressions/yt_ntbv3UPn4NE_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/tangle/front/yt_IqHzXPCKKHI_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/tangle/front/yt_RxVVpYGAgBM_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/tangle/front/yt_ntbv3UPn4NE_hq1.jpg
A	docs/art_spec_v7/references/batch4/tangle/ingame/yt_G_D0GkBS2yw_hq3.jpg
A	docs/art_spec_v7/references/batch4/tangle/ingame/yt_Z9qVNFqDufg_hq2.jpg
A	docs/art_spec_v7/references/batch4/tangle/ingame/yt_Z9qVNFqDufg_hq3.jpg
A	docs/art_spec_v7/references/batch4/twin/SOURCES.txt
A	docs/art_spec_v7/references/batch4/twin/_index.jpg
A	docs/art_spec_v7/references/batch4/twin/expressions/yt_BjfL2uWE6H8_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/twin/expressions/yt_WYNMekGNwGI_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/twin/front/yt_-DSfZkDcI84_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/twin/front/yt_9IfXRnfHokY_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/twin/front/yt_S2f5PHmlt0Y_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/twin/gordo/yt_BjfL2uWE6H8_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/twin/gordo/yt_WwgL-gwdoJY_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/twin/ingame/yt_-DSfZkDcI84_hq1.jpg
A	docs/art_spec_v7/references/batch4/twin/ingame/yt_-DSfZkDcI84_hq2.jpg
A	docs/art_spec_v7/references/batch4/twin/ingame/yt_S2f5PHmlt0Y_hq2.jpg
A	docs/art_spec_v7/references/batch4/twin/ingame/yt_S2f5PHmlt0Y_hq3.jpg
A	docs/art_spec_v7/references/batch4/twin/statues_angles/yt_HqubfnNsaCc_hq1.jpg
A	docs/art_spec_v7/references/batch4/twin/statues_angles/yt_HqubfnNsaCc_hq2.jpg
A	docs/art_spec_v7/references/batch4/yolky/SOURCES.txt
A	docs/art_spec_v7/references/batch4/yolky/_index.jpg
A	docs/art_spec_v7/references/batch4/yolky/expressions/yt_3ALS6I54vS0_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/yolky/expressions/yt_KTF6gDR0SiQ_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/yolky/expressions/yt_haNLqr5eTEE_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/yolky/expressions/yt_pH1yI7CCzFI_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/yolky/expressions/yt_po3N6ef4kTA_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/yolky/front/yt_2BuvC4Jl47g_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/yolky/front/yt_lN1jHVoy9fA_hq1.jpg
A	docs/art_spec_v7/references/batch4/yolky/front/yt_lN1jHVoy9fA_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/yolky/ingame/yt_I1rD5_oDhRU_maxresdefault.jpg
A	docs/art_spec_v7/references/batch4/yolky/ingame/yt_JbDWOJVl_gE_hq1.jpg
A	docs/art_spec_v7/references/batch4/yolky/ingame/yt_qB4glJqTDlk_hq3.jpg
A	docs/art_spec_v7/references/foods/SOURCES.txt
A	docs/art_spec_v7/references/foods/carrot_sr2.png
A	docs/art_spec_v7/references/foods/cuberry_sr2.png
A	docs/art_spec_v7/references/foods/heartbeet_sr2.png
A	docs/art_spec_v7/references/foods/mintmango_sr2.png
A	docs/art_spec_v7/references/foods/moondewnectar_sr2.png
A	docs/art_spec_v7/references/foods/ocaoca_sr2.png
A	docs/art_spec_v7/references/foods/oddonion_sr2.png
A	docs/art_spec_v7/references/foods/phaselemon_sr2.png
A	docs/art_spec_v7/references/foods/pogofruit_sr2.png
A	docs/art_spec_v7/references/foods/polaricherry_sr2.png
A	docs/art_spec_v7/references/foods/pomegranite_sr2.png
A	docs/art_spec_v7/references/foods/pricklepear_sr2.png
A	docs/art_spec_v7/references/foods/silverparsnip_sr2.png
A	docs/art_spec_v7/references/foods/waterlettuce_sr2.png
A	docs/art_spec_v7/references/fruit_trees/SOURCES.txt
A	docs/art_spec_v7/references/fruit_trees/cuberry_nkvdmLERZlM.jpg
A	docs/art_spec_v7/references/fruit_trees/cuberry_yrk7JLTu20A.jpg
A	docs/art_spec_v7/references/fruit_trees/cuberry_zjY00ifJhxM.jpg
A	docs/art_spec_v7/references/fruit_trees/cuberry_zjY00ifJhxM_max.jpg
A	docs/art_spec_v7/references/fruit_trees/garden_JwT4DvS6U-Y.jpg
A	docs/art_spec_v7/references/fruit_trees/garden_Q7VA0loH7vc.jpg
A	docs/art_spec_v7/references/fruit_trees/garden_qybH8fu3l9Y.jpg
A	docs/art_spec_v7/references/fruit_trees/mint_mango_GrsfwpaR3TA.jpg
A	docs/art_spec_v7/references/fruit_trees/mint_mango_KwiRxG1VvEA.jpg
A	docs/art_spec_v7/references/fruit_trees/mint_mango_KwiRxG1VvEA_max.jpg
A	docs/art_spec_v7/references/fruit_trees/mint_mango_OfEkz2pntMQ.jpg
A	docs/art_spec_v7/references/fruit_trees/phase_lemon_CiRPNB0JTwo.jpg
A	docs/art_spec_v7/references/fruit_trees/phase_lemon_L6a9Xy3Agvk.jpg
A	docs/art_spec_v7/references/fruit_trees/phase_lemon_dKgIIaInYHQ.jpg
A	docs/art_spec_v7/references/fruit_trees/phase_lemon_dKgIIaInYHQ_max.jpg
A	docs/art_spec_v7/references/fruit_trees/pogofruit_IbJzf3mYwn8.jpg
A	docs/art_spec_v7/references/fruit_trees/pogofruit_IbJzf3mYwn8_max.jpg
A	docs/art_spec_v7/references/fruit_trees/pogofruit_Q7VA0loH7vc.jpg
A	docs/art_spec_v7/references/fruit_trees/pogofruit_vvlEkQb-GGo.jpg
A	docs/art_spec_v7/references/fruit_trees/polaricherry_NiOYOLiM220.jpg
A	docs/art_spec_v7/references/fruit_trees/polaricherry_vXA5nT7aQRE.jpg
A	docs/art_spec_v7/references/fruit_trees/polaricherry_vXA5nT7aQRE_max.jpg
A	docs/art_spec_v7/references/fruit_trees/polaricherry_vvlEkQb-GGo.jpg
A	docs/art_spec_v7/references/fruit_trees/pomegranite_NiOYOLiM220.jpg
A	docs/art_spec_v7/references/fruit_trees/pomegranite_hd4pGymu6M8.jpg
A	docs/art_spec_v7/references/fruit_trees/pomegranite_hd4pGymu6M8_max.jpg
A	docs/art_spec_v7/references/fruit_trees/pomegranite_v9Dcu5M-wso.jpg
A	docs/art_spec_v7/references/fruit_trees/prickle_pear_-sS-O9vmmr4.jpg
A	docs/art_spec_v7/references/fruit_trees/prickle_pear_3xGRF2rpsdY.jpg
A	docs/art_spec_v7/references/fruit_trees/prickle_pear_3xGRF2rpsdY_max.jpg
A	docs/art_spec_v7/references/fruit_trees/prickle_pear_f_p45lLdYGg.jpg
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
A	docs/art_spec_v7/references/veg_crops/SOURCES.txt
A	docs/art_spec_v7/references/veg_crops/carrot_Q7VA0loH7vc.jpg
A	docs/art_spec_v7/references/veg_crops/carrot_RPOdy1XP2WI.jpg
A	docs/art_spec_v7/references/veg_crops/carrot_iDCsG-ChF58.jpg
A	docs/art_spec_v7/references/veg_crops/carrot_qybH8fu3l9Y.jpg
A	docs/art_spec_v7/references/veg_crops/garden_3yXQaOzsJwI.jpg
A	docs/art_spec_v7/references/veg_crops/garden_3yXQaOzsJwI_max.jpg
A	docs/art_spec_v7/references/veg_crops/garden_NO6jN6XRjMg.jpg
A	docs/art_spec_v7/references/veg_crops/garden_Q7VA0loH7vc.jpg
A	docs/art_spec_v7/references/veg_crops/garden_qybH8fu3l9Y.jpg
A	docs/art_spec_v7/references/veg_crops/heart_beet_AoyBkT59opk.jpg
A	docs/art_spec_v7/references/veg_crops/heart_beet_AoyBkT59opk_max.jpg
A	docs/art_spec_v7/references/veg_crops/heart_beet_XopgyeHB18g.jpg
A	docs/art_spec_v7/references/veg_crops/heart_beet_XopgyeHB18g_max.jpg
A	docs/art_spec_v7/references/veg_crops/heart_beet_kb_xNMqZchs.jpg
A	docs/art_spec_v7/references/veg_crops/heart_beet_wBhEWmaMmIw.jpg
A	docs/art_spec_v7/references/veg_crops/oca_oca_8TkcCEfMlmI.jpg
A	docs/art_spec_v7/references/veg_crops/oca_oca_8TkcCEfMlmI_max.jpg
A	docs/art_spec_v7/references/veg_crops/oca_oca_N9CZx4gsP58.jpg
A	docs/art_spec_v7/references/veg_crops/oca_oca_Q7VA0loH7vc.jpg
A	docs/art_spec_v7/references/veg_crops/oca_oca_qybH8fu3l9Y.jpg
A	docs/art_spec_v7/references/veg_crops/odd_onion_YD11j1toFQ8.jpg
A	docs/art_spec_v7/references/veg_crops/odd_onion__0lQxMfyaOs.jpg
A	docs/art_spec_v7/references/veg_crops/odd_onion__0lQxMfyaOs_max.jpg
A	docs/art_spec_v7/references/veg_crops/odd_onion_bg9NesSmCgE.jpg
A	docs/art_spec_v7/references/veg_crops/odd_onion_rnkqPJa36H0.jpg
A	docs/art_spec_v7/references/veg_crops/silver_parsnip_6FGUjGK9occ.jpg
A	docs/art_spec_v7/references/veg_crops/silver_parsnip_NndMY--ot78.jpg
A	docs/art_spec_v7/references/veg_crops/silver_parsnip_oeJyVynNnWs.jpg
A	docs/art_spec_v7/references/veg_crops/silver_parsnip_puCJH1FeZSs.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_6CqKsrjCOVI.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_6CqKsrjCOVI_max.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_ROe8SuW6XCM.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_ROe8SuW6XCM_f1.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_ROe8SuW6XCM_f2.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_ROe8SuW6XCM_f3.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_ROe8SuW6XCM_max.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_meE8WZT9QcU.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_meE8WZT9QcU_f1.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_meE8WZT9QcU_f2.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_meE8WZT9QcU_f3.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_meE8WZT9QcU_max.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_uK2dHvVg4v4.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_uK2dHvVg4v4_f1.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_uK2dHvVg4v4_f2.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_uK2dHvVg4v4_f3.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_uK2dHvVg4v4_max.jpg
A	docs/art_spec_v7/review/SLIME_REVIEW.md
A	docs/art_spec_v7/review/batch1_ingame.png
A	docs/art_spec_v7/review/batch2_ingame.png
A	docs/art_spec_v7/review/batch3_ingame.png
A	docs/art_spec_v7/review/batch4_expressions_v1.png
A	docs/art_spec_v7/review/batch4_mosaic_dervish_fire_twin.png
A	docs/art_spec_v7/review/batch4_night.png
A	docs/art_spec_v7/review/batch4_shapes_v3.png
A	docs/art_spec_v7/review/batch4_shapes_v3_vs_sr2.png
A	docs/art_spec_v7/review/batch4_vs_sr2.png
A	docs/art_spec_v7/review/body_textures_before_after.png
A	docs/art_spec_v7/review/body_textures_new_all.png
A	docs/art_spec_v7/review/quantum_trail.png
A	docs/art_spec_v7/review/saber_ingame_style_boom_original.png
A	docs/art_spec_v7/review/saber_twin_fire_closeup.png
A	docs/art_spec_v7/review/slimes_before_after_v2.png
A	docs/art_spec_v7/review/slimes_new_v2.png
A	docs/art_spec_v7/review/sloomber_bell_quantum_ghosts.png
A	docs/art_spec_v7/review/twin_shape_boom_mosaic_hard.png
A	docs/art_spec_v7/review/vacpack_noclip_slimes_stepped.png
A	docs/art_spec_v7/review/veg_crops_cabbage.png
A	docs/art_spec_v7/slime_tex/compare_old_new.png
A	docs/art_spec_v7/slime_tex/paint_slime_textures.py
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
A	docs/collab/BATCH4_FOLLOWUP.md
M	docs/collab/PARTNER_PROGRESS.md
M	docs/collab/machines_plan.md
M	src/main/java/com/pryuan/mcslime/client/StageCaptureHelper.java
M	src/main/java/com/pryuan/mcslime/client/render/CubeSlimeRenderState.java
A	src/main/java/com/pryuan/mcslime/client/render/QuantumTrail.java
M	src/main/java/com/pryuan/mcslime/client/render/SlimeBodyMesh.java
M	src/main/java/com/pryuan/mcslime/client/render/SlimeBodyRenderer.java
M	src/main/java/com/pryuan/mcslime/client/render/SlimeFace.java
M	src/main/java/com/pryuan/mcslime/client/render/SlimeTraitMeshes.java
M	src/main/java/com/pryuan/mcslime/gametest/McSlimeGameTests.java
M	src/main/java/com/pryuan/mcslime/ranch/RanchZoneTier.java
M	src/main/java/com/pryuan/mcslime/slime/SlimeSpecies.java
M	src/main/java/com/pryuan/mcslime/slimepedia/SlimepediaEntryCatalog.java
M	src/main/resources/assets/mcslime/blockstates/nutrient_soil.json
M	src/main/resources/assets/mcslime/items/vacpack.json
M	src/main/resources/assets/mcslime/models/block/nutrient_soil.json
A	src/main/resources/assets/mcslime/models/block/nutrient_soil_alt.json
M	src/main/resources/assets/mcslime/models/item/vacpack.json
A	src/main/resources/assets/mcslime/models/item/vacpack_held.json
A	src/main/resources/assets/mcslime/textures/block/nutrient_crystal.png
A	src/main/resources/assets/mcslime/textures/block/nutrient_overlay.png
M	src/main/resources/assets/mcslime/textures/block/nutrient_soil.png
A	src/main/resources/assets/mcslime/textures/block/nutrient_soil_side.png
M	src/main/resources/assets/mcslime/textures/entity/slime/angler_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/batty_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/cotton_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/crystal_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/dervish_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/fire_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/flutter_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/hunter_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/mosaic_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/phosphor_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/quantum_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/rad_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/ringtail_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/rock_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/saber_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/sloomber_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/tabby_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/tangle_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/twin_slime.png
M	src/main/resources/assets/mcslime/textures/entity/slime/yolky_slime.png
M	src/main/resources/assets/mcslime/textures/item/angler_plort.png
M	src/main/resources/assets/mcslime/textures/item/batty_plort.png
M	src/main/resources/assets/mcslime/textures/item/boom_plort.png
M	src/main/resources/assets/mcslime/textures/item/cotton_plort.png
M	src/main/resources/assets/mcslime/textures/item/crystal_plort.png
M	src/main/resources/assets/mcslime/textures/item/dervish_plort.png
M	src/main/resources/assets/mcslime/textures/item/fire_plort.png
M	src/main/resources/assets/mcslime/textures/item/flutter_plort.png
M	src/main/resources/assets/mcslime/textures/item/honey_plort.png
M	src/main/resources/assets/mcslime/textures/item/hunter_plort.png
M	src/main/resources/assets/mcslime/textures/item/mosaic_plort.png
M	src/main/resources/assets/mcslime/textures/item/phosphor_plort.png
M	src/main/resources/assets/mcslime/textures/item/pink_plort.png
M	src/main/resources/assets/mcslime/textures/item/puddle_plort.png
M	src/main/resources/assets/mcslime/textures/item/quantum_plort.png
M	src/main/resources/assets/mcslime/textures/item/rad_plort.png
M	src/main/resources/assets/mcslime/textures/item/ringtail_plort.png
M	src/main/resources/assets/mcslime/textures/item/rock_plort.png
M	src/main/resources/assets/mcslime/textures/item/saber_plort.png
M	src/main/resources/assets/mcslime/textures/item/sloomber_plort.png
M	src/main/resources/assets/mcslime/textures/item/tabby_plort.png
M	src/main/resources/assets/mcslime/textures/item/tangle_plort.png
M	src/main/resources/assets/mcslime/textures/item/twin_plort.png
M	src/main/resources/assets/mcslime/textures/item/vacpack.png
A	src/main/resources/assets/mcslime/textures/item/vacpack_gun.png
A	src/main/resources/assets/mcslime/textures/item/vacpack_muzzle.png
A	src/main/resources/assets/mcslime/textures/item/vacpack_muzzle_glow.png
A	src/main/resources/assets/mcslime/textures/item/vacpack_orange.png
A	src/main/resources/assets/mcslime/textures/item/vacpack_stripe.png
A	src/main/resources/assets/mcslime/textures/item/vacpack_window.png
A	src/main/resources/assets/mcslime/textures/item/vacpack_window_glow.png
M	src/main/resources/assets/mcslime/textures/item/yolky_plort.png
A	tools/texture_audit/inspect_texture.py
```

### Recent Commits on Partner Branch (`git log -n 10`)
- `d29c3c0` (2026-11-30) docs(collab): partner progress auto-sync — Claude
- `d9bee69` (2026-11-30) docs(collab): partner progress auto-sync — Claude
- `e83f349` (2026-11-30) feat(slime): Quantum afterimages only after moving or jumping, left at its previous positions — Claude
- `d4464a6` (2026-11-30) docs(collab): partner progress auto-sync — Claude
- `6646649` (2026-11-30) feat(slime): Sloomber bell shape; Quantum afterimages as round translucent jelly copies — Claude
- `aa73b32` (2026-11-30) feat(slime): Mosaic hexagon panes, Dervish cyclone, Fire connected flame sheet, Twin in-game colours — Claude
- `f14ea93` (2026-11-29) feat(slime): Batch 4 species expressions via SlimeFace.speciesFace — Claude
- `2ded45e` (2026-11-29) fix: Vacpack no longer clips into the body; slime body textures stepped per the mob texture guide — Claude
- `d503a98` (2026-11-29) fix(vacpack): hold it by the grip (model shifted so the grip sits at the hand point); softer gunmetal grey — Claude
- `7b6e664` (2026-11-29) feat(vacpack): SR2-style 3D held model + new inventory icon; texture skill installed — Claude
<!-- PARTNER-AUTO-SYNC:END -->
