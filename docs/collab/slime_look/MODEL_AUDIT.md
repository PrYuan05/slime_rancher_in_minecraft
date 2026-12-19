# 史萊姆特徵 × SR2 模型 清單（2026-12-18）

模型都在 `sr2_resource/Assets/Mesh/`（glb，SR2 單位：身體直徑 0.976 ＝ 模組 12 格，1 SR2 單位 ≈ 12.3 格；SR2 臉朝 +z，模組朝 -z）。
「照模型」＝尺寸、位置、形狀從 glb 量出來；「照圖示」＝照 wiki 圖示或截圖畫的。

## 一、已照模型

| 物種 | 特徵 | 模型 | 狀態 |
|---|---|---|---|
| Cotton | 耳朵、鬍鬚、尾巴 | LF_cotton_ears / whiskers / tail | PR #182 |
| Tabby | 耳朵、尾巴 | tabby_ears / tabby_tail | PR #182 |
| Flutter | 翅膀 | LF_flutterfly_wing_L,R ＋ mask_flutterfly | PR #182（觸角還沒改，見下方待辦） |

## 二、有模型、但目前是照圖示或部分照模型 → 要重修（建議順序）

| 順序 | 物種 | 要重修的特徵 | 模型 | 目前做法 |
|---|---|---|---|---|
| 1 | Hunter | 耳朵、尾巴 | hunter_ears / hunter_tail / hunter_ears_n_tail | 尾巴長度、粗細照過模型；耳朵形狀照圖示，要整個對一次 |
| 2 | Ringtail | 耳朵、尾巴、石像 | LF_ringtail_ears / tail / stone、LF_ringtail_gordo_stone | 照實機截圖 |
| 3 | Angler | 誘餌、背鰭、胸鰭、尾鰭、身體 | LF_angler_bait / topfin / sidefins / tail、LF_slime_angler_body | 照模型重做（誘餌、三片尾鰭、彎葉背鰭與胸鰭） |
| 4 | Batty | 耳朵、翅膀、身體 | LF_bat_ears / LF_bat_wing_L,R / LF_bat_body | 照模型重做（身體長出的圓錐耳、葉形翼膜、身體不再縮小；翅膀位置照骨架推測） |
| 5 | Flutter | 觸角 | LF_flutter_antennae | 照圖示（翅膀已在 #182 照模型） |
| 6 | Phosphor | 翅膀（一般、Exotic） | LF_phosphor_normal_wing_l,r / exotic_wing | 照圖示；觸角沒找到模型（不確定） |
| 7 | Saber | 身體、劍齒 | slime_saber、LF_bat_saber_body | 照模型重做（洋蔥形身體、拿掉壓矮；劍齒照身體模型上的扁平刀片牙） |
| 8 | Sloomber | 雲朵 | SR2_sloomber_cloud | 照圖示 |
| 9 | Yolky | 身體（蛋白、蛋黃）、臉 | SR2_yolky_body / face | 照模型重做（跟 Puddle 同扁帽形） |
| 10 | Lucky | 金幣 | luckycat_coin | 金幣照模型縮小、往後仰 20°；貓耳沿用舊的 Tabby 耳朵 |
| 11 | Hyper | 墨鏡 | SR2_hyper_shades | 照模型重做（包覆式深褐不透明墨鏡、左鏡片白色反光） |
| 12 | Dervish | 旋轉環 | dervishRing | 照模型重做（內徑 6、外徑 10.15 的馬鞍形環，前低後高 20°，靠身體一圈波浪深紫紋） |
| 13 | Mosaic | 身體磁磚 | mosaic_LOD0、mosaicGordo | 照圖示 |
| 14 | Puddle | 身體 | slime_puddle | 照模型重做中（Fire 共用體型） |
| 15 | Tangle | 頭頂花 | tangleFlower、tangle_bud_small/large | 照模型重做（三層各 6 片的攤平黃花、深綠花萼） |
| 16 | 所有 Gordo | 身體、各物種飾件 | slime_gordo、LF_gordo_*、mosaicGordo、slime_gordo_saber | 照圖示 |

## 三、沒找到物種專屬模型（照圖示和實機截圖，暫不重修）

Pink（只有 slime_default 身體）、Boom、Rad、Fire、Honey（只找到 Batty＋Honey 的 LF_bat_honeyplate）、Quantum、Shadow、Twin。
這幾隻之後再找一次（可能藏在別的名字或貼圖裡），找不到就照實機截圖。

更正（審核 session 指出）：Crystal（crystals_spine_LOD0）、Rock（rocks_spine_LOD0）、Gold（slime_gold，頭頂後方水滴尖）其實有模型。

Gold：照 `slime_gold` 在頭頂後方拉出水滴尖（頂 13.2、往後 9.3）。
Crystal、Rock 由審核 session 做（PR #178）；Gold 的水滴尖會動到身體形狀，由材質 session 做。

逐隻的差距與尺寸以 `docs/collab/slime_look/review/REVIEW.md` 為準；建議順序：Flutter → Puddle → Yolky → Angler → Batty → 其餘。

## 待辦（#182 留下的）

- 順序（協調 session，#187 後）：Puddle → Yolky → Angler 誘餌 → Batty（翅膀＋耳朵矮 2.6～3.6 格，LF_bat_body 自帶耳朵）→ Gold、Saber、Tangle、Dervish、Hyper；另排 Hunter（耳朵低 1～2 格、尾巴短約 3 格）。
- 小修（審核 session v2，#187）：Tabby 耳朵比 SR2 小一圈（上 −1.3～−2.7 格）；Cotton 鬍鬚每邊短 1.2 格；Flutter 側面上緣低 1.5、後緣短 3.2 格（可選）。
- 比例：本檔寫 1 SR2 單位 ≈ 12.3 格（對身體直徑 12），審核圖用 13.1 格（對實機靜止身體寬，下垂後寬約 1.067 倍）；照模型做零件時要乘 1.067（Puddle 的 PUDDLE_K 就是這個）。
- Flutter 觸角：SR2 是先往前彎再往上（LF_flutter_antennae，頂端離地 22.1 格），我們還是舊的直立 5 節。
- Cotton 長耳朵：在 2 格高天花板下跳躍時，耳尖會穿進天花板（身體不會）。要嘛耳朵碰到天花板就往後折，要嘛接受。
- 審圖數字：make_review 的背景板是用同一批截圖的中位數，混用不同次拍的截圖會讓背面、側面多出幾十格的假偏差；要比數字時 28 隻要同一次拍（`MCSLIME_TRAIT_REST_POSE=1` 讓特徵擺成 SR2 靜止姿勢）。

## 四、身體

所有史萊姆共用的身體：PR #181（更圓、更彈、整體 1.25 倍、碰撞箱跟著變大），已合。

## 五、玩具（史萊姆做完後）

找到的 SR2 玩具模型：pufferToy、toy_crystalBall、toy_gyroTop（＋ring01）、toy_moon、toy_nightLight（＋handle）、toy_platformSteam、toy_sheep、toy_trashcan。
之後再和模組裡現有的玩具一一對照，列出要重做的清單。

## 每隻的對照圖格式

SR2 模型渲染（正面、側面、上方、背面）／SR2 圖示／改之前／改之後（七個角度＋Largo＋Gordo）。
