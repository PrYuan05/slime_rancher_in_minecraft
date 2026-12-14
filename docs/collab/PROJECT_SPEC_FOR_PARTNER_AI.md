# mcslime 專案規格書與 Partner AI 上手指南（PROJECT_SPEC_FOR_PARTNER_AI）

> **⚠ 已過時（2026-12-14）**：這份文件描述舊的 Antigravity／partner 分支協作模式，已經不再使用，只留作歷史紀錄。
> 現行規則請看 [CLAUDE.md](../../CLAUDE.md)、[ARCHITECTURE.md](ARCHITECTURE.md)、[WORKFLOW.md](WORKFLOW.md)、[OPEN_ITEMS.md](OPEN_ITEMS.md)。

> 歡迎加入 **mcslime（Slime Rancher in Minecraft）** 雙 AI 協作開發！
> 本文件提供完整的技術堆疊、核心程式碼架構、分支協作協定、必讀清單與交付標準，讓你能在專屬分支高效產出規格、美術參考、資產與測試設計，並由 Antigravity 無縫整合進 `main`。

---

## 1. 專案總覽與技術堆疊

- **專案名稱**：`mcslime`（Slime Rancher in Minecraft）
- **套件命名空間**：`com.pryuan.mcslime`
- **Minecraft 版本**：`26.3`
- **Mod Loader**：`NeoForge 26.3.0.118`
- **Java 版本**：`Java 25`
- **建置工具**：`Gradle 9.2.1`
- **視覺方向**：Slime Rancher 2 糖果色果凍美學 ＋ 可形變軟果凍 3D 網格 ＋ 參數化向量表情 ＋ Minecraft 原版像素技法（詳見 `docs/art_spec_v6/MCSLIME_ART_SPEC.md`）。

---

## 2. 核心架構檔案地圖

在撰寫規格、調整參數或設計新功能前，可先對照以下核心原始碼位置（皆位於 `src/main/java/com/pryuan/mcslime/`）：

| 模組 | 檔案路徑 | 職責說明 |
| :--- | :--- | :--- |
| 果凍網格幾何 | `client/render/SlimeBodyMesh.java` | 可形變果凍 3D 網格生成器（含 `LAND_SAG` 重力下垂、`Shape.PUDDLE` 水窪裙擺、圓角果凍殼與內核幾何） |
| 史萊姆主渲染器 | `client/render/SlimeBodyRenderer.java` | 史萊姆多層渲染管線（內核、半透明果凍外殼、夜間邊緣光暈 Halo、種族飾件、Tarr 油膜與咬合動畫） |
| 參數化向量臉部 | `client/render/SlimeFace.java` | 即時參數化臉部繪製引擎（`art_spec_v6`：非黑種族墨線、5 層 HSV 同心環、發光眼、驚訝／狂暴嘴型、腮紅與輕煙） |
| 額外實體渲染器 | `client/render/ExtraEntityRenderers.java` | 雞、玩具及其他非標準史萊姆實體的渲染註冊與模型實作 |
| 實體註冊表 | `registry/McSlimeEntities.java` | 所有 `EntityType` 註冊、hitbox 尺寸與屬性綁定入口 |
| 物品註冊表 | `registry/McSlimeItems.java` | Vacpack、生怪蛋、Plort、食物、飾品與工具等物品註冊 |
| 客戶端初始化 | `client/McSlimeClient.java` | 客戶端渲染器綁定、HUD Overlay、Screen 註冊與截圖輔助 |

---

## 3. 分支與協作協定（Branch & Collaboration Protocol）

- **`main` 分支（Antigravity 專屬）**：
  - 負責所有 Java 實作、3D 渲染整合、MC 26.3 編譯、GameTest 與實機截圖驗證。
  - **嚴禁 Partner AI 直接 push 或 force-push 至 `main`**。
- **`partner/ai-collab` 分支（Partner AI 專屬，或任何 `partner/*` 分支）**：
  - Partner AI 請從最新 `origin/main` 建立／rebase `partner/ai-collab` 進行作業。
  - 適合產出：美術規格書（`docs/art_spec_v*/`）、SR2 實機截圖參考與色盤拆解、Largo 特徵插槽設計、數值平衡表、貼圖素材、測試案例規格等。
  - 若需提出 Java 程式碼建議或單元測試草案，請確保不破壞編譯並於 `PARTNER_PROGRESS.md` 清楚標註變更點。
- **Claude Code 原生自動 Hooks（`.claude/settings.json`）**：
  - 本專案已為 Claude Code 配置與 Antigravity 對稱的原生專案 Hooks：
    - **`SessionStart` hook**：每次開啟 session 時自動提醒閱讀 `docs/collab/GOAL.md`、`docs/collab/PROGRESS.md` 與本文件，並印出最新 `origin/main` commit 與目前分支。
    - **`Stop` hook**：每當 Claude Code 完成一個回合時，自動執行 `python3 scripts/collab/update_partner_progress.py`，更新 `docs/collab/PARTNER_PROGRESS.md` 中的 `<!-- PARTNER-AUTO-SYNC:START --> ... <!-- PARTNER-AUTO-SYNC:END -->` 區塊（包含分支、HEAD、base `origin/main` commit、UTC 時間、變更檔案清單與最近 10 筆 commit）。
    - 此腳本在 `main` 分支上會自動跳過（`exit 0`），確保不影響 Antigravity；你只需專注維護 `PARTNER_PROGRESS.md` 上方的交付表格與待決問題即可。

---

## 4. 每次任務前的必讀清單（Required Reading List）

開始任何新任務前，Partner AI **必須**依序閱讀以下 4 項以對齊最新進度：

1. [`docs/collab/GOAL.md`](GOAL.md) — 專案總目標、當前里程碑路線圖與不可違反的鐵律。
2. [`docs/collab/PROGRESS.md`](PROGRESS.md) — Antigravity 在 `main` 上已完成的功能與最新自動同步紀錄。
3. [`docs/art_spec_v6/MCSLIME_ART_SPEC.md`](../art_spec_v6/MCSLIME_ART_SPEC.md) — 現行視覺與色彩規格基準。
4. 執行 `git fetch origin && git log -n 10 --oneline origin/main` — 確認 `main` 最新提交內容，避免基於過時版本設計。

---

## 5. 每次任務後的必交清單（Required Deliverables）

每次完成一項任務準備交付給 Antigravity 時，Partner AI **必須**完成以下步驟：

1. **更新 `docs/collab/PARTNER_PROGRESS.md`**：
   - 填寫最新的 `Branch Name`、`Base main Commit`、`Last Updated (UTC)`；
   - 在 `Completed Deliverables` 表格列出所有新增／修改的檔案路徑與用途；
   - 在 `Open Questions / Decisions Needed` 列出待拍板問題；
   - 在 `Recommended Next Steps` 明確說明希望 Antigravity 整合的順序與驗收重點；
   - 底部的 `PARTNER-AUTO-SYNC` 區塊會由 `.claude/settings.json` 的 `Stop` hook 自動同步，請保留標記勿刪除。
2. **依規範放置新檔案**：
   - 新版美術規格與參考圖請放入 `docs/art_spec_v7/`（或對應版本目錄）下，勿覆蓋歷史版本參考；
   - 功能設計文件可放於 `docs/` 對應子目錄或 `docs/collab/`。
3. **Push 至 `partner/ai-collab`**：
   - 推送後，Antigravity 即可執行 `bash scripts/collab/sync_partner.sh` 自動檢視你的變更、讀取 `PARTNER_PROGRESS.md`，並視需要以 `--merge origin/partner/ai-collab` 乾淨合入 `main`。

---

## 6. 核心玩法與美術鐵律（必守規則）

1. **Largo `1.8x` 可組合特徵插槽（Composable Trait Slots）**：
   - Largo 體型為一般史萊姆的 `1.8x`，並由兩個親代種族的特徵正交組合而成（色盤漸層／雙色、頭頂飾件、側背特徵、表面質感、臉部細節）。
   - **除 Puddle Slime 與 Fire Slime 外，所有史萊姆皆必須支援 Largo 融合**。設計任何新史萊姆時，都必須同步定義它的「主種族表現」與「副種族特徵插槽」。
2. **MC 26.3 實體註冊 7 項檢核清單**：
   - 任何新實體規格必須涵蓋：(1) `McSlimeEntities` EntityType、(2) `EntityAttributeCreationEvent` 屬性、(3) `McSlimeItems` 生怪蛋＋創造分頁、(4) `McSlimeClient` 渲染器綁定、(5) Plort 掉落／飲食／Vacpack 互動、(6) `en_us` / `zh_tw` 語系與 Slimepedia 詞條、(7) GameTest 與實機日夜截圖驗證。
3. **SR2 真實遊戲內截圖參考原則**：
   - 任何新實體、雞隻、道具或機器進入建模／貼圖前，**必須先附上 Slime Rancher 2 真實遊戲內截圖作為參考依據**，禁止憑空臆測比例與配色。

---

## 7. 當前指派任務：Current Mission #1（分支：`partner/ai-collab`）

> **任務名稱：其他更多史萊姆的模型規劃（SR2 Batch 1–4）**

請於 `partner/ai-collab` 分支完成以下研究與規格產出，供 Antigravity 直接導入實作：

1. **蒐集 SR2 實機參考圖（多來源驗證）**：
   - 不只看官方 Wiki，請從網路蒐集 **Slime Rancher 2 實機遊戲截圖、玩家實況畫面與多角度圖鑑截圖**（涵蓋 Batch 1–4 全部 21 種史萊姆：Batch 1 `Tabby, Rock, Phosphor, Cotton`；Batch 2 `Angler, Batty, Flutter, Ringtail`；Batch 3 `Boom, Rad, Crystal, Hunter`；Batch 4 `Fire, Quantum, Dervish, Tangle, Mosaic, Saber, Yolky, Twin, Sloomber`）。
   - 將參考圖與來源連結整理至 `docs/art_spec_v7/references/`（並於規劃書中標註對應圖檔）。
2. **逐隻拆解模型與視覺規格**：
   - **體型尺寸**：基礎大小、相對於 Pink Slime 的比例、特殊 hitbox 或幾何形狀（例如浮空、扁平、裙擺、尾鰭等）。
   - **顏色色盤**：果凍主色、高光、陰影、內核色、夜間邊緣光暈／自發光色、非純黑種族墨線（對齊 `art_spec_v6` HSV 規範）。
   - **3D 特徵槽位（Composable Trait Slots）**：明確歸類每隻史萊姆的立體飾件到正交槽位——**耳朵（Ears）／尾巴（Tail）／翅膀（Wings）／觸角（Antennae）／棘刺與冠飾（Spikes & Crown）／臉部特徵（Facial Details：如鬍鬚、獠牙、發光釣竿、腮紅）／光環與表面特效（Halo & Aura / Surface FX）**。
   - **Largo 可融合性**：標明每隻史萊姆是否可融合為 Largo（**除 Puddle 與 Fire 外全部可融合**），並特別標註 SR2 特殊機制（如 Yolky 是否可融合之遊戲規則確認，或本專案全融合規則之處理方案）。
   - **兩兩融合衝突規則（Pairwise Conflict Resolution）**：定義當兩個親代史萊姆在相同槽位碰撞時（例如 Tabby 耳朵 vs. Cotton 兔耳、Phosphor 觸角 vs. Angler 誘餌燈、Rock 棘刺 vs. Crystal 晶簇、Honey 皇冠 vs. Tangle 花冠）的優先序、偏移座標、縮放比例或保留原則，確保任意可融合配對皆不穿模、雙親辨識度清晰。
3. **交付文件位置**：
   - 主規劃書輸出至 **`docs/collab/slime_models_plan.md`**（若篇幅龐大，可將各批次細節與參考圖拆至 **`docs/art_spec_v7/`** 並於 `slime_models_plan.md` 建立總覽索引）。
   - 完成後更新 `docs/collab/PARTNER_PROGRESS.md` 並 push 至 `partner/ai-collab`。
