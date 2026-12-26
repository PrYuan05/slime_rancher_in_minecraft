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

## 第二批：環境聲、吊燈、平台、大鐘

使用者 2026-12-23 試聽後選「照建議用」。`scripts/audio/build_ambient_sfx.py` 可以重做。事件 id 前面都有 `block.mcslime.`，檔案在 `assets/mcslime/sounds/world/`。

| 用在哪 | SR2 音檔 | 模組檔 | 事件 | 現在會不會響 | 依據 |
|---|---|---|---|---|---|
| 圓形噴泉 | `environment_waterfall_02` | `labyrinth_fountain_loop` | `labyrinth_fountain.ambient` | 要放音源方塊 | **錄影確認**：12-20 03:32 那段的 400～401 秒，貼著圓形噴泉跑過時最大聲（相關 0.42），走開就消失 |
| 牆上小水盆 | `environment_fountain_03` | `labyrinth_trough_loop` | `labyrinth_trough.ambient` | 要放音源方塊 | 只有檔名對得上 |
| 大水管 | `environment_lab_pipes_ambient_01` | `labyrinth_pipe_loop` | `labyrinth_pipe.ambient` | 會，靠近水管就有 | 檔名和 SR2 音源名稱對得上（`envLabPipes`） |
| 細銅管 | `environment_lab_pipes_bright_01` | `labyrinth_pipe_thin_loop` | `labyrinth_pipe_thin.ambient` | 會 | 同上（`envLabPipesBright`） |
| 格柵管口 | `environment_lab_pipes_grate_ambient_01` | `labyrinth_pipe_grate_loop` | `labyrinth_pipe_grate.ambient` | 會 | 同上（`envLabPipesGrate`） |
| 水族箱 | `environment_lab_aquarium_02` | `labyrinth_aquarium_loop` | `labyrinth_aquarium.ambient` | 要放音源方塊 | 同上（`envLabAquarium`） |
| 燈的電流聲，只有最近一盞 | `env_laby_electricity_lamp_01` | `labyrinth_lamp_hum_loop` | `labyrinth_lamp.hum` | 膠囊壁燈會；天空區 8 種燈合進 main 後自動會 | 只有檔名對得上 |
| 大吊燈偶爾晃動，6 種隨機 | `env_lamphangingmetal_large_01`～`06` | `labyrinth_lamp_swing_large_01`～`06` | `labyrinth_lamp.swing_large` | 環形吊燈合進 main 後自動會 | 只有檔名對得上；環形吊燈算大、直吊燈算小是我們自己分的 |
| 小吊燈偶爾晃動，5 種隨機 | `env_lamphangingmetal_small_01`～`05` | `labyrinth_lamp_swing_small_01`～`05` | `labyrinth_lamp.swing_small` | 直吊燈合進 main 後自動會 | 同上 |
| Waterworks 平台放下（27 秒） | `door_laby_waterworks_platform_release_01` | `labyrinth_waterworks_platform_01` | `labyrinth_waterworks_platform.lower` | 還沒有平台，先備好事件 | **錄影確認**：300.3 秒按開關，301.5 秒開始響 |
| 大鐘開關 | `discordantbell_switch_waterworks_02` | `labyrinth_bell_switch_01` | `labyrinth_bell.switch` | 還沒有大鐘，先備好事件 | 只有檔名對得上。`01` 和 `02` 對齊後只差 5 毫秒，是同一段旋律的兩種版本，不是前後順序 |
| 大鐘啟動 | `discordantbell_activate_01` | `labyrinth_bell_activate_01` | `labyrinth_bell.activate` | 同上 | 只有檔名對得上 |
| 大鐘敲一下，主音和回音各五種音高 | `discordantbell_ringprimary_01a`～`05a`、`ringsecondary_01a`～`05a` | `labyrinth_bell_ring_primary_01`～`05`、`…secondary_01`～`05` | `labyrinth_bell.ring_primary`、`…ring_secondary` | 同上 | 只有檔名對得上 |

- 沒選的：水盆 `environment_fountain_02`、大水管 `pipes_ambient_02`、格柵 `grate_ambient_02`、水族箱 `aquarium_01`、電流聲 `electricity_lamp_02`、大鐘開關 `switch_waterworks_01`。
- 沒接的：`discordantbell_switch_waterworks_03`（連續敲、越來越小聲），不確定 SR2 用在哪一刻。做大鐘時再決定。
- 處理：循環是整段音檔，尾端 2 秒和開頭交叉淡化，並去掉 30 Hz 以下。
- 音量用感知響度（LUFS）：環境聲 -30，燈的電流聲 -35，機關聲 -20。第一批的機關聲在 -18 到 -23。
- 試聽前拿掉的：`environment_fountain_05` 有明顯的水花聲，會規律重複；`pipes_ambient_03`、`grate_ambient_03`、`aquarium_03` 和同組的其他檔很像；`fountain_01`、`04`、`06` 有零星的突出聲響。
- 錄影另外確認到 `environment_waterfall_03`（9.7、222.4 秒；03:07 那段的 37.0 秒）和 `environment_waterfall_09`（222.8、383.7 秒），222 秒那次在有粉紅貝殼瀑布的紫色大廳，不確定是哪個水源。
- 水管、水族箱的聲音在錄影裡比對不出來。它們幾乎都是低音，容易被音樂蓋掉，所以不能當成「SR2 沒有用」。

### 環境聲怎麼響
`client/LabyrinthAmbienceClient` 在玩家周圍找聲音來源，不用在方塊的程式裡加任何東西。
- 每一種只有一個聲音，從最近的那個來源發出；最多同時 3 種，其他的淡出。
- 2 格內最大聲，到各自的距離變成無聲：噴泉 16、大水管／格柵／水族箱 12、水盆 10、細銅管 8、燈 6 格。從無聲到最大聲要 1 秒，不會突然跳出來。
- 吊燈 12 格內每 15 到 45 秒晃一聲。
- 都走「環境」音量，玩家可以單獨調。
- 距離和間隔是我們自己定的，SR2 的檔案裡沒有。

### 蓋建築的人怎麼接
**有專用方塊的**（新的水管、燈）：把方塊 id 加進 `data/mcslime/tags/block/ambience/<名稱>.json` 就好。名稱是 `labyrinth_pipe`、`labyrinth_pipe_thin`、`labyrinth_pipe_grate`、`labyrinth_lamp_hum`、`labyrinth_lamp_swing_large`、`labyrinth_lamp_swing_small`、`labyrinth_fountain`、`labyrinth_trough`、`labyrinth_aquarium`。還沒合進 main 的方塊要寫成 `{"id": "…", "required": false}`，不然整個標籤會失效。

**沒有專用方塊的**（噴泉、水盆、水族箱）：在水面或缸中央放一個隱形的音源方塊，可以泡在水裡。它看不到、點不到、沒有物品：
```java
McSlimeBlocks.LABYRINTH_SOUND.get().defaultBlockState()
        .setValue(LabyrinthSoundBlock.SOUND, LabyrinthAmbientSound.AQUARIUM)
        .setValue(LabyrinthSoundBlock.WATERLOGGED, true)
```
試放用 `/setblock ~ ~ ~ mcslime:labyrinth_sound[sound=labyrinth_fountain]`。

**平台和大鐘**：伺服器端發生的那一刻播一次，位置用平台或鐘的中央：
```java
level.playSound(null, x, y, z, McSlimeSounds.LABYRINTH_WATERWORKS_PLATFORM_LOWER.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
```
SR2 是按下開關 1.2 秒後平台才開始響。

`zoneLabyrinthAudio.glb` 有環境音源的位置和名稱（例如 `envLabPipes` 22 個、`envLabPipesGrate` 33、`envLabPipesBright` 11、`envLabAquarium` 6、`envLabAquariumSmall` 7、`envLabElectricity` 2），沒有寫播哪個音檔，要照名稱推。裡面沒有吊燈晃動和 `fountain` 的音源；水盆類是 `envLabWatertroughTiny` 13 個和 `envLabSplashPool` 7 個。塔 A 和 Waterworks 的座標由天空區和 waterworks-ref 整理在協調筆記夾。

測試：`LabyrinthAmbienceMixTest`（最多三種、越遠越小聲、不會跳、來源消失會安靜、兩個差不多近的不會搶來搶去）、`MechanismSoundsTest`（字幕、標籤裡的方塊都存在、音檔都是單聲道）。

## 第三批：新機關和最後一戰（使用者選好了，還沒在遊戲裡聽過）

`scripts/audio/build_new_mechanism_sfx.py` 可以重做。試聽檔 `audition_batch3.mp4`（不進 git），2026-12-25 傳給使用者；使用者在協調 session 回「其他照建議」，所以每項都用建議的那個。編號和影片裡一樣。第 5 項（按下彩虹球、長路露出來，`door_laby_cloudreveal_01`）先不放，因為我們的雲海不會降。

「檔名」表示只有檔名對得上；SR2 的素材裡沒有「哪個東西放哪個檔」的資料。事件名稱前面都是 `block.mcslime.`。

### 已經接好的（main 上的機關）
| 編號 | 何時響 | 事件 | SR2 音檔 | 依據 | 程式位置 |
|---|---|---|---|---|---|
| 1 | 圓門下沉，2.3 秒 | `labyrinth_bronze_door.open` | `door_laby_heavy_open_01`，中間剪短，「咚」落在門停住時 | 檔名 | `LabyrinthRoundDoorBlockEntity.sink` |
| 2 | 會升降的傳送門開關升起 | `portal_switch.rise` | `door_laby_pillar_quickrise_01` | 沒有專用的，最接近 | `PortalSwitchBlockEntity.begin` |
| 3 | 會升降的傳送門開關按過之後降下 | `portal_switch.sink` | `puzzle_switch_activate_close_02` | 檔名，不確定 | 同上 |
| 4 | 兩座石橋升起，一次一聲，從橋的正中間，48 格內聽得到；「咚」在 2.2 秒（橋走 2.0 和 2.3 秒） | `labyrinth_bridge.rise` | `door_laby_pillar_dreamlands_release` 拆開重組 | 沒有專用的，最接近 | `RisingRoutes.rise` |
| 4 | 水工廠步道升起，一次一聲，從步道的正中間，32 格內聽得到；「咚」在 3.1 秒 | `labyrinth_walkway.rise` | 同上，剪成 3.1 秒 | 沒有專用的，最接近 | 同上 |
| 17 | 站在不穩定牆旁邊，循環；被 Nullifier 打開時不響 | `unstable_wall.hum` | `discordantwall_idle_01` | SR2 把這種牆叫 Discordant Wall | 標籤 `ambience/unstable_wall` |
| 18 | 不穩定牆打開、關起來，從牆的正中間發出 | `unstable_wall.open`、`.close` | `discordantwall_harmonize_01`、`discordantwall_discord_01` | 檔名，哪個是開哪個是關是推的 | `UnstableWallBlock.refresh` |
| 19 | 站在穩定門旁邊，循環 | `stabilizing_gate.hum` | `stabilizinggate_idle_01` | 檔名 | 標籤 `ambience/stabilizing_gate`（大、小兩種門和道具版） |
| 20 | 光束接上裝置、斷掉 | `energy_link.connect`（原有）、`energy_link.disconnect` | `energybeam_connect_01`、`energybeam_disconnect_01` | 檔名 | `RadiantBeamNetwork.traceAndCharge` |
| 21 | 站在光束發射器旁邊，循環 | `light_beam.hum` | `energybeam_laser_active_01` | 檔名 | 標籤 `ambience/light_beam` |
| 22 | 彩虹火焰燒起來、持續、熄掉 | `rainbow_flames.start`、`.loop`、`.end` | `prisma_barrier_start`、`loop`、`end` | SR2 場景檔把火焰叫 PrismaBarrier | `client/FlameSoundClient` |
| 23 | 碰到彩虹火焰被彈開，一次一聲 | `rainbow_flames.burn` | `player_damage_prisma_01`～`03` 輪流 | 檔名，不確定 | `FlameBarrier.throwBack` |

- 更正：試聽時的表寫光束接上「沒有聲音」，不對。光球充滿時本來就會響 `energy_link.connect`。現在接到其他裝置也會響；還沒充滿的光球照舊等充滿才響，不會響兩次。
- 不穩定牆原本用的 `unstable_wall.crumble` 現在沒有地方用，事件和音檔先留著。
- 彩虹火焰現在地圖上還沒有會燒的牆（`FlameWalls.ON_THE_MAP` 是空的），要等火焰牆放進地圖才聽得到。

### 交接表：等 PR 合併後再接
聲音、字幕都已經在遊戲裡，只差在那些 PR 的程式裡播放。`level.playSound` 的音量 1 以下傳 16 格，超過 1 是 16 × 音量格。音高一律 1.0，不要再變速；長度都剪好了，不用另外停止。

**材質與模型組**

| 編號 | PR | 事件（`McSlimeSounds.`） | 在哪裡的哪一刻 | 音量（距離） | 現在放什麼 |
|---|---|---|---|---|---|
| 1 | 299、325 | `LABYRINTH_BRONZE_DOOR_OPEN` | 不用改播放的地方：井底青銅門用的就是 `LabyrinthRoundDoorBlockEntity.sink`。合併時這行和它上面兩行註解如果衝突，留 main 的 | 1.5（24 格） | `LABYRINTH_GRATE_DOOR_MOVE` 1.2 倍速 |

**迷宮組**

| 編號 | PR | 事件（`McSlimeSounds.`） | 在哪裡的哪一刻 | 音量（距離） | 現在放什麼 |
|---|---|---|---|---|---|
| 6 | 313 | `TARR_GROWTH_SPAWN` | `CoreFight.growOne`，換掉 `TARR_INFECT` | 1.5（24 格） | `TARR_INFECT` |
| 7 | 313 | `TARR_GROWTH_HIT` | `CoreFight.growthHit`，`--left[i] > 0` 那段。同一團至少隔 6 刻 | 1.0（16 格） | 沒有聲音 |
| 8 | 313 | `TARR_GROWTH_WASH` | `growthHit` 沖掉時：**不用改**，事件裡的檔已經換成更大的一聲。另外在 `barrierHit` 紅屏障被噴到時加一次，至少隔 6 刻 | 沖掉 1.5、屏障 1.0 | 沖掉已經有；屏障沒有 |
| 9 | 313 | `CORE_INTAKE_ACCEPT` | `CoreFight.takeShots`，`fed` 是 `IN` 或 `OPENED`，換掉 `VAC_HIT_PLORT` | 1.0（16 格） | `VAC_HIT_PLORT` |
| 10 | 313 | `CORE_INTAKE_REJECT` | `takeShots`，`fed` 不是 `IN`、`OPENED`，東西彈回來的那一刻 | 1.0（16 格） | 沒有聲音 |
| 11 | 313 | `CORE_SPRINKLER_START` | `CoreFight.opened(level, true)`，換掉 `RANCH_SPRINKLER`，位置在大廳中間 | 3.0（48 格） | `RANCH_SPRINKLER` |
| 12 | 313 | `CORE_SPRINKLER_RUN` | 和 11 同一刻一起播。整段 10 秒，和 `OPEN_TICKS` 200 刻一樣長，自己淡出 | 3.0（48 格） | 沒有聲音 |
| 13 | 313 | `CORE_BARRIER_RISE` | `CoreFight.startSecondPart`，換掉 `PRISMA_BARRIER_START`（0.7 倍速） | 3.0（48 格） | `PRISMA_BARRIER_START` |
| 14 | 313 | `CORE_BARRIER_BLOCK` | `CoreFight.barrierHit`，`!score.sprayBarrier()` 那段，位置是水打到的地方。至少隔 8 刻 | 1.0（16 格） | 沒有聲音 |
| 15 | 313 | `CORE_BARRIER_OPEN` | `opened(level, true)`，和 11 同一刻，屏障變紅 | 3.0（48 格） | 沒有聲音 |
| 16 | 313 | `CORE_FIGHT_WON` | `CoreFight.won`，在 `end(level)` 之前，位置在大廳中間 | 3.0（48 格） | 沒有聲音 |

- PR 310 疊在 313 上，方法名稱一樣，接一次就好。大廳半徑 44 格，所以整個大廳都要聽到的用 3.0。
- 第 7、8、14 項要限制次數，因為水會一直噴；上面的間隔是我估的，接好後聽了再調。
- 石橋離彩虹球開關大約 120 格，站在開關旁邊聽不到。要讓按的人也聽到，可以只對開關附近的玩家另外播一次，位置放在玩家往橋那個方向的 10 格處。這是選項，要不要做還沒問使用者。
- 開戰那一聲 `PRISMA_BARRIER_START` 沒有列在這次的項目，照舊。
- 有些機關組自己的測試會聽舊的聲音（像圓門的 `RoundDoorGameTests`），換事件時一起改。

### 還沒決定：會動的平台和水之塔的水閘
現在都借用銅柵拱門的 `labyrinth_grate_door.move`。它的「咚」在 3.3 秒，放慢成 0.8 倍後約 4.1 秒、加快成 1.1 倍後約 3.0 秒，都比東西停下來晚。下面的「新剪」都還沒做，也還沒給使用者聽。

| 東西 | 走多久 | 已經聽過的聲音裡有沒有適合的 | 新剪的話（SR2 音檔） |
|---|---|---|---|
| 水之塔從牆裡伸出來的平台（`Slide`） | 2.2 秒 | **有**：`labyrinth_bridge.rise`，「咚」正好在 2.2 秒 | 不用 |
| 夢境下沉的平台（`Sink`）：步道和大門 1.8 秒、塔中央的彎橋 1.4 秒、燈塔大門 1.2 秒 | 1.2～1.8 秒 | 沒有長度合的，`labyrinth_bridge.rise` 會晚 0.4～1.0 秒 | `door_laby_pillar_dreamlands_release`，和石橋同一個來源，各剪成剛好的長度。檔名就是夢境的石柱放下來，比用在石橋上更對 |
| 水之塔的水閘（`LabyrinthTowerGateBlock`） | 下層 2.0 秒、上層 1.6 秒 | 勉強：`labyrinth_bronze_door.open`，「咚」在 2.2 秒，上層會晚 0.6 秒，而且是石門的聲音 | `door_laby_watergate_open_01` 原速，「咚」原本在 2.7 秒，中間剪短成 2.0 和 1.6 秒。檔名就是迷宮水閘 |

### 最接近的替代聲音
SR2 裡沒找到專用的，或只能從檔名推：
- 沒有專用的：2（開關升起，用石柱快速升起）、4（石橋和步道，用迷宮石柱移動拆開重組）、8（焦油團沖掉，用同一組裡更大的一聲）。
- 不確定：3（開關降下）、10（投錯，是道具版花灑的）、18（哪個是開、哪個是關）、23（被火焰彈開）。
- 屏障消失：SR2 沒找到，沒有放，最後一下直接接勝利。

### 做法和檢查
- 音量：機關 -20 LUFS，靠近才聽得到的循環 -30，火焰的循環 -26，花灑出水 -24，勝利 -18。
- 39 個新檔都是單聲道，頭尾沒有爆音，循環接縫的跳動和聲音本身差不多大。被水噴到用的是模組裡原有的 `tarr_growth/wash_01`～`07`（它就是 `tarrgrowth_hit_01`～`07`），火焰燒起來用原有的 `prisma_barrier_start`，沒有重複放檔。
- 試聽時石橋和步道是三段分開選，現在各合成一個檔，聽起來和試聽影片裡接起來的那段一樣。
- 沒選的：1A、2B、3B、4B（`door_laby_terrarium_goldroom_pillar_01`）、11B（`gadget_hydroshower_activate`）、12B（`hydro_shower_loop_02`）、16B（再疊 `core_stabilize_01`）、17B（`discordantwall_idle_02`）、19B（`stabilizinggate_idle_03`）、21B（`energybeam_node_active_01`）。
- 拿 284 個候選檔和使用者兩段 SR2 錄影比過，新確認的只有 `puzzle_switch_door_slide_01`（分數 99）。最後一戰、火焰、不穩定牆在錄影的聲音裡都沒有可靠的對應。

## 查過、不要用錯的
- `puzzle_switch_door_slide_01` 不當銅柵拱門的開門聲。錄影裡它和球形開關的啟動聲在同一刻響（12-20 03:07 那段的 16.9 秒）。2026-12-25 逐格看過：那一刻開關旁邊的三根石柱沉進地板，約 2 秒，開關本身沒有動。之前寫「是開關自己的蓋子」是錯的。
- `environment_geyser_01`～`02` 不是開始噴的聲音，是 20 秒左右的連續環境聲。SR2 沒有另外的開始聲檔名；持續聲淡入就是開始。
- 地圖全息的持續聲：沒有對應的檔名，先不加。
