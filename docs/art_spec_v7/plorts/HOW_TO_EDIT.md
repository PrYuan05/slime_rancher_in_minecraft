# 立體粉晶：在自己電腦上改模型與貼圖

所有路徑都從專案根目錄算起。資源根目錄 `src/main/resources/assets/mcslime/`，以下簡寫成 `assets/`。

## 1. 檔案在哪

| 要改的東西 | 檔案 | 說明 |
| :-- | :-- | :-- |
| 方塊貼圖 | `assets/textures/item/plort3d/<種類>_plort.png` | 16×16，四格各 8×8（見下圖） |
| 方塊模型、拿在手上／地上的大小角度 | `assets/models/item/<種類>_plort_3d.json` | 原版方塊模型格式，可用 Blockbench 開 |
| 描邊顏色 | `assets/items/<種類>_plort.json` 裡的 `"color"` | 十進位整數，例如 `0x5A2A7A` 寫成 `5909114` |
| 描邊粗細 | `src/main/java/com/pryuan/mcslime/client/render/PlortOutlineSpecialRenderer.java` 的 `W` | 單位是模型像素，現在 0.85（方塊 8 像素寬） |
| 物品欄裡的平面圖示 | `assets/textures/item/<種類>_plort.png` | 不受立體版影響 |

貼圖四格的位置（16×16）：

```
(0,0) 左側面 → 方塊北、南兩面     (8,0) 頂面
(0,8) 右側面 → 方塊東、西兩面     (8,8) 底面
```

## 2. 用 Blockbench 改模型或貼圖（建議）

1. 開 Blockbench，選「Open Model」，打開 `assets/models/item/<種類>_plort_3d.json`。
2. 如果貼圖顯示成紫黑格子，在左側 Textures 面板對那張貼圖按右鍵 →「Change File」，指到 `assets/textures/item/plort3d/<種類>_plort.png`。
3. 可以直接在 Blockbench 裡畫貼圖（Paint 分頁），也可以用 Aseprite 等軟體改 PNG。
4. 拿在手上、掉在地上的大小和角度在「Display」分頁調：`ground` 是地上、`firstperson_righthand` 是第一人稱、`thirdperson_righthand` 是第三人稱、`fixed` 是物品展示框。
5. 「File → Save」存回原本的 JSON。**不要**改貼圖代號 `#plort`，模型靠它對應到貼圖。

注意：描邊是程式畫的，假設方塊在 4～12 像素的範圍。如果你把方塊改大或改形狀，描邊不會跟著變，要一起改 `PlortOutlineSpecialRenderer` 的 `LO`／`HI`，或告訴我。

## 3. 在遊戲裡看結果

```bash
./gradlew runClient
```

- 只改了 PNG 或 JSON：遊戲開著的時候按 **F3 + T** 重新載入資源，不用重開。
- 改了 Java（描邊粗細）：要關掉遊戲重新 `runClient`。
- 拿一顆粉晶丟在地上（Q）就能看到立體版。

## 4. 重新產生全部（會覆蓋你手改的檔案）

```bash
python3 docs/art_spec_v7/plorts/make_plort_3d.py
```

這個腳本會從平面圖示重新做出全部 24 種的立體貼圖、模型、物品定義和描邊顏色。**手改過的立體貼圖和模型會被蓋掉。**

- 想批次改所有粉晶的大小角度：改腳本裡的 `DISPLAY` 再執行。
- 手改過的檔案想保留：改完就不要再跑腳本，或先備份 `plort3d/` 資料夾。

## 5. 改完交給我

把改過的檔案（PNG、JSON）傳給我，我會放回原位、進遊戲截圖確認後推上去。
