# 晶粉物品貼圖（24 種）：繪製前設定卡（minecraft-texture-crafter Step 0）

產生：`python3 docs/art_spec_v7/plorts/paint_plorts.py` → 直接寫進 `src/main/resources/assets/mcslime/textures/item/<種類>_plort.png`，最後自動跑 18 項檢核（`--kind item`，零 ❌）；`plorts_sheet.png` 是對照預覽（左：本作 16×16 放大；右：SR2 原作圖示）。

![](plorts_sheet.png)

1. **是什麼**：史萊姆吃東西後產出的晶粉（plort），可以賣給村民、放進精煉爐。
2. **特性**：SR2 的晶粉是「圓角的小果凍方塊」，表面光滑、有一顆白色反光點。這裡畫成**等角視角的方塊**（頂面亮、左面固有色、右面暗，四角各倒 1 px），和原版方塊物品同一種讀法；頂面右上一顆近白的反光點。每一種再疊上 SR2 圖示上的特徵。
3. **現實參考**：方糖、果凍塊、拋光的寶石方塊。
4. **原版基準**：原版方塊物品的等角三面明暗、`item/emerald`（物品外框與高光的畫法）。
5. **色盤**：主色取自 SR2 晶粉圖示（`references/icons/*_plort_sr*.png` 的主色相），用同一個公式推出 6 階＋反光點：亮部往黃（暖）、暗部往藍紫（冷），結構階 ΔV 約 11–14%，外框是最暗的冷色（不是純黑）。
6. **每種的特徵**（全部 ≥2 px 的像素簇，沒有孤兒像素）：

| 種類 | 主色 | 特徵 |
| :-- | :-- | :-- |
| pink | 粉紅 | 無（基本款） |
| honey | 琥珀 | 頂面蜂巢格 |
| puddle | 水藍 | 水波亮線 |
| tabby | 灰 | 虎斑條紋 |
| rock | 藍 | 頂上灰色岩刺 |
| phosphor | 淡紫 | 頂面暖白光球 |
| cotton | 奶油 | 頂面柔軟亮面 |
| angler | 藍 | 右上黃色誘餌燈 |
| batty | 深紫 | 下緣洋紅帶 |
| flutter | 粉橘 | 紫色斑點 |
| ringtail | 棕 | 兩道淺色環紋 |
| boom | 紅 | 黃色裂紋 |
| rad | 綠 | 深色刻面 |
| crystal | 藍紫 | 青色晶刺 |
| hunter | 深栗 | 頂面更深（雙色） |
| fire | 紅橘 | 左上火焰 |
| quantum | 黃 | 錯位殘影條紋 |
| dervish | 紫 | 淡紫漩渦帶 |
| tangle | 綠 | 兩側黃色葉片 |
| mosaic | 藍 | 琉璃拼塊：三個面切成多塊（藍／綠／橘／黃／洋紅），保留各面明暗，每片右、下緣暗一階當陰影＋白色星芒（使用者選定版；孤兒像素併入明度最接近的鄰色） |
| saber | 棕褐 | 深色鋸齒（劍齒） |
| yolky | 奶油 | 頂面蛋黃 |
| twin | 頂面藍、側面紅 | 照立方體分色，頂面與側面交界一道淺藍線 |
| sloomber | 淡紫 | 白色星芒 |

pink／honey／puddle 原本的寶石形貼圖已換成同一套造型（舊檔在 git 歷史 `9e0a423`）。
物品只做了註冊、模型、貼圖與名稱（中文照 `slime_specs.json` 的 `name_zh` 改成「○○結晶」），還沒有接到 `SlimeSpecies`（基準價、收購職業、精煉用途由 Antigravity 決定）。
