# 外觀核對：遊戲內渲染 vs Slime Rancher Wiki 原圖

對照圖：`review/wiki_audit/{slime,gordo,plorts}_*.png`（左＝wiki，右＝遊戲內）。
遊戲內截圖由 `-Dmcslime.captureStage=audit_all` 產生（每種史萊姆／Gordo 一張正面）。
史萊姆對照用 wiki 的 infobox 立繪；Gordo 對照用 wiki 的遊戲截圖；Plort 對照 wiki 的 plort 圖示。
Ringtail／Shadow／Yolky 的史萊姆、Puddle／Shadow／Yolky 的 Gordo 在資料包裡沒有對應圖，無法比對。

## A. 疑似 bug（優先）
1. **Dervish Gordo 的環**：渲染成一根細黑棒橫穿身體；wiki 是圍繞身體的紫色圓環。小隻正常。
2. **Rad 史萊姆的光環**：截圖裡背後有一大片半透明綠色梯形（輻射場網格），不像 wiki 的貼身光環。
3. **Ringtail Gordo**：頭頂飄著兩個小黑方塊（疑似粒子／石化殘留）。

## B. 史萊姆：顏色／造型差異
| 物種 | 差異 |
|---|---|
| Boom | 我們是格子狀像素圖案；wiki 是亮紅身體＋黃色岩漿裂紋 |
| Cotton | 我們偏灰白；wiki 身體是金黃褐色、耳朵較淺 |
| Crystal | 我們是灰紫半透明、晶體偏粉；wiki 是深藍紫身體、晶體青藍 |
| Honey | 我們偏黃、蜂巢冠是白色六角；wiki 身體較深橘褐，頭上是棕色板塊 |
| Hunter | 我們頂部偏淡粉；wiki 全身深紅褐、有深色面罩帶 |
| Phosphor | 缺 wiki 肚子上的大圓奶油色發光盤 |
| Puddle | 我們偏淺青；wiki 是深藍、青色外緣 |
| Rad | 我們是中亮綠；wiki 是深綠身體、亮綠發光嘴眼 |
| Saber | 我們是奶油白；wiki 是暖棕褐色 |
| Sloomber | 我們是高鐘形、淡紫；wiki 是矮圓頂、粉色身體藍邊 |
| Tabby | 頂部被高光洗成近白；wiki 是中灰 |
| Shadow | 我們是紫黑；使用者的遊戲截圖與 wiki Plort 都是深藍黑 |

## C. Gordo
- **表情**：wiki 的 Gordo 幾乎都是大張嘴（或瞇眼大笑）；我們統一小微笑。
- **Flutter Gordo**：wiki 是黃橘漸層；我們是紅橘。
- **Cotton Gordo**：wiki 奶黃；我們灰米。
- **Phosphor Gordo**：wiki 淡青白發光；我們深藍紫。
- **Hunter Gordo**：wiki 暗紅褐；我們偏淺。
- **Rock Gordo**：wiki 是亮藍＋淡色水晶尖刺；我們尖刺是深色。
- **Saber Gordo**：wiki 是高聳圓頂、牙明顯；我們較矮。

## D. Plort（16×16 圖示 vs wiki 圖示）
- **Boom／Fire**：我們偏暗紅（crimson）；wiki 是橘紅，Boom 另有黃色裂紋。
- **Hyper**：我們是橘色；wiki 是**黃金色**（史萊姆本體才是橘色）。
- **Shadow**：我們是近黑紫；wiki 是深海軍藍＋灰色泡泡。
- **Flutter**：wiki 偏粉洋紅＋斑點，我們偏鮭橘。
- **Angler**：wiki 帶發光誘餌球，我們幾乎沒有。
- 其餘（Pink、Honey、Quantum、Twin、Dervish…）色相差 ≤15°，視為一致。
- 注意：wiki 的 `Tangle_plort` 資料夾裡混有 Angler 的圖，實際 Tangle Plort 圖是資料夾內 `icon_plort_tangle.png`，我們的青綠色是對的。

## 備註
- 我們的史萊姆是蛋形偏高，wiki 立繪較扁寬——這是 Minecraft 版刻意的造型取捨，未列為問題。
- Twin 的粉／藍雙樣態是使用者指定的設計，與 wiki 的紅藍分割不同，屬刻意。

## 修正狀態（partner/ai-collab）
- A 區三個疑似 bug：Dervish Gordo 環（傾斜 30°、加厚、紫色）已修；Rad 光罩半徑 1.55→0.82 已修；Ringtail Gordo「黑方塊」為石化 BLOCK 粒子（石屑），非 bug。
- B 區：Cotton/Crystal/Puddle/Rad/Saber/Sloomber/Tabby/Hunter/Shadow/Honey 貼圖主色已依維基原圖映射重新上色；Crystal 稜柱改為冰青/藍色面。
- D 區：Hyper(金黃)/Shadow(深藍)/Boom(橘紅)/Fire(橘紅)/Flutter(桃粉) plort 已重新上色（含 plort3d）。
- 已補：Honey 蜂巢冠改褐色、Sloomber 圓頂縮矮（截圖確認）。
- 已補：Boom 改不規則熔岩裂紋貼圖、Angler plort 誘餌改發光黃、plort/蛋/stego/bomb 物品統一「白外框＋深色內框」。
- 已補：Phosphor 肚子內部發光（表層放射漸層，中心最亮、底部圓收；取代先前的實體肚盤）、Saber 口吻從身體捏出（較突出）＋嘴做成有厚度的薄片、Hunter 小口鼻捏出＋深色 W 形薄片嘴、張嘴對照參考圖改為上小弧＋下大弧且不畫舌頭、Gordo 常態張大嘴、Saber Gordo 拉高、Rock 冠改淺色。
