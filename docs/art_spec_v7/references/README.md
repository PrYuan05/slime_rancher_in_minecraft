# art_spec_v7 參考圖索引（SR2 Batch 1–4）

蒐集日期：2026-11-29。全部圖片版權屬 Monomi Park，只作為內部美術參考，不打包進 mod。

| 資料夾 | 內容 | 來源 |
| :-- | :-- | :-- |
| `icons/` | 每種史萊姆的 Slimepedia 圖示：`<種>_slime_sr2.png`、`_plort_`、`_gordo_`（Fire、Yolky 沒有 Gordo）。Rad、Quantum、Mosaic 是 `_sr1.png`（SR2 還沒有收錄，見下方說明）。`saber_sketch_sr1.png` 是 SR1 的劍齒史萊姆草圖。 | slimerancher.wiki.gg（MediaWiki API `list=allimages`），檔名對照 `File:<Name><Slime/Plort/Gordo>IconSR2.png` |
| `ingame/` | Angler 的實機截圖：進食（2 張）、開心、暈眩、野化、Angler×Phosphor Largo 閃光（`AnglerSparkle.png`）、野生群體（`WildAnglers.png`） | wiki.gg「Angler Slime」頁面的圖庫（玩家上傳的遊戲畫面） |
| `steam/` | SR2 Steam 商店的 13 張官方實機截圖（已縮成 1280 寬），可以看到 3D 材質、光暈與比例 | Steam appdetails API，app 1657630 |
| `contact_sheet_slimes.png` | 22 種圖示總覽（含 Pink 對照） | 由 `icons/` 產生 |
| `contact_sheet_ingame.png` | 實機截圖總覽 | 由 `steam/`、`ingame/` 產生 |
| `palette_samples.txt` | 從圖示取的主色（中位切分 8 色、排除白外框），附 HSV | 由 `icons/` 產生 |

## 實機截圖裡看得到的種族

| 截圖 | 看得到的史萊姆（3D 參考重點） |
| :-- | :-- |
| `steam/sr2_steam_01.jpg` | 多種史萊姆在牧場上（Phosphor、Flutter 蝶翼、Honey、Pink 等），遠景，看材質與光暈用 |
| `steam/sr2_steam_02.jpg` | 右：**兔耳 Largo**（粉白色，兔耳＋鬍鬚，疊在 Pink 上）；左：**深色兔耳＋誘餌燈 Largo**，是「耳朵和誘餌燈同時存在」的原作實例（X1 規則的依據）；中下：Batty 風格的紅眼小史萊姆 |
| `steam/sr2_steam_03.jpg` | 右：紫色大型 **Batty Largo**（大耳張開，看得出耳膜厚度）；左上：綠色 Tangle（頭頂花）；中：Phosphor×Cotton 類的發光兔耳 Largo；右下：帶鰭的綠色 Largo |
| `steam/sr2_steam_05.jpg` | Crystal 晶簇（藍色半透明六角柱，底部帶暖色反光）、紅色史萊姆 |
| `steam/sr2_steam_06.jpg` | Boom 的爆炸特效、Cotton、Tabby |
| `steam/sr2_steam_07.jpg` | 近景**白色貓耳 Largo**（「^」瞇眼、ω 嘴）：貓耳比例、臉的大小與身體比例 |
| `steam/sr2_steam_09.jpg` | Dervish（土星環＋龍捲風）、Cotton：土星環約 1.7 倍身寬，很薄 |
| `steam/sr2_steam_10.jpg` | Angler（左下藍色，誘餌燈在夜裡發光）、Pink |
| `steam/sr2_steam_11.jpg` | 雷暴中的**貓耳＋觸角＋昆蟲翅 Largo**（Phosphor×Tabby 類，暈眩眼），是「耳朵、觸角、翅膀三個槽位並存」的原作實例 |
| `ingame/*` | Angler：背鰭、胸鰭、尾鰭、誘餌燈、大嘴吞雞，Largo 的閃光 |

## YouTube 實況縮圖（`youtube/`，第 2 輪補齊多角度）

檔名是 `<種>_<YouTube 影片 ID>.jpg`，來源網址是 `https://www.youtube.com/watch?v=<ID>`，影片標題與頻道見 `youtube/SOURCES.txt`。只收遊戲內畫面或官方 3D 圖，同人畫作已排除。

| 種族 | 看得到什麼 |
| :-- | :-- |
| Ringtail | 側面直立膠囊尾＋石化對照（`8PO9nCrpzOY`）、背面（`rHj-enyAU1k`）、正面近景、夜間 |
| Hunter | 背面頭罩與耳朵（`i1d99_x40nA`，SR1）、正面（SR1）、Largo（SR1）、SR2 實機、Gordo、隱身 |
| Saber | 官方 3D 主視覺（`yevHIZWwBL0`）、Gordo 近景 |
| Sloomber | 鐘形側面、近景、群體、夜間 |
| Twin | 官方 3D（`sNGHsa9tA98`：新月分色、公轉球）、3D 側面 |
| Yolky | 3D 側面（蛋白厚度）、正面、實機群體 |
| Tangle | 3D 花瓣層次、實機 |

## 已知限制

- **Rad、Quantum、Mosaic 不在 SR2**：照 SR1 圖示的造型、用 SR2 的果凍材質重製（使用者已確認）。
- 從這台伺服器下載 YouTube 影片會被擋（要求登入驗證），所以沒辦法逐格截圖，用的是影片縮圖（1280×720，多半是遊戲內畫面）。Hunter 的 SR2 多角度實機圖仍少，背面參考是 SR1 的；兩代 Hunter 造型相同。
