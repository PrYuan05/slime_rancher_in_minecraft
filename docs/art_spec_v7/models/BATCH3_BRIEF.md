# 第三批設定卡：兩格高資源節點、Prisma 機關模型、巨蛋（2026-12-08）

使用者要求（轉述原話）：資源點要有動畫、兩格高、照 SR2 遊戲內樣子；Prisma 方塊照遊戲內的模型做；其他蛋改成 briar 的樣式。
參考圖：[`sr2_nodes_reference.png`](../../collab/models_review/sr2_nodes_reference.png)、[`sr2_prisma_reference.png`](../../collab/models_review/sr2_prisma_reference.png)（SR2 網格以 `render_sr2_nodes.py` 算繪，加上攻略影片截圖）。

腳本（全部可重跑，覆寫前自動備份到 `.texture_backups/2026-12-08_batch3_nodes_prisma_eggs/`）：

| 腳本 | 產物 |
|---|---|
| [`rebuild_resource_nodes.py`](rebuild_resource_nodes.py) | 三種節點的 `_base`／`_upper`／`_contents_*` 模型與 blockstate（`--java` 印出 `McSlimeM3Data` 用的常數） |
| [`../batch2/animate_node_textures.py`](../batch2/animate_node_textures.py) | `node_res_*` 做成 `.mcmeta` 動畫條（液體往下流、晶體亮帶掃過、熔岩脈動、粉末閃爍） |
| [`build_prisma_models.py`](build_prisma_models.py) | `prisma_*` 零件貼圖（含動畫）、Prisma 機關的模型／blockstate／物品定義 |
| [`build_giant_eggs.py`](build_giant_eggs.py) | 六顆巨蛋：briar 的 42 元素結構＋依 3D 表面位置上色的 80×80 貼圖 |

## 材質設定卡（Step 0）

| 零件 | 是什麼／特性 | 現實參照 | 原版骨架 |
|---|---|---|---|
| `prisma_stone` | Grey Labyrinth 的淺灰紫石；啞光、窄明度 | 石灰岩神殿石材 | `polished_andesite`（換色、平移） |
| `prisma_stone_dark` | 底座、背板的暗紫石 | 玄武岩 | `polished_deepslate` |
| `prisma_brass` | 機關的黃銅框、托架；高反光 | 古董黃銅儀器 | `gold_block` |
| `prisma_copper` | 和諧鐘鐘身；鑄造金屬，直向異向性光澤、底部銅綠垂流 | 舊銅鐘（SR2 wiki：生鏽的銅鐘） | 不用骨架（`exposed_copper` 的磚紋在鐘身上像磚，已放棄） |
| `prisma_lens` | 光源鏡片；自發光、脈動 | 燈塔菲涅耳透鏡 | 程式畫（暖白核心＋金邊） |
| `prisma_mirror` | 投射器鏡盤；淡青玻璃＋斜白條紋（照 SR2 畫面） | 鏡面玻璃 | 程式畫 |
| `prisma_bullseye_off/on` | 光球靶心；on 時黃綠光圈往外擴 | 射箭靶 | 程式畫（中心配合球體自動 UV） |
| `prisma_field` | 穩定閘門的半透明金色場；亮點輪流閃 | 金箔粉塵 | 程式畫 |
| `prisma_rainbow`／`prisma_wall_core` | 不穩定牆：外層半透明彩虹流動，內層暗紫晶核 | 油膜干涉色、紫水晶 | `amethyst_block` |
| `prisma_tarr` | Tarr 增生：黑紫肉瘤，彩虹油膜光帶掃過 | 原油油膜 | `sculk` |
| `prisma_screen` | 主控台螢幕：深藍底、掃描線、讀數條變化 | CRT 儀表 | 程式畫 |
| `prisma_dial` | 日晷盤：太陽慢慢轉成新月再轉回 | 天文鐘盤面 | `polished_blackstone` 底 |
| `prisma_symbol_<色>_off/on` | 和諧鐘頂環的符號：翠綠＝葉、藍＝水滴、紅＝火、紫＝月、金＝雙子 | 琺瑯徽章 | `gold_block` 框 |
| `prisma_conduit_off/on` | 導管：暗紫石管身、兩道黃銅束環，on 時青色能量線往前流 | 工業管線 | `polished_deepslate` |
| `prisma_gem` | 獎盃上的稜鏡鑽石（BER 綁定，BER 自己選格） | 彩虹螢石 | 程式畫 |

巨蛋花紋：hen_hen 奶油殼＋淺褐雀斑；stony 深石板灰＋淺灰石斑；sea 上藍、深藍波浪腰帶、下奶油；painted 藍紫／橘左右兩半（鋸齒分界）；candied 粉紅＋白色四角星＋頂上洋紅漩渦；thunder 奶油＋深綠斑＋腰間黃色閃電（深綠描邊）。

## 規則與取捨

- **工法 G**：Prisma 與節點模型全部整數元素、自動 UV（16 texel／格），旋轉只用 ±22.5°、不開 rescale。`inspect_model_uv.py` 量測 Prisma 12 個模型問題 0。
- **巨蛋**照 briar（使用者定稿）原樣複製結構與 UV，所以沿用它的 80×80（非 2 次方）與 13~18 texel／格；這是刻意的，和 briar 一致。
- **和諧鐘**鐘身寬 12 px（原計畫 14 px）：鐘架兩根 2 px 立柱要留在方塊內，鐘擺動時才不會穿過立柱。
- **舊貼圖**（`light_source*.png`、`harmonizer_*_on/off.png`、`light_orb_*.png` 等第二批的立方體貼圖）新模型不再引用，先保留沒刪。
