# Partner AI 進度回報單（PARTNER_PROGRESS）

> 本文件由 **Partner AI（Claude Code）** 於其專屬分支（例如 `partner/ai-collab`）上維護與更新。
> 每次回合結束時，`.claude/settings.json` 的 `Stop` hook 會自動執行 `python3 scripts/collab/update_partner_progress.py` 更新最下方的 `PARTNER-AUTO-SYNC` 區塊（請勿手動破壞標記）；交付前請同步更新上方摘要並 push，Antigravity 會執行 `bash scripts/collab/sync_partner.sh` 自動讀取本文件並決定整合順序。
> **請勿在 `main` 分支直接修改本檔。**

---

## 基本資訊（Metadata）

- **Branch Name**：`partner/ai-collab`
- **Base `main` Commit**：`9e0a423`
- **Last Updated (UTC)**：`2026-11-29 07:30 UTC`
- **Current Focus**：`Mission #2 — 牧場機器與工作檯外觀規劃（多格）`；Mission #1 ✅ 第 2 版

---

## 已完成交付物（Completed Deliverables）

| 檔案路徑 | 用途與重點說明 | 狀態 |
| :--- | :--- | :--- |
| `docs/collab/slime_models_plan.md` | 主規劃書：座標與錨點（貼在變形網格上）、11 個正交槽位、色盤推導（以 Pink 校準）、21 種總覽、Largo 融合規則（13 條同槽位規則＋9 條跨槽位規則＋碰撞防護）、Java 資料結構草案、實作順序、測試草案 | Done |
| `docs/art_spec_v7/SPECIES_TABLES.md` | 21 種逐一規格：尺寸／hitbox／懸浮、8 階色盤（含非黑墨線 ink）、特徵件色、自發光色、每個槽位的造型尺寸與錨點、對應參考圖 | Done（腳本產生） |
| `docs/art_spec_v7/slime_specs.json` | 同上的機器可讀版本，可直接轉 Java 常數或 datagen | Done（腳本產生） |
| `docs/art_spec_v7/largo_pair_matrix.md` | 171 組可融合配對逐一列出衝突與解法（Yolky 已排除） | Done（腳本產生） |
| `docs/art_spec_v7/palette_swatches.png` | 21 種色票 | Done（腳本產生） |
| `docs/art_spec_v7/work/build_slime_specs.py` | 上面 4 份的唯一資料來源與產生器 | Done |
| `docs/collab/machines_plan.md` | 機器外觀規劃：19 項（9 項換外觀＋10 項 SR2 補齊），SR2 機器設計語言（米白／深藍／萊姆綠）、Minecraft 像素語法、各機器佔地／互動點／動畫、多格方塊技術架構（控制方塊＋部件方塊、烘焙模型＋BER）、貼圖規則、實作順序 | Done |
| `docs/art_spec_v7/machines/` | `build_machines.py`（外型定義＋等角預覽產生器）、`machines.json`、`previews/`（19 張預覽＋總覽） | Done |
| `docs/art_spec_v7/references/machines/` | SR2 機器參考圖 35 張＋ `SOURCES.txt` | Done |
| `docs/art_spec_v7/TARR_REVISION.md` | Tarr 視覺修正提案：對照原作實機畫面，列出 6 個問題（白色強光、笑嘴被淹沒、身體不夠黑、眼睛太小太高、咬人時黑牙、外形像方塊）及其程式原因與具體參數修改，分 P0／P1／P2 | Done |
| `docs/art_spec_v7/references/tarr/` | Tarr 原作實機截圖 9 張、目前畫面、對照圖、`SOURCES.txt` | Done |
| `docs/art_spec_v7/references/youtube/` | 第 2 輪：7 種的 YouTube 實況縮圖 31 張＋ `SOURCES.txt`（網址、頻道、標題）；據此修正 Ringtail 尾巴、Saber 劍齒／眉丘、Twin 新月分色、Sloomber 鐘形、Yolky 蛋黃與蛋白、Hunter 頭罩 | Done |
| `docs/art_spec_v7/references/` | SR2 圖示 65 張（史萊姆／晶粉／Gordo）、Steam 官方實機截圖 13 張、Angler 實機截圖 7 張、總覽圖 2 張、取色結果、來源索引 `README.md` | Done |

---

## 待決事項與開放問題（Open Questions / Decisions Needed）

- [x] Yolky 不可融合（使用者決定）。**需要 Antigravity 在 `main` 的 `GOAL.md` 鐵律 1 加上 Yolky 例外。**
- [x] Rad、Quantum、Mosaic 照 SR1 造型以 SR2 材質重製。
- [x] 7 種多角度參考已補（YouTube 實況縮圖；伺服器下載影片會被擋，無法逐格截圖）。
- [x] Largo 飾件可以視覺超出 hitbox。
- [ ] 機器規劃：10 台規劃中的機器要不要全部做功能，還是先換現有 9 台的外觀？
- [ ] 地塊尺寸 5×5 還是 7×7？
- [ ] 圍欄框要不要真的擋住史萊姆（目前規劃成純視覺）？


---

## 建議 Antigravity 下一步整合動作（Recommended Next Steps）

0. **機器外觀**：依 `docs/collab/machines_plan.md` §6 順序，先做多格框架與精煉爐。
1. **優先**：依 `docs/art_spec_v7/TARR_REVISION.md` 的 P0 修正 Tarr（拿掉白色強光、放大笑嘴、身體壓黑、彩虹改細筆觸），再做 P1 咬人動作。
1. 先實作 `TraitSlot`／`TraitPart`／`SpeciesLook`／`LargoComposer` 與錨點系統（規劃書 §2.2、§6.1），用現有 Pink × Honey 的 GameTest 驗證 Honey 蜂巢冠走新系統。
2. 依 Batch 1 → 4 順序實作（規劃書 §6.2），每種從 `slime_specs.json` 取色盤與尺寸，並完成鐵律 2 的 7 項檢核。
3. 加入規劃書 §6.3 的測試：融合對稱性、207 組配對碰撞防護「隱藏」次數為 0、Puddle／Fire／Yolky 不融合。
4. 每批完成後在 MC 26.3 實機截日／夜圖，對照 `docs/art_spec_v7/references/contact_sheet_slimes.png`。

---

## 自動同步遙測（Partner Auto-Sync Telemetry）

<!-- PARTNER-AUTO-SYNC:START -->
- **Last Partner Auto-Sync (UTC)**: `2026-11-29 07:26:25 UTC`
- **Partner Branch**: `partner/ai-collab`
- **HEAD Commit**: `f243737` (`f243737df082fc2bb31572988e4c34d9e8b2b451`)
- **Base `origin/main` Commit**: `9e0a423` (merge-base with `origin/main`)

### Files Changed Relative to `origin/main` (`git diff --name-status`)
```text
A	docs/art_spec_v7/SPECIES_TABLES.md
A	docs/art_spec_v7/TARR_REVISION.md
A	docs/art_spec_v7/largo_pair_matrix.md
A	docs/art_spec_v7/palette_swatches.png
A	docs/art_spec_v7/references/README.md
A	docs/art_spec_v7/references/contact_sheet_ingame.png
A	docs/art_spec_v7/references/contact_sheet_slimes.png
A	docs/art_spec_v7/references/icons/angler_gordo_sr2.png
A	docs/art_spec_v7/references/icons/angler_plort_sr2.png
A	docs/art_spec_v7/references/icons/angler_slime_sr2.png
A	docs/art_spec_v7/references/icons/batty_gordo_sr2.png
A	docs/art_spec_v7/references/icons/batty_plort_sr2.png
A	docs/art_spec_v7/references/icons/batty_slime_sr2.png
A	docs/art_spec_v7/references/icons/boom_gordo_sr2.png
A	docs/art_spec_v7/references/icons/boom_plort_sr2.png
A	docs/art_spec_v7/references/icons/boom_slime_sr2.png
A	docs/art_spec_v7/references/icons/cotton_gordo_sr2.png
A	docs/art_spec_v7/references/icons/cotton_plort_sr2.png
A	docs/art_spec_v7/references/icons/cotton_slime_sr2.png
A	docs/art_spec_v7/references/icons/crystal_gordo_sr2.png
A	docs/art_spec_v7/references/icons/crystal_plort_sr2.png
A	docs/art_spec_v7/references/icons/crystal_slime_sr2.png
A	docs/art_spec_v7/references/icons/dervish_gordo_sr2.png
A	docs/art_spec_v7/references/icons/dervish_plort_sr2.png
A	docs/art_spec_v7/references/icons/dervish_slime_sr2.png
A	docs/art_spec_v7/references/icons/fire_plort_sr2.png
A	docs/art_spec_v7/references/icons/fire_slime_sr2.png
A	docs/art_spec_v7/references/icons/flutter_gordo_sr2.png
A	docs/art_spec_v7/references/icons/flutter_plort_sr2.png
A	docs/art_spec_v7/references/icons/flutter_slime_sr2.png
A	docs/art_spec_v7/references/icons/hunter_gordo_sr2.png
A	docs/art_spec_v7/references/icons/hunter_plort_sr2.png
A	docs/art_spec_v7/references/icons/hunter_slime_sr2.png
A	docs/art_spec_v7/references/icons/mosaic_gordo_sr1.png
A	docs/art_spec_v7/references/icons/mosaic_plort_sr1.png
A	docs/art_spec_v7/references/icons/mosaic_slime_sr1.png
A	docs/art_spec_v7/references/icons/phosphor_gordo_sr2.png
A	docs/art_spec_v7/references/icons/phosphor_plort_sr2.png
A	docs/art_spec_v7/references/icons/phosphor_slime_sr2.png
A	docs/art_spec_v7/references/icons/pink_gordo_sr2.png
A	docs/art_spec_v7/references/icons/pink_plort_sr2.png
A	docs/art_spec_v7/references/icons/pink_slime_sr2.png
A	docs/art_spec_v7/references/icons/quantum_gordo_sr1.png
A	docs/art_spec_v7/references/icons/quantum_plort_sr1.png
A	docs/art_spec_v7/references/icons/quantum_slime_sr1.png
A	docs/art_spec_v7/references/icons/rad_gordo_sr1.png
A	docs/art_spec_v7/references/icons/rad_plort_sr1.png
A	docs/art_spec_v7/references/icons/rad_slime_sr1.png
A	docs/art_spec_v7/references/icons/ringtail_gordo_sr2.png
A	docs/art_spec_v7/references/icons/ringtail_plort_sr2.png
A	docs/art_spec_v7/references/icons/ringtail_slime_sr2.png
A	docs/art_spec_v7/references/icons/rock_gordo_sr2.png
A	docs/art_spec_v7/references/icons/rock_plort_sr2.png
A	docs/art_spec_v7/references/icons/rock_slime_sr2.png
A	docs/art_spec_v7/references/icons/saber_gordo_sr2.png
A	docs/art_spec_v7/references/icons/saber_plort_sr2.png
A	docs/art_spec_v7/references/icons/saber_sketch_sr1.png
A	docs/art_spec_v7/references/icons/saber_slime_sr2.png
A	docs/art_spec_v7/references/icons/sloomber_gordo_sr2.png
A	docs/art_spec_v7/references/icons/sloomber_plort_sr2.png
A	docs/art_spec_v7/references/icons/sloomber_slime_sr2.png
A	docs/art_spec_v7/references/icons/tabby_gordo_sr2.png
A	docs/art_spec_v7/references/icons/tabby_plort_sr2.png
A	docs/art_spec_v7/references/icons/tabby_slime_sr2.png
A	docs/art_spec_v7/references/icons/tangle_gordo_sr2.png
A	docs/art_spec_v7/references/icons/tangle_plort_sr2.png
A	docs/art_spec_v7/references/icons/tangle_slime_sr2.png
A	docs/art_spec_v7/references/icons/twin_gordo_sr2.png
A	docs/art_spec_v7/references/icons/twin_plort_sr2.png
A	docs/art_spec_v7/references/icons/twin_slime_sr2.png
A	docs/art_spec_v7/references/icons/yolky_plort_sr2.png
A	docs/art_spec_v7/references/icons/yolky_slime_sr2.png
A	docs/art_spec_v7/references/ingame/AnglerEating1.png
A	docs/art_spec_v7/references/ingame/AnglerEating2.png
A	docs/art_spec_v7/references/ingame/AnglerSparkle.png
A	docs/art_spec_v7/references/ingame/AnglerStunned.png
A	docs/art_spec_v7/references/ingame/FeralAngler.png
A	docs/art_spec_v7/references/ingame/HappyAnglerSlime.png
A	docs/art_spec_v7/references/ingame/WildAnglers.png
A	docs/art_spec_v7/references/palette_samples.txt
A	docs/art_spec_v7/references/steam/sr2_steam_01.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_02.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_03.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_04.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_05.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_06.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_07.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_08.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_09.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_10.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_11.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_12.jpg
A	docs/art_spec_v7/references/steam/sr2_steam_13.jpg
A	docs/art_spec_v7/references/tarr/SOURCES.txt
A	docs/art_spec_v7/references/tarr/compare_current_vs_original.jpg
A	docs/art_spec_v7/references/tarr/mcslime_current_tarr.png
A	docs/art_spec_v7/references/tarr/tarr_7XtF0iNiwOw.jpg
A	docs/art_spec_v7/references/tarr/tarr_B45MIp7Dnxc.jpg
A	docs/art_spec_v7/references/tarr/tarr_D5xqW5sk4hI.jpg
A	docs/art_spec_v7/references/tarr/tarr_FEthq7zJR4E.jpg
A	docs/art_spec_v7/references/tarr/tarr_IbQr82LPFq8.jpg
A	docs/art_spec_v7/references/tarr/tarr_ImjccBAAmV8.jpg
A	docs/art_spec_v7/references/tarr/tarr_M8_dFwijINY.jpg
A	docs/art_spec_v7/references/tarr/tarr_OxTmIZMx9E0.jpg
A	docs/art_spec_v7/references/tarr/tarr_TxMQOaFCuqY.jpg
A	docs/art_spec_v7/references/tarr/tarr_icon_sr1.png
A	docs/art_spec_v7/references/youtube/SOURCES.txt
A	docs/art_spec_v7/references/youtube/hunter_7U-MQIHgT5E.jpg
A	docs/art_spec_v7/references/youtube/hunter_LG7begUB9Zc.jpg
A	docs/art_spec_v7/references/youtube/hunter_PG7ZEaSLKKI.jpg
A	docs/art_spec_v7/references/youtube/hunter_i1d99_x40nA.jpg
A	docs/art_spec_v7/references/youtube/hunter_vQ1R8jD2z94.jpg
A	docs/art_spec_v7/references/youtube/hunter_zEpGFBpc8os.jpg
A	docs/art_spec_v7/references/youtube/ringtail_8PO9nCrpzOY.jpg
A	docs/art_spec_v7/references/youtube/ringtail_CtvFroyB0GE.jpg
A	docs/art_spec_v7/references/youtube/ringtail_Y1E8MzFJx6k.jpg
A	docs/art_spec_v7/references/youtube/ringtail_eekNd-TvUEY.jpg
A	docs/art_spec_v7/references/youtube/ringtail_qwG9If2HenA.jpg
A	docs/art_spec_v7/references/youtube/ringtail_rHj-enyAU1k.jpg
A	docs/art_spec_v7/references/youtube/saber_tTuGuDD7Ta8.jpg
A	docs/art_spec_v7/references/youtube/saber_yevHIZWwBL0.jpg
A	docs/art_spec_v7/references/youtube/sloomber_6aLiwRAJRa8.jpg
A	docs/art_spec_v7/references/youtube/sloomber_RzcZ3pWjVnw.jpg
A	docs/art_spec_v7/references/youtube/sloomber_T7GHqmXT9Vg.jpg
A	docs/art_spec_v7/references/youtube/sloomber_VBSTS6yFiuA.jpg
A	docs/art_spec_v7/references/youtube/sloomber_dYgyOjZSFjc.jpg
A	docs/art_spec_v7/references/youtube/sloomber_evcJbHD397A.jpg
A	docs/art_spec_v7/references/youtube/tangle_7ld5jpV9azc.jpg
A	docs/art_spec_v7/references/youtube/tangle_G_D0GkBS2yw.jpg
A	docs/art_spec_v7/references/youtube/tangle_IqHzXPCKKHI.jpg
A	docs/art_spec_v7/references/youtube/tangle_pjpV8b1TbtE.jpg
A	docs/art_spec_v7/references/youtube/twin_WYNMekGNwGI.jpg
A	docs/art_spec_v7/references/youtube/twin_sNGHsa9tA98.jpg
A	docs/art_spec_v7/references/youtube/yolky_2BuvC4Jl47g.jpg
A	docs/art_spec_v7/references/youtube/yolky_KTF6gDR0SiQ.jpg
A	docs/art_spec_v7/references/youtube/yolky_o21iNNxiUjc.jpg
A	docs/art_spec_v7/references/youtube/yolky_po3N6ef4kTA.jpg
A	docs/art_spec_v7/references/youtube/yolky_rpBA8xMO8lk.jpg
A	docs/art_spec_v7/slime_specs.json
A	docs/art_spec_v7/work/build_slime_specs.py
M	docs/collab/PARTNER_PROGRESS.md
A	docs/collab/slime_models_plan.md
```

### Uncommitted Working Tree Status (`git status --short`)
```text
M docs/collab/PARTNER_PROGRESS.md
?? docs/art_spec_v7/machines/
?? docs/art_spec_v7/references/machines/
?? docs/collab/machines_plan.md
```

### Recent Commits on Partner Branch (`git log -n 10`)
- `f243737` (2026-11-29) docs(art_spec_v7): Tarr visual revision proposal with original references — Claude
- `910a7f7` (2026-11-29) docs(art_spec_v7): apply user decisions, add YouTube multi-angle refs — Claude
- `21b8cf0` (2026-11-29) docs(collab): refresh partner auto-sync telemetry — Claude
- `07b247e` (2026-11-29) docs(art_spec_v7): SR2 Batch 1-4 slime model plan, references, Largo fusion rules — Claude
- `9e0a423` (2026-11-29) feat(slime): Stage 1-3.3 deformable jelly slimes (Pink, Honey, Puddle, 1.8x Tarr with glowing rainbow bite maw) & art_spec_v6 feral faces — PrYuan05
- `43e0136` (2026-11-29) chore(collab): add multi-AI collab docs, git/Claude Code hooks, and partner sync scripts — PrYuan05
- `42ee294` (2026-11-29) docs: art spec v6 handoff package (SR2 jelly slimes, vector faces, gravity-sag body) — PrYuan05
- `a7dd88d` (2026-11-28) art(textures): v3 SR2-authentic overhaul (candy palette, chunky vacpack, slime/chicken eggs, functional ranch machines, bright jelly slimes) — PrYuan05
- `3f327e8` (2026-11-28) art(textures): overhaul all 71 mcslime textures to Jappa Vanilla+ style & add translucent face/chicken 3D layers — PrYuan05
- `e8f38f5` (2026-11-28) feat(mcslime): implement & verify Phase 1 Slime Rancher mod for Minecraft 26.3 NeoForge — PrYuan05
<!-- PARTNER-AUTO-SYNC:END -->
