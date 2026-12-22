# 灰色迷宮的噴泉（SR2 位置紀錄）

2026-12-22 從 SR2 場景檔讀出來的。座標是 SR2 的 (x, y, z)；天空區換算成 mod：`(x − 1378, y + 27, −1039 − z)`，其他區的錨點不同。

## mesh_labyGeyser01 → `mcslime:labyrinth_geyser`

直徑 4.99、高 1.51（SR2 埋在地下的部分沒做，露出地面 15/16 格）。5×5 一起放，`cell` 是第幾格（中心 12），`patina=true` 是綠鏽銅、`false` 是銅。

什麼時候噴（使用者 2026-12-22：「讓他有人在或是定期才噴上去」）：人走到中心 6 格內就噴，走開就停；沒有人時每 12 秒噴一次、一次 3.5 秒，每座錯開。旁觀者不算有人。踩上格柵一定會被噴起來。數字在 `LabyrinthGeyserBlockEntity`。Rainbow Fields 的 `gordo_geyser` 沒有改。

已換上（獨立建築的 `_mechs.json`，不在 nbt 裡）：

| 建築 | 中心格 (mod) | 樣式 | 備註 |
|---|---|---|---|
| 塔 A 下層 | (76, 118, 110) | 綠鏽 | (74,118,108) 是塔牆，那格不放 |
| 塔 A 中層 | (96, 132, 123) | 綠鏽 | (98,132,125) 是塔牆，那格不放 |
| 塔 E | (−68, 99, 91) | 銅 | |

塔 A 下層噴泉外圈和旁邊水管下的水盆有水（使用者 2026-12-22）：各 18、17 格，都在 y=117，水面 117.89，比噴泉底低 0.11 格。格子列在 `tower_a_mechs.json` 的 `pools`；`check_building.py` 會查水只在這些格子、盆緣高過水面、噴泉沒被淹。中層噴泉維持 SR2 的 z=123；下層噴到中層靠噴射背包，不加落腳點。

還沒換（其他區的地圖沒有動）：

| 區域／場景 | SR2 座標 | 大小倍率 |
|---|---|---|
| 天空區 塔 D | (1471.3, 100.5, −1046.1) | 1 |
| 天空區 HubSwitchRoom | (1468.2, 98.6, −884.2) | 1 |
| 天空區 DreamlandPathway | (1240.2, 112.4, −981.3) | 1 |
| 天空區 HugeWindmill | (1158.4, 63.5, −1017.1) | 1 |
| 天空區 Hub_Vista ExteriorWall | (1180.9, 87.6, −1035.9) | 1 |
| StrandEntrance／WaterworksEntryStrand | (928.7, 20.2, −1188.4) | 1.48（高 1.3） |
| 同上 | (971.8, 23, −1220.6)、(949.2, 67.3, −1165)、(971.8, 36.7, −1209.6) | 1 |
| 同上 | (939.9, 91.7, −1159.7)，斜 21.7° | 1 |
| WaterworksTowerMain | (1274.1, 64.1, −1434.3)、(1308.9, 3.2, −1405.4) | 1.48 |
| WaterWorks_LowerTunnels_C | (1289.2, 33.5, −1315.2) | 0.73 |
| CorePath／GoldenPath | (1155.6, 44.5, −978.7) | 1 |
| Dreamland GardenWing_Entrance | (1340.1, 134.2, −502.6)、(1340.1, 134.2, −513.8) | 1 |
| Dreamland SkyBridges_CentralTower | (1221.1, 172.1, −642.6) | 1 |
| Dreamland EntryTransitionCourtyard | (1186.1, 123.2, −706) | 1.13 |
| Dreamland LighthouseGate | (1062.9, 152.9, −872.4) | 1 |
| Dreamland WindFarm_Offshoot | (940.4, 116.3, −417)、(931.8, 145.9, −428)、(944.9, 146, −474.9) | 0.91 |
| 同上，斜 9.7° | (912.1, 171.1, −455.7)、(919, 170.7, −447.2)、(928.9, 168.8, −452.4) | 0.71 |
| Terrarium_Entry GatesOfGold | (1166.5, 128, −1146.9)、(1242.2, 117.9, −1129)、(1196.7, 87.1, −1120.1) | 1 |
| JungleGlacier GoldRoom | (1026, 142, −1353.5) | 1.04 |
| JunglePlayroom_Experiments | (1085, 134.2, −1457.4) | 1 |

方塊只有一種大小，倍率 1.48、0.7 和斜放的那幾座放進地圖前要另外決定。檔名有 DESIGN、LabyrinthAudio、LabyrinthNavigation 的場景檔讀不出來，沒有查。

## mesh_labyGeyser02（待畫）

另一款（還有 `_stoneTrim`、`_alphas` 兩個零件），只有 Prisma 核心 `CoreBase/cellPrismacore` 用，共 8 座。還沒做。
