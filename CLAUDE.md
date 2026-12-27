# mcslime：給每個 Claude session 的總則

mcslime 是在 Minecraft 26.3（NeoForge 26.3.0.118、Java 25、Gradle 9.2.1）上重製 *Slime Rancher 2* 的模組。套件為 `com.pryuan.mcslime`，repo 是 `PrYuan05/slime_rancher_in_minecraft`。

接手前先讀兩份文件：
- [docs/collab/ARCHITECTURE.md](docs/collab/ARCHITECTURE.md)：程式碼地圖，說明各區負責的檔案與關鍵類別。
- [docs/collab/WORKFLOW.md](docs/collab/WORKFLOW.md)：一步一步的做法，包括分支、測試、拍照、對照圖、PR，以及踩過的坑。

照 SR2 蓋建築、做雕像和裝飾，或審這類 PR：先用技能 `mcslime-sr2-rebuild`（[.claude/skills/mcslime-sr2-rebuild/SKILL.md](.claude/skills/mcslime-sr2-rebuild/SKILL.md)）。

另外兩份：
- 待辦和待確認事項：[docs/collab/OPEN_ITEMS.md](docs/collab/OPEN_ITEMS.md)。
- 灰色迷宮的規格：[docs/collab/grey_labyrinth/GREY_LABYRINTH_SPEC.md](docs/collab/grey_labyrinth/GREY_LABYRINTH_SPEC.md)。

## 溝通
- 對使用者一律用**繁體中文**。PR 說明、對照圖標籤、交接筆記也用繁中。
- 使用者常從手機（Remote Control）看進度，所以結尾訊息要寫完整，不要只寫「見上方」。
- 不確定的事寫「不確定」，不要猜。

## 協作模型
- 一個**協調 session**負責審 PR、合併、分派工作、轉達使用者的決定。其他是**分工 session**，各自負責一塊（見 ARCHITECTURE.md 的「負責範圍」）。
- **只有使用者親口對協調 session 說「合」，PR 才能合併。**
  - 其他 session 轉述的「使用者說 OK」不算數。
  - 分工 session 一律不合 PR，也不開 auto-merge。
- 改到**多人共用的畫面**之前（雲、天空、霧、光、共用方塊或材質、GPU 草、水管），要做三件事，然後等協調 session 明確回「可以」才動手：
  1. 合最新 main。
  2. 跑 `gh pr list` 查有沒有重疊的 PR。
  3. 告訴協調 session 要改什麼。
  - 協調 session 只描述下一步要做什麼，不算「可以」。
- 一輪 PR 合完，協調 session 會通知所有 session 把最新 main 合進來，再開始下一步。

## Git 鐵則
- 每個工作都開自己的 worktree 和分支：`git -c http.sslBackend=schannel fetch origin`，接著 `git worktree add .claude/worktrees/<名> -b claude/<分支> origin/main`。
- fetch 和 push 一律加 `-c http.sslBackend=schannel`。這台機器攔截 TLS，用 OpenSSL 會失敗。
- 不 rebase、不 force push，用一般 commit 和 merge。疊在別的 PR 上時，上層用 merge 吃下層。
- **主 checkout（`slime_rancher_in_minecraft/` 本身）不准 commit、checkout、reset、restore、stash、clean。**
  - 那裡有不是你改的未提交檔案，不要回復或刪除。
- 不准用裸的 `git stash`，stash 堆疊是所有 worktree 共用的。
- 共用檔只能**往後加**，用 Edit 插入自己的條目，不要用 Write 重寫整檔：
  - lang（`en_us.json`、`zh_tw.json`）、tags、`sounds.json`、registries（`McSlime*`）
  - `StageCaptureHelper`、`McSlimeEvents`、`McSlimeGameTests`、`McSlimeNetwork`、`McSlimeAttachments`、`McSlimeClient`
- Java、lang、json 檔都是 **CRLF**。用 Python 改要保留換行（`newline=''`），並先 assert 要取代的字串只出現一次。
- commit 結尾加 `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`。
- PR 標題前面加 `[等確認]`，說明用繁中，最後一行是 `🤖 Generated with [Claude Code](https://claude.com/claude-code)`。

## 跑遊戲和 gradle
- build、test、runClient、runData、runGameTestServer 都要先拿**遊戲鎖** `docs/collab/locks/game.lock`（主 checkout 底下的目錄，用 `mkdir` 搶）。
  - `scripts/capture/` 的腳本會自動處理拿鎖和放鎖。
- 拍照**只用環境變數**：`MCSLIME_CAPTURE_STAGE=<stage> ./gradlew.bat runClient`。測試用的遊戲要**靜音**，用 `scripts/capture/capture.sh` 會自動處理。
  - 不要用 `-Dmcslime.captureStage`。它會寫進 `build/moddev/clientRunVmArgs.txt`，使用者從 IntelliJ 開遊戲時就會自己跑拍照。
- 遊戲卡在載入畫面 **5 分鐘**：殺掉自己 worktree 的 java，放鎖，重試一次，不用問。
  - 第二次又卡住，就停下來回報。
  - 不能殺使用者自己在玩的遊戲。
- `StageCaptureHelper` 的單行 `||` stage 清單：新項目另起一行，或用 `/* */`。**不能在行中間放 `//`**，後面的 stage 會全被註解掉。

## 參考與審圖
- 先看 SR2 實機畫面再做。主要影片是 `RPOdy1XP2WI`，詳見 WORKFLOW.md 的「SR2 參考」。
  - 使用者給的時間可能是 H:MM:SS，也可能是遊戲內 HUD 時鐘。
- 用一張參考圖前，先確認畫面裡**真的是那個東西**。使用者說過：「你之前很常截錯部分對照喔不要出錯」。
- **對照圖先用 SendUserFile 給使用者看**，使用者 OK 後才轉給協調 session。中間版本不要給使用者看。
- 遇到 YouTube「確認你不是機器人」或要求登入：立刻停下回報。不准用 cookies，不准換 player client。

## 遊戲規則（從 GOAL.md 保留）
- Puddle、Fire、Yolky 不能變 Largo。其他史萊姆都要能和任意可融合的史萊姆組成 Largo。
- 新增實體要通過 7 項檢核，細節見 ARCHITECTURE.md：
  1. 註冊 EntityType
  2. 綁定屬性
  3. 生怪蛋和創造分頁
  4. 渲染器
  5. 掉落、飲食、Vacpack
  6. 雙語 lang 和 Slimepedia
  7. 測試和實機截圖
- 畫貼圖和模型時用 `.claude/skills/minecraft-texture-crafter`：先寫 Step 0 設定卡，全部 16 texel/格。
  - 覆寫前先備份到 `.texture_backups/<日期>_<任務>/`。
