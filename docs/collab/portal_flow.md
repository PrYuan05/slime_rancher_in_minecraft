# 傳送門與 Gordo 流程（portal flow）

照 SR2：傳送門分**去程（A）**和**回程（B）**兩種，其餘 Gordo 擋的是寶物或捷徑（C）。
所有傳送門都是核准過的 **3 × 3 `story_portal`**（九格同一組 NBT，中間那格射出光柱），沒有單格傳送台；
**一條路線的兩端共用同一個旗標**，解鎖前兩端都是暗的（沒有光柱、站上去不會傳送）。

程式：`PortalNetwork.LINKS`（路線表）、`PortalSwitchFlow`（開關）、`StoryPortalBlockEntity`（隱藏傳送台升起）、
`GordoBarrierBlock`（Gordo 擋路的隱形牆）。

## 三種類型

| 類型 | 流程 | 例子 |
| --- | --- | --- |
| **A 去程** | Gordo 擋住通往開關（或光束機關）的路 → 打爆 Gordo → 走到開關按下（或把光束導進接收器）→ 那條路線兩端一起亮起 | Pink、Cotton、Boom、Flutter |
| **B 回程** | Gordo 坐在一座藏在石台下的 3 × 3 傳送台上 → 打爆 Gordo → 傳送台在原地升起，另一端（出生高原邊緣的壁龕）一起亮起 | Tabby（Ember）、Ringtail、Saber |
| **C 沒有傳送門** | Gordo 擋住間歇泉、捷徑或寶物洞 | Rock、Crystal、Angler、Batty、Hunter、Honey、Phosphor |

Gordo 擋路一律用 `gordoWall(...)` 填 `mcslime:gordo_barrier`：擋住會走的生物（玩家走不過、跳不過、噴射背包飛不過去，因為整個斷面都填滿，上方有岩頂），
物品、拋射物、Gordo 本身穿得過（才餵得到）。NBT `LinkId` = Gordo 的 link，那個旗標解鎖（Gordo 爆開）時屏障消失。

## 14 隻故事 Gordo

| 區域 | Gordo（link） | 類型 | 擋住什麼 | 打爆之後 |
| --- | --- | --- | --- | --- |
| Rainbow | Pink（`link:rf_pink_geyser`） | A | 岩塔唯一的拱門，門後是間歇泉豎井 | 間歇泉噴上塔頂的封閉小室，裡面是 **Ember 開關**；傳送門在塔南方空地的遺跡台上（約 20 格遠） |
| Rainbow | Cotton（`link:rf_cotton_portal`） | A | 山洞唯一的隧道（整個斷面） | 洞穴最深處是 **Starlight 開關**；傳送門在山腳洞口南側的遺跡台上 |
| Rainbow | Phosphor（`link:rf_phosphor_stash`） | C | 裂谷後方的寶物龕 | 寶物 |
| Ember | Tabby（`link:ev_tabby_return`） | B | 北方孤立岩台頂端，坐在隱藏傳送台上 | 傳送台升起 → 回 Rainbow（高原壁龕 A）；取代 Rock 當 Ember 的回家路 |
| Ember | Rock（`link:ev_rock_geyser`） | C | Rock 洞裡的間歇泉（上方封頂） | 間歇泉噴上洞頂岩棚 |
| Ember | Batty（`link:ev_batty_shortcut`） | C | 捷徑門 | 門打開 |
| Ember | Crystal（`link:ev_crystal_outer`） | C | 雕像室旁的間歇泉柱 | 噴上封閉的高處小龕（寶物） |
| Ember | Boom（`link:ev_boom_gate`） | A | 石拱門後的隧道 | 光束機關：光源 → Radiant Projector（一開始方向錯，右鍵轉）→ 光球接收器，接收器一亮傳送門就亮 → Lava Depths |
| Starlight | Ringtail（`link:ss_ringtail_return`） | B | Gordo 洞群裡，坐在隱藏傳送台上 | 傳送台升起 → 回 Rainbow（高原壁龕 B） |
| Starlight | Honey（`link:ss_honey_cave`） | C | 洞穴後方的寶物龕 | 寶物 |
| Starlight | Angler（`link:ss_angler_cave`） | C | 洞內間歇泉（上方封頂） | 間歇泉噴上高處岩棚 |
| Starlight | Hunter（`link:ss_hunter_cave`） | C | 洞穴後方的捷徑隧道 | 隧道通往洞外 |
| Starlight | Flutter（`link:ss_flutter_rift`） | A | 裂縫前 | 光束機關，同 Boom → Waterworks |
| Powderfall | Saber（`link:pb_saber_return`） | B | 溫泉西邊的懸崖高台上（`pb_saber_spring`），坐在隱藏傳送台上 | 傳送台升起 → 回 Rainbow（高原壁龕 C） |

另外兩隻在灰色迷宮（其他 session 的維度，這裡只記錄）：Twin、Sloomber 是 B 型（Sloomber 回出生高原）。

## 路線（`PortalNetwork.LINKS`）

| # | 類型 | 一端 | 另一端 | 共用旗標 | 怎麼打開 |
| --- | --- | --- | --- | --- | --- |
| 1 | A | `overworld_to_ember`（Pink 塔南方遺跡台） | `ember_from_overworld`（`ev_ember_arrival`，Ember 盆地的岩台遺跡） | `switch:rf_ember_portal` | 按 Pink 塔頂的開關 |
| 2 | A | `overworld_to_starlight`（Cotton 山腳遺跡台） | `starlight_from_overworld`（`ss_starlight_arrival`，Starlight 的岩台遺跡） | `switch:rf_starlight_portal` | 按 Cotton 洞底的開關 |
| 3 | A | `labyrinth_lava_overworld`（Boom 大廳的斷拱前） | `labyrinth_lava_dim` | `gate:ev_labyrinth_beam` | 光束打進接收器 |
| 4 | A | `labyrinth_water_overworld`（Flutter 裂縫後） | `labyrinth_water_dim` | `gate:ss_labyrinth_beam` | 光束打進接收器 |
| 5 | 雕像 | `ember_to_powderfall`（寶庫） | `powderfall_to_ember`（山頂的抵達冰洞，`pb_saber_return`） | `gate:ev_waterfall_vault` | 寶庫三座雕像都餵過（例外：Powderfall 的回程與雕像同一個旗標） |
| 6 | B | `shortcut_ember_tabby`（Tabby 岩台） | `niche_ember`（高原壁龕 A） | `link:ev_tabby_return` | 打爆 Tabby |
| 7 | B | `shortcut_starlight`（Gordo 洞群） | `niche_starlight`（高原壁龕 B） | `link:ss_ringtail_return` | 打爆 Ringtail |
| 8 | B | `shortcut_saber`（溫泉西邊的懸崖高台，`pb_saber_spring`） | `niche_saber`（高原壁龕 C） | `link:pb_saber_return` | 打爆 Saber |

- Ember 的抵達點從 Rock 洞搬出來，放在 Ember 盆地的天然岩台上（`ev_ember_arrival`，區塊約 (-52, -30)）；Starlight 的抵達點同樣（`ss_starlight_arrival`，區塊約 (52, 50)）。
- 每個 `Pad` 的 fallback 座標都更新到新位置；`findPad` 會在 fallback 附近 3 個區塊內找實際的傳送門，並優先停在 3 × 3 的中間那格。

## 機制細節

| 東西 | 實作 |
| --- | --- |
| 開關（A） | `PortalSwitchBlock`（#76，材質 session 的方塊，沒改）。`PortalSwitchFlow` 攔右鍵：呼叫 `PortalSwitchBlock.activate`（亮燈、音效），再解鎖 48 格內最近一座 `switch:` 傳送門的旗標。開關本身不存任何設定。 |
| 開關（灰色迷宮的路線） | `PortalSwitchFlow` 先問 `RisingRoutes.pressed`：這顆開關在某條路線上，就解鎖那條路線的旗標，不找傳送門。路線的旗標也用 `switch:` 開頭（例：`switch:laby_core_road`），故事傳送門填同一個旗標就會一起亮。 |
| 隱藏傳送台（B） | 九格 `story_portal` 在 Gordo 坐的石台**下面一格**，NBT `Hidden:true`：不記錄錨點、沒有光柱、不傳送。旗標解鎖後每格與上面那塊石頭交換（傳送台升到 Gordo 原本的位置，石頭沉到下面），九格同一刻一起升（`StoryPortalBlockEntity.beginRise`）：石頭當下就沉到下面，上面一格先放 `story_portal_rising`（看不見、可站、30 tick），動畫是石台抖動→邊石往外傾斜下沉→傳送台從地下升起、微微超出再落定；時間到換成和舊的瞬間交換完全相同的 `story_portal` 狀態與連結設定（`placeRisen`），光柱再從底部長起來。有人在升起途中傳送過來，`findPad` 會讓整組立刻升完；區塊睡著時錯過的仍走瞬間 `rise()`。GameTest `portal_rise_same_end` 確認兩種結果一樣。 |
| 傳送過渡 | 站上去 19 tick 時伺服器送 `PortalFadePayload(目的地維度)` → 客戶端 `TeleportTransition.play`（#78）；第 30 tick（約在 #78 的 PEAK 0.95 秒）伺服器實際傳送。傳送由伺服器決定，不靠客戶端 onPeak。 |
| 傳送門台座 | `portalSite(...)`：在地岩石台、遺跡鋪面、斷拱、殘柱、矮牆，3 × 3 外圍留一圈空格；全部用 `LocalStoneProcessor` 標記（換成各區自己的石頭）。 |

## 引導信標（Guide Beacon）

蓋第一座設施 → Pink Gordo → Ember 開關 → Cotton Gordo → Starlight 開關 → 瀑布寶庫雕像 → Saber → 迷宮光束門 → 完成。

## 驗證

- `PortalFlowTemplatesTest`：每個模板、每個 layout 的傳送門都是完整 3 × 3（沒有單格）；每條路線兩端同一個旗標、沒有一開始就開的；每座開關傳送門 48 格內有開關、每座光束傳送門有對應的接收器；每座隱藏傳送台上面是石台、上面坐著同 link 的 Gordo。
- GameTest `portal_flow_switch`：Gordo 爆之前屏障在、兩端暗；爆之後屏障消失但兩端仍暗、站上去不傳送；按開關後兩端亮起，去、回各傳送一次。
- GameTest `portal_flow_return`：Gordo 爆之前兩端暗、遠端不傳送；爆之後傳送台在原地升起、遠端亮起，從遠端傳到升起的傳送台上，再傳回去。

## 灰色迷宮入口：光束門 → 彩虹拱門（`LabyrinthGateway`）
照 SR2 的流程（通關影片 RPOdy1XP2WI 約 7:40 的灰色迷宮段落，以及 wiki）：Boom Gordo 或 Flutter Gordo 爆掉後，光束謎題露出來。
把燈的光束經過 Radiant Projector 折到接收器，就會打開**光束門**。門後是粗糙岩洞裡的**彩虹拱門**，走進彩虹就進入迷宮。

- **光束門**：3×3 的 plort 門，大小和迷宮裡的光束門一樣，GateId 是接收器的旗標。門板橫跨通道，兩端都接著岩壁。
  - Ember：在山內房間的後牆，`gate:ev_labyrinth_beam`。
  - Starlight：在隱藏房間的東牆，`gate:ss_labyrinth_beam`。
- **拱門岩洞**（`annex`）：
  - 用噪聲扭曲的橢球岩洞，牆和頂都不平。
  - 用當地岩石包一層殼，所以從山外凸出去的地方也是封閉的。
  - 只有穿過光束門才進得去，由 `LabyrinthGatewayTest` 用 flood fill 驗證。
- **大廳**（照 SR2 通關影片 7:40 的畫面）：
  - 穿過光束門是一個寬大、昏暗的岩洞大廳，一條石步道通到大門的石台。
  - Ember：大廳約 20 寬、10 深、13 高。步道兩側的地面下沉 2 格，步道和石台高出來（`LabyrinthGateway.walkway`）。
  - Starlight：大廳被巨牆的厚度限制，只能約 9 寬、11 深，往上做高。
- **彩虹大門**（`world/gateway/RainbowArch`，純幾何）：
  - 獨立的石框，不靠牆，站在鋪石的石台上（石台 9 × 6，外圈用深一階的石磚）。
  - 兩根細柱，門洞寬 5、高 7，頂端兩角用倒放的階梯修圓。
  - 柱頂一道 7 寬、3 深的門楣，正面中間是拱心石；門楣上蓋一層前後往外伸的半磚頂，中間再疊一層小頂。
  - 用色照迷宮規則，一種主色：
    - 柱、頂用 `labyrinth_pale_brick`；
    - 門楣、石台外圈、修圓的角用稍深的 `labyrinth_stone_brick`；
    - 拱心石是 `chiseled_labyrinth_brick`，正面雕 Twin 史萊姆（兩半一亮一暗、兩側各一顆小球；`docs/art_spec_v7/labyrinth/paint_chiseled_labyrinth_brick.py`）。
  - 門洞整片是 `mcslime:rainbow_arch_veil` 光幕（35 格：門洞 33 格，加上傳送台那一層、台子兩旁各 1 格）。
    - 光幕貼圖是一張 8×8 格的大圖 `rainbow_arch_veil`（每幀 128×128，32 幀動畫，`docs/art_spec_v7/labyrinth/paint_rainbow_veil.py` 產生），每 8 格才重複一次。每格用方塊狀態 `col`／`row`（0..7）選自己那一塊：`col = floorMod(-x 或 -z, 8)`、`row = floorMod(門洞底上方高度 - 1, 8)`，由 `LabyrinthGateway.veilCol／veilRow` 設定；結構旋轉、鏡像時 `col` 會跟著反向。模型和 blockstate 由 `docs/art_spec_v7/labyrinth/gen_rainbow_veil_models.py` 產生。
    - 七列合起來剛好是一道完整的彩虹（一列一個色帶），整片往上流動。
    - 旗標打開前是空的、看不到；打開後亮起來（光 15）。
    - 只有中間 3 欄（傳送台那 3 欄）沒有碰撞，可以走進去；其他光幕是 `side=true` 的側板，有一片薄牆的碰撞，所以只能從傳送台穿過去。
  - 彩虹延伸到門框外（`LabyrinthGateway.curtain`）：在大門同一個平面上，柱子外側兩邊一路鋪到洞壁，從門洞頂往下鋪到地面（Ember 鋪進下沉的地面）。用同樣的列和貼圖，跨過柱子接得上。全部是側板，不能穿過。
  - 門洞頂端兩角的階梯是 `mcslime:rainbow_labyrinth_stone_brick_stairs`（`RainbowStairBlock`）：還是一個階梯（形狀、碰撞都跟石階一樣），亮著時彩虹填滿階梯沒佔到的那一角，像含水階梯裡的水（模型 `rainbow_stair_fill_{lo|hi}_{bottom|top}_{col}`，用大圖第 6 列、自己那一欄，跟旁邊的光幕接在一起；階梯只有 `col`，沒有 `row`）。跟光幕共用 `RainbowArchVeilBlockEntity` 和旗標。
    - 光暈粒子：亮著時兩面一直飄出彩色光點（顏色跟該列色帶一樣），偶爾有白色光點往上飄（`RainbowArchVeilBlock.animateTick`，只在用戶端）。
  - 3×3 傳送台就是門洞的地板：走進彩虹就站上傳送台。
  - 光源：
    - 門楣兩端下面各吊兩盞燈，柱腳前各立一盞（Ember 用 `lantern`，暖；Starlight 用 `soul_lantern`，冷）；
    - 大門後面的洞壁上，以門洞為中心長一圈紫水晶簇，空中再藏幾個光源，像 SR2 大門後面那一大片光（`LabyrinthGateway.halo`）；
    - 洞頂和洞壁零星有發光地衣（`LabyrinthGateway.lichen`），只避開光束門的通道。
- 門、光幕、傳送台三者共用同一個旗標。

迷宮那一側的回程拱門，等 L1 骨架重排迷宮之後再放（入口座標會改）。
交接筆記放在 side-session notes 的 `rainbow_arch_handover/`。
