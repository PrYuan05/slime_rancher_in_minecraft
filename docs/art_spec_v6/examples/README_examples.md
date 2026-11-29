# mcslime v4 範例：Pink Plort 與 Pink Slime

依 `../MCSLIME_ART_SPEC.md`（v4）做的參考範例。畫其他晶粉或史萊姆時，**照這裡的做法換顏色和特徵**，但每一張都要回頭對照 SR2 原作。不要把這些範例當成「風格來源」一路照抄下去（會有傳話效應）。

| 檔案 | 內容 |
| :-- | :-- |
| `pink_plort.png` | 16×16 晶粉（§1 ＋ §3.2），10 色，逐格指定，沒有雜訊 |
| `pink_slime.geo.json` | GeckoLib／Bedrock 幾何（`format_version 1.12.0`、貼圖 64×64），骨骼 `root` → `core`、`shell`、`halo`（沒有臉的骨骼）。**現在是 §2.6A.4 的退路**：遊戲裡預設改用可變形網格（§9） |
| `pink_slime.png` | 64×64 主貼圖：外殼（半透明）、內核（不透明）。**貼圖裡沒有臉** |
| `pink_slime_halo.png` | 64×64 光暈貼圖（黑底，給 `eyes` 加法混色） |
| `preview_slime.png` | 受重力下垂的果凍網格（§9）在 3/4 視角與正面（平常的偷笑向量臉），白天中灰底（無光暈）與夜間暗底（有光暈），再加上接近遊戲內大小的縮圖；最右邊一張是舊的硬方塊（退路） |
| `body_sag.png` | §2.6A：同一次跳躍的 7 個時刻（靜止、呼吸兩相、蓄力、空中、落地瞬間、回彈）的側面與 3/4 視角、時間曲線、和 SR2 原作與舊方塊的對照、輪廓疊圖、8×8 網格 |
| `body_sag.gif` | 動畫（20 fps、96 幀無縫循環、220×220）：待機呼吸 → 蓄力壓扁 → 空中拉長 → 落地壓扁 → 阻尼回彈 → 待機；臉 平常 → 興奮（空中）→ 開心（落地後）→ 平常 |
| `SlimeBodyMesh.java` | 可變形身體的 Java 草稿（未在遊戲裡編譯）：基礎網格快取、`deform`、法線重算、`BodyAnim`（彈簧、內核延遲）、送出內核／外殼／光澤／光暈頂點、`facePoint` |
| `face_expressions.png` | 左欄是 SR2 原作截圖（`../references/`），右邊是 10 種向量表情畫在（下垂網格的）史萊姆正面上（中英標示＋參數），下面是 3/4 視角（平常、興奮、夜間開心）與接近遊戲內大小的縮圖 |
| `face_morph.png` | 平常 → 興奮 → 進食 的逐幀插值（20 fps）、4 tick 眨眼、參數隨時間的曲線 |
| `face_morph.gif` | 動畫：平常 → 眨眼 → 開心 → 興奮 → 進食 → 害羞 → 平常（20 fps） |
| `SlimeFace.java` | 向量臉的 Java 草稿（未在遊戲裡編譯）：`FaceParams`、`Expr` 預設表、用戶端 `State`、`render(...)`（可傳 `Surface`，把臉貼在變形後的身體上） |
| `face_white.png` | 1×1 白色貼圖，給 `entityTranslucent` 用（顏色全在頂點色） |
| `preview_plort.png` | 8× 放大、色票、1× 與 2× 快捷欄 |
| `preview_textures.png` | 兩張 64×64 貼圖的 6× 放大，標出 UV 區域，旁邊是每個方向組合後的樣子 |

產生腳本放在 `../work/`：`build_assets.py`（貼圖與 geo）、`geo_render.py`（numpy 軟體算繪器，畫舊的硬方塊）、`body_mesh.py`（可變形身體的參考實作與網格算繪器）、`make_previews.py`（預覽圖）、`face.py`（向量臉的參考實作）、`face_previews.py`（臉的範例圖）、`body_previews.py`（身體的範例圖）。依序執行：

```
cd ../work
python3 -I build_assets.py ../examples
python3 -I make_previews.py ../examples
python3 -I face_previews.py ../examples      # face_expressions.png、face_morph.png、face_morph.gif
python3 -I body_previews.py ../examples      # body_sag.png、body_sag.gif
python3 -I body_mesh.py                      # 自我檢查：頂點數、法線朝外
```

---

## 1. 晶粉 `pink_plort.png`

```
x: 0123456789012345        W 主高光 3×2（左上切面）      #FFEAF2
y2 .....oooooo.....        A 左上切面（最亮）            #FFCEE2
y3 ....oBBBBBBo....        B 頂切面／右下反射光 1×2       #FFB2D4
y4 ...oABBBBBBKO...        K 1 px 過渡、右緣邊緣光、底部透光 #FF96C8
y5 ..oAWWWABBBKCO..        C 主色＝右切面（S 50%、V 98%）  #F97DBC
y6 ..oAWWWAKKCCKO..        c 主色和暗切面之間的 1 px 過渡  #EE6CB2
y7 ..oAAAAAKCCCKO..        D 左下切面（中暗）            #DE56A4
y8 ..oKKKKKcCCBKO..        E 底切面（暗）                #C63E8C
y9 ...ODDDDcCCBO...        o 外框・左上段（亮一階）        #BA3880
y10...ODDDDEcccO...        O 外框・右下段（最暗的粉紅）    #9E286C
y11....ODDEEEEO....
y12.....OEKKEO.....
y13......OOOO......
```

- 剪影 12×12、上半偏寬、四周留白 2 px。輪廓的階梯長度單調變化，沒有 L 形雙角。
- 五個切面依 §3.2 排列；切面之間一律隔 1 px 中間階（K 或 c），不會直接從亮跳到暗。
- 色相：亮部往暖偏到 337°，暗部往冷偏到 325°，只偏 4～5°（§1.2 規定最多 10°，暗部是深粉紅，不是紫紅）。
- 外框只畫在剪影最外圈；左上段 `o` 比右下段 `O` 亮一階。

## 2. 史萊姆幾何 `pink_slime.geo.json`

座標單位＝模型像素，原點在底面中心，y 朝上，正面朝北（−z）。下表是 **Blockbench 顯示的座標**；Bedrock 檔案裡 x 軸是鏡射的（`origin.x = -x1`），但這個模型左右對稱，所以數字一樣。

| 骨骼 | 盒子 | x | y | z | 大小 | 管哪些面（整面） |
| :-- | :-- | :-- | :-- | :-- | :-- | :-- |
| `shell` | A | −6..6 | 1..11 | −5..5 | 12×10×10 | 東、西 |
| `shell` | B | −5..5 | 0..12 | −5..5 | 10×12×10 | 頂、底 |
| `shell` | C | −5..5 | 1..11 | −6..6 | 10×10×12 | 北（正面）、南 |
| `core` | A | −4..4 | 2..8 | −3..3 | 8×6×6 | 東、西 |
| `core` | B | −3..3 | 1..9 | −3..3 | 6×8×6 | 頂、底 |
| `core` | C | −3..3 | 2..8 | −4..4 | 6×6×8 | 北、南 |
| `halo` | A/B/C | 同 `shell` | | | `inflate: 0.5` → 13×13×13 | UV 和 `shell` 完全相同 |

- 外殼 12×12×12 貼地，內核 8×8×8 置中、底部離地 1，光暈每邊比外殼大 0.5。
- 三個骨骼都直接掛在 `root` 底下，沒有互相當父子。這樣隱藏其中一個時，不會連帶把其他骨骼一起藏起來（見 §5）。
- **「內部重疊的面」怎麼處理**：用三個盒子交叉做圓角時，沒有哪一個面是完全埋在裡面的。每個「非整面」的面都只在邊緣露出 1 px 的倒角條，其餘部分埋在另一個盒子裡。所以這些面還是要設 UV，但 UV 區域的中央留**全透明**（alpha 0，`entityTranslucent`／`cutout` 都會丟棄），只畫邊緣那 1 px。不這樣做的話，半透明外殼裡會多出一層內面。

## 3. UV 配置（64×64）

和規格書 §2.3 的建議（A／B／C 盒子各放一區）不同，這裡**改成依方向分組**。理由是：從外面看，每個方向的 12×12 面是由三個盒子拼成的（中央 10×10 來自整面那個盒子，外圈 1 px 來自另外兩個盒子的倒角條）。依方向分組的話，每個方向就能當成一張圖來畫。

```
u→   0          12         24         36         48        60  64
v 0  [N框 12×12][S框 12×12][E框 12×12][W框 12×12][U框 12×12]
v13   [N 10×10]  [S 10×10]  [E 10×10]  [W 10×10]  [U 10×10]      （每個都從 u+1 開始）
v24  [D框 12×12] [D 10×10]                                       （D 面在 13,25）
v40  [核框 N][S][E][W][U][D]      每格 8×8，u = 0,8,16,24,32,40
v49   [核 N][S][E][W][U][D]       每格 6×6，u = 1,9,17,25,33,41
```

| 區域 | 左上角 (u,v) | 大小 |
| :-- | :-- | :-- |
| 外殼框 N／S／E／W／U／D | (0,0) (12,0) (24,0) (36,0) (48,0) (0,24) | 12×12，中央 10×10 透明 |
| 外殼整面 N／S／E／W／U／D | (1,13) (13,13) (25,13) (37,13) (49,13) (13,25) | 10×10 |
| 內核框 N～D | (0,40) 起每格 +8 | 8×8，中央 6×6 透明 |
| 內核整面 N～D | (1,49) 起每格 +8 | 6×6 |

每個方向的三塊 UV（以外殼為例，框的左上角是 `(fu,fv)`）：

| 方向 | 整面（10×10） | 左右兩欄倒角條：`(fu, fv+1)` 12×10 | 上下兩列倒角條：`(fu+1, fv)` 10×12 |
| :-- | :-- | :-- | :-- |
| 北、南 | C 盒 | A 盒 | B 盒 |
| 東、西 | A 盒 | C 盒 | B 盒 |
| 頂、底 | B 盒 | A 盒 | C 盒 |

**面的方向慣例（Blockbench）**：每一面從外面看都是正的、不鏡射。北面左邊＝東（+x），南面左邊＝西，東面左邊＝南，西面左邊＝北，頂面上方＝北。Bedrock 的 `up`／`down` 面存成轉 180°（`uv` 寫在遠端那一角，`uv_size` 為負數），這是 Blockbench 匯出 Bedrock 模型的寫法，GeckoLib 照這個讀。頂面和底面的貼圖本來就差不多對稱，萬一引擎裡看到頂面的高光方向反了，把 up／down 改回正向的 `uv`／`uv_size` 就好。

## 4. 貼圖怎麼畫

顏色是 SR2 的飽和桃紅（規格 §2.6：主色 `#FF2F78`、亮部 `#FF7AA8`、暗部 `#D8105A`）：hl `#FFE0EC`、l2 `#FFA6C6`、l1 `#FF7AA8`、m `#FF2F78`、d1 `#EC1F6A`、d2 `#D8105A`、d3 `#B00A48`，色相都在 337～339°。暗部 d1～d3 的飽和度 87～94%，超過 §1.2 的 85% 上限，這是照原作取的色，`verify` 類檢查若因此警告可以忽略。晶粉 `pink_plort.png` 沒有改色（還是原本的粉紅）。

透明度只用五個值：**45／60／75／90／100%**（alpha 115／153／191／230／255）。

| 位置 | 正面（北） | 側面與背面（暗一階） | 頂面 | 底面 |
| :-- | :-- | :-- | :-- | :-- |
| 上緣 1 px | l2 #FFA6C6・90% | l1・90% | — | — |
| 主高光 | 3×2 斜向近白 #FFE0EC・90%，加 1 px l2 75% 漸弱 | 2×1，靠近受光的前緣 | 中央 3×2，外加一圈 l2 75% | 不畫 |
| 上半部（圓頂） | l1・75% | m・75% | — | — |
| 中央（透出內核） | m #FF2F78・45% | d1・45% | l1・60% | d2・90% |
| 蓋住內核邊緣的一圈 | m・60% | d1・60% | — | — |
| 外圈（剪影內側） | m・75% | d1・75% | l1・60%；倒角條 l2・75% | 倒角條 d3・90% |
| 左右邊緣光 | l1・75% | m・75% | — | — |
| 下緣 2 px | d1 #EC1F6A・75% | d2・75% | — | — |
| 右下反射光 | l1・75%（3 px） | m・75%（1 px，在離光遠的那一角） | — | — |

- 內核：d2 #D8105A 不透明，上緣 d1，下緣與底面 d3 #B00A48，每面 2～3 顆 1 px 氣泡（m）。內核比外殼深，外殼才看得出層次。
- 臉：**不畫在貼圖上**。舊版的 10×10 像素臉平面（`face` 骨骼＋貼圖 (26,25)）已經移除，臉改由程式即時畫成向量圖形，見 §8。
- 光暈 `pink_slime_halo.png`：沿用外殼的 UV。外殼框（最外 1 px）＝ l1 × 60%（緊鄰倒角的格子 × 40%，讓光收圓），整面的外圈 1 px ＝ l1 × 25%，其餘全部是不透明黑色（內核的區域也是黑的）。

## 5. 算繪層與 Java 草稿

| 層 | 骨骼 | 貼圖 | RenderType | 光照 |
| :-- | :-- | :-- | :-- | :-- |
| ① 內核 | `core` | `pink_slime.png` | `entityCutoutNoCull` | 一般 `packedLight` |
| ② 外殼 | `shell` | `pink_slime.png` | `entityTranslucent` | 一般 `packedLight` |
| ③ 光暈 | `halo` | `pink_slime_halo.png` | `eyes`（加法，黑＝不發光） | 全亮（`eyes` 本身就忽略光照） |
| 臉 | （不是骨骼）`SlimeFaceLayer` | `face_white.png` | `entityTranslucent`，頂點色 | 一般 `packedLight`；眼中極小反光點 `FULL_BRIGHT` |

順序一定是 ① → ② → 臉 → ③：先畫不透明的，半透明外殼才看得到裡面的內核；臉在外殼正面前 0.02，畫在外殼之後。光暈只在 Radiant 變種、夜間或依飽食度開啟（§2.1）。

```java
// ⚠ 草稿（sketch）：沒有編譯過，只示意「同一個 geo、三個 pass、每個 pass 只顯示自己的骨骼」。
// 26.x 的 RenderType 工廠可能在 RenderTypes（舊版在 RenderType）；
// GeckoLib 5 的 renderer／layer 方法簽名與 render state 寫法請依實際版本調整。
public final class SlimeLayers {
    static final Identifier TEX  = McSlime.id("textures/entity/slime/pink_slime.png");
    static final Identifier HALO = McSlime.id("textures/entity/slime/pink_slime_halo.png");

    record Pass(Set<String> bones, Function<Identifier, RenderType> type, Identifier texture, boolean fullBright) {}

    static final List<Pass> PASSES = List.of(
        new Pass(Set.of("core"),         RenderTypes::entityCutoutNoCull, TEX,  false), // ① 不透明
        new Pass(Set.of("shell"),        RenderTypes::entityTranslucent,  TEX,  false), // ② 半透明
        new Pass(Set.of("halo"),         RenderTypes::eyes,               HALO, true)); // ③ 加法光暈

    /** 在 GeoEntityRenderer 的 render／submit 裡呼叫；drawModel 代表「用這個 RenderType 畫一次整個 geo」。 */
    static void renderSlime(BakedGeoModel model, boolean haloOn, int packedLight,
                            BiConsumer<RenderType, Integer> drawModel) {
        for (Pass pass : PASSES) {
            if (pass.texture() == HALO && !haloOn) continue;
            for (String name : List.of("core", "shell", "halo"))
                model.getBone(name).ifPresent(b -> b.setHidden(!pass.bones().contains(name)));
            drawModel.accept(pass.type().apply(pass.texture()),
                             pass.fullBright() ? LightTexture.FULL_BRIGHT : packedLight);
        }
        for (String name : List.of("core", "shell", "halo"))   // 還原，避免影響其他渲染
            model.getBone(name).ifPresent(b -> b.setHidden(false));
    }
}
```

- 外殼用規格指定的 `entityTranslucent`。這個 RenderType 不剔除背面，內側的面會依繪製順序時有時無。如果遊戲裡看到外殼的面在閃或缺一塊，可以改用 `entityTranslucentCull`（只畫朝外的面）。預覽圖畫了背面（由遠到近排序），所以是比較理想的情況。
- 用 GeckoLib 的 `GeoRenderLayer` 實作也可以：主 renderer 的 `getRenderType` 處理 ①②，③ 做成 layer。重點不變：每個 pass 只顯示自己的骨骼。

## 6. 預覽圖怎麼算的

（這一節是舊的硬方塊；現在的預設預覽是可變形網格，算法見 §9。）`../work/geo_render.py` 直接讀 `pink_slime.geo.json`，所以預覽看到的就是檔案的內容，不是另外手畫的示意圖：

- 正交投影；3/4 視角是 yaw 35°、pitch 25°（攝影機在西北上方），另外一張是正面。先用 3 倍解析度算繪，再用 box 縮小，貼圖像素保持清楚。
- 面的明暗：頂 1.0、正面 0.85、側面 0.7、底 0.5。
- ① 用 z-buffer 畫，alpha < 0.1 丟棄；② 全部面由遠到近排序，和 ① 做深度測試後 alpha 混色；③ 加法混色、全亮、不寫深度。
- 夜間那一欄把 ①② 乘上 0.5 的光照，③ 不受光照影響，跟遊戲裡 `eyes` 的行為相同。

## 7. 和規格書不一致、需要決定的地方

1. **UV 配置**：改成依方向分組（見 §3），沒有照 §2.3 的「A 盒 (0,0)、B 盒 (0,24)、C 盒 (24,0)」。
2. **光暈**：用 `shell` 三個盒子加 `inflate 0.5` 做成 13×13×13，並共用外殼的 UV。這樣光暈貼圖就等於「只在外殼範圍畫柔光」（§2.3）。
3. **透明度**：§2.4 的「邊緣光 70%」和「底面 85%」不在固定的五個值裡，分別改用 75% 和 90%。
4. **臉**：已改成 §2.6 的參數化向量臉（見 §8），貼圖與 geo 裡都不再有臉。
5. **光暈會描出內側的稜線**：每個面都畫外圈光的話，3/4 視角下正面和側面交界的稜線也會亮起來，看起來比較像「發光的方塊」，而不是只有剪影周圍在發光。這是 §2.5 寫法本來就會有的效果。**可變形網格已解決**：光暈的亮度改由頂點色決定（法線越側對攝影機越亮），只在輪廓發光，見 §9。硬方塊退路仍有這個現象。
6. **Bedrock 的 up／down 轉 180° 和東／西命名**：依 Blockbench 的匯出慣例寫，還沒有在遊戲裡驗證過。進遊戲後先看頂面高光，以及側面高光是不是在靠近正面的那一側。

## 8. 向量臉（規格 §2.6）

照使用者提供的 SR2 截圖（`../references/sr2_face_1~5.png`）：**兩顆分得很開的小黑點眼睛、偏右的偷笑小嘴**，興奮或吃東西時嘴巴連續張成大 O（深紅褐內部＋亮粉紅舌頭），眼睛仍是小黑點。不是動漫大眼。

**野化**照 `../references/sr2_feral.png`（SR2 野化的粉紅史萊姆）：小黑點連續變成被怒眉眼瞼斜切的發光半月眼（白熱核心＋紅色同心環、煙霧暗框、外眼角上方一縷尖煙、細睫毛），嘴是偏左的細波浪撇嘴，臉中下方壓暗。用三個新參數 `feral`、`shade`、`mouthWave` 做，對照圖在 `face_feral.png`、`face_feral.gif`。

臉不是貼圖，是「一組 float 參數 → 每一幀算出多邊形」。同一套幾何寫了兩份，一行對一行：

| 檔案 | 作用 |
| :-- | :-- |
| `../work/face.py` | Python 參考實作：`FaceParams`（21 個參數，含 lerp／blend）、`PRESETS`（10 種表情）、`build_face(p, lod, pal)` 產生四邊形、`feral_palette(主色)`（野化配色依物種轉色相）、`FaceAnimator`（指數插值＋眨眼）、`raster()`（4× 超取樣的小型三角形光柵器，只給預覽用） |
| `SlimeFace.java` | 遊戲端草稿：`FaceParams` record、`Expr` enum（順序 = 同步 id）、`Palette.forBody(主色)`、用戶端 `State`、`render(PoseStack, VertexConsumer, light, params, distSq[, surface, palette])` 與同樣的幾何函式 |
| `../work/geo_render.py` 的 `draw_face()` | 把臉的頂點放到外殼正面前 0.02（每層再 +0.002），用同一台攝影機投影，所以 3/4 視角的臉是真的貼在殼上 |
| `../work/face_previews.py` | 產生 `face_expressions.png`、`face_morph.png`、`face_morph.gif` |
| `../work/feral_previews.py` | 產生 `face_feral.png`（原作對照、正面／3/4、白天／夜晚、單眼圖層拆解、平常→野化 8 格、遊戲內大小、各物種色調）與 `face_feral.gif`（平常 → 野化 → 平常） |

`SlimeFace.java` 已用替身類別（stub）在本機以 javac 編譯（`-Xlint:all` 無警告），並把 33 組輸出和 `face.py` 比對：10 種表情的一般與簡化版、平常→野化 7 個中間值、野化眨眼 3 個（eyeOpen 0.7／0.4／0.1）、3 種物種配色（蜂蜜、水窪、Tarr）。四邊形數量完全相同，座標與顏色差在 4.4e-6 以內。加了野化之後，其他 9 種表情的幾何和之前完全一樣（只有層號往後移）。Minecraft 本身的 API（`RenderTypes`、`VertexConsumer`、GeckoLib layer）沒有實際編譯過。

### 形狀怎麼組成

| 部位 | 幾何 | 層（往前 0.02 + 層 × 0.002） |
| :-- | :-- | :-- |
| 壓暗（`shade`） | 中心 (0, −1.3)、5.6 × 5.0 的大橢圓，`#3A0418`，不透明度 `0.62 × shade × (1 − smoothstep(0.3, 1, r))`，切 6 圈 × 32 段 | 0 |
| 腮紅 | 兩個 20 段扇形橢圓 0.75×0.32，`#FF8FB8`，不透明度 `blush × 0.6`，羽化 0.4 | 1 |
| O 嘴內部 | 上下唇之間填 `#5A0F24`；上下唇依橢圓輪廓 `2√(t(1−t))` 分開，高 = 0.85 × 寬 × `mouthOpen` | 2 |
| 舌頭 | 坐在下唇上的圓頂 `#FF5E8E` | 3 |
| 嘴線、下唇線、牙齒 | 二次貝茲 16 段的細線（寬 `lineW` 0.22）＋兩端半圓蓋；`mouthWave` 加 `0.09 × 寬 × sin(2πt)` 的波浪；顏色從 `#1A0A10`（閉嘴）漸變到 `#3A0818`（O 嘴邊緣），`feral` 時漸變成暗紅 `#6A081C`；`teeth` 的 4 顆白色小尖牙 | 4 |
| 煙霧暗框（`feral`） | 28 點扇形，中心不透明度 0.95、輪廓 0.5、羽化 0.3；外眼角上方一縷尖煙 | 5 |
| 眼睛（＋睫毛） | 小黑點 `#1A0A10`（top(u)／bottom(u) 之間填滿，12 欄）；閉眼時同一個形狀連續彎成短弧帶；`feral` 時長大並被怒眉眼瞼斜切，顏色變成 `#1A0610`；兩條寬 0.06 的細睫毛 | 6 |
| 光環 ×5（`feral`） | 巢狀橢圓 0.88／0.7／0.6／0.38／0.26，pale `#FFB8C8`／ring `#E8203C`／core `#FFF3F6`／ring2 `#B0102A`／core，全亮 | 7～11 |
| 反光點 | 半徑 `(0.04 + 0.08 × glint) × (1 − feral)` 的白點，80%，全亮光照 | 12 |

每個形狀外面都有 0.08 寬的羽化邊（內緣不透明、外緣 0），所以大圖和小圖都沒有鋸齒。

### 調整預設表情

1. 改 `../work/face.py` 的 `PRESETS`（只寫跟預設不同的參數），跑 `python3 -I face_previews.py ../examples expressions`，把 `face_expressions.png` 和左欄的原作截圖對照，也看下面的小圖。
2. `python3 -I face.py` 會輸出 10 種表情的自我測試圖 `face_selftest.png`（純桃紅底、沒有身體）和每張臉的四邊形數量。
3. 定案後同步改三個地方：`face.py` 的 `PRESETS`、`SlimeFace.java` 的 `Expr`、規格書 §2.6.2 的表格。改到形狀函式（`Eye`、嘴、`stroke`…）時，Java 的同名函式也要一起改。
4. 重跑 `face_previews.py`（三張圖）和 `make_previews.py`（`preview_slime.png` 用平常臉）；改到野化（`feral`／`shade`／`mouthWave` 或 face.py 開頭的 `FERAL_*`、`LID_*`、`RINGS`、`SMOKE_*`、`SHADE_*` 常數）時再跑 `python3 -I feral_previews.py ../examples`，和 `face_feral.png` 左上的原作截圖對照。

目前的預設值（沒列出的 = 預設 `eyeR 0.5, eyeOpen 1, eyeArc 0, eyeGap 5.6, eyeY 0.8, glint 0.3, mouthX 1.3, mouthY -0.6, mouthW 1.4, mouthCurve 0.6, mouthTilt 0.35, lineW 0.22`，其餘（含 `feral`、`shade`、`mouthWave`）0）：

| 表情 | 參數 |
| :-- | :-- |
| 平常 neutral | 全部預設（偏右的偷笑小嘴） |
| 開心 happy | `mouthW 1.8, mouthCurve 0.9, mouthTilt 0.4, eyeOpen 0.15, eyeArc 0.8` |
| 興奮 excited | `mouthOpen 0.9, mouthW 3.2, mouthX 0, tongue 0.6` |
| 飢餓 hungry | `mouthOpen 0.35, mouthW 1.8, mouthX 0.4, tongue 0.8, lookY -0.5` |
| 進食 feeding | `mouthOpen 1.0, mouthW 3.8, mouthX 0, tongue 0.4, eyeOpen 0.2, eyeArc 0.8` |
| 驚訝 surprised | `mouthOpen 0.9, mouthW 1.3, mouthX 0.2, eyeR 0.6` |
| 害羞 shy | `blush 0.8, mouthW 1.0, mouthCurve 0.5, lookX 0.6, lookY -0.3` |
| 煩躁 agitated | `mouthCurve -0.6, mouthTilt -0.3, mouthW 1.6, eyeR 0.45` |
| 睡覺 sleeping | `eyeOpen 0, eyeArc -0.8, mouthW 1.0, mouthCurve 0.2` |
| 野化 feral | `feral 1, shade 0.85, mouthWave 0.7, eyeGap 6.0, eyeY 0.9, glint 0, mouthX -0.3, mouthY -0.9, mouthW 2.1, mouthCurve -0.25, mouthTilt -0.35, lineW 0.2` |

### 動畫

- 伺服器只同步表情 id（`SynchedEntityData<Byte>`，`Expr.ordinal()`）。
- 用戶端每幀：`current = lerp(current, target, 1 - exp(-12·dt))`。20 fps 時每幀走剩下差距的 45.1%，約 0.25 秒走完 95%（`face_morph.png` 下方的曲線）。小嘴會一邊移到中間、一邊張成 O。
- 眨眼：每 2.5～6 秒一次，4 tick 內 `eyeOpen × (0.5 + 0.5·cos(2π·t/4))`，也就是 1 → 0 → 1，疊在目前的表情上。

### 實作上的決定

1. **`teeth` 參數保留**（0～1，O 嘴上緣的小尖牙），但野化預設表情改成照 `sr2_feral.png`：不張嘴、沒有牙。
2. **驚訝**改成 `mouthW 1.3, mouthOpen 0.9`（原本 1.6／0.7 張開是扁的，不像原作圖 3 的小 o）。
3. **眼睛與閉眼是同一個形狀**：圓點連續壓成弧帶，沒有交叉淡入淡出（半閉時才不會出現半透明雙影）。
4. **反光點**半徑 `0.04 + 0.08 × glint`，預設 0.3 時只有 0.064（幾乎看不到，符合原作）；全亮光照。
5. **層的前後距離**：`entityTranslucent` 會依距離排序四邊形，所以每層再往前 0.002。
6. **羽化邊 0.08**（不是 0.12）：五官很小，0.12 會讓細線變糊。
7. **臉的左右**：臉空間的 x 是「觀看者的右邊」= 模型 −x。`SlimeFace.render` 透過 `Surface` 把臉空間換到模型空間：`FLAT`（舊方塊）是 `(−fx, 6 + fy, −6 − dz)`；可變形身體用 `SlimeBodyMesh.facePoint`。進遊戲如果偷笑嘴跑到左邊，把 x 的負號拿掉。
8. **野化做成 3 個連續參數**，不是另一套臉：`feral`（眼睛＋暗紅嘴線）、`shade`（壓暗）、`mouthWave`（波浪嘴）。從平常插值到野化時，形狀都是**縮放與變形**：黑點長大、眼瞼從上方斜切下來（`smoothstep(feral/0.6)`，先到）、光環從光環中心長出來（`smoothstep((feral−0.15)/0.85)`，後到）、煙霧和睫毛從黑點長出來、反光點縮小；只有光環亮度、煙霧與壓暗的不透明度是淡入。所以沒有交叉淡入淡出的雙影（`face_feral.png` 的 8 格）。
9. **野化配色依物種轉色相**：`feral_palette(主色)`／`Palette.forBody(主色)` 把粉紅那一組的色相全部轉「物種色相 − 粉紅色相」，飽和度、明度不變 → 每種史萊姆都是暗框＋白熱核心，紅環變成自己的色調。使用者專案（`buildFeralEye`）在粉紅史萊姆上用的是 `#0C3052` 深藍框，和原作截圖不合；這裡照原作用深酒紅 `#1A0610`，移植時請換掉那個框色。
10. **光環與反光點全亮**（`SlimeFace.emissive(layer)` → `FULL_BRIGHT`、法線朝上），晚上眼睛會發光；煙霧、眼框、壓暗照一般光照。
11. **壓暗要切細**：大橢圓切成 6 圈 × 32 段，四邊形才會貼著彎曲的正面（只把頂點貼到表面，大四邊形的中間會沉進外殼，被深度測試擋掉）；邊緣靠近圓角的地方不透明度已經很低。

## 9. 受重力下垂的果凍身體（規格 §2.6A）

使用者要的是「底部像真的流體被重力壓扁、整體更平滑、更像 SR2」，所以身體不再是三個交叉的靜態方塊，而是**程式產生、每一幀變形的網格**。貼圖完全沒改（同一張 `pink_slime.png`、同一套 UV），像素格仍看得見；改的是形狀與光影。

| 檔案 | 作用 |
| :-- | :-- |
| `../work/body_mesh.py` | Python 參考實作：`build_base()`（圓角立方，每面 8×8 格，UV 對到 64×64 貼圖）、`deform()`（§2.6A.2）、`vertex_normals()`、`BodyAnim`（彈簧、內核延遲）、`face_surface()`（臉貼在變形後的正面）、`render_slime()`（預覽用的網格算繪器） |
| `SlimeBodyMesh.java` | 遊戲端草稿：同樣的幾何函式（一行對一行）、`Frame`（每幀變形＋法線）、`emitCore／emitShell／emitSheen／emitHalo`、`BodyAnim`；開頭註解寫了接在 renderer 的哪裡 |
| `../work/body_previews.py` | 產生 `body_sag.png`、`body_sag.gif`（所有姿勢都取自同一次模擬的跳躍） |

`SlimeBodyMesh.java` 已用替身類別以 javac 編譯（`-Xlint:all` 無警告），並和 `body_mesh.py` 比對：基礎網格的頂點、四邊形、UV 完全一致；三組參數（靜止、落地、空中）的變形位置、法線、臉的貼附點誤差都在 2e-6 模型像素以內。`SlimeFace.java` 加了 `Surface` 參數後，臉的頂點輸出和之前逐位元相同。

### 網格
- 外殼 12×12×12、內核 8×8×8，從圓角立方出發；倒角改成橢圓圓角，**側 3.5、頂 5.0、底 2.5**（內核 3.0／3.5／2.0）：頂部圓、貼地處收得緊，像 SR2 的軟糖。
- 每面切 8 格，格線放在 `0, 1, 2.5, 4, 6, 8, 9.5, 11, 12`（內核 0～8 每格 1）：**貼圖外圈那 1 px 自成一格**，所以每一格只取貼圖的一個區域（FRAME 或 FULL），不會跨區；靠近稜線的格子比較密，圓角才平滑。
- 頂點焊接後 386 個、四邊形 384 個（外殼、內核各一份）。舊方塊的倒角角落沒有 texel，網格的角落格改取同一列相鄰的外圈 texel（單色）。
- 頂點順序 TL、BL、BR、TR（從外面看逆時針），法線由變形後的相鄰頂點重算（面積加權），鼓起處的明暗會跟著動。

### 變形（數字見規格 §2.6A.2）
| 項目 | 做法 | 為什麼這樣調 |
| :-- | :-- | :-- |
| 重力下垂 | 水平 × `1 + sag × 1.2 × (1 − smoothstep(h))`，sag 預設 0.18 | 原本的 `(1−h)² × 1.6` 讓側面輪廓往內凹，看起來像撐開的裙子；改成 `1 − smoothstep` 側面是外凸的肚子，最寬處在離地約 1/5 高度（靜止：高 11.8、最寬 14.6、在 y 2.3） |
| 貼地 | `h < 0.16` 平滑權重：y × (1 − 0.6·w)、水平 +4%·w，只在 `ground = 1` 時 | 原本「h < 0.08 的頂點 y 直接設 0」在圓角底部會產生尖刺和一圈台階 |
| 圓頂 | `smoothstep(0.65, 1, h)` 權重：往中心收 7%，頂面中心最多抬高 0.9 px（越靠邊越少，像枕頭） | 原本整圈往上 0.3 px 只是平移，看不出圓 |
| 保持體積 | 高度 × `(1 + stretch) / (1 + 0.5 × sag)`；拉長時水平 × `1/√(1 + stretch)` | 壓扁時不再另外加寬（sag 已經變寬了），否則落地會變成 2 倍寬的煎餅 |
| 呼吸、晃動 | sag ±0.03、週期 2.4 秒；水平 × `1 + 0.02 sin(3t + 0.6y)` | 照規格 |
| 跳躍 | 蓄力 sag +0.15 → 空中 sag −0.12、高 ×1.12 → 落地瞬間 sag +0.3、高 ×0.8 → 彈簧 k 180、阻尼 14 回到 0 | 全部用同一個彈簧往目標走（蓄力、起跳也有一點回彈）；落地是直接設定位移的衝量；約 0.4 秒內回彈 1～2 次（`body_sag.png` 的曲線） |
| 內核 | 同一個變形場（h 一律用外殼高度 12 算），參數延遲 2 tick、偏離靜止值的幅度 ×0.6 | 另外加了**內核不可穿出外殼**：頂部至少低 1.5 px、側面至少內縮 1.5 px，不夠就把內核壓回去（落地瞬間內核還是空中的高瘦形狀，會從頂部穿出） |
| 臉 | 臉的每個頂點映射到變形後外殼正面上的點，沿表面法線往前 0.02（每層再 +0.002）；壓扁時 eyeGap、mouthW +8%，空中 eyeR +10%；正面轉到側面時淡出 | 平的臉貼在鼓起的正面上，嘴的下半會被外殼擋住，所以改成「貼」上去 |

### 光影（預覽與遊戲的對應）
- **明暗**：遊戲裡由 Minecraft 依我們送的法線算；預覽用平滑版的 §1.1（`0.75 + 0.3 × n·L`，L 在左上前方：頂 1.0、正面約 0.9、側面 0.84／0.66、底 0.5），逐頂點內插。
- **光澤（新的一層）**：`entityTranslucentCull` ＋ 1×1 白貼圖，頂點色＝頂部偏左前方的大片柔光（近白 `hl`，最多 60%）＋鼓起處的地面反光（亮粉紅 `l2`，最多 45%，規格 §2.6A.3 的「最寬那一圈亮一階」）。只送有顏色的四邊形，沿法線前移 0.01。這是 SR2 那種果凍光澤的來源；貼圖本身的像素高光仍在。
- **光暈**：外殼沿法線往外 0.5（= 舊的 inflate 0.5）；每個四邊形取它那一面外圈中間的 texel（60% 光色），亮度用頂點色 `0.15 + 1.5 × (1 − |n·v|)^1.5`（v = 往攝影機的方向）→ 光只在輪廓上。直接照貼圖的外圈畫的話，圓角上會出現舊方塊稜線的亮條。
- **接觸陰影**：腳下扁平的半透明深色橢圓，半徑 = 貼地那圈的寬度 × 0.98 ÷ (1 + 離地/10)，深度 42% × (1 − min(離地/16, 0.6))。遊戲裡可以用 `entityShadow` 類的 RenderType 畫一個圓角四邊形，或直接把原版影子半徑設成跟著 sag 變。
- 外殼仍用 `entityTranslucent`（不剔除，背面也畫，果凍才有厚度）；效能不夠就改 `entityTranslucentCull`。

### 和舊方塊的關係
- `pink_slime.geo.json` 不刪：它是 §2.6A.4 的退路（只能用靜態模型時），`preview_slime.png` 右下角與 `body_sag.png` 下排有對照。
- `preview_slime.png`、`face_expressions.png`、`face_morph.png`／`.gif` 現在都用下垂網格；`make_previews.render_view(box=True)`、`face_previews.Stage(box=True)` 可以畫回舊方塊。

### 待確認
1. Minecraft 26.x 的 submit 管線（`submitCustomGeometry`）與 `RenderTypes` 名稱依實際版本調整；每幀只有 2 × 386 個頂點要變形、重算法線，計算量很小；比較可能的成本是半透明四邊形的排序（外殼 384 個＋光澤約 1/4）。
2. 蓄力壓扁要伺服器在起跳前 3 tick 送實體事件；不做的話少了蓄力，其餘照常。
3. 落地衝量 sag +0.3 是強烈的卡通壓扁（高度剩靜止的 70%、寬 18.5）；嫌太誇張就把 `LAND_SAG` 改 0.2。
