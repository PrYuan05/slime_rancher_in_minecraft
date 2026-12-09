# 手畫形狀產生器（32 格）

這裡的腳本產生 `sr2_icons.py` 的 `HIRES[...]['shape']` 字母表。
`sr2_icons.py` 會自己加深框和白框，再把五官貼在 256。
寫好的形狀已經存在 `sr2_icons.py` 裡，重新產生圖示不需要這些腳本。只有要改形狀時才用。
棉花兔和蝙蝠的形狀是直接在 `sr2_icons.py` 裡逐行手打的，沒有產生器。其他 8 隻的產生器輸出和存好的形狀逐格相同。
量子、輻射、馬賽克是一代史萊姆，SR2 匯出裡沒有圖示。原圖改用 Slime Rancher 維基的圖，放在 `sr2_resource/_wiki_extra/`（WebP 轉成 PNG，不進 git），`sr2_icons.py` 的 `WIKI_SLIMES` 會自動找到。
量子、輻射有 SR2 風格的平面圖示；馬賽克只有一代的立體算圖，所以五官用 `face_dark` 只取很暗的像素，眼睛反光用 `face_glint` 補回來。

一律從 repo 根目錄執行：

```
python -I docs/art_spec_v7/batch_e/hand_shapes/gen_<名稱>.py > shape.txt                        # 印出 32 行字母
python -I docs/art_spec_v7/batch_e/hand_shapes/set_shape.py slime_<名稱> shape.txt              # 寫回 HIRES 的 shape
python -I docs/art_spec_v7/batch_e/hand_shapes/hi_show.py slime_<名稱> out.png                  # SR2｜我們放大 2 倍｜64/32/16
python -I docs/art_spec_v7/batch_e/hand_shapes/srcells.py slime_<名稱> 9 grid.png               # 量原圖：每格最近的顏色＋格線圖
```

## 畫法

1. 用 `srcells.py` 的格線圖量出每個部件的位置。
2. 每個部件寫成多邊形、橢圓或線段，用格座標描述。
3. 每格取 8×8 個取樣點，以多數決定這格的字母。
4. 由後往前畫：翅膀和後面的水晶先畫，接著身體，最後是前面的部件。
5. 補上增加層次的處理：
   - **重疊**：後面那塊貼著前面那塊的一格改成暗色，兩塊才分得開。
   - **陰影**：插在身體上的東西，下方的身體加 1 格陰影。
   - **同色部件**：顏色接近的兩個部件，中間用 `D`（框色）隔開。
   - **清理**：1 格的凸點刪掉，避免外框出現 1 px 尖刺。浮在外面的部件和身體之間至少留 1 格空白。
6. 細的、精緻的東西不畫進 32 格，改在 256 疊一層。例如五官、棉花兔的鬍鬚、眠雲的星星。
