# Rainbow Island 動態地形 × SR2 環境手感 × Grey Labyrinth 獨立維度 — 設計提案 v2

> 目標：每個種子的地形與各區位置都不一樣（Minecraft 自由度），但玩家一走進某一區，
> 從**地形的形狀、顏色、天空霧氣、植被、粒子與聲音**就認得出「這是我在史萊姆牧場 2 走過的那種地方」；
> 可以用噴射背包滑翔或傳送台照流程進入各區，最後進入獨立維度 **Grey Labyrinth**。
>
> **v2 變更**：取消固定方位表。各區誰在東西南北都不重要，位置完全交給種子。
> 辨識度改由「地形塑造＋環境特色」負責，這也是本文件的主體（第 2、3 節）。

參考來源：
- 實機通關影片 *Slime Rancher 2 – Full Game Walkthrough (No Commentary) – 100% – Part 1/2*（https://youtu.be/RPOdy1XP2WI）。
  逐區截圖接圖：`docs/art_spec_v7/references/worldgen_walkthrough/`
  （`00~07`：各區入口與流程；`10~15`：各區地形與環境特寫）。
- 本機 wiki 匯出：`docs/reference/slime_rancher_wiki/Locations/*`。

---

## 1. 設計原則

| 由種子決定（Minecraft 自由度） | 必須保留（SR2 辨識度） |
|---|---|
| 各區在哪、彼此距離、島的輪廓與大小 | 每區的**地形語彙**：輪廓線條、起伏尺度、特殊地貌 |
| 地標在區內的位置與朝向、變體 | 每區的**環境**：調色盤、天空／霧、光線、天氣、粒子、聲音 |
| 島嶼數量、海峽形狀 | 每區的**植被輪廓**：一眼能認的樹形、草叢 |
| GL 內各分區的排列 | **流程**：哪一區解鎖哪一區（只有連接關係，沒有方向） |

### 1.1 SR2 視覺的共同規則（全島都要遵守）

從所有截圖歸納出的「SR2 感」，比任何單一地標都重要：

1. **一切都是圓的**：岩石是圓滑的鵝卵石／鏡片狀板岩，邊緣有大倒角，幾乎沒有尖銳碎裂面。
   → Minecraft 裡要用**大尺度平滑形狀**（半徑 ≥ 6 格的橢球、膠囊、超橢圓板）去體素化，
   **禁用高頻噪聲**（原版山地那種鋸齒感一出現就不像 SR2）。
2. **大塊面、少細節**：一塊岩面就是一個顏色＋一兩條層線，不像原版石頭有大量雜點。
   → 方塊貼圖走「結構主色＋微紋理」路線，地表規則用大片同色帶。
3. **低飽和底色＋高飽和點綴**：岩石與地面偏粉彩低飽和，植物、礦點、史萊姆才是高飽和。
4. **空氣有顏色**：每一區都有很重的有色霧（RF 淡藍、EV 橘紅、SS 粉／藍、PB 紫藍、GL 薰衣草），
   遠景會被霧染成區域主色。這是「一眼認區」最有效、成本最低的手段。
5. **地形分層像蛋糕**：懸崖常是 2–4 層水平台階，每層頂上有草皮，邊緣圓滑外凸。

---

## 2. 各區地形與環境拆解（地形工具包）

每區拆成四層：**巨觀地形**（density function）／**中觀地貌**（自訂 Feature）／
**微觀裝飾**（植被、礦點）／**環境**（biome attributes＋客戶端效果）。

### 2.1 Rainbow Fields（樞紐草原）— 參考 `00`、`10`、`11`

| 層 | 內容 | 截圖觀察 |
|---|---|---|
| 巨觀 | 平緩起伏的草原，被**圓頂岩山**（饅頭／香菇狀圓丘，30–50 格高）包圍；邊緣是 2–3 層的階梯懸崖直接落入海 | 0:08:40 遠景一整排圓頂山 |
| 中觀 | ① **鏡片狀岩板**：扁平、邊緣圓滑外凸的大石板疊成台地，頂上長草 ② **天然石拱**跨過水面 ③ 巨大圓滑**鵝卵石** ④ 懸崖垂藤 | 0:22:40、2:39:10 石拱；0:08:40 鏡片台地 |
| 微觀 | 水滴形／火焰形高瘦樹（青綠色）、大簇波浪狀長草、野花、史萊姆雕像、Jellystone 礦點 | 0:05:00、0:08:40 |
| 環境 | 岩石淡藍／薰衣草；草地**彩虹變色**（隨時間緩慢循環色相）；霧 `#C8EEFF` 系淡藍；夜晚整片變深藍；陽光暖、陰影偏藍紫 | 2:52:10 夜景 |

### 2.2 Ember Valley（火山谷）— 參考 `01`、`11`、`12`

| 層 | 內容 | 截圖觀察 |
|---|---|---|
| 巨觀 | 深峽谷＋台地；地表下有**巨大洞窟層**（主要遊玩空間之一）；面海一側有大瀑布懸崖 | 0:26:40、0:31:40 洞窟 |
| 中觀 | ① **深紫色巨型圓石堆**（現有 `ember_boulder_stack`）② **熔岩裂紋地面**：深紫玄武岩板之間發橘光的裂縫網（最有辨識度！）③ 洞內熔岩河 ④ 藍色水晶簇 ⑤ 骨骸化石 ⑥ 間歇泉 | 0:34:10、2:41:40 裂紋地；4:36:40 水晶 |
| 微觀 | 琥珀／橘色草、紅色珊瑚狀灌木、橘色柏樹（現有 `ember_cypress`）、Primordy Oil 礦點 | 0:23:15 |
| 環境 | 整區**紅橘色霧**、天空偏粉橘；**火山灰雨**天氣（2:41:40 畫面中斜斜落下的灰）；餘燼粒子；洞內深紫＋熔岩自發光；低頻隆隆環境音 | 2:41:40 |

### 2.3 Starlight Strand（雙色濕地）— 參考 `02`、`03`、`12`、`13`

| 層 | 內容 | 截圖觀察 |
|---|---|---|
| 巨觀 | **被海切碎的蜿蜒地形**：低窪沼澤（水位貼地表、到處是淺水塘）＋拔起的高懸崖島，落差很大 | 1:06:40 沼澤俯視 |
| 中觀 | ① **雙色分界**：一條穿過整區的線，兩側分別是 Sunset（粉紅／洋紅）與 Sunrise（藍）② **Midday Tree**：巨大彎曲樹幹＋珊瑚／鹿角狀枝條＋扇形樹冠 ③ 有門的遺跡、半埋石環 ④ 紅沙灘台地 | 0:56:40 巨樹；2:20:00 台地 |
| 微觀 | **球狀樹冠樹**（紅或藍的圓球樹冠、彎曲細幹）、藍色羽毛狀蕨、睡蓮、蜂巢 | 0:50:00 |
| 環境 | 跨過分界線時**霧色與天空色瞬間切換**（粉橘 ↔ 藍紫），是這區的靈魂；花粉／螢光粒子；大量水聲與蟲鳴 | 0:47:25 vs 1:03:20 |

### 2.4 Powderfall Bluffs（冰封孤島）— 參考 `03`、`04`、`13`、`14`

| 層 | 內容 | 截圖觀察 |
|---|---|---|
| 巨觀 | 與其他區隔著較寬的海；平緩雪原＋**冰河洞窟**＋高冰牆 | 4:42:05、7:16:40 |
| 中觀 | ① **巨型方正冰塊**（半透明藍、圓角，現有 `frozen_cube_boulder`）② 掛滿冰柱的冰壁 ③ 冰洞內發光藍花 ④ 夜間**極光橋** | 4:42:25、7:08:20 |
| 微觀 | **紅葉圓樹**（鮮紅球狀樹冠立在雪上）、紅色松樹、Perfect Snowflake 冰晶簇、化石 | 4:43:20、4:51:40 |
| 環境 | 夜空**極光帶**（客戶端天空渲染）；雪粒子常駐；雪地帶粉紫反光；霧為紫藍；風聲 | 4:45:00 |

### 2.5 Grey Labyrinth（獨立維度）— 參考 `05~07`、`14`、`15`

| 分區 | 地形與環境 | 截圖觀察 |
|---|---|---|
| 外牆／入口 | 淺灰石巨構、圓窗、管線、倒角平台；薰衣草霧 | 7:41:00、7:46:40 |
| Impossible Sky | 懸浮的石柱與平台，下方是**粉紅雲海**，柱頂有植物與水 | 9:26:40、9:35:00 |
| Waterworks | 水道、噴泉、藍綠水光、大圓窗看出去是水下 | 9:51:40 |
| Lava Depths | 石廳中的岩漿水道與熔岩瀑布、紅光 | 9:11:40、9:18:20 |
| Terrarium | 溫室感、綠色藤蔓植物覆蓋遺跡、柔和綠光 | 7:58:20、11:15:00 |
| Dream Land | **洋紅／紫色植被**、紫水晶、懸浮碎石、遠方風車剪影 | 10:00:00、11:06:40 |
| Prismacore | 終點競技場：亮綠＋彩虹光、Harmonizer、巨型 Tarr 屏障 | 11:36:40 |

共同元素：拉長的石材＋金屬管、大量倒角、柔和的稜鏡光斑（客戶端後製光暈）、
**Prisma 擾動**天氣時顏色整片偏移。

---

## 3. Minecraft 實作手段：每個元素用什麼做

| 元素 | 手段 | 備註 |
|---|---|---|
| 圓頂岩山、鏡片台地、圓滑巨石 | **SDF 形狀 Feature**：新寫一個共用的 `SdfShapeFeature`，用橢球／膠囊／超橢圓板組合體素化，支援倒角、層線、頂部草皮 | 現有 `ember_boulder_stack`、`rainbow_calcite_arch` 可改寫到這套共用系統 |
| 平緩草原、峽谷、沼澤盆地 | `noise_settings` 的 density function，每區一套，**限制最高噪聲頻率** | 低 octave、大 scale，避免原版鋸齒 |
| 階梯懸崖（蛋糕層） | density function 裡的高度量化（`floor(h/step)*step` ＋平滑邊緣） | 階高 6–10 格 |
| 熔岩裂紋地面 | 自訂 `LavaCrackFeature`：在地表畫 Voronoi 邊界，邊界放發光的 `ember_crack` 方塊、內部放深紫玄武岩 | EV 辨識度最高的元素 |
| 有色霧、天空、水色 | biome 的 `minecraft:visual/fog_color`、`sky_color`、`water_fog_color` 等 attributes | 26.3 已採用 attributes 格式，現有 biome JSON 可直接擴充 |
| RF 彩虹變色草 | 客戶端 `BlockColor` handler，以「世界時間＋座標」算色相 | 只影響渲染，不影響存檔 |
| SS 雙色分界 | 兩個 biome（`_sunset` / `_sunrise`），由 BiomeSource 依分界線分配；霧色由 biome attributes 自然切換 | 現有 `starlight_pink/blue_grass` 方塊直接用 |
| 火山灰雨、雪、Prisma 擾動 | 沿用並擴充 `SlimeWeatherManager`，天氣綁定區域 | 現有系統 |
| 餘燼、花粉、雪粒子 | biome 的 ambient particle attribute | |
| 極光天空 | 客戶端天空渲染 hook（只在 PB biome 內、夜間） | |
| 環境音、音樂 | biome 的 `audio/ambient_sounds`、`background_music` | |
| 植被輪廓（球狀樹、水滴樹、珊瑚巨樹） | 自訂 tree Feature（現有 `starlight_great_tree`、`starlight_zone_tree`、`ember_cypress` 可延伸） | 樹冠一律用平滑球體，不用原版樹葉團 |
| 地層顏色 | `RainbowIslandSurfaceRules` 擴充：大片同色帶＋少量層線 | |

---

## 4. 佈局：只有連接關係，沒有方位

### 4.1 流程圖（唯一固定的東西）

```
Conservatory ── Rainbow Fields ─┬─(Pink Gordo)──► Ember Valley ─┬─(Plort 雕像門)──► Powderfall Bluffs
   （家）         （樹紐）       │                               │
                                └─(Cotton Gordo)─► Starlight ───┼─(光線謎題門)──► Grey Labyrinth 維度
                                                   Strand ──────┘
```

### 4.2 `RainbowIslandLayout`（種子 → 島嶼配置）

- 每區是一個不規則島塊（加權 Voronoi＋domain warp），**位置、大小（180–320 格）、形狀全由種子決定**，
  只要求：不重疊、流程圖上相連的兩區之間有一道可以跨越的海峽、Conservatory 緊鄰 RF。
- PB 一定是離其他區較遠的獨立島；GL 外牆放在 EV 與 SS 都碰得到的位置（因為兩扇門都要通到它）。
- 區內再由種子決定子島數量、湖泊與海灣。
- 地標（Gordo 關卡、傳送台、門）在區內的位置由約束挑選，例如「Pink Gordo 間歇泉：RF 內、靠近通往 EV 的海峽」。
- 效能：預算 8×8 格解析度網格＋雙線性內插，所有查詢 O(1)。
- **放在哪裡（v3 決定，沿用前版計畫）**：群島直接生成在**主世界出生點周圍半徑 2400 格內**，
  中央是 Rainbow Fields 與 Conservatory，最外圈 2150–2400 平滑接回原版／TerraBlender 地形（不另開維度）。
  與前版不同的是：前版的四象限與固定 Chunk 錨點改成由種子決定的佈局（第 4.2 節），只有解鎖鏈固定。

### 4.3 移動方式（雙軌）

| 海峽等級 | 寬度 | 怎麼過 | 用在 |
|---|---|---|---|
| `GAP_GLIDE` | 20–28 格，起跳側高 10+ 格 | 噴射背包衝高＋滑翔 | RF↔EV、RF↔SS |
| `GAP_AURORA` | 60+ 格 | 夜間極光橋；平常走傳送台 | EV↔PB |
| `WALL` | 不可跨越 | 只能解門 | 通往 GL |

- 正規流程：爆 Gordo → 開傳送台（SR2 的做法）；噴射背包升級後也能直接滑翔過去。
- Slime Sea 做成自訂流體：不能游、不能划船，掉下去送回最後的安全點。
- 每區都有回 Conservatory 的傳送台（影片中 RF 被回訪 20 次以上，回家要快）。
- 進度存在 `RainbowProgressSavedData`（已爆 Gordo、已開門、已解鎖傳送台）。

---

## 5. Grey Labyrinth 獨立維度 `mcslime:grey_labyrinth`

- 入口：EV 與 SS 的門都通往這個維度，但落在不同區域的入口洞穴（不是獨立的入口廳）：EV 的 Boom Gordo 傳送門 → Lava Depths 入口洞穴 (300, 72, 240)，SS 的 Flutter 傳送門 → Waterworks 入口洞穴 (-140, 80, 450)；中後期可製作單向的 Grey Labyrinth Portal 裝置（落點是天空區的 `sky_portal_landing` 平台，道具尚未製作）。
- 底部是**粉紅雲海**（雲方塊層＋粉紅霧），掉下去送回安全點；固定的夢幻天空。
- 分區連接照 SR2（wiki `docs/reference/slime_rancher_wiki/Locations/the_grey_labyrinth_*`）；天空區不能直接進入，要先走過 Waterworks 或 Lava Depths，並打開各自的史萊姆雕像門：
  ```
  Ember Valley（Boom Gordo 傳送門）──→ Lava Depths ──（Rock×3 + Boom 雕像門，3 號橋）──→ Impossible Sky
  Starlight Strand（Flutter 傳送門）──→ Waterworks ──（Rock、Boom、Angler、Batty 雕像門，門房，4 號橋）──→ Impossible Sky
                                       Waterworks ←─（捷徑：Shadow 門，6 號橋）── Dream Land 西區

  Impossible Sky
    ├─ Twin Gordo 傳送門 ──→ Rainbow Fields（出口）
    ├─ Grey Labyrinth Portal 落點平台（sky_portal_landing）
    ├─ 5 號橋 ──→ Dream Land ──（Sloomber Gordo 傳送門）──→ 回 Conservatory（單向）
    ├─ 7 號橋 ──→ Prismacore
    └─ 8 號橋（從 3 號橋分出）──→ Terrarium
  ```
- 迷宮內部沒有區域之間的傳送門（#93：「照SR2做，拿掉內部傳送門」），只有四個出口：兩個入口洞穴的回程門、Twin→Rainbow Fields、Sloomber→回牧場。由 `LabyrinthLayoutTest.sr2RouteStrandToWaterworksEmberToLavaAndTheSkyOnlyThroughTheStatueDoors` 鎖住。
- 每個分區是一個 jigsaw 結構（拆開是因為 jigsaw 有最大半徑限制），用走廊件互接；
  現有 `structure/grey_labyrinth/complex/*.nbt` 可當拼圖件。
- 每個分區一個 biome，各自有霧色／光線／粒子（見 2.5）。

---

## 6. 分階段實作（地形手感優先）

| 階段 | 內容 | 驗收 |
|---|---|---|
| **Phase 0 — 地形工具包** | `SdfShapeFeature` 共用形狀系統；`/mcslime terrainkit <zone>` 在測試世界生成單一區的地形樣品（不管佈局） | 五區樣品截圖與 `references/worldgen_walkthrough/10~15` 並排，看得出是哪一區 |
| **Phase 1 — 環境** | 五區的霧、天空、粒子、聲音、天氣、RF 彩虹草、SS 分界切換、PB 極光 | 同上，加日／夜兩組截圖 |
| **Phase 2 — 佈局與維度** | `RainbowIslandLayout`、`rainbow_island` 維度、BiomeSource、海峽 | 10 個種子的俯視圖，每張配置都不同但都符合流程圖 |
| **Phase 3 — 流程** | 錨點地標、Gordo 關卡、傳送台、門、Slime Sea、極光橋、進度存檔 | 能照流程走完 RF→EV→SS→PB；噴射背包能過 `GAP_GLIDE` |
| **Phase 4 — Grey Labyrinth** | 維度、分區佈局、雲海、雙入口 | 兩扇門都能進入並走到 Prismacore |
| **Phase 5 — 收尾** | 生成表、寶藏艙、Slimepedia 地點條目、效能調校、GameTest | 全部錨點有測試 |

## 7. 風險與待確認

- **26.3 API**：`DENSITY_FUNCTION_TYPE`、`BIOME_SOURCE`、`STRUCTURE_PLACEMENT`、天空渲染 hook 需先在 26.3 驗證
  （參照 `docs/MC_26_3_NEOFORGE_MODDING_HANDBOOK.md`）。
- **「圓」的極限**：體素化後半徑太小會失去圓感；小型圓石要用自訂模型方塊或 BER 補，而不是方塊堆。
- **門禁嚴格度**：門與 GL 外牆不可破壞、其他地形可挖，並提供「嚴格／自由」config。
- **主世界入口**：建議出生給傳送道具，或在主世界生成渡船碼頭結構。

---

## 8. 與前版實作計畫（implementation plan.pdf）的整合（v3）

本文件以「地形塑造＋環境特色」為主軸；前版計畫中下列內容**直接沿用**：

| 沿用項目 | 前版內容 | 在本計畫中的位置 |
|---|---|---|
| 群島位置 | 主世界出生點周圍 `r ≤ 2400`，中央 RF＋Conservatory，外圈平滑接回原版 | 4.2 |
| 子生態域拆分 | `ember_valley_basin / _volcano`、`starlight_strand_blue / _pink`、`slime_sea`，GL 六個分區 biome | 2、5 |
| 色票起始值 | 13 個 biome 的 sky / fog / water / grass / foliage / 粒子色票表 | Phase 1 以此為起點，再對照截圖微調 |
| 已驗證的 26.3 API 限制 | MultiNoiseBiomeSource 需 Mixin `createResolver`；NoiseBasedChunkGenerator 需同時覆蓋 `buildTerrain` 與 `iterateNoiseColumn`；`StructurePlacement#isStructureChunk`；`skybox:none` 會跳過 AfterSky → 改用 `SubmitCustomGeometryEvent`；`BlockTintSources`；Fluid 客戶端註冊 | Phase 2 起的實作守則 |
| 流程機關與資料 | `ProgressionSavedData`、`LinkNodeManager`、`link_id`、各 Gordo 餵食數、Plort 雕像門、極光橋、`#mcslime:vacpack_unmineable` | 4.3 |
| Slime Sea 與安全回溯 | `SlimeSeaFluid`＋`SafeAnchor` | 4.3 |
| GL 維度細節 | 無日月、雙層雲海、24 段彩虹光帶、`CloudSeaSafetyHandler`、光束謎題、Gigi／共鳴器結局 | 5、Phase 4 之後 |
| 不可修改清單 | 史萊姆／雞模型、圍欄、市場、圖鑑、既有 HUD 不動 | 全程遵守 |

**改變的地方**：

1. 固定 Chunk 錨點、固定象限 → 由種子決定的佈局與「約束式錨點」（4.2）。
2. `ArchipelagoHeightShaper` 原本只做高度曲線；改由 Phase 0 的 `Sculpt` 地形工具包提供每區的形狀
   （圓頂岩山、鏡片台地、峽谷、熔岩裂紋地、冰塊、懸浮柱），Phase 2 再把同一套形狀函數接進 Mixin 的地形管線。
3. Phase 0 先做「地形手感」，其次才是佈局與流程（前版是先做拓撲）。
