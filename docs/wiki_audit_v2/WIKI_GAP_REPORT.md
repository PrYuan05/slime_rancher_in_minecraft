# mcslime × Slime Rancher Wiki 全類別差異報告

- 比對日期：2026-12-05
- wiki 資料：使用者提供的 49 包 wiki 參考資料（875 個條目、13,809 個檔案，來源 slimerancher.fandom.com，CC BY-SA 3.0）。本機解壓位置 `/home/user/wiki_dl/wiki/slime_rancher_wiki/`（不在 repo 內）。
- 模組版本：`partner/ai-collab` @ `d8d5dab`（= main）。
- 比對原則：以 **SR2 條目**（或兩代共用條目）為準；只出現在 SR1 的條目另外標示。模組用 Minecraft 綠寶石取代 Newbucks，數值只比「相對高低」。

標記：✅ 已做且一致　⚠️ 有做但和 wiki 不一致　❌ 還沒做　➖ 不適合／不打算做（說明原因）

---

## 0. 先看這裡：最該先處理的 10 項

| # | 類別 | 問題 | 依據 |
|---|---|---|---|
| 1 | 史萊姆 | ⚠️ **Fire 史萊姆現在吃不到任何東西**：飲食是 ASH，但模組沒有任何灰燼物品，也沒有焚化爐，所以永遠不會產 plort。 | `SlimeFoodRegistry` 沒有 ash；wiki：只能活在焚化爐的 Ash Trough |
| 2 | Largo | ⚠️ **Shadow 史萊姆被設成可融合 Largo**，wiki 是「不可」。 | `SlimeSpecies.SHADOW canLargo=true`；wiki Largo 表：Shadow 不可 |
| 3 | Gordo | ⚠️ **所有 Gordo 都要餵 30 個才爆**，wiki SR2 依種類是 15／25／30／50。 | `GordoSlimeEntity DATA_GOAL=30`；wiki Gordo 表 |
| 4 | Plort | ⚠️ **Plort 價格高低順序和 wiki 差很多**（例：Honey、Puddle 應和 Boom 同級；Dervish 應最貴）。 | 見 §4 對照表 |
| 5 | 牧場 | ❌ **沒有焚化爐（Incinerator）**：連帶 Fire 沒灰可吃（#1）。 | wiki Ranch Buildings |
| 6 | 牧場 | ✅（已補）~~沒有池塘（Pond）~~：Puddle 史萊姆沒有專屬養法。 | 同上 |
| 7 | 牧場 | ✅（已補）~~沒有雞舍（Coop）與筒倉（Silo）~~。 | 同上 |
| 8 | Gordo | ❌ **沒有 Gordo 誘捕器（Novice／Advanced／Master Gordo Snare）**，Gordo 打爆後無法再生。 | wiki Gordos |
| 9 | 吸塵槍 | ❌ SR2 的升級大多沒有：Extra Tank、Tank Guard、Dash Boots、Heart Module、Regenerator、Power Core、Sureshot 等（Tank Booster、Jetpack、水槽有）。 | §11 |
| 10 | 史萊姆行為 | ❌ 幾個招牌行為缺：Tabby 偷食物、Tangle 長花苞、Phosphor 曬太陽會消失、Batty 怕光、Feral Hunter Largo。 | §1.2 |

---

## 1. 史萊姆（Slimes）

### 1.1 基本資料（飲食／最愛食物／最愛玩具／可否 Largo）

| 史萊姆 | 飲食 | 最愛食物 | 最愛玩具 | Largo | 判定 |
|---|---|---|---|---|---|
| Pink | 全部 | 無 | Beach Ball | 可 | ✅ |
| Honey | 水果 | Mint Mango | Buzzy Bee | 可 | ✅ |
| Puddle | 水 | 無 | Rubber Ducky | 不可 | ✅ |
| Tabby | 肉 | Stony Hen | Yarn Ball | 可 | ✅ |
| Rock | 蔬菜 | Heart Beet | Big Rock | 可 | ✅ |
| Phosphor | 水果 | Cuberry | Night Light | 可 | ✅ |
| Cotton | 蔬菜 | Water Lettuce | Bouncy Ball | 可 | ✅ |
| Angler | 肉 | Sea Hen | Pufferfish | 可 | ✅ |
| Batty | 水果 | Pomegranite | Full Moon | 可 | ✅ |
| Flutter | Moondew Nectar | Moondew Nectar | Glowbug | 可 | ✅ |
| Ringtail | 全部（無最愛） | 無 | Trashcan | 可 | ✅ |
| Boom | 肉 | Briar Hen | Bomb Ball | 可 | ✅ |
| Crystal | 蔬菜 | Odd Onion | Crystal Ball | 可 | ✅ |
| Hunter | 肉 | Roostro | Stuffed Chicken | 可 | ✅ |
| Fire | 灰燼 | 無 | Charcoal Brick | 不可 | ⚠️ 飲食對，但模組沒有灰燼來源（見 #1） |
| Dervish | 水果 | Prickle Pear | Gyro Top | 可 | ✅ |
| Tangle | 肉 | Painted Hen | Sol Mate | 可 | ✅ |
| Saber | 肉 | Thundercluck | Stego Buddy | 可 | ✅ |
| Yolky | 不吃東西 | 無 | Happy Plush Bread Loaf | 不可 | ⚠️ 模組設成 OMNIVORE（雜食）；wiki 是 NotApplicable |
| Twin | 水果 | Polaricherry | Spinner Toy | 可 | ✅ |
| Sloomber | 肉 | Candied Hen | Stuffed Sheep | 可 | ✅ |
| Shadow | 不吃 | 無 | 無 | **不可** | ⚠️ 模組設成可 Largo |
| Hyper | 蔬菜 | Turbo Tater | Rocket Ship | 可 | ✅ |
| Rad／Quantum／Mosaic | — | — | — | — | ✅ 模組有做；**wiki 資料包只有這三種的 SR1 頁**（SR2 Gordo 表也沒有它們） |
| Gold Slime | 不吃，被資源打中掉 plort（300） | — | — | 不可 | ❌ |
| Lucky Slime | 肉 | — | — | 不可 | ❌（音效已註冊，但沒有實體） |
| Feral（野化 Largo） | — | — | — | — | ⚠️ 只有 FERAL 表情，沒有真正的敵對野化 Largo |
| The Tarr | 吃史萊姆 | — | — | — | ✅ |
| Twinkle、Meteor、Quicksilver、Glitch、Grave | — | — | — | — | ➖ SR1 限定（活動／Nimble Valley／Slimeulation） |

### 1.2 行為特性（wiki infobox「Behavior」）

| 史萊姆 | wiki 行為 | 模組 | 判定 |
|---|---|---|---|
| Honey | plort 能從更遠吸引史萊姆 | honeyAroma | ✅ |
| Tabby | 不餓時**偷食物**拿去別處放、撿東西會喵、跳得高、會跟著玩家、撲向玩家 | tabbyBoop（撲），沒有偷食物 | ⚠️ 缺偷食物 |
| Rock | 碰到會受傷、滾成刺球直線衝、暴躁時更常滾 | rockRoll | ✅ |
| Phosphor | 會飛；**長時間曬太陽會消失** | 會飛；沒有日照消失 | ⚠️ |
| Cotton | 扭一扭後直線快跳、撲 | （未見專屬行為） | ⚠️ 待確認 |
| Angler | 閃光讓附近史萊姆與雞暈眩 | anglerFlash（對敵對生物減速） | ⚠️ 對象不同：wiki 是暈眩史萊姆與雞 |
| Batty | **日照下暴躁度 2 倍、黑暗中飢餓 2 倍**；會飛 | 會飛；沒有日照／黑暗規則 | ⚠️ |
| Flutter | 只吃 Nectar、吃完放彩虹光環安撫、會飛、會盯著東西看 | flutterNectarCalm | ✅（盯著看沒做） |
| Ringtail | 白天變石頭、晚上恢復；吃飽還會一直吃不產 plort | 漸進石化 ✅；吃飽續吃未見 | ⚠️ |
| Boom | 偶爾爆炸把周圍炸飛、自己暈眩；暴躁時更常爆 | boomShockwave | ✅ |
| Crystal | 碰到受傷、在地上長晶簇（跳起滾成刺球）、暴躁時更常長、水可擊碎晶簇**並暫停產生 20 秒** | crystalPrick＋晶簇方塊＋水槍擊碎 | ⚠️ 缺「被水噴後 20 秒內不再長」 |
| Hunter | 偵測食物距離較遠、隱形撲擊；**Hunter Largo 一出生就野化**、太暴躁會再野化、可用食物或 Taming Bell 安撫 | hunterStealth | ⚠️ 缺野化 Largo |
| Fire | **只能活在焚化爐 Ash Trough，離開太久會消失**；被水噴會暫時熄火；碰到的食物與小雞會燒掉、史萊姆被彈開 | 只做了「掉進水裡會跳出來」 | ⚠️ |
| Dervish | 腳下小旋風升空；暴躁時放大龍捲風捲走食物、史萊姆、plort | dervishWhirl | ✅ |
| Tangle | 用藤蔓遠距撿食物與 plort（可伸出圍欄）；**開心時長出裝著水果／蔬菜／肉的花苞可採** | tanglePull ✅；花苞 ❌ | ⚠️ |
| Saber | 像 Tabby 一樣撿食物、撞牆反彈轉向、吼叫嚇其他史萊姆 | saberPounceRoar | ✅（撞牆反彈未見） |
| Yolky | 讓附近母雞生出巨大發光蛋（5 隻小雞＋新鮮時 5 顆 Yolky plort） | yolkyEncourageHens＋GiantEgg | ✅ |
| Twin | 開兩個傳送門運送食物或 plort | twinPortal | ✅ |
| Sloomber | 放雲霧讓附近史萊姆睡著，暴躁時更頻繁 | sloomberDreamCalm | ✅ |
| Shadow | 玩家接近時亂跳後消失；被任何資源打中掉 1～3 顆 plort | shadowSkitter、被物品打掉 plort | ✅ |
| Hyper | 偶爾短距衝刺，暴躁時更常 | hyperDash／hyperLaunch | ✅ |

---

## 2. Largo

| 項目 | wiki | 模組 | 判定 |
|---|---|---|---|
| 融合規則 | 吃下其他種 plort 變 Largo；吃第三種變 Tarr | 同 | ✅ |
| 不可融合 | Puddle、Fire、Yolky、Gold、Lucky、Shadow、Glitch、Twinkle、Quicksilver | Puddle、Fire、Yolky | ⚠️ Shadow 要排除（Gold／Lucky 模組沒做） |
| 產出 | 每次吃各產一顆兩種 plort；最愛食物各兩顆 | 待確認 | ⚠️ 需實測 |
| 野化 Largo | Hunter Largo 一定野化，太暴躁會再野化 | 沒有 | ❌ |
| wiki 有頁的 Largo | 24 種（含 Gold、Lucky、Meteor、Puddle 為特例頁） | 全種類動態組合 | ✅ |

---

## 3. Gordo

| Gordo | wiki 爆裂所需數量（SR2） | 模組 |
|---|---|---|
| Pink、Cotton、Phosphor、Saber、Sloomber、Hyper | 30 | 30 ✅ |
| Hunter、Honey、Ringtail、Angler、Batty、Boom、Crystal、Rock、Tabby、Twin | 50 | 30 ⚠️ |
| Flutter | 15 | 30 ⚠️ |
| Tangle | 25 | 30 ⚠️ |
| Dervish | 表格空白 | 30 |
| Gold Gordo | 只吃 Gilded Ginger，6 個 | ❌ 沒有 Gold |
| 其他 | wiki 沒有 Puddle、Fire（SR2 有 Fire Gordo 頁）、Yolky、Shadow 的爆裂數 | — |

- ❌ **Gordo Snare（Novice／Advanced／Master）**：用食物當誘餌生成 Gordo；Master 保證抓到最愛該食物的 Gordo。模組沒有，Gordo 爆掉就沒了。
- ✅ Gordo 神殿、張嘴、外觀：前幾輪已對照 wiki 完成。

---

## 4. Plort 與市場

### 4.1 價格高低（wiki Newbucks ÷ 5 ≈ 模組綠寶石，看相對順序）

| Plort | wiki（Newbucks） | 換算 | 模組 | 判定 |
|---|---|---|---|---|
| Pink | 10 | 2 | 2 | ✅ |
| Cotton | 15 | 3 | 4 | ✅ 差不多 |
| Angler／Batty | 20 | 4 | 7／6 | ⚠️ 偏高 |
| Tabby／Rock／Phosphor／Flutter | 22 | 4.4 | 4／5／5／8 | ⚠️ Flutter 偏高 |
| Ringtail | 24 | 4.8 | 8 | ⚠️ 偏高 |
| Yolky | 28 | 5.6 | 10 | ⚠️ 偏高 |
| Tangle | 32 | 6.4 | 10 | ⚠️ 偏高 |
| Honey／Puddle／Boom／Fire | 45 | 9 | 6／8／9／10 | ⚠️ Honey 偏低 |
| Crystal／Hunter／Saber | 60 | 12 | 10 | ⚠️ 略低 |
| Dervish | 75 | 15 | 10 | ⚠️ 應是最貴之一 |
| Gold | 300 | 60 | — | ❌ |
| Twin／Sloomber／Hyper／Shadow | wiki 未列 | — | 10／10／12／14 | — |

- ✅ 每日浮動、賣越多越跌：`PlortMarketCalculator` 已有。
- ❌ **Market Link**（遠端賣 plort 的裝置）、**Prisma Plort**（後期更新）。
- ➖ Twinkle、Quicksilver plort：SR1 限定。

---

## 5. 食物（Food）

| 項目 | 判定 |
|---|---|
| SR2 水果：Pogofruit、Mint Mango、Cuberry、Polaricherry、Pomegranite、Prickle Pear | ✅ 全有（含果樹） |
| SR2 蔬菜：Carrot、Water Lettuce、Heart Beet、Oca Oca、Odd Onion、Turbo Tater | ✅ 全有 |
| Moondew Nectar | ✅ |
| 雞：Hen Hen、Roostro、Chickadoo、Stony、Briar、Sea、Painted、Candied、Thundercluck、Elder Hen／Roostro（含各自小雞） | ✅ 全有 |
| SR1 才有：Phase Lemon、Kookadoba、Silver Parsnip、Gilded Ginger | ➖ 模組有做（為了 Quantum／Mosaic／Gold），wiki 資料包標示為 SR1 |
| 灰燼（Ash） | ❌ 沒有（Fire 的唯一食物） |

---

## 6. 玩具（Toys）

- ✅ SR2 23 種最愛玩具全部都有（含 Rad／Quantum／Mosaic 的 SR1 玩具）。
- ⚠️ wiki 的效果是「降低附近史萊姆暴躁度，最愛的種類效果更強」；另外 Charcoal Brick 讓 Fire **偶爾多產一顆 plort**、Happy Plush Bread Loaf 讓**巨大蛋保鮮更久**——這兩個特殊效果模組未見。
- ❌ Resource Detector（找資源用的玩具）、Glo Glo 系列（平台限定）➖。

---

## 7. 資源（Resources）

- ❌ SR2 的 21 種採集資源都沒有：Buzz Wax、Deep Brine、Jellystone、Lava Dust、Primordy Oil、Royal Jelly、Silky Sand、Slime Fossil、Strange Diamond、Wild Honey、Aqua Glass、Black Indigonium、Dream Bubble、Drift Crystal、Lightning Mote、Magma Comb、Perfect Snowflake、Radiant Ore、Sprinkles、Storm Glass、Sun Sap、Tin Petal。
- 模組現況：精煉爐配方只用 plort（35 條），沒有「資源」這一層。
- 建議：若要做，可先挑 4～6 種有代表性的（Jellystone、Buzz Wax、Wild Honey、Deep Brine、Silky Sand、Radiant Ore），做成可採集方塊＋精煉爐材料。

---

## 8. 地點（Locations）

| 區域 | 判定 |
|---|---|
| Rainbow Fields | ✅ 生態域 |
| Starlight Strand | ✅ 生態域 |
| Ember Valley（火山、Fire／Crystal／Boom） | ❌ |
| Powderfall Bluffs（雪地、Sloomber／Hyper） | ❌ |
| The Grey Labyrinth（含 Dream Land、Lava Depths、Terrarium、Waterworks、Impossible Sky） | ❌ |
| Conservatory（玩家牧場）及 The Gully、Tidepools、Archway、Den、Digsite | ➖ 由玩家自己的 MC 世界取代 |
| Treasure Pods | ⚠️ 有寶藏艙方塊，但 wiki 每個區域有固定的寶藏清單 |
| SR1 地區（Dry Reef、Moss Blanket、Indigo Quarry、Glass Desert、Wilds、Nimble Valley 等） | ➖ |

---

## 9. 牧場建築（Ranch Buildings）

| 建築 | 升級 | 模組 | 判定 |
|---|---|---|---|
| Corral | High Walls、Music Box、Auto-Feeder、Air Net、Plort Collector、Solar Shield | 六項都有 | ✅ |
| Garden | Nutrient Soil、Sprinkler、Scareslime | 三項都有 | ✅ |
| Coop | High Walls、Spring Grass（長大快 2 倍）、Vitamizer（生蛋快）、Elder Collector | 圍欄升級「雞舍」：有非長老公雞就生蛋、上限 12 隻；春草（小雞長大 ×2）、維他命燈（50% 生兩隻）、長老收集器（收長老雞、選單放出）；高牆沿用圍欄牆面升級 | ✅ |
| Silo | 最多 4 個儲存口 | 筒倉方塊：1～4 埠口、每埠 3 格、每格 100 個；射進去自動存、右鍵取出、埠口螢幕顯示內容 | ✅ |
| Pond | Plort Collector | 圍欄升級「池塘」：地板變水（離牆留邊），可裝圍欄的結晶收集器 | ✅ |
| Incinerator | Ash Trough、Plort Collector | 圍欄升級「焚化空間」＋灰燼槽＋結晶收集器（收 Fire 結晶） | ✅ |
| Range Exchange、Ranch House、7Zee、Starmail、Decorizer、Chime Changer | — | — | ➖ SR1 或非核心 |

---

## 10. 裝置（Gadgets）

wiki 有 83 個 SR2 裝置條目。模組目前只有牧場內的升級塔與精煉爐，下列都還沒有：

| 群組 | 項目 | 建議優先度 |
|---|---|---|
| 誘餌 | Fruit／Veggie／Meat Slime Bait | 高（做法簡單、玩法重要） |
| 水 | Hydro Turret、Super Hydro Turret、Trydro Turret、Hydro Shower、Portable Water Tap | 高（對付 Tarr、Fire） |
| 移動 | Teleporter／Warp Depot（各色）、Return Home Portal、Dash Pad、Spring Pad、Linked Cannon、Stunt Cannon | 中 |
| 輔助 | Med Station、Portable Fabricator、Portable Scareslime、Refinery Link、Market Link、Taming Bell | 中 |
| 標記 | 各種 Flag（Fruit／Veggie／Meat／Slime／Resource） | 低 |
| 其他 | Drone、Radiant Projector、Snowball Machine、Slime Stage、Slimeball Goal、Easy Breezy Fan、Dream Lantern、Nullifier、Disruption Detector | 低 |

---

## 11. 吸塵槍與升級（Vacpack and Upgrades）

| SR2 升級零件 | 對應升級（wiki，級數） | 模組 | 判定 |
|---|---|---|---|
| Vac Tank | Extra Tank（多一格儲存槽，2 級） | 固定 4 格＋水槽 | ❌ 沒有加格子的升級 |
| Storage Cell | Tank Booster（每格容量，8 級） | Tank Booster（tankLevel 0～3，3 級） | ⚠️ 有做，級數較少 |
| Tank Liner | Tank Guard（3 級） | 沒有 | ❌ |
| Jetpack Drive | Jetpack | Jetpack | ✅ |
| Dash Boot Module | Dash Boots（2 級） | 沒有 | ❌ |
| Heart Cell | Heart Module（生命上限，4 級） | 沒有 | ❌ |
| Regen Module | Regenerator（2 級） | 沒有 | ❌ |
| Power Chip | Power Core（能量上限，5 級） | 沒有（模組沒有能量條） | ❌ |
| Injector Module | Power Injector（2 級） | 沒有 | ❌ |
| Sureshot／Shadow Sureshot Module | 打 Gold／Shadow 時多掉 plort | 沒有 | ❌ |
| Drone Archive Key | Mochi 給的鑰匙 | 沒有 | ➖ |
| Water Tank | 水槽 | 有 | ✅ |
| Pulse Wave | SR1 才有 | 模組有 | ➖ SR1 |

> wiki 的零件頁大多只有升級名稱、級數與合成材料，沒有寫每級的數值；要做的話需要另找數值來源。

---

## 12. 機制（Mechanics）

| 機制 | 判定 |
|---|---|
| Plort Market、Slimepedia | ✅ |
| Newbucks | ➖ 用綠寶石取代（設計決定） |
| Knocked Out（倒下會掉東西、回牧場） | ⚠️ 只有音效，需確認流程 |
| Weather（SR2 有天氣影響史萊姆） | ❌ 只有拍攝用清天氣 |
| Sleep（睡覺跳時間） | ➖ MC 原生 |
| Achievements | ❌ 可改做 MC advancements |
| Plort Doors、Shadow Plort Doors、Plort Statues、Research Drone、Ghostly Drone、Stabilizing Gate、Harmonizer、Prismacore、Unstable Resources、Rainbow Coins、Exchange Station、Snowball | ❌ 多為探索／後期更新內容 |
| Game Modes、Controls、Loading Screen、VR Playground、Party Weekend、ProntoMart、Caretaker's Shop | ➖ |

---

## 13. 角色、外觀、裝飾、其他

| 類別 | 判定 |
|---|---|
| Characters（Beatrix、Viktor、Thora、Ogden、Mochi、BOb、Gigi、Casey…） | ➖ 模組用村民職業當買家（librarian、farmer、fisherman…），沒有 NPC。若要做，Viktor（研究）與 Gigi（裝飾）最有玩法價值。 |
| Cosmetics（Fashion Pod、Secret Style Pack） | ❌ Secret Style（史萊姆特殊造型）可考慮當 Radiant 之外的另一種變體 |
| Decorations（227 個 SR2 裝飾） | ➖ 數量太多且多是場景物件；若要做，建議只挑 Golden 史萊姆雕像系列（18 種）當成就獎勵 |
| Other（公司、原聲帶、概念圖、活動） | ➖ 參考用 |

---

## 14. 建議的處理順序

1. **修資料錯誤（小改動）**：Shadow 不可 Largo、Yolky 飲食、Gordo 各種類爆裂數、plort 價格重排。
2. **補 Fire 生態**：焚化爐＋Ash Trough＋灰燼物品（或先做灰燼物品讓 Fire 能吃）。
3. **補其他牧場建築**：Pond、Coop（含升級）、Silo。
4. **Gordo Snare** 三種。
5. **行為補完**：Tabby 偷食物、Tangle 花苞、Phosphor／Batty 日照規則、Crystal 被水噴後暫停、Hunter 野化 Largo。
6. **吸塵槍 SR2 升級**：Heart Module、Regenerator、Dash Boots、Extra Tank。
7. **裝置第一批**：Slime Bait、Hydro Turret、Teleporter。
8. **新區域與資源**：Ember Valley、Powderfall Bluffs 生態域＋各自的資源。

## 進度紀錄
- 第 1 步（資料錯誤）已修：Shadow 不可融合、Yolky 不進食、Gordo 依種類需要 15/25/30/50 份、結晶價格改成 wiki 相對值（Newbucks ÷ 5）。
- 稀有史萊姆已新增：Gold（黃金結晶，基準 60 綠寶石）、Lucky（吃肉噴綠寶石進錢包，不產結晶）；兩者都吸不進真空槍、Tarr 吃不了、不能融合。
- 第 2 步（Fire 生態）已做：灰燼物品、焚化爐（燒食物／雞成灰燼）、灰燼槽（裝灰燼、餵 Fire）、Fire 離開棲地約 2 分鐘會熄滅消失、燃燒時碰到的食物與小雞會燒掉、其他史萊姆被燙開；水會讓火熄 30 秒。未做：焚化爐的 Plort Collector 升級、Fire 結晶碰水爆掉、Charcoal Brick 多產結晶。

- 焚化爐改成圍欄升級「焚化空間」（任意形狀範圍，中央 SR2 焚化爐柱、餘燼地板、白藍矮牆）；結晶收集器升級：Fire 結晶不會被燒、會被收走，柱子亮綠色燈條、雷射牆變綠。
- 第 3 步（其他牧場建築）已做：池塘（圍欄地板變水、可裝結晶收集器）、雞舍（草頂雞窩、棲木；春草、維他命燈、長老收集器三種升級，成年雞兩天後變長老雞）、筒倉（1～4 埠口、每埠 3 格 × 100 個，蹲下拿綠寶石右鍵加埠口 50/58/65）。未做：真空槍直接從筒倉吸東西出來（目前用空手右鍵取出）、漏斗接筒倉。
- 第 3 步外觀調整：雞舍改 SR2 矮牆（1.3／2.2／3 格）、維他命塔與長老收集器立在圍欄上、中間木樁草窩；池塘改石頭池緣＋抽水機、1 格雷射；筒倉改成 1.5 格高的 SR2 膠囊造型；選單圖示與設施材質改用分明的色階（不用漸層）。
- 美術：牧場設施與焚化爐貼圖都改成 16×16 像素風格（焚化爐中心斜紋保留），長老收集器電視有 8 格動畫，池邊石頭改淺灰自然石，圖集區塊交界不再滲色；圓形頂面不再有放射灰線。未做事項整理在 `docs/collab/PARTNER_TODO.md`。
- 第 4 步（Gordo Snare）已做：初階／進階／大師三種誘捕器與 Gold Gordo（Gilded Ginger 6 個）。第 5 步（行為補完）已做：Tabby 偷食物（含筒倉）、Tangle 果莢、Phosphor 日曬蒸發、Batty 怕光、Crystal 被水噴暫停、野化 Largo（Hunter Largo 預設野化）。筒倉可被吸塵槍吸出、可接漏斗。
- 2026-12-05：吸塵槍可吸摘成熟果實與蔬菜、吸出結晶收集器／採收機的內容物；射出可直接存進自動餵食器、種進農地圓頂苗床或空營養土（GameTest `vacpack_farming`）。
