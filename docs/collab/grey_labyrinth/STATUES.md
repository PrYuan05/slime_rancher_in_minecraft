# 灰色迷宮的史萊姆雕像：哪裡放哪一座

2026-12-22 從 SR2 的場景檔整理。使用者：「你應該知道哪裡要放哪個slime plort statue要記錄好」。

- **SR2 座標**和錄影時左下角的 Labyrinth;x;y;z 相同。有機關可核對的 14 個場景檔，換算都對過（機關表的座標全部吻合）。
- **mod 座標**用天空區的換算：x = sr2x − 1378，y = sr2y + 27，z = −1039 − sr2z（1:1）。只有天空區（Hub）保證適用，別區的搬移量由各區自己決定，所以只列 SR2 座標。
- 種類是看雕像身上寶石的材質（`plort<種類>Base`），不是看節點名稱。

## 1. 要丟寶石的雕像（`mcslime:plort_statue`，RequiredSpecies 填種類）

- 朝向從場景檔的節點方向算，取八方位，北是 SR2 座標 z 變大的方向；Shadow、Twin 算出來都朝西，和已定位的兩座相同。
- 「開什麼」：SR2 素材裡沒有雕像和門的連線資料。沒有錄影或筆記佐證的一律寫「未確認」，後面的門只是最近的一扇，當線索用。

| 要丟的寶石 | 哪一棟／哪一區 | SR2 座標 | 朝向 | 開什麼 | 出處 | 我們的狀態 |
|---|---|---|---|---|---|---|
| **Twin** | 塔 E 塔頂內側（Hub_Tower_E） | (1327, 99, -1131) | 西（朝塔心） | 和 Shadow、Sloomber 一起開塔 D 的寶石門 (1469, 88, -1057) | 場景檔 Hub_C `PlortSwitch_twin`＋錄影（使用者的塔 E 截圖）；開門：天空區路線筆記 | **已放**，mod (-55, 125, 91)，朝西，Scale 6.0、Shift -0.3、Tilt 39 |
| **Shadow** | 塔 C 塔頂（Hub_Tower_C） | (1374, 115, -1054) | 西 | 同上，三座一組 | 場景檔 Hub_C `PlortSwitch_shadow`；開門：天空區路線筆記 | **已定位**，mod (-4, 142, 14)，朝西，Scale 3.0 |
| **Sloomber** | 塔 A 上層（場景檔歸在 Hub_MainBridge） | (1468, 125, -1098) | 東（會旋轉，這是場景檔裡的初始方向） | 同上，三座一組 | 場景檔 Hub_C `PlortSwitch_sloomber`；開門：天空區路線筆記 | **已定位**（主橋 70%），mod (62, 137, 47)，朝東，Scale 4.3、Shift 0.5 |
| **Rock** | Waterworks 上層通道（WaterWorks_UpperPassage） | (1159, 66, -1410) | 南 | 未確認。最近的 plort 門 `objLabyrinthPlortDoor02Small` (1159, 53, -1404)，14 格；節點名稱帶 TowerDoor | 場景檔 StrandEntrance `PlortSwitch_rock_TowerDoor` | 不在天空區，還沒對位 |
| **Boom** | Waterworks 下層隧道（WaterworkLowerTunnels） | (1215, 31, -1301) | 東北 | 未確認。最近的 plort 門 `objLabyrinthPlortDoor01_waterworks` (1222, 29, -1307)，9 格；和 Angler 那座一左一右 | 場景檔 StrandEntranceMain_B `PlortSwitch_boom` | 不在天空區，還沒對位 |
| **Angler** | Waterworks 下層隧道（WaterworkLowerTunnels） | (1228, 31, -1301) | 西北 | 未確認。最近的是同一扇門 (1222, 29, -1307)，9 格；要不要兩座都餵也未確認 | 場景檔 StrandEntranceMain_B `PlortSwitch_angler_Waterworks` | 不在天空區，還沒對位 |
| **Batty** | Waterworks 主塔（WaterworksTowerMain） | (1268, 58, -1435) | 東 | 未確認。最近的 plort 門 `objLabyrinthPlortDoor02Small` (1266, 50, -1435)，8 格 | 場景檔 StrandEntranceMain_B `PlortSwitch_batty` | 不在天空區，還沒對位 |
| **Rock** | Lava Depths 稜晶大廳（LavaPrismaMainRoom） | (1760, 79, -1154) | 西 | 未確認。節點名稱和門 `objLabyrinthPlortDoor01Small_FinalDoor` (1767, 66, -1155) 都叫 FinalDoor，15 格 | 場景檔 ValleyEntrance `PlortSwitch_rock_FinalDoor` | 不在天空區，還沒對位 |
| **Rock** | Lava Depths 入口走廊（MainEntranceCorridor） | (1806, 65, -1142) | 東 | 未確認。最近的 plort 門 `objLabyrinthPlortDoor01Small (2)` (1811, 66, -1155)，14 格 | 場景檔 ValleyEntrance `PlortSwitch_rock_A` | 不在天空區，還沒對位 |
| **Rock** | Lava Depths 岩漿階層（LavaTiers_PlortStatuteB） | (1811, 49, -1168) | 北 | 未確認。附近的 plort 門有 (2) (1811, 66, -1155) 21 格、(1) (1786, 66, -1155) 33 格 | 場景檔 ValleyEntrance `PlortSwitch_rock_B` | 不在天空區，還沒對位 |
| **Boom** | Lava Depths 入口房（EntranceRoom） | (1912, 71, -1109) | 東北 | 未確認。節點名稱帶 terrariumtunnel，和門 `objLabyrinthPlortDoor02Small_terrarium_tunnel` (1919, 63, -1112) 對得上，11 格 | 場景檔 ValleyEntrance `PlortSwitch_boom_terrariumtunnel` | 不在天空區，還沒對位 |
| **Boom** | Lava Depths 火河（LFireRiver） | (1930, 48, -1050) | 西 | 未確認。60 格內沒有 plort 門 | 場景檔 ValleyEntrance_B `PlortSwitch_Underground` | 不在天空區，還沒對位 |
| **Hunter** | Terrarium 叢林通道（Jungle_OvergrownPassage） | (1950, 142, -845) | 東 | 未確認。最近的 plort 門 `objLabyrinthPlortDoor01Small` (1951, 140, -854)，9 格 | 場景檔 Terrarium_JungleGlacier `PlortSwitch_hunter` | 不在天空區，還沒對位 |
| **Angler** | Terrarium 冰河走廊（GlacierHallway） | (2145, 166, -857) | 南 | 未確認。最近的 plort 門 `objLabyrinthPlortDoor01Small (1)` (2145, 155, -856)，11 格 | 場景檔 Terrarium_JungleGlacier `PlortSwitch_angler` | 不在天空區，還沒對位 |

### 擺法（傾斜和大小）

使用者 2026-12-22：「連plort statue的擺放也要調整喔」。角度從場景檔節點量的，正數是往前低頭；縮放 1 的本體約 3.1 格寬、2.7 格高。

| 雕像 | 傾斜 | 縮放 | 樣子 |
|---|---|---|---|
| Twin（塔 E） | 低頭 39° | 1.95 | 嵌在牆裡往塔心看 |
| Rock FinalDoor | 低頭 35° | 1.50 | 傾斜，低頭往下看 |
| Angler（Terrarium 冰河走廊） | 低頭 21° | 1.50 | 傾斜 |
| Batty | 低頭 16° | 1.00 | 傾斜 |
| Rock TowerDoor | 低頭 12° | 1.27 | 傾斜 |
| Rock B | 後仰 4°，整體歪 7° | 1.00 | 有點歪 |
| Rock A、Boom 入口房、Hunter | 歪 2–3° | 1.00 | 幾乎正放 |
| Sloomber | 0° | 1.89 | 正放，旁邊有石頭、花、藤蔓 |
| Boom 火河 | 0° | 1.11 | 正放 |
| Shadow、Angler 和 Boom（Waterworks 下層隧道） | 0° | 1.00 | 正放 |

`Tilt` 已填：塔 E 的 Twin 39；Waterworks 往天空的門 Rock 12、Batty 16；Lava 往天空的門三座 Rock 依序 35（FinalDoor）、0（A）、-4（B）；其他正放。地圖資料的第七欄就是角度（`LabyrinthLayout.statues`）。Lava 入口吐岩漿的 Boom 往前移 0.4，嘴唇剛好碰到岩漿。其他區的雕像對位時再照表填，填的時候注意（數字來自材質與模型 session）：

- Lava 往天空的門第 1 座 Rock（FinalDoor）：使用者 2026-12-22「維持35杜但也要變大」。放大到 4.9 倍（SR2 本體 3.22 格 × 1.5，我們的本體 0.98 格），從地上的台座移到後面 4 格高的岩台邊緣，低頭 35° 往下看，後面用洞穴石墊高，半埋在石頭裡。其他三座大小不變。已進遊戲拍照確認：沒有卡進牆，離門約 18 格，不擋路。
- 只能前後傾，沒有左右歪，所以 Rock B 只填後仰 4°。範圍 -90～90。
- 表裡的縮放是 SR2 節點的，不能直接當 `Scale`。`Scale` 1 的身體寬 0.98 格，SR2 縮放 1 約寬 3.2 公尺，1 公尺 1 格時 `Scale` 約是縮放 × 3.3，上限 6（Twin 算出來 6.4，所以填 6）。
- 雕像繞自己的中間轉（腳底上方 0.42 × Scale），低頭後前下緣會低於方塊底面：Twin 低 0.84 格，其他四座低 0.08–0.21 格（那四座是用 SR2 縮放當 Scale 算的，換算後要重算）。
- 傾斜的雕像在嘴的位置接寶石，範圍是嘴中心各方向 0.5 + 0.2 × Scale 格，嘴前面要留空。右鍵餵和看著雕像出現的提示仍然認方塊本身，方塊被牆完全包住就沒作用。

- Sloomber、Shadow、Twin 三座都餵過，塔 D 的寶石門才開（SR2 (1469, 88, -1057)），門後是開關室。「三座一組」出自天空區路線筆記（12-21）；使用者確認過的是「開關房要從塔 D 開啟後的寶石門走進去」。
- `zoneLabyrinth2/cellEmpty` 還有一座 `PlortSwitch_rock`，看起來是舊測試場景，不用做。
- SR2 的迷宮場景檔裡**沒有** Hyper、Puddle、Tabby 的寶石雕像。

### 地圖已照 SR2 改（使用者 2026-12-22：「不同的地方都照 SR2 改」）

| 地方（`LabyrinthLayout.java`） | 原本 | 現在 |
|---|---|---|
| Waterworks 往天空的門 | Angler、Puddle、Tabby | Rock、Boom、Angler、Batty，四座都要餵 |
| 大道裝飾（不擋門） | Twin、Sloomber、Hyper | Twin、Sloomber、Shadow |
| Lava 入口吐岩漿的雕像（不擋門） | Tabby | Boom；SR2 的 `PlortSwitch_boom_terrariumtunnel` 旁邊就是岩漿流 |
| Lava 往天空的門 | Rock ×3、Boom ×1 | 不變；加上入口那座，合計 Rock ×3、Boom ×2，和 SR2 相同 |

種類和數量照 SR2；位置和「哪座開哪扇門」還是我們自己的一扇門一組，因為 SR2 各座開哪扇門未確認。

## 2. 其他特殊雕像（不丟寶石）

Ringtail 的節點叫 `nodeRingtailStatueTrigger`，看名稱是觸發點，實際怎麼觸發、有什麼作用**未確認**。

| 種類 | 地方 | SR2 座標 |
|---|---|---|
| Ringtail 石像 | Waterworks | (1154, 56, -1365) |
| Ringtail 石像 | Dreamland 燈塔涼亭 | (854, 186, -1005)、(902, 175, -928)、(915, 180, -990) |
| Ringtail 石像 | Garden Wing 入口 | (1087, 149, -789)、(1089, 147, -771) |
| HappyStatue（起始生成點） | 塔 B | (1385, 64, -1152) |

## 3. 純裝飾的圓石雕史萊姆（不用丟寶石）

方塊 `mcslime:ruin_slime_statue_<表情>`：16 個方向，方塊實體的 `Scale` 是寬度（格，0.25–8），`Tilt` 是往前低頭的角度（-90–90）。碰撞箱只有一格，大的要在肚子裡另外放 `minecraft:barrier`。

| SR2 模型 | 方塊 | 在 SR2 的數量 |
|---|---|---|
| `ruinSlimeStatue01` | `ruin_slime_statue_laughing`（大笑） | 42 |
| `ruinSlimeStatue02` | `ruin_slime_statue_smiling`（微笑） | 31 |
| `ruinSlimeStatue03` | `ruin_slime_statue_sleeping`（睡著） | 24 |
| `ruinSlimeStatue04` | `ruin_slime_statue_startled`（驚訝） | 17 |
| `ruinSlimeStatue05` | `ruin_slime_statue_shattered`（破損） | 2 |
| `ruinSlimeStatue06` | `ruin_slime_statue_cracked`（裂痕） | 15 |

`ruinSlimeStatue06B` 只是一塊碎片，沒有做。

### 放法（方塊狀態 `pose`）

使用者 2026-12-22：「因他是鑲嵌在牆壁上方所以你的雕像可能也要做各種不同放置方式的樣子」。SR2 迷宮場景檔裡完整的石雕有 135 座（含測試場景 4 座）：57 座正放（傾斜 10° 以內），71 座歪著（11–60°，半埋在石頭或牆裡），6 座幾乎仰躺，1 座頭下腳上。

| `pose` | 樣子 | 手放的方法 |
|---|---|---|
| `floor` | 正放在地上 | 點地板 |
| `sunk` | 往後仰 18°，底部約四分之一埋進地裡 | 蹲著點地板 |
| `wall` | 半顆嵌在牆裡，低頭 35° 往下看（塔 E 那四座是 30–53°） | 點牆壁 |
| `ceiling` | 頭下腳上，底部貼天花板 | 點天花板 |

- `Tilt` 會再加在放法的角度上，所以仰躺用 `floor` 加 `Tilt` -75 就行。
- 塔 E 的四座是方塊放在牆裡、用 `Tilt` 低頭（`pose=floor`），位置照 SR2，不用改。

### 每一座的位置（SR2 座標，共 131 座）

| 場景 | cell | 雕像 |
|---|---|---|
| StrandEntrance | WaterWorks_EntryCooridor | 微笑 (989, 35, -1288)；微笑 (989, 40, -1288)；微笑 (995, 35, -1289)；微笑 (995, 40, -1290)；微笑 (1000, 40, -1293)；微笑 (1004, 35, -1298)；微笑 (1004, 40, -1298)；微笑 (1006, 35, -1304)；微笑 (1006, 40, -1304)；驚訝 (1000, 36, -1293) |
| StrandEntrance | WaterWorks_UpperPassage | 微笑 (1126, 67, -1428)；驚訝 (1129, 62, -1451) |
| StrandEntrance | WaterworksEntryStrand | 裂痕 (972, 64, -1266) |
| StrandEntranceMain_B | StrandEntry_TowerHubConnectionB | 大笑 (1441, 97, -1435)；破損 (1441, 91, -1435) |
| StrandEntranceMain_B | WaterWorks_LowerTunnels_B | 微笑 (1229, 31, -1250) |
| StrandEntranceMain_B | WaterWorks_LowerTunnels_C | 微笑 (1260, 28, -1299) |
| StrandEntranceMain_B | WaterworksTowerMain | 睡著 (1269, 70, -1434) |
| ValleyEntrance | EntranceRoom | 大笑 (1899, 69, -1124)；睡著 (1905, 66, -1116)；驚訝 (1922, 43, -1093)；裂痕 (1906, 60, -1126) |
| ValleyEntrance | LavaPrismaMainRoom | 大笑 (1678, 88, -1155) |
| ValleyEntrance_B | FloorSwitchRoom | 大笑 (1876, 63, -1071)；睡著 (1882, 66, -1073)；驚訝 (1883, 61, -1079) |
| ValleyEntrance_B | LavaExtractors | 大笑 (1701, 63, -963)；大笑 (1705, 64, -949) |
| CorePath | GoldenPath | 微笑 (1454, 25, -806)；微笑 (1468, 26, -793) |
| CorePath | StoneBridges | 大笑 (1430, 61, -526)；大笑 (1439, 76, -493)；大笑 (1453, 70, -527)；大笑 (1464, 66, -494)；大笑 (1464, 87, -482)；大笑 (1471, 60, -545)；大笑 (1485, 75, -497)；大笑 (1500, 58, -511)；大笑 (1506, 51, -603)；大笑 (1514, 55, -603)；大笑 (1529, 51, -624)；微笑 (1427, 64, -520)；微笑 (1470, 64, -497)；驚訝 (1426, 71, -527)；裂痕 (1458, 63, -497)；裂痕 (1514, 44, -616) |
| CorePath | TheGoldenBell | 大笑 (1455, 42, -926)；大笑 (1469, 43, -968)；大笑 (1483, 42, -926) |
| CorePath | _PathtoTheCORE | 大笑 (1420, 42, -927)；驚訝 (1416, 31, -937) |
| Dreamland | SkyBridges_MainCourtyard | 裂痕 (1184, 102, -825) |
| Dreamland_B | SkyBridges_LighthouseLanding | 微笑 (879, 162, -858)；驚訝 (911, 150, -879) |
| Dreamland_B | SkyBridges_LighthouseLanding_NadoRocks | 大笑 (920, 184, -889)；大笑 (958, 194, -911)；睡著 (898, 178, -878)；睡著 (927, 198, -918)；睡著 (955, 145, -914)；驚訝 (957, 206, -944)；裂痕 (913, 180, -877)；裂痕 (951, 166, -933)；裂痕 (952, 173, -928) |
| Dreamland_B | SkyBridges_LighthouseMidTower | 大笑 (956, 172, -837)；微笑 (944, 149, -834)；睡著 (942, 173, -825)；睡著 (942, 175, -833)；睡著 (943, 175, -827)；裂痕 (961, 164, -829) |
| Dreamland_B | SkyBridges_Lighthouse_Pavilion | 微笑 (871, 149, -973)；睡著 (871, 149, -994) |
| Dreamland_B | SkyBridges_LostLighthouse | 睡著 (737, 162, -794) |
| Dreamland_B | SkyBridges_TheMaze_SmallRoom | 驚訝 (920, 132, -1070) |
| Dreamland_B | SkyBridges_TheRotunda | 睡著 (946, 154, -941) |
| Dreamland_B | Skybridges_TheMaze | 大笑 (819, 148, -1058)；微笑 (832, 153, -1039)；睡著 (816, 153, -1039) |
| Dreamland_C | GardenWing_BigPipesRoom | 大笑 (949, 159, -522) |
| Dreamland_C | GardenWing_PathB | 大笑 (1067, 125, -491)；大笑 (1081, 125, -498)；微笑 (1074, 125, -493)；微笑 (1084, 125, -505)；睡著 (1042, 125, -524)；驚訝 (1052, 125, -518)；裂痕 (1072, 124, -508) |
| Dreamland_C | GardenWing_TerraceOfClouds | 大笑 (931, 124, -448)；睡著 (927, 120, -448)；裂痕 (929, 122, -445) |
| Dreamland_C | GardenWing_WindFarm_Temple | 大笑 (731, 200, -428)；微笑 (748, 200, -402)；睡著 (731, 200, -422)；驚訝 (743, 201, -412)；裂痕 (733, 200, -425) |
| Hub | HubPrismaRoom | 大笑 (1433, 88, -1238)；大笑 (1433, 88, -1237) |
| Hub | Hub_Tower_B | 微笑 (1403, 63, -1144)；睡著 (1399, 64, -1146)；驚訝 (1396, 66, -1148) |
| Hub_B | DreamlandPathway | 大笑 (1227, 102, -1037)；微笑 (1214, 96, -1054) |
| Hub_C | HubSwitchRoom | 大笑 (1484, 147, -977)；微笑 (1454, 147, -977)；睡著 (1447, 141, -969)；睡著 (1487, 141, -971)；裂痕 (1450, 141, -972) |
| Hub_C | Hub_Tower_D | 裂痕 (1464, 140, -1037)；裂痕 (1475, 140, -1036) |
| Hub_C | Hub_Tower_E | 大笑 (1303, 99, -1145)；大笑 (1303, 99, -1116)；驚訝 (1318, 99, -1116)；驚訝 (1319, 99, -1145) |
| Terrarium_Entry | Terrarium_HallsOfLore | 大笑 (1876, 149, -805)；微笑 (1877, 150, -806)；睡著 (1876, 148, -806)；睡著 (1876, 151, -805)；破損 (1876, 149, -805) |
| Terrarium_FoyerGazebo | Terrarium_DiscordantSwitchSecret | 大笑 (2082, 153, -715) |
| Terrarium_JungleGlacier | Terrarium_GoldRoom | 大笑 (1923, 139, -1032)；微笑 (1922, 134, -1031)；睡著 (1930, 139, -1033)；驚訝 (1928, 134, -1032) |
| Terrarium_JungleGlacier | Terrarium_JunglePlayroom_Experiments | 大笑 (2048, 164, -980)；微笑 (2050, 165, -976)；睡著 (2045, 164, -986)；驚訝 (2049, 165, -971) |
| Terrarium_JungleGlacier | Terrarium_TheJunglePlayroom | 大笑 (2019, 167, -911)；大笑 (2036, 180, -941)；微笑 (2006, 161, -900)；微笑 (2041, 179, -942)；睡著 (2021, 174, -920)；驚訝 (2028, 182, -931) |

塔 E 的四座（Hub_C / Hub_Tower_E）已經放進 `tower_e.nbt`：大笑 ×2、驚訝 ×2，寬約 5.1 格，低頭 30–53 度。
