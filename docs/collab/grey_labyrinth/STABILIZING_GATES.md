# 灰色迷宮的穩定門在哪裡

2026-12-22 從 SR2 場景檔整理。使用者：「還有穩定門的位置也要記得」。座標換算和 [STATUES.md](STATUES.md) 相同。

## 1. 穩定閘門（擋路的門，SR2 `StabilizingGate`）

SR2 迷宮一共 8 座。朝向是節點的正面，門前後一樣，所以反方向也通。尺寸大約是「縮放 1.3 ＝ 門環 7–8 格高」。

| 哪裡 | 場景／cell | SR2 座標 | 朝向 | 縮放 | 我們的狀態 |
|---|---|---|---|---|---|
| **塔 B 入口門洞** | Hub / Hub_Tower_B | (1392, 64, -1136) | 東南（127°） | 1.06 | `tower_b_mechs.json` 有記，mod (14, 95, 97)；**方塊還沒放進地圖** |
| **開關室** | Hub_C / HubSwitchRoom | (1485, 139, -954) | 西南（226°） | 1.3 | 開關室還沒定位；換算 mod (107, 166, -85) |
| **塔 C 下層** | Hub_C / Hub_Tower_C | (1362, 74, -1034) | 西西南（242°） | 1.33 | `tower_c_mechs.json` 有記，mod (-16, 105, -5)；**方塊還沒放進地圖** |
| **夢境：小塔 A** | Dreamland / SkyBridges_SmallTowerA | (1141, 175, -873) | 西（270°） | 0.96 | 不在天空區，還沒對位 |
| **夢境：穩定塔 B** | Dreamland_B / SkyBridges_StabilizerTowerB | (794, 173, -700) | 南（174°） | 1.3 | 不在天空區，還沒對位 |
| **夢境：迷陣** | Dreamland_B / Skybridges_TheMaze | (828, 149, -988) | 西（270°） | 1.01 | 不在天空區，還沒對位 |
| **夢境：花園翼穩定塔（往風車田的路上）** | Dreamland_C / GardenWing_StabilizerTower | (1018, 151, -455) | 西（270°） | 1.3 | 不在天空區，還沒對位 |
| **Terrarium 門廳走廊** | Terrarium_FoyerGazebo / Terrarium_FoyerHallway | (2039, 151, -818) | 北（360°） | 1.3 | 不在天空區，還沒對位 |

- 朝向角度：0° 是北（SR2 座標 z 變大的方向），順時針。
- 每座門開了通到哪裡、和哪個機關連動：場景檔裡沒有連線資料，**未確認**。
- 已定的規則：關著時只擋玩家，迷宮穩定後全部消失（使用者 12-19 選的「Open on stabilizing」）。
- 夢境的穩定塔 B 在場景檔裡有兩個重疊的節點（正常版和低模版），只算一座。
- 我們現在的地圖（`LabyrinthLayout.java`）只在密室（GATE_VAULT）門口放 `stabilizing_gate`，上面 8 個位置都還沒放。
- **這 8 座用的方塊做好了**（2026-12-24）：`labyrinth_stabilizing_gate`，走得過去的大門，擋的只有石座和圓環。大小是縮放 1.3 的那種再乘 70%：寬 9、前後 5、高 6 格，圓洞直徑 3.55 格。
  - 放法：`McSlimeBlocks.LABYRINTH_STABILIZING_GATE.get().cells(中間那格, 正面朝向)`，中間那格是最底層的正中央，地板要平。
  - 朝向只有四個方向，表裡斜的（127°、226°、242°）要取最近的正方向。
  - 縮放 0.96～1.06 的三座（塔 B、夢境小塔 A、夢境迷陣）用小號 `labyrinth_stabilizing_gate_small`（2026-12-25 做好）：寬 7、前後 5、高 4 格，圓洞直徑 2.5 格，放法一樣。

## 2. 穩定場（球形，SR2 `StabilizingFieldSpawner`）

不是門，是一顆直徑約 3–4 格的球，共 195 個。作用**未確認**。塔 A、B、C、Prisma 花園、Strand 出口庭院的已經逐一記在各棟的 `_mechs.json`。

| 場景 | cell | SR2 座標 |
|---|---|---|
| Dreamland | EntryTransitionCourtyard | (1259, 125, -831) |
| Dreamland | GardenWing_Entrance | (1055, 142, -701)、(1085, 138, -804)、(1086, 150, -700)、(1092, 150, -765)、(1108, 164, -729) |
| Dreamland | SkyBridges_CentralTower | (1181, 166, -823)、(1193, 197, -800) |
| Dreamland | SkyBridges_LighthouseGate_SwitchRoom | (1091, 147, -840) |
| Dreamland | SkyBridges_MainCourtyard | (1135, 125, -829)、(1148, 110, -833)、(1181, 125, -823)、(1190, 126, -871)、(1197, 109, -783) |
| Dreamland | SkyBridges_SmallCourtyard | (1169, 183, -748)、(1183, 119, -741)、(1227, 141, -774) |
| Dreamland | SkyBridges_SmallTowerA | (1141, 159, -874)、(1144, 140, -855)、(1154, 155, -882) |
| Dreamland_B | SkyBridges_LighthouseGate | (1063, 155, -873) |
| Dreamland_B | SkyBridges_LighthouseLanding | (838, 123, -884)、(879, 153, -858)、(884, 153, -887)、(913, 153, -873)、(921, 157, -897) |
| Dreamland_B | SkyBridges_LighthouseMidTower | (940, 152, -835)、(983, 141, -857) |
| Dreamland_B | SkyBridges_Lighthouse_Pavilion | (873, 155, -992)、(894, 156, -929)、(924, 156, -969) |
| Dreamland_B | SkyBridges_LostLighthouse | (737, 161, -836)、(740, 166, -797)、(763, 195, -792)、(764, 165, -793)、(769, 165, -858)、(807, 124, -860) |
| Dreamland_B | SkyBridges_TinyIsland | (874, 122, -813) |
| Dreamland_B | Skybridges_TheMaze | (789, 151, -1007)、(789, 152, -969)、(804, 152, -965)、(837, 152, -1009)、(847, 152, -964) |
| Dreamland_C | GardenWing_Hallway | (1043, 148, -611)、(1073, 150, -643)、(1086, 149, -680) |
| Dreamland_C | GardenWing_PathA | (990, 140, -668) |
| Dreamland_C | GardenWing_PathB | (1058, 129, -492)、(1086, 145, -597)、(1091, 128, -515) |
| Dreamland_C | GardenWing_WindFarm | (781, 184, -458)、(807, 172, -436)、(823, 187, -521)、(832, 169, -487)、(853, 173, -505)、(869, 167, -478) |
| Dreamland_C | GardenWing_WindFarm_Offshoot | (908, 174, -461)、(929, 172, -452)、(932, 152, -429)、(934, 149, -475) |
| Dreamland_C | GardenWing_WindFarm_Temple | (731, 204, -433) |
| Hub | HubEntrance_Courtyard | (1433, 90, -1210)、(1434, 87, -1173) |
| Hub | HubPrismaRoom | (1402, 96, -1254)、(1415, 88, -1273)、(1433, 105, -1272)、(1438, 96, -1259)、(1464, 92, -1253)、(1465, 103, -1283) |
| Hub | Hub_LowerCourtyard_A | (1411, 57, -1042)、(1413, 58, -1080)、(1448, 62, -1062)、(1460, 57, -1088) |
| Hub | Hub_LowerCourtyard_B | (1352, 52, -1128)、(1355, 52, -1136)、(1363, 51, -1148)、(1367, 53, -1089) |
| Hub | Hub_MidCourtyard | (1386, 66, -1115)、(1415, 73, -1098)、(1416, 67, -1118)、(1425, 82, -1115) |
| Hub | Hub_Tower_A | (1464, 122, -1156) |
| Hub | Hub_Tower_B | (1389, 120, -1145)、(1390, 105, -1164)、(1402, 116, -1134)、(1411, 86, -1128)、(1437, 81, -1144) |
| Hub_B | DreamlandPathway | (1199, 94, -1014)、(1222, 99, -1005)、(1226, 107, -1031)、(1228, 94, -1054) |
| Hub_C | Hub_Tower_C | (1372, 77, -1054)、(1372, 95, -1053)、(1387, 77, -1068) |
| Hub_C | Hub_Tower_D | (1492, 67, -1048) |
| StrandEntrance | WaterWorks_EntryCooridor | (1069, 53, -1357) |
| StrandEntrance | WaterWorks_UpperPassage | (1160, 65, -1433)、(1176, 57, -1452) |
| StrandEntrance | WaterworksCourtyardMain | (1122, 57, -1357)、(1133, 20, -1381)、(1134, 64, -1325)、(1142, 74, -1358)、(1150, 57, -1394)、(1150, 80, -1389)、(1154, 58, -1346)、(1158, 60, -1319)、(1159, 26, -1335)、(1179, 62, -1380)、(1187, 109, -1355) |
| StrandEntrance | WaterworksUpperTunnel | (1235, 55, -1428) |
| StrandEntranceMain_B | WaterWorks_CentralPavilion | (1223, 50, -1408)、(1244, 26, -1325) |
| StrandEntranceMain_B | WaterWorks_LowerTunnels_B | (1229, 36, -1250)、(1266, 37, -1235)、(1299, 39, -1260) |
| StrandEntranceMain_B | WaterWorks_LowerTunnels_C | (1289, 37, -1315) |
| StrandEntranceMain_B | WaterworkLowerTunnels | (1140, 60, -1290)、(1235, 39, -1290) |
| StrandEntranceMain_B | WaterworksTowerMain | (1282, 54, -1476)、(1289, 60, -1400)、(1290, 9, -1443)、(1297, 24, -1408) |
| Terrarium_FoyerGazebo | Terrarium_GazeboRuins | (2082, 157, -766)、(2083, 159, -808)、(2109, 172, -803)、(2111, 157, -761)、(2112, 155, -783)、(2124, 155, -794)、(2132, 153, -766)、(2166, 171, -777)、(2169, 167, -813)、(2172, 183, -792) |
| Terrarium_FoyerGazebo | Terrarium_MiniatureMuseum | (1927, 150, -807)、(1936, 182, -792)、(1956, 143, -766)、(1962, 151, -842)、(1973, 162, -764)、(1985, 152, -765)、(1990, 148, -813)、(2001, 152, -812)、(2006, 153, -775) |
| Terrarium_JungleGlacier | Terrarium_IceAgeGlacier | (2063, 173, -953)、(2084, 185, -972)、(2087, 175, -967)、(2102, 173, -950)、(2102, 182, -960)、(2122, 179, -983)、(2131, 178, -958)、(2154, 174, -984)、(2155, 178, -932) |
| Terrarium_JungleGlacier | Terrarium_JunglePlayroom_Experiments | (1965, 159, -978)、(1968, 140, -976)、(1969, 150, -925)、(1974, 139, -1016)、(1991, 138, -913)、(1993, 148, -999)、(1996, 151, -948)、(1999, 138, -952)、(2011, 144, -1004)、(2013, 163, -986)、(2023, 176, -942)、(2030, 160, -970)、(2034, 139, -955) |
| ValleyEntrance | LavaPrismaMainRoom | (1693, 97, -1170)、(1697, 73, -1150)、(1699, 97, -1128)、(1701, 73, -1181)、(1718, 73, -1126)、(1719, 62, -1155)、(1738, 66, -1142)、(1759, 69, -1142) |
| ValleyEntrance | PlortDoorHallway | (1775, 68, -1155)、(1791, 72, -1154) |
| ValleyEntrance_B | LFireRiver | (1842, 48, -1060)、(1876, 49, -1039) |
| ValleyEntrance_B | LavaExtractors | (1707, 72, -976)、(1717, 67, -968)、(1718, 63, -990)、(1721, 46, -973)、(1727, 62, -1009)、(1732, 46, -966)、(1732, 59, -948)、(1733, 57, -986)、(1751, 62, -1034)、(1754, 59, -982)、(1761, 58, -1018)、(1761, 74, -984)、(1762, 54, -959)、(1764, 46, -1010) |
| ValleyEntrance_B | LavaFalls | (1812, 68, -1027)、(1828, 63, -1020) |
| ValleyEntrance_B | LowerCaveMaze | (1760, 65, -1052) |
| ValleyEntrance_B | LowerCaveMaze_B | (1761, 67, -1074)、(1775, 74, -1092) |
| ValleyEntrance_B | TwistedHallway | (1792, 61, -991) |
