# Partner 未做事項清單（partner/ai-collab）

> 最後更新：2026-12-05（筒倉、Gordo 誘捕器、行為補完已完成）。依 `docs/wiki_audit_v2/WIKI_GAP_REPORT.md` §14 的處理順序整理，下次從「A」開始。

## A. 前幾步留下的尾巴

### 第 2 步（Fire 生態）
- [ ] Fire 結晶碰到水會爆掉（SR2：Fire plort 落水即消失並冒煙）。
- [ ] Charcoal Brick（木炭磚）放在灰燼槽附近時，Fire 多產結晶。

### 第 3 步（池塘／雞舍／筒倉）
- [x] 真空槍對著筒倉可以直接把裡面的東西吸出來（每次吸 2 個）。
- [x] 漏斗可以接筒倉（從上面送入、從下面抽出；走 NeoForge 物品能力，其他管線模組也能接）。

### 美術收尾（16×16 化）
- [x] 牧場設施圖集 `ranch_atlas.png`、長老收集器電視動畫 `ranch_tv.png`。
- [x] 焚化爐圖集改成 16×16 像素風格（中心斜紋保留原樣）、圓頂改成上亮下暗、圓形頂面不再出現放射狀灰線。
- [ ] 可選：`incinerator_atlas.png` 現在是把 16×16 放大 4 倍存成 256×128。如果之後中心斜紋也改成 16×16，可以把整張縮回 64×32（程式不用改，UV 是比例）。
- [x] `cuberry.png`、`scarecrow_tarr_body.png` 試重畫後使用者要求回退，維持原圖。
- [x] 長老收集器電視的捲動掃描線已加回來。

## B. 第 4 步：Gordo Snare
- [x] 三種 Gordo 誘捕器：初階只引來早期牧場 Gordo、進階引來任何吃這種食物的 Gordo（一半機率是最愛的那隻）、大師保證是最愛該食物的 Gordo；放誘餌 2 分鐘後出現，誘捕器用掉。
- [x] Gold Gordo：進階以上誘捕器放 Gilded Ginger 引來，只吃 Gilded Ginger，6 個爆開，噴出 8 個黃金結晶＋12 綠寶石。

## C. 第 5 步：史萊姆行為補完
- [x] Tabby 偷食物：撿地上的水果／蔬菜或從附近筒倉拿一個，頂在頭上逃離玩家，餓了就吃掉，不然過一陣子丟下。
- [x] Tangle 吃飽又平靜 1 分鐘後花上長出模組裡的水果或蔬菜（花上直接顯示那個物品，摘下來掉的就是它；米白果莢＝小雞），空手右鍵或吸塵槍吸就會掉下來。
- [x] Phosphor 直曬太陽 15 秒會冒煙蒸發（陰影、夜晚、下雨、日光遮罩可避免）；Batty 曬到太陽會越來越暴躁並往陰影處躲，晚上會放鬆。
- [x] Crystal 被水噴到後 60 秒不長晶簇（身上滴水）。
- [x] 野化 Largo：暴躁滿格的 Largo 會野化（紅眼、低吼、撲向玩家、碰到會受傷），餵食才會冷靜；Hunter Largo 平常就是野化的，餵食後只冷靜 2 分鐘。

## D. 第 6 步：吸塵槍 SR2 升級
- [x] 吸塵槍對著成熟的樹果、灌木果、長好的蔬菜吸，直接摘進吸塵槍（作物會重新長）。
- [x] 吸塵槍對著結晶收集器、採收機吸，把裡面存的東西吸出來（每次 2 個，跟筒倉一樣）。
- [x] 吸塵槍射出：對著自動餵食器會存進去；對著農地圓頂會種在苗床空格；對著空的營養土／耕地會直接種下。目標滿了就掉在上面，不會消失。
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
1. `./gradlew build runGameTestServer`（目前 23 個測試全過）。
2. 實機截圖確認（牧場：`MCSLIME_RANCH3=1 MCSLIME_AUDIT_ONLY=pink`；焚化爐：`MCSLIME_INCSHOT=1 MCSLIME_AUDIT_ONLY=fire`），截圖放 `docs/collab/`。
3. 更新 `WIKI_GAP_REPORT.md` 的進度紀錄與本清單。
4. 提交到 `partner/ai-collab`，`PARTNER_PROGRESS.md` 另外單獨提交「docs: partner auto-sync telemetry」。
