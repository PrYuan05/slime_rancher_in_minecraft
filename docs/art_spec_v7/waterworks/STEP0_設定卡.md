# 水工廠材質重畫：Step 0 設定卡（2026-12-25，使用者看過樣張圖 63：「其他都可以」）
全部 16 texel／格。石頭和鋼是 128×128（8×8 格一張）。顏色基準是 SR2 模型內附貼圖乘 1.45（模組原本的淡紫磚就是這個倍率），再和使用者錄影對過明暗關係。
| | 是什麼 | 特性 | 現實參考 | 原版骨架 |
|---|---|---|---|---|
| 牆石 smooth | 水工廠主牆，SR2 envLabyrinthWallBrick01（130,120,143） | 啞光、窄明度、2～6 px 簇，縫淡而且會斷 | 磨平的石灰岩大石塊 | polished_andesite 的斑、smooth_stone 的縫 |
| 平石 flat | 拱、門框、圓柱，SR2 envLabyrinthWallFlat01_ruins（110,110,129） | 同上，偏藍灰，沒有縫，少數細裂 | 砂岩雕件 | smooth_basalt、calcite |
| 地板 slab | 大石板，SR2 用同一張牆貼圖；錄影裡是玫瑰紫 | 同上，縫比牆清楚一點 | 舊石板路 | polished_granite |
| 鋼 steel | 門、飾條，SR2 envLabSteelTrim01（70,89,92） | 金屬但風化，綠鏽和褐鏽成片，沒有鉚釘 | 氧化銅鎳鋼 | oxidized_copper、iron_block |
| 管珊瑚 tube | SR2 objPopClusterPink／Blue | 有機，管口亮、管身往下變暗 | 桶狀海綿 | tube_coral_block |
| 漁網 net | SR2 woodFishingNet | 木柱加粗麻繩菱形網 | 碼頭漁網 | stripped_oak_log、lead |
| 銅圈 bronze、燈面 lamp | 門上圓燈，SR2 的銅圈和暖黃燈面 | 銅舊化、燈自發光 | 舊船燈 | copper_block、ochre_froglight |
| 門上圓盤 disc、亮面 glow | 門中央的深色圓盤和三條藍光 | 盤啞光，藍光自發光 | 儀表盤 | oxidized_copper、sea_lantern |
| 闊葉 leaf、枝珊瑚 twig／twig_tip | 鋼之聖所花槽，SR2 上層闊葉、下層深色細枝亮尖 | 有機 | 蜘蛛抱蛋、軸孔珊瑚 | azalea_leaves、tube_coral |
| 會彎的水 water | 出水口落下的水：labyrinth_water_stream 的動畫，透明處照舊、其餘不透明（圖 64） | 流動 | 細瀑布 | water_flow |
| 灰鋼 grey_steel_flat、grey_steel_grate | 花窗、水閘、地板凹槽、水溝格柵，SR2 envTechLabMetalTrim01（88,90,99） | 金屬、霧面、偏冷灰，沒有綠鏽 | 老水閘的鑄鋼格 | iron_block 的低對比 |
| 青銅 bronze_flat | 涼亭的破窗和它下面的花台圈，SR2 envLabyrinthBronzeTrim01；色碼照 build_sky_bronze.py 的乙 | 包漿的淡青銅 | 青銅窗框 | exposed_copper |
