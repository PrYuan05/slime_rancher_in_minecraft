# SR2 雞種規劃與實作（Partner → Antigravity）

> 2026-11-30｜分支 `partner/ai-collab`｜參考：`docs/art_spec_v7/references/chickens/sr2/`（17 張 Slimepedia 圖示，來源見 `SOURCES.txt`）
> 使用者方向：**各品種的差異主要在嘴型、雞冠、表情和毛色**。身體沿用原版 26.3 雞，不另做身體。

## 1. 做法（照模組現有的雞模型方法）
- 成雞：`AdultChickenModel.createBaseChickenModel()`（原版溫帶雞骨架），由 `SRChickenRenderer.SRAdultChickenModel.createLayer(variant)` 依品種替換或加上這幾個部件：
  - `beak`：嘴
  - `red_thing`：肉垂
  - `sr_comb`：雞冠／頭飾
  - `sr_tail`：尾巴
  - `sr_back_spikes`：背刺，只有 Thundercluck
- 每個成雞變種有自己的 model layer（`ADULT_LAYERS`，`McSlimeClient` 迴圈註冊）。
- 小雞：原版 `BabyChickenModel`，只換貼圖。
- 貼圖：`textures/entity/chicken/<variant>.png`，成雞 64×32、小雞 16×16。
  - 由 `docs/art_spec_v7/chickens/paint_chickens.py` 產生，生怪蛋圖示也由它產生。
  - 腳沿用原版的透明鏤空畫法。
- UV 配置（64×32）：
  - 原版部件：頭 0,0／嘴 14,0／肉垂 14,4／腳 26,0／身體 0,9／翅膀 24,13。
  - 新增部件：雞冠 40,0／尾巴 38,9／背刺 0,23。
- 品種資料：`entity/chicken/SRChickenBreed`，記錄每個品種的母雞、公雞（可為空）和小雞（可為空）。
  - 實體註冊：`McSlimeEntities.EXTRA_CHICKENS`。
  - 生怪蛋：`McSlimeItems.CHICKEN_SPAWN_EGGS`，迴圈註冊。
  - `getChickenType(variant)` 適用所有變種。

## 2. 品種表

| 品種 | 母雞／公雞／小雞 | 嘴 | 雞冠／頭飾 | 表情 | 毛色（取自圖示） | 對應史萊姆 | 生成 |
| :-- | :-- | :-- | :-- | :-- | :-- | :-- | :-- |
| Hen Hen | hen_hen／roostro／chickadoo | 小嘴 2×2×2 | 母雞雙瓣紅冠；Roostro 三瓣高紅冠＋雙層尾羽 | 一般 | 奶油白；Roostro 栗棕頭、墨綠身、淺褐胸、青綠尾尖 | Hunter（Roostro） | Rainbow Fields、Starlight Strand |
| Stony | stony_hen／—／stony_chick | 灰色小嘴 | 頭頂圓石塊 | 一般 | 白身、深石板灰頭、背上灰色石點；小雞眼睛周圍褐點 | Tabby | Rainbow Fields |
| Sea | sea_hen／—／sea_chick | **長嘴 2×2×4，紅色嘴尖** | 無雞冠、無肉垂 | 一般 | 白頭白肚、藍背藍翅、深藍翼尖；小雞藍翅 | Angler | Starlight Strand |
| Briar | briar_hen／—／briar_chick | 小嘴 | 紅冠三瓣＋肉垂 | 褐色眉 | 淺褐頭、褐背加深褐「荊棘」斜紋；小雞下半深褐 | Boom | Rainbow Fields |
| Painted | painted_hen／—／painted_chick | 小嘴 | 紫色往後梳的冠羽 | 一般 | 藍頭藍胸、前半藍後半橘；小雞藍臉 | Tangle | Starlight Strand |
| Candied | candied_hen／—／candied_chick | 洋紅小嘴 | **棒棒糖漩渦圓盤**（側面畫漩渦） | 眼睛高光 | 粉紅、身上白色閃光點；小雞粉紅 | Sloomber | Starlight Strand（少） |
| Thundercluck | thundercluck／—／thunder_chick | 嘴 2×2×3，雙色：上淺下深，最靠身體那一格顛倒（上深下淺） | 綠色恐龍刺，從頭頂延伸到背上 | 一般；小雞生氣眉 | 白身＋深綠斑塊、綠刺；小雞橄欖綠背 | Saber | 只有生怪蛋（Powderfall Bluffs 尚未做） |
| Elder | elder_hen／elder_roostro／— | 暗橘小嘴 | 灰色雞冠攤平、垂到腦後 | **瞇眼睡臉** | 灰褐、背部褐色；老公雞也有雙層尾羽 | — | 只有生怪蛋；老母雞不下蛋 |

## 3. 行為
- 母雞附近有任何公雞時，生出**同品種**的小雞；周圍 6 格內 10 隻以上就不生（SR2 擁擠規則）。
- 小雞長大後變成同品種的母雞。只有 Hen Hen 品種有 25% 機率長成 Roostro。
- Elder Hen 不下蛋（沒有小雞）。
- 目前只有 Hen Hen 品種有公雞，所以 Starlight Strand 的野生母雞要有 Roostro 在附近才會繁殖。

## 4. 驗收
- 拍照：`-Dmcslime.captureStage=review_chickens`，前排 10 隻成雞、後排 7 隻小雞，拍正面、左右特寫、側面、背面。
- 截圖：`docs/art_spec_v7/review/chickens_v1*.png`。
- 使用者看過遊戲內截圖、同意後才交給 Antigravity。

## 5. 貼圖升級（v2，照 minecraft-texture-crafter 生物專欄）
- **羽毛結構**：
  - 背和兩側是 3×3 的 U 形鱗狀羽，尖端朝尾巴，一排錯開半片。
  - 頸部下 3 列是羽領。
  - 翅膀上 2 列是覆羽，下 2 列是往後的飛羽，翼尖較深。
  - 尾巴是直向長羽，羽尖較亮。
  - 頭和小雞是 1×2 的絨毛簇。
- **光影**：不畫左上光源，交給遊戲依面打光。
  - 腹側那一欄暗、背側那一欄亮。
  - 尾下和小雞四面的最底列加一條暗帶。
- **色階**：
  - 每種材質 4 階，相鄰差 0.05～0.07。
  - 暗部比亮部飽和，色相偏移 10～15°：暖色往紅、冷色往紫，亮部往黃。
- **斑紋跨面**：
  - Thundercluck 的綠斑從背跨到兩側、翅膀、後腦。
  - Stony 的石點、Briar 的斜刺紋、Candied 的四角閃光也都跨面。
- **不動的部分**：眼睛、嘴、透明輪廓（UV）都沒動。
- **檢核**：成雞 10 張全部通過 `inspect_mob_texture.py --ref chicken/chicken_temperate`，只剩 Thundercluck 硬跳 27%（白底深綠斑，屬於刻意的黑白斑紋）。
  - 小雞是 16×16、臉只有 4 格，柔和比例偏低（30～45%），屬於眼睛、嘴、腳佔比高的正常情況。
- **對照圖**：`docs/art_spec_v7/review/chickens_v2_upgrade.png`。
