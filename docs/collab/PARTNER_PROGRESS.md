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
- **Last Partner Auto-Sync (UTC)**: `2026-12-04 14:21:16 UTC`
- **Partner Branch**: `partner/ai-collab`
- **HEAD Commit**: `47bb4a3` (`47bb4a3fddf86ff19d3e73b88becbccac4908d58`)
- **Base `origin/main` Commit**: `d796a7c` (merge-base with `origin/main`)

### Files Changed Relative to `origin/main` (`git diff --name-status`)
```text
A	docs/art_spec_v7/gordo/make_shrines.py
A	docs/art_spec_v7/new_species/make_shadow_hyper.py
M	docs/art_spec_v7/particles/paint_particles.py
M	docs/art_spec_v7/particles/particles_preview.png
A	docs/art_spec_v7/review/gordo_shrines_six_more.png
A	docs/art_spec_v7/review/gordo_shrines_v2.png
A	docs/art_spec_v7/review/ringtail_gordo_petrify.png
A	docs/art_spec_v7/review/ringtail_petrify_progress.png
A	docs/art_spec_v7/review/shadow_hyper_front.png
M	docs/collab/PARTNER_PROGRESS.md
A	src/main/java/com/pryuan/mcslime/block/GiantEggBlock.java
M	src/main/java/com/pryuan/mcslime/block/TreasurePodBlock.java
M	src/main/java/com/pryuan/mcslime/client/McSlimeClient.java
M	src/main/java/com/pryuan/mcslime/client/StageCaptureHelper.java
M	src/main/java/com/pryuan/mcslime/client/particle/SlimeFxParticle.java
M	src/main/java/com/pryuan/mcslime/client/render/CubeSlimeRenderState.java
M	src/main/java/com/pryuan/mcslime/client/render/ExtraEntityRenderers.java
M	src/main/java/com/pryuan/mcslime/client/render/SlimeBodyMesh.java
M	src/main/java/com/pryuan/mcslime/client/render/SlimeBodyRenderer.java
M	src/main/java/com/pryuan/mcslime/client/render/SlimeFace.java
M	src/main/java/com/pryuan/mcslime/client/render/SlimeTraitMeshes.java
M	src/main/java/com/pryuan/mcslime/entity/slime/BaseSlimeEntity.java
M	src/main/java/com/pryuan/mcslime/entity/slime/GordoSlimeEntity.java
M	src/main/java/com/pryuan/mcslime/entity/slime/SlimeAbilities.java
M	src/main/java/com/pryuan/mcslime/event/McSlimeEvents.java
M	src/main/java/com/pryuan/mcslime/gametest/McSlimeGameTests.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeBlocks.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeCreativeTabs.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeEntities.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeItems.java
M	src/main/java/com/pryuan/mcslime/registry/McSlimeParticles.java
M	src/main/java/com/pryuan/mcslime/slime/SlimeDiet.java
M	src/main/java/com/pryuan/mcslime/slime/SlimeSpecies.java
M	src/main/java/com/pryuan/mcslime/slimepedia/SlimepediaEntryCatalog.java
A	src/main/resources/assets/mcslime/blockstates/giant_egg.json
M	src/main/resources/assets/mcslime/blockstates/treasure_pod.json
A	src/main/resources/assets/mcslime/items/giant_egg.json
A	src/main/resources/assets/mcslime/items/hyper_plort.json
A	src/main/resources/assets/mcslime/items/hyper_slime_spawn_egg.json
A	src/main/resources/assets/mcslime/items/shadow_plort.json
A	src/main/resources/assets/mcslime/items/shadow_slime_spawn_egg.json
M	src/main/resources/assets/mcslime/lang/en_us.json
M	src/main/resources/assets/mcslime/lang/zh_tw.json
A	src/main/resources/assets/mcslime/models/block/giant_egg_briar.json
A	src/main/resources/assets/mcslime/models/block/giant_egg_candied.json
A	src/main/resources/assets/mcslime/models/block/giant_egg_hen_hen.json
A	src/main/resources/assets/mcslime/models/block/giant_egg_painted.json
A	src/main/resources/assets/mcslime/models/block/giant_egg_sea.json
A	src/main/resources/assets/mcslime/models/block/giant_egg_stony.json
A	src/main/resources/assets/mcslime/models/block/giant_egg_thunder.json
A	src/main/resources/assets/mcslime/models/item/hyper_plort.json
A	src/main/resources/assets/mcslime/models/item/hyper_plort_3d.json
A	src/main/resources/assets/mcslime/models/item/hyper_slime_spawn_egg.json
A	src/main/resources/assets/mcslime/models/item/shadow_plort.json
A	src/main/resources/assets/mcslime/models/item/shadow_plort_3d.json
A	src/main/resources/assets/mcslime/models/item/shadow_slime_spawn_egg.json
A	src/main/resources/assets/mcslime/particles/spark.json
A	src/main/resources/assets/mcslime/particles/wisp.json
A	src/main/resources/assets/mcslime/textures/block/giant_egg_briar.png
A	src/main/resources/assets/mcslime/textures/block/giant_egg_candied.png
A	src/main/resources/assets/mcslime/textures/block/giant_egg_hen_hen.png
A	src/main/resources/assets/mcslime/textures/block/giant_egg_painted.png
A	src/main/resources/assets/mcslime/textures/block/giant_egg_sea.png
A	src/main/resources/assets/mcslime/textures/block/giant_egg_stony.png
A	src/main/resources/assets/mcslime/textures/block/giant_egg_thunder.png
A	src/main/resources/assets/mcslime/textures/entity/slime/hyper_slime.png
A	src/main/resources/assets/mcslime/textures/entity/slime/shadow_slime.png
A	src/main/resources/assets/mcslime/textures/item/hyper_plort.png
A	src/main/resources/assets/mcslime/textures/item/hyper_slime_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/item/plort3d/hyper_plort.png
A	src/main/resources/assets/mcslime/textures/item/plort3d/shadow_plort.png
A	src/main/resources/assets/mcslime/textures/item/shadow_plort.png
A	src/main/resources/assets/mcslime/textures/item/shadow_slime_spawn_egg.png
A	src/main/resources/assets/mcslime/textures/particle/spark_0.png
A	src/main/resources/assets/mcslime/textures/particle/spark_1.png
M	src/main/resources/assets/mcslime/textures/particle/vac_swirl_0.png
M	src/main/resources/assets/mcslime/textures/particle/vac_swirl_1.png
M	src/main/resources/assets/mcslime/textures/particle/vac_swirl_2.png
M	src/main/resources/assets/mcslime/textures/particle/water_spray_0.png
M	src/main/resources/assets/mcslime/textures/particle/water_spray_1.png
M	src/main/resources/assets/mcslime/textures/particle/water_spray_2.png
A	src/main/resources/assets/mcslime/textures/particle/wisp_0.png
A	src/main/resources/assets/mcslime/textures/particle/wisp_1.png
A	src/main/resources/assets/mcslime/textures/particle/wisp_2.png
A	src/main/resources/data/mcslime/loot_table/blocks/giant_egg.json
A	src/main/resources/data/mcslime/neoforge/biome_modifier/add_hyper_slime.json
A	src/main/resources/data/mcslime/neoforge/biome_modifier/add_shadow_slime.json
M	src/main/resources/data/mcslime/structure/gordo_shrine_angler.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_batty.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_boom.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_cotton.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_crystal.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_dervish.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_fire.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_flutter.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_honey.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_hunter.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_mosaic.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_phosphor.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_pink.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_puddle.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_quantum.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_rad.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_ringtail.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_rock.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_saber.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_sloomber.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_tabby.nbt
M	src/main/resources/data/mcslime/structure/gordo_shrine_tangle.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_twin.nbt
A	src/main/resources/data/mcslime/structure/gordo_shrine_yolky.nbt
A	src/main/resources/data/mcslime/tags/worldgen/biome/has_hyper_slime.json
M	src/main/resources/data/mcslime/worldgen/structure/gordo_shrine_coast.json
M	src/main/resources/data/mcslime/worldgen/structure/gordo_shrine_desert.json
M	src/main/resources/data/mcslime/worldgen/structure/gordo_shrine_forest.json
M	src/main/resources/data/mcslime/worldgen/structure/gordo_shrine_jungle.json
M	src/main/resources/data/mcslime/worldgen/structure/gordo_shrine_mountain.json
M	src/main/resources/data/mcslime/worldgen/structure/gordo_shrine_plains.json
M	src/main/resources/data/mcslime/worldgen/structure/gordo_shrine_snowy.json
M	src/main/resources/data/mcslime/worldgen/template_pool/gordo_shrine_coast.json
M	src/main/resources/data/mcslime/worldgen/template_pool/gordo_shrine_desert.json
M	src/main/resources/data/mcslime/worldgen/template_pool/gordo_shrine_forest.json
M	src/main/resources/data/mcslime/worldgen/template_pool/gordo_shrine_mountain.json
M	src/main/resources/data/mcslime/worldgen/template_pool/gordo_shrine_plains.json
M	src/test/java/com/pryuan/mcslime/McSlimeCoreLogicTest.java
```

### Recent Commits on Partner Branch (`git log -n 10`)
- `47bb4a3` (2026-12-04) feat(gordo): Ringtail Gordo petrifies gradually in daylight; Slimepedia entries for new traits, Shadow/Hyper, Gordo shrines — Claude
- `e823348` (2026-12-04) feat(gordo): six more shrines (Rad, Fire, Mosaic, Yolky, Twin, Sloomber); Hyper goggles over the eyes — Claude
- `9c71cce` (2026-12-04) feat(ringtail): gradual petrification (progress, slowing, stone coat, dust) — Claude
- `62489d2` (2026-12-04) feat(slimes): Hyper recolour to orange, spark/wisp particles, Hyper halo+visor and Shadow wisp meshes (Largo-aware) — Claude
- `4ea7cc8` (2026-12-04) feat(slimes): Shadow and Hyper species (traits, assets, spawns, lang, Slimepedia, GameTest) — Claude
- `23d9279` (2026-12-04) feat(yolky): giant egg block laid near Yolky; GameTest for egg and stable shrine chunk loading — Claude
- `141d327` (2026-12-04) feat(slimes): Twin portals, Sloomber sleep aura and drowsy plort — Claude
- `5cc112f` (2026-12-04) feat(gordo): shrines regenerated by docs/art_spec_v7/gordo/make_shrines.py: no brick ruins, the Gordo sits in a pressed-down crater with a natural biome ground rim; treasure pod now has FACING and faces the same way as its Gordo (rotates with the structure); new Phosphor (cave mouth, pod inside), Batty (scorched rock), Hunter (rock alcove + mushrooms) and Ringtail (stone pillars) shrines added to their biome pools; GameTest checks all 18 — Claude
- `d796a7c` (2026-12-04) chore: partner progress sync — Claude
- `d274e46` (2026-12-04) docs(collab): Gordo + new-slime traits spec for review (4 missing SR2 Gordos, Shadow/Hyper, Twin/Sloomber/Yolky), nothing built yet — Claude
<!-- PARTNER-AUTO-SYNC:END -->
