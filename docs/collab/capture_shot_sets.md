# 一次拍多組（`MCSLIME_SHOT_SETS`）

每開一次遊戲要好幾分鐘，`game.lock` 又讓所有 session 的拍攝排隊，所以能一起拍的就一次拍完。

## 用法

```powershell
$env:MCSLIME_CAPTURE_STAGE = 'labyrinth_l1'
$env:MCSLIME_SHOT_SETS     = 'l6,zone:plants rock,main'
$env:MCSLIME_M4_MATCH      = '^(l6_twin_island|zone_ruby_grass_close|lava_hub)$'
./gradlew.bat runClient
```

- `MCSLIME_SHOT_SETS`：用逗號分隔的機位組，依序接成一串。`名稱:參數` 會把冒號後面的文字交給該組（例如 `zone:plants rock`）。
- `MCSLIME_M4_MATCH`：照舊用名稱正規式從**全部**機位裡挑要拍的。
- 不設 `MCSLIME_SHOT_SETS` 時，行為和以前完全一樣（`MCSLIME_L6_SHOTS`、`MCSLIME_ZONE_SHOTS` 照舊可用）。
- 不認得的組名會在 log 印 `[SETS] unknown shot set`，其他組照拍；開頭會印 `[SETS] ... -> N shots`。

## 目前有的組

| 組名 | 內容 | 在哪裡註冊 |
| --- | --- | --- |
| `main` | 迷宮 L1 主要機位（含各 PR 加的 `r20_`、`r21_`、`r22_` 等） | main |
| `l6` | 天空區 L6 機位 | #94（合進 main 時加一行） |
| `zone` | 材質區域測試草地／岩石（參數 `plants`、`rock`） | #110（合進 main 時加一行） |

## 新增一組

在 `StageCaptureHelper` 的 `SHOT_SETS` 靜態區塊加一行，builder 填好 `l1Shots`／`l1Names` 即可：

```java
SHOT_SETS.put("l6", arg -> l6Shots());
SHOT_SETS.put("zone", arg -> zoneShots(arg));
```

## 限制

- 需要不同**版本**的對照（改前／改後）還是得分開開遊戲；同一版本裡的不同機位組才能合併。
- 需要切換時段（中午／午夜）的拍攝目前仍各自一次。
