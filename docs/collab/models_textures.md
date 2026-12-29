# 模型與材質盤點（工法 G：texel 密度統一）

更新：2026-12-08。量測工具：`python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_model_uv.py`（物品加 `--target 32`）。修正腳本：[`docs/art_spec_v7/models/fix_texel_density.py`](../art_spec_v7/models/fix_texel_density.py)。覆寫前的原檔在 `.texture_backups/2026-12-08_texel_density/`（保留原路徑）。

## 規則

- 方塊、設施、樹葉、花菇：**16 texel/格**；`item/*_3d`（水果、蔬菜、玩具）：**32 texel/格**；plort 的 3D 方塊（`item/*_plort_3d`）每面就是整張 16×16，維持 16。
- 幾何對齊格線（16 → 1 單位、32 → 0.5 單位）；端點四捨五入會改變尺寸時保中心、尺寸取整（16 角塔板條 2.586 → 3）；防 z-fighting 的 epsilon（24.004）保留，只把 UV 取整。
- 平鋪貼圖（cream_stave、metal_band、giant_egg_* 等）不動，UV 大小 = 面大小、起點對齊像素並移回 0~16；超過 16 的元素先切開（treasure_pod）。
- 圖集（block/fruit3d、item/fruit3d、item/toy3d、item/veggie3d）：同一張貼圖的所有模型一起重新烘焙，最近鄰取樣、相同面共用、零件間留 1 px、尺寸取 2 的次方。
- 十字花／菇：拿掉 `rescale`，平面拉長到 16 寬。

## 結果

- 修正前：521 個模型中 175 個有問題（超出0~16 166 面、半像素 3125 面、非2次方 252 面、旋轉縮放 20 面）。
- 修正後：範圍內 **0** 面超出 0~16、**0** 面半像素、**0** 張非 2 次方、**0** 面旋轉縮放；方塊模型全部 16 texel/格，`item/*_3d` 除 plort 外全部 32 texel/格，沒有同模型混合解析度。
- 仍會被量測工具列出、按規定不改的：`giant_egg_briar`（使用者定稿，80×80）與 `*_crop_stage*`（作物不動）。
- 遊戲內前後對照：[`docs/collab/models_review/`](models_review/)（`compare_*.png` 左舊右新；`before/`、`after/` 原圖）。截圖場景：`$env:MCSLIME_CAPTURE_STAGE='review_models'; ./gradlew.bat runClient`。
- `./gradlew.bat test --offline`：78/79 通過，`AssetIntegrityTest` 全過；唯一失敗是地形 session 尚未 commit 的 `M5ProgressionAndArchipelagoTest`（story 結構 NBT 缺 air），與模型材質無關。

## 盤點表（第一批：UV／密度）

| 名稱 | 類型 | 問題（修正前） | 處理結果 |
|---|---|---|---|
| `block/advanced_gordo_snare` | 非立方體 | 半像素×40（16~16 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 40 面 UV |
| `block/advanced_gordo_snare_baited` | 非立方體 | 半像素×44（16~16 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 44 面 UV |
| `block/aurora_flower` | 非立方體 | 拉伸×4、不等比×4、旋轉縮放×4（12.57~16 texel/格） | 已修：16 texel/格；對齊 0 個元素、重設 2 面 UV；拿掉 rescale，平面拉長到 16 寬。**已移交地形**（之後由地形 session 負責） |
| `block/auto_feeder_tower` | 非立方體 | 半像素×210（15.56~16.01 texel/格） | 已修：16 texel/格；對齊 53 個元素、重設 210 面 UV |
| `block/cuberry_leaves_stage2_0` | 非立方體 | 擠壓×24（29.09~34.46 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/cuberry_leaves_stage2_1` | 非立方體 | 擠壓×24（29.09~34.46 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/cuberry_leaves_stage2_2` | 非立方體 | 擠壓×24（29.09~34.46 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/cuberry_leaves_stage2_3` | 非立方體 | 擠壓×24（29.09~34.46 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/cuberry_leaves_stage3_0` | 非立方體 | 擠壓×24（18.82~22.3 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/cuberry_leaves_stage3_1` | 非立方體 | 擠壓×36（18.82~22.3 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 54 面 UV；圖集重新烘焙 |
| `block/cuberry_leaves_stage3_2` | 非立方體 | 擠壓×24（18.82~22.3 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/cuberry_leaves_stage3_3` | 非立方體 | 擠壓×36（18.82~22.3 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 54 面 UV；圖集重新烘焙 |
| `block/ember_spike_flower` | 非立方體 | 拉伸×4、不等比×4、旋轉縮放×4（12.57~16 texel/格） | 已修：16 texel/格；對齊 0 個元素、重設 2 面 UV；拿掉 rescale，平面拉長到 16 寬。**已移交地形**（之後由地形 session 負責） |
| `block/garden_dome` | 非立方體 | 半像素×61（15.97~16 texel/格） | 已修：16 texel/格；對齊 11 個元素、重設 59 面 UV |
| `block/giant_egg_briar` | 非立方體 | 非2次方×252、拉伸×16、不等比×16（13.33~17.78 texel/格） | 不改：使用者手工定稿（80×80 非 2 次方，只記錄） |
| `block/giant_egg_candied` | 非立方體 | 半像素×32（16~16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 56 面 UV |
| `block/giant_egg_hen_hen` | 非立方體 | 半像素×32（16~16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 56 面 UV |
| `block/giant_egg_painted` | 非立方體 | 半像素×32（16~16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 56 面 UV |
| `block/giant_egg_sea` | 非立方體 | 半像素×32（16~16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 56 面 UV |
| `block/giant_egg_stony` | 非立方體 | 半像素×32（16~16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 56 面 UV |
| `block/giant_egg_thunder` | 非立方體 | 半像素×32（16~16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 56 面 UV |
| `block/gilded_ginger_crop_stage0` | 非立方體 | 擠壓×14、不等比×8（32.54~268.16 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/gilded_ginger_crop_stage1` | 非立方體 | 擠壓×20、不等比×12（24.17~467.84 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/gilded_ginger_crop_stage2` | 非立方體 | 擠壓×32、不等比×12（19.67~108.11 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/gilded_ginger_crop_stage3` | 非立方體 | 擠壓×32、不等比×8（16.91~93.02 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/harvester` | 非立方體 | 半像素×20（16~16 texel/格） | 已修：16 texel/格；對齊 2 個元素、重設 12 面 UV |
| `block/heart_beet_crop_stage0` | 非立方體 | 擠壓×30、不等比×12（44.57~75.92 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/heart_beet_crop_stage1` | 非立方體 | 擠壓×30、不等比×8（33.13~41.41 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/heart_beet_crop_stage2` | 非立方體 | 擠壓×36、不等比×12（26.98~120.75 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/heart_beet_crop_stage3` | 非立方體 | 擠壓×36、不等比×12（23.19~50.39 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/kookadoba_leaves_stage0` | 非立方體 | 擠壓×16、不等比×8（18.96~24.38 texel/格） | 已修：16 texel/格；對齊 8 個元素、重設 16 面 UV；圖集重新烘焙 |
| `block/kookadoba_leaves_stage1` | 非立方體 | 擠壓×39、不等比×4（21.33~56.94 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 39 面 UV；圖集重新烘焙 |
| `block/kookadoba_leaves_stage2` | 非立方體 | 擠壓×39、不等比×4（21.33~35.16 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 39 面 UV；圖集重新烘焙 |
| `block/kookadoba_leaves_stage3` | 非立方體 | 擠壓×39、不等比×4（17.99~25.48 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 39 面 UV；圖集重新烘焙 |
| `block/kookadoba_sapling` | 非立方體 | 擠壓×4（32~32 texel/格） | 已修：16 texel/格；對齊 2 個元素、重設 4 面 UV；圖集重新烘焙 |
| `block/master_gordo_snare` | 非立方體 | 半像素×40（16~16 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 40 面 UV |
| `block/master_gordo_snare_baited` | 非立方體 | 半像素×44（16~16 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 44 面 UV |
| `block/mint_mango_leaves_stage2_0` | 非立方體 | 擠壓×36、不等比×16（35.44~56.74 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/mint_mango_leaves_stage2_1` | 非立方體 | 擠壓×36、不等比×16（35.44~56.74 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/mint_mango_leaves_stage2_2` | 非立方體 | 擠壓×36、不等比×16（35.44~56.74 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/mint_mango_leaves_stage2_3` | 非立方體 | 擠壓×36、不等比×16（35.44~56.74 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/mint_mango_leaves_stage3_0` | 非立方體 | 擠壓×36、不等比×16（22.94~36.7 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/mint_mango_leaves_stage3_1` | 非立方體 | 擠壓×54、不等比×24（22.94~36.7 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 54 面 UV；圖集重新烘焙 |
| `block/mint_mango_leaves_stage3_2` | 非立方體 | 擠壓×36、不等比×16（22.94~36.7 texel/格） | 已修：16 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `block/mint_mango_leaves_stage3_3` | 非立方體 | 擠壓×54、不等比×24（22.94~36.7 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 54 面 UV；圖集重新烘焙 |
| `block/novice_gordo_snare` | 非立方體 | 半像素×40（16~16 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 40 面 UV |
| `block/novice_gordo_snare_baited` | 非立方體 | 半像素×44（16~16 texel/格） | 已修：16 texel/格；對齊 9 個元素、重設 44 面 UV |
| `block/nutrient_soil` | 非立方體 | 半像素×26（16~16 texel/格） | 已修：16 texel/格；對齊 8 個元素、重設 26 面 UV |
| `block/nutrient_soil_alt` | 非立方體 | 半像素×24（16~16 texel/格） | 已修：16 texel/格；對齊 7 個元素、重設 24 面 UV |
| `block/oca_oca_crop_stage0` | 非立方體 | 擠壓×46、不等比×18（38.34~984.62 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/oca_oca_crop_stage1` | 非立方體 | 擠壓×70、不等比×22（28.48~234.43 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/oca_oca_crop_stage2` | 非立方體 | 擠壓×70、不等比×2（23.18~28.02 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/oca_oca_crop_stage3` | 非立方體 | 擠壓×70、不等比×2（19.93~23.81 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/odd_onion_crop_stage0` | 非立方體 | 擠壓×28、不等比×24（32.85~75.29 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/odd_onion_crop_stage1` | 非立方體 | 擠壓×28、不等比×20（24.43~43.96 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/odd_onion_crop_stage2` | 非立方體 | 擠壓×34、不等比×24（19.88~35.79 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/odd_onion_crop_stage3` | 非立方體 | 擠壓×38、不等比×28（17.09~49.38 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/phase_lemon_leaves_stage2_0` | 非立方體 | 擠壓×60、不等比×12（30.71~49.16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 60 面 UV；圖集重新烘焙 |
| `block/phase_lemon_leaves_stage2_1` | 非立方體 | 擠壓×60、不等比×12（30.71~49.16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 60 面 UV；圖集重新烘焙 |
| `block/phase_lemon_leaves_stage2_2` | 非立方體 | 擠壓×60、不等比×12（30.71~49.16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 60 面 UV；圖集重新烘焙 |
| `block/phase_lemon_leaves_stage2_3` | 非立方體 | 擠壓×60、不等比×12（30.71~49.16 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 60 面 UV；圖集重新烘焙 |
| `block/phase_lemon_leaves_stage3_0` | 非立方體 | 擠壓×60、不等比×12（19.88~31.84 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 60 面 UV；圖集重新烘焙 |
| `block/phase_lemon_leaves_stage3_1` | 非立方體 | 擠壓×90、不等比×18（19.88~31.84 texel/格） | 已修：16 texel/格；對齊 15 個元素、重設 90 面 UV；圖集重新烘焙 |
| `block/phase_lemon_leaves_stage3_2` | 非立方體 | 擠壓×60、不等比×12（19.88~31.84 texel/格） | 已修：16 texel/格；對齊 10 個元素、重設 60 面 UV；圖集重新烘焙 |
| `block/phase_lemon_leaves_stage3_3` | 非立方體 | 擠壓×90、不等比×18（19.88~31.84 texel/格） | 已修：16 texel/格；對齊 15 個元素、重設 90 面 UV；圖集重新烘焙 |
| `block/plort_collector_tower` | 非立方體 | 半像素×204（15.56~16.01 texel/格） | 已修：16 texel/格；對齊 52 個元素、重設 204 面 UV |
| `block/plort_collector_tower_lv2` | 非立方體 | 半像素×216（15.56~16.01 texel/格） | 已修：16 texel/格；對齊 56 個元素、重設 216 面 UV |
| `block/plort_collector_tower_lv3` | 非立方體 | 半像素×240（15.56~16.01 texel/格） | 已修：16 texel/格；對齊 64 個元素、重設 240 面 UV |
| `block/plort_intake` | 非立方體 | 半像素×6（16~16 texel/格） | 已修：16 texel/格；對齊 1 個元素、重設 1 面 UV |
| `block/pogofruit_leaves_stage2_0` | 非立方體 | 擠壓×48、不等比×8（45.71~64 texel/格） | 已修：16 texel/格；對齊 8 個元素、重設 48 面 UV；圖集重新烘焙 |
| `block/pogofruit_leaves_stage2_1` | 非立方體 | 擠壓×48、不等比×8（45.71~64 texel/格） | 已修：16 texel/格；對齊 8 個元素、重設 48 面 UV；圖集重新烘焙 |
| `block/pogofruit_leaves_stage2_2` | 非立方體 | 擠壓×48、不等比×8（45.71~64 texel/格） | 已修：16 texel/格；對齊 8 個元素、重設 48 面 UV；圖集重新烘焙 |
| `block/pogofruit_leaves_stage2_3` | 非立方體 | 擠壓×48、不等比×8（45.71~64 texel/格） | 已修：16 texel/格；對齊 8 個元素、重設 48 面 UV；圖集重新烘焙 |
| `block/pogofruit_leaves_stage3_0` | 非立方體 | 擠壓×48、不等比×8（29.57~41.45 texel/格） | 已修：16 texel/格；對齊 8 個元素、重設 48 面 UV；圖集重新烘焙 |
| `block/pogofruit_leaves_stage3_1` | 非立方體 | 擠壓×72、不等比×12（29.57~41.45 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 72 面 UV；圖集重新烘焙 |
| `block/pogofruit_leaves_stage3_2` | 非立方體 | 擠壓×48、不等比×8（29.57~41.45 texel/格） | 已修：16 texel/格；對齊 8 個元素、重設 48 面 UV；圖集重新烘焙 |
| `block/pogofruit_leaves_stage3_3` | 非立方體 | 擠壓×72、不等比×12（29.57~41.45 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 72 面 UV；圖集重新烘焙 |
| `block/polaricherry_leaves_stage2_0` | 非立方體 | 擠壓×64、不等比×28（33.1~307.69 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 72 面 UV；圖集重新烘焙 |
| `block/polaricherry_leaves_stage2_1` | 非立方體 | 擠壓×64、不等比×28（33.1~307.69 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 72 面 UV；圖集重新烘焙 |
| `block/polaricherry_leaves_stage2_2` | 非立方體 | 擠壓×64、不等比×28（33.1~307.69 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 72 面 UV；圖集重新烘焙 |
| `block/polaricherry_leaves_stage2_3` | 非立方體 | 擠壓×64、不等比×28（33.1~307.69 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 72 面 UV；圖集重新烘焙 |
| `block/polaricherry_leaves_stage3_0` | 非立方體 | 擠壓×64、不等比×28（21.43~200 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 72 面 UV；圖集重新烘焙 |
| `block/polaricherry_leaves_stage3_1` | 非立方體 | 擠壓×96、不等比×42（21.43~200 texel/格） | 已修：16 texel/格；對齊 18 個元素、重設 108 面 UV；圖集重新烘焙 |
| `block/polaricherry_leaves_stage3_2` | 非立方體 | 擠壓×64、不等比×28（21.43~200 texel/格） | 已修：16 texel/格；對齊 12 個元素、重設 72 面 UV；圖集重新烘焙 |
| `block/polaricherry_leaves_stage3_3` | 非立方體 | 擠壓×96、不等比×42（21.43~200 texel/格） | 已修：16 texel/格；對齊 18 個元素、重設 108 面 UV；圖集重新烘焙 |
| `block/pomegranite_leaves_stage2_0` | 非立方體 | 擠壓×204、不等比×20（42.67~68.38 texel/格） | 已修：16 texel/格；對齊 34 個元素、重設 204 面 UV；圖集重新烘焙 |
| `block/pomegranite_leaves_stage2_1` | 非立方體 | 擠壓×204、不等比×20（42.67~68.38 texel/格） | 已修：16 texel/格；對齊 34 個元素、重設 204 面 UV；圖集重新烘焙 |
| `block/pomegranite_leaves_stage2_2` | 非立方體 | 擠壓×204、不等比×20（42.67~68.38 texel/格） | 已修：16 texel/格；對齊 34 個元素、重設 204 面 UV；圖集重新烘焙 |
| `block/pomegranite_leaves_stage2_3` | 非立方體 | 擠壓×204、不等比×20（42.67~68.38 texel/格） | 已修：16 texel/格；對齊 34 個元素、重設 204 面 UV；圖集重新烘焙 |
| `block/pomegranite_leaves_stage3_0` | 非立方體 | 擠壓×204、不等比×20（27.63~44.26 texel/格） | 已修：16 texel/格；對齊 34 個元素、重設 204 面 UV；圖集重新烘焙 |
| `block/pomegranite_leaves_stage3_1` | 非立方體 | 擠壓×306、不等比×30（27.63~44.26 texel/格） | 已修：16 texel/格；對齊 51 個元素、重設 306 面 UV；圖集重新烘焙 |
| `block/pomegranite_leaves_stage3_2` | 非立方體 | 擠壓×204、不等比×20（27.63~44.26 texel/格） | 已修：16 texel/格；對齊 34 個元素、重設 204 面 UV；圖集重新烘焙 |
| `block/pomegranite_leaves_stage3_3` | 非立方體 | 擠壓×306、不等比×30（27.63~44.26 texel/格） | 已修：16 texel/格；對齊 51 個元素、重設 306 面 UV；圖集重新烘焙 |
| `block/prickle_pear_leaves_stage2_0` | 非立方體 | 擠壓×100、不等比×72（29.41~49.77 texel/格） | 已修：16 texel/格；對齊 30 個元素、重設 180 面 UV；圖集重新烘焙 |
| `block/prickle_pear_leaves_stage2_1` | 非立方體 | 擠壓×100、不等比×72（29.41~49.77 texel/格） | 已修：16 texel/格；對齊 30 個元素、重設 180 面 UV；圖集重新烘焙 |
| `block/prickle_pear_leaves_stage2_2` | 非立方體 | 擠壓×100、不等比×72（29.41~49.77 texel/格） | 已修：16 texel/格；對齊 30 個元素、重設 180 面 UV；圖集重新烘焙 |
| `block/prickle_pear_leaves_stage2_3` | 非立方體 | 擠壓×100、不等比×72（29.41~49.77 texel/格） | 已修：16 texel/格；對齊 30 個元素、重設 180 面 UV；圖集重新烘焙 |
| `block/prickle_pear_leaves_stage3_0` | 非立方體 | 擠壓×100、不等比×72（19.05~32.19 texel/格） | 已修：16 texel/格；對齊 30 個元素、重設 180 面 UV；圖集重新烘焙 |
| `block/prickle_pear_leaves_stage3_1` | 非立方體 | 擠壓×150、不等比×108（19.05~32.19 texel/格） | 已修：16 texel/格；對齊 45 個元素、重設 270 面 UV；圖集重新烘焙 |
| `block/prickle_pear_leaves_stage3_2` | 非立方體 | 擠壓×100、不等比×72（19.05~32.19 texel/格） | 已修：16 texel/格；對齊 30 個元素、重設 180 面 UV；圖集重新烘焙 |
| `block/prickle_pear_leaves_stage3_3` | 非立方體 | 擠壓×150、不等比×108（19.05~32.19 texel/格） | 已修：16 texel/格；對齊 45 個元素、重設 270 面 UV；圖集重新烘焙 |
| `block/refinery_formed_body` | 非立方體 | 半像素×684（14.9~16.01 texel/格） | 已修：16 texel/格；對齊 337 個元素、重設 976 面 UV |
| `block/refinery_formed_chimneys` | 非立方體 | 半像素×268（15.75~16.01 texel/格） | 已修：16 texel/格；對齊 102 個元素、重設 268 面 UV |
| `block/scarecrow` | 非立方體 | 半像素×10（16~16 texel/格） | 已修：16 texel/格；對齊 1 個元素、重設 14 面 UV |
| `block/silo_p1` | 非立方體 | 半像素×5（16~16 texel/格） | 已修：16 texel/格；對齊 0 個元素、重設 5 面 UV |
| `block/silo_p2` | 非立方體 | 半像素×5（16~16 texel/格） | 已修：16 texel/格；對齊 0 個元素、重設 5 面 UV |
| `block/silo_p3` | 非立方體 | 半像素×5（16~16 texel/格） | 已修：16 texel/格；對齊 0 個元素、重設 5 面 UV |
| `block/silo_p4` | 非立方體 | 半像素×5（16~16 texel/格） | 已修：16 texel/格；對齊 0 個元素、重設 5 面 UV |
| `block/silver_parsnip_crop_stage0` | 非立方體 | 擠壓×30、不等比×16（41.34~116.08 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/silver_parsnip_crop_stage1` | 非立方體 | 擠壓×30、不等比×16（30.71~46.42 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/silver_parsnip_crop_stage2` | 非立方體 | 擠壓×36、不等比×16（25~189.35 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/silver_parsnip_crop_stage3` | 非立方體 | 擠壓×36、不等比×16（21.51~59.26 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/slime_carrot_crop_stage0` | 非立方體 | 擠壓×30、不等比×8（47.24~128.86 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/slime_carrot_crop_stage1` | 非立方體 | 擠壓×30、不等比×8（35.14~49.05 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/slime_carrot_crop_stage2` | 非立方體 | 擠壓×36、不等比×8（28.61~214.05 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/slime_carrot_crop_stage3` | 非立方體 | 擠壓×36、不等比×8（24.59~61.54 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/slime_music_box_tower` | 非立方體 | 半像素×204（15.56~16.01 texel/格） | 已修：16 texel/格；對齊 52 個元素、重設 204 面 UV |
| `block/sprinkler` | 非立方體 | 半像素×16（16~16 texel/格） | 已修：16 texel/格；對齊 11 個元素、重設 60 面 UV |
| `block/star_bloom_flower` | 非立方體 | 拉伸×4、不等比×4、旋轉縮放×4（12.57~16 texel/格） | 已修：16 texel/格；對齊 0 個元素、重設 2 面 UV；拿掉 rescale，平面拉長到 16 寬。**已移交地形**（之後由地形 session 負責） |
| `block/starlight_glow_shroom_blue` | 非立方體 | 拉伸×4、不等比×4、旋轉縮放×4（12.57~16 texel/格） | 已修：16 texel/格；對齊 0 個元素、重設 2 面 UV；拿掉 rescale，平面拉長到 16 寬。**已移交地形**（之後由地形 session 負責） |
| `block/starlight_glow_shroom_pink` | 非立方體 | 拉伸×4、不等比×4、旋轉縮放×4（12.57~16 texel/格） | 已修：16 texel/格；對齊 0 個元素、重設 2 面 UV；拿掉 rescale，平面拉長到 16 寬。**已移交地形**（之後由地形 session 負責） |
| `block/treasure_pod` | 非立方體 | 半像素×100、超出0~16×71（16~16 texel/格） | 已修：16 texel/格；對齊 20 個元素、重設 135 面 UV、超過 16 的元素切開 8 次 |
| `block/turbo_tater_crop_stage0` | 非立方體 | 擠壓×18（39.46~47.54 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/turbo_tater_crop_stage1` | 非立方體 | 擠壓×18（29.3~35.16 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/turbo_tater_crop_stage2` | 非立方體 | 擠壓×18（23.85~28.62 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/turbo_tater_crop_stage3` | 非立方體 | 擠壓×18（20.51~24.62 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/water_lettuce_crop_stage0` | 非立方體 | 擠壓×22（30.94~33.76 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/water_lettuce_crop_stage1` | 非立方體 | 擠壓×22（22.99~25.08 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `block/water_lettuce_crop_stage2` | 非立方體 | 擠壓×22（18.71~20.41 texel/格） | 不改：使用者決定作物不動（block/veggie3d 與 crop 模型） |
| `item/advanced_gordo_snare` | 物品（方塊模型） | 半像素×44（16~16 texel/格） | 已修（繼承父模型 `block/advanced_gordo_snare_baited`，隨它一起修） |
| `item/beach_ball_3d` | 物品 | 擠壓×12（24~26.67 texel/格） | 已修：32 texel/格；對齊 1 個元素、重設 12 面 UV；圖集重新烘焙 |
| `item/bomb_ball_3d` | 物品 | 擠壓×24、不等比×4（21.33~32 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 24 面 UV；圖集重新烘焙 |
| `item/bouncy_ball_3d` | 物品 | 擠壓×6（24~24 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 6 面 UV；圖集重新烘焙 |
| `item/charcoal_brick_3d` | 物品 | 擠壓×6（24~25.6 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 6 面 UV；圖集重新烘焙 |
| `item/crystal_ball_3d` | 物品 | 擠壓×18、不等比×4（22.86~32 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 18 面 UV；圖集重新烘焙 |
| `item/full_moon_3d` | 物品 | 擠壓×6（24~24 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 6 面 UV；圖集重新烘焙 |
| `item/garden_dome` | 物品（方塊模型） | 半像素×61（15.97~16 texel/格） | 已修（繼承父模型 `block/garden_dome`，隨它一起修） |
| `item/gilded_ginger_3d` | 物品 | 擠壓×8、不等比×8（16~80 texel/格） | 已修：32 texel/格；對齊 3 個元素、重設 34 面 UV；圖集重新烘焙 |
| `item/gyro_top_3d` | 物品 | 擠壓×30（21.33~24 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 30 面 UV；圖集重新烘焙 |
| `item/happy_plush_bread_loaf_3d` | 物品 | 擠壓×4、不等比×4（16~21.33 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 12 面 UV；圖集重新烘焙 |
| `item/heart_beet_3d` | 物品 | 擠壓×36、不等比×8（26.67~35.56 texel/格） | 已修：32 texel/格；對齊 6 個元素、重設 36 面 UV；圖集重新烘焙 |
| `item/kookadoba_3d` | 物品 | 擠壓×6、不等比×4（16~20 texel/格） | 已修：32 texel/格；對齊 6 個元素、重設 31 面 UV；圖集重新烘焙 |
| `item/master_gordo_snare` | 物品（方塊模型） | 半像素×44（16~16 texel/格） | 已修（繼承父模型 `block/master_gordo_snare_baited`，隨它一起修） |
| `item/mint_mango_3d` | 物品 | 擠壓×18、不等比×8（20~32 texel/格） | 已修：32 texel/格；對齊 3 個元素、重設 18 面 UV；圖集重新烘焙 |
| `item/moondew_nectar_3d` | 物品 | 擠壓×8、不等比×8（15.38~40 texel/格） | 已修：32 texel/格；對齊 4 個元素、重設 24 面 UV；圖集重新烘焙 |
| `item/night_light_3d` | 物品 | 擠壓×54、不等比×10（20~26.67 texel/格） | 已修：32 texel/格；對齊 6 個元素、重設 54 面 UV；圖集重新烘焙 |
| `item/novice_gordo_snare` | 物品（方塊模型） | 半像素×44（16~16 texel/格） | 已修（繼承父模型 `block/novice_gordo_snare_baited`，隨它一起修） |
| `item/nutrient_soil` | 物品（方塊模型） | 半像素×26（16~16 texel/格） | 已修（繼承父模型 `block/nutrient_soil`，隨它一起修） |
| `item/oca_oca_3d` | 物品 | 擠壓×70、不等比×2（22.33~26.67 texel/格） | 已修：32 texel/格；對齊 15 個元素、重設 70 面 UV；圖集重新烘焙 |
| `item/odd_onion_3d` | 物品 | 擠壓×40、不等比×24（17.78~32 texel/格） | 已修：32 texel/格；對齊 8 個元素、重設 48 面 UV；圖集重新烘焙 |
| `item/phase_lemon_3d` | 物品 | 拉伸×4、擠壓×10、不等比×6（13.33~21.33 texel/格） | 已修：32 texel/格；對齊 2 個元素、重設 30 面 UV；圖集重新烘焙 |
| `item/plort_intake` | 物品（方塊模型） | 半像素×6（16~16 texel/格） | 已修（繼承父模型 `block/plort_intake`，隨它一起修） |
| `item/pogofruit_3d` | 物品 | 擠壓×24、不等比×4（22.86~32 texel/格） | 已修：32 texel/格；對齊 3 個元素、重設 24 面 UV；圖集重新烘焙 |
| `item/polaricherry_3d` | 物品 | 擠壓×32、不等比×14（17.14~160 texel/格） | 已修：32 texel/格；對齊 4 個元素、重設 36 面 UV；圖集重新烘焙 |
| `item/pomegranite_3d` | 物品 | 擠壓×102、不等比×10（20~32 texel/格） | 已修：32 texel/格；對齊 17 個元素、重設 102 面 UV；圖集重新烘焙 |
| `item/power_cell_3d` | 物品 | 擠壓×24、不等比×4（24~32 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 24 面 UV；圖集重新烘焙 |
| `item/prickle_pear_3d` | 物品 | 擠壓×50、不等比×36（14.55~24.62 texel/格） | 已修：32 texel/格；對齊 14 個元素、重設 90 面 UV；圖集重新烘焙 |
| `item/puzzle_cube_3d` | 物品 | 擠壓×6（24~24 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 6 面 UV；圖集重新烘焙 |
| `item/rocket_ship_3d` | 物品 | 擠壓×48、不等比×4（21.33~25.6 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 48 面 UV；圖集重新烘焙 |
| `item/rubber_ducky_3d` | 物品 | 拉伸×8、不等比×12、擠壓×4（12.8~21.33 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 36 面 UV；圖集重新烘焙 |
| `item/silo` | 物品（方塊模型） | 半像素×5（16~16 texel/格） | 已修（繼承父模型 `block/silo_p1`，隨它一起修） |
| `item/silver_parsnip_3d` | 物品 | 擠壓×36、不等比×12（26.67~36.92 texel/格） | 已修：32 texel/格；對齊 3 個元素、重設 36 面 UV；圖集重新烘焙 |
| `item/slime_carrot_3d` | 物品 | 擠壓×36、不等比×4（30~36.92 texel/格） | 已修：32 texel/格；對齊 4 個元素、重設 36 面 UV；圖集重新烘焙 |
| `item/sol_mate_3d` | 物品 | 拉伸×48、不等比×16（12.8~16 texel/格） | 已修：32 texel/格；對齊 8 個元素、重設 54 面 UV；圖集重新烘焙 |
| `item/spinner_toy_3d` | 物品 | 擠壓×24（21.33~24 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 24 面 UV；圖集重新烘焙 |
| `item/sprinkler` | 物品（方塊模型） | 半像素×16（16~16 texel/格） | 已修（繼承父模型 `block/sprinkler`，隨它一起修） |
| `item/stego_buddy_3d` | 物品 | 擠壓×22、不等比×18、拉伸×8（12.8~20 texel/格） | 已修：32 texel/格；對齊 4 個元素、重設 66 面 UV；圖集重新烘焙 |
| `item/stuffed_chicken_3d` | 物品 | 擠壓×10、不等比×8、拉伸×2（13.33~21.33 texel/格） | 已修：32 texel/格；對齊 1 個元素、重設 60 面 UV；圖集重新烘焙 |
| `item/stuffed_sheep_3d` | 物品 | 擠壓×12（21.33~21.33 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 54 面 UV；圖集重新烘焙 |
| `item/trash_can_3d` | 物品 | 擠壓×18、不等比×6（21.33~32 texel/格） | 已修：32 texel/格；對齊 1 個元素、重設 18 面 UV；圖集重新烘焙 |
| `item/treasure_pod` | 物品（方塊模型） | 半像素×100、超出0~16×71（16~16 texel/格） | 已修（繼承父模型 `block/treasure_pod`，隨它一起修） |
| `item/turbo_tater_3d` | 物品 | 擠壓×18（21.33~25.6 texel/格） | 已修：32 texel/格；對齊 5 個元素、重設 18 面 UV；圖集重新烘焙 |
| `item/vacpack_held` | 物品（方塊模型） | 超出0~16×24、半像素×26、拉伸×4、擠壓×4、不等比×4（11.43~22.4 texel/格） | 刪除：沒有物品定義使用；手持吸塵槍由 VacpackSpecialRenderer 程式繪製 |
| `item/water_lettuce_3d` | 物品 | 擠壓×22（23.33~25.45 texel/格） | 已修：32 texel/格；對齊 5 個元素、重設 22 面 UV；圖集重新烘焙 |
| `item/yarn_ball_3d` | 物品 | 擠壓×12、不等比×4（21.33~32 texel/格） | 已修：32 texel/格；對齊 0 個元素、重設 12 面 UV；圖集重新烘焙 |
| `item/pufferfish_3d` | 物品 | 16 texel/格，和其他 3D 玩具（32）不一致 | 已修（隨共用圖集重新烘焙） |
| `item/buzzy_bee_3d` | 物品 | 16 texel/格，和其他 3D 玩具（32）不一致 | 已修（隨共用圖集重新烘焙） |
| `item/glow_worm_3d` | 物品 | 16 texel/格，和其他 3D 玩具（32）不一致 | 已修（隨共用圖集重新烘焙） |
| `item/big_rock_3d` | 物品 | 16 texel/格，和其他 3D 玩具（32）不一致 | 已修（隨共用圖集重新烘焙） |
| `item/disco_ball_3d` | 物品 | 16 texel/格，和其他 3D 玩具（32）不一致 | 已修（隨共用圖集重新烘焙） |
| `item/cuberry_3d` | 物品 | 16 texel/格，和其他 3D 玩具（32）不一致 | 已修（隨共用圖集重新烘焙）；改用自己的貼圖 item/fruit3d/cuberry_3d（原本借 block/cuberry） |

另外：`item/vacpack_held.json` 已刪除（見上表），`VacpackSpecialRenderer` 的註解仍以它的座標為參考，原檔在備份資料夾。

## 盤點表（第二批：使用者 2026-12-08 追加，創造分頁第 109~167 格）

> 分工（[COORDINATION.md](COORDINATION.md)）：地表與植被方塊（草、短草高草、花菇、redwood_*、aurora_pine_*、giant_lilypad、地表岩石）移交地形 session。這批裡模型材質 session 已重畫的 27 張維持現狀，標「已移交地形」；做法與鄰居對照見 [handover_terrain_textures.md](handover_terrain_textures.md)。

下表是貼圖檢核 `inspect_vanilla_texture.py`（方塊 `--kind auto`、磚 `bricks`、物品 `item`）的警告項目，`review_models` 截圖場景第 15~22 段是重畫前基準。

**資源節點與 Prisma 機關已重畫（2026-12-08）**：設定卡見 [`docs/art_spec_v7/batch2/MATERIAL_BRIEF.md`](../art_spec_v7/batch2/MATERIAL_BRIEF.md)，前後對照圖是 `models_review/compare_batch2_*.png`（第 14、19~21、23、24 段；原始截圖留在本機，不進 repo）。

**節點模型（工法 G）**：第一次量測時漏了 `src/generated` 底下的 `resource_node_*`（34 個，datagen 產生）。它們用 22.5° 旋轉方塊拼八角柱，尺寸是 10.748、4.5、0.4 這類非整數，屬於「半像素」。已用 [`rebuild_resource_nodes.py`](../art_spec_v7/models/rebuild_resource_nodes.py) 改成整數格線、軸對齊階梯狀（礦物晶體保留傾斜，不開 rescale），`McSlimeM3Data.java` 同步。`light_source`、`radiant_projector` 改成 `orientable`，鏡片朝光束方向。量測後問題 0。

**第三批（2026-12-08）：兩格高資源節點、Prisma 機關模型、巨蛋**：設定卡與腳本見 [`docs/art_spec_v7/models/BATCH3_BRIEF.md`](../art_spec_v7/models/BATCH3_BRIEF.md)，前後對照圖在 `models_review/batch3/compare_*.png`。
- 資源節點兩格高（上半格是只有碰撞的隱形方塊，worldgen 仍只放一格，第一次 random tick 補上半格）；間歇泉液柱與吊掛蜂巢由 `ResourceNodeRenderer` 畫，內容物材質是 `.mcmeta` 動畫，粒子在 `animateTick`。
- Prisma 機關改成非立方體模型，碰撞／外框跟著新形狀（`PrismaShapes`）；`energy_conduit` 像柵欄一樣連接（六個方向的 blockstate 屬性）；`prisma_core_console` 加了 FACING；和諧鐘被敲時鐘身像原版鐘一樣擺（方塊事件＋`HarmonizerRenderer`）；獎盃的鑽石旋轉上下浮（`PrismaCoreTrophyRenderer`）。
- 光束（`RadiantBeamNetwork`）遇到 `isSolidRender` 的方塊才停；和諧鐘、導管、Tarr、主控台、光源改成不遮光後，光束會穿過它們（地圖上沒有放置這些方塊的結構檔，只影響手放的情況）。
- 六顆巨蛋改用 `giant_egg_briar` 的結構；briar 本身不動。

還沒重畫的：Labyrinth 磚、`aurora_bridge_*`、`geyser`、`map_data_node_*`、`plort_door_*`、`plort_statue_*`、`sr2_part_cyan_glow`（和 hydro_turret 共用），以及下表的物品。

| 貼圖 | 類型 | 尺寸 | 警告（檢核編號） | 處理結果 |
|---|---|---|---|---|
| `block/aurora_bridge_faint` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移 | 待重畫 |
| `block/aurora_bridge_solid` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移 | 待重畫 |
| `block/aurora_pine_leaves` | 立方體 | 16x16 | [1] 明度跨度、[11] 相鄰明度差、[12] 相對色相偏移、[15] 環面直線／置中留白、[16] 拓撲（木板／磚／L 形雙角） | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/aurora_pine_log` | 立方體 | 16x16 | [12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/aurora_pine_log_top` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/ember_cypress_leaves` | 立方體 | 16x16 | [11] 相鄰明度差、[15] 環面直線／置中留白、[16] 拓撲（木板／磚／L 形雙角） | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/ember_grass_side` | 立方體 | 16x16 | [12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/ember_grass_top` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/ember_soil` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/ember_teal_grass_side` | 立方體 | 16x16 | [12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/ember_teal_grass_top` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/energy_conduit_off` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 4 → 3（剩 [12], [15], [16]） |
| `block/energy_conduit_on` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 3 → 2（剩 [15], [16]） |
| `block/frozen_stone` | 立方體 | 16x16 | [2] 色相偏移、[12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/frozen_stone_bricks` | 立方體 | 16x16 | [2] 色相偏移、[12] 相對色相偏移、[15] 環面直線／置中留白 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/geyser` | 立方體 | 16x16 | [11] 相鄰明度差、[12] 相對色相偏移、[15] 環面直線／置中留白 | 待重畫 |
| `block/giant_lilypad` | 立方體 | 16x16 | [2] 色相偏移、[12] 相對色相偏移、[15] 環面直線／置中留白 | 待重畫 |
| `block/gilded_labyrinth_brick` | 立方體 | 16x16 | [15] 環面直線／置中留白 | 待重畫 |
| `block/harmonizer_blue_off` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 4 → 1（剩 [17]） |
| `block/harmonizer_blue_on` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 4 → 1（剩 [12]） |
| `block/harmonizer_emerald_off` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 4 → 1（剩 [17]） |
| `block/harmonizer_emerald_on` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 3 → 0 |
| `block/harmonizer_gold_off` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 4 → 2（剩 [10], [17]） |
| `block/harmonizer_gold_on` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 3 → 1（剩 [10]） |
| `block/harmonizer_red_off` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 4 → 2（剩 [10], [17]） |
| `block/harmonizer_red_on` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 3 → 2（剩 [10], [17]） |
| `block/harmonizer_violet_off` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 4 → 1（剩 [17]） |
| `block/harmonizer_violet_on` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 3 → 0 |
| `block/icy_glacier_stone` | 立方體 | 16x16 | [2] 色相偏移、[12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/labyrinth_dark_brick` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移、[15] 環面直線／置中留白 | 待重畫 |
| `block/labyrinth_pale_brick` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[15] 環面直線／置中留白 | 待重畫 |
| `block/labyrinth_stone_brick` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移、[15] 環面直線／置中留白 | 待重畫 |
| `block/labyrinth_void_crack` | 立方體 | 16x16 | [15] 環面直線／置中留白 | 待重畫 |
| `block/light_orb_off` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 4 → 1（剩 [12]） |
| `block/light_orb_on` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 3 → 4（剩 [10], [12], [16], [17]） |
| `block/light_source` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 3 → 3（剩 [10], [12], [17]） |
| `block/map_data_node_locked` | 立方體 | 16x16 | [2] 色相偏移、[12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 待重畫 |
| `block/map_data_node_unlocked` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 待重畫 |
| `block/node_res_aqua_glass` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `amethyst_block`，--kind block）：警告 2 → 1（剩 [12]） |
| `block/node_res_black_indigonium` | 立方體 | 16x16 | 無 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `amethyst_block`，--kind block）：警告 0 → 0 |
| `block/node_res_buzz_wax` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `honeycomb_block`，--kind block）：警告 2 → 0 |
| `block/node_res_deep_brine` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `honey_block_side`，--kind block）：警告 2 → 0 |
| `block/node_res_dream_bubble` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `honey_block_top`，--kind block）：警告 2 → 1（剩 [12]） |
| `block/node_res_drift_crystal` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `amethyst_block`，--kind block）：警告 2 → 2（剩 [11], [12]） |
| `block/node_res_jellystone` | 立方體 | 16x16 | [12] 相對色相偏移 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `amethyst_block`，--kind block）：警告 1 → 1（剩 [12]） |
| `block/node_res_lava_dust` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `magma`，--kind block）：警告 2 → 1（剩 [12]） |
| `block/node_res_magma_comb` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `honeycomb_block`，--kind block）：警告 2 → 0 |
| `block/node_res_perfect_snowflake` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `packed_ice`，--kind block）：警告 2 → 2（剩 [11], [18]） |
| `block/node_res_primordy_oil` | 立方體 | 16x16 | [12] 相對色相偏移 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `honey_block_side`，--kind block）：警告 1 → 1（剩 [12]） |
| `block/node_res_radiant_ore` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `amethyst_block`，--kind block）：警告 2 → 2（剩 [12], [18]） |
| `block/node_res_royal_jelly` | 立方體 | 16x16 | 無 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `honey_block_top`，--kind block）：警告 0 → 0 |
| `block/node_res_silky_sand` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `sand`，--kind block）：警告 2 → 2（剩 [14], [18]） |
| `block/node_res_slime_fossil` | 立方體 | 16x16 | [12] 相對色相偏移 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `calcite`，--kind block）：警告 1 → 1（剩 [12]） |
| `block/node_res_strange_diamond` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `amethyst_block`，--kind block）：警告 2 → 1（剩 [12]） |
| `block/node_res_sun_sap` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `honey_block_top`，--kind block）：警告 2 → 0 |
| `block/node_res_tin_petal` | 立方體 | 16x16 | [12] 相對色相偏移 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `amethyst_block`，--kind block）：警告 1 → 1（剩 [12]） |
| `block/node_res_wild_honey` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `honey_block_side`，--kind block）：警告 2 → 1（剩 [18]） |
| `block/plort_door_closed` | 立方體 | 16x16 | [12] 相對色相偏移 | 待重畫 |
| `block/plort_door_open` | 立方體 | 16x16 | [12] 相對色相偏移 | 待重畫 |
| `block/plort_statue_active` | 立方體 | 16x16 | 無 | 不需改 |
| `block/plort_statue_idle` | 立方體 | 16x16 | [2] 色相偏移 | 待重畫 |
| `block/prisma_core_console` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 3 → 3（剩 [10], [12], [15]） |
| `block/prisma_core_trophy` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `gold_block`，--kind chiseled）：警告 6 → 1（剩 [18]） |
| `block/radiant_projector` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 3 → 3（剩 [10], [12], [17]） |
| `block/light_source_side` | 立方體（orientable 的側面／頂面） | 16x16 | 新增 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 0 → 0 |
| `block/light_source_top` | 立方體（orientable 的側面／頂面） | 16x16 | 新增 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `lodestone_top`，--kind chiseled）：警告 1 → 1（剩 [12]） |
| `block/radiant_projector_side` | 立方體（orientable 的側面／頂面） | 16x16 | 新增 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 0 → 0 |
| `block/radiant_projector_top` | 立方體（orientable 的側面／頂面） | 16x16 | 新增 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 1 → 1（剩 [17]） |
| `block/rainbow_grass_side_overlay` | 立方體 | 16x16 | [2] 色相偏移、[10] 色數、[11] 相鄰明度差、[15] 環面直線／置中留白、[16] 拓撲（木板／磚／L 形雙角） | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/rainbow_grass_top` | 立方體 | 16x16 | [2] 色相偏移、[10] 色數、[11] 相鄰明度差 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/rainbow_short_grass` | 立方體 | 16x16 | [2] 色相偏移、[10] 色數、[11] 相鄰明度差、[15] 環面直線／置中留白、[16] 拓撲（木板／磚／L 形雙角） | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/rainbow_tall_grass_bottom` | 立方體 | 16x16 | [2] 色相偏移、[10] 色數、[11] 相鄰明度差、[15] 環面直線／置中留白、[16] 拓撲（木板／磚／L 形雙角） | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/rainbow_tall_grass_top` | 立方體 | 16x16 | [2] 色相偏移、[10] 色數、[11] 相鄰明度差、[15] 環面直線／置中留白 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/redwood_leaves` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[11] 相鄰明度差、[12] 相對色相偏移、[15] 環面直線／置中留白、[16] 拓撲（木板／磚／L 形雙角） | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/redwood_log` | 立方體 | 16x16 | [2] 色相偏移、[12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/redwood_log_top` | 立方體 | 16x16 | [12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/shadow_sundial_door_off` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_blackstone`，--kind chiseled）：警告 3 → 0 |
| `block/shadow_sundial_door_on` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_blackstone`，--kind chiseled）：警告 3 → 3（剩 [10], [12], [16]） |
| `block/sr2_part_amber_crystal` | 立方體 | 16x16 | [18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `amethyst_block`，--kind block）：警告 1 → 1（剩 [12]） |
| `block/sr2_part_cyan_glow` | 立方體 | 16x16 | [12] 相對色相偏移、[18] 反平塗 | 待重畫 |
| `block/sr2_part_dark` | 立方體 | 16x16 | 無 | 不需改 |
| `block/sr2_part_hive` | 立方體 | 16x16 | 無 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `bee_nest_side`，--kind block）：警告 0 → 1（剩 [15]） |
| `block/sr2_part_rock` | 立方體 | 16x16 | 無 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `tuff`，--kind block）：警告 0 → 0 |
| `block/sr2_part_wood` | 立方體 | 16x16 | 無 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `oak_log`，--kind block）：警告 0 → 0 |
| `block/stabilizing_gate` | 立方體 | 16x16 | [2] 色相偏移、[12] 相對色相偏移、[15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `polished_deepslate＋斜面框`，--kind chiseled）：警告 5 → 2（剩 [15], [18]） |
| `block/starlight_blue_grass_side` | 立方體 | 16x16 | [12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/starlight_blue_grass_top` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/starlight_blue_leaves` | 立方體 | 16x16 | [2] 色相偏移、[11] 相鄰明度差、[12] 相對色相偏移、[15] 環面直線／置中留白、[16] 拓撲（木板／磚／L 形雙角） | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/starlight_dirt` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/starlight_pink_grass_side` | 立方體 | 16x16 | [12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/starlight_pink_grass_top` | 立方體 | 16x16 | [1] 明度跨度、[2] 色相偏移、[12] 相對色相偏移 | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/starlight_pink_leaves` | 立方體 | 16x16 | [2] 色相偏移、[11] 相鄰明度差、[12] 相對色相偏移、[15] 環面直線／置中留白、[16] 拓撲（木板／磚／L 形雙角） | 已重畫（`paint_terrain.py`），**已移交地形**，見 [handover_terrain_textures.md](handover_terrain_textures.md) |
| `block/story_portal_active` | 立方體 | 16x16 | [11] 相鄰明度差、[12] 相對色相偏移 | 待重畫 |
| `block/story_portal_inactive` | 立方體 | 16x16 | [2] 色相偏移、[10] 色數、[11] 相鄰明度差、[12] 相對色相偏移 | 待重畫 |
| `block/tarr_growth` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 已重畫（第二批，`paint_nodes_prisma.py`，骨架 `sculk`，--kind block）：警告 2 → 0 |
| `block/unstable_wall` | 立方體 | 16x16 | [15] 環面直線／置中留白、[18] 反平塗 | 2026-12-24 改成膜底下的安靜底色（`docs/art_spec_v7/labyrinth/paint_unstable_wall.py`），牆面由著色器畫 |
| `item/nullifier` | 物品 | 16x16 | [12] 相對色相偏移 | 已重畫（第 E 批，`paint_batch_e.py`，骨架 `spyglass`，--kind handheld；模型改 `item/handheld`） |
| `item/nullifier_matrix` | 物品 | 16x16 | [11] 相鄰明度差、[12] 相對色相偏移 | 已重畫（第 E 批，骨架 `recovery_compass`） |
| `item/perfect_snowflake` | 物品 | 16x16 | [11] 相鄰明度差、[12] 相對色相偏移、[15] 環面直線／置中留白 | 已重畫（第 E 批，SR2 圖示轉像素，`sr2_icons.py`） |
| `item/prisma_plort` | 物品 | 16x16 | [12] 相對色相偏移 | 已重畫（第 E 批，晶粉樣板，新增 3D 手持模型） |
| `item/royal_jelly` | 物品 | 16x16 | [10] 色數、[11] 相鄰明度差、[12] 相對色相偏移、[15] 環面直線／置中留白 | 已重畫（第 E 批，SR2 圖示轉像素，`sr2_icons.py`） |
| `item/sun_sap` | 物品 | 16x16 | [10] 色數、[11] 相鄰明度差、[12] 相對色相偏移、[15] 環面直線／置中留白 | 已重畫（第 E 批，SR2 圖示轉像素，`sr2_icons.py`） |
| `item/unstable_prisma_matter` | 物品 | 16x16 | 無 | 不需改 |

## 全部貼圖重掃與修正順序（2026-12-08，使用者：「繼續好好去修現在的所有材質」）

完整清單：[`texture_scan.md`](../art_spec_v7/audit/texture_scan.md)，由 [`scan_all_textures.py`](../art_spec_v7/audit/scan_all_textures.py) 產生。

- 共 485 張，442 張有 ⚠。
- 最常見的警告：[15] 環面直線／置中留白 ×352、[12] 色相偏移 ×265、[11] 相鄰明度差 ×197、[10] 色數 ×120。
- 模型 UV：541 個模型中 80 個有問題，結果在 `build/audit/model_uv.json`。generated 模型的「找不到貼圖」大多是誤報：貼圖在 `src/main`，掃描卻用了 generated 的資料夾。

依「玩家最常看到的」排的修正順序：

1. **世界生成的方塊**：33 張。先修牧場與市場的共用面板：
   - `navy_panel`（11 個模型引用）
   - `cream_panel`（10）
   - `lime_light`（9）
   - `metal_band`（6）
   - `market_chalk_tile`、`port_ring`（各 5）
   - `sr2_part_*`
   - `labyrinth_dark_brick`
2. **玩家放置的設施與機關**：122 張還有模型在用。
   - Prisma 零件：`prisma_brass`、`prisma_stone`、`prisma_stone_dark`（各 34）、`prisma_copper`（15）。
   - 果樹的 `*_blossom`、`*_fruit`（各 13）。
   - 另有 88 張已經**沒有任何模型引用**，多半是第二批換模型後留下的舊立方體貼圖。只列出，要刪再問使用者。
3. **物品**：145 張。玩具、plort、資源物品普遍有 [10]、[11]、[12]、[15]。
4. **地表與植被**：48 張，已移交地形 session，這裡不修：
   - `*_leaves`、`*_log`
   - `ember_soil`、`starlight_dirt`、`nutrient_soil*`
   - `rainbow_tall_grass_top` 等

## 模型大小對照（2026-12-08；2026-12-09 開始改）

見 [`size_table.md`](../art_spec_v7/audit/size_table.md)。

- SR2 尺寸是從 `sr2_resource` 的預製物與場景網格量出來的，1 m ≈ 0.9 格（Beatrix 1.99 m 對 Steve 1.8 格）。
- 差最多的：
  - Prisma 機關：SR2 的投射器、光球、和諧鐘都是 2~3 格高，我們的只有 1 格。
  - Gordo 陷阱：SR2 約 2 格寬，我們的不到 1 格。
  - Gordo 的碰撞箱：約 7.7 格，SR2 約 4 格。
- 使用者 2026-12-09 確認第 1 題：投射器、光球、和諧鐘改成兩格高（照資源點的做法）。其餘項目還沒改。

### 兩格高 Prisma 機關（分支 `claude/models-prisma-2tall`，疊在 PR #13 上）

- 改了：輻射投射器、光球、和諧鐘 ×5。模型和貼圖用工法 H 重畫，腳本是 [`build_tall_prisma.py`](../art_spec_v7/models/build_tall_prisma.py)。
- 上半格是共用的隱形方塊 `mcslime:prisma_upper`。點擊、挖掘、拆除、中鍵選取都轉給下格；下格不見時，上半格自己消失。
- 上方沒有空間時放不下去。
- 光束改在上半格的高度走，也就是鏡盤和靶心球的高度。舊的擺法（光束打在下格）一樣能用。
- 和諧鐘改成 SR2 的樣子：三腳架、黃銅 C 形環、發光球。環和球由 `HarmonizerRenderer` 畫，啟動時會轉。
  （2026-12-24 更正：那個樣子其實是 SR2 的 Nullifier，SR2 沒有小共鳴器。現在是縮小版的大鐘，敲了會擺，見 [`build_harmonizer.py`](../art_spec_v7/labyrinth/build_harmonizer.py)。）
- 對照圖：[`models_review/tall_prisma/`](models_review/tall_prisma/)（左邊是第三批，右邊是兩格高）。
- 測試：單元測試 84/85、GameTest 只掛 `biomes_registered`，兩個都是原本就壞的。
- 還沒做：市場連線、精煉廠連線（要先移出 datagen）；光源還是貼牆（等第 2 題）。

### 工法 H 重畫第三批＋原版畫法（同一分支，2026-12-09）

使用者：「你的材質請用新工具 tools/ssbrush_baker.py」「原版的立體模型都是怎麼畫的你也可以歸結一下重點」。

- **原版畫法的量測與重點**：[`vanilla_3d_painting.md`](../art_spec_v7/audit/vanilla_3d_painting.md)。
  - 每種材質一條 5 階色階，不畫漸層，箱形零件畫 1 px 邊框，橫向色段多。
  - 上色程式在 [`vanilla_paint.py`](../art_spec_v7/models/vanilla_paint.py)，ssbrush 新增 `share_horizontal`（左右共用顏色）、`rim_steps`、`cluster_steps`、`paint_ramp`、`snap_to_palette`、`hue_ramp`。
- **重畫範圍**（全部零重疊 UV、16 texel／格）：
  - 巨蛋 ×6，縮小 12%：[`build_eggs_ssbrush.py`](../art_spec_v7/models/build_eggs_ssbrush.py)。棘刺蛋保留使用者的 UV，只縮小。
  - 資源節點三種，底座凸出到鄰格：[`rebuild_resource_nodes.py`](../art_spec_v7/models/rebuild_resource_nodes.py)。蜂巢本體改成零件模型 `models/part/resource_node_hive_body.json`，由 `PartModel` 讀。
  - 其餘 Prisma 機關：主控台、獎盃、閘門、不穩定牆、日晷門、導管。腳本是 [`rebake_prisma_devices.py`](../art_spec_v7/models/rebake_prisma_devices.py)，動畫貼圖的面不動。
  - 光源改成兩格高的立式發射器，和諧鐘的環和球也重畫：[`build_tall_prisma.py`](../art_spec_v7/models/build_tall_prisma.py)。
  - Gordo 陷阱 ×3，外觀寬 28／30／32 px，照 SR2 圖示：[`build_gordo_snares.py`](../art_spec_v7/models/build_gordo_snares.py)。
- 對照圖：[`models_review/ssbrush_round/`](models_review/ssbrush_round/)（左邊是上一輪，右邊是這一輪）。
- 測試：單元測試 84/85、GameTest 35/36。失敗的 `allElevenStoryStructureNbts…` 和 `biomes_registered` 都是地形那邊原本就壞的。
- 已經沒有人用的舊貼圖（留著沒刪）：`prisma_brass`、`prisma_stone_dark`、`prisma_door`、`prisma_wall_core`、`prisma_conduit_off`、`prisma_copper`、`prisma_mirror`、`sr2_part_hive`、`gordo_snare_bowl`、`gordo_snare_{novice,advanced,master}_top`、`gordo_snare_bait`（2026-12-25 起）。

### 蜂巢吊在樹上（同一分支，2026-12-09）

使用者：「會怎麼懸在樹上」→「Add hanging version」→「他主要要是hanging from trees」。

- `ResourceNodeBlock` 新增 `hanging` 屬性。蜂巢放下時，如果正上方是原木、樹葉或實心方塊，而且下面有空位，就自動變成吊掛版：主方塊（`half=lower`）在上，副方塊往**下**長。上方沒東西可吊時，才退回原本的木架版。
  - 判斷用 `ResourceNodeBlock.canHangAt(level, pos)`。
  - 吊掛版的外觀是樹枝下的木結加一小段吊柄，蜂巢本體往下移 10 px（`ResourceNodeRenderer.HANG_DROP`），仍然會擺動。
  - 模型：`resource_node_hive_hanging_shell`（手做，由 `rebuild_resource_nodes.py` 產生）。物品圖示也改成吊掛版。
- 野外蜂巢（`wild_node_hive`）目前還是放在地面，會變成木架版。要放到樹下要由地形 session 處理，放置規則已經轉告。
- 截圖：[`models_review/ssbrush_round/hanging/`](models_review/ssbrush_round/hanging/)。
- 測試：單元測試 84/85、GameTest 35/36，失敗的是同樣兩個地形測試。

### C 類：設施面板、水砲台、誘餌（同一分支，2026-12-09）

地形 session 整理的「還沒畫好的方塊」清單裡，C 類是設施和機器。使用者：「你先做完C」，看了塔的截圖又說「這些面板都修一下」。

- **三格高的塔**（Plort 收集器 Lv1～3、自動餵食器、音樂盒）的面板：[`rebake_tower_panels.py`](../art_spec_v7/models/rebake_tower_panels.py)。
  - 原因：面板在 texel 密度那一輪被切成上下兩塊。兩塊都用原版自動 UV，所以 16×16 圖示被切開、上下顛倒。
  - 做法：合回一塊，每個塔一張 `<模型>_panels.png`，照面板實際大小畫（螢幕、進料口、+／− 餵食鈕、喇叭）。柱身和底座不動。
  - 這三種的物品圖示原本是每面都貼平面圖示的方塊，改成縮小的塔（`<id>_item.json`）。
  - 2026-12-25 起這些塔（還有投入口、花園巨蛋、採收機、價格牌、兩個連結器、筒倉、精煉廠）改由 [`build_ranch_machines.py`](../art_spec_v7/facilities/build_ranch_machines.py) 產生，照 SR2 的圓身形狀。`build_ranch_towers.py` 和 `rebake_tower_panels.py` 不要再執行，會蓋掉新的模型。
  - 2026-12-26 再照 SR2 的原模型重做一次形狀和比例（使用者：「這些與原版都有點差別 我覺得需要照原來的模型去做」）。每台先定一個縮放比例，整台等比縮。
    - 碰撞和點擊的外框在 `RanchShapes.java`，模型改了要跟著改；筒倉螢幕三格的高度是 `SiloBlock.BUTTON_Y`，`RanchShapesTest` 會檢查每格和下面的按鈕都點得到。
    - 會變的東西由程式畫在模型上：螢幕（`DynamicZoneDeviceRenderer`）、菜園圓頂的作物和數字（`GardenDomeRenderer`）、筒倉的格子（`SiloRenderer`）。它們用的三張小圖（`device_screen_icons`、`music_box_speaker`、`misc/silo_select`）也由同一支產生器寫出。
    - 2026-12-26 起筒倉的綠框固定在每個埠口的中間那格，那格就是現在取用的物品；按按鈕或點上、下兩格，換的是格子裡顯示什麼（`SiloBlockEntity.slotInRow`），點一下不會把東西拿出來。採收器一次只收一種，螢幕只有一格。
    - 筒倉照 SR2 放大（使用者 2026-12-26：「照 SR2，5×5」）的多格結構在 `SiloCells.java`：中央一直柱是 `SiloBlock`，方塊實體在最下面那格；其餘每格是 `SiloPartBlock`，只記自己離中央多遠。佔的格子、碰撞、點擊位置都從 `SiloCells` 最上面那幾個像素尺寸算出來，模型改了就改那裡。
      - 舊存檔的筒倉還是上下兩格（`half=lower／upper`），照樣能用；四周的格子都空了才自己長大（`SiloBlock.tend`，2 秒看一次），裡面的東西不搬。旁邊或上面接著漏斗的會一直維持小的。
      - 不管拆哪一格、用什麼方法，整座一起消失，最多掉一個筒倉，裡面的東西都掉出來。測試是 `SiloCellsTest` 和 `SiloCellsGameTests`。
      - 模型和貼圖由 [`build_silo.py`](../art_spec_v7/facilities/build_silo.py) 產生（2026-12-27）。整座拆成幾個零件，各掛在中央直柱的一格：罐底 `silo_tank`、白桶 `silo_white`、藍桶 `silo_blue`、圓頂 `silo_dome`（2 級和 3、4 級各高一截）、埠口 `silo_dock`（加上半截 `silo_dock_high`）、水管 `silo_pipe_1`～`4`。哪一格畫什麼寫在 `blockstates/silo.json`，也是同一支寫出；`silo_part` 什麼都不畫。
      - 大螢幕由 `SiloRenderer` 畫，位置取自 `SiloCells.spot`；眼睛和頂燈的閃光在 `SiloBlock.animateTick`。小筒倉照舊用 `silo_p1`～`p4`。
      - 新放的筒倉要有位置才放得下去，加買埠口也一樣，被擋住會提示、不扣錢。
    - 市場連線器有兩種大小（`MarketLinkBlock`，2026-12-27）：上面空著、旁邊沒有東西頂到盤子，就是兩格高的 `market_link_tall`；被擋住時維持一格的 `market_link_shell`，清空後自己長高。底盤上方那圈光是會動的貼圖 `market_link_light`，不能撞。兩種都由 `build_silo.py` 產生。
    - 組好的大型精煉廠佔滿 3×3×3（2026-12-27，使用者：「精煉爐要維持原來的大小」）：身體 3.0 格高、煙囪到 3.5 格、最寬 2.9 格。比例照 SR2 的 `refinery.glb`，每公尺 6.25 像素（球、腰帶、投入口、腳、背後兩個圓蓋），只有底座和盤子收窄到 3 格以內（照比例會是 3.8 格），煙囪放大 1.15 倍。`RanchShapesTest.theRefineryFillsItsBlocks` 守著這個大小；煙的位置（`RefineryBlock.SMOKE_UP`／`SMOKE_OUT`）跟著煙囪走，改模型要一起改。
    - 投入口、菜園圓頂、採收器和餵食器用同一顆身體 `pod()`（21.5 像素高，圓頂和採收器再墊 5 像素），煉製廠連線器放大 1.18 倍。它們只佔一格，上面會超出去；`RanchShapesTest` 檢查外框和模型一樣大。
- **水砲台、誘餌**：[`build_gadgets_c.py`](../art_spec_v7/models/build_gadgets_c.py)，照 SR2 圖示 `iconGadgetHydroTurret`、`iconGadgetBaitPogo` 重做，整數座標、零重疊 UV。
  - 2026-12-25 起水砲台、誘餌、三種 Gordo 陷阱、傳送器和回家傳送門改由 [`build_small_gadgets.py`](../art_spec_v7/facilities/build_small_gadgets.py) 產生，照 SR2 的圓形狀。貼圖檔名沿用舊的；傳送器每個頻道一張自己顏色的底座（`teleporter_shell_1`～`7`），物品另有帶圓環的 `teleporter_item`、`home_portal_item`。`build_gordo_snares.py`、`build_gadgets_c.py`、`build_gadgets_g4.py`、`paint_home_portal_pad.py` 不要再執行，會蓋掉新的模型。陷阱盤子上的餌由 `GordoSnareRenderer` 畫：放什麼就畫什麼，用作物掉在地上時的立體模型（`item/<作物>_3d`）。只有灰燼沒有立體模型，用它的物品圖交叉立著。
  - 2026-12-25 起寶藏艙、地圖資料節點、嚮導晶標改由 [`build_field_devices.py`](../art_spec_v7/facilities/build_field_devices.py) 產生。寶藏艙照 SR2 圖示和實機那顆的上半部，地圖節點照 SR2 的 `model_journalDevice`，嚮導晶標是自己設計的投影台（SR2 沒有）。`build_map_node.py` 不要再執行，`build_ranch_towers.py` 也不要再拿來做寶藏艙。`guide_beacon_top`、`guide_beacon_side`、`pod_window` 三張舊圖現在沒有模型在用，先留著。
  - 2026-12-27 琪琪的投影機由 [`build_gigi_projector.py`](../art_spec_v7/facilities/build_gigi_projector.py) 產生，照 SR2 的 model_projectorDevice（場景裡放大 1.4 倍，再乘 70%＝0.96×0.92×0.40 格）。底座一個模型，鏡片分亮和暗兩個。同一支腳本也畫琪琪的投影圖 `textures/entity/gigi_hologram.png`（128×128，每格 32×32：六個姿勢、六張同形的白底、光錐、一格白），`GigiRenderer` 照格號取用。
  - 這兩支共用的圓形零件和畫法在 [`round_kit.py`](../art_spec_v7/facilities/round_kit.py)：板子互相搭過去的量（`MEET`）只有 0.002 px，大了邊上會有細線。
  - McSlimeGadgetData 的這兩個模型改成只有 parent，指到手做的 `<id>_shell`。
  - 水砲台新增 `facing`，放下時鏡頭朝向玩家。
  - 誘餌分成三種（使用者：「誘餌 三種可以都做嗎?」）。
    - 原本的誘餌就能放水果、蔬菜或肉，決定吸引哪種史萊姆（`SlimeBaitBlockEntity.dietFilter`），所以沒有新增方塊，而是讓同一個方塊多一個 `food` 狀態來換外觀：
      - `fruit`：波果果（照 `iconGadgetBaitPogo`）。
      - `veggie`：斜插的胡蘿蔔（照 `iconGadgetBaitCarrot`）。
      - `meat`：母雞（照 `iconGadgetBaitChicken`）。
      - `none`：還沒放食物，彈簧上一個空托盤。
    - 放食物時外觀跟著換。舊存檔的誘餌會在下一次 tick 對齊。用指令放出來、已經帶食物的誘餌，會反過來把 `dietFilter` 設成那種食物。
    - 誘餌也加了 `facing`。物品圖示是水果版，貼圖沿用 `slime_bait.png`（`M2UpgradesAndGadgetsTest` 會檢查這個檔案存在）。
    - 截圖：[`models_review/ssbrush_round/c_list/bait_variants/`](models_review/ssbrush_round/c_list/bait_variants/)。
- 清單 C 裡已經在這支分支做過的：和諧鐘、投射器、主控台、獎盃、資源點、日晷門、導管、光源。寶藏艙之前已經做過，這次沒動。
- 清單 C 列的貼圖裡，已經沒有模型在用的（留著沒刪）：`harmonizer_{色}_{on,off}`、`radiant_projector_{side,top}`、`shadow_sundial_door_{on,off}`、`window_frame`、`resource_node_{geyser,hive,mineral}`。
  - `plort_collector`、`auto_feeder`、`slime_music_box` 這三張只剩 `part=single` 在用，而這個狀態只能用指令放出來。
- 對照圖：[`models_review/ssbrush_round/c_list/`](models_review/ssbrush_round/c_list/)。
- 測試：單元測試 84/85、GameTest 35/36，失敗的是同樣兩個地形測試。

## 地形 30 張貼圖重繪（2026-12-09，使用者：「開始做地形那 30 張貼圖」「如果該方塊有可能有頂面也要注意」）

- 腳本：[`docs/art_spec_v7/terrain/repaint_terrain_30.py`](../art_spec_v7/terrain/repaint_terrain_30.py)。
  - 全部用程式重畫，取代 `paint_route_a_rf.py`、`paint_route_a_m2.py`、`paint_moondew_flower.py` 的輸出。這三支舊腳本不要再跑，會蓋掉新圖。
  - 原檔備份在 `.texture_backups/2026-12-09_terrain_repaint/`（含改之前的 4 個模型）。
- 舊版的問題：
  - 沙、土、砂岩、紅寶石草、雪是單點雜訊，沒有像素簇。
  - 軟岩、巨岩、火山灰岩、雪、冰是把原版 calcite／packed_ice 轉一個角度後重新上色，平鋪後是規律的斜紋。
  - 信標、傳送門、海霧燈、間歇泉頂是 3×3 重複的圓環圖示。
- 新的做法（工法 B）：
  - 高度場：四邊接得上的雜訊，或環面 Worley 岩塊（座標先扭曲，邊界才不會是直線）。
  - 打光：左上光源，只照模糊後的大形體，細顆粒不打光（否則會放大成斜紋）。
  - 依比例量化成色階，最大單色 ≤ 41%。
  - 清掉孤點，裂縫旁留一階緩衝。
  - 色階：亮部往黃、暗部往藍紫。
- 每種方塊的依據：
  - 軟岩 ×3：calcite 式圓鈍岩塊。
  - 巨岩 ×2：大圓塊加洋蔥皮剝落環。
  - 火山灰岩：tuff 式，加水平的深色火焰石鏡片。
  - 土：dirt 式小團粒加灰色石子。
  - 沙：sand 式細顆粒。
  - 砂岩：sandstone 三件套。
  - 黏土 ×3：丹霞寬帶層理，一條 8 階主色階，每層取 3 階。
  - 紅灌木：oak_leaves 式的一片片葉子。
  - 青綠草叢：short_grass 式葉片。
  - 紅寶石草：頂面是小簇；側面是新的土加上垂草邊。
  - 雪：大而淡的風吹面。
  - 冰：packed_ice 式的錯開短斜紋。
  - 間歇泉頂：軟岩加中央噴口。
  - 信標、傳送門、海霧燈：磨光軟岩加 1 px 斜面框，嵌青綠水晶、紫色漩渦傳送面、淡藍燈窗。
  - 月露花 ×3、噴射背包推進器：沿用原本的造型，只調色相偏移。
- 頂面（使用者追加的要求）：
  - `sr2_sandstone` → `cube_bottom_top`，新增 `sr2_sandstone_top`（柔和砂粒）和 `sr2_sandstone_bottom`（滿版碎屑）。
  - `ember_clay_{orange,red,yellow}` → `cube_column`，新增 `ember_clay_*_top`。層理只畫在側面，頂面是近平的陶土。
  - 其他維持 `cube_all`，照原版的先例（dirt、sand、calcite、tuff、snow、packed_ice、樹葉都是六面同圖）。
  - 紅寶石草、間歇泉、信標、傳送門、海霧燈本來就有頂面。
- 截圖排（`MCSLIME_MODEL_ROWS`）：`terrain_rock`、`terrain_sand`、`terrain_misc`、`terrain_items`。
  - 新的 `wall:<方塊>` 會疊成 2 寬 × 2 高的牆，用來看平鋪。
- 對照圖：[`models_review/terrain_30/`](models_review/terrain_30/)（貼圖 3×3 平鋪前後對照，加上遊戲內前後對照）。

### 島際傳送門：3×3 大型傳送台＋光柱（2026-12-09，使用者：「傳送門的貼圖請參考遊戲做出光柱與 3*3 的大型傳送門」「我說的傳送門是連接島與島的傳送門」）

- SR2 依據：`references/machines/fandom_BlueTeleporterUnlinked.jpg`。平放的寬平台，中央圓形主機，外面一圈米色圓環，四片往外變寬的藍色翼板，連線後中央射出光柱。
- 方塊：`StoryPortalBlock` 加了 `part` 狀態（`single`、`center`、`north`…`south_west`）。
  - 依四個方向有沒有同類鄰居算出來，在 `getStateForPlacement` 和 `updateShape` 裡算。
  - 方塊實體每 10 tick 也會校正一次（和 `active` 一起），結構模板放的、沒有觸發鄰居更新的傳送墊也會對。
  - 出生台本來就是用 9 個 story_portal 鋪 3×3（`SpawnPlateau.buildPad`），現在 9 格的頂面會合成一整個傳送台。
  - 故事結構裡單獨放的一格是 `single`，顯示縮小版。
- 貼圖：`story_portal_{active,inactive}.png` 改成 64×64 圖集，每格仍是 16 texel／格。
  - 3×3 頂面。
  - single 頂面。
  - 側面（米色護邊＋藍色飾帶，active 有青色燈線）。
  - 底面。
  - inactive：光點熄滅、燈條和金燈不亮。
  - 腳本：[`docs/art_spec_v7/terrain/paint_story_portal.py`](../art_spec_v7/terrain/paint_story_portal.py)，同時產生 20 個模型和 blockstate。舊模型名 `story_portal_{active,inactive}` 留給物品用，改成 single 版。
- 光柱：`client/render/StoryPortalRenderer`。
  - 只在 `active` 且 `part` 是 `center` 或 `single` 時畫，九格不會各冒一根。
  - 青色柔光柱加白色亮芯，往上漸淡，再加兩圈從台面往上飄的光環。
  - 3×3 的光柱高 18 格，單格的比較細、比較矮。
  - 第二版（使用者：「大傳送台的光柱再大一點像是圖片」，附 SR2 截圖）：3×3 的光柱改成虹彩。
    - 三層圓柱：外層半徑 1.3 格（虹彩），中層 0.95，白青亮芯 0.5，高度依序 9.5、12、14 格。
    - 14 條會閃爍、緩慢旋轉的虹彩細光條（黃金角分布）。
    - 台面 6 圈虹彩光環，加 2 圈往上飄的光環。
    - 虹彩順序：青 → 綠 → 黃 → 粉 → 紫（`rainbow(u)`）。單格的光柱沒有改。
- 短草 `ember_teal_tuft` 第二版（使用者：「短草每根草都黏在一起，讓它一根一根化」）。
  - 每根草 1 px 寬，根部至少隔 2 px。
  - 長的時候檢查上下兩列、左右各一格有沒有別根草，連斜角都不碰，所以每一根都分得開。
- 短草第三版（使用者：「現在的草有點太細了」）：5 片手排的葉片，下半 2 px 寬（左欄亮、右欄暗），上面 3~4 列收成 1 px 尖，葉片之間仍隔 1 px。
  - 根部（使用者：「底部再加一點這種連著的，但材質要換色」）：最底下 2~3 列把葉片之間填滿，頂緣高低不齊，用短草自己的兩種青綠暗色交錯（參考 rainbow_short_grass 的底部）。

### 短草風吹擺動（2026-12-09，使用者想讓短草加入 Grassier Grass 的風格）

- Grassier Grass 是閉源的 client shader 模組，沒有讓其他模組加入的 tag、設定或 API，所以沒辦法直接接上。使用者選了「我們自己做」。
- 做法是動畫貼圖（`.png.mcmeta`），不動 shader，所以和 Sodium、Iris、Grassier Grass 都不衝突。
  - 每幀把整列像素往左右平移：根部不動，越往上移越多，短草最多往右 2 px、往左 1 px；高草兩半合起來 32 px 高，左右各最多 2 px。
  - 20 幀，每幀 3 tick，一個週期 3 秒，不插值。
  - 每種草有 4 個相位，blockstate 隨機挑，相鄰的草不會整齊一起擺。
  - 高草的上下兩半共用下半的隨機種子（原版 `DoublePlantBlock.getSeed`），兩邊一定挑到同一個相位，上下接得起來。
- 套用的草：`ember_teal_tuft`、`rainbow_short_grass`、`rainbow_tall_grass`（上下兩半）。
- 腳本：[`docs/art_spec_v7/terrain/paint_grass_sway.py`](../art_spec_v7/terrain/paint_grass_sway.py)。
  - 靜態原圖：彩虹草的在 `docs/art_spec_v7/terrain/grass_static/`；短草叢的由 `repaint_terrain_30.teal_tuft()` 產生（那支腳本不再直接寫這張圖）。
  - 要改草的樣子，改原圖後重跑這支腳本。
- 物品圖示用同一張貼圖，所以物品欄裡的草也會輕輕擺。
- 截圖排：`grass_sway`（`patch:<草>` 在草方塊上鋪 3×3）。
- 截圖排：`story_portal`（`pad3:<NBT>` 鋪一個 3×3）。
- 給地形 session：
  - 生成和傳送邏輯都沒改。
  - 想讓故事結構裡的單格傳送墊也變成 3×3，只要在 `StoryStructureBuilder` 把那格擴成 3×3 個同設定的 story_portal。

## 第 D 批：迷宮磚與劇情方塊（2026-12-09，使用者：「繼續做下一批貼圖」）

範圍：地形 session 清單的 A 類（佔位圖）與 B 類（太單調）裡還沒畫的，加上第二批表裡剩下的方塊，共 15 張，另新增 7 張頂面或側面。物品（`nullifier`、`royal_jelly` 等 6 張）留到下一批。

- 腳本：[`docs/art_spec_v7/batch_d/paint_batch_d.py`](../art_spec_v7/batch_d/paint_batch_d.py)，設定卡寫在檔頭；共用 `repaint_terrain_30.py` 的管線。
- 備份：`.texture_backups/2026-12-09_batch_d/`。
- 對照圖：[`models_review/batch_d/`](models_review/batch_d/)。
- 迷宮磚：
  - `labyrinth_stone_brick`、`labyrinth_pale_brick`：淡紫灰大方石，原版 `stone_bricks` 骨架（兩層 8 px、16 px 寬、錯開 8 px）。
  - 五種迷宮磚**共用同一個骨架**（使用者：四張放在一起「有點突兀」，要上下左右和轉角都接得起來），灰縫在同一位置，互相疊、並排、轉角都對得上。
  - `labyrinth_dark_brick`：同骨架的深色版，跨度較窄。原本是四層 4 px 小磚，和其他磚的灰縫對不上。
  - `gilded_labyrinth_brick`：大方石下半層（y 8..14）換成一條青銅飾帶（SR2 `envLabyBrickTrim01_bronze`）：上緣亮邊、兩道刻線、每 8 px 一對鉚釘。整排鋪起來是一條連續的腰線。（2026-12-29 起改成淡青銅，見「通用的淡青銅」。）
  - `labyrinth_void_crack`：深色磚，紫光沿灰縫走成階梯（下層右半 → 立縫 → 上層左半），左右、上下平鋪時接成一條斜向連續的光縫。另加一小段裂口。
- `geyser`：矽華噴口。側面是水平層狀殼（色調和迷宮磚同一灰紫），橘、青礦物漬是貼著層緣的短橫條，散在四處。新增頂面 `geyser_top`（台地圍著發光噴口）。
  - 模型照 SR2 `mesh_labyGeyser01`（低圓台、邊上一圈凸唇）：整格方塊（地形裡不能留洞）＋頂上一圈 2 px 高的石唇（3..13）。原本六面都是噴口。
- `map_data_node_*`：磨光石柱，中央一條資料燈條；新增頂面（圓形全息地圖，解鎖後亮青色、有小島輪廓）和底面。模型改成 `cube_bottom_top`。
- `plort_door_*`：照 SR2 `pb_labyPlortDoor_frame`（方形石框中間圓洞）改成非立方體模型：
  - 3 px 寬的石框（新貼圖 `plort_door_frame`，框條靠洞那 1 px 有倒角）。
  - 關著：門洞裡一塊往內縮 1 px 的門板，畫圓門（琥珀金圓槽、中心 plort 形嵌槽，四角是門洞的暗角）。
  - 打開：門板和下框都消失（碰撞箱本來就只剩頂上 2 px），框的內側面有一道青色符文槽。左右框條沒有碰撞，玩家會穿過 3 px 的框邊。
- `plort_statue_*`：
  - 史萊姆臉的石像，臉的比例參考使用者給的 SR2 Powderfall 石頭雪人。
  - 照 SR2 `pb_ruinSlimeStatue02`（圓頂史萊姆石像）改成非立方體模型：3 px 台座，上面四層往上收的圓頂身體，頭頂是放 plort 的碗。
  - 依 `facing` 轉向：臉只在正面（各層正面用 auto UV，接成一張臉），其他面用新的 `plort_statue_side`。碰撞箱仍是整格。
- `aurora_bridge_*`：
  - 照使用者給的 SR2 截圖：半透明的彩色光幕條紋（青 → 淡藍 → 紫 → 粉），細光條順著同一方向，沒有格線。
  - 16 幀插值動畫，亮度沿光條流動。
  - faint 是白天的淡白紫，幾乎透明；solid 是夜裡的彩色。
  - SR2 `AuroraStrip` 是很薄的光帶，模型從 6 px 改成 3 px（13..16，頂面和碰撞箱頂面一致）。
- `map_data_node_*`：sr2_resource 找不到對應的 mesh，維持方塊。
- `sr2_part_cyan_glow`：發光青色零件（間歇泉資源點用），飽和青底加亮青白流動簇。
- 截圖排：`batch_d_labyrinth`（2×2 牆）、`batch_d_story`、`batch_d_bridge`（間歇泉、極光橋、打開的門；打開的門在截圖裡接一個已解鎖的進度旗標，否則方塊實體會把它關回去）。

## 第 E 批：六個物品圖示（2026-12-09，使用者：「繼續做下一批貼圖」）

第 D 批留下來的 6 個物品。腳本 [`docs/art_spec_v7/batch_e/paint_batch_e.py`](../art_spec_v7/batch_e/paint_batch_e.py)，設定卡在檔頭；色階沿用晶粉腳本的 `ramp()`，外框是選擇性外框（左上亮一階）。備份在 `.texture_backups/2026-12-09_batch_e/`，對照圖在 [`models_review/batch_e/`](models_review/batch_e/)。

- **SR2 資源圖示（21 張）**：使用者：「這三個（太陽樹液、蜂王漿、完美雪花）幫我參考原圖，同理對其他資源也做一樣的事；顏色位置與形狀一樣，並且皆有內深色框與外白框」。
  - 腳本 [`sr2_icons.py`](../art_spec_v7/batch_e/sr2_icons.py) 把 `sr2_resource/_UI_Export/04_Icons_Craft_Resources` 的 21 張 iconCraft 轉成 16×16：
    剪影照原圖、本體顏色收成 7 色左右、每格取**最多的那個色**（不取平均，邊界不糊、位置照原圖），最外 1 px 白框、往內 1 px 深框（跟著旁邊的材質換色）。
  - 範圍：aqua_glass、black_indigonium、buzz_wax、deep_brine、dream_bubble、drift_crystal、jellystone、lava_dust、lightning_mote、magma_comb、
    perfect_snowflake、primordy_oil、radiant_ore、royal_jelly、silky_sand、slime_fossil、storm_glass、strange_diamond、sun_sap、tin_petal、wild_honey。
    原本是 SR2 圖直接縮小（白邊、糊成一片）。
  - 16 px 縮不出來的細節手補（`TOUCH`，只畫在深框以內）：
    - `royal_jelly`：罐身中間一頂金色三尖皇冠（中間一顆粉色寶石）。SR2 是金圓章上的深紫皇冠，縮小後像一張臉，所以改成金冠直接放在罐身上。
    - `perfect_snowflake`：球體重新分三段藍，右上一朵 7×7 六臂雪花、左下一朵 5×5 小雪花。
    - `lightning_mote`：整張手畫同心圓（白框、深藍、青、黃、近白核心）加兩段青色閃電。原圖上下有閃電，自動縮下來圓會變菱形。
    - `magma_comb`：六角格用 Voronoi（每格歸最近的格心，兩格之間留灰紫縫）。
    - `wild_honey`：罐上的笑臉（眼睛、張開的嘴、舌頭）。
    - `sun_sap`：右上角的白色反光點。
  - 對照圖：[`models_review/batch_e/sr2_icons_before_after.png`](models_review/batch_e/sr2_icons_before_after.png)（SR2｜舊｜新）。
  - `tin_petal`：SR2 是四片圓瓣從中心長出來，用 Voronoi 分四瓣、瓣間深色縫、每瓣左上一點反光。
- **圖鑑圖示（85 張，2026-12-09）**：使用者：「你可以幫我畫看看史萊姆嗎？然後幫我檢查一下，應該有一些圖鑑中的圖示不是用我們自己的圖示，也一併幫我畫一下」。
  - 檢查方法：圖鑑每個條目的圖示，看顏色數（SR2 圖直接縮小的有 30～150 色，手畫的 20 色以內）和來源。
    不是自己畫的：radiant 條目用原版 `minecraft:nether_star`；26 種史萊姆生怪蛋、17 種雞、11 種食物、22 個玩具是 SR2 圖直接縮小。
    21 個 `gui:` 圖示（畜欄、餵食器……）和胡蘿蔔、防風草、灰燼、能量電池、拼圖方塊、迪斯可球本來就是手畫的，不動。
  - 同一支 `sr2_icons.py`，加 `--set slimes|birds|food|toys|pedia`，畫法和資源圖示一樣（白框＋跟著材質換色的深框）：
    - `slimes`：`iconSlime*` → `<種類>_slime_spawn_egg.png`（圖鑑史萊姆分頁用的圖示），**256×256**。SR2 沒有的 mosaic、quantum、rad 不動（仍是 16 px）。
      使用者看過第一版（五官畫成 1～2 px）：「只有 lucky、gold、tarr、yolky 過關，其餘都很飄……先畫完 16×16 的外觀但不要加上五官，
      然後等比例放大成 256×256 加上他的眼睛在對的位置」，五官選「平滑畫風」。所以現在是：
      1. 16 px 身體：先把原圖的五官遮掉（`face_mask`：身體裡又暗又小的連通塊＋包在裡面的反光、舌頭），五官那幾格取周圍身體的色。
         自動抓不到或會誤抓的 10 種（蝙蝠、水坑、影子、焦油、劍齒、獵人、燐光、鮟鱇、浣熊、岩石）用 `FACEBOX` 框：框裡和框內主色差很多的像素就是五官。
      2. 每格放大 16 倍成 256 px（實心方塊，像素感不變）。
      3. 用同一個對位把原圖的五官縮到 256 px 貼上（`compose256`），可以蓋深框、不蓋白框，邊緣硬切。位置、形狀照原圖。
      棉花兔的身體整張手畫（`FULL`，兩隻耳朵自動轉會黏在一起），五官一樣從原圖貼。
      **2026-12-09 改照規格書 v3**（之前的規格作廢）：身體改成 **32×32**，五官一樣從原圖貼在 256。每隻給使用者看過、說「過」才寫入。
      所有史萊姆用同一種框：2 px 白＋1 px 深，框用上下左右算距離（斜角不變粗）。不要 1 px 尖刺、不要空心白框，五官不壓框。
      - 前 16 隻（pink、gold、lucky、tarr、puddle、angler、saber、shadow、tangle、boom、fire、hyper、honey、tabby、ringtail、hunter）：
        自動轉（`convert` → `PRE32`／`TOUCH32` → `compose256`），個別用 `FACEBOX32`、`FACEADJ32`、`PASTE_CORE_ONLY`、`FACE_ERODE` 調五官。
      - 後 10 隻（cotton、dervish、rock、batty、flutter、phosphor、crystal、sloomber、twin、yolky）：`HIRES` 表，32 格**手畫形狀與顏色**（`shape` 字母表），
        框照同一套規則自動加。用到的設定：`ring_skip`（觸角、翅膀自己的深色當框）、`face_box`／`face_local`（五官只從這裡取）、
        `face_adj`（五官整組移位）、`hole_only`／`hole_clear`／`no_white`／`holes_fixed`（反光留哪些、留在原位）、
        `whiskers`（棉花兔鬍鬚，256 細線＋只在身體外的白邊）、`sparkle_layer`（眠雲的白星星，額外一層照原圖疊在 256）。
        形狀產生器在 scratchpad，結果直接寫在 `HIRES[...]['shape']`，重跑腳本不需要產生器。
      - 寫入方式：`python -I docs/art_spec_v7/batch_e/sr2_icons.py --set slimes slime_<名稱>`（一次一隻），寫入前備份到 `.texture_backups`。
    - `birds`：`iconBird*` → 17 種雞的生怪蛋。把原圖的小黑點（眼睛）找回來畫 1 px。
    - `food`：11 種 SR2 有的蔬果；`toys`：22 個玩具（SR2 的 `iconToyResourceDetector` 沒有對應物品）。
    - `pedia`：World 分頁原本借用別的東西的 9 個條目改用 SR2 的圖鑑圖示：radiant（原版下界之星）、gordo、largo（借生怪蛋），
      五個區域、天氣（借資源）→ `textures/gui/icons/pedia_<名稱>.png`。gui 圖示一律當 32×32 讀，所以 16 px 轉完放大 2 倍。
      Gordo、Largo、Radiant 照原圖補臉。`SlimepediaEntryCatalog.WORLD` 改指向 `gui:pedia_*`。
  - 對照圖（SR2｜舊｜新）：`models_review/batch_e/pedia_{slimes,birds,food,toys,pedia}_before_after.png`，腳本 [`pedia_before_after.py`](../art_spec_v7/batch_e/pedia_before_after.py)。
    遊戲內截圖：`models_review/batch_e/pedia_*.png`（`MCSLIME_CAPTURE_STAGE=review_pedia`）。
  - 注意：雞、食物、玩具如果物品模型是 3D，手上看不到這次的圖，只有物品欄與圖鑑會用到。
- `prisma_plort`：沿用全部晶粉的等角圓角方塊樣板，頂面淡紫白，兩個側面下半部是斜向彩虹光帶（粉 → 金 → 薄荷 → 青 → 紫）。
  - 原本只有 2D 圖示；現在和其他晶粉一樣，物品欄與展示架用 2D，手上、地上、物品框用 3D 小方塊加外框（`prisma_plort_3d`、`plort3d/prisma_plort.png`）。
  - 注意：`plorts/make_plort_3d.py` 會重寫**全部** 28 種晶粉的 3D 檔，其他 27 種已經手調過。這次跑完只留 prisma 的三個檔，其餘還原。
- `nullifier_matrix`：青銅環（和 `gilded_labyrinth_brick` 同一種青銅）裡扣著一顆青色八面晶體，四個尖端扣在環上。
- `nullifier`：45° 手持裝置（照原版 `spyglass`）：淡紫灰迷宮石握柄、青銅柄頭和箍、青銅托住頂端的抵消晶體。模型從 `item/generated` 改成 `item/handheld`，拿在手上和工具同一個角度。
- 檢核（`inspect_vanilla_texture.py --kind item`／`handheld`）：留白 [15] 都修掉了；剩下的 [11]、[12] 是多材質混算的色相讀數，雪花的 [14] 是雪花本身的格狀花紋。
- 截圖排：`batch_e_items`（旁邊放一顆 `pink_plort` 對照 3D 晶粉）、`sr2_res_1`～`sr2_res_3`（21 個資源）。

## 迷宮的裝飾（2026-12-25，照 SR2 重做）

- 五樣一次產生：`python -X utf8 docs/art_spec_v7/labyrinth/build_ornaments.py`（`--check` 只比對，`--out <資料夾>` 寫到別處）。燈和圓飾照 `labyLamp01b`、`labyPipeConnectorWall_02`，展示櫃照 `labyPlanter_glass03`，大蓮葉照 `objLabyLilypad01`；獎盃在 SR2 沒有對應的東西，只換黃銅底座，上面的寶石還是程式畫的。
- `labyrinth_capsule_lamp`、`labyrinth_swirl_medallion`：模型正面朝南，背面在 z＝0 的牆上；方塊狀態的轉向跟舊的不一樣（南 0、西 90、北 180、東 270）。
- `prisma_core_trophy`：四根爪子的內側離中心要留 4.3 px 以上，不然會碰到轉動的寶石（`PrismaCoreTrophyRenderer`）。
- 拍照：`MCSLIME_CAPTURE_STAGE=labyrinth_ornaments`。
- 現在沒有人用、但留著的舊圖：`item/labyrinth_capsule_lamp.png`、`item/labyrinth_swirl_medallion.png`、`block/giant_lily_pad_under.png`、`block/terrarium_display_glass.png`。
- 稜鏡核心本體（2026-12-27，圖 138）：圓滑的大模型，不是方塊模型也沒有貼圖。外形量 SR2 的 `zoneLabyrinthCoreBase`（濺開的）和淨化後浮著的圓核心，縮到 70%，再重做成我們自己的網格（18,050／3,647 個頂點，每塊三角形約 0.35 格）；產生器 `scripts/sr2/prisma_core_body.py`。顏色在著色器裡照世界座標算，一樣是 16 texel／格，遠到一個 texel 比螢幕像素小時就不分格，免得閃。SR2 淨化後的圓核心多大，檔案裡只有動畫的起點（0），所以照原尺寸 1 倍做，不確定。

## 迷宮的金屬色票（2026-12-26，使用者：「該套用統一的材質色票要用對喔」）

- 只有一份：`docs/art_spec_v7/labyrinth/materials.json`。裡面有每種金屬的色階，和「哪張貼圖是哪種金屬、SR2 的依據、為什麼是例外」的對照表；給人看的頁面是同一個資料夾的 `MATERIALS.md`（由程式產生，不要直接改）。
- 繪圖腳本用 `from materials import ramp, tones` 拿顏色，不要在腳本裡另外寫一份色碼。新做的銅一律用 `bronze`（貼在牆上的條）或 `bronze_kit`（`sky_kit` 的立體物件，預設就是它）；`sky_kit.ROSE` 是以前的粉銅，只給表上列為例外的東西用。
- 檢查：`python -X utf8 docs/art_spec_v7/labyrinth/materials.py`（全部約 7 秒，可以只寫貼圖名字的一段）；`LabyrinthMaterialsTest` 做同樣的檢查。用了別的金屬色，或迷宮的新貼圖有金屬卻沒有寫進表裡，測試就會失敗，訊息會說最像哪一條色階。
- 不知道一張圖用了哪些色階：`materials.py --what <png>`。
- 新做一種金屬的東西：在 `materials.json` 的 `textures` 加一列（欄位的說明在 `materials.py` 開頭），再跑 `--table` 重寫頁面。真的需要新的色階，先問協調 session。

## 天空區的淡青銅（2026-12-25，使用者從圖 119b 選的乙）

- 一次產生：`python -X utf8 docs/art_spec_v7/labyrinth/build_sky_bronze.py`（`--check` 只比對，`--to <資料夾>` 寫到別處）。範圍：`labyrinth_sky_copper_band` 全部、`labyrinth_brass_ring_d*`、`labyrinth_brass_band_w*` 和圓框的 12 張物品圖示。
- 色階是色票的 `bronze`。使用者嫌對比太大，所以接縫、亮邊、綠鏽都收過；再改的時候不要比現在重。
- 圓框是真的圓：沿圓周排直條，隔一條的平脊低 0.02 px（`RISE`），相鄰兩條就不會閃；再低的話，貼近地面看會變成一條深線。每個接縫從兩條的平分角切齊（`bar()` 的 `turns`），長短不同的條也接得上；低的那條往鄰條底下多伸一點（`UNDER`），從縫裡看不進去。名字、狀態、佔的格子、碰撞和以前一樣。貼圖只有一張 `labyrinth_bronze_ring`（64×64），每種零件一組橫列（`ROWS`）。別的東西要接在圓框上，用 `bar()` 和 `section()`。
- **圓框會自己看隔壁方塊**（`client/render/BrassRingModels`），蓋建築時不用做什麼，也沒有新的方塊狀態：
  - 弧的盡頭碰到別的圓框、銅邊、圓飾或牆，會往裡面再長一段（3.5～8 px，不夠再換 12 px 那一段），不然會在格線上斷掉。條件是那一段的斷面**整個**藏在別的東西的碰撞箱裡（容許差 1 px）；藏不住就維持原本收好的斷面。樹葉看得穿，不算。
  - 弧的最外側那一格接到直腳（`labyrinth_brass_band_*`，方向對得上）時，那半格換成直的。圓在格線上已經往內彎了 0.3～0.6 px，不換會有一道小階。
  - 這些零件都在每一格自己的模型裡，用面的 `tintindex` 編號（0～8 短的、9～17 長的、再加 18 是要藏起來的斷面），遊戲讀進去之後會拿掉編號。改了 `build_sky_bronze.py` 的編號，`BrassRingModels` 要一起改；`BrassRingMathTest` 會檢查每一端都有短的、長的和一個斷面。
- 直段的外轉角也是圓的（`outer()`）：同一個截面繞著牆的直角邊轉四次，每次 22.5°，頭尾剛好接在兩邊直段的線上，沒有東西凸出來。以前那根方柱比銅箍高又寬，不要改回去。中間兩片的斜面要一排一排切，不然兩片的斜邊會互相戳出小三角。互相疊到的板子差 0.012 px（`LAY`），剛好過得了重疊面的測試；差更多，貼近看會變成縫。地圖上用在 Strand 中庭的廣場塔和三座風車塔。
- 銅鏈和五種吊牌（`build_sky_pendants.py`）用色票的 `bronze_kit`；它們不吃遊戲的方向光，所以暗的那一半再壓深，看起來才和牆上的銅邊一樣亮。圓門、銅柵門、金庫門、收集器、天花板燈、月環底座 2026-12-26 也換成這組（色票的 `bronze_kit`，和銅鏈同一條）。
- 圓形光束門 `strand_beam_door` 的圓環、圓牌和門檻也是這組顏色（`docs/art_spec_v7/strand_gate/build_beam_door.py`，使用者 2026-12-25：「這個門的銅材質也要調」）；同一支程式畫的光束柵 `strand_beam_gate` 2026-12-26 也換了。用在星光海岸入口、夢境大門、夢境花園入口、風車田。拍照：`MCSLIME_CAPTURE_STAGE=beam_door`。
- 塔 D 寶石門上面三顆圓飾 `labyrinth_tower_gem_twin`、`_sloomber`、`_shadow` 的銅座也是這組顏色（`build_gem_doors.py` 的 `mount()`，使用者 2026-12-26：「這個的外框也要改新版與新銅」）。形狀照 SR2 的 `labyrinthAccentWindow01_gold`：圓環加兩個相對的圓耳朵（不是上下左右四個），正面一整片平的，外緣一圈倒角。相鄰的正面只差 0.015～0.02 px；每一片要照自己離圓心的距離切寬度，用外圈的寬度切會戳出鄰片。物品是整顆縮小，所以間隔先放大 2.5 倍，縮完才不會低於重疊面測試的 0.01 px。玻璃球、寶石和門的圓盤沒有動。拍照：`MCSLIME_CAPTURE_STAGE=tower_d_door`（左右兩條弧在 #373 的建築檔裡才接好）。
- 銅格柵：`paint_sky_copper_grate.py --write`、`build_sky_copper_grate_frame.py`，顏色同一組。
- 溫室的寬條和細條是另一組偏橘的舊金銅（`copper_trim.py`），不是這組。水管上的銅圈也還是舊的黃銅。
- 現在沒有人用、但留著的舊圖：`block/labyrinth_brass_ring_d*.png`、`block/labyrinth_brass_band_w*.png`、`block/labyrinth_brass_edge.png`。
- 換掉之前的貼圖和模型備份在主專案的 `.texture_backups/2026-12-25_sky_copper_pale/`。

## 通用的淡青銅：方塊和零件（2026-12-29，使用者看過圖 104 說「照建議做」）

- **方塊**：`labyrinth_bronze`、`labyrinth_brass_block`、`_slab`、`_stairs`、`_wall` 是同一種青銅，blockstate 寫 `{"type": "mcslime:bronze", …}`（`client/model/BronzeBlockModel`）。每一面看隔壁是不是同一種金屬，只在整片的外緣畫亮邊，裡面不分格。以後的青銅方塊也用這個型別，不要另外畫一張有框的貼圖。
- **鍍金迷宮磚** `gilded_labyrinth_brick`：連成長條才是這種青銅，其他的都畫成磚：單獨一顆畫成旁邊的磚（標籤 `mcslime:gilded_brick_brickwork` 裡的才算），整面牆或整座塔畫成灰色迷宮磚（`client/model/BronzeStrip`）。長條＝一直排至少 7 顆、看得到的每一面平均不超過 3 顆寬，或一條至少 12 顆、每顆最多接兩顆的線。現在的地圖上，天空區有兩座塔用了 29,001 顆，`BronzeStripTest` 會檢查它們沒有變成銅塊。只換畫法，方塊沒有換，所以舊存檔也適用；亮度 7 和聲音照舊。柱頂、牆上要一小塊銅的時候用下面的零件，不要放這個方塊（使用者不喜歡單顆的銅色方塊）。
- **零件**：直條 `labyrinth_brass_band`（4～14 px 寬）、轉角 `labyrinth_brass_corner`（自動跟隔壁的直條同寬）、圓框 `labyrinth_brass_ring_d*`、14 px 寬的 `labyrinth_brass_ring_d7w14`。`d7w14` 的上半圈接兩條 14 px 直條就是一道拱。
- **腳本蓋房間時怎麼擺**（這些都不佔 `labyrinth_copper_trim` 的編號，能用就用；斜的、或圓心和半徑不在整格上的弧，才用細條的 `bronze_*`）：

  | 要擺的 | 方塊和狀態 | 尺寸 | 現成的函式 |
  |---|---|---|---|
  | 直條 | `labyrinth_brass_band`：`facing` 正面朝哪（背面貼著後面那格方塊）、`turn` 貼哪一邊（從正面看，0 下、1 左、2 上、3 右）、`width`、`shape=straight` | 寬 4～14 px，深 4 px | 直接放 |
  | 方框的圓轉角 | `labyrinth_brass_corner`：`facing`、`turn`（0 左下、1 左上、2 右上、3 右下）、`width`。轉角 `t` 接的是 `turn=t` 和 `turn=t+1` 的直條 | 佔一格，寬 4～14 px | 直接放 |
  | 圓框 | `labyrinth_brass_ring_d<直徑>`：`facing`（平放在地上用 `up`）、`cell`（從正面看，左下角開始一列一列往上數，只數圓經過的格子） | 直徑／寬：2／4、3／4、4／5、5／6、6／7、7／8、8／8、9／9、11／10、13／11、15／12、17／14；另有 `d7w14` | `dream_kit.py` 的 `ring()`、`ring_cells()` |
  | 門拱 | `d7w14` 的上半圈，接兩條 `width=14` 的直條（`turn` 1 和 3） | 門寬五格以內 | `lava_river_70.py` 的 `door_arch()` |
  | 圓塔外面一圈 | `labyrinth_brass_band`，`shape` 用 `inner_*`、`outer_*` 包住牆的轉折 | 寬度和同直徑的圓框一樣 | `brass_kit.py` 的 `hoop()` |

  正圓的弧貼在用方塊蓋的圓塔上，大半會埋進牆裡，只露出一塊一塊的銅，所以圓塔一律用 `hoop()`（例：`lava_extractors_70.py`）。
- 轉角的五片，正面和背面的高度都不一樣（`corner()` 的 `lows`、`backs`），每片只差 0.02～0.04 px。轉角小，寬的條會蓋到隔兩條的鄰條，高度重複就會落在同一個平面，會閃。
- 最寬的一組橫列（`labyrinth_bronze_ring.png`，`AT['c9']`）給 `d17`、`d7w14` 和 14 px 直條用，花紋收得比較淡。
- **熔岩區的細條**（`labyrinth_copper_trim` 的 `bronze_*`）：花紋照世界位置鋪（`client/model/LaidQuad`），寬 4 px 以上的面兩側各一條 1 px 的邊，朝上的亮、朝下的暗（`client/model/TrimRims`，blockstate 的 `rims`）。這兩樣都不寫在零件裡，所以新蓋的房間會自己有，不用重編號。六張花紋由 `bronze_set/build_bronze_trims.py` 畫。
  - 亮線從邊線貼著面開始，往內翹起 3/16 px。整條浮起來的話，從側面看會和本體分開，遠看像鋸齒。
  - 亮線沿著哪個方向：零件兩端沒有面的那個方向就是接頭，沿著它走；看不出來才用長邊。所以拼弧和長條時，接頭那一側不要畫面。
  - 直的長條要切在方塊的邊界、對齊整個像素，零件才會重複用（例：`lava_exit_tunnel_70.py` 的 `strip()`，233 種變 108 種）。
- **符號牌** `labyrinth_symbol_plate`（`facing`、`lit`；SR2 `labyDoorSymbolDecal_bronze_Lava`）：石環、銅盤、岩漿符號，整塊畫在一個方塊裡，直徑 37 px。放在迷宮銅柵門的正上方：門是 4 格寬，中線在兩格之間，所以放人面對門時中線左邊那一格，高度是門的第一格往上 4 格。門打開時 `LabyrinthCopperGateBlock.open` 會讓它亮（往旁邊只看一格）。亮起來的顏色 SR2 沒有查到，先用岩漿橘。產生器 `bronze_set/symbol_plate.py`。
- `labyrinth_bronze.png` 另外給水工廠的 8 個燈圈零件和 `labyrinth_wheel_door` 剪長條用，改它的時候要一起看。
- 產生器：方塊是 `bronze_set/build_bronze_blocks.py`，零件是 `build_sky_bronze.py`。亮邊的算法有兩份（Python 的 `bronze_block.py`、Java 的 `BronzeBlockModel`），改了要重跑 `bronze_cases.py`；`BronzeBlockModelTest` 會逐像素比對。
- 現在沒有人用、但留著的舊圖：`block/labyrinth_brass_block(.png、_ctm.png)`、`block/gilded_labyrinth_brick(.png、_ctm.png)`，和六個舊的半磚、樓梯、牆模型。備份在主專案的 `.texture_backups/2026-12-29_common_bronze/`。

## 手繪定稿的貼圖（2026-12-22）

- 11 張作物和 17 張雞的物品圖示還原成 12/9 `b69eb1980` 之前的版本。那次用 `sr2_icons.py --set food / birds` 重畫，蓋掉了原本的圖。
- 清單在 [`hand_painted.txt`](../art_spec_v7/hand_painted.txt)。`sr2_icons.py`、`paint_chickens.py`、`paint_foods.py` 遇到清單上的圖會跳過。
- 合併有動到貼圖的 PR 前跑 `python -I docs/art_spec_v7/hand_painted.py`，它會列出被改過的圖。要改這些圖先問使用者。

## 溫室的金銅（2026-12-25，使用者：「我看溫室的黃金之門要修黃金銅的材質」，圖 112 選甲，偏橘）
- 寬條是溫室自己的方塊：`labyrinth_terrarium_bronze_band` 和 `_round_corner`（`facing` 四向，朝向同天空區的圓角；沒有半磚）。天空區、核心、夢境用的 `labyrinth_sky_copper_band` 沒有動。
- 細條 `labyrinth_copper_trim` 用的五張純色 `labyrinth_copper_flat_deep／dark／mid／light／hi` 換成同一條色階，所以細條和寬條接在一起是同一種金屬。
- 看起來要像金屬條，不要像一塊銅磚：上緣一條亮金橘的光，中間一道凹下去的深紅棕，每 4 格一道接縫，少量銅綠。貼圖跨 8×8 格（`mcslime:position_tiled`）。
- 亮度照 SR2 量過：金屬約是旁邊石頭的八成亮，再暗就像生鏽。
- 腳本 `docs/art_spec_v7/labyrinth/paint_terrarium_bronze.py`，設定卡在檔案開頭；沒選的偏金色階留在裡面（`--look gold`）。舊的五張在 `.texture_backups/2026-12-25_terrarium_bronze/`。
