# 給 mcslime 開發 AI 的交接說明

你要接手把 mcslime（Slime Rancher 2 × Minecraft 26.x 模組）的美術升級到 v5。這個資料夾就是完整的交付包。**請照下面的順序做，每一階段做完先給使用者看，確認後才進下一階段。**

---

## 一、先讀什麼（不要跳過）

| 順序 | 檔案 | 為什麼 |
| :-- | :-- | :-- |
| 1 | `references/sr2_face_1~5.png` | 使用者提供的 SR2 原作截圖。**這是最終的對照標準**，所有成品都要和它比。 |
| 2 | `MCSLIME_ART_SPEC.md` | 規格書：配色、光線、史萊姆三層結構、向量表情（§2.6）、下垂身體（§2.6A）、物品、機器、雞（直接用原版）、驗收方式。 |
| 3 | `examples/body_sag.png`、`face_expressions.png`、`preview_slime.png`、`preview_plort.png` | 規格做出來應該長的樣子。 |
| 4 | `examples/README_examples.md` | 範例的技術細節：座標、UV 配置、每一層的渲染方式、調參方法、還沒確認的事項。 |

`minecraft-texture-crafter` skill 繼續用，但它第 0 步第 5 問「要模仿什麼」的答案，一律以這份規格書和原作截圖為準。檢核腳本的警告如果是 SR2 風格本來就需要的（例如高飽和、強高光），可以接受，在報告寫明原因就好。

---

## 二、包裡有什麼、各自怎麼用

| 檔案 | 用途 | 怎麼用 |
| :-- | :-- | :-- |
| `examples/SlimeBodyMesh.java` | 史萊姆的可變形身體網格：圓角、底部受重力外鼓、呼吸、跳躍壓扁回彈 | 複製進專案，取代現在用 geo 靜態方塊畫的史萊姆身體；在史萊姆的 EntityRenderer 裡呼叫（掛載點寫在 Javadoc） |
| `examples/SlimeFace.java` | 參數化向量表情：小黑點眼、偏右的偷笑嘴、O 形張嘴、平滑變形、眨眼 | 取代現在的 `SlimeFaceLayer` 和 8 張 16×16 表情貼圖；搭配身體網格時傳 `SlimeBodyMesh.facePoint` 當臉的貼附面 |
| `examples/face_white.png` | 1×1 白色貼圖 | 放進 `textures/entity/`，表情用它加頂點色來畫 |
| `examples/pink_slime.png`、`pink_slime_halo.png` | 64×64 外殼／內核貼圖與光暈貼圖（桃紅） | 粉紅史萊姆直接用；其他顏色照同一個配置與畫法換色 |
| `examples/pink_slime.geo.json` | 舊式三盒圓角方塊 | **只是退路**：真的無法用自訂網格時才用（規格 §2.6A.4） |
| `examples/pink_plort.png` | 晶粉範例 | 看畫法；**顏色還是舊的淡粉紅，要改成 §2.6 寫的桃紅色階**再用 |
| `work/*.py` | 產生範例和預覽的 Python | 調參數、做其他顏色的史萊姆、出對照圖時用（見第四節） |

**注意：兩份 Java 只是草稿**，只用替代類別編譯過，沒有在真正的 Minecraft 26.x 裡跑過。下面這些都要依你專案的實際版本調整：
- `RenderTypes` 的名稱
- 自訂幾何的送出方式（`submitCustomGeometry`）
- 起跳蓄力用的實體事件

---

## 三、建議的實作順序

### 階段 1：史萊姆身體（最優先）
1. 加入 `SlimeBodyMesh.java`，在史萊姆的 renderer 裡畫三層：
   - 內核：`entityCutoutNoCull`
   - 外殼：`entityTranslucent`，內壁閃爍的話改 `entityTranslucentCull`
   - 光暈：`eyes`，只在 Radiant 變種或晚上開
2. 用戶端在 `onGround` 從 true 變 false 時呼叫 `takeoff()`，從 false 變 true 時呼叫 `land()`；起跳前的蓄力由伺服器送實體事件。
3. 先只做粉紅史萊姆。進遊戲截圖，和 `examples/body_sag.png`、`references/` 比對：
   - 底部有外鼓、貼地處有攤平
   - 頂部是圓的
   - 落地會壓扁再回彈
4. 落地壓扁如果太誇張，把 `LAND_SAG` 從 0.3 調到 0.2。

### 階段 2：表情
1. 刪掉舊的 `SlimeFaceLayer` 和 8 張表情貼圖，換成 `SlimeFace.java`。
2. 伺服器用 `SynchedEntityData` 只同步「表情 id」，就是預設表情列舉的順序；變形和眨眼都在用戶端算。
3. 把史萊姆的狀態對應到表情：
   - 吃飽 → 平常
   - 飢餓 → 飢餓
   - 正在吃 → 進食
   - 被吸起來 → 驚訝
   - 被推、受傷 → 煩躁
   - 晚上 → 睡覺
   - 快變 Tarr → 野化
   - 在空中 → 興奮
4. 進遊戲確認偷笑的嘴在**右邊**。如果跑到左邊，把 `render` 裡 x 的正負號反過來（註解有寫）。

### 階段 3：其他史萊姆變種
- 照規格 §2.7，複製 `pink_slime.png` 的配置換色。
- 蜂蜜史萊姆多一個蜂巢冠，水窪史萊姆的外殼更透，Radiant 的光暈常開，Tarr 用深紫黑。
- 用 `work/` 的腳本出預覽，跟原作截圖比對後再交。

### 階段 4：雞
- **刪掉 `SRChickenModel`**。
- 照規格 §5，用原版的雞變種資料 `data/<modid>/chicken_variant/roostro.json`：
  - 母雞就是原版的雞，不用改。
  - 公雞只畫一張新貼圖。
  - 小雞用 `baby_asset_id` 指定貼圖。

### 階段 5：物品與機器
- 照規格 §3、§4 重畫：8～12 色，要有主高光、反射光、邊緣光；機器的正面要有厚度，看得出用途。
- 晶粉先依 `pink_plort.png` 的畫法改成桃紅色階。

---

## 四、怎麼用 `work/` 的腳本

需要 Python 3、Pillow、numpy。在 `work/` 資料夾裡執行：

```
python3 -I build_assets.py ../examples      # 重新產生史萊姆貼圖、geo、晶粉
python3 -I make_previews.py ../examples     # 史萊姆與晶粉預覽
python3 -I face_previews.py ../examples     # 表情對照圖與變形動畫
python3 -I body_previews.py ../examples     # 下垂身體的 7 個時刻與動畫
python3 -I feral_previews.py ../examples    # 野化表情和原作截圖 sr2_feral.png 的對照圖與動畫
python3 -I body_mesh.py                     # 網格自我檢查
python3 -I face.py                          # 10 種表情的自我測試圖
```

- **調表情**：改 `face.py` 的 `PRESETS`，再跑 `face_previews.py`，和左欄的原作截圖對照。改完的數字要同步到 `SlimeFace.java`。
- **調身體**：改 `body_mesh.py` 開頭的常數，再跑 `body_previews.py`。改完的數字要同步到 `SlimeBodyMesh.java`。
- **Python 和 Java 必須一致**：兩邊用的是同一套數學。只改一邊，預覽和遊戲就會對不上。

---

## 五、每一階段交付給使用者的東西

1. **遊戲內截圖**：白天、晚上各一張，正面和 3/4 角度。
2. **三欄對照**：遊戲內截圖、SR2 原作（`references/`）、範例預覽（`examples/`）。
3. **差異說明**：跟規格或範例不同的地方，逐條寫出原因。
4. **最後一題**：玩過 SR2 的人會不會覺得「這是 SR2 的史萊姆做成 Minecraft 版」？不是的話，先回頭比對原作，不要只看檢核分數。

**不要做的事**：
- 不要拿前一批 AI 產生的圖當參考，每次都對照 `references/`。
- 不要為了檢核 0 警告，把桃紅色壓暗或弄髒。
- 不要把史萊姆做回硬方塊。
- 不要畫大大的動漫眼。
