# SR2 Phase 1 勘查報告（路線 A 前置）

2026-12-08，main checkout，未 commit。附件都在 [`docs/sr2_recon/`](sr2_recon/)。

**一句話結論**
- **Powderfall 卡死**：受控實測沒有重現。
  - 晝夜各切換一次，伺服器每 tick 最差 47 ms，客戶端沒有任何超過 0.7 秒的停頓。
  - 先前我回報「Powderfall 跑一半卡住」，log 顯示其實是遊戲**還沒進世界**就卡在建立視窗，和 Powderfall 無關。
  - 仍有兩個可能造成短暫卡頓的地方，§1 提出預防性修法。
- **第 4–6 章**：程式碼都在，也都接上事件，各有一個 GameTest。實際結果見 §2。
- **SR2 原始貼圖不能直接抽色**：地形貼圖多半是遮罩、灰階或通道打包，顏色由 shader 在遊戲裡上色（例如岩壁貼圖本身是淡紫色）。所以實際色票改從 Walkthrough 影格取，貼圖只當紋理參考。
- **目前地表**：拍攝點的地表方塊中，原版方塊佔比如下：
  - Powderfall 山頂 98%（雪磚）
  - Ember 火山 96%（凝灰岩、黑石）
  - Rainbow 海岸 89%（石頭、安山岩、花崗岩、煤礦）
  - Powderfall 綠洲 91%（草方塊）

  這證實了使用者說的「原版積木感」。

---

## 1. Powderfall Bluffs 卡死排查（P0）

### 1.1 做了什麼
- **翻 log**：翻遍今天 59 份 log，Powderfall 期間沒有任何「Can't keep up」或崩潰。
  - 有 3 份 log（12:56、14:37、15:29）停在 `Using graphics device` 之後，正是我先前說「跑到一半卡住」的那幾次。
  - 那幾次遊戲根本沒進世界，卡在建立視窗。原因可能是螢幕鎖定或休眠時 LWJGL 建立視窗阻塞，也可能和這台機器的 TLS 攔截導致 Minecraft 服務探測一直重試有關。
  - **這不是 Powderfall 地形造成的。**
- **離線生成基準**：在 seed 1234 下，量測各區每個區塊的地形工具組生成時間（中位數／p95／最大）：

  | 區 | 區塊數 | 中位 | p95 | 最大 |
  |:--|--:|--:|--:|--:|
  | Rainbow | 226 | 4.4 ms | 12.2 | 18.7 |
  | Ember | 1227 | 7.7 ms | 12.8 | 22.8 |
  | Starlight | 1028 | 6.7 ms | 10.4 | 16.1 |
  | Powderfall | 413 | 7.5 ms | 13.0 | 22.1 |
  | Powderfall 山頂＋極光橋周邊 | 289 | 7.7 ms | 12.6 | 21.2 |

  Powderfall 沒有比其他區重。
- **遊戲內實測**：拍攝階段 `archipelago_terrain`，從第 8 個點開始，涵蓋綠洲、山頂和極光橋。
  - 加了卡頓記錄器 `logHitches`，記錄客戶端 tick 間隔超過 700 ms 的情況，以及每 100 tick 的伺服器平均和最差 tick 時間。
  - 山頂 `/time set 18000` → `6000` 的晝夜切換期間：平均 4.3–4.8 ms／tick，最差 13–21 ms。
  - 整趟（綠洲 → 山頂 → Rainbow → Ember）最差單一 tick 是 **779 ms**，發生在剛傳送到 Powderfall 那一刻，也就是一次大量生成新區塊的時候。
  - 客戶端停頓（超過 0.7 s）：**0 次**；「Can't keep up」：**0 次**。log 在 [`powderfall_run.log`](sr2_recon/powderfall_run.log)。
- **極光橋**：南橋共有 1041 個方塊，接上山頂。
  - 橋面高度 112，山頂邊緣地面 110，橋頭最後 16 格平台落在山頂上。
  - 先前「橋尾比山頂低 2–6 格」的問題確認已修好。
  - 對照圖：[`powderfall_bridge_day_night.jpg`](sr2_recon/powderfall_bridge_day_night.jpg)，白天、夜晚的橋看起來幾乎一樣，視覺差異太弱。

### 1.2 可能的卡頓來源與預防修法（M1 第一步）
| # | 來源 | 證據 | 修法 |
|:--|:--|:--|:--|
| A | **第一次抵達時大量生成區塊**：Powderfall 離出生點最遠（z −1200 ~ −2200），傳送或第一次跑到那裡時會一口氣生成數百個新區塊。每個區塊的工具組約 7.5 ms，還要加上冰川地標（`GlacialIceSpireFeature`：每個巨岩約 300 欄，每欄 `anchorColumn` 往下補 40 格），以及雪和冰的光照計算。 | 實測傳送瞬間單一 tick 779 ms；在比這台慢的電腦或存檔讀取時，會變成好幾秒的「卡死」 | 冰川地標改由工具組直接雕出（路線 A 本來就要拿掉生硬冰柱），刪掉往下補 40 格；跨島改走傳送門時，在目標點周圍預載 3×3 區塊 |
| B | **極光橋晝夜切換**：每個橋方塊各自 random tick，翻轉 `SOLID` 狀態，亮度同時在 11 和 2 之間切換。每翻一次就會觸發一次光照更新和一次區塊重新建網格（1041 個方塊分散在約 40 個 section）。 | 這次 `/time set` 後沒有觀察到卡頓（random tick 是分散的）；但用睡覺或指令快轉時間時，所有 section 會在幾分鐘內持續重建網格 | 碰撞判定已經直接看時間（`isSolidNow`），所以拿掉亮度切換，固定亮度 7；外觀改用客戶端依時間計算的半透明 tint，方塊狀態完全不再改變，等於零更新 |
| C | **在客戶端建立視窗時卡住**（先前被誤認成 Powderfall） | 3 份 log 停在 GL 初始化 | 拍攝前先確認螢幕沒有鎖定；不需要改程式 |

> 使用者自己遊玩時遇到的「卡死」場景，如果有更多細節（白天或晚上、生存或創造、是不是剛傳送過去、卡幾秒還是要強制關閉），可以直接對應到 A 或 B，或排除兩者。

---

## 2. main 既有系統體檢（規格書第 3.7、4、5、6 章）

### 2.1 第 4–6 章功能狀態
- **檢查方式**：
  - 程式碼對照：類別存在、事件有接上。
  - 跑 `runGameTestServer`：36 個測試裡 35 個通過，唯一失敗的見下表最後一列。
  - 新增拍攝階段 `labyrinth_dim`：實際進入迷宮維度的 6 個子區。

| 規格項目 | main 實作 | 狀態 | 證據與缺口 |
|:--|:--|:--|:--|
| 4. 跨區進度存檔 `SR2ProgressionSavedData` | `progression/ProgressionSavedData`（unlockedFlags／anchorPositions／gateConditions／干擾狀態／labyrinthStabilized）＋`LinkNodeManager`＋登入時同步 `SyncProgressionPayload` | **可用，但有一條沒接上** | GameTest `progression_gordo_link`、`waterfall_statue_gate` 通過。**`LinkNodeManager.registerAnchor` 整個專案沒有任何呼叫點**：anchorPositions 永遠是空的，所以傳送門一律用 NBT 裡寫死的備用座標，例如 Rainbow→Ember 傳到 (−728, 82, −376)。這些座標目前落在結構框內，但結構高度會跟著地形浮動，改地形後可能傳進牆裡或半空中 |
| `customTeleporterPairs`（自製配對傳送門） | 沒有；另外有 `TeleporterBlock`＋`TeleporterSavedData`，精煉爐配方 `teleporter`×2 | 部分有 | 可以直接擴充成「色系配對」 |
| 8 組固定雙向傳送門（2.2） | `StoryPortalBlock` 只放在結構裡：Rainbow↔Ember、Rainbow↔Starlight、Ember↔Powderfall，加上 2 組迷宮入口 | **未完成** | 3 組島對島＋2 組迷宮，不是 8 組；踩上去**立刻**傳送，冷卻 2 秒（規格要「站著不動一段時間才觸發＋3 秒冷卻」） |
| 出生台地、進程信標、海霧結界（1.3、1.4、2.4） | 沒有；中央是 `conservatory_hub` | **未做** | 屬於 Phase 2／M1 |
| 5.1 迷宮維度＋6 個子區 | `LabyrinthDimension`、`LabyrinthChunkGenerator`、`LabyrinthBiomeSource`、dimension／dimension_type JSON | **可用，但內容只是佔位** | 實測（[`labyrinth_dim_sheet.jpg`](sr2_recon/labyrinth_dim_sheet.jpg)）：維度可以載入，6 個子區的生態系判定正確，雲海和每個子區的霧色都有出現。**但地形只是每個區塊一塊相同的 16×16 浮空小平台，加上沿座標軸的細走道**；外圍 4 個子區取樣到的方塊組成完全相同，都是 stone 68／dark 64／void_crack 8／gilded 4。沒有大廳、沒有 30–60 格挑高、沒有子區特色。另外 prismacore 和 impossible sky 的 `MOTION_BLOCKING` 高度圖是空的 |
| 5.2-1 投影儀光束 | `RadiantProjectorBlock`、`mechanic/beam/RadiantBeamNetwork`、`LightOrbBlock(Entity)`、`client/dimension/RadiantBeamRenderer` | **可用** | GameTest `radiant_beam_reflection_unlock` 通過；客戶端的渲染器有在 `McSlimeClient` 註冊 |
| 5.2-2 稜鏡干擾排程 | `mechanic/disruption/PrismaDisruptionManager`（在伺服器 tick 執行，受傷時彈出不穩定結晶）、`unstable_expire_tick` 資料元件、`StabilizingGateBlock` | **可用** | GameTest `disruption_unstable_bucket_and_gate` 通過 |
| 5.2-3 消融器、波紋牆、五共鳴器、淨化戰 | `NullifierItem`、`UnstableWallBlock`、`HarmonizerBlock`、`EnergyConduitBlock`、`TarrGrowthBlock`、`PurificationBattleManager`、`GigiEntity` | **可用** | GameTest `gigi_nullifier_bfs_wall`、`five_harmonizers_purification_battle` 通過；但維度裡沒有任何地方真的擺放這些機關 |
| 5.2-4 暗影史萊姆、焦油上限 | `ShadowProjectileHandler`、`ShadowSundialDoorBlock`、`mechanic/safety/TarrCapManager`（有接上 `EntityJoinLevelEvent` 和 tick） | **可用** | GameTest `shadow_projectile_and_sundial_door`、`tarr_cap_and_90s_despawn` 通過 |
| 6.1 `SyncDisruptionPayload` | 登入時同步、換維度時同步或清空、排程切換時廣播 | **可用** | `McSlimeEvents` 第 46–47 行、第 102–107 行 |
| 6.2 大氣混色、霧、雲海渲染 | `client/dimension/LabyrinthAtmosphereState`、`LabyrinthSkyAndFogRenderer`（霧色、霧距、自訂幾何） | **可用** | 實測截圖有白色雲海和每個子區的霧色；彩虹天帶要在干擾期間才看得到，這次沒有觸發 |
| 6.3 雲海跌落回溯 | `mechanic/safety/CloudSeaSafetyHandler`＋`SafeAnchorAttachment`（在玩家 tick 執行） | **可用** | GameTest `cloud_sea_rescue_and_fallback` 通過 |
| （額外）`biomes_registered` | — | **測試過時** | 唯一失敗的 GameTest。群島改版時刻意移除了 TerraBlender 區域的註冊（`McSlimeMod` 有註解說明），測試需要改成檢查 `ArchipelagoTopology` |
| （額外）JUnit | — | 已知失敗 1 個 | `M5...allElevenStoryStructureNbtsExistWithAirCarvingAndStoryLinks`（`conservatory_hub` 的 NBT 沒有明確的 air），原本就有的問題 |

**結論**：第 4–6 章的機關邏輯都能用，GameTest 也都通過。真正的缺口有三個：
- **迷宮維度的地形是佔位**：只有平台格子，機關也沒有擺進去，這是 M4 的主體。
- **錨點註冊沒接上**：會影響傳送門和進程信標。
- **固定傳送門只有 3＋2 組**：觸發方式也和規格不同。

### 2.2 11 個故事結構有沒有被地形埋住（遊戲內實測）
- **檢查方式**：新增拍攝階段 `story_anchors`，對每個結構記錄以下指標，並從高處和平視各拍一張，對照圖見 [`story_anchors_sheet.jpg`](sr2_recon/story_anchors_sheet.jpg)：
  - 結構框內空氣的比例
  - 地面高出結構框頂的欄數比例（「被地形蓋過」）
  - 從框外灌入空氣碰不到的封閉空氣（`sealedAir`）

| # | 結構 | 框（x,y,z） | 框內空氣 | 地面蓋過框頂 | 封閉空氣 | 畫面判讀 |
|--:|:--|:--|--:|--:|--:|:--|
| 1 | conservatory_hub | (−35,59,−35)…(12,94,12) | 58% | 0% | 0% | 正常（新規格要拆掉，改成留空台地） |
| 2 | rf_pink_geyser_ledge | (−250,58,−218)… | 53% | 0% | 0% | 白色方塊拱門頂著泥土草皮，像原版建築 |
| 3 | rf_cotton_cave | (197,56,197)… | 45% | 0% | 4% | **地表上露出一塊平的灰色石蓋**（洞頂），非常突兀 |
| 4 | rf_phosphor_rift | (−282,54,230)… | 51% | 0% | 0% | **沙灘上露出一個白色方塊** |
| 5 | ev_rock_cavern | (−763,66,−411)… | 36% | 6% | 0% | 天窗被周圍的岩階包住，入口看得到 |
| 6 | ev_batty_lava_cave | (−1339,68,−844)… | 36% | 2% | 5% | 火山灰色環形階地中央的柱塔；5% 封閉空氣是內部熔岩層的小房間 |
| 7 | ev_waterfall_vault | (−1036,73,−1228)… | 44% | 3% | 0% | **青綠草原上露出米白色方塊**；附近沒有瀑布水幕（規格要求「瀑布後密室」） |
| 8 | ev_labyrinth_gate | (−1821,93,−716)… | 64% | 0% | 0% | 熔岩斑點地上的黑色方柱，入口可見 |
| 9 | ss_gordo_caves | (916,57,852)… | 43% | **10%** | 0% | 洞口在樹林裡，地面最多蓋過框頂 10%，但沒有封住 |
| 10 | ss_labyrinth_rift | (1524,65,1539)… | 58% | 0% | 0% | 紫色水晶柱、巨牆裂縫可見 |
| 11 | pb_saber_return | (−29,97,−1757)… | 48% | 3% | 0% | 山頂冰屋群，極光橋可到 |

**結論**
- 沒有任何結構被埋住，封閉空氣最多 5%，而且都是設計上的內部房間。
- **真正的問題是「露出地表的方盒」**：3、4、7 號（`bury`／`start_height −4~−6` 的洞穴類）的頂蓋直接露在地表。路線 A 要用圓岩殼把它們包起來（M1 處理 3、4 號，M2 處理 7 號）。
- **瀑布密室**：沒有瀑布水幕，屬於 M2 的工作。

### 2.3 迷宮維度實測
見上表 5.1 那一列，以及 [`labyrinth_dim_sheet.jpg`](sr2_recon/labyrinth_dim_sheet.jpg)。

## 3. `sr2_resource/` 與 Walkthrough 逆向勘查

### 3.1 資源概況
- **`sr2_resource/` 總量**：17 GB，包含：
  - glb 模型 12,759 個
  - png 6,078 張
  - ogg 6,595 個
  - json 5,585 個
- **地形和植被模型**放在 `Assets/Environment/Prefab/{Fields, Magma, Ice, Overgrown, Caves, Labyrinth, Ruins}` 和 `Assets/Mesh`。
- **地形貼圖**放在 `Assets/Texture2D/env*`，命名對照：
  - Fields = Rainbow Fields
  - Gorge／Magma = Ember Valley
  - Strand／Reef = Starlight Strand
  - Bluffs／Ice = Powderfall
  - Laby = Grey Labyrinth
- **重要發現**：`env*` 地形貼圖大多不是最終顏色。
  - 例如 `envDarkRockWall01` 是單色淡紫 `#7A7CBE`，`envIceRock03_soft` 是單色藍 `#4A8FD5`，`envSandFine01_dpt` 是灰階高度圖。
  - SR2 的岩石和地面靠 shader 的漸層（`*_gradient`／`*_ramp`）和頂點色上色。
  - 所以**貼圖只能當紋理和筆觸參考，色票要從遊戲畫面取**。
  - 草貼圖（`envFieldsGrass_*`）和 `envIceGrass_Red`、`envLabyBrick*` 是可以直接用的實際色。
- **抽樣結果**：
  - 原始貼圖抽樣（低／中／高明度三階＋k-means 主色）：[`palettes.json`](sr2_recon/palettes.json)、[`palettes.png`](sr2_recon/palettes.png)
  - Walkthrough 影格抽樣：[`frame_palettes.json`](sr2_recon/frame_palettes.json)、[`frame_palettes.png`](sr2_recon/frame_palettes.png)

### 3.2 Walkthrough 影格（實際畫面色票）
- **抽格方式**：用 `yt-dlp -g` 取得串流網址，再用 `ffmpeg -ss` 只抓單張，**沒有下載整部影片**。
- **抽格位置**：8 個關鍵時間點各抓 3–5 張，扣掉讀取畫面後剩 37 張，單張影格只留在本機的 `docs/sr2_recon/frames/`，沒有放進 repo，總覽是 [`frames_sheet.jpg`](sr2_recon/frames_sheet.jpg)。
- **版權**：圖片版權屬 Monomi Park，只作內部參考，不打包進 mod，和 `docs/art_spec_v7/references` 的做法相同。
- **取樣範圍**：裁掉畫面下方的 HUD 和右側吸塵槍，只取左上 62%×72%。

| 區 | 低 | 中 | 高 | 平均飽和度 | 平均明度 | 畫面觀察 |
|:--|:--|:--|:--|--:|--:|:--|
| Rainbow Fields | `#3462AD` | `#4580C9` | `#85B7EB` | 0.57 | 0.52 | 巨大的圓潤藍紫巨岩；青綠草海蓋滿地面（草叢約佔畫面下半部 60–70%）；遠景藍色薄霧；有粉紫小石 |
| Ember Valley | `#352858` | `#484476` | `#6A637C` | 0.51 | 0.30 | 紫灰色層狀岩板；橘紅色霧；灰燼地面；暗色調 |
| Starlight Strand | `#2C426C` | `#5158AE` | `#938EE2` | 0.52 | 0.40 | 白色堊質圓岩；紅沙；粉色珊瑚；高飽和藍天 |
| 瀑布密室 | `#463662` | `#604C74` | `#818488` | 0.37 | 0.38 | 白色瀑布水幕；紅色珊瑚叢；熔岩光 |
| Powderfall Bluffs | `#331A5F` | `#313FAA` | `#4E63D9` | 0.70 | 0.29 | 藍紫色冰崖（飽和度最高）；紅寶石色冰草；深藍夜色 |
| Grey Labyrinth | `#2E2651` | `#4D496C` | `#796F92` | 0.46 | 0.33 | 紫灰石磚；青銅飾條；巨大挑高 |

> 這些影格偏冷色，因為光照和天空都偏藍（影片裡多為黃昏或夜晚）。做方塊貼圖時要取「中」階的色相，再依 `minecraft-texture-crafter` 的公式提高明度，不能直接拿低階色。可以直接用的貼圖色：
> - Rainbow 草 `#319A94`（青綠）
> - Ember 魔熔草 `#548E65`→`#75925A`
> - Starlight 藍草 `#429AE4`
> - Powderfall 紅冰草 `#D6494A`
> - 迷宮磚 `#837B87`
> - 迷宮青銅 `#705144`
> - 迷宮鋼 `#556A71`
> - 雪的主色 `#9CD4DE`

### 3.3 模型包圍盒（`sr2_resource` glb，已套用節點變換）
腳本：[`scripts/glb_bbox.py`](sr2_recon/scripts/glb_bbox.py)，完整結果在 [`bbox.json`](sr2_recon/bbox.json)。注意這裡量的是**網格本身**的尺寸，場景擺放時可能再縮放，數字代表比例，不一定是實際擺放大小。

| 物件 | SR2 網格 W×H×D (m) | MC 建議 (格) |
|:--|:--|:--|
| Fields 柏樹 FieldsTree01 (`FieldsTree01`) | 3.1 × 10.2 × 2.9 | 高 10–11，寬 3–3 |
| Fields 高柏樹 FieldsTree03 (`FieldsTree03`) | 6.7 × 19.7 × 6.7 | 高 20–22，寬 7–7 |
| Amber 柏樹（裝飾） (`decorAmberCypress`) | 2.7 × 8.9 × 2.5 | 高 9–10，寬 3–3 |
| 高 Amber/Emerald 柏樹 (`decorTallAmberCypress`) | 5.4 × 15.8 × 5.3 | 高 16–17，寬 5–6 |
| 粉紅盆景 Bonsai01 (`fieldsTreeBonsai01`) | 6.4 × 5.6 × 4.8 | 高 6–6，寬 6–7 |
| 盆景 Bonsai02 (`fieldsTreeBonsai02`) | 8.3 × 5.1 × 5.6 | 高 5–6，寬 8–9 |
| Fields 大樹 HeroTree (`fieldsHeroTree01`) | 22.6 × 28.4 × 25.9 | 高 28–31，寬 26–29 |
| 蔚藍紅樹林 (`decorAzureMangrove`) | 5.9 × 9.2 × 6.3 | 高 9–10，寬 6–7 |
| 粉紅紅樹林 (`decorPinkMangrove`) | 6.3 × 10.6 × 6.6 | 高 11–12，寬 7–7 |
| 落雪冰杉 icetree01 (`icetree01`) | 7.7 × 14.4 × 7.5 | 高 14–16，寬 8–8 |
| 落雪細杉 icetree05 (`icetree05`) | 1.5 × 13.5 × 1.7 | 高 13–15，寬 2–2 |
| 極光松（裝飾） (`decorAuroraPine`) | 13.6 × 20.4 × 13.6 | 高 20–22，寬 14–15 |
| 高棕櫚 (`decorTallPalm`) | 9.6 × 19.0 × 12.0 | 高 19–21，寬 12–13 |
| 灌木 FieldsBush01 (`FieldsBush01`) | 6.5 × 4.0 × 5.2 | 高 4–4，寬 6–7 |
| 灌木 YellowBush (`YellowBush`) | 2.9 × 2.3 × 3.0 | 高 3–3 |
| 洞穴菇 (`decoCaveMushroom01`) | 0.3 × 0.7 × 0.3 | 高 1–1 |
| Fields 小岩 Rock01 (`decoFieldsRock01`) | 2.3 × 0.8 × 1.7 | 高 1–1 |
| Fields 圓丘 Hill02 (`areaFieldsHill02`) | 11.4 × 18.2 × 11.4 | 高 18–20，寬 11–13 |
| Fields 平頂丘 HillFlat01 (`areaFieldsHillFlat01`) | 14.6 × 9.1 × 14.6 | 高 9–10，寬 15–16 |
| 懸崖拱 cliffArch02 (`cliffArch02`) | 25.2 × 23.4 × 14.4 | 高 23–26，寬 25–28 |
| 懸崖拱 cliffArch01 (`cliffArch01`) | 39.2 × 13.0 × 17.8 | 高 13–14，寬 39–43 |
| 彎崖 cliffCurved01 (`cliffCurved01`) | 21.4 × 20.0 × 18.5 | 高 20–22，寬 21–24 |
| Gorge 岩峰 Crag01 (`areaCragGorge01`) | 29.4 × 37.4 × 17.6 | 高 37–41，寬 29–32 |
| Gorge 岩峰 Crag03 (`areaCragGorge03`) | 18.2 × 43.5 × 15.8 | 高 44–48，寬 18–20 |
| 熔岩丘 magmaHill01 (`magmaHill01`) | 12.0 × 18.1 × 12.0 | 高 18–20，寬 12–13 |
| 火山 gorgeVolcano01 (`gorgeVolcano01`) | 222.9 × 282.4 × 227.1 | 高 282–311，寬 227–250 |
| 冰崖 iceCliff01 (`iceCliff01`) | 29.3 × 41.4 × 42.7 | 高 41–46，寬 43–47 |
| 洞穴石柱 cavePillar01 (`cavePillar01`) | 8.6 × 14.9 × 8.2 | 高 15–16，寬 9–9 |
| 珊瑚拱 archReef01 (`archReef01`) | 16.9 × 17.7 × 5.3 | 高 18–19，寬 17–19 |
| 迷宮柱 labyPillar01 (`labyPillar01`) | 2.6 × 11.3 × 2.6 | 高 11–12，寬 3–3 |
| 迷宮拱塊 Arch_A_01 (`labyBlock_Arch_A_01`) | 24.0 × 6.0 × 24.0 | 高 6–7，寬 24–26 |
| 迷宮 Arch16m (`Arch16m`) | 16.0 × 16.0 × 2.0 | 高 16–18，寬 16–18 |
| Strand 全區 Proxy (`ProxyZone_Strand`) | 715.5 × 231.5 × 851.3 | 水平 ×0.65–0.75 → 465–537 × 553–638，高 ×1.0 → 232 |
| Bluffs 全區 Proxy (`ProxyZone_Bluffs`) | 1041.0 × 381.1 × 1844.1 | 水平 ×0.65–0.75 → 677–781 × 1199–1383，高 ×1.0 → 381 |

**對照第三章規範**
- **柏樹**：SR2 柏樹網格高 8.9–10.2 m（高版 15.8–19.7 m）→ 規範寫 7–11 格，與一般柏樹相符；高版另設「地標柏樹」14–20 格。
- **粉紅盆景**：網格高 5.1–5.6 m、寬 5–8 m → 規範寫 5–8 格高、5–7 格寬，相符。
- **紅樹林**：網格（裝飾版）9–11 m，比規範的 12–18 格小；野生的應該更大，維持規範，裝飾版只代表比例（高:寬 ≈ 1.6）。
- **Powderfall 冰杉**：網格 13.5–14.4 m → 規範寫 14–22 格，取下緣 14–16，地標 20–22。
- **Fields 小丘**（`areaFieldsHill02`）：11×18×11 m，是「麵包狀圓岩」的原型，高寬比約 1.6。平頂丘 `HillFlat01` 是 14.6×9×14.6，可疊成台地。
- **懸崖拱**：`cliffArch01` 39×13×18 m、`cliffArch02` 25×23×14 m；Gorge 岩峰 18–29 寬 × 37–44 高。
- **巨構尺寸**：
  - 迷宮拱塊 24×6×24、柱 2–3 寬 × 10–11 高。
  - 火山 223×282×227 m，大約等於 Ember 西側整片火山。
- **整區尺寸**：
  - Strand 的區域 proxy 是 715×851 m，壓縮 0.65–0.75 後約 465–640 格。
  - Bluffs 的 proxy 是 1041×1844 m，含遠景。
  - 兩者都比規範的「320–520 格核心探索區」大，代表 SR2 一個區本身就有 2–3 個核心探索區。

## 4. 受保護檔案清單（路線 A 不碰）

路徑都以 `src/main/` 開頭。地形工作只會動 `world/terrain/`、`world/archipelago/`、生態系 JSON、地表／植被方塊和它們的貼圖，以及新增的傳送門、信標和海霧檔案；下表的檔案一律不碰。

| 類別 | 🔴 不可修改 |
|:--|:--|
| 史萊姆模型 | `java/.../client/render/{SlimeBodyMesh, SlimeBodyRenderer, SlimeFace, SlimeTraitMeshes, SlimeSkillVisuals, CubeSlimeRenderState}.java`、`java/.../entity/slime/*.java`（Base／Gordo／Largo／Tarr／SlimeAbilities／SlimeHopMoveControl）、`assets/mcslime/textures/entity/slime*`、`docs/art_spec_v7/slime_tex` |
| 史萊姆音效 | `assets/mcslime/sounds/{slime, tarr, vac, ranch, toy, ui, world, player, chicken}/`（共 737 個檔案）、`assets/mcslime/sounds.json` 裡既有的條目、`java/.../registry/McSlimeSounds.java` 裡既有的條目 |
| Corral | `java/.../ranch/{CorralDevices, CorralZoneSavedData, RanchZoneTier}.java`、`client/render/CorralZone*.java`、`item/RanchZoningToolItem.java`、`corral_post*` 貼圖 |
| UI | `java/.../client/screen/*`（RanchMenu／Refinery／Slimepedia／EmeraldPouch／CreamButton）、`client/McSlimeHudOverlay.java`、`textures/gui/**` |
| Slimepedia | `java/.../slimepedia/SlimepediaEntryCatalog.java`、`item/SlimepediaItem.java`、`client/screen/SlimepediaScreen.java` |
| 雞 | `java/.../entity/chicken/{SRChickenEntity, SRChickenBreed}.java`、`client/render/SRChickenRenderer.java`、`textures/entity/chicken*`、`*_hen_*`／`*_chick_*` 生怪蛋模型 |
| 販賣部 | `block/{MarketLinkBlock, PlortMarketBoardBlock, PlortMarketDisplayBlockEntity}.java`、`client/render/PlortMarketDisplayRenderer.java`、`economy/{PlortMarketCalculator, PlortMarketSavedData}.java`、`world/VillagePlortStallBuilder.java`、`plort_market_*` 資源 |

**🟡 精煉爐只增不改**
- **不能動的部分**：`economy/RefineryRecipeRegistry.java` 的 `RECIPES` 是不可變的 `List.of(...)`（第 60 行），已經有 `teleporter`（第 94 行，Linked Teleporter ×2）和 `nullifier`（第 203 行）。
  - 精煉爐相關程式：`RefineryBlock`／`RefineryBlockEntity`／`RefineryPartBlock`／`RefineryLinkBlock`／`RefinerySavedData`／`RefineryScreen`。
- **擴充介面**：在同一個檔案新增 `private static final List<RefineryRecipe> SR2_EXPLORATION = List.of(...)`，讓 `getAll()` 回傳兩份清單接起來的結果，`byId` 也一起搜尋新的清單。
  - 既有的 `RECIPES` 條目、順序和數值一字不改。
  - 預計新增：彩虹海霧結界的開關器、自製傳送門（色系配對）、穩定門、輻射投影儀。
- **注意**：`RECIPES` 已經有可配對的 `teleporter`，自製傳送門要先看它能不能直接沿用，避免重複。

**另外一條協作規則**（[`COORDINATION.md`](collab/COORDINATION.md)）
- 共用檔案只能用 Edit 增加條目：`lang`、註冊類別、`StageCaptureHelper`、`McSlimeEvents`、`sounds.json`。
- 跑 gradle 前要先拿 `docs/collab/locks/game.lock`。
- 模型材質 session 已經把「地表與植被方塊」移交給地形這邊（[`handover_terrain_textures.md`](collab/handover_terrain_textures.md)）。他們已經重畫了 27 張地表貼圖，路線 A 的新貼圖會在那個基礎上改。

---

## 5. 現況和第三章比例尺的差距（實測）

### 5.1 宏觀：島嶼面積與間距
- **量測方式**：離線取樣 `ArchipelagoTopology`，每 8 格取一點，只算海面以上的陸地。

| 島 | 陸地範圍（x×z） | 面積等效直徑 | 最高地表 y／平均 y | 對照「單一核心探索區 320–520 格」 |
|:--|:--|--:|:--|:--|
| Rainbow Fields | 808 × 792 | 800 | 76／70 | 約等於 2 個核心區；**整島最高點只比海面高 14 格，起伏太小** |
| Ember Valley | 1672 × 2312 | 1890 | 114／89 | 約 4–5 個核心區，要分成東溪谷、北瀑布、西火山、迷宮門 4 塊來排密度 |
| Starlight Strand | 1704 × 1968 | 1741 | 90／76 | 約 4 個核心區（北金崖、藍西、粉東、南巨牆） |
| Powderfall Bluffs | 992 × 944 | 1064 | 126／106 | 約 2 個核心區（綠洲、冰川） |

| 相鄰兩島 | 最近海面距離 | 規格 140–180 |
|:--|--:|:--|
| Rainbow ↔ Ember | 208 | 寬了 28 |
| Rainbow ↔ Starlight | 193 | 寬了 13 |
| Ember ↔ Powderfall | 176 | ✓ |

- **不需要大搬家**：維持 main 的 11 個結構座標，只要把 Rainbow 的海岸往外推 20–30 格就能達標。

### 5.2 微觀：通道與洞穴（故事結構 NBT 實際尺寸）
| 結構 | NBT 尺寸 | 內室（寬×高） | 入口隧道（寬×高） | 規格 |
|:--|:--|:--|:--|:--|
| rf_cotton_cave | 16×10×16 | 12×7 | 4×5 | 小型劇情洞：通道 5–7 寬、淨高 5–9 → **入口太窄** |
| rf_phosphor_rift | 15×10×15 | 11×7 | 3×4 | → **太窄、太矮** |
| ev_rock_cavern | 16×12×16 | 12×8＋天窗 6×6 | 4×5 | 大型洞窟：18–35 寬、16–28 高 → **只有規格的一半以下** |
| ev_batty_lava_cave | 16×11×16 | 12×8 | 4×5 | 同上 → **太小** |
| ev_waterfall_vault | 18×12×18 | 14×8 | 4×6 | 小型劇情洞 ✓高度，入口偏窄；**沒有瀑布水幕** |
| ss_gordo_caves | 20×11×20 | 16×7 | 4×5 | 入口偏窄 |
| 迷宮門類（gate／rift／saber） | 18×12×18 | 開放式 | 4×6 | 走廊寬 6–10、挑高 10–18 → **太窄、太矮** |

- **結論**：故事結構全部要依比例尺放大重做，大約是現在的 1.5–2.5 倍。目前的 NBT 是 `StoryStructureBuilder` 用程式生成的，放大不難；但要注意 `M5` 測試要求 NBT 裡要有明確的 air。

### 5.3 中觀：地表方塊與植被（實測截圖＋地表方塊統計）
- **直角感**：
  - Powderfall 山頂側面是規則的斜紋台階（見 `powderfall_bridge_day_night.jpg`）。
  - Ember 火山是灰色同心圓階地。
  - Ember 北部、Rainbow 的拱門是白色方塊堆。
  - 這些都和 SR2「圓潤巨岩」相反。
- **原版方塊外露**：同 §0 的統計；Rainbow 海岸露出 `stone`／`andesite`／`granite`／`coal_ore`。
- **Rainbow 草的顏色**：目前是高飽和的洋紅、紫、橘；SR2 是**青綠草海**（`#319A94`），只在局部帶彩虹色。這是使用者覺得「不像」的最大原因之一。
- **植被分布**：目前是均勻撒點的小樹和花，沒有「岩腳成簇」「圓岩頂上長柏樹」的層次。

---

## 6. 進 Phase 2 之前需要你決定的事
1. **Powderfall 卡死的實際情境**：你當時是白天還是晚上？是剛傳送過去嗎？卡幾秒，還是要強制關閉？
   - 如果是「剛到 Powderfall 時卡好幾秒」，就是 §1.2 的 A；如果是「晚上或用 `/time` 時卡」，就是 B。
   - A、B 的預防修法我都會放進 M1。
2. **Rainbow 草的顏色方向**：
   - 選項一：照 SR2，以青綠草海為主，彩虹色只出現在局部波帶。
   - 選項二：保留現在的洋紅彩虹草，只降低飽和度。
3. **故事結構放大的幅度**：依第三章，小洞 ×1.5、大洞 ×2–2.5。放大後 11 個結構的框會變大，周圍 44–100 格的地形淡化區也要跟著放大。
4. **迷宮維度**：現在是佔位的平台格子，M4 會整個重寫生成器（`LabyrinthChunkGenerator`）。機關的方塊和邏輯都已經能用，可以直接擺進去。

---

## 附錄：這次新增或修改了什麼（全部未 commit）
- **`src/devClient/.../StageCaptureHelper.java`**：只新增了以下內容（照 COORDINATION 規則）：
  - `logHitches()`：卡頓記錄器，掛在 `archipelago_terrain`、`story_anchors`、`labyrinth_dim` 三個階段。
  - 拍攝階段 `story_anchors`、`labyrinth_dim`。
- **`docs/sr2_recon/`**：
  - 色票：`palettes.json`／`.png`、`frame_palettes.json`／`.png`
  - 模型尺寸：`bbox.json`
  - 影格：`frames/`（37 張）、`frames_sheet.jpg`
  - 實測對照圖：`story_anchors_sheet.jpg`、`labyrinth_dim_sheet.jpg`、`powderfall_bridge_day_night.jpg`
  - 實測 log：`powderfall_run.log`
  - 腳本：`scripts/glb_bbox.py`、`scripts/palette.py`
- **用過就刪的臨時測試**：生成基準 `ZoneGenBench`、島嶼量測 `ZoneExtent`，都放在 `src/test/.../world/archipelago/`，跑完已刪掉。
- **遊戲鎖**：照 `docs/collab/locks/game.lock` 的規則拿鎖、還鎖。第一次的生成基準是在我讀到鎖規則之前跑的，當時沒有拿鎖。
