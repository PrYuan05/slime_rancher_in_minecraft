# 待辦與待確認（OPEN_ITEMS）

2026-12-14 由六份交接筆記彙整。做完一項就刪掉那一行，新的待辦加在對應的段落。

## 等使用者決定
- **音效試聽**：#51、#52 已經合了，但使用者還沒聽過。
  - #51：腳步、跳躍和落地、瀑布、岩漿瀑布、滴水、岩漿冒泡。
  - #52：母雞、小雞、作物、影子史萊姆、焦油增生、噴射背包、玩具、磷光史萊姆。
- **ALl5YeG1MZw 查證的待確認項**：
  - 2047–2050 秒的紅棕長板是什麼？目前標「不確定」，建議不要當風車做。
  - 跳台是懸空圓盤，還是粉色板往上爬？
  - 神殿圓頂的直徑：沒入鏡。
  - 塔 B 旁邊的紅色瀑布是岩漿還是紅水？
- **殘留 worktree 和主 checkout 的未提交檔案**：
  - 已合併分支留下的 worktree：brass-frame、entry-*、ember-*、lab-bricks、models-*、capture-*、play-all、l6-* 等。
  - 主 checkout 裡有 8 張作物貼圖顯示 M，另有大量 `??` 檔，都不是 Claude 改的。
  - 要不要清，由使用者決定。
- **假玩家踩 home portal**：`HomePortalBlockEntity` 對假玩家（別的模組的自動化 FakePlayer）只改座標，不跨維度。所以夥伴傳送台在別的維度時，假玩家會被放到那個座標，卻還留在原本的 level。這是刻意避免 FakePlayer 跨維度出問題，要不要改由使用者決定。

## 沒做完的功能
- **Powderfall wave_arch 冰台階**：方案 B 和雪層平滑後，大冰浪（`TerrainKits.waveArch`，IceSculpture）的一格冰台階還在。要平滑得新增冰的半磚或樓梯方塊，要不要做等使用者決定。
- **Grey Labyrinth Portal 道具**：從 Conservatory 直接傳到天空平台 `PORTAL_LANDING`（−21,80,108）。還沒排。
- **雲的光影**：步驟 2（god rays）和步驟 3（raymarch 體積雲）只提過，使用者沒要求。
- **拍照的時鐘開關**：`labyrinth_l1` 的 L6 鏡頭不吃 `MCSLIME_SL_TIME`；要加的話在 L6_SHOTS 路徑讀它。
- **其他玩家的跳躍和落地聲**：沒有實作，只有本人聽得到。
- **迷宮 Shadow plort 收集器（還沒放的 18 個）**：SR2 場景檔有 25 個 `ShadowPlortDial`，其中 3 扇是門、22 個是收集器。已放 4 個：熔岩 PottedLavaPlants、水道 GoldTeleporter、熔岩和溫室的暗門各 1。下面這些等條件滿足再補（座標是 SR2 場景座標）：
  - 等使用者決定要不要做通用藍圖系統（SR2 給的是藍圖，我們的升級是在精煉廠直接做）：
    - TankBooster：StrandEntrance（132,47,−907，SecretGateA 底下）、ValleyEntrance_B（−1076,67,−1081）。
    - HeartModule：ValleyEntrance（−275,49,−1367）。
    - Regenerator：Dreamland_C（−102,201,−552）。
  - 等物品做出來（我們還沒有）：
    - WallLighting：StrandEntrance（375,54,−788）。
    - PowerCore：StrandEntranceMain_B（−579,37,−1538）。
    - Aquarium：StrandEntranceMain_B（−693,80,−1572）。
    - LavaFountain：ValleyEntrance（−271,87,−1310）。
    - AncientPurpleOak：Dreamland（−556,155,−696）。
    - GoldTwistedTree：Dreamland_B（−147,186,−924）。
    - PowerInjector：Dreamland_B（−162,150,−1115）。
    - StabilizerFlag：Dreamland_B（−346,155,−1079）。
    - AnglerFountain：Hub_B（−483,104,−1130）。
    - YoungCedaroak：Hub_C（−756,99,−1182）。
  - 等光影 session 的藍圖物品 `mcslime:grey_labyrinth_portal_blueprint` 合進 main：GreyLabyrinthPortal，Hub_C（−955,121,−1223），放水道。
  - 溫室還差 3 個暗門收集器（Terrarium_FoyerGazebo 1、JungleGlacier 2）：目前的溫室布局找不到夠厚的牆可以挖暗房，下一個 PR 一起處理。
- **迷宮 Shadow 門還差 2 扇（SR2 3 扇門裡的另外兩扇）**：溫室 JungleGlacier 那扇（−431,136,−1481）、Hub 那扇（−301,64,−941，Hub 對應我們的水道中央）。下一個 PR 做。

## 沒驗證到
- **泥土類腳步聲**：在遊戲裡沒實際播到。
- **兩個循環音**：`waterfall_loop.ogg`、`lava_fall_loop.ogg` 只量過接縫，沒用耳朵聽。
- **#52 的事件**：只在測試場景裡逐一播過，沒在實際玩法中觸發。
- **星空 v3 的黃昏**：沒有單獨重拍。

## 可以清的技術債
- 舊的 partner 協作文件和腳本（`GOAL.md`、`PROGRESS.md`、`PROJECT_SPEC_FOR_PARTNER_AI.md`、`PARTNER_*`、`scripts/collab/`、`.githooks/post-commit`）：已經被 CLAUDE.md 取代，之後可以整批刪除。
