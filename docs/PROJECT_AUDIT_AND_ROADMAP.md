# Slime Rancher in Minecraft（`mcslime`）架構診斷、可行方案與 M1–M4 未來路線圖

> **單一事實來源（SSOT）**：最後稽核日期 `2026-12-07` ｜ 基準環境：Minecraft `26.3` / NeoForge `26.3.0.118` / Java `25`
>
> **配套通用指南**：所有 MC 26.3 實測 API、音效轉檔、Worldgen、DataGen、Blockbench 3D 與色彩規範，請見 [MC_26_3_NEOFORGE_MODDING_HANDBOOK.md](MC_26_3_NEOFORGE_MODDING_HANDBOOK.md)。

---

## 一、專案現況與四大資源盤點

### 1.1 程式碼與資源規模（實測統計）
| 項目 | 數量 / 狀態 | 備註 |
| :--- | :--- | :--- |
| **Java 主程式檔** | `128` 支（15 個 package） | 核心系統高度完整，但有部分 God Class 待拆分 |
| **已註冊方塊** | `58` 個 | 58/58 有 blockstate；56/58 有 loot table（`treasure_pod`、`crystal_spike` 特例） |
| **已註冊物品** | `121` 個 | 吸塵槍、Slimepedia、綠寶石袋、25+ 結晶、25 玩具、全套蔬果／雞隻 |
| **已註冊實體** | `36` 個 | **28 種純史萊姆**（SR2 全核心＋SR1 3 種人氣種）＋ Largo / Gordo / Tarr / 玩具 / 全 SR2 雞種 |
| **方塊實體（BE）** | `8` 種 | 動態區域設備、精煉廠、市場看板、農地圓頂、晶簇、焚化爐、Gordo 誘捕器、筒倉 |
| **音效事件** | `201` 個（176 靜態＋25 玩具） | 與 `sounds.json` 及 `.ogg` **100% 齊全，0 缺檔** |
| **粒子與資料附加** | `18` 粒子 / `3` 玩家 Attachment | 皆已序列化、同步並支援 `copyOnDeath()` |
| **雙語在地化** | `1,252` 鍵（`en_us` / `zh_tw`） | **100% 鍵值對齊** |
| **自動化測試** | `12` JUnit 5 ＋ `23` GameTest | 覆蓋基本核心，但吸槍物理／牧場設備／序列化測試不足 |
| **DataGen 產出** | `0`（`src/generated/` 為空） | `build.gradle` 已配 `data` run，尚未建立 Provider |

### 1.2 本機 `sr2_resource/`（31,567 檔）與雲端 Wiki 資產盤點
專案已備齊兩大權威參考庫，開發新功能與美術／音效時可直接對照（遵守手冊 §11 合規與 16×16 再創作原則）：

1. **本機 `sr2_resource/`（共 31,567 檔）**：
   - `Assets/`（26,820 檔）：`Mesh`（8,012）、`Audio`（2,958）、`Texture2D`（2,893）、`Environment`（2,798）、`UI`（2,187）、`PrefabHierarchyObject`（2,187）、`Sprite`（1,700）、`AudioClip`（998）、`Actor`（448）、`VFX`（299）、`Particle`（133）、`LookupData`（42）。
   - `_SFX_Export/`（3,035 檔，已分 18 類）：`01_UI_Menu_HUD` ～ `16_Music`（特別適合補齊吸塵槍升級、新裝置、天氣與新生態域音效）。
   - `_UI_Export/`（1,712 檔，已分 20 類）：`01_Icons_Slimes_Gordos`、`04_Icons_Craft_Resources`、`05_Icons_Gadgets`、`09_Shop_Upgrades`、`10_World_Map_Weather`、`13_HUD` 等（可直接作為 M2 升級／裝置與 M3 21 種資源的 16×16 視覺參照）。
2. **Google Drive 雲端資料夾（20 份 Wiki 壓縮檔，約 1.16 GB）↔ 本機解壓對照**：
   - 雲端 20 份壓縮檔涵蓋 `Slimes (1-8)`、`Largos`、`Gordos (1-3)`、`Plorts (1-3)`、`Food (1-3)`、`Toys`、`Resources`。
   - **已確認本機 [docs/reference/slime_rancher_wiki/](reference/slime_rancher_wiki/) 完整包含上述全部類別，並額外涵蓋 `Gadgets`、`Locations`、`Mechanics`、`Ranch_Buildings`、`Vacpack_and_Upgrades`、`Characters`、`Cosmetics`、`Decorations`（共 16 類＋99 KB `index.md`）**，日常開發直接查閱本機即可，無須重複下載。

---

## 二、現存 8 大技術問題與可行方案

> **狀態標記**：`✅ 本次已處理` 代表已在此次清理執行完成；`🔜 M1–M4 排程` 代表已納入下方對應里程碑。

| 編號 | 問題與影響 | 嚴重度 | 推薦可行方案（首選） | 替代方案 / 備註 | 狀態 |
| :--- | :--- | :---: | :--- | :--- | :---: |
| **P1** | **覆寫原版 `world_preset/normal.json`（1.54 MB）**<br>直接蓋掉原版主世界 Preset 以注入 `rainbow_fields` 與 `starlight_strand`，會與所有主世界生態域模組互斥，且跨 MC 版本極脆弱。 | 🔴 高 | **漸進遷移至標準生態域注入**：優先評估 TerraBlender 軟依賴（有裝則自然融入主世界多模組共存），或建立獨立 **Rainbow Island 維度**承載全 SR2 生態域；同時保留 `BiomeModifier` 作為原版生態域退路。 | 維持原版覆寫並在 Mod 頁面宣告與其他生態域模組不相容（不推薦）。 | ✅ **M3 已完成（獨立維度＋刪除覆寫）** |
| **P2** | **正式版夾帶 3,295 行 `StageCaptureHelper.java`**<br>全專案最大檔案直接放在 `src/main/java` 且無條件掛載於 `McSlimeClient.onClientTick`。 | 🟠 中 | **移至獨立 Gradle `devClient` sourceSet**：只在開發期 `runs.client` 加入 classpath，正式發布 JAR 完全零殘留。 | 短期過渡可先改為檢查 `System.getProperty("mcslime.captureStage") != null` 才註冊 `ClientTickEvent`。 | ✅ **M1 已完成** |
| **P3** | **零 DataGen（`src/generated/` 為空）**<br>58 方塊、220+ 方塊模型、226 物品模型、56 戰利品表、52 BiomeModifier 全靠手寫或外部腳本維護，改版與擴張成本極高。 | 🟠 中 | **新內容全走 DataGen、舊檔遇改即遷**：實作 `GatherDataEvent.Client` 串接 `ModelProvider`、`LootTableProvider`、`RecipeProvider`、`LanguageProvider`；自 M1 起所有新增資源走 `src/generated/resources/`。 | 一次全面重寫所有舊 JSON（工時過大且易改壞現有美術微調，不推薦）。 | ✅ **M1 已啟動** |
| **P4** | **God Class 與雙端靜態 Hook 耦合**<br>`SlimeTraitMeshes`（2,646 行）、`BaseSlimeEntity`（1,821 行）、`CorralZoneRenderer`（1,474 行）、`SlimeBodyMesh`（1,457 行）、`SlimeAbilities`（1,165 行）過於龐大，且用靜態可變欄位串接 Client callback。 | 🟠 中 | **按職責模組化拆分**：<br>1. `SlimeTraitMeshes` 依物種群組拆為數個 renderer helper。<br>2. `BaseSlimeEntity` 抽離飢餓／繁殖／情緒／互動子系統。<br>3. 靜態 client callback 改為乾淨的 Sided Dispatch 或專屬 S2C 封包。 | 僅對新增物種採新介面，舊類別漸進重構。 | 🔜 **M4** |
| **P5** | **核心邏輯測試覆蓋缺口**<br>僅 12 個 JUnit 單元測試；缺乏吸槍物理、牧場設備、煉製廠／倉儲、市場 `SavedData` Codec 回環測試與音效檔案完整性自動化驗證。 | 🟠 中 | **補齊純邏輯 JUnit 5 套件**：新增 `VacpackPhysicsTest`、`RanchDevicesTest`、`EconomyCodecTest`、`AssetIntegrityTest`（驗證 `McSlimeSounds` ↔ `sounds.json` ↔ `.ogg` 與 `en_us`/`zh_tw` 鍵值 100% 齊全）。 | 僅依賴 GameTest（啟動慢，不利快速回歸）。 | ✅ **M1 已完成（27 項）** |
| **P6** | **`build.gradle` 殘留未使用重量級依賴 `GeckoLib 5.5.7`**<br>全專案 0 處 import 或使用，徒增依賴解析與下載風險。 | 🟡 低 | 直接自 `build.gradle` 移除 `GeckoLib` Maven repo 與 `implementation` 依賴。 | — | ✅ **已完成** |
| **P7** | **殘留死碼與 Phase 1 遺留結構**<br>`CorralManagerScreen`、`CubeSlimeRenderer`、`CubeSlimeModel` 已完全無消費者；`SlimeSpecies.ModelFeature` 僅剩 3 個早期物種有非 `NONE` 值。 | 🟡 低 | 本次立即刪除零引用的 3 個死碼類別與 `McSlimeClient` 無用層註冊；`SlimeSpecies.ModelFeature` 於 M1 隨 `SlimeTraitMeshes` 整併移除。 | — | ✅ **全數已清** |
| **P8** | **`McSlimeConfig` 註冊為 `ModConfig.Type.LOCAL`**<br>多人連線時伺服端 Tarr 開關、Radiant 倍率與市場設定不會自動同步給客戶端。 | 🟡 低 | 依 NeoForge 26.3 實測簽名改為 **`ModConfig.Type.SYNCED`**（存於存檔 `serverconfig/mcslime-synced.toml` 並自動同步）。 | — | ✅ **已完成** |

---

## 三、SR1 / SR2 核心玩法完整度矩陣

| 系統模組 | 狀態 | 現況摘要 | 主要缺口 |
| :--- | :---: | :--- | :--- |
| **史萊姆物種（28 種）** | 🟢 完整 | 全 SR2 核心史萊姆＋SR1 3 種（Rad / Quantum / Mosaic）；通用 Largo、野化 Largo、Gordo（含 7 神殿與 3 階誘捕器）、Tarr、Radiant Shuffle Bag | Fire 結晶落水爆開、Charcoal Brick 增產、Yolky 麵包抱枕保鮮 |
| **食物、作物與雞隻** | 🟢 完整 | 8 種果樹、8 種蔬菜、Moondew Nectar、灰燼層（1–16 層）、全 SR2 雞隻品種與長老收集器、Yolky 巨蛋 | — |
| **玩具系統（25 種）** | 🟢 完整 | 25 種最愛玩具＋獨立敲擊音效 | Yolky 麵包抱枕特殊效果 |
| **牧場設施與經濟** | 🟢 完整 | 多邊形／圓形圍欄（含階梯牆／氣網／日光罩）、農地圓頂、雞舍、池塘、焚化爐、筒倉（支援漏斗／Capability）、3×3×3 煉製廠、結晶市場、綠寶石袋、Slimepedia | 煉製廠目前僅用結晶＋綠寶石，待整合 21 種 SR2 資源 |
| **吸塵槍與升級** | 🟡 核心完成 | 4+1 槽、吸射／採收／種植／抽筒倉、Tank Booster（Lv.0–3）、水箱、噴射背包、Pulse Wave、召喚哨 | **Heart Module、Regenerator、Dash Boots、Extra Tank**（及可選能量條／Power Core／Sureshot） |
| **科學裝置（Gadgets）** | 🔴 缺口大 | 僅完成 Gordo Snares 與牧場基礎設備 | **Slime Bait、Hydro Turret、Teleporter、Market Link、Refinery Link**、Taming Bell、Med Station、Drones |
| **生態域與 21 種資源** | 🔴 缺口大 | 僅 `rainbow_fields`、`starlight_strand`（且透過覆寫原版 Preset） | **Ember Valley、Powderfall Bluffs、Grey Labyrinth**；**21 種 SR2 採集資源**（Jellystone、Buzz Wax、Deep Brine 等） |
| **進度與體驗打磨** | 🟡 部分 | 音效與雙語齊全、Knockout 音效已備、Treasure Pod 方塊已存在 | Knockout 完整暈倒返場流程、Treasure Pods 分區戰利品表、**Minecraft Advancements**、**SR2 天氣系統** |

---

## 四、未來待辦事項與 M1–M4 平衡推進路線圖

> 每個里程碑皆遵循「**明確驗收條件**」原則——未達成驗收條件前不算完成。

### Milestone 1（M1）：既有收尾 ＋ 工程底座加固（✅ 已完成）
**目標**：把前幾階段留下的玩法尾巴收乾淨，並建立 DataGen、測試防線與乾淨的正式版打包管線。

- **玩法收尾**（參考：`docs/collab/PARTNER_TODO.md`、`docs/wiki_audit_v2/WIKI_GAP_REPORT.md`）：
  - [x] **Fire 生態尾巴**：`FirePlortItem` 落水立即消失並冒煙粒子＋嘶嘶音效；灰燼層旁放置 `Charcoal Brick` 時 Fire 史萊姆結晶產量加倍。
  - [x] **Yolky 玩具效果**：`Happy Plush Bread Loaf` 放置於巨蛋 8 格內時將 Giant Egg 保鮮期延長為 2 倍（7,200 ticks）。
  - [x] **Knockout 完整流程**：玩家致命傷時依 `McSlimeConfig.ENABLE_KNOCKOUT` 觸發 `PLAYER_KNOCKED_OUT` 音效、清空吸塵槍 4 格槽位（保留升級與水箱）並傳送回重生點。
  - [x] **Treasure Pods 分區戰利品表**：依生態域分三階（GREEN / BLUE / PURPLE）讀取 DataGen 產出之 `mcslime:chests/treasure_pod_<tier>` 並按階梯發放綠寶石獎勵。
- **工程底座**：
  - [x] **啟動 DataGen**：建立 `McSlimeDataGenerators`（`GatherDataEvent.Client` + `DatapackBuiltinEntriesProvider.forReloadableLayer`）與 `McSlimeTreasurePodLoot`，實測 `./gradlew runData` 成功產出至 `src/generated/resources/`。
  - [x] **隔離 `StageCaptureHelper`**：將 3,295 行截圖腳本移至獨立 `src/devClient/java` sourceSet，`McSlimeClient` 改以反射僅在帶 `-Dmcslime.captureStage` 時呼叫，正式版 JAR 完全不含此類別。
  - [x] **補齊核心 JUnit 5 單元測試**：新增 `AssetIntegrityTest`（5 項）與 `M1LogicTest`（10 項），單元測試數由 12 提升至 **27 項**全數通過。
  - [x] **清理 `SlimeSpecies.ModelFeature` 遺留**：已全面移除無用 `ModelFeature` 列舉與欄位。
- **M1 驗收結果**：`./gradlew runData` 寫出 3 份戰利品 JSON、`./gradlew test`（27/27 通過）、`./gradlew build` 產出 JAR 經驗證不含 `StageCaptureHelper.class`、`./gradlew runGameTestServer`（24/24 全綠燈）。

---

### Milestone 2（M2）：SR2 吸塵槍升級 ＋ 第一批科學裝置（✅ 已完成）
**目標**：補齊玩家中後期探索與自動化牧場的核心手感（素材參考：`sr2_resource/_UI_Export/05_Icons_Gadgets`、`09_Shop_Upgrades`、`docs/reference/slime_rancher_wiki/Vacpack_and_Upgrades/`、`Gadgets/`）。

- **SR2 吸塵槍升級**（已接上煉製廠配方、存檔序列化與 `VacpackUpgrades` 實機效果）：
  - [x] **Heart Module**（Lv.1–4，每級 `+4` 最大生命值 / `+2` 顆愛心）
  - [x] **Regenerator**（Lv.1–2，每 `60/30` ticks 自動脫戰回血）
  - [x] **Dash Boots**（Lv.1–2，每級 `+15%` 移動速度）
  - [x] **Extra Tank**（Lv.1–2，擴充吸塵槍主動儲存槽 `4 → 5 → 6` 槽並同步 `VacHotbar` 與 HUD）
  - [ ] *（後續評估）* Energy Bar ＋ Power Core / Power Injector / Tank Guard / Sureshot
- **第一批科學裝置（Gadgets，全走 M1 DataGen 產出模型與戰利品表＋16×16 貼圖）**：
  - [x] **Slime Bait**（`slime_bait`：裝填水果／蔬菜／肉類，每 20 ticks 吸引 16 格內對應食性史萊姆）
  - [x] **Hydro Turret**（`hydro_turret`：每 15 ticks 偵測 12 格內 Tarr 或野化 Largo，噴射水柱擊退、傷害 Tarr 並安撫野化）
  - [x] **Teleporter**（`teleporter`：8 色頻道、透過 `TeleporterSavedData` 支援跨區塊／跨維度雙向傳送）
  - [x] **Market Link**（`market_link`：遠端依當日浮動市價賣出結晶，直存玩家 `EMERALD_POUCH`）
  - [x] **Refinery Link**（`refinery_link`：搭配全球共用 `RefinerySavedData`，遠端將結晶送入基地煉製廠庫存）
- **M2 驗收結果**：4 項升級與 5 種裝置全數具備 16×16 貼圖、DataGen 產出之模型／方塊狀態／戰利品表、雙語鍵與煉製廠配方；`runData`、`test`（33/33）、`build`、`runGameTestServer`（24/24）全數綠燈。

---

### Milestone 3（M3）：Worldgen 相容重構 ＋ 新生態域與 21 種 SR2 採集資源（✅ 已完成）
**目標**：徹底根除原版 World Preset 覆寫風險，並導入 SR2 中後期探索地圖與資源採集循環（素材參考：`sr2_resource/_UI_Export/04_Icons_Craft_Resources`、`docs/reference/slime_rancher_wiki/Locations/`、`Resources/`）。

- **Worldgen 相容重構（解決 P1）**：
  - [x] 完全移除 `data/minecraft/worldgen/world_preset/normal.json`（1.54 MB）原版覆寫，改以獨立 **`mcslime:rainbow_island`** 維度（`dimension_type/rainbow_island.json` ＋ `dimension/rainbow_island.json`）承載全部 5 大彩虹島生態域，並提供 `/mcslime island` 傳送指令。
  - [x] 透過 `M3WorldgenAndResourcesTest` 與 `runGameTestServer` 驗證零原版衝突與完整載入。
- **新生態域**：
  - [x] **Ember Valley**（`ember_valley.json`：Fire / Crystal / Boom / Rock / Batty 史萊姆、熔岩湖）
  - [x] **Powderfall Bluffs**（`powderfall_bluffs.json`：Saber / Sloomber / Hyper / Cotton 史萊姆、Thundercluck、降雪）
- **21 種 SR2 採集資源與節點方塊**：
  - [x] 補齊其餘 15 種 SR2 資源（合計 21 種全齊），並新增 3 種分區可採集充能節點方塊（`resource_node_mineral`、`resource_node_geyser`、`resource_node_hive`）與 18 張 16×16 貼圖、DataGen 資產、Slimepedia 圖鑑。
  - [x] `RefineryLinkBlock` 支援全部 21 種 SR2 資源遠端存入全球煉製廠庫存。
- **M3 驗收結果**：`normal.json` 覆寫已移除、`runData`、`test`（45/45）、`build`、`runGameTestServer`（24/24）全數綠燈。

---

### Milestone 4（M4）：Grey Labyrinth、進度系統、天氣與深度重構（✅ 核心完成）
**目標**：完成 SR2 終局體驗、原生 Minecraft 探索引導與長期程式碼可維護性。

- **終局內容與體驗**：
  - [x] **Grey Labyrinth** 區域（`grey_labyrinth.json`：Twin / Sloomber / Hyper / Shadow 史萊姆生成）與 4 種高階資源（`dream_bubble`、`aqua_glass`、`tin_petal`、`black_indigonium`，含 16×16 貼圖、DataGen 模型、Refinery Link 存入與 Slimepedia 圖鑑）。
  - [x] **Minecraft Advancements 進度樹**：透過 `McSlimeM4Data.AdvancementProvider` DataGen 產出 7 節點完整進度樹（`root` → `first_vacpack` → `first_plort` → `first_gadget` → `teleporter_network` / `labyrinth_explorer` / `storm_chaser`），雙語齊全。
  - [x] **SR2 天氣系統**：實作 `SlimeWeatherType`、`SlimeWeatherSavedData`、`SlimeWeatherManager`（花粉風暴加速作物、雷暴旋風凝結 `lightning_mote` / `storm_glass`、極光微風安撫史萊姆並凝結 `dream_bubble`）與 `/mcslime weather <clear|pollen|storm|aurora|status>` 指令，並加入 Slimepedia 圖鑑。
- **長期架構重構（P4 進度）**：
  - [x] 建立統一雙端分派橋接 `McSlimeClientBridge`，收斂散落於 `BaseSlimeEntity` / `GordoSlimeEntity` / `VacpackItem` 的靜態 Client callback。
  - [x] 新增 150 隻史萊姆 × 100 ticks 圍欄物理效能基準測試（`M4EndgameAndWeatherTest`）。
  - [ ] *（後續持續重構）* 將巨型渲染／實體類別（`SlimeTraitMeshes`、`BaseSlimeEntity`、`CorralZoneRenderer`）單檔行數進一步拆分至 < 800 行。
- **M4 驗收結果**：`runData`、`test`（40/40）、`build`、`runGameTestServer`（24/24）全數綠燈。

---

## 五、文件治理索引（避免版本分歧）

| 文件 | 角色 | 維護狀態 |
| :--- | :--- | :--- |
| [MC_26_3_NEOFORGE_MODDING_HANDBOOK.md](MC_26_3_NEOFORGE_MODDING_HANDBOOK.md) | 通用不過時 MC 26.3 NeoForge 技術、建模與色彩總指南 | 🟢 權威最新 |
| [PROJECT_AUDIT_AND_ROADMAP.md](PROJECT_AUDIT_AND_ROADMAP.md) | **本文件**：專案診斷、可行方案與 M1–M4 未來待辦 SSOT | 🟢 權威最新 |
| [SLIME_COMPENDIUM.md](SLIME_COMPENDIUM.md) | 28 種史萊姆物種設定百科 | 🟢 參考基準 |
| [EXPANSION_HANDBOOK.md](EXPANSION_HANDBOOK.md) | 新增史萊姆／物件之標準操作步驟（SOP） | 🟢 參考基準 |
| [WIKI_GAP_REPORT.md](wiki_audit_v2/WIKI_GAP_REPORT.md) / [PARTNER_TODO.md](collab/PARTNER_TODO.md) | 歷史細節稽核與細部進度紀錄 | 🟡 細節附錄（總規劃以本文件為準） |
| [MOD_DESIGN_BLUEPRINT.md](MOD_DESIGN_BLUEPRINT.md) | Phase 1 初期構想藍圖 | ⚪ 已歸檔（僅供歷史參考） |
