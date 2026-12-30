# 迷宮的金屬：色票和對照表

這一頁由 `python -X utf8 docs/art_spec_v7/labyrinth/materials.py --table` 產生，不要直接改；要改的是旁邊的 `materials.json`。

每種金屬只有這一份色階。繪圖腳本用 `materials.ramp(名字)` 拿顏色，`LabyrinthMaterialsTest` 會檢查貼圖：用了別的金屬色、或新貼圖沒有寫進表裡，測試就會失敗。

## 材質

| 材質 | SR2 | 說明 |
| --- | --- | --- |
| 青銅 | SR2 envLabyrinthBronzeTrim01（銅邊、圓框、門、燈座、吊飾，用了一萬三千多處） | 使用者 2026-12-25 選的乙（淡青銅）。新做的銅都用這個 |
| 金黃銅 | SR2 沒有這種金屬：水管和閥門在 SR2 是鋼，風車和穩定門是青銅 | 使用者決定水管、閥門、水閘輪、穩定門、風車維持現在的金黃色 |
| 灰鋼 | SR2 envLabSteelTrim01（藍灰，水管和部分欄杆）和 envTechLabMetalTrim01（中性灰，水閘） | 中性灰那條是 2026-12-25 定的（主塔水閘） |
| 綠鏽 | SR2 銅件凹處的銅綠 | 維持。門上的綠斑和綠色噴泉不跟著青銅變 |
| 淡石 | SR2 天空區的淺灰石 | 和 labyrinth_sky_smooth 同一組灰 |
| 自己的顏色 | 有例外原因的東西 | 原因寫在表上 |

## 色階（由暗到亮）

| 名字 | 材質 | 用在哪 | 色碼 |
| --- | --- | --- | --- |
| `bronze` | 青銅 | 貼在牆上的銅邊、圓框、直段、格柵、窗框 | 8a5440 9a6049 ad6e50 bb7b56 c4875f cf966b dfab7d e9be95 |
| `bronze_kit` | 青銅 | sky_kit 的立體物件（不吃遊戲的方向光，所以暗的那半自己畫深一點） | 613b2d 744837 8a5840 9d6748 b07a56 c58e66 dfab7d e9be95 f1cfab |
| `bronze_olive` | 青銅 | 銅邊上零星的一點綠 | aa8c66 |
| `brass` | 金黃銅 | 手輪閥、水閘、單色的 labyrinth_brass_flat_*。新做的金黃銅用這條 | 482a28 684032 a06a42 ce9c5e e6be78 f6de98 fcf0c4 |
| `brass_pipe` | 金黃銅 | 水管配件，中 | 94603f b07c4c c3915a d1a267 e2b97a f0d295 |
| `brass_pipe_dark` | 金黃銅 | 水管配件，暗 | 66392b 7d4b34 925e3d a57049 b98658 cfa06d |
| `brass_pipe_light` | 金黃銅 | 水管配件，亮 | b5834f cb9c60 dbb06f e8c281 f2d497 f8e3b0 |
| `brass_pipe_deep` | 金黃銅 | 水管配件，最暗 | 3d221d 4f2d24 603a2d 714a38 866046 9d7755 |
| `brass_fitting` | 金黃銅 | 2x2 水管的蓋子、管座、管夾 | 4e2422 80462c b67e46 c69054 e6bc76 fae6b4 |
| `brass_fitting_dark` | 金黃銅 | 同上，暗 | 3a1a1e 603224 8c5834 9c663e c49256 e4c48a |
| `brass_fitting_light` | 金黃銅 | 同上，亮 | 602e26 965c34 ce9858 dcaa68 f0ce8c fceec4 |
| `brass_fitting_bright` | 金黃銅 | 同上，最亮 | 783e2c b07440 e2b26e ecc27e f8dc9e fdf2ce |
| `brass_fitting_flat` | 金黃銅 | 同上，疊在一起的面用的單色 | 86623b bf8c54 |
| `brass_ring` | 金黃銅 | 寶石款、神殿款暗影門的環；以前的圓框 | 401813 5e2d20 804930 a36c41 c7945a e6c081 f7e6b2 |
| `brass_hoop` | 金黃銅 | 水管、水槽上的銅圈 | 66271c 7a3b27 8f5233 a36c41 b78552 cca066 e0bc7b |
| `brass_windmill` | 金黃銅 | 風車輪 | 783321 8e4a2c a3653a b98249 cf9e5c e4bb71 f2d284 |
| `brass_ornament` | 金黃銅 | 核心獎座 | 401813 5e2d20 804930 a36c41 b58050 c7945a d9af70 e6c081 f7e6b2 |
| `brass_device` | 金黃銅 | 光束裝置 | 5e3c2c 7a4f33 98663b b47f45 cd9a54 e2b66c f2d190 fce8ba |
| `brass_gilt` | 金黃銅 | 穩定門的框和滾輪 | 4f3228 6c442f 8b5836 a96d3c c48443 d9994c eaae5a f6c270 fcdba0 |
| `brass_gold` | 金黃銅 | 穩定門中間的金環 | 8c5a2b a87033 c68c3a dfa742 f0c04c f9d35e ffe37e fff0a8 fff8d2 |
| `brass_gate` | 金黃銅 | 穩定門的大環 | 4f342f 694538 855841 a06c4a ba8154 d09560 e2ac70 f1c387 faddae |
| `brass_gate_foot` | 金黃銅 | 穩定門的底座 | 4f3535 67463f 805749 9a6b55 b27e61 c8936f dcaa81 edc49a f9deba |
| `brass_rail` | 金黃銅 | 暗影大門的金色門檻 | 7a3a1c 964a1e ae5c20 c66c22 d98029 e89634 f4b452 |
| `steel` | 灰鋼 | labyrinth_steel*、按鈕房按鈕的鋼座 | 232b38 2c3644 3c4a57 4a5b66 556a71 5f767b 6e878a 8ba3a2 a9bdba |
| `grey_steel` | 灰鋼 | 主塔水閘（PR 374）和 waterworks_grey_steel_flat_* | 31343b 454950 54575f 63666f |
| `pipe_steel` | 灰鋼 | 水管管身的靛藍金屬（維持） | 2a2738 3c3d52 4e4c65 615c78 756d8b 897f9e |
| `lamp_metal` | 灰鋼 | 迷宮燈的深紫金屬（SR2 objLabyrinthLamps01） | 2b2341 352c4f 40345a 4b3c65 594972 6a5984 7f6d98 9a89b0 b7a8c8 d9b9bd |
| `patina_door` | 綠鏽 | 門、收集器、大鐘上的綠斑（sky_kit.PATINA） | 4a3a38 565047 646456 737865 848c75 97a187 adb69b c6ccb2 dfe0c8 |
| `patina_pale` | 綠鏽 | 銅鏈、吊牌、圓形光束門上的淡綠斑 | 524a35 635b42 776e50 8a805f 998f6d afa582 c5bb99 d3caac e0d9c0 |
| `patina_thin` | 綠鏽 | 看得到底下銅色的薄綠鏽：輪盤圓門、穩定門 | 4c3f3b 5f5146 746552 887a62 9b8d70 ae9f81 c4b697 d9cdae eae1c7 |
| `patina_geyser` | 綠鏽 | 綠色噴泉 | 4a6a67 52746f 5f867c 699084 7ca391 87ad9a 9abca8 a6c6b2 |
| `pale_stone` | 淡石 | 接著牆的石頭（sky_kit.WALL） | 8f8d96 a19fa8 b3b1b9 c0bdc4 c8c6cd d1ced5 dad7dd e4e1e6 |
| `lit_stone` | 淡石 | 被水晶照亮的石頭（sky_kit.STONE） | 6a6577 7e7987 928d98 a5a0a8 b5b1b8 c4c1c8 d0ccd0 dcd5d4 e9dbd0 f5dcc6 fdd6b4 |
| `foot_stone` | 淡石 | 燈座的深灰紫石（sky_kit.FOOT） | 4b4662 5a5472 6a6381 7b7490 8f88a1 a59eb3 bdb6c6 d6cdd6 ecdcd6 fbe2cc |
| `rose` | 自己的顏色 | 舊粉銅。只給大鐘、小共鳴器、地板按鈕、傳送門開關；別的東西不要再用 | 4f3638 664643 7d574e 966a5b ad7d69 c49178 d8a98b ebc5a4 f8dfc0 |
| `greenhouse` | 自己的顏色 | 溫室的偏橘舊金銅（使用者選的圖 112 甲） | 4a211c 6b3325 87452f a15a37 bf7a45 d08a4b e09a50 f0b05e fbbf6a |
| `carved` | 自己的顏色 | 暗影大門（sr2 款）的雕花舊木銅 | 3a2629 523a35 6e5246 7e6050 8a6a57 a08068 b09278 c8ae92 |
| `wood_axle` | 自己的顏色 | 風車的木軸 | 4c3b2c 66533d 857255 a39372 |
| `core_splashed` | 自己的顏色 | 稜鏡核心本體，淨化前：由暗到亮（不是貼圖，寫在 shader prisma_core.fsh） | 2a0f38 42134a 5e1a59 7e276b 9f387b c04d8c db6da3 ef95bc fac2d4 ffe8ea |
| `core_splashed_side` | 自己的顏色 | 稜鏡核心本體，淨化前：表面轉開的地方（不是貼圖，寫在 shader prisma_core.fsh） | 200e3c 331556 4d1d70 6d2a8a 8f3da0 b058b4 cc7ac8 e2a0da f2c6ea fce6f6 |
| `core_splashed_film` | 自己的顏色 | 稜鏡核心本體，淨化前：邊緣的一層虹彩（不是貼圖，寫在 shader prisma_core.fsh） | a754c1 e05cb4 f58fae f6bc90 f4e2a0 |
| `core_calm` | 自己的顏色 | 稜鏡核心本體，淨化後：由暗到亮（不是貼圖，寫在 shader prisma_core.fsh） | 7c82dc 948ee4 ac90dc c28dcc d392c0 e3a3c4 eebad0 f6d2dc fbe8e6 fff8ee |
| `core_calm_side` | 自己的顏色 | 稜鏡核心本體，淨化後：表面轉開的地方（不是貼圖，寫在 shader prisma_core.fsh） | 6c86d8 84a0e0 9cbce6 b2d4e6 c4e6de d4f0d4 e4f6cc f0f8ca f8f8d6 fefce8 |
| `core_calm_film` | 自己的顏色 | 稜鏡核心本體，淨化後：邊緣的一層虹彩（不是貼圖，寫在 shader prisma_core.fsh） | a8b8f0 a8e6e0 c8f2b8 f6f0a8 f8c8a8 |
| `water_steel` | 灰鋼 | 水工廠的綠鋼 waterworks_steel_flat_*（PR 364） | 283635 384b4a 445a59 4f6a69 668887 |

停用的色階（檢查時會認出來）：`old_sky_pink` 946873 ab787c bf8e8a cfa59b d5afa3 debdaf e5c9ba ebd7c7；`old_geyser_copper` 965f53 a2685a b6785f c08268 d09472 d9a07d e4b08c ecbc98；`old_switch` 5e3f3e 7e5a55 9e766a ba9282 d2ae9a e6cbb6

## 貼圖

| 東西 | 貼圖 | 狀態 | 色階 | SR2 的依據 | 說明 |
| --- | --- | --- | --- | --- | --- |
| 天空區的銅邊 | `labyrinth_sky_copper_band*` | 一致 | `bronze` `bronze_olive` | envLabyrinthBronzeTrim01 |  |
| 圓框、直段、轉角、銅箍 | `labyrinth_bronze_ring`、`item/labyrinth_brass_ring_d*`、`item/labyrinth_brass_corner` | 一致 | `bronze` `bronze_olive` | envLabyrinthBronzeTrim01 |  |
| 銅格柵 | `labyrinth_sky_copper_grate`、`labyrinth_sky_copper_grate_frame` | 一致 | `bronze` `bronze_olive` | 管口格柵：青銅 97、鋼 54 |  |
| 琪琪的窗 | `labyrinth_gigi_window`、`labyrinth_gigi_window_back` | 一致 | `bronze` `bronze_olive` | envLabyrinthBronzeTrim01 | 樣子已定案，顏色本來就是這組 |
| 夢境大門的史萊姆臉 | `labyrinth_slime_face` | 一致 | `bronze` `bronze_kit` `bronze_olive` | 框是 envLabyBrickTrim_bronze，臉是 objLabyMuralSlime 自己的銅 |  |
| 銅鏈和吊牌 | `labyrinth_copper_chain*`、`labyrinth_copper_pendant_*` | 一致 | `bronze_kit` `patina_pale` | 吊鍊：青銅 1562、鋼 78；吊牌：青銅 362、鋼 17 |  |
| 圓形光束門的外圈和門檻 | `strand_beam_door_ring`、`strand_beam_door_seal` | 一致 | `bronze_kit` `patina_pale` | 發射座的氣孔、指示器都是青銅 |  |
| 塔 D 門口的三顆圓飾 | `labyrinth_tower_gem_twin*`、`labyrinth_tower_gem_sloomber*`、`labyrinth_tower_gem_shadow*` | 一致 | `bronze` `bronze_kit` | labyrinthAccentWindow01_gold，框是青銅 |  |
| 光束柵 | `strand_beam_gate` | 一致 | `bronze_kit` `patina_door` | 青銅，和光束門同一家 | 2026-12-26 換成乙 |
| 銅柵門 | `labyrinth_copper_gate` | 一致 | `bronze_kit` `patina_door` | labyrinthDoor_simple：青銅 16、鋼 5 | 2026-12-26 換成乙，綠斑不變 |
| 輪盤圓門 | `labyrinth_round_door` | 一致 | `bronze_kit` | labyrinthDoor_frame：青銅 49、鋼 6 | 2026-12-26 換成乙，綠斑不變 |
| 暗影金庫門（大、小） | `shadow_sundial_door_vault`、`shadow_sundial_door_vault_small` | 一致 | `bronze_kit` `patina_door` | labyrinthDoorShadow：青銅 12 | 2026-12-26 換成乙，綠斑不變 |
| 暗影結晶收集器（大、小） | `shadow_collector_large`、`shadow_collector_small` | 一致 | `bronze_kit` `patina_door` | 底座：青銅 66、鋼 12 | 2026-12-26 換成乙，綠斑不變；日月圖和它照在環上的光有自己的顏色 |
| 銅色噴泉 | `labyrinth_geyser_copper*` | 一致 | `bronze_kit` | mesh_labyGeyser：青銅 46 | 2026-12-26 換成乙 |
| 天花板燈 | `labyrinth_ceiling_lamp` | 一致 | `bronze_kit` | 壁燈的座：青銅 104 | 2026-12-26 換成乙；圓內襯裡和水工廠連接段的燈用同一張 |
| 月環石雕的底座 | `labyrinth_moon_ring` | 一致 | `bronze_kit` | objLabyrinthDonut01（自己的石頭），底座一圈青銅 | 2026-12-26 換成乙 |
| 花槽的上緣 | `labyrinth_planter_rim` | 一致 | `bronze` | labyrinthPlanter：青銅 240、鋼 18 | 2026-12-26 換成乙 |
| 水工廠的青銅 | `waterworks_bronze`、`waterworks_bronze_flat_*` | 一致 | `bronze` `bronze_kit` | envLabyrinthBronzeTrim01 |  |
| 最後一戰的出水台 | `core_water_stand` | 一致 | `bronze_kit` `patina_door` `pale_stone` | mesh_labyGeyser02：envLabyrinthBronzeTrim01 1252 面（46.3 平方公尺），最外圈石階是 envLabyrinthWallFlat01 | 2026-12-26 換成乙，綠斑不變；五個印記和水有自己的顏色 |
| 水管配件 | `labyrinth_pipe_fitting*`、`labyrinth_pipe_kit_brass_*`、`labyrinth_pipe_kit_edge` | 維持 | `brass` `brass_pipe` `brass_pipe_dark` `brass_pipe_light` `brass_pipe_deep` `brass_fitting` `brass_fitting_dark` `brass_fitting_light` `brass_fitting_bright` `brass_fitting_flat` | labyPipe：鋼 423；管帽：鋼 322、青銅 51 | 使用者：金黃色那一家不要動 |
| 水管管身和銅圈 | `labyrinth_round_pipe`、`labyrinth_pipe_trough_*`、`labyrinth_pipe`、`labyrinth_pipe_kit_body` | 維持 | `pipe_steel` `brass_hoop` | labyPipe：鋼 423 | 使用者：水管維持 |
| 手輪閥、水閘、單色黃銅 | `labyrinth_brass_flat_*`、`labyrinth_brass_tones`、`labyrinth_gate_brass_sides` | 維持 | `brass` | 閥門：鋼 9；水閘：envTechLabMetalTrim01 | 使用者：金黃色那一家不要動 |
| 穩定門 | `labyrinth_stabilizing_gate*` | 維持 | `brass_gilt` `brass_gold` `brass_gate` `brass_gate_foot` | labyStabilizerPrisma_base：青銅 14 | 使用者：金黃色那一家不要動 |
| 風車 | `labyrinth_windmill_rotor`、`labyrinth_windmill_hub`、`item/labyrinth_windmill_hub` | 維持 | `brass_windmill` `brass_ring` `wood_axle` | 風車：青銅 48～57、鋼 6～8 | 使用者：金黃色那一家不要動 |
| 光束裝置 | `beam_projector`、`beam_receiver`、`beam_emitter` | 維持 | `brass_device` | energyBeam_indicator：青銅 14 | 黃銅只有鏡框一圈 |
| 寶石款、神殿款暗影門的環 | `shadow_sundial_door_gem*`、`shadow_sundial_door_temple*` | 維持 | `brass_ring` | labyrinthDoorShadow：青銅 12 | 環是貼水管銅圈那條，和門一起定案 |
| 暗影大門（sr2 款） | `shadow_sundial_door_sr2` | 維持 | `carved` `brass_rail` | 門框：青銅 18 | 和圖 67 一起定案 |
| 核心獎座 | `prisma_core_trophy` | 維持 | `brass_ornament` | 沒有查到對應的東西 | PR 358 做的 |
| 藍灰鋼 | `labyrinth_steel`、`labyrinth_steel_ctm`、`labyrinth_steel_flat_*` | 一致 | `steel` | envLabSteelTrim01 |  |
| 主塔水閘 | `labyrinth_tower_gate` | 一致 | `grey_steel` | envTechLabMetalTrim01 |  |
| 水工廠的綠鋼 | `waterworks_steel`、`waterworks_steel_ctm`、`waterworks_steel_smooth`、`waterworks_steel_flat_*` | 一致 | `water_steel` | envLabSteelTrim01 |  |
| 水工廠的中性灰鋼 | `waterworks_grey_steel_*` | 一致 | `grey_steel` | envTechLabMetalTrim01 |  |
| 迷宮的燈 | `labyrinth_arch_lamp`、`labyrinth_capsule_lamp`、`labyrinth_hanging_lamp`、`labyrinth_niche_lamp`、`labyrinth_ring_lamp`、`labyrinth_staff_lamp`、`labyrinth_staff_lamp_single`、`labyrinth_wall_lamp`、`labyrinth_lamp_chain*`、`item/labyrinth_capsule_lamp` | 一致 | `lamp_metal` | objLabyrinthLamps01（深紫金屬） |  |
| 綠色噴泉 | `labyrinth_geyser_patina*` | 維持 | `patina_geyser` | mesh_labyGeyser：青銅，凹處銅綠 | 使用者：藍綠色的維持 |
| 青銅門 | `labyrinth_bronze_door` | 例外 |  | labyrinthDoor_solid：石頭、青銅 13、青銅磚 13 | 使用者定案，照它自己的顏色 |
| 大鐘 | `labyrinth_big_bell` | 例外 | `rose` | objLabyDiscordantBell（自己的材質） | 使用者定案，維持舊粉銅 |
| 小共鳴器 | `harmonizer_bell`、`harmonizer_stand` | 例外 | `rose` | 和大鐘同一種 | 使用者定案，和大鐘同色 |
| 地板按鈕 | `labyrinth_floor_button` | 例外 | `rose` `steel` | objLabySwitchSimple：青銅 21、鋼 1 | 協調：先不動（按鈕房的樣子還在等使用者） |
| 傳送門開關 | `portal_switch_bronze`、`portal_switch_bronze_on`、`portal_switch_white`、`portal_switch_white_on` | 例外 | `rose` | labyPortalSwitch_pedestal：青銅 16 | 協調：先不動 |
| 溫室的展示座 | `terrarium_display` | 例外 | `greenhouse` | 溫室的青銅偏橘 | 使用者選的圖 112 甲 |
| 溫室的寬條和單色銅 | `labyrinth_terrarium_bronze_band*`、`labyrinth_copper_flat_*` | 例外 | `greenhouse` `bronze_olive` | 溫室的青銅偏橘 | 使用者選的圖 112 甲 |
| 迷宮建築裡藍綠色鋼條和白色石條的板面 | `labyrinth_trim_steel_*`、`labyrinth_trim_stone_*` | 一致 | `steel` `lit_stone` | envLabyrinth 的深色金屬窗框和白石線腳 | 顏色不變：每張在 labyrinth_steel_flat、labyrinth_stone_flat 的相鄰兩階之間取 7 色，平均等於原本的單色；使用者 2026-12-31 指出這些條太平 |
| 溫室銅條的鉚接銅板和黃銅板 | `labyrinth_trim_copper_*`、`labyrinth_trim_brass_*` | 例外 | `greenhouse` `brass` | 溫室的青銅偏橘 | 使用者選的圖 112 甲的五階和單色黃銅的五階，每張在相鄰兩階之間取 7 色，平均等於原本的單色；使用者 2026-12-27：甲，銅也可以 |
| 主世界傳送門的圈 | `portal_ring_bronze` | 例外 |  | 主世界，不是迷宮 | 主世界那組的，使用者定案 |
| 青銅方塊 | `labyrinth_bronze`、`labyrinth_bronze_ctm`、`labyrinth_bronze_edge_ctm` | 一致 | `bronze` `bronze_olive` | envLabyrinthBronzeTrim01 | 圖 104，使用者 2026-12-29：照建議。整塊、半磚、樓梯、牆、連成長條的鍍金磚都是這一種 |
| 以前的黃銅方塊、鍍金石磚 | `labyrinth_brass_block`、`labyrinth_brass_block_ctm`、`gilded_labyrinth_brick`、`gilded_labyrinth_brick_ctm` | 舊圖 |  |  | 圖 104 定案：方塊改用青銅方塊那三張，單顆的鍍金磚畫成旁邊的石磚。沒有模型在用，等使用者同意才刪 |
| 牆上的齒輪圈 | `labyrinth_wall_gear_ring` | 等使用者 |  | envLabyrinthBronzeTrim01 | 天空組在 PR 377 換成乙；377 合進來後這一列改成 bronze、一致 |
| 圓內襯裡的銅 | `labyrinth_bronze_flat_*` | 一致 | `bronze` | envLabyrinthBronzeTrim01 |  |
| 熔岩區銅邊的淡青銅板 | `labyrinth_trim_bronze_*` | 一致 | `bronze` | envLabyrinthBronzeTrim01 | 使用者選的圖 104：和通用的青銅方塊同一種花紋。每張的平均等於以前的單色 |
| 符號牌的銅盤和關著的符號 | `labyrinth_symbol_plate_disc`、`labyrinth_symbol_plate_lava_off` | 一致 | `bronze` | labyDoorSymbolDecal_bronze_Lava | 使用者選的圖 104 |
| 符號牌亮起來的岩漿符號和物品圖 | `labyrinth_symbol_plate_lava`、`item/labyrinth_symbol_plate` | 不是金屬 |  | 亮起來的顏色不確定，沿用岩漿橘 |  |
| 圓內襯裡和井圈的紫紅漆 | `labyrinth_lacquer_flat_*` | 不是金屬 |  |  |  |
| 以前一格一格的圓框、直段 | `labyrinth_brass_ring_d*`、`labyrinth_brass_band_w*`、`labyrinth_brass_edge` | 舊圖 |  |  | 沒有模型在用，等使用者同意才刪 |
| 以前的小共鳴器 | `harmonizer_base`、`harmonizer_*_on`、`harmonizer_*_off` | 舊圖 |  |  | 沒有模型在用，等使用者同意才刪 |
| 以前的光束裝置、日晷門的亮暗圖 | `light_orb`、`light_source_*`、`radiant_projector_*`、`shadow_sundial_door_on`、`shadow_sundial_door_off` | 舊圖 |  |  | 沒有模型在用，等使用者同意才刪 |
| 以前的稜鏡零件 | `prisma_*` | 舊圖 |  |  | 只剩 nullifier、energy_conduit、stabilizing_gate、shadow_sundial_door 的舊模型在用；換新模型時照色票 |
| 還沒換新的舊模型 | `energy_conduit_*`、`stabilizing_gate`、`shadow_sundial_door`、`plort_door_closed`、`portal_switch` | 舊圖 |  |  | 亮金色是舊畫法；換新模型時照色票 |
| 植物 | `labyrinth_amber_poppy`、`labyrinth_bell_flower`、`labyrinth_bud_grass`、`labyrinth_cobalt_grass_side`、`labyrinth_coral`、`labyrinth_crimson_ivy`、`labyrinth_ember_fungus`、`labyrinth_plume_grass`、`labyrinth_ruby_grass*`、`item/labyrinth_shelf_fungus` | 不是金屬 |  |  |  |
| 陶罐、彩色玻璃 | `labyrinth_pot_clay`、`labyrinth_stained_glass_orange`、`labyrinth_ember_glass`、`labyrinth_ash_glass` | 不是金屬 |  |  |  |
| 光和記號 | `strand_beam_light`、`labyrinth_round_door_light*`、`harmonizer_sign`、`labyrinth_big_bell_sign` | 不是金屬 |  |  |  |
| 沙流 | `labyrinth_sand_stream`、`item/labyrinth_sand_stream` | 不是金屬 |  |  |  |
| 水裡和地上的沙堆 | `labyrinth_drift_sand` | 不是金屬 |  | zoneLabStrandEntranceMain_B 的 moundSand01b、02b、04b：材質 envReefSand01（沙） |  |
| 黃手指珊瑚 | `labyrinth_yellow_finger_coral` | 不是金屬 |  | bushReef03（35 叢）：材質 objReefBush01_PinkGlow（珊瑚） |  |
| 水工廠的繩子、木頭、燈光 | `waterworks_rope`、`waterworks_wood`、`waterworks_lamp` | 不是金屬 |  |  |  |
| 溫室的單色火光 | `labyrinth_ember_flat` | 不是金屬 |  |  |  |
