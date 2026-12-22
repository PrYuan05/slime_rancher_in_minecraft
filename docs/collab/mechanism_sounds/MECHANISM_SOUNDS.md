# 灰色迷宮機關音效

素材全部來自 SR2（`sr2_resource/Assets/Audio/SFX`），由 `scripts/audio/build_mechanism_sfx.py` 產生。模組檔在 `assets/mcslime/sounds/world/`，事件 id 前面都有 `block.mcslime.`。

## 第一批對照表

| SR2 來源檔 | 模組檔 | 事件 | 用在哪、何時響 | 依據 |
|---|---|---|---|---|
| `door_laby_switch_simple_press_01` | `labyrinth_switch_press_01`（6.9 秒） | `labyrinth_switch.press` | 簡易開關按下。main 還沒有這個方塊，先備好事件 | 音檔名和 SR2 物件名 `labySwitchSimple` 對得上；錄影裡沒有按到這種開關 |
| `door_laby_watergate_open_01`（4 秒） | `labyrinth_water_gate_move_01`（11.1 秒） | `labyrinth_water_gate.move` | 13×17 大水閘門開始打開、開始關上時各一次，從門面中央，24 格內聽得到 | 只有檔名對得上。SR2 有 `labyWater_gate01` 和 `objLaby_waterGateDoor01` 兩種水閘，不確定原本給哪一種 |
| `geyser_continuous_01`（4.8 秒） | `geyser_spout_loop`（3 秒循環） | `geyser.spout` | 間歇泉噴水期間 | 檔名；和下一列是一對。錄影比對分數 7.6，不算數 |
| `geyser_end_01` | `geyser_spout_end_01`（1.5 秒） | `geyser.spout_end` | 聽得到的間歇泉停下來時一次 | **錄影確認**：123.7、321.8、549.1 秒 |
| `door_laby_glass_dissolve_open_01` | `labyrinth_wheel_door_open_01`（2.8 秒） | `labyrinth_wheel_door.open` | 輪窗門打開時一次，從整扇門中央，32 格內聽得到 | 只有檔名對得上，錄影裡認不出門聲。使用者 2026-12-23 試聽後從玻璃消散／`ornate`／`runes` 選了玻璃消散 |
| `door_laby_heavy_open_01` | `labyrinth_grate_door_move_01`（6.5 秒） | `labyrinth_grate_door.move` | 銅柵拱門下沉或升起時一次。方塊還沒進 main，先備好事件 | 只有檔名對得上，錄影裡認不出門聲。使用者 2026-12-23 試聽後從 `heavy`／`lavagrate` 選了 `heavy` |

「錄影確認」是拿音檔的波形去比對使用者 2026-12-20 03:32 的 SR2 螢幕錄製。真的播過的會得到 14 到 150 分，沒播過的在 8 分以下。同一段錄影也確認球形開關用的是 `portal_switch_activate`（300.3、391.1 秒），模組原本就用對了。

主要參考影片 `RPOdy1XP2WI` 這次沒有查到：2026-12-23 YouTube 要求登入確認不是機器人，照規則停止。

## 處理方式
- 單發：剪掉開頭靜音，頭 1.5 毫秒、尾 0.3 秒淡出，沒有爆音。
- 間歇泉循環：取平穩的一段，尾端 1 秒和開頭等功率交疊。接縫的跳動 0.003，比聲音本身相鄰取樣的變化（0.065）小。
- 大水閘門：原檔 4 秒，我們的門走 10 秒。中段的滾動聲用重疊的小段延長，大小跟著門的速度，最後的撞擊落在門停下的時候。
- 音量：門和開關 −15 dB（和現有的影子門、Plort 門相同）；會一直重複的水閘門 −18 dB、間歇泉 −19 dB。

## 怎麼接

**間歇泉**（`labyrinth_geyser`、`labyrinth_geyser_small`，天空區分支）。`mcslime:geyser` 已經接好。`LabyrinthGeyserBlockEntity` 的用戶端 ticker 每刻加一行，持續聲、結束聲、距離和同時數量都由 `client/GeyserSoundClient` 處理：
```java
GeyserSounds.near(l, p, geyser);          // p 是中心格
```
方塊實體加 `implements GeyserSounds.Source`：
```java
@Override public boolean spouting() { return !isRemoved() && height > 0.3F; }
```
- 最近的 3 座才出聲，16 格外聽不到，走遠只會淡出，不會播結束聲。
- 踩上去的 `GEYSER_BOOST` 不用改。

**簡易開關**：伺服器端按下的那一刻
```java
level.playSound(null, pos, McSlimeSounds.LABYRINTH_SWITCH_PRESS.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
```

**銅柵拱門**：伺服器端開始移動的那一刻，只由一格播，位置用整扇門的中央
```java
level.playSound(null, x, y, z, McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get(), SoundSource.BLOCKS, 1.5F, 1.0F);
```
- 用 `heavy` 時門走 65 到 70 刻，停下時剛好對到第二聲撞擊（約 3.4 秒）。用 `lavagrate` 時走約 180 刻。
- 升起時用同一個事件，pitch 0.95。

**輪窗門**：不用接。門被旗標打開時，第一格會找出整扇門，只從中央播一次。讀檔時早就開著的門不會出聲。

## 測試
- 單元測試：`GeyserMixTest`（停止後循環會結束、每次只有一個結束聲、同時數量）、`MechanismSoundsTest`（每次移動一聲、聲音和門一樣長、中英文字幕）。
- GameTest：`wheel_door_sound`、`water_gate_sound`。

## 第二批（只列表，還沒做）

| SR2 音檔 | 長度 | 建議用在哪 | 依據 |
|---|---|---|---|
| `door_laby_waterworks_platform_release_01` | 27.3 秒 | Waterworks 按下球形開關後平台放下 | **錄影確認**：300.3 秒按開關，301.5 秒開始響 |
| `environment_fountain_01`～`06` | 11.6～19.8 秒 | 水盆、噴水裝飾的循環，每種水盆固定用一個 | 只有檔名 |
| `environment_lab_pipes_ambient_01`～`03` | 17.9～21.6 秒 | 大水管旁的循環 | 檔名和 SR2 音源名稱對得上 |
| `environment_lab_pipes_bright_01` | 11.7 秒 | 細銅管旁的循環 | 檔名和 SR2 音源名稱對得上 |
| `environment_lab_pipes_grate_ambient_01`～`03` | 18.5～24.6 秒 | 有格柵的管口 | 檔名和 SR2 音源名稱對得上 |
| `environment_lab_aquarium_01`～`03` | 27.7～33.3 秒 | Waterworks 水族箱房間 | 檔名和 SR2 音源名稱對得上 |
| `env_lamphangingmetal_large_01`～`06`、`small_01`～`05` | 0.6～2.2 秒 | 吊燈偶爾晃動一聲，隨機挑附近一盞 | 只有檔名 |
| `env_laby_electricity_lamp_01`～`02` | 7.1、8.1 秒 | 燈的電流聲，只給最近一盞，很小聲 | 只有檔名 |
| `discordantbell_switch_waterworks_01`～`03` | 8.8～15.5 秒 | Waterworks 的大鐘開關 `labySwitchBell`，三段順序不確定 | 檔名和物件名 |
| `discordantbell_activate_01` | 4.8 秒 | 大鐘啟動 | 只有檔名 |
| `discordantbell_ringprimary_01a`～`05b`、`ringsecondary_01a`～`05b` | 0.5～2.2 秒 | 大鐘的主音和回音，五種音高 | 只有檔名 |

環境循環會沿用間歇泉的做法：只放最近的幾個，走遠淡出。

`zoneLabyrinthAudio.glb` 有環境音源的位置和名稱（例如 `envLabPipes` 22 個、`envLabPipesGrate` 33、`envLabPipesBright` 11、`envLabAquarium` 6、`envLabAquariumSmall` 7、`envLabElectricity` 2），沒有寫播哪個音檔，要照名稱推。裡面沒有吊燈晃動和 `fountain` 的音源；水盆類是 `envLabWatertroughTiny` 13 個和 `envLabSplashPool` 7 個。塔 A 和 Waterworks 的座標由天空區和 waterworks-ref 整理在協調筆記夾。

## 查過、不要用錯的
- `puzzle_switch_door_slide_01` 不當銅柵拱門的開門聲。錄影裡它和球形開關的啟動聲在同一刻響、一樣大聲（12-20 03:07 那段的 16.9 秒），推測是開關自己的蓋子在滑動，不確定。
- `environment_geyser_01`～`02` 不是開始噴的聲音，是 20 秒左右的連續環境聲。SR2 沒有另外的開始聲檔名；持續聲淡入就是開始。
- 地圖全息的持續聲：沒有對應的檔名，先不加。
