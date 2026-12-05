# Partner 未做事項清單（partner/ai-collab）

> 最後更新：2026-12-05。依 `docs/wiki_audit_v2/WIKI_GAP_REPORT.md` §14 的處理順序整理，下次從「A」開始。

## A. 前幾步留下的尾巴

### 第 2 步（Fire 生態）
- [ ] Fire 結晶碰到水會爆掉（SR2：Fire plort 落水即消失並冒煙）。
- [ ] Charcoal Brick（木炭磚）放在灰燼槽附近時，Fire 多產結晶。

### 第 3 步（池塘／雞舍／筒倉）
- [ ] 真空槍對著筒倉可以直接把裡面的東西吸出來（現在只能空手右鍵取出）。
- [ ] 漏斗可以接筒倉（從上面送入、從下面抽出）。

### 美術收尾（16×16 化）
- [x] 牧場設施圖集 `ranch_atlas.png`、長老收集器電視動畫 `ranch_tv.png`。
- [x] 焚化爐圖集改成 16×16 像素風格（中心斜紋保留原樣）、圓頂改成上亮下暗、圓形頂面不再出現放射狀灰線。
- [ ] 可選：`incinerator_atlas.png` 現在是把 16×16 放大 4 倍存成 256×128。如果之後中心斜紋也改成 16×16，可以把整張縮回 64×32（程式不用改，UV 是比例）。
- [ ] 可選：檢查 `cuberry.png`（32×32）、`scarecrow_tarr_body.png`（64×64）要不要也照 16 px 密度重畫。
- [ ] 可選：長老收集器電視原本有一條往下捲的亮掃描線，目前已移除；使用者若想要再加回來。

## B. 第 4 步：Gordo Snare
- [ ] 三種 Gordo 誘捕器：Novice／Advanced／Master，用食物當誘餌，過一段時間生出 Gordo；Master 保證抓到最愛該食物的 Gordo。
- [ ] Gold Gordo（只吃 Gilded Ginger，6 個）。

## C. 第 5 步：史萊姆行為補完
- [ ] Tabby 偷食物（從附近的食物堆／筒倉拿走）。
- [ ] Tangle 開心時長出可採的花苞（裝水果／蔬菜／肉）。
- [ ] Phosphor 曬到太陽會消失、Batty 怕光（日照規則）。
- [ ] Crystal 被水噴後暫停長結晶。
- [ ] Hunter Largo 一定野化（Feral），太暴躁會再野化。

## D. 第 6 步：吸塵槍 SR2 升級
- [ ] Heart Module（生命上限，4 級）
- [ ] Regenerator（2 級）
- [ ] Dash Boots（2 級）
- [ ] Extra Tank（多一格儲存槽，2 級）
- [ ] 之後再考慮：Tank Guard、Power Core／Power Injector（模組沒有能量條，要先設計）、Sureshot。

## E. 第 7 步：裝置第一批
- [ ] Slime Bait（吸引史萊姆）
- [ ] Hydro Turret（自動噴水滅 Tarr）
- [ ] Teleporter（傳送器）
- [ ] Market Link（遠端賣結晶）

## F. 第 8 步：新區域與資源
- [ ] Ember Valley（火山：Fire／Crystal／Boom）
- [ ] Powderfall Bluffs（雪地：Sloomber／Hyper）
- [ ] 各區的採集資源（SR2 共 21 種，先做這兩區會用到的）

## 每次做完的固定流程
1. `./gradlew build runGameTestServer`（目前 19 個測試全過）。
2. 實機截圖確認（牧場：`MCSLIME_RANCH3=1 MCSLIME_AUDIT_ONLY=pink`；焚化爐：`MCSLIME_INCSHOT=1 MCSLIME_AUDIT_ONLY=fire`），截圖放 `docs/collab/`。
3. 更新 `WIKI_GAP_REPORT.md` 的進度紀錄與本清單。
4. 提交到 `partner/ai-collab`，`PARTNER_PROGRESS.md` 另外單獨提交「docs: partner auto-sync telemetry」。
