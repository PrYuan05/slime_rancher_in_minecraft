# 交接給地形 session：地表與植被貼圖（2026-12-08，模型材質 session）

使用者先請模型材質 session「先畫地形草葉石」，之後分工規則（[COORDINATION.md](COORDINATION.md)）把地表與植被方塊移交給地形 session。下面這些**已經改過、維持現狀不回復**，之後由地形 session 接手；模型材質 session 不會再改。

## 已改的檔案

**貼圖（27 張，`textures/block/`）**：腳本 [`docs/art_spec_v7/terrain/paint_terrain.py`](../art_spec_v7/terrain/paint_terrain.py)，原檔備份在 `.texture_backups/2026-12-08_terrain_paint/`。
- Starlight：`starlight_pink_grass_top/_side`、`starlight_blue_grass_top/_side`、`starlight_dirt`、`starlight_pink_leaves`、`starlight_blue_leaves`
- Ember：`ember_grass_top/_side`、`ember_teal_grass_top/_side`、`ember_soil`、`ember_cypress_leaves`
- Powderfall：`frozen_stone`、`icy_glacier_stone`、`frozen_stone_bricks`
- 樹：`redwood_log/_log_top/_leaves`、`aurora_pine_log/_log_top/_leaves`
- Rainbow（tintindex 灰階）：`rainbow_grass_top`、`rainbow_grass_side_overlay`、`rainbow_short_grass`、`rainbow_tall_grass_bottom/_top`

**模型（工法 G，UV 密度修正）**：`aurora_flower`、`ember_spike_flower`、`star_bloom_flower`、`starlight_glow_shroom_blue/_pink` 拿掉 `rescale`，十字平面拉長到 16 寬（16 texel/格）。備份在 `.texture_backups/2026-12-08_texel_density/`。

## 做法（要繼續改可以照這個）

- 工法 C：原版同類貼圖當骨架（翻轉＋環面位移），依明度排名重映射到依 Step 2 公式產生的色相偏移色階，再疊各區特徵簇（星光亮點、焦土、霜簇、極光粉點）。每種方塊的骨架、色階、現實參照見 [`MATERIAL_BRIEF.md`](../art_spec_v7/terrain/MATERIAL_BRIEF.md)。
- **依生成時的鄰居決定**（使用者要求：生成用的方塊要對照下方與周圍）：
  - 星光草下面是原版 `dirt` → 側面泥土帶直接用原版 dirt 排列（和下面那格無縫接），`starlight_dirt` 用原版 dirt 色盤。
  - 餘燼草（新群島地形）下面 1~2 格是原版 `coarse_dirt`，周圍 tuff／basalt／blackstone → 側面泥土帶與 `ember_soil` 用 coarse_dirt；草頂面明度壓在 0.44~0.82。
  - 凍石周圍是雪、浮冰、藍冰、冰河石 → 凍石用 deepslate 的水平層理，和冰的斜紋分開；冰河石偏青白（H≈190），和浮冰的紫藍拉開。
  - 若地形 session 改了這些方塊的下層（例如星光草改鋪在別的土上），側面泥土帶要跟著換骨架：改 `paint_terrain.py` 裡 `grass_side(vanilla('dirt'), ...)` 的第一個參數再重跑。
- 檢核：剩下的警告都不多於同類原版貼圖（詳見 MATERIAL_BRIEF.md 末段）。
- 驗證場景：`StageCaptureHelper` 的 `review_models` 第 15~18 段與第 22 段 `terrain_context`（`stack:下|上`，把每種草疊在它生成時的下層方塊上）。截圖在 `docs/collab/models_review/`。

## 沒做的

- 遊戲內的重畫後截圖本來要接著拍（鎖已依規則取得、拍完會釋放），拍完的圖放 `docs/collab/models_review/terrain_after/`，這之後的判斷交給地形 session。
- 第二批其他方塊（資源節點、Labyrinth 磚、Prisma 機關、物品）仍在模型材質 session 的範圍，尚未重畫。
