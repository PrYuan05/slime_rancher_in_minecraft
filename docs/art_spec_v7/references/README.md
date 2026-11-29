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

## 已知缺口（Open）

- **Rad、Quantum、Mosaic 不在 SR2**：wiki.gg 的 `Category:Slimes (SR2)` 沒有這三種（2026-11-29）。本專案用 SR1 圖示的造型，按 SR2 的果凍材質重新設計，規劃書裡標成「SR1 來源」。
- **Hunter、Saber、Sloomber、Twin、Yolky、Tangle、Ringtail** 目前只有 Slimepedia 圖示（正面），沒有多角度的實機截圖。wiki.gg 這些頁面的圖庫是空的；YouTube 實況截幀需要下載影片，這次沒有做。側面、背面的比例（尾巴長度、耳朵厚度）是依圖示加上同類種族推估的，實作前建議補幾張遊戲內 3/4 視角截圖（見 `docs/collab/PARTNER_PROGRESS.md` 的待決事項）。
