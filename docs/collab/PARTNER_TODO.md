# Partner 未做事項清單（partner/ai-collab）

> 最後更新：2026-12-05（設施材質逐面重展 UV、被取代方塊還原、灰燼層完成）。依 `docs/wiki_audit_v2/WIKI_GAP_REPORT.md` §14 的處理順序整理，下次從「A」開始。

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
- [x] 設施材質改成「每面 16 像素／格」（像 Blockbench 一樣每面各自展 UV）：焚化爐本體、圍欄、池塘圍欄、所有自動收集結晶機／餵食器／音樂盒塔、灑水器、精煉機；超出一格的面切成多格貼，不再拉伸。
- [x] 每種材質都有專用的頂面（`ranch_atlas`、`incinerator_atlas` 第 2 列），頂面與側面接縫對得起來；Gordo 誘捕器三種等級各有 `_top.png`。
- [x] 牧場建築會記錄被取代的方塊（`ReplacedBlocks`）：池塘排水還原沙、石頭與花草，焚化爐、裝置塔移除時還原原本的方塊。
- [x] 灰燼外觀：灰燼層（1–16 層，像雪一樣疊，不會融化；沒有灰燼的那幾側自動長出淡出毛邊，含轉角，並貼合旁邊地面（平地、低一階、牆面）；灰燼物品圖示是外白框＋內深框）；已移除灰燼方塊；焚化爐地板上有灰燼堆；Fire 史萊姆熄滅時留下灰燼；地上的灰燼算 Fire 棲地。
- [x] 焚化爐有灰燼上限（`IncineratorBlockEntity.MAX_ASH`=512）：灰燼先進灰燼槽，剩下的堆在焚化爐地面，依填滿比例以 1/16 格的灰燼層（最多 16 層）蓋滿整個餘燼地板；空手點焚化爐可取走 64 份並顯示存量；超過上限才噴成物品，拆焚化爐會把存量掉出來。
- [x] 焚化爐底座四根腳：藍靴頂面與白鰭下緣共面、鰭的內外面互相交叉會閃，已改成不交叉的楔形並去掉被蓋住的頂面。
- [x] 吃灰燼的史萊姆（Fire）餓了會直接吃身邊 2 格內的灰燼層：每口少一層、冒灰燼與煙霧粒子、有吃沙聲。
- [ ] 可選：剩下的單色取樣（1×1 texel 的面，如木樁頂）是刻意的，不必改。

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

## G. 臉部修正
- [x] 有貓耳的物種（Cotton／Tabby／Hunter／Saber／Lucky 與其 Largo）嘴巴改為 w 形，開心張嘴時上緣也是 w（對照圖 `cat_w_mouth.png`）

## 每次做完的固定流程
1. `./gradlew build runGameTestServer`（目前 23 個測試全過）。
2. 實機截圖確認（牧場：`MCSLIME_RANCH3=1 MCSLIME_AUDIT_ONLY=pink`；焚化爐：`MCSLIME_INCSHOT=1 MCSLIME_AUDIT_ONLY=fire`），截圖放 `docs/collab/`。
3. 更新 `WIKI_GAP_REPORT.md` 的進度紀錄與本清單。
4. 提交到 `partner/ai-collab`，`PARTNER_PROGRESS.md` 另外單獨提交「docs: partner auto-sync telemetry」。

- Saber 獠牙改沿臉部輪廓（facePoint 四點彎管）並讓根部漸層融入皮膚色；Cotton 耳/尾改蜜奶油黃＋淡粉內耳＋奶白棉球尾；張嘴/開心嘴型上緣放寬至 2.2 倍（上限 4.6 寬，高度仍依原寬度）。截圖：saber_tusks_v2.png、cotton_recolor_wide_mouth.png。
- 移除灰燼槽（方塊/物品/配方/語系全刪）；焚化爐燒出的灰一律先堆在地板 ash layer（上限 16 層），超過才掉成灰燼物品。Cotton 耳/尾改回偏白卡其（0xE3D3B0）。
- Cotton 身體貼圖還原到 f4368e9（wiki 重新上色）之前的白卡其版本；耳/尾色回到 E6CAA1/F7E9C3/FFF2D4。
- 端到端實測（MCSLIME_INC_BURN=8，8 份×8 個 pogofruit 躺在餘燼地板上自然燒掉）：伺服器端 ash=64/2 層，客戶端地板已畫出灰燼層（incinerator_burn_e2e.png）。
- 焚化爐地板灰燼：MAX_ASH 改 128、每 8 份一層（更容易看到堆疊）；站在焚化爐空間內的飢餓火焰史萊姆每 20 tick 吃掉一層地板灰燼（粒子＋音效）。GameTest 涵蓋。
- 焚化爐地板灰燼每格高度不同（平均的 55%~105%，薄的時候有幾格露出餘燼），高低差之間補側面，不再是一整片平的。
