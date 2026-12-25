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
- **量子史萊姆的分身（qubit）**：現在的殘影只在畫面上，留在牠剛離開的位置，0.8 秒就淡掉。原作的分身會往牠面向的方向飄 5 秒、最多留 16 秒，焦躁到 20 就和分身互換位置，潑水會把分身全部清掉。目前瞬移是隨機落在 3 格左右內，做了分身之後要改成換到分身的位置。
- **Powderfall wave_arch 冰台階**：方案 B 和雪層平滑後，大冰浪（`TerrainKits.waveArch`，IceSculpture）的一格冰台階還在。要平滑得新增冰的半磚或樓梯方塊，要不要做等使用者決定。
- **Grey Labyrinth Portal 道具**：從 Conservatory 直接傳到天空平台 `PORTAL_LANDING`（−21,80,108）。還沒排。
- **雲的光影**：步驟 2（god rays）和步驟 3（raymarch 體積雲）只提過，使用者沒要求。
- **拍照的時鐘開關**：`labyrinth_l1` 的 L6 鏡頭不吃 `MCSLIME_SL_TIME`；要加的話在 L6_SHOTS 路徑讀它。
- **其他玩家的跳躍和落地聲**：沒有實作，只有本人聽得到。
- **Saber＋Mosaic 的 Largo**：使用者說之後再調（2026-12-18）。目前吻部是 Mosaic 主色深藍，配透明玻璃身體；身體是 Saber 模型貼 Mosaic 貼圖，外面再蓋一層磁磚花紋。見 `docs/collab/slime_traits/saber_v22_largo.jpg` 最右邊。
- **迷宮 Shadow plort 收集器（還沒放的 10 個）**：SR2 場景檔有 25 個 `ShadowPlortDial`，其中 3 扇是門、22 個是收集器。已放 12 個：
  - 熔岩 PottedLavaPlants；
  - 水道 GoldTeleporter 和 GreyLabyrinthPortal 藍圖；
  - 5 台暗門收集器（熔岩 1、溫室 4）；
  - 4 台升級藍圖收集器：TankBooster ×2、HeartModule、Regenerator，用通用藍圖系統 `RefineryBlueprints`，每張藍圖解鎖一階升級。
  下面這些等物品做出來再補（座標是 SR2 場景座標）：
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

- **圓門的聲音**：現在借用銅柵拱門的 `labyrinth_grate_door.move`（音高 1.2）。SR2 自己的 `door_laby_ornate_open_01`（6.49 秒）還沒放進模組，做好後先給使用者聽。
- **Prisma Plort 的取得流程**（使用者 2026-12-23）：程式做好了，還差：
  - 固定的穩定門：SR2 有 9 筆（天空 3、夢境 5、溫室 1），等那幾區重蓋時放。用 `labyrinth_stabilizing_gate`（2026-12-24 做好的大門，玩家能走過去；放法見 [STABILIZING_GATES.md](grey_labyrinth/STABILIZING_GATES.md)）。大門還差：待機的聲音（SR2 `stabilizinggate_idle`）、在遊戲裡看過。`stabilizing_gate` 預設的 `open=false` 是寶藏室的鎖，會擋玩家。
  - 不穩定傳送門的外觀：換成金環和金色光球了，還沒進遊戲拍照給使用者看。Nullifier 現在是代用模型，新外觀另開 PR；其他 Prisma 機關的材質也要重做。
  - 不穩定的水果、蔬菜、肉、plort 和不穩定的雞：各自的外觀都畫好了（`build_unstable.py`）。
  - 自己跳出來的間隔：wiki 只說「不定時」，暫定 20～40 秒一個（`PrismaDisruptionManager.POP_MIN_TICKS`／`POP_MAX_TICKS`）。
  - 玩家自己帶進迷宮的雞：沒找到 SR2 的證據，現在照樣會變不穩定；小雞和雞舍裡的雞不會。
  - 還長在植物上的食物：wiki 只說「地上的食物」，所以只有採下來時才會變。
  - 原版的地獄傳送門沒有擋。
  - 使用者 12-20 的 SR2 錄影另外看出兩個差異，還沒改：不穩定物品在 Vacpack 裡不會消失、落地後幾秒就消失（我們一律 60 秒）；不穩定的食物穿過穩定門不會變（我們會變回普通食物）。
  - 傳送門換到 2 顆的機率：wiki 沒寫，暫定 25%（`PrismaStabilizing.PORTAL_DOUBLE_CHANCE`）。
  - 彩虹火焰（SR2 的 PrismaBarrier）：會彈開玩家、扣 1 顆心、擋光束，彈 3 次放行 3 秒（次數和秒數是暫定的，使用者可以改）。塔 C 和水工廠庭院放上迷宮地圖後，要把名字加進 `FlameWalls.ON_THE_MAP` 才會燒。還缺：真人在遊戲裡碰一次、燒著和熄滅的聲音、其他 195 處（建築蓋好再加；SR2 的 208 處位置在協調 session 的共用筆記）。史萊姆在 SR2 會不會被擋：不確定，先不擋。

## 沒驗證到
- **泥土類腳步聲**：在遊戲裡沒實際播到。
- **兩個循環音**：`waterfall_loop.ogg`、`lava_fall_loop.ogg` 只量過接縫，沒用耳朵聽。
- **#52 的事件**：只在測試場景裡逐一播過，沒在實際玩法中觸發。
- **星空 v3 的黃昏**：沒有單獨重拍。
- **彩虹平原果園的葉子**：#260 的葉子讓樹林那段每幀多約 1.7 ms（main 9.5、#260 11.2；Intel 內顯、視距 12）。最可能是遠處果樹葉子的面從約 22 萬變 32 萬，還沒證明。

## 可以清的技術債
- 舊的 partner 協作文件和腳本（`GOAL.md`、`PROGRESS.md`、`PROJECT_SPEC_FOR_PARTNER_AI.md`、`PARTNER_*`、`scripts/collab/`、`.githooks/post-commit`）：已經被 CLAUDE.md 取代，之後可以整批刪除。

## 水工廠第 4b 棟（下層隧道 B）
- **按按鈕升起的步道**：平常沒有路，坑是空的。升起後要放的 2101 格寫在 `ww_lower_b_mechs.json` 的 `mechs` → `risen`。會動的程式和長路那兩座按鈕升起的石橋用同一套，還沒做。
- **天花板按鈕**：只有外觀，在圓弧零件裡，按了沒有反應。和步道一起做。

## 水工廠第 4c 棟（下層隧道 C）
- **只離線檢查過**：編譯、單元測試、GameTest、遊戲畫面都還沒跑（2026-12-25）。
- **漩渦窗外面**：已經改成中央涼亭（第 7 棟）的窗廊，原本那片海拿掉了。
- **12 號門（不穩定牆）、雕像間歇泉**：位置寫在 `ww_lower_c_mechs.json`，會動的程式還沒接。

## 水工廠主塔（第 5 棟）
- **只離線檢查過**：編譯、單元測試、GameTest、遊戲畫面都還沒跑（2026-12-25）。
- **會動的東西還沒做**：四扇水閘的下片、塔心三段、出口會伸出來的平台。水閘先都開著。位置寫在 `ww_tower_mechs.json`。
- **14 號門（Batty 的寶石門）**：門洞是 7×8，現在沒有這個尺寸的寶石門，先空著。門上的雕像、南側小室的斷牆也還沒做。
- **屋頂**：SR2 往上看不到頂，先封在 y 138。

## 水工廠上層隧道＋上層通道（第 6 棟）
- **只離線檢查過**：編譯、單元測試、GameTest、遊戲畫面都還沒跑（2026-12-25）。
- **稜晶裝置 2 的 8 片簾幕**：還沒放，位置寫在 `ww_upper_mechs.json`。
- **大廳北側的天花板在 y 96**（SR2 約 99）：上面就是主中庭樓上的地板，已經蓋好了。
- **還沒做**：天花板掛的銅工具、牆上的大弧形鋼條、隧道北牆下通往中央涼亭的水管。

## 水工廠中央涼亭（第 7 棟）
- **只離線檢查過**：編譯、單元測試、GameTest、遊戲畫面都還沒跑（2026-12-25）。
- **7 號符文門、8 號寶石門**：門洞留好了，門板和按鈕還沒接。位置寫在 `ww_pavilion_mechs.json`。
- **還沒做**：南牆兩端的大圓弧撐牆、樹珊瑚。SR2 三根彎來彎去的粗管先做一根直的。
- **圓拱零件**：這一棟多了 3159 個（全部 12402 個），載入時間還沒量。

## 水工廠鋼之聖所（第 8 棟）
- **只離線檢查過**：編譯、單元測試、GameTest、遊戲畫面都還沒跑（2026-12-25）。
- **還沒做**：走廊的 5 道流沙、2 段欄杆、圓廳往走廊的小台階。SR2 沒有錄影，照模型做，水和玻璃的顏色是推測的。
- **水族箱**：水封在玻璃後面，玩家碰不到。背牆是淺藍色的零件，因為從玻璃看進去，水本身沒有顏色。
- **圓拱零件**：這一棟多了 1312 個（全部 13714 個），載入時間還沒量。
