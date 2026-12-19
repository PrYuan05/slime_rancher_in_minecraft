# Sloomber Slime（瞌睡史萊姆）SR2 對照改善建議

- **建立日期**：2026-12-19
- **對照基準**：`origin/main` @ `e59381133`（PR `#208`）
- **交辦對象**：Claude（slime 外觀／行為相關 session）
- **核心參考檔**：
  - 疊圖量測：`docs/collab/slime_look/review/review_sloomber.jpg`
  - SR2 圖示與實機參考：`docs/art_spec_v7/references/icons/sloomber_slime_sr2.png`、`docs/art_spec_v7/references/batch4/sloomber/front/yt_SIVQZvaX1fg_maxresdefault.jpg`
  - 既有雲朵／Gordo 截圖：`docs/art_spec_v7/review/sloomber_cloud_puffs.png`、`docs/art_spec_v7/review/gordo_sloomber_twin.png`
  - Wiki 條目：`docs/reference/slime_rancher_wiki/Slimes/sloomber_slime/info.md`

---

## 問題總覽（按優先級）

| 優先級 | 項目 | 目前問題（實測數據） | 建議目標 |
|---|---|---|---|
| **P0** | 身體比例 | 小史萊姆與 Largo 使用 `Shape.SLOOMBER` 高鐘形，面積為 SR2 的 **1.25×–1.52×**，頭頂兩側明顯偏窄高 | 對齊 SR2 `slime_default.glb`（`12.8×12.8×12.8`），比照 Gordo 統一改回 `Shape.STANDARD` |
| **P0** | 雲朵裙（Cloud Skirt） | 2 層 × 12 顆＝24 顆獨立漂浮橢球（外層 `ring = rad * 1.32`），黃色溢出：正 **左+7.3 / 右+5.7**、側 **下+4.0**、背 **+11.5**、俯視 **+9.2**；且多球 `entityTranslucent` 交疊易閃爍 | 收斂貼齊 SR2 `SR2_sloomber_cloud_LOD0.glb`（`17.3×8.0×17.8`、頂端離地 `7.9`）的連體蓬鬆雲環，壓低紫色暗面 |
| **P1** | 身體配色與邊框光 | `Style.SLOOMBER` 主色 `0xFAEEFF` 接近死白，少了 SR2 指標性的粉紫核心與天空藍邊緣光 | 恢復柔和粉桃薰衣草核心（約 `#E89CFF`）＋柔和天藍／矢車菊藍邊緣（約 `#7DB4FF`） |
| **P1** | 瞌睡表情與星芒 | 醒著時多為圓眼大張嘴，與 Pink 史萊姆過像；星芒霧氣易遮臉 | 提高醒著時微瞇眼／哈欠權重；星芒改為 3–4 顆乾淨白色四角星（`✦`）在雲環邊緩慢明滅 |
| **P2** | 睡眠光環（Sleep Aura） | `sloomberDreamCalm` 固定每 `80 tick` 強制睡著半徑 5 格內所有史萊姆 `200–300 tick`，未與 `agitation` 連動、無醒後冷卻，圍欄易永久連鎖睡死 | 依 SR2 Wiki：平靜時拉長吐雲間隔、躁動／飢餓時加速，並加短暫睡眠抗性 cooldown；補查 `stuffed_sheep` 玩具效果 |

---

## 詳細修改說明

### 1. 身體比例改回圓潤穹頂（P0）
- **檔案**：`src/main/java/com/pryuan/mcslime/client/render/SlimeBodyMesh.java`
- **現況**：`Shape.SLOOMBER` 將上半身壓窄拉高（`s = 1.08f - 0.18f * smoothstep(0.28f, 0.95f, h)`、`y *= 1.02`）。
- **佐證**：SR2 官方使用 **`slime_default.glb`**（寬圓標準史萊姆）；Gordo 已於 `ExtraEntityRenderers.java:139` 註解並改回 `Shape.STANDARD`，僅小史萊姆與 Largo 仍是高鐘形。
- **做法**：
  - 將 `Style.SLOOMBER` 改回 `Shape.STANDARD`（或同步移除高鐘形拉伸，保留略軟的重力下垂 `sag`）。
  - 重新確認 `Pink×Sloomber` 與 `Sloomber×Pink` 兩種 Largo 的身體與雲環比例。

### 2. 雲朵裙（Cloud Skirt）大幅收斂＋防閃爍（P0）
- **檔案**：`src/main/java/com/pryuan/mcslime/client/render/SlimeTraitMeshes.java`（`emitSloomberCloudSkirt`、`emitSmoothPuff`）
- **現況**：
  - `N = 12`、`layer = 0..1` 共 24 顆獨立橢球，外層半徑拉到 `rad * 1.32f`，加上 `bob` 浮動造成視覺散開、像紫色肥皂泡／觸手。
  - `SLOOM_LAV` / `SLOOM_CLOUD` 混合後在側面與接縫處偏深紫、壓暗身體下半部。
  - 24 顆半透明橢球重疊使用 `RenderTypes.entityTranslucent(SLOOMBER_CLOUD_TEX)`，容易引發透明排序／Z-fighting 閃爍。
- **SR2 實測參考**（`review_sloomber.jpg`）：
  - `SR2_sloomber_cloud_LOD0.glb`：`寬 17.3 × 高 8.0 × 長 17.8` texel，`頂端離地 7.9` texel。
  - 造型是**緊實連續的一圈雲墊（類似甜甜圈狀蓬鬆雲環）**，包住下半身，上緣奶白粉紫、下緣淡藍紫（Periwinkle）。
  - （註：專案內 `docs/art_spec_v7/review/gordo_sloomber_twin.png` 的 Gordo 雲環已經非常接近這種連貫感，可作為風格基準。）
- **做法**：
  - 將外層散開的 24 顆球改為**緊貼身體下半部的單圈連續波浪雲環**（例如 8–10 顆緊密貼合、半徑收斂至 `1.0×` 左右以符合 `17.3×17.8` 邊界，頂端控制在 `y ≤ 8`），或直接建構**單層連體 lobed ring 網格**。
  - 調淡雲朵暗部紫色，往 **奶白 → 淡粉紫 → 淡藍紫** 靠攏，避免與身體交界發黑。
  - 完成後請跑 PR `#208` 的 **`trait_flicker` 擷取與 `flicker_check` 工具**，確認無透明交疊閃爍。

### 3. 身體配色找回「粉紫核心＋天空藍邊框」（P1）
- **檔案**：`src/main/java/com/pryuan/mcslime/client/render/SlimeBodyMesh.java`（`Style.SLOOMBER`）、`src/main/resources/assets/mcslime/textures/entity/slime/sloomber_slime.png`
- **現況**：`Style.SLOOMBER` 第一色為 `0xFAEEFF`，在遊戲光影下頭頂幾乎全白。
- **做法**：
  - 下修過白高光，讓身體本色回歸 SR2 的粉桃薰衣草（參考 `#E89CFF` / `#D497FF`）。
  - 強化外圈／輪廓的淡天藍色漸層（`#99B5FF` / `#7DB4FF` 邊緣光），拉出 SR2 最具辨識度的粉藍夢境感。

### 4. 瞌睡表情與四角星芒（P1）
- **檔案**：`src/main/java/com/pryuan/mcslime/client/render/SlimeFace.java`（line 554）、`src/main/java/com/pryuan/mcslime/entity/slime/SlimeAbilities.java`（`clientTick` 粒子）
- **做法**：
  - 醒著時提高半閉眼／哈欠表情權重，保留睡覺時的 `︶ ︶ ＋ 小 o 嘴`，不要長期停在圓眼大張嘴。
  - 在雲環周圍加入 **3–4 顆乾淨白色四角星閃光（`✦`）** 緩慢明滅，避免一整團霧氣遮住臉部。

### 5. 睡眠光環（Sleep Aura）遊戲性對齊 SR2 Wiki（P2）
- **檔案**：`src/main/java/com/pryuan/mcslime/entity/slime/SlimeAbilities.java`（`sloomberDreamCalm`）、`src/main/java/com/pryuan/mcslime/entity/slime/BaseSlimeEntity.java`（`fallAsleepFromAura`）
- **Wiki 原文依據**：
  > *"Sloomber Slimes will occasionally release puffs of clouds that put nearby slimes to sleep. **When agitated, this behavior becomes far more frequent.**"*
- **現況**：目前固定 `every(s, 80)`（4 秒）觸發一次，半徑 `5.0` 格內所有史萊姆（包含其他 Sloomber）強制睡 `200 + nextInt(100)` tick（10–15 秒），沒有冷卻與躁動度門檻，圍欄裡多隻 Sloomber 會互相睡死導致停產。
- **做法**：
  - **動態觸發頻率**：平靜／吃飽時拉長至約 `200–280 tick`；飢餓或躁動度（agitation）升高時加速至 `60–80 tick`。
  - **醒後短暫抗性**：在 `BaseSlimeEntity` 加一段睡眠冷卻（例如醒後 `100–160 tick` 內不受光環二次催眠），避免無限連鎖睡死。
  - **玩具驗證**：確認 `stuffed_sheep` 最愛玩具是否已有效降低 Sloomber 躁動度與吐雲頻率。

---

## 驗收清單（給 Claude）
- [ ] 重拍 `review_sloomber.jpg`：小史萊姆＋兩種 Largo＋Gordo＋SR2 同機位疊圖，身體與雲環面積誤差明顯縮小
- [ ] 跑 `trait_flicker` / `flicker_check`：雲環無明顯交疊閃爍
- [ ] 通過全套單元測試與 GameTests（含 `sloomberDreamCalm` 躁動頻率與冷卻行為測試）
- [ ] 保留既有 `Sloomber Gordo` 位置（Dream Land `(-237, F+1, 10)`，PR `#171` 已合併）不動
