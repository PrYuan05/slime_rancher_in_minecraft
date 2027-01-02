# mcslime 程式碼地圖（ARCHITECTURE）

2026-12-14 由協調 session 整理，來源是六個分工 session 的交接筆記（地形、材質、L1、L2、光影、音效），當時 main 在 069efbbd。
本文件的路徑都相對於 repo 根目錄。Java 程式在 `src/main/java/com/pryuan/mcslime/`，下文簡寫成 `…/`。

## 0. 負責範圍

| 範圍 | 主要檔案 | 注意 |
|---|---|---|
| 主世界地形、群島、故事結構、迷宮入口閘門 | `…/world/terrain`、`…/world/archipelago`、`…/world/archkit`、`…/world/gateway`、`…/datagen/StoryStructureBuilder`、`LabyrinthGateway` | 改了要跑 runData |
| 迷宮配置骨架（6 區、路線、出口、Lava／Waterworks 內部、Strand 外庭、裝飾） | `…/world/labyrinth/LabyrinthLayout` 等 | 天空區地形和雲海也在同一個檔案 |
| 迷宮史萊姆生成、Shadow 史萊姆 | `…/world/labyrinth/spawn/`、`…/mechanic/ShadowProjectileHandler` | 以規格第 5 章為準 |
| 迷宮天空、霧、夜晚、光影後製、雲片、星空 | `…/client/dimension/` | 每個 shader 常數都有 Java 對照測試 |
| 方塊、物品、生物的貼圖與模型 | `src/main/resources/assets/mcslime/{textures,models,blockstates,items}`、`docs/art_spec_v7/` | 用 texture skill |
| 音效 | `…/registry/McSlimeSounds`、`assets/mcslime/sounds.json`、`…/client/*Audio*` | 素材只從 `sr2_resource` 取 |
| 拍照工具 | `src/devClient/java/…/client/StageCaptureHelper.java` | 所有人共用，只能往後加 |

**不要動的東西**（除非使用者點名）：
- 史萊姆模型和音效、Gordo、Corral、UI 和 Slimepedia、雞、Market Stall。
- Refinery：只能加配方。
- #93 的 warp gate 和 `placeWarps`。
- `Mat` 的 `SOIL, BOUNCE, LAMP, WARP,` 這一行。
- #76 的 PortalSwitch。
- `GrassBladeRenderer`、`FlowerPatches`（客戶端草和花）。
- SLATE_PILLAR／TEAL／CAP 的方塊對照。
- 不准大範圍 `setBlock`。

## 1. 套件總覽（`…/`）
- `block`：自訂方塊。迷宮的方塊是 `Labyrinth*Block`，另有 `BrassRingMath`、`ShadowPotBlock`。
- `client`：渲染、HUD、音效客戶端、`client/dimension`（迷宮光影）。
- `datagen`：runData 會產生故事結構 nbt 和模型。
- `dimension/LabyrinthDimension`：灰色迷宮維度、入口落點、回程。
- `entity`、`slime`、`vacpack`、`ranch`、`economy`、`slimepedia`、`item`：玩法本體。
- `event/McSlimeEvents`：tick 和事件的掛鉤（共用檔）。
- `gametest/McSlimeGameTests`：GameTest，目前 60 項（共用檔）。
- `progression/ProgressionSavedData`：旗標，用 `isFlagUnlocked`。
- `registry`：`McSlimeBlocks`、`McSlimeItems`、`McSlimeEntities`、`McSlimeSounds`、`McSlimeCreativeTabs`。
- `world`：主世界生成、群島、閘門、迷宮。

## 2. 主世界地形與故事結構
- **地形場**：`world/terrain/TerrainKits.java`（約 4600 行），由 `TerrainKitBuilder` 驅動。
- **種樹規劃**：`world/terrain/TreePlan.java`。四區分成一塊塊的果園（一塊一種果樹）、樹林（一塊一種樹）和空地。地形的樹（`TerrainKits` 各區的 `woods(...)`）和野生果樹（feature `planned_fruit_trees`）讀同一份規劃；要加樹種或改疏密改這裡，不要另外撒。
- **群島**：`world/archipelago/`，包括 `ArchipelagoTerrain`、`ArchipelagoHeightShaper`、`ArchipelagoTopology`、`SpawnPlateau`、`GlacierSkyline`、`PortalNetwork`、`SeaFog`、`RegionMapBaker`。
- **遺跡**：`world/archkit/ArchRuins.java`。
- **故事結構**：`datagen/StoryStructureBuilder.java` 是一個 DataProvider。
  - runData 時把每個結構畫進 `TemplateGrid`，輸出 `src/generated/resources/data/mcslime/structure/story/*.nbt`（30 個）。
  - 洞穴要明寫 `minecraft:air` 或 `cave_air` 才會挖空。
  - 放置規則在 `data/mcslime/worldgen/structure/story_*.json` 和 `structure_set/story_*.json`。
  - 兩座迷宮閘門的傳送台備用座標取自 `LabyrinthDimension.LAVA_ENTRY_POS`／`WATER_ENTRY_POS`；平常由 `LABYRINTH_TELEPORT_HOOK` 傳送，用不到備用座標。
- **迷宮入口閘門**：
  - Ember 側是 `ev_labyrinth_gate`（story 7），Strand 側是 `ss_labyrinth_rift`（story 9）。
  - `datagen/LabyrinthGateway.java`：光束門 `beamDoor()`（3×3 板，控制器在底部中央）和兩側岩洞。
  - `world/gateway/RainbowArch.java`：門框幾何。
    - Strand 是 5×8 開口。Ember 是 7×9 階梯開口。
    - 座標 `a` 橫跨門，`h` 從門腳往上，`d` 朝門前大廳。
    - 迷宮回程的門也用同一套。
  - 稜鏡簾 `labyrinth_prism_curtain`（LIT、SIDE）配 `RainbowArchVeilBlockEntity`：只有光束打中、閘門開了才亮（#138）。
- **seed 777 的 EV gate 座標換算**（拍照用）：
  - 世界 x = −1791 + 樣板 z
  - 世界 z = −703 − 樣板 x
  - 世界 y = 94 + 樣板 y
  - 依據是 log 的 `[StoryFlow] arch at (-1786, 99, -725) facing (1.0, 0.0)`。樣板尺寸一改就要用這行 log 重推。

## 3. 灰色迷宮配置（`world/labyrinth/`）
### LabyrinthLayout（約 7300 行，純 Java 單例）
- `LabyrinthLayout.get()` 依固定順序建構：
  `cloudSea, core, sky, skyLandmarks, lava, water, dream, terrarium, placeWarps, skyLayers, skyHopChain, strandCourt, skyFragments, dress, vegetation, skyWall, skyWheelWindow, mossGarden, finishZones, resolveAnchors`
  - **先寫入的勝出**，所以這個順序就是優先權。
- 幾何寫法：
  - `Piece(x0,y0,z0,x1,y1,z1, Shape)` 用 `add()` 加入。`Shape.at()` 回傳 `Mat`，回傳 null 表示不管這格。
  - 單格覆寫用 `block()`、`plantAt()`。`guarded` 的格子拒收，`forced` 強制寫入。
- `Mat` enum：
  - **只能往尾端加**。總數要小於 255，因為 Sampler 用一個 byte 存；目前 231 個。
  - 有方向的變體連續排 4 個（N/E/S/W），取法是 `values()[base + 4*part + dir]`。
  - `stopsBeam()`、`passable()`、`supports()` 給光束和測試用。
- `Frame(x,z,Dir)`：局部 (u,v) 轉世界座標。各區的房間都用 Frame 寫。
- `Sampler`：給測試和工具隨機存取，以 chunk 為單位快取。用法 `new LabyrinthLayout.Sampler(layout).at(x,y,z)`。
- 清單 API：`mechs()`、`rooms()`、`modules()`、`warps()`、`spawnAnchors()`、`bridgeGates()`、`windmillHubs()`、`fragments()`。
- 重要座標：

  | 名稱 | 座標 |
  |---|---|
  | `LAVA_ENTRY` | 300,72,240 |
  | `WATER_ENTRY` | −140,80,450 |
  | `SKY_PLAZA` | 0,81,20 |
  | `PRISMACORE` | 0,60,−215 |
  | `PORTAL_LANDING` | −21,80,108（目前沒有東西傳送到這裡） |

  - 雲海在 Y 26–30，上層雲堆到 45。
- 各區方法：`sky()`、`lava()`、`water()`、`dream()`、`terrarium()`、`core()`，佈置集中在 `dress()`。
- Waterworks 抵達洞 `cave()`：
  - 出水口 `sluices` 在 u 11/15/19，由 `sluicePipe()` 做成 4×4 外殼包 2×2 水心。
  - 牆上拱門在 `reliefs`。
  - 裝飾 `waterDecor()` 在 `dress()` 最後呼叫：層孔菌 44、海帶 137 串、圓飾 68。
- Lava 到達洞：雕像嘴巴的熔岩階梯（`STATUE_U/V/H`、`statueBasins()`），熔岩噴口還是 2×2（`lavaPipes()`、`mouthRun`）。
- 管線：
  - `PipeRun(x,y,z,axis,len,mouth,core)`，`core=true` 表示水已經寫在方塊格裡，生成器不畫。
  - 半管方塊是 `block/LabyrinthPipeTroughBlock`：FACING 朝管心，另有 PART、UPPER；`upper=true` 在 blockstate 用 x:180 翻轉。
  - 半管模型由 `docs/art_spec_v7/labyrinth_l3/build_pipe_trough.py` 產生。
  - `spoutChannel()` 放兩側管壁和底，流體用一般方塊。
- 圓水管有 1、3、5 格寬（`labyrinth_pipe_thin`、`_med`、`_large`），直管各一個方塊，彎頭和其他零件是一整件的 `LabyrinthPipeKitBlock`（細彎頭是一格的 `LabyrinthPipeThinElbowBlock`）。
  - 零件的模型、blockstate 和 `LabyrinthPipeKitData` 由 `scripts/sr2/labyrinth_pipe_kit.py` 產生，貼圖由 `docs/art_spec_v7/labyrinth/paint_pipe_kit_textures.py` 畫。**不要手改**，改完各加 `--check` 再跑一次。
  - 程式裡放一整件用 `place(level, 第一個開口的中心格, 側邊方向, 管子的方向)`；做建築的 nbt 用 `scripts/sr2/pipe_lines.py` 的 `Laid`，兩邊用同一張格子表。
  - 破口（`labyrinth_pipe_med_burst`）只滴水，不放水源。水窗的水是貼圖，不照亮旁邊的方塊。
  - 拍照場地是 `PipePartsStage`（`MCSLIME_CAPTURE_STAGE=pipe_parts`）和 `PipeWaterStage`（`pipe_water`）。

### 天空區的燈、圓角和裝飾方塊
- 模型、物品模型、貼圖、blockstate、`LabyrinthLampData`、`LabyrinthBoulderData` 都由產生器寫，**不要手改**。改產生器後跑一次，再加 `--check` 跑一次確認檔案是最新的（`python -I docs/art_spec_v7/labyrinth/<檔名>`）：

  | 東西 | 方塊類別 | 產生器 |
  |---|---|---|
  | 8 種燈、吊燈鍊 | `LabyrinthLampBlock`、`LabyrinthLampChainBlock` | `build_sky_lamps.py` |
  | 門洞拱角、石拱柱、圓角和 2×2 大圓角 | `LabyrinthArchCornerBlock`、`LabyrinthArchPostBlock`、`LabyrinthRoundCornerBlock` | `build_round_corners.py` |
  | 淺色磚大圓拱角（半徑 3 格，每 22.5° 一段直邊，左右各一個就是整個拱） | `LabyrinthWideArchCornerBlock` | `build_wide_arch.py` |
  | 銅柵拱門的零件模型 | （方塊由天空區建築加） | `build_copper_gate.py` |
  | 圓門（洞 5×5、牆厚 2 格，門板沉進下面的牆） | `LabyrinthRoundDoorBlock` | `build_round_door.py` |
  | 開關房井底的青銅門（同樣的洞；石拱框和門檻，門板沉進地裡） | `LabyrinthBronzeDoorBlock` | `build_bronze_door.py` |
  | 會升降的傳送門開關：主世界 `portal_switch`（白石立方體）、迷宮 `labyrinth_portal_switch`（SR2 的球） | `PortalSwitchBlock` | `build_rising_switch.py` |
  | 寶石門（圓石盤，5×5 和 3×3）、塔 D 的寶石圓門和它的三顆指示寶石 | `PlortDoorBlock`、`LabyrinthTowerGemDoorBlock`、`LabyrinthTowerGemBlock` | `build_gem_doors.py` |
  | 核心長路大水晶的岩面 `labyrinth_crystal_rock_1`～`_6`（從底到尖一階一階變亮，六張共用一份花紋） | 一般方塊，4×4 格一張圖 | `paint_crystal_rock.py` |
  | 溫室後段冰廳的藍冰 `labyrinth_glacier_ice`（牆和冰洞，六面同一張圖；不滑、不透明、不發光）和同花紋的深色版 `labyrinth_deep_glacier_ice`（最後兩棟的外牆和洞頂） | 一般方塊，8×8 格一張圖 | `paint_glacier_ice.py` |
  | 綠、紅、藍的藤 | `LabyrinthIvyBlock` | `build_sky_ivy.py` |
  | 花草 8 種 | `LabyrinthPlantBlock` | `build_sky_plants.py` |
  | 藍紫色石材、碎石、整顆圓岩 | `LabyrinthBoulderBlock`、`LabyrinthPlantBlock` | `build_sky_rocks.py` |
  | 牆緣的磨損石邊 | `LabyrinthSkyEdgeBlock` | `build_sky_edge.py` |
  | 銅吊鍊、吊飾 5 種 | `LabyrinthLampChainBlock`、`LabyrinthPendantBlock` | `build_sky_pendants.py` |
  | 大暗影門（5×6 格）：金庫門、天空區的門 | `ShadowSundialDoorBlock`（`style=vault`、`sky`） | `build_shadow_door_big.py` |
- 共用工具：`sky_kit.py`（零件、UV、寫檔）、`leaf_kit.py`（葉片）。貼圖上每一塊外圍都有 1 px 重複自己的邊；少了它，近看會混進隔壁那塊的顏色。
- 金屬的顏色只有一份：`docs/art_spec_v7/labyrinth/materials.json`（色階和對照表），腳本用 `materials.py` 讀；`LabyrinthMaterialsTest` 檢查貼圖有沒有用錯（說明在 `models_textures.md`）。
- 天空石的拱角、拱柱、圓角要接上牆的石縫，用 `mcslime:position_tiled`：正的拱角直接取牆的大圖 `labyrinth_sky_smooth_ctm`（8×8 格，64 個模型）；斜 45° 的和圓角只分單雙層（`_low` 是有石縫的那一層）。
  - 遊戲依每一面的實際朝向選模型，45° 的面可能算成朝下。會隨單雙層改變的圖案，不要畫在朝上、朝下或 45° 的面上。
- 銅柵拱門下沉時兩面都會畫，桿子的邊要剛好相接（`El.true`：寬度不是整數 px）。留縫或多出一點，都會露出裡面，看起來是一條黑線。
- 大暗影門是固定的 5×6 格：
  - 左上、右上兩格在地圖上是牆，門的零件不能伸進去。產生器會檢查。
  - 天空區門的第 21～25 格也單獨當柵窗用（`LabyrinthBronzeGrilleBlock`），那五格的零件不能超出自己的格子。產生器會檢查。
  - 碰撞在方塊類別裡，跟模型無關。神殿門和寶石門還是 2 px 厚的平圖（`paint_shadow_door_styles.py`）。
  - 拍照：`MCSLIME_SHOT_SETS=vault_doors_3d`。
- 銅柵拱門和兩種暗影金庫門頂上的圓弧石磚，畫在門自己的格子裡，舊存檔的門也有。形狀在 `DoorArch`（貼著門框外緣，每 22.5° 一段直邊），`DoorArchModel` 在模型載入後包住門的模型，blockstate 不用改。石頭抄門洞左右兩邊同一排的牆（`GemDoorWall`），所以洞外要先有牆。
  - 門沉下去或打開後，石磚留在牆上，也照樣擋人。斜放的銅柵門沒有石磚。
  - 門洞左上、右上兩格，地圖上可以放牆的石頭、`LabyrinthArchCornerBlock` 或門自己的格子（銅柵門的 part 12、15；大金庫門 1、5；小金庫門 1、4）。放了拱角方塊的那一側，門就不畫石磚；空著的話，由旁邊那格代畫。
  - 拍照場地是 `DoorArchStage`（`MCSLIME_CAPTURE_STAGE=door_arch`），後半段是迷宮裡用淡青銅的東西。
- 圓門佔 5×5×2 共 50 格（四個角也是它的），洞外要有 9×9 的平牆。`facing` 是有光圈的那一面，門的位置是前排正中央那格。`open(level, 任一格)` 開一扇，`openNear(level, 按鈕位置)` 開 24 格內的，紅石也能開；開了就不再關。門板在洞的下緣切掉，所以下面不用留空間。
  - 門下沉時由 `LabyrinthRoundDoorRenderer` 畫，切面的畫法和銅柵拱門共用（`LabyrinthCopperGateRenderer.above`）。拍照場地是 `RoundDoorStage`（`MCSLIME_CAPTURE_STAGE=round_door`）。
- 青銅門的格子、狀態、打開的方式都和圓門一樣（同一個方塊實體，`LabyrinthRoundDoorBlock.open`、`openNear` 也開得了它）。拱框蓋不到的地方由 `DoorInWallModel` 抄門洞**左右兩邊**牆的石頭（blockstate `"type": "mcslime:door_in_wall"`），所以洞外要先有牆。左半抄左邊那面牆的同一排，右半抄右邊；上面那排不算，只有左右都沒有石頭時才用。規則在 `GemDoorWall`，寶石門的洞邊也用它。門檻往牆的兩面各伸出 8 px，那裡要留空。拍照場地是 `BronzeDoorStage`（`MCSLIME_CAPTURE_STAGE=bronze_door`）。
  - 按了才出現的路：`mechanic/rising/`。`RisingRoute` 記哪個開關解鎖哪個旗標、旗標亮了要出現或打開什麼（彩虹球、圓門、步道的結構檔、摔不死的範圍），`RisingRoutes` 每 tick 照著做。只存旗標；按下時沒載入的區塊，載入後補上。放上地圖時把路線加進 `RisingRoutes.ON_THE_MAP`。測試是 `RisingRouteGameTests`。
    - 開關不是單獨方塊的（畫在牆或天花板零件裡），用 `RisingRoute.Target` 給一個範圍：水柱、真空槍射出的東西、玩家碰到或右鍵都算按下。水工廠 4b 的步道就是這樣（`WATERWORKS_PIT`），步道從坑底往上長，站在上面的人會一起升上去。
    - 會往下沉的圓台用 `RisingRoute.Sink`（夢境步道 `DREAM_PATHWAY` 127 → 118、燈塔大門 `DREAM_LIGHTHOUSE_GATE` 156 → 150、大門光源柱 `DREAM_GATE` 147 → 138、中央塔彎橋 `DREAM_CENTRAL_TOWER` 169 → 162），程式在 `Sinking`。結構檔是還沒解開的樣子，前兩座由 `scripts/sr2/sinking_platforms.py` 從整棟裡切出來，後兩座是天空區組的 `*_lift_raised`（`scripts/sr2/dream_lifts_70.py`）；解開後整座往下移，低於 `low` 的縮進地裡（彎橋是懸空的，`low` 給降完的最低點，整塊都看得到）。柱子上的光源跟著降，光束每降一格重算一次；光源由地圖照機關檔放在高處。旗標不管從哪裡亮（按鈕、受光球的 `GateId`）都會動；區塊沒載入或中途關伺服器，載入後直接換成降好的樣子。圓台上的小噴泉由路線自己放，降到定位前是睡著的（`LabyrinthGeyserBlockEntity.asleep`），**地圖不要再放一座**。測試是 `SinkingGameTests`，拍照是 `sinking_platform`。
    - 水工廠主塔的四扇水閘用 `RisingRoute.Gate`（`WATERWORKS_TOWER`）。路線載入時把下片 `LabyrinthTowerGateBlock` 放進建築開著的四分之一圓，按鈕按了就沉進地板、整個消失；玻璃和大弧是建築的，不動。擋人的是空格裡的屏障，跟著門片一排排拿掉。零件由 `docs/art_spec_v7/labyrinth/gen_tower_gate.py` 產生，弧線的圓心和半徑跟著 `ww_tower_70.py` 的 `face_lines`、`gate_middle`，那邊改了這邊要一起改。出口平台用 `RisingRoute.Slide`：建築檔是伸出後的樣子（`sr2_bld/ww_tower_platform`，跟主塔的建築一起來），一格一格從牆面出來，前面的人會被往外推；16 號圓門是一般的 `Door`。測試是 `TowerGateGameTests` 和 `SinkingGameTests.outOfTheWall`，拍照是 `tower_gates`（要有 `sr2_bld/ww_tower`）。
    - 一顆按鈕只開自己那扇門：把門寫進路線的 `doors`（`RisingRoute.Door`，門的任一格＋旗標），按鈕寫進 `switches`，兩邊填同一個旗標。寫進路線的門只聽自己的旗標，多遠都開得到，旁邊別的按鈕（`openNear` 的 24 格）開不了它；沒寫進路線的舊門照舊。要好幾個都亮才開，用 `RisingRoute.All`。例子：`TERRARIUM_JUNGLE` 五扇、`DREAM_ROTUNDA`、`DREAM_LIGHTHOUSE_GATE` 的門。測試是 `PairedGateGameTests`。
    - 斜的、切成圓的門板沒有現成的門方塊，用 `RisingRoute.Leaf`：門板是一個結構檔，路線把它放進建築開著的洞（洞裡有人就等人走開），旗標亮了就在洞裡往下沉、消失。雕像和受光球不用寫進路線，它們的 `GateId` 填同一個旗標就好。例子：`TERRARIUM_HUNTER_DOOR`、`TERRARIUM_ANGLER_DOOR`、`TERRARIUM_BEAM_DOOR`。測試是 `LeafDoorGameTests`。
    - 整根在空中上下移動的柱子用 `RisingRoute.Lift`（`by` 正的往上、負的往下）：和 `Sink` 不同，它不會切掉地面以下的部分，路上別的方塊會留著不動。柱子上的大噴泉和受光球寫在路線裡，跟著走；噴泉到了以後過 3 秒才醒，讓人來得及走開。例子：`TERRARIUM_GOLD_PILLAR`（黃金房，往下 40）、`TERRARIUM_PILLARS`（四根柱子，往上 41，旗標 `PUZZLE_TOWER` 給謎題塔的受光球當 `GateId`）。測試是 `LiftGameTests`。
    - 圓台降到底之後才接著做的事，寫在 `Sink` 的 `then`：到底了就解鎖那個旗標。光源要改照別的地方，用 `RisingRoute.Aim`：旗標亮了、同一個旗標的門也全開了才瞄準（光會穿過關著的門，所以要等）。例子：`SKY_PUZZLE_TOWER`（受光球亮 → 光源圓柱 127 → 116 → 北邊銅門打開 → 光射到溫室第一根柱子）。測試是 `PuzzleTowerGameTests`。
  - 不能挖的地方：`mechanic/KeptPlaces`。用範圍判斷，挖、放方塊、水桶、睡蓮、斧頭剝皮、真空槍吸、爆炸、活塞、終界使者都擋，創造模式除外；模組自己改方塊（門、升起的步道）不受影響。長路的範圍是 `CORE_ROAD`，放進地圖時在 `ON_THE_MAP` 填 `moved(CORE_ROAD, 位移)`。
- 傳送門開關佔 1×1、高 2 格（上面那格是 `PortalSwitchTopBlock`），石台寬 3 格。`lift` 有 `up`（預設，舊存檔和舊擺法都是它）、`rising`、`sinking`、`down`（藏在蓋子下面，按不到、不擋路）。
  - 要先藏著，就在結構裡放 `lift=down`。升起的方法有三種：`PortalSwitchBlock.rise(level, pos)`、紅石訊號、方塊實體的 `RiseOn`（進度旗標，例如 `link:rf_cotton_portal`，解鎖後 2 秒內升起）。
  - 迷宮的按下後亮 1 秒就沉下去，不再升起；主世界的按下後一直站著。時間都在 `PortalSwitchBlockEntity`；移動中的部分由 `PortalSwitchRenderer` 畫。拍照場地是 `PortalSwitchStage`（`MCSLIME_CAPTURE_STAGE=portal_switch`）。
- 寶石門先右轉 90° 再沉進地面，總長 4.3 秒，時間都在 `GemDoorMove`。石盤頂面沉過哪一排、哪一排才放行；圓洞的門框留著，四個角是實心的。門框的顏色跟旁邊的岩石走（`DoorRockTint.frame`）。
  - 舊版本已經打開的門沒有門框，整個門口照舊是空的（nbt 沒有 `Hole`）。1×1 的舊門和星光海岸的銅柵門不轉，直接沉。
- 塔 D 的寶石圓門跟圓門一樣佔 5×5×2、`part` 編號相同，但按鈕和紅石開不了。part 22 那格記 `GateId`；三座雕像的 `PartId` 是 `twin`、`sloomber`、`shadow`，餵了哪座就亮哪顆寶石，三座都餵過門才開。寶石的位置用 `LabyrinthTowerGemBlock.Kind.at(門的中心, facing)` 算。
  - 拍照場地是 `GemDoorsStage`（`MCSLIME_CAPTURE_STAGE=gem_doors`）。
- 比牆面凸出 0.2～0.4 px 的零件（石框、燈框），下緣要一直做到自己的正面。中間留縫的話，從斜下方看會是一段一段的亮暗線。
- 朝向：燈和吊飾的 `rotation` 每格 22.5°，0 朝南、順時針；拱角的 `turn` 每格 45°，0 朝東、逆時針，指向門洞中央。
- 大圓拱角是一個角三格：`part` 0 是角落、1 是往門洞中央的那格、2 是角落下面那格，`facing` 朝門洞中央；厚牆每一層各放一組。拱最薄的兩端（不到 3 px）畫在再過去的那格，那裡沒有碰撞。拱面是直邊，貼在圓的外側；碰撞照圓算、每 4 px 一階，和看到的石頭最多差約 2 px。要別種磚的，在產生器的 `STONES` 加一行。測試在 `WideArchGameTests`。
- 大小是 SR2 的 70%。燈的比例是 `build_sky_lamps.py` 的 `SCALE`；其他的尺寸直接寫在各自的產生器裡。要別的大小就改產生器再重跑，不要縮放模型檔。
- 石頭和金屬的都打不壞（`vacpack_unmineable`）。藤不能爬，也不會自己長。
- 拍照場地是 `SkyLampStage`（`MCSLIME_CAPTURE_STAGE=sky_lamps`）；測試在 `SkyLampGameTests`、`SkyDecorGameTests`。

### Waterworks 的海底植物
- 六種方塊：`labyrinth_broad_seaweed`（寬葉海草）、`labyrinth_bubble_seaweed`（泡泡海草）、`labyrinth_tall_bubble_seaweed`（高泡泡海草）、`labyrinth_blue_finger_coral`、`labyrinth_pink_finger_coral`、`labyrinth_yellow_finger_coral`（藍、粉紅、黃手指珊瑚）。
- 方塊類別是 `LabyrinthCoralBlock`：水裡和水外都能種，不擋路。海草會隨機偏離格子中央，珊瑚固定在正中央、亮度 5。
- 模型、貼圖、blockstate、物品模型都由 `docs/art_spec_v7/labyrinth/build_waterworks_plants.py` 寫，**不要手改**；改了產生器就重跑，再加 `--check` 確認。
- 大小是 SR2 的 50%。每種 2 種長相（粉紅 3 種）× 4 個方向，由位置決定，不用自己選。模型比一格大（最寬 2 格），旁邊留一格空間比較好看。
- 拍照場地是 `SeaPlantStage`（`MCSLIME_CAPTURE_STAGE=sea_plants`），測試是 `SeaPlantGameTests`。

### 區域 `LabyrinthZone`
| 區 | x | z | y | floor |
|---|---|---|---|---|
| SKY | −120..140 | −110..140 | 70–115 | 80 |
| CORE | −70..90 | −300..−130 | 59–110 | 59 |
| LAVA | 170..430 | −80..170 | 40–100 | 61 |
| WATER | −290..10 | 150..390 | 50–95 | 75 |
| DREAM | −470..−150 | −330..130 | 80–135 | 92 |
| TERRARIUM | 150..390 | −340..−110 | 75–120 | 86 |

- 例外框 `extensions()`：
  - LAVA 的 Ember 到達洞。
  - WATER 的 Starlight 到達洞。
  - SKY 的 Strand 外庭 {−275,−171,355,505}。
  - 輪窗後的花園。
- 不在任何框裡的點，歸 24 格內最近的區，再遠就歸 SKY。
- Dream 子區：z < −110 是 NORTH，x < −320 是 WEST，其餘是 CENTRAL。
- **`MAP_VERSION`（地圖編號）**：改到路線、門、Gordo 或地形位置時加 1。**不要每放一棟建築就加**，等一批都做好再加一次，不然玩家的迷宮會一直被重置。
  - 用舊編號產生過迷宮的存檔，下次打開時會把整個迷宮資料夾搬到 `<世界>/mcslime_backups/`，再用新地圖重新產生（`LabyrinthMapFiles`、`LabyrinthMapUpdate`）。
  - 解鎖進度留在主世界，不受影響；玩家放在迷宮裡的方塊只留在備份。

### 機關與旗標
- `Mech(x,y,z, kind, facing, id, count, solution, data)`：同一個 id 的機關一起開。
- 旗標常數在 `LabyrinthLayout` 開頭：`SKY_BEAM_GATE`、`LAVA_STATUE_GATE`、`WATER_STATUE_GATE`、`DREAM_SUNDIAL` 等。
- 建構用的方法：`statues()`、`gateWall()`、`beamPuzzle()`。
- **路線照 SR2**：Ember→Lava、Strand→Waterworks，天空只能從雕像門進去。迷宮內部不互傳，只有四個出口，由 `noWarpsBetween…` 和 `sr2ExitGates…` 兩個測試鎖住。

### LabyrinthChunkGenerator
- `buildPalette()` 把 Mat 對到 BlockState，每區各有自己的磚。
  - 新 Mat 要放在 `for (Mat mat : Mat.values())` 完整性檢查之前，否則 GameTest 會報 "palette misses"。
- 機關在約第 850 行變成方塊，BlockEntity 在約第 870 行設定。
- `pipes()` 畫 2×2 水管，只畫進空氣。
- **新增 Mat 要改三處**：enum、palette，必要時還有 `stopsBeam`／`solidAt`。

### LabyrinthDimension（`dimension/`）
- `entryPosForAnchor("portal:labyrinth_water_dim")` 回傳 WATER 的落點，其他回傳 LAVA。
- `ensureHubLoaded()` 載入 3×3 chunk；落點下方是空的，就補一塊 5×5 的該區地板。
- 回程出口：`block/LabyrinthWarpPadBlock.landing()`。

## 4. 迷宮史萊姆生成（`world/labyrinth/spawn/`）
- 規格在 `GREY_LABYRINTH_SPEC.md` 第 5 章。
- `LabyrinthSpawnTable`：唯一的生成表。
  - 迷宮生物群系 JSON **刻意不放 spawner**，因為夜晚、近水、近岩漿、暗處、子區這些條件原版寫不進去。
  - `Condition` 有 ANY、NIGHT、NEAR_WATER、NEAR_LAVA、DARK（光照 ≤ 7）。
  - Prismacore 不自然生成。
  - Gold 和 Lucky 各 1%。
  - Candied Hen 和 Sloomber 只在 Dream 北區、西區。
- `LabyrinthSpawnRules`（純規則）：
  - 每 300 tick 跑一次；玩家 48 格內少於 8 隻才補。
  - 生成點在水平 16–48 格，避開玩家正前方 ±40°。
  - 每個點 8 格內最多 4 隻。
  - Prisma 擾動期間，20% 機率生成不穩定史萊姆。
  - Prisma Plort（`mechanic/disruption/`）：擾動那一區採到的食物帶不穩定標記（`PrismaDisruptionManager.disrupted`）→ 史萊姆吃了吐不穩定 plort → 穿過穩定門 1 顆換 1 顆，穿過不穩定傳送門有機會換 2 顆（`PrismaStabilizing`）。
  - 不穩定傳送門（`UnstablePortals`、`UnstablePortalBlock`）：擾動時出現在玩家 4～14 格內看得到的地方，用過或 60 秒後消失。
    - 樣子是一顆金色光球（`UnstablePortalRenderer`，直徑 2.3 格，永遠面向玩家），圖由 `docs/art_spec_v7/labyrinth/paint_unstable_portal.py` 產生。光加在背景上的畫法是共用的 `GlowRenderTypes.added`。
  - 大鐘（`LabyrinthBigBellBlock`＋`LabyrinthBigBellPartBlock`，3×6×3 共 54 格）和小共鳴器共用同一個進度。放的那一邊要把 `LabyrinthBigBellBlock.cells()` 逐格寫好；地圖生成不會呼叫 `onPlace`。真空槍射出的東西由 `ShotImpact` 追蹤，`LabyrinthBells` 記住已載入的鐘，附近沒有鐘就不查。外觀由 `docs/art_spec_v7/labyrinth/build_big_bell.py` 產生（零件太大，放在 `part_models/`，用 `PartModel.large` 讀），搖的算式在 `BellSwing`。敲過才會畫標誌，五個顏色各有自己的零件 `labyrinth_big_bell_sign_<顏色>`。
    - 金鐘一開始沉在開關房底下的水池裡（`map.json` 的 `bells` 寫 `rises: 11`，往下 11 格），按鐘塔地板的圓按鈕才升上來（`RisingRoute.GOLDEN_BELL`）。鐘頂還在水裡時敲不響。升起來的那一份是 `core_road_bell.nbt`（`scripts/sr2/golden_bell_70.py`），不要另外放進地圖。`Sinking` 因此會穿過水，走過的格子旁邊有水就補回水。
    - 大鐘被敲時，`mechanic/CameraShake` 讓 32 格內的玩家畫面震動（`client/CameraShakeView` 轉鏡頭，跟著原版「受傷晃動」選項）。別的地方要震也呼叫 `CameraShake.add`。
    - 顯示某區的鐘敲過沒：`BellProgressBlock`，自己不能敲。`labyrinth_bell_lamp` 是通往鐘房路上的提示燈（樣子暫用小共鳴器），`labyrinth_pipe_light` 是核心大廳五根水管的端點。放下、區塊載入、同色的鐘響時（`LabyrinthBells`）會去看進度。
  - 陶罐（`labyrinth_jar`，SR2 的 nodeCrate）：打一下、箭、真空槍射出的東西都會打破，掉什麼看所在的生態域（戰利品表 `blocks/labyrinth_jar`；內容是我們定的，SR2 裡裝什麼查不到）。地圖上的帶 `wild=true`，破了留下看不見的空格，約一天後長回來；玩家放的破了就沒了。位置由 `scripts/sr2/labyrinth_jars.py <場景檔資料夾>` 從 SR2 算出來寫進 `map.json`，改了建築要重跑。模型和貼圖：`docs/art_spec_v7/labyrinth/build_labyrinth_jar.py`。
  - 地圖裝置（`map_data_node`）在迷宮有 7 台，列在 `MapNodeTracker.LABYRINTH_NODES`（不在 `ALL_NODES`，那一份管彩虹島的地圖、雲和信標）。點亮後迷宮地圖會畫出來，並說最近一座還沒敲響的大鐘在哪個方向。
  - 核心淨化戰是跟核心大廳的琪琪說話開始的（`GigiTalk`，用原版對話視窗，字是我們自己寫的）：敲完五座共鳴器不會自動開戰；還沒敲完會列出差哪幾座；選「開始淨化戰」才開戰，伺服器收到回答時會再檢查一次；戰鬥中只顯示進度。放在別處的琪琪不能開戰，也不給消融器藍圖：要先在核心和琪琪說過一次話（`flag:gigi_met`），之後在核心交 3 顆稜鏡結晶才給（`GigiEntity`；使用者 2026-12-25「核心才給」），已經有藍圖的舊存檔照舊。控制台（`PrismaCoreConsoleBlock`）淨化前只提示去找琪琪，淨化後管重播干擾和再次挑戰。共鳴器響了才點亮自己那條管線（`ConduitLines`），只在敲響、載入、放下或拿走時算，不會每 tick 掃描。
  - 琪琪的投影機（`gigi_projector`，`GigiProjectorBlock`＋`GigiProjectorBlockEntity`）：8 格內有玩家就亮、離開 11 格熄掉，上面有方塊擋住就不亮。上面站的是 `GigiEntity.over(...)` 生出來的琪琪：不存檔、一台只有一個、燈熄她就消失；不收結晶、不給藍圖、不開戰，只說語言檔裡已經有的句子。地圖上有 15 台，每台在 `map.json` 的 `gigi_projector` 各佔一行，寫明 `place`。所有琪琪都由 `GigiRenderer` 畫成面向玩家的平面投影。
    - **對話和指路**（`mechanic/gigi/`）：投影機的方塊實體存一個地點編號 `place`，對到 `GigiPlaces.ALL` 就開對話視窗（`GigiProjectorTalk`，「這裡怎麼了？」「我該往哪走？」「我先走了」，夢境多「聊聊妳」）；沒有編號或不認得的，照舊只說原本的句子。問路之後，伺服器每秒看一次做完了沒，做完就換下一步並在聊天欄說一句；只記到離開遊戲。她指的地方由 `GigiPointPayload` 送給那個玩家，用信標的同一個半透明浮標畫（`GigiMark`），只在主世界以外出現，主世界的浮標照舊只指信標。
    - 琪琪所有的對話視窗用自己的畫面：`client/screen/GigiTalkScreen`（奶油色選項，選到變綠），由 `mixin/client/GigiTalkScreenMixin` 換上。`GigiWindow.isHers` 看視窗標題是不是 `dialogue.mcslime.gigi.name`；新做的琪琪對話用這個標題就會自動換。貼圖用 `docs/art_spec_v7/ui/paint_gigi_answers.py` 畫。
    - 她的立繪和表情：`client/screen/GigiLook`，裡面有「台詞 key → 表情」的表，沒寫的用平常。新台詞要有表情就加一行。貼圖用 `docs/art_spec_v7/ui/paint_gigi_portrait.py` 畫（要有 `sr2_resource/`），有大小兩套，各自逐格畫；視窗寬 404 格以上用大的，窄的用小的。遊戲的「畫面扭曲效果」調到 0 時不滑入、不揮手、不眨眼。
    - 加一處：在 `GigiPlaces` 加一個 `Place`（座標用建築自己的座標，最後一步是那一區的大鐘），在兩個語言檔加 `dialogue.mcslime.gigi.projector.here.<編號>` 和每一步的 `go.*`，每句最多兩句話。幾個地方要走同一段路時，共用同一個 `Step`（例：天空區的寶石門 → 開關 → 彩虹球 → 金鐘）。`GigiPlacesTest` 會檢查，也會檢查地圖上每台都站在自己的 `lamp`。拍照：`MCSLIME_CAPTURE_STAGE=gigi_talk`。
  - 核心最後一戰的 SR2 版（`mechanic/corefight/`）：規則寫好了，**還沒接上地圖**，現在的迷宮照舊打 18 叢。數字全在 `CoreFightRules`，位置在 `data/mcslime/labyrinth/core_fight.json`（核心大廳自己的座標，y 是站的那一格：2 戰場、7 環形平台、12 進門高台），`CoreFightScore` 算兩段血條，`CoreFight` 管世界裡的東西。第二段要投螢幕上指定的那一種結晶（`CoreFightScore.want`，每次換一種、不連續重複），投滿 6 顆花灑噴水；要的那種史萊姆場上一定有，會自己掉結晶。存檔記哪些大廳能打，和打到一半的那一戰（`CoreFightArenas` 的 `battles`）；關掉遊戲重開後，等有玩家在大廳裡就接著打，資料壞掉或對不上大廳時才清場，不會把人關在裡面。多格方塊的編號：Tarr 團 3×2×3（主格 `part=4`）、出水台 3×3（主格 `part=4`）、投入口 2×4、右邊的數量表 `core_plort_gauge` 1×4。樣子：不動的（投入口、數量表、出水台的盤）是每格一個模型；會動的（Tarr 團、出水台的水球、花灑和水柱、屏障）由 `client/render/CoreFightRenderer` 從主格畫（`CoreFightPropBlockEntity` 不存東西，全看方塊狀態）。屏障掛在花灑那一格：`barrier` 有沒有、`powered` 噴水時變紅，畫在花灑下面 29 格（`CoreSprinklerBlock.CORE`，測試會和位置檔對）。模型和貼圖全由 `docs/art_spec_v7/labyrinth/build_core_fight.py` 產生（有 `--check`）。要換掉舊打法時，用 `CoreFightArenas.add` 登記新大廳（中心、轉向、`practice=false`），那裡的琪琪就會改問新的這一戰。測試場地：`/mcslime corefight build`（蓋在空中 y 200）、`start`、`stop`、`remove`，在那裡打贏不算進度。大廳生的史萊姆和結晶帶 `core_fight` 標記，結束時收掉；被吸進真空槍再射出來的會照數量補回標記，玩家自己帶來的不收。
    - 實機打一場：`MCSLIME_CAPTURE_STAGE=core_fight`（`CoreFightStage`），自己輸一場、贏兩場，每一關在紀錄寫 `[CORE FIGHT] PASS`／`FAIL`，遊戲停頓超過 1.5 秒也算 FAIL。
    - 淨化後的穩定門由 `StabilizingGateBlock.tick` 每秒打開玩家附近的。不要在打贏的當下一次全開：要載入每扇門的區塊，遊戲會卡 25 秒。
  - 不穩定標記是物品的資料元件；把物品放進 Vacpack 要用帶 `expiry` 的 `VacHotbar.tryInsert`，不然標記會掉。
  - 擾動時，區內地上的食物（每 tick 最多 16 個）和活著的成雞（`SRChickenEntity.checkUnstable`）也會變不穩定；到期時間跟著雞進出 Vacpack 和存檔。
  - 帶著不穩定的東西時，每 20～40 秒跳出一個（`popByItself`），也不能傳送。新增會傳送玩家的東西，要先問 `PrismaDisruptionManager.blocksTravel`；站著等的傳送台用 `PortalNetwork.step`，已經包含。
  - 四種不穩定外觀（水果、蔬菜、雞、plort）的圖示、貼圖和模型由 `docs/art_spec_v7/unstable/build_unstable.py` 產生，`--check` 只檢查。
  - 不穩定牆（`unstable_wall`）：相連的方塊是一整面膜，由 `client/render/UnstableFilm.java`＋著色器 `unstable_film` 畫，區塊重建時才重算，每面牆每幀只畫一次。
    - 方塊自己的模型是膜底下的安靜紫色；膜畫不出來時，牆還是看得到。底色和物品圖由 `docs/art_spec_v7/labyrinth/paint_unstable_wall.py` 產生。
  - 稜鏡核心本體（`prisma_core` 是心臟，`prisma_core_skin` 是看不見、撞得到的外皮）：淨化前濺開在大廳中間，淨化後變成浮在空中的圓核心（使用者 2026-12-27，圖 138）。放一次 `sr2_bld/core_hall_core.nbt` 就有整顆。心臟（`PrismaCoreBlockEntity`）每秒看一次 `ProgressionSavedData.isLabyrinthStabilized()`：該換樣子就照 `core_hall_core_after.nbt` 換掉外皮，把卡在裡面的玩家和生物放到旁邊，站在上面的玩家緩降；外皮缺了會補。不要另外放或拆外皮，拿掉心臟整顆就消失。還沒放進地圖。
    - 畫法：`client/render/PrismaCoreRenderer.java`＋著色器 `prisma_core`。兩個網格（`meshes/prisma_core_*.bin`）各放一次到顯示卡，每幀各一次畫完；只畫朝外的面，慢慢流動的顏色在頂點算（放在像素算時，站近看每幀多 3.5 毫秒）；顏色在 `materials.json` 的 `core_splashed*`、`core_calm*`，改色要兩邊一起改（有測試比對）。
    - 網格、外皮和藏著的光都由 `scripts/sr2/prisma_core_body.py` 產生，要改外形就改它再重跑（在 `core_hall_70.py` 之後）。拍照和量畫面時間：`MCSLIME_CAPTURE_STAGE=core_body`（`CoreBodyStage`）。
  - 彩虹火焰（SR2 的 PrismaBarrier）：`client/render/RainbowFlames.java`＋著色器 `rainbow_flames`，不放方塊。客戶端呼叫 `RainbowFlames.burn(清單)`，清單裡的火焰牆（`mechanic/disruption/FlameWall.java`：位置、方向、寬、高、弧度、種子）會燒起來，其他的熄掉。
    - 約 10 格以下畫成火舌，15 格以上畫成越高越淡的火簾。燒起來分三段：火星 1 秒、0.9 秒衝到頂、再從火色變成彩虹色（照使用者的 SR2 錄影）。
    - 位置在 `data/mcslime/labyrinth/flame_walls.json`（`FlameWalls`，伺服器和客戶端讀同一份），那一區亂流時才燒。五區共 192 面（SR2 的 204 面裡，12 面下面沒有我們的地板，沒放），由 `scripts/sr2/flame_walls.py` 從 SR2 場景檔產生：位置、方向、寬照 SR2 的 70%，腳底貼我們的地板，高度不超過天花板。改了建築的地板或位置就重跑它，`FlameWallsTest` 會查每面牆底下有沒有地板。
    - 規則在 `FlameBarrier`：碰到就彈回原本那一側、扣 1 顆心；10 秒內彈 3 次，就放行 3 秒（每個玩家分開算）。光束會被擋，史萊姆不擋。還沒有聲音。拍照：`MCSLIME_CAPTURE_STAGE=rainbow_flames`。
    - 改模組的著色器之後跑 `ShadersCompileTest`：不開視窗就能知道編不編得過。新增 pipeline 時，把它的 `onRegisterPipelines` 加進這個測試。
  - 迷宮穩定門（`labyrinth_stabilizing_gate`）：走得過去的大穩定門，圓環和前後兩個滾筒會一直轉。穿過圓環的玩家和掉落物都會做 `PrismaStabilizing.stabilize`。鎖寶藏室的薄膜是另一個方塊（`stabilizing_gate`），沒有改。
    - 一座 98 格：寬 9、前後 5、高 6，地板要平。蓋建築時用 `LabyrinthStabilizingGateBlock.cells(中間那格, 正面朝向)` 拿到每一格的狀態；中間那格是最底層的正中央，會轉的東西都由它的方塊實體畫。
    - 樣子由 `docs/art_spec_v7/labyrinth/build_stabilizing_gate.py` 產生（`--check` 只檢查）。格子表 `WIDE` 在產生器和方塊裡各有一份，要一起改；`LabyrinthStabilizingGateTest` 會核對。
    - 小號（`labyrinth_stabilizing_gate_small`，`LabyrinthStabilizingGateBlock.Small`）：同一座機器做成 0.698 倍，給天花板只有 4 格高的地方。54 格：寬 7、前後 5、高 4，放法一樣（`cells(中間那格, 正面朝向)`）。兩個大小不同的數字都在 `LabyrinthStabilizingGateBlock.Size`，產生器一次產生兩個大小，貼圖各畫各的（都是 16 texel／格）。拍照：`MCSLIME_CAPTURE_STAGE=stabilizing_gate_small`。
  - 整個都會發亮的物品：物品檔用 `"type": "mcslime:evenly_lit"`（`EvenlyLitItemModel`，每一面一樣亮，不多畫），模型的每個方塊加 `"light_emission": 15`（晚上也亮），兩個都要。活的不穩定母雞是 `SRChickenRenderer.GlowingHenModel`。
- `LabyrinthSlimeSpawner`：從 `McSlimeEvents` 的 level tick 呼叫。夜晚看主島時鐘。不穩定史萊姆帶 `mcslime.unstable` 標籤。
- `AnchorPointSource`：用 L1 的 `spawnAnchorsNear()` 當生成點。
  - Yolky 固定點取各區錨點排序後的中間那個，所以**錨點一變，位置就跟著變**。
- Shadow 史萊姆（`mechanic/ShadowProjectileHandler`）：鑽地 60 tick；放著 3600 tick 不管會消失（用存檔的遊戲時間算）；靠近 5 格內會驚動牠。
- 測試：`LabyrinthSpawningTest`、`AnchorPointSourceTest`，GameTest 是 `labyrinth_spawner_two_minutes`。

## 5. 迷宮光影（`client/dimension/`）
- **掛鉤**：在 `McSlimeClient` 約第 158–169 行。
- **維度設定**：`data/mcslime/dimension_type/grey_labyrinth.json`。
  - 用 custom_skybox、固定時間。
  - `cloud_color` 的 alpha 是 0，用來關掉原版雲。
- **LabyrinthAtmosphereState**：三層霧。
  1. 區域霧色，邊界 48 格混色。
  2. Prisma 干擾時的彩虹。
  3. 雲潛時的白霧。
- **LabyrinthSkyLighting**：只作用在 SKY 區（L6），乘上 `skyShare(x,z)`。`FOG_MAX_AMOUNT 0.5`，讓遠處的牆永遠透得出輪廓。
- **LabyrinthSkyDome**：只在 L6 畫漸層天空。pipeline 有 dome、雲海底板、雲片、星（加法混色）。
- **LabyrinthNight**：夜晚跟主島時鐘走，黃昏 11800→13600，黎明 22300→24000。
  - 午夜配色使用者說「維持這樣」，不要再改。
- **LabyrinthSoftLight** 加上 `LabyrinthSoftLightRenderer`：每區一組 Profile，用 post effect `assets/mcslime/post_effect/labyrinth_soft_light.json` 套上去。
  - 熔岩區用 v2：shadowDesat 0.35，只作用在 luma 0.22–0.38。
- **雲片**：`LabyrinthCloudLight`、`LabyrinthCloudTops`（256² 高度圖），shader 是 `labyrinth_cloud`。
  - 只畫在雲丘上，掃描範圍 y26–37、`MOUND_MIN_SURFACE 32`。L6 地形一改就要重新對。
- **星空**：`LabyrinthStars`，shader 是 `labyrinth_stars`。細星加約 3.4% 的彩色亮星。
- **光束**（`mechanic/beam/`、`RadiantBeamClient`、`RadiantBeamRenderer`）：
  - `RadiantBeamNetwork` 在伺服器端算，先走正前方（48 格，最多反射 8 次）。正前方沒有機關時，`BeamSnap` 才吸附旁邊的：左右各 20 度、16 格內、最近的優先、不穿牆、不回頭；投射器只從背面那一側接。
  - 單一光源可以指定照哪一格：`LightSourceBlockEntity.setAim`（存在光源的 `Aim`，記相對位置）。那時第一段走 `traceAimed`：任何方向、最遠 128 格，瞄準的格旁 2 格內的機關也接得上；其他光束和之後的反射都不變。玩家在光束 128 格內時，`keepLoaded` 會讓光源和沿路的區塊保持載入；沿路有沒載入的，光束維持原樣。謎題塔用它（`RisingRoute.SKY_PUZZLE_TOWER`），博物館主光束之後也要用。
  - 光束分維度存放，有變化才用 `SyncBeamsPayload` 傳給該維度的玩家；登入、換維度、重生時整份傳。
  - 畫法是一片面向玩家的帶子，不寫深度。**不要再疊第二片**：以前三層疊在同一平面上，會互相遮擋而閃動。
  - 「改良半透明」關著時（預設），光束看前面擋著什麼，分三段畫：前面沒有半透明東西的，在雲海之後畫，後面的雲和玻璃才不會蓋到它；前面只有半透明方塊或雲海的，在方塊之前畫；前面有裝置、火焰牆、圍欄或暗影史萊姆黑霧的，在裝置之前畫，不然會整段看不見。先後的號碼在 `LabyrinthSkyAndFogRenderer`（`SKY_BAND` 到 `BEAM_SPOTS`）和 `RadiantBeamRenderer.LAST`，一種貼圖一個號碼，不能共用：同一個號碼裡誰先畫，每次開遊戲都不一樣。整條先後由 `RadiantBeamDrawingTest` 守著。方塊、液體和自己畫東西的方塊（用它的 `getRenderBoundingBox`）會自動算進去；不是方塊的要自己加：不會動的（像火焰牆、圍欄）加在 `RadiantBeamRenderer.devices`，會動的（像暗影史萊姆的黑霧）加在 `look`。
  - 貼圖由 `docs/art_spec_v7/beam/build_beam.py` 產生（有 `--check`）。
  - 發射器、投射器、接收器的模型和貼圖由 `docs/art_spec_v7/labyrinth/build_beam_devices.py` 產生（有 `--check`）。投射器後面的玻璃球收光，前面的圓盤射光。光束的起點和終點是 `RadiantBeamNetwork` 裡的數字，改模型或改數字都要讓 `BeamDeviceModelsTest` 通過。
  - 投射器的 `lit` 只管外觀（亮＝金色球，沒光＝紅色球）。光到了由 `RadiantBeamNetwork` 點亮，之後投射器每 10 刻自己看還有沒有光，沒有就熄。不要改成在 `clearSource` 裡熄：區塊卸載時也會跑到那裡。
- **測試**：`Labyrinth{SkyLighting,Night,SoftLight,CloudLight,CloudTops,Stars}Test`。**改 shader 數值時，Java 對照要一起改。**
- 開關（只用環境變數）：
  - `MCSLIME_SOFT_LIGHT=0`、`MCSLIME_LAB_NIGHT=0`、`MCSLIME_CLOUD_SHEETS=0`、`MCSLIME_STARS=0`
  - `MCSLIME_CLOUD_DEBUG=1`：彩虹高度圖。這不是 bug。

## 6. 貼圖與模型
- **Skill**：`.claude/skills/minecraft-texture-crafter/SKILL.md`。
  - 檢核腳本：`inspect_vanilla_texture.py --kind …`、`inspect_model_uv.py`、`inspect_mob_texture.py`。
  - 原版 jar 在主 checkout 的 `build/moddev/artifacts/minecraft-patched-26.3.0.118.jar`，腳本會自動往上找。
- **新做的 3D 模型（工法 H）**：`tools/ssbrush_baker.py`。
  - 流程：白模 → `cull_hidden_faces` → `pack_unique_uvs` → `ScreenSpaceCanvas` 著色 → 寫回 UV。
  - 畫好後呼叫 `share_horizontal`，讓左右相鄰像素在短距離內共用顏色。
- **體素上色**：`docs/art_spec_v7/models/vanilla_paint.py`。範例是 `labyrinth_entry/build_windmill.py`、`build_capsule_lamp.py`。
- **生成腳本慣例**：
  - 一支腳本產生貼圖、模型、blockstate、item 定義。
  - 預設只輸出預覽到 `build/previews/<主題>/`，加 `--write` 才寫入。
  - 寫入前用 `backup_then()` 備份。
- **銅框（#136）**：參數化範例。
  - Python 端是 `docs/art_spec_v7/labyrinth/build_sky_bronze.py`（`WIDTH`，圓框、直段、圖示和天空區的銅邊），Java 端是 `block/BrassRingMath`（`RING_WIDTH`、`SIZES`），兩邊用同一個整數公式。`labyrinth_brass/paint_brass_frame.py` 只剩銅方塊那一族和 blockstate。
  - 要加新直徑，兩邊各加一項。要同直徑、不同寬度，加在兩邊的 `WIDE`（例：`labyrinth_brass_ring_d7w14`）。`BrassRingMathTest` 會比對兩邊。
  - 直條之間的轉角是 `LabyrinthBrassCornerBlock`。青銅方塊和鍍金迷宮磚用 `mcslime:bronze` 模型（`client/model/BronzeBlockModel`、`BronzeStrip`），細條的亮邊是 `client/model/TrimRims`，銅柵門上的符號牌是 `LabyrinthSymbolPlateBlock`，見 `models_textures.md` 的「通用的淡青銅」。
  - 弧端接到別的東西、弧接直腳，由 `client/render/BrassRingModels` 看隔壁方塊決定怎麼畫（說明在 `models_textures.md`）。
  - 大框是一格一個方塊，用 `cell` 屬性區分。
- **迷宮方塊慣例**：
  - `strength(-1, 3600000)`，不寫 loot table。
  - 加進 `vacpack_unmineable` 和 `blocks_motion_no_leaves` 兩個 tag。
- **手繪像素圖示的方法**（使用者稱讚過）：`docs/art_spec_v7/batch_e/sr2_icons.py`，形狀表加自動外框加 256 細節層。
- **SR2 參考圖**放在 `docs/art_spec_v7/references/<主題>/`，對照圖放在 `docs/collab/<主題>/`。
- **光輝版史萊姆**：和普通版同樣的形狀，只換顏色。換色表在 `client/render/RadiantColors`（從 SR2 的兩張圖示量出來），`DONE` 是已經做好的種類。
  - 要加一種：把名字加進 `DONE`，`SlimeBodyMesh.Style` 加一份 `X.radiant(…)`，貼圖用 `docs/art_spec_v7/slime_tex/paint_radiant_slimes.py` 產生。
  - 配件用手繪貼圖的（頂點是白色，例：虎斑的耳朵和尾巴），換色表染不了：同一支腳本再產生一張 `X_radiant.png`，`SlimeTraitMeshes.painted(…)` 選貼圖，`RadiantColorsTest.PAINTED` 加上名字。
  - 耳朵、尾巴、翅膀這些零件的顏色在頂點上，`SlimeTraitMeshes.geo` 送出去時換；`RadiantColorsTest` 保證普通版不受影響。
  - 特效在 `entity/slime/RadiantFx`（星星、射出的軌跡、撞到的痕跡、出生的光圈）和 `client/render/RadiantHalo`（身體外圈的彩虹光）。`RadiantFx.READY` 是特效已經做好的種類；Largo 要兩邊都在裡面才有。加獵手時記得：隱身時不能有星星。
- **焦油怪（Tarr）**：身體、臉、張嘴咬人、夜裡的邊光都在 `client/render/TarrMesh`，`ExtraEntityRenderers.TarrRenderer` 只決定位置、光和遠近。四種臉輪流變，每一隻的時鐘不同。
  - 貼圖 `textures/entity/slime/tarr_skin*.png` 由 `docs/art_spec_v7/slime_tex/paint_tarr_skin.py` 產生（有 `--check`）。拍照用 `MCSLIME_CAPTURE_STAGE=tarr_look`。

## 7. 音效
- **事件註冊**：`registry/McSlimeSounds.java`，用 `register("<id>")`。
  - id 前綴是 `entity|block|item|ui|ambient|player.mcslime.*`。
  - 玩具音效走 `toyHit()`，腳步聲走 `footstep(kind, material)`。
- **對照表** `assets/mcslime/sounds.json`：約 299 個 key，長音檔加 `"stream": true`。
  - 字幕翻譯放在兩個 lang 檔的 `subtitles.mcslime.*`。
- **音檔**：`assets/mcslime/sounds/<分類>/<名>_NN.ogg`。
- **客戶端**：
  - `ZoneAmbienceClient`：區域底噪。
  - `ZoneMusicClient`：配樂。
  - `WeatherAudioClient`：天氣。
  - `FootstepAudioClient`：腳步、跳、落地。
  - `EnvironmentAudioClient`：落水柱、滴水、熔岩。
  - `vacpack/VacPitchChain`：吸吐時每次升一個半音。
- **素材**：主 checkout 的 `sr2_resource/Assets/Audio/SFX/*.ogg`，約 2870 個檔案。
- **刻意保留原版的音效**：村民收購、焚化爐灰燼、樹汁和花蜜、規劃工具、陪伴模式切換、雲海救援、一般流水。
- **迷宮環境聲**（水管、燈、噴泉、水族箱）：`client/LabyrinthAmbienceClient` 照方塊標籤 `mcslime:ambience/*` 找來源。新的水管或燈把 id 加進標籤就會響；噴泉、水盆、水族箱放隱形的 `mcslime:labyrinth_sound`。做法和對照表在 `docs/collab/mechanism_sounds/MECHANISM_SOUNDS.md`。

## 8. 拍照工具（`src/devClient/java/…/client/StageCaptureHelper.java`，約 12000 行）
- stage 用 else-if 串接，每個 stage 有 setup 和 tick 兩段。
  - 鏡頭用 `setCamera(server,x,y,z,yaw,pitch)`。
  - 約 50 tick 後 `grab(mc,"名.png")`，最後 `mc.stop()`。
  - yaw：0 是南，90 西，180 北，270 東。
- 常用 stage：
  - `labyrinth_l1`：迷宮。用 `MCSLIME_SHOT_SETS="main,l6,zone:<arg>,strand,hopbeam,decor,sluice"` 串接多組，`MCSLIME_M4_MATCH` 用名稱 regex 挑鏡頭。
  - `story_anchors`：主世界故事結構。
    - `MCSLIME_CAPTURE_SEED=777`、`MCSLIME_CAPTURE_STORY_ONLY=7,9`
    - `MCSLIME_CAPTURE_FLOW=1`：拍走進門的流程。
    - `MCSLIME_STORY_ARCH_LEVEL=1`：拍門框正面水平照。
    - `MCSLIME_STORY_EXTRA="名@ex,ey,ez,ax,ay,az;…"`：最多 5 個固定鏡頭。
  - `labyrinth_sky_light`：光影。`MCSLIME_SL_SHOTS`、`MCSLIME_SL_TIME`（6000 中午、18000 午夜、12800 黃昏）。
  - `labyrinth_spawn`：L2。
  - `radiant_slimes`：光輝版和普通版並排，白天三個角度、晚上一個。
  - `radiant_fx`：光輝特效的短片（跳、落地、射出、撞牆、出生的光圈），遊戲停住、一刻存一張。
  - `radiant_beam`：光束的接上、打牆、射到空中，白天和晚上。
  - `aimed_beam`：指定目標的長光束（71 和 125 格），視野只開 5 個區塊，從兩端和側面看。
  - `puzzle_tower`：光束謎題塔解開，圓柱降下、銅門打開、光射到第一根柱子。
  - `beam_devices`：發射器、投射器、接收器近看：亮和不亮、八個方向、朝上射、手持和物品欄。
  - `review_steps`、`review_gameplaysounds`、`review_puzzlesounds`：音效。
- **鏡頭編號會因串接而位移，用名稱挑比較穩。**

## 9. 測試
- **單元測試**：`./gradlew.bat build` 約 4–5 分鐘，目前約 260 個。
- **迷宮主要測試**：`src/test/java/…/world/labyrinth/LabyrinthLayoutTest.java`。
  - 工具：`walk(start, mechsSolid)` 和 `walk(start, Set<Long> closed)` 做步行洪水填充（上 1 格、下 3 格），另有 `cellsOf(Mech)`、`standable`、`reached`。
- **GameTest**：`./gradlew.bat runGameTestServer`，log 要有 `All 60 required tests passed`。
