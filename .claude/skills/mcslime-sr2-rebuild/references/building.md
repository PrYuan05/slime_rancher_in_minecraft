# 蓋一棟建築

目錄：[座標和比例](#座標和比例)｜[量 SR2](#量-sr2)｜[寫建築腳本](#寫建築腳本)｜[圓和斜](#圓和斜)｜[環境和裝飾](#環境和裝飾)｜[機關](#機關)｜[離線檢查](#離線檢查)｜[遊戲照](#遊戲照)｜[踩過的坑](#踩過的坑)

## 座標和比例

- 迷宮的建築全部是 SR2 的 **70%**。水工廠的珊瑚、海草、貝殼 50%。
- 天空、夢境、溫室共用一套座標（`s` 是 SR2 畫面左下角的讀數）：
  ```
  x = 0.7(sx − 1378)    y = 100 + 0.7(sy − 73)    z = 20 − 0.7(sz + 1059)
  ```
  有些場景檔要用 Hub 的座標框（`sr2_area_model.py` 的 `SCENE_FRAME`）。拿一個已知位置的東西對一次，對得上再往下做。
- 世界高度上限 y 255，`dream_kit.write()` 會切掉超過的部分並印出來。看到這行要確認切掉的是什麼。
- 主世界的迷宮入口也是 70%；主世界其他東西的比例另外定，先問。

## 量 SR2

`sr2_resource/`（在主 checkout，不進 git）裡有場景的 GLB。每支腳本的開頭寫了完整用法。

| 腳本 | 量什麼 | 產物 |
|---|---|---|
| `dream_measure.py`、`terr_measure.py` | 房間裡每個物件的名字、材質、位置、大小、朝向；岩石逐柱的高度 | `<名>_parts.json`、`<名>_rocks.npz` |
| `trim_measure.py` | 銅邊、鋼邊的曲線 | `<名>_trims.json` |
| `stone_measure.py` | 石拱、石塊和轉角 | `<名>_stones.json` |
| `cast_measure.py`、`cave_measure.py` | 從房間裡往外看，牆、地、頂在哪 | json／npz |

- 產物要進 git：之後不用 SR2 檔案也能重跑。
- 名字結尾 `_UP` 是機關動之前，`_DOWN` 是動之後。
- 量完先數一遍：雕像幾座、燈幾盞、銅框幾個、有幾扇門。做完拿同一份清單核對，漏掉的裝飾就是這樣抓到的。

## 寫建築腳本

參考寫得最完整的 `terr_gold_70.py`（室內、銅框、石雕、豎井）和 `terr_gate_70.py`（戶外、花園、大門）。骨架：

```python
import dream_kit as kit, copper_trim as trim
from dream_kit import G, SMOOTH, ROCK, log, parts     # G：{(x, y, z): '方塊[狀態]'}

room(); frames(); middle(); plants(); hangings()       # 每個函式一件事
cells = trim.place(G)                                  # 斜的零件分給空格
kit.write(NAME, mechs)                                 # 寫 nbt 和 _mechs.json
```

順序：大形狀 → 開口 → 框和邊 → 大件物品 → 走路檢查 → 植物 → 小裝飾 → 清理 → 寫檔。清理用 `kit.trim()` 拿掉碎塊、`kit.no_pits()` 填坑；`kit.bumps()` 只列出單獨凸出的方塊，要自己處理。舊腳本不一定都有叫，先看那支自己的結尾。植物放在走路檢查之後，才不會種在路上。

- `kit.parts('SR2 名字的 regex', 條件)` 取得 SR2 放那種物件的每個位置，照著放。不要用亂數決定雕像、燈、吊飾的位置。溫室的腳本多半從 `terr_hall_70.py` 拿 `parts`，用法一樣。
- 亂數只用在草和花，而且要固定種子，不然每次重跑都不一樣。
- `log[...]` 計數，結束時印出來，和 SR2 的數量對照。
- 旁邊已經蓋好的建築用 `kit.beside()` 讀進來，兩棟才接得起來、不重疊。
- 大面積用一種磚加它自己的階梯和半磚。想要變化時加線腳、壁柱、拱、銅帶，不要混磚。

## 圓和斜

使用者最在意的一點，說過很多次。依情況選工具：

| 東西 | 用什麼 |
|---|---|
| 沿任何曲線走的銅邊、圓窗框、肋條 | `copper_trim.py` 的 `arc`、`bar`、`line`、`sr2()` |
| 圓牆、圓柱面、圓地板的環狀板 | `terr_gold_70.py` 的 `drum()`、`rings()` |
| 斜的、彎的玻璃 | `trim.pane()`、`trim.hood()`；圓邊玻璃用 `smooth_glass.py`、`round_pane.py` |
| 石拱、筒形拱頂 | `round_lining_model.py`、`ww_lining.py` |
| 圓石柱 | `round_pillar_model.py`、`kit.column()` |
| 正對東西南北、直徑是奇數格的金色圓環 | 現成的 `labyrinth_brass_ring_d*`（`kit.ring()`） |
| 圓水管 | `pipe_lines.py`，零件要彼此連接 |

- 圓框兩種都可以：平貼在正的牆上、大小剛好就用金環；斜的、曲面上的、或同一間已經用 `copper_trim` 的就用 `copper_trim`。同一間不要混兩種。
- 圓框斷一段時，先查是哪種：SR2 的資料本來就缺、讀資料的迴圈漏了一段（常見是跨過 0° 的那段）、還是格子被別的方塊占走而沒地方畫。`trim.place()` 只能放在空格。
- 零件切成約一格長，每段貼到最近的空格去畫。`copper_trim_parts.json` 只能往後加，舊編號已經寫在別棟的 nbt 裡。
- **兩段相接的地方要重疊一點或加一個小釘**，不然會看到一條天空。
- **不能有兩個面在同一平面上**，會閃。差半個像素就夠。

## 環境和裝飾

- **石雕、燈、吊飾、水管頭、銅格柵、花盆**：照 `parts` 的位置，每個都要有支撐。
- **植物**：先分群再放，群和群之間留空。路上、門口、機關、光束、噴泉的路徑先用 `KEEP` 保留。
- **樹**：一律走 `mod_trees.plant()`。它用模組自己的樹幹和葉片，樹冠之間會留空，柏樹有藍到綠的漸層。放不下會回傳 None，換位置，不要硬塞。
- **藤蔓**：掛在牆上或從頂上垂下來，上面要有東西撐著。
- **光**：每個房間有一個主光源和幾個弱光。暗的地方用光引導視線到門或機關，不要平均亮。

## 機關

- 會動的東西（門、升降台、按鈕、光源、收集器）寫在 `<名>_mechs.json`，**不放進正式的 nbt**。動態由 `mechanic/rising/RisingRoute` 處理：開關、門、沉下或升起的柱子、光束改方向都已經有了，先看能不能直接用。
- 每個機關都寫：位置、朝向、開什麼、出處。沒有證據的寫「推測」。
- 傳送門、門、噴泉要在 mechs 裡寫到哪裡、噴多高。預設噴泉大約送 21 格高。
- 還沒放進地圖之前，`ON_THE_MAP` 保持空的。

## 離線檢查

`check_all.py <名>` 會同時跑下面全部，每項印一行：

| 檢查 | 抓什麼 |
|---|---|
| `check_states.py` | 打錯的方塊名和狀態 |
| `check_building.py` | 和別棟重疊、會流出來的水、懸空的東西 |
| `check_pits.py` | 掉進去出不來的洞 |
| `mod_trees.py check` | 用到原版樹幹的樹 |
| `materials.py --check` | 色票外的金屬、沒登記的貼圖 |
| `hand_painted.py` | 使用者手繪的圖有沒有被蓋掉 |

有斜零件的建築，單獨跑 `check_building` 會報很多「separate pieces」，因為它只看方塊的面有沒有相鄰。`check_all.py` 已經把純粹是斜零件、藤蔓、隱藏光源的那些濾掉，剩下列出來的（石頭、雕像、燈）逐個看。`check_states` 的「look at」只是請你看一眼，「wrong」才是錯。要看全部輸出加 `--full`。

圓的零件另外有 `check_missing_faces.py`（缺面）和 `check_hairlines.py`（接縫細線）。改了模型就跑 `CoplanarFacesTest`、`NoCoplanarFacesTest`、`LabyrinthMaterialsTest`、`AssetIntegrityTest`。

## 遊戲照

- 指令看 WORKFLOW.md 第 4 節。一定要先拿遊戲鎖、靜音、用環境變數。
- 鏡頭至少要有：玩家會走進來的方向、全景、最重要的裝飾近看、斜著看圓的地方、站著看頭頂。改前改後用**同一個位置**。
- 遠處臨時蓋的場景，光可能沒算完：燈旁邊的牆太暗、門洞太亮。玩家到了之後呼叫 `level.getLightEngine().checkBlock(pos)`，再拍。
- 測試場景要用和地圖一樣的擺法（`setKnownShape(true)`），不然藤蔓和燈會掉下來，看起來像建築的錯。
- 對照圖三欄：SR2｜改前｜改後，繁中標題，寫清楚哪些還沒進遊戲。

## 踩過的坑

- 重建會丟掉手工修正（見 SKILL.md 第 1 步）。
- 故事結構的 nbt 用「蟲蛀石頭」當記號，放進世界才換成當地的石頭。離線圖要自己換，不然顏色是錯的。
- 轉換器會讓圓石頂多出一圈高一格的邊，用 `level_tops.py` 修。
- 模型零件不能有「沒有任何面的 element」，遊戲會拒絕載入整個檔案。
- `dynamicShape()` 的方塊會被一桶水沖掉，連不可破壞的也會。加 `.forceSolidOn()` 或覆寫 `canBeReplaced(state, fluid)`。
- 舊存檔走過的區塊不會更新。改 `LabyrinthLayout` 會讓舊存檔的迷宮接不起來，所以放進地圖要集中一次做，而且先問使用者。
- GameTest 裡的實體（掉落物、生物）只有起始區塊會動，離起點遠的測試會時好時壞。
