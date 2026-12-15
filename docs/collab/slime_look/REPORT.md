# 史萊姆外觀分析（2026-12-15，材質 session）

使用者的要求：用材質技能（生物貼圖工法 F）重新分析所有史萊姆外觀；SR2 參考要同時放「遊戲內畫面」和「wiki 圖檔」，查不到標「無」。
使用者看過初步結果後補充：「現在模組的都不是針對3D視角去畫就有點奇怪」。這成為本次分析的主軸。

## 對照圖

- `slime_analysis_overview.jpg`：28 種一覽，框色是優先順序。
- `slime_analysis_1.jpg` ～ `_4.jpg`：每種一列，欄位如下：
  1. SR2 遊戲內
  2. SR2 wiki 圖示
  3. 模組遊戲內正面
  4. 模組貼圖 3D：斜前、背面、上方
  5. 問題
- 產生方式：
  - 對照圖：`python -I docs/art_spec_v7/slime_tex/analysis_2026_12/make_sheets.py <輸出資料夾>`
  - 模組實機照：`MCSLIME_CAPTURE_STAGE=audit_all`
  - 3D 預覽：`docs/art_spec_v7/slime_tex/slime_body_preview.py`，照 `SlimeBodyMesh` 的網格和 UV 重做的離線版。

## 參考來源

- **wiki 圖檔**：slimerancher.wiki.gg 的 Slimepedia 圖示，存在 `docs/art_spec_v7/references/icons/`。
  - Honey、Puddle、Gold、Lucky、Shadow、Hyper 改用 `sr2_resource/_UI_Export` 的同一批遊戲圖示。
  - Mosaic 用 SR1 圖示。
- **遊戲內畫面**：wiki 上的 slime 頁面幾乎沒有實機圖，只有 Angler 有。所以改用下列來源：
  - Steam 商店截圖（`references/steam/`）。
  - 以前收的實況縮圖（`references/youtube/`）。
  - 這次從 YouTube 抓的 Pink 畫面。
- **YouTube 機器人驗證**：抓到 Tabby 時跳出「確認你不是機器人」，照規定停止，沒有用 cookies，也沒有換播放器。
- **有可靠遊戲內畫面的 13 種**：Pink、Angler、Tabby、Cotton、Dervish、Batty（Largo）、Hunter（Gordo 縮圖）、Ringtail、Saber、Sloomber、Twin、Yolky、Tangle。
- **其他 15 種標「無」**。Puddle 那張畫面在水裡看不清楚，也標「無」。
- **SR2 原檔貼圖**（`sr2_resource/Assets/Actor/Material/Slime/Texture/`），可以拿來核對花紋：
  - Hunter 眼罩帶、Tabby 條紋、Dervish 波浪紋、Saber 口鼻：`body_stripes_*`
  - Boom 裂紋：`boomslime_cracks`
  - Rock 岩球、Angler 肚子遮罩、Flutter 翅膀紋路
  - Tarr 花紋

## 共通問題（每一隻都有）

1. **貼圖不是照 3D 畫的**。
   - 身體是圓角方塊網格，每個面用貼圖上一塊 10×10，外圈再加 1 px。
   - 現在 6 個面各自當平面小圖畫，花紋到稜邊就斷，背面常常空白。
   - 例子：Hunter 的眼罩帶在側面只畫一半、背面沒有；Twin 的紅藍分界是每面各一條鋸齒線。
2. **每面外圈 1 px 的「外框」顏色不同**，包到圓角上變成一條條格線。
3. **方形亮點**：頂面和側面畫了方塊亮點，在圓滾的身體上變成方塊。程式已經有算好的反光層，這些亮點是重複的。
   - 有這個問題的：Pink、Puddle、Honey、Gold。
4. **盒中盒**：半透明殼裡的核心是一個圓角方盒，透過殼看得到盒子的邊。
   - 最明顯的：Crystal、Phosphor、Quantum、Shadow、Hyper、Rad、Fire。
5. **Largo 不帶副種族的花紋**：身體只用主種族的貼圖，副種族只混入反光和光暈的顏色。所以 Pink×Hunter 沒有眼罩、Pink×Tabby 沒有條紋、Pink×Boom 沒有裂紋。
6. **身體比例偏高、偏方**：SR2 是寬圓的水滴形，模組實機看起來比較高。
   - 這要改共用的 `SlimeBodyMesh`，動手前要先向協調 session 報備。
   - 比例是用近距離實機照判斷的，鏡頭透視可能有影響，**不確定**，要再用遠一點的鏡頭確認。
7. **用不到的檔案**：pink／honey／puddle／tarr 的 `_halo.png`、`twin_slime.png`，程式都沒有讀。

## 各種族（優先 A → C）

| 優先 | 種族 | 主要問題 |
| :-- | :-- | :-- |
| A | 獵人 Hunter | 眼罩帶只在正面，要繞全身一圈 |
| A | 環尾 Ringtail | 深色帶、淺色口鼻只在正面；SR2 是淺色面罩加淺色肚子 |
| A | 雙子 Twin | 紅藍分界每面一條鋸齒線；SR2 是同一個身體紅藍各半，新月形分界繞身體 |
| A | 虎斑 Tabby | 條紋只有頂面、背面幾條 1 px 細線；SR2 從背上往兩側垂下 |
| A | 爆炸 Boom | 裂紋每面各自亂畫，有 49 色；SR2 是連續的發光裂紋網 |
| A | 旋風 Dervish | 少了繞身體一圈的波浪橫紋 |
| A | 磷光 Phosphor | 少了正面肚子的大發光圓斑 |
| A | 馬賽克 Mosaic | 彩色條只貼在稜邊，像貼紙框；SR1 是玻璃殼裡一片片磁磚 |
| B | 粉紅 Pink、水窪 Puddle、蜂蜜 Honey、黃金 Gold | 方形亮點、格線、核心方盒 |
| B | 水晶 Crystal | 殼太透、核心方盒明顯；明度跨度只有 0.16 |
| B | 量子 Quantum | 頂面、側面有幾條不連續的亮線 |
| B | 鮟鱇 Angler | 下巴淺色帶只在前半；SR2 肚子到下巴是連續青色 |
| B | 劍齒 Saber | 191 色、孤兒像素 44%，是噴槍雜訊；口鼻要照立體位置畫 |
| B | 棉花 Cotton | 243 色漸層雜訊；少了淺色口鼻 |
| B | 幸運 Lucky | 頂面、背面幾條淺色線像破圖 |
| C | 蝙蝠、蝴蝶、岩石、藤蔓、瞌睡、蛋黃 | 純色可以，只要去掉格線 |
| C | 火焰、亢奮、輻射、暗影 | 核心方盒 |

## 生物貼圖檢核（`inspect_mob_texture.py`，門檻來自原版 32 張生物貼圖）

| 結果 | 貼圖 |
| :-- | :-- |
| ⚠️ 色數太多 | cotton 243、saber 191（孤兒 44%）、boom 49 |
| ⚠️ 明度跨度太平 | crystal 0.16、rad 0.18、lucky 0.19、hunter 0.25 |
| ⚠️（沒用到的檔案，不必修） | `_halo` 系列 |
| ✅ 全過 | 其他 |

數字過關不代表好看。上面的 3D 斷裂問題，檢核腳本量不出來。

## 建議的升級做法（要使用者選定後才動手）

1. **改成照 3D 畫**：
   - 每個貼圖像素先換算回身體表面的 3D 位置和法線（`slime_body_preview.texel_positions`）。
   - 花紋依位置來畫，跨面自然接上：Hunter 的眼罩帶是一圈高度帶，Tabby 條紋從背脊往下，Twin 是繞身體的新月分界，Boom 是 3D 裂紋網。
2. **拿掉外框格線和方形亮點**，亮光交給程式的反光層。
3. **核心改成不明顯的柔和內光**，不要看到盒子邊。這只動貼圖，不動程式。
4. **一次一隻**：每隻先給改前／改後對照圖，包含 SR2 兩種參考、3D 預覽和遊戲內截圖。使用者 OK 才寫入，寫入前備份到 `.texture_backups/`。
5. **要動程式的，先報備協調 session 再做**：
   - Largo 帶副種族花紋、身體比例，要改 `SlimeBodyMesh` 和渲染器。
   - Phosphor 肚子圓斑如果要用發光層，要改 renderer。
