# mcslime 專案目標與協作鐵律（GOAL）

> **⚠ 已過時（2026-12-14）**：這份文件描述舊的 Antigravity／partner 分支協作模式，已經不再使用，只留作歷史紀錄。
> 現行規則請看 [CLAUDE.md](../../CLAUDE.md)、[ARCHITECTURE.md](ARCHITECTURE.md)、[WORKFLOW.md](WORKFLOW.md)、[OPEN_ITEMS.md](OPEN_ITEMS.md)。

> 本文件為雙 AI 協作的最高準則。任何新功能、美術規格、模型或測試開始前，雙方皆須先確認本文件。

---

## 1. 專案總目標

在 **Minecraft 26.3（NeoForge 26.3.0.118 / Java 25 / Gradle 9.2.1）** 中重現 *Slime Rancher 2* 的史萊姆牧場核心體驗，視覺風格鎖定：
- **Slime Rancher 2** 的糖果色盤、圓潤果凍質感、辨識度極高的種族特徵與參數化向量表情；
- **可形變軟果凍網格（Deformable Jelly Mesh）** 與立體物理下垂／彈跳表現；
- **Minecraft 原版像素技法**（16 px / 64 px 像素格、左上前光源、選擇性外框、高對比可讀性）。

---

## 2. 分支所有權（Branch Ownership）

| 分支 | 負責人 | 職責範圍 | 權限規則 |
| :--- | :--- | :--- | :--- |
| `main` | **Antigravity** | Java 實作、3D 渲染管線（`SlimeBodyMesh` / `SlimeBodyRenderer` / `SlimeFace`）、MC 26.3 編譯、GameTest 與實機截圖驗證 | 僅由 Antigravity 提交與合併；Partner AI **嚴禁**直接 push 至 `main` |
| `partner/*`（建議 `partner/ai-collab`） | **Partner AI** | 美術規格書（`docs/art_spec_v*/`）、SR2 實機參考圖蒐集與拆解、造型／配色／數值設計、貼圖資產、單元測試草案與規格審查 | Partner AI 在專屬分支提交並 push，並同步更新 `docs/collab/PARTNER_PROGRESS.md` |

**對稱自動同步機制（Symmetric Hooks）**：
- **Antigravity（`main`）**：每次在 `main` 提交後，`.githooks/post-commit` 會自動執行 `python3 scripts/collab/update_collab_docs.py` 更新 `docs/collab/PROGRESS.md` 的 `AUTO-SYNC` 區塊；開啟新里程碑前執行 `bash scripts/collab/sync_partner.sh` 拉取 `origin/partner/*` 與 `origin/claude/*` 分支並審閱 `PARTNER_PROGRESS.md`。
- **Partner AI / Claude Code（`partner/*`）**：專案內建 `.claude/settings.json` 原生 Hooks：
  - `SessionStart` hook：開啟對話時自動提醒閱讀 `GOAL.md`、`PROGRESS.md`、`PROJECT_SPEC_FOR_PARTNER_AI.md` 並顯示最新 `origin/main` commit。
  - `Stop` hook：每回合結束時自動執行 `python3 scripts/collab/update_partner_progress.py`，更新 `docs/collab/PARTNER_PROGRESS.md` 的 `PARTNER-AUTO-SYNC` 區塊（在 `main` 分支時會自動跳過，不影響 Antigravity）。

---

## 3. 當前里程碑路線圖（Active Roadmap）

目前已完成 **Stage 1 ~ Stage 3.3**（Pink、向量臉部 v6、Honey v2、Puddle v2、The Tarr）。接下來依序推進：

1. **Stage 3.4 — Largo 可組合融合引擎（目前 `main` 主線）**
   - 支援 `1.8x` 體型縮放與可組合特徵插槽（Composable Trait Slots）：底色／漸層雙色混合、外殼特徵件（如皇冠、耳朵、尾刺、花紋）可正交疊加不互撞。
   - 嚴格遵守「除 Puddle 與 Fire 之外，所有史萊姆皆可互相融合為 Largo」。
2. **Stage 3.5 — Radiant（閃耀變異）與 Gordo（巨型史萊姆）**
   - Radiant 視覺特效（高飽和光暈／閃爍粒子）與洗牌袋生成機制（`RadiantShuffleBag` / `RadiantSavedData`）。
   - Gordo 巨型固定實體、餵食膨脹與爆裂獎勵。
3. **Stage 4 — Chickens（SR2 牧場雞隻系統）**
   - 依原版雞骨架搭配高辨識度貼圖變種（Hen Hen、Roostro、Stony Hen、Briar Hen 等）與繁殖生態。
4. **Stage 5 — Items & Machines（道具與牧場機具）**
   - Vacpack 吸吐手感與立體視覺強化、Plort Market、Refinery、Ranch Zoning Tool、Treasure Pod、Slimepedia UI 打磨。
5. **Future — SR2 Slimes Batch 1–4（擴充史萊姆批次）**
   - Batch 1：Tabby、Rock、Phosphor、Cotton
   - Batch 2：Angler、Batty、Flutter、Ringtail
   - Batch 3：Boom、Rad、Crystal、Hunter
   - Batch 4：Fire、Quantum、Dervish、Tangle、Mosaic、Saber、Yolky、Twin、Sloomber

### Partner AI（Claude Code）Current Mission #1（分支：`partner/ai-collab`）

- **任務主題**：「**其他更多史萊姆的模型規劃（SR2 Batch 1–4）**」
- **執行要求**：
  1. 先從網路蒐集 **Slime Rancher 2 實機參考圖**（不只限官方 Wiki，須涵蓋實機遊戲畫面、截圖或多角度參考），並將參考圖與來源整理歸檔。
  2. 逐一查明並結構化整理 Batch 1–4 每隻史萊姆的：
     - **體型尺寸**（一般／特殊 hitbox、長寬高比例、特殊形狀如液態／飛行等）；
     - **顏色色盤**（主色、高光、陰影、內核色、夜間光暈／自發光色、非純黑種族墨線色）；
     - **3D 特徵槽位**（耳朵／尾巴／翅膀／觸角／棘刺／臉部特徵／光環／外殼紋理）；
     - **是否可融合為 Largo**（嚴格遵守：除水窪 Puddle 與熔岩 Fire 外全部可融合）；
     - **兩兩融合衝突規則**（當兩種史萊姆共用同一槽位如「耳朵 vs. 觸角」「頭頂皇冠 vs. 岩石尖刺」時的疊加、縮放或退讓規則）。
  3. 將完整規劃書與可實作規格輸出至 `docs/collab/slime_models_plan.md`（參考圖與細部規格可視需要同步置於 `docs/art_spec_v7/`），供 Antigravity 直接導入實作！

---

## 4. 不可違反的鐵律（Ironclad Rules）

### 鐵律 1：Largo 融合禁令與全融合覆蓋
- **Puddle Slime、Fire Slime 與 Yolky Slime 絕對不可形成 Largo**（也不會被其他史萊姆吃下 Plort 變成 Largo）。
- **除此之外的所有史萊姆（含未來 Batch 1–4）皆必須可與其他任意可融合史萊姆組成 Largo**；因此每種史萊姆在設計階段就必須明確定義其 Largo 貢獻槽位（身體色盤、額頭／頭頂飾件、側面／背部特徵件、表面特效、臉部修飾），避免硬編碼特定配對。

### 鐵律 2：MC 26.3 實體註冊 7 項檢核清單
凡新增任何實體（史萊姆、雞、玩具或特殊生物），在合併或宣稱完成前必須全數通過以下 7 項：
1. **EntityType 註冊**：於 `McSlimeEntities.java` 完成 `DeferredHolder<EntityType<?>, ...>` 註冊，尺寸（hitbox）與追蹤距離合理。
2. **屬性綁定**：於 `EntityAttributeCreationEvent` 綁定 `AttributeSupplier`（生命、移速等），缺一會導致生成直接崩潰。
3. **生怪蛋與創造分頁**：於 `McSlimeItems.java` 註冊 Spawn Egg，並加入 `McSlimeCreativeTabs.java` 對應分頁。
4. **客戶端渲染器綁定**：於 `McSlimeClient.java`（及 `ExtraEntityRenderers.java` / `SlimeBodyRenderer.java`）註冊 `EntityRenderer`，避免 `NullPointerException`。
5. **掉落物與互動邏輯**：Plort 掉落、飲食偏好（`SlimeDiet` / `SlimeFoodRegistry`）、Vacpack 吸取／發射規則完整接入。
6. **多語系鍵值**：補齊 `en_us.json` 與 `zh_tw.json` 的實體名稱、生怪蛋與圖鑑（`SlimepediaEntryCatalog`）詞條。
7. **自動化測試與實機視覺驗證**：通過 `./gradlew test` / `McSlimeGameTests`，並於 MC 26.3 實機截圖確認日／夜間光影、表情與碰撞箱無誤。

### 鐵律 3：先看 SR2 真實遊戲截圖，再建模與繪製
- 在設計任何史萊姆、雞、道具或機器的 3D 結構與貼圖前，**必須先取得並檢視 Slime Rancher 2 真實遊戲內截圖參考**（放於 `docs/art_spec_v*/references/`），明確拆解其剪影比例、色盤 HSV、表面材質與標誌性特徵。
- 禁止僅憑記憶或泛用卡通風格腦補造型，確保每一隻實體在 Minecraft 內一眼就能認出是 SR2 原作角色。
