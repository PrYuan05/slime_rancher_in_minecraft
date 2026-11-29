# Partner AI 進度回報單（PARTNER_PROGRESS）

> 本文件由 **Partner AI（Claude Code）** 於其專屬分支（例如 `partner/ai-collab`）上維護與更新。
> 每次回合結束時，`.claude/settings.json` 的 `Stop` hook 會自動執行 `python3 scripts/collab/update_partner_progress.py` 更新最下方的 `PARTNER-AUTO-SYNC` 區塊（請勿手動破壞標記）；交付前請同步更新上方摘要並 push，Antigravity 會執行 `bash scripts/collab/sync_partner.sh` 自動讀取本文件並決定整合順序。
> **請勿在 `main` 分支直接修改本檔。**

---

## 基本資訊（Metadata）

- **Branch Name**：`partner/ai-collab`
- **Base `main` Commit**：`9e0a423`
- **Last Updated (UTC)**：`2026-11-29 07:00 UTC`
- **Current Focus**：`Mission #1 — 其他更多史萊姆的模型規劃（SR2 Batch 1–4）` ✅ 第一版交付

---

## 已完成交付物（Completed Deliverables）

| 檔案路徑 | 用途與重點說明 | 狀態 |
| :--- | :--- | :--- |
| `docs/collab/slime_models_plan.md` | 主規劃書：座標與錨點（貼在變形網格上）、11 個正交槽位、色盤推導（以 Pink 校準）、21 種總覽、Largo 融合規則（13 條同槽位規則＋9 條跨槽位規則＋碰撞防護）、Java 資料結構草案、實作順序、測試草案 | Done |
| `docs/art_spec_v7/SPECIES_TABLES.md` | 21 種逐一規格：尺寸／hitbox／懸浮、8 階色盤（含非黑墨線 ink）、特徵件色、自發光色、每個槽位的造型尺寸與錨點、對應參考圖 | Done（腳本產生） |
| `docs/art_spec_v7/slime_specs.json` | 同上的機器可讀版本，可直接轉 Java 常數或 datagen | Done（腳本產生） |
| `docs/art_spec_v7/largo_pair_matrix.md` | 190 組可融合配對逐一列出衝突與解法 | Done（腳本產生） |
| `docs/art_spec_v7/palette_swatches.png` | 21 種色票 | Done（腳本產生） |
| `docs/art_spec_v7/work/build_slime_specs.py` | 上面 4 份的唯一資料來源與產生器 | Done |
| `docs/art_spec_v7/references/` | SR2 圖示 65 張（史萊姆／晶粉／Gordo）、Steam 官方實機截圖 13 張、Angler 實機截圖 7 張、總覽圖 2 張、取色結果、來源索引 `README.md` | Done |

---

## 待決事項與開放問題（Open Questions / Decisions Needed）

- [ ] **Yolky 是否可融合**：SR2 原作不進食、不會變 Largo；規劃照鐵律 1 設為「別種吃 Yolky 晶粉可以融合」。請確認或在鐵律 1 加例外。
- [ ] **Rad、Quantum、Mosaic 不在 SR2**（只在 SR1）：目前照 SR1 造型以 SR2 材質重製。保留，還是換成 SR2 的其他種族（Hyper、Shadow 等）？
- [ ] **7 種缺多角度實機圖**（Hunter、Saber、Sloomber、Twin、Yolky、Tangle、Ringtail）：側面和背面比例是推估的。請使用者提供遊戲內 3/4 視角截圖，或指派 Partner AI 下一輪從實況影片截幀。
- [ ] **Ringtail Largo 尾巴超出 hitbox 上限**（1.5 格）：目前只做視覺、不碰撞；要不要 Largo 時尾巴 ×0.8？

---

## 建議 Antigravity 下一步整合動作（Recommended Next Steps）

1. 先實作 `TraitSlot`／`TraitPart`／`SpeciesLook`／`LargoComposer` 與錨點系統（規劃書 §2.2、§6.1），用現有 Pink × Honey 的 GameTest 驗證 Honey 蜂巢冠走新系統。
2. 依 Batch 1 → 4 順序實作（規劃書 §6.2），每種從 `slime_specs.json` 取色盤與尺寸，並完成鐵律 2 的 7 項檢核。
3. 加入規劃書 §6.3 的測試：融合對稱性、228 組配對碰撞防護「隱藏」次數為 0、Puddle／Fire 不融合。
4. 每批完成後在 MC 26.3 實機截日／夜圖，對照 `docs/art_spec_v7/references/contact_sheet_slimes.png`。

---

## 自動同步遙測（Partner Auto-Sync Telemetry）

<!-- PARTNER-AUTO-SYNC:START -->
- **Last Partner Auto-Sync (UTC)**: `2026-11-29 06:53:58 UTC`
- **Partner Branch**: `partner/ai-collab`
- **HEAD Commit**: `9e0a423` (`9e0a4234e9eba473696f748a9f75569356f3c5aa`)
- **Base `origin/main` Commit**: `9e0a423` (merge-base with `origin/main`)

### Files Changed Relative to `origin/main` (`git diff --name-status`)
```text
(no committed file differences vs base)
```

### Uncommitted Working Tree Status (`git status --short`)
```text
M docs/collab/PARTNER_PROGRESS.md
?? docs/art_spec_v7/
?? docs/collab/slime_models_plan.md
```

### Recent Commits on Partner Branch (`git log -n 10`)
- `9e0a423` (2026-11-29) feat(slime): Stage 1-3.3 deformable jelly slimes (Pink, Honey, Puddle, 1.8x Tarr with glowing rainbow bite maw) & art_spec_v6 feral faces — PrYuan05
- `43e0136` (2026-11-29) chore(collab): add multi-AI collab docs, git/Claude Code hooks, and partner sync scripts — PrYuan05
- `42ee294` (2026-11-29) docs: art spec v6 handoff package (SR2 jelly slimes, vector faces, gravity-sag body) — PrYuan05
- `a7dd88d` (2026-11-28) art(textures): v3 SR2-authentic overhaul (candy palette, chunky vacpack, slime/chicken eggs, functional ranch machines, bright jelly slimes) — PrYuan05
- `3f327e8` (2026-11-28) art(textures): overhaul all 71 mcslime textures to Jappa Vanilla+ style & add translucent face/chicken 3D layers — PrYuan05
- `e8f38f5` (2026-11-28) feat(mcslime): implement & verify Phase 1 Slime Rancher mod for Minecraft 26.3 NeoForge — PrYuan05
<!-- PARTNER-AUTO-SYNC:END -->
