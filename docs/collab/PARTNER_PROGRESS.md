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
- **Last Partner Auto-Sync (UTC)**: `2026-11-29 14:21:53 UTC`
- **Partner Branch**: `partner/ai-collab`
- **HEAD Commit**: `5009ef8` (`5009ef80c6ec2349e3f2df9cd3630b98fb620c64`)
- **Base `origin/main` Commit**: `9e0a423` (merge-base with `origin/main`)

### Files Changed Relative to `origin/main` (`git diff --name-status`)
```text
M	.gitignore
A	docs/art_spec_v7/CHICKEN_REVIEW.md
A	docs/art_spec_v7/SPECIES_TABLES.md
A	docs/art_spec_v7/TARR_REVISION.md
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
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_produce.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_stage0.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_stage1.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_stage2.png
A	docs/art_spec_v7/foods/generated/textures/block/water_lettuce_stage3.png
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
A	docs/art_spec_v7/largo_pair_matrix.md
A	docs/art_spec_v7/machines/build_machines.py
A	docs/art_spec_v7/machines/machines.json
A	docs/art_spec_v7/machines/paint_textures.py
A	docs/art_spec_v7/machines/previews/_all.png
A	docs/art_spec_v7/machines/previews/auto_feeder.png
A	docs/art_spec_v7/machines/previews/corral_circle.png
A	docs/art_spec_v7/machines/previews/corral_polygon.png
A	docs/art_spec_v7/machines/previews/garden_corner.png
A	docs/art_spec_v7/machines/previews/garden_dome.png
A	docs/art_spec_v7/machines/previews/garden_plot.png
A	docs/art_spec_v7/machines/previews/nutrient_soil_patch.png
A	docs/art_spec_v7/machines/previews/plort_collector.png
A	docs/art_spec_v7/machines/previews/plort_intake.png
A	docs/art_spec_v7/machines/previews/plort_market.png
A	docs/art_spec_v7/machines/previews/plort_price_board.png
A	docs/art_spec_v7/machines/previews/plort_price_board_wall.png
A	docs/art_spec_v7/machines/previews/plort_price_sign.png
A	docs/art_spec_v7/machines/previews/refinery.png
A	docs/art_spec_v7/machines/previews/refinery_blueprint.png
A	docs/art_spec_v7/machines/previews/refinery_unformed.png
A	docs/art_spec_v7/machines/previews/slime_music_box.png
A	docs/art_spec_v7/machines/previews/sprinkler.png
A	docs/art_spec_v7/machines/previews/treasure_pod.png
A	docs/art_spec_v7/machines/textures/README.md
A	docs/art_spec_v7/machines/textures/audit/texture_audit_barrier_glass.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_corral_post.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_corral_post_glow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_cream_panel.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_cream_stave.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_feeder_panel.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_garden_dome_front.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_garden_dome_front_glow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_garden_dome_side.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_garden_dome_top.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_garden_paver.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_garden_rail_side.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_garden_rail_top.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_glass.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_lamp_yellow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_lamp_yellow_glow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_lime_light.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_lime_light_glow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_market_chalk.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_market_chalk_tile.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_market_sign.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_market_tile.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_metal_band.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_navy_panel.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_navy_vent.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_nutrient_crystal.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_nutrient_overlay.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_nutrient_overlay_glow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_nutrient_soil.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_nutrient_soil_side.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_pod_window.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_port_ring.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_port_ring_glow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_refinery_base_side.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_refinery_base_top.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_refinery_casing.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_refinery_hatch.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_refinery_hatch_glow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_refinery_shell.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_refinery_terminal_front.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_refinery_terminal_front_glow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_screen.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_screen_glow.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_speaker.png
A	docs/art_spec_v7/machines/textures/audit/texture_audit_window_frame.png
A	docs/art_spec_v7/machines/textures/barrier_glass.png
A	docs/art_spec_v7/machines/textures/corral_post.png
A	docs/art_spec_v7/machines/textures/corral_post_glow.png
A	docs/art_spec_v7/machines/textures/cream_panel.png
A	docs/art_spec_v7/machines/textures/cream_stave.png
A	docs/art_spec_v7/machines/textures/examples/board_1x1_pink.png
A	docs/art_spec_v7/machines/textures/examples/board_3x1_stall.png
A	docs/art_spec_v7/machines/textures/examples/board_3x2_list.png
A	docs/art_spec_v7/machines/textures/examples/sign_honey.png
A	docs/art_spec_v7/machines/textures/examples/sign_pink.png
A	docs/art_spec_v7/machines/textures/feeder_panel.png
A	docs/art_spec_v7/machines/textures/garden_dome_front.png
A	docs/art_spec_v7/machines/textures/garden_dome_front_glow.png
A	docs/art_spec_v7/machines/textures/garden_dome_side.png
A	docs/art_spec_v7/machines/textures/garden_dome_top.png
A	docs/art_spec_v7/machines/textures/garden_paver.png
A	docs/art_spec_v7/machines/textures/garden_rail_side.png
A	docs/art_spec_v7/machines/textures/garden_rail_top.png
A	docs/art_spec_v7/machines/textures/glass.png
A	docs/art_spec_v7/machines/textures/lamp_yellow.png
A	docs/art_spec_v7/machines/textures/lamp_yellow_glow.png
A	docs/art_spec_v7/machines/textures/lime_light.png
A	docs/art_spec_v7/machines/textures/lime_light_glow.png
A	docs/art_spec_v7/machines/textures/market_chalk.png
A	docs/art_spec_v7/machines/textures/market_chalk_tile.png
A	docs/art_spec_v7/machines/textures/market_sign.png
A	docs/art_spec_v7/machines/textures/market_tile.png
A	docs/art_spec_v7/machines/textures/metal_band.png
A	docs/art_spec_v7/machines/textures/navy_panel.png
A	docs/art_spec_v7/machines/textures/navy_vent.png
A	docs/art_spec_v7/machines/textures/nutrient_crystal.png
A	docs/art_spec_v7/machines/textures/nutrient_overlay.png
A	docs/art_spec_v7/machines/textures/nutrient_overlay_flecks.json
A	docs/art_spec_v7/machines/textures/nutrient_overlay_glow.png
A	docs/art_spec_v7/machines/textures/nutrient_soil.png
A	docs/art_spec_v7/machines/textures/nutrient_soil_composite_preview.png
A	docs/art_spec_v7/machines/textures/nutrient_soil_side.png
A	docs/art_spec_v7/machines/textures/pod_window.png
A	docs/art_spec_v7/machines/textures/port_ring.png
A	docs/art_spec_v7/machines/textures/port_ring_glow.png
A	docs/art_spec_v7/machines/textures/refinery_base_side.png
A	docs/art_spec_v7/machines/textures/refinery_base_top.png
A	docs/art_spec_v7/machines/textures/refinery_casing.png
A	docs/art_spec_v7/machines/textures/refinery_hatch.png
A	docs/art_spec_v7/machines/textures/refinery_hatch_glow.png
A	docs/art_spec_v7/machines/textures/refinery_shell.png
A	docs/art_spec_v7/machines/textures/refinery_terminal_front.png
A	docs/art_spec_v7/machines/textures/refinery_terminal_front_glow.png
A	docs/art_spec_v7/machines/textures/screen.png
A	docs/art_spec_v7/machines/textures/screen_glow.png
A	docs/art_spec_v7/machines/textures/speaker.png
A	docs/art_spec_v7/machines/textures/window_frame.png
A	docs/art_spec_v7/palette_swatches.png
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
A	docs/art_spec_v7/references/README.md
A	docs/art_spec_v7/references/chickens/chickadoo_sr2.png
A	docs/art_spec_v7/references/chickens/hen_hen_sr2.png
A	docs/art_spec_v7/references/chickens/mcslime_current_chickens.png
A	docs/art_spec_v7/references/chickens/roostro_sr2.png
A	docs/art_spec_v7/references/contact_sheet_ingame.png
A	docs/art_spec_v7/references/contact_sheet_slimes.png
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
A	docs/art_spec_v7/references/icons/angler_gordo_sr2.png
A	docs/art_spec_v7/references/icons/angler_plort_sr2.png
A	docs/art_spec_v7/references/icons/angler_slime_sr2.png
A	docs/art_spec_v7/references/icons/batty_gordo_sr2.png
A	docs/art_spec_v7/references/icons/batty_plort_sr2.png
A	docs/art_spec_v7/references/icons/batty_slime_sr2.png
A	docs/art_spec_v7/references/icons/boom_gordo_sr2.png
A	docs/art_spec_v7/references/icons/boom_plort_sr2.png
A	docs/art_spec_v7/references/icons/boom_slime_sr2.png
A	docs/art_spec_v7/references/icons/cotton_gordo_sr2.png
A	docs/art_spec_v7/references/icons/cotton_plort_sr2.png
A	docs/art_spec_v7/references/icons/cotton_slime_sr2.png
A	docs/art_spec_v7/references/icons/crystal_gordo_sr2.png
A	docs/art_spec_v7/references/icons/crystal_plort_sr2.png
A	docs/art_spec_v7/references/icons/crystal_slime_sr2.png
A	docs/art_spec_v7/references/icons/dervish_gordo_sr2.png
A	docs/art_spec_v7/references/icons/dervish_plort_sr2.png
A	docs/art_spec_v7/references/icons/dervish_slime_sr2.png
A	docs/art_spec_v7/references/icons/fire_plort_sr2.png
A	docs/art_spec_v7/references/icons/fire_slime_sr2.png
A	docs/art_spec_v7/references/icons/flutter_gordo_sr2.png
A	docs/art_spec_v7/references/icons/flutter_plort_sr2.png
A	docs/art_spec_v7/references/icons/flutter_slime_sr2.png
A	docs/art_spec_v7/references/icons/hunter_gordo_sr2.png
A	docs/art_spec_v7/references/icons/hunter_plort_sr2.png
A	docs/art_spec_v7/references/icons/hunter_slime_sr2.png
A	docs/art_spec_v7/references/icons/mosaic_gordo_sr1.png
A	docs/art_spec_v7/references/icons/mosaic_plort_sr1.png
A	docs/art_spec_v7/references/icons/mosaic_slime_sr1.png
A	docs/art_spec_v7/references/icons/phosphor_gordo_sr2.png
A	docs/art_spec_v7/references/icons/phosphor_plort_sr2.png
A	docs/art_spec_v7/references/icons/phosphor_slime_sr2.png
A	docs/art_spec_v7/references/icons/pink_gordo_sr2.png
A	docs/art_spec_v7/references/icons/pink_plort_sr2.png
A	docs/art_spec_v7/references/icons/pink_slime_sr2.png
A	docs/art_spec_v7/references/icons/quantum_gordo_sr1.png
A	docs/art_spec_v7/references/icons/quantum_plort_sr1.png
A	docs/art_spec_v7/references/icons/quantum_slime_sr1.png
A	docs/art_spec_v7/references/icons/rad_gordo_sr1.png
A	docs/art_spec_v7/references/icons/rad_plort_sr1.png
A	docs/art_spec_v7/references/icons/rad_slime_sr1.png
A	docs/art_spec_v7/references/icons/ringtail_gordo_sr2.png
A	docs/art_spec_v7/references/icons/ringtail_plort_sr2.png
A	docs/art_spec_v7/references/icons/ringtail_slime_sr2.png
A	docs/art_spec_v7/references/icons/rock_gordo_sr2.png
A	docs/art_spec_v7/references/icons/rock_plort_sr2.png
A	docs/art_spec_v7/references/icons/rock_slime_sr2.png
A	docs/art_spec_v7/references/icons/saber_gordo_sr2.png
A	docs/art_spec_v7/references/icons/saber_plort_sr2.png
A	docs/art_spec_v7/references/icons/saber_sketch_sr1.png
A	docs/art_spec_v7/references/icons/saber_slime_sr2.png
A	docs/art_spec_v7/references/icons/sloomber_gordo_sr2.png
A	docs/art_spec_v7/references/icons/sloomber_plort_sr2.png
A	docs/art_spec_v7/references/icons/sloomber_slime_sr2.png
A	docs/art_spec_v7/references/icons/tabby_gordo_sr2.png
A	docs/art_spec_v7/references/icons/tabby_plort_sr2.png
A	docs/art_spec_v7/references/icons/tabby_slime_sr2.png
A	docs/art_spec_v7/references/icons/tangle_gordo_sr2.png
A	docs/art_spec_v7/references/icons/tangle_plort_sr2.png
A	docs/art_spec_v7/references/icons/tangle_slime_sr2.png
A	docs/art_spec_v7/references/icons/twin_gordo_sr2.png
A	docs/art_spec_v7/references/icons/twin_plort_sr2.png
A	docs/art_spec_v7/references/icons/twin_slime_sr2.png
A	docs/art_spec_v7/references/icons/yolky_plort_sr2.png
A	docs/art_spec_v7/references/icons/yolky_slime_sr2.png
A	docs/art_spec_v7/references/ingame/AnglerEating1.png
A	docs/art_spec_v7/references/ingame/AnglerEating2.png
A	docs/art_spec_v7/references/ingame/AnglerSparkle.png
A	docs/art_spec_v7/references/ingame/AnglerStunned.png
A	docs/art_spec_v7/references/ingame/FeralAngler.png
A	docs/art_spec_v7/references/ingame/HappyAnglerSlime.png
A	docs/art_spec_v7/references/ingame/WildAnglers.png
A	docs/art_spec_v7/references/machines/SOURCES.txt
A	docs/art_spec_v7/references/machines/fandom_BlueTeleporterUnlinked.jpg
A	docs/art_spec_v7/references/machines/fandom_BlueWarpDepotUnlinked.jpg
A	docs/art_spec_v7/references/machines/fandom_CoopFullUpgradesSR2.jpg
A	docs/art_spec_v7/references/machines/fandom_CorralFullUpgradesSR2.jpg
A	docs/art_spec_v7/references/machines/fandom_DroneStationModule.jpg
A	docs/art_spec_v7/references/machines/fandom_Fabricator SR2.jpg
A	docs/art_spec_v7/references/machines/fandom_GadgetsMyWayPlacement SR2.jpg
A	docs/art_spec_v7/references/machines/fandom_GardenDefault SR2.jpg
A	docs/art_spec_v7/references/machines/fandom_GardenNutrientSoil SR2.jpg
A	docs/art_spec_v7/references/machines/fandom_GardenScareslime SR2.jpg
A	docs/art_spec_v7/references/machines/fandom_GardenSprinkler SR2.jpg
A	docs/art_spec_v7/references/machines/fandom_Refinery SR2.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2 Incinerator AshTrough.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2 Incinerator Default.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2 Incinerator Plort Collector.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2CoopDefault.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2CorralAirNet.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2CorralAutofeeder.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2CorralDefault.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2CorralHighWalls.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2CorralMusicBox.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2CorralPlortCollector.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2CorralSolarShield.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2PlortMarket.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2PondDefault.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2PondPlortCollector.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2QuantumDrone.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2SiloTier1.jpg
A	docs/art_spec_v7/references/machines/fandom_SR2SiloTier4.jpg
A	docs/art_spec_v7/references/machines/fandom_TreasurePod1SR2.jpg
A	docs/art_spec_v7/references/machines/yt_AfWMC2YKcoM.jpg
A	docs/art_spec_v7/references/machines/yt_IV8P-knHWSE.jpg
A	docs/art_spec_v7/references/machines/yt_QV_qhp5ZLOM.jpg
A	docs/art_spec_v7/references/machines/yt_ewZHjTz-X2Q.jpg
A	docs/art_spec_v7/references/machines/yt_pdG1_LBpdGc.jpg
A	docs/art_spec_v7/references/palette_samples.txt
A	docs/art_spec_v7/references/steam/sr2_steam_01.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_02.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_03.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_04.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_05.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_06.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_07.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_08.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_09.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_10.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_11.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_12.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_13.jpg
A	docs/art_spec_v7/references/tarr/SOURCES.txt
A	docs/art_spec_v7/references/tarr/compare_current_vs_original.jpg
A	docs/art_spec_v7/references/tarr/mcslime_current_tarr.png
A	docs/art_spec_v7/references/tarr/tarr_7XtF0iNiwOw.jpg
A	docs/art_spec_v7/references/tarr/tarr_B45MIp7Dnxc.jpg
A	docs/art_spec_v7/references/tarr/tarr_D5xqW5sk4hI.jpg
A	docs/art_spec_v7/references/tarr/tarr_FEthq7zJR4E.jpg
A	docs/art_spec_v7/references/tarr/tarr_IbQr82LPFq8.jpg
A	docs/art_spec_v7/references/tarr/tarr_ImjccBAAmV8.jpg
A	docs/art_spec_v7/references/tarr/tarr_M8_dFwijINY.jpg
A	docs/art_spec_v7/references/tarr/tarr_OxTmIZMx9E0.jpg
A	docs/art_spec_v7/references/tarr/tarr_TxMQOaFCuqY.jpg
A	docs/art_spec_v7/references/tarr/tarr_icon_sr1.png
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
A	docs/art_spec_v7/references/veg_crops/water_lettuce_meE8WZT9QcU.jpg
A	docs/art_spec_v7/references/veg_crops/water_lettuce_uK2dHvVg4v4.jpg
A	docs/art_spec_v7/references/youtube/SOURCES.txt
A	docs/art_spec_v7/references/youtube/hunter_7U-MQIHgT5E.jpg
A	docs/art_spec_v7/references/youtube/hunter_LG7begUB9Zc.jpg
A	docs/art_spec_v7/references/youtube/hunter_PG7ZEaSLKKI.jpg
A	docs/art_spec_v7/references/youtube/hunter_i1d99_x40nA.jpg
A	docs/art_spec_v7/references/youtube/hunter_vQ1R8jD2z94.jpg
A	docs/art_spec_v7/references/youtube/hunter_zEpGFBpc8os.jpg
A	docs/art_spec_v7/references/youtube/ringtail_8PO9nCrpzOY.jpg
A	docs/art_spec_v7/references/youtube/ringtail_CtvFroyB0GE.jpg
A	docs/art_spec_v7/references/youtube/ringtail_Y1E8MzFJx6k.jpg
A	docs/art_spec_v7/references/youtube/ringtail_eekNd-TvUEY.jpg
A	docs/art_spec_v7/references/youtube/ringtail_qwG9If2HenA.jpg
A	docs/art_spec_v7/references/youtube/ringtail_rHj-enyAU1k.jpg
A	docs/art_spec_v7/references/youtube/saber_tTuGuDD7Ta8.jpg
A	docs/art_spec_v7/references/youtube/saber_yevHIZWwBL0.jpg
A	docs/art_spec_v7/references/youtube/sloomber_6aLiwRAJRa8.jpg
A	docs/art_spec_v7/references/youtube/sloomber_RzcZ3pWjVnw.jpg
A	docs/art_spec_v7/references/youtube/sloomber_T7GHqmXT9Vg.jpg
A	docs/art_spec_v7/references/youtube/sloomber_VBSTS6yFiuA.jpg
A	docs/art_spec_v7/references/youtube/sloomber_dYgyOjZSFjc.jpg
A	docs/art_spec_v7/references/youtube/sloomber_evcJbHD397A.jpg
A	docs/art_spec_v7/references/youtube/tangle_7ld5jpV9azc.jpg
A	docs/art_spec_v7/references/youtube/tangle_G_D0GkBS2yw.jpg
A	docs/art_spec_v7/references/youtube/tangle_IqHzXPCKKHI.jpg
A	docs/art_spec_v7/references/youtube/tangle_pjpV8b1TbtE.jpg
A	docs/art_spec_v7/references/youtube/twin_WYNMekGNwGI.jpg
A	docs/art_spec_v7/references/youtube/twin_sNGHsa9tA98.jpg
A	docs/art_spec_v7/references/youtube/yolky_2BuvC4Jl47g.jpg
A	docs/art_spec_v7/references/youtube/yolky_KTF6gDR0SiQ.jpg
A	docs/art_spec_v7/references/youtube/yolky_o21iNNxiUjc.jpg
A	docs/art_spec_v7/references/youtube/yolky_po3N6ef4kTA.jpg
A	docs/art_spec_v7/references/youtube/yolky_rpBA8xMO8lk.jpg
A	docs/art_spec_v7/review/SLIME_REVIEW.md
A	docs/art_spec_v7/review/batch1_ingame.png
A	docs/art_spec_v7/review/batch2_ingame.png
A	docs/art_spec_v7/review/batch3_ingame.png
A	docs/art_spec_v7/review/batch4_night.png
A	docs/art_spec_v7/review/batch4_vs_sr2.png
A	docs/art_spec_v7/slime_specs.json
A	docs/art_spec_v7/work/build_slime_specs.py
M	docs/collab/PARTNER_PROGRESS.md
A	docs/collab/machines_plan.md
A	docs/collab/slime_models_plan.md
M	src/main/java/com/pryuan/mcslime/gametest/McSlimeGameTests.java
M	src/main/java/com/pryuan/mcslime/ranch/RanchZoneTier.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeCreativeTabs.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeItems.java
M	src/main/java/com/pryuan/mcslime/slimepedia/SlimepediaEntryCatalog.java
M	src/main/resources/assets/mcslime/blockstates/nutrient_soil.json
A	src/main/resources/assets/mcslime/items/angler_plort.json
A	src/main/resources/assets/mcslime/items/batty_plort.json
A	src/main/resources/assets/mcslime/items/boom_plort.json
A	src/main/resources/assets/mcslime/items/cotton_plort.json
A	src/main/resources/assets/mcslime/items/crystal_plort.json
A	src/main/resources/assets/mcslime/items/dervish_plort.json
A	src/main/resources/assets/mcslime/items/fire_plort.json
A	src/main/resources/assets/mcslime/items/flutter_plort.json
A	src/main/resources/assets/mcslime/items/hunter_plort.json
A	src/main/resources/assets/mcslime/items/mosaic_plort.json
A	src/main/resources/assets/mcslime/items/phosphor_plort.json
A	src/main/resources/assets/mcslime/items/quantum_plort.json
A	src/main/resources/assets/mcslime/items/rad_plort.json
A	src/main/resources/assets/mcslime/items/ringtail_plort.json
A	src/main/resources/assets/mcslime/items/rock_plort.json
A	src/main/resources/assets/mcslime/items/saber_plort.json
A	src/main/resources/assets/mcslime/items/sloomber_plort.json
A	src/main/resources/assets/mcslime/items/tabby_plort.json
A	src/main/resources/assets/mcslime/items/tangle_plort.json
A	src/main/resources/assets/mcslime/items/twin_plort.json
A	src/main/resources/assets/mcslime/items/yolky_plort.json
M	src/main/resources/assets/mcslime/lang/en_us.json
M	src/main/resources/assets/mcslime/lang/zh_tw.json
M	src/main/resources/assets/mcslime/models/block/nutrient_soil.json
A	src/main/resources/assets/mcslime/models/block/nutrient_soil_alt.json
A	src/main/resources/assets/mcslime/models/item/angler_plort.json
A	src/main/resources/assets/mcslime/models/item/batty_plort.json
A	src/main/resources/assets/mcslime/models/item/boom_plort.json
A	src/main/resources/assets/mcslime/models/item/cotton_plort.json
A	src/main/resources/assets/mcslime/models/item/crystal_plort.json
A	src/main/resources/assets/mcslime/models/item/dervish_plort.json
A	src/main/resources/assets/mcslime/models/item/fire_plort.json
A	src/main/resources/assets/mcslime/models/item/flutter_plort.json
A	src/main/resources/assets/mcslime/models/item/hunter_plort.json
A	src/main/resources/assets/mcslime/models/item/mosaic_plort.json
A	src/main/resources/assets/mcslime/models/item/phosphor_plort.json
A	src/main/resources/assets/mcslime/models/item/quantum_plort.json
A	src/main/resources/assets/mcslime/models/item/rad_plort.json
A	src/main/resources/assets/mcslime/models/item/ringtail_plort.json
A	src/main/resources/assets/mcslime/models/item/rock_plort.json
A	src/main/resources/assets/mcslime/models/item/saber_plort.json
A	src/main/resources/assets/mcslime/models/item/sloomber_plort.json
A	src/main/resources/assets/mcslime/models/item/tabby_plort.json
A	src/main/resources/assets/mcslime/models/item/tangle_plort.json
A	src/main/resources/assets/mcslime/models/item/twin_plort.json
A	src/main/resources/assets/mcslime/models/item/yolky_plort.json
A	src/main/resources/assets/mcslime/textures/block/nutrient_crystal.png
A	src/main/resources/assets/mcslime/textures/block/nutrient_overlay.png
M	src/main/resources/assets/mcslime/textures/block/nutrient_soil.png
A	src/main/resources/assets/mcslime/textures/block/nutrient_soil_side.png
A	src/main/resources/assets/mcslime/textures/item/angler_plort.png
A	src/main/resources/assets/mcslime/textures/item/batty_plort.png
A	src/main/resources/assets/mcslime/textures/item/boom_plort.png
A	src/main/resources/assets/mcslime/textures/item/cotton_plort.png
A	src/main/resources/assets/mcslime/textures/item/crystal_plort.png
A	src/main/resources/assets/mcslime/textures/item/dervish_plort.png
A	src/main/resources/assets/mcslime/textures/item/fire_plort.png
A	src/main/resources/assets/mcslime/textures/item/flutter_plort.png
M	src/main/resources/assets/mcslime/textures/item/honey_plort.png
A	src/main/resources/assets/mcslime/textures/item/hunter_plort.png
A	src/main/resources/assets/mcslime/textures/item/mosaic_plort.png
A	src/main/resources/assets/mcslime/textures/item/phosphor_plort.png
M	src/main/resources/assets/mcslime/textures/item/pink_plort.png
M	src/main/resources/assets/mcslime/textures/item/puddle_plort.png
A	src/main/resources/assets/mcslime/textures/item/quantum_plort.png
A	src/main/resources/assets/mcslime/textures/item/rad_plort.png
A	src/main/resources/assets/mcslime/textures/item/ringtail_plort.png
A	src/main/resources/assets/mcslime/textures/item/rock_plort.png
A	src/main/resources/assets/mcslime/textures/item/saber_plort.png
A	src/main/resources/assets/mcslime/textures/item/sloomber_plort.png
A	src/main/resources/assets/mcslime/textures/item/tabby_plort.png
A	src/main/resources/assets/mcslime/textures/item/tangle_plort.png
A	src/main/resources/assets/mcslime/textures/item/twin_plort.png
A	src/main/resources/assets/mcslime/textures/item/yolky_plort.png
A	tools/texture_audit/inspect_texture.py
```

### Recent Commits on Partner Branch (`git log -n 10`)
- `5009ef8` (2026-11-29) wip(art): denser vegetable crop leaves (mirrored overlay + potato broad leaves); veg crop refs — Claude
- `62b5555` (2026-11-29) docs(review): in-game review of Batch 1-4 slimes (main fc74377) with SR2 comparison — Claude
- `700f240` (2026-11-29) wip(art): 5 vegetable crops + moondew nectar (carrot stays vanilla) — Claude
- `15cd86f` (2026-11-29) wip(art): per-species fruit tree shapes from SR2 in-game references; polaricherry face continuity — Claude
- `7b27030` (2026-11-29) wip(art): 6 more fruit trees in the approved pogofruit style — Claude
- `61246ed` (2026-11-29) chore(art): track generated pogofruit models/blockstate (generated/), drop committed pycache — Claude
- `622de88` (2026-11-29) wip(art): pogofruit fruit as a single cube with a clean tile texture; random fruit placement — Claude
- `ef14d9d` (2026-11-29) docs(collab): partner progress auto-sync — Claude
- `475691d` (2026-11-29) wip(art): pogofruit fruits grow on the leaf blocks as 3D fruit models (flat item icon) — Claude
- `1a0b477` (2026-11-29) wip(art): pogofruit tree pilot (sapling -> thin-trunk tree with leaves, hanging fruit) + SR2 food icon refs — Claude
<!-- PARTNER-AUTO-SYNC:END -->
