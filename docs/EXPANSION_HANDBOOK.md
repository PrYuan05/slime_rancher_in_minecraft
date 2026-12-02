# Slime Rancher in Minecraft — 模組擴充與製作標準手冊

本手冊整理目前專案已建立的架構與實戰工作流，讓未來要新增 **A. 史萊姆**、**B. 作物／果樹／雞**、**C. 牧場機器與升級** 時，可以照清單一次補齊所有程式碼、模型、貼圖、音效、粒子與驗證步驟，不再漏掉任何鉤子。

---

## A. 新增一種史萊姆（Slime）一次完成清單

| 項目 | 對應檔案／路徑 | 必做重點 |
| :--- | :--- | :--- |
| **1. 物種定義與飲食** | [SlimeSpecies.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/slime/SlimeSpecies.java) | 新增列舉：ID、晶粉 ID、基礎價格、買家職業、`SlimeDiet`、最愛食物 ID、最愛玩偶 ID、是否夜行／水棲／可混種 Largo。 |
| **2. 實體與物品註冊** | [McSlimeEntities.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeEntities.java)<br>[McSlimeItems.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeItems.java)<br>[McSlimeCreativeTabs.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeCreativeTabs.java) | 註冊 `<id>_slime` 實體、`SpawnPlacement`、`<id>_slime_spawn_egg`、`<id>_plort`，並加入創造模式分頁。 |
| **3. 物品欄圖示與晶粉模型** | `assets/mcslime/textures/item/<id>_slime_spawn_egg.png`<br>`assets/mcslime/textures/item/<id>_plort.png`<br>`assets/mcslime/items/*.json`<br>`assets/mcslime/models/item/*.json` | **生怪蛋與 Vacpack 欄位共用 16×16 史萊姆臉圖示**。<br>晶粉在物品欄顯示平面圖示，在地上／手中由 3D 立方體與同色系亮邊輪廓繪製。 |
| **4. 3D 身體、臉部與飾件** | [SlimeBodyMesh.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/client/render/SlimeBodyMesh.java)<br>[SlimeFace.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/client/render/SlimeFace.java)<br>[SlimeTraitMeshes.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/client/render/SlimeTraitMeshes.java)<br>[SlimeBodyRenderer.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/client/render/SlimeBodyRenderer.java)<br>[LargoTraitSlot.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/slime/LargoTraitSlot.java) | - 身體採程序化果凍球（內核＋半透明外殼＋左上高光），搭配 `textures/entity/slime/<id>_slime.png`。<br>- `SlimeFace`：設定 `Palette`（眼／嘴線／舌／腮紅，禁純黑）與 `speciesFace()` 專屬眼距嘴型。<br>- `SlimeTraitMeshes`：實作實體 3D 飾件（耳、翼、尾、冠、牙等），並接入 `LargoTraitSlot` 讓混種 Largo 自動染色與槽位避讓。 |
| **5. 動畫與特殊行為** | [BaseSlimeEntity.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/entity/slime/BaseSlimeEntity.java)<br>[LargoSlimeEntity.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/entity/slime/LargoSlimeEntity.java) | - 跳躍移動（1–1.5 格、無落地傷、前搖 `EVENT_ANTICIPATE`、吞嚥鼓起與吐晶粉動畫）已共用。<br>- 特有能力（如抗火、震波、發光輻射、旋風、瞬移）用 `hasSpecies(SlimeSpecies)` 判斷，讓**純種與 Largo 皆可觸發**。 |
| **6. 音效與互動粒子** | [McSlimeSounds.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeSounds.java)<br>[McSlimeParticles.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeParticles.java)<br>`assets/mcslime/sounds.json` | **動態光點／火花／氣流優先使用粒子系統**，不要在 `SlimeTraitMeshes` 每幀用四邊形硬算。<br>在 `BaseSlimeEntity.spawnSpeciesParticles()` 與能力觸發處發出粒子及音效。 |
| **7. 自然生成、圖鑑與語系** | `data/mcslime/neoforge/biome_modifier/add_<id>_slime.json`<br>`data/mcslime/tags/worldgen/biome/has_<id>_slime.json`<br>[SlimepediaEntryCatalog.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/slimepedia/SlimepediaEntryCatalog.java)<br>`assets/mcslime/lang/en_us.json`, `zh_tw.json` | 綁定群系生成條件（晝／夜／洞穴／水／下界／終界），並補齊圖鑑條目與雙語翻譯。 |

---

## B. 新增作物、果樹或雞（Crop / Fruit Tree / Chicken）一次完成清單

### B-1. 作物與果樹
| 項目 | 對應檔案／路徑 | 必做重點 |
| :--- | :--- | :--- |
| **1. 方塊與物品註冊** | [McSlimeBlocks.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeBlocks.java)<br>[McSlimeItems.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeItems.java) | - 作物：`SlimeCropBlock`（4 階段 `AGE 0..3`）。<br>- 果樹：細幹 `FruitTreeLogBlock`（6px）、4–5 格 `TreeShape` 的 `FruitTreeSaplingBlock`、`FruitingLeavesBlock`、可選 `HangingFruitBlock`。<br>- **注意**：每個出現在戰利品表的方塊（含樹幹 `*_log`）都必須註冊對應 `BlockItem`，否則 `RegistryDataLoader` 啟動會崩潰。 |
| **2. 物品欄貼圖與 3D 模型** | `assets/mcslime/textures/item/*.png`<br>`assets/mcslime/models/block/*.json`<br>`assets/mcslime/blockstates/*.json` | 16×16 物品欄貼圖；作物各生長階段 3D 模型與樹葉花／果階段模型；對應方塊戰利品表 `data/mcslime/loot_table/blocks/*.json`。 |
| **3. 食物類別與「誰愛吃／誰可吃」** | [SlimeFoodRegistry.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/slime/SlimeFoodRegistry.java)<br>[SlimeDiet.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/slime/SlimeDiet.java) | 登記食物屬於 `FRUIT` / `VEGGIE` / `MEAT`。<br>- **同類可吃**：只要史萊姆的 `SlimeDiet` 符合（例如 `FRUIT`、`VEGGIE` 或 `OMNIVORE`），非最愛也能吃並產出 1 顆晶粉。<br>- **例外限制**：例如 `PUDDLE`（水窪）只靠水、或 `NECTAR`/`ASH` 等特殊食性不會吃一般類別。<br>- **最愛加倍**：若剛好命中 `SlimeSpecies.getFavoriteFoodId()`，會產出 **2× 晶粉**並冒愛心。 |
| **4. 裝置互動與自然生成** | [McSlimeWorldgen.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/world/McSlimeWorldgen.java)<br>`data/mcslime/worldgen/feature/` & `placed_feature/`<br>`data/mcslime/neoforge/biome_modifier/add_flora_*.json` | - `SlimeCropBlock` / `FruitTreeSaplingBlock` 支援 `NutrientSoilBlock`（與 Lv.1/2 土壤加速）、`SPRINKLER`（Lv.3 搖落熟果）、`HARVESTER`（自動收集／Lv.2 收割）與 `GardenDomeBlock` 自動播種。<br>- 新增 `wild_<name>.json` 到 `worldgen/feature`（MC 26.3 新路徑，無 `configured_feature`）讓野外草地／沙地自然生成。 |

### B-2. 模組內的雞（Chicken）
| 項目 | 對應檔案／路徑 | 必做重點 |
| :--- | :--- | :--- |
| **1. 品種與實體** | [SRChickenBreed.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/entity/chicken/SRChickenBreed.java)<br>[SRChickenEntity.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/entity/chicken/SRChickenEntity.java)<br>[McSlimeEntities.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeEntities.java) | 定義品種、繁殖配對關係、生怪蛋物品；接上 `VacpackItem` 吸取（拍翅＋掉羽毛粒子）與肉食史萊姆捕食（`SlimeSpecies` 最愛雞種判定）。 |
| **2. 模型、貼圖與音效** | `assets/mcslime/geckolib/models/*.json`<br>`assets/mcslime/textures/entity/chicken/*.png`<br>`assets/mcslime/textures/item/*_spawn_egg.png` | GeckoLib 3D 模型＋各品種喙／冠／羽毛貼圖（透過 `inspect_mob_texture.py` 檢核）；16×16 生怪蛋兼 Vacpack 欄位圖示；母雞／公雞／小雞音效。 |
| **3. 自然生成** | `data/mcslime/neoforge/biome_modifier/add_<breed>.json`<br>`data/mcslime/tags/worldgen/biome/has_<breed>.json` | 綁定群系與生成權重（已移除原版雞）。 |

---

## C. 新增牧場機器／升級（Machine / Upgrade）一次完成清單

| 項目 | 對應檔案／路徑 | 必做重點 |
| :--- | :--- | :--- |
| **1. 方塊與設備種類** | [DynamicZoneBlock.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/block/DynamicZoneBlock.java)<br>[DynamicZoneBlockEntity.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/block/DynamicZoneBlockEntity.java)<br>[McSlimeBlocks.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeBlocks.java)<br>[McSlimeBlockEntities.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeBlockEntities.java) | - 決定是 **3 格高塔**（`isThreeBlockTower()`）還是**單格／1.5 格以下設備**（設定對應 `VoxelShape`，記得 `.noOcclusion()` 避免吃掉地面）。<br>- 若有儲物槽，實作右鍵取出與 `BlockEntity` 同步；在 `getActiveZoneBox()` 自動對齊所屬畜欄或菜園邊界。 |
| **2. 邊框掛載與升級邏輯** | [CorralDevices.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/ranch/CorralDevices.java)（畜欄）<br>[GardenDevices.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/ranch/GardenDevices.java)（菜園）<br>[RanchZoningToolItem.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/item/RanchZoningToolItem.java) | - **設備一律裝在邊框柱／角落上**，不佔用內部空間。<br>- 定義各等級價格、安裝／升級／拆除退半價邏輯，並在 `handleToolAction` 綁定 action ID。 |
| **3. 3D 模型、BER 面板與 GUI 圖示** | `assets/mcslime/models/block/*.json`<br>`assets/mcslime/blockstates/*.json`<br>[DynamicZoneDeviceRenderer.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/client/render/DynamicZoneDeviceRenderer.java)<br>`assets/mcslime/textures/gui/icons/*.png`<br>[RanchMenuScreen.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/client/screen/RanchMenuScreen.java) | - 模型採 SR2 統一色系（奶油白 `cream_panel`＋深海軍藍 `navy_panel`＋金屬環 `metal_band`＋發光窗 `lime_light`）。<br>- 有庫存的機器（如收集器、餵食器、採收器）需接入 `DynamicZoneDeviceRenderer` 在面板顯示**即時物品圖示＋數量 `xN`**。<br>- GUI 輪播圖示為 32×32，統一使用深色外框與高光。 |
| **4. 粒子動畫與音效** | [McSlimeParticles.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeParticles.java)<br>[McSlimeSounds.java](file:///home/antigravity/PrYuan05/slime_rancher_in_minecraft/src/main/java/com/pryuan/mcslime/registry/McSlimeSounds.java) | 每次動作（噴水、吸入、吐食、驅趕、升級）皆須同時發出**粒子動畫**（如 `VAC_SWIRL`、`WATER_SPRAY`、`GLOW`、`HAPPY_VILLAGER`）與**音效**，並在 BER 設定 `lastActionTick` 做面板縮放脈衝。 |

---

## D. 資產取得與驗證優化工作流

### 1. SR2 貼圖與外觀參考怎麼來
1. **第一手視覺參考**：從 **Slime Rancher Wiki / Fandom** 或遊戲內實機截圖取得官方立繪、圖示與實機多角度圖，存於工作區 `references/` 作為比例、配色與特徵位置的基準。
2. **Minecraft 原版風格化（啟用 `minecraft-texture-crafter` Skill）**：
   - 依材質類型套用 Jappa 色相偏移（暗部往冷／紫偏、亮部往暖／黃偏）與像素簇降噪，避免 AI 平塗感。
   - **16×16 物品圖示**：使用深色選擇性外框（Sel-Out）與高對比色階，保持 12–14 px 置中留白。
   - **實體／雞貼圖**：繪製後務必使用 Skill 內的 `inspect_mob_texture.py` 檢查 Box UV 展開與 3–5 色色階。

### 2. 音效怎麼找與製作
1. **來源**：優先從 Slime Rancher Wiki 音訊庫或免版稅 SFX 庫（如 Freesound / Kenney）取得對應短音效（吸取、吐出、水花、啾鳴、史萊姆叫聲）。
2. **格式與規格**：轉為 **`.ogg`（Vorbis 編碼、單聲道 Mono、44100 Hz、長度 0.2–1.5 秒）**——單聲道才能讓 Minecraft 3D 空間定位正常運作！
3. **註冊**：放入 `src/main/resources/assets/mcslime/sounds/<類別>/`，於 `sounds.json` 與 `McSlimeSounds.java` 註冊；若暫無專屬 `.ogg`，可先組合原版輕量音效（如 `WEATHER_RAIN`、`PHANTOM_FLAP`、`BREEZE_INHALE`）並壓低音量與調整音高。

### 3. 四段式驗證流程（每次大改必跑）
1. **資料完整性快速檢查**：確認所有新增 `loot_table/blocks/*.json` 的方塊都有註冊 `BlockItem`、所有 `sounds.json` / `particles/*.json` / `items/*.json` / `blockstates/*.json` 路徑無拼寫錯誤。
2. **編譯與單元測試**：
   ```bash
   ./gradlew test --no-daemon
   ```
3. **無頭客戶端啟動與實機截圖驗證**（同時檢查 `RegistryDataLoader` 與模型載入是否零報錯）：
   ```bash
   xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClient -Dmcslime.captureStage=<stage> --no-daemon
   ```
   截圖會自動存至 `run/screenshots/`，可直接開圖檢視模型比例、貼圖與粒子位置。
4. **打包可試玩 JAR**：
   ```bash
   ./gradlew build --no-daemon
   ```
   產出 `build/libs/mcslime-0.1.0.jar`（Minecraft 26.3 + NeoForge 26.3.0.118 + GeckoLib 5.5.7）。
