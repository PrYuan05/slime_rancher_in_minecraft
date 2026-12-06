# Gordo 補齊與新史萊姆特性：規格書（請審閱後再實作）

> 狀態：**只有規格，尚未動工**。標「待決定」的地方需要你拍板。
> 資料來源與可信度都標在每一節；找不到來源的地方我寫「查無資料」，不補腦。

## 0. 資料來源與限制
- 主要來源：[GGRecon — Slime Rancher 2 Gordo 位置](https://ggrecon.com/guides/slime-rancher-2-gordo-locations)（2022-10 的文章，遊戲之後有更新，細節可能過時）；[Prima Games](https://primagames.com/tips/slime-rancher-2-all-gordo-slime-locations)、[Destructoid（Shadow）](https://destructoid.com/?p=978545)、[GamePressure（Hyper）](https://www.gamepressure.com/newsroom/how-to-find-new-hyper-slime-in-slime-rancher-2/zb867f) 的搜尋摘要。
- **Fandom Wiki 對自動化存取回 HTTP 402，Progameguides 回 403，讀不到**。遊戲內截圖我沒辦法取得。
  → 鐵律 3 要求先看 SR2 實機截圖：Gordo 神殿的造景我需要你提供截圖（或同意我用 YouTube 縮圖／影片擷圖，之前做真空槍時用過的方式）。**沒有截圖前，下面的「造景」只是依文字描述的草案。**
- 各 Gordo 要餵幾份食物：來源**都沒寫數字**（只有 GameShedge 一句「約 15～30 份」，我沒讀到原文，不採用）。本專案沿用 `GordoSlimeEntity` 現有的目標值。

## 1. 現況（main）
- 神殿以 7 個生態類別各有一個 template pool（plains／forest／mountain／desert／jungle／snowy／coast），每個池挑一座 `gordo_shrine_<物種>.nbt`，神殿內含 `mcslime:gordo_slime`（帶物種）與一個 `treasure_pod`。
- 目前 **14 種** 有神殿：Pink、Cotton ／ Honey、Tabby、Flutter ／ Rock、Crystal ／ Dervish、Boom、Quantum ／ Tangle ／ Saber ／ Angler、Puddle。
- 24 種史萊姆的 Gordo 實體本身是通用的（物種是資料），所以缺的只是**神殿造景與放進生成池**。

## 2. SR2 實際有 Gordo 的物種 vs 本專案

| 物種 | SR2（GGRecon 列的 13 隻） | 本專案現況 |
| :-- | :-- | :-- |
| Pink、Cotton、Phosphor | Rainbow Fields | Pink、Cotton 有；**Phosphor 缺** |
| Rock、Batty、Crystal、Tabby、Boom | Ember Valley | Rock、Crystal、Tabby、Boom 有；**Batty 缺** |
| Ringtail、Hunter、Honey、Angler、Flutter | Starlight Strand | Honey、Angler、Flutter 有；**Ringtail、Hunter 缺** |
| Dervish、Quantum、Saber、Tangle、Puddle | 所列來源**沒有**（可能是新版本，查無資料） | 已有（專案自行加的） |
| Rad、Fire、Mosaic、Yolky、Twin、Sloomber | 所列來源**沒有** | 無 |

**必補（SR2 有、本專案缺）：Phosphor、Batty、Hunter、Ringtail。**
**待決定（SR2 來源查無）：Rad、Fire、Mosaic、Yolky、Twin、Sloomber 要不要也做？** 我建議先不做，除非你有這些 Gordo 的 SR2 截圖。

## 3. 四座必補神殿規格（依 GGRecon 描述）

| 物種 | SR2 位置與造景（來源） | 轉成 Minecraft 的草案 | 放進哪個 pool | 餵食（本專案喜好） | 特殊 |
| :-- | :-- | :-- | :-- | :-- | :-- |
| **Phosphor** | Rainbow Fields 南邊，守著海灘邊的洞口；洞裡有寶藏艙 | 小洞穴入口＋海灘石磚台，Gordo 擋在洞口，洞內放 treasure_pod | coast | 水果，最愛 Cuberry | 洞內寶藏艙（現有 treasure_pod）；夜行物種，Gordo 本身白天也在 |
| **Batty** | Ember Valley 西南大洞穴，低層、岩漿湖旁 | 洞穴風格神殿：深板岩磚＋岩漿池 | desert（惡地／熔岩感最接近） | 水果，最愛 Pomegranate（石榴） | 岩漿池旁；周圍放螢光苔蘚 |
| **Hunter** | Starlight Strand 西側，蘑菇樹後的岩石凹處，有通往捷徑的門 | 石凹壁龕神殿＋蘑菇小景 | forest（含 Starlight Strand 標籤） | 肉，最愛 Roostro | 附近放一座小石門、一個寶藏艙 |
| **Ringtail** | Starlight Strand 粉紅區東南，跨過大石橋，周圍一圈 Flutter；**白天會變石像，要夜裡餵** | 石橋盡頭的圓台，四周擺 Flutter 雕像 | coast（含 Starlight Strand） | 肉或蔬菜皆可（無最愛） | **沿用現有 Ringtail 白天石化機制：白天不能餵，夜裡才行**（需要 Gordo 也套用石化判斷；待決定是否做） |

- 每座神殿 NBT 約 11×11 地基、與現有神殿同尺寸，內含：Gordo（物種正確）、一個 treasure_pod、造景方塊。
- NBT 產生方式：寫一個 Python 產生器（gzip NBT），和美術規格資料一起放 `docs/art_spec_v7/gordo/`，可重複產生、好檢查。

## 4. 驗收
- GameTest：對這 4 座神殿各放置一次，確認 Gordo 物種正確、有寶藏艙。
- 實機截圖：每座日／夜各一張。
- 神殿稀有度沿用現有 structure_set（spacing 24、separation 16）。

## 5. Shadow 與 Hyper 史萊姆（本專案都沒有）
- 兩者**確實存在於 SR2**（Grey Labyrinth 更新，見上方 Destructoid／GamePressure）。
- Shadow：在 Grey Labyrinth，容易找到，**難的是取得它的結晶**；結晶用來開 Grey Labyrinth 的太陽門和裝置，視裝置需要約 20～60 顆。
- Hyper：要先解開一個隱藏謎題才能解鎖，只能在 Grey Labyrinth；Hyper 結晶只能靠餵食 Hyper 史萊姆取得。解鎖步驟各來源說法不同（一說用 Angler 結晶對雕像、另一說要 Hunter 結晶 ×1 與 Radiant 投影器 ×3），我無法確認哪個正確。
- 本專案沒有 Grey Labyrinth，也沒有太陽門。**加這兩種等於新增 2 個物種，要走完鐵律 2 的 7 項**（實體、屬性、生怪蛋、渲染器、結晶與飲食、中英文與圖鑑、測試），還要決定 Largo 規則。
- **待決定**：
  1. 要不要加 Shadow／Hyper？（我建議先不加，因為它們的玩法綁在 Grey Labyrinth 這個區域上，沒有那個區域，單做史萊姆本體意義不大。）
  2. 如果要加，需要你提供 SR2 截圖（外觀與臉）。

## 6. Twin、Sloomber、Yolky 的遊戲特性與環境反應
- 搜尋結果只有 Yolky 有資料：出現在母雞巢附近，會從雞群裡冒出來；它對**餓的 Saber** 有特殊用途，並和 Thundercluck 雞搭配（[PCGamesN](https://www.pcgamesn.com/slime-rancher-2/new-egg-yolky-slime)；來源間對出現位置說法不一，也可能因版本變動）。
- **Twin、Sloomber：搜尋找不到任何行為資料**，所以我不編。
- main 現有（Antigravity 已做）：Yolky 會鼓勵母雞（`yolkyEncourageHens`）、Twin 雙連跳、Sloomber 夢境安撫周圍史萊姆。
- 我建議的下一步（**待決定**，需要你確認方向）：
  1. **Yolky**：餓的 Saber 附近時，Yolky 被吃／被追的互動（呼應來源）；母雞巢附近較容易自然生成。
  2. **Sloomber**：夜晚睡覺時在睡著的周圍生成「夢雲」，鄰近史萊姆更安靜（main 已有安撫，可補上對天氣的反應，例如下雨天更愛睡）。**這是我的創作，不是 SR2 原作**。
  3. **Twin**：兩個 Twin 靠近時互相同步連跳。**同樣是我的創作**。
  若你有這三種的 SR2 影片或截圖，請提供，我就改成依原作做。

## 7. main 技能特效整合成 Minecraft 風格
- Antigravity 在 main 加了技能動畫（Dervish 旋轉、Twin 轉圈、Rock 翻滾、Tabby 搖擺、Saber 後仰，見 `SlimeBodyRenderer` 的 `skill*` 欄位）和技能音效。
- 我這邊已有自製粒子系統（風、餘燼、輻射點、晶光等）。**待決定**：要我把這些技能動畫對應的粒子換成自製粒子嗎？我會先逐項對照後列出清單給你，不會直接改 Antigravity 的動畫。

## 8. 需要你回覆的清單
1. 四座神殿（Phosphor、Batty、Hunter、Ringtail）是否照上表做？造景要你提供 SR2 截圖，還是先照文字草案做？
2. Rad、Fire、Mosaic、Yolky、Twin、Sloomber 的 Gordo 要不要做？
3. Ringtail Gordo 是否要套用白天石化？
4. Shadow／Hyper 要不要加？
5. Twin／Sloomber／Yolky 的特性：照第 6 節方向，還是你提供原作資料？
6. 技能粒子是否替換成自製粒子？
