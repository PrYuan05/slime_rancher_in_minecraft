# mcslime 工作流程（WORKFLOW）

以下都在 Git Bash 執行，以 worktree 根目錄為工作目錄。規則總表在 [CLAUDE.md](../../CLAUDE.md)，這裡寫實際做法和踩過的坑。

## 1. 開工
1. 開分支：
   ```bash
   git -c http.sslBackend=schannel fetch origin
   git worktree add .claude/worktrees/<名> -b claude/<分支> origin/main
   ```
2. 查重疊：`gh pr list`，看有沒有 PR 在改同一批檔案。
   - 要改共用畫面時，告訴協調 session 要改什麼，等它明確回「可以」才動手。
3. 長期分支每一輪開始前，先合最新 main（`git merge origin/main`），合完要先編譯。
   - `StageCaptureHelper` 幾乎每個 PR 都會衝突。合併時曾經弄丟過大括號。

## 2. 改檔
- **CRLF**：Java、lang、json 都是 CRLF。用 Python 改時這樣做：
  ```python
  s = open(p, encoding='utf-8', newline='').read()
  assert s.count(old) == 1
  s = s.replace(old, new)
  open(p, 'w', encoding='utf-8', newline='').write(s)
  ```
  - 用 Write 工具新建的檔是 LF，要轉成 CRLF。
- **Python**：
  - 一律用 `python -I`。
  - 路徑用環境變數傳。**不要把 .sh 路徑當參數傳給 python**，Windows 的 py launcher 看到 shebang 會改用 bash 跑那個檔。
  - `python -I` 會忽略 PYTHONIOENCODING，要輸出中文就直接寫檔，指定 utf-8。
- **sounds.json**：
  - 用文字插入（插在 `"block.mcslime.incinerator.burn": {` 前面）。不要用 `json.dumps` 重寫整檔。
  - 改完用 `json.loads` 驗證，並確認 key 沒重複、每個 ogg 都存在。
  - 兩個 PR 從同一個錨點插入，合併時一定衝突。git 會把兩邊共用的結尾只留一份，解完要手動補回。
- **新 Mat**：在 enum 尾端加，然後加 palette 對照；必要的話也改 `stopsBeam` 或 `solidAt`。
- **API 名稱查證**：
  - 解開 `build/moddev/artifacts/minecraft-patched-26.3.0.118-sources.jar` 再 grep。
  - 例：26.3 沒有 `Blocks.WHITE_WOOL`，要用 `Blocks.WOOL.pick(DyeColor.WHITE)`；豬是 `EntityTypes.PIG`。
- **26.3 格式陷阱（#184、#185 踩過）**：
  - **掉落表（loot table）**：只認 `modifier`、`condition`，條件物件用 `"type"`。
    - 舊的 `functions`／`function`／`conditions`／`"condition": "<id>"` **不會報錯，會被默默忽略**。表照樣載入，但只剩「掉什麼」，數量、工具、機率、方塊狀態全失效。
    - 所以「表有載入」不代表寫對。`LootTableFormatTest` 會擋舊鍵，GameTest `loot_tables_26_3` 會實際擲掉落。
    - 舊 `block_state_property` 改成 `{"type":"minecraft:match_block","blocks":…,"state":{…}}`。
    - 剪刀、絲綢之觸直接寫原版 predicate 參照：`"condition": "minecraft:tool/can_shear"`、`"minecraft:tool/can_silk_touch"`。
    - 寫新表先照原版同類表：解開 `minecraft-patched-26.3.0.118-merged.jar` 的 `data/minecraft/loot_table/blocks/<名>.json`。半磚看 `oak_slab`，作物看 `carrots`，樹葉看 `oak_leaves`，多格方塊只掉一次看 `red_bed`。
    - 舊表可以用 `docs/collab/loot/convert_loot_26_3.py --check` 檢查。
  - **方塊物品保留狀態**：
    - 掉落用 `{"type":"minecraft:copy_state","block":…,"properties":[…]}`。
    - 創造分頁的物品要設 `DataComponents.BLOCK_STATE`（`BlockItemStateProperties.EMPTY.with(prop, value)`）。
    - 物品模型用 `minecraft:select`，`property: minecraft:block_state`、`block_state_property: <名>`。
  - **多格方塊**：
    - 一格被挖掉、其他格經 `updateShape` 變空氣時，**每一格都會跑一次掉落**。
    - 要在掉落表加狀態條件（只有主格掉），並在 Block 覆寫 `getDrops`。
    - 創造模式在 `playerWillDestroy` 用 `UPDATE_SUPPRESS_DROPS` 拆其他格。
  - **API 名稱**：
    - `PushReaction` 沒有 `DESTROY`，要用 `POPPED`。
    - 生物類型在 `EntityTypes`（`EntityTypes.ZOMBIE`），不在 `EntityType`。
    - `updateShape` 的參數是 `(state, LevelReader, ScheduledTickAccess, pos, dir, neighborPos, neighborState, RandomSource)`。
    - 擲掉落用 `Block.getDrops(state, level, pos, blockEntity, breaker, tool)`。
  - **git-bash 的 `sed -i` 會吃掉 CR**：改完 Java、json 後要用 Python 轉回 CRLF。

## 3. 測試
- 都要先拿遊戲鎖。腳本會處理：`bash scripts/capture/build_then_capture.sh`、`bash scripts/capture/gametest.sh`。
- **單一類別**：
  ```bash
  ./gradlew.bat --no-watch-fs test --rerun --console=plain --tests "com.pryuan.mcslime.world.labyrinth.LabyrinthLayoutTest"
  ```
  - **一定要加 `--rerun`。** 不加的話 Gradle 會用快取，顯示 SUCCESSFUL 但其實沒跑。
  - 看 `build/test-results/test/*.xml` 的 tests 和 failures 數。
  - 失敗訊息用 `grep -o 'message="[^"]*"'` 抓。
  - 印出來的探測行（例如 `[sluice]`）也只有重跑才會更新。
- **全部**：`./gradlew.bat build`，約 4–5 分鐘。
- **GameTest**：`./gradlew.bat runGameTestServer`，要看到 `All 60 required tests passed`。
- **runData**：改了 `StoryStructureBuilder`、`LabyrinthGateway`、`RainbowArch` 之後要跑，產物是 `src/generated/.../structure/story/*.nbt`。
- **收尾**：runClient、runData、runGameTestServer 之後都要跑：
  ```bash
  git checkout -- src/generated/resources/assets/mcslime/models/block/
  ```
  產生器會把沒改的模型改寫成 LF，造成只有換行差異的 diff。這個指令只在自己的 worktree 跑，不能在主 checkout 跑。
- **背景跑 gradle**：要加 timeout，log 寫到檔案。曾經卡住約 2 小時完全沒輸出。
- **兩個環境問題，重跑即可**：
  - runClient 回傳 −805306369 或 0xC000041D。
  - `git add` 偶爾出現 `.git/objects` Permission denied。

## 4. 拍照
- 用腳本：
  ```bash
  bash scripts/capture/capture.sh <stage> <截圖檔名 regex>
  ```
  其他 `MCSLIME_*` 變數先 export 再執行。stage 和變數的清單見 ARCHITECTURE.md 第 8 節。
- **遊戲鎖**：
  - 位置：主 checkout 的 `docs/collab/locks/game.lock`（目錄），裡面的 `owner` 檔寫是誰拿的。
  - 釋放前比對 token，只刪自己的鎖。
  - 別人拿著鎖時，等它放掉。
- **卡住**：5 分鐘沒新截圖，就殺掉自己 worktree 的 java，放鎖，重試一次。第二次又卡住就回報。
- 跑完確認 `build/moddev/clientRunVmArgs.txt` 裡沒有 `captureStage`，腳本會印出警告。
- 新增 stage 要改兩處：
  ```java
  // setup
  } else if ("review_x".equals(CAPTURE_STAGE)) { server.execute(() -> setupX(server));
  // tick
  } else if ("review_x".equals(CAPTURE_STAGE)) { tickX(mc, server, t);
  ```
  - t=14 時 `setTime(server, 6000)`，接著蓋場景，再 `setCamera`，約 50 tick 後 `grab`，最後 `mc.stop()`。
- **單行 `||` stage 清單**：新項目另起一行。**不能在行中間放 `//`**。
- **伺服器端放音效**：用 `level.playSound(null, …)`，`Player.playSound` 不會播給玩家本人聽。
  - 在 PlaySoundEvent 裡不要呼叫 `getVolume()`。

## 5. SR2 參考
- **影片**：
  - Carrot Helper Part 1 `RPOdy1XP2WI`（11 小時 48 分），時間格式是 H:MM:SS，7:39:20 → `&t=27560`。重要片段：
    - Strand → Labyrinth：7:39–7:41
    - Waterworks 抵達：7:41:07
    - 天空平台鏈：8:01–8:05
    - Ember → Labyrinth：9:05–9:10
    - Lava 抵達：9:10:33
  - Part 2 是 `54kTuh6IKoQ`，Sloomber 看 `dYgyOjZSFjc`。
  - 迷宮和 Strand 外庭用 `ALl5YeG1MZw`：
    - t=2037 神殿門
    - 2040／2062 銅箍
    - 2080／2159 風車
    - 2026–2160 秒的比例查證：L2 做過一份比例表，存在當時的 scratchpad，重開機可能已經不在。
    - 影片有三處剪接（11:28→12:15、13:03→13:58、14:11→14:50），跨段落的相對位置不可信。
  - 使用者給的時間對不上影片時，可能是遊戲內 HUD 時鐘（右下角）。例：「12:12」實際在影片約 2033 秒。
- **取幀**（這台機器會攔截 TLS）：
  1. 用 Windows 憑證做 CA bundle：在 Python 裡用 `ssl.enum_certificates("ROOT")` 和 `"CA"` 的結果寫成 PEM，設成 `SSL_CERT_FILE`。
  2. 取串流網址：
     ```bash
     python -m yt_dlp --compat-options no-certifi -f "bv*[height<=720][ext=mp4]/bv*[height<=720]" -g URL
     ```
  3. 截單張：`ffmpeg -ss T -i <網址> -frames:v 1 -q:v 2 out.jpg`，可以一次平行跑 8 張。
  - 遇到 YouTube 機器人驗證或要求登入：立刻停下回報。不用 cookies，不換 player client。
    - 7:48:13（t=28093）附近曾被擋，可以改用 `docs/collab/labyrinth_entry/*_check.jpg` 裡已經截好的圖。
- **SR2 模型和音效素材**：主 checkout 的 `sr2_resource/`。
  - 模型量比例用 `scripts/sr2ref/`；音效見下面第 7 節。
- **用圖前確認主體**，已知認錯過的例子：
  - SR2 039 的綠光是 Gigi 的全息投影。
  - SR2 014 前景是 vac pad，閘門參考是**背景**的石環。
  - 截圖前先看整張畫面，再裁到主體。圖上標「t=秒 + 內容」，沒有對應畫面就寫「SR2 無對應畫面」。
- **PDF**：這台機器沒有 poppler。用 PowerShell 5.1 呼叫 Windows.Data.Pdf 把頁面轉成圖。

## 6. 對照圖和 PR
- **對照圖**：
  - 用 `scripts/capture/ref_sheet.py`（三欄：SR2、改前、改後）或 `pair_sheet.py`。
  - 字型用 `C:/Windows/Fonts/msjh.ttc`。這個字型沒有 ✓／✗，改寫【是】／【否】。
  - JPEG 先轉 RGB，quality 90。
  - 正式的圖放 `docs/collab/<主題>/` 或 `docs/collab/models_review/<主題>/`，隨 PR commit；草稿放 scratchpad。
- **審圖順序**：分工 session 把對照圖用 SendUserFile 給使用者 → 使用者 OK → 轉給協調 session。中間版本不給使用者看。
- **開 PR**：
  1. 推之前再 fetch 一次；main 前進了就 merge 進來，重跑測試再推。
  2. 推送：`git -c http.sslBackend=schannel push -u origin HEAD`。
  3. 開 PR：`gh pr create --body-file -`。
     - 標題前面加 `[等確認]`，說明用繁中。
     - 內容寫依據（SR2 時間點）、測試數字、對照圖、合併順序。
     - 最後一行是 `🤖 Generated with [Claude Code](https://claude.com/claude-code)`。
- **之後追加**：在 PR 說明加「Update 日期」段落，用 `gh pr view N --json body` 取出，修改後 `gh pr edit --body-file`。
- 分工 session 不合 PR。合併由協調 session 在使用者親口同意後執行。

## 7. 音效
- 素材自己從 `sr2_resource/Assets/Audio/SFX` 找。用 `ls | grep -iE` 搜尋，用 `ffprobe -show_entries format=duration` 看長度。
- 處理一律用 `scripts/audio/process_sfx.py`（oneshot、step、loop）。
  - loop 要量接縫：比較接縫兩側 50 ms 的 RMS，首尾 sample 差要 < 0.03。量完還要用耳朵聽。
  - ffmpeg `afade` 用 st=0、d=0.001 會讓整段變靜音，所以淡入淡出用 numpy 做。
- 非 SR2 的 ogg：先說明來源，問過使用者才能用。
- 定點音效（間歇泉、地圖等）要加冷卻，例如每個位置 20 tick，否則會每 3 tick 播一次。
- **音效 PR 要等使用者試聽才合。**

## 8. 審 PR（協調 session）
1. 合最新 main 後要乾淨、能編譯。
2. 單元測試和 GameTest 沒有新的失敗。main 原本就有的失敗不算。
3. 自己看過遊戲內截圖，而且截圖拍的是主題本身。
4. 新貼圖通過 texture skill 的檢核腳本，模型沒有拉伸，也沒有混用解析度。
5. 外觀、音感、像不像 SR2：這些是使用者的判斷。技術面過了就標「等你確認」。
6. **只有使用者親口說「合」才合**，用 `gh pr merge N --merge`。
7. 一輪合完，通知所有 session 合最新 main。
