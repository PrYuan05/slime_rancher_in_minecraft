# minecraft-texture-crafter（給其他 agent 的安裝說明）

畫 Minecraft 原版風格貼圖的 Claude Code skill，涵蓋物品、方塊與生物（實體），以 Minecraft 26.3 原版為準。

## 內容

| 檔案 | 用途 |
| :-- | :-- |
| `SKILL.md` | 主流程：第零步設定卡 → 第一步取原版參考 → 第二步色盤 → 第三步工法 A~H → 第四步 20 項檢核 |
| `references/texture_art_handbook.md` | 物品與方塊的完整理論（色相偏移、Sel-Out、像素簇、無縫、深色材質） |
| `references/vanilla_building_patterns.md` / `.png` | 原版石磚、磚瓦、磨製等建材的骨架量測 |
| `references/mob_texture_guide.md` | **生物貼圖專欄**：原版 32 張生物的量測表、box UV、光影、色盤、筆法、臉、圖層、氣候變體、升級流程、AI 常見毛病 |
| `scripts/inspect_vanilla_texture.py` | 物品與方塊的原版提取、色盤分析與 18 項檢核（`--kind`） |
| `scripts/inspect_mob_texture.py` | 生物貼圖檢核（原版校準門檻、`--compare` 升級前後比對、`--ref` 並排原版） |
| `scripts/inspect_model_uv.py` | 自訂形狀模型的 texel 密度、UV 拉伸／超出／半像素檢核（工法 G） |
| 專案的 `tools/ssbrush_baker.py` | 新做 3D 模型的零重疊 UV 打包＋程式版 Screen Space Brush 著色＋6 視角預覽（工法 H，需要 numpy） |

## 安裝

1. 把整個 `minecraft-texture-crafter/` 資料夾放到專案的 `.claude/skills/` 底下（或 `~/.claude/skills/`）。
2. 需要 Python 3.10 以上，以及 Pillow（`pip install pillow`）。
3. 腳本要讀原版貼圖，所以要有 Minecraft 26.3 的 client jar，找的順序是：
   1. 環境變數 `MC_CLIENT_JAR`（直接指到 jar）。
   2. 專案內的 Fabric Loom 快取：`.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-clientOnly-*/26.3/*.jar`。在 Fabric 專案跑過一次 `gradlew build` 就會有。
   3. `~/.gradle/caches/fabric-loom/26.3/minecraft-client*.jar`。
   4. NeoForge（本專案 mcslime）：`build/moddev/artifacts/minecraft-patched-26.3*.jar`（git worktree 會往上找主專案的 `build/`），或 `~/.gradle/caches/neoformruntime/artifacts/minecraft_26.3_client.jar`。跑過一次 `gradlew build` 就會有。

   如果都沒有：
   - 從 Mojang 的版本清單（`https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`）找到 26.3 的版本 JSON，下載裡面 `downloads.client.url` 的 jar。
   - 把路徑設進 `MC_CLIENT_JAR`。
   - 原版貼圖只拿來量測和參考，不要複製進模組。

## 快速試用

```bash
python -I scripts/inspect_mob_texture.py --search wolf
python -I scripts/inspect_mob_texture.py --vanilla cow/cow_temperate pig/pig_warm
python -I scripts/inspect_mob_texture.py path/to/my_mob.png --ref wolf/wolf
python -I scripts/inspect_vanilla_texture.py item/mace.png --kind handheld
python -I scripts/inspect_model_uv.py                       # 自訂形狀模型的 texel 密度、UV、拉伸（工法 G）
python -I scripts/inspect_model_uv.py treasure_pod --faces  # 單一模型逐面 + 1:1 建議 UV
python -I ../../../tools/ssbrush_baker.py demo white.json --out out --ppm 1   # 白模 → UV 打包＋預覽（工法 H）
```

## 注意

- 本副本已在地化給 mcslime（Slime Rancher 2 模組，NeoForge 26.3）：命名空間、jar 路徑、繪圖腳本位置都改成本專案的；新增工法 G 與 `inspect_model_uv.py`、工法 H 與 `tools/ssbrush_baker.py`（ssbrush_baker 放在專案的 `tools/`，不在 skill 資料夾；搬到別的專案時一起複製）。
- `SKILL.md` 正文的數學式不要寫 `$` 後面緊接數字（例如 `$3 \times 3$`）：Claude Code 會把 `$1`、`$3` 當成技能參數替換掉。要寫成 `$\,3 \times 3$` 或直接寫 `3×3`。
- `SKILL.md` 裡寫到 `tools/...`、`pysift` 的段落是 The Sift（pysift）模組專案自己的工具與規則。在別的專案裡把它們當作範例，換成那個專案的對應做法。
- 對使用者的回覆語言依各專案的規定（The Sift 專案用繁體中文）。
