# 待辦與待確認（OPEN_ITEMS）

2026-12-14 由六份交接筆記彙整。做完一項就刪掉那一行，新的待辦加在對應的段落。

## 等使用者決定
- **#136 銅框外觀**：
  - 銅箍 4 px，比 SR2 的柱箍細，要不要加粗？
  - 銅方塊的斜向高光擺在階梯旁邊有點像木箱。
  - 紋章框的珠串偏花，要不要拉開珠距或縮小？
- **Powderfall 冰丘表面**：現在是同心圓冰階，表面一致。三個方案（A 緩坡蓋雪、B 再加斜切冰岩露頭和冰簷、C 再加深藍裸岩帶）在 `docs/collab/overworld_recheck/powderfall_mound_options.jpg`，等使用者選。會用到共用的雪、冰、石方塊，動手前要先問協調 session。
- **熔岩噴口**：還是 2×2（`lavaPipes()`、`mouthRun(arrival, 14, …)`）。要不要也改成大水管？
- **音效試聽**：#51、#52 已經合了，但使用者還沒聽過。
  - #51：腳步、跳躍和落地、瀑布、岩漿瀑布、滴水、岩漿冒泡。
  - #52：母雞、小雞、作物、影子史萊姆、焦油增生、噴射背包、玩具、磷光史萊姆。
- **ALl5YeG1MZw 查證的待確認項**：
  - 2047–2050 秒的紅棕長板是什麼？目前標「不確定」，建議不要當風車做。
  - 跳台是懸空圓盤，還是粉色板往上爬？
  - 神殿圓頂的直徑：沒入鏡。
  - 塔 B 旁邊的紅色瀑布是岩漿還是紅水？
- **殘留 worktree 和主 checkout 的未提交檔案**：
  - 已合併分支留下的 worktree：brass-frame、entry-*、ember-*、lab-bricks、models-*、capture-*、play-all、l6-* 等。
  - 主 checkout 裡有 8 張作物貼圖顯示 M，另有大量 `??` 檔，都不是 Claude 改的。
  - 要不要清，由使用者決定。

## 沒做完的功能
- **4×4 管口的環**：SR2 7:41:09 的管口有一圈環，大水管還沒有這個模型。
- **Grey Labyrinth Portal 道具**：從 Conservatory 直接傳到天空平台 `PORTAL_LANDING`（−21,80,108）。還沒排。
- **Waterworks 入口洞穴改成大廳（A1）**：原本排在最後，還沒做。
- **雲的光影**：步驟 2（god rays）和步驟 3（raymarch 體積雲）只提過，使用者沒要求。
- **拍照的時鐘開關**：`labyrinth_l1` 的 L6 鏡頭不吃 `MCSLIME_SL_TIME`；要加的話在 L6_SHOTS 路徑讀它。
- **其他玩家的跳躍和落地聲**：沒有實作，只有本人聽得到。

## 沒驗證到
- **泥土類腳步聲**：在遊戲裡沒實際播到。
- **兩個循環音**：`waterfall_loop.ogg`、`lava_fall_loop.ogg` 只量過接縫，沒用耳朵聽。
- **#52 的事件**：只在測試場景裡逐一播過，沒在實際玩法中觸發。
- **Yolky 沒出現**：拍照時熔岩入口走廊、天空 Twin 平台東北兩個 Yolky 點放的 Yolky 兩次都沒出現，原因不確定（#147，`MCSLIME_SHOT_SETS=verify`）。
- **星空 v3 的黃昏**：沒有單獨重拍。

## 可以清的技術債
- 舊的 partner 協作文件和腳本（`GOAL.md`、`PROGRESS.md`、`PROJECT_SPEC_FOR_PARTNER_AI.md`、`PARTNER_*`、`scripts/collab/`、`.githooks/post-commit`）：已經被 CLAUDE.md 取代，之後可以整批刪除。
