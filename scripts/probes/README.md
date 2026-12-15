# 一次性的主世界探測（不在正式拍照流程裡）

2026-12-15 主世界地形 session 用來查兩件事：高度圖是否和實際方塊不符、島上有沒有原版生態系、以及 Starlight 的橘色水池是什麼。

## 用法
1. 複製：`cp scripts/probes/OverworldProbe.java.txt src/devClient/java/com/pryuan/mcslime/client/OverworldProbe.java`
2. 套掛鉤：`git apply scripts/probes/overworld_probe_hook.patch`（掛在 `archipelago_terrain` stage）
3. 拍照：`MCSLIME_CAPTURE_SEED=777 MCSLIME_OW_PROBE=1 MCSLIME_OW_FLUIDS=1 bash scripts/capture/capture.sh archipelago_terrain '^arch_'`
   - `MCSLIME_ARCH_FROM=2` 只從第 3 個鏡頭點開始。
4. 看 log 的 `[OwProbe]` 行。用完把兩個檔還原，不要 commit 進 devClient。

## 會印什麼
- `heightmap`：鏡頭點四周 97×97（每 2 格）比對 MOTION_BLOCKING_NO_LEAVES／WORLD_SURFACE 和由上往下掃到的方塊。
- `surface biomes`：同一範圍地表方塊所在的生態系。
- `biome source`：半徑 2600、每 32 格的生態系統計，以及原版生態系出現的位置。
- `odd fluids`／`pool`：非水的流體（熔岩等），分成水池，印座標、landform、structure 和該欄方塊。
