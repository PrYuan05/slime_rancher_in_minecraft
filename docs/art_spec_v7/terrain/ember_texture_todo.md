# 熔岩谷（Ember Valley）重塑：待畫材質清單

路徑都在 `src/main/resources/assets/mcslime/textures/block/`，16×16。
目前這些都是 `docs/art_spec_v7/terrain/paint_ember_reshape.py` 用腳本暫畫的版本：已經放進遊戲，也過了 skill 檢核，但還不是手繪定稿。
原圖備份在 `.texture_backups/2026-12-09_ember_reshape/`。
手繪定稿之後，請不要再跑腳本覆寫（或先把該項從腳本的 `build()` 拿掉）。

## A. 新方塊（取代島上最後的原版方塊）

| 檔名 | 方塊／用途 | 取代原版 | 現實參照 | 原版基準（只借結構） | 重點 |
|---|---|---|---|---|---|
| `ev_magma_crack.png` | 裂紋熔岩岩：西側火山高地的岩板 | magma_block | 夏威夷繩狀熔岩的裂縫 | block/magma（裂縫密度） | 80% 深灰紫岩殼 + 20% 發光裂縫；裂縫半封閉、不要蜂巢；外緣 1 px 暗紅緩衝。遠看目前太暗，裂縫可再亮一點 |
| `ev_charwood_log.png`／`_top.png` | 焦紅灰木：火山高地扭曲樹的樹幹 | dark_oak_log | 森林大火後的焦木（龜裂碳化鱗片） | dark_oak_log／_top | 方塊狀龜裂鱗片；縫裡帶少量暗紅餘燼色 |
| `ev_amber_log.png`／`_top.png` | 琥珀柏：東側高崖柏樹的樹幹 | acacia_log | 義大利柏樹皮 | acacia_log／_top | 暖琥珀褐、縱向纖維 |
| `ev_palm_log.png`／`_top.png` | 熔岩谷棕櫚：北側瀑布峽谷的樹幹 | jungle_log | 椰子樹幹葉痕環 | jungle_log（只借比例） | 每 4 px 一圈葉痕；上緣亮、下緣暗，相鄰欄錯開 1 px |
| `ev_amber_glow.png` | 琥珀發光岩：大洞穴與瀑布密室頂上的燈 | shroomlight | 琥珀、發光真菌團 | shroomlight | 團塊感；亮度 15 |
| `ev_ochre_poppy.png` | 赭黃罌粟：東側溪谷的花（十字模型） | orange_tulip | 加州罌粟 | block/poppy（花頭高度、莖長） | 杯狀四瓣、深褐花心、橄欖綠莖葉 |
| `ev_sun_daisy.png` | 烈陽雛菊：東側溪谷的花 | dandelion | 金盞菊／黃色雛菊 | block/oxeye_daisy | 一圈金黃花瓣、橘色花心 |
| `ev_teal_bell.png` | 青綠垂鈴花：北側青綠草上的花 | blue_orchid | 風鈴草 | block/blue_orchid（莖葉） | 兩朵下垂的青綠鈴鐺 |
| `ev_amber_tuft.png` | 琥珀乾草叢：取代乾草與枯灌木 | short_dry_grass、dead_bush | 秋天的芒草叢 | block/short_dry_grass | 6 片從中心扇開、彎向兩側的琥珀草葉 |

## B. 重畫的既有貼圖

| 檔名 | 用途 | 問題 | 重點 |
|---|---|---|---|
| `ember_grass_side.png` | 琥珀草方塊側面 | 原本草只蓋上 3~4 列，1 格台階會一圈圈露出棕土，看起來像直切等高線 | 草皮垂下 9~14 列、下緣參差滴垂（相鄰 2~3 欄共用長度），只在底部露土；顆粒和頂面接得上 |
| `ember_teal_grass_side.png` | 北側青綠草方塊側面 | 同上 | 同上 |

## C. 還沒做、之後要畫的（下一輪）

| 項目 | 現況 | 建議 |
|---|---|---|
| 焦黑樹的樹冠 | 用 `ember_red_shrub`，冠形偏方 | 冠形在地形程式裡改；貼圖可補一張焦紅灰專用樹葉（約 15% 透空） |
| 棕櫚葉 | 北側還沒有棕櫚樹 | 新增 `ev_palm_leaves.png`：翠綠、長條羽狀，參照原版 jungle_leaves 的透空率 |
| 瀑布密室的岩台 | 平滑砂岩配紫色條紋，看起來像圓柱 | 地形要先改；可能需要一張青綠峽谷用的岩壁貼圖 |
