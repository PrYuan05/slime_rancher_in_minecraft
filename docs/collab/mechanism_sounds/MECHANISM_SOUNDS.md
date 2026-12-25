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

## 第三批：新機關和最後一戰（等使用者聽，還沒進遊戲）

`scripts/audio/build_new_mechanism_sfx.py` 可以重做。試聽檔 `audition_batch3.mp4`（5 分 40 秒，不進 git），2026-12-25 傳給使用者。編號和影片裡一樣，**粗體**是建議。`sounds.json` 還沒有這些事件。

「檔名」表示只有檔名對得上；SR2 的素材裡沒有「哪個東西放哪個檔」的資料。

| 編號 | 用在哪、何時響 | 選擇（SR2 音檔） | 依據 | 現在放什麼 |
|---|---|---|---|---|
| 1 | 井底青銅門（PR 299）和圓門打開，2.3 秒 | A `door_laby_heavy_open_01` 原速整段；**B** 同一個檔，中間剪短，「咚」落在門停住時 | 檔名 | `labyrinth_grate_door.move` 快放 1.2 倍，它就是 `door_laby_heavy_open_01` |
| 2 | 彩虹球開關升起（PR 315），約 2 秒 | **A** `door_laby_pillar_quickrise_01`；B `puzzle_switch_door_slide_01` | **開關專用的 SR2 沒找到**。A 的檔名是石柱快速升起；B 在錄影裡是石柱沉進地板 | `labyrinth_grate_door.move` 快放 1.35 倍 |
| 3 | 彩虹球開關按過之後降下（PR 315），約 1.7 秒 | **A** `puzzle_switch_activate_close_02`；B 和 2B 同一個 | A 檔名是機關開關啟動、關上，不確定 | 同上 |
| 4 | 石橋（PR 311）和水工廠步道（PR 328）升起：開始、過程（循環）、到定位 | **A** `door_laby_pillar_dreamlands_release` 拆三段；B `door_laby_terrarium_goldroom_pillar_01` 拆三段 | **橋和步道專用的 SR2 沒找到**。兩個都是迷宮石柱移動 | 沒有聲音 |
| 5 | 按下彩虹球、長路露出來，疊在石橋聲音下面 | **`door_laby_cloudreveal_01`** | 檔名。SR2 這時雲海會降；我們的不會，所以可放可不放 | 沒有聲音 |
| 6 | 焦油團長出來（PR 313，以下到 16 都是） | **`tarrgrowth_spawn_01`、`02`** 輪流 | 檔名 | `tarr.infect` |
| 7 | 焦油團被水噴到，還沒沖掉 | **`tarrgrowth_hit_01`～`07`** 輪流 | 檔名 | 沒有聲音 |
| 8 | 焦油團沖掉；紅屏障被水噴到 | **`tarrgrowth_large_hit_01`～`09`** 輪流 | **沖掉專用的 SR2 沒找到**，這是同一組裡更大的一聲 | 沖掉放 `tarr_growth.wash`，它就是 `tarrgrowth_hit_01`～`07`；紅屏障沒有聲音 |
| 9 | 投入口投對 | **`core_hydroshower_filled_01`～`03`** 輪流 | 檔名 | `vacpack.hit_plort` |
| 10 | 投錯彈回 | **`gadget_hydroshower_error`** | 檔名，是道具版花灑的，不確定 | 沒有聲音 |
| 11 | 花灑打開 | **A** `hydro_shower_activate_01`、`02`；B `gadget_hydroshower_activate` | 檔名 | `ranch.sprinkler` |
| 12 | 花灑出水，循環 10 秒 | **A** `hydro_shower_loop_01`；B `hydro_shower_loop_02` | 檔名 | 沒有聲音 |
| 13 | 第二段開始，屏障升起 | **`tarrgrowth_large_shield_up_01`** | 檔名 | `prisma_barrier.start` 降低音高 |
| 14 | 花灑沒開時噴屏障 | **`tarrgrowth_large_shield_reflect_01`、`02`** 輪流 | 檔名 | 沒有聲音 |
| 15 | 花灑開了，屏障變紅 | **`tarrgrowth_large_shield_down_01`** | 檔名 | 沒有聲音 |
| 16 | 打贏 | **A** `laby_core_boss_victory_fanfare`；B 再疊 `core_stabilize_01` | 檔名。**屏障消失專用的 SR2 沒找到**，最後一下直接接勝利 | 沒有聲音 |
| 17 | 站在不穩定牆旁邊，循環 | **A** `discordantwall_idle_01`；B `discordantwall_idle_02` | SR2 把這種牆叫 Discordant Wall | 沒有聲音 |
| 18 | 不穩定牆打開、關起來 | **`discordantwall_harmonize_01`、`discordantwall_discord_01`** | 檔名，哪個是開哪個是關是推的 | `unstable_wall.crumble`，是 `slimegate_crumble` 的聲音 |
| 19 | 站在穩定門旁邊，循環 | **A** `stabilizinggate_idle_01`；B `stabilizinggate_idle_03` | 檔名 | 沒有聲音；物品穿過去的聲音已經有了 |
| 20 | 光束接上接收器、斷掉 | **`energybeam_connect_01`、`energybeam_disconnect_01`** | 檔名 | 沒有聲音 |
| 21 | 光束亮著，循環 | **A** `energybeam_laser_active_01`，放在發射器；B `energybeam_node_active_01`，放在被照到的投射器。可以都要 | 檔名 | 沒有聲音 |
| 22 | 彩虹火焰燒起來、持續、熄掉 | **`prisma_barrier_start`、`loop`、`end`** | SR2 場景檔把火焰叫 PrismaBarrier | 沒有聲音 |
| 23 | 碰到彩虹火焰被彈開 | **`player_damage_prisma_01`～`03`** 輪流 | 檔名，不確定 | 原版受傷聲 |

- 音量：機關 -20 LUFS，靠近才聽得到的循環 -30，火焰的循環 -26，花灑出水 -24，被水噴到 -22，勝利 -18。
- 檢查過：61 個檔都是單聲道、頭尾沒有爆音、循環接縫的跳動不比聲音本身大。
- `core_stabilize_01`、`laby_core_boss_victory_fanfare` 原檔是立體聲，這裡先混成單聲道；確定要用時勝利聲可以保留立體聲。
- 拿 284 個候選檔和使用者兩段 SR2 錄影比過，新確認的只有 `puzzle_switch_door_slide_01`（分數 99）。最後一戰、火焰、不穩定牆在錄影的聲音裡都沒有可靠的對應。
- 會連續觸發的（7、8、14）接進遊戲時要限制次數，不然水一直噴會疊成一片。

## 查過、不要用錯的
- `puzzle_switch_door_slide_01` 不當銅柵拱門的開門聲。錄影裡它和球形開關的啟動聲在同一刻響（12-20 03:07 那段的 16.9 秒）。2026-12-25 逐格看過：那一刻開關旁邊的三根石柱沉進地板，約 2 秒，開關本身沒有動。之前寫「是開關自己的蓋子」是錯的。
- `environment_geyser_01`～`02` 不是開始噴的聲音，是 20 秒左右的連續環境聲。SR2 沒有另外的開始聲檔名；持續聲淡入就是開始。
- 地圖全息的持續聲：沒有對應的檔名，先不加。
