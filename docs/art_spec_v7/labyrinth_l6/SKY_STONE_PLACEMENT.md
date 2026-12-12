# 天空區（L6）奶油粉石材：方塊與擺法（給地形）

畫法腳本：`paint_sky_stone.py`（16 px 單張、衍生方塊 JSON）＋ `paint_sky_stone_ctm.py`（連接＋隨機大圖）。
重跑：`python -I docs/art_spec_v7/labyrinth_l6/paint_sky_stone.py`。遊戲內檢查：`MCSLIME_CAPTURE_STAGE=review_sky_stone`。

## 連接＋隨機怎麼做的

用本專案已有的 `PositionTiledBlockModel`（blockstate `mcslime:position_tiled`，template + maps 形式），8×8 格一張 128 px 大圖：

- **連接**：每一面依「世界座標」取大圖裡對應的 16×16。一塊石頭可以跨 2~3 格，一層石沿整面牆連續；轉角兩面的層線高度一樣，所以層線會繞過轉角接上。8 格才重複，6×6 的牆看不到重複。
- **隨機**：每個方塊 4 組大圖，每一面依座標雜湊選一組。4 組的差別是有的石塊多切一刀（石塊大小不同）、表面細微差不同；每 16×16 的最外 1 px 四組相同，所以怎麼混都無縫。
- **不讀鄰居、不加 blockstate 屬性**：選這個是因為它在 26.3 NeoForge 已經在用（岩石、黏土、樹葉），不需要 ModelData、不影響 worldgen 速度，也不用在放方塊時算位置。

**擺法：照常放方塊就好**，接縫會自己對上。注意：

1. 同一面牆請用同一種石材連續鋪；想要不同大小的石頭，換 `ashlar` ↔ `coursing` ↔ `smooth` 一整段（例如牆基 2 層 `coursing`、牆身 `ashlar`、拱內或女兒牆 `smooth`）。
2. 半磚、階梯、牆（`*_slab`／`*_stairs`／`*_wall`）是 16 px 單張，不連接；用在簷口出挑、台階、矮牆。

## 方塊

| id | 用途 | 擺法 |
| :-- | :-- | :-- |
| `labyrinth_sky_ashlar` | 大方石牆身（層高 8／16／24 px 混用） | 圍牆、塔、遠方拱廊的主體 |
| `labyrinth_sky_coursing` | 4 px 細層 | 牆基 1~3 層、塔身的分段帶 |
| `labyrinth_sky_smooth` | 平滑大石板（接縫很淡） | 盲拱裡面（退一格）、女兒牆、簷口上面的頂 |
| `labyrinth_sky_copper_band` | 淡銅帶（平滑拉絲金屬，上緣亮線、下緣陰影線；連接，銅板接縫隨機） | 1 格高、間距 ≥ 10 格的水平帶 |
| `labyrinth_sky_cornice` | 簷口線腳（側面：頂線、線腳、齒飾、珠線） | 牆頂一層；外面再加一層 `labyrinth_sky_smooth_slab`（type=top）或倒置的 `labyrinth_sky_smooth_stairs` 做出挑 |
| `labyrinth_sky_pilaster` | 壁柱（可轉向） | 牆面外凸一格，axis=y；橫放 axis=x/z |
| `labyrinth_sky_voussoir` | 拱石（可轉向，柱軸＝拱圈走的方向） | 拱腳和拱圈兩側 axis=y；拱頂附近（拱圈接近水平）沿牆的方向 axis=x 或 axis=z |
| `labyrinth_sky_keystone` | 拱心石 | 拱圈最上面那一格 |
| `labyrinth_sky_arch` | 弧形拱肩（四分之一圓切角，facing 指向開口） | 把方洞的上角切成圓弧，見下面「圓拱」 |
| `*_slab` / `*_stairs` / `*_wall` | ashlar、coursing、smooth 三種都有 | 同原版 |

## 圓拱（倒 U）

開口從拱腳那一列開始往上，左右兩側是 `voussoir`（axis=y），開口最上一列放弧形拱肩 `labyrinth_sky_arch`，
上面再一列是拱頂：正中 `keystone`，其餘 `voussoir`（axis 沿牆方向：牆沿 x 用 axis=x，沿 z 用 axis=z）。
`labyrinth_sky_arch` 的 `facing` 一律指向開口（左肩指向右邊、右肩指向左邊）。

**3 格寬**（半徑 1）：開口最上一列 = `[arch part=r1 facing→右] [空] [arch part=r1 facing→左]`

```
 V  V  K  V  V      ← 拱頂列（K=keystone，V=voussoir 橫）
 v  a1 .  a1 v      ← 開口最上一列（a1 = arch part=r1）
 v  .  .  .  v      ← 開口（往下幾列都一樣）
```

**5 格寬**（半徑 2）：開口最上一列 = `[r2_side →] [r2_top →] [空] [r2_top ←] [r2_side ←]`，下面一列整列空著

```
 V  V  V  K  V  V  V
 v  as at .  at as v    ← as = part=r2_side，at = part=r2_top
 v  .  .  .  .  .  v
 v  .  .  .  .  .  v
```

- **盲拱（半嵌入）**：開口那幾格（含弧形拱肩那一列）的後面一格放 `labyrinth_sky_smooth`，開口本身是空氣；弧形切掉的地方會露出後面的平滑石。
- **穿透拱**：同一套，後面不放東西。
- 7 格以上的開口：中間多出來的格子在拱頂列放 voussoir 橫，r2 拱肩照樣放在兩端。
- 範例：`StageCaptureHelper.tickStageSkyStone`（`review_sky_stone`），左邊 5 格盲拱、右邊 3 格穿透拱。

全部方塊和舊的 `labyrinth_cream_brick` 一樣：不可破壞、吸塵器吸不走、擋住移動（已加進同樣的 tag）。
