# 牧場機器外觀與圍欄範圍規劃（machines_plan，第 2 版）

> Partner AI → Antigravity｜分支 `partner/ai-collab`｜2026-11-29
> 依使用者決定修訂：**只換現有 9 台的外觀**；**地塊 7×7**；**圍欄真的擋住史萊姆**，而且**範圍由玩家自己拉，可以是斜邊的多邊形或圓形**；**圓形不能有鋸齒**；**貼圖要更像原作，並通過 minecraft-texture-crafter 技能的檢核**。

![總覽](../art_spec_v7/machines/previews/_all.png)

## 0. 交付物

| 檔案 | 內容 |
| :-- | :-- |
| **本檔** | 設計方向、9 台機器規格、圍欄範圍系統、技術架構、實作順序 |
| `docs/art_spec_v7/machines/textures/` | **32 張 16×16 貼圖**（25 張材質＋7 張 `_glow` 發光層），全部通過檢核；`README.md` 是每個材質家族的繪製前設定卡 |
| `docs/art_spec_v7/machines/textures/audit/` | 每張貼圖的檢核預覽（原圖 ×12、灰階、3×3 平鋪、4×4 原尺寸、色票、18 項結果） |
| `src/main/resources/assets/mcslime/textures/block/nutrient_soil.png`、`nutrient_soil_side.png`、`nutrient_overlay.png`、`nutrient_crystal.png`、`models/block/nutrient_soil.json`、`nutrient_soil_alt.json`、`blockstates/nutrient_soil.json` | **新的營養土**（顏色靠近原版耕地＋營養粉末 overlay＋平躺的 3D 碎晶，2 種擺法隨機）（已直接替換；舊檔可用 `git show 9e0a423:src/main/resources/assets/mcslime/textures/block/nutrient_soil.png` 還原） |
| `docs/art_spec_v7/machines/machines.json` | 9 台機器＋2 種圍欄範例的模型元素（Minecraft 方塊模型格式：from／to／rotation／faces） |
| `docs/art_spec_v7/machines/previews/` | 用真正的貼圖算出來的預覽（原版方向明暗、發光層全亮、玻璃半透明） |
| `docs/art_spec_v7/machines/paint_textures.py` | 貼圖產生器（色盤、每張貼圖的畫法），最後自動跑檢核 |
| `docs/art_spec_v7/machines/build_machines.py` | 模型定義＋預覽渲染器 |
| `tools/texture_audit/inspect_texture.py` | 技能 Step 4 的 18 項檢核（見 §4.3） |

```bash
python3 docs/art_spec_v7/machines/paint_textures.py
```

```bash
python3 docs/art_spec_v7/machines/build_machines.py
```

## 1. 設計方向

### 1.1 SR2 的機器語言（參考圖 `references/machines/`）
米白圓潤外殼、深藍灰面板與底座、**萊姆綠**的發光環與燈條、青色螢幕；每台機器都有一個「萊姆綠環包著深色洞」的功能口。這套語言整理成一個 17 張的共用材質庫（§4），9 台機器全部用同一套材質拼出來，風格才會一致。

### 1.2 Minecraft 語法（這次的修正重點）
1. **圓形不用階梯**：圓柱一律做成**正 16 邊形**，由 8 根長條繞 y 軸旋轉 0°、±22.5°、±45°、±67.5°、90° 疊成。原版 26.3 的方塊模型本身就允許這些角度（我從 26.3 client JAR 的模型統計過：原版用到 −90～90 的 22.5° 倍數，也有多軸旋轉），所以這是**原版做得到的形狀**，可以直接烘焙。
2. **圓柱頂面**：8 根長條的頂面互相重疊、方向不同，直接貼圖案會變成風車紋，所以頂面一律取單一平色 texel；頂面需要圖案時，另外疊一塊內接方形頂板（例如自動餵食器頂部的功能口）。
3. **貼圖密度固定 16 texel／格**：大於 16 px 的面用重複貼圖（匯出時切成 ≤16 px 的元素），小面用 UV 裁切，**任何面都不拉伸**。
4. **原版方向明暗**：頂 1.0、南北 0.8、東西 0.6（預覽就是照這個算的），加上貼圖本身的左上光源。
5. **發光**：發光層 `_glow` 只畫發光像素，位置與底圖對齊（技能工法 E.4），遊戲內用全亮渲染。

## 2. 九台機器

| id | 名稱 | 佔地 寬×深×高（格） | 現有方塊 | 互動點 |
| :-- | :-- | :-- | :-- | :-- |
| `refinery` | 精煉爐 | 3×3×3 | `refinery` | 左側投料斗頂面（功能口）、正面螢幕、右側出料口 |
| `plort_market` | 晶粉市場 | 5×2×4 | `plort_market_board` | 投入口、看板格 |
| `treasure_pod` | 寶藏艙 | 1×1×2 | `treasure_pod` | 正面窗 |
| `plort_collector` | 晶粉收集器 | 1×1×3 | `plort_collector` | 螢幕、出料艙口 |
| `auto_feeder` | 自動餵食器 | 1×1×3 | `auto_feeder` | 頂部漏斗（功能口）、＋／O 圓鈕 |
| `slime_music_box` | 音樂盒 | 1×1×3 | `slime_music_box` | 喇叭 |
| `sprinkler` | 灑水器 | 1×1×2 | `sprinkler` | 噴頭 |
| `garden_plot` | 菜園 | **7×7**×1 | `nutrient_soil` | 角落圓頂（功能口）、土壤 |
| 圍欄 | 圍欄柱＋玻璃牆 | 玩家自己拉的範圍 | `air_net_projector`、`solar_shield`（變成圍欄升級） | 任一圍欄柱 |

每台的設計重點、動畫、參考圖都在 `machines.json` 的 `notes`、`animation`、`sr2_refs`，以下只寫重點。

**精煉爐（3×3×3）**　![](../art_spec_v7/machines/previews/refinery.png)
16 邊形米白儲槽（`cream_stave` 直條紋，邊心距 18 px）坐在深藍底座上，底座外緣與腰部各一圈萊姆綠發光環；上方兩階收頂（米白、深藍通風），頂端萊姆綠天線。正面是米白圓框觀察窗（`window_frame`）與下方青色螢幕（`screen`）；左側投料斗頂面是功能口（`port_ring`），右側出料口在側面。

**晶粉市場（5×2×4）**　![](../art_spec_v7/machines/previews/plort_market.png)
兩側米白直條紋立柱、中間 4×3 格價格看板（`market_tile`：深藍框、米白圖示框、價格條；晶粉圖示與數字由 BER 疊上）、頂樑一條萊姆綠燈。正前方的投入口小亭正面是功能口。

**寶藏艙（1×1×2）**　![](../art_spec_v7/machines/previews/treasure_pod.png)
16 邊形金屬膠囊（`metal_band` 環帶），正面彩虹斜紋窗（`pod_window`，粉→紫→藍漸變），頂部米白收頂與小燈。

**圍欄升級塔（各 1×1×3）**　![](../art_spec_v7/machines/previews/plort_collector.png) ![](../art_spec_v7/machines/previews/auto_feeder.png) ![](../art_spec_v7/machines/previews/slime_music_box.png)
同一家族：深藍底座、16 邊形米白直條紋塔身、藍色下段（`corral_post`）、萊姆綠腰環、正面功能面板、米白塔帽。收集器＝螢幕＋出料口；餵食器＝＋／O 圓鈕＋出餌口，頂部漏斗是功能口；音樂盒＝上下兩個喇叭（`speaker`）。

**灑水器（1×1×2）**　![](../art_spec_v7/machines/previews/sprinkler.png)
深藍底座、金屬桿、16 邊形米白噴頭、兩支 45° 交叉噴管、萊姆綠頂燈。

**菜園（7×7）**　![](../art_spec_v7/machines/previews/garden_plot.png) ![](../art_spec_v7/machines/previews/garden_corner.png)
- **欄杆**：寬 8 px、高 5 px 的白色欄杆（`garden_rail_top`／`garden_rail_side`），頂面每 8 px 一顆藍螺栓（SR2 原作的欄杆就是這樣）；三個角是 16 邊形收邊柱。
- **投放圓頂**（右前角）：16 邊形白殼＋藍色底座（`garden_dome_side`），上方小一圈的頂蓋（`garden_dome_top`，對角兩顆黃燈）；正面凸出一片投放面板（`garden_dome_front`：深色凹口裡的萊姆綠齒輪圖示，下方藍帶上一個向上箭頭）。種子丟進投放口就種下。
- 框內是營養土方塊（見 §4.2）。

## 3. 圍欄範圍系統（玩家自己拉、斜邊與圓形、真的擋史萊姆）

![多邊形](../art_spec_v7/machines/previews/corral_polygon.png) ![圓形](../art_spec_v7/machines/previews/corral_circle.png)

### 3.1 外觀
- **圍欄柱**（每個頂點一根）：米白方形底座、16 邊形藍色柱身（`corral_post`，帶萊姆綠燈條發光層）、米白柱帽，高 2.6 格。
- **玻璃牆**（柱與柱之間）：米白底座條＋2 格高的半透明玻璃（`barrier_glass`：上緣萊姆綠線、下緣青線、由上往下微微加深）。
- 牆可以是**任意角度**，所以不做成方塊，而是用 BER 畫任意角度的四邊形（不受模型 22.5° 的限制）；柱子本身照樣是 16 邊形。
- **升級**：Air Net＝頂部一張青色網；Solar Shield＝頂部一張橘黃色半透明遮陽頂；High Walls＝玻璃牆加高到 4 格。現有的 `air_net_projector`、`solar_shield` 方塊保留註冊名，改成「裝在圍欄柱上」的升級件。

### 3.2 範圍形狀
| 模式 | 定義 | 限制 |
| :-- | :-- | :-- |
| 多邊形 | 3～12 個頂點，任意角度（含斜邊），可以是凹多邊形，不可自交 | 每邊 ≥ 2 格；面積上限依圍欄等級（見下） |
| 圓形 | 圓心＋半徑 | 半徑上限依等級（見下）；柱子沿圓周每 30°（或弧長 ≤ 3 格）一根，牆是弦 |

**面積上限（使用者已決定）**：**T1 7×7、T2 11×11、T3 15×15**，對齊 7×7 地塊。多邊形面積上限 49／121／225 格²，圓形半徑上限 4／6／8.5 格（面積相近）。
`RanchZoneTier` 的半徑已在本分支改成 3／5／7（原本 2／4／6），同步修改 GameTest `testRanchDevicesAndRefinery` 的斷言（初始半徑 2 → 3）與圖鑑說明文字。

### 3.3 怎麼拉（擴充現有的 `RanchZoningToolItem`）
- **新增頂點**：手持規劃工具，對地面右鍵＝在準星位置加一個頂點；預設吸附到 0.5 格格點，按住潛行＝不吸附（可以拉出任意斜角）。
- **拖曳頂點**：對著現有的柱子按住右鍵拖動，放開即確定；拖曳時即時顯示半透明的預覽牆，不合法（自交、太短、超過面積）時預覽變紅並顯示原因。
- **刪除頂點**：潛行＋左鍵柱子。
- **圓形模式**：滾輪切換模式，右鍵放圓心、再拖出半徑。
- **完成**：點回第一根柱子＝封閉；封閉後才生效。
- 原本「對著裝置右鍵綁定、再點角落設定長方形」的操作保留，等於快速建立一個長方形。

### 3.4 真的擋住史萊姆（伺服器邏輯）
- 範圍存在 `ZoneSavedData`（每個維度一份）：形狀、頂點或圓心半徑、牆高、升級清單，並以區塊建立索引。
- **阻擋**：史萊姆每 tick 移動前，檢查「這一步的水平位移線段」是否穿過任何一段牆（牆往外加厚史萊姆的半徑）。會穿過且史萊姆腳底低於牆頂，就把水平速度投影到牆的切線方向（沿牆滑動），再加一點往內的反彈（0.1）。圓形用距離判斷。
- **跳過牆**：照 SR2 的規則，牆高 2 格時，跳得夠高的史萊姆（例如 Cotton 的高跳）可以越過；裝了 High Walls（4 格）就越不過。
- **Tarr 也會被擋（使用者已決定）**：Tarr 和一般史萊姆一樣不能穿牆，但仍然可以吃掉牆內的史萊姆（只要自己在牆內）。
- **不擋的東西**：玩家、物品、晶粉、雞；剛被真空槍射出的史萊姆在 1 秒內可以穿過（SR2 可以把史萊姆射進圍欄）。
- **升級件與範圍的連動**：升級塔（收集器、餵食器、音樂盒）放在範圍內或邊上，自動掛到該範圍；Air Net、Solar Shield 的作用範圍就是這個多邊形或圓形。
- **相容舊存檔**：現有 `DynamicZoneBlockEntity` 的長方形範圍（`radiusX`、`radiusZ`）載入時自動轉成 4 個頂點的多邊形。

## 4. 貼圖（minecraft-texture-crafter 技能）

### 4.1 共用材質庫（`docs/art_spec_v7/machines/textures/`）
| 貼圖 | kind | 用途 |
| :-- | :-- | :-- |
| `cream_panel` | chiseled | 米白塑膠面板（斜面外框、上亮下暗的柔和像素簇、四角螺絲） |
| `cream_stave` | planks | 圓柱用的米白直條紋（貼圖畫成橫向 4 列，模型 UV 轉 90°） |
| `navy_panel`／`navy_vent` | chiseled | 深藍面板（內凹板）／通風槽 |
| `metal_band` | planks | 金屬環帶（鉚釘錯開） |
| `lime_light` (+glow) | chiseled | 萊姆綠燈條 |
| `glass` | chiseled | 窗玻璃（半透明、斜向高光） |
| `screen` (+glow) | chiseled | 青色螢幕（資料列＋萊姆綠指示條） |
| `port_ring` (+glow) | chiseled | **功能口**：萊姆綠凸環＋深色凹洞（凹洞的光影和凸環相反） |
| `window_frame` | chiseled | 米白圓框觀察窗 |
| `market_tile` | chiseled | 價格看板格 |
| `feeder_panel` | chiseled | ＋／O 圓鈕面板 |
| `speaker` | chiseled | 喇叭（同心環逐階加深） |
| `pod_window` | chiseled | 寶藏艙彩虹窗 |
| `corral_post` (+glow) | chiseled | 圍欄柱（藍色＋萊姆綠燈條） |
| `barrier_glass` | overlay | 圍欄玻璃牆 |
| `garden_rail_top`／`garden_rail_side` | chiseled | **菜園欄杆**：頂面（上下倒角＋藍螺栓；框取 v 4–12，沿 z 的框 UV 轉 90°）／側面（上緣亮線＋凹槽；框取 v 0–5） |
| `garden_dome_side`／`garden_dome_front` (+glow)／`garden_dome_top` (+glow) | planks／chiseled／chiseled | **投放圓頂**：側面上白下藍的橫帶（16 邊形每面只看得到 ~4 px）／正面深色凹口＋萊姆綠齒輪＋藍帶向上箭頭／頂蓋米白＋對角兩顆黃燈 |
| `nutrient_soil`／`nutrient_soil_side`／`nutrient_overlay` (+glow)／`nutrient_crystal` | block／block／overlay／block | **營養土**：耕地底圖／側面土層／營養粉末 overlay／平躺 3D 碎晶的材質（已放進資源目錄） |

所有圓形（功能口、窗框、喇叭、按鈕）都用數學圓逐列取像素，中心放在像素交界，左右上下完全對稱、階梯長度單調變化（技能 A-2 第 4 條的無鋸齒曲線）。

### 4.2 營養土（參考原版耕地＋營養粉末 overlay＋平躺的 3D 碎晶）
![營養土 3×3](../art_spec_v7/machines/previews/nutrient_soil_patch.png)

- **顏色往原版靠**：土色介於原版 `farmland_moist`（V 20–43%）與 `dirt`（V 35–73%）之間的深棕（V 19–62%），只保留一點 SR2 的暖橘（H 25°）。
- **模型**（`models/block/nutrient_soil.json` 10 個元素、`nutrient_soil_alt.json` 9 個元素）：
  1. **底圖**（同原版耕地）：頂面 `nutrient_soil.png` 是耕地犁溝（每 16 px 兩道、各自逐列錯開 ±1 px，同一偏移最多連續 3 列）；側面／底面 `nutrient_soil_side.png` 是壓實土層＋一小段淡淡的橫向細裂紋（依使用者要求去掉縱向深色塊；從通過檢核的候選裡挑對角偏斜度最低的一張，避免斜條紋）。
  2. **營養粉末 overlay**（照原版草方塊：同尺寸的第二個元素）：`nutrient_overlay.png`，5 道細碎的斜向青色粉末（不是方塊），`render_type` 為 `minecraft:cutout`。粉末不跨越方塊邊界（座標 1–14）。
  3. **平躺的 3D 碎晶**（使用者要求：不要小石子、以碎晶為主、碎晶平躺、靠近貼圖上的碎晶位置）：每道粉末旁一根橫放的細長晶柱（長 2.2–3.0、寬 1.0、高 0.75 px，貼著土面），順著粉末的斜向（對齊到 22.5° 倍數），往旁邊偏 0.7 px 讓粉末從旁露出來；部分晶柱沿長軸翻滾 ±22.5°，半數帶一段夾 45° 的短旁枝。貼 `nutrient_crystal.png`。
     - 位置怎麼對齊：`paint_textures.py` 畫 overlay 時把每道粉末的中心與方向寫進 `textures/nutrient_overlay_flecks.json`，`build_machines.py` 讀這份資料放碎晶，兩邊用同一份資料，不會各自亂數。
     - 每個面從材質的不同位置取「和面一樣大」的小窗，不拉伸；旋轉用原版 26.3 的多軸 `rotation {x, y, z}` 寫法，角度都是 22.5° 的倍數。
- **避免重複**：兩種擺法（位置相同，長度、翻滾、旁枝不同）× 方塊狀態隨機轉 180°（`blockstates/nutrient_soil.json` 的 4 個隨機變體）。整個模型一起轉，碎晶和粉末始終對齊；只轉 180°，犁溝方向才不會亂掉。
- **發光層** `nutrient_overlay_glow.png` 已畫好但沒有接進模型；要讓營養粉末夜晚微亮時再接。
- 檢核：底圖、側面、overlay、碎晶材質各自 18 項全部 ✅，「底圖＋overlay」合成圖也要全部 ✅ 才採用。模型 JSON 已檢查：座標都在 −16～32、UV 在 0～16、旋轉角都是 22.5° 的倍數。
- 待進遊戲確認：同時有傾斜與 y 旋轉的元素，遊戲套用兩者的先後順序在這裡沒辦法驗證；順序相反時，翻滾的晶柱會和預覽略有不同。
- 舊檔可用 `git show 9e0a423:src/main/resources/assets/mcslime/textures/block/nutrient_soil.png` 還原。

### 4.3 檢核結果與檢核工具
- **32 張全部 ✅**：18 項檢核零 ❌、零 ⚠️。每張的檢核預覽圖在 `textures/audit/`。
- 技能附帶的 `inspect_vanilla_texture.py` 和參考手冊**不在這台機器上**（技能資料夾裡只有 SKILL.md），所以我依 SKILL.md 寫明的規則與門檻重新實作了 `tools/texture_audit/inspect_texture.py`，並用原版 26.3 的貼圖校準（鐵塊、銅塊、石英、觀察者、合成器、玻璃、平滑石、耕地、泥土）。原版本身也會跳幾個警告，符合技能說的「規則比原版更嚴」。
- 我自己的實作有兩處和 SKILL.md 字面不同，特此說明：
  1. **色階分組**：同一張貼圖裡有多種材質時（例如青色螢幕在深藍外框裡），只看色相會把兩種材質串成同一條色階。我改成「像素實際相鄰、色相差 ≤34°、明度差 ≤0.22 才算同一條」，對應技能說的「每種材質各算一條」。
  2. **中性色的冷暖**：低彩度材質（米白）的暗部往紅紫偏也算「往冷」（技能的暗部規則本來就包含往紫）。
- 原版 JAR 是從 Mojang 官方下載的 26.3 client，只放在暫存區當參考，**沒有**提交進 repo。

## 5. 技術架構（給 Antigravity）

### 5.1 多格機器
- 一台機器 = 1 個控制方塊（有 `FACING`、BlockEntity）＋若干部件方塊（3 個 `IntegerProperty` 記錄相對格位，不需要 BlockEntity）。
- 放置：先依玩家朝向旋轉佔地，檢查所有格子都可取代，被擋就不放並在擋住的格子顯示紅框；破壞任一格整台移除、只掉一個物品；活塞推不動。
- 選取框畫整台機器的外框。部件方塊的互動一律轉給控制方塊，附上點到的局部座標，對照 `machines.json` 的互動點。

### 5.2 模型（16 邊形是旋轉元素，不能逐格切）
- 旋轉過的元素不能被切成每格一塊，所以改成「**整個元素歸屬給某一格**」：Minecraft 模型座標允許 −16～32 px，也就是以某一格為中心、前後左右上下各延伸 1 格。
  - **3×3×3 以內**（精煉爐、升級塔、寶藏艙、灑水器）：整台模型掛在中央那一格（精煉爐是中層正中央），一個 JSON 模型就裝得下。
  - **晶粉市場（5×2×4）、菜園（7×7）**：元素依位置分給 2～4 個部件格，每格的模型只含完全落在它 −16～32 範圍內的元素。
- **發光**：發光層用同一組元素再畫一次發光貼圖，搭配 NeoForge 元素級的光照覆寫（`neoforge_data` 的 `block_light`／`sky_light` = 15）。實作時請以 26.3 版文件確認欄位名稱。
- **大於 16 px 的面**：`machines.json` 為了易讀，保留整面；匯出時請切成 ≤16 px 的元素（或換成同密度的 32×32 貼圖），不要拉伸。
- **只有會動的部分用 BER**：精煉爐窗內資源、螢幕捲動、晶粉看板翻牌、寶藏艙斜紋流動、喇叭彈動、灑水噴頭旋轉，以及圍欄牆（任意角度）。

### 5.3 相容性
- 9 台都保留原本的註冊名與功能。已經放在世界裡的舊單格方塊，載入時嘗試長出部件；空間不夠就維持舊外觀，並提示要重新放置。
- 營養土已經直接換掉貼圖，方塊本身不用改。

## 6. 實作順序與驗收
1. 營養土、圍欄等級半徑：已在本分支完成，進遊戲確認即可。
2. 共用材質庫＋圍欄升級塔家族（3 座 1×1×3，最快看到整套風格）。
3. 多格框架（控制方塊＋部件方塊）＋精煉爐、晶粉市場。
4. 圍欄範圍系統：`ZoneSavedData`、規劃工具的拉點與拖曳、牆的阻擋、BER 外觀、Air Net／Solar Shield 改成圍欄升級。
5. 菜園 7×7、灑水器、寶藏艙。

**驗收**
- 圓柱的輪廓沒有階梯鋸齒；頂面沒有風車紋。
- 拉一個有斜邊的五邊形和一個圓形圍欄：Pink 撞牆會沿牆滑動、出不去；Cotton 在 2 格牆時跳得出去、裝了 High Walls 就出不去；玩家可以自由進出；被真空槍射出的史萊姆可以射進去。
- 遊戲內截圖和 `previews/` 的比例、配色一致。

## 7. 待決事項
- 目前沒有阻礙項目。（已決：面積 7×7／11×11／15×15；Tarr 也擋；營養土參考原版耕地。）
