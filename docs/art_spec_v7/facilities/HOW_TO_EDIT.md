# 設施模型：在自己電腦上改模型與貼圖

資源根目錄 `src/main/resources/assets/mcslime/`（以下簡寫 `assets/`）。壓縮檔 `mcslime_facility_models.zip` 裡的路徑和專案裡一模一樣，改完直接覆蓋回去就好。

## 包含的設施（16 種，共 99 個檔案）

| 設施 | 方塊狀態 | 主要模型（`assets/models/block/`） |
| :-- | :-- | :-- |
| 空中網投影器 | `air_net_projector` | `air_net_projector` |
| 自動餵食器 | `auto_feeder` | `auto_feeder`、`auto_feeder_tower`（上半） |
| 菜園圓頂 | `garden_dome` | `garden_dome` |
| 菜園欄杆 | `garden_rail` | `garden_rail`、`garden_rail_corner`（轉角） |
| 營養土 | `nutrient_soil` | `nutrient_soil`、`nutrient_soil_alt` |
| 粉晶收集器 | `plort_collector` | `plort_collector`、`plort_collector_tower`（上半） |
| 粉晶投入口 | `plort_intake` | `plort_intake` |
| 粉晶市場看板 | `plort_market_board` | `plort_market_board`、`_base`、`_frame_top/bottom/left/right`（多格拼接） |
| 粉晶價格牌 | `plort_price_sign` | `plort_price_sign` |
| 精煉廠 | `refinery`、`refinery_base`、`refinery_casing` | 單塊 `refinery`；組好後 `refinery_formed_body`、`refinery_formed_chimneys` |
| 史萊姆音樂盒 | `slime_music_box` | `slime_music_box`、`slime_music_box_tower` |
| 太陽能護罩 | `solar_shield` | `solar_shield` |
| 灑水器 | `sprinkler` | `sprinkler` |
| 寶藏莢 | `treasure_pod` | `treasure_pod` |

每個設施的檔案分三種：
- `blockstates/<名稱>.json`：哪個方向、哪個狀態用哪個模型（旋轉、上下半）。通常不用改。
- `models/block/*.json`：模型本體（方塊元素），用 Blockbench 改。
- `textures/block/*.png`：貼圖。有些貼圖是多個設施共用的（例如 `navy_panel`、`cream_panel`、`metal_band`、`corral_post`），改一張會影響所有用到它的設施。

## 不在壓縮檔裡的（程式畫的）

- 圍欄的牆、空中網、太陽能屋頂：`client/render/CorralZoneRenderer.java`
- 市場看板上的價格和圖示：`client/render/PlortMarketDisplayRenderer.java`
- 圈地時地上的預覽線：`client/render/ZoningPreviewRenderer.java`

這些要改的話告訴我想要的樣子，我來改程式。

## 牧場機器是程式產生的（2026-12-26 起）

自動餵食器、結晶收集器、音樂盒、結晶投入口、菜園圓頂、採收器、價格牌、煉製廠連線器、小筒倉、精煉廠的模型和貼圖，都由 `docs/art_spec_v7/facilities/build_ranch_machines.py` 產生；大筒倉和市場連線器由同一個資料夾的 `build_silo.py` 產生。
手改也可以，但改完要告訴我：之後重跑那支程式會蓋掉手改的檔案，我得先把你的改法寫進程式。

## 用 Blockbench 改

1. 「Open Model」打開 `assets/models/block/<模型>.json`。
2. 貼圖顯示成紫黑格子時，在 Textures 面板對貼圖按右鍵 →「Change File」，指到 `assets/textures/block/` 裡同名的 PNG。
3. 改模型的方塊、或在 Paint 分頁畫貼圖；也可以用 Aseprite 直接改 PNG。
4. 「File → Save」存回原本的 JSON。貼圖代號（`#side`、`#top` 這類）不要改名，不然模型會找不到貼圖。
5. 模型請留在 0～16 的範圍內（超過一格的設施是拆成上下兩個模型，例如 `_tower`）；超出範圍的話碰撞箱和選取框不會跟著變，要告訴我改程式。

## 在遊戲裡看

```bash
./gradlew runClient
```

遊戲開著時改了 PNG 或 JSON，按 **F3 + T** 重新載入就看得到。創造模式物品欄的 Slime Rancher 分頁裡有全部設施。

## 改完交給我

把改過的檔案傳給我（保持壓縮檔裡的資料夾結構最方便），我放回原位、進遊戲截圖確認後推上去。
