---
name: minecraft-texture-crafter
description: "Minecraft 原版風格（Vanilla-style / Jappa style）材質繪製與色彩學實戰 Skill。當需要為 Minecraft 模組（本專案 mcslime：Slime Rancher 2 模組，NeoForge 26.3；規則源自 The Sift / pysift）繪製、重塑、調整或審查任何物品（Items）、武器工具（如參考原版重錘 mace.png 繪製 sculk_hammer.png）、方塊（Blocks）、礦石、木頭或生物（實體）貼圖，或處理自訂形狀（非立方體）模型的材質拉伸、UV 錯位、混合解析度時必須啟用。整合了：(0) 繪製前材質本質定義與現實／原版雙重參考表（Step 0 Material Brief）、(1) 原版壓縮檔（Loom cache Minecraft 26.3 Client JAR）提取與結構重塑法、(2) Watt 像素色彩學與色相偏移（Hue Shifting）公式、(3) Plantkillable 物品剪影／選擇性外框（Sel-Out）與方塊像素簇（Pixel Clustering）降噪法則、(4) ArtsByKev / MoreByKev 3x3 無縫拼接工作流、(5) Cotufa + Jappa 數值化色盤與原版幾何／拓撲規則（物品高對比色階 vs. 方塊「結構主色＋微紋理副色」雙層色階、反 AI 平塗塑膠感與逐階緩衝橋接、45° 對角主軸、12~14 px 置中留白、木板／磚／雕紋／砂岩／礦石拓撲、環面無縫），18 項自動檢核（--kind 依材質類型），以及 (6) 生物貼圖專欄：用原版 26.3 生物量測校準的畫法（box UV 展開、遊戲自動打光不畫左上光源、每材質 3~5 色、毛皮／甲殼／皮膚筆法、眼睛、發光層、熱帶／寒帶氣候變體、升級舊貼圖流程）與 inspect_mob_texture.py 檢核。"
---

# 🎨 Minecraft 材質繪製與原版參考實戰 Skill (`minecraft-texture-crafter`)

本 Skill 是製作 **Minecraft 原版風格（1.14+ Jappa Style）** 物品、方塊與生物材質的最高準則。所有材質創作都必須同時兼顧 **「現實物理特性（Real-World Material Logic）」**、**「原版基準骨架（Vanilla Archive Reference）」** 與 **「像素色彩學（Hue Shifting & Value Contrast）」**。

> [!NOTE]
> **本專案（mcslime）在地化說明**：命名空間是 `mcslime`，貼圖在 `src/main/resources/assets/mcslime/textures/`，模型在 `.../models/`。
> 本模組大量使用**非立方體模型**（細樹幹、3D 水果、設施多方塊、巨蛋、寶藏艙）與 **64×64／圖集貼圖**，材質最常見的問題不是色盤，而是**拉伸與混合解析度** —— 先看 **工法 G**；圓形、弧形、斜面零件照 **工法 G-2** 用斜放元素做。
> 文中提到的 `tools/...`、`pysift`、Sift 生態域，是規則來源專案 The Sift 的範例，本專案沒有這些檔案；本專案的繪圖腳本放在 `docs/art_spec_v7/<類別>/`（例：`facilities/paint_atlases.py`、`facilities/fix_model_uvs.py`、`slime_tex/paint_slime_textures.py`）。

> [!IMPORTANT]
> 完整理論與 Blockbench 無縫技巧請隨時參閱同目錄下的參考手冊：
> [`references/texture_art_handbook.md`](references/texture_art_handbook.md)
>
> **畫生物（`textures/entity/`）時改看生物專欄**：[`references/mob_texture_guide.md`](references/mob_texture_guide.md)（工法 F）。生物貼圖的光源、外框、單點像素與色數規則和方塊、物品**不同**，第二～四步的方塊物品門檻不要直接套用。

---

## 第零步（Step 0）：繪製前強制設定 ——【材質本質定義與現實／原版雙重參考卡】

**在動手寫任何像素生成代碼或繪製畫布之前，你必須先明確回答並向使用者（或在筆記中）輸出以下 4 點【繪製前設定卡（Material Brief）】。** 嚴禁在沒想清楚「這是什麼物質、現實中長怎樣」的情況下直接套用濾鏡或盲畫：

### 📋 【繪製前設定卡（Material Brief）】必填四問
1. **這個方塊／物品是什麼？（Identity & Lore Role）**
   - **定位與用途**：它是自然地層岩石、腐化生物組織、加工建材（磚／拋光／木板），還是特定階級（Tier）的武器／法杖／飾品？
   - **所屬環境與氛圍**：它位在哪個生態域或深度（如：表層風化沙岩、幽匿深淵層、靈魂柳木林、紫龍晶礦脈）？這決定了它的**環境光色溫**與**共通暗部（Shared Dark）**。
2. **它具備什麼物理與視覺特性？（Physical & Surface Properties）**
   - **軟硬度與肌理走向**：是堅硬致密、薄層劈理（Foliated）、柔軟多孔、黏稠有機，還是纖維交織？
   - **反光特性與明度策略（Specular & Contrast Strategy）**：
     - **高反光／金屬／結晶體**（如紫龍晶、靈魂錠、重錘金屬核）$\rightarrow$ **極高明度對比（High Contrast）**，亮部直逼最亮階、亮暗緊鄰，加入斜向高光條紋（Specular streaks）。
     - **啞光／粗糙岩石／風化沉積岩**（如篩石、頁岩、沙岩）$\rightarrow$ **柔和窄明度跨度（Soft & Narrow Contrast）**，集中於中間調，禁止刺眼單點高光，以 2~6 像素的**像素簇（Pixel Clusters）**表現凹凸。
     - **有機／角質／木材／布料**（如幽匿骨刺、真菌、靈魂柳木、皮革）$\rightarrow$ **溫潤漸層過渡**，以長條或纖維狀像素群表現紋理。
     - **自發光／能量核心**（如靈魂火、幽匿青藍晶核）$\rightarrow$ 遵守 **80% 低飽和基底 + 20% 高飽和焦點** 的互補色／冷暖對比原則。
3. **它可以參考現實世界的什麼物質？（Real-World Analogues）**
   - 必須指出 **1 ~ 2 種現實世界的礦物、岩石、生物組織或器物** 作為紋理結構依據：
     - *範例 1（`charoite` 紫龍晶）*：參考現實西伯利亞**查羅石（Charoite）**——特徵是漩渦狀、纖維交織的紫羅蘭絲絨光澤，夾雜深紫黑霓輝石脈紋，絕非單純把紫水晶（直線晶柱）換色。
     - *範例 2（`shale` / `schist` 頁岩／片岩）*：參考現實**沉積頁岩與雲母片岩**——特徵是水平或微傾的薄層狀劈理（Bedding / Foliation），像素簇必須呈扁平長條層疊，而非鵝卵石般的圓塊。
     - *範例 3（`sculk_hammer` 幽匿重錘）*：參考現實**中世紀破甲戰錘（Flanged Warhammer）**結合**深海生物幾丁質外骨骼／鯨骨（Chitin & Whalebone）**——中心為沉重深青金屬與能量核，兩側護翼則是具彎曲尖角、啞光鈣質色澤的古生物外骨骼骨刺。
4. **它對應的原版（Vanilla）基準材質是哪一張？（Vanilla Structural Anchor）**
   - 明確列出從原版壓縮檔提取的 1~2 張基準貼圖（如 `item/mace.png`、`block/deepslate.png`、`block/cobblestone.png`），說明**借鑑其什麼比例／密度**，以及**如何根據上述現實特性改造其結構**（嚴禁只改顏色不改結構！）。

---

## 第一步（Step 1）：定位並提取原版材質壓縮檔（Vanilla Archive Extraction）

本專案（NeoForge ModDevGradle）的 Minecraft 26.3 原版材質與模型在下列 **Client JAR**（標準 ZIP 格式）中，檢核腳本會依序自動尋找：

0. **本專案（mcslime / NeoForge）**：
   - `build/moddev/artifacts/minecraft-patched-26.3.0.118.jar`（主專案根目錄；在 git worktree 裡腳本會自動往上找主專案的 `build/`）
   - `~/.gradle/caches/neoformruntime/artifacts/minecraft_26.3_client.jar`
   - 內部貼圖路徑：`assets/minecraft/textures/{item,block,entity}/<name>.png`；原版模型在 `assets/minecraft/models/`
1. **Fabric 專案的路徑（規則來源 The Sift 用；本專案沒有）**：
   - `.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-clientOnly-*/26.3/minecraft-clientOnly-*-26.3.jar`
   - 實例：`.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-clientOnly-7e9a32a5b8/26.3/minecraft-clientOnly-7e9a32a5b8-26.3.jar`
   - 內部貼圖路徑：`assets/minecraft/textures/item/<name>.png`、`assets/minecraft/textures/block/<name>.png`、`assets/minecraft/textures/entity/<name>.png`
2. **備用路徑（全域 Loom 快取）**：
   - `~/.gradle/caches/fabric-loom/26.3/minecraft-client-only.jar`（或 `minecraft-client.jar`）
3. **SR2 實機參考**：本專案的 SR2 截圖在 `docs/art_spec_v*/references/`（GOAL 鐵律 3：先看 SR2 實機截圖再畫）。

### 🔍 使用內建腳本快速檢視原版貼圖與色盤
在繪製前，執行本 Skill 隨附的檢視與檢核腳本（記得加 `-I` 旗標；Claude Code 用的副本在 `.claude/skills/minecraft-texture-crafter/`，內容相同）：
```powershell
python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_vanilla_texture.py --search ingot          # 找原版貼圖
python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_vanilla_texture.py item/mace.png --kind handheld
```
該腳本會自動從原版 `.jar` 提取貼圖、印出 HSV 色盤軌跡表與 ASCII 明度結構圖，並輸出放大檢核圖至 `build/previews/`。
**先拿原版同類貼圖跑一次**，記下它的色階數、ΔV、色相偏移量，當作這張新圖的目標值。

---

## 第二步（Step 2）：建構像素色盤 —— Watt 色彩學與色相偏移（Hue Shifting）

### 2.1 黃金定律：明度決定結構，色相決定氛圍
- **灰階測試（Grayscale Test）**：將貼圖轉為黑白灰階後，依然必須能清楚分辨立體結構、邊界與凹凸紋理。
- **拒絕純黑與純白**：嚴禁在色盤中使用 `#000000`（純黑）或 `#FFFFFF`（純白）。
- **控制色階數量與「方塊雙層色階架構」（每條材質色階各算）**：
  - **物品（Items）**：每種材質一條，**4 ~ 7 色**（物品在 16×16 圖示下需高對比以凸顯受光面與外框剪影）。複合物品（木柄＋金屬刃）每種材質各算一條。
  - **方塊（Blocks，關鍵反平塗法則）**：每種材質 **5 ~ 8 色**，必須採用 **「雙層色階架構（Two-Tier Palette）」**：
    1. **結構主色階（4~5 色，錨點間 $\Delta V \approx 8\% \sim 14\%$）**：負責岩縫、凹槽、切面斜角與受光亮邊；啞光岩石／沙岩／木材總明度跨度控制在 $\Delta\text{Lum} \approx 0.18 \sim 0.38$（純細沙頂面 $\,0.10 \sim 0.20$），**嚴禁**拉到 $> 0.45$ 的金屬級極端對比。
    2. **微紋理與緩衝副色階（1~3 色，圍繞固有色插入 $\Delta V \approx 2.5\% \sim 6\%$ / $\Delta\text{Lum} \approx 0.03 \sim 0.07$ 的近鄰色）**：用來交織出底材顆粒感並緩衝深縫與亮面。**切勿為了湊「只用 4~5 色且每階 $\ge 10\%$」而刪光微差副色，否則中間調會退化成單色平塗塑膠板！**
  - **禁止無序噴槍平滑漸層（Airbrush）**：每一格都是色盤裡明確定義的顏色；超過 9~10 色無序過渡才會變成模糊照片（Banding）。

### 2.2 色相偏移公式（禁止直線加白加黑 Straight Ramp）
偏移量一律**相對於固有色（Base）**計算，不是把顏色拉到某個絕對色相：
- **🌞 亮部（往暖）**：色相往黃／橘方向轉 **$\Delta H \approx +10^\circ \sim +20^\circ$**，**提高明度（$\uparrow B$）**，**飽和度略降（$\downarrow S$）**，模擬強光洗白。
  $$\text{Highlight} = H_{\text{Base}} + (10^\circ \sim 20^\circ)_{\to \text{黃}} \;+\; S\downarrow \;+\; B\uparrow$$
- **🌑 暗部（往冷）**：色相往藍／紫（紅色系材質可往深紅紫）方向轉 **$\Delta H \approx 15^\circ \sim 30^\circ$**，**降低明度（$\downarrow B$）**；**飽和度依材質反光度調整**：
  - 金屬、寶石、結晶（高反光）：暗部 $S\uparrow$，保持深色仍然鮮明。
  - 啞光岩石、泥土、沙岩：暗部 $S$ 持平或微升，避免髒濁。
  - 有機、木材、布料：暗部 $S$ 微升，偏暖紅褐或紫褐。
  $$\text{Shadow} = H_{\text{Base}} + (15^\circ \sim 30^\circ)_{\to \text{藍紫／深紅}} \;+\; S_{\text{依反光度}} \;+\; B\downarrow$$
- **低飽和（灰系）材質**（石頭、鐵）：色相本身不明顯，改用「亮部帶一點暖灰、暗部帶一點冷灰」的微弱色偏。

| 色階定位 | 色相 ($H$) 變化趨勢 | 飽和度 ($S$) 趨勢 | 明度 ($V$) 趨勢 | 實戰規範 |
| :--- | :--- | :--- | :--- | :--- |
| **極亮點 (Specular)** | Base $+15^\circ \sim +20^\circ$（往黃 / 暖白） | 低 ($\,25\% \sim 40\%$) | 極高 ($\,85\% \sim 95\%$) | 高反光點，切勿使用 `#FFFFFF` |
| **亮部 (Light)** | Base $+10^\circ$（往暖） | 中低 ($\,45\% \sim 55\%$) | 高 ($\,70\% \sim 80\%$) | 左上受光面主色 |
| **固有色 (Base/Mid)** | 材質標準色相 | 中等 ($\,50\% \sim 65\%$) | 中等 ($\,50\% \sim 65\%$) | 決定物體顏色的基準點 |
| **暗部 (Shadow)** | Base 往冷 $\,15^\circ$（青 / 藍 / 紫） | 依反光度（金屬寶石升、岩石持平） | 低 ($\,30\% \sim 45\%$) | 右下背光面，帶環境冷光感 |
| **極暗/輪廓 (Outline)** | Base 往冷 $\,25^\circ \sim 30^\circ$（深藍 / 深紫褐） | 高 ($\,75\% \sim 85\%$) | 極低 ($\,15\% \sim 25\%$) | 外框與深縫，切勿使用 `#000000` |

#### 🌑 深色與黑系材質專項分流（當平均明度 $\overline{\text{Lum}} \le 0.25$ 或平均 $V \le 32\%$ 時強制啟用，詳見手冊第九章）
- **色相軌跡四選一（不強制亮部往 $\,55^\circ$ 黃色偏移）**：
  1. **無彩亮部 $\to$ 冷色深淵**（如 `deepslate`、`basalt`、`dark_slate`）：亮部與中調保持 $S \le 6\%$ 純灰，暗部轉藍紫（$H \approx 190^\circ \sim 285^\circ, S\uparrow$）。
  2. **冷亮反射 $\to$ 暖褐中調 $\to$ 深紅紫暗縫**（如 `blackstone`、`netherite`、`void_stone`）：亮部為冷紫藍灰（$\,215^\circ \sim 315^\circ$），中調轉暖褐，深縫收斂至暗紅紫（$\,310^\circ \sim 360^\circ$ 或 $\,0^\circ \sim 45^\circ$）。
  3. **恆定中高飽和暗色**（如 `nether_bricks`、`dark_oak`）：極低明度（$\overline{\text{Lum}} \le 0.20$）下全程維持 $S \approx 40\% \sim 80\%$ 以保住固有色調。
  4. **深淵底 ＋ 螢光高光**（如 `sculk`）：暗部佔 $>80\%$，亮部往青綠偏移且 $S$ 反向升至 $\,85\% \sim 96\%$。
- **深色明度跨度與面積比**：深色方塊合理總跨度為 $\Delta\text{Lum} \approx 0.11 \sim 0.29$；深色物品相鄰色階允許 $\Delta V \ge 3.5\%$（最多 3 處微過渡）。極暗材質最暗 2~3 階須佔畫布 $\,65\% \sim 85\%$ 面積，最亮高光階控制在 $\le 10\%$ 面積內。
- **極暗區絕對彩度判定**：當 $V < 15\%$ 時，忽略因 RGB 整數步階造成的 HSV 假性 $S=100\%$ 飆升，改以絕對彩度 $C = \frac{\max-\min}{255} < 8\%$ 判定為低彩度過渡。

### 2.3 共通暗部（Shared Dark）與主從配色
- **共通暗部（Shared Dark）**：複合材質物品（如「金屬長柄 ＋ 幽匿錘頭 ＋ 骨刺護翼」）的最暗部應收斂至相近的深海藍或深紫褐色，賦予整體感。
- **80 / 20 互補焦點法則**：魔法或核心道具使用互補色時，維持 **80% 低飽和基底色 + 20% 高飽和發光焦點**。

### 2.4 數值化色盤規則（Cotufa 標準 ＋ Jappa 方塊雙層校準，檢核腳本 [10]~[14] 與 [18] 會自動檢查）
1. **低飽和中間調橋接（Desaturated Midtone Bridge）**：在暗部與亮部之間放一個**降飽和的過渡色**，或低飽和的互補色（例如紅色色階裡夾一個灰綠中間調），讓顏色有深度又不刺眼。整條色階的飽和度不要一路直線上升。
2. **飽和度上限**：任何顏色都**不要用到 $S = 100\%$**；鮮豔的材質也建議 $S \le 90\%$，發光焦點例外但面積要小（見 80 / 20 法則）。
3. **相鄰色階明度差（Value Contrast —— 區分物品單層與方塊雙層）**：
   - **物品（Items）**：全程相鄰明度差 **$\Delta B \ge 8\% \sim 15\%$**，確保 16×16 物品欄小圖示剪影銳利。
   - **方塊（Blocks）**：**結構主色階**（岩縫、凹槽、切面斜角、受光亮邊）相鄰相差 **$\Delta B \approx 8\% \sim 14\%$**；但**必須保留 1~3 個 $\Delta B \approx 2.5\% \sim 6\%$（$\Delta\text{Lum} \approx 0.03 \sim 0.07$）的微紋理／緩衝副色階**（詳見手冊第八章）。若方塊每兩色都拉開到 $\ge 10\%$，中間調只剩單一純色，會產生嚴重的「平塗塑膠感」與「色塊硬切感」！
4. **像素簇明暗與反平塗上限（Cluster-Based Shading & Anti-Flatness）**：明暗用 **2~6 px 的像素簇**表現，禁止單像素雜點、禁止棋盤格混色；方塊最大單一顏色佔比不得超過 **50%**（自然岩石／碎屑岩建議 $\le 40\%$），禁止出現大面積毫無微肌理的單色死區。
5. **原版不一定符合**：用原版校準時，原版的泥土、木板、蘋果幾乎沒有色相偏移，鐵錠也沒有留白。這些規則**比原版更嚴**，是本專案新畫貼圖的標準；改舊圖時以「不比原版差」為底線。

---

## 第三步（Step 3）：依材質類型選擇實戰工法

### 工法 A：物品與特殊武器 ——「重錘 (`sculk_hammer`) 式原版骨架剖析 ＋ 現實特徵重塑法」
適用於：所有自訂武器、工具、法杖、護符、核心道具（如參考 `item/mace.png` 製作 `sculk_hammer.png`）。

1. **提取原版基準骨架**：
   - 從原版 JAR 提取同類道具（例如重錘提取 `item/mace.png`、劍類提取 `item/netherite_sword.png`），觀察其**對角線握柄軸線**（左下 `(0,15)` 至右上）、**重心比例**與**握柄粗細**。
2. **剪影優先（Silhouette First）與現實結構改造**：
   - 根據 Step 0 的現實參考物改造外型輪廓，讓縮小到 $\,1\times$ 物品欄大小時一眼就能與原版區分（例如 `sculk_hammer` 在錘頭左上與右下兩側加上向外張開的**幽匿古生物骨刺 `#D8E0A8` ~ `#8A9668`**，中心嵌入**青藍能量核**）。
   - **消除鋸齒（Jaggies）**：確保外框斜線與曲線呈平滑規律階梯（如 `1 -> 1 -> 2 -> 2 -> 3`），禁止出現突兀的 `1 -> 3 -> 1` 跳躍。
3. **左上角光源（Top-Left Light Source）與材質分區上色**：
   - 左上緣受光、右下緣背光。
   - 金屬與晶體區採用**高對比 + 斜向高光條紋**；骨質、木柄與皮革採用**柔和過渡**。
4. **選擇性外框（Selective Outlining / Sel-Out）與邊角破框**：
   - **嚴禁死黑外框**！外框必須使用該部位材質最深色階（冷偏），**1 px 寬**。
   - **外框跟隨受光**：左上受光側的外框明度比右下背光側外框**亮一階**，最暗的外框在右下角。
   - **邊角破框（Corner Softening）**：在骨刺尖端、刀刃頂點或轉角處，適度移除最尖端外框像素或以次暗色柔化，消除死硬貼紙感。
5. **材質專屬高光（Material-Specific Highlights）**：不要每種材質都只畫一圈邊緣亮光。
   - **寶石／結晶**：內部畫刻面（facet）——左上一小塊亮面＋對角另一側的反射亮點（折射感），中間保留飽和的固有色。
   - **金屬**：沿著物體長軸畫**拉長的異向性光澤（Anisotropic Sheen）**，1 px 寬、3~5 px 長的高光條，平行於刃身或錠的長邊。
   - **木柄、皮革、布料**：沿纖維方向的 1×2~1×3 px 暗紋，高光柔和不刺眼。

#### A-2 原版物品幾何與剪影規則（16×16 Jappa 標準，檢核腳本 [15]~[17]）
1. **45° 對角主軸（手持工具、武器，`item/handheld`）**：
   - 握柄與刃身嚴格沿主對角線 **$y = 15 - x$**，從左下 $(0,15)$ 到右上 $(15,0)$。
   - 斜線一律 **1:1 階梯**（每往右 1 格就往上 1 格）；主軸和刃緣**禁止 2:1 或不規則的階梯**。
   - **護手（Crossguard）與鎬頭**以 $y = 15 - x$ 這條軸**左右對稱**。
2. **置中範圍與留白（一般物品，`item/generated`）**：食物、錠、寶石、染料、藥水等，主體放在中央 **12×12 ~ 14×14** 的範圍內，四周保留 **1~2 px 透明留白**。
3. **金屬錠原型（Ingot Archetype）**：用 **2:1 斜率**（每橫走 2 px 升 1 px）做出類等角視角，分成 **3 個面**：頂面（最亮）、左側短斜面（中間調）、右下長側面（暗）。
4. **無鋸齒曲線（Jaggie-Free Curves）**：曲線的階梯長度要**單調變化**，例如 **4 → 2 → 1 → 2 → 4**；不要長短段隨機交錯（如 1 → 3 → 1）。
5. **外框角對角相接（Corner-Touching Outlines）**：曲線和斜線上的 1 px 外框以**對角相接**；**嚴禁 2×2 的 L 形實心轉角（Doubled Corners）**，轉角內側多出的那一格要拿掉。

### 工法 B：自然方塊與建材 ——「Plantkillable 像素簇降噪 ＋ ArtsByKev $\,3 \times 3$ 無縫四部曲」
適用於：岩石、地層、鵝卵石、磚塊、木板、沙土、樹皮。

1. **消滅孤兒像素（No Orphan Pixels）與像素簇技法（Pixel Clustering）**：
   - **嚴禁隨機單像素噴點（Pixel Noise）**！
   - 將 2 ~ 6 個同色階像素聚集成**像素簇（Cluster）**，依 Step 0 的現實岩石肌理決定簇的形狀（例如：鵝卵石用圓塊簇、頁岩／板岩用水平薄層簇、查羅石用漩渦纖維簇）。
2. **對比度收斂與視覺重量均衡（消除 Grid Effect）**：
   - 方塊明度跨度要比物品更窄、更柔和，且 $\,16 \times 16$ 四個象限的視覺重量必須均衡，避免大面積平鋪時產生井字網格或重複斑點。
3. **無縫繪製四部曲 SOP（所有座標強制使用 `(x % 16, y % 16)` 環繞映射）**：
   - **Step 3.1 鋪設底色與暗部網格（Base & Grout）**：用**第二暗色**鋪底，再用**最暗色（冷偏）**畫出自然跨越 $\,16 \times 16$ 邊界的半封閉不規則縫隙網格（禁止畫出筆直十字線，也禁止在平塗底色上只畫零散漂浮短橫線）。
   - **Step 3.2 編織雙／三色微肌理主體（Blocking in Multi-Tone Grain Clusters）**：用 **2~3 個微差中間調（$\Delta\text{Lum} \approx 0.03 \sim 0.06$）** 交織填滿每個石塊／平整切面內部，徹底消滅 $\ge 4 \times 5$ 的單色平塗死區（即便是 `cut_*` 切製石或 `chiseled_*` 雕紋背景板也必須有微差砂粒斑駁！）。
   - **Step 3.3 植入左上角光影與逐階緩衝（Top-Left Lighting & 1-Step Cushioning）**：在**每一顆像素簇的左上緣**畫上**亮部色階（暖偏）**（最亮點必須托在次亮簇上，不可孤立漂浮在底色裡造成雪花麻點）；在**右下緣（緊貼深色縫隙內側）**必須補上 $\,1\text{ px}$ **次暗緩衝色階**，嚴禁最深裂縫直接裸露切割亮色底面或直接撞擊極亮高光！
   - **Step 3.4 $\,3 \times 3$ 與遠景檢視（Zoom-Out Inspection）**：觀察 $\,3 \times 3$（$\,48 \times 48$）與 $\,4 \times 4$（$\,64 \times 64$）平鋪陣列，打散任何看起來像「一排眼睛／笑臉／重複橫虛線」的搶眼結構。
4. **巨觀與微觀平衡（Macro vs. Micro）**：一定要縮小看平鋪的整體效果（巨觀），雜紋分布要讓整面牆看起來是具顆粒體感的自然建材，既不能是滿滿的高對比雪花雜點，也不能是死平光滑的塑膠色塊。

#### B-2 原版方塊結構拓撲（`textures/block/`，檢核腳本 `--kind` 對應的 [15]~[18]）
1. **木板（`--kind planks`）**：垂直分成 **4 列，每列 4 px 高**（$y \in \{0..3, 4..7, 8..11, 12..15\}$），每列底部一條較暗的接縫；**上下兩列的直向接頭錯開**；木紋用水平 **1×3 ~ 1×6 px** 的像素簇。
2. **磚與瓷磚（`--kind bricks`）**：每層 **8 px（2 層）或 4 px（4 層）** 高，**相鄰兩層橫向錯開 50%（8 px）**；每塊磚**左上邊緣提亮**，**右下的灰縫加暗**。
3. **雕紋與切製／金屬方塊（`--kind chiseled`）**：外圍一圈 **1 px 斜面邊框**（$x=0$、$y=0$ 亮；$x=15$、$y=15$ 暗）；中央 **14×14** 至少**一軸（最好兩軸或四軸）鏡像對稱**。石質雕紋／切製內板須保留 2~3 色微差砂粒斑駁，浮雕凹槽轉角須有次亮／次暗緩衝倒角。
   - **雕紋方塊一定要有頂底面**（和側面不同，和**平滑版**一樣，照原版雕紋砂岩＝平滑砂岩的頂面）：模型用 `minecraft:block/cube_column`，`side` 是雕紋貼圖、`end` 是該石材平滑版的貼圖；沒有平滑版的石材，用 `tools/texture_pipeline/chiseled_tops.py` 依石磚色階畫一張平滑風格的 `<雕紋貼圖>_top.png`（平整石面＋1 px 斜面外框）。`building_sets.py` 新增石磚組時會自動這樣做。
   - **雕紋圖騰必須是該生態域代表生物的頭像**（如同原版雕紋砂岩刻的是沙漠的苦力怕臉）。本專案用 SR2 該區最具代表性的史萊姆或 Gordo 的臉（例：Rainbow Fields＝Pink、Ember Valley＝Boom、Starlight Strand＝Honey／Flutter、Powderfall Bluffs＝Saber、Grey Labyrinth＝Twin／Sloomber），左右對稱，抓 2~3 個辨識特徵（耳朵、角、王冠、眼睛）就好。The Sift 的生態域對照表見規則來源專案。
4. **沉積岩／砂岩五件套（`top` / `side` / `bottom` / `cut` / `chiseled`）**：`top` 用窄跨度（$\Delta\text{Lum} \approx 0.11 \sim 0.18$）全柔和砂粒簇；`side` 上方 $y=0..3$ 為水平壓實頂蓋層、下方 $y=4..15$ 為半封閉圓潤碎屑岩塊網格；`bottom` 為滿版無高光粗糙碎屑岩塊（詳見手冊 8.3 節）。
5. **礦石嵌入（`--kind ore --base <原石>`）**：**外圍 1~2 px 保留原石的原樣**（平鋪時才不會露出礦石的接縫）；礦簇放在**中央 12×12**，每個礦簇**正下方加 1 px 的深色原石陰影**，讓礦物看起來嵌在岩石裡。
6. **環面無縫（Torus Wrapping，石頭、泥土、樹葉等自然方塊）**：越過 $x=15$ 的像素簇要從 $x=0$ 自然接回來，$y$ 方向也一樣；**不要有超過 4 px 的筆直水平／垂直邊界**，平鋪後會變成明顯的格線（木板、磚、雕紋的縫是刻意的直線，不在此限）。
7. **石材建材家族（每種石頭升級時一起做）**：
   - **石磚系列的磚形一律從原版 `*_bricks` 挑一種當骨架**（stone／deepslate／polished_blackstone／cinnabar／sulfur／tuff／quartz／end_stone／mud／nether／red_nether／bricks／resin／prismarine，共 14 種，歸成 5 種骨架）：依石材硬度與現實參照物選一張，只借層高、磚寬、錯縫、灰縫，色階與微紋理重畫。裂紋、苔蘚版與石磚的半磚／階梯／牆都沿用挑好的那一張。
   - **`*_tiles`、`polished_*`、`smooth_*`、`chiseled_*` 也從原版同類方塊挑**，依現實參照物決定做不做、用哪一款（例：板岩才做 `deepslate_tiles` 式板岩瓦；有礦物顆粒的岩石用有框的 `polished_granite` 式，層狀或極細粒岩用無框的 `polished_deepslate`／`polished_blackstone` 式；玄武岩的平滑用 `smooth_basalt` 式）。
   - **完整清單、量測數據、5 種骨架與每種 Sift 石材的建議對應，見 [`references/vanilla_building_patterns.md`](references/vanilla_building_patterns.md)**（對照圖 `vanilla_building_patterns.png`）。
   - **每個方塊都要有衍生方塊**：本體、石磚、裂紋石磚、磨製、磚瓦、裂紋磚瓦、平滑都要有**半磚、階梯、牆**（原版沒有的形式，例如裂紋磚的半磚，就用其他形式的模型、配方當範本改寫）。只有柱與浮雕石磚不做衍生。
   - 實例（The Sift，本專案沒有）：虛黑岩家族 `tools/worldgen/paint_void_stone.py`。本專案目前的石材是 `frozen_stone`、`frozen_stone_bricks`、`icy_glacier_stone` 與 Labyrinth 磚（`labyrinth_*_brick`），做衍生方塊時照同樣原則。

### 工法 C：色階排名／HLS 位移重映射法（Rank / HLS Offset Recoloring）
適用於：已有高品質原版結構（如木門、活板門、告示牌、沙岩家族衍生品），需將原版色階精準轉換為新材質色盤時（The Sift 的 `tools/worldgen/build_soul_willow_wood.py` 是範例，本專案沒有；本專案的重上色例子見 `docs/art_spec_v7/slime_tex/paint_slime_textures.py`）。
- 必須確保目標色盤本身符合 **Step 2 的色相偏移（Hue Shifting）**，而非單純平移 Hue。

### 工法 D：CIELAB 感知空間轉換管線（The Sift 的 `tools/texture_pipeline/recolor.py`；本專案沒有，需要時另寫在 `docs/art_spec_v7/`）
適用於：需要對大量現有貼圖進行感知均勻（Perceptually Uniform）色調轉換與自動對比調整時。
- **專案規定的流程**：`recolor.py scan` → 讓使用者看 `build/texture_pipeline/out/recolor_review.png` 確認 → `apply`。使用者的決定（排除的池、指定參考貼圖、可改的共用貼圖）記在 `tools/texture_pipeline/recolor_overrides.json`，不要寫死在程式裡。
- 手動改 PNG 之後，`verify.py` 會把它列為「外部改的」；這是正常的提醒，不是錯誤。

### 工法 E：本專案（mcslime，Minecraft 26.3 NeoForge）的特殊貼圖
1. **尺寸一律 2 的次方**（16／32／64／128）：非 2 的次方會讓**整個方塊圖集**的 mipmap 降級，遠處所有方塊都變閃。目前違規：`textures/block/giant_egg_*.png`（80×80）。動畫貼圖（例：`slime_sea_still.png` 16×64）高度要是寬度的整數倍。
2. **自訂形狀模型的 UV、密度、圖集取樣** → 全部照 **工法 G**。
3. **可染色貼圖（`tintindex`）畫成灰階**：例如 `rainbow_grass_*`（顏色由 `RainbowGrassColor` 依位置算出），貼圖只負責明暗；灰階的 ΔV 規則照樣適用。
4. **發光層（`_glow` 貼圖、`lightLevel`）**：基底貼圖照常畫完整；發光層**只畫發光的像素**，其餘透明，兩張的發光點位置要對齊（例：`corral_post_glow`、`garden_dome_front_glow`）。
5. **翻轉、旋轉只在模型 UV 處理**，不要另存翻轉過的 PNG。
6. **3D 水果／作物的物品圖示**用 3D 模型本身算繪，不另畫 2D 圖示時，模型的貼圖密度一樣要照工法 G。
7. **用腳本產生貼圖**：腳本放 `docs/art_spec_v7/<類別>/paint_*.py`，寫入 `src/main/resources/assets/mcslime/textures/` 前先備份到 `.texture_backups/<日期>_<任務>/`；已手工定稿的貼圖不要被腳本覆寫（本專案沒有 `art_guard.py`，寫入前自己比對檔案是否被手改過）。

### 工法 G：非立方體模型與材質拉伸 ——「texel 密度統一法」（本專案最常見的問題）
適用於：所有有 `elements` 的自訂模型（細樹幹、樹冠、3D 水果與作物、設施與多方塊、巨蛋、寶藏艙、玩具、手持真空槍），以及用 Java 程式自己畫幾何的方塊實體渲染器（BER）。

**核心觀念**：原版的「像素感」來自**每一面都是 16 texel／格**（1 個模型單位 = 1 px）。顏色畫得再好，只要同一個畫面裡有的面 16 texel／格、有的面 40 texel／格，就會出現「像素大小不一（混合解析度 mixels）」、「被拉長的長方形像素」，看起來立刻不像 Minecraft。
所以**先決定密度，再畫顏色**：

1. **先量（必做）**：
   ```powershell
   python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_model_uv.py                 # 全部模型
   python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_model_uv.py pomegranite --faces   # 單一模型逐面
   ```
   報告每一面的 **texel／格（橫×縱）**，並標出：`拉伸`（< 16）、`擠壓`（> 16）、`不等比`（橫縱不同）、`超出0~16`、`半像素`、`旋轉縮放`、`非2次方`、`找不到貼圖`，以及 **⚠ 同模型混合解析度**。單色取樣面（UV ≤ 1 texel）不算問題。
2. **選一個目標密度，整個模型只用這一個**：
   - **方塊、設施、樹、地形裝飾：16 texel／格**（和周圍原版方塊一致，預設值）。
   - **刻意做高解析度的小物件**（3D 水果、玩具、手持模型）：可以統一用 **32 texel／格**（`--target 32`），但**同一個模型、同一個畫面裡的東西不能混用**，且相鄰的方塊（例如果實掛在樹葉上）要同一個密度。
   - **最不能接受的是非整數倍**（例：27.6、44.3 texel／格）：像素會一格大一格小。
3. **修 UV，而不是縮放貼圖**：
   - 每一面的 UV 寬高 = 面的寬高 ×（目標密度 ÷ 16）×（16 ÷ 貼圖寬度）。16×16 貼圖、目標 16 時就是 **UV 大小 = 面的大小**（1:1，`inspect_model_uv.py --faces` 會印出 1:1 建議 UV）。
   - 批次修方塊模型：`python3 docs/art_spec_v7/facilities/fix_model_uvs.py <模型名稱...>`（保留已 1:1 的 UV 與單色取樣，其餘改成原版自動 UV；跨 16 格的元素先切開，UV 不會跑出貼圖）。
   - **元素尺寸取整數**（from/to 對齊 1 px 格線），否則 UV 一定落在半個像素上（`半像素`）。
   - **旋轉 22.5°／45° 的元素不要開 `rescale`**（會把貼圖拉長 1/cos 倍）；改成把元素做長一點。
4. **要更多細節就加大貼圖，同時保持密度**：例如樹冠需要 32 px 的細節，就讓那一面實際是 2 格寬，而不是把 32 px 擠進 1 格。
5. **圖集（atlas）貼圖**（`incinerator_atlas.png` 512×256、`ranch_atlas.png` 128×64）：每個零件在圖集裡佔的區域 = 零件的面積 × 密度；**圖集上每塊零件之間留 1 px 間隔**，UV 嚴格落在自己那塊裡，否則 mipmap 會把旁邊零件的顏色滲進來。
6. **在非立方體上畫顏色**：
   - 遊戲會替每一面依方向打光（上亮、側暗、下最暗），**不要在 3D 模型的貼圖上畫物品式的左上光源與深色外框**（外框和明暗由幾何與遊戲打光產生），每一面只畫很淡的上亮下暗。
   - 細長元素（6 px 樹幹、管線）的**側面紋理沿長軸方向**，不要把方形紋理壓扁上去。
   - 同一材質跨過多個元素時，**接縫兩側的紋理要接得上**（像生物貼圖的跨面斑紋）。
7. **程式畫的幾何（BER、`SlimeBodyMesh` 等）**：在程式裡用同一個公式算 UV：`u = 世界座標（格） × 16 ÷ 貼圖寬度`，不要把整張貼圖硬套在任意大小的面上（`IncineratorRenderer` 的寫法是範例：每一面 16 texel／格，側面貼圖跨整格平鋪）。史萊姆身體是刻意的平滑果凍材質，不在此限。
8. **驗收**：`inspect_model_uv.py` 對修過的模型零 `拉伸／擠壓／不等比／超出0~16`，且沒有 ⚠ 混合解析度；再進遊戲和原版方塊並排截圖（`MCSLIME_CAPTURE_STAGE=<stage> ./gradlew.bat runClient`，用環境變數，不要寫進 IntelliJ 的 vm args），確認像素大小和旁邊的草方塊一樣。

#### G-2 圓形、弧形、斜面零件一律用「斜放元素」做（使用者規定，2026-12-18）
使用者原話：「不論迷宮還是光影在做物件時都忘記可以用斜的去做」。圓環、拱、弧形門框、圓筒、輪子、錶盤、法蘭、管箍、斜撐、斜屋頂等**任何圓的、弧的、斜的部分**，都用**旋轉 22.5°／45° 的元素**拼出來。
**嚴禁**用直角方塊一階一階往上疊出「階梯狀」的圓或斜線（看起來像樓梯，一眼就是方塊）。

1. **圓環、圓盤（八邊形或十六邊形）**：
   - 用同一組「長條」繞中心軸，以 0°、22.5°、45°、−22.5° 各放一份。每一份是一對平行的長條，或一個十字，兩兩疊起來就是 16 邊形；只用 0°、45° 就是 8 邊形。
   - 長條長度約等於邊長：16 邊形是 `2·R·tan(11.25°) ≈ 0.4·R`，8 邊形是 `≈ 0.83·R`。取整數，再多 1 px，讓相鄰的長條在轉角重疊、不露縫。
   - 方塊模型的 `rotation` 一次只能繞一個軸，`origin` 設在圓心。
   - 實心圓盤：用同樣角度的實心方塊疊，例如一個 0° 方塊加一個 45° 方塊是八角形，再加 ±22.5° 就是 16 角形。
2. **拱、弧形門框、半圓**：
   - 沿著弧一段一段放：每段是一根直條，依它在弧上的位置轉 0°、±22.5°、±45°。
   - 90° 的轉角（例如拱的肩部）至少要有一段 45° 的過渡。
   - 段與段在接點重疊 1 px，不留縫，也不出現直角缺口。
3. **斜撐、斜面**：直接把一根長條轉 22.5° 或 45°。不要用 2～3 個錯開的方塊去「近似」斜線。
4. **技術規則（和工法 G 一致）**：
   - 旋轉元素**不要開 `rescale`**；要更長就直接把元素做長。
   - `from`／`to` 取整數，UV 1:1。
   - 重疊的長條：讓兩個面不共面，避免 z-fighting 閃爍；錯開深度後如果正面看起來像缺口，照第 6 點改成無縫實心片。
   - 同一個物件只寫**一份模型**，四個方向用 blockstate 的 `x`／`y` 轉，不要每個方向各存一份。
   - **程式畫的幾何（BER）**：用 `PoseStack` 依角度旋轉後畫同一根長條，原理相同。
5. **融進牆面，不要貼在表面**：使用者原話「不是僅貼在牆面表面要融入」。
   - 裝在牆上的東西（閘門、閥門、收集器、管座、門框）要嵌進牆裡：牆面開框、退一格、加門柱或法蘭，或讓底座沉進地板。
   - 用的磚、銅帶等裝飾，要和背後的建築屬於同一套樣式。
   - 不要只把一片模型貼在平牆前面。
6. **自己畫出明暗，不要整片單色**（使用者規定，2026-12-18；原話「這些裝飾都缺乏陰影變化」）：
   - **為什麼**：遊戲只依面最接近的軸向打光。22.5° 和 0° 的長條如果朝同一個方向，亮度就完全一樣，再取單一固有色，整個圓盤就像一張平貼紙。所以明暗要**烘焙在 UV 取樣的位置上**。
   - **依位置取色階**：16 邊形或弧段的每一段，取色階條上不同的位置。假設光從左上照來：上方和左上的段取亮階，下方和右下的段取暗階，至少 3～4 階。
   - **做出高低層次**：外環、凹槽、中央凸起分成不同深度，相差 1 px。凹槽用最暗階，凸起的頂面用亮階，朝光那一側的邊緣加 1 px 亮邊。
   - **圓柱和筒身**：沿圓周分成 3～4 個明暗帶，正對光的那一側最亮，背光的那一側最暗，像真實的圓柱。
   - **小凸點**（螺栓、鉚釘）：左上 1 px 亮、右下 1 px 暗。
   - **細長的斜條**：沿長邊一側亮邊、一側暗邊，不要整根只取一個單色。
   - **材質紋理疊在明暗上面**：拉絲、木紋等紋理疊在這層明暗之上，不能把明暗洗平。
   - **避免閃爍的方法**：用深度差 1 px，或讓兩個面不共面，不要靠「整片取單色」來掩蓋 z-fighting。如果錯開深度後，正面看起來像缺口或漏洞，就改成同一深度、無縫的實心片，再用上面的色階畫出明暗。
7. **驗收**：
   - `inspect_model_uv.py` 0 問題。
   - **斜角近照**（不是正面平視）要看得出是圓的，沒有階梯，沒有縫，沒有閃爍。
   - **明暗**：近照裡同一個零件至少看得出 3 階明暗，凹凸讀得出來。白天、夜晚各拍一張。
   - 連同所在的牆面拍一張遠景，確認有融入。
   - 照片先給使用者看。審核時，凡是用階梯拼的圓或斜線都退回。

### 工法 H：新做的 3D 模型 ——「零重疊 UV ＋ 程式版 Screen Space Brush」
適用於：**從頭做或整個重畫**的自訂 3D 方塊、植被、機關、資源點、巨蛋（工法 G 是修既有模型的 UV；新做的模型直接走這一套）。工具：[`tools/ssbrush_baker.py`](../../../tools/ssbrush_baker.py)（numpy＋pillow，`python -I`）。

**為什麼**：在 2D 畫布上替 3D 模型盲畫，轉角會斷、背面會被一起塗到、兩個面共用 UV 時改一面毀另一面。Blockbench 的 Screen Space Brush 之所以好用，是它同時做了三件事：**只塗面向螢幕的面（背向剔除）**、**只塗沒被擋住的像素（深度遮蔽）**、**筆刷平貼在螢幕平面上**（跨過斜面、垂直面、頂面仍是一道連續的筆觸）。`ssbrush_baker.py` 用虛擬相機＋射線遮蔽在程式裡重現這三件事。

**嚴禁**：在 2D 畫布上盲畫新 3D 模型的貼圖、手動讓兩個面共用同一塊 UV（刻意的單色取樣除外）。

1. **白模幾何優先**：模型 JSON 先只寫 `elements` 的 `from`／`to`／`rotation`，不寫 `uv`。元素尺寸照工法 G 取整數；旋轉元素盡量不開 `rescale`（引擎有支援，但會讓該元素密度變成 1/cos 倍）。
2. **剔除＋零重疊打包**：
   - `cull_hidden_faces(cubes)`：移除零面積面，以及被另一個**未旋轉**元素整面貼住的面（不佔 UV、也少渲染）。
   - `pack_unique_uvs(cubes, ppm, pad=1)`：每個可見面一塊獨立 UV，四周留 1 px 間距，貼圖自動取最小的 2 的次方正方形；內建 `owner` 佔用陣列斷言，有任何 1 px 重疊就直接報錯。
   - **`ppm` = 每個模型單位幾個 texel**：`1` = 原版 16 texel／格（方塊、設施、樹、地形裝飾的預設），`2` = 32 texel／格（刻意高解析度的小物件）。同一個模型、相鄰的東西用同一個 `ppm`（工法 G 第 2 點）。
3. **用世界座標著色（轉角天然無縫）**：`ScreenSpaceCanvas` 先把每個 texel 中心 `(i+0.5)/pw, (j+0.5)/ph` 反算成旋轉後的世界座標與法向量，之後：
   - `fill_elements({元素: 顏色})` 逐元素固有色；`fill_vertical_gradient(...)` 依世界 y 漸層；`world_noise(cell, amount)` 依世界座標格子擾動明度，得到跨面接得上的 2~6 px 像素簇。
   - **不要**再畫物品式的左上光源和深色外框（遊戲會依面向打光，見工法 G 第 6 點）；漸層只做很淡的上亮下暗。
4. **局部花紋一律用虛擬相機筆刷**：
   - `screen_space_brush(to_eye, center, p0, p1, radius, rgb, opacity, hardness)`：從 `to_eye` 方向的相機，在螢幕平面上沿 `p0→p1`（模型單位）刷一筆。內建**背向剔除（法向量·視線 > 0.05）**與**Ray-OBB 遮蔽**，不會穿透到背面或被擋住的元素。例：`(0,1,0)` 從正上方刷菌傘亮斑，`(1,0.3,1)` 從 45° 刷傘緣高光。
   - `project_image(img, to_eye, center, half_w, half_h)`：把 SR2 參考截圖的裁切從某個視角正投影到可見面上，當作底稿或花紋。
   - 刷完用 `quantize(levels)` 收斂成有限色階（避免噴槍式平滑漸層，第二步 2.1），再照第二步檢查色相偏移。
5. **輸出與驗收**：
   - `save_png(path)`：輸出前自動做 1 px edge bleed（把每面外圈往間距複製），mipmap 不會從鄰面或透明處滲色。
   - `write_uvs_back_to_model(model, rects, W, H, "mcslime:block/<名稱>", removed)`：UV 依 `px / 貼圖寬 × 16` 換回 0..16，**保留每面原有的 `cullface`、`tintindex`**，刪掉被剔除的面。
   - `render_preview(canvas, path)`：前／後／左／右／頂／45° 等角 6 視角（含遊戲的面向打光）＋ 每塊標「元素編號＋面」的 UV 展開圖。**交付前一定要親自看過**：無接縫斷裂、無上下顛倒或左右鏡像、沒有被塗穿的背面、沒有原版髒噪點。
   - 方向自我檢查：把顏色設成世界座標（`canvas.rgba[..., :3] = pos / 16`）出一張預覽，所有轉角都應該是連續的 RGB 漸層。
   - 最後照工法 G 第 8 點跑 `inspect_model_uv.py` 並進遊戲截圖。
6. **使用者給 Blockbench 白模時**：完整保留他的幾何與旋轉，只做 UV 重排與著色。`ssbrush_baker.py` 讀寫 Minecraft JSON：`.bbmodel` 先在 Blockbench 用「匯出 → Java Block/Item」轉成 JSON 再處理。26.3 的方塊模型**支援三軸旋轉**（`"rotation": {"x": .., "y": .., "z": .., "origin": [..]}`，例：`giant_egg_briar`），引擎照遊戲的順序處理（先 X、再 Y、最後 Z，和 Blockbench 一致）。
   - **動畫貼圖與共用零件貼圖**：用 `.mcmeta` 做動畫的面、或和 BER 共用 16×16 零件貼圖的面，不能併進單張圖集。給這些面一個獨立的貼圖變數（例 `"#anim"`），呼叫 `parse_mc_model(model, skip_textures={"#anim"})`：這些面保留原 UV 與貼圖、不打包也不重畫（仍會參與遮蔽計算），其餘的面照常打包。
7. **六面 UV 軸向表**（u 左→右、v 上→下，和原版預設 UV 一致；自己寫反投影時照這張，最常錯的是 `north` 左右鏡像和 `down` 上下顛倒）：

   | 面 | 局部座標 | 法向量 | 貼圖寬 × 高 |
   | :-- | :-- | :-- | :-- |
   | `north` (-Z) | `(x1-u·dx, y1-v·dy, z0)` | `(0,0,-1)` | `dx × dy` |
   | `south` (+Z) | `(x0+u·dx, y1-v·dy, z1)` | `(0,0,+1)` | `dx × dy` |
   | `east` (+X) | `(x1, y1-v·dy, z1-u·dz)` | `(+1,0,0)` | `dz × dy` |
   | `west` (-X) | `(x0, y1-v·dy, z0+u·dz)` | `(-1,0,0)` | `dz × dy` |
   | `up` (+Y) | `(x0+u·dx, y1, z0+v·dz)` | `(0,+1,0)` | `dx × dz` |
   | `down` (-Y) | `(x0+u·dx, y0, z1-v·dz)` | `(0,-1,0)` | `dx × dz` |

   旋轉（照 26.3 `CuboidRotation`）：`P_world = R·S·(P_local − origin) + origin`。單軸 `{axis, angle}` 是右手法則逆時針；三軸 `{x, y, z}` 是 `R = Rz·Ry·Rx`（先 X、再 Y、最後 Z）。`rescale: true` 時 `S` 是**逐軸**縮放：每個局部軸乘 1 ÷（R·該軸的最大分量絕對值），單軸 22.5° 就是垂直旋轉軸的兩軸 × 1/cos θ、旋轉軸本身不變。
8. **快速試用**：`python -I tools/ssbrush_baker.py demo <白模.json> --out <資料夾> --ppm 1` 會打包 UV、上灰階漸層底色，並寫出模型、貼圖和預覽圖，方便先看 UV 排得好不好。

### 工法 F：生物（實體）貼圖 ——「原版生物量測校準法」
適用於：生物、Boss、生物變體（熱帶／寒帶、幼體）、外層覆蓋與發光層。**完整內容在 [`references/mob_texture_guide.md`](references/mob_texture_guide.md)，動筆前必讀。** 重點：
1. **先看懂 box UV**：一個 `w×h×d` 的盒子從 `(u,v)` 展開成「上／下」一列、「右／正／左／背」一列；1 px = 1/16 格，全身同一密度。臉畫在頭部正面。
2. **遊戲會替每一面打光**：不要畫物品式的左上光源與深色外框；每面只畫很淡的上亮下暗（≤ 0.10），腳底與接縫加 1~2 px 暗帶。
3. **每種材質 3~5 色、整張 10~40 色**（原版中位數約 17）：升級靠筆觸、斑紋、毛流與接縫陰影，**不是靠平滑漸層**（> 48 色就是 AI 噴槍感）。
4. **允許單點亮斑與大面積同色**：原版孤兒像素中位數約 15%、同色相鄰 27~72%；但最大單色 ≤ 35%。
5. **暗部比亮部飽和、色相偏移 10~20°**：棕毛暗部往紅棕；不死、昆蟲、機械生物例外。
6. **斑紋與毛流跨面要接上**；眼睛、嘴、發光層底下的像素與透明輪廓在升級時不動。
7. **氣候變體**照原版豬牛雞：寒帶靠加毛的模型部件（不透明像素多 30~50%），熱帶靠飽和度；寒帶不必整張推藍。
8. 檢核：`python -I scripts/inspect_mob_texture.py <貼圖> --ref <原版生物>`，升級舊圖加 `--compare <原檔>`（輪廓不變、每材質平均色偏 ≤ 10%）。

---

## 第四步（Step 4）：檔案防護與 20 項檢核（Mandatory Verification）

### 4.1 備份與防護規範（Art Guard）
1. **寫入前備份**：覆寫任何 `src/main/resources/assets/mcslime/textures/` 下的現有貼圖前，先備份至 `.texture_backups/<timestamp>_<task>/`。
2. **禁止覆寫受保護手工貼圖**：腳本批次產生貼圖時，先比對目標檔是否已被手工修改（例如和上次腳本輸出不同），是就跳過並列出來。

### 4.2 執行自動化檢核與預覽圖生成
每完成一張或多張貼圖後，**必須執行**本 Skill 的檢核腳本，並用 `--kind` 指定材質類型（決定進階規則）：
```powershell
python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_vanilla_texture.py src/main/resources/assets/mcslime/textures/item/<物品>.png --kind item
python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_vanilla_texture.py <手持工具或武器>.png --kind handheld
python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_vanilla_texture.py <方塊>.png --kind block      # 或 planks / bricks / chiseled
python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_vanilla_texture.py <礦石>.png --kind ore --base block/stone.png
```
`--kind` 可用：`auto`（預設：滿版 = block、透空 = item）、`item`、`handheld`、`block`、`planks`、`bricks`、`chiseled`、`ore`。
**生物貼圖不要用上面的 `--kind`**，改用生物檢核（門檻用原版 32 張生物校準，規則見 `references/mob_texture_guide.md` 第 2、12 節）：
```powershell
python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_mob_texture.py <生物>.png --ref cow/cow_temperate
python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_mob_texture.py <新>.png --compare <原檔>.png --ref wolf/wolf
```
找不到原版 JAR 時，把環境變數 `MC_CLIENT_JAR` 設成 Minecraft 26.3 client jar 的路徑（兩支腳本都會先看它）。
腳本會自動輸出 `build/previews/texture_audit_<name>.png`，你必須用 `read_file` 檢視該圖片，並逐一確認通過以下檢核。

**《繪師隨身 8 點檢核表》**（基本項目）：

- [ ] **1. 灰階測試（Grayscale Test）**：一般材質跨度 $\Delta\text{Lum} \ge 0.22$；深色材質（$\overline{\text{Lum}} \le 0.25$）跨度 $\Delta\text{Lum} \ge 0.11$，黑白灰階下立體結構清晰。
- [ ] **2. 色相偏移檢查（Hue Shifting）**：亮部是否往暖色（黃）偏移並降飽和？暗部是否往冷色（藍/紫）偏移並升飽和？
- [ ] **3. 拒絕純黑純白（No `#000000` / `#FFFFFF`）**：檢核報告是否確認零純黑、零純白像素？
- [ ] **4. 孤兒像素清理（Orphan Pixels Cleanup）**：（特別針對方塊）是否已消除無意義的孤立單像素，整合成 2~6 像素的像素簇（Clusters）？
- [ ] **5. 光源一致性（Top-Left Light Source）**：高光是否統一集中在物體與每個結構簇的**左上方**，陰影集中在**右下方**？
- [ ] **6. 外框柔和度（Sel-Out，針對物品）**：外框是否使用材質深色系而非死黑？左上受光面外框是否比右下亮一階？尖角是否適度破框柔化？
- [ ] **7. 無縫邊界測試（$\,3 \times 3$ Tiling，針對方塊）**：在預覽圖的 $\,3 \times 3$ 平鋪視圖中，跨邊界處是否完全看不出接縫或斷裂直線？
- [ ] **8. 網格效應測試（Zoom-Out Grid Effect，針對方塊）**：在預覽圖的 $\,4 \times 4$ 原尺寸縮小平鋪陣列中，視覺重量是否均勻、無重複刺眼斑點？

**進階規則（Cotufa + Jappa 標準，腳本輸出的 🧭 區塊；⚠️ 要修，ℹ️ 是建議）**：
- [ ] **9. 2 的次方尺寸**：16／32／64；動畫貼圖高度是寬度的整數倍。
- [ ] **10. 每條色階的色數**：物品 3~7（深色物品允許至 8）；方塊 4~8（深色雙色溫方塊允許至 9）。
- [ ] **11. 相鄰色階明度差**：一般物品全程 $\Delta V \ge 8\%$（深色物品允許 $\Delta V \ge 3.5\%$ 且最多 3 處微過渡）；方塊結構主色間 $\ge 8\%$，並允許 1~4 處（深色方塊最多 6 處）$<5\%$ 的表面微紋理／緩衝副色階。
- [ ] **12. 相對色相偏移**：一般材質亮部往暖 $+10^\circ \sim +20^\circ$、暗部往冷 $\,15^\circ \sim 30^\circ$；深色材質符合四大深色軌跡之一（標準深色偏移／無彩亮部→冷淵暗部／冷亮→暖褐暗紅紫雙色溫／濃彩深色或螢光軌跡）。
- [ ] **13. 低飽和中間調橋接、飽和度上限**：中段有降飽和過渡色；排除極暗量化誤差（$V < 15\%, C < 8\%$）後無真實 $S \ge 98\%$ 純色。
- [ ] **14. 禁止棋盤格混色**：沒有 3×3 的兩色交錯。
- [ ] **15.**（物品）**置中 12~14 px、留白 1~2 px**（手持工具除外）／（方塊）**沒有超過 4 px 的環面直線**。
- [ ] **16.**（物品）**沒有 L 形雙角**／（方塊）**木板 4 列、磚塊錯縫、雕紋斜面外框、礦石外圍保留原石**（依 `--kind`）。
- [ ] **17.**（手持）**像素沿 $y = 15 - x$ 主軸**／（雕紋）**中央鏡像對稱，圖騰是該生態域生物的頭像**／（礦石）**礦簇下方有 1 px 陰影**。
- [ ] **19.**（自訂形狀模型）**texel 密度統一**：`inspect_model_uv.py` 無 `拉伸／擠壓／不等比／超出0~16`，同一模型只有一種密度（見工法 G）。
- [ ] **20.**（新做的 3D 模型）**零重疊 UV 與 6 視角預覽**：用 `tools/ssbrush_baker.py` 打包（owner 斷言通過、1 px 間距與 edge bleed），局部花紋用虛擬相機筆刷畫，並親自看過 `render_preview` 的 6 視角＋UV 展開圖（見工法 H）。
- [ ] **21.**（有圓形、弧形或斜面零件的模型）**用斜放元素，不用階梯**：圓環、拱、弧形門框、斜撐都用旋轉 22.5°／45° 的元素拼成，不開 `rescale`。斜角近照看不到階梯、縫隙或閃爍，同一零件看得出至少 3 階烘焙明暗（不是整片單色）。裝在牆上的物件嵌進牆裡，不是貼在牆面上（見工法 G-2）。
- [ ] **18.**（方塊）**反平塗與色階過渡檢核（Anti-Flatness & Soft Transitions）**：最大單一顏色佔比 $\le 55\%$、相鄰像素紋理變化率 $\ge 45\%$，且至少 $\,20\%$ 的異色邊界為 $\Delta\text{Lum} < 0.10$ 的柔和緩衝過渡（徹底杜絕 AI 平塗塑膠感與跨階硬切斷層）。

> 門檻是用原版 26.3 貼圖校準過的；第 12 項（色相偏移）、第 15 項（物品留白）、第 16 項（礦石外圍）**比原版更嚴**，原版本身也常跳警告，新畫的貼圖要符合，改舊圖時以「不比原版差」為底線。

最後，若變更了資源包內的檔案，執行專案完整性驗證：
```powershell
./gradlew.bat test --offline --console=plain      # 含 AssetIntegrityTest（貼圖、模型、語系鍵完整性）
python -I .claude/skills/minecraft-texture-crafter/scripts/inspect_model_uv.py   # 動到模型時
```
